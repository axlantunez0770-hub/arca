package com.example.arcana.data

import com.squareup.moshi.JsonClass

enum class CardColor(val label: String) {
    ROJO("Rojo"),
    AZUL("Azul"),
    VERDE("Verde"),
    AMARILLO("Amarillo"),
    NEGRO("Negro");

    companion object {
        val PLAYABLE_COLORS = listOf(ROJO, AZUL, VERDE, AMARILLO)
    }
}

enum class CardKind {
    NUMERIC,
    SKIP,
    REVERSE,
    SPECIAL
}

enum class PlayerType(val label: String) {
    HUMAN("Persona"),
    BOT("Bot")
}

enum class BotDifficulty(val label: String, val description: String) {
    FACIL("Fácil", "Decisiones sencillas con estrategia limitada."),
    MEDIO("Medio", "Evalúa opciones disponibles y sus consecuencias inmediatas."),
    EXPERTO("Experto", "Analiza cartas, efectos activos, riesgos y consecuencias estratégicas.")
}

enum class TurnDirection(val label: String) {
    CLOCKWISE("Horaria"),
    COUNTER_CLOCKWISE("Antihoraria");

    fun reversed(): TurnDirection =
        if (this == CLOCKWISE) COUNTER_CLOCKWISE else CLOCKWISE

    fun step(): Int = if (this == CLOCKWISE) 1 else -1
}

enum class EffectCategory(val label: String) {
    POSITIVO("Positivo"),
    NEGATIVO("Negativo"),
    ATAQUE("Ataque"),
    CASTIGO("Castigo"),
    BENEFICIO("Beneficio"),
    NEUTRAL("Neutral");

    fun isBlockedByDome(): Boolean =
        this == NEGATIVO || this == ATAQUE || this == CASTIGO
}

enum class SkillId(val slotNumber: Int) {
    VINCULO_DE_SANGRE(1),
    BUSQUEDA_COLORIDA(2),
    ROTACION_DE_MAZOS(3),
    DIVIDE_Y_VENCERAS(4),
    OJO_DE_SENU(5),
    BAJO_CERO(6),
    MALA_SELECCION(7),
    COLOR_PROHIBIDO(8),
    MEZCLA_IMPERFECTA(9),
    DALTONISMO_GLOBAL(10),
    MALDICION_DEL_MENDIGO(11),
    RULETA_RUSA(12),
    EL_ULTIMO(13),
    QUIEN_DA_MAS(14),
    LA_ULTIMA_MENTIRA(15),
    JUICIO_FINAL(16),
    DOMO_IMPENETRABLE(17),
    GOLPE_EN_CADENA(18),
    EL_MAS_AMADO(19),
    MALA_FORTUNA(20),
    CADENAS_PERPETUAS(21),
    EQUILIBRIO_PERFECTO(22),
    EPIDEMIA(23),
    SACRIFICIO(24);

    companion object {
        fun fromSlot(slot: Int): SkillId? = entries.firstOrNull { it.slotNumber == slot }
    }
}

enum class DurationMode(val shortLabel: String, val label: String) {
    SEQUENTIAL("SEC.", "Secuencial"),
    UNITARY("UNIT.", "Unitario")
}

enum class SkillProcedureNeed {
    TARGET,
    COLOR,
    DIRECTION,
    CARD_SELECTION,
    VOTING,
    SIMULTANEOUS,
    MANUAL_CONFIRMATION,
    CARD_TRANSFER,
    PENALTY_RESOLUTION,
    ROULETTE,
    TRUTH_OR_LIE,
    BETRAYAL
}

@JsonClass(generateAdapter = true)
data class SkillSlot(
    val slotNumber: Int,
    val skillId: SkillId? = null,
    val name: String,
    val description: String,
    val effectSummary: String,
    val restrictions: String = "",
    val durationLabel: String = "Inmediata",
    val confirmedColor: CardColor? = null,
    val hasColorChange: Boolean = false,
    val category: EffectCategory = EffectCategory.NEUTRAL,
    val needs: List<SkillProcedureNeed> = emptyList(),
    val isReserved: Boolean = false,
    val enabled: Boolean = !isReserved,
    val symbolKey: String = "rune"
)

@JsonClass(generateAdapter = true)
data class ArcanaCard(
    val id: String,
    val kind: CardKind,
    val color: CardColor?, // null only for special slots without confirmed color assignment
    val number: Int? = null,
    val skillSlotNumber: Int? = null,
    val skillName: String? = null,
    val hasColorChange: Boolean = false,
    val specialDeckIndex: Int? = null // 1..16 position among the 16 special cards of the deck
) {
    val isOddSpecialFourColors: Boolean
        get() = kind == CardKind.SPECIAL && specialDeckIndex != null && specialDeckIndex % 2 == 1 && specialDeckIndex != 15

    val showsPlusTwoSymbol: Boolean
        get() = kind == CardKind.SPECIAL

    /** True only for the black +2 card that also triggers color change (cannot be used to win). */
    val isBlackColorChangePlusTwo: Boolean
        get() = kind == CardKind.SPECIAL && color == CardColor.NEGRO && hasColorChange && showsPlusTwoSymbol

    fun displayTitle(): String = when (kind) {
        CardKind.NUMERIC -> number?.toString() ?: "?"
        CardKind.SKIP -> "Ø"
        CardKind.REVERSE -> "⇄"
        CardKind.SPECIAL -> skillName ?: "Hab. $skillSlotNumber"
    }

    fun shortLabel(): String = when (kind) {
        CardKind.NUMERIC -> "${color?.label ?: "Arc."} $number"
        CardKind.SKIP -> "${color?.label ?: "Arc."} Pierde Turno"
        CardKind.REVERSE -> "${color?.label ?: "Arc."} Reversa"
        CardKind.SPECIAL -> "Esp. ${specialDeckIndex ?: skillSlotNumber} +2 · ${skillName ?: "Especial"}"
    }
}

@JsonClass(generateAdapter = true)
data class Player(
    val id: String,
    val name: String,
    val type: PlayerType = PlayerType.HUMAN,
    val difficulty: BotDifficulty = BotDifficulty.MEDIO,
    val hand: List<ArcanaCard> = emptyList(),
    val isConnected: Boolean = true,
    // Manual tool counters (Solo Herramienta)
    val toolCardCount: Int = 7,
    val toolCardsDrawn: Int = 0,
    val toolCardsPlayed: Int = 0,
    val toolPenalties: Int = 0,
    val characterId: String? = null
)

enum class ActiveEffectType(val label: String, val category: EffectCategory) {
    VINCULO_DE_SANGRE("Vínculo de Sangre", EffectCategory.NEGATIVO),
    BAJO_CERO("Bajo Cero", EffectCategory.CASTIGO),
    COLOR_PROHIBIDO("Color Prohibido", EffectCategory.NEGATIVO),
    DALTONISMO_GLOBAL("Daltonismo Global", EffectCategory.NEUTRAL),
    MALDICION_DEL_MENDIGO("Maldición del Mendigo", EffectCategory.CASTIGO),
    DOMO_IMPENETRABLE("Domo Impenetrable", EffectCategory.BENEFICIO),
    MALA_FORTUNA("Mala Fortuna", EffectCategory.NEGATIVO),
    CADENAS_PERPETUAS("Cadenas Perpetuas", EffectCategory.CASTIGO),
    EPIDEMIA("Epidemia", EffectCategory.NEGATIVO)
}

@JsonClass(generateAdapter = true)
data class LockedCardState(
    val cardId: String,
    val ownerPlayerId: String,
    val effectId: String
)

@JsonClass(generateAdapter = true)
data class ActiveEffect(
    val id: String,
    val type: ActiveEffectType,
    val sourcePlayerId: String,
    val targetPlayerId: String? = null, // null for global effects (Color Prohibido, Daltonismo, Epidemia)
    val colorParam: CardColor? = null,
    val remainingTurns: Int,
    val initialTurns: Int,
    val startsOnNextPlayer: Boolean = true,
    val activatedByPlayerId: String = sourcePlayerId,
    val pendingStartTick: Boolean = true,
    val durationMode: DurationMode = DurationMode.UNITARY,
    val note: String = ""
)

enum class HistoryEventKind(val label: String) {
    CARD_PLAYED("Cartas"),
    SKILL_ACTIVATED("Habilidades"),
    PENALTY("Castigos"),
    SWAP("Intercambios"),
    DIRECTION_CHANGE("Dirección"),
    FROZEN("Congelación"),
    UNFROZEN("Liberación"),
    TURN_SKIPPED("Turnos perdidos"),
    EFFECT_ENDED("Fin de efecto"),
    VICTORY("Resultado"),
    DRAW("Robo"),
    SYSTEM("Mesa")
}

@JsonClass(generateAdapter = true)
data class HistoryEntry(
    val id: String,
    val turnNumber: Int,
    val category: String,
    val actorName: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
    // Optional structured metadata for redesigned chronological history (backward-compatible)
    val targetNames: List<String> = emptyList(),
    val result: String = "",
    val consequence: String = "",
    val eventKind: HistoryEventKind? = null
)

@JsonClass(generateAdapter = true)
data class MatchPlayerStats(
    val cardsDrawn: Int = 0,
    val cardsPlayed: Int = 0,
    val maxHandSize: Int = 0,
    val skillsActivated: Int = 0,
    val penaltiesReceived: Int = 0,
    val penaltiesBlocked: Int = 0,
    val swapsParticipated: Int = 0,
    val frozenTurnsSpent: Int = 0,
    val risksTaken: Int = 0,
    val turnsSkipped: Int = 0
)

@JsonClass(generateAdapter = true)
data class EpidemiaChainEvent(
    val id: Long,
    val ownerId: String,
    val ownerName: String,
    val casterId: String,
    val casterName: String,
    val kind: String, // "+2" o "Pierde Turno"
    val primaryVictimId: String,
    val orderedVictimIds: List<String>,
    val blockedVictimIds: List<String> = emptyList(),
    val issuedAtMs: Long = System.currentTimeMillis(),
    // Authoritative single-source sequence computed by the engine (excludes caster & owner, starts at primaryVictimId).
    val orderedStepIds: List<String> = emptyList()
) {
    /**
     * Devuelve la secuencia única y autoritativa de nodos de propagación.
     * Si el evento proviene de un snapshot antiguo sin `orderedStepIds`, reconstruye el mismo orden determinista.
     */
    fun authoritativeSteps(): List<String> {
        if (orderedStepIds.isNotEmpty()) return orderedStepIds
        return buildList {
            if (primaryVictimId.isNotBlank() && primaryVictimId != casterId && primaryVictimId != ownerId) {
                add(primaryVictimId)
            }
            orderedVictimIds.forEach { vid ->
                if (vid.isNotBlank() && vid != casterId && vid != ownerId && vid !in this) {
                    add(vid)
                }
            }
        }
    }
}

@JsonClass(generateAdapter = true)
data class DrawDeliveryOrder(
    val sequenceId: Long,
    val actionEventId: Long,
    val playerId: String,
    val playerName: String,
    val cardIds: List<String>,
    val count: Int,
    val reason: String,
    val isPenalty: Boolean
)

enum class PendingProcedureType {
    CHOOSE_COLOR_WHEEL,
    VINCULO_DE_SANGRE,
    BUSQUEDA_COLORIDA,
    ROTACION_DE_MAZOS,
    DIVIDE_Y_VENCERAS,
    OJO_DE_SENU,
    BAJO_CERO,
    MALA_SELECCION,
    COLOR_PROHIBIDO,
    MEZCLA_IMPERFECTA,
    MALDICION_DEL_MENDIGO,
    RULETA_RUSA,
    EL_ULTIMO,
    QUIEN_DA_MAS,
    LA_ULTIMA_MENTIRA,
    JUICIO_FINAL,
    DOMO_IMPENETRABLE,
    GOLPE_EN_CADENA,
    EL_MAS_AMADO,
    MALA_FORTUNA,
    CADENAS_PERPETUAS,
    EQUILIBRIO_PERFECTO,
    EPIDEMIA,
    SACRIFICIO
}

@JsonClass(generateAdapter = true)
data class PendingProcedure(
    val id: String,
    val type: PendingProcedureType,
    val skillSlotNumber: Int? = null,
    val skillName: String,
    val activatorPlayerId: String,
    val step: Int = 0,
    val currentResponderId: String? = null,
    val pendingPlayerIds: List<String> = emptyList(),
    val targetPlayerId: String? = null,
    val secondTargetPlayerId: String? = null,
    val selectedColor: CardColor? = null,
    val selectedDirection: TurnDirection? = null,
    val chosenCardIds: List<String> = emptyList(),
    val stolenCardIds: List<String> = emptyList(),
    // Simultaneous / secret responses keyed by playerId
    val secretChoices: Map<String, String> = emptyMap(),
    // For roulette
    val bulletChamber: Int = -1,
    val currentChamber: Int = 0,
    val rouletteShooterId: String? = null,
    // For chain strike
    val chainPenalty: Int = 3,
    val chainPassedPlayerIds: List<String> = emptyList(),
    val chainCurrentIndex: Int = 0,
    // For La Última Mentira
    val claimedHasColor: Boolean? = null,
    val claimedColor: CardColor? = null,
    // For black color-change card applied after mandatory effect
    val triggerColorWheelAfter: Boolean = false,
    // For CHOOSE_COLOR_WHEEL right after Color Prohibido: forbids picking this color
    val excludedColorOverride: CardColor? = null,
    // For ambiguous/pending definition states
    val statusMessage: String = "",
    val revealReady: Boolean = false,
    val revealSummary: String = "",
    val tiedPlayerIds: List<String> = emptyList(),
    // Live chronological log of player actions inside this skill procedure
    val actionLog: List<String> = emptyList(),
    // Exact quota locked by first/activator submission in Quién Da Más (1, 2, or 3)
    val quienDaMasQuota: Int? = null,
    // Subset of players selected to participate in Ruleta Rusa (empty = all players)
    val rouletteParticipantIds: List<String> = emptyList(),
    // Competitive UNO race state for El Último
    val unoRaceActive: Boolean = false,
    val unoExemptPlayerId: String? = null,
    val unoWinnerPlayerId: String? = null,
    val unoEligiblePlayerIds: List<String> = emptyList(),
    val unoResponseOrder: List<String> = emptyList(),
    // Simplified result highlights for Mala Selección & Quién Da Más
    val savedPlayerIds: List<String> = emptyList(),
    val penalizedPlayerIds: List<String> = emptyList(),
    val quienDaMasPotCount: Int = 0,
    val quienDaMasScores: Map<String, Int> = emptyMap(),
    // Actual card drawn from central deck in La Última Mentira
    val drawnMentiraCardId: String? = null,
    // Minimum hand size snapshot for Equilibrio Perfecto
    val equilibriumMinHand: Int? = null,
    // Chosen sacrificed turns (1..3) for Sacrificio
    val sacrificedTurns: Int = 0
)

object ArcanaTiming {
    /** Tiempo proporcional de lectura para mensajes temporales (nunca cierra HUDs de decisión). */
    fun readingDurationMs(text: String): Long =
        (2600L + text.length * 48L).coerceIn(3200L, 12000L)
}

enum class GamePhase {
    DEALING,
    AWAITING_PASS_DEVICE,
    PLAYING,
    PROCEDURE_PAUSED,
    FINISHED
}

@JsonClass(generateAdapter = true)
data class ExpiredEffectEvent(
    val id: String,
    val label: String,
    val targetName: String?
)

@JsonClass(generateAdapter = true)
data class EnCasaGameState(
    val matchId: String = "match_${System.currentTimeMillis()}",
    val phase: GamePhase = GamePhase.DEALING,
    val players: List<Player> = emptyList(),
    val selectedSkillSlots: List<Int> = emptyList(),
    val drawPile: List<ArcanaCard> = emptyList(),
    val discardPile: List<ArcanaCard> = emptyList(),
    val activeColor: CardColor = CardColor.ROJO,
    val currentPlayerIndex: Int = 0,
    val direction: TurnDirection = TurnDirection.CLOCKWISE,
    val turnNumber: Int = 1,
    val drawsThisTurn: Int = 0,
    val hasDrawnThisTurn: Boolean = false,
    val hasPlayedCardThisTurn: Boolean = false,
    val activeEffects: List<ActiveEffect> = emptyList(),
    val pendingProcedure: PendingProcedure? = null,
    val procedureRevealedForId: String? = null,
    val history: List<HistoryEntry> = emptyList(),
    val winnerId: String? = null,
    val finishReason: String = "",
    val manualEndTurnMode: Boolean = false,
    val awaitingEndTurnConfirmation: Boolean = false,
    val handRevealedForCurrentPlayer: Boolean = false,
    val lastEffectBanner: String? = null,
    val lastActionEventId: Long = 0L,
    val recentlyExpired: List<ExpiredEffectEvent> = emptyList(),
    val beggarTransferPending: Boolean = false,
    // Independent forced skips triggered by Mala Fortuna redirection (separate from Bajo Cero!)
    val pendingForcedSkips: Map<String, Int> = emptyMap(),
    // Populated when the match ends due to drawPile exhaustion (lowest numeric sum wins)
    val finalScores: List<PlayerScoreSummary> = emptyList(),
    // Per-match snapshot of user skill customizations (durations, text, intro timing)
    val skillOverrides: Map<Int, SkillOverride> = emptyMap(),
    // Concrete cards locked face-down by Cadenas Perpetuas (unusable until unlocked)
    val lockedCards: List<LockedCardState> = emptyList(),
    // Number of times the discard pile has been recycled into drawPile (unlimited recycles)
    val deckRecycleCount: Int = 0,
    // Per-match measurable behavior statistics (never alters permanent account stats)
    val playerStats: Map<String, MatchPlayerStats> = emptyMap(),
    // Authoritative last Epidemia chain propagation event for exact step-by-step animation
    val lastEpidemiaChain: EpidemiaChainEvent? = null,
    // Origin reason for each player's queued skip turns (e.g. "Epidemia", "Mala Fortuna")
    val pendingSkipReasons: Map<String, String> = emptyMap(),
    // Authoritative two-level sequential draw delivery orders (all cards of player 1, then player 2, etc.)
    val lastDrawDeliveries: List<DrawDeliveryOrder> = emptyList(),
    // Set when a black +2 color-change card is played so CHOOSE_COLOR_WHEEL triggers after its effect ends
    val pendingColorWheelForActivatorId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentPlayerIndex)

    val topDiscard: ArcanaCard?
        get() = discardPile.lastOrNull()

    val totalCardCount: Int
        get() = drawPile.size + discardPile.size + players.sumOf { it.hand.size }

    fun isCardLocked(cardId: String): Boolean = lockedCards.any { it.cardId == cardId }

    fun lockedCardIdsFor(playerId: String): Set<String> =
        lockedCards.filter { it.ownerPlayerId == playerId }.map { it.cardId }.toSet()

    /** Regla obligatoria: solo se puede terminar turno tras jugar una carta válida o robar 4 cartas. */
    val canEndTurn: Boolean
        get() = phase == GamePhase.PLAYING &&
            pendingProcedure == null &&
            (hasPlayedCardThisTurn || drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW)
}

object ArcanaNames {
    private val pool = listOf(
        "Vespera", "Kaelen", "Morvath", "Lyra", "Thalion", "Nyx",
        "Seraphine", "Draven", "Isolde", "Orpheus", "Ravena", "Malakor",
        "Elara", "Thorne", "Soren", "Calista", "Aldric", "Selene",
        "Corvus", "Astrid", "Zarek", "Morgana", "Dorian", "Freya",
        "Lucian", "Eris", "Valen", "Sybil", "Cassian", "Valkira"
    )

    fun randomUnique(usedNames: Collection<String>, random: kotlin.random.Random = kotlin.random.Random.Default): String {
        val usedLower = usedNames.map { it.trim().lowercase() }.toSet()
        val available = pool.filter { it.lowercase() !in usedLower }
        return if (available.isNotEmpty()) available[random.nextInt(available.size)]
        else "${pool[random.nextInt(pool.size)]} ${random.nextInt(2, 100)}"
    }

    /**
     * Genera una alineación aleatoria de 3 a 8 participantes para «En Casa»:
     * - El primer personaje siempre es una Persona.
     * - Cualquier otra Persona ya registrada se conserva intacta (nunca se suplanta por un bot).
     * - Los espacios restantes se rellenan con Bots en dificultad EXPERTO.
     */
    fun buildQuickRandomPlayers(
        existing: List<Player>,
        random: kotlin.random.Random = kotlin.random.Random.Default,
        idSeed: Long = System.currentTimeMillis()
    ): List<Player> {
        val preserved = mutableListOf<Player>()
        if (existing.isEmpty()) {
            preserved += Player(id = "p1", name = "Jugador 1", type = PlayerType.HUMAN)
        } else {
            // El primer personaje siempre debe ser una Persona
            val first = existing.first()
            preserved += if (first.type == PlayerType.HUMAN) first else first.copy(type = PlayerType.HUMAN)
            // Mantener intactas todas las demás Personas ya registradas
            existing.drop(1).filter { it.type == PlayerType.HUMAN }.forEach { preserved += it }
        }

        val minPlayers = maxOf(3, preserved.size).coerceAtMost(8)
        val maxPlayers = 8
        val targetCount = if (minPlayers >= maxPlayers) maxPlayers else random.nextInt(minPlayers, maxPlayers + 1)

        val result = preserved.take(8).toMutableList()
        val usedNames = result.map { it.name }.toMutableList()
        var botIdx = 1
        while (result.size < targetCount) {
            val botName = randomUnique(usedNames, random)
            usedNames += botName
            result += Player(
                id = "bot_q_${idSeed}_${botIdx++}",
                name = botName,
                type = PlayerType.BOT,
                difficulty = BotDifficulty.EXPERTO
            )
        }
        return result
    }
}

@JsonClass(generateAdapter = true)
data class ToolMatchState(
    val matchId: String = "tool_${System.currentTimeMillis()}",
    val matchName: String = "Partida Física",
    val isActive: Boolean = false,
    val isFinished: Boolean = false,
    val players: List<Player> = emptyList(),
    val selectedSkillSlots: List<Int> = emptyList(),
    val currentPlayerIndex: Int = 0,
    val direction: TurnDirection = TurnDirection.CLOCKWISE,
    val turnNumber: Int = 1,
    val activeColor: CardColor = CardColor.ROJO,
    val activeEffects: List<ActiveEffect> = emptyList(),
    val pendingProcedure: PendingProcedure? = null,
    val history: List<HistoryEntry> = emptyList(),
    val winnerId: String? = null,
    val winnerName: String? = null,
    val manualEndTurnMode: Boolean = false,
    val lastResultBanner: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentPlayerIndex)
}

@JsonClass(generateAdapter = true)
data class AudioSettings(
    val sfxVolume: Float = 0.85f,
    val musicVolume: Float = 0.45f,
    val muted: Boolean = false,
    val masterVolume: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class SkillOverride(
    val description: String? = null,
    val effectSummary: String? = null,
    val customDurationTurns: Int? = null,
    val introMs: Long? = null,
    val penaltyCards: Int? = null,
    val secondaryPenaltyCards: Int? = null,
    val tertiaryPenaltyCards: Int? = null,
    val maxTargets: Int? = null,
    val chamberCount: Int? = null,
    val bulletCount: Int? = null,
    val allowReverseEffect: Boolean? = null,
    val allowOptionToggle: Boolean? = null
)

enum class GamePaceMode(val label: String, val description: String) {
    TRANQUILO("Tranquilo", "Recomendado para principiantes y partidas familiares."),
    NORMAL("Normal", "Ritmo equilibrado con pausas moderadas."),
    RAPIDO("Rápido", "Menor espera manteniendo visibles los eventos clave.")
}

enum class GraphicsQuality(
    val label: String,
    val subtitle: String,
    val level: Int,
    val particleScale: Float,
    val showCardFiligree: Boolean,
    val showAmbientEmbers: Boolean,
    val showAdvancedGlows: Boolean,
    val maxShadowElevationDp: Float
) {
    BAJA("Baja", "Máxima fluidez y mínimo consumo.", 0, 0f, false, false, false, 2f),
    MEDIA("Media", "Equilibrio limpio entre detalle y fluidez.", 1, 0.45f, true, false, false, 5f),
    ALTA("Alta", "Efectos y brillos completos optimizados.", 2, 0.80f, true, true, true, 8f),
    ULTRA("Ultra", "Máximo detalle arcano optimizado para gama media.", 3, 1.0f, true, true, true, 12f)
}

@JsonClass(generateAdapter = true)
data class GameSettings(
    // Centralized pace mode (coordinates bots, animations, and event pauses)
    val paceMode: GamePaceMode = GamePaceMode.TRANQUILO,
    // 10 independent configurable timing sliders (milliseconds)
    val cardAnimMs: Long = 760L,
    val dealCardMs: Long = 360L,
    val botDelayMs: Long = 2050L,
    val hudMessageMs: Long = 6800L,
    val skillIntroMs: Long = 3000L,
    val penaltyAnimMs: Long = 1050L,
    val colorChangeMs: Long = 1250L,
    val skipTurnMs: Long = 1450L,
    val drawCardMs: Long = 650L,
    val specialSkillAnimMs: Long = 2100L,
    // Reading pause after important events before bots/next turn advance
    val eventReadPauseMs: Long = 1600L,
    // Coherent animation speed multiplier (0.6x = slower/calmer, 1.0x = normal, 1.6x = faster)
    val animationSpeedMultiplier: Float = 0.75f,
    // Audio settings
    val masterVolume: Float = 1.0f,
    val sfxVolume: Float = 0.85f,
    val musicVolume: Float = 0.45f,
    val muted: Boolean = false,
    // Per-difficulty bot thinking delays (independent from visual animation durations)
    val botEasyDelayMs: Long = 1700L,
    val botMediumDelayMs: Long = 2050L,
    val botExpertDelayMs: Long = 2400L,
    // Independent toggle for visual animations (never tied to audio mute)
    val animationsEnabled: Boolean = true,
    // Accessibility reduced-motion toggle (softens transitions/particles without removing clarity)
    val reducedMotion: Boolean = false,
    // Smart 4s inactivity haptic reminder on local player's active turn
    val turnReminderVibrationEnabled: Boolean = true,
    // Targeted haptic feedback exclusively when events affect the local human player
    val eventHapticsEnabled: Boolean = true,
    // Learning mode for new players (brief real-rule hints, extra read time, calmer bots)
    val learningModeEnabled: Boolean = true,
    // Local privacy mode when multiple humans share one device
    val localPrivacyModeEnabled: Boolean = true,
    // Optional pause automatically at each turn change
    val autoPauseBetweenTurns: Boolean = false,
    // Auto-continue after important events (false = wait for manual Continuar)
    val autoContinueAfterEvent: Boolean = true,
    // Per-skill customization keyed by slotNumber (1..23)
    val skillOverrides: Map<Int, SkillOverride> = emptyMap(),
    // Persistent account profile & favorite characters (kept across updates/resets until cleared by user)
    val accountDisplayName: String = "",
    val accountCharacterId: String? = null,
    val favoriteCharacterIds: List<String> = emptyList(),
    // Optimized visual quality tier (BAJA / MEDIA / ALTA / ULTRA)
    val graphicsQuality: GraphicsQuality = GraphicsQuality.ALTA
) {
    fun botDelayFor(difficulty: BotDifficulty): Long = when (difficulty) {
        BotDifficulty.FACIL -> botEasyDelayMs
        BotDifficulty.MEDIO -> botMediumDelayMs
        BotDifficulty.EXPERTO -> botExpertDelayMs
    }.coerceIn(350L, 5000L)

    fun applyPaceMode(mode: GamePaceMode): GameSettings = when (mode) {
        GamePaceMode.TRANQUILO -> copy(
            paceMode = GamePaceMode.TRANQUILO,
            cardAnimMs = 760L,
            dealCardMs = 360L,
            botDelayMs = 2050L,
            botEasyDelayMs = 1700L,
            botMediumDelayMs = 2050L,
            botExpertDelayMs = 2400L,
            hudMessageMs = 6800L,
            skillIntroMs = 3000L,
            penaltyAnimMs = 1050L,
            colorChangeMs = 1250L,
            skipTurnMs = 1450L,
            drawCardMs = 650L,
            specialSkillAnimMs = 2100L,
            eventReadPauseMs = 1600L,
            animationSpeedMultiplier = 0.75f
        )
        GamePaceMode.NORMAL -> copy(
            paceMode = GamePaceMode.NORMAL,
            cardAnimMs = 520L,
            dealCardMs = 260L,
            botDelayMs = 1300L,
            botEasyDelayMs = 1050L,
            botMediumDelayMs = 1300L,
            botExpertDelayMs = 1600L,
            hudMessageMs = 4800L,
            skillIntroMs = 2200L,
            penaltyAnimMs = 780L,
            colorChangeMs = 950L,
            skipTurnMs = 1100L,
            drawCardMs = 480L,
            specialSkillAnimMs = 1500L,
            eventReadPauseMs = 900L,
            animationSpeedMultiplier = 1.0f
        )
        GamePaceMode.RAPIDO -> copy(
            paceMode = GamePaceMode.RAPIDO,
            cardAnimMs = 320L,
            dealCardMs = 160L,
            botDelayMs = 750L,
            botEasyDelayMs = 600L,
            botMediumDelayMs = 750L,
            botExpertDelayMs = 900L,
            hudMessageMs = 3200L,
            skillIntroMs = 1350L,
            penaltyAnimMs = 500L,
            colorChangeMs = 620L,
            skipTurnMs = 720L,
            drawCardMs = 300L,
            specialSkillAnimMs = 950L,
            eventReadPauseMs = 420L,
            animationSpeedMultiplier = 1.35f
        )
    }

    fun toAudioSettings(): AudioSettings = AudioSettings(
        sfxVolume = sfxVolume,
        musicVolume = musicVolume,
        muted = muted,
        masterVolume = masterVolume
    )

    companion object {
        val DEFAULT = GameSettings()
    }
}

@JsonClass(generateAdapter = true)
data class PlayerScoreSummary(
    val playerId: String,
    val playerName: String,
    val numericSum: Int,
    val numericCount: Int,
    val totalCards: Int,
    val isWinner: Boolean
)

enum class VisualEventType {
    CARD_PLAYED,
    CARD_DRAWN,
    PENALTY_PLUS_TWO,
    SKIP_TURN,
    REVERSE_DIR,
    COLOR_CHANGE,
    SKILL_CAST,
    ROULETTE_SHOT,
    DECK_EXHAUSTED,
    DECK_RECYCLED,
    EFFECT_EXPIRED,
    CHAINS_LOCKED,
    UNO_RACE,
    DECK_ROTATION,
    CARD_STEAL
}

data class VisualEvent(
    val id: Long,
    val type: VisualEventType,
    val actorId: String? = null,
    val actorName: String = "",
    val targetId: String? = null,
    val targetName: String = "",
    val amount: Int = 0,
    val card: ArcanaCard? = null,
    val color: CardColor? = null,
    val direction: TurnDirection? = null,
    val skillId: SkillId? = null,
    val label: String = "",
    val durationMs: Long = 900L,
    val isHit: Boolean = false
)

/**
 * Paso individual dentro de una secuencia ordenada de robos carta por carta.
 * Permite animar cada carta volando boca arriba desde el mazo hacia el jugador afectado.
 */
data class CardDrawStep(
    val id: Long,
    val card: ArcanaCard,
    val targetId: String,
    val targetName: String,
    val isPenalty: Boolean,
    val stepIndex: Int,
    val totalInBurst: Int,
    val reasonLabel: String,
    val durationMs: Long,
    val pauseAfterMs: Long = 170L,
    val playPenaltySfx: Boolean = false,
    val postRecycle: Boolean = false,
    val faceDownOnly: Boolean = false
)

enum class ColorSearchPhase {
    SEARCHING,
    FOUND,
    NOT_FOUND
}

/**
 * Estado visual transitorio de la secuencia animada de Búsqueda Colorida (Paso 3).
 * No altera el estado oficial del motor hasta concluir la búsqueda visual.
 */
data class ColorSearchAnimState(
    val id: Long,
    val targetId: String,
    val targetName: String,
    val targetRelSeatIndex: Int,
    val requestedColor: CardColor,
    val inspectedCards: List<ArcanaCard>,
    val currentFlightIndex: Int = -1,
    val currentFlightDurationMs: Long = 620L,
    val revealedCount: Int = 0,
    val matchedCardId: String? = null,
    val donorId: String? = null,
    val donorName: String? = null,
    val stolenCard: ArcanaCard? = null,
    val phase: ColorSearchPhase = ColorSearchPhase.SEARCHING,
    val targetCharacterId: String? = null
)

/**
 * Presentación cinematográfica uniforme de 3 segundos al activarse cualquier habilidad
 * (temporal o instantánea). Sirve de base común para todas las habilidades de ARCANA.
 */
data class SkillPresentationState(
    val id: Long,
    val skillId: SkillId,
    val skillName: String,
    val activatorId: String,
    val activatorName: String,
    val activatorRelSeatIndex: Int,
    val targetId: String? = null,
    val targetName: String? = null,
    val targetRelSeatIndex: Int? = null,
    val colorParam: CardColor? = null,
    val variantColor: CardColor? = null,
    val headlineText: String,
    val durationMs: Long = 3000L,
    val playbackState: AnimationPlaybackState = AnimationPlaybackState.BLOCKING,
    val activatorCharacterId: String? = null,
    val targetCharacterId: String? = null
)

/**
 * Evento público autoritativo de presentación compartido entre todos los clientes
 * (En Casa y Online). NUNCA incluye manos privadas ni valores ocultos.
 */
data class SharedPresentationEvent(
    val id: Long = 0L,
    val skillId: SkillId = SkillId.VINCULO_DE_SANGRE,
    val activatorId: String = "",
    val activatorName: String = "",
    val targetId: String? = null,
    val targetName: String? = null,
    val colorParam: CardColor? = null,
    val headlineText: String = "",
    val durationMs: Long = 3000L,
    val playbackState: AnimationPlaybackState = AnimationPlaybackState.BLOCKING,
    val issuedAtMs: Long = 0L,
    val amount: Int = 0
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "skillId" to skillId.name,
        "activatorId" to activatorId,
        "activatorName" to activatorName,
        "targetId" to targetId,
        "targetName" to targetName,
        "colorParam" to colorParam?.name,
        "headlineText" to headlineText,
        "durationMs" to durationMs,
        "playbackState" to playbackState.name,
        "issuedAtMs" to issuedAtMs,
        "amount" to amount
    )

    companion object {
        fun fromMap(raw: Any?): SharedPresentationEvent? {
            val map = raw as? Map<*, *> ?: return null
            val id = (map["id"] as? Number)?.toLong() ?: return null
            if (id <= 0L) return null
            val skillId = (map["skillId"] as? String)
                ?.let { runCatching { SkillId.valueOf(it) }.getOrNull() }
                ?: return null
            val color = (map["colorParam"] as? String)
                ?.let { runCatching { CardColor.valueOf(it) }.getOrNull() }
            val playback = (map["playbackState"] as? String)
                ?.let { runCatching { AnimationPlaybackState.valueOf(it) }.getOrNull() }
                ?: AnimationPlaybackState.BLOCKING
            return SharedPresentationEvent(
                id = id,
                skillId = skillId,
                activatorId = map["activatorId"] as? String ?: "",
                activatorName = map["activatorName"] as? String ?: "",
                targetId = map["targetId"] as? String,
                targetName = map["targetName"] as? String,
                colorParam = color,
                headlineText = map["headlineText"] as? String ?: "",
                durationMs = (map["durationMs"] as? Number)?.toLong()?.coerceIn(1000L, 4500L) ?: 3000L,
                playbackState = playback,
                issuedAtMs = (map["issuedAtMs"] as? Number)?.toLong() ?: 0L,
                amount = (map["amount"] as? Number)?.toInt() ?: 0
            )
        }
    }
}

/**
 * Notificación superior breve (3 segundos) para habilidades instantáneas.
 * No permanece en la barra de efectos activos.
 */
data class InstantSkillNotification(
    val id: Long,
    val skillId: SkillId,
    val skillName: String,
    val activatorId: String,
    val activatorName: String,
    val activatorRelSeatIndex: Int,
    val targetId: String? = null,
    val targetName: String? = null,
    val targetRelSeatIndex: Int? = null,
    val colorParam: CardColor? = null,
    val durationMs: Long = 3000L,
    val activatorCharacterId: String? = null,
    val targetCharacterId: String? = null
)

/**
 * Estado visual transitorio para la animación direccional de intercambio al confirmar Ojo de Senu.
 * Solo transporta la cantidad y metadatos de asientos; no revela cartas ajenas al rival.
 */
data class OjoDeSenuExchangeAnimState(
    val id: Long,
    val activatorId: String,
    val activatorName: String,
    val targetId: String,
    val targetName: String,
    val exchangeCount: Int,
    val durationMs: Long = 3200L
)

/**
 * Fases compartidas de la nueva experiencia visual de Divide y Vencerás
 * sobre la Arena de Polvo central de la mesa.
 */
enum class DivideArenaPhase {
    SELECTING,
    DISINTEGRATING
}

/**
 * Estado visual compartido de la Arena de Polvo y desintegración progresiva
 * de Divide y Vencerás. Visible para todos los jugadores; solo transporta
 * cantidades y metadatos públicos (nunca cartas privadas).
 */
data class DivideArenaAnimState(
    val id: Long,
    val activatorId: String,
    val activatorName: String,
    val phase: DivideArenaPhase,
    val selectedCount: Int = 0,
    val requiredCount: Int = 0,
    val durationMs: Long = 2900L
)

/**
 * Fases coreografiadas de la animación de Mezcla Imperfecta.
 * Todas las cartas viajan y se mezclan estrictamente boca abajo.
 */
enum class MezclaImperfectaPhase {
    GATHER,
    SHUFFLE,
    REDISTRIBUTE
}

/**
 * Estado visual transitorio y bloqueante de Mezcla Imperfecta.
 * Solo expone cantidades por jugador (nunca valores, símbolos ni colores de cartas).
 */
data class MezclaImperfectaAnimState(
    val id: Long,
    val phase: MezclaImperfectaPhase = MezclaImperfectaPhase.GATHER,
    val activatorId: String,
    val activatorName: String,
    val preUnlockedCounts: Map<String, Int>,
    val postUnlockedCounts: Map<String, Int>,
    val lockedCounts: Map<String, Int>,
    val totalUnlockedCards: Int,
    val gatherDurationMs: Long = 620L,
    val shuffleDurationMs: Long = 1150L,
    val redistributeDurationMs: Long = 720L
) {
    val totalDurationMs: Long
        get() = gatherDurationMs + shuffleDurationMs + redistributeDurationMs
}

/**
 * Estado autoritativo de la transición de alma entre turnos.
 * Actúa como puerta lógica real: humanos y bots no pueden actuar mientras esté activo.
 */
data class TurnTransferState(
    val id: Long,
    val fromPlayerId: String,
    val toPlayerId: String,
    val direction: TurnDirection,
    val activeColor: CardColor,
    val durationMs: Long = 780L
)

/**
 * Estado global explícito de reproducción de animaciones para sincronizar jugadores humanos y bots
 * sin depender de retrasos arbitrarios.
 */
enum class AnimationPlaybackState {
    /** No hay animaciones activas. */
    FINISHED,
    /** Efecto meramente decorativo que NO bloquea el turno ni a los bots. */
    DECORATIVE,
    /** Ventana interactiva que espera decisión (ej. Ojo de Senu HUD, ¡UNO!, rueda de color). */
    DECISION_REQUIRED,
    /** Presentación, mezcla o transición de turno que bloquea acciones hasta concluir. */
    BLOCKING
}


