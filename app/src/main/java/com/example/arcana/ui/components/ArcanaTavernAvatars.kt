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
        TavernSeatTheme("arcano", "Hechicero", Color(0xFF3E9BFF), Color(0xFF0E3470), Color(0xFF8CC8FF)),
        TavernSeatTheme("bruja", "Bruja", Color(0xFFA855F7), Color(0xFF3B1266), Color(0xFFDAB4FF)),
        TavernSeatTheme("driade", "Dríade", Color(0xFF37D66E), Color(0xFF0E4F27), Color(0xFF94F7B8)),
        TavernSeatTheme("caballero", "Caballero", Color(0xFFEF3B52), Color(0xFF6B101D), Color(0xFFFF9AA8)),
        TavernSeatTheme("sombra", "Sombra", Color(0xFF9E4BFF), Color(0xFF2B0E5C), Color(0xFFD1A6FF)),
        TavernSeatTheme("explorador", "Explorador", Color(0xFF2BC964), Color(0xFF0B4622), Color(0xFF8DF0B2)),
        TavernSeatTheme("glacial", "Maga", Color(0xFF38BDF8), Color(0xFF0C486E), Color(0xFF9BE3FF)),
        TavernSeatTheme("herrero", "Enano", Color(0xFFF5B72B), Color(0xFF6B3E07), Color(0xFFFFDF8A))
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
    modifier: Modifier = Modifier
) {
    val seatTheme = TavernSeatThemes.forRelativeSeat(relSeatIndex)
    val mod = ((relSeatIndex % 8) + 8) % 8
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(seatTheme.deep.copy(alpha = 0.92f), Color(0xFF0E0913))
                )
            )
            .border(
                width = if (highlighted) 2.2.dp else 1.4.dp,
                color = if (highlighted) AntiqueGoldBright else seatTheme.glow,
                shape = RoundedCornerShape(12.dp)
            )
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val pedY = h * 0.88f
                val pedRx = w * 0.38f
                val pedRy = h * 0.11f
                onDrawBehind {
                    drawOval(
                        color = seatTheme.glow.copy(alpha = 0.45f),
                        topLeft = Offset(cx - pedRx, pedY - pedRy),
                        size = Size(pedRx * 2f, pedRy * 2f)
                    )
                    val charH = h * 0.78f
                    when (mod) {
                        0 -> drawRearHeroMage(cx, pedY, charH, seatTheme)
                        1 -> drawWitch(cx, pedY, charH, seatTheme)
                        2 -> drawDryad(cx, pedY, charH, seatTheme)
                        3 -> drawCrimsonKnight(cx, pedY, charH, seatTheme)
                        4 -> drawShadowRogue(cx, pedY, charH, seatTheme)
                        5 -> drawForestRanger(cx, pedY, charH, seatTheme)
                        6 -> drawFrostMage(cx, pedY, charH, seatTheme)
                        else -> drawDwarfSmith(cx, pedY, charH, seatTheme)
                    }
                }
            }
    )
}


/**
 * Avatar estilizado 2.5D en pedestal iluminado + placa metálica con nombre,
 * indicador de cartas y efectos activos. Se orienta hacia el centro de la mesa.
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
    onSeatClick: (() -> Unit)? = null,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val seatTheme = TavernSeatThemes.forRelativeSeat(relSeatIndex)
    val statusBorder = when {
        isSelectableTarget -> AntiqueGoldBright
        isOffline -> MutedAsh
        isActive -> Color.White
        hasDome -> ArcaneShield
        isFrozen -> ArcaneFrost
        hasChains -> Color(0xFFB5A996)
        hasEpidemia -> Color(0xFFC47A2B)
        hasBond -> ArcaneCrimson
        hasJinx -> Color(0xFF9C5EC4)
        hasBeggar -> ArcaneAmber
        else -> seatTheme.glow.copy(alpha = 0.90f)
    }

    val avatarSize: Dp = if (compact) 46.dp else 62.dp
    val plaqueWidth: Dp = if (compact) 74.dp else 94.dp
    val clickModifier = if (isSelectableTarget && onSeatClick != null) {
        modifier.clickable(onClick = onSeatClick)
    } else {
        modifier
    }

    Column(
        modifier = clickModifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Miniature 3D Character on Glowing Elliptical Pedestal (static parts cached, aura/dome drawn without recomposition)
        Box(
            modifier = Modifier
                .width(avatarSize * 1.18f)
                .height(avatarSize * 0.92f)
                .graphicsLayer { scaleX = faceDirection }
                .drawBehind {
                    if (isActive || isSelectableTarget) {
                        val pulse = activeAuraPulseProvider()
                        val w = size.width
                        val h = size.height
                        val innerColor = if (isSelectableTarget) AntiqueGoldBright else Color.White
                        drawCircle(
                            color = innerColor.copy(alpha = (if (isSelectableTarget) 0.34f else 0.22f) * pulse),
                            center = Offset(w * 0.5f, h * 0.52f),
                            radius = w * 0.52f
                        )
                        drawCircle(
                            color = (if (isSelectableTarget) AntiqueGoldBright else seatTheme.glow).copy(alpha = 0.28f * pulse),
                            center = Offset(w * 0.5f, h * 0.52f),
                            radius = w * 0.64f
                        )
                    }
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val pedY = h * 0.80f
                    val pedRx = w * 0.44f
                    val pedRy = h * 0.16f
                    val skirtBrush = Brush.verticalGradient(listOf(seatTheme.deep, Color(0xFF0A060E)))
                    val topDiscBrush = Brush.radialGradient(
                        listOf(seatTheme.rim.copy(alpha = 0.9f), seatTheme.glow, seatTheme.deep),
                        center = Offset(cx, pedY),
                        radius = pedRx
                    )
                    onDrawBehind {
                        drawOval(Color(0xCC030205), Offset(cx - pedRx * 1.06f, pedY - pedRy * 0.4f + 4f), Size(pedRx * 2.12f, pedRy * 2.0f))
                        drawOval(skirtBrush, Offset(cx - pedRx, pedY - pedRy * 0.5f + 2f), Size(pedRx * 2f, pedRy * 1.75f))
                        drawOval(topDiscBrush, Offset(cx - pedRx, pedY - pedRy * 0.85f), Size(pedRx * 2f, pedRy * 1.7f))
                        drawOval(if (isActive) Color.White else seatTheme.rim, Offset(cx - pedRx, pedY - pedRy * 0.85f), Size(pedRx * 2f, pedRy * 1.7f), style = Stroke(if (isActive) 2.8f else 1.8f))

                        if (isBottomViewer) {
                            drawRearHeroMage(cx, pedY, h * 0.72f, seatTheme)
                        } else {
                            when (relSeatIndex.floorMod(8)) {
                                0 -> drawRearHeroMage(cx, pedY, h * 0.72f, seatTheme)
                                1 -> drawWitch(cx, pedY, h * 0.76f, seatTheme)
                                2 -> drawDryad(cx, pedY, h * 0.74f, seatTheme)
                                3 -> drawCrimsonKnight(cx, pedY, h * 0.76f, seatTheme)
                                4 -> drawShadowRogue(cx, pedY, h * 0.74f, seatTheme)
                                5 -> drawForestRanger(cx, pedY, h * 0.74f, seatTheme)
                                6 -> drawFrostMage(cx, pedY, h * 0.74f, seatTheme)
                                else -> drawDwarfSmith(cx, pedY, h * 0.70f, seatTheme)
                            }
                        }
                    }
                }
                .drawBehind {
                    if (hasDome) {
                        val h = size.height
                        val cx = size.width * 0.5f
                        val r = h * 0.44f
                        val rad = Math.toRadians(shieldOrbitProvider().toDouble())
                        drawCircle(ArcaneShield.copy(alpha = 0.42f), radius = r, center = Offset(cx, h * 0.50f), style = Stroke(2.4f))
                        drawCircle(AntiqueGoldBright, radius = 4f, center = Offset(cx + r * cos(rad).toFloat(), h * 0.50f + r * sin(rad).toFloat()))
                    }
                }
        )

        // Sculpted Metallic Name Plaque with static shadow (avoids GPU shadow-map thrashing!)
        Box(
            modifier = Modifier
                .offset(y = (-4).dp)
                .width(plaqueWidth)
                .shadow(
                    elevation = if (isActive) 8.dp else 4.dp,
                    shape = RoundedCornerShape(9.dp),
                    ambientColor = if (isActive) Color.White else Color.Black,
                    spotColor = if (isActive) Color.White else seatTheme.glow
                )
                .clip(RoundedCornerShape(9.dp))
                .background(
                    Brush.verticalGradient(
                        if (isActive) listOf(Color(0xF53B2F22), Color(0xF51A130D))
                        else listOf(Color(0xED1F1824), Color(0xED0E0A12))
                    )
                )
                .border(
                    width = if (isActive) 2.dp else 1.4.dp,
                    color = statusBorder,
                    shape = RoundedCornerShape(9.dp)
                )
                .padding(horizontal = 4.dp, vertical = 2.5.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = name,
                    color = if (isActive) Color.White else ParchmentText,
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
                        color = if (isOffline) ArcaneCrimson else seatTheme.rim.copy(alpha = 0.88f),
                        fontSize = if (compact) 6.5.sp else 7.2.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                if (hasDome || isFrozen || hasBond || hasJinx || hasBeggar || hasChains || hasEpidemia || pendingSkipCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        if (hasDome) Icon(Icons.Rounded.Shield, null, tint = ArcaneShield, modifier = Modifier.size(9.dp))
                        if (isFrozen) Icon(Icons.Rounded.AcUnit, null, tint = ArcaneFrost, modifier = Modifier.size(9.dp))
                        if (hasChains) Icon(Icons.Rounded.Lock, null, tint = Color(0xFFB5A996), modifier = Modifier.size(9.dp))
                        if (hasEpidemia) Icon(Icons.Rounded.Coronavirus, null, tint = Color(0xFFC47A2B), modifier = Modifier.size(9.dp))
                        if (hasBond) Icon(Icons.Rounded.Favorite, null, tint = ArcaneCrimson, modifier = Modifier.size(9.dp))
                        if (hasJinx) Icon(Icons.Rounded.Thunderstorm, null, tint = Color(0xFF9C5EC4), modifier = Modifier.size(9.dp))
                        if (hasBeggar) Icon(Icons.Rounded.VolunteerActivism, null, tint = ArcaneAmber, modifier = Modifier.size(9.dp))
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
        }
    }
}

/**
 * Pequeño busto de espaldas del Hechicero (jugador 0) en el borde inferior de la mesa.
 */
@Composable
fun HeroRearMageBadge(
    isActive: Boolean,
    activeAuraPulseProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val seatTheme = TavernSeatThemes.forRelativeSeat(0)
    Box(
        modifier = modifier
            .size(width = 58.dp, height = 42.dp)
            .drawBehind {
                if (isActive) {
                    val pulse = activeAuraPulseProvider()
                    val cx = size.width * 0.5f
                    val h = size.height
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f * pulse),
                        center = Offset(cx, h * 0.56f),
                        radius = size.width * 0.48f
                    )
                }
            }
            .drawWithCache {
                val cx = size.width * 0.5f
                val h = size.height
                onDrawBehind {
                    drawRearHeroMage(cx, h * 0.96f, h * 0.92f, seatTheme)
                }
            }
    )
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
 * Abanico físico de cartas boca abajo frente al personaje rival sobre la mesa.
 * Respeta la privacidad de sus manos y refleja la cantidad real de cartas.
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
    val fanSpreadDeg = when {
        visibleCount <= 1 -> 0f
        visibleCount <= 3 -> 11f
        visibleCount <= 6 -> 8.5f
        else -> 6.5f
    }
    val stepX = when {
        visibleCount <= 1 -> 0f
        visibleCount <= 4 -> cardW.value * 0.50f
        visibleCount <= 7 -> cardW.value * 0.36f
        else -> cardW.value * 0.27f
    }
    val totalSpanW = ((visibleCount - 1) * stepX + cardW.value).dp

    Box(
        modifier = modifier
            .width(totalSpanW + 10.dp)
            .height(cardH + 12.dp)
            .graphicsLayer { rotationZ = angleTowardCenterDeg },
        contentAlignment = Alignment.Center
    ) {
        val mid = (visibleCount - 1) / 2f
        val startLockedFrom = (visibleCount - lockedCount.coerceAtMost(visibleCount)).coerceAtLeast(0)
        for (i in 0 until visibleCount) {
            val delta = i - mid
            val xOff = (delta * stepX).dp
            val yOff = (delta * delta * 0.9f).dp
            val rot = delta * fanSpreadDeg
            val isLocked = i >= startLockedFrom && lockedCount > 0
            if (isLocked) {
                ArcanaLockedCardBack(
                    remainingTurns = 1,
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset(x = xOff, y = yOff)
                        .graphicsLayer { rotationZ = rot }
                )
            } else {
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset(x = xOff, y = yOff)
                        .graphicsLayer { rotationZ = rot }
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
