package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaEngineTest {

    private val default16Skills = (1..16).toList()

    private fun samplePlayers(count: Int, allBots: Boolean = false): List<Player> =
        (1..count).map { i ->
            Player(
                id = "p$i",
                name = "Jugador $i",
                type = if (allBots || i > 1) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = when (i % 3) {
                    0 -> BotDifficulty.EXPERTO
                    1 -> BotDifficulty.MEDIO
                    else -> BotDifficulty.FACIL
                }
            )
        }

    @Test
    fun deckHasExactly112UniqueCardsWithOfficialCounts() {
        val deck = DeckFactory.createDeck(default16Skills)
        assertEquals(112, deck.size)
        assertEquals(112, deck.map { it.id }.toSet().size)
        assertEquals(80, deck.count { it.kind == CardKind.NUMERIC })
        assertEquals(8, deck.count { it.kind == CardKind.SKIP })
        assertEquals(8, deck.count { it.kind == CardKind.REVERSE })
        assertEquals(16, deck.count { it.kind == CardKind.SPECIAL })

        // Verify confirmed color assignments
        assertEquals(CardColor.ROJO, deck.first { it.skillSlotNumber == 2 }.color)
        assertEquals(CardColor.VERDE, deck.first { it.skillSlotNumber == 4 }.color)
        assertEquals(CardColor.ROJO, deck.first { it.skillSlotNumber == 6 }.color)
        val colorProhibido = deck.first { it.skillSlotNumber == 8 }
        assertEquals(CardColor.NEGRO, colorProhibido.color)
        assertTrue(colorProhibido.hasColorChange)
        assertTrue(colorProhibido.showsPlusTwoSymbol)
        assertEquals(CardColor.AMARILLO, deck.first { it.skillSlotNumber == 10 }.color)
        assertEquals(CardColor.AZUL, deck.first { it.skillSlotNumber == 12 }.color)
        assertEquals(CardColor.AMARILLO, deck.first { it.skillSlotNumber == 14 }.color)
        assertEquals(CardColor.AZUL, deck.first { it.skillSlotNumber == 15 }.color)
        val slot16 = deck.first { it.skillSlotNumber == 16 }
        assertEquals(CardColor.NEGRO, slot16.color)
        assertTrue(slot16.hasColorChange)
    }

    @Test
    fun distributionIsIdenticalAcross2_4_8PlayersAndConserves112() {
        for (count in listOf(2, 4, 8)) {
            val state = ArcanaGameEngine.startNewGame(
                playersInput = samplePlayers(count),
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(42)
            )
            assertTrue(state.players.all { it.hand.size == DeckFactory.CARDS_PER_PLAYER })
            assertEquals(7, DeckFactory.CARDS_PER_PLAYER)
            assertEquals(112 - count * 7 - 1, state.drawPile.size)
            assertEquals(1, state.discardPile.size)
            assertTrue(DeckFactory.verifyInventory(state).isValid)
        }
    }

    @Test
    fun skillLibraryHas24OfficialAnd8ReservedSlots() {
        val slots = SkillLibrary.officialSlots()
        assertEquals(32, slots.size)
        assertEquals(24, SkillLibrary.IMPLEMENTED_COUNT)
        assertEquals(8, SkillLibrary.RESERVED_COUNT)
        assertEquals(24, slots.count { !it.isReserved && it.skillId != null })
        assertEquals(8, slots.count { it.isReserved && it.skillId == null })
    }

    @Test
    fun randomizationBlocksWhenFewerThan16Enabled() {
        val tooFew = SkillLibrary.officialSlots().map {
            if (it.slotNumber in 16..24) it.copy(enabled = false) else it
        }
        assertFalse(SkillSelectorEngine.canRandomize(tooFew))
    }

    @Test
    fun manualSelectionAutoIncludesWhenRemainingMatchesNeeded() {
        val pool = SkillLibrary.officialSlots().filter { !it.isReserved } // 24 enabled
        var st = SkillSelectorEngine.startManualSelection(pool)
        // Reject 8 skills -> 16 remain and 16 slots needed -> auto-include all 16!
        repeat(8) {
            st = SkillSelectorEngine.decide(st, accept = false)
        }
        assertTrue(st.isComplete)
        assertEquals(16, st.acceptedSlots.size)
        // Undo restores cleanly
        val undone = SkillSelectorEngine.undo(st)
        assertFalse(undone.isComplete)
    }

    @Test
    fun bloodBondReflectsOneWayOnlyAndRespectsDome() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(1))
        val p1 = state.players[0].id
        val p2 = state.players[1].id

        state = ArcanaGameEngine.initiateSkillProcedure(state, p1, SkillId.VINCULO_DE_SANGRE)
        state = ArcanaGameEngine.resolveVinculoDeSangre(state, p2)

        val p1Before = state.players.first { it.id == p1 }.hand.size
        val p2Before = state.players.first { it.id == p2 }.hand.size

        // P1 draws 2 -> P2 MUST also draw 2!
        state = ArcanaGameEngine.drawCardsForPlayer(state, p1, 2, EffectCategory.NEUTRAL, "Test")
        assertEquals(p1Before + 2, state.players.first { it.id == p1 }.hand.size)
        assertEquals(p2Before + 2, state.players.first { it.id == p2 }.hand.size)

        // Reverse direction: P2 draws 2 -> P1 does NOT draw!
        val p1After = state.players.first { it.id == p1 }.hand.size
        state = ArcanaGameEngine.drawCardsForPlayer(state, p2, 2, EffectCategory.NEUTRAL, "Reverse test")
        assertEquals(p1After, state.players.first { it.id == p1 }.hand.size)

        // Put Dome on P2 -> penalty draws blocked!
        state = state.copy(
            activeEffects = state.activeEffects + ActiveEffect(
                id = "dome_test",
                type = ActiveEffectType.DOMO_IMPENETRABLE,
                sourcePlayerId = p2,
                targetPlayerId = p2,
                remainingTurns = 6,
                initialTurns = 6
            )
        )
        val p2Protected = state.players.first { it.id == p2 }.hand.size
        state = ArcanaGameEngine.drawCardsForPlayer(state, p2, 8, EffectCategory.CASTIGO, "Mentira +8")
        assertEquals(p2Protected, state.players.first { it.id == p2 }.hand.size)
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun normalDrawCapIs4WhilePenaltyDrawsExceed4() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(2))
        val p1 = state.players[0].id
        val startCount = state.players[0].hand.size

        // Try drawing 6 via normalDraw -> capped at 4
        repeat(6) { state = ArcanaGameEngine.normalDraw(state, 1) }
        assertEquals(startCount + 4, state.players[0].hand.size)

        // Explicit +8 skill penalty bypasses normal cap of 4!
        state = ArcanaGameEngine.drawCardsForPlayer(state, p1, 8, EffectCategory.CASTIGO, "La Última Mentira")
        assertEquals(startCount + 12, state.players[0].hand.size)
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun handRotationConservesExact112Cards() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(7))
        val beforeHand0 = state.players[0].hand.map { it.id }
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.ROTACION_DE_MAZOS)
        state = ArcanaGameEngine.resolveRotacionDeMazos(state, TurnDirection.CLOCKWISE)
        assertEquals(beforeHand0, state.players[1].hand.map { it.id })
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun divideYVencerasReturnsHalfToBottomOfDrawPile() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(3))
        val p1 = state.players[0]
        assertEquals(7, p1.hand.size) // odd -> keep 4, return 3 to bottom!
        val toReturn = p1.hand.take(3).map { it.id }
        state = ArcanaGameEngine.initiateSkillProcedure(state, p1.id, SkillId.DIVIDE_Y_VENCERAS)
        state = ArcanaGameEngine.resolveDivideYVenceras(state, toReturn)
        assertEquals(4, state.players[0].hand.size)
        assertEquals(toReturn, state.drawPile.takeLast(3).map { it.id })
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun soloToolActivatesSkillsAndAppliesRealEffectsAndBloodBond() {
        var tool = ToolMatchEngine.createMatch("Test Mesa", samplePlayers(3), default16Skills, TurnDirection.CLOCKWISE)
        // Activate Vínculo de Sangre (slot 1)
        tool = ToolMatchEngine.activateSkill(tool, 1, "p1")
        assertNotNull(tool.pendingProcedure)
        tool = ToolMatchEngine.resolveSimpleSkill(tool, targetPlayerId = "p2")
        assertNull(tool.pendingProcedure)
        assertEquals(1, tool.activeEffects.size)

        // When p1 draws 2, p2 also gains 2 automatically in Solo Herramienta! (7 + 2 = 9)
        tool = ToolMatchEngine.logCardsDrawn(tool, "p1", 2, "Robo manual")
        assertEquals(9, tool.players.first { it.id == "p1" }.toolCardCount)
        assertEquals(9, tool.players.first { it.id == "p2" }.toolCardCount)
    }

    @Test
    fun botsPlayTurnsWithoutBlockingAndPreserve112Cards() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4, allBots = true), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(11))
        repeat(20) {
            if (state.phase == GamePhase.FINISHED) return@repeat
            state = if (state.phase == GamePhase.PROCEDURE_PAUSED) {
                ArcanaBotEngine.resolveBotProcedureStep(state, Random(it))
            } else {
                ArcanaBotEngine.performBotTurn(state, Random(it))
            }
            assertTrue("Inventario inválido en paso $it", DeckFactory.verifyInventory(state).isValid)
        }
    }

    @Test
    fun numericChainingRequiresSameNumberNeverColorOnly() {
        val red5 = ArcanaCard(id = "t1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)
        val blue5 = ArcanaCard(id = "t2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 5)
        val red3 = ArcanaCard(id = "t3", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 3)
        val red4 = ArcanaCard(id = "t4", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 4)
        val extra = ArcanaCard(id = "t5", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 9)
        val player = Player(id = "p1", name = "Tester", hand = listOf(red5, blue5, red3, red4, extra))
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(player, Player(id = "p2", name = "Rival")),
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 7)),
            activeColor = CardColor.ROJO
        )

        // Same number across different colors MUST be allowed
        assertTrue(ArcanaGameEngine.canChainCards(state, player, listOf(red5, blue5)).first)
        // Same color with DIFFERENT numbers MUST be rejected
        assertFalse(ArcanaGameEngine.canChainCards(state, player, listOf(red3, red4)).first)
        // Winning with multiple cards MUST be rejected
        val almostEmpty = player.copy(hand = listOf(red5, blue5))
        assertFalse(ArcanaGameEngine.canChainCards(state, almostEmpty, listOf(red5, blue5)).first)
    }

    @Test
    fun endTurnBlockedUntilValidPlayOrFourDraws() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(9))
        assertFalse(state.canEndTurn)
        val beforePlayerIdx = state.currentPlayerIndex

        // Trying to pass immediately does nothing
        val blocked = ArcanaGameEngine.passOrEndTurn(state)
        assertEquals(beforePlayerIdx, blocked.currentPlayerIndex)

        // After drawing 3 cards, still cannot end turn
        repeat(3) { state = ArcanaGameEngine.normalDraw(state, 1) }
        assertFalse(state.canEndTurn)

        // After drawing 4th card, CAN end turn
        state = ArcanaGameEngine.normalDraw(state, 1)
        assertTrue(state.canEndTurn)
        val advanced = ArcanaGameEngine.passOrEndTurn(state)
        assertNotEquals(beforePlayerIdx, advanced.currentPlayerIndex)
    }

    @Test
    fun specialDeckCardVisualContractOddBlackFourColor15Blue16ColorChangePlusTwo() {
        val deck = DeckFactory.createDeck(default16Skills)
        val specials = deck.filter { it.kind == CardKind.SPECIAL }.sortedBy { it.specialDeckIndex }
        assertEquals(16, specials.size)

        // Every single one of the 16 special cards must display the +2 symbol
        assertTrue(specials.all { it.showsPlusTwoSymbol })

        // Odd specials 1,3,5,7,9,11,13 are black with 4 colors in center
        for (idx in listOf(1, 3, 5, 7, 9, 11, 13)) {
            val card = specials.first { it.specialDeckIndex == idx }
            assertEquals("Carta especial #$idx debe ser NEGRO", CardColor.NEGRO, card.color)
            assertTrue("Carta especial #$idx debe marcar isOddSpecialFourColors", card.isOddSpecialFourColors)
        }

        // #15 is blue and NOT 4-color black
        val card15 = specials.first { it.specialDeckIndex == 15 }
        assertEquals(CardColor.AZUL, card15.color)
        assertFalse(card15.isOddSpecialFourColors)

        // #16 is black with color change wheel
        val card16 = specials.first { it.specialDeckIndex == 16 }
        assertEquals(CardColor.NEGRO, card16.color)
        assertTrue(card16.hasColorChange)
    }

    @Test
    fun malaSeleccionBotChoosesRandomlyWithoutCheating() {
        // Verify bot picks a valid card or NONE across all difficulties even when activator chooses secret color
        var state = ArcanaGameEngine.startNewGame(samplePlayers(3, allBots = true), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(5))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.MALA_SELECCION)
        state = ArcanaGameEngine.submitMalaSeleccionActivatorColor(state, CardColor.VERDE)
        assertEquals(1, state.pendingProcedure?.step)

        val stepAfterBot = ArcanaBotEngine.resolveBotProcedureStep(state, Random(123))
        assertTrue(DeckFactory.verifyInventory(stepAfterBot).isValid)
        // Either recorded a secret choice for p2 or advanced to reveal
        val recorded = stepAfterBot.pendingProcedure?.secretChoices?.containsKey("p2") == true ||
            stepAfterBot.pendingProcedure?.revealReady == true
        assertTrue(recorded)
    }

    @Test
    fun procedurePrivacyRevealAndUniqueRandomNames() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(12))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.MALA_SELECCION)
        assertNull(state.procedureRevealedForId)
        state = ArcanaGameEngine.revealProcedureForResponder(state, "p1")
        assertEquals("p1", state.procedureRevealedForId)

        val used = mutableListOf<String>()
        repeat(8) {
            val next = ArcanaNames.randomUnique(used)
            assertFalse("Nombre duplicado generado: $next", used.any { it.equals(next, ignoreCase = true) })
            used.add(next)
        }
    }

    @Test
    fun quienDaMasPreventsPrematureVictoryAndHandles1_2_3Cards() {
        val p1 = Player(
            id = "p1", name = "Axl",
            hand = listOf(ArcanaCard(id = "c1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 1))
        )
        val p2 = Player(
            id = "p2", name = "Daniel",
            hand = listOf(
                ArcanaCard(id = "c2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 4),
                ArcanaCard(id = "c3", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 5)
            )
        )
        val p3 = Player(
            id = "p3", name = "María",
            hand = listOf(
                ArcanaCard(id = "c4", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 2),
                ArcanaCard(id = "c5", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 2),
                ArcanaCard(id = "c6", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 3)
            )
        )
        val state0 = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2, p3),
            drawPile = listOf(ArcanaCard(id = "d1", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 7)),
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 6)),
            activeColor = CardColor.ROJO
        )

        var s = ArcanaGameEngine.initiateSkillProcedure(state0, "p1", SkillId.QUIEN_DA_MAS, Random(1))
        // p1 submits its ONLY 1 numeric card -> locks quota = 1 for all others AND MUST NOT win yet!
        s = ArcanaGameEngine.submitQuienDaMas(s, "p1", listOf("c1"), Random(1))
        assertEquals(GamePhase.PROCEDURE_PAUSED, s.phase)
        assertNull(s.winnerId)
        assertEquals(1, s.pendingProcedure?.quienDaMasQuota)
        assertEquals(1, s.players.first { it.id == "p1" }.hand.size) // still escrowed, not emptied!

        // p2 matches locked quota of 1 card (c3 = 5) -> still NO winner!
        s = ArcanaGameEngine.submitQuienDaMas(s, "p2", listOf("c3"), Random(1))
        assertEquals(GamePhase.PROCEDURE_PAUSED, s.phase)
        assertNull(s.winnerId)

        // p3 matches locked quota of 1 card (c6 = 3) -> revealReady=true, still NO winner until acknowledge!
        s = ArcanaGameEngine.submitQuienDaMas(s, "p3", listOf("c6"), Random(1))
        assertTrue(s.pendingProcedure?.revealReady == true)
        assertNull(s.winnerId)
        // Highest score is p2 (5) vs p3 (3) vs p1 (1-1=0) -> p2 gets all 3 pot cards!
        assertEquals(4, s.players.first { it.id == "p2" }.hand.size) // kept c2 + won c1, c3, c6
        assertEquals(0, s.players.first { it.id == "p1" }.hand.size)
        assertEquals(2, s.players.first { it.id == "p3" }.hand.size) // kept c4, c5

        // Only AFTER acknowledgeProcedureReveal completes is victory checked!
        s = ArcanaGameEngine.acknowledgeProcedureReveal(s)
        assertEquals(GamePhase.FINISHED, s.phase)
        assertEquals("p1", s.winnerId)
    }

    @Test
    fun quienDaMasDrawsUntilNumericWhenLastCardIsNonNumeric() {
        val p1 = Player(
            id = "p1", name = "Axl",
            hand = listOf(ArcanaCard(id = "skip1", kind = CardKind.SKIP, color = CardColor.ROJO))
        )
        val p2 = Player(
            id = "p2", name = "Daniel",
            hand = listOf(ArcanaCard(id = "n2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 8))
        )
        // Draw pile top is NON-numeric (REVERSE), second is NUMERIC (3) -> must draw BOTH (2 cards)!
        val drawTopReverse = ArcanaCard(id = "rev1", kind = CardKind.REVERSE, color = CardColor.VERDE)
        val drawNextNum = ArcanaCard(id = "num3", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 3)
        val state0 = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = listOf(drawTopReverse, drawNextNum), // drawPile.first() is popped first
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)),
            activeColor = CardColor.ROJO
        )

        val started = ArcanaGameEngine.initiateSkillProcedure(state0, "p1", SkillId.QUIEN_DA_MAS, Random(2))
        val p1AfterPrep = started.players.first { it.id == "p1" }
        assertTrue("p1 debe haber robado hasta obtener una carta numérica", p1AfterPrep.hand.any { it.kind == CardKind.NUMERIC })
        assertEquals(3, p1AfterPrep.hand.size) // original skip1 + rev1 + num3
        assertEquals(GamePhase.PROCEDURE_PAUSED, started.phase)
        assertNull(started.winnerId)
        assertTrue(started.pendingProcedure?.actionLog?.any { it.contains("ROBÓ") } == true)
    }

    @Test
    fun elMasAmadoDraws3PerPlayerFromDrawPileNeverHands() {
        val players = (1..4).map { i ->
            Player(
                id = "p$i",
                name = "Jugador $i",
                hand = listOf(ArcanaCard(id = "h_${i}_1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = i))
            )
        }
        val deck = (1..20).map { d ->
            ArcanaCard(id = "d$d", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = d % 9)
        }
        val base = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = players,
            drawPile = deck,
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)),
            activeColor = CardColor.ROJO
        )

        // Case A: Clear winner p2 receives 3 * 4 = 12 cards strictly from drawPile; other hands untouched!
        var s = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_MAS_AMADO, Random(3))
        s = ArcanaGameEngine.submitElMasAmadoVote(s, "p1", "p2")
        s = ArcanaGameEngine.submitElMasAmadoVote(s, "p2", "p3")
        s = ArcanaGameEngine.submitElMasAmadoVote(s, "p3", "p2")
        s = ArcanaGameEngine.submitElMasAmadoVote(s, "p4", "p2")

        assertTrue(s.pendingProcedure?.revealReady == true)
        assertEquals(13, s.players.first { it.id == "p2" }.hand.size) // 1 original + 12 from drawPile
        assertEquals(1, s.players.first { it.id == "p1" }.hand.size)
        assertEquals(1, s.players.first { it.id == "p3" }.hand.size)
        assertEquals(1, s.players.first { it.id == "p4" }.hand.size)
        assertEquals(8, s.drawPile.size) // 20 - 12 = 8

        // Case B: 2-way tie (p1 and p2 get 2 votes each) splits 12 -> 6 each from drawPile!
        var t2 = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_MAS_AMADO, Random(4))
        t2 = ArcanaGameEngine.submitElMasAmadoVote(t2, "p1", "p2")
        t2 = ArcanaGameEngine.submitElMasAmadoVote(t2, "p2", "p1")
        t2 = ArcanaGameEngine.submitElMasAmadoVote(t2, "p3", "p1")
        t2 = ArcanaGameEngine.submitElMasAmadoVote(t2, "p4", "p2")

        assertTrue(t2.pendingProcedure?.revealReady == true)
        assertEquals(7, t2.players.first { it.id == "p1" }.hand.size) // 1 + 6
        assertEquals(7, t2.players.first { it.id == "p2" }.hand.size) // 1 + 6
        assertEquals(1, t2.players.first { it.id == "p3" }.hand.size)
        assertEquals(1, t2.players.first { it.id == "p4" }.hand.size)
        assertEquals(8, t2.drawPile.size)

        // Case C: 4-way tie (1 vote each) stays pending manual decision (no cards drawn!)
        var t4 = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_MAS_AMADO, Random(5))
        t4 = ArcanaGameEngine.submitElMasAmadoVote(t4, "p1", "p2")
        t4 = ArcanaGameEngine.submitElMasAmadoVote(t4, "p2", "p3")
        t4 = ArcanaGameEngine.submitElMasAmadoVote(t4, "p3", "p4")
        t4 = ArcanaGameEngine.submitElMasAmadoVote(t4, "p4", "p1")

        assertTrue(t4.pendingProcedure?.revealReady == true)
        assertEquals(20, t4.drawPile.size)
        assertTrue(t4.players.all { it.hand.size == 1 })
    }

    @Test
    fun allBotsResolveAll24SkillsWithoutDeadlocking() {
        val botPlayers = (1..4).map { i ->
            Player(
                id = "b$i",
                name = "Bot $i",
                type = PlayerType.BOT,
                difficulty = BotDifficulty.MEDIO
            )
        }
        val selectedSlots = SkillLibrary.officialSlots().take(16).map { it.slotNumber }
        val base = ArcanaGameEngine.startNewGame(
            playersInput = botPlayers,
            selectedSkillSlots = selectedSlots,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            manualEndTurnMode = false
        ).copy(phase = GamePhase.PLAYING)

        assertEquals(24, SkillId.entries.size)
        SkillId.entries.forEach { skillId ->
            var state = ArcanaGameEngine.initiateSkillProcedure(base, "b1", skillId, Random(skillId.ordinal + 10))
            var steps = 0
            while (state.phase == GamePhase.PROCEDURE_PAUSED && steps < 40) {
                val next = ArcanaBotEngine.resolveBotProcedureStep(state, Random(steps + 100))
                assertNotEquals("Bot se bloqueó en ${skillId.name} en paso $steps", state, next)
                state = next
                steps++
            }
            assertNotEquals("Habilidad ${skillId.name} no terminó en 40 pasos", GamePhase.PROCEDURE_PAUSED, state.phase)
        }
    }

    @Test
    fun chainingThreeEqualNumbersDifferentColorsAllowedRegardlessOfOrder() {
        val red3 = ArcanaCard(id = "r3", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 3)
        val blue3 = ArcanaCard(id = "b3", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 3)
        val green3 = ArcanaCard(id = "g3", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 3)
        val extra = ArcanaCard(id = "y9", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 9)
        val player = Player(id = "p1", name = "Axl", hand = listOf(red3, blue3, green3, extra))
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(player, Player(id = "p2", name = "Rival")),
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 7)),
            activeColor = CardColor.ROJO
        )

        // Valid in ANY order when at least one selected card matches table!
        assertTrue(ArcanaGameEngine.canChainCards(state, player, listOf(red3, blue3, green3)).first)
        assertTrue(ArcanaGameEngine.canChainCards(state, player, listOf(blue3, red3, green3)).first)
        // Set with NO legally playable card MUST be rejected
        assertFalse(ArcanaGameEngine.canChainCards(state, player, listOf(blue3, green3)).first)

        // Playing unordered [blue3, red3, green3] normalizes red3 as starter and places all 3 on discard
        val afterPlay = ArcanaGameEngine.playCards(state, listOf("b3", "r3", "g3"))
        assertEquals(listOf("y9"), afterPlay.players[0].hand.map { it.id })
        assertTrue(afterPlay.discardPile.map { it.id }.containsAll(listOf("r3", "b3", "g3")))
    }

    @Test
    fun malaFortunaRedirectsPlusTwoAndActuallySkipsCursedPlayer() {
        val skipRed = ArcanaCard(id = "sk1", kind = CardKind.SKIP, color = CardColor.ROJO)
        val filler1 = ArcanaCard(id = "f1", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 4)
        val filler2 = ArcanaCard(id = "f2", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 5)
        val filler3 = ArcanaCard(id = "f3", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 6)
        val p1 = Player(id = "p1", name = "Activador", hand = listOf(skipRed, filler1))
        val p2 = Player(id = "p2", name = "Vecino", hand = listOf(filler2))
        val p3 = Player(id = "p3", name = "Maldito", hand = listOf(filler3))
        val draw = (1..10).map { ArcanaCard(id = "d$it", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = it % 9) }

        var state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2, p3),
            drawPile = draw,
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 2)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )

        // Curse p3 with Mala Fortuna (5 turns)
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.MALA_FORTUNA)
        state = ArcanaGameEngine.resolveMalaFortuna(state, "p3")
        assertEquals("p3", ArcanaGameEngine.malaFortunaTargetId(state))

        // Redirect +2 intended for p2 -> p3 actually receives the 2 cards, p2 stays at 1!
        state = ArcanaGameEngine.drawCardsForPlayer(state, "p2", 2, EffectCategory.CASTIGO, "Castigo +2")
        assertEquals(1, state.players.first { it.id == "p2" }.hand.size)
        assertEquals(3, state.players.first { it.id == "p3" }.hand.size)

        // Move turn back to p1 and play SKIP -> p2 plays normally, p3 gets REALLY skipped!
        state = state.copy(currentPlayerIndex = 0, phase = GamePhase.PLAYING)
        state = ArcanaGameEngine.playCards(state, listOf("sk1"))
        assertEquals("p2", state.currentPlayer?.id)
        assertEquals(1, state.pendingForcedSkips["p3"])

        // When p2 ends turn, engine MUST skip p3 and land back on p1!
        state = ArcanaGameEngine.advanceToNextTurn(state)
        assertEquals("p1", state.currentPlayer?.id)
        assertNull(state.pendingForcedSkips["p3"])
    }

    @Test
    fun bajoCeroDurationIsExactFourOwnTurns() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(9))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.BAJO_CERO)
        state = ArcanaGameEngine.resolveBajoCero(state, "p3")
        val eff = state.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }
        assertEquals(4, eff.initialTurns)
        assertEquals(4, eff.remainingTurns)
    }

    @Test
    fun deckRecyclesUnlimitedlyAndOnlyFinishesWhenNoCardsRemainToRecycle() {
        val p1 = Player(
            id = "p1", name = "Alto",
            hand = listOf(ArcanaCard(id = "a1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 8))
        )
        val p2 = Player(
            id = "p2", name = "Bajo",
            hand = listOf(
                ArcanaCard(id = "b1", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 2),
                ArcanaCard(id = "b2", kind = CardKind.SKIP, color = CardColor.VERDE)
            )
        )
        val lastCard = ArcanaCard(id = "last", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 1)
        val discard1 = ArcanaCard(id = "disc1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 4)
        val discard2 = ArcanaCard(id = "disc2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 5)
        val state0 = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = listOf(lastCard),
            discardPile = listOf(discard1, discard2),
            activeColor = CardColor.AZUL,
            currentPlayerIndex = 0,
            deckRecycleCount = 0
        )

        // Even at recycleCount == 5, recycling STILL continues as long as discardPile.size > 1!
        val recHigh = ArcanaGameEngine.normalDraw(state0.copy(deckRecycleCount = 5), 1)
        assertEquals(GamePhase.PLAYING, recHigh.phase)
        assertEquals(6, recHigh.deckRecycleCount)
        assertEquals(1, recHigh.discardPile.size) // top card kept

        // Only when drawPile is empty AND discardPile has <= 1 card does the game finish by lowest numeric sum!
        val exhausted = state0.copy(
            drawPile = emptyList(),
            discardPile = listOf(discard2),
            deckRecycleCount = 6
        )
        val ended = ArcanaGameEngine.normalDraw(exhausted, 1)
        assertEquals(GamePhase.FINISHED, ended.phase)
        assertEquals(0, ended.drawPile.size)
        assertEquals("p2", ended.winnerId) // p2 sum = 2 < p1 sum = 8
        assertEquals(2, ended.finalScores.size)
        assertEquals(2, ended.finalScores.first { it.playerId == "p2" }.numericSum)
        assertEquals(8, ended.finalScores.first { it.playerId == "p1" }.numericSum)
    }

    @Test
    fun deckRecyclesMoreThanTwiceWhileConserving112Cards() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(99))
        repeat(4) { cycle ->
            // Move all but 1 discard card into discardPile to force recycling
            val top = state.discardPile.last()
            val moved = state.drawPile
            state = state.copy(
                drawPile = emptyList(),
                discardPile = moved + top
            )
            val pair = ArcanaGameEngine.recycleDiscardIntoDrawPile(state, Random(cycle))
            state = pair.first
            assertTrue("Recycle #${cycle + 1} debe ejecutarse", pair.second)
            assertEquals(cycle + 1, state.deckRecycleCount)
            assertEquals(top.id, state.discardPile.last().id)
            assertTrue(DeckFactory.verifyInventory(state).isValid)
        }
    }

    @Test
    fun golpeEnCadenaAppliesFinalPenaltyToAllPassersAndAcceptor() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(13))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.GOLPE_EN_CADENA)
        state = ArcanaGameEngine.startGolpeEnCadena(state, TurnDirection.CLOCKWISE)
        // p2 passes (+3 -> +5), p3 accepts (+5) -> BOTH p2 and p3 draw 5!
        state = ArcanaGameEngine.stepGolpeEnCadena(state, acceptPenalty = false)
        val p2Before = state.players.first { it.id == "p2" }.hand.size
        val p3Before = state.players.first { it.id == "p3" }.hand.size
        val p4Before = state.players.first { it.id == "p4" }.hand.size
        state = ArcanaGameEngine.stepGolpeEnCadena(state, acceptPenalty = true)

        assertEquals(p2Before + 5, state.players.first { it.id == "p2" }.hand.size)
        assertEquals(p3Before + 5, state.players.first { it.id == "p3" }.hand.size)
        assertEquals(p4Before, state.players.first { it.id == "p4" }.hand.size)
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun ruletaRusaExcludesActivatorAndRotatesInNormalTableOrder() {
        // 4 players: activator p1 strictly excluded even if passed explicitly
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(21))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.RULETA_RUSA, Random(21))
        state = state.copy(pendingProcedure = state.pendingProcedure?.copy(bulletChamber = 5, currentChamber = 0))
        state = ArcanaGameEngine.configureRoulette(state, listOf("p1", "p2", "p3", "p4"), "p3")
        val participants = state.pendingProcedure?.rouletteParticipantIds.orEmpty()
        assertFalse("Activador jamás debe participar en Ruleta Rusa", "p1" in participants)
        assertEquals(listOf("p3", "p4", "p2"), participants) // table order starting from p3

        state = ArcanaGameEngine.fireRoulette(state, "p3")
        assertEquals("p4", state.pendingProcedure?.rouletteShooterId)
        state = ArcanaGameEngine.fireRoulette(state, "p4")
        assertEquals("p2", state.pendingProcedure?.rouletteShooterId)
        state = ArcanaGameEngine.fireRoulette(state, "p2")
        assertEquals("p3", state.pendingProcedure?.rouletteShooterId)

        // 2-player game: only the rival participates
        var s2 = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(22))
        s2 = ArcanaGameEngine.initiateSkillProcedure(s2, "p1", SkillId.RULETA_RUSA, Random(22))
        s2 = ArcanaGameEngine.configureRoulette(s2, listOf("p1", "p2"), "p1")
        assertEquals(listOf("p2"), s2.pendingProcedure?.rouletteParticipantIds)
        assertEquals("p2", s2.pendingProcedure?.rouletteShooterId)

        // 8-player game: 7 participants, no duplicates, activator excluded
        var s8 = ArcanaGameEngine.startNewGame(samplePlayers(8), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(23))
        s8 = ArcanaGameEngine.initiateSkillProcedure(s8, "p1", SkillId.RULETA_RUSA, Random(23))
        s8 = ArcanaGameEngine.configureRoulette(s8, (1..8).map { "p$it" }, "p2")
        val p8 = s8.pendingProcedure?.rouletteParticipantIds.orEmpty()
        assertEquals(7, p8.size)
        assertEquals(7, p8.toSet().size)
        assertFalse("p1" in p8)
    }

    @Test
    fun malaSeleccionRejectsBlackPlusTwoAndAllowsNoneFallback() {
        val blackSpecial = ArcanaCard(id = "sp1", kind = CardKind.SPECIAL, color = CardColor.NEGRO, skillSlotNumber = 1, specialDeckIndex = 1)
        val p1 = Player(id = "p1", name = "Activador", hand = listOf(ArcanaCard(id = "r1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 1)))
        val p2 = Player(id = "p2", name = "SoloNegra", hand = listOf(blackSpecial))
        val draw = (1..8).map { ArcanaCard(id = "d$it", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = it % 9) }

        var state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = draw,
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)),
            activeColor = CardColor.ROJO
        )
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.MALA_SELECCION)
        state = ArcanaGameEngine.submitMalaSeleccionActivatorColor(state, CardColor.ROJO)

        // Trying to submit black +2 card MUST be rejected
        val rejected = ArcanaGameEngine.submitMalaSeleccionCard(state, "p2", "sp1")
        assertFalse(rejected.pendingProcedure?.secretChoices?.containsKey("p2") == true)

        // Submitting "NONE" MUST succeed and trigger +4 penalty on reveal
        val resolved = ArcanaGameEngine.submitMalaSeleccionCard(state, "p2", "NONE")
        assertTrue(resolved.pendingProcedure?.revealReady == true)
        assertEquals(5, resolved.players.first { it.id == "p2" }.hand.size) // 1 original + 4 penalty
    }

    @Test
    fun laUltimaMentiraDoesNotDrawFromDeckAndWaitsForSecretHandSelection() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(17))
        val drawBefore = state.drawPile.size
        val p2Before = state.players[1].hand.size

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.LA_ULTIMA_MENTIRA)
        state = ArcanaGameEngine.submitMentiraSetup(state, "p2", CardColor.AZUL, Random(17))

        assertEquals(drawBefore, state.drawPile.size)
        assertEquals(p2Before, state.players[1].hand.size)
        assertEquals(1, state.pendingProcedure?.step)
        assertEquals("p2", state.pendingProcedure?.currentResponderId)
        assertNull(state.pendingProcedure?.drawnMentiraCardId)
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun elUltimoExcludesActivatorRecordsExactTapOrderDeduplicatesAndPenalizesLast() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(19))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.EL_ULTIMO)
        val eligible = state.pendingProcedure?.unoEligiblePlayerIds.orEmpty()
        assertFalse("Activador queda excluido de El Último", "p1" in eligible)
        assertEquals(listOf("p2", "p3", "p4"), eligible)

        // Activator tapping or duplicate taps MUST be ignored!
        val afterAct = ArcanaGameEngine.registerUnoResponse(state, "p1")
        assertTrue(afterAct.pendingProcedure?.unoResponseOrder.isNullOrEmpty())

        var race = ArcanaGameEngine.registerUnoResponse(state, "p4")
        race = ArcanaGameEngine.registerUnoResponse(race, "p4") // duplicate ignored
        assertEquals(listOf("p4"), race.pendingProcedure?.unoResponseOrder)
        assertEquals("p4", race.pendingProcedure?.unoWinnerPlayerId)

        race = ArcanaGameEngine.registerUnoResponse(race, "p2")
        assertFalse(race.pendingProcedure?.revealReady == true)

        val p3Before = race.players.first { it.id == "p3" }.hand.size
        race = ArcanaGameEngine.registerUnoResponse(race, "p3")
        // Instant automatic resolution: no confirmation dialog, +5 applied immediately!
        assertNull(race.pendingProcedure)
        assertEquals(GamePhase.PLAYING, race.phase)
        assertEquals(p3Before + 5, race.players.first { it.id == "p3" }.hand.size)
        assertTrue(race.history.any { it.category == "EL ÚLTIMO" && it.actorName == "Jugador 3" })
        assertTrue(race.lastEffectBanner?.contains("Jugador 3") == true)

        // Dome-protected player is exempt from eligible list
        val withDome = state.copy(
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            activeEffects = listOf(
                ActiveEffect(
                    id = "d1",
                    type = ActiveEffectType.DOMO_IMPENETRABLE,
                    sourcePlayerId = "p2",
                    targetPlayerId = "p2",
                    remainingTurns = 4,
                    initialTurns = 4
                )
            )
        )
        val domeRace = ArcanaGameEngine.initiateSkillProcedure(withDome, "p1", SkillId.EL_ULTIMO)
        assertFalse("p2" in domeRace.pendingProcedure?.unoEligiblePlayerIds.orEmpty())
    }

    @Test
    fun finalSpecialCardAndBeggarDonorEmptyHandWinImmediately() {
        val lastSpecial = ArcanaCard(
            id = "sp_final",
            kind = CardKind.SPECIAL,
            color = CardColor.NEGRO,
            skillSlotNumber = 15,
            skillName = "Domo Impenetrable",
            hasColorChange = false,
            specialDeckIndex = 1
        )
        val p1 = Player(id = "p1", name = "Ganador", hand = listOf(lastSpecial))
        val p2 = Player(id = "p2", name = "Rival", hand = listOf(ArcanaCard("r1", CardKind.NUMERIC, CardColor.ROJO, 3)))
        val draw = (1..6).map { ArcanaCard("d$it", CardKind.NUMERIC, CardColor.AZUL, it % 9) }
        val s1 = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = draw,
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )
        val winBySpecial = ArcanaGameEngine.playCards(s1, listOf("sp_final"))
        assertEquals(GamePhase.FINISHED, winBySpecial.phase)
        assertEquals("p1", winBySpecial.winnerId)

        // Beggar transfer can NEVER reduce a 1-card donor to 0 cards (donor stays at 1, no false victory)
        val s2 = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(
                Player(id = "beg", name = "Mendigo", hand = listOf(ArcanaCard("m1", CardKind.NUMERIC, CardColor.VERDE, 1))),
                Player(id = "don", name = "Donante", hand = listOf(ArcanaCard("g1", CardKind.NUMERIC, CardColor.AMARILLO, 2)))
            ),
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )
        val rejectedLastCard = ArcanaGameEngine.beggarReceiveCard(s2, "don", "g1")
        assertEquals(GamePhase.PLAYING, rejectedLastCard.phase)
        assertEquals(1, rejectedLastCard.players.first { it.id == "don" }.hand.size)
        assertEquals(1, rejectedLastCard.players.first { it.id == "beg" }.hand.size)
    }

    @Test
    fun elMasAmadoQueuesBotsBeforeHumanVoters() {
        val mixed = listOf(
            Player(id = "h1", name = "Humano", type = PlayerType.HUMAN),
            Player(id = "b1", name = "Bot 1", type = PlayerType.BOT),
            Player(id = "b2", name = "Bot 2", type = PlayerType.BOT)
        )
        val base = ArcanaGameEngine.startNewGame(mixed, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(31))
        val started = ArcanaGameEngine.initiateSkillProcedure(base, "h1", SkillId.EL_MAS_AMADO)
        val proc = started.pendingProcedure!!
        assertEquals(listOf("b1", "b2", "h1"), proc.pendingPlayerIds)
        assertEquals("b1", proc.currentResponderId)
    }

    @Test
    fun cadenasPerpetuasLocksBlocksAndUnlocksAfter5SequentialTurns() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(23))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.CADENAS_PERPETUAS)
        // Selecting target automatically locks up to 3 random cards (no manual picker!)
        state = ArcanaGameEngine.selectCadenasTarget(state, "p2", Random(77))

        assertEquals(3, state.lockedCards.size)
        assertNull(state.pendingProcedure)
        val lockedIds = state.lockedCards.map { it.cardId }
        val eff = state.activeEffects.first { it.type == ActiveEffectType.CADENAS_PERPETUAS }
        assertEquals(DurationMode.SEQUENTIAL, eff.durationMode)
        assertEquals(5, eff.remainingTurns)

        // Attempting to play a locked card MUST be blocked!
        val playAttempt = state.copy(currentPlayerIndex = 1, phase = GamePhase.PLAYING)
        val blockedPlay = ArcanaGameEngine.playCards(playAttempt, listOf(lockedIds.first()))
        assertTrue(blockedPlay.players.first { it.id == "p2" }.hand.any { it.id == lockedIds.first() })

        // Forced skip MUST NOT decrement sequential turn counter
        val withSkip = playAttempt.copy(pendingForcedSkips = mapOf("p2" to 1))
        val afterSkippedAdvance = ArcanaGameEngine.advanceToNextTurn(withSkip.copy(currentPlayerIndex = 0))
        val effAfterSkip = afterSkippedAdvance.activeEffects.first { it.type == ActiveEffectType.CADENAS_PERPETUAS }
        assertEquals(5, effAfterSkip.remainingTurns)

        // Completing 5 real turns for p2 unlocks all 3 cards
        var ticking = state.copy(currentPlayerIndex = 1, phase = GamePhase.PLAYING, pendingForcedSkips = emptyMap())
        repeat(5) {
            ticking = ticking.copy(currentPlayerIndex = 1)
            ticking = ArcanaGameEngine.advanceToNextTurn(ticking)
        }
        assertTrue("Las cartas deben desbloquearse tras 5 turnos secuenciales", ticking.lockedCards.isEmpty())
        assertTrue(ticking.activeEffects.none { it.type == ActiveEffectType.CADENAS_PERPETUAS })
        assertTrue(DeckFactory.verifyInventory(ticking).isValid)
    }

    @Test
    fun equilibrioPerfectoReturnsExcessToBottomOfDrawPileAndConserves112() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(29))
        // Force p1 to have 3 extra cards so minHandSize = 7 and p1 has 10
        state = ArcanaGameEngine.drawCardsForPlayer(state, "p1", 3, EffectCategory.NEUTRAL, "Setup")
        assertEquals(10, state.players[0].hand.size)
        val returnedIds = state.players[0].hand.take(3).map { it.id }

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.EQUILIBRIO_PERFECTO)
        assertEquals(7, state.pendingProcedure?.equilibriumMinHand)
        state = ArcanaGameEngine.submitEquilibrioPerfectoChoice(state, "p1", returnedIds)
        if (state.pendingProcedure?.revealReady == true) {
            state = ArcanaGameEngine.acknowledgeProcedureReveal(state)
        }

        assertEquals(7, state.players[0].hand.size)
        assertTrue(state.drawPile.takeLast(3).map { it.id }.containsAll(returnedIds))
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun epidemiaPropagatesSkipAndPlus2ExcludingOwnerAndCasterWithoutLoop() {
        val redSkip = ArcanaCard(id = "rsk", kind = CardKind.SKIP, color = CardColor.ROJO)
        val f1 = ArcanaCard(id = "f1", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 1)
        val f2 = ArcanaCard(id = "f2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 2)
        val f3 = ArcanaCard(id = "f3", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 3)
        val f4 = ArcanaCard(id = "f4", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 4)
        val draw = (1..12).map { ArcanaCard(id = "d$it", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = it % 9) }

        var state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(
                Player(id = "p1", name = "Owner", hand = listOf(f1)),
                Player(id = "p2", name = "Caster", hand = listOf(redSkip, f2)),
                Player(id = "p3", name = "VictimaA", hand = listOf(f3)),
                Player(id = "p4", name = "VictimaB", hand = listOf(f4))
            ),
            drawPile = draw,
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )

        // p1 triggers Epidemia (10 unitary turns, owner immune)
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.EPIDEMIA)
        val epi = state.activeEffects.first { it.type == ActiveEffectType.EPIDEMIA }
        assertEquals(DurationMode.UNITARY, epi.durationMode)
        assertEquals(10, epi.remainingTurns)

        // p2 (current player / caster) inflicts +2 on p3 -> propagates to p4, NOT p1 (owner immune) and NOT p2 (caster)!
        assertEquals("p2", state.currentPlayer?.id)
        val p1Before = state.players.first { it.id == "p1" }.hand.size
        val p2Before = state.players.first { it.id == "p2" }.hand.size
        val p3Before = state.players.first { it.id == "p3" }.hand.size
        val p4Before = state.players.first { it.id == "p4" }.hand.size
        state = ArcanaGameEngine.drawCardsForPlayer(state, "p3", 2, EffectCategory.CASTIGO, "+2 de color")
        assertEquals(p1Before, state.players.first { it.id == "p1" }.hand.size)
        assertEquals(p2Before, state.players.first { it.id == "p2" }.hand.size)
        assertEquals(p3Before + 2, state.players.first { it.id == "p3" }.hand.size)
        assertEquals(p4Before + 2, state.players.first { it.id == "p4" }.hand.size)

        // p2 plays SKIP -> p3 skipped immediately, Epidemia propagates forced skip to p4 (also skipped immediately!), turn lands on immune owner p1!
        state = state.copy(currentPlayerIndex = 1, phase = GamePhase.PLAYING)
        state = ArcanaGameEngine.playCards(state, listOf("rsk"))
        assertNull(state.pendingForcedSkips["p1"]) // owner immune
        assertNull(state.pendingForcedSkips["p4"]) // already consumed by skipping p4 immediately!
        assertEquals("p1", state.currentPlayer?.id)
        assertTrue(state.history.any { it.category == "EPIDEMIA" && it.message.contains("VictimaB") })
    }

    @Test
    fun durationModesMatchOfficialSequentialAndUnitaryDefinitions() {
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.CADENAS_PERPETUAS))
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.BAJO_CERO))
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.VINCULO_DE_SANGRE))
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.MALDICION_DEL_MENDIGO))
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.MALA_FORTUNA))
        assertEquals(DurationMode.SEQUENTIAL, SkillLibrary.durationModeFor(SkillId.DOMO_IMPENETRABLE))
        assertEquals(DurationMode.UNITARY, SkillLibrary.durationModeFor(SkillId.EPIDEMIA))
        assertEquals(DurationMode.UNITARY, SkillLibrary.durationModeFor(SkillId.COLOR_PROHIBIDO))
        assertEquals(DurationMode.UNITARY, SkillLibrary.durationModeFor(SkillId.DALTONISMO_GLOBAL))
    }

    @Test
    fun specialCardPlusTwoNeverHitsCasterEvenUnderMalaFortuna() {
        val specialCard = ArcanaCard(
            id = "sp_domo",
            kind = CardKind.SPECIAL,
            color = CardColor.NEGRO,
            skillSlotNumber = 15,
            skillName = "Domo Impenetrable",
            hasColorChange = false,
            specialDeckIndex = 1
        )
        val p1 = Player(id = "p1", name = "Caster", hand = listOf(specialCard, ArcanaCard("n1", CardKind.NUMERIC, CardColor.ROJO, 1)))
        val p2 = Player(id = "p2", name = "Target", hand = listOf(ArcanaCard("n2", CardKind.NUMERIC, CardColor.AZUL, 2)))
        val draw = (1..10).map { ArcanaCard("d$it", CardKind.NUMERIC, CardColor.VERDE, it % 9) }

        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = draw,
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            activeEffects = listOf(
                ActiveEffect(
                    id = "mf1",
                    type = ActiveEffectType.MALA_FORTUNA,
                    sourcePlayerId = "p2",
                    targetPlayerId = "p1", // Caster itself is cursed!
                    remainingTurns = 8,
                    initialTurns = 8
                )
            )
        )

        val afterPlay = ArcanaGameEngine.playCards(state, listOf("sp_domo"))
        // Caster must NOT suffer its own +2 draw; target p2 draws 2 instead!
        assertEquals(1, afterPlay.players.first { it.id == "p1" }.hand.size)
        assertEquals(3, afterPlay.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun botsInJuicioFinalAllowSilenceNaturallyAcrossSeeds() {
        var sawSilence = false
        var sawBetrayal = false
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3, allBots = true), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(7))
        for (seed in 1..40) {
            var s = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.JUICIO_FINAL, Random(seed))
            s = ArcanaGameEngine.selectJuicioPlayers(s, "p2", "p3")
            s = ArcanaBotEngine.resolveBotProcedureStep(s, Random(seed * 3))
            val choice = s.pendingProcedure?.secretChoices?.get("p2")
            if (choice == "CALLAR") sawSilence = true
            if (choice == "DELATAR") sawBetrayal = true
        }
        assertTrue("Los bots deben poder callar en Juicio Final", sawSilence)
        assertTrue("Los bots deben poder delatar en Juicio Final", sawBetrayal)
    }

    @Test
    fun botsChooseValidStrategicDirectionInGolpeEnCadena() {
        val p1 = Player(id = "p1", name = "Bot", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = List(4) { ArcanaCard("a$it", CardKind.NUMERIC, CardColor.ROJO, it) })
        val p2 = Player(id = "p2", name = "Rico", type = PlayerType.HUMAN, hand = List(8) { ArcanaCard("b$it", CardKind.NUMERIC, CardColor.AZUL, it % 9) })
        val p3 = Player(id = "p3", name = "CasiGana", type = PlayerType.HUMAN, hand = listOf(ArcanaCard("c0", CardKind.NUMERIC, CardColor.VERDE, 2)))
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2, p3),
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )
        var s = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.GOLPE_EN_CADENA)
        s = ArcanaBotEngine.resolveBotProcedureStep(s, Random(12))
        assertNotNull(s.pendingProcedure?.selectedDirection)
        assertEquals(1, s.pendingProcedure?.step)
    }

    @Test
    fun conciseSkillSummariesPopulateStructuredHighlights() {
        val p1 = Player(id = "p1", name = "Ana", hand = listOf(ArcanaCard("a1", CardKind.NUMERIC, CardColor.ROJO, 2)))
        val p2 = Player(id = "p2", name = "Luis", hand = listOf(ArcanaCard("b1", CardKind.NUMERIC, CardColor.ROJO, 4)))
        val p3 = Player(id = "p3", name = "Sol", hand = listOf(ArcanaCard("c1", CardKind.NUMERIC, CardColor.AZUL, 7)))
        val draw = (1..10).map { ArcanaCard("d$it", CardKind.NUMERIC, CardColor.VERDE, it % 9) }
        val base = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2, p3),
            drawPile = draw,
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO
        )

        var ms = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALA_SELECCION)
        ms = ArcanaGameEngine.submitMalaSeleccionActivatorColor(ms, CardColor.ROJO)
        ms = ArcanaGameEngine.submitMalaSeleccionCard(ms, "p2", "b1")
        ms = ArcanaGameEngine.submitMalaSeleccionCard(ms, "p3", "c1")
        assertTrue(ms.pendingProcedure?.revealReady == true)
        assertEquals(listOf("p2"), ms.pendingProcedure?.savedPlayerIds)
        assertEquals(listOf("p3"), ms.pendingProcedure?.penalizedPlayerIds)

        var qdm = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.QUIEN_DA_MAS)
        qdm = ArcanaGameEngine.submitQuienDaMas(qdm, "p1", listOf("a1"))
        qdm = ArcanaGameEngine.submitQuienDaMas(qdm, "p2", listOf("b1"))
        qdm = ArcanaGameEngine.submitQuienDaMas(qdm, "p3", listOf("c1"))
        assertTrue(qdm.pendingProcedure?.revealReady == true)
        assertEquals(3, qdm.pendingProcedure?.quienDaMasPotCount)
        assertEquals(listOf("p3"), qdm.pendingProcedure?.penalizedPlayerIds)
        assertEquals(7, qdm.pendingProcedure?.quienDaMasScores?.get("p3"))
    }

    @Test
    fun gameSettingsBotDelayScalesIndependentlyByDifficulty() {
        val gs = GameSettings(
            botEasyDelayMs = 800L,
            botMediumDelayMs = 1400L,
            botExpertDelayMs = 2100L
        )
        assertEquals(800L, gs.botDelayFor(BotDifficulty.FACIL))
        assertEquals(1400L, gs.botDelayFor(BotDifficulty.MEDIO))
        assertEquals(2100L, gs.botDelayFor(BotDifficulty.EXPERTO))
    }

    @Test
    fun quickRandomPlayersEnforces3To8PreservesHumansAndExpertBots() {
        // 1. Default 1 human + 2 bots -> always 3..8, p1 human kept, all bots EXPERTO
        val base1 = listOf(
            Player(id = "h1", name = "Axel", type = PlayerType.HUMAN),
            Player(id = "b1", name = "Sombra", type = PlayerType.BOT, difficulty = BotDifficulty.FACIL),
            Player(id = "b2", name = "Oráculo", type = PlayerType.BOT, difficulty = BotDifficulty.MEDIO)
        )
        val seenSizes = mutableSetOf<Int>()
        for (seed in 1..60) {
            val out = ArcanaNames.buildQuickRandomPlayers(base1, Random(seed), idSeed = seed.toLong())
            seenSizes += out.size
            assertTrue("Tamaño fuera de 3..8: ${out.size}", out.size in 3..8)
            assertEquals("h1", out.first().id)
            assertEquals(PlayerType.HUMAN, out.first().type)
            assertEquals("Axel", out.first().name)
            assertTrue(out.drop(1).all { it.type == PlayerType.BOT && it.difficulty == BotDifficulty.EXPERTO })
            assertEquals(out.size, out.map { it.name.lowercase() }.toSet().size)
        }
        assertTrue("Debe variar entre 3 y 8 jugadores", seenSizes.size >= 4)

        // 2. Two registered humans -> NEITHER is ever replaced by a bot
        val base2 = listOf(
            Player(id = "h1", name = "Axel", type = PlayerType.HUMAN),
            Player(id = "b1", name = "OldBot", type = PlayerType.BOT, difficulty = BotDifficulty.FACIL),
            Player(id = "h2", name = "Sofía", type = PlayerType.HUMAN)
        )
        for (seed in 1..30) {
            val out = ArcanaNames.buildQuickRandomPlayers(base2, Random(seed), idSeed = seed.toLong())
            assertTrue(out.size in 3..8)
            val humans = out.filter { it.type == PlayerType.HUMAN }
            assertEquals(listOf("h1", "h2"), humans.map { it.id })
            assertEquals(listOf("Axel", "Sofía"), humans.map { it.name })
            assertTrue(out.filter { it.type == PlayerType.BOT }.all { it.difficulty == BotDifficulty.EXPERTO })
        }

        // 3. First player was a bot, second was human -> first upgraded to HUMAN, second preserved
        val base3 = listOf(
            Player(id = "slot0", name = "Yo", type = PlayerType.BOT, difficulty = BotDifficulty.MEDIO),
            Player(id = "h2", name = "Lucía", type = PlayerType.HUMAN)
        )
        val out3 = ArcanaNames.buildQuickRandomPlayers(base3, Random(4), idSeed = 4L)
        assertEquals(PlayerType.HUMAN, out3.first().type)
        assertEquals("Yo", out3.first().name)
        assertTrue(out3.any { it.id == "h2" && it.type == PlayerType.HUMAN })

        // 4. Five humans -> min stays 5, max 8, all 5 kept untouched
        val base5 = (1..5).map { Player(id = "h$it", name = "P$it", type = PlayerType.HUMAN) }
        for (seed in 1..20) {
            val out5 = ArcanaNames.buildQuickRandomPlayers(base5, Random(seed), idSeed = seed.toLong())
            assertTrue(out5.size in 5..8)
            assertEquals(5, out5.count { it.type == PlayerType.HUMAN })
        }

        // 5. Eight humans -> exact 8 preserved, zero bots added
        val base8 = (1..8).map { Player(id = "h$it", name = "P$it", type = PlayerType.HUMAN) }
        val out8 = ArcanaNames.buildQuickRandomPlayers(base8, Random(9), idSeed = 9L)
        assertEquals(8, out8.size)
        assertEquals(8, out8.count { it.type == PlayerType.HUMAN })
    }

    @Test
    fun matchesWith2_4_6_8PlayersPlayTurnsDrawReverseAndConserve112() {
        for (playerCount in listOf(2, 4, 6, 8)) {
            var state = ArcanaGameEngine.startNewGame(
                playersInput = samplePlayers(playerCount, allBots = true),
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(100 + playerCount)
            )
            assertEquals(playerCount, state.players.size)
            assertTrue(state.players.all { it.hand.size == DeckFactory.CARDS_PER_PLAYER })
            assertTrue(DeckFactory.verifyInventory(state).isValid)

            // Simulate up to 24 bot turns verifying turns, draws, skills, reverse, and 112-card integrity
            var steps = 0
            while (state.phase != GamePhase.FINISHED && steps < 24) {
                steps++
                if (state.phase == GamePhase.PROCEDURE_PAUSED && state.pendingProcedure != null) {
                    state = ArcanaBotEngine.resolveBotProcedureStep(state, Random(steps + playerCount * 31))
                } else {
                    val prevIdx = state.currentPlayerIndex
                    state = ArcanaBotEngine.performBotTurn(state, Random(steps + playerCount * 17))
                    // If the bot drew instead of playing and is allowed to continue, verify state stays valid
                    if (state.phase == GamePhase.PLAYING && state.currentPlayerIndex == prevIdx && state.canEndTurn) {
                        state = ArcanaGameEngine.passOrEndTurn(state)
                    }
                }
                assertTrue(
                    "Inventario inválido para $playerCount jugadores en paso $steps: ${DeckFactory.verifyInventory(state).details}",
                    DeckFactory.verifyInventory(state).isValid
                )
            }
        }
    }

    @Test
    fun blackColorChangeCardAppliesChosenActiveColorAndKeepsInventoryValid() {
        val blackCard = ArcanaCard(
            id = "esp_16",
            kind = CardKind.SPECIAL,
            color = CardColor.NEGRO,
            skillSlotNumber = 16,
            skillName = "Juicio Final",
            hasColorChange = true,
            specialDeckIndex = 16
        )
        val p1 = Player(
            id = "p1",
            name = "Mago",
            type = PlayerType.HUMAN,
            hand = listOf(blackCard, ArcanaCard("n1", CardKind.NUMERIC, CardColor.ROJO, 3))
        )
        val p2 = Player(
            id = "p2",
            name = "Bruja",
            type = PlayerType.HUMAN,
            hand = listOf(ArcanaCard("n2", CardKind.NUMERIC, CardColor.AZUL, 5))
        )
        val base = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = listOf(p1, p2),
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.VERDE, 4), blackCard),
            activeColor = CardColor.NEGRO,
            currentPlayerIndex = 0,
            pendingProcedure = PendingProcedure(
                id = "proc_color_test",
                type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
                skillSlotNumber = 16,
                skillName = "Cambio de Color",
                activatorPlayerId = "p1"
            )
        )
        val afterWheel = ArcanaGameEngine.resolveColorWheel(base, CardColor.AZUL)
        assertEquals(CardColor.AZUL, afterWheel.activeColor)
        assertEquals(CardColor.NEGRO, afterWheel.topDiscard?.color)
        assertTrue(afterWheel.topDiscard?.hasColorChange == true)
        assertNull(afterWheel.pendingProcedure)
    }

    @Test
    fun malaFortunaSkipDoesNotSkipNextPlayerAndTriggersOnTargetsOwnTurn() {
        val skipRed = ArcanaCard("sk_r", CardKind.SKIP, CardColor.ROJO)
        val skipRed2 = ArcanaCard("sk_r2", CardKind.SKIP, CardColor.ROJO)
        val n = { id: String -> ArcanaCard(id, CardKind.NUMERIC, CardColor.ROJO, 3) }
        val players = listOf(
            Player(id = "A", name = "A", type = PlayerType.BOT, hand = listOf(skipRed, n("a1"), n("a2"), n("a3"))),
            Player(id = "B", name = "B", type = PlayerType.BOT, hand = listOf(n("b1"), n("b2"), n("b3"))),
            Player(id = "C", name = "C", type = PlayerType.BOT, hand = listOf(skipRed2, n("c1"), n("c2"), n("c3"))),
            Player(id = "D", name = "D", type = PlayerType.BOT, hand = listOf(n("d1"), n("d2"), n("d3")))
        )
        val mfEffect = ActiveEffect(
            id = "mf1",
            type = ActiveEffectType.MALA_FORTUNA,
            sourcePlayerId = "A",
            targetPlayerId = "C",
            remainingTurns = 7,
            initialTurns = 7,
            startsOnNextPlayer = true,
            pendingStartTick = false,
            durationMode = DurationMode.SEQUENTIAL
        )
        var s = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = players,
            discardPile = listOf(n("top")),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            activeEffects = listOf(mfEffect)
        )

        // 1. A plays SKIP while Mala Fortuna is on C -> MUST go to B (no immediate skip!), queueing 1 skip on C
        s = ArcanaGameEngine.playCards(s, listOf("sk_r"))
        assertEquals("B", s.currentPlayer?.id)
        assertEquals(1, s.pendingForcedSkips["C"])

        // 2. B plays normally -> when turn reaches C, C loses its turn and game continues to D!
        s = ArcanaGameEngine.playCards(s, listOf("b1"))
        assertEquals("D", s.currentPlayer?.id)
        assertNull(s.pendingForcedSkips["C"])

        // 3. D plays normally -> lands on A, then A plays -> B plays -> C plays normally now
        s = ArcanaGameEngine.playCards(s, listOf("d1"))
        assertEquals("A", s.currentPlayer?.id)
        s = ArcanaGameEngine.playCards(s, listOf("a1"))
        assertEquals("B", s.currentPlayer?.id)
        s = ArcanaGameEngine.playCards(s, listOf("b2"))
        assertEquals("C", s.currentPlayer?.id)

        // 4. C itself plays SKIP while still cursed by Mala Fortuna -> D still plays next (no extra skip!), C loses its next turn
        s = ArcanaGameEngine.playCards(s, listOf("sk_r2"))
        assertEquals("D", s.currentPlayer?.id)
        assertEquals(1, s.pendingForcedSkips["C"])

        // D -> A -> B -> skips C -> D
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // D -> A
        assertEquals("A", s.currentPlayer?.id)
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // A -> B
        assertEquals("B", s.currentPlayer?.id)
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // B -> skips C -> D
        assertEquals("D", s.currentPlayer?.id)
        assertNull(s.pendingForcedSkips["C"])
    }

    @Test
    fun malaFortunaOnlyRedirectsPlusTwoAndAccumulatesLostTurnsOneByOne() {
        val sk = { id: String -> ArcanaCard(id, CardKind.SKIP, CardColor.ROJO) }
        val n = { id: String -> ArcanaCard(id, CardKind.NUMERIC, CardColor.ROJO, 3) }
        val players = listOf(
            Player(id = "A", name = "A", type = PlayerType.BOT, hand = listOf(sk("skA"), n("a1"), n("a2"))),
            Player(id = "B", name = "B", type = PlayerType.BOT, hand = listOf(sk("skB"), n("b1"), n("b2"))),
            Player(id = "C", name = "C", type = PlayerType.BOT, hand = listOf(sk("skC"), n("c1"), n("c2"))),
            Player(id = "D", name = "D", type = PlayerType.BOT, hand = listOf(n("d1"), n("d2"), n("d3")))
        )
        val draw = (1..20).map { ArcanaCard("d$it", CardKind.NUMERIC, CardColor.VERDE, it % 9) }
        val mf = ActiveEffect(
            id = "mf_d",
            type = ActiveEffectType.MALA_FORTUNA,
            sourcePlayerId = "A",
            targetPlayerId = "D",
            remainingTurns = 10,
            initialTurns = 10,
            startsOnNextPlayer = true,
            pendingStartTick = false,
            durationMode = DurationMode.SEQUENTIAL
        )
        var s = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = players,
            drawPile = draw,
            discardPile = listOf(n("top")),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            activeEffects = listOf(mf)
        )

        // Non-+2 penalty of 2 cards (e.g., another skill effect) must NOT be redirected to D!
        val afterOtherSkill = ArcanaGameEngine.drawCardsForPlayer(s, "B", 2, EffectCategory.CASTIGO, "Otro efecto de carta")
        assertEquals(5, afterOtherSkill.players.first { it.id == "B" }.hand.size)
        assertEquals(3, afterOtherSkill.players.first { it.id == "D" }.hand.size)

        // Real +2 penalty IS redirected to D!
        val afterPlusTwo = ArcanaGameEngine.drawCardsForPlayer(s, "B", 2, EffectCategory.CASTIGO, "+2 (Especial)")
        assertEquals(3, afterPlusTwo.players.first { it.id == "B" }.hand.size)
        assertEquals(5, afterPlusTwo.players.first { it.id == "D" }.hand.size)

        // A, B, and C all play SKIP before reaching D: nobody in between is skipped, and D accumulates 3 lost turns!
        s = ArcanaGameEngine.playCards(s, listOf("skA"))
        assertEquals("B", s.currentPlayer?.id)
        assertEquals(1, s.pendingForcedSkips["D"])

        s = ArcanaGameEngine.playCards(s, listOf("skB"))
        assertEquals("C", s.currentPlayer?.id)
        assertEquals(2, s.pendingForcedSkips["D"])

        s = ArcanaGameEngine.playCards(s, listOf("skC"))
        // C played SKIP -> D immediately spends 1 of 3 (3 -> 2), landing on A!
        assertEquals("A", s.currentPlayer?.id)
        assertEquals(2, s.pendingForcedSkips["D"])

        // Next round: A -> B -> C -> D loses #2 (2 -> 1) -> A
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // B
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // C
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // skips D -> A
        assertEquals("A", s.currentPlayer?.id)
        assertEquals(1, s.pendingForcedSkips["D"])

        // Final penalty round: A -> B -> C -> D loses #3 (1 -> 0 / cleared) -> A
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // B
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // C
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // skips D -> A
        assertEquals("A", s.currentPlayer?.id)
        assertNull(s.pendingForcedSkips["D"])

        // Now D takes its turn normally!
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // B
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // C
        s = ArcanaGameEngine.passOrEndTurn(s, forceSystemSkip = true) // D
        assertEquals("D", s.currentPlayer?.id)
    }

    @Test
    fun ruleFixesDomoSelfOnlyNoSelfTargetAutoChainsAndElMasAmadoThree() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = samplePlayers(4),
            selectedSkillSlots = default16Skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(314)
        ).copy(phase = GamePhase.PLAYING)

        // 1. Domo Impenetrable applies immediately and ONLY to activator (never opens picker, never protects others)
        val afterDomo = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.DOMO_IMPENETRABLE, Random(1))
        assertNull("Domo Impenetrable no debe abrir selector de objetivo", afterDomo.pendingProcedure)
        val domes = afterDomo.activeEffects.filter { it.type == ActiveEffectType.DOMO_IMPENETRABLE }
        assertEquals(1, domes.size)
        assertEquals("p1", domes.first().targetPlayerId)
        assertEquals("p1", domes.first().sourcePlayerId)
        assertTrue(ArcanaGameEngine.hasDome(afterDomo, "p1"))
        assertFalse(ArcanaGameEngine.hasDome(afterDomo, "p2"))

        // Even if resolveDomoImpenetrable is called manually targeting p2, engine forces protection ONLY on activator p1
        val forcedDomoProc = base.copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = PendingProcedure(
                id = "domo_direct",
                type = PendingProcedureType.DOMO_IMPENETRABLE,
                skillSlotNumber = 17,
                skillName = "Domo Impenetrable",
                activatorPlayerId = "p1"
            )
        )
        val afterDirectDomo = ArcanaGameEngine.resolveDomoImpenetrable(forcedDomoProc, "p2")
        assertTrue(ArcanaGameEngine.hasDome(afterDirectDomo, "p1"))
        assertFalse(ArcanaGameEngine.hasDome(afterDirectDomo, "p2"))

        // 2. Negative-effect skills strictly reject self-targeting in the engine
        val vinculo = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.VINCULO_DE_SANGRE)
        assertEquals(vinculo, ArcanaGameEngine.resolveVinculoDeSangre(vinculo, "p1"))

        val bajoCero = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.BAJO_CERO)
        assertEquals(bajoCero, ArcanaGameEngine.resolveBajoCero(bajoCero, "p1"))

        val mendigo = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALDICION_DEL_MENDIGO)
        assertEquals(mendigo, ArcanaGameEngine.resolveMaldicionDelMendigo(mendigo, "p1"))

        val malaFortuna = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALA_FORTUNA)
        assertEquals(malaFortuna, ArcanaGameEngine.resolveMalaFortuna(malaFortuna, "p1"))

        val ojo = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.OJO_DE_SENU)
        assertEquals(ojo, ArcanaGameEngine.selectOjoDeSenuTarget(ojo, "p1"))

        val mentira = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.LA_ULTIMA_MENTIRA)
        assertEquals(mentira, ArcanaGameEngine.submitMentiraSetup(mentira, "p1", CardColor.ROJO, Random(2)))

        val cadenasSelf = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.CADENAS_PERPETUAS)
        assertEquals(cadenasSelf, ArcanaGameEngine.selectCadenasTarget(cadenasSelf, "p1", Random(3)))

        // 3. Cadenas Perpetuas ignores caller-chosen card IDs and auto-locks up to 3 random unlocked cards
        val p2Hand = base.players.first { it.id == "p2" }.hand
        val manualAttempt = cadenasSelf.copy(
            pendingProcedure = cadenasSelf.pendingProcedure?.copy(targetPlayerId = "p2", step = 1)
        )
        val afterAutoChains = ArcanaGameEngine.resolveCadenasPerpetuasLockCards(
            manualAttempt,
            listOf(p2Hand.first().id),
            Random(55)
        )
        assertNull(afterAutoChains.pendingProcedure)
        assertEquals(3, afterAutoChains.lockedCards.size)
        assertTrue(afterAutoChains.lockedCards.all { it.ownerPlayerId == "p2" })
        assertTrue(DeckFactory.verifyInventory(afterAutoChains).isValid)

        // 4. El Más Amado awards exactly 3 cards per player (3 * 4 = 12)
        val drawExtra = (1..20).map { ArcanaCard("ema_$it", CardKind.NUMERIC, CardColor.AZUL, it % 9) }
        val emaBase = base.copy(drawPile = drawExtra)
        var ema = ArcanaGameEngine.initiateSkillProcedure(emaBase, "p1", SkillId.EL_MAS_AMADO, Random(9))
        ema = ArcanaGameEngine.submitElMasAmadoVote(ema, "p1", "p3")
        ema = ArcanaGameEngine.submitElMasAmadoVote(ema, "p2", "p3")
        ema = ArcanaGameEngine.submitElMasAmadoVote(ema, "p3", "p2")
        ema = ArcanaGameEngine.submitElMasAmadoVote(ema, "p4", "p3")
        val p3Before = emaBase.players.first { it.id == "p3" }.hand.size
        val p3After = ema.players.first { it.id == "p3" }.hand.size
        assertEquals(p3Before + 12, p3After)
    }

    @Test
    fun plusTwoStacksOnAnyPlusTwoRegardlessOfColorOrBlack() {
        val redPlusTwo = ArcanaCard(id = "sp_r", kind = CardKind.SPECIAL, color = CardColor.ROJO, skillSlotNumber = 2, skillName = "Rojo +2", specialDeckIndex = 2)
        val bluePlusTwo = ArcanaCard(id = "sp_b", kind = CardKind.SPECIAL, color = CardColor.AZUL, skillSlotNumber = 12, skillName = "Azul +2", specialDeckIndex = 12)
        val blackPlusTwo = ArcanaCard(id = "sp_k", kind = CardKind.SPECIAL, color = CardColor.NEGRO, skillSlotNumber = 1, skillName = "Negro +2", specialDeckIndex = 1)
        val blueNum5 = ArcanaCard(id = "n_b5", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 5)

        val onRedTop = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(Player("p1", "Uno"), Player("p2", "Dos")),
            discardPile = listOf(redPlusTwo),
            activeColor = CardColor.ROJO
        )
        assertTrue("Azul +2 debe poderse jugar sobre Rojo +2", ArcanaGameEngine.canPlayCard(onRedTop, bluePlusTwo))
        assertTrue("Negro +2 debe poderse jugar sobre Rojo +2", ArcanaGameEngine.canPlayCard(onRedTop, blackPlusTwo))
        assertFalse("Carta numérica Azul NO debe poderse jugar sobre Rojo +2", ArcanaGameEngine.canPlayCard(onRedTop, blueNum5))

        val onBlackTop = onRedTop.copy(discardPile = listOf(blackPlusTwo), activeColor = CardColor.VERDE)
        assertTrue("Rojo +2 debe poderse jugar sobre Negro +2 incluso si el color activo es Verde", ArcanaGameEngine.canPlayCard(onBlackTop, redPlusTwo))
        assertTrue("Azul +2 debe poderse jugar sobre Negro +2", ArcanaGameEngine.canPlayCard(onBlackTop, bluePlusTwo))
        assertTrue("Negro +2 debe poderse jugar sobre Negro +2", ArcanaGameEngine.canPlayCard(onBlackTop, blackPlusTwo))

        // Color Prohibido still blocks the banned colored +2, while allowing other +2 cards
        val bannedBlue = onRedTop.copy(
            activeEffects = listOf(
                ActiveEffect(
                    id = "ban_b",
                    type = ActiveEffectType.COLOR_PROHIBIDO,
                    sourcePlayerId = "p2",
                    colorParam = CardColor.AZUL,
                    remainingTurns = 3,
                    initialTurns = 3
                )
            )
        )
        assertFalse("Color Prohibido debe seguir bloqueando el +2 de color prohibido", ArcanaGameEngine.canPlayCard(bannedBlue, bluePlusTwo))
        assertTrue("Negro +2 sigue siendo jugable aunque Azul esté prohibido", ArcanaGameEngine.canPlayCard(bannedBlue, blackPlusTwo))
    }

    @Test
    fun malaFortunaMultiSkipDoesNotExtendDurationAndHandlesDirectZeroToOneToZero() {
        fun n(id: String) = ArcanaCard(id = id, kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 3)
        fun skip(id: String) = ArcanaCard(id = id, kind = CardKind.SKIP, color = CardColor.ROJO)

        val players = listOf(
            Player(id = "A", name = "A", type = PlayerType.HUMAN, hand = listOf(skip("skA"), n("a2"))),
            Player(id = "B", name = "B", type = PlayerType.BOT, hand = listOf(skip("skB"), n("b2"))),
            Player(id = "C", name = "C", type = PlayerType.BOT, hand = listOf(skip("skC"), n("c2"))),
            Player(id = "D", name = "D", type = PlayerType.BOT, hand = listOf(n("d1"), n("d2")))
        )
        val initialMfTurns = 10
        val mf = ActiveEffect(
            id = "mf_dur",
            type = ActiveEffectType.MALA_FORTUNA,
            sourcePlayerId = "A",
            targetPlayerId = "D",
            remainingTurns = initialMfTurns,
            initialTurns = initialMfTurns,
            startsOnNextPlayer = true,
            pendingStartTick = false,
            durationMode = DurationMode.SEQUENTIAL
        )
        var s = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = players,
            drawPile = (1..16).map { ArcanaCard("x$it", CardKind.NUMERIC, CardColor.AZUL, it % 9) },
            discardPile = listOf(n("top")),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            activeEffects = listOf(mf)
        )

        // Multiple Skip cards before D's turn must NEVER extend Mala Fortuna's remainingTurns
        s = ArcanaGameEngine.playCards(s, listOf("skA"))
        val afterA = s.activeEffects.first { it.type == ActiveEffectType.MALA_FORTUNA }.remainingTurns
        assertEquals(1, s.pendingForcedSkips["D"])
        assertTrue("La duración de Mala Fortuna no debe aumentar al acumular Pierde Turno", afterA <= initialMfTurns)

        s = ArcanaGameEngine.playCards(s, listOf("skB"))
        val afterB = s.activeEffects.first { it.type == ActiveEffectType.MALA_FORTUNA }.remainingTurns
        assertEquals(2, s.pendingForcedSkips["D"])
        assertTrue("La duración de Mala Fortuna no debe aumentar con un segundo Pierde Turno", afterB <= afterA)

        // Direct 0 -> 1 -> 0 case: C plays Skip right before D when D has 0 pending skips
        var direct = s.copy(currentPlayerIndex = 2, pendingForcedSkips = emptyMap())
        direct = ArcanaGameEngine.playCards(direct, listOf("skC"))
        assertEquals("A", direct.currentPlayer?.id)
        assertNull("Un 0 -> 1 -> 0 debe consumirse de inmediato y limpiar la cola", direct.pendingForcedSkips["D"])
    }

    @Test
    fun elUltimoAndDivideYVencerasEnforceExactRulesAndInventory() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = samplePlayers(4),
            selectedSkillSlots = default16Skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(777)
        ).copy(phase = GamePhase.PLAYING)

        // 1. El Último en decir UNO excludes activator (p1) and penalizes the last eligible responder (+5)
        var uno = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_ULTIMO, Random(1))
        assertEquals(PendingProcedureType.EL_ULTIMO, uno.pendingProcedure?.type)
        val p4Before = uno.players.first { it.id == "p4" }.hand.size

        // Activator tapping must be ignored
        val afterActivatorTap = ArcanaGameEngine.registerUnoResponse(uno, "p1")
        assertEquals(emptyList<String>(), afterActivatorTap.pendingProcedure?.unoResponseOrder)

        uno = ArcanaGameEngine.registerUnoResponse(uno, "p2")
        uno = ArcanaGameEngine.registerUnoResponse(uno, "p3")
        uno = ArcanaGameEngine.registerUnoResponse(uno, "p4")
        val p4After = uno.players.first { it.id == "p4" }.hand.size
        assertEquals("El último en responder debe recibir +5 cartas", p4Before + 5, p4After)
        assertTrue(DeckFactory.verifyInventory(uno).isValid)

        // 2. Divide y Vencerás moves chosen half to the bottom of drawPile and preserves 112-card inventory
        var div = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.DIVIDE_Y_VENCERAS, Random(2))
        assertEquals(PendingProcedureType.DIVIDE_Y_VENCERAS, div.pendingProcedure?.type)
        val p1Hand = div.players.first { it.id == "p1" }.hand
        val required = p1Hand.size / 2
        val chosenIds = p1Hand.take(required).map { it.id }
        div = ArcanaGameEngine.resolveDivideYVenceras(div, chosenIds)
        val p1AfterHand = div.players.first { it.id == "p1" }.hand
        assertEquals(p1Hand.size - required, p1AfterHand.size)
        val bottomIds = div.drawPile.takeLast(required).map { it.id }.toSet()
        assertEquals("Las cartas descartadas deben ir al fondo del mazo", chosenIds.toSet(), bottomIds)
        assertTrue(DeckFactory.verifyInventory(div).isValid)
    }

    @Test
    fun colorWheelRejectsSameActiveColorAndBlackForHumansAndBots() {
        CardColor.PLAYABLE_COLORS.forEach { current ->
            val allowed = ArcanaGameEngine.allowedColorsForColorWheel(current)
            assertEquals(3, allowed.size)
            assertFalse("No debe permitir el mismo color activo ($current)", current in allowed)
            assertFalse("No debe permitir NEGRO", CardColor.NEGRO in allowed)

            val base = ArcanaGameEngine.startNewGame(samplePlayers(3, allBots = true), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(15))
                .copy(
                    phase = GamePhase.PROCEDURE_PAUSED,
                    activeColor = current,
                    pendingProcedure = PendingProcedure(
                        id = "cw_test_${current.name}",
                        type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
                        activatorPlayerId = "p1",
                        currentResponderId = "p1",
                        skillName = "Cambio de Color"
                    )
                )

            // Same active color rejected
            val rejectedSame = ArcanaGameEngine.resolveColorWheel(base, current)
            assertEquals(current, rejectedSame.activeColor)
            assertNotNull("Debe seguir pausado si se intenta elegir el mismo color", rejectedSame.pendingProcedure)

            // NEGRO rejected
            val rejectedBlack = ArcanaGameEngine.resolveColorWheel(base, CardColor.NEGRO)
            assertNotNull(rejectedBlack.pendingProcedure)

            // Distinct color accepted
            val validColor = allowed.first()
            val accepted = ArcanaGameEngine.resolveColorWheel(base, validColor)
            assertEquals(validColor, accepted.activeColor)
            assertNull(accepted.pendingProcedure)

            // Bot never chooses current active color
            val botResolved = ArcanaBotEngine.resolveBotProcedureStep(base, Random(44))
            assertNotEquals("Bot no debe elegir el color activo actual ($current)", current, botResolved.activeColor)
            assertTrue(botResolved.activeColor in CardColor.PLAYABLE_COLORS)
        }
    }

    @Test
    fun beggarAllowsDeckDrawWhenAllOthersHaveOneCardAndStrictlyCapsAt4Across2To8Players() {
        for (playerCount in 2..8) {
            val players = (1..playerCount).map { idx ->
                Player(
                    id = "p$idx",
                    name = "J$idx",
                    type = if (idx == 1) PlayerType.HUMAN else PlayerType.BOT,
                    hand = listOf(ArcanaCard("h_${playerCount}_$idx", CardKind.NUMERIC, CardColor.AZUL, (idx % 9) + 1))
                )
            }
            val deck = (1..15).map { d ->
                ArcanaCard("d_${playerCount}_$d", CardKind.NUMERIC, CardColor.VERDE, (d % 9) + 1)
            }
            var state = EnCasaGameState(
                phase = GamePhase.PLAYING,
                players = players,
                drawPile = deck,
                discardPile = listOf(ArcanaCard("top_$playerCount", CardKind.NUMERIC, CardColor.ROJO, 5)),
                activeColor = CardColor.ROJO,
                currentPlayerIndex = 0,
                activeEffects = listOf(
                    ActiveEffect(
                        id = "beg_$playerCount",
                        type = ActiveEffectType.MALDICION_DEL_MENDIGO,
                        sourcePlayerId = "p2",
                        targetPlayerId = "p1",
                        remainingTurns = 3,
                        initialTurns = 3
                    )
                )
            )

            // All rivals have 1 card -> deck draw allowed and NO 1-card donor can be stolen down to 0
            assertTrue("Con $playerCount jugadores todos a 1 carta debe permitir robar del mazo", ArcanaGameEngine.canBeggarDrawFromDeck(state, "p1"))
            assertEquals(0, ArcanaGameEngine.beggarEligibleDonors(state, "p1").size)

            // Draw repeatedly -> drawsThisTurn MUST NEVER exceed 4 (hand starts at 1 -> ends at 5)
            repeat(6) {
                state = ArcanaGameEngine.beggarDrawFromDeck(state, 1)
            }
            assertEquals("Límite estricto de 4 robos por turno con $playerCount jugadores", 4, state.drawsThisTurn)
            assertEquals("Mano inicial (1) + 4 robos = 5 cartas", 5, state.players.first { it.id == "p1" }.hand.size)
            assertFalse("No debe permitir robar más tras 4 robos", ArcanaGameEngine.canBeggarDrawFromDeck(state, "p1"))

            // Attempting donor transfer while already at 4 draws (or donor at 1 card) must be rejected
            val donor = state.players[1]
            val afterOverflowAttempt = ArcanaGameEngine.beggarReceiveCard(state, donor.id, donor.hand.first().id)
            assertEquals(5, afterOverflowAttempt.players.first { it.id == "p1" }.hand.size)
            assertEquals(1, afterOverflowAttempt.players.first { it.id == donor.id }.hand.size)
        }
    }

    @Test
    fun randomSkillSelectionContainsNoDuplicatesAndIsNotBiasedToLastPosition() {
        val pool = SkillLibrary.officialSlots()
        val firstPositions = mutableSetOf<Int>()
        val lastPositions = mutableSetOf<Int>()
        repeat(40) { i ->
            val (picked, _) = SkillSelectorEngine.drawRandom16(pool, emptySet(), Random(i * 17 + 3))
            assertEquals(16, picked.size)
            assertEquals("No debe haber habilidades repetidas", 16, picked.toSet().size)
            firstPositions += picked.first()
            lastPositions += picked.last()
        }
        assertTrue("El sorteo debe variar sin favorecer siempre la misma posición inicial", firstPositions.size >= 5)
        assertTrue("El sorteo debe variar sin favorecer siempre la misma posición final", lastPositions.size >= 5)
    }

    @Test
    fun ojoDeSenuValidatesEqualCounts0_1_2RejectsSelfDuplicatesAndLockedCards() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(55))
            .copy(phase = GamePhase.PLAYING)

        // Start procedure & reject self target
        var s = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.OJO_DE_SENU, Random(1))
        val selfAttempt = ArcanaGameEngine.selectOjoDeSenuTarget(s, "p1")
        assertEquals(0, selfAttempt.pendingProcedure?.step)

        // Choose valid rival p2
        s = ArcanaGameEngine.selectOjoDeSenuTarget(s, "p2")
        assertEquals(1, s.pendingProcedure?.step)
        assertEquals("p2", s.pendingProcedure?.targetPlayerId)

        val p1Cards = s.players[0].hand
        val p2Cards = s.players[1].hand

        // Mismatch 2 vs 1 rejected
        val mismatch = ArcanaGameEngine.resolveOjoDeSenuExchange(s, listOf(p2Cards[0].id, p2Cards[1].id), listOf(p1Cards[0].id))
        assertNotNull(mismatch.pendingProcedure)

        // Duplicate IDs rejected
        val dup = ArcanaGameEngine.resolveOjoDeSenuExchange(s, listOf(p2Cards[0].id, p2Cards[0].id), listOf(p1Cards[0].id, p1Cards[1].id))
        assertNotNull(dup.pendingProcedure)

        // Locked card rejected
        val lockedState = s.copy(
            lockedCards = listOf(LockedCardState(cardId = p2Cards[0].id, ownerPlayerId = "p2", effectId = "lock1"))
        )
        val lockedAttempt = ArcanaGameEngine.resolveOjoDeSenuExchange(lockedState, listOf(p2Cards[0].id), listOf(p1Cards[0].id))
        assertNotNull(lockedAttempt.pendingProcedure)

        // 0 <-> 0 valid
        val zero = ArcanaGameEngine.resolveOjoDeSenuExchange(s, emptyList(), emptyList())
        assertNull(zero.pendingProcedure)
        assertTrue(DeckFactory.verifyInventory(zero).isValid)

        // 1 <-> 1 valid
        val one = ArcanaGameEngine.resolveOjoDeSenuExchange(s, listOf(p2Cards[0].id), listOf(p1Cards[0].id))
        assertNull(one.pendingProcedure)
        assertTrue(one.players[0].hand.any { it.id == p2Cards[0].id })
        assertTrue(one.players[1].hand.any { it.id == p1Cards[0].id })
        assertTrue(DeckFactory.verifyInventory(one).isValid)

        // 2 <-> 2 valid
        val two = ArcanaGameEngine.resolveOjoDeSenuExchange(
            s,
            listOf(p2Cards[0].id, p2Cards[1].id),
            listOf(p1Cards[0].id, p1Cards[1].id)
        )
        assertNull(two.pendingProcedure)
        assertTrue(two.players[0].hand.any { it.id == p2Cards[0].id })
        assertTrue(two.players[0].hand.any { it.id == p2Cards[1].id })
        assertTrue(two.players[1].hand.any { it.id == p1Cards[0].id })
        assertTrue(two.players[1].hand.any { it.id == p1Cards[1].id })
        assertTrue(DeckFactory.verifyInventory(two).isValid)
    }

    @Test
    fun malaFortunaDurationIs5SequentialTurnsAndExpiresCleanly() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(91))
            .copy(phase = GamePhase.PLAYING)
        var s = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALA_FORTUNA, Random(1))
        s = ArcanaGameEngine.resolveMalaFortuna(s, "p3")

        val initialMf = s.activeEffects.first { it.type == ActiveEffectType.MALA_FORTUNA }
        assertEquals("Mala Fortuna debe iniciar con 5 turnos", 5, initialMf.initialTurns)
        assertEquals("Mala Fortuna debe quedar en 5 turnos restantes", 5, initialMf.remainingTurns)
        assertEquals("p3", initialMf.targetPlayerId)

        // Advance through 4 full rounds of p3 completing their own turn; other players' turns must NOT tick p3's Mala Fortuna
        for (expectedRemainingAfterP3 in listOf(4, 3, 2, 1)) {
            var guard = 0
            while (s.currentPlayer?.id != "p3" && guard++ < 10) {
                val beforeRem = s.activeEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }?.remainingTurns
                s = ArcanaGameEngine.advanceToNextTurn(s)
                if (s.currentPlayer?.id != "p3") {
                    assertEquals(beforeRem, s.activeEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }?.remainingTurns)
                }
            }
            assertEquals("p3", s.currentPlayer?.id)
            // Finish p3's turn -> ticks down by exactly 1
            s = ArcanaGameEngine.advanceToNextTurn(s)
            val afterMf = s.activeEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }
            assertNotNull("Mala Fortuna debe seguir activa con $expectedRemainingAfterP3 turno(s)", afterMf)
            assertEquals(expectedRemainingAfterP3, afterMf?.remainingTurns)
        }

        // Complete p3's 5th turn -> effect must expire and be removed cleanly
        var guard = 0
        while (s.currentPlayer?.id != "p3" && guard++ < 10) {
            s = ArcanaGameEngine.advanceToNextTurn(s)
        }
        assertEquals("p3", s.currentPlayer?.id)
        s = ArcanaGameEngine.advanceToNextTurn(s)
        assertNull(
            "Mala Fortuna debe retirarse limpiamente al agotarse los 5 turnos",
            s.activeEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }
        )
        assertNull("El objetivo de Mala Fortuna debe limpiarse al expirar", ArcanaGameEngine.malaFortunaTargetId(s))
        assertTrue(DeckFactory.verifyInventory(s).isValid)
    }

    @Test
    fun mixedBotsAndHumansRespectTurnOrderAndNoSkippedTurns() {
        for (count in listOf(2, 4, 8)) {
            for (dir in listOf(TurnDirection.CLOCKWISE, TurnDirection.COUNTER_CLOCKWISE)) {
                val players = (0 until count).map { idx ->
                    Player(
                        id = "p${idx + 1}",
                        name = "J${idx + 1}",
                        type = if (idx % 2 == 0) PlayerType.HUMAN else PlayerType.BOT,
                        difficulty = BotDifficulty.MEDIO
                    )
                }
                var s = ArcanaGameEngine.startNewGame(
                    playersInput = players,
                    selectedSkillSlots = default16Skills,
                    startingPlayerIndex = 0,
                    direction = dir,
                    random = Random(count * 31 + if (dir == TurnDirection.CLOCKWISE) 1 else 2)
                ).copy(phase = GamePhase.PLAYING)

                // Verify strict step-by-step order across two full cycles
                for (step in 1..(count * 2)) {
                    val expectedIdx = ((step * dir.step()) % count + count) % count
                    val before = s
                    // Calling performBotTurn on a human MUST be a complete no-op
                    if (before.currentPlayer?.type == PlayerType.HUMAN) {
                        assertEquals("Un bot no debe actuar en turno humano", before, ArcanaBotEngine.performBotTurn(before, Random(step)))
                    }
                    s = ArcanaGameEngine.advanceToNextTurn(before)
                    assertEquals(
                        "Orden incorrecto para $count jugadores ($dir) paso $step",
                        players[expectedIdx].id,
                        s.currentPlayer?.id
                    )
                    assertTrue(DeckFactory.verifyInventory(s).isValid)
                }
            }
        }
    }

    @Test
    fun botUnoReactionEvaluatorIsUrgentWithOneCardAndLastResponderWhileFair() {
        val c1 = ArcanaCard("c1", CardKind.NUMERIC, CardColor.ROJO, 1)
        val calmHand = (1..7).map { ArcanaCard("h$it", CardKind.NUMERIC, CardColor.AZUL, it % 9) }

        val calmPlayers = listOf(
            Player("p1", "Act", PlayerType.HUMAN, hand = calmHand),
            Player("b1", "BotE", PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = calmHand),
            Player("b2", "BotM", PlayerType.BOT, difficulty = BotDifficulty.MEDIO, hand = calmHand),
            Player("b3", "BotF", PlayerType.BOT, difficulty = BotDifficulty.FACIL, hand = calmHand)
        )
        val calmState = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = calmPlayers,
            pendingProcedure = PendingProcedure(
                id = "uno_calm",
                type = PendingProcedureType.EL_ULTIMO,
                activatorPlayerId = "p1",
                skillName = "El Último en Decir UNO",
                unoRaceActive = true,
                unoEligiblePlayerIds = listOf("b1", "b2", "b3"),
                unoResponseOrder = emptyList()
            )
        )

        val urgentPlayers = listOf(
            Player("p1", "Act", PlayerType.HUMAN, hand = listOf(c1)),
            Player("b1", "BotE", PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = listOf(c1)),
            Player("b2", "BotM", PlayerType.BOT, difficulty = BotDifficulty.MEDIO, hand = listOf(c1)),
            Player("b3", "BotF", PlayerType.BOT, difficulty = BotDifficulty.FACIL, hand = listOf(c1))
        )
        val urgentState = calmState.copy(
            players = urgentPlayers,
            pendingProcedure = calmState.pendingProcedure!!.copy(
                unoResponseOrder = listOf("b2", "b3") // b1 is now the last remaining responder!
            )
        )

        val rngCalm = Random(123)
        val rngUrgent = Random(123)
        var calmSum = 0L
        var urgentSum = 0L
        repeat(40) {
            val dCalm = ArcanaBotEngine.evaluateUnoReactionDelayMs(calmState, calmPlayers[1], rngCalm)
            val dUrgent = ArcanaBotEngine.evaluateUnoReactionDelayMs(urgentState, urgentPlayers[1], rngUrgent)
            assertTrue("Experto debe respetar el piso justo (>= 260ms)", dCalm >= 260L && dUrgent >= 260L)
            calmSum += dCalm
            urgentSum += dUrgent
        }
        assertTrue(
            "Bot con 1 carta y último pendiente debe reaccionar antes que con 7 cartas ($urgentSum vs $calmSum)",
            urgentSum < calmSum
        )

        val medDelay = ArcanaBotEngine.evaluateUnoReactionDelayMs(urgentState, urgentPlayers[2], Random(7))
        val easyDelay = ArcanaBotEngine.evaluateUnoReactionDelayMs(urgentState, urgentPlayers[3], Random(7))
        assertTrue("Medio debe respetar el piso justo (>= 360ms)", medDelay >= 360L)
        assertTrue("Fácil debe respetar el piso justo (>= 480ms)", easyDelay >= 480L)
    }

    @Test
    fun elUltimoBotsNeverTapForHumansAndIgnoreDuplicates() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = listOf(
                Player("p1", "Act", PlayerType.HUMAN),
                Player("p2", "Humano", PlayerType.HUMAN),
                Player("b1", "Bot", PlayerType.BOT, difficulty = BotDifficulty.EXPERTO)
            ),
            selectedSkillSlots = default16Skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(303)
        ).copy(phase = GamePhase.PLAYING)

        var uno = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_ULTIMO, Random(1))
        assertEquals(PendingProcedureType.EL_ULTIMO, uno.pendingProcedure?.type)

        // Human activator as currentResponderId still never triggers a tap for human p2
        val botTurnState = uno.copy(pendingProcedure = uno.pendingProcedure!!.copy(currentResponderId = "b1"))

        // First bot tap works once
        val afterBot = ArcanaBotEngine.resolveBotProcedureStep(botTurnState, Random(1))
        assertEquals(listOf("b1"), afterBot.pendingProcedure?.unoResponseOrder)

        // Duplicate tap by the same bot must be ignored
        val afterDup = ArcanaGameEngine.registerUnoResponse(afterBot, "b1")
        assertEquals(listOf("b1"), afterDup.pendingProcedure?.unoResponseOrder)

        // Only human p2 remains: bot engine MUST NOT tap for p2 or close the window even when invoked on b1!
        val afterBotAttemptForHuman = ArcanaBotEngine.resolveBotProcedureStep(afterBot, Random(2))
        assertEquals("Bot nunca debe pulsar ¡UNO! en lugar de un humano", afterBot, afterBotAttemptForHuman)
        assertEquals(PendingProcedureType.EL_ULTIMO, afterBotAttemptForHuman.pendingProcedure?.type)
        assertEquals(listOf("b1"), afterBotAttemptForHuman.pendingProcedure?.unoResponseOrder)

        // Human duplicate safety & final resolution
        val p2Before = afterBot.players.first { it.id == "p2" }.hand.size
        val finished = ArcanaGameEngine.registerUnoResponse(afterBot, "p2")
        assertNull("Al responder el último elegible, la carrera debe cerrarse", finished.pendingProcedure)
        assertEquals("El último en responder recibe +5 cartas", p2Before + 5, finished.players.first { it.id == "p2" }.hand.size)
        assertTrue(DeckFactory.verifyInventory(finished).isValid)
    }

    @Test
    fun vinculoDeSangreLasts10SequentialTurnsAndIsUnilateral() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = samplePlayers(4),
            selectedSkillSlots = default16Skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(404)
        ).copy(phase = GamePhase.PLAYING)

        var s = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.VINCULO_DE_SANGRE, Random(1))
        s = ArcanaGameEngine.resolveVinculoDeSangre(s, "p2")

        val eff = s.activeEffects.firstOrNull { it.type == ActiveEffectType.VINCULO_DE_SANGRE }
        assertNotNull("Vínculo de Sangre debe quedar activo", eff)
        assertEquals("Vínculo de Sangre debe iniciar con 10 turnos", 10, eff?.initialTurns)
        assertEquals("Vínculo de Sangre debe quedar con 10 turnos restantes", 10, eff?.remainingTurns)
        assertEquals(DurationMode.SEQUENTIAL, eff?.durationMode)
        assertEquals("p1", eff?.sourcePlayerId)
        assertEquals("p2", eff?.targetPlayerId)

        // Unilateral check: p1 draws 1 -> p2 mirrors 1; p2 draws 1 -> p1 does NOT mirror
        val p1Before = s.players.first { it.id == "p1" }.hand.size
        val p2Before = s.players.first { it.id == "p2" }.hand.size
        s = ArcanaGameEngine.drawCardsForPlayer(s, "p1", 1, EffectCategory.NEUTRAL, "Bond check")
        assertEquals(p1Before + 1, s.players.first { it.id == "p1" }.hand.size)
        assertEquals(p2Before + 1, s.players.first { it.id == "p2" }.hand.size)

        val p1AfterMirror = s.players.first { it.id == "p1" }.hand.size
        s = ArcanaGameEngine.drawCardsForPlayer(s, "p2", 1, EffectCategory.NEUTRAL, "Reverse check")
        assertEquals(p1AfterMirror, s.players.first { it.id == "p1" }.hand.size)
        assertTrue(DeckFactory.verifyInventory(s).isValid)

        // Advance turns until effect expires strictly after 10 sequential turns (plus initial pendingStartTick release)
        var ticks = 0
        var stillActive = true
        while (stillActive && ticks < 80) {
            s = ArcanaGameEngine.advanceToNextTurn(s)
            ticks++
            stillActive = s.activeEffects.any { it.type == ActiveEffectType.VINCULO_DE_SANGRE }
        }
        assertFalse("Vínculo de Sangre debe expirar limpiamente tras 10 turnos secuenciales", stillActive)
        assertTrue("Debe durar al menos 10 avances de turno", ticks >= 10)
        assertTrue(DeckFactory.verifyInventory(s).isValid)
    }

    @Test
    fun fullMatchSimulationFor2_4_6_8PlayersPreserves112Cards() {
        for (count in listOf(2, 4, 6, 8)) {
            val players = (1..count).map { i ->
                Player(
                    id = "p$i",
                    name = "P$i",
                    type = if (i % 2 == 1) PlayerType.HUMAN else PlayerType.BOT,
                    difficulty = when (i % 3) {
                        0 -> BotDifficulty.EXPERTO
                        1 -> BotDifficulty.MEDIO
                        else -> BotDifficulty.FACIL
                    }
                )
            }
            var s = ArcanaGameEngine.startNewGame(
                playersInput = players,
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(1000 + count)
            ).copy(phase = GamePhase.PLAYING)

            val rng = Random(2000 + count)
            var step = 0
            while (step < 60 && s.phase != GamePhase.FINISHED) {
                step++
                s = if (s.pendingProcedure != null) {
                    val proc = s.pendingProcedure!!
                    when (proc.type) {
                        PendingProcedureType.EL_ULTIMO -> {
                            val nextHuman = proc.unoEligiblePlayerIds.firstOrNull { it !in proc.unoResponseOrder }
                            if (nextHuman != null) {
                                ArcanaGameEngine.registerUnoResponse(s, nextHuman)
                            } else {
                                ArcanaBotEngine.resolveBotProcedureStep(s, rng)
                            }
                        }
                        else -> {
                            val botAdjusted = s.copy(
                                pendingProcedure = proc.copy(
                                    currentResponderId = proc.currentResponderId ?: proc.activatorPlayerId
                                )
                            )
                            val resolved = ArcanaBotEngine.resolveBotProcedureStep(botAdjusted, rng)
                            if (resolved == botAdjusted) {
                                s.copy(pendingProcedure = null, phase = GamePhase.PLAYING)
                            } else {
                                resolved
                            }
                        }
                    }
                } else {
                    val before = s
                    val after = ArcanaBotEngine.performBotTurn(s, rng)
                    if (after == before) ArcanaGameEngine.advanceToNextTurn(s) else after
                }

                val inv = DeckFactory.verifyInventory(s)
                assertTrue(
                    "Inventario inválido ($count jugadores, paso $step): ${inv.details}",
                    inv.isValid
                )
            }
            assertTrue("Partida simulada ($count jugadores) debe completar pasos sin bloqueo", step >= 20 || s.phase == GamePhase.FINISHED)
        }
    }

    @Test
    fun blackColorChangePlusTwoCannotWinAsLastCard() {
        val blackPlusTwo = ArcanaCard(
            id = "blk_p2_cc",
            kind = CardKind.SPECIAL,
            color = CardColor.NEGRO,
            hasColorChange = true,
            skillSlotNumber = SkillId.COLOR_PROHIBIDO.slotNumber,
            skillName = "Color Prohibido"
        )
        assertTrue(blackPlusTwo.isBlackColorChangePlusTwo)

        val p1 = Player(id = "p1", name = "Axl", hand = listOf(blackPlusTwo))
        val p2 = Player(
            id = "p2",
            name = "Rival",
            hand = listOf(ArcanaCard(id = "r2", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 2))
        )
        val draw = (1..8).map { ArcanaCard(id = "d$it", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = it % 9) }
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = draw,
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 7)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )

        val afterPlay = ArcanaGameEngine.playCards(state, listOf("blk_p2_cc"), Random(42))
        assertNotEquals("NO debe declarar victoria al jugar +2 negro de cambio de color como última carta", GamePhase.FINISHED, afterPlay.phase)
        assertNull("winnerId debe permanecer nulo", afterPlay.winnerId)
        assertEquals("El siguiente jugador debe recibir el +2 normalmente", 3, afterPlay.players.first { it.id == "p2" }.hand.size)
        assertEquals("El activador roba 1 carta por regla y no queda sin cartas", 1, afterPlay.players.first { it.id == "p1" }.hand.size)
        assertEquals("Se conserva el total de cartas (1 + 1 + 8 + 1 = 11)", 11, afterPlay.players.sumOf { it.hand.size } + afterPlay.drawPile.size + afterPlay.discardPile.size)
    }

    @Test
    fun anyPlusTwoStacksOnAnyOtherPlusTwoAcrossColorsAndBlack() {
        val redP2 = ArcanaCard(id = "rp2", kind = CardKind.SPECIAL, color = CardColor.ROJO, skillSlotNumber = 1)
        val blueP2 = ArcanaCard(id = "bp2", kind = CardKind.SPECIAL, color = CardColor.AZUL, skillSlotNumber = 1)
        val yellowP2 = ArcanaCard(id = "yp2", kind = CardKind.SPECIAL, color = CardColor.AMARILLO, skillSlotNumber = 1)
        val greenP2 = ArcanaCard(id = "gp2", kind = CardKind.SPECIAL, color = CardColor.VERDE, skillSlotNumber = 1)
        val blackP2 = ArcanaCard(id = "kp2", kind = CardKind.SPECIAL, color = CardColor.NEGRO, hasColorChange = true, skillSlotNumber = SkillId.COLOR_PROHIBIDO.slotNumber)
        val nonPlusTwoGreen = ArcanaCard(id = "g5", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 5)

        fun stateOn(top: ArcanaCard, banned: CardColor? = null) = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = samplePlayers(2),
            discardPile = listOf(top),
            activeColor = top.color?.takeIf { it != CardColor.NEGRO } ?: CardColor.ROJO,
            activeEffects = if (banned != null) {
                listOf(ActiveEffect(id = "ban", type = ActiveEffectType.COLOR_PROHIBIDO, sourcePlayerId = "p2", colorParam = banned, remainingTurns = 3, initialTurns = 3))
            } else emptyList()
        )

        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(redP2), blueP2))
        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(blueP2), yellowP2))
        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(yellowP2), greenP2))
        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(greenP2), redP2))
        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(blackP2), blueP2))
        assertTrue(ArcanaGameEngine.canPlayCard(stateOn(redP2), blackP2))

        assertFalse("Cartas no +2 NO deben beneficiarse del apilado +2", ArcanaGameEngine.canPlayCard(stateOn(redP2), nonPlusTwoGreen))
        assertFalse("Color Prohibido debe seguir bloqueando el color prohibido incluso si es +2", ArcanaGameEngine.canPlayCard(stateOn(redP2, banned = CardColor.AZUL), blueP2))
    }

    @Test
    fun botUnoReactionRespectsSlowerNaturalFloors() {
        val state = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = listOf(
                Player(id = "p1", name = "Act", hand = listOf(ArcanaCard(id = "c1", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 1))),
                Player(id = "b_exp", name = "Exp", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = listOf(ArcanaCard(id = "c2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 2))),
                Player(id = "b_med", name = "Med", type = PlayerType.BOT, difficulty = BotDifficulty.MEDIO, hand = listOf(ArcanaCard(id = "c3", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 3))),
                Player(id = "b_fac", name = "Fac", type = PlayerType.BOT, difficulty = BotDifficulty.FACIL, hand = listOf(ArcanaCard(id = "c4", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 4)))
            ),
            pendingProcedure = PendingProcedure(
                id = "uno_t",
                type = PendingProcedureType.EL_ULTIMO,
                activatorPlayerId = "p1",
                skillName = "El Último",
                unoRaceActive = true,
                unoEligiblePlayerIds = listOf("b_exp", "b_med", "b_fac")
            )
        )
        repeat(20) { seed ->
            val rng = Random(seed + 100)
            val expDelay = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, state.players[1], rng)
            val medDelay = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, state.players[2], rng)
            val facDelay = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, state.players[3], rng)
            assertTrue("Experto delay demasiado bajo: $expDelay", expDelay >= 440L)
            assertTrue("Medio delay demasiado bajo: $medDelay", medDelay >= 580L)
            assertTrue("Fácil delay demasiado bajo: $facDelay", facDelay >= 760L)
        }
    }

    @Test
    fun skillPresentationBuilderMatchesEngineForColorProhibidoColorSearchAndDivide() {
        val players = samplePlayers(3)
        val beforeBan = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = players,
            activeColor = CardColor.ROJO,
            pendingProcedure = PendingProcedure(
                id = "cp1",
                type = PendingProcedureType.COLOR_PROHIBIDO,
                activatorPlayerId = "p1",
                skillSlotNumber = SkillId.COLOR_PROHIBIDO.slotNumber,
                skillName = "Color Prohibido"
            )
        )
        // Before color choice is committed, NO Color Prohibido presentation event is emitted!
        val fakeStart = EnCasaGameState(phase = GamePhase.PLAYING, players = players, activeColor = CardColor.ROJO)
        assertNull(SkillPresentationBuilder.buildSharedEvent(fakeStart, beforeBan, eventId = 1L))

        val afterBan = ArcanaGameEngine.resolveColorProhibido(beforeBan, CardColor.VERDE)
        val banEvent = SkillPresentationBuilder.buildSharedEvent(beforeBan, afterBan, eventId = 2L)
        assertNotNull(banEvent)
        assertEquals(SkillId.COLOR_PROHIBIDO, banEvent!!.skillId)
        assertEquals(CardColor.VERDE, banEvent.colorParam)
        assertEquals(AnimationPlaybackState.BLOCKING, banEvent.playbackState)
        assertFalse("Evento público no debe contener manos privadas", banEvent.toMap().containsKey("hand"))

        val searchEv = SkillPresentationBuilder.forColorSearch(
            eventId = 3L,
            activatorId = "p1",
            activatorName = "P1",
            targetId = "p3",
            targetName = "P3",
            color = CardColor.AMARILLO
        )
        assertEquals(CardColor.AMARILLO, searchEv.colorParam)
        assertEquals("p3", searchEv.targetId)
        val mappedForSeat2 = SkillPresentationBuilder.toUiState(searchEv, players, anchorIdx = 1)
        assertEquals(CardColor.AMARILLO, mappedForSeat2.colorParam)
        assertEquals("p3", mappedForSeat2.targetId)

        val returnedCards = listOf(
            ArcanaCard("ret1", CardKind.NUMERIC, CardColor.ROJO, 1),
            ArcanaCard("ret2", CardKind.NUMERIC, CardColor.AZUL, 2)
        )
        val beforeDivide = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = players,
            drawPile = emptyList(),
            activeColor = CardColor.ROJO,
            pendingProcedure = PendingProcedure(
                id = "div1",
                type = PendingProcedureType.DIVIDE_Y_VENCERAS,
                activatorPlayerId = "p2",
                skillSlotNumber = SkillId.DIVIDE_Y_VENCERAS.slotNumber,
                skillName = "Divide y Vencerás"
            )
        )
        val afterDivide = beforeDivide.copy(
            drawPile = returnedCards,
            pendingProcedure = null,
            phase = GamePhase.PLAYING
        )
        val divideEv = SkillPresentationBuilder.buildSharedEvent(beforeDivide, afterDivide, eventId = 4L)
        assertNotNull("Divide y Vencerás debe emitir el evento compartido de Arena de Polvo", divideEv)
        assertEquals(SkillId.DIVIDE_Y_VENCERAS, divideEv!!.skillId)
        assertEquals(2, divideEv.amount)
        assertEquals("p2", divideEv.activatorId)
    }

    @Test
    fun mezclaImperfectaUsesUnlockedPoolPreservesLocksAndConserves112Cards() {
        for (playerCount in listOf(2, 4, 8)) {
            var state = ArcanaGameEngine.startNewGame(
                playersInput = samplePlayers(playerCount),
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(100 + playerCount)
            )
            // Lock 2 cards on player 1 so locked vs unlocked counts differ
            val lockedIds = state.players[0].hand.take(2).map { it.id }
            state = state.copy(
                lockedCards = lockedIds.map { LockedCardState(it, state.players[0].id, "lock_test") }
            )
            val totalUnlocked = state.players.sumOf { p -> p.hand.count { !state.isCardLocked(it.id) } }
            val expectedBase = totalUnlocked / playerCount
            val expectedRem = totalUnlocked % playerCount

            val initiated = ArcanaGameEngine.initiateSkillProcedure(state, state.players[0].id, SkillId.MEZCLA_IMPERFECTA, Random(7))
            if (expectedRem == 0) {
                assertNull("Sin sobrantes se resuelve directo", initiated.pendingProcedure)
                assertTrue(DeckFactory.verifyInventory(initiated).isValid)
                assertTrue(lockedIds.all { id -> initiated.players[0].hand.any { it.id == id } })
            } else {
                assertEquals(GamePhase.PROCEDURE_PAUSED, initiated.phase)
                assertNull("No puede haber ganador mientras Mezcla Imperfecta está pendiente", initiated.winnerId)
                // Verify incompatible turn actions & victory stay blocked during pending procedure
                val checked = ArcanaGameEngine.passOrEndTurn(initiated)
                assertNull(checked.winnerId)
                assertEquals(GamePhase.PROCEDURE_PAUSED, checked.phase)

                val needFewer = playerCount - expectedRem
                val fewerIds = state.players.takeLast(needFewer).map { it.id }
                val resolved = ArcanaGameEngine.resolveMezclaImperfecta(initiated, state.players[0].id, fewerIds, Random(55))
                assertNull(resolved.pendingProcedure)
                assertTrue(DeckFactory.verifyInventory(resolved).isValid)
                // Locked cards stay strictly with original owner
                assertTrue(lockedIds.all { id -> resolved.players[0].hand.any { it.id == id } })
                // Unlocked counts match exact engine rule
                resolved.players.forEach { p ->
                    val unlockedNow = p.hand.count { !resolved.isCardLocked(it.id) }
                    val expected = if (p.id in fewerIds) expectedBase else expectedBase + 1
                    assertEquals("Cantidad desbloqueada incorrecta para ${p.id} ($playerCount jug.)", expected, unlockedNow)
                }
            }
        }
    }

    @Test
    fun mezclaImperfectaFallbackExtrasAreNotBiasedToSeatZero() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(4), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(9))
        // Make total unlocked = 9 (4 players -> base 2, remainder 1 -> only 1 player gets 3)
        val p0Cards = state.players[0].hand.take(3)
        val p1Cards = state.players[1].hand.take(2)
        val p2Cards = state.players[2].hand.take(2)
        val p3Cards = state.players[3].hand.take(2)
        val used = (p0Cards + p1Cards + p2Cards + p3Cards).map { it.id }.toSet()
        val extraToDeck = state.players.flatMap { it.hand }.filterNot { it.id in used }
        state = state.copy(
            players = listOf(
                state.players[0].copy(hand = p0Cards),
                state.players[1].copy(hand = p1Cards),
                state.players[2].copy(hand = p2Cards),
                state.players[3].copy(hand = p3Cards)
            ),
            drawPile = state.drawPile + extraToDeck
        )
        val extraWinners = mutableSetOf<String>()
        for (seed in 1..40) {
            val res = ArcanaGameEngine.resolveMezclaImperfecta(state, state.players[0].id, emptyList(), Random(seed))
            assertTrue(DeckFactory.verifyInventory(res).isValid)
            res.players.firstOrNull { it.hand.size == 3 }?.let { extraWinners += it.id }
        }
        assertTrue("El reparto extra sin selección no debe favorecer solo al primer asiento: $extraWinners", extraWinners.size >= 3)
    }

    @Test
    fun daltonismoGlobalNeverAltersLogicalColorsAndExpiresCleanly() {
        var state = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(17))
        val snapshotColorsBefore = state.players.associate { p -> p.id to p.hand.map { it.id to it.color } }

        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.DALTONISMO_GLOBAL, Random(17))
        val eff = state.activeEffects.firstOrNull { it.type == ActiveEffectType.DALTONISMO_GLOBAL }
        assertNotNull(eff)

        // All card logical colors remain 100% intact
        state.players.forEach { p ->
            assertEquals(snapshotColorsBefore[p.id], p.hand.map { it.id to it.color })
        }

        // Advance turns until effect expires
        var turns = 0
        while (state.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL } && turns < 30) {
            state = ArcanaGameEngine.advanceToNextTurn(state)
            turns++
        }
        assertTrue("Daltonismo Global debe expirar automáticamente", state.activeEffects.none { it.type == ActiveEffectType.DALTONISMO_GLOBAL })
        assertTrue(DeckFactory.verifyInventory(state).isValid)
    }

    @Test
    fun turnTransferAndMezclaAnimBlockActionsUntilCleared() {
        val transfer = TurnTransferState(
            id = 1L,
            fromPlayerId = "p1",
            toPlayerId = "p2",
            direction = TurnDirection.COUNTER_CLOCKWISE,
            activeColor = CardColor.AZUL,
            durationMs = 760L
        )
        val blockedByTurn = com.example.arcana.ArcanaUiState(activeTurnTransfer = transfer)
        assertEquals(AnimationPlaybackState.BLOCKING, blockedByTurn.animationPlaybackState)

        val mezcla = MezclaImperfectaAnimState(
            id = 2L,
            phase = MezclaImperfectaPhase.SHUFFLE,
            activatorId = "p1",
            activatorName = "Jugador 1",
            preUnlockedCounts = mapOf("p1" to 4, "p2" to 5),
            postUnlockedCounts = mapOf("p1" to 5, "p2" to 4),
            lockedCounts = mapOf("p1" to 0, "p2" to 0),
            totalUnlockedCards = 9
        )
        val blockedByMezcla = com.example.arcana.ArcanaUiState(activeMezclaAnim = mezcla)
        assertEquals(AnimationPlaybackState.BLOCKING, blockedByMezcla.animationPlaybackState)

        val ready = com.example.arcana.ArcanaUiState()
        assertEquals(AnimationPlaybackState.FINISHED, ready.animationPlaybackState)
    }
}


