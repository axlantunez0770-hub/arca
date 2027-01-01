package com.example.arcana

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaPaceController
import com.example.arcana.online.FirestoreOnlineRepository
import com.example.arcana.online.OnlineSeat
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/**
 * Benchmarks JVM reales, pruebas de estrés de 8 jugadores y verificaciones de paridad
 * para la optimización de ARCANA (sin métricas inventadas de FPS/GPU).
 */
class OptimizationAndParityBenchmarkTest {

    @Test
    fun botTimingPolicyIsUnifiedAndBalancedAcrossModesAndDifficulties() {
        for (pace in GamePaceMode.entries) {
            val settings = GameSettings.DEFAULT.applyPaceMode(pace)
            for (difficulty in BotDifficulty.entries) {
                val think = ArcanaPaceController.botThinkDelayMs(difficulty, settings)
                assertTrue(
                    "botThinkDelayMs($difficulty, $pace)=$think fuera de rango equilibrado",
                    think in ArcanaPaceController.BOT_THINK_MIN_MS..ArcanaPaceController.BOT_THINK_MAX_MS
                )
                val rr = ArcanaPaceController.botRouletteSuspenseMs(difficulty, settings)
                assertTrue(
                    "botRouletteSuspenseMs($difficulty, $pace)=$rr fuera de rango",
                    rr in ArcanaPaceController.BOT_ROULETTE_SUSPENSE_MIN_MS..ArcanaPaceController.BOT_ROULETTE_SUSPENSE_MAX_MS
                )
            }
            val normalPost = ArcanaPaceController.botPostActionPauseMs(settings, isImportantEvent = false)
            val importantPost = ArcanaPaceController.botPostActionPauseMs(settings, isImportantEvent = true)
            assertTrue(normalPost in ArcanaPaceController.BOT_POST_MIN_MS..ArcanaPaceController.BOT_POST_MAX_MS)
            assertTrue(importantPost in ArcanaPaceController.BOT_POST_MIN_MS..ArcanaPaceController.BOT_POST_MAX_MS)
            assertTrue("Eventos importantes deben dar al menos igual pausa", importantPost >= normalPost)

            val drawPause = ArcanaPaceController.botStepPauseMs(ArcanaBotEngine.BotStepKind.DRAW, settings)
            val playPause = ArcanaPaceController.botStepPauseMs(ArcanaBotEngine.BotStepKind.PLAY, settings)
            assertTrue("La pausa de robo debe superar a la pausa rápida de jugada", drawPause >= playPause)
        }
        assertEquals(3000L, ArcanaPaceController.QUIEN_DA_MAS_REVEAL_MIN_MS)
    }

    @Test
    fun unoRaceClockSharesStartDeadlineAndRespectsFairFloors() {
        val players = listOf(
            Player(id = "h1", name = "Humano", type = PlayerType.HUMAN),
            Player(id = "b1", name = "Experto", type = PlayerType.BOT, difficulty = BotDifficulty.EXPERTO, hand = listOf(ArcanaCard("c1", CardKind.NUMERIC, CardColor.ROJO, 1))),
            Player(id = "b2", name = "Medio", type = PlayerType.BOT, difficulty = BotDifficulty.MEDIO, hand = listOf(ArcanaCard("c2", CardKind.NUMERIC, CardColor.AZUL, 2), ArcanaCard("c3", CardKind.NUMERIC, CardColor.AZUL, 3))),
            Player(id = "b3", name = "Facil", type = PlayerType.BOT, difficulty = BotDifficulty.FACIL, hand = listOf(ArcanaCard("c4", CardKind.NUMERIC, CardColor.VERDE, 4), ArcanaCard("c5", CardKind.NUMERIC, CardColor.VERDE, 5), ArcanaCard("c6", CardKind.NUMERIC, CardColor.VERDE, 6)))
        )
        val proc = PendingProcedure(
            id = "uno_proc_1",
            type = PendingProcedureType.EL_ULTIMO,
            activatorPlayerId = "h1",
            skillName = "El Último",
            unoRaceActive = true,
            unoEligiblePlayerIds = listOf("b1", "b2", "b3"),
            unoResponseOrder = emptyList()
        )
        val state = EnCasaGameState(
            matchId = "uno_bench",
            phase = GamePhase.PROCEDURE_PAUSED,
            players = players,
            discardPile = listOf(ArcanaCard("d0", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO,
            pendingProcedure = proc
        )

        // Verify fair floor across 100 samples per difficulty
        val rng = Random(42)
        repeat(100) {
            val expert = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, players[1], rng)
            val medium = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, players[2], rng)
            val easy = ArcanaBotEngine.evaluateUnoReactionDelayMs(state, players[3], rng)
            assertTrue("EXPERTO floor violated: $expert", expert >= 620L)
            assertTrue("MEDIO floor violated: $medium", medium >= 780L)
            assertTrue("FACIL floor violated: $easy", easy >= 960L)
        }

        // Verify shared clock doesn't restart full delay per bot!
        val startMs = 10_000L
        val clock = ArcanaPaceController.UnoRaceClock(procId = "uno_proc_1", startMs = startMs)
        val deterministicDelays = mapOf("b1" to 700L, "b2" to 920L, "b3" to 1180L)
        val eval: (EnCasaGameState, Player) -> Long = { _, bot -> deterministicDelays.getValue(bot.id) }

        val first = clock.nextBotDeadline(state, nowMs = startMs, evaluateDelay = eval)!!
        assertEquals("b1", first.first.id)
        assertEquals(700L, first.second)

        // After b1 commits at t=start+760ms, b2 must ONLY wait remaining ~160ms (NOT a fresh 920ms!)
        val afterB1 = state.copy(pendingProcedure = proc.copy(unoResponseOrder = listOf("b1")))
        val second = clock.nextBotDeadline(afterB1, nowMs = startMs + 760L, evaluateDelay = eval)!!
        assertEquals("b2", second.first.id)
        assertEquals(160L, second.second)

        // After b2 commits at t=start+950ms, b3 must ONLY wait remaining ~230ms
        val afterB2 = state.copy(pendingProcedure = proc.copy(unoResponseOrder = listOf("b1", "b2")))
        val third = clock.nextBotDeadline(afterB2, nowMs = startMs + 950L, evaluateDelay = eval)!!
        assertEquals("b3", third.first.id)
        assertEquals(230L, third.second)

        // Total race span is ~1180ms (overlapped), never 700+920+1180=2800ms!
        assertTrue(third.second < 400L)
    }

    @Test
    fun incrementalPrivateHandDiffSkipsUnchangedPlayersAndBots() {
        val c1 = ArcanaCard("c1", CardKind.NUMERIC, CardColor.ROJO, 1)
        val c2 = ArcanaCard("c2", CardKind.NUMERIC, CardColor.AZUL, 2)
        val c3 = ArcanaCard("c3", CardKind.NUMERIC, CardColor.VERDE, 3)
        val c4 = ArcanaCard("c4", CardKind.NUMERIC, CardColor.AMARILLO, 4)

        val seats = listOf(
            OnlineSeat(id = "p1", uid = "uid1", name = "Aiden", isBot = false, difficulty = BotDifficulty.MEDIO, connected = true, handCount = 2, avatarColorIndex = 0, lastSeenMs = 0L),
            OnlineSeat(id = "p2", uid = "uid2", name = "Lyra", isBot = false, difficulty = BotDifficulty.MEDIO, connected = true, handCount = 1, avatarColorIndex = 1, lastSeenMs = 0L),
            OnlineSeat(id = "p3", uid = "", name = "Bot", isBot = true, difficulty = BotDifficulty.EXPERTO, connected = true, handCount = 1, avatarColorIndex = 2, lastSeenMs = 0L)
        )
        val initialState = EnCasaGameState(
            matchId = "sync_diff",
            phase = GamePhase.PLAYING,
            players = listOf(
                Player("p1", "Aiden", PlayerType.HUMAN, hand = listOf(c1, c2)),
                Player("p2", "Lyra", PlayerType.HUMAN, hand = listOf(c3)),
                Player("p3", "Bot", PlayerType.BOT, hand = listOf(c4))
            ),
            discardPile = listOf(ArcanaCard("d0", CardKind.NUMERIC, CardColor.ROJO, 5)),
            activeColor = CardColor.ROJO
        )

        // 1. Game start writes ALL human hands (2), never bots (p3)
        val startWrites = FirestoreOnlineRepository.computeChangedPrivateHandSeats(
            roomCode = "ROOM1",
            seats = seats,
            state = initialState,
            previousSignatures = emptyMap(),
            forceWriteAll = true
        )
        assertEquals(listOf("uid1", "uid2"), startWrites.map { it.first.uid })
        val cache = startWrites.associate { ("ROOM1|${it.first.uid}") to it.third }.toMutableMap()

        // 2. Non-hand update (UNO tap / direction flip / effect tick): 0 writes!
        val noHandChange = FirestoreOnlineRepository.computeChangedPrivateHandSeats(
            roomCode = "ROOM1",
            seats = seats,
            state = initialState.copy(direction = TurnDirection.COUNTER_CLOCKWISE, turnNumber = 2),
            previousSignatures = cache
        )
        assertTrue("Expected 0 privateHand writes when no hand changed", noHandChange.isEmpty())

        // 3. Only p1 plays a card: 1 write (uid1 only)!
        val afterP1Play = initialState.copy(
            players = listOf(
                initialState.players[0].copy(hand = listOf(c2)),
                initialState.players[1],
                initialState.players[2]
            )
        )
        val singleWrite = FirestoreOnlineRepository.computeChangedPrivateHandSeats(
            roomCode = "ROOM1",
            seats = seats,
            state = afterP1Play,
            previousSignatures = cache
        )
        assertEquals(listOf("uid1"), singleWrite.map { it.first.uid })
        singleWrite.forEach { cache["ROOM1|${it.first.uid}"] = it.third }

        // 4. Hand swap with identical card counts (Ojo de Senu): BOTH uid1 and uid2 MUST be written!
        val afterSwap = afterP1Play.copy(
            players = listOf(
                afterP1Play.players[0].copy(hand = listOf(c3)),
                afterP1Play.players[1].copy(hand = listOf(c2)),
                afterP1Play.players[2]
            )
        )
        val swapWrites = FirestoreOnlineRepository.computeChangedPrivateHandSeats(
            roomCode = "ROOM1",
            seats = seats,
            state = afterSwap,
            previousSignatures = cache
        )
        assertEquals(setOf("uid1", "uid2"), swapWrites.map { it.first.uid }.toSet())
    }

    @Test
    fun eightPlayerLongMatchStressPreserves112CardInventoryAndMeasuresBotSpeed() {
        val players = (0 until 8).map { i ->
            val diff = when (i % 3) {
                0 -> BotDifficulty.FACIL
                1 -> BotDifficulty.MEDIO
                else -> BotDifficulty.EXPERTO
            }
            Player(id = "p$i", name = "Bot$i", type = PlayerType.BOT, difficulty = diff)
        }
        val skills = (1..16).toList()
        var state = ArcanaGameEngine.startNewGame(
            playersInput = players,
            selectedSkillSlots = skills,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            random = Random(12345)
        ).copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)

        fun totalCards(s: EnCasaGameState): Int =
            s.drawPile.size + s.discardPile.size + s.players.sumOf { it.hand.size }

        val initialCount = totalCards(state)
        assertEquals("El mazo inicial debe conservar las 112 cartas", 112, initialCount)

        val rng = Random(99)
        var steps = 0
        var totalDecisionNanos = 0L
        var maxDecisionNanos = 0L
        var verifiedCardChecks = 0
        val maxSteps = 220

        while (steps < maxSteps && state.phase != GamePhase.FINISHED) {
            val t0 = System.nanoTime()
            if (state.phase == GamePhase.PROCEDURE_PAUSED) {
                val proc = state.pendingProcedure ?: break
                var next = ArcanaBotEngine.resolveBotProcedureStep(state, rng)
                if (next == state) {
                    next = ArcanaGameEngine.acknowledgeProcedureReveal(
                        state.copy(pendingProcedure = proc.copy(revealReady = true))
                    )
                }
                state = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                    next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                } else next
            } else {
                val planned = ArcanaBotEngine.performBotTurnSteps(state, rng)
                val next = if (planned.isEmpty()) {
                    ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true)
                } else {
                    planned.last().state
                }
                state = if (next.phase == GamePhase.AWAITING_PASS_DEVICE) {
                    next.copy(phase = GamePhase.PLAYING, handRevealedForCurrentPlayer = true)
                } else next
            }
            val dt = System.nanoTime() - t0
            totalDecisionNanos += dt
            if (dt > maxDecisionNanos) maxDecisionNanos = dt
            steps++

            // Outside mid-procedure escrow (e.g. Quién Da Más pot / Mentira hidden card), inventory MUST equal exactly 112!
            if (state.pendingProcedure == null) {
                val countNow = totalCards(state)
                assertEquals("Conservación de 112 cartas rota en paso $steps (phase=${state.phase})", 112, countNow)
                verifiedCardChecks++
            }
        }

        val avgMs = (totalDecisionNanos / steps.coerceAtLeast(1)) / 1_000_000.0
        val maxMs = maxDecisionNanos / 1_000_000.0
        println("BENCHMARK_8P_BOTS steps=$steps checks112=$verifiedCardChecks avgMs=${"%.3f".format(avgMs)} maxMs=${"%.3f".format(maxMs)} recycles=${state.deckRecycleCount} historySize=${state.history.size} finalPhase=${state.phase}")
        assertTrue("Historial excede límite esperado (${state.history.size})", state.history.size <= 180)
        assertTrue("Se completaron al menos 50 pasos de estrés", steps >= 50)
        assertTrue("Decisión promedio demasiado lenta: ${avgMs}ms", avgMs < 50.0)
    }
}
