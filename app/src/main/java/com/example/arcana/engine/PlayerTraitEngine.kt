package com.example.arcana.engine

import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.MatchPlayerStats
import com.example.arcana.data.Player

/**
 * Rasgos/títulos individuales de partida calculados a partir de comportamiento real.
 * Nunca se asignan al azar ni modifican estadísticas permanentes de la cuenta.
 */
enum class PlayerTraitKind(
    val title: String,
    val shortBadge: String,
    val description: String,
    val colorHex: Long
) {
    EL_ACAPARADOR(
        title = "El Acaparador",
        shortBadge = "Acaparador",
        description = "Acumuló una gran cantidad de cartas durante la partida.",
        colorHex = 0xFFFFB74D
    ),
    EL_ESTRATEGA(
        title = "El Estratega",
        shortBadge = "Estratega",
        description = "Activó habilidades de forma constante y decisiva.",
        colorHex = 0xFF7CE8FF
    ),
    EL_SUPERVIVIENTE(
        title = "El Superviviente",
        shortBadge = "Superviv.",
        description = "Bloqueó castigos o resistió los momentos más duros.",
        colorHex = 0xFF4CE09E
    ),
    EL_TEMERARIO(
        title = "El Temerario",
        shortBadge = "Temerario",
        description = "Asumió riesgos clave como duelos, ruleta o apuestas.",
        colorHex = 0xFFFF6E6E
    ),
    EL_CASTIGADO(
        title = "El Castigado",
        shortBadge = "Castigado",
        description = "Sufrió la mayor cantidad de efectos negativos y robos forzados.",
        colorHex = 0xFFE55373
    ),
    EL_INTERCAMBIADOR(
        title = "El Intercambiador",
        shortBadge = "Intercamb.",
        description = "Participó activamente en cambios de mano y rotaciones.",
        colorHex = 0xFFE07CFF
    ),
    EL_CONGELADO(
        title = "El Congelado",
        shortBadge = "Congelado",
        description = "Pasó varios turnos bajo efectos de congelación.",
        colorHex = 0xFF8BE9FF
    ),
    EL_INTOCABLE(
        title = "El Intocable",
        shortBadge = "Intocable",
        description = "Mantuvo el control recibiendo casi ningún castigo.",
        colorHex = 0xFFFFE066
    )
}

data class AssignedPlayerTrait(
    val playerId: String,
    val trait: PlayerTraitKind,
    val metricSummary: String,
    val score: Int
)

/**
 * Analizador determinista de identidad de partida.
 * - Solo asigna un rasgo si el participante tiene suficiente actividad real.
 * - Evita repetir rasgos dentro de la misma mesa cuando hay alternativas válidas.
 * - Resuelve empates de forma determinista por prioridad de rasgo y nombre.
 */
object PlayerTraitEngine {

    /**
     * Devuelve el mapa playerId -> AssignedPlayerTrait.
     * Si no hay datos suficientes para un jugador, no inventa un rasgo.
     */
    fun assignTraits(
        game: EnCasaGameState,
        isMatchFinished: Boolean = false
    ): Map<String, AssignedPlayerTrait> {
        val players = game.players
        if (players.isEmpty()) return emptyMap()

        val minActionsThreshold = if (isMatchFinished) 2 else 3
        val candidatesByPlayer = mutableMapOf<String, List<Pair<PlayerTraitKind, Pair<Int, String>>>>()

        for (p in players) {
            val st = resolveStats(game, p)
            val totalActivity = st.cardsPlayed + st.cardsDrawn + st.skillsActivated +
                st.penaltiesReceived + st.penaltiesBlocked + st.swapsParticipated +
                st.frozenTurnsSpent + st.risksTaken + st.turnsSkipped

            if (totalActivity < minActionsThreshold) continue

            val scored = mutableListOf<Pair<PlayerTraitKind, Pair<Int, String>>>()

            if (st.frozenTurnsSpent >= 2) {
                scored += PlayerTraitKind.EL_CONGELADO to (st.frozenTurnsSpent * 12 to "${st.frozenTurnsSpent} turno(s) congelado")
            }
            if (st.swapsParticipated >= 2) {
                scored += PlayerTraitKind.EL_INTERCAMBIADOR to (st.swapsParticipated * 11 to "${st.swapsParticipated} intercambio(s)")
            }
            if (st.penaltiesBlocked >= 2 || (st.penaltiesBlocked >= 1 && st.penaltiesReceived == 0 && st.cardsPlayed >= 2)) {
                val sc = st.penaltiesBlocked * 14 + (if (st.penaltiesReceived == 0) 6 else 0)
                scored += PlayerTraitKind.EL_SUPERVIVIENTE to (sc to "${st.penaltiesBlocked} castigo(s) bloqueado(s)")
            }
            if (st.risksTaken >= 2) {
                scored += PlayerTraitKind.EL_TEMERARIO to (st.risksTaken * 10 to "${st.risksTaken} riesgo(s) asumido(s)")
            }
            if (st.skillsActivated >= 2) {
                scored += PlayerTraitKind.EL_ESTRATEGA to (st.skillsActivated * 9 + st.cardsPlayed to "${st.skillsActivated} habilidad(es) activada(s)")
            }
            if (st.penaltiesReceived >= 3 || st.turnsSkipped >= 2) {
                val sc = st.penaltiesReceived * 6 + st.turnsSkipped * 9
                scored += PlayerTraitKind.EL_CASTIGADO to (sc to "${st.penaltiesReceived} castigo(s) recibidos")
            }
            if (st.maxHandSize >= 9 || st.cardsDrawn >= 6) {
                val sc = (st.maxHandSize - 5).coerceAtLeast(0) * 4 + st.cardsDrawn * 2
                scored += PlayerTraitKind.EL_ACAPARADOR to (sc to "Máx. ${st.maxHandSize} cartas · ${st.cardsDrawn} robadas")
            }
            if (isMatchFinished && st.penaltiesReceived == 0 && st.turnsSkipped == 0 && st.cardsPlayed >= 3) {
                scored += PlayerTraitKind.EL_INTOCABLE to (16 + st.cardsPlayed * 2 to "0 castigos recibidos")
            }

            if (scored.isNotEmpty()) {
                candidatesByPlayer[p.id] = scored.sortedWith(
                    compareByDescending<Pair<PlayerTraitKind, Pair<Int, String>>> { it.second.first }
                        .thenBy { it.first.ordinal }
                )
            }
        }

        // Greedy assignment ordered by highest individual conviction score to minimize duplicate traits.
        val orderedPlayers = players
            .mapNotNull { p -> candidatesByPlayer[p.id]?.let { p to it } }
            .sortedWith(
                compareByDescending<Pair<Player, List<Pair<PlayerTraitKind, Pair<Int, String>>>>> { it.second.first().second.first }
                    .thenBy { it.first.name.lowercase() }
            )

        val usedTraits = mutableSetOf<PlayerTraitKind>()
        val result = linkedMapOf<String, AssignedPlayerTrait>()

        for ((player, options) in orderedPlayers) {
            val bestUnique = options.firstOrNull { it.first !in usedTraits }
            val chosen = bestUnique ?: options.first()
            usedTraits += chosen.first
            result[player.id] = AssignedPlayerTrait(
                playerId = player.id,
                trait = chosen.first,
                metricSummary = chosen.second.second,
                score = chosen.second.first
            )
        }
        return result
    }

    /**
     * Combina estadísticas explícitas del motor con respaldo derivado del historial real
     * para partidas guardadas antes de esta actualización.
     */
    fun resolveStats(game: EnCasaGameState, player: Player): MatchPlayerStats {
        val explicit = game.playerStats[player.id]
        if (explicit != null) {
            return explicit.copy(maxHandSize = maxOf(explicit.maxHandSize, player.hand.size))
        }
        var cardsDrawn = 0
        var cardsPlayed = 0
        var skills = 0
        var penalties = 0
        var blocked = 0
        var swaps = 0
        var frozen = 0
        var risks = 0
        var skipped = 0

        for (h in game.history) {
            val isActor = h.actorName.equals(player.name, ignoreCase = true)
            val msg = h.message.lowercase()
            if (isActor) {
                when {
                    h.category == "JUGADA" -> cardsPlayed++
                    h.category == "ROBO" -> {
                        cardsDrawn++
                        if (msg.contains("epidemia") || msg.contains("castigo") || msg.contains("+2") || msg.contains("ruleta") || msg.contains("cadena")) {
                            penalties++
                        }
                    }
                    h.category == "DOMO" && msg.contains("bloqueó") -> blocked++
                    h.category == "SALTO" -> skipped++
                    h.category == "EFECTO" || h.category == "EPIDEMIA" -> skills++
                    h.category == "INTERCAMBIO" || msg.contains("rotación") || msg.contains("intercambi") -> swaps++
                    h.category == "CONGELACIÓN" || (msg.contains("bajo cero") && msg.contains("pierde")) -> frozen++
                }
                if (msg.contains("ruleta") || msg.contains("mentira") || msg.contains("cadena") || msg.contains("¡uno!")) {
                    risks++
                }
            }
        }
        return MatchPlayerStats(
            cardsDrawn = cardsDrawn,
            cardsPlayed = cardsPlayed,
            maxHandSize = player.hand.size,
            skillsActivated = skills,
            penaltiesReceived = penalties,
            penaltiesBlocked = blocked,
            swapsParticipated = swaps,
            frozenTurnsSpent = frozen,
            risksTaken = risks,
            turnsSkipped = skipped
        )
    }

    fun bumpStat(
        state: EnCasaGameState,
        playerId: String,
        transform: (MatchPlayerStats) -> MatchPlayerStats
    ): Map<String, MatchPlayerStats> {
        val current = state.playerStats[playerId] ?: MatchPlayerStats()
        val handSize = state.players.find { it.id == playerId }?.hand?.size ?: 0
        val updated = transform(current).let { st ->
            st.copy(maxHandSize = maxOf(st.maxHandSize, handSize))
        }
        return state.playerStats + (playerId to updated)
    }
}
