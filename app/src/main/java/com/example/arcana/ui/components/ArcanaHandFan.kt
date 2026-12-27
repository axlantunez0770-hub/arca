package com.example.arcana.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
 * Mano semicircular real del jugador inferior, orientada hacia él sobre el borde de la mesa.
 * Se adapta dinámicamente a pantallas estrechas (móvil) y anchas (tablet / PC) y a manos grandes.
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
                // Unlocked selectable cards along the semicircular arc
                unlockedHand.forEachIndexed { idx, card ->
                    val placement = spec.placements.getOrNull(idx) ?: return@forEachIndexed
                    val isSelected = card.id in selectedCardIds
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
                        selectedCardIds.isEmpty() -> canPlaySolo || canStartChain
                        else -> canChainMatch
                    }

                    val animRot by animateFloatAsState(
                        targetValue = if (isSelected) placement.rotationDeg * 0.22f else placement.rotationDeg,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
                        label = "hand_rot_${card.id}"
                    )
                    val animLift by animateDpAsState(
                        targetValue = if (isSelected) (placement.offsetYDp - 20f).dp else placement.offsetYDp.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.76f),
                        label = "hand_lift_${card.id}"
                    )
                    val animScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.07f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
                        label = "hand_scale_${card.id}"
                    )

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .zIndex(if (isSelected) 40f + idx else idx.toFloat())
                            .offset(
                                x = placement.offsetXDp.dp,
                                y = animLift + 22.dp
                            )
                            .graphicsLayer {
                                rotationZ = animRot
                                scaleX = animScale
                                scaleY = animScale
                                alpha = if (isViewerTurn && !isCompatible) 0.56f else 1f
                            }
                    ) {
                        ArcanaCardView(
                            card = card,
                            width = cardW,
                            height = cardH,
                            selected = isSelected,
                            playable = isCompatible,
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

                // Locked (Cadenas Perpetuas) cards continue along the same semicircular arc
                lockedHand.forEachIndexed { lIdx, lCard ->
                    val idx = unlockedHand.size + lIdx
                    val placement = spec.placements.getOrNull(idx) ?: return@forEachIndexed
                    val lockState = game.lockedCards.firstOrNull { it.cardId == lCard.id }
                    val remTurns = lockState?.let { ls ->
                        game.activeEffects.firstOrNull { it.id == ls.effectId }?.remainingTurns
                    } ?: 0
                    Box(
                        modifier = Modifier
                            .zIndex(idx.toFloat())
                            .offset(
                                x = placement.offsetXDp.dp,
                                y = placement.offsetYDp.dp + 24.dp
                            )
                            .graphicsLayer { rotationZ = placement.rotationDeg }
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
