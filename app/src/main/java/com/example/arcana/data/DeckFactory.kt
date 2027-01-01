package com.example.arcana.data

/**
 * Fábrica e invariante de inventario para la baraja oficial de 112 cartas:
 * - 80 numéricas: 4 colores x (0..9 x 2)
 * - 16 acción: 8 Pierde Turno (2/color) + 8 Reversa (2/color)
 * - 16 especiales: correspondientes exactamente a las 16 habilidades confirmadas de la partida.
 */
object DeckFactory {
    const val TOTAL_DECK_SIZE = 112
    const val CARDS_PER_PLAYER = 7
    const val MAX_NORMAL_DRAW = 4
    const val MAX_DECK_RECYCLES = Int.MAX_VALUE

    data class InventoryReport(
        val totalCards: Int,
        val uniqueIds: Int,
        val duplicateIds: Int,
        val isValid: Boolean,
        val details: String
    )

    fun createDeck(selectedSkillSlots: List<Int>): List<ArcanaCard> {
        require(selectedSkillSlots.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Se requieren exactamente 16 habilidades confirmadas antes de crear la baraja."
        }
        require(selectedSkillSlots.distinct().size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Las 16 habilidades de la baraja deben ser distintas (sin duplicados)."
        }
        val cards = mutableListOf<ArcanaCard>()
        var seq = 1

        fun nextId(): String = "C${seq++.toString().padStart(3, '0')}"

        // 80 numéricas: 2 copias de 0..9 por cada uno de los 4 colores
        for (color in CardColor.PLAYABLE_COLORS) {
            for (number in 0..9) {
                repeat(2) {
                    cards.add(
                        ArcanaCard(
                            id = nextId(),
                            kind = CardKind.NUMERIC,
                            color = color,
                            number = number
                        )
                    )
                }
            }
        }

        // 16 de acción: 2 Pierde Turno + 2 Reversa por color
        for (color in CardColor.PLAYABLE_COLORS) {
            repeat(2) {
                cards.add(
                    ArcanaCard(
                        id = nextId(),
                        kind = CardKind.SKIP,
                        color = color
                    )
                )
            }
            repeat(2) {
                cards.add(
                    ArcanaCard(
                        id = nextId(),
                        kind = CardKind.REVERSE,
                        color = color
                    )
                )
            }
        }

        // 16 especiales: 1 por cada habilidad seleccionada en la partida (posiciones 1..16 del mazo)
        val slotsMap = SkillLibrary.officialSlots().associateBy { it.slotNumber }
        selectedSkillSlots.forEachIndexed { idx, slotNum ->
            val deckPos = idx + 1 // 1..16
            val slot = slotsMap[slotNum]
                ?: throw IllegalArgumentException("Habilidad inválida en posición $slotNum")
            val isColorProhibido = slot.skillId == SkillId.COLOR_PROHIBIDO
            val assignedColor = when {
                isColorProhibido -> CardColor.NEGRO // Siempre carta negra de +2 con cambio de color (excluye el prohibido)
                deckPos == 15 -> CardColor.AZUL
                deckPos == 16 -> CardColor.NEGRO
                deckPos % 2 == 1 -> CardColor.NEGRO // Impares (1,3,5,7,9,11,13): fondo negro con 4 colores al centro
                else -> slot.confirmedColor ?: when (deckPos) {
                    2 -> CardColor.ROJO
                    4 -> CardColor.VERDE
                    6 -> CardColor.ROJO
                    8 -> CardColor.NEGRO
                    10 -> CardColor.AMARILLO
                    12 -> CardColor.AZUL
                    14 -> CardColor.AMARILLO
                    else -> null
                }
            }
            cards.add(
                ArcanaCard(
                    id = nextId(),
                    kind = CardKind.SPECIAL,
                    color = assignedColor,
                    skillSlotNumber = slot.slotNumber,
                    skillName = slot.name,
                    hasColorChange = assignedColor == CardColor.NEGRO || slot.hasColorChange,
                    specialDeckIndex = deckPos
                )
            )
        }

        check(cards.size == TOTAL_DECK_SIZE) {
            "Error de inventario: la baraja generó ${cards.size} cartas en vez de $TOTAL_DECK_SIZE."
        }
        return cards
    }

    fun verifyInventory(state: EnCasaGameState): InventoryReport {
        val all = buildList {
            addAll(state.drawPile)
            addAll(state.discardPile)
            state.players.forEach { addAll(it.hand) }
            state.pendingProcedure?.let { proc ->
                // Check cards temporarily held inside pending procedures (e.g., Quien Da Mas)
                // We store chosenCardIds and keep them inside players' hands until resolution!
                if (proc.chosenCardIds.isEmpty()) Unit
            }
        }
        val unique = all.map { it.id }.toSet().size
        val duplicates = all.size - unique
        val numericCount = all.count { it.kind == CardKind.NUMERIC }
        val skipCount = all.count { it.kind == CardKind.SKIP }
        val reverseCount = all.count { it.kind == CardKind.REVERSE }
        val specialCount = all.count { it.kind == CardKind.SPECIAL }
        val kindsValid = numericCount == 80 && skipCount == 8 && reverseCount == 8 && specialCount == 16
        val valid = all.size == TOTAL_DECK_SIZE && duplicates == 0 && kindsValid
        val details = if (valid) {
            "112/112 intactas (${state.drawPile.size} mazo · ${state.discardPile.size} descarte · ${state.players.sumOf { it.hand.size }} manos)"
        } else {
            "ALERTA: ${all.size} cartas ($unique únicas, $duplicates duplicadas · N:$numericCount S:$skipCount R:$reverseCount E:$specialCount)"
        }
        return InventoryReport(
            totalCards = all.size,
            uniqueIds = unique,
            duplicateIds = duplicates,
            isValid = valid,
            details = details
        )
    }

    fun verifyDistribution(playerCount: Int): Pair<Int, Int> {
        val dealt = playerCount * CARDS_PER_PLAYER
        val remaining = TOTAL_DECK_SIZE - dealt
        return dealt to remaining
    }
}
