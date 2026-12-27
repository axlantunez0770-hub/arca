package com.example.arcana.engine

import com.example.arcana.data.HistoryEntry
import com.example.arcana.data.HistoryEventKind

enum class HistoryFilter(val label: String) {
    ALL("Todo"),
    SKILLS("Habilidades"),
    PENALTIES("Castigos"),
    STATES("Estados"),
    CARDS("Cartas")
}

data class StructuredHistoryItem(
    val id: String,
    val turnNumber: Int,
    val kind: HistoryEventKind,
    val actorName: String,
    val targetText: String,
    val actionSummary: String,
    val resultText: String,
    val consequenceText: String,
    val repeatCount: Int = 1
)

/**
 * Convierte entradas de historial (nuevas estructuradas o heredadas) en una línea
 * cronológica clara, breve y sin mensajes ambiguos como «efecto aplicado».
 */
object ArcanaHistoryFormatter {

    fun inferKind(entry: HistoryEntry): HistoryEventKind {
        entry.eventKind?.let { return it }
        val cat = entry.category.uppercase()
        val msg = entry.message.lowercase()
        return when {
            cat.contains("VICTORIA") || cat.contains("FIN") || msg.contains("ganó") || msg.contains("victoria") ->
                HistoryEventKind.VICTORY
            cat.contains("EXPIR") || msg.contains("expiró") || msg.contains("terminó") || msg.contains("liberado") || msg.contains("descongel") ->
                if (msg.contains("bajo cero") || msg.contains("congel") || msg.contains("liberado")) HistoryEventKind.UNFROZEN
                else HistoryEventKind.EFFECT_ENDED
            msg.contains("bajo cero") || msg.contains("congel") -> HistoryEventKind.FROZEN
            cat.contains("INTERCAMBIO") || msg.contains("rotación") || msg.contains("intercambi") || msg.contains("mezcla imperfecta") ->
                HistoryEventKind.SWAP
            cat.contains("DIRECCIÓN") || cat.contains("REVERSA") || msg.contains("dirección cambió") ->
                HistoryEventKind.DIRECTION_CHANGE
            cat.contains("SALTO") || msg.contains("pierde su turno") || msg.contains("turno perdido") ->
                HistoryEventKind.TURN_SKIPPED
            cat.contains("EPIDEMIA") || cat.contains("MALA FORTUNA") || cat.contains("CASTIGO") ||
                msg.contains("+2") || msg.contains("ruleta") || msg.contains("cadena") || msg.contains("castigo") ->
                HistoryEventKind.PENALTY
            cat.contains("DOMO") || cat.contains("EFECTO") || cat.contains("HABILIDAD") || cat.contains("REGLA") ->
                HistoryEventKind.SKILL_ACTIVATED
            cat.contains("JUGADA") -> HistoryEventKind.CARD_PLAYED
            cat.contains("ROBO") -> HistoryEventKind.DRAW
            else -> HistoryEventKind.SYSTEM
        }
    }

    fun format(
        history: List<HistoryEntry>,
        filter: HistoryFilter = HistoryFilter.ALL,
        newestFirst: Boolean = true
    ): List<StructuredHistoryItem> {
        val ordered = if (newestFirst) history.reversed() else history
        val rawItems = ordered.map { h ->
            val kind = inferKind(h)
            val targets = if (h.targetNames.isNotEmpty()) {
                h.targetNames.joinToString(", ")
            } else {
                ""
            }
            val cleanAction = shortenAmbiguousText(h.message, h.actorName, kind)
            StructuredHistoryItem(
                id = h.id,
                turnNumber = h.turnNumber,
                kind = kind,
                actorName = h.actorName.ifBlank { "Mesa" },
                targetText = targets,
                actionSummary = cleanAction,
                resultText = h.result,
                consequenceText = h.consequence
            )
        }

        val filtered = rawItems.filter { item ->
            when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.SKILLS -> item.kind in setOf(
                    HistoryEventKind.SKILL_ACTIVATED,
                    HistoryEventKind.SWAP
                )
                HistoryFilter.PENALTIES -> item.kind in setOf(
                    HistoryEventKind.PENALTY,
                    HistoryEventKind.TURN_SKIPPED
                )
                HistoryFilter.STATES -> item.kind in setOf(
                    HistoryEventKind.FROZEN,
                    HistoryEventKind.UNFROZEN,
                    HistoryEventKind.EFFECT_ENDED,
                    HistoryEventKind.DIRECTION_CHANGE,
                    HistoryEventKind.VICTORY
                )
                HistoryFilter.CARDS -> item.kind in setOf(
                    HistoryEventKind.CARD_PLAYED,
                    HistoryEventKind.DRAW
                )
            }
        }

        // Collapse consecutive identical noise rows cleanly while keeping full count visible.
        val grouped = mutableListOf<StructuredHistoryItem>()
        for (item in filtered) {
            val prev = grouped.lastOrNull()
            if (prev != null &&
                prev.turnNumber == item.turnNumber &&
                prev.kind == item.kind &&
                prev.actorName == item.actorName &&
                prev.actionSummary == item.actionSummary &&
                prev.targetText == item.targetText
            ) {
                grouped[grouped.lastIndex] = prev.copy(repeatCount = prev.repeatCount + 1)
            } else {
                grouped += item
            }
        }
        return grouped
    }

    private fun shortenAmbiguousText(raw: String, actorName: String, kind: HistoryEventKind): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.equals("efecto aplicado", ignoreCase = true) ||
            trimmed.equals("efecto aplicado.", ignoreCase = true)
        ) {
            return when (kind) {
                HistoryEventKind.SKILL_ACTIVATED -> "${actorName.ifBlank { "Jugador" }} activó una habilidad."
                HistoryEventKind.PENALTY -> "Castigo aplicado sobre ${actorName.ifBlank { "un participante" }}."
                else -> "Acción resuelta por ${actorName.ifBlank { "la mesa" }}."
            }
        }
        return trimmed
    }
}
