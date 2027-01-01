package com.example.arcana.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.CardColor
import com.example.arcana.data.Player
import com.example.arcana.data.TurnDirection
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.cardColorAccent
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 1) PIERDE TURNO — Reconstrucción completa de 4 fases mágicas:
 *    - Fase 1 (0.00..0.20): Activación luminosa sobre la carta de origen con aro rúnico de carga.
 *    - Fase 2 (0.20..0.42): Identificación clara del jugador afectado con halo orbital y emblema
 *      de turno bloqueado flotando SIN cubrir avatar ni placa de nombre.
 *    - Fase 3 (0.42..0.76): Onda de interrupción viaja desde la carta al asiento objetivo e
 *      impacta con doble anillo expansivo y sello rúnico fracturado.
 *    - Fase 4 (0.76..1.00): Intensidad visual proporcional a los turnos acumulados (`stackCount`),
 *      desvaneciéndose suavemente sin alterar ninguna regla.
 */
@Composable
fun PierdeTurnoSeatOverlay(
    eventId: Long,
    targetPos: Offset,
    progressProvider: () -> Float,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean = false,
    originPos: Offset = Offset(targetPos.x, targetPos.y - 220f),
    durationMs: Long = 1050L,
    stackCount: Int = 1
) {
    val density = LocalDensity.current
    val safeDur = durationMs.coerceIn(700L, 1500L)
    val effectiveStack = stackCount.coerceAtLeast(1)

    LaunchedEffect(eventId) {
        val key = "skip_$eventId"
        skillAudio?.playSkipCharge("${key}_c")
        delay((safeDur * 0.48f).toLong())
        skillAudio?.playSkipImpact("${key}_i")
        delay((safeDur * 0.28f).toLong())
        skillAudio?.playSkipDissipate("${key}_d")
    }

    val radiusBase = with(density) { 26.dp.toPx() }
    val haloAboveOffsetY = with(density) { 46.dp.toPx() }
    val wavePath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
        val fadeOut = 1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
        val env = (fadeIn * fadeOut).coerceIn(0f, 1f)
        if (env <= 0.005f) return@Canvas

        // Clean phase windows
        val f1 = (p / 0.20f).coerceIn(0f, 1f)
        val f2 = ((p - 0.18f) / 0.26f).coerceIn(0f, 1f)
        val f3 = ((p - 0.40f) / 0.30f).coerceIn(0f, 1f)
        val impactT = ((p - 0.56f) / 0.44f).coerceIn(0f, 1f)
        val stackBoost = (1f + (effectiveStack - 1).coerceAtMost(3) * 0.16f)

        // Indicator hovers cleanly above avatar/nameplate so nothing is obscured
        val badgePos = Offset(
            x = targetPos.x,
            y = (targetPos.y - haloAboveOffsetY).coerceAtLeast(radiusBase * 1.6f)
        )

        val dx = targetPos.x - originPos.x
        val dy = targetPos.y - originPos.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / dist
        val ny = dx / dist

        // FASE 1: Card origin awakening energy ring
        if (p < 0.44f) {
            val actFade = sin((p / 0.44f).coerceIn(0f, 1f) * PI).toFloat()
            val actR = radiusBase * (0.65f + f1 * 0.85f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFF6B8A).copy(alpha = 0.44f * actFade),
                        ArcaneCrimson.copy(alpha = 0.20f * actFade),
                        Color.Transparent
                    ),
                    center = originPos,
                    radius = actR * 1.65f
                ),
                radius = actR * 1.65f,
                center = originPos
            )
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = 0.85f * actFade),
                radius = actR,
                center = originPos,
                style = Stroke(width = 2.6f)
            )
            // Small rotating cross-ticks signaling interruption charge
            val tickSpin = if (reducedMotion) 0f else f1 * 90f
            for (k in 0 until 4) {
                val a = Math.toRadians((tickSpin + k * 90.0))
                val rIn = actR * 0.78f
                val rOut = actR * 1.24f
                drawLine(
                    color = Color(0xFFFFD88E).copy(alpha = 0.90f * actFade),
                    start = Offset(originPos.x + cos(a).toFloat() * rIn, originPos.y + sin(a).toFloat() * rIn),
                    end = Offset(originPos.x + cos(a).toFloat() * rOut, originPos.y + sin(a).toFloat() * rOut),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }
        }

        // FASE 2: Clear target player halo & hovering locked-turn indicator (does NOT cover name/avatar!)
        if (p >= 0.16f) {
            val idAlpha = (f2.coerceIn(0f, 1f) * fadeOut).coerceIn(0f, 1f)
            // Subtle breathing seat ring beneath the target
            drawOval(
                color = ArcaneCrimson.copy(alpha = 0.34f * idAlpha * stackBoost.coerceAtMost(1.4f)),
                topLeft = Offset(targetPos.x - radiusBase * 1.6f, targetPos.y - radiusBase * 0.45f),
                size = Size(radiusBase * 3.2f, radiusBase * 1.1f)
            )
            drawCircle(
                color = Color(0xFFFF5978).copy(alpha = 0.65f * idAlpha),
                radius = radiusBase * (1.28f + (if (effectiveStack > 1) 0.12f else 0f)),
                center = targetPos,
                style = Stroke(width = 2.6f * stackBoost.coerceAtMost(1.5f))
            )
            // Extra concentric ring for stacked skip accumulation (x2, x3...)
            if (effectiveStack > 1) {
                for (s in 1 until effectiveStack.coerceAtMost(3) + 1) {
                    drawCircle(
                        color = AntiqueGoldBright.copy(alpha = 0.55f * idAlpha),
                        radius = radiusBase * (1.42f + s * 0.22f),
                        center = targetPos,
                        style = Stroke(width = 1.6f)
                    )
                }
            }

            // Distinct hovering blocked-turn medallion above target player
            val bEase = 1f - (1f - f2) * (1f - f2)
            val stampPop = if (p >= 0.56f) 1f + 0.28f * exp(-impactT * 7.5f) else 0.72f + bEase * 0.28f
            val floatLift = (1f - bEase) * 14f
            withTransform({
                translate(left = badgePos.x, top = badgePos.y + floatLift)
                scale(scaleX = stampPop, scaleY = stampPop)
            }) {
                drawSkipMedallion(
                    radius = radiusBase * 0.78f,
                    alpha = idAlpha,
                    pulse = if (p >= 0.56f) (1f - impactT) else 0.35f,
                    stackCount = effectiveStack
                )
            }
        }

        // FASE 3: Interruption energy wave arc travelling from discard card -> target player
        if (p in 0.38f..0.72f) {
            val wEase = f3 * f3 * (3f - 2f * f3)
            val wFade = sin(((p - 0.38f) / 0.34f).coerceIn(0f, 1f) * PI).toFloat()
            val curX = originPos.x + dx * wEase
            val curY = originPos.y + dy * wEase
            val waveHalf = radiusBase * (1.15f + 0.45f * wEase)

            // Curved crescent wavefront sweeping toward the target
            wavePath.reset()
            val pLeftX = curX + nx * waveHalf - (dx / dist) * 14f
            val pLeftY = curY + ny * waveHalf - (dy / dist) * 14f
            val pRightX = curX - nx * waveHalf - (dx / dist) * 14f
            val pRightY = curY - ny * waveHalf - (dy / dist) * 14f
            wavePath.moveTo(pLeftX, pLeftY)
            wavePath.quadraticTo(curX + (dx / dist) * 12f, curY + (dy / dist) * 12f, pRightX, pRightY)
            drawPath(
                path = wavePath,
                color = ArcaneCrimson.copy(alpha = 0.52f * wFade),
                style = Stroke(width = 11f * stackBoost.coerceAtMost(1.35f), cap = StrokeCap.Round)
            )
            drawPath(
                path = wavePath,
                color = Color(0xFFFFD88E).copy(alpha = 0.90f * wFade),
                style = Stroke(width = 3.6f, cap = StrokeCap.Round)
            )
            // Soft trailing beam connecting origin -> wavefront
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0xFFFF5978).copy(alpha = 0.42f * wFade)),
                    start = Offset(originPos.x + dx * (wEase - 0.35f).coerceAtLeast(0f), originPos.y + dy * (wEase - 0.35f).coerceAtLeast(0f)),
                    end = Offset(curX, curY)
                ),
                start = Offset(originPos.x + dx * (wEase - 0.35f).coerceAtLeast(0f), originPos.y + dy * (wEase - 0.35f).coerceAtLeast(0f)),
                end = Offset(curX, curY),
                strokeWidth = 6.0f,
                cap = StrokeCap.Round
            )
        }

        // FASE 3/4: Impact shockwave burst + gentle ember fade on arrival
        if (p >= 0.56f) {
            val wAlpha = (1f - impactT).coerceIn(0f, 1f)
            val flashT = (1f - ((p - 0.56f) / 0.14f).coerceIn(0f, 1f))
            if (flashT > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f * flashT),
                            Color(0xFFFF5E7E).copy(alpha = 0.46f * flashT),
                            Color.Transparent
                        ),
                        center = targetPos,
                        radius = radiusBase * (1.8f + (1f - flashT) * 1.2f)
                    ),
                    radius = radiusBase * (1.8f + (1f - flashT) * 1.2f),
                    center = targetPos
                )
            }
            drawCircle(
                color = ArcaneCrimson.copy(alpha = 0.84f * wAlpha),
                radius = radiusBase * (1.0f + impactT * 2.25f * stackBoost.coerceAtMost(1.25f)),
                center = targetPos,
                style = Stroke(width = (1f - impactT) * 6.5f + 1.4f)
            )
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = 0.72f * wAlpha),
                radius = radiusBase * (0.75f + impactT * 1.65f),
                center = targetPos,
                style = Stroke(width = (1f - impactT) * 3.2f + 0.9f)
            )
            // Fine fading embers rising off the interrupted seat
            val count = if (reducedMotion) 6 else 12
            for (i in 0 until count) {
                val ang = i * (2.0 * PI / count) + 0.3
                val rOut = radiusBase * (1.05f + impactT * 1.55f)
                val sx = targetPos.x + cos(ang).toFloat() * rOut
                val sy = targetPos.y + sin(ang).toFloat() * rOut * 0.68f - impactT * 18f
                drawCircle(
                    color = (if (i % 2 == 0) AntiqueGoldBright else Color(0xFFFF5E7E)).copy(alpha = wAlpha * 0.82f),
                    radius = (4.2f - impactT * 2.0f).coerceAtLeast(1.4f),
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

private fun DrawScope.drawSkipMedallion(radius: Float, alpha: Float, pulse: Float, stackCount: Int) {
    // Deep crimson ambient aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                ArcaneCrimson.copy(alpha = (0.48f + 0.22f * pulse) * alpha),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius * 1.7f
        ),
        radius = radius * 1.7f,
        center = Offset.Zero
    )
    // Obsidian iron core + gold bezel
    drawCircle(
        color = Color(0xEB1A050B).copy(alpha = alpha),
        radius = radius,
        center = Offset.Zero
    )
    drawCircle(
        color = AntiqueGoldBright.copy(alpha = 0.92f * alpha),
        radius = radius,
        center = Offset.Zero,
        style = Stroke(width = radius * 0.14f)
    )
    // Crisp beveled crimson Ø emblem
    drawCircle(
        color = Color(0xFFFF4D6B).copy(alpha = alpha),
        radius = radius * 0.62f,
        center = Offset.Zero,
        style = Stroke(width = radius * 0.18f)
    )
    drawLine(
        color = Color(0xFFFF6B81).copy(alpha = alpha),
        start = Offset(-radius * 0.44f, radius * 0.44f),
        end = Offset(radius * 0.44f, -radius * 0.44f),
        strokeWidth = radius * 0.18f,
        cap = StrokeCap.Round
    )
    // Subtle stacked gold pips along top rim when multiple skips accumulate
    if (stackCount > 1) {
        val pips = stackCount.coerceAtMost(4)
        for (i in 0 until pips) {
            val offsetX = (i - (pips - 1) * 0.5f) * (radius * 0.36f)
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = alpha),
                radius = radius * 0.11f,
                center = Offset(offsetX, -radius * 1.18f)
            )
        }
    }
}

/**
 * 2) REVERSA — Reconstrucción completa de 3 fases mágicas (sin rotar la pantalla completa!):
 *    - Fase 1 (0.00..0.28): Iluminación de la carta Reversa central, partículas convergiendo y
 *      despertar de las flechas dobles protagonistas.
 *    - Fase 2 (0.28..0.68): Giro acelerado con fuerza del emblema de Reversa, estelas luminosas
 *      y onda de choque potente al completar la inversión.
 *    - Fase 3 (0.68..1.00): Reacción suave sobre toda la mesa mediante dos corrientes elípticas
 *      que cambian progresivamente hacia el nuevo sentido de juego.
 *
 * Los sonidos propios de Reversa (`playReverseAppear/Spin/Confirm`) se conservan intactos.
 */
@Composable
fun ReversaTableOverlay(
    eventId: Long,
    center: Offset,
    cardColor: CardColor?,
    direction: TurnDirection,
    progressProvider: () -> Float,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean = false
) {
    val density = LocalDensity.current
    val targetTint = remember(cardColor) {
        if (cardColor != null && cardColor != CardColor.NEGRO) cardColorAccent(cardColor) else AntiqueGoldBright
    }

    // Preserve existing Reversa skill audio cues untouched!
    LaunchedEffect(eventId) {
        val key = "rev_$eventId"
        skillAudio?.playReverseAppear("${key}_a")
        delay(240L)
        skillAudio?.playReverseSpin("${key}_s")
        delay(340L)
        skillAudio?.playReverseConfirm(cardColor, "${key}_cf")
    }

    val baseR = with(density) { 44.dp.toPx() }
    val ribbonPath = remember { Path() }
    val arrowPath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val newDir = if (direction == TurnDirection.COUNTER_CLOCKWISE) -1f else 1f
        val oldDir = -newDir

        val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
        val fadeOut = ((1f - p) / 0.22f).coerceIn(0f, 1f)
        val env = (fadeIn * fadeOut).coerceIn(0f, 1f)
        if (env <= 0.005f) return@Canvas

        // Clean 3-phase windows
        val f1 = (p / 0.28f).coerceIn(0f, 1f)
        val f2 = ((p - 0.28f) / 0.40f).coerceIn(0f, 1f)
        val f3 = ((p - 0.64f) / 0.36f).coerceIn(0f, 1f)
        val tintBlend = ((p - 0.20f) / 0.38f).coerceIn(0f, 1f)
        val activeGlow = lerp(AntiqueGoldBright, targetTint, tintBlend)
        val hotSheen = lerp(activeGlow, Color.White, 0.64f)

        // Smooth ambient glow framing central Reversa emblem
        val auraScale = 1.45f + sin(f2 * PI).toFloat() * 0.55f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    activeGlow.copy(alpha = (0.28f + 0.18f * f2) * env),
                    targetTint.copy(alpha = 0.12f * env),
                    Color.Transparent
                ),
                center = center,
                radius = baseR * auraScale * 1.4f
            ),
            radius = baseR * auraScale * 1.4f,
            center = center
        )

        // FASE 1: Converging sparks awakening the central Reversa symbol
        if (p < 0.38f && !reducedMotion) {
            val spFade = sin((p / 0.38f).coerceIn(0f, 1f) * PI).toFloat()
            for (i in 0 until 10) {
                val a = i * (2.0 * PI / 10.0) + f1 * 1.4 * oldDir
                val d = baseR * (2.3f - f1 * 1.25f)
                drawCircle(
                    color = (if (i % 2 == 0) hotSheen else AntiqueGoldBright).copy(alpha = 0.85f * spFade),
                    radius = 3.2f,
                    center = Offset(center.x + cos(a).toFloat() * d, center.y + sin(a).toFloat() * d)
                )
            }
        }

        // FASE 2: High-momentum protagonist rotation + dramatic shockwave on lock (ZERO screen rotation!)
        val accelSpin = if (reducedMotion) 0f else {
            // Smooth windup backward in phase 1, explosive spin forward into new direction in phase 2, gentle settle in phase 3
            val windup = -newDir * (f1 * f1) * 32f
            val mainTurn = newDir * (f2 * f2 * (3f - 2f * f2)) * 360f
            val settle = newDir * sin(f3 * PI).toFloat() * 8f
            windup + mainTurn + settle
        }
        val impactWave = ((p - 0.56f) / 0.36f).coerceIn(0f, 1f)
        if (p >= 0.56f) {
            drawCircle(
                color = activeGlow.copy(alpha = (1f - impactWave) * env * 0.82f),
                radius = baseR * (0.95f + impactWave * 2.55f),
                center = center,
                style = Stroke(width = (1f - impactWave) * 7.2f + 1.2f)
            )
            drawCircle(
                color = hotSheen.copy(alpha = (1f - impactWave) * env * 0.65f),
                radius = baseR * (0.70f + impactWave * 1.85f),
                center = center,
                style = Stroke(width = (1f - impactWave) * 3.5f + 0.8f)
            )
        }

        // FASE 3: Dual sweeping orbital currents around the table confirming the NEW direction
        if (!reducedMotion && p >= 0.24f) {
            val orbitEnv = ((p - 0.24f) / 0.16f).coerceIn(0f, 1f) * env
            val orbitRx = (size.width * 0.38f).coerceAtLeast(baseR * 2.1f)
            val orbitRy = (size.height * 0.18f).coerceAtLeast(baseR * 1.15f)
            val momentumSign = if (p < 0.44f) oldDir else newDir
            val headPhase = if (p < 0.44f) {
                val u = (p - 0.24f) / 0.20f
                oldDir * (u * (2f - u)) * 0.72f
            } else {
                val u = (p - 0.44f) / 0.56f
                oldDir * 0.72f + newDir * (u * u * (3f - 2f * u)) * 3.45f
            }

            drawOval(
                color = activeGlow.copy(alpha = 0.16f * orbitEnv),
                topLeft = Offset(center.x - orbitRx, center.y - orbitRy),
                size = Size(orbitRx * 2f, orbitRy * 2f),
                style = Stroke(width = 2.0f)
            )

            val sweepRad = 1.24f * (0.55f + 0.45f * sin(p * PI).toFloat())
            listOf(0.0, PI).forEach { off ->
                val hAng = headPhase + off.toFloat()
                ribbonPath.reset()
                for (s in 0..18) {
                    val f = s / 18f
                    val a = hAng - momentumSign * sweepRad * f
                    val px = center.x + cos(a) * orbitRx
                    val py = center.y + sin(a) * orbitRy
                    if (s == 0) ribbonPath.moveTo(px, py) else ribbonPath.lineTo(px, py)
                }
                drawPath(ribbonPath, activeGlow.copy(alpha = 0.26f * orbitEnv), style = Stroke(width = 13f, cap = StrokeCap.Round))
                drawPath(ribbonPath, hotSheen.copy(alpha = 0.80f * orbitEnv), style = Stroke(width = 3.8f, cap = StrokeCap.Round))

                val hx = center.x + cos(hAng) * orbitRx
                val hy = center.y + sin(hAng) * orbitRy
                val tx = -sin(hAng) * orbitRx * momentumSign
                val ty = cos(hAng) * orbitRy * momentumSign
                val tLen = hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(1f)
                val ux = tx / tLen
                val uy = ty / tLen
                val nx = -uy
                val ny = ux
                val hl = with(density) { 15.dp.toPx() }
                val hw = with(density) { 8.5.dp.toPx() }
                arrowPath.reset()
                arrowPath.moveTo(hx + ux * hl * 0.5f, hy + uy * hl * 0.5f)
                arrowPath.lineTo(hx - ux * hl * 0.6f + nx * hw, hy - uy * hl * 0.6f + ny * hw)
                arrowPath.lineTo(hx - ux * hl * 0.2f, hy - uy * hl * 0.2f)
                arrowPath.lineTo(hx - ux * hl * 0.6f - nx * hw, hy - uy * hl * 0.6f - ny * hw)
                arrowPath.close()
                drawPath(arrowPath, Color.White.copy(alpha = 0.92f * orbitEnv))
            }
        }

        // Protagonist twin-arrow medallion rotating with anticipation & snap
        val popScale = when {
            p < 0.22f -> 0.64f + (p / 0.22f) * 0.36f
            p < 0.62f -> 1.0f + sin(f2 * PI).toFloat() * 0.24f
            else -> 1.0f - f3 * 0.12f
        }
        withTransform({
            translate(left = center.x, top = center.y)
            scale(scaleX = popScale, scaleY = popScale)
            rotate(degrees = accelSpin, pivot = Offset.Zero)
        }) {
            // Soft drop shadow
            drawCircle(Color(0x9905020A).copy(alpha = env), radius = baseR * 1.06f, center = Offset(0f, 5f))
            // Obsidian glass emblem face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(Color(0xFF281F36), targetTint.copy(alpha = 0.36f), tintBlend),
                        Color(0xFF0D0914)
                    ),
                    center = Offset(-baseR * 0.2f, -baseR * 0.22f),
                    radius = baseR * 1.25f
                ),
                radius = baseR,
                center = Offset.Zero
            )
            // Outer beveled gold-tinted frame
            drawCircle(
                color = activeGlow.copy(alpha = 0.94f * env),
                radius = baseR,
                center = Offset.Zero,
                style = Stroke(width = 3.6f)
            )
            drawCircle(
                color = hotSheen.copy(alpha = 0.45f * env),
                radius = baseR * 0.86f,
                center = Offset.Zero,
                style = Stroke(width = 1.4f)
            )

            // Twin sculpted curved arrows pointing along the NEW real direction
            val arcR = baseR * 0.56f
            val strokeW = baseR * 0.20f
            listOf(18f, 198f).forEach { startDeg ->
                val sweepDeg = 122f
                drawArc(
                    color = activeGlow.copy(alpha = env),
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(-arcR, -arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = hotSheen.copy(alpha = 0.72f * env),
                    startAngle = startDeg + 12f,
                    sweepAngle = sweepDeg - 24f,
                    useCenter = false,
                    topLeft = Offset(-arcR, -arcR - 1f),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = strokeW * 0.26f, cap = StrokeCap.Round)
                )
                val tipDeg = if (newDir > 0f) startDeg + sweepDeg else startDeg
                val rad = Math.toRadians(tipDeg.toDouble())
                val tip = Offset(arcR * cos(rad).toFloat(), arcR * sin(rad).toFloat())
                val tx = -arcR * sin(rad).toFloat() * newDir
                val ty = arcR * cos(rad).toFloat() * newDir
                val tLen = hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(1f)
                val ux = tx / tLen
                val uy = ty / tLen
                val nx = -uy
                val ny = ux
                val hl = strokeW * 2.0f
                val ww = strokeW * 1.32f
                arrowPath.reset()
                arrowPath.moveTo(tip.x + ux * hl * 0.4f, tip.y + uy * hl * 0.4f)
                arrowPath.lineTo(tip.x - ux * hl * 0.55f + nx * ww, tip.y - uy * hl * 0.55f + ny * ww)
                arrowPath.lineTo(tip.x - ux * hl * 0.22f, tip.y - uy * hl * 0.22f)
                arrowPath.lineTo(tip.x - ux * hl * 0.55f - nx * ww, tip.y - uy * hl * 0.55f - ny * ww)
                arrowPath.close()
                drawPath(arrowPath, hotSheen.copy(alpha = env))
            }
        }
    }
}

/**
 * Coreografía física avanzada para «ROTACIÓN DE MAZOS»:
 * 1. Eleva ligeramente los mazos de todos los jugadores al unísono.
 * 2. Separa las cartas de cada montón en abanico visible para transmitir peso y magia.
 * 3. Gira y desplaza todos los montones sincronizados hacia la dirección real del turno.
 * 4. Desciende suavemente cada mazo sobre su nuevo dueño con onda de asentamiento.
 */
@Composable
fun DeckRotationChainOverlay(
    eventId: Long,
    players: List<Player>,
    seatCoords: List<Offset>,
    tableCenter: Offset,
    direction: TurnDirection,
    progressProvider: () -> Float,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean = false
) {
    val density = LocalDensity.current

    LaunchedEffect(eventId) {
        val key = "rot_$eventId"
        skillAudio?.playRotationActivate("${key}_a")
        delay(270L)
        skillAudio?.playRotationLift("${key}_l")
        delay(260L)
        skillAudio?.playRotationWhoosh(0)
        delay(240L)
        skillAudio?.playRotationWhoosh(1)
        delay(240L)
        skillAudio?.playRotationWhoosh(2)
        delay(290L)
        skillAudio?.playRotationArrive("${key}_ar")
        delay(240L)
        skillAudio?.playRotationConfirm("${key}_cf")
    }

    val cardW = with(density) { 29.dp.toPx() }
    val cardH = with(density) { 42.dp.toPx() }
    val liftPx = with(density) { 30.dp.toPx() }
    val orbitPath = remember { Path() }
    val cardBackBrush = remember(cardH) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF4B2872), Color(0xFF1D0E2F)),
            startY = -cardH / 2f,
            endY = cardH / 2f
        )
    }
    val cardCorner = remember { CornerRadius(5f, 5f) }
    val ringStroke = remember { Stroke(width = 3.2f) }
    val haloStroke = remember { Stroke(width = 3.0f) }
    val orbitStroke = remember { Stroke(width = 4.2f, cap = StrokeCap.Round) }
    val cardBorderStroke = remember { Stroke(width = 1.9f) }
    val emblemStroke = remember { Stroke(width = 1.4f) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val count = minOf(players.size, seatCoords.size)
        if (count < 2) return@Canvas
        val p = progressProvider().coerceIn(0f, 1f)
        val stepDir = direction.step()

        // Phases:
        // 0.00..0.14 announce & aura lock
        // 0.14..0.30 lift decks + visibly separate cards inside each stack
        // 0.30..0.80 coordinated orbital rotation around table perimeter
        // 0.80..1.00 gentle descent & settle onto receiving seats
        val announceT = (p / 0.16f).coerceIn(0f, 1f)
        val liftT = ((p - 0.12f) / 0.18f).coerceIn(0f, 1f)
        val liftEase = liftT * liftT * (3f - 2f * liftT)
        val separateT = ((p - 0.18f) / 0.16f).coerceIn(0f, 1f)
        val travelT = ((p - 0.28f) / 0.52f).coerceIn(0f, 1f)
        val travelEase = travelT * travelT * (3f - 2f * travelT)
        val settleT = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
        val settleEase = settleT * settleT * (3f - 2f * settleT)
        val overallFade = (1f - ((p - 0.88f) / 0.12f).coerceIn(0f, 1f))

        // Subtle table spotlight dim keeping characters and cards readable
        drawRect(color = Color(0x4007040B).copy(alpha = 0.40f * overallFade))

        // Soft glowing orbital ring echoing the table's real rotation direction
        var avgRx = 0f
        var avgRy = 0f
        for (i in 0 until count) {
            avgRx += kotlin.math.abs(seatCoords[i].x - tableCenter.x)
            avgRy += kotlin.math.abs(seatCoords[i].y - tableCenter.y)
        }
        val ringRx = (avgRx / count).coerceAtLeast(90f)
        val ringRy = (avgRy / count).coerceAtLeast(80f)
        drawOval(
            color = AntiqueGoldBright.copy(alpha = (0.14f + 0.16f * announceT) * overallFade),
            topLeft = Offset(tableCenter.x - ringRx, tableCenter.y - ringRy),
            size = Size(ringRx * 2f, ringRy * 2f),
            style = ringStroke
        )

        // Subtle glowing seat halos (lift source + settle confirmation ring)
        for (i in 0 until count) {
            val pos = seatCoords[i]
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = (0.28f + 0.26f * announceT) * overallFade),
                radius = 40f + liftEase * 10f,
                center = pos,
                style = haloStroke
            )
            if (settleT > 0.04f) {
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = (1f - settleEase) * 0.82f),
                    radius = 28f + settleEase * 56f,
                    center = pos,
                    style = Stroke(width = (1f - settleEase) * 6.5f + 1.5f)
                )
            }
        }

        // Physical lifted, separated, rotating card stacks travelling seat -> next neighbor
        for (i in 0 until count) {
            val nextIdx = (i + stepDir + count) % count
            val from = seatCoords[i]
            val to = seatCoords[nextIdx]

            // Curved outer-table arc (works smoothly for both 2 players and 8 players!)
            val midX = (from.x + to.x) * 0.5f
            val midY = (from.y + to.y) * 0.5f
            val ctrl = if (count == 2) {
                // Opposite seats orbit gracefully on opposite sides instead of colliding straight through center
                val dx = to.x - from.x
                val dy = to.y - from.y
                val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                val nx = -dy / len
                val ny = dx / len
                Offset(midX + nx * ringRx * 0.88f * stepDir, midY + ny * ringRy * 0.88f * stepDir)
            } else {
                // Arc hugs the oval slightly outward so lifted decks feel expansive around the central piles
                val outX = midX - tableCenter.x
                val outY = midY - tableCenter.y
                Offset(midX + outX * 0.34f, midY + outY * 0.34f)
            }

            // Subtle luminous ribbon trail guiding the eye
            orbitPath.reset()
            orbitPath.moveTo(from.x, from.y)
            orbitPath.quadraticTo(ctrl.x, ctrl.y, to.x, to.y)
            drawPath(
                path = orbitPath,
                color = AntiqueGoldBright.copy(alpha = 0.24f * overallFade),
                style = orbitStroke
            )

            val u = if (p < 0.28f) 0f else travelEase
            val inv = 1f - u
            val baseX = inv * inv * from.x + 2f * inv * u * ctrl.x + u * u * to.x
            val baseY = inv * inv * from.y + 2f * inv * u * ctrl.y + u * u * to.y

            val hoverLift = when {
                p < 0.28f -> liftEase * liftPx
                p < 0.80f -> liftPx + sin(travelT * PI).toFloat() * liftPx * 0.55f
                else -> (1f - settleEase) * liftPx
            }
            val pos = Offset(baseX, baseY - hoverLift)

            // Grounded shadow beneath floating deck stack
            val shadowScale = (1f - (hoverLift / (liftPx * 2.2f))).coerceIn(0.65f, 1f)
            drawOval(
                color = Color(0xFF030206).copy(alpha = 0.42f * overallFade * shadowScale),
                topLeft = Offset(baseX - cardW * 0.65f * shadowScale, baseY - cardH * 0.14f + 8f),
                size = Size(cardW * 1.30f * shadowScale, cardH * 0.38f * shadowScale)
            )

            // Golden trail sparks during rotation
            if (travelT in 0.05f..0.95f && !reducedMotion) {
                for (w in 1..3) {
                    val wu = (u - w * 0.065f).coerceIn(0f, 1f)
                    val wi = 1f - wu
                    val wx = wi * wi * from.x + 2f * wi * wu * ctrl.x + wu * wu * to.x
                    val wy = wi * wi * from.y + 2f * wi * wu * ctrl.y + wu * wu * to.y - hoverLift * 0.82f
                    drawCircle(
                        color = AntiqueGoldBright.copy(alpha = (1f - w * 0.26f) * 0.46f * overallFade),
                        radius = (4.5f - w) * 2.2f,
                        center = Offset(wx, wy)
                    )
                }
            }

            // Card count determines visual stack depth (2..5 visible separated cards!)
            val rawHandSize = players[i].hand.size.coerceAtLeast(players[i].toolCardCount)
            val layers = (rawHandSize / 2).coerceIn(3, 5)
            val separation = separateT * (1f - settleEase * 0.88f)
            val spinAngle = if (reducedMotion) 0f else (travelEase * 360f * stepDir) * 0.18f + sin(p * PI).toFloat() * 14f * stepDir
            val deckScale = 0.90f + sin(p * PI).toFloat() * 0.18f

            withTransform({
                translate(left = pos.x, top = pos.y)
                rotate(degrees = spinAngle, pivot = Offset.Zero)
                scale(scaleX = deckScale, scaleY = deckScale)
            }) {
                for (c in (layers - 1) downTo 0) {
                    val centeredIdx = c - (layers - 1) * 0.5f
                    val ox = centeredIdx * (2.6f + separation * 7.2f)
                    val oy = -c * (1.8f + separation * 4.2f)
                    val cardFanRot = centeredIdx * separation * 7.5f * stepDir
                    withTransform({
                        translate(left = ox, top = oy)
                        rotate(degrees = cardFanRot, pivot = Offset.Zero)
                    }) {
                        drawRoundRect(
                            color = Color(0x99040208).copy(alpha = overallFade),
                            topLeft = Offset(-cardW / 2f + 1.5f, -cardH / 2f + 3.5f),
                            size = Size(cardW, cardH),
                            cornerRadius = cardCorner
                        )
                        drawRoundRect(
                            brush = cardBackBrush,
                            topLeft = Offset(-cardW / 2f, -cardH / 2f),
                            size = Size(cardW, cardH),
                            cornerRadius = cardCorner,
                            alpha = overallFade
                        )
                        drawRoundRect(
                            color = AntiqueGoldBright.copy(alpha = (0.78f + 0.22f * separation) * overallFade),
                            topLeft = Offset(-cardW / 2f, -cardH / 2f),
                            size = Size(cardW, cardH),
                            cornerRadius = cardCorner,
                            style = cardBorderStroke
                        )
                        // Subtle inner arcane gold diamond emblem on back
                        drawCircle(
                            color = AntiqueGoldBright.copy(alpha = 0.55f * overallFade),
                            radius = cardW * 0.16f,
                            center = Offset.Zero,
                            style = emblemStroke
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5) CADENAS PERPETUAS — Dos cadenas forjadas de hierro y oro se disparan desde
 *    el lanzador hacia el jugador afectado, lo envuelven en grilletes cruzados y
 *    cierran un candado pesado con chispas metálicas.
 */
@Composable
fun CadenasPerpetuasSeatOverlay(
    eventId: Long,
    originPos: Offset,
    targetPos: Offset,
    progressProvider: () -> Float,
    reducedMotion: Boolean = false
) {
    val density = LocalDensity.current
    val linkLen = with(density) { 15.dp.toPx() }
    val linkThick = with(density) { 7.5.dp.toPx() }
    val lockRadius = with(density) { 21.dp.toPx() }
    val shackleSpan = with(density) { 38.dp.toPx() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
        val fadeOut = (1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f))
        val overallAlpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
        if (overallAlpha <= 0.01f) return@Canvas

        // 0..0.46 whip shoot across table, 0.46..0.78 clamp & padlock lock, 0.78..1.0 dissolve
        val shootT = (p / 0.46f).coerceIn(0f, 1f)
        val shootEase = 1f - (1f - shootT) * (1f - shootT) * (1f - shootT)
        val clampT = ((p - 0.46f) / 0.32f).coerceIn(0f, 1f)
        val retractT = ((p - 0.56f) / 0.24f).coerceIn(0f, 1f)
        val dx = targetPos.x - originPos.x
        val dy = targetPos.y - originPos.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / dist
        val ny = dx / dist
        val baseAngleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()

        // Soft iron-gold aura at target seat once chains arrive
        if (p > 0.34f) {
            val auraT = ((p - 0.34f) / 0.16f).coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AntiqueGoldBright.copy(alpha = 0.24f * auraT * overallAlpha),
                        Color(0xFF4C433B).copy(alpha = 0.36f * auraT * overallAlpha),
                        Color.Transparent
                    ),
                    center = targetPos,
                    radius = shackleSpan * 1.9f
                ),
                radius = shackleSpan * 1.9f,
                center = targetPos
            )
        }

        // Draw twin whipping forged link-chains flying from originPos -> targetPos
        val linkCount = (dist / (linkLen * 0.78f)).toInt().coerceIn(7, 22)
        val chainVisibleAlpha = (overallAlpha * (1f - retractT * 0.72f)).coerceIn(0f, 1f)
        if (chainVisibleAlpha > 0.02f) {
            for (strand in 0..1) {
                val sideSign = if (strand == 0) 1f else -1f
                val whipAmp = if (reducedMotion) 0f else (1f - shootEase * 0.72f) * (dist * 0.14f).coerceAtMost(58f)
                val visibleCount = (linkCount * shootEase).toInt().coerceAtLeast(1)

                for (i in 0 until visibleCount) {
                    val f = if (linkCount <= 1) 1f else i.toFloat() / (linkCount - 1)
                    val curveOffset = sin(f * PI).toFloat() * whipAmp * sideSign
                    val waveWobble = if (reducedMotion || p >= 0.46f) 0f
                    else sin((f * 7f - shootT * 10f) * PI).toFloat() * 7f * (1f - f * 0.4f) * sideSign

                    val cx = originPos.x + dx * f + nx * (curveOffset + waveWobble)
                    val cy = originPos.y + dy * f + ny * (curveOffset + waveWobble)
                    val edgeOn = (i + strand) % 2 == 1

                    val tangScale = (cos(f * PI).toFloat() * (whipAmp / dist) * 1.6f * sideSign)
                    val linkAngle = baseAngleDeg + Math.toDegrees(tangScale.toDouble()).toFloat()
                    drawForgedChainLink(
                        center = Offset(cx, cy),
                        length = linkLen,
                        thickness = if (edgeOn) linkThick * 0.56f else linkThick,
                        angleDeg = linkAngle,
                        alpha = chainVisibleAlpha,
                        edgeOn = edgeOn
                    )
                }
            }
        }

        // Crossed X-shackles clamping onto the affected seat + slamming beveled padlock
        if (p >= 0.40f) {
            val arrival = ((p - 0.40f) / 0.12f).coerceIn(0f, 1f)
            val arrivalEase = 1f - (1f - arrival) * (1f - arrival)
            val lockScale = 1f + 0.34f * exp(-clampT * 8f)
            val rattleX = if (!reducedMotion && p in 0.46f..0.64f) {
                val rt = ((p - 0.46f) / 0.18f).coerceIn(0f, 1f)
                sin(rt * 38f) * (1f - rt) * 5.2f
            } else 0f

            // Impact metallic shockwave ring
            val ringT = ((p - 0.44f) / 0.34f).coerceIn(0f, 1f)
            if (p >= 0.44f && ringT < 1f) {
                val rAlpha = (1f - ringT) * overallAlpha
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = rAlpha * 0.85f),
                    radius = lockRadius * (1.2f + ringT * 2.5f),
                    center = targetPos,
                    style = Stroke(width = (1f - ringT) * 5.5f + 1.2f)
                )
            }

            // Crossed forged chains framing the victim seat
            val shackleAlpha = (arrivalEase * overallAlpha).coerceIn(0f, 1f)
            val spread = shackleSpan * (1.18f - arrivalEase * 0.22f)
            for (diag in listOf(-40f, 40f)) {
                val rad = Math.toRadians(diag.toDouble())
                val vx = cos(rad).toFloat()
                val vy = sin(rad).toFloat()
                for (step in -2..2) {
                    val off = step * (linkLen * 0.72f) * (spread / shackleSpan)
                    val px = targetPos.x + rattleX * 0.5f + vx * off
                    val py = targetPos.y + vy * off
                    drawForgedChainLink(
                        center = Offset(px, py),
                        length = linkLen * 0.96f,
                        thickness = if ((step + 2) % 2 == 1) linkThick * 0.55f else linkThick,
                        angleDeg = diag,
                        alpha = shackleAlpha,
                        edgeOn = (step + 2) % 2 == 1
                    )
                }
            }

            // Metallic spark burst when padlock snaps shut
            if (p in 0.44f..0.76f) {
                val sparkT = ((p - 0.44f) / 0.32f).coerceIn(0f, 1f)
                val sparkAlpha = (1f - sparkT) * overallAlpha
                val sparkCount = if (reducedMotion) 6 else 12
                for (s in 0 until sparkCount) {
                    val ang = s * (2.0 * PI / sparkCount) + 0.35
                    val r0 = lockRadius * (0.95f + sparkT * 1.15f)
                    val r1 = r0 + (1f - sparkT) * 14f
                    drawLine(
                        color = (if (s % 2 == 0) Color(0xFFFFE7A8) else Color(0xFFD8D0C5)).copy(alpha = sparkAlpha),
                        start = Offset(targetPos.x + cos(ang).toFloat() * r0, targetPos.y + sin(ang).toFloat() * r0),
                        end = Offset(targetPos.x + cos(ang).toFloat() * r1, targetPos.y + sin(ang).toFloat() * r1),
                        strokeWidth = 2.6f * (1f - sparkT * 0.5f),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Heavy beveled padlock centered over the crossed chains
            withTransform({
                translate(left = targetPos.x + rattleX, top = targetPos.y)
                scale(scaleX = lockScale, scaleY = lockScale)
            }) {
                drawForgedPadlock(radius = lockRadius, alpha = shackleAlpha)
            }
        }
    }
}

private fun DrawScope.drawForgedChainLink(
    center: Offset,
    length: Float,
    thickness: Float,
    angleDeg: Float,
    alpha: Float,
    edgeOn: Boolean
) {
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        val corner = CornerRadius(thickness * 0.5f, thickness * 0.5f)
        val w = length
        val h = thickness
        val strokeW = (if (edgeOn) thickness * 0.42f else thickness * 0.28f).coerceAtLeast(2.2f)
        // Dark drop shadow for weight over bright/dark table skins
        drawRoundRect(
            color = Color(0xFF0A0807).copy(alpha = 0.72f * alpha),
            topLeft = Offset(-w / 2f + 1.4f, -h / 2f + 2.2f),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = strokeW + 2.2f)
        )
        // Forged steel body with subtle gold rim highlight
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = if (edgeOn) {
                    listOf(Color(0xFF7D7469), Color(0xFFE6DFD5), Color(0xFF474039))
                } else {
                    listOf(Color(0xFFC9BFA9), Color(0xFF6B6258), Color(0xFFD8C292))
                },
                start = Offset(-w / 2f, -h / 2f),
                end = Offset(w / 2f, h / 2f)
            ),
            topLeft = Offset(-w / 2f, -h / 2f),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = strokeW)
        )
    }
}

private fun DrawScope.drawForgedPadlock(radius: Float, alpha: Float) {
    val bodyW = radius * 1.48f
    val bodyH = radius * 1.18f
    val bodyTop = -bodyH * 0.28f
    // Ambient dark metallic halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xCC0C0907).copy(alpha = alpha * 0.7f), Color.Transparent),
            center = Offset.Zero,
            radius = radius * 1.65f
        ),
        radius = radius * 1.65f,
        center = Offset.Zero
    )
    // Shackle arch
    drawArc(
        color = Color(0xFF2B2521).copy(alpha = alpha),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(-bodyW * 0.30f, bodyTop - radius * 0.62f),
        size = Size(bodyW * 0.60f, radius * 1.05f),
        style = Stroke(width = radius * 0.24f, cap = StrokeCap.Round)
    )
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFE8DFD1), Color(0xFF8C8277), Color(0xFFD5B77E)),
            start = Offset(-bodyW * 0.3f, bodyTop - radius * 0.6f),
            end = Offset(bodyW * 0.3f, bodyTop)
        ),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(-bodyW * 0.30f, bodyTop - radius * 0.62f),
        size = Size(bodyW * 0.60f, radius * 1.05f),
        style = Stroke(width = radius * 0.14f, cap = StrokeCap.Round)
    )
    // Lock body drop shadow
    drawRoundRect(
        color = Color(0xFF0A0705).copy(alpha = 0.80f * alpha),
        topLeft = Offset(-bodyW / 2f + 2f, bodyTop + 3f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(radius * 0.24f, radius * 0.24f)
    )
    // Lock body metallic plate
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF564C42), Color(0xFF2C2520), Color(0xFF191412)),
            start = Offset(-bodyW / 2f, bodyTop),
            end = Offset(bodyW / 2f, bodyTop + bodyH)
        ),
        topLeft = Offset(-bodyW / 2f, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(radius * 0.24f, radius * 0.24f)
    )
    // Antique gold border bevel
    drawRoundRect(
        color = AntiqueGoldBright.copy(alpha = 0.92f * alpha),
        topLeft = Offset(-bodyW / 2f, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(radius * 0.24f, radius * 0.24f),
        style = Stroke(width = 2.6f)
    )
    // Keyhole silhouette + warm inner glint
    val keyY = bodyTop + bodyH * 0.44f
    drawCircle(
        color = Color(0xFF090605).copy(alpha = alpha),
        radius = radius * 0.14f,
        center = Offset(0f, keyY)
    )
    drawLine(
        color = Color(0xFF090605).copy(alpha = alpha),
        start = Offset(0f, keyY),
        end = Offset(0f, keyY + radius * 0.28f),
        strokeWidth = radius * 0.12f,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = AntiqueGoldBright.copy(alpha = 0.45f * alpha),
        radius = radius * 0.08f,
        center = Offset(0f, keyY)
    )
}
