package com.example

import com.example.arcana.data.*
import com.example.arcana.data.DeckFactory
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ToolMatchEngine
import com.example.arcana.online.OnlineActionType
import com.example.arcana.online.OnlineProcedurePublic
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaSacrificioTest {

    private fun setupMatch(
        count: Int = 4,
        direction: TurnDirection = TurnDirection.CLOCKWISE,
        startingIndex: Int = 0,
        botIds: Set<String> = emptySet(),
        seed: Long = 42L
    ): EnCasaGameState {
        val players = (1..count).map { i ->
            val id = "p$i"
            Player(
                id = id,
                name = "J$i",
                type = if (id in botIds) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = BotDifficulty.EXPERTO
            )
        }
        val slots = SkillLibrary.officialSlots().take(15).map { it.slotNumber } + 24
        return ArcanaGameEngine.startNewGame(
            playersInput = players,
            selectedSkillSlots = slots,
            startingPlayerIndex = startingIndex,
            direction = direction,
            manualEndTurnMode = false,
            random = Random(seed)
        ).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
    }

    private fun withActiveDome(state: EnCasaGameState, playerId: String, turns: Int = 4): EnCasaGameState {
        val effect = ActiveEffect(
            id = "dome_$playerId",
            type = ActiveEffectType.DOMO_IMPENETRABLE,
            sourcePlayerId = playerId,
            targetPlayerId = playerId,
            remainingTurns = turns,
            initialTurns = turns,
            pendingStartTick = false
        )
        return state.copy(activeEffects = state.activeEffects + effect)
    }

    @Test
    fun libraryContainsSacrificioAtSlot24WithOfficialDescription() {
        val slot = SkillLibrary.bySlot(24)
        assertNotNull(slot)
        assertEquals(SkillId.SACRIFICIO, slot?.skillId)
        assertEquals("Sacrificio", slot?.name)
        assertFalse(slot?.isReserved ?: true)
        assertEquals(24, SkillLibrary.IMPLEMENTED_COUNT)
        assertEquals(8, SkillLibrary.RESERVED_COUNT)
        assertEquals(PendingProcedureType.SACRIFICIO, SkillLibrary.procedureTypeFor(SkillId.SACRIFICIO))
        val guide = SkillLibrary.plainGuideFor(slot!!)
        assertTrue(guide.whatItDoes.contains("Entrega parte de tus próximos turnos"))
        assertTrue(guide.whatItDoes.contains("todos los demás jugadores deberán robar dos cartas"))
    }

    @Test
    fun sacrificio1_2_3_turnsDeliver2_4_6_cardsSequentiallyInOrder() {
        listOf(1, 2, 3).forEach { sacrificedTurns ->
            val expectedPerRival = sacrificedTurns * 2
            val base = setupMatch(count = 4, direction = TurnDirection.CLOCKWISE, startingIndex = 0)
            val handsBefore = base.players.associate { it.id to it.hand.size }
            val deliveriesBefore = base.lastDrawDeliveries.size

            val initiated = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(1))
            assertEquals(PendingProcedureType.SACRIFICIO, initiated.pendingProcedure?.type)
            assertEquals(listOf("p2", "p3", "p4"), initiated.pendingProcedure?.pendingPlayerIds)

            val resolved = ArcanaGameEngine.resolveSacrificio(initiated, sacrificedTurns, Random(2))
            val proc = resolved.pendingProcedure!!
            assertTrue(proc.revealReady)
            assertEquals(sacrificedTurns, proc.sacrificedTurns)
            assertEquals(sacrificedTurns, resolved.pendingForcedSkips["p1"])
            assertEquals("Sacrificio", resolved.pendingSkipReasons["p1"])

            // Activator draws 0; every rival draws exact expected count
            assertEquals(handsBefore["p1"], resolved.players.first { it.id == "p1" }.hand.size)
            listOf("p2", "p3", "p4").forEach { rid ->
                val gained = resolved.players.first { it.id == rid }.hand.size - handsBefore.getValue(rid)
                assertEquals("Con $sacrificedTurns turno(s), $rid debe robar $expectedPerRival", expectedPerRival, gained)
            }

            // Strict two-level delivery order: no interleaving, all cards for p2 then p3 then p4
            val newDeliveries = resolved.lastDrawDeliveries.drop(deliveriesBefore)
            assertEquals(listOf("p2", "p3", "p4"), newDeliveries.map { it.playerId })
            newDeliveries.forEach { d ->
                assertEquals(expectedPerRival, d.cardIds.size)
            }
            assertTrue(DeckFactory.verifyInventory(resolved).isValid)
        }
    }

    @Test
    fun sacrificioWorksFor2And8PlayersAndCounterClockwiseOrder() {
        // 2 players
        val twoBase = setupMatch(count = 2, direction = TurnDirection.CLOCKWISE, startingIndex = 0)
        val p2Before = twoBase.players[1].hand.size
        val twoInit = ArcanaGameEngine.initiateSkillProcedure(twoBase, "p1", SkillId.SACRIFICIO, Random(3))
        val twoRes = ArcanaGameEngine.resolveSacrificio(twoInit, 2, Random(4))
        assertEquals(p2Before + 4, twoRes.players[1].hand.size)
        assertEquals(2, twoRes.pendingForcedSkips["p1"])

        // 8 players CCW starting at p1 (index 0) -> p8, p7, p6, p5, p4, p3, p2
        val eightBase = setupMatch(count = 8, direction = TurnDirection.COUNTER_CLOCKWISE, startingIndex = 0)
        val dBefore = eightBase.lastDrawDeliveries.size
        val eightInit = ArcanaGameEngine.initiateSkillProcedure(eightBase, "p1", SkillId.SACRIFICIO, Random(5))
        val eightRes = ArcanaGameEngine.resolveSacrificio(eightInit, 1, Random(6))
        val expectedOrder = listOf("p8", "p7", "p6", "p5", "p4", "p3", "p2")
        assertEquals(expectedOrder, eightRes.lastDrawDeliveries.drop(dBefore).map { it.playerId })
        assertTrue(DeckFactory.verifyInventory(eightRes).isValid)
    }

    @Test
    fun rivalDomeBlocksOnlyThatRivalAndActivatorDomeDoesNotBlockOwnCost() {
        var base = setupMatch(count = 4, direction = TurnDirection.CLOCKWISE, startingIndex = 0)
        base = withActiveDome(base, "p1") // Activator has Dome -> MUST NOT block own sacrifice cost
        base = withActiveDome(base, "p3") // Rival p3 has Dome -> blocks only p3
        val handsBefore = base.players.associate { it.id to it.hand.size }

        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(7))
        val res = ArcanaGameEngine.resolveSacrificio(init, 2, Random(8))

        // p1 still owes 2 turns despite having Dome
        assertEquals(2, res.pendingForcedSkips["p1"])
        assertTrue(res.pendingProcedure?.revealSummary?.contains("Tu Domo no bloquea") == true)

        // p2 and p4 draw 4; p3 draws 0 due to Dome
        assertEquals(handsBefore["p2"]!! + 4, res.players.first { it.id == "p2" }.hand.size)
        assertEquals(handsBefore["p3"]!!, res.players.first { it.id == "p3" }.hand.size)
        assertEquals(handsBefore["p4"]!! + 4, res.players.first { it.id == "p4" }.hand.size)
        assertTrue(res.pendingProcedure?.revealSummary?.contains("J3: 0/4 (Domo)") == true)
    }

    @Test
    fun sacrificedSkipsConsumedOneByOneOnNextNormalTurnsAndNotActivationTurn() {
        val base = setupMatch(count = 3, direction = TurnDirection.CLOCKWISE, startingIndex = 0)
        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(9))
        var st = ArcanaGameEngine.resolveSacrificio(init, 2, Random(10))
        // Activation turn does not count: still 2 skips owed
        assertEquals(2, st.pendingForcedSkips["p1"])

        // Acknowledge procedure -> advances past p1's activation turn to p2 (still 2 skips owed!)
        st = ArcanaGameEngine.acknowledgeProcedureReveal(st).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        assertEquals("p2", st.currentPlayer?.id)
        assertEquals(2, st.pendingForcedSkips["p1"])

        // p2 passes -> p3
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        assertEquals("p3", st.currentPlayer?.id)
        assertEquals(2, st.pendingForcedSkips["p1"])

        // p3 passes -> p1 is SKIPPED (1st skip consumed -> 1 remaining) -> lands on p2
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        assertEquals("p2", st.currentPlayer?.id)
        assertEquals(1, st.pendingForcedSkips["p1"])

        // p2 -> p3 -> p1 is SKIPPED (2nd skip consumed -> removed) -> lands on p2
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        assertEquals("p2", st.currentPlayer?.id)
        assertEquals(0, st.pendingForcedSkips["p1"] ?: 0)

        // p2 -> p3 -> now p1 plays normally!
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        st = ArcanaGameEngine.passOrEndTurn(st, forceSystemSkip = true).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
        assertEquals("p1", st.currentPlayer?.id)
    }

    @Test
    fun resolveSacrificioIsIdempotentAndRejectsInvalidCounts() {
        val base = setupMatch(count = 4)
        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(11))

        assertEquals(init, ArcanaGameEngine.resolveSacrificio(init, 0, Random(12)))
        assertEquals(init, ArcanaGameEngine.resolveSacrificio(init, 4, Random(12)))

        val once = ArcanaGameEngine.resolveSacrificio(init, 1, Random(12))
        val twice = ArcanaGameEngine.resolveSacrificio(once, 3, Random(13))
        assertEquals(once, twice)
        assertEquals(1, twice.pendingForcedSkips["p1"])
    }

    @Test
    fun botResolvesSacrificioAndPrefersValidTurnCount() {
        val base = setupMatch(count = 4, botIds = setOf("p1"))
        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(14))
        val next = ArcanaBotEngine.resolveBotProcedureStep(init, Random(15))
        assertNotEquals(init, next)
        assertTrue(next.pendingProcedure?.revealReady == true)
        assertTrue((next.pendingProcedure?.sacrificedTurns ?: 0) in 1..3)
        assertEquals(next.pendingProcedure?.sacrificedTurns, next.pendingForcedSkips["p1"])
    }

    @Test
    fun onlineProcedurePublicRoundTripsSacrificedTurnsAndToolModeLogsCost() {
        val base = setupMatch(count = 4)
        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.SACRIFICIO, Random(16))
        val resolved = ArcanaGameEngine.resolveSacrificio(init, 3, Random(17))
        val pub = OnlineProcedurePublic.fromEngine(resolved.pendingProcedure!!)
        val mapped = OnlineProcedurePublic.fromMap(pub.toMap())!!
        assertEquals(3, mapped.sacrificedTurns)
        assertEquals(PendingProcedureType.SACRIFICIO, mapped.type)
        assertTrue(OnlineActionType.entries.contains(OnlineActionType.RESOLVE_SACRIFICIO))

        // Solo Herramienta resolution
        val players = (1..3).map { Player(id = "t$it", name = "T$it") }
        val toolStart = ToolMatchEngine.createMatch(
            name = "Prueba Sacrificio",
            players = players,
            selectedSkillSlots = listOf(24) + (1..15).toList(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )
        val withProc = ToolMatchEngine.activateSkill(toolStart, 24, "t1")
        val toolDone = ToolMatchEngine.resolveSimpleSkill(
            state = withProc,
            targetPlayerId = null,
            secondTargetPlayerId = null,
            color = null,
            direction = null,
            penaltyAmount = 2,
            note = "Prueba mesa"
        )
        assertNull(toolDone.pendingProcedure)
        assertTrue(toolDone.history.any { it.category == "SACRIFICIO" && it.message.contains("sacrificó 2") })
        assertTrue(toolDone.lastResultBanner?.contains("sacrificó 2 turno(s)") == true)
    }
}
