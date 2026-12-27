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
    val activeTurnTransfer: TurnTransferState? = null,
    val activeMezclaAnim: MezclaImperfectaAnimState? = null,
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
    private var turnTransferClearJob: Job? = null
    private var mezclaAnimClearJob: Job? = null
    private var hostEngineState: EnCasaGameState? = null
    private val stateMutex = Mutex()
    private var lastCommittedRoomSnapshot: OnlineRoomSnapshot? = null
    private var isSubmittingAction = false
    private var presentationEventSeq = 0L
    private var lastSeenPresentationId = 0L
    private var lastSeenReactionId = 0L
    private var lastBotReactionMs = 0L
    private val reactionClearJobs = mutableMapOf<String, Job>()
    private var blockingPresentationUntilMs = 0L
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
            repo.commitEngineState(commitBase, started, lastActionId = "start")
                .onSuccess {
                    hostEngineState = started
                    markRoomCommitted(commitBase, started, "start")
                    presentationEventSeq = 0L
                    lastSeenPresentationId = 0L
                    blockingPresentationUntilMs = 0L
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
                    _uiState.update { it.copy(room = snap, isConnected = true) }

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
                                difficulty = seat.difficulty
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
                OnlineActionType.BEGGAR_TRANSFER -> if (isPlayingTurn && cmd.targetId != null && cmd.cardIds?.firstOrNull() != null) {
                    ArcanaGameEngine.beggarReceiveCard(curr, cmd.targetId, cmd.cardIds.first())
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
                    if (proc.type == PendingProcedureType.EL_ULTIMO && proc.unoRaceActive && !proc.revealReady) {
                        val eligible = proc.unoEligiblePlayerIds.ifEmpty {
                            g.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(g, it.id) }.map { it.id }
                        }
                        val botCandidates = eligible.mapNotNull { pid ->
                            if (pid in proc.unoResponseOrder) null
                            else g.players.find { it.id == pid && it.type == PlayerType.BOT }
                        }
                        val chosen = botCandidates
                            .map { bot -> bot to ArcanaBotEngine.evaluateUnoReactionDelayMs(g, bot) }
                            .minByOrNull { it.second }
                        if (chosen != null) {
                            val (botPlayer, waitMs) = chosen
                            delay(waitMs)
                            val committed = stateMutex.withLock {
                                val latest = hostEngineState ?: return@withLock false
                                val latestRoom = _uiState.value.room ?: return@withLock false
                                val latestProc = latest.pendingProcedure ?: return@withLock false
                                if (latestProc.id != proc.id || latestProc.type != PendingProcedureType.EL_ULTIMO || latestProc.revealReady) return@withLock false
                                if (botPlayer.id in latestProc.unoResponseOrder) return@withLock false
                                val updated = ArcanaGameEngine.registerUnoResponse(latest, botPlayer.id)
                                if (updated == latest) return@withLock false
                                val commitBase = latestRoomForCommit(latestRoom)
                                val res = repo.commitEngineState(commitBase, updated)
                                if (res.isSuccess) {
                                    hostEngineState = updated
                                    markRoomCommitted(commitBase, updated, null)
                                    true
                                } else false
                            }
                            if (committed) continue
                        }
                        break
                    }
                    val responder = if (proc.revealReady) {
                        g.players.find { it.id == proc.activatorPlayerId }
                    } else {
                        g.players.find { it.id == proc.currentResponderId }
                    }
                    if (responder?.type == PlayerType.BOT) {
                        awaitBlockingPresentation()
                        val waitMs = ArcanaPaceController.botThinkDelayMs(responder.difficulty, settingsRepo.load()).coerceIn(600L, 2600L)
                        delay(waitMs)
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
                                1
                            } else -1
                        }
                        if (outcome == -1) break
                        continue
                    }
                    break
                }

                val active = g.currentPlayer
                if (g.phase == GamePhase.PLAYING && active?.type == PlayerType.BOT) {
                    awaitBlockingPresentation()
                    val waitMs = ArcanaPaceController.botThinkDelayMs(active.difficulty, settingsRepo.load()).coerceIn(600L, 2600L)
                    delay(waitMs)
                    awaitBlockingPresentation()
                    val outcome = stateMutex.withLock {
                        val latest = hostEngineState ?: return@withLock -1
                        val latestRoom = _uiState.value.room ?: return@withLock -1
                        if (latest.phase != GamePhase.PLAYING || latest.currentPlayer?.id != active.id) return@withLock 0
                        var next = ArcanaBotEngine.performBotTurn(latest)
                        if (next == latest) {
                            next = ArcanaGameEngine.passOrEndTurn(latest, forceSystemSkip = true)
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
                            maybeBroadcastBotReaction(latestRoom.roomCode, latest, norm)
                            1
                        } else -1
                    }
                    if (outcome == -1) break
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
        if (type != OnlineActionType.REGISTER_UNO_RESPONSE) {
            if (isSubmittingAction || st.activeTurnTransfer != null || st.activeMezclaAnim != null) {
                return
            }
            isSubmittingAction = true
        }
        viewModelScope.launch {
            try {
                audio.play(ArcanaSfx.SELECT)
                repo.submitAction(room, type, cardIds, targetId, secondTargetId, color, direction, flag)
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "No se pudo enviar la acción.") }
                    }
            } finally {
                if (type != OnlineActionType.REGISTER_UNO_RESPONSE) {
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

    private fun detachRoom() {
        roomJob?.cancel(); roomJob = null
        handJob?.cancel(); handJob = null
        actionsJob?.cancel(); actionsJob = null
        botJob?.cancel(); botJob = null
        presentationClearJob?.cancel(); presentationClearJob = null
        turnTransferClearJob?.cancel(); turnTransferClearJob = null
        mezclaAnimClearJob?.cancel(); mezclaAnimClearJob = null
        reactionClearJobs.values.forEach { it.cancel() }
        reactionClearJobs.clear()
        hostEngineState = null
        lastCommittedRoomSnapshot = null
        isSubmittingAction = false
        lastSeenPresentationId = 0L
        lastSeenReactionId = 0L
        lastBotReactionMs = 0L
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
                activeReactions = emptyMap()
            )
        }
    }

    override fun onCleared() {
        detachRoom()
        super.onCleared()
    }
}
