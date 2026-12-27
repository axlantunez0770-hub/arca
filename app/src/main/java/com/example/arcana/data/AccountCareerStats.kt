package com.example.arcana.data

import com.squareup.moshi.JsonClass

/**
 * Resumen histórico inmutable de una partida online finalizada para la cuenta del jugador.
 * Se mantiene separado de las estadísticas temporales de una sola partida (`PlayerMatchStats`).
 */
@JsonClass(generateAdapter = true)
data class CareerMatchSummary(
    val matchId: String,
    val roomCode: String = "",
    val finishedAtMs: Long = 0L,
    val won: Boolean = false,
    val playerCount: Int = 2,
    val cardsPlayed: Int = 0,
    val skillsUsed: Int = 0,
    val turnsSurvived: Int = 0,
    val awardTitle: String = "",
    val finishReason: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "matchId" to matchId.take(80),
        "roomCode" to roomCode.take(12),
        "finishedAtMs" to finishedAtMs.coerceAtLeast(0L),
        "won" to won,
        "playerCount" to playerCount.coerceIn(2, 8),
        "cardsPlayed" to cardsPlayed.coerceAtLeast(0),
        "skillsUsed" to skillsUsed.coerceAtLeast(0),
        "turnsSurvived" to turnsSurvived.coerceAtLeast(0),
        "awardTitle" to awardTitle.take(60),
        "finishReason" to finishReason.take(160)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): CareerMatchSummary = CareerMatchSummary(
            matchId = (map["matchId"] as? String).orEmpty(),
            roomCode = (map["roomCode"] as? String).orEmpty(),
            finishedAtMs = (map["finishedAtMs"] as? Number)?.toLong() ?: 0L,
            won = (map["won"] as? Boolean) ?: false,
            playerCount = ((map["playerCount"] as? Number)?.toInt() ?: 2).coerceIn(2, 8),
            cardsPlayed = ((map["cardsPlayed"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            skillsUsed = ((map["skillsUsed"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            turnsSurvived = ((map["turnsSurvived"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            awardTitle = (map["awardTitle"] as? String).orEmpty(),
            finishReason = (map["finishReason"] as? String).orEmpty()
        )
    }
}

/**
 * Estadísticas permanentes de carrera online asociadas a la cuenta del jugador.
 * Usa `recordedMatchIds` para garantizar idempotencia (nunca duplica el mismo resultado).
 */
@JsonClass(generateAdapter = true)
data class AccountCareerStats(
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val totalCardsPlayed: Int = 0,
    val totalSkillsUsed: Int = 0,
    val totalTurnsSurvived: Int = 0,
    val recordedMatchIds: List<String> = emptyList(),
    val recentMatches: List<CareerMatchSummary> = emptyList(),
    val updatedAtMs: Long = 0L
) {
    val winRatePercent: Int
        get() = if (gamesPlayed <= 0) 0 else ((wins * 100f) / gamesPlayed).toInt().coerceIn(0, 100)

    /**
     * Registra un resultado online de forma idempotente: si `summary.matchId` ya existe
     * en `recordedMatchIds`, devuelve el estado intacto sin duplicar contadores.
     */
    fun recordMatch(summary: CareerMatchSummary, nowMs: Long = System.currentTimeMillis()): AccountCareerStats {
        if (summary.matchId.isBlank() || summary.matchId in recordedMatchIds) return this
        val nextIds = (recordedMatchIds + summary.matchId).takeLast(MAX_RECORDED_IDS)
        val nextHistory = (listOf(summary) + recentMatches.filterNot { it.matchId == summary.matchId })
            .take(MAX_RECENT_MATCHES)
        return copy(
            gamesPlayed = gamesPlayed + 1,
            wins = wins + (if (summary.won) 1 else 0),
            losses = losses + (if (summary.won) 0 else 1),
            totalCardsPlayed = totalCardsPlayed + summary.cardsPlayed.coerceAtLeast(0),
            totalSkillsUsed = totalSkillsUsed + summary.skillsUsed.coerceAtLeast(0),
            totalTurnsSurvived = totalTurnsSurvived + summary.turnsSurvived.coerceAtLeast(0),
            recordedMatchIds = nextIds,
            recentMatches = nextHistory,
            updatedAtMs = nowMs
        )
    }

    /** Combina estadísticas locales y remotas conservando los mayores acumulados y partidas únicas. */
    fun mergeWith(other: AccountCareerStats): AccountCareerStats {
        val mergedById = LinkedHashMap<String, CareerMatchSummary>()
        (recentMatches + other.recentMatches)
            .sortedByDescending { it.finishedAtMs }
            .forEach { m ->
                if (m.matchId.isNotBlank() && m.matchId !in mergedById) {
                    mergedById[m.matchId] = m
                }
            }
        val mergedIds = (recordedMatchIds + other.recordedMatchIds).distinct().takeLast(MAX_RECORDED_IDS)
        return AccountCareerStats(
            gamesPlayed = maxOf(gamesPlayed, other.gamesPlayed),
            wins = maxOf(wins, other.wins),
            losses = maxOf(losses, other.losses),
            totalCardsPlayed = maxOf(totalCardsPlayed, other.totalCardsPlayed),
            totalSkillsUsed = maxOf(totalSkillsUsed, other.totalSkillsUsed),
            totalTurnsSurvived = maxOf(totalTurnsSurvived, other.totalTurnsSurvived),
            recordedMatchIds = mergedIds,
            recentMatches = mergedById.values.take(MAX_RECENT_MATCHES),
            updatedAtMs = maxOf(updatedAtMs, other.updatedAtMs)
        )
    }

    fun toMap(): Map<String, Any> = mapOf(
        "gamesPlayed" to gamesPlayed.coerceAtLeast(0),
        "wins" to wins.coerceAtLeast(0),
        "losses" to losses.coerceAtLeast(0),
        "totalCardsPlayed" to totalCardsPlayed.coerceAtLeast(0),
        "totalSkillsUsed" to totalSkillsUsed.coerceAtLeast(0),
        "totalTurnsSurvived" to totalTurnsSurvived.coerceAtLeast(0),
        "recordedMatchIds" to recordedMatchIds.takeLast(MAX_RECORDED_IDS),
        "recentMatches" to recentMatches.take(MAX_RECENT_MATCHES).map { it.toMap() }
    )

    companion object {
        const val MAX_RECORDED_IDS = 60
        const val MAX_RECENT_MATCHES = 20

        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): AccountCareerStats {
            val ids = (map["recordedMatchIds"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val matches = (map["recentMatches"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { CareerMatchSummary.fromMap(it) }
                .orEmpty()
            return AccountCareerStats(
                gamesPlayed = ((map["gamesPlayed"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                wins = ((map["wins"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                losses = ((map["losses"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                totalCardsPlayed = ((map["totalCardsPlayed"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                totalSkillsUsed = ((map["totalSkillsUsed"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                totalTurnsSurvived = ((map["totalTurnsSurvived"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                recordedMatchIds = ids.takeLast(MAX_RECORDED_IDS),
                recentMatches = matches.take(MAX_RECENT_MATCHES),
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }
}
