package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.ArcanaViewModel
import com.example.arcana.audio.ArcanaSfx
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.Player
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ParchmentText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private enum class DividePhase {
    PRESENTATION,
    SELECTING,
    ASH_TO_DECK
}

/**
 * Rediseño completo de «Divide y Vencerás» en 3 fases:
 * 1. Presentación: 4 cartas ordenadas en el centro; 2 se desintegran en cenizas y partículas.
 * 2. Selección: HUD claro «Decide cuáles descartas» con distinción visual de cartas elegidas.
 * 3. Finalización: las cartas elegidas se desintegran y sus cenizas descienden limpiamente
 *    hacia la zona inferior del mazo antes de confirmar la regla exacta del motor.
 */
@Composable
fun DivideYVencerasProcedureContent(
    game: EnCasaGameState,
    activator: Player,
    viewModel: ArcanaViewModel
) {
    val unlocked = remember(activator.hand, game.lockedCards) {
        activator.hand.filterNot { game.isCardLocked(it.id) }
    }
    val required = minOf(floor(activator.hand.size / 2.0).toInt(), unlocked.size)
    val animationsOn = viewModel.uiState.value.gameSettings.animationsEnabled
    val reducedMotion = viewModel.uiState.value.gameSettings.reducedMotion

    var phase by remember(activator.id) {
        mutableStateOf(if (animationsOn) DividePhase.PRESENTATION else DividePhase.SELECTING)
    }
    var selected by remember(activator.id) { mutableStateOf(setOf<String>()) }

    // Trigger finale ash sweep once user confirms valid selection
    LaunchedEffect(phase) {
        if (phase == DividePhase.ASH_TO_DECK) {
            viewModel.audio.play(ArcanaSfx.DISCARD)
        }
    }

    AnimatedContent(
        targetState = phase,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "divide_phase"
    ) { currentPhase ->
        when (currentPhase) {
            DividePhase.PRESENTATION -> {
                DividePresentationStage(
                    reducedMotion = reducedMotion,
                    onBurnStart = { viewModel.audio.play(ArcanaSfx.DISCARD) },
                    onFinished = { phase = DividePhase.SELECTING }
                )
            }

            DividePhase.SELECTING -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Decide cuáles descartas",
                        color = AntiqueGoldBright,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (required == 0) {
                            "No tienes suficientes cartas desbloqueadas para devolver."
                        } else {
                            "Elige $required carta(s) desbloqueada(s) para enviar al fondo del mazo (${selected.size}/$required)."
                        },
                        color = MutedAsh,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )

                    if (unlocked.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            items(unlocked, key = { it.id }) { card ->
                                val isPicked = card.id in selected
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            translationY = if (isPicked) -10f else 0f
                                            scaleX = if (isPicked) 1.04f else 0.98f
                                            scaleY = if (isPicked) 1.04f else 0.98f
                                            alpha = if (selected.size == required && !isPicked) 0.58f else 1f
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
                                            viewModel.audio.play(ArcanaSfx.SELECT)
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
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = "Seleccionada para descartar",
                                                tint = Color(0xFFFFE5B4),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (required == 0 || !animationsOn) {
                                viewModel.resolveDivide(selected.toList())
                            } else {
                                phase = DividePhase.ASH_TO_DECK
                            }
                        },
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
                            text = if (required == 0) {
                                "CONTINUAR"
                            } else {
                                "DESCARTAR (${selected.size}/$required)"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            DividePhase.ASH_TO_DECK -> {
                val chosenCards = remember(unlocked, selected) {
                    unlocked.filter { it.id in selected }
                }
                DivideAshDisintegrateStage(
                    discardedCards = chosenCards,
                    reducedMotion = reducedMotion,
                    onFinished = { viewModel.resolveDivide(selected.toList()) }
                )
            }
        }
    }
}

/**
 * Fase 1: Muestra 4 cartas alineadas en el centro y desintegra 2 de ellas en cenizas limpiamente.
 */
@Composable
private fun DividePresentationStage(
    reducedMotion: Boolean,
    onBurnStart: () -> Unit,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        var firedBurn = false
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 950 else 1550,
                easing = LinearEasing
            )
        ) {
            if (!firedBurn && value >= 0.34f) {
                firedBurn = true
                onBurnStart()
            }
        }
        onFinished()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "DIVIDE Y VENCERÁS",
            color = AntiqueGoldBright,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
        ) {
            val p = progress.value
            val appearT = (p / 0.24f).coerceIn(0f, 1f)
            val burnT = ((p - 0.32f) / 0.48f).coerceIn(0f, 1f)
            val fadeEnd = (1f - ((p - 0.86f) / 0.14f).coerceIn(0f, 1f))

            val cardW = 54.dp.toPx()
            val cardH = 82.dp.toPx()
            val gap = 14.dp.toPx()
            val totalW = cardW * 4f + gap * 3f
            val startX = (size.width - totalW) * 0.5f
            val centerY = size.height * 0.50f

            for (i in 0 until 4) {
                val burns = (i == 2 || i == 3)
                val x = startX + i * (cardW + gap)
                val lift = (1f - appearT) * 18.dp.toPx()
                val topY = centerY - cardH * 0.5f + lift
                val cardAlpha = if (burns) {
                    (appearT * (1f - burnT * 1.15f) * fadeEnd).coerceIn(0f, 1f)
                } else {
                    (appearT * fadeEnd).coerceIn(0f, 1f)
                }

                if (cardAlpha > 0.01f) {
                    val fillCol = if (burns) {
                        lerp(Color(0xFF3E265B), Color(0xFF2B1C19), burnT)
                    } else {
                        Color(0xFF244038)
                    }
                    val borderCol = if (burns) {
                        lerp(AntiqueGoldBright, Color(0xFFFF6D3F), burnT)
                    } else {
                        Color(0xFF52E090)
                    }
                    drawRoundRect(
                        color = Color(0x99050208).copy(alpha = cardAlpha),
                        topLeft = Offset(x + 2f, topY + 5f),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = fillCol.copy(alpha = cardAlpha),
                        topLeft = Offset(x, topY),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = borderCol.copy(alpha = cardAlpha),
                        topLeft = Offset(x, topY),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 2.6f)
                    )
                    // Inner minimal emblem line
                    drawCircle(
                        color = borderCol.copy(alpha = cardAlpha * 0.55f),
                        radius = cardW * 0.22f,
                        center = Offset(x + cardW * 0.5f, topY + cardH * 0.5f),
                        style = Stroke(width = 2f)
                    )
                }

                // Ash & ember particles rising cleanly off the 2 disintegrating cards
                if (burns && burnT in 0.02f..0.98f) {
                    val count = if (reducedMotion) 8 else 16
                    for (k in 0 until count) {
                        val seed = (i * 17 + k * 31) % 100 / 100f
                        val px = x + cardW * (0.15f + 0.70f * seed) + sin((burnT * 5f + k).toDouble()).toFloat() * 10f
                        val py = topY + cardH * (1f - burnT * (0.55f + seed * 0.65f)) - burnT * 24f
                        val pAlpha = (1f - burnT).coerceIn(0f, 1f) * 0.90f
                        val col = when {
                            k % 3 == 0 -> Color(0xFFFF8C42)
                            k % 3 == 1 -> Color(0xFF9E948C)
                            else -> Color(0xFFFFE09E)
                        }
                        drawCircle(
                            color = col.copy(alpha = pAlpha),
                            radius = (1f - burnT * 0.45f) * (if (k % 2 == 0) 4.5f else 2.8f),
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
        Text(
            text = "La mitad de tus cartas se devuelve al fondo del mazo.",
            color = ParchmentText,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Fase 3: Desintegra las cartas seleccionadas en cenizas y las desplaza limpiamente
 * hacia la zona inferior del mazo, sin dejar partículas residuales.
 */
@Composable
private fun DivideAshDisintegrateStage(
    discardedCards: List<ArcanaCard>,
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 650 else 1050,
                easing = FastOutSlowInEasing
            )
        )
        onFinished()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Enviando cenizas debajo del mazo…",
            color = AntiqueGoldBright,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val previewCards = discardedCards.take(4)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .graphicsLayer {
                        val p = progress.value
                        val burnOut = (p / 0.45f).coerceIn(0f, 1f)
                        alpha = (1f - burnOut * 1.15f).coerceIn(0f, 1f)
                        scaleX = 1f - burnOut * 0.14f
                        scaleY = 1f - burnOut * 0.14f
                        translationY = burnOut * 16f
                    }
            ) {
                previewCards.forEach { card ->
                    ArcanaCardView(
                        card = card,
                        width = 52.dp,
                        height = 76.dp,
                        selected = true,
                        playable = false
                    )
                }
            }

            // Ash stream drifting cleanly downward to the bottom-of-deck zone and fading out cleanly
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = progress.value
                val targetX = size.width * 0.5f
                val targetY = size.height - 14.dp.toPx()

                // Soft deck-bottom target slot glow
                val slotAlpha = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.65f
                drawRoundRect(
                    color = AntiqueGoldBright.copy(alpha = slotAlpha * 0.22f),
                    topLeft = Offset(targetX - 38.dp.toPx(), targetY - 6.dp.toPx()),
                    size = Size(76.dp.toPx(), 12.dp.toPx()),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRoundRect(
                    color = AntiqueGoldBright.copy(alpha = slotAlpha),
                    topLeft = Offset(targetX - 38.dp.toPx(), targetY - 6.dp.toPx()),
                    size = Size(76.dp.toPx(), 12.dp.toPx()),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 1.8f)
                )

                val particleCount = if (reducedMotion) 14 else 28
                for (i in 0 until particleCount) {
                    val delayFrac = (i % 7) * 0.045f
                    val localT = ((p - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                    if (localT <= 0.01f || localT >= 0.99f) continue

                    val spread = ((i % 9) - 4) * (size.width * 0.055f)
                    val startX = targetX + spread
                    val startY = 38.dp.toPx() + (i % 3) * 14.dp.toPx()
                    val sway = sin((localT * 4f + i) * 1.2).toFloat() * 14f * (1f - localT)
                    val x = startX + (targetX - startX) * (localT * localT) + sway
                    val y = startY + (targetY - startY) * localT
                    val pAlpha = sin(localT * PI).toFloat().coerceIn(0f, 1f) * 0.92f
                    val col = when {
                        i % 3 == 0 -> Color(0xFFFF8C42)
                        i % 3 == 1 -> Color(0xFF9C9087)
                        else -> AntiqueGoldBright
                    }
                    drawCircle(
                        color = col.copy(alpha = pAlpha),
                        radius = (1f - localT * 0.55f) * (if (i % 2 == 0) 4.4f else 2.8f),
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}
