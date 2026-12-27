package com.example.arcana.data

import kotlin.random.Random

/**
 * Exactamente cinco reacciones visuales de fantasía oscura permitidas en ARCANA.
 * Nunca revelan cartas privadas ni información estratégica.
 */
enum class ReactionType(
    val id: String,
    val label: String,
    val accentHex: Long,
    val bgHex: Long
) {
    ALEGRIA("ALEGRIA", "Alegría", 0xFFFFD866, 0xF02B210A),
    RISA("RISA", "Risa", 0xFF6CE5B1, 0xF00B261C),
    SORPRESA("SORPRESA", "Sorpresa", 0xFF7BE8FF, 0xF00A2230),
    ENOJO("ENOJO", "Enojo", 0xFFFF5C73, 0xF02D0B12),
    TRISTEZA("TRISTEZA", "Tristeza", 0xFF9C8CFF, 0xF017112B);

    companion object {
        fun fromId(raw: String?): ReactionType? = entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }
    }
}

data class PlayerReactionEvent(
    val id: Long,
    val playerId: String,
    val playerName: String,
    val reaction: ReactionType,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Política de reacciones espontáneas y poco frecuentes para Bots.
 * - Solo consulta información pública del estado.
 * - Frecuencia baja y variable (nunca tras cada jugada ni todos a la vez).
 * - Nunca retrasa ni interrumpe turnos ni decisiones.
 */
object BotReactionPolicy {

    const val REACTION_DURATION_MS: Long = 2400L
    const val MIN_COOLDOWN_MS: Long = 9000L

    fun maybePickReaction(
        prev: EnCasaGameState,
        next: EnCasaGameState,
        lastGlobalBotReactionMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        random: Random = Random.Default,
        eventId: Long = nowMs
    ): PlayerReactionEvent? {
        if (next.phase == GamePhase.DEALING) return null
        if (nowMs - lastGlobalBotReactionMs < MIN_COOLDOWN_MS) return null

        val bots = next.players.filter { it.type == PlayerType.BOT }
        if (bots.isEmpty()) return null

        val isVictory = prev.phase != GamePhase.FINISHED && next.phase == GamePhase.FINISHED
        val bigPenaltyVictim = next.players.firstOrNull { afterP ->
            if (afterP.type != PlayerType.BOT) return@firstOrNull false
            val beforeSize = prev.players.find { it.id == afterP.id }?.hand?.size ?: afterP.hand.size
            (afterP.hand.size - beforeSize) >= 2
        }
        val directionChanged = prev.direction != next.direction
        val epidemiaTriggered = next.lastEpidemiaChain?.id != null && next.lastEpidemiaChain?.id != prev.lastEpidemiaChain?.id
        val someoneLow = next.players.any { it.hand.size == 1 } && prev.players.none { it.hand.size == 1 }
        val newFreezeTargetId = next.activeEffects
            .firstOrNull { it.type == ActiveEffectType.BAJO_CERO && prev.activeEffects.none { p -> p.id == it.id } }
            ?.targetPlayerId
        val frozenBot = newFreezeTargetId?.let { id -> bots.find { it.id == id } }

        // Context-coherent low probability gates so bots feel spontaneous, never spammy
        val (candidate, pool, probability) = when {
            isVictory -> {
                val winnerBot = bots.find { it.id == next.winnerId }
                if (winnerBot != null) Triple(winnerBot, listOf(ReactionType.ALEGRIA, ReactionType.RISA), 0.72f)
                else Triple(bots.random(random), listOf(ReactionType.SORPRESA, ReactionType.TRISTEZA), 0.45f)
            }
            frozenBot != null -> Triple(frozenBot, listOf(ReactionType.TRISTEZA, ReactionType.ENOJO, ReactionType.SORPRESA), 0.42f)
            bigPenaltyVictim != null -> Triple(bigPenaltyVictim, listOf(ReactionType.ENOJO, ReactionType.TRISTEZA, ReactionType.SORPRESA), 0.36f)
            epidemiaTriggered -> {
                val victimBot = bots.firstOrNull { it.id in (next.lastEpidemiaChain?.orderedVictimIds.orEmpty()) } ?: bots.random(random)
                val ownerReact = victimBot.id == next.lastEpidemiaChain?.ownerId
                val opts = if (ownerReact) listOf(ReactionType.RISA, ReactionType.ALEGRIA)
                else listOf(ReactionType.SORPRESA, ReactionType.ENOJO, ReactionType.TRISTEZA)
                Triple(victimBot, opts, 0.38f)
            }
            someoneLow -> Triple(bots.random(random), listOf(ReactionType.SORPRESA, ReactionType.ENOJO), 0.30f)
            directionChanged -> Triple(bots.random(random), listOf(ReactionType.SORPRESA, ReactionType.RISA), 0.16f)
            else -> {
                // Rare ambient personality gesture
                Triple(bots.random(random), listOf(ReactionType.ALEGRIA, ReactionType.RISA, ReactionType.SORPRESA), 0.06f)
            }
        }

        if (random.nextFloat() > probability) return null

        val chosen = pool[random.nextInt(pool.size)]
        return PlayerReactionEvent(
            id = eventId,
            playerId = candidate.id,
            playerName = candidate.name,
            reaction = chosen,
            timestampMs = nowMs
        )
    }
}
