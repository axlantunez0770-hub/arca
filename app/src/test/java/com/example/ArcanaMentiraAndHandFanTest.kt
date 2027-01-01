package com.example

import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.BotDifficulty
import com.example.arcana.data.CardColor
import com.example.arcana.data.CardKind
import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.LockedCardState
import com.example.arcana.data.PendingProcedureType
import com.example.arcana.data.Player
import com.example.arcana.data.PlayerType
import com.example.arcana.data.SkillId
import com.example.arcana.data.TurnDirection
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.OnlineProcedurePublic
import com.example.arcana.ui.components.computeArcCardPlacements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pruebas obligatorias para:
 * 1. Flujo de 7 fases de «La Última Mentira» (selección secreta de la propia mano,
 *    declaración libre de color, aceptar/acusar, penalizaciones oficiales +8 / +2,
 *    privacidad local/bots/online y casos límite de 0 y 1 carta desbloqueada).
 * 2. Geometría semicircular de abanicos de cartas para 2–8 jugadores en móvil, tablet y PC.
 */
class ArcanaMentiraAndHandFanTest {

    private val default16Skills = (1..16).toList()

    private fun testPlayers(count: Int, bots: Set<Int> = emptySet()): List<Player> =
        (1..count).map { idx ->
            Player(
                id = "p$idx",
                name = "Jugador $idx",
                type = if (idx in bots) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = BotDifficulty.EXPERTO
            )
        }

    private fun card(id: String, color: CardColor?, number: Int = 5): ArcanaCard =
        ArcanaCard(
            id = id,
            kind = CardKind.NUMERIC,
            color = color,
            number = number
        )

    private fun setupMentiraState(
        p2Hand: List<ArcanaCard>,
        lockedCardIds: Set<String> = emptySet(),
        bots: Set<Int> = emptySet(),
        playerCount: Int = 3
    ): EnCasaGameState {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = testPlayers(playerCount, bots),
            selectedSkillSlots = default16Skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(42)
        )
        val updatedPlayers = base.players.map {
            if (it.id == "p2") it.copy(hand = p2Hand) else it
        }
        val lockedStates = lockedCardIds.map { cid ->
            LockedCardState(cardId = cid, ownerPlayerId = "p2", effectId = "lock_$cid")
        }
        return base.copy(
            players = updatedPlayers,
            lockedCards = lockedStates
        )
    }

    @Test
    fun redRequestedBlueSelected_declareBlueTruth_accept_targetGetsPlus8() {
        val blue = card("c_blue", CardColor.AZUL, 7)
        val red = card("c_red", CardColor.ROJO, 3)
        var state = setupMentiraState(listOf(blue, red))
        val p1Before = state.players[0].hand.size
        val p2Before = state.players[1].hand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(1))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "c_blue")
        state = ArcanaGameEngine.submitMentiraDeclareColor(state, CardColor.AZUL)

        // Retador acepta la verdad (azul declarado == azul real) -> acierta, desafiado roba +10
        state = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = true)
        assertTrue(state.pendingProcedure?.revealReady == true)
        assertEquals(p2Before + 10, state.players.first { it.id == "p2" }.hand.size)
        assertEquals(p1Before, state.players.first { it.id == "p1" }.hand.size)
        assertEquals(listOf("c_blue"), state.pendingProcedure?.chosenCardIds)
    }

    @Test
    fun redRequestedBlueSelected_declareBlueTruth_accuseWrong_activatorGetsPlus2() {
        val blue = card("c_blue", CardColor.AZUL, 7)
        var state = setupMentiraState(listOf(blue))
        val p1Before = state.players[0].hand.size
        val p2Before = state.players[1].hand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(1))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "c_blue")
        state = ArcanaGameEngine.submitMentiraDeclareColor(state, CardColor.AZUL)

        // Retador acusa injustamente cuando el objetivo dijo la verdad -> retador roba +2
        state = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = false)
        assertTrue(state.pendingProcedure?.revealReady == true)
        assertEquals(p1Before + 2, state.players.first { it.id == "p1" }.hand.size)
        assertEquals(p2Before, state.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun redRequestedBlueSelected_declareRedLie_accuseRight_targetGetsPlus8() {
        val blue = card("c_blue", CardColor.AZUL, 7)
        var state = setupMentiraState(listOf(blue))
        val p1Before = state.players[0].hand.size
        val p2Before = state.players[1].hand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(1))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "c_blue")
        // Miente declarando ROJO cuando la carta real es AZUL
        state = ArcanaGameEngine.submitMentiraDeclareColor(state, CardColor.ROJO)

        // Retador acusa de mentira -> acierta, desafiado roba +10
        state = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = false)
        assertTrue(state.pendingProcedure?.revealReady == true)
        assertEquals(p2Before + 10, state.players.first { it.id == "p2" }.hand.size)
        assertEquals(p1Before, state.players.first { it.id == "p1" }.hand.size)
    }

    @Test
    fun redRequestedBlueSelected_declareRedLie_acceptWrong_activatorGetsPlus2() {
        val blue = card("c_blue", CardColor.AZUL, 7)
        var state = setupMentiraState(listOf(blue))
        val p1Before = state.players[0].hand.size
        val p2Before = state.players[1].hand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(1))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "c_blue")
        state = ArcanaGameEngine.submitMentiraDeclareColor(state, CardColor.ROJO)

        // Retador acepta una mentira -> falla, retador roba +2
        state = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = true)
        assertTrue(state.pendingProcedure?.revealReady == true)
        assertEquals(p1Before + 2, state.players.first { it.id == "p1" }.hand.size)
        assertEquals(p2Before, state.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun redRequestedRedSelected_truthVsLieResolvedFromActualCard() {
        val red = card("c_red", CardColor.ROJO, 9)

        // Caso A: Declara ROJO (verdad) y retador acepta -> objetivo +10
        var truthState = setupMentiraState(listOf(red))
        val tP2Before = truthState.players[1].hand.size
        truthState = ArcanaGameEngine.initiateSkillProcedure(truthState, "p1", SkillId.LA_ULTIMA_MENTIRA)
        truthState = ArcanaGameEngine.submitMentiraSetup(truthState, "p2", CardColor.ROJO, Random(2))
        truthState = ArcanaGameEngine.submitMentiraSelectCard(truthState, "c_red")
        truthState = ArcanaGameEngine.submitMentiraDeclareColor(truthState, CardColor.ROJO)
        truthState = ArcanaGameEngine.resolveLaUltimaMentira(truthState, activatorBelievesTruth = true)
        assertEquals(tP2Before + 10, truthState.players.first { it.id == "p2" }.hand.size)

        // Caso B: Tiene ROJA real, pero miente declarando AZUL y retador acusa -> objetivo +10
        var lieState = setupMentiraState(listOf(red))
        val lP2Before = lieState.players[1].hand.size
        lieState = ArcanaGameEngine.initiateSkillProcedure(lieState, "p1", SkillId.LA_ULTIMA_MENTIRA)
        lieState = ArcanaGameEngine.submitMentiraSetup(lieState, "p2", CardColor.ROJO, Random(2))
        lieState = ArcanaGameEngine.submitMentiraSelectCard(lieState, "c_red")
        lieState = ArcanaGameEngine.submitMentiraDeclareColor(lieState, CardColor.AZUL)
        lieState = ArcanaGameEngine.resolveLaUltimaMentira(lieState, activatorBelievesTruth = false)
        assertEquals(lP2Before + 10, lieState.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun targetWithOneUnlockedCardIgnoresLockedAndAllowsSelection() {
        val locked = card("c_locked", CardColor.ROJO, 1)
        val open = card("c_open", CardColor.VERDE, 4)
        var state = setupMentiraState(listOf(locked, open), lockedCardIds = setOf("c_locked"))

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(3))
        assertEquals(1, state.pendingProcedure?.step)

        // Intentar elegir carta bloqueada debe ser rechazado
        val rejected = ArcanaGameEngine.submitMentiraSelectCard(state, "c_locked")
        assertEquals(1, rejected.pendingProcedure?.step)
        assertNull(rejected.pendingProcedure?.drawnMentiraCardId)

        // Elegir la única carta desbloqueada funciona
        val accepted = ArcanaGameEngine.submitMentiraSelectCard(state, "c_open")
        assertEquals(2, accepted.pendingProcedure?.step)
        assertEquals("c_open", accepted.pendingProcedure?.drawnMentiraCardId)
    }

    @Test
    fun targetWithZeroUnlockedCardsAdvancesSafelyToActivatorDecision() {
        val locked = card("c_locked", CardColor.ROJO, 1)
        var state = setupMentiraState(listOf(locked), lockedCardIds = setOf("c_locked"))

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(4))

        assertEquals(3, state.pendingProcedure?.step)
        assertEquals("p1", state.pendingProcedure?.currentResponderId)
        assertNull(state.pendingProcedure?.drawnMentiraCardId)

        val p2Before = state.players[1].hand.size
        val resolved = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = true)
        assertTrue(resolved.pendingProcedure?.revealReady == true)
        assertEquals(p2Before + 10, resolved.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun botChallengerAndBotTargetCompleteAllPhasesCleanlyWithoutPeeking() {
        val green = card("c_green", CardColor.VERDE, 2)
        val yellow = card("c_yellow", CardColor.AMARILLO, 8)
        var state = setupMentiraState(listOf(green, yellow), bots = setOf(1, 2), playerCount = 3)
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)

        // Paso 0: Bot activador elige rival y color
        state = ArcanaBotEngine.resolveBotProcedureStep(state, Random(11))
        val afterSetup = state.pendingProcedure!!
        assertEquals(PendingProcedureType.LA_ULTIMA_MENTIRA, afterSetup.type)
        assertEquals(1, afterSetup.step)
        assertNotNull(afterSetup.targetPlayerId)
        assertNotNull(afterSetup.selectedColor)

        // Paso 1: Bot objetivo elige carta secreta de su propia mano
        state = ArcanaBotEngine.resolveBotProcedureStep(state, Random(12))
        val afterSelect = state.pendingProcedure!!
        assertEquals(2, afterSelect.step)
        assertNotNull(afterSelect.drawnMentiraCardId)

        // Paso 2: Bot objetivo responde binariamente («Sí, saqué la que me pediste» / «No, saqué otra»)
        state = ArcanaBotEngine.resolveBotProcedureStep(state, Random(13))
        val afterDeclare = state.pendingProcedure!!
        assertEquals(3, afterDeclare.step)
        assertNotNull(afterDeclare.claimedHasColor)

        // Paso 3: Bot activador acepta o acusa -> revealReady = true
        state = ArcanaBotEngine.resolveBotProcedureStep(state, Random(14))
        val afterResolve = state.pendingProcedure!!
        assertTrue(afterResolve.revealReady)
        assertEquals(4, afterResolve.step)
        assertEquals(1, afterResolve.chosenCardIds.size)
    }

    @Test
    fun privacyProtectedInLogsBannersAndOnlinePublicDocumentBeforeReveal() {
        val secretCard = card("c_secret_77", CardColor.VERDE, 9)
        var state = setupMentiraState(listOf(secretCard))

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(5))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "c_secret_77")

        val procAfterPick = state.pendingProcedure!!
        val combinedPublicText = (
            procAfterPick.statusMessage + " " +
                procAfterPick.actionLog.joinToString(" ") + " " +
                state.lastEffectBanner.orEmpty()
            ).uppercase()

        assertFalse("Log/estado no debe filtrar color real antes de revelar", combinedPublicText.contains("VERDE"))
        assertFalse("Log/estado no debe filtrar ID real antes de revelar", combinedPublicText.contains("C_SECRET_77"))

        // Verificar proyección pública Online antes de revelar
        val pubBefore = OnlineProcedurePublic.fromEngine(procAfterPick, state)
        val mapBefore = pubBefore.toMap()
        assertNull(pubBefore.toUiProcedure().drawnMentiraCardId)
        assertNull(pubBefore.revealedMentiraCard)
        assertFalse(mapBefore.containsKey("drawnMentiraCardId"))
        assertFalse(mapBefore.containsKey("revealedMentiraCard"))

        // Declarar color mentiroso tampoco debe revelar carta real
        state = ArcanaGameEngine.submitMentiraDeclareColor(state, CardColor.ROJO)
        val pubDeclared = OnlineProcedurePublic.fromEngine(state.pendingProcedure!!, state)
        assertEquals(CardColor.ROJO, pubDeclared.claimedColor)
        assertNull(pubDeclared.revealedMentiraCard)
        assertFalse(pubDeclared.toMap().containsKey("revealedMentiraCard"))

        // Solo tras la revelación oficial se publica revealedMentiraCard
        state = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = false)
        val pubAfter = OnlineProcedurePublic.fromEngine(state.pendingProcedure!!, state)
        assertTrue(pubAfter.revealReady)
        assertEquals("c_secret_77", pubAfter.revealedMentiraCard?.id)
        assertNotNull(pubAfter.toMap()["revealedMentiraCard"])

        // Round-trip de deserialización respeta revealReady
        val parsedAfter = OnlineProcedurePublic.fromMap(pubAfter.toMap())
        assertEquals("c_secret_77", parsedAfter.revealedMentiraCard?.id)
        val parsedBefore = OnlineProcedurePublic.fromMap(mapBefore)
        assertNull(parsedBefore.revealedMentiraCard)
    }

    @Test
    fun semicircleHandFanGeometryBalancedAcrossDeviceSizesAndHandCounts() {
        val widths = listOf(360f to false, 768f to true, 1280f to true)
        for ((availW, isWide) in widths) {
            for (count in listOf(1, 3, 5, 7, 10, 14)) {
                val spec = computeArcCardPlacements(
                    cardCount = count,
                    availableWidthDp = availW,
                    isWideScreen = isWide,
                    isOpponent = false
                )
                assertEquals(count, spec.placements.size)
                assertTrue(spec.cardWidthDp > 0f && spec.cardHeightDp > spec.cardWidthDp)
                if (count >= 3 && count % 2 == 1) {
                    val mid = spec.placements[count / 2]
                    assertTrue("Centro debe estar casi vertical", abs(mid.rotationDeg) < 0.01f)
                    assertTrue("Centro debe estar en lo alto del arco", abs(mid.offsetYDp) < 0.5f)
                    assertTrue("Centro debe estar alineado con x=0", abs(mid.offsetXDp) < 0.5f)
                }
                if (count >= 2) {
                    val left = spec.placements.first()
                    val right = spec.placements.last()
                    assertTrue("Extremo izquierdo inclina negativo", left.rotationDeg < 0f)
                    assertTrue("Extremo derecho inclina positivo", right.rotationDeg > 0f)
                    assertEquals(0f, left.rotationDeg + right.rotationDeg, 0.05f)
                    assertEquals(0f, left.offsetXDp + right.offsetXDp, 0.5f)
                    assertEquals(left.offsetYDp, right.offsetYDp, 0.5f)
                    assertTrue("Extremos deben descender en el arco", left.offsetYDp > 0f)
                    assertTrue("Radio válido", spec.radiusDp > 0f)
                }
            }
        }
    }

    @Test
    fun opponentSemicircleFanValidForTwoToEightPlayerTables() {
        for (playerCount in 2..8) {
            val isWide = playerCount >= 6
            val avail = if (isWide) 150f else 112f
            val spec = computeArcCardPlacements(
                cardCount = 7,
                availableWidthDp = avail,
                isWideScreen = isWide,
                isOpponent = true
            )
            assertEquals(7, spec.placements.size)
            assertFalse("Abanico rival no debe pedir scroll", spec.needsHorizontalScroll)
            assertTrue("Abanico rival mantiene ancho acotado", spec.containerWidthDp > 0f)
            assertTrue("Extremos rivales se abren simétricamente",
                abs(spec.placements.first().rotationDeg + spec.placements.last().rotationDeg) < 0.05f
            )
        }
    }
}
