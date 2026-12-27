package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.OnlineProcedurePublic
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaPhase1IntegrityTest {

    private val default16Skills: List<Int> = SkillLibrary.officialSlots()
        .filter { !it.isReserved }
        .take(16)
        .map { it.slotNumber }

    private fun samplePlayers(count: Int): List<Player> =
        (1..count).map { i -> Player(id = "p$i", name = "Jugador $i") }

    @Test(expected = IllegalArgumentException::class)
    fun deckFactoryRejectsDuplicateSkillSlots() {
        val dupSkills = default16Skills.dropLast(1) + default16Skills.first()
        DeckFactory.createDeck(dupSkills)
    }

    @Test(expected = IllegalArgumentException::class)
    fun startNewGameRejectsDuplicatePlayerIds() {
        val players = listOf(Player(id = "dup", name = "Uno"), Player(id = "dup", name = "Dos"))
        ArcanaGameEngine.startNewGame(players, default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(1))
    }

    @Test
    fun verifyInventoryDetectsKindBreakdownMismatchEvenWith112UniqueCards() {
        val state = ArcanaGameEngine.startNewGame(samplePlayers(2), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(7))
        assertTrue(DeckFactory.verifyInventory(state).isValid)

        // Corrupt a numeric card into a SKIP card keeping total=112 and all IDs unique
        val firstNumericIdx = state.drawPile.indexOfFirst { it.kind == CardKind.NUMERIC }
        val mutatedDraw = state.drawPile.toMutableList()
        mutatedDraw[firstNumericIdx] = mutatedDraw[firstNumericIdx].copy(kind = CardKind.SKIP, number = null)
        val corrupted = state.copy(drawPile = mutatedDraw)

        val report = DeckFactory.verifyInventory(corrupted)
        assertEquals(112, report.totalCards)
        assertEquals(0, report.duplicateIds)
        assertFalse("verifyInventory debe detectar desglose de tipos alterado", report.isValid)
        assertTrue(report.details.contains("N:79"))
        assertTrue(report.details.contains("S:9"))
    }

    @Test
    fun playCardsRejectsDuplicateCardIdsExploit() {
        val card = ArcanaCard(id = "c_dup", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 5)
        val state = EnCasaGameState(
            phase = GamePhase.PLAYING,
            players = listOf(
                Player(id = "p1", name = "A", hand = listOf(card)),
                Player(id = "p2", name = "B", hand = listOf(ArcanaCard(id = "c2", kind = CardKind.NUMERIC, color = CardColor.AZUL, number = 3)))
            ),
            discardPile = listOf(ArcanaCard(id = "top", kind = CardKind.NUMERIC, color = CardColor.ROJO, number = 2)),
            activeColor = CardColor.ROJO,
            currentPlayerIndex = 0
        )

        val after = ArcanaGameEngine.playCards(state, listOf("c_dup", "c_dup"), Random(1))
        assertEquals("Duplicar el mismo cardId no debe modificar el estado", state, after)
        assertEquals(1, after.discardPile.size)
        assertEquals(1, after.players[0].hand.size)
    }

    @Test
    fun colorProhibidoRejectsBlackAndWrongProcedureType() {
        val state = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(11))
        val cpState = ArcanaGameEngine.initiateSkillProcedure(state, "p1", SkillId.COLOR_PROHIBIDO, Random(11))
        assertEquals(PendingProcedureType.COLOR_PROHIBIDO, cpState.pendingProcedure?.type)

        // Reject NEGRO
        val afterBlack = ArcanaGameEngine.resolveColorProhibido(cpState, CardColor.NEGRO)
        assertEquals(cpState, afterBlack)

        // Reject calling another resolver on COLOR_PROHIBIDO procedure
        assertEquals(cpState, ArcanaGameEngine.resolveBajoCero(cpState, "p2"))
        assertEquals(cpState, ArcanaGameEngine.resolveVinculoDeSangre(cpState, "p2"))
        assertEquals(cpState, ArcanaGameEngine.resolveDomoImpenetrable(cpState, "p1"))

        // Valid color still resolves cleanly
        val afterRed = ArcanaGameEngine.resolveColorProhibido(cpState, CardColor.ROJO)
        assertTrue(afterRed.activeEffects.any { it.type == ActiveEffectType.COLOR_PROHIBIDO && it.colorParam == CardColor.ROJO })
    }

    @Test
    fun malaSeleccionEnforcesStepsColorEligibilityAndNoDoubleSubmit() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(13))
        val ms = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALA_SELECCION, Random(13))
        assertEquals(PendingProcedureType.MALA_SELECCION, ms.pendingProcedure?.type)

        // Step 0 rejects NEGRO and skips card submissions before color is picked
        assertEquals(ms, ArcanaGameEngine.submitMalaSeleccionActivatorColor(ms, CardColor.NEGRO))
        assertEquals(ms, ArcanaGameEngine.submitMalaSeleccionCard(ms, "p2", "NONE"))

        val afterColor = ArcanaGameEngine.submitMalaSeleccionActivatorColor(ms, CardColor.VERDE)
        assertEquals(1, afterColor.pendingProcedure?.step)
        // Cannot re-pick color at step 1
        assertEquals(afterColor, ArcanaGameEngine.submitMalaSeleccionActivatorColor(afterColor, CardColor.AZUL))
        // Activator is not in pendingPlayerIds
        assertEquals(afterColor, ArcanaGameEngine.submitMalaSeleccionCard(afterColor, "p1", "NONE"))

        // p2 submits once; duplicate submission from p2 is ignored
        val afterP2 = ArcanaGameEngine.submitMalaSeleccionCard(afterColor, "p2", "NONE")
        assertEquals(1, afterP2.pendingProcedure?.secretChoices?.size)
        assertEquals(afterP2, ArcanaGameEngine.submitMalaSeleccionCard(afterP2, "p2", "NONE"))
    }

    @Test
    fun juicioFinalAndElMasAmadoRejectInvalidTargetsAndDuplicateVotes() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(19))

        val juicio = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.JUICIO_FINAL, Random(19))
        // Same player twice or unknown player rejected
        assertEquals(juicio, ArcanaGameEngine.selectJuicioPlayers(juicio, "p2", "p2"))
        assertEquals(juicio, ArcanaGameEngine.selectJuicioPlayers(juicio, "p2", "ghost"))
        val juicioStep1 = ArcanaGameEngine.selectJuicioPlayers(juicio, "p2", "p3")
        // Non-defendant rejected
        assertEquals(juicioStep1, ArcanaGameEngine.submitJuicioChoice(juicioStep1, "p1", true))
        val afterP2 = ArcanaGameEngine.submitJuicioChoice(juicioStep1, "p2", false)
        assertEquals(afterP2, ArcanaGameEngine.submitJuicioChoice(afterP2, "p2", true))

        val amado = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.EL_MAS_AMADO, Random(21))
        val firstVoter = amado.pendingProcedure!!.pendingPlayerIds.first()
        // Unknown candidate rejected
        assertEquals(amado, ArcanaGameEngine.submitElMasAmadoVote(amado, firstVoter, "ghost"))
        val afterVote = ArcanaGameEngine.submitElMasAmadoVote(amado, firstVoter, "p1")
        // Duplicate vote ignored
        assertEquals(afterVote, ArcanaGameEngine.submitElMasAmadoVote(afterVote, firstVoter, "p2"))
    }

    @Test
    fun golpeEnCadenaAndDivideAndMezclaEmptySafetyGuards() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(29))
        val golpe = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.GOLPE_EN_CADENA, Random(29))
        // Cannot step before picking direction
        assertEquals(golpe, ArcanaGameEngine.stepGolpeEnCadena(golpe, true))

        val divide = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.DIVIDE_Y_VENCERAS, Random(31))
        val firstCardId = divide.players[0].hand.first().id
        val dupIds = List(floorHalf(divide.players[0].hand.size)) { firstCardId }
        assertEquals(divide, ArcanaGameEngine.resolveDivideYVenceras(divide, dupIds))

        val emptyPlayers = base.copy(players = emptyList())
        assertEquals(emptyPlayers, ArcanaGameEngine.resolveMezclaImperfecta(emptyPlayers, "p1", emptyList(), Random(1)))
    }

    @Test
    fun onlinePublicProcedureNeverLeaksPrivateFields() {
        val base = ArcanaGameEngine.startNewGame(samplePlayers(3), default16Skills, 0, TurnDirection.CLOCKWISE, random = Random(37))
        val ms = ArcanaGameEngine.initiateSkillProcedure(base, "p1", SkillId.MALA_SELECCION, Random(37))
        val msSecret = ArcanaGameEngine.submitMalaSeleccionActivatorColor(ms, CardColor.ROJO)
        val msPub = OnlineProcedurePublic.fromEngine(msSecret.pendingProcedure!!, msSecret)
        val msMap = msPub.toMap()

        assertNull("Color secreto de Mala Selección no debe publicarse antes de revelar", msPub.publicSelectedColor)
        assertFalse(msMap.containsKey("selectedColor"))
        assertFalse(msMap.containsKey("secretChoices"))
        assertFalse(msMap.containsKey("bulletChamber"))
        assertFalse(msMap.containsKey("drawnMentiraCardId"))
    }

    private fun floorHalf(n: Int): Int = n / 2
}
