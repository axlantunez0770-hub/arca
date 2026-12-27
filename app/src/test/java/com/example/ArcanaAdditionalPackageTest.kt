package com.example

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ToolMatchEngine
import com.example.arcana.online.*
import org.junit.Assert.*
import org.junit.Test

class ArcanaAdditionalPackageTest {

    // --- 1. TOOL MODE EXACT PLAYERS & IDEMPOTENT TURN FINISH ---

    @Test
    fun toolModePreservesExactPlayersNamesAndCharacters() {
        val selected = listOf(
            Player(id = "tp_a", name = "Elena", type = PlayerType.HUMAN, characterId = "vidente_lunar"),
            Player(id = "tp_b", name = "Dante", type = PlayerType.HUMAN, characterId = "caballero_eclipse"),
            Player(id = "tp_c", name = "Sora", type = PlayerType.HUMAN, characterId = "cazador_runico")
        )
        val skills = listOf(3, 7, 12, 20)
        val match = ToolMatchEngine.createMatch(
            name = "Noche Arcana",
            players = selected,
            selectedSkillSlots = skills,
            direction = TurnDirection.CLOCKWISE
        )
        assertEquals(3, match.players.size)
        assertEquals(listOf("Elena", "Dante", "Sora"), match.players.map { it.name })
        assertEquals(
            listOf("vidente_lunar", "caballero_eclipse", "cazador_runico"),
            match.players.map { it.characterId }
        )
        assertEquals(skills, match.selectedSkillSlots)
        assertEquals("Elena", match.currentPlayer?.name)
    }

    @Test
    fun toolFinishMyTurnPreventsDoubleTapOnSameTurn() {
        val players = listOf(
            Player(id = "p1", name = "Uno"),
            Player(id = "p2", name = "Dos"),
            Player(id = "p3", name = "Tres")
        )
        val state = ToolMatchEngine.createMatch("Mesa", players, emptyList(), TurnDirection.CLOCKWISE)
        assertEquals(1, state.turnNumber)
        assertEquals("p1", state.currentPlayer?.id)

        // First tap succeeds and advances to p2, turn 2
        val afterFirst = ToolMatchEngine.finishMyTurn(state, expectedTurnNumber = 1, expectedPlayerId = "p1")
        assertEquals(2, afterFirst.turnNumber)
        assertEquals("p2", afterFirst.currentPlayer?.id)

        // Stale double-tap for turn 1 / p1 is strictly rejected
        val afterDoubleTap = ToolMatchEngine.finishMyTurn(afterFirst, expectedTurnNumber = 1, expectedPlayerId = "p1")
        assertEquals(afterFirst, afterDoubleTap)

        // Wrong player trying to finish p2's turn is rejected
        val wrongPlayer = ToolMatchEngine.finishMyTurn(afterFirst, expectedTurnNumber = 2, expectedPlayerId = "p3")
        assertEquals(afterFirst, wrongPlayer)
    }

    @Test
    fun toolFinishMyTurnBlockedWhileProcedurePending() {
        val players = listOf(Player(id = "p1", name = "Uno"), Player(id = "p2", name = "Dos"))
        val state = ToolMatchEngine.createMatch("Mesa", players, listOf(11), TurnDirection.CLOCKWISE)
        val withProc = ToolMatchEngine.activateSkill(state, 11, "p1")
        assertNotNull(withProc.pendingProcedure)

        val attempt = ToolMatchEngine.finishMyTurn(withProc, expectedTurnNumber = 1, expectedPlayerId = "p1")
        assertEquals(withProc, attempt)
    }

    // --- 2. CONSECUTIVE 1..16 SKILL NUMBERING ---

    @Test
    fun skillDisplayPositionRenumbersConsecutivelyWithoutChangingInternalIds() {
        val originalSlots = listOf(3, 7, 12, 20)
        val allSkills = SkillLibrary.officialSlots()

        assertEquals(1, SkillLibrary.displayPosition(originalSlots, 3))
        assertEquals(2, SkillLibrary.displayPosition(originalSlots, 7))
        assertEquals(3, SkillLibrary.displayPosition(originalSlots, 12))
        assertEquals(4, SkillLibrary.displayPosition(originalSlots, 20))
        assertEquals(0, SkillLibrary.displayPosition(originalSlots, 1))

        val numbered = SkillLibrary.numberedSelection(originalSlots, allSkills)
        assertEquals(listOf(1, 2, 3, 4), numbered.map { it.first })
        assertEquals(originalSlots, numbered.map { it.second.slotNumber })
    }

    @Test
    fun toolSkillActivationLogsConsecutivePosition() {
        val players = listOf(Player(id = "p1", name = "Ana"), Player(id = "p2", name = "Luis"))
        val selected = listOf(3, 11, 20)
        val match = ToolMatchEngine.createMatch("Mesa", players, selected, TurnDirection.CLOCKWISE)
        val activated = ToolMatchEngine.activateSkill(match, skillSlotNumber = 11, activatorPlayerId = "p1")

        val entry = activated.history.last { it.category == "HABILIDAD" }
        assertTrue("Expected consecutive #2 in log: ${entry.message}", entry.message.contains("#2"))
        // Internal slot reference remains 11!
        assertEquals(11, activated.pendingProcedure?.skillSlotNumber)
    }

    // --- 3. MENDIGO DEADLOCK FIX (LOCAL & ONLINE) ---

    @Test
    fun beggarEligibleDonorsExcludesFullyLockedHandsAndSupportsOnlineCounts() {
        val room = OnlineRoomSnapshot(
            roomCode = "12345",
            hostUid = "u1",
            status = OnlineRoomStatus.PLAYING,
            maxPlayers = 4,
            memberUids = listOf("u1", "u2", "u3"),
            players = listOf(
                OnlineSeat("s1", "u1", "Mendigo", false, BotDifficulty.MEDIO, true, handCount = 2, avatarColorIndex = 0, lastSeenMs = 0L),
                OnlineSeat("s2", "u2", "Bloqueado", false, BotDifficulty.MEDIO, true, handCount = 2, avatarColorIndex = 1, lastSeenMs = 0L),
                OnlineSeat("s3", "u3", "Disponible", false, BotDifficulty.MEDIO, true, handCount = 3, avatarColorIndex = 2, lastSeenMs = 0L)
            ),
            activeColor = CardColor.ROJO,
            direction = TurnDirection.CLOCKWISE,
            currentPlayerIndex = 0,
            turnNumber = 1,
            drawsThisTurn = 0,
            hasPlayedCardThisTurn = false,
            hasDrawnThisTurn = false,
            discardTop = emptyList(),
            drawPileCount = 40,
            selectedSkillSlots = listOf(11),
            activeEffects = emptyList(),
            pendingProcedurePublic = null,
            winnerId = null,
            finishReason = "",
            lastEffectBanner = null,
            lastActionId = null,
            version = 1,
            manualEndTurnMode = false,
            lockedCards = listOf(
                LockedCardState("c1", "s2", "eff1"),
                LockedCardState("c2", "s2", "eff1")
            )
        )

        val donors = room.beggarEligibleDonorSeats("s1")
        assertEquals(listOf("s3"), donors.map { it.id })
        assertFalse(room.canBeggarDrawFromDeckByCounts("s1", beggarHandSize = 2))
    }

    @Test
    fun beggarAllowsDeckDrawInOnlineWhenAllRivalsHaveOneOrZeroCards() {
        val room = OnlineRoomSnapshot(
            roomCode = "54321",
            hostUid = "u1",
            status = OnlineRoomStatus.PLAYING,
            maxPlayers = 4,
            memberUids = listOf("u1", "u2"),
            players = listOf(
                OnlineSeat("s1", "u1", "Mendigo", false, BotDifficulty.MEDIO, true, handCount = 2, avatarColorIndex = 0, lastSeenMs = 0L),
                OnlineSeat("s2", "u2", "Rival", false, BotDifficulty.MEDIO, true, handCount = 1, avatarColorIndex = 1, lastSeenMs = 0L)
            ),
            activeColor = CardColor.AZUL,
            direction = TurnDirection.CLOCKWISE,
            currentPlayerIndex = 0,
            turnNumber = 1,
            drawsThisTurn = 0,
            hasPlayedCardThisTurn = false,
            hasDrawnThisTurn = false,
            discardTop = emptyList(),
            drawPileCount = 40,
            selectedSkillSlots = listOf(11),
            activeEffects = emptyList(),
            pendingProcedurePublic = null,
            winnerId = null,
            finishReason = "",
            lastEffectBanner = null,
            lastActionId = null,
            version = 1,
            manualEndTurnMode = false
        )

        assertTrue(room.canBeggarDrawFromDeckByCounts("s1", beggarHandSize = 2))
        assertFalse(room.canBeggarDrawFromDeckByCounts("s1", beggarHandSize = 4))
    }

    @Test
    fun resolveMaldicionDelMendigoAdvancesAndNeverLeavesPendingProcedure() {
        val players = listOf(
            Player(id = "p1", name = "Activador"),
            Player(id = "p2", name = "Rival")
        )
        val started = ArcanaGameEngine.startNewGame(
            playersInput = players,
            selectedSkillSlots = SkillLibrary.officialSlots().filter { !it.isReserved }.take(16).map { it.slotNumber },
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE
        ).copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = PendingProcedure(
                id = "proc_mendigo",
                type = PendingProcedureType.MALDICION_DEL_MENDIGO,
                skillSlotNumber = 11,
                skillName = "Maldición del Mendigo",
                activatorPlayerId = "p1",
                currentResponderId = "p1"
            )
        )

        val resolved = ArcanaGameEngine.resolveMaldicionDelMendigo(started, "p2")
        assertNull(resolved.pendingProcedure)
        assertTrue(ArcanaGameEngine.hasBeggarCurse(resolved, "p2"))
    }

    // --- 4. SOCIAL MODELS: IDS, REAL PRESENCE & ANTI-SPAM ---

    @Test
    fun socialDeterministicIdsPreventDuplicates() {
        assertEquals(SocialIds.pairId("uid_b", "uid_a"), SocialIds.pairId("uid_a", "uid_b"))
        assertEquals("uid_a_uid_b", SocialIds.pairId("uid_b", "uid_a"))
        assertEquals("48291_uid_z", SocialIds.inviteId("48291", "uid_z"))
    }

    @Test
    fun presenceStalenessReportsOfflineWhenHeartbeatExpired() {
        val now = 1_000_000L
        val fresh = PublicUserProfile(
            userId = "u1",
            displayName = "Luna",
            displayNameLower = "luna",
            presenceStatus = PresenceStatus.IN_GAME,
            lastActiveAtMs = now - 20_000L
        )
        val stale = fresh.copy(lastActiveAtMs = now - 120_000L)
        val explicitOffline = fresh.copy(presenceStatus = PresenceStatus.OFFLINE)

        assertEquals(PresenceStatus.IN_GAME, fresh.effectiveStatus(now))
        assertEquals(PresenceStatus.OFFLINE, stale.effectiveStatus(now))
        assertEquals(PresenceStatus.OFFLINE, explicitOffline.effectiveStatus(now))
    }

    @Test
    fun chatSpamGuardRejectsBlankLongCooldownAndDuplicateMessages() {
        val now = 50_000L
        assertTrue(ChatSpamGuard.validate("   ", null, 0L, now) is ChatValidationResult.Rejected)
        assertTrue(ChatSpamGuard.validate("a".repeat(301), null, 0L, now) is ChatValidationResult.Rejected)
        assertTrue(ChatSpamGuard.validate("hola", "otro", now - 500L, now) is ChatValidationResult.Rejected)
        assertTrue(ChatSpamGuard.validate("Hola", "hola", now - 5_000L, now) is ChatValidationResult.Rejected)
        val valid = ChatSpamGuard.validate("  Buena jugada!  ", "hola", now - 5_000L, now)
        assertEquals(ChatValidationResult.Valid("Buena jugada!"), valid)
    }

    // --- 5. ONLINE MODELS HISTORY & BEGGAR ACTION ROUND-TRIP ---

    @Test
    fun onlineHistoryEntryRoundTripsSafely() {
        val entry = HistoryEntry(
            id = "h_1",
            turnNumber = 4,
            category = "HABILIDAD",
            actorName = "Vidente",
            message = "Activó #2 Búsqueda Colorida",
            timestampMs = 123456L
        )
        val decoded = historyEntryFromMap(historyEntryToMap(entry))
        assertEquals(entry, decoded)
        assertTrue(OnlineActionType.entries.contains(OnlineActionType.BEGGAR_DRAW_DECK))
    }
}
