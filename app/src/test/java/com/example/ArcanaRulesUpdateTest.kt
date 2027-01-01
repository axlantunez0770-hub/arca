package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.OnlineProcedurePublic
import com.example.arcana.online.engineStateFromMap
import com.example.arcana.online.engineStateToMap
import com.example.arcana.online.procedureFromMap
import com.example.arcana.online.procedureToMap
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaRulesUpdateTest {

    private val default16 = (1..16).toList()

    private fun players(count: Int, allBots: Boolean = false): List<Player> =
        (1..count).map { idx ->
            Player(
                id = "p$idx",
                name = "Jug $idx",
                type = if (allBots || idx > 1) PlayerType.BOT else PlayerType.HUMAN
            )
        }

    @Test
    fun ruletaRusaDefaultsTo6ChambersAnd8PenaltyCards() {
        val base = ArcanaGameEngine.startNewGame(players(3), default16, 0, TurnDirection.CLOCKWISE, random = Random(11))
        assertEquals(6, ArcanaGameEngine.rouletteChamberCount(base))
        assertEquals(8, ArcanaGameEngine.roulettePenaltyCards(base))

        val init = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.RULETA_RUSA, Random(22))
        val proc = init.pendingProcedure!!
        assertTrue("bulletChamber must be in 0..5, got ${proc.bulletChamber}", proc.bulletChamber in 0 until 6)

        val configured = ArcanaGameEngine.configureRoulette(init, listOf("p2", "p3"), "p2")
        assertTrue(configured.pendingProcedure!!.statusMessage.contains("/6"))

        // Force immediate hit on chamber 0 and verify 8 cards penalty
        val forcedProc = configured.pendingProcedure!!
        val forcedHitState = configured.copy(
            pendingProcedure = forcedProc.copy(bulletChamber = 0, currentChamber = 0)
        )
        val beforeHand = forcedHitState.players.first { it.id == "p2" }.hand.size
        val afterHit = ArcanaGameEngine.fireRoulette(forcedHitState, "p2")
        val afterHitProc = afterHit.pendingProcedure!!
        assertTrue(afterHitProc.revealReady)
        assertEquals(beforeHand + 8, afterHit.players.first { it.id == "p2" }.hand.size)
        assertTrue(afterHitProc.revealSummary.contains("1/6"))
        assertTrue(afterHitProc.revealSummary.contains("8 cartas"))
    }

    @Test
    fun ruletaRusaNeverLoopsInfinitelyWhenChambersEditedDown() {
        val base = ArcanaGameEngine.startNewGame(players(3), default16, 0, TurnDirection.CLOCKWISE, random = Random(7))
            .copy(
                skillOverrides = mapOf(
                    SkillId.RULETA_RUSA.slotNumber to SkillOverride(chamberCount = 6, penaltyCards = 8)
                )
            )
        // Simulate stale saved bulletChamber = 7 (> 6 chambers)
        var state = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.RULETA_RUSA, Random(5))
        state = ArcanaGameEngine.configureRoulette(state, listOf("p2", "p3"), "p2")
        state = state.copy(
            pendingProcedure = state.pendingProcedure!!.copy(bulletChamber = 7, currentChamber = 5)
        )

        var shots = 0
        while (state.pendingProcedure?.revealReady == false && shots < 10) {
            val shooter = state.pendingProcedure?.rouletteShooterId ?: "p2"
            state = ArcanaGameEngine.fireRoulette(state, shooter)
            shots++
        }
        assertTrue("Ruleta Rusa must terminate in <= 6 shots, took $shots", state.pendingProcedure?.revealReady == true)
        assertTrue(shots <= 6)

        // Also test lowering chamberCount mid-round from 6 down to 4 while currentChamber = 4
        val shrunk = base.copy(
            skillOverrides = mapOf(
                SkillId.RULETA_RUSA.slotNumber to SkillOverride(chamberCount = 4, penaltyCards = 8)
            )
        )
        val midInit = ArcanaGameEngine.configureRoulette(
            ArcanaGameEngine.initiateSkillProcedure(shrunk, "p1", SkillId.RULETA_RUSA, Random(9)),
            listOf("p2", "p3"),
            "p2"
        ).let {
            it.copy(pendingProcedure = it.pendingProcedure!!.copy(bulletChamber = 5, currentChamber = 4))
        }
        val midAfter = ArcanaGameEngine.fireRoulette(midInit, "p2")
        assertTrue("Should hit immediately instead of looping", midAfter.pendingProcedure!!.revealReady)
    }

    @Test
    fun laUltimaMentiraDefaultsTo10PenaltyCards() {
        var state = ArcanaGameEngine.startNewGame(players(3), default16, 0, TurnDirection.CLOCKWISE, random = Random(19))
        val targetHand = state.players.first { it.id == "p2" }.hand
        val chosenCard = targetHand.first()
        val requestedColor = if (chosenCard.color == CardColor.ROJO) CardColor.AZUL else CardColor.ROJO
        val targetBefore = targetHand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA, Random(19))
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", requestedColor, Random(19))
        state = ArcanaGameEngine.submitMentiraSelectCard(state, chosenCard.id)
        // p2 lies and claims they selected the requested color
        state = ArcanaGameEngine.submitMentiraClaim(state, true)
        // p1 correctly accuses p2 of lying -> p2 draws 10 penalty cards
        val resolved = ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = false)
        val resolvedProc = resolved.pendingProcedure!!
        assertTrue(resolvedProc.revealReady)
        assertEquals(targetBefore + 10, resolved.players.first { it.id == "p2" }.hand.size)
        assertTrue(resolvedProc.revealSummary.contains("10 cartas"))
    }

    @Test
    fun allBlackSpecialCardsEnableColorChangeAndColorProhibidoExcludesForbiddenColor() {
        val deck = DeckFactory.createDeck(default16)
        val specials = deck.filter { it.kind == CardKind.SPECIAL }
        val blackSpecials = specials.filter { it.color == CardColor.NEGRO }
        val coloredSpecials = specials.filter { it.color != CardColor.NEGRO }

        assertTrue(blackSpecials.all { it.hasColorChange && it.isBlackColorChangePlusTwo })
        assertTrue(coloredSpecials.none { it.hasColorChange })

        // Playing a black non-ColorProhibido card triggers CHOOSE_COLOR_WHEEL after its effect completes
        val base = ArcanaGameEngine.startNewGame(players(3), default16, 0, TurnDirection.CLOCKWISE, random = Random(31))
        val blackVinculo = ArcanaCard(
            id = "test_black_vinculo",
            kind = CardKind.SPECIAL,
            color = CardColor.NEGRO,
            skillSlotNumber = SkillId.VINCULO_DE_SANGRE.slotNumber,
            skillName = "Vínculo de Sangre",
            hasColorChange = true,
            specialDeckIndex = 1
        )
        val ready = base.copy(
            players = base.players.mapIndexed { idx, p ->
                if (idx == 0) p.copy(hand = p.hand + blackVinculo) else p
            },
            discardPile = listOf(ArcanaCard("top_r", CardKind.NUMERIC, CardColor.ROJO, 4)),
            activeColor = CardColor.ROJO
        )
        val afterPlay = ArcanaGameEngine.playCards(ready, listOf(blackVinculo.id), Random(31))
        assertEquals(PendingProcedureType.VINCULO_DE_SANGRE, afterPlay.pendingProcedure?.type)
        assertEquals("p1", afterPlay.pendingColorWheelForActivatorId)

        val afterEffect = ArcanaGameEngine.resolveVinculoDeSangre(afterPlay, "p2")
        assertEquals(PendingProcedureType.CHOOSE_COLOR_WHEEL, afterEffect.pendingProcedure?.type)
        assertEquals("p1", afterEffect.pendingProcedure?.activatorPlayerId)
        assertNull(afterEffect.pendingColorWheelForActivatorId)

        // Color Prohibido ALWAYS opens CHOOSE_COLOR_WHEEL excluding the forbidden color (not activeColor)
        val cpStart = ArcanaGameEngine.initiateSkillProcedure(
            base.copy(activeColor = CardColor.AZUL),
            "p1",
            SkillId.COLOR_PROHIBIDO,
            Random(41)
        )
        val afterBan = ArcanaGameEngine.resolveColorProhibido(cpStart, CardColor.ROJO)
        assertEquals(PendingProcedureType.CHOOSE_COLOR_WHEEL, afterBan.pendingProcedure?.type)
        assertEquals(CardColor.ROJO, afterBan.pendingProcedure?.excludedColorOverride)

        // Trying to pick forbidden color ROJO must be rejected
        val rejectForbidden = ArcanaGameEngine.resolveColorWheel(afterBan, CardColor.ROJO)
        assertEquals(PendingProcedureType.CHOOSE_COLOR_WHEEL, rejectForbidden.pendingProcedure?.type)

        // Picking one of the other 3 colors (including AZUL, since only ROJO is forbidden!) succeeds
        val pickOther = ArcanaGameEngine.resolveColorWheel(afterBan, CardColor.AZUL)
        assertNull(pickOther.pendingProcedure)
        assertEquals(CardColor.AZUL, pickOther.activeColor)

        // Bot also respects excludedColorOverride and never picks ROJO
        repeat(12) { seed ->
            val botPick = ArcanaBotEngine.resolveBotProcedureStep(afterBan, Random(seed))
            assertNotEquals(CardColor.ROJO, botPick.activeColor)
            assertTrue(botPick.activeColor in CardColor.PLAYABLE_COLORS)
        }
    }

    @Test
    fun onlineSerializationPreservesExcludedColorAndPendingBlackWheel() {
        val proc = PendingProcedure(
            id = "proc_cp_wheel",
            type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
            skillSlotNumber = SkillId.COLOR_PROHIBIDO.slotNumber,
            skillName = "Color Prohibido · Cambio de Color",
            activatorPlayerId = "p1",
            currentResponderId = "p1",
            excludedColorOverride = CardColor.VERDE
        )
        val publicRoundTrip = OnlineProcedurePublic.fromMap(OnlineProcedurePublic.fromEngine(proc).toMap()).toUiProcedure()
        assertEquals(CardColor.VERDE, publicRoundTrip.excludedColorOverride)

        val engineProcRoundTrip = procedureFromMap(procedureToMap(proc))
        assertEquals(CardColor.VERDE, engineProcRoundTrip.excludedColorOverride)

        val state = ArcanaGameEngine.startNewGame(players(2), default16, 0, TurnDirection.CLOCKWISE, random = Random(9))
            .copy(pendingColorWheelForActivatorId = "p1", pendingProcedure = proc)
        val stateRoundTrip = engineStateFromMap(engineStateToMap(state))
        assertEquals("p1", stateRoundTrip.pendingColorWheelForActivatorId)
        assertEquals(CardColor.VERDE, stateRoundTrip.pendingProcedure?.excludedColorOverride)
    }

    @Test
    fun onlineSerializationPreservesSacrificeSkipReasonsAndEpidemiaChain() {
        val sacProc = PendingProcedure(
            id = "proc_sac",
            type = PendingProcedureType.SACRIFICIO,
            skillSlotNumber = SkillId.SACRIFICIO.slotNumber,
            skillName = "Sacrificio",
            activatorPlayerId = "p1",
            currentResponderId = "p1",
            sacrificedTurns = 2
        )
        val sacRoundTrip = procedureFromMap(procedureToMap(sacProc))
        assertEquals(2, sacRoundTrip.sacrificedTurns)

        val chain = EpidemiaChainEvent(
            id = 42L,
            ownerId = "p1",
            ownerName = "Jug 1",
            casterId = "p2",
            casterName = "Jug 2",
            kind = "+2",
            primaryVictimId = "p3",
            orderedVictimIds = listOf("p3"),
            blockedVictimIds = emptyList(),
            orderedStepIds = listOf("p3")
        )
        val state = ArcanaGameEngine.startNewGame(players(3), default16, 0, TurnDirection.CLOCKWISE, random = Random(12))
            .copy(
                pendingProcedure = sacProc,
                pendingSkipReasons = mapOf("p2" to "Sacrificio"),
                lastEpidemiaChain = chain
            )
        val stateRoundTrip = engineStateFromMap(engineStateToMap(state))
        assertEquals(2, stateRoundTrip.pendingProcedure?.sacrificedTurns)
        assertEquals(mapOf("p2" to "Sacrificio"), stateRoundTrip.pendingSkipReasons)
        assertEquals(42L, stateRoundTrip.lastEpidemiaChain?.id)
        assertEquals(listOf("p3"), stateRoundTrip.lastEpidemiaChain?.orderedVictimIds)
        assertEquals(listOf("p3"), stateRoundTrip.lastEpidemiaChain?.orderedStepIds)
    }
}
