package com.example.arcana.ui.components

import com.example.arcana.data.GraphicsQuality
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.CardColor
import com.example.arcana.data.CardKind
import com.example.arcana.data.EnCasaGameState
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ObsidianNight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Colocación geométrica exacta de una carta sobre un arco semicircular.
 * - `offsetXDp` / `offsetYDp` se miden respecto al centro horizontal del abanico y al punto más alto del arco.
 * - `rotationDeg` inclina gradualmente los extremos hacia el interior del semicírculo (centro = 0° vertical).
 * - La parte inferior de todas las cartas apunta radialmente hacia el jugador dueño de la mano.
 */
data class ArcCardPlacement(
    val index: Int,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val rotationDeg: Float
)

data class ArcHandLayoutSpec(
    val cardWidthDp: Float,
    val cardHeightDp: Float,
    val containerWidthDp: Float,
    val containerHeightDp: Float,
    val needsHorizontalScroll: Boolean,
    val radiusDp: Float,
    val totalSpanDeg: Float,
    val placements: List<ArcCardPlacement>
)

/**
 * Calcula un semicírculo equilibrado y legible para cualquier tamaño de mano y ancho disponible.
 * Función pura reutilizable por el jugador inferior, rivales y pruebas unitarias.
 */
fun computeArcCardPlacements(
    cardCount: Int,
    availableWidthDp: Float,
    isWideScreen: Boolean,
    isOpponent: Boolean = false
): ArcHandLayoutSpec {
    if (cardCount <= 0) {
        return ArcHandLayoutSpec(0f, 0f, 0f, 0f, false, 0f, 0f, emptyList())
    }

    val safeAvail = availableWidthDp.coerceAtLeast(if (isOpponent) 64f else 220f)
    val cardW: Float
    val cardH: Float
    if (isOpponent) {
        cardW = if (isWideScreen) 24f else 18f
        cardH = cardW * 1.44f
    } else {
        cardW = when {
            isWideScreen && cardCount <= 6 -> 84f
            isWideScreen && cardCount <= 9 -> 76f
            isWideScreen && cardCount <= 12 -> 68f
            isWideScreen -> 60f
            cardCount <= 4 -> 74f
            cardCount <= 7 -> 66f
            cardCount <= 10 -> 58f
            else -> 52f
        }
        cardH = cardW * 1.48f
    }

    if (cardCount == 1) {
        val padX = if (isOpponent) 6f else 16f
        val padY = if (isOpponent) 6f else 26f
        return ArcHandLayoutSpec(
            cardWidthDp = cardW,
            cardHeightDp = cardH,
            containerWidthDp = (cardW + padX * 2f),
            containerHeightDp = cardH + padY,
            needsHorizontalScroll = false,
            radiusDp = 0f,
            totalSpanDeg = 0f,
            placements = listOf(ArcCardPlacement(0, 0f, 0f, 0f))
        )
    }

    // Total angular sweep grows smoothly so small hands feel tight and full hands form a true semicircle
    val totalSpanDeg = if (isOpponent) {
        when (cardCount) {
            2 -> 20f
            3 -> 36f
            4 -> 48f
            5 -> 58f
            6 -> 66f
            7 -> 72f
            else -> 78f
        }
    } else {
        when {
            cardCount == 2 -> 18f
            cardCount == 3 -> 30f
            cardCount == 4 -> 40f
            cardCount == 5 -> 50f
            cardCount == 6 -> 58f
            cardCount == 7 -> 66f
            cardCount == 8 -> 72f
            cardCount == 9 -> 76f
            cardCount == 10 -> 80f
            else -> 84f
        }
    }

    val maxThetaRad = (totalSpanDeg * 0.5f) * (PI / 180.0).toFloat()
    val sinMax = sin(maxThetaRad).coerceAtLeast(0.12f)
    val cosMax = cos(maxThetaRad)

    // Ideal horizontal step between adjacent card centers (enough to read number + color cleanly)
    val minStepX = if (isOpponent) {
        (cardW * 0.34f).coerceAtLeast(5.5f)
    } else {
        (cardW * if (cardCount <= 6) 0.66f else 0.54f).coerceAtLeast(30f)
    }
    val preferredStepX = if (isOpponent) {
        cardW * when {
            cardCount <= 3 -> 0.56f
            cardCount <= 6 -> 0.44f
            else -> 0.36f
        }
    } else {
        cardW * when {
            cardCount <= 4 -> 0.86f
            cardCount <= 7 -> 0.72f
            else -> 0.58f
        }
    }

    val edgePad = if (isOpponent) 6f else 18f
    val maxUsableSpan = (safeAvail - cardW - edgePad * 2f).coerceAtLeast(cardW * 0.45f)
    val desiredSpan = (cardCount - 1) * preferredStepX
    val minNeededSpan = (cardCount - 1) * minStepX

    val needsScroll = !isOpponent && minNeededSpan > maxUsableSpan
    val actualSpan = when {
        needsScroll -> minNeededSpan
        desiredSpan <= maxUsableSpan -> desiredSpan
        else -> maxUsableSpan
    }

    // Solve circular arc radius directly from horizontal half-span and half-angle: halfSpan = R * sin(maxTheta)
    val maxDropDp = if (isOpponent) (cardH * 0.34f) else (if (isWideScreen) 44f else 34f)
    val rawRadius = (actualSpan * 0.5f) / sinMax
    val rawDrop = rawRadius * (1f - cosMax)
    val radius = if (rawDrop > maxDropDp && (1f - cosMax) > 0.001f) {
        maxDropDp / (1f - cosMax)
    } else {
        rawRadius
    }
    val effectiveDrop = radius * (1f - cosMax)

    val placements = (0 until cardCount).map { i ->
        val t = (i - (cardCount - 1) * 0.5f) / ((cardCount - 1) * 0.5f)
        val angleDeg = t * (totalSpanDeg * 0.5f)
        val angleRad = (angleDeg * PI / 180.0).toFloat()
        // Use arc chord blending when drop was clamped so cards always span actualSpan evenly
        val xRaw = radius * sin(angleRad)
        val xSpread = t * (actualSpan * 0.5f)
        val x = if (rawDrop > maxDropDp) xRaw * 0.35f + xSpread * 0.65f else xRaw
        val y = radius * (1f - cos(angleRad))
        ArcCardPlacement(
            index = i,
            offsetXDp = x,
            offsetYDp = y,
            rotationDeg = angleDeg
        )
    }

    val containerW = (actualSpan + cardW + edgePad * 2f).coerceAtLeast(cardW + edgePad)
    val topLiftAllowance = if (isOpponent) 6f else 28f
    val containerH = (cardH + effectiveDrop + topLiftAllowance)

    return ArcHandLayoutSpec(
        cardWidthDp = cardW,
        cardHeightDp = cardH,
        containerWidthDp = containerW,
        containerHeightDp = containerH,
        needsHorizontalScroll = needsScroll,
        radiusDp = radius,
        totalSpanDeg = totalSpanDeg,
        placements = placements
    )
}

/**
 * Colocación dinámica tipo escalera para manos extensas (> ~10 cartas visibles).
 * Cada carta calcula individualmente su X, Y, inclinación, escala, profundidad y zIndex
 * a partir del desplazamiento continuo `scrollOffsetCards` — evitando mover toda la mano
 * como un bloque rígido.
 */
data class StairCardPlacement(
    val index: Int,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val rotationDeg: Float,
    val scale: Float,
    val alpha: Float,
    val zIndex: Float
)

fun computeStairCardPlacement(
    index: Int,
    totalCount: Int,
    scrollOffsetCards: Float,
    maxVisibleCards: Int,
    cardWidthDp: Float,
    availableWidthDp: Float
): StairCardPlacement {
    val safeVisible = maxVisibleCards.coerceIn(4, 14)
    val windowCenter = scrollOffsetCards + (safeVisible - 1) * 0.5f
    val rel = index - windowCenter // 0 = center card in viewport
    val halfVisible = (safeVisible - 1) * 0.5f
    val norm = (rel / halfVisible.coerceAtLeast(1f))
    val absNorm = kotlin.math.abs(norm)

    val safeAvail = availableWidthDp.coerceAtLeast(240f)
    val edgePad = 32f
    val usableSpan = (safeAvail - cardWidthDp - edgePad * 2f).coerceAtLeast(cardWidthDp * 2f)
    val stepX = (usableSpan / (safeVisible - 1).coerceAtLeast(1)).coerceAtLeast(22f)

    // Progressive stair spacing: slightly tighter at outer edges so exiting cards tuck cleanly
    val xCompression = if (absNorm > 1f) 1f / (1f + (absNorm - 1f) * 0.55f) else 1f
    val offsetX = rel * stepX * xCompression
    // Subtle arch + lift for cards near center; outer/exiting cards drop and tuck behind
    val clampedArc = absNorm.coerceAtMost(1.35f)
    val offsetY = (clampedArc * clampedArc) * 18f + (if (absNorm > 1f) (absNorm - 1f) * 16f else 0f)
    val rotationDeg = (norm * 13f).coerceIn(-22f, 22f)

    // Physical card-pass depth: entering/center cards rise forward, exiting cards recede
    val scale = when {
        absNorm <= 1f -> 1.0f - absNorm * 0.055f
        else -> (0.945f - (absNorm - 1f) * 0.14f).coerceAtLeast(0.76f)
    }
    val alpha = when {
        absNorm <= 1.05f -> 1f
        absNorm >= 1.65f -> 0f
        else -> (1f - (absNorm - 1.05f) / 0.60f).coerceIn(0f, 1f)
    }
    // Smooth overlapping staircase order preserving visual layering across center
    val zIndex = (20f - absNorm * 2.5f) + (index * 0.02f)

    return StairCardPlacement(
        index = index,
        offsetXDp = offsetX,
        offsetYDp = offsetY,
        rotationDeg = rotationDeg,
        scale = scale,
        alpha = alpha,
        zIndex = zIndex
    )
}

/**
 * Mano semicircular real del jugador inferior, orientada hacia él sobre el borde de la mesa.
 * - Manos ≤ 10 cartas (o que caben cómodamente): abanico semicircular centrado sin scroll forzado.
 * - Manos extensas (> 10 cartas): desplazamiento dinámico tipo escalera con movimiento físico
 *   carta por carta, compatible con gestos táctiles y controles ‹ / › para tablet/PC.
 */
@Composable
fun ArcanaSemicircleHandFan(
    unlockedHand: List<ArcanaCard>,
    lockedHand: List<ArcanaCard>,
    game: EnCasaGameState,
    selectedCardIds: List<String>,
    playableCardIds: Set<String>,
    chainStarterNumbers: Set<Int>,
    firstSelectedNumeric: Int?,
    bannedColor: CardColor?,
    isViewerTurn: Boolean,
    isWide: Boolean,
    onCardClick: (ArcanaCard, Boolean, Boolean, Boolean) -> Unit,
    onInspectSpecial: (ArcanaCard) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCount = unlockedHand.size + lockedHand.size
    if (totalCount == 0) return

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val availW = maxWidth.value
        val maxVisible = if (isWide) 12 else 10
        val useStairMode = totalCount > maxVisible

        val quality = LocalGraphicsQuality.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        val densityPx = density.density
        val selectedSet = remember(selectedCardIds) { selectedCardIds.toSet() }
        val lockTurnsByCardId = remember(game.lockedCards, game.activeEffects) {
            if (game.lockedCards.isEmpty()) emptyMap()
            else {
                val effectTurns = game.activeEffects.associate { it.id to it.remainingTurns }
                game.lockedCards.associate { it.cardId to (effectTurns[it.effectId] ?: 0) }
            }
        }
        val useCardShadow = quality != GraphicsQuality.BAJA
        val selectedShadowPx = (quality.maxShadowElevationDp.coerceAtMost(12f) * densityPx)
        val idleShadowPx = if (quality == GraphicsQuality.MEDIA) 2f * densityPx else 4f * densityPx
        val handShape = remember { RoundedCornerShape(12.dp) }
        val smoothPosSpec = remember {
            spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
        }
        val coroutineScope = rememberCoroutineScope()

        if (useStairMode) {
            val cardW: Dp = if (isWide) 68.dp else 56.dp
            val cardH: Dp = (cardW.value * 1.48f).dp
            val maxScroll = (totalCount - maxVisible).coerceAtLeast(1).toFloat()
            val scrollAnim = remember(totalCount > maxVisible) {
                androidx.compose.animation.core.Animatable((maxScroll * 0.5f).coerceIn(0f, maxScroll))
            }
            // Clamp scroll smoothly if cards are played/removed and maxScroll shrinks
            LaunchedEffect(maxScroll) {
                if (scrollAnim.value > maxScroll) {
                    scrollAnim.animateTo(maxScroll, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))
                }
            }

            val stepPx = with(density) {
                ((availW - cardW.value - 64f).coerceAtLeast(cardW.value * 2f) / (maxVisible - 1).coerceAtLeast(1)).dp.toPx()
            }.coerceAtLeast(24f)

            val dragState = androidx.compose.foundation.gestures.rememberDraggableState { deltaPx ->
                val deltaCards = -deltaPx / stepPx
                val target = (scrollAnim.value + deltaCards).coerceIn(-0.28f, maxScroll + 0.28f)
                coroutineScope.launch {
                    scrollAnim.snapTo(target)
                }
            }

            val containerH = (cardH.value + 58f).dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(containerH)
                    .draggable(
                        state = dragState,
                        orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                        onDragStopped = { velocityPx ->
                            val flingCards = (-velocityPx / stepPx) * 0.18f
                            val settled = kotlin.math.round((scrollAnim.value + flingCards).coerceIn(0f, maxScroll))
                            coroutineScope.launch {
                                scrollAnim.animateTo(
                                    targetValue = settled,
                                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    )
                    .testTag("hero_stair_hand"),
                contentAlignment = Alignment.TopCenter
            ) {
                val currentScroll = scrollAnim.value

                unlockedHand.forEachIndexed { idx, card ->
                    key(card.id) {
                        val sp = computeStairCardPlacement(
                            index = idx,
                            totalCount = totalCount,
                            scrollOffsetCards = currentScroll,
                            maxVisibleCards = maxVisible,
                            cardWidthDp = cardW.value,
                            availableWidthDp = availW
                        )
                        if (sp.alpha > 0.02f) {
                            val isSelected = card.id in selectedSet
                            val canPlaySolo = card.id in playableCardIds
                            val canStartChain = card.kind == CardKind.NUMERIC &&
                                card.number != null &&
                                bannedColor != card.color &&
                                card.number in chainStarterNumbers
                            val canChainMatch = firstSelectedNumeric != null &&
                                card.kind == CardKind.NUMERIC &&
                                card.number == firstSelectedNumeric &&
                                bannedColor != card.color
                            val isCompatible = when {
                                !isViewerTurn -> true
                                isSelected -> true
                                selectedSet.isEmpty() -> canPlaySolo || canStartChain
                                else -> canChainMatch
                            }

                            val liftY by animateFloatAsState(
                                targetValue = if (isSelected) -22f else 0f,
                                animationSpec = smoothPosSpec,
                                label = "stair_lift"
                            )
                            val selScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.09f else 1f,
                                animationSpec = smoothPosSpec,
                                label = "stair_scale"
                            )
                            val targetAlpha = (if (isViewerTurn && !isCompatible) 0.56f else 1f) * sp.alpha
                            val animAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = androidx.compose.animation.core.tween(140),
                                label = "stair_alpha"
                            )

                            Box(
                                contentAlignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .zIndex(if (isSelected) 60f + idx * 0.05f else sp.zIndex)
                                    .graphicsLayer {
                                        translationX = sp.offsetXDp * densityPx
                                        translationY = (sp.offsetYDp + liftY + 24f) * densityPx
                                        rotationZ = if (isSelected) sp.rotationDeg * 0.16f else sp.rotationDeg
                                        val sc = sp.scale * selScale
                                        scaleX = sc
                                        scaleY = sc
                                        alpha = animAlpha
                                        shadowElevation = if (!useCardShadow) 0f else if (isSelected) selectedShadowPx else idleShadowPx
                                        shape = handShape
                                        clip = false
                                    }
                            ) {
                                ArcanaCardView(
                                    card = card,
                                    width = cardW,
                                    height = cardH,
                                    selected = isSelected,
                                    playable = isCompatible,
                                    isBannedForViewer = bannedColor != null && card.color == bannedColor,
                                    externalLiftHandled = true,
                                    onClick = { onCardClick(card, canPlaySolo, canStartChain, canChainMatch) },
                                    onLongClick = { onInspectSpecial(card) }
                                )
                                if (isViewerTurn && selectedCardIds.isNotEmpty() && !isSelected && canChainMatch) {
                                    Box(
                                        modifier = Modifier
                                            .offset(y = (-9).dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AntiqueGoldBright)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            "+${card.number}",
                                            color = ObsidianNight,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                lockedHand.forEachIndexed { lIdx, lCard ->
                    val idx = unlockedHand.size + lIdx
                    key(lCard.id) {
                        val sp = computeStairCardPlacement(
                            index = idx,
                            totalCount = totalCount,
                            scrollOffsetCards = currentScroll,
                            maxVisibleCards = maxVisible,
                            cardWidthDp = cardW.value,
                            availableWidthDp = availW
                        )
                        if (sp.alpha > 0.02f) {
                            val lockState = game.lockedCards.firstOrNull { it.cardId == lCard.id }
                            val remTurns = lockState?.let { ls ->
                                game.activeEffects.firstOrNull { it.id == ls.effectId }?.remainingTurns
                            } ?: 0
                            Box(
                                modifier = Modifier
                                    .zIndex(sp.zIndex)
                                    .graphicsLayer {
                                        translationX = sp.offsetXDp.dp.toPx()
                                        translationY = (sp.offsetYDp + 26f).dp.toPx()
                                        rotationZ = sp.rotationDeg
                                        scaleX = sp.scale
                                        scaleY = sp.scale
                                        alpha = sp.alpha
                                    }
                            ) {
                                ArcanaLockedCardBack(
                                    remainingTurns = remTurns,
                                    width = (cardW - 4.dp).coerceAtLeast(44.dp),
                                    height = (cardH - 4.dp).coerceAtLeast(66.dp)
                                )
                            }
                        }
                    }
                }

                // Compact side step controls (48dp touch targets) for PC/mouse and quick navigation
                val canStepLeft = currentScroll > 0.05f
                val canStepRight = currentScroll < maxScroll - 0.05f
                androidx.compose.material3.IconButton(
                    onClick = {
                        coroutineScope.launch {
                            scrollAnim.animateTo(
                                (kotlin.math.floor(scrollAnim.value - 0.05f) - 1f).coerceIn(0f, maxScroll),
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    enabled = canStepLeft,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .zIndex(80f)
                        .testTag("hand_stair_prev")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (canStepLeft) androidx.compose.ui.graphics.Color(0xCC160D1E) else androidx.compose.ui.graphics.Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "‹",
                            color = if (canStepLeft) AntiqueGoldBright else AntiqueGoldBright.copy(alpha = 0.25f),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                androidx.compose.material3.IconButton(
                    onClick = {
                        coroutineScope.launch {
                            scrollAnim.animateTo(
                                (kotlin.math.ceil(scrollAnim.value + 0.05f) + 1f).coerceIn(0f, maxScroll),
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    enabled = canStepRight,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .zIndex(80f)
                        .testTag("hand_stair_next")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (canStepRight) androidx.compose.ui.graphics.Color(0xCC160D1E) else androidx.compose.ui.graphics.Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "›",
                            color = if (canStepRight) AntiqueGoldBright else AntiqueGoldBright.copy(alpha = 0.25f),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Subtle position pill showing visible window over full hand
                val firstShown = (kotlin.math.round(currentScroll).toInt() + 1).coerceIn(1, totalCount)
                val lastShown = (firstShown + maxVisible - 1).coerceAtMost(totalCount)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(81f)
                        .padding(bottom = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(androidx.compose.ui.graphics.Color(0xCC140C1B))
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "$firstShown–$lastShown / $totalCount cartas",
                        color = AntiqueGoldBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {

        val spec = remember(totalCount, availW, isWide) {
            computeArcCardPlacements(
                cardCount = totalCount,
                availableWidthDp = availW,
                isWideScreen = isWide,
                isOpponent = false
            )
        }
        val cardW: Dp = spec.cardWidthDp.dp
        val cardH: Dp = spec.cardHeightDp.dp
        val scrollState = rememberScrollState()

        val outerModifier = if (spec.needsHorizontalScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        } else {
            Modifier
        }

        Box(
            modifier = outerModifier.padding(top = 2.dp, bottom = 0.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .width(spec.containerWidthDp.dp)
                    .height(spec.containerHeightDp.dp)
                    .testTag("hero_semicircle_hand"),
                contentAlignment = Alignment.TopCenter
            ) {
                // Unlocked selectable cards along the semicircular arc (stable key per card ID!)
                unlockedHand.forEachIndexed { idx, card ->
                    val placement = spec.placements.getOrNull(idx) ?: return@forEachIndexed
                    key(card.id) {
                        val isSelected = card.id in selectedSet
                        val canPlaySolo = card.id in playableCardIds
                        val canStartChain = card.kind == CardKind.NUMERIC &&
                            card.number != null &&
                            bannedColor != card.color &&
                            card.number in chainStarterNumbers
                        val canChainMatch = firstSelectedNumeric != null &&
                            card.kind == CardKind.NUMERIC &&
                            card.number == firstSelectedNumeric &&
                            bannedColor != card.color
                        val isCompatible = when {
                            !isViewerTurn -> true
                            isSelected -> true
                            selectedSet.isEmpty() -> canPlaySolo || canStartChain
                            else -> canChainMatch
                        }

                        // Soft glide-in only on card mount (prevents sudden popping when drawing cards)
                        val entryProgress = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            entryProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 280,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            )
                        }

                        val targetXPx = placement.offsetXDp * densityPx
                        val targetYPx = ((if (isSelected) placement.offsetYDp - 24f else placement.offsetYDp) + 22f) * densityPx
                        val animXPx by animateFloatAsState(
                            targetValue = targetXPx,
                            animationSpec = smoothPosSpec,
                            label = "hand_x"
                        )
                        val animYPx by animateFloatAsState(
                            targetValue = targetYPx,
                            animationSpec = smoothPosSpec,
                            label = "hand_y"
                        )
                        val animRot by animateFloatAsState(
                            targetValue = if (isSelected) placement.rotationDeg * 0.18f else placement.rotationDeg,
                            animationSpec = smoothPosSpec,
                            label = "hand_rot"
                        )
                        val animScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.07f else 1f,
                            animationSpec = smoothPosSpec,
                            label = "hand_scale"
                        )
                        val targetAlpha = if (isViewerTurn && !isCompatible) 0.56f else 1f
                        val animAlpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = androidx.compose.animation.core.tween(180),
                            label = "hand_alpha"
                        )
                        val animShadow = if (!useCardShadow) {
                            0f
                        } else {
                            animateFloatAsState(
                                targetValue = if (isSelected) selectedShadowPx else idleShadowPx,
                                animationSpec = androidx.compose.animation.core.tween(180),
                                label = "hand_shadow"
                            ).value
                        }

                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .zIndex(if (isSelected) 40f + idx else idx.toFloat())
                                .graphicsLayer {
                                    val ep = entryProgress.value
                                    val entryDropPx = (1f - ep) * 34f * this.density
                                    translationX = animXPx
                                    translationY = animYPx + entryDropPx
                                    rotationZ = animRot
                                    val sc = animScale * (0.90f + 0.10f * ep)
                                    scaleX = sc
                                    scaleY = sc
                                    alpha = animAlpha * ep
                                    shadowElevation = animShadow
                                    shape = handShape
                                    clip = false
                                }
                        ) {
                            ArcanaCardView(
                                card = card,
                                width = cardW,
                                height = cardH,
                                selected = isSelected,
                                playable = isCompatible,
                                isBannedForViewer = bannedColor != null && card.color == bannedColor,
                                externalLiftHandled = true,
                                onClick = { onCardClick(card, canPlaySolo, canStartChain, canChainMatch) },
                                onLongClick = { onInspectSpecial(card) }
                            )
                            if (isViewerTurn && selectedCardIds.isNotEmpty() && !isSelected && canChainMatch) {
                                Box(
                                    modifier = Modifier
                                        .offset(y = (-9).dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AntiqueGoldBright)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        "+${card.number}",
                                        color = ObsidianNight,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Locked (Cadenas Perpetuas) cards continue along the same semicircular arc
                lockedHand.forEachIndexed { lIdx, lCard ->
                    val idx = unlockedHand.size + lIdx
                    val placement = spec.placements.getOrNull(idx)
                    if (placement != null) {
                        key(lCard.id) {
                            val remTurns = lockTurnsByCardId[lCard.id] ?: 0
                            val targetXPx = placement.offsetXDp * densityPx
                            val targetYPx = (placement.offsetYDp + 24f) * densityPx
                            val animXPx by animateFloatAsState(targetValue = targetXPx, animationSpec = smoothPosSpec, label = "lock_x")
                            val animYPx by animateFloatAsState(targetValue = targetYPx, animationSpec = smoothPosSpec, label = "lock_y")
                            val animRot by animateFloatAsState(targetValue = placement.rotationDeg, animationSpec = smoothPosSpec, label = "lock_rot")
                            Box(
                                modifier = Modifier
                                    .zIndex(idx.toFloat())
                                    .graphicsLayer {
                                        translationX = animXPx
                                        translationY = animYPx
                                        rotationZ = animRot
                                    }
                            ) {
                                ArcanaLockedCardBack(
                                    remainingTurns = remTurns,
                                    width = (cardW - 4.dp).coerceAtLeast(44.dp),
                                    height = (cardH - 4.dp).coerceAtLeast(66.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
