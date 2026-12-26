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
                durationMs = 2200L,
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
                    headlineText = "Senu · ${activator?.name ?: "Jugador"} ↔ ${target.name}",
                    durationMs = 2400L,
                    playbackState = AnimationPlaybackState.BLOCKING,
                    issuedAtMs = nowMs
                )
            }
        }

        // 4. Divide y Vencerás: compartido a TODOS los jugadores cuando se resuelve.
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
                headlineText = "${activator?.name ?: "Jugador"} · Mano ÷ 2",
                durationMs = 2000L,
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

        // 6. Rotación de Mazos (MEZCLA PERFECTA) — sincronizada entre todos los jugadores online.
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
                headlineText = "MEZCLA PERFECTA",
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
                headlineText = "DOMO IMPENETRABLE",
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
                headlineText = "CONGELAMIENTO",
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
                headlineText = "GOLPE EN CADENA",
                durationMs = 1700L,
                playbackState = AnimationPlaybackState.DECORATIVE,
                issuedAtMs = nowMs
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
            playbackState = event.playbackState
        )
    }
}
