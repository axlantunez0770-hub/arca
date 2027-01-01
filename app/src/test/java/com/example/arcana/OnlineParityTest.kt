package com.example.arcana

import com.example.arcana.data.*
import com.example.arcana.engine.SkillPresentationBuilder
import com.example.arcana.online.OnlineRoomSnapshot
import com.example.arcana.online.OnlineRoomStatus
import com.example.arcana.online.OnlineSeat
import org.junit.Assert.*
import org.junit.Test

class OnlineParityTest {

    private fun basePlayers(): List<Player> = listOf(
        Player(id = "p1", name = "Aiden", type = PlayerType.HUMAN, characterId = "aiden"),
        Player(id = "p2", name = "Lyra", type = PlayerType.BOT, characterId = "lyra")
    )

    private fun baseState(): EnCasaGameState = EnCasaGameState(
        matchId = "test_parity",
        phase = GamePhase.PLAYING,
        players = basePlayers(),
        selectedSkillSlots = (1..16).toList(),
        drawPile = emptyList(),
        discardPile = listOf(ArcanaCard("d1", CardKind.NUMERIC, CardColor.ROJO, number = 3)),
        activeColor = CardColor.ROJO,
        currentPlayerIndex = 0,
        direction = TurnDirection.CLOCKWISE,
        turnNumber = 2
    )

    private fun eff(
        id: String,
        type: ActiveEffectType,
        targetId: String?,
        turns: Int,
        color: CardColor? = null
    ) = ActiveEffect(
        id = id,
        type = type,
        sourcePlayerId = "p1",
        targetPlayerId = targetId,
        colorParam = color,
        remainingTurns = turns,
        initialTurns = turns
    )

    @Test
    fun allActiveEffectSkillsEmitSharedPresentationEvents() {
        val prev = baseState()
        val cases = listOf(
            eff("e1", ActiveEffectType.COLOR_PROHIBIDO, null, 5, CardColor.AZUL) to SkillId.COLOR_PROHIBIDO,
            eff("e2", ActiveEffectType.VINCULO_DE_SANGRE, "p2", 5) to SkillId.VINCULO_DE_SANGRE,
            eff("e3", ActiveEffectType.DOMO_IMPENETRABLE, "p1", 6) to SkillId.DOMO_IMPENETRABLE,
            eff("e4", ActiveEffectType.BAJO_CERO, "p2", 4) to SkillId.BAJO_CERO,
            eff("e5", ActiveEffectType.DALTONISMO_GLOBAL, null, 10) to SkillId.DALTONISMO_GLOBAL,
            eff("e6", ActiveEffectType.MALDICION_DEL_MENDIGO, "p2", 4) to SkillId.MALDICION_DEL_MENDIGO,
            eff("e7", ActiveEffectType.MALA_FORTUNA, "p2", 5) to SkillId.MALA_FORTUNA,
            eff("e8", ActiveEffectType.CADENAS_PERPETUAS, "p2", 5) to SkillId.CADENAS_PERPETUAS,
            eff("e9", ActiveEffectType.EPIDEMIA, "p1", 10) to SkillId.EPIDEMIA
        )
        cases.forEachIndexed { idx, (effect, expectedSkill) ->
            val next = prev.copy(activeEffects = listOf(effect))
            val ev = SkillPresentationBuilder.buildSharedEvent(prev, next, eventId = 100L + idx)
            assertNotNull("Expected SharedPresentationEvent for $expectedSkill", ev)
            assertEquals(expectedSkill, ev!!.skillId)
        }
    }

    @Test
    fun allProcedureResolutionSkillsEmitSharedPresentationEvents() {
        val base = baseState()
        val resolvedCases = listOf(
            PendingProcedureType.OJO_DE_SENU to SkillId.OJO_DE_SENU,
            PendingProcedureType.ROTACION_DE_MAZOS to SkillId.ROTACION_DE_MAZOS,
            PendingProcedureType.GOLPE_EN_CADENA to SkillId.GOLPE_EN_CADENA,
            PendingProcedureType.SACRIFICIO to SkillId.SACRIFICIO,
            PendingProcedureType.MALA_SELECCION to SkillId.MALA_SELECCION,
            PendingProcedureType.EL_ULTIMO to SkillId.EL_ULTIMO,
            PendingProcedureType.QUIEN_DA_MAS to SkillId.QUIEN_DA_MAS,
            PendingProcedureType.LA_ULTIMA_MENTIRA to SkillId.LA_ULTIMA_MENTIRA,
            PendingProcedureType.JUICIO_FINAL to SkillId.JUICIO_FINAL,
            PendingProcedureType.EL_MAS_AMADO to SkillId.EL_MAS_AMADO,
            PendingProcedureType.EQUILIBRIO_PERFECTO to SkillId.EQUILIBRIO_PERFECTO
        )
        resolvedCases.forEachIndexed { idx, (procType, expectedSkill) ->
            val proc = PendingProcedure(
                id = "proc_$idx",
                type = procType,
                activatorPlayerId = "p1",
                skillName = procType.name,
                targetPlayerId = "p2",
                selectedColor = CardColor.VERDE,
                penalizedPlayerIds = listOf("p2"),
                sacrificedTurns = 2
            )
            val prev = base.copy(pendingProcedure = proc)
            val next = base.copy(pendingProcedure = null)
            val ev = SkillPresentationBuilder.buildSharedEvent(prev, next, eventId = 200L + idx)
            assertNotNull("Expected resolution event for $procType", ev)
            assertEquals(expectedSkill, ev!!.skillId)
        }

        // Mezcla Imperfecta & Ruleta Rusa must NOT collide with generic shared overlay
        listOf(PendingProcedureType.MEZCLA_IMPERFECTA, PendingProcedureType.RULETA_RUSA).forEachIndexed { idx, procType ->
            val proc = PendingProcedure(id = "ded_$idx", type = procType, activatorPlayerId = "p1", skillName = procType.name)
            assertNull(SkillPresentationBuilder.buildSharedEvent(base.copy(pendingProcedure = proc), base, 300L + idx))
        }
    }

    @Test
    fun procedureIntroSkillsEmitDecorativeEventsWithoutBlockingRouletteOrUno() {
        val base = baseState()
        val introTypes = listOf(
            PendingProcedureType.MALA_SELECCION to SkillId.MALA_SELECCION,
            PendingProcedureType.QUIEN_DA_MAS to SkillId.QUIEN_DA_MAS,
            PendingProcedureType.LA_ULTIMA_MENTIRA to SkillId.LA_ULTIMA_MENTIRA,
            PendingProcedureType.JUICIO_FINAL to SkillId.JUICIO_FINAL,
            PendingProcedureType.EL_MAS_AMADO to SkillId.EL_MAS_AMADO,
            PendingProcedureType.EQUILIBRIO_PERFECTO to SkillId.EQUILIBRIO_PERFECTO,
            PendingProcedureType.SACRIFICIO to SkillId.SACRIFICIO,
            PendingProcedureType.EPIDEMIA to SkillId.EPIDEMIA
        )
        introTypes.forEachIndexed { idx, (procType, expectedSkill) ->
            val proc = PendingProcedure(id = "intro_$idx", type = procType, activatorPlayerId = "p1", skillName = procType.name)
            val ev = SkillPresentationBuilder.buildSharedEvent(base, base.copy(pendingProcedure = proc), 400L + idx)
            assertNotNull("Expected intro event for $procType", ev)
            assertEquals(expectedSkill, ev!!.skillId)
            assertEquals(AnimationPlaybackState.DECORATIVE, ev.playbackState)
        }
        // Ruleta Rusa & El Último must remain immediately interactive
        listOf(PendingProcedureType.RULETA_RUSA, PendingProcedureType.EL_ULTIMO).forEachIndexed { idx, procType ->
            val proc = PendingProcedure(id = "imm_$idx", type = procType, activatorPlayerId = "p1", skillName = procType.name)
            assertNull(SkillPresentationBuilder.buildSharedEvent(base, base.copy(pendingProcedure = proc), 500L + idx))
        }
    }

    @Test
    fun projectedGameStateForwardsParityFieldsWithoutLeakingOpponentHands() {
        val snap = OnlineRoomSnapshot(
            roomCode = "ABC123",
            hostUid = "u1",
            status = OnlineRoomStatus.PLAYING,
            maxPlayers = 4,
            memberUids = listOf("u1", "u2"),
            players = listOf(
                OnlineSeat("p1", "u1", "Aiden", false, BotDifficulty.MEDIO, true, 1, 0, 1000L, "aiden"),
                OnlineSeat("p2", "u2", "Lyra", false, BotDifficulty.MEDIO, true, 5, 1, 1000L, "lyra")
            ),
            activeColor = CardColor.AZUL,
            direction = TurnDirection.CLOCKWISE,
            currentPlayerIndex = 0,
            turnNumber = 4,
            drawsThisTurn = 0,
            hasPlayedCardThisTurn = false,
            hasDrawnThisTurn = false,
            discardTop = listOf(ArcanaCard("d1", CardKind.NUMERIC, CardColor.AZUL, number = 7)),
            drawPileCount = 42,
            selectedSkillSlots = (1..16).toList(),
            activeEffects = emptyList(),
            pendingProcedurePublic = null,
            winnerId = null,
            finishReason = "",
            lastEffectBanner = "Turno de Aiden",
            lastActionId = "a1",
            version = 9,
            manualEndTurnMode = false
        )
        val selfCard = ArcanaCard("mine_1", CardKind.NUMERIC, CardColor.ROJO, number = 4)
        val expired = listOf(ExpiredEffectEvent(id = "exp_77", label = "Bajo Cero", targetName = "Lyra"))
        val hist = listOf(HistoryEntry("h1", 4, "CARTA", "Lyra", "Jugó Azul 7"))

        val projected = snap.toProjectedGameState(
            selfUid = "u1",
            selfHand = listOf(selfCard),
            lastActionEventId = 19L,
            recentlyExpired = expired,
            history = hist
        )

        assertEquals(19L, projected.lastActionEventId)
        assertEquals(expired, projected.recentlyExpired)
        assertEquals(hist, projected.history)
        assertEquals(listOf(selfCard), projected.players[0].hand)
        assertTrue(projected.players[1].hand.isEmpty())
        assertEquals(5, projected.players[1].toolCardCount)
    }

    @Test
    fun cardDrawStepFaceDownOnlyFlagDefaultsFalse() {
        val card = ArcanaCard("c1", CardKind.NUMERIC, CardColor.ROJO, number = 2)
        val def = CardDrawStep(1L, card, "p1", "Aiden", false, 1, 1, "Roba", 400L)
        val opaque = def.copy(faceDownOnly = true)
        assertFalse(def.faceDownOnly)
        assertTrue(opaque.faceDownOnly)
    }
}
