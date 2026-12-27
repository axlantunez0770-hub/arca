package com.example.arcana.engine

import com.example.arcana.data.EnCasaGameState

/**
 * Ciclo de vida explícito de los turnos de bot para evitar bloqueos al salir,
 * suspender la app o regresar a una partida en curso.
 */
enum class BotTurnLifecycleState {
    IDLE,
    THINKING,
    PAUSED,
    RESUMING,
    EXECUTING,
    COMPLETED,
    CANCELLED
}

enum class MatchPauseReason {
    NONE,
    INTENTIONAL_PAUSE,
    NAVIGATION_AWAY,
    APP_SUSPENDED
}

/**
 * Controlador determinista (sin corrutinas ni dependencias de Android) del ciclo de vida
 * de un bot. Permite probar y garantizar que:
 * - Ningún turno se ejecute dos veces (guardia por token único).
 * - Salir o pausar nunca deje el estado permanentemente en THINKING/EXECUTING.
 * - Al regresar se pueda reanudar de forma segura.
 */
class BotTurnLifecycleController {

    var state: BotTurnLifecycleState = BotTurnLifecycleState.IDLE
        private set

    var activeToken: String? = null
        private set

    var lastCompletedToken: String? = null
        private set

    var pauseReason: MatchPauseReason = MatchPauseReason.NONE
        private set

    fun canStartTurn(token: String): Boolean {
        if (pauseReason != MatchPauseReason.NONE) return false
        if (token.isBlank()) return false
        if (token == lastCompletedToken) return false
        if (state == BotTurnLifecycleState.EXECUTING && activeToken == token) return false
        if (state == BotTurnLifecycleState.THINKING && activeToken == token) return false
        return true
    }

    fun startThinking(token: String): Boolean {
        if (!canStartTurn(token)) return false
        activeToken = token
        state = BotTurnLifecycleState.THINKING
        return true
    }

    fun startExecuting(token: String): Boolean {
        if (pauseReason != MatchPauseReason.NONE) return false
        if (token == lastCompletedToken) return false
        if (state == BotTurnLifecycleState.EXECUTING && activeToken == token) return false
        activeToken = token
        state = BotTurnLifecycleState.EXECUTING
        return true
    }

    fun markCompleted(token: String) {
        if (activeToken == token || activeToken == null) {
            lastCompletedToken = token
            activeToken = null
            state = BotTurnLifecycleState.COMPLETED
        }
    }

    fun cancelActive(reason: MatchPauseReason = MatchPauseReason.NONE) {
        activeToken = null
        if (reason != MatchPauseReason.NONE) {
            pauseReason = reason
            state = BotTurnLifecycleState.PAUSED
        } else {
            state = BotTurnLifecycleState.CANCELLED
        }
    }

    fun pause(reason: MatchPauseReason) {
        if (reason == MatchPauseReason.NONE) return
        // Intentional pause has higher priority than navigation/suspension auto-pause
        if (pauseReason == MatchPauseReason.INTENTIONAL_PAUSE && reason != MatchPauseReason.INTENTIONAL_PAUSE) {
            return
        }
        pauseReason = reason
        if (state == BotTurnLifecycleState.THINKING || state == BotTurnLifecycleState.EXECUTING || state == BotTurnLifecycleState.RESUMING) {
            state = BotTurnLifecycleState.PAUSED
        }
    }

    /**
     * Reanuda si el motivo coincide o si no existe una pausa intencional bloqueante.
     * Retorna true cuando la partida queda lista para continuar.
     */
    fun resume(clearingReason: MatchPauseReason? = null): Boolean {
        if (clearingReason != null && pauseReason == MatchPauseReason.INTENTIONAL_PAUSE && clearingReason != MatchPauseReason.INTENTIONAL_PAUSE) {
            return false
        }
        if (clearingReason != null && pauseReason != clearingReason && pauseReason != MatchPauseReason.NONE) {
            return false
        }
        pauseReason = MatchPauseReason.NONE
        activeToken = null
        state = BotTurnLifecycleState.RESUMING
        return true
    }

    fun markIdle() {
        activeToken = null
        state = BotTurnLifecycleState.IDLE
    }

    fun resetForNewMatch() {
        activeToken = null
        lastCompletedToken = null
        pauseReason = MatchPauseReason.NONE
        state = BotTurnLifecycleState.IDLE
    }

    /**
     * Si el mismo token falla inesperadamente, libera el bloqueo para permitir reintento seguro.
     */
    fun releaseOnError() {
        activeToken = null
        state = BotTurnLifecycleState.CANCELLED
    }

    companion object {
        fun computeTurnToken(game: EnCasaGameState): String {
            val proc = game.pendingProcedure
            return buildString {
                append(game.matchId)
                append("|T").append(game.turnNumber)
                append("|").append(game.phase.name)
                append("|P").append(game.currentPlayer?.id.orEmpty())
                append("|D").append(game.drawsThisTurn)
                append("|S").append(game.discardPile.size)
                if (proc != null) {
                    append("|PR").append(proc.id)
                    append("|").append(proc.type.name)
                    append("|ST").append(proc.step)
                    append("|R").append(proc.currentResponderId.orEmpty())
                    append("|CH").append(proc.currentChamber)
                    append("|RV").append(proc.revealReady)
                    append("|SH").append(proc.rouletteShooterId.orEmpty())
                }
            }
        }
    }
}
