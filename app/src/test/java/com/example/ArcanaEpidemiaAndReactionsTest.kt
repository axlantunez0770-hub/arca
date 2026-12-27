package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaEpidemiaAndReactionsTest {

    private fun makePlayers(count: Int, botFromIndex: Int = Int.MAX_VALUE): List<Player> =
        (1..count).map { idx ->
            Player(
                id = "p$idx",
                name = "Jugador $idx",
                type = if (idx - 1 >= botFromIndex) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = BotDifficulty.MEDIO
            )
        }

    private fun skillPool16(): List<Int> {
        val must = listOf(
            SkillId.EPIDEMIA.slotNumber,
            SkillId.DOMO_IMPENETRABLE.slotNumber,
            SkillId.BAJO_CERO.slotNumber,
            SkillId.MALA_FORTUNA.slotNumber
        )
        val rest = SkillLibrary.officialSlots().filter { !it.isReserved }.map { it.slotNumber }
        return (must + rest).distinct().take(16)
    }

    private fun epidemiaEffect(ownerId: String, turns: Int = 5): ActiveEffect = ActiveEffect(
        id = "eff_ep_$ownerId",
        type = ActiveEffectType.EPIDEMIA,
        sourcePlayerId = ownerId,
        targetPlayerId = null,
        remainingTurns = turns,
        initialTurns = turns,
        startsOnNextPlayer = true,
        activatedByPlayerId = ownerId,
        pendingStartTick = false,
        durationMode = DurationMode.SEQUENTIAL,
        note = "Epidemia de prueba"
    )

    private fun domeEffect(targetId: String, turns: Int = 4): ActiveEffect = ActiveEffect(
        id = "eff_dome_$targetId",
        type = ActiveEffectType.DOMO_IMPENETRABLE,
        sourcePlayerId = targetId,
        targetPlayerId = targetId,
        remainingTurns = turns,
        initialTurns = turns,
        startsOnNextPlayer = false,
        activatedByPlayerId = targetId,
        pendingStartTick = false,
        durationMode = DurationMode.UNITARY,
        note = "Domo de prueba"
    )

    private fun plusTwoCard(id: String = "pt_1", color: CardColor = CardColor.ROJO): ArcanaCard = ArcanaCard(
        id = id,
        kind = CardKind.SPECIAL,
        color = color,
        skillSlotNumber = 1,
        skillName = "Prueba +2",
        hasColorChange = false,
        specialDeckIndex = 1
    )

    private fun skipCard(id: String = "sk_1", color: CardColor = CardColor.ROJO): ArcanaCard = ArcanaCard(
        id = id,
        kind = CardKind.SKIP,
        color = color
    )

    private fun numericCard(id: String, color: CardColor, number: Int): ArcanaCard = ArcanaCard(
        id = id,
        kind = CardKind.NUMERIC,
        color = color,
        number = number
    )

    private fun withHandAndTop(
        base: EnCasaGameState,
        currentIndex: Int,
        top: ArcanaCard,
        hands: Map<String, List<ArcanaCard>>,
        direction: TurnDirection = TurnDirection.CLOCKWISE,
        effects: List<ActiveEffect> = emptyList(),
        drawPile: List<ArcanaCard>? = null
    ): EnCasaGameState {
        val players = base.players.map { p ->
            hands[p.id]?.let { p.copy(hand = it) } ?: p
        }
        return base.copy(
            phase = GamePhase.PLAYING,
            players = players,
            currentPlayerIndex = currentIndex,
            discardPile = listOf(top),
            activeColor = top.color ?: CardColor.ROJO,
            direction = direction,
            activeEffects = effects,
            drawPile = drawPile ?: base.drawPile,
            lastEpidemiaChain = null
        )
    }

    // 1. +2 triggered by Epidemia starts at primaryVictimId, propagates in order, excludes caster & owner
    @Test
    fun epidemiaPlusTwoStartsAtPrimaryVictimAndExcludesCasterAndOwner() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(5), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(1))
        val top = numericCard("top", CardColor.ROJO, 4)
        val pt = plusTwoCard("pt_ep", CardColor.ROJO)
        val state = withHandAndTop(
            base = base,
            currentIndex = 0, // p1 is caster
            top = top,
            hands = mapOf(
                "p1" to listOf(pt, numericCard("p1_k", CardColor.AZUL, 9)),
                "p2" to listOf(numericCard("p2_a", CardColor.VERDE, 1)),
                "p3" to listOf(numericCard("p3_a", CardColor.VERDE, 2)), // owner of Epidemia
                "p4" to listOf(numericCard("p4_a", CardColor.VERDE, 3)),
                "p5" to listOf(numericCard("p5_a", CardColor.VERDE, 4))
            ),
            direction = TurnDirection.CLOCKWISE,
            effects = listOf(epidemiaEffect("p3"))
        )

        val next = ArcanaGameEngine.playCards(state, listOf(pt.id), random = Random(1))
        val chain = next.lastEpidemiaChain
        assertNotNull("Epidemia debe emitir EpidemiaChainEvent para +2", chain)
        chain!!
        assertEquals("+2", chain.kind)
        assertEquals("p2", chain.primaryVictimId)
        assertEquals("p1", chain.casterId)
        assertEquals("p3", chain.ownerId)
        assertEquals(listOf("p4", "p5"), chain.orderedVictimIds)
        assertTrue(chain.blockedVictimIds.isEmpty())

        // Exact draw counts: p1 played 1 card, p3 owner immune (+0), p2/p4/p5 drew +2
        assertEquals(1, next.players.first { it.id == "p1" }.hand.size)
        assertEquals(3, next.players.first { it.id == "p2" }.hand.size)
        assertEquals(1, next.players.first { it.id == "p3" }.hand.size)
        assertEquals(3, next.players.first { it.id == "p4" }.hand.size)
        assertEquals(3, next.players.first { it.id == "p5" }.hand.size)
    }

    // 2. Pierde Turno triggered by Epidemia queues pending skips with reason "Epidemia" and consumes on each player's turn
    @Test
    fun epidemiaSkipQueuesPendingSkipsAndConsumesOneByOneOnOwnTurns() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(5), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(2))
        val top = numericCard("top", CardColor.ROJO, 5)
        val sk = skipCard("sk_ep", CardColor.ROJO)
        val state = withHandAndTop(
            base = base,
            currentIndex = 0, // p1 casts skip
            top = top,
            hands = mapOf(
                "p1" to listOf(sk, numericCard("p1_k", CardColor.AZUL, 8)),
                "p2" to listOf(numericCard("p2_a", CardColor.VERDE, 1)),
                "p3" to listOf(numericCard("p3_a", CardColor.VERDE, 2)), // owner of Epidemia (immune)
                "p4" to listOf(numericCard("p4_a", CardColor.VERDE, 3)),
                "p5" to listOf(numericCard("p5_a", CardColor.VERDE, 4))
            ),
            direction = TurnDirection.CLOCKWISE,
            effects = listOf(epidemiaEffect("p3"))
        )

        val afterSkip = ArcanaGameEngine.playCards(state, listOf(sk.id), random = Random(2))
        val chain = afterSkip.lastEpidemiaChain
        assertNotNull("Epidemia debe emitir EpidemiaChainEvent para Pierde Turno", chain)
        assertEquals("Pierde Turno", chain!!.kind)
        assertEquals("p2", chain.primaryVictimId)
        assertEquals(listOf("p4", "p5"), chain.orderedVictimIds)

        // p2 skipped immediately; p3 (owner) receives turn now; p4 and p5 wait with 1 pending skip labeled "Epidemia"
        assertEquals("p3", afterSkip.currentPlayer?.id)
        assertEquals(1, afterSkip.pendingForcedSkips["p4"])
        assertEquals(1, afterSkip.pendingForcedSkips["p5"])
        assertEquals("Epidemia", afterSkip.pendingSkipReasons["p4"])
        assertEquals("Epidemia", afterSkip.pendingSkipReasons["p5"])
        assertNull(afterSkip.pendingForcedSkips["p1"])
        assertNull(afterSkip.pendingForcedSkips["p3"])

        // When p3 finishes their revealed turn, p4 MUST be skipped (consuming 1 Epidemia skip),
        // then p5 MUST be skipped (consuming 1 Epidemia skip), landing cleanly on p1.
        val afterP3Pass = ArcanaGameEngine.passOrEndTurn(
            afterSkip.copy(phase = GamePhase.PLAYING),
            forceSystemSkip = true
        )
        assertNull("El salto de p4 debe consumirse en su propio turno", afterP3Pass.pendingForcedSkips["p4"])
        assertNull("El salto de p5 debe consumirse en su propio turno", afterP3Pass.pendingForcedSkips["p5"])
        assertNull(afterP3Pass.pendingSkipReasons["p4"])
        assertNull(afterP3Pass.pendingSkipReasons["p5"])
        assertEquals("p1", afterP3Pass.currentPlayer?.id)
        assertTrue(afterP3Pass.history.any { it.actorName == "Jugador 4" && it.message.contains("Epidemia") })
        assertTrue(afterP3Pass.history.any { it.actorName == "Jugador 5" && it.message.contains("Epidemia") })
    }

    // 3 & 4. Caster and Owner explicitly excluded in orderedEpidemiaVictims
    @Test
    fun epidemiaAlwaysExcludesCasterAndOwnerEvenWhenAdjacent() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(4), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(3))
        val victims = ArcanaGameEngine.orderedEpidemiaVictims(
            state = base,
            primaryVictimId = "p2",
            casterId = "p1",
            ownerId = "p3"
        )
        assertEquals(listOf("p4"), victims.map { it.id })
        assertFalse(victims.any { it.id == "p1" })
        assertFalse(victims.any { it.id == "p3" })
    }

    // 5. Primary AND secondary Domo blocks: rebound off primary Domo still propagates to unshielded victims!
    @Test
    fun epidemiaPlusTwoAndSkipReboundOffPrimaryDomoAndRespectMultipleDomos() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(6), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(4))
        val top = numericCard("top", CardColor.ROJO, 2)
        val pt = plusTwoCard("pt_domo", CardColor.ROJO)
        val state = withHandAndTop(
            base = base,
            currentIndex = 0, // p1 caster
            top = top,
            hands = mapOf(
                "p1" to listOf(pt, numericCard("p1_k", CardColor.AZUL, 9)),
                "p2" to listOf(numericCard("p2_a", CardColor.VERDE, 1)), // primary with Domo
                "p3" to listOf(numericCard("p3_a", CardColor.VERDE, 2)), // unshielded
                "p4" to listOf(numericCard("p4_a", CardColor.VERDE, 3)), // secondary with Domo
                "p5" to listOf(numericCard("p5_a", CardColor.VERDE, 4)), // Epidemia owner (immune)
                "p6" to listOf(numericCard("p6_a", CardColor.VERDE, 5))  // unshielded
            ),
            effects = listOf(epidemiaEffect("p5"), domeEffect("p2"), domeEffect("p4"))
        )

        val next = ArcanaGameEngine.playCards(state, listOf(pt.id), random = Random(4))
        val chain = next.lastEpidemiaChain
        assertNotNull("Rebote de Domo primario debe emitir cadena de Epidemia", chain)
        assertEquals("p2", chain!!.primaryVictimId)
        assertEquals(listOf("p3", "p4", "p6"), chain.orderedVictimIds)
        assertTrue(chain.blockedVictimIds.containsAll(listOf("p2", "p4")))
        assertEquals(1, next.players.first { it.id == "p2" }.hand.size) // blocked by Domo
        assertEquals(3, next.players.first { it.id == "p3" }.hand.size) // hit +2
        assertEquals(1, next.players.first { it.id == "p4" }.hand.size) // blocked by Domo
        assertEquals(1, next.players.first { it.id == "p5" }.hand.size) // owner immune
        assertEquals(3, next.players.first { it.id == "p6" }.hand.size) // hit +2

        // Same verification for Pierde Turno with Domo on primary p2 and secondary p4
        val sk = skipCard("sk_domo", CardColor.ROJO)
        val skipState = withHandAndTop(
            base = base,
            currentIndex = 0,
            top = top,
            hands = mapOf(
                "p1" to listOf(sk, numericCard("p1_k", CardColor.AZUL, 9)),
                "p2" to listOf(numericCard("p2_a", CardColor.VERDE, 1)),
                "p3" to listOf(numericCard("p3_a", CardColor.VERDE, 2)),
                "p4" to listOf(numericCard("p4_a", CardColor.VERDE, 3)),
                "p5" to listOf(numericCard("p5_a", CardColor.VERDE, 4)),
                "p6" to listOf(numericCard("p6_a", CardColor.VERDE, 5))
            ),
            effects = listOf(epidemiaEffect("p5"), domeEffect("p2"), domeEffect("p4"))
        )
        val afterSkip = ArcanaGameEngine.playCards(skipState, listOf(sk.id), random = Random(4))
        val skipChain = afterSkip.lastEpidemiaChain
        assertNotNull(skipChain)
        assertEquals("Pierde Turno", skipChain!!.kind)
        assertEquals("p2", skipChain.primaryVictimId)
        assertTrue(skipChain.blockedVictimIds.containsAll(listOf("p2", "p4")))
        assertEquals(1, afterSkip.pendingForcedSkips["p3"])
        assertEquals(1, afterSkip.pendingForcedSkips["p6"])
        assertNull(afterSkip.pendingForcedSkips["p2"])
        assertNull(afterSkip.pendingForcedSkips["p4"])
        assertNull(afterSkip.pendingForcedSkips["p5"])
    }

    // 6. Direction change (COUNTER_CLOCKWISE vs CLOCKWISE)
    @Test
    fun epidemiaRespectsCounterClockwiseTurnOrder() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(5), skillPool16(), 0, TurnDirection.COUNTER_CLOCKWISE, random = Random(5))
        val ordered = ArcanaGameEngine.orderedEpidemiaVictims(
            state = base.copy(direction = TurnDirection.COUNTER_CLOCKWISE),
            primaryVictimId = "p5",
            casterId = "p1",
            ownerId = "p3"
        )
        assertEquals(listOf("p4", "p2"), ordered.map { it.id })
    }

    // 7. Pending skips persist safely across direction flips and preserve origin reason
    @Test
    fun pendingSkipsSurviveDirectionFlipAndKeepEpidemiaOrigin() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(4), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(6))
        val top = numericCard("top", CardColor.AZUL, 3)
        val rev = ArcanaCard(id = "rev_1", kind = CardKind.REVERSE, color = CardColor.AZUL)
        val state = withHandAndTop(
            base = base,
            currentIndex = 0, // p1 plays reverse -> goes CCW to p4
            top = top,
            hands = mapOf(
                "p1" to listOf(rev, numericCard("p1_k", CardColor.VERDE, 7)),
                "p2" to listOf(numericCard("p2_a", CardColor.VERDE, 1)),
                "p3" to listOf(numericCard("p3_a", CardColor.VERDE, 2)),
                "p4" to listOf(numericCard("p4_a", CardColor.VERDE, 3))
            ),
            direction = TurnDirection.CLOCKWISE
        ).copy(
            pendingForcedSkips = mapOf("p3" to 1, "p4" to 1),
            pendingSkipReasons = mapOf("p3" to "Epidemia", "p4" to "Mala Fortuna")
        )

        val afterRev = ArcanaGameEngine.playCards(state, listOf(rev.id), random = Random(6))
        // Going CCW from p1 hits p4 (skipped: Mala Fortuna), then p3 (skipped: Epidemia), then p2!
        assertEquals("p2", afterRev.currentPlayer?.id)
        assertTrue(afterRev.pendingForcedSkips.isEmpty())
        assertTrue(afterRev.history.any { it.actorName == "Jugador 4" && it.message.contains("Mala Fortuna") })
        assertTrue(afterRev.history.any { it.actorName == "Jugador 3" && it.message.contains("Epidemia") })
    }

    // 8. Minimum (2 players) and Maximum (8 players)
    @Test
    fun epidemiaHandlesMinTwoAndMaxEightPlayersCleanly() {
        val twoP = ArcanaGameEngine.startNewGame(makePlayers(2), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(7))
        assertTrue(
            "Con 2 jugadores no hay víctimas adicionales en Epidemia",
            ArcanaGameEngine.orderedEpidemiaVictims(twoP, "p2", "p1", "p2").isEmpty()
        )

        val eightP = ArcanaGameEngine.startNewGame(makePlayers(8), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(8))
        val victims8 = ArcanaGameEngine.orderedEpidemiaVictims(eightP, "p2", "p1", "p6")
        assertEquals(listOf("p3", "p4", "p5", "p7", "p8"), victims8.map { it.id })
    }

    // 9. Reactions system: exactly 5 dark-fantasy reactions + low-frequency BotReactionPolicy
    @Test
    fun reactionsContainExactlyFiveAndBotPolicyRespectsCooldownAndLowFrequency() {
        assertEquals(5, ReactionType.entries.size)
        assertEquals(
            listOf("Alegría", "Risa", "Sorpresa", "Enojo", "Tristeza"),
            ReactionType.entries.map { it.label }
        )

        val base = ArcanaGameEngine.startNewGame(makePlayers(4, botFromIndex = 1), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(9))
        val now = 100_000L

        // Within cooldown -> NEVER emits
        val blockedByCooldown = BotReactionPolicy.maybePickReaction(
            prev = base,
            next = base.copy(phase = GamePhase.FINISHED, winnerId = "p2"),
            lastGlobalBotReactionMs = now - 2_000L,
            nowMs = now,
            random = Random(1)
        )
        assertNull("Los bots no deben reaccionar durante el enfriamiento global", blockedByCooldown)

        // Low ambient rate across 200 neutral transitions (must NOT spam every turn!)
        var count = 0
        for (i in 0 until 200) {
            val ev = BotReactionPolicy.maybePickReaction(
                prev = base,
                next = base,
                lastGlobalBotReactionMs = 0L,
                nowMs = now + i * 20_000L,
                random = Random(100 + i)
            )
            if (ev != null) {
                count++
                assertTrue("Solo los bots pueden emitir reacciones de bot", ev.playerId != "p1")
            }
        }
        assertTrue("La frecuencia ambiental de bots debe ser baja (< 25%), fue $count/200", count < 50)
    }

    // 10. Bot animation sequence: when bot draws then plays a drawn card, ALL DRAW steps strictly precede PLAY!
    @Test
    fun botTurnStepsStrictlyOrderDrawBeforePlay() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(3, botFromIndex = 0), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(10))
        val top = numericCard("top", CardColor.ROJO, 7)
        val unplayable = numericCard("b1_u", CardColor.AZUL, 1)
        val playableDraw = numericCard("draw_hit", CardColor.ROJO, 3)
        val state = withHandAndTop(
            base = base,
            currentIndex = 0, // bot p1
            top = top,
            hands = mapOf(
                "p1" to listOf(unplayable, numericCard("b1_u2", CardColor.VERDE, 2)),
                "p2" to listOf(numericCard("p2_a", CardColor.AMARILLO, 5)),
                "p3" to listOf(numericCard("p3_a", CardColor.AMARILLO, 6))
            ),
            drawPile = listOf(playableDraw, numericCard("draw_extra", CardColor.AZUL, 4))
        )

        val steps = ArcanaBotEngine.performBotTurnSteps(state, random = Random(10))
        assertTrue("El bot debe devolver al menos 2 pasos (robo -> lanzamiento)", steps.size >= 2)
        assertEquals(ArcanaBotEngine.BotStepKind.DRAW, steps.first().kind)
        assertEquals(ArcanaBotEngine.BotStepKind.PLAY, steps.last().kind)
        val firstPlayIdx = steps.indexOfFirst { it.kind == ArcanaBotEngine.BotStepKind.PLAY }
        assertTrue(steps.take(firstPlayIdx).all { it.kind == ArcanaBotEngine.BotStepKind.DRAW })
        assertEquals("Después del paso DRAW el bot debe haber recibido la carta en su mano", 3, steps.first().state.players[0].hand.size)
        assertEquals(playableDraw.id, steps.last().state.topDiscard?.id)
    }
}
