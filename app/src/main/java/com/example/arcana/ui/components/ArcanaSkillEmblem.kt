package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.arcana.data.SkillId
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.ArcaneViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Emblema ilustrado con volumen 3D para las 23 habilidades oficiales de ARCANA.
 * Legible tanto en miniaturas (catálogo, notificaciones, ruleta) como ampliado en vista previa.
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(cx, cy) * 0.94f
            val p = pulse.value

            // Outer activation glow ring
            if (p > 0.01f) {
                drawCircle(
                    color = palette.accent.copy(alpha = 0.58f * p),
                    radius = r * (1.02f + (1f - p) * 0.24f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (r * 0.14f) * p + 1f)
                )
            }

            // Grounded rim shadow
            drawCircle(
                color = Color(0xAA050208),
                radius = r,
                center = Offset(cx, cy + r * 0.07f)
            )

            // Beveled dark arcane medallion background
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.core, palette.dark, Color(0xFF0E0814)),
                    center = Offset(cx - r * 0.25f, cy - r * 0.28f),
                    radius = r * 1.35f
                ),
                radius = r * 0.96f,
                center = Offset(cx, cy)
            )

            // Metallic sculpted rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF3C8), palette.accent, Color(0xFF473018)),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                ),
                radius = r * 0.94f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.11f).coerceAtLeast(1.8f))
            )

            // Top glass specular crescent
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                size = Size(r * 1.56f, r * 1.56f),
                style = Stroke(width = (r * 0.09f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
            )

            // Distinct thematic illustration for each of the 23 skills
            drawSkillGlyph(skillId, Offset(cx, cy), r * 0.62f, palette.accent, palette.highlight)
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
    SkillId.VINCULO_DE_SANGRE -> EmblemPalette(Color(0xFF7D1325), Color(0xFF2B0710), Color(0xFFFF4666), Color(0xFFFFD0D8))
    SkillId.BUSQUEDA_COLORIDA -> EmblemPalette(Color(0xFF2E3B6E), Color(0xFF141830), Color(0xFFFFD464), Color(0xFFFFFFFF))
    SkillId.ROTACION_DE_MAZOS -> EmblemPalette(Color(0xFF1E4C5E), Color(0xFF0B222C), Color(0xFF5AE4FF), Color(0xFFE0FBFF))
    SkillId.DIVIDE_Y_VENCERAS -> EmblemPalette(Color(0xFF5A2E14), Color(0xFF241006), Color(0xFFFFA74A), Color(0xFFFFECD2))
    SkillId.OJO_DE_SENU -> EmblemPalette(Color(0xFF1F3E6E), Color(0xFF0C1830), Color(0xFF73C4FF), Color(0xFFFFE599))
    SkillId.BAJO_CERO -> EmblemPalette(Color(0xFF1E5778), Color(0xFF0B2436), Color(0xFF9BE7FF), Color(0xFFFFFFFF))
    SkillId.MALA_SELECCION -> EmblemPalette(Color(0xFF5B1B4B), Color(0xFF220A1E), Color(0xFFFF79C6), Color(0xFFFFD8F0))
    SkillId.COLOR_PROHIBIDO -> EmblemPalette(Color(0xFF6B141E), Color(0xFF29060B), Color(0xFFFF5E6C), Color(0xFFFFE082))
    SkillId.MEZCLA_IMPERFECTA -> EmblemPalette(Color(0xFF42276E), Color(0xFF180E2B), Color(0xFFC18CFF), Color(0xFFF3E6FF))
    SkillId.DALTONISMO_GLOBAL -> EmblemPalette(Color(0xFF41414B), Color(0xFF18181D), Color(0xFFE0E0E8), Color(0xFFFFE38A))
    SkillId.MALDICION_DEL_MENDIGO -> EmblemPalette(Color(0xFF4F3B1F), Color(0xFF20160A), Color(0xFFD6A856), Color(0xFFFFF1CE))
    SkillId.RULETA_RUSA -> EmblemPalette(Color(0xFF5E1717), Color(0xFF210707), Color(0xFFFFB74D), Color(0xFFFF6E6E))
    SkillId.EL_ULTIMO -> EmblemPalette(Color(0xFF6E4B0D), Color(0xFF2B1C04), Color(0xFFFFD95E), Color(0xFFFFFFFF))
    SkillId.QUIEN_DA_MAS -> EmblemPalette(Color(0xFF1F5432), Color(0xFF0A2414), Color(0xFF6EF09A), Color(0xFFFFE88C))
    SkillId.LA_ULTIMA_MENTIRA -> EmblemPalette(Color(0xFF3E225B), Color(0xFF180B26), Color(0xFFCA8AFF), Color(0xFFFFDF8A))
    SkillId.JUICIO_FINAL -> EmblemPalette(Color(0xFF5B3B12), Color(0xFF241405), Color(0xFFFFCA5A), Color(0xFFFFFFFF))
    SkillId.DOMO_IMPENETRABLE -> EmblemPalette(Color(0xFF1D4F5C), Color(0xFF092028), Color(0xFF7CF2E6), Color(0xFFFFFFFF))
    SkillId.GOLPE_EN_CADENA -> EmblemPalette(Color(0xFF6E2118), Color(0xFF280B08), Color(0xFFFF7D47), Color(0xFFFFE29C))
    SkillId.EL_MAS_AMADO -> EmblemPalette(Color(0xFF6B2243), Color(0xFF2A0A19), Color(0xFFFF88B8), Color(0xFFFFE88A))
    SkillId.MALA_FORTUNA -> EmblemPalette(Color(0xFF311B4F), Color(0xFF110820), Color(0xFFB36CFF), Color(0xFFFF6B8A))
    SkillId.CADENAS_PERPETUAS -> EmblemPalette(Color(0xFF3D3936), Color(0xFF171514), Color(0xFFD2C7B8), Color(0xFFFFFFFF))
    SkillId.EQUILIBRIO_PERFECTO -> EmblemPalette(Color(0xFF1E5248), Color(0xFF09211D), Color(0xFF69F0D2), Color(0xFFFFE6A1))
    SkillId.EPIDEMIA -> EmblemPalette(Color(0xFF35591C), Color(0xFF132209), Color(0xFFA8F05A), Color(0xFFE9FFB8))
}

private fun DrawScope.drawSkillGlyph(
    skillId: SkillId,
    c: Offset,
    s: Float,
    accent: Color,
    hi: Color
) {
    val st = (s * 0.16f).coerceAtLeast(1.8f)
    when (skillId) {
        SkillId.VINCULO_DE_SANGRE -> {
            // Twin blood drops bridged by a crimson lasso arc
            drawArc(accent, 190f, 160f, false, Offset(c.x - s * 0.72f, c.y - s * 0.45f), Size(s * 1.44f, s * 0.9f), style = Stroke(st, cap = StrokeCap.Round))
            listOf(-s * 0.46f, s * 0.46f).forEach { ox ->
                val drop = Path().apply {
                    moveTo(c.x + ox, c.y - s * 0.25f)
                    quadraticTo(c.x + ox + s * 0.30f, c.y + s * 0.28f, c.x + ox, c.y + s * 0.50f)
                    quadraticTo(c.x + ox - s * 0.30f, c.y + s * 0.28f, c.x + ox, c.y - s * 0.25f)
                    close()
                }
                drawPath(drop, accent)
                drawCircle(hi.copy(alpha = 0.75f), s * 0.08f, Offset(c.x + ox - s * 0.08f, c.y + s * 0.22f))
            }
        }
        SkillId.BUSQUEDA_COLORIDA -> {
            // 4-color glowing lens + golden handle
            val lr = s * 0.52f
            val lc = Offset(c.x - s * 0.12f, c.y - s * 0.12f)
            val cols = listOf(Color(0xFFE63946), Color(0xFF3A86FF), Color(0xFFFFBE0B), Color(0xFF2EC4B6))
            cols.forEachIndexed { i, col ->
                drawArc(col, i * 90f, 90f, true, Offset(lc.x - lr, lc.y - lr), Size(lr * 2f, lr * 2f))
            }
            drawCircle(accent, lr, lc, style = Stroke(st * 1.1f))
            drawLine(accent, Offset(lc.x + lr * 0.68f, lc.y + lr * 0.68f), Offset(c.x + s * 0.78f, c.y + s * 0.78f), st * 1.6f, cap = StrokeCap.Round)
            drawCircle(hi.copy(alpha = 0.7f), lr * 0.22f, Offset(lc.x - lr * 0.28f, lc.y - lr * 0.28f))
        }
        SkillId.ROTACION_DE_MAZOS -> {
            // Dual orbiting cards with curved swap arcs
            drawArc(accent, 210f, 115f, false, Offset(c.x - s * 0.78f, c.y - s * 0.78f), Size(s * 1.56f, s * 1.56f), style = Stroke(st, cap = StrokeCap.Round))
            drawArc(hi, 30f, 115f, false, Offset(c.x - s * 0.78f, c.y - s * 0.78f), Size(s * 1.56f, s * 1.56f), style = Stroke(st, cap = StrokeCap.Round))
            drawRoundRect(accent, Offset(c.x - s * 0.38f, c.y - s * 0.42f), Size(s * 0.48f, s * 0.68f), CornerRadius(3f, 3f))
            drawRoundRect(hi, Offset(c.x - s * 0.08f, c.y - s * 0.24f), Size(s * 0.48f, s * 0.68f), CornerRadius(3f, 3f))
        }
        SkillId.DIVIDE_Y_VENCERAS -> {
            // Cleanly split card with diagonal slash spark
            drawRoundRect(accent, Offset(c.x - s * 0.62f, c.y - s * 0.56f), Size(s * 0.52f, s * 0.92f), CornerRadius(3f, 3f))
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(c.x + s * 0.12f, c.y - s * 0.38f), Size(s * 0.52f, s * 0.92f), CornerRadius(3f, 3f))
            drawLine(hi, Offset(c.x - s * 0.15f, c.y - s * 0.82f), Offset(c.x + s * 0.18f, c.y + s * 0.82f), st * 1.15f, cap = StrokeCap.Round)
        }
        SkillId.OJO_DE_SENU -> {
            // Mystic all-seeing eye
            val eye = Path().apply {
                moveTo(c.x - s * 0.88f, c.y)
                quadraticTo(c.x, c.y - s * 0.66f, c.x + s * 0.88f, c.y)
                quadraticTo(c.x, c.y + s * 0.66f, c.x - s * 0.88f, c.y)
                close()
            }
            drawPath(eye, accent.copy(alpha = 0.32f))
            drawPath(eye, accent, style = Stroke(st))
            drawCircle(hi, s * 0.32f, c)
            drawCircle(Color(0xFF0B1426), s * 0.14f, c)
            drawCircle(Color.White, s * 0.06f, Offset(c.x - s * 0.08f, c.y - s * 0.08f))
        }
        SkillId.BAJO_CERO -> {
            // 6-point crystalline snowflake
            for (i in 0 until 3) {
                rotate(degrees = i * 60f, pivot = c) {
                    drawLine(accent, Offset(c.x, c.y - s * 0.82f), Offset(c.x, c.y + s * 0.82f), st * 0.95f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x - s * 0.22f, c.y - s * 0.50f), Offset(c.x, c.y - s * 0.32f), st * 0.65f, cap = StrokeCap.Round)
                    drawLine(hi, Offset(c.x + s * 0.22f, c.y - s * 0.50f), Offset(c.x, c.y - s * 0.32f), st * 0.65f, cap = StrokeCap.Round)
                }
            }
            drawCircle(hi, s * 0.18f, c)
        }
        SkillId.MALA_SELECCION -> {
            // Three fanned cards with warning X over center card
            listOf(-18f, 0f, 18f).forEachIndexed { idx, deg ->
                rotate(deg, pivot = Offset(c.x, c.y + s * 0.55f)) {
                    drawRoundRect(
                        color = if (idx == 1) accent else Color(0xFF42284E),
                        topLeft = Offset(c.x - s * 0.24f, c.y - s * 0.58f),
                        size = Size(s * 0.48f, s * 0.84f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
            }
            drawLine(hi, Offset(c.x - s * 0.26f, c.y - s * 0.26f), Offset(c.x + s * 0.26f, c.y + s * 0.26f), st, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x + s * 0.26f, c.y - s * 0.26f), Offset(c.x - s * 0.26f, c.y + s * 0.26f), st, cap = StrokeCap.Round)
        }
        SkillId.COLOR_PROHIBIDO -> {
            // Four mini dots sealed by bold diagonal prohibition ring
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 1.25f))
            drawLine(accent, Offset(c.x - s * 0.48f, c.y + s * 0.48f), Offset(c.x + s * 0.48f, c.y - s * 0.48f), st * 1.25f, cap = StrokeCap.Round)
            drawCircle(hi.copy(alpha = 0.65f), s * 0.14f, Offset(c.x - s * 0.22f, c.y - s * 0.22f))
        }
        SkillId.MEZCLA_IMPERFECTA -> {
            // Chaotic crisscrossing arrows
            drawLine(accent, Offset(c.x - s * 0.70f, c.y - s * 0.32f), Offset(c.x + s * 0.70f, c.y + s * 0.32f), st * 1.1f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.70f, c.y + s * 0.32f), Offset(c.x + s * 0.70f, c.y - s * 0.32f), st * 1.1f, cap = StrokeCap.Round)
            drawCircle(accent, s * 0.18f, Offset(c.x + s * 0.66f, c.y + s * 0.32f))
            drawCircle(hi, s * 0.18f, Offset(c.x + s * 0.66f, c.y - s * 0.32f))
        }
        SkillId.DALTONISMO_GLOBAL -> {
            // Half-monochrome / half-gold prism sphere
            drawArc(Color(0xFF8C8C96), 90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawArc(hi, -90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 0.9f))
        }
        SkillId.MALDICION_DEL_MENDIGO -> {
            // Open palm bowl with glowing coin/card drop
            drawArc(accent, 15f, 150f, false, Offset(c.x - s * 0.74f, c.y - s * 0.05f), Size(s * 1.48f, s * 0.78f), style = Stroke(st * 1.25f, cap = StrokeCap.Round))
            drawCircle(hi, s * 0.28f, Offset(c.x, c.y - s * 0.28f))
            drawCircle(accent, s * 0.16f, Offset(c.x, c.y - s * 0.28f))
        }
        SkillId.RULETA_RUSA -> {
            // 6-chamber revolver cylinder
            drawCircle(accent, s * 0.74f, c, style = Stroke(st))
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0)
                val hc = Offset(c.x + cos(a).toFloat() * s * 0.42f, c.y + sin(a).toFloat() * s * 0.42f)
                drawCircle(if (i == 0) hi else Color(0xFF150909), s * 0.16f, hc)
            }
            drawCircle(accent, s * 0.12f, c)
        }
        SkillId.EL_ULTIMO -> {
            // Radiant golden lightning bolt
            val bolt = Path().apply {
                moveTo(c.x + s * 0.18f, c.y - s * 0.85f)
                lineTo(c.x - s * 0.44f, c.y + s * 0.06f)
                lineTo(c.x + s * 0.04f, c.y + s * 0.06f)
                lineTo(c.x - s * 0.18f, c.y + s * 0.85f)
                lineTo(c.x + s * 0.46f, c.y - s * 0.08f)
                lineTo(c.x - s * 0.02f, c.y - s * 0.08f)
                close()
            }
            drawPath(bolt, accent)
            drawPath(bolt, hi, style = Stroke(st * 0.45f))
        }
        SkillId.QUIEN_DA_MAS -> {
            // Stacked rising cards / bid steps
            for (i in 0 until 3) {
                val hRect = s * (0.45f + i * 0.30f)
                val bx = c.x - s * 0.62f + i * s * 0.46f
                drawRoundRect(
                    color = if (i == 2) hi else accent,
                    topLeft = Offset(bx, c.y + s * 0.65f - hRect),
                    size = Size(s * 0.34f, hRect),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
        SkillId.LA_ULTIMA_MENTIRA -> {
            // Twin theatrical mask silhouette
            drawOval(accent, Offset(c.x - s * 0.66f, c.y - s * 0.60f), Size(s * 1.32f, s * 1.15f))
            drawArc(Color(0xFF1A0A26), 20f, 140f, false, Offset(c.x - s * 0.34f, c.y - s * 0.02f), Size(s * 0.68f, s * 0.34f), style = Stroke(st * 0.85f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF1A0A26), s * 0.11f, Offset(c.x - s * 0.24f, c.y - s * 0.18f))
            drawCircle(Color(0xFF1A0A26), s * 0.11f, Offset(c.x + s * 0.24f, c.y - s * 0.18f))
            drawCircle(hi, s * 0.08f, Offset(c.x - s * 0.24f, c.y - s * 0.20f))
        }
        SkillId.JUICIO_FINAL -> {
            // Golden scales of justice
            drawLine(accent, Offset(c.x, c.y - s * 0.72f), Offset(c.x, c.y + s * 0.62f), st, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.72f, c.y - s * 0.36f), Offset(c.x + s * 0.72f, c.y - s * 0.36f), st, cap = StrokeCap.Round)
            drawArc(accent, 0f, 180f, true, Offset(c.x - s * 0.86f, c.y - s * 0.05f), Size(s * 0.44f, s * 0.36f))
            drawArc(accent, 0f, 180f, true, Offset(c.x + s * 0.42f, c.y - s * 0.05f), Size(s * 0.44f, s * 0.36f))
            drawLine(accent, Offset(c.x - s * 0.38f, c.y + s * 0.64f), Offset(c.x + s * 0.38f, c.y + s * 0.64f), st * 1.1f, cap = StrokeCap.Round)
        }
        SkillId.DOMO_IMPENETRABLE -> {
            // Luminous crystal shield dome
            val shield = Path().apply {
                moveTo(c.x, c.y - s * 0.80f)
                lineTo(c.x + s * 0.66f, c.y - s * 0.44f)
                quadraticTo(c.x + s * 0.62f, c.y + s * 0.42f, c.x, c.y + s * 0.84f)
                quadraticTo(c.x - s * 0.62f, c.y + s * 0.42f, c.x - s * 0.66f, c.y - s * 0.44f)
                close()
            }
            drawPath(shield, accent.copy(alpha = 0.42f))
            drawPath(shield, accent, style = Stroke(st * 1.05f))
            drawLine(hi, Offset(c.x, c.y - s * 0.48f), Offset(c.x, c.y + s * 0.48f), st * 0.8f, cap = StrokeCap.Round)
            drawLine(hi, Offset(c.x - s * 0.36f, c.y - s * 0.06f), Offset(c.x + s * 0.36f, c.y - s * 0.06f), st * 0.8f, cap = StrokeCap.Round)
        }
        SkillId.GOLPE_EN_CADENA -> {
            // Three escalating lightning-strike links
            for (i in -1..1) {
                val ox = i * s * 0.42f
                val oy = -i * s * 0.22f
                drawCircle(if (i == 1) hi else accent, s * 0.28f, Offset(c.x + ox, c.y + oy), style = Stroke(st))
            }
        }
        SkillId.EL_MAS_AMADO -> {
            // Radiant heart crowned with golden gleam
            val heart = Path().apply {
                moveTo(c.x, c.y + s * 0.66f)
                cubicTo(c.x - s * 0.90f, c.y + s * 0.06f, c.x - s * 0.72f, c.y - s * 0.72f, c.x, c.y - s * 0.20f)
                cubicTo(c.x + s * 0.72f, c.y - s * 0.72f, c.x + s * 0.90f, c.y + s * 0.06f, c.x, c.y + s * 0.66f)
                close()
            }
            drawPath(heart, accent)
            drawCircle(hi, s * 0.14f, Offset(c.x - s * 0.28f, c.y - s * 0.24f))
        }
        SkillId.MALA_FORTUNA -> {
            // Storm cloud + jagged violet curse bolt
            drawCircle(accent, s * 0.36f, Offset(c.x - s * 0.28f, c.y - s * 0.18f))
            drawCircle(accent, s * 0.42f, Offset(c.x + s * 0.16f, c.y - s * 0.26f))
            drawRoundRect(accent, Offset(c.x - s * 0.62f, c.y - s * 0.20f), Size(s * 1.24f, s * 0.44f), CornerRadius(10f, 10f))
            val bolt = Path().apply {
                moveTo(c.x + s * 0.06f, c.y + s * 0.16f)
                lineTo(c.x - s * 0.20f, c.y + s * 0.50f)
                lineTo(c.x + s * 0.08f, c.y + s * 0.50f)
                lineTo(c.x - s * 0.08f, c.y + s * 0.84f)
            }
            drawPath(bolt, hi, style = Stroke(st * 0.95f, cap = StrokeCap.Round))
        }
        SkillId.CADENAS_PERPETUAS -> {
            // Interlocked iron chain + padlock shackle
            drawOval(accent, Offset(c.x - s * 0.66f, c.y - s * 0.54f), Size(s * 0.78f, s * 0.46f), style = Stroke(st))
            drawOval(hi, Offset(c.x - s * 0.12f, c.y + s * 0.08f), Size(s * 0.78f, s * 0.46f), style = Stroke(st))
            drawLine(hi, Offset(c.x - s * 0.18f, c.y - s * 0.18f), Offset(c.x + s * 0.18f, c.y + s * 0.18f), st * 1.2f, cap = StrokeCap.Round)
        }
        SkillId.EQUILIBRIO_PERFECTO -> {
            // Harmonious Yin-Yang balance disc
            drawCircle(accent, s * 0.72f, c, style = Stroke(st * 0.95f))
            drawArc(hi, -90f, 180f, true, Offset(c.x - s * 0.72f, c.y - s * 0.72f), Size(s * 1.44f, s * 1.44f))
            drawCircle(hi, s * 0.36f, Offset(c.x, c.y - s * 0.36f))
            drawCircle(Color(0xFF0E211D), s * 0.36f, Offset(c.x, c.y + s * 0.36f))
            drawCircle(Color(0xFF0E211D), s * 0.11f, Offset(c.x, c.y - s * 0.36f))
            drawCircle(hi, s * 0.11f, Offset(c.x, c.y + s * 0.36f))
        }
        SkillId.EPIDEMIA -> {
            // Bio-arcane radiating spores
            drawCircle(accent, s * 0.34f, c)
            for (i in 0 until 6) {
                val a = Math.toRadians(i * 60.0)
                val end = Offset(c.x + cos(a).toFloat() * s * 0.76f, c.y + sin(a).toFloat() * s * 0.76f)
                drawLine(accent, c, end, st * 0.72f, cap = StrokeCap.Round)
                drawCircle(hi, s * 0.14f, end)
            }
        }
    }
}
