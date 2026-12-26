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
                headlineText = "${activator?.name ?: "Jugador"} prohibió el color ${color.label}",
                durationMs = 2400L,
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
                    headlineText = "Ahora ${activator?.name ?: "Jugador"} está vinculado por sangre con ${target.name}",
                    durationMs = 2200L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs
                )
            }
        }

        // 3. Ojo de Senu: cuando ya existe rival objetivo seleccionado para que el águila vuele.
        val nextProc = next.pendingProcedure
        val prevTargetId = prev.pendingProcedure?.targetPlayerId
        if (nextProc != null &&
            nextProc.type == PendingProcedureType.OJO_DE_SENU &&
            nextProc.targetPlayerId != null &&
            (nextProc.id != prev.pendingProcedure?.id || prevTargetId != nextProc.targetPlayerId)
        ) {
            val activator = next.players.find { it.id == nextProc.activatorPlayerId }
            val target = next.players.find { it.id == nextProc.targetPlayerId }
            if (target != null) {
                return SharedPresentationEvent(
                    id = eventId,
                    skillId = SkillId.OJO_DE_SENU,
                    activatorId = activator?.id ?: nextProc.activatorPlayerId,
                    activatorName = activator?.name ?: "Jugador",
                    targetId = target.id,
                    targetName = target.name,
                    headlineText = "Ojo de Senu · ${activator?.name ?: "Jugador"} → ${target.name}",
                    durationMs = 2600L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs
                )
            }
        }

        // 4. Divide y Vencerás: compartido a TODOS los jugadores cuando se resuelve.
        val prevProc = prev.pendingProcedure
        if (prevProc != null &&
            prevProc.type == PendingProcedureType.DIVIDE_Y_VENCERAS &&
            next.pendingProcedure == null
        ) {
            val activator = next.players.find { it.id == prevProc.activatorPlayerId }
            return SharedPresentationEvent(
                id = eventId,
                skillId = SkillId.DIVIDE_Y_VENCERAS,
                activatorId = activator?.id ?: prevProc.activatorPlayerId,
                activatorName = activator?.name ?: "Jugador",
                headlineText = "${activator?.name ?: "Jugador"} reduce su mano a la mitad",
                durationMs = 2200L,
                playbackState = AnimationPlaybackState.BLOCKING,
                issuedAtMs = nowMs
            )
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
            "$activatorName busca ${color.label} para $targetName"
        } else {
            "$activatorName busca ${color.label}"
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
            durationMs = 2400L,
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
            playbackState = event.playbackState
        )
    }
}
