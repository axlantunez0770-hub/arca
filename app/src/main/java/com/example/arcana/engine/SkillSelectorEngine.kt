package com.example.arcana.engine

import com.example.arcana.data.SkillLibrary
import com.example.arcana.data.SkillSlot
import kotlin.random.Random

/**
 * Selector de las 16 habilidades con:
 * - Aleatorización sin repetición dentro del ciclo de combinaciones.
 * - Validación estricta (>= 16 habilitadas).
 * - Selección manual por tarjetas con pila de Deshacer y autocompletado exacto.
 */
object SkillSelectorEngine {

    data class ManualSelectionState(
        val pool: List<SkillSlot>,
        val acceptedSlots: List<Int> = emptyList(),
        val rejectedSlots: List<Int> = emptyList(),
        val currentIndex: Int = 0,
        val history: List<Decision> = emptyList()
    ) {
        val currentSkill: SkillSlot? get() = pool.getOrNull(currentIndex)
        val remainingSlotsNeeded: Int get() = (SkillLibrary.REQUIRED_MATCH_SKILLS - acceptedSlots.size).coerceAtLeast(0)
        val remainingToReview: Int get() = (pool.size - currentIndex).coerceAtLeast(0)
        val isComplete: Boolean get() = acceptedSlots.size == SkillLibrary.REQUIRED_MATCH_SKILLS
    }

    data class Decision(val slotNumber: Int, val accepted: Boolean, val autoIncluded: List<Int> = emptyList())

    fun canRandomize(slots: List<SkillSlot>): Boolean =
        slots.count { !it.isReserved && it.enabled } >= SkillLibrary.REQUIRED_MATCH_SKILLS

    /**
     * Calcula la selección de 16 habilidades ANTES de iniciar la ceremonia.
     * Evita repetir combinaciones previas dentro del ciclo disponible cuando sea posible.
     */
    fun drawRandom16(
        slots: List<SkillSlot>,
        previousSignatures: Set<String>,
        random: Random = Random.Default
    ): Pair<List<Int>, Boolean> {
        val enabled = slots.filter { !it.isReserved && it.enabled }.map { it.slotNumber }
        require(enabled.size >= SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Se necesitan al menos 16 habilidades habilitadas para sortear (actualmente ${enabled.size})."
        }

        // Try up to 40 draws to avoid repeating a signature in the current cycle
        repeat(40) {
            val picked = enabled.shuffled(random).take(SkillLibrary.REQUIRED_MATCH_SKILLS)
            val sig = picked.sorted().joinToString("-")
            if (sig !in previousSignatures) {
                return picked to false // false = cycle did not reset
            }
        }
        // Cycle exhausted: start a fresh cycle
        return enabled.shuffled(random).take(SkillLibrary.REQUIRED_MATCH_SKILLS) to true
    }

    fun startManualSelection(slots: List<SkillSlot>): ManualSelectionState {
        val enabled = slots.filter { !it.isReserved && it.enabled }
        require(enabled.size >= SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Se necesitan al menos 16 habilidades habilitadas."
        }
        return ManualSelectionState(pool = enabled)
    }

    fun decide(state: ManualSelectionState, accept: Boolean): ManualSelectionState {
        val current = state.currentSkill ?: return state
        if (state.isComplete) return state

        val nextAccepted = if (accept) state.acceptedSlots + current.slotNumber else state.acceptedSlots
        val nextRejected = if (!accept) state.rejectedSlots + current.slotNumber else state.rejectedSlots
        val nextIdx = state.currentIndex + 1

        // Rule: If remaining slots needed == remaining cards to review, auto-include ALL remaining!
        val needed = SkillLibrary.REQUIRED_MATCH_SKILLS - nextAccepted.size
        val remainingCards = state.pool.drop(nextIdx)
        return if (needed > 0 && needed == remainingCards.size) {
            val autoIds = remainingCards.map { it.slotNumber }
            state.copy(
                acceptedSlots = nextAccepted + autoIds,
                rejectedSlots = nextRejected,
                currentIndex = state.pool.size,
                history = state.history + Decision(current.slotNumber, accept, autoIds)
            )
        } else {
            state.copy(
                acceptedSlots = nextAccepted,
                rejectedSlots = nextRejected,
                currentIndex = nextIdx,
                history = state.history + Decision(current.slotNumber, accept)
            )
        }
    }

    fun undo(state: ManualSelectionState): ManualSelectionState {
        val last = state.history.lastOrNull() ?: return state
        val withoutAuto = state.acceptedSlots.filterNot { it in last.autoIncluded }
        val prevAccepted = if (last.accepted) withoutAuto.dropLast(1) else withoutAuto
        val prevRejected = if (!last.accepted) state.rejectedSlots.dropLast(1) else state.rejectedSlots
        return state.copy(
            acceptedSlots = prevAccepted,
            rejectedSlots = prevRejected,
            currentIndex = (state.currentIndex - 1).coerceAtLeast(0),
            history = state.history.dropLast(1)
        )
    }

    fun signatureOf(slots: List<Int>): String = slots.sorted().joinToString("-")
}
