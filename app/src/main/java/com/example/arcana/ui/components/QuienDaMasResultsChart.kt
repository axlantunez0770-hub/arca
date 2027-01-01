package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.Player
import com.example.ui.theme.*
import kotlinx.coroutines.delay

/** Tiempo mínimo obligatorio de visualización de la gráfica de Quién Da Más (3 segundos). */
const val QUIEN_DA_MAS_REVEAL_MIN_MS = 3000L

data class QuienDaMasChartEntry(
    val playerId: String,
    val name: String,
    val characterId: String?,
    val seatIndex: Int,
    val score: Int,
    val isWinner: Boolean,
    val isLoser: Boolean,
    val isTiedForMax: Boolean,
    val isProtectedByDome: Boolean,
    val potPenaltyCount: Int
)

/**
 * Función pura que adapta los resultados REALES calculados por ArcanaGameEngine
 * para Quién Da Más sin recalcular ni modificar puntuaciones.
 */
fun buildQuienDaMasChartEntries(
    players: List<Player>,
    scores: Map<String, Int>,
    penalizedPlayerIds: List<String>,
    tiedPlayerIds: List<String>,
    potCount: Int
): List<QuienDaMasChartEntry> {
    if (players.isEmpty() || scores.isEmpty()) return emptyList()
    val minScore = players.mapNotNull { scores[it.id] }.minOrNull() ?: 0
    val maxScore = players.mapNotNull { scores[it.id] }.maxOrNull() ?: 0
    return players.mapIndexed { idx, p ->
        val score = scores[p.id] ?: 0
        val isLoser = p.id in penalizedPlayerIds
        val isTied = p.id in tiedPlayerIds
        val isProtected = !isLoser && !isTied && tiedPlayerIds.isEmpty() && penalizedPlayerIds.isEmpty() && score == maxScore && maxScore > minScore
        QuienDaMasChartEntry(
            playerId = p.id,
            name = p.name,
            characterId = p.characterId,
            seatIndex = idx,
            score = score,
            isWinner = score == minScore && !isLoser && !isTied,
            isLoser = isLoser,
            isTiedForMax = isTied,
            isProtectedByDome = isProtected,
            potPenaltyCount = if (isLoser) potCount else 0
        )
    }
}

/**
 * Gráfica animada de resultados de Quién Da Más con los personajes reales de la partida.
 * - Muestra skin/avatar real, nombre, barra animada y puntaje exacto.
 * - Mantiene visualización mínima obligatoria de 3 segundos (`QUIEN_DA_MAS_REVEAL_MIN_MS`)
 *   sin permitir saltos accidentales ni bloqueos del hilo principal.
 */
@Composable
fun QuienDaMasResultsChart(
    procId: String,
    players: List<Player>,
    scores: Map<String, Int>,
    penalizedPlayerIds: List<String>,
    tiedPlayerIds: List<String>,
    potCount: Int,
    activatorPlayerId: String?,
    reducedMotion: Boolean = false,
    onMinDurationElapsed: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val entries = remember(players, scores, penalizedPlayerIds, tiedPlayerIds, potCount) {
        buildQuienDaMasChartEntries(
            players = players,
            scores = scores,
            penalizedPlayerIds = penalizedPlayerIds,
            tiedPlayerIds = tiedPlayerIds,
            potCount = potCount
        )
    }
    if (entries.isEmpty()) return

    val minVal = remember(entries) { entries.minOf { it.score } }
    val maxVal = remember(entries) { entries.maxOf { it.score } }
    val barProgress = remember(procId) { Animatable(if (reducedMotion) 1f else 0f) }
    val timerProgress = remember(procId) { Animatable(0f) }
    var elapsed by remember(procId) { mutableStateOf(false) }

    LaunchedEffect(procId) {
        onMinDurationElapsed(false)
        elapsed = false
        if (!reducedMotion) {
            barProgress.snapTo(0f)
            barProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
            )
        } else {
            barProgress.snapTo(1f)
        }
    }

    LaunchedEffect(procId) {
        timerProgress.snapTo(0f)
        timerProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = QUIEN_DA_MAS_REVEAL_MIN_MS.toInt(), easing = androidx.compose.animation.core.LinearEasing)
        )
        elapsed = true
        onMinDurationElapsed(true)
    }

    val useHorizontalScroll = entries.size > 5
    val colWidth = when {
        entries.size <= 3 -> 78.dp
        entries.size == 4 -> 66.dp
        entries.size == 5 -> 56.dp
        else -> 58.dp
    }
    val avatarSize = when {
        entries.size <= 3 -> 46.dp
        entries.size == 4 -> 40.dp
        else -> 36.dp
    }
    val maxBarHeight = 108.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("quien_da_mas_chart"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Legend pill (concise, zero duplicate titles)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AntiqueGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "Menor suma gana",
                    color = AntiqueGoldBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (potCount > 0) {
                Surface(
                    color = ArcaneCrimson.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, ArcaneCrimson.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Bote: $potCount cartas",
                        color = Color(0xFFFFA5B4),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Chart container
        val scrollState = rememberScrollState()
        val rowModifier = if (useHorizontalScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp)
        } else {
            Modifier.fillMaxWidth()
        }

        Row(
            modifier = rowModifier,
            horizontalArrangement = if (useHorizontalScroll) Arrangement.spacedBy(8.dp) else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            entries.forEach { entry ->
                // Normalized height keeps even negative scores (activator -1) cleanly visible
                val range = (maxVal - minOf(minVal, 0)).coerceAtLeast(1)
                val shifted = (entry.score - minOf(minVal, 0)).coerceAtLeast(0)
                val fraction = (0.16f + 0.84f * (shifted.toFloat() / range.toFloat())).coerceIn(0.16f, 1f)
                val animFraction = fraction * barProgress.value
                val isActivator = entry.playerId == activatorPlayerId

                val barColorTop = when {
                    entry.isLoser -> Color(0xFFFF596E)
                    entry.isTiedForMax -> Color(0xFFFFB74D)
                    entry.isProtectedByDome -> Color(0xFF6AF2E3)
                    entry.isWinner -> AntiqueGoldBright
                    else -> Color(0xFF8A79B8)
                }
                val barColorBottom = when {
                    entry.isLoser -> Color(0xFF6D1120)
                    entry.isTiedForMax -> Color(0xFF693B08)
                    entry.isProtectedByDome -> Color(0xFF0E4D57)
                    entry.isWinner -> Color(0xFF6B4C0A)
                    else -> Color(0xFF2E2440)
                }
                val badgeBorder = when {
                    entry.isWinner -> AntiqueGoldBright
                    entry.isLoser -> ArcaneCrimson
                    entry.isTiedForMax -> ArcaneAmber
                    entry.isProtectedByDome -> ArcaneShield
                    else -> ObsidianCardBorder
                }

                Column(
                    modifier = Modifier
                        .width(colWidth)
                        .testTag("qdm_bar_${entry.playerId}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Status icon / crown / penalty badge
                    Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                        when {
                            entry.isWinner -> Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Ganador",
                                tint = AntiqueGoldBright,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { alpha = barProgress.value }
                            )
                            entry.isLoser -> Text(
                                text = "+${entry.potPenaltyCount}",
                                color = Color(0xFFFF98A8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.graphicsLayer { alpha = barProgress.value }
                            )
                            entry.isProtectedByDome -> Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Protegido por Domo",
                                tint = ArcaneShield,
                                modifier = Modifier.size(15.dp)
                            )
                            entry.isTiedForMax -> Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = "Empate",
                                tint = ArcaneAmber,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Animated vertical bar area
                    Box(
                        modifier = Modifier
                            .height(maxBarHeight)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        // Subtle track background
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(Color(0x331B1226))
                        )
                        // Animated score fill
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height((maxBarHeight * animFraction).coerceAtLeast(10.dp))
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(Brush.verticalGradient(listOf(barColorTop, barColorBottom)))
                                .border(
                                    width = if (entry.isWinner || entry.isLoser) 1.5.dp else 1.dp,
                                    color = badgeBorder.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                )
                        )
                        // Score pill hovering cleanly at the base/center of the bar
                        Surface(
                            color = Color(0xDD120B1B),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.8.dp, badgeBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = "${entry.score}",
                                color = if (entry.isWinner) AntiqueGoldBright else ParchmentText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    // Real character avatar
                    Box(contentAlignment = Alignment.Center) {
                        if (entry.isWinner) {
                            Box(
                                modifier = Modifier
                                    .size(avatarSize + 6.dp)
                                    .clip(CircleShape)
                                    .background(AntiqueGoldBright.copy(alpha = 0.25f * barProgress.value))
                            )
                        }
                        TavernMiniAvatar(
                            relSeatIndex = entry.seatIndex,
                            size = avatarSize,
                            highlighted = entry.isWinner || entry.isLoser,
                            characterId = entry.characterId
                        )
                    }

                    // Clear player name (distinguishable even with 8 players)
                    Text(
                        text = entry.name,
                        color = when {
                            entry.isWinner -> AntiqueGoldBright
                            entry.isLoser -> Color(0xFFFFA5B4)
                            else -> ParchmentText
                        },
                        fontSize = 10.sp,
                        fontWeight = if (entry.isWinner || entry.isLoser) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isActivator) {
                        Text(
                            text = "(-1)",
                            color = MutedAsh,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Spacer(Modifier.height(11.dp))
                    }
                }
            }
        }

        // Sleek 3-second minimum presentation bar
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LinearProgressIndicator(
                progress = { timerProgress.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .testTag("quien_da_mas_timer_bar"),
                color = if (elapsed) ArcaneShield else AntiqueGoldBright,
                trackColor = ObsidianCardBorder
            )
            if (!elapsed) {
                val secsLeft = ((1f - timerProgress.value) * (QUIEN_DA_MAS_REVEAL_MIN_MS / 1000f))
                    .coerceAtLeast(0.1f)
                Text(
                    text = String.format("Mostrando resultados… %.1f s", secsLeft),
                    color = MutedAsh,
                    fontSize = 10.sp
                )
            }
        }
    }
}
