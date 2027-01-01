package com.example.arcana

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.arcana.audio.ArcanaAudio
import com.example.arcana.audio.ArcanaSfx
import com.example.arcana.data.*
import com.example.arcana.engine.*
import com.example.arcana.ui.components.RouletteShotPresentation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class AppDestination {
    data object Home : AppDestination()
    data object PlayModePicker : AppDestination()
    data object SetupMatch : AppDestination()
    data object SkillLibrary : AppDestination()
    data object SkillCatalog : AppDestination()
    data object RandomizationCeremony : AppDestination()
    data object ManualSwipeSelection : AppDestination()
    data object EnCasaGame : AppDestination()
    data object OnlineInfo : AppDestination()
    data object SoloTool : AppDestination()
    data object Settings : AppDestination()
}

enum class SelectionOrigin {
    EN_CASA,
    SOLO_TOOL
}

data class ArcanaUiState(
    val destination: AppDestination = AppDestination.Home,
    val selectionOrigin: SelectionOrigin = SelectionOrigin.EN_CASA,
    val skills: List<SkillSlot> = SkillLibrary.officialSlots(),
    val confirmedMatchSkills: List<Int> = emptyList(),
    val ceremonySkills: List<Int> = emptyList(),
    val ceremonyRevealedCount: Int = 0,
    val ceremonyCompleted: Boolean = false,
    val manualSelection: SkillSelectorEngine.ManualSelectionState? = null,
    // Match setup config
    val setupPlayers: List<Player> = listOf(
        Player(id = "p1", name = "Jugador 1", type = PlayerType.HUMAN),
        Player(id = "p2", name = "Sombra", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO),
        Player(id = "p3", name = "Oráculo", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO),
        Player(id = "p4", name = "Valquiria", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO)
    ),
    val setupStartingPlayerIndex: Int = 0,
    val setupDirection: TurnDirection = TurnDirection.CLOCKWISE,
    val setupManualEndTurn: Boolean = false,
    // Live games
    val enCasaState: EnCasaGameState? = null,
    val enCasaUndoCount: Int = 0,
    val toolState: ToolMatchState = ToolMatchState(),
    val toolUndoCount: Int = 0,
    // Saved session summaries
    val hasSavedEnCasa: Boolean = false,
    val savedEnCasaLabel: String = "",
    val hasSavedTool: Boolean = false,
    val savedToolLabel: String = "",
    // Global overlays & audio
    val showSelected16Sheet: Boolean = false,
    val statusToast: String? = null,
    val audioSettings: AudioSettings = AudioSettings(),
    val gameSettings: GameSettings = GameSettings.DEFAULT,
    val activeVisualEvent: VisualEvent? = null,
    val activeCardFlights: List<VisualEvent> = emptyList(),
    val activeCardDraw: CardDrawStep? = null,
    val drawSeatCountsOverride: Map<String, Int>? = null,
    val drawPileCountOverride: Int? = null,
    val hiddenHandCardIds: Set<String> = emptySet(),
    val activeColorSearch: ColorSearchAnimState? = null,
    val activeSkillPresentation: SkillPresentationState? = null,
    val activeOjoExchange: OjoDeSenuExchangeAnimState? = null,
    val activeDivideArena: DivideArenaAnimState? = null,
    val activeInstantNotification: InstantSkillNotification? = null,
    val activeInstantNotifications: List<InstantSkillNotification> = emptyList(),
    val activeTurnTransfer: TurnTransferState? = null,
    val activeMezclaAnim: MezclaImperfectaAnimState? = null,
    val busquedaSelectedTargetId: String? = null,
    val isDrawSequenceActive: Boolean = false,
    val activeNotification: String? = null,
    val notificationQueue: List<String> = emptyList(),
    val unoBotReactedIds: Set<String> = emptySet(),
    val unoHumanTappedId: String? = null,
    val isBotThinking: Boolean = false,
    val thinkingBotName: String = "",
    val botLifecycleState: BotTurnLifecycleState = BotTurnLifecycleState.IDLE,
    val isLocalMatchPaused: Boolean = false,
    val isIntentionalPause: Boolean = false,
    val activeRouletteShot: RouletteShotPresentation? = null,
    val awaitingManualContinue: Boolean = false,
    val pendingContinueReason: String? = null,
    val learningHint: String? = null,
    val activeReactions: Map<String, PlayerReactionEvent> = emptyMap(),
    val onlineAvailability: OnlineAvailability = OnlineAvailability(
        isBackendConfigured = true,
        message = "Salas privadas de 5 dígitos activas con sincronización en tiempo real."
    )
) {
    /**
     * Estado global explícito de animaciones para evitar que humanos o bots interfieran
     * durante secuencias bloqueantes o transferencias de turno.
     */
    val animationPlaybackState: AnimationPlaybackState
        get() = when {
            activeMezclaAnim != null -> AnimationPlaybackState.BLOCKING
            activeTurnTransfer != null -> AnimationPlaybackState.BLOCKING
            isDrawSequenceActive -> AnimationPlaybackState.BLOCKING
            activeColorSearch != null -> AnimationPlaybackState.BLOCKING
            activeOjoExchange != null -> AnimationPlaybackState.BLOCKING
            activeDivideArena?.phase == DivideArenaPhase.DISINTEGRATING -> AnimationPlaybackState.BLOCKING
            activeSkillPresentation?.playbackState == AnimationPlaybackState.BLOCKING -> AnimationPlaybackState.BLOCKING
            activeVisualEvent?.type in setOf(
                VisualEventType.SKIP_TURN,
                VisualEventType.REVERSE_DIR,
                VisualEventType.DECK_ROTATION,
                VisualEventType.ROULETTE_SHOT
            ) -> AnimationPlaybackState.BLOCKING
            enCasaState?.phase == GamePhase.PROCEDURE_PAUSED -> AnimationPlaybackState.DECISION_REQUIRED
            activeInstantNotifications.isNotEmpty() || activeInstantNotification != null || activeVisualEvent != null || activeCardFlights.isNotEmpty() ->
                AnimationPlaybackState.DECORATIVE
            else -> AnimationPlaybackState.FINISHED
        }
}

class ArcanaViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ArcanaDatabase.getInstance(application)
    private val repository = ArcanaRepository(db.arcanaDao())
    private val settingsRepo = GameSettingsRepository(application)
    val audio = ArcanaAudio(application)
    private val onlineRepo: OnlineMatchRepository = UnavailableOnlineMatchRepository()

    private val enCasaUndoStack = ArrayDeque<EnCasaGameState>()
    private val toolUndoStack = ArrayDeque<ToolMatchState>()
    private var visualEventSeq = 0L
    private var dealingJob: Job? = null
    private var unoRaceJob: Job? = null
    private var activeUnoRaceProcId: String? = null
    private var notificationJob: Job? = null
    private var drawQueueJob: Job? = null
    private val pendingDrawQueue = ArrayDeque<CardDrawStep>()
    private var colorSearchJob: Job? = null
    private var pendingColorSearchCommit: EnCasaGameState? = null
    private var presentationJob: Job? = null
    private val pendingPresentations = ArrayDeque<SkillPresentationState>()
    private var instantNotifJob: Job? = null
    private val pendingInstantNotifs = ArrayDeque<InstantSkillNotification>()
    private var turnTransferJob: Job? = null
    private var mezclaAnimJob: Job? = null
    private val presentedEffectIds = mutableSetOf<String>()
    private val presentedProcedureIds = mutableSetOf<String>()
    private var lastDrawTapMs = 0L
    private var playActionInFlight = false
    private var rouletteActionInFlight = false
    private var rouletteShotSeq = 0L
    private var rouletteShotJob: Job? = null
    private var botJob: Job? = null
    private var persistEnCasaJob: Job? = null
    @Volatile
    private var pendingPersistSnapshot: Pair<EnCasaGameState, List<EnCasaGameState>>? = null
    private val botTurnLifecycle = BotTurnLifecycleController()

    private val initialSettings = settingsRepo.load()
    private val initialSetupPlayers: List<Player> = run {
        val base = ArcanaUiState().setupPlayers
        val savedName = initialSettings.accountDisplayName.trim().take(24)
        val savedChar = initialSettings.accountCharacterId?.takeIf { ArcanaCharacters.byId(it) != null }
        val humanChar = ArcanaCharacters.resolve(savedChar, 0)
        val botChars = ArcanaCharacters.ALL.filter { it.id != humanChar.id }.shuffled().take((base.size - 1).coerceAtLeast(0))
        val updated = base.mapIndexed { idx, p ->
            if (idx == 0) {
                p.copy(
                    name = savedName.ifBlank { p.name },
                    characterId = humanChar.id
                )
            } else {
                val botChar = botChars.getOrNull(idx - 1) ?: ArcanaCharacters.resolve(null, idx)
                p.copy(
                    name = botChar.defaultName,
                    difficulty = BotDifficulty.EXPERTO,
                    characterId = botChar.id
                )
            }
        }
        ArcanaCharacters.ensureUniqueRoster(updated)
    }

    private val _uiState = MutableStateFlow(
        ArcanaUiState(
            setupPlayers = initialSetupPlayers,
            onlineAvailability = onlineRepo.availability,
            gameSettings = initialSettings,
            audioSettings = initialSettings.toAudioSettings()
        )
    )
    val uiState: StateFlow<ArcanaUiState> = _uiState.asStateFlow()

    init {
        audio.settings = initialSettings.toAudioSettings()
        viewModelScope.launch {
            repository.skillPreferences.collect { prefs ->
                val map = prefs.associate { it.slotNumber to it.enabled }
                _uiState.update { current ->
                    current.copy(
                        skills = applyOverridesToSkills(
                            current.skills.map { slot ->
                                if (slot.isReserved) slot
                                else slot.copy(enabled = map[slot.slotNumber] ?: true)
                            },
                            current.gameSettings.skillOverrides
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.enCasaSession.collect { entity ->
                _uiState.update {
                    it.copy(
                        hasSavedEnCasa = entity != null,
                        savedEnCasaLabel = entity?.summaryLabel.orEmpty()
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.toolSession.collect { entity ->
                _uiState.update {
                    it.copy(
                        hasSavedTool = entity != null,
                        savedToolLabel = entity?.summaryLabel.orEmpty()
                    )
                }
            }
        }
    }

    // ---------------- NAVIGATION ----------------

    fun navigateTo(dest: AppDestination) {
        val leavingGame = _uiState.value.destination == AppDestination.EnCasaGame && dest != AppDestination.EnCasaGame
        val enteringGame = _uiState.value.destination != AppDestination.EnCasaGame && dest == AppDestination.EnCasaGame
        if (leavingGame) {
            pauseForNavigationAway()
        }
        audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(destination = dest) }
        if (enteringGame) {
            resumeFromNavigationReturn()
        }
    }

    fun goBack() {
        audio.play(ArcanaSfx.SELECT)
        if (_uiState.value.destination == AppDestination.EnCasaGame) {
            cancelDealingAndAudio()
            pauseForNavigationAway()
        }
        _uiState.update { state ->
            val target = when (state.destination) {
                AppDestination.Home -> AppDestination.Home
                AppDestination.PlayModePicker -> AppDestination.Home
                AppDestination.OnlineInfo -> AppDestination.PlayModePicker
                AppDestination.SetupMatch -> AppDestination.PlayModePicker
                AppDestination.SkillLibrary -> if (state.selectionOrigin == SelectionOrigin.SOLO_TOOL) AppDestination.SoloTool else AppDestination.SetupMatch
                AppDestination.SkillCatalog -> AppDestination.Home
                AppDestination.RandomizationCeremony -> AppDestination.SkillLibrary
                AppDestination.ManualSwipeSelection -> AppDestination.SkillLibrary
                AppDestination.EnCasaGame -> AppDestination.Home
                AppDestination.SoloTool -> AppDestination.Home
                AppDestination.Settings -> AppDestination.Home
            }
            state.copy(destination = target)
        }
    }

    private var previousDestBeforeSettings: AppDestination = AppDestination.Home

    fun openSettings() {
        val current = _uiState.value.destination
        if (current != AppDestination.Settings) {
            previousDestBeforeSettings = current
        }
        audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(destination = AppDestination.Settings) }
    }

    fun closeSettings() {
        audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(destination = previousDestBeforeSettings) }
    }

    private fun applyOverridesToSkills(
        base: List<SkillSlot>,
        overrides: Map<Int, SkillOverride>
    ): List<SkillSlot> = base.map { slot ->
        if (slot.isReserved || slot.skillId == null) return@map slot
        val official = SkillLibrary.byId(slot.skillId, overrides)
        slot.copy(
            description = official.description,
            effectSummary = official.effectSummary,
            durationLabel = official.durationLabel
        )
    }

    fun openSkillSelection(origin: SelectionOrigin) {
        audio.play(ArcanaSfx.SELECT)
        _uiState.update {
            it.copy(selectionOrigin = origin, destination = AppDestination.SkillLibrary)
        }
    }

    fun toggleSelected16Sheet(show: Boolean) {
        _uiState.update { it.copy(showSelected16Sheet = show) }
    }

    fun clearToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    // ---------------- AUDIO & SETTINGS ----------------

    fun updateGameSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_uiState.value.gameSettings)
        val nextAudio = next.toAudioSettings()
        settingsRepo.save(next)
        audio.settings = nextAudio
        _uiState.update {
            it.copy(
                gameSettings = next,
                audioSettings = nextAudio,
                skills = applyOverridesToSkills(it.skills, next.skillOverrides)
            )
        }
    }

    fun updateSkillOverride(slotNumber: Int, override: SkillOverride) {
        updateGameSettings { gs ->
            gs.copy(skillOverrides = gs.skillOverrides + (slotNumber to override))
        }
        _uiState.update { it.copy(statusToast = "Personalización guardada para futuras partidas.") }
    }

    fun clearSkillOverride(slotNumber: Int) {
        updateGameSettings { gs ->
            gs.copy(skillOverrides = gs.skillOverrides - slotNumber)
        }
    }

    fun updateAccountProfile(displayName: String, characterId: String?) {
        val cleanName = displayName.trim().take(24)
        val validCharId = characterId?.takeIf { ArcanaCharacters.byId(it) != null }
        updateGameSettings { gs ->
            gs.copy(
                accountDisplayName = cleanName,
                accountCharacterId = validCharId
            )
        }
        _uiState.update { state ->
            val updatedRoster = if (state.setupPlayers.isNotEmpty() && state.setupPlayers.first().type == PlayerType.HUMAN) {
                ArcanaCharacters.ensureUniqueRoster(
                    state.setupPlayers.mapIndexed { idx, p ->
                        if (idx == 0) {
                            p.copy(
                                name = cleanName.ifBlank { p.name },
                                characterId = validCharId ?: p.characterId
                            )
                        } else p
                    }
                )
            } else state.setupPlayers
            state.copy(
                setupPlayers = updatedRoster,
                statusToast = "Perfil de cuenta guardado."
            )
        }
        audio.play(ArcanaSfx.CONFIRM)
    }

    fun toggleFavoriteCharacter(characterId: String) {
        if (ArcanaCharacters.byId(characterId) == null) return
        updateGameSettings { gs ->
            val current = gs.favoriteCharacterIds.toMutableList()
            if (characterId in current) {
                current.removeAll { it == characterId }
            } else {
                current.add(characterId)
            }
            gs.copy(favoriteCharacterIds = current.distinct())
        }
        audio.play(ArcanaSfx.SELECT)
    }

    fun resetAllSettings() {
        val current = _uiState.value.gameSettings
        // Preserve persistent account profile & favorite stars even when resetting speed/audio/skill overrides.
        val defaults = GameSettings.DEFAULT.copy(
            accountDisplayName = current.accountDisplayName,
            accountCharacterId = current.accountCharacterId,
            favoriteCharacterIds = current.favoriteCharacterIds
        )
        settingsRepo.save(defaults)
        audio.settings = defaults.toAudioSettings()
        _uiState.update {
            it.copy(
                gameSettings = defaults,
                audioSettings = defaults.toAudioSettings(),
                skills = applyOverridesToSkills(it.skills, emptyMap()),
                statusToast = "Velocidades y audio restablecidos (perfil y estrellas conservados)."
            )
        }
        audio.play(ArcanaSfx.CONFIRM)
    }

    fun toggleMute() {
        updateGameSettings { it.copy(muted = !it.muted) }
        if (!_uiState.value.audioSettings.muted) audio.play(ArcanaSfx.SELECT)
        else audio.stopAllSfx()
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        updateGameSettings { it.copy(animationsEnabled = enabled) }
        if (!enabled) {
            if (_uiState.value.enCasaState?.phase == GamePhase.DEALING) {
                skipDealingAnimation()
            } else {
                flushActiveSequences()
                _uiState.update { it.copy(activeVisualEvent = null, activeCardFlights = emptyList()) }
            }
        }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        updateGameSettings { it.copy(graphicsQuality = quality) }
        audio.play(ArcanaSfx.SELECT)
    }

    fun setPaceMode(mode: GamePaceMode) {
        updateGameSettings { it.applyPaceMode(mode) }
        audio.play(ArcanaSfx.SELECT)
    }

    fun setLearningModeEnabled(enabled: Boolean) {
        updateGameSettings { it.copy(learningModeEnabled = enabled) }
        _uiState.update { st ->
            val hint = if (enabled && st.enCasaState != null) {
                ArcanaPaceController.buildLearningHint(null, st.enCasaState, st.gameSettings.skillOverrides)
            } else null
            st.copy(learningHint = hint)
        }
    }

    fun setLocalPrivacyModeEnabled(enabled: Boolean) {
        updateGameSettings { it.copy(localPrivacyModeEnabled = enabled) }
        if (!enabled) {
            val g = _uiState.value.enCasaState
            if (g != null && g.phase == GamePhase.AWAITING_PASS_DEVICE) {
                val revealed = g.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                _uiState.update { it.copy(enCasaState = revealed) }
                persistEnCasa(revealed)
            }
        }
    }

    /** Oculta manualmente la mano privada en partidas locales con varios humanos para pasar el teléfono. */
    fun hideCurrentHand() {
        val g = _uiState.value.enCasaState ?: return
        val humanCount = g.players.count { it.type == PlayerType.HUMAN }
        val current = g.currentPlayer ?: return
        if (!_uiState.value.gameSettings.localPrivacyModeEnabled) return
        if (humanCount <= 1 || current.type != PlayerType.HUMAN) return
        if (g.phase != GamePhase.PLAYING || !g.handRevealedForCurrentPlayer) return
        val locked = g.copy(
            phase = GamePhase.AWAITING_PASS_DEVICE,
            handRevealedForCurrentPlayer = false
        )
        _uiState.update { it.copy(enCasaState = locked) }
        persistEnCasa(locked)
    }

    fun setLocalMatchPaused(paused: Boolean) {
        if (paused) {
            cancelBotJobAndResetUi(MatchPauseReason.INTENTIONAL_PAUSE)
            audio.stopAllSfx()
            _uiState.update {
                it.copy(
                    isLocalMatchPaused = true,
                    isIntentionalPause = true,
                    isBotThinking = false,
                    thinkingBotName = "",
                    botLifecycleState = botTurnLifecycle.state
                )
            }
        } else {
            botTurnLifecycle.resume(clearingReason = MatchPauseReason.INTENTIONAL_PAUSE)
            botTurnLifecycle.resume(clearingReason = null)
            _uiState.update {
                it.copy(
                    isLocalMatchPaused = false,
                    isIntentionalPause = false,
                    botLifecycleState = botTurnLifecycle.state
                )
            }
            scheduleBotIfNeeded()
        }
    }

    /** Salir de la pantalla sin destruir la partida ni bloquear permanentemente el turno del bot. */
    fun pauseForNavigationAway() {
        if (_uiState.value.enCasaState?.phase == GamePhase.FINISHED) return
        val reason = if (_uiState.value.isIntentionalPause) {
            MatchPauseReason.INTENTIONAL_PAUSE
        } else {
            MatchPauseReason.NAVIGATION_AWAY
        }
        cancelBotJobAndResetUi(reason)
        audio.stopAllSfx()
        _uiState.update {
            it.copy(
                isBotThinking = false,
                thinkingBotName = "",
                activeVisualEvent = null,
                botLifecycleState = botTurnLifecycle.state
            )
        }
    }

    /** Reanuda la ejecución segura al regresar a EnCasaGame (respetando si había pausa intencional). */
    fun resumeFromNavigationReturn() {
        val resumed = botTurnLifecycle.resume(clearingReason = MatchPauseReason.NAVIGATION_AWAY)
        _uiState.update {
            it.copy(
                isLocalMatchPaused = it.isIntentionalPause,
                isBotThinking = false,
                thinkingBotName = "",
                botLifecycleState = botTurnLifecycle.state
            )
        }
        val curr = _uiState.value.enCasaState
        if (resumed && !_uiState.value.isIntentionalPause && curr?.phase == GamePhase.DEALING && dealingJob?.isActive != true) {
            skipDealingAnimation()
            return
        }
        if (resumed && !_uiState.value.isIntentionalPause) {
            scheduleBotIfNeeded()
        }
    }

    /** Suspensión de app (ON_PAUSE/ON_STOP): libera la corrutina de forma segura sin perder estado. */
    fun suspendForBackground() {
        if (_uiState.value.enCasaState?.phase == GamePhase.FINISHED) return
        val reason = if (_uiState.value.isIntentionalPause) {
            MatchPauseReason.INTENTIONAL_PAUSE
        } else {
            MatchPauseReason.APP_SUSPENDED
        }
        cancelBotJobAndResetUi(reason)
        audio.stopAllSfx()
        _uiState.update {
            it.copy(
                isBotThinking = false,
                thinkingBotName = "",
                botLifecycleState = botTurnLifecycle.state
            )
        }
    }

    /** Retorno a primer plano (ON_RESUME): continúa automáticamente solo si no fue pausa intencional. */
    fun resumeFromForeground() {
        if (_uiState.value.destination != AppDestination.EnCasaGame) return
        if (_uiState.value.isIntentionalPause) return
        val resumed = botTurnLifecycle.resume(clearingReason = MatchPauseReason.APP_SUSPENDED)
        _uiState.update {
            it.copy(
                isLocalMatchPaused = false,
                isBotThinking = false,
                thinkingBotName = "",
                botLifecycleState = botTurnLifecycle.state
            )
        }
        val curr = _uiState.value.enCasaState
        if (resumed && curr?.phase == GamePhase.DEALING && dealingJob?.isActive != true) {
            skipDealingAnimation()
            return
        }
        if (resumed) {
            scheduleBotIfNeeded()
        }
    }

    private fun cancelBotJobAndResetUi(reason: MatchPauseReason) {
        botJob?.cancel()
        botJob = null
        botJobActive = false
        rouletteShotJob?.cancel()
        rouletteShotJob = null
        rouletteActionInFlight = false
        botTurnLifecycle.cancelActive(reason)
    }

    fun confirmContinueEvent() {
        _uiState.update { it.copy(awaitingManualContinue = false, pendingContinueReason = null) }
        audio.play(ArcanaSfx.SELECT)
        scheduleBotIfNeeded()
    }

    private fun applyPrivacyPolicy(state: EnCasaGameState, gs: GameSettings): EnCasaGameState =
        if (!gs.localPrivacyModeEnabled && state.phase == GamePhase.AWAITING_PASS_DEVICE) {
            state.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        } else state

    fun setMasterVolume(vol: Float) = updateGameSettings { it.copy(masterVolume = vol.coerceIn(0f, 1f)) }
    fun setSfxVolume(vol: Float) = updateGameSettings { it.copy(sfxVolume = vol.coerceIn(0f, 1f)) }
    fun setMusicVolume(vol: Float) = updateGameSettings { it.copy(musicVolume = vol.coerceIn(0f, 1f)) }

    private fun enqueueNotification(message: String) {
        if (message.isBlank()) return
        _uiState.update { st ->
            if (st.activeNotification == null) {
                st.copy(activeNotification = message)
            } else {
                st.copy(notificationQueue = st.notificationQueue + message)
            }
        }
        startNotificationDrainIfNeeded()
    }

    private fun startNotificationDrainIfNeeded() {
        if (notificationJob?.isActive == true) return
        notificationJob = viewModelScope.launch {
            while (_uiState.value.activeNotification != null) {
                val baseMs = ArcanaPaceController.eventHudDurationMs(_uiState.value.gameSettings)
                delayRespectingPause(baseMs.coerceIn(2200L, 6500L))
                _uiState.update { st ->
                    if (st.notificationQueue.isEmpty()) {
                        st.copy(activeNotification = null)
                    } else {
                        st.copy(
                            activeNotification = st.notificationQueue.first(),
                            notificationQueue = st.notificationQueue.drop(1)
                        )
                    }
                }
            }
        }
    }

    private suspend fun delayRespectingPause(totalMs: Long) {
        var remaining = totalMs.coerceAtLeast(0L)
        while (remaining > 0L) {
            while (_uiState.value.isLocalMatchPaused || _uiState.value.awaitingManualContinue) {
                delay(60L)
            }
            val chunk = remaining.coerceAtMost(80L)
            delay(chunk)
            if (!_uiState.value.isLocalMatchPaused && !_uiState.value.awaitingManualContinue) {
                remaining -= chunk
            }
        }
    }

    private suspend fun awaitBotReady(waitForBlockingAnim: Boolean = true, maxBlockingWaitMs: Long = 10_000L) {
        var waitedBlockingMs = 0L
        while (
            _uiState.value.isLocalMatchPaused ||
            _uiState.value.awaitingManualContinue ||
            (waitForBlockingAnim && _uiState.value.animationPlaybackState == AnimationPlaybackState.BLOCKING)
        ) {
            val blockedByAnimOnly = !_uiState.value.isLocalMatchPaused &&
                !_uiState.value.awaitingManualContinue &&
                waitForBlockingAnim &&
                _uiState.value.animationPlaybackState == AnimationPlaybackState.BLOCKING
            if (blockedByAnimOnly && waitedBlockingMs >= maxBlockingWaitMs) {
                // Safety valve: release orphaned blocking animation flags if their owning job is gone
                _uiState.update { st ->
                    st.copy(
                        activeTurnTransfer = if (turnTransferJob?.isActive == true) st.activeTurnTransfer else null,
                        activeMezclaAnim = if (mezclaAnimJob?.isActive == true) st.activeMezclaAnim else null,
                        isDrawSequenceActive = if (drawQueueJob?.isActive == true) st.isDrawSequenceActive else false,
                        activeColorSearch = if (colorSearchJob?.isActive == true) st.activeColorSearch else null,
                        activeSkillPresentation = if (presentationJob?.isActive == true) st.activeSkillPresentation else null,
                        activeVisualEvent = null,
                        activeOjoExchange = null
                    )
                }
                break
            }
            delay(60L)
            if (blockedByAnimOnly) waitedBlockingMs += 60L
        }
    }

    private fun emitVisualEvent(event: VisualEvent) {
        if (!_uiState.value.gameSettings.animationsEnabled) return
        val id = ++visualEventSeq
        val tagged = event.copy(id = id)
        _uiState.update { it.copy(activeVisualEvent = tagged) }
        viewModelScope.launch {
            delay(tagged.durationMs.coerceAtLeast(300L))
            _uiState.update { st ->
                if (st.activeVisualEvent?.id == id) st.copy(activeVisualEvent = null) else st
            }
        }
    }

    private fun emitCardFlight(event: VisualEvent) {
        if (!_uiState.value.gameSettings.animationsEnabled) return
        val id = ++visualEventSeq
        val tagged = event.copy(id = id)
        _uiState.update { st ->
            st.copy(activeCardFlights = (st.activeCardFlights + tagged).takeLast(12))
        }
        viewModelScope.launch {
            delay(tagged.durationMs.coerceAtLeast(550L) + 120L)
            _uiState.update { st ->
                st.copy(activeCardFlights = st.activeCardFlights.filterNot { it.id == id })
            }
        }
    }

    private fun enqueueSequentialCardDraws(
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
                    if (!_uiState.value.gameSettings.animationsEnabled) {
                        pendingDrawQueue.clear()
                        break
                    }
                    if (step.playPenaltySfx) {
                        audio.play(ArcanaSfx.PENALTY)
                    }
                    audio.play(ArcanaSfx.DRAW)
                    _uiState.update { it.copy(activeCardDraw = step, isDrawSequenceActive = true) }

                    delay(step.durationMs.coerceIn(220L, 1200L))

                    // Land this single card: increment target count +1, reveal in hand, step drawPile down -1
                    _uiState.update { st ->
                        val updatedCounts = (st.drawSeatCountsOverride ?: emptyMap()).toMutableMap()
                        val prevShown = updatedCounts[step.targetId]
                            ?: st.enCasaState?.players?.find { it.id == step.targetId }?.hand?.size
                            ?: 0
                        val realMax = st.enCasaState?.players?.find { it.id == step.targetId }?.hand?.size ?: (prevShown + 1)
                        updatedCounts[step.targetId] = (prevShown + 1).coerceAtMost(realMax)

                        val nextDeckCount = st.drawPileCountOverride?.let { c ->
                            if (c > 0) c - 1 else st.enCasaState?.drawPile?.size ?: 0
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
                        drawPileCountOverride = if (st.activeColorSearch != null) st.drawPileCountOverride else null,
                        hiddenHandCardIds = emptySet(),
                        isDrawSequenceActive = st.activeColorSearch != null
                    )
                }
            }
        }
    }

    private fun startColorSearchSequence(curr: EnCasaGameState, color: CardColor, targetId: String) {
        if (colorSearchJob?.isActive == true) return
        val proc = curr.pendingProcedure ?: return
        val targetIdx = curr.players.indexOfFirst { it.id == targetId }
        if (targetIdx < 0) return
        val target = curr.players[targetIdx]
        val next = ArcanaGameEngine.resolveBusquedaColorida(curr, color, targetId)
        if (!_uiState.value.gameSettings.animationsEnabled) {
            updateEnCasa({ next }, ArcanaSfx.SKILL_REVEAL)
            return
        }

        // Determine exact inspected cards from the real draw pile BEFORE committing next
        val foundIdx = curr.drawPile.indexOfFirst { it.color == color }
        val inspectedCards = if (foundIdx >= 0) {
            curr.drawPile.take(foundIdx + 1)
        } else {
            curr.drawPile
        }
        val matchedCardId = if (foundIdx >= 0) curr.drawPile[foundIdx].id else null

        // Identify donor & stolen card if deck had no matching color (derived directly from engine diff)
        var donorId: String? = null
        var donorName: String? = null
        var stolenCard: ArcanaCard? = null
        if (foundIdx < 0) {
            val prevTargetIds = target.hand.map { it.id }.toSet()
            val afterTarget = next.players.find { it.id == targetId }
            stolenCard = afterTarget?.hand?.firstOrNull { it.id !in prevTargetIds }
            if (stolenCard != null) {
                val donor = curr.players.firstOrNull { p -> p.id != targetId && p.hand.any { it.id == stolenCard.id } }
                donorId = donor?.id
                donorName = donor?.name
            }
        }

        val anchorIdx = 0
        val relSeatIndex = (targetIdx - anchorIdx + curr.players.size) % curr.players.size.coerceAtLeast(1)
        val searchId = ++visualEventSeq
        val reduced = _uiState.value.gameSettings.reducedMotion
        val fastTail = inspectedCards.size > 10
        // 20% duration reduction on individual card draw animations
        val baseFlyMs = when {
            reduced -> 240L
            fastTail -> 256L
            else -> 496L
        }
        val basePauseMs = when {
            reduced -> 72L
            fastTail -> 64L
            else -> 176L
        }

        // Save undo snapshot before holding pending commit state
        enCasaUndoStack.addLast(curr)
        while (enCasaUndoStack.size > 12) enCasaUndoStack.removeFirst()
        pendingColorSearchCommit = next

        val activatorIdx = curr.players.indexOfFirst { it.id == proc.activatorPlayerId }.coerceAtLeast(0)
        val activator = curr.players[activatorIdx]
        val lupaPresentation = if (_uiState.value.gameSettings.animationsEnabled) {
            SkillPresentationBuilder.toUiState(
                event = SkillPresentationBuilder.forColorSearch(
                    eventId = ++visualEventSeq,
                    activatorId = activator.id,
                    activatorName = activator.name,
                    targetId = target.id,
                    targetName = target.name,
                    color = color
                ),
                players = curr.players,
                anchorIdx = anchorIdx
            ).let { pres ->
                if (reduced) pres.copy(durationMs = 1500L) else pres
            }
        } else null

        // Step 1: Lock interaction immediately and show the magnifying-glass intro FIRST
        // (activeColorSearch stays null until the magnifying glass finishes!)
        _uiState.update { st ->
            st.copy(
                isDrawSequenceActive = true,
                drawPileCountOverride = curr.drawPile.size,
                activeColorSearch = null,
                activeSkillPresentation = lupaPresentation ?: st.activeSkillPresentation
            )
        }

        colorSearchJob = viewModelScope.launch {
            try {
                if (lupaPresentation != null) {
                    audio.skillAudio.playSearchDrawCard(0, matched = false)
                    delay(lupaPresentation.durationMs.coerceIn(1200L, 4000L))
                    _uiState.update { st ->
                        if (st.activeSkillPresentation?.id == lupaPresentation.id) {
                            st.copy(activeSkillPresentation = null)
                        } else st
                    }
                }

                // Step 2: NOW reveal the search tray and scan the deck card by card
                _uiState.update { st ->
                    st.copy(
                        activeColorSearch = ColorSearchAnimState(
                            id = searchId,
                            targetId = targetId,
                            targetName = target.name,
                            targetRelSeatIndex = relSeatIndex,
                            requestedColor = color,
                            inspectedCards = inspectedCards,
                            currentFlightIndex = -1,
                            currentFlightDurationMs = baseFlyMs,
                            revealedCount = 0,
                            matchedCardId = matchedCardId,
                            donorId = donorId,
                            donorName = donorName,
                            stolenCard = stolenCard,
                            phase = ColorSearchPhase.SEARCHING,
                            targetCharacterId = target.characterId
                        )
                    )
                }

                for (idx in inspectedCards.indices) {
                    val flyMs = if (idx >= 8 && matchedCardId == null) 176L else baseFlyMs
                    val pauseMs = if (idx >= 8 && matchedCardId == null) 44L else basePauseMs
                    val isLastMatch = matchedCardId != null && inspectedCards[idx].id == matchedCardId
                    audio.play(ArcanaSfx.DRAW)
                    audio.skillAudio.playSearchDrawCard(idx, matched = isLastMatch)
                    _uiState.update { st ->
                        val cs = st.activeColorSearch ?: return@update st
                        st.copy(
                            activeColorSearch = cs.copy(
                                currentFlightIndex = idx,
                                currentFlightDurationMs = flyMs
                            )
                        )
                    }
                    delay(flyMs)
                    val remainingInDeck = (curr.drawPile.size - (idx + 1)).coerceAtLeast(0)
                    _uiState.update { st ->
                        val cs = st.activeColorSearch ?: return@update st
                        st.copy(
                            drawPileCountOverride = remainingInDeck,
                            activeColorSearch = cs.copy(
                                currentFlightIndex = -1,
                                revealedCount = idx + 1
                            )
                        )
                    }
                    if (isLastMatch) break
                    if (idx < inspectedCards.lastIndex) delay(pauseMs)
                }

                if (matchedCardId != null) {
                    audio.skillAudio.playGoldenLensTransform(color, eventKey = "search_golden_$searchId")
                    audio.skillAudio.playColorFoundConfirm(color, eventKey = "search_found_$searchId")
                    _uiState.update { st ->
                        val cs = st.activeColorSearch ?: return@update st
                        st.copy(
                            activeColorSearch = cs.copy(
                                phase = ColorSearchPhase.FOUND,
                                currentFlightIndex = -1
                            )
                        )
                    }
                    delay(if (reduced) 900L else 1450L)
                } else {
                    audio.play(if (stolenCard != null) ArcanaSfx.SWAP else ArcanaSfx.EFFECT_EXPIRE)
                    _uiState.update { st ->
                        val cs = st.activeColorSearch ?: return@update st
                        st.copy(
                            activeColorSearch = cs.copy(
                                phase = ColorSearchPhase.NOT_FOUND,
                                currentFlightIndex = -1
                            )
                        )
                    }
                    delay(if (reduced) 950L else 1550L)
                }

                val commitState = pendingColorSearchCommit ?: next
                pendingColorSearchCommit = null
                _uiState.update { st ->
                    st.copy(
                        enCasaState = commitState,
                        enCasaUndoCount = enCasaUndoStack.size,
                        activeColorSearch = null,
                        drawPileCountOverride = null,
                        busquedaSelectedTargetId = null,
                        isDrawSequenceActive = drawQueueJob?.isActive == true
                    )
                }
                if (commitState.phase == GamePhase.FINISHED) audio.play(ArcanaSfx.VICTORY)
                enqueueInstantSkillNotification(
                    InstantSkillNotification(
                        id = ++visualEventSeq,
                        skillId = SkillId.BUSQUEDA_COLORIDA,
                        skillName = "Búsqueda Colorida",
                        activatorId = activator.id,
                        activatorName = activator.name,
                        activatorRelSeatIndex = activatorIdx % curr.players.size.coerceAtLeast(1),
                        targetId = target.id,
                        targetName = target.name,
                        targetRelSeatIndex = relSeatIndex,
                        colorParam = color,
                        durationMs = 3000L,
                        activatorCharacterId = activator.characterId,
                        targetCharacterId = target.characterId
                    )
                )
                persistEnCasa(commitState)
                startUnoRaceIfNeeded(commitState)
                scheduleBotIfNeeded()
            } finally {
                colorSearchJob = null
                if (lupaPresentation != null) {
                    _uiState.update { st ->
                        if (st.activeSkillPresentation?.id == lupaPresentation.id) {
                            st.copy(activeSkillPresentation = null)
                        } else st
                    }
                }
                val remaining = pendingColorSearchCommit
                if (remaining != null) {
                    pendingColorSearchCommit = null
                    _uiState.update { st ->
                        st.copy(
                            enCasaState = remaining,
                            enCasaUndoCount = enCasaUndoStack.size,
                            activeColorSearch = null,
                            drawPileCountOverride = null,
                            isDrawSequenceActive = drawQueueJob?.isActive == true
                        )
                    }
                    persistEnCasa(remaining)
                }
            }
        }
    }

    private fun enqueueSkillPresentation(presentation: SkillPresentationState) {
        if (!_uiState.value.gameSettings.animationsEnabled) return
        pendingPresentations.addLast(presentation)
        if (presentationJob?.isActive == true) return
        presentationJob = viewModelScope.launch {
            try {
                while (pendingPresentations.isNotEmpty()) {
                    // Wait politely while a Búsqueda Colorida search tray is onscreen so presentations never collide
                    while (_uiState.value.activeColorSearch != null) {
                        delay(40L)
                    }
                    if (!_uiState.value.gameSettings.animationsEnabled) {
                        pendingPresentations.clear()
                        break
                    }
                    val item = pendingPresentations.removeFirst()
                    _uiState.update { it.copy(activeSkillPresentation = item) }
                    delay(item.durationMs.coerceIn(1200L, 4000L))
                    _uiState.update { st ->
                        if (st.activeSkillPresentation?.id == item.id) st.copy(activeSkillPresentation = null) else st
                    }
                }
            } finally {
                presentationJob = null
                _uiState.update { it.copy(activeSkillPresentation = null) }
            }
        }
    }

    private fun enqueueInstantSkillNotification(notif: InstantSkillNotification) {
        audio.skillAudio.playInstantSkillResolution(notif.skillId, eventKey = "instant_notif_${notif.id}")
        // Keep up to 4 concurrent instant skill notifications in the top magic panel without overlapping
        _uiState.update { st ->
            val updated = (st.activeInstantNotifications + notif).takeLast(4)
            st.copy(
                activeInstantNotification = updated.lastOrNull(),
                activeInstantNotifications = updated
            )
        }
        viewModelScope.launch {
            try {
                delay(notif.durationMs.coerceIn(1800L, 4200L))
            } finally {
                _uiState.update { st ->
                    val remaining = st.activeInstantNotifications.filterNot { it.id == notif.id }
                    st.copy(
                        activeInstantNotifications = remaining,
                        activeInstantNotification = remaining.lastOrNull()
                    )
                }
            }
        }
    }

    /**
     * Inicia la transición autoritativa de alma entre turnos y bloquea acciones de humanos y bots
     * hasta confirmar la transferencia (con limpieza garantizada en finally para evitar bloqueos).
     */
    private fun startTurnTransferGate(prev: EnCasaGameState, next: EnCasaGameState) {
        val fromId = prev.currentPlayer?.id ?: return
        val toId = next.currentPlayer?.id ?: return
        if (fromId == toId) return
        if (prev.phase == GamePhase.DEALING || next.phase == GamePhase.FINISHED) return
        val gs = _uiState.value.gameSettings
        if (!gs.animationsEnabled) return

        val durationMs = ArcanaPaceController.turnTransferDurationMs(gs)
        val transfer = TurnTransferState(
            id = ++visualEventSeq,
            fromPlayerId = fromId,
            toPlayerId = toId,
            direction = next.direction,
            activeColor = next.activeColor,
            durationMs = durationMs
        )
        turnTransferJob?.cancel()
        _uiState.update { it.copy(activeTurnTransfer = transfer) }
        turnTransferJob = viewModelScope.launch {
            try {
                delay(durationMs.coerceAtLeast(280L))
            } finally {
                if (_uiState.value.activeTurnTransfer?.id == transfer.id) {
                    _uiState.update { it.copy(activeTurnTransfer = null) }
                }
                if (turnTransferJob == kotlin.coroutines.coroutineContext[Job]) {
                    turnTransferJob = null
                }
            }
        }
    }

    /**
     * Coreografía coordinada y bloqueante de Mezcla Imperfecta:
     * Todos los jugadores entregan simultáneamente sus cartas desbloqueadas boca abajo al centro
     * (mostrando temporalmente 0 cartas mezclables), se barajan y se redistribuyen al azar.
     */
    private fun startMezclaImperfectaAnim(prev: EnCasaGameState, next: EnCasaGameState) {
        val gs = _uiState.value.gameSettings
        if (!gs.animationsEnabled) return
        val preLocked = prev.players.associate { p -> p.id to p.hand.count { prev.isCardLocked(it.id) } }
        val preUnlocked = prev.players.associate { p -> p.id to (p.hand.size - (preLocked[p.id] ?: 0)).coerceAtLeast(0) }
        val postUnlocked = next.players.associate { p -> p.id to (p.hand.size - (preLocked[p.id] ?: 0)).coerceAtLeast(0) }
        val totalUnlocked = preUnlocked.values.sum()
        val activatorId = prev.pendingProcedure?.activatorPlayerId ?: prev.currentPlayer?.id.orEmpty()
        val activatorName = prev.players.find { it.id == activatorId }?.name ?: "Jugador"
        val gatherMs = ArcanaPaceController.scaledDuration(620L, gs, minMs = 260L, maxMs = 1300L)
        val shuffleMs = ArcanaPaceController.scaledDuration(1180L, gs, minMs = 420L, maxMs = 2400L)
        val redistMs = ArcanaPaceController.scaledDuration(760L, gs, minMs = 300L, maxMs = 1500L)
        val anim = MezclaImperfectaAnimState(
            id = ++visualEventSeq,
            phase = MezclaImperfectaPhase.GATHER,
            activatorId = activatorId,
            activatorName = activatorName,
            preUnlockedCounts = preUnlocked,
            postUnlockedCounts = postUnlocked,
            lockedCounts = preLocked,
            totalUnlockedCards = totalUnlocked,
            gatherDurationMs = gatherMs,
            shuffleDurationMs = shuffleMs,
            redistributeDurationMs = redistMs
        )
        // Temporarily show 0 unlocked cards for every player while cards are in the center!
        val zeroUnlockedOverride = preLocked
        val hiddenAllUnlocked = next.players.flatMap { p -> p.hand.filterNot { next.isCardLocked(it.id) }.map { it.id } }.toSet()

        mezclaAnimJob?.cancel()
        _uiState.update {
            it.copy(
                activeMezclaAnim = anim,
                drawSeatCountsOverride = zeroUnlockedOverride,
                hiddenHandCardIds = it.hiddenHandCardIds + hiddenAllUnlocked
            )
        }
        mezclaAnimJob = viewModelScope.launch {
            try {
                audio.skillAudio.playMezclaGather("mezcla_g_${anim.id}")
                delay(gatherMs)
                _uiState.update { st ->
                    if (st.activeMezclaAnim?.id == anim.id) {
                        st.copy(activeMezclaAnim = anim.copy(phase = MezclaImperfectaPhase.SHUFFLE))
                    } else st
                }
                audio.skillAudio.playMezclaShuffle("mezcla_s_${anim.id}")
                delay(shuffleMs)
                _uiState.update { st ->
                    if (st.activeMezclaAnim?.id == anim.id) {
                        st.copy(activeMezclaAnim = anim.copy(phase = MezclaImperfectaPhase.REDISTRIBUTE))
                    } else st
                }
                audio.skillAudio.playMezclaRedistribute("mezcla_r_${anim.id}")
                delay(redistMs)
            } finally {
                _uiState.update { st ->
                    if (st.activeMezclaAnim?.id == anim.id) {
                        st.copy(
                            activeMezclaAnim = null,
                            drawSeatCountsOverride = null,
                            hiddenHandCardIds = st.hiddenHandCardIds - hiddenAllUnlocked
                        )
                    } else st
                }
                if (mezclaAnimJob == kotlin.coroutines.coroutineContext[Job]) {
                    mezclaAnimJob = null
                }
            }
        }
    }

    fun selectBusquedaTarget(targetId: String?) {
        if (targetId != null) audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(busquedaSelectedTargetId = targetId) }
    }

    private fun skillIdForEffect(type: ActiveEffectType): SkillId = when (type) {
        ActiveEffectType.VINCULO_DE_SANGRE -> SkillId.VINCULO_DE_SANGRE
        ActiveEffectType.BAJO_CERO -> SkillId.BAJO_CERO
        ActiveEffectType.COLOR_PROHIBIDO -> SkillId.COLOR_PROHIBIDO
        ActiveEffectType.DALTONISMO_GLOBAL -> SkillId.DALTONISMO_GLOBAL
        ActiveEffectType.MALDICION_DEL_MENDIGO -> SkillId.MALDICION_DEL_MENDIGO
        ActiveEffectType.DOMO_IMPENETRABLE -> SkillId.DOMO_IMPENETRABLE
        ActiveEffectType.MALA_FORTUNA -> SkillId.MALA_FORTUNA
        ActiveEffectType.CADENAS_PERPETUAS -> SkillId.CADENAS_PERPETUAS
        ActiveEffectType.EPIDEMIA -> SkillId.EPIDEMIA
    }

    private fun emitSkillPresentationsForTransition(prev: EnCasaGameState, next: EnCasaGameState) {
        if (prev.phase == GamePhase.DEALING) return
        val n = next.players.size.coerceAtLeast(1)
        val prevEffectIds = prev.activeEffects.map { it.id }.toSet()
        val newEffects = next.activeEffects.filter { it.id !in prevEffectIds && it.id !in presentedEffectIds }

        // Keep Búsqueda Colorida target selection clean when its procedure ends/starts
        if (prev.pendingProcedure?.id != next.pendingProcedure?.id) {
            _uiState.update { it.copy(busquedaSelectedTargetId = null) }
        }

        // 1. Pre-HUD cinematic presentation ONLY for skills that do not depend on a future choice.
        //    - BUSQUEDA_COLORIDA fires AFTER (color, targetId) is chosen, BEFORE deck search.
        //    - COLOR_PROHIBIDO fires AFTER resolveColorProhibido commits the real forbidden color.
        //    - DIVIDE_Y_VENCERAS & MALA_SELECCION go straight to their selector HUD (no extra first HUD).
        //    - OJO_DE_SENU plays its single eagle animation ONLY after cards are selected and confirmed.
        val startedProc = next.pendingProcedure
        val startedByBot = startedProc?.let { sp -> next.players.find { it.id == sp.activatorPlayerId }?.type == PlayerType.BOT } == true
        if (startedProc != null &&
            startedProc.id != prev.pendingProcedure?.id &&
            startedProc.id !in presentedProcedureIds &&
            startedProc.type != PendingProcedureType.CHOOSE_COLOR_WHEEL &&
            startedProc.type != PendingProcedureType.VINCULO_DE_SANGRE &&
            startedProc.type != PendingProcedureType.EL_ULTIMO &&
            (startedByBot || startedProc.type != PendingProcedureType.DIVIDE_Y_VENCERAS) &&
            (startedByBot || startedProc.type != PendingProcedureType.MALA_SELECCION) &&
            (startedByBot || startedProc.type != PendingProcedureType.OJO_DE_SENU) &&
            startedProc.type != PendingProcedureType.BUSQUEDA_COLORIDA &&
            startedProc.type != PendingProcedureType.COLOR_PROHIBIDO &&
            _uiState.value.gameSettings.animationsEnabled
        ) {
            val skillId = startedProc.skillSlotNumber?.let { SkillId.fromSlot(it) }
            if (skillId != null) {
                if (presentedProcedureIds.size > 200) presentedProcedureIds.clear()
                presentedProcedureIds += startedProc.id
                val activatorIdx = next.players.indexOfFirst { it.id == startedProc.activatorPlayerId }.coerceAtLeast(0)
                val activator = next.players[activatorIdx]
                enqueueSkillPresentation(
                    SkillPresentationState(
                        id = ++visualEventSeq,
                        skillId = skillId,
                        skillName = startedProc.skillName,
                        activatorId = activator.id,
                        activatorName = activator.name,
                        activatorRelSeatIndex = activatorIdx % n,
                        colorParam = null,
                        variantColor = null,
                        headlineText = "${activator.name} · ${startedProc.skillName}",
                        durationMs = 1700L,
                        playbackState = AnimationPlaybackState.BLOCKING,
                        activatorCharacterId = activator.characterId
                    )
                )
            }
        }

        // 2. Newly applied temporary effects (Blood Bond plays its bespoke 2-character interlocking-rings pact cinematic!)
        newEffects.forEach { eff ->
            if (presentedEffectIds.size > 200) presentedEffectIds.clear()
            presentedEffectIds += eff.id
            val skillId = skillIdForEffect(eff.type)
            val activatorIdx = next.players.indexOfFirst { it.id == eff.sourcePlayerId }.coerceAtLeast(0)
            val activator = next.players[activatorIdx]
            val targetIdx = eff.targetPlayerId?.let { tId -> next.players.indexOfFirst { it.id == tId } }?.takeIf { it >= 0 }
            val target = targetIdx?.let { next.players[it] }

            val headline = when {
                eff.type == ActiveEffectType.VINCULO_DE_SANGRE && target != null ->
                    "${activator.name} ↔ ${target.name}"
                eff.type == ActiveEffectType.COLOR_PROHIBIDO && eff.colorParam != null ->
                    "${activator.name} · Sin ${eff.colorParam.label}"
                eff.type == ActiveEffectType.DALTONISMO_GLOBAL ->
                    "Daltonismo · ${activator.name}"
                eff.type == ActiveEffectType.EPIDEMIA ->
                    "Epidemia · ${activator.name}"
                target != null ->
                    "${eff.type.label} · ${target.name}"
                else ->
                    "${eff.type.label} · ${activator.name}"
            }

            if (_uiState.value.gameSettings.animationsEnabled &&
                (eff.type == ActiveEffectType.VINCULO_DE_SANGRE || prev.pendingProcedure?.id !in presentedProcedureIds)
            ) {
                if (eff.type == ActiveEffectType.DOMO_IMPENETRABLE) {
                    audio.skillAudio.playDomeActivate("dome_${eff.id}")
                }
                enqueueSkillPresentation(
                    SkillPresentationState(
                        id = ++visualEventSeq,
                        skillId = skillId,
                        skillName = eff.type.label,
                        activatorId = activator.id,
                        activatorName = activator.name,
                        activatorRelSeatIndex = activatorIdx % n,
                        targetId = target?.id,
                        targetName = target?.name,
                        targetRelSeatIndex = targetIdx?.let { it % n },
                        colorParam = eff.colorParam,
                        headlineText = headline,
                        durationMs = when (eff.type) {
                            ActiveEffectType.COLOR_PROHIBIDO -> 2400L
                            ActiveEffectType.VINCULO_DE_SANGRE -> 2200L
                            else -> 1900L
                        },
                        playbackState = AnimationPlaybackState.BLOCKING,
                        activatorCharacterId = activator.characterId,
                        targetCharacterId = target?.characterId
                    )
                )
            }
            prev.pendingProcedure?.id?.let { presentedProcedureIds += it }
        }

        // 3. Completed instant skill procedures -> show 3s top instant notification (icon, activator, affected)
        val finishedProc = prev.pendingProcedure
        if (finishedProc != null &&
            next.pendingProcedure == null &&
            newEffects.isEmpty() &&
            finishedProc.type != PendingProcedureType.CHOOSE_COLOR_WHEEL &&
            finishedProc.type != PendingProcedureType.BUSQUEDA_COLORIDA
        ) {
            val skillId = finishedProc.skillSlotNumber?.let { SkillId.fromSlot(it) }
            if (skillId != null) {
                val activatorIdx = next.players.indexOfFirst { it.id == finishedProc.activatorPlayerId }.coerceAtLeast(0)
                val activator = next.players[activatorIdx]
                val targetIdx = finishedProc.targetPlayerId?.let { tId -> next.players.indexOfFirst { it.id == tId } }?.takeIf { it >= 0 }
                val target = targetIdx?.let { next.players[it] }
                enqueueInstantSkillNotification(
                    InstantSkillNotification(
                        id = ++visualEventSeq,
                        skillId = skillId,
                        skillName = finishedProc.skillName,
                        activatorId = activator.id,
                        activatorName = activator.name,
                        activatorRelSeatIndex = activatorIdx % n,
                        targetId = target?.id,
                        targetName = target?.name,
                        targetRelSeatIndex = targetIdx?.let { it % n },
                        colorParam = finishedProc.selectedColor,
                        durationMs = 3000L,
                        activatorCharacterId = activator.characterId,
                        targetCharacterId = target?.characterId
                    )
                )
                // Skip OJO_DE_SENU (dedicated eagle exchange animation) and DIVIDE_Y_VENCERAS (already shows ash-to-deck animation inside its selector HUD, no redundant final HUD!).
                if (finishedProc.id !in presentedProcedureIds &&
                    finishedProc.type != PendingProcedureType.OJO_DE_SENU &&
                    finishedProc.type != PendingProcedureType.DIVIDE_Y_VENCERAS &&
                    _uiState.value.gameSettings.animationsEnabled
                ) {
                    presentedProcedureIds += finishedProc.id
                    val headline = if (target != null && target.id != activator.id) {
                        "${activator.name} → ${target.name}"
                    } else {
                        "${activator.name} · ${finishedProc.skillName}"
                    }
                    enqueueSkillPresentation(
                        SkillPresentationState(
                            id = ++visualEventSeq,
                            skillId = skillId,
                            skillName = finishedProc.skillName,
                            activatorId = activator.id,
                            activatorName = activator.name,
                            activatorRelSeatIndex = activatorIdx % n,
                            targetId = target?.id,
                            targetName = target?.name,
                            targetRelSeatIndex = targetIdx?.let { it % n },
                            colorParam = finishedProc.selectedColor,
                            headlineText = headline,
                            durationMs = 2200L,
                            activatorCharacterId = activator.characterId,
                            targetCharacterId = target?.characterId
                        )
                    )
                }
            }
        }
    }

    private fun flushActiveSequences(discardPendingCommit: Boolean = false) {
        drawQueueJob?.cancel()
        drawQueueJob = null
        pendingDrawQueue.clear()
        val pendingSearch = if (discardPendingCommit) null else pendingColorSearchCommit
        pendingColorSearchCommit = null
        colorSearchJob?.cancel()
        colorSearchJob = null
        presentationJob?.cancel()
        presentationJob = null
        pendingPresentations.clear()
        instantNotifJob?.cancel()
        instantNotifJob = null
        pendingInstantNotifs.clear()
        turnTransferJob?.cancel()
        turnTransferJob = null
        mezclaAnimJob?.cancel()
        mezclaAnimJob = null
        rouletteShotJob?.cancel()
        rouletteShotJob = null
        playActionInFlight = false
        rouletteActionInFlight = false
        _uiState.update { st ->
            val nextGame = pendingSearch ?: st.enCasaState
            st.copy(
                enCasaState = nextGame,
                enCasaUndoCount = enCasaUndoStack.size,
                activeCardDraw = null,
                drawSeatCountsOverride = null,
                drawPileCountOverride = null,
                hiddenHandCardIds = emptySet(),
                activeColorSearch = null,
                activeSkillPresentation = null,
                activeOjoExchange = null,
                activeDivideArena = null,
                activeInstantNotification = null,
                activeInstantNotifications = emptyList(),
                activeTurnTransfer = null,
                activeMezclaAnim = null,
                activeRouletteShot = null,
                busquedaSelectedTargetId = null,
                isDrawSequenceActive = false
            )
        }
        if (pendingSearch != null) persistEnCasa(pendingSearch)
    }

    private fun cancelDealingAndAudio() {
        dealingJob?.cancel()
        dealingJob = null
        unoRaceJob?.cancel()
        unoRaceJob = null
        activeUnoRaceProcId = null
        quienDaMasRevealShownAtMs.clear()
        flushActiveSequences()
        audio.stopAllSfx()
    }

    override fun onCleared() {
        super.onCleared()
        cancelDealingAndAudio()
        notificationJob?.cancel()
        audio.release()
    }

    // ---------------- MATCH SETUP ----------------

    fun randomizeSetupPlayerName(id: String) {
        _uiState.update { state ->
            val used = state.setupPlayers.filter { it.id != id }.map { it.name }
            val nextName = ArcanaNames.randomUnique(used)
            state.copy(
                setupPlayers = state.setupPlayers.map { p ->
                    if (p.id == id) p.copy(name = nextName) else p
                }
            )
        }
    }

    fun addSetupPlayer() {
        _uiState.update { state ->
            if (state.setupPlayers.size >= 8) return@update state
            val nextNum = state.setupPlayers.size + 1
            val occupied = state.setupPlayers.mapIndexed { idx, p ->
                ArcanaCharacters.resolve(p.characterId, idx).id
            }
            val freeCharId = ArcanaCharacters.firstAvailableId(occupied)
            val freeChar = ArcanaCharacters.byId(freeCharId)
            val randomName = freeChar?.defaultName ?: ArcanaNames.randomUnique(state.setupPlayers.map { it.name })
            val newPlayer = Player(
                id = "p_${System.currentTimeMillis()}_$nextNum",
                name = randomName,
                type = PlayerType.BOT,
                difficulty = BotDifficulty.MEDIO,
                characterId = freeCharId
            )
            state.copy(setupPlayers = ArcanaCharacters.ensureUniqueRoster(state.setupPlayers + newPlayer))
        }
    }

    fun selectSetupCharacter(playerId: String, characterId: String, updatedName: String): String? {
        val current = _uiState.value.setupPlayers
        val result = ArcanaCharacters.selectCharacter(
            players = current,
            targetPlayerId = playerId,
            requestedCharacterId = characterId,
            applyDefaultName = false
        )
        return when (result) {
            is CharacterSelectionResult.OccupiedByHuman ->
                "Personaje ocupado por ${result.holderName}. Elige otro."
            is CharacterSelectionResult.Applied -> {
                val cleanName = updatedName.trim().ifBlank { result.assignedCharacter.defaultName }.take(24)
                val finalPlayers = result.updatedPlayers.map { p ->
                    if (p.id == playerId) p.copy(name = cleanName) else p
                }
                _uiState.update { it.copy(setupPlayers = finalPlayers) }
                audio.play(ArcanaSfx.SELECT)
                null
            }
        }
    }

    fun randomizeSetupCharacter(playerId: String): Pair<ArcanaCharacter, String> {
        val result = ArcanaCharacters.randomizeForPlayer(
            players = _uiState.value.setupPlayers,
            targetPlayerId = playerId,
            assignDefaultName = true
        )
        _uiState.update { it.copy(setupPlayers = result.updatedPlayers) }
        audio.play(ArcanaSfx.SELECT)
        return result.assignedCharacter to result.assignedCharacter.defaultName
    }

    fun selectLiveCharacter(playerId: String, characterId: String, updatedName: String): String? {
        if (_uiState.value.enCasaState != null) {
            return "No se puede editar el personaje una vez iniciada la partida."
        }
        return null
    }

    fun randomizeLiveCharacter(playerId: String): Pair<ArcanaCharacter, String> {
        val game = _uiState.value.enCasaState
        val idx = game?.players?.indexOfFirst { it.id == playerId } ?: -1
        val existingPlayer = game?.players?.getOrNull(idx)
        val ch = if (existingPlayer != null) {
            ArcanaCharacters.resolve(existingPlayer.characterId, idx.coerceAtLeast(0))
        } else {
            ArcanaCharacters.ALL.first()
        }
        return ch to (existingPlayer?.name ?: ch.defaultName)
    }

    fun removeSetupPlayer(id: String) {
        _uiState.update { state ->
            if (state.setupPlayers.size <= 2) return@update state
            val filtered = state.setupPlayers.filterNot { it.id == id }
            state.copy(
                setupPlayers = filtered,
                setupStartingPlayerIndex = state.setupStartingPlayerIndex.coerceIn(0, filtered.lastIndex)
            )
        }
    }

    fun updateSetupPlayer(id: String, name: String, type: PlayerType, difficulty: BotDifficulty) {
        _uiState.update { state ->
            state.copy(
                setupPlayers = state.setupPlayers.map { p ->
                    if (p.id == id) p.copy(name = name, type = type, difficulty = difficulty) else p
                }
            )
        }
    }

    fun setSetupStartingPlayer(index: Int) {
        _uiState.update { it.copy(setupStartingPlayerIndex = index.coerceIn(0, it.setupPlayers.lastIndex)) }
        audio.play(ArcanaSfx.SELECT)
    }

    fun setSetupDirection(dir: TurnDirection) {
        _uiState.update { it.copy(setupDirection = dir) }
        audio.play(ArcanaSfx.REVERSE)
    }

    fun setSetupManualEndTurn(enabled: Boolean) {
        _uiState.update { it.copy(setupManualEndTurn = enabled) }
    }

    /**
     * Botón de dado de «En Casa»:
     * - Mínimo 3 y máximo 8 participantes.
     * - El primer personaje siempre es Persona y ninguna otra Persona registrada se reemplaza.
     * - Todos los bots generados se configuran en EXPERTO.
     * - Sortea aleatoriamente las 16 habilidades habilitadas.
     */
    fun randomizeSetupQuickMatch() {
        val state = _uiState.value
        val nextPlayers = ArcanaNames.buildQuickRandomPlayers(state.setupPlayers)
        val humanCount = nextPlayers.count { it.type == PlayerType.HUMAN }
        val botCount = nextPlayers.count { it.type == PlayerType.BOT }

        if (!SkillSelectorEngine.canRandomize(state.skills)) {
            _uiState.update {
                it.copy(
                    setupPlayers = nextPlayers,
                    setupStartingPlayerIndex = it.setupStartingPlayerIndex.coerceIn(0, nextPlayers.lastIndex),
                    statusToast = "Alineación lista (${nextPlayers.size} jug.: $humanCount pers. + $botCount bots Experto). Habilita al menos 16 habilidades."
                )
            }
            return
        }

        viewModelScope.launch {
            val prevSigs = repository.getCycleSignatures()
            val (pickedSkills, resetCycle) = SkillSelectorEngine.drawRandom16(state.skills, prevSigs)
            repository.recordCycleSignature(SkillSelectorEngine.signatureOf(pickedSkills), resetCycle)
            _uiState.update {
                it.copy(
                    setupPlayers = nextPlayers,
                    setupStartingPlayerIndex = it.setupStartingPlayerIndex.coerceIn(0, nextPlayers.lastIndex),
                    confirmedMatchSkills = pickedSkills,
                    statusToast = "Partida lista: ${nextPlayers.size} jug. ($humanCount pers., $botCount bots Experto) · 16 habilidades al azar."
                )
            }
        }
    }

    // ---------------- SKILL LIBRARY & SELECTION ----------------

    fun toggleSkillEnabled(slotNumber: Int) {
        val current = _uiState.value.skills.find { it.slotNumber == slotNumber } ?: return
        if (current.isReserved) return
        val newEnabled = !current.enabled
        viewModelScope.launch { repository.setSkillEnabled(slotNumber, newEnabled) }
        audio.play(ArcanaSfx.SELECT)
    }

    fun startRandomizationCeremony() {
        val state = _uiState.value
        if (!SkillSelectorEngine.canRandomize(state.skills)) {
            _uiState.update {
                it.copy(statusToast = "Se necesitan al menos 16 habilidades habilitadas para sortear.")
            }
            return
        }
        viewModelScope.launch {
            val prevSigs = repository.getCycleSignatures()
            val (picked, resetCycle) = SkillSelectorEngine.drawRandom16(state.skills, prevSigs)
            repository.recordCycleSignature(SkillSelectorEngine.signatureOf(picked), resetCycle)

            // Actual selection is decided BEFORE animation begins!
            _uiState.update {
                it.copy(
                    confirmedMatchSkills = picked,
                    ceremonySkills = picked,
                    ceremonyRevealedCount = 0,
                    ceremonyCompleted = false,
                    destination = AppDestination.RandomizationCeremony
                )
            }
            // Reveal one skill at a time with synced roulette audio strictly inside the carousel UI
            for (i in 1..picked.size) {
                if (i == 1) {
                    delay(350L)
                } else {
                    delay(2050L)
                }
                val curr = _uiState.value
                if (curr.destination != AppDestination.RandomizationCeremony || curr.ceremonyCompleted) {
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        ceremonyRevealedCount = i,
                        ceremonyCompleted = false
                    )
                }
                if (i == picked.size) {
                    // Let the 16th skill finish its roulette spin & highlight before showing the summary grid
                    delay(2050L)
                    val afterLast = _uiState.value
                    if (afterLast.destination == AppDestination.RandomizationCeremony && !afterLast.ceremonyCompleted) {
                        audio.play(ArcanaSfx.COMPLETE)
                        _uiState.update { it.copy(ceremonyCompleted = true) }
                    }
                }
            }
        }
    }

    fun skipCeremony() {
        audio.play(ArcanaSfx.CONFIRM)
        _uiState.update {
            it.copy(
                ceremonyRevealedCount = it.ceremonySkills.size,
                ceremonyCompleted = true
            )
        }
    }

    fun startManualSelection() {
        val state = _uiState.value
        if (!SkillSelectorEngine.canRandomize(state.skills)) {
            _uiState.update {
                it.copy(statusToast = "Se necesitan al menos 16 habilidades habilitadas.")
            }
            return
        }
        val manual = SkillSelectorEngine.startManualSelection(state.skills)
        _uiState.update {
            it.copy(
                manualSelection = manual,
                destination = AppDestination.ManualSwipeSelection
            )
        }
    }

    fun manualSwipeDecide(accept: Boolean) {
        val manual = _uiState.value.manualSelection ?: return
        val next = SkillSelectorEngine.decide(manual, accept)
        audio.play(if (accept) ArcanaSfx.CONFIRM else ArcanaSfx.DISCARD)
        _uiState.update {
            it.copy(
                manualSelection = next,
                confirmedMatchSkills = if (next.isComplete) next.acceptedSlots else it.confirmedMatchSkills
            )
        }
    }

    fun manualSwipeUndo() {
        val manual = _uiState.value.manualSelection ?: return
        val prev = SkillSelectorEngine.undo(manual)
        audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(manualSelection = prev) }
    }

    fun manualSwipeAutocomplete() {
        val manual = _uiState.value.manualSelection ?: return
        val completed = SkillSelectorEngine.autocomplete(manual)
        audio.play(ArcanaSfx.CONFIRM)
        _uiState.update {
            it.copy(
                manualSelection = completed,
                confirmedMatchSkills = if (completed.isComplete) completed.acceptedSlots else it.confirmedMatchSkills,
                statusToast = if (completed.isComplete) "Selección completada (16/16)." else it.statusToast
            )
        }
    }

    fun manualSwipeRemoveAccepted(slotNumber: Int) {
        val manual = _uiState.value.manualSelection ?: return
        val updated = SkillSelectorEngine.removeAccepted(manual, slotNumber)
        audio.play(ArcanaSfx.DISCARD)
        _uiState.update {
            it.copy(
                manualSelection = updated,
                confirmedMatchSkills = if (updated.isComplete) updated.acceptedSlots else emptyList()
            )
        }
    }

    fun confirmSelectionAndProceed() {
        val state = _uiState.value
        if (state.confirmedMatchSkills.size != SkillLibrary.REQUIRED_MATCH_SKILLS) {
            _uiState.update { it.copy(statusToast = "Debes confirmar exactamente 16 habilidades.") }
            return
        }
        if (state.selectionOrigin == SelectionOrigin.SOLO_TOOL) {
            val updatedTool = state.toolState.copy(selectedSkillSlots = state.confirmedMatchSkills)
            saveToolInternal(updatedTool, pushUndo = true)
            _uiState.update { it.copy(destination = AppDestination.SoloTool) }
            audio.play(ArcanaSfx.CONFIRM)
        } else {
            launchEnCasaGame()
        }
    }

    // ---------------- EN CASA GAME ----------------

    fun launchEnCasaGame() {
        val state = _uiState.value
        if (state.confirmedMatchSkills.size != SkillLibrary.REQUIRED_MATCH_SKILLS) {
            _uiState.update {
                it.copy(
                    selectionOrigin = SelectionOrigin.EN_CASA,
                    destination = AppDestination.SkillLibrary,
                    statusToast = "Selecciona y confirma 16 habilidades antes de repartir."
                )
            }
            return
        }
        val randomStarterIdx = kotlin.random.Random.nextInt(state.setupPlayers.size.coerceAtLeast(1))
        val startedBase = applyPrivacyPolicy(
            ArcanaGameEngine.startNewGame(
                playersInput = state.setupPlayers,
                selectedSkillSlots = state.confirmedMatchSkills,
                startingPlayerIndex = randomStarterIdx,
                direction = state.setupDirection,
                manualEndTurnMode = state.setupManualEndTurn,
                skillOverrides = state.gameSettings.skillOverrides
            ),
            state.gameSettings
        )
        val starterName = startedBase.currentPlayer?.name ?: "Jugador 1"
        val started = startedBase.copy(lastEffectBanner = "Sorteo inicial: empieza $starterName")
        cancelBotJobAndResetUi(MatchPauseReason.NONE)
        botTurnLifecycle.resetForNewMatch()
        cancelDealingAndAudio()
        quienDaMasRevealShownAtMs.clear()
        enCasaUndoStack.clear()
        enqueueNotification("Sorteo inicial: empieza $starterName")
        val animsOn = state.gameSettings.animationsEnabled
        if (animsOn) {
            audio.play(ArcanaSfx.SHUFFLE)
            _uiState.update {
                it.copy(
                    enCasaState = started.copy(phase = GamePhase.DEALING),
                    enCasaUndoCount = 0,
                    destination = AppDestination.EnCasaGame,
                    isLocalMatchPaused = false,
                    isIntentionalPause = false,
                    awaitingManualContinue = false,
                    pendingContinueReason = null,
                    isBotThinking = false,
                    thinkingBotName = "",
                    activeVisualEvent = null,
                    activeRouletteShot = null,
                    botLifecycleState = BotTurnLifecycleState.IDLE,
                    activeNotification = null,
                    notificationQueue = emptyList(),
                    unoBotReactedIds = emptySet(),
                    unoHumanTappedId = null
                )
            }
            persistEnCasa(started)
            dealingJob = viewModelScope.launch {
                val dealStepMs = _uiState.value.gameSettings.dealCardMs.coerceIn(100L, 900L)
                val totalCards = started.players.size * DeckFactory.CARDS_PER_PLAYER
                delay(750L)
                repeat(totalCards) {
                    if (_uiState.value.enCasaState?.phase != GamePhase.DEALING || !_uiState.value.gameSettings.animationsEnabled) {
                        audio.stopAllSfx()
                        return@launch
                    }
                    audio.play(ArcanaSfx.DEAL)
                    delay(dealStepMs)
                }
                delay(380L)
                audio.stopAllSfx()
                _uiState.update { st ->
                    val g = st.enCasaState ?: return@update st
                    if (g.phase != GamePhase.DEALING) st
                    else st.copy(
                        enCasaState = g.copy(phase = started.phase),
                        isBotThinking = false,
                        thinkingBotName = ""
                    )
                }
                if (!_uiState.value.isLocalMatchPaused && !_uiState.value.isIntentionalPause) {
                    botTurnLifecycle.resume(clearingReason = null)
                }
                scheduleBotIfNeeded()
            }
        } else {
            _uiState.update {
                it.copy(
                    enCasaState = started,
                    enCasaUndoCount = 0,
                    destination = AppDestination.EnCasaGame,
                    isLocalMatchPaused = false,
                    isIntentionalPause = false,
                    awaitingManualContinue = false,
                    pendingContinueReason = null,
                    isBotThinking = false,
                    thinkingBotName = "",
                    activeVisualEvent = null,
                    activeRouletteShot = null,
                    botLifecycleState = BotTurnLifecycleState.IDLE,
                    activeNotification = null,
                    notificationQueue = emptyList(),
                    unoBotReactedIds = emptySet(),
                    unoHumanTappedId = null
                )
            }
            persistEnCasa(started)
            scheduleBotIfNeeded()
        }
    }

    fun skipDealingAnimation() {
        cancelDealingAndAudio()
        val curr = _uiState.value.enCasaState ?: return
        if (curr.phase != GamePhase.DEALING) return
        val gs = _uiState.value.gameSettings
        val humanCount = curr.players.count { it.type == PlayerType.HUMAN }
        val active = curr.currentPlayer
        val nextPhase = when {
            active?.type == PlayerType.HUMAN && humanCount > 1 && gs.localPrivacyModeEnabled -> GamePhase.AWAITING_PASS_DEVICE
            else -> GamePhase.PLAYING
        }
        val nextState = curr.copy(phase = nextPhase, handRevealedForCurrentPlayer = nextPhase == GamePhase.PLAYING)
        val hint = if (gs.learningModeEnabled) ArcanaPaceController.buildLearningHint(null, nextState, gs.skillOverrides) else null
        botTurnLifecycle.resume(clearingReason = null)
        _uiState.update {
            it.copy(
                enCasaState = nextState,
                isLocalMatchPaused = false,
                isIntentionalPause = false,
                awaitingManualContinue = false,
                pendingContinueReason = null,
                isBotThinking = false,
                thinkingBotName = "",
                learningHint = hint
            )
        }
        scheduleBotIfNeeded()
    }

    fun resumeSavedEnCasa() {
        viewModelScope.launch {
            val loaded = repository.loadEnCasa() ?: return@launch
            cancelBotJobAndResetUi(MatchPauseReason.NONE)
            botTurnLifecycle.resetForNewMatch()
            enCasaUndoStack.clear()
            enCasaUndoStack.addAll(loaded.second)
            _uiState.update {
                it.copy(
                    enCasaState = loaded.first,
                    enCasaUndoCount = enCasaUndoStack.size,
                    confirmedMatchSkills = loaded.first.selectedSkillSlots,
                    destination = AppDestination.EnCasaGame,
                    isLocalMatchPaused = false,
                    isIntentionalPause = false,
                    isBotThinking = false,
                    thinkingBotName = "",
                    activeRouletteShot = null,
                    botLifecycleState = BotTurnLifecycleState.RESUMING
                )
            }
            audio.play(ArcanaSfx.CONFIRM)
            scheduleBotIfNeeded()
        }
    }

    private fun updateEnCasa(transform: (EnCasaGameState) -> EnCasaGameState, sfx: ArcanaSfx? = null, recordUndo: Boolean = true) {
        val current = _uiState.value.enCasaState ?: return
        if (recordUndo) {
            enCasaUndoStack.addLast(current)
            while (enCasaUndoStack.size > 8) enCasaUndoStack.removeFirst()
        }
        val gs = _uiState.value.gameSettings
        val next = applyPrivacyPolicy(transform(current), gs)
        if (sfx != null) audio.play(sfx)
        if (next.phase == GamePhase.FINISHED && current.phase != GamePhase.FINISHED) {
            audio.play(finishSfxFor(next))
        } else if (next.recentlyExpired.isNotEmpty()) {
            val bajoCeroThaw = next.recentlyExpired.firstOrNull { it.label.equals("Bajo Cero", ignoreCase = true) }
            if (bajoCeroThaw != null) {
                audio.skillAudio.playBajoCeroThaw(eventKey = "thaw_${bajoCeroThaw.id}_${next.turnNumber}")
            } else {
                audio.play(ArcanaSfx.EFFECT_EXPIRE)
            }
        }
        handleStateTransitions(current, next)
        _uiState.update {
            it.copy(
                enCasaState = next,
                enCasaUndoCount = enCasaUndoStack.size
            )
        }
        persistEnCasa(next)
        startUnoRaceIfNeeded(next)
        scheduleBotIfNeeded()
    }

    private val quienDaMasRevealShownAtMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun emitTargetedHaptics(prev: EnCasaGameState, next: EnCasaGameState) {
        val gs = _uiState.value.gameSettings
        if (!gs.eventHapticsEnabled || prev.phase == GamePhase.DEALING) return
        val humanPlayers = next.players.filter { it.type == PlayerType.HUMAN }
        if (humanPlayers.isEmpty()) return
        // Single-human vs bots: that human always owns the phone.
        // Multi-human local: strictly the currently revealed seat holder (never vibrate while phone is masked!).
        val localHumanId: String = if (humanPlayers.size == 1) {
            humanPlayers.first().id
        } else {
            val active = if (prev.phase == GamePhase.PLAYING && prev.handRevealedForCurrentPlayer) prev.currentPlayer else null
            if (active?.type == PlayerType.HUMAN) active.id else return
        }
        val localPlayer = next.players.find { it.id == localHumanId } ?: return
        val prevLocal = prev.players.find { it.id == localHumanId } ?: return

        val prevEffects = prev.activeEffects.map { it.id }.toSet()
        val newEffectsOnLocal = next.activeEffects.filter { it.id !in prevEffects && it.targetPlayerId == localHumanId }
        val newlyFrozen = newEffectsOnLocal.any { it.type == ActiveEffectType.BAJO_CERO }
        val newlyNegSkill = newEffectsOnLocal.any {
            it.type == ActiveEffectType.MALA_FORTUNA ||
                it.type == ActiveEffectType.MALDICION_DEL_MENDIGO ||
                it.type == ActiveEffectType.CADENAS_PERPETUAS ||
                it.type == ActiveEffectType.VINCULO_DE_SANGRE
        }
        val prevSkips = prev.pendingForcedSkips[localHumanId] ?: 0
        val nextSkips = next.pendingForcedSkips[localHumanId] ?: 0
        val gotSkipped = nextSkips > prevSkips
        val prevPenalties = prev.playerStats[localHumanId]?.penaltiesReceived ?: 0
        val nextPenalties = next.playerStats[localHumanId]?.penaltiesReceived ?: 0
        val gotPenalty = nextPenalties > prevPenalties
        val gainedCards = nextLocalCardsGained(prevLocal, localPlayer)

        val (event, suffix) = when {
            newlyFrozen -> com.example.arcana.audio.ArcanaHapticEvent.FREEZE to "freeze"
            newlyNegSkill -> com.example.arcana.audio.ArcanaHapticEvent.NEGATIVE_SKILL to "neg_skill"
            gotSkipped -> com.example.arcana.audio.ArcanaHapticEvent.TURN_SKIPPED to "skip"
            gotPenalty -> com.example.arcana.audio.ArcanaHapticEvent.PENALTY to "penalty"
            gainedCards > 0 -> com.example.arcana.audio.ArcanaHapticEvent.CARD_DRAW to "draw_$gainedCards"
            else -> return
        }
        if (com.example.arcana.audio.ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = gs.eventHapticsEnabled,
                deviceSupportsVibration = audio.hasVibratorSupport(),
                affectedPlayerId = localHumanId,
                localHumanPlayerId = localHumanId,
                affectedPlayerType = localPlayer.type
            )
        ) {
            audio.vibrateEvent(event, eventKey = "casa_${next.matchId}_${next.turnNumber}_${next.history.size}_$suffix")
        }
    }

    private fun nextLocalCardsGained(prev: Player, next: Player): Int {
        val beforeIds = prev.hand.map { it.id }.toSet()
        return next.hand.count { it.id !in beforeIds }
    }

    private fun handleStateTransitions(prev: EnCasaGameState, next: EnCasaGameState) {
        if (next.deckRecycleCount > prev.deckRecycleCount) {
            enqueueNotification("Mazo reciclado (#${next.deckRecycleCount})")
            emitVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.DECK_RECYCLED,
                    amount = next.deckRecycleCount,
                    label = "Reciclaje #${next.deckRecycleCount}",
                    durationMs = 1300L
                )
            )
            audio.play(ArcanaSfx.SHUFFLE)
        }
        // Crisp crystalline deflection cue whenever Domo Impenetrable blocks a penalty
        val blockedIncreased = next.players.any { p ->
            val prevBlk = prev.playerStats[p.id]?.penaltiesBlocked ?: 0
            val nextBlk = next.playerStats[p.id]?.penaltiesBlocked ?: 0
            nextBlk > prevBlk
        }
        if (blockedIncreased) {
            audio.play(ArcanaSfx.SHIELD_BLOCK)
        }
        // Subtle atmospheric handoff cue on turn change (never during deal/finish)
        if (prev.currentPlayer?.id != next.currentPlayer?.id && prev.phase != GamePhase.DEALING && next.phase != GamePhase.FINISHED) {
            audio.play(ArcanaSfx.TURN_PASS)
        }
        // Targeted haptic feedback: strictly ONLY when an event affects the local human holding this device!
        emitTargetedHaptics(prev, next)
        // Track start timestamp when Quién Da Más enters revealReady so bots never dismiss before 3 s
        val nextProc = next.pendingProcedure
        if (nextProc != null && nextProc.type == PendingProcedureType.QUIEN_DA_MAS && nextProc.revealReady) {
            quienDaMasRevealShownAtMs.putIfAbsent(nextProc.id, System.currentTimeMillis())
        }
        // Trigger unified 3-second cinematic skill presentation for every temporary or instant skill activation
        emitSkillPresentationsForTransition(prev, next)
        // Two-level sequential card-by-card deliveries from Draw Pile -> exact player(s) in ENGINE ORDER:
        // Level 1: exact ordered recipients from `lastDrawDeliveries` (or real turn-order fallback).
        // Level 2: deliver ALL cards for recipient 1, confirm complete, THEN recipient 2, etc. (never interleaved, never fixed seat order!)
        val cameFromDeck = (next.drawPile.size < prev.drawPile.size) || (next.deckRecycleCount > prev.deckRecycleCount)
        val isElUltimoResolution = prev.pendingProcedure?.type == PendingProcedureType.EL_ULTIMO && next.pendingProcedure == null
        val isNormalDrawOnly = prev.currentPlayerIndex == next.currentPlayerIndex &&
            next.drawsThisTurn > prev.drawsThisTurn &&
            next.discardPile.size == prev.discardPile.size
        if (cameFromDeck && prev.phase != GamePhase.DEALING) {
            val gs = _uiState.value.gameSettings
            val animsOn = gs.animationsEnabled
            val reduced = gs.reducedMotion
            val penaltyStepMs = if (reduced) 190L else (gs.penaltyAnimMs * 0.65f).toLong().coerceIn(260L, 420L)
            val normalStepMs = if (reduced) 160L else (gs.drawCardMs * 0.70f).toLong().coerceIn(220L, 360L)
            val pauseBetweenCardsMs = if (reduced) 40L else 72L
            val pauseBetweenPlayersMs = if (reduced) 60L else 105L

            val steps = mutableListOf<CardDrawStep>()
            val initialCounts = mutableMapOf<String, Int>()
            val hiddenIds = mutableSetOf<String>()

            // Compute exact newly gained cards per player (by ID) once
            val newCardsByPlayer = mutableMapOf<String, MutableList<ArcanaCard>>()
            val beforeCountByPlayer = mutableMapOf<String, Int>()
            next.players.forEach { afterP ->
                val beforeP = prev.players.find { it.id == afterP.id } ?: return@forEach
                beforeCountByPlayer[afterP.id] = beforeP.hand.size
                val beforeIds = beforeP.hand.map { it.id }.toSet()
                val gained = afterP.hand.filter { it.id !in beforeIds }
                if (gained.isNotEmpty()) {
                    newCardsByPlayer[afterP.id] = gained.toMutableList()
                }
            }

            // Build authoritative two-level plan from newly recorded DrawDeliveryOrder entries first
            val prevDeliverySeqs = prev.lastDrawDeliveries.map { it.sequenceId }.toSet()
            val newDeliveries = next.lastDrawDeliveries.filter { it.sequenceId !in prevDeliverySeqs }
            val consumedCardIds = mutableSetOf<String>()

            data class PlannedBurst(val playerId: String, val playerName: String, val cards: List<ArcanaCard>, val isPenalty: Boolean, val reason: String)
            val plannedBursts = mutableListOf<PlannedBurst>()

            newDeliveries.forEach { delivery ->
                val available = newCardsByPlayer[delivery.playerId] ?: return@forEach
                val deliveredCards = delivery.cardIds.mapNotNull { cid ->
                    available.firstOrNull { it.id == cid && it.id !in consumedCardIds }
                }
                if (deliveredCards.isNotEmpty()) {
                    deliveredCards.forEach { consumedCardIds += it.id }
                    val isPenaltyBurst = delivery.isPenalty || !isNormalDrawOnly || deliveredCards.size >= 2
                    plannedBursts += PlannedBurst(
                        playerId = delivery.playerId,
                        playerName = delivery.playerName,
                        cards = deliveredCards,
                        isPenalty = isPenaltyBurst,
                        reason = delivery.reason
                    )
                }
            }

            // Fallback strictly ordered by REAL turn order & direction (never seat index 0..n-1!)
            val remainingByPlayer = newCardsByPlayer.mapValues { (_, list) ->
                list.filter { it.id !in consumedCardIds }
            }.filterValues { it.isNotEmpty() }
            if (remainingByPlayer.isNotEmpty()) {
                val orderedFallbackIds = ArcanaGameEngine.orderPlayerIdsByTurn(
                    state = prev,
                    targetIds = remainingByPlayer.keys,
                    startAfterPlayerId = prev.currentPlayer?.id,
                    direction = prev.direction
                )
                orderedFallbackIds.forEach { pid ->
                    val afterP = next.players.find { it.id == pid } ?: return@forEach
                    val cards = remainingByPlayer[pid].orEmpty()
                    if (cards.isNotEmpty()) {
                        plannedBursts += PlannedBurst(
                            playerId = pid,
                            playerName = afterP.name,
                            cards = cards,
                            isPenalty = !isNormalDrawOnly || cards.size >= 2,
                            reason = if (isElUltimoResolution) "¡El Último!" else "Penalización"
                        )
                    }
                }
            }

            // Emit strictly sequential bursts: ALL cards of recipient 1 finish before recipient 2 begins
            plannedBursts.forEach { burst ->
                val gained = burst.cards.size
                val isPenalty = burst.isPenalty
                val reasonLabel = when {
                    isElUltimoResolution -> "¡El Último! (+$gained)"
                    isPenalty -> "${burst.reason.take(22)} (+$gained)"
                    else -> "Robo (+$gained)"
                }
                if (isElUltimoResolution) {
                    enqueueNotification("¡El Último! ${burst.playerName} recibe +$gained cartas.")
                }
                if (animsOn) {
                    if (burst.playerId !in initialCounts) {
                        initialCounts[burst.playerId] = beforeCountByPlayer[burst.playerId] ?: 0
                    }
                    burst.cards.forEachIndexed { idx, card ->
                        hiddenIds += card.id
                        steps += CardDrawStep(
                            id = ++visualEventSeq,
                            card = card,
                            targetId = burst.playerId,
                            targetName = burst.playerName,
                            isPenalty = isPenalty,
                            stepIndex = idx + 1,
                            totalInBurst = gained,
                            reasonLabel = reasonLabel,
                            durationMs = if (isPenalty) penaltyStepMs else normalStepMs,
                            pauseAfterMs = if (idx < burst.cards.lastIndex) pauseBetweenCardsMs else pauseBetweenPlayersMs,
                            playPenaltySfx = isPenalty && gained >= 2 && idx == 0
                        )
                    }
                } else if (isPenalty && gained >= 2) {
                    audio.play(ArcanaSfx.PENALTY)
                }
            }
            if (steps.isNotEmpty()) {
                enqueueSequentialCardDraws(
                    steps = steps,
                    initialCounts = initialCounts,
                    initialDrawPileSize = prev.drawPile.size,
                    hiddenIds = hiddenIds
                )
            }
        }
        // Trigger clear notifications & SKIP_TURN visual when Mala Fortuna lost turns accumulate or execute one by one!
        val mfTargetIdNow = ArcanaGameEngine.malaFortunaTargetId(prev)
        val allSkipPids = (prev.pendingForcedSkips.keys + next.pendingForcedSkips.keys + listOfNotNull(mfTargetIdNow))
        val skipCardJustPlayed = prev.topDiscard?.id != next.topDiscard?.id && (
            next.topDiscard?.kind == CardKind.SKIP ||
                (next.topDiscard?.kind == CardKind.REVERSE && next.players.size == 2)
            )
        allSkipPids.forEach { pid ->
            val prevCount = prev.pendingForcedSkips[pid] ?: 0
            val nextCount = next.pendingForcedSkips[pid] ?: 0
            val victimName = next.players.find { it.id == pid }?.name ?: "Jugador"
            if (nextCount > prevCount) {
                enqueueNotification("$victimName acumula $nextCount turno(s) perdido(s) por Mala Fortuna.")
            } else if (prevCount > nextCount) {
                val remText = if (nextCount > 0) " (le quedan $nextCount)" else " (último pendiente)"
                enqueueNotification("$victimName pierde su turno por Mala Fortuna$remText.")
                emitVisualEvent(
                    VisualEvent(
                        id = 0L,
                        type = VisualEventType.SKIP_TURN,
                        targetId = pid,
                        targetName = victimName,
                        label = "PIERDE TURNO",
                        durationMs = _uiState.value.gameSettings.skipTurnMs.coerceIn(750L, 1250L)
                    )
                )
            } else if (skipCardJustPlayed && pid == mfTargetIdNow) {
                val remText = if (nextCount > 0) " (le quedan $nextCount)" else " (sin pendientes)"
                enqueueNotification("$victimName recibió Pierde Turno por Mala Fortuna y perdió este turno$remText.")
                emitVisualEvent(
                    VisualEvent(
                        id = 0L,
                        type = VisualEventType.SKIP_TURN,
                        targetId = pid,
                        targetName = victimName,
                        label = "PIERDE TURNO",
                        durationMs = _uiState.value.gameSettings.skipTurnMs.coerceIn(750L, 1250L)
                    )
                )
            }
        }
        if (next.lockedCards.size > prev.lockedCards.size) {
            val newlyLockedCount = next.lockedCards.size - prev.lockedCards.size
            val lastLocked = next.lockedCards.lastOrNull()
            val lockedOwnerId = lastLocked?.ownerPlayerId
            val lockedOwnerName = next.players.find { it.id == lockedOwnerId }?.name ?: ""
            val casterId = lastLocked?.effectId?.let { effId ->
                next.activeEffects.find { it.id == effId }?.sourcePlayerId
            } ?: prev.pendingProcedure?.takeIf { it.type == PendingProcedureType.CADENAS_PERPETUAS }?.activatorPlayerId
            audio.skillAudio.playChainsLockSequence("chains_${next.lockedCards.size}_${next.turnNumber}")
            enqueueNotification(
                if (lockedOwnerName.isNotBlank()) "Cadenas Perpetuas: $newlyLockedCount carta(s) aleatorias bloqueadas en $lockedOwnerName"
                else "Cadenas Perpetuas: $newlyLockedCount carta(s) bloqueada(s)"
            )
            emitVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.CHAINS_LOCKED,
                    actorId = casterId,
                    targetId = lockedOwnerId,
                    targetName = lockedOwnerName,
                    amount = newlyLockedCount,
                    label = if (lockedOwnerName.isNotBlank()) "$lockedOwnerName · $newlyLockedCount bloqueada(s)" else "$newlyLockedCount bloqueada(s)",
                    durationMs = 1750L
                )
            )
        }
        // Emit continuous chain transfer cinematic when Rotación de Mazos completes (human OR bot!)
        if (prev.pendingProcedure?.type == PendingProcedureType.ROTACION_DE_MAZOS &&
            next.pendingProcedure == null &&
            _uiState.value.gameSettings.animationsEnabled
        ) {
            val rotDir = when {
                next.lastEffectBanner?.contains("Antihoraria", ignoreCase = true) == true -> TurnDirection.COUNTER_CLOCKWISE
                next.lastEffectBanner?.contains("Horaria", ignoreCase = true) == true -> TurnDirection.CLOCKWISE
                else -> next.direction
            }
            emitVisualEvent(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.DECK_ROTATION,
                    direction = rotDir,
                    label = "Rotación de Mazos",
                    durationMs = 1950L
                )
            )
        }
        // Trigger synchronized Mezcla Imperfecta simultaneous face-down gather/shuffle/redistribute
        val mezclaJustResolved = (
            prev.pendingProcedure?.type == PendingProcedureType.MEZCLA_IMPERFECTA &&
                next.pendingProcedure == null
            ) || (
            next.history.size > prev.history.size &&
                next.history.lastOrNull()?.message?.startsWith("Mezcla Imperfecta:") == true
            )
        if (mezclaJustResolved && prev.phase != GamePhase.DEALING) {
            startMezclaImperfectaAnim(prev, next)
        }

        // Play dedicated Daltonismo Global end audio when color perception is restored
        val hadDaltonismo = prev.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL }
        val hasDaltonismo = next.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL }
        if (hadDaltonismo && !hasDaltonismo) {
            audio.skillAudio.playDaltonismoEnd("dalt_end_${next.turnNumber}")
        }

        // Trigger real state-gated soul turn transfer when active player changes (not during dealing/finished)
        if (prev.currentPlayer?.id != next.currentPlayer?.id && !mezclaJustResolved) {
            startTurnTransferGate(prev, next)
        }

        // Centralized public event narration, Learning Mode hint, manual-continue & auto-pause between turns
        val gsPace = _uiState.value.gameSettings
        val publicEvent = ArcanaPaceController.describePublicEvent(prev, next)
        val importantEvent = ArcanaPaceController.isImportantEvent(prev, next)
        if (publicEvent != null) {
            enqueueNotification(publicEvent)
        }
        val nextHint = if (gsPace.learningModeEnabled) {
            ArcanaPaceController.buildLearningHint(prev, next, gsPace.skillOverrides)
        } else null
        val shouldManualWait = !gsPace.autoContinueAfterEvent &&
            importantEvent &&
            next.phase != GamePhase.FINISHED &&
            prev.phase != GamePhase.DEALING
        val shouldAutoPauseTurn = gsPace.autoPauseBetweenTurns &&
            prev.currentPlayer?.id != next.currentPlayer?.id &&
            prev.phase != GamePhase.DEALING &&
            next.phase == GamePhase.PLAYING
        if (nextHint != null || shouldManualWait || shouldAutoPauseTurn || !gsPace.learningModeEnabled) {
            _uiState.update { st ->
                st.copy(
                    learningHint = if (gsPace.learningModeEnabled) (nextHint ?: st.learningHint) else null,
                    awaitingManualContinue = if (shouldManualWait) true else st.awaitingManualContinue,
                    pendingContinueReason = if (shouldManualWait) (publicEvent ?: "Acontecimiento importante") else st.pendingContinueReason,
                    isLocalMatchPaused = if (shouldAutoPauseTurn) true else st.isLocalMatchPaused
                )
            }
        }

        // Occasional, spontaneous bot reaction (never delays turns or leaks hidden info)
        BotReactionPolicy.maybePickReaction(
            prev = prev,
            next = next,
            lastGlobalBotReactionMs = lastGlobalBotReactionMs,
            eventId = ++reactionSeq
        )?.let { botReact ->
            lastGlobalBotReactionMs = botReact.timestampMs
            pushReaction(botReact)
        }

        next.recentlyExpired.forEach { expired ->
            val expiredText = if (expired.targetName != null) "${expired.label} (${expired.targetName})" else expired.label
            enqueueNotification("Expiró: $expiredText")
            if (next.recentlyExpired.size == 1) {
                emitVisualEvent(
                    VisualEvent(
                        id = 0L,
                        type = VisualEventType.EFFECT_EXPIRED,
                        label = expiredText,
                        durationMs = 1100L
                    )
                )
            }
        }
        if (next.pendingProcedure?.type != PendingProcedureType.EL_ULTIMO) {
            if (unoRaceJob?.isActive == true) {
                unoRaceJob?.cancel()
                unoRaceJob = null
            }
            activeUnoRaceProcId = null
            if (_uiState.value.unoBotReactedIds.isNotEmpty() || _uiState.value.unoHumanTappedId != null) {
                _uiState.update { it.copy(unoBotReactedIds = emptySet(), unoHumanTappedId = null) }
            }
        }
    }

    private fun finishSfxFor(state: EnCasaGameState): ArcanaSfx {
        val winner = state.players.find { it.id == state.winnerId }
        val hasHuman = state.players.any { it.type == PlayerType.HUMAN }
        return if (hasHuman && winner?.type == PlayerType.BOT) ArcanaSfx.DEFEAT else ArcanaSfx.VICTORY
    }

    private fun persistEnCasa(state: EnCasaGameState) {
        // Trim undo snapshot in memory so long matches stay lightweight
        while (enCasaUndoStack.size > 8) enCasaUndoStack.removeFirst()
        pendingPersistSnapshot = state to enCasaUndoStack.toList()
        if (persistEnCasaJob?.isActive == true) return
        persistEnCasaJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                while (true) {
                    val snap = pendingPersistSnapshot ?: break
                    pendingPersistSnapshot = null
                    runCatching { repository.saveEnCasa(snap.first, snap.second) }
                }
            } finally {
                persistEnCasaJob = null
                pendingPersistSnapshot?.let { persistEnCasa(it.first) }
            }
        }
    }

    fun undoEnCasa() {
        if (enCasaUndoStack.isEmpty()) return
        unoRaceJob?.cancel()
        unoRaceJob = null
        activeUnoRaceProcId = null
        flushActiveSequences(discardPendingCommit = true)
        audio.stopAllSfx()
        val prev = enCasaUndoStack.removeLast()
        audio.play(ArcanaSfx.CANCEL)
        _uiState.update {
            it.copy(
                enCasaState = prev,
                enCasaUndoCount = enCasaUndoStack.size,
                unoBotReactedIds = emptySet(),
                unoHumanTappedId = null
            )
        }
        persistEnCasa(prev)
    }

    fun revealHand() {
        val gs = _uiState.value.gameSettings
        updateEnCasa({ ArcanaGameEngine.revealCurrentPlayerHand(it) }, ArcanaSfx.PLAY_CARD, recordUndo = false)
        val latest = _uiState.value.enCasaState
        if (latest != null && gs.learningModeEnabled) {
            _uiState.update {
                it.copy(learningHint = ArcanaPaceController.buildLearningHint(null, latest, gs.skillOverrides))
            }
        }
    }

    fun revealProcedureForResponder(responderId: String) {
        updateEnCasa({ ArcanaGameEngine.revealProcedureForResponder(it, responderId) }, null, recordUndo = false)
    }

    fun playSelectedCards(cardIds: List<String>) {
        val st = _uiState.value
        if (playActionInFlight || st.isDrawSequenceActive || st.activeTurnTransfer != null || st.activeMezclaAnim != null) return
        val curr = st.enCasaState ?: return
        val gs = _uiState.value.gameSettings
        val player = curr.currentPlayer ?: return
        val selected = player.hand.filter { it.id in cardIds }
        if (selected.isEmpty()) return
        val (valid, _) = ArcanaGameEngine.canChainCards(curr, player, selected)
        if (!valid) {
            updateEnCasa({ ArcanaGameEngine.playCards(it, cardIds) }, ArcanaSfx.CANCEL)
            return
        }
        val lastCard = selected.last()
        val isSkill = lastCard.kind == CardKind.SPECIAL && lastCard.skillSlotNumber != null
        val isReverse = lastCard.kind == CardKind.REVERSE
        val isSkip = lastCard.kind == CardKind.SKIP

        val animsOn = gs.animationsEnabled
        val impactSfx = when {
            isSkill -> lastCard.skillSlotNumber?.let { SkillId.fromSlot(it) }?.let { audio.sfxForSkill(it) } ?: ArcanaSfx.SKILL_ACTIVATE
            isReverse -> ArcanaSfx.REVERSE
            isSkip -> ArcanaSfx.PENALTY
            else -> ArcanaSfx.TABLE_HIT
        }
        if (!animsOn) {
            updateEnCasa({ ArcanaGameEngine.playCards(it, cardIds) }, impactSfx)
            return
        }
        val isSkipRedirectedByMf = isSkip && ArcanaGameEngine.malaFortunaTargetId(curr) != null
        val nPlayers = curr.players.size.coerceAtLeast(1)
        val skippedTarget = if (isSkip && !isSkipRedirectedByMf) {
            curr.players.getOrNull((curr.currentPlayerIndex + curr.direction.step() + nPlayers) % nPlayers)
        } else null
        emitVisualEvent(
            VisualEvent(
                id = 0L,
                type = when {
                    isReverse -> VisualEventType.REVERSE_DIR
                    isSkip && !isSkipRedirectedByMf -> VisualEventType.SKIP_TURN
                    else -> VisualEventType.CARD_PLAYED
                },
                actorId = player.id,
                actorName = player.name,
                targetId = skippedTarget?.id,
                targetName = skippedTarget?.name.orEmpty(),
                card = lastCard,
                color = lastCard.color,
                direction = if (isReverse) curr.direction.reversed() else curr.direction,
                label = if (selected.size > 1) "${selected.size}× ${lastCard.number}" else lastCard.displayTitle(),
                durationMs = when {
                    isSkip && !isSkipRedirectedByMf -> 850L
                    isReverse -> 1020L
                    else -> gs.cardAnimMs
                }
            )
        )
        playActionInFlight = true
        viewModelScope.launch {
            try {
                delay((gs.cardAnimMs * 0.30f).toLong().coerceIn(80L, 200L))
                updateEnCasa({ ArcanaGameEngine.playCards(it, cardIds) }, impactSfx)
            } finally {
                playActionInFlight = false
            }
        }
    }

    fun drawNormalCards(count: Int = 1) {
        val st = _uiState.value
        if (st.isDrawSequenceActive || st.activeTurnTransfer != null || st.activeMezclaAnim != null) return
        val now = System.currentTimeMillis()
        if (now - lastDrawTapMs < 260L) return
        lastDrawTapMs = now
        val curr = st.enCasaState ?: return
        val player = curr.currentPlayer ?: return
        val gs = st.gameSettings
        if (curr.phase != GamePhase.PLAYING || curr.drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW) {
            updateEnCasa({ ArcanaGameEngine.normalDraw(it, count) }, ArcanaSfx.SELECT)
            return
        }
        // handleStateTransitions queues the face-up card-by-card delivery from draw pile -> recipient!
        updateEnCasa({ ArcanaGameEngine.normalDraw(it, count) }, ArcanaSfx.SELECT)
    }

    fun passTurn() {
        val st = _uiState.value
        if (st.isDrawSequenceActive || st.activeTurnTransfer != null || st.activeMezclaAnim != null) return
        updateEnCasa({ ArcanaGameEngine.passOrEndTurn(it) }, ArcanaSfx.SELECT)
    }

    fun resolveBeggarTransfer(donorId: String, cardId: String) =
        resolveBeggarTransferMultiple(donorId, listOf(cardId))

    fun resolveBeggarTransferMultiple(donorId: String, cardIds: List<String>) {
        val st = _uiState.value
        if (st.isDrawSequenceActive || st.activeTurnTransfer != null || st.activeMezclaAnim != null) return
        val curr = st.enCasaState ?: return
        val beggar = curr.currentPlayer ?: return
        val next = ArcanaGameEngine.beggarReceiveCards(curr, donorId, cardIds)
        if (next == curr) return
        val donorAfter = next.players.find { it.id == donorId }
        val donorBefore = curr.players.find { it.id == donorId }
        val stolenCount = if (donorBefore != null && donorAfter != null) {
            (donorBefore.hand.size - donorAfter.hand.size).coerceAtLeast(0)
        } else 0
        updateEnCasa({ next }, ArcanaSfx.SWAP)
        if (stolenCount > 0 && st.gameSettings.animationsEnabled) {
            val dur = ArcanaPaceController.scaledDuration(
                st.gameSettings.drawCardMs + (stolenCount - 1) * 140L,
                st.gameSettings,
                minMs = 620L,
                maxMs = 1550L
            )
            emitCardFlight(
                VisualEvent(
                    id = 0L,
                    type = VisualEventType.CARD_STEAL,
                    actorId = donorId,
                    actorName = donorBefore?.name.orEmpty(),
                    targetId = beggar.id,
                    targetName = beggar.name,
                    amount = stolenCount,
                    label = "-$stolenCount",
                    durationMs = dur
                )
            )
        }
    }

    fun beggarDrawFromDeck(amount: Int = 1) {
        val st = _uiState.value
        if (st.isDrawSequenceActive || st.activeTurnTransfer != null || st.activeMezclaAnim != null) return
        updateEnCasa({ ArcanaGameEngine.beggarDrawFromDeck(it, amount) }, ArcanaSfx.DRAW)
    }

    // ---- En Casa Skill Procedure Actions ----
    fun resolveColorWheel(color: CardColor) {
        val curr = _uiState.value.enCasaState ?: return
        if (color == CardColor.NEGRO || color == curr.activeColor) {
            updateEnCasa({ ArcanaGameEngine.resolveColorWheel(it, color) }, ArcanaSfx.SELECT)
            return
        }
        val gs = _uiState.value.gameSettings
        emitVisualEvent(
            VisualEvent(
                id = 0L,
                type = VisualEventType.COLOR_CHANGE,
                color = color,
                label = color.label,
                durationMs = gs.colorChangeMs
            )
        )
        updateEnCasa({ ArcanaGameEngine.resolveColorWheel(it, color) }, ArcanaSfx.COLOR_CHANGE)
    }
    fun resolveVinculo(targetId: String) = updateEnCasa({ ArcanaGameEngine.resolveVinculoDeSangre(it, targetId) }, ArcanaSfx.SKILL_ACTIVATE)
    fun resolveBusqueda(color: CardColor, targetId: String) {
        if (_uiState.value.isDrawSequenceActive) return
        val curr = _uiState.value.enCasaState ?: return
        startColorSearchSequence(curr, color, targetId)
    }
    fun resolveRotacion(dir: TurnDirection) = updateEnCasa({ ArcanaGameEngine.resolveRotacionDeMazos(it, dir) }, ArcanaSfx.SWAP)
    fun updateDivideArenaSelection(
        activatorId: String,
        activatorName: String,
        selectedCount: Int,
        requiredCount: Int
    ) {
        if (!_uiState.value.gameSettings.animationsEnabled) return
        val currProc = _uiState.value.enCasaState?.pendingProcedure ?: return
        if (currProc.type != PendingProcedureType.DIVIDE_Y_VENCERAS) return
        _uiState.update { st ->
            if (st.activeDivideArena?.phase == DivideArenaPhase.DISINTEGRATING) return@update st
            st.copy(
                activeDivideArena = DivideArenaAnimState(
                    id = st.activeDivideArena?.takeIf { it.phase == DivideArenaPhase.SELECTING }?.id ?: ++visualEventSeq,
                    activatorId = activatorId,
                    activatorName = activatorName,
                    phase = DivideArenaPhase.SELECTING,
                    selectedCount = selectedCount,
                    requiredCount = requiredCount
                )
            )
        }
    }

    private fun triggerDivideArenaDisintegration(
        prev: EnCasaGameState,
        next: EnCasaGameState,
        proc: PendingProcedure,
        explicitCount: Int? = null
    ): Long {
        if (!_uiState.value.gameSettings.animationsEnabled) {
            _uiState.update { st ->
                if (st.activeDivideArena?.phase == DivideArenaPhase.SELECTING) st.copy(activeDivideArena = null) else st
            }
            return 0L
        }
        val act = prev.players.find { it.id == proc.activatorPlayerId } ?: return 0L
        val returnedCount = (explicitCount ?: (next.drawPile.size - prev.drawPile.size)).coerceAtLeast(0)
        if (returnedCount <= 0) {
            _uiState.update { it.copy(activeDivideArena = null) }
            return 0L
        }
        val durationMs = ArcanaPaceController.scaledDuration(2900L, _uiState.value.gameSettings, minMs = 1900L, maxMs = 3800L)
        val arena = DivideArenaAnimState(
            id = ++visualEventSeq,
            activatorId = act.id,
            activatorName = act.name,
            phase = DivideArenaPhase.DISINTEGRATING,
            selectedCount = returnedCount,
            requiredCount = returnedCount,
            durationMs = durationMs
        )
        audio.play(ArcanaSfx.DISCARD)
        _uiState.update { it.copy(activeDivideArena = arena) }
        viewModelScope.launch {
            delay(arena.durationMs)
            _uiState.update { st ->
                if (st.activeDivideArena?.id == arena.id) st.copy(activeDivideArena = null) else st
            }
        }
        return durationMs
    }

    fun resolveDivide(cardIds: List<String>) {
        val curr = _uiState.value.enCasaState ?: return
        val proc = curr.pendingProcedure ?: return
        val next = ArcanaGameEngine.resolveDivideYVenceras(curr, cardIds)
        val didResolve = next.pendingProcedure == null
        updateEnCasa({ next }, ArcanaSfx.DISCARD)
        if (didResolve) {
            triggerDivideArenaDisintegration(curr, next, proc, explicitCount = cardIds.size)
        }
    }
    fun selectOjoTarget(targetId: String) {
        val curr = _uiState.value.enCasaState ?: return
        val proc = curr.pendingProcedure ?: return
        if (proc.type != PendingProcedureType.OJO_DE_SENU || targetId == proc.activatorPlayerId) return
        // Move straight to card selection; the 5-phase anime Senu sequence plays after confirming cards.
        updateEnCasa({ ArcanaGameEngine.selectOjoDeSenuTarget(it, targetId) }, ArcanaSfx.SELECT)
    }

    private fun triggerOjoExchangeAnimation(
        prev: EnCasaGameState,
        next: EnCasaGameState,
        proc: PendingProcedure,
        explicitCount: Int? = null
    ): Long {
        if (!_uiState.value.gameSettings.animationsEnabled) return 0L
        val act = prev.players.find { it.id == proc.activatorPlayerId } ?: return 0L
        val tgt = prev.players.find { it.id == proc.targetPlayerId } ?: return 0L
        val actAfter = next.players.find { it.id == act.id }
        val inferredCount = if (actAfter != null) {
            val beforeIds = act.hand.map { it.id }.toSet()
            actAfter.hand.count { it.id !in beforeIds }
        } else 0
        val count = (explicitCount ?: inferredCount).coerceAtLeast(0)
        if (count <= 0) return 0L
        val durationMs = ArcanaPaceController.scaledDuration(3200L, _uiState.value.gameSettings, minMs = 2000L, maxMs = 4200L)
        val anim = OjoDeSenuExchangeAnimState(
            id = ++visualEventSeq,
            activatorId = act.id,
            activatorName = act.name,
            targetId = tgt.id,
            targetName = tgt.name,
            exchangeCount = count.coerceAtLeast(1),
            durationMs = durationMs
        )
        _uiState.update { it.copy(activeOjoExchange = anim) }
        viewModelScope.launch {
            delay(anim.durationMs)
            _uiState.update { st ->
                if (st.activeOjoExchange?.id == anim.id) st.copy(activeOjoExchange = null) else st
            }
        }
        return durationMs
    }

    fun resolveOjoExchange(stealIds: List<String>, giveIds: List<String>) {
        if (_uiState.value.activeOjoExchange != null) return
        val curr = _uiState.value.enCasaState ?: return
        val proc = curr.pendingProcedure ?: return
        val next = ArcanaGameEngine.resolveOjoDeSenuExchange(curr, stealIds, giveIds)
        val didResolve = next.pendingProcedure == null
        updateEnCasa({ next }, ArcanaSfx.SWAP)
        if (didResolve && stealIds.isNotEmpty() && stealIds.size == giveIds.size) {
            triggerOjoExchangeAnimation(curr, next, proc, explicitCount = stealIds.size)
        }
    }
    fun resolveBajoCero(targetId: String) = updateEnCasa({ ArcanaGameEngine.resolveBajoCero(it, targetId) }, ArcanaSfx.PENALTY)
    fun resolveSacrificio(sacrificedTurns: Int) = updateEnCasa({ ArcanaGameEngine.resolveSacrificio(it, sacrificedTurns) }, ArcanaSfx.PENALTY)
    fun submitMalaSeleccionColor(color: CardColor) = updateEnCasa({ ArcanaGameEngine.submitMalaSeleccionActivatorColor(it, color) }, ArcanaSfx.CONFIRM)
    fun submitMalaSeleccionCard(playerId: String, cardId: String) = updateEnCasa({ ArcanaGameEngine.submitMalaSeleccionCard(it, playerId, cardId) }, ArcanaSfx.PLAY_CARD)
    fun resolveColorProhibido(color: CardColor) = updateEnCasa({ ArcanaGameEngine.resolveColorProhibido(it, color) }, ArcanaSfx.COLOR_CHANGE)
    fun resolveMezcla(fewerIds: List<String>) {
        if (_uiState.value.activeMezclaAnim != null) return
        updateEnCasa({ ArcanaGameEngine.resolveMezclaImperfecta(it, it.pendingProcedure?.activatorPlayerId ?: "", fewerIds) }, ArcanaSfx.SHUFFLE)
    }
    fun resolveMendigo(targetId: String) = updateEnCasa({ ArcanaGameEngine.resolveMaldicionDelMendigo(it, targetId) }, ArcanaSfx.PENALTY)
    fun configureRoulette(participantIds: List<String>, starterId: String) =
        updateEnCasa({ ArcanaGameEngine.configureRoulette(it, participantIds, starterId) }, ArcanaSfx.ROULETTE_CLICK)
    fun setRouletteStarter(targetId: String) = updateEnCasa({ ArcanaGameEngine.setRouletteStarter(it, targetId) }, ArcanaSfx.ROULETTE_CLICK)
    fun fireRoulette(targetId: String) {
        if (rouletteActionInFlight) return
        val curr = _uiState.value.enCasaState ?: return
        val proc = curr.pendingProcedure ?: return
        if (proc.type != PendingProcedureType.RULETA_RUSA || proc.step != 1 || proc.revealReady) return
        val effectiveShooterId = targetId.takeIf { id ->
            curr.players.any { it.id == id && it.id != proc.activatorPlayerId }
        } ?: proc.rouletteShooterId ?: proc.currentResponderId ?: return
        val gs = _uiState.value.gameSettings
        val shotToken = BotTurnLifecycleController.computeTurnToken(curr)
        val isHit = ArcanaGameEngine.isRouletteHit(proc, curr)
        val targetPlayer = curr.players.find { it.id == effectiveShooterId }
        val targetName = targetPlayer?.name ?: "Jugador"
        val isBotShooter = targetPlayer?.type == PlayerType.BOT
        val shotId = ++rouletteShotSeq
        val chamberNumber = (proc.currentChamber + 1).coerceIn(1, ArcanaGameEngine.rouletteChamberCount(curr))
        val suspenseMs = ArcanaPaceController.scaledDuration(gs.specialSkillAnimMs.coerceIn(1350L, 2600L), gs, 900L, 2800L)
        val resultHoldMs = ArcanaPaceController.scaledDuration(if (isHit) 1900L else 1450L, gs, 750L, 2600L)

        rouletteActionInFlight = true
        _uiState.update {
            it.copy(
                isBotThinking = false,
                thinkingBotName = "",
                activeRouletteShot = RouletteShotPresentation(
                    id = shotId,
                    shooterId = effectiveShooterId,
                    shooterName = targetName,
                    chamberNumber = chamberNumber,
                    isHit = isHit,
                    isResolving = true,
                    phaseLabel = if (isBotShooter) {
                        "¡ATENCIÓN! $targetName (BOT) dispara automáticamente…"
                    } else {
                        "Apuntando… pausa de tensión"
                    }
                )
            )
        }
        rouletteShotJob?.cancel()
        rouletteShotJob = viewModelScope.launch {
            try {
                delayRespectingPause(suspenseMs)
                // Re-verify exact procedure state before committing single authoritative shot result
                val latest = _uiState.value.enCasaState ?: return@launch
                val latestProc = latest.pendingProcedure ?: return@launch
                if (latestProc.id != proc.id || latestProc.currentChamber != proc.currentChamber || latestProc.revealReady) {
                    return@launch
                }
                val committedHit = ArcanaGameEngine.isRouletteHit(latestProc, latest)
                updateEnCasa(
                    { ArcanaGameEngine.fireRoulette(it, effectiveShooterId) },
                    if (committedHit) ArcanaSfx.ROULETTE_BANG else ArcanaSfx.ROULETTE_CLICK
                )
                botTurnLifecycle.markCompleted(shotToken)
                _uiState.update {
                    it.copy(
                        activeRouletteShot = RouletteShotPresentation(
                            id = shotId,
                            shooterId = effectiveShooterId,
                            shooterName = targetName,
                            chamberNumber = chamberNumber,
                            isHit = committedHit,
                            isResolving = false,
                            phaseLabel = if (committedHit) "¡IMPACTO!" else "Recámara vacía"
                        )
                    )
                }
                delayRespectingPause(resultHoldMs)
            } finally {
                if (_uiState.value.activeRouletteShot?.id == shotId) {
                    _uiState.update { it.copy(activeRouletteShot = null) }
                }
                rouletteActionInFlight = false
                rouletteShotJob = null
                botTurnLifecycle.markIdle()
                _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                if (!_uiState.value.isLocalMatchPaused && !_uiState.value.isIntentionalPause) {
                    scheduleBotIfNeeded()
                }
            }
        }
    }
    fun resolveElUltimo(targetId: String) {
        val winner = _uiState.value.unoHumanTappedId ?: _uiState.value.enCasaState?.pendingProcedure?.unoWinnerPlayerId
        updateEnCasa({ ArcanaGameEngine.resolveElUltimo(it, targetId, winnerPlayerId = winner) }, ArcanaSfx.PENALTY)
    }

    fun tapUnoRaceButton(playerId: String? = null) {
        val state = _uiState.value.enCasaState ?: return
        val proc = state.pendingProcedure ?: return
        if (proc.type != PendingProcedureType.EL_ULTIMO || proc.revealReady) return
        val eligible = proc.unoEligiblePlayerIds.ifEmpty {
            state.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(state, it.id) }.map { it.id }
        }
        val responderId = playerId?.takeIf { it in eligible && it !in proc.unoResponseOrder }
            ?: state.players.firstOrNull { it.type == PlayerType.HUMAN && it.id in eligible && it.id !in proc.unoResponseOrder }?.id
            ?: return
        audio.play(ArcanaSfx.CONFIRM)
        _uiState.update { it.copy(unoHumanTappedId = responderId) }
        updateEnCasa({ ArcanaGameEngine.registerUnoResponse(it, responderId) }, ArcanaSfx.SELECT)
        val after = _uiState.value.enCasaState
        if (after?.pendingProcedure?.type != PendingProcedureType.EL_ULTIMO) {
            unoRaceJob?.cancel()
            unoRaceJob = null
            activeUnoRaceProcId = null
            scheduleBotIfNeeded()
        }
    }

    private fun startUnoRaceIfNeeded(state: EnCasaGameState) {
        val proc = state.pendingProcedure ?: return
        if (proc.type != PendingProcedureType.EL_ULTIMO || !proc.unoRaceActive || proc.revealReady) return
        val raceProcId = proc.id
        if (unoRaceJob?.isActive == true && activeUnoRaceProcId == raceProcId) return
        if (unoRaceJob?.isActive == true) {
            unoRaceJob?.cancel()
            unoRaceJob = null
        }
        val eligible = proc.unoEligiblePlayerIds.ifEmpty {
            state.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(state, it.id) }.map { it.id }
        }
        val initialBots = state.players.filter { it.type == PlayerType.BOT && it.id in eligible && it.id !in proc.unoResponseOrder }
        if (initialBots.isEmpty()) return
        activeUnoRaceProcId = raceProcId
        _uiState.update { it.copy(unoBotReactedIds = proc.unoResponseOrder.toSet(), unoHumanTappedId = null) }
        unoRaceJob = viewModelScope.launch {
            val raceClock = ArcanaPaceController.UnoRaceClock(procId = raceProcId)
            try {
                while (true) {
                    val curr = _uiState.value.enCasaState ?: return@launch
                    val (nextBot, remainingMs) = raceClock.nextBotDeadline(curr) ?: return@launch
                    if (remainingMs > 0L) {
                        delay(minOf(remainingMs, 60L))
                        continue
                    }

                    val latest = _uiState.value.enCasaState ?: return@launch
                    val latestProc = latest.pendingProcedure ?: return@launch
                    if (latestProc.id != raceProcId || latestProc.type != PendingProcedureType.EL_ULTIMO || latestProc.revealReady) return@launch
                    if (nextBot.id in latestProc.unoResponseOrder) continue

                    _uiState.update { it.copy(unoBotReactedIds = it.unoBotReactedIds + nextBot.id) }
                    val updated = ArcanaGameEngine.registerUnoResponse(latest, nextBot.id)
                    if (updated == latest) continue
                    val finishedRace = updated.pendingProcedure?.type != PendingProcedureType.EL_ULTIMO
                    audio.play(
                        when {
                            updated.phase == GamePhase.FINISHED -> ArcanaSfx.VICTORY
                            finishedRace -> ArcanaSfx.PENALTY
                            else -> ArcanaSfx.SELECT
                        }
                    )
                    handleStateTransitions(latest, updated)
                    _uiState.update { it.copy(enCasaState = updated) }
                    persistEnCasa(updated)
                    if (finishedRace) {
                        scheduleBotIfNeeded()
                        return@launch
                    }
                }
            } finally {
                if (activeUnoRaceProcId == raceProcId) {
                    activeUnoRaceProcId = null
                    unoRaceJob = null
                }
            }
        }
    }

    fun submitQuienDaMas(playerId: String, cardIds: List<String>) = updateEnCasa({ ArcanaGameEngine.submitQuienDaMas(it, playerId, cardIds) }, ArcanaSfx.PLAY_CARD)
    fun submitMentiraSetup(targetId: String, color: CardColor) = updateEnCasa({ ArcanaGameEngine.submitMentiraSetup(it, targetId, color) }, ArcanaSfx.SELECT)
    fun submitMentiraSelectCard(cardId: String) = updateEnCasa({ ArcanaGameEngine.submitMentiraSelectCard(it, cardId) }, ArcanaSfx.SELECT)
    fun submitMentiraDeclareColor(color: CardColor) = updateEnCasa({ ArcanaGameEngine.submitMentiraDeclareColor(it, color) }, ArcanaSfx.CONFIRM)
    fun submitMentiraClaim(hasIt: Boolean) = updateEnCasa({ ArcanaGameEngine.submitMentiraClaim(it, hasIt) }, ArcanaSfx.CONFIRM)
    fun resolveMentira(believesTruth: Boolean) = updateEnCasa({ ArcanaGameEngine.resolveLaUltimaMentira(it, believesTruth) }, ArcanaSfx.PENALTY)
    fun selectJuicioPlayers(aId: String, bId: String) = updateEnCasa({ ArcanaGameEngine.selectJuicioPlayers(it, aId, bId) }, ArcanaSfx.SELECT)
    fun submitJuicioChoice(playerId: String, betray: Boolean) = updateEnCasa({ ArcanaGameEngine.submitJuicioChoice(it, playerId, betray) }, ArcanaSfx.CONFIRM)
    fun resolveDomo(targetId: String) = updateEnCasa({ ArcanaGameEngine.resolveDomoImpenetrable(it, targetId) }, ArcanaSfx.DOME_SHIELD)
    fun startGolpeCadena(dir: TurnDirection) = updateEnCasa({ ArcanaGameEngine.startGolpeEnCadena(it, dir) }, ArcanaSfx.SKILL_ACTIVATE)
    fun stepGolpeCadena(accept: Boolean) = updateEnCasa({ ArcanaGameEngine.stepGolpeEnCadena(it, accept) }, if (accept) ArcanaSfx.PENALTY else ArcanaSfx.SELECT)
    fun submitElMasAmadoVote(voterId: String, candidateId: String) = updateEnCasa({ ArcanaGameEngine.submitElMasAmadoVote(it, voterId, candidateId) }, ArcanaSfx.CONFIRM)
    fun resolveMalaFortuna(targetId: String) = updateEnCasa({ ArcanaGameEngine.resolveMalaFortuna(it, targetId) }, ArcanaSfx.PENALTY)
    fun selectCadenasTarget(targetId: String) = updateEnCasa({ ArcanaGameEngine.selectCadenasTarget(it, targetId) }, ArcanaSfx.SELECT)
    fun resolveCadenasLock(cardIds: List<String>) = updateEnCasa({ ArcanaGameEngine.resolveCadenasPerpetuasLockCards(it, cardIds) }, ArcanaSfx.PENALTY)
    fun submitEquilibrioChoice(playerId: String, cardIds: List<String>) = updateEnCasa({ ArcanaGameEngine.submitEquilibrioPerfectoChoice(it, playerId, cardIds) }, ArcanaSfx.REVERSE)
    fun acknowledgeProcedureReveal() = updateEnCasa({ ArcanaGameEngine.acknowledgeProcedureReveal(it) }, ArcanaSfx.COMPLETE)

    private var reactionSeq = 1L
    private var lastGlobalBotReactionMs = 0L

    fun sendLocalReaction(reaction: ReactionType) {
        val g = _uiState.value.enCasaState ?: return
        val sender = g.players.firstOrNull { it.id == g.currentPlayer?.id && it.type == PlayerType.HUMAN }
            ?: g.players.firstOrNull { it.type == PlayerType.HUMAN }
            ?: return
        pushReaction(
            PlayerReactionEvent(
                id = ++reactionSeq,
                playerId = sender.id,
                playerName = sender.name,
                reaction = reaction
            )
        )
    }

    private fun pushReaction(event: PlayerReactionEvent) {
        _uiState.update { st ->
            st.copy(activeReactions = st.activeReactions + (event.playerId to event))
        }
        viewModelScope.launch {
            delay(BotReactionPolicy.REACTION_DURATION_MS)
            _uiState.update { st ->
                if (st.activeReactions[event.playerId]?.id == event.id) {
                    st.copy(activeReactions = st.activeReactions - event.playerId)
                } else st
            }
        }
    }

    private var botJobActive = false
    private fun scheduleBotIfNeeded() {
        if (botJob?.isActive == true) return
        if (_uiState.value.isLocalMatchPaused || _uiState.value.isIntentionalPause || _uiState.value.awaitingManualContinue) return
        if (_uiState.value.destination != AppDestination.EnCasaGame) return
        // Self-heal if lifecycle pauseReason drifted out of sync with UI pause state
        if (botTurnLifecycle.pauseReason != MatchPauseReason.NONE) {
            botTurnLifecycle.resume(clearingReason = null)
        }
        botJobActive = true
        botJob = viewModelScope.launch {
            try {
                var safety = 0
                while (safety++ < 64) {
                    if (_uiState.value.isLocalMatchPaused || _uiState.value.isIntentionalPause || _uiState.value.awaitingManualContinue) break
                    if (_uiState.value.destination != AppDestination.EnCasaGame) break
                    val g = _uiState.value.enCasaState ?: break
                    if (g.phase == GamePhase.FINISHED || g.phase == GamePhase.DEALING) {
                        botTurnLifecycle.markIdle()
                        break
                    }
                    val token = BotTurnLifecycleController.computeTurnToken(g)

                    if (g.phase == GamePhase.PROCEDURE_PAUSED) {
                        val proc = g.pendingProcedure ?: break
                        // Never interrupt active EL_ULTIMO race while bots/humans are responding via timers
                        if (proc.type == PendingProcedureType.EL_ULTIMO && proc.unoRaceActive && !proc.revealReady) {
                            startUnoRaceIfNeeded(g)
                            break
                        }
                        val responder = if (proc.revealReady) {
                            g.players.find { it.id == proc.activatorPlayerId }
                        } else {
                            g.players.find { it.id == proc.currentResponderId }
                        }
                        if (responder?.type == PlayerType.BOT) {
                            // Ruleta Rusa uses automatic fire for bots with explicit warning and ZERO shoot button/thinking banner!
                            if (proc.type == PendingProcedureType.RULETA_RUSA && proc.step == 1 && !proc.revealReady) {
                                if (rouletteActionInFlight) {
                                    botTurnLifecycle.markIdle()
                                    _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                                    break
                                }
                                if (!botTurnLifecycle.startThinking(token)) break
                                _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                                val suspenseLead = ArcanaPaceController.botRouletteSuspenseMs(responder.difficulty, _uiState.value.gameSettings)
                                delayRespectingPause(suspenseLead)
                                val currRr = _uiState.value.enCasaState ?: run {
                                    botTurnLifecycle.markIdle()
                                    break
                                }
                                if (_uiState.value.isLocalMatchPaused || _uiState.value.destination != AppDestination.EnCasaGame) {
                                    botTurnLifecycle.markIdle()
                                    break
                                }
                                if (currRr.pendingProcedure?.id == proc.id && currRr.pendingProcedure.step == 1 && !currRr.pendingProcedure.revealReady) {
                                    botTurnLifecycle.startExecuting(token)
                                    _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                                    val beforeInFlight = rouletteActionInFlight
                                    fireRoulette(responder.id)
                                    if (!beforeInFlight && !rouletteActionInFlight) {
                                        // Guard against any early return inside fireRoulette leaving bot lifecycle stuck
                                        botTurnLifecycle.markIdle()
                                        _uiState.update { it.copy(botLifecycleState = botTurnLifecycle.state) }
                                    }
                                } else {
                                    botTurnLifecycle.markIdle()
                                    _uiState.update { it.copy(botLifecycleState = botTurnLifecycle.state) }
                                }
                                break
                            }

                            // Think concurrently while non-decision animations finish (execution stays strictly gated below!)
                            awaitBotReady(waitForBlockingAnim = false)
                            if (_uiState.value.isLocalMatchPaused || _uiState.value.isIntentionalPause || _uiState.value.awaitingManualContinue) break
                            if (!botTurnLifecycle.startThinking(token)) break
                            _uiState.update { it.copy(isBotThinking = true, thinkingBotName = responder.name, botLifecycleState = botTurnLifecycle.state) }
                            val thinkMs = ArcanaPaceController.botThinkDelayMs(responder.difficulty, _uiState.value.gameSettings)
                            delayRespectingPause(thinkMs)
                            // Never let bots dismiss Quién Da Más animated chart before the mandatory 3-second minimum
                            if (proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.revealReady) {
                                val shownAt = quienDaMasRevealShownAtMs.getOrPut(proc.id) { System.currentTimeMillis() }
                                val remainingMs = (ArcanaPaceController.QUIEN_DA_MAS_REVEAL_MIN_MS - (System.currentTimeMillis() - shownAt))
                                if (remainingMs > 0L) {
                                    delayRespectingPause(remainingMs)
                                }
                            }
                            awaitBotReady(waitForBlockingAnim = true)
                            if (_uiState.value.isLocalMatchPaused || _uiState.value.destination != AppDestination.EnCasaGame) break
                            val curr = _uiState.value.enCasaState ?: break
                            val currProc = curr.pendingProcedure ?: continue
                            val stillResponder = if (currProc.revealReady) currProc.activatorPlayerId else currProc.currentResponderId
                            if (stillResponder != responder.id) {
                                botTurnLifecycle.markIdle()
                                continue
                            }
                            if (!botTurnLifecycle.startExecuting(token)) break
                            _uiState.update { it.copy(botLifecycleState = botTurnLifecycle.state) }
                            // Animate Búsqueda Colorida card-by-card even when cast by a Bot!
                            if (currProc.type == PendingProcedureType.BUSQUEDA_COLORIDA && !currProc.revealReady && _uiState.value.gameSettings.animationsEnabled) {
                                val others = curr.players.filter { it.id != responder.id }
                                val unprotectedOthers = others.filterNot { ArcanaGameEngine.hasDome(curr, it.id) }.ifEmpty { others }
                                val target = if (responder.difficulty == BotDifficulty.EXPERTO || others.isEmpty()) responder else unprotectedOthers.random()
                                val bestColor = responder.hand.mapNotNull { it.color }
                                    .filter { it in CardColor.PLAYABLE_COLORS }
                                    .groupingBy { it }.eachCount()
                                    .maxByOrNull { it.value }?.key ?: curr.activeColor
                                botTurnLifecycle.markCompleted(token)
                                _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                                startColorSearchSequence(curr, bestColor, target.id)
                                break
                            }
                            var next = ArcanaBotEngine.resolveBotProcedureStep(curr)
                            if (next == curr) {
                                next = ArcanaGameEngine.acknowledgeProcedureReveal(
                                    curr.copy(pendingProcedure = currProc.copy(revealReady = true))
                                )
                            }
                            next = applyPrivacyPolicy(next, _uiState.value.gameSettings)
                            botTurnLifecycle.markCompleted(token)
                            _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                            if (next == curr) break
                            val isOjoExchangeDone = currProc.type == PendingProcedureType.OJO_DE_SENU && next.pendingProcedure == null
                            val isOjoTargetPicked = currProc.type == PendingProcedureType.OJO_DE_SENU && currProc.step == 0 && next.pendingProcedure?.step == 1
                            val isDivideDone = currProc.type == PendingProcedureType.DIVIDE_Y_VENCERAS && next.pendingProcedure == null
                            val procSfx = when {
                                isOjoExchangeDone -> ArcanaSfx.SWAP
                                isDivideDone -> ArcanaSfx.DISCARD
                                next.pendingProcedure?.revealReady == true -> ArcanaSfx.SKILL_REVEAL
                                else -> ArcanaSfx.CONFIRM
                            }
                            audio.play(if (next.phase == GamePhase.FINISHED) finishSfxFor(next) else procSfx)
                            handleStateTransitions(curr, next)
                            _uiState.update { it.copy(enCasaState = next) }
                            persistEnCasa(next)
                            val ojoWaitMs = if (isOjoExchangeDone) {
                                triggerOjoExchangeAnimation(curr, next, currProc)
                            } else 0L
                            val divideWaitMs = if (isDivideDone) {
                                triggerDivideArenaDisintegration(curr, next, currProc)
                            } else 0L
                            if (isOjoTargetPicked) {
                                // Brief suspense beat so the player sees Senu scout the bot's chosen rival before swapping!
                                delayRespectingPause(ArcanaPaceController.ojoScoutBeatMs(_uiState.value.gameSettings))
                            }
                            if (ojoWaitMs > 0L) {
                                delayRespectingPause(ojoWaitMs + 120L)
                            }
                            if (divideWaitMs > 0L) {
                                delayRespectingPause(divideWaitMs + 120L)
                            }
                            // Wait for ANY skill/draw/shuffle presentation to complete before the bot moves on!
                            awaitBotReady(waitForBlockingAnim = true)
                            val postMs = ArcanaPaceController.botPostActionPauseMs(
                                _uiState.value.gameSettings,
                                ArcanaPaceController.isImportantEvent(curr, next)
                            )
                            delayRespectingPause(postMs)
                            continue
                        }
                        botTurnLifecycle.markIdle()
                        break
                    }

                    val active = g.currentPlayer
                    if (g.phase == GamePhase.PLAYING && active?.type == PlayerType.BOT) {
                        // Start bot thinking concurrently with the turn-transfer animation (no double wait, zero shortened visuals!),
                        // while strictly gating actual execution below behind `awaitBotReady(waitForBlockingAnim = true)`.
                        awaitBotReady(waitForBlockingAnim = false)
                        if (_uiState.value.isLocalMatchPaused || _uiState.value.isIntentionalPause || _uiState.value.awaitingManualContinue) break
                        if (!botTurnLifecycle.startThinking(token)) break
                        _uiState.update { it.copy(isBotThinking = true, thinkingBotName = active.name, botLifecycleState = botTurnLifecycle.state) }
                        val thinkMs = ArcanaPaceController.botThinkDelayMs(active.difficulty, _uiState.value.gameSettings)
                        delayRespectingPause(thinkMs)
                        awaitBotReady(waitForBlockingAnim = true)
                        if (_uiState.value.isLocalMatchPaused || _uiState.value.destination != AppDestination.EnCasaGame) break
                        val curr = _uiState.value.enCasaState ?: break
                        // Strict turn-order guard: re-evaluate immediately if state changed during delay
                        if (curr.phase != GamePhase.PLAYING || curr.currentPlayer?.id != active.id) {
                            botTurnLifecycle.markIdle()
                            continue
                        }
                        if (!botTurnLifecycle.startExecuting(token)) break
                        _uiState.update { it.copy(botLifecycleState = botTurnLifecycle.state) }
                        val plannedSteps = ArcanaBotEngine.performBotTurnSteps(curr)
                        botTurnLifecycle.markCompleted(token)
                        _uiState.update { it.copy(isBotThinking = false, thinkingBotName = "", botLifecycleState = botTurnLifecycle.state) }
                        if (plannedSteps.isEmpty()) {
                            val fallback = applyPrivacyPolicy(
                                ArcanaGameEngine.passOrEndTurn(curr, forceSystemSkip = true),
                                _uiState.value.gameSettings
                            )
                            if (fallback == curr) break
                            handleStateTransitions(curr, fallback)
                            _uiState.update { it.copy(enCasaState = fallback) }
                            persistEnCasa(fallback)
                            continue
                        }

                        // Execute EVERY step strictly in chronological order:
                        // Draw card flight(s) ALWAYS complete before any subsequent card-play flight!
                        var stepPrev = curr
                        for ((stepIdx, step) in plannedSteps.withIndex()) {
                            if (_uiState.value.isLocalMatchPaused || _uiState.value.destination != AppDestination.EnCasaGame) break
                            val stepNext = applyPrivacyPolicy(step.state, _uiState.value.gameSettings)
                            val latestGs = _uiState.value.gameSettings

                            when (step.kind) {
                                ArcanaBotEngine.BotStepKind.DRAW,
                                ArcanaBotEngine.BotStepKind.BEGGAR_DRAW -> {
                                    audio.play(ArcanaSfx.DRAW)
                                    handleStateTransitions(stepPrev, stepNext)
                                    _uiState.update { it.copy(enCasaState = stepNext) }
                                    persistEnCasa(stepNext)
                                    // Wait for the draw-pile → hand flight to finish before playing any drawn card!
                                    val drawWait = ArcanaPaceController.scaledDuration(latestGs.drawCardMs, latestGs, 280L, 1200L)
                                    delayRespectingPause(drawWait)
                                    awaitBotReady(waitForBlockingAnim = true)
                                }
                                ArcanaBotEngine.BotStepKind.BEGGAR_RECEIVE -> {
                                    val donorId = step.donorId
                                    val donorName = stepPrev.players.find { it.id == donorId }?.name.orEmpty()
                                    val stolenAmt = step.amount.coerceAtLeast(1)
                                    val stealDur = ArcanaPaceController.scaledDuration(
                                        latestGs.drawCardMs + (stolenAmt - 1) * 150L,
                                        latestGs,
                                        minMs = 620L,
                                        maxMs = 1550L
                                    )
                                    audio.play(ArcanaSfx.SWAP)
                                    if (donorId != null && latestGs.animationsEnabled) {
                                        emitCardFlight(
                                            VisualEvent(
                                                id = 0L,
                                                type = VisualEventType.CARD_STEAL,
                                                actorId = donorId,
                                                actorName = donorName,
                                                targetId = active.id,
                                                targetName = active.name,
                                                amount = stolenAmt,
                                                label = "-$stolenAmt",
                                                durationMs = stealDur
                                            )
                                        )
                                    }
                                    handleStateTransitions(stepPrev, stepNext)
                                    _uiState.update { it.copy(enCasaState = stepNext) }
                                    persistEnCasa(stepNext)
                                    // Wait for the donor → bot face-down flight to complete before stealing from the next donor!
                                    delayRespectingPause(stealDur + 140L)
                                    awaitBotReady(waitForBlockingAnim = true)
                                }
                                ArcanaBotEngine.BotStepKind.PLAY -> {
                                    val playedCard = stepNext.discardPile.lastOrNull()?.takeIf { stepNext.discardPile.size > stepPrev.discardPile.size }
                                    val botSkipRedirected = playedCard?.kind == CardKind.SKIP && ArcanaGameEngine.malaFortunaTargetId(stepPrev) != null
                                    if (playedCard != null) {
                                        val nP = stepPrev.players.size.coerceAtLeast(1)
                                        val botSkippedTarget = if (playedCard.kind == CardKind.SKIP && !botSkipRedirected) {
                                            stepPrev.players.getOrNull((stepPrev.currentPlayerIndex + stepPrev.direction.step() + nP) % nP)
                                        } else null
                                        emitVisualEvent(
                                            VisualEvent(
                                                id = 0L,
                                                type = when {
                                                    playedCard.kind == CardKind.REVERSE -> VisualEventType.REVERSE_DIR
                                                    playedCard.kind == CardKind.SKIP && !botSkipRedirected -> VisualEventType.SKIP_TURN
                                                    else -> VisualEventType.CARD_PLAYED
                                                },
                                                actorId = active.id,
                                                actorName = active.name,
                                                targetId = botSkippedTarget?.id,
                                                targetName = botSkippedTarget?.name.orEmpty(),
                                                card = playedCard,
                                                color = playedCard.color,
                                                direction = stepNext.direction,
                                                label = playedCard.displayTitle(),
                                                durationMs = when {
                                                    playedCard.kind == CardKind.SKIP && !botSkipRedirected -> ArcanaPaceController.scaledDuration(latestGs.skipTurnMs, latestGs, 400L, 2600L)
                                                    playedCard.kind == CardKind.REVERSE -> ArcanaPaceController.scaledDuration(latestGs.colorChangeMs, latestGs, 400L, 2600L)
                                                    else -> ArcanaPaceController.scaledDuration(latestGs.cardAnimMs, latestGs, 260L, 1800L)
                                                }
                                            )
                                        )
                                    }
                                    val botSfx = when {
                                        stepNext.phase == GamePhase.FINISHED -> finishSfxFor(stepNext)
                                        playedCard?.kind == CardKind.SPECIAL -> playedCard.skillSlotNumber?.let { SkillId.fromSlot(it) }?.let { audio.sfxForSkill(it) } ?: ArcanaSfx.SKILL_ACTIVATE
                                        playedCard?.kind == CardKind.REVERSE -> ArcanaSfx.REVERSE
                                        playedCard?.kind == CardKind.SKIP -> ArcanaSfx.PENALTY
                                        playedCard != null -> ArcanaSfx.TABLE_HIT
                                        else -> ArcanaSfx.SELECT
                                    }
                                    audio.play(botSfx)
                                    handleStateTransitions(stepPrev, stepNext)
                                    _uiState.update { it.copy(enCasaState = stepNext) }
                                    persistEnCasa(stepNext)
                                    startUnoRaceIfNeeded(stepNext)
                                }
                                ArcanaBotEngine.BotStepKind.PASS -> {
                                    audio.play(if (stepNext.phase == GamePhase.FINISHED) finishSfxFor(stepNext) else ArcanaSfx.SELECT)
                                    handleStateTransitions(stepPrev, stepNext)
                                    _uiState.update { it.copy(enCasaState = stepNext) }
                                    persistEnCasa(stepNext)
                                }
                            }
                            stepPrev = stepNext
                            if (stepIdx < plannedSteps.lastIndex && step.kind == ArcanaBotEngine.BotStepKind.DRAW) {
                                delayRespectingPause(140L)
                            }
                        }
                        val important = ArcanaPaceController.isImportantEvent(curr, stepPrev)
                        val postMs = ArcanaPaceController.botPostActionPauseMs(_uiState.value.gameSettings, important)
                        delayRespectingPause(postMs)
                        continue
                    }
                    botTurnLifecycle.markIdle()
                    break
                }
            } catch (ce: CancellationException) {
                botTurnLifecycle.cancelActive(botTurnLifecycle.pauseReason)
                throw ce
            } catch (_: Throwable) {
                botTurnLifecycle.releaseOnError()
            } finally {
                if (botJob == kotlin.coroutines.coroutineContext[Job]) {
                    botJobActive = false
                    botJob = null
                    if (botTurnLifecycle.state == BotTurnLifecycleState.THINKING ||
                        botTurnLifecycle.state == BotTurnLifecycleState.EXECUTING
                    ) {
                        botTurnLifecycle.releaseOnError()
                    }
                    _uiState.update {
                        it.copy(
                            isBotThinking = false,
                            thinkingBotName = "",
                            botLifecycleState = botTurnLifecycle.state
                        )
                    }
                }
            }
        }
    }

    // ---------------- SOLO HERRAMIENTA ----------------

    fun resumeSavedTool() {
        viewModelScope.launch {
            val loaded = repository.loadTool() ?: return@launch
            toolUndoStack.clear()
            toolUndoStack.addAll(loaded.second)
            _uiState.update {
                it.copy(
                    toolState = loaded.first,
                    toolUndoCount = toolUndoStack.size,
                    confirmedMatchSkills = loaded.first.selectedSkillSlots.ifEmpty { it.confirmedMatchSkills },
                    destination = AppDestination.SoloTool
                )
            }
            audio.play(ArcanaSfx.CONFIRM)
        }
    }

    fun deleteSavedEnCasa() {
        viewModelScope.launch {
            repository.clearEnCasa()
            enCasaUndoStack.clear()
            _uiState.update {
                it.copy(
                    hasSavedEnCasa = false,
                    savedEnCasaLabel = "",
                    enCasaState = null,
                    enCasaUndoCount = 0,
                    statusToast = "Registro eliminado permanentemente."
                )
            }
            audio.play(ArcanaSfx.DISCARD)
        }
    }

    fun deleteSavedTool() {
        viewModelScope.launch {
            repository.clearTool()
            toolUndoStack.clear()
            _uiState.update {
                it.copy(
                    hasSavedTool = false,
                    savedToolLabel = "",
                    toolState = ToolMatchState(),
                    toolUndoCount = 0,
                    statusToast = "Registro eliminado permanentemente."
                )
            }
            audio.play(ArcanaSfx.DISCARD)
        }
    }

    fun deleteEnCasaHistoryEntry(entryId: String) {
        val current = _uiState.value.enCasaState ?: return
        val filtered = current.history.filterNot { it.id == entryId }
        if (filtered.size == current.history.size) return
        val next = current.copy(history = filtered)
        _uiState.update { it.copy(enCasaState = next) }
        persistEnCasa(next)
        audio.play(ArcanaSfx.DISCARD)
    }

    fun deleteToolHistoryEntry(entryId: String) {
        val current = _uiState.value.toolState
        val filtered = current.history.filterNot { it.id == entryId }
        if (filtered.size == current.history.size) return
        val next = current.copy(history = filtered)
        _uiState.update { it.copy(toolState = next) }
        viewModelScope.launch { repository.saveTool(next, toolUndoStack.toList()) }
        audio.play(ArcanaSfx.DISCARD)
    }

    private fun saveToolInternal(next: ToolMatchState, pushUndo: Boolean = true, sfx: ArcanaSfx? = null) {
        if (pushUndo && _uiState.value.toolState.isActive) {
            toolUndoStack.addLast(_uiState.value.toolState)
            while (toolUndoStack.size > 20) toolUndoStack.removeFirst()
        }
        if (sfx != null) audio.play(sfx)
        _uiState.update {
            it.copy(
                toolState = next,
                toolUndoCount = toolUndoStack.size
            )
        }
        viewModelScope.launch { repository.saveTool(next, toolUndoStack.toList()) }
    }

    fun startToolMatch(name: String, players: List<Player>, direction: TurnDirection) {
        val skills = _uiState.value.confirmedMatchSkills.ifEmpty {
            _uiState.value.skills.filter { !it.isReserved && it.enabled }.take(16).map { it.slotNumber }
        }
        val created = ToolMatchEngine.createMatch(name, players, skills, direction)
        toolUndoStack.clear()
        saveToolInternal(created, pushUndo = false, sfx = ArcanaSfx.CONFIRM)
    }

    fun toolLogDraw(playerId: String, amount: Int, reason: String = "Robo manual") =
        saveToolInternal(ToolMatchEngine.logCardsDrawn(_uiState.value.toolState, playerId, amount, reason), sfx = ArcanaSfx.DRAW)

    fun toolLogPlay(playerId: String, amount: Int) =
        saveToolInternal(ToolMatchEngine.logCardsPlayed(_uiState.value.toolState, playerId, amount), sfx = ArcanaSfx.PLAY_CARD)

    fun toolToggleDirection() =
        saveToolInternal(ToolMatchEngine.toggleDirection(_uiState.value.toolState), sfx = ArcanaSfx.REVERSE)

    fun toolStepTurn(forward: Boolean) =
        saveToolInternal(ToolMatchEngine.stepTurn(_uiState.value.toolState, forward), sfx = ArcanaSfx.SELECT)

    fun toolActivateSkill(slotNumber: Int, activatorId: String) =
        saveToolInternal(ToolMatchEngine.activateSkill(_uiState.value.toolState, slotNumber, activatorId), sfx = ArcanaSfx.SKILL_ACTIVATE)

    fun toolResolveProcedure(
        targetPlayerId: String? = null,
        secondTargetPlayerId: String? = null,
        color: CardColor? = null,
        direction: TurnDirection? = null,
        penaltyAmount: Int? = null,
        note: String = ""
    ) = saveToolInternal(
        ToolMatchEngine.resolveSimpleSkill(
            _uiState.value.toolState,
            targetPlayerId,
            secondTargetPlayerId,
            color,
            direction,
            penaltyAmount,
            note
        ),
        sfx = ArcanaSfx.COMPLETE
    )

    fun toolCancelProcedure() =
        saveToolInternal(_uiState.value.toolState.copy(pendingProcedure = null), pushUndo = false, sfx = ArcanaSfx.SELECT)

    fun toolFinishMatch(winnerId: String) =
        saveToolInternal(ToolMatchEngine.finishMatch(_uiState.value.toolState, winnerId), sfx = ArcanaSfx.VICTORY)

    fun toolUndo() {
        if (toolUndoStack.isEmpty()) return
        val prev = toolUndoStack.removeLast()
        audio.play(ArcanaSfx.SELECT)
        _uiState.update { it.copy(toolState = prev, toolUndoCount = toolUndoStack.size) }
        viewModelScope.launch { repository.saveTool(prev, toolUndoStack.toList()) }
    }

    fun toolAddPlayer(name: String) {
        val st = _uiState.value.toolState
        if (st.players.size >= 8 || name.isBlank()) return
        val newP = Player(id = "tp_${System.currentTimeMillis()}", name = name.trim(), type = PlayerType.HUMAN)
        saveToolInternal(st.copy(players = st.players + newP), sfx = ArcanaSfx.SELECT)
    }

    fun toolRemovePlayer(id: String) {
        val st = _uiState.value.toolState
        if (st.players.size <= 2) return
        val list = st.players.filterNot { it.id == id }
        saveToolInternal(
            st.copy(players = list, currentPlayerIndex = st.currentPlayerIndex.coerceIn(0, list.lastIndex)),
            sfx = ArcanaSfx.DISCARD
        )
    }
}
