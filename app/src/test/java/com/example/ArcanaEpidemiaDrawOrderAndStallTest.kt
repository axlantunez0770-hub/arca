package com.example

import com.example.arcana.audio.ArcanaAudioPolicy
import com.example.arcana.audio.ArcanaSfx
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaBotEngine
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.BotTurnLifecycleController
import com.example.arcana.online.epidemiaChainFromMap
import com.example.arcana.online.epidemiaChainToMap
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaEpidemiaDrawOrderAndStallTest {

    private val defaultSlots = SkillLibrary.officialSlots().filter { !it.isReserved }.take(16).map { it.slotNumber }

    private fun makePlayers(count: Int, allBotsAfterZero: Boolean = false): List<Player> =
        (0 until count).map { i ->
            Player(
                id = "p$i",
                name = "Jugador $i",
                type = if (allBotsAfterZero && i > 0) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = BotDifficulty.MEDIO
            )
        }

    private fun epidemiaEffect(ownerId: String): ActiveEffect = ActiveEffect(
        id = "eff_ep",
        type = ActiveEffectType.EPIDEMIA,
        sourcePlayerId = ownerId,
        targetPlayerId = null,
        remainingTurns = 10,
        initialTurns = 10,
        durationMode = DurationMode.UNITARY
    )

    private fun domeEffect(targetId: String): ActiveEffect = ActiveEffect(
        id = "eff_dome_$targetId",
        type = ActiveEffectType.DOMO_IMPENETRABLE,
        sourcePlayerId = targetId,
        targetPlayerId = targetId,
        remainingTurns = 6,
        initialTurns = 6,
        durationMode = DurationMode.SEQUENTIAL
    )

    private fun malaFortunaEffect(targetId: String): ActiveEffect = ActiveEffect(
        id = "eff_mf_$targetId",
        type = ActiveEffectType.MALA_FORTUNA,
        sourcePlayerId = "p0",
        targetPlayerId = targetId,
        remainingTurns = 6,
        initialTurns = 6,
        durationMode = DurationMode.UNITARY
    )

    @Test
    fun epidemia_2players_neverPropagatesToCasterOrOwner() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(2), defaultSlots, 0, TurnDirection.CLOCKWISE, random = Random(1))
        val withEp = base.copy(activeEffects = listOf(epidemiaEffect("p1")))
        val after = ArcanaGameEngine.drawCardsForPlayer(withEp, "p1", 2, EffectCategory.CASTIGO, "+2 (test)", random = Random(2))
        assertNull("Con 2 jugadores no debe generarse cadena de propagación", after.lastEpidemiaChain)
        assertTrue(DeckFactory.verifyInventory(after).isValid)
    }

    @Test
    fun epidemia_4players_clockwiseAndCounterClockwise_singleAuthoritativeOrder() {
        val baseCw = ArcanaGameEngine.startNewGame(makePlayers(4), defaultSlots, 0, TurnDirection.CLOCKWISE, random = Random(3))
        val epCw = baseCw.copy(activeEffects = listOf(epidemiaEffect("p2")))
        val afterCw = ArcanaGameEngine.drawCardsForPlayer(epCw, "p1", 2, EffectCategory.CASTIGO, "+2 (test)", random = Random(4))
        val chainCw = afterCw.lastEpidemiaChain!!
        // Caster p0, Primary p1, Owner p2 (excluded) -> remaining p3
        assertEquals(listOf("p1", "p3"), chainCw.authoritativeSteps())
        assertEquals(listOf("p3"), chainCw.orderedVictimIds)
        // Strict two-level draw delivery: ALL 2 cards for p1, THEN ALL 2 cards for p3
        val deliveriesCw = afterCw.lastDrawDeliveries.map { it.playerId to it.count }
        assertEquals(listOf("p1" to 2, "p3" to 2), deliveriesCw)
        assertTrue(DeckFactory.verifyInventory(afterCw).isValid)

        val baseCcw = ArcanaGameEngine.startNewGame(makePlayers(4), defaultSlots, 0, TurnDirection.COUNTER_CLOCKWISE, random = Random(5))
        val epCcw = baseCcw.copy(activeEffects = listOf(epidemiaEffect("p1")))
        val afterCcw = ArcanaGameEngine.drawCardsForPlayer(epCcw, "p3", 2, EffectCategory.CASTIGO, "+2 (test)", random = Random(6))
        val chainCcw = afterCcw.lastEpidemiaChain!!
        // Caster p0, Primary p3, Owner p1 (excluded) -> remaining p2
        assertEquals(listOf("p3", "p2"), chainCcw.authoritativeSteps())
        assertEquals(listOf("p3" to 2, "p2" to 2), afterCcw.lastDrawDeliveries.map { it.playerId to it.count })
        assertTrue(DeckFactory.verifyInventory(afterCcw).isValid)
    }

    @Test
    fun epidemia_8players_domeReboundAndRoundTripSerialization() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(8), defaultSlots, 0, TurnDirection.CLOCKWISE, random = Random(7))
        // Caster p0, primary victim p1 (with Dome), owner p4 (immune), p6 also has Dome
        val withEffects = base.copy(activeEffects = listOf(epidemiaEffect("p4"), domeEffect("p1"), domeEffect("p6")))
        val after = ArcanaGameEngine.drawCardsForPlayer(withEffects, "p1", 2, EffectCategory.CASTIGO, "+2 (test)", random = Random(8))
        val chain = after.lastEpidemiaChain!!
        // Exact order skipping caster p0 and owner p4: p1 -> p2 -> p3 -> p5 -> p6 -> p7
        assertEquals(listOf("p1", "p2", "p3", "p5", "p6", "p7"), chain.authoritativeSteps())
        assertTrue("p1 y p6 deben constar bloqueados", chain.blockedVictimIds.containsAll(listOf("p1", "p6")))
        assertFalse(chain.blockedVictimIds.contains("p2"))
        // Only unblocked victims actually drew cards, each receiving ALL 2 cards in sequence!
        assertEquals(listOf("p2" to 2, "p3" to 2, "p5" to 2, "p7" to 2), after.lastDrawDeliveries.map { it.playerId to it.count })

        // Verify Firestore map round-trip preserves exact authoritative orderedStepIds
        val restored = epidemiaChainFromMap(epidemiaChainToMap(chain))!!
        assertEquals(chain.authoritativeSteps(), restored.authoritativeSteps())
        assertEquals(chain.blockedVictimIds, restored.blockedVictimIds)
        assertEquals(chain.primaryVictimId, restored.primaryVictimId)
        assertTrue(DeckFactory.verifyInventory(after).isValid)
    }

    @Test
    fun epidemia_skipWithMalaFortunaAndDome_usesRedirectedTargetAsPrimaryVictim() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(5), defaultSlots, 0, TurnDirection.CLOCKWISE, random = Random(9))
        val skipCard = ArcanaCard("skip_test", CardKind.SKIP, base.activeColor)
        val players = base.players.toMutableList()
        players[0] = players[0].copy(hand = players[0].hand + skipCard)
        // p0 casts Skip, Mala Fortuna points to p3 (who has Dome!), Epidemia owned by p2
        val ready = base.copy(
            phase = GamePhase.PLAYING,
            handRevealedForCurrentPlayer = true,
            players = players,
            activeEffects = listOf(epidemiaEffect("p2"), malaFortunaEffect("p3"), domeEffect("p3"))
        )
        val after = ArcanaGameEngine.playCards(ready, listOf(skipCard.id), random = Random(10))
        val chain = after.lastEpidemiaChain!!
        assertEquals("El objetivo primario debe ser el redirigido por Mala Fortuna (p3), no p1", "p3", chain.primaryVictimId)
        assertTrue("p3 debe aparecer bloqueado por Domo", "p3" in chain.blockedVictimIds)
        // From p3 CW: p4 -> p0 (caster skipped) -> p1 -> p2 (owner skipped)
        assertEquals(listOf("p3", "p4", "p1"), chain.authoritativeSteps())
        assertFalse(chain.authoritativeSteps().contains("p0"))
        assertFalse(chain.authoritativeSteps().contains("p2"))
        // Skip moves zero cards from drawPile -> discard/hand card totals stay conserved (112 + 1 injected skipCard)
        assertEquals(ready.totalCardCount, after.totalCardCount)
    }

    @Test
    fun twoLevelPenaltyDistribution_malaSeleccionAndElMasAmado_followRealTurnOrder() {
        val base = ArcanaGameEngine.startNewGame(makePlayers(5), defaultSlots, 2, TurnDirection.COUNTER_CLOCKWISE, random = Random(11))
        // Verify helper directly wrapping across index 0 in COUNTER_CLOCKWISE
        val ordered = ArcanaGameEngine.orderPlayerIdsByTurn(
            state = base,
            targetIds = listOf("p0", "p1", "p3", "p4"),
            startAfterPlayerId = "p2"
        )
        assertEquals(listOf("p1", "p0", "p4", "p3"), ordered)

        // Mala Selección starting from p2 CCW: penalty deliveries MUST arrive in order p1 -> p0 -> p4 -> p3, 4 cards each
        val procState = base.copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = PendingProcedure(
                id = "proc_ms",
                type = PendingProcedureType.MALA_SELECCION,
                skillSlotNumber = SkillId.MALA_SELECCION.slotNumber,
                skillName = "Mala Selección",
                activatorPlayerId = "p2",
                currentResponderId = "p0",
                pendingPlayerIds = listOf("p0", "p1", "p3", "p4"), // intentionally seat-ordered to prove engine reorders!
                selectedColor = CardColor.ROJO,
                step = 1,
                secretChoices = mapOf("p0" to "NONE", "p1" to "NONE", "p3" to "NONE")
            )
        )
        val afterMs = ArcanaGameEngine.submitMalaSeleccionCard(procState, "p4", "NONE")
        assertEquals(
            listOf("p1" to 4, "p0" to 4, "p4" to 4, "p3" to 4),
            afterMs.lastDrawDeliveries.map { it.playerId to it.count }
        )
        assertTrue(DeckFactory.verifyInventory(afterMs).isValid)

        // El Más Amado double tie: leaders p4 & p1, activator p2 CCW -> p1 MUST receive first, then p4
        val voteState = base.copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = PendingProcedure(
                id = "proc_ama",
                type = PendingProcedureType.EL_MAS_AMADO,
                skillSlotNumber = SkillId.EL_MAS_AMADO.slotNumber,
                skillName = "El Más Amado",
                activatorPlayerId = "p2",
                currentResponderId = "p0",
                pendingPlayerIds = listOf("p0", "p1", "p2", "p3", "p4"),
                secretChoices = mapOf("p1" to "p4", "p2" to "p4", "p3" to "p1", "p4" to "p1")
            )
        )
        // Last vote goes to p3 -> tie 2-2 between p4 and p1 (wait, let's make 2-2 exact)
        val tieVoteState = voteState.copy(
            pendingProcedure = voteState.pendingProcedure!!.copy(
                secretChoices = mapOf("p1" to "p4", "p2" to "p4", "p3" to "p1"),
                pendingPlayerIds = listOf("p0", "p1", "p2", "p3")
            )
        )
        val afterTie = ArcanaGameEngine.submitElMasAmadoVote(tieVoteState, "p0", "p1")
        assertEquals(listOf("p1", "p4"), afterTie.lastDrawDeliveries.map { it.playerId })
        assertEquals(3 * 5, afterTie.lastDrawDeliveries.sumOf { it.count })
        assertTrue(DeckFactory.verifyInventory(afterTie).isValid)
    }

    @Test
    fun audioPolicy_independentVolumes_cooldowns_andNewCues() {
        val expectedNew = listOf(ArcanaSfx.CANCEL, ArcanaSfx.TURN_PASS, ArcanaSfx.DEFEAT, ArcanaSfx.SHIELD_BLOCK, ArcanaSfx.UI_TAP)
        expectedNew.forEach { sfx ->
            assertTrue("Cooldown inválido para $sfx", ArcanaAudioPolicy.minGapMs(sfx) > 0L)
            assertTrue("Ganancia fuera de rango para $sfx", ArcanaAudioPolicy.gainMultiplier(sfx) in 0.1f..1.0f)
        }
        val muted = AudioSettings(masterVolume = 1f, sfxVolume = 1f, musicVolume = 1f, muted = true)
        assertEquals(0f, ArcanaAudioPolicy.effectiveSfxVolume(muted, ArcanaSfx.PLAY_CARD), 0.001f)
        assertEquals(0f, ArcanaAudioPolicy.effectiveAmbientVolume(muted), 0.001f)

        val sfxOnly = AudioSettings(masterVolume = 0.8f, sfxVolume = 0.9f, musicVolume = 0f, muted = false)
        assertTrue(ArcanaAudioPolicy.effectiveSfxVolume(sfxOnly, ArcanaSfx.VICTORY) > 0.5f)
        assertEquals(0f, ArcanaAudioPolicy.effectiveAmbientVolume(sfxOnly), 0.001f)

        val musicOnly = AudioSettings(masterVolume = 0.8f, sfxVolume = 0f, musicVolume = 0.75f, muted = false)
        assertEquals(0f, ArcanaAudioPolicy.effectiveSfxVolume(musicOnly, ArcanaSfx.VICTORY), 0.001f)
        assertTrue(ArcanaAudioPolicy.effectiveAmbientVolume(musicOnly) > 0.05f)
        assertTrue(ArcanaAudioPolicy.effectiveAmbientVolume(musicOnly) <= 0.35f)
    }

    @Test
    fun humanToBotTurnSimulation_preservesDeckAndBoundsHistory() {
        var state = ArcanaGameEngine.startNewGame(makePlayers(4, allBotsAfterZero = true), defaultSlots, 1, TurnDirection.CLOCKWISE, random = Random(42))
        val lifecycle = BotTurnLifecycleController()
        var steps = 0
        while (state.phase != GamePhase.FINISHED && steps < 120) {
            steps++
            val token = BotTurnLifecycleController.computeTurnToken(state)
            if (state.phase == GamePhase.PLAYING) {
                val cur = state.currentPlayer!!
                if (cur.type == PlayerType.BOT) {
                    assertTrue(lifecycle.startThinking(token))
                    assertTrue(lifecycle.startExecuting(token))
                    val botSteps = ArcanaBotEngine.performBotTurnSteps(state)
                    lifecycle.markCompleted(token)
                    state = botSteps.lastOrNull()?.state ?: ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true)
                } else {
                    state = ArcanaGameEngine.normalDraw(state, 1)
                    state = ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true)
                }
            } else if (state.phase == GamePhase.PROCEDURE_PAUSED) {
                state = ArcanaBotEngine.resolveBotProcedureStep(state)
                if (state.phase == GamePhase.PROCEDURE_PAUSED && state.pendingProcedure?.revealReady == true) {
                    state = ArcanaGameEngine.acknowledgeProcedureReveal(state)
                } else if (state.phase == GamePhase.PROCEDURE_PAUSED) {
                    // Safety escape for human-addressed procedure during automated simulation
                    val proc = state.pendingProcedure!!
                    state = ArcanaGameEngine.acknowledgeProcedureReveal(state.copy(pendingProcedure = proc.copy(revealReady = true)))
                }
            } else if (state.phase == GamePhase.AWAITING_PASS_DEVICE) {
                state = ArcanaGameEngine.revealCurrentPlayerHand(state)
            }
            assertTrue("Inventario 112 roto en paso $steps", DeckFactory.verifyInventory(state).isValid)
            assertTrue("Historial desbordado en paso $steps: ${state.history.size}", state.history.size <= 200)
            assertTrue("lastDrawDeliveries desbordado: ${state.lastDrawDeliveries.size}", state.lastDrawDeliveries.size <= 24)
        }
        assertTrue("La simulación avanzó múltiples turnos sin bloquearse", steps >= 10)
    }
}
