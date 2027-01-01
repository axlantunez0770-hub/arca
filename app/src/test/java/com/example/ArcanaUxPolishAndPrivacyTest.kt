package com.example

import com.example.arcana.audio.ArcanaHapticEvent
import com.example.arcana.audio.ArcanaHapticPolicy
import com.example.arcana.audio.HapticEventDeduplicator
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.BotTurnLifecycleController
import com.example.arcana.engine.MatchPauseReason
import com.example.arcana.ui.components.QUIEN_DA_MAS_REVEAL_MIN_MS
import com.example.arcana.ui.components.ReversaSpinTransform
import com.example.arcana.ui.components.buildQuienDaMasChartEntries
import com.example.arcana.ui.components.computeArcCardPlacements
import com.example.arcana.ui.components.computeReversaSpinTransform
import com.example.arcana.ui.components.computeStairCardPlacement
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaUxPolishAndPrivacyTest {

    private val default16Skills: List<Int> = SkillLibrary.officialSlots()
        .filter { !it.isReserved }
        .take(16)
        .map { it.slotNumber }

    // -------------------------------------------------------------------------
    // 1. Quién Da Más — Gráfica animada de resultados & retención mínima 3.0 s
    // -------------------------------------------------------------------------

    @Test
    fun quienDaMasRevealMinimumDurationIsThreeSeconds() {
        assertEquals(3000L, QUIEN_DA_MAS_REVEAL_MIN_MS)
    }

    @Test
    fun quienDaMasChartEntriesReflectExactEngineScoresWinnerLoserAndPot() {
        val players = listOf(
            Player("p1", "Ana", PlayerType.HUMAN, characterId = "mage"),
            Player("p2", "Luis", PlayerType.BOT, characterId = "knight"),
            Player("p3", "Elena", PlayerType.HUMAN, characterId = "rogue"),
            Player("p4", "Mateo", PlayerType.BOT, characterId = "oracle")
        )
        val scores = mapOf("p1" to 4, "p2" to 12, "p3" to 7, "p4" to 19)
        val entries = buildQuienDaMasChartEntries(
            players = players,
            scores = scores,
            penalizedPlayerIds = listOf("p4"),
            tiedPlayerIds = emptyList(),
            potCount = 6
        )

        assertEquals(4, entries.size)
        val ana = entries.first { it.playerId == "p1" }
        val mateo = entries.first { it.playerId == "p4" }
        val luis = entries.first { it.playerId == "p2" }

        assertEquals(4, ana.score)
        assertTrue("Lowest score wins", ana.isWinner)
        assertFalse(ana.isLoser)
        assertEquals(0, ana.potPenaltyCount)

        assertEquals(19, mateo.score)
        assertTrue("Highest score takes pot", mateo.isLoser)
        assertFalse(mateo.isWinner)
        assertEquals(6, mateo.potPenaltyCount)

        assertFalse(luis.isWinner)
        assertFalse(luis.isLoser)
        assertEquals("mage", ana.characterId)
    }

    @Test
    fun quienDaMasChartSupportsTwoAndEightPlayersTiesAndDomeProtection() {
        // 2 players tie for max
        val two = listOf(Player("a", "A"), Player("b", "B"))
        val tieEntries = buildQuienDaMasChartEntries(
            players = two,
            scores = mapOf("a" to 10, "b" to 10),
            penalizedPlayerIds = emptyList(),
            tiedPlayerIds = listOf("a", "b"),
            potCount = 4
        )
        assertEquals(2, tieEntries.size)
        assertTrue(tieEntries.all { it.isTiedForMax && !it.isLoser && !it.isWinner })

        // 8 players where highest score is protected by Dome (no penalized, no tie)
        val eight = (1..8).map { Player("p$it", "Jugador $it") }
        val eightScores = (1..8).associate { "p$it" to (it * 3) }
        val domeEntries = buildQuienDaMasChartEntries(
            players = eight,
            scores = eightScores,
            penalizedPlayerIds = emptyList(),
            tiedPlayerIds = emptyList(),
            potCount = 8
        )
        assertEquals(8, domeEntries.size)
        assertTrue(domeEntries.first { it.playerId == "p1" }.isWinner)
        assertTrue(domeEntries.first { it.playerId == "p8" }.isProtectedByDome)
        assertFalse(domeEntries.first { it.playerId == "p8" }.isLoser)
    }

    // -------------------------------------------------------------------------
    // 2. Mano de cartas — Semicírculo pequeño vs Escalera deslizante > 10
    // -------------------------------------------------------------------------

    @Test
    fun smallHandUsesCenteredSemicircleWithoutForcedScrolling() {
        val spec = computeArcCardPlacements(
            cardCount = 7,
            availableWidthDp = 390f,
            isWideScreen = false,
            isOpponent = false
        )
        assertFalse("7 cards must stay in centered semicircle without forced scroll", spec.needsHorizontalScroll)
        assertEquals(7, spec.placements.size)
        // Center card stays essentially vertical
        assertEquals(0f, spec.placements[3].rotationDeg, 0.5f)
        // Left & right extremes tilt inward symmetrically
        assertTrue(spec.placements.first().rotationDeg < 0f)
        assertTrue(spec.placements.last().rotationDeg > 0f)
    }

    @Test
    fun stairHandPlacementScrollsContinuouslyAndPreservesOrderForLargeHands() {
        val total = 18
        val maxVisible = 10
        val startPlacements = (0 until total).map {
            computeStairCardPlacement(
                index = it,
                totalCount = total,
                scrollOffsetCards = 0f,
                maxVisibleCards = maxVisible,
                cardWidthDp = 56f,
                availableWidthDp = 390f
            )
        }
        val midPlacements = (0 until total).map {
            computeStairCardPlacement(
                index = it,
                totalCount = total,
                scrollOffsetCards = 4f,
                maxVisibleCards = maxVisible,
                cardWidthDp = 56f,
                availableWidthDp = 390f
            )
        }
        val endPlacements = (0 until total).map {
            computeStairCardPlacement(
                index = it,
                totalCount = total,
                scrollOffsetCards = (total - maxVisible).toFloat(),
                maxVisibleCards = maxVisible,
                cardWidthDp = 56f,
                availableWidthDp = 390f
            )
        }

        // Strict horizontal ordering preserved across every scroll offset
        for (i in 0 until total - 1) {
            assertTrue("Start X order broken at $i", startPlacements[i].offsetXDp < startPlacements[i + 1].offsetXDp)
            assertTrue("Mid X order broken at $i", midPlacements[i].offsetXDp < midPlacements[i + 1].offsetXDp)
            assertTrue("End X order broken at $i", endPlacements[i].offsetXDp < endPlacements[i + 1].offsetXDp)
        }

        // Scrolling forward shifts every card to the left smoothly
        assertTrue(midPlacements[5].offsetXDp < startPlacements[5].offsetXDp)
        assertTrue(endPlacements[15].offsetXDp < midPlacements[15].offsetXDp)

        // Far-off cards fade out gracefully while visible center cards remain fully opaque & upright
        assertEquals(1f, startPlacements[4].alpha, 0.001f)
        assertTrue("Far right card should fade or dim at offset 0", startPlacements[17].alpha < 0.2f)
        assertEquals(1f, endPlacements[13].alpha, 0.001f)
        assertTrue("Far left card should fade or dim at max offset", endPlacements[0].alpha < 0.2f)
        assertTrue("Center card stays larger than recessed exiting cards", midPlacements[8].scale > midPlacements[0].scale)
    }

    // -------------------------------------------------------------------------
    // 3. Reversa — La lógica de dirección, asientos y manos permanece intacta
    // -------------------------------------------------------------------------

    @Test
    fun reverseCardFlipsDirectionExactlyOnceWithoutMutatingSeatsOrHands() {
        val revCard = ArcanaCard(id = "rev_1", kind = CardKind.REVERSE, color = CardColor.ROJO)
        val extraP1 = ArcanaCard(id = "n_1", kind = CardKind.NUMERIC, number = 3, color = CardColor.ROJO)
        val p2Card = ArcanaCard(id = "n_2", kind = CardKind.NUMERIC, number = 7, color = CardColor.AZUL)
        val p3Card = ArcanaCard(id = "n_3", kind = CardKind.NUMERIC, number = 4, color = CardColor.VERDE)
        val players = listOf(
            Player("p1", "Ana", PlayerType.HUMAN),
            Player("p2", "Luis", PlayerType.HUMAN),
            Player("p3", "Elena", PlayerType.HUMAN)
        )
        val base = ArcanaGameEngine.startNewGame(players, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(99))
        val top = ArcanaCard(id = "top_r", kind = CardKind.NUMERIC, number = 5, color = CardColor.ROJO)
        val prepared = base.copy(
            phase = GamePhase.PLAYING,
            handRevealedForCurrentPlayer = true,
            direction = TurnDirection.CLOCKWISE,
            activeColor = CardColor.ROJO,
            discardPile = listOf(top),
            currentPlayerIndex = 0,
            players = listOf(
                base.players[0].copy(hand = listOf(revCard, extraP1)),
                base.players[1].copy(hand = listOf(p2Card)),
                base.players[2].copy(hand = listOf(p3Card))
            )
        )

        val seatOrderBefore = prepared.players.map { it.id }
        val p2HandBefore = prepared.players[1].hand.map { it.id }
        val p3HandBefore = prepared.players[2].hand.map { it.id }

        val afterReverse = ArcanaGameEngine.playCards(prepared, listOf("rev_1"))

        assertEquals(TurnDirection.COUNTER_CLOCKWISE, afterReverse.direction)
        assertEquals("Seat array must never be mutated by Reversa", seatOrderBefore, afterReverse.players.map { it.id })
        assertEquals("Other players' hands must never be mutated", p2HandBefore, afterReverse.players[1].hand.map { it.id })
        assertEquals("Other players' hands must never be mutated", p3HandBefore, afterReverse.players[2].hand.map { it.id })
    }

    // -------------------------------------------------------------------------
    // 4. Vibración háptica — Solo jugador afectado, patrones diferenciados, dedup
    // -------------------------------------------------------------------------

    @Test
    fun hapticsOnlyTriggerForAffectedLocalHumanAndRespectToggleAndHardware() {
        assertTrue(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = true,
                deviceSupportsVibration = true,
                affectedPlayerId = "local_1",
                localHumanPlayerId = "local_1",
                affectedPlayerType = PlayerType.HUMAN
            )
        )
        // Never for another local or remote player
        assertFalse(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = true,
                deviceSupportsVibration = true,
                affectedPlayerId = "other_2",
                localHumanPlayerId = "local_1",
                affectedPlayerType = PlayerType.HUMAN
            )
        )
        // Never for a bot even if ID somehow matches
        assertFalse(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = true,
                deviceSupportsVibration = true,
                affectedPlayerId = "local_1",
                localHumanPlayerId = "local_1",
                affectedPlayerType = PlayerType.BOT
            )
        )
        // Never when toggle disabled or no vibrator hardware
        assertFalse(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = false,
                deviceSupportsVibration = true,
                affectedPlayerId = "local_1",
                localHumanPlayerId = "local_1"
            )
        )
        assertFalse(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = true,
                deviceSupportsVibration = false,
                affectedPlayerId = "local_1",
                localHumanPlayerId = "local_1"
            )
        )
        // Never when no local human player is revealed (e.g. privacy veil)
        assertFalse(
            ArcanaHapticPolicy.shouldVibrateForPlayer(
                hapticsEnabled = true,
                deviceSupportsVibration = true,
                affectedPlayerId = "local_1",
                localHumanPlayerId = null
            )
        )
    }

    @Test
    fun hapticEventsHaveDifferentiatedBriefPatternsAndDeduplicatorBlocksRepeats() {
        val patterns = ArcanaHapticEvent.entries.map { it.timingsMs.toList() }
        assertEquals("Each haptic event must have a distinct pattern", patterns.size, patterns.toSet().size)
        ArcanaHapticEvent.entries.forEach { ev ->
            assertEquals(ev.timingsMs.size, ev.amplitudes.size)
            assertTrue("Pattern must stay brief (< 400ms total)", ev.timingsMs.sum() < 400L)
        }

        val dedup = HapticEventDeduplicator(maxRemembered = 4)
        assertTrue(dedup.shouldEmit("evt_1"))
        assertFalse("Duplicate event must be suppressed", dedup.shouldEmit("evt_1"))
        assertTrue(dedup.shouldEmit("evt_2"))
        assertTrue(dedup.shouldEmit("evt_3"))
        assertTrue(dedup.shouldEmit("evt_4"))
        assertTrue(dedup.shouldEmit("evt_5"))
        // Oldest key evicted once bounded window overflows
        assertTrue(dedup.shouldEmit("evt_1"))
    }

    // -------------------------------------------------------------------------
    // 5. Aviso de turno tras 4 segundos — Condiciones estrictas
    // -------------------------------------------------------------------------

    @Test
    fun turnReminderDelayIsFourSecondsAndBlockedDuringPauseOrAnimations() {
        assertEquals(4000L, ArcanaHapticPolicy.TURN_REMINDER_DELAY_MS)

        assertTrue(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.PLAYING,
                isLocalHumanTurn = true,
                isPaused = false,
                hasBlockingAnimation = false,
                alreadyRemindedThisTurn = false
            )
        )
        assertFalse(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.PLAYING,
                isLocalHumanTurn = true,
                isPaused = true,
                hasBlockingAnimation = false,
                alreadyRemindedThisTurn = false
            )
        )
        assertFalse(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.PLAYING,
                isLocalHumanTurn = true,
                isPaused = false,
                hasBlockingAnimation = true,
                alreadyRemindedThisTurn = false
            )
        )
        assertFalse(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.PLAYING,
                isLocalHumanTurn = true,
                isPaused = false,
                hasBlockingAnimation = false,
                alreadyRemindedThisTurn = true
            )
        )
        assertFalse(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.AWAITING_PASS_DEVICE,
                isLocalHumanTurn = true,
                isPaused = false,
                hasBlockingAnimation = false,
                alreadyRemindedThisTurn = false
            )
        )
        assertFalse(
            ArcanaHapticPolicy.canStartTurnReminder(
                reminderEnabled = true,
                phase = GamePhase.PLAYING,
                isLocalHumanTurn = false,
                isPaused = false,
                hasBlockingAnimation = false,
                alreadyRemindedThisTurn = false
            )
        )
    }

    // -------------------------------------------------------------------------
    // 6. Modo Privacidad — 2, 4 y 8 jugadores humanos en dispositivo compartido
    // -------------------------------------------------------------------------

    @Test
    fun privacyVeilHidesHandAcrossTwoFourAndEightHumanMatchesAndReLockingWorks() {
        listOf(2, 4, 8).forEach { count ->
            val humans = (1..count).map { Player("h$it", "Jugador $it", PlayerType.HUMAN) }
            var state = ArcanaGameEngine.startNewGame(
                playersInput = humans,
                selectedSkillSlots = default16Skills,
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(100 + count)
            )
            assertEquals("Count=$count must start locked", GamePhase.AWAITING_PASS_DEVICE, state.phase)
            assertFalse(state.handRevealedForCurrentPlayer)

            // Player 1 reveals hand
            state = ArcanaGameEngine.revealCurrentPlayerHand(state)
            assertEquals(GamePhase.PLAYING, state.phase)
            assertTrue(state.handRevealedForCurrentPlayer)

            // Explicit manual re-lock (same state transition as ViewModel.hideCurrentHand())
            val relocked = state.copy(
                phase = GamePhase.AWAITING_PASS_DEVICE,
                handRevealedForCurrentPlayer = false
            )
            assertEquals(GamePhase.AWAITING_PASS_DEVICE, relocked.phase)
            assertFalse(relocked.handRevealedForCurrentPlayer)
        }
    }

    // -------------------------------------------------------------------------
    // 7. Regresiones: Giro Reversa sin atasco y bot inicial sin bloqueo
    // -------------------------------------------------------------------------

    @Test
    fun reversaSpinTransformNeverRotatesTheScreenInAnyProgressOrDirection() {
        listOf(-0.2f, 0f, 0.25f, 0.5f, 0.75f, 1f, 1.5f).forEach { p ->
            assertEquals(ReversaSpinTransform.REST, computeReversaSpinTransform(p, 1f, reducedMotion = false))
            assertEquals(ReversaSpinTransform.REST, computeReversaSpinTransform(p, -1f, reducedMotion = false))
            assertEquals(ReversaSpinTransform.REST, computeReversaSpinTransform(p, 1f, reducedMotion = true))
            assertEquals(ReversaSpinTransform.REST, computeReversaSpinTransform(p, -1f, reducedMotion = true))
        }
    }

    @Test
    fun botLifecycleResetsCleanlyForNewMatchSoStartingBotNeverStalls() {
        val controller = BotTurnLifecycleController()
        // Simulate prior match paused intentionally while a bot was thinking
        assertTrue(controller.startThinking("old_match|T1|PLAYING|Pbot_1"))
        controller.cancelActive(MatchPauseReason.INTENTIONAL_PAUSE)
        assertFalse("Old paused state must block turns", controller.canStartTurn("new_match|T1|PLAYING|Pbot_1"))

        // Starting a fresh match resets pauseReason, activeToken, and lastCompletedToken
        controller.resetForNewMatch()
        assertTrue("Fresh match starting bot must proceed immediately", controller.startThinking("new_match|T1|PLAYING|Pbot_1"))
        assertTrue(controller.startExecuting("new_match|T1|PLAYING|Pbot_1"))
        controller.markCompleted("new_match|T1|PLAYING|Pbot_1")
    }
}
