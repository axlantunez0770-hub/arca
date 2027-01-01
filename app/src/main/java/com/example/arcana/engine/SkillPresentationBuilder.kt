package com.example.arcana.engine

import com.example.arcana.data.*

/**
 * Constructor único y autoritativo de eventos públicos de presentación
 * compartido por En Casa y Online.
 * - Garantiza que los resultados visuales coincidan 100% con el motor real.
 * - Nunca expone cartas privadas ni valores ocultos de manos ajenas.
 */
object SkillPresentationBuilder {

    fun buildSharedEvent(
        prev: EnCasaGameState,
        next: EnCasaGameState,
        eventId: Long,
        nowMs: Long = System.currentTimeMillis()
    ): SharedPresentationEvent? {
        if (prev.phase == GamePhase.DEALING) return null

        val prevEffectIds = prev.activeEffects.map { it.id }.toSet()
        val newEffects = next.activeEffects.filter { it.id !in prevEffectIds }

        // 1. Color Prohibido: emitir SOLO después de que el motor confirme el color real prohibido.
        val bannedEff = newEffects.firstOrNull { it.type == ActiveEffectType.COLOR_PROHIBIDO && it.colorParam != null }
        if (bannedEff != null) {
            val activator = next.players.find { it.id == bannedEff.sourcePlayerId }
            val color = bannedEff.colorParam!!
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.COLOR_PROHIBIDO,
                activatorId = activator?.id ?: bannedEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                colorParam = color,
                headlineText = "${activator?.name ?: "Jugador"} · Sin ${color.label}",
                durationMs = 3200L,
                playbackState = AnimationPlaybackState.BLOCKING,
                issuedAtMs = nowMs
            )
        }

        // 2. Vínculo de Sangre: pacto entre activador y afectado.
        val bondEff = newEffects.firstOrNull { it.type == ActiveEffectType.VINCULO_DE_SANGRE && it.targetPlayerId != null }
        if (bondEff != null) {
            val activator = next.players.find { it.id == bondEff.sourcePlayerId }
            val target = next.players.find { it.id == bondEff.targetPlayerId }
            if (target != null) {
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = SkillId.VINCULO_DE_SANGRE,
                    activatorId = activator?.id ?: bondEff.sourcePlayerId,
                    activatorName = activator?.name ?: "Jugador",
                    targetId = target.id,
                    targetName = target.name,
                    headlineText = "${activator?.name ?: "Jugador"} ↔ ${target.name}",
                    durationMs = 2100L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs
                )
            }
        }

        // 3. Ojo de Senu: UNA sola águila SOLO después de seleccionar y confirmar el intercambio.
        val prevProc = prev.pendingProcedure
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.OJO_DE_SENU &&
            next.pendingProcedure == null &&
            prevProc.targetPlayerId != null
        ) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            val target = next.players.find { it.id == prevProc.targetPlayerId }
            if (target != null) {
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = SkillId.OJO_DE_SENU,
                    activatorId = activator?.id ?: prevProc.activatorPlayerId,
                    activatorName = activator?.name ?: "Jugador",
                    targetId = target.id,
                    targetName = target.name,
                    headlineText = "${activator?.name ?: "Jugador"} ↔ ${target.name} · Intercambio",
                    durationMs = 2400L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs
                )
            }
        }

        // 4. Divide y Vencerás: evento compartido para la Arena de Polvo y desintegración en todos los clientes.
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.DIVIDE_Y_VENCERAS &&
            next.pendingProcedure == null
        ) {
            val returnedCount = (next.drawPile.size - prev.drawPile.size).coerceAtLeast(0)
            if (returnedCount > 0) {
                val activator = next.players.find { it.id == prevProc.activatorPlayerId }
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = SkillId.DIVIDE_Y_VENCERAS,
                    activatorId = activator?.id ?: prevProc.activatorPlayerId,
                    activatorName = activator?.name ?: "Jugador",
                    headlineText = "${activator?.name ?: "Jugador"} devuelve $returnedCount",
                    durationMs = 2900L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs,
                    amount = returnedCount
                )
            }
        }

        // 5. Búsqueda Colorida: si un cambio directo (ej. sin secuencia local / online) la resolvió.
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.BUSQUEDA_COLORIDA &&
            next.pendingProcedure == null &&
            prevProc.selectedColor != null
        ) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            val target = prevProc.targetPlayerId?.let { tId -> next.players.find { it.id == tId } }
            return forColorSearch(
                eventId = eventId,
                activatorId = activator?.id ?: prevProc.activatorPlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = target?.id,
                targetName = target?.name,
                color = prevProc.selectedColor,
                nowMs = nowMs
            )
        }

        // 6. Rotación de Mazos — sincronizada entre todos los jugadores online.
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.ROTACION_DE_MAZOS &&
            next.pendingProcedure == null
        ) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.ROTACION_DE_MAZOS,
                activatorId = activator?.id ?: prevProc.activatorPlayerId,
                activatorName = activator?.name ?: "Jugador",
                headlineText = "${activator?.name ?: "Jugador"} gira todas las manos",
                durationMs = 2000L,
                playbackState = AnimationPlaybackState.BLOCKING,
                issuedAtMs = nowMs
            )
        }

        // 7. Domo Impenetrable — título y escudo sincronizados.
        val domeEff = newEffects.firstOrNull { it.type == ActiveEffectType.DOMO_IMPENETRABLE }
        if (domeEff != null) {
            val activator = next.players.find { it.id == domeEff.sourcePlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.DOMO_IMPENETRABLE,
                activatorId = activator?.id ?: domeEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = domeEff.targetPlayerId ?: domeEff.sourcePlayerId,
                headlineText = "${activator?.name ?: "Jugador"} queda protegido",
                durationMs = 1700L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 8. Bajo Cero — título de congelamiento sincronizado.
        val freezeEff = newEffects.firstOrNull { it.type == ActiveEffectType.BAJO_CERO }
        if (freezeEff != null) {
            val activator = next.players.find { it.id == freezeEff.sourcePlayerId }
            val target = next.players.find { it.id == freezeEff.targetPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.BAJO_CERO,
                activatorId = activator?.id ?: freezeEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = target?.id,
                targetName = target?.name,
                headlineText = "${activator?.name ?: "Jugador"} → ${target?.name ?: "rival"} · 4 turnos",
                durationMs = 1700L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 9. Golpe en Cadena — título sincronizado.
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.GOLPE_EN_CADENA &&
            next.pendingProcedure == null
        ) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.GOLPE_EN_CADENA,
                activatorId = activator?.id ?: prevProc.activatorPlayerId,
                activatorName = activator?.name ?: "Jugador",
                headlineText = "${activator?.name ?: "Jugador"} desata la cadena",
                durationMs = 1700L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 10. Daltonismo Global — ondas espectrales globales sincronizadas.
        val daltonismoEff = newEffects.firstOrNull { it.type == ActiveEffectType.DALTONISMO_GLOBAL }
        if (daltonismoEff != null) {
            val activator = next.players.find { it.id == daltonismoEff.sourcePlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.DALTONISMO_GLOBAL,
                activatorId = activator?.id ?: daltonismoEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                headlineText = "${activator?.name ?: "Jugador"} · Color libre (10t)",
                durationMs = 2300L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 11. Maldición del Mendigo — reloj de arena ámbar sobre el afectado.
        val beggarEff = newEffects.firstOrNull { it.type == ActiveEffectType.MALDICION_DEL_MENDIGO }
        if (beggarEff != null) {
            val activator = next.players.find { it.id == beggarEff.sourcePlayerId }
            val target = next.players.find { it.id == beggarEff.targetPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.MALDICION_DEL_MENDIGO,
                activatorId = activator?.id ?: beggarEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = target?.id,
                targetName = target?.name,
                headlineText = "${activator?.name ?: "Jugador"} → ${target?.name ?: "rival"}",
                durationMs = 2000L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 12. Mala Fortuna — brújula violeta sobre el blanco elegido.
        val fortunaEff = newEffects.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }
        if (fortunaEff != null) {
            val activator = next.players.find { it.id == fortunaEff.sourcePlayerId }
            val target = next.players.find { it.id == fortunaEff.targetPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.MALA_FORTUNA,
                activatorId = activator?.id ?: fortunaEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = target?.id,
                targetName = target?.name,
                headlineText = "${activator?.name ?: "Jugador"} → ${target?.name ?: "rival"}",
                durationMs = 2000L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 13. Cadenas Perpetuas — eslabones y candado rúnico sobre el objetivo.
        val chainsEff = newEffects.firstOrNull { it.type == ActiveEffectType.CADENAS_PERPETUAS }
        if (chainsEff != null) {
            val activator = next.players.find { it.id == chainsEff.sourcePlayerId }
            val target = next.players.find { it.id == chainsEff.targetPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.CADENAS_PERPETUAS,
                activatorId = activator?.id ?: chainsEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = target?.id,
                targetName = target?.name,
                headlineText = "${activator?.name ?: "Jugador"} → ${target?.name ?: "rival"}",
                durationMs = 2000L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 14. Epidemia — brote bio-arcano desde el portador inmune.
        val epidemiaEff = newEffects.firstOrNull { it.type == ActiveEffectType.EPIDEMIA }
        if (epidemiaEff != null) {
            val activator = next.players.find { it.id == epidemiaEff.sourcePlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.EPIDEMIA,
                activatorId = activator?.id ?: epidemiaEff.sourcePlayerId,
                activatorName = activator?.name ?: "Jugador",
                targetId = epidemiaEff.targetPlayerId ?: epidemiaEff.sourcePlayerId,
                headlineText = "${activator?.name ?: "Jugador"} · Brote (10t)",
                durationMs = 2200L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
            )
        }

        // 15. Habilidades con procedimiento: mostrar animación temática al RESOLVER o al cerrar.
        if (prevProc != null && next.pendingProcedure == null) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            val actName = activator?.name ?: "Jugador"
            val actId = activator?.id ?: prevProc.activatorPlayerId
            val target = prevProc.targetPlayerId?.let { tid -> next.players.find { it.id == tid } }
            val resolvedSpec: Triple<SkillId, String, Long>? = when (prevProc.type) {
                PendingProcedureType.SACRIFICIO -> {
                    val turns = prevProc.sacrificedTurns.coerceAtLeast(1)
                    Triple(SkillId.SACRIFICIO, "$actName sacrifica $turns turno(s)", 2200L)
                }
                PendingProcedureType.MALA_SELECCION ->
                    Triple(SkillId.MALA_SELECCION, "$actName · Mala Selección resuelta", 1900L)
                PendingProcedureType.EL_ULTIMO -> {
                    val penName = prevProc.penalizedPlayerIds.firstOrNull()?.let { pid -> next.players.find { it.id == pid }?.name }
                    Triple(SkillId.EL_ULTIMO, if (penName != null) "$penName llegó último" else "$actName · ¡UNO!", 1800L)
                }
                PendingProcedureType.QUIEN_DA_MAS ->
                    Triple(SkillId.QUIEN_DA_MAS, "$actName · Puja cerrada", 2000L)
                PendingProcedureType.LA_ULTIMA_MENTIRA ->
                    Triple(SkillId.LA_ULTIMA_MENTIRA, "$actName · Veredicto revelado", 2100L)
                PendingProcedureType.JUICIO_FINAL ->
                    Triple(SkillId.JUICIO_FINAL, "$actName · Juicio sellado", 2100L)
                PendingProcedureType.EL_MAS_AMADO -> {
                    val penName = prevProc.penalizedPlayerIds.firstOrNull()?.let { pid -> next.players.find { it.id == pid }?.name }
                    Triple(SkillId.EL_MAS_AMADO, if (penName != null) "$penName · Más votado" else "$actName · Votación cerrada", 2100L)
                }
                PendingProcedureType.EQUILIBRIO_PERFECTO ->
                    Triple(SkillId.EQUILIBRIO_PERFECTO, "$actName · Manos igualadas", 2000L)
                else -> null
            }
            if (resolvedSpec != null) {
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = resolvedSpec.first,
                    activatorId = actId,
                    activatorName = actName,
                    targetId = target?.id,
                    targetName = target?.name,
                    colorParam = prevProc.selectedColor,
                    headlineText = resolvedSpec.second,
                    durationMs = resolvedSpec.third,
                    playbackState = AnimationPlaybackState.DECORATIVE,
                    issuedAtMs = nowMs
                )
            }
        }

        // 16. Presentación breve de entrada cuando un procedimiento nuevo inicia (excluye Ruleta Rusa, El Último y Mezcla).
        val nextProc = next.pendingProcedure
        if (prevProc == null && nextProc != null) {
            val activator = next.players.find { it.id == nextProc.activatorPlayerId }
            val actName = activator?.name ?: "Jugador"
            val actId = activator?.id ?: nextProc.activatorPlayerId
            val introSpec: Pair<SkillId, String>? = when (nextProc.type) {
                PendingProcedureType.MALA_SELECCION -> SkillId.MALA_SELECCION to "$actName invoca Mala Selección"
                PendingProcedureType.QUIEN_DA_MAS -> SkillId.QUIEN_DA_MAS to "$actName abre la puja"
                PendingProcedureType.LA_ULTIMA_MENTIRA -> SkillId.LA_ULTIMA_MENTIRA to "$actName desafía la verdad"
                PendingProcedureType.JUICIO_FINAL -> SkillId.JUICIO_FINAL to "$actName convoca el Juicio"
                PendingProcedureType.EL_MAS_AMADO -> SkillId.EL_MAS_AMADO to "$actName abre la votación"
                PendingProcedureType.EQUILIBRIO_PERFECTO -> SkillId.EQUILIBRIO_PERFECTO to "$actName nivela la mesa"
                PendingProcedureType.SACRIFICIO -> SkillId.SACRIFICIO to "$actName prepara un sacrificio"
                PendingProcedureType.EPIDEMIA -> SkillId.EPIDEMIA to "$actName desata una epidemia"
                else -> null
            }
            if (introSpec != null) {
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = introSpec.first,
                    activatorId = actId,
                    activatorName = actName,
                    headlineText = introSpec.second,
                    durationMs = 1750L,
                    playbackState = AnimationPlaybackState.DECORATIVE,
                    issuedAtMs = nowMs
                )
            }
        }

        return null
    }

    fun forColorSearch(
        eventId: Long,
        activatorId: String,
        activatorName: String,
        targetId: String?,
        targetName: String?,
        color: CardColor,
        nowMs: Long = System.currentTimeMillis()
    ): SharedPresentationEvent {
        val headline = if (targetName != null) {
            "$targetName · ${color.label}"
        } else {
            "$activatorName · ${color.label}"
        }
        return SharedPresentationEvent(
            id = eventId,
            skillId = SkillId.BUSQUEDA_COLORIDA,
            activatorId = activatorId,
            activatorName = activatorName,
            targetId = targetId,
            targetName = targetName,
            colorParam = color,
            headlineText = headline,
            durationMs = 2200L,
            playbackState = AnimationPlaybackState.BLOCKING,
            issuedAtMs = nowMs
        )
    }

    fun toUiState(
        event: SharedPresentationEvent,
        players: List<Player>,
        anchorIdx: Int
    ): SkillPresentationState {
        val n = players.size.coerceAtLeast(1)
        val actIdx = players.indexOfFirst { it.id == event.activatorId }.coerceAtLeast(0)
        val tgtIdx = event.targetId?.let { tId -> players.indexOfFirst { it.id == tId } }?.takeIf { it >= 0 }
        val actRel = (actIdx - anchorIdx + n * 4) % n
        val tgtRel = tgtIdx?.let { (it - anchorIdx + n * 4) % n }
        return SkillPresentationState(
            id = event.id,
            skillId = event.skillId,
            skillName = SkillLibrary.byId(event.skillId).name,
            activatorId = event.activatorId,
            activatorName = event.activatorName.ifBlank { players.getOrNull(actIdx)?.name ?: "Jugador" },
            activatorRelSeatIndex = actRel,
            targetId = event.targetId,
            targetName = event.targetName ?: tgtIdx?.let { players.getOrNull(it)?.name },
            targetRelSeatIndex = tgtRel,
            colorParam = event.colorParam,
            variantColor = event.colorParam,
            headlineText = event.headlineText,
            durationMs = event.durationMs,
            playbackState = event.playbackState,
            activatorCharacterId = players.getOrNull(actIdx)?.characterId,
            targetCharacterId = tgtIdx?.let { players.getOrNull(it)?.characterId }
        )
    }
}
