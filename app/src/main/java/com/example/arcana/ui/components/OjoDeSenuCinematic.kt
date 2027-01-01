package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.OjoDeSenuExchangeAnimState
import com.example.arcana.data.Player
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneViolet
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Escena cinematográfica continua de 5 fases estilo anime de fantasía oscura para «Ojo de Senú»:
 * 1. (0.00..0.18) Aparición mágica con sello de invocación, haz de energía, partículas y mirada hacia el objetivo.
 * 2. (0.18..0.44) Acercamiento al rival y retiro telequinético escalonado de cada carta boca abajo hacia Senú.
 * 3. (0.44..0.58) Retirada fluida hacia un portal arcano lateral llevándose las cartas.
 * 4. (0.58..0.74) Regreso desde un portal distinto en el lado opuesto con las cartas nuevas agrupadas en su vuelo.
 * 5. (0.74..1.00) Entrega individual escalonada en la mano del activador y despedida en espiral de plumas doradas.
 *
 * Reutiliza `SenuEagleSprite` y `ArcanaCardBack`; no altera ninguna regla ni carta real del motor.
 */
@Composable
fun OjoDeSenuCinematicOverlay(
    exchange: OjoDeSenuExchangeAnimState,
    players: List<Player>,
    seatCoords: List<Offset>,
    tableCenter: Offset,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val actIdx = players.indexOfFirst { it.id == exchange.activatorId }
    val tgtIdx = players.indexOfFirst { it.id == exchange.targetId }
    val actPos = seatCoords.getOrNull(actIdx) ?: return
    val tgtPos = seatCoords.getOrNull(tgtIdx) ?: return

    val progress = remember(exchange.id) { Animatable(0f) }
    val count = exchange.exchangeCount.coerceAtLeast(1)
    val dur = exchange.durationMs.toInt().coerceIn(1900, 4600)

    LaunchedEffect(exchange.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = dur, easing = LinearEasing)
        )
    }
    LaunchedEffect(exchange.id, skillAudio) {
        if (skillAudio == null) return@LaunchedEffect
        val key = "senu_cine_${exchange.id}"
        skillAudio.playEagleAppear("${key}_app")
        delay((dur * 0.22f).toLong())
        skillAudio.playEagleWingWhoosh("${key}_w1")
        delay((dur * 0.14f).toLong())
        skillAudio.playEagleLandAndGrab("${key}_grab")
        delay((dur * 0.22f).toLong())
        skillAudio.playEagleRaptorCall("${key}_call")
        delay((dur * 0.20f).toLong())
        skillAudio.playEagleDeliverAndExit("${key}_exit")
    }

    val density = LocalDensity.current
    val eagleSizeDp = 152.dp
    val eagleSizePx = with(density) { eagleSizeDp.toPx() }
    val cardW = 32.dp
    val cardH = 46.dp
    val halfW = with(density) { (cardW / 2).toPx() }
    val halfH = with(density) { (cardH / 2).toPx() }
    val trailPath = remember { Path() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val p = progress.value

        // Determine consistent flank geometry adapted to ANY seat arrangement
        val dxToAct = actPos.x - tgtPos.x
        val sideSign = if (dxToAct >= 0f) 1f else -1f
        val summonPos = Offset(
            x = (tgtPos.x - sideSign * (w * 0.18f)).coerceIn(w * 0.16f, w * 0.84f),
            y = (tgtPos.y + h * 0.04f).coerceIn(h * 0.16f, h * 0.56f)
        )
        val hoverRivalPos = Offset(
            x = (tgtPos.x + (tableCenter.x - tgtPos.x) * 0.24f).coerceIn(w * 0.18f, w * 0.82f),
            y = (tgtPos.y + (tableCenter.y - tgtPos.y) * 0.20f - 18f).coerceIn(h * 0.16f, h * 0.60f)
        )
        val portalExitPos = Offset(
            x = (w * 0.5f - sideSign * (w * 0.34f)).coerceIn(w * 0.13f, w * 0.87f),
            y = (tableCenter.y - h * 0.14f).coerceIn(h * 0.18f, h * 0.48f)
        )
        val portalReturnPos = Offset(
            x = (w * 0.5f + sideSign * (w * 0.34f)).coerceIn(w * 0.13f, w * 0.87f),
            y = (tableCenter.y + h * 0.04f).coerceIn(h * 0.26f, h * 0.68f)
        )
        val hoverActPos = Offset(
            x = (actPos.x + (tableCenter.x - actPos.x) * 0.22f).coerceIn(w * 0.18f, w * 0.82f),
            y = (actPos.y - h * 0.12f).coerceIn(h * 0.26f, h * 0.76f)
        )

        // Subtle dark-fantasy camera vignette + micro-impact shake on summon & return rift
        val cameraShake = if (reducedMotion) Offset.Zero else {
            val s1 = if (p in 0.04f..0.14f) exp(-((p - 0.04f) / 0.10f) * 6f) * 4.2f else 0f
            val s2 = if (p in 0.59f..0.68f) exp(-((p - 0.59f) / 0.09f) * 6f) * 3.8f else 0f
            val mag = maxOf(s1, s2)
            if (mag > 0.05f) Offset(sin(p * 190f) * mag, cos(p * 165f) * mag * 0.7f) else Offset.Zero
        }

        // Compute continuous C² position, orientation, scale, alpha & wingbeat across all 5 phases
        val eaglePos: Offset
        val eagleScale: Float
        val eagleAlpha: Float
        val eagleFlip: Boolean
        val eagleBankDeg: Float
        val wingSpread: Float
        val flapAmp: Float
        val flapPhase: Float
        val eyeGlow: Float
        val talonsClosed: Float

        when {
            // FASE 1: Aparición cinematográfica de Senú con sello mágico
            p < 0.18f -> {
                val t = ojoSmooth(0f, 0.18f, p)
                val rise = ojoEaseOutCubic(t)
                val overshoot = 1f + sin(t * PI).toFloat() * 0.10f * t
                eaglePos = Offset(summonPos.x, summonPos.y - (1f - rise) * 42f)
                eagleScale = (0.20f + rise * 0.82f) * overshoot
                eagleAlpha = ojoSmooth(0.02f, 0.11f, p)
                eagleFlip = tgtPos.x > summonPos.x
                eagleBankDeg = (if (eagleFlip) 6f else -6f) * (1f - t * 0.4f)
                wingSpread = 0.88f + rise * 0.24f
                flapAmp = 1.08f
                flapPhase = p * 26f
                eyeGlow = 0.65f + t * 0.35f
                talonsClosed = 0f
            }
            // FASE 2: Se acerca al jugador objetivo y retira sus cartas una por una
            p < 0.44f -> {
                val moveT = ojoSmooth(0.18f, 0.28f, p)
                val pullT = ojoSmooth(0.28f, 0.44f, p)
                val ctrl = Offset(
                    (summonPos.x + hoverRivalPos.x) * 0.5f,
                    minOf(summonPos.y, hoverRivalPos.y) - 24f
                )
                eaglePos = if (p < 0.28f) {
                    ojoQuadBezier(summonPos, ctrl, hoverRivalPos, moveT)
                } else {
                    // Subtle hover breathing while casting telekinesis
                    val hoverBob = if (reducedMotion) 0f else sin(pullT * PI * 2.0).toFloat() * 5f
                    Offset(hoverRivalPos.x, hoverRivalPos.y + hoverBob)
                }
                eagleScale = 1.02f - moveT * 0.04f + sin(pullT * PI).toFloat() * 0.04f
                eagleAlpha = 1f
                eagleFlip = tgtPos.x > eaglePos.x
                eagleBankDeg = if (p < 0.28f) (if (eagleFlip) 9f else -9f) * (1f - moveT) else 0f
                wingSpread = 1.08f + sin(pullT * PI).toFloat() * 0.08f
                flapAmp = if (reducedMotion) 0.25f else 0.92f
                flapPhase = p * 28f
                eyeGlow = 1.0f
                talonsClosed = pullT
            }
            // FASE 3: Se retira en espiral hacia un portal mágico lateral
            p < 0.58f -> {
                val t = ojoSmooth(0.44f, 0.58f, p)
                val accel = t * t * (0.45f + 0.55f * t)
                val ctrl = Offset(
                    (hoverRivalPos.x + portalExitPos.x) * 0.5f,
                    minOf(hoverRivalPos.y, portalExitPos.y) - 52f
                )
                eaglePos = ojoQuadBezier(hoverRivalPos, ctrl, portalExitPos, accel)
                val shrink = ojoSmooth(0.49f, 0.58f, p)
                eagleScale = (0.98f * (1f - shrink * 0.80f)).coerceAtLeast(0.16f)
                eagleAlpha = (1f - ojoSmooth(0.51f, 0.58f, p)).coerceIn(0f, 1f)
                eagleFlip = portalExitPos.x > hoverRivalPos.x
                eagleBankDeg = (if (eagleFlip) 14f else -14f) * (0.4f + t * 0.6f)
                wingSpread = 1.04f - shrink * 0.16f
                flapAmp = if (reducedMotion) 0.2f else 1.05f
                flapPhase = p * 32f
                eyeGlow = 0.85f
                talonsClosed = 1f
            }
            // FASE 4: Regresa desde OTRO portal en el lado opuesto portando las cartas nuevas
            p < 0.74f -> {
                val t = ojoSmooth(0.58f, 0.74f, p)
                val emerge = ojoEaseOutCubic(t)
                val ctrl = Offset(
                    (portalReturnPos.x + hoverActPos.x) * 0.5f + sideSign * 26f,
                    minOf(portalReturnPos.y, hoverActPos.y) - 42f
                )
                eaglePos = ojoQuadBezier(portalReturnPos, ctrl, hoverActPos, emerge)
                eagleScale = 0.22f + emerge * 0.84f
                eagleAlpha = ojoSmooth(0.59f, 0.65f, p)
                eagleFlip = hoverActPos.x > portalReturnPos.x
                eagleBankDeg = (if (eagleFlip) 11f else -11f) * (1f - t * 0.75f)
                wingSpread = 0.90f + emerge * 0.20f
                flapAmp = if (reducedMotion) 0.25f else 1.0f
                flapPhase = p * 27f
                eyeGlow = 0.95f
                talonsClosed = 1f
            }
            // FASE 5: Entrega individual al jugador y despedida mágica en plumas doradas
            else -> {
                val deliverT = ojoSmooth(0.74f, 0.88f, p)
                val fareT = ojoSmooth(0.88f, 1.0f, p)
                val ascend = fareT * fareT
                eaglePos = Offset(
                    x = hoverActPos.x - sideSign * ascend * 18f,
                    y = hoverActPos.y - sin(deliverT * PI).toFloat() * 8f - ascend * 76f
                )
                eagleScale = 1.06f + sin(fareT * PI).toFloat() * 0.12f - fareT * 0.36f
                eagleAlpha = (1f - ojoSmooth(0.90f, 1.0f, p)).coerceIn(0f, 1f)
                eagleFlip = actPos.x > hoverActPos.x
                eagleBankDeg = sin(fareT * PI).toFloat() * (if (eagleFlip) -8f else 8f)
                wingSpread = if (p > 0.88f) 1.15f else 1.04f
                flapAmp = if (reducedMotion) 0.2f else (0.85f + fareT * 0.35f)
                flapPhase = p * 24f
                eyeGlow = if (p > 0.88f) 1.0f else 0.70f
                talonsClosed = (1f - deliverT).coerceIn(0f, 1f)
            }
        }

        // Background magic & atmospheric Canvas (vignette, summoning seal, telekinesis tendrils, dual portals, feathers)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = cameraShake.x
                    translationY = cameraShake.y
                }
        ) {
            // Subtle dark-fantasy vignette so the anime sequence pops cleanly without blocking HUD contrast
            val vigAlpha = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.36f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xCC06030A).copy(alpha = vigAlpha)),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = maxOf(w, h) * 0.68f
                )
            )

            // Phase 1: Summoning seal + golden-violet pillar + flash burst at summonPos
            if (p < 0.24f) {
                val st = ojoSmooth(0f, 0.24f, p)
                val sAlpha = sin(st * PI).toFloat().coerceIn(0f, 1f)
                drawSummoningSeal(
                    center = summonPos,
                    radius = eagleSizePx * 0.58f * (0.55f + st * 0.55f),
                    spinDeg = p * 240f,
                    alpha = sAlpha,
                    tintPrimary = AntiqueGoldBright,
                    tintSecondary = ArcaneViolet
                )
                val flash = (1f - ((p - 0.03f) / 0.09f).coerceIn(0f, 1f)).takeIf { p >= 0.03f } ?: 0f
                if (flash > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.78f * flash),
                                AntiqueGoldBright.copy(alpha = 0.44f * flash),
                                Color.Transparent
                            ),
                            center = summonPos,
                            radius = eagleSizePx * (0.75f + (1f - flash) * 0.5f)
                        ),
                        radius = eagleSizePx * (0.75f + (1f - flash) * 0.5f),
                        center = summonPos
                    )
                }
                if (!reducedMotion) {
                    for (m in 0 until 12) {
                        val ang = m * (2.0 * PI / 12.0) + p * 8.0
                        val dist = eagleSizePx * (0.18f + st * 0.55f)
                        drawCircle(
                            color = (if (m % 2 == 0) AntiqueGoldBright else Color(0xFFD6A8FF)).copy(alpha = sAlpha * 0.85f),
                            radius = 3.2f + (m % 3) * 1.4f,
                            center = Offset(
                                summonPos.x + cos(ang).toFloat() * dist,
                                summonPos.y + sin(ang).toFloat() * dist * 0.72f - st * 28f
                            )
                        )
                    }
                }
            }

            // Phase 2: Telekinetic magic circle & energy tendrils linking Senú -> target player's hand
            if (p in 0.22f..0.46f) {
                val tt = sin(ojoSmooth(0.22f, 0.46f, p) * PI).toFloat().coerceIn(0f, 1f)
                // Magic halo around Senú's outstretched talons
                val talonOrigin = Offset(eaglePos.x, eaglePos.y + eagleSizePx * 0.16f * eagleScale)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFEAB5).copy(alpha = 0.55f * tt),
                            AntiqueGoldBright.copy(alpha = 0.30f * tt),
                            Color.Transparent
                        ),
                        center = talonOrigin,
                        radius = 48f
                    ),
                    radius = 48f,
                    center = talonOrigin
                )
                // Swirling lifting ring around the rival's cards
                drawOval(
                    color = AntiqueGoldBright.copy(alpha = 0.72f * tt),
                    topLeft = Offset(tgtPos.x - 42f, tgtPos.y - 16f),
                    size = Size(84f, 32f),
                    style = Stroke(width = 2.6f)
                )
                // Curved telekinetic ribbons connecting rival -> Senú
                for (strand in -1..1 step 2) {
                    val midX = (tgtPos.x + talonOrigin.x) * 0.5f + strand * 28f
                    val midY = (tgtPos.y + talonOrigin.y) * 0.5f - 18f
                    trailPath.reset()
                    trailPath.moveTo(tgtPos.x, tgtPos.y)
                    trailPath.quadraticTo(midX, midY, talonOrigin.x, talonOrigin.y)
                    drawPath(
                        path = trailPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                ArcaneViolet.copy(alpha = 0.50f * tt),
                                AntiqueGoldBright.copy(alpha = 0.85f * tt)
                            ),
                            start = tgtPos,
                            end = talonOrigin
                        ),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                    )
                }
            }

            // Phase 3: Exit arcane portal vortex on far flank
            if (p in 0.42f..0.60f) {
                val pt = ojoSmooth(0.42f, 0.60f, p)
                val open = sin(pt * PI).toFloat().coerceIn(0f, 1f)
                drawArcanePortal(
                    center = portalExitPos,
                    radiusW = eagleSizePx * 0.24f * (0.3f + open * 0.85f),
                    radiusH = eagleSizePx * 0.50f * (0.2f + open * 0.90f),
                    spinRad = p * 18f,
                    alpha = open,
                    outerColor = ArcaneViolet,
                    innerColor = AntiqueGoldBright
                )
            }

            // Phase 4: Distinct return rift portal on opposite flank (warm golden-amber flare)
            if (p in 0.56f..0.76f) {
                val pt = ojoSmooth(0.56f, 0.76f, p)
                val open = sin(pt * PI).toFloat().coerceIn(0f, 1f)
                drawArcanePortal(
                    center = portalReturnPos,
                    radiusW = eagleSizePx * 0.26f * (0.3f + open * 0.90f),
                    radiusH = eagleSizePx * 0.54f * (0.25f + open * 0.92f),
                    spinRad = -p * 20f,
                    alpha = open,
                    outerColor = AntiqueGoldBright,
                    innerColor = Color(0xFFFFF4CF)
                )
                val riftFlash = (1f - ((p - 0.58f) / 0.10f).coerceIn(0f, 1f)).takeIf { p >= 0.58f } ?: 0f
                if (riftFlash > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.72f * riftFlash),
                                AntiqueGoldBright.copy(alpha = 0.36f * riftFlash),
                                Color.Transparent
                            ),
                            center = portalReturnPos,
                            radius = eagleSizePx * 0.9f
                        ),
                        radius = eagleSizePx * 0.9f,
                        center = portalReturnPos
                    )
                }
            }

            // Phase 5: Delivery magic wave + farewell feather spiral dissipation
            if (p >= 0.74f) {
                val dt = sin(ojoSmooth(0.74f, 0.90f, p) * PI).toFloat().coerceIn(0f, 1f)
                if (dt > 0.02f) {
                    drawCircle(
                        color = AntiqueGoldBright.copy(alpha = 0.62f * dt),
                        radius = 30f + ojoSmooth(0.74f, 0.90f, p) * 44f,
                        center = actPos,
                        style = Stroke(width = 2.8f)
                    )
                }
                if (p >= 0.87f) {
                    val ft = ojoSmooth(0.87f, 1.0f, p)
                    val featherCount = if (reducedMotion) 6 else 14
                    for (f in 0 until featherCount) {
                        val ang = f * (2.0 * PI / featherCount) + ft * 2.2
                        val dist = ft * eagleSizePx * (0.45f + (f % 3) * 0.18f)
                        val fx = eaglePos.x + cos(ang).toFloat() * dist
                        val fy = eaglePos.y + sin(ang).toFloat() * dist * 0.76f - ft * 24f
                        val fAlpha = (1f - ft) * 0.88f
                        drawOval(
                            color = (if (f % 2 == 0) AntiqueGoldBright else Color(0xFFD9C0FF)).copy(alpha = fAlpha),
                            topLeft = Offset(fx - 7f, fy - 2.6f),
                            size = Size(14f, 5.2f)
                        )
                    }
                }
            }

            // Ground elliptical shadow beneath Senú whenever visible
            if (eagleAlpha > 0.05f) {
                drawOval(
                    color = Color(0xFF030205).copy(alpha = 0.30f * eagleAlpha),
                    topLeft = Offset(eaglePos.x - 42f * eagleScale, eaglePos.y + 44f * eagleScale),
                    size = Size(84f * eagleScale, 20f * eagleScale)
                )
            }
        }

        // Dynamic face-down cards coordinated seamlessly across Phases 2 -> 3 -> 4 -> 5!
        val cardSpreadBase = when {
            count <= 1 -> 0f
            count == 2 -> 24f
            else -> (56f / (count - 1).coerceAtLeast(1)).coerceAtLeast(14f)
        }
        val staggerStep = (0.11f / count.coerceAtLeast(1)).coerceIn(0.025f, 0.055f)
        for (i in 0 until count) {
            val centeredIdx = i - (count - 1) * 0.5f
            val holdOffsetX = centeredIdx * cardSpreadBase * eagleScale
            val holdOffsetY = eagleSizePx * 0.18f * eagleScale + kotlin.math.abs(centeredIdx) * 4f
            val holdPos = Offset(eaglePos.x + holdOffsetX, eaglePos.y + holdOffsetY)

            val cardPos: Offset?
            val cardAlpha: Float
            val cardScale: Float
            val cardRot: Float

            when {
                // Phase 2: Staggered lift & curved telekinetic pull from rival's hand -> Senú
                p in 0.25f..0.44f -> {
                    val startAt = 0.25f + i * staggerStep
                    val endAt = (startAt + 0.13f).coerceAtMost(0.44f)
                    if (p < startAt) {
                        cardPos = null
                        cardAlpha = 0f
                        cardScale = 0.8f
                        cardRot = 0f
                    } else {
                        val u = ojoSmooth(startAt, endAt, p)
                        val ctrl = Offset(
                            x = (tgtPos.x + holdPos.x) * 0.5f + centeredIdx * 24f,
                            y = minOf(tgtPos.y, holdPos.y) - 34f
                        )
                        cardPos = ojoQuadBezier(tgtPos, ctrl, holdPos, u)
                        cardAlpha = (u / 0.18f).coerceIn(0f, 1f)
                        cardScale = 0.78f + u * 0.18f
                        cardRot = (1f - u) * (centeredIdx * 18f - 10f) + u * (centeredIdx * 9f)
                    }
                }
                // Phase 3: Held tightly by Senú as he retreats into the lateral exit portal
                p in 0.44f..0.58f -> {
                    cardPos = holdPos
                    cardAlpha = eagleAlpha
                    cardScale = eagleScale * 0.94f
                    cardRot = centeredIdx * 9f + eagleBankDeg * 0.6f
                }
                // Phase 4: Emerges from the opposite portal fanning smoothly around Senú's grasp
                p in 0.58f..0.74f -> {
                    val swirl = if (reducedMotion) 0f else sin((p - 0.58f) * 18f + i) * 5f
                    cardPos = Offset(holdPos.x + centeredIdx * 4f, holdPos.y - 6f + swirl)
                    cardAlpha = eagleAlpha
                    cardScale = eagleScale * 0.96f
                    cardRot = centeredIdx * 11f + eagleBankDeg * 0.5f
                }
                // Phase 5: Staggered individual release & curved glide into the activator's hand!
                p in 0.74f..0.90f -> {
                    val startAt = 0.74f + i * staggerStep
                    val endAt = (startAt + 0.11f).coerceAtMost(0.90f)
                    val u = ojoSmooth(startAt, endAt, p)
                    if (u >= 0.99f) {
                        cardPos = null
                        cardAlpha = 0f
                        cardScale = 0.8f
                        cardRot = 0f
                    } else {
                        val ctrl = Offset(
                            x = (holdPos.x + actPos.x) * 0.5f - centeredIdx * 28f,
                            y = minOf(holdPos.y, actPos.y) - 36f
                        )
                        cardPos = ojoQuadBezier(holdPos, ctrl, actPos, u)
                        cardAlpha = (1f - ojoSmooth(0.84f, 1.0f, u)).coerceIn(0f, 1f)
                        cardScale = 0.96f - u * 0.16f
                        cardRot = (1f - u) * (centeredIdx * 11f) + u * (centeredIdx * 4f)
                    }
                }
                else -> {
                    cardPos = null
                    cardAlpha = 0f
                    cardScale = 0.8f
                    cardRot = 0f
                }
            }

            if (cardPos != null && cardAlpha > 0.01f) {
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (cardPos.x + cameraShake.x - halfW).roundToInt(),
                                (cardPos.y + cameraShake.y - halfH).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            alpha = cardAlpha
                            scaleX = cardScale
                            scaleY = cardScale
                            rotationZ = cardRot
                            shadowElevation = 10f
                        }
                )
            }
        }

        // Articulated hand-drawn Senú eagle sprite reused cleanly across all 5 phases
        if (eagleAlpha > 0.01f) {
            SenuEagleSprite(
                flapPhase = if (reducedMotion) 0.45f else flapPhase,
                wingSpread = wingSpread,
                flapAmplitude = if (reducedMotion) 0.22f else flapAmp,
                alpha = eagleAlpha,
                eyeGlow = eyeGlow,
                flipHorizontal = eagleFlip,
                talonsClosed = talonsClosed,
                modifier = Modifier
                    .size(eagleSizeDp)
                    .offset {
                        IntOffset(
                            (eaglePos.x + cameraShake.x - eagleSizePx * 0.5f).roundToInt(),
                            (eaglePos.y + cameraShake.y - eagleSizePx * 0.5f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = eagleScale
                        scaleY = eagleScale
                        rotationZ = eagleBankDeg
                    }
            )
        }

        // Subtle, unobtrusive top status pill showing exchange count
        val pillAlpha = sin(p * PI).toFloat().coerceIn(0f, 1f)
        if (pillAlpha > 0.05f) {
            Surface(
                color = Color(0xEB1A120A),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.3.dp, AntiqueGoldBright),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .graphicsLayer { alpha = pillAlpha }
            ) {
                Text(
                    text = "Ojo de Senú · $count ↔ $count",
                    color = AntiqueGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawSummoningSeal(
    center: Offset,
    radius: Float,
    spinDeg: Float,
    alpha: Float,
    tintPrimary: Color,
    tintSecondary: Color
) {
    val ovalH = radius * 0.46f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(tintSecondary.copy(alpha = 0.34f * alpha), Color.Transparent),
            center = center,
            radius = radius * 1.2f
        ),
        topLeft = Offset(center.x - radius * 1.1f, center.y - ovalH * 1.1f),
        size = Size(radius * 2.2f, ovalH * 2.2f)
    )
    drawOval(
        color = tintPrimary.copy(alpha = 0.85f * alpha),
        topLeft = Offset(center.x - radius, center.y - ovalH),
        size = Size(radius * 2f, ovalH * 2f),
        style = Stroke(width = 2.6f)
    )
    drawOval(
        color = tintSecondary.copy(alpha = 0.72f * alpha),
        topLeft = Offset(center.x - radius * 0.72f, center.y - ovalH * 0.72f),
        size = Size(radius * 1.44f, ovalH * 1.44f),
        style = Stroke(width = 1.8f)
    )
    val rad = Math.toRadians(spinDeg.toDouble())
    for (k in 0 until 6) {
        val a = rad + k * (PI / 3.0)
        val px = center.x + cos(a).toFloat() * radius * 0.88f
        val py = center.y + sin(a).toFloat() * ovalH * 0.88f
        drawCircle(
            color = tintPrimary.copy(alpha = 0.88f * alpha),
            radius = 3.2f,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawArcanePortal(
    center: Offset,
    radiusW: Float,
    radiusH: Float,
    spinRad: Float,
    alpha: Float,
    outerColor: Color,
    innerColor: Color
) {
    if (radiusW <= 1f || radiusH <= 1f || alpha <= 0.01f) return
    // Dark void core
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xF507030B).copy(alpha = alpha),
                outerColor.copy(alpha = 0.52f * alpha),
                Color.Transparent
            ),
            center = center,
            radius = maxOf(radiusW, radiusH) * 1.25f
        ),
        topLeft = Offset(center.x - radiusW * 1.25f, center.y - radiusH * 1.25f),
        size = Size(radiusW * 2.5f, radiusH * 2.5f)
    )
    // Bright energy rim
    drawOval(
        color = innerColor.copy(alpha = 0.90f * alpha),
        topLeft = Offset(center.x - radiusW, center.y - radiusH),
        size = Size(radiusW * 2f, radiusH * 2f),
        style = Stroke(width = 3.2f)
    )
    drawOval(
        color = outerColor.copy(alpha = 0.72f * alpha),
        topLeft = Offset(center.x - radiusW * 1.22f, center.y - radiusH * 1.15f),
        size = Size(radiusW * 2.44f, radiusH * 2.30f),
        style = Stroke(width = 1.6f)
    )
    // Swirling vortex wisps
    for (k in 0 until 8) {
        val a = spinRad + k * (2.0 * PI / 8.0)
        val rx = radiusW * 0.72f
        val ry = radiusH * 0.72f
        val p1 = Offset(center.x + cos(a).toFloat() * rx, center.y + sin(a).toFloat() * ry)
        val p2 = Offset(center.x + cos(a + 0.45).toFloat() * rx * 0.45f, center.y + sin(a + 0.45).toFloat() * ry * 0.45f)
        drawLine(
            color = innerColor.copy(alpha = 0.55f * alpha),
            start = p1,
            end = p2,
            strokeWidth = 2.0f,
            cap = StrokeCap.Round
        )
    }
}

private fun ojoSmooth(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun ojoEaseOutCubic(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun ojoQuadBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
}
