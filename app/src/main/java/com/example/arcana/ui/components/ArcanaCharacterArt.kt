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
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renderizador central de las 28 entidades originales de ARCANA (7 dimensiones) en Canvas 2.5D.
 * Cada personaje tiene silueta, rostro/núcleo, vestimenta, accesorios y micro-animación idle propia.
 * Optimizado para 8 personajes simultáneos en pantalla (sin asignaciones innecesarias).
 */
fun DrawScope.drawArcanaCharacter(
    character: ArcanaCharacter,
    cx: Float,
    baseY: Float,
    charH: Float,
    idlePhase: Float = 0f,
    faceDirection: Float = 1f
) {
    if (charH <= 0f) return
    val sway = sin(idlePhase * 2f * PI).toFloat()
    val bob = sin(idlePhase * 2f * PI + 0.8f).toFloat()
    val pulse = 0.5f + 0.5f * sin(idlePhase * 2f * PI).toFloat()

    // Rich double-layered base grounding shadow & arcane sigil pedestal ring
    drawOval(
        color = Color(0x88020105),
        topLeft = Offset(cx - charH * 0.31f, baseY - charH * 0.062f),
        size = Size(charH * 0.62f, charH * 0.124f)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                character.glow.copy(alpha = 0.42f + 0.18f * pulse),
                character.deep.copy(alpha = 0.24f),
                Color.Transparent
            ),
            center = Offset(cx, baseY - charH * 0.01f),
            radius = charH * 0.40f
        ),
        topLeft = Offset(cx - charH * 0.40f, baseY - charH * 0.11f),
        size = Size(charH * 0.80f, charH * 0.20f)
    )
    drawOval(
        color = character.rim.copy(alpha = 0.55f + 0.25f * pulse),
        topLeft = Offset(cx - charH * 0.31f, baseY - charH * 0.072f),
        size = Size(charH * 0.62f, charH * 0.135f),
        style = Stroke(width = (charH * 0.014f).coerceAtLeast(1.1f))
    )

    val yShift = bob * charH * when (character.idleStyle) {
        com.example.arcana.data.CharacterIdleStyle.FLOATING_DRIFT -> 0.042f
        com.example.arcana.data.CharacterIdleStyle.ORGANIC_BREATHE -> 0.020f
        else -> 0.015f
    }

    withTransform({
        translate(left = 0f, top = yShift)
    }) {
        // Atmospheric shoulder rim backlight separating the portrait cleanly from dark tavern walls
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    character.rim.copy(alpha = 0.22f + 0.10f * pulse),
                    character.glow.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, baseY - charH * 0.56f),
                radius = charH * 0.46f
            ),
            radius = charH * 0.46f,
            center = Offset(cx, baseY - charH * 0.56f)
        )
        // Subtle arcane crest arc behind head/shoulders
        drawArc(
            color = character.rim.copy(alpha = 0.26f + 0.16f * pulse),
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx - charH * 0.27f, baseY - charH * 0.88f),
            size = Size(charH * 0.54f, charH * 0.44f),
            style = Stroke(width = (charH * 0.012f).coerceAtLeast(1f), cap = StrokeCap.Round)
        )

        when (character.renderIndex) {
            0 -> drawArchmage(cx, baseY, charH, character, idlePhase, pulse)
            1 -> drawVioletWitch(cx, baseY, charH, character, idlePhase, pulse)
            2 -> drawSylvanDryad(cx, baseY, charH, character, sway, pulse)
            3 -> drawCrimsonPaladin(cx, baseY, charH, character, sway, pulse, faceDirection)
            4 -> drawAbyssRogue(cx, baseY, charH, character, sway, pulse)
            5 -> drawMossRanger(cx, baseY, charH, character, sway, pulse, faceDirection)
            6 -> drawFrostInvokress(cx, baseY, charH, character, idlePhase, pulse)
            7 -> drawForgeDwarf(cx, baseY, charH, character, sway, pulse)
            8 -> drawNeonAndroid(cx, baseY, charH, character, pulse)
            9 -> drawOrbitalCorsair(cx, baseY, charH, character, sway, pulse)
            10 -> drawChromeCyborg(cx, baseY, charH, character, pulse)
            11 -> drawXenoSage(cx, baseY, charH, character, sway, pulse)
            12 -> drawVoidCephalopod(cx, baseY, charH, character, idlePhase, pulse)
            13 -> drawSolarChimera(cx, baseY, charH, character, sway, pulse)
            14 -> drawHollowScarecrow(cx, baseY, charH, character, sway, pulse)
            15 -> drawPlagueDoctor(cx, baseY, charH, character, sway, pulse, faceDirection)
            16 -> drawShatteredWraith(cx, baseY, charH, character, idlePhase, pulse)
            17 -> drawObsidianValkyrie(cx, baseY, charH, character, sway, pulse, faceDirection)
            18 -> drawRunicGolem(cx, baseY, charH, character, sway, pulse)
            19 -> drawCrimsonKitsune(cx, baseY, charH, character, idlePhase, pulse)
            20 -> drawEclipseOracle(cx, baseY, charH, character, idlePhase, pulse)
            else -> drawExtraArcanaCharacter(character.renderIndex, cx, baseY, charH, character, idlePhase, sway, pulse)
        }

        // Crisp floating thematic light motes giving each portrait lively fantasy polish
        for (i in 0..2) {
            val ang = idlePhase * 2f * PI + i * 2.094 + character.renderIndex * 0.45
            val mx = cx + cos(ang).toFloat() * charH * (0.31f + (i % 2) * 0.04f)
            val my = baseY - charH * (0.42f + i * 0.16f) + sin(ang * 1.3).toFloat() * charH * 0.03f
            drawCircle(
                color = character.rim.copy(alpha = 0.35f + 0.30f * pulse),
                radius = (charH * 0.022f).coerceAtLeast(1.6f),
                center = Offset(mx, my)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f * pulse),
                radius = (charH * 0.010f).coerceAtLeast(0.9f),
                center = Offset(mx, my)
            )
        }
    }
}

fun DrawScope.drawArcanaCharacterById(
    characterId: String?,
    fallbackIndex: Int,
    cx: Float,
    baseY: Float,
    charH: Float,
    idlePhase: Float = 0f,
    faceDirection: Float = 1f
) {
    val ch = ArcanaCharacters.resolve(characterId, fallbackIndex)
    drawArcanaCharacter(ch, cx, baseY, charH, idlePhase, faceDirection)
}

// 0. Valen — Archimago astral con túnica celeste y runas orbitales
private fun DrawScope.drawArchmage(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val robe = Path().apply {
        moveTo(cx - h * 0.24f, baseY - h * 0.04f)
        lineTo(cx - h * 0.14f, baseY - h * 0.56f)
        lineTo(cx + h * 0.14f, baseY - h * 0.56f)
        lineTo(cx + h * 0.24f, baseY - h * 0.04f)
        close()
    }
    drawPath(robe, Brush.verticalGradient(listOf(ch.deep, Color(0xFF071630))))
    drawPath(robe, ch.glow.copy(alpha = 0.65f), style = Stroke(width = h * 0.018f))
    // Gold stole
    drawRect(Color(0xFFF3C661), Offset(cx - h * 0.04f, baseY - h * 0.56f), Size(h * 0.08f, h * 0.48f))
    // Beard & Head
    drawCircle(Color(0xFFEBD0B3), h * 0.125f, Offset(cx, baseY - h * 0.66f))
    val beard = Path().apply {
        moveTo(cx - h * 0.09f, baseY - h * 0.62f)
        lineTo(cx, baseY - h * 0.42f)
        lineTo(cx + h * 0.09f, baseY - h * 0.62f)
        close()
    }
    drawPath(beard, Color(0xFFE8EEF8))
    // Glowing eyes
    drawCircle(ch.rim, h * 0.022f, Offset(cx - h * 0.045f, baseY - h * 0.675f))
    drawCircle(ch.rim, h * 0.022f, Offset(cx + h * 0.045f, baseY - h * 0.675f))
    // Pointed wizard hat
    val hat = Path().apply {
        moveTo(cx - h * 0.22f, baseY - h * 0.74f)
        lineTo(cx + h * 0.02f, baseY - h * 1.02f)
        lineTo(cx + h * 0.22f, baseY - h * 0.74f)
        close()
    }
    drawPath(hat, Brush.verticalGradient(listOf(Color(0xFF1A4F9E), ch.deep)))
    drawOval(ch.glow, Offset(cx - h * 0.24f, baseY - h * 0.78f), Size(h * 0.48f, h * 0.085f))
    // Orbiting runes
    for (i in 0..1) {
        val a = phase * 2f * PI + i * PI
        val rx = cx + cos(a).toFloat() * h * 0.31f
        val ry = baseY - h * 0.50f + sin(a).toFloat() * h * 0.09f
        drawCircle(ch.rim.copy(alpha = 0.55f + 0.4f * pulse), h * 0.036f, Offset(rx, ry))
    }
}

// 1. Morgana — Bruja violeta con sombrero ancho y orbe amatista
private fun DrawScope.drawVioletWitch(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val dress = Path().apply {
        moveTo(cx - h * 0.25f, baseY - h * 0.03f)
        lineTo(cx - h * 0.12f, baseY - h * 0.54f)
        lineTo(cx + h * 0.12f, baseY - h * 0.54f)
        lineTo(cx + h * 0.25f, baseY - h * 0.03f)
        close()
    }
    drawPath(dress, Brush.verticalGradient(listOf(ch.deep, Color(0xFF140724))))
    // Hair
    drawOval(Color(0xFF2B1242), Offset(cx - h * 0.17f, baseY - h * 0.74f), Size(h * 0.34f, h * 0.34f))
    // Pale face
    drawCircle(Color(0xFFF2DFEC), h * 0.115f, Offset(cx, baseY - h * 0.64f))
    drawCircle(ch.glow, h * 0.022f, Offset(cx - h * 0.042f, baseY - h * 0.65f))
    drawCircle(ch.glow, h * 0.022f, Offset(cx + h * 0.042f, baseY - h * 0.65f))
    // Wide witch brim + curved spire
    drawOval(Color(0xFF260D42), Offset(cx - h * 0.29f, baseY - h * 0.77f), Size(h * 0.58f, h * 0.11f))
    val spire = Path().apply {
        moveTo(cx - h * 0.15f, baseY - h * 0.73f)
        quadraticTo(cx + h * 0.12f, baseY - h * 0.90f, cx + h * 0.16f, baseY - h * 1.00f)
        quadraticTo(cx - h * 0.02f, baseY - h * 0.95f, cx + h * 0.13f, baseY - h * 0.73f)
        close()
    }
    drawPath(spire, ch.deep)
    drawRect(ch.glow, Offset(cx - h * 0.14f, baseY - h * 0.75f), Size(h * 0.28f, h * 0.04f))
    // Floating amethyst orb
    val orbY = baseY - h * 0.42f + sin(phase * 2f * PI).toFloat() * h * 0.04f
    drawCircle(ch.glow.copy(alpha = 0.38f + 0.35f * pulse), h * 0.11f, Offset(cx + h * 0.26f, orbY))
    drawCircle(ch.rim, h * 0.055f, Offset(cx + h * 0.26f, orbY))
}

// 2. Sylva — Dríade silvestre con corona de hojas y corteza
private fun DrawScope.drawSylvanDryad(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    val trunk = Path().apply {
        moveTo(cx - h * 0.20f, baseY - h * 0.03f)
        quadraticTo(cx - h * 0.09f, baseY - h * 0.36f, cx - h * 0.13f, baseY - h * 0.55f)
        lineTo(cx + h * 0.13f, baseY - h * 0.55f)
        quadraticTo(cx + h * 0.09f, baseY - h * 0.36f, cx + h * 0.20f, baseY - h * 0.03f)
        close()
    }
    drawPath(trunk, Brush.verticalGradient(listOf(Color(0xFF1F7A3E), Color(0xFF2B2118))))
    // Leafy shoulders
    drawCircle(ch.glow.copy(alpha = 0.85f), h * 0.10f, Offset(cx - h * 0.16f, baseY - h * 0.51f))
    drawCircle(ch.glow.copy(alpha = 0.85f), h * 0.10f, Offset(cx + h * 0.16f, baseY - h * 0.51f))
    // Head
    drawCircle(Color(0xFFC4F2C6), h * 0.118f, Offset(cx, baseY - h * 0.65f))
    drawCircle(Color(0xFF0A4021), h * 0.022f, Offset(cx - h * 0.04f, baseY - h * 0.66f))
    drawCircle(Color(0xFF0A4021), h * 0.022f, Offset(cx + h * 0.04f, baseY - h * 0.66f))
    // Antler branches
    val off = sway * h * 0.02f
    drawLine(Color(0xFF6B4E2E), Offset(cx - h * 0.08f, baseY - h * 0.74f), Offset(cx - h * 0.22f + off, baseY - h * 0.96f), h * 0.032f, StrokeCap.Round)
    drawLine(Color(0xFF6B4E2E), Offset(cx + h * 0.08f, baseY - h * 0.74f), Offset(cx + h * 0.22f + off, baseY - h * 0.96f), h * 0.032f, StrokeCap.Round)
    // Glowing blossoms
    drawCircle(ch.rim.copy(alpha = 0.7f + 0.3f * pulse), h * 0.048f, Offset(cx - h * 0.22f + off, baseY - h * 0.95f))
    drawCircle(ch.rim.copy(alpha = 0.7f + 0.3f * pulse), h * 0.048f, Offset(cx + h * 0.22f + off, baseY - h * 0.95f))
    drawCircle(ch.glow, h * 0.042f, Offset(cx, baseY - h * 0.78f))
}

// 3. Roderic — Caballero carmesí con yelmo emplumado y mandoble
private fun DrawScope.drawCrimsonPaladin(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float, dir: Float) {
    // Broadsword swaying slightly
    val sx = cx + dir * h * 0.26f
    withTransform({
        rotate(degrees = sway * 5.5f * dir, pivot = Offset(sx, baseY - h * 0.26f))
    }) {
        drawRect(Color(0xFFD5DCE6), Offset(sx - h * 0.028f, baseY - h * 0.88f), Size(h * 0.056f, h * 0.62f))
        drawRect(Color(0xFFF3C661), Offset(sx - h * 0.09f, baseY - h * 0.30f), Size(h * 0.18f, h * 0.045f))
    }
    // Steel breastplate + crimson tabard
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF9AA7B8), Color(0xFF475161))),
        topLeft = Offset(cx - h * 0.19f, baseY - h * 0.56f),
        size = Size(h * 0.38f, h * 0.50f),
        cornerRadius = CornerRadius(h * 0.08f, h * 0.08f)
    )
    drawRect(ch.glow, Offset(cx - h * 0.08f, baseY - h * 0.52f), Size(h * 0.16f, h * 0.44f))
    // Pauldrons
    drawCircle(Color(0xFFB5C0CE), h * 0.095f, Offset(cx - h * 0.19f, baseY - h * 0.50f))
    drawCircle(Color(0xFFB5C0CE), h * 0.095f, Offset(cx + h * 0.19f, baseY - h * 0.50f))
    // Great helm + visor slit
    drawRoundRect(
        color = Color(0xFF9CA8B8),
        topLeft = Offset(cx - h * 0.135f, baseY - h * 0.80f),
        size = Size(h * 0.27f, h * 0.26f),
        cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
    )
    drawRect(Color(0xFF15090E), Offset(cx - h * 0.10f, baseY - h * 0.68f), Size(h * 0.20f, h * 0.04f))
    drawCircle(ch.glow.copy(alpha = 0.7f + 0.3f * pulse), h * 0.02f, Offset(cx - h * 0.045f, baseY - h * 0.66f))
    drawCircle(ch.glow.copy(alpha = 0.7f + 0.3f * pulse), h * 0.02f, Offset(cx + h * 0.045f, baseY - h * 0.66f))
    // Crimson plume
    val plume = Path().apply {
        moveTo(cx, baseY - h * 0.80f)
        quadraticTo(cx - h * 0.14f, baseY - h * 1.04f, cx - h * 0.24f + sway * h * 0.03f, baseY - h * 0.86f)
        close()
    }
    drawPath(plume, ch.glow)
}

// 4. Vex — Asesino encapuchado de la niebla
private fun DrawScope.drawAbyssRogue(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    val cloak = Path().apply {
        moveTo(cx - h * 0.25f + sway * h * 0.03f, baseY - h * 0.03f)
        lineTo(cx - h * 0.16f, baseY - h * 0.58f)
        lineTo(cx, baseY - h * 0.88f)
        lineTo(cx + h * 0.16f, baseY - h * 0.58f)
        lineTo(cx + h * 0.25f + sway * h * 0.03f, baseY - h * 0.03f)
        close()
    }
    drawPath(cloak, Brush.verticalGradient(listOf(ch.deep, Color(0xFF0A0614))))
    // Void hood face
    drawOval(Color(0xFF06030C), Offset(cx - h * 0.115f, baseY - h * 0.75f), Size(h * 0.23f, h * 0.24f))
    // Piercing glowing eyes
    drawCircle(ch.rim.copy(alpha = 0.65f + 0.35f * pulse), h * 0.025f, Offset(cx - h * 0.048f, baseY - h * 0.64f))
    drawCircle(ch.rim.copy(alpha = 0.65f + 0.35f * pulse), h * 0.025f, Offset(cx + h * 0.048f, baseY - h * 0.64f))
    // Crossed scarf & glowing dagger
    drawLine(ch.glow, Offset(cx - h * 0.13f, baseY - h * 0.54f), Offset(cx + h * 0.13f, baseY - h * 0.54f), h * 0.045f, StrokeCap.Round)
    drawLine(Color(0xFFDCE6F2), Offset(cx + h * 0.22f, baseY - h * 0.22f), Offset(cx + h * 0.30f, baseY - h * 0.42f), h * 0.028f, StrokeCap.Round)
}

// 5. Rowan — Explorador de musgo con arco
private fun DrawScope.drawMossRanger(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float, dir: Float) {
    // Wooden bow behind shoulder
    drawArc(
        color = Color(0xFFA06B3B),
        startAngle = if (dir >= 0f) -65f else 115f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(cx - h * 0.34f, baseY - h * 0.78f),
        size = Size(h * 0.68f, h * 0.68f),
        style = Stroke(width = h * 0.035f, cap = StrokeCap.Round)
    )
    // Tunic & cloak
    drawRoundRect(
        color = ch.deep,
        topLeft = Offset(cx - h * 0.16f, baseY - h * 0.56f),
        size = Size(h * 0.32f, h * 0.52f),
        cornerRadius = CornerRadius(h * 0.08f, h * 0.08f)
    )
    drawLine(Color(0xFF7D5432), Offset(cx - h * 0.14f, baseY - h * 0.52f), Offset(cx + h * 0.14f, baseY - h * 0.12f), h * 0.04f)
    // Face + hood
    drawCircle(Color(0xFFE7C29E), h * 0.11f, Offset(cx, baseY - h * 0.66f))
    val hood = Path().apply {
        moveTo(cx - h * 0.17f, baseY - h * 0.66f)
        quadraticTo(cx, baseY - h * 0.94f, cx + h * 0.17f, baseY - h * 0.66f)
        quadraticTo(cx, baseY - h * 0.74f, cx - h * 0.17f, baseY - h * 0.66f)
        close()
    }
    drawPath(hood, ch.glow)
    drawCircle(Color(0xFF1A2918), h * 0.02f, Offset(cx - h * 0.04f, baseY - h * 0.65f))
    drawCircle(Color(0xFF1A2918), h * 0.02f, Offset(cx + h * 0.04f, baseY - h * 0.65f))
    drawCircle(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), h * 0.026f, Offset(cx + sway * h * 0.02f, baseY - h * 0.48f))
}

// 6. Freya — Invocadora glacial con corona y cristales flotantes
private fun DrawScope.drawFrostInvokress(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val gown = Path().apply {
        moveTo(cx - h * 0.24f, baseY - h * 0.02f)
        lineTo(cx - h * 0.13f, baseY - h * 0.56f)
        lineTo(cx + h * 0.13f, baseY - h * 0.56f)
        lineTo(cx + h * 0.24f, baseY - h * 0.02f)
        close()
    }
    drawPath(gown, Brush.verticalGradient(listOf(ch.glow, ch.deep)))
    // White hair & serene face
    drawOval(Color(0xFFE6F6FF), Offset(cx - h * 0.16f, baseY - h * 0.78f), Size(h * 0.32f, h * 0.34f))
    drawCircle(Color(0xFFF6E7DF), h * 0.11f, Offset(cx, baseY - h * 0.66f))
    drawCircle(ch.glow, h * 0.02f, Offset(cx - h * 0.04f, baseY - h * 0.67f))
    drawCircle(ch.glow, h * 0.02f, Offset(cx + h * 0.04f, baseY - h * 0.67f))
    // Ice crown
    val crown = Path().apply {
        moveTo(cx - h * 0.12f, baseY - h * 0.74f)
        lineTo(cx - h * 0.08f, baseY - h * 0.90f)
        lineTo(cx, baseY - h * 0.80f)
        lineTo(cx + h * 0.08f, baseY - h * 0.94f)
        lineTo(cx + h * 0.12f, baseY - h * 0.74f)
        close()
    }
    drawPath(crown, Color(0xFFBDF2FF))
    // Orbiting ice shards
    for (i in -1..1 step 2) {
        val sx = cx + i * h * 0.28f
        val sy = baseY - h * 0.52f + sin(phase * 2f * PI + i).toFloat() * h * 0.06f
        val shard = Path().apply {
            moveTo(sx, sy - h * 0.09f)
            lineTo(sx + h * 0.045f, sy)
            lineTo(sx, sy + h * 0.09f)
            lineTo(sx - h * 0.045f, sy)
            close()
        }
        drawPath(shard, ch.rim.copy(alpha = 0.7f + 0.3f * pulse))
    }
}

// 7. Thrain — Herrero enano de barba trenzada y martillo de forja
private fun DrawScope.drawForgeDwarf(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Stocky armored torso
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF7B4E2D), Color(0xFF361D0C))),
        topLeft = Offset(cx - h * 0.24f, baseY - h * 0.54f),
        size = Size(h * 0.48f, h * 0.46f),
        cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
    )
    // Glowing forge hammer
    val hx = cx + h * 0.27f
    val hy = baseY - h * 0.58f + sway * h * 0.03f
    drawLine(Color(0xFF6B4226), Offset(hx, baseY - h * 0.14f), Offset(hx, hy), h * 0.04f)
    drawRoundRect(ch.glow.copy(alpha = 0.85f + 0.15f * pulse), Offset(hx - h * 0.10f, hy - h * 0.07f), Size(h * 0.20f, h * 0.13f), CornerRadius(h * 0.03f, h * 0.03f))
    // Head + horned iron cap
    drawCircle(Color(0xFFE0B490), h * 0.13f, Offset(cx, baseY - h * 0.63f))
    drawArc(Color(0xFF8893A0), 180f, 180f, true, Offset(cx - h * 0.15f, baseY - h * 0.82f), Size(h * 0.30f, h * 0.24f))
    // Braided orange-amber beard
    val beard = Path().apply {
        moveTo(cx - h * 0.13f, baseY - h * 0.58f)
        lineTo(cx - h * 0.09f, baseY - h * 0.22f)
        lineTo(cx, baseY - h * 0.16f)
        lineTo(cx + h * 0.09f, baseY - h * 0.22f)
        lineTo(cx + h * 0.13f, baseY - h * 0.58f)
        close()
    }
    drawPath(beard, Color(0xFFC45B1A))
    drawRect(ch.glow, Offset(cx - h * 0.10f, baseY - h * 0.32f), Size(h * 0.20f, h * 0.045f))
}

// 8. K-09 — Androide táctico de blindaje blanco y visor cian pulsante
private fun DrawScope.drawNeonAndroid(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, pulse: Float) {
    // Sleek chassis
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFE6F0F2), Color(0xFF8EA5AD))),
        topLeft = Offset(cx - h * 0.18f, baseY - h * 0.56f),
        size = Size(h * 0.36f, h * 0.50f),
        cornerRadius = CornerRadius(h * 0.07f, h * 0.07f)
    )
    // Chest reactor core
    drawCircle(ch.deep, h * 0.075f, Offset(cx, baseY - h * 0.38f))
    drawCircle(ch.glow.copy(alpha = 0.6f + 0.4f * pulse), h * 0.052f, Offset(cx, baseY - h * 0.38f))
    // Angular android helmet
    drawRoundRect(
        color = Color(0xFFF0F7F9),
        topLeft = Offset(cx - h * 0.145f, baseY - h * 0.84f),
        size = Size(h * 0.29f, h * 0.27f),
        cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
    )
    // Pulsing neon visor
    drawRoundRect(Color(0xFF0A171C), Offset(cx - h * 0.12f, baseY - h * 0.74f), Size(h * 0.24f, h * 0.085f), CornerRadius(h * 0.04f, h * 0.04f))
    drawRoundRect(ch.glow.copy(alpha = 0.6f + 0.4f * pulse), Offset(cx - h * 0.105f, baseY - h * 0.72f), Size(h * 0.21f, h * 0.045f), CornerRadius(h * 0.02f, h * 0.02f))
    // Side comms antenna
    drawLine(Color(0xFF9EB4BC), Offset(cx + h * 0.15f, baseY - h * 0.76f), Offset(cx + h * 0.20f, baseY - h * 0.96f), h * 0.024f, StrokeCap.Round)
    drawCircle(ch.glow.copy(alpha = 0.4f + 0.6f * pulse), h * 0.028f, Offset(cx + h * 0.20f, baseY - h * 0.96f))
}

// 9. Nova — Corsario orbital con casco presurizado
private fun DrawScope.drawOrbitalCorsair(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Jetpack thrusters behind shoulders
    drawRoundRect(Color(0xFF42546A), Offset(cx - h * 0.25f, baseY - h * 0.54f), Size(h * 0.50f, h * 0.26f), CornerRadius(h * 0.06f, h * 0.06f))
    drawCircle(Color(0xFF60D5FF).copy(alpha = 0.45f + 0.45f * pulse), h * 0.055f, Offset(cx - h * 0.21f, baseY - h * 0.24f + sway * 3f))
    drawCircle(Color(0xFF60D5FF).copy(alpha = 0.45f + 0.45f * pulse), h * 0.055f, Offset(cx + h * 0.21f, baseY - h * 0.24f + sway * 3f))
    // Flight suit
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF28539E), Color(0xFF102145))),
        topLeft = Offset(cx - h * 0.17f, baseY - h * 0.54f),
        size = Size(h * 0.34f, h * 0.48f),
        cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
    )
    // Round bubble space helmet
    drawCircle(Color(0xFFE2EEFA), h * 0.165f, Offset(cx, baseY - h * 0.70f))
    drawOval(
        brush = Brush.linearGradient(listOf(Color(0xFF0E2954), ch.glow)),
        topLeft = Offset(cx - h * 0.12f, baseY - h * 0.79f),
        size = Size(h * 0.24f, h * 0.17f)
    )
    // Specular visor glint
    drawArc(Color.White.copy(alpha = 0.78f), 205f, 65f, false, Offset(cx - h * 0.09f, baseY - h * 0.76f), Size(h * 0.15f, h * 0.10f), style = Stroke(h * 0.02f, cap = StrokeCap.Round))
}

// 10. Zed-7 — Cíborg cromado con ojo infrarrojo y núcleo naranja
private fun DrawScope.drawChromeCyborg(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, pulse: Float) {
    // Heavy cyber torso
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF6B7280), Color(0xFF27272A))),
        topLeft = Offset(cx - h * 0.21f, baseY - h * 0.56f),
        size = Size(h * 0.42f, h * 0.50f),
        cornerRadius = CornerRadius(h * 0.06f, h * 0.06f)
    )
    drawRect(ch.glow.copy(alpha = 0.7f + 0.3f * pulse), Offset(cx - h * 0.09f, baseY - h * 0.45f), Size(h * 0.18f, h * 0.055f))
    // Split face (half skin, half chrome skull)
    drawCircle(Color(0xFFD6A88D), h * 0.135f, Offset(cx, baseY - h * 0.69f))
    drawArc(Color(0xFF9CA3AF), -90f, 180f, true, Offset(cx - h * 0.14f, baseY - h * 0.83f), Size(h * 0.28f, h * 0.28f))
    // Glowing red-orange scanner eye on chrome side
    drawCircle(ch.glow.copy(alpha = 0.38f + 0.4f * pulse), h * 0.065f, Offset(cx + h * 0.058f, baseY - h * 0.70f))
    drawCircle(Color(0xFFFFF0D4), h * 0.026f, Offset(cx + h * 0.058f, baseY - h * 0.70f))
    drawCircle(Color(0xFF202020), h * 0.022f, Offset(cx - h * 0.052f, baseY - h * 0.70f))
}

// 11. Xylar — Alienígena bioluminiscente de cráneo alargado y antenas
private fun DrawScope.drawXenoSage(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Slender robe
    val body = Path().apply {
        moveTo(cx - h * 0.18f, baseY - h * 0.03f)
        lineTo(cx - h * 0.10f, baseY - h * 0.54f)
        lineTo(cx + h * 0.10f, baseY - h * 0.54f)
        lineTo(cx + h * 0.18f, baseY - h * 0.03f)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(ch.deep, Color(0xFF0A1F05))))
    // Elongated alien cranium
    drawOval(
        brush = Brush.verticalGradient(listOf(Color(0xFFB5FF8C), Color(0xFF3E9C26))),
        topLeft = Offset(cx - h * 0.135f, baseY - h * 0.90f),
        size = Size(h * 0.27f, h * 0.38f)
    )
    // Large tilted black almond eyes
    withTransform({ rotate(-20f, Offset(cx - h * 0.055f, baseY - h * 0.69f)) }) {
        drawOval(Color(0xFF051203), Offset(cx - h * 0.105f, baseY - h * 0.725f), Size(h * 0.095f, h * 0.065f))
    }
    withTransform({ rotate(20f, Offset(cx + h * 0.055f, baseY - h * 0.69f)) }) {
        drawOval(Color(0xFF051203), Offset(cx + h * 0.010f, baseY - h * 0.725f), Size(h * 0.095f, h * 0.065f))
    }
    // Swaying bioluminescent antennae
    val tipShift = sway * h * 0.03f
    drawLine(ch.glow, Offset(cx - h * 0.06f, baseY - h * 0.87f), Offset(cx - h * 0.14f + tipShift, baseY - h * 1.02f), h * 0.02f, StrokeCap.Round)
    drawLine(ch.glow, Offset(cx + h * 0.06f, baseY - h * 0.87f), Offset(cx + h * 0.14f + tipShift, baseY - h * 1.02f), h * 0.02f, StrokeCap.Round)
    drawCircle(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), h * 0.032f, Offset(cx - h * 0.14f + tipShift, baseY - h * 1.02f))
    drawCircle(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), h * 0.032f, Offset(cx + h * 0.14f + tipShift, baseY - h * 1.02f))
}

// 12. N'thak — Emisario alienígena con tentáculos ondulantes y 3 ojos dorados
private fun DrawScope.drawVoidCephalopod(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    // Mantle robe
    val mantle = Path().apply {
        moveTo(cx - h * 0.24f, baseY - h * 0.03f)
        lineTo(cx - h * 0.16f, baseY - h * 0.56f)
        lineTo(cx + h * 0.16f, baseY - h * 0.56f)
        lineTo(cx + h * 0.24f, baseY - h * 0.03f)
        close()
    }
    drawPath(mantle, Brush.verticalGradient(listOf(ch.deep, Color(0xFF140421))))
    // Bulbous cephalopod head
    drawOval(ch.glow.copy(alpha = 0.86f), Offset(cx - h * 0.175f, baseY - h * 0.94f), Size(h * 0.35f, h * 0.38f))
    // 4 undulating face tentacles
    for (t in -1..2) {
        val baseTx = cx + (t - 0.5f) * h * 0.07f
        val wave = sin(phase * 2f * PI + t * 0.9).toFloat() * h * 0.04f
        drawLine(ch.deep, Offset(baseTx, baseY - h * 0.60f), Offset(baseTx + wave, baseY - h * 0.36f), h * 0.042f, StrokeCap.Round)
    }
    // 3 glowing golden eyes
    val eyeAlpha = 0.72f + 0.28f * pulse
    drawCircle(Color(0xFFFFD95E).copy(alpha = eyeAlpha), h * 0.030f, Offset(cx - h * 0.07f, baseY - h * 0.71f))
    drawCircle(Color(0xFFFFD95E).copy(alpha = eyeAlpha), h * 0.030f, Offset(cx + h * 0.07f, baseY - h * 0.71f))
    drawCircle(Color(0xFFFFF5B8).copy(alpha = eyeAlpha), h * 0.025f, Offset(cx, baseY - h * 0.79f))
}

// 13. Kaelor — Quimera híbrida dracónico-felina con cuernos y melena solar
private fun DrawScope.drawSolarChimera(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Fiery mane halo
    drawCircle(ch.glow.copy(alpha = 0.72f + 0.2f * pulse), h * 0.24f, Offset(cx, baseY - h * 0.66f))
    // Armored hybrid body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF7D3B08), Color(0xFF2B1203))),
        topLeft = Offset(cx - h * 0.19f, baseY - h * 0.50f),
        size = Size(h * 0.38f, h * 0.46f),
        cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
    )
    // Golden feline-dragon head
    drawCircle(Color(0xFFFFCE73), h * 0.135f, Offset(cx, baseY - h * 0.66f))
    // Curved dragon horns
    val hornL = Path().apply {
        moveTo(cx - h * 0.08f, baseY - h * 0.76f)
        quadraticTo(cx - h * 0.22f, baseY - h * 0.90f, cx - h * 0.16f + sway * h * 0.02f, baseY - h * 1.00f)
        lineTo(cx - h * 0.04f, baseY - h * 0.79f)
        close()
    }
    val hornR = Path().apply {
        moveTo(cx + h * 0.08f, baseY - h * 0.76f)
        quadraticTo(cx + h * 0.22f, baseY - h * 0.90f, cx + h * 0.16f + sway * h * 0.02f, baseY - h * 1.00f)
        lineTo(cx + h * 0.04f, baseY - h * 0.79f)
        close()
    }
    drawPath(hornL, Color(0xFF3A1A04))
    drawPath(hornR, Color(0xFF3A1A04))
    drawCircle(Color(0xFF1F0D02), h * 0.022f, Offset(cx - h * 0.048f, baseY - h * 0.67f))
    drawCircle(Color(0xFF1F0D02), h * 0.022f, Offset(cx + h * 0.048f, baseY - h * 0.67f))
}

// 14. Bram — Espantapájaros de terror con ojos de brasa y sonrisa cosida
private fun DrawScope.drawHollowScarecrow(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Tattered coat + shoulder stick
    drawLine(Color(0xFF6B4828), Offset(cx - h * 0.30f, baseY - h * 0.50f), Offset(cx + h * 0.30f, baseY - h * 0.50f), h * 0.045f, StrokeCap.Round)
    val coat = Path().apply {
        moveTo(cx - h * 0.22f, baseY - h * 0.05f)
        lineTo(cx - h * 0.16f, baseY - h * 0.54f)
        lineTo(cx + h * 0.16f, baseY - h * 0.54f)
        lineTo(cx + h * 0.22f, baseY - h * 0.05f)
        close()
    }
    drawPath(coat, Color(0xFF3E2918))
    // Burlap sack head tilted eerily
    withTransform({ rotate(sway * 4.5f, Offset(cx, baseY - h * 0.66f)) }) {
        drawOval(Color(0xFFC29B6C), Offset(cx - h * 0.135f, baseY - h * 0.80f), Size(h * 0.27f, h * 0.28f))
        // Glowing ember eyes
        drawCircle(ch.glow.copy(alpha = 0.55f + 0.45f * pulse), h * 0.032f, Offset(cx - h * 0.05f, baseY - h * 0.69f))
        drawCircle(ch.glow.copy(alpha = 0.55f + 0.45f * pulse), h * 0.032f, Offset(cx + h * 0.05f, baseY - h * 0.69f))
        // Stitched grin
        drawLine(Color(0xFF211207), Offset(cx - h * 0.07f, baseY - h * 0.60f), Offset(cx + h * 0.07f, baseY - h * 0.60f), h * 0.02f)
        for (i in -2..2) {
            val sx = cx + i * h * 0.03f
            drawLine(Color(0xFF211207), Offset(sx, baseY - h * 0.625f), Offset(sx, baseY - h * 0.575f), h * 0.012f)
        }
        // Crooked hat
        drawOval(Color(0xFF26170C), Offset(cx - h * 0.23f, baseY - h * 0.83f), Size(h * 0.46f, h * 0.08f))
        val top = Path().apply {
            moveTo(cx - h * 0.11f, baseY - h * 0.81f)
            lineTo(cx - h * 0.03f, baseY - h * 1.00f)
            lineTo(cx + h * 0.11f, baseY - h * 0.81f)
            close()
        }
        drawPath(top, Color(0xFF26170C))
    }
}

// 15. Corvus — Médico de la peste con máscara de pico y linterna verde
private fun DrawScope.drawPlagueDoctor(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float, dir: Float) {
    // Long dark coat
    val coat = Path().apply {
        moveTo(cx - h * 0.23f, baseY - h * 0.02f)
        lineTo(cx - h * 0.14f, baseY - h * 0.56f)
        lineTo(cx + h * 0.14f, baseY - h * 0.56f)
        lineTo(cx + h * 0.23f, baseY - h * 0.02f)
        close()
    }
    drawPath(coat, Color(0xFF141819))
    drawPath(coat, Color(0xFF2D3C3A), style = Stroke(h * 0.02f))
    // Wide brim black hat
    drawOval(Color(0xFF0C0F10), Offset(cx - h * 0.24f, baseY - h * 0.80f), Size(h * 0.48f, h * 0.09f))
    drawRoundRect(Color(0xFF15191B), Offset(cx - h * 0.13f, baseY - h * 0.96f), Size(h * 0.26f, h * 0.18f), CornerRadius(h * 0.04f, h * 0.04f))
    // Ivory beak mask
    drawCircle(Color(0xFFEBE4D4), h * 0.11f, Offset(cx, baseY - h * 0.67f))
    val beak = Path().apply {
        moveTo(cx, baseY - h * 0.68f)
        lineTo(cx + dir * h * 0.20f, baseY - h * 0.61f)
        lineTo(cx, baseY - h * 0.59f)
        close()
    }
    drawPath(beak, Color(0xFFDED4BE))
    // Glowing green lantern eye lenses
    drawCircle(ch.glow.copy(alpha = 0.6f + 0.4f * pulse), h * 0.028f, Offset(cx + dir * h * 0.03f, baseY - h * 0.69f))
    // Swinging lantern
    val lx = cx - dir * h * 0.24f + sway * h * 0.025f
    drawCircle(ch.glow.copy(alpha = 0.35f + 0.3f * pulse), h * 0.095f, Offset(lx, baseY - h * 0.35f))
    drawCircle(ch.rim, h * 0.04f, Offset(lx, baseY - h * 0.35f))
}

// 16. Mirel — Espectro translúcido con corona rota y cadenas
private fun DrawScope.drawShatteredWraith(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    val sway = sin(phase * 2f * PI).toFloat() * h * 0.03f
    val wisp = Path().apply {
        moveTo(cx - h * 0.20f + sway, baseY - h * 0.08f)
        quadraticTo(cx - h * 0.18f, baseY - h * 0.46f, cx - h * 0.12f, baseY - h * 0.72f)
        lineTo(cx + h * 0.12f, baseY - h * 0.72f)
        quadraticTo(cx + h * 0.18f, baseY - h * 0.46f, cx + h * 0.20f + sway, baseY - h * 0.08f)
        lineTo(cx + h * 0.06f, baseY - h * 0.16f)
        lineTo(cx, baseY - h * 0.04f)
        lineTo(cx - h * 0.08f, baseY - h * 0.16f)
        close()
    }
    drawPath(wisp, Brush.verticalGradient(listOf(ch.rim.copy(alpha = 0.78f), ch.glow.copy(alpha = 0.42f), Color.Transparent)))
    // Spectral skull
    drawOval(Color(0xFFE6EEFF).copy(alpha = 0.88f), Offset(cx - h * 0.11f, baseY - h * 0.80f), Size(h * 0.22f, h * 0.24f))
    drawCircle(ch.deep, h * 0.03f, Offset(cx - h * 0.045f, baseY - h * 0.69f))
    drawCircle(ch.deep, h * 0.03f, Offset(cx + h * 0.045f, baseY - h * 0.69f))
    // Broken crown shards
    drawLine(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), Offset(cx - h * 0.09f, baseY - h * 0.86f), Offset(cx - h * 0.12f, baseY - h * 0.96f), h * 0.025f)
    drawLine(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), Offset(cx, baseY - h * 0.88f), Offset(cx, baseY - h * 1.00f), h * 0.025f)
    drawLine(ch.rim.copy(alpha = 0.6f + 0.4f * pulse), Offset(cx + h * 0.09f, baseY - h * 0.86f), Offset(cx + h * 0.12f, baseY - h * 0.95f), h * 0.025f)
}

// 17. Astrid — Valquiria de obsidiana alada con lanza fulminante
private fun DrawScope.drawObsidianValkyrie(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float, dir: Float) {
    // Swept obsidian wings
    val wingLift = sway * h * 0.035f
    val wingL = Path().apply {
        moveTo(cx - h * 0.08f, baseY - h * 0.48f)
        lineTo(cx - h * 0.36f, baseY - h * 0.78f + wingLift)
        lineTo(cx - h * 0.28f, baseY - h * 0.34f)
        close()
    }
    val wingR = Path().apply {
        moveTo(cx + h * 0.08f, baseY - h * 0.48f)
        lineTo(cx + h * 0.36f, baseY - h * 0.78f + wingLift)
        lineTo(cx + h * 0.28f, baseY - h * 0.34f)
        close()
    }
    drawPath(wingL, Color(0xFF1F1629))
    drawPath(wingR, Color(0xFF1F1629))
    drawPath(wingL, ch.glow.copy(alpha = 0.6f), style = Stroke(h * 0.018f))
    drawPath(wingR, ch.glow.copy(alpha = 0.6f), style = Stroke(h * 0.018f))
    // Obsidian armor
    drawRoundRect(Color(0xFF16101F), Offset(cx - h * 0.15f, baseY - h * 0.56f), Size(h * 0.30f, h * 0.50f), CornerRadius(h * 0.07f, h * 0.07f))
    drawRect(ch.glow, Offset(cx - h * 0.035f, baseY - h * 0.52f), Size(h * 0.07f, h * 0.42f))
    // Face + winged circlet
    drawCircle(Color(0xFFF3DDD6), h * 0.11f, Offset(cx, baseY - h * 0.66f))
    drawLine(ch.glow, Offset(cx - h * 0.11f, baseY - h * 0.74f), Offset(cx - h * 0.18f, baseY - h * 0.88f), h * 0.03f, StrokeCap.Round)
    drawLine(ch.glow, Offset(cx + h * 0.11f, baseY - h * 0.74f), Offset(cx + h * 0.18f, baseY - h * 0.88f), h * 0.03f, StrokeCap.Round)
    // Lightning spear
    val sx = cx + dir * h * 0.22f
    drawLine(ch.rim.copy(alpha = 0.75f + 0.25f * pulse), Offset(sx, baseY - h * 0.08f), Offset(sx, baseY - h * 0.94f), h * 0.025f, StrokeCap.Round)
}

// 18. Baston — Coloso gólem de basalto y vetas de energía turquesa
private fun DrawScope.drawRunicGolem(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, sway: Float, pulse: Float) {
    // Massive blocky shoulders & torso
    drawRoundRect(Color(0xFF3A414A), Offset(cx - h * 0.27f, baseY - h * 0.62f + sway * 2f), Size(h * 0.54f, h * 0.42f), CornerRadius(h * 0.07f, h * 0.07f))
    drawRoundRect(Color(0xFF282D35), Offset(cx - h * 0.19f, baseY - h * 0.24f), Size(h * 0.38f, h * 0.20f), CornerRadius(h * 0.05f, h * 0.05f))
    // Glowing turquoise rune fissures
    drawLine(ch.glow.copy(alpha = 0.55f + 0.45f * pulse), Offset(cx - h * 0.14f, baseY - h * 0.56f), Offset(cx, baseY - h * 0.36f), h * 0.03f, StrokeCap.Round)
    drawLine(ch.glow.copy(alpha = 0.55f + 0.45f * pulse), Offset(cx + h * 0.14f, baseY - h * 0.56f), Offset(cx, baseY - h * 0.36f), h * 0.03f, StrokeCap.Round)
    drawCircle(ch.rim.copy(alpha = 0.65f + 0.35f * pulse), h * 0.055f, Offset(cx, baseY - h * 0.42f))
    // Monolithic stone head
    drawRoundRect(Color(0xFF4B5563), Offset(cx - h * 0.135f, baseY - h * 0.85f), Size(h * 0.27f, h * 0.23f), CornerRadius(h * 0.05f, h * 0.05f))
    drawRect(ch.glow.copy(alpha = 0.7f + 0.3f * pulse), Offset(cx - h * 0.085f, baseY - h * 0.75f), Size(h * 0.17f, h * 0.038f))
}

// 19. Hana — Kitsune sobrenatural con máscara blanca y llamas fatuas
private fun DrawScope.drawCrimsonKitsune(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    // Dancing foxfire wisps
    for (i in 0..1) {
        val side = if (i == 0) -1f else 1f
        val wx = cx + side * h * 0.28f
        val wy = baseY - h * 0.48f + sin(phase * 2f * PI + i * 2.1).toFloat() * h * 0.07f
        drawCircle(ch.glow.copy(alpha = 0.42f + 0.38f * pulse), h * 0.08f, Offset(wx, wy))
        drawCircle(Color(0xFFFFF0F4), h * 0.036f, Offset(wx, wy))
    }
    // Kimono robe
    val kimono = Path().apply {
        moveTo(cx - h * 0.22f, baseY - h * 0.02f)
        lineTo(cx - h * 0.13f, baseY - h * 0.56f)
        lineTo(cx + h * 0.13f, baseY - h * 0.56f)
        lineTo(cx + h * 0.22f, baseY - h * 0.02f)
        close()
    }
    drawPath(kimono, Brush.verticalGradient(listOf(Color(0xFFF6ECF0), ch.deep)))
    drawRect(ch.glow, Offset(cx - h * 0.15f, baseY - h * 0.36f), Size(h * 0.30f, h * 0.07f))
    // White fox mask + tall ears
    drawCircle(Color(0xFFFFF6F6), h * 0.125f, Offset(cx, baseY - h * 0.67f))
    val earL = Path().apply {
        moveTo(cx - h * 0.11f, baseY - h * 0.74f)
        lineTo(cx - h * 0.16f, baseY - h * 0.99f)
        lineTo(cx - h * 0.02f, baseY - h * 0.79f)
        close()
    }
    val earR = Path().apply {
        moveTo(cx + h * 0.11f, baseY - h * 0.74f)
        lineTo(cx + h * 0.16f, baseY - h * 0.99f)
        lineTo(cx + h * 0.02f, baseY - h * 0.79f)
        close()
    }
    drawPath(earL, Color(0xFFFFF6F6))
    drawPath(earR, Color(0xFFFFF6F6))
    drawLine(ch.glow, Offset(cx - h * 0.08f, baseY - h * 0.67f), Offset(cx - h * 0.02f, baseY - h * 0.69f), h * 0.022f, StrokeCap.Round)
    drawLine(ch.glow, Offset(cx + h * 0.08f, baseY - h * 0.67f), Offset(cx + h * 0.02f, baseY - h * 0.69f), h * 0.022f, StrokeCap.Round)
}

// 20. Soren — Oráculo del eclipse con aureola solar y máscara dorada
private fun DrawScope.drawEclipseOracle(cx: Float, baseY: Float, h: Float, ch: ArcanaCharacter, phase: Float, pulse: Float) {
    // Rotating eclipse halo behind head
    drawCircle(ch.glow.copy(alpha = 0.55f + 0.35f * pulse), h * 0.22f, Offset(cx, baseY - h * 0.70f))
    drawCircle(Color(0xFF0E0918), h * 0.165f, Offset(cx, baseY - h * 0.70f))
    // Starry mantle
    val mantle = Path().apply {
        moveTo(cx - h * 0.25f, baseY - h * 0.02f)
        lineTo(cx - h * 0.14f, baseY - h * 0.58f)
        lineTo(cx + h * 0.14f, baseY - h * 0.58f)
        lineTo(cx + h * 0.25f, baseY - h * 0.02f)
        close()
    }
    drawPath(mantle, Brush.verticalGradient(listOf(ch.deep, Color(0xFF080512))))
    drawPath(mantle, ch.glow.copy(alpha = 0.5f), style = Stroke(h * 0.015f))
    // Golden porcelain mask
    drawOval(ch.rim, Offset(cx - h * 0.10f, baseY - h * 0.79f), Size(h * 0.20f, h * 0.22f))
    drawLine(Color(0xFF1A1228), Offset(cx, baseY - h * 0.77f), Offset(cx, baseY - h * 0.60f), h * 0.018f)
    // Orbiting eclipse star
    val a = phase * 2f * PI
    drawCircle(Color(0xFFFFF7CC), h * 0.032f, Offset(cx + cos(a).toFloat() * h * 0.24f, baseY - h * 0.70f + sin(a).toFloat() * h * 0.24f))
}
