package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.OnlineRoomSnapshot
import com.example.arcana.online.cardToMap
import com.example.arcana.online.playerStatsToMap
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaMegaAuditTest {

    private fun players(count: Int, allHumans: Boolean = true): List<Player> =
        (1..count).map { i ->
            Player(
                id = "p$i",
                name = "Jugador $i",
                type = if (allHumans || i == 1) PlayerType.HUMAN else PlayerType.BOT,
                difficulty = BotDifficulty.MEDIO,
                characterId = ArcanaCharacters.ALL[i - 1].id
            )
        }

    @Test
    fun resolveColorProhibidoStalemateProducesWinnerScoresAndAwards() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = players(2),
            selectedSkillSlots = (1..16).toList(),
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(42)
        )
        // Put only ROJO numeric cards in both hands so banning ROJO leaves zero legal plays
        val rLow = ArcanaCard(id = "r_low", color = CardColor.ROJO, kind = CardKind.NUMERIC, number = 2)
        val rHigh = ArcanaCard(id = "r_high", color = CardColor.ROJO, kind = CardKind.NUMERIC, number = 9)
        val p1 = base.players[0].copy(hand = listOf(rLow))
        val p2 = base.players[1].copy(hand = listOf(rHigh))
        val proc = PendingProcedure(
            id = "proc_cp",
            type = PendingProcedureType.COLOR_PROHIBIDO,
            skillSlotNumber = 8,
            skillName = "Color Prohibido",
            activatorPlayerId = p1.id,
            currentResponderId = p1.id
        )
        val stalemateSetup = base.copy(
            players = listOf(p1, p2),
            activeColor = CardColor.ROJO,
            discardPile = listOf(ArcanaCard(id = "top_b", color = CardColor.AZUL, kind = CardKind.NUMERIC, number = 5)),
            pendingProcedure = proc,
            phase = GamePhase.PROCEDURE_PAUSED
        )
        val result = ArcanaGameEngine.resolveColorProhibido(stalemateSetup, CardColor.ROJO)
        assertEquals(GamePhase.FINISHED, result.phase)
        assertTrue(result.winnerRecorded)
        assertEquals(p1.id, result.winnerId)
        assertEquals(2, result.finalScores.size)
        assertEquals(2, result.finalScores.first { it.playerId == p1.id }.numericSum)
        assertTrue(result.matchAwards.isNotEmpty())
        assertEquals(2, result.matchAwards.map { it.playerId }.toSet().size)
    }

    @Test
    fun resolveMezclaImperfectaPreserves112AndLockedCards() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = players(4),
            selectedSkillSlots = (1..16).toList(),
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(7)
        )
        val lockedCard = base.players[1].hand.first()
        val withLock = base.copy(
            lockedCards = listOf(
                LockedCardState(
                    cardId = lockedCard.id,
                    ownerPlayerId = base.players[1].id,
                    effectId = "eff_lock_test"
                )
            ),
            pendingProcedure = PendingProcedure(
                id = "proc_mz",
                type = PendingProcedureType.MEZCLA_IMPERFECTA,
                skillSlotNumber = 1,
                skillName = "Mezcla Imperfecta",
                activatorPlayerId = base.players[0].id,
                currentResponderId = base.players[0].id
            ),
            phase = GamePhase.PROCEDURE_PAUSED
        )
        val after = ArcanaGameEngine.resolveMezclaImperfecta(
            state = withLock,
            activatorId = base.players[0].id,
            fewerPlayerIds = listOf(base.players[0].id),
            random = Random(9)
        )
        val inventory = DeckFactory.verifyInventory(after)
        assertTrue("Expected valid 112-card inventory: ${inventory.details}", inventory.isValid)
        assertTrue(
            "Locked card must stay in owner's hand",
            after.players.first { it.id == base.players[1].id }.hand.any { it.id == lockedCard.id }
        )
    }

    @Test
    fun resolveMezclaImperfectaDrawsWhenEndingWithSingleNonNumericCard() {
        val full = DeckFactory.createDeck((1..16).toList())
        val special = full.first { it.kind == CardKind.SPECIAL }
        val skip = full.first { it.kind == CardKind.SKIP }
        val usedIds = setOf(special.id, skip.id)
        val rest = full.filterNot { it.id in usedIds }
        val p1 = Player(id = "p1", name = "A", type = PlayerType.HUMAN, hand = listOf(special))
        val p2 = Player(id = "p2", name = "B", type = PlayerType.HUMAN, hand = listOf(skip))
        val topDiscard = rest.first()
        val drawPile = rest.drop(1)
        val setup = EnCasaGameState(
            phase = GamePhase.PROCEDURE_PAUSED,
            players = listOf(p1, p2),
            selectedSkillSlots = (1..16).toList(),
            drawPile = drawPile,
            discardPile = listOf(topDiscard),
            activeColor = topDiscard.color ?: CardColor.ROJO,
            currentPlayerIndex = 0,
            turnNumber = 2,
            pendingProcedure = PendingProcedure(
                id = "proc_mz_single",
                type = PendingProcedureType.MEZCLA_IMPERFECTA,
                skillSlotNumber = 1,
                skillName = "Mezcla Imperfecta",
                activatorPlayerId = p1.id,
                currentResponderId = p1.id
            )
        )
        val after = ArcanaGameEngine.resolveMezclaImperfecta(
            state = setup,
            activatorId = p1.id,
            fewerPlayerIds = null,
            random = Random(3)
        )
        assertTrue(DeckFactory.verifyInventory(after).isValid)
        for (p in after.players) {
            assertTrue(
                "Player ${p.id} with single non-numeric card must draw until numeric or cap 4",
                p.hand.size in 2..DeckFactory.MAX_NORMAL_DRAW || p.hand.any { it.kind == CardKind.NUMERIC }
            )
        }
    }

    @Test
    fun verifyIntegrityOrLogBlocksCorruptedTransition() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = players(2),
            selectedSkillSlots = (1..16).toList(),
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(11)
        )
        val duplicated = base.copy(drawPile = base.drawPile + base.drawPile.first())
        val guarded = ArcanaGameEngine.verifyIntegrityOrLog(base, duplicated, "Prueba")
        assertTrue(DeckFactory.verifyInventory(guarded).isValid)
        assertEquals(base.drawPile.size, guarded.drawPile.size)
        assertTrue(guarded.history.any { it.category == "INTEGRIDAD" })
    }

    @Test
    fun stepGolpeEnCadenaAppliesAccumulatedPenaltyToAllPassers() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = players(3),
            selectedSkillSlots = (1..16).toList(),
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(13)
        )
        val proc = PendingProcedure(
            id = "proc_gc",
            type = PendingProcedureType.GOLPE_EN_CADENA,
            skillSlotNumber = 12,
            skillName = "Golpe en Cadena",
            activatorPlayerId = "p1",
            currentResponderId = "p1"
        )
        val paused = base.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = proc)
        val started = ArcanaGameEngine.startGolpeEnCadena(paused, TurnDirection.CLOCKWISE)
        val p2Before = started.players.first { it.id == "p2" }.hand.size
        val p3Before = started.players.first { it.id == "p3" }.hand.size
        val afterPass1 = ArcanaGameEngine.stepGolpeEnCadena(started, acceptPenalty = false)
        assertEquals(5, afterPass1.pendingProcedure?.chainPenalty)
        // Second player also passes -> all other players passed, so both p2 and p3 get +5
        val finalChain = ArcanaGameEngine.stepGolpeEnCadena(afterPass1, acceptPenalty = false)
        assertTrue(finalChain.pendingProcedure?.revealReady == true)
        assertEquals(p2Before + 5, finalChain.players.first { it.id == "p2" }.hand.size)
        assertEquals(p3Before + 5, finalChain.players.first { it.id == "p3" }.hand.size)
    }

    @Test
    fun bajoCeroAndMalaFortunaAreIndependentAndMalaFortunaLasts5Turns() {
        val base = ArcanaGameEngine.startNewGame(
            playersInput = players(3),
            selectedSkillSlots = (1..16).toList(),
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(21)
        )
        val bcProc = PendingProcedure(
            id = "proc_bc",
            type = PendingProcedureType.BAJO_CERO,
            skillSlotNumber = 5,
            skillName = "Bajo Cero",
            activatorPlayerId = "p1",
            currentResponderId = "p1"
        )
        val afterBc = ArcanaGameEngine.resolveBajoCero(base.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = bcProc), "p2")
        val mfProc = PendingProcedure(
            id = "proc_mf",
            type = PendingProcedureType.MALA_FORTUNA,
            skillSlotNumber = 14,
            skillName = "Mala Fortuna",
            activatorPlayerId = "p1",
            currentResponderId = "p1"
        )
        val afterBoth = ArcanaGameEngine.resolveMalaFortuna(afterBc.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = mfProc), "p3")
        val frozen = afterBoth.activeEffects.firstOrNull { it.type == ActiveEffectType.BAJO_CERO }
        val fortuna = afterBoth.activeEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }
        assertNotNull(frozen)
        assertNotNull(fortuna)
        assertEquals("p2", frozen?.targetPlayerId)
        assertEquals("p3", fortuna?.targetPlayerId)
        assertEquals(5, fortuna?.initialTurns)
        assertEquals(5, fortuna?.remainingTurns)
    }

    @Test
    fun characterRosterHas21UniqueAndHandlesBotReassignmentAndHumanLock() {
        assertEquals(21, ArcanaCharacters.ALL.size)
        assertEquals(21, ArcanaCharacters.ALL.map { it.id }.toSet().size)
        assertEquals(21, ArcanaCharacters.ALL.map { it.defaultName }.toSet().size)
        assertEquals((0..20).toList(), ArcanaCharacters.ALL.map { it.renderIndex }.sorted())

        val h1 = Player(id = "h1", name = "Ana", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[0].id)
        val h2 = Player(id = "h2", name = "Luis", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[1].id)
        val b1 = Player(id = "b1", name = "Bot", type = PlayerType.BOT, characterId = ArcanaCharacters.ALL[2].id)
        val group = listOf(h1, h2, b1)

        val stealHuman = ArcanaCharacters.selectCharacter(group, "h1", ArcanaCharacters.ALL[1].id, applyDefaultName = false)
        assertTrue(stealHuman is CharacterSelectionResult.OccupiedByHuman)

        val stealBot = ArcanaCharacters.selectCharacter(group, "h1", ArcanaCharacters.ALL[2].id, applyDefaultName = false)
        assertTrue(stealBot is CharacterSelectionResult.Applied)
        val applied = stealBot as CharacterSelectionResult.Applied
        assertEquals(ArcanaCharacters.ALL[2].id, applied.updatedPlayers.first { it.id == "h1" }.characterId)
        assertNotEquals(ArcanaCharacters.ALL[2].id, applied.updatedPlayers.first { it.id == "b1" }.characterId)
    }

    @Test
    fun careerStatsAreIdempotentMergeSafelyAndCapHistory() {
        val m1 = CareerMatchSummary(matchId = "12345_p1_10", roomCode = "12345", finishedAtMs = 100L, won = true, playerCount = 4, cardsPlayed = 8, skillsUsed = 2, turnsSurvived = 10)
        val m2 = CareerMatchSummary(matchId = "54321_p2_14", roomCode = "54321", finishedAtMs = 200L, won = false, playerCount = 3, cardsPlayed = 5, skillsUsed = 1, turnsSurvived = 14)

        val s1 = AccountCareerStats().recordMatch(m1)
        val s1Dup = s1.recordMatch(m1)
        assertEquals(1, s1Dup.gamesPlayed)
        assertEquals(1, s1Dup.wins)
        assertEquals(0, s1Dup.losses)
        assertEquals(100, s1Dup.winRatePercent)

        val s2 = AccountCareerStats().recordMatch(m2)
        val merged = s1.mergeWith(s2)
        assertEquals(2, merged.recentMatches.size)
        assertEquals(m2.matchId, merged.recentMatches.first().matchId)

        var capped = AccountCareerStats()
        for (i in 1..25) {
            capped = capped.recordMatch(
                CareerMatchSummary(matchId = "room_$i", roomCode = "10000", finishedAtMs = i.toLong(), won = i % 2 == 0)
            )
        }
        assertEquals(25, capped.gamesPlayed)
        assertEquals(AccountCareerStats.MAX_RECENT_MATCHES, capped.recentMatches.size)
    }

    @Test
    fun onlineRoomSnapshotPreservesFourCardDiscardAndPlayerStats() {
        val cards = (1..4).map { i ->
            ArcanaCard(id = "c$i", color = CardColor.AZUL, kind = CardKind.NUMERIC, number = i)
        }
        val stats = PlayerMatchStats(playerId = "u1", cardsPlayed = 9, specialCardsPlayed = 3, turnsSurvived = 12)
        val rawMap = mapOf<String, Any?>(
            "roomCode" to "12345",
            "hostUid" to "u1",
            "status" to "FINISHED",
            "maxPlayers" to 4,
            "memberUids" to listOf("u1"),
            "players" to listOf(mapOf("id" to "u1", "uid" to "u1", "name" to "Ana")),
            "activeColor" to "AZUL",
            "direction" to "CLOCKWISE",
            "currentPlayerIndex" to 0,
            "turnNumber" to 12,
            "discardTop" to cards.map { cardToMap(it) },
            "playerStats" to mapOf("u1" to playerStatsToMap(stats))
        )
        val snap = OnlineRoomSnapshot.fromMap(rawMap)
        assertEquals(4, snap.discardTop.size)
        assertEquals(cards.map { it.id }, snap.discardTop.map { it.id })
        assertEquals(9, snap.playerStats["u1"]?.cardsPlayed)
        assertEquals(3, snap.playerStats["u1"]?.specialCardsPlayed)
        assertEquals(9, snap.toProjectedGameState("u1", emptyList()).playerStats["u1"]?.cardsPlayed)
    }
}
