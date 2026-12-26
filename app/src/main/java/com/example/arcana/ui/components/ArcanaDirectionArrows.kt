package com.example.arcana.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.arcana.data.TurnDirection
import com.example.ui.theme.AntiqueGoldBright
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pequeñas líneas curvas semitransparentes que orbitan suavemente alrededor del mazo y descarte:
 * - Compactas y discretas (no cubren cartas ni avatares).
 * - Toman dinámicamente el color activo en juego.
 * - Giran de forma continua hacia la dirección real del turno y se invierten con fluidez sin saltos.
 */
@Composable
fun ArcanaDirectionArrowsOverlay(
    center: Offset,
    pileCardW: Dp,
    pileCardH: Dp,
    pileGap: Dp,
    direction: TurnDirection,
    activeColor: Color = AntiqueGoldBright,
    dirPulseProvider: () -> Float,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val currentDirection by rememberUpdatedState(direction)
    val smoothColor by animateColorAsState(
        targetValue = activeColor,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "direction_arrow_color"
    )

    var previousDirection by remember { mutableStateOf(direction) }
    val flipAnim = remember { Animatable(0f) }
    val orbitDegState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(direction) {
        if (direction != previousDirection) {
            previousDirection = direction
            if (!reducedMotion) {
                flipAnim.snapTo(1f)
                flipAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val dirSign = if (currentDirection == TurnDirection.CLOCKWISE) 1f else -1f
                    val speedBoost = 1f + flipAnim.value * 0.65f
                    val next = (orbitDegState.floatValue + dtSec * 48f * speedBoost * dirSign) % 360f
                    orbitDegState.floatValue = if (next < 0f) next + 360f else next
                }
                lastNanos = frameNanos
            }
        }
    }

    val rxPx = with(density) { (pileCardW + pileGap / 2f + 13.dp).toPx() }
    val ryPx = with(density) { (pileCardH / 2f + 15.dp).toPx() }
    val strokePx = with(density) { 2.4.dp.toPx() }
    val headPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val pulse = dirPulseProvider()
        val flip = flipAnim.value
        val orbitDeg = orbitDegState.floatValue
        val cw = direction == TurnDirection.CLOCKWISE

        val topLeft = Offset(center.x - rxPx, center.y - ryPx)
        val arcSize = Size(rxPx * 2f, ryPx * 2f)

        val baseAngles = listOf(0f, 120f, 240f)
        val fullSweep = 34f
        val leadSweep = 16f

        val baseAlpha = (0.40f + 0.12f * pulse + flip * 0.24f).coerceIn(0f, 0.85f)
        val tailAlpha = (baseAlpha * 0.42f).coerceIn(0f, 0.55f)
        val glowAlpha = (0.11f + 0.05f * pulse + flip * 0.14f).coerceIn(0f, 0.35f)
        val shadowAlpha = (0.26f + flip * 0.10f).coerceIn(0f, 0.42f)

        baseAngles.forEach { baseStart ->
            val startDeg = (baseStart + orbitDeg) % 360f
            val leadStartDeg = if (cw) startDeg + (fullSweep - leadSweep) else startDeg
            val tipDeg = if (cw) startDeg + fullSweep else startDeg

            // Subtle dark grounding shadow
            drawArc(
                color = Color(0xFF050206).copy(alpha = shadowAlpha),
                startAngle = startDeg,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = Offset(topLeft.x, topLeft.y + 2f),
                size = arcSize,
                style = Stroke(width = strokePx + 1.4f, cap = StrokeCap.Round)
            )

            // Soft low-opacity colored halo
            drawArc(
                color = smoothColor.copy(alpha = glowAlpha),
                startAngle = startDeg,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 2.2f, cap = StrokeCap.Round)
            )

            // Trailing semi-transparent arc segment
            drawArc(
                color = smoothColor.copy(alpha = tailAlpha),
                startAngle = startDeg,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Brighter leading segment pointing toward direction of travel
            drawArc(
                color = smoothColor.copy(alpha = baseAlpha),
                startAngle = leadStartDeg,
                sweepAngle = leadSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 1.08f, cap = StrokeCap.Round)
            )

            // Small clean arrowhead aligned tangentially to the ellipse
            drawCompactDirectionHead(
                center = center,
                rx = rxPx,
                ry = ryPx,
                tipDeg = tipDeg,
                cw = cw,
                strokePx = strokePx,
                color = smoothColor,
                alpha = (baseAlpha + 0.12f).coerceIn(0f, 0.90f),
                headPath = headPath
            )
        }
    }
}

private fun DrawScope.drawCompactDirectionHead(
    center: Offset,
    rx: Float,
    ry: Float,
    tipDeg: Float,
    cw: Boolean,
    strokePx: Float,
    color: Color,
    alpha: Float,
    headPath: Path
) {
    val rad = Math.toRadians(tipDeg.toDouble())
    val tip = Offset(
        x = center.x + rx * cos(rad).toFloat(),
        y = center.y + ry * sin(rad).toFloat()
    )
    val dirSign = if (cw) 1f else -1f
    val tx = -rx * sin(rad).toFloat() * dirSign
    val ty = ry * cos(rad).toFloat() * dirSign
    val tLen = hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(1f)
    val ux = tx / tLen
    val uy = ty / tLen
    val nx = -uy
    val ny = ux

    val headLen = strokePx * 3.1f
    val wingW = strokePx * 1.85f

    val tipOut = Offset(tip.x + ux * (headLen * 0.45f), tip.y + uy * (headLen * 0.45f))
    val backLeft = Offset(tip.x - ux * (headLen * 0.55f) + nx * wingW, tip.y - uy * (headLen * 0.55f) + ny * wingW)
    val backRight = Offset(tip.x - ux * (headLen * 0.55f) - nx * wingW, tip.y - uy * (headLen * 0.55f) - ny * wingW)
    val notch = Offset(tip.x - ux * (headLen * 0.22f), tip.y - uy * (headLen * 0.22f))

    headPath.reset()
    headPath.moveTo(tipOut.x, tipOut.y)
    headPath.lineTo(backLeft.x, backLeft.y)
    headPath.lineTo(notch.x, notch.y)
    headPath.lineTo(backRight.x, backRight.y)
    headPath.close()

    drawPath(headPath, color.copy(alpha = alpha))
}
