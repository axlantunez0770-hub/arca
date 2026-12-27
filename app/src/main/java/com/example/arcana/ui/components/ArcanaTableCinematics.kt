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
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 1) PIERDE TURNO — Proyectil directo desde el descarte hacia el jugador afectado, SIN rebote.
 *    - Se forma con energía carmesí en el origen.
 *    - Viaja en línea recta fluida directo al personaje.
 *    - Impacta con una onda de choque limpia y se disipa en partículas.
 */
@Composable
fun PierdeTurnoSeatOverlay(
    eventId: Long,
    targetPos: Offset,
    progressProvider: () -> Float,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean = false,
    originPos: Offset = Offset(targetPos.x, targetPos.y - 220f),
    durationMs: Long = 1050L
) {
    val density = LocalDensity.current
    val safeDur = durationMs.coerceIn(650L, 1400L)

    LaunchedEffect(eventId) {
        val key = "skip_$eventId"
        skillAudio?.playSkipCharge("${key}_c")
        delay((safeDur * 0.50f).toLong())
        skillAudio?.playSkipImpact("${key}_i")
        delay((safeDur * 0.28f).toLong())
        skillAudio?.playSkipDissipate("${key}_d")
    }

    val radiusBase = with(density) { 27.dp.toPx() }
    val impactOffsetY = with(density) { 10.dp.toPx() }
    val trailPath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val impactPos = Offset(targetPos.x, targetPos.y - impactOffsetY)
        val fadeIn = (p / 0.14f).coerceIn(0f, 1f)
        val fadeOut = (1f - ((p - 0.76f) / 0.24f).coerceIn(0f, 1f))

        // Phase windows: 0..0.22 form at origin, 0.22..0.52 direct launch, 0.52..0.76 impact hold, 0.76..1.0 dissipate
        val formT = (p / 0.22f).coerceIn(0f, 1f)
        val flightT = ((p - 0.22f) / 0.30f).coerceIn(0f, 1f)
        val impactT = ((p - 0.52f) / 0.24f).coerceIn(0f, 1f)
        val dissT = ((p - 0.76f) / 0.24f).coerceIn(0f, 1f)

        // Smooth acceleration with zero overshoot or bounce
        val easedFlight = flightT * flightT
        val travel = if (p < 0.22f) 0f else if (p < 0.52f) easedFlight.coerceIn(0f, 1f) else 1f
        val curX = originPos.x + (impactPos.x - originPos.x) * travel
        val curY = originPos.y + (impactPos.y - originPos.y) * travel

        // Subtle spotlight darkening on the impacted character
        if (p > 0.32f) {
            val focusIn = ((p - 0.32f) / 0.20f).coerceIn(0f, 1f)
            val vigAlpha = (focusIn * fadeOut * 0.42f).coerceIn(0f, 0.45f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x9908020A).copy(alpha = vigAlpha * 0.65f),
                        Color(0xCC050107).copy(alpha = vigAlpha)
                    ),
                    center = impactPos,
                    radius = radiusBase * 5.2f
                )
            )
        }

        // Direct crimson energy trail behind the projectile during launch
        if (p in 0.22f..0.58f) {
            val trailAlpha = (1f - ((p - 0.48f) / 0.10f).coerceIn(0f, 1f)) * 0.72f
            val tailStart = (travel - 0.46f).coerceAtLeast(0f)
            val tailX = originPos.x + (impactPos.x - originPos.x) * tailStart
            val tailY = originPos.y + (impactPos.y - originPos.y) * tailStart
            trailPath.reset()
            trailPath.moveTo(tailX, tailY)
            trailPath.lineTo(curX, curY)
            drawPath(
                path = trailPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, ArcaneCrimson.copy(alpha = trailAlpha * 0.65f), Color(0xFFFF7A90).copy(alpha = trailAlpha)),
                    start = Offset(tailX, tailY),
                    end = Offset(curX, curY)
                ),
                style = Stroke(width = radiusBase * 0.92f, cap = StrokeCap.Round)
            )
            drawPath(
                path = trailPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = trailAlpha * 0.55f)),
                    start = Offset(tailX, tailY),
                    end = Offset(curX, curY)
                ),
                style = Stroke(width = radiusBase * 0.24f, cap = StrokeCap.Round)
            )
        }

        // Impact seal & clean shockwave rings squarely at the affected seat (no rebound)
        if (p >= 0.52f && p <= 0.90f) {
            val wt = ((p - 0.52f) / 0.38f).coerceIn(0f, 1f)
            val wAlpha = (1f - wt).coerceIn(0f, 1f)
            drawCircle(
                color = ArcaneCrimson.copy(alpha = 0.78f * wAlpha),
                radius = radiusBase * (0.85f + wt * 2.0f),
                center = impactPos,
                style = Stroke(width = (1f - wt) * 7f + 1.5f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f * wAlpha),
                radius = radiusBase * (0.60f + wt * 1.25f),
                center = impactPos,
                style = Stroke(width = (1f - wt) * 3.5f + 1f)
            )
            drawOval(
                color = ArcaneCrimson.copy(alpha = 0.28f * fadeOut),
                topLeft = Offset(targetPos.x - radiusBase * 1.3f, targetPos.y - radiusBase * 0.45f),
                size = Size(radiusBase * 2.6f, radiusBase * 1.05f)
            )
        }

        // Forming halo at origin before launch
        if (p < 0.26f) {
            val ringAlpha = sin(formT * PI).toFloat() * 0.65f
            drawCircle(
                color = ArcaneCrimson.copy(alpha = ringAlpha),
                radius = radiusBase * (1.6f - formT * 0.55f),
                center = originPos,
                style = Stroke(width = 3.2f)
            )
        }

        // 3D beveled Ø symbol traveling strictly straight and settling cleanly at impactPos
        val symScale = when {
            p < 0.22f -> 0.42f + formT * 0.58f
            p < 0.52f -> 1.0f - flightT * 0.04f
            p < 0.76f -> 1.06f - impactT * 0.08f
            else -> 0.98f + dissT * 0.18f
        }
        val symAlpha = (fadeIn * (1f - dissT * 1.1f)).coerceIn(0f, 1f)

        if (symAlpha > 0.01f) {
            withTransform({
                translate(left = curX, top = curY)
                scale(scaleX = symScale, scaleY = symScale)
            }) {
                drawSkipSymbol3D(radius = radiusBase, alpha = symAlpha, pulse = (1f - impactT).coerceIn(0f, 1f) * 0.6f)
            }
        }

        // Controlled smoke & ember dissipation straight around impact point
        if (dissT > 0.01f) {
            val smokeCount = if (reducedMotion) 6 else 12
            for (i in 0 until smokeCount) {
                val angle = i * (2.0 * PI / smokeCount) + 0.25
                val dist = dissT * radiusBase * (1.75f + (i % 3) * 0.35f)
                val sx = impactPos.x + cos(angle).toFloat() * dist
                val sy = impactPos.y + sin(angle).toFloat() * dist * 0.75f - dissT * 16f
                val sAlpha = (1f - dissT) * 0.72f
                val col = when {
                    i % 3 == 0 -> Color(0xFFFF4D6B)
                    i % 3 == 1 -> Color(0xFF3A1019)
                    else -> Color(0xFFFFD580)
                }
                drawCircle(
                    color = col.copy(alpha = sAlpha),
                    radius = (1f - dissT * 0.5f) * (if (i % 3 == 1) 9f else 4.5f),
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

private fun DrawScope.drawSkipSymbol3D(radius: Float, alpha: Float, pulse: Float) {
    // Soft crimson atmospheric glow behind the relief symbol
    drawCircle(
        color = ArcaneCrimson.copy(alpha = 0.30f * alpha + (0.08f * pulse * alpha).coerceAtLeast(0f)),
        radius = radius * 1.48f,
        center = Offset.Zero
    )
    // Extruded dark 3D back bevel layers
    val depthSteps = 3
    for (d in depthSteps downTo 1) {
        val off = Offset(d * 1.5f, d * 2.0f)
        val shade = lerp(Color(0xFF28050D), Color(0xFF5D0E1D), 1f - d.toFloat() / depthSteps)
        drawCircle(shade.copy(alpha = alpha), radius = radius * 0.96f, center = off, style = Stroke(width = radius * 0.34f))
        drawLine(
            color = shade.copy(alpha = alpha),
            start = Offset(-radius * 0.66f + off.x, radius * 0.66f + off.y),
            end = Offset(radius * 0.66f + off.x, -radius * 0.66f + off.y),
            strokeWidth = radius * 0.32f,
            cap = StrokeCap.Round
        )
    }

    // Front glossy crimson face with dark metallic rim
    drawCircle(
        color = Color(0xFF1A040A).copy(alpha = 0.72f * alpha),
        radius = radius * 0.86f,
        center = Offset.Zero
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF6B81), Color(0xFFD61D39), Color(0xFF7D0D1F)),
            start = Offset(-radius, -radius),
            end = Offset(radius, radius)
        ),
        radius = radius * 0.96f,
        center = Offset.Zero,
        style = Stroke(width = radius * 0.33f)
    )
    // Specular edge bevel on ring
    drawArc(
        color = Color(0xFFFFD8DF).copy(alpha = 0.80f * alpha),
        startAngle = 195f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(-radius * 0.98f, -radius * 0.98f),
        size = Size(radius * 1.96f, radius * 1.96f),
        style = Stroke(width = radius * 0.08f, cap = StrokeCap.Round)
    )
    // Diagonal beveled slash
    drawLine(
        color = Color(0xFF420612).copy(alpha = alpha),
        start = Offset(-radius * 0.65f, radius * 0.65f),
        end = Offset(radius * 0.65f, -radius * 0.65f),
        strokeWidth = radius * 0.35f,
        cap = StrokeCap.Round
    )
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF7A90), Color(0xFFE01E3A), Color(0xFF8E0F24)),
            start = Offset(-radius * 0.7f, radius * 0.7f),
            end = Offset(radius * 0.7f, -radius * 0.7f)
        ),
        start = Offset(-radius * 0.64f, radius * 0.64f),
        end = Offset(radius * 0.64f, -radius * 0.64f),
        strokeWidth = radius * 0.27f,
        cap = StrokeCap.Round
    )
    // Crisp specular highlight line across slash
    drawLine(
        color = Color(0xFFFFE4EA).copy(alpha = 0.82f * alpha),
        start = Offset(-radius * 0.56f, radius * 0.52f),
        end = Offset(radius * 0.52f, -radius * 0.56f),
        strokeWidth = radius * 0.07f,
        cap = StrokeCap.Round
    )
}

/**
 * 2) REVERSA — Animación moderada, elegante y clara entre mazo y descarte:
 *    aparece suavemente, se ilumina del color de la carta, realiza un giro limpio de 180°
 *    y confirma el cambio de dirección sin exageraciones ni sacudidas.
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

    LaunchedEffect(eventId) {
        val key = "rev_$eventId"
        skillAudio?.playReverseAppear("${key}_a")
        delay(320L)
        skillAudio?.playReverseSpin("${key}_s")
        delay(420L)
        skillAudio?.playReverseConfirm(cardColor, "${key}_cf")
    }

    val baseR = with(density) { 36.dp.toPx() }
    val arrowPath = remember { Path() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progressProvider().coerceIn(0f, 1f)
        val dirSign = if (direction == TurnDirection.COUNTER_CLOCKWISE) -1f else 1f

        // Smooth calm windows: 0..0.22 appear, 0.18..0.44 illuminate, 0.28..0.76 gentle 180° turn, 0.76..1.0 fade
        val appearT = (p / 0.22f).coerceIn(0f, 1f)
        val colorT = ((p - 0.14f) / 0.30f).coerceIn(0f, 1f)
        val spinT = ((p - 0.26f) / 0.50f).coerceIn(0f, 1f)
        val dissT = ((p - 0.76f) / 0.24f).coerceIn(0f, 1f)

        val easedSpin = spinT * spinT * (3f - 2f * spinT)
        val currentColor = lerp(Color(0xFF1F1A26), targetTint, colorT)
        val edgeColor = lerp(Color(0xFF4A4354), Color.White, colorT * 0.65f)
        val scale = when {
            p < 0.22f -> 0.78f + appearT * 0.22f
            p < 0.76f -> 1.0f + sin(spinT * PI).toFloat() * 0.06f
            else -> 1.0f + dissT * 0.10f
        }
        val spinDeg = dirSign * easedSpin * 180f
        val alpha = (appearT * (1f - dissT * 1.05f)).coerceIn(0f, 1f)

        // Gentle colored ambient halo between draw & discard piles
        if (colorT > 0.05f && alpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        targetTint.copy(alpha = 0.26f * colorT * alpha),
                        targetTint.copy(alpha = 0.08f * colorT * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseR * 1.95f
                ),
                center = center,
                radius = baseR * 1.95f
            )
        }

        // Single clean thin confirmation ring expanding moderately
        if (spinT > 0.08f && dissT < 1f) {
            val rAlpha = (1f - spinT * 0.70f) * (1f - dissT) * 0.58f
            drawCircle(
                color = currentColor.copy(alpha = rAlpha),
                radius = baseR * (1.02f + easedSpin * 0.58f),
                center = center,
                style = Stroke(width = 3.8f * (1f - easedSpin * 0.45f) + 1f)
            )
        }

        if (alpha > 0.01f) {
            withTransform({
                translate(left = center.x, top = center.y)
                scale(scaleX = scale, scaleY = scale)
                rotate(degrees = spinDeg, pivot = Offset.Zero)
            }) {
                // Soft grounding shadow
                drawCircle(
                    color = Color(0x88050208).copy(alpha = alpha),
                    radius = baseR * 1.01f,
                    center = Offset(2f, 5f)
                )
                // Clean matte emblem disc
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lerp(Color(0xFF282430), targetTint.copy(alpha = 0.24f), colorT),
                            Color(0xFF100C15)
                        ),
                        center = Offset(-baseR * 0.2f, -baseR * 0.2f),
                        radius = baseR * 1.2f
                    ),
                    radius = baseR,
                    center = Offset.Zero
                )
                drawCircle(
                    color = lerp(Color(0xFF453F4E), targetTint, colorT).copy(alpha = alpha * 0.90f),
                    radius = baseR,
                    center = Offset.Zero,
                    style = Stroke(width = 3.2f)
                )

                // Twin curved reverse arrows inside emblem
                val arcR = baseR * 0.58f
                val strokeW = baseR * 0.20f
                listOf(18f, 198f).forEach { startDeg ->
                    val sweepDeg = 122f
                    drawArc(
                        color = currentColor.copy(alpha = alpha),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(-arcR, -arcR),
                        size = Size(arcR * 2f, arcR * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = edgeColor.copy(alpha = alpha * 0.58f),
                        startAngle = startDeg + 10f,
                        sweepAngle = sweepDeg - 20f,
                        useCenter = false,
                        topLeft = Offset(-arcR, -arcR - 1f),
                        size = Size(arcR * 2f, arcR * 2f),
                        style = Stroke(width = strokeW * 0.24f, cap = StrokeCap.Round)
                    )

                    val tipDeg = if (dirSign > 0f) startDeg + sweepDeg else startDeg
                    val rad = Math.toRadians(tipDeg.toDouble())
                    val tip = Offset(arcR * cos(rad).toFloat(), arcR * sin(rad).toFloat())
                    val tx = -arcR * sin(rad).toFloat() * dirSign
                    val ty = arcR * cos(rad).toFloat() * dirSign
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
                    arrowPath.lineTo(tip.x - ux * hl * 0.25f, tip.y - uy * hl * 0.25f)
                    arrowPath.lineTo(tip.x - ux * hl * 0.55f - nx * ww, tip.y - uy * hl * 0.55f - ny * ww)
                    arrowPath.close()
                    drawPath(arrowPath, currentColor.copy(alpha = alpha))
                }
            }
        }

        // A few delicate closing sparks matching the Reverse card color
        if (dissT > 0.02f && !reducedMotion) {
            val count = 8
            for (i in 0 until count) {
                val angle = i * (2.0 * PI / count) + dissT * 0.65 * dirSign
                val dist = baseR * (0.85f + dissT * 0.90f)
                val pt = Offset(center.x + cos(angle).toFloat() * dist, center.y + sin(angle).toFloat() * dist)
                val pAlpha = (1f - dissT).coerceIn(0f, 1f) * 0.65f
                drawCircle(
                    color = (if (i % 2 == 0) Color.White else targetTint).copy(alpha = pAlpha),
                    radius = (1f - dissT * 0.5f) * 3.8f,
                    center = pt
                )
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
