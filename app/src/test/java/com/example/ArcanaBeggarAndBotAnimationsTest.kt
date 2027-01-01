package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaBeggarAndBotAnimationsTest {

    private fun card(id: String, color: CardColor = CardColor.AZUL, num: Int = 3) =
        ArcanaCard(id, CardKind.NUMERIC, color, num)

    private fun cursedState(
        beggarHand: List<ArcanaCard>,
        donors: List<Player>,
        lockedCards: List<LockedCardState> = emptyList(),
        drawPile: List<ArcanaCard> = listOf(card("deck1", CardColor.VERDE, 7))
    ): EnCasaGameState {
        val beggar = Player(id = "beg", name = "Mendigo", type = PlayerType.HUMAN, hand = beggarHand)
        return EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(beggar) + donors,
            drawPile = drawPile,
            discardPile = listOf(card("top", CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            lockedCards = lockedCards,
            activeEffects = listOf(
                ActiveEffect(
                    id = "eff_beg",
                    type = ActiveEffectType.MALDICION_DEL_MENDIGO,
                    sourcePlayerId = donors.first().id,
                    targetPlayerId = "beg",
                    remainingTurns = 5,
                    initialTurns = 5
                )
            )
        )
    }

    @Test
    fun beggarAllowsMultiDonorStealsUpTo4AndNeverEmptiesDonor() {
        val d1 = Player(id = "d1", name = "Ana", hand = listOf(card("a1"), card("a2"), card("a3")))
        val d2 = Player(id = "d2", name = "Beto", hand = listOf(card("b1"), card("b2"), card("b3")))
        val d3 = Player(id = "d3", name = "Cora", hand = listOf(card("c1"))) // only 1 card -> ineligible
        val state0 = cursedState(beggarHand = listOf(card("m1", CardColor.AMARILLO, 2)), donors = listOf(d1, d2, d3))

        val eligibleIds = ArcanaGameEngine.beggarEligibleDonors(state0, "beg").map { it.id }
        assertEquals(listOf("d1", "d2"), eligibleIds)
        assertEquals(2, ArcanaGameEngine.maxBeggarStealFromDonor(state0, d1))
        assertEquals(0, ArcanaGameEngine.maxBeggarStealFromDonor(state0, d3))

        // Steal 1 from d1 -> cannot pass yet (1/4)
        val s1 = ArcanaGameEngine.beggarReceiveCards(state0, "d1", listOf("a1"))
        assertEquals(1, s1.drawsThisTurn)
        assertFalse(s1.beggarTransferPending)
        assertEquals(2, s1.players.first { it.id == "d1" }.hand.size)
        val tryPassEarly = ArcanaGameEngine.passOrEndTurn(s1)
        assertEquals(0, tryPassEarly.currentPlayerIndex) // blocked until 4/4!

        // Attempt to steal ALL 3 from d2 -> capped so d2 keeps >= 1 card (takes 2 -> 3/4)
        val s2 = ArcanaGameEngine.beggarReceiveCards(s1, "d2", listOf("b1", "b2", "b3"))
        assertEquals(3, s2.drawsThisTurn)
        assertEquals(1, s2.players.first { it.id == "d2" }.hand.size)
        assertEquals(4, s2.players.first { it.id == "beg" }.hand.size)

        // Steal 1 more from d1 (leaving d1 with 1 card) -> reaches 4/4, now CAN pass!
        val s3 = ArcanaGameEngine.beggarReceiveCards(s2, "d1", listOf("a2", "a3"))
        assertEquals(4, s3.drawsThisTurn)
        assertEquals(1, s3.players.first { it.id == "d1" }.hand.size)
        assertEquals(5, s3.players.first { it.id == "beg" }.hand.size)
        assertTrue(s3.canEndTurn)
        val passed = ArcanaGameEngine.passOrEndTurn(s3)
        assertNotEquals(0, passed.currentPlayerIndex)
    }

    @Test
    fun beggarRespectsLockedCardsAndZeroSoftlockWhenAllDonorsStuck() {
        val d1 = Player(id = "d1", name = "Ana", hand = listOf(card("a1"), card("a2")))
        val locked = listOf(LockedCardState("a1", "d1", "lock1"), LockedCardState("a2", "d1", "lock1"))
        val state = cursedState(
            beggarHand = listOf(card("m1", CardColor.AMARILLO, 2)),
            donors = listOf(d1),
            lockedCards = locked,
            drawPile = emptyList()
        )
        assertTrue(ArcanaGameEngine.beggarEligibleDonors(state, "beg").isEmpty())
        assertFalse(ArcanaGameEngine.beggarCanStillAct(state, "beg"))
        val passed = ArcanaGameEngine.passOrEndTurn(state)
        assertNotEquals(0, passed.currentPlayerIndex)
    }

    @Test
    fun botUnderBeggarCurseEmitsMultiDonorReceiveStepsWithDonorMetadata() {
        val bot = Player(
            id = "bot",
            name = "Bot Mendigo",
            type = PlayerType.BOT,
            difficulty = BotDifficulty.EXPERTO,
            hand = listOf(card("m1", CardColor.AMARILLO, 2))
        )
        val d1 = Player(id = "d1", name = "Ana", hand = listOf(card("a1", CardColor.VERDE, 9), card("a2", CardColor.AZUL, 8), card("a3", CardColor.VERDE, 7)))
        val d2 = Player(id = "d2", name = "Beto", hand = listOf(card("b1", CardColor.AZUL, 6), card("b2", CardColor.VERDE, 4), card("b3", CardColor.AZUL, 1)))
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(bot, d1, d2),
            drawPile = listOf(card("deck1", CardColor.VERDE, 2)),
            discardPile = listOf(card("top", CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            activeEffects = listOf(
                ActiveEffect("eff_b", ActiveEffectType.MALDICION_DEL_MENDIGO, "d1", "bot", remainingTurns = 4, initialTurns = 4)
            )
        )
        val steps = ArcanaBotEngine.performBotTurnSteps(state, Random(42))
        val stealSteps = steps.filter { it.kind == ArcanaBotEngine.BotStepKind.BEGGAR_RECEIVE }
        assertTrue("Bot debe emitir pasos BEGGAR_RECEIVE", stealSteps.isNotEmpty())
        stealSteps.forEach { st ->
            assertNotNull("Cada robo debe registrar donorId real para la animación", st.donorId)
            assertTrue("Cantidad robada debe ser >= 1", st.amount >= 1)
            val d1Size = st.state.players.first { it.id == "d1" }.hand.size
            val d2Size = st.state.players.first { it.id == "d2" }.hand.size
            assertTrue("Donante d1 nunca debe quedar en 0 cartas", d1Size >= 1)
            assertTrue("Donante d2 nunca debe quedar en 0 cartas", d2Size >= 1)
        }
        assertTrue("Total robado <= 4", stealSteps.sumOf { it.amount } <= DeckFactory.MAX_NORMAL_DRAW)
    }

    @Test
    fun botOjoDeSenuCompletesTwoStepProcedureWithDetectableSwap() {
        val bot = Player(id = "bot", name = "Bot", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = listOf(card("b1", CardColor.AZUL, 9), card("b2", CardColor.VERDE, 8)))
        val human = Player(id = "h1", name = "Hum", type = PlayerType.HUMAN, hand = listOf(card("h1", CardColor.ROJO, 2), card("h2", CardColor.AMARILLO, 4)))
        val s0 = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = listOf(bot, human),
            discardPile = listOf(card("top", CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            pendingProcedure = PendingProcedure(
                id = "ojo_proc",
                type = PendingProcedureType.OJO_DE_SENU,
                skillSlotNumber = SkillId.OJO_DE_SENU.slotNumber,
                skillName = "Ojo de Senu",
                activatorPlayerId = "bot",
                currentResponderId = "bot",
                step = 0
            )
        )
        val s1 = ArcanaBotEngine.resolveBotProcedureStep(s0, Random(7))
        assertEquals(1, s1.pendingProcedure?.step)
        assertEquals("h1", s1.pendingProcedure?.targetPlayerId)

        val s2 = ArcanaBotEngine.resolveBotProcedureStep(s1, Random(7))
        assertNull("El procedimiento debe finalizar tras el intercambio", s2.pendingProcedure)
        val beforeIds = s1.players.first { it.id == "bot" }.hand.map { it.id }.toSet()
        val gainedCount = s2.players.first { it.id == "bot" }.hand.count { it.id !in beforeIds }
        assertEquals("El intercambio debe ser detectable para lanzar OjoDeSenuExchangeOverlay", 1, gainedCount)
    }

    @Test
    fun colorProhibidoCasterCanPlayAndChainForbiddenColorWhileRivalsAreBlocked() {
        val red3 = card("r3", CardColor.ROJO, 3)
        val green3 = card("g3", CardColor.VERDE, 3)
        val blue7 = card("b7", CardColor.AZUL, 7)
        val caster = Player(id = "p1", name = "Lanzador", type = PlayerType.HUMAN, hand = listOf(red3, green3, blue7))
        val rival = Player(id = "p2", name = "Rival", type = PlayerType.HUMAN, hand = listOf(card("rr3", CardColor.ROJO, 3), card("rg3", CardColor.VERDE, 3), card("rb7", CardColor.AZUL, 7)))

        val baseState = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(caster, rival),
            discardPile = listOf(card("top", CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            activeEffects = listOf(
                ActiveEffect(
                    id = "cp_green",
                    type = ActiveEffectType.COLOR_PROHIBIDO,
                    sourcePlayerId = "p1",
                    colorParam = CardColor.VERDE,
                    remainingTurns = 8,
                    initialTurns = 10
                )
            )
        )

        // Caster is exempt: bannedColorForPlayer returns null for p1, VERDE for p2
        assertNull(ArcanaGameEngine.bannedColorForPlayer(baseState, "p1"))
        assertEquals(CardColor.VERDE, ArcanaGameEngine.bannedColorForPlayer(baseState, "p2"))

        // Caster CAN play a forbidden green card AND chain [3 Rojo, 3 Verde] together
        assertTrue(ArcanaGameEngine.canPlayCard(baseState, green3, topCard = card("topG", CardColor.VERDE, 9), colorOverride = CardColor.VERDE, playerId = "p1"))
        val (casterChainOk, casterErr) = ArcanaGameEngine.canChainCards(baseState, caster, listOf(red3, green3))
        assertTrue("El lanzador debe poder encadenar [3 Rojo, 3 Verde] aunque Verde esté prohibido: $casterErr", casterChainOk)
        val afterCasterChain = ArcanaGameEngine.playCards(baseState, listOf("r3", "g3"))
        assertEquals(1, afterCasterChain.players.first { it.id == "p1" }.hand.size)
        assertEquals(CardColor.VERDE, afterCasterChain.activeColor)

        // Rival MUST still be blocked from playing or chaining Verde
        val rivalTurn = baseState.copy(currentPlayerIndex = 1)
        assertFalse(ArcanaGameEngine.canPlayCard(rivalTurn, rival.hand[1], topCard = card("topG", CardColor.VERDE, 9), colorOverride = CardColor.VERDE, playerId = "p2"))
        val (rivalChainOk, _) = ArcanaGameEngine.canChainCards(rivalTurn, rival, listOf(rival.hand[0], rival.hand[1]))
        assertFalse("Un rival NO debe poder encadenar cartas del color prohibido", rivalChainOk)
    }
}
