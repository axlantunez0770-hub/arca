package com.example.arcana.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.CardColor
import com.example.arcana.data.CardKind
import com.example.arcana.data.SkillLibrary
import com.example.ui.theme.*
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
 * Rediseño profundo de fantasía oscura adulta inspirado en la referencia oficial ARCANA:
 * - Fondo obsidiana profundo con vórtice arcano luminoso del color real de la carta.
 * - Doble marco metálico ornamentado con rombos/diamantes en las cuatro esquinas.
 * - Tipografía e iconografía marfil de alto contraste en esquinas y centro.
 * - Cartas negras/especiales con vórtice prismático de 4 colores e insignia +2 nítida.
 */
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
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val isRawDarkRainbow = card.isOddSpecialFourColors || card.hasColorChange
    val validInfusion = if (isRawDarkRainbow && infusedColor != null && infusedColor != CardColor.NEGRO) infusedColor else null
    val isDarkRainbow = isRawDarkRainbow && validInfusion == null
    val effectiveColor = when {
        validInfusion != null -> validInfusion
        isDarkRainbow -> CardColor.NEGRO
        card.specialDeckIndex == 15 -> CardColor.AZUL
        else -> card.color
    }
    // Daltonismo Global affects ONLY colored cards (Rojo, Azul, Amarillo, Verde). Black cards stay untouched!
    val daltonismoMasked = LocalDaltonismoGlobalActive.current &&
        !isDarkRainbow &&
        effectiveColor != null &&
        effectiveColor != CardColor.NEGRO
    val (vividColor, deepColor) = cardColorPair(effectiveColor)
    val glowColor = if (daltonismoMasked) {
        Color(0xFFC9B48B)
    } else when (effectiveColor) {
        CardColor.ROJO -> Color(0xFFFF3B4E)
        CardColor.AZUL -> Color(0xFF3EA0FF)
        CardColor.VERDE -> Color(0xFF3CF07E)
        CardColor.AMARILLO -> Color(0xFFFFD036)
        CardColor.NEGRO -> Color(0xFFD6B9F8)
        null -> Color(0xFFC596FF)
    }
    val metalRim = when {
        selected -> AntiqueGoldBright
        daltonismoMasked -> AntiqueGold.copy(alpha = 0.88f)
        validInfusion != null -> glowColor
        isDarkRainbow -> Color(0xFFA6987D)
        card.kind == CardKind.SPECIAL -> AntiqueGoldBright
        else -> AntiqueGold.copy(alpha = 0.85f)
    }
    val ivoryInk = Color(0xFFF6EFE0)

    val lift by animateDpAsState(
        targetValue = if (selected) 18.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "card_lift"
    )
    val shape = RoundedCornerShape(12.dp)
    val compact = width < 48.dp

    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = { onLongClick?.invoke() }
        )
    } else Modifier

    Box(
        modifier = modifier
            .offset(y = -lift)
            .width(width)
            .height(height)
            .then(
                if (compact) Modifier
                else Modifier.shadow(if (selected) 14.dp else 5.dp, shape, ambientColor = glowColor, spotColor = glowColor)
            )
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val minR = size.minDimension * 0.44f
                val bgBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDarkRainbow) Color(0xFF1F162C) else deepColor.copy(alpha = 0.92f),
                        Color(0xFF0A0710),
                        Color(0xFF040207)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.78f
                )
                val auraBrush = if (!isDarkRainbow) {
                    Brush.radialGradient(
                        colors = listOf(vividColor.copy(alpha = 0.62f), deepColor.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = minR * 1.45f
                    )
                } else null
                val pad = (w * 0.068f).coerceAtLeast(2.5f)
                val vortexStroke = (w * 0.036f).coerceAtLeast(1.8f)
                val prism = listOf(Color(0xFFFF3048), Color(0xFFFFCC29), Color(0xFF33D86B), Color(0xFF3B9CFF))
                val dR = (w * 0.068f).coerceAtLeast(3.5f)
                val diamonds = if (!compact) {
                    listOf(Offset(cx, pad + 1.5f), Offset(cx, h - pad - 1.5f)).map { pt ->
                        pt to Path().apply {
                            moveTo(pt.x, pt.y - dR)
                            lineTo(pt.x + dR * 0.85f, pt.y)
                            lineTo(pt.x, pt.y + dR)
                            lineTo(pt.x - dR * 0.85f, pt.y)
                            close()
                        }
                    }
                } else emptyList()

                onDrawBehind {
                    if (daltonismoMasked) {
                        // Reuse the exact same precomputed organic mixed-paint texture on every colored card
                        drawImage(
                            image = ArcanaDaltonismoPattern.bitmap,
                            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                            dstSize = androidx.compose.ui.unit.IntSize(
                                w.toInt().coerceAtLeast(1),
                                h.toInt().coerceAtLeast(1)
                            )
                        )
                        // Subtle dark vignette for crisp ivory legibility
                        drawRect(Color(0xFF0A0710).copy(alpha = 0.24f))
                        for (ring in 0 until 2) {
                            val scale = 0.88f + ring * 0.14f
                            drawArc(
                                Color(0xFFF6EFE0).copy(alpha = 0.28f - ring * 0.10f),
                                ring * 75f - 25f,
                                98f,
                                false,
                                Offset(cx - minR * scale, cy - minR * scale),
                                Size(minR * 2f * scale, minR * 2f * scale),
                                style = Stroke(vortexStroke * 0.9f, cap = StrokeCap.Round)
                            )
                        }
                    } else {
                        drawRect(bgBrush)
                        if (auraBrush != null) {
                            drawCircle(brush = auraBrush, center = Offset(cx, cy), radius = minR * 1.45f)
                        }
                        if (isDarkRainbow) {
                            prism.forEachIndexed { i, col ->
                                val start = i * 90f + 16f
                                drawArc(col.copy(alpha = 0.86f), start, 72f, false, Offset(cx - minR * 0.94f, cy - minR * 0.94f), Size(minR * 1.88f, minR * 1.88f), style = Stroke(vortexStroke * 1.65f, cap = StrokeCap.Round))
                                drawArc(col.copy(alpha = 0.36f), start + 14f, 60f, false, Offset(cx - minR * 1.12f, cy - minR * 1.12f), Size(minR * 2.24f, minR * 2.24f), style = Stroke(vortexStroke * 0.8f, cap = StrokeCap.Round))
                            }
                        } else {
                            for (ring in 0 until 3) {
                                val scale = 0.84f + ring * 0.14f
                                val sweep = 110f - ring * 18f
                                drawArc(glowColor.copy(alpha = 0.85f - ring * 0.24f), ring * 68f - 40f, sweep, false, Offset(cx - minR * scale, cy - minR * scale), Size(minR * 2f * scale, minR * 2f * scale), style = Stroke(vortexStroke * (1.25f - ring * 0.25f), cap = StrokeCap.Round))
                                drawArc(glowColor.copy(alpha = 0.78f - ring * 0.22f), ring * 68f + 140f, sweep, false, Offset(cx - minR * scale, cy - minR * scale), Size(minR * 2f * scale, minR * 2f * scale), style = Stroke(vortexStroke * (1.15f - ring * 0.24f), cap = StrokeCap.Round))
                            }
                        }
                    }
                    drawRoundRect(metalRim.copy(alpha = 0.78f), Offset(pad, pad), Size(w - pad * 2, h - pad * 2), CornerRadius(7f, 7f), style = Stroke((w * 0.018f).coerceAtLeast(1f)))
                    if (!compact) {
                        diamonds.forEach { (pt, diamond) ->
                            drawPath(diamond, Color(0xFF0E0A16))
                            drawPath(diamond, metalRim, style = Stroke(1.3f))
                            drawCircle(glowColor, radius = dR * 0.28f, center = pt)
                        }
                        for (corner in 0 until 4) {
                            val sx = if (corner % 2 == 0) 1f else -1f
                            val sy = if (corner < 2) 1f else -1f
                            val bx = if (corner % 2 == 0) pad else w - pad
                            val by = if (corner < 2) pad else h - pad
                            drawLine(metalRim.copy(alpha = 0.55f), Offset(bx + sx * 10f, by), Offset(bx, by + sy * 10f), 1.2f)
                        }
                    }
                }
            }
            .border(width = if (selected) 2.5.dp else 1.5.dp, color = metalRim, shape = shape)
            .then(clickMod)
            .testTag("card_${card.id}")
    ) {

        // Top-left & bottom-right high-contrast ivory indices
        val cornerText = when (card.kind) {
            CardKind.NUMERIC -> "${card.number}"
            CardKind.SKIP -> "Ø"
            CardKind.REVERSE -> "⇄"
            CardKind.SPECIAL -> if (card.showsPlusTwoSymbol) "+2" else "E"
        }
        val cornerFontSize = (width.value * 0.165f).coerceIn(7.5f, 13f).sp

        Text(
            text = cornerText,
            color = ivoryInk,
            fontSize = cornerFontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = if (compact) 3.dp else 6.dp, vertical = if (compact) 2.dp else 5.dp)
        )
        if (!compact) {
            Text(
                text = cornerText,
                color = ivoryInk,
                fontSize = cornerFontSize,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            )
        }

        // Prominent arcane +2 badge on special cards (top-right)
        if (card.showsPlusTwoSymbol && !compact) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xE69E192D))
                    .border(1.dp, AntiqueGoldBright, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "+2",
                    color = ivoryInk,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Center iconic artwork/symbol
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = if (compact) 2.dp else 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (card.kind) {
                CardKind.NUMERIC -> {
                    Text(
                        text = "${card.number}",
                        color = ivoryInk,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = (width.value * 0.48f).coerceAtLeast(14f).sp,
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black,
                                offset = Offset(0f, 3f),
                                blurRadius = 8f
                            )
                        ),
                        fontWeight = FontWeight.Bold
                    )
                }
                CardKind.SKIP -> {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Pierde Turno",
                        tint = ivoryInk,
                        modifier = Modifier.size((width.value * 0.48f).dp)
                    )
                }
                CardKind.REVERSE -> {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Reversa",
                        tint = ivoryInk,
                        modifier = Modifier.size((width.value * 0.50f).dp)
                    )
                }
                CardKind.SPECIAL -> {
                    val slotInfo = card.skillSlotNumber?.let { SkillLibrary.bySlot(it) }
                    if (slotInfo?.skillId != null) {
                        ArcanaSkillEmblem(
                            skillId = slotInfo.skillId,
                            size = (width.value * 0.44f).coerceIn(18f, 38f).dp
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
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = card.skillName ?: "Especial",
                            color = ivoryInk,
                            fontSize = (width.value * 0.105f).coerceIn(6.8f, 8.8f).sp,
                            lineHeight = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Subtle bottom descriptor on special cards only
        if (!compact && card.kind == CardKind.SPECIAL) {
            val isColorProhibidoCard = card.skillSlotNumber == com.example.arcana.data.SkillId.COLOR_PROHIBIDO.slotNumber
            Text(
                text = when {
                    isColorProhibidoCard -> "NEGRO · +2"
                    daltonismoMasked -> "COLOR ?"
                    validInfusion != null -> validInfusion.label.uppercase()
                    card.hasColorChange -> "CAMBIO"
                    card.isOddSpecialFourColors -> "4 COLORES"
                    else -> effectiveColor?.label?.uppercase() ?: "ESP"
                },
                color = if (isColorProhibidoCard) Color(0xFFFF6E7E) else glowColor,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
            )
        }

        // Soft obsidian veil when unplayable
        if (!playable && !selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x7807050C))
            )
        }

        // Selection golden sheen border glow
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, AntiqueGoldBright.copy(alpha = 0.9f), shape)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArcanaCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 112.dp,
    badgeCount: Int? = null,
    onClick: (() -> Unit)? = null
) {
    val isTiny = width <= 34.dp
    val shape = RoundedCornerShape(if (isTiny) 5.dp else 12.dp)
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .then(
                if (isTiny) Modifier
                else Modifier.shadow(6.dp, shape, ambientColor = ArcaneViolet, spotColor = AntiqueGold)
            )
            .clip(shape)
            .border(if (isTiny) 0.9.dp else 1.6.dp, AntiqueGold, shape)
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
    ) {
        Image(
            painter = painterResource(R.drawable.img_arcana_card_back),
            contentDescription = stringResource(R.string.desc_card_back),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (badgeCount != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xE60D0916))
                    .border(1.dp, AntiqueGoldBright, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$badgeCount",
                    color = AntiqueGoldBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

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
