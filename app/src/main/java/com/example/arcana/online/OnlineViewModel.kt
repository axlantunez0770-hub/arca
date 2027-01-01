package com.example.arcana.online

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.arcana.audio.ArcanaAudio
import com.example.arcana.audio.ArcanaSfx
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaPaceController
import com.example.arcana.engine.SkillPresentationBuilder
import com.example.arcana.engine.SkillSelectorEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

import com.example.arcana.ui.components.RouletteShotPresentation

data class OnlineUiState(
    val displayName: String = "",
    val avatarColorIndex: Int = 0,
    val maxPlayersToCreate: Int = 8,
    val joinCodeInput: String = "",
    val activeRoomCode: String? = null,
    val room: OnlineRoomSnapshot? = null,
    val myPrivateHand: List<ArcanaCard> = emptyList(),
    val myActiveRooms: List<OnlineRoomSnapshot> = emptyList(),
    val activeSkillPresentation: SkillPresentationState? = null,
    val activeDivideArena: DivideArenaAnimState? = null,
    val activeTurnTransfer: TurnTransferState? = null,
    val activeMezclaAnim: MezclaImperfectaAnimState? = null,
    val activeOjoExchange: OjoDeSenuExchangeAnimState? = null,
    val activeVisualEvent: VisualEvent? = null,
    val activeCardFlights: List<VisualEvent> = emptyList(),
    val activeCardDraw: CardDrawStep? = null,
    val drawSeatCountsOverride: Map<String, Int>? = null,
    val drawPileCountOverride: Int? = null,
    val hiddenHandCardIds: Set<String> = emptySet(),
    val isDrawSequenceActive: Boolean = false,
    val activeInstantNotification: InstantSkillNotification? = null,
    val activeInstantNotifications: List<InstantSkillNotification> = emptyList(),
    val activeRouletteShot: RouletteShotPresentation? = null,
    val activeNotification: String? = null,
    val lastActionEventId: Long = 0L,
    val recentlyExpired: List<ExpiredEffectEvent> = emptyList(),
    val publicHistory: List<HistoryEntry> = emptyList(),
    val isBotThinking: Boolean = false,
    val thinkingBotName: String = "",
    val activeReactions: Map<String, PlayerReactionEvent> = emptyMap(),
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isConnected: Boolean = true
)

class OnlineViewModel(
    context: Context,
    val selfUid: String,
    initialName: String,
    private val audio: ArcanaAudio
) : ViewModel() {

    private val repo = FirestoreOnlineRepository(context)
    private val settingsRepo = GameSettingsRepository(context.applicationContext)
    private val savedInitialSettings = settingsRepo.load()
    private val _uiState = MutableStateFlow(
        OnlineUiState(
            displayName = savedInitialSettings.accountDisplayName.trim()
                .ifBlank { initialName.trim() }
                .ifBlank { ArcanaNames.randomUnique(emptyList()) }
                .take(24)
        )
    )
    val uiState: StateFlow<OnlineUiState> = _uiState.asStateFlow()

    private var roomJob: Job? = null
    private var handJob: Job? = null
    private var actionsJob: Job? = null
    private var botJob: Job? = null
    private var presentationClearJob: Job? = null
    private var divideArenaClearJob: Job? = null
    private var turnTransferClearJob: Job? = null
    private var mezclaAnimClearJob: Job? = null
    private var ojoExchangeClearJob: Job? = null
    private var visualEventClearJob: Job? = null
    private var cardFlightsClearJob: Job? = null
    private var drawQueueJob: Job? = null
    private var instantNotifClearJob: Job? = null
    private var rouletteShotClearJob: Job? = null
    private var notificationClearJob: Job? = null
    private val pendingDrawQueue = ArrayDeque<CardDrawStep>()
    private val pendingInstantNotifs = mutableListOf<InstantSkillNotification>()
    private var lastObservedHandIds: Set<String> = emptySet()
    private var lastObservedHandCards: List<ArcanaCard> = emptyList()
    private var optimisticPlayTopCardId: String? = null
    private var optimisticPlayTimeMs: Long = 0L
    private var actionEventSeq = 0L
    private var expiredEffectSeq = 0L
    private var historySeq = 0L
    private var hostEngineState: EnCasaGameState? = null
    private val stateMutex = Mutex()
    private var lastCommittedRoomSnapshot: OnlineRoomSnapshot? = null
    private var isSubmittingAction = false
    private var presentationEventSeq = 0L
    private var lastSeenPresentationId = 0L
    private var lastSeenReactionId = 0L
    private var lastHandledRouletteKey: String? = null
    private var lastBotReactionMs = 0L
    private val reactionClearJobs = mutableMapOf<String, Job>()
    private var blockingPresentationUntilMs = 0L
    private var activeUnoRaceClock: ArcanaPaceController.UnoRaceClock? = null
    private val quienDaMasRevealShownAtMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val processedNonces = LinkedHashSet<String>()

    private fun recordProcessedNonce(nonce: String) {
        if (nonce.isBlank()) return
        processedNonces.remove(nonce)
        processedNonces.add(nonce)
        while (processedNonces.size > 500) {
            val it = processedNonces.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            } else break
        }
    }

    private fun latestRoomForCommit(fallback: OnlineRoomSnapshot): OnlineRoomSnapshot {
        val last = lastCommittedRoomSnapshot
        return if (last != null && last.roomCode == fallback.roomCode && last.version >= fallback.version) {
            last
        } else fallback
    }

    private fun markRoomCommitted(base: OnlineRoomSnapshot, state: EnCasaGameState, lastActionId: String?) {
        lastCommittedRoomSnapshot = base.copy(
            status = when (state.phase) {
                GamePhase.FINISHED -> OnlineRoomStatus.FINISHED
                else -> OnlineRoomStatus.PLAYING
            },
            version = base.version + 1,
            lastActionId = lastActionId ?: base.lastActionId
        )
    }

    init {
        viewModelScope.launch {
            repo.observeMyActiveRooms()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _uiState.update { it.copy(errorMessage = fsErr?.localizedMessage ?: "Error al buscar salas activas.") }
                }
                .collect { rooms ->
                    _uiState.update { it.copy(myActiveRooms = rooms) }
                }
        }
    }

    fun updateDisplayName(name: String) {
        _uiState.update { it.copy(displayName = name.take(24), errorMessage = null) }
    }

    fun updateAvatarColor(index: Int) {
        _uiState.update { it.copy(avatarColorIndex = index.coerceIn(0, 7)) }
    }

    fun updateMaxPlayers(max: Int) {
        _uiState.update { it.copy(maxPlayersToCreate = max.coerceIn(2, 8)) }
    }

    fun updateJoinCode(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(joinCodeInput = digits, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearInfo() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    fun createRoom() {
        val st = _uiState.value
        val name = st.displayName.trim().ifBlank { "Anfitrión" }
        val preferredCharId = settingsRepo.load().accountCharacterId
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.upsertUserProfile(name, st.avatarColorIndex)
            repo.createRoom(name, st.maxPlayersToCreate, st.avatarColorIndex, preferredCharId)
                .onSuccess { code ->
                    audio.play(ArcanaSfx.CONFIRM)
                    _uiState.update { it.copy(isBusy = false, infoMessage = "Sala $code creada. Comparte el código.") }
                    attachRoom(code)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "No se pudo crear la sala.") }
                }
        }
    }

    fun joinRoom(overrideCode: String? = null) {
        val st = _uiState.value
        val code = (overrideCode ?: st.joinCodeInput).trim()
        val name = st.displayName.trim().ifBlank { "Jugador" }
        val preferredCharId = settingsRepo.load().accountCharacterId
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.upsertUserProfile(name, st.avatarColorIndex)
            repo.joinRoom(code, name, st.avatarColorIndex, preferredCharId)
                .onSuccess { joinedCode ->
                    audio.play(ArcanaSfx.CONFIRM)
                    _uiState.update { it.copy(isBusy = false, joinCodeInput = "", infoMessage = "Conectado a la sala $joinedCode.") }
                    attachRoom(joinedCode)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "No se pudo entrar a la sala.") }
                }
        }
    }

    fun leaveCurrentRoom() {
        val room = _uiState.value.room ?: run {
            detachRoom()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repo.leaveOrCloseRoom(room)
            detachRoom()
            _uiState.update { it.copy(isBusy = false, infoMessage = "Saliste de la sala.") }
        }
    }

    fun addBot(difficulty: BotDifficulty) {
        val room = _uiState.value.room ?: return
        viewModelScope.launch {
            repo.addBotSeat(room, difficulty)
                .onSuccess { audio.play(ArcanaSfx.SELECT) }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.localizedMessage) } }
        }
    }

    fun setLocalPresenceConnected(connected: Boolean) {
        val room = _uiState.value.room ?: return
        viewModelScope.launch {
            repo.setPresenceConnected(room, connected)
        }
    }

    fun updateSeatCharacter(
        seatId: String,
        characterId: String,
        updatedName: String,
        onResult: (String?) -> Unit = {}
    ) {
        val room = _uiState.value.room ?: run {
            onResult("No hay sala activa.")
            return
        }
        viewModelScope.launch {
            repo.updateSeatCharacterTransactional(room.roomCode, seatId, characterId, updatedName)
                .onSuccess {
                    audio.play(ArcanaSfx.SELECT)
                    onResult(null)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "No se pudo cambiar el personaje."
                    _uiState.update { it.copy(errorMessage = msg) }
                    onResult(msg)
                }
        }
    }

    fun removeBot(botId: String) {
        val room = _uiState.value.room ?: return
        viewModelScope.launch {
            repo.removeBotSeat(room, botId)
                .onSuccess { audio.play(ArcanaSfx.DISCARD) }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.localizedMessage) } }
        }
    }

    fun startOnlineMatch(manualEndTurn: Boolean = false) {
        val room = _uiState.value.room ?: return
        if (room.hostUid != selfUid) return
        if (room.players.size < 2) {
            _uiState.update { it.copy(errorMessage = "Se necesitan al menos 2 jugadores (humanos o bots).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val (pickedSkills, _) = SkillSelectorEngine.drawRandom16(SkillLibrary.officialSlots(), emptySet())
            val players = room.players.map { seat ->
                Player(
                    id = seat.id,
                    name = seat.name,
                    type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                    difficulty = seat.difficulty,
                    isConnected = seat.connected,
                    characterId = seat.characterId.ifBlank { null }
                )
            }
            val startingIdx = kotlin.random.Random.nextInt(players.size.coerceAtLeast(1))
            val starterName = players.getOrNull(startingIdx)?.name ?: "Jugador 1"
            val started = ArcanaGameEngine.startNewGame(
                playersInput = players,
                selectedSkillSlots = pickedSkills,
                startingPlayerIndex = startingIdx,
                direction = TurnDirection.CLOCKWISE,
                manualEndTurnMode = manualEndTurn
            ).copy(
                phase = GamePhase.PLAYING,
                handRevealedForCurrentPlayer = true,
                lastEffectBanner = "Sorteo inicial: empieza $starterName"
            )
            val commitBase = latestRoomForCommit(room)
            repo.clearRoomHandCache(room.roomCode)
            repo.commitEngineState(commitBase, started, lastActionId = "start", forceWriteAllHands = true)
                .onSuccess {
                    hostEngineState = started
                    markRoomCommitted(commitBase, started, "start")
                    presentationEventSeq = 0L
                    lastSeenPresentationId = 0L
                    blockingPresentationUntilMs = 0L
                    activeUnoRaceClock = null
                    quienDaMasRevealShownAtMs.clear()
                    processedNonces.clear()
                    audio.play(ArcanaSfx.SHUFFLE)
                    _uiState.update { it.copy(isBusy = false, infoMessage = "¡Partida iniciada! Sorteo: empieza $starterName.") }
                    scheduleHostBotsIfNeeded()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "No se pudo iniciar la partida.") }
                }
        }
    }

    fun attachRoom(roomCode: String) {
        detachRoom()
        _uiState.update { it.copy(activeRoomCode = roomCode, errorMessage = null) }

        roomJob = viewModelScope.launch {
            repo.observeRoom(roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _uiState.update { it.copy(isConnected = false, errorMessage = fsErr?.localizedMessage ?: "Conexión interrumpida.") }
                }
                .collect { snap ->
                    if (snap == null) {
                        _uiState.update { it.copy(room = null, activeRoomCode = null, infoMessage = "La sala fue cerrada.") }
                        detachRoom()
                        return@collect
                    }
                    val prevSnap = _uiState.value.room
                    val wasHost = prevSnap?.hostUid == selfUid
                    val isHostNow = snap.hostUid == selfUid
                    val lastComm = lastCommittedRoomSnapshot
                    if (lastComm == null || lastComm.roomCode != snap.roomCode || snap.version >= lastComm.version) {
                        lastCommittedRoomSnapshot = snap
                    }
                    _uiState.update {
                        it.copy(
                            room = snap,
                            isConnected = true,
                            isBotThinking = snap.status == OnlineRoomStatus.PLAYING &&
                                snap.pendingProcedurePublic == null &&
                                snap.currentSeat?.isBot == true,
                            thinkingBotName = if (snap.status == OnlineRoomStatus.PLAYING &&
                                snap.pendingProcedurePublic == null &&
                                snap.currentSeat?.isBot == true
                            ) snap.currentSeat?.name.orEmpty() else ""
                        )
                    }

                    if (prevSnap != null && prevSnap.roomCode == snap.roomCode) {
                        handleOnlineTableTransitions(prevSnap, snap)
                        handleOnlineRouletteTransition(prevSnap, snap)
                    }

                    // Trigger authoritative online turn-transfer gate on seat change (with safe timeout clear)
                    val prevSeatId = prevSnap?.currentSeat?.id
                    val nextSeatId = snap.currentSeat?.id
                    if (prevSnap != null &&
                        prevSnap.roomCode == snap.roomCode &&
                        prevSnap.status == OnlineRoomStatus.PLAYING &&
                        snap.status == OnlineRoomStatus.PLAYING &&
                        prevSeatId != null && nextSeatId != null && prevSeatId != nextSeatId
                    ) {
                        val tr = TurnTransferState(
                            id = ++presentationEventSeq,
                            fromPlayerId = prevSeatId,
                            toPlayerId = nextSeatId,
                            direction = snap.direction,
                            activeColor = snap.activeColor,
                            durationMs = 760L
                        )
                        blockingPresentationUntilMs = maxOf(blockingPresentationUntilMs, System.currentTimeMillis() + tr.durationMs)
                        audio.play(ArcanaSfx.TURN_PASS)
                        _uiState.update { it.copy(activeTurnTransfer = tr) }
                        turnTransferClearJob?.cancel()
                        turnTransferClearJob = viewModelScope.launch {
                            try {
                                delay(tr.durationMs.coerceAtLeast(280L))
                            } finally {
                                _uiState.update { cur ->
                                    if (cur.activeTurnTransfer?.id == tr.id) cur.copy(activeTurnTransfer = null) else cur
                                }
                            }
                        }
                    }

                    // Trigger synchronized Mezcla Imperfecta table animation on ALL online clients
                    val mezclaCompleted = prevSnap != null &&
                        prevSnap.roomCode == snap.roomCode &&
                        prevSnap.pendingProcedurePublic?.type == PendingProcedureType.MEZCLA_IMPERFECTA &&
                        snap.pendingProcedurePublic == null
                    if (mezclaCompleted) {
                        val preLocked = prevSnap!!.players.associate { s -> s.id to prevSnap.lockedCards.count { it.ownerPlayerId == s.id } }
                        val preUnlocked = prevSnap.players.associate { s -> s.id to (s.handCount - (preLocked[s.id] ?: 0)).coerceAtLeast(0) }
                        val postUnlocked = snap.players.associate { s -> s.id to (s.handCount - (preLocked[s.id] ?: 0)).coerceAtLeast(0) }
                        val mezcla = MezclaImperfectaAnimState(
                            id = ++presentationEventSeq,
                            phase = MezclaImperfectaPhase.GATHER,
                            activatorId = prevSnap.pendingProcedurePublic?.activatorPlayerId.orEmpty(),
                            activatorName = prevSnap.players.find { it.id == prevSnap.pendingProcedurePublic?.activatorPlayerId }?.name ?: "Jugador",
                            preUnlockedCounts = preUnlocked,
                            postUnlockedCounts = postUnlocked,
                            lockedCounts = preLocked,
                            totalUnlockedCards = preUnlocked.values.sum()
                        )
                        blockingPresentationUntilMs = maxOf(blockingPresentationUntilMs, System.currentTimeMillis() + mezcla.totalDurationMs)
                        _uiState.update { it.copy(activeMezclaAnim = mezcla) }
                        mezclaAnimClearJob?.cancel()
                        mezclaAnimClearJob = viewModelScope.launch {
                            try {
                                audio.skillAudio.playMezclaGather("on_mz_g_${mezcla.id}")
                                delay(mezcla.gatherDurationMs)
                                _uiState.update { cur -> if (cur.activeMezclaAnim?.id == mezcla.id) cur.copy(activeMezclaAnim = mezcla.copy(phase = MezclaImperfectaPhase.SHUFFLE)) else cur }
                                audio.skillAudio.playMezclaShuffle("on_mz_s_${mezcla.id}")
                                delay(mezcla.shuffleDurationMs)
                                _uiState.update { cur -> if (cur.activeMezclaAnim?.id == mezcla.id) cur.copy(activeMezclaAnim = mezcla.copy(phase = MezclaImperfectaPhase.REDISTRIBUTE)) else cur }
                                audio.skillAudio.playMezclaRedistribute("on_mz_r_${mezcla.id}")
                                delay(mezcla.redistributeDurationMs)
                            } finally {
                                _uiState.update { cur ->
                                    if (cur.activeMezclaAnim?.id == mezcla.id) cur.copy(activeMezclaAnim = null) else cur
                                }
                            }
                        }
                    }

                    // Play Daltonismo Global expiry cue on online clients
                    val prevHadDalt = prevSnap?.activeEffects?.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL } == true
                    val nowHasDalt = snap.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL }
                    if (prevHadDalt && !nowHasDalt) {
                        audio.skillAudio.playDaltonismoEnd("on_dalt_end_${snap.turnNumber}")
                    }

                    // Consume authoritative shared presentation event once per monotonic id on EVERY client
                    val ev = snap.lastPresentationEvent
                    if (ev != null && ev.id > lastSeenPresentationId) {
                        lastSeenPresentationId = ev.id
                        if (ev.id > presentationEventSeq) presentationEventSeq = ev.id
                        val projectedPlayers = snap.players.map { seat ->
                            Player(
                                id = seat.id,
                                name = seat.name,
                                type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                                difficulty = seat.difficulty,
                                characterId = seat.characterId.ifBlank { null }
                            )
                        }
                        val anchorIdx = snap.players.indexOfFirst { it.uid == selfUid }.coerceAtLeast(0)
                        val uiPres = SkillPresentationBuilder.toUiState(ev, projectedPlayers, anchorIdx)
                        if (ev.playbackState == AnimationPlaybackState.BLOCKING) {
                            blockingPresentationUntilMs = maxOf(
                                blockingPresentationUntilMs,
                                System.currentTimeMillis() + ev.durationMs
                            )
                        }
                        enqueueOnlineInstantNotification(
                            InstantSkillNotification(
                                id = ++presentationEventSeq,
                                skillId = ev.skillId,
                                skillName = SkillLibrary.byId(ev.skillId).name,
                                activatorId = ev.activatorId,
                                activatorName = uiPres.activatorName,
                                activatorRelSeatIndex = uiPres.activatorRelSeatIndex,
                                targetId = ev.targetId,
                                targetName = uiPres.targetName,
                                targetRelSeatIndex = uiPres.targetRelSeatIndex,
                                colorParam = ev.colorParam,
                                durationMs = 3200L,
                                activatorCharacterId = uiPres.activatorCharacterId,
                                targetCharacterId = uiPres.targetCharacterId
                            )
                        )
                        recordOnlineHistory(
                            turnNumber = snap.turnNumber,
                            category = "HABILIDAD",
                            actorName = uiPres.activatorName,
                            message = "${SkillLibrary.byId(ev.skillId).name}: ${ev.headlineText}",
                            targetNames = listOfNotNull(uiPres.targetName),
                            eventKind = HistoryEventKind.SKILL_ACTIVATED
                        )
                        when (ev.skillId) {
                            SkillId.DIVIDE_Y_VENCERAS -> {
                                val arenaState = DivideArenaAnimState(
                                    id = ev.id,
                                    activatorId = ev.activatorId,
                                    activatorName = ev.activatorName,
                                    phase = DivideArenaPhase.DISINTEGRATING,
                                    selectedCount = ev.amount.coerceAtLeast(1),
                                    requiredCount = ev.amount.coerceAtLeast(1),
                                    durationMs = ev.durationMs
                                )
                                _uiState.update { it.copy(activeDivideArena = arenaState) }
                                divideArenaClearJob?.cancel()
                                divideArenaClearJob = viewModelScope.launch {
                                    delay(ev.durationMs)
                                    _uiState.update { cur ->
                                        if (cur.activeDivideArena?.id == arenaState.id) {
                                            cur.copy(activeDivideArena = null)
                                        } else cur
                                    }
                                }
                            }
                            SkillId.OJO_DE_SENU -> {
                                triggerOnlineOjoExchange(ev)
                            }
                            SkillId.ROTACION_DE_MAZOS -> {
                                val rotDir = when {
                                    snap.lastEffectBanner?.contains("Antihoraria", ignoreCase = true) == true -> TurnDirection.COUNTER_CLOCKWISE
                                    snap.lastEffectBanner?.contains("Horaria", ignoreCase = true) == true -> TurnDirection.CLOCKWISE
                                    else -> snap.direction
                                }
                                emitOnlineVisualEvent(
                                    VisualEvent(
                                        id = ++presentationEventSeq,
                                        type = VisualEventType.DECK_ROTATION,
                                        direction = rotDir,
                                        label = "Rotación de Mazos",
                                        durationMs = 1950L
                                    )
                                )
                                _uiState.update { it.copy(activeSkillPresentation = uiPres) }
                                presentationClearJob?.cancel()
                                presentationClearJob = viewModelScope.launch {
                                    delay(ev.durationMs)
                                    _uiState.update { cur ->
                                        if (cur.activeSkillPresentation?.id == uiPres.id) {
                                            cur.copy(activeSkillPresentation = null)
                                        } else cur
                                    }
                                }
                            }
                            else -> {
                                _uiState.update { it.copy(activeSkillPresentation = uiPres) }
                                presentationClearJob?.cancel()
                                presentationClearJob = viewModelScope.launch {
                                    delay(ev.durationMs)
                                    _uiState.update { cur ->
                                        if (cur.activeSkillPresentation?.id == uiPres.id) {
                                            cur.copy(activeSkillPresentation = null)
                                        } else cur
                                    }
                                }
                            }
                        }
                    }

                    // Consume synchronized reaction events (deduplicated, brief animated lifetime, max 1 per seat)
                    val incomingReaction = snap.lastReaction
                    if (incomingReaction != null && incomingReaction.id > lastSeenReactionId) {
                        val ageMs = System.currentTimeMillis() - incomingReaction.timestampMs
                        lastSeenReactionId = incomingReaction.id
                        if (ageMs < BotReactionPolicy.REACTION_DURATION_MS + 4000L) {
                            displayReaction(incomingReaction)
                        }
                    }

                    // Host coordinator listener (also handles seamless host transfer!)
                    if (isHostNow && (!wasHost || actionsJob == null)) {
                        attachHostCoordinator(snap)
                    } else if (!isHostNow && actionsJob != null) {
                        actionsJob?.cancel()
                        actionsJob = null
                    }
                }
        }

        handJob = viewModelScope.launch {
            repo.observeMyPrivateHand(roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { cards ->
                    lastObservedHandIds = lastObservedHandCards.map { it.id }.toSet()
                    lastObservedHandCards = cards
                    _uiState.update { it.copy(myPrivateHand = cards) }
                }
        }
    }

    private fun attachHostCoordinator(room: OnlineRoomSnapshot) {
        actionsJob?.cancel()
        viewModelScope.launch {
            if (hostEngineState == null && room.status == OnlineRoomStatus.PLAYING) {
                repo.loadHostEngineState(room.roomCode).onSuccess { loaded ->
                    hostEngineState = loaded
                    scheduleHostBotsIfNeeded()
                }
            }
        }
        actionsJob = viewModelScope.launch {
            repo.observePendingActions(room.roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { pending ->
                    for (cmd in pending) {
                        processActionAsHost(cmd)
                    }
                }
        }
    }

    private suspend fun processActionAsHost(cmd: OnlineActionCommand) {
        if (cmd.status != "PENDING") return
        val resultToFollow = stateMutex.withLock {
            val room = _uiState.value.room ?: return@withLock false
            if (room.hostUid != selfUid) return@withLock false
            if (cmd.clientNonce in processedNonces) {
                repo.markActionStatus(room.roomCode, cmd.id, "PROCESSED")
                return@withLock false
            }
            val curr = hostEngineState ?: run {
                repo.loadHostEngineState(room.roomCode).getOrNull()?.also { hostEngineState = it }
            } ?: return@withLock false

            if (curr.phase == GamePhase.FINISHED) {
                repo.markActionStatus(room.roomCode, cmd.id, "REJECTED", "La partida ya finalizó.")
                return@withLock false
            }

            val actorSeat = room.players.find { it.uid == cmd.actorUid } ?: run {
                repo.markActionStatus(room.roomCode, cmd.id, "REJECTED", "Jugador no pertenece a la sala.")
                return@withLock false
            }

            val isTurnOwner = curr.currentPlayer?.id == actorSeat.id
            val isPlayingTurn = curr.phase == GamePhase.PLAYING && isTurnOwner
            val proc = curr.pendingProcedure
            val isResponder = proc != null && (
                proc.currentResponderId == actorSeat.id ||
                    (proc.revealReady && proc.activatorPlayerId == actorSeat.id) ||
                    (proc.type == PendingProcedureType.CHOOSE_COLOR_WHEEL && proc.activatorPlayerId == actorSeat.id)
                )
            fun isProc(expected: PendingProcedureType): Boolean =
                curr.phase == GamePhase.PROCEDURE_PAUSED && isResponder && proc?.type == expected

            val nextState = when (cmd.actionType) {
                OnlineActionType.PLAY_CARDS -> if (isPlayingTurn) ArcanaGameEngine.playCards(curr, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.NORMAL_DRAW -> if (isPlayingTurn) ArcanaGameEngine.normalDraw(curr, 1) else curr
                OnlineActionType.END_TURN -> if (isPlayingTurn) ArcanaGameEngine.passOrEndTurn(curr) else curr
                OnlineActionType.BEGGAR_TRANSFER -> if (isPlayingTurn && cmd.targetId != null && !cmd.cardIds.isNullOrEmpty()) {
                    val requestedIds = cmd.cardIds.distinct()
                    val isOpaqueSelection = requestedIds.all { it.startsWith("opaque_") }
                    val resolvedIds = if (isOpaqueSelection) {
                        val donor = curr.players.find { it.id == cmd.targetId }
                        val unlocked = donor?.hand?.filterNot { curr.isCardLocked(it.id) }.orEmpty()
                        unlocked.shuffled().take(requestedIds.size).map { it.id }
                    } else {
                        requestedIds
                    }
                    if (resolvedIds.isNotEmpty()) ArcanaGameEngine.beggarReceiveCards(curr, cmd.targetId, resolvedIds) else curr
                } else curr
                OnlineActionType.RESOLVE_COLOR_WHEEL -> if (isProc(PendingProcedureType.CHOOSE_COLOR_WHEEL) && cmd.color != null) ArcanaGameEngine.resolveColorWheel(curr, cmd.color) else curr
                OnlineActionType.RESOLVE_VINCULO -> if (isProc(PendingProcedureType.VINCULO_DE_SANGRE) && cmd.targetId != null) ArcanaGameEngine.resolveVinculoDeSangre(curr, cmd.targetId) else curr
                OnlineActionType.RESOLVE_BUSQUEDA -> if (isProc(PendingProcedureType.BUSQUEDA_COLORIDA) && cmd.color != null && cmd.targetId != null) ArcanaGameEngine.resolveBusquedaColorida(curr, cmd.color, cmd.targetId) else curr
                OnlineActionType.RESOLVE_ROTACION -> if (isProc(PendingProcedureType.ROTACION_DE_MAZOS) && cmd.direction != null) ArcanaGameEngine.resolveRotacionDeMazos(curr, cmd.direction) else curr
                OnlineActionType.RESOLVE_DIVIDE -> if (isProc(PendingProcedureType.DIVIDE_Y_VENCERAS)) ArcanaGameEngine.resolveDivideYVenceras(curr, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.SELECT_OJO_TARGET -> if (isProc(PendingProcedureType.OJO_DE_SENU) && cmd.targetId != null) ArcanaGameEngine.selectOjoDeSenuTarget(curr, cmd.targetId) else curr
                OnlineActionType.RESOLVE_OJO_EXCHANGE -> if (isProc(PendingProcedureType.OJO_DE_SENU)) {
                    val giveIds = cmd.cardIds.orEmpty().distinct()
                    val explicitStealIds = listOfNotNull(cmd.targetId, cmd.secondTargetId).distinct()
                    val stealIds = if (explicitStealIds.isNotEmpty() || giveIds.isEmpty()) {
                        explicitStealIds
                    } else {
                        // Online clients cannot view the target's private hand; select matching count blindly on host.
                        val targetHand = curr.players.find { it.id == proc?.targetPlayerId }
                            ?.hand
                            ?.filterNot { curr.isCardLocked(it.id) }
                            .orEmpty()
                        if (targetHand.size >= giveIds.size) {
                            targetHand.shuffled().take(giveIds.size).map { it.id }
                        } else emptyList()
                    }
                    ArcanaGameEngine.resolveOjoDeSenuExchange(curr, stealIds, giveIds)
                } else curr
                OnlineActionType.RESOLVE_BAJO_CERO -> if (isProc(PendingProcedureType.BAJO_CERO) && cmd.targetId != null) ArcanaGameEngine.resolveBajoCero(curr, cmd.targetId) else curr
                OnlineActionType.SUBMIT_MALA_SELECCION_COLOR -> if (isProc(PendingProcedureType.MALA_SELECCION) && cmd.color != null) ArcanaGameEngine.submitMalaSeleccionActivatorColor(curr, cmd.color) else curr
                OnlineActionType.SUBMIT_MALA_SELECCION_CARD -> if (isProc(PendingProcedureType.MALA_SELECCION)) ArcanaGameEngine.submitMalaSeleccionCard(curr, actorSeat.id, cmd.cardIds?.firstOrNull() ?: "NONE") else curr
                OnlineActionType.RESOLVE_COLOR_PROHIBIDO -> if (isProc(PendingProcedureType.COLOR_PROHIBIDO) && cmd.color != null) ArcanaGameEngine.resolveColorProhibido(curr, cmd.color) else curr
                OnlineActionType.RESOLVE_MEZCLA -> if (isProc(PendingProcedureType.MEZCLA_IMPERFECTA)) ArcanaGameEngine.resolveMezclaImperfecta(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.RESOLVE_MENDIGO -> if (isProc(PendingProcedureType.MALDICION_DEL_MENDIGO) && cmd.targetId != null) ArcanaGameEngine.resolveMaldicionDelMendigo(curr, cmd.targetId) else curr
                OnlineActionType.SET_ROULETTE_STARTER -> if (isProc(PendingProcedureType.RULETA_RUSA) && cmd.targetId != null) ArcanaGameEngine.setRouletteStarter(curr, cmd.targetId) else curr
                OnlineActionType.FIRE_ROULETTE -> if (isProc(PendingProcedureType.RULETA_RUSA) && cmd.targetId != null) ArcanaGameEngine.fireRoulette(curr, cmd.targetId) else curr
                OnlineActionType.RESOLVE_EL_ULTIMO -> if (isProc(PendingProcedureType.EL_ULTIMO) && cmd.targetId != null) ArcanaGameEngine.resolveElUltimo(curr, cmd.targetId, cmd.secondTargetId) else curr
                OnlineActionType.SUBMIT_QUIEN_DA_MAS -> if (isProc(PendingProcedureType.QUIEN_DA_MAS)) ArcanaGameEngine.submitQuienDaMas(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.SUBMIT_MENTIRA_SETUP -> if (isProc(PendingProcedureType.LA_ULTIMA_MENTIRA) && cmd.targetId != null && cmd.color != null) ArcanaGameEngine.submitMentiraSetup(curr, cmd.targetId, cmd.color) else curr
                OnlineActionType.SUBMIT_MENTIRA_SELECT_CARD -> if (isProc(PendingProcedureType.LA_ULTIMA_MENTIRA) && !cmd.cardIds.isNullOrEmpty()) ArcanaGameEngine.submitMentiraSelectCard(curr, cmd.cardIds.first()) else curr
                OnlineActionType.SUBMIT_MENTIRA_DECLARE_COLOR -> if (isProc(PendingProcedureType.LA_ULTIMA_MENTIRA) && cmd.color != null) ArcanaGameEngine.submitMentiraDeclareColor(curr, cmd.color) else curr
                OnlineActionType.SUBMIT_MENTIRA_CLAIM -> if (isProc(PendingProcedureType.LA_ULTIMA_MENTIRA) && cmd.flag != null) ArcanaGameEngine.submitMentiraClaim(curr, cmd.flag) else curr
                OnlineActionType.RESOLVE_MENTIRA -> if (isProc(PendingProcedureType.LA_ULTIMA_MENTIRA) && cmd.flag != null) ArcanaGameEngine.resolveLaUltimaMentira(curr, cmd.flag) else curr
                OnlineActionType.SELECT_JUICIO_PLAYERS -> if (isProc(PendingProcedureType.JUICIO_FINAL) && cmd.targetId != null && cmd.secondTargetId != null) ArcanaGameEngine.selectJuicioPlayers(curr, cmd.targetId, cmd.secondTargetId) else curr
                OnlineActionType.SUBMIT_JUICIO_CHOICE -> if (isProc(PendingProcedureType.JUICIO_FINAL) && cmd.flag != null) ArcanaGameEngine.submitJuicioChoice(curr, actorSeat.id, cmd.flag) else curr
                OnlineActionType.RESOLVE_DOMO -> if (isProc(PendingProcedureType.DOMO_IMPENETRABLE) && cmd.targetId != null) ArcanaGameEngine.resolveDomoImpenetrable(curr, cmd.targetId) else curr
                OnlineActionType.START_GOLPE_CADENA -> if (isProc(PendingProcedureType.GOLPE_EN_CADENA) && cmd.direction != null) ArcanaGameEngine.startGolpeEnCadena(curr, cmd.direction) else curr
                OnlineActionType.STEP_GOLPE_CADENA -> if (isProc(PendingProcedureType.GOLPE_EN_CADENA) && cmd.flag != null) ArcanaGameEngine.stepGolpeEnCadena(curr, cmd.flag) else curr
                OnlineActionType.SUBMIT_EL_MAS_AMADO_VOTE -> if (isProc(PendingProcedureType.EL_MAS_AMADO) && cmd.targetId != null) ArcanaGameEngine.submitElMasAmadoVote(curr, actorSeat.id, cmd.targetId) else curr
                OnlineActionType.RESOLVE_MALA_FORTUNA -> if (isProc(PendingProcedureType.MALA_FORTUNA) && cmd.targetId != null) ArcanaGameEngine.resolveMalaFortuna(curr, cmd.targetId) else curr
                OnlineActionType.SELECT_CADENAS_TARGET -> if (isProc(PendingProcedureType.CADENAS_PERPETUAS) && cmd.targetId != null) ArcanaGameEngine.selectCadenasTarget(curr, cmd.targetId) else curr
                OnlineActionType.RESOLVE_CADENAS_LOCK -> if (isProc(PendingProcedureType.CADENAS_PERPETUAS)) ArcanaGameEngine.resolveCadenasPerpetuasLockCards(curr, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.SUBMIT_EQUILIBRIO_CHOICE -> if (isProc(PendingProcedureType.EQUILIBRIO_PERFECTO)) ArcanaGameEngine.submitEquilibrioPerfectoChoice(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
                OnlineActionType.RESOLVE_SACRIFICIO -> {
                    val turns = cmd.cardIds?.firstOrNull()?.toIntOrNull()
                    if (isProc(PendingProcedureType.SACRIFICIO) && turns != null && turns in 1..3) {
                        ArcanaGameEngine.resolveSacrificio(curr, turns)
                    } else curr
                }
                OnlineActionType.ACK_PROCEDURE_REVEAL -> if (isResponder && proc?.revealReady == true) ArcanaGameEngine.acknowledgeProcedureReveal(curr) else curr
                OnlineActionType.REGISTER_UNO_RESPONSE -> if (curr.phase == GamePhase.PROCEDURE_PAUSED && proc?.type == PendingProcedureType.EL_ULTIMO) {
                    ArcanaGameEngine.registerUnoResponse(curr, actorSeat.id)
                } else curr
            }

            if (nextState == curr) {
                recordProcessedNonce(cmd.clientNonce)
                repo.markActionStatus(room.roomCode, cmd.id, "REJECTED", nextState.lastEffectBanner ?: "Acción inválida.")
                return@withLock false
            }

            // Auto-skip device pass veil in Online mode (each player has their own device!)
            val normalized = if (nextState.phase == GamePhase.AWAITING_PASS_DEVICE) {
                nextState.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
            } else nextState
            val sharedEv = buildHostPresentation(curr, normalized)
            val commitBase = latestRoomForCommit(room)
            val commitRes = repo.commitEngineState(commitBase, normalized, lastActionId = cmd.id, presentationEvent = sharedEv)
            if (commitRes.isSuccess) {
                hostEngineState = normalized
                markRoomCommitted(commitBase, normalized, cmd.id)
                recordProcessedNonce(cmd.clientNonce)
                repo.markActionStatus(room.roomCode, cmd.id, "PROCESSED")
                maybeBroadcastBotReaction(room.roomCode, curr, normalized)
                audio.play(if (normalized.phase == GamePhase.FINISHED) ArcanaSfx.VICTORY else ArcanaSfx.PLAY_CARD)
                true
            } else {
                _uiState.update {
                    it.copy(errorMessage = commitRes.exceptionOrNull()?.localizedMessage ?: "No se pudo sincronizar la jugada.")
                }
                false
            }
        }
        if (resultToFollow) {
            scheduleHostBotsIfNeeded()
        }
    }

    private fun buildHostPresentation(prev: EnCasaGameState, next: EnCasaGameState): SharedPresentationEvent? {
        val nextId = maxOf(presentationEventSeq, lastSeenPresentationId) + 1L
        val ev = SkillPresentationBuilder.buildSharedEvent(prev, next, nextId) ?: return null
        presentationEventSeq = nextId
        if (ev.playbackState == AnimationPlaybackState.BLOCKING) {
            blockingPresentationUntilMs = maxOf(
                blockingPresentationUntilMs,
                System.currentTimeMillis() + ev.durationMs
            )
        }
        return ev
    }

    private suspend fun awaitBlockingPresentation() {
        while (true) {
            val remaining = blockingPresentationUntilMs - System.currentTimeMillis()
            if (remaining <= 0L) break
            delay(remaining.coerceAtMost(120L))
        }
    }

    private fun scheduleHostBotsIfNeeded() {
        if (botJob?.isActive == true) return
        botJob = viewModelScope.launch {
            var safety = 0
            while (safety++ < 64) {
                val room = _uiState.value.room ?: break
                if (room.hostUid != selfUid || room.status != OnlineRoomStatus.PLAYING) break
                val g = hostEngineState ?: break
                if (g.phase == GamePhase.FINISHED) break

                if (g.phase == GamePhase.PROCEDURE_PAUSED) {
                    val proc = g.pendingProcedure ?: break
                    if (proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.revealReady) {
                        quienDaMasRevealShownAtMs.putIfAbsent(proc.id, System.currentTimeMillis())
                    }
                    if (proc.type == PendingProcedureType.EL_ULTIMO && proc.unoRaceActive && !proc.revealReady) {
                        val clock = activeUnoRaceClock?.takeIf { it.procId == proc.id }
                            ?: ArcanaPaceController.UnoRaceClock(procId = proc.id).also { activeUnoRaceClock = it }
                        val (botPlayer, remainingMs) = clock.nextBotDeadline(g) ?: break
                        if (remainingMs > 0L) {
                            delay(minOf(remainingMs, 60L))
                            continue
                        }
                        val committed = stateMutex.withLock {
                            val latest = hostEngineState ?: return@withLock false
                            val latestRoom = _uiState.value.room ?: return@withLock false
                            val latestProc = latest.pendingProcedure ?: return@withLock false
                            if (latestProc.id != proc.id || latestProc.type != PendingProcedureType.EL_ULTIMO || latestProc.revealReady) return@withLock false
                            if (botPlayer.id in latestProc.unoResponseOrder) return@withLock true
                            val updated = ArcanaGameEngine.registerUnoResponse(latest, botPlayer.id)
                            if (updated == latest) return@withLock false
                            val sharedEv = buildHostPresentation(latest, updated)
                            val commitBase = latestRoomForCommit(latestRoom)
                            val res = repo.commitEngineState(commitBase, updated, presentationEvent = sharedEv)
                            if (res.isSuccess) {
                                hostEngineState = updated
                                markRoomCommitted(commitBase, updated, null)
                                if (updated.pendingProcedure?.type != PendingProcedureType.EL_ULTIMO) {
                                    activeUnoRaceClock = null
                                }
                                true
                            } else false
                        }
                        if (committed) continue
                        break
                    } else if (activeUnoRaceClock != null) {
                        activeUnoRaceClock = null
                    }
                    val responder = if (proc.revealReady) {
                        g.players.find { it.id == proc.activatorPlayerId }
                    } else {
                        g.players.find { it.id == proc.currentResponderId }
                    }
                    if (responder?.type == PlayerType.BOT) {
                        val gsNow = settingsRepo.load()
                        // Match En Casa: Ruleta Rusa fires after unified suspense delay; other bots think concurrently with animations
                        val waitMs = if (proc.type == PendingProcedureType.RULETA_RUSA && proc.step == 1 && !proc.revealReady) {
                            ArcanaPaceController.botRouletteSuspenseMs(responder.difficulty, gsNow)
                        } else {
                            ArcanaPaceController.botThinkDelayMs(responder.difficulty, gsNow)
                        }
                        delay(waitMs)
                        if (proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.revealReady) {
                            val shownAt = quienDaMasRevealShownAtMs.getOrPut(proc.id) { System.currentTimeMillis() }
                            val minRem = ArcanaPaceController.QUIEN_DA_MAS_REVEAL_MIN_MS - (System.currentTimeMillis() - shownAt)
                            if (minRem > 0L) delay(minRem)
                        }
                        awaitBlockingPresentation()
                        val outcome = stateMutex.withLock {
                            val latest = hostEngineState ?: return@withLock -1
                            val latestRoom = _uiState.value.room ?: return@withLock -1
                            val latestProc = latest.pendingProcedure ?: return@withLock 0
                            if (latestProc.id != proc.id || latestProc.step != proc.step) return@withLock 0
                            var next = ArcanaBotEngine.resolveBotProcedureStep(latest)
                            if (next == latest) {
                                next = ArcanaGameEngine.acknowledgeProcedureReveal(
                                    latest.copy(pendingProcedure = latestProc.copy(revealReady = true))
                                )
                            }
                            if (next == latest) return@withLock -1
                            val norm = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                                next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                            } else next
                            val sharedEv = buildHostPresentation(latest, norm)
                            val commitBase = latestRoomForCommit(latestRoom)
                            val res = repo.commitEngineState(commitBase, norm, presentationEvent = sharedEv)
                            if (res.isSuccess) {
                                hostEngineState = norm
                                markRoomCommitted(commitBase, norm, null)
                                val isOjoTargetPicked = latestProc.type == PendingProcedureType.OJO_DE_SENU &&
                                    latestProc.step == 0 && norm.pendingProcedure?.step == 1
                                if (isOjoTargetPicked) 2 else if (ArcanaPaceController.isImportantEvent(latest, norm)) 3 else 1
                            } else -1
                        }
                        if (outcome == -1) break
                        val postGs = settingsRepo.load()
                        if (outcome == 2) delay(ArcanaPaceController.ojoScoutBeatMs(postGs))
                        if (outcome > 0) delay(ArcanaPaceController.botPostActionPauseMs(postGs, outcome == 3))
                        continue
                    }
                    break
                } else if (activeUnoRaceClock != null) {
                    activeUnoRaceClock = null
                }

                val active = g.currentPlayer
                if (g.phase == GamePhase.PLAYING && active?.type == PlayerType.BOT) {
                    // Think concurrently with non-decision animations (matches En Casa — zero double wait!)
                    val waitMs = ArcanaPaceController.botThinkDelayMs(active.difficulty, settingsRepo.load())
                    delay(waitMs)
                    awaitBlockingPresentation()
                    val stepResult = stateMutex.withLock {
                        val latest = hostEngineState ?: return@withLock null
                        if (latest.phase != GamePhase.PLAYING || latest.currentPlayer?.id != active.id) return@withLock emptyList()
                        val steps = ArcanaBotEngine.performBotTurnSteps(latest)
                        if (steps.isEmpty()) {
                            val fallback = ArcanaGameEngine.passOrEndTurn(latest, forceSystemSkip = true)
                            if (fallback == latest) return@withLock null
                            listOf(ArcanaBotEngine.BotTurnStep(fallback, ArcanaBotEngine.BotStepKind.PASS))
                        } else steps
                    } ?: break
                    if (stepResult.isEmpty()) continue
                    var failed = false
                    var lastImportant = false
                    for ((idx, step) in stepResult.withIndex()) {
                        if (idx > 0) {
                            val prevStep = stepResult[idx - 1]
                            delay(ArcanaPaceController.botStepPauseMs(prevStep.kind, settingsRepo.load()))
                            awaitBlockingPresentation()
                        }
                        val ok = stateMutex.withLock {
                            val latest = hostEngineState ?: return@withLock false
                            val latestRoom = _uiState.value.room ?: return@withLock false
                            if (latest.phase != GamePhase.PLAYING || latest.currentPlayer?.id != active.id) return@withLock false
                            val next = step.state
                            val norm = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                                next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                            } else next
                            val sharedEv = buildHostPresentation(latest, norm)
                            val commitBase = latestRoomForCommit(latestRoom)
                            val res = repo.commitEngineState(commitBase, norm, presentationEvent = sharedEv)
                            if (res.isSuccess) {
                                hostEngineState = norm
                                markRoomCommitted(commitBase, norm, null)
                                maybeBroadcastBotReaction(latestRoom.roomCode, latest, norm)
                                lastImportant = ArcanaPaceController.isImportantEvent(latest, norm)
                                true
                            } else false
                        }
                        if (!ok) {
                            failed = true
                            break
                        }
                    }
                    if (failed) break
                    delay(ArcanaPaceController.botPostActionPauseMs(settingsRepo.load(), lastImportant))
                    continue
                }
                break
            }
        }
    }

    // ---------------- PUBLIC ACTION SENDERS ----------------

    fun sendAction(
        type: OnlineActionType,
        cardIds: List<String>? = null,
        targetId: String? = null,
        secondTargetId: String? = null,
        color: CardColor? = null,
        direction: TurnDirection? = null,
        flag: Boolean? = null
    ) {
        val st = _uiState.value
        val room = st.room ?: return
        val bypassAnimGate = type == OnlineActionType.REGISTER_UNO_RESPONSE ||
            type == OnlineActionType.FIRE_ROULETTE ||
            type == OnlineActionType.ACK_PROCEDURE_REVEAL
        if (!bypassAnimGate) {
            if (isSubmittingAction || st.activeTurnTransfer != null || st.activeMezclaAnim != null) {
                return
            }
            isSubmittingAction = true
        }
        // Optimistic local card flight so sender sees their own card fly immediately with zero perceived lag
        if (type == OnlineActionType.PLAY_CARDS && !cardIds.isNullOrEmpty()) {
            val selfSeat = room.players.find { it.uid == selfUid }
            val playedCards = cardIds.mapNotNull { cid -> st.myPrivateHand.find { it.id == cid } }
            val topPlayed = playedCards.lastOrNull()
            if (selfSeat != null && topPlayed != null) {
                val gs = settingsRepo.load()
                optimisticPlayTopCardId = topPlayed.id
                optimisticPlayTimeMs = System.currentTimeMillis()
                audio.play(cardSfxFor(topPlayed))
                emitOnlineVisualEvent(
                    VisualEvent(
                        id = 0L,
                        type = VisualEventType.CARD_PLAYED,
                        actorId = selfSeat.id,
                        actorName = selfSeat.name,
                        card = topPlayed,
                        color = topPlayed.color ?: room.activeColor,
                        amount = playedCards.size.coerceIn(1, 4),
                        label = if (playedCards.size > 1) "${playedCards.size}× ${topPlayed.number}" else topPlayed.displayTitle(),
                        durationMs = gs.cardAnimMs.coerceIn(480L, 950L)
                    )
                )
            }
        }
        viewModelScope.launch {
            try {
                if (type != OnlineActionType.PLAY_CARDS) {
                    audio.play(ArcanaSfx.SELECT)
                }
                repo.submitAction(room, type, cardIds, targetId, secondTargetId, color, direction, flag)
                    .onFailure { err ->
                        optimisticPlayTopCardId = null
                        _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "No se pudo enviar la acción.") }
                    }
            } finally {
                if (!bypassAnimGate) {
                    isSubmittingAction = false
                }
            }
        }
    }

    fun sendReaction(type: ReactionType) {
        val room = _uiState.value.room ?: return
        val selfSeat = room.players.find { it.uid == selfUid } ?: return
        val now = System.currentTimeMillis()
        val id = maxOf(now, lastSeenReactionId + 1L)
        val event = PlayerReactionEvent(
            id = id,
            playerId = selfSeat.id,
            playerName = selfSeat.name,
            reaction = type,
            timestampMs = now
        )
        lastSeenReactionId = id
        displayReaction(event)
        viewModelScope.launch {
            repo.sendReaction(room.roomCode, event)
        }
    }

    private fun maybeBroadcastBotReaction(roomCode: String, prev: EnCasaGameState, next: EnCasaGameState) {
        val now = System.currentTimeMillis()
        val event = BotReactionPolicy.maybePickReaction(
            prev = prev,
            next = next,
            lastGlobalBotReactionMs = lastBotReactionMs,
            nowMs = now,
            eventId = maxOf(now, lastSeenReactionId + 1L)
        ) ?: return
        lastBotReactionMs = now
        lastSeenReactionId = event.id
        displayReaction(event)
        viewModelScope.launch {
            repo.sendReaction(roomCode, event)
        }
    }

    private fun displayReaction(event: PlayerReactionEvent) {
        reactionClearJobs[event.playerId]?.cancel()
        _uiState.update { cur ->
            cur.copy(activeReactions = cur.activeReactions + (event.playerId to event))
        }
        reactionClearJobs[event.playerId] = viewModelScope.launch {
            try {
                delay(BotReactionPolicy.REACTION_DURATION_MS)
            } finally {
                _uiState.update { cur ->
                    val existing = cur.activeReactions[event.playerId]
                    if (existing?.id == event.id) {
                        cur.copy(activeReactions = cur.activeReactions - event.playerId)
                    } else cur
                }
                reactionClearJobs.remove(event.playerId)
            }
        }
    }

    private fun emitOnlineVisualEvent(event: VisualEvent) {
        val gs = settingsRepo.load()
        if (!gs.animationsEnabled) return
        visualEventClearJob?.cancel()
        val stamped = if (event.id == 0L) event.copy(id = ++presentationEventSeq) else event
        _uiState.update { it.copy(activeVisualEvent = stamped) }
        visualEventClearJob = viewModelScope.launch {
            try {
                delay(stamped.durationMs.coerceIn(500L, 4500L))
            } finally {
                _uiState.update { cur ->
                    if (cur.activeVisualEvent?.id == stamped.id) cur.copy(activeVisualEvent = null) else cur
                }
            }
        }
    }

    private fun emitOnlineCardFlights(flights: List<VisualEvent>, durationMs: Long) {
        val gs = settingsRepo.load()
        if (!gs.animationsEnabled || flights.isEmpty()) return
        cardFlightsClearJob?.cancel()
        val stamped = flights.map { f -> if (f.id == 0L) f.copy(id = ++presentationEventSeq) else f }
        val flightIds = stamped.map { it.id }.toSet()
        _uiState.update { it.copy(activeCardFlights = stamped) }
        cardFlightsClearJob = viewModelScope.launch {
            try {
                delay(durationMs.coerceIn(600L, 2800L))
            } finally {
                _uiState.update { cur ->
                    if (cur.activeCardFlights.any { it.id in flightIds }) cur.copy(activeCardFlights = emptyList()) else cur
                }
            }
        }
    }

    private fun triggerOnlineOjoExchange(ev: SharedPresentationEvent) {
        val gs = settingsRepo.load()
        if (!gs.animationsEnabled) return
        val targetId = ev.targetId ?: return
        val durationMs = ArcanaPaceController.scaledDuration(3200L, gs, minMs = 2000L, maxMs = 4200L)
        val anim = OjoDeSenuExchangeAnimState(
            id = ev.id,
            activatorId = ev.activatorId,
            activatorName = ev.activatorName,
            targetId = targetId,
            targetName = ev.targetName ?: "Jugador",
            exchangeCount = ev.amount.coerceAtLeast(1),
            durationMs = durationMs
        )
        blockingPresentationUntilMs = maxOf(blockingPresentationUntilMs, System.currentTimeMillis() + durationMs)
        _uiState.update { it.copy(activeOjoExchange = anim) }
        ojoExchangeClearJob?.cancel()
        ojoExchangeClearJob = viewModelScope.launch {
            try {
                delay(durationMs)
            } finally {
                _uiState.update { cur ->
                    if (cur.activeOjoExchange?.id == anim.id) cur.copy(activeOjoExchange = null) else cur
                }
            }
        }
    }

    private fun showOnlineNotification(message: String?) {
        val clean = message?.trim().orEmpty()
        if (clean.isBlank()) return
        notificationClearJob?.cancel()
        _uiState.update { it.copy(activeNotification = clean) }
        notificationClearJob = viewModelScope.launch {
            try {
                delay(ArcanaTiming.readingDurationMs(clean).coerceIn(2800L, 6500L))
            } finally {
                _uiState.update { cur ->
                    if (cur.activeNotification == clean) cur.copy(activeNotification = null) else cur
                }
            }
        }
    }

    private fun enqueueOnlineInstantNotification(notif: InstantSkillNotification) {
        val gs = settingsRepo.load()
        if (!gs.animationsEnabled) return
        pendingInstantNotifs.removeAll { it.skillId == notif.skillId && it.activatorId == notif.activatorId }
        pendingInstantNotifs.add(notif)
        while (pendingInstantNotifs.size > 3) pendingInstantNotifs.removeAt(0)
        val snapshot = pendingInstantNotifs.toList()
        _uiState.update {
            it.copy(
                activeInstantNotification = snapshot.lastOrNull(),
                activeInstantNotifications = snapshot
            )
        }
        instantNotifClearJob?.cancel()
        instantNotifClearJob = viewModelScope.launch {
            while (pendingInstantNotifs.isNotEmpty()) {
                val head = pendingInstantNotifs.first()
                delay(head.durationMs.coerceIn(1800L, 4200L))
                pendingInstantNotifs.removeAll { it.id == head.id }
                val remaining = pendingInstantNotifs.toList()
                _uiState.update { cur ->
                    cur.copy(
                        activeInstantNotification = remaining.lastOrNull(),
                        activeInstantNotifications = remaining
                    )
                }
            }
        }
    }

    private fun cardSfxFor(card: ArcanaCard): ArcanaSfx = when {
        card.kind == CardKind.SPECIAL -> card.skillSlotNumber?.let { SkillId.fromSlot(it) }?.let { audio.sfxForSkill(it) } ?: ArcanaSfx.SKILL_ACTIVATE
        card.kind == CardKind.REVERSE -> ArcanaSfx.REVERSE
        card.kind == CardKind.SKIP -> ArcanaSfx.PENALTY
        else -> ArcanaSfx.TABLE_HIT
    }

    private fun recordOnlineHistory(
        turnNumber: Int,
        category: String,
        actorName: String,
        message: String,
        targetNames: List<String> = emptyList(),
        eventKind: HistoryEventKind? = null
    ) {
        if (message.isBlank()) return
        val entry = HistoryEntry(
            id = "on_hist_${++historySeq}",
            turnNumber = turnNumber,
            category = category,
            actorName = actorName,
            message = message,
            timestampMs = System.currentTimeMillis(),
            targetNames = targetNames,
            eventKind = eventKind
        )
        _uiState.update { cur ->
            val updated = (cur.publicHistory + entry).takeLast(60)
            cur.copy(publicHistory = updated)
        }
    }

    private fun enqueueOnlineSequentialCardDraws(
        steps: List<CardDrawStep>,
        initialCounts: Map<String, Int>,
        initialDrawPileSize: Int,
        hiddenIds: Set<String>
    ) {
        if (steps.isEmpty()) return
        val wasRunning = drawQueueJob?.isActive == true
        pendingDrawQueue.addAll(steps)
        _uiState.update { st ->
            val mergedCounts = (st.drawSeatCountsOverride ?: emptyMap()).toMutableMap()
            initialCounts.forEach { (pid, count) ->
                if (pid !in mergedCounts) mergedCounts[pid] = count
            }
            st.copy(
                drawSeatCountsOverride = mergedCounts,
                drawPileCountOverride = st.drawPileCountOverride ?: initialDrawPileSize,
                hiddenHandCardIds = st.hiddenHandCardIds + hiddenIds,
                isDrawSequenceActive = true
            )
        }
        if (wasRunning) return

        drawQueueJob = viewModelScope.launch {
            try {
                while (pendingDrawQueue.isNotEmpty()) {
                    val step = pendingDrawQueue.removeFirst()
                    val gs = settingsRepo.load()
                    if (!gs.animationsEnabled) {
                        pendingDrawQueue.clear()
                        break
                    }
                    if (step.playPenaltySfx) audio.play(ArcanaSfx.PENALTY)
                    audio.play(ArcanaSfx.DRAW)
                    _uiState.update { it.copy(activeCardDraw = step, isDrawSequenceActive = true) }
                    delay(step.durationMs.coerceIn(220L, 1200L))
                    _uiState.update { st ->
                        val updatedCounts = (st.drawSeatCountsOverride ?: emptyMap()).toMutableMap()
                        val seatMax = st.room?.players?.find { it.id == step.targetId }?.handCount ?: Int.MAX_VALUE
                        val prevShown = updatedCounts[step.targetId] ?: 0
                        updatedCounts[step.targetId] = (prevShown + 1).coerceAtMost(seatMax)
                        val nextDeckCount = st.drawPileCountOverride?.let { c ->
                            if (c > 0) c - 1 else st.room?.drawPileCount ?: 0
                        }
                        st.copy(
                            activeCardDraw = null,
                            drawSeatCountsOverride = updatedCounts,
                            drawPileCountOverride = nextDeckCount,
                            hiddenHandCardIds = st.hiddenHandCardIds - step.card.id
                        )
                    }
                    if (pendingDrawQueue.isNotEmpty() && step.pauseAfterMs > 0L) {
                        delay(step.pauseAfterMs)
                    }
                }
            } finally {
                drawQueueJob = null
                _uiState.update { st ->
                    st.copy(
                        activeCardDraw = null,
                        drawSeatCountsOverride = null,
                        drawPileCountOverride = null,
                        hiddenHandCardIds = emptySet(),
                        isDrawSequenceActive = false
                    )
                }
            }
        }
    }

    private fun handleOnlineTableTransitions(prevSnap: OnlineRoomSnapshot, snap: OnlineRoomSnapshot) {
        if (prevSnap.status != OnlineRoomStatus.PLAYING || snap.status != OnlineRoomStatus.PLAYING) return
        val gs = settingsRepo.load()

        if (snap.lastEffectBanner != prevSnap.lastEffectBanner && !snap.lastEffectBanner.isNullOrBlank()) {
            showOnlineNotification(snap.lastEffectBanner)
            recordOnlineHistory(
                turnNumber = snap.turnNumber,
                category = "MESA",
                actorName = prevSnap.currentSeat?.name ?: "Mesa",
                message = snap.lastEffectBanner,
                eventKind = HistoryEventKind.SYSTEM
            )
        }

        // Track expired active effects (drives Bajo Cero ice-crack thaw animation + audio!)
        val nextEffIds = snap.activeEffects.map { it.id }.toSet()
        val expiredNow = prevSnap.activeEffects.filter { it.id !in nextEffIds }
        if (expiredNow.isNotEmpty()) {
            val newExpiredEvents = expiredNow.map { eff ->
                val targetName = eff.targetPlayerId?.let { tid -> snap.players.find { it.id == tid }?.name } ?: "Mesa"
                ExpiredEffectEvent(
                    id = "on_exp_${++expiredEffectSeq}",
                    label = eff.type.label,
                    targetName = targetName
                )
            }
            _uiState.update { cur ->
                cur.copy(recentlyExpired = (cur.recentlyExpired + newExpiredEvents).takeLast(4))
            }
            audio.play(ArcanaSfx.EFFECT_EXPIRE)
        }

        // Deck recycled shuffle cue & visual event
        if (snap.deckRecycleCount > prevSnap.deckRecycleCount) {
            audio.play(ArcanaSfx.SHUFFLE)
            recordOnlineHistory(
                turnNumber = snap.turnNumber,
                category = "MAZO",
                actorName = "Mesa",
                message = "Mazo reciclado (#${snap.deckRecycleCount})",
                eventKind = HistoryEventKind.SYSTEM
            )
            emitOnlineVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.DECK_RECYCLED,
                    label = "Mazo reciclado",
                    durationMs = 1400L
                )
            )
        }

        val prevLockIds = prevSnap.lockedCards.map { it.cardId }.toSet()
        val newlyLocked = snap.lockedCards.filter { it.cardId !in prevLockIds }
        var highPriorityVisualFired = false

        // Cadenas Perpetuas forged iron-and-gold chains animation + audio
        if (newlyLocked.isNotEmpty()) {
            val lastLock = newlyLocked.last()
            val ownerId = lastLock.ownerPlayerId
            val ownerName = snap.players.find { it.id == ownerId }?.name ?: ""
            val casterId = snap.activeEffects.find { it.id == lastLock.effectId }?.sourcePlayerId
                ?: prevSnap.pendingProcedurePublic?.takeIf { it.type == PendingProcedureType.CADENAS_PERPETUAS }?.activatorPlayerId
            audio.skillAudio.playChainsLockSequence("on_ch_${snap.lockedCards.size}_${snap.turnNumber}")
            emitOnlineVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.CHAINS_LOCKED,
                    actorId = casterId,
                    targetId = ownerId,
                    targetName = ownerName,
                    amount = newlyLocked.size,
                    label = if (ownerName.isNotBlank()) "$ownerName · ${newlyLocked.size} bloqueada(s)" else "${newlyLocked.size} bloqueada(s)",
                    durationMs = 1750L
                )
            )
            highPriorityVisualFired = true
        }

        val isRotacion = snap.lastPresentationEvent?.skillId == SkillId.ROTACION_DE_MAZOS ||
            prevSnap.pendingProcedurePublic?.type == PendingProcedureType.ROTACION_DE_MAZOS
        val isMezcla = prevSnap.pendingProcedurePublic?.type == PendingProcedureType.MEZCLA_IMPERFECTA
        val isOjo = snap.lastPresentationEvent?.skillId == SkillId.OJO_DE_SENU ||
            prevSnap.pendingProcedurePublic?.type == PendingProcedureType.OJO_DE_SENU
        val isMassRearrange = isRotacion || isMezcla || isOjo

        // Reversa orbital swirl (outside Rotación de Mazos)
        if (!highPriorityVisualFired && snap.direction != prevSnap.direction && !isRotacion) {
            emitOnlineVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.REVERSE_DIR,
                    direction = snap.direction,
                    label = if (snap.direction == TurnDirection.CLOCKWISE) "Sentido horario ↻" else "Sentido antihorario ↺",
                    durationMs = 1020L
                )
            )
            highPriorityVisualFired = true
        }

        val prevTop = prevSnap.discardTop.lastOrNull()
        val nextTop = snap.discardTop.lastOrNull()
        val discardChanged = nextTop != null && (nextTop.id != prevTop?.id || snap.discardTop.size != prevSnap.discardTop.size)
        if (discardChanged && nextTop != null) {
            _uiState.update { it.copy(lastActionEventId = ++actionEventSeq) }
            val actor = prevSnap.currentSeat
            if (actor != null) {
                recordOnlineHistory(
                    turnNumber = snap.turnNumber,
                    category = "CARTA",
                    actorName = actor.name,
                    message = "Jugó ${nextTop.displayTitle()}",
                    eventKind = if (nextTop.kind == CardKind.SPECIAL) HistoryEventKind.SKILL_ACTIVATED else HistoryEventKind.CARD_PLAYED
                )
            }
        }

        // Pierde Turno lance animation (SKIP card or 2-player REVERSE)
        if (!highPriorityVisualFired && discardChanged && nextTop != null && prevSnap.players.size >= 2) {
            val isSkipPlay = nextTop.kind == CardKind.SKIP || (nextTop.kind == CardKind.REVERSE && snap.players.size == 2)
            if (isSkipPlay) {
                val n = snap.players.size
                val dirStep = if (snap.direction == TurnDirection.CLOCKWISE) 1 else -1
                val skippedIdx = (prevSnap.currentPlayerIndex + dirStep + n * 4) % n
                val skippedSeat = snap.players.getOrNull(skippedIdx)
                if (skippedSeat != null) {
                    emitOnlineVisualEvent(
                        VisualEvent(
                            id = 0L,
                            type = VisualEventType.SKIP_TURN,
                            targetId = skippedSeat.id,
                            targetName = skippedSeat.name,
                            label = "PIERDE TURNO",
                            durationMs = gs.skipTurnMs.coerceIn(750L, 1250L)
                        )
                    )
                    highPriorityVisualFired = true
                }
            }
        }

        // Card flights: CARD_STEAL (Beggar) vs Sequential CardDrawStep (normal & penalty) vs CARD_PLAYED (with real card face!)
        if (!isMassRearrange && prevSnap.players.size == snap.players.size) {
            val deltas = snap.players.mapNotNull { seat ->
                val prevSeat = prevSnap.players.find { it.id == seat.id } ?: return@mapNotNull null
                val d = seat.handCount - prevSeat.handCount
                if (d != 0) seat to d else null
            }
            val gainers = deltas.filter { it.second > 0 }
            val losers = deltas.filter { it.second < 0 }
            val activeSeat = prevSnap.currentSeat
            val isBeggarSteal = !discardChanged &&
                gainers.size == 1 &&
                losers.size == 1 &&
                activeSeat != null &&
                gainers.first().first.id == activeSeat.id &&
                gainers.first().second == -losers.first().second
            if (isBeggarSteal) {
                val (receiver, gain) = gainers.first()
                val donor = losers.first().first
                audio.play(ArcanaSfx.DRAW)
                emitOnlineCardFlights(
                    listOf(
                        VisualEvent(
                            id = 0L,
                            type = VisualEventType.CARD_STEAL,
                            actorId = donor.id,
                            targetId = receiver.id,
                            targetName = receiver.name,
                            amount = gain.coerceIn(1, 4),
                            label = "+$gain",
                            durationMs = 950L
                        )
                    ),
                    durationMs = 1000L
                )
            } else if (gainers.isNotEmpty() && prevSnap.pendingProcedurePublic?.type != PendingProcedureType.EQUILIBRIO_PERFECTO) {
                val steps = mutableListOf<CardDrawStep>()
                val initialCounts = prevSnap.players.associate { it.id to it.handCount }
                val hiddenIds = mutableSetOf<String>()
                val newlyArrivedSelfCards = lastObservedHandCards.filter { it.id !in lastObservedHandIds }
                var selfCardIdx = 0
                val isPenaltyBurst = gainers.any { it.second >= 2 } || discardChanged
                val baseReason = if (isPenaltyBurst) {
                    val totalGain = gainers.sumOf { it.second }
                    "Penalización (+$totalGain)"
                } else "Roba carta"

                for ((seat, gain) in gainers) {
                    val clampedGain = gain.coerceIn(1, 8)
                    val isSelf = seat.uid == selfUid
                    for (i in 0 until clampedGain) {
                        val realSelfCard = if (isSelf && selfCardIdx < newlyArrivedSelfCards.size) {
                            newlyArrivedSelfCards[selfCardIdx++]
                        } else null
                        val opaqueCard = ArcanaCard(
                            id = "on_draw_${snap.version}_${seat.id}_$i",
                            kind = CardKind.NUMERIC,
                            color = null,
                            number = 0
                        )
                        val cardForStep = realSelfCard ?: opaqueCard
                        if (realSelfCard != null) hiddenIds.add(realSelfCard.id)
                        steps += CardDrawStep(
                            id = ++presentationEventSeq,
                            card = cardForStep,
                            targetId = seat.id,
                            targetName = seat.name,
                            isPenalty = isPenaltyBurst || gain >= 2,
                            stepIndex = i + 1,
                            totalInBurst = clampedGain,
                            reasonLabel = if (gain >= 2) "Penalización (+$gain)" else baseReason,
                            durationMs = if (clampedGain >= 4) 360L else 480L,
                            pauseAfterMs = if (clampedGain >= 4) 110L else 150L,
                            playPenaltySfx = isPenaltyBurst && i == 0,
                            faceDownOnly = realSelfCard == null
                        )
                    }
                    recordOnlineHistory(
                        turnNumber = snap.turnNumber,
                        category = if (gain >= 2) "PENALIZACIÓN" else "ROBO",
                        actorName = seat.name,
                        message = if (gain >= 2) "Robó $gain cartas" else "Robó 1 carta",
                        eventKind = if (gain >= 2) HistoryEventKind.PENALTY else HistoryEventKind.DRAW
                    )
                }
                enqueueOnlineSequentialCardDraws(
                    steps = steps,
                    initialCounts = initialCounts,
                    initialDrawPileSize = prevSnap.drawPileCount,
                    hiddenIds = hiddenIds
                )
            } else if (!highPriorityVisualFired && discardChanged && nextTop != null && activeSeat != null) {
                val nowMs = System.currentTimeMillis()
                val alreadyPlayedOptimistically = activeSeat.uid == selfUid &&
                    optimisticPlayTopCardId == nextTop.id &&
                    (nowMs - optimisticPlayTimeMs) < 1600L
                if (alreadyPlayedOptimistically) {
                    optimisticPlayTopCardId = null
                } else {
                    val lostCards = losers.firstOrNull { it.first.id == activeSeat.id }?.let { -it.second } ?: 1
                    if (activeSeat.uid != selfUid) {
                        audio.play(cardSfxFor(nextTop))
                    }
                    emitOnlineVisualEvent(
                        VisualEvent(
                            id = 0L,
                            type = VisualEventType.CARD_PLAYED,
                            actorId = activeSeat.id,
                            actorName = activeSeat.name,
                            card = nextTop,
                            color = nextTop.color ?: snap.activeColor,
                            amount = lostCards.coerceIn(1, 4),
                            label = if (lostCards > 1) "${lostCards}× ${nextTop.number}" else nextTop.displayTitle(),
                            durationMs = gs.cardAnimMs.coerceIn(520L, 950L)
                        )
                    )
                }
            }
        }
    }

    private fun handleOnlineRouletteTransition(prevSnap: OnlineRoomSnapshot, snap: OnlineRoomSnapshot) {
        val prevProc = prevSnap.pendingProcedurePublic
        val nextProc = snap.pendingProcedurePublic
        if (nextProc?.type != PendingProcedureType.RULETA_RUSA) {
            lastHandledRouletteKey = null
            if (_uiState.value.activeRouletteShot != null) {
                rouletteShotClearJob?.cancel()
                _uiState.update { it.copy(activeRouletteShot = null) }
            }
            return
        }
        if (prevProc?.type != PendingProcedureType.RULETA_RUSA || prevProc.id != nextProc.id) return
        val isHitReveal = !prevProc.revealReady && nextProc.revealReady
        val isEmptyAdvance = !nextProc.revealReady && nextProc.currentChamber > prevProc.currentChamber
        if (!isHitReveal && !isEmptyAdvance) return

        val key = "${nextProc.id}_${prevProc.currentChamber}_${if (isHitReveal) "H" else "E"}"
        if (key == lastHandledRouletteKey) return
        lastHandledRouletteKey = key

        val shooterId = prevProc.currentResponderId
            ?: nextProc.penalizedPlayerIds.firstOrNull()
            ?: return
        val shooterName = snap.players.find { it.id == shooterId }?.name ?: "Jugador"
        val chamberNumber = (prevProc.currentChamber + 1).coerceIn(1, ArcanaGameEngine.DEFAULT_ROULETTE_CHAMBERS)
        val shot = RouletteShotPresentation(
            id = ++presentationEventSeq,
            shooterId = shooterId,
            shooterName = shooterName,
            chamberNumber = chamberNumber,
            isHit = isHitReveal,
            isResolving = false,
            phaseLabel = if (isHitReveal) "¡IMPACTO!" else "Recámara vacía"
        )
        audio.play(if (isHitReveal) ArcanaSfx.ROULETTE_BANG else ArcanaSfx.ROULETTE_CLICK)
        _uiState.update { it.copy(activeRouletteShot = shot) }
        val holdMs = if (isHitReveal) 1900L else 1350L
        rouletteShotClearJob?.cancel()
        rouletteShotClearJob = viewModelScope.launch {
            try {
                delay(holdMs)
            } finally {
                _uiState.update { cur ->
                    if (cur.activeRouletteShot?.id == shot.id) cur.copy(activeRouletteShot = null) else cur
                }
            }
        }
    }

    private fun detachRoom() {
        roomJob?.cancel(); roomJob = null
        handJob?.cancel(); handJob = null
        actionsJob?.cancel(); actionsJob = null
        botJob?.cancel(); botJob = null
        presentationClearJob?.cancel(); presentationClearJob = null
        turnTransferClearJob?.cancel(); turnTransferClearJob = null
        mezclaAnimClearJob?.cancel(); mezclaAnimClearJob = null
        divideArenaClearJob?.cancel(); divideArenaClearJob = null
        ojoExchangeClearJob?.cancel(); ojoExchangeClearJob = null
        visualEventClearJob?.cancel(); visualEventClearJob = null
        cardFlightsClearJob?.cancel(); cardFlightsClearJob = null
        drawQueueJob?.cancel(); drawQueueJob = null
        instantNotifClearJob?.cancel(); instantNotifClearJob = null
        rouletteShotClearJob?.cancel(); rouletteShotClearJob = null
        notificationClearJob?.cancel(); notificationClearJob = null
        pendingDrawQueue.clear()
        pendingInstantNotifs.clear()
        lastObservedHandIds = emptySet()
        lastObservedHandCards = emptyList()
        optimisticPlayTopCardId = null
        optimisticPlayTimeMs = 0L
        reactionClearJobs.values.forEach { it.cancel() }
        reactionClearJobs.clear()
        hostEngineState = null
        lastCommittedRoomSnapshot = null
        isSubmittingAction = false
        lastSeenPresentationId = 0L
        lastSeenReactionId = 0L
        lastHandledRouletteKey = null
        lastBotReactionMs = 0L
        _uiState.value.activeRoomCode?.let { repo.clearRoomHandCache(it) }
        activeUnoRaceClock = null
        quienDaMasRevealShownAtMs.clear()
        blockingPresentationUntilMs = 0L
        processedNonces.clear()
        _uiState.update {
            it.copy(
                room = null,
                activeRoomCode = null,
                myPrivateHand = emptyList(),
                activeSkillPresentation = null,
                activeTurnTransfer = null,
                activeMezclaAnim = null,
                activeDivideArena = null,
                activeOjoExchange = null,
                activeVisualEvent = null,
                activeCardFlights = emptyList(),
                activeCardDraw = null,
                drawSeatCountsOverride = null,
                drawPileCountOverride = null,
                hiddenHandCardIds = emptySet(),
                isDrawSequenceActive = false,
                activeInstantNotification = null,
                activeInstantNotifications = emptyList(),
                activeRouletteShot = null,
                activeNotification = null,
                lastActionEventId = 0L,
                recentlyExpired = emptyList(),
                publicHistory = emptyList(),
                isBotThinking = false,
                thinkingBotName = "",
                activeReactions = emptyMap()
            )
        }
    }

    override fun onCleared() {
        detachRoom()
        super.onCleared()
    }
}
