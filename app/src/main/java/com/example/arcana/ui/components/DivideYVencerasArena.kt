package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.DivideArenaAnimState
import com.example.arcana.data.DivideArenaPhase
import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.Player
import com.example.arcana.data.SkillId
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ParchmentText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Datos precalculados de una mota de polvo para la desintegración estilo chasquido
 * (cero asignaciones por frame).
 */
private data class DustGrain(
    val normX: Float,       // 0..1 inside card width
    val normY: Float,       // 0..1 inside card height
    val threshold: Float,   // diagonal erosion front 0..1 when this grain detaches
    val driftX: Float,      // lateral curl drift multiplier
    val driftY: Float,      // initial upward lift
    val sizePx: Float,      // grain size
    val isEmber: Boolean,   // subtle amber/gold spark vs dark ash
    val spinOffset: Float
)

/**
 * 1) ARENA DE POLVO — Se dibuja INTEGRADA sobre la mesa central, DEBAJO de los mazos centrales.
 *    Visible para TODOS los jugadores tanto en fase de selección como en la desintegración.
 */
@Composable
fun DivideDustArenaFloor(
    arena: DivideArenaAnimState,
    tableCenter: Offset,
    arenaRadiusPx: Float,
    disintegrateProgress: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "divide_arena_swirl")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "arena_phase"
    )
    val phaseVal = if (reducedMotion) 0.2f else ambientPhase
    val isDisintegrating = arena.phase == DivideArenaPhase.DISINTEGRATING
    val intensity = if (isDisintegrating) {
        0.55f + sin(disintegrateProgress.coerceIn(0f, 1f) * PI).toFloat() * 0.45f
    } else {
        val ratio = if (arena.requiredCount > 0) arena.selectedCount.toFloat() / arena.requiredCount else 0f
        0.35f + ratio * 0.35f
    }
    val overallAlpha = if (isDisintegrating) {
        val fadeIn = (disintegrateProgress / 0.08f).coerceIn(0f, 1f)
        val fadeOut = (1f - ((disintegrateProgress - 0.84f) / 0.16f).coerceIn(0f, 1f))
        fadeIn * fadeOut
    } else {
        0.92f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (overallAlpha <= 0.01f) return@Canvas
        val rx = arenaRadiusPx
        val ry = arenaRadiusPx * 0.56f
        val cx = tableCenter.x
        val cy = tableCenter.y + ry * 0.12f

        // Soft outer feathering into the tavern table felt (NOT a floating box!)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xD919110A).copy(alpha = overallAlpha * 0.88f),
                    Color(0xB8241910).copy(alpha = overallAlpha * 0.72f),
                    Color(0x55120C08).copy(alpha = overallAlpha * 0.45f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = rx * 1.18f
            ),
            topLeft = Offset(cx - rx * 1.18f, cy - ry * 1.18f),
            size = Size(rx * 2.36f, ry * 2.36f)
        )

        // Subtle inner sand basin & warm dark-emerald/amber magic undertone
        val glowTint = if (isDisintegrating) Color(0xFFD99A36) else Color(0xFF39B87A)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowTint.copy(alpha = 0.24f * intensity * overallAlpha),
                    Color(0xFF5A432C).copy(alpha = 0.28f * overallAlpha),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = rx * 0.92f
            ),
            topLeft = Offset(cx - rx * 0.92f, cy - ry * 0.92f),
            size = Size(rx * 1.84f, ry * 1.84f)
        )

        // Etched arcane stone outer ring integrated onto the felt
        drawOval(
            color = AntiqueGoldBright.copy(alpha = (0.34f + 0.36f * intensity) * overallAlpha),
            topLeft = Offset(cx - rx * 0.96f, cy - ry * 0.96f),
            size = Size(rx * 1.92f, ry * 1.92f),
            style = Stroke(width = 2.0f)
        )
        drawOval(
            color = Color(0xFF8B7356).copy(alpha = 0.46f * overallAlpha),
            topLeft = Offset(cx - rx * 0.78f, cy - ry * 0.78f),
            size = Size(rx * 1.56f, ry * 1.56f),
            style = Stroke(width = 1.4f)
        )

        // Subtle vortex dust currents sweeping across the arena floor
        val swirlSpeed = if (isDisintegrating) 3.6f else 1.0f
        val spin = (phaseVal * swirlSpeed + disintegrateProgress * 1.6f) * (2.0 * PI)
        val moteCount = if (reducedMotion) 14 else 30
        for (i in 0 until moteCount) {
            val orbitFrac = 0.28f + ((i * 0.37f) % 0.68f)
            val pullIn = if (isDisintegrating) {
                (1f - ((disintegrateProgress - 0.26f) / 0.62f).coerceIn(0f, 1f) * 0.42f)
            } else 1f
            val a = spin + i * (2.0 * PI / moteCount) * 1.7
            val mx = cx + cos(a).toFloat() * rx * orbitFrac * pullIn
            val my = cy + sin(a).toFloat() * ry * orbitFrac * pullIn
            val mAlpha = (0.28f + 0.50f * intensity) * overallAlpha * (0.5f + 0.5f * sin(a * 2.0).toFloat())
            val mColor = when {
                i % 4 == 0 -> AntiqueGoldBright
                i % 4 == 1 && !isDisintegrating -> Color(0xFF6CE5A6)
                i % 4 == 2 -> Color(0xFFBCA88E)
                else -> Color(0xFF7D6B57)
            }
            drawCircle(
                color = mColor.copy(alpha = mAlpha),
                radius = if (i % 3 == 0) 3.6f else 2.2f,
                center = Offset(mx, my)
            )
        }
    }
}

/**
 * 2) ESCENA DE DESINTEGRACIÓN ESTILO CHASQUIDO DE THANOS (sobre la Arena de Polvo central):
 *    - 0.00..0.14: Las cartas seleccionadas aparecen sobre la arena con pausa dramática.
 *    - 0.14..0.28: Grietas y energía oscura-dorada recorren sus bordes.
 *    - 0.28..0.84: Desintegración progresiva y escalonada (cada carta se deshace en polvo y fragmentos
 *      que se elevan y luego son absorbidos por el vórtice de la arena inferior).
 *    - 0.84..1.00: Las últimas brasas se disipan limpiamente devolviendo la mesa intacta.
 */
@Composable
fun DivideYVencerasArenaOverlay(
    arena: DivideArenaAnimState,
    tableCenter: Offset,
    arenaRadiusPx: Float,
    skillAudio: ArcanaSkillAudio?,
    reducedMotion: Boolean,
    externalProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val internalProgress = remember(arena.id, arena.phase) { Animatable(0f) }
    val cardCount = arena.selectedCount.coerceAtLeast(if (arena.phase == DivideArenaPhase.DISINTEGRATING) 1 else 0)
    val dur = arena.durationMs.toInt().coerceIn(1800, 4000)

    LaunchedEffect(arena.id, arena.phase, skillAudio) {
        if (arena.phase == DivideArenaPhase.DISINTEGRATING && skillAudio != null) {
            skillAudio.playGenericSkillPresentation(
                skillId = SkillId.DIVIDE_Y_VENCERAS,
                eventKey = "divide_arena_${arena.id}"
            )
        }
    }

    LaunchedEffect(arena.id, arena.phase, externalProgress != null) {
        if (externalProgress != null) return@LaunchedEffect
        if (arena.phase == DivideArenaPhase.DISINTEGRATING) {
            internalProgress.snapTo(0f)
            internalProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = dur, easing = LinearEasing)
            )
        } else {
            internalProgress.snapTo(0f)
        }
    }

    val p = if (arena.phase == DivideArenaPhase.DISINTEGRATING) {
        (externalProgress?.invoke() ?: internalProgress.value).coerceIn(0f, 1f)
    } else 0f
    val cardW = if (cardCount >= 5) 42.dp else 52.dp
    val cardH = if (cardCount >= 5) 62.dp else 76.dp
    val density = LocalDensity.current
    val cardWPx = with(density) { cardW.toPx() }
    val cardHPx = with(density) { cardH.toPx() }
    val gapPx = with(density) { (if (cardCount >= 5) 8.dp else 12.dp).toPx() }

    // Precompute deterministic dust particles per card (zero allocations per frame)
    val grainsByCard = remember(arena.id, cardCount, reducedMotion) {
        val perCard = if (reducedMotion) 18 else 36
        List(cardCount.coerceAtLeast(1)) { cIdx ->
            val rng = Random(arena.id.toInt() * 97 + cIdx * 31 + 17)
            List(perCard) { gIdx ->
                val nx = rng.nextFloat()
                val ny = rng.nextFloat()
                // Diagonal Thanos-snap erosion front sweeping from top-right (0) to bottom-left (1)
                val diag = ((1f - nx) * 0.58f + ny * 0.42f + (rng.nextFloat() - 0.5f) * 0.14f).coerceIn(0f, 1f)
                DustGrain(
                    normX = nx,
                    normY = ny,
                    threshold = diag,
                    driftX = 28f + rng.nextFloat() * 72f,
                    driftY = -20f - rng.nextFloat() * 68f,
                    sizePx = 2.0f + rng.nextFloat() * 4.4f,
                    isEmber = gIdx % 5 == 0,
                    spinOffset = rng.nextFloat() * 6.28f
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Phase A: Live card selection slots hovering quietly over the Dust Arena (always face-down!)
        if (arena.phase == DivideArenaPhase.SELECTING && arena.selectedCount > 0) {
            val shown = arena.selectedCount.coerceAtMost(8)
            val totalW = shown * cardWPx + (shown - 1) * gapPx
            val startX = tableCenter.x - totalW * 0.5f
            val baseY = tableCenter.y - cardHPx * 0.55f

            for (i in 0 until shown) {
                val cX = startX + i * (cardWPx + gapPx)
                val arch = sin((i + 0.5f) / shown * PI).toFloat() * 10f
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset { IntOffset(cX.roundToInt(), (baseY - arch).roundToInt()) }
                        .graphicsLayer {
                            alpha = 0.88f
                            rotationZ = (i - (shown - 1) * 0.5f) * 3.5f
                            shadowElevation = 8f
                        }
                )
            }
        }

        // Phase B: Thanos-Snap Progressive Disintegration over the Dust Arena!
        if (arena.phase == DivideArenaPhase.DISINTEGRATING && cardCount > 0) {
            val staggerWindow = 0.24f
            val perCardLag = if (cardCount <= 1) 0f else (staggerWindow / (cardCount - 1)).coerceAtMost(0.065f)
            val totalW = cardCount * cardWPx + (cardCount - 1) * gapPx
            val startX = tableCenter.x - totalW * 0.5f
            val baseY = tableCenter.y - cardHPx * 0.62f

            // Subtle dark-fantasy spotlight dimming around the Dust Arena (keeps table context alive!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
                val fadeOut = (1f - ((p - 0.84f) / 0.16f).coerceIn(0f, 1f))
                val dimAlpha = fadeIn * fadeOut * 0.34f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xCC060408).copy(alpha = dimAlpha)),
                        center = tableCenter,
                        radius = arenaRadiusPx * 1.45f
                    )
                )
            }

            // Render surviving diagonal portion of each face-down card
            for (i in 0 until cardCount) {
                val cardStartDisintegrate = 0.24f + i * perCardLag
                val cardEndDisintegrate = (cardStartDisintegrate + 0.42f).coerceAtMost(0.86f)
                val localD = ((p - cardStartDisintegrate) / (cardEndDisintegrate - cardStartDisintegrate).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                val entryFade = (p / 0.10f).coerceIn(0f, 1f)
                val riseLift = (1f - entryFade) * 16f
                val arch = sin((i + 0.5f) / cardCount.coerceAtLeast(1) * PI).toFloat() * 12f
                val leftX = startX + i * (cardWPx + gapPx)
                val topY = baseY - arch + riseLift
                val rotZ = (i - (cardCount - 1) * 0.5f) * 3.8f

                if (localD < 0.99f) {
                    val energyIgnite = ((p - 0.12f) / 0.16f).coerceIn(0f, 1f) * (1f - localD * 0.7f)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(leftX.roundToInt(), topY.roundToInt()) }
                            .size(cardW, cardH)
                            .graphicsLayer {
                                rotationZ = rotZ
                                alpha = entryFade * (1f - localD * 0.92f).coerceIn(0f, 1f)
                                scaleX = 1f - localD * 0.08f
                                scaleY = 1f - localD * 0.06f
                            }
                    ) {
                        // Clip surviving lower-left side progressively as the snap front sweeps across!
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val surviveRight = size.width * (1f - localD * 1.05f).coerceIn(0f, 1f)
                            if (surviveRight > 1f) {
                                clipRect(left = 0f, top = 0f, right = surviveRight, bottom = size.height) {
                                    // Crisp dark-fantasy card back silhouette matching ARCANA's cards
                                    drawRoundRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color(0xFF2B2017), Color(0xFF140E0A)),
                                            start = Offset.Zero,
                                            end = Offset(size.width, size.height)
                                        ),
                                        size = size,
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = AntiqueGoldBright.copy(alpha = 0.85f),
                                        size = size,
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                        style = Stroke(width = 1.6.dp.toPx())
                                    )
                                    drawCircle(
                                        color = AntiqueGoldBright.copy(alpha = 0.55f),
                                        radius = size.width * 0.24f,
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        style = Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                            }
                            // Glowing fracture front line igniting where card turns to dust
                            if (localD > 0.02f || energyIgnite > 0.1f) {
                                val edgeX = surviveRight.coerceIn(0f, size.width)
                                val edgeAlpha = (if (localD > 0.02f) (1f - localD) * 0.95f else energyIgnite * 0.65f)
                                drawLine(
                                    color = Color(0xFFFFB54C).copy(alpha = edgeAlpha),
                                    start = Offset(edgeX, 0f),
                                    end = Offset((edgeX - 10f).coerceAtLeast(0f), size.height),
                                    strokeWidth = 3.2f
                                )
                            }
                        }
                    }
                }
            }

            // Detached dust grains, fragments & embers drifting off EVERY card and swirling into the Dust Arena!
            Canvas(modifier = Modifier.fillMaxSize()) {
                val arenaSinkCenter = Offset(tableCenter.x, tableCenter.y + arenaRadiusPx * 0.08f)
                for (i in 0 until cardCount) {
                    val cardStartDisintegrate = 0.24f + i * perCardLag
                    val cardEndDisintegrate = (cardStartDisintegrate + 0.42f).coerceAtMost(0.86f)
                    val arch = sin((i + 0.5f) / cardCount.coerceAtLeast(1) * PI).toFloat() * 12f
                    val leftX = startX + i * (cardWPx + gapPx)
                    val topY = baseY - arch
                    val grains = grainsByCard.getOrElse(i) { grainsByCard.first() }

                    for (g in grains) {
                        val grainStart = cardStartDisintegrate + g.threshold * (cardEndDisintegrate - cardStartDisintegrate) * 0.85f
                        val grainDur = 0.28f
                        val gt = ((p - grainStart) / grainDur).coerceIn(0f, 1f)
                        if (gt <= 0.005f || gt >= 0.995f) continue

                        val originX = leftX + g.normX * cardWPx
                        val originY = topY + g.normY * cardHPx
                        // First curl upward/sideways off the card (Thanos snap!), then pull smoothly into the Dust Arena vortex!
                        val driftPhase = (gt * 1.4f).coerceIn(0f, 1f)
                        val sinkPhase = ((gt - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        val curlX = originX + g.driftX * driftPhase * (if (reducedMotion) 0.4f else 1f) +
                            sin((gt * 5f + g.spinOffset).toDouble()).toFloat() * 10f
                        val curlY = originY + g.driftY * driftPhase * (1f - sinkPhase * 0.5f)
                        val px = lerpFloat(curlX, arenaSinkCenter.x, sinkPhase * sinkPhase * 0.72f)
                        val py = lerpFloat(curlY, arenaSinkCenter.y, sinkPhase * sinkPhase * 0.78f)
                        val gAlpha = sin(gt * PI).toFloat().coerceIn(0f, 1f) * 0.94f
                        val col = when {
                            g.isEmber -> lerp(Color(0xFFFFD67A), Color(0xFFFF7A2F), gt)
                            else -> lerp(Color(0xFFD6C2A3), Color(0xFF4F4238), gt)
                        }
                        val sz = g.sizePx * (1f - gt * 0.45f)
                        drawRect(
                            color = col.copy(alpha = gAlpha),
                            topLeft = Offset(px - sz * 0.5f, py - sz * 0.5f),
                            size = Size(sz, sz * 0.85f)
                        )
                    }
                }
            }
        }

        // Compact floating indicator integrated lightly above the arena (never a modal window!)
        val statusText = when (arena.phase) {
            DivideArenaPhase.SELECTING ->
                "Arena de Polvo · ${arena.activatorName} elige (${arena.selectedCount}/${arena.requiredCount})"
            DivideArenaPhase.DISINTEGRATING ->
                "Divide y Vencerás · ${arena.activatorName} devuelve $cardCount"
        }
        val pillAlpha = if (arena.phase == DivideArenaPhase.DISINTEGRATING) {
            sin(p * PI).toFloat().coerceIn(0f, 1f)
        } else 0.94f
        if (pillAlpha > 0.05f) {
            Surface(
                color = Color(0xE818120B),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, AntiqueGoldBright.copy(alpha = 0.82f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 66.dp)
                    .graphicsLayer { alpha = pillAlpha }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AntiqueGoldBright,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusText,
                        color = AntiqueGoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 3) SELECTOR COMPACTO — Reemplaza desde cero el antiguo HUD con cenizas integradas.
 *    Solo permite al activador elegir sus cartas reales desbloqueadas mientras sincroniza
 *    en vivo el conteo hacia la Arena de Polvo central visible para todos.
 */
@Composable
fun DivideYVencerasSelectorContent(
    game: EnCasaGameState,
    activator: Player,
    onSelectionChanged: (selectedCount: Int, requiredCount: Int) -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val unlocked = remember(activator.hand, game.lockedCards) {
        activator.hand.filterNot { game.isCardLocked(it.id) }
    }
    val required = minOf(floor(activator.hand.size / 2.0).toInt(), unlocked.size)
    var selected by remember(activator.id, game.pendingProcedure?.id) { mutableStateOf(setOf<String>()) }

    LaunchedEffect(selected.size, required) {
        onSelectionChanged(selected.size, required)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (required == 0) "Sin cartas disponibles" else "Elige $required para la Arena de Polvo",
                color = AntiqueGoldBright,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                color = if (selected.size == required) Color(0xFF1A422B) else Color(0xFF281E14),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (selected.size == required) Color(0xFF53E38B) else AntiqueGold)
            ) {
                Text(
                    text = "${selected.size}/$required",
                    color = if (selected.size == required) Color(0xFF7CF7AC) else AntiqueGoldBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        if (unlocked.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                items(unlocked, key = { it.id }) { card ->
                    val isPicked = card.id in selected
                    Box(
                        modifier = Modifier.graphicsLayer {
                            translationY = if (isPicked) -10f else 0f
                            scaleX = if (isPicked) 1.05f else 0.97f
                            scaleY = if (isPicked) 1.05f else 0.97f
                            alpha = if (selected.size == required && !isPicked) 0.54f else 1f
                        },
                        contentAlignment = Alignment.TopEnd
                    ) {
                        ArcanaCardView(
                            card = card,
                            width = 66.dp,
                            height = 98.dp,
                            selected = isPicked,
                            playable = !isPicked && selected.size < required,
                            onClick = {
                                selected = if (isPicked) {
                                    selected - card.id
                                } else if (selected.size < required) {
                                    selected + card.id
                                } else {
                                    selected
                                }
                            }
                        )
                        if (isPicked) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 4.dp, y = (-4).dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(ArcaneCrimson)
                                    .border(1.5.dp, AntiqueGoldBright, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Seleccionada",
                                    tint = ParchmentText,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onConfirm(selected.toList()) },
            enabled = selected.size == required,
            colors = ButtonDefaults.buttonColors(
                containerColor = AntiqueGold,
                contentColor = ObsidianNight
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("divide_confirm_button")
        ) {
            Text(
                text = if (required == 0) "CONTINUAR" else "DESINTEGRAR (${selected.size}/$required)",
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t
