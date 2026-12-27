package com.example.arcana.online

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.arcana.audio.ArcanaAudio
import com.example.arcana.audio.ArcanaSfx
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.SkillPresentationBuilder
import com.example.arcana.engine.SkillSelectorEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class OnlineUiState(
    val displayName: String = "",
    val avatarColorIndex: Int = 0,
    val defaultCharacterId: String = "hechicero_astral",
    val portraitIndex: Int = 0,
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val muted: Boolean = false,
    val sfxVolume: Float = 0.90f,
    val turnReminderVibrationEnabled: Boolean = true,
    val isProfileSaving: Boolean = false,
    val maxPlayersToCreate: Int = 8,
    val joinCodeInput: String = "",
    val activeRoomCode: String? = null,
    val room: OnlineRoomSnapshot? = null,
    val myPrivateHand: List<ArcanaCard> = emptyList(),
    val myActiveRooms: List<OnlineRoomSnapshot> = emptyList(),
    val activeSkillPresentation: SkillPresentationState? = null,
    val activeTurnTransfer: TurnTransferState? = null,
    val activeMezclaAnim: MezclaImperfectaAnimState? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isConnected: Boolean = true,
    val manualEndTurnDraft: Boolean = false,
    val careerStats: AccountCareerStats = AccountCareerStats()
)

class OnlineViewModel(
    context: Context,
    val selfUid: String,
    initialName: String,
    private val audio: ArcanaAudio,
    private val onSettingsChanged: ((AccountProfile) -> Unit)? = null
) : ViewModel() {

    private val repo = FirestoreOnlineRepository(context)
    private val settingsRepo = GameSettingsRepository(context)
    private val initialProfile = settingsRepo.loadAccountProfile()
    private val initialSettings = settingsRepo.load()
    private val initialCareerStats = settingsRepo.loadCareerStats()
    private val resolvedInitialName = (initialProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: initialName.trim().takeIf { it.isNotBlank() }
        ?: "Arcano").take(24)

    private val _uiState = MutableStateFlow(
        OnlineUiState(
            displayName = resolvedInitialName,
            avatarColorIndex = initialProfile?.avatarColorIndex ?: 0,
            defaultCharacterId = initialProfile?.defaultCharacterId?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
            portraitIndex = initialProfile?.portraitIndex ?: 0,
            animationsEnabled = initialProfile?.animationsEnabled ?: initialSettings.animationsEnabled,
            reducedMotion = initialProfile?.reducedMotion ?: initialSettings.reducedMotion,
            muted = initialProfile?.muted ?: initialSettings.muted,
            sfxVolume = initialProfile?.sfxVolume ?: initialSettings.sfxVolume,
            turnReminderVibrationEnabled = initialProfile?.turnReminderVibrationEnabled ?: initialSettings.turnReminderVibrationEnabled,
            careerStats = initialCareerStats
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
    private var presentationEventSeq = 0L
    private var lastSeenPresentationId = 0L
    private var blockingPresentationUntilMs = 0L
    private var pausedAtRoomVersion: Int? = null
    private var pausedAtTurnNumber: Int? = null
    private val processedNonces = mutableSetOf<String>()
    private val recordedVictoryRooms = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            // Recupera el perfil guardado en la nube sin sobrescribir el nombre local si la nube está vacía
            repo.loadUserProfile().onSuccess { remote ->
                if (remote != null) {
                    val merged = remote.copy(
                        displayName = remote.displayName.trim().ifBlank { _uiState.value.displayName }.take(24)
                    )
                    settingsRepo.saveAccountProfile(merged)
                    _uiState.update {
                        it.copy(
                            displayName = merged.displayName,
                            avatarColorIndex = merged.avatarColorIndex,
                            defaultCharacterId = merged.defaultCharacterId,
                            portraitIndex = merged.portraitIndex,
                            animationsEnabled = merged.animationsEnabled,
                            reducedMotion = merged.reducedMotion,
                            muted = merged.muted,
                            sfxVolume = merged.sfxVolume,
                            turnReminderVibrationEnabled = merged.turnReminderVibrationEnabled
                        )
                    }
                    onSettingsChanged?.invoke(merged)
                }
            }
            repo.loadCareerStats().onSuccess { remoteStats ->
                if (remoteStats != null) {
                    val merged = _uiState.value.careerStats.mergeWith(remoteStats)
                    settingsRepo.saveCareerStats(merged)
                    _uiState.update { it.copy(careerStats = merged) }
                }
            }
        }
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

    private fun currentProfileFromState(st: OnlineUiState): AccountProfile = AccountProfile(
        displayName = st.displayName.trim().ifBlank { "Arcano" }.take(24),
        avatarColorIndex = st.avatarColorIndex.coerceIn(0, 7),
        defaultCharacterId = st.defaultCharacterId.trim().ifBlank { "hechicero_astral" },
        portraitIndex = st.portraitIndex.coerceIn(0, 7),
        animationsEnabled = st.animationsEnabled,
        reducedMotion = st.reducedMotion,
        muted = st.muted,
        sfxVolume = st.sfxVolume.coerceIn(0f, 1f),
        turnReminderVibrationEnabled = st.turnReminderVibrationEnabled,
        updatedAtMs = System.currentTimeMillis()
    )

    private fun persistLocalProfile(st: OnlineUiState): AccountProfile {
        val profile = currentProfileFromState(st)
        settingsRepo.saveAccountProfile(profile)
        onSettingsChanged?.invoke(profile)
        return profile
    }

    fun updateDisplayName(name: String) {
        val clean = name.take(24)
        _uiState.update { it.copy(displayName = clean, errorMessage = null) }
        persistLocalProfile(_uiState.value)
    }

    fun updateAvatarColor(index: Int) {
        _uiState.update { it.copy(avatarColorIndex = index.coerceIn(0, 7)) }
        persistLocalProfile(_uiState.value)
    }

    fun updateDefaultCharacter(characterId: String) {
        if (ArcanaCharacters.byId(characterId) == null) return
        _uiState.update { it.copy(defaultCharacterId = characterId) }
        persistLocalProfile(_uiState.value)
    }

    fun updatePortraitIndex(index: Int) {
        _uiState.update { it.copy(portraitIndex = index.coerceIn(0, 7)) }
        persistLocalProfile(_uiState.value)
    }

    fun updateVisualPreferences(animationsEnabled: Boolean? = null, reducedMotion: Boolean? = null) {
        _uiState.update {
            it.copy(
                animationsEnabled = animationsEnabled ?: it.animationsEnabled,
                reducedMotion = reducedMotion ?: it.reducedMotion
            )
        }
        persistLocalProfile(_uiState.value)
    }

    fun updateAudioPreferences(muted: Boolean? = null, sfxVolume: Float? = null, vibrationEnabled: Boolean? = null) {
        _uiState.update {
            it.copy(
                muted = muted ?: it.muted,
                sfxVolume = sfxVolume?.coerceIn(0f, 1f) ?: it.sfxVolume,
                turnReminderVibrationEnabled = vibrationEnabled ?: it.turnReminderVibrationEnabled
            )
        }
        persistLocalProfile(_uiState.value)
    }

    fun saveProfileToCloud() {
        val profile = persistLocalProfile(_uiState.value)
        viewModelScope.launch {
            _uiState.update { it.copy(isProfileSaving = true, errorMessage = null) }
            repo.upsertUserProfile(profile)
                .onSuccess {
                    audio.play(ArcanaSfx.CONFIRM)
                    _uiState.update { it.copy(isProfileSaving = false, infoMessage = "Perfil y preferencias guardados.") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isProfileSaving = false,
                            errorMessage = err.localizedMessage ?: "Guardado local listo; no se pudo sincronizar en la nube."
                        )
                    }
                }
        }
    }

    fun updateMaxPlayers(max: Int) {
        _uiState.update { it.copy(maxPlayersToCreate = max.coerceIn(2, 8)) }
    }

    fun updateManualEndTurnDraft(enabled: Boolean) {
        _uiState.update { it.copy(manualEndTurnDraft = enabled) }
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

    fun markPaused() {
        val room = _uiState.value.room ?: return
        pausedAtRoomVersion = room.version
        pausedAtTurnNumber = room.turnNumber
    }

    fun onResumedFromBackground() {
        val room = _uiState.value.room ?: run {
            pausedAtRoomVersion = null
            pausedAtTurnNumber = null
            return
        }
        val prevVer = pausedAtRoomVersion
        val prevTurn = pausedAtTurnNumber
        pausedAtRoomVersion = null
        pausedAtTurnNumber = null
        if (prevVer != null && prevTurn != null && (room.version > prevVer || room.turnNumber > prevTurn)) {
            _uiState.update {
                it.copy(
                    infoMessage = "Sincronizado: hubo cambios mientras estabas ausente (turno ${room.turnNumber})."
                )
            }
        }
    }

    fun createRoom() {
        val st = _uiState.value
        val name = st.displayName.trim().ifBlank { "Anfitrión" }
        val profile = persistLocalProfile(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.upsertUserProfile(profile)
            repo.createRoom(name, st.maxPlayersToCreate, st.avatarColorIndex, st.defaultCharacterId)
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
        val profile = persistLocalProfile(st)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.upsertUserProfile(profile)
            repo.joinRoom(code, name, st.avatarColorIndex, st.defaultCharacterId)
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

    fun startOnlineMatch(
        manualEndTurn: Boolean = _uiState.value.manualEndTurnDraft,
        customSkillSlots: List<Int> = emptyList()
    ) {
        val room = _uiState.value.room ?: return
        if (room.hostUid != selfUid) return
        if (room.players.size < 2) {
            _uiState.update { it.copy(errorMessage = "Se necesitan al menos 2 jugadores (humanos o bots).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val validCustom = customSkillSlots
                .distinct()
                .filter { slot -> SkillLibrary.bySlot(slot)?.let { !it.isReserved && it.enabled } == true }
            val pickedSkills = if (validCustom.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
                validCustom
            } else {
                SkillSelectorEngine.drawRandom16(SkillLibrary.officialSlots(), emptySet()).first
            }
            val players = room.players.mapIndexed { idx, seat ->
                Player(
                    id = seat.id,
                    name = seat.name,
                    type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                    difficulty = seat.difficulty,
                    isConnected = seat.connected,
                    characterId = seat.characterId.ifBlank { ArcanaCharacters.resolve(null, idx).id }
                )
            }
            val started = ArcanaGameEngine.startNewGame(
                playersInput = players,
                selectedSkillSlots = pickedSkills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                manualEndTurnMode = manualEndTurn
            ).copy(
                phase = GamePhase.PLAYING,
                handRevealedForCurrentPlayer = true
            )
            hostEngineState = started
            presentationEventSeq = 0L
            lastSeenPresentationId = 0L
            blockingPresentationUntilMs = 0L
            processedNonces.clear()
            repo.commitEngineState(room, started, lastActionId = "start")
                .onSuccess {
                    audio.play(ArcanaSfx.SHUFFLE)
                    _uiState.update { it.copy(isBusy = false, infoMessage = "¡Partida iniciada! ${DeckFactory.CARDS_PER_PLAYER} cartas repartidas.") }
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
                    _uiState.update { it.copy(room = snap, isConnected = true) }

                    // Reproducir victoria y registrar historial permanente exactamente UNA vez por partida online finalizada
                    if (snap.status == OnlineRoomStatus.FINISHED &&
                        prevSnap?.status != OnlineRoomStatus.FINISHED &&
                        recordedVictoryRooms.add("${snap.roomCode}_${snap.winnerId.orEmpty()}")
                    ) {
                        audio.play(ArcanaSfx.VICTORY)
                        recordOnlineCareerMatch(snap)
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
        val room = _uiState.value.room ?: return
        if (room.hostUid != selfUid) return
        if (cmd.clientNonce in processedNonces) {
            repo.markActionStatus(room.roomCode, cmd.id, "PROCESSED")
            return
        }
        val curr = hostEngineState ?: run {
            repo.loadHostEngineState(room.roomCode).getOrNull()?.also { hostEngineState = it }
        } ?: return

        val actorSeat = room.players.find { it.uid == cmd.actorUid } ?: run {
            repo.markActionStatus(room.roomCode, cmd.id, "REJECTED", "Jugador no pertenece a la sala.")
            return
        }

        val isTurnOwner = curr.currentPlayer?.id == actorSeat.id
        val proc = curr.pendingProcedure
        val isResponder = proc != null && (
            proc.currentResponderId == actorSeat.id ||
                (proc.revealReady && proc.activatorPlayerId == actorSeat.id) ||
                (proc.type == PendingProcedureType.CHOOSE_COLOR_WHEEL && proc.activatorPlayerId == actorSeat.id)
            )

        val nextState = when (cmd.actionType) {
            OnlineActionType.PLAY_CARDS -> if (isTurnOwner) ArcanaGameEngine.playCards(curr, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.NORMAL_DRAW -> if (isTurnOwner) ArcanaGameEngine.normalDraw(curr, 1) else curr
            OnlineActionType.END_TURN -> if (isTurnOwner) ArcanaGameEngine.passOrEndTurn(curr) else curr
            OnlineActionType.BEGGAR_TRANSFER -> if (isTurnOwner && cmd.targetId != null) {
                val requestedCardId = cmd.cardIds?.firstOrNull()
                val donorHand = curr.players.find { it.id == cmd.targetId }?.hand.orEmpty()
                val resolvedCardId = requestedCardId
                    ?.takeIf { id -> donorHand.any { it.id == id && !curr.isCardLocked(it.id) } }
                    ?: donorHand.lastOrNull { !curr.isCardLocked(it.id) }?.id
                if (resolvedCardId != null) {
                    ArcanaGameEngine.beggarReceiveCard(curr, cmd.targetId, resolvedCardId)
                } else if (ArcanaGameEngine.canBeggarDrawFromDeck(curr, actorSeat.id)) {
                    ArcanaGameEngine.beggarDrawFromDeck(curr, 1)
                } else curr
            } else curr
            OnlineActionType.BEGGAR_DRAW_DECK -> if (isTurnOwner) ArcanaGameEngine.beggarDrawFromDeck(curr, 1) else curr
            OnlineActionType.RESOLVE_COLOR_WHEEL -> if (isResponder && cmd.color != null) ArcanaGameEngine.resolveColorWheel(curr, cmd.color) else curr
            OnlineActionType.RESOLVE_VINCULO -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveVinculoDeSangre(curr, cmd.targetId) else curr
            OnlineActionType.RESOLVE_BUSQUEDA -> if (isResponder && cmd.color != null && cmd.targetId != null) ArcanaGameEngine.resolveBusquedaColorida(curr, cmd.color, cmd.targetId) else curr
            OnlineActionType.RESOLVE_ROTACION -> if (isResponder && cmd.direction != null) ArcanaGameEngine.resolveRotacionDeMazos(curr, cmd.direction) else curr
            OnlineActionType.RESOLVE_DIVIDE -> if (isResponder) ArcanaGameEngine.resolveDivideYVenceras(curr, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.SELECT_OJO_TARGET -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.selectOjoDeSenuTarget(curr, cmd.targetId) else curr
            OnlineActionType.RESOLVE_OJO_EXCHANGE -> if (isResponder) {
                ArcanaGameEngine.resolveOjoDeSenuExchange(curr, listOfNotNull(cmd.targetId), cmd.cardIds.orEmpty())
            } else curr
            OnlineActionType.RESOLVE_BAJO_CERO -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveBajoCero(curr, cmd.targetId) else curr
            OnlineActionType.SUBMIT_MALA_SELECCION_COLOR -> if (isResponder && cmd.color != null) ArcanaGameEngine.submitMalaSeleccionActivatorColor(curr, cmd.color) else curr
            OnlineActionType.SUBMIT_MALA_SELECCION_CARD -> if (isResponder) ArcanaGameEngine.submitMalaSeleccionCard(curr, actorSeat.id, cmd.cardIds?.firstOrNull() ?: "NONE") else curr
            OnlineActionType.RESOLVE_COLOR_PROHIBIDO -> if (isResponder && cmd.color != null) ArcanaGameEngine.resolveColorProhibido(curr, cmd.color) else curr
            OnlineActionType.RESOLVE_MEZCLA -> if (isResponder) ArcanaGameEngine.resolveMezclaImperfecta(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.RESOLVE_MENDIGO -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveMaldicionDelMendigo(curr, cmd.targetId) else curr
            OnlineActionType.SET_ROULETTE_STARTER -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.setRouletteStarter(curr, cmd.targetId) else curr
            OnlineActionType.FIRE_ROULETTE -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.fireRoulette(curr, cmd.targetId) else curr
            OnlineActionType.RESOLVE_EL_ULTIMO -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveElUltimo(curr, cmd.targetId, cmd.secondTargetId) else curr
            OnlineActionType.SUBMIT_QUIEN_DA_MAS -> if (isResponder) ArcanaGameEngine.submitQuienDaMas(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.SUBMIT_MENTIRA_SETUP -> if (isResponder && cmd.targetId != null && cmd.color != null) ArcanaGameEngine.submitMentiraSetup(curr, cmd.targetId, cmd.color) else curr
            OnlineActionType.SUBMIT_MENTIRA_CLAIM -> if (isResponder && cmd.flag != null) ArcanaGameEngine.submitMentiraClaim(curr, cmd.flag) else curr
            OnlineActionType.RESOLVE_MENTIRA -> if (isResponder && cmd.flag != null) ArcanaGameEngine.resolveLaUltimaMentira(curr, cmd.flag) else curr
            OnlineActionType.SELECT_JUICIO_PLAYERS -> if (isResponder && cmd.targetId != null && cmd.secondTargetId != null) ArcanaGameEngine.selectJuicioPlayers(curr, cmd.targetId, cmd.secondTargetId) else curr
            OnlineActionType.SUBMIT_JUICIO_CHOICE -> if (isResponder && cmd.flag != null) ArcanaGameEngine.submitJuicioChoice(curr, actorSeat.id, cmd.flag) else curr
            OnlineActionType.RESOLVE_DOMO -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveDomoImpenetrable(curr, cmd.targetId) else curr
            OnlineActionType.START_GOLPE_CADENA -> if (isResponder && cmd.direction != null) ArcanaGameEngine.startGolpeEnCadena(curr, cmd.direction) else curr
            OnlineActionType.STEP_GOLPE_CADENA -> if (isResponder && cmd.flag != null) ArcanaGameEngine.stepGolpeEnCadena(curr, cmd.flag) else curr
            OnlineActionType.SUBMIT_EL_MAS_AMADO_VOTE -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.submitElMasAmadoVote(curr, actorSeat.id, cmd.targetId) else curr
            OnlineActionType.RESOLVE_MALA_FORTUNA -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.resolveMalaFortuna(curr, cmd.targetId) else curr
            OnlineActionType.SELECT_CADENAS_TARGET -> if (isResponder && cmd.targetId != null) ArcanaGameEngine.selectCadenasTarget(curr, cmd.targetId) else curr
            OnlineActionType.RESOLVE_CADENAS_LOCK -> if (isResponder) ArcanaGameEngine.resolveCadenasPerpetuasLockCards(curr, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.SUBMIT_EQUILIBRIO_CHOICE -> if (isResponder) ArcanaGameEngine.submitEquilibrioPerfectoChoice(curr, actorSeat.id, cmd.cardIds.orEmpty()) else curr
            OnlineActionType.ACK_PROCEDURE_REVEAL -> if (isResponder) ArcanaGameEngine.acknowledgeProcedureReveal(curr) else curr
            OnlineActionType.REGISTER_UNO_RESPONSE -> if (proc != null && proc.type == PendingProcedureType.EL_ULTIMO) {
                ArcanaGameEngine.registerUnoResponse(curr, actorSeat.id)
            } else curr
        }

        processedNonces.add(cmd.clientNonce)
        if (nextState == curr) {
            repo.markActionStatus(room.roomCode, cmd.id, "REJECTED", nextState.lastEffectBanner ?: "Acción inválida.")
        } else {
            // Auto-skip device pass veil in Online mode (each player has their own device!)
            val normalized = if (nextState.phase == GamePhase.AWAITING_PASS_DEVICE) {
                nextState.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
            } else nextState
            hostEngineState = normalized
            val sharedEv = buildHostPresentation(curr, normalized, actionType = cmd.actionType, colorParam = cmd.color, targetId = cmd.targetId)
            repo.commitEngineState(room, normalized, lastActionId = cmd.id, presentationEvent = sharedEv)
            repo.markActionStatus(room.roomCode, cmd.id, "PROCESSED")
            val addedCards = (normalized.discardPile.size - curr.discardPile.size).coerceAtLeast(0)
            if (normalized.phase == GamePhase.FINISHED) {
                audio.play(ArcanaSfx.VICTORY)
            } else if (addedCards > 0) {
                viewModelScope.launch {
                    repeat(addedCards) { idx ->
                        audio.play(if (idx == addedCards - 1) ArcanaSfx.TABLE_HIT else ArcanaSfx.PLAY_CARD)
                        if (idx < addedCards - 1) delay(150L)
                    }
                }
            } else if (cmd.actionType == OnlineActionType.NORMAL_DRAW || cmd.actionType == OnlineActionType.BEGGAR_DRAW_DECK) {
                audio.play(ArcanaSfx.DRAW)
            }
            scheduleHostBotsIfNeeded()
        }
    }

    private fun buildHostPresentation(
        prev: EnCasaGameState,
        next: EnCasaGameState,
        actionType: OnlineActionType? = null,
        colorParam: CardColor? = null,
        targetId: String? = null
    ): SharedPresentationEvent? {
        val nextId = maxOf(presentationEventSeq, lastSeenPresentationId) + 1L
        val ev = if (actionType == OnlineActionType.RESOLVE_BUSQUEDA && colorParam != null && targetId != null) {
            val activatorId = prev.pendingProcedure?.activatorPlayerId ?: prev.currentPlayer?.id.orEmpty()
            val activatorName = prev.players.find { it.id == activatorId }?.name ?: "Jugador"
            val targetName = prev.players.find { it.id == targetId }?.name ?: "Jugador"
            SkillPresentationBuilder.forColorSearch(
                eventId = nextId,
                activatorId = activatorId,
                activatorName = activatorName,
                targetId = targetId,
                targetName = targetName,
                color = colorParam
            ).copy(durationMs = 2800L)
        } else {
            SkillPresentationBuilder.buildSharedEvent(prev, next, nextId)
        } ?: return null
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
                            val latest = hostEngineState ?: break
                            val latestProc = latest.pendingProcedure ?: continue
                            if (latestProc.id != proc.id || latestProc.type != PendingProcedureType.EL_ULTIMO || latestProc.revealReady) continue
                            if (botPlayer.id in latestProc.unoResponseOrder) continue
                            val updated = ArcanaGameEngine.registerUnoResponse(latest, botPlayer.id)
                            if (updated != latest) {
                                hostEngineState = updated
                                repo.commitEngineState(_uiState.value.room ?: break, updated)
                                continue
                            }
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
                        val waitMs = when (responder.difficulty) {
                            BotDifficulty.FACIL -> 450L
                            BotDifficulty.MEDIO -> 600L
                            BotDifficulty.EXPERTO -> 750L
                        }
                        delay(waitMs)
                        awaitBlockingPresentation()
                        val latest = hostEngineState ?: break
                        val latestProc = latest.pendingProcedure ?: continue
                        if (latestProc.id != proc.id || latestProc.step != proc.step) continue
                        var next = ArcanaBotEngine.resolveBotProcedureStep(latest)
                        if (next == latest) {
                            next = ArcanaGameEngine.acknowledgeProcedureReveal(
                                latest.copy(pendingProcedure = latestProc.copy(revealReady = true))
                            )
                        }
                        if (next == latest) break
                        val norm = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                            next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                        } else next
                        hostEngineState = norm
                        val sharedEv = buildHostPresentation(latest, norm)
                        repo.commitEngineState(_uiState.value.room ?: break, norm, presentationEvent = sharedEv)
                        continue
                    }
                    break
                }

                val active = g.currentPlayer
                if (g.phase == GamePhase.PLAYING && active?.type == PlayerType.BOT) {
                    awaitBlockingPresentation()
                    val waitMs = when (active.difficulty) {
                        BotDifficulty.FACIL -> 450L
                        BotDifficulty.MEDIO -> 600L
                        BotDifficulty.EXPERTO -> 750L
                    }
                    delay(waitMs)
                    awaitBlockingPresentation()
                    val latest = hostEngineState ?: break
                    if (latest.phase != GamePhase.PLAYING || latest.currentPlayer?.id != active.id) continue
                    // Strict sequential step: bot draws 1 card OR plays/passes — NEVER both simultaneously!
                    var next = ArcanaBotEngine.performBotTurnStep(latest)
                    if (next == latest) {
                        next = ArcanaGameEngine.passOrEndTurn(latest, forceSystemSkip = true)
                    }
                    if (next == latest) break
                    val norm = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                        next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                    } else next
                    val addedCards = (norm.discardPile.size - latest.discardPile.size).coerceAtLeast(0)
                    val drewCount = (norm.players.firstOrNull { it.id == active.id }?.hand?.size ?: 0) - active.hand.size
                    hostEngineState = norm
                    val sharedEv = buildHostPresentation(latest, norm)
                    repo.commitEngineState(_uiState.value.room ?: break, norm, presentationEvent = sharedEv)
                    if (addedCards > 0) {
                        repeat(addedCards) { idx ->
                            audio.play(if (idx == addedCards - 1) ArcanaSfx.TABLE_HIT else ArcanaSfx.PLAY_CARD)
                            if (idx < addedCards - 1) delay(150L)
                        }
                    } else if (drewCount > 0) {
                        audio.play(ArcanaSfx.DRAW)
                        // Let draw animation & count update settle completely on all clients before next step
                        delay(520L)
                    }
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
        if (type != OnlineActionType.REGISTER_UNO_RESPONSE &&
            (st.activeTurnTransfer != null || st.activeMezclaAnim != null)
        ) {
            return
        }
        viewModelScope.launch {
            audio.play(ArcanaSfx.SELECT)
            repo.submitAction(room, type, cardIds, targetId, secondTargetId, color, direction, flag)
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "No se pudo enviar la acción.") }
                }
        }
    }

    private fun recordOnlineCareerMatch(snap: OnlineRoomSnapshot) {
        val selfSeat = snap.players.find { it.uid == selfUid } ?: return
        val seatStats = snap.playerStats[selfSeat.id]
        val won = snap.winnerId == selfSeat.id || snap.finalScores.any { it.playerId == selfSeat.id && it.isWinner }
        val awardTitle = snap.matchAwards.find { it.playerId == selfSeat.id }?.title.orEmpty()
        val matchId = "${snap.roomCode}_${snap.winnerId.orEmpty()}_${snap.turnNumber}"
        val summary = CareerMatchSummary(
            matchId = matchId,
            roomCode = snap.roomCode,
            finishedAtMs = System.currentTimeMillis(),
            won = won,
            playerCount = snap.players.size.coerceIn(2, 8),
            cardsPlayed = seatStats?.cardsPlayed ?: 0,
            skillsUsed = seatStats?.specialCardsPlayed ?: 0,
            turnsSurvived = seatStats?.turnsSurvived ?: snap.turnNumber,
            awardTitle = awardTitle,
            finishReason = snap.finishReason.take(160)
        )
        val updatedLocal = _uiState.value.careerStats.recordMatch(summary)
        if (updatedLocal !== _uiState.value.careerStats) {
            settingsRepo.saveCareerStats(updatedLocal)
            _uiState.update { it.copy(careerStats = updatedLocal) }
        }
        viewModelScope.launch {
            repo.recordCareerMatchResult(summary).onSuccess { remoteUpdated ->
                val merged = _uiState.value.careerStats.mergeWith(remoteUpdated)
                settingsRepo.saveCareerStats(merged)
                _uiState.update { it.copy(careerStats = merged) }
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
        hostEngineState = null
        lastSeenPresentationId = 0L
        blockingPresentationUntilMs = 0L
        pausedAtRoomVersion = null
        pausedAtTurnNumber = null
        processedNonces.clear()
        _uiState.update {
            it.copy(
                room = null,
                activeRoomCode = null,
                myPrivateHand = emptyList(),
                activeSkillPresentation = null,
                activeTurnTransfer = null,
                activeMezclaAnim = null
            )
        }
    }

    override fun onCleared() {
        detachRoom()
        super.onCleared()
    }
}
