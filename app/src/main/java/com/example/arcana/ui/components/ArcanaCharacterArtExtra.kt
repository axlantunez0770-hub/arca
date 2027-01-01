package com.example.arcana.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.arcana.data.ArcanaCharacter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Arte procedural dedicado para las 7 nuevas entidades (índices 21..27) del Códice de ARCANA,
 * cada una con silueta radicalmente distinta (incluyendo seres no humanoides).
 */
internal fun DrawScope.drawExtraArcanaCharacter(
    renderIndex: Int,
    cx: Float,
    baseY: Float,
    h: Float,
    ch: ArcanaCharacter,
    idlePhase: Float,
    sway: Float,
    pulse: Float
) {
    if (h <= 0f) return
    when (renderIndex) {
        21 -> drawBoneSovereign(cx, baseY, h, ch, sway, pulse)
        22 -> drawSoulLanternPhantom(cx, baseY, h, ch, idlePhase, sway, pulse)
        23 -> drawAstrolabeSeraph(cx, baseY, h, ch, idlePhase, pulse)
        24 -> drawCrystalNavigator(cx, baseY, h, ch, idlePhase, pulse)
        25 -> drawCoralHydra(cx, baseY, h, ch, idlePhase, sway, pulse)
        26 -> drawSyntheticCore(cx, baseY, h, ch, idlePhase, pulse)
        else -> drawArachnoPulse(cx, baseY, h, ch, sway, pulse)
    }
}

// 21. Malakor — Soberano del Osario (silueta de manto-costillar flotante, corona ósea y núcleo ardiente)
private fun DrawScope.drawBoneSovereign(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Tattered volcanic mantle
    val mantle = Path().apply {
        moveTo(cx - h * 0.25f, baseY - h * 0.06f)
        lineTo(cx - h * 0.19f, baseY - h * 0.56f)
        lineTo(cx + h * 0.19f, baseY - h * 0.56f)
        lineTo(cx + h * 0.25f, baseY - h * 0.06f)
        lineTo(cx + h * 0.08f, baseY - h * 0.14f)
        lineTo(cx, baseY - h * 0.03f)
        lineTo(cx - h * 0.08f, baseY - h * 0.14f)
        close()
    }
    drawPath(mantle, Brush.verticalGradient(listOf(ch.deep, Color(0xFF140307))))
    drawPath(mantle, ch.glow.copy(alpha = 0.65f), style = Stroke(h * 0.016f))

    // Molten core behind bone ribs
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFD06E), ch.glow, Color.Transparent),
            center = Offset(cx, baseY - h * 0.42f),
            radius = h * 0.18f
        ),
        radius = h * (0.15f + 0.02f * pulse),
        center = Offset(cx, baseY - h * 0.42f)
    )
    // Symmetrical ivory ribs
    for (i in 0..2) {
        val y = baseY - h * (0.49f - i * 0.075f)
        val span = h * (0.14f - i * 0.018f)
        drawArc(
            color = Color(0xFFEBE2D0),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - span, y - h * 0.04f),
            size = Size(span * 2f, h * 0.09f),
            style = Stroke(h * 0.022f, cap = StrokeCap.Round)
        )
    }

    // Skull head + jagged obsidian-bone crown
    drawOval(Color(0xFFEAE1CF), Offset(cx - h * 0.095f, baseY - h * 0.77f), Size(h * 0.19f, h * 0.21f))
    drawCircle(Color(0xFF1E050A), h * 0.028f, Offset(cx - h * 0.038f, baseY - h * 0.68f))
    drawCircle(Color(0xFF1E050A), h * 0.028f, Offset(cx + h * 0.038f, baseY - h * 0.68f))
    drawCircle(ch.glow, h * (0.014f + 0.006f * pulse), Offset(cx - h * 0.038f, baseY - h * 0.68f))
    drawCircle(ch.glow, h * (0.014f + 0.006f * pulse), Offset(cx + h * 0.038f, baseY - h * 0.68f))

    val crown = Path().apply {
        moveTo(cx - h * 0.12f, baseY - h * 0.74f)
        lineTo(cx - h * 0.18f, baseY - h * 0.90f)
        lineTo(cx - h * 0.07f, baseY - h * 0.80f)
        lineTo(cx, baseY - h * 0.96f + sway * h * 0.01f)
        lineTo(cx + h * 0.07f, baseY - h * 0.80f)
        lineTo(cx + h * 0.18f, baseY - h * 0.90f)
        lineTo(cx + h * 0.12f, baseY - h * 0.74f)
        close()
    }
    drawPath(crown, Brush.verticalGradient(listOf(ch.rim, ch.glow, ch.deep)))
}

// 22. Sable — Farol de las Ánimas (linterna espectral NO humanoide con colas de niebla y dos ojos)
private fun DrawScope.drawSoulLanternPhantom(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, sway: Float, pulse: Float) {
    // Trailing spectral wisps descending toward base
    for (i in -1..1) {
        val wisp = Path().apply {
            val sx = cx + i * h * 0.08f
            moveTo(sx, baseY - h * 0.34f)
            cubicTo(
                sx + sway * h * 0.09f, baseY - h * 0.22f,
                sx - sway * h * 0.08f, baseY - h * 0.12f,
                sx + i * h * 0.05f, baseY - h * 0.05f
            )
        }
        drawPath(wisp, ch.glow.copy(alpha = 0.42f - kotlin.math.abs(i) * 0.1f), style = Stroke(h * 0.045f, cap = StrokeCap.Round))
    }

    // Iron hanging bail ring at top
    drawArc(
        color = Color(0xFF9FB4CC),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - h * 0.11f, baseY - h * 0.92f),
        size = Size(h * 0.22f, h * 0.16f),
        style = Stroke(h * 0.022f, cap = StrokeCap.Round)
    )
    // Lantern roof hood
    val roof = Path().apply {
        moveTo(cx - h * 0.20f, baseY - h * 0.74f)
        lineTo(cx, baseY - h * 0.87f)
        lineTo(cx + h * 0.20f, baseY - h * 0.74f)
        close()
    }
    drawPath(roof, Color(0xFF1D2C44))
    drawPath(roof, ch.rim.copy(alpha = 0.85f), style = Stroke(h * 0.016f))

    // Glowing glass housing
    drawRoundRect(
        brush = Brush.radialGradient(
            listOf(Color(0xFFE6FAFF), ch.glow, ch.deep),
            center = Offset(cx, baseY - h * 0.54f),
            radius = h * 0.22f
        ),
        topLeft = Offset(cx - h * 0.15f, baseY - h * 0.73f),
        size = Size(h * 0.30f, h * 0.38f),
        cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
    )
    // Cage bars
    for (bx in listOf(-0.15f, -0.05f, 0.05f, 0.15f)) {
        drawLine(Color(0xFF121C2E), Offset(cx + h * bx, baseY - h * 0.73f), Offset(cx + h * bx, baseY - h * 0.35f), h * 0.016f)
    }
    drawRoundRect(
        color = Color(0xFF1B2840),
        topLeft = Offset(cx - h * 0.18f, baseY - h * 0.37f),
        size = Size(h * 0.36f, h * 0.06f),
        cornerRadius = CornerRadius(h * 0.02f, h * 0.02f)
    )
    // Twin spectral eyes inside the lantern glass
    val eyeShift = sin(phase * 2f * PI).toFloat() * h * 0.016f
    drawCircle(Color(0xFF0A1426), h * 0.030f, Offset(cx - h * 0.055f + eyeShift, baseY - h * 0.56f))
    drawCircle(Color(0xFF0A1426), h * 0.030f, Offset(cx + h * 0.055f + eyeShift, baseY - h * 0.56f))
    drawCircle(Color.White, h * (0.014f + 0.004f * pulse), Offset(cx - h * 0.055f + eyeShift, baseY - h * 0.56f))
    drawCircle(Color.White, h * (0.014f + 0.004f * pulse), Offset(cx + h * 0.055f + eyeShift, baseY - h * 0.56f))
}

// 23. Aurelia — Serafín del Astrolabio (aros celestiales concéntricos, alas geométricas y núcleo solar)
private fun DrawScope.drawAstrolabeSeraph(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val cy = baseY - h * 0.52f
    // Swept luminous wings
    for (side in listOf(-1f, 1f)) {
        val wing = Path().apply {
            moveTo(cx + side * h * 0.10f, cy - h * 0.06f)
            lineTo(cx + side * h * 0.38f, cy - h * 0.30f)
            lineTo(cx + side * h * 0.30f, cy - h * 0.02f)
            lineTo(cx + side * h * 0.36f, cy + h * 0.18f)
            lineTo(cx + side * h * 0.12f, cy + h * 0.06f)
            close()
        }
        drawPath(wing, Brush.linearGradient(listOf(ch.rim.copy(alpha = 0.85f), ch.glow.copy(alpha = 0.55f), ch.deep.copy(alpha = 0.2f))))
        drawPath(wing, ch.rim, style = Stroke(h * 0.012f))
    }
    // Lower radiant diamond tail
    val tail = Path().apply {
        moveTo(cx - h * 0.09f, cy + h * 0.12f)
        lineTo(cx, baseY - h * 0.06f)
        lineTo(cx + h * 0.09f, cy + h * 0.12f)
        close()
    }
    drawPath(tail, Brush.verticalGradient(listOf(ch.glow, ch.deep)))
    // Concentric rotating astrolabe rings
    drawOval(ch.rim.copy(alpha = 0.85f), Offset(cx - h * 0.25f, cy - h * 0.11f), Size(h * 0.50f, h * 0.22f), style = Stroke(h * 0.016f))
    drawOval(ch.glow.copy(alpha = 0.80f), Offset(cx - h * 0.11f, cy - h * 0.25f), Size(h * 0.22f, h * 0.50f), style = Stroke(h * 0.016f))
    // Rotating nodal stars
    for (i in 0..3) {
        val a = phase * 2f * PI + i * PI / 2.0
        drawCircle(ch.rim, h * 0.022f, Offset(cx + cos(a).toFloat() * h * 0.25f, cy + sin(a).toFloat() * h * 0.11f))
    }
    // Radiant geometric core
    drawCircle(Color.White, h * (0.085f + 0.016f * pulse), Offset(cx, cy))
    drawCircle(ch.glow, h * 0.13f, Offset(cx, cy), style = Stroke(h * 0.020f))
}

// 24. Veyra — Navegante del Prisma Errante (medusa/cristal galáctico NO humanoide)
private fun DrawScope.drawCrystalNavigator(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val cy = baseY - h * 0.56f
    // Trailing iridescent filaments
    for (i in -2..2) {
        val sx = cx + i * h * 0.055f
        val wave = sin(phase * 2f * PI + i * 0.9).toFloat() * h * 0.05f
        val filament = Path().apply {
            moveTo(sx, cy + h * 0.14f)
            quadraticTo(sx + wave, baseY - h * 0.24f, sx - wave * 0.7f, baseY - h * (0.06f + kotlin.math.abs(i) * 0.03f))
        }
        drawPath(filament, ch.glow.copy(alpha = 0.65f - kotlin.math.abs(i) * 0.1f), style = Stroke(h * 0.018f, cap = StrokeCap.Round))
    }
    // Crystalline bell prism
    val bell = Path().apply {
        moveTo(cx, cy - h * 0.30f)
        lineTo(cx + h * 0.22f, cy - h * 0.06f)
        lineTo(cx + h * 0.16f, cy + h * 0.16f)
        lineTo(cx - h * 0.16f, cy + h * 0.16f)
        lineTo(cx - h * 0.22f, cy - h * 0.06f)
        close()
    }
    drawPath(bell, Brush.verticalGradient(listOf(ch.rim.copy(alpha = 0.92f), ch.glow.copy(alpha = 0.75f), ch.deep)))
    drawPath(bell, ch.rim, style = Stroke(h * 0.016f))
    // Inner facets
    drawLine(Color.White.copy(alpha = 0.65f), Offset(cx, cy - h * 0.30f), Offset(cx, cy + h * 0.16f), h * 0.012f)
    drawLine(Color.White.copy(alpha = 0.45f), Offset(cx - h * 0.22f, cy - h * 0.06f), Offset(cx + h * 0.22f, cy - h * 0.06f), h * 0.012f)
    drawCircle(Color.White, h * (0.048f + 0.012f * pulse), Offset(cx, cy - h * 0.04f))
    // Orbiting diamond shard
    val a = phase * 2f * PI
    val ox = cx + cos(a).toFloat() * h * 0.28f
    val oy = cy + sin(a).toFloat() * h * 0.10f
    drawCircle(ch.rim, h * 0.025f, Offset(ox, oy))
}

// 25. Vespera — Coral de Tres Miradas (hidra botánica mutante NO humanoide)
private fun DrawScope.drawCoralHydra(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, sway: Float, pulse: Float) {
    // Organic bulbous root base
    drawOval(ch.deep, Offset(cx - h * 0.20f, baseY - h * 0.20f), Size(h * 0.40f, h * 0.18f))
    drawOval(ch.glow.copy(alpha = 0.55f), Offset(cx - h * 0.20f, baseY - h * 0.20f), Size(h * 0.40f, h * 0.18f), style = Stroke(h * 0.014f))

    val heads = listOf(
        Triple(-0.22f, 0.66f, 0.085f),
        Triple(0.0f, 0.80f, 0.115f),
        Triple(0.22f, 0.64f, 0.085f)
    )
    heads.forEachIndexed { idx, (hxOff, hyFrac, rFrac) ->
        val localSway = sin(phase * 2f * PI + idx * 1.4).toFloat() * h * 0.028f
        val hx = cx + h * hxOff + localSway
        val hy = baseY - h * hyFrac
        val neck = Path().apply {
            moveTo(cx + h * hxOff * 0.35f, baseY - h * 0.14f)
            quadraticTo(cx + h * hxOff * 0.85f + sway * h * 0.03f, baseY - h * 0.42f, hx, hy)
        }
        drawPath(neck, ch.deep, style = Stroke(h * 0.068f, cap = StrokeCap.Round))
        drawPath(neck, ch.glow.copy(alpha = 0.72f), style = Stroke(h * 0.022f, cap = StrokeCap.Round))
        // Frond petals around each head
        for (p in 0..4) {
            val pa = p * (2.0 * PI / 5.0) + phase * 0.6
            drawCircle(
                ch.glow.copy(alpha = 0.80f),
                h * rFrac * 0.42f,
                Offset(hx + cos(pa).toFloat() * h * rFrac * 0.85f, hy + sin(pa).toFloat() * h * rFrac * 0.85f)
            )
        }
        drawCircle(Color(0xFF101D07), h * rFrac * 0.78f, Offset(hx, hy))
        drawCircle(ch.rim, h * rFrac * (0.36f + 0.08f * pulse), Offset(hx, hy))
        drawCircle(Color.Black, h * rFrac * 0.16f, Offset(hx, hy))
    }
}

// 26. AX-4 — Núcleo del Archivo Silente (constructo octaédrico flotante Cyber NO humanoide)
private fun DrawScope.drawSyntheticCore(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val cy = baseY - h * 0.52f
    // Outer rotating hex/orbit frame
    val hexR = h * 0.30f
    val hex = Path().apply {
        for (i in 0 until 6) {
            val a = i * PI / 3.0 + phase * 2f * PI * 0.5
            val x = cx + cos(a).toFloat() * hexR
            val y = cy + sin(a).toFloat() * hexR * 0.88f
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(hex, ch.glow.copy(alpha = 0.55f), style = Stroke(h * 0.020f))

    // Solid white-obsidian octahedron body
    val top = Offset(cx, cy - h * 0.24f)
    val bot = Offset(cx, cy + h * 0.24f)
    val left = Offset(cx - h * 0.18f, cy)
    val right = Offset(cx + h * 0.18f, cy)
    val poly = Path().apply {
        moveTo(top.x, top.y)
        lineTo(right.x, right.y)
        lineTo(bot.x, bot.y)
        lineTo(left.x, left.y)
        close()
    }
    drawPath(poly, Brush.verticalGradient(listOf(Color(0xFF1F3942), Color(0xFF07171D))))
    drawPath(poly, ch.rim, style = Stroke(h * 0.018f))
    drawLine(ch.glow, top, bot, h * 0.012f)
    drawLine(ch.glow, left, right, h * 0.012f)

    // Central pulsing AI aperture
    drawCircle(ch.glow.copy(alpha = 0.35f + 0.35f * pulse), h * 0.11f, Offset(cx, cy))
    drawCircle(Color.White, h * (0.048f + 0.012f * pulse), Offset(cx, cy))
    // Lower vertical beam tether to pedestal
    drawLine(ch.glow.copy(alpha = 0.55f), Offset(cx, cy + h * 0.25f), Offset(cx, baseY - h * 0.05f), h * 0.018f, cap = StrokeCap.Round)
}

// 27. Nyx-12 — Tejedora de Circuitos (dron arácnido simétrico Cyber NO humanoide)
private fun DrawScope.drawArachnoPulse(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    val cy = baseY - h * 0.44f
    // 6 articulated glowing cyber legs (3 per side)
    val legSpecs = listOf(
        Pair(0.16f, -0.16f) to Pair(0.32f, -0.34f),
        Pair(0.18f, -0.02f) to Pair(0.36f, -0.06f),
        Pair(0.14f, 0.12f) to Pair(0.30f, 0.26f)
    )
    for (side in listOf(-1f, 1f)) {
        legSpecs.forEachIndexed { idx, (knee, foot) ->
            val lift = if (idx % 2 == 0) sway * h * 0.025f else -sway * h * 0.025f
            val p = Path().apply {
                moveTo(cx + side * h * 0.09f, cy + h * knee.second * 0.25f)
                lineTo(cx + side * h * knee.first, cy + h * knee.second - lift)
                lineTo(cx + side * h * foot.first, cy + h * foot.second + h * 0.08f)
            }
            drawPath(p, Color(0xFF0C2233), style = Stroke(h * 0.042f, cap = StrokeCap.Round))
            drawPath(p, ch.glow, style = Stroke(h * 0.016f, cap = StrokeCap.Round))
            drawCircle(ch.rim, h * 0.018f, Offset(cx + side * h * knee.first, cy + h * knee.second - lift))
        }
    }
    // Armored central chassis
    drawOval(
        brush = Brush.verticalGradient(listOf(Color(0xFF1E3C54), Color(0xFF081420))),
        topLeft = Offset(cx - h * 0.16f, cy - h * 0.16f),
        size = Size(h * 0.32f, h * 0.28f)
    )
    drawOval(ch.rim, Offset(cx - h * 0.16f, cy - h * 0.16f), Size(h * 0.32f, h * 0.28f), style = Stroke(h * 0.018f))
    // Hex cluster of glowing optic eyes
    val eyePos = listOf(
        Offset(cx, cy - h * 0.02f) to 0.036f,
        Offset(cx - h * 0.068f, cy - h * 0.045f) to 0.020f,
        Offset(cx + h * 0.068f, cy - h * 0.045f) to 0.020f,
        Offset(cx - h * 0.052f, cy + h * 0.042f) to 0.016f,
        Offset(cx + h * 0.052f, cy + h * 0.042f) to 0.016f
    )
    eyePos.forEach { (off, rFrac) ->
        drawCircle(ch.glow, h * rFrac * (1f + 0.14f * pulse), off)
        drawCircle(Color.White, h * rFrac * 0.45f, off)
    }
}
