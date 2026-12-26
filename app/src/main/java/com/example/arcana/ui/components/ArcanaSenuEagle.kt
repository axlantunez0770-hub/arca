package com.example.arcana.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ilustración artesanal y estilizada de Senu (águila rapaz de fantasía oscura)
 * renderizada 100% mediante trazados vectoriales dinámicos en Canvas (sin PNG/JPG pegado).
 * - Plumaje multicapa en bronce oscuro, obsidiana y filos dorados acordes al arte de ARCANA.
 * - Alas articuladas con plumas primarias, secundarias y coberteras con desfase aerodinámico.
 * - Cola en abanico que se despliega al frenar y descender sobre la mano rival.
 * - Cabeza perfilada de ave rapaz, pico ganchudo curvo y ojo ámbar con destello mágico discreto.
 * - Garras curvas doradas-oscuras listas para sujetar las cartas boca abajo.
 * - Cero asignaciones de Path por frame (búferes pre-alocados con remember).
 */
@Composable
fun SenuEagleSprite(
    flapPhase: Float,
    wingSpread: Float = 1f,
    flapAmplitude: Float = 1f,
    alpha: Float = 1f,
    eyeGlow: Float = 0.65f,
    flipHorizontal: Boolean = false,
    talonsClosed: Float = 0f,
    modifier: Modifier = Modifier
) {
    val paths = remember { SenuEaglePaths() }

    Canvas(modifier = modifier) {
        if (alpha <= 0.01f) return@Canvas
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val cx = w * 0.50f
        val cy = h * 0.52f

        val flap = sin(flapPhase.toDouble()).toFloat() * flapAmplitude
        val outerLag = sin((flapPhase - 0.58f).toDouble()).toFloat() * flapAmplitude
        val safeSpread = wingSpread.coerceIn(0.82f, 1.18f)
        val bobY = -flap * s * 0.024f

        withTransform({
            if (flipHorizontal) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, cy))
            }
            translate(left = cx, top = cy + bobY)
        }) {
            // Subtle warm moonlight aura integrating Senu into ARCANA's dark fantasy atmosphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFD99A2E).copy(alpha = 0.16f * alpha),
                        Color(0xFF4F2B10).copy(alpha = 0.08f * alpha),
                        Color.Transparent
                    ),
                    center = Offset(0f, -s * 0.02f),
                    radius = s * 0.46f
                ),
                radius = s * 0.46f,
                center = Offset(0f, -s * 0.02f)
            )

            // 1. Back/far wing (slightly darker for 3D depth separation)
            drawArticulatedWing(
                paths = paths,
                s = s,
                side = -1f,
                flap = flap * 0.94f,
                outerLag = outerLag * 0.96f,
                spread = safeSpread,
                alpha = alpha,
                isFarWing = true
            )

            // 2. Banded tail fan flaring smoothly when braking/descending
            drawTailFan(
                paths = paths,
                s = s,
                spread = safeSpread,
                flap = flap,
                alpha = alpha
            )

            // 3. Sculpted dark-bronze raptor torso & layered breast plumage
            drawTorsoAndLegs(
                paths = paths,
                s = s,
                alpha = alpha,
                talonsClosed = talonsClosed.coerceIn(0f, 1f)
            )

            // 4. Front/near wing with gold-rimmed layered feathers sweeping dynamically
            drawArticulatedWing(
                paths = paths,
                s = s,
                side = 1f,
                flap = flap,
                outerLag = outerLag,
                spread = safeSpread,
                alpha = alpha,
                isFarWing = false
            )

            // 5. Raptor head, fierce brow crest, curved hooked beak & discreet amber eye glint
            drawHeadAndBeak(
                paths = paths,
                s = s,
                flap = flap,
                eyeGlow = eyeGlow.coerceIn(0f, 1f),
                alpha = alpha
            )

            // 6. Faint golden wind arcs trailing wingtips during powerful downstrokes
            if (flapAmplitude > 0.25f && abs(flap) > 0.40f) {
                val windA = ((abs(flap) - 0.40f) / 0.60f * 0.28f * alpha).coerceIn(0f, 0.30f)
                val tipX = s * 0.44f * safeSpread
                val tipY = -s * 0.14f + flap * s * 0.20f
                drawLine(
                    color = Color(0xFFF6D98E).copy(alpha = windA),
                    start = Offset(tipX, tipY),
                    end = Offset(tipX * 0.88f, tipY + s * 0.11f),
                    strokeWidth = (s * 0.012f).coerceAtLeast(1.4f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFF6D98E).copy(alpha = windA * 0.82f),
                    start = Offset(-tipX * 0.94f, tipY - s * 0.02f),
                    end = Offset(-tipX * 0.82f, tipY + s * 0.09f),
                    strokeWidth = (s * 0.011f).coerceAtLeast(1.2f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private class SenuEaglePaths {
    val wingBase = Path()
    val wingCovert = Path()
    val feather = Path()
    val tail = Path()
    val torso = Path()
    val crest = Path()
    val beakUpper = Path()
    val beakLower = Path()
    val talon = Path()
}

private fun DrawScope.drawArticulatedWing(
    paths: SenuEaglePaths,
    s: Float,
    side: Float,
    flap: Float,
    outerLag: Float,
    spread: Float,
    alpha: Float,
    isFarWing: Boolean
) {
    val shoulderX = side * s * 0.065f
    val shoulderY = -s * 0.045f
    val sweepDir = side
    val elbowX = shoulderX + sweepDir * s * (0.19f * spread)
    val elbowY = shoulderY - s * (0.095f - flap * 0.11f)
    val tipX = shoulderX + sweepDir * s * (0.45f * spread - abs(flap) * 0.04f)
    val tipY = shoulderY - s * (0.19f - (flap * 0.48f + outerLag * 0.52f) * 0.24f)

    val darkEdge = if (isFarWing) Color(0xFF1A110C) else Color(0xFF21140D)
    val midBronze = if (isFarWing) Color(0xFF3E2617) else Color(0xFF5A3720)
    val warmUmber = if (isFarWing) Color(0xFF5C381F) else Color(0xFF835229)
    val goldRim = if (isFarWing) Color(0xFFC2903C) else Color(0xFFF1C666)

    // Individual primary wingtip feathers fanning gracefully (outermost longest)
    val primaryCount = 7
    for (i in 0 until primaryCount) {
        val f = i.toFloat() / (primaryCount - 1)
        val anchorX = elbowX + (tipX - elbowX) * (0.42f + f * 0.58f)
        val anchorY = elbowY + (tipY - elbowY) * (0.42f + f * 0.58f)
        val fLen = s * (0.135f + (1f - abs(f - 0.62f)) * 0.065f)
        val angle = (if (sweepDir > 0f) -0.18f else 0.18f) * (1f - f) +
            sweepDir * (0.35f + (1f - f) * 0.58f) + flap * sweepDir * 0.12f
        val endX = anchorX + sin(angle.toDouble()).toFloat() * fLen * 0.90f
        val endY = anchorY + cos(angle.toDouble()).toFloat() * fLen * (0.76f + 0.16f * (1f - f))
        val perpX = -cos(angle.toDouble()).toFloat() * s * 0.022f
        val perpY = sin(angle.toDouble()).toFloat() * s * 0.022f

        paths.feather.reset()
        paths.feather.moveTo(anchorX, anchorY)
        paths.feather.quadraticTo(
            (anchorX + endX) * 0.5f + perpX * 1.4f,
            (anchorY + endY) * 0.5f + perpY * 1.4f,
            endX,
            endY
        )
        paths.feather.quadraticTo(
            (anchorX + endX) * 0.5f - perpX,
            (anchorY + endY) * 0.5f - perpY,
            anchorX,
            anchorY + s * 0.022f
        )
        paths.feather.close()

        drawPath(
            path = paths.feather,
            color = if (i % 2 == 0) darkEdge.copy(alpha = alpha) else midBronze.copy(alpha = alpha)
        )
        drawPath(
            path = paths.feather,
            color = goldRim.copy(alpha = (0.38f + f * 0.25f) * alpha),
            style = Stroke(width = (s * 0.006f).coerceAtLeast(0.8f), join = StrokeJoin.Round)
        )
    }

    // Main sculpted upper wing membrane & secondary feathers
    paths.wingBase.reset()
    paths.wingBase.moveTo(shoulderX, shoulderY)
    paths.wingBase.quadraticTo(
        (shoulderX + elbowX) * 0.5f,
        shoulderY - s * 0.12f + flap * s * 0.06f,
        elbowX,
        elbowY
    )
    paths.wingBase.quadraticTo(
        (elbowX + tipX) * 0.5f,
        (elbowY + tipY) * 0.5f - s * 0.03f,
        tipX,
        tipY
    )
    paths.wingBase.quadraticTo(
        elbowX + sweepDir * s * 0.08f,
        elbowY + s * 0.16f + outerLag * s * 0.05f,
        shoulderX + sweepDir * s * 0.16f,
        shoulderY + s * 0.145f + flap * s * 0.02f
    )
    paths.wingBase.quadraticTo(
        shoulderX + sweepDir * s * 0.06f,
        shoulderY + s * 0.12f,
        shoulderX,
        shoulderY + s * 0.06f
    )
    paths.wingBase.close()

    drawPath(
        path = paths.wingBase,
        brush = Brush.linearGradient(
            colors = listOf(warmUmber.copy(alpha = alpha), midBronze.copy(alpha = alpha), darkEdge.copy(alpha = alpha)),
            start = Offset(shoulderX, elbowY - s * 0.06f),
            end = Offset(tipX, shoulderY + s * 0.16f)
        )
    )

    // Layered covert plumage band giving real painterly volume across the upper wing
    paths.wingCovert.reset()
    paths.wingCovert.moveTo(shoulderX, shoulderY + s * 0.006f)
    paths.wingCovert.quadraticTo(
        (shoulderX + elbowX) * 0.5f,
        shoulderY - s * 0.085f + flap * s * 0.055f,
        elbowX,
        elbowY + s * 0.015f
    )
    paths.wingCovert.quadraticTo(
        elbowX - sweepDir * s * 0.04f,
        elbowY + s * 0.085f,
        shoulderX + sweepDir * s * 0.03f,
        shoulderY + s * 0.068f
    )
    paths.wingCovert.close()
    drawPath(
        path = paths.wingCovert,
        color = warmUmber.copy(alpha = 0.85f * alpha)
    )

    // Subtle sunlit gold rim tracing the leading edge of the wing
    paths.wingCovert.reset()
    paths.wingCovert.moveTo(shoulderX, shoulderY)
    paths.wingCovert.quadraticTo(
        (shoulderX + elbowX) * 0.5f,
        shoulderY - s * 0.12f + flap * s * 0.06f,
        elbowX,
        elbowY
    )
    paths.wingCovert.quadraticTo(
        (elbowX + tipX) * 0.5f,
        (elbowY + tipY) * 0.5f - s * 0.03f,
        tipX,
        tipY
    )
    drawPath(
        path = paths.wingCovert,
        color = goldRim.copy(alpha = 0.82f * alpha),
        style = Stroke(width = (s * 0.014f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawTailFan(
    paths: SenuEaglePaths,
    s: Float,
    spread: Float,
    flap: Float,
    alpha: Float
) {
    val fan = (0.72f + (spread - 0.82f) * 0.9f).coerceIn(0.72f, 1.15f)
    val baseY = s * 0.08f
    val tipY = s * 0.255f
    val tailHalfW = s * 0.115f * fan

    // Outer dark banded tail feathers
    val count = 5
    for (i in 0 until count) {
        val u = (i.toFloat() / (count - 1)) * 2f - 1f // -1..1
        val tx = u * tailHalfW
        val ty = tipY - abs(u) * s * 0.035f + flap * s * 0.018f
        paths.tail.reset()
        paths.tail.moveTo(u * s * 0.025f, baseY)
        paths.tail.quadraticTo(tx * 0.65f, (baseY + ty) * 0.5f, tx, ty)
        paths.tail.lineTo(tx - s * 0.024f * (if (u >= 0f) 1f else -1f), ty - s * 0.012f)
        paths.tail.quadraticTo(u * s * 0.01f, (baseY + ty) * 0.5f, -s * 0.008f, baseY)
        paths.tail.close()

        drawPath(
            path = paths.tail,
            color = (if (i % 2 == 0) Color(0xFF281810) else Color(0xFF422818)).copy(alpha = alpha)
        )
        drawPath(
            path = paths.tail,
            color = Color(0xFFE7BA5C).copy(alpha = 0.42f * alpha),
            style = Stroke(width = (s * 0.006f).coerceAtLeast(0.8f))
        )
    }
    // Pale ivory-gold band near tail tips (classic golden eagle signature)
    drawLine(
        color = Color(0xFFE7D0A0).copy(alpha = 0.34f * alpha),
        start = Offset(-tailHalfW * 0.72f, tipY - s * 0.055f),
        end = Offset(tailHalfW * 0.72f, tipY - s * 0.055f),
        strokeWidth = (s * 0.015f).coerceAtLeast(1.5f),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawTorsoAndLegs(
    paths: SenuEaglePaths,
    s: Float,
    alpha: Float,
    talonsClosed: Float
) {
    // Sleek armored chest & abdomen profile
    paths.torso.reset()
    paths.torso.moveTo(-s * 0.015f, -s * 0.14f)
    paths.torso.cubicTo(
        s * 0.105f, -s * 0.12f,
        s * 0.115f, s * 0.04f,
        s * 0.032f, s * 0.135f
    )
    paths.torso.quadraticTo(0f, s * 0.165f, -s * 0.038f, s * 0.13f)
    paths.torso.cubicTo(
        -s * 0.112f, s * 0.035f,
        -s * 0.095f, -s * 0.11f,
        -s * 0.015f, -s * 0.14f
    )
    paths.torso.close()

    drawPath(
        path = paths.torso,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF936031).copy(alpha = alpha),
                Color(0xFF4F2E19).copy(alpha = alpha),
                Color(0xFF1E120C).copy(alpha = alpha)
            ),
            center = Offset(s * 0.01f, -s * 0.04f),
            radius = s * 0.22f
        )
    )
    drawPath(
        path = paths.torso,
        color = Color(0xFFDDA94A).copy(alpha = 0.50f * alpha),
        style = Stroke(width = (s * 0.010f).coerceAtLeast(1.2f))
    )

    // Subtle breast feather chevron highlights for crisp hand-drawn texture
    for (row in 0..2) {
        val ry = -s * 0.045f + row * s * 0.048f
        val rw = s * (0.044f - row * 0.008f)
        drawLine(
            color = Color(0xFFE7BC6A).copy(alpha = 0.26f * alpha),
            start = Offset(-rw, ry),
            end = Offset(0f, ry + s * 0.018f),
            strokeWidth = (s * 0.008f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFE7BC6A).copy(alpha = 0.26f * alpha),
            start = Offset(0f, ry + s * 0.018f),
            end = Offset(rw, ry),
            strokeWidth = (s * 0.008f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }

    // Feathered thighs & articulated curved talons closing cleanly around face-down cards
    val curl = talonsClosed * s * 0.022f
    listOf(-1f, 1f).forEach { side ->
        val hipX = side * s * 0.046f
        val hipY = s * 0.095f
        val ankleX = side * s * 0.060f
        val ankleY = s * 0.165f
        // Feathered leg sleeve
        drawLine(
            color = Color(0xFF4C2E1B).copy(alpha = alpha),
            start = Offset(hipX, hipY),
            end = Offset(ankleX, ankleY),
            strokeWidth = (s * 0.042f).coerceAtLeast(4f),
            cap = StrokeCap.Round
        )
        // Golden tarsus & three curved grasping claws
        for (c in -1..1) {
            val spreadX = c * s * 0.022f + side * s * 0.008f
            paths.talon.reset()
            paths.talon.moveTo(ankleX, ankleY)
            paths.talon.quadraticTo(
                ankleX + spreadX * 1.15f,
                ankleY + s * 0.038f,
                ankleX + spreadX * (1f - talonsClosed * 0.45f) - side * curl * 0.35f,
                ankleY + s * 0.068f - curl * 0.25f
            )
            drawPath(
                path = paths.talon,
                color = Color(0xFFF0BE52).copy(alpha = alpha),
                style = Stroke(width = (s * 0.015f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            )
            // Dark raptor claw tip
            drawCircle(
                color = Color(0xFF170F0A).copy(alpha = alpha),
                radius = (s * 0.010f).coerceAtLeast(1.2f),
                center = Offset(
                    ankleX + spreadX * (1f - talonsClosed * 0.45f) - side * curl * 0.35f,
                    ankleY + s * 0.068f - curl * 0.25f
                )
            )
        }
    }
}

private fun DrawScope.drawHeadAndBeak(
    paths: SenuEaglePaths,
    s: Float,
    flap: Float,
    eyeGlow: Float,
    alpha: Float
) {
    val hx = -s * 0.020f
    val hy = -s * 0.145f - flap * s * 0.012f

    // Sculpted raptor head & golden nape crest
    paths.crest.reset()
    paths.crest.moveTo(hx - s * 0.055f, hy + s * 0.045f)
    paths.crest.quadraticTo(hx - s * 0.072f, hy - s * 0.035f, hx + s * 0.008f, hy - s * 0.056f)
    paths.crest.quadraticTo(hx + s * 0.072f, hy - s * 0.046f, hx + s * 0.088f, hy - s * 0.008f)
    paths.crest.quadraticTo(hx + s * 0.068f, hy + s * 0.046f, hx + s * 0.015f, hy + s * 0.055f)
    paths.crest.close()

    drawPath(
        path = paths.crest,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFC59340).copy(alpha = alpha), Color(0xFF5D3A1F).copy(alpha = alpha), Color(0xFF28170E).copy(alpha = alpha)),
            start = Offset(hx - s * 0.05f, hy - s * 0.05f),
            end = Offset(hx + s * 0.07f, hy + s * 0.05f)
        )
    )
    drawPath(
        path = paths.crest,
        color = Color(0xFFF3CB72).copy(alpha = 0.72f * alpha),
        style = Stroke(width = (s * 0.009f).coerceAtLeast(1.1f), join = StrokeJoin.Round)
    )

    // Hooked dark-ivory golden beak facing forward-right
    paths.beakUpper.reset()
    paths.beakUpper.moveTo(hx + s * 0.065f, hy - s * 0.018f)
    paths.beakUpper.quadraticTo(hx + s * 0.145f, hy - s * 0.022f, hx + s * 0.155f, hy + s * 0.032f)
    paths.beakUpper.quadraticTo(hx + s * 0.125f, hy + s * 0.012f, hx + s * 0.062f, hy + s * 0.014f)
    paths.beakUpper.close()
    drawPath(
        path = paths.beakUpper,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFD86A).copy(alpha = alpha), Color(0xFFD69A28).copy(alpha = alpha), Color(0xFF3E2914).copy(alpha = alpha)),
            start = Offset(hx + s * 0.07f, hy - s * 0.01f),
            end = Offset(hx + s * 0.15f, hy + s * 0.03f)
        )
    )
    paths.beakLower.reset()
    paths.beakLower.moveTo(hx + s * 0.062f, hy + s * 0.014f)
    paths.beakLower.lineTo(hx + s * 0.118f, hy + s * 0.018f)
    paths.beakLower.lineTo(hx + s * 0.064f, hy + s * 0.030f)
    paths.beakLower.close()
    drawPath(paths.beakLower, Color(0xFF6B4818).copy(alpha = alpha))

    // Fierce feathered raptor brow ridge
    drawLine(
        color = Color(0xFFF3C666).copy(alpha = 0.85f * alpha),
        start = Offset(hx + s * 0.008f, hy - s * 0.024f),
        end = Offset(hx + s * 0.064f, hy - s * 0.010f),
        strokeWidth = (s * 0.012f).coerceAtLeast(1.4f),
        cap = StrokeCap.Round
    )

    // Discreet glowing amber eagle eye (NOT a floating human eye!)
    val eyeCenter = Offset(hx + s * 0.042f, hy - s * 0.005f)
    val eyeR = (s * 0.018f).coerceAtLeast(2.2f)
    if (eyeGlow > 0.02f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFEFA0).copy(alpha = 0.72f * eyeGlow * alpha),
                    Color(0xFFF0A21A).copy(alpha = 0.30f * eyeGlow * alpha),
                    Color.Transparent
                ),
                center = eyeCenter,
                radius = eyeR * 2.5f
            ),
            radius = eyeR * 2.5f,
            center = eyeCenter
        )
    }
    drawCircle(Color(0xFF1A0F05).copy(alpha = alpha), radius = eyeR * 1.15f, center = eyeCenter)
    drawCircle(Color(0xFFFFC845).copy(alpha = alpha), radius = eyeR * 0.85f, center = eyeCenter)
    drawCircle(Color(0xFF0A0602).copy(alpha = alpha), radius = eyeR * 0.42f, center = eyeCenter)
    drawCircle(Color.White.copy(alpha = 0.90f * alpha), radius = eyeR * 0.22f, center = Offset(eyeCenter.x - eyeR * 0.22f, eyeCenter.y - eyeR * 0.22f))
}

/** Smooth cubic Hermite ease-in-out used across Senu's flight choreography. */
internal fun senuSmoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Computes quadratic Bezier position without allocating temporary arrays. */
internal fun senuQuadBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
}

/** Subtle vertical wingbeat cadence helper synced to phase progress. */
internal fun senuWingArc(t: Float, lift: Float): Float = sin(t * PI).toFloat() * lift
