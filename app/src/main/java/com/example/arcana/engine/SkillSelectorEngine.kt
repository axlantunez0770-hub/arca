package com.example.arcana.engine

import com.example.arcana.data.SkillLibrary
import com.example.arcana.data.SkillSlot
import kotlin.random.Random

/**
 * Selector de las 16 habilidades con:
 * - Aleatorización sin repetición dentro del ciclo de combinaciones.
 * - Validación estricta (>= 16 habilitadas, nunca más de 16 ni duplicados).
 * - Selección manual por tarjetas con pila de Deshacer exacta, retirada y autocompletado.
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

    data class Decision(
        val slotNumber: Int,
        val accepted: Boolean,
        val autoIncluded: List<Int> = emptyList(),
        val previousIndex: Int = 0
    )

    fun canRandomize(slots: List<SkillSlot>): Boolean =
        slots.count { !it.isReserved && it.enabled } >= SkillLibrary.REQUIRED_MATCH_SKILLS

    /**
     * Calcula la selección de exactamente 16 habilidades ANTES de iniciar la ceremonia.
     * Evita duplicados y repetición de combinaciones previas dentro del ciclo disponible.
     */
    fun drawRandom16(
        slots: List<SkillSlot>,
        previousSignatures: Set<String>,
        random: Random = Random.Default
    ): Pair<List<Int>, Boolean> {
        val enabled = slots.filter { !it.isReserved && it.enabled }.map { it.slotNumber }.distinct()
        require(enabled.size >= SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Se necesitan al menos 16 habilidades habilitadas para sortear (actualmente ${enabled.size})."
        }

        repeat(40) {
            val picked = enabled.shuffled(random).take(SkillLibrary.REQUIRED_MATCH_SKILLS)
            val sig = picked.sorted().joinToString("-")
            if (sig !in previousSignatures) {
                return picked to false
            }
        }
        return enabled.shuffled(random).take(SkillLibrary.REQUIRED_MATCH_SKILLS) to true
    }

    fun startManualSelection(slots: List<SkillSlot>): ManualSelectionState {
        val enabled = slots.filter { !it.isReserved && it.enabled }.distinctBy { it.slotNumber }
        require(enabled.size >= SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Se necesitan al menos 16 habilidades habilitadas."
        }
        return ManualSelectionState(pool = enabled)
    }

    fun decide(state: ManualSelectionState, accept: Boolean): ManualSelectionState {
        val current = state.currentSkill ?: return state
        if (state.isComplete) return state

        val nextAccepted = if (accept && current.slotNumber !in state.acceptedSlots) {
            state.acceptedSlots + current.slotNumber
        } else state.acceptedSlots
        val nextRejected = if (!accept && current.slotNumber !in state.rejectedSlots) {
            state.rejectedSlots + current.slotNumber
        } else state.rejectedSlots
        val nextIdx = state.currentIndex + 1

        // Si las plazas faltantes coinciden con las tarjetas restantes, se incluyen automáticamente.
        val needed = SkillLibrary.REQUIRED_MATCH_SKILLS - nextAccepted.size
        val remainingCards = state.pool.drop(nextIdx).filter { it.slotNumber !in nextAccepted }
        return if (needed > 0 && needed == remainingCards.size) {
            val autoIds = remainingCards.map { it.slotNumber }
            state.copy(
                acceptedSlots = (nextAccepted + autoIds).distinct().take(SkillLibrary.REQUIRED_MATCH_SKILLS),
                rejectedSlots = nextRejected,
                currentIndex = state.pool.size,
                history = state.history + Decision(current.slotNumber, accept, autoIds, state.currentIndex)
            )
        } else {
            state.copy(
                acceptedSlots = nextAccepted.distinct().take(SkillLibrary.REQUIRED_MATCH_SKILLS),
                rejectedSlots = nextRejected,
                currentIndex = nextIdx,
                history = state.history + Decision(current.slotNumber, accept, previousIndex = state.currentIndex)
            )
        }
    }

    /**
     * Completa únicamente los espacios restantes hasta llegar a 16, conservando intactas
     * todas las elecciones manuales previas y sin duplicados.
     */
    fun autocomplete(
        state: ManualSelectionState,
        random: Random = Random.Default
    ): ManualSelectionState {
        val needed = state.remainingSlotsNeeded
        if (needed <= 0) return state
        val alreadyChosen = state.acceptedSlots.toSet()
        val unreviewed = state.pool
            .drop(state.currentIndex)
            .map { it.slotNumber }
            .filter { it !in alreadyChosen }
        val rejectedBackup = state.rejectedSlots.filter { it !in alreadyChosen }
        val candidatePool = (unreviewed + rejectedBackup).distinct()
        val autoIds = candidatePool.shuffled(random).take(needed)
        if (autoIds.isEmpty()) return state
        return state.copy(
            acceptedSlots = (state.acceptedSlots + autoIds).distinct().take(SkillLibrary.REQUIRED_MATCH_SKILLS),
            rejectedSlots = state.rejectedSlots.filterNot { it in autoIds },
            currentIndex = state.pool.size,
            history = state.history + Decision(
                slotNumber = autoIds.first(),
                accepted = true,
                autoIncluded = autoIds,
                previousIndex = state.currentIndex
            )
        )
    }

    /**
     * Retira una habilidad previamente aceptada para poder sustituirla por otra.
     */
    fun removeAccepted(state: ManualSelectionState, slotNumber: Int): ManualSelectionState {
        if (slotNumber !in state.acceptedSlots) return state
        val idx = state.pool.indexOfFirst { it.slotNumber == slotNumber }.coerceAtLeast(0)
        return state.copy(
            acceptedSlots = state.acceptedSlots - slotNumber,
            rejectedSlots = state.rejectedSlots - slotNumber,
            currentIndex = minOf(state.currentIndex, idx)
        )
    }

    /**
     * Revierte únicamente la última acción (incluyendo autocompletado o inclusión automática).
     */
    fun undo(state: ManualSelectionState): ManualSelectionState {
        val last = state.history.lastOrNull() ?: return state
        val autoSet = last.autoIncluded.toSet()
        val withoutAuto = state.acceptedSlots.filterNot { it in autoSet }
        val prevAccepted = if (last.accepted && autoSet.isEmpty()) {
            withoutAuto.filterNot { it == last.slotNumber }
        } else {
            withoutAuto
        }
        val prevRejected = if (!last.accepted && autoSet.isEmpty()) {
            state.rejectedSlots.filterNot { it == last.slotNumber }
        } else {
            state.rejectedSlots
        }
        val restoredIndex = if (last.previousIndex in 0..state.pool.size) {
            last.previousIndex
        } else {
            state.pool.indexOfFirst { it.slotNumber == last.slotNumber }.coerceAtLeast(0)
        }
        return state.copy(
            acceptedSlots = prevAccepted,
            rejectedSlots = prevRejected,
            currentIndex = restoredIndex,
            history = state.history.dropLast(1)
        )
    }

    fun signatureOf(slots: List<Int>): String = slots.sorted().joinToString("-")
}
