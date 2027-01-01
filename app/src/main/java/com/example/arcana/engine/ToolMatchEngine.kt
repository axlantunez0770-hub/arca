package com.example.arcana.engine

import com.example.arcana.data.*

/**
 * Motor real para SOLO HERRAMIENTA (administración de partidas físicas reales).
 * Comparte las mismas reglas, clasificaciones de efectos, Domo, Mala Fortuna,
 * Bajo Cero y los 20 procedimientos de habilidades SIN mover ni simular cartas físicas.
 */
object ToolMatchEngine {

    private var seq = 0
    private fun nextId(prefix: String): String = "${prefix}_${System.currentTimeMillis()}_${++seq}"

    fun createMatch(
        name: String,
        players: List<Player>,
        selectedSkillSlots: List<Int>,
        direction: TurnDirection,
        startingPlayerIndex: Int? = null,
        random: kotlin.random.Random = kotlin.random.Random.Default
    ): ToolMatchState {
        require(players.size in 2..8) { "Registra entre 2 y 8 jugadores." }
        val cleanSlots = selectedSkillSlots.distinct().take(SkillLibrary.REQUIRED_MATCH_SKILLS)
        val idx = (startingPlayerIndex ?: random.nextInt(players.size)).coerceIn(0, players.lastIndex)
        return ToolMatchState(
            matchName = name.ifBlank { "Partida Física" },
            isActive = true,
            isFinished = false,
            players = players,
            selectedSkillSlots = cleanSlots,
            currentPlayerIndex = idx,
            direction = direction,
            turnNumber = 1,
            lastResultBanner = "Sorteo inicial: empieza ${players[idx].name}.",
            history = listOf(
                HistoryEntry(
                    id = nextId("th"),
                    turnNumber = 1,
                    category = "INICIO",
                    actorName = players[idx].name,
                    message = "Partida iniciada (${players.size} jugadores · ${direction.label}). Sorteo inicial: empieza ${players[idx].name}."
                )
            )
        )
    }

    fun logCardsDrawn(state: ToolMatchState, playerId: String, amount: Int, reason: String = "Robo"): ToolMatchState {
        if (state.isFinished || amount <= 0) return state
        val target = state.players.find { it.id == playerId } ?: return state
        if (hasDome(state, playerId) && reason.contains("Castigo", ignoreCase = true)) {
            return state.copy(
                lastResultBanner = "Domo Impenetrable bloqueó $amount carta(s) en ${target.name}.",
                history = state.history + HistoryEntry(
                    id = nextId("th"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = target.name,
                    message = "Domo bloqueó robo de castigo ($amount)."
                )
            )
        }
        var working = updatePlayer(state, playerId) {
            it.copy(
                toolCardCount = (it.toolCardCount + amount).coerceAtLeast(0),
                toolCardsDrawn = it.toolCardsDrawn + amount,
                toolPenalties = if (reason.contains("Castigo", ignoreCase = true)) it.toolPenalties + amount else it.toolPenalties
            )
        }.copy(
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "ROBO",
                actorName = target.name,
                message = "Robó $amount carta(s) ($reason)."
            ),
            lastResultBanner = "${target.name} robó $amount carta(s)."
        )

        // One-way Blood Bond reflection!
        val bonds = working.activeEffects.filter {
            it.type == ActiveEffectType.VINCULO_DE_SANGRE &&
                it.sourcePlayerId == playerId &&
                it.targetPlayerId != null &&
                it.remainingTurns > 0
        }
        for (bond in bonds) {
            val linkedId = bond.targetPlayerId ?: continue
            val linked = working.players.find { it.id == linkedId } ?: continue
            if (hasDome(working, linkedId)) {
                working = working.copy(
                    history = working.history + HistoryEntry(
                        id = nextId("th"),
                        turnNumber = working.turnNumber,
                        category = "DOMO",
                        actorName = linked.name,
                        message = "Domo bloqueó Vínculo de Sangre ($amount cartas)."
                    )
                )
            } else {
                working = updatePlayer(working, linkedId) {
                    it.copy(
                        toolCardCount = (it.toolCardCount + amount).coerceAtLeast(0),
                        toolCardsDrawn = it.toolCardsDrawn + amount
                    )
                }.copy(
                    history = working.history + HistoryEntry(
                        id = nextId("th"),
                        turnNumber = working.turnNumber,
                        category = "VÍNCULO",
                        actorName = linked.name,
                        message = "Robó $amount carta(s) por Vínculo de Sangre de ${target.name}."
                    )
                )
            }
        }
        return working
    }

    fun logCardsPlayed(state: ToolMatchState, playerId: String, amount: Int): ToolMatchState {
        if (state.isFinished || amount <= 0) return state
        val target = state.players.find { it.id == playerId } ?: return state
        return updatePlayer(state, playerId) {
            it.copy(
                toolCardCount = (it.toolCardCount - amount).coerceAtLeast(0),
                toolCardsPlayed = it.toolCardsPlayed + amount
            )
        }.copy(
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "JUGADA",
                actorName = target.name,
                message = "Jugó $amount carta(s) físicas."
            ),
            lastResultBanner = "${target.name} jugó $amount carta(s)."
        )
    }

    fun toggleDirection(state: ToolMatchState): ToolMatchState {
        val next = state.direction.reversed()
        return state.copy(
            direction = next,
            lastResultBanner = "Dirección cambiada a ${next.label}.",
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "DIRECCIÓN",
                actorName = "Mesa Física",
                message = "Dirección cambiada a ${next.label}."
            )
        )
    }

    fun stepTurn(state: ToolMatchState, forward: Boolean): ToolMatchState {
        if (state.isFinished || state.players.isEmpty()) return state
        val dir = if (forward) state.direction else state.direction.reversed()
        val justFinishedId = state.players.getOrNull(state.currentPlayerIndex)?.id
        val nextIdx = ArcanaGameEngine.nextIndex(state.currentPlayerIndex, dir, state.players.size)
        val updatedEffects = if (forward) {
            state.activeEffects.mapNotNull { eff ->
                when {
                    eff.type == ActiveEffectType.BAJO_CERO -> eff
                    eff.pendingStartTick -> eff.copy(pendingStartTick = false)
                    eff.durationMode == DurationMode.SEQUENTIAL -> {
                        if (eff.targetPlayerId == justFinishedId) {
                            val rem = eff.remainingTurns - 1
                            if (rem <= 0) null else eff.copy(remainingTurns = rem)
                        } else eff
                    }
                    else -> {
                        val rem = eff.remainingTurns - 1
                        if (rem <= 0) null else eff.copy(remainingTurns = rem)
                    }
                }
            }
        } else state.activeEffects

        var working = state.copy(
            currentPlayerIndex = nextIdx,
            turnNumber = (state.turnNumber + if (forward) 1 else -1).coerceAtLeast(1),
            activeEffects = updatedEffects
        )

        // Check if current player loses turn due to Bajo Cero when advancing forward
        if (forward) {
            val active = working.players[working.currentPlayerIndex]
            val freeze = working.activeEffects.firstOrNull {
                it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == active.id && it.remainingTurns > 0
            }
            if (freeze != null) {
                val rem = freeze.remainingTurns - 1
                working = working.copy(
                    activeEffects = working.activeEffects.mapNotNull { e ->
                        if (e.id == freeze.id) {
                            if (rem <= 0) null else e.copy(remainingTurns = rem)
                        } else e
                    },
                    lastResultBanner = if (rem <= 0) {
                        "${active.name} perdió su 4.º turno congelado y se libera del hielo."
                    } else {
                        "${active.name} pierde turno por Bajo Cero (restan $rem)."
                    },
                    history = working.history + HistoryEntry(
                        id = nextId("th"),
                        turnNumber = working.turnNumber,
                        category = "BAJO CERO",
                        actorName = active.name,
                        message = if (rem <= 0) {
                            "Perdió su 4.º turno por Bajo Cero y se descongeló."
                        } else {
                            "Perdió turno por Bajo Cero. Restan $rem."
                        }
                    )
                )
            }
        }
        return working
    }

    /**
     * Pipeline real de 12 pasos para activar y ejecutar habilidades en Solo Herramienta.
     * Valida disponibilidad, registra activación, ejecuta procedimiento, aplica efectos reales,
     * actualiza contadores e historial y reanuda la partida.
     */
    fun activateSkill(state: ToolMatchState, skillSlotNumber: Int, activatorPlayerId: String): ToolMatchState {
        if (state.isFinished) return state
        val skill = SkillLibrary.bySlot(skillSlotNumber) ?: return state
        val skillId = skill.skillId ?: return state
        if (state.selectedSkillSlots.isNotEmpty() && skillSlotNumber !in state.selectedSkillSlots) {
            return state.copy(lastResultBanner = "La habilidad ${skill.name} no está en las 16 seleccionadas.")
        }
        val activator = state.players.find { it.id == activatorPlayerId } ?: return state

        val withActivationLog = state.copy(
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "HABILIDAD",
                actorName = activator.name,
                message = "Activó #${skill.slotNumber} ${skill.name}."
            )
        )

        // Immediate skills without procedure
        if (skillId == SkillId.DALTONISMO_GLOBAL) {
            return withActivationLog.copy(
                activeEffects = withActivationLog.activeEffects + ActiveEffect(
                    id = nextId("te"),
                    type = ActiveEffectType.DALTONISMO_GLOBAL,
                    sourcePlayerId = activatorId(activatorPlayerId),
                    remainingTurns = 10,
                    initialTurns = 10,
                    pendingStartTick = true,
                    durationMode = DurationMode.UNITARY,
                    note = "Ignorar color (10 turnos unit.)"
                ),
                lastResultBanner = "Daltonismo Global activo durante 10 turnos unitarios."
            )
        }
        if (skillId == SkillId.EPIDEMIA) {
            return withActivationLog.copy(
                activeEffects = withActivationLog.activeEffects + ActiveEffect(
                    id = nextId("te"),
                    type = ActiveEffectType.EPIDEMIA,
                    sourcePlayerId = activatorId(activatorPlayerId),
                    remainingTurns = 10,
                    initialTurns = 10,
                    pendingStartTick = true,
                    durationMode = DurationMode.UNITARY,
                    note = "${activator.name} inmune · propaga Pierde Turno y +2"
                ),
                lastResultBanner = "Epidemia activa durante 10 turnos de la mesa (${activator.name} inmune)."
            )
        }
        if (skillId == SkillId.DOMO_IMPENETRABLE) {
            return withActivationLog.copy(
                activeEffects = withActivationLog.activeEffects + ActiveEffect(
                    id = nextId("te"),
                    type = ActiveEffectType.DOMO_IMPENETRABLE,
                    sourcePlayerId = activatorId(activatorPlayerId),
                    targetPlayerId = activatorPlayerId,
                    remainingTurns = 6,
                    initialTurns = 6,
                    pendingStartTick = true,
                    durationMode = DurationMode.SEQUENTIAL,
                    note = "Escudo propio (6 turnos suyos)"
                ),
                lastResultBanner = "Domo Impenetrable activo en ${activator.name} (6 turnos suyos)."
            )
        }

        val procType = SkillLibrary.procedureTypeFor(skillId) ?: return withActivationLog
        return withActivationLog.copy(
            pendingProcedure = PendingProcedure(
                id = nextId("tproc"),
                type = procType,
                skillSlotNumber = skill.slotNumber,
                skillName = skill.name,
                activatorPlayerId = activatorPlayerId,
                currentResponderId = activatorPlayerId,
                bulletChamber = kotlin.random.Random.nextInt(ArcanaGameEngine.DEFAULT_ROULETTE_CHAMBERS),
                currentChamber = 0,
                chainPenalty = 3,
                statusMessage = skill.effectSummary
            ),
            lastResultBanner = "Ejecutando: ${skill.name}"
        )
    }

    private fun activatorId(id: String) = id

    fun resolveSimpleSkill(
        state: ToolMatchState,
        targetPlayerId: String? = null,
        secondTargetPlayerId: String? = null,
        color: CardColor? = null,
        direction: TurnDirection? = null,
        penaltyAmount: Int? = null,
        note: String = ""
    ): ToolMatchState {
        val proc = state.pendingProcedure ?: return state
        val activator = state.players.find { it.id == proc.activatorPlayerId } ?: return state
        val target = state.players.find { it.id == targetPlayerId }
        var working = state

        when (proc.type) {
            PendingProcedureType.VINCULO_DE_SANGRE -> if (target != null) {
                working = applyEffectWithDome(
                    working,
                    ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.VINCULO_DE_SANGRE,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = 10,
                        initialTurns = 10,
                        pendingStartTick = true,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "${activator.name} → ${target.name}"
                    )
                )
            }
            PendingProcedureType.BAJO_CERO -> if (target != null) {
                val n = ArcanaGameEngine.BAJO_CERO_TURNS
                working = applyEffectWithDome(
                    working,
                    ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.BAJO_CERO,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = n,
                        initialTurns = n,
                        pendingStartTick = false,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "Pierde $n turnos propios"
                    )
                )
            }
            PendingProcedureType.COLOR_PROHIBIDO -> if (color != null) {
                working = working.copy(
                    activeEffects = working.activeEffects + ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.COLOR_PROHIBIDO,
                        sourcePlayerId = activator.id,
                        colorParam = color,
                        remainingTurns = 10,
                        initialTurns = 10,
                        pendingStartTick = true,
                        durationMode = DurationMode.UNITARY,
                        note = "Prohibido: ${color.label}"
                    ),
                    lastResultBanner = "Color Prohibido: ${color.label} (10 turnos unit.)."
                )
            }
            PendingProcedureType.DOMO_IMPENETRABLE -> if (target != null) {
                working = working.copy(
                    activeEffects = working.activeEffects + ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.DOMO_IMPENETRABLE,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = 6,
                        initialTurns = 6,
                        pendingStartTick = true,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "Protección 6 turnos sec."
                    ),
                    lastResultBanner = "Domo Impenetrable activo en ${target.name} (6 turnos sec.)."
                )
            }
            PendingProcedureType.MALDICION_DEL_MENDIGO -> if (target != null) {
                working = applyEffectWithDome(
                    working,
                    ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.MALDICION_DEL_MENDIGO,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = 7,
                        initialTurns = 7,
                        pendingStartTick = true,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "Pide cartas a otros jugadores"
                    )
                )
            }
            PendingProcedureType.MALA_FORTUNA -> if (target != null) {
                working = applyEffectWithDome(
                    working,
                    ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.MALA_FORTUNA,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = 5,
                        initialTurns = 5,
                        pendingStartTick = true,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "Redirige +2 y Pierde Turno"
                    )
                )
            }
            PendingProcedureType.CADENAS_PERPETUAS -> if (target != null) {
                working = applyEffectWithDome(
                    working,
                    ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.CADENAS_PERPETUAS,
                        sourcePlayerId = activator.id,
                        targetPlayerId = target.id,
                        remainingTurns = 5,
                        initialTurns = 5,
                        pendingStartTick = true,
                        durationMode = DurationMode.SEQUENTIAL,
                        note = "Hasta 3 cartas bloqueadas"
                    )
                )
            }
            PendingProcedureType.EQUILIBRIO_PERFECTO -> {
                val minCount = working.players.minOfOrNull { it.toolCardCount } ?: 0
                working = working.copy(
                    players = working.players.map { it.copy(toolCardCount = minCount) },
                    lastResultBanner = "Equilibrio Perfecto: todos igualan a $minCount carta(s)."
                )
            }
            PendingProcedureType.EPIDEMIA -> {
                working = working.copy(
                    activeEffects = working.activeEffects + ActiveEffect(
                        id = nextId("te"),
                        type = ActiveEffectType.EPIDEMIA,
                        sourcePlayerId = activator.id,
                        remainingTurns = 10,
                        initialTurns = 10,
                        pendingStartTick = true,
                        durationMode = DurationMode.UNITARY,
                        note = "${activator.name} inmune · propaga Pierde Turno y +2"
                    ),
                    lastResultBanner = "Epidemia activa durante 10 turnos unitarios."
                )
            }
            PendingProcedureType.SACRIFICIO -> {
                val turns = (penaltyAmount ?: 1).coerceIn(1, 3)
                val cardsPerRival = turns * 2
                val n = working.players.size
                val actIdx = working.players.indexOfFirst { it.id == activator.id }.takeIf { it >= 0 } ?: working.currentPlayerIndex
                val orderedRivals = buildList {
                    var cursor = (actIdx + working.direction.step() + n) % n
                    repeat((n - 1).coerceAtLeast(0)) {
                        val p = working.players[cursor]
                        if (p.id != activator.id) add(p)
                        cursor = (cursor + working.direction.step() + n) % n
                    }
                }
                orderedRivals.forEach { rival ->
                    working = logCardsDrawn(working, rival.id, cardsPerRival, "Castigo Sacrificio ($turns turno(s))")
                }
                working = working.copy(
                    history = working.history + HistoryEntry(
                        id = nextId("th"),
                        turnNumber = working.turnNumber,
                        category = "SACRIFICIO",
                        actorName = activator.name,
                        message = "${activator.name} sacrificó $turns de sus próximos turnos (no protegido por Domo): cada rival debía robar $cardsPerRival carta(s)."
                    ),
                    lastResultBanner = "Sacrificio: ${activator.name} pierde $turns próximo(s) turno(s) · rivales roban $cardsPerRival."
                )
            }
            PendingProcedureType.EL_ULTIMO -> if (target != null) {
                working = logCardsDrawn(working, target.id, 5, "Castigo El Último")
            }
            PendingProcedureType.RULETA_RUSA -> if (target != null) {
                working = logCardsDrawn(working, target.id, penaltyAmount ?: 6, "Castigo Ruleta Rusa")
            }
            PendingProcedureType.LA_ULTIMA_MENTIRA -> if (target != null) {
                working = logCardsDrawn(working, target.id, penaltyAmount ?: 8, "Castigo La Última Mentira")
            }
            PendingProcedureType.JUICIO_FINAL -> {
                if (working.players.size == 2) {
                    val rival = working.players.firstOrNull { it.id != activator.id }
                    if (rival != null) {
                        working = logCardsDrawn(working, rival.id, 4, "Castigo Juicio Final")
                    }
                } else {
                    val p = penaltyAmount ?: 4
                    if (target != null) working = logCardsDrawn(working, target.id, p, "Castigo Juicio Final")
                    if (secondTargetPlayerId != null && (p == 1 || p == 6)) {
                        working = logCardsDrawn(working, secondTargetPlayerId, p, "Castigo Juicio Final")
                    }
                }
                if (color != null) working = working.copy(activeColor = color)
            }
            PendingProcedureType.GOLPE_EN_CADENA -> if (target != null) {
                working = logCardsDrawn(working, target.id, penaltyAmount ?: 3, "Castigo Golpe en Cadena")
            }
            PendingProcedureType.MALA_SELECCION -> if (target != null) {
                working = logCardsDrawn(working, target.id, 4, "Castigo Mala Selección")
            }
            PendingProcedureType.QUIEN_DA_MAS -> if (target != null) {
                working = logCardsDrawn(working, target.id, penaltyAmount ?: 3, "Castigo Quién da Más")
            }
            PendingProcedureType.EL_MAS_AMADO -> if (target != null) {
                val amount = working.players.size * 3
                working = logCardsDrawn(working, target.id, amount, "Castigo El Más Amado")
            }
            PendingProcedureType.BUSQUEDA_COLORIDA -> {
                working = working.copy(activeColor = color ?: working.activeColor)
            }
            PendingProcedureType.ROTACION_DE_MAZOS -> {
                working = working.copy(direction = direction ?: working.direction)
            }
            PendingProcedureType.DIVIDE_Y_VENCERAS -> {
                val ret = (activator.toolCardCount / 2)
                working = updatePlayer(working, activator.id) {
                    it.copy(toolCardCount = (it.toolCardCount - ret).coerceAtLeast(0))
                }
            }
            PendingProcedureType.MEZCLA_IMPERFECTA,
            PendingProcedureType.OJO_DE_SENU,
            PendingProcedureType.CHOOSE_COLOR_WHEEL -> {
                if (color != null) working = working.copy(activeColor = color)
            }
        }

        val summary = buildString {
            append("${proc.skillName} resuelta")
            if (proc.type == PendingProcedureType.SACRIFICIO) {
                val t = (penaltyAmount ?: 1).coerceIn(1, 3)
                append(" · ${activator.name} sacrificó $t turno(s) · Rivales: +${t * 2} c/u")
            } else {
                if (target != null) append(" · Objetivo: ${target.name}")
                if (color != null) append(" · Color: ${color.label}")
                if (direction != null) append(" · Dirección: ${direction.label}")
                if (penaltyAmount != null) append(" · Castigo: +$penaltyAmount")
            }
            if (note.isNotBlank()) append(" · $note")
        }

        return working.copy(
            pendingProcedure = null,
            lastResultBanner = summary,
            history = working.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = working.turnNumber,
                category = "RESULTADO",
                actorName = activator.name,
                message = summary
            )
        )
    }

    fun finishMatch(state: ToolMatchState, winnerId: String): ToolMatchState {
        val winner = state.players.find { it.id == winnerId } ?: return state
        return state.copy(
            isFinished = true,
            isActive = false,
            winnerId = winner.id,
            winnerName = winner.name,
            pendingProcedure = null,
            lastResultBanner = "¡${winner.name} ganó la partida física!",
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "VICTORIA",
                actorName = winner.name,
                message = "Registrado como ganador de la partida física."
            )
        )
    }

    fun hasDome(state: ToolMatchState, playerId: String): Boolean =
        state.activeEffects.any {
            it.type == ActiveEffectType.DOMO_IMPENETRABLE && it.targetPlayerId == playerId && it.remainingTurns > 0
        }

    private fun applyEffectWithDome(state: ToolMatchState, effect: ActiveEffect): ToolMatchState {
        val targetId = effect.targetPlayerId
        if (targetId != null && effect.type.category.isBlockedByDome() && hasDome(state, targetId)) {
            val name = state.players.find { it.id == targetId }?.name ?: "Jugador"
            return state.copy(
                lastResultBanner = "Domo Impenetrable bloqueó ${effect.type.label} en $name.",
                history = state.history + HistoryEntry(
                    id = nextId("th"),
                    turnNumber = state.turnNumber,
                    category = "DOMO",
                    actorName = name,
                    message = "Bloqueó ${effect.type.label}."
                )
            )
        }
        val name = state.players.find { it.id == targetId }?.name ?: "Mesa"
        return state.copy(
            activeEffects = state.activeEffects + effect,
            lastResultBanner = "${effect.type.label} aplicado a $name (${effect.remainingTurns} turnos).",
            history = state.history + HistoryEntry(
                id = nextId("th"),
                turnNumber = state.turnNumber,
                category = "EFECTO",
                actorName = name,
                message = "${effect.type.label} (${effect.remainingTurns} turnos)."
            )
        )
    }

    private fun updatePlayer(
        state: ToolMatchState,
        playerId: String,
        transform: (Player) -> Player
    ): ToolMatchState = state.copy(
        players = state.players.map { if (it.id == playerId) transform(it) else it }
    )
}
