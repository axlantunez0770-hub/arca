package com.example

import com.example.arcana.ArcanaUiState
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaBotsAndSkillConfigTest {

    private fun card(
        id: String,
        kind: CardKind = CardKind.NUMERIC,
        color: CardColor? = CardColor.ROJO,
        number: Int? = 5,
        slot: Int? = null
    ) = ArcanaCard(id = id, kind = kind, color = color, number = number, skillSlotNumber = slot)

    private fun baseState(
        players: List<Player>,
        overrides: Map<Int, SkillOverride> = emptyMap(),
        proc: PendingProcedure? = null,
        effects: List<ActiveEffect> = emptyList(),
        drawPile: List<ArcanaCard> = (1..60).map { card("d$it", color = CardColor.PLAYABLE_COLORS[it % 4], number = it % 10) }
    ) = EnCasaGameState(
        players = players,
        drawPile = drawPile,
        discardPile = listOf(card("top", color = CardColor.ROJO, number = 3)),
        activeColor = CardColor.ROJO,
        currentPlayerIndex = 0,
        direction = TurnDirection.CLOCKWISE,
        phase = if (proc != null) GamePhase.PROCEDURE_PAUSED else GamePhase.PLAYING,
        pendingProcedure = proc,
        activeEffects = effects,
        skillOverrides = overrides
    )

    @Test
    fun defaultSetupPlayers_hasOneHumanAndThreeExpertoBots() {
        val ui = ArcanaUiState()
        assertEquals(4, ui.setupPlayers.size)
        assertEquals(PlayerType.HUMAN, ui.setupPlayers.first().type)
        val bots = ui.setupPlayers.drop(1)
        assertEquals(3, bots.size)
        assertTrue(bots.all { it.type == PlayerType.BOT })
        assertTrue(bots.all { it.difficulty == BotDifficulty.EXPERTO })
    }

    @Test
    fun skillConfigSchema_coversAll24ImplementedSkills() {
        assertEquals(24, SkillId.entries.size)
        for (skillId in SkillId.entries) {
            val fields = SkillConfigSchema.fieldsFor(skillId)
            assertTrue("Skill $skillId must expose at least 1 detailed config field", fields.isNotEmpty())
        }
    }

    @Test
    fun skillOverride_moshiRoundTripAndLegacyJsonFallback() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(SkillOverride::class.java)

        val custom = SkillOverride(
            customDurationTurns = 14,
            penaltyCards = 5,
            secondaryPenaltyCards = 7,
            tertiaryPenaltyCards = 9,
            maxTargets = 3,
            chamberCount = 6,
            bulletCount = 2,
            allowReverseEffect = true,
            allowOptionToggle = true
        )
        val json = adapter.toJson(custom)
        val parsed = adapter.fromJson(json)
        assertEquals(custom, parsed)

        val legacyJson = """{"customDurationTurns":8,"introMs":1800}"""
        val legacyParsed = adapter.fromJson(legacyJson)
        assertEquals(8, legacyParsed?.customDurationTurns)
        assertEquals(1800L, legacyParsed?.introMs)
        assertNull(legacyParsed?.penaltyCards)
        assertNull(legacyParsed?.allowReverseEffect)
    }

    @Test
    fun vinculoDeSangre_reverseOverride_propagatesLinkedDrawsBackToActivator() {
        val p1 = Player("p1", "Ana", PlayerType.HUMAN, hand = mutableListOf(card("a1")))
        val p2 = Player("p2", "Bot", PlayerType.BOT, BotDifficulty.EXPERTO, hand = mutableListOf(card("b1")))
        val proc = PendingProcedure(
            id = "proc_v",
            type = PendingProcedureType.VINCULO_DE_SANGRE,
            skillSlotNumber = SkillId.VINCULO_DE_SANGRE.slotNumber,
            skillName = "Vínculo de Sangre",
            activatorPlayerId = "p1",
            currentResponderId = "p1"
        )
        val overrides = mapOf(
            SkillId.VINCULO_DE_SANGRE.slotNumber to SkillOverride(
                customDurationTurns = 15,
                allowReverseEffect = true
            )
        )
        val linked = ArcanaGameEngine.resolveVinculoDeSangre(
            baseState(listOf(p1, p2), overrides = overrides, proc = proc),
            "p2"
        )
        val bond = linked.activeEffects.first { it.type == ActiveEffectType.VINCULO_DE_SANGRE }
        assertEquals(15, bond.remainingTurns)
        assertTrue(bond.note.contains("↔"))

        val afterDraw = ArcanaGameEngine.drawCardsForPlayer(
            state = linked,
            playerId = "p2",
            count = 2,
            category = EffectCategory.CASTIGO,
            reason = "Prueba inversa"
        )
        // Both p2 AND p1 (because allowReverseEffect = true) should draw 2 cards!
        assertEquals(3, afterDraw.players.first { it.id == "p2" }.hand.size)
        assertEquals(3, afterDraw.players.first { it.id == "p1" }.hand.size)
    }

    @Test
    fun juicioFinal_customPenaltiesAreApplied() {
        val p1 = Player("p1", "Act", PlayerType.HUMAN, hand = mutableListOf(card("a1")))
        val p2 = Player("p2", "A", PlayerType.BOT, hand = mutableListOf(card("b1")))
        val p3 = Player("p3", "B", PlayerType.BOT, hand = mutableListOf(card("c1")))
        val proc = PendingProcedure(
            id = "proc_j",
            type = PendingProcedureType.JUICIO_FINAL,
            skillSlotNumber = SkillId.JUICIO_FINAL.slotNumber,
            skillName = "Juicio Final",
            activatorPlayerId = "p1",
            targetPlayerId = "p2",
            secondTargetPlayerId = "p3",
            pendingPlayerIds = listOf("p2", "p3"),
            currentResponderId = "p2",
            step = 1
        )
        val overrides = mapOf(
            SkillId.JUICIO_FINAL.slotNumber to SkillOverride(
                penaltyCards = 2,
                secondaryPenaltyCards = 5,
                tertiaryPenaltyCards = 9
            )
        )
        val s1 = ArcanaGameEngine.submitJuicioChoice(
            baseState(listOf(p1, p2, p3), overrides = overrides, proc = proc),
            "p2",
            betray = true
        )
        val s2 = ArcanaGameEngine.submitJuicioChoice(s1, "p3", betray = true)
        assertEquals(10, s2.players.first { it.id == "p2" }.hand.size)
        assertEquals(10, s2.players.first { it.id == "p3" }.hand.size)
    }

    @Test
    fun sacrificioAndCadenasAndRuleta_customOverridesAreApplied() {
        val p1 = Player("p1", "Act", PlayerType.HUMAN, hand = mutableListOf(card("a1")))
        val p2 = Player("p2", "R1", PlayerType.BOT, hand = (1..6).map { card("r$it") })
        val overrides = mapOf(
            SkillId.SACRIFICIO.slotNumber to SkillOverride(penaltyCards = 3, maxTargets = 4),
            SkillId.CADENAS_PERPETUAS.slotNumber to SkillOverride(customDurationTurns = 8, maxTargets = 4),
            SkillId.RULETA_RUSA.slotNumber to SkillOverride(chamberCount = 6, penaltyCards = 4)
        )
        val sacProc = PendingProcedure(
            id = "proc_sac",
            type = PendingProcedureType.SACRIFICIO,
            skillSlotNumber = SkillId.SACRIFICIO.slotNumber,
            skillName = "Sacrificio",
            activatorPlayerId = "p1",
            currentResponderId = "p1",
            step = 0
        )
        val sacAfter = ArcanaGameEngine.resolveSacrificio(baseState(listOf(p1, p2), overrides = overrides, proc = sacProc), 4)
        assertEquals(4, sacAfter.pendingForcedSkips["p1"])
        assertEquals(6 + 12, sacAfter.players.first { it.id == "p2" }.hand.size)

        val cadProc = PendingProcedure(
            id = "proc_cad",
            type = PendingProcedureType.CADENAS_PERPETUAS,
            skillSlotNumber = SkillId.CADENAS_PERPETUAS.slotNumber,
            skillName = "Cadenas Perpetuas",
            activatorPlayerId = "p1",
            currentResponderId = "p1",
            step = 0
        )
        val cadAfter = ArcanaGameEngine.selectCadenasTarget(baseState(listOf(p1, p2), overrides = overrides, proc = cadProc), "p2", Random(42))
        assertEquals(4, cadAfter.lockedCards.count { it.ownerPlayerId == "p2" })
        assertEquals(8, cadAfter.activeEffects.first { it.type == ActiveEffectType.CADENAS_PERPETUAS }.remainingTurns)

        val rrProc = PendingProcedure(
            id = "proc_rr",
            type = PendingProcedureType.RULETA_RUSA,
            skillSlotNumber = SkillId.RULETA_RUSA.slotNumber,
            skillName = "Ruleta Rusa",
            activatorPlayerId = "p1",
            rouletteParticipantIds = listOf("p2"),
            rouletteShooterId = "p2",
            currentResponderId = "p2",
            currentChamber = 2,
            bulletChamber = 2,
            step = 1
        )
        val rrAfter = ArcanaGameEngine.fireRoulette(baseState(listOf(p1, p2), overrides = overrides, proc = rrProc), "p2")
        assertEquals(6 + 4, rrAfter.players.first { it.id == "p2" }.hand.size)
        assertTrue(rrAfter.pendingProcedure?.revealReady == true)
    }

    @Test
    fun botAi_avoidsDomeTargetsAndJudgesLowestHandLeadersNotSeatZero() {
        val bot = Player("bot", "Oráculo", PlayerType.BOT, BotDifficulty.EXPERTO, hand = (1..5).map { card("bt$it") })
        val seatZeroHighCards = Player("p0", "Humano", PlayerType.HUMAN, hand = (1..8).map { card("h$it") })
        val leaderA = Player("pA", "Líder A", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("la1")))
        val leaderB = Player("pB", "Líder B", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("lb1"), card("lb2")))
        val shielded = Player("pS", "Escudo", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("s1")))
        val domeEffect = ActiveEffect(
            id = "dome_s",
            type = ActiveEffectType.DOMO_IMPENETRABLE,
            sourcePlayerId = "pS",
            targetPlayerId = "pS",
            remainingTurns = 4,
            initialTurns = 4,
            durationMode = DurationMode.SEQUENTIAL
        )
        val proc = PendingProcedure(
            id = "proc_jf",
            type = PendingProcedureType.JUICIO_FINAL,
            skillSlotNumber = SkillId.JUICIO_FINAL.slotNumber,
            skillName = "Juicio Final",
            activatorPlayerId = "bot",
            currentResponderId = "bot",
            step = 0
        )
        val res = ArcanaBotEngine.resolveBotProcedureStep(
            baseState(listOf(seatZeroHighCards, bot, leaderA, leaderB, shielded), proc = proc, effects = listOf(domeEffect)),
            Random(7)
        )
        val chosenPair = setOf(res.pendingProcedure?.targetPlayerId, res.pendingProcedure?.secondTargetPlayerId)
        assertEquals(setOf("pA", "pB"), chosenPair)
        assertFalse("Bot must not pick shielded rival when unprotected leaders exist", "pS" in chosenPair)
        assertFalse("Bot must not target seat 0 when other rivals have far fewer cards", "p0" in chosenPair)
    }

    @Test
    fun botAi_facilVinculo_neverHitsDomeWhenUnprotectedExists() {
        val bot = Player("bot", "Fácil", PlayerType.BOT, BotDifficulty.FACIL, hand = listOf(card("b1")))
        val shielded = Player("pS", "Escudo", PlayerType.HUMAN, hand = listOf(card("s1")))
        val open = Player("pO", "Abierto", PlayerType.BOT, hand = listOf(card("o1")))
        val dome = ActiveEffect(
            id = "dome_1",
            type = ActiveEffectType.DOMO_IMPENETRABLE,
            sourcePlayerId = "pS",
            targetPlayerId = "pS",
            remainingTurns = 5,
            initialTurns = 5,
            durationMode = DurationMode.SEQUENTIAL
        )
        val proc = PendingProcedure(
            id = "proc_vf",
            type = PendingProcedureType.VINCULO_DE_SANGRE,
            skillSlotNumber = SkillId.VINCULO_DE_SANGRE.slotNumber,
            skillName = "Vínculo de Sangre",
            activatorPlayerId = "bot",
            currentResponderId = "bot"
        )
        repeat(15) { i ->
            val after = ArcanaBotEngine.resolveBotProcedureStep(
                baseState(listOf(shielded, bot, open), proc = proc, effects = listOf(dome)),
                Random(i + 1)
            )
            assertEquals("pO", after.activeEffects.firstOrNull { it.type == ActiveEffectType.VINCULO_DE_SANGRE }?.targetPlayerId)
        }
    }

    @Test
    fun botAi_ruletaRusa_step0ExcludesDomeAndStep1FiresAutomatically() {
        val botAct = Player("bAct", "Act", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("a1")))
        val shielded = Player("pS", "Escudo", PlayerType.HUMAN, hand = listOf(card("s1")))
        val rival1 = Player("r1", "R1", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("r1a")))
        val rival2 = Player("r2", "R2", PlayerType.BOT, BotDifficulty.EXPERTO, hand = listOf(card("r2a"), card("r2b"), card("r2c")))
        val dome = ActiveEffect(
            id = "d_s",
            type = ActiveEffectType.DOMO_IMPENETRABLE,
            sourcePlayerId = "pS",
            targetPlayerId = "pS",
            remainingTurns = 3,
            initialTurns = 3,
            durationMode = DurationMode.SEQUENTIAL
        )
        val proc0 = PendingProcedure(
            id = "rr0",
            type = PendingProcedureType.RULETA_RUSA,
            skillSlotNumber = SkillId.RULETA_RUSA.slotNumber,
            skillName = "Ruleta Rusa",
            activatorPlayerId = "bAct",
            currentResponderId = "bAct",
            currentChamber = 0,
            bulletChamber = 0,
            step = 0
        )
        val afterStep0 = ArcanaBotEngine.resolveBotProcedureStep(
            baseState(listOf(shielded, botAct, rival1, rival2), proc = proc0, effects = listOf(dome)),
            Random(11)
        )
        assertEquals(1, afterStep0.pendingProcedure?.step)
        assertFalse("pS" in afterStep0.pendingProcedure?.rouletteParticipantIds.orEmpty())
        assertEquals("r1", afterStep0.pendingProcedure?.rouletteShooterId)

        val afterStep1 = ArcanaBotEngine.resolveBotProcedureStep(afterStep0, Random(12))
        assertTrue(afterStep1.pendingProcedure?.revealReady == true)
        assertEquals(listOf("r1"), afterStep1.pendingProcedure?.penalizedPlayerIds)
    }
}
