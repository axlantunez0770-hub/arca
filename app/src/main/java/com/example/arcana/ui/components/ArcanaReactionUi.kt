package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.arcana.data.Player
import com.example.arcana.data.PlayerReactionEvent
import com.example.arcana.data.ReactionType
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ParchmentText
import kotlin.math.roundToInt

/**
 * Stickers vectoriales expresivos propios de la estética oscura de ARCANA
 * para las 5 reacciones oficiales: Alegría, Risa, Sorpresa, Enojo y Tristeza.
 */
@Composable
fun ReactionSticker(
    reaction: ReactionType,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(reaction.accentHex)
    val bg = Color(reaction.bgHex)
    Canvas(modifier = modifier.size(size)) {
        val r = minOf(this.size.width, this.size.height) * 0.46f
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val strokeW = (r * 0.14f).coerceAtLeast(1.8f)

        // Medallion face
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f), bg),
                center = Offset(cx - r * 0.22f, cy - r * 0.24f),
                radius = r * 1.25f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = accent,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = strokeW)
        )

        when (reaction) {
            ReactionType.ALEGRIA -> {
                // Warm smiling eyes + bright smile
                drawCircle(accent, radius = r * 0.11f, center = Offset(cx - r * 0.34f, cy - r * 0.16f))
                drawCircle(accent, radius = r * 0.11f, center = Offset(cx + r * 0.34f, cy - r * 0.16f))
                val smile = Path().apply {
                    moveTo(cx - r * 0.42f, cy + r * 0.16f)
                    quadraticTo(cx, cy + r * 0.62f, cx + r * 0.42f, cy + r * 0.16f)
                }
                drawPath(smile, accent, style = Stroke(strokeW * 1.1f, cap = StrokeCap.Round))
            }
            ReactionType.RISA -> {
                // Happy squeezed arc eyes + wide laughing mouth
                val leftEye = Path().apply {
                    moveTo(cx - r * 0.48f, cy - r * 0.12f)
                    quadraticTo(cx - r * 0.30f, cy - r * 0.38f, cx - r * 0.12f, cy - r * 0.12f)
                }
                val rightEye = Path().apply {
                    moveTo(cx + r * 0.12f, cy - r * 0.12f)
                    quadraticTo(cx + r * 0.30f, cy - r * 0.38f, cx + r * 0.48f, cy - r * 0.12f)
                }
                drawPath(leftEye, accent, style = Stroke(strokeW, cap = StrokeCap.Round))
                drawPath(rightEye, accent, style = Stroke(strokeW, cap = StrokeCap.Round))
                val mouth = Path().apply {
                    moveTo(cx - r * 0.46f, cy + r * 0.08f)
                    lineTo(cx + r * 0.46f, cy + r * 0.08f)
                    quadraticTo(cx, cy + r * 0.72f, cx - r * 0.46f, cy + r * 0.08f)
                    close()
                }
                drawPath(mouth, accent.copy(alpha = 0.85f))
            }
            ReactionType.SORPRESA -> {
                // Raised brows + wide eyes + open 'O'
                drawArc(
                    color = accent,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.50f, cy - r * 0.52f),
                    size = Size(r * 0.36f, r * 0.24f),
                    style = Stroke(strokeW * 0.8f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx + r * 0.14f, cy - r * 0.52f),
                    size = Size(r * 0.36f, r * 0.24f),
                    style = Stroke(strokeW * 0.8f, cap = StrokeCap.Round)
                )
                drawCircle(accent, radius = r * 0.12f, center = Offset(cx - r * 0.32f, cy - r * 0.14f))
                drawCircle(accent, radius = r * 0.12f, center = Offset(cx + r * 0.32f, cy - r * 0.14f))
                drawOval(
                    color = accent,
                    topLeft = Offset(cx - r * 0.20f, cy + r * 0.12f),
                    size = Size(r * 0.40f, r * 0.44f),
                    style = Stroke(strokeW)
                )
            }
            ReactionType.ENOJO -> {
                // Slanted sharp brows + glowing eyes + stern frown
                drawLine(accent, Offset(cx - r * 0.50f, cy - r * 0.32f), Offset(cx - r * 0.14f, cy - r * 0.12f), strokeW * 1.05f, StrokeCap.Round)
                drawLine(accent, Offset(cx + r * 0.50f, cy - r * 0.32f), Offset(cx + r * 0.14f, cy - r * 0.12f), strokeW * 1.05f, StrokeCap.Round)
                drawCircle(accent, radius = r * 0.10f, center = Offset(cx - r * 0.30f, cy - r * 0.02f))
                drawCircle(accent, radius = r * 0.10f, center = Offset(cx + r * 0.30f, cy - r * 0.02f))
                val frown = Path().apply {
                    moveTo(cx - r * 0.38f, cy + r * 0.44f)
                    quadraticTo(cx, cy + r * 0.12f, cx + r * 0.38f, cy + r * 0.44f)
                }
                drawPath(frown, accent, style = Stroke(strokeW * 1.05f, cap = StrokeCap.Round))
            }
            ReactionType.TRISTEZA -> {
                // Soft downcast eyes + tear drop + downturned mouth
                drawCircle(accent, radius = r * 0.10f, center = Offset(cx - r * 0.32f, cy - r * 0.16f))
                drawCircle(accent, radius = r * 0.10f, center = Offset(cx + r * 0.32f, cy - r * 0.16f))
                val tear = Path().apply {
                    moveTo(cx + r * 0.38f, cy + r * 0.02f)
                    quadraticTo(cx + r * 0.52f, cy + r * 0.24f, cx + r * 0.38f, cy + r * 0.32f)
                    quadraticTo(cx + r * 0.24f, cy + r * 0.24f, cx + r * 0.38f, cy + r * 0.02f)
                    close()
                }
                drawPath(tear, Color(0xFF7BE8FF))
                val mouth = Path().apply {
                    moveTo(cx - r * 0.36f, cy + r * 0.46f)
                    quadraticTo(cx, cy + r * 0.18f, cx + r * 0.36f, cy + r * 0.46f)
                }
                drawPath(mouth, accent, style = Stroke(strokeW, cap = StrokeCap.Round))
            }
        }
    }
}

/**
 * Botón discreto de 48.dp que despliega un panel compacto flotante con exactamente 5 reacciones.
 * No ocupa espacio permanente sobre la mesa ni interrumpe turnos ni habilidades.
 */
@Composable
fun ReactionTriggerButton(
    onSelectReaction: (ReactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        IconButton(
            onClick = { expanded = !expanded },
            modifier = Modifier
                .testTag("reaction_trigger_button")
                .semantics { contentDescription = "Enviar reacción" }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xD91A1224))
                    .border(1.2.dp, if (expanded) AntiqueGoldBright else AntiqueGold.copy(alpha = 0.72f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mood,
                    contentDescription = null,
                    tint = if (expanded) AntiqueGoldBright else ParchmentText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (expanded) {
            val density = LocalDensity.current
            val popupOffsetY = remember(density) { with(density) { (-62).dp.roundToPx() } }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetY),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    color = Color(0xF5140E1D),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.3.dp, AntiqueGold.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .shadow(12.dp, RoundedCornerShape(24.dp))
                        .testTag("reaction_picker_panel")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReactionType.entries.forEach { reaction ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        expanded = false
                                        onSelectReaction(reaction)
                                    }
                                    .testTag("reaction_pick_${reaction.id.lowercase()}")
                                    .semantics { contentDescription = reaction.label }
                            ) {
                                ReactionSticker(reaction = reaction, size = 32.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Muestra burbujas breves de reacción junto al avatar correspondiente sin bloquear
 * la mesa, sin acumularse (máx. 1 por asiento) y con desaparición animada.
 */
@Composable
fun PlayerReactionBubbleOverlay(
    reactions: Map<String, PlayerReactionEvent>,
    players: List<Player>,
    seatCoords: List<Offset>,
    viewerPlayerId: String?,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (reactions.isEmpty()) return
    val density = LocalDensity.current

    Box(modifier = modifier.fillMaxSize()) {
        reactions.values.forEach { event ->
            val idx = players.indexOfFirst { it.id == event.playerId }
            if (idx < 0) return@forEach
            val isViewer = event.playerId == viewerPlayerId
            val seatPos = seatCoords.getOrNull(idx) ?: return@forEach

            key(event.id) {
                val anim = remember(event.id) { Animatable(0f) }
                LaunchedEffect(event.id) {
                    anim.snapTo(0f)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
                    )
                }
                val p = anim.value
                val enterT = (p / 0.14f).coerceIn(0f, 1f)
                val exitT = ((1f - p) / 0.22f).coerceIn(0f, 1f)
                val floatY = if (reducedMotion) 0f else -p * 24f
                val scale = if (reducedMotion) 1f else 0.72f + enterT * 0.28f

                val offsetX = if (isViewer) seatPos.x - with(density) { 46.dp.toPx() } else seatPos.x + with(density) { 26.dp.toPx() }
                val offsetY = if (isViewer) seatPos.y - with(density) { 104.dp.toPx() } else seatPos.y - with(density) { 48.dp.toPx() }

                Surface(
                    color = Color(event.reaction.bgHex),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, Color(event.reaction.accentHex)),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = offsetX.roundToInt().coerceAtLeast(12),
                                y = (offsetY + floatY).roundToInt().coerceAtLeast(16)
                            )
                        }
                        .graphicsLayer {
                            alpha = enterT * exitT
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(8.dp, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ReactionSticker(reaction = event.reaction, size = 24.dp)
                        Text(
                            text = event.reaction.label,
                            color = Color(event.reaction.accentHex),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
