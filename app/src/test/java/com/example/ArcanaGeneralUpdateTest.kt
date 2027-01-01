package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.SkillSelectorEngine
import com.example.arcana.engine.ToolMatchEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaGeneralUpdateTest {

    private fun players(count: Int): List<Player> = (1..count).map {
        Player(id = "p$it", name = "Jugador $it", type = PlayerType.HUMAN)
    }

    private fun first16(): List<Int> {
        val mustInclude = listOf(
            SkillId.DOMO_IMPENETRABLE.slotNumber,
            SkillId.BAJO_CERO.slotNumber,
            SkillId.EL_MAS_AMADO.slotNumber,
            SkillId.JUICIO_FINAL.slotNumber
        )
        val pool = SkillLibrary.officialSlots().filter { !it.isReserved }.map { it.slotNumber }
        return (mustInclude + pool).distinct().take(16)
    }

    // -----------------------------------------------------------------
    // 1. BAJO CERO — Exactamente 4 turnos propios
    // -----------------------------------------------------------------

    @Test
    fun bajoCeroIsAlways4OwnTurnsFor3And5Players() {
        listOf(3, 5).forEach { count ->
            var state = ArcanaGameEngine.startNewGame(players(count), first16(), 0, TurnDirection.CLOCKWISE, random = Random(count))
            state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.BAJO_CERO)
            // Freeze p3 (not immediately after p1) so no own turn is consumed yet
            state = ArcanaGameEngine.resolveBajoCero(state, "p3")
            val eff = state.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }
            assertEquals("Con $count jugadores debe iniciar en 4", 4, eff.initialTurns)
            assertEquals("Con $count jugadores remainingTurns debe ser 4", 4, eff.remainingTurns)
        }
    }

    @Test
    fun bajoCeroDecrementsOnlyOnOwnConsumedTurnsAndFiresThawOnFourth() {
        var state = ArcanaGameEngine.startNewGame(players(3), first16(), 0, TurnDirection.CLOCKWISE, random = Random(11))
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.BAJO_CERO)
        // p1 congela a p2 (siguiente en orden): al terminar p1, p2 pierde su 1.er turno propio (4 -> 3) y aterriza en p3
        state = ArcanaGameEngine.resolveBajoCero(state, "p2")
        assertEquals("p3", state.currentPlayer?.id)
        assertEquals(3, state.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }.remainingTurns)

        // Turno de p3 -> p1 (turno propio de otro jugador NO reduce congelación de p2)
        state = ArcanaGameEngine.advanceToNextTurn(state)
        assertEquals("p1", state.currentPlayer?.id)
        assertEquals(3, state.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }.remainingTurns)

        // Consumir turnos #2 y #3 de p2
        repeat(2) {
            state = ArcanaGameEngine.advanceToNextTurn(state) // p2 pierde turno -> p3
            assertEquals("p3", state.currentPlayer?.id)
            state = ArcanaGameEngine.advanceToNextTurn(state) // p3 -> p1
            assertEquals("p1", state.currentPlayer?.id)
        }
        assertEquals(1, state.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }.remainingTurns)

        // Turno #4 de p2: se descongela y emite evento recentlyExpired("Bajo Cero")
        state = ArcanaGameEngine.advanceToNextTurn(state)
        assertTrue(state.activeEffects.none { it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == "p2" })
        assertTrue(state.recentlyExpired.any { it.label == "Bajo Cero" && it.targetName == "Jugador 2" })
    }

    @Test
    fun bajoCeroTwoPlayersPreventsRivalWinningWhileFrozen() {
        val p1 = Player("p1", "Uno", hand = listOf(ArcanaCard("last1", CardKind.NUMERIC, CardColor.ROJO, 5)))
        val p2 = Player("p2", "Dos", hand = listOf(ArcanaCard("c2", CardKind.NUMERIC, CardColor.AZUL, 3)))
        var state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(p1, p2),
            drawPile = listOf(ArcanaCard("d1", CardKind.NUMERIC, CardColor.ROJO, 2)),
            discardPile = listOf(ArcanaCard("top", CardKind.NUMERIC, CardColor.ROJO, 1)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )
        state = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.BAJO_CERO)
        state = ArcanaGameEngine.resolveBajoCero(state, "p2")
        state = state.copy(currentPlayerIndex = 0, phase = GamePhase.PLAYING)

        // p1 juega su última carta mientras p2 sigue congelado -> NO debe terminar la partida en 2p
        state = ArcanaGameEngine.playCards(state, listOf("last1"))
        assertNotEquals(GamePhase.FINISHED, state.phase)
    }

    // -----------------------------------------------------------------
    // 2. SELECCIÓN MANUAL / ALEATORIA DE 16 — Sin duplicados, cap 16, Autocompletar & Deshacer
    // -----------------------------------------------------------------

    @Test
    fun manualSelectionRejects17thAutocompleteFillsRemainingAndUndoRestoresIndex() {
        val catalog = SkillLibrary.officialSlots()
        var manual = SkillSelectorEngine.startManualSelection(catalog)

        // Aceptar 3 manualmente, rechazar 1
        manual = SkillSelectorEngine.decide(manual, true)
        manual = SkillSelectorEngine.decide(manual, true)
        manual = SkillSelectorEngine.decide(manual, false)
        manual = SkillSelectorEngine.decide(manual, true)
        assertEquals(3, manual.acceptedSlots.size)

        // Deshacer recupera exactamente el índice anterior y el estado previo
        val savedAccepted = manual.acceptedSlots
        val undone = SkillSelectorEngine.undo(manual)
        assertEquals(2, undone.acceptedSlots.size)
        assertEquals(savedAccepted.dropLast(1), undone.acceptedSlots)
        assertEquals(3, undone.currentIndex)

        // Autocompletar solo rellena las plazas restantes sin borrar lo ya elegido
        val kept = undone.acceptedSlots
        val autoDone = SkillSelectorEngine.autocomplete(undone, Random(77))
        assertTrue(autoDone.isComplete)
        assertEquals(16, autoDone.acceptedSlots.size)
        assertEquals(16, autoDone.acceptedSlots.distinct().size)
        assertTrue(autoDone.acceptedSlots.containsAll(kept))

        // Intentar aceptar una 17ª debe ser ignorado
        val overflow = SkillSelectorEngine.decide(autoDone, true)
        assertEquals(16, overflow.acceptedSlots.size)

        // Quitar una plaza permite reemplazarla correctamente
        val removedSlot = autoDone.acceptedSlots.first()
        val afterRemove = SkillSelectorEngine.removeAccepted(autoDone, removedSlot)
        assertEquals(15, afterRemove.acceptedSlots.size)
        assertFalse(afterRemove.isComplete)
        assertFalse(afterRemove.acceptedSlots.contains(removedSlot))
    }

    @Test
    fun random16AlwaysReturnsUniqueImplementedSkills() {
        val (picked, cycled) = SkillSelectorEngine.drawRandom16(SkillLibrary.officialSlots(), emptySet(), Random(123))
        assertEquals(16, picked.size)
        assertEquals(16, picked.distinct().size)
        assertTrue(picked.none { SkillLibrary.bySlot(it)?.isReserved == true })
        assertFalse(cycled)
    }

    // -----------------------------------------------------------------
    // 3. SOLO HERRAMIENTA — 2 y 8 jugadores, sorteo inicial, habilidades y estado
    // -----------------------------------------------------------------

    @Test
    fun toolMatchSupports2And8PlayersWithRandomStarterAndNoMutation() {
        listOf(2, 8).forEach { count ->
            val match = ToolMatchEngine.createMatch(
                name = "Mesa $count",
                players = players(count),
                selectedSkillSlots = first16() + listOf(1, 2, 3), // duplicados + excedente
                direction = TurnDirection.CLOCKWISE,
                random = Random(count * 13)
            )
            assertEquals(count, match.players.size)
            assertEquals(16, match.selectedSkillSlots.size)
            assertEquals(16, match.selectedSkillSlots.distinct().size)
            assertTrue(match.currentPlayerIndex in 0 until count)
            assertTrue(match.lastResultBanner.orEmpty().contains("Sorteo inicial"))

            val starterBeforeTurn = match.currentPlayerIndex
            val stepped = ToolMatchEngine.stepTurn(match, forward = true)
            assertNotEquals(starterBeforeTurn, stepped.currentPlayerIndex)
        }
    }

    @Test
    fun toolMatchDomoIsImmediateSelfShieldAndBajoCeroIs4OwnTurns() {
        var match = ToolMatchEngine.createMatch(
            name = "Prueba Habilidades",
            players = players(3),
            selectedSkillSlots = first16(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )

        // DOMO_IMPENETRABLE (#7) debe aplicarse de inmediato al activador sin abrir diálogo de objetivo
        match = ToolMatchEngine.activateSkill(match, SkillId.DOMO_IMPENETRABLE.slotNumber, "p1")
        assertNull("DOMO_IMPENETRABLE no debe abrir pendingProcedure", match.pendingProcedure)
        assertTrue(
            match.activeEffects.any {
                it.type == ActiveEffectType.DOMO_IMPENETRABLE && it.targetPlayerId == "p1"
            }
        )

        // BAJO_CERO (#18) en Solo Herramienta debe durar exactamente 4 turnos propios
        match = ToolMatchEngine.activateSkill(match, SkillId.BAJO_CERO.slotNumber, "p1")
        assertNotNull(match.pendingProcedure)
        match = ToolMatchEngine.resolveSimpleSkill(match, targetPlayerId = "p2")
        val freeze = match.activeEffects.first { it.type == ActiveEffectType.BAJO_CERO }
        assertEquals(4, freeze.initialTurns)
        assertEquals(4, freeze.remainingTurns)
    }

    @Test
    fun toolMatchElMasAmadoUsesSizeTimes3AndJuicioFinalMatches2pAnd3pRules() {
        // 3 jugadores: El Más Amado = 3 * 3 = 9
        var m3 = ToolMatchEngine.createMatch(
            name = "M3",
            players = players(3),
            selectedSkillSlots = first16(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )
        m3 = ToolMatchEngine.activateSkill(m3, SkillId.EL_MAS_AMADO.slotNumber, "p1")
        m3 = ToolMatchEngine.resolveSimpleSkill(m3, targetPlayerId = "p2")
        assertEquals(9, m3.players.first { it.id == "p2" }.toolPenalties)

        // 2 jugadores: Juicio Final añade +4 al rival (p2)
        var m2 = ToolMatchEngine.createMatch(
            name = "M2",
            players = players(2),
            selectedSkillSlots = first16(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )
        m2 = ToolMatchEngine.activateSkill(m2, SkillId.JUICIO_FINAL.slotNumber, "p1")
        m2 = ToolMatchEngine.resolveSimpleSkill(m2, targetPlayerId = "p2", penaltyAmount = 4)
        assertEquals(4, m2.players.first { it.id == "p2" }.toolPenalties)

        // 3 jugadores: Juicio Final "traicionó (+4)" aplica solo a p2; "ambos (+1)" aplica a p1 y p2
        var m3j = ToolMatchEngine.createMatch(
            name = "M3J",
            players = players(3),
            selectedSkillSlots = first16(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )
        m3j = ToolMatchEngine.activateSkill(m3j, SkillId.JUICIO_FINAL.slotNumber, "p1")
        m3j = ToolMatchEngine.resolveSimpleSkill(m3j, targetPlayerId = "p2", penaltyAmount = 4)
        assertEquals(0, m3j.players.first { it.id == "p1" }.toolPenalties)
        assertEquals(4, m3j.players.first { it.id == "p2" }.toolPenalties)

        m3j = ToolMatchEngine.activateSkill(m3j, SkillId.JUICIO_FINAL.slotNumber, "p1")
        m3j = ToolMatchEngine.resolveSimpleSkill(m3j, targetPlayerId = "p2", secondTargetPlayerId = "p1", penaltyAmount = 1)
        assertEquals(1, m3j.players.first { it.id == "p1" }.toolPenalties)
        assertEquals(5, m3j.players.first { it.id == "p2" }.toolPenalties)
    }

    @Test
    fun toolMatchIgnoresDisabledAndReservedSkills() {
        val match = ToolMatchEngine.createMatch(
            name = "Guard",
            players = players(3),
            selectedSkillSlots = first16(),
            direction = TurnDirection.CLOCKWISE,
            startingPlayerIndex = 0
        )
        val afterReserved = ToolMatchEngine.activateSkill(match, 24, "p1")
        assertNull(afterReserved.pendingProcedure)
        assertEquals(match.activeEffects, afterReserved.activeEffects)
    }

    @Test
    fun enCasaRandomStarterIsValidAndRemainsFixedAcrossTurns() {
        val starter = Random(99).nextInt(4)
        val g0 = ArcanaGameEngine.startNewGame(players(4), first16(), startingPlayerIndex = starter, direction = TurnDirection.CLOCKWISE, random = Random(99))
        assertEquals(starter, g0.currentPlayerIndex)
        val g1 = ArcanaGameEngine.advanceToNextTurn(g0)
        assertEquals((starter + 1) % 4, g1.currentPlayerIndex)
    }

    @Test
    fun deckRotationTitleIsNeverMezclaPerfecta() {
        val skillTitle = com.example.arcana.ui.components.TableEventTitles.forSkill(SkillId.ROTACION_DE_MAZOS, id = 1L)
        assertEquals("ROTACIÓN DE MAZOS", skillTitle.title)
        assertFalse(skillTitle.title.contains("MEZCLA PERFECTA", ignoreCase = true))

        val eventTitle = com.example.arcana.ui.components.TableEventTitles.forVisualEvent(VisualEventType.DECK_ROTATION, id = 2L)
        assertNotNull(eventTitle)
        assertEquals("ROTACIÓN DE MAZOS", eventTitle!!.title)

        val base = ArcanaGameEngine.startNewGame(players(3), first16(), startingPlayerIndex = 0, direction = TurnDirection.CLOCKWISE, random = Random(5))
        val prev = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.ROTACION_DE_MAZOS)
        val next = prev.copy(pendingProcedure = null)
        val shared = com.example.arcana.engine.SkillPresentationBuilder.buildSharedEvent(prev, next, eventId = 3L)
        assertNotNull(shared)
        assertEquals(SkillId.ROTACION_DE_MAZOS, shared!!.skillId)
        assertFalse(shared.headlineText.equals("ROTACIÓN DE MAZOS", ignoreCase = true))
        assertTrue(shared.headlineText.contains("gira todas las manos", ignoreCase = true))
        assertFalse(shared.headlineText.contains("MEZCLA PERFECTA", ignoreCase = true))
    }

    @Test
    fun tavernSeatThemesExposeEightDistinctColors() {
        val primaries = (0 until 8).map {
            com.example.arcana.ui.components.TavernSeatThemes.forRelativeSeat(it).glow
        }
        assertEquals(8, primaries.distinct().size)
    }

    @Test
    fun gameSettingsPersistsAccountProfileAndFavoriteStarsWithBackwardCompat() {
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val adapter = moshi.adapter(GameSettings::class.java)

        // Legacy JSON missing new profile/favorites fields must deserialize cleanly
        val legacy = adapter.fromJson("""{"paceMode":"TRANQUILO","muted":false}""")
        assertNotNull(legacy)
        assertEquals("", legacy!!.accountDisplayName)
        assertNull(legacy.accountCharacterId)
        assertTrue(legacy.favoriteCharacterIds.isEmpty())

        // Round-trip preserves profile name, default character, and favorite star list
        val updated = legacy.copy(
            accountDisplayName = "Kaelen",
            accountCharacterId = ArcanaCharacters.ALL.first().id,
            favoriteCharacterIds = listOf(ArcanaCharacters.ALL[0].id, ArcanaCharacters.ALL[2].id)
        )
        val restored = adapter.fromJson(adapter.toJson(updated))
        assertEquals("Kaelen", restored!!.accountDisplayName)
        assertEquals(ArcanaCharacters.ALL.first().id, restored.accountCharacterId)
        assertEquals(listOf(ArcanaCharacters.ALL[0].id, ArcanaCharacters.ALL[2].id), restored.favoriteCharacterIds)
    }
}
