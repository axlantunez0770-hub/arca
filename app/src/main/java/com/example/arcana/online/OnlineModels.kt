package com.example.arcana.online

import com.example.arcana.data.*

enum class OnlineRoomStatus {
    WAITING,
    PLAYING,
    FINISHED
}

enum class OnlineActionType {
    PLAY_CARDS,
    NORMAL_DRAW,
    END_TURN,
    BEGGAR_TRANSFER,
    BEGGAR_DRAW_DECK,
    RESOLVE_COLOR_WHEEL,
    RESOLVE_VINCULO,
    RESOLVE_BUSQUEDA,
    RESOLVE_ROTACION,
    RESOLVE_DIVIDE,
    SELECT_OJO_TARGET,
    RESOLVE_OJO_EXCHANGE,
    RESOLVE_BAJO_CERO,
    SUBMIT_MALA_SELECCION_COLOR,
    SUBMIT_MALA_SELECCION_CARD,
    RESOLVE_COLOR_PROHIBIDO,
    RESOLVE_MEZCLA,
    RESOLVE_MENDIGO,
    SET_ROULETTE_STARTER,
    FIRE_ROULETTE,
    RESOLVE_EL_ULTIMO,
    SUBMIT_QUIEN_DA_MAS,
    SUBMIT_MENTIRA_SETUP,
    SUBMIT_MENTIRA_CLAIM,
    RESOLVE_MENTIRA,
    SELECT_JUICIO_PLAYERS,
    SUBMIT_JUICIO_CHOICE,
    RESOLVE_DOMO,
    START_GOLPE_CADENA,
    STEP_GOLPE_CADENA,
    SUBMIT_EL_MAS_AMADO_VOTE,
    RESOLVE_MALA_FORTUNA,
    SELECT_CADENAS_TARGET,
    RESOLVE_CADENAS_LOCK,
    SUBMIT_EQUILIBRIO_CHOICE,
    ACK_PROCEDURE_REVEAL,
    REGISTER_UNO_RESPONSE
}

data class OnlineSeat(
    val id: String,
    val uid: String,
    val name: String,
    val isBot: Boolean,
    val difficulty: BotDifficulty,
    val connected: Boolean,
    val handCount: Int,
    val avatarColorIndex: Int,
    val lastSeenMs: Long,
    val characterId: String = ""
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("uid", uid)
        put("name", name.take(24))
        put("isBot", isBot)
        put("difficulty", difficulty.name)
        put("connected", connected)
        put("handCount", handCount.coerceAtLeast(0))
        put("avatarColorIndex", avatarColorIndex.coerceIn(0, 7))
        put("lastSeenMs", lastSeenMs)
        if (characterId.isNotBlank()) put("characterId", characterId.take(40))
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): OnlineSeat = OnlineSeat(
            id = (map["id"] as? String).orEmpty(),
            uid = (map["uid"] as? String).orEmpty(),
            name = (map["name"] as? String) ?: "Jugador",
            isBot = (map["isBot"] as? Boolean) ?: false,
            difficulty = safeEnum(map["difficulty"] as? String, BotDifficulty.MEDIO),
            connected = (map["connected"] as? Boolean) ?: true,
            handCount = (map["handCount"] as? Number)?.toInt() ?: 0,
            avatarColorIndex = (map["avatarColorIndex"] as? Number)?.toInt() ?: 0,
            lastSeenMs = (map["lastSeenMs"] as? Number)?.toLong() ?: 0L,
            characterId = (map["characterId"] as? String).orEmpty()
        )
    }
}

data class OnlineProcedurePublic(
    val id: String,
    val type: PendingProcedureType,
    val skillSlotNumber: Int?,
    val skillName: String,
    val activatorPlayerId: String,
    val step: Int,
    val currentResponderId: String?,
    val pendingPlayerIds: List<String>,
    val targetPlayerId: String?,
    val secondTargetPlayerId: String?,
    val selectedDirection: TurnDirection?,
    val publicSelectedColor: CardColor?,
    val chainPenalty: Int,
    val chainPassedPlayerIds: List<String>,
    val chainCurrentIndex: Int,
    val statusMessage: String,
    val revealReady: Boolean,
    val revealSummary: String,
    val tiedPlayerIds: List<String>,
    val actionLog: List<String>,
    val submittedCount: Int,
    val totalRequired: Int,
    val currentChamber: Int,
    val claimedHasColor: Boolean?,
    val triggerColorWheelAfter: Boolean,
    val quienDaMasQuota: Int? = null,
    val rouletteParticipantIds: List<String> = emptyList(),
    val unoRaceActive: Boolean = false,
    val unoExemptPlayerId: String? = null,
    val unoWinnerPlayerId: String? = null,
    val unoEligiblePlayerIds: List<String> = emptyList(),
    val unoResponseOrder: List<String> = emptyList(),
    val savedPlayerIds: List<String> = emptyList(),
    val penalizedPlayerIds: List<String> = emptyList(),
    val quienDaMasPotCount: Int = 0,
    val quienDaMasScores: Map<String, Int> = emptyMap(),
    val equilibriumMinHand: Int? = null,
    val cadenasTargetUnlockedIds: List<String> = emptyList()
) {
    /** Convierte a PendingProcedure seguro para UI (sin secretChoices, bulletChamber ni drawnMentiraCardId). */
    fun toUiProcedure(): PendingProcedure = PendingProcedure(
        id = id,
        type = type,
        skillSlotNumber = skillSlotNumber,
        skillName = skillName,
        activatorPlayerId = activatorPlayerId,
        step = step,
        currentResponderId = currentResponderId,
        pendingPlayerIds = pendingPlayerIds,
        targetPlayerId = targetPlayerId,
        secondTargetPlayerId = secondTargetPlayerId,
        selectedColor = publicSelectedColor,
        selectedDirection = selectedDirection,
        secretChoices = (0 until submittedCount).associate { "done_$it" to "HIDDEN" },
        bulletChamber = -1, // NEVER leaked to public room document!
        currentChamber = currentChamber,
        chainPenalty = chainPenalty,
        chainPassedPlayerIds = chainPassedPlayerIds,
        chainCurrentIndex = chainCurrentIndex,
        claimedHasColor = claimedHasColor,
        triggerColorWheelAfter = triggerColorWheelAfter,
        statusMessage = statusMessage,
        revealReady = revealReady,
        revealSummary = revealSummary,
        tiedPlayerIds = tiedPlayerIds,
        actionLog = actionLog,
        quienDaMasQuota = quienDaMasQuota,
        rouletteParticipantIds = rouletteParticipantIds,
        unoRaceActive = unoRaceActive,
        unoExemptPlayerId = unoExemptPlayerId,
        unoWinnerPlayerId = unoWinnerPlayerId,
        unoEligiblePlayerIds = unoEligiblePlayerIds,
        unoResponseOrder = unoResponseOrder,
        savedPlayerIds = savedPlayerIds,
        penalizedPlayerIds = penalizedPlayerIds,
        quienDaMasPotCount = quienDaMasPotCount,
        quienDaMasScores = quienDaMasScores,
        drawnMentiraCardId = null, // NEVER leaked to public room document!
        equilibriumMinHand = equilibriumMinHand
    )

    fun toMap(): Map<String, Any> = buildMap<String, Any?> {
        put("id", id)
        put("type", type.name)
        put("skillSlotNumber", skillSlotNumber)
        put("skillName", skillName)
        put("activatorPlayerId", activatorPlayerId)
        put("step", step)
        put("currentResponderId", currentResponderId)
        put("pendingPlayerIds", pendingPlayerIds)
        put("targetPlayerId", targetPlayerId)
        put("secondTargetPlayerId", secondTargetPlayerId)
        put("selectedDirection", selectedDirection?.name)
        put("publicSelectedColor", publicSelectedColor?.name)
        put("chainPenalty", chainPenalty)
        put("chainPassedPlayerIds", chainPassedPlayerIds)
        put("chainCurrentIndex", chainCurrentIndex)
        put("statusMessage", statusMessage.take(300))
        put("revealReady", revealReady)
        put("revealSummary", revealSummary.take(600))
        put("tiedPlayerIds", tiedPlayerIds)
        put("actionLog", actionLog.takeLast(12).map { it.take(180) })
        put("submittedCount", submittedCount)
        put("totalRequired", totalRequired)
        put("currentChamber", currentChamber)
        put("claimedHasColor", claimedHasColor)
        put("triggerColorWheelAfter", triggerColorWheelAfter)
        put("quienDaMasQuota", quienDaMasQuota)
        put("rouletteParticipantIds", rouletteParticipantIds)
        put("unoRaceActive", unoRaceActive)
        put("unoExemptPlayerId", unoExemptPlayerId)
        put("unoWinnerPlayerId", unoWinnerPlayerId)
        put("unoEligiblePlayerIds", unoEligiblePlayerIds)
        put("unoResponseOrder", unoResponseOrder)
        put("savedPlayerIds", savedPlayerIds)
        put("penalizedPlayerIds", penalizedPlayerIds)
        put("quienDaMasPotCount", quienDaMasPotCount)
        put("quienDaMasScores", quienDaMasScores)
        put("equilibriumMinHand", equilibriumMinHand)
        put("cadenasTargetUnlockedIds", cadenasTargetUnlockedIds)
    }.filterValues { it != null }.mapValues { it.value!! }

    companion object {
        fun fromEngine(proc: PendingProcedure, state: EnCasaGameState? = null): OnlineProcedurePublic {
            val isSecretColor = proc.type == PendingProcedureType.MALA_SELECCION && !proc.revealReady
            val cadenasOpaqueIds = if (
                proc.type == PendingProcedureType.CADENAS_PERPETUAS &&
                proc.step == 1 &&
                proc.targetPlayerId != null &&
                state != null
            ) {
                // Expose only opaque card IDs (sorted) so activator can pick face-down cards without seeing values!
                state.players.find { it.id == proc.targetPlayerId }
                    ?.hand
                    ?.filterNot { state.isCardLocked(it.id) }
                    ?.map { it.id }
                    ?.sorted()
                    .orEmpty()
            } else emptyList()
            return OnlineProcedurePublic(
                id = proc.id,
                type = proc.type,
                skillSlotNumber = proc.skillSlotNumber,
                skillName = proc.skillName,
                activatorPlayerId = proc.activatorPlayerId,
                step = proc.step,
                currentResponderId = proc.currentResponderId,
                pendingPlayerIds = proc.pendingPlayerIds,
                targetPlayerId = proc.targetPlayerId,
                secondTargetPlayerId = proc.secondTargetPlayerId,
                selectedDirection = proc.selectedDirection,
                publicSelectedColor = if (isSecretColor) null else proc.selectedColor,
                chainPenalty = proc.chainPenalty,
                chainPassedPlayerIds = proc.chainPassedPlayerIds,
                chainCurrentIndex = proc.chainCurrentIndex,
                statusMessage = proc.statusMessage,
                revealReady = proc.revealReady,
                revealSummary = proc.revealSummary,
                tiedPlayerIds = proc.tiedPlayerIds,
                actionLog = proc.actionLog.takeLast(12),
                submittedCount = proc.secretChoices.size,
                totalRequired = proc.pendingPlayerIds.size,
                currentChamber = proc.currentChamber,
                claimedHasColor = proc.claimedHasColor,
                triggerColorWheelAfter = proc.triggerColorWheelAfter,
                quienDaMasQuota = proc.quienDaMasQuota,
                rouletteParticipantIds = proc.rouletteParticipantIds,
                unoRaceActive = proc.unoRaceActive,
                unoExemptPlayerId = proc.unoExemptPlayerId,
                unoWinnerPlayerId = proc.unoWinnerPlayerId,
                unoEligiblePlayerIds = proc.unoEligiblePlayerIds,
                unoResponseOrder = proc.unoResponseOrder,
                savedPlayerIds = proc.savedPlayerIds,
                penalizedPlayerIds = proc.penalizedPlayerIds,
                quienDaMasPotCount = proc.quienDaMasPotCount,
                quienDaMasScores = proc.quienDaMasScores,
                equilibriumMinHand = proc.equilibriumMinHand,
                cadenasTargetUnlockedIds = cadenasOpaqueIds
            )
        }

        fun fromMap(map: Map<String, Any?>): OnlineProcedurePublic = OnlineProcedurePublic(
            id = (map["id"] as? String).orEmpty(),
            type = safeEnum(map["type"] as? String, PendingProcedureType.CHOOSE_COLOR_WHEEL),
            skillSlotNumber = (map["skillSlotNumber"] as? Number)?.toInt(),
            skillName = (map["skillName"] as? String).orEmpty(),
            activatorPlayerId = (map["activatorPlayerId"] as? String).orEmpty(),
            step = (map["step"] as? Number)?.toInt() ?: 0,
            currentResponderId = map["currentResponderId"] as? String,
            pendingPlayerIds = map.stringList("pendingPlayerIds"),
            targetPlayerId = map["targetPlayerId"] as? String,
            secondTargetPlayerId = map["secondTargetPlayerId"] as? String,
            selectedDirection = (map["selectedDirection"] as? String)?.let { safeEnumOrNull<TurnDirection>(it) },
            publicSelectedColor = (map["publicSelectedColor"] as? String)?.let { safeEnumOrNull<CardColor>(it) },
            chainPenalty = (map["chainPenalty"] as? Number)?.toInt() ?: 3,
            chainPassedPlayerIds = map.stringList("chainPassedPlayerIds"),
            chainCurrentIndex = (map["chainCurrentIndex"] as? Number)?.toInt() ?: 0,
            statusMessage = (map["statusMessage"] as? String).orEmpty(),
            revealReady = (map["revealReady"] as? Boolean) ?: false,
            revealSummary = (map["revealSummary"] as? String).orEmpty(),
            tiedPlayerIds = map.stringList("tiedPlayerIds"),
            actionLog = map.stringList("actionLog"),
            submittedCount = (map["submittedCount"] as? Number)?.toInt() ?: 0,
            totalRequired = (map["totalRequired"] as? Number)?.toInt() ?: 0,
            currentChamber = (map["currentChamber"] as? Number)?.toInt() ?: 0,
            claimedHasColor = map["claimedHasColor"] as? Boolean,
            triggerColorWheelAfter = (map["triggerColorWheelAfter"] as? Boolean) ?: false,
            quienDaMasQuota = (map["quienDaMasQuota"] as? Number)?.toInt(),
            rouletteParticipantIds = map.stringList("rouletteParticipantIds"),
            unoRaceActive = (map["unoRaceActive"] as? Boolean) ?: false,
            unoExemptPlayerId = map["unoExemptPlayerId"] as? String,
            unoWinnerPlayerId = map["unoWinnerPlayerId"] as? String,
            unoEligiblePlayerIds = map.stringList("unoEligiblePlayerIds"),
            unoResponseOrder = map.stringList("unoResponseOrder"),
            savedPlayerIds = map.stringList("savedPlayerIds"),
            penalizedPlayerIds = map.stringList("penalizedPlayerIds"),
            quienDaMasPotCount = (map["quienDaMasPotCount"] as? Number)?.toInt() ?: 0,
            quienDaMasScores = (map["quienDaMasScores"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
                val ks = k as? String
                val vi = (v as? Number)?.toInt()
                if (ks != null && vi != null) ks to vi else null
            }?.toMap().orEmpty(),
            equilibriumMinHand = (map["equilibriumMinHand"] as? Number)?.toInt(),
            cadenasTargetUnlockedIds = map.stringList("cadenasTargetUnlockedIds")
        )
    }
}

data class OnlineRoomSnapshot(
    val roomCode: String,
    val hostUid: String,
    val status: OnlineRoomStatus,
    val maxPlayers: Int,
    val memberUids: List<String>,
    val players: List<OnlineSeat>,
    val activeColor: CardColor,
    val direction: TurnDirection,
    val currentPlayerIndex: Int,
    val turnNumber: Int,
    val drawsThisTurn: Int,
    val hasPlayedCardThisTurn: Boolean,
    val hasDrawnThisTurn: Boolean,
    val discardTop: List<ArcanaCard>,
    val drawPileCount: Int,
    val selectedSkillSlots: List<Int>,
    val activeEffects: List<ActiveEffect>,
    val pendingProcedurePublic: OnlineProcedurePublic?,
    val winnerId: String?,
    val finishReason: String,
    val lastEffectBanner: String?,
    val lastActionId: String?,
    val version: Int,
    val manualEndTurnMode: Boolean,
    val deckRecycleCount: Int = 0,
    val lockedCards: List<LockedCardState> = emptyList(),
    val lastPresentationEvent: SharedPresentationEvent? = null,
    val lastWinningCards: List<ArcanaCard> = emptyList(),
    val matchAwards: List<MatchAward> = emptyList(),
    val finalScores: List<PlayerScoreSummary> = emptyList(),
    val winnerRecorded: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    val playerStats: Map<String, PlayerMatchStats> = emptyMap()
) {
    val currentSeat: OnlineSeat?
        get() = players.getOrNull(currentPlayerIndex)

    /** Donantes elegibles para Maldición del Mendigo usando handCount público menos cartas bloqueadas. */
    fun beggarEligibleDonorSeats(beggarSeatId: String): List<OnlineSeat> =
        players.filter { seat ->
            if (seat.id == beggarSeatId) return@filter false
            val lockedCount = lockedCards.count { it.ownerPlayerId == seat.id }
            (seat.handCount - lockedCount) > 0
        }

    /** Verdadero si en Online el mendigo puede robar directo del mazo (rivales <= 1 carta o sin donantes desbloqueados). */
    fun canBeggarDrawFromDeckByCounts(beggarSeatId: String, beggarHandSize: Int): Boolean {
        if (beggarHandSize >= DeckFactory.MAX_NORMAL_DRAW) return false
        if (drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW) return false
        val others = players.filter { it.id != beggarSeatId }
        val allOthersSingleOrEmpty = others.isNotEmpty() && others.all { it.handCount <= 1 }
        return allOthersSingleOrEmpty || beggarEligibleDonorSeats(beggarSeatId).isEmpty()
    }

    /** Construye un EnCasaGameState local proyectado SOLO con la mano del usuario actual. */
    fun toProjectedGameState(selfUid: String, selfHand: List<ArcanaCard>): EnCasaGameState {
        val projectedPlayers = players.map { seat ->
            val hand = if (seat.uid == selfUid) selfHand else emptyList()
            Player(
                id = seat.id,
                name = seat.name,
                type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                difficulty = seat.difficulty,
                hand = hand,
                isConnected = seat.connected,
                toolCardCount = seat.handCount,
                characterId = seat.characterId.ifBlank { null }
            )
        }
        val phase = when {
            status == OnlineRoomStatus.FINISHED -> GamePhase.FINISHED
            pendingProcedurePublic != null -> GamePhase.PROCEDURE_PAUSED
            else -> GamePhase.PLAYING
        }
        return EnCasaGameState(
            matchId = "online_$roomCode",
            phase = phase,
            players = projectedPlayers,
            selectedSkillSlots = selectedSkillSlots,
            drawPile = emptyList(),
            discardPile = discardTop,
            activeColor = activeColor,
            currentPlayerIndex = currentPlayerIndex.coerceIn(0, (projectedPlayers.size - 1).coerceAtLeast(0)),
            direction = direction,
            turnNumber = turnNumber,
            drawsThisTurn = drawsThisTurn,
            hasDrawnThisTurn = hasDrawnThisTurn,
            hasPlayedCardThisTurn = hasPlayedCardThisTurn,
            activeEffects = activeEffects,
            pendingProcedure = pendingProcedurePublic?.toUiProcedure(),
            procedureRevealedForId = pendingProcedurePublic?.currentResponderId,
            winnerId = winnerId,
            finishReason = finishReason,
            manualEndTurnMode = manualEndTurnMode,
            handRevealedForCurrentPlayer = true,
            lastEffectBanner = lastEffectBanner,
            deckRecycleCount = deckRecycleCount,
            lockedCards = lockedCards,
            lastWinningCards = lastWinningCards,
            matchAwards = matchAwards,
            finalScores = finalScores,
            winnerRecorded = winnerRecorded,
            history = history,
            playerStats = playerStats
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): OnlineRoomSnapshot {
            val rawPlayers = (map["players"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawDiscard = (map["discardTop"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawEffects = (map["activeEffects"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawSlots = (map["selectedSkillSlots"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
            val rawLocked = (map["lockedCards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawWinCards = (map["lastWinningCards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawAwards = (map["matchAwards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawScores = (map["finalScores"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawHistory = (map["history"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            val rawPlayerStats = (map["playerStats"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
                val ks = k as? String
                val vm = v as? Map<String, Any?>
                if (ks != null && vm != null) ks to playerStatsFromMap(vm) else null
            }?.toMap().orEmpty()
            val procMap = map["pendingProcedurePublic"] as? Map<String, Any?>
            return OnlineRoomSnapshot(
                roomCode = (map["roomCode"] as? String).orEmpty(),
                hostUid = (map["hostUid"] as? String).orEmpty(),
                status = safeEnum(map["status"] as? String, OnlineRoomStatus.WAITING),
                maxPlayers = (map["maxPlayers"] as? Number)?.toInt() ?: 8,
                memberUids = map.stringList("memberUids"),
                players = rawPlayers.map { OnlineSeat.fromMap(it) },
                activeColor = safeEnum(map["activeColor"] as? String, CardColor.ROJO),
                direction = safeEnum(map["direction"] as? String, TurnDirection.CLOCKWISE),
                currentPlayerIndex = (map["currentPlayerIndex"] as? Number)?.toInt() ?: 0,
                turnNumber = (map["turnNumber"] as? Number)?.toInt() ?: 1,
                drawsThisTurn = (map["drawsThisTurn"] as? Number)?.toInt() ?: 0,
                hasPlayedCardThisTurn = (map["hasPlayedCardThisTurn"] as? Boolean) ?: false,
                hasDrawnThisTurn = (map["hasDrawnThisTurn"] as? Boolean) ?: false,
                discardTop = rawDiscard.map { cardFromMap(it) },
                drawPileCount = (map["drawPileCount"] as? Number)?.toInt() ?: 0,
                selectedSkillSlots = rawSlots,
                activeEffects = rawEffects.map { effectFromMap(it) },
                pendingProcedurePublic = procMap?.let { OnlineProcedurePublic.fromMap(it) },
                winnerId = map["winnerId"] as? String,
                finishReason = (map["finishReason"] as? String).orEmpty(),
                lastEffectBanner = map["lastEffectBanner"] as? String,
                lastActionId = map["lastActionId"] as? String,
                version = (map["version"] as? Number)?.toInt() ?: 0,
                manualEndTurnMode = (map["manualEndTurnMode"] as? Boolean) ?: false,
                deckRecycleCount = (map["deckRecycleCount"] as? Number)?.toInt() ?: 0,
                lockedCards = rawLocked.map { lockedCardFromMap(it) },
                lastPresentationEvent = SharedPresentationEvent.fromMap(map["lastPresentationEvent"]),
                lastWinningCards = rawWinCards.map { cardFromMap(it) },
                matchAwards = rawAwards.map { matchAwardFromMap(it) },
                finalScores = rawScores.map { finalScoreFromMap(it) },
                winnerRecorded = (map["winnerRecorded"] as? Boolean) ?: false,
                history = rawHistory.map { historyEntryFromMap(it) },
                playerStats = rawPlayerStats
            )
        }
    }
}

data class OnlineActionCommand(
    val id: String = "",
    val actorUid: String,
    val hostUid: String,
    val actionType: OnlineActionType,
    val clientNonce: String,
    val status: String = "PENDING",
    val cardIds: List<String>? = null,
    val targetId: String? = null,
    val secondTargetId: String? = null,
    val color: CardColor? = null,
    val direction: TurnDirection? = null,
    val flag: Boolean? = null
) {
    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): OnlineActionCommand = OnlineActionCommand(
            id = id,
            actorUid = (map["actorUid"] as? String).orEmpty(),
            hostUid = (map["hostUid"] as? String).orEmpty(),
            actionType = safeEnum(map["actionType"] as? String, OnlineActionType.END_TURN),
            clientNonce = (map["clientNonce"] as? String).orEmpty(),
            status = (map["status"] as? String) ?: "PENDING",
            cardIds = (map["cardIds"] as? List<*>)?.mapNotNull { it as? String },
            targetId = map["targetId"] as? String,
            secondTargetId = map["secondTargetId"] as? String,
            color = (map["color"] as? String)?.let { safeEnumOrNull<CardColor>(it) },
            direction = (map["direction"] as? String)?.let { safeEnumOrNull<TurnDirection>(it) },
            flag = map["flag"] as? Boolean
        )
    }
}

// ---------------- NATIVE MAP SERIALIZERS (zero JSON strings!) ----------------

internal inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T =
    if (raw == null) fallback else enumValues<T>().firstOrNull { it.name == raw } ?: fallback

internal inline fun <reified T : Enum<T>> safeEnumOrNull(raw: String?): T? =
    if (raw == null) null else enumValues<T>().firstOrNull { it.name == raw }

internal fun Map<String, Any?>.stringList(key: String): List<String> =
    (this[key] as? List<*>)?.mapNotNull { it as? String }.orEmpty()

internal fun cardToMap(card: ArcanaCard): Map<String, Any> = buildMap<String, Any?> {
    put("id", card.id)
    put("kind", card.kind.name)
    put("color", card.color?.name)
    put("number", card.number)
    put("skillSlotNumber", card.skillSlotNumber)
    put("skillName", card.skillName)
    put("hasColorChange", card.hasColorChange)
    put("specialDeckIndex", card.specialDeckIndex)
}.filterValues { it != null }.mapValues { it.value!! }

internal fun cardFromMap(map: Map<String, Any?>): ArcanaCard = ArcanaCard(
    id = (map["id"] as? String).orEmpty(),
    kind = safeEnum(map["kind"] as? String, CardKind.NUMERIC),
    color = (map["color"] as? String)?.let { safeEnumOrNull<CardColor>(it) },
    number = (map["number"] as? Number)?.toInt(),
    skillSlotNumber = (map["skillSlotNumber"] as? Number)?.toInt(),
    skillName = map["skillName"] as? String,
    hasColorChange = (map["hasColorChange"] as? Boolean) ?: false,
    specialDeckIndex = (map["specialDeckIndex"] as? Number)?.toInt()
)

internal fun lockedCardToMap(lock: LockedCardState): Map<String, Any> = mapOf(
    "cardId" to lock.cardId,
    "ownerPlayerId" to lock.ownerPlayerId,
    "effectId" to lock.effectId
)

internal fun lockedCardFromMap(map: Map<String, Any?>): LockedCardState = LockedCardState(
    cardId = (map["cardId"] as? String).orEmpty(),
    ownerPlayerId = (map["ownerPlayerId"] as? String).orEmpty(),
    effectId = (map["effectId"] as? String).orEmpty()
)

internal fun effectToMap(eff: ActiveEffect): Map<String, Any> = buildMap<String, Any?> {
    put("id", eff.id)
    put("type", eff.type.name)
    put("sourcePlayerId", eff.sourcePlayerId)
    put("targetPlayerId", eff.targetPlayerId)
    put("colorParam", eff.colorParam?.name)
    put("remainingTurns", eff.remainingTurns)
    put("initialTurns", eff.initialTurns)
    put("startsOnNextPlayer", eff.startsOnNextPlayer)
    put("activatedByPlayerId", eff.activatedByPlayerId)
    put("pendingStartTick", eff.pendingStartTick)
    put("durationMode", eff.durationMode.name)
    put("note", eff.note.take(160))
}.filterValues { it != null }.mapValues { it.value!! }

internal fun effectFromMap(map: Map<String, Any?>): ActiveEffect = ActiveEffect(
    id = (map["id"] as? String).orEmpty(),
    type = safeEnum(map["type"] as? String, ActiveEffectType.VINCULO_DE_SANGRE),
    sourcePlayerId = (map["sourcePlayerId"] as? String).orEmpty(),
    targetPlayerId = map["targetPlayerId"] as? String,
    colorParam = (map["colorParam"] as? String)?.let { safeEnumOrNull<CardColor>(it) },
    remainingTurns = (map["remainingTurns"] as? Number)?.toInt() ?: 0,
    initialTurns = (map["initialTurns"] as? Number)?.toInt() ?: 0,
    startsOnNextPlayer = (map["startsOnNextPlayer"] as? Boolean) ?: true,
    activatedByPlayerId = (map["activatedByPlayerId"] as? String).orEmpty(),
    pendingStartTick = (map["pendingStartTick"] as? Boolean) ?: false,
    durationMode = safeEnum(map["durationMode"] as? String, DurationMode.UNITARY),
    note = (map["note"] as? String).orEmpty()
)

internal fun procedureToMap(proc: PendingProcedure): Map<String, Any> = buildMap<String, Any?> {
    put("id", proc.id)
    put("type", proc.type.name)
    put("skillSlotNumber", proc.skillSlotNumber)
    put("skillName", proc.skillName)
    put("activatorPlayerId", proc.activatorPlayerId)
    put("step", proc.step)
    put("currentResponderId", proc.currentResponderId)
    put("pendingPlayerIds", proc.pendingPlayerIds)
    put("targetPlayerId", proc.targetPlayerId)
    put("secondTargetPlayerId", proc.secondTargetPlayerId)
    put("selectedColor", proc.selectedColor?.name)
    put("selectedDirection", proc.selectedDirection?.name)
    put("chosenCardIds", proc.chosenCardIds)
    put("stolenCardIds", proc.stolenCardIds)
    put("secretChoices", proc.secretChoices)
    put("bulletChamber", proc.bulletChamber)
    put("currentChamber", proc.currentChamber)
    put("rouletteShooterId", proc.rouletteShooterId)
    put("chainPenalty", proc.chainPenalty)
    put("chainPassedPlayerIds", proc.chainPassedPlayerIds)
    put("chainCurrentIndex", proc.chainCurrentIndex)
    put("claimedHasColor", proc.claimedHasColor)
    put("triggerColorWheelAfter", proc.triggerColorWheelAfter)
    put("statusMessage", proc.statusMessage)
    put("revealReady", proc.revealReady)
    put("revealSummary", proc.revealSummary)
    put("tiedPlayerIds", proc.tiedPlayerIds)
    put("actionLog", proc.actionLog.takeLast(12))
    put("quienDaMasQuota", proc.quienDaMasQuota)
    put("rouletteParticipantIds", proc.rouletteParticipantIds)
    put("unoRaceActive", proc.unoRaceActive)
    put("unoExemptPlayerId", proc.unoExemptPlayerId)
    put("unoWinnerPlayerId", proc.unoWinnerPlayerId)
    put("unoEligiblePlayerIds", proc.unoEligiblePlayerIds)
    put("unoResponseOrder", proc.unoResponseOrder)
    put("savedPlayerIds", proc.savedPlayerIds)
    put("penalizedPlayerIds", proc.penalizedPlayerIds)
    put("quienDaMasPotCount", proc.quienDaMasPotCount)
    put("quienDaMasScores", proc.quienDaMasScores)
    put("drawnMentiraCardId", proc.drawnMentiraCardId)
    put("equilibriumMinHand", proc.equilibriumMinHand)
}.filterValues { it != null }.mapValues { it.value!! }

@Suppress("UNCHECKED_CAST")
internal fun procedureFromMap(map: Map<String, Any?>): PendingProcedure {
    val rawSecrets = map["secretChoices"] as? Map<*, *>
    val secrets = rawSecrets?.entries?.mapNotNull { (k, v) ->
        val ks = k as? String
        val vs = v as? String
        if (ks != null && vs != null) ks to vs else null
    }?.toMap().orEmpty()
    return PendingProcedure(
        id = (map["id"] as? String).orEmpty(),
        type = safeEnum(map["type"] as? String, PendingProcedureType.CHOOSE_COLOR_WHEEL),
        skillSlotNumber = (map["skillSlotNumber"] as? Number)?.toInt(),
        skillName = (map["skillName"] as? String).orEmpty(),
        activatorPlayerId = (map["activatorPlayerId"] as? String).orEmpty(),
        step = (map["step"] as? Number)?.toInt() ?: 0,
        currentResponderId = map["currentResponderId"] as? String,
        pendingPlayerIds = map.stringList("pendingPlayerIds"),
        targetPlayerId = map["targetPlayerId"] as? String,
        secondTargetPlayerId = map["secondTargetPlayerId"] as? String,
        selectedColor = (map["selectedColor"] as? String)?.let { safeEnumOrNull<CardColor>(it) },
        selectedDirection = (map["selectedDirection"] as? String)?.let { safeEnumOrNull<TurnDirection>(it) },
        chosenCardIds = map.stringList("chosenCardIds"),
        stolenCardIds = map.stringList("stolenCardIds"),
        secretChoices = secrets,
        bulletChamber = (map["bulletChamber"] as? Number)?.toInt() ?: -1,
        currentChamber = (map["currentChamber"] as? Number)?.toInt() ?: 0,
        rouletteShooterId = map["rouletteShooterId"] as? String,
        chainPenalty = (map["chainPenalty"] as? Number)?.toInt() ?: 3,
        chainPassedPlayerIds = map.stringList("chainPassedPlayerIds"),
        chainCurrentIndex = (map["chainCurrentIndex"] as? Number)?.toInt() ?: 0,
        claimedHasColor = map["claimedHasColor"] as? Boolean,
        triggerColorWheelAfter = (map["triggerColorWheelAfter"] as? Boolean) ?: false,
        statusMessage = (map["statusMessage"] as? String).orEmpty(),
        revealReady = (map["revealReady"] as? Boolean) ?: false,
        revealSummary = (map["revealSummary"] as? String).orEmpty(),
        tiedPlayerIds = map.stringList("tiedPlayerIds"),
        actionLog = map.stringList("actionLog"),
        quienDaMasQuota = (map["quienDaMasQuota"] as? Number)?.toInt(),
        rouletteParticipantIds = map.stringList("rouletteParticipantIds"),
        unoRaceActive = (map["unoRaceActive"] as? Boolean) ?: false,
        unoExemptPlayerId = map["unoExemptPlayerId"] as? String,
        unoWinnerPlayerId = map["unoWinnerPlayerId"] as? String,
        unoEligiblePlayerIds = map.stringList("unoEligiblePlayerIds"),
        unoResponseOrder = map.stringList("unoResponseOrder"),
        savedPlayerIds = map.stringList("savedPlayerIds"),
        penalizedPlayerIds = map.stringList("penalizedPlayerIds"),
        quienDaMasPotCount = (map["quienDaMasPotCount"] as? Number)?.toInt() ?: 0,
        quienDaMasScores = (map["quienDaMasScores"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val ks = k as? String
            val vi = (v as? Number)?.toInt()
            if (ks != null && vi != null) ks to vi else null
        }?.toMap().orEmpty(),
        drawnMentiraCardId = map["drawnMentiraCardId"] as? String,
        equilibriumMinHand = (map["equilibriumMinHand"] as? Number)?.toInt()
    )
}

internal fun engineStateToMap(state: EnCasaGameState): Map<String, Any> = buildMap<String, Any?> {
    put("matchId", state.matchId)
    put("phase", state.phase.name)
    put("players", state.players.map { p ->
        mapOf(
            "id" to p.id,
            "name" to p.name,
            "type" to p.type.name,
            "difficulty" to p.difficulty.name,
            "hand" to p.hand.map { cardToMap(it) },
            "isConnected" to p.isConnected,
            "characterId" to (p.characterId ?: "")
        )
    })
    put("selectedSkillSlots", state.selectedSkillSlots)
    put("drawPile", state.drawPile.map { cardToMap(it) })
    put("discardPile", state.discardPile.map { cardToMap(it) })
    put("activeColor", state.activeColor.name)
    put("currentPlayerIndex", state.currentPlayerIndex)
    put("direction", state.direction.name)
    put("turnNumber", state.turnNumber)
    put("drawsThisTurn", state.drawsThisTurn)
    put("hasDrawnThisTurn", state.hasDrawnThisTurn)
    put("hasPlayedCardThisTurn", state.hasPlayedCardThisTurn)
    put("activeEffects", state.activeEffects.map { effectToMap(it) })
    put("pendingProcedure", state.pendingProcedure?.let { procedureToMap(it) })
    put("winnerId", state.winnerId)
    put("finishReason", state.finishReason)
    put("manualEndTurnMode", state.manualEndTurnMode)
    put("lastEffectBanner", state.lastEffectBanner)
    put("beggarTransferPending", state.beggarTransferPending)
    put("lockedCards", state.lockedCards.map { lockedCardToMap(it) })
    put("deckRecycleCount", state.deckRecycleCount)
    put("pendingForcedSkips", state.pendingForcedSkips)
    put("lastWinningCards", state.lastWinningCards.take(8).map { cardToMap(it) })
    put("playerStats", state.playerStats.mapValues { playerStatsToMap(it.value) })
    put("matchAwards", state.matchAwards.take(8).map { matchAwardToMap(it) })
    put("finalScores", state.finalScores.take(8).map { finalScoreToMap(it) })
    put("winnerRecorded", state.winnerRecorded)
}.filterValues { it != null }.mapValues { it.value!! }

internal fun engineStateFromMap(map: Map<String, Any?>): EnCasaGameState {
    val rawPlayers = (map["players"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawDraw = (map["drawPile"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawDiscard = (map["discardPile"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawEffects = (map["activeEffects"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawSlots = (map["selectedSkillSlots"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
    val rawLocked = (map["lockedCards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawSkips = (map["pendingForcedSkips"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
        val ks = k as? String
        val vi = (v as? Number)?.toInt()
        if (ks != null && vi != null) ks to vi else null
    }?.toMap().orEmpty()
    val rawWinCards = (map["lastWinningCards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawStats = (map["playerStats"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
        val ks = k as? String
        @Suppress("UNCHECKED_CAST")
        val vm = v as? Map<String, Any?>
        if (ks != null && vm != null) ks to playerStatsFromMap(vm) else null
    }?.toMap().orEmpty()
    val rawAwards = (map["matchAwards"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val rawScores = (map["finalScores"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
    val procMap = map["pendingProcedure"] as? Map<String, Any?>
    return EnCasaGameState(
        matchId = (map["matchId"] as? String).orEmpty(),
        phase = safeEnum(map["phase"] as? String, GamePhase.PLAYING),
        players = rawPlayers.map { pm ->
            val handRaw = (pm["hand"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
            Player(
                id = (pm["id"] as? String).orEmpty(),
                name = (pm["name"] as? String) ?: "Jugador",
                type = safeEnum(pm["type"] as? String, PlayerType.HUMAN),
                difficulty = safeEnum(pm["difficulty"] as? String, BotDifficulty.MEDIO),
                hand = handRaw.map { cardFromMap(it) },
                isConnected = (pm["isConnected"] as? Boolean) ?: true,
                characterId = (pm["characterId"] as? String)?.takeIf { it.isNotBlank() }
            )
        },
        selectedSkillSlots = rawSlots,
        drawPile = rawDraw.map { cardFromMap(it) },
        discardPile = rawDiscard.map { cardFromMap(it) },
        activeColor = safeEnum(map["activeColor"] as? String, CardColor.ROJO),
        currentPlayerIndex = (map["currentPlayerIndex"] as? Number)?.toInt() ?: 0,
        direction = safeEnum(map["direction"] as? String, TurnDirection.CLOCKWISE),
        turnNumber = (map["turnNumber"] as? Number)?.toInt() ?: 1,
        drawsThisTurn = (map["drawsThisTurn"] as? Number)?.toInt() ?: 0,
        hasDrawnThisTurn = (map["hasDrawnThisTurn"] as? Boolean) ?: false,
        hasPlayedCardThisTurn = (map["hasPlayedCardThisTurn"] as? Boolean) ?: false,
        activeEffects = rawEffects.map { effectFromMap(it) },
        pendingProcedure = procMap?.let { procedureFromMap(it) },
        winnerId = map["winnerId"] as? String,
        finishReason = (map["finishReason"] as? String).orEmpty(),
        manualEndTurnMode = (map["manualEndTurnMode"] as? Boolean) ?: false,
        handRevealedForCurrentPlayer = true,
        lastEffectBanner = map["lastEffectBanner"] as? String,
        beggarTransferPending = (map["beggarTransferPending"] as? Boolean) ?: false,
        lockedCards = rawLocked.map { lockedCardFromMap(it) },
        deckRecycleCount = (map["deckRecycleCount"] as? Number)?.toInt() ?: 0,
        pendingForcedSkips = rawSkips,
        lastWinningCards = rawWinCards.map { cardFromMap(it) },
        playerStats = rawStats,
        matchAwards = rawAwards.map { matchAwardFromMap(it) },
        finalScores = rawScores.map { finalScoreFromMap(it) },
        winnerRecorded = (map["winnerRecorded"] as? Boolean) ?: false
    )
}

internal fun matchAwardToMap(award: MatchAward): Map<String, Any> = buildMap<String, Any?> {
    put("playerId", award.playerId)
    put("playerName", award.playerName.take(32))
    put("characterId", award.characterId)
    put("seatIndex", award.seatIndex)
    put("categoryId", award.categoryId.take(40))
    put("title", award.title.take(60))
    put("description", award.description.take(140))
    put("statLabel", award.statLabel.take(40))
    put("statValue", award.statValue)
    put("isWinner", award.isWinner)
}.filterValues { it != null }.mapValues { it.value!! }

internal fun matchAwardFromMap(map: Map<String, Any?>): MatchAward = MatchAward(
    playerId = (map["playerId"] as? String).orEmpty(),
    playerName = (map["playerName"] as? String).orEmpty(),
    characterId = (map["characterId"] as? String)?.takeIf { it.isNotBlank() },
    seatIndex = (map["seatIndex"] as? Number)?.toInt() ?: 0,
    categoryId = (map["categoryId"] as? String).orEmpty(),
    title = (map["title"] as? String).orEmpty(),
    description = (map["description"] as? String).orEmpty(),
    statLabel = (map["statLabel"] as? String).orEmpty(),
    statValue = (map["statValue"] as? Number)?.toInt() ?: 0,
    isWinner = (map["isWinner"] as? Boolean) ?: false
)

internal fun finalScoreToMap(score: PlayerScoreSummary): Map<String, Any> = mapOf(
    "playerId" to score.playerId,
    "playerName" to score.playerName.take(32),
    "numericSum" to score.numericSum,
    "numericCount" to score.numericCount,
    "totalCards" to score.totalCards,
    "isWinner" to score.isWinner
)

internal fun finalScoreFromMap(map: Map<String, Any?>): PlayerScoreSummary = PlayerScoreSummary(
    playerId = (map["playerId"] as? String).orEmpty(),
    playerName = (map["playerName"] as? String).orEmpty(),
    numericSum = (map["numericSum"] as? Number)?.toInt() ?: 0,
    numericCount = (map["numericCount"] as? Number)?.toInt() ?: 0,
    totalCards = (map["totalCards"] as? Number)?.toInt() ?: 0,
    isWinner = (map["isWinner"] as? Boolean) ?: false
)

internal fun playerStatsToMap(stats: PlayerMatchStats): Map<String, Any> = mapOf(
    "playerId" to stats.playerId,
    "cardsPlayed" to stats.cardsPlayed,
    "cardsDrawn" to stats.cardsDrawn,
    "penaltyCardsDrawn" to stats.penaltyCardsDrawn,
    "attacksSent" to stats.attacksSent,
    "attacksReceived" to stats.attacksReceived,
    "negativeEffectsReceived" to stats.negativeEffectsReceived,
    "specialCardsPlayed" to stats.specialCardsPlayed,
    "protectionsBlocked" to stats.protectionsBlocked,
    "directionChanges" to stats.directionChanges,
    "skipsSent" to stats.skipsSent,
    "skipsReceived" to stats.skipsReceived,
    "turnsSurvived" to stats.turnsSurvived,
    "validPlaysWithoutDraw" to stats.validPlaysWithoutDraw,
    "multiCardChainsPlayed" to stats.multiCardChainsPlayed,
    "maxCardsInHand" to stats.maxCardsInHand,
    "timesLocked" to stats.timesLocked,
    "rouletteHits" to stats.rouletteHits,
    "cardsTransferred" to stats.cardsTransferred,
    "colorSearchesHit" to stats.colorSearchesHit
)

internal fun playerStatsFromMap(map: Map<String, Any?>): PlayerMatchStats = PlayerMatchStats(
    playerId = (map["playerId"] as? String).orEmpty(),
    cardsPlayed = (map["cardsPlayed"] as? Number)?.toInt() ?: 0,
    cardsDrawn = (map["cardsDrawn"] as? Number)?.toInt() ?: 0,
    penaltyCardsDrawn = (map["penaltyCardsDrawn"] as? Number)?.toInt() ?: 0,
    attacksSent = (map["attacksSent"] as? Number)?.toInt() ?: 0,
    attacksReceived = (map["attacksReceived"] as? Number)?.toInt() ?: 0,
    negativeEffectsReceived = (map["negativeEffectsReceived"] as? Number)?.toInt() ?: 0,
    specialCardsPlayed = (map["specialCardsPlayed"] as? Number)?.toInt() ?: 0,
    protectionsBlocked = (map["protectionsBlocked"] as? Number)?.toInt() ?: 0,
    directionChanges = (map["directionChanges"] as? Number)?.toInt() ?: 0,
    skipsSent = (map["skipsSent"] as? Number)?.toInt() ?: 0,
    skipsReceived = (map["skipsReceived"] as? Number)?.toInt() ?: 0,
    turnsSurvived = (map["turnsSurvived"] as? Number)?.toInt() ?: 0,
    validPlaysWithoutDraw = (map["validPlaysWithoutDraw"] as? Number)?.toInt() ?: 0,
    multiCardChainsPlayed = (map["multiCardChainsPlayed"] as? Number)?.toInt() ?: 0,
    maxCardsInHand = (map["maxCardsInHand"] as? Number)?.toInt() ?: 0,
    timesLocked = (map["timesLocked"] as? Number)?.toInt() ?: 0,
    rouletteHits = (map["rouletteHits"] as? Number)?.toInt() ?: 0,
    cardsTransferred = (map["cardsTransferred"] as? Number)?.toInt() ?: 0,
    colorSearchesHit = (map["colorSearchesHit"] as? Number)?.toInt() ?: 0
)

internal fun historyEntryToMap(entry: HistoryEntry): Map<String, Any> = mapOf(
    "id" to entry.id.take(80),
    "turnNumber" to entry.turnNumber,
    "category" to entry.category.take(32),
    "actorName" to entry.actorName.take(32),
    "message" to entry.message.take(200),
    "timestampMs" to entry.timestampMs
)

internal fun historyEntryFromMap(map: Map<String, Any?>): HistoryEntry = HistoryEntry(
    id = (map["id"] as? String).orEmpty(),
    turnNumber = (map["turnNumber"] as? Number)?.toInt() ?: 1,
    category = (map["category"] as? String).orEmpty(),
    actorName = (map["actorName"] as? String).orEmpty(),
    message = (map["message"] as? String).orEmpty(),
    timestampMs = (map["timestampMs"] as? Number)?.toLong() ?: 0L
)
