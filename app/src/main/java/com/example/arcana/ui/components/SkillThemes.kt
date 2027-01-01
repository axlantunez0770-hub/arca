package com.example.arcana.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.arcana.data.SkillId
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SkillVisualTheme(
    val primary: Color,
    val secondary: Color,
    val motifLabel: String
)

fun skillVisualTheme(skillId: SkillId?): SkillVisualTheme = when (skillId) {
    SkillId.VINCULO_DE_SANGRE -> SkillVisualTheme(Color(0xFFE02B4A), Color(0xFF6B091D), "Pacto Carmesí")
    SkillId.BUSQUEDA_COLORIDA -> SkillVisualTheme(Color(0xFFFF4D5A), Color(0xFFF3CF7A), "Lupa Cromática")
    SkillId.ROTACION_DE_MAZOS -> SkillVisualTheme(Color(0xFF7B5CFF), Color(0xFF39C5FF), "Vórtice de Manos")
    SkillId.DIVIDE_Y_VENCERAS -> SkillVisualTheme(Color(0xFF2EC46B), Color(0xFF0E4D2B), "Corte Esmeralda")
    SkillId.OJO_DE_SENU -> SkillVisualTheme(Color(0xFFD6A94F), Color(0xFF6E35B8), "Ojo del Águila")
    SkillId.BAJO_CERO -> SkillVisualTheme(Color(0xFF5CE1FF), Color(0xFF145687), "Tormenta Glacial")
    SkillId.MALA_SELECCION -> SkillVisualTheme(Color(0xFFFF6D3F), Color(0xFF5A1633), "Oráculo Oculto")
    SkillId.COLOR_PROHIBIDO -> SkillVisualTheme(Color(0xFFFF475A), Color(0xFF1A0D12), "Negro · +2")
    SkillId.MEZCLA_IMPERFECTA -> SkillVisualTheme(Color(0xFFB388FF), Color(0xFF4E2A84), "Caos Arcano")
    SkillId.DALTONISMO_GLOBAL -> SkillVisualTheme(Color(0xFFFFD659), Color(0xFF5CA2FF), "Prisma Total")
    SkillId.MALDICION_DEL_MENDIGO -> SkillVisualTheme(Color(0xFFE5A93B), Color(0xFF4F3410), "Limo Errante")
    SkillId.RULETA_RUSA -> SkillVisualTheme(Color(0xFF4A90FF), Color(0xFFD9304F), "Tambor Fatal")
    SkillId.EL_ULTIMO -> SkillVisualTheme(Color(0xFFFF8F3F), Color(0xFF6B2608), "Eco Final")
    SkillId.QUIEN_DA_MAS -> SkillVisualTheme(Color(0xFFF5C542), Color(0xFF704C06), "Balanza Dorada")
    SkillId.LA_ULTIMA_MENTIRA -> SkillVisualTheme(Color(0xFF3E84F7), Color(0xFF16254A), "Máscara Doble")
    SkillId.JUICIO_FINAL -> SkillVisualTheme(Color(0xFFF3CF7A), Color(0xFFD9304F), "Veredicto Negro")
    SkillId.DOMO_IMPENETRABLE -> SkillVisualTheme(Color(0xFF4BE0B8), Color(0xFF135E53), "Égida Rúnica")
    SkillId.GOLPE_EN_CADENA -> SkillVisualTheme(Color(0xFFFF4A6E), Color(0xFF4D113A), "Cadena Voltaica")
    SkillId.EL_MAS_AMADO -> SkillVisualTheme(Color(0xFFFF5982), Color(0xFF8C1642), "Corazones del Favor")
    SkillId.MALA_FORTUNA -> SkillVisualTheme(Color(0xFF9C5EC4), Color(0xFF2B133A), "Tormenta Sombría")
    SkillId.CADENAS_PERPETUAS -> SkillVisualTheme(Color(0xFFB5A996), Color(0xFF322C26), "Grilletes de Hierro")
    SkillId.EQUILIBRIO_PERFECTO -> SkillVisualTheme(Color(0xFFE0BA63), Color(0xFF45361A), "Balanza del Destino")
    SkillId.EPIDEMIA -> SkillVisualTheme(Color(0xFFC47A2B), Color(0xFF38160F), "Plaga del Grimorio")
    SkillId.SACRIFICIO -> SkillVisualTheme(Color(0xFFD6324B), Color(0xFF2B0912), "Altar del Sacrificio")
    null -> SkillVisualTheme(AntiqueGold, ObsidianCardBorder, "Arcano")
}

private fun DrawScope.drawHeart(center: Offset, size: Float, color: Color, strokeOnly: Boolean = false) {
    val path = Path().apply {
        moveTo(center.x, center.y + size * 0.65f)
        cubicTo(
            center.x - size * 1.15f, center.y - size * 0.05f,
            center.x - size * 0.65f, center.y - size * 0.95f,
            center.x, center.y - size * 0.30f
        )
        cubicTo(
            center.x + size * 0.65f, center.y - size * 0.95f,
            center.x + size * 1.15f, center.y - size * 0.05f,
            center.x, center.y + size * 0.65f
        )
        close()
    }
    if (strokeOnly) {
        drawPath(path, color, style = Stroke(width = (size * 0.14f).coerceAtLeast(1.4f)))
    } else {
        drawPath(path, color)
    }
}

/**
 * 20 animaciones temáticas completamente distintas, oscuras y elegantes,
 * con identidad visual propia para cada habilidad.
 */
@Composable
fun SkillThematicAnimation(
    skillId: SkillId?,
    modifier: Modifier = Modifier
) {
    val theme = skillVisualTheme(skillId)
    val inf = rememberInfiniteTransition(label = "skill_anim_${skillId?.name ?: "none"}")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
        label = "skill_t"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "skill_pulse"
    )
    val fourColors = listOf(CardRedSurface, CardBlueSurface, CardGreenSurface, CardYellowSurface)

    Canvas(modifier = modifier.fillMaxSize()) {
        val c = center
        val r = size.minDimension * 0.42f
        val strokeThin = (r * 0.05f).coerceAtLeast(1.5f)
        val strokeMed = (r * 0.082f).coerceAtLeast(2.2f)

        when (skillId) {
            // 1. Vínculo de Sangre: doble hélice de ADN y venas carmesíes entrelazadas pulsantes
            SkillId.VINCULO_DE_SANGRE -> {
                val halfH = r * 0.78f
                val amp = r * 0.40f
                val phase = (t * 2f * PI).toFloat()
                val strandA = Path()
                val strandB = Path()
                drawCircle(theme.primary.copy(alpha = 0.18f * pulse), r * 0.90f, c)
                val segs = 22
                for (i in 0..segs) {
                    val u = i.toFloat() / segs
                    val y = c.y - halfH + u * (halfH * 2f)
                    val wave = sin(u * PI * 2.4f - phase).toFloat() * amp
                    if (i == 0) {
                        strandA.moveTo(c.x + wave, y)
                        strandB.moveTo(c.x - wave, y)
                    } else {
                        strandA.lineTo(c.x + wave, y)
                        strandB.lineTo(c.x - wave, y)
                    }
                }
                for (k in 1..6) {
                    val u = k / 7f
                    val y = c.y - halfH + u * (halfH * 2f)
                    val wave = sin(u * PI * 2.4f - phase).toFloat() * amp
                    drawLine(
                        color = Color(0xFFFFB0BD).copy(alpha = 0.65f + 0.25f * pulse),
                        start = Offset(c.x - wave, y),
                        end = Offset(c.x + wave, y),
                        strokeWidth = strokeThin * 1.1f,
                        cap = StrokeCap.Round
                    )
                }
                drawPath(strandA, Color(0xFF280610), style = Stroke(strokeMed * 1.45f, cap = StrokeCap.Round))
                drawPath(strandB, Color(0xFF280610), style = Stroke(strokeMed * 1.45f, cap = StrokeCap.Round))
                drawPath(strandA, theme.primary, style = Stroke(strokeMed, cap = StrokeCap.Round))
                drawPath(strandB, Color(0xFFFF6B88), style = Stroke(strokeMed, cap = StrokeCap.Round))
                drawLine(theme.primary.copy(alpha = 0.72f), Offset(c.x - amp * 0.4f, c.y - halfH * 0.55f), Offset(c.x - r * 0.78f, c.y - halfH * 0.85f), strokeThin, cap = StrokeCap.Round)
                drawLine(theme.primary.copy(alpha = 0.72f), Offset(c.x + amp * 0.4f, c.y + halfH * 0.55f), Offset(c.x + r * 0.78f, c.y + halfH * 0.85f), strokeThin, cap = StrokeCap.Round)
                drawCircle(Color(0xFFFFD0DA).copy(alpha = 0.88f), r * (0.07f + 0.02f * pulse), Offset(c.x + sin(-phase).toFloat() * amp, c.y - halfH))
                drawCircle(Color(0xFFFFD0DA).copy(alpha = 0.88f), r * (0.07f + 0.02f * pulse), Offset(c.x - sin(2.4f * PI - phase).toFloat() * amp, c.y + halfH))
            }

            // 2. Búsqueda Colorida: lupa arcana con lente de 4 colores barriendo un objetivo
            SkillId.BUSQUEDA_COLORIDA -> {
                val lx = c.x - r * 0.10f + sin(t * 2 * PI).toFloat() * r * 0.18f
                val ly = c.y - r * 0.10f + cos(t * 2 * PI).toFloat() * r * 0.12f
                val lensCenter = Offset(lx, ly)
                val lensR = r * 0.52f
                fourColors.forEachIndexed { idx, col ->
                    drawArc(
                        color = col.copy(alpha = 0.78f),
                        startAngle = idx * 90f + t * 120f,
                        sweepAngle = 84f,
                        useCenter = true,
                        topLeft = Offset(lensCenter.x - lensR, lensCenter.y - lensR),
                        size = Size(lensR * 2, lensR * 2)
                    )
                }
                drawCircle(ObsidianNight.copy(alpha = 0.55f), lensR * 0.42f, lensCenter)
                drawCircle(AntiqueGoldBright, lensR, lensCenter, style = Stroke(strokeMed))
                val handleStart = Offset(lensCenter.x + lensR * 0.72f, lensCenter.y + lensR * 0.72f)
                val handleEnd = Offset(lensCenter.x + lensR * 1.40f, lensCenter.y + lensR * 1.40f)
                drawLine(AntiqueGoldBright, handleStart, handleEnd, strokeWidth = strokeMed * 1.45f, cap = StrokeCap.Round)
            }

            // 3. Rotación de Mazos: cartas orbitando simultáneamente con estela rúnica
            SkillId.ROTACION_DE_MAZOS -> {
                drawArc(
                    color = theme.secondary.copy(alpha = 0.45f),
                    startAngle = t * 360f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 0.78f, c.y - r * 0.78f),
                    size = Size(r * 1.56f, r * 1.56f),
                    style = Stroke(strokeMed, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
                )
                for (i in 0 until 4) {
                    val a = (t * 2 * PI) + (i * PI / 2)
                    val pt = Offset(c.x + r * 0.76f * cos(a).toFloat(), c.y + r * 0.76f * sin(a).toFloat())
                    val cw = r * 0.28f
                    val ch = r * 0.38f
                    rotate((a * 180 / PI).toFloat() + 90f, pt) {
                        drawRoundRect(
                            color = if (i % 2 == 0) theme.primary else theme.secondary,
                            topLeft = Offset(pt.x - cw / 2f, pt.y - ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = AntiqueGoldBright,
                            topLeft = Offset(pt.x - cw / 2f, pt.y - ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(strokeThin)
                        )
                    }
                }
            }

            // 4. Divide y Vencerás: mano dividida en dos mitades con destello de corte esmeralda
            SkillId.DIVIDE_Y_VENCERAS -> {
                val sep = sin(t * PI).toFloat() * (r * 0.28f)
                val cw = r * 0.42f
                val ch = r * 0.62f
                drawRoundRect(
                    theme.primary.copy(alpha = 0.40f),
                    Offset(c.x - cw - sep - r * 0.04f, c.y - ch / 2f),
                    Size(cw, ch),
                    CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    theme.primary.copy(alpha = 0.80f),
                    Offset(c.x + sep + r * 0.04f, c.y - ch / 2f),
                    Size(cw, ch),
                    CornerRadius(6f, 6f)
                )
                drawLine(AntiqueGoldBright, Offset(c.x, c.y - r * 0.92f), Offset(c.x, c.y + r * 0.92f), strokeWidth = strokeMed, cap = StrokeCap.Round)
            }

            // 5. Ojo de Senu: ojo de águila dorado con ceja plumosa y pulso de acecho
            SkillId.OJO_DE_SENU -> {
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = 0.35f * (1f - t)),
                    radius = r * (0.38f + t * 0.65f),
                    center = c,
                    style = Stroke(strokeThin)
                )
                // Eagle brow plumage sweeping fiercely downward toward inner corner
                val brow = Path().apply {
                    moveTo(c.x - r * 0.96f, c.y - r * 0.38f)
                    quadraticTo(c.x - r * 0.35f, c.y - r * 0.64f, c.x + r * 0.16f, c.y - r * 0.32f)
                    quadraticTo(c.x + r * 0.56f, c.y - r * 0.12f, c.x + r * 0.94f, c.y - r * 0.04f)
                    lineTo(c.x + r * 0.68f, c.y - r * 0.30f)
                    quadraticTo(c.x + r * 0.04f, c.y - r * 0.78f, c.x - r * 0.80f, c.y - r * 0.56f)
                    close()
                }
                val socket = Path().apply {
                    moveTo(c.x - r * 0.84f, c.y - r * 0.18f)
                    quadraticTo(c.x - r * 0.14f, c.y - r * 0.42f * pulse, c.x + r * 0.86f, c.y + r * 0.02f)
                    quadraticTo(c.x - r * 0.04f, c.y + r * 0.56f * pulse, c.x - r * 0.84f, c.y - r * 0.18f)
                    close()
                }
                drawPath(socket, Color(0xFF1A0F04))
                drawPath(socket, Color(0xFFE09A24), style = Stroke(strokeThin * 1.4f))
                val irisCenter = Offset(c.x - r * 0.06f, c.y + r * 0.01f)
                val irisR = r * 0.32f
                drawCircle(Color(0xFFF6C244), irisR, irisCenter)
                drawCircle(Color(0xFFD97914), irisR, irisCenter, style = Stroke(strokeThin))
                for (k in 0 until 12) {
                    val a = k * (PI / 6.0) + t * 0.6
                    drawLine(
                        color = Color(0xFF8C4600).copy(alpha = 0.55f),
                        start = Offset(irisCenter.x + irisR * 0.44f * cos(a).toFloat(), irisCenter.y + irisR * 0.44f * sin(a).toFloat()),
                        end = Offset(irisCenter.x + irisR * 0.94f * cos(a).toFloat(), irisCenter.y + irisR * 0.94f * sin(a).toFloat()),
                        strokeWidth = (strokeThin * 0.65f).coerceAtLeast(1f)
                    )
                }
                drawCircle(Color(0xFF0A0604), irisR * 0.44f, irisCenter)
                drawCircle(Color.White.copy(alpha = 0.92f), irisR * 0.16f, Offset(irisCenter.x - irisR * 0.28f, irisCenter.y - irisR * 0.28f))
                drawPath(brow, Color(0xFF2B1C10))
                drawPath(brow, AntiqueGoldBright.copy(alpha = 0.88f), style = Stroke(strokeThin))
            }

            // 6. Bajo Cero: copo cristalino rotando + anillo de escarcha y cristales
            SkillId.BAJO_CERO -> {
                rotate(t * 72f, c) {
                    for (i in 0 until 6) {
                        val a = Math.toRadians(i * 60.0)
                        val end = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
                        drawLine(theme.primary, c, end, strokeWidth = strokeMed, cap = StrokeCap.Round)
                        val mid = Offset(c.x + r * 0.62f * cos(a).toFloat(), c.y + r * 0.62f * sin(a).toFloat())
                        val arm = r * 0.26f
                        drawLine(Color.White.copy(alpha = 0.85f), mid, Offset(mid.x + arm * cos(a + 0.7).toFloat(), mid.y + arm * sin(a + 0.7).toFloat()), strokeWidth = strokeThin)
                        drawLine(Color.White.copy(alpha = 0.85f), mid, Offset(mid.x + arm * cos(a - 0.7).toFloat(), mid.y + arm * sin(a - 0.7).toFloat()), strokeWidth = strokeThin)
                    }
                }
                for (i in 0 until 8) {
                    val a = i * (PI / 4)
                    val dist = r * (0.45f + ((t + i * 0.17f) % 1f) * 0.5f)
                    drawCircle(Color.White.copy(alpha = 0.65f), r * 0.045f, Offset(c.x + dist * cos(a).toFloat(), c.y + dist * sin(a).toFloat()))
                }
                drawCircle(theme.primary.copy(alpha = 0.18f * pulse), r * 0.98f, c)
            }

            // 7. Mala Selección: 4 colores girando alrededor de un núcleo sellado
            SkillId.MALA_SELECCION -> {
                rotate(t * 140f, c) {
                    fourColors.forEachIndexed { idx, col ->
                        drawArc(
                            color = col.copy(alpha = 0.78f),
                            startAngle = idx * 90f + 10f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.84f),
                            size = Size(r * 1.68f, r * 1.68f),
                            style = Stroke(strokeMed * 1.45f, cap = StrokeCap.Round)
                        )
                    }
                }
                drawCircle(ObsidianNight.copy(alpha = 0.82f), r * 0.44f, c)
                drawCircle(theme.primary.copy(alpha = pulse), r * 0.44f, c, style = Stroke(strokeThin))
            }

            // 8. Color Prohibido: 4 colores visibles con uno bloqueado/oscurecido (sin parpadeo aleatorio)
            SkillId.COLOR_PROHIBIDO -> {
                val blocked = 0
                fourColors.forEachIndexed { idx, col ->
                    val isBlocked = idx == blocked
                    val a = idx * (PI / 2) + PI / 4
                    val pt = Offset(c.x + r * 0.54f * cos(a).toFloat(), c.y + r * 0.54f * sin(a).toFloat())
                    drawCircle(
                        if (isBlocked) Color(0xFF45434C) else col.copy(alpha = 0.90f),
                        r * 0.24f,
                        pt
                    )
                    if (isBlocked) {
                        val d = r * 0.16f
                        drawCircle(Color(0xFF9E9BA6), r * 0.26f, pt, style = Stroke(strokeMed))
                        drawLine(Color(0xFFE0DDE8), Offset(pt.x - d, pt.y - d), Offset(pt.x + d, pt.y + d), strokeWidth = strokeMed)
                    }
                }
            }

            // 9. Mezcla Imperfecta: cartas convergiendo al centro y dispersándose
            SkillId.MEZCLA_IMPERFECTA -> {
                val gather = sin(t * 2 * PI).toFloat()
                val spread = r * (0.25f + 0.55f * ((gather + 1f) / 2f))
                for (i in 0 until 6) {
                    val a = i * (PI / 3) + t * PI
                    val pt = Offset(c.x + spread * cos(a).toFloat(), c.y + spread * sin(a).toFloat())
                    rotate((i * 35f) + t * 180f, pt) {
                        drawRoundRect(
                            color = if (i % 2 == 0) theme.primary.copy(alpha = 0.72f) else AntiqueGold.copy(alpha = 0.68f),
                            topLeft = Offset(pt.x - r * 0.12f, pt.y - r * 0.18f),
                            size = Size(r * 0.24f, r * 0.36f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }

            // 10. Daltonismo Global: explosión prismática de las 4 tonalidades
            SkillId.DALTONISMO_GLOBAL -> {
                rotate(t * 260f, c) {
                    fourColors.forEachIndexed { idx, col ->
                        drawArc(
                            color = col.copy(alpha = 0.80f),
                            startAngle = idx * 90f,
                            sweepAngle = 82f,
                            useCenter = false,
                            topLeft = Offset(c.x - r * 0.90f, c.y - r * 0.90f),
                            size = Size(r * 1.80f, r * 1.80f),
                            style = Stroke(width = strokeMed * 1.9f, cap = StrokeCap.Round)
                        )
                    }
                }
                drawCircle(Color.White.copy(alpha = 0.18f), r * (0.40f + 0.22f * pulse), c)
            }

            // 11. Maldición del Mendigo: ofrendas flotando desde los bordes hacia el centro
            SkillId.MALDICION_DEL_MENDIGO -> {
                drawCircle(theme.secondary.copy(alpha = 0.45f), r * 0.85f * pulse, c)
                for (i in 0 until 5) {
                    val a = i * (2 * PI / 5) + sin(t * 2 * PI) * 0.2
                    val dist = r * (0.95f - t * 0.65f)
                    val pt = Offset(c.x + dist * cos(a).toFloat(), c.y + dist * sin(a).toFloat())
                    drawLine(theme.primary.copy(alpha = 0.55f), pt, c, strokeWidth = strokeThin)
                    drawCircle(AntiqueGoldBright.copy(alpha = 0.9f), r * 0.08f, pt)
                }
            }

            // 12. Ruleta Rusa: tambor mecánico metálico de 8 cámaras (sin revelar bala)
            SkillId.RULETA_RUSA -> {
                rotate(t * 220f, c) {
                    drawCircle(Color(0xFF1A1622), r * 0.94f, c)
                    drawCircle(AntiqueGold, r * 0.94f, c, style = Stroke(strokeMed))
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val pt = Offset(c.x + r * 0.58f * cos(a).toFloat(), c.y + r * 0.58f * sin(a).toFloat())
                        drawCircle(Color(0xFF0A080E), r * 0.145f, pt)
                        drawCircle(AntiqueGold.copy(alpha = 0.88f), r * 0.145f, pt, style = Stroke(strokeThin))
                    }
                    drawCircle(AntiqueGoldBright, r * 0.12f, c)
                }
            }

            // 13. El Último: ondas expansivas de alerta
            SkillId.EL_ULTIMO -> {
                for (i in 0 until 3) {
                    val phase = (t + i / 3f) % 1f
                    drawCircle(
                        color = theme.primary.copy(alpha = (1f - phase) * 0.88f),
                        radius = r * (0.28f + phase * 0.72f),
                        center = c,
                        style = Stroke(strokeMed)
                    )
                }
            }

            // 14. Quién Da Más: 3 cartas convergentes sobre balanza dorada
            SkillId.QUIEN_DA_MAS -> {
                val converge = sin(t * PI).toFloat()
                val baseY = c.y - r * 0.12f
                drawLine(AntiqueGoldBright, Offset(c.x - r * 0.78f, c.y + r * 0.44f), Offset(c.x + r * 0.78f, c.y + r * 0.44f), strokeWidth = strokeMed, cap = StrokeCap.Round)
                for (i in -1..1) {
                    val x = c.x + i * r * (0.58f - 0.30f * converge)
                    val y = baseY - (if (i == 0) r * 0.14f else 0f)
                    drawRoundRect(theme.primary.copy(alpha = 0.65f), Offset(x - r * 0.15f, y - r * 0.22f), Size(r * 0.30f, r * 0.44f), CornerRadius(4f, 4f))
                    drawRoundRect(AntiqueGoldBright, Offset(x - r * 0.15f, y - r * 0.22f), Size(r * 0.30f, r * 0.44f), CornerRadius(4f, 4f), style = Stroke(strokeThin))
                }
            }

            // 15. La Última Mentira: dos máscaras enfrentadas alternando verdad y engaño
            SkillId.LA_ULTIMA_MENTIRA -> {
                val leftShift = sin(t * 2 * PI).toFloat() * (r * 0.14f)
                drawCircle(CardBlueSurface.copy(alpha = 0.7f), r * 0.36f, Offset(c.x - r * 0.36f + leftShift, c.y), style = Stroke(strokeMed))
                drawCircle(ArcaneCrimson.copy(alpha = 0.7f), r * 0.36f, Offset(c.x + r * 0.36f - leftShift, c.y), style = Stroke(strokeMed))
                drawLine(AntiqueGoldBright.copy(alpha = pulse), Offset(c.x, c.y - r * 0.76f), Offset(c.x, c.y + r * 0.76f), strokeWidth = strokeThin)
            }

            // 16. Juicio Final: rueda de 4 colores + núcleo de veredicto negro
            SkillId.JUICIO_FINAL -> {
                rotate(t * 60f, c) {
                    fourColors.forEachIndexed { i, col ->
                        drawArc(
                            color = col.copy(alpha = 0.68f),
                            startAngle = i * 90f,
                            sweepAngle = 90f,
                            useCenter = true,
                            topLeft = Offset(c.x - r * 0.88f, c.y - r * 0.88f),
                            size = Size(r * 1.76f, r * 1.76f)
                        )
                    }
                }
                drawCircle(ObsidianNight, r * 0.48f, c)
                drawCircle(AntiqueGoldBright, r * 0.48f, c, style = Stroke(strokeMed))
            }

            // 17. Domo Impenetrable: esfera protectora con chispas orbitales
            SkillId.DOMO_IMPENETRABLE -> {
                drawCircle(theme.primary.copy(alpha = 0.16f), r * 0.90f, c)
                drawCircle(theme.primary.copy(alpha = 0.92f), r * 0.90f, c, style = Stroke(strokeMed * 1.15f))
                drawCircle(theme.primary.copy(alpha = 0.36f * pulse), r * 0.68f, c, style = Stroke(strokeThin))
                for (i in 0 until 4) {
                    val a = (t * 2 * PI) + (i * PI / 2)
                    drawCircle(AntiqueGoldBright, r * 0.085f, Offset(c.x + r * 0.90f * cos(a).toFloat(), c.y + r * 0.90f * sin(a).toFloat()))
                }
            }

            // 18. Golpe en Cadena: figuras enlazadas propagando un empujón en ola secuencial
            SkillId.GOLPE_EN_CADENA -> {
                val active = (t * 4f).toInt() % 4
                val phase = (t * 4f) % 1f
                val startX = c.x - r * 0.72f
                val step = (r * 1.44f) / 3f
                // Propagating impact arc between nodes
                for (i in 0 until 3) {
                    val x1 = startX + i * step
                    val x2 = startX + (i + 1) * step
                    val lit = i < active || (i == active && phase > 0.35f)
                    drawLine(
                        color = if (lit) AntiqueGoldBright else theme.secondary.copy(alpha = 0.45f),
                        start = Offset(x1, c.y),
                        end = Offset(x2, c.y),
                        strokeWidth = if (lit) strokeMed * 1.15f else strokeThin,
                        cap = StrokeCap.Round
                    )
                }
                for (i in 0 until 4) {
                    val pushOffset = if (i == active) sin(phase * PI).toFloat() * r * 0.14f else 0f
                    val x = startX + i * step + pushOffset
                    val lit = i <= active
                    // Head + torso figure silhouette representing chained player hit
                    drawCircle(
                        color = if (lit) theme.primary else theme.secondary.copy(alpha = 0.55f),
                        radius = r * (if (i == active) 0.16f else 0.12f),
                        center = Offset(x, c.y - r * 0.22f)
                    )
                    drawArc(
                        color = if (lit) AntiqueGoldBright else theme.secondary.copy(alpha = 0.45f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(x - r * 0.18f, c.y - r * 0.04f),
                        size = Size(r * 0.36f, r * 0.34f),
                        style = Stroke(if (lit) strokeMed else strokeThin, cap = StrokeCap.Round)
                    )
                }
            }

            // 19. El Más Amado: corazones carmesí-dorados flotando y convergiendo al centro!
            SkillId.EL_MAS_AMADO -> {
                for (i in 0 until 6) {
                    val phase = (t + i / 6f) % 1f
                    val a = i * (PI / 3) - PI / 2
                    val dist = r * (1.02f - phase * 0.72f)
                    val pt = Offset(c.x + dist * cos(a).toFloat(), c.y + dist * sin(a).toFloat())
                    val heartCol = if (i % 2 == 0) Color(0xFFFF4D7D) else AntiqueGoldBright
                    drawHeart(pt, r * (0.14f + phase * 0.06f), heartCol.copy(alpha = (1f - phase * 0.35f).coerceIn(0f, 1f)))
                }
                drawCircle(theme.primary.copy(alpha = 0.24f * pulse), r * 0.56f, c)
                drawHeart(c, r * 0.30f * pulse, Color(0xFFFF5982))
                drawHeart(c, r * 0.30f * pulse, AntiqueGoldBright, strokeOnly = true)
            }

            // 20. Mala Fortuna: nube sombría de tormenta + relámpago violáceo
            SkillId.MALA_FORTUNA -> {
                val ox = sin(t * 2 * PI).toFloat() * (r * 0.14f)
                drawCircle(Color(0xFF28173B), r * 0.36f, Offset(c.x - r * 0.32f + ox, c.y - r * 0.24f))
                drawCircle(Color(0xFF3A1F56), r * 0.44f, Offset(c.x + ox, c.y - r * 0.34f))
                drawCircle(Color(0xFF28173B), r * 0.34f, Offset(c.x + r * 0.34f + ox, c.y - r * 0.22f))
                drawCircle(theme.primary.copy(alpha = 0.45f), r * 0.44f, Offset(c.x + ox, c.y - r * 0.34f), style = Stroke(strokeThin))
                // Lightning bolt pulsing down
                val flash = (sin(t * 6 * PI) > 0.25)
                val boltCol = if (flash) AntiqueGoldBright else theme.primary.copy(alpha = 0.55f)
                val bolt = Path().apply {
                    moveTo(c.x + r * 0.06f, c.y - r * 0.02f)
                    lineTo(c.x - r * 0.16f, c.y + r * 0.36f)
                    lineTo(c.x + r * 0.06f, c.y + r * 0.36f)
                    lineTo(c.x - r * 0.12f, c.y + r * 0.84f)
                }
                drawPath(bolt, boltCol, style = Stroke(strokeMed * (if (flash) 1.3f else 0.9f), cap = StrokeCap.Round))
            }

            // 21. Cadenas Perpetuas: grilletes de hierro forjado y candado antiguo
            SkillId.CADENAS_PERPETUAS -> {
                val sway = sin(t * 2 * PI).toFloat() * 0.04f
                // Crossed forged iron chains
                drawLine(Color(0xFF7D746A), Offset(c.x - r * 0.90f, c.y - r * 0.72f), Offset(c.x + r * 0.90f, c.y + r * 0.72f), strokeWidth = strokeMed * 1.45f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
                drawLine(Color(0xFFA89C8D), Offset(c.x + r * 0.90f, c.y - r * 0.72f), Offset(c.x - r * 0.90f, c.y + r * 0.72f), strokeWidth = strokeMed * 1.45f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
                rotate(sway * 57f, c) {
                    // Padlock shackle
                    drawArc(
                        color = Color(0xFFC7B9A5),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(c.x - r * 0.28f, c.y - r * 0.56f),
                        size = Size(r * 0.56f, r * 0.58f),
                        style = Stroke(strokeMed * 1.2f, cap = StrokeCap.Round)
                    )
                    // Padlock body
                    drawRoundRect(
                        color = Color(0xFF28231E),
                        topLeft = Offset(c.x - r * 0.40f, c.y - r * 0.22f),
                        size = Size(r * 0.80f, r * 0.66f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = AntiqueGold.copy(alpha = 0.85f * pulse),
                        topLeft = Offset(c.x - r * 0.40f, c.y - r * 0.22f),
                        size = Size(r * 0.80f, r * 0.66f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(strokeMed)
                    )
                    drawCircle(AntiqueGoldBright, r * 0.10f, Offset(c.x, c.y + r * 0.06f))
                    drawLine(AntiqueGoldBright, Offset(c.x, c.y + r * 0.10f), Offset(c.x, c.y + r * 0.26f), strokeWidth = strokeThin * 1.5f, cap = StrokeCap.Round)
                }
            }

            // 22. Equilibrio Perfecto: balanza dorada nivelando dos platos antiguos
            SkillId.EQUILIBRIO_PERFECTO -> {
                val tilt = sin(t * 2 * PI).toFloat() * 0.16f * (1f - (t % 1f) * 0.6f)
                val pivot = Offset(c.x, c.y - r * 0.36f)
                // Central pillar
                drawLine(AntiqueGold, pivot, Offset(c.x, c.y + r * 0.62f), strokeWidth = strokeMed, cap = StrokeCap.Round)
                drawLine(AntiqueGoldBright, Offset(c.x - r * 0.40f, c.y + r * 0.62f), Offset(c.x + r * 0.40f, c.y + r * 0.62f), strokeWidth = strokeMed * 1.2f, cap = StrokeCap.Round)
                rotate(tilt * 57f, pivot) {
                    val leftEnd = Offset(c.x - r * 0.72f, pivot.y)
                    val rightEnd = Offset(c.x + r * 0.72f, pivot.y)
                    drawLine(AntiqueGoldBright, leftEnd, rightEnd, strokeWidth = strokeMed, cap = StrokeCap.Round)
                    listOf(leftEnd, rightEnd).forEach { end ->
                        drawLine(theme.primary.copy(alpha = 0.75f), end, Offset(end.x - r * 0.16f, end.y + r * 0.46f), strokeWidth = strokeThin)
                        drawLine(theme.primary.copy(alpha = 0.75f), end, Offset(end.x + r * 0.16f, end.y + r * 0.46f), strokeWidth = strokeThin)
                        drawArc(
                            color = AntiqueGoldBright,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(end.x - r * 0.24f, end.y + r * 0.36f),
                            size = Size(r * 0.48f, r * 0.24f),
                            style = Stroke(strokeMed)
                        )
                    }
                }
                drawCircle(AntiqueGoldBright, r * 0.10f, pivot)
            }

            // 23. Epidemia: anillo de contagio medieval y esporas ámbar-carmesí expandiéndose
            SkillId.EPIDEMIA -> {
                for (ring in 0 until 3) {
                    val phase = (t + ring / 3f) % 1f
                    drawCircle(
                        color = theme.primary.copy(alpha = (1f - phase) * 0.68f),
                        radius = r * (0.20f + phase * 0.76f),
                        center = c,
                        style = Stroke(strokeThin * 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
                    )
                }
                for (i in 0 until 6) {
                    val a = i * (PI / 3) + t * 1.2 * PI
                    val dist = r * (0.42f + 0.34f * sin(t * 2 * PI + i).toFloat())
                    val pt = Offset(c.x + dist * cos(a).toFloat(), c.y + dist * sin(a).toFloat())
                    drawCircle(if (i % 2 == 0) ArcaneCrimson.copy(alpha = 0.85f) else theme.primary.copy(alpha = 0.85f), r * 0.085f, pt)
                }
                drawCircle(Color(0xFF28120B), r * 0.24f, c)
                drawCircle(theme.primary, r * 0.24f * pulse, c, style = Stroke(strokeMed))
                drawCircle(ArcaneCrimson, r * 0.09f * pulse, c)
            }

            // 24. Sacrificio: cáliz carmesí, reloj de arena roto y llamas rúnicas ascendentes
            SkillId.SACRIFICIO -> {
                val ringR = r * 0.78f
                drawCircle(
                    color = theme.primary.copy(alpha = 0.50f * pulse),
                    radius = ringR,
                    center = c,
                    style = Stroke(strokeThin * 1.3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
                )
                // Reloj de arena de sacrificio (turnos entregados)
                val hw = r * 0.34f
                val hh = r * 0.46f
                val hourglass = Path().apply {
                    moveTo(c.x - hw, c.y - hh)
                    lineTo(c.x + hw, c.y - hh)
                    lineTo(c.x + r * 0.06f, c.y)
                    lineTo(c.x + hw, c.y + hh)
                    lineTo(c.x - hw, c.y + hh)
                    lineTo(c.x - r * 0.06f, c.y)
                    close()
                }
                drawPath(hourglass, Color(0xFF280810))
                drawPath(hourglass, AntiqueGoldBright.copy(alpha = 0.90f), style = Stroke(strokeMed))
                // Hilo carmesí cayendo
                drawLine(theme.primary, Offset(c.x, c.y - hh * 0.55f), Offset(c.x, c.y + hh * 0.72f), strokeThin * 1.3f)
                // Chispas ascendentes de condena
                for (i in 0 until 6) {
                    val phase = (t + i / 6f) % 1f
                    val a = i * (PI / 3)
                    val sx = c.x + cos(a).toFloat() * r * (0.45f + 0.15f * phase)
                    val sy = c.y + sin(a).toFloat() * r * 0.35f - phase * r * 0.38f
                    drawCircle(
                        color = (if (i % 2 == 0) theme.primary else AntiqueGoldBright).copy(alpha = (1f - phase) * 0.85f),
                        radius = r * 0.065f,
                        center = Offset(sx, sy)
                    )
                }
            }

            null -> {
                drawCircle(theme.primary.copy(alpha = 0.5f * pulse), r * 0.78f, c, style = Stroke(strokeMed))
            }
        }
    }
}
