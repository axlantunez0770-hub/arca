package com.example.arcana.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Esfera espectral de transferencia de turno:
 * - Esfera luminosa translúcida, sobrenatural y elegante con profundidad vítrea y halo suave.
 * - SIN cola blanca ni estela en cinta.
 * - Movimiento fluido y discreto siguiendo la dirección de juego (horaria/antihoraria),
 *   culminando con una clara iluminación del jugador destino.
 */
@Composable
fun SoulTurnTransferOverlay(
    progressProvider: () -> Float,
    startPos: Offset,
    endPos: Offset,
    tableCenter: Offset,
    activeColor: CardColor,
    direction: TurnDirection = TurnDirection.CLOCKWISE
) {
    val activeAccent = cardColorAccent(activeColor)
    val ctrl = remember(startPos, endPos, tableCenter, direction) {
        val midX = (startPos.x + endPos.x) * 0.5f
        val midY = (startPos.y + endPos.y) * 0.5f
        val dx = endPos.x - startPos.x
        val dy = endPos.y - startPos.y
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val dirSign = if (direction == TurnDirection.CLOCKWISE) 1f else -1f
        val archLift = (len * 0.20f).coerceIn(28f, 96f)
        Offset(
            x = midX * 0.68f + tableCenter.x * 0.32f + nx * archLift * dirSign * 0.5f,
            y = midY * 0.68f + tableCenter.y * 0.32f + ny * archLift * dirSign * 0.5f - 24f
        )
    }

    fun bezier(u: Float): Offset {
        val inv = 1f - u
        return Offset(
            x = inv * inv * startPos.x + 2f * inv * u * ctrl.x + u * u * endPos.x,
            y = inv * inv * startPos.y + 2f * inv * u * ctrl.y + u * u * endPos.y
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val progress = progressProvider()
        if (progress !in 0.001f..0.999f) return@Canvas
        // Smooth ease-in-out glide so movement feels ethereal and calm
        val eased = progress * progress * (3f - 2f * progress)
        val orbPos = bezier(eased)
        val enterFade = (progress / 0.14f).coerceIn(0f, 1f)
        val exitFade = ((1f - progress) / 0.18f).coerceIn(0f, 1f)
        val orbAlpha = enterFade * exitFade
        val breathe = 1f + sin(progress * PI * 2f).toFloat() * 0.10f
        val spectralCyan = Color(0xFF8DE9FF)
        val spectralMist = Color(0xFFA97BFF)

        // 1. Soft departure halo at outgoing player seat (no noise)
        if (progress < 0.42f) {
            val dep = (progress / 0.42f).coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spectralMist.copy(alpha = (1f - dep) * 0.34f), Color.Transparent),
                    center = startPos,
                    radius = 28f + dep * 46f
                ),
                radius = 28f + dep * 46f,
                center = startPos
            )
            drawCircle(
                color = spectralCyan.copy(alpha = (1f - dep) * 0.42f),
                radius = 20f + dep * 42f,
                center = startPos,
                style = Stroke(width = 2.6f * (1f - dep) + 0.8f)
            )
        }

        // 2. Ethereal translucent Spectral Orb (ZERO tail / ZERO ribbon!)
        val outerR = 64f * breathe
        val midR = 40f * breathe
        val coreR = 23f * breathe

        // Deep outer ambient aura blending violet & active color softly
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    spectralCyan.copy(alpha = 0.28f * orbAlpha),
                    spectralMist.copy(alpha = 0.20f * orbAlpha),
                    activeAccent.copy(alpha = 0.12f * orbAlpha),
                    Color.Transparent
                ),
                center = orbPos,
                radius = outerR
            ),
            radius = outerR,
            center = orbPos
        )

        // Subtle ethereal floating halo ring tilting gently around the orb
        rotate(degrees = progress * 140f, pivot = orbPos) {
            drawOval(
                color = spectralCyan.copy(alpha = 0.44f * orbAlpha),
                topLeft = Offset(orbPos.x - coreR * 1.48f, orbPos.y - coreR * 0.62f),
                size = Size(coreR * 2.96f, coreR * 1.24f),
                style = Stroke(width = 2.0f)
            )
        }
        rotate(degrees = -progress * 110f + 55f, pivot = orbPos) {
            drawOval(
                color = spectralMist.copy(alpha = 0.36f * orbAlpha),
                topLeft = Offset(orbPos.x - coreR * 1.32f, orbPos.y - coreR * 0.54f),
                size = Size(coreR * 2.64f, coreR * 1.08f),
                style = Stroke(width = 1.6f)
            )
        }

        // Translucent glassy spectral sphere shell
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFEAFBFF).copy(alpha = 0.55f * orbAlpha),
                    spectralCyan.copy(alpha = 0.38f * orbAlpha),
                    spectralMist.copy(alpha = 0.32f * orbAlpha),
                    Color(0xFF1F2758).copy(alpha = 0.18f * orbAlpha)
                ),
                center = Offset(orbPos.x - coreR * 0.25f, orbPos.y - coreR * 0.28f),
                radius = midR * 0.92f
            ),
            radius = coreR,
            center = orbPos
        )

        // Delicate crystalline rim edge
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFEBFBFF).copy(alpha = 0.72f * orbAlpha),
                    spectralCyan.copy(alpha = 0.40f * orbAlpha),
                    spectralMist.copy(alpha = 0.62f * orbAlpha)
                ),
                start = Offset(orbPos.x - coreR, orbPos.y - coreR),
                end = Offset(orbPos.x + coreR, orbPos.y + coreR)
            ),
            radius = coreR,
            center = orbPos,
            style = Stroke(width = 2.2f)
        )

        // Soft inner core & crescent specular sheen for glassy depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF6FEFF).copy(alpha = 0.88f * orbAlpha),
                    spectralCyan.copy(alpha = 0.52f * orbAlpha),
                    Color.Transparent
                ),
                center = orbPos,
                radius = coreR * 0.68f
            ),
            radius = coreR * 0.68f,
            center = orbPos
        )
        drawArc(
            color = Color.White.copy(alpha = 0.66f * orbAlpha),
            startAngle = 200f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(orbPos.x - coreR * 0.72f, orbPos.y - coreR * 0.72f),
            size = Size(coreR * 1.44f, coreR * 1.44f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )

        // Tiny orbiting mist motes inside the orb's aura (3 subtle specks, zero tail)
        for (m in 0..2) {
            val ang = progress * 2f * PI + m * (2f * PI / 3f)
            val mR = coreR * 1.24f
            val mp = Offset(
                orbPos.x + cos(ang).toFloat() * mR,
                orbPos.y + sin(ang).toFloat() * (mR * 0.82f)
            )
            drawCircle(
                color = (if (m == 0) AntiqueGoldBright else spectralCyan).copy(alpha = 0.58f * orbAlpha),
                radius = 3.2f,
                center = mp
            )
        }

        // 3. Clear arrival spotlight bloom illuminating the new active player seat
        if (progress > 0.58f) {
            val wave = ((progress - 0.58f) / 0.42f).coerceIn(0f, 1f)
            val fade = 1f - wave * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE6FAFF).copy(alpha = 0.46f * fade),
                        spectralCyan.copy(alpha = 0.28f * fade),
                        AntiqueGoldBright.copy(alpha = 0.20f * fade),
                        Color.Transparent
                    ),
                    center = endPos,
                    radius = 58f + wave * 64f
                ),
                radius = 58f + wave * 64f,
                center = endPos
            )
            drawCircle(
                color = spectralCyan.copy(alpha = (1f - wave) * 0.78f),
                radius = 28f + wave * 76f,
                center = endPos,
                style = Stroke(width = 3.6f * (1f - wave) + 1.2f)
            )
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = (1f - wave) * 0.66f),
                radius = 18f + wave * 54f,
                center = endPos,
                style = Stroke(width = 2.6f * (1f - wave) + 1f)
            )
        }
    }
}

/**
 * Anima múltiples envíos simultáneos y escalonados de cartas (2, 5, 6, 8, etc.)
 * viajando físicamente desde el mazo de robo hacia la posición exacta de cada jugador
 * que recibió cartas por robo normal, habilidad o penitencia.
 */
@Composable
fun MultiCardFlightOverlay(
    flights: List<VisualEvent>,
    players: List<Player>,
    seatCoords: List<Offset>,
    drawPileCenter: Offset
) {
    if (flights.isEmpty()) return
    val density = LocalDensity.current
    val halfW = with(density) { 18.dp.toPx() }
    val halfH = with(density) { 26.dp.toPx() }
    val badgeHalfW = with(density) { 26.dp.toPx() }
    val badgeHalfH = with(density) { 14.dp.toPx() }
    val badgeLiftPx = with(density) { 58.dp.toPx() }
    val lateralUnitPx = with(density) { 14.dp.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        flights.forEach { event ->
            key(event.id) {
                val progress = remember(event.id) { Animatable(0f) }
                LaunchedEffect(event.id) {
                    progress.snapTo(0f)
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = event.durationMs.toInt().coerceIn(550, 2600),
                            easing = LinearEasing
                        )
                    )
                }
                val actorIdx = event.actorId?.let { aid -> players.indexOfFirst { it.id == aid } } ?: -1
                val targetIdx = players.indexOfFirst { it.id == event.targetId }
                val start = if (event.type == VisualEventType.CARD_STEAL && actorIdx >= 0) {
                    seatCoords.getOrNull(actorIdx) ?: drawPileCenter
                } else drawPileCenter
                val end = seatCoords.getOrNull(targetIdx) ?: Offset(drawPileCenter.x, drawPileCenter.y + 180f)
                val totalCards = event.amount.coerceIn(1, 8)
                val stagger = if (totalCards <= 1) 0f else (0.48f / (totalCards - 1).coerceAtLeast(1)).coerceAtMost(0.11f)
                val singleSpan = (1f - stagger * (totalCards - 1)).coerceAtLeast(0.38f)

                val isPenalty = event.type == VisualEventType.PENALTY_PLUS_TWO
                val labelText = event.label.ifBlank { "+${event.amount.coerceAtLeast(1)}" }
                val settleSeed = ((event.id % 7) - 3).toFloat()

                for (i in 0 until totalCards) {
                    val lateral = ((i % 3) - 1) * lateralUnitPx
                    val peakLiftPx = with(density) { (38 + (i % 3) * 12).dp.toPx() }
                    val tiltBase = (i - (totalCards - 1) * 0.5f) * 5.5f + settleSeed * 1.4f

                    ArcanaCardBack(
                        width = 36.dp,
                        height = 52.dp,
                        modifier = Modifier.graphicsLayer {
                            val rawT = ((progress.value - i * stagger) / singleSpan).coerceIn(0f, 1f)
                            val eased = FastOutSlowInEasing.transform(rawT)
                            val arcSin = sin(eased * PI).toFloat()
                            val x = start.x + (end.x - start.x) * eased + arcSin * lateral
                            val y = start.y + (end.y - start.y) * eased - arcSin * peakLiftPx
                            translationX = x - halfW
                            translationY = y - halfH
                            rotationZ = (1f - eased) * (-12f) + eased * (tiltBase + 18f)
                            val sc = (1.02f + arcSin * 0.14f - eased * 0.14f).coerceIn(0.82f, 1.22f)
                            scaleX = sc
                            scaleY = sc
                            alpha = when {
                                rawT <= 0.004f || rawT >= 0.996f -> 0f
                                rawT < 0.12f -> rawT / 0.12f
                                rawT > 0.84f -> (1f - rawT) / 0.16f
                                else -> 1f
                            }.coerceIn(0f, 1f)
                            shadowElevation = 6f + arcSin * 6f
                        }
                    )
                }

                // Glowing +N label riding cleanly along the card stream (GPU-only updates)
                Surface(
                    color = if (isPenalty) Color(0xE86E101E) else Color(0xE81C1426),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (isPenalty) Color(0xFFFFB0BD) else AntiqueGoldBright),
                    modifier = Modifier.graphicsLayer {
                        val t = progress.value
                        val badgeEased = FastOutSlowInEasing.transform(t.coerceIn(0f, 0.92f))
                        val bx = start.x + (end.x - start.x) * badgeEased
                        val by = start.y + (end.y - start.y) * badgeEased - sin(badgeEased * PI).toFloat() * badgeLiftPx
                        translationX = bx - badgeHalfW
                        translationY = by - badgeHalfH
                        alpha = when {
                            t < 0.14f -> t / 0.14f
                            t > 0.78f -> (1f - t) / 0.22f
                            else -> 1f
                        }.coerceIn(0f, 1f)
                    }
                ) {
                    Text(
                        text = labelText,
                        color = if (isPenalty) Color.White else AntiqueGoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Capa de efectos visuales sincronizados sobre la mesa medieval:
 * vuelo de carta jugada/robada, Pierde Turno, Reversa multicapa, cambio de color, ruleta y reciclaje.
 */
@Composable
fun TableVisualEventOverlay(
    event: VisualEvent,
    players: List<Player>,
    seatCoords: List<Offset>,
    center: Offset,
    drawPileCenter: Offset = center,
    discardPileCenter: Offset = center,
    skillAudio: com.example.arcana.audio.ArcanaSkillAudio? = null,
    reducedMotion: Boolean = false,
    pendingForcedSkips: Map<String, Int> = emptyMap()
) {
    val progress = remember(event.id) { Animatable(0f) }
    LaunchedEffect(event.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = event.durationMs.toInt().coerceIn(280, 3200),
                easing = FastOutSlowInEasing
            )
        )
    }
    val density = LocalDensity.current

    when (event.type) {
        VisualEventType.CARD_PLAYED -> {
            val actorIdx = players.indexOfFirst { it.id == event.actorId }
            val start = seatCoords.getOrNull(actorIdx) ?: Offset(center.x, center.y + 180f)
            val end = discardPileCenter
            val liftPx = with(density) { 48.dp.toPx() }
            val halfW = with(density) { 27.dp.toPx() }
            val halfH = with(density) { 39.dp.toPx() }
            val startTilt = if (actorIdx == 0) -8f else ((actorIdx % 3) - 1) * 14f
            val finalDiscardTilt = ((event.id % 13) - 6).toFloat()
            Box(modifier = Modifier.fillMaxSize()) {
                event.card?.let { c ->
                    ArcanaCardView(
                        card = c,
                        width = 54.dp,
                        height = 78.dp,
                        playable = true,
                        externalLiftHandled = true,
                        modifier = Modifier.graphicsLayer {
                            val p = progress.value
                            val arcLift = sin(p * PI).toFloat() * liftPx
                            translationX = start.x + (end.x - start.x) * p - halfW
                            translationY = start.y + (end.y - start.y) * p - arcLift - halfH
                            rotationZ = startTilt * (1f - p) + finalDiscardTilt * p
                            val sc = 0.90f + sin(p * PI).toFloat() * 0.22f
                            scaleX = sc
                            scaleY = sc
                            alpha = when {
                                p < 0.08f -> p / 0.08f
                                p > 0.88f -> (1f - p) / 0.12f
                                else -> 1f
                            }.coerceIn(0f, 1f)
                            shadowElevation = 6f + sin(p * PI).toFloat() * 10f
                        }
                    )
                }
            }
        }
        VisualEventType.CARD_DRAWN, VisualEventType.PENALTY_PLUS_TWO -> {
            val targetIdx = players.indexOfFirst { it.id == event.targetId }
            val start = drawPileCenter
            val end = seatCoords.getOrNull(targetIdx) ?: Offset(center.x, center.y + 180f)
            val liftPx = with(density) { 42.dp.toPx() }
            val halfW = with(density) { 18.dp.toPx() }
            val halfH = with(density) { 26.dp.toPx() }
            val endTilt = ((targetIdx % 3) - 1) * 10f
            Box(modifier = Modifier.fillMaxSize()) {
                ArcanaCardBack(
                    width = 36.dp,
                    height = 52.dp,
                    modifier = Modifier.graphicsLayer {
                        val p = progress.value
                        val arcLift = sin(p * PI).toFloat() * liftPx
                        translationX = start.x + (end.x - start.x) * p - halfW
                        translationY = start.y + (end.y - start.y) * p - arcLift - halfH
                        rotationZ = (-14f) * (1f - p) + endTilt * p
                        val sc = 1.02f + sin(p * PI).toFloat() * 0.12f - p * 0.10f
                        scaleX = sc
                        scaleY = sc
                        alpha = when {
                            p < 0.08f -> p / 0.08f
                            p > 0.86f -> (1f - p) / 0.14f
                            else -> 1f
                        }.coerceIn(0f, 1f)
                        shadowElevation = 6f + sin(p * PI).toFloat() * 6f
                    }
                )
                if (event.label.isNotBlank()) {
                    Text(
                        text = event.label,
                        color = if (event.type == VisualEventType.PENALTY_PLUS_TWO) ArcaneCrimson else AntiqueGoldBright,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.graphicsLayer {
                            val p = progress.value
                            val arcLift = sin(p * PI).toFloat() * liftPx
                            translationX = start.x + (end.x - start.x) * p - 16f
                            translationY = start.y + (end.y - start.y) * p - arcLift - halfH - 26f
                            alpha = when {
                                p < 0.12f -> p / 0.12f
                                p > 0.72f -> (1f - p) / 0.28f
                                else -> 1f
                            }.coerceIn(0f, 1f)
                        }
                    )
                }
            }
        }
        VisualEventType.SKIP_TURN -> {
            val targetIdx = players.indexOfFirst { it.id == event.targetId }
            val targetPos = seatCoords.getOrNull(targetIdx) ?: Offset(center.x, center.y + 120f)
            PierdeTurnoSeatOverlay(
                eventId = event.id,
                targetPos = targetPos,
                originPos = discardPileCenter,
                durationMs = event.durationMs,
                progressProvider = { progress.value },
                skillAudio = skillAudio,
                reducedMotion = reducedMotion,
                stackCount = (event.targetId?.let { pendingForcedSkips[it] } ?: 1).coerceAtLeast(1)
            )
        }
        VisualEventType.REVERSE_DIR -> {
            ReversaTableOverlay(
                eventId = event.id,
                center = center,
                cardColor = event.color ?: event.card?.color,
                direction = event.direction ?: TurnDirection.CLOCKWISE,
                progressProvider = { progress.value },
                skillAudio = skillAudio,
                reducedMotion = reducedMotion
            )
        }
        VisualEventType.DECK_ROTATION -> {
            DeckRotationChainOverlay(
                eventId = event.id,
                players = players,
                seatCoords = seatCoords,
                tableCenter = center,
                direction = event.direction ?: TurnDirection.CLOCKWISE,
                progressProvider = { progress.value },
                skillAudio = skillAudio,
                reducedMotion = reducedMotion
            )
        }
        VisualEventType.COLOR_CHANGE -> {
            val t = progress.value
            val tint = cardColorAccent(event.color ?: CardColor.ROJO)
            val alpha = (1f - t * 0.85f).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(tint.copy(alpha = 0.52f * alpha), Color.Transparent), center, 80f + t * 240f),
                    center = center,
                    radius = 80f + t * 240f
                )
                drawCircle(tint.copy(alpha = alpha), radius = 52f + t * 170f, center = center, style = Stroke(7f))
            }
        }
        VisualEventType.ROULETTE_SHOT -> {
            val t = progress.value
            val alpha = (1f - t * 0.45f).coerceIn(0f, 1f)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    color = Color(0xE6220B12),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, if (event.isHit) ArcaneCrimson else AntiqueGoldBright),
                    modifier = Modifier.graphicsLayer { this.alpha = alpha }
                ) {
                    Text(
                        text = if (event.targetName.isNotBlank()) "${event.label} · ${event.targetName}" else event.label,
                        color = if (event.isHit) Color(0xFFFFB0BD) else AntiqueGoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
        VisualEventType.DECK_RECYCLED -> {
            val t = progress.value
            val alpha = (1f - t * 0.45f).coerceIn(0f, 1f)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    color = Color(0xE6221810),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, AntiqueGoldBright),
                    modifier = Modifier.graphicsLayer { this.alpha = alpha }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = AntiqueGoldBright, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (event.label.isNotBlank()) event.label else "Mazo reciclado",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
        VisualEventType.CHAINS_LOCKED -> {
            val targetIdx = players.indexOfFirst { it.id == event.targetId }
            val actorIdx = event.actorId?.let { aid -> players.indexOfFirst { it.id == aid } } ?: -1
            val targetPos = seatCoords.getOrNull(targetIdx) ?: Offset(center.x, center.y + 120f)
            val originPos = seatCoords.getOrNull(actorIdx)?.takeIf { actorIdx >= 0 && actorIdx != targetIdx } ?: center
            val density = LocalDensity.current
            val t = progress.value
            val badgeAlpha = (if (t < 0.44f) 0f else if (t > 0.78f) (1f - t) / 0.22f else 1f).coerceIn(0f, 1f)
            val badgeOffsetY = with(density) { 36.dp.toPx() }
            Box(modifier = Modifier.fillMaxSize()) {
                CadenasPerpetuasSeatOverlay(
                    eventId = event.id,
                    originPos = originPos,
                    targetPos = targetPos,
                    progressProvider = { progress.value },
                    reducedMotion = reducedMotion
                )
                if (badgeAlpha > 0.01f && event.amount > 0) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (targetPos.x - 64.dp.toPx()).roundToInt(),
                                    y = (targetPos.y + badgeOffsetY).roundToInt()
                                )
                            }
                            .width(128.dp)
                            .graphicsLayer { alpha = badgeAlpha },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color(0xEC1A1613),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.3.dp, AntiqueGoldBright)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, null, tint = AntiqueGoldBright, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "×${event.amount} bloqueada${if (event.amount == 1) "" else "s"}",
                                    color = ParchmentText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        VisualEventType.EFFECT_EXPIRED -> {
            val t = progress.value
            val alpha = (1f - t * 0.55f).coerceIn(0f, 1f)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Surface(
                    color = Color(0xE61E1814),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, AntiqueGoldDim),
                    modifier = Modifier.padding(top = 12.dp).graphicsLayer { this.alpha = alpha }
                ) {
                    Text(
                        text = "Expiró: ${event.label}",
                        color = AntiqueGoldBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
        else -> Unit
    }
}

/**
 * Superposición de robo secuencial carta por carta para TODAS las penalizaciones (+2, +4,
 * habilidades, castigos acumulados) y robos normales.
 * Oculta el reverso de las cartas robadas por rivales cuando hay algún jugador humano en mesa
 * (solo se muestran boca arriba si todos los jugadores son bots o si es la carta propia visible).
 */
@Composable
fun SequentialCardDrawOverlay(
    step: CardDrawStep,
    players: List<Player>,
    seatCoords: List<Offset>,
    drawPileCenter: Offset,
    tableCenter: Offset,
    viewerPlayerId: String? = null,
    privacyLocked: Boolean = false
) {
    val progress = remember(step.id) { Animatable(0f) }
    LaunchedEffect(step.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = step.durationMs.toInt().coerceIn(220, 1200),
                easing = FastOutSlowInEasing
            )
        )
    }

    val density = LocalDensity.current
    val targetIdx = players.indexOfFirst { it.id == step.targetId }
    val end = seatCoords.getOrNull(targetIdx) ?: Offset(tableCenter.x, tableCenter.y + with(density) { 150.dp.toPx() })
    val cardW = 60.dp
    val cardH = 88.dp
    val halfW = with(density) { (cardW / 2).toPx() }
    val halfH = with(density) { (cardH / 2).toPx() }
    val liftPx = with(density) { 54.dp.toPx() }
    val accent = if (step.isPenalty) ArcaneCrimson else AntiqueGoldBright
    val allBotsMatch = players.all { it.type == PlayerType.BOT }
    val canRevealDrawnCard = !step.faceDownOnly && (allBotsMatch || (viewerPlayerId != null && step.targetId == viewerPlayerId && !privacyLocked))
    val cardAccent = if (canRevealDrawnCard) {
        step.card.color?.let { cardColorAccent(it) } ?: AntiqueGoldBright
    } else {
        accent
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft pulsing destination ring showing who receives the card
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progress.value
            val ringRadius = with(density) { 26.dp.toPx() } + p * with(density) { 22.dp.toPx() }
            drawCircle(
                color = accent.copy(alpha = (0.35f + p * 0.45f) * (1f - (p - 0.8f).coerceAtLeast(0f) / 0.2f)),
                radius = ringRadius,
                center = end,
                style = Stroke(width = 4f)
            )
            if (p > 0.72f) {
                val burst = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                drawCircle(
                    color = cardAccent.copy(alpha = (1f - burst) * 0.85f),
                    radius = with(density) { 20.dp.toPx() } + burst * with(density) { 46.dp.toPx() },
                    center = end,
                    style = Stroke(width = 5f * (1f - burst) + 1f)
                )
            }
        }

        // Clear progress pill positioned cleanly above the upper table rim
        Surface(
            color = if (step.isPenalty) Color(0xF02B0B14) else Color(0xEC1B1410),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.6.dp, accent),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (step.isPenalty) Icons.Rounded.Style else Icons.Rounded.AddCircleOutline,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (step.totalInBurst > 1) {
                            "${step.targetName} · ${step.reasonLabel}"
                        } else {
                            "${step.targetName} roba 1 carta"
                        },
                        color = ParchmentText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Carta ${step.stepIndex} de ${step.totalInBurst}",
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Single flying card exiting the central draw pile and arcing into the player's hand
        // Face-down for opponents whenever any human player is in the match
        val flightModifier = Modifier.graphicsLayer {
            val p = progress.value
            val eased = p
            val arcLift = sin(eased * PI).toFloat() * liftPx
            val midX = drawPileCenter.x + (end.x - drawPileCenter.x) * eased
            val midY = drawPileCenter.y + (end.y - drawPileCenter.y) * eased - arcLift
            translationX = midX - halfW
            translationY = midY - halfH
            rotationZ = (1f - eased) * -14f + sin(eased * PI).toFloat() * 6f
            val sc = 0.72f + sin(eased * PI).toFloat() * 0.46f
            scaleX = sc
            scaleY = sc
            shadowElevation = 14f
        }
        if (canRevealDrawnCard) {
            ArcanaCardView(
                card = step.card,
                width = cardW,
                height = cardH,
                playable = true,
                modifier = flightModifier
            )
        } else {
            ArcanaCardBack(
                width = cardW,
                height = cardH,
                modifier = flightModifier
            )
        }
    }
}

/**
 * Superposición visual del PASO 3 de «Búsqueda Colorida»:
 * - Muestra al jugador objetivo, el color solicitado y la cantidad de cartas jaladas.
 * - Mantiene boca abajo todas las cartas no coincidentes (sin revelar su cara ni color).
 * - Solo muestra boca arriba la carta final coincidente cuando se encuentra y se juega.
 */
@Composable
fun ColorSearchSequenceOverlay(
    search: ColorSearchAnimState,
    players: List<Player>,
    seatCoords: List<Offset>,
    drawPileCenter: Offset,
    tableCenter: Offset,
    viewerPlayerId: String? = null,
    privacyLocked: Boolean = false
) {
    val density = LocalDensity.current
    val allBotsMatch = players.all { it.type == PlayerType.BOT }
    val canRevealStolenCard = allBotsMatch || (viewerPlayerId != null && search.targetId == viewerPlayerId && !privacyLocked)
    val targetColorAccent = cardColorAccent(search.requestedColor)
    val (targetColorBg, _) = cardColorPair(search.requestedColor)
    val targetIdx = players.indexOfFirst { it.id == search.targetId }
    val targetSeatPos = seatCoords.getOrNull(targetIdx) ?: Offset(tableCenter.x, tableCenter.y + with(density) { 120.dp.toPx() })
    val donorIdx = search.donorId?.let { dId -> players.indexOfFirst { it.id == dId } } ?: -1
    val donorSeatPos = seatCoords.getOrNull(donorIdx)

    // Flight animation for the single card currently being extracted from the deck
    val flightAnim = remember(search.id, search.currentFlightIndex) { Animatable(0f) }
    LaunchedEffect(search.id, search.currentFlightIndex) {
        if (search.currentFlightIndex >= 0) {
            flightAnim.snapTo(0f)
            flightAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = search.currentFlightDurationMs.toInt().coerceIn(180, 1200),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    // Celebratory highlight animation when the matching card is found
    val matchPulse = remember(search.id, search.phase) { Animatable(0f) }
    LaunchedEffect(search.id, search.phase) {
        if (search.phase == ColorSearchPhase.FOUND || search.phase == ColorSearchPhase.NOT_FOUND) {
            matchPulse.snapTo(0f)
            matchPulse.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
        }
    }

    val trayCards = remember(search.inspectedCards, search.revealedCount) {
        search.inspectedCards.take(search.revealedCount.coerceIn(0, search.inspectedCards.size))
    }
    val trayState = rememberLazyListState()
    LaunchedEffect(trayCards.size) {
        if (trayCards.isNotEmpty()) {
            trayState.animateScrollToItem(trayCards.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle atmospheric veil so the table & deck remain visible behind the search sequence
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x5508050C))
        )

        // Radiant highlight ring around target player seat
        Canvas(modifier = Modifier.fillMaxSize()) {
            val mp = matchPulse.value
            val ringCol = when (search.phase) {
                ColorSearchPhase.FOUND -> targetColorAccent
                ColorSearchPhase.NOT_FOUND -> ArcaneCrimson
                ColorSearchPhase.SEARCHING -> targetColorAccent.copy(alpha = 0.72f)
            }
            drawCircle(
                color = ringCol.copy(alpha = 0.35f + 0.35f * mp),
                radius = with(density) { 36.dp.toPx() } + mp * with(density) { 18.dp.toPx() },
                center = targetSeatPos,
                style = Stroke(width = 5f)
            )
        }

        // Flying card exiting drawPile — ALWAYS face-down during search so non-matching cards are never leaked
        val flyingCard = search.inspectedCards.getOrNull(search.currentFlightIndex)
        if (flyingCard != null && search.phase == ColorSearchPhase.SEARCHING) {
            val cardW = 64.dp
            val cardH = 94.dp
            val halfW = with(density) { (cardW / 2).toPx() }
            val halfH = with(density) { (cardH / 2).toPx() }
            val dest = Offset(
                x = tableCenter.x * 0.55f + targetSeatPos.x * 0.45f,
                y = tableCenter.y + with(density) { 36.dp.toPx() }
            )
            val liftPx = with(density) { 58.dp.toPx() }

            ArcanaCardBack(
                width = cardW,
                height = cardH,
                modifier = Modifier.graphicsLayer {
                    val p = flightAnim.value
                    val arcLift = sin(p * PI).toFloat() * liftPx
                    translationX = drawPileCenter.x + (dest.x - drawPileCenter.x) * p - halfW
                    translationY = drawPileCenter.y + (dest.y - drawPileCenter.y) * p - arcLift - halfH
                    rotationZ = (1f - p) * -18f
                    val sc = 0.70f + sin(p * PI).toFloat() * 0.50f
                    scaleX = sc
                    scaleY = sc
                    shadowElevation = 14f
                }
            )
        }

        // If deck had NO matching color and a card is stolen from a donor, hide its face for enemies when a human is playing
        if (search.phase == ColorSearchPhase.NOT_FOUND && search.stolenCard != null && donorSeatPos != null) {
            val cardW = 58.dp
            val cardH = 86.dp
            val halfW = with(density) { (cardW / 2).toPx() }
            val halfH = with(density) { (cardH / 2).toPx() }
            val liftPx = with(density) { 48.dp.toPx() }
            val transferModifier = Modifier.graphicsLayer {
                val p = matchPulse.value
                val arcLift = sin(p * PI).toFloat() * liftPx
                translationX = donorSeatPos.x + (targetSeatPos.x - donorSeatPos.x) * p - halfW
                translationY = donorSeatPos.y + (targetSeatPos.y - donorSeatPos.y) * p - arcLift - halfH
                val sc = 0.85f + sin(p * PI).toFloat() * 0.28f
                scaleX = sc
                scaleY = sc
                shadowElevation = 12f
            }
            if (canRevealStolenCard) {
                ArcanaCardView(
                    card = search.stolenCard,
                    width = cardW,
                    height = cardH,
                    playable = true,
                    modifier = transferModifier
                )
            } else {
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = transferModifier
                )
            }
        }

        // Header banner with player's character avatar, requested color badge, and search status
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 60.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = Color(0xF217101C),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (search.phase == ColorSearchPhase.FOUND) 2.2.dp else 1.6.dp,
                    color = if (search.phase == ColorSearchPhase.NOT_FOUND) ArcaneCrimson else targetColorAccent
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TavernMiniAvatar(
                        relSeatIndex = search.targetRelSeatIndex,
                        size = 42.dp,
                        highlighted = search.phase == ColorSearchPhase.FOUND,
                        characterId = search.targetCharacterId
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (search.phase) {
                                ColorSearchPhase.SEARCHING -> "BÚSQUEDA COLORIDA · ${search.targetName.uppercase()}"
                                ColorSearchPhase.FOUND -> "¡CARTA ${search.requestedColor.label.uppercase()} ENCONTRADA!"
                                ColorSearchPhase.NOT_FOUND -> "SIN ${search.requestedColor.label.uppercase()} EN EL MAZO"
                            },
                            color = when (search.phase) {
                                ColorSearchPhase.FOUND -> AntiqueGoldBright
                                ColorSearchPhase.NOT_FOUND -> Color(0xFFFFB0BD)
                                ColorSearchPhase.SEARCHING -> ParchmentText
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = when (search.phase) {
                                ColorSearchPhase.SEARCHING -> "Buscando ${search.requestedColor.label}… (${trayCards.size} robada(s))"
                                ColorSearchPhase.FOUND -> "${search.targetName} la juega directamente tras ${trayCards.size} robo(s)."
                                ColorSearchPhase.NOT_FOUND -> if (search.donorName != null) {
                                    "${search.targetName} roba 1 carta de ${search.donorName}."
                                } else {
                                    "No hay cartas ${search.requestedColor.label} disponibles."
                                }
                            },
                            color = if (search.phase == ColorSearchPhase.FOUND) targetColorAccent else MutedAsh,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(targetColorBg)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
            }
        }

        // Persistent tray of all drawn cards side by side so players watch the search build card by card
        if (trayCards.isNotEmpty()) {
            Surface(
                color = Color(0xE8120B16),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = 1.4.dp,
                    color = if (search.phase == ColorSearchPhase.FOUND) targetColorAccent else AntiqueGoldDim.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 148.dp, start = 14.dp, end = 14.dp)
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (search.phase == ColorSearchPhase.FOUND) {
                            "SECUENCIA DE BÚSQUEDA · OBJETIVO CUMPLIDO"
                        } else {
                            "CARTAS ROBADAS (${trayCards.size})"
                        },
                        color = if (search.phase == ColorSearchPhase.FOUND) AntiqueGoldBright else MutedAsh,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                    LazyRow(
                        state = trayState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(trayCards, key = { idx, c -> "${c.id}_$idx" }) { _, card ->
                            val isMatch = card.id == search.matchedCardId && search.phase == ColorSearchPhase.FOUND
                            val scale = if (isMatch) 1.0f + matchPulse.value * 0.10f else 1f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = if (search.phase == ColorSearchPhase.FOUND && !isMatch) 0.50f else 1f
                                }
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    if (isMatch) {
                                        ArcanaCardView(
                                            card = card,
                                            width = 62.dp,
                                            height = 92.dp,
                                            selected = true,
                                            playable = true
                                        )
                                    } else {
                                        ArcanaCardBack(
                                            width = 52.dp,
                                            height = 78.dp
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 4.dp, y = (-4).dp)
                                            .size(if (isMatch) 24.dp else 18.dp)
                                            .clip(CircleShape)
                                            .background(if (isMatch) AntiqueGoldBright else Color(0xCC5A1922))
                                            .border(1.4.dp, if (isMatch) targetColorAccent else Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isMatch) Icons.Rounded.Search else Icons.Rounded.Close,
                                            contentDescription = if (isMatch) "Encontrada con lupa dorada" else null,
                                            tint = if (isMatch) ObsidianNight else Color.White,
                                            modifier = Modifier.size(if (isMatch) 15.dp else 11.dp)
                                        )
                                    }
                                }
                                if (isMatch) {
                                    Text(
                                        text = "¡COINCIDE!",
                                        color = AntiqueGoldBright,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

