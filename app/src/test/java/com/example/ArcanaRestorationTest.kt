package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaHistoryFormatter
import com.example.arcana.engine.HistoryFilter
import com.example.arcana.engine.PlayerTraitEngine
import com.example.arcana.engine.PlayerTraitKind
import com.example.arcana.engine.SkillAnimationRegistry
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaRestorationTest {

    private fun players(count: Int): List<Player> = (1..count).map {
        Player(id = "p$it", name = "Jugador $it", type = PlayerType.HUMAN)
    }

    private fun skillPool16(): List<Int> {
        val must = listOf(
            SkillId.EPIDEMIA.slotNumber,
            SkillId.DOMO_IMPENETRABLE.slotNumber,
            SkillId.BAJO_CERO.slotNumber
        )
        val rest = SkillLibrary.officialSlots().filter { !it.isReserved }.map { it.slotNumber }
        return (must + rest).distinct().take(16)
    }

    // -----------------------------------------------------------------
    // 1. PlayerTraitEngine
    // -----------------------------------------------------------------

    @Test
    fun playerTraitEngineAssignsDistinctMeasurableTraitsAndSkipsInactivePlayers() {
        val base = ArcanaGameEngine.startNewGame(players(5), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(11))
        val withStats = base.copy(
            playerStats = mapOf(
                "p1" to MatchPlayerStats(cardsDrawn = 12, maxHandSize = 13, cardsPlayed = 2),
                "p2" to MatchPlayerStats(skillsActivated = 5, cardsPlayed = 4),
                "p3" to MatchPlayerStats(frozenTurnsSpent = 4, turnsSkipped = 2),
                "p4" to MatchPlayerStats(penaltiesBlocked = 3, cardsPlayed = 2),
                "p5" to MatchPlayerStats(cardsPlayed = 1) // Below threshold -> no trait invented
            )
        )

        val assigned = PlayerTraitEngine.assignTraits(withStats, isMatchFinished = true)

        assertEquals(PlayerTraitKind.EL_ACAPARADOR, assigned["p1"]?.trait)
        assertEquals(PlayerTraitKind.EL_ESTRATEGA, assigned["p2"]?.trait)
        assertEquals(PlayerTraitKind.EL_CONGELADO, assigned["p3"]?.trait)
        assertEquals(PlayerTraitKind.EL_SUPERVIVIENTE, assigned["p4"]?.trait)
        assertNull("Un jugador con actividad insuficiente no debe recibir un rasgo inventado", assigned["p5"])
        assertEquals("No debe haber rasgos duplicados cuando hay alternativas válidas", 4, assigned.values.map { it.trait }.distinct().size)
    }

    @Test
    fun playerTraitEngineIsDeterministicAcrossRepeatedCalls() {
        val base = ArcanaGameEngine.startNewGame(players(3), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(3))
        val state = base.copy(
            playerStats = mapOf(
                "p1" to MatchPlayerStats(swapsParticipated = 3, cardsPlayed = 2),
                "p2" to MatchPlayerStats(risksTaken = 4, cardsPlayed = 2),
                "p3" to MatchPlayerStats(penaltiesReceived = 5, turnsSkipped = 2)
            )
        )
        val first = PlayerTraitEngine.assignTraits(state, isMatchFinished = false)
        val second = PlayerTraitEngine.assignTraits(state, isMatchFinished = false)
        assertEquals(first, second)
    }

    // -----------------------------------------------------------------
    // 2. Epidemia ordered propagation & Domo blocking
    // -----------------------------------------------------------------

    @Test
    fun orderedEpidemiaVictimsRespectsDirectionAndExcludesCasterOwnerAndPrimary() {
        val base = ArcanaGameEngine.startNewGame(players(5), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(7))
        // p1 casts on p2 while p5 owns Epidemia -> CW order after p2 is [p3, p4]
        val cw = ArcanaGameEngine.orderedEpidemiaVictims(base, primaryVictimId = "p2", casterId = "p1", ownerId = "p5")
        assertEquals(listOf("p3", "p4"), cw.map { it.id })

        // CCW order after p2 is [p1(excluded), p5(excluded), p4, p3] -> [p4, p3]
        val ccwState = base.copy(direction = TurnDirection.COUNTER_CLOCKWISE)
        val ccw = ArcanaGameEngine.orderedEpidemiaVictims(ccwState, primaryVictimId = "p2", casterId = "p1", ownerId = "p5")
        assertEquals(listOf("p4", "p3"), ccw.map { it.id })
    }

    @Test
    fun epidemiaPlus2EmitsAuthoritativeChainEventAndTracksDomoBlock() {
        val base = ArcanaGameEngine.startNewGame(players(4), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(21))
        val prepared = base.copy(
            currentPlayerIndex = 0,
            activeEffects = listOf(
                ActiveEffect(
                    id = "ep_1",
                    type = ActiveEffectType.EPIDEMIA,
                    sourcePlayerId = "p4",
                    targetPlayerId = null,
                    remainingTurns = 8,
                    initialTurns = 10,
                    pendingStartTick = false
                ),
                ActiveEffect(
                    id = "domo_p3",
                    type = ActiveEffectType.DOMO_IMPENETRABLE,
                    sourcePlayerId = "p3",
                    targetPlayerId = "p3",
                    remainingTurns = 5,
                    initialTurns = 6,
                    pendingStartTick = false
                )
            )
        )

        val beforeP3 = prepared.players[2].hand.size
        val beforeP4 = prepared.players[3].hand.size
        val after = ArcanaGameEngine.drawCardsForPlayer(
            state = prepared,
            playerId = "p2",
            count = 2,
            category = EffectCategory.CASTIGO,
            reason = "+2 de prueba",
            random = Random(21)
        )

        val chain = after.lastEpidemiaChain
        assertNotNull("Debe emitirse lastEpidemiaChain al propagarse un +2 con Epidemia", chain)
        assertEquals("p1", chain!!.casterId)
        assertEquals("p2", chain.primaryVictimId)
        assertEquals("p4", chain.ownerId)
        assertTrue("p3 protegido por Domo debe figurar en blockedVictimIds", "p3" in chain.blockedVictimIds)
        assertEquals("p3 con Domo no debe robar cartas", beforeP3, after.players[2].hand.size)
        assertEquals("p4 inmune (portador) no debe robar cartas", beforeP4, after.players[3].hand.size)
    }

    @Test
    fun epidemiaSkipEmitsAuthoritativeChainEventAndTracksDomoBlock() {
        val base = ArcanaGameEngine.startNewGame(players(4), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(29))
        val skipCard = ArcanaCard(id = "test_skip", kind = CardKind.SKIP, color = CardColor.VERDE)
        val discard = ArcanaCard(id = "test_top_g", kind = CardKind.NUMERIC, color = CardColor.VERDE, number = 1)
        val p1 = base.players[0].copy(hand = listOf(skipCard, ArcanaCard(id = "keep_g", kind = CardKind.NUMERIC, color = CardColor.AMARILLO, number = 9)))
        val prepared = base.copy(
            phase = GamePhase.PLAYING,
            players = listOf(p1) + base.players.drop(1),
            discardPile = listOf(discard),
            activeColor = CardColor.VERDE,
            currentPlayerIndex = 0,
            activeEffects = listOf(
                ActiveEffect(
                    id = "ep_2",
                    type = ActiveEffectType.EPIDEMIA,
                    sourcePlayerId = "p4",
                    targetPlayerId = null,
                    remainingTurns = 8,
                    initialTurns = 10,
                    pendingStartTick = false
                ),
                ActiveEffect(
                    id = "domo_p3",
                    type = ActiveEffectType.DOMO_IMPENETRABLE,
                    sourcePlayerId = "p3",
                    targetPlayerId = "p3",
                    remainingTurns = 5,
                    initialTurns = 6,
                    pendingStartTick = false
                )
            )
        )

        val after = ArcanaGameEngine.playCards(prepared, listOf("test_skip"), Random(29))
        val chain = after.lastEpidemiaChain
        assertNotNull("Debe emitirse lastEpidemiaChain al propagarse un Pierde Turno con Epidemia", chain)
        assertEquals("Pierde Turno", chain!!.kind)
        assertTrue("p3 con Domo debe quedar registrado como bloqueado", "p3" in chain.blockedVictimIds)
        assertEquals("p4 inmune no debe recibir saltos", 0, after.pendingForcedSkips["p4"] ?: 0)
    }

    // -----------------------------------------------------------------
    // 3. SkillAnimationRegistry
    // -----------------------------------------------------------------

    @Test
    fun skillAnimationRegistryCoversAll24ImplementedSkills() {
        val specs = SkillAnimationRegistry.allSpecs()
        assertEquals(24, SkillId.entries.size)
        assertEquals(SkillId.entries.size, specs.size)
        specs.forEach { spec ->
            assertTrue("Título vacío en ${spec.skillId}", spec.displayTitle.isNotBlank())
            assertTrue("mainAnimationKey vacío en ${spec.skillId}", spec.mainAnimationKey.isNotBlank())
            assertTrue("soundCueKey vacío en ${spec.skillId}", spec.soundCueKey.isNotBlank())
            assertTrue("Duración inválida en ${spec.skillId}", spec.recommendedDurationMs in 1000L..6000L)
            assertTrue(SkillAnimationRegistry.hasDedicatedOverlay(spec.skillId))
        }
    }

    // -----------------------------------------------------------------
    // 4. ArcanaHistoryFormatter
    // -----------------------------------------------------------------

    @Test
    fun historyFormatterFiltersSortsGroupsDuplicatesAndReplacesAmbiguousText() {
        val entries = listOf(
            HistoryEntry(id = "h1", turnNumber = 1, category = "JUGADA", actorName = "Ana", message = "Jugó 4 Rojo"),
            HistoryEntry(id = "h2", turnNumber = 2, category = "ROBO", actorName = "Luis", message = "Robó 1 carta"),
            HistoryEntry(id = "h3", turnNumber = 2, category = "ROBO", actorName = "Luis", message = "Robó 1 carta"),
            HistoryEntry(id = "h4", turnNumber = 3, category = "EFECTO", actorName = "Ana", message = "efecto aplicado"),
            HistoryEntry(id = "h5", turnNumber = 4, category = "CONGELACIÓN", actorName = "Sofía", message = "Bajo Cero · 4 turnos propios")
        )

        val allNewest = ArcanaHistoryFormatter.format(entries, HistoryFilter.ALL, newestFirst = true)
        assertEquals("h5", allNewest.first().id)
        val groupedDraw = allNewest.first { it.id == "h3" }
        assertEquals(2, groupedDraw.repeatCount)

        val cleanedSkill = allNewest.first { it.id == "h4" }
        assertFalse("No debe quedar texto vago 'efecto aplicado'", cleanedSkill.actionSummary.equals("efecto aplicado", ignoreCase = true))

        val allOldest = ArcanaHistoryFormatter.format(entries, HistoryFilter.ALL, newestFirst = false)
        assertEquals("h1", allOldest.first().id)

        val statesOnly = ArcanaHistoryFormatter.format(entries, HistoryFilter.STATES, newestFirst = true)
        assertEquals(listOf("h5"), statesOnly.map { it.id })

        val skillsOnly = ArcanaHistoryFormatter.format(entries, HistoryFilter.SKILLS, newestFirst = true)
        assertEquals(listOf("h4"), skillsOnly.map { it.id })
    }

    // -----------------------------------------------------------------
    // 5. Moshi backward compatibility for optional fields
    // -----------------------------------------------------------------

    @Test
    fun moshiDeserializesLegacyHistoryEntryAndGameStateWithoutNewOptionalFields() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val historyAdapter = moshi.adapter(HistoryEntry::class.java)
        val legacyEntryJson = """{"id":"legacy_1","turnNumber":3,"category":"JUGADA","actorName":"Carlos","message":"Jugó 7 Azul"}"""
        val decodedEntry = historyAdapter.fromJson(legacyEntryJson)
        assertNotNull(decodedEntry)
        assertTrue(decodedEntry!!.targetNames.isEmpty())
        assertEquals("", decodedEntry.result)
        assertNull(decodedEntry.eventKind)

        val baseState = ArcanaGameEngine.startNewGame(players(2), skillPool16(), 0, TurnDirection.CLOCKWISE, random = Random(99))
        val stateAdapter = moshi.adapter(EnCasaGameState::class.java)
        val encoded = stateAdapter.toJson(baseState)
        val decoded = stateAdapter.fromJson(encoded)
        assertNotNull(decoded)
        assertTrue(decoded!!.playerStats.isEmpty())
        assertNull(decoded.lastEpidemiaChain)
    }
}
