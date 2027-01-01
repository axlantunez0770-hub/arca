package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.SkillPresentationBuilder
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaMentiraChainsAndDivideTest {

    private fun card(id: String, color: CardColor, num: Int = 5) =
        ArcanaCard(id, CardKind.NUMERIC, color, num)

    private fun baseState(): EnCasaGameState {
        val p1 = Player(
            id = "p1",
            name = "Retador",
            type = PlayerType.HUMAN,
            hand = listOf(card("a1", CardColor.ROJO, 1), card("a2", CardColor.AZUL, 2), card("a3", CardColor.VERDE, 3), card("a4", CardColor.AMARILLO, 4))
        )
        val p2 = Player(
            id = "p2",
            name = "Rival",
            type = PlayerType.BOT,
            hand = listOf(
                card("b_green", CardColor.VERDE, 4),
                card("b_red", CardColor.ROJO, 7),
                card("b_yellow", CardColor.AMARILLO, 9),
                card("b_blue", CardColor.AZUL, 2)
            )
        )
        val drawPile = (1..20).map { card("d_$it", CardColor.PLAYABLE_COLORS[it % 4], (it % 9) + 1) }
        return EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = drawPile,
            discardPile = listOf(card("top", CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )
    }

    @Test
    fun ultimaMentiraBinaryClaimNoOtherColorDoesNotLeakColorOrMisjudgeTruth() {
        var state = baseState()
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(1))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "b_green")

        // Target truthfully answers «No, saqué otra» (card is green, requested was red)
        val afterClaim = ArcanaGameEngine.submitMentiraClaim(state, claimedHas = false)
        val proc = afterClaim.pendingProcedure!!
        assertNull("Binary negative claim must not invent a specific color", proc.claimedColor)
        assertEquals(false, proc.claimedHasColor)
        assertTrue(proc.statusMessage.contains("No, saqué otra"))
        assertFalse(proc.statusMessage.contains("Azul", ignoreCase = true))
        assertFalse(proc.statusMessage.contains("Verde", ignoreCase = true))
        assertFalse(proc.statusMessage.contains("Amarillo", ignoreCase = true))

        // Activator wrongly accuses target of lying -> activator draws +2 penalty
        val resolved = ArcanaGameEngine.resolveLaUltimaMentira(afterClaim, activatorBelievesTruth = false)
        assertEquals(6, resolved.players.first { it.id == "p1" }.hand.size)
        assertEquals(4, resolved.players.first { it.id == "p2" }.hand.size)
        assertTrue(resolved.pendingProcedure!!.revealSummary.contains("No, saqué otra"))
    }

    @Test
    fun ultimaMentiraBinaryClaimLyingRedIsCaughtAccurately() {
        var state = baseState()
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(2))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "b_red")

        // Target lies: says «No, saqué otra» despite picking red
        val afterClaim = ArcanaGameEngine.submitMentiraClaim(state, claimedHas = false)
        val resolved = ArcanaGameEngine.resolveLaUltimaMentira(afterClaim, activatorBelievesTruth = false)

        // Activator catches the lie -> rival draws +10 penalty
        assertEquals(4, resolved.players.first { it.id == "p1" }.hand.size)
        assertEquals(14, resolved.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun ultimaMentiraBinaryClaimPositiveTruthSetsMatchingClaim() {
        var state = baseState()
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.ROJO, Random(3))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, "b_red")

        val afterClaim = ArcanaGameEngine.submitMentiraClaim(state, claimedHas = true)
        assertTrue(afterClaim.pendingProcedure!!.statusMessage.contains("Sí, saqué la que me pediste"))

        val resolved = ArcanaGameEngine.resolveLaUltimaMentira(afterClaim, activatorBelievesTruth = true)
        assertEquals(4, resolved.players.first { it.id == "p1" }.hand.size)
        assertEquals(14, resolved.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun divideYVencerasEmitsSharedDustArenaEventAfterCompletion() {
        val state = baseState()
        val withProc = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.DIVIDE_Y_VENCERAS)
        val after = ArcanaGameEngine.resolveDivideYVenceras(withProc, listOf("a1", "a2"))

        assertNull(after.pendingProcedure)
        assertEquals(GamePhase.PLAYING, after.phase)
        val event = SkillPresentationBuilder.buildSharedEvent(
            prev = withProc,
            next = after,
            eventId = 99L,
            nowMs = 1000L
        )
        assertNotNull("Divide y Vencerás should emit a shared Dust Arena event", event)
        assertEquals(SkillId.DIVIDE_Y_VENCERAS, event!!.skillId)
        assertEquals(2, event.amount)
        assertEquals("p1", event.activatorId)
    }

    @Test
    fun cadenasPerpetuasLinksLockedCardsToRealCasterAndVictimSeats() {
        val state = baseState()
        val withProc = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.CADENAS_PERPETUAS)
        val after = ArcanaGameEngine.selectCadenasTarget(withProc, "p2", Random(7))

        assertNull(after.pendingProcedure)
        assertEquals(3, after.lockedCards.size)
        assertTrue(after.lockedCards.all { it.ownerPlayerId == "p2" })
        val effId = after.lockedCards.first().effectId
        val eff = after.activeEffects.firstOrNull { it.id == effId }
        assertNotNull(eff)
        assertEquals("p1", eff!!.sourcePlayerId)
        assertEquals("p2", eff.targetPlayerId)
    }
}
