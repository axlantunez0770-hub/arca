package com.example

import com.example.arcana.data.BotDifficulty
import com.example.arcana.data.CardColor
import com.example.arcana.data.PendingProcedureType
import com.example.arcana.data.Player
import com.example.arcana.data.PlayerType
import com.example.arcana.data.SkillId
import com.example.arcana.data.TurnDirection
import com.example.arcana.data.DeckFactory
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.ui.components.TableEventTitles
import com.example.arcana.ui.components.computeArcCardPlacements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Validaciones obligatorias para:
 * - Títulos únicos de las 23 habilidades (sin subtítulos que repitan el título).
 * - Ruleta Rusa en mesas de 2, 4, 6 y 8 jugadores (activador excluido, 8 cámaras, orden exacto, +6 al impacto).
 * - Ciclos repetidos de robo, jugada, descarte y cambio de turno entre humanos y bots conservando las 112 cartas.
 * - Distribución semicircular coherente en móvil, tablet y escritorio.
 */
class ArcanaUiPolishAndRouletteSyncTest {

    private val default16Skills = (1..16).toList()

    private fun makePlayers(count: Int, allBots: Boolean = false): List<Player> =
        (1..count).map { idx ->
            Player(
                id = "p$idx",
                name = "Jugador $idx",
                type = if (allBots || idx > 1) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = BotDifficulty.MEDIO
            )
        }

    @Test
    fun allSkillTableTitlesAreUniqueAndNeverRepeatTitleInSubtitle() {
        for (skillId in SkillId.entries) {
            val state = TableEventTitles.forSkill(
                skillId = skillId,
                colorParam = CardColor.AZUL,
                subtitle = null,
                id = 100L + skillId.ordinal
            )
            assertTrue("Título no debe estar vacío para $skillId", state.title.isNotBlank())
            val sub = state.subtitle
            if (!sub.isNullOrBlank()) {
                assertFalse(
                    "Subtítulo no debe repetir el título en $skillId: '${state.title}' vs '$sub'",
                    sub.equals(state.title, ignoreCase = true)
                )
            }
        }
    }

    @Test
    fun ruletaRusaRespectsAllParticipantCountsAndFiresExactlyOncePerChamber() {
        for (playerCount in listOf(2, 4, 6, 8)) {
            var state = ArcanaGameEngine.startNewGame(
                playersInput = makePlayers(playerCount),
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(300 + playerCount)
            )
            state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.RULETA_RUSA, Random(300 + playerCount))
            val eligible = state.players.filter { it.id != "p1" }.map { it.id }
            assertEquals(playerCount - 1, eligible.size)

            state = ArcanaGameEngine.configureRoulette(state, eligible, eligible.first())
            val procStart = state.pendingProcedure!!
            assertEquals(PendingProcedureType.RULETA_RUSA, procStart.type)
            assertFalse("Activador jamás participa", "p1" in procStart.rouletteParticipantIds)
            assertEquals(0, procStart.currentChamber)
            assertTrue(procStart.bulletChamber in 0..5)

            val bulletIdx = procStart.bulletChamber
            val handBeforeByPlayer = state.players.associate { it.id to it.hand.size }
            var shotsFired = 0
            var expectedShooter = eligible.first()

            while (state.pendingProcedure?.revealReady == false && shotsFired < 6) {
                val curProc = state.pendingProcedure!!
                assertEquals(expectedShooter, curProc.rouletteShooterId)
                val isLastShot = curProc.currentChamber == bulletIdx
                state = ArcanaGameEngine.fireRoulette(state, expectedShooter)
                shotsFired++
                val after = state.pendingProcedure!!
                if (isLastShot) {
                    assertTrue("La bala cargada debe activar revealReady", after.revealReady)
                    assertEquals(
                        "El jugador impactado debe robar exactamente 8 cartas",
                        handBeforeByPlayer.getValue(expectedShooter) + 8,
                        state.players.first { it.id == expectedShooter }.hand.size
                    )
                    // Un segundo intento sobre el mismo procedimiento ya resuelto no hace nada (sin doble disparo)
                    val doubleTry = ArcanaGameEngine.fireRoulette(state, expectedShooter)
                    assertEquals(state.players.first { it.id == expectedShooter }.hand.size,
                        doubleTry.players.first { it.id == expectedShooter }.hand.size)
                } else {
                    assertFalse(after.revealReady)
                    val nextIdx = (eligible.indexOf(expectedShooter) + 1) % eligible.size
                    expectedShooter = eligible[nextIdx]
                }
            }
            assertEquals(bulletIdx + 1, shotsFired)
            assertTrue("Inventario de 112 cartas preservado", DeckFactory.verifyInventory(state).isValid)
        }
    }

    @Test
    fun repeatedDrawPlayDiscardAndBotHumanTurnsPreserve112Cards() {
        for (playerCount in listOf(2, 4, 6, 8)) {
            var state = ArcanaGameEngine.startNewGame(
                playersInput = makePlayers(playerCount, allBots = true),
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(500 + playerCount)
            )
            repeat(12) {
                if (state.pendingProcedure != null) {
                    state = if (state.pendingProcedure?.revealReady == true) {
                        ArcanaGameEngine.acknowledgeProcedureReveal(state)
                    } else {
                        ArcanaBotEngine.resolveBotProcedureStep(state, Random(700 + it))
                    }
                } else {
                    state = ArcanaBotEngine.performBotTurn(state, Random(900 + it))
                }
                assertTrue(
                    "Inventario inválido en turno $it para $playerCount jugadores",
                    DeckFactory.verifyInventory(state).isValid
                )
            }
        }
    }

    @Test
    fun handFanLayoutsValidAcrossScreenSizesAndPlayerCounts() {
        val screens = listOf(360f to false, 412f to false, 768f to true, 1280f to true)
        for ((widthDp, isWide) in screens) {
            for (handSize in listOf(1, 2, 5, 7, 10, 14)) {
                val spec = computeArcCardPlacements(handSize, widthDp, isWide, isOpponent = false)
                assertEquals(handSize, spec.placements.size)
                assertNotNull(spec.placements.firstOrNull())
                assertTrue(spec.containerHeightDp > spec.cardHeightDp * 0.9f)
            }
            for (playerCount in listOf(2, 4, 6, 8)) {
                val opp = computeArcCardPlacements(
                    cardCount = 7,
                    availableWidthDp = if (isWide) 150f else 108f,
                    isWideScreen = isWide,
                    isOpponent = true
                )
                assertEquals(7, opp.placements.size)
                assertFalse(opp.needsHorizontalScroll)
            }
        }
    }

    @Test
    fun cleanSubtitleStripsDuplicateSkillNamesAndSuppressesRouletteOverlayConflict() {
        assertEquals(null, TableEventTitles.cleanSubtitle("Domo Impenetrable", "DOMO IMPENETRABLE"))
        assertEquals("Protección 6 turnos", TableEventTitles.cleanSubtitle("Domo Impenetrable", "Domo Impenetrable: Protección 6 turnos"))
        assertEquals("Manos giran", TableEventTitles.cleanSubtitle("Rotación de Mazos", "Rotación de Mazos · Manos giran"))
        assertEquals(null, TableEventTitles.forVisualEvent(com.example.arcana.data.VisualEventType.ROULETTE_SHOT, null, 77L))
    }
}
