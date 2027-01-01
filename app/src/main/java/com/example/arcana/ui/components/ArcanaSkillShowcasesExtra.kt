package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.EpidemiaChainEvent
import com.example.arcana.data.Player
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillPresentationState
import com.example.arcana.engine.PlayerTraitKind
import com.example.arcana.engine.SkillAnimationArchetype
import com.example.arcana.engine.SkillAnimationRegistry
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun traitIcon(kind: PlayerTraitKind): ImageVector = when (kind) {
    PlayerTraitKind.EL_ACAPARADOR -> Icons.Rounded.Inventory2
    PlayerTraitKind.EL_ESTRATEGA -> Icons.Rounded.AutoAwesome
    PlayerTraitKind.EL_SUPERVIVIENTE -> Icons.Rounded.Shield
    PlayerTraitKind.EL_TEMERARIO -> Icons.Rounded.LocalFireDepartment
    PlayerTraitKind.EL_CASTIGADO -> Icons.Rounded.Thunderstorm
    PlayerTraitKind.EL_INTERCAMBIADOR -> Icons.Rounded.SwapHoriz
    PlayerTraitKind.EL_CONGELADO -> Icons.Rounded.AcUnit
    PlayerTraitKind.EL_INTOCABLE -> Icons.Rounded.WorkspacePremium
}

/**
 * Pequeño icono de identidad de partida mostrado en una esquina del HUD de cada jugador.
 */
@Composable
fun PlayerTraitBadge(
    trait: PlayerTraitKind,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(trait.colorHex)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xEE110A16))
            .border(1.2.dp, accent, CircleShape)
    ) {
        Icon(
            imageVector = traitIcon(trait),
            contentDescription = trait.title,
            tint = accent,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

/**
 * Animación real paso a paso de propagación en cadena de Epidemia.
 * - Inicia ESTRICTAMENTE en el primer afectado (`primaryVictimId`), NUNCA en quien lanzó la carta ni en quien activó Epidemia.
 * - Recorre en orden real de la mesa los participantes en `orderedVictimIds`, omitiendo visualmente a los excluidos (`casterId` y `ownerId`).
 * - Si un participante tiene `DOMO_IMPENETRABLE` (`blockedVictimIds`), dibuja un rebote cian sobre su escudo y continúa el recorrido.
 * - Diferencia visualmente `+2` (contagio inmediato) de `Pierde Turno` (turno pendiente al llegar su turno).
 * - Incluye una franja inferior con TODOS los participantes realmente implicados en orden (2 a 8 jugadores).
 */
@Composable
fun EpidemiaChainOverlay(
    chain: EpidemiaChainEvent,
    players: List<Player>,
    seatCoords: List<Offset>,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean = false,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Strictly consume the single authoritative ordered list computed by the engine.
    val stepNodes = remember(chain.id, chain.orderedStepIds, chain.primaryVictimId, chain.orderedVictimIds, chain.casterId, chain.ownerId) {
        chain.authoritativeSteps()
    }
    val totalSteps = stepNodes.size.coerceAtLeast(1)
    val totalSegments = (stepNodes.size - 1).coerceAtLeast(0)
    val totalDurationMs = (1300 + totalSteps * 640).coerceIn(2200, 6200)
    val progress = remember(chain.id) { Animatable(0f) }
    val isSkipChain = chain.kind.contains("Turno", ignoreCase = true)

    LaunchedEffect(chain.id) {
        skillAudio?.playEpidemiaPulse(eventKey = "ep_pulse_${chain.id}")
        progress.snapTo(0f)
        if (stepNodes.isEmpty()) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 800, easing = LinearEasing))
            onFinished()
            return@LaunchedEffect
        }
        val stepIntervalMs = (totalDurationMs * 0.72f / totalSteps).toLong().coerceAtLeast(280L)
        for (idx in stepNodes.indices) {
            val targetId = stepNodes[idx]
            val isBlocked = targetId in chain.blockedVictimIds
            val targetFraction = ((idx + 1).toFloat() / totalSteps.toFloat()) * 0.74f + 0.08f
            progress.animateTo(
                targetValue = targetFraction.coerceAtMost(0.84f),
                animationSpec = tween(durationMillis = stepIntervalMs.toInt(), easing = LinearEasing)
            )
            if (isBlocked) {
                skillAudio?.playEpidemiaBlocked(idx, eventKey = "ep_blk_${chain.id}_$idx")
            } else {
                skillAudio?.playEpidemiaChainHit(idx, eventKey = "ep_hit_${chain.id}_$idx")
            }
        }
        progress.animateTo(1f, animationSpec = tween(durationMillis = 620, easing = LinearEasing))
        delay(80L)
        onFinished()
    }

    val seatById = remember(players, seatCoords) {
        players.mapIndexedNotNull { idx, p ->
            seatCoords.getOrNull(idx)?.let { p.id to it }
        }.toMap()
    }
    val p = progress.value
    val chainT = ((p - 0.08f) / 0.74f).coerceIn(0f, 1f)
    val activeStepFloat = chainT * totalSteps
    val currentActiveIdx = activeStepFloat.toInt().coerceIn(0, (stepNodes.size - 1).coerceAtLeast(0))
    val activeNodeId = stepNodes.getOrNull(currentActiveIdx)
    val activePlayerName = players.find { it.id == activeNodeId }?.name ?: "Jugador"
    val activeNodeBlocked = activeNodeId != null && activeNodeId in chain.blockedVictimIds
    val affectedCount = stepNodes.count { it !in chain.blockedVictimIds }
    val blockedCount = stepNodes.count { it in chain.blockedVictimIds }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val fadeIn = (p / 0.08f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.14f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(Color(0x550B1108))

            val fallbackCenter = Offset(w * 0.5f, h * 0.48f)
            // Focus spotlight on current recipient node (never on excluded caster/owner!)
            val focusPos = activeNodeId?.let { seatById[it] } ?: fallbackCenter
            val focusCol = if (activeNodeBlocked) Color(0xFF7BE8FF) else Color(0xFFA8F05A)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(focusCol.copy(alpha = 0.36f), Color.Transparent),
                    center = focusPos,
                    radius = minOf(w, h) * 0.24f
                ),
                radius = minOf(w, h) * 0.24f,
                center = focusPos
            )

            // Draw origin burst ring directly on the FIRST affected player
            stepNodes.firstOrNull()?.let { firstId ->
                seatById[firstId]?.let { origin ->
                    val originBlocked = firstId in chain.blockedVictimIds
                    val ringCol = if (originBlocked) Color(0xFF7BE8FF) else Color(0xFFA8F05A)
                    val pulse = (p / 0.20f).coerceIn(0f, 1f)
                    drawCircle(
                        color = ringCol.copy(alpha = 0.78f * (1f - pulse * 0.35f)),
                        radius = 28f + pulse * 18f,
                        center = origin,
                        style = Stroke(width = 4.2f)
                    )
                    if (originBlocked) {
                        // Cyan Domo rebound arc radiating outward from blocked primary victim
                        val bounceR = 36f + (if (reducedMotion) 8f else pulse * 30f)
                        drawCircle(Color(0xFF9BEFFF).copy(alpha = 0.85f * (1f - pulse * 0.5f)), radius = bounceR, center = origin, style = Stroke(4.5f))
                    }
                }
            }

            // Draw real sequential GREEN contagion thread ONLY across involved non-excluded victims
            for (seg in 0 until totalSegments) {
                val fromId = stepNodes[seg]
                val toId = stepNodes[seg + 1]
                val a = seatById[fromId] ?: continue
                val b = seatById[toId] ?: continue
                val segProgress = ((chainT * totalSteps) - (seg + 0.5f)).coerceIn(0f, 1f)
                if (segProgress <= 0f) continue

                val toBlocked = toId in chain.blockedVictimIds
                val mid = Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f - 48f)
                val threadColor = if (toBlocked && segProgress > 0.72f) Color(0xFF7BE8FF) else Color(0xFFA8F05A)

                val arcPath = Path().apply {
                    moveTo(a.x, a.y)
                    val steps = 18
                    val maxS = (steps * segProgress).toInt().coerceAtLeast(1)
                    for (i in 1..maxS) {
                        val u = i.toFloat() / steps
                        val px = (1 - u) * (1 - u) * a.x + 2 * (1 - u) * u * mid.x + u * u * b.x
                        val py = (1 - u) * (1 - u) * a.y + 2 * (1 - u) * u * mid.y + u * u * b.y
                        lineTo(px, py)
                    }
                }
                drawPath(arcPath, threadColor.copy(alpha = 0.42f), style = Stroke(12f, cap = StrokeCap.Round))
                drawPath(arcPath, Color(0xFFE7FFBA), style = Stroke(3.6f, cap = StrokeCap.Round))

                val curX = (1 - segProgress) * (1 - segProgress) * a.x + 2 * (1 - segProgress) * segProgress * mid.x + segProgress * segProgress * b.x
                val curY = (1 - segProgress) * (1 - segProgress) * a.y + 2 * (1 - segProgress) * segProgress * mid.y + segProgress * segProgress * b.y
                if (segProgress < 0.99f) {
                    drawCircle(threadColor.copy(alpha = 0.68f), radius = 15f, center = Offset(curX, curY))
                    drawCircle(Color.White, radius = 5.5f, center = Offset(curX, curY))
                }

                // Arrival impact OR Domo rebound bounce animation!
                if (segProgress >= 0.78f) {
                    val impactT = ((segProgress - 0.78f) / 0.22f).coerceIn(0f, 1f)
                    if (toBlocked) {
                        // Distinct Domo rebound splash back along the incoming angle
                        val dx = a.x - b.x
                        val dy = a.y - b.y
                        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                        val bouncePt = Offset(b.x + (dx / len) * (24f + impactT * 38f), b.y + (dy / len) * (24f + impactT * 38f))
                        drawCircle(Color(0xFF7BE8FF).copy(alpha = 0.90f * (1f - impactT * 0.4f)), radius = 26f + impactT * 24f, center = b, style = Stroke(5f))
                        drawLine(Color(0xFFD6F9FF).copy(alpha = 0.90f * (1f - impactT)), b, bouncePt, strokeWidth = 5f, cap = StrokeCap.Round)
                    } else {
                        val pulseR = 24f + (if (reducedMotion) 6f else impactT * 28f)
                        drawCircle(Color(0xFFA8F05A).copy(alpha = 0.85f), radius = pulseR, center = b, style = Stroke(4.5f))
                    }
                }
            }
        }

        // All-participants timeline banner anchored cleanly at bottom center (never covers top seat!)
        Surface(
            color = Color(0xF2121D0D),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.6.dp, if (activeNodeBlocked && p < 0.84f) Color(0xFF7BE8FF) else Color(0xFFA8F05A)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 108.dp, start = 14.dp, end = 14.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.EPIDEMIA, size = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (isSkipChain) "EPIDEMIA · PIERDE TURNO PENDIENTE" else "EPIDEMIA · +2 EN CADENA",
                            color = Color(0xFFD8FF9A),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                p < 0.84f && activeNodeBlocked -> "Rebotó en el Domo de $activePlayerName · continúa el recorrido"
                                p < 0.84f && isSkipChain -> "Turno pendiente marcado para $activePlayerName"
                                p < 0.84f -> "Contagio +2 hacia $activePlayerName"
                                blockedCount > 0 -> "$affectedCount contagiado(s) · $blockedCount rebotado(s) por Domo"
                                else -> "$affectedCount contagiado(s) en orden real de la mesa"
                            },
                            color = ParchmentText,
                            fontSize = 10.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Compact row showing EVERY involved participant in exact propagation order (2–8 players!)
                if (stepNodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        stepNodes.forEachIndexed { idx, pid ->
                            val seatIdx = players.indexOfFirst { it.id == pid }.coerceAtLeast(0)
                            val pName = players.getOrNull(seatIdx)?.name ?: "J"
                            val blocked = pid in chain.blockedVictimIds
                            val reached = idx <= currentActiveIdx || p >= 0.84f
                            val ringColor = when {
                                !reached -> Color(0xFF4A5544)
                                blocked -> Color(0xFF7BE8FF)
                                else -> Color(0xFFA8F05A)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.widthIn(min = 38.dp, max = 56.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(if (idx == currentActiveIdx && p < 0.84f) 2.2.dp else 1.4.dp, ringColor, CircleShape)
                                        .graphicsLayer { alpha = if (reached) 1f else 0.45f }
                                ) {
                                    TavernMiniAvatar(
                                        relSeatIndex = seatIdx,
                                        size = 24.dp,
                                        highlighted = reached,
                                        characterId = players.getOrNull(seatIdx)?.characterId
                                    )
                                }
                                Text(
                                    text = if (blocked) "Domo" else pName.take(6),
                                    color = ringColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = "Excluidos del contagio: ${chain.casterName} (lanzó carta) · ${chain.ownerName} (portador de Epidemia)",
                        color = Color(0xFFA3B899),
                        fontSize = 9.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Escenas visuales específicas para cada arquetipo del registro central SkillAnimationRegistry,
 * evitando banners genéricos repetitivos en habilidades con identidad propia.
 */
@Composable
fun DedicatedSkillArchetypeOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val spec = SkillAnimationRegistry.specFor(presentation.skillId)
    val theme = skillVisualTheme(presentation.skillId)
    val accent = when (spec.archetype) {
        SkillAnimationArchetype.EPIDEMIA_CHAIN -> Color(0xFFA8F05A)
        SkillAnimationArchetype.SHIELD_DOME -> Color(0xFF7BE8FF)
        SkillAnimationArchetype.CHAIN_STRIKE -> Color(0xFFFFD166)
        SkillAnimationArchetype.CHAINS_LOCK -> Color(0xFFC8BCA9)
        SkillAnimationArchetype.MALA_FORTUNA -> Color(0xFFC77DFF)
        SkillAnimationArchetype.BEGGAR_CURSE -> Color(0xFFFFB74D)
        SkillAnimationArchetype.JUICIO_FINAL -> Color(0xFFFF5964)
        SkillAnimationArchetype.VOTE_PENALTY -> Color(0xFFFF80AB)
        SkillAnimationArchetype.LAST_LIE -> Color(0xFF8CE6FF)
        SkillAnimationArchetype.UNO_RACE -> Color(0xFFFFE066)
        SkillAnimationArchetype.BID_RING -> Color(0xFFFFB74D)
        SkillAnimationArchetype.EQUILIBRIUM -> Color(0xFFEBD287)
        SkillAnimationArchetype.SACRIFICE_PACT -> Color(0xFFFF4F68)
        else -> theme.primary
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.14f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.18f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.52f
            val baseR = minOf(w, h) * 0.24f

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), Color(0x6609060E), Color(0x44050308)),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.65f
                )
            )

            when (spec.archetype) {
                SkillAnimationArchetype.SHIELD_DOME -> {
                    val r = baseR * (0.55f + 0.55f * (p / 0.45f).coerceIn(0f, 1f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0x44D9FAFF), Color(0x3338BDF8), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 1.15f
                        ),
                        radius = r * 1.15f,
                        center = Offset(cx, cy)
                    )
                    // Hexagonal dome rings
                    drawCircle(accent.copy(alpha = 0.90f), radius = r, center = Offset(cx, cy), style = Stroke(5f))
                    val hexPath = Path()
                    for (i in 0..5) {
                        val a = (i * 60.0 + (if (reducedMotion) 0.0 else p * 28.0)) * (PI / 180.0)
                        val pt = Offset(cx + cos(a).toFloat() * r * 0.78f, cy + sin(a).toFloat() * r * 0.78f)
                        if (i == 0) hexPath.moveTo(pt.x, pt.y) else hexPath.lineTo(pt.x, pt.y)
                    }
                    hexPath.close()
                    drawPath(hexPath, AntiqueGoldBright.copy(alpha = 0.72f), style = Stroke(2.6f))
                }
                SkillAnimationArchetype.EPIDEMIA_CHAIN -> {
                    // Expanding bio-arcane contagion spores + immunity ring
                    repeat(3) { ring ->
                        val rt = ((p * 1.4f) - ring * 0.22f).coerceIn(0f, 1f)
                        if (rt > 0f) {
                            drawCircle(
                                color = accent.copy(alpha = (1f - rt) * 0.75f),
                                radius = baseR * (0.4f + rt * 1.4f),
                                center = Offset(cx, cy),
                                style = Stroke(5f * (1f - rt * 0.5f))
                            )
                        }
                    }
                    repeat(8) { i ->
                        val a = (i * 45.0 + p * 60.0) * (PI / 180.0)
                        val dist = baseR * (0.45f + p * 0.85f)
                        drawCircle(accent.copy(alpha = 0.85f), radius = 6f + (i % 2) * 3f, center = Offset(cx + cos(a).toFloat() * dist, cy + sin(a).toFloat() * dist))
                    }
                }
                SkillAnimationArchetype.CHAIN_STRIKE -> {
                    // Escalating lightning zigzag arcs across nodes
                    val bolt = Path().apply {
                        moveTo(cx - baseR * 1.3f, cy)
                        for (i in 1..6) {
                            val u = i / 6f
                            val x = (cx - baseR * 1.3f) + (baseR * 2.6f) * u
                            val y = cy + (if (i % 2 == 0) -1 else 1) * (if (reducedMotion) 10f else 28f * sin(u * PI).toFloat())
                            lineTo(x, y)
                        }
                    }
                    val reveal = (p / 0.55f).coerceIn(0f, 1f)
                    drawPath(bolt, accent.copy(alpha = 0.48f * reveal), style = Stroke(14f, cap = StrokeCap.Round))
                    drawPath(bolt, Color.White.copy(alpha = 0.92f * reveal), style = Stroke(4f, cap = StrokeCap.Round))
                }
                SkillAnimationArchetype.CHAINS_LOCK -> {
                    val drop = ((p / 0.42f).coerceIn(0f, 1f))
                    val yA = cy - baseR * (1.2f - 0.8f * drop)
                    drawLine(accent.copy(alpha = 0.88f), Offset(cx - baseR, yA), Offset(cx + baseR, cy + baseR * 0.45f), strokeWidth = 10f, cap = StrokeCap.Round)
                    drawLine(accent.copy(alpha = 0.88f), Offset(cx + baseR, yA), Offset(cx - baseR, cy + baseR * 0.45f), strokeWidth = 10f, cap = StrokeCap.Round)
                    drawCircle(AntiqueGoldBright.copy(alpha = drop * 0.85f), radius = baseR * 0.55f, center = Offset(cx, cy), style = Stroke(5f))
                }
                SkillAnimationArchetype.EQUILIBRIUM -> {
                    val tilt = if (reducedMotion) 0f else sin(p * PI * 3f).toFloat() * (1f - p) * 26f
                    val left = Offset(cx - baseR * 0.95f, cy - tilt)
                    val right = Offset(cx + baseR * 0.95f, cy + tilt)
                    drawLine(AntiqueGoldBright, left, right, strokeWidth = 6f, cap = StrokeCap.Round)
                    drawCircle(accent, radius = 16f, center = left)
                    drawCircle(accent, radius = 16f, center = right)
                    drawLine(AntiqueGoldBright, Offset(cx, cy - baseR * 0.55f), Offset(cx, cy + baseR * 0.55f), strokeWidth = 5f)
                }
                SkillAnimationArchetype.SACRIFICE_PACT -> {
                    for (ring in 0..2) {
                        val rp = ((p * 1.15f + ring * 0.28f) % 1f)
                        drawCircle(
                            color = accent.copy(alpha = (1f - rp) * 0.72f),
                            radius = size.minDimension * (0.14f + rp * 0.42f),
                            center = center,
                            style = Stroke(width = 3.5f)
                        )
                    }
                    val rays = 6
                    for (i in 0 until rays) {
                        val a = i * (2f * Math.PI.toFloat() / rays) - Math.PI.toFloat() / 2f
                        val inner = size.minDimension * 0.14f
                        val outer = size.minDimension * (0.24f + 0.28f * p)
                        drawLine(
                            color = if (i % 2 == 0) accent.copy(alpha = 0.8f * (1f - p * 0.35f)) else AntiqueGoldBright.copy(alpha = 0.75f * (1f - p * 0.4f)),
                            start = Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
                            end = Offset(center.x + cos(a) * outer, center.y + sin(a) * outer),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                else -> {
                    // Clean dynamic geometric sigil rings specific to the skill's accent color
                    val rot = if (reducedMotion) 0f else p * 120f
                    repeat(2) { idx ->
                        val r = baseR * (0.65f + idx * 0.38f) * (0.8f + 0.25f * sin(p * PI).toFloat())
                        drawCircle(accent.copy(alpha = 0.58f - idx * 0.2f), radius = r, center = Offset(cx, cy), style = Stroke(3.8f))
                    }
                    repeat(6) { i ->
                        val a = (i * 60.0 + rot) * (PI / 180.0)
                        val pt = Offset(cx + cos(a).toFloat() * baseR * 0.84f, cy + sin(a).toFloat() * baseR * 0.84f)
                        drawCircle(accent.copy(alpha = 0.90f), radius = 5f, center = pt)
                    }
                }
            }
        }

        // Center-lower card so the top player seat is ALWAYS clearly visible
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 18.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcanaSkillEmblem(skillId = presentation.skillId, size = 62.dp)
            Surface(
                color = Color(0xEE140C1B),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, accent)
            ) {
                val titleSize = when {
                    spec.displayTitle.length >= 22 -> 12.sp
                    spec.displayTitle.length >= 16 -> 13.5.sp
                    else -> 15.sp
                }
                val summaryLine = remember(presentation.activatorName, presentation.targetName, presentation.skillId) {
                    when (presentation.skillId) {
                        SkillId.EPIDEMIA -> "${presentation.activatorName} inmune · Propaga +2 y Pierde Turno"
                        SkillId.SACRIFICIO -> "${presentation.activatorName} entrega turnos · Rivales roban 2/4/6"
                        SkillId.DOMO_IMPENETRABLE -> "Protección exclusiva · 6 turnos"
                        else -> buildString {
                            append(presentation.activatorName)
                            if (!presentation.targetName.isNullOrBlank()) {
                                append(" → ${presentation.targetName}")
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = spec.displayTitle,
                        color = AntiqueGoldBright,
                        fontSize = titleSize,
                        lineHeight = titleSize * 1.15f,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (spec.displayTitle.length >= 18) 0.7.sp else 1.2.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summaryLine,
                        color = when (presentation.skillId) {
                            SkillId.EPIDEMIA -> Color(0xFFD8FF9A)
                            SkillId.SACRIFICIO -> Color(0xFFFFA3B0)
                            SkillId.DOMO_IMPENETRABLE -> Color(0xFFB3F3FF)
                            else -> ParchmentText
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            val t = ((progressProvider() - 0.12f) / 0.18f).coerceIn(0f, 1f)
                            alpha = t
                            translationY = (1f - t) * 8f
                        }
                    )
                }
            }
        }
    }
}
