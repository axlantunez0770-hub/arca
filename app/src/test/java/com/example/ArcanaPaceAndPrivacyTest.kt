package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaPaceController
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaPaceAndPrivacyTest {

    private val default16Skills: List<Int> = SkillLibrary.officialSlots()
        .filter { !it.isReserved }
        .take(16)
        .map { it.slotNumber }

    @Test
    fun paceModesMaintainMonotonicTimingOrder() {
        val base = GameSettings.DEFAULT
        val tranquilo = base.applyPaceMode(GamePaceMode.TRANQUILO).copy(learningModeEnabled = false)
        val normal = base.applyPaceMode(GamePaceMode.NORMAL).copy(learningModeEnabled = false)
        val rapido = base.applyPaceMode(GamePaceMode.RAPIDO).copy(learningModeEnabled = false)

        assertTrue(
            ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, tranquilo) >
                ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, normal)
        )
        assertTrue(
            ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, normal) >
                ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, rapido)
        )

        assertTrue(
            ArcanaPaceController.eventHudDurationMs(tranquilo) >
                ArcanaPaceController.eventHudDurationMs(normal)
        )
        assertTrue(
            ArcanaPaceController.eventHudDurationMs(normal) >
                ArcanaPaceController.eventHudDurationMs(rapido)
        )

        assertTrue(
            ArcanaPaceController.botPostActionPauseMs(tranquilo, isImportantEvent = true) >
                ArcanaPaceController.botPostActionPauseMs(normal, isImportantEvent = true)
        )
        assertTrue(
            ArcanaPaceController.botPostActionPauseMs(normal, isImportantEvent = true) >
                ArcanaPaceController.botPostActionPauseMs(rapido, isImportantEvent = true)
        )

        assertTrue(
            ArcanaPaceController.turnTransferDurationMs(tranquilo) >
                ArcanaPaceController.turnTransferDurationMs(normal)
        )
        assertTrue(
            ArcanaPaceController.turnTransferDurationMs(normal) >
                ArcanaPaceController.turnTransferDurationMs(rapido)
        )

        // Rapid mode never drops below clear readable floor
        assertTrue(ArcanaPaceController.botThinkDelayMs(BotDifficulty.FACIL, rapido) >= 450L)
        assertTrue(ArcanaPaceController.eventHudDurationMs(rapido) >= 2200L)
    }

    @Test
    fun learningModeExtendsTimingsAndExplainsRealArcanaRules() {
        val off = GameSettings.DEFAULT.applyPaceMode(GamePaceMode.NORMAL).copy(learningModeEnabled = false)
        val on = off.copy(learningModeEnabled = true)

        assertTrue(
            ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, on) >
                ArcanaPaceController.botThinkDelayMs(BotDifficulty.MEDIO, off)
        )
        assertTrue(
            ArcanaPaceController.eventHudDurationMs(on) >
                ArcanaPaceController.eventHudDurationMs(off)
        )
        assertTrue(
            ArcanaPaceController.botPostActionPauseMs(on, isImportantEvent = true) >
                ArcanaPaceController.botPostActionPauseMs(off, isImportantEvent = true)
        )

        val p1 = Player("p1", "Ana", PlayerType.HUMAN)
        val p2 = Player("p2", "Luis", PlayerType.HUMAN)
        val baseGame = ArcanaGameEngine.startNewGame(listOf(p1, p2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(11))

        val skipCard = ArcanaCard(id = "skip_test", kind = CardKind.SKIP, color = CardColor.ROJO)
        val afterSkip = baseGame.copy(discardPile = baseGame.discardPile + skipCard)
        val skipHint = ArcanaPaceController.buildLearningHint(baseGame, afterSkip)
        assertNotNull(skipHint)
        assertTrue(skipHint!!.contains("Pierde Turno", ignoreCase = true))

        val revCard = ArcanaCard(id = "rev_test", kind = CardKind.REVERSE, color = CardColor.AZUL)
        val afterRev = baseGame.copy(discardPile = baseGame.discardPile + revCard, direction = TurnDirection.COUNTER_CLOCKWISE)
        val revHint = ArcanaPaceController.buildLearningHint(baseGame, afterRev)
        assertNotNull(revHint)
        assertTrue(revHint!!.contains("Reversa", ignoreCase = true))
        assertTrue(ArcanaPaceController.isImportantEvent(baseGame, afterRev))

        val blackPlusTwo = ArcanaCard(id = "b2_test", kind = CardKind.SPECIAL, color = CardColor.NEGRO, hasColorChange = true)
        val afterB2 = baseGame.copy(discardPile = baseGame.discardPile + blackPlusTwo)
        val b2Hint = ArcanaPaceController.buildLearningHint(baseGame, afterB2)
        assertNotNull(b2Hint)
        assertTrue(b2Hint!!.contains("+2 Negro", ignoreCase = true))
    }

    @Test
    fun publicEventDescriptionNeverLeaksPrivateCardIds() {
        val players = listOf(Player("p1", "Elena"), Player("p2", "Mateo"))
        val start = ArcanaGameEngine.startNewGame(players, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(3))
        val targetCard = ArcanaCard(id = "secret_card_id_9988", kind = CardKind.SKIP, color = CardColor.VERDE)
        val next = start.copy(discardPile = start.discardPile + targetCard)

        val desc = ArcanaPaceController.describePublicEvent(start, next)
        assertNotNull(desc)
        assertTrue(desc!!.contains("Elena"))
        assertTrue(desc.contains("Pierde Turno"))
        assertFalse(desc.contains("secret_card_id_9988"))
    }

    @Test
    fun publicHistoryStrictlyFiltersSecretAndPrivateEntries() {
        val entries = listOf(
            HistoryEntry("h1", 1, "JUGADA", "Ana", "Ana jugó 5 Rojo."),
            HistoryEntry("h2", 1, "SECRETO", "Ana", "Ana miró 3 Rojo."),
            HistoryEntry("h3", 2, "PRIVADO", "Luis", "Mano privada oculta."),
            HistoryEntry("h4", 2, "HABILIDAD", "Luis", "Luis activó Bajo Cero.")
        )
        val publicOnly = ArcanaPaceController.publicHistory(entries)
        assertEquals(2, publicOnly.size)
        assertTrue(publicOnly.none { it.category == "SECRETO" || it.category == "PRIVADO" })
    }

    @Test
    fun settingsJsonRoundtripAndLegacyFallback() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(GameSettings::class.java)

        val custom = GameSettings.DEFAULT
            .applyPaceMode(GamePaceMode.RAPIDO)
            .copy(
                learningModeEnabled = false,
                localPrivacyModeEnabled = true,
                autoPauseBetweenTurns = true,
                autoContinueAfterEvent = false,
                eventReadPauseMs = 1400L,
                animationSpeedMultiplier = 1.25f
            )
        val decoded = adapter.fromJson(adapter.toJson(custom))
        assertNotNull(decoded)
        assertEquals(GamePaceMode.RAPIDO, decoded!!.paceMode)
        assertFalse(decoded.learningModeEnabled)
        assertTrue(decoded.localPrivacyModeEnabled)
        assertTrue(decoded.autoPauseBetweenTurns)
        assertFalse(decoded.autoContinueAfterEvent)
        assertEquals(1400L, decoded.eventReadPauseMs)
        assertEquals(1.25f, decoded.animationSpeedMultiplier, 0.001f)

        // Legacy JSON from older build without new pacing/privacy fields
        val legacyJson = """{"animationsEnabled":true,"cardAnimMs":520,"botDelayMs":1350}"""
        val legacyDecoded = adapter.fromJson(legacyJson)
        assertNotNull(legacyDecoded)
        assertEquals(GamePaceMode.TRANQUILO, legacyDecoded!!.paceMode)
        assertTrue(legacyDecoded.localPrivacyModeEnabled)
        assertTrue(legacyDecoded.learningModeEnabled)
        assertTrue(legacyDecoded.autoContinueAfterEvent)
    }

    @Test
    fun multiHumanSharedDeviceAlternatesPrivacyVeilSafely() {
        val humans = listOf(
            Player("h1", "Clara", PlayerType.HUMAN),
            Player("h2", "Diego", PlayerType.HUMAN),
            Player("h3", "Sofía", PlayerType.HUMAN)
        )
        var state = ArcanaGameEngine.startNewGame(humans, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(21))
        assertEquals(GamePhase.AWAITING_PASS_DEVICE, state.phase)
        assertFalse(state.handRevealedForCurrentPlayer)

        // Confirm identity for Clara
        state = ArcanaGameEngine.revealCurrentPlayerHand(state)
        assertEquals(GamePhase.PLAYING, state.phase)
        assertTrue(state.handRevealedForCurrentPlayer)
        assertEquals("h1", state.currentPlayer?.id)

        // Clara draws 4 (official max normal draw) and passes -> must immediately lock back into AWAITING_PASS_DEVICE for Diego
        state = ArcanaGameEngine.normalDraw(state, DeckFactory.MAX_NORMAL_DRAW)
        state = ArcanaGameEngine.passOrEndTurn(state)
        assertEquals(GamePhase.AWAITING_PASS_DEVICE, state.phase)
        assertFalse(state.handRevealedForCurrentPlayer)
        assertEquals("h2", state.currentPlayer?.id)

        // Confirm identity for Diego -> reveals only Diego's turn
        state = ArcanaGameEngine.revealCurrentPlayerHand(state)
        assertEquals(GamePhase.PLAYING, state.phase)
        assertTrue(state.handRevealedForCurrentPlayer)
        assertEquals("h2", state.currentPlayer?.id)
    }

    @Test
    fun eightBotLocalMatchCompletesTurnsAndPreservesIntegrity() {
        val bots = (1..8).map { i ->
            Player(
                id = "bot_$i",
                name = "Bot $i",
                type = PlayerType.BOT,
                difficulty = BotDifficulty.entries[i % BotDifficulty.entries.size]
            )
        }
        var state = ArcanaGameEngine.startNewGame(bots, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(42))
        var steps = 0
        var describedEvents = 0
        while (state.phase != GamePhase.FINISHED && steps < 180) {
            val prev = state
            state = when (state.phase) {
                GamePhase.PROCEDURE_PAUSED -> {
                    val proc = state.pendingProcedure
                    val next = ArcanaBotEngine.resolveBotProcedureStep(state)
                    if (next == state && proc != null) {
                        ArcanaGameEngine.acknowledgeProcedureReveal(
                            state.copy(pendingProcedure = proc.copy(revealReady = true))
                        )
                    } else next
                }
                GamePhase.PLAYING -> {
                    val next = ArcanaBotEngine.performBotTurn(state)
                    if (next == state) ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true) else next
                }
                else -> ArcanaGameEngine.revealCurrentPlayerHand(state)
            }
            if (ArcanaPaceController.describePublicEvent(prev, state) != null) {
                describedEvents++
            }
            assertTrue("Inventory invalid at step $steps", DeckFactory.verifyInventory(state).isValid)
            steps++
        }
        assertTrue("Expected bots to progress across turns", steps >= 10)
        assertTrue("Expected clear public events generated", describedEvents >= 5)
    }
}
