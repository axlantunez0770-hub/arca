package com.example.arcana.audio

import com.example.arcana.data.GamePhase
import com.example.arcana.data.PlayerType

/**
 * Eventos hápticos diferenciados para ARCANA.
 * Todos son breves, no intrusivos y se emiten únicamente cuando afectan
 * al jugador humano que sostiene este dispositivo.
 */
enum class ArcanaHapticEvent(
    val timingsMs: LongArray,
    val amplitudes: IntArray
) {
    /** Robo de carta o castigo leve dirigido al jugador local. */
    CARD_DRAW(
        timingsMs = longArrayOf(0L, 32L),
        amplitudes = intArrayOf(0, 110)
    ),
    /** Castigo fuerte (+2, +4, bote, Sacrificio, Ruleta, etc.) dirigido al jugador local. */
    PENALTY(
        timingsMs = longArrayOf(0L, 48L, 52L, 68L),
        amplitudes = intArrayOf(0, 175, 0, 220)
    ),
    /** Congelamiento / Bajo Cero dirigido al jugador local. */
    FREEZE(
        timingsMs = longArrayOf(0L, 28L, 38L, 28L),
        amplitudes = intArrayOf(0, 140, 0, 140)
    ),
    /** Pérdida o salto de turno dirigido al jugador local. */
    TURN_SKIPPED(
        timingsMs = longArrayOf(0L, 58L),
        amplitudes = intArrayOf(0, 155)
    ),
    /** Habilidad negativa (Mala Fortuna, Cadenas Perpetuas, Mendigo, etc.) sobre el jugador local. */
    NEGATIVE_SKILL(
        timingsMs = longArrayOf(0L, 34L, 42L, 34L, 42L, 48L),
        amplitudes = intArrayOf(0, 145, 0, 165, 0, 195)
    ),
    /** Recordatorio calmado tras 4 s sin interacción durante el turno humano local. */
    TURN_REMINDER(
        timingsMs = longArrayOf(0L, 45L),
        amplitudes = intArrayOf(0, 95)
    )
}

/**
 * Política pura y verificable para decidir si debe vibrar el teléfono del jugador local.
 * Garantiza que nunca vibre por bots, otros jugadores locales ni jugadores remotos en Online.
 */
object ArcanaHapticPolicy {

    const val TURN_REMINDER_DELAY_MS = 4000L

    fun shouldVibrateForPlayer(
        hapticsEnabled: Boolean,
        deviceSupportsVibration: Boolean,
        affectedPlayerId: String?,
        localHumanPlayerId: String?,
        affectedPlayerType: PlayerType? = PlayerType.HUMAN
    ): Boolean {
        if (!hapticsEnabled || !deviceSupportsVibration) return false
        if (affectedPlayerId.isNullOrBlank() || localHumanPlayerId.isNullOrBlank()) return false
        if (affectedPlayerType == PlayerType.BOT) return false
        return affectedPlayerId == localHumanPlayerId
    }

    /**
     * Determina si puede iniciarse el contador de 4 s de recordatorio de turno.
     */
    fun canStartTurnReminder(
        reminderEnabled: Boolean,
        phase: GamePhase,
        isLocalHumanTurn: Boolean,
        isPaused: Boolean,
        hasBlockingAnimation: Boolean,
        alreadyRemindedThisTurn: Boolean
    ): Boolean {
        return reminderEnabled &&
            phase == GamePhase.PLAYING &&
            isLocalHumanTurn &&
            !isPaused &&
            !hasBlockingAnimation &&
            !alreadyRemindedThisTurn
    }
}

/**
 * Evita vibraciones duplicadas por el mismo evento en ráfagas rápidas o snapshots repetidos.
 */
class HapticEventDeduplicator(private val maxRemembered: Int = 48) {
    private val seen = LinkedHashSet<String>()

    @Synchronized
    fun shouldEmit(eventKey: String): Boolean {
        if (eventKey.isBlank()) return false
        if (eventKey in seen) return false
        seen.add(eventKey)
        while (seen.size > maxRemembered) {
            val first = seen.firstOrNull() ?: break
            seen.remove(first)
        }
        return true
    }

    @Synchronized
    fun clear() {
        seen.clear()
    }
}
