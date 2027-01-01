package com.example.arcana.engine

import com.example.arcana.data.*
import kotlin.math.floor
import kotlin.random.Random

/**
 * Motor central puro de reglas de ARCANA.
 * Compartido por humanos y bots. Independiente de la UI.
 * Garantiza conservación estricta de 112 cartas y clasificación central de efectos.
 */
object ArcanaGameEngine {

    const val BAJO_CERO_TURNS = 4
    private const val MAX_HISTORY_ENTRIES = 180
    private const val MAX_DRAW_DELIVERIES = 24

    private var eventSeq = 0
    private var drawDeliverySeq = 0L
    private fun nextId(prefix: String): String = "${prefix}_${System.currentTimeMillis()}_${++eventSeq}"
    private fun appendHistoryBounded(existing: List<HistoryEntry>, entry: HistoryEntry): List<HistoryEntry> =
        if (existing.size >= MAX_HISTORY_ENTRIES) existing.drop(existing.size - MAX_HISTORY_ENTRIES + 1) + entry
        else existing + entry

    // ---------------- SETUP ----------------

    fun startNewGame(
        playersInput: List<Player>,
        selectedSkillSlots: List<Int>,
        startingPlayerIndex: Int,
        direction: TurnDirection,
        manualEndTurnMode: Boolean = false,
        skillOverrides: Map<Int, SkillOverride> = emptyMap(),
        random: Random = Random.Default
    ): EnCasaGameState {
        require(playersInput.size in 2..8) { "La partida requiere entre 2 y 8 jugadores." }
        require(playersInput.map { it.id }.distinct().size == playersInput.size) {
            "Todos los jugadores deben tener identificadores únicos."
        }
        require(selectedSkillSlots.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Deben confirmarse exactamente 16 habilidades antes de repartir."
        }
        require(selectedSkillSlots.distinct().size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
            "Las 16 habilidades seleccionadas deben ser distintas."
        }

        val deck = DeckFactory.createDeck(selectedSkillSlots).shuffled(random).toMutableList()
        val dealtPlayers = playersInput.map { p ->
            val hand = mutableListOf<ArcanaCard>()
            repeat(DeckFactory.CARDS_PER_PLAYER) {
                hand.add(deck.removeAt(0))
            }
            p.copy(hand = hand)
        }

        // First discard card: prefer a numeric card so match starts clearly
        val firstDiscardIndex = deck.indexOfFirst { it.kind == CardKind.NUMERIC }.takeIf { it >= 0 } ?: 0
        val firstDiscard = deck.removeAt(firstDiscardIndex)
        val initialColor = firstDiscard.color?.takeIf { it != CardColor.NEGRO } ?: CardColor.ROJO
        val startIdx = startingPlayerIndex.coerceIn(0, dealtPlayers.lastIndex)
        val startPlayer = dealtPlayers[startIdx]

        val needsVeil = startPlayer.type == PlayerType.HUMAN && dealtPlayers.count { it.type == PlayerType.HUMAN } > 1
        val initialState = EnCasaGameState(
            phase = if (needsVeil) GamePhase.AWAITING_PASS_DEVICE else GamePhase.PLAYING,
            players = dealtPlayers,
            selectedSkillSlots = selectedSkillSlots,
            drawPile = deck,
            discardPile = listOf(firstDiscard),
            activeColor = initialColor,
            currentPlayerIndex = startIdx,
            direction = direction,
            turnNumber = 1,
            manualEndTurnMode = manualEndTurnMode,
            handRevealedForCurrentPlayer = startPlayer.type == PlayerType.BOT,
            skillOverrides = skillOverrides,
            history = listOf(
                HistoryEntry(
                    id = nextId("h"),
                    turnNumber = 1,
                    category = "INICIO",
                    actorName = "Mesa",
                    message = "Partida iniciada con ${dealtPlayers.size} jugadores. Se repartieron ${dealtPlayers.size * DeckFactory.CARDS_PER_PLAYER} cartas (${DeckFactory.CARDS_PER_PLAYER} por jugador · ${deck.size} en mazo). Carta inicial: ${firstDiscard.shortLabel()}. Dirección: ${direction.label}."
                )
            )
        )
        check(DeckFactory.verifyInventory(initialState).isValid) {
            "Fallo de integridad al repartir las 112 cartas."
        }
        return initialState
    }

    // ---------------- RULE QUERIES ----------------

    private fun customDuration(state: EnCasaGameState, skillId: SkillId, defaultTurns: Int): Int {
        val ov = state.skillOverrides[skillId.slotNumber]?.customDurationTurns
        return if (ov != null && ov > 0) ov else defaultTurns
    }

    private fun overrideFor(state: EnCasaGameState, skillId: SkillId): SkillOverride? =
        state.skillOverrides[skillId.slotNumber]

    private fun customInt(
        state: EnCasaGameState,
        skillId: SkillId,
        defaultValue: Int,
        min: Int,
        max: Int,
        selector: (SkillOverride) -> Int?
    ): Int = overrideFor(state, skillId)?.let(selector)?.coerceIn(min, max) ?: defaultValue

    private fun customBool(
        state: EnCasaGameState,
        skillId: SkillId,
        defaultValue: Boolean,
        selector: (SkillOverride) -> Boolean?
    ): Boolean = overrideFor(state, skillId)?.let(selector) ?: defaultValue

    fun bannedColorEffect(state: EnCasaGameState): ActiveEffect? =
        state.activeEffects.firstOrNull { it.type == ActiveEffectType.COLOR_PROHIBIDO && it.remainingTurns > 0 }

    fun bannedColor(state: EnCasaGameState): CardColor? =
        bannedColorEffect(state)?.colorParam

    /**
     * Color prohibido aplicable a un jugador específico:
     * el jugador que lanzó Color Prohibido (sourcePlayerId) puede romper su propia regla
     * y jugar o encadenar cartas de ese color.
     */
    fun bannedColorForPlayer(state: EnCasaGameState, playerId: String?): CardColor? {
        val eff = bannedColorEffect(state) ?: return null
        if (playerId != null && eff.sourcePlayerId == playerId) return null
        return eff.colorParam
    }

    fun isDaltonismoActive(state: EnCasaGameState): Boolean =
        state.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL && it.remainingTurns > 0 }

    fun hasDome(state: EnCasaGameState, playerId: String): Boolean =
        state.activeEffects.any {
            it.type == ActiveEffectType.DOMO_IMPENETRABLE && it.targetPlayerId == playerId && it.remainingTurns > 0
        }

    fun malaFortunaTargetId(state: EnCasaGameState): String? =
        state.activeEffects.firstOrNull {
            it.type == ActiveEffectType.MALA_FORTUNA && it.remainingTurns > 0
        }?.targetPlayerId

    fun isFrozenByBajoCero(state: EnCasaGameState, playerId: String): Boolean =
        state.activeEffects.any {
            it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == playerId && it.remainingTurns > 0
        }

    fun hasBeggarCurse(state: EnCasaGameState, playerId: String): Boolean =
        state.activeEffects.any {
            it.type == ActiveEffectType.MALDICION_DEL_MENDIGO && it.targetPlayerId == playerId && it.remainingTurns > 0
        }

    fun activeEpidemiaEffect(state: EnCasaGameState): ActiveEffect? =
        state.activeEffects.firstOrNull { it.type == ActiveEffectType.EPIDEMIA && it.remainingTurns > 0 }

    /**
     * Calcula el orden real de propagación de Epidemia siguiendo la dirección de turno
     * a partir del asiento inmediatamente posterior al objetivo primario.
     * Excluye siempre al lanzador, al portador inmune y al objetivo primario.
     */
    fun orderedEpidemiaVictims(
        state: EnCasaGameState,
        primaryVictimId: String,
        casterId: String,
        ownerId: String
    ): List<Player> {
        val n = state.players.size
        if (n < 3) return emptyList()
        val startIdx = state.players.indexOfFirst { it.id == primaryVictimId }
            .takeIf { it >= 0 } ?: state.currentPlayerIndex
        val ordered = mutableListOf<Player>()
        var cursor = nextIndex(startIdx, state.direction, n)
        repeat(n - 1) {
            val candidate = state.players[cursor]
            if (candidate.id != primaryVictimId && candidate.id != casterId && candidate.id != ownerId) {
                ordered += candidate
            }
            cursor = nextIndex(cursor, state.direction, n)
        }
        return ordered
    }

    /**
     * Ordena un conjunto de destinatarios siguiendo estrictamente el orden y dirección reales de la mesa.
     * - Si se indica `startAtPlayerId`, ese jugador va primero (si pertenece a `targetIds`).
     * - Si se indica `startAfterPlayerId`, el recorrido comienza en el asiento inmediatamente posterior.
     * - Nunca altera duplicados ni incluye IDs ajenos a `targetIds`.
     */
    fun orderPlayerIdsByTurn(
        state: EnCasaGameState,
        targetIds: Collection<String>,
        startAfterPlayerId: String? = null,
        startAtPlayerId: String? = null,
        direction: TurnDirection = state.direction
    ): List<String> {
        if (targetIds.isEmpty() || state.players.isEmpty()) return emptyList()
        val targetSet = targetIds.toSet()
        val n = state.players.size
        val startIdx = when {
            startAtPlayerId != null -> state.players.indexOfFirst { it.id == startAtPlayerId }.takeIf { it >= 0 }
            startAfterPlayerId != null -> state.players.indexOfFirst { it.id == startAfterPlayerId }
                .takeIf { it >= 0 }
                ?.let { nextIndex(it, direction, n) }
            else -> nextIndex(state.currentPlayerIndex, direction, n)
        } ?: state.currentPlayerIndex.coerceIn(0, n - 1)
        val result = mutableListOf<String>()
        var cursor = startIdx
        repeat(n) {
            val pid = state.players[cursor].id
            if (pid in targetSet && pid !in result) result += pid
            cursor = nextIndex(cursor, direction, n)
        }
        return result
    }

    private fun buildEpidemiaStepIds(
        primaryVictimId: String,
        orderedVictimIds: List<String>,
        casterId: String,
        ownerId: String
    ): List<String> = buildList {
        if (primaryVictimId.isNotBlank() && primaryVictimId != casterId && primaryVictimId != ownerId) {
            add(primaryVictimId)
        }
        orderedVictimIds.forEach { vid ->
            if (vid.isNotBlank() && vid != casterId && vid != ownerId && vid !in this) {
                add(vid)
            }
        }
    }

    fun canPlayCard(
        state: EnCasaGameState,
        card: ArcanaCard,
        topCard: ArcanaCard? = state.topDiscard,
        colorOverride: CardColor = state.activeColor,
        playerId: String? = state.currentPlayer?.id
    ): Boolean {
        if (state.phase == GamePhase.FINISHED || state.phase == GamePhase.PROCEDURE_PAUSED) return false
        if (state.isCardLocked(card.id)) return false
        val banned = bannedColorForPlayer(state, playerId)
        if (banned != null && card.color == banned) return false

        // Daltonismo Global allows ignoring color completely
        if (isDaltonismoActive(state)) return true

        // Black color-change card or uncolored special can be played on anything
        if (card.kind == CardKind.SPECIAL && (card.color == null || card.color == CardColor.NEGRO || card.hasColorChange)) {
            return true
        }
        // Any +2 (special) card shares the same symbol and can be played on top of any other +2 card
        if (card.showsPlusTwoSymbol && topCard?.showsPlusTwoSymbol == true) {
            return true
        }
        // Colored cards match active color
        if (card.color == colorOverride) return true
        // Numeric matches number
        if (card.kind == CardKind.NUMERIC && topCard?.kind == CardKind.NUMERIC && card.number == topCard.number) {
            return true
        }
        // Action matches same action kind
        if ((card.kind == CardKind.SKIP || card.kind == CardKind.REVERSE) && card.kind == topCard?.kind) {
            return true
        }
        return false
    }

    fun canChainCards(state: EnCasaGameState, player: Player, selectedCards: List<ArcanaCard>): Pair<Boolean, String?> {
        if (selectedCards.isEmpty()) return false to "Selecciona al menos una carta."
        if (selectedCards.any { state.isCardLocked(it.id) }) {
            return false to "No puedes usar cartas bloqueadas por Cadenas Perpetuas."
        }
        if (selectedCards.size == 1) {
            return if (canPlayCard(state, selectedCards.first(), playerId = player.id)) true to null
            else false to "Carta no válida sobre ${state.activeColor.label} / ${state.topDiscard?.displayTitle()}."
        }
        // Multiple cards: ONLY consecutive numeric cards WITH THE EXACT SAME NUMBER!
        // Never allow chaining solely because cards share a color.
        if (selectedCards.any { it.kind != CardKind.NUMERIC }) {
            return false to "Solo se pueden encadenar cartas numéricas del mismo número."
        }
        val firstNumber = selectedCards.first().number
        if (firstNumber == null || selectedCards.any { it.number != firstNumber }) {
            return false to "Solo se permiten varias cartas numéricas si comparten el mismo número."
        }
        // Last card rule: cannot win by throwing multiple cards at once
        if (selectedCards.size >= player.hand.size) {
            return false to "Tu última carta debe jugarse individualmente."
        }
        // Every card in the chain must respect Color Prohibido (except the caster who imposed it!)
        val banned = bannedColorForPlayer(state, player.id)
        if (banned != null && selectedCards.any { it.color == banned }) {
            return false to "No puedes jugar cartas de color prohibido (${banned.label})."
        }
        // Order-independent validation: at least ONE card in the equal-number set must be legally playable on the table
        if (selectedCards.none { canPlayCard(state, it, playerId = player.id) }) {
            return false to "Ninguna de las cartas seleccionadas es válida sobre ${state.activeColor.label} / ${state.topDiscard?.displayTitle()}."
        }
        return true to null
    }

    fun hasAnyLegalPlay(state: EnCasaGameState, player: Player): Boolean =
        player.hand.any { canPlayCard(state, it, playerId = player.id) }

    // ---------------- DECK & DRAW WITH CONSERVATION ----------------

    /**
     * Cierra la partida de inmediato cuando el mazo central llega a 0 cartas.
     * NO se baraja el descarte. Suma las cartas numéricas en mano; la menor suma gana.
     */
    fun finishMatchByEmptyDeck(state: EnCasaGameState): EnCasaGameState {
        if (state.phase == GamePhase.FINISHED) return state
        val rawSums = state.players.map { p ->
            val numericCards = p.hand.filter { it.kind == CardKind.NUMERIC }
            Triple(p, numericCards.sumOf { it.number ?: 0 }, numericCards.size)
        }
        val minSum = rawSums.minOfOrNull { it.second } ?: 0
        val summaries = rawSums
            .sortedWith(compareBy({ it.second }, { it.first.hand.size }))
            .map { (p, sum, numCount) ->
                PlayerScoreSummary(
                    playerId = p.id,
                    playerName = p.name,
                    numericSum = sum,
                    numericCount = numCount,
                    totalCards = p.hand.size,
                    isWinner = sum == minSum
                )
            }
        val winners = summaries.filter { it.isWinner }
        val winnerLabel = winners.joinToString(", ") { it.playerName }
        val reason = if (winners.size == 1) {
            "Mazo central agotado. ${winners.first().playerName} gana con la menor suma numérica ($minSum)."
        } else {
            "Mazo central agotado. Empate con la menor suma numérica ($minSum): $winnerLabel."
        }
        return state.copy(
            phase = GamePhase.FINISHED,
            winnerId = winners.firstOrNull()?.playerId,
            finishReason = reason,
            finalScores = summaries,
            pendingProcedure = null,
            lastEffectBanner = reason,
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "FIN POR MAZO",
                actorName = winnerLabel.ifBlank { "Mesa" },
                message = reason
            )
        )
    }

    /**
     * Reconstruye el mazo central usando el descarte (conservando la carta superior y todas las manos intactas).
     * Reciclaje ilimitado: se repite cada vez que el mazo central se queda sin cartas suficientes.
     * Retorna el nuevo estado y true si se recicló efectivamente.
     */
    fun recycleDiscardIntoDrawPile(state: EnCasaGameState, random: Random = Random.Default): Pair<EnCasaGameState, Boolean> {
        if (state.discardPile.size <= 1) return state to false
        val topCard = state.discardPile.last()
        val recyclable = state.discardPile.dropLast(1).shuffled(random)
        val nextCount = state.deckRecycleCount + 1
        val msg = "Mazo reciclado (#$nextCount): ${recyclable.size} cartas vuelven al mazo. Se conserva ${topCard.shortLabel()}."
        val updated = state.copy(
            drawPile = state.drawPile + recyclable,
            discardPile = listOf(topCard),
            deckRecycleCount = nextCount,
            lastEffectBanner = msg,
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "RECICLAJE",
                actorName = "Mesa",
                message = msg
            )
        )
        return updated to true
    }

    /**
     * Aplica un robo a un jugador respetando:
     * 1. Redirección real de Mala Fortuna para castigos +2 (cuando no ha sido ya redirigido).
     * 2. Propagación de Epidemia para castigos +2 (el portador es inmune, sin bucles ni doble castigo).
     * 3. Protección del Domo (si es castigo/ataque/negativo).
     * 4. Vínculo de Sangre (unidireccional: si el que roba es el activador, el vinculado roba igual).
     * 5. Reciclaje del descarte hasta 2 veces; si tras el 2.º reciclaje el mazo vuelve a 0, finaliza por menor suma numérica.
     */
    fun drawCardsForPlayer(
        state: EnCasaGameState,
        playerId: String,
        count: Int,
        category: EffectCategory,
        reason: String,
        triggerBloodBond: Boolean = true,
        random: Random = Random.Default,
        redirectApplied: Boolean = false,
        finishOnEmptyDeck: Boolean = true,
        epidemiaPropagated: Boolean = false
    ): EnCasaGameState {
        if (count <= 0 || state.phase == GamePhase.FINISHED) return state

        // Real Mala Fortuna redirection strictly for +2 penalty draws (never other skills' 2-card draws, and never bounces onto caster!)
        val isPlusTwoPenalty = count == 2 && reason.contains("+2")
        val casterId = state.currentPlayer?.id
        val mfTargetId = if (!redirectApplied && isPlusTwoPenalty) malaFortunaTargetId(state) else null
        if (mfTargetId != null && mfTargetId != playerId && !(reason.startsWith("+2") && mfTargetId == casterId)) {
            val mfName = state.players.find { it.id == mfTargetId }?.name ?: "Jugador"
            val origName = state.players.find { it.id == playerId }?.name ?: "Jugador"
            val redirectedState = state.copy(
                lastEffectBanner = "Mala Fortuna desvió el castigo +2 de $origName hacia $mfName.",
                history = appendHistoryBounded(
                    state.history,
                    HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "MALA FORTUNA",
                        actorName = mfName,
                        message = "Por Mala Fortuna, $mfName absorbió el castigo +2 destinado a $origName ($reason)."
                    )
                )
            )
            return drawCardsForPlayer(
                state = redirectedState,
                playerId = mfTargetId,
                count = count,
                category = EffectCategory.CASTIGO,
                reason = "Mala Fortuna ($reason)",
                triggerBloodBond = triggerBloodBond,
                random = random,
                redirectApplied = true,
                finishOnEmptyDeck = finishOnEmptyDeck,
                epidemiaPropagated = epidemiaPropagated
            )
        }

        if (category.isBlockedByDome() && hasDome(state, playerId)) {
            val targetName = state.players.find { it.id == playerId }?.name ?: "Jugador"
            var blockedState = state.copy(
                playerStats = PlayerTraitEngine.bumpStat(state, playerId) { it.copy(penaltiesBlocked = it.penaltiesBlocked + 1) },
                lastEffectBanner = "Domo Impenetrable protegió a $targetName y bloqueó un robo de $count carta(s).",
                history = appendHistoryBounded(
                    state.history,
                    HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "DOMO",
                        actorName = targetName,
                        message = "Domo Impenetrable bloqueó el robo de $count carta(s) ($reason).",
                        targetNames = listOf(targetName),
                        result = "Bloqueado",
                        consequence = "Evitó robar $count carta(s)",
                        eventKind = HistoryEventKind.SKILL_ACTIVATED
                    )
                )
            )
            // If this blocked +2 triggered Epidemia, rebound off the primary Domo and still propagate to the rest in table order.
            val ep = if (!epidemiaPropagated && isPlusTwoPenalty) activeEpidemiaEffect(blockedState) else null
            if (ep != null && casterId != null && casterId != ep.sourcePlayerId) {
                val others = orderedEpidemiaVictims(blockedState, playerId, casterId, ep.sourcePlayerId)
                if (others.isNotEmpty()) {
                    val ownerName = blockedState.players.find { it.id == ep.sourcePlayerId }?.name ?: "Portador"
                    val casterName = blockedState.players.find { it.id == casterId }?.name ?: "Jugador"
                    val otherBlockedIds = others.filter { hasDome(blockedState, it.id) }.map { it.id }
                    val allBlockedIds = (listOf(playerId) + otherBlockedIds).distinct()
                    val hitPlayers = others.filterNot { it.id in allBlockedIds }
                    val names = others.joinToString(", ") { it.name }
                    val otherIds = others.map { it.id }
                    val chainEvent = EpidemiaChainEvent(
                        id = blockedState.lastActionEventId * 100L + blockedState.history.size + 1L,
                        ownerId = ep.sourcePlayerId,
                        ownerName = ownerName,
                        casterId = casterId,
                        casterName = casterName,
                        kind = "+2",
                        primaryVictimId = playerId,
                        orderedVictimIds = otherIds,
                        blockedVictimIds = allBlockedIds,
                        orderedStepIds = buildEpidemiaStepIds(playerId, otherIds, casterId, ep.sourcePlayerId)
                    )
                    blockedState = blockedState.copy(
                        lastEpidemiaChain = chainEvent,
                        lastEffectBanner = "Domo bloqueó +2 en $targetName y Epidemia propagó el rebote hacia $names ($ownerName inmune).",
                        history = appendHistoryBounded(
                            blockedState.history,
                            HistoryEntry(
                                id = nextId("h"),
                                turnNumber = blockedState.turnNumber,
                                category = "EPIDEMIA",
                                actorName = ownerName,
                                message = "Epidemia rebotó en Domo de $targetName y propagó +2 hacia $names ($ownerName inmune).",
                                targetNames = others.map { it.name },
                                result = if (hitPlayers.isNotEmpty()) "${hitPlayers.size} impactado(s)" else "Bloqueado por Domo",
                                consequence = "$ownerName inmune",
                                eventKind = HistoryEventKind.PENALTY
                            )
                        )
                    )
                    for (other in others) {
                        if (blockedState.phase == GamePhase.FINISHED) break
                        blockedState = drawCardsForPlayer(
                            state = blockedState,
                            playerId = other.id,
                            count = 2,
                            category = EffectCategory.CASTIGO,
                            reason = "Epidemia (+2 propagado)",
                            triggerBloodBond = false,
                            random = random,
                            redirectApplied = true,
                            finishOnEmptyDeck = finishOnEmptyDeck,
                            epidemiaPropagated = true
                        )
                    }
                }
            }
            return blockedState
        }

        // Unlimited recycling: whenever drawPile cannot satisfy `count`, recycle discardPile (keeping top card)
        var workingState = state
        if (workingState.drawPile.size < count && workingState.discardPile.size > 1) {
            val (recycled, didRecycle) = recycleDiscardIntoDrawPile(workingState, random)
            if (didRecycle) workingState = recycled
        }
        if (workingState.drawPile.isEmpty()) {
            return if (finishOnEmptyDeck) finishMatchByEmptyDeck(workingState) else workingState
        }

        val actualCount = minOf(count, workingState.drawPile.size)
        val drawn = workingState.drawPile.take(actualCount)
        val remainingPile = workingState.drawPile.drop(actualCount)
        val playerIdx = workingState.players.indexOfFirst { it.id == playerId }
        if (playerIdx < 0) return workingState

        val updatedPlayers = workingState.players.toMutableList()
        updatedPlayers[playerIdx] = updatedPlayers[playerIdx].copy(
            hand = updatedPlayers[playerIdx].hand + drawn
        )
        val deliveryOrder = DrawDeliveryOrder(
            sequenceId = ++drawDeliverySeq,
            actionEventId = workingState.lastActionEventId,
            playerId = updatedPlayers[playerIdx].id,
            playerName = updatedPlayers[playerIdx].name,
            cardIds = drawn.map { it.id },
            count = actualCount,
            reason = reason,
            isPenalty = category == EffectCategory.CASTIGO || category == EffectCategory.NEGATIVO
        )
        var working = workingState.copy(
            players = updatedPlayers,
            drawPile = remainingPile,
            lastDrawDeliveries = (workingState.lastDrawDeliveries + deliveryOrder).takeLast(MAX_DRAW_DELIVERIES),
            history = appendHistoryBounded(
                workingState.history,
                HistoryEntry(
                    id = nextId("h"),
                    turnNumber = workingState.turnNumber,
                    category = if (category == EffectCategory.CASTIGO) "CASTIGO" else "ROBO",
                    actorName = updatedPlayers[playerIdx].name,
                    message = "${updatedPlayers[playerIdx].name} robó $actualCount carta(s) por: $reason.",
                    targetNames = listOf(updatedPlayers[playerIdx].name),
                    result = "+$actualCount carta(s)",
                    consequence = reason,
                    eventKind = if (category == EffectCategory.CASTIGO) HistoryEventKind.PENALTY else HistoryEventKind.DRAW
                )
            )
        )
        working = working.copy(
            playerStats = PlayerTraitEngine.bumpStat(working, playerId) { st ->
                st.copy(
                    cardsDrawn = st.cardsDrawn + actualCount,
                    penaltiesReceived = st.penaltiesReceived + (if (category == EffectCategory.CASTIGO) 1 else 0),
                    maxHandSize = maxOf(st.maxHandSize, updatedPlayers[playerIdx].hand.size)
                )
            }
        )

        // If the deck hit 0 after drawing: recycle if recycles remain, otherwise finish match!
        if (remainingPile.isEmpty()) {
            val (recycled, didRecycle) = recycleDiscardIntoDrawPile(working, random)
            working = if (didRecycle) {
                recycled
            } else if (finishOnEmptyDeck) {
                return finishMatchByEmptyDeck(working)
            } else {
                working
            }
        }

        // Epidemia propagation for +2 penalties triggered by non-owner (owner is immune, guard stops recursion)
        val epidemia = if (!epidemiaPropagated && isPlusTwoPenalty) activeEpidemiaEffect(working) else null
        if (epidemia != null) {
            val casterId = working.currentPlayer?.id
            val casterName = working.currentPlayer?.name ?: "Jugador"
            if (casterId != null && casterId != epidemia.sourcePlayerId) {
                val others = orderedEpidemiaVictims(working, playerId, casterId, epidemia.sourcePlayerId)
                if (others.isNotEmpty()) {
                    val ownerName = working.players.find { it.id == epidemia.sourcePlayerId }?.name ?: "Portador"
                    val blockedIds = others.filter { hasDome(working, it.id) }.map { it.id }
                    val hitPlayers = others.filterNot { it.id in blockedIds }
                    val names = others.joinToString(", ") { it.name }
                    val otherIds = others.map { it.id }
                    val chainEvent = EpidemiaChainEvent(
                        id = working.lastActionEventId * 100L + working.history.size + 1L,
                        ownerId = epidemia.sourcePlayerId,
                        ownerName = ownerName,
                        casterId = casterId,
                        casterName = casterName,
                        kind = "+2",
                        primaryVictimId = playerId,
                        orderedVictimIds = otherIds,
                        blockedVictimIds = blockedIds,
                        orderedStepIds = buildEpidemiaStepIds(playerId, otherIds, casterId, epidemia.sourcePlayerId)
                    )
                    working = working.copy(
                        lastEpidemiaChain = chainEvent,
                        lastEffectBanner = "Epidemia propagó el castigo +2 hacia $names ($ownerName es inmune).",
                        history = appendHistoryBounded(
                            working.history,
                            HistoryEntry(
                                id = nextId("h"),
                                turnNumber = working.turnNumber,
                                category = "EPIDEMIA",
                                actorName = ownerName,
                                message = "Epidemia propagó +2 en cadena hacia $names ($ownerName inmune).",
                                targetNames = others.map { it.name },
                                result = if (hitPlayers.isNotEmpty()) "${hitPlayers.size} impactado(s)" else "Bloqueado por Domo",
                                consequence = "$ownerName inmune",
                                eventKind = HistoryEventKind.PENALTY
                            )
                        )
                    )
                    for (other in others) {
                        if (working.phase == GamePhase.FINISHED) break
                        working = drawCardsForPlayer(
                            state = working,
                            playerId = other.id,
                            count = 2,
                            category = EffectCategory.CASTIGO,
                            reason = "Epidemia (+2 propagado)",
                            triggerBloodBond = false,
                            random = random,
                            redirectApplied = true,
                            finishOnEmptyDeck = finishOnEmptyDeck,
                            epidemiaPropagated = true
                        )
                    }
                }
            }
        }

        // Blood Bond check: one-way by default (activator -> linked), or bidirectional if allowReverseEffect is enabled!
        if (triggerBloodBond && working.phase != GamePhase.FINISHED) {
            val allowReverse = customBool(working, SkillId.VINCULO_DE_SANGRE, false) { it.allowReverseEffect }
            val bonds = working.activeEffects.filter {
                it.type == ActiveEffectType.VINCULO_DE_SANGRE &&
                    it.remainingTurns > 0 &&
                    it.targetPlayerId != null &&
                    (it.sourcePlayerId == playerId || (allowReverse && it.targetPlayerId == playerId))
            }
            for (bond in bonds) {
                if (working.phase == GamePhase.FINISHED) break
                val linkedId = if (bond.sourcePlayerId == playerId) {
                    bond.targetPlayerId
                } else {
                    bond.sourcePlayerId
                } ?: continue
                if (linkedId == playerId) continue
                working = drawCardsForPlayer(
                    state = working,
                    playerId = linkedId,
                    count = actualCount,
                    category = EffectCategory.NEGATIVO,
                    reason = if (bond.sourcePlayerId == playerId) "Vínculo de Sangre" else "Vínculo de Sangre (inverso)",
                    triggerBloodBond = false,
                    random = random,
                    redirectApplied = true,
                    finishOnEmptyDeck = finishOnEmptyDeck,
                    epidemiaPropagated = true
                )
            }
        }
        return working
    }

    /**
     * Comprueba los donantes elegibles para Maldición del Mendigo:
     * cada donante debe conservar SIEMPRE al menos 1 carta (no puede quedar en 0) y tener al menos 1 carta desbloqueada.
     */
    fun beggarEligibleDonors(state: EnCasaGameState, beggarId: String): List<Player> =
        state.players.filter { p ->
            p.id != beggarId &&
                p.hand.size > 1 &&
                p.hand.any { !state.isCardLocked(it.id) }
        }

    /** Máximo de cartas que pueden robarse a un donante concreto respetando que conserve >= 1 carta y el cupo de 4 robos del turno. */
    fun maxBeggarStealFromDonor(state: EnCasaGameState, donor: Player): Int {
        val remainingTurn = (DeckFactory.MAX_NORMAL_DRAW - state.drawsThisTurn).coerceAtLeast(0)
        val donorKeepOneCap = (donor.hand.size - 1).coerceAtLeast(0)
        val unlockedCount = donor.hand.count { !state.isCardLocked(it.id) }
        return minOf(remainingTurn, donorKeepOneCap, unlockedCount)
    }

    /**
     * Verdadero cuando todos los rivales restantes tienen 1 carta o menos (o no hay donantes con >1 carta desbloqueada)
     * y el mendigo aún no alcanza el máximo de 4 robos en este turno.
     */
    fun canBeggarDrawFromDeck(state: EnCasaGameState, beggarId: String): Boolean {
        if (state.players.none { it.id == beggarId }) return false
        if (state.drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW) return false
        val others = state.players.filter { it.id != beggarId }
        val allOthersSingleOrEmpty = others.isNotEmpty() && others.all { it.hand.size <= 1 }
        return allOthersSingleOrEmpty || beggarEligibleDonors(state, beggarId).isEmpty()
    }

    /**
     * Verdadero si el jugador bajo Maldición del Mendigo todavía puede robar al menos 1 carta (de un donante o del mazo).
     */
    fun beggarCanStillAct(state: EnCasaGameState, beggarId: String): Boolean {
        if (state.drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW) return false
        if (beggarEligibleDonors(state, beggarId).isNotEmpty()) return true
        return canBeggarDrawFromDeck(state, beggarId) && (state.drawPile.isNotEmpty() || state.discardPile.size > 1)
    }

    /**
     * Robo directo desde el mazo bajo Maldición del Mendigo (solo cuando todos los demás tienen <=1 carta o no hay donantes elegibles),
     * respetando el límite de 4 robos por turno (sin limitar por tamaño total de la mano).
     */
    fun beggarDrawFromDeck(state: EnCasaGameState, amount: Int = 1): EnCasaGameState {
        val player = state.currentPlayer ?: return state
        if (state.phase != GamePhase.PLAYING) return state
        if (!hasBeggarCurse(state, player.id)) return normalDraw(state, amount)
        val remainingTurnDraws = (DeckFactory.MAX_NORMAL_DRAW - state.drawsThisTurn).coerceAtLeast(0)
        if (remainingTurnDraws <= 0) {
            return state.copy(
                beggarTransferPending = false,
                drawsThisTurn = DeckFactory.MAX_NORMAL_DRAW,
                hasDrawnThisTurn = true,
                lastEffectBanner = "${player.name} alcanzó el máximo de 4 robos en este turno."
            )
        }
        if (!canBeggarDrawFromDeck(state, player.id)) {
            return state.copy(
                beggarTransferPending = true,
                lastEffectBanner = "${player.name} tiene Maldición del Mendigo: debe robar cartas de otros jugadores."
            )
        }
        val toDraw = minOf(amount.coerceAtLeast(1), remainingTurnDraws)
        val after = drawCardsForPlayer(
            state = state,
            playerId = player.id,
            count = toDraw,
            category = EffectCategory.NEUTRAL,
            reason = "Robo Mendigo (${state.drawsThisTurn + toDraw}/4)"
        )
        if (after.phase == GamePhase.FINISHED) return after
        val nextDraws = (state.drawsThisTurn + toDraw).coerceAtMost(DeckFactory.MAX_NORMAL_DRAW)
        return after.copy(
            beggarTransferPending = false,
            drawsThisTurn = nextDraws,
            hasDrawnThisTurn = true,
            lastEffectBanner = "${player.name} robó $toDraw carta(s) del mazo ($nextDraws/4)."
        )
    }

    /**
     * Acción normal de robar del mazo (límite máximo de 4 por turno).
     */
    fun normalDraw(state: EnCasaGameState, amount: Int = 1): EnCasaGameState {
        val player = state.currentPlayer ?: return state
        if (state.phase != GamePhase.PLAYING) return state
        val remainingAllowed = DeckFactory.MAX_NORMAL_DRAW - state.drawsThisTurn
        if (remainingAllowed <= 0) {
            return state.copy(lastEffectBanner = "Límite de robo normal alcanzado (4 cartas por turno).")
        }
        if (hasBeggarCurse(state, player.id)) {
            if (canBeggarDrawFromDeck(state, player.id)) {
                return beggarDrawFromDeck(state, amount)
            }
            return state.copy(
                beggarTransferPending = true,
                lastEffectBanner = "${player.name} tiene Maldición del Mendigo: elige a un jugador para robar (${state.drawsThisTurn}/4)."
            )
        }
        val toDraw = minOf(amount, remainingAllowed)
        val after = drawCardsForPlayer(
            state = state,
            playerId = player.id,
            count = toDraw,
            category = EffectCategory.NEUTRAL,
            reason = "Robo normal (${state.drawsThisTurn + toDraw}/4)"
        )
        if (after.phase == GamePhase.FINISHED) return after
        return after.copy(
            drawsThisTurn = state.drawsThisTurn + toDraw,
            hasDrawnThisTurn = true
        )
    }

    /**
     * Transferencia múltiple de cartas boca abajo de un donante hacia el jugador bajo Maldición del Mendigo.
     * - Nunca deja al donante con menos de 1 carta.
     * - Nunca permite robar cartas bloqueadas.
     * - Permite repartir los 4 robos del turno entre distintos jugadores (p. ej., 1 de A, luego 2 de B, luego 1 de C).
     * - Cierra la bandera pendiente para reproducir la animación de vuelo y volver a la mesa.
     */
    fun beggarReceiveCards(state: EnCasaGameState, donorPlayerId: String, cardIds: List<String>): EnCasaGameState {
        val beggar = state.currentPlayer ?: return state
        if (state.phase != GamePhase.PLAYING) return state
        val donorIdx = state.players.indexOfFirst { it.id == donorPlayerId }
        val beggarIdx = state.players.indexOfFirst { it.id == beggar.id }
        if (donorIdx < 0 || beggarIdx < 0 || donorIdx == beggarIdx) return state
        val remainingTurn = (DeckFactory.MAX_NORMAL_DRAW - state.drawsThisTurn).coerceAtLeast(0)
        if (remainingTurn <= 0) {
            return state.copy(
                beggarTransferPending = false,
                drawsThisTurn = DeckFactory.MAX_NORMAL_DRAW,
                hasDrawnThisTurn = true,
                lastEffectBanner = "${beggar.name} ya alcanzó el máximo de 4 robos en este turno."
            )
        }
        val donor = state.players[donorIdx]
        val maxFromDonor = maxBeggarStealFromDonor(state, donor)
        if (maxFromDonor <= 0) return state
        val requestedDistinct = cardIds.distinct()
        val stolenCards = requestedDistinct
            .mapNotNull { cid -> donor.hand.firstOrNull { it.id == cid && !state.isCardLocked(it.id) } }
            .take(maxFromDonor)
        if (stolenCards.isEmpty()) return state

        val stolenIds = stolenCards.map { it.id }.toSet()
        val updated = state.players.toMutableList()
        updated[donorIdx] = donor.copy(hand = donor.hand.filterNot { it.id in stolenIds })
        updated[beggarIdx] = beggar.copy(hand = beggar.hand + stolenCards)
        val donorAfter = updated[donorIdx]
        val nextDraws = (state.drawsThisTurn + stolenCards.size).coerceAtMost(DeckFactory.MAX_NORMAL_DRAW)
        return state.copy(
            players = updated,
            beggarTransferPending = false,
            drawsThisTurn = nextDraws,
            hasDrawnThisTurn = true,
            lastEffectBanner = "${beggar.name} robó ${stolenCards.size} carta(s) a ${donorAfter.name} por Maldición del Mendigo ($nextDraws/4).",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "MENDIGO",
                actorName = beggar.name,
                message = "${beggar.name} robó ${stolenCards.size} carta(s) a ${donorAfter.name} ($nextDraws/4). A ${donorAfter.name} le quedan ${donorAfter.hand.size}."
            )
        )
    }

    /**
     * Transferencia de 1 carta de un donante hacia el mendigo (delegando a [beggarReceiveCards] para compatibilidad Online).
     */
    fun beggarReceiveCard(state: EnCasaGameState, donorPlayerId: String, cardId: String): EnCasaGameState =
        beggarReceiveCards(state, donorPlayerId, listOf(cardId))

    // ---------------- PLAY CARDS ----------------

    fun playCards(state: EnCasaGameState, cardIds: List<String>, random: Random = Random.Default): EnCasaGameState {
        val player = state.currentPlayer ?: return state
        if (state.phase != GamePhase.PLAYING) return state
        if (cardIds.isEmpty() || cardIds.distinct().size != cardIds.size) return state
        val selectedCards = cardIds.mapNotNull { id -> player.hand.firstOrNull { it.id == id } }
        if (selectedCards.size != cardIds.size) return state

        val (valid, error) = canChainCards(state, player, selectedCards)
        if (!valid) {
            return state.copy(lastEffectBanner = error)
        }

        val playerIdx = state.currentPlayerIndex
        val updatedPlayers = state.players.toMutableList()
        val remainingHand = player.hand.filterNot { it.id in cardIds }
        updatedPlayers[playerIdx] = player.copy(hand = remainingHand)

        // Atomic order normalization: when chaining equal numbers, place a legally playable card first
        val orderedCards = if (selectedCards.size > 1 && !canPlayCard(state, selectedCards.first(), playerId = player.id)) {
            val starterIdx = selectedCards.indexOfFirst { canPlayCard(state, it, playerId = player.id) }
            if (starterIdx > 0) {
                buildList {
                    add(selectedCards[starterIdx])
                    selectedCards.forEachIndexed { idx, card -> if (idx != starterIdx) add(card) }
                }
            } else selectedCards
        } else selectedCards

        val lastCard = orderedCards.last()
        val newColor = lastCard.color?.takeIf { it != CardColor.NEGRO } ?: state.activeColor
        var working = state.copy(
            players = updatedPlayers,
            discardPile = state.discardPile + orderedCards,
            activeColor = newColor,
            hasPlayedCardThisTurn = true,
            lastActionEventId = state.lastActionEventId + 1,
            procedureRevealedForId = null,
            playerStats = PlayerTraitEngine.bumpStat(state, player.id) { st ->
                st.copy(
                    cardsPlayed = st.cardsPlayed + orderedCards.size,
                    skillsActivated = st.skillsActivated + (if (lastCard.kind == CardKind.SPECIAL) 1 else 0),
                    risksTaken = st.risksTaken + (
                        if (lastCard.skillSlotNumber in setOf(
                                SkillId.RULETA_RUSA.slotNumber,
                                SkillId.LA_ULTIMA_MENTIRA.slotNumber,
                                SkillId.GOLPE_EN_CADENA.slotNumber,
                                SkillId.QUIEN_DA_MAS.slotNumber
                            )
                        ) 1 else 0
                    )
                )
            },
            history = appendHistoryBounded(
                state.history,
                HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = if (lastCard.kind == CardKind.SPECIAL) "HABILIDAD" else "JUGADA",
                    actorName = player.name,
                    message = "Jugó: ${orderedCards.joinToString(" → ") { it.shortLabel() }}.",
                    result = "${orderedCards.size} carta(s)",
                    eventKind = if (lastCard.kind == CardKind.SPECIAL) HistoryEventKind.SKILL_ACTIVATED else HistoryEventKind.CARD_PLAYED
                )
            )
        )

        // Regla oficial Color Prohibido: si quien lanzó la prohibición juega una carta de ese color,
        // se permite la jugada y la regla se rompe inmediatamente para toda la mesa.
        val selfBannedEff = working.activeEffects.firstOrNull {
            it.type == ActiveEffectType.COLOR_PROHIBIDO &&
                it.remainingTurns > 0 &&
                it.sourcePlayerId == player.id &&
                it.colorParam != null
        }
        val brokeOwnBan = selfBannedEff != null && orderedCards.any { it.color == selfBannedEff.colorParam }
        val brokenBanColor = if (brokeOwnBan) selfBannedEff!!.colorParam!! else null
        if (brokeOwnBan && brokenBanColor != null) {
            val brokenMsg = "${player.name} rompió su propio Color Prohibido (${brokenBanColor.label}). ¡La prohibición termina para todos!"
            working = working.copy(
                activeEffects = working.activeEffects.filterNot { it.id == selfBannedEff!!.id },
                lastEffectBanner = brokenMsg,
                recentlyExpired = working.recentlyExpired + ExpiredEffectEvent(
                    id = nextId("exp"),
                    label = "Color Prohibido (${brokenBanColor.label})",
                    targetName = player.name
                ),
                history = appendHistoryBounded(
                    working.history,
                    HistoryEntry(
                        id = nextId("h"),
                        turnNumber = working.turnNumber,
                        category = "REGLA ROTA",
                        actorName = player.name,
                        message = brokenMsg,
                        result = "Fin de prohibición",
                        eventKind = HistoryEventKind.EFFECT_ENDED
                    )
                )
            )
        }

        // Check action cards
        if (lastCard.kind == CardKind.REVERSE) {
            val newDir = working.direction.reversed()
            val banSuffix = if (brokenBanColor != null) " · Color Prohibido (${brokenBanColor.label}) roto" else ""
            working = working.copy(
                direction = newDir,
                lastEffectBanner = "Reversa · Dirección ahora: ${newDir.label}$banSuffix",
                history = working.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = working.turnNumber,
                    category = "DIRECCIÓN",
                    actorName = player.name,
                    message = "La dirección cambió a ${newDir.label}."
                )
            )
            // In 2-player game Reverse acts like skip
            if (working.players.size == 2) {
                val (afterSkip, immediateSkip) = applySkipWithMalaFortuna(working, player.id, random)
                val skipRevState = if (brokenBanColor != null && afterSkip.lastEffectBanner?.contains("roto", ignoreCase = true) != true) {
                    afterSkip.copy(lastEffectBanner = "${afterSkip.lastEffectBanner ?: "Reversa"}$banSuffix")
                } else afterSkip
                return checkVictoryOrAdvance(skipRevState, player.id, skipAlreadyApplied = immediateSkip)
            }
            return checkVictoryOrAdvance(working, player.id)
        }

        if (lastCard.kind == CardKind.SKIP) {
            val (afterSkip, immediateSkip) = applySkipWithMalaFortuna(working, player.id, random)
            val skipState = if (brokenBanColor != null) {
                afterSkip.copy(
                    lastEffectBanner = "${afterSkip.lastEffectBanner ?: "Pierde Turno"} · Color Prohibido (${brokenBanColor.label}) roto"
                )
            } else afterSkip
            return checkVictoryOrAdvance(skipState, player.id, skipAlreadyApplied = immediateSkip)
        }

        // Check special skill card (+2 applies to next player / Mala Fortuna target, never caster!)
        if (lastCard.kind == CardKind.SPECIAL && lastCard.skillSlotNumber != null) {
            if (lastCard.showsPlusTwoSymbol && working.players.size >= 2) {
                val nextTargetIdx = nextIndex(working.currentPlayerIndex, working.direction, working.players.size)
                val nextTarget = working.players[nextTargetIdx]
                if (nextTarget.id != player.id) {
                    working = drawCardsForPlayer(
                        state = working,
                        playerId = nextTarget.id,
                        count = 2,
                        category = EffectCategory.CASTIGO,
                        reason = "+2 (${lastCard.skillName ?: "Especial"})",
                        random = random
                    )
                    if (working.phase == GamePhase.FINISHED) return working
                }
            }
            // Regla oficial: NO se puede ganar usando el +2 negro con cambio de color como última carta.
            if (remainingHand.isEmpty() && lastCard.isBlackColorChangePlusTwo) {
                working = drawCardsForPlayer(
                    state = working,
                    playerId = player.id,
                    count = 1,
                    category = EffectCategory.NEUTRAL,
                    reason = "No se gana con +2 negro de cambio de color",
                    random = random
                ).let { afterPenalty ->
                    afterPenalty.copy(
                        lastEffectBanner = "${player.name} no puede ganar con el +2 negro de cambio de color: roba 1 carta.",
                        history = afterPenalty.history + HistoryEntry(
                            id = nextId("h"),
                            turnNumber = afterPenalty.turnNumber,
                            category = "REGLA +2 NEGRO",
                            actorName = player.name,
                            message = "No se permite ganar con el +2 negro de cambio de color como última carta; roba 1 carta y continúa el efecto."
                        )
                    )
                }
            } else if (remainingHand.isEmpty()) {
                // If the player just emptied their hand with any other final special card, win immediately!
                val immediateWin = checkVictoryOrAdvance(working, player.id, random = random)
                if (immediateWin.phase == GamePhase.FINISHED) return immediateWin
            }
            // Marca que tras concluir el efecto de cualquier carta negra +2 debe abrirse la rueda de color
            if (lastCard.isBlackColorChangePlusTwo) {
                working = working.copy(pendingColorWheelForActivatorId = player.id)
            }
            val skillId = SkillId.fromSlot(lastCard.skillSlotNumber)
            if (skillId != null) {
                return initiateSkillProcedure(working, player.id, skillId, random)
            }
        }

        return checkVictoryOrAdvance(working, player.id)
    }

    /**
     * Aplica Pierde Turno respetando Epidemia, Mala Fortuna y Domo Impenetrable.
     * Devuelve (nuevoEstado, aplicarSaltoInmediatoAlSiguiente).
     * Cuando Mala Fortuna está activa, registra el salto real en `pendingForcedSkips`.
     * Cuando Epidemia está activa y el lanzador no es su portador, propaga el salto a todos los demás (excepto lanzador y portador).
     */
    private fun applySkipWithMalaFortuna(
        state: EnCasaGameState,
        actorId: String,
        random: Random
    ): Pair<EnCasaGameState, Boolean> {
        var working = state
        val epidemia = activeEpidemiaEffect(working)
        val epidemiaTriggered = epidemia != null && actorId != epidemia.sourcePlayerId
        val mfTargetId = malaFortunaTargetId(working)
        val nextIdx = nextIndex(working.currentPlayerIndex, working.direction, working.players.size)
        val immediateSkipped = working.players[nextIdx]

        var immediateSkipFlag = false
        var primaryVictimId: String? = null
        if (mfTargetId != null) {
            val targetName = working.players.find { it.id == mfTargetId }?.name ?: "Jugador"
            if (hasDome(working, mfTargetId)) {
                working = working.copy(
                    lastEffectBanner = "Domo Impenetrable protegió a $targetName de Mala Fortuna (Pierde Turno).",
                    history = appendHistoryBounded(
                        working.history,
                        HistoryEntry(
                            id = nextId("h"),
                            turnNumber = working.turnNumber,
                            category = "DOMO",
                            actorName = targetName,
                            message = "Domo Impenetrable bloqueó el salto redirigido por Mala Fortuna."
                        )
                    )
                )
                primaryVictimId = mfTargetId
            } else {
                val currentSkips = working.pendingForcedSkips[mfTargetId] ?: 0
                val newTotalSkips = currentSkips + 1
                working = working.copy(
                    pendingForcedSkips = working.pendingForcedSkips + (mfTargetId to newTotalSkips),
                    pendingSkipReasons = working.pendingSkipReasons + (mfTargetId to "Mala Fortuna"),
                    lastEffectBanner = "Mala Fortuna redirigió Pierde Turno hacia $targetName (turnos perdidos acumulados: $newTotalSkips).",
                    history = working.history + HistoryEntry(
                        id = nextId("h"),
                        turnNumber = working.turnNumber,
                        category = "MALA FORTUNA",
                        actorName = targetName,
                        message = "Recibió Pierde Turno redirigido por Mala Fortuna (acumulados: $newTotalSkips; los perderá uno a uno en sus turnos)."
                    )
                )
                primaryVictimId = mfTargetId
            }
        } else if (hasDome(working, immediateSkipped.id)) {
            working = working.copy(
                lastEffectBanner = "Domo Impenetrable protegió a ${immediateSkipped.name} de Pierde Turno.",
                history = working.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = working.turnNumber,
                    category = "DOMO",
                    actorName = immediateSkipped.name,
                    message = "Domo Impenetrable bloqueó Pierde Turno."
                )
            )
            primaryVictimId = immediateSkipped.id
        } else {
            working = working.copy(
                lastEffectBanner = "${immediateSkipped.name} pierde su siguiente turno por carta Pierde Turno.",
                history = working.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = working.turnNumber,
                    category = "SALTO",
                    actorName = immediateSkipped.name,
                    message = "${immediateSkipped.name} pierde su turno."
                )
            )
            immediateSkipFlag = true
            primaryVictimId = immediateSkipped.id
        }

        // Propagate skip via Epidemia in real turn order (exclude caster, owner, and already-hit victim)
        if (epidemiaTriggered && epidemia != null) {
            val victims = orderedEpidemiaVictims(
                state = working,
                primaryVictimId = primaryVictimId ?: immediateSkipped.id,
                casterId = actorId,
                ownerId = epidemia.sourcePlayerId
            )
            if (victims.isNotEmpty()) {
                val updatedSkips = working.pendingForcedSkips.toMutableMap()
                val updatedReasons = working.pendingSkipReasons.toMutableMap()
                val updatedStats = working.playerStats.toMutableMap()
                val hitNames = mutableListOf<String>()
                val blockedIds = mutableListOf<String>()
                val primaryIdForChain = primaryVictimId ?: immediateSkipped.id
                if (hasDome(working, primaryIdForChain)) {
                    blockedIds += primaryIdForChain
                }
                for (v in victims) {
                    if (hasDome(working, v.id)) {
                        blockedIds += v.id
                        val cur = updatedStats[v.id] ?: MatchPlayerStats()
                        updatedStats[v.id] = cur.copy(penaltiesBlocked = cur.penaltiesBlocked + 1)
                    } else {
                        updatedSkips[v.id] = (updatedSkips[v.id] ?: 0) + 1
                        updatedReasons[v.id] = "Epidemia"
                        hitNames.add(v.name)
                        val cur = updatedStats[v.id] ?: MatchPlayerStats()
                        updatedStats[v.id] = cur.copy(penaltiesReceived = cur.penaltiesReceived + 1)
                    }
                }
                val ownerName = working.players.find { it.id == epidemia.sourcePlayerId }?.name ?: "Portador"
                val casterName = working.players.find { it.id == actorId }?.name ?: "Jugador"
                val victimIds = victims.map { it.id }
                val chainEvent = EpidemiaChainEvent(
                    id = working.lastActionEventId * 100L + working.history.size + 2L,
                    ownerId = epidemia.sourcePlayerId,
                    ownerName = ownerName,
                    casterId = actorId,
                    casterName = casterName,
                    kind = "Pierde Turno",
                    primaryVictimId = primaryIdForChain,
                    orderedVictimIds = victimIds,
                    blockedVictimIds = blockedIds.distinct(),
                    orderedStepIds = buildEpidemiaStepIds(primaryIdForChain, victimIds, actorId, epidemia.sourcePlayerId)
                )
                val joined = if (hitNames.isNotEmpty()) hitNames.joinToString(", ") else victims.joinToString(", ") { it.name }
                working = working.copy(
                    pendingForcedSkips = updatedSkips,
                    pendingSkipReasons = updatedReasons,
                    playerStats = updatedStats,
                    lastEpidemiaChain = chainEvent,
                    lastEffectBanner = if (hitNames.isNotEmpty()) {
                        "Epidemia propagó Pierde Turno hacia $joined ($ownerName es inmune)."
                    } else {
                        "Epidemia intentó propagar Pierde Turno, pero Domo bloqueó el impacto ($ownerName inmune)."
                    },
                    history = appendHistoryBounded(
                        working.history,
                        HistoryEntry(
                            id = nextId("h"),
                            turnNumber = working.turnNumber,
                            category = "EPIDEMIA",
                            actorName = ownerName,
                            message = if (hitNames.isNotEmpty()) {
                                "Epidemia propagó Pierde Turno en cadena hacia $joined ($ownerName inmune)."
                            } else {
                                "Epidemia no afectó a nadie: Domo bloqueó Pierde Turno ($ownerName inmune)."
                            },
                            targetNames = victims.map { it.name },
                            result = if (hitNames.isNotEmpty()) "${hitNames.size} impactado(s)" else "Bloqueado",
                            consequence = "$ownerName inmune",
                            eventKind = HistoryEventKind.TURN_SKIPPED
                        )
                    )
                )
            }
        }
        return working to immediateSkipFlag
    }

    // ---------------- SKILL PROCEDURES (ALL 20 OFFICIAL SKILLS) ----------------

    fun initiateSkillProcedure(
        state: EnCasaGameState,
        activatorId: String,
        skillId: SkillId,
        random: Random = Random.Default
    ): EnCasaGameState {
        val skill = SkillLibrary.byId(skillId, state.skillOverrides)
        val activator = state.players.find { it.id == activatorId } ?: return state

        // Immediate no-procedure skills: Daltonismo Global & Epidemia
        if (skillId == SkillId.DALTONISMO_GLOBAL) {
            val daltTurns = customDuration(state, SkillId.DALTONISMO_GLOBAL, 10)
            val effect = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.DALTONISMO_GLOBAL,
                sourcePlayerId = activatorId,
                targetPlayerId = null,
                remainingTurns = daltTurns,
                initialTurns = daltTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.UNITARY,
                note = "Ignorar color por $daltTurns turnos unit."
            )
            val updated = state.copy(
                activeEffects = state.activeEffects + effect,
                lastEffectBanner = "${activator.name} activó Daltonismo Global: durante $daltTurns turnos unitarios nadie necesita coincidir en color.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EFECTO",
                    actorName = activator.name,
                    message = "${activator.name} activó Daltonismo Global por $daltTurns turnos unitarios (inicia con el siguiente jugador)."
                )
            )
            return checkVictoryOrAdvance(updated, activatorId)
        }

        if (skillId == SkillId.EPIDEMIA) {
            val epiTurns = customDuration(state, SkillId.EPIDEMIA, 10)
            val effect = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.EPIDEMIA,
                sourcePlayerId = activatorId,
                targetPlayerId = null,
                remainingTurns = epiTurns,
                initialTurns = epiTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.UNITARY,
                note = "${activator.name} inmune · propaga Pierde Turno y +2"
            )
            val updated = state.copy(
                activeEffects = state.activeEffects + effect,
                lastEffectBanner = "${activator.name} desató Epidemia por $epiTurns turnos unitarios. ${activator.name} es inmune; cualquier Pierde Turno o +2 ajeno se propaga.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EPIDEMIA",
                    actorName = activator.name,
                    message = "${activator.name} activó Epidemia por $epiTurns turnos unitarios (${activator.name} es inmune)."
                )
            )
            return checkVictoryOrAdvance(updated, activatorId)
        }

        if (skillId == SkillId.DOMO_IMPENETRABLE) {
            val domeTurns = customDuration(state, SkillId.DOMO_IMPENETRABLE, 6)
            val eff = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.DOMO_IMPENETRABLE,
                sourcePlayerId = activatorId,
                targetPlayerId = activatorId,
                remainingTurns = domeTurns,
                initialTurns = domeTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.SEQUENTIAL,
                note = "Protección exclusiva de ${activator.name} (bloquea negativos/ataques/castigos)"
            )
            val updated = state.copy(
                activeEffects = state.activeEffects + eff,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Domo Impenetrable protege exclusivamente a ${activator.name} durante $domeTurns turnos secuenciales.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = activator.name,
                    message = "Activó Domo Impenetrable exclusivamente sobre sí mismo durante $domeTurns turnos secuenciales."
                )
            )
            return checkVictoryOrAdvance(updated, activatorId)
        }

        // Juicio Final in 2-player game: rival automatically draws 4 cards + color wheel!
        if (skillId == SkillId.JUICIO_FINAL && state.players.size == 2) {
            val rival = state.players.first { it.id != activatorId }
            val afterPenalty = drawCardsForPlayer(
                state = state,
                playerId = rival.id,
                count = 4,
                category = EffectCategory.CASTIGO,
                reason = "Juicio Final (duelo 2 jugadores)",
                random = random
            )
            val wheelProc = PendingProcedure(
                id = nextId("proc"),
                type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
                skillSlotNumber = 16,
                skillName = "Juicio Final · Cambio de Color",
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                statusMessage = "${rival.name} recibió 4 cartas. Ahora elige el nuevo color activo."
            )
            return afterPenalty.copy(
                phase = GamePhase.PROCEDURE_PAUSED,
                pendingProcedure = wheelProc,
                pendingColorWheelForActivatorId = null,
                lastEffectBanner = "Juicio Final: ${rival.name} recibe 4 cartas. Elige el color."
            )
        }

        val procType = SkillLibrary.procedureTypeFor(skillId) ?: return checkVictoryOrAdvance(state, activatorId)

        val proc = when (skillId) {
            SkillId.RULETA_RUSA -> {
                val eligibleRoulette = state.players.filter { it.id != activatorId }.map { it.id }
                val chamberCount = rouletteChamberCount(state)
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = activatorId,
                    bulletChamber = random.nextInt(chamberCount),
                    currentChamber = 0,
                    rouletteParticipantIds = eligibleRoulette,
                    step = 0, // step 0 = activator picks starter (excluding self!), step 1 = firing in turn order
                    statusMessage = "Elige quién inicia la Ruleta Rusa (el activador no participa)."
                )
            }
            SkillId.MALA_SELECCION -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                pendingPlayerIds = state.players.filter { it.id != activatorId }.map { it.id },
                step = 0, // step 0 = activator secret color, step 1 = others pick card
                statusMessage = "El activador escoge en secreto uno de los 4 colores (sin cartas negras +2)."
            )
            SkillId.QUIEN_DA_MAS -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                pendingPlayerIds = state.players.map { it.id },
                step = 0,
                statusMessage = "Cada jugador elige en secreto hasta 3 cartas numéricas."
            )
            SkillId.EL_MAS_AMADO -> {
                // Bots ALWAYS vote independently FIRST (before human player) so bot votes are never reactive to human!
                val orderedVoters = state.players.filter { it.type == PlayerType.BOT }.map { it.id } +
                    state.players.filter { it.type == PlayerType.HUMAN }.map { it.id }
                val firstVoter = orderedVoters.firstOrNull() ?: activatorId
                val firstVoterName = state.players.find { it.id == firstVoter }?.name ?: "Jugador"
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = firstVoter,
                    pendingPlayerIds = orderedVoters,
                    step = 0,
                    statusMessage = "Votación secreta: los bots votan primero de forma independiente. Comienza $firstVoterName."
                )
            }
            SkillId.EL_ULTIMO -> {
                // Activator is strictly excluded; dome-protected players are immune as well
                val eligibleIds = state.players
                    .filter { it.id != activatorId && !hasDome(state, it.id) }
                    .map { it.id }
                val hasRaceParticipants = eligibleIds.size >= 1
                val firstHumanResponder = state.players.firstOrNull { it.type == PlayerType.HUMAN && it.id in eligibleIds }?.id
                    ?: activatorId
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = firstHumanResponder,
                    unoRaceActive = hasRaceParticipants,
                    unoExemptPlayerId = activatorId,
                    unoEligiblePlayerIds = eligibleIds,
                    unoResponseOrder = emptyList(),
                    step = 0,
                    statusMessage = if (eligibleIds.isEmpty()) {
                        "Todos los demás jugadores están protegidos."
                    } else {
                        "¡Pulsa ¡UNO! antes que los demás! El último en responder roba 5."
                    }
                )
            }
            SkillId.CADENAS_PERPETUAS -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                step = 0, // Single step: choose rival; system randomly locks up to 3 cards automatically
                statusMessage = "${activator.name} elige a un rival para encadenar 3 cartas aleatorias boca abajo durante 5 turnos secuenciales."
            )
            SkillId.EQUILIBRIO_PERFECTO -> {
                val minSize = state.players.minOfOrNull { it.hand.size } ?: 0
                val excessPlayers = state.players.filter { p ->
                    val unlockedCount = p.hand.count { !state.isCardLocked(it.id) }
                    p.hand.size > minSize && unlockedCount > 0
                }.map { it.id }
                if (excessPlayers.isEmpty()) {
                    return checkVictoryOrAdvance(
                        state.copy(
                            lastEffectBanner = "Equilibrio Perfecto: todos los jugadores ya tienen $minSize carta(s). Nadie devuelve cartas.",
                            history = state.history + HistoryEntry(
                                id = nextId("h"),
                                turnNumber = state.turnNumber,
                                category = "HABILIDAD",
                                actorName = activator.name,
                                message = "Equilibrio Perfecto sin cambios: todos ya tenían $minSize carta(s)."
                            )
                        ),
                        activatorId
                    )
                }
                val firstExcess = excessPlayers.first()
                val firstExcessName = state.players.find { it.id == firstExcess }?.name ?: "Jugador"
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = firstExcess,
                    pendingPlayerIds = excessPlayers,
                    equilibriumMinHand = minSize,
                    step = 0,
                    statusMessage = "Equilibrio Perfecto: la menor mano tiene $minSize carta(s). $firstExcessName debe elegir qué cartas devolver al fondo del mazo."
                )
            }
            SkillId.JUICIO_FINAL -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                step = 0, // step 0 = pick 2 players, step 1 = secret choices
                triggerColorWheelAfter = true,
                statusMessage = "Elige a los 2 jugadores que enfrentarán el Juicio Final."
            )
            SkillId.DIVIDE_Y_VENCERAS -> {
                val unlockedCount = activator.hand.count { !state.isCardLocked(it.id) }
                val returnCount = minOf(floor(activator.hand.size / 2.0).toInt(), unlockedCount)
                if (returnCount == 0) {
                    return checkVictoryOrAdvance(
                        state.copy(
                            lastEffectBanner = "Divide y Vencerás: no hay suficientes cartas disponibles para devolver.",
                            history = state.history + HistoryEntry(
                                id = nextId("h"),
                                turnNumber = state.turnNumber,
                                category = "HABILIDAD",
                                actorName = activator.name,
                                message = "Divide y Vencerás sin efecto (${unlockedCount} carta(s) desbloqueadas)."
                            )
                        ),
                        activatorId
                    )
                }
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = activatorId,
                    statusMessage = "Elige $returnCount carta(s) para devolver al fondo del mazo (conservas ${activator.hand.size - returnCount})."
                )
            }
            SkillId.MEZCLA_IMPERFECTA -> {
                val totalUnlocked = state.players.sumOf { p -> p.hand.count { !state.isCardLocked(it.id) } }
                val totalLocked = state.lockedCards.size
                val remainder = totalUnlocked % state.players.size
                if (remainder == 0) {
                    return resolveMezclaImperfecta(state, activatorId, null, random)
                }
                val lockedNote = if (totalLocked > 0) " ($totalLocked encadenada(s) permanecen con su dueño)" else ""
                PendingProcedure(
                    id = nextId("proc"),
                    type = procType,
                    skillSlotNumber = skill.slotNumber,
                    skillName = skill.name,
                    activatorPlayerId = activatorId,
                    currentResponderId = activatorId,
                    statusMessage = "Total mezclable: $totalUnlocked cartas entre ${state.players.size} jugadores$lockedNote. Sobran $remainder: elige quién recibe menos cartas."
                )
            }
            SkillId.GOLPE_EN_CADENA -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                chainPenalty = 3,
                step = 0, // step 0 = choose direction, step 1 = chain decisions
                statusMessage = "Elige la dirección de Golpe en Cadena (inicia en +3, +2 por cada pase)."
            )
            SkillId.SACRIFICIO -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                pendingPlayerIds = orderPlayerIdsByTurn(
                    state = state,
                    targetIds = state.players.filter { it.id != activatorId }.map { it.id },
                    startAfterPlayerId = activatorId
                ),
                step = 0,
                statusMessage = "Elige cuántos turnos sacrificar (1 → 2 cartas, 2 → 4 cartas, 3 → 6 cartas por rival)."
            )
            else -> PendingProcedure(
                id = nextId("proc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorId,
                currentResponderId = activatorId,
                statusMessage = skill.effectSummary
            )
        }

        val baseLog = listOf("${activator.name.uppercase()} ACTIVÓ ${skill.name.uppercase()}")
        val procWithLog = proc.copy(
            actionLog = proc.actionLog + baseLog +
                (proc.currentResponderId?.let { rid ->
                    val rName = state.players.find { it.id == rid }?.name ?: "Jugador"
                    listOf("${rName.uppercase()} DEBE REALIZAR SU ELECCIÓN")
                } ?: emptyList())
        )
        val pausedState = state.copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = procWithLog,
            procedureRevealedForId = null,
            lastEffectBanner = "${activator.name.uppercase()} ACTIVÓ ${skill.name.uppercase()}"
        )
        return if (skillId == SkillId.QUIEN_DA_MAS) {
            prepareQuienDaMasResponder(pausedState, activatorId, random)
        } else {
            pausedState
        }
    }

    /**
     * Garantiza que el participante de «Quién Da Más» disponga de al menos 1 carta numérica.
     * Si solo le quedan cartas no numéricas (p. ej. su última carta es acción/especial), roba del
     * mazo hasta obtener una numérica o agotar todas las disponibles sin provocar victoria anticipada.
     */
    private fun prepareQuienDaMasResponder(
        state: EnCasaGameState,
        responderId: String,
        random: Random = Random.Default
    ): EnCasaGameState {
        var working = state
        val maxDraws = working.drawPile.size
        var draws = 0
        while (draws < maxDraws) {
            val player = working.players.find { it.id == responderId } ?: break
            if (player.hand.any { it.kind == CardKind.NUMERIC }) break
            if (working.drawPile.isEmpty()) break
            val before = player.hand.size
            working = drawCardsForPlayer(
                state = working,
                playerId = responderId,
                count = 1,
                category = EffectCategory.NEUTRAL,
                reason = "Quién Da Más: buscando carta numérica para participar",
                triggerBloodBond = false,
                random = random,
                finishOnEmptyDeck = false
            )
            val after = working.players.find { it.id == responderId }?.hand?.size ?: before
            if (after == before) break
            draws++
        }
        val proc = working.pendingProcedure ?: return working
        val pName = working.players.find { it.id == responderId }?.name ?: "Jugador"
        val numericCount = working.players.find { it.id == responderId }?.hand?.count { it.kind == CardKind.NUMERIC } ?: 0
        val quotaLimit = proc.quienDaMasQuota ?: 3
        val required = minOf(quotaLimit, numericCount)
        val drawNote = if (draws > 0) "${pName.uppercase()} ROBÓ $draws CARTA(S) HASTA OBTENER UNA NUMÉRICA" else null
        val quotaText = if (proc.quienDaMasQuota != null) " (cuota fijada: ${proc.quienDaMasQuota})" else ""
        val statusMsg = when {
            draws > 0 && required > 0 -> "$pName no tenía numéricas: robó $draws carta(s). Ahora debe aportar $required carta(s) numérica(s)$quotaText."
            required == 0 -> "$pName no dispone de cartas numéricas para aportar."
            else -> "$pName debe aportar $required carta(s) numérica(s)$quotaText en secreto (quedan en custodia hasta la revelación)."
        }
        val extraLog = if (drawNote != null) listOf(drawNote) else emptyList()
        return working.copy(
            procedureRevealedForId = null,
            pendingProcedure = proc.copy(
                currentResponderId = responderId,
                statusMessage = statusMsg,
                actionLog = (proc.actionLog + extraLog).takeLast(12)
            ),
            lastEffectBanner = if (draws > 0) "Quién Da Más: $pName robó $draws para participar." else working.lastEffectBanner
        )
    }

    // ---- Procedure Actions ----

    /**
     * Constantes oficiales y utilidades seguras para Ruleta Rusa y La Última Mentira.
     * Evitan bucles infinitos aunque el jugador edite el número de recámaras en ajustes.
     */
    const val DEFAULT_ROULETTE_CHAMBERS = 6
    const val DEFAULT_ROULETTE_PENALTY = 8
    const val DEFAULT_MENTIRA_PENALTY = 10

    fun rouletteChamberCount(state: EnCasaGameState): Int =
        customInt(state, SkillId.RULETA_RUSA, DEFAULT_ROULETTE_CHAMBERS, 4, 12) { it.chamberCount }

    fun roulettePenaltyCards(state: EnCasaGameState): Int =
        customInt(state, SkillId.RULETA_RUSA, DEFAULT_ROULETTE_PENALTY, 1, 12) { it.penaltyCards }

    fun effectiveBulletChamber(proc: PendingProcedure, chamberCount: Int): Int {
        val safeCount = chamberCount.coerceAtLeast(1)
        return when {
            proc.bulletChamber in 0 until safeCount -> proc.bulletChamber
            proc.bulletChamber >= safeCount -> ((proc.bulletChamber % safeCount) + safeCount) % safeCount
            else -> safeCount - 1
        }
    }

    fun isRouletteHit(proc: PendingProcedure, state: EnCasaGameState): Boolean {
        val chamberCount = rouletteChamberCount(state)
        val safeBullet = effectiveBulletChamber(proc, chamberCount)
        val clampedCurrent = proc.currentChamber.coerceIn(0, chamberCount - 1)
        return clampedCurrent == safeBullet || clampedCurrent >= chamberCount - 1
    }

    /**
     * Colores permitidos al ejecutar Cambio de Color:
     * - Tras Color Prohibido (`excludedOverride != null`): excluye NEGRO y el color recién prohibido.
     * - En cualquier otra carta negra: excluye NEGRO y el color activo actual.
     */
    fun allowedColorsForColorWheel(
        currentActiveColor: CardColor,
        excludedOverride: CardColor? = null
    ): List<CardColor> {
        val excluded = excludedOverride?.takeIf { it != CardColor.NEGRO } ?: currentActiveColor
        return CardColor.PLAYABLE_COLORS.filter { it != excluded }
    }

    fun resolveColorWheel(state: EnCasaGameState, color: CardColor): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.CHOOSE_COLOR_WHEEL) return state
        if (color == CardColor.NEGRO || color !in CardColor.PLAYABLE_COLORS) {
            return state.copy(lastEffectBanner = "Selecciona un color válido distinto de Negro.")
        }
        val excluded = proc.excludedColorOverride?.takeIf { it != CardColor.NEGRO } ?: state.activeColor
        if (color == excluded) {
            val msg = if (proc.excludedColorOverride != null) {
                "No puedes elegir el color prohibido (${excluded.label}). Elige uno de los otros 3 colores."
            } else {
                "No puedes elegir el mismo color actual (${excluded.label}). Elige otro color."
            }
            return state.copy(lastEffectBanner = msg)
        }
        val actor = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Jugador"
        val after = state.copy(
            activeColor = color,
            pendingProcedure = null,
            pendingColorWheelForActivatorId = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "Color activo cambiado a ${color.label}.",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "COLOR",
                actorName = actor,
                message = "Cambió el color activo a ${color.label}."
            )
        )
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun resolveVinculoDeSangre(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.VINCULO_DE_SANGRE) return state
        val activator = state.players.find { it.id == proc.activatorPlayerId } ?: return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        if (targetPlayerId == activator.id) return state

        val blocked = hasDome(state, targetPlayerId)
        val after = if (blocked) {
            state.copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Domo Impenetrable bloqueó Vínculo de Sangre en ${target.name}.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = target.name,
                    message = "Bloqueó Vínculo de Sangre de ${activator.name}."
                )
            )
        } else {
            val bondTurns = customDuration(state, SkillId.VINCULO_DE_SANGRE, 10)
            val allowReverse = customBool(state, SkillId.VINCULO_DE_SANGRE, false) { it.allowReverseEffect }
            val eff = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.VINCULO_DE_SANGRE,
                sourcePlayerId = activator.id,
                targetPlayerId = target.id,
                remainingTurns = bondTurns,
                initialTurns = bondTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.SEQUENTIAL,
                note = if (allowReverse) "${activator.name} ↔ ${target.name}" else "${activator.name} → ${target.name}"
            )
            state.copy(
                activeEffects = state.activeEffects + eff,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "${activator.name} vinculó por sangre a ${target.name} durante $bondTurns turnos secuenciales${if (allowReverse) " (bidireccional)" else ""}.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EFECTO",
                    actorName = activator.name,
                    message = "${activator.name} vinculó por sangre a ${target.name} durante $bondTurns turnos secuenciales (${if (allowReverse) "bidireccional" else "unidireccional"})."
                )
            )
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun resolveBusquedaColorida(
        state: EnCasaGameState,
        color: CardColor,
        targetPlayerId: String,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.BUSQUEDA_COLORIDA) return state
        if (color !in CardColor.PLAYABLE_COLORS) return state
        val targetIdx = state.players.indexOfFirst { it.id == targetPlayerId }
        if (targetIdx < 0) return state
        val target = state.players[targetIdx]

        // Look in draw pile for a card of chosen color
        val foundIdx = state.drawPile.indexOfFirst { it.color == color }
        val after = if (foundIdx >= 0) {
            val foundCard = state.drawPile[foundIdx]
            val newDraw = state.drawPile.toMutableList().apply { removeAt(foundIdx) }
            state.copy(
                drawPile = newDraw,
                discardPile = state.discardPile + foundCard,
                activeColor = color,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "${target.name} encontró y jugó ${foundCard.shortLabel()} desde el mazo.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "HABILIDAD",
                    actorName = target.name,
                    message = "Búsqueda Colorida (${color.label}): encontró y jugó ${foundCard.shortLabel()}."
                )
            )
        } else {
            // None in draw pile: steal 1 UNLOCKED card from another player with unlocked cards
            val donorIdx = state.players.indices.firstOrNull { idx ->
                idx != targetIdx && state.players[idx].hand.any { !state.isCardLocked(it.id) }
            }
            if (donorIdx != null) {
                val donor = state.players[donorIdx]
                val stealPool = donor.hand.filterNot { state.isCardLocked(it.id) }
                val stolen = stealPool.random(random)
                val updated = state.players.toMutableList()
                updated[donorIdx] = donor.copy(hand = donor.hand.filterNot { it.id == stolen.id })
                updated[targetIdx] = target.copy(hand = target.hand + stolen)
                state.copy(
                    players = updated,
                    pendingProcedure = null,
                    phase = GamePhase.PLAYING,
                    lastEffectBanner = "Sin ${color.label} en mazo: ${target.name} robó 1 carta de ${donor.name}.",
                    history = state.history + HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "HABILIDAD",
                        actorName = target.name,
                        message = "Sin ${color.label} en mazo: robó 1 carta a ${donor.name}."
                    )
                )
            } else {
                state.copy(
                    pendingProcedure = null,
                    phase = GamePhase.PLAYING,
                    lastEffectBanner = "Sin ${color.label} en el mazo ni cartas en otros jugadores."
                )
            }
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun resolveRotacionDeMazos(state: EnCasaGameState, direction: TurnDirection): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.ROTACION_DE_MAZOS) return state
        val count = state.players.size
        val stepCount = customInt(state, SkillId.ROTACION_DE_MAZOS, 1, 1, 3) { it.maxTargets }.coerceAtMost((count - 1).coerceAtLeast(1))
        val effectiveDir = if (customBool(state, SkillId.ROTACION_DE_MAZOS, true) { it.allowReverseEffect }) direction else TurnDirection.CLOCKWISE
        // Simultaneous snapshot swap — locked cards stay anchored with their original owners!
        val unlockedHands = state.players.map { p -> p.hand.filterNot { state.isCardLocked(it.id) } }
        val lockedByPlayer = state.players.map { p -> p.hand.filter { state.isCardLocked(it.id) } }
        val rotated = state.players.mapIndexed { idx, player ->
            val sourceIdx = if (effectiveDir == TurnDirection.CLOCKWISE) {
                (idx - stepCount + count * 4) % count
            } else {
                (idx + stepCount) % count
            }
            player.copy(hand = unlockedHands[sourceIdx] + lockedByPlayer[idx])
        }
        var swapStats = state.playerStats
        state.players.forEach { p ->
            val cur = swapStats[p.id] ?: MatchPlayerStats()
            swapStats = swapStats + (p.id to cur.copy(swapsParticipated = cur.swapsParticipated + 1))
        }
        val after = state.copy(
            players = rotated,
            playerStats = swapStats,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "Rotación de Mazos (${direction.label}): todas las manos intercambiadas.",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "INTERCAMBIO",
                actorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Jugador",
                message = "Rotó todas las manos en sentido ${direction.label}.",
                targetNames = state.players.map { it.name },
                result = "Manos rotadas",
                eventKind = HistoryEventKind.SWAP
            )
        )
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun resolveDivideYVenceras(state: EnCasaGameState, cardIdsToReturn: List<String>): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.DIVIDE_Y_VENCERAS) return state
        val idx = state.players.indexOfFirst { it.id == proc.activatorPlayerId }
        if (idx < 0) return state
        val player = state.players[idx]
        val unlockedHand = player.hand.filterNot { state.isCardLocked(it.id) }
        val divisor = customInt(state, SkillId.DIVIDE_Y_VENCERAS, 2, 2, 4) { it.penaltyCards }.toDouble()
        val roundUp = customBool(state, SkillId.DIVIDE_Y_VENCERAS, false) { it.allowOptionToggle }
        val rawReturn = if (roundUp) kotlin.math.ceil(player.hand.size / divisor).toInt() else floor(player.hand.size / divisor).toInt()
        val required = minOf(rawReturn, unlockedHand.size)
        if (cardIdsToReturn.distinct().size != cardIdsToReturn.size) return state
        if (cardIdsToReturn.size != required) return state
        if (cardIdsToReturn.any { state.isCardLocked(it) }) return state

        val returned = unlockedHand.filter { it.id in cardIdsToReturn }
        if (returned.size != required) return state

        val kept = player.hand.filterNot { it.id in cardIdsToReturn }
        val updatedPlayers = state.players.toMutableList()
        updatedPlayers[idx] = player.copy(hand = kept)

        val after = state.copy(
            players = updatedPlayers,
            // Return to BOTTOM of draw pile (never discard!)
            drawPile = state.drawPile + returned,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "${player.name} devolvió ${returned.size} cartas al fondo del mazo.",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "HABILIDAD",
                actorName = player.name,
                message = "Divide y Vencerás: devolvió ${returned.size} cartas al fondo del mazo (conservó ${kept.size})."
            )
        )
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun selectOjoDeSenuTarget(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.OJO_DE_SENU) return state
        if (targetPlayerId == proc.activatorPlayerId) return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        if (hasDome(state, targetPlayerId)) {
            return checkVictoryOrAdvance(
                state.copy(
                    pendingProcedure = null,
                    phase = GamePhase.PLAYING,
                    lastEffectBanner = "Domo Impenetrable bloqueó Ojo de Senu en ${target.name}.",
                    history = state.history + HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "DOMO",
                        actorName = target.name,
                        message = "Bloqueó Ojo de Senu."
                    )
                ),
                proc.activatorPlayerId
            )
        }
        return state.copy(
            pendingProcedure = proc.copy(
                targetPlayerId = targetPlayerId,
                step = 1,
                statusMessage = "Puedes robar hasta 2 cartas, pero debes devolver la misma cantidad."
            )
        )
    }

    fun resolveOjoDeSenuExchange(
        state: EnCasaGameState,
        stealCardIds: List<String>,
        giveCardIds: List<String>
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.OJO_DE_SENU) return state
        val actIdx = state.players.indexOfFirst { it.id == proc.activatorPlayerId }
        val tgtIdx = state.players.indexOfFirst { it.id == proc.targetPlayerId }
        if (actIdx < 0 || tgtIdx < 0 || actIdx == tgtIdx) return state
        val maxSwap = customInt(state, SkillId.OJO_DE_SENU, 2, 1, 5) { it.maxTargets }
        if (stealCardIds.size > maxSwap || stealCardIds.size != giveCardIds.size) return state
        if (stealCardIds.toSet().size != stealCardIds.size || giveCardIds.toSet().size != giveCardIds.size) return state
        if (stealCardIds.any { it in giveCardIds }) return state

        val activator = state.players[actIdx]
        val target = state.players[tgtIdx]
        if (stealCardIds.any { state.isCardLocked(it) } || giveCardIds.any { state.isCardLocked(it) }) return state
        val stealSet = stealCardIds.toSet()
        val giveSet = giveCardIds.toSet()
        val stolen = target.hand.filter { it.id in stealSet && !state.isCardLocked(it.id) }
        val given = activator.hand.filter { it.id in giveSet && !state.isCardLocked(it.id) }
        if (stolen.size != stealCardIds.size || given.size != giveCardIds.size) return state

        val updated = state.players.toMutableList()
        updated[actIdx] = activator.copy(hand = activator.hand.filterNot { it.id in giveSet } + stolen)
        updated[tgtIdx] = target.copy(hand = target.hand.filterNot { it.id in stealSet } + given)

        val swapStats = if (stolen.isNotEmpty()) {
            state.playerStats
                .plus(activator.id to (state.playerStats[activator.id] ?: MatchPlayerStats()).let { it.copy(swapsParticipated = it.swapsParticipated + 1) })
                .plus(target.id to (state.playerStats[target.id] ?: MatchPlayerStats()).let { it.copy(swapsParticipated = it.swapsParticipated + 1) })
        } else state.playerStats
        val after = state.copy(
            players = updated,
            playerStats = swapStats,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = if (stolen.isEmpty()) {
                "Ojo de Senu: ${activator.name} observó a ${target.name} sin intercambiar cartas."
            } else {
                "Ojo de Senu: intercambio de ${stolen.size} carta(s) con ${target.name}."
            },
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "INTERCAMBIO",
                actorName = activator.name,
                targetNames = listOf(target.name),
                result = if (stolen.isEmpty()) "Sin intercambio" else "${stolen.size} ↔ ${given.size} carta(s)",
                eventKind = HistoryEventKind.SWAP,
                message = if (stolen.isEmpty()) {
                    "Ojo de Senu: observó a ${target.name} sin intercambiar cartas (0↔0)."
                } else {
                    "Ojo de Senu: intercambió ${stolen.size} carta(s) con ${target.name} (${stolen.size}↔${given.size})."
                }
            )
        )
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun resolveBajoCero(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.BAJO_CERO) return state
        if (targetPlayerId == proc.activatorPlayerId) return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        val duration = customDuration(state, SkillId.BAJO_CERO, BAJO_CERO_TURNS) // Exactamente 4 turnos propios!
        val after = if (hasDome(state, targetPlayerId)) {
            state.copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Domo Impenetrable bloqueó Bajo Cero en ${target.name}.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = target.name,
                    message = "Bloqueó Bajo Cero."
                )
            )
        } else {
            val eff = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.BAJO_CERO,
                sourcePlayerId = proc.activatorPlayerId,
                targetPlayerId = targetPlayerId,
                remainingTurns = duration,
                initialTurns = duration,
                startsOnNextPlayer = true,
                pendingStartTick = false, // Solo baja cuando pierde su propio turno por Bajo Cero!
                durationMode = DurationMode.SEQUENTIAL,
                note = "Pierde $duration turnos propios"
            )
            state.copy(
                activeEffects = state.activeEffects + eff,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Bajo Cero congeló a ${target.name} por $duration turnos propios.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EFECTO",
                    actorName = target.name,
                    message = "Bajo Cero aplicado a ${target.name}: perderá $duration turnos propios."
                )
            )
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun submitMalaSeleccionActivatorColor(state: EnCasaGameState, color: CardColor): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.MALA_SELECCION || proc.step != 0 || proc.revealReady) return state
        if (color !in CardColor.PLAYABLE_COLORS) return state
        val activatorName = (state.players.find { it.id == proc.activatorPlayerId }?.name ?: "JUGADOR").uppercase()
        val nextResponder = proc.pendingPlayerIds.firstOrNull()
        val nextName = (state.players.find { it.id == nextResponder }?.name ?: "SIGUIENTE").uppercase()
        return state.copy(
            pendingProcedure = proc.copy(
                selectedColor = color,
                step = 1,
                currentResponderId = nextResponder,
                statusMessage = "Elección secreta: selecciona 1 carta para revelar simultáneamente.",
                actionLog = (proc.actionLog + "$activatorName ELIGIÓ EL COLOR SECRETO" + "AHORA DEBE ELEGIR $nextName").takeLast(12)
            )
        )
    }

    fun submitMalaSeleccionCard(state: EnCasaGameState, playerId: String, cardIdOrNone: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.MALA_SELECCION || proc.step != 1 || proc.revealReady) return state
        if (playerId !in proc.pendingPlayerIds || playerId in proc.secretChoices) return state
        val responder = state.players.find { it.id == playerId } ?: return state
        // Strict rule: black +2 / uncolored / locked cards are FORBIDDEN in Mala Selección!
        if (cardIdOrNone != "NONE") {
            val picked = responder.hand.firstOrNull { it.id == cardIdOrNone } ?: return state
            if (picked.color == null || picked.color == CardColor.NEGRO || state.isCardLocked(picked.id)) {
                return state.copy(
                    lastEffectBanner = "En Mala Selección están prohibidas las cartas negras (+2) y las bloqueadas."
                )
            }
        }
        val updatedChoices = proc.secretChoices + (playerId to cardIdOrNone)
        val actorName = responder.name.uppercase()
        val remaining = proc.pendingPlayerIds.filterNot { it in updatedChoices.keys }
        if (remaining.isNotEmpty()) {
            val nextName = (state.players.find { it.id == remaining.first() }?.name ?: "SIGUIENTE").uppercase()
            return state.copy(
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    currentResponderId = remaining.first(),
                    actionLog = (proc.actionLog + "$actorName YA ELIGIÓ EN SECRETO (${updatedChoices.size}/${proc.pendingPlayerIds.size})" + "AHORA DEBE ELEGIR $nextName").takeLast(12)
                )
            )
        }
        // Reveal simultaneously & apply +4 to mismatches — concise saved/penalized summary
        val chosenColor = proc.selectedColor ?: CardColor.ROJO
        var working = state
        val savedIds = mutableListOf<String>()
        val penalizedIds = mutableListOf<String>()
        // Level 1: order affected players strictly by real table turn order & direction from activator.
        val orderedMalaSeleccionIds = orderPlayerIdsByTurn(
            state = state,
            targetIds = proc.pendingPlayerIds,
            startAfterPlayerId = proc.activatorPlayerId
        )
        // Level 2: deliver ALL penalty cards to player 1, then ALL to player 2, etc.
        for (pid in orderedMalaSeleccionIds) {
            val player = working.players.find { it.id == pid } ?: continue
            val pickedId = updatedChoices[pid]
            val card = player.hand.firstOrNull { it.id == pickedId && it.color != null && it.color != CardColor.NEGRO }
            if (card != null && card.color == chosenColor) {
                savedIds.add(pid)
            } else {
                penalizedIds.add(pid)
                val why = if (pickedId == "NONE" || card == null) "sin color válido" else card.shortLabel()
                val malaPenalty = customInt(state, SkillId.MALA_SELECCION, 4, 1, 10) { it.penaltyCards }
                working = drawCardsForPlayer(
                    state = working,
                    playerId = pid,
                    count = malaPenalty,
                    category = EffectCategory.CASTIGO,
                    reason = "Mala Selección ($why vs ${chosenColor.label})"
                )
            }
        }
        val savedNames = savedIds.mapNotNull { id -> working.players.find { it.id == id }?.name }
        val savedLine = if (savedNames.isNotEmpty()) {
            "Salvados: ${savedNames.joinToString(", ")}"
        } else {
            "Ningún salvado"
        }
        val penLine = if (penalizedIds.isNotEmpty()) " · +4 a ${penalizedIds.size}" else ""
        val summary = "${chosenColor.label} · $savedLine$penLine"
        return working.copy(
            pendingProcedure = proc.copy(
                secretChoices = updatedChoices,
                revealReady = true,
                revealSummary = summary,
                savedPlayerIds = savedIds,
                penalizedPlayerIds = penalizedIds,
                step = 2,
                actionLog = (proc.actionLog + "COLOR ${chosenColor.label.uppercase()} · $savedLine").takeLast(12)
            ),
            lastEffectBanner = "Mala Selección: $savedLine$penLine"
        )
    }

    fun resolveColorProhibido(state: EnCasaGameState, color: CardColor): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.COLOR_PROHIBIDO) return state
        if (color !in CardColor.PLAYABLE_COLORS) return state
        val actor = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Jugador"
        val banTurns = customDuration(state, SkillId.COLOR_PROHIBIDO, 10)
        val eff = ActiveEffect(
            id = nextId("eff"),
            type = ActiveEffectType.COLOR_PROHIBIDO,
            sourcePlayerId = proc.activatorPlayerId,
            colorParam = color,
            remainingTurns = banTurns,
            initialTurns = banTurns,
            startsOnNextPlayer = true,
            pendingStartTick = true,
            durationMode = DurationMode.UNITARY,
            note = "Prohibido: ${color.label}"
        )
        var after = state.copy(
            activeEffects = state.activeEffects + eff,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "$actor prohibió el color ${color.label} durante $banTurns turnos unitarios.",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "EFECTO",
                actorName = actor,
                message = "$actor prohibió el color ${color.label} durante $banTurns turnos unitarios."
            )
        )
        // Rule: If NO player has valid options, match ends!
        if (after.players.none { hasAnyLegalPlay(after, it) }) {
            after = after.copy(
                pendingColorWheelForActivatorId = null,
                phase = GamePhase.FINISHED,
                finishReason = "Ningún jugador tiene cartas válidas por Color Prohibido (${color.label}).",
                history = after.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = after.turnNumber,
                    category = "FIN",
                    actorName = "Mesa",
                    message = "Partida finalizada: nadie tiene jugadas válidas."
                )
            )
            return after
        }
        // Color Prohibido siempre termina en un cambio de color obligatorio excluyendo el color prohibido.
        val wheelProc = PendingProcedure(
            id = nextId("proc"),
            type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
            skillSlotNumber = SkillId.COLOR_PROHIBIDO.slotNumber,
            skillName = "Color Prohibido · Cambio de Color",
            activatorPlayerId = proc.activatorPlayerId,
            currentResponderId = proc.activatorPlayerId,
            excludedColorOverride = color,
            statusMessage = "Prohibiste ${color.label}. Elige el color que sigue entre los otros 3."
        )
        return after.copy(
            phase = GamePhase.PROCEDURE_PAUSED,
            pendingProcedure = wheelProc,
            pendingColorWheelForActivatorId = null,
            lastEffectBanner = "$actor prohibió ${color.label} ($banTurns turnos). Elige el nuevo color activo (otro de los 3)."
        )
    }

    fun resolveMezclaImperfecta(
        state: EnCasaGameState,
        activatorId: String,
        fewerPlayerIds: List<String>?,
        random: Random = Random.Default
    ): EnCasaGameState {
        if (state.players.isEmpty()) return state
        // Only unlocked cards are gathered, shuffled, and redistributed — chained cards remain with owners!
        val pool = state.players.flatMap { p -> p.hand.filterNot { state.isCardLocked(it.id) } }.shuffled(random).toMutableList()
        val lockedMap = state.players.associate { p -> p.id to p.hand.filter { state.isCardLocked(it.id) } }
        val totalCards = pool.size
        val count = state.players.size
        val base = totalCards / count
        val remainder = totalCards % count

        val fewerSet = fewerPlayerIds?.toSet().orEmpty()

        // Balance exact sum to pool.size to preserve 112-card invariant.
        // Iterate in shuffled order when assigning fallback extras so neither activator nor seat 0 is favored.
        val allocated = mutableMapOf<String, Int>()
        var extraLeft = remainder
        val allocationOrder = state.players.shuffled(random)
        for (p in allocationOrder) {
            val shouldGetBase = fewerSet.contains(p.id)
            if (!shouldGetBase && extraLeft > 0) {
                allocated[p.id] = base + 1
                extraLeft--
            } else {
                allocated[p.id] = base
            }
        }
        // Assign any leftover extra randomly among players still at base
        for (p in allocationOrder) {
            if (extraLeft <= 0) break
            if ((allocated[p.id] ?: base) == base) {
                allocated[p.id] = base + 1
                extraLeft--
            }
        }

        var cursor = 0
        val dealtPlayers = state.players.map { player ->
            val take = allocated[player.id] ?: base
            val newHand = pool.subList(cursor, cursor + take).toList() + lockedMap[player.id].orEmpty()
            cursor += take
            player.copy(hand = newHand)
        }

        val after = state.copy(
            players = dealtPlayers,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "Mezcla Imperfecta completada ($totalCards cartas redistribuidas).",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "INTERCAMBIO",
                actorName = state.players.find { it.id == activatorId }?.name ?: "Jugador",
                message = "Mezcla Imperfecta: $totalCards cartas repartidas entre $count jugadores (base $base, sobrantes $remainder)."
            )
        )
        return checkVictoryOrAdvance(after, activatorId)
    }

    fun resolveMaldicionDelMendigo(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.MALDICION_DEL_MENDIGO) return state
        if (targetPlayerId == proc.activatorPlayerId) return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        val after = if (hasDome(state, targetPlayerId)) {
            state.copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Domo Impenetrable bloqueó Maldición del Mendigo en ${target.name}.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = target.name,
                    message = "Bloqueó Maldición del Mendigo."
                )
            )
        } else {
            val beggarTurns = customDuration(state, SkillId.MALDICION_DEL_MENDIGO, 7)
            val eff = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.MALDICION_DEL_MENDIGO,
                sourcePlayerId = proc.activatorPlayerId,
                targetPlayerId = targetPlayerId,
                remainingTurns = beggarTurns,
                initialTurns = beggarTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.SEQUENTIAL,
                note = "Sin robo normal del mazo"
            )
            state.copy(
                activeEffects = state.activeEffects + eff,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Maldición del Mendigo aplicada a ${target.name} durante $beggarTurns turnos secuenciales.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EFECTO",
                    actorName = target.name,
                    message = "${target.name} quedó bajo Maldición del Mendigo durante $beggarTurns turnos secuenciales."
                )
            )
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun configureRoulette(
        state: EnCasaGameState,
        participantIds: List<String>,
        starterPlayerId: String
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.RULETA_RUSA || proc.step != 0 || proc.revealReady) return state
        // Activator is strictly excluded from Ruleta Rusa!
        val eligible = state.players.filter { it.id != proc.activatorPlayerId }.map { it.id }
        val validIds = participantIds.distinct()
            .filter { it in eligible }
            .ifEmpty { eligible }
        if (validIds.isEmpty()) {
            return state.copy(lastEffectBanner = "No hay otros jugadores disponibles para la Ruleta Rusa.")
        }
        // Order selected participants along normal table turn order starting from chosen starter
        val starter = if (starterPlayerId in validIds) starterPlayerId else validIds.first()
        val orderedIds = buildList {
            var idx = state.players.indexOfFirst { it.id == starter }.coerceAtLeast(0)
            val seen = mutableSetOf<String>()
            repeat(state.players.size) {
                val pid = state.players[idx].id
                if (pid in validIds && seen.add(pid)) add(pid)
                idx = nextIndex(idx, state.direction, state.players.size)
            }
        }
        val starterName = state.players.find { it.id == starter }?.name ?: "Jugador"
        val names = orderedIds.mapNotNull { id -> state.players.find { it.id == id }?.name }.joinToString(", ")
        val chamberCount = rouletteChamberCount(state)
        val safeBullet = effectiveBulletChamber(proc, chamberCount)
        val safeCurrent = proc.currentChamber.coerceIn(0, chamberCount - 1)
        return state.copy(
            pendingProcedure = proc.copy(
                bulletChamber = safeBullet,
                currentChamber = safeCurrent,
                rouletteParticipantIds = orderedIds,
                rouletteShooterId = starter,
                currentResponderId = starter,
                step = 1,
                statusMessage = "Cámara ${safeCurrent + 1}/$chamberCount · Turno de $starterName.",
                actionLog = (proc.actionLog + "INICIA: ${starterName.uppercase()} · ORDEN: ${names.uppercase()}").takeLast(12)
            )
        )
    }

    fun setRouletteStarter(state: EnCasaGameState, starterPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        val eligible = proc.rouletteParticipantIds
            .filter { it != proc.activatorPlayerId }
            .ifEmpty { state.players.filter { it.id != proc.activatorPlayerId }.map { it.id } }
        return configureRoulette(state, eligible, starterPlayerId)
    }

    fun fireRoulette(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.RULETA_RUSA || proc.step != 1 || proc.revealReady) return state
        // Activator is strictly excluded from participating or being shot!
        val participants = proc.rouletteParticipantIds
            .distinct()
            .filter { id -> id != proc.activatorPlayerId && state.players.any { it.id == id } }
            .ifEmpty { state.players.filter { it.id != proc.activatorPlayerId }.map { it.id } }
        if (participants.isEmpty()) return state
        val shooterId = proc.rouletteShooterId?.takeIf { it in participants } ?: participants.first()
        val shooter = state.players.find { it.id == shooterId } ?: return state
        val effectiveTargetId = if (targetPlayerId in participants) targetPlayerId else shooterId
        val target = state.players.find { it.id == effectiveTargetId } ?: return state
        val chamberCount = rouletteChamberCount(state)
        val shotPenalty = roulettePenaltyCards(state)
        val safeBullet = effectiveBulletChamber(proc, chamberCount)
        val clampedCurrent = proc.currentChamber.coerceIn(0, chamberCount - 1)
        val isHit = clampedCurrent == safeBullet || clampedCurrent >= chamberCount - 1

        if (isHit) {
            val working = drawCardsForPlayer(
                state = state,
                playerId = effectiveTargetId,
                count = shotPenalty,
                category = EffectCategory.CASTIGO,
                reason = "Ruleta Rusa (impacto)"
            )
            if (working.phase == GamePhase.FINISHED) return working
            return working.copy(
                pendingProcedure = proc.copy(
                    bulletChamber = safeBullet,
                    currentChamber = clampedCurrent,
                    revealReady = true,
                    step = 2,
                    penalizedPlayerIds = listOf(effectiveTargetId),
                    revealSummary = "¡IMPACTO! Cámara ${clampedCurrent + 1}/$chamberCount · ${target.name} roba $shotPenalty cartas.",
                    statusMessage = "La ruleta terminó.",
                    actionLog = (proc.actionLog + "¡IMPACTO EN ${target.name.uppercase()}! (+$shotPenalty)").takeLast(12)
                ),
                lastEffectBanner = "¡Ruleta Rusa! ${target.name} (+$shotPenalty cartas)."
            )
        }

        // Empty chamber: advance strictly in table turn order among participants (no duplicates, never activator!)
        val nextChamber = (clampedCurrent + 1).coerceAtMost((chamberCount - 1).coerceAtLeast(0))
        val idxInGroup = participants.indexOf(shooterId).coerceAtLeast(0)
        val nextShooterId = if (participants.size == 1) {
            participants.first()
        } else {
            participants[(idxInGroup + 1) % participants.size]
        }
        val nextName = state.players.find { it.id == nextShooterId }?.name ?: "Jugador"
        val msg = "Click (${clampedCurrent + 1}/$chamberCount) vacío. Sigue $nextName."
        return state.copy(
            pendingProcedure = proc.copy(
                bulletChamber = safeBullet,
                currentChamber = nextChamber,
                rouletteShooterId = nextShooterId,
                currentResponderId = nextShooterId,
                statusMessage = msg,
                actionLog = (proc.actionLog + "CÁMARA ${clampedCurrent + 1}: VACÍA → ${nextName.uppercase()}").takeLast(12)
            ),
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "RULETA",
                actorName = shooter.name,
                message = msg
            )
        )
    }

    /**
     * Registra la pulsación de un participante elegible en «El Último en decir UNO».
     * Excluye estrictamente al activador y a jugadores protegidos por Domo, ignora duplicados
     * y cierra la ronda automáticamente cuando todos responden, penalizando al ÚLTIMO (+5).
     */
    fun registerUnoResponse(state: EnCasaGameState, playerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.EL_ULTIMO || proc.revealReady) return state
        val eligible = proc.unoEligiblePlayerIds.ifEmpty {
            state.players.filter { it.id != proc.activatorPlayerId && !hasDome(state, it.id) }.map { it.id }
        }
        if (eligible.isEmpty()) {
            val cleared = state.copy(
                pendingProcedure = null,
                procedureRevealedForId = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "El Último: todos los demás están protegidos (sin castigo).",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EL ÚLTIMO",
                    actorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Mesa",
                    message = "Todos los demás jugadores estaban protegidos por Domo."
                )
            )
            return checkVictoryOrAdvance(cleared, proc.activatorPlayerId)
        }
        if (playerId !in eligible || playerId in proc.unoResponseOrder) return state

        val updatedOrder = proc.unoResponseOrder + playerId
        val winnerId = proc.unoWinnerPlayerId ?: playerId
        val responderName = state.players.find { it.id == playerId }?.name ?: "Jugador"

        if (updatedOrder.size < eligible.size) {
            val waitingCount = eligible.size - updatedOrder.size
            return state.copy(
                pendingProcedure = proc.copy(
                    unoWinnerPlayerId = winnerId,
                    unoResponseOrder = updatedOrder,
                    statusMessage = "$responderName pulsó ¡UNO! ($waitingCount pendiente${if (waitingCount == 1) "" else "s"}).",
                    actionLog = (proc.actionLog + "${updatedOrder.size}. ${responderName.uppercase()} DIJO ¡UNO!").takeLast(12)
                )
            )
        }

        // All eligible participants have responded -> IMMEDIATELY penalize the LAST responder (+5) and continue!
        val lastPlayerId = updatedOrder.last()
        val lastName = state.players.find { it.id == lastPlayerId }?.name ?: "Jugador"
        val winnerName = state.players.find { it.id == winnerId }?.name ?: "Jugador"
        val unoPenalty = customInt(state, SkillId.EL_ULTIMO, 5, 1, 12) { it.penaltyCards }
        val afterDraw = drawCardsForPlayer(
            state = state,
            playerId = lastPlayerId,
            count = unoPenalty,
            category = EffectCategory.CASTIGO,
            reason = "El Último (último en pulsar ¡UNO!)"
        )
        if (afterDraw.phase == GamePhase.FINISHED) return afterDraw
        val orderText = updatedOrder.mapIndexed { idx, pid ->
            val n = afterDraw.players.find { it.id == pid }?.name ?: pid
            "${idx + 1}. $n"
        }.joinToString(" · ")
        val summary = if (eligible.size == 1) {
            "El Último: $lastName recibe +$unoPenalty cartas automáticamente."
        } else {
            "El Último: 1.º $winnerName · Último: $lastName (+$unoPenalty cartas)"
        }
        val cleared = afterDraw.copy(
            pendingProcedure = null,
            procedureRevealedForId = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = summary,
            history = afterDraw.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = afterDraw.turnNumber,
                category = "EL ÚLTIMO",
                actorName = lastName,
                message = "$summary ($orderText)"
            )
        )
        return checkVictoryOrAdvance(cleared, proc.activatorPlayerId)
    }

    fun resolveElUltimo(state: EnCasaGameState, lastPlayerId: String, winnerPlayerId: String? = null): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.EL_ULTIMO || proc.revealReady) return state
        val target = state.players.find { it.id == lastPlayerId } ?: return state
        val isExempt = target.id == proc.activatorPlayerId || proc.unoExemptPlayerId == target.id || hasDome(state, target.id)
        val winnerLabel = winnerPlayerId?.let { id -> state.players.find { it.id == id }?.name }
        val after = if (isExempt) {
            state.copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "${target.name} está exento en ¡UNO! y evita las 5 cartas.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EL ÚLTIMO",
                    actorName = target.name,
                    message = "${target.name} estuvo exento de la penalización de ¡UNO!."
                )
            )
        } else {
            val winnerPrefix = if (winnerLabel != null) "$winnerLabel gritó ¡UNO! primero. " else ""
            drawCardsForPlayer(
                state = state,
                playerId = lastPlayerId,
                count = 5,
                category = EffectCategory.CASTIGO,
                reason = "El Último (perdió la carrera de ¡UNO!)"
            ).copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "${winnerPrefix}${target.name} fue el último en gritar ¡UNO! y roba 5 cartas."
            )
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    fun submitQuienDaMas(
        state: EnCasaGameState,
        playerId: String,
        cardIds: List<String>,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.QUIEN_DA_MAS || proc.revealReady) return state
        if (playerId !in proc.pendingPlayerIds || playerId in proc.secretChoices) return state
        val player = state.players.find { it.id == playerId } ?: return state
        val numericInHand = player.hand.filter { it.kind == CardKind.NUMERIC && !state.isCardLocked(it.id) }
        val lockedQuota = proc.quienDaMasQuota
        val maxAllowed = lockedQuota ?: 3
        val required = minOf(maxAllowed, numericInHand.size)
        val validIds = cardIds
            .distinct()
            .filter { id -> numericInHand.any { it.id == id } }
            .take(required)

        // Enforce exact required count matching the locked quota (or all numeric if player holds fewer)
        if (validIds.size < required) {
            return state.copy(
                lastEffectBanner = "${player.name} debe seleccionar exactamente $required carta(s) numérica(s)."
            )
        }

        // First/activator player locks the match round quota (1, 2, or 3) so everyone matches it!
        val nextQuota = lockedQuota ?: validIds.size.takeIf { it > 0 }

        // Escrow in secretChoices ONLY — do NOT remove cards from hand yet (no temporary victory!)
        val encoded = validIds.joinToString(",")
        val updatedChoices = proc.secretChoices + (playerId to encoded)
        val remaining = proc.pendingPlayerIds.filterNot { it in updatedChoices.keys }
        val quotaNote = if (lockedQuota == null && nextQuota != null) " · Cuota fijada: $nextQuota" else ""
        val progressLine = "${player.name.uppercase()} CONFIRMÓ SU APORTACIÓN SECRETA (${updatedChoices.size}/${proc.pendingPlayerIds.size})$quotaNote"

        if (remaining.isNotEmpty()) {
            val nextResponderId = remaining.first()
            val nextName = state.players.find { it.id == nextResponderId }?.name ?: "Jugador"
            val interim = state.copy(
                procedureRevealedForId = null,
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    quienDaMasQuota = nextQuota,
                    currentResponderId = nextResponderId,
                    actionLog = (proc.actionLog + progressLine + "AHORA DEBE ELEGIR ${nextName.uppercase()}").takeLast(12)
                )
            )
            return prepareQuienDaMasResponder(interim, nextResponderId, random)
        }

        // ALL participants submitted -> Simultaneous reveal & sum calculation (activator subtracts 1!)
        val playerCards = mutableMapOf<String, List<ArcanaCard>>()
        val scores = mutableMapOf<String, Int>()
        val activatorDeduction = customInt(state, SkillId.QUIEN_DA_MAS, 1, 0, 5) { it.penaltyCards }
        for (p in state.players) {
            val ids = updatedChoices[p.id]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
            val cards = ids.mapNotNull { id -> p.hand.firstOrNull { it.id == id && it.kind == CardKind.NUMERIC } }
            playerCards[p.id] = cards
            val rawSum = cards.sumOf { it.number ?: 0 }
            val adjusted = if (p.id == proc.activatorPlayerId) rawSum - activatorDeduction else rawSum
            scores[p.id] = adjusted
        }

        val maxScore = scores.values.maxOrNull() ?: 0
        val highestScorers = scores.filterValues { it == maxScore }.keys.toList()
        val allPotCount = playerCards.values.sumOf { it.size }

        val working = if (highestScorers.size == 1) {
            val loserId = highestScorers.first()
            val loserName = state.players.find { it.id == loserId }?.name ?: "Jugador"
            val loserProtected = hasDome(state, loserId)
            val allPotCards = playerCards.values.flatten()

            val updatedPlayers = if (loserProtected) {
                state.players
            } else {
                state.players.map { p ->
                    val kept = p.hand.filterNot { c -> allPotCards.any { it.id == c.id } }
                    if (p.id == loserId) p.copy(hand = kept + allPotCards)
                    else p.copy(hand = kept)
                }
            }

            val summary = if (loserProtected) {
                "$loserName ($maxScore) protegido · Todos recuperan"
            } else {
                "$loserName ($maxScore) recibe ${allPotCards.size} cartas"
            }
            state.copy(
                players = updatedPlayers,
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    revealReady = true,
                    revealSummary = summary,
                    penalizedPlayerIds = if (loserProtected) emptyList() else listOf(loserId),
                    quienDaMasPotCount = allPotCards.size,
                    quienDaMasScores = scores,
                    step = 2,
                    actionLog = (proc.actionLog + summary.uppercase()).takeLast(12)
                ),
                lastEffectBanner = "Quién Da Más: $summary"
            )
        } else {
            val tiedNames = highestScorers.mapNotNull { id -> state.players.find { it.id == id }?.name }.joinToString(", ")
            val summary = "Empate $maxScore ($tiedNames) · Recuperan sus cartas"
            state.copy(
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    revealReady = true,
                    revealSummary = summary,
                    quienDaMasPotCount = allPotCount,
                    quienDaMasScores = scores,
                    step = 2,
                    tiedPlayerIds = highestScorers,
                    actionLog = (proc.actionLog + summary.uppercase()).takeLast(12)
                ),
                lastEffectBanner = "Quién Da Más: $summary"
            )
        }
        // IMPORTANT: NEVER declare victory here — wait until acknowledgeProcedureReveal finishes!
        return working
    }

    fun submitMentiraSetup(
        state: EnCasaGameState,
        targetPlayerId: String,
        color: CardColor,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.LA_ULTIMA_MENTIRA || proc.step != 0 || proc.revealReady) return state
        if (color !in CardColor.PLAYABLE_COLORS) return state
        if (targetPlayerId == proc.activatorPlayerId) return state
        val activatorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Activador"
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        val unlockedCount = target.hand.count { !state.isCardLocked(it.id) }
        if (unlockedCount == 0) {
            return state.copy(
                pendingProcedure = proc.copy(
                    targetPlayerId = targetPlayerId,
                    selectedColor = color,
                    drawnMentiraCardId = null,
                    claimedColor = null,
                    claimedHasColor = false,
                    currentResponderId = proc.activatorPlayerId,
                    step = 3,
                    statusMessage = "${target.name} no tiene cartas desbloqueadas para elegir. $activatorName decide: ¿Aceptar o Acusar?",
                    actionLog = (proc.actionLog +
                        "${activatorName.uppercase()} DESAFIÓ A ${target.name.uppercase()}: «SACA UNA CARTA ${color.label.uppercase()}»" +
                        "${target.name.uppercase()} NO TIENE CARTAS DISPONIBLES").takeLast(12)
                ),
                lastEffectBanner = "La Última Mentira: $activatorName pidió ${color.label} a ${target.name}."
            )
        }
        return state.copy(
            pendingProcedure = proc.copy(
                targetPlayerId = targetPlayerId,
                selectedColor = color,
                drawnMentiraCardId = null,
                claimedColor = null,
                claimedHasColor = null,
                chosenCardIds = emptyList(),
                currentResponderId = targetPlayerId,
                step = 1,
                statusMessage = "$activatorName pidió a ${target.name}: «Saca una carta ${color.label}». ${target.name} debe elegir 1 carta en secreto de su mano.",
                actionLog = (proc.actionLog +
                    "${activatorName.uppercase()} DESAFIÓ A ${target.name.uppercase()}: «SACA UNA CARTA ${color.label.uppercase()}»").takeLast(12)
            ),
            lastEffectBanner = "La Última Mentira: $activatorName desafió a ${target.name} (${color.label})."
        )
    }

    /**
     * Fase 3: El participante elige en secreto 1 carta desbloqueada de su propia mano.
     * Nunca se expone la identidad ni el color en mensajes, logs ni historial antes de la revelación.
     */
    fun submitMentiraSelectCard(state: EnCasaGameState, cardId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.LA_ULTIMA_MENTIRA || proc.step != 1 || proc.revealReady) return state
        val target = state.players.find { it.id == proc.targetPlayerId } ?: return state
        val chosen = target.hand.firstOrNull { it.id == cardId && !state.isCardLocked(it.id) } ?: return state
        return state.copy(
            pendingProcedure = proc.copy(
                drawnMentiraCardId = chosen.id,
                currentResponderId = target.id,
                step = 2,
                statusMessage = "${target.name} seleccionó una carta en secreto. Ahora debe declarar qué color sacó.",
                actionLog = (proc.actionLog + "${target.name.uppercase()} ELIGIÓ UNA CARTA EN SECRETO").takeLast(12)
            )
        )
    }

    /**
     * Fase 4: El participante declara libremente el color que supuestamente seleccionó.
     * Permite decir la verdad o mentir sin revelar si coincide con la carta real.
     */
    fun submitMentiraDeclareColor(state: EnCasaGameState, declaredColor: CardColor): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.LA_ULTIMA_MENTIRA || proc.step != 2 || proc.revealReady) return state
        val target = state.players.find { it.id == proc.targetPlayerId } ?: return state
        val activatorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Activador"
        return state.copy(
            pendingProcedure = proc.copy(
                claimedColor = declaredColor,
                claimedHasColor = (declaredColor == proc.selectedColor),
                currentResponderId = proc.activatorPlayerId,
                step = 3,
                statusMessage = "${target.name} declaró: «Saqué una carta ${declaredColor.label}». ¿$activatorName acepta o acusa de mentira?",
                actionLog = (proc.actionLog +
                    "${target.name.uppercase()} DECLARÓ: «SAQUÉ UNA CARTA ${declaredColor.label.uppercase()}»" +
                    "${activatorName.uppercase()} DEBE ACEPTAR O ACUSAR").takeLast(12)
            ),
            lastEffectBanner = "La Última Mentira: ${target.name} declaró ${declaredColor.label}."
        )
    }

    /** Declaración oficial: «Sí, saqué la que me pediste» o «No, saqué otra». */
    fun submitMentiraClaim(state: EnCasaGameState, claimedHas: Boolean): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.LA_ULTIMA_MENTIRA || proc.revealReady) return state
        val target = state.players.find { it.id == proc.targetPlayerId } ?: return state
        val activatorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Activador"
        val requested = proc.selectedColor ?: CardColor.ROJO
        val atDeclare = if (proc.step == 1) {
            val fallbackCard = target.hand.firstOrNull { !state.isCardLocked(it.id) }
            if (fallbackCard != null) submitMentiraSelectCard(state, fallbackCard.id) else state.copy(pendingProcedure = proc.copy(step = 2))
        } else state
        val readyProc = atDeclare.pendingProcedure ?: return state
        if (readyProc.step != 2 || readyProc.revealReady) return state
        val claimPhrase = if (claimedHas) "Sí, saqué la que me pediste" else "No, saqué otra"
        return atDeclare.copy(
            pendingProcedure = readyProc.copy(
                claimedColor = if (claimedHas) requested else null,
                claimedHasColor = claimedHas,
                currentResponderId = readyProc.activatorPlayerId,
                step = 3,
                statusMessage = "${target.name} declaró: «$claimPhrase». ¿$activatorName acepta o acusa de mentira?",
                actionLog = (readyProc.actionLog +
                    "${target.name.uppercase()} DECLARÓ: «${claimPhrase.uppercase()}»" +
                    "${activatorName.uppercase()} DEBE ACEPTAR O ACUSAR").takeLast(12)
            ),
            lastEffectBanner = "La Última Mentira: ${target.name} dijo «$claimPhrase»."
        )
    }

    /**
     * Fases 5 y 6: El retador elige Aceptar (true) o Acusar de mentira (false).
     * La resolución compara la carta real seleccionada en secreto contra la declaración
     * binaria («Sí, saqué la que me pediste» / «No, saqué otra») o el color declarado heredado.
     * Consecuencias oficiales conservadas: acierto -> desafiado roba +8; fallo -> retador roba +2.
     */
    fun resolveLaUltimaMentira(state: EnCasaGameState, activatorBelievesTruth: Boolean): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.LA_ULTIMA_MENTIRA || (proc.step != 2 && proc.step != 3) || proc.revealReady) return state
        val activatorName = state.players.find { it.id == proc.activatorPlayerId }?.name ?: "Activador"
        val target = state.players.find { it.id == proc.targetPlayerId } ?: return state
        val requestedColor = proc.selectedColor ?: CardColor.ROJO
        val selectedCard = target.hand.firstOrNull { it.id == proc.drawnMentiraCardId }
        val actualColor: CardColor? = selectedCard?.let { it.color ?: CardColor.NEGRO }
        val declaredColor = proc.claimedColor ?: if (proc.claimedHasColor == true) requestedColor else null

        val targetToldTruth = when {
            selectedCard != null && proc.claimedColor != null -> proc.claimedColor == actualColor
            selectedCard != null && proc.claimedHasColor != null -> (actualColor == requestedColor) == proc.claimedHasColor
            else -> proc.claimedHasColor == false
        }
        val activatorCorrect = (activatorBelievesTruth == targetToldTruth)
        val decisionText = if (activatorBelievesTruth) "Aceptó la declaración" else "Acusó de mentira"
        val verdictText = when {
            !activatorBelievesTruth && activatorCorrect -> "Acusación correcta: ${target.name} mintió."
            !activatorBelievesTruth && !activatorCorrect -> "Acusación incorrecta: ${target.name} dijo la verdad."
            activatorBelievesTruth && activatorCorrect -> "$activatorName acertó al creer a ${target.name}."
            else -> "$activatorName confió en un engaño de ${target.name}."
        }
        val cardDesc = selectedCard?.shortLabel() ?: "ninguna carta"

        val hitPenalty = customInt(state, SkillId.LA_ULTIMA_MENTIRA, DEFAULT_MENTIRA_PENALTY, 1, 15) { it.penaltyCards }
        val missPenalty = customInt(state, SkillId.LA_ULTIMA_MENTIRA, 2, 1, 10) { it.secondaryPenaltyCards }
        val (punishedId, penaltyCount, msg) = if (activatorCorrect) {
            Triple(
                target.id,
                hitPenalty,
                "$verdictText ${target.name} roba $hitPenalty cartas."
            )
        } else {
            Triple(
                proc.activatorPlayerId,
                missPenalty,
                "$verdictText $activatorName roba $missPenalty cartas."
            )
        }

        val working = drawCardsForPlayer(
            state = state,
            playerId = punishedId,
            count = penaltyCount,
            category = EffectCategory.CASTIGO,
            reason = "La Última Mentira"
        )
        val declaredDesc = when {
            proc.claimedHasColor == true -> "«Sí, saqué la que me pediste»"
            proc.claimedHasColor == false -> "«No, saqué otra»"
            declaredColor != null -> declaredColor.label
            else -> "sin declaración"
        }
        val actualDesc = actualColor?.label ?: "sin carta"
        return working.copy(
            pendingProcedure = proc.copy(
                revealReady = true,
                step = 4,
                chosenCardIds = listOfNotNull(selectedCard?.id),
                revealSummary = "Color solicitado: ${requestedColor.label}\nDeclaración: $declaredDesc\nCarta real seleccionada: $cardDesc ($actualDesc)\nDecisión: $decisionText\n\n$msg",
                actionLog = (proc.actionLog +
                    "${activatorName.uppercase()}: ${decisionText.uppercase()}" +
                    "REVELACIÓN: $cardDesc" +
                    msg).takeLast(12)
            ),
            lastEffectBanner = msg
        )
    }

    fun selectJuicioPlayers(state: EnCasaGameState, playerAId: String, playerBId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.JUICIO_FINAL || proc.step != 0 || proc.revealReady) return state
        if (playerAId == playerBId) return state
        if (state.players.none { it.id == playerAId } || state.players.none { it.id == playerBId }) return state
        val activatorName = (state.players.find { it.id == proc.activatorPlayerId }?.name ?: "JUGADOR").uppercase()
        val aName = (state.players.find { it.id == playerAId }?.name ?: "A").uppercase()
        val bName = (state.players.find { it.id == playerBId }?.name ?: "B").uppercase()
        return state.copy(
            pendingProcedure = proc.copy(
                targetPlayerId = playerAId,
                secondTargetPlayerId = playerBId,
                pendingPlayerIds = listOf(playerAId, playerBId),
                currentResponderId = playerAId,
                step = 1,
                statusMessage = "Decisión secreta: ¿Delatas o callas?",
                actionLog = (proc.actionLog + "$activatorName SOMETIÓ A JUICIO A $aName Y $bName" + "AHORA DECIDE $aName").takeLast(12)
            )
        )
    }

    fun submitJuicioChoice(state: EnCasaGameState, playerId: String, betray: Boolean): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.JUICIO_FINAL || proc.step != 1 || proc.revealReady) return state
        if (playerId !in proc.pendingPlayerIds || playerId in proc.secretChoices) return state
        val actorName = (state.players.find { it.id == playerId }?.name ?: "JUGADOR").uppercase()
        val updatedChoices = proc.secretChoices + (playerId to if (betray) "DELATAR" else "CALLAR")
        val remaining = proc.pendingPlayerIds.filterNot { it in updatedChoices.keys }
        if (remaining.isNotEmpty()) {
            val nextName = (state.players.find { it.id == remaining.first() }?.name ?: "SIGUIENTE").uppercase()
            return state.copy(
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    currentResponderId = remaining.first(),
                    actionLog = (proc.actionLog + "$actorName YA DECIDIÓ EN SECRETO" + "AHORA DECIDE $nextName").takeLast(12)
                )
            )
        }
        val aId = proc.targetPlayerId ?: return state
        val bId = proc.secondTargetPlayerId ?: return state
        val aName = state.players.find { it.id == aId }?.name ?: "A"
        val bName = state.players.find { it.id == bId }?.name ?: "B"
        val aBetray = updatedChoices[aId] == "DELATAR"
        val bBetray = updatedChoices[bId] == "DELATAR"

        var working = state
        val orderedPairIds = orderPlayerIdsByTurn(
            state = state,
            targetIds = listOf(aId, bId),
            startAfterPlayerId = proc.activatorPlayerId
        ).ifEmpty { listOf(aId, bId) }
        val bothSilentCards = customInt(state, SkillId.JUICIO_FINAL, 1, 0, 6) { it.penaltyCards }
        val betrayedCards = customInt(state, SkillId.JUICIO_FINAL, 4, 1, 12) { it.secondaryPenaltyCards }
        val bothBetrayCards = customInt(state, SkillId.JUICIO_FINAL, 6, 1, 15) { it.tertiaryPenaltyCards }
        val summary = when {
            !aBetray && !bBetray -> {
                for (pid in orderedPairIds) {
                    if (bothSilentCards > 0) {
                        working = drawCardsForPlayer(working, pid, bothSilentCards, EffectCategory.CASTIGO, "Juicio Final")
                    }
                }
                "Ninguno delató: $aName y $bName reciben $bothSilentCards carta(s) cada uno."
            }
            aBetray && bBetray -> {
                for (pid in orderedPairIds) {
                    working = drawCardsForPlayer(working, pid, bothBetrayCards, EffectCategory.CASTIGO, "Juicio Final")
                }
                "Ambos delataron: $aName y $bName reciben $bothBetrayCards cartas cada uno."
            }
            aBetray -> {
                working = drawCardsForPlayer(working, bId, betrayedCards, EffectCategory.CASTIGO, "Juicio Final")
                "$aName delató a $bName: $bName recibe $betrayedCards cartas."
            }
            else -> {
                working = drawCardsForPlayer(working, aId, betrayedCards, EffectCategory.CASTIGO, "Juicio Final")
                "$bName delató a $aName: $aName recibe $betrayedCards cartas."
            }
        }
        return working.copy(
            pendingProcedure = proc.copy(
                secretChoices = updatedChoices,
                revealReady = true,
                revealSummary = summary,
                step = 2,
                actionLog = (proc.actionLog + "$actorName YA DECIDIÓ EN SECRETO" + summary.uppercase()).takeLast(12)
            ),
            lastEffectBanner = summary
        )
    }

    fun resolveDomoImpenetrable(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.DOMO_IMPENETRABLE) return state
        // Rule fix: Domo Impenetrable ALWAYS applies exclusively to the activator!
        val selfId = proc.activatorPlayerId
        val activator = state.players.find { it.id == selfId } ?: return state
        val domeTurns = customDuration(state, SkillId.DOMO_IMPENETRABLE, 6)
        val eff = ActiveEffect(
            id = nextId("eff"),
            type = ActiveEffectType.DOMO_IMPENETRABLE,
            sourcePlayerId = selfId,
            targetPlayerId = selfId,
            remainingTurns = domeTurns,
            initialTurns = domeTurns,
            startsOnNextPlayer = true,
            pendingStartTick = true,
            durationMode = DurationMode.SEQUENTIAL,
            note = "Protección exclusiva de ${activator.name} (bloquea negativos/ataques/castigos)"
        )
        val after = state.copy(
            activeEffects = state.activeEffects + eff,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = "Domo Impenetrable protege exclusivamente a ${activator.name} durante $domeTurns turnos secuenciales.",
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "DOMO",
                actorName = activator.name,
                message = "Activó Domo Impenetrable exclusivamente sobre sí mismo durante $domeTurns turnos secuenciales."
            )
        )
        return checkVictoryOrAdvance(after, selfId)
    }

    fun startGolpeEnCadena(state: EnCasaGameState, direction: TurnDirection): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.GOLPE_EN_CADENA || proc.step != 0 || proc.revealReady) return state
        if (state.players.isEmpty()) return state
        val actIdx = state.players.indexOfFirst { it.id == proc.activatorPlayerId }
        if (actIdx < 0) return state
        val firstIdx = nextIndex(actIdx, direction, state.players.size)
        val first = state.players[firstIdx]
        val startPenalty = customInt(state, SkillId.GOLPE_EN_CADENA, 3, 1, 8) { it.penaltyCards }
        val stepAdd = customInt(state, SkillId.GOLPE_EN_CADENA, 2, 1, 6) { it.secondaryPenaltyCards }
        return state.copy(
            pendingProcedure = proc.copy(
                selectedDirection = direction,
                chainCurrentIndex = firstIdx,
                currentResponderId = first.id,
                chainPenalty = startPenalty,
                step = 1,
                statusMessage = "${first.name}: ¿Aceptar +$startPenalty cartas o pasar (+$stepAdd)?"
            )
        )
    }

    fun stepGolpeEnCadena(state: EnCasaGameState, acceptPenalty: Boolean): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.GOLPE_EN_CADENA || proc.step != 1 || proc.revealReady) return state
        val current = state.players.getOrNull(proc.chainCurrentIndex) ?: return state
        val stepAdd = customInt(state, SkillId.GOLPE_EN_CADENA, 2, 1, 6) { it.secondaryPenaltyCards }
        val onlyAcceptor = customBool(state, SkillId.GOLPE_EN_CADENA, false) { it.allowOptionToggle }
        if (acceptPenalty) {
            val allAffected = if (onlyAcceptor) listOf(current.id) else proc.chainPassedPlayerIds + current.id
            var working = state
            for (pid in allAffected) {
                working = drawCardsForPlayer(
                    state = working,
                    playerId = pid,
                    count = proc.chainPenalty,
                    category = EffectCategory.CASTIGO,
                    reason = "Golpe en Cadena (final ${proc.chainPenalty})"
                )
            }
            val names = allAffected.mapNotNull { id -> state.players.find { it.id == id }?.name }.joinToString(", ")
            return working.copy(
                pendingProcedure = proc.copy(
                    revealReady = true,
                    step = 2,
                    revealSummary = "${current.name} aceptó ${proc.chainPenalty} cartas. Afectados (${proc.chainPenalty}): $names."
                ),
                lastEffectBanner = "Golpe en Cadena: $names reciben ${proc.chainPenalty} cartas."
            )
        } else {
            val passed = proc.chainPassedPlayerIds + current.id
            // Prevent infinite chains: if everyone else already passed, apply final penalty to all passers!
            val maxPassers = state.players.size - 1
            if (passed.size >= maxPassers) {
                var working = state
                for (pid in passed) {
                    if (working.phase == GamePhase.FINISHED) break
                    working = drawCardsForPlayer(
                        state = working,
                        playerId = pid,
                        count = proc.chainPenalty,
                        category = EffectCategory.CASTIGO,
                        reason = "Golpe en Cadena (todos pasaron: ${proc.chainPenalty})"
                    )
                }
                if (working.phase == GamePhase.FINISHED) return working
                val names = passed.mapNotNull { id -> state.players.find { it.id == id }?.name }.joinToString(", ")
                return working.copy(
                    pendingProcedure = proc.copy(
                        chainPassedPlayerIds = passed,
                        revealReady = true,
                        step = 2,
                        revealSummary = "Todos los demás pasaron. Castigo final de ${proc.chainPenalty} cartas aplicado a: $names."
                    ),
                    lastEffectBanner = "Golpe en Cadena: $names reciben ${proc.chainPenalty} cartas."
                )
            }
            val dir = proc.selectedDirection ?: state.direction
            val nextIdx = nextIndex(proc.chainCurrentIndex, dir, state.players.size)
            val nextPlayer = state.players[nextIdx]
            val nextPenalty = proc.chainPenalty + stepAdd
            return state.copy(
                pendingProcedure = proc.copy(
                    chainPassedPlayerIds = passed,
                    chainCurrentIndex = nextIdx,
                    currentResponderId = nextPlayer.id,
                    chainPenalty = nextPenalty,
                    statusMessage = "${current.name} pasó. ${nextPlayer.name}: ¿Aceptar +$nextPenalty o pasar (+${nextPenalty + stepAdd})?"
                )
            )
        }
    }

    fun submitElMasAmadoVote(state: EnCasaGameState, voterId: String, candidateId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.EL_MAS_AMADO || proc.revealReady) return state
        if (voterId !in proc.pendingPlayerIds || voterId in proc.secretChoices) return state
        if (state.players.none { it.id == candidateId }) return state
        val voterName = (state.players.find { it.id == voterId }?.name ?: "JUGADOR").uppercase()
        val updatedVotes = proc.secretChoices + (voterId to candidateId)
        val remaining = proc.pendingPlayerIds.filterNot { it in updatedVotes.keys }
        if (remaining.isNotEmpty()) {
            val nextName = (state.players.find { it.id == remaining.first() }?.name ?: "SIGUIENTE").uppercase()
            return state.copy(
                pendingProcedure = proc.copy(
                    secretChoices = updatedVotes,
                    currentResponderId = remaining.first(),
                    actionLog = (proc.actionLog + "$voterName YA VOTÓ (${updatedVotes.size}/${proc.pendingPlayerIds.size})" + "AHORA VOTA $nextName").takeLast(12)
                )
            )
        }
        val counts = updatedVotes.values.groupingBy { it }.eachCount()
        val maxVotes = counts.values.maxOrNull() ?: 0
        val leaders = counts.filterValues { it == maxVotes }.keys.toList()
        val voteLines = counts.entries.joinToString("\n") { (pid, c) ->
            "${state.players.find { it.id == pid }?.name ?: pid}: $c voto(s)"
        }

        val perPlayerReward = customInt(state, SkillId.EL_MAS_AMADO, 3, 1, 8) { it.penaltyCards }
        val totalReward = perPlayerReward * state.players.size

        return when (leaders.size) {
            1 -> {
                val winnerId = leaders.first()
                val winnerName = state.players.find { it.id == winnerId }?.name ?: "Jugador"
                val beforeHand = state.players.find { it.id == winnerId }?.hand?.size ?: 0
                val after = drawCardsForPlayer(
                    state = state,
                    playerId = winnerId,
                    count = totalReward,
                    category = EffectCategory.CASTIGO,
                    reason = "El Más Amado (3×${state.players.size}=$totalReward del mazo central)",
                    triggerBloodBond = false
                )
                val drawnActual = (after.players.find { it.id == winnerId }?.hand?.size ?: beforeHand) - beforeHand
                val blockedNote = if (hasDome(state, winnerId)) {
                    "Domo Impenetrable protegió a $winnerName (0 cartas del mazo)."
                } else if (drawnActual < totalReward) {
                    "$winnerName recibió $drawnActual/$totalReward cartas del mazo central (mazo agotado)."
                } else {
                    "$winnerName recibió $drawnActual cartas del mazo central (3×${state.players.size}). Nadie perdió cartas de su mano."
                }
                after.copy(
                    pendingProcedure = proc.copy(
                        secretChoices = updatedVotes,
                        revealReady = true,
                        step = 2,
                        revealSummary = "$voteLines\n\nMás votado: $winnerName.\n$blockedNote",
                        actionLog = (proc.actionLog + "$voterName YA VOTÓ (${updatedVotes.size}/${proc.pendingPlayerIds.size})" + "MÁS VOTADO: ${winnerName.uppercase()} (+$drawnActual DEL MAZO)").takeLast(12)
                    ),
                    lastEffectBanner = "El Más Amado: $blockedNote"
                )
            }
            2 -> {
                val orderedTieIds = orderPlayerIdsByTurn(
                    state = state,
                    targetIds = leaders,
                    startAfterPlayerId = proc.activatorPlayerId
                ).ifEmpty { leaders }
                val idA = orderedTieIds[0]
                val idB = orderedTieIds[1]
                val nameA = state.players.find { it.id == idA }?.name ?: "A"
                val nameB = state.players.find { it.id == idB }?.name ?: "B"
                val half = totalReward / 2
                val otherHalf = totalReward - half
                val beforeA = state.players.find { it.id == idA }?.hand?.size ?: 0
                val beforeB = state.players.find { it.id == idB }?.hand?.size ?: 0
                var working = drawCardsForPlayer(
                    state = state,
                    playerId = idA,
                    count = half,
                    category = EffectCategory.CASTIGO,
                    reason = "El Más Amado (empate doble: $half del mazo)",
                    triggerBloodBond = false
                )
                working = drawCardsForPlayer(
                    state = working,
                    playerId = idB,
                    count = otherHalf,
                    category = EffectCategory.CASTIGO,
                    reason = "El Más Amado (empate doble: $otherHalf del mazo)",
                    triggerBloodBond = false
                )
                val drawnA = (working.players.find { it.id == idA }?.hand?.size ?: beforeA) - beforeA
                val drawnB = (working.players.find { it.id == idB }?.hand?.size ?: beforeB) - beforeB
                working.copy(
                    pendingProcedure = proc.copy(
                        secretChoices = updatedVotes,
                        revealReady = true,
                        step = 2,
                        revealSummary = "$voteLines\n\nEmpate doble entre $nameA y $nameB: $totalReward cartas del mazo divididas ($nameA +$drawnA / $nameB +$drawnB). Nadie perdió cartas de su mano.",
                        actionLog = (proc.actionLog + "$voterName YA VOTÓ (${updatedVotes.size}/${proc.pendingPlayerIds.size})" + "EMPATE DOBLE: ${nameA.uppercase()} (+$drawnA) / ${nameB.uppercase()} (+$drawnB)").takeLast(12)
                    ),
                    lastEffectBanner = "El Más Amado: empate doble ($nameA +$drawnA, $nameB +$drawnB del mazo)."
                )
            }
            else -> {
                // 3+ way tie: DO NOT invent a rule! Mark pending explicit decision.
                val names = leaders.mapNotNull { id -> state.players.find { it.id == id }?.name }.joinToString(", ")
                state.copy(
                    pendingProcedure = proc.copy(
                        secretChoices = updatedVotes,
                        revealReady = true,
                        tiedPlayerIds = leaders,
                        step = 2,
                        revealSummary = "$voteLines\n\nEmpate de ${leaders.size} jugadores ($names): sin resolución automática según las reglas. Se deja pendiente de decisión manual.",
                        actionLog = (proc.actionLog + "$voterName YA VOTÓ (${updatedVotes.size}/${proc.pendingPlayerIds.size})" + "EMPATE MÚLTIPLE: DECISIÓN MANUAL").takeLast(12)
                    ),
                    lastEffectBanner = "Empate múltiple en El Más Amado (decisión pendiente)."
                )
            }
        }
    }

    fun resolveMalaFortuna(state: EnCasaGameState, targetPlayerId: String): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.MALA_FORTUNA) return state
        if (targetPlayerId == proc.activatorPlayerId) return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        val after = if (hasDome(state, targetPlayerId)) {
            state.copy(
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Domo Impenetrable bloqueó Mala Fortuna en ${target.name}.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = target.name,
                    message = "Bloqueó Mala Fortuna."
                )
            )
        } else {
            val mfTurns = customDuration(state, SkillId.MALA_FORTUNA, 5)
            val eff = ActiveEffect(
                id = nextId("eff"),
                type = ActiveEffectType.MALA_FORTUNA,
                sourcePlayerId = proc.activatorPlayerId,
                targetPlayerId = targetPlayerId,
                remainingTurns = mfTurns,
                initialTurns = mfTurns,
                startsOnNextPlayer = true,
                pendingStartTick = true,
                durationMode = DurationMode.SEQUENTIAL,
                note = "Redirige +2 y Pierde Turno"
            )
            state.copy(
                activeEffects = state.activeEffects + eff,
                pendingProcedure = null,
                phase = GamePhase.PLAYING,
                lastEffectBanner = "Mala Fortuna aplicada a ${target.name} durante $mfTurns turnos secuenciales.",
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "EFECTO",
                    actorName = target.name,
                    message = "Mala Fortuna activa sobre ${target.name} durante $mfTurns turnos secuenciales."
                )
            )
        }
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    // ---- NEW OFFICIAL SKILLS (SLOTS 21 & 22) ----

    fun selectCadenasTarget(
        state: EnCasaGameState,
        targetPlayerId: String,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.CADENAS_PERPETUAS) return state
        val target = state.players.find { it.id == targetPlayerId } ?: return state
        val activator = state.players.find { it.id == proc.activatorPlayerId } ?: return state
        if (targetPlayerId == activator.id) return state

        if (hasDome(state, targetPlayerId)) {
            return checkVictoryOrAdvance(
                state.copy(
                    pendingProcedure = null,
                    phase = GamePhase.PLAYING,
                    lastEffectBanner = "Domo Impenetrable protegió a ${target.name} y bloqueó Cadenas Perpetuas.",
                    history = state.history + HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "DOMO",
                        actorName = target.name,
                        message = "Domo Impenetrable bloqueó Cadenas Perpetuas de ${activator.name}."
                    )
                ),
                proc.activatorPlayerId
            )
        }
        val unlocked = target.hand.filterNot { state.isCardLocked(it.id) }
        val maxLocks = customInt(state, SkillId.CADENAS_PERPETUAS, 3, 1, 6) { it.maxTargets }
        val lockCount = minOf(maxLocks, unlocked.size)
        if (lockCount == 0) {
            return checkVictoryOrAdvance(
                state.copy(
                    pendingProcedure = null,
                    phase = GamePhase.PLAYING,
                    lastEffectBanner = "${target.name} no tiene cartas disponibles para encadenar.",
                    history = state.history + HistoryEntry(
                        id = nextId("h"),
                        turnNumber = state.turnNumber,
                        category = "CADENAS",
                        actorName = activator.name,
                        message = "Intentó encadenar a ${target.name}, pero no tenía cartas disponibles."
                    )
                ),
                proc.activatorPlayerId
            )
        }
        // Rule fix: system AUTOMATICALLY picks up to 3 random unlocked cards (no player manipulation!)
        val randomPickedCards = unlocked.shuffled(random).take(lockCount)
        val chainTurns = customDuration(state, SkillId.CADENAS_PERPETUAS, 5)
        val effectId = nextId("eff")
        val eff = ActiveEffect(
            id = effectId,
            type = ActiveEffectType.CADENAS_PERPETUAS,
            sourcePlayerId = activator.id,
            targetPlayerId = target.id,
            remainingTurns = chainTurns,
            initialTurns = chainTurns,
            startsOnNextPlayer = true,
            pendingStartTick = false, // Strictly ticks when target completes their own turn (not on skipped turns!)
            durationMode = DurationMode.SEQUENTIAL,
            note = "$lockCount carta(s) encadenadas al azar"
        )
        val newLocks = randomPickedCards.map { c -> LockedCardState(cardId = c.id, ownerPlayerId = target.id, effectId = effectId) }
        val msg = "${activator.name} encadenó $lockCount carta(s) aleatoria(s) de ${target.name} durante $chainTurns turnos secuenciales."
        val after = state.copy(
            activeEffects = state.activeEffects + eff,
            lockedCards = state.lockedCards + newLocks,
            pendingProcedure = null,
            phase = GamePhase.PLAYING,
            lastEffectBanner = msg,
            history = state.history + HistoryEntry(
                id = nextId("h"),
                turnNumber = state.turnNumber,
                category = "CADENAS",
                actorName = activator.name,
                message = msg
            )
        )
        return checkVictoryOrAdvance(after, proc.activatorPlayerId)
    }

    /**
     * Kept for API compatibility: always selects up to 3 random unlocked cards instead of
     * honoring caller-supplied card IDs, ensuring zero player manipulation.
     */
    fun resolveCadenasPerpetuasLockCards(
        state: EnCasaGameState,
        @Suppress("UNUSED_PARAMETER") cardIds: List<String>,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        val targetId = proc.targetPlayerId ?: return state
        return selectCadenasTarget(state, targetId, random)
    }

    fun submitEquilibrioPerfectoChoice(
        state: EnCasaGameState,
        playerId: String,
        cardIdsToBottom: List<String>
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.EQUILIBRIO_PERFECTO || proc.revealReady) return state
        if (playerId !in proc.pendingPlayerIds || playerId in proc.secretChoices) return state
        val playerIdx = state.players.indexOfFirst { it.id == playerId }
        if (playerIdx < 0) return state
        val player = state.players[playerIdx]
        val minHand = proc.equilibriumMinHand ?: state.players.minOfOrNull { it.hand.size } ?: 0
        val unlocked = player.hand.filterNot { state.isCardLocked(it.id) }
        val excess = (player.hand.size - minHand).coerceAtLeast(0)
        val required = minOf(excess, unlocked.size)
        val validIds = cardIdsToBottom.distinct().filter { id -> unlocked.any { it.id == id } }.take(required)
        if (validIds.size != required) {
            return state.copy(lastEffectBanner = "${player.name} debe elegir exactamente $required carta(s) para devolver al fondo del mazo.")
        }

        val encoded = validIds.joinToString(",")
        val updatedChoices = proc.secretChoices + (playerId to encoded)
        val remaining = proc.pendingPlayerIds.filterNot { it in updatedChoices.keys }
        if (remaining.isNotEmpty()) {
            val nextId = remaining.first()
            val nextName = state.players.find { it.id == nextId }?.name ?: "Jugador"
            return state.copy(
                procedureRevealedForId = null,
                pendingProcedure = proc.copy(
                    secretChoices = updatedChoices,
                    currentResponderId = nextId,
                    statusMessage = "${player.name} eligió sus cartas. Ahora $nextName debe igualar a $minHand carta(s).",
                    actionLog = (proc.actionLog + "${player.name.uppercase()} ELIGIÓ (${updatedChoices.size}/${proc.pendingPlayerIds.size})").takeLast(12)
                )
            )
        }

        // Apply simultaneously: move chosen excess cards to the BOTTOM of drawPile (never destroyed or discarded!)
        val returnedAll = mutableListOf<ArcanaCard>()
        val updatedPlayers = state.players.map { p ->
            val ids = updatedChoices[p.id]?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
            if (ids.isEmpty()) p
            else {
                val moving = p.hand.filter { it.id in ids && !state.isCardLocked(it.id) }
                returnedAll.addAll(moving)
                p.copy(hand = p.hand.filterNot { c -> moving.any { it.id == c.id } })
            }
        }
        val summary = "Equilibrio Perfecto aplicado (mano mínima: $minHand).\nSe devolvieron ${returnedAll.size} carta(s) al fondo del mazo central."
        return state.copy(
            players = updatedPlayers,
            drawPile = state.drawPile + returnedAll,
            pendingProcedure = proc.copy(
                secretChoices = updatedChoices,
                revealReady = true,
                revealSummary = summary,
                step = 1,
                actionLog = (proc.actionLog + "TODAS LAS CARTAS EXCEDENTES VOLVIERON AL FONDO DEL MAZO").takeLast(12)
            ),
            lastEffectBanner = "Equilibrio Perfecto: ${returnedAll.size} carta(s) devueltas al fondo del mazo."
        )
    }

    fun resolveSacrificio(
        state: EnCasaGameState,
        sacrificedTurns: Int,
        random: Random = Random.Default
    ): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.type != PendingProcedureType.SACRIFICIO || proc.revealReady || proc.step != 0) return state
        val maxTurns = customInt(state, SkillId.SACRIFICIO, 3, 1, 5) { it.maxTargets }
        val cardsPerTurn = customInt(state, SkillId.SACRIFICIO, 2, 1, 5) { it.penaltyCards }
        val turns = sacrificedTurns.coerceIn(1, maxTurns)
        if (turns != sacrificedTurns) return state

        val activatorId = proc.activatorPlayerId
        val activatorName = state.players.find { it.id == activatorId }?.name ?: "Jugador"
        val cardsPerRival = turns * cardsPerTurn

        // Strict real table order & direction starting immediately after activator
        val orderedRivalIds = orderPlayerIdsByTurn(
            state = state,
            targetIds = state.players.filter { it.id != activatorId }.map { it.id },
            startAfterPlayerId = activatorId
        )

        var working = state
        val outcomeLines = mutableListOf<String>()
        val rivalTargetNames = mutableListOf<String>()
        val logEntries = proc.actionLog.toMutableList()
        logEntries += "${activatorName.uppercase()} SACRIFICA $turns TURNO(S) → +$cardsPerRival CARTA(S) POR RIVAL"

        for (rivalId in orderedRivalIds) {
            val rival = working.players.find { it.id == rivalId } ?: continue
            rivalTargetNames += rival.name
            if (working.phase == GamePhase.FINISHED) {
                outcomeLines += "${rival.name}: 0/$cardsPerRival (mazo agotado)"
                logEntries += "${rival.name.uppercase()}: 0/$cardsPerRival (MAZO AGOTADO)"
                continue
            }
            val hadDome = hasDome(working, rivalId)
            val handBefore = rival.hand.size
            // Reuse official sequential draw engine; disable Blood Bond/Mala Fortuna/Epidemia recursion
            // because Sacrificio is a standalone multi-target penalty (not a +2 card or chained draw).
            working = drawCardsForPlayer(
                state = working,
                playerId = rivalId,
                count = cardsPerRival,
                category = EffectCategory.CASTIGO,
                reason = "Sacrificio ($turns turno(s))",
                triggerBloodBond = false,
                random = random,
                redirectApplied = true,
                finishOnEmptyDeck = true,
                epidemiaPropagated = true
            )
            val handAfter = working.players.find { it.id == rivalId }?.hand?.size ?: handBefore
            val actualDrawn = (handAfter - handBefore).coerceAtLeast(0)
            val line = when {
                hadDome -> "${rival.name}: 0/$cardsPerRival (Domo)"
                actualDrawn < cardsPerRival -> "${rival.name}: $actualDrawn/$cardsPerRival (mazo agotado)"
                else -> "${rival.name}: $actualDrawn/$cardsPerRival"
            }
            outcomeLines += line
            logEntries += line.uppercase()
        }

        // Activator's voluntary sacrifice cost: NEVER blocked by activator's own Domo.
        // Activation turn does not count; skips accumulate and are consumed 1-by-1 in advanceSkippingFrozenPlayers.
        val prevSkips = working.pendingForcedSkips[activatorId] ?: 0
        val newTotalSkips = prevSkips + turns
        val summary = buildString {
            append("$activatorName sacrificó $turns próximo(s) turno(s)")
            if (prevSkips > 0) append(" (total pendiente: $newTotalSkips)")
            append(".\nCastigo: $cardsPerRival carta(s) por rival en orden de mesa.")
            if (outcomeLines.isNotEmpty()) {
                append("\n")
                append(outcomeLines.joinToString(" · "))
            }
            if (hasDome(working, activatorId)) {
                append("\n(Tu Domo no bloquea tu propio Sacrificio.)")
            }
        }
        val historyEntry = HistoryEntry(
            id = nextId("h"),
            turnNumber = working.turnNumber,
            category = "SACRIFICIO",
            actorName = activatorName,
            message = "$activatorName sacrificó $turns turno(s) → ${outcomeLines.joinToString(", ")}.",
            targetNames = rivalTargetNames,
            result = "$cardsPerRival/rival · $turns turno(s) perdido(s)",
            consequence = if (hasDome(working, activatorId)) "Coste propio aplicado pese a Domo" else "Turnos consumidos 1 a 1",
            eventKind = HistoryEventKind.SKILL_ACTIVATED
        )

        working = working.copy(
            pendingForcedSkips = working.pendingForcedSkips + (activatorId to newTotalSkips),
            pendingSkipReasons = working.pendingSkipReasons + (activatorId to "Sacrificio"),
            playerStats = PlayerTraitEngine.bumpStat(working, activatorId) { st ->
                st.copy(risksTaken = st.risksTaken + turns)
            },
            history = appendHistoryBounded(working.history, historyEntry),
            lastEffectBanner = "Sacrificio: $activatorName pierde $turns turno(s) · Rivales roban hasta $cardsPerRival carta(s)."
        )

        // If the deck exhausted mid-resolution, preserve the finished state without leaving an orphaned modal.
        if (working.phase == GamePhase.FINISHED) {
            return working.copy(pendingProcedure = null, procedureRevealedForId = null)
        }

        return working.copy(
            pendingProcedure = proc.copy(
                sacrificedTurns = turns,
                revealReady = true,
                step = 1,
                revealSummary = summary,
                actionLog = logEntries.takeLast(12)
            )
        )
    }

    fun acknowledgeProcedureReveal(state: EnCasaGameState): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        val logEntry = HistoryEntry(
            id = nextId("h"),
            turnNumber = state.turnNumber,
            category = "PROCEDIMIENTO",
            actorName = proc.skillName,
            message = proc.revealSummary.replace("\n", " · ")
        )
        // If Juicio Final needs color wheel afterwards (mandatory order!)
        if (proc.triggerColorWheelAfter) {
            return state.copy(
                history = state.history + logEntry,
                pendingColorWheelForActivatorId = null,
                pendingProcedure = PendingProcedure(
                    id = nextId("proc"),
                    type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
                    skillSlotNumber = 16,
                    skillName = "Juicio Final · Cambio de Color",
                    activatorPlayerId = proc.activatorPlayerId,
                    currentResponderId = proc.activatorPlayerId,
                    statusMessage = "Ahora elige el nuevo color activo en la rueda."
                )
            )
        }
        val cleared = state.copy(
            pendingProcedure = null,
            procedureRevealedForId = null,
            phase = GamePhase.PLAYING,
            history = state.history + logEntry
        )
        // After Quién Da Más resolves completely, check activator first and then any player who emptied legally
        val winnerCandidateId = if (proc.type == PendingProcedureType.QUIEN_DA_MAS) {
            cleared.players.firstOrNull { it.id == proc.activatorPlayerId && it.hand.isEmpty() }?.id
                ?: cleared.players.firstOrNull { it.hand.isEmpty() }?.id
                ?: proc.activatorPlayerId
        } else {
            proc.activatorPlayerId
        }
        return checkVictoryOrAdvance(cleared, winnerCandidateId)
    }

    // ---------------- TURN & COUNTER MANAGEMENT ----------------

    fun passOrEndTurn(state: EnCasaGameState, forceSystemSkip: Boolean = false): EnCasaGameState {
        val player = state.currentPlayer ?: return state
        if (state.phase != GamePhase.PLAYING) return state
        val cursedStuck = hasBeggarCurse(state, player.id) && !beggarCanStillAct(state, player.id)
        if (!forceSystemSkip && !state.canEndTurn && !cursedStuck) {
            return state.copy(
                lastEffectBanner = "Debes jugar al menos una carta válida o robar 4 cartas antes de terminar tu turno."
            )
        }
        return advanceToNextTurn(
            state.copy(
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "TURNO",
                    actorName = player.name,
                    message = "Terminó su turno."
                )
            )
        )
    }

    fun revealCurrentPlayerHand(state: EnCasaGameState): EnCasaGameState =
        state.copy(
            phase = if (state.pendingProcedure != null) GamePhase.PROCEDURE_PAUSED else GamePhase.PLAYING,
            handRevealedForCurrentPlayer = true
        )

    fun revealProcedureForResponder(state: EnCasaGameState, responderId: String): EnCasaGameState =
        state.copy(procedureRevealedForId = responderId)

    private fun checkVictoryOrAdvance(
        state: EnCasaGameState,
        actorId: String,
        skipAlreadyApplied: Boolean = false,
        random: Random = Random.Default
    ): EnCasaGameState {
        // Hard guard: NEVER declare a winner while any skill procedure is still active!
        if (state.pendingProcedure != null || state.phase == GamePhase.PROCEDURE_PAUSED) {
            return state
        }
        // Si se jugó una carta negra +2 de cambio de color, abrir siempre la rueda de color tras concluir su efecto.
        val wheelActivatorId = state.pendingColorWheelForActivatorId
        if (wheelActivatorId != null) {
            val actorName = state.players.find { it.id == wheelActivatorId }?.name ?: "Jugador"
            val topCard = state.discardPile.lastOrNull()
            val wheelProc = PendingProcedure(
                id = nextId("proc"),
                type = PendingProcedureType.CHOOSE_COLOR_WHEEL,
                skillSlotNumber = topCard?.skillSlotNumber,
                skillName = "${topCard?.skillName ?: "Carta Negra"} · Cambio de Color",
                activatorPlayerId = wheelActivatorId,
                currentResponderId = wheelActivatorId,
                statusMessage = "Elige el nuevo color que continuará la partida."
            )
            return state.copy(
                phase = GamePhase.PROCEDURE_PAUSED,
                pendingProcedure = wheelProc,
                pendingColorWheelForActivatorId = null,
                lastEffectBanner = "$actorName debe elegir el nuevo color activo tras la carta negra."
            )
        }
        val actor = state.players.find { it.id == actorId }?.takeIf { it.hand.isEmpty() }
            ?: state.players.firstOrNull { it.hand.isEmpty() }
        if (actor != null) {
            // Hard guard: NEVER declare victory if the top discarded card is the black +2 color-change card.
            if (state.discardPile.lastOrNull()?.isBlackColorChangePlusTwo == true) {
                val penalized = drawCardsForPlayer(
                    state = state,
                    playerId = actor.id,
                    count = 1,
                    category = EffectCategory.NEUTRAL,
                    reason = "No se gana con +2 negro de cambio de color",
                    random = random
                )
                return advanceToNextTurn(
                    penalized.copy(
                        lastEffectBanner = "${actor.name} no puede ganar con el +2 negro de cambio de color."
                    ),
                    extraSkip = if (skipAlreadyApplied) 1 else 0
                )
            }
            // Special 2-player Bajo Cero rule: rival cannot win while Bajo Cero is active on the other player!
            if (state.players.size == 2) {
                val other = state.players.first { it.id != actor.id }
                if (isFrozenByBajoCero(state, other.id)) {
                    return advanceToNextTurn(
                        state.copy(
                            lastEffectBanner = "${actor.name} no puede ganar aún: ${other.name} sigue bajo Bajo Cero.",
                            history = state.history + HistoryEntry(
                                id = nextId("h"),
                                turnNumber = state.turnNumber,
                                category = "BAJO CERO",
                                actorName = actor.name,
                                message = "No puede ganar mientras Bajo Cero siga activo en ${other.name}."
                            )
                        ),
                        extraSkip = if (skipAlreadyApplied) 1 else 0
                    )
                }
            }
            return state.copy(
                phase = GamePhase.FINISHED,
                winnerId = actor.id,
                finishReason = "${actor.name} jugó su última carta y ganó la partida.",
                pendingProcedure = null,
                history = state.history + HistoryEntry(
                    id = nextId("h"),
                    turnNumber = state.turnNumber,
                    category = "VICTORIA",
                    actorName = actor.name,
                    message = "¡Ganó la partida!"
                )
            )
        }
        return advanceToNextTurn(state, extraSkip = if (skipAlreadyApplied) 1 else 0)
    }

    fun advanceToNextTurn(state: EnCasaGameState, extraSkip: Int = 0): EnCasaGameState {
        if (state.phase == GamePhase.FINISHED) return state
        val expiredNow = mutableListOf<ExpiredEffectEvent>()
        val expiredEffectIds = mutableSetOf<String>()
        val justFinishedPlayerId = state.players.getOrNull(state.currentPlayerIndex)?.id

        // Dual duration engine:
        // - BAJO_CERO ticks strictly when the target actually loses a turn (handled in loop below).
        // - SEQUENTIAL effects tick ONLY when the affected player completes their own turn (skipped turns do NOT count!).
        // - UNITARY effects tick every game turn (e.g., Daltonismo Global, Color Prohibido, Epidemia).
        val tickedEffects = state.activeEffects.mapNotNull { eff ->
            when {
                eff.type == ActiveEffectType.BAJO_CERO -> eff
                eff.pendingStartTick -> eff.copy(pendingStartTick = false)
                eff.durationMode == DurationMode.SEQUENTIAL -> {
                    if (eff.targetPlayerId == justFinishedPlayerId) {
                        val nextRem = eff.remainingTurns - 1
                        if (nextRem <= 0) {
                            val tgt = state.players.find { it.id == eff.targetPlayerId }?.name
                            expiredNow.add(ExpiredEffectEvent(eff.id, eff.type.label, tgt))
                            expiredEffectIds.add(eff.id)
                            null
                        } else {
                            eff.copy(remainingTurns = nextRem)
                        }
                    } else eff
                }
                else -> {
                    val nextRem = eff.remainingTurns - 1
                    if (nextRem <= 0) {
                        val tgt = state.players.find { it.id == eff.targetPlayerId }?.name
                        expiredNow.add(ExpiredEffectEvent(eff.id, eff.type.label, tgt))
                        expiredEffectIds.add(eff.id)
                        null
                    } else {
                        eff.copy(remainingTurns = nextRem)
                    }
                }
            }
        }

        // Automatically unlock any cards whose Cadenas Perpetuas effect expired!
        val unlockedCount = state.lockedCards.count { it.effectId in expiredEffectIds }
        val remainingLocks = if (expiredEffectIds.isEmpty()) state.lockedCards
        else state.lockedCards.filterNot { it.effectId in expiredEffectIds }

        val steps = 1 + extraSkip
        var nextIdx = state.currentPlayerIndex
        repeat(steps) {
            nextIdx = nextIndex(nextIdx, state.direction, state.players.size)
        }

        var working = state.copy(
            currentPlayerIndex = nextIdx,
            turnNumber = state.turnNumber + 1,
            drawsThisTurn = 0,
            hasDrawnThisTurn = false,
            hasPlayedCardThisTurn = false,
            procedureRevealedForId = null,
            activeEffects = tickedEffects,
            lockedCards = remainingLocks,
            recentlyExpired = expiredNow,
            awaitingEndTurnConfirmation = false,
            beggarTransferPending = false
        )

        if (expiredNow.isNotEmpty()) {
            val expiredEntries = expiredNow.map {
                val unlockNote = if (it.label == "Cadenas Perpetuas" && unlockedCount > 0) {
                    " ($unlockedCount carta(s) desbloqueadas y devueltas a su mano)."
                } else "."
                HistoryEntry(
                    id = nextId("h"),
                    turnNumber = working.turnNumber,
                    category = "EXPIRA",
                    actorName = it.targetName ?: "Mesa",
                    message = "Expiró el efecto: ${it.label}$unlockNote"
                )
            }
            working = working.copy(
                history = (working.history + expiredEntries).takeLast(MAX_HISTORY_ENTRIES)
            )
        }

        // Check if next player is frozen by Bajo Cero OR owes a forced skip redirected by Mala Fortuna!
        // Both counters are strictly independent.
        var guard = 0
        while (guard < working.players.size * 2) {
            val candidate = working.players[working.currentPlayerIndex]
            val mfSkips = working.pendingForcedSkips[candidate.id] ?: 0
            if (mfSkips > 0) {
                val remainingSkips = mfSkips - 1
                val skipReason = working.pendingSkipReasons[candidate.id] ?: "Pierde Turno"
                val updatedMap = if (remainingSkips <= 0) {
                    working.pendingForcedSkips - candidate.id
                } else {
                    working.pendingForcedSkips + (candidate.id to remainingSkips)
                }
                val updatedReasons = if (remainingSkips <= 0) {
                    working.pendingSkipReasons - candidate.id
                } else {
                    working.pendingSkipReasons
                }
                working = working.copy(
                    pendingForcedSkips = updatedMap,
                    pendingSkipReasons = updatedReasons,
                    playerStats = PlayerTraitEngine.bumpStat(working, candidate.id) { it.copy(turnsSkipped = it.turnsSkipped + 1) },
                    lastEffectBanner = if (remainingSkips > 0) {
                        "${candidate.name} pierde su turno pendiente ($skipReason · le quedan $remainingSkips)."
                    } else {
                        "${candidate.name} pierde su turno pendiente ($skipReason · último pendiente)."
                    },
                    history = appendHistoryBounded(
                        working.history,
                        HistoryEntry(
                            id = nextId("h"),
                            turnNumber = working.turnNumber,
                            category = skipReason.uppercase(),
                            actorName = candidate.name,
                            message = "Perdió su turno pendiente por $skipReason (restan $remainingSkips).",
                            targetNames = listOf(candidate.name),
                            result = "Turno perdido",
                            consequence = if (remainingSkips > 0) "Le quedan $remainingSkips" else "Sin pendientes",
                            eventKind = HistoryEventKind.TURN_SKIPPED
                        )
                    ),
                    currentPlayerIndex = nextIndex(working.currentPlayerIndex, working.direction, working.players.size)
                )
                guard++
                continue
            }

            val freeze = working.activeEffects.firstOrNull {
                it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == candidate.id && it.remainingTurns > 0
            } ?: break

            val newRem = freeze.remainingTurns - 1
            val updatedEffects = working.activeEffects.mapNotNull { eff ->
                if (eff.id == freeze.id) {
                    if (newRem <= 0) null else eff.copy(remainingTurns = newRem)
                } else eff
            }
            working = working.copy(
                activeEffects = updatedEffects,
                playerStats = PlayerTraitEngine.bumpStat(working, candidate.id) {
                    it.copy(
                        frozenTurnsSpent = it.frozenTurnsSpent + 1,
                        turnsSkipped = it.turnsSkipped + 1
                    )
                },
                lastEffectBanner = if (newRem <= 0) {
                    "${candidate.name} perdió su último turno congelado y se libera del hielo."
                } else {
                    "${candidate.name} pierde su turno por Bajo Cero (restan $newRem)."
                },
                history = appendHistoryBounded(
                    working.history,
                    HistoryEntry(
                        id = nextId("h"),
                        turnNumber = working.turnNumber,
                        category = "BAJO CERO",
                        actorName = candidate.name,
                        message = if (newRem <= 0) {
                            "Perdió su 4.º turno por Bajo Cero y se descongeló."
                        } else {
                            "Perdió su turno por Bajo Cero. Restan $newRem."
                        },
                        targetNames = listOf(candidate.name),
                        result = if (newRem <= 0) "Descongelado" else "Congelado",
                        consequence = if (newRem <= 0) "Libre para su próximo turno" else "Restan $newRem turno(s) propios",
                        eventKind = if (newRem <= 0) HistoryEventKind.UNFROZEN else HistoryEventKind.FROZEN
                    )
                ),
                currentPlayerIndex = nextIndex(working.currentPlayerIndex, working.direction, working.players.size)
            )
            if (newRem <= 0) {
                working = working.copy(
                    recentlyExpired = working.recentlyExpired + ExpiredEffectEvent(freeze.id, "Bajo Cero", candidate.name)
                )
            }
            guard++
        }

        val finalPlayer = working.currentPlayer ?: return working
        val needsVeil = finalPlayer.type == PlayerType.HUMAN && working.players.count { it.type == PlayerType.HUMAN } > 1
        return working.copy(
            phase = if (needsVeil) GamePhase.AWAITING_PASS_DEVICE else GamePhase.PLAYING,
            handRevealedForCurrentPlayer = !needsVeil,
            history = if (working.history.size > MAX_HISTORY_ENTRIES) working.history.takeLast(MAX_HISTORY_ENTRIES) else working.history,
            recentlyExpired = if (working.recentlyExpired.size > 8) working.recentlyExpired.takeLast(8) else working.recentlyExpired
        )
    }

    fun nextIndex(current: Int, direction: TurnDirection, size: Int): Int =
        (current + direction.step() + size) % size
}
