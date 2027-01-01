package com.example.arcana.engine

import com.example.arcana.data.*
import com.example.arcana.ui.components.TableEventTitleState
import com.example.arcana.ui.components.TableEventTitles
import kotlin.random.Random

/**
 * 10 fases cronológicas exactas de la demostración aislada de habilidades.
 */
enum class PreviewPhase(val stepNumber: Int, val shortLabel: String) {
    INITIAL_HUD(1, "HUD inicial"),
    ACTIVE_TURN(2, "Turno activo"),
    ACTIVATION_CONDITION(3, "Condición"),
    SPECIAL_PANEL(4, "Panel especial"),
    ACTIVATION_ANIMATION(5, "Activación"),
    SKILL_DEVELOPMENT(6, "Desarrollo"),
    TARGET_ANIMATIONS(7, "Afectados"),
    CARD_AND_STATE_CHANGES(8, "Cambios"),
    FINAL_RESULT(9, "Resultado"),
    CLOSING_HUD(10, "Cierre")
}

enum class PreviewPlaybackState {
    PLAYING,
    PAUSED,
    COMPLETED,
    PENDING_SKILL
}

enum class PreviewSfxHint {
    NONE,
    PANEL_OPEN,
    ACTIVATE_SKILL,
    TARGET_MARK,
    CARD_MOVE,
    ROULETTE_LOAD,
    ROULETTE_SPIN,
    ROULETTE_SUSPENSE,
    ROULETTE_EMPTY,
    ROULETTE_SHOT,
    RESULT_CLOSE
}

/**
 * Un paso aislado e inmutable dentro de la simulación temporal de una habilidad.
 * Nunca toca partidas guardadas, manos reales, mazo real, estadísticas ni red.
 */
data class PreviewStep(
    val phase: PreviewPhase,
    val title: String,
    val caption: String,
    val gameState: EnCasaGameState,
    val durationMs: Long,
    val presentation: SkillPresentationState? = null,
    val instantNotification: InstantSkillNotification? = null,
    val eventTitle: TableEventTitleState? = null,
    val activeColorSearch: ColorSearchAnimState? = null,
    val activeMezclaAnim: MezclaImperfectaAnimState? = null,
    val rouletteVisualChamber: Int? = null,
    val rouletteBulletRevealed: Boolean = false,
    val rouletteShotDidFire: Boolean = false,
    val rouletteShooterId: String? = null,
    val rouletteTargetId: String? = null,
    val showSpecialPanel: Boolean = false,
    val panelLines: List<String> = emptyList(),
    val affectedPlayerIds: Set<String> = emptySet(),
    val resultBadge: String? = null,
    val sfxHint: PreviewSfxHint = PreviewSfxHint.NONE
)

data class SkillPreviewScenario(
    val skill: SkillSlot,
    val guide: SkillPlainGuide,
    val isPending: Boolean,
    val steps: List<PreviewStep>
)

/**
 * Motor aislado de previsualización interactiva de habilidades.
 * - Reutiliza el motor real [ArcanaGameEngine] y el mazo oficial [DeckFactory] (112 cartas).
 * - Crea jugadores ficticios temporales y ejecuta cada habilidad sobre una copia local.
 * - Jamás modifica estado global, Room, Firestore, estadísticas ni partidas en curso.
 */
object SkillPreviewEngine {

    private val demoPlayerSpecs = listOf(
        Triple("demo_p0", "Sofía", "sage"),
        Triple("demo_p1", "Mateo", "warrior"),
        Triple("demo_p2", "Valentina", "witch"),
        Triple("demo_p3", "Diego", "assassin")
    )

    fun durationMultiplierFor(paceMode: GamePaceMode, animationSpeedFactor: Float = 1f): Float {
        val paceFactor = when (paceMode) {
            GamePaceMode.TRANQUILO -> 1.25f
            GamePaceMode.NORMAL -> 1.0f
            GamePaceMode.RAPIDO -> 0.70f
        }
        return (paceFactor / animationSpeedFactor.coerceIn(0.6f, 1.8f)).coerceIn(0.45f, 1.8f)
    }

    fun buildScenario(
        skill: SkillSlot,
        paceMode: GamePaceMode = GamePaceMode.TRANQUILO,
        animationSpeedFactor: Float = 1f,
        overrides: Map<Int, SkillOverride> = emptyMap()
    ): SkillPreviewScenario {
        val guide = SkillLibrary.plainGuideFor(skill, overrides)
        if (skill.isReserved || skill.skillId == null) {
            return SkillPreviewScenario(
                skill = skill,
                guide = guide,
                isPending = true,
                steps = emptyList()
            )
        }

        val skillId = skill.skillId
        val scale = durationMultiplierFor(paceMode, animationSpeedFactor)
        fun scaled(baseMs: Long): Long = (baseMs * scale).toLong().coerceIn(700L, 6500L)

        // Semilla fija por habilidad para que la demostración sea siempre fiel y repetible.
        val rng = Random(10_000L + skill.slotNumber * 97L)
        val players = demoPlayerSpecs.map { (id, name, charId) ->
            Player(
                id = id,
                name = name,
                type = PlayerType.HUMAN,
                characterId = charId
            )
        }
        val selected16 = buildList {
            add(skill.slotNumber)
            SkillLibrary.officialSlots()
                .filter { !it.isReserved && it.slotNumber != skill.slotNumber }
                .take(SkillLibrary.REQUIRED_MATCH_SKILLS - 1)
                .forEach { add(it.slotNumber) }
        }

        val baseState = ArcanaGameEngine.startNewGame(
            playersInput = players,
            selectedSkillSlots = selected16,
            startingPlayerIndex = 0,
            direction = TurnDirection.CLOCKWISE,
            manualEndTurnMode = false,
            skillOverrides = overrides,
            random = rng
        ).copy(phase = GamePhase.PLAYING, turnNumber = 4)

        val actId = baseState.players[0].id
        val actName = baseState.players[0].name
        val tgtId = baseState.players[1].id
        val tgtName = baseState.players[1].name
        val thirdId = baseState.players[2].id
        val thirdName = baseState.players[2].name
        val fourthId = baseState.players[3].id
        val fourthName = baseState.players[3].name

        // Preparamos el escenario exacto usando el motor real ArcanaGameEngine
        val prepared = prepareScenarioState(baseState, skillId, actId, tgtId, thirdId)
        val executed = executeRealSkill(prepared, skillId, actId, tgtId, thirdId, fourthId, rng)

        val midState = executed.duringState
        val afterState = executed.afterState
        val closingState = afterState.copy(pendingProcedure = null)

        val colorHint = skill.confirmedColor ?: executed.chosenColor ?: CardColor.ROJO
        val eventIdBase = 900_000L + skill.slotNumber * 100L
        val sharedPresentation = buildPresentation(
            skill = skill,
            skillId = skillId,
            eventId = eventIdBase + 1,
            actId = actId,
            actName = actName,
            tgtId = if (executed.affectedIds.contains(tgtId)) tgtId else executed.affectedIds.firstOrNull(),
            tgtName = if (executed.affectedIds.contains(tgtId)) tgtName else afterState.players.find { it.id == executed.affectedIds.firstOrNull() }?.name,
            color = executed.chosenColor ?: skill.confirmedColor,
            headline = executed.headline
        )
        val isInstant = !SkillLibrary.isCounterBased(skillId)
        val instantNotif = InstantSkillNotification(
            id = eventIdBase + 2,
            skillId = skillId,
            skillName = skill.name,
            activatorId = actId,
            activatorName = actName,
            activatorRelSeatIndex = 0,
            targetId = if (executed.affectedIds.size == 1) executed.affectedIds.first() else null,
            targetName = if (executed.affectedIds.size == 1) afterState.players.find { it.id == executed.affectedIds.first() }?.name else null,
            targetRelSeatIndex = if (executed.affectedIds.size == 1) 1 else null,
            colorParam = colorHint,
            durationMs = scaled(2600L),
            activatorCharacterId = afterState.players.find { it.id == actId }?.characterId,
            targetCharacterId = if (executed.affectedIds.size == 1) afterState.players.find { it.id == executed.affectedIds.first() }?.characterId else null
        )
        val titleState = if (skillId in setOf(
                SkillId.ROTACION_DE_MAZOS,
                SkillId.DOMO_IMPENETRABLE,
                SkillId.BAJO_CERO,
                SkillId.GOLPE_EN_CADENA,
                SkillId.MEZCLA_IMPERFECTA
            )
        ) {
            TableEventTitles.forSkill(
                skillId = skillId,
                colorParam = colorHint,
                subtitle = executed.headline,
                id = eventIdBase + 3
            ).copy(durationMs = scaled(1900L))
        } else null

        val colorSearchAnim = if (skillId == SkillId.BUSQUEDA_COLORIDA) {
            val foundCard = ArcanaCard("demo_found_azul", CardKind.NUMERIC, CardColor.AZUL, number = 6)
            ColorSearchAnimState(
                id = eventIdBase + 4,
                targetId = tgtId,
                targetName = tgtName,
                targetRelSeatIndex = 1,
                requestedColor = executed.chosenColor ?: CardColor.AZUL,
                inspectedCards = listOf(foundCard),
                revealedCount = 1,
                matchedCardId = foundCard.id,
                phase = ColorSearchPhase.FOUND,
                targetCharacterId = afterState.players.find { it.id == tgtId }?.characterId
            )
        } else null

        val mezclaAnim = if (skillId == SkillId.MEZCLA_IMPERFECTA) {
            val preCounts = prepared.players.associate { p ->
                p.id to p.hand.count { !prepared.isCardLocked(it.id) }
            }
            val postCounts = afterState.players.associate { p ->
                p.id to p.hand.count { !afterState.isCardLocked(it.id) }
            }
            val lockedCounts = afterState.players.associate { p ->
                p.id to afterState.lockedCards.count { it.ownerPlayerId == p.id }
            }
            MezclaImperfectaAnimState(
                id = eventIdBase + 5,
                phase = MezclaImperfectaPhase.SHUFFLE,
                activatorId = actId,
                activatorName = actName,
                preUnlockedCounts = preCounts,
                postUnlockedCounts = postCounts,
                lockedCounts = lockedCounts,
                totalUnlockedCards = preCounts.values.sum()
            )
        } else null

        val isRoulette = skillId == SkillId.RULETA_RUSA
        val isEmptyShot = false

        val steps = listOf(
            // 1. HUD inicial y estado de los jugadores
            PreviewStep(
                phase = PreviewPhase.INITIAL_HUD,
                title = "1. Mesa inicial",
                caption = "Partida temporal con 4 jugadores ficticios ($actName, $tgtName, $thirdName y $fourthName). No afecta ninguna partida real.",
                gameState = prepared,
                durationMs = scaled(1800L),
                sfxHint = PreviewSfxHint.NONE
            ),
            // 2. Indicador del turno y participante activo
            PreviewStep(
                phase = PreviewPhase.ACTIVE_TURN,
                title = "2. Turno de $actName",
                caption = "Le toca a $actName. Tiene la carta especial «${skill.name}» lista para usar.",
                gameState = prepared,
                durationMs = scaled(1800L),
                affectedPlayerIds = setOf(actId),
                sfxHint = PreviewSfxHint.NONE
            ),
            // 3. Condiciones de activación
            PreviewStep(
                phase = PreviewPhase.ACTIVATION_CONDITION,
                title = "3. ¿Cuándo se puede usar?",
                caption = guide.whatItDoes,
                gameState = prepared,
                durationMs = scaled(2300L),
                showSpecialPanel = true,
                panelLines = buildList {
                    add("¿Cómo se usa? ${guide.howToUse}")
                    add("Duración: ${skill.durationLabel}")
                    if (skill.hasColorChange) add("Además cambia el color activo.")
                    if (guide.important.isNotBlank()) add("Importante: ${guide.important}")
                },
                affectedPlayerIds = setOf(actId),
                sfxHint = PreviewSfxHint.PANEL_OPEN
            ),
            // 4. HUD o panel especial que aparece en partida
            PreviewStep(
                phase = PreviewPhase.SPECIAL_PANEL,
                title = "4. Panel de ${skill.name}",
                caption = executed.panelCaption,
                gameState = midState,
                durationMs = scaled(2400L),
                showSpecialPanel = true,
                panelLines = executed.panelLines,
                rouletteVisualChamber = if (isRoulette) 0 else null,
                rouletteBulletRevealed = false,
                affectedPlayerIds = executed.affectedIds,
                sfxHint = if (isRoulette) PreviewSfxHint.ROULETTE_LOAD else PreviewSfxHint.PANEL_OPEN
            ),
            // 5. Animación de activación real
            PreviewStep(
                phase = PreviewPhase.ACTIVATION_ANIMATION,
                title = "5. Activación",
                caption = "$actName activa «${skill.name}».",
                gameState = midState,
                durationMs = scaled(if (isRoulette) 2200L else 2300L),
                presentation = if (!isRoulette) sharedPresentation else null,
                eventTitle = titleState,
                activeColorSearch = colorSearchAnim,
                rouletteVisualChamber = if (isRoulette) 1 else null,
                rouletteBulletRevealed = false,
                affectedPlayerIds = setOf(actId),
                sfxHint = if (isRoulette) PreviewSfxHint.ROULETTE_SPIN else PreviewSfxHint.ACTIVATE_SKILL
            ),
            // 6. Desarrollo completo de la habilidad
            PreviewStep(
                phase = PreviewPhase.SKILL_DEVELOPMENT,
                title = "6. Así funciona",
                caption = executed.developmentCaption,
                gameState = midState,
                durationMs = scaled(2600L),
                activeMezclaAnim = mezclaAnim,
                showSpecialPanel = executed.showPanelInDevelopment,
                panelLines = executed.developmentLines,
                rouletteVisualChamber = if (isRoulette) 2 else null,
                rouletteBulletRevealed = false,
                rouletteShooterId = if (isRoulette) tgtId else null,
                rouletteTargetId = if (isRoulette) thirdId else null,
                affectedPlayerIds = executed.affectedIds,
                sfxHint = if (isRoulette) PreviewSfxHint.ROULETTE_SUSPENSE else PreviewSfxHint.CARD_MOVE
            ),
            // 7. Animaciones de los participantes afectados
            PreviewStep(
                phase = PreviewPhase.TARGET_ANIMATIONS,
                title = "7. Participantes afectados",
                caption = executed.affectedCaption,
                gameState = afterState,
                durationMs = scaled(2300L),
                rouletteVisualChamber = if (isRoulette) 2 else null,
                rouletteBulletRevealed = isRoulette && !isEmptyShot,
                rouletteShotDidFire = isRoulette,
                rouletteShooterId = if (isRoulette) tgtId else null,
                rouletteTargetId = if (isRoulette) thirdId else null,
                affectedPlayerIds = executed.affectedIds,
                sfxHint = if (isRoulette) {
                    if (isEmptyShot) PreviewSfxHint.ROULETTE_EMPTY else PreviewSfxHint.ROULETTE_SHOT
                } else PreviewSfxHint.TARGET_MARK
            ),
            // 8. Cambios visuales en cartas y estados
            PreviewStep(
                phase = PreviewPhase.CARD_AND_STATE_CHANGES,
                title = "8. Cambios en la mesa",
                caption = buildDeltaCaption(prepared, afterState, skillId),
                gameState = afterState,
                durationMs = scaled(2500L),
                showSpecialPanel = true,
                panelLines = buildDeltaLines(prepared, afterState, executed.affectedIds),
                affectedPlayerIds = executed.affectedIds,
                sfxHint = PreviewSfxHint.CARD_MOVE
            ),
            // 9. Resultado final
            PreviewStep(
                phase = PreviewPhase.FINAL_RESULT,
                title = "9. Resultado final",
                caption = guide.whatHappensNext.ifBlank { executed.resultBadge },
                gameState = afterState,
                durationMs = scaled(2400L),
                instantNotification = if (isInstant) instantNotif else null,
                resultBadge = executed.resultBadge,
                affectedPlayerIds = executed.affectedIds,
                sfxHint = PreviewSfxHint.RESULT_CLOSE
            ),
            // 10. HUD de cierre y regreso a la mesa normal
            PreviewStep(
                phase = PreviewPhase.CLOSING_HUD,
                title = "10. Cierre y siguiente turno",
                caption = "La habilidad termina y la partida vuelve a la mesa normal. Ahora le toca a ${closingState.currentPlayer?.name ?: actName}.",
                gameState = closingState,
                durationMs = scaled(2200L),
                resultBadge = "Fin de la demostración",
                affectedPlayerIds = setOfNotNull(closingState.currentPlayer?.id),
                sfxHint = PreviewSfxHint.RESULT_CLOSE
            )
        )

        return SkillPreviewScenario(
            skill = skill,
            guide = guide,
            isPending = false,
            steps = steps
        )
    }

    private data class ExecutionResult(
        val duringState: EnCasaGameState,
        val afterState: EnCasaGameState,
        val affectedIds: Set<String>,
        val chosenColor: CardColor? = null,
        val foundColorCard: Boolean = true,
        val headline: String,
        val panelCaption: String,
        val panelLines: List<String>,
        val developmentCaption: String,
        val developmentLines: List<String>,
        val showPanelInDevelopment: Boolean,
        val affectedCaption: String,
        val resultBadge: String
    )

    private fun prepareScenarioState(
        base: EnCasaGameState,
        skillId: SkillId,
        actId: String,
        tgtId: String,
        thirdId: String
    ): EnCasaGameState {
        // Ajustes seguros en la copia local para que las habilidades con condiciones especiales
        // (ej. Quién da Más o Equilibrio Perfecto) muestren su escenario real completo.
        val updatedPlayers = base.players.mapIndexed { idx, p ->
            when (skillId) {
                SkillId.QUIEN_DA_MAS -> {
                    val nums = listOf(
                        ArcanaCard("demo_num_${idx}_a", CardKind.NUMERIC, CardColor.ROJO, number = (idx * 2 + 2) % 10),
                        ArcanaCard("demo_num_${idx}_b", CardKind.NUMERIC, CardColor.AZUL, number = (idx * 3 + 1) % 10),
                        ArcanaCard("demo_num_${idx}_c", CardKind.NUMERIC, CardColor.VERDE, number = (idx + 4) % 10)
                    )
                    p.copy(hand = nums + p.hand.take(3))
                }
                SkillId.EQUILIBRIO_PERFECTO -> when (idx) {
                    0 -> p.copy(hand = p.hand.take(6))
                    1 -> p.copy(hand = p.hand.take(2))
                    2 -> p.copy(hand = p.hand.take(5))
                    else -> p.copy(hand = p.hand.take(4))
                }
                SkillId.MALA_SELECCION -> {
                    val colorCard = when (idx) {
                        1 -> ArcanaCard("demo_ms_1", CardKind.NUMERIC, CardColor.AZUL, number = 5)
                        2 -> ArcanaCard("demo_ms_2", CardKind.NUMERIC, CardColor.ROJO, number = 3)
                        else -> ArcanaCard("demo_ms_3", CardKind.NUMERIC, CardColor.VERDE, number = 7)
                    }
                    p.copy(hand = listOf(colorCard) + p.hand.take(4))
                }
                SkillId.DIVIDE_Y_VENCERAS -> if (idx == 0) p.copy(hand = p.hand.take(7)) else p
                else -> p
            }
        }
        val guaranteedDrawTop = if (skillId == SkillId.BUSQUEDA_COLORIDA) {
            listOf(ArcanaCard("demo_found_azul", CardKind.NUMERIC, CardColor.AZUL, number = 6)) + base.drawPile
        } else base.drawPile

        return base.copy(
            players = updatedPlayers,
            drawPile = guaranteedDrawTop,
            currentPlayerIndex = 0
        )
    }

    private fun executeRealSkill(
        prepared: EnCasaGameState,
        skillId: SkillId,
        actId: String,
        tgtId: String,
        thirdId: String,
        fourthId: String,
        rng: Random
    ): ExecutionResult {
        val actName = prepared.players.find { it.id == actId }?.name ?: "Sofía"
        val tgtName = prepared.players.find { it.id == tgtId }?.name ?: "Mateo"
        val thirdName = prepared.players.find { it.id == thirdId }?.name ?: "Valentina"
        val fourthName = prepared.players.find { it.id == fourthId }?.name ?: "Diego"

        val initiated = ArcanaGameEngine.initiateSkillProcedure(prepared, actId, skillId, rng)

        return when (skillId) {
            SkillId.VINCULO_DE_SANGRE -> {
                val after = ArcanaGameEngine.resolveVinculoDeSangre(initiated, tgtId)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(actId, tgtId),
                    headline = "$actName → $tgtName",
                    panelCaption = "$actName elige a $tgtName para conectarlo.",
                    panelLines = listOf("Objetivo elegido: $tgtName", "Duración: 10 turnos de $tgtName", "Solo de $actName hacia $tgtName"),
                    developmentCaption = "Cada vez que $actName robe cartas, $tgtName también robará la misma cantidad.",
                    developmentLines = listOf("Si $tgtName roba cartas, NO afecta a $actName.", "El Domo Impenetrable bloquea este efecto."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName queda marcado con el ícono de Vínculo de Sangre (10 turnos).",
                    resultBadge = "$actName conectado con $tgtName (10 turnos)"
                )
            }
            SkillId.BUSQUEDA_COLORIDA -> {
                val after = ArcanaGameEngine.resolveBusquedaColorida(initiated, CardColor.AZUL, tgtId, rng)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    chosenColor = CardColor.AZUL,
                    foundColorCard = true,
                    headline = "$tgtName · Azul",
                    panelCaption = "$actName pide el color Azul y elige a $tgtName.",
                    panelLines = listOf("Color pedido: Azul", "Jugador elegido: $tgtName"),
                    developmentCaption = "$tgtName busca una carta Azul en el mazo y la juega de inmediato.",
                    developmentLines = listOf("Si hubiera estado agotado ese color, tomaría 1 carta de otro jugador."),
                    showPanelInDevelopment = true,
                    affectedCaption = "La carta Azul encontrada pasa directo al centro de la mesa.",
                    resultBadge = "$tgtName jugó una carta Azul"
                )
            }
            SkillId.ROTACION_DE_MAZOS -> {
                val after = ArcanaGameEngine.resolveRotacionDeMazos(initiated, TurnDirection.CLOCKWISE)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = after.players.map { it.id }.toSet(),
                    headline = "ROTACIÓN HORARIA",
                    panelCaption = "$actName elige girar las manos en sentido horario.",
                    panelLines = listOf("Dirección: Horaria", "Todos pasan su mano a la vez"),
                    developmentCaption = "Cada jugador entrega toda su mano al de al lado al mismo tiempo.",
                    developmentLines = listOf("Nadie conserva sus cartas anteriores.", "No se pierde ni duplica ninguna carta."),
                    showPanelInDevelopment = true,
                    affectedCaption = "Los 4 jugadores ahora tienen la mano de su vecino.",
                    resultBadge = "Todas las manos rotaron"
                )
            }
            SkillId.DIVIDE_Y_VENCERAS -> {
                val hand = initiated.players[0].hand
                val toReturn = hand.take(hand.size / 2).map { it.id }
                val after = ArcanaGameEngine.resolveDivideYVenceras(initiated, toReturn)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(actId),
                    headline = "$actName · Mitad al mazo",
                    panelCaption = "$actName selecciona ${toReturn.size} cartas para devolver al fondo del mazo.",
                    panelLines = listOf("Cartas antes: ${hand.size}", "Devuelve al fondo: ${toReturn.size}", "Conserva la mitad mayor si es impar"),
                    developmentCaption = "Las cartas elegidas bajan al fondo del mazo central (no se descartan).",
                    developmentLines = listOf("Total antes: ${hand.size} → Ahora: ${after.players[0].hand.size}"),
                    showPanelInDevelopment = true,
                    affectedCaption = "Solo cambia la mano de $actName; el mazo suma ${toReturn.size} cartas.",
                    resultBadge = "$actName devolvió ${toReturn.size} cartas"
                )
            }
            SkillId.OJO_DE_SENU -> {
                val step1 = ArcanaGameEngine.selectOjoDeSenuTarget(initiated, tgtId)
                val targetHand = step1.players.find { it.id == tgtId }?.hand.orEmpty()
                val myHand = step1.players.find { it.id == actId }?.hand.orEmpty()
                val stealIds = targetHand.take(1).map { it.id }
                val giveIds = myHand.take(1).map { it.id }
                val after = if (stealIds.size == giveIds.size && stealIds.isNotEmpty()) {
                    ArcanaGameEngine.resolveOjoDeSenuExchange(step1, stealIds, giveIds)
                } else step1.copy(pendingProcedure = null)
                ExecutionResult(
                    duringState = step1,
                    afterState = after,
                    affectedIds = setOf(actId, tgtId),
                    headline = "Senu · $actName ↔ $tgtName",
                    panelCaption = "$actName elige a $tgtName para mirar sus cartas en privado.",
                    panelLines = listOf("Mano visible solo para $actName", "Puede cambiar hasta 2 cartas (1 por 1)"),
                    developmentCaption = "$actName toma 1 carta de $tgtName y le entrega 1 suya.",
                    developmentLines = listOf("Si no quieres cambiar, puedes tomar 0 y entregar 0."),
                    showPanelInDevelopment = true,
                    affectedCaption = "El águila de Senu cruza la mesa y la mano de $tgtName vuelve a ocultarse.",
                    resultBadge = "Cambio 1 por 1 completado"
                )
            }
            SkillId.BAJO_CERO -> {
                val after = ArcanaGameEngine.resolveBajoCero(initiated, tgtId)
                val turns = ArcanaGameEngine.BAJO_CERO_TURNS
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    headline = "$tgtName congelado",
                    panelCaption = "$actName elige congelar a $tgtName.",
                    panelLines = listOf("Objetivo: $tgtName", "Duración: $turns turnos propios (fijo)"),
                    developmentCaption = "$tgtName perderá sus próximos $turns turnos propios. Los turnos de otros o saltos normales no bajan el contador.",
                    developmentLines = listOf("Al perder el 4.º turno, el hielo se quiebra y queda libre."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName recibe el estado Bajo Cero.",
                    resultBadge = "$tgtName pierde $turns turnos propios"
                )
            }
            SkillId.MALA_SELECCION -> {
                var s = ArcanaGameEngine.submitMalaSeleccionActivatorColor(initiated, CardColor.AZUL)
                listOf(tgtId, thirdId, fourthId).forEach { pid ->
                    val card = s.players.find { it.id == pid }?.hand?.firstOrNull { it.color in CardColor.PLAYABLE_COLORS && !it.isBlackColorChangePlusTwo }
                    s = ArcanaGameEngine.submitMalaSeleccionCard(s, pid, card?.id ?: "NONE")
                }
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s)
                ExecutionResult(
                    duringState = s,
                    afterState = after,
                    affectedIds = setOf(tgtId, thirdId, fourthId),
                    chosenColor = CardColor.AZUL,
                    headline = "Color secreto: Azul",
                    panelCaption = "$actName elige el color Azul en secreto. Los demás eligen una carta de color.",
                    panelLines = listOf("Cartas negras +2 prohibidas", "$tgtName elige Azul (se salva)", "$thirdName elige Rojo (+4)", "$fourthName elige Verde (+4)"),
                    developmentCaption = "Todos muestran su carta al mismo tiempo y se compara con el color secreto.",
                    developmentLines = listOf("Quien coincide se salva.", "Quien falla o no tiene color válido roba 4 cartas."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$thirdName y $fourthName roban 4 cartas; $tgtName se salva.",
                    resultBadge = "Fallo = robar 4 cartas"
                )
            }
            SkillId.COLOR_PROHIBIDO -> {
                val after = ArcanaGameEngine.resolveColorProhibido(initiated, CardColor.VERDE)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = after.players.map { it.id }.toSet(),
                    chosenColor = CardColor.VERDE,
                    headline = "Sin color Verde",
                    panelCaption = "$actName juega esta carta negra +2 y prohíbe el color Verde.",
                    panelLines = listOf("Color bloqueado: Verde", "Duración: 10 turnos de la mesa", "No cambia el color activo"),
                    developmentCaption = "Durante 10 turnos de la mesa nadie puede jugar cartas Verdes.",
                    developmentLines = listOf("Si nadie tiene una carta válida para jugar, la partida termina."),
                    showPanelInDevelopment = true,
                    affectedCaption = "Toda la mesa ve el aviso de color Verde prohibido.",
                    resultBadge = "Verde prohibido (10 turnos)"
                )
            }
            SkillId.MEZCLA_IMPERFECTA -> {
                val after = ArcanaGameEngine.resolveMezclaImperfecta(initiated, actId, listOf(fourthId), rng)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = after.players.map { it.id }.toSet(),
                    headline = "MEZCLA IMPERFECTA",
                    panelCaption = "Todas las cartas sueltas se reúnen al centro para mezclarse juntas.",
                    panelLines = listOf("Cartas reunidas: ${prepared.players.sumOf { it.hand.size }}", "Si sobran cartas, $actName decide quién recibe menos"),
                    developmentCaption = "Las cartas se mezclan y se reparten lo más parejo posible.",
                    developmentLines = listOf("Las cartas encadenadas se quedan con su dueño.", "No se descarta ninguna carta."),
                    showPanelInDevelopment = false,
                    affectedCaption = "Los 4 jugadores reciben su nueva mano al instante.",
                    resultBadge = "Manos mezcladas y repartidas"
                )
            }
            SkillId.DALTONISMO_GLOBAL -> {
                ExecutionResult(
                    duringState = initiated,
                    afterState = initiated,
                    affectedIds = initiated.players.map { it.id }.toSet(),
                    headline = "SIN LÍMITE DE COLOR",
                    panelCaption = "Esta habilidad no abre un panel extra: se activa al instante.",
                    panelLines = listOf("Duración: 10 turnos de la mesa", "El turno de $actName no cuenta"),
                    developmentCaption = "Todos pueden jugar cualquier carta sin mirar el color activo.",
                    developmentLines = listOf("El efecto empieza en el turno de $tgtName."),
                    showPanelInDevelopment = true,
                    affectedCaption = "La mesa muestra el prisma de Daltonismo Global.",
                    resultBadge = "Sin importar el color (10 turnos)"
                )
            }
            SkillId.MALDICION_DEL_MENDIGO -> {
                val after = ArcanaGameEngine.resolveMaldicionDelMendigo(initiated, tgtId)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    headline = "$tgtName maldito",
                    panelCaption = "$actName elige a $tgtName para ponerle la Maldición del Mendigo.",
                    panelLines = listOf("Objetivo: $tgtName", "Duración: 7 turnos de $tgtName"),
                    developmentCaption = "Cuando $tgtName necesite robar normal, debe pedir cartas a otros jugadores.",
                    developmentLines = listOf("Si recibe un castigo +2, sí roba directo del mazo."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName queda marcado con el ícono de Mendigo.",
                    resultBadge = "$tgtName pide cartas (7 turnos)"
                )
            }
            SkillId.RULETA_RUSA -> {
                val configured = ArcanaGameEngine.configureRoulette(initiated, listOf(tgtId, thirdId, fourthId), tgtId)
                val fired = ArcanaGameEngine.fireRoulette(configured, thirdId)
                // Garantizamos un resumen claro sin exponer jamás bulletChamber al usuario antes del disparo
                val after = fired.copy(pendingProcedure = fired.pendingProcedure?.copy(revealReady = true))
                ExecutionResult(
                    duringState = configured,
                    afterState = after,
                    affectedIds = setOf(tgtId, thirdId, fourthId),
                    chosenColor = CardColor.AZUL,
                    headline = "RULETA RUSA",
                    panelCaption = "Tambor de 6 espacios: 5 vacíos y 1 bala oculta. $actName no participa y elige a $tgtName para empezar.",
                    panelLines = listOf("Activador fuera: $actName", "Empieza: $tgtName", "La bala está oculta hasta el disparo"),
                    developmentCaption = "$tgtName apunta hacia $thirdName. Silencio total antes de accionar el gatillo.",
                    developmentLines = listOf("Si te disparas vacío, sigues tú.", "Si disparas a otro vacío, pasa el turno."),
                    showPanelInDevelopment = false,
                    affectedCaption = "Si sale vacío: alivio y sigue la ronda. Si sale la bala: el alcanzado roba 8 cartas y termina.",
                    resultBadge = "6 espacios · bala = robar 8"
                )
            }
            SkillId.EL_ULTIMO -> {
                val after = ArcanaGameEngine.resolveElUltimo(initiated, fourthId, winnerPlayerId = actId)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(fourthId),
                    headline = "¡UNO! · $fourthName último",
                    panelCaption = "Aparece el botón central de ¡UNO! para todos los participantes.",
                    panelLines = listOf("Primero: $actName", "Último: $fourthName (+5 cartas)"),
                    developmentCaption = "Todos compiten con reflejos reales por tocar el botón antes que el resto.",
                    developmentLines = listOf("El último en reaccionar roba 5 cartas."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$fourthName fue el último y roba 5 cartas.",
                    resultBadge = "$fourthName roba 5 cartas"
                )
            }
            SkillId.QUIEN_DA_MAS -> {
                var s = initiated
                listOf(actId, tgtId, thirdId, fourthId).forEach { pid ->
                    val picks = s.players.find { it.id == pid }?.hand?.filter { it.kind == CardKind.NUMERIC }?.take(3)?.map { it.id }.orEmpty()
                    s = ArcanaGameEngine.submitQuienDaMas(s, pid, picks, rng)
                }
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s)
                ExecutionResult(
                    duringState = s,
                    afterState = after,
                    affectedIds = setOf(actId, tgtId, thirdId, fourthId),
                    headline = "SUBASTA DE 3 CARTAS",
                    panelCaption = "Cada jugador elige en secreto 3 cartas con número.",
                    panelLines = listOf("A $actName se le resta 1 punto a su suma", "Si hay empate, cada uno recupera sus cartas"),
                    developmentCaption = "Todos muestran sus 3 cartas al mismo tiempo y se suman los números.",
                    developmentLines = listOf("Quien tenga la suma más alta se queda con todas las cartas jugadas."),
                    showPanelInDevelopment = true,
                    affectedCaption = "Todas las cartas de la subasta pasan a la mano de quien sumó más.",
                    resultBadge = "Mayor suma se lleva todo"
                )
            }
            SkillId.LA_ULTIMA_MENTIRA -> {
                val s1 = ArcanaGameEngine.submitMentiraSetup(initiated, tgtId, CardColor.ROJO, rng)
                val s2 = ArcanaGameEngine.submitMentiraClaim(s1, true)
                val after = ArcanaGameEngine.resolveLaUltimaMentira(s2, true)
                val summary = after.pendingProcedure?.revealSummary.orEmpty()
                val finalState = ArcanaGameEngine.acknowledgeProcedureReveal(after)
                ExecutionResult(
                    duringState = s2,
                    afterState = finalState,
                    affectedIds = setOf(actId, tgtId),
                    chosenColor = CardColor.ROJO,
                    headline = "VERDAD O MENTIRA",
                    panelCaption = "$actName elige el color Rojo y señala a $tgtName.",
                    panelLines = listOf("$tgtName roba 1 carta real del mazo", "Esa carta se queda en la mano de $tgtName", "$tgtName afirma si es Roja o no"),
                    developmentCaption = "$actName decide si $tgtName dice la verdad o miente (sin espiar).",
                    developmentLines = listOf("Si acierta: $tgtName roba 8 cartas.", "Si falla: $actName roba 2 cartas."),
                    showPanelInDevelopment = true,
                    affectedCaption = summary.ifBlank { "Se revela el resultado del juicio." },
                    resultBadge = "Acierto +8 · Fallo +2"
                )
            }
            SkillId.JUICIO_FINAL -> {
                val s1 = ArcanaGameEngine.selectJuicioPlayers(initiated, tgtId, thirdId)
                val s2 = ArcanaGameEngine.submitJuicioChoice(s1, tgtId, betray = true)
                val s3 = ArcanaGameEngine.submitJuicioChoice(s2, thirdId, betray = false)
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s3)
                ExecutionResult(
                    duringState = s3,
                    afterState = after,
                    affectedIds = setOf(tgtId, thirdId),
                    headline = "DELATAR O CALLAR",
                    panelCaption = "$actName elige a $tgtName y $thirdName para decidir en secreto.",
                    panelLines = listOf("Ninguno delata: ambos roban 1", "Solo uno delata: traicionado roba 4", "Ambos delatan: los dos roban 6"),
                    developmentCaption = "$tgtName delató y $thirdName guardó silencio. Se muestran las decisiones a la vez.",
                    developmentLines = listOf("En partidas de 2 jugadores, el rival roba 4 automático."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$thirdName fue traicionado y roba 4 cartas.",
                    resultBadge = "Solo uno delata → +4 al traicionado"
                )
            }
            SkillId.DOMO_IMPENETRABLE -> {
                ExecutionResult(
                    duringState = initiated,
                    afterState = initiated,
                    affectedIds = setOf(actId),
                    headline = "DOMO IMPENETRABLE",
                    panelCaption = "Se activa de inmediato solo sobre $actName.",
                    panelLines = listOf("Duración: 6 turnos de $actName", "Bloquea ataques, castigos y efectos malos", "Deja pasar los efectos buenos"),
                    developmentCaption = "Un escudo envuelve el retrato de $actName durante sus próximos 6 turnos.",
                    developmentLines = listOf("No se puede pasar ni poner a otro jugador."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$actName queda protegido con el Domo Impenetrable.",
                    resultBadge = "Escudo activo (6 turnos)"
                )
            }
            SkillId.GOLPE_EN_CADENA -> {
                val s1 = ArcanaGameEngine.startGolpeEnCadena(initiated, TurnDirection.CLOCKWISE)
                val s2 = ArcanaGameEngine.stepGolpeEnCadena(s1, acceptPenalty = false) // pasa: 3 → 5
                val after = ArcanaGameEngine.stepGolpeEnCadena(s2, acceptPenalty = true) // acepta: 5
                val finalState = ArcanaGameEngine.acknowledgeProcedureReveal(after)
                ExecutionResult(
                    duringState = s2,
                    afterState = finalState,
                    affectedIds = setOf(tgtId, thirdId),
                    headline = "CADENA: 3 → 5 cartas",
                    panelCaption = "$actName elige dirección horaria. Empieza en 3 cartas.",
                    panelLines = listOf("$tgtName decide pasar (+2 cartas → 5)", "$thirdName acepta el castigo de 5 cartas"),
                    developmentCaption = "Todos los que pasaron y el que aceptó roban la cantidad final (5 cartas).",
                    developmentLines = listOf("Este castigo no tiene el límite normal de 4 cartas."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName y $thirdName roban 5 cartas cada uno.",
                    resultBadge = "$tgtName y $thirdName roban 5"
                )
            }
            SkillId.EL_MAS_AMADO -> {
                var s = initiated
                s = ArcanaGameEngine.submitElMasAmadoVote(s, actId, tgtId)
                s = ArcanaGameEngine.submitElMasAmadoVote(s, tgtId, thirdId)
                s = ArcanaGameEngine.submitElMasAmadoVote(s, thirdId, tgtId)
                s = ArcanaGameEngine.submitElMasAmadoVote(s, fourthId, tgtId)
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s)
                val penalty = after.players.size * 3
                ExecutionResult(
                    duringState = s,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    headline = "$tgtName más votado",
                    panelCaption = "Cada jugador vota en secreto por un participante.",
                    panelLines = listOf("$tgtName recibe 3 votos", "$thirdName recibe 1 voto", "Empate de 2 se divide; empate de 3+ queda pendiente"),
                    developmentCaption = "El más votado roba 3 cartas por cada jugador ($penalty cartas del mazo).",
                    developmentLines = listOf("Nadie pierde cartas de su mano."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName recibe $penalty cartas directas del mazo.",
                    resultBadge = "$tgtName roba $penalty cartas"
                )
            }
            SkillId.MALA_FORTUNA -> {
                val after = ArcanaGameEngine.resolveMalaFortuna(initiated, tgtId)
                ExecutionResult(
                    duringState = initiated,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    headline = "MALA FORTUNA",
                    panelCaption = "$actName elige a $tgtName para recibir la Mala Fortuna.",
                    panelLines = listOf("Objetivo: $tgtName", "Duración: 5 turnos de $tgtName"),
                    developmentCaption = "Los próximos +2 y «Pierde Turno» van directo hacia $tgtName.",
                    developmentLines = listOf("No congela por sí sola y no se mezcla con Bajo Cero."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName queda marcado con Mala Fortuna (5 turnos).",
                    resultBadge = "+2 y «Pierde Turno» → $tgtName"
                )
            }
            SkillId.CADENAS_PERPETUAS -> {
                val s1 = ArcanaGameEngine.selectCadenasTarget(initiated, tgtId, rng)
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s1)
                val lockedCount = after.lockedCards.count { it.ownerPlayerId == tgtId }
                ExecutionResult(
                    duringState = s1,
                    afterState = after,
                    affectedIds = setOf(tgtId),
                    headline = "$lockedCount cartas bloqueadas",
                    panelCaption = "$actName elige a $tgtName. El juego escoge 3 cartas al azar.",
                    panelLines = listOf("Objetivo: $tgtName", "Cartas bloqueadas: $lockedCount", "Duración: 5 turnos de $tgtName"),
                    developmentCaption = "Esas cartas quedan boca abajo: no se pueden jugar, elegir, descartar ni cambiar.",
                    developmentLines = listOf("Si pierde un turno, ese turno no cuenta."),
                    showPanelInDevelopment = true,
                    affectedCaption = "$tgtName tiene $lockedCount cartas encadenadas en su mano.",
                    resultBadge = "$lockedCount cartas bloqueadas (5 turnos)"
                )
            }
            SkillId.EQUILIBRIO_PERFECTO -> {
                var s = initiated
                val minCount = s.players.minOf { it.hand.size }
                s.players.filter { it.hand.size > minCount }.forEach { p ->
                    val excess = p.hand.size - minCount
                    val picks = p.hand.filterNot { s.isCardLocked(it.id) }.take(excess).map { it.id }
                    if (picks.size == excess) {
                        s = ArcanaGameEngine.submitEquilibrioPerfectoChoice(s, p.id, picks)
                    }
                }
                val after = ArcanaGameEngine.acknowledgeProcedureReveal(s)
                ExecutionResult(
                    duringState = s,
                    afterState = after,
                    affectedIds = after.players.map { it.id }.toSet(),
                    headline = "IGUALAR A $minCount CARTAS",
                    panelCaption = "La mano más pequeña tiene $minCount cartas ($tgtName).",
                    panelLines = listOf("Todos devuelven sus cartas sobrantes al fondo del mazo", "No se pueden devolver cartas encadenadas"),
                    developmentCaption = "Cuando todos eligen sus sobrantes, todas las manos quedan igualadas.",
                    developmentLines = listOf("Se conserva el total exacto de 112 cartas."),
                    showPanelInDevelopment = true,
                    affectedCaption = "Ahora todos los jugadores tienen $minCount cartas en mano.",
                    resultBadge = "Todos igualan a $minCount cartas"
                )
            }
            SkillId.EPIDEMIA -> {
                ExecutionResult(
                    duringState = initiated,
                    afterState = initiated,
                    affectedIds = setOf(tgtId, thirdId, fourthId),
                    headline = "EPIDEMIA ACTIVA",
                    panelCaption = "No abre panel extra: se activa al instante sobre la mesa.",
                    panelLines = listOf("Duración: 10 turnos de la mesa", "$actName es inmune durante los 10 turnos"),
                    developmentCaption = "Si otro jugador lanza +2 o «Pierde Turno», también cae sobre los demás.",
                    developmentLines = listOf("No afecta a quien lo lanzó ni a $actName.", "Sin cadenas infinitas ni doble castigo."),
                    showPanelInDevelopment = true,
                    affectedCaption = "La mesa queda bajo el efecto de Epidemia.",
                    resultBadge = "Efectos contagiosos (10 turnos)"
                )
            }
            SkillId.SACRIFICIO -> {
                val resolved = ArcanaGameEngine.resolveSacrificio(initiated, sacrificedTurns = 2, random = rng)
                ExecutionResult(
                    duringState = initiated,
                    afterState = resolved,
                    affectedIds = setOf(actId, tgtId, thirdId, fourthId),
                    headline = "SACRIFICIO",
                    panelCaption = "El activador elige sacrificar 1, 2 o 3 próximos turnos (no cartas).",
                    panelLines = listOf(
                        "1 turno → cada rival roba 2 cartas",
                        "2 turnos → cada rival roba 4 cartas",
                        "3 turnos → cada rival roba 6 cartas"
                    ),
                    developmentCaption = "$actName sacrificó 2 turnos: cada rival roba 4 cartas en orden real de mesa.",
                    developmentLines = listOf(
                        "El turno de activación no cuenta y Domo no protege tu propio coste.",
                        "Cada rival con Domo bloquea únicamente su propio robo."
                    ),
                    showPanelInDevelopment = true,
                    affectedCaption = "Rivales reciben sus cartas completas uno a uno antes de pasar al siguiente.",
                    resultBadge = "2 turnos · +4 cartas/rival"
                )
            }
        }
    }

    private fun buildPresentation(
        skill: SkillSlot,
        skillId: SkillId,
        eventId: Long,
        actId: String,
        actName: String,
        tgtId: String?,
        tgtName: String?,
        color: CardColor?,
        headline: String
    ): SkillPresentationState = SkillPresentationState(
        id = eventId,
        skillId = skillId,
        skillName = skill.name,
        activatorId = actId,
        activatorName = actName,
        activatorRelSeatIndex = 0,
        targetId = tgtId,
        targetName = tgtName,
        targetRelSeatIndex = if (tgtId != null) 1 else null,
        colorParam = color,
        variantColor = color,
        headlineText = headline,
        durationMs = 2400L,
        playbackState = AnimationPlaybackState.BLOCKING
    )

    private fun buildDeltaCaption(before: EnCasaGameState, after: EnCasaGameState, skillId: SkillId): String {
        val changed = after.players.mapNotNull { ap ->
            val bp = before.players.find { it.id == ap.id } ?: return@mapNotNull null
            if (ap.hand.size != bp.hand.size) "${ap.name}: ${bp.hand.size} → ${ap.hand.size} cartas" else null
        }
        val newEffects = after.activeEffects.size - before.activeEffects.size
        return when {
            changed.isNotEmpty() -> changed.joinToString(" · ")
            newEffects > 0 -> "Se añadió el estado activo de «${SkillLibrary.byId(skillId).name}»."
            else -> "Los estados y manos de la mesa ya están actualizados."
        }
    }

    private fun buildDeltaLines(before: EnCasaGameState, after: EnCasaGameState, affectedIds: Set<String>): List<String> =
        after.players.map { ap ->
            val bp = before.players.find { it.id == ap.id }
            val beforeCount = bp?.hand?.size ?: ap.hand.size
            val marker = if (ap.id in affectedIds) "• " else "  "
            val locked = after.lockedCards.count { it.ownerPlayerId == ap.id }
            val lockSuffix = if (locked > 0) " ($locked bloq.)" else ""
            "$marker${ap.name}: $beforeCount → ${ap.hand.size} cartas$lockSuffix"
        }
}
