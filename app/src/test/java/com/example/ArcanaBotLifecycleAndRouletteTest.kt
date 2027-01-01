package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.BotTurnLifecycleController
import com.example.arcana.engine.BotTurnLifecycleState
import com.example.arcana.engine.MatchPauseReason
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaBotLifecycleAndRouletteTest {

    private val default16Skills: List<Int> = SkillLibrary.officialSlots()
        .filter { !it.isReserved }
        .take(16)
        .map { it.slotNumber }

    @Test
    fun exitingWhileBotThinkingRecoversCleanlyOnReturn() {
        val ctrl = BotTurnLifecycleController()
        val token = "m1|T1|PLAYING|Pbot1|D0|S1"

        assertTrue(ctrl.startThinking(token))
        assertEquals(BotTurnLifecycleState.THINKING, ctrl.state)
        assertFalse("Same token cannot start twice while thinking", ctrl.canStartTurn(token))

        // Player navigates away while bot is thinking
        ctrl.cancelActive(MatchPauseReason.NAVIGATION_AWAY)
        assertEquals(BotTurnLifecycleState.PAUSED, ctrl.state)
        assertEquals(MatchPauseReason.NAVIGATION_AWAY, ctrl.pauseReason)
        assertNull(ctrl.activeToken)
        assertFalse("Cannot execute while paused by navigation", ctrl.canStartTurn(token))

        // Player returns immediately (or after several minutes)
        assertTrue(ctrl.resume(MatchPauseReason.NAVIGATION_AWAY))
        assertEquals(BotTurnLifecycleState.RESUMING, ctrl.state)
        assertTrue("Interrupted turn token must be allowed to restart safely", ctrl.startThinking(token))
        assertTrue(ctrl.startExecuting(token))
        ctrl.markCompleted(token)
        assertEquals(BotTurnLifecycleState.COMPLETED, ctrl.state)
        assertFalse("Completed token must NEVER execute twice", ctrl.canStartTurn(token))
    }

    @Test
    fun intentionalPauseOverridesBackgroundResumeAndRepeatedResumesNeverLock() {
        val ctrl = BotTurnLifecycleController()
        val token = "m1|T2|PLAYING|Pbot2|D0|S2"

        assertTrue(ctrl.startThinking(token))
        ctrl.cancelActive(MatchPauseReason.INTENTIONAL_PAUSE)
        assertEquals(MatchPauseReason.INTENTIONAL_PAUSE, ctrl.pauseReason)

        // App goes to background and returns — intentional pause must remain respected!
        ctrl.pause(MatchPauseReason.APP_SUSPENDED)
        assertEquals(MatchPauseReason.INTENTIONAL_PAUSE, ctrl.pauseReason)
        assertFalse(ctrl.resume(MatchPauseReason.APP_SUSPENDED))
        assertFalse(ctrl.resume(MatchPauseReason.NAVIGATION_AWAY))
        assertFalse(ctrl.canStartTurn(token))

        // User explicitly presses CONTINUAR multiple times
        assertTrue(ctrl.resume(MatchPauseReason.INTENTIONAL_PAUSE))
        assertTrue(ctrl.resume(MatchPauseReason.INTENTIONAL_PAUSE))
        assertTrue(ctrl.startThinking(token))
    }

    @Test
    fun exitingDuringExecutionOrErrorReleasesLockSafely() {
        val ctrl = BotTurnLifecycleController()
        val token = "m1|T3|PLAYING|Pbot3|D0|S3"

        assertTrue(ctrl.startThinking(token))
        assertTrue(ctrl.startExecuting(token))
        assertEquals(BotTurnLifecycleState.EXECUTING, ctrl.state)

        // Simulate unexpected coroutine failure
        ctrl.releaseOnError()
        assertEquals(BotTurnLifecycleState.CANCELLED, ctrl.state)
        assertNull(ctrl.activeToken)

        // Must recover cleanly on next schedule attempt
        assertTrue(ctrl.startThinking(token))
        assertTrue(ctrl.startExecuting(token))
        ctrl.markCompleted(token)
        assertFalse(ctrl.startExecuting(token))
    }

    @Test
    fun ruletaRusaEnforcesExclusionOfficialOrderAndExactSixCardPenalty() {
        val players = listOf(
            Player("p1", "Activador", PlayerType.HUMAN),
            Player("p2", "Norte", PlayerType.BOT, BotDifficulty.MEDIO),
            Player("p3", "Sur", PlayerType.HUMAN),
            Player("p4", "Oeste", PlayerType.BOT, BotDifficulty.EXPERTO)
        )
        val base = ArcanaGameEngine.startNewGame(players, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(99))
        val proc = PendingProcedure(
            id = "rr_test_1",
            type = PendingProcedureType.RULETA_RUSA,
            activatorPlayerId = "p1",
            skillSlotNumber = 12,
            skillName = "Ruleta Rusa",
            step = 0,
            currentResponderId = "p1",
            currentChamber = 0,
            bulletChamber = 2
        )
        var state = base.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = proc)

        // Activator tries to include themselves — engine MUST strictly exclude activator!
        state = ArcanaGameEngine.configureRoulette(state, listOf("p1", "p2", "p3", "p4"), "p3")
        val cfgProc = state.pendingProcedure!!
        assertFalse(cfgProc.rouletteParticipantIds.contains("p1"))
        assertEquals(listOf("p3", "p4", "p2"), cfgProc.rouletteParticipantIds)
        assertEquals("p3", cfgProc.rouletteShooterId)

        val token0 = BotTurnLifecycleController.computeTurnToken(state)

        // Chamber 0 (empty): p3 shoots -> advances to p4
        state = ArcanaGameEngine.fireRoulette(state, "p3")
        assertFalse(state.pendingProcedure!!.revealReady)
        assertEquals(1, state.pendingProcedure!!.currentChamber)
        assertEquals("p4", state.pendingProcedure!!.rouletteShooterId)
        val token1 = BotTurnLifecycleController.computeTurnToken(state)
        assertNotEquals(token0, token1)

        // Chamber 1 (empty): Bot p4 shoots using official bot logic -> advances to p2
        state = ArcanaBotEngine.resolveBotProcedureStep(state)
        assertFalse(state.pendingProcedure!!.revealReady)
        assertEquals(2, state.pendingProcedure!!.currentChamber)
        assertEquals("p2", state.pendingProcedure!!.rouletteShooterId)

        // Chamber 2 (loaded bullet!): p2 takes EXACTLY +8 cards and revealReady becomes true
        val p2Before = state.players.first { it.id == "p2" }.hand.size
        state = ArcanaGameEngine.fireRoulette(state, "p2")
        val finalProc = state.pendingProcedure!!
        assertTrue(finalProc.revealReady)
        assertEquals(listOf("p2"), finalProc.penalizedPlayerIds)
        assertEquals(p2Before + 8, state.players.first { it.id == "p2" }.hand.size)
        assertTrue(DeckFactory.verifyInventory(state).isValid)

        // Attempting to fire again after closing MUST be a strict no-op (no double penalty!)
        val afterExtra = ArcanaGameEngine.fireRoulette(state, "p2")
        assertEquals(p2Before + 8, afterExtra.players.first { it.id == "p2" }.hand.size)
    }

    @Test
    fun botActivatedRouletteHandsTurnCleanlyToHumanAndHandlesMissingShooterId() {
        val players = listOf(
            Player("bot1", "Bot Activador", PlayerType.BOT, BotDifficulty.EXPERTO),
            Player("hum1", "Jugador", PlayerType.HUMAN),
            Player("bot2", "Bot Dos", PlayerType.BOT, BotDifficulty.MEDIO)
        )
        val base = ArcanaGameEngine.startNewGame(players, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(7))
        val proc = PendingProcedure(
            id = "rr_bot_start",
            type = PendingProcedureType.RULETA_RUSA,
            activatorPlayerId = "bot1",
            skillSlotNumber = 12,
            skillName = "Ruleta Rusa",
            step = 0,
            currentResponderId = "bot1",
            currentChamber = 0,
            bulletChamber = 3
        )
        var state = base.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = proc)

        // Bot configures roulette (step 0 -> step 1)
        state = ArcanaBotEngine.resolveBotProcedureStep(state)
        val afterCfg = state.pendingProcedure!!
        assertEquals(1, afterCfg.step)
        assertNotNull(afterCfg.rouletteShooterId)
        assertEquals(afterCfg.rouletteShooterId, afterCfg.currentResponderId)
        assertFalse(afterCfg.rouletteParticipantIds.contains("bot1"))

        // Even if rouletteShooterId were ever null while currentResponderId is hum1, firing succeeds cleanly
        val forcedHuman = state.copy(
            pendingProcedure = afterCfg.copy(
                rouletteParticipantIds = listOf("hum1", "bot2"),
                rouletteShooterId = null,
                currentResponderId = "hum1"
            )
        )
        val afterHumanShot = ArcanaGameEngine.fireRoulette(forcedHuman, "hum1")
        assertEquals(1, afterHumanShot.pendingProcedure!!.currentChamber)
        assertEquals("bot2", afterHumanShot.pendingProcedure!!.rouletteShooterId)
        assertEquals("bot2", afterHumanShot.pendingProcedure!!.currentResponderId)
    }
}
