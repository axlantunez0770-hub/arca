package com.example.arcana.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.example.arcana.data.CardColor
import com.example.arcana.data.SkillPresentationState
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.cardColorAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Partícula determinista para la invocación prohibida (cero asignaciones por frame).
 */
private data class ForbiddenMote(
    val baseAngle: Float,
    val radiusMul: Float,
    val speedMul: Float,
    val sizePx: Float,
    val isGold: Boolean,
    val phaseOffset: Float
)

/**
 * 1) SELLO PERSISTENTE DE MESA — Sutil grabado rúnico integrado bajo los mazos centrales
 *    mientras el efecto «Color Prohibido» siga activo en la partida.
 *    No obstruye cartas ni jugabilidad.
 */
@Composable
fun ColorProhibidoTableSealFloor(
    bannedColor: CardColor,
    tableCenter: Offset,
    arenaRadiusPx: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = remember(bannedColor) { cardColorAccent(bannedColor) }
    val infinite = rememberInfiniteTransition(label = "forbidden_floor_pulse")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "forbidden_floor_spin"
    )
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "forbidden_floor_breath"
    )
    val pulseVal = if (reducedMotion) 0.5f else 0.5f + 0.5f * sin(breath * 2.0 * PI).toFloat()
    val angleDeg = if (reducedMotion) 0f else spin

    Canvas(modifier = modifier.fillMaxSize()) {
        val rx = arenaRadiusPx * 1.04f
        val ry = rx * 0.60f
        val cx = tableCenter.x
        val cy = tableCenter.y

        // Soft ambient ring halo beneath decks
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.14f + 0.08f * pulseVal),
                    Color(0xFF140912).copy(alpha = 0.24f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = rx * 1.15f
            ),
            topLeft = Offset(cx - rx * 1.15f, cy - ry * 1.15f),
            size = Size(rx * 2.30f, ry * 2.30f)
        )

        // Etched outer double seal ring integrated on the felt
        drawOval(
            color = accent.copy(alpha = 0.28f + 0.16f * pulseVal),
            topLeft = Offset(cx - rx * 0.94f, cy - ry * 0.94f),
            size = Size(rx * 1.88f, ry * 1.88f),
            style = Stroke(width = 2.0f)
        )
        drawOval(
            color = AntiqueGoldBright.copy(alpha = 0.18f + 0.12f * pulseVal),
            topLeft = Offset(cx - rx * 0.80f, cy - ry * 0.80f),
            size = Size(rx * 1.60f, ry * 1.60f),
            style = Stroke(width = 1.2f)
        )

        // Eight subtle rotating rune ticks around the inlaid seal
        for (i in 0 until 8) {
            val ang = Math.toRadians((angleDeg + i * 45.0))
            val x1 = cx + cos(ang).toFloat() * rx * 0.80f
            val y1 = cy + sin(ang).toFloat() * ry * 0.80f
            val x2 = cx + cos(ang).toFloat() * rx * 0.94f
            val y2 = cy + sin(ang).toFloat() * ry * 0.94f
            drawLine(
                color = lerp(accent, AntiqueGoldBright, if (i % 2 == 0) 0.55f else 0.15f)
                    .copy(alpha = 0.26f + 0.16f * pulseVal),
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * 2) RECONSTRUCCIÓN CINEMATOGRÁFICA TOTAL: «COLOR PROHIBIDO» (5 fases oscuras integradas en la mesa):
 *    - 0.00..0.24 INVOCACIÓN: oscurecimiento central, corrientes convergentes, círculo rúnico
 *      dibujado progresivamente, giro lento, onda expansiva y aparición del sigilo prohibido.
 *    - 0.24..0.48 PRESENTACIÓN DEL COLOR: núcleo energético del color real que se expande con
 *      filamentos mágicos, onda de liberación y sello mágico de prohibición forjado sobre él.
 *    - 0.48..0.68 PROPAGACIÓN POR LA MESA: onda elíptica recorriendo la geometría de la mesa,
 *      filamentos hacia las zonas de cartas y destello sutil al asentarse.
 *    - 0.68..0.84 RESONANCIA DE SELLO: pulso estable y claro sin cubrir las cartas.
 *    - 0.84..1.00 SELLO FINAL: contracción del círculo, runas acelerando, destello concentrado,
 *      onda final y disipación limpia hacia el sello persistente del tapete.
 *
 * No es una ventana modal ni un HUD: ocurre directamente sobre la mesa central y es idéntico
 * para todos los jugadores en En Casa y Online.
 */
@Composable
fun ColorProhibidoCinematicOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val forbidden = presentation.colorParam ?: return
    val accent = remember(forbidden) { cardColorAccent(forbidden) }
    val coreHot = remember(accent) { lerp(accent, Color.White, 0.58f) }
    val coreDeep = remember(accent) { lerp(accent, Color(0xFF0A050D), 0.72f) }

    val motes = remember(presentation.id, reducedMotion) {
        val count = if (reducedMotion) 18 else 40
        val rng = Random((presentation.id * 73L + 19L).toInt())
        List(count) { i ->
            ForbiddenMote(
                baseAngle = rng.nextFloat() * (2f * PI.toFloat()),
                radiusMul = 0.28f + rng.nextFloat() * 1.15f,
                speedMul = 0.55f + rng.nextFloat() * 1.35f,
                sizePx = 1.9f + rng.nextFloat() * 3.8f,
                isGold = i % 3 == 0,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat())
            )
        }
    }

    val filamentPath = remember { Path() }
    val hexPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val cx = size.width * 0.5f
        val cy = size.height * 0.48f
        val tableCenter = Offset(cx, cy)
        val baseR = minOf(size.width, size.height) * 0.205f
        val tableRx = size.width * 0.45f
        val tableRy = size.height * 0.30f

        // Smooth C¹ phase envelopes
        val p1 = smoothStep01(0.00f, 0.24f, p) // Invocación
        val p2 = smoothStep01(0.24f, 0.48f, p) // Manifestación + sello sobre núcleo
        val p3 = smoothStep01(0.48f, 0.68f, p) // Propagación por la mesa
        val p4 = smoothStep01(0.68f, 0.84f, p) // Resonancia
        val p5 = smoothStep01(0.84f, 1.00f, p) // Contracción y sello final

        val overallEnv = smoothStep01(0.00f, 0.06f, p) * (1f - smoothStep01(0.92f, 1.00f, p))
        if (overallEnv <= 0.005f) return@Canvas

        // Subtle anime micro-camera pulse on seal lock (p ~ 0.44) and final impact (p ~ 0.90)
        val shakeA = if (!reducedMotion) bellPulse(p, 0.44f, 0.035f) * 4.5f else 0f
        val shakeB = if (!reducedMotion) bellPulse(p, 0.90f, 0.030f) * 5.2f else 0f
        val shakeMag = maxOf(shakeA, shakeB)
        val camX = if (shakeMag > 0f) sin(p * 190f) * shakeMag else 0f
        val camY = if (shakeMag > 0f) cos(p * 165f) * shakeMag * 0.65f else 0f

        withTransform({
            translate(left = camX, top = camY)
        }) {
            // 1. Localized dark-fantasy dimming centered over the table felt (keeps cards readable!)
            val dimStrength = (smoothStep01(0.00f, 0.16f, p) * (1f - smoothStep01(0.88f, 1.00f, p))) * 0.48f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xD80A0510).copy(alpha = dimStrength * 0.92f),
                        Color(0xA607030C).copy(alpha = dimStrength * 0.66f),
                        Color(0x40050208).copy(alpha = dimStrength * 0.30f)
                    ),
                    center = tableCenter,
                    radius = maxOf(size.width, size.height) * 0.68f
                )
            )

            // 2. Circle radius contracts cleanly during Phase 5
            val contractScale = if (p < 0.84f) {
                0.86f + p1 * 0.14f + sin(p2 * PI).toFloat() * 0.06f
            } else {
                (1f - p5 * 0.72f).coerceAtLeast(0.22f)
            }
            val circleR = baseR * contractScale
            val circleSpin = if (reducedMotion) 0f else {
                // Slow majestic spin accelerating rapidly right before sealing
                p * 78f + p5 * p5 * 220f
            }

            // 3. Converging arcane energy currents during Phase 1 (invocación)
            if (p < 0.36f && !reducedMotion) {
                val streamEnv = smoothStep01(0.02f, 0.12f, p) * (1f - smoothStep01(0.24f, 0.36f, p))
                for (i in 0 until 8) {
                    val ang = i * (2.0 * PI / 8.0) + p * 2.2
                    val startDist = circleR * (2.3f - p1 * 0.9f)
                    val endDist = circleR * 0.28f
                    val sx = cx + cos(ang).toFloat() * startDist
                    val sy = cy + sin(ang).toFloat() * startDist * 0.76f
                    val ex = cx + cos(ang + 0.45).toFloat() * endDist
                    val ey = cy + sin(ang + 0.45).toFloat() * endDist * 0.76f
                    val cpx = cx + cos(ang + 0.25).toFloat() * (startDist * 0.56f)
                    val cpy = cy + sin(ang + 0.25).toFloat() * (startDist * 0.42f)
                    filamentPath.reset()
                    filamentPath.moveTo(sx, sy)
                    filamentPath.quadraticTo(cpx, cpy, ex, ey)
                    drawPath(
                        path = filamentPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                (if (i % 2 == 0) accent else AntiqueGoldBright).copy(alpha = 0.58f * streamEnv),
                                Color.White.copy(alpha = 0.72f * streamEnv)
                            ),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey)
                        ),
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Progressively drawn magical summoning circle & rotating runes
            val drawArcFrac = smoothStep01(0.04f, 0.22f, p)
            val circleAlpha = overallEnv * (0.88f + bellPulse(p, 0.22f, 0.05f) * 0.12f)
            if (drawArcFrac > 0.01f) {
                drawForbiddenMagicCircle(
                    center = tableCenter,
                    radius = circleR,
                    drawFrac = drawArcFrac,
                    spinDeg = circleSpin,
                    accent = accent,
                    alpha = circleAlpha,
                    sealProgress = p2,
                    hexPath = hexPath
                )
            }

            // Phase 1 completion shockwave
            val wave1 = smoothStep01(0.18f, 0.34f, p)
            if (wave1 in 0.01f..0.99f) {
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = (1f - wave1) * 0.72f * overallEnv),
                    radius = circleR * (0.55f + wave1 * 1.45f),
                    center = tableCenter,
                    style = Stroke(width = (1f - wave1) * 5.2f + 1.2f)
                )
            }

            // 5. Phase 2 — Energy core in the EXACT real forbidden color + arcane filaments
            if (p >= 0.16f) {
                val coreAppear = smoothStep01(0.16f, 0.34f, p)
                val coreScale = when {
                    p < 0.48f -> 0.25f + coreAppear * 0.75f + sin(p2 * PI).toFloat() * 0.12f
                    p < 0.84f -> 1.0f + sin(p * 12f) * 0.04f
                    else -> (1.0f - p5 * 0.55f) + bellPulse(p, 0.90f, 0.03f) * 0.38f
                }.coerceAtLeast(0.15f)
                val coreR = baseR * 0.42f * coreScale

                // Soft atmospheric color bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = (0.48f + 0.20f * p2) * overallEnv),
                            coreDeep.copy(alpha = 0.32f * overallEnv),
                            Color.Transparent
                        ),
                        center = tableCenter,
                        radius = coreR * 3.1f
                    ),
                    radius = coreR * 3.1f,
                    center = tableCenter
                )

                // Swirling magic filaments hugging the forbidden color core
                if (!reducedMotion) {
                    val filAlpha = coreAppear * overallEnv * (1f - p5 * 0.5f)
                    for (f in 0 until 4) {
                        val a0 = circleSpin * 0.04f + f * (PI / 2.0)
                        val rOrbit = coreR * (1.28f + 0.14f * sin(p * 11f + f).toFloat())
                        drawArc(
                            color = (if (f % 2 == 0) coreHot else AntiqueGoldBright).copy(alpha = 0.68f * filAlpha),
                            startAngle = Math.toDegrees(a0).toFloat(),
                            sweepAngle = 68f,
                            useCenter = false,
                            topLeft = Offset(cx - rOrbit, cy - rOrbit),
                            size = Size(rOrbit * 2f, rOrbit * 2f),
                            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                        )
                    }
                }

                // Core sphere with specular inner glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f * coreAppear * overallEnv),
                            coreHot.copy(alpha = 0.88f * coreAppear * overallEnv),
                            accent.copy(alpha = 0.92f * coreAppear * overallEnv),
                            coreDeep.copy(alpha = 0.85f * coreAppear * overallEnv)
                        ),
                        center = Offset(cx - coreR * 0.22f, cy - coreR * 0.22f),
                        radius = coreR * 1.15f
                    ),
                    radius = coreR,
                    center = tableCenter
                )
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = 0.78f * coreAppear * overallEnv),
                    radius = coreR,
                    center = tableCenter,
                    style = Stroke(width = 2.4f)
                )

                // Energy wave bursting out when the color fully manifests
                val wave2 = smoothStep01(0.32f, 0.50f, p)
                if (wave2 in 0.01f..0.99f) {
                    drawCircle(
                        color = accent.copy(alpha = (1f - wave2) * 0.84f * overallEnv),
                        radius = coreR * (1.0f + wave2 * 2.8f),
                        center = tableCenter,
                        style = Stroke(width = (1f - wave2) * 6.5f + 1.5f)
                    )
                }

                // 6. Magical forged prohibition seal locking onto the color core (NOT a flat UI icon!)
                val sealDraw = smoothStep01(0.36f, 0.50f, p)
                if (sealDraw > 0.02f) {
                    val sealPunch = if (p < 0.68f) 1f + 0.26f * exp(-((p - 0.44f).coerceAtLeast(0f)) * 18f) * step(0.44f, p) else 1f
                    drawArcaneProhibitionSeal(
                        center = tableCenter,
                        radius = coreR * 1.24f * sealPunch,
                        drawFrac = sealDraw,
                        accent = accent,
                        alpha = sealDraw * overallEnv,
                        spinDeg = if (reducedMotion) 0f else p5 * 90f
                    )
                }
            }

            // 7. Phase 3 — Elliptical seal wave & arcane filaments propagating across the table felt
            if (p >= 0.46f && p <= 0.80f) {
                val propT = smoothStep01(0.46f, 0.69f, p)
                val propFade = 1f - smoothStep01(0.64f, 0.80f, p)
                val rx = baseR * 0.45f + propT * (tableRx - baseR * 0.45f)
                val ry = baseR * 0.35f + propT * (tableRy - baseR * 0.35f)

                drawOval(
                    color = accent.copy(alpha = propFade * 0.72f * overallEnv),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = (1f - propT * 0.6f) * 6.2f + 1.6f)
                )
                if (propT > 0.14f) {
                    val r2 = ((propT - 0.14f) / 0.86f).coerceIn(0f, 1f)
                    val rx2 = baseR * 0.40f + r2 * (tableRx * 0.92f - baseR * 0.40f)
                    val ry2 = baseR * 0.30f + r2 * (tableRy * 0.92f - baseR * 0.30f)
                    drawOval(
                        color = AntiqueGoldBright.copy(alpha = propFade * 0.56f * overallEnv),
                        topLeft = Offset(cx - rx2, cy - ry2),
                        size = Size(rx2 * 2f, ry2 * 2f),
                        style = Stroke(width = 2.4f)
                    )
                }

                // Radiating energy filaments skimming outward over the table geometry
                if (!reducedMotion) {
                    for (k in 0 until 6) {
                        val a = k * (2.0 * PI / 6.0) + 0.38
                        val fStart = 0.24f + propT * 0.30f
                        val fEnd = (0.36f + propT * 0.64f).coerceAtMost(1.0f)
                        val sx = cx + cos(a).toFloat() * tableRx * fStart
                        val sy = cy + sin(a).toFloat() * tableRy * fStart
                        val ex = cx + cos(a).toFloat() * tableRx * fEnd
                        val ey = cy + sin(a).toFloat() * tableRy * fEnd
                        val cpx = (sx + ex) * 0.5f + sin(a).toFloat() * 24f
                        val cpy = (sy + ey) * 0.5f - cos(a).toFloat() * 18f
                        filamentPath.reset()
                        filamentPath.moveTo(sx, sy)
                        filamentPath.quadraticTo(cpx, cpy, ex, ey)
                        drawPath(
                            path = filamentPath,
                            color = lerp(accent, AntiqueGoldBright, if (k % 2 == 0) 0.5f else 0.15f)
                                .copy(alpha = propFade * 0.58f * overallEnv),
                            style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 8. Phase 5 — Final seal flash & settling pulse across the table
            if (p >= 0.84f) {
                val finalFlash = bellPulse(p, 0.90f, 0.045f)
                if (finalFlash > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.82f * finalFlash),
                                accent.copy(alpha = 0.52f * finalFlash),
                                Color.Transparent
                            ),
                            center = tableCenter,
                            radius = baseR * (1.2f + finalFlash * 1.4f)
                        ),
                        radius = baseR * (1.2f + finalFlash * 1.4f),
                        center = tableCenter
                    )
                }
                val finalWave = smoothStep01(0.88f, 1.00f, p)
                if (finalWave > 0.01f) {
                    val fRx = baseR * 0.35f + finalWave * (tableRx * 0.96f)
                    val fRy = baseR * 0.25f + finalWave * (tableRy * 0.96f)
                    drawOval(
                        color = lerp(AntiqueGoldBright, accent, 0.45f).copy(alpha = (1f - finalWave) * 0.78f),
                        topLeft = Offset(cx - fRx, cy - fRy),
                        size = Size(fRx * 2f, fRy * 2f),
                        style = Stroke(width = (1f - finalWave) * 5.0f + 1.0f)
                    )
                }
            }

            // 9. Multi-velocity magical particles responding organically to each phase
            for (m in motes) {
                val inwardPull = if (p < 0.30f) (1f - p1 * 0.52f) else 1f
                val outwardPush = if (p in 0.46f..0.84f) (p3 * 0.65f + p4 * 0.10f) else 0f
                val finalPull = if (p >= 0.84f) (1f - p5 * 0.58f) else 1f
                val ang = m.baseAngle + (if (reducedMotion) 0f else p * 2.8f * m.speedMul) + p5 * 1.8f
                val dist = baseR * m.radiusMul * inwardPull * (1f + outwardPush) * finalPull
                val mx = cx + cos(ang).toFloat() * dist * 1.24f
                val my = cy + sin(ang).toFloat() * dist * 0.82f
                val flicker = 0.55f + 0.45f * sin(p * 18f * m.speedMul + m.phaseOffset).toFloat()
                val mAlpha = (flicker * overallEnv * 0.82f).coerceIn(0f, 1f)
                val col = if (m.isGold) AntiqueGoldBright else coreHot
                drawCircle(
                    color = col.copy(alpha = mAlpha),
                    radius = m.sizePx * (0.75f + 0.25f * flicker),
                    center = Offset(mx, my)
                )
            }
        }
    }
}

private fun DrawScope.drawForbiddenMagicCircle(
    center: Offset,
    radius: Float,
    drawFrac: Float,
    spinDeg: Float,
    accent: Color,
    alpha: Float,
    sealProgress: Float,
    hexPath: Path
) {
    val outerSweep = (360f * drawFrac).coerceIn(0f, 360f)
    val gold = AntiqueGoldBright

    // Outer thick ring + inner double ring
    drawArc(
        color = accent.copy(alpha = 0.32f * alpha),
        startAngle = -90f + spinDeg,
        sweepAngle = outerSweep,
        useCenter = false,
        topLeft = Offset(center.x - radius * 1.06f, center.y - radius * 1.06f),
        size = Size(radius * 2.12f, radius * 2.12f),
        style = Stroke(width = 7.5f, cap = StrokeCap.Round)
    )
    drawArc(
        color = gold.copy(alpha = 0.86f * alpha),
        startAngle = -90f + spinDeg,
        sweepAngle = outerSweep,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = 2.8f, cap = StrokeCap.Round)
    )
    drawArc(
        color = lerp(gold, accent, 0.52f).copy(alpha = 0.72f * alpha),
        startAngle = 90f - spinDeg * 1.3f,
        sweepAngle = outerSweep,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.82f),
        size = Size(radius * 1.64f, radius * 1.64f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    // Interlocking hexagram runes drawn smoothly inside the ring
    if (drawFrac > 0.35f) {
        val hexAlpha = ((drawFrac - 0.35f) / 0.65f).coerceIn(0f, 1f) * alpha * (0.62f + 0.25f * sealProgress)
        rotate(degrees = spinDeg * 0.65f, pivot = center) {
            for (tri in 0..1) {
                val baseOff = tri * (PI / 3.0) - PI / 2.0
                hexPath.reset()
                for (v in 0..2) {
                    val a = baseOff + v * (2.0 * PI / 3.0)
                    val pt = Offset(center.x + cos(a).toFloat() * radius * 0.80f, center.y + sin(a).toFloat() * radius * 0.80f)
                    if (v == 0) hexPath.moveTo(pt.x, pt.y) else hexPath.lineTo(pt.x, pt.y)
                }
                hexPath.close()
                drawPath(
                    path = hexPath,
                    color = (if (tri == 0) gold else accent).copy(alpha = hexAlpha),
                    style = Stroke(width = 2.1f)
                )
            }
        }
    }

    // 12 radial etched rune glyphs orbiting between outer & inner circles
    val glyphCount = 12
    val visibleGlyphs = (glyphCount * drawFrac).toInt()
    for (i in 0 until visibleGlyphs) {
        val a = Math.toRadians((spinDeg + i * 30.0))
        val rMid = radius * 0.91f
        val gx = center.x + cos(a).toFloat() * rMid
        val gy = center.y + sin(a).toFloat() * rMid
        val tx = -sin(a).toFloat() * (radius * 0.042f)
        val ty = cos(a).toFloat() * (radius * 0.042f)
        val rx = cos(a).toFloat() * (radius * 0.052f)
        val ry = sin(a).toFloat() * (radius * 0.052f)
        val gColor = lerp(gold, accent, if (i % 3 == 0) 0.25f else 0.70f).copy(alpha = alpha * 0.88f)
        // Etched rune mark (alternating diamond/bar/fork)
        drawLine(gColor, Offset(gx - rx, gy - ry), Offset(gx + rx, gy + ry), strokeWidth = 2.2f, cap = StrokeCap.Round)
        if (i % 2 == 0) {
            drawLine(gColor, Offset(gx - tx, gy - ty), Offset(gx + tx, gy + ty), strokeWidth = 1.8f, cap = StrokeCap.Round)
        } else {
            drawCircle(gColor, radius = 2.6f, center = Offset(gx, gy))
        }
    }
}

private fun DrawScope.drawArcaneProhibitionSeal(
    center: Offset,
    radius: Float,
    drawFrac: Float,
    accent: Color,
    alpha: Float,
    spinDeg: Float
) {
    val sweep = (360f * drawFrac).coerceIn(0f, 360f)
    rotate(degrees = spinDeg, pivot = center) {
        // Dark iron-gold forged ring framing the forbidden color
        drawArc(
            color = Color(0xFF14070D).copy(alpha = alpha * 0.88f),
            startAngle = -45f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round)
        )
        drawArc(
            color = AntiqueGoldBright.copy(alpha = alpha * 0.94f),
            startAngle = -45f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = radius * 0.11f, cap = StrokeCap.Round)
        )
        // Ornate diagonal sealing bar with glowing fractured inner filament
        val barLen = radius * 0.72f * drawFrac
        drawLine(
            color = Color(0xFF14070D).copy(alpha = alpha * 0.92f),
            start = Offset(center.x - barLen, center.y + barLen),
            end = Offset(center.x + barLen, center.y - barLen),
            strokeWidth = radius * 0.23f,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(AntiqueGoldBright, lerp(accent, Color.White, 0.5f), AntiqueGoldBright),
                start = Offset(center.x - barLen, center.y + barLen),
                end = Offset(center.x + barLen, center.y - barLen)
            ),
            start = Offset(center.x - barLen, center.y + barLen),
            end = Offset(center.x + barLen, center.y - barLen),
            strokeWidth = radius * 0.10f,
            cap = StrokeCap.Round
        )
        // Subtle arcane cardinal diamond studs around the forged seal
        for (k in 0 until 4) {
            val a = k * (PI / 2.0) + PI / 4.0
            val sx = center.x + cos(a).toFloat() * radius
            val sy = center.y + sin(a).toFloat() * radius
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = alpha * drawFrac),
                radius = radius * 0.085f,
                center = Offset(sx, sy)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * drawFrac * 0.85f),
                radius = radius * 0.036f,
                center = Offset(sx, sy)
            )
        }
    }
}

private fun smoothStep01(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun bellPulse(x: Float, center: Float, width: Float): Float {
    val d = (x - center) / width.coerceAtLeast(0.001f)
    return exp(-d * d)
}

private fun step(edge: Float, x: Float): Float = if (x >= edge) 1f else 0f
