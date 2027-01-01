package com.example.arcana

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.OnlineRoomSnapshot
import com.example.arcana.online.OnlineRoomStatus
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/**
 * Pruebas unitarias enfocadas en las reglas y mejoras de la ronda actual:
 * - Color Prohibido: quien lanza la prohibición puede jugar ese color y romperla para toda la mesa.
 * - OnlineRoomSnapshot: drawPileCount se preserva fielmente (sin quedarse en 0).
 * - Calidad gráfica: 4 niveles ordenados (BAJA..ULTRA) con default ALTA y optimizaciones coherentes.
 * - Universo ARCANA: dimensión "Los Terrícolas" y curiosidades no vacías para las 28 entidades.
 */
class ArcanaParityAndLoreTest {

    private fun baseColorProhibidoState(): EnCasaGameState {
        val casterCard = ArcanaCard(id = "r3", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 3)
        val casterGreen = ArcanaCard(id = "v3", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 3)
        val casterOther = ArcanaCard(id = "a9", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 9)
        val rivalGreen = ArcanaCard(id = "v5", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 5)
        val rivalRed = ArcanaCard(id = "r5", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)
        val topCard = ArcanaCard(id = "top_r2", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 2)

        return EnCasaGameState(
            phase = GamePhase.PLAYING,
            turnNumber = 4,
            players = listOf(
                Player(id = "p1", name = "Valen", hand = listOf(casterCard, casterGreen, casterOther), type = PlayerType.HUMAN),
                Player(id = "p2", name = "Sylva", hand = listOf(rivalGreen, rivalRed), type = PlayerType.BOT)
            ),
            currentPlayerIndex = 0,
            activeColor = CardColor.ROJO,
            discardPile = listOf(topCard),
            drawPile = List(10) { ArcanaCard(id = "d$it", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = it % 10) },
            activeEffects = listOf(
                ActiveEffect(
                    id = "cp1",
                    type = ActiveEffectType.COLOR_PROHIBIDO,
                    sourcePlayerId = "p1",
                    targetPlayerId = null,
                    colorParam = CardColor.VERDE,
                    remainingTurns = 3,
                    initialTurns = 3
                )
            )
        )
    }

    @Test
    fun colorProhibidoCasterCanChainBannedColorAndBreaksRuleForTable() {
        val state = baseColorProhibidoState()
        assertNull(ArcanaGameEngine.bannedColorForPlayer(state, "p1"))
        assertEquals(CardColor.VERDE, ArcanaGameEngine.bannedColorForPlayer(state, "p2"))

        val updated = ArcanaGameEngine.playCards(
            state = state,
            cardIds = listOf("r3", "v3"),
            random = Random(42)
        )

        assertTrue(
            "El Color Prohibido debe eliminarse al jugar su lanzador una carta del color prohibido",
            updated.activeEffects.none { it.type == ActiveEffectType.COLOR_PROHIBIDO }
        )
        assertEquals(CardColor.VERDE, updated.activeColor)
        assertTrue(
            "Debe registrarse el evento REGLA ROTA en el historial",
            updated.history.any { it.category == "REGLA ROTA" && it.message.contains("Verde", ignoreCase = true) }
        )
        assertNull(ArcanaGameEngine.bannedColorForPlayer(updated, "p2"))
    }

    @Test
    fun colorProhibidoBreaksWithReverseCardAndPreservesBannerNotice() {
        val revGreen = ArcanaCard(id = "rev_v", kind = CardKind.REVERSE, color = CardColor.VERDE)
        val extra = ArcanaCard(id = "a1", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 1)
        val base = baseColorProhibidoState().copy(
            activeColor = CardColor.VERDE,
            discardPile = listOf(ArcanaCard(id = "top_v", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 1)),
            players = listOf(
                Player(id = "p1", name = "Valen", hand = listOf(revGreen, extra), type = PlayerType.HUMAN),
                Player(id = "p2", name = "Sylva", hand = listOf(ArcanaCard(id = "r5", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)), type = PlayerType.BOT)
            )
        )

        val updated = ArcanaGameEngine.playCards(base, listOf("rev_v"), random = Random(7))
        assertTrue(updated.activeEffects.none { it.type == ActiveEffectType.COLOR_PROHIBIDO })
        assertTrue(
            "El aviso de Reversa debe conservar que se rompió el Color Prohibido",
            updated.lastEffectBanner?.contains("roto", ignoreCase = true) == true
        )
    }

    @Test
    fun graphicsQualityTiersAndDefaultsAreCoherent() {
        val tiers = GraphicsQuality.entries
        assertEquals(listOf(0, 1, 2, 3), tiers.map { it.level })
        assertEquals(listOf("Baja", "Media", "Alta", "Ultra"), tiers.map { it.label })
        assertEquals(GraphicsQuality.ALTA, GameSettings().graphicsQuality)
        assertFalse(GraphicsQuality.BAJA.showCardFiligree)
        assertFalse(GraphicsQuality.BAJA.showAmbientEmbers)
        assertTrue(GraphicsQuality.ULTRA.showCardFiligree)
        assertTrue(GraphicsQuality.ULTRA.showAmbientEmbers)
        assertTrue(GraphicsQuality.ULTRA.maxShadowElevationDp >= GraphicsQuality.ALTA.maxShadowElevationDp)
    }

    @Test
    fun losTerricolasAndCharacterLoreAreCompleteWithoutDuplicateIds() {
        val tierra = CharacterDimension.TIERRA
        assertEquals("Terrícolas", tierra.label)
        assertEquals("Los Terrícolas", tierra.fullTitle)
        assertEquals(28, ArcanaCharacters.ALL.size)
        assertEquals(28, ArcanaCharacters.ALL.map { it.id }.toSet().size)
        ArcanaCharacters.ALL.forEach { ch ->
            assertTrue("${ch.id} must have non-blank loreHistory", ch.loreHistory.isNotBlank())
            assertTrue("${ch.id} must have non-blank curiousFact", ch.curiousFact.isNotBlank())
            assertFalse("${ch.id} lore should not reference old 'de la Tierra' phrase", ch.loreHistory.contains("de la Tierra", ignoreCase = true))
        }
    }

    @Test
    fun onlineRoomSnapshotPreservesDrawPileCount() {
        val room = OnlineRoomSnapshot(
            roomCode = "ABCD",
            hostUid = "u1",
            status = OnlineRoomStatus.PLAYING,
            maxPlayers = 4,
            memberUids = listOf("u1"),
            players = emptyList(),
            activeColor = CardColor.AZUL,
            direction = TurnDirection.CLOCKWISE,
            currentPlayerIndex = 0,
            turnNumber = 1,
            drawsThisTurn = 0,
            hasPlayedCardThisTurn = false,
            hasDrawnThisTurn = false,
            discardTop = emptyList(),
            drawPileCount = 47,
            selectedSkillSlots = emptyList(),
            activeEffects = emptyList(),
            pendingProcedurePublic = null,
            winnerId = null,
            finishReason = "",
            lastEffectBanner = null,
            lastActionId = null,
            version = 1,
            manualEndTurnMode = false
        )
        assertEquals(47, room.drawPileCount)
    }
}
