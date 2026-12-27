package com.example.arcana

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.MatchRecordEngine
import com.example.arcana.online.OnlineRoomSnapshot
import com.example.arcana.online.OnlineRoomStatus
import com.example.arcana.online.OnlineSeat
import com.example.arcana.online.engineStateFromMap
import com.example.arcana.online.engineStateToMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ArcanaFourthPackageTest {

    private fun numeric(id: String, color: CardColor, number: Int) = ArcanaCard(
        id = id,
        kind = CardKind.NUMERIC,
        color = color,
        number = number
    )

    private fun action(id: String, color: CardColor, kind: CardKind) = ArcanaCard(
        id = id,
        kind = kind,
        color = color
    )

    private fun baseState(
        topCard: ArcanaCard,
        activeColor: CardColor = topCard.color ?: CardColor.AZUL,
        p0Hand: List<ArcanaCard>,
        p1Hand: List<ArcanaCard> = listOf(numeric("b1", CardColor.VERDE, 3), numeric("b2", CardColor.ROJO, 4)),
        p0Type: PlayerType = PlayerType.HUMAN,
        p1Type: PlayerType = PlayerType.BOT,
        drawPile: List<ArcanaCard> = listOf(
            numeric("d1", CardColor.AMARILLO, 9),
            numeric("d2", CardColor.VERDE, 2),
            numeric("d3", CardColor.ROJO, 5)
        ),
        activeEffects: List<ActiveEffect> = emptyList()
    ): EnCasaGameState = EnCasaGameState(
        matchId = "test_match_4",
        phase = GamePhase.PLAYING,
        players = listOf(
            Player(id = "p0", name = "Lucía", type = p0Type, hand = p0Hand, characterId = "hechicero_astral"),
            Player(id = "p1", name = "Dorian", type = p1Type, hand = p1Hand, characterId = "caballero_carmesi")
        ),
        selectedSkillSlots = emptyList(),
        drawPile = drawPile,
        discardPile = listOf(topCard),
        activeColor = activeColor,
        currentPlayerIndex = 0,
        direction = TurnDirection.CLOCKWISE,
        turnNumber = 1,
        activeEffects = activeEffects
    )

    @Test
    fun multiCardSameNumber_allowedWhenFirstCardMatchesNumericTop() {
        val c1 = numeric("n1", CardColor.AZUL, 8)
        val c2 = numeric("n2", CardColor.ROJO, 8)
        val c3 = numeric("n3", CardColor.AMARILLO, 8)
        val c4 = numeric("n4", CardColor.VERDE, 8)
        val keep = numeric("k1", CardColor.ROJO, 1)
        val state = baseState(
            topCard = numeric("top", CardColor.AZUL, 8),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(c1, c2, c3, c4, keep)
        )
        val (valid, err) = ArcanaGameEngine.canChainCards(state, state.players[0], listOf(c1, c2, c3, c4))
        assertTrue("Expected 4 same-number cards to be valid, got: $err", valid)

        val after = ArcanaGameEngine.playCards(state, listOf(c1.id, c2.id, c3.id, c4.id), Random(42))
        assertEquals(1, after.players[0].hand.size)
        assertEquals(c4.id, after.topDiscard?.id)
        assertEquals(CardColor.VERDE, after.activeColor)
        assertEquals(4, after.playerStats["p0"]?.cardsPlayed)
        assertEquals(1, after.playerStats["p0"]?.multiCardChainsPlayed)
    }

    @Test
    fun multiCardSameNumber_allowedWhenFirstCardMatchesSkipOrReverseTop() {
        val cBlue = numeric("n1", CardColor.AZUL, 8)
        val cRed = numeric("n2", CardColor.ROJO, 8)
        val cYellow = numeric("n3", CardColor.AMARILLO, 8)
        val keep = numeric("k1", CardColor.VERDE, 2)

        val onSkip = baseState(
            topCard = action("top_skip", CardColor.AZUL, CardKind.SKIP),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(cBlue, cRed, cYellow, keep)
        )
        assertTrue(ArcanaGameEngine.canChainCards(onSkip, onSkip.players[0], listOf(cBlue, cRed, cYellow)).first)

        val onReverse = baseState(
            topCard = action("top_rev", CardColor.AZUL, CardKind.REVERSE),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(cBlue, cRed, cYellow, keep)
        )
        assertTrue(ArcanaGameEngine.canChainCards(onReverse, onReverse.players[0], listOf(cBlue, cRed, cYellow)).first)
    }

    @Test
    fun multiCardSameNumber_rejectsInvalidFirstCardAndMixedNumbersAndLastCardMulti() {
        val cBlue = numeric("n1", CardColor.AZUL, 8)
        val cRed = numeric("n2", CardColor.ROJO, 8)
        val cMixed = numeric("m1", CardColor.ROJO, 7)
        val keep = numeric("k1", CardColor.VERDE, 2)

        val state = baseState(
            topCard = numeric("top", CardColor.AZUL, 5),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(cRed, cBlue, cMixed, keep)
        )
        // First card (8 rojo) does NOT match 5 azul
        assertFalse(ArcanaGameEngine.canChainCards(state, state.players[0], listOf(cRed, cBlue)).first)
        // Mixed numbers rejected even when first card is valid
        assertFalse(ArcanaGameEngine.canChainCards(state, state.players[0], listOf(cBlue, cMixed)).first)
        // Cannot win by throwing ALL remaining cards in a multi-card chain
        val exactTwo = baseState(
            topCard = numeric("top", CardColor.AZUL, 5),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(cBlue, cRed)
        )
        assertFalse(ArcanaGameEngine.canChainCards(exactTwo, exactTwo.players[0], listOf(cBlue, cRed)).first)
    }

    @Test
    fun multiCardSameNumber_respectsColorProhibido() {
        val cBlue = numeric("n1", CardColor.AZUL, 8)
        val cRed = numeric("n2", CardColor.ROJO, 8)
        val keep = numeric("k1", CardColor.VERDE, 2)
        val bannedRed = ActiveEffect(
            id = "eff_ban_red",
            type = ActiveEffectType.COLOR_PROHIBIDO,
            sourcePlayerId = "p1",
            colorParam = CardColor.ROJO,
            remainingTurns = 2,
            initialTurns = 2,
            startsOnNextPlayer = false
        )
        val state = baseState(
            topCard = numeric("top", CardColor.AZUL, 5),
            activeColor = CardColor.AZUL,
            p0Hand = listOf(cBlue, cRed, keep),
            activeEffects = listOf(bannedRed)
        )
        assertFalse(ArcanaGameEngine.canChainCards(state, state.players[0], listOf(cBlue, cRed)).first)
    }

    @Test
    fun botStep_drawsOneCardWithoutSimultaneouslyPlayingIt() {
        val unplayableHand = listOf(numeric("u1", CardColor.ROJO, 2))
        val matchingDraw = numeric("d_match", CardColor.AZUL, 7)
        val state = baseState(
            topCard = numeric("top", CardColor.AZUL, 5),
            activeColor = CardColor.AZUL,
            p0Hand = unplayableHand,
            p0Type = PlayerType.BOT,
            drawPile = listOf(matchingDraw, numeric("d2", CardColor.VERDE, 9))
        )
        val step1 = ArcanaBotEngine.performBotTurnStep(state, Random(1))
        assertEquals(2, step1.players[0].hand.size)
        assertEquals(1, step1.drawsThisTurn)
        assertEquals("Bot must NOT discard on the same step it draws", 1, step1.discardPile.size)
        assertEquals(0, step1.currentPlayerIndex)

        val step2 = ArcanaBotEngine.performBotTurnStep(step1, Random(1))
        assertTrue("Bot should play the drawn matching card on the next step", step2.discardPile.size > 1)
    }

    @Test
    fun matchAwards_assignsOneUniqueCategoryPerParticipantWithoutWarp() {
        val players = listOf(
            Player(id = "p0", name = "Lucía", type = PlayerType.HUMAN, characterId = "hechicero_astral"),
            Player(id = "p1", name = "Dorian", type = PlayerType.BOT, characterId = "caballero_carmesi"),
            Player(id = "p2", name = "Morgana", type = PlayerType.BOT, characterId = "bruja_violeta")
        )
        val state = EnCasaGameState(
            matchId = "m_awards",
            phase = GamePhase.FINISHED,
            players = players,
            selectedSkillSlots = emptyList(),
            drawPile = emptyList(),
            discardPile = listOf(numeric("win", CardColor.ROJO, 1)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0,
            winnerId = "p0",
            playerStats = mapOf(
                "p0" to PlayerMatchStats(playerId = "p0", cardsPlayed = 10, validPlaysWithoutDraw = 8, turnsSurvived = 6),
                "p1" to PlayerMatchStats(playerId = "p1", attacksSent = 4, skipsSent = 3, cardsPlayed = 6, turnsSurvived = 6),
                "p2" to PlayerMatchStats(playerId = "p2", penaltyCardsDrawn = 7, cardsDrawn = 9, turnsSurvived = 6)
            )
        )
        val awards = MatchRecordEngine.buildMatchAwards(state, setOf("p0"))
        assertEquals(3, awards.size)
        assertEquals(3, awards.map { it.playerId }.toSet().size)
        assertEquals(3, awards.map { it.categoryId }.toSet().size)
        awards.forEach { award ->
            assertFalse(award.title.contains("warp", ignoreCase = true))
            assertFalse(award.description.contains("warp", ignoreCase = true))
            assertTrue(award.statLabel.isNotBlank())
        }
    }

    @Test
    fun victoryRecording_isIdempotentAndPreservesLastWinningCards() {
        val winCard = numeric("win_card", CardColor.AMARILLO, 4)
        val state = baseState(
            topCard = numeric("top", CardColor.AMARILLO, 9),
            activeColor = CardColor.AMARILLO,
            p0Hand = listOf(winCard)
        )
        val afterWin = ArcanaGameEngine.playCards(state, listOf(winCard.id), Random(12))
        assertEquals(GamePhase.FINISHED, afterWin.phase)
        assertTrue(afterWin.winnerRecorded)
        assertEquals(listOf(winCard), afterWin.lastWinningCards)
        val awardsFirst = afterWin.matchAwards
        assertTrue(awardsFirst.isNotEmpty())

        val secondCall = ArcanaGameEngine.finishMatchByEmptyDeck(afterWin)
        assertEquals(awardsFirst, secondCall.matchAwards)
        assertEquals(afterWin.lastWinningCards, secondCall.lastWinningCards)
        assertTrue(secondCall.winnerRecorded)
    }

    @Test
    fun onlineSerialization_preservesWinningCardsAwardsAndProfileDefaults() {
        val winCard = numeric("win_c", CardColor.VERDE, 6)
        val award = MatchAward(
            playerId = "u1",
            playerName = "Axl",
            characterId = "hechicero_astral",
            seatIndex = 0,
            categoryId = "mvp",
            title = "Estratega Imparable",
            description = "Cerró la partida sin perder el ritmo.",
            statLabel = "8 cartas",
            statValue = 8,
            isWinner = true
        )
        val score = PlayerScoreSummary("u1", "Axl", 0, 0, 0, true)
        val state = baseState(topCard = winCard, p0Hand = emptyList()).copy(
            phase = GamePhase.FINISHED,
            winnerId = "p0",
            lastWinningCards = listOf(winCard),
            matchAwards = listOf(award),
            finalScores = listOf(score),
            winnerRecorded = true
        )
        val roundTripped = engineStateFromMap(engineStateToMap(state))
        assertEquals(listOf(winCard), roundTripped.lastWinningCards)
        assertEquals(listOf(award), roundTripped.matchAwards)
        assertEquals(listOf(score), roundTripped.finalScores)
        assertTrue(roundTripped.winnerRecorded)

        val snap = OnlineRoomSnapshot(
            roomCode = "12345",
            hostUid = "u1",
            status = OnlineRoomStatus.FINISHED,
            maxPlayers = 4,
            memberUids = listOf("u1"),
            players = listOf(OnlineSeat("u1", "u1", "Axl", false, BotDifficulty.MEDIO, true, 0, 2, 100L, "hechicero_astral")),
            activeColor = CardColor.VERDE,
            direction = TurnDirection.CLOCKWISE,
            currentPlayerIndex = 0,
            turnNumber = 5,
            drawsThisTurn = 0,
            hasPlayedCardThisTurn = true,
            hasDrawnThisTurn = false,
            discardTop = listOf(winCard),
            drawPileCount = 10,
            selectedSkillSlots = emptyList(),
            activeEffects = emptyList(),
            pendingProcedurePublic = null,
            winnerId = "u1",
            finishReason = "Sin cartas",
            lastEffectBanner = null,
            lastActionId = "act1",
            version = 7,
            manualEndTurnMode = false,
            lastWinningCards = listOf(winCard),
            matchAwards = listOf(award),
            finalScores = listOf(score),
            winnerRecorded = true
        )
        val projected = snap.toProjectedGameState("u1", emptyList())
        assertEquals(listOf(winCard), projected.lastWinningCards)
        assertEquals(listOf(award), projected.matchAwards)
        assertEquals(listOf(score), projected.finalScores)
        assertTrue(projected.winnerRecorded)

        val profile = AccountProfile(
            displayName = "Axl",
            avatarColorIndex = 3,
            defaultCharacterId = "bruja_violeta",
            portraitIndex = 2,
            animationsEnabled = true,
            reducedMotion = false,
            muted = false,
            sfxVolume = 0.75f,
            turnReminderVibrationEnabled = true
        )
        assertNotEquals("", profile.displayName)
        assertEquals("bruja_violeta", profile.defaultCharacterId)
    }
}
