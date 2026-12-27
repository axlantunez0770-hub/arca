package com.example.arcana.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.BotDifficulty
import com.example.arcana.data.PlayerType
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

data class TavernSeatTheme(
    val id: String,
    val label: String,
    val glow: Color,
    val deep: Color,
    val rim: Color
)

/**
 * 8 arquetipos distintos y reconocibles con sus pedestales de color inspirados
 * en la mesa oficial de fantasía oscura ARCANA.
 */
object TavernSeatThemes {
    private val list = listOf(
        TavernSeatTheme("arcano", "Hechicero", Color(0xFF2979FF), Color(0xFF0A2463), Color(0xFF82B1FF)), // Azul Cobalto Real
        TavernSeatTheme("caballero", "Caballero", Color(0xFFFF1744), Color(0xFF6B0A1A), Color(0xFFFF8A9B)), // Rojo Carmesí
        TavernSeatTheme("driade", "Dríade", Color(0xFF00E676), Color(0xFF094D2A), Color(0xFF8AFFC1)), // Verde Esmeralda
        TavernSeatTheme("herrero", "Enano", Color(0xFFFFC400), Color(0xFF664400), Color(0xFFFFE57F)), // Oro Solar
        TavernSeatTheme("bruja", "Bruja", Color(0xFFE040FB), Color(0xFF4A0D5E), Color(0xFFF3A6FF)), // Magenta Eléctrico
        TavernSeatTheme("sombra", "Titán", Color(0xFFFF6D00), Color(0xFF5C2400), Color(0xFFFFB27A)), // Naranja Fuego
        TavernSeatTheme("glacial", "Maga", Color(0xFF00E5FF), Color(0xFF004854), Color(0xFF8DF4FF)), // Turquesa Vivo
        TavernSeatTheme("explorador", "Bardo", Color(0xFFFF80AB), Color(0xFF631736), Color(0xFFFFC1D6)) // Coral Rosado
    )

    fun forRelativeSeat(relIndex: Int): TavernSeatTheme = list[relIndex.floorMod(list.size)]
    private fun Int.floorMod(m: Int): Int = ((this % m) + m) % m
}

/**
 * Retrato en miniatura reutilizable del personaje y pedestal de color asignado a un asiento.
 * Usado en selectores de jugador y encabezados de búsqueda/robo para mantener coherencia visual.
 */
@Composable
fun TavernMiniAvatar(
    relSeatIndex: Int,
    size: Dp = 44.dp,
    highlighted: Boolean = false,
    characterId: String? = null,
    modifier: Modifier = Modifier
) {
    val ch = com.example.arcana.data.ArcanaCharacters.resolve(characterId, relSeatIndex)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(ch.deep.copy(alpha = 0.92f), Color(0xFF0E0913))
                )
            )
            .border(
                width = if (highlighted) 2.2.dp else 1.4.dp,
                color = if (highlighted) AntiqueGoldBright else ch.glow,
                shape = RoundedCornerShape(12.dp)
            )
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val pedY = h * 0.90f
                val pedRx = w * 0.38f
                val pedRy = h * 0.11f
                onDrawBehind {
                    drawOval(
                        color = ch.glow.copy(alpha = 0.42f),
                        topLeft = Offset(cx - pedRx, pedY - pedRy),
                        size = Size(pedRx * 2f, pedRy * 2f)
                    )
                    drawArcanaCharacter(ch, cx, pedY, h * 0.80f, idlePhase = 0.15f)
                }
            }
    )
}


/**
 * Distintivo diminuto en Canvas de doble hélice ADN / venas carmesíes para «Vínculo de Sangre»
 * (reemplaza completamente cualquier icono de corazón).
 */
@Composable
fun BloodBondDnaMiniIcon(
    tint: Color = ArcaneCrimson,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val amp = w * 0.30f
        val p1 = Path()
        val p2 = Path()
        val segs = 10
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val y = h * 0.08f + u * h * 0.84f
            val wave = sin(u * Math.PI * 2.1).toFloat() * amp
            if (i == 0) {
                p1.moveTo(cx + wave, y)
                p2.moveTo(cx - wave, y)
            } else {
                p1.lineTo(cx + wave, y)
                p2.lineTo(cx - wave, y)
            }
        }
        for (r in 1..3) {
            val u = r / 4f
            val y = h * 0.08f + u * h * 0.84f
            val wave = sin(u * Math.PI * 2.1).toFloat() * amp
            drawLine(
                color = Color(0xFFFFB0BD).copy(alpha = 0.85f),
                start = Offset(cx - wave, y),
                end = Offset(cx + wave, y),
                strokeWidth = (w * 0.10f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
        }
        drawPath(p1, tint, style = Stroke((w * 0.15f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
        drawPath(p2, Color(0xFFFF6B88), style = Stroke((w * 0.15f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
    }
}

/**
 * Superposición temática ligera directamente sobre el marco de cualquier placa de nombre
 * (oponentes y jugador inferior). Permite coexistencia limpia y automática de todos los efectos.
 */
fun DrawScope.drawNameplateEffectsOverlay(
    isFrozen: Boolean,
    hasDome: Boolean,
    hasBond: Boolean,
    hasChains: Boolean,
    hasEpidemia: Boolean,
    hasJinx: Boolean,
    hasBeggar: Boolean,
    pulse: Float = 0.85f
) {
    val w = size.width
    val h = size.height
    val corner = CornerRadius(9.dp.toPx(), 9.dp.toPx())

    // 1. Maldición del Mendigo: brillo cálido bronce-ámbar en el borde inferior
    if (hasBeggar) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Transparent, Color(0x55E5A93B)),
                startY = 0f,
                endY = h
            ),
            cornerRadius = corner
        )
        drawLine(
            color = ArcaneAmber.copy(alpha = 0.82f),
            start = Offset(w * 0.16f, h - 1.2f),
            end = Offset(w * 0.84f, h - 1.2f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }

    // 2. Epidemia: bruma ámbar-tierra orgánica bordeando el marco
    if (hasEpidemia) {
        drawRoundRect(
            color = Color(0x38C47A2B),
            cornerRadius = corner,
            style = Stroke(width = 4.6f)
        )
        val spore = Color(0xFFE5A44C).copy(alpha = 0.65f * pulse)
        drawCircle(spore, 2.2f, Offset(w * 0.14f, h * 0.14f))
        drawCircle(spore, 1.8f, Offset(w * 0.86f, h * 0.82f))
        drawCircle(spore, 2.0f, Offset(w * 0.90f, h * 0.22f))
    }

    // 3. Vínculo de Sangre: filamentos orgánicos de venas carmesíes abrazando los extremos
    if (hasBond) {
        val veinDark = Color(0xCC6E0A1E)
        val veinBright = Color(0xFFFF4D6D).copy(alpha = 0.82f * pulse)
        // Left twisting tendrils
        val lv1 = Path().apply {
            moveTo(-2f, h * 0.15f)
            quadraticTo(w * 0.11f, h * 0.36f, -1f, h * 0.56f)
            quadraticTo(w * 0.12f, h * 0.78f, w * 0.04f, h * 0.96f)
        }
        val rv1 = Path().apply {
            moveTo(w + 2f, h * 0.18f)
            quadraticTo(w * 0.89f, h * 0.38f, w + 1f, h * 0.58f)
            quadraticTo(w * 0.88f, h * 0.78f, w * 0.96f, h * 0.96f)
        }
        drawPath(lv1, veinDark, style = Stroke(3.6f, cap = StrokeCap.Round))
        drawPath(lv1, veinBright, style = Stroke(1.6f, cap = StrokeCap.Round))
        drawPath(rv1, veinDark, style = Stroke(3.6f, cap = StrokeCap.Round))
        drawPath(rv1, veinBright, style = Stroke(1.6f, cap = StrokeCap.Round))
        // Tiny cross-vein branch marks
        drawLine(veinBright, Offset(w * 0.02f, h * 0.32f), Offset(w * 0.10f, h * 0.22f), 1.3f, StrokeCap.Round)
        drawLine(veinBright, Offset(w * 0.98f, h * 0.70f), Offset(w * 0.90f, h * 0.82f), 1.3f, StrokeCap.Round)
    }

    // 4. Mala Fortuna: destellos violetas de tormenta eléctrica en las esquinas
    if (hasJinx) {
        val bolt = Color(0xFFD5A6FF).copy(alpha = 0.84f * pulse)
        val pTop = Path().apply {
            moveTo(w * 0.05f, 1.5f)
            lineTo(w * 0.14f, h * 0.26f)
            lineTo(w * 0.08f, h * 0.34f)
            lineTo(w * 0.19f, h * 0.52f)
        }
        val pBot = Path().apply {
            moveTo(w * 0.94f, h - 1.5f)
            lineTo(w * 0.86f, h * 0.72f)
            lineTo(w * 0.92f, h * 0.62f)
            lineTo(w * 0.82f, h * 0.44f)
        }
        drawPath(pTop, Color(0x889C5EC4), style = Stroke(3.6f, cap = StrokeCap.Round))
        drawPath(pTop, bolt, style = Stroke(1.4f, cap = StrokeCap.Round))
        drawPath(pBot, Color(0x889C5EC4), style = Stroke(3.6f, cap = StrokeCap.Round))
        drawPath(pBot, bolt, style = Stroke(1.4f, cap = StrokeCap.Round))
    }

    // 5. Cadenas Perpetuas: eslabones metálicos cruzando esquinas opuestas
    if (hasChains) {
        val ironDark = Color(0xFF423B36)
        val ironRim = Color(0xFFD6C8B4).copy(alpha = 0.90f)
        // Top-left iron link
        drawOval(ironDark, topLeft = Offset(-3f, -3f), size = Size(14f, 8f), style = Stroke(3.6f))
        drawOval(ironRim, topLeft = Offset(-3f, -3f), size = Size(14f, 8f), style = Stroke(1.4f))
        drawOval(ironDark, topLeft = Offset(5f, 2f), size = Size(13f, 7.5f), style = Stroke(3.4f))
        drawOval(ironRim, topLeft = Offset(5f, 2f), size = Size(13f, 7.5f), style = Stroke(1.3f))
        // Bottom-right iron link
        drawOval(ironDark, topLeft = Offset(w - 11f, h - 5f), size = Size(14f, 8f), style = Stroke(3.6f))
        drawOval(ironRim, topLeft = Offset(w - 11f, h - 5f), size = Size(14f, 8f), style = Stroke(1.4f))
        drawOval(ironDark, topLeft = Offset(w - 19f, h - 9.5f), size = Size(13f, 7.5f), style = Stroke(3.4f))
        drawOval(ironRim, topLeft = Offset(w - 19f, h - 9.5f), size = Size(13f, 7.5f), style = Stroke(1.3f))
    }

    // 6. Domo Impenetrable: reborde luminoso azul cristalino envolviendo la placa
    if (hasDome) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x5245D9FF), Color(0x160C486E), Color(0x2838BDF8))
            ),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0xFF7BE8FF).copy(alpha = 0.88f),
            cornerRadius = corner,
            style = Stroke(width = 2.0f)
        )
    }

    // 7. Bajo Cero: placa genuinamente congelada con escarcha, grietas y cristales de hielo
    if (isFrozen) {
        // Translucent frosted ice glaze over the frame
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x66D9F6FF),
                    Color(0x3664C9F2),
                    Color(0x55B8ECFF),
                    Color(0x2B2C8CC7)
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = corner
        )
        // Cold glowing border rim
        drawRoundRect(
            color = Color(0xFFBDF2FF).copy(alpha = 0.94f),
            cornerRadius = corner,
            style = Stroke(width = 2.4f)
        )
        // Irregular hairline ice cracks inside edges
        val crackCol = Color(0xE8F2FCFF)
        drawLine(crackCol, Offset(w * 0.14f, 0f), Offset(w * 0.22f, h * 0.30f), 1.2f, StrokeCap.Round)
        drawLine(crackCol, Offset(w * 0.22f, h * 0.30f), Offset(w * 0.18f, h * 0.56f), 0.9f, StrokeCap.Round)
        drawLine(crackCol, Offset(w * 0.84f, h), Offset(w * 0.77f, h * 0.66f), 1.2f, StrokeCap.Round)
        drawLine(crackCol, Offset(w * 0.77f, h * 0.66f), Offset(w * 0.86f, h * 0.44f), 0.9f, StrokeCap.Round)
        // Jagged frost / ice crystal shards protruding around the nameplate perimeter
        val iceFill = Color(0xFFE0F8FF)
        val iceShade = Color(0xFF7AD7FA)
        val topLeftShard = Path().apply {
            moveTo(w * 0.08f, 1f)
            lineTo(w * 0.13f, -6.5f)
            lineTo(w * 0.20f, 1f)
            close()
        }
        val topRightShard = Path().apply {
            moveTo(w * 0.74f, 1f)
            lineTo(w * 0.82f, -7.5f)
            lineTo(w * 0.89f, 1f)
            close()
        }
        val botLeftShard = Path().apply {
            moveTo(w * 0.16f, h - 1f)
            lineTo(w * 0.22f, h + 6.5f)
            lineTo(w * 0.28f, h - 1f)
            close()
        }
        val botRightShard = Path().apply {
            moveTo(w * 0.70f, h - 1f)
            lineTo(w * 0.78f, h + 5.5f)
            lineTo(w * 0.84f, h - 1f)
            close()
        }
        val leftSpike = Path().apply {
            moveTo(1f, h * 0.28f)
            lineTo(-6.5f, h * 0.45f)
            lineTo(1f, h * 0.64f)
            close()
        }
        val rightSpike = Path().apply {
            moveTo(w - 1f, h * 0.34f)
            lineTo(w + 6.5f, h * 0.50f)
            lineTo(w - 1f, h * 0.68f)
            close()
        }
        listOf(topLeftShard, topRightShard, botLeftShard, botRightShard, leftSpike, rightSpike).forEach { shard ->
            drawPath(shard, iceFill)
            drawPath(shard, iceShade, style = Stroke(1.0f))
        }
    }
}

/**
 * Cúpula mágica azul translúcida real que envuelve al personaje y desciende sobre su placa
 * mientras «Domo Impenetrable» esté activo.
 */
private fun DrawScope.drawMagicalBlueDome(orbitDeg: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val domeW = w * 1.12f
    val domeH = h * 1.08f
    val left = cx - domeW * 0.5f
    val top = h * 0.02f
    val breathe = 0.88f + 0.12f * sin(Math.toRadians(orbitDeg.toDouble())).toFloat()

    // Soft outer sapphire glow
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4545D9FF), Color(0x2038BDF8), Color.Transparent),
            center = Offset(cx, top + domeH * 0.50f),
            radius = domeW * 0.62f
        ),
        topLeft = Offset(left - 8f, top - 6f),
        size = Size(domeW + 16f, domeH + 12f)
    )

    // Translucent cupola shell
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x55B3F4FF).copy(alpha = 0.42f * breathe),
                Color(0x4229A8FF).copy(alpha = 0.34f * breathe),
                Color(0x58145FA8).copy(alpha = 0.38f * breathe)
            ),
            center = Offset(cx - domeW * 0.14f, top + domeH * 0.24f),
            radius = domeW * 0.68f
        ),
        startAngle = 178f,
        sweepAngle = 184f,
        useCenter = true,
        topLeft = Offset(left, top),
        size = Size(domeW, domeH)
    )

    // Lower soft translucent curtain embracing base down to nameplate
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0x2238BDF8), Color(0x360C5DA6)),
            startY = top + domeH * 0.48f,
            endY = h + 6f
        ),
        topLeft = Offset(left, top + domeH * 0.48f),
        size = Size(domeW, (h + 6f) - (top + domeH * 0.48f)),
        cornerRadius = CornerRadius(8f, 8f)
    )

    // Subtle energy meridian arc rotating gently around the dome
    val merFrac = sin(Math.toRadians(orbitDeg.toDouble())).toFloat()
    val merRx = domeW * (0.18f + 0.24f * kotlin.math.abs(merFrac))
    drawArc(
        color = Color(0xFF9DF2FF).copy(alpha = 0.30f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - merRx, top + 2f),
        size = Size(merRx * 2f, domeH - 4f),
        style = Stroke(width = 1.4f)
    )

    // Outer luminous cyan cupola rim
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFD9FAFF), Color(0xFF45D9FF), Color(0xFF38BDF8)),
            start = Offset(left, top),
            end = Offset(left + domeW, top + domeH * 0.6f)
        ),
        startAngle = 178f,
        sweepAngle = 184f,
        useCenter = false,
        topLeft = Offset(left, top),
        size = Size(domeW, domeH),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
    )

    // Curved specular glossy glass highlight on upper-left shoulder
    drawArc(
        color = Color.White.copy(alpha = 0.56f),
        startAngle = 204f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(left + domeW * 0.08f, top + domeH * 0.09f),
        size = Size(domeW * 0.84f, domeH * 0.82f),
        style = Stroke(width = 2.8f, cap = StrokeCap.Round)
    )
}

/**
 * Avatar estilizado 2.5D en pedestal iluminado + placa metálica con nombre,
 * indicador de cartas y efectos activos temáticos directamente en la placa.
 */
@Composable
fun TavernPlayerSeat(
    name: String,
    playerType: PlayerType,
    difficulty: BotDifficulty,
    cardCount: Int,
    relSeatIndex: Int,
    faceDirection: Float, // +1f mira a la derecha, -1f mira a la izquierda
    isBottomViewer: Boolean,
    isActive: Boolean,
    isOffline: Boolean,
    activeAuraPulseProvider: () -> Float,
    shieldOrbitProvider: () -> Float,
    hasDome: Boolean,
    isFrozen: Boolean,
    hasChains: Boolean,
    hasEpidemia: Boolean,
    hasBond: Boolean,
    hasJinx: Boolean,
    hasBeggar: Boolean,
    pendingSkipCount: Int = 0,
    isSelectableTarget: Boolean = false,
    isSelectedTarget: Boolean = false,
    isDimmedForSelection: Boolean = false,
    onSeatClick: (() -> Unit)? = null,
    onAvatarTap: (() -> Unit)? = null,
    characterId: String? = null,
    playerTrait: com.example.arcana.engine.PlayerTraitKind? = null,
    idlePhaseProvider: (() -> Float)? = null,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val ch = com.example.arcana.data.ArcanaCharacters.resolve(characterId, relSeatIndex)
    val seatTheme = TavernSeatTheme(ch.id, ch.defaultName, ch.glow, ch.deep, ch.rim)
    val statusBorder = when {
        isSelectedTarget -> Color(0xFF4BF29E)
        isSelectableTarget -> AntiqueGoldBright
        isOffline -> MutedAsh
        isActive -> Color(0xFFFFF8DC)
        isFrozen -> Color(0xFFBDF2FF)
        hasDome -> Color(0xFF7BE8FF)
        hasBond -> ArcaneCrimson
        hasChains -> Color(0xFFB5A996)
        hasEpidemia -> Color(0xFFC47A2B)
        hasJinx -> Color(0xFF9C5EC4)
        hasBeggar -> ArcaneAmber
        else -> seatTheme.glow.copy(alpha = 0.90f)
    }

    val avatarSize: Dp = if (compact) 46.dp else 62.dp
    val plaqueWidth: Dp = if (compact) 78.dp else 98.dp
    val clickModifier = if (isSelectableTarget && onSeatClick != null) {
        modifier.clickable(onClick = onSeatClick)
    } else {
        modifier
    }

    Column(
        modifier = clickModifier.graphicsLayer {
            alpha = if (isDimmedForSelection && !isSelectedTarget && !isSelectableTarget) 0.48f else 1f
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Miniature 3D Character on Glowing Elliptical Pedestal + Active Spotlight + Magical Blue Dome
        Box(
            modifier = Modifier
                .width(avatarSize * 1.18f)
                .height(avatarSize * 0.94f)
                .drawBehind {
                    // Strong active-turn spotlight so the active player pops immediately on the 3D table
                    if (isActive || isSelectableTarget || isSelectedTarget) {
                        val pulse = activeAuraPulseProvider()
                        val w = size.width
                        val h = size.height
                        val centerPt = Offset(w * 0.5f, h * 0.50f)
                        val primaryCol = when {
                            isSelectedTarget -> Color(0xFF4BF29E)
                            isSelectableTarget -> AntiqueGoldBright
                            else -> Color(0xFFFFF3C4)
                        }
                        val haloCol = when {
                            isSelectedTarget -> Color(0xFF28C778)
                            isSelectableTarget -> AntiqueGold
                            else -> Color(0xFF8DE9FF)
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primaryCol.copy(alpha = (if (isSelectedTarget) 0.48f else if (isActive) 0.42f else 0.34f) * pulse),
                                    haloCol.copy(alpha = (if (isActive) 0.32f else 0.24f) * pulse),
                                    Color.Transparent
                                ),
                                center = centerPt,
                                radius = w * 0.88f
                            ),
                            center = centerPt,
                            radius = w * 0.88f
                        )
                        if (isActive && !isSelectableTarget && !isSelectedTarget) {
                            drawOval(
                                color = Color(0xFFFFF3C4).copy(alpha = 0.78f * pulse),
                                topLeft = Offset(w * 0.02f, h * 0.62f),
                                size = Size(w * 0.96f, h * 0.36f),
                                style = Stroke(width = 3.2f)
                            )
                        }
                    }
                }
        ) {
            // Flipped character + pedestal
            val avatarClickMod = if (!isSelectableTarget && onAvatarTap != null) {
                Modifier.clickable(onClick = onAvatarTap)
            } else Modifier
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(avatarClickMod)
                    .graphicsLayer { scaleX = faceDirection }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val cx = w * 0.5f
                        val pedY = h * 0.80f
                        val pedRx = w * 0.44f
                        val pedRy = h * 0.16f
                        val skirtBrush = Brush.verticalGradient(listOf(seatTheme.deep, Color(0xFF0A060E)))
                        val topDiscBrush = Brush.radialGradient(
                            listOf(
                                if (isActive) Color(0xFFFFFBE6) else seatTheme.rim.copy(alpha = 0.9f),
                                if (isActive) Color(0xFFFFE58A) else seatTheme.glow,
                                seatTheme.deep
                            ),
                            center = Offset(cx, pedY),
                            radius = pedRx
                        )
                        onDrawBehind {
                            drawOval(Color(0xCC030205), Offset(cx - pedRx * 1.06f, pedY - pedRy * 0.4f + 4f), Size(pedRx * 2.12f, pedRy * 2.0f))
                            drawOval(skirtBrush, Offset(cx - pedRx, pedY - pedRy * 0.5f + 2f), Size(pedRx * 2f, pedRy * 1.75f))
                            drawOval(topDiscBrush, Offset(cx - pedRx, pedY - pedRy * 0.85f), Size(pedRx * 2f, pedRy * 1.7f))
                            drawOval(
                                if (isActive) Color(0xFFFFFDE6) else seatTheme.rim,
                                Offset(cx - pedRx, pedY - pedRy * 0.85f),
                                Size(pedRx * 2f, pedRy * 1.7f),
                                style = Stroke(if (isActive) 3.4f else 1.8f)
                            )

                            if (isBottomViewer && characterId.isNullOrBlank()) {
                                drawRearHeroMage(cx, pedY, h * 0.72f, seatTheme)
                            } else {
                                drawArcanaCharacter(
                                    character = ch,
                                    cx = cx,
                                    baseY = pedY,
                                    charH = h * 0.76f,
                                    idlePhase = idlePhaseProvider?.invoke() ?: 0f,
                                    faceDirection = 1f
                                )
                            }
                        }
                    }
            )

            // Unflipped real translucent blue protective cupola arching over the character
            if (hasDome) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawMagicalBlueDome(orbitDeg = shieldOrbitProvider())
                }
            }

            // Corner identity badge driven by real in-match behavior (never alters account profile)
            if (playerTrait != null) {
                PlayerTraitBadge(
                    trait = playerTrait,
                    size = if (compact) 16.dp else 19.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-2).dp, y = (-2).dp)
                )
            }

            // Selected checkmark badge when multi-selecting on 3D table
            if (isSelectedTarget) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1F9D5A))
                        .border(1.4.dp, Color(0xFFCFFFE5), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "$name seleccionado",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // Sculpted Metallic Name Plaque with bright active highlight + integrated thematic effect frame
        Box(
            modifier = Modifier
                .offset(y = (-4).dp)
                .width(plaqueWidth)
                .shadow(
                    elevation = if (isActive || isSelectedTarget) 10.dp else 4.dp,
                    shape = RoundedCornerShape(9.dp),
                    ambientColor = when {
                        isSelectedTarget -> Color(0xFF4BF29E)
                        isActive -> Color(0xFFFFF3C4)
                        isFrozen -> Color(0xFF8DE9FF)
                        hasDome -> Color(0xFF45D9FF)
                        else -> Color.Black
                    },
                    spotColor = when {
                        isSelectedTarget -> Color(0xFF4BF29E)
                        isActive -> Color(0xFFFFF3C4)
                        isFrozen -> Color(0xFF8DE9FF)
                        hasDome -> Color(0xFF45D9FF)
                        else -> seatTheme.glow
                    }
                )
                .clip(RoundedCornerShape(9.dp))
                .background(
                    Brush.verticalGradient(
                        when {
                            isSelectedTarget -> listOf(Color(0xF51A4A36), Color(0xF50B241A))
                            isActive -> listOf(Color(0xFA5B4728), Color(0xFA261B0D))
                            isFrozen -> listOf(Color(0xF21B425E), Color(0xF20D2336))
                            else -> listOf(Color(0xED1F1824), Color(0xED0E0A12))
                        }
                    )
                )
                .border(
                    width = if (isActive || isSelectedTarget || isSelectableTarget) 2.2.dp else 1.4.dp,
                    color = statusBorder,
                    shape = RoundedCornerShape(9.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = name,
                    color = if (isActive || isSelectedTarget) Color.White else ParchmentText,
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (cardCount <= 2) ArcaneCrimson else seatTheme.deep)
                            .border(0.7.dp, if (cardCount <= 2) Color(0xFFFFB0BD) else seatTheme.rim, RoundedCornerShape(4.dp))
                            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = "$cardCount",
                            color = Color.White,
                            fontSize = if (compact) 7.5.sp else 8.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = when {
                            isOffline -> "OFF"
                            playerType == PlayerType.BOT -> difficulty.label.take(3).uppercase()
                            else -> seatTheme.label.take(5).uppercase()
                        },
                        color = if (isOffline) ArcaneCrimson else seatTheme.rim.copy(alpha = 0.90f),
                        fontSize = if (compact) 6.5.sp else 7.2.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                if (isFrozen || hasBond || hasJinx || hasBeggar || hasChains || hasEpidemia || pendingSkipCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        // Domo Impenetrable is represented by the real blue cupola dome (NO plain shield icon!)
                        if (isFrozen) Icon(Icons.Rounded.AcUnit, contentDescription = "Congelado", tint = Color(0xFFD8F7FF), modifier = Modifier.size(9.dp))
                        if (hasChains) Icon(Icons.Rounded.Lock, contentDescription = "Encadenado", tint = Color(0xFFD6C8B4), modifier = Modifier.size(9.dp))
                        if (hasEpidemia) Icon(Icons.Rounded.Coronavirus, contentDescription = "Epidemia", tint = Color(0xFFE5A44C), modifier = Modifier.size(9.dp))
                        if (hasBond) BloodBondDnaMiniIcon(tint = ArcaneCrimson, size = 10.dp)
                        if (hasJinx) Icon(Icons.Rounded.Thunderstorm, contentDescription = "Mala Fortuna", tint = Color(0xFFD5A6FF), modifier = Modifier.size(9.dp))
                        if (hasBeggar) Icon(Icons.Rounded.VolunteerActivism, contentDescription = "Maldición del Mendigo", tint = ArcaneAmber, modifier = Modifier.size(9.dp))
                        if (pendingSkipCount > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xD96E1024))
                                    .border(0.7.dp, Color(0xFFFF7AA2), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = "Turnos perdidos acumulados", tint = Color(0xFFFF9AB8), modifier = Modifier.size(8.dp))
                                Text(
                                    text = "$pendingSkipCount",
                                    color = Color.White,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
            // Thematic effect frame drawn crisply around & over the nameplate edges
            if (isFrozen || hasDome || hasBond || hasChains || hasEpidemia || hasJinx || hasBeggar) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawNameplateEffectsOverlay(
                        isFrozen = isFrozen,
                        hasDome = hasDome,
                        hasBond = hasBond,
                        hasChains = hasChains,
                        hasEpidemia = hasEpidemia,
                        hasJinx = hasJinx,
                        hasBeggar = hasBeggar,
                        pulse = activeAuraPulseProvider()
                    )
                }
            }
        }
    }
}

/**
 * Busto de espaldas del Hechicero (jugador 0) en el borde inferior de la mesa,
 * con soporte para cúpula azul translúcida real e iluminación intensa de turno activo.
 */
@Composable
fun HeroRearMageBadge(
    isActive: Boolean,
    hasDome: Boolean = false,
    characterId: String? = null,
    idlePhaseProvider: (() -> Float)? = null,
    onAvatarTap: (() -> Unit)? = null,
    activeAuraPulseProvider: () -> Float,
    shieldOrbitProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier
) {
    val ch = com.example.arcana.data.ArcanaCharacters.resolve(characterId, 0)
    val seatTheme = TavernSeatTheme(ch.id, ch.defaultName, ch.glow, ch.deep, ch.rim)
    val clickMod = if (onAvatarTap != null) Modifier.clickable(onClick = onAvatarTap) else Modifier
    Box(
        modifier = modifier
            .size(width = 62.dp, height = 48.dp)
            .then(clickMod)
            .drawBehind {
                if (isActive) {
                    val pulse = activeAuraPulseProvider()
                    val cx = size.width * 0.5f
                    val h = size.height
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFF3C4).copy(alpha = 0.45f * pulse),
                                Color(0xFF8DE9FF).copy(alpha = 0.28f * pulse),
                                Color.Transparent
                            ),
                            center = Offset(cx, h * 0.56f),
                            radius = size.width * 0.62f
                        ),
                        center = Offset(cx, h * 0.56f),
                        radius = size.width * 0.62f
                    )
                }
            }
            .drawWithCache {
                val cx = size.width * 0.5f
                val h = size.height
                onDrawBehind {
                    if (characterId.isNullOrBlank()) {
                        drawRearHeroMage(cx, h * 0.96f, h * 0.90f, seatTheme)
                    } else {
                        drawArcanaCharacter(
                            character = ch,
                            cx = cx,
                            baseY = h * 0.96f,
                            charH = h * 0.90f,
                            idlePhase = idlePhaseProvider?.invoke() ?: 0f
                        )
                    }
                }
            }
    ) {
        if (hasDome) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawMagicalBlueDome(orbitDeg = shieldOrbitProvider())
            }
        }
    }
}

private fun Int.floorMod(m: Int): Int = ((this % m) + m) % m

// ── 8 DISTINCT 2.5D FANTASY CHARACTER DRAWINGS ──────────────────────────────

// 0. Hero Mage (Rear over-shoulder 3/4 view — bottom player anchor!)
private fun DrawScope.drawRearHeroMage(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Flowing dark cloak & shoulders
    val cloak = Path().apply {
        moveTo(cx - s * 0.44f, baseY)
        quadraticTo(cx - s * 0.36f, baseY - s * 0.50f, cx, baseY - s * 0.56f)
        quadraticTo(cx + s * 0.36f, baseY - s * 0.50f, cx + s * 0.44f, baseY)
        close()
    }
    drawPath(cloak, Brush.verticalGradient(listOf(Color(0xFF332645), Color(0xFF140D1E))))
    // Crimson collar mantle
    val collar = Path().apply {
        moveTo(cx - s * 0.28f, baseY - s * 0.44f)
        quadraticTo(cx, baseY - s * 0.30f, cx + s * 0.28f, baseY - s * 0.44f)
        lineTo(cx + s * 0.16f, baseY - s * 0.54f)
        lineTo(cx - s * 0.16f, baseY - s * 0.54f)
        close()
    }
    drawPath(collar, Color(0xFF7D192B))
    drawPath(collar, AntiqueGold.copy(alpha = 0.65f), style = Stroke(1.3f))
    // Spiky dark hair head seen from rear
    val hair = Path().apply {
        moveTo(cx - s * 0.22f, baseY - s * 0.62f)
        lineTo(cx - s * 0.28f, baseY - s * 0.78f)
        lineTo(cx - s * 0.12f, baseY - s * 0.76f)
        lineTo(cx - s * 0.08f, baseY - s * 0.94f)
        lineTo(cx + s * 0.04f, baseY - s * 0.80f)
        lineTo(cx + s * 0.18f, baseY - s * 0.92f)
        lineTo(cx + s * 0.18f, baseY - s * 0.74f)
        lineTo(cx + s * 0.28f, baseY - s * 0.70f)
        lineTo(cx + s * 0.20f, baseY - s * 0.58f)
        close()
    }
    drawPath(hair, Color(0xFF18111B))
    drawPath(hair, theme.rim.copy(alpha = 0.55f), style = Stroke(1.1f))
}

// 1. Star Witch (Pointed hat, purple robe, glowing arcane orb)
private fun DrawScope.drawWitch(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Robe skirt & cape
    val robe = Path().apply {
        moveTo(cx - s * 0.34f, baseY)
        quadraticTo(cx - s * 0.22f, baseY - s * 0.45f, cx, baseY - s * 0.52f)
        quadraticTo(cx + s * 0.22f, baseY - s * 0.45f, cx + s * 0.32f, baseY)
        close()
    }
    drawPath(robe, Brush.verticalGradient(listOf(Color(0xFF4B2173), Color(0xFF1D0B30))))
    // Face
    drawCircle(Color(0xFFF3D7C4), radius = s * 0.14f, center = Offset(cx, baseY - s * 0.58f))
    // Glowing eyes
    drawCircle(Color(0xFF2B1838), radius = s * 0.025f, center = Offset(cx - s * 0.04f, baseY - s * 0.58f))
    drawCircle(Color(0xFF2B1838), radius = s * 0.025f, center = Offset(cx + s * 0.06f, baseY - s * 0.58f))
    // Pointed wide-brim witch hat
    drawOval(
        color = Color(0xFF24103B),
        topLeft = Offset(cx - s * 0.36f, baseY - s * 0.72f),
        size = Size(s * 0.72f, s * 0.14f)
    )
    val cone = Path().apply {
        moveTo(cx - s * 0.20f, baseY - s * 0.68f)
        lineTo(cx - s * 0.08f, baseY - s * 1.06f)
        lineTo(cx + s * 0.22f, baseY - s * 0.68f)
        close()
    }
    drawPath(cone, Color(0xFF2D144A))
    drawPath(cone, AntiqueGold.copy(alpha = 0.65f), style = Stroke(1.3f))
    // Glowing violet spell orb
    val orb = Offset(cx + s * 0.30f, baseY - s * 0.38f)
    drawCircle(theme.glow.copy(alpha = 0.45f), radius = s * 0.14f, center = orb)
    drawCircle(Color(0xFFEBD4FF), radius = s * 0.06f, center = orb)
}

// 2. Emerald Dryad (Antlers crown, green mantle, glowing nature staff)
private fun DrawScope.drawDryad(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Leafy staff on right
    drawLine(Color(0xFF6B4423), Offset(cx + s * 0.30f, baseY), Offset(cx + s * 0.26f, baseY - s * 0.80f), 4f, StrokeCap.Round)
    drawCircle(theme.glow.copy(alpha = 0.55f), s * 0.11f, Offset(cx + s * 0.26f, baseY - s * 0.82f))
    drawCircle(Color(0xFFD5FFE0), s * 0.05f, Offset(cx + s * 0.26f, baseY - s * 0.82f))
    // Emerald dress
    val dress = Path().apply {
        moveTo(cx - s * 0.30f, baseY)
        quadraticTo(cx - s * 0.20f, baseY - s * 0.45f, cx, baseY - s * 0.54f)
        quadraticTo(cx + s * 0.20f, baseY - s * 0.45f, cx + s * 0.28f, baseY)
        close()
    }
    drawPath(dress, Brush.verticalGradient(listOf(Color(0xFF268B46), Color(0xFF0E3D1E))))
    // Blonde hair & face
    drawCircle(Color(0xFFD9C077), radius = s * 0.18f, center = Offset(cx, baseY - s * 0.62f))
    drawCircle(Color(0xFFF6DDC8), radius = s * 0.13f, center = Offset(cx + s * 0.02f, baseY - s * 0.60f))
    // Antlers crown
    val antlerCol = Color(0xFF9E723C)
    drawLine(antlerCol, Offset(cx - s * 0.09f, baseY - s * 0.72f), Offset(cx - s * 0.26f, baseY - s * 0.96f), 3.2f, StrokeCap.Round)
    drawLine(antlerCol, Offset(cx - s * 0.17f, baseY - s * 0.84f), Offset(cx - s * 0.08f, baseY - s * 0.98f), 2.5f, StrokeCap.Round)
    drawLine(antlerCol, Offset(cx + s * 0.09f, baseY - s * 0.72f), Offset(cx + s * 0.26f, baseY - s * 0.96f), 3.2f, StrokeCap.Round)
    drawLine(antlerCol, Offset(cx + s * 0.17f, baseY - s * 0.84f), Offset(cx + s * 0.08f, baseY - s * 0.98f), 2.5f, StrokeCap.Round)
}

// 3. Crimson Knight (Steel helm, red plume, crimson cape, greatsword)
private fun DrawScope.drawCrimsonKnight(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Flowing crimson cape
    val cape = Path().apply {
        moveTo(cx - s * 0.16f, baseY - s * 0.56f)
        quadraticTo(cx - s * 0.48f, baseY - s * 0.34f, cx - s * 0.42f, baseY - s * 0.06f)
        lineTo(cx + s * 0.18f, baseY - s * 0.06f)
        close()
    }
    drawPath(cape, Color(0xFF9C1628))
    // Gleaming sword held right
    drawLine(Color(0xFFDCE6F2), Offset(cx + s * 0.30f, baseY - s * 0.22f), Offset(cx + s * 0.34f, baseY - s * 0.88f), 4.5f, StrokeCap.Round)
    drawLine(AntiqueGoldBright, Offset(cx + s * 0.20f, baseY - s * 0.28f), Offset(cx + s * 0.42f, baseY - s * 0.28f), 3.5f, StrokeCap.Round)
    // Armored torso
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFB8C4D4), Color(0xFF6B1422))),
        topLeft = Offset(cx - s * 0.22f, baseY - s * 0.50f),
        size = Size(s * 0.44f, s * 0.44f),
        cornerRadius = CornerRadius(s * 0.10f, s * 0.10f)
    )
    // Helm & plume
    drawCircle(Color(0xFFCFD9E6), radius = s * 0.18f, center = Offset(cx, baseY - s * 0.68f))
    drawRect(Color(0xFF16131A), topLeft = Offset(cx - s * 0.04f, baseY - s * 0.72f), size = Size(s * 0.20f, s * 0.06f))
    val plume = Path().apply {
        moveTo(cx, baseY - s * 0.84f)
        quadraticTo(cx - s * 0.28f, baseY - s * 1.06f, cx - s * 0.30f, baseY - s * 0.78f)
        quadraticTo(cx - s * 0.12f, baseY - s * 0.88f, cx, baseY - s * 0.84f)
        close()
    }
    drawPath(plume, theme.glow)
}

// 4. Shadow Rogue (Deep cowl, glowing violet eyes, dark blade & purple flame)
private fun DrawScope.drawShadowRogue(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    val cloak = Path().apply {
        moveTo(cx - s * 0.34f, baseY)
        quadraticTo(cx - s * 0.30f, baseY - s * 0.56f, cx, baseY - s * 0.90f)
        quadraticTo(cx + s * 0.30f, baseY - s * 0.56f, cx + s * 0.34f, baseY)
        close()
    }
    drawPath(cloak, Brush.verticalGradient(listOf(Color(0xFF28173F), Color(0xFF0E071A))))
    drawPath(cloak, AntiqueGold.copy(alpha = 0.5f), style = Stroke(1.3f))
    // Shadow void inside hood
    drawOval(
        color = Color(0xFF06020A),
        topLeft = Offset(cx - s * 0.14f, baseY - s * 0.76f),
        size = Size(s * 0.28f, s * 0.28f)
    )
    // Glowing violet eyes
    drawCircle(theme.rim, radius = s * 0.032f, center = Offset(cx - s * 0.055f, baseY - s * 0.62f))
    drawCircle(theme.rim, radius = s * 0.032f, center = Offset(cx + s * 0.055f, baseY - s * 0.62f))
    // Twin violet flame in hand
    drawFlameTongue(Offset(cx - s * 0.32f, baseY - s * 0.28f), s * 0.18f, s * 0.28f, theme.glow)
    drawFlameTongue(Offset(cx - s * 0.32f, baseY - s * 0.28f), s * 0.09f, s * 0.16f, Color(0xFFF3E2FF))
    // Curved dagger
    drawLine(Color(0xFFB5A9D6), Offset(cx + s * 0.24f, baseY - s * 0.30f), Offset(cx + s * 0.42f, baseY - s * 0.50f), 3.2f, StrokeCap.Round)
}

// 5. Forest Ranger (Green hood, quiver, curved wooden bow)
private fun DrawScope.drawForestRanger(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Tunic & cape
    val tunic = Path().apply {
        moveTo(cx - s * 0.28f, baseY)
        quadraticTo(cx - s * 0.20f, baseY - s * 0.46f, cx, baseY - s * 0.54f)
        quadraticTo(cx + s * 0.20f, baseY - s * 0.46f, cx + s * 0.26f, baseY)
        close()
    }
    drawPath(tunic, Brush.verticalGradient(listOf(Color(0xFF1F7A38), Color(0xFF0E391B))))
    // Face & hood
    drawCircle(Color(0xFFF1D4BA), radius = s * 0.13f, center = Offset(cx + s * 0.02f, baseY - s * 0.60f))
    val hood = Path().apply {
        moveTo(cx - s * 0.20f, baseY - s * 0.52f)
        quadraticTo(cx - s * 0.24f, baseY - s * 0.88f, cx + s * 0.14f, baseY - s * 0.78f)
        quadraticTo(cx - s * 0.02f, baseY - s * 0.72f, cx - s * 0.04f, baseY - s * 0.52f)
        close()
    }
    drawPath(hood, Color(0xFF1B6930))
    // Curved bow
    drawArc(
        color = Color(0xFFB57B3A),
        startAngle = -65f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(cx + s * 0.08f, baseY - s * 0.72f),
        size = Size(s * 0.34f, s * 0.52f),
        style = Stroke(width = 3.6f, cap = StrokeCap.Round)
    )
    drawLine(Color(0xFFE9E2D2), Offset(cx + s * 0.28f, baseY - s * 0.70f), Offset(cx + s * 0.28f, baseY - s * 0.22f), 1.4f)
    drawCircle(theme.glow, radius = s * 0.055f, center = Offset(cx + s * 0.38f, baseY - s * 0.46f))
}

// 6. Frost High Elf Mage (Silver hair, cerulean robes, floating frost spheres)
private fun DrawScope.drawFrostMage(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    val robe = Path().apply {
        moveTo(cx - s * 0.30f, baseY)
        quadraticTo(cx - s * 0.18f, baseY - s * 0.46f, cx, baseY - s * 0.54f)
        quadraticTo(cx + s * 0.18f, baseY - s * 0.46f, cx + s * 0.30f, baseY)
        close()
    }
    drawPath(robe, Brush.verticalGradient(listOf(Color(0xFF1D74C4), Color(0xFF0A2E5C))))
    // Silver hair flowing past shoulders
    val hair = Path().apply {
        moveTo(cx - s * 0.22f, baseY - s * 0.42f)
        quadraticTo(cx - s * 0.24f, baseY - s * 0.86f, cx, baseY - s * 0.88f)
        quadraticTo(cx + s * 0.24f, baseY - s * 0.86f, cx + s * 0.22f, baseY - s * 0.42f)
        close()
    }
    drawPath(hair, Color(0xFFE6EFFC))
    drawCircle(Color(0xFFF6E3D7), radius = s * 0.125f, center = Offset(cx, baseY - s * 0.63f))
    // Twin glowing frost orbs
    listOf(Offset(cx - s * 0.32f, baseY - s * 0.42f), Offset(cx + s * 0.32f, baseY - s * 0.52f)).forEach { pt ->
        drawCircle(theme.glow.copy(alpha = 0.5f), radius = s * 0.11f, center = pt)
        drawCircle(Color(0xFFEAFBFF), radius = s * 0.055f, center = pt)
    }
}

// 7. Dwarf Runesmith (Braided copper beard, brass goggles, warhammer)
private fun DrawScope.drawDwarfSmith(cx: Float, baseY: Float, s: Float, theme: TavernSeatTheme) {
    // Stocky armored torso
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF7D5324), Color(0xFF3E240E))),
        topLeft = Offset(cx - s * 0.28f, baseY - s * 0.48f),
        size = Size(s * 0.56f, s * 0.46f),
        cornerRadius = CornerRadius(s * 0.12f, s * 0.12f)
    )
    // Heavy warhammer over shoulder
    drawLine(Color(0xFF6B4226), Offset(cx - s * 0.36f, baseY - s * 0.18f), Offset(cx - s * 0.18f, baseY - s * 0.84f), 4f, StrokeCap.Round)
    drawRoundRect(
        color = Color(0xFFB3C0CE),
        topLeft = Offset(cx - s * 0.34f, baseY - s * 0.96f),
        size = Size(s * 0.28f, s * 0.16f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Face & thick braided copper beard
    drawCircle(Color(0xFFECBF9E), radius = s * 0.15f, center = Offset(cx + s * 0.02f, baseY - s * 0.58f))
    val beard = Path().apply {
        moveTo(cx - s * 0.14f, baseY - s * 0.54f)
        quadraticTo(cx + s * 0.04f, baseY - s * 0.22f, cx + s * 0.20f, baseY - s * 0.54f)
        close()
    }
    drawPath(beard, Color(0xFFB55D22))
    // Leather cap & brass goggles
    drawOval(
        color = Color(0xFF5A371A),
        topLeft = Offset(cx - s * 0.16f, baseY - s * 0.78f),
        size = Size(s * 0.34f, s * 0.18f)
    )
    drawCircle(theme.glow, radius = s * 0.06f, center = Offset(cx - s * 0.03f, baseY - s * 0.67f))
    drawCircle(theme.glow, radius = s * 0.06f, center = Offset(cx + s * 0.10f, baseY - s * 0.67f))
    drawCircle(Color(0xFF3E2610), radius = s * 0.06f, center = Offset(cx - s * 0.03f, baseY - s * 0.67f), style = Stroke(1.6f))
    drawCircle(Color(0xFF3E2610), radius = s * 0.06f, center = Offset(cx + s * 0.10f, baseY - s * 0.67f), style = Stroke(1.6f))
}

/**
 * Abanico físico semicircular de cartas boca abajo frente a cada participante rival.
 * Usa la misma curva radial que la mano del jugador inferior: la parte inferior apunta al dueño
 * y el borde superior curvo se abre hacia el centro de la mesa.
 */
@Composable
fun OpponentCardFan(
    cardCount: Int,
    lockedCount: Int,
    angleTowardCenterDeg: Float,
    cardW: Dp,
    cardH: Dp,
    modifier: Modifier = Modifier
) {
    if (cardCount <= 0) return
    val visibleCount = cardCount.coerceAtMost(9)
    val extra = (cardCount - visibleCount).coerceAtLeast(0)
    val spec = remember(visibleCount, cardW) {
        val approxWidth = (cardW.value * (1.8f + visibleCount * 0.44f)).coerceAtLeast(cardW.value * 2.4f)
        val base = computeArcCardPlacements(
            cardCount = visibleCount,
            availableWidthDp = approxWidth,
            isWideScreen = cardW >= 22.dp,
            isOpponent = true
        )
        // Respect caller's dynamic cardW/cardH scaled for 2–8 players
        val scale = if (base.cardWidthDp > 0f) cardW.value / base.cardWidthDp else 1f
        base.copy(
            cardWidthDp = cardW.value,
            cardHeightDp = cardH.value,
            containerWidthDp = (base.containerWidthDp * scale).coerceAtLeast(cardW.value + 8f),
            containerHeightDp = (base.containerHeightDp * scale).coerceAtLeast(cardH.value + 8f),
            placements = base.placements.map { p ->
                p.copy(offsetXDp = p.offsetXDp * scale, offsetYDp = p.offsetYDp * scale)
            }
        )
    }

    Box(
        modifier = modifier
            .width(spec.containerWidthDp.dp)
            .height(spec.containerHeightDp.dp)
            .graphicsLayer { rotationZ = angleTowardCenterDeg },
        contentAlignment = Alignment.TopCenter
    ) {
        val startLockedFrom = (visibleCount - lockedCount.coerceAtMost(visibleCount)).coerceAtLeast(0)
        for (i in 0 until visibleCount) {
            val placement = spec.placements.getOrNull(i) ?: continue
            val isLocked = i >= startLockedFrom && lockedCount > 0
            if (isLocked) {
                ArcanaLockedCardBack(
                    remainingTurns = 1,
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset(x = placement.offsetXDp.dp, y = placement.offsetYDp.dp + 3.dp)
                        .graphicsLayer { rotationZ = placement.rotationDeg }
                )
            } else {
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset(x = placement.offsetXDp.dp, y = placement.offsetYDp.dp + 3.dp)
                        .graphicsLayer { rotationZ = placement.rotationDeg }
                )
            }
        }
        if (extra > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xE6140C1C))
                    .border(1.dp, AntiqueGoldBright, RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "+$extra",
                    color = AntiqueGoldBright,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
