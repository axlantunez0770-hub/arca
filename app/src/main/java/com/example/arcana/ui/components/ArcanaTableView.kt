package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Transformación de pantalla para Reversa: ahora SIEMPRE permanece en reposo exacto
 * (cero rotación de pantalla). El efecto fluido de cambio de sentido ocurre exclusivamente
 * dentro de [ReversaTableOverlay] sobre la mesa.
 */
data class ReversaSpinTransform(
    val rotationZ: Float,
    val rotationX: Float,
    val scale: Float
) {
    companion object {
        val REST = ReversaSpinTransform(rotationZ = 0f, rotationX = 0f, scale = 1f)
    }
}

@Suppress("UNUSED_PARAMETER")
fun computeReversaSpinTransform(
    progress: Float,
    directionSign: Float,
    reducedMotion: Boolean
): ReversaSpinTransform = ReversaSpinTransform.REST

/**
 * Mesa oficial 2.5D de posada medieval de fantasía oscura para ARCANA («EN CASA» y «ONLINE»).
 * - El escenario entero es la posada con chimenea, ventanal lunar, velas y mesa circular tallada.
 * - Cada jugador (2 a 8) tiene su avatar estilizado en pedestal de color, placa metálica y
 *   abanico físico real de cartas boca abajo frente a él (conservando privacidad).
 * - El centro alberga el mazo 3D apilado (tocar para robar), la escalera física de las últimas
 *   3 cartas jugadas (tocar para lanzar) y dos flechas curvas doradas que invierten sentido.
 * - La mano del jugador activo reposa en abanico grande sobre el borde inferior de la mesa,
 *   sin antiguos botones inferiores de ROBAR/JUGAR.
 */
@Composable
fun ArcanaTableView(
    title: String,
    subtitle: String,
    game: EnCasaGameState,
    viewerPlayer: Player?,
    isViewerTurn: Boolean,
    anchorPlayerId: String? = null,
    seatCountsOverride: Map<String, Int>? = null,
    seatOfflineIds: Set<String> = emptySet(),
    bannerOverride: String? = null,
    bannerAccent: Color = AntiqueGoldBright,
    muted: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
    onBack: () -> Unit,
    topBarActions: @Composable RowScope.() -> Unit = {},
    onPlayCards: (List<String>) -> Unit,
    onDrawCard: () -> Unit,
    onPassTurn: () -> Unit,
    onInspectSpecial: (ArcanaCard) -> Unit,
    privacyVeilContent: (@Composable () -> Unit)? = null,
    botStatusContent: (@Composable () -> Unit)? = null,
    activeVisualEvent: VisualEvent? = null,
    activeCardFlights: List<VisualEvent> = emptyList(),
    activeCardDraw: CardDrawStep? = null,
    activeColorSearch: ColorSearchAnimState? = null,
    activeSkillPresentation: SkillPresentationState? = null,
    activeInstantNotification: InstantSkillNotification? = null,
    activeInstantNotifications: List<InstantSkillNotification> = emptyList(),
    activeTurnTransfer: TurnTransferState? = null,
    activeMezclaAnim: MezclaImperfectaAnimState? = null,
    skillAudio: ArcanaSkillAudio? = null,
    isSelectingTableTarget: Boolean = false,
    tableTargetPromptText: String = "Elige a un jugador de la mesa para que busque un color",
    allowSelfTableTarget: Boolean = true,
    selectableTargetIds: Set<String>? = null,
    selectedTableTargetIds: Set<String> = emptySet(),
    tableMultiSelectConfirmText: String? = null,
    onTableMultiSelectConfirm: (() -> Unit)? = null,
    onTableTargetClick: ((String) -> Unit)? = null,
    activeOjoExchange: OjoDeSenuExchangeAnimState? = null,
    activeDivideArena: DivideArenaAnimState? = null,
    onEffectClick: ((ActiveEffect) -> Unit)? = null,
    drawPileCountOverride: Int? = null,
    hiddenHandCardIds: Set<String> = emptySet(),
    isInteractionLocked: Boolean = false,
    activeNotification: String? = null,
    hudMessageMs: Long = 5000L,
    isBotThinking: Boolean = false,
    thinkingBotName: String = "",
    animationsEnabled: Boolean = true,
    reducedMotion: Boolean = false,
    isPaused: Boolean = false,
    eventTitle: TableEventTitleState? = null,
    activeReactions: Map<String, PlayerReactionEvent> = emptyMap(),
    onSendReaction: ((ReactionType) -> Unit)? = null,
    onAvatarClick: ((String) -> Unit)? = null,
    onUserInteract: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedCardIds by remember(game.turnNumber, game.currentPlayerIndex, viewerPlayer?.id) {
        mutableStateOf(emptyList<String>())
    }
    var transientError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(transientError, hudMessageMs) {
        val msg = transientError ?: return@LaunchedEffect
        delay(maxOf(hudMessageMs, ArcanaTiming.readingDurationMs(msg)).coerceIn(2000L, 12000L))
        transientError = null
    }

    val discardPulse = remember { Animatable(1f) }
    LaunchedEffect(game.lastActionEventId) {
        if (game.lastActionEventId > 0L) {
            discardPulse.snapTo(1.16f)
            discardPulse.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 360f))
        }
    }

    // Shared synchronized progress for Dust Arena floor + Thanos-snap card disintegration
    val divideDisintegrateProgress = remember(activeDivideArena?.id, activeDivideArena?.phase) {
        Animatable(0f)
    }
    LaunchedEffect(activeDivideArena?.id, activeDivideArena?.phase) {
        val arena = activeDivideArena
        if (arena?.phase == DivideArenaPhase.DISINTEGRATING) {
            divideDisintegrateProgress.snapTo(0f)
            divideDisintegrateProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = arena.durationMs.toInt().coerceIn(1800, 4000),
                    easing = LinearEasing
                )
            )
        } else {
            divideDisintegrateProgress.snapTo(0f)
        }
    }

    val shownDrawPileCount = drawPileCountOverride ?: game.drawPile.size
    val drawBounce = remember { Animatable(1f) }
    LaunchedEffect(shownDrawPileCount) {
        if (game.turnNumber > 0) {
            drawBounce.snapTo(1.08f)
            drawBounce.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 380f))
        }
    }

    val currentPlayer = game.currentPlayer
    var shownEpidemiaChainId by remember(game.matchId) { mutableStateOf<Long?>(null) }
    var activeEpidemiaChain by remember(game.matchId) { mutableStateOf<EpidemiaChainEvent?>(null) }
    LaunchedEffect(game.lastEpidemiaChain?.id, animationsEnabled, game.phase) {
        val evt = game.lastEpidemiaChain ?: return@LaunchedEffect
        if (evt.id != shownEpidemiaChainId && animationsEnabled && game.phase != GamePhase.DEALING) {
            shownEpidemiaChainId = evt.id
            activeEpidemiaChain = evt
        }
    }
    val hand = remember(viewerPlayer?.hand, hiddenHandCardIds) {
        if (hiddenHandCardIds.isEmpty()) viewerPlayer?.hand.orEmpty()
        else viewerPlayer?.hand.orEmpty().filterNot { it.id in hiddenHandCardIds }
    }
    val selectedCards = remember(hand, selectedCardIds) { hand.filter { it.id in selectedCardIds } }
    val (selectionValid, selectionErr) = remember(game, viewerPlayer, selectedCards) {
        if (viewerPlayer != null && selectedCards.isNotEmpty()) {
            ArcanaGameEngine.canChainCards(game, viewerPlayer, selectedCards)
        } else false to null
    }

    val activeError = transientError ?: if (isViewerTurn && selectedCards.isNotEmpty()) selectionErr else null
    val canEndTurnNow = isViewerTurn && !isInteractionLocked && game.canEndTurn
    val canDrawNow = isViewerTurn && !isInteractionLocked &&
        game.drawsThisTurn < DeckFactory.MAX_NORMAL_DRAW
    val handListState = rememberLazyListState()
    var prevHandSize by remember(viewerPlayer?.id) { mutableIntStateOf(hand.size) }
    LaunchedEffect(hand.size) {
        if (hand.size > prevHandSize && hand.isNotEmpty()) {
            handListState.animateScrollToItem(hand.lastIndex)
        }
        prevHandSize = hand.size
    }

    val firstSelectedNumeric = remember(selectedCards) {
        val first = selectedCards.firstOrNull()
        if (first?.kind == CardKind.NUMERIC) first.number else null
    }
    val hasBeggar = viewerPlayer != null && ArcanaGameEngine.hasBeggarCurse(game, viewerPlayer.id)
    val activeAccent = cardColorAccent(game.activeColor)

    // Precompute active-effect lookup sets once per game-state change (never repeat linear scans inside seat/card loops)
    val activeEffectsSnapshot = remember(game.activeEffects, game.lockedCards) {
        val active = game.activeEffects.filter { it.remainingTurns > 0 }
        val activeEffectIds = active.map { it.id }.toSet()
        val domeIds = active.filter { it.type == ActiveEffectType.DOMO_IMPENETRABLE }.mapNotNull { it.targetPlayerId }.toSet()
        val frozenIds = active.filter { it.type == ActiveEffectType.BAJO_CERO }.mapNotNull { it.targetPlayerId }.toSet()
        val epidemiaIds = active.filter { it.type == ActiveEffectType.EPIDEMIA }.map { it.sourcePlayerId }.toSet()
        val bonds = active.filter { it.type == ActiveEffectType.VINCULO_DE_SANGRE }
        val bondIds = bonds.flatMap { listOfNotNull(it.sourcePlayerId, it.targetPlayerId) }.toSet()
        val mfTargetId = active.firstOrNull { it.type == ActiveEffectType.MALA_FORTUNA }?.targetPlayerId
        val bannedColor = active.firstOrNull { it.type == ActiveEffectType.COLOR_PROHIBIDO }?.colorParam
        val lockedCountByPlayer = game.lockedCards
            .filter { it.effectId in activeEffectIds }
            .groupingBy { it.ownerPlayerId }
            .eachCount()
        val lockedCardIds = game.lockedCards.map { it.cardId }.toSet()
        TableEffectSnapshot(
            domeIds = domeIds,
            frozenIds = frozenIds,
            epidemiaIds = epidemiaIds,
            bonds = bonds,
            bondIds = bondIds,
            mfTargetId = mfTargetId,
            bannedColor = bannedColor,
            lockedCountByPlayer = lockedCountByPlayer,
            lockedCardIds = lockedCardIds
        )
    }

    // Keep infinite animation States UNREAD in composition scope -> 0 recompositions per frame!
    val animateAmbient = animationsEnabled && !reducedMotion
    val staticOne = remember { mutableFloatStateOf(0.82f) }
    val staticZero = remember { mutableFloatStateOf(0f) }
    val infinite = if (animateAmbient) rememberInfiniteTransition(label = "tavern_table_fx") else null

    val activeAuraPulseState: State<Float> = infinite?.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(980, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "active_aura_pulse"
    ) ?: staticOne
    val flamePulseState: State<Float> = infinite?.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(780, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "flame_pulse"
    ) ?: staticOne
    val dirPulseState: State<Float> = infinite?.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dir_pulse"
    ) ?: staticOne
    val shieldOrbitState: State<Float> = if (infinite != null && activeEffectsSnapshot.domeIds.isNotEmpty()) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
            label = "shield_orbit"
        )
    } else staticZero
    val bondPulseState: State<Float> = if (infinite != null && activeEffectsSnapshot.bonds.isNotEmpty()) {
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(920), RepeatMode.Reverse),
            label = "bond_pulse"
        )
    } else staticOne
    val bondFlowState: State<Float> = if (infinite != null && activeEffectsSnapshot.bonds.isNotEmpty()) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "bond_flow"
        )
    } else staticZero

    // Subtle occasional sonic pulse matching the active Blood Bond vein without excessive repetition
    LaunchedEffect(activeEffectsSnapshot.bonds.isNotEmpty(), skillAudio) {
        if (activeEffectsSnapshot.bonds.isNotEmpty() && skillAudio != null) {
            delay(2800L)
            while (activeEffectsSnapshot.bonds.isNotEmpty()) {
                skillAudio.playBloodVeinPulse()
                delay(6500L)
            }
        }
    }

    val activeAuraPulseProvider = remember(activeAuraPulseState) { { activeAuraPulseState.value } }
    val flamePulseProvider = remember(flamePulseState) { { flamePulseState.value } }
    val dirPulseProvider = remember(dirPulseState) { { dirPulseState.value } }
    val shieldOrbitProvider = remember(shieldOrbitState) { { shieldOrbitState.value } }

    // State-driven Soul Turn-Transfer Orb (synced with real turn-confirmation gate!)
    var localSoulFromId by remember(game.matchId) { mutableStateOf<String?>(null) }
    var localSoulToId by remember(game.matchId) { mutableStateOf<String?>(null) }
    var prevTurnPlayerId by remember(game.matchId) { mutableStateOf(currentPlayer?.id) }
    val soulProgress = remember(game.matchId) { Animatable(1f) }
    val effectiveSoulFromId = activeTurnTransfer?.fromPlayerId ?: localSoulFromId
    val effectiveSoulToId = activeTurnTransfer?.toPlayerId ?: localSoulToId
    val effectiveSoulDir = activeTurnTransfer?.direction ?: game.direction
    val effectiveSoulColor = activeTurnTransfer?.activeColor ?: game.activeColor

    LaunchedEffect(activeTurnTransfer?.id, animateAmbient) {
        val transfer = activeTurnTransfer ?: return@LaunchedEffect
        if (!animateAmbient) {
            soulProgress.snapTo(1f)
            return@LaunchedEffect
        }
        soulProgress.snapTo(0f)
        soulProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = transfer.durationMs.toInt().coerceIn(320, 1400), easing = FastOutSlowInEasing)
        )
    }

    // Lightweight visual fallback for Online mode where seat changes arrive via Firestore snapshots
    LaunchedEffect(currentPlayer?.id, game.turnNumber, animateAmbient, activeTurnTransfer?.id) {
        val nextId = currentPlayer?.id
        val prevId = prevTurnPlayerId
        if (activeTurnTransfer == null && animateAmbient && prevId != null && nextId != null && prevId != nextId && game.phase != GamePhase.FINISHED) {
            localSoulFromId = prevId
            localSoulToId = nextId
            soulProgress.snapTo(0f)
            soulProgress.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
            localSoulFromId = null
            localSoulToId = null
        }
        prevTurnPlayerId = nextId
    }

    val daltonismoActive = remember(game.activeEffects) {
        game.activeEffects.any { it.type == ActiveEffectType.DALTONISMO_GLOBAL && it.remainingTurns > 0 }
    }

    CompositionLocalProvider(LocalDaltonismoGlobalActive provides daltonismoActive) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0706))
            .testTag("arcana_table_root")
    ) {
        val density = LocalDensity.current
        val isWide = maxWidth >= 600.dp
        val fullW = with(density) { maxWidth.toPx() }
        val fullH = with(density) { maxHeight.toPx() }
        val compact = maxWidth < 400.dp || game.players.size >= 7
        val showHumanHand = privacyVeilContent == null && botStatusContent == null && viewerPlayer != null

        // Table geometry scaled naturally to leave breathing room for top HUD and bottom fanned hand
        val tableW = (fullW * (if (isWide) 0.84f else 0.96f)).coerceAtLeast(with(density) { 260.dp.toPx() })
        val tableH = (fullH * (if (isWide) 0.58f else 0.44f)).coerceAtLeast(with(density) { 210.dp.toPx() })
        val tableCenter = Offset(
            x = fullW * 0.5f,
            y = fullH * (if (showHumanHand) (if (isWide) 0.47f else 0.50f) else 0.53f)
        )

        val atmosphereRoulette = game.pendingProcedure?.type == PendingProcedureType.RULETA_RUSA
        val tableCamZoom by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (atmosphereRoulette && !reducedMotion) 1.06f else 1.0f,
            animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
            label = "table_roulette_zoom"
        )
        // 1. FULL-BLEED 2.5D MEDIEVAL TAVERN BACKDROP + CARVED TABLE + CURVED DIRECTION ARROWS
        ArcanaTavernBackdrop(
            tableCenter = tableCenter,
            tableWidth = tableW,
            tableHeight = tableH,
            activeColorAccent = activeAccent,
            direction = game.direction,
            flamePulseProvider = flamePulseProvider,
            dirPulseProvider = dirPulseProvider,
            isWideScreen = isWide,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = tableCamZoom
                    scaleY = tableCamZoom
                }
        )

        // 1B. DYNAMIC TABLE ATMOSPHERE — subtle temporary tint reacting to active skills (clears when effects end)
        val atmosphereColor = when {
            atmosphereRoulette -> Color(0xFF1A060B)
            activeEffectsSnapshot.frozenIds.isNotEmpty() -> Color(0xFF5CE1FF)
            activeEffectsSnapshot.epidemiaIds.isNotEmpty() -> Color(0xFF7B2CBF)
            activeEffectsSnapshot.mfTargetId != null -> Color(0xFF9C5EC4)
            activeEffectsSnapshot.bonds.isNotEmpty() -> ArcaneCrimson
            activeEffectsSnapshot.domeIds.isNotEmpty() -> Color(0xFF45D9FF)
            else -> null
        }
        val atmosphereAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = when {
                atmosphereRoulette -> 0.34f
                atmosphereColor != null -> 0.14f
                else -> 0f
            },
            animationSpec = tween(durationMillis = 480),
            label = "table_atmosphere_alpha"
        )
        if (atmosphereColor != null && atmosphereAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, atmosphereColor.copy(alpha = atmosphereAlpha)),
                        center = tableCenter,
                        radius = maxOf(size.width, size.height) * 0.62f
                    )
                )
            }
        }

        // Anchor seats PERMANENTLY on anchorPlayerId (default = player 0 / "yo" at bottom center)
        val resolvedAnchorId = anchorPlayerId ?: game.players.firstOrNull()?.id
        val anchorIndex = remember(game.players, resolvedAnchorId) {
            resolvedAnchorId?.let { id -> game.players.indexOfFirst { it.id == id } }
                ?.takeIf { it >= 0 } ?: 0
        }

        // Compute balanced non-overlapping seat angles (rel 0 = bottom center, opponents fan upper arc)
        val playerCount = game.players.size.coerceAtLeast(1)
        val seatAnglesRad = remember(playerCount) {
            computeSeatAngles(playerCount)
        }
        val seatRx = tableW * when {
            playerCount <= 3 -> if (isWide) 0.44f else 0.42f
            playerCount <= 5 -> if (isWide) 0.455f else 0.445f
            else -> if (isWide) 0.47f else 0.46f
        }
        val seatRy = tableH * when {
            playerCount <= 2 -> if (isWide) 0.45f else 0.46f
            playerCount <= 5 -> if (isWide) 0.47f else 0.485f
            else -> if (isWide) 0.48f else 0.495f
        }
        val topSafeSeatY = with(density) { (if (isWide) 152.dp else 174.dp).toPx() }
        val sideSafeSeatX = with(density) { (if (isWide) 56.dp else 44.dp).toPx() }
        val seatCoords = remember(playerCount, anchorIndex, tableCenter, seatRx, seatRy, topSafeSeatY, sideSafeSeatX, fullW) {
            val n = playerCount
            game.players.indices.map { i ->
                val rel = (i - anchorIndex + n) % n
                val a = seatAnglesRad.getOrElse(rel) { PI / 2.0 }
                if (rel == 0) {
                    // Hero seat sits neatly at bottom rim beneath the semicircular player hand
                    Offset(tableCenter.x, (tableCenter.y + tableH * 0.55f).coerceAtMost(fullH - with(density) { 46.dp.toPx() }))
                } else {
                    Offset(
                        x = (tableCenter.x + seatRx * cos(a).toFloat()).coerceIn(sideSafeSeatX, (fullW - sideSafeSeatX).coerceAtLeast(sideSafeSeatX)),
                        y = (tableCenter.y + seatRy * sin(a).toFloat()).coerceAtLeast(topSafeSeatY)
                    )
                }
            }
        }

        // Pulsing crimson DNA double-helix / entwined blood veins across the mahogany table surface
        if (activeEffectsSnapshot.bonds.isNotEmpty()) {
            val strandAPath = remember { androidx.compose.ui.graphics.Path() }
            val strandBPath = remember { androidx.compose.ui.graphics.Path() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bPulse = bondPulseState.value
                val flowBase = bondFlowState.value
                val phaseShift = if (reducedMotion) 0f else flowBase * 2.0f * PI.toFloat()
                activeEffectsSnapshot.bonds.forEach { bond ->
                    val sIdx = game.players.indexOfFirst { it.id == bond.sourcePlayerId }
                    val tIdx = game.players.indexOfFirst { it.id == bond.targetPlayerId }
                    if (sIdx in seatCoords.indices && tIdx in seatCoords.indices) {
                        val start = seatCoords[sIdx]
                        val end = seatCoords[tIdx]
                        val ctrl = Offset(
                            x = (start.x + end.x) * 0.30f + tableCenter.x * 0.40f,
                            y = (start.y + end.y) * 0.30f + tableCenter.y * 0.40f
                        )
                        val dx = end.x - start.x
                        val dy = end.y - start.y
                        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                        val nx = -dy / len
                        val ny = dx / len

                        strandAPath.reset()
                        strandBPath.reset()
                        val segs = 28
                        for (s in 0..segs) {
                            val u = s.toFloat() / segs
                            val inv = 1f - u
                            val bx = inv * inv * start.x + 2f * inv * u * ctrl.x + u * u * end.x
                            val by = inv * inv * start.y + 2f * inv * u * ctrl.y + u * u * end.y
                            val env = sin(u * PI).toFloat()
                            val wave = sin(u * PI * 4.5f - phaseShift).toFloat() * 8.5f * env
                            if (s == 0) {
                                strandAPath.moveTo(bx + nx * wave, by + ny * wave)
                                strandBPath.moveTo(bx - nx * wave, by - ny * wave)
                            } else {
                                strandAPath.lineTo(bx + nx * wave, by + ny * wave)
                                strandBPath.lineTo(bx - nx * wave, by - ny * wave)
                            }
                        }

                        // Base-pair cross rungs linking both crimson DNA strands
                        val rungs = 10
                        for (k in 1..rungs) {
                            val u = k.toFloat() / (rungs + 1)
                            val inv = 1f - u
                            val bx = inv * inv * start.x + 2f * inv * u * ctrl.x + u * u * end.x
                            val by = inv * inv * start.y + 2f * inv * u * ctrl.y + u * u * end.y
                            val env = sin(u * PI).toFloat()
                            val wave = sin(u * PI * 4.5f - phaseShift).toFloat() * 8.5f * env
                            drawLine(
                                color = Color(0xFFFFB0BD).copy(alpha = 0.45f + 0.25f * bPulse),
                                start = Offset(bx - nx * wave, by - ny * wave),
                                end = Offset(bx + nx * wave, by + ny * wave),
                                strokeWidth = 1.8f,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }

                        // 1. Soft crimson ambient glow
                        drawPath(strandAPath, ArcaneCrimson.copy(alpha = 0.20f + 0.10f * bPulse), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 11f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawPath(strandBPath, ArcaneCrimson.copy(alpha = 0.18f + 0.10f * bPulse), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 11f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        // 2. Dark organic vein walls
                        drawPath(strandAPath, Color(0xCC5E0A1B), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawPath(strandBPath, Color(0xCC5E0A1B), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        // 3. Bright pulsing dual crimson strands
                        drawPath(strandAPath, Color(0xFFFF4D6D).copy(alpha = 0.65f + 0.30f * bPulse), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        drawPath(strandBPath, Color(0xFFFF8AA0).copy(alpha = 0.60f + 0.28f * bPulse), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round))

                        // 4. Discrete unidirectional pulse nodes flowing along the DNA helix
                        if (!reducedMotion) {
                            for (d in 0..2) {
                                val u = (flowBase + d / 3f) % 1f
                                val inv = 1f - u
                                val bx = inv * inv * start.x + 2f * inv * u * ctrl.x + u * u * end.x
                                val by = inv * inv * start.y + 2f * inv * u * ctrl.y + u * u * end.y
                                val env = sin(u * PI).toFloat()
                                val wave = sin(u * PI * 4.5f - phaseShift).toFloat() * 8.5f * env
                                val sign = if (d % 2 == 0) 1f else -1f
                                drawCircle(Color(0xFFFFD0DA).copy(alpha = 0.88f), radius = 3.2f, center = Offset(bx + nx * wave * sign, by + ny * wave * sign))
                            }
                        }

                        // 5. Subtle glowing anchor rings near both seats
                        drawCircle(ArcaneCrimson.copy(alpha = 0.32f * bPulse), radius = 24f, center = start, style = androidx.compose.ui.graphics.drawscope.Stroke(2.0f))
                        drawCircle(Color(0xFFFF4D6D).copy(alpha = 0.42f * bPulse), radius = 26f, center = end, style = androidx.compose.ui.graphics.drawscope.Stroke(2.4f))
                    }
                }
            }
        }

        // 2. OPPONENT PHYSICAL SEMICIRCULAR CARD BACKS (curved toward each owner, outer arc toward table center)
        val oppCardW: Dp = when {
            isWide && playerCount <= 4 -> 26.dp
            isWide && playerCount <= 6 -> 23.dp
            isWide -> 20.dp
            playerCount <= 3 -> 21.dp
            playerCount <= 5 -> 18.dp
            playerCount == 6 -> 16.5.dp
            else -> 15.dp
        }
        val oppCardH: Dp = oppCardW * 1.44f
        val fanPull = when {
            playerCount <= 2 -> if (isWide) 0.30f else 0.32f
            playerCount <= 4 -> if (isWide) 0.33f else 0.35f
            playerCount <= 6 -> if (isWide) 0.34f else 0.36f
            else -> if (isWide) 0.32f else 0.34f
        }
        val fanBoxW = if (isWide) 120.dp else if (playerCount >= 7) 88.dp else 104.dp
        val fanBoxH = if (isWide) 60.dp else if (playerCount >= 7) 44.dp else 52.dp
        val fanHalfWpx = with(density) { (fanBoxW * 0.5f).toPx() }
        val fanHalfHpx = with(density) { (fanBoxH * 0.5f).toPx() }
        val fanSafeMarginX = with(density) { (if (isWide) 40.dp else 30.dp).toPx() }
        val fanSafeTopY = with(density) { (if (isWide) 118.dp else 134.dp).toPx() }

        game.players.forEachIndexed { idx, p ->
            val rel = (idx - anchorIndex + game.players.size) % game.players.size.coerceAtLeast(1)
            if (rel == 0) return@forEachIndexed
            val pos = seatCoords[idx]
            val rawFanX = pos.x + (tableCenter.x - pos.x) * fanPull
            val rawFanY = pos.y + (tableCenter.y - pos.y) * fanPull
            val fanCenter = Offset(
                x = rawFanX.coerceIn(fanSafeMarginX, (fullW - fanSafeMarginX).coerceAtLeast(fanSafeMarginX)),
                y = rawFanY.coerceAtLeast(fanSafeTopY)
            )
            // Orient fan radially so the bottom of the cards faces their owner and the curved top opens toward table center.
            val dx = tableCenter.x - pos.x
            val dy = tableCenter.y - pos.y
            val rotDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
            val cardCount = seatCountsOverride?.get(p.id) ?: p.hand.size
            val lockedCount = activeEffectsSnapshot.lockedCountByPlayer[p.id] ?: 0
            Box(
                modifier = Modifier.offset {
                    IntOffset(
                        x = (fanCenter.x - fanHalfWpx).roundToInt(),
                        y = (fanCenter.y - fanHalfHpx).roundToInt()
                    )
                }.width(fanBoxW).height(fanBoxH),
                contentAlignment = Alignment.Center
            ) {
                OpponentCardFan(
                    cardCount = cardCount,
                    lockedCount = lockedCount,
                    angleTowardCenterDeg = rotDeg,
                    cardW = oppCardW,
                    cardH = oppCardH
                )
            }
        }

        // 3. OPPONENT 3D FANTASY AVATARS + PEDESTALS + NAME PLAQUES
        val seatBoxHalfW = with(density) { (if (compact) 38.dp else 48.dp).toPx() }
        val seatBoxHalfH = with(density) { (if (compact) 46.dp else 56.dp).toPx() }
        game.players.forEachIndexed { idx, p ->
            val rel = (idx - anchorIndex + game.players.size) % game.players.size.coerceAtLeast(1)
            if (rel == 0) return@forEachIndexed
            val pos = seatCoords[idx]
            val isActive = p.id == currentPlayer?.id
            val cardCount = seatCountsOverride?.get(p.id) ?: p.hand.size
            val faceDir = if (pos.x <= tableCenter.x + 6f) 1f else -1f

            val isSkippedTarget = activeVisualEvent?.type == VisualEventType.SKIP_TURN && activeVisualEvent.targetId == p.id
            TavernPlayerSeat(
                name = p.name,
                playerType = p.type,
                difficulty = p.difficulty,
                cardCount = cardCount,
                relSeatIndex = rel,
                faceDirection = faceDir,
                isBottomViewer = false,
                isActive = isActive,
                isOffline = p.id in seatOfflineIds,
                activeAuraPulseProvider = activeAuraPulseProvider,
                shieldOrbitProvider = shieldOrbitProvider,
                hasDome = p.id in activeEffectsSnapshot.domeIds,
                isFrozen = p.id in activeEffectsSnapshot.frozenIds,
                hasChains = (activeEffectsSnapshot.lockedCountByPlayer[p.id] ?: 0) > 0,
                hasEpidemia = p.id in activeEffectsSnapshot.epidemiaIds,
                hasBond = p.id in activeEffectsSnapshot.bondIds,
                hasJinx = activeEffectsSnapshot.mfTargetId == p.id,
                hasBeggar = ArcanaGameEngine.hasBeggarCurse(game, p.id),
                pendingSkipCount = game.pendingForcedSkips[p.id] ?: 0,
                isSelectableTarget = isSelectingTableTarget && (selectableTargetIds == null || p.id in selectableTargetIds),
                isSelectedTarget = isSelectingTableTarget && p.id in selectedTableTargetIds,
                isDimmedForSelection = isSelectingTableTarget && selectableTargetIds != null && p.id !in selectableTargetIds,
                onSeatClick = if (isSelectingTableTarget && onTableTargetClick != null && (selectableTargetIds == null || p.id in selectableTargetIds)) {
                    { onUserInteract?.invoke(); onTableTargetClick(p.id) }
                } else null,
                onAvatarTap = if (!isSelectingTableTarget && onAvatarClick != null) {
                    { onUserInteract?.invoke(); onAvatarClick(p.id) }
                } else null,
                characterId = p.characterId,
                idlePhaseProvider = if (reducedMotion || isPaused) null else activeAuraPulseProvider,
                compact = compact,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (pos.x - seatBoxHalfW).roundToInt(),
                            y = (pos.y - seatBoxHalfH).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        if (isSkippedTarget && !reducedMotion) {
                            val shock = activeAuraPulseProvider()
                            translationX = kotlin.math.sin(shock * Math.PI * 6).toFloat() * 5.5f
                            translationY = 4f
                            scaleX = 0.94f
                            scaleY = 0.94f
                        }
                    }
            )
        }

        // 4. CENTER: 3D Stacked Draw Pile (left) + Physical 3-Card Staircase Discard Pile (right)
        val pileCardW: Dp = if (isWide) 78.dp else 62.dp
        val pileCardH: Dp = if (isWide) 114.dp else 92.dp
        val pileGap: Dp = if (isWide) 30.dp else 18.dp
        val drawPileCenter = Offset(
            x = tableCenter.x - with(density) { (pileCardW / 2 + pileGap / 2).toPx() },
            y = tableCenter.y
        )
        val discardPileCenter = Offset(
            x = tableCenter.x + with(density) { (pileCardW / 2 + pileGap / 2).toPx() },
            y = tableCenter.y
        )
        val centerRowHalfW = with(density) { (pileCardW + pileGap / 2 + 22.dp).toPx() }
        val centerRowHalfH = with(density) { (pileCardH / 2 + 18.dp).toPx() }

        val divideArenaRadiusPx = with(density) { (pileCardW * 2.25f + pileGap).toPx() }
            .coerceAtLeast(centerRowHalfW * 1.48f)

        // 3A-0. COLOR PROHIBIDO — Sello arcano incrustado persistentemente debajo de los mazos mientras dura la prohibición
        if (activeSkillPresentation?.skillId != SkillId.COLOR_PROHIBIDO) {
            activeEffectsSnapshot.bannedColor?.let { bannedCol ->
                ColorProhibidoTableSealFloor(
                    bannedColor = bannedCol,
                    tableCenter = tableCenter,
                    arenaRadiusPx = divideArenaRadiusPx * 0.94f,
                    reducedMotion = reducedMotion || isPaused
                )
            }
        }

        // 3A. DIVIDE Y VENCERÁS — ARENA DE POLVO integrada sobre la mesa, DEBAJO de los mazos centrales
        activeDivideArena?.let { arena ->
            DivideDustArenaFloor(
                arena = arena,
                tableCenter = tableCenter,
                arenaRadiusPx = divideArenaRadiusPx,
                disintegrateProgress = divideDisintegrateProgress.value,
                reducedMotion = reducedMotion || isPaused
            )
        }

        // 3B. DIRECTION INDICATOR ARROWS — rendered UNDERNEATH the center card piles (never covering cards!)
        ArcanaDirectionArrowsOverlay(
            center = tableCenter,
            pileCardW = pileCardW,
            pileCardH = pileCardH,
            pileGap = pileGap,
            direction = game.direction,
            activeColor = activeAccent,
            dirPulseProvider = dirPulseProvider,
            reducedMotion = reducedMotion || isPaused
        )

        Row(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (tableCenter.x - centerRowHalfW).roundToInt(),
                        y = (tableCenter.y - centerRowHalfH).roundToInt()
                    )
                }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(pileGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Draw Pile — physical 3D thickness layers, direct tap to draw!
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .testTag("draw_pile_tap")
                        .graphicsLayer {
                            alpha = if (canDrawNow) 1f else 0.84f
                            scaleX = drawBounce.value
                            scaleY = drawBounce.value
                        }
                ) {
                    val stackLayers = (shownDrawPileCount / 14).coerceIn(1, 5)
                    for (layer in stackLayers downTo 1) {
                        ArcanaCardBack(
                            width = pileCardW,
                            height = pileCardH,
                            modifier = Modifier.offset(x = (-layer * 1.4f).dp, y = (layer * 2.2f).dp)
                        )
                    }
                    ArcanaCardBack(
                        width = pileCardW,
                        height = pileCardH,
                        badgeCount = shownDrawPileCount,
                        onClick = {
                            onUserInteract?.invoke()
                            if (canDrawNow) onDrawCard()
                        }
                    )
                }
                Text(
                    text = when {
                        canDrawNow && hasBeggar -> "PEDIR"
                        canDrawNow -> "ROBAR ${game.drawsThisTurn}/4"
                        game.deckRecycleCount > 0 -> "Rec. ${game.deckRecycleCount}"
                        else -> "MAZO"
                    },
                    color = if (canDrawNow) AntiqueGoldBright else Color(0xFFD9C7AA),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }

            // Discard Pile — physical overlapping staircase of last 3 cards + active color infusion!
            val lastThree = game.discardPile.takeLast(4)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(pileCardW + 26.dp)
                        .height(pileCardH + 14.dp)
                        .testTag("discard_pile_tap")
                        .graphicsLayer {
                            scaleX = discardPulse.value
                            scaleY = discardPulse.value
                        }
                        .clickable(enabled = isViewerTurn && !isInteractionLocked && selectedCards.isNotEmpty()) {
                            if (!selectionValid) {
                                transientError = selectionErr ?: "No puedes jugar estas cartas ahora."
                            } else {
                                onPlayCards(selectedCardIds)
                                selectedCardIds = emptyList()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isViewerTurn && selectedCards.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(pileCardW + 14.dp, pileCardH + 12.dp)
                                .offset(x = 6.dp, y = 2.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 2.2.dp,
                                    color = if (selectionValid) AntiqueGoldBright else ArcaneCrimson,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        )
                    }

                    lastThree.forEachIndexed { idx, card ->
                        val depthFromTop = lastThree.lastIndex - idx
                        val offsetX = (-12 * depthFromTop + 8).dp
                        val offsetY = (5 * depthFromTop - 1).dp
                        val rotation = (-9f * depthFromTop)
                        ArcanaCardView(
                            card = card,
                            width = pileCardW,
                            height = pileCardH,
                            playable = depthFromTop == 0,
                            infusedColor = if (depthFromTop == 0) game.activeColor else null,
                            modifier = Modifier
                                .offset(x = offsetX, y = offsetY)
                                .graphicsLayer {
                                    rotationZ = rotation
                                    alpha = when (depthFromTop) {
                                        0 -> 1f
                                        1 -> 0.90f
                                        2 -> 0.78f
                                        else -> 0.65f
                                    }
                                },
                            onClick = if (depthFromTop == 0 && isViewerTurn && !isInteractionLocked && selectedCards.isNotEmpty()) {
                                {
                                    if (!selectionValid) {
                                        transientError = selectionErr ?: "No puedes jugar estas cartas ahora."
                                    } else {
                                        onPlayCards(selectedCardIds)
                                        selectedCardIds = emptyList()
                                    }
                                }
                            } else null,
                            onLongClick = { onInspectSpecial(card) }
                        )
                    }
                }
                if (isViewerTurn && selectedCards.isNotEmpty()) {
                    Text(
                        text = "TOCA PARA JUGAR (${selectedCards.size})",
                        color = if (selectionValid) AntiqueGoldBright else ArcaneCrimson,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )
                } else {
                    val (cBg, _) = cardColorPair(game.activeColor)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(cBg)
                            .border(1.dp, AntiqueGoldBright.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = game.activeColor.label.uppercase(),
                            color = if (game.activeColor == CardColor.AMARILLO) Color(0xFF1F1605) else Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 5. BOTTOM HERO PLAYER (Back-view mage + Fanned Selectable Cards resting directly on the wooden table!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                privacyVeilContent != null -> {
                    Surface(
                        color = Color(0xE8160F13),
                        border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
                    ) { privacyVeilContent() }
                }
                botStatusContent != null -> {
                    Surface(
                        color = Color(0xE0160F13),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                    ) { botStatusContent() }
                }
                viewerPlayer != null -> {
                    val anchorPlayer = game.players.getOrNull(anchorIndex) ?: viewerPlayer
                    val isAnchorActive = anchorPlayer.id == currentPlayer?.id
                    val anchorCardCount = seatCountsOverride?.get(anchorPlayer.id) ?: anchorPlayer.hand.size

                    // Subtle dark vignette fading seamlessly into the wooden table (no solid box!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xAA0C0706), Color(0xE6090504))
                                )
                            )
                            .padding(top = 8.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AnimatedVisibility(visible = activeError != null) {
                            Surface(
                                color = ArcaneCrimson.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ArcaneCrimson.copy(alpha = 0.9f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 480.dp)
                                    .padding(horizontal = 14.dp)
                                    .testTag("incompatible_cards_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "NO PUEDES JUGAR ESTAS CARTAS JUNTAS",
                                        color = Color(0xFFFFB4BE),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = activeError.orEmpty(),
                                        color = ParchmentText,
                                        fontSize = 9.5.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Large Selectable Hand Fan resting directly on the mahogany table edge
                        val unlockedHand = remember(hand, activeEffectsSnapshot.lockedCardIds) {
                            hand.filterNot { it.id in activeEffectsSnapshot.lockedCardIds }
                        }
                        val lockedHand = remember(hand, activeEffectsSnapshot.lockedCardIds) {
                            hand.filter { it.id in activeEffectsSnapshot.lockedCardIds }
                        }
                        val viewerBannedColor = remember(game.activeEffects, viewerPlayer.id) {
                            ArcanaGameEngine.bannedColorForPlayer(game, viewerPlayer.id)
                        }
                        val playableCardIds = remember(game, unlockedHand, viewerPlayer.id) {
                            unlockedHand.filter { ArcanaGameEngine.canPlayCard(game, it, playerId = viewerPlayer.id) }.map { it.id }.toSet()
                        }
                        val chainStarterNumbers = remember(unlockedHand, playableCardIds, viewerBannedColor) {
                            if (unlockedHand.size <= 1) emptySet()
                            else unlockedHand
                                .filter { it.kind == CardKind.NUMERIC && it.number != null && it.id in playableCardIds }
                                .mapNotNull { it.number }
                                .toSet()
                        }
                        ArcanaSemicircleHandFan(
                            unlockedHand = unlockedHand,
                            lockedHand = lockedHand,
                            game = game,
                            selectedCardIds = selectedCardIds,
                            playableCardIds = playableCardIds,
                            chainStarterNumbers = chainStarterNumbers,
                            firstSelectedNumeric = firstSelectedNumeric,
                            bannedColor = viewerBannedColor,
                            isViewerTurn = isViewerTurn,
                            isWide = isWide,
                            onCardClick = { card, canPlaySolo, canStartChain, canChainMatch ->
                                onUserInteract?.invoke()
                                if (!isViewerTurn || isInteractionLocked) return@ArcanaSemicircleHandFan
                                val isSelected = card.id in selectedCardIds
                                if (isSelected) {
                                    selectedCardIds = selectedCardIds - card.id
                                } else if (selectedCardIds.isEmpty()) {
                                    if (canPlaySolo || canStartChain) {
                                        selectedCardIds = listOf(card.id)
                                    } else {
                                        transientError = "No puedes jugar ${card.shortLabel()} sobre ${game.activeColor.label} / ${game.topDiscard?.displayTitle()}."
                                    }
                                } else if (canChainMatch) {
                                    if (selectedCardIds.size + 1 >= hand.size) {
                                        transientError = "Tu última carta debe jugarse individualmente."
                                    } else {
                                        selectedCardIds = selectedCardIds + card.id
                                    }
                                } else {
                                    transientError = "Solo puedes combinar cartas numéricas con el mismo número ($firstSelectedNumeric)."
                                }
                            },
                            onInspectSpecial = onInspectSpecial
                        )

                        // Self / Local Player Seat Box (matching opponent bot seats: Character + J badge + Name + Card Count + Effects below)
                        // Positioned cleanly in the bottom strip so it NEVER overlaps the hand cards.
                        val viewerHasDome = viewerPlayer.id in activeEffectsSnapshot.domeIds
                        val viewerIsFrozen = viewerPlayer.id in activeEffectsSnapshot.frozenIds
                        val viewerHasChains = (activeEffectsSnapshot.lockedCountByPlayer[viewerPlayer.id] ?: 0) > 0
                        val viewerHasEpidemia = viewerPlayer.id in activeEffectsSnapshot.epidemiaIds
                        val viewerHasBond = viewerPlayer.id in activeEffectsSnapshot.bondIds
                        val viewerHasJinx = activeEffectsSnapshot.mfTargetId == viewerPlayer.id
                        val viewerHasBeggar = ArcanaGameEngine.hasBeggarCurse(game, viewerPlayer.id)
                        val viewerPendingSkips = game.pendingForcedSkips[viewerPlayer.id] ?: 0
                        val viewerChar = remember(viewerPlayer.characterId, anchorIndex) {
                            ArcanaCharacters.resolve(viewerPlayer.characterId, anchorIndex)
                        }
                        val viewerEffects = remember(game.activeEffects, viewerPlayer.id) {
                            game.activeEffects.filter {
                                it.remainingTurns > 0 && (
                                    it.targetPlayerId == viewerPlayer.id ||
                                        (it.type == ActiveEffectType.VINCULO_DE_SANGRE && it.sourcePlayerId == viewerPlayer.id) ||
                                        (it.type == ActiveEffectType.EPIDEMIA && it.sourcePlayerId == viewerPlayer.id) ||
                                        (it.type == ActiveEffectType.COLOR_PROHIBIDO && it.sourcePlayerId == viewerPlayer.id)
                                    )
                            }
                        }
                        val canPickSelf = isSelectingTableTarget && allowSelfTableTarget && onTableTargetClick != null &&
                            (selectableTargetIds == null || anchorPlayer.id in selectableTargetIds)
                        val isSelfSelected = isSelectingTableTarget && anchorPlayer.id in selectedTableTargetIds
                        val selfBorder = when {
                            isSelfSelected -> Color(0xFF4BF29E)
                            canPickSelf -> AntiqueGoldBright
                            isAnchorActive -> Color(0xFFFFF8DC)
                            viewerIsFrozen -> Color(0xFFBDF2FF)
                            viewerHasDome -> Color(0xFF7BE8FF)
                            viewerHasBond -> ArcaneCrimson
                            viewerHasJinx -> Color(0xFF9C5EC4)
                            else -> viewerChar.glow.copy(alpha = 0.90f)
                        }
                        val heroBoxClick = when {
                            canPickSelf -> Modifier.clickable { onUserInteract?.invoke(); onTableTargetClick(anchorPlayer.id) }
                            onAvatarClick != null -> Modifier.clickable { onUserInteract?.invoke(); onAvatarClick(viewerPlayer.id) }
                            else -> Modifier
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            // Matching compact player seat box ("cuadrito de jugador")
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                border = BorderStroke(if (isAnchorActive || canPickSelf || isSelfSelected) 2.dp else 1.3.dp, selfBorder),
                                modifier = Modifier
                                    .shadow(
                                        elevation = if (isAnchorActive) 8.dp else 4.dp,
                                        shape = RoundedCornerShape(12.dp),
                                        ambientColor = if (isAnchorActive) Color(0xFFFFF3C4) else viewerChar.deep,
                                        spotColor = selfBorder
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            when {
                                                isSelfSelected -> listOf(Color(0xF51A4A36), Color(0xF50B241A))
                                                isAnchorActive -> listOf(Color(0xFA543F20), Color(0xFA22170A))
                                                viewerIsFrozen -> listOf(Color(0xF21B425E), Color(0xF20D2336))
                                                else -> listOf(Color(0xEE1F1824), Color(0xEE0D0912))
                                            }
                                        )
                                    )
                                    .then(heroBoxClick)
                                    .testTag("self_player_seat_box")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(modifier = Modifier.size(34.dp)) {
                                            CharacterPortraitBox(
                                                character = viewerChar,
                                                selected = isAnchorActive,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            // Crisp "J" badge matching opponent seat type tags
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .offset(x = (-3).dp, y = (-3).dp)
                                                    .size(14.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFF1F9D5A))
                                                    .border(0.8.dp, Color(0xFFCFFFE5), RoundedCornerShape(4.dp))
                                            ) {
                                                Text(
                                                    text = "J",
                                                    color = Color.White,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = viewerPlayer.name,
                                                color = if (isAnchorActive || isSelfSelected) Color.White else ParchmentText,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 112.dp)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(if (anchorCardCount <= 2) ArcaneCrimson else viewerChar.deep)
                                                        .border(0.7.dp, if (anchorCardCount <= 2) Color(0xFFFFB0BD) else viewerChar.rim, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                ) {
                                                    Text(
                                                        text = "$anchorCardCount",
                                                        color = Color.White,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                                Text(
                                                    text = "JUG",
                                                    color = Color(0xFF8BF0B6),
                                                    fontSize = 7.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                if (viewerHasBond) BloodBondDnaMiniIcon(tint = ArcaneCrimson, size = 10.dp)
                                                if (viewerHasJinx) {
                                                    Icon(Icons.Rounded.Thunderstorm, "Mala Fortuna activa", tint = Color(0xFFC28CF0), modifier = Modifier.size(11.dp))
                                                }
                                                if (viewerPendingSkips > 0) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(Color(0xE66E1024))
                                                            .border(0.7.dp, Color(0xFFFF7AA2), RoundedCornerShape(5.dp))
                                                            .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(Icons.Rounded.Block, "Turnos perdidos", tint = Color(0xFFFF9AB8), modifier = Modifier.size(9.dp))
                                                        Text("$viewerPendingSkips", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    // Active effects placed directly UNDER the player's own seat box
                                    if (viewerEffects.isNotEmpty() || viewerHasChains || viewerHasBeggar) {
                                        Row(
                                            modifier = Modifier
                                                .widthIn(max = 196.dp)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            viewerEffects.forEach { eff ->
                                                val pillColor = when (eff.type) {
                                                    ActiveEffectType.BAJO_CERO -> Color(0xFF8DE9FF)
                                                    ActiveEffectType.DOMO_IMPENETRABLE -> Color(0xFF7BE8FF)
                                                    ActiveEffectType.VINCULO_DE_SANGRE -> ArcaneCrimson
                                                    ActiveEffectType.MALA_FORTUNA -> Color(0xFFC28CF0)
                                                    ActiveEffectType.EPIDEMIA -> Color(0xFFBA7BFF)
                                                    ActiveEffectType.COLOR_PROHIBIDO -> cardColorAccent(eff.colorParam)
                                                    else -> AntiqueGoldBright
                                                }
                                                val shortLbl = when (eff.type) {
                                                    ActiveEffectType.COLOR_PROHIBIDO -> "Proh. ${eff.colorParam?.label?.take(3) ?: ""}"
                                                    else -> eff.type.label.split(" ").first()
                                                }
                                                Surface(
                                                    onClick = { onEffectClick?.invoke(eff) },
                                                    enabled = onEffectClick != null,
                                                    color = ObsidianNight.copy(alpha = 0.90f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(0.8.dp, pillColor.copy(alpha = 0.85f)),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("local_hud_effect_${eff.type.name}")
                                                ) {
                                                    Text(
                                                        text = "$shortLbl ${eff.remainingTurns}t",
                                                        color = pillColor,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    )
                                                }
                                            }
                                            if (viewerHasChains && viewerEffects.none { it.type == ActiveEffectType.CADENAS_PERPETUAS }) {
                                                Surface(
                                                    color = ObsidianNight.copy(alpha = 0.90f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(0.8.dp, Color(0xFFB5A996))
                                                ) {
                                                    Text("Cadenas", color = Color(0xFFD5C8B5), fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        !isViewerTurn -> "Turno de ${currentPlayer?.name ?: "..."}"
                                        selectedCards.isNotEmpty() -> "Toca el descarte"
                                        else -> "Tu turno"
                                    },
                                    color = if (isViewerTurn) AntiqueGoldBright else MutedAsh,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (onSendReaction != null) {
                                    ReactionTriggerButton(
                                        onSelectReaction = { reaction ->
                                            onUserInteract?.invoke()
                                            onSendReaction(reaction)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5B. ICE-CRACKING THAW ANIMATION — fires on the exact seat coordinate when Bajo Cero expires
        var activeThawEvent by remember(game.matchId) { mutableStateOf<ExpiredEffectEvent?>(null) }
        LaunchedEffect(game.recentlyExpired) {
            val thaw = game.recentlyExpired.firstOrNull { it.label.equals("Bajo Cero", ignoreCase = true) }
            if (thaw != null && thaw.id != activeThawEvent?.id) {
                activeThawEvent = thaw
                skillAudio?.playBajoCeroThaw(eventKey = "table_thaw_${thaw.id}")
                delay(if (reducedMotion) 450L else 1250L)
                activeThawEvent = null
            }
        }
        activeThawEvent?.let { thaw ->
            val targetIdx = game.players.indexOfFirst { it.name == thaw.targetName }
            val thawCenter = seatCoords.getOrNull(targetIdx) ?: tableCenter
            BajoCeroThawBurstOverlay(
                center = thawCenter,
                effectId = thaw.id,
                reducedMotion = reducedMotion
            )
        }

        // 6. TRANSLUCENT TOP BAR & ACTIVE EFFECTS HUD floating cleanly over the tavern stone wall
        Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xD80D080A), Color(0x900D080A), Color.Transparent)
                        )
                    )
            ) {
                ArcanaTopBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    muted = muted,
                    onToggleMute = onToggleMute,
                    actions = topBarActions
                )
            }
            // Show inline error banner ONLY for real validation/connection errors (never routine game banners!)
            val errorBannerText = bannerOverride?.takeIf { bannerAccent == ArcaneCrimson && it.isNotBlank() }
            AnimatedVisibility(visible = !errorBannerText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xD92B0D14))
                        .border(0.8.dp, ArcaneCrimson.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = errorBannerText.orEmpty(),
                        color = Color(0xFFFFB4BE),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            val mergedInstantNotifs = remember(activeInstantNotifications, activeInstantNotification, activeSkillPresentation?.skillId) {
                val base = if (activeInstantNotifications.isNotEmpty()) activeInstantNotifications
                else listOfNotNull(activeInstantNotification)
                val shownSkillId = activeSkillPresentation?.skillId
                if (shownSkillId != null) base.filterNot { it.skillId == shownSkillId } else base
            }
            TopMagicEffectsPanel(
                instantNotifications = mergedInstantNotifs,
                activeEffects = game.activeEffects,
                players = game.players,
                anchorPlayerId = resolvedAnchorId,
                onEffectClick = onEffectClick
            )
            val hudNoticeText = activeNotification?.trim()?.takeIf {
                it.isNotBlank() &&
                    errorBannerText.isNullOrBlank() &&
                    activeSkillPresentation == null &&
                    !isSelectingTableTarget &&
                    activeCardDraw == null
            }
            AnimatedVisibility(
                visible = hudNoticeText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    color = Color(0xE816111A),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("hud_active_notification_pill")
                ) {
                    Text(
                        text = hudNoticeText.orEmpty(),
                        color = ParchmentText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = isSelectingTableTarget,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Surface(
                        color = Color(0xF01C1226),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.8.dp, AntiqueGoldBright)
                    ) {
                        Text(
                            text = tableTargetPromptText,
                            color = AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    if (tableMultiSelectConfirmText != null && onTableMultiSelectConfirm != null) {
                        Button(
                            onClick = onTableMultiSelectConfirm,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28C778), contentColor = Color(0xFF061F12)),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("table_multiselect_confirm")
                        ) {
                            Text(
                                text = tableMultiSelectConfirmText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            val hideThinkingForAnim = activeSkillPresentation != null ||
                activeOjoExchange != null ||
                activeDivideArena != null ||
                activeColorSearch != null ||
                activeMezclaAnim != null ||
                activeVisualEvent != null ||
                activeCardDraw != null ||
                activeCardFlights.isNotEmpty() ||
                game.phase == GamePhase.PROCEDURE_PAUSED
            AnimatedVisibility(
                visible = isBotThinking && thinkingBotName.isNotBlank() && !hideThinkingForAnim,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp)
            ) {
                Surface(
                    color = ObsidianElevated.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AntiqueGoldBright.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = AntiqueGoldBright,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            "$thinkingBotName pensando…",
                            color = AntiqueGoldBright,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 7. PROMINENT SOUL TURN-TRANSFER SPIRIT gliding above all avatars & cards
        if (effectiveSoulFromId != null && effectiveSoulToId != null) {
            val fromIdx = game.players.indexOfFirst { it.id == effectiveSoulFromId }
            val toIdx = game.players.indexOfFirst { it.id == effectiveSoulToId }
            val startPos = seatCoords.getOrNull(fromIdx)
            val endPos = seatCoords.getOrNull(toIdx)
            if (startPos != null && endPos != null) {
                SoulTurnTransferOverlay(
                    progressProvider = { soulProgress.value },
                    startPos = startPos,
                    endPos = endPos,
                    tableCenter = tableCenter,
                    activeColor = effectiveSoulColor,
                    direction = effectiveSoulDir
                )
            }
        }

        // 8. CONCURRENT MULTI-CARD FLIGHTS (fallback/online compatibility)
        if (activeCardFlights.isNotEmpty()) {
            MultiCardFlightOverlay(
                flights = activeCardFlights,
                players = game.players,
                seatCoords = seatCoords,
                drawPileCenter = drawPileCenter
            )
        }

        // 8B. SEQUENTIAL CARD-BY-CARD DRAW OVERLAY (all penalties +2, +4, skills & normal draws)
        activeCardDraw?.let { drawStep ->
            SequentialCardDrawOverlay(
                step = drawStep,
                players = game.players,
                seatCoords = seatCoords,
                drawPileCenter = drawPileCenter,
                tableCenter = tableCenter,
                viewerPlayerId = viewerPlayer?.id,
                privacyLocked = (privacyVeilContent != null || botStatusContent != null)
            )
        }

        // 8C. BÚSQUEDA COLORIDA STEP 3 — face-down count trail, reveals only the matching card when found
        activeColorSearch?.let { search ->
            ColorSearchSequenceOverlay(
                search = search,
                players = game.players,
                seatCoords = seatCoords,
                drawPileCenter = drawPileCenter,
                tableCenter = tableCenter,
                viewerPlayerId = viewerPlayer?.id,
                privacyLocked = (privacyVeilContent != null || botStatusContent != null)
            )
        }

        // 9. SYNCHRONIZED REAL TABLE VISUAL EVENTS (card flight, skip, reverse, color, roulette!)
        activeVisualEvent?.let { evt ->
            TableVisualEventOverlay(
                event = evt,
                players = game.players,
                seatCoords = seatCoords,
                center = tableCenter,
                drawPileCenter = drawPileCenter,
                discardPileCenter = discardPileCenter,
                skillAudio = skillAudio,
                reducedMotion = reducedMotion,
                pendingForcedSkips = game.pendingForcedSkips
            )
        }

        // 9B. UNIFIED CINEMATIC SKILL PRESENTATION (Blood Bond, Ojo de Senu eagle over real seats, Búsqueda Colorida)
        activeSkillPresentation?.let { presentation ->
            SkillPresentationOverlay(
                presentation = presentation,
                players = game.players,
                seatCoords = seatCoords,
                skillAudio = skillAudio,
                reducedMotion = reducedMotion
            )
        }

        // 9B-2. DIVIDE Y VENCERÁS — ARENA DE POLVO (selección boca abajo y desintegración tipo chasquido)
        activeDivideArena?.let { arena ->
            DivideYVencerasArenaOverlay(
                arena = arena,
                tableCenter = tableCenter,
                arenaRadiusPx = divideArenaRadiusPx,
                skillAudio = skillAudio,
                reducedMotion = reducedMotion || isPaused,
                externalProgress = { divideDisintegrateProgress.value }
            )
        }

        // 9C. OJO DE SENÚ — CINEMÁTICA ANIME DE 5 FASES (invocación, robo, portal lateral, regreso opuesto y entrega)
        activeOjoExchange?.let { exch ->
            OjoDeSenuCinematicOverlay(
                exchange = exch,
                players = game.players,
                seatCoords = seatCoords,
                tableCenter = tableCenter,
                skillAudio = skillAudio,
                reducedMotion = reducedMotion
            )
        }

        // 9C-1. AUTHORITATIVE EPIDEMIA CHAIN PROPAGATION OVERLAY
        activeEpidemiaChain?.let { chain ->
            EpidemiaChainOverlay(
                chain = chain,
                players = game.players,
                seatCoords = seatCoords,
                skillAudio = skillAudio,
                reducedMotion = reducedMotion,
                onFinished = { activeEpidemiaChain = null }
            )
        }

        // 9C-1b. NON-BLOCKING PLAYER & BOT REACTION BUBBLES
        if (activeReactions.isNotEmpty()) {
            PlayerReactionBubbleOverlay(
                reactions = activeReactions,
                players = game.players,
                seatCoords = seatCoords,
                viewerPlayerId = viewerPlayer?.id,
                reducedMotion = reducedMotion
            )
        }

        // 9C-2. UNIVERSAL CENTER-TABLE TITLE BANNER — strictly single-owner (never duplicates SkillPresentationOverlay or RuletaRusaCinematicOverlay)
        val isRouletteOpen = game.pendingProcedure?.type == PendingProcedureType.RULETA_RUSA
        val suppressCenterTitle = activeOjoExchange != null ||
            activeDivideArena != null ||
            activeColorSearch != null ||
            activeCardDraw != null ||
            activeCardFlights.isNotEmpty() ||
            activeVisualEvent?.type == VisualEventType.CARD_STEAL
        val derivedEventTitle = remember(
            eventTitle?.id,
            activeVisualEvent?.id,
            activeSkillPresentation?.id,
            activeMezclaAnim?.id,
            isRouletteOpen,
            suppressCenterTitle
        ) {
            when {
                suppressCenterTitle -> null
                isRouletteOpen -> null
                activeSkillPresentation != null -> null // SkillPresentationOverlay owns its single title
                eventTitle != null -> eventTitle
                activeMezclaAnim != null -> TableEventTitles.forSkill(SkillId.MEZCLA_IMPERFECTA, id = 900_000L + activeMezclaAnim.id)
                activeVisualEvent != null -> TableEventTitles.forVisualEvent(
                    eventType = activeVisualEvent.type,
                    colorParam = activeVisualEvent.color,
                    id = 700_000L + activeVisualEvent.id
                )
                else -> null
            }
        }
        TableEventTitleOverlay(
            eventTitle = derivedEventTitle,
            isPaused = isPaused,
            reducedMotion = reducedMotion,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp)
        )

        // 9D. MEZCLA IMPERFECTA — simultaneous face-down gather, central shuffle & random redistribution
        activeMezclaAnim?.let { mezcla ->
            MezclaImperfectaTableOverlay(
                anim = mezcla,
                players = game.players,
                seatCoords = seatCoords,
                tableCenter = tableCenter,
                reducedMotion = reducedMotion
            )
        }

        // 9. FLOATING RIGHT-EDGE RED SKIP-TURN BUTTON (Ø) — appears ONLY when canEndTurn == true!
        AnimatedVisibility(
            visible = canEndTurnNow,
            enter = slideInHorizontally(initialOffsetX = { it + 40 }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it + 40 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
        ) {
            Surface(
                onClick = onPassTurn,
                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                color = Color(0xFF9E1B2B),
                border = BorderStroke(2.dp, AntiqueGoldBright),
                modifier = Modifier
                    .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = ArcaneCrimson, spotColor = ArcaneCrimson)
                    .heightIn(min = 56.dp)
                    .testTag("end_turn_skip_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = "Pasar turno", tint = Color(0xFFFDF6E8), modifier = Modifier.size(26.dp))
                    Text("PASAR", color = Color(0xFFFDF6E8), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                }
            }
        }
    }
    }
}

@Composable
private fun BajoCeroThawBurstOverlay(
    center: Offset,
    effectId: String,
    reducedMotion: Boolean
) {
    val progress = remember(effectId) { Animatable(0f) }
    LaunchedEffect(effectId) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = if (reducedMotion) 420 else 1150, easing = FastOutSlowInEasing)
        )
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
        val fade = (1f - p).coerceIn(0f, 1f)
        val radius = 34f + p * 66f
        // Expanding crystalline crack lines across the ice shell
        val crackAngles = listOf(0.18f, 0.92f, 1.65f, 2.42f, 3.12f, 3.98f, 4.78f, 5.55f)
        crackAngles.forEachIndexed { idx, baseAngle ->
            val reach = radius * (if (idx % 2 == 0) 0.92f else 0.72f)
            val endX = center.x + cos(baseAngle) * reach
            val endY = center.y + sin(baseAngle) * reach
            val midX = center.x + cos(baseAngle + 0.14f) * (reach * 0.52f)
            val midY = center.y + sin(baseAngle + 0.14f) * (reach * 0.52f)
            drawLine(
                color = Color(0xFFE6FBFF).copy(alpha = fade * 0.92f),
                start = center,
                end = Offset(midX, midY),
                strokeWidth = 2.6f * (1f - p * 0.5f)
            )
            drawLine(
                color = Color(0xFF7BE8FF).copy(alpha = fade * 0.85f),
                start = Offset(midX, midY),
                end = Offset(endX, endY),
                strokeWidth = 1.9f * (1f - p * 0.5f)
            )
        }
        // Shedding ice shards falling away from the thawed character
        for (i in 0 until 10) {
            val ang = (i / 10f) * (2f * PI.toFloat()) + 0.25f
            val dist = 16f + p * (58f + (i % 3) * 18f)
            val drop = p * p * 46f
            val sx = center.x + cos(ang) * dist
            val sy = center.y + sin(ang) * dist + drop
            drawCircle(
                color = if (i % 2 == 0) Color(0xFFE8FCFF).copy(alpha = fade) else Color(0xFF5CE1FF).copy(alpha = fade * 0.9f),
                radius = (4.5f - p * 2.2f).coerceAtLeast(1.4f),
                center = Offset(sx, sy)
            )
        }
        // Brief frost halo ring dissipating cleanly
        drawCircle(
            color = Color(0xFFA8F0FF).copy(alpha = fade * 0.55f),
            radius = radius * 0.65f,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2f * fade)
        )
    }
}

private data class TableEffectSnapshot(
    val domeIds: Set<String>,
    val frozenIds: Set<String>,
    val epidemiaIds: Set<String>,
    val bonds: List<ActiveEffect>,
    val bondIds: Set<String>,
    val mfTargetId: String?,
    val bannedColor: CardColor?,
    val lockedCountByPlayer: Map<String, Int>,
    val lockedCardIds: Set<String>
)

/**
 * Distribuye los asientos simétricamente alrededor de la mesa circular dejando
 * el índice relativo 0 fijado permanentemente abajo en el centro (+PI/2).
 * Los rivales (1..n-1) se reparten en el arco superior/lateral sin encimarse jamás.
 */
private fun computeSeatAngles(playerCount: Int): List<Double> {
    if (playerCount <= 1) return listOf(PI / 2.0)
    val oppCount = playerCount - 1
    val angles = mutableListOf(PI / 2.0)
    when (oppCount) {
        1 -> angles += -PI / 2.0 // 2 players: opponent straight across at north
        2 -> {
            angles += Math.toRadians(216.0) // upper-left
            angles += Math.toRadians(324.0) // upper-right
        }
        3 -> {
            angles += Math.toRadians(192.0)
            angles += Math.toRadians(270.0)
            angles += Math.toRadians(348.0)
        }
        else -> {
            val startDeg = when (oppCount) {
                4 -> 170.0 // 5p
                5 -> 164.0 // 6p
                6 -> 158.0 // 7p
                else -> 154.0 // 8p
            }
            val endDeg = 540.0 - startDeg
            for (k in 0 until oppCount) {
                val frac = k.toDouble() / (oppCount - 1).coerceAtLeast(1)
                angles += Math.toRadians(startDeg + (endDeg - startDeg) * frac)
            }
        }
    }
    return angles
}

/**
 * Ceremonia realista de barajado y reparto 1-a-1 con trayectoria curva Bezier,
 * rotación, profundidad y contadores reales en cada asiento (X / 7).
 */
@Composable
fun ArcanaDealingCeremony(
    playerCount: Int,
    playerNames: List<String>,
    dealCardMs: Long = 260L,
    onSkip: () -> Unit
) {
    val totalCards = (playerCount * DeckFactory.CARDS_PER_PLAYER).coerceAtLeast(1)
    val shuffleMs = 850
    val dealTotalMs = (totalCards * dealCardMs.coerceIn(100L, 900L)).toInt()
    val totalDurationMs = shuffleMs + dealTotalMs
    val shuffleFraction = shuffleMs.toFloat() / totalDurationMs.toFloat().coerceAtLeast(1f)

    val progress = remember { Animatable(0f) }
    LaunchedEffect(totalDurationMs) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = totalDurationMs, easing = LinearEasing))
    }
    val p = progress.value
    val isShuffling = p < shuffleFraction

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color(0xFF0C0706))) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val isWide = maxWidth >= 600.dp
        val tableCenter = Offset(wPx / 2f, hPx * 0.45f)
        val tableW = wPx * (if (isWide) 0.84f else 0.94f)
        val tableH = hPx * (if (isWide) 0.62f else 0.48f)

        ArcanaTavernBackdrop(
            tableCenter = tableCenter,
            tableWidth = tableW,
            tableHeight = tableH,
            activeColorAccent = AntiqueGoldBright,
            direction = TurnDirection.CLOCKWISE,
            flamePulseProvider = { 0.7f },
            dirPulseProvider = { 0.6f },
            isWideScreen = isWide,
            modifier = Modifier.fillMaxSize()
        )

        val seatAngles = remember(playerCount) { computeSeatAngles(playerCount) }
        val rx = tableW * 0.41f
        val ry = tableH * 0.42f
        val cardHalfW = with(density) { 18.dp.toPx() }
        val cardHalfH = with(density) { 26.dp.toPx() }

        if (isShuffling) {
            val st = (p / shuffleFraction.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val split = sin(st * PI).toFloat()
            listOf(-1f, 0f, 1f).forEachIndexed { gIdx, dir ->
                val offsetX = dir * split * with(density) { 70.dp.toPx() } * cos(st * PI * 2).toFloat()
                val offsetY = sin(st * PI * 3 + gIdx).toFloat() * with(density) { 20.dp.toPx() }
                ArcanaCardBack(
                    width = 80.dp,
                    height = 118.dp,
                    badgeCount = if (gIdx == 1) 112 else null,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(offsetX.roundToInt(), (offsetY - with(density) { 34.dp.toPx() }).roundToInt()) }
                        .graphicsLayer {
                            rotationZ = dir * split * 18f
                            shadowElevation = 14f + gIdx * 6f
                        }
                )
            }
        } else {
            val dealT = ((p - shuffleFraction) / (1f - shuffleFraction).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val dealCap = DeckFactory.CARDS_PER_PLAYER
            val totalDeliveries = playerCount * dealCap
            val deliveredFloat = dealT * totalDeliveries
            val deliveredInt = deliveredFloat.toInt()
            val currentSlot = deliveredInt % playerCount.coerceAtLeast(1)
            val flightT = deliveredFloat - deliveredInt

            playerNames.forEachIndexed { idx, name ->
                val angle = seatAngles.getOrElse(idx) { PI / 2.0 }
                val targetX = tableCenter.x + rx * cos(angle).toFloat()
                val targetY = tableCenter.y + ry * sin(angle).toFloat()
                val received = ((deliveredInt / playerCount.coerceAtLeast(1)) +
                    if (idx < (deliveredInt % playerCount.coerceAtLeast(1))) 1 else 0).coerceAtMost(dealCap)
                val seatTheme = TavernSeatThemes.forRelativeSeat(idx)
                Column(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (targetX - with(density) { 36.dp.toPx() }).roundToInt(),
                                (targetY - with(density) { 24.dp.toPx() }).roundToInt()
                            )
                        }
                        .width(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianElevated.copy(alpha = 0.92f))
                        .border(1.4.dp, if (idx == currentSlot) Color.White else seatTheme.glow, RoundedCornerShape(10.dp))
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(name, color = ParchmentText, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$received / $dealCap", color = AntiqueGoldBright, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            val deckBounce = 1f + sin(flightT * PI).toFloat() * 0.04f
            val remainingDeck = (112 - deliveredInt).coerceAtLeast(112 - playerCount * dealCap)
            ArcanaCardBack(
                width = 74.dp,
                height = 108.dp,
                badgeCount = remainingDeck,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (tableCenter.x - with(density) { 37.dp.toPx() }).roundToInt(),
                            (tableCenter.y - with(density) { 54.dp.toPx() }).roundToInt()
                        )
                    }
                    .graphicsLayer { scaleX = deckBounce; scaleY = deckBounce }
            )

            if (deliveredInt < totalDeliveries) {
                val angle = seatAngles.getOrElse(currentSlot) { PI / 2.0 }
                val targetX = tableCenter.x + rx * cos(angle).toFloat()
                val targetY = tableCenter.y + ry * sin(angle).toFloat()
                val arcLift = sin(flightT * PI).toFloat() * with(density) { 46.dp.toPx() }
                val controlX = (tableCenter.x + targetX) / 2f + (if (currentSlot % 2 == 0) 24f else -24f)
                val controlY = (tableCenter.y + targetY) / 2f - arcLift
                val inv = 1f - flightT
                val fx = inv * inv * tableCenter.x + 2 * inv * flightT * controlX + flightT * flightT * targetX
                val fy = inv * inv * tableCenter.y + 2 * inv * flightT * controlY + flightT * flightT * targetY
                ArcanaCardBack(
                    width = 36.dp,
                    height = 52.dp,
                    modifier = Modifier
                        .offset { IntOffset((fx - cardHalfW).roundToInt(), (fy - cardHalfH).roundToInt()) }
                        .graphicsLayer {
                            rotationZ = flightT * 34f * (if (currentSlot % 2 == 0) 1f else -1f)
                            scaleX = 1.04f - (flightT * 0.16f)
                            scaleY = 1.04f - (flightT * 0.16f)
                            shadowElevation = 18f * (1f - flightT) + 4f
                        }
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isShuffling) "BARAJANDO 112 CARTAS…" else "REPARTIENDO EN LA MESA…",
                style = MaterialTheme.typography.headlineMedium,
                color = AntiqueGoldBright,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isShuffling) "Preparando el mazo real en la posada." else "Entregando ${DeckFactory.CARDS_PER_PLAYER} cartas a cada jugador.",
                color = ParchmentText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onSkip) {
                Text("OMITIR ANIMACIÓN", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
            }
        }
    }
}
