package com.example.arcana.engine

import com.example.arcana.data.*

/**
 * Controlador centralizado de ritmo, explicaciones de Modo Aprendizaje
 * y descripción pública segura (sin revelar cartas ni estrategias privadas).
 */
object ArcanaPaceController {

    private const val LEARNING_EXTRA_BOT_MS = 280L
    private const val LEARNING_EXTRA_HUD_MS = 1800L
    private const val LEARNING_EXTRA_READ_MS = 320L

    const val BOT_THINK_MIN_MS = 720L
    const val BOT_THINK_MAX_MS = 2150L
    const val BOT_POST_MIN_MS = 280L
    const val BOT_POST_MAX_MS = 1450L
    const val BOT_ROULETTE_SUSPENSE_MIN_MS = 650L
    const val BOT_ROULETTE_SUSPENSE_MAX_MS = 1350L
    const val QUIEN_DA_MAS_REVEAL_MIN_MS = 3000L

    fun scaledDuration(
        baseMs: Long,
        settings: GameSettings,
        minMs: Long = 180L,
        maxMs: Long = 6000L
    ): Long {
        if (!settings.animationsEnabled) return 0L
        val speed = settings.animationSpeedMultiplier.coerceIn(0.6f, 1.8f)
        val reducedFactor = if (settings.reducedMotion) 0.7f else 1.0f
        return ((baseMs * reducedFactor) / speed).toLong().coerceIn(minMs, maxMs)
    }

    /**
     * Tiempo de pensamiento unificado y equilibrado para bots tanto en modo En Casa como Online.
     * Evita tanto respuestas instantáneas/robóticas en local como demoras largas en Online.
     */
    fun botThinkDelayMs(difficulty: BotDifficulty, settings: GameSettings): Long {
        val base = settings.botDelayFor(difficulty)
        val learningExtra = if (settings.learningModeEnabled) LEARNING_EXTRA_BOT_MS else 0L
        val speed = settings.animationSpeedMultiplier.coerceIn(0.6f, 1.8f)
        val speedFactor = if (speed > 1f) 1f + (speed - 1f) * 0.55f else 1f
        val adjusted = ((base + learningExtra) / speedFactor).toLong()
        return adjusted.coerceIn(BOT_THINK_MIN_MS, BOT_THINK_MAX_MS)
    }

    fun botRouletteSuspenseMs(difficulty: BotDifficulty, settings: GameSettings): Long =
        botThinkDelayMs(difficulty, settings).coerceIn(BOT_ROULETTE_SUSPENSE_MIN_MS, BOT_ROULETTE_SUSPENSE_MAX_MS)

    fun botStepPauseMs(kind: ArcanaBotEngine.BotStepKind, settings: GameSettings): Long = when (kind) {
        ArcanaBotEngine.BotStepKind.DRAW,
        ArcanaBotEngine.BotStepKind.BEGGAR_DRAW ->
            scaledDuration(settings.drawCardMs, settings, minMs = 280L, maxMs = 950L) + 120L
        ArcanaBotEngine.BotStepKind.BEGGAR_RECEIVE ->
            scaledDuration(settings.drawCardMs + 150L, settings, minMs = 520L, maxMs = 1350L) + 140L
        ArcanaBotEngine.BotStepKind.PLAY,
        ArcanaBotEngine.BotStepKind.PASS ->
            scaledDuration(260L, settings, minMs = 180L, maxMs = 460L)
    }

    fun ojoScoutBeatMs(settings: GameSettings): Long =
        scaledDuration(650L, settings, minMs = 320L, maxMs = 900L)

    fun botPostActionPauseMs(settings: GameSettings, isImportantEvent: Boolean): Long {
        val base = if (isImportantEvent) (settings.eventReadPauseMs * 0.65f).toLong() else (settings.eventReadPauseMs * 0.36f).toLong()
        val learningExtra = if (settings.learningModeEnabled && isImportantEvent) LEARNING_EXTRA_READ_MS else 0L
        return (base + learningExtra).coerceIn(BOT_POST_MIN_MS, BOT_POST_MAX_MS)
    }

    /**
     * Reloj compartido de la carrera ¡UNO! (`EL_ULTIMO`) para que En Casa y Online
     * evalúen plazos desde el inicio común de la carrera sin apilar retrasos por bot.
     */
    class UnoRaceClock(
        val procId: String,
        val startMs: Long = System.currentTimeMillis()
    ) {
        private val targetOffsets = mutableMapOf<String, Long>()
        private var lastRespondedCount: Int = -1

        fun nextBotDeadline(
            state: EnCasaGameState,
            nowMs: Long = System.currentTimeMillis(),
            evaluateDelay: (EnCasaGameState, Player) -> Long = { s, b ->
                ArcanaBotEngine.evaluateUnoReactionDelayMs(s, b)
            }
        ): Pair<Player, Long>? {
            val proc = state.pendingProcedure ?: return null
            if (proc.id != procId || proc.type != PendingProcedureType.EL_ULTIMO || !proc.unoRaceActive || proc.revealReady) {
                return null
            }
            val eligible = proc.unoEligiblePlayerIds.ifEmpty {
                state.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(state, it.id) }.map { it.id }
            }
            val remainingBots = state.players.filter {
                it.type == PlayerType.BOT && it.id in eligible && it.id !in proc.unoResponseOrder
            }
            if (remainingBots.isEmpty()) return null

            val respondedChanged = proc.unoResponseOrder.size != lastRespondedCount
            lastRespondedCount = proc.unoResponseOrder.size
            for (bot in remainingBots) {
                val existing = targetOffsets[bot.id]
                if (existing == null || respondedChanged) {
                    val evaluated = evaluateDelay(state, bot)
                    targetOffsets[bot.id] = if (existing == null) evaluated else minOf(existing, evaluated)
                }
            }
            val nextBot = remainingBots.minByOrNull { targetOffsets[it.id] ?: Long.MAX_VALUE } ?: return null
            val targetAtMs = startMs + (targetOffsets[nextBot.id] ?: 780L)
            return nextBot to (targetAtMs - nowMs).coerceAtLeast(0L)
        }
    }

    fun eventHudDurationMs(settings: GameSettings): Long {
        val extra = if (settings.learningModeEnabled) LEARNING_EXTRA_HUD_MS else 0L
        return (settings.hudMessageMs + extra).coerceIn(2200L, 12000L)
    }

    fun turnTransferDurationMs(settings: GameSettings): Long =
        scaledDuration(baseMs = 780L, settings = settings, minMs = 260L, maxMs = 1800L)

    /**
     * Describe un acontecimiento público claro (quién, qué, a quién y resultado)
     * sin incluir cartas privadas ni decisiones ocultas.
     */
    fun describePublicEvent(prev: EnCasaGameState, next: EnCasaGameState): String? {
        val actor = prev.currentPlayer
        val actorName = actor?.name ?: "Un jugador"
        val playedCard = next.discardPile.lastOrNull()?.takeIf { next.discardPile.size > prev.discardPile.size }

        // 1. Victory
        if (next.phase == GamePhase.FINISHED && prev.phase != GamePhase.FINISHED) {
            val winnerName = next.players.find { it.id == next.winnerId }?.name
            return if (winnerName != null) "¡$winnerName ganó la partida!" else (next.finishReason ?: "La partida ha finalizado.")
        }

        // 2. Card played
        if (playedCard != null) {
            val n = prev.players.size.coerceAtLeast(1)
            val nextSeat = prev.players.getOrNull((prev.currentPlayerIndex + prev.direction.step() + n) % n)
            return when {
                playedCard.kind == CardKind.SPECIAL && playedCard.skillSlotNumber != null -> {
                    val skillName = playedCard.skillName
                        ?: SkillId.fromSlot(playedCard.skillSlotNumber)?.let { SkillLibrary.byId(it).name }
                        ?: "una habilidad"
                    "$actorName activó $skillName."
                }
                playedCard.kind == CardKind.REVERSE -> {
                    val dirLabel = if (next.direction == TurnDirection.CLOCKWISE) "horaria" else "antihoraria"
                    "$actorName jugó Reversa. La dirección cambió a $dirLabel."
                }
                playedCard.kind == CardKind.SKIP -> {
                    val targetName = nextSeat?.name ?: "el siguiente jugador"
                    if (ArcanaGameEngine.malaFortunaTargetId(prev) != null) {
                        "$actorName jugó Pierde Turno y se redirigió por Mala Fortuna."
                    } else {
                        "$actorName jugó Pierde Turno. $targetName pierde su turno."
                    }
                }
                playedCard.kind == CardKind.NUMERIC -> {
                    val colorName = playedCard.color?.label ?: next.activeColor.label
                    "$actorName jugó ${playedCard.number ?: ""} $colorName.".replace("  ", " ")
                }
                else -> "$actorName jugó una carta ${next.activeColor.label}."
            }
        }

        // 3. New active effect (protection / curse / ban)
        if (next.activeEffects.size > prev.activeEffects.size) {
            val added = next.activeEffects.lastOrNull()
            if (added != null) {
                val targetName = next.players.find { it.id == added.targetPlayerId }?.name ?: "la mesa"
                return when (added.type) {
                    ActiveEffectType.DOMO_IMPENETRABLE -> "$targetName quedó protegido por Domo Impenetrable."
                    ActiveEffectType.COLOR_PROHIBIDO -> "Se prohibió el color ${added.colorParam?.label ?: "elegido"}."
                    ActiveEffectType.VINCULO_DE_SANGRE -> "Se activó Vínculo de Sangre sobre $targetName."
                    ActiveEffectType.BAJO_CERO -> "$targetName quedó congelado por Bajo Cero."
                    ActiveEffectType.MALDICION_DEL_MENDIGO -> "$targetName recibió Maldición del Mendigo."
                    ActiveEffectType.MALA_FORTUNA -> "$targetName recibió Mala Fortuna."
                    ActiveEffectType.CADENAS_PERPETUAS -> "$targetName tiene cartas bloqueadas por Cadenas Perpetuas."
                    ActiveEffectType.DALTONISMO_GLOBAL -> "Se activó Daltonismo Global en toda la mesa."
                    ActiveEffectType.EPIDEMIA -> "Se activó Epidemia: los castigos se propagan."
                }
            }
        }

        // 4. Cards drawn (public count only!)
        val drawnEntries = next.players.mapNotNull { np ->
            val oldCount = prev.players.find { it.id == np.id }?.hand?.size ?: return@mapNotNull null
            val delta = np.hand.size - oldCount
            if (delta > 0) np.name to delta else null
        }
        if (drawnEntries.size == 1) {
            val (name, count) = drawnEntries.first()
            return "$name robó $count carta${if (count == 1) "" else "s"}."
        } else if (drawnEntries.size > 1) {
            val detail = drawnEntries.joinToString(", ") { "${it.first} (+${it.second})" }
            return "Robo múltiple: $detail."
        }

        // 5. Fallback to engine banner only if it's informative
        val banner = next.lastEffectBanner?.takeIf { it.isNotBlank() && it != prev.lastEffectBanner }
        if (banner != null) return banner

        // 6. Turn change
        val nextPlayer = next.currentPlayer
        if (prev.currentPlayer?.id != nextPlayer?.id && nextPlayer != null) {
            return "Ahora es el turno de ${nextPlayer.name}."
        }
        return null
    }

    /**
     * Determina si un cambio de estado es un acontecimiento importante
     * (habilidad, castigo, reversa, salto, cambio de color, UNO o efecto nuevo).
     */
    fun isImportantEvent(prev: EnCasaGameState, next: EnCasaGameState): Boolean {
        if (next.phase == GamePhase.FINISHED && prev.phase != GamePhase.FINISHED) return true
        if (next.activeEffects.size > prev.activeEffects.size) return true
        if (next.lockedCards.size > prev.lockedCards.size) return true
        if (next.direction != prev.direction) return true
        if (next.pendingProcedure != null && prev.pendingProcedure == null) return true
        val playedCard = next.discardPile.lastOrNull()?.takeIf { next.discardPile.size > prev.discardPile.size }
        if (playedCard != null && (playedCard.kind == CardKind.SPECIAL || playedCard.kind == CardKind.SKIP || playedCard.kind == CardKind.REVERSE)) {
            return true
        }
        val anyPenaltyDraw = next.players.any { np ->
            val oldCount = prev.players.find { it.id == np.id }?.hand?.size ?: np.hand.size
            np.hand.size - oldCount >= 2
        }
        return anyPenaltyDraw
    }

    /**
     * Explicación breve basada en las reglas reales de ARCANA para Modo Aprendizaje.
     */
    fun buildLearningHint(
        prev: EnCasaGameState?,
        next: EnCasaGameState,
        overrides: Map<Int, SkillOverride> = emptyMap()
    ): String? {
        if (next.phase == GamePhase.FINISHED) return null
        val playedCard = if (prev != null && next.discardPile.size > prev.discardPile.size) {
            next.discardPile.lastOrNull()
        } else null

        if (playedCard != null) {
            return when {
                playedCard.kind == CardKind.SKIP ->
                    "Pierde Turno: el siguiente participante no podrá realizar su turno."
                playedCard.kind == CardKind.REVERSE ->
                    "Reversa: se invierte el sentido de giro en la mesa."
                playedCard.isBlackColorChangePlusTwo ->
                    "+2 Negro: hace robar 2 cartas y cambia el color. No puede usarse para ganar como última carta."
                playedCard.kind == CardKind.SPECIAL && playedCard.skillSlotNumber != null -> {
                    val skillId = SkillId.fromSlot(playedCard.skillSlotNumber)
                    if (skillId != null) {
                        val slot = SkillLibrary.byId(skillId, overrides)
                        "${slot.name}: ${slot.effectSummary}"
                    } else null
                }
                else -> null
            }
        }

        val activePlayer = next.currentPlayer
        if (next.phase == GamePhase.PLAYING && activePlayer?.type == PlayerType.HUMAN) {
            val bannedColor = next.activeEffects.firstOrNull { it.type == ActiveEffectType.COLOR_PROHIBIDO }?.colorParam
            if (bannedColor != null) {
                return "Color Prohibido activo (${bannedColor.label}): no puedes jugar cartas de ese color."
            }
            if (ArcanaGameEngine.hasBeggarCurse(next, activePlayer.id)) {
                return "Maldición del Mendigo: no puedes robar del mazo si hay rivales con cartas; pide 1 carta (límite 4)."
            }
            val top = next.topDiscard
            if (top != null) {
                return "Puedes jugar una carta ${next.activeColor.label}, mismo número/símbolo, o una carta especial válida."
            }
        }
        return null
    }

    /**
     * Filtra entradas del historial asegurando que ningún mensaje incluya datos privados.
     */
    fun publicHistory(history: List<HistoryEntry>): List<HistoryEntry> =
        history.filterNot { entry ->
            val cat = entry.category.uppercase()
            cat.contains("SECRETO") || cat.contains("PRIVADO")
        }
}
