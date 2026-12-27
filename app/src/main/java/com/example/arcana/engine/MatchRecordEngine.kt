package com.example.arcana.engine

import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.MatchAward
import com.example.arcana.data.Player
import com.example.arcana.data.PlayerMatchStats

/**
 * Motor puro para registrar estadísticas reales durante la partida y generar el
 * «REGISTRO DE LA PARTIDA» con exactamente UN título único por participante,
 * desempatando con métricas reales y evitando categorías sin evidencia.
 */
object MatchRecordEngine {

    private data class AwardCategory(
        val id: String,
        val title: String,
        val description: String,
        val primaryStat: (PlayerMatchStats) -> Int,
        val tieBreakStat: (PlayerMatchStats) -> Int,
        val formatStat: (Int) -> String,
        val lowerIsBetter: Boolean = false,
        val minRequired: Int = 1
    )

    private val categories: List<AwardCategory> = listOf(
        AwardCategory(
            id = "mas_ofensivo",
            title = "El Más Ofensivo",
            description = "Castigó a la mesa con ataques y robos forzados.",
            primaryStat = { it.attacksSent },
            tieBreakStat = { it.specialCardsPlayed * 2 + it.skipsSent },
            formatStat = { "$it ataque(s) lanzado(s)" }
        ),
        AwardCategory(
            id = "mas_atacado",
            title = "El Más Atacado",
            description = "Soportó la mayor presión directa de la mesa.",
            primaryStat = { it.attacksReceived },
            tieBreakStat = { it.negativeEffectsReceived + it.penaltyCardsDrawn },
            formatStat = { "$it ataque(s) recibido(s)" }
        ),
        AwardCategory(
            id = "mas_acumulador",
            title = "El Más Acumulador",
            description = "Llegó a sostener la mayor cantidad de cartas en mano.",
            primaryStat = { it.maxCardsInHand },
            tieBreakStat = { it.cardsDrawn },
            formatStat = { "Pico de $it cartas" },
            minRequired = 2
        ),
        AwardCategory(
            id = "mas_protegido",
            title = "El Más Protegido",
            description = "Bloqueó ataques enemigos gracias a sus defensas.",
            primaryStat = { it.protectionsBlocked },
            tieBreakStat = { it.turnsSurvived },
            formatStat = { "$it bloqueo(s)" }
        ),
        AwardCategory(
            id = "estratega",
            title = "El Estratega",
            description = "Aprovechó cartas especiales y combos tácticos.",
            primaryStat = { it.specialCardsPlayed + it.multiCardChainsPlayed * 2 },
            tieBreakStat = { it.cardsPlayed },
            formatStat = { "$it jugada(s) táctica(s)" }
        ),
        AwardCategory(
            id = "revolucionario",
            title = "El Revolucionario",
            description = "Alteró el ritmo de la mesa con cambios de dirección.",
            primaryStat = { it.directionChanges },
            tieBreakStat = { it.specialCardsPlayed },
            formatStat = { "$it cambio(s) de giro" }
        ),
        AwardCategory(
            id = "mas_preciso",
            title = "El Más Preciso",
            description = "Jugó con consistencia sin necesitar robar del mazo.",
            primaryStat = { it.validPlaysWithoutDraw },
            tieBreakStat = { it.cardsPlayed },
            formatStat = { "$it turno(s) limpio(s)" }
        ),
        AwardCategory(
            id = "desafortunado",
            title = "El Desafortunado",
            description = "Recibió más castigos y efectos negativos reales.",
            primaryStat = { it.penaltyCardsDrawn + it.skipsReceived + it.rouletteHits * 3 },
            tieBreakStat = { it.negativeEffectsReceived },
            formatStat = { "$it golpe(s) adverso(s)" }
        ),
        AwardCategory(
            id = "encadenado",
            title = "El Persistente",
            description = "Siguió jugando pese a bloqueos y turnos perdidos.",
            primaryStat = { it.timesLocked + it.skipsReceived },
            tieBreakStat = { it.turnsSurvived },
            formatStat = { "$it traba(s) superada(s)" }
        ),
        AwardCategory(
            id = "coleccionista",
            title = "El Buscador",
            description = "Extrajo más cartas del mazo durante el duelo.",
            primaryStat = { it.cardsDrawn },
            tieBreakStat = { it.maxCardsInHand },
            formatStat = { "$it carta(s) robada(s)" }
        ),
        AwardCategory(
            id = "superviviente",
            title = "El Superviviente",
            description = "Resistió en pie a lo largo de la partida.",
            primaryStat = { it.turnsSurvived },
            tieBreakStat = { it.cardsPlayed },
            formatStat = { "$it turno(s) jugado(s)" }
        ),
        AwardCategory(
            id = "implacable",
            title = "El Implacable",
            description = "Mantuvo un alto ritmo jugando cartas válidas.",
            primaryStat = { it.cardsPlayed },
            tieBreakStat = { it.validPlaysWithoutDraw },
            formatStat = { "$it carta(s) lanzada(s)" }
        ),
        AwardCategory(
            id = "mercader",
            title = "El Intercambiador",
            description = "Movió cartas entre jugadores mediante efectos.",
            primaryStat = { it.cardsTransferred },
            tieBreakStat = { it.specialCardsPlayed },
            formatStat = { "$it intercambio(s)" }
        )
    )

    private val fallbackTitles = listOf(
        "El Participante" to "Acompañó el duelo hasta el desenlace.",
        "El Observador" to "Se mantuvo atento a cada giro de la mesa.",
        "El Aprendiz" to "Completó su paso por la mesa ARCANA.",
        "El Guardián" to "Defendió su asiento hasta el final.",
        "El Cronista" to "Fue testigo del último movimiento.",
        "El Desafiante" to "Compitió por el control del mazo.",
        "El Equilibrista" to "Supo mantenerse en juego durante la partida.",
        "El Errante" to "Cerró la ronda listo para la revancha."
    )

    fun updateStats(
        statsMap: Map<String, PlayerMatchStats>,
        playerId: String,
        transform: (PlayerMatchStats) -> PlayerMatchStats
    ): Map<String, PlayerMatchStats> {
        if (playerId.isBlank()) return statsMap
        val current = statsMap[playerId] ?: PlayerMatchStats(playerId = playerId)
        val updated = transform(current).copy(playerId = playerId)
        return statsMap + (playerId to updated)
    }

    fun syncHandPeaks(state: EnCasaGameState): EnCasaGameState {
        var stats = state.playerStats
        for (p in state.players) {
            val cur = stats[p.id] ?: PlayerMatchStats(playerId = p.id)
            if (p.hand.size > cur.maxCardsInHand) {
                stats = stats + (p.id to cur.copy(maxCardsInHand = p.hand.size))
            }
        }
        return if (stats === state.playerStats) state else state.copy(playerStats = stats)
    }

    fun recordCardsPlayed(
        state: EnCasaGameState,
        playerId: String,
        count: Int,
        isSpecial: Boolean,
        isDirectionChange: Boolean,
        drewThisTurn: Boolean
    ): EnCasaGameState {
        val nextStats = updateStats(state.playerStats, playerId) { s ->
            s.copy(
                cardsPlayed = s.cardsPlayed + count,
                specialCardsPlayed = s.specialCardsPlayed + (if (isSpecial) 1 else 0),
                directionChanges = s.directionChanges + (if (isDirectionChange) 1 else 0),
                validPlaysWithoutDraw = s.validPlaysWithoutDraw + (if (!drewThisTurn) 1 else 0),
                multiCardChainsPlayed = s.multiCardChainsPlayed + (if (count > 1) 1 else 0)
            )
        }
        return state.copy(playerStats = nextStats)
    }

    fun recordDraw(
        state: EnCasaGameState,
        playerId: String,
        count: Int,
        isPenalty: Boolean,
        attackerId: String? = null
    ): EnCasaGameState {
        if (count <= 0) return state
        var stats = updateStats(state.playerStats, playerId) { s ->
            s.copy(
                cardsDrawn = s.cardsDrawn + count,
                penaltyCardsDrawn = s.penaltyCardsDrawn + (if (isPenalty) count else 0),
                attacksReceived = s.attacksReceived + (if (isPenalty && attackerId != null && attackerId != playerId) 1 else 0),
                negativeEffectsReceived = s.negativeEffectsReceived + (if (isPenalty) 1 else 0)
            )
        }
        if (isPenalty && attackerId != null && attackerId != playerId) {
            stats = updateStats(stats, attackerId) { s ->
                s.copy(attacksSent = s.attacksSent + 1)
            }
        }
        val handSizeAfter = state.players.firstOrNull { it.id == playerId }?.hand?.size ?: 0
        stats = updateStats(stats, playerId) { s ->
            s.copy(maxCardsInHand = maxOf(s.maxCardsInHand, handSizeAfter))
        }
        return state.copy(playerStats = stats)
    }

    fun recordProtectionBlocked(state: EnCasaGameState, playerId: String): EnCasaGameState =
        state.copy(
            playerStats = updateStats(state.playerStats, playerId) { s ->
                s.copy(protectionsBlocked = s.protectionsBlocked + 1)
            }
        )

    fun recordSkip(state: EnCasaGameState, actorId: String?, victimId: String): EnCasaGameState {
        var stats = updateStats(state.playerStats, victimId) { s ->
            s.copy(
                skipsReceived = s.skipsReceived + 1,
                attacksReceived = s.attacksReceived + (if (actorId != null && actorId != victimId) 1 else 0),
                negativeEffectsReceived = s.negativeEffectsReceived + 1
            )
        }
        if (actorId != null && actorId != victimId) {
            stats = updateStats(stats, actorId) { s ->
                s.copy(skipsSent = s.skipsSent + 1, attacksSent = s.attacksSent + 1)
            }
        }
        return state.copy(playerStats = stats)
    }

    fun recordTurnCompleted(state: EnCasaGameState, playerId: String?): EnCasaGameState {
        if (playerId.isNullOrBlank()) return state
        return state.copy(
            playerStats = updateStats(state.playerStats, playerId) { s ->
                s.copy(turnsSurvived = s.turnsSurvived + 1)
            }
        )
    }

    fun recordNegativeEffectApplied(state: EnCasaGameState, actorId: String?, targetId: String): EnCasaGameState {
        var stats = updateStats(state.playerStats, targetId) { s ->
            s.copy(
                negativeEffectsReceived = s.negativeEffectsReceived + 1,
                attacksReceived = s.attacksReceived + (if (actorId != null && actorId != targetId) 1 else 0)
            )
        }
        if (actorId != null && actorId != targetId) {
            stats = updateStats(stats, actorId) { s ->
                s.copy(attacksSent = s.attacksSent + 1)
            }
        }
        return state.copy(playerStats = stats)
    }

    fun recordCardsLocked(state: EnCasaGameState, targetId: String, lockCount: Int): EnCasaGameState =
        state.copy(
            playerStats = updateStats(state.playerStats, targetId) { s ->
                s.copy(
                    timesLocked = s.timesLocked + lockCount.coerceAtLeast(1),
                    negativeEffectsReceived = s.negativeEffectsReceived + 1
                )
            }
        )

    fun recordRouletteHit(state: EnCasaGameState, victimId: String): EnCasaGameState =
        state.copy(
            playerStats = updateStats(state.playerStats, victimId) { s ->
                s.copy(
                    rouletteHits = s.rouletteHits + 1,
                    negativeEffectsReceived = s.negativeEffectsReceived + 1
                )
            }
        )

    fun recordCardTransfer(state: EnCasaGameState, fromId: String, toId: String, count: Int): EnCasaGameState {
        var stats = updateStats(state.playerStats, fromId) { it.copy(cardsTransferred = it.cardsTransferred + count) }
        stats = updateStats(stats, toId) { it.copy(cardsTransferred = it.cardsTransferred + count) }
        return state.copy(playerStats = stats)
    }

    /**
     * Asigna exactamente UN título único a cada participante usando métricas reales.
     * - Nunca repite una misma categoría en la misma partida.
     * - Nunca asigna una categoría sin evidencia (valor < minRequired).
     * - Desempata usando métricas reales secundarias (y por orden de asiento estable si persiste).
     */
    fun buildMatchAwards(state: EnCasaGameState, winnerIds: Set<String> = emptySet()): List<MatchAward> {
        val players = state.players
        if (players.isEmpty()) return emptyList()
        val effectiveWinnerIds = winnerIds.ifEmpty {
            listOfNotNull(state.winnerId).toSet() +
                state.finalScores.filter { it.isWinner }.map { it.playerId }.toSet()
        }

        val statsByPlayer = players.associate { p ->
            p.id to (state.playerStats[p.id] ?: PlayerMatchStats(
                playerId = p.id,
                maxCardsInHand = p.hand.size
            ))
        }

        val assignedPlayers = mutableSetOf<String>()
        val usedCategories = mutableSetOf<String>()
        val awardsByPlayer = mutableMapOf<String, MatchAward>()

        // Pass 1: Assign highest-evidence unique category winner across remaining players
        for (cat in categories) {
            if (assignedPlayers.size >= players.size) break
            val candidates = players.mapIndexedNotNull { seatIdx, p ->
                if (p.id in assignedPlayers) return@mapIndexedNotNull null
                val st = statsByPlayer[p.id] ?: return@mapIndexedNotNull null
                val value = cat.primaryStat(st)
                if (value < cat.minRequired) return@mapIndexedNotNull null
                Triple(seatIdx, p, st)
            }
            if (candidates.isEmpty()) continue
            val chosen = if (cat.lowerIsBetter) {
                candidates.minWithOrNull(
                    compareBy<Triple<Int, Player, PlayerMatchStats>> { cat.primaryStat(it.third) }
                        .thenByDescending { cat.tieBreakStat(it.third) }
                        .thenBy { it.first }
                )
            } else {
                candidates.maxWithOrNull(
                    compareBy<Triple<Int, Player, PlayerMatchStats>> { cat.primaryStat(it.third) }
                        .thenBy { cat.tieBreakStat(it.third) }
                        .thenByDescending { if (it.second.id in effectiveWinnerIds) 1 else 0 }
                        .thenBy { -it.first }
                )
            } ?: continue

            val (seatIdx, player, st) = chosen
            val value = cat.primaryStat(st)
            assignedPlayers += player.id
            usedCategories += cat.id
            awardsByPlayer[player.id] = MatchAward(
                playerId = player.id,
                playerName = player.name,
                characterId = player.characterId,
                seatIndex = seatIdx,
                categoryId = cat.id,
                title = cat.title,
                description = cat.description,
                statLabel = cat.formatStat(value),
                statValue = value,
                isWinner = player.id in effectiveWinnerIds
            )
        }

        // Pass 2: Any remaining participant receives a distinct unused stat-backed category or clean fallback
        players.forEachIndexed { seatIdx, player ->
            if (player.id in assignedPlayers) return@forEachIndexed
            val st = statsByPlayer[player.id] ?: PlayerMatchStats(playerId = player.id)
            val altCat = categories
                .filter { it.id !in usedCategories && it.primaryStat(st) >= it.minRequired }
                .maxByOrNull { it.primaryStat(st) }

            if (altCat != null) {
                val valNum = altCat.primaryStat(st)
                usedCategories += altCat.id
                assignedPlayers += player.id
                awardsByPlayer[player.id] = MatchAward(
                    playerId = player.id,
                    playerName = player.name,
                    characterId = player.characterId,
                    seatIndex = seatIdx,
                    categoryId = altCat.id,
                    title = altCat.title,
                    description = altCat.description,
                    statLabel = altCat.formatStat(valNum),
                    statValue = valNum,
                    isWinner = player.id in effectiveWinnerIds
                )
            } else {
                val fallbackIdx = seatIdx % fallbackTitles.size
                val usedFallbacks = awardsByPlayer.values.map { it.title }.toSet()
                val chosenFallback = fallbackTitles.firstOrNull { it.first !in usedFallbacks }
                    ?: fallbackTitles[fallbackIdx]
                val played = st.cardsPlayed
                val label = if (played > 0) "$played carta(s) jugada(s)" else "${st.turnsSurvived} turno(s) en mesa"
                assignedPlayers += player.id
                awardsByPlayer[player.id] = MatchAward(
                    playerId = player.id,
                    playerName = player.name,
                    characterId = player.characterId,
                    seatIndex = seatIdx,
                    categoryId = "fallback_$seatIdx",
                    title = chosenFallback.first,
                    description = chosenFallback.second,
                    statLabel = label,
                    statValue = played,
                    isWinner = player.id in effectiveWinnerIds
                )
            }
        }

        return players.mapIndexedNotNull { _, p -> awardsByPlayer[p.id] }
            .sortedWith(compareByDescending<MatchAward> { it.isWinner }.thenBy { it.seatIndex })
    }
}
