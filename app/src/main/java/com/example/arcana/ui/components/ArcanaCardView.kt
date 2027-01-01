package com.example.arcana.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.CardColor
import com.example.arcana.data.CardKind
import com.example.arcana.data.GraphicsQuality
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillLibrary
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun skillIconFor(key: String?): ImageVector = when (key) {
    "blood_bond" -> Icons.Rounded.Bloodtype
    "color_search" -> Icons.Rounded.TravelExplore
    "rotation" -> Icons.Rounded.Cameraswitch
    "divide" -> Icons.Rounded.ContentCut
    "eye" -> Icons.Rounded.RemoveRedEye
    "frost" -> Icons.Rounded.AcUnit
    "bad_pick" -> Icons.Rounded.Style
    "banned_color" -> Icons.Rounded.DoNotDisturbOn
    "shuffle" -> Icons.Rounded.Shuffle
    "prism" -> Icons.Rounded.FilterVintage
    "beggar" -> Icons.Rounded.VolunteerActivism
    "roulette" -> Icons.Rounded.TrackChanges
    "last_shout" -> Icons.Rounded.Campaign
    "scales" -> Icons.Rounded.Balance
    "mask" -> Icons.Rounded.TheaterComedy
    "judgment" -> Icons.Rounded.Gavel
    "dome" -> Icons.Rounded.Shield
    "chain" -> Icons.Rounded.Bolt
    "crown" -> Icons.Rounded.Favorite
    "jinx" -> Icons.Rounded.Thunderstorm
    "chains" -> Icons.Rounded.Lock
    "balance" -> Icons.Rounded.Balance
    "epidemic" -> Icons.Rounded.Coronavirus
    else -> Icons.Rounded.AutoAwesome
}

/**
 * Rediseño completo artesanal de fantasía oscura para todas las cartas de ARCANA:
 * - Numéricas (0–9): filigrana temática única por color (llamas, oleaje, lianas, rayos solares,
 *   celosía obsidiana), doble marco biselado y medallón central hundido de máxima legibilidad.
 * - Especiales: marco ornamental por categoría, anillo de emblema para cada habilidad y sello
 *   arcano `+2` grabado directamente dentro de la superficie (sin cubo rojo flotante).
 * - Acción (Pierde Turno / Reversa): medallón circular biselado con iconografía marfil nítida.
 * - Reverso simétrico procedural legible desde cualquier ángulo del abanico.
 * - Aura discreta de prohibición (`isBannedForViewer`) sin ocultar valores ni emblemas.
 */
private val ArcanaCardShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArcanaCardView(
    card: ArcanaCard,
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 112.dp,
    selected: Boolean = false,
    playable: Boolean = true,
    infusedColor: CardColor? = null,
    isBannedForViewer: Boolean = false,
    externalLiftHandled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val quality = LocalGraphicsQuality.current
    val isRawDarkRainbow = card.isOddSpecialFourColors || card.hasColorChange
    val validInfusion = if (isRawDarkRainbow && infusedColor != null && infusedColor != CardColor.NEGRO) infusedColor else null
    val isDarkRainbow = isRawDarkRainbow && validInfusion == null
    val effectiveColor = when {
        validInfusion != null -> validInfusion
        isDarkRainbow -> CardColor.NEGRO
        card.specialDeckIndex == 15 -> CardColor.AZUL
        else -> card.color
    }
    val daltonismoMasked = LocalDaltonismoGlobalActive.current &&
        !isDarkRainbow &&
        effectiveColor != null &&
        effectiveColor != CardColor.NEGRO
    val (vividColor, deepColor) = cardColorPair(effectiveColor)
    val glowColor = if (daltonismoMasked) {
        Color(0xFFC9B48B)
    } else when (effectiveColor) {
        CardColor.ROJO -> Color(0xFFFF3B52)
        CardColor.AZUL -> Color(0xFF3EA4FF)
        CardColor.VERDE -> Color(0xFF3CF082)
        CardColor.AMARILLO -> Color(0xFFFFD03C)
        CardColor.NEGRO -> Color(0xFFD5B5FA)
        null -> Color(0xFFC596FF)
    }
    val specialAccent = when {
        card.skillSlotNumber == SkillId.COLOR_PROHIBIDO.slotNumber -> Color(0xFFFF5970)
        card.showsPlusTwoSymbol -> Color(0xFFE58C5A)
        card.hasColorChange -> Color(0xFFE8C56E)
        card.kind == CardKind.SPECIAL -> AntiqueGoldBright
        else -> AntiqueGold.copy(alpha = 0.88f)
    }
    val metalRim = when {
        selected -> AntiqueGoldBright
        isBannedForViewer -> Color(0xFFCC4B60)
        daltonismoMasked -> AntiqueGold.copy(alpha = 0.88f)
        validInfusion != null -> glowColor
        isDarkRainbow -> Color(0xFFB5A482)
        card.kind == CardKind.SPECIAL -> specialAccent
        else -> AntiqueGold.copy(alpha = 0.86f)
    }
    val ivoryInk = Color(0xFFF7F0E2)
    val bronzeLine = Color(0xFF8C714A)

    val liftPx = if (externalLiftHandled) {
        0f
    } else {
        animateFloatAsState(
            targetValue = if (selected) 16f else 0f,
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
            label = "card_lift_gpu"
        ).value
    }
    val shape = ArcanaCardShape
    val compact = width < 48.dp

    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                onLongClick?.invoke()
            }
        )
    } else Modifier

    val isPlusTwo = card.showsPlusTwoSymbol

    Box(
        modifier = modifier
            .graphicsLayer {
                if (!externalLiftHandled && liftPx != 0f) {
                    translationY = -liftPx * density
                }
            }
            .width(width)
            .height(height)
            .then(
                if (compact || externalLiftHandled || quality == GraphicsQuality.BAJA) Modifier
                else Modifier.shadow(
                    elevation = quality.maxShadowElevationDp.coerceAtMost(8f).dp,
                    shape = shape,
                    ambientColor = if (isBannedForViewer) Color(0xFF9E1F34) else glowColor,
                    spotColor = if (isBannedForViewer) Color(0xFFD6324B) else glowColor
                )
            )
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val minR = size.minDimension * 0.44f
                val pad = (w * 0.064f).coerceAtLeast(2.4f)
                val innerPad = pad + (w * 0.036f).coerceAtLeast(1.8f)

                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        if (isDarkRainbow) Color(0xFF1E142D) else deepColor.copy(alpha = 0.96f),
                        Color(0xFF0A0610),
                        if (isDarkRainbow) Color(0xFF150E22) else deepColor.copy(alpha = 0.72f)
                    )
                )
                val coreGlowBrush = if (!isDarkRainbow) {
                    Brush.radialGradient(
                        colors = listOf(
                            vividColor.copy(alpha = 0.56f),
                            deepColor.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = minR * 1.52f
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6B3EC4).copy(alpha = 0.36f),
                            Color(0xFF1B102B).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = minR * 1.48f
                    )
                }
                val medallionRx = if (card.kind == CardKind.NUMERIC) minR * 0.72f else minR * 0.68f
                val medallionRy = if (card.kind == CardKind.NUMERIC) minR * 0.88f else minR * 0.68f
                val medallionBrush = Brush.radialGradient(
                    colors = listOf(
                        if (daltonismoMasked) Color(0xFF1A1412)
                        else deepColor.copy(alpha = 0.58f),
                        Color(0xFF09060E).copy(alpha = 0.92f)
                    ),
                    center = Offset(cx, cy - medallionRy * 0.18f),
                    radius = medallionRy * 1.35f
                )
                val prism = listOf(Color(0xFFFF3652), Color(0xFFFFCC33), Color(0xFF36DB72), Color(0xFF3FA0FF))
                val bannedGlowBrush = if (isBannedForViewer) {
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x66A81D34)),
                        center = Offset(cx, cy),
                        radius = maxOf(w, h) * 0.72f
                    )
                } else null

                val dR = (w * 0.056f).coerceAtLeast(3.0f)
                val topDiamond = Path().apply {
                    moveTo(cx, pad - dR * 0.25f)
                    lineTo(cx + dR * 0.9f, pad + dR * 0.55f)
                    lineTo(cx, pad + dR * 1.35f)
                    lineTo(cx - dR * 0.9f, pad + dR * 0.55f)
                    close()
                }
                val bottomDiamond = Path().apply {
                    moveTo(cx, h - pad - dR * 1.35f)
                    lineTo(cx + dR * 0.9f, h - pad - dR * 0.55f)
                    lineTo(cx, h - pad + dR * 0.25f)
                    lineTo(cx - dR * 0.9f, h - pad - dR * 0.55f)
                    close()
                }

                // Integrated engraved crest path for +2 special cards (replaces old floating red box!)
                val crestW = (w * 0.29f).coerceAtLeast(15f)
                val crestH = (h * 0.145f).coerceAtLeast(11f)
                val crestLeft = w - innerPad - crestW
                val crestTop = innerPad + 0.5f
                val crestPath = Path().apply {
                    moveTo(crestLeft + crestW * 0.16f, crestTop)
                    lineTo(crestLeft + crestW, crestTop)
                    lineTo(crestLeft + crestW, crestTop + crestH * 0.72f)
                    quadraticTo(
                        crestLeft + crestW * 0.70f,
                        crestTop + crestH * 1.18f,
                        crestLeft + crestW * 0.34f,
                        crestTop + crestH * 0.96f
                    )
                    quadraticTo(
                        crestLeft,
                        crestTop + crestH * 0.68f,
                        crestLeft,
                        crestTop + crestH * 0.24f
                    )
                    close()
                }

                onDrawBehind {
                    if (daltonismoMasked) {
                        drawImage(
                            image = ArcanaDaltonismoPattern.bitmap,
                            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                            dstSize = androidx.compose.ui.unit.IntSize(
                                w.toInt().coerceAtLeast(1),
                                h.toInt().coerceAtLeast(1)
                            )
                        )
                        drawRect(Color(0xFF0A0610).copy(alpha = 0.28f))
                    } else {
                        drawRect(bgBrush)
                        drawCircle(brush = coreGlowBrush, center = Offset(cx, cy), radius = minR * 1.52f)
                        if (!compact && quality.showCardFiligree) {
                            if (isDarkRainbow) {
                                drawPrismLattice(cx, cy, minR, prism, w)
                            } else {
                                drawColorMotifFiligree(
                                    color = effectiveColor,
                                    accent = glowColor,
                                    cx = cx,
                                    cy = cy,
                                    w = w,
                                    h = h,
                                    minR = minR
                                )
                            }
                        }
                    }

                    // Double-beveled dark-fantasy frame
                    drawRoundRect(
                        color = metalRim.copy(alpha = 0.85f),
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2f, h - pad * 2f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                        style = Stroke((w * 0.019f).coerceAtLeast(1.0f))
                    )
                    if (!compact) {
                        drawRoundRect(
                            color = bronzeLine.copy(alpha = if (card.kind == CardKind.SPECIAL) 0.78f else 0.50f),
                            topLeft = Offset(innerPad, innerPad),
                            size = Size(w - innerPad * 2f, h - innerPad * 2f),
                            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                            style = Stroke((w * 0.010f).coerceAtLeast(0.75f))
                        )
                    }

                    // Central recessed medallion (unifies Numeric, Action, and Special cards)
                    if (card.kind == CardKind.SPECIAL) {
                        // Subtle circular halo ring behind special skill emblem
                        val ringCy = cy - h * 0.06f
                        val ringR = minR * 0.68f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF0A0610).copy(alpha = 0.86f), Color(0xFF171022).copy(alpha = 0.55f)),
                                center = Offset(cx, ringCy),
                                radius = ringR
                            ),
                            radius = ringR,
                            center = Offset(cx, ringCy)
                        )
                        drawCircle(
                            color = if (isDarkRainbow) AntiqueGoldBright.copy(alpha = 0.65f) else glowColor.copy(alpha = 0.62f),
                            radius = ringR,
                            center = Offset(cx, ringCy),
                            style = Stroke((w * 0.018f).coerceAtLeast(1.0f))
                        )
                        if (!compact) {
                            drawCircle(
                                color = metalRim.copy(alpha = 0.35f),
                                radius = ringR * 1.15f,
                                center = Offset(cx, ringCy),
                                style = Stroke(0.9f)
                            )
                        }
                    } else {
                        drawOval(
                            brush = medallionBrush,
                            topLeft = Offset(cx - medallionRx, cy - medallionRy),
                            size = Size(medallionRx * 2f, medallionRy * 2f)
                        )
                        drawOval(
                            color = if (daltonismoMasked) AntiqueGold.copy(alpha = 0.62f) else glowColor.copy(alpha = 0.55f),
                            topLeft = Offset(cx - medallionRx, cy - medallionRy),
                            size = Size(medallionRx * 2f, medallionRy * 2f),
                            style = Stroke((w * 0.020f).coerceAtLeast(1.0f))
                        )
                        if (!compact) {
                            drawOval(
                                color = metalRim.copy(alpha = 0.36f),
                                topLeft = Offset(cx - medallionRx * 1.13f, cy - medallionRy * 1.10f),
                                size = Size(medallionRx * 2.26f, medallionRy * 2.20f),
                                style = Stroke(0.9f)
                            )
                        }
                    }

                    // Ornate corner brackets and top/bottom filigree diamonds
                    if (!compact) {
                        val tick = (w * 0.105f).coerceAtLeast(5f)
                        for (corner in 0 until 4) {
                            val sx = if (corner % 2 == 0) 1f else -1f
                            val sy = if (corner < 2) 1f else -1f
                            val bx = if (corner % 2 == 0) innerPad else w - innerPad
                            val by = if (corner < 2) innerPad else h - innerPad
                            drawLine(
                                color = metalRim.copy(alpha = 0.62f),
                                start = Offset(bx + sx * tick, by),
                                end = Offset(bx, by + sy * tick),
                                strokeWidth = 1.1f
                            )
                            drawCircle(
                                color = if (isDarkRainbow) AntiqueGoldBright else glowColor.copy(alpha = 0.85f),
                                radius = 1.6f,
                                center = Offset(bx + sx * 2.8f, by + sy * 2.8f)
                            )
                        }
                        listOf(topDiamond to Offset(cx, pad + dR * 0.55f), bottomDiamond to Offset(cx, h - pad - dR * 0.55f)).forEach { (p, pt) ->
                            drawPath(p, Color(0xFF0C0813))
                            drawPath(p, metalRim.copy(alpha = 0.90f), style = Stroke(1.1f))
                            drawCircle(if (isDarkRainbow) AntiqueGoldBright else glowColor, radius = dR * 0.28f, center = pt)
                        }
                    }

                    // Integrated engraved arcane +2 crest (replaces old floating top-right red cube!)
                    if (isPlusTwo && !compact) {
                        drawPath(
                            path = crestPath,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF2B1218), Color(0xFF140910)),
                                start = Offset(crestLeft, crestTop),
                                end = Offset(crestLeft + crestW, crestTop + crestH)
                            )
                        )
                        drawPath(
                            path = crestPath,
                            color = AntiqueGoldBright.copy(alpha = 0.82f),
                            style = Stroke(width = 1.1f)
                        )
                    }

                    // Subtle dark-fantasy aura & edge hairline when color is prohibited for this viewer
                    if (bannedGlowBrush != null) {
                        drawRect(bannedGlowBrush)
                        drawRoundRect(
                            color = Color(0xFFE03E58).copy(alpha = 0.72f),
                            topLeft = Offset(1.5f, 1.5f),
                            size = Size(w - 3f, h - 3f),
                            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                            style = Stroke((w * 0.024f).coerceAtLeast(1.2f))
                        )
                        if (!compact) {
                            // Subtle etched prohibition seal in bottom-left margin (never obscures center)
                            val sealCenter = Offset(innerPad + w * 0.11f, h - innerPad - w * 0.11f)
                            val sealR = (w * 0.078f).coerceIn(4.2f, 6.8f)
                            drawCircle(Color(0xCC18080E), radius = sealR, center = sealCenter)
                            drawCircle(Color(0xFFFF5E74), radius = sealR, center = sealCenter, style = Stroke(1.3f))
                            drawLine(
                                color = Color(0xFFFF5E74),
                                start = Offset(sealCenter.x - sealR * 0.62f, sealCenter.y - sealR * 0.62f),
                                end = Offset(sealCenter.x + sealR * 0.62f, sealCenter.y + sealR * 0.62f),
                                strokeWidth = 1.3f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
            .border(width = if (selected) 2.3.dp else 1.4.dp, color = metalRim, shape = shape)
            .then(clickMod)
            .testTag("card_${card.id}")
    ) {
        // High-contrast corner indices
        val cornerText = when (card.kind) {
            CardKind.NUMERIC -> "${card.number}"
            CardKind.SKIP -> "Ø"
            CardKind.REVERSE -> "⇄"
            CardKind.SPECIAL -> "✦"
        }
        val cornerFontSize = (width.value * 0.165f).coerceIn(7.5f, 13f).sp

        Text(
            text = cornerText,
            color = if (isBannedForViewer) Color(0xFFFFD3DA) else ivoryInk,
            fontSize = cornerFontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = if (compact) 3.dp else 7.dp, vertical = if (compact) 2.dp else 6.dp)
        )
        if (!compact) {
            Text(
                text = cornerText,
                color = if (isBannedForViewer) Color(0xFFFFD3DA) else ivoryInk,
                fontSize = cornerFontSize,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            )
        }

        // Integrated +2 engraved label positioned precisely inside the stamped top-right crest
        if (isPlusTwo && !compact) {
            Text(
                text = "+2",
                color = AntiqueGoldBright,
                fontSize = (width.value * 0.128f).coerceIn(7.5f, 10.5f).sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (height.value * 0.068f).dp, end = (width.value * 0.115f).dp)
            )
        }

        // Center iconic artwork / value inside recessed medallion
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = if (compact) 2.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (card.kind) {
                CardKind.NUMERIC -> {
                    Text(
                        text = "${card.number}",
                        color = ivoryInk,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = (width.value * 0.49f).coerceAtLeast(14f).sp,
                            shadow = Shadow(
                                color = if (daltonismoMasked) Color.Black else glowColor.copy(alpha = 0.65f),
                                offset = Offset(0f, 2f),
                                blurRadius = 10f
                            )
                        ),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                CardKind.SKIP -> {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Pierde Turno",
                        tint = ivoryInk,
                        modifier = Modifier.size((width.value * 0.46f).dp)
                    )
                }
                CardKind.REVERSE -> {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Reversa",
                        tint = ivoryInk,
                        modifier = Modifier.size((width.value * 0.48f).dp)
                    )
                }
                CardKind.SPECIAL -> {
                    val slotInfo = card.skillSlotNumber?.let { SkillLibrary.bySlot(it) }
                    if (slotInfo?.skillId != null) {
                        ArcanaSkillEmblem(
                            skillId = slotInfo.skillId,
                            size = (width.value * 0.42f).coerceIn(18f, 36f).dp
                        )
                    } else {
                        Icon(
                            imageVector = skillIconFor(slotInfo?.symbolKey),
                            contentDescription = card.skillName,
                            tint = AntiqueGoldBright,
                            modifier = Modifier.size((width.value * 0.34f).dp)
                        )
                    }
                    if (!compact) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = card.skillName ?: "Especial",
                            color = ivoryInk,
                            fontSize = (width.value * 0.102f).coerceIn(6.6f, 8.6f).sp,
                            lineHeight = 9.2.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Subtle engraved footer descriptor on special cards
        if (!compact && card.kind == CardKind.SPECIAL) {
            val isColorProhibidoCard = card.skillSlotNumber == SkillId.COLOR_PROHIBIDO.slotNumber
            Text(
                text = when {
                    isColorProhibidoCard -> "PROHIBIDO · +2"
                    daltonismoMasked -> "COLOR ?"
                    validInfusion != null -> validInfusion.label.uppercase()
                    card.hasColorChange -> "CAMBIO"
                    card.isOddSpecialFourColors -> "4 COLORES"
                    else -> effectiveColor?.label?.uppercase() ?: "ARCANA"
                },
                color = if (isColorProhibidoCard) Color(0xFFFF7A8C) else glowColor,
                fontSize = 6.2.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }

        // Soft obsidian veil when unplayable
        if (!playable && !selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x7006040A))
            )
        }

        // Selection golden rim
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, AntiqueGoldBright.copy(alpha = 0.92f), shape)
            )
        }
    }
}

private fun DrawScope.drawPrismLattice(
    cx: Float,
    cy: Float,
    minR: Float,
    prism: List<Color>,
    cardWidth: Float
) {
    val stroke = (cardWidth * 0.032f).coerceAtLeast(1.6f)
    prism.forEachIndexed { i, col ->
        val start = i * 90f + 14f
        drawArc(
            color = col.copy(alpha = 0.78f),
            startAngle = start,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(cx - minR * 0.98f, cy - minR * 0.98f),
            size = Size(minR * 1.96f, minR * 1.96f),
            style = Stroke(stroke * 1.35f, cap = StrokeCap.Round)
        )
        drawArc(
            color = col.copy(alpha = 0.28f),
            startAngle = start + 12f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(cx - minR * 1.18f, cy - minR * 1.18f),
            size = Size(minR * 2.36f, minR * 2.36f),
            style = Stroke(stroke * 0.7f, cap = StrokeCap.Round)
        )
    }
    // Delicate star-lattice crosshair
    val d = minR * 1.24f
    for (i in 0 until 8) {
        val a = (i * 45.0 * PI / 180.0)
        drawLine(
            color = AntiqueGoldBright.copy(alpha = if (i % 2 == 0) 0.22f else 0.12f),
            start = Offset(cx + cos(a).toFloat() * minR * 0.74f, cy + sin(a).toFloat() * minR * 0.74f),
            end = Offset(cx + cos(a).toFloat() * d, cy + sin(a).toFloat() * d),
            strokeWidth = 0.9f
        )
    }
}

private fun DrawScope.drawColorMotifFiligree(
    color: CardColor?,
    accent: Color,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    minR: Float
) {
    val lineW = (w * 0.022f).coerceAtLeast(1.1f)
    when (color) {
        CardColor.ROJO -> {
            // Flame filigree tongues rising from base & top
            for (side in listOf(-1f, 1f)) {
                val p = Path().apply {
                    moveTo(cx + side * minR * 0.28f, h * 0.88f)
                    cubicTo(
                        cx + side * minR * 1.05f, h * 0.68f,
                        cx + side * minR * 0.96f, h * 0.34f,
                        cx + side * minR * 0.22f, h * 0.12f
                    )
                }
                drawPath(p, accent.copy(alpha = 0.34f), style = Stroke(lineW * 1.45f, cap = StrokeCap.Round))
                val p2 = Path().apply {
                    moveTo(cx + side * minR * 0.56f, h * 0.82f)
                    quadraticTo(cx + side * minR * 1.15f, h * 0.50f, cx + side * minR * 0.42f, h * 0.22f)
                }
                drawPath(p2, accent.copy(alpha = 0.18f), style = Stroke(lineW * 0.9f, cap = StrokeCap.Round))
            }
        }
        CardColor.AZUL -> {
            // Tidal crescent ripple arcs
            for (ring in 0 until 3) {
                val s = 0.88f + ring * 0.17f
                drawArc(
                    color = accent.copy(alpha = 0.38f - ring * 0.09f),
                    startAngle = -55f + ring * 18f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - minR * s, cy - minR * s),
                    size = Size(minR * 2f * s, minR * 2f * s),
                    style = Stroke(lineW * 1.25f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent.copy(alpha = 0.34f - ring * 0.09f),
                    startAngle = 125f + ring * 18f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - minR * s, cy - minR * s),
                    size = Size(minR * 2f * s, minR * 2f * s),
                    style = Stroke(lineW * 1.25f, cap = StrokeCap.Round)
                )
            }
        }
        CardColor.VERDE -> {
            // Symmetrical sylvan vine tendrils & subtle leaf crests
            for (side in listOf(-1f, 1f)) {
                val vine = Path().apply {
                    moveTo(cx, h * 0.90f)
                    cubicTo(
                        cx + side * minR * 1.18f, h * 0.72f,
                        cx + side * minR * 0.45f, h * 0.36f,
                        cx + side * minR * 0.92f, h * 0.16f
                    )
                }
                drawPath(vine, accent.copy(alpha = 0.32f), style = Stroke(lineW * 1.15f, cap = StrokeCap.Round))
                drawCircle(accent.copy(alpha = 0.25f), radius = w * 0.036f, center = Offset(cx + side * minR * 0.72f, h * 0.26f))
                drawCircle(accent.copy(alpha = 0.22f), radius = w * 0.030f, center = Offset(cx + side * minR * 0.80f, h * 0.74f))
            }
        }
        CardColor.AMARILLO -> {
            // Solar corona radiating rays
            for (i in 0 until 12) {
                val a = (i * 30.0 * PI / 180.0)
                val inner = minR * 0.82f
                val outer = minR * (if (i % 2 == 0) 1.38f else 1.16f)
                drawLine(
                    color = accent.copy(alpha = if (i % 2 == 0) 0.34f else 0.18f),
                    start = Offset(cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner),
                    end = Offset(cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer),
                    strokeWidth = if (i % 2 == 0) lineW * 1.1f else lineW * 0.75f,
                    cap = StrokeCap.Round
                )
            }
        }
        CardColor.NEGRO, null -> {
            // Obsidian geometric star-lattice
            val diamond = Path().apply {
                moveTo(cx, h * 0.12f)
                lineTo(w * 0.88f, cy)
                lineTo(cx, h * 0.88f)
                lineTo(w * 0.12f, cy)
                close()
            }
            drawPath(diamond, accent.copy(alpha = 0.30f), style = Stroke(lineW * 1.0f))
            drawCircle(accent.copy(alpha = 0.20f), radius = minR * 1.12f, center = Offset(cx, cy), style = Stroke(lineW * 0.9f))
        }
    }
}

/**
 * Reverso simétrico elaborado de fantasía oscura dibujado proceduralmente (sin recortes ni distorsión
 * al rotar en abanico semicircular). Optimizado con drawWithCache y adaptado a [LocalGraphicsQuality].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArcanaCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 112.dp,
    badgeCount: Int? = null,
    onClick: (() -> Unit)? = null
) {
    val quality = LocalGraphicsQuality.current
    val isTiny = width <= 34.dp
    val shape = RoundedCornerShape(if (isTiny) 5.dp else 12.dp)
    val cardBackDesc = stringResourceFallback()
    val shadowDp = if (isTiny) 0.dp else quality.maxShadowElevationDp.coerceAtMost(8f).dp
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics { contentDescription = cardBackDesc }
            .then(
                if (isTiny || quality == GraphicsQuality.BAJA) Modifier
                else Modifier.shadow(shadowDp, shape, ambientColor = ArcaneViolet, spotColor = AntiqueGold)
            )
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val minR = size.minDimension * 0.37f
                val pad = (w * 0.072f).coerceAtLeast(1.6f)
                val innerPad = (w * 0.125f).coerceAtLeast(2.8f)

                val bg = Brush.radialGradient(
                    colors = listOf(Color(0xFF311E4A), Color(0xFF170D28), Color(0xFF07040C)),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.72f
                )
                val auraBrush = Brush.radialGradient(
                    colors = listOf(Color(0x66A855F7), Color(0x33D4A24C), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minR * 1.15f
                )
                val crestFrameBrush = Brush.linearGradient(
                    colors = listOf(AntiqueGoldBright, Color(0xFFBF8A30), AntiqueGoldBright),
                    start = Offset(pad, pad),
                    end = Offset(w - pad, h - pad)
                )

                // 12-point gilded compass star
                val starPath = Path().apply {
                    val pts = 12
                    for (i in 0 until pts * 2) {
                        val a = (i * PI / pts) - PI / 2.0
                        val r = when {
                            i % 4 == 0 -> minR * 0.96f
                            i % 2 == 0 -> minR * 0.74f
                            else -> minR * 0.34f
                        }
                        val x = cx + cos(a).toFloat() * r
                        val y = cy + sin(a).toFloat() * r
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                // Elongated gothic cartouche diamond framing the crest
                val diamondOuter = Path().apply {
                    moveTo(cx, innerPad + h * 0.04f)
                    lineTo(w - innerPad - w * 0.02f, cy)
                    lineTo(cx, h - innerPad - h * 0.04f)
                    lineTo(innerPad + w * 0.02f, cy)
                    close()
                }
                val diamondInner = Path().apply {
                    moveTo(cx, innerPad + h * 0.11f)
                    lineTo(w - innerPad - w * 0.10f, cy)
                    lineTo(cx, h - innerPad - h * 0.11f)
                    lineTo(innerPad + w * 0.10f, cy)
                    close()
                }
                // Engraved central Arcane Eye almond silhouette
                val eyePath = Path().apply {
                    val ew = minR * 0.56f
                    val eh = minR * 0.30f
                    moveTo(cx - ew, cy)
                    quadraticTo(cx, cy - eh * 1.45f, cx + ew, cy)
                    quadraticTo(cx, cy + eh * 1.45f, cx - ew, cy)
                    close()
                }
                // Corner scroll brackets
                val cornerLen = (w * 0.17f).coerceAtLeast(5f)
                val cornerPath = Path().apply {
                    val l = pad + 1.8f
                    val r = w - pad - 1.8f
                    val t = pad + 1.8f
                    val b = h - pad - 1.8f
                    // Top-left
                    moveTo(l, t + cornerLen); lineTo(l, t); lineTo(l + cornerLen, t)
                    // Top-right
                    moveTo(r - cornerLen, t); lineTo(r, t); lineTo(r, t + cornerLen)
                    // Bottom-left
                    moveTo(l, b - cornerLen); lineTo(l, b); lineTo(l + cornerLen, b)
                    // Bottom-right
                    moveTo(r - cornerLen, b); lineTo(r, b); lineTo(r, b - cornerLen)
                }

                onDrawBehind {
                    drawRect(bg)
                    if (!isTiny && quality.showCardFiligree) {
                        // Subtle sacred diamond lattice tapestry
                        val step = (w * 0.18f).coerceAtLeast(8f)
                        var offset = -h
                        while (offset < w + h) {
                            drawLine(
                                color = AntiqueGold.copy(alpha = 0.085f),
                                start = Offset(offset, 0f),
                                end = Offset(offset + h, h),
                                strokeWidth = 0.7f
                            )
                            drawLine(
                                color = AntiqueGold.copy(alpha = 0.085f),
                                start = Offset(offset, h),
                                end = Offset(offset + h, 0f),
                                strokeWidth = 0.7f
                            )
                            offset += step
                        }
                    }
                    if (!isTiny && quality.showAdvancedGlows) {
                        drawCircle(auraBrush, radius = minR * 1.15f, center = Offset(cx, cy))
                    }
                    // Outer & inner gilded borders
                    drawRoundRect(
                        brush = crestFrameBrush,
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2f, h - pad * 2f),
                        cornerRadius = CornerRadius(w * 0.085f, w * 0.085f),
                        style = Stroke((w * 0.024f).coerceAtLeast(0.85f))
                    )
                    if (!isTiny) {
                        drawRoundRect(
                            color = AntiqueGold.copy(alpha = 0.42f),
                            topLeft = Offset(innerPad, innerPad),
                            size = Size(w - innerPad * 2f, h - innerPad * 2f),
                            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                            style = Stroke(0.9f)
                        )
                        // Ornate corner brackets & jewel studs
                        drawPath(cornerPath, AntiqueGoldBright.copy(alpha = 0.85f), style = Stroke((w * 0.022f).coerceAtLeast(1.1f), cap = StrokeCap.Round))
                        val studOff = pad + 4.8f
                        val studR = (w * 0.022f).coerceAtLeast(1.2f)
                        drawCircle(AntiqueGoldBright, studR, Offset(studOff, studOff))
                        drawCircle(AntiqueGoldBright, studR, Offset(w - studOff, studOff))
                        drawCircle(AntiqueGoldBright, studR, Offset(studOff, h - studOff))
                        drawCircle(AntiqueGoldBright, studR, Offset(w - studOff, h - studOff))

                        // Double gothic cartouche diamonds
                        drawPath(diamondOuter, AntiqueGoldBright.copy(alpha = 0.44f), style = Stroke(1.05f))
                        if (quality.level >= 1) {
                            drawPath(diamondInner, AntiqueGold.copy(alpha = 0.28f), style = Stroke(0.8f))
                        }
                        // Top & bottom symmetrical crescent moons
                        val moonW = minR * 0.92f
                        val moonH = minR * 0.36f
                        drawArc(
                            color = AntiqueGoldBright.copy(alpha = 0.68f),
                            startAngle = 205f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(cx - moonW * 0.5f, innerPad + h * 0.065f),
                            size = Size(moonW, moonH),
                            style = Stroke((w * 0.020f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = AntiqueGoldBright.copy(alpha = 0.68f),
                            startAngle = 25f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(cx - moonW * 0.5f, h - innerPad - h * 0.065f - moonH),
                            size = Size(moonW, moonH),
                            style = Stroke((w * 0.020f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
                        )
                        // Astrolabe cardinal ring + degree ticks
                        val ringR = minR * 0.88f
                        drawCircle(AntiqueGold.copy(alpha = 0.45f), radius = ringR, center = Offset(cx, cy), style = Stroke(0.95f))
                        if (quality.level >= 2) {
                            for (i in 0 until 12) {
                                val a = i * (PI / 6.0)
                                val innerT = ringR * 0.90f
                                val outerT = ringR * (if (i % 3 == 0) 1.09f else 1.02f)
                                drawLine(
                                    color = AntiqueGoldBright.copy(alpha = if (i % 3 == 0) 0.72f else 0.38f),
                                    start = Offset(cx + cos(a).toFloat() * innerT, cy + sin(a).toFloat() * innerT),
                                    end = Offset(cx + cos(a).toFloat() * outerT, cy + sin(a).toFloat() * outerT),
                                    strokeWidth = if (i % 3 == 0) 1.25f else 0.8f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Central medallion + 12-point gilded compass star
                    drawCircle(Color(0xFF120920), radius = minR * 0.62f, center = Offset(cx, cy))
                    drawPath(
                        starPath,
                        AntiqueGoldBright.copy(alpha = 0.86f),
                        style = Stroke((w * 0.020f).coerceAtLeast(0.75f))
                    )
                    drawCircle(Color(0xFF281242), radius = minR * 0.44f, center = Offset(cx, cy))

                    // Engraved Arcane Eye sigil inside the crest
                    drawPath(eyePath, Color(0xFF0A0512))
                    drawPath(eyePath, AntiqueGoldBright.copy(alpha = 0.88f), style = Stroke((w * 0.018f).coerceAtLeast(0.75f)))
                    drawCircle(Color(0xFFA855F7).copy(alpha = 0.78f), radius = (minR * 0.16f).coerceAtLeast(1.4f), center = Offset(cx, cy))
                    drawOval(
                        color = Color(0xFFFFF0B8),
                        topLeft = Offset(cx - minR * 0.045f, cy - minR * 0.14f),
                        size = Size((minR * 0.09f).coerceAtLeast(1.0f), (minR * 0.28f).coerceAtLeast(2.2f))
                    )

                    // Extra constellation accents exclusive to ULTRA quality
                    if (!isTiny && quality == GraphicsQuality.ULTRA) {
                        val pts = listOf(
                            Offset(cx, innerPad + h * 0.03f),
                            Offset(cx, h - innerPad - h * 0.03f),
                            Offset(innerPad + w * 0.05f, cy),
                            Offset(w - innerPad - w * 0.05f, cy)
                        )
                        pts.forEach { pt ->
                            drawCircle(Color(0xFFFFE59E), radius = (w * 0.018f).coerceAtLeast(1.1f), center = pt)
                        }
                    }
                }
            }
            .border(if (isTiny) 0.9.dp else 1.5.dp, AntiqueGold, shape)
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
    ) {
        if (badgeCount != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xEE0D0916))
                    .border(1.1.dp, AntiqueGoldBright, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$badgeCount",
                    color = AntiqueGoldBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

private fun stringResourceFallback(): String = "Reverso de carta ARCANA"

/**
 * Carta boca abajo sellada por Cadenas Perpetuas con eslabones de hierro forjado y candado.
 */
@Composable
fun ArcanaLockedCardBack(
    remainingTurns: Int,
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 112.dp
) {
    val isTiny = width <= 34.dp
    val shape = RoundedCornerShape(if (isTiny) 5.dp else 12.dp)
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .then(
                if (isTiny) Modifier
                else Modifier.shadow(6.dp, shape, ambientColor = Color.Black, spotColor = Color(0xFF4F463B))
            )
            .clip(shape)
            .background(Color(0xFF1A1613))
            .border(if (isTiny) 1.dp else 1.8.dp, Color(0xFF9C8E78), shape)
    ) {
        ArcanaCardBack(width = width, height = height)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9E0E0B09))
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val iron = Color(0xFFA89C8D)
            val shadow = Color(0xFF3E3730)
            drawLine(shadow, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = 8f)
            drawLine(iron, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = 3.5f)
            drawLine(shadow, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 8f)
            drawLine(iron, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 3.5f)
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Carta encadenada ($remainingTurns turnos restantes)",
                tint = AntiqueGoldBright,
                modifier = Modifier.size((width.value * 0.34f).dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xE6221C16))
                    .border(1.dp, Color(0xFFB5A996), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "${remainingTurns}T",
                    color = AntiqueGoldBright,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
