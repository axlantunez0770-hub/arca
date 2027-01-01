package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.arcana.data.SkillId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Emblemas oscuros y esculpidos con relieve 3D, iluminación interna y siluetas únicas
 * para las 23 habilidades oficiales de ARCANA.
 * Legibles y consistentes en biblioteca, selección manual, aleatorización, cartas y mesa.
 */
@Composable
fun ArcanaSkillEmblem(
    skillId: SkillId,
    size: Dp = 44.dp,
    pulseTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = remember(skillId) { skillEmblemPalette(skillId) }
    val pulse = remember { Animatable(0f) }

    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = 1f + pulse.value * 0.16f
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center
    ) {
        // High-craft 3D interlocking rings relic artwork for Vínculo de Sangre
        if (skillId == SkillId.VINCULO_DE_SANGRE) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_vinculo_sangre_1798313583027)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_vinculo_sangre_1798313583027,
                contentDescription = "Vínculo de Sangre",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize(0.90f)
                    .clip(CircleShape)
            )
            // Controlled crimson outer metallic relic bezel & pulse ring (matches the unified system)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val r = minOf(cx, cy) * 0.94f
                val p = pulse.value
                if (p > 0.01f) {
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.65f * p),
                        radius = r * (1.02f + (1f - p) * 0.24f),
                        center = Offset(cx, cy),
                        style = Stroke(width = (r * 0.14f) * p + 1f)
                    )
                }
                // Dark sculpted metallic rim framing the interlocking rings seamlessly
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFD6DF), palette.accent, Color(0xFF420612)),
                        start = Offset(cx - r, cy - r),
                        end = Offset(cx + r, cy + r)
                    ),
                    radius = r * 0.93f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (r * 0.105f).coerceAtLeast(1.6f))
                )
                drawCircle(
                    color = Color(0xFFFFF0F3).copy(alpha = 0.36f),
                    radius = r * 0.98f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (r * 0.025f).coerceAtLeast(0.7f))
                )
                // Four cardinal filigree studs matching all other ARCANA medallions
                for (i in 0 until 4) {
                    val a = Math.toRadians(i * 90.0)
                    val sx = cx + cos(a).toFloat() * r * 0.93f
                    val sy = cy + sin(a).toFloat() * r * 0.93f
                    drawCircle(Color(0xFF28060E), radius = (r * 0.064f).coerceAtLeast(1.1f), center = Offset(sx, sy))
                    drawCircle(palette.highlight, radius = (r * 0.032f).coerceAtLeast(0.6f), center = Offset(sx, sy))
                }
            }
            return@Box
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = minOf(cx, cy) * 0.94f
            val p = pulse.value

            // Outer activation glow ring
            if (p > 0.01f) {
                drawCircle(
                    color = palette.accent.copy(alpha = 0.60f * p),
                    radius = r * (1.02f + (1f - p) * 0.24f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (r * 0.14f) * p + 1f)
                )
            }

            // Grounded ambient shadow
            drawCircle(
                color = Color(0xCC040207),
                radius = r,
                center = Offset(cx, cy + r * 0.07f)
            )

            // Beveled dark arcane medallion body with rich internal radial lighting
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.core, palette.dark, Color(0xFF0A060E)),
                    center = Offset(cx - r * 0.24f, cy - r * 0.30f),
                    radius = r * 1.38f
                ),
                radius = r * 0.96f,
                center = Offset(cx, cy)
            )

            // Inner engraved dark bezel ring for genuine relief depth
            drawCircle(
                color = Color(0xFF08050D).copy(alpha = 0.85f),
                radius = r * 0.83f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.055f).coerceAtLeast(1f))
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.22f),
                radius = r * 0.80f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.025f).coerceAtLeast(0.8f))
            )

            // Subtle internal magical back-glow centered behind glyph
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 0.72f
                ),
                radius = r * 0.72f,
                center = Offset(cx, cy)
            )

            // Metallic sculpted double rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF4CC), palette.accent, Color(0xFF3E2912)),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                ),
                radius = r * 0.94f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.11f).coerceAtLeast(1.8f))
            )
            drawCircle(
                color = Color(0xFFFFF8E2).copy(alpha = 0.42f),
                radius = r * 0.98f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.028f).coerceAtLeast(0.7f))
            )

            // Four cardinal filigree studs on rim for ornate relic look
            for (i in 0 until 4) {
                val a = Math.toRadians(i * 90.0)
                val sx = cx + cos(a).toFloat() * r * 0.93f
                val sy = cy + sin(a).toFloat() * r * 0.93f
                drawCircle(Color(0xFF28190A), radius = (r * 0.068f).coerceAtLeast(1.2f), center = Offset(sx, sy))
                drawCircle(palette.highlight, radius = (r * 0.036f).coerceAtLeast(0.7f), center = Offset(sx, sy))
            }

            // Curved upper glass specular highlight
            drawArc(
                color = Color.White.copy(alpha = 0.24f),
                startAngle = 204f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.76f, cy - r * 0.76f),
                size = Size(r * 1.52f, r * 1.52f),
                style = Stroke(width = (r * 0.08f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
            )

            // Distinct sculpted dark-fantasy glyph
            drawSkillGlyph(skillId, Offset(cx, cy), r * 0.64f, palette.core, palette.accent, palette.highlight)
        }
    }
}

private data class EmblemPalette(
    val core: Color,
    val dark: Color,
    val accent: Color,
    val highlight: Color
)

private fun skillEmblemPalette(skillId: SkillId): EmblemPalette = when (skillId) {
    SkillId.VINCULO_DE_SANGRE -> EmblemPalette(Color(0xFF8B122A), Color(0xFF2A050E), Color(0xFFFF4666), Color(0xFFFFD6DF))
    SkillId.BUSQUEDA_COLORIDA -> EmblemPalette(Color(0xFF2B3B75), Color(0xFF10152B), Color(0xFFFFD464), Color(0xFFFFFFFF))
    SkillId.ROTACION_DE_MAZOS -> EmblemPalette(Color(0xFF184C63), Color(0xFF071D28), Color(0xFF5AE4FF), Color(0xFFE0FBFF))
    SkillId.DIVIDE_Y_VENCERAS -> EmblemPalette(Color(0xFF5C2F12), Color(0xFF210E05), Color(0xFFFFA74A), Color(0xFFFFEBD2))
    SkillId.OJO_DE_SENU -> EmblemPalette(Color(0xFF593810), Color(0xFF1C1004), Color(0xFFF5B73B), Color(0xFFFFF2B8))
    SkillId.BAJO_CERO -> EmblemPalette(Color(0xFF18557C), Color(0xFF091F30), Color(0xFF8CE6FF), Color(0xFFFFFFFF))
    SkillId.MALA_SELECCION -> EmblemPalette(Color(0xFF63184F), Color(0xFF22071B), Color(0xFFFF79C6), Color(0xFFFFE0F2))
    SkillId.COLOR_PROHIBIDO -> EmblemPalette(Color(0xFF1D1821), Color(0xFF08060A), Color(0xFFFF475A), Color(0xFFFFDC96))
    SkillId.MEZCLA_IMPERFECTA -> EmblemPalette(Color(0xFF472578), Color(0xFF170B2A), Color(0xFFC18CFF), Color(0xFFF4E9FF))
    SkillId.DALTONISMO_GLOBAL -> EmblemPalette(Color(0xFF3A3A48), Color(0xFF14141B), Color(0xFFE8D8A8), Color(0xFFFFFFFF))
    SkillId.MALDICION_DEL_MENDIGO -> EmblemPalette(Color(0xFF543C1A), Color(0xFF1E1408), Color(0xFFE0B158), Color(0xFFFFF3D1))
    SkillId.RULETA_RUSA -> EmblemPalette(Color(0xFF64161A), Color(0xFF1E0608), Color(0xFFE8B04A), Color(0xFFFF6E6E))
    SkillId.EL_ULTIMO -> EmblemPalette(Color(0xFF704C0B), Color(0xFF241703), Color(0xFFFFD95E), Color(0xFFFFFFFF))
    SkillId.QUIEN_DA_MAS -> EmblemPalette(Color(0xFF1B5733), Color(0xFF082112), Color(0xFF6EF09A), Color(0xFFFFE88C))
    SkillId.LA_ULTIMA_MENTIRA -> EmblemPalette(Color(0xFF3D1F62), Color(0xFF140924), Color(0xFFCA8AFF), Color(0xFFFFE18F))
    SkillId.JUICIO_FINAL -> EmblemPalette(Color(0xFF5F3A0F), Color(0xFF1F1104), Color(0xFFFFC952), Color(0xFFFFF5D4))
    SkillId.DOMO_IMPENETRABLE -> EmblemPalette(Color(0xFF17515E), Color(0xFF071E26), Color(0xFF6AF2E3), Color(0xFFFFFFFF))
    SkillId.GOLPE_EN_CADENA -> EmblemPalette(Color(0xFF752116), Color(0xFF260906), Color(0xFFFF7A42), Color(0xFFFFE39C))
    SkillId.EL_MAS_AMADO -> EmblemPalette(Color(0xFF701E44), Color(0xFF260817), Color(0xFFFF82B6), Color(0xFFFFE88C))
    SkillId.MALA_FORTUNA -> EmblemPalette(Color(0xFF311954), Color(0xFF0F061E), Color(0xFFB36CFF), Color(0xFFFF7096))
    SkillId.CADENAS_PERPETUAS -> EmblemPalette(Color(0xFF3E3834), Color(0xFF151210), Color(0xFFD6C8B4), Color(0xFFFFFFFF))
    SkillId.EQUILIBRIO_PERFECTO -> EmblemPalette(Color(0xFF1B544A), Color(0xFF071E1A), Color(0xFF69F0D2), Color(0xFFFFE8A6))
    SkillId.EPIDEMIA -> EmblemPalette(Color(0xFF365919), Color(0xFF111F07), Color(0xFFA8F05A), Color(0xFFEBFFC2))
    SkillId.SACRIFICIO -> EmblemPalette(Color(0xFF6B1020), Color(0xFF1F0409), Color(0xFFFF5E73), Color(0xFFFFDF9B))
}

private fun DrawScope.drawDropShadowPath(path: Path, shift: Offset = Offset(1.2f, 2.0f)) {
    drawContext.canvas.save()
    drawContext.canvas.translate(shift.x, shift.y)
    drawPath(path, Color(0xAA040206))
    drawContext.canvas.restore()
}

private fun DrawScope.drawSkillGlyph(
    skillId: SkillId,
    c: Offset,
    s: Float,
    core: Color,
    accent: Color,
    hi: Color
) {
    val st = (s * 0.14f).coerceAtLeast(1.6f)
    when (skillId) {
        // 1. Vínculo de Sangre: doble hélice de ADN y venas carmesíes entrelazadas (sin corazones)
        SkillId.VINCULO_DE_SANGRE -> {
            val strandA = Path()
            val strandB = Path()
            val halfH = s * 0.72f
            val amp = s * 0.36f
            val segs = 18
            for (i in 0..segs) {
                val u = i.toFloat() / segs
                val y = c.y - halfH + u * (halfH * 2f)
                val wave = sin(u * PI * 2.15f).toFloat() * amp
                val ax = c.x + wave
                val bx = c.x - wave
                if (i == 0) {
                    strandA.moveTo(ax, y)
                    strandB.moveTo(bx, y)
                } else {
                    strandA.lineTo(ax, y)
                    strandB.lineTo(bx, y)
                }
            }
            // Cross base-pair rungs connecting both crimson strands
            for (rIdx in 1..6) {
                val u = rIdx / 7f
                val y = c.y - halfH + u * (halfH * 2f)
                val wave = sin(u * PI * 2.15f).toFloat() * amp
                drawLine(
                    color = Color(0xFFFFB0BD).copy(alpha = 0.78f),
                    start = Offset(c.x - wave, y),
                    end = Offset(c.x + wave, y),
                    strokeWidth = st * 0.52f,
                    cap = StrokeCap.Round
                )
            }
            // Dark organic shadows for depth
            drawPath(strandA, Color(0xFF1A040A), style = Stroke(st * 1.45f, cap = StrokeCap.Round))
            drawPath(strandB, Color(0xFF1A040A), style = Stroke(st * 1.45f, cap = StrokeCap.Round))
            // Glowing crimson + bright rose-crimson double helix strands
            drawPath(strandA, accent, style = Stroke(st * 0.88f, cap = StrokeCap.Round))
            drawPath(strandB, Color(0xFFFF6B88), style = Stroke(st * 0.88f, cap = StrokeCap.Round))
            // Branching crimson vein tips + tiny binding nodes
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x, c.y - halfH * 0.75f), Offset(c.x - s * 0.56f, c.y - halfH * 0.96f), st * 0.36f, cap = StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.85f), Offset(c.x, c.y + halfH * 0.75f), Offset(c.x + s * 0.56f, c.y + halfH * 0.96f), st * 0.36f, cap = StrokeCap.Round)
            drawCircle(hi, s * 0.11f, Offset(c.x, c.y - halfH * 0.52f))
            drawCircle(hi, s * 0.11f, Offset(c.x, c.y + halfH * 0.52f))
        }

        // 2. Búsqueda Colorida: lupa dorada con lente facetado de 4 colores y reflejo cristalino
        SkillId.BUSQUEDA_COLORIDA -> {
            val lr = s * 0.50f
            val lc = Offset(c.x - s * 0.14f, c.y - s * 0.14f)
            val hStart = Offset(lc.x + lr * 0.68f, lc.y + lr * 0.68f)
            val hEnd = Offset(c.x + s * 0.78f, c.y + s * 0.78f)
            drawLine(Color(0xFF1A1006), hStart + Offset(1f, 2f), hEnd + Offset(1f, 2f), st * 2.1f, cap = StrokeCap.Round)
            drawLine(
                Brush.linearGradient(listOf(hi, accent, Color(0xFF6E4B15)), hStart, hEnd),
                hStart, hEnd, st * 1.65f, cap = StrokeCap.Round
            )
            drawCircle(Color(0xAA040207), lr + 2f, lc + Offset(1f, 2f))
            val cols = listOf(Color(0xFFE63946), Color(0xFF3A86FF), Color(0xFFFFBE0B), Color(0xFF2EC46B))
            cols.forEachIndexed { i, col ->
                drawArc(col, i * 90f, 90f, true, Offset(lc.x - lr, lc.y - lr), Size(lr * 2f, lr * 2f))
            }
            drawCircle(Color(0x33000000), lr * 0.42f, lc)
            drawCircle(
                Brush.linearGradient(listOf(hi, accent, Color(0xFF6A4A16)), lc - Offset(lr, lr), lc + Offset(lr, lr)),
                lr, lc, style = Stroke(st * 1.15f)
            )
            drawArc(
                Color.White.copy(alpha = 0.78f), 205f, 70f, false,
                Offset(lc.x - lr * 0.72f, lc.y - lr * 0.72f), Size(lr * 1.44f, lr * 1.44f),
                style = Stroke(st * 0.45f, cap = StrokeCap.Round)
            )
        }

        // 3. Rotación de Mazos: par de cartas biseladas en vórtice circular con puntas de flecha
        SkillId.ROTACION_DE_MAZOS -> {
            drawArc(accent.copy(alpha = 0.9f), 200f, 120f, false, Offset(c.x - s * 0.80f, c.y - s * 0.80f), Size(s * 1.60f, s * 1.60f), style = Stroke(st * 0.95f, cap = StrokeCap.Round))
            drawArc(hi.copy(alpha = 0.9f), 20f, 120f, false, Offset(c.x - s * 0.80f, c.y - s * 0.80f), Size(s * 1.60f, s * 1.60f), style = Stroke(st * 0.95f, cap = StrokeCap.Round))
            // Arrowheads
            listOf(Pair(320.0, accent), Pair(140.0, hi)).forEach { (deg, col) ->
                val rad = Math.toRadians(deg)
                val tip = Offset(c.x + cos(rad).toFloat() * s * 0.80f, c.y + sin(rad).toFloat() * s * 0.80f)
                drawCircle(col, s * 0.13f, tip)
            }
            rotate(-12f, pivot = c) {
                drawRoundRect(Color(0xFF0A1D28), Offset(c.x - s * 0.44f, c.y - s * 0.46f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f))
                drawRoundRect(Brush.verticalGradient(listOf(accent, core)), Offset(c.x - s * 0.44f, c.y - s * 0.46f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f))
                drawRoundRect(hi, Offset(c.x - s * 0.44f, c.y - s * 0.46f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f), style = Stroke(st * 0.38f))
            }
            rotate(12f, pivot = c) {
                drawRoundRect(Color(0xAA040207), Offset(c.x - s * 0.06f + 1.5f, c.y - s * 0.28f + 2f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f))
                drawRoundRect(Brush.verticalGradient(listOf(hi, accent)), Offset(c.x - s * 0.06f, c.y - s * 0.28f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f))
                drawRoundRect(Color(0xFF0A1D28), Offset(c.x - s * 0.06f, c.y - s * 0.28f), Size(s * 0.54f, s * 0.76f), CornerRadius(4f, 4f), style = Stroke(st * 0.35f))
            }
        }

        // 4. Divide y Vencerás: carta partida en diagonal con destello de espada ámbar
        SkillId.DIVIDE_Y_VENCERAS -> {
            val leftHalf = Path().apply {
                moveTo(c.x - s * 0.58f, c.y - s * 0.58f)
                lineTo(c.x - s * 0.02f, c.y - s * 0.58f)
                lineTo(c.x - s * 0.22f, c.y + s * 0.50f)
                lineTo(c.x - s * 0.58f, c.y + s * 0.50f)
                close()
            }
            val rightHalf = Path().apply {
                moveTo(c.x + s * 0.24f, c.y - s * 0.48f)
                lineTo(c.x + s * 0.60f, c.y - s * 0.48f)
                lineTo(c.x + s * 0.60f, c.y + s * 0.60f)
                lineTo(c.x + s * 0.04f, c.y + s * 0.60f)
                close()
            }
            drawDropShadowPath(leftHalf)
            drawDropShadowPath(rightHalf)
            drawPath(leftHalf, Brush.verticalGradient(listOf(accent, core)))
            drawPath(leftHalf, hi.copy(alpha = 0.75f), style = Stroke(st * 0.36f))
            drawPath(rightHalf, Brush.verticalGradient(listOf(hi, accent)))
            drawPath(rightHalf, Color(0xFF281004), style = Stroke(st * 0.36f))
            drawLine(Color(0xFFFFF8DF), Offset(c.x + s * 0.14f, c.y - s * 0.86f), Offset(c.x - s * 0.12f, c.y + s * 0.86f), st * 0.95f, cap = StrokeCap.Round)
            drawCircle(Color.White, s * 0.11f, Offset(c.x + s * 0.02f, c.y))
        }

        // 5. Ojo de Senu: OJO DE ÁGUILA rapaz (ceja emplumada angular, iris dorado estriado, pupila afilada) — ¡NO ojo humano!
        SkillId.OJO_DE_SENU -> {
            // Feathered raptor crest brow framing the fierce angled eagle eye
            val crest = Path().apply {
                moveTo(c.x - s * 0.96f, c.y - s * 0.12f)
                lineTo(c.x - s * 0.62f, c.y - s * 0.54f)
                lineTo(c.x - s * 0.18f, c.y - s * 0.40f)
                lineTo(c.x + s * 0.28f, c.y - s * 0.68f)
                lineTo(c.x + s * 0.84f, c.y - s * 0.34f)
                lineTo(c.x + s * 0.96f, c.y - s * 0.08f)
                lineTo(c.x + s * 0.46f, c.y - s * 0.18f)
                lineTo(c.x - s * 0.06f, c.y - s * 0.04f)
                lineTo(c.x - s * 0.54f, c.y - s * 0.26f)
                close()
            }
            // Eagle beak/cheek lower feather contour
            val lowerPlumage = Path().apply {
                moveTo(c.x - s * 0.82f, c.y + s * 0.14f)
                quadraticTo(c.x - s * 0.12f, c.y + s * 0.62f, c.x + s * 0.78f, c.y + s * 0.24f)
                lineTo(c.x + s * 0.54f, c.y + s * 0.54f)
                lineTo(c.x - s * 0.18f, c.y + s * 0.74f)
                lineTo(c.x - s * 0.66f, c.y + s * 0.46f)
                close()
            }
            drawDropShadowPath(lowerPlumage)
            drawPath(lowerPlumage, Brush.verticalGradient(listOf(Color(0xFF4A3114), Color(0xFF1A0F05))))
            drawPath(lowerPlumage, accent.copy(alpha = 0.55f), style = Stroke(st * 0.32f, join = StrokeJoin.Round))

            // Fierce golden-amber raptor iris socket (tightly hooded under angled supraorbital brow!)
            val socket = Path().apply {
                moveTo(c.x - s * 0.72f, c.y + s * 0.02f)
                lineTo(c.x - s * 0.16f, c.y - s * 0.22f)
                lineTo(c.x + s * 0.64f, c.y - s * 0.08f)
                quadraticTo(c.x + s * 0.34f, c.y + s * 0.42f, c.x - s * 0.24f, c.y + s * 0.38f)
                close()
            }
            drawPath(socket, Color(0xFF1A0D04))
            val irisCenter = Offset(c.x + s * 0.02f, c.y + s * 0.07f)
            val irisR = s * 0.31f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF4A3), accent, Color(0xFF9C5100)),
                    center = irisCenter,
                    radius = irisR
                ),
                radius = irisR,
                center = irisCenter
            )
            // Radial striated raptor iris texture
            for (i in 0 until 10) {
                val a = Math.toRadians(i * 36.0)
                drawLine(
                    color = Color(0xFF5A2A00).copy(alpha = 0.55f),
                    start = Offset(irisCenter.x + cos(a).toFloat() * irisR * 0.44f, irisCenter.y + sin(a).toFloat() * irisR * 0.44f),
                    end = Offset(irisCenter.x + cos(a).toFloat() * irisR * 0.94f, irisCenter.y + sin(a).toFloat() * irisR * 0.94f),
                    strokeWidth = (st * 0.22f).coerceAtLeast(0.7f)
                )
            }
            drawCircle(Color(0xFF281202), irisR, irisCenter, style = Stroke(st * 0.35f))
            // Sharp circular predator pupil + fierce glint
            drawCircle(Color(0xFF060302), irisR * 0.48f, irisCenter)
            drawCircle(Color.White, irisR * 0.19f, Offset(irisCenter.x - irisR * 0.26f, irisCenter.y - irisR * 0.26f))
            drawCircle(hi.copy(alpha = 0.72f), irisR * 0.10f, Offset(irisCenter.x + irisR * 0.24f, irisCenter.y + irisR * 0.22f))

            // Prominent angled eagle brow ridge drawn OVER the top of the eye socket
            drawDropShadowPath(crest, Offset(1f, 2f))
            drawPath(
                crest,
                Brush.linearGradient(
                    listOf(Color(0xFFB58035), Color(0xFF634018), Color(0xFF2B1806)),
                    start = Offset(c.x - s, c.y - s * 0.6f),
                    end = Offset(c.x + s, c.y)
                )
            )
            drawPath(crest, hi.copy(alpha = 0.85f), style = Stroke(st * 0.32f, join = StrokeJoin.Round))
            // Subtle feather notches on brow
            drawLine(hi.copy(alpha = 0.55f), Offset(c.x - s * 0.42f, c.y - s * 0.36f), Offset(c.x - s * 0.14f, c.y - s * 0.22f), st * 0.25f, cap = StrokeCap.Round)
            drawLine(hi.copy(alpha = 0.55f), Offset(c.x + s * 0.20f, c.y - s * 0.48f), Offset(c.x + s * 0.52f, c.y - s * 0.26f), st * 0.25f, cap = StrokeCap.Round)
        }

        // 6. Bajo Cero: estrella de escarcha cristalina de 6 puntas con núcleo diamante
        SkillId.BAJO_CERO -> {
            for (i in 0 until 3) {
                rotate(degrees = i * 60f, pivot = c) {
                    drawLine(Color(0xFF0A2438), Offset(c.x, c.y - s * 0.84f), Offset(c.x, c.y + s * 0.84f), st * 1.35f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(c.x, c.y - s * 0.82f), Offset(c.x, c.y + s * 0.82f), st * 0.82f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x - s * 0.24f, c.y - s * 0.52f), Offset(c.x, c.y - s * 0.30f), st * 0.62f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x + s * 0.24f, c.y - s * 0.52f), Offset(c.x, c.y - s * 0.30f), st * 0.62f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x - s * 0.24f, c.y + s * 0.52f), Offset(c.x, c.y + s * 0.30f), st * 0.62f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x + s * 0.24f, c.y + s * 0.52f), Offset(c.x, c.y + s * 0.30f), st * 0.62f, cap = StrokeCap.Round)
                }
            }
            val gem = Path().apply {
                moveTo(c.x, c.y - s * 0.24f)
                lineTo(c.x + s * 0.20f, c.y)
                lineTo(c.x, c.y + s * 0.24f)
                lineTo(c.x - s * 0.20f, c.y)
                close()
            }
            drawPath(gem, hi)
            drawPath(gem, Color(0xFF0A3A59), style = Stroke(st * 0.3f))
        }

        // 7. Mala Selección: abanico de 3 cartas oscuras con la central tachada en carmesí
        SkillId.MALA_SELECCION -> {
            listOf(-22f, 0f, 22f).forEachIndexed { idx, deg ->
                rotate(deg, pivot = Offset(c.x, c.y + s * 0.62f)) {
                    val col = if (idx == 1) accent else Color(0xFF3E1C4A)
                    drawRoundRect(Color(0xAA040207), Offset(c.x - s * 0.24f + 1f, c.y - s * 0.60f + 2f), Size(s * 0.48f, s * 0.88f), CornerRadius(4f, 4f))
                    drawRoundRect(Brush.verticalGradient(listOf(col, Color(0xFF1F0924))), Offset(c.x - s * 0.24f, c.y - s * 0.60f), Size(s * 0.48f, s * 0.88f), CornerRadius(4f, 4f))
                    drawRoundRect(hi.copy(alpha = if (idx == 1) 0.9f else 0.45f), Offset(c.x - s * 0.24f, c.y - s * 0.60f), Size(s * 0.48f, s * 0.88f), CornerRadius(4f, 4f), style = Stroke(st * 0.35f))
                }
            }
            drawLine(Color(0xFF280416), Offset(c.x - s * 0.28f, c.y - s * 0.26f), Offset(c.x + s * 0.28f, c.y + s * 0.26f), st * 1.45f, cap = StrokeCap.Round)
            drawLine(Color(0xFF280416), Offset(c.x + s * 0.28f, c.y - s * 0.26f), Offset(c.x - s * 0.28f, c.y + s * 0.26f), st * 1.45f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.26f, c.y - s * 0.24f), Offset(c.x + s * 0.26f, c.y + s * 0.24f), st * 0.85f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x + s * 0.26f, c.y - s * 0.24f), Offset(c.x - s * 0.26f, c.y + s * 0.24f), st * 0.85f, cap = StrokeCap.Round)
        }

        // 8. Color Prohibido: carta negra sellada con aro prohibido carmesí y 4 gotas cromáticas apagadas
        SkillId.COLOR_PROHIBIDO -> {
            val dotCols = listOf(Color(0xFFFF4655), Color(0xFF3A9CFF), Color(0xFF38D470), Color(0xFFFFD036))
            dotCols.forEachIndexed { idx, col ->
                val a = Math.toRadians(idx * 90.0 + 45.0)
                val pt = Offset(c.x + cos(a).toFloat() * s * 0.36f, c.y + sin(a).toFloat() * s * 0.36f)
                drawCircle(col.copy(alpha = 0.78f), s * 0.16f, pt)
            }
            drawCircle(Color(0xFF140407), s * 0.72f, c, style = Stroke(st * 1.55f))
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 1.05f))
            drawLine(Color(0xFF140407), Offset(c.x - s * 0.50f, c.y + s * 0.50f), Offset(c.x + s * 0.50f, c.y - s * 0.50f), st * 1.6f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x - s * 0.48f, c.y + s * 0.48f), Offset(c.x + s * 0.48f, c.y - s * 0.48f), st * 1.0f, cap = StrokeCap.Round)
            drawLine(hi.copy(alpha = 0.65f), Offset(c.x - s * 0.42f, c.y + s * 0.42f), Offset(c.x + s * 0.42f, c.y - s * 0.42f), st * 0.28f, cap = StrokeCap.Round)
        }

        // 9. Mezcla Imperfecta: dos flechas cruzadas en relieve de caos arcano
        SkillId.MEZCLA_IMPERFECTA -> {
            drawLine(Color(0xFF140826), Offset(c.x - s * 0.72f, c.y - s * 0.36f), Offset(c.x + s * 0.60f, c.y + s * 0.34f), st * 1.5f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x - s * 0.72f, c.y - s * 0.36f), Offset(c.x + s * 0.58f, c.y + s * 0.34f), st * 0.95f, cap = StrokeCap.Round)
            val head1 = Path().apply {
                moveTo(c.x + s * 0.76f, c.y + s * 0.40f)
                lineTo(c.x + s * 0.40f, c.y + s * 0.46f)
                lineTo(c.x + s * 0.56f, c.y + s * 0.10f)
                close()
            }
            drawPath(head1, accent)
            drawLine(Color(0xFF140826), Offset(c.x - s * 0.72f, c.y + s * 0.36f), Offset(c.x + s * 0.60f, c.y - s * 0.34f), st * 1.5f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.72f, c.y + s * 0.36f), Offset(c.x + s * 0.58f, c.y - s * 0.34f), st * 0.95f, cap = StrokeCap.Round)
            val head2 = Path().apply {
                moveTo(c.x + s * 0.76f, c.y - s * 0.40f)
                lineTo(c.x + s * 0.40f, c.y - s * 0.46f)
                lineTo(c.x + s * 0.56f, c.y - s * 0.10f)
                close()
            }
            drawPath(head2, hi)
        }

        // 10. Daltonismo Global: prisma dividido mitad ceniza mitad arcoíris/dorado
        SkillId.DALTONISMO_GLOBAL -> {
            drawCircle(Color(0xAA040207), s * 0.72f, c + Offset(1f, 2f))
            drawArc(Color(0xFF6B6B78), 90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(Color(0xFFFF4655), -90f, 45f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(Color(0xFFFFCC29), -45f, 45f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(Color(0xFF33D86B), 0f, 45f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(Color(0xFF3B9CFF), 45f, 45f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawLine(hi, Offset(c.x, c.y - s * 0.72f), Offset(c.x, c.y + s * 0.72f), st * 0.55f)
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 0.95f))
        }

        // 11. Maldición del Mendigo: cuenco de mendigo esculpido con moneda dorada cayendo
        SkillId.MALDICION_DEL_MENDIGO -> {
            val bowl = Path().apply {
                moveTo(c.x - s * 0.74f, c.y + s * 0.04f)
                quadraticTo(c.x - s * 0.64f, c.y + s * 0.64f, c.x, c.y + s * 0.64f)
                quadraticTo(c.x + s * 0.64f, c.y + s * 0.64f, c.x + s * 0.74f, c.y + s * 0.04f)
                close()
            }
            drawDropShadowPath(bowl)
            drawPath(bowl, Brush.verticalGradient(listOf(accent, Color(0xFF3D270C))))
            drawPath(bowl, hi, style = Stroke(st * 0.35f, join = StrokeJoin.Round))
            drawLine(hi, Offset(c.x - s * 0.78f, c.y + s * 0.04f), Offset(c.x + s * 0.78f, c.y + s * 0.04f), st * 0.85f, cap = StrokeCap.Round)
            drawCircle(Color(0xAA040207), s * 0.28f, Offset(c.x, c.y - s * 0.36f) + Offset(1f, 2f))
            drawCircle(Brush.radialGradient(listOf(hi, accent, Color(0xFF7D5318)), Offset(c.x - s * 0.08f, c.y - s * 0.44f), s * 0.35f), s * 0.27f, Offset(c.x, c.y - s * 0.36f))
            drawCircle(Color(0xFF5A3B10), s * 0.14f, Offset(c.x, c.y - s * 0.36f), style = Stroke(st * 0.32f))
        }

        // 12. Ruleta Rusa: tambor de revólver metálico con 6 recámaras y 1 bala dorada
        SkillId.RULETA_RUSA -> {
            drawCircle(Color(0xAA040207), s * 0.74f, c + Offset(1f, 2f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFF5D5358), Color(0xFF211B1E)), c, s * 0.82f), s * 0.74f, c)
            drawCircle(accent, s * 0.74f, c, style = Stroke(st * 0.95f))
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0 - 90.0)
                val hc = Offset(c.x + cos(a).toFloat() * s * 0.42f, c.y + sin(a).toFloat() * s * 0.42f)
                if (i == 0) {
                    drawCircle(Brush.radialGradient(listOf(hi, accent, Color(0xFF783B0A)), hc, s * 0.18f), s * 0.17f, hc)
                } else {
                    drawCircle(Color(0xFF0A0608), s * 0.17f, hc)
                    drawCircle(Color(0xFF4A4046), s * 0.17f, hc, style = Stroke(st * 0.22f))
                }
            }
            drawCircle(accent, s * 0.11f, c)
        }

        // 13. El Último: relámpago dorado esculpido con resplandor intenso
        SkillId.EL_ULTIMO -> {
            val bolt = Path().apply {
                moveTo(c.x + s * 0.22f, c.y - s * 0.86f)
                lineTo(c.x - s * 0.48f, c.y + s * 0.06f)
                lineTo(c.x + s * 0.02f, c.y + s * 0.06f)
                lineTo(c.x - s * 0.22f, c.y + s * 0.86f)
                lineTo(c.x + s * 0.48f, c.y - s * 0.08f)
                lineTo(c.x - s * 0.02f, c.y - s * 0.08f)
                close()
            }
            drawDropShadowPath(bolt)
            drawPath(bolt, Brush.linearGradient(listOf(hi, accent, Color(0xFF9C6608)), Offset(c.x, c.y - s), Offset(c.x, c.y + s)))
            drawPath(bolt, Color.White.copy(alpha = 0.8f), style = Stroke(st * 0.35f, join = StrokeJoin.Round))
        }

        // 14. Quién Da Más: tres cartas apiladas ascendentes coronadas por rombo dorado
        SkillId.QUIEN_DA_MAS -> {
            for (i in 0 until 3) {
                val hRect = s * (0.48f + i * 0.28f)
                val bx = c.x - s * 0.62f + i * s * 0.44f
                val by = c.y + s * 0.66f - hRect
                drawRoundRect(Color(0xAA040207), Offset(bx + 1f, by + 2f), Size(s * 0.36f, hRect), CornerRadius(4f, 4f))
                drawRoundRect(
                    Brush.verticalGradient(if (i == 2) listOf(hi, accent) else listOf(accent, core)),
                    Offset(bx, by), Size(s * 0.36f, hRect), CornerRadius(4f, 4f)
                )
                drawRoundRect(hi.copy(alpha = 0.72f), Offset(bx, by), Size(s * 0.36f, hRect), CornerRadius(4f, 4f), style = Stroke(st * 0.28f))
            }
            drawLine(hi, Offset(c.x - s * 0.74f, c.y + s * 0.68f), Offset(c.x + s * 0.74f, c.y + s * 0.68f), st * 0.75f, cap = StrokeCap.Round)
        }

        // 15. La Última Mentira: máscara teatral dual (verdad vs engaño)
        SkillId.LA_ULTIMA_MENTIRA -> {
            val mask = Path().apply {
                moveTo(c.x, c.y - s * 0.66f)
                cubicTo(c.x + s * 0.70f, c.y - s * 0.66f, c.x + s * 0.72f, c.y + s * 0.22f, c.x, c.y + s * 0.74f)
                cubicTo(c.x - s * 0.72f, c.y + s * 0.22f, c.x - s * 0.70f, c.y - s * 0.66f, c.x, c.y - s * 0.66f)
                close()
            }
            drawDropShadowPath(mask)
            drawPath(mask, Brush.horizontalGradient(listOf(Color(0xFF4285F4), Color(0xFF9C3FD9), Color(0xFFD6284F)), c.x - s * 0.6f, c.x + s * 0.6f))
            drawLine(hi, Offset(c.x, c.y - s * 0.62f), Offset(c.x, c.y + s * 0.68f), st * 0.36f)
            drawPath(mask, hi.copy(alpha = 0.85f), style = Stroke(st * 0.38f))
            drawCircle(Color(0xFF11071C), s * 0.13f, Offset(c.x - s * 0.26f, c.y - s * 0.16f))
            drawCircle(Color(0xFF11071C), s * 0.13f, Offset(c.x + s * 0.26f, c.y - s * 0.16f))
            drawArc(Color(0xFF11071C), 20f, 140f, false, Offset(c.x - s * 0.32f, c.y + s * 0.02f), Size(s * 0.64f, s * 0.32f), style = Stroke(st * 0.55f, cap = StrokeCap.Round))
        }

        // 16. Juicio Final: balanza real dorada con base esculpida y platillos nivelados
        SkillId.JUICIO_FINAL -> {
            drawLine(Color(0xFF281706), Offset(c.x, c.y - s * 0.72f), Offset(c.x, c.y + s * 0.62f), st * 1.4f, cap = StrokeCap.Round)
            drawLine(accent, Offset(c.x, c.y - s * 0.72f), Offset(c.x, c.y + s * 0.62f), st * 0.88f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.72f, c.y - s * 0.36f), Offset(c.x + s * 0.72f, c.y - s * 0.36f), st * 0.90f, cap = StrokeCap.Round)
            listOf(-s * 0.64f, s * 0.64f).forEach { ox ->
                drawLine(accent.copy(alpha = 0.8f), Offset(c.x + ox, c.y - s * 0.34f), Offset(c.x + ox - s * 0.18f, c.y + s * 0.06f), st * 0.3f)
                drawLine(accent.copy(alpha = 0.8f), Offset(c.x + ox, c.y - s * 0.34f), Offset(c.x + ox + s * 0.18f, c.y + s * 0.06f), st * 0.3f)
                drawArc(Brush.verticalGradient(listOf(hi, accent)), 0f, 180f, true, Offset(c.x + ox - s * 0.24f, c.y - s * 0.02f), Size(s * 0.48f, s * 0.34f))
            }
            drawCircle(hi, s * 0.11f, Offset(c.x, c.y - s * 0.68f))
            drawLine(accent, Offset(c.x - s * 0.40f, c.y + s * 0.64f), Offset(c.x + s * 0.40f, c.y + s * 0.64f), st * 1.15f, cap = StrokeCap.Round)
        }

        // 17. Domo Impenetrable: escudo rúnico de cristal turquesa con cruz luminosa
        SkillId.DOMO_IMPENETRABLE -> {
            val shield = Path().apply {
                moveTo(c.x, c.y - s * 0.82f)
                lineTo(c.x + s * 0.68f, c.y - s * 0.44f)
                cubicTo(c.x + s * 0.66f, c.y + s * 0.28f, c.x + s * 0.36f, c.y + s * 0.62f, c.x, c.y + s * 0.86f)
                cubicTo(c.x - s * 0.36f, c.y + s * 0.62f, c.x - s * 0.66f, c.y + s * 0.28f, c.x - s * 0.68f, c.y - s * 0.44f)
                close()
            }
            drawDropShadowPath(shield)
            drawPath(shield, Brush.verticalGradient(listOf(accent.copy(alpha = 0.68f), core.copy(alpha = 0.92f))))
            drawPath(shield, hi, style = Stroke(st * 0.95f, join = StrokeJoin.Round))
            drawLine(hi, Offset(c.x, c.y - s * 0.50f), Offset(c.x, c.y + s * 0.50f), st * 0.68f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.38f, c.y - s * 0.08f), Offset(c.x + s * 0.38f, c.y - s * 0.08f), st * 0.68f, cap = StrokeCap.Round)
        }

        // 18. Golpe en Cadena: tres eslabones voltaicos encendidos en diagonal ascendente
        SkillId.GOLPE_EN_CADENA -> {
            for (i in -1..1) {
                val ox = i * s * 0.40f
                val oy = -i * s * 0.22f
                val col = when (i) {
                    1 -> hi
                    0 -> accent
                    else -> Color(0xFFB83B2A)
                }
                rotate(-28f, pivot = Offset(c.x + ox, c.y + oy)) {
                    drawRoundRect(
                        Color(0xAA040207),
                        Offset(c.x + ox - s * 0.30f + 1f, c.y + oy - s * 0.18f + 2f),
                        Size(s * 0.60f, s * 0.36f),
                        CornerRadius(s * 0.18f, s * 0.18f),
                        style = Stroke(st * 1.1f)
                    )
                    drawRoundRect(
                        col,
                        Offset(c.x + ox - s * 0.30f, c.y + oy - s * 0.18f),
                        Size(s * 0.60f, s * 0.36f),
                        CornerRadius(s * 0.18f, s * 0.18f),
                        style = Stroke(st * 0.88f)
                    )
                }
            }
        }

        // 19. El Más Amado: corazón carmesí coronado con brillo real dorado
        SkillId.EL_MAS_AMADO -> {
            val heart = Path().apply {
                moveTo(c.x, c.y + s * 0.72f)
                cubicTo(c.x - s * 0.92f, c.y + s * 0.14f, c.x - s * 0.78f, c.y - s * 0.60f, c.x, c.y - s * 0.10f)
                cubicTo(c.x + s * 0.78f, c.y - s * 0.60f, c.x + s * 0.92f, c.y + s * 0.14f, c.x, c.y + s * 0.72f)
                close()
            }
            drawDropShadowPath(heart)
            drawPath(heart, Brush.radialGradient(listOf(hi, accent, Color(0xFF7D0D36)), Offset(c.x - s * 0.2f, c.y - s * 0.1f), s * 1.1f))
            drawPath(heart, hi.copy(alpha = 0.7f), style = Stroke(st * 0.32f))
            // Miniature golden crown above heart
            val crown = Path().apply {
                moveTo(c.x - s * 0.34f, c.y - s * 0.42f)
                lineTo(c.x - s * 0.40f, c.y - s * 0.72f)
                lineTo(c.x - s * 0.16f, c.y - s * 0.56f)
                lineTo(c.x, c.y - s * 0.82f)
                lineTo(c.x + s * 0.16f, c.y - s * 0.56f)
                lineTo(c.x + s * 0.40f, c.y - s * 0.72f)
                lineTo(c.x + s * 0.34f, c.y - s * 0.42f)
                close()
            }
            drawPath(crown, Color(0xFFFFD866))
        }

        // 20. Mala Fortuna: nube sombría de tormenta + rayo maldito afilado
        SkillId.MALA_FORTUNA -> {
            val bolt = Path().apply {
                moveTo(c.x + s * 0.10f, c.y + s * 0.08f)
                lineTo(c.x - s * 0.22f, c.y + s * 0.48f)
                lineTo(c.x + s * 0.08f, c.y + s * 0.48f)
                lineTo(c.x - s * 0.10f, c.y + s * 0.86f)
            }
            drawPath(bolt, Color(0xFF1A062E), style = Stroke(st * 1.4f, cap = StrokeCap.Round))
            drawPath(bolt, hi, style = Stroke(st * 0.85f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF281242), s * 0.34f, Offset(c.x - s * 0.32f, c.y - s * 0.16f))
            drawCircle(Color(0xFF3E1C66), s * 0.42f, Offset(c.x + s * 0.12f, c.y - s * 0.28f))
            drawCircle(Color(0xFF281242), s * 0.32f, Offset(c.x + s * 0.36f, c.y - s * 0.14f))
            drawRoundRect(
                Brush.verticalGradient(listOf(accent, Color(0xFF240B42))),
                Offset(c.x - s * 0.66f, c.y - s * 0.22f),
                Size(s * 1.32f, s * 0.42f),
                CornerRadius(s * 0.21f, s * 0.21f)
            )
        }

        // 21. Cadenas Perpetuas: candado pesado de hierro forjado y grillete metálico
        SkillId.CADENAS_PERPETUAS -> {
            drawArc(hi, 180f, 180f, false, Offset(c.x - s * 0.34f, c.y - s * 0.72f), Size(s * 0.68f, s * 0.72f), style = Stroke(st * 1.15f, cap = StrokeCap.Round))
            val body = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = c.x - s * 0.50f, top = c.y - s * 0.22f,
                        right = c.x + s * 0.50f, bottom = c.y + s * 0.66f,
                        radiusX = s * 0.14f, radiusY = s * 0.14f
                    )
                )
            }
            drawDropShadowPath(body)
            drawPath(body, Brush.verticalGradient(listOf(Color(0xFF7D7268), Color(0xFF2B2622))))
            drawPath(body, accent, style = Stroke(st * 0.48f))
            drawCircle(Color(0xFF0A0806), s * 0.14f, Offset(c.x, c.y + s * 0.14f))
            drawLine(Color(0xFF0A0806), Offset(c.x, c.y + s * 0.20f), Offset(c.x, c.y + s * 0.42f), st * 0.85f, cap = StrokeCap.Round)
        }

        // 22. Equilibrio Perfecto: disco Yin-Yang esmeralda y oro esculpido
        SkillId.EQUILIBRIO_PERFECTO -> {
            drawCircle(Color(0xAA040207), s * 0.74f, c + Offset(1f, 2f))
            drawArc(Color(0xFF0A241E), 90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(hi, -90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawCircle(hi, s * 0.36f, Offset(c.x, c.y - s * 0.36f))
            drawCircle(Color(0xFF0A241E), s * 0.36f, Offset(c.x, c.y + s * 0.36f))
            drawCircle(Color(0xFF0A241E), s * 0.11f, Offset(c.x, c.y - s * 0.36f))
            drawCircle(hi, s * 0.11f, Offset(c.x, c.y + s * 0.36f))
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 0.85f))
        }

        // 23. Epidemia: núcleo bio-arcano con 6 esporas radiales en relieve
        SkillId.EPIDEMIA -> {
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0)
                val end = Offset(c.x + cos(a).toFloat() * s * 0.74f, c.y + sin(a).toFloat() * s * 0.74f)
                drawLine(Color(0xFF142407), c, end, st * 1.15f, cap = StrokeCap.Round)
                drawLine(accent, c, end, st * 0.65f, cap = StrokeCap.Round)
                drawCircle(hi, s * 0.15f, end)
                drawCircle(Color(0xFF28420C), s * 0.15f, end, style = Stroke(st * 0.25f))
            }
            drawCircle(Color(0xAA040207), s * 0.36f, c + Offset(1f, 2f))
            drawCircle(Brush.radialGradient(listOf(hi, accent, Color(0xFF1F3809)), c - Offset(s * 0.08f, s * 0.08f), s * 0.45f), s * 0.36f, c)
            drawCircle(Color(0xFF1A2E08), s * 0.14f, c)
        }

        // 24. Sacrificio: reloj de arena carmesí atravesado por daga ritual dorada
        SkillId.SACRIFICIO -> {
            val hw = s * 0.44f
            val hh = s * 0.56f
            val glass = Path().apply {
                moveTo(c.x - hw, c.y - hh)
                lineTo(c.x + hw, c.y - hh)
                lineTo(c.x + s * 0.08f, c.y)
                lineTo(c.x + hw, c.y + hh)
                lineTo(c.x - hw, c.y + hh)
                lineTo(c.x - s * 0.08f, c.y)
                close()
            }
            drawDropShadowPath(glass)
            drawPath(glass, Brush.verticalGradient(listOf(Color(0xFF420814), Color(0xFF8C142B), Color(0xFF2B050D))))
            drawPath(glass, hi, style = Stroke(st * 0.70f, join = StrokeJoin.Round))
            // Arena / sangre cayendo hacia abajo
            drawLine(accent, Offset(c.x, c.y - hh * 0.45f), Offset(c.x, c.y + hh * 0.78f), st * 0.75f, cap = StrokeCap.Round)
            // Daga dorada ritual cruzando en diagonal
            val bladeStart = Offset(c.x - s * 0.68f, c.y + s * 0.52f)
            val bladeEnd = Offset(c.x + s * 0.68f, c.y - s * 0.52f)
            drawLine(Color(0xFF1A050A), bladeStart, bladeEnd, st * 1.15f, cap = StrokeCap.Round)
            drawLine(hi, bladeStart, bladeEnd, st * 0.58f, cap = StrokeCap.Round)
            drawCircle(accent, s * 0.16f, c)
            drawCircle(hi, s * 0.06f, c)
        }
    }
}
