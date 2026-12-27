package com.example.arcana.engine

import com.example.arcana.data.*
import kotlin.math.floor
import kotlin.random.Random

/**
 * Motor de decisiones de Bots (Fácil, Medio, Experto).
 * Reglas obligatorias:
 * - Usa EXACTAMENTE el mismo motor central (ArcanaGameEngine) que los humanos.
 * - Solo consulta SU PROPIA mano e información pública (nunca manos privadas ajenas).
 * - Resuelve turnos y procedimientos pendientes automáticamente sin bloquear la partida.
 */
object ArcanaBotEngine {

    /**
     * Evalúa el tiempo de reacción oportuno de un BOT en la carrera de ¡UNO! (`EL_ULTIMO`)
     * usando únicamente información pública del estado real de la partida.
     * - Prioriza reaccionar antes si tiene 1 carta (evitar +5), si es el último elegible pendiente
     *   o si otro participante ya pulsó ¡UNO! o está cerca de ganar.
     * - Respeta un piso mínimo justo para no anular la ventana de reacción inmediata del humano.
     */
    fun evaluateUnoReactionDelayMs(
        state: EnCasaGameState,
        bot: Player,
        random: Random = Random.Default
    ): Long {
        val proc = state.pendingProcedure
        val eligible = proc?.unoEligiblePlayerIds?.ifEmpty {
            state.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(state, it.id) }.map { it.id }
        }.orEmpty()
        val responded = proc?.unoResponseOrder.orEmpty()
        val remainingCount = eligible.count { it !in responded }

        val (baseMin, baseMax, fairFloor) = when (bot.difficulty) {
            BotDifficulty.EXPERTO -> Triple(560L, 860L, 440L)
            BotDifficulty.MEDIO -> Triple(780L, 1120L, 580L)
            BotDifficulty.FACIL -> Triple(1050L, 1450L, 760L)
        }
        var delayMs = if (baseMax > baseMin) random.nextLong(baseMin, baseMax + 1L) else baseMin

        // Hand urgency: 1 card left stays competitive without snapping instantly
        if (bot.hand.size == 1) {
            delayMs -= 100L
        } else if (bot.hand.size == 2) {
            delayMs -= 50L
        }

        // Race tension: last remaining player would immediately suffer the +5 penalty
        if (remainingCount == 1) {
            delayMs -= 100L
        }
        // Someone already called ¡UNO! -> heightened alertness
        if (responded.isNotEmpty()) {
            delayMs -= 65L
        }
        // Public threat: an opponent is down to 1-2 cards
        val minOpponentCards = state.players.filter { it.id != bot.id }.minOfOrNull { it.hand.size } ?: 7
        if (minOpponentCards <= 2) {
            delayMs -= 45L
        }

        return delayMs.coerceAtLeast(fairFloor)
    }

    /**
     * Ejecuta exactamente UNA acción atómica del bot por llamada:
     * - Si no tiene carta jugable y aún puede robar, roba UNA carta y retorna de inmediato
     *   para que la UI anime el robo y actualice el contador por completo antes del siguiente paso.
     * - Solo juega o pasa cuando ya no necesita robar más o alcanzó el límite de robo.
     */
    fun performBotTurnStep(state: EnCasaGameState, random: Random = Random.Default): EnCasaGameState {
        val bot = state.currentPlayer ?: return state
        if (bot.type != PlayerType.BOT || state.phase != GamePhase.PLAYING) return state

        val legal = bot.hand.filter { ArcanaGameEngine.canPlayCard(state, it) }
        if (legal.isNotEmpty()) {
            val chosenIds = chooseCardsToPlay(state, bot, legal, random)
            return ArcanaGameEngine.playCards(state, chosenIds, random)
        }

        // Maldición del Mendigo: respects strict 4-card hand cap and draws 1 card per step
        if (ArcanaGameEngine.hasBeggarCurse(state, bot.id)) {
            if (bot.hand.size >= DeckFactory.MAX_NORMAL_DRAW || state.drawsThisTurn >= DeckFactory.MAX_NORMAL_DRAW) {
                return ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true)
            }
            if (ArcanaGameEngine.canBeggarDrawFromDeck(state, bot.id)) {
                return ArcanaGameEngine.beggarDrawFromDeck(state, 1)
            }
            val donor = ArcanaGameEngine.beggarEligibleDonors(state, bot.id).firstOrNull()
            if (donor != null) {
                val unlocked = donor.hand.filterNot { state.isCardLocked(it.id) }
                val blindIdx = random.nextInt(unlocked.size)
                val requestedId = unlocked[blindIdx].id
                return ArcanaGameEngine.passOrEndTurn(
                    ArcanaGameEngine.beggarReceiveCard(state, donor.id, requestedId),
                    forceSystemSkip = true
                )
            }
            return ArcanaGameEngine.passOrEndTurn(state, forceSystemSkip = true)
        }

        if (state.drawsThisTurn < DeckFactory.MAX_NORMAL_DRAW && state.drawPile.size + state.discardPile.size > 1) {
            val drawn = ArcanaGameEngine.normalDraw(state, 1)
            if (drawn != state) return drawn
        }
        return ArcanaGameEngine.passOrEndTurn(state)
    }

    fun performBotTurn(state: EnCasaGameState, random: Random = Random.Default): EnCasaGameState {
        var working = state
        val startingPlayerId = state.currentPlayer?.id ?: return state
        var guard = 0
        while (guard++ < 8 &&
            working.phase == GamePhase.PLAYING &&
            working.currentPlayer?.id == startingPlayerId &&
            working.currentPlayer?.type == PlayerType.BOT
        ) {
            val next = performBotTurnStep(working, random)
            if (next == working) break
            working = next
        }
        return working
    }

    private fun chooseCardsToPlay(
        state: EnCasaGameState,
        bot: Player,
        legal: List<ArcanaCard>,
        random: Random
    ): List<String> {
        val unlockedHand = bot.hand.filterNot { state.isCardLocked(it.id) }
        val banned = ArcanaGameEngine.bannedColor(state)
        return when (bot.difficulty) {
            BotDifficulty.FACIL -> listOf(legal.random(random).id)
            BotDifficulty.MEDIO -> {
                val colorCounts = unlockedHand.mapNotNull { it.color }.groupingBy { it }.eachCount()
                val preferred = legal.maxByOrNull { card ->
                    when (card.kind) {
                        CardKind.SPECIAL -> 5
                        CardKind.SKIP, CardKind.REVERSE -> 4
                        CardKind.NUMERIC -> colorCounts[card.color] ?: 1
                    }
                } ?: legal.first()
                listOf(preferred.id)
            }
            BotDifficulty.EXPERTO -> {
                val minOpponentCards = state.players.filter { it.id != bot.id }.minOfOrNull { it.hand.size } ?: 7
                val colorCounts = unlockedHand.mapNotNull { it.color }.groupingBy { it }.eachCount()

                // Try chaining numeric cards strictly sharing the SAME NUMBER, unlocked, non-banned, starter FIRST
                val numericLegal = legal.filter { it.kind == CardKind.NUMERIC }
                if (numericLegal.isNotEmpty() && unlockedHand.size > 2) {
                    val starter = numericLegal.maxByOrNull { candidate ->
                        unlockedHand.count {
                            it.kind == CardKind.NUMERIC &&
                                it.number == candidate.number &&
                                (banned == null || it.color != banned)
                        }
                    }
                    if (starter != null) {
                        val sameNumberExtras = unlockedHand
                            .filter {
                                it.kind == CardKind.NUMERIC &&
                                    it.number == starter.number &&
                                    it.id != starter.id &&
                                    (banned == null || it.color != banned)
                            }
                            .take((unlockedHand.size - 2).coerceAtMost(3))
                        val chain = listOf(starter) + sameNumberExtras
                        if (chain.size > 1 && ArcanaGameEngine.canChainCards(state, bot, chain).first) {
                            return chain.map { it.id }
                        }
                    }
                }

                val best = legal.maxByOrNull { card ->
                    val colorScore = colorCounts[card.color] ?: 0
                    val urgencyBonus = if (minOpponentCards <= 3 && (card.kind == CardKind.SPECIAL || card.kind == CardKind.SKIP)) 10 else 0
                    val kindScore = when (card.kind) {
                        CardKind.SPECIAL -> if (minOpponentCards <= 5) 6 else 3
                        CardKind.SKIP -> 5
                        CardKind.REVERSE -> 4
                        CardKind.NUMERIC -> 2
                    }
                    kindScore + urgencyBonus + colorScore
                } ?: legal.first()
                listOf(best.id)
            }
        }
    }

    /**
     * Resuelve un paso de procedimiento cuando el participante que debe responder es un BOT.
     */
    fun resolveBotProcedureStep(state: EnCasaGameState, random: Random = Random.Default): EnCasaGameState {
        val proc = state.pendingProcedure ?: return state
        if (proc.revealReady) {
            val act = state.players.find { it.id == proc.activatorPlayerId }
            return if (act?.type == PlayerType.BOT) {
                ArcanaGameEngine.acknowledgeProcedureReveal(state)
            } else state
        }

        val responderId = proc.currentResponderId ?: return state
        val responder = state.players.find { it.id == responderId } ?: return state
        if (responder.type != PlayerType.BOT) return state

        val others = state.players.filter { it.id != responderId }
        val unprotectedOthers = others.filterNot { ArcanaGameEngine.hasDome(state, it.id) }.ifEmpty { others }
        val threat = unprotectedOthers.minByOrNull { it.hand.size } ?: others.firstOrNull() ?: return state
        val bestColor = bestColorInHand(responder, state, random)
        val unlockedOwn = responder.hand.filterNot { state.isCardLocked(it.id) }

        val result = when (proc.type) {
            PendingProcedureType.CHOOSE_COLOR_WHEEL ->
                ArcanaGameEngine.resolveColorWheel(state, bestColorInHand(responder, state, random, excludeCurrentActive = true))

            PendingProcedureType.VINCULO_DE_SANGRE -> {
                val target = if (responder.difficulty == BotDifficulty.FACIL) others.random(random) else threat
                ArcanaGameEngine.resolveVinculoDeSangre(state, target.id)
            }

            PendingProcedureType.BUSQUEDA_COLORIDA -> {
                val target = if (responder.difficulty == BotDifficulty.EXPERTO) responder else others.random(random)
                ArcanaGameEngine.resolveBusquedaColorida(state, bestColor, target.id, random)
            }

            PendingProcedureType.ROTACION_DE_MAZOS ->
                ArcanaGameEngine.resolveRotacionDeMazos(state, if (random.nextBoolean()) TurnDirection.CLOCKWISE else TurnDirection.COUNTER_CLOCKWISE)

            PendingProcedureType.DIVIDE_Y_VENCERAS -> {
                val count = floor(unlockedOwn.size / 2.0).toInt()
                val returned = if (responder.difficulty == BotDifficulty.EXPERTO) {
                    unlockedOwn.sortedByDescending { it.number ?: -1 }.take(count).map { it.id }
                } else {
                    unlockedOwn.shuffled(random).take(count).map { it.id }
                }
                ArcanaGameEngine.resolveDivideYVenceras(state, returned)
            }

            PendingProcedureType.OJO_DE_SENU -> {
                if (proc.step == 0) {
                    val targetWithUnlocked = unprotectedOthers
                        .filter { p -> p.hand.any { !state.isCardLocked(it.id) } }
                        .minByOrNull { it.hand.size } ?: threat
                    ArcanaGameEngine.selectOjoDeSenuTarget(state, targetWithUnlocked.id)
                } else {
                    val target = state.players.find { it.id == proc.targetPlayerId } ?: threat
                    val targetUnlocked = target.hand.filterNot { state.isCardLocked(it.id) }
                    val swapCount = minOf(1, targetUnlocked.size, unlockedOwn.size)
                    // Pick blind random index from target (no peeking at card values)
                    val steal = targetUnlocked.shuffled(random).take(swapCount).map { it.id }
                    val give = if (responder.difficulty == BotDifficulty.EXPERTO) {
                        unlockedOwn.sortedByDescending { it.number ?: -1 }.take(swapCount).map { it.id }
                    } else {
                        unlockedOwn.shuffled(random).take(swapCount).map { it.id }
                    }
                    ArcanaGameEngine.resolveOjoDeSenuExchange(state, steal, give)
                }
            }

            PendingProcedureType.BAJO_CERO ->
                ArcanaGameEngine.resolveBajoCero(state, threat.id)

            PendingProcedureType.MALA_SELECCION -> {
                if (proc.step == 0) {
                    ArcanaGameEngine.submitMalaSeleccionActivatorColor(state, CardColor.PLAYABLE_COLORS.random(random))
                } else {
                    // Strictly exclude black/+2, uncolored, and locked cards!
                    val validColoredCards = unlockedOwn.filter {
                        it.color != null && it.color in CardColor.PLAYABLE_COLORS
                    }
                    val choice = if (validColoredCards.isEmpty()) {
                        "NONE"
                    } else {
                        val preferredColor = CardColor.PLAYABLE_COLORS.random(random)
                        val pick = validColoredCards.firstOrNull { it.color == preferredColor }
                            ?: validColoredCards.random(random)
                        pick.id
                    }
                    ArcanaGameEngine.submitMalaSeleccionCard(state, responderId, choice)
                }
            }

            PendingProcedureType.COLOR_PROHIBIDO -> {
                val leastColor = CardColor.PLAYABLE_COLORS.minByOrNull { c -> unlockedOwn.count { it.color == c } } ?: CardColor.ROJO
                ArcanaGameEngine.resolveColorProhibido(state, leastColor)
            }

            PendingProcedureType.MEZCLA_IMPERFECTA -> {
                val totalUnlocked = state.players.sumOf { p -> p.hand.count { !state.isCardLocked(it.id) } }
                val remainder = totalUnlocked % state.players.size
                val fewer = others.take(remainder.coerceAtMost(others.size)).map { it.id }
                ArcanaGameEngine.resolveMezclaImperfecta(state, responderId, fewer, random)
            }

            PendingProcedureType.MALDICION_DEL_MENDIGO ->
                ArcanaGameEngine.resolveMaldicionDelMendigo(state, threat.id)

            PendingProcedureType.RULETA_RUSA -> {
                val nonActivator = state.players.filter { it.id != proc.activatorPlayerId }
                if (proc.step == 0) {
                    val chosen = if (nonActivator.size <= 1) {
                        nonActivator.map { it.id }
                    } else {
                        val count = when (responder.difficulty) {
                            BotDifficulty.FACIL -> nonActivator.size
                            BotDifficulty.MEDIO -> nonActivator.size
                            BotDifficulty.EXPERTO -> maxOf(1, nonActivator.size - 1)
                        }
                        nonActivator.sortedBy { it.hand.size }.take(count).map { it.id }
                    }
                    val unprotectedStarterPool = chosen.filterNot { ArcanaGameEngine.hasDome(state, it) }.ifEmpty { chosen }
                    val starter = if (responder.difficulty == BotDifficulty.FACIL) {
                        unprotectedStarterPool.random(random)
                    } else {
                        unprotectedStarterPool.minByOrNull { id -> state.players.find { it.id == id }?.hand?.size ?: 99 }
                            ?: unprotectedStarterPool.first()
                    }
                    ArcanaGameEngine.configureRoulette(state, chosen, starter)
                } else {
                    val allowed = proc.rouletteParticipantIds
                        .filter { it != proc.activatorPlayerId }
                        .ifEmpty { nonActivator.map { it.id } }
                    val targetId = if (responderId in allowed) responderId else allowed.firstOrNull() ?: return state
                    ArcanaGameEngine.fireRoulette(state, targetId)
                }
            }

            PendingProcedureType.EL_ULTIMO -> {
                val eligible = proc.unoEligiblePlayerIds.ifEmpty {
                    state.players.filter { it.id != proc.activatorPlayerId && !ArcanaGameEngine.hasDome(state, it.id) }.map { it.id }
                }
                val botResponder = eligible.firstOrNull { pid ->
                    pid !in proc.unoResponseOrder && state.players.find { it.id == pid }?.type == PlayerType.BOT
                }
                if (botResponder != null) {
                    ArcanaGameEngine.registerUnoResponse(state, botResponder)
                } else {
                    // Never tap on behalf of a human or prematurely close an active human ¡UNO! window
                    state
                }
            }

            PendingProcedureType.QUIEN_DA_MAS -> {
                val quota = proc.quienDaMasQuota ?: 3
                val numeric = unlockedOwn.filter { it.kind == CardKind.NUMERIC }
                val picks = if (responder.difficulty == BotDifficulty.EXPERTO) {
                    numeric.sortedBy { it.number ?: 9 }.take(quota)
                } else {
                    numeric.shuffled(random).take(quota)
                }
                ArcanaGameEngine.submitQuienDaMas(state, responderId, picks.map { it.id })
            }

            PendingProcedureType.LA_ULTIMA_MENTIRA -> when (proc.step) {
                0 -> {
                    val target = if (responder.difficulty == BotDifficulty.FACIL) others.random(random) else threat
                    ArcanaGameEngine.submitMentiraSetup(state, target.id, bestColor)
                }
                1 -> {
                    // Target bot never peeks at deck/drawnMentiraCardId; claims based on instinct & bluff personality
                    val bluffChance = when (responder.difficulty) {
                        BotDifficulty.FACIL -> 0.25f
                        BotDifficulty.MEDIO -> 0.40f
                        BotDifficulty.EXPERTO -> 0.50f
                    }
                    val claimsHasColor = random.nextFloat() >= bluffChance
                    ArcanaGameEngine.submitMentiraClaim(state, claimsHasColor)
                }
                else -> {
                    // Activator bot judges purely by instinct & uncertainty (NEVER inspects drawnMentiraCardId or private hands)
                    val claimedHas = proc.claimedHasColor == true
                    val suspicion = when (responder.difficulty) {
                        BotDifficulty.FACIL -> 0.45f
                        BotDifficulty.MEDIO -> if (claimedHas) 0.52f else 0.48f
                        BotDifficulty.EXPERTO -> {
                            // Slight statistical intuition: claiming to have 1 specific color from 112-card deck (~22% base) is slightly suspicious
                            if (claimedHas) 0.65f else 0.30f
                        }
                    }
                    val jitter = (random.nextFloat() - 0.5f) * 0.30f
                    val thinksTruth = (suspicion + jitter) < 0.5f
                    ArcanaGameEngine.resolveLaUltimaMentira(state, activatorBelievesTruth = thinksTruth)
                }
            }

            PendingProcedureType.JUICIO_FINAL -> {
                if (proc.step == 0) {
                    val two = unprotectedOthers.take(2)
                    if (two.size == 2) ArcanaGameEngine.selectJuicioPlayers(state, two[0].id, two[1].id)
                    else ArcanaGameEngine.selectJuicioPlayers(state, responderId, threat.id)
                } else {
                    val betrayChance = when (responder.difficulty) {
                        BotDifficulty.FACIL -> 0.30f
                        BotDifficulty.MEDIO -> 0.48f
                        BotDifficulty.EXPERTO -> 0.65f
                    }
                    ArcanaGameEngine.submitJuicioChoice(state, responderId, random.nextFloat() < betrayChance)
                }
            }

            PendingProcedureType.DOMO_IMPENETRABLE ->
                ArcanaGameEngine.resolveDomoImpenetrable(state, responderId)

            PendingProcedureType.GOLPE_EN_CADENA -> {
                if (proc.step == 0) {
                    val chosenDir = evaluateGolpeDirection(state, responder, random)
                    ArcanaGameEngine.startGolpeEnCadena(state, chosenDir)
                } else {
                    val penalty = proc.chainPenalty
                    val ownCount = responder.hand.size
                    val accept = when (responder.difficulty) {
                        BotDifficulty.FACIL -> penalty >= 5 && random.nextFloat() < 0.55f
                        BotDifficulty.MEDIO -> penalty >= 7 || (penalty >= 5 && ownCount >= 9)
                        BotDifficulty.EXPERTO -> {
                            val passersCount = proc.chainPassedPlayerIds.size
                            val nearEnd = passersCount >= state.players.size - 2
                            // Accept early if penalty is still small and several rivals will absorb it with us, or cap escalation
                            (nearEnd && penalty >= 5) || penalty >= 7 || (passersCount >= 2 && penalty == 5 && ownCount <= 5)
                        }
                    }
                    ArcanaGameEngine.stepGolpeEnCadena(state, accept)
                }
            }

            PendingProcedureType.EL_MAS_AMADO -> {
                // Independent vote using ONLY public hand sizes and threat (bots vote BEFORE humans)
                val candidates = others.filterNot { ArcanaGameEngine.hasDome(state, it.id) }.ifEmpty { others }
                val pick = when (responder.difficulty) {
                    BotDifficulty.FACIL -> candidates.random(random)
                    BotDifficulty.MEDIO -> {
                        if (random.nextFloat() < 0.7f) candidates.minByOrNull { it.hand.size } ?: threat
                        else candidates.random(random)
                    }
                    BotDifficulty.EXPERTO -> candidates.minByOrNull { it.hand.size } ?: threat
                }
                ArcanaGameEngine.submitElMasAmadoVote(state, responderId, pick.id)
            }

            PendingProcedureType.MALA_FORTUNA ->
                ArcanaGameEngine.resolveMalaFortuna(state, threat.id)

            PendingProcedureType.CADENAS_PERPETUAS -> {
                // Pick unprotected rival with the most unlocked cards; engine randomly locks up to 3!
                val target = unprotectedOthers
                    .filter { p -> p.hand.any { !state.isCardLocked(it.id) } }
                    .maxByOrNull { p -> p.hand.count { !state.isCardLocked(it.id) } }
                    ?: threat
                ArcanaGameEngine.selectCadenasTarget(state, target.id, random)
            }

            PendingProcedureType.EQUILIBRIO_PERFECTO -> {
                val minHand = proc.equilibriumMinHand ?: state.players.minOfOrNull { it.hand.size } ?: 0
                val excess = (responder.hand.size - minHand).coerceAtLeast(0)
                val returnIds = if (responder.difficulty == BotDifficulty.EXPERTO) {
                    // Return highest numeric unlocked cards to bottom of draw pile to keep versatile cards
                    unlockedOwn.sortedWith(
                        compareByDescending<ArcanaCard> { it.kind == CardKind.NUMERIC }
                            .thenByDescending { it.number ?: -1 }
                    ).take(excess).map { it.id }
                } else {
                    unlockedOwn.shuffled(random).take(excess).map { it.id }
                }
                ArcanaGameEngine.submitEquilibrioPerfectoChoice(state, responderId, returnIds)
            }

            PendingProcedureType.EPIDEMIA ->
                ArcanaGameEngine.acknowledgeProcedureReveal(
                    state.copy(pendingProcedure = proc.copy(revealReady = true, revealSummary = "${responder.name} desató Epidemia (10 turnos unitarios)."))
                )
        }

        // Anti-deadlock safeguard: if a skill validator ever rejected the bot's primary choice,
        // apply a guaranteed legal fallback so the game never stalls waiting for a bot.
        if (result != state) return result
        return when (proc.type) {
            PendingProcedureType.OJO_DE_SENU -> ArcanaGameEngine.resolveOjoDeSenuExchange(state, emptyList(), emptyList())
            PendingProcedureType.QUIEN_DA_MAS -> {
                val quota = proc.quienDaMasQuota ?: 3
                val fallback = unlockedOwn.filter { it.kind == CardKind.NUMERIC }.take(quota).map { it.id }
                ArcanaGameEngine.submitQuienDaMas(state, responderId, fallback).let { res ->
                    if (res != state) res else ArcanaGameEngine.acknowledgeProcedureReveal(
                        state.copy(pendingProcedure = proc.copy(revealReady = true, revealSummary = "${responder.name} no tenía cartas numéricas válidas."))
                    )
                }
            }
            PendingProcedureType.DIVIDE_Y_VENCERAS -> ArcanaGameEngine.resolveDivideYVenceras(state, emptyList())
            PendingProcedureType.GOLPE_EN_CADENA -> ArcanaGameEngine.stepGolpeEnCadena(state, true)
            PendingProcedureType.CHOOSE_COLOR_WHEEL -> {
                val validFallback = ArcanaGameEngine.allowedColorsForColorWheel(state.activeColor).firstOrNull() ?: CardColor.ROJO
                ArcanaGameEngine.resolveColorWheel(state, validFallback)
            }
            PendingProcedureType.MALA_SELECCION -> ArcanaGameEngine.submitMalaSeleccionCard(state, responderId, "NONE")
            PendingProcedureType.CADENAS_PERPETUAS -> {
                ArcanaGameEngine.selectCadenasTarget(state, threat.id, random)
            }
            PendingProcedureType.EQUILIBRIO_PERFECTO -> {
                val minHand = proc.equilibriumMinHand ?: 0
                val excess = (responder.hand.size - minHand).coerceAtLeast(0)
                val fallback = unlockedOwn.take(excess).map { it.id }
                ArcanaGameEngine.submitEquilibrioPerfectoChoice(state, responderId, fallback)
            }
            PendingProcedureType.EL_ULTIMO -> state
            else -> ArcanaGameEngine.acknowledgeProcedureReveal(
                state.copy(pendingProcedure = proc.copy(revealReady = true, revealSummary = "${responder.name} completó el procedimiento."))
            )
        }
    }

    private fun evaluateGolpeDirection(
        state: EnCasaGameState,
        bot: Player,
        random: Random
    ): TurnDirection {
        if (bot.difficulty == BotDifficulty.FACIL || state.players.size <= 2) {
            return if (random.nextBoolean()) TurnDirection.CLOCKWISE else TurnDirection.COUNTER_CLOCKWISE
        }
        val actIdx = state.players.indexOfFirst { it.id == bot.id }.coerceAtLeast(0)
        fun directionRiskScore(dir: TurnDirection): Double {
            var score = 0.0
            val lookahead = minOf(2, state.players.size - 1)
            var idx = actIdx
            for (step in 1..lookahead) {
                idx = ArcanaGameEngine.nextIndex(idx, dir, state.players.size)
                val p = state.players[idx]
                if (p.id == bot.id) continue
                val protectedPenalty = if (ArcanaGameEngine.hasDome(state, p.id)) -10.0 else 0.0
                val lowHandThreat = (12 - p.hand.size.coerceAtMost(12)).toDouble()
                val weight = if (step == 1) 1.5 else 1.0
                score += (lowHandThreat + protectedPenalty) * weight
            }
            return score
        }
        val cwScore = directionRiskScore(TurnDirection.CLOCKWISE)
        val ccwScore = directionRiskScore(TurnDirection.COUNTER_CLOCKWISE)
        return when {
            cwScore > ccwScore -> TurnDirection.CLOCKWISE
            ccwScore > cwScore -> TurnDirection.COUNTER_CLOCKWISE
            else -> if (random.nextBoolean()) TurnDirection.CLOCKWISE else TurnDirection.COUNTER_CLOCKWISE
        }
    }

    private fun bestColorInHand(
        bot: Player,
        state: EnCasaGameState,
        random: Random,
        excludeCurrentActive: Boolean = false
    ): CardColor {
        val banned = ArcanaGameEngine.bannedColor(state)
        val base = if (excludeCurrentActive) {
            ArcanaGameEngine.allowedColorsForColorWheel(state.activeColor)
        } else {
            CardColor.PLAYABLE_COLORS
        }
        val candidates = base.filter { it != banned }.ifEmpty { base }
        val unlocked = bot.hand.filterNot { state.isCardLocked(it.id) }
        return if (bot.difficulty == BotDifficulty.FACIL) {
            candidates.random(random)
        } else {
            candidates.maxByOrNull { c -> unlocked.count { it.color == c } } ?: candidates.first()
        }
    }
}
