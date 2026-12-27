package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.MatchAward
import com.example.arcana.engine.MatchRecordEngine
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.ArcaneShield
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ParchmentText
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cinemática de victoria unificada (modo Local y modo Online):
 * - Fase 1: Muestra claramente la(s) última(s) carta(s) lanzada(s) por el ganador sobre la mesa.
 * - Fase 2: Enfoque dramático sobre el retrato del personaje ganador con una corona dorada animada,
 *           partículas y resplandor mágico.
 * - Fase 3: Pantalla de resultados con puntuaciones, REGISTRO DE LA PARTIDA (un premio único real
 *           por participante), historial y botones de acción.
 */
@Composable
fun ArcanaVictoryCinematic(
    game: EnCasaGameState,
    reducedMotion: Boolean,
    inventoryNote: String? = null,
    primaryActionLabel: String,
    secondaryActionLabel: String? = null,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)? = null,
    onShowHistory: (() -> Unit)? = null,
    tableBackdrop: (@Composable () -> Unit)? = null
) {
    val winnerIndex = remember(game.players, game.winnerId) {
        game.players.indexOfFirst { it.id == game.winnerId }.coerceAtLeast(0)
    }
    val winner = remember(game.players, game.winnerId) {
        game.players.find { it.id == game.winnerId } ?: game.players.firstOrNull()
    }
    val winnerChar = remember(winner, winnerIndex) {
        ArcanaCharacters.resolve(winner?.characterId, winnerIndex)
    }
    val lastCards = remember(game.lastWinningCards, game.discardPile) {
        if (game.lastWinningCards.isNotEmpty()) game.lastWinningCards
        else listOfNotNull(game.topDiscard)
    }
    val awards = remember(game.matchAwards, game.matchId, game.winnerId, game.players.size) {
        if (game.matchAwards.isNotEmpty()) game.matchAwards
        else {
            val winnerIds = buildSet {
                game.winnerId?.let { add(it) }
                game.finalScores.filter { it.isWinner }.forEach { add(it.playerId) }
            }
            MatchRecordEngine.buildMatchAwards(game, winnerIds)
        }
    }

    // 0 = Last card reveal, 1 = Crowned character spotlight, 2 = Results + REGISTRO DE LA PARTIDA
    var phase by remember(game.matchId) {
        mutableIntStateOf(if (reducedMotion) 2 else 0)
    }
    LaunchedEffect(game.matchId, reducedMotion) {
        if (!reducedMotion) {
            // Fase 1: tiempo suficiente para reconocer color, número o habilidad de la última carta
            delay(2000L)
            phase = 1
            // Fase 2: retrato ganador + corona dorada animada + partículas
            delay(2500L)
            phase = 2
        }
    }

    val crownDrop = remember(game.matchId) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(phase, reducedMotion) {
        if (phase >= 1) {
            if (reducedMotion) {
                crownDrop.snapTo(1f)
            } else {
                crownDrop.snapTo(0f)
                crownDrop.animateTo(
                    1f,
                    spring(dampingRatio = 0.52f, stiffness = 135f)
                )
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "victory_fx")
    val shimmer by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "victory_shimmer"
    )
    val glowPulse by animateFloatAsState(
        targetValue = if (phase >= 1) 1f else 0.45f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "victory_glow_pulse"
    )

    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        if (tableBackdrop != null && phase == 0) {
            Box(modifier = Modifier.fillMaxSize()) {
                tableBackdrop()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xBB0A060E),
                                Color(0x7A0C0710),
                                Color(0xD80A060E)
                            )
                        )
                    )
            )
        } else {
            ArcanaBackground { Spacer(Modifier.fillMaxSize()) }
        }

        // Luz radial dorada y partículas mágicas (Fases 1 y 2)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val focalY = if (phase == 1) size.height * 0.44f else size.height * 0.24f
            val center = Offset(size.width / 2f, focalY)
            val baseColor = if (phase == 0) winnerChar.glow else AntiqueGoldBright

            // Haz radial de luz teatral
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        baseColor.copy(alpha = (if (phase == 1) 0.42f else 0.26f) * glowPulse),
                        ArcaneViolet.copy(alpha = 0.14f * glowPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.72f
                ),
                center = center,
                radius = size.minDimension * 0.72f
            )

            if (!reducedMotion && phase >= 1) {
                val rays = 12
                val rayLen = size.minDimension * 0.60f
                for (i in 0 until rays) {
                    val ang = ((i * (360f / rays)) + shimmer * 30f) * Math.PI / 180.0
                    val end = Offset(
                        center.x + cos(ang).toFloat() * rayLen,
                        center.y + sin(ang).toFloat() * rayLen
                    )
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(AntiqueGoldBright.copy(alpha = 0.16f), Color.Transparent),
                            start = center,
                            end = end
                        ),
                        start = center,
                        end = end,
                        strokeWidth = 10f
                    )
                }

                // Partículas doradas ascendentes
                for (i in 0 until 24) {
                    val t = (shimmer + i * 0.043f) % 1f
                    val spread = ((i % 9) - 4) * (size.width * 0.09f)
                    val wobble = sin((t * 6.28 + i).toDouble()).toFloat() * 18f
                    val px = center.x + spread + wobble
                    val py = size.height * (0.92f - t * 0.88f)
                    val alpha = (1f - kotlin.math.abs(t - 0.5f) * 2f).coerceIn(0f, 1f) * 0.82f
                    drawCircle(
                        color = if (i % 3 == 0) AntiqueGoldBright.copy(alpha = alpha)
                        else if (i % 3 == 1) winnerChar.glow.copy(alpha = alpha * 0.85f)
                        else Color(0xFFFFF4C8).copy(alpha = alpha),
                        radius = (2.8f + (i % 4) * 1.4f),
                        center = Offset(px, py)
                    )
                }
            }
        }

        when (phase) {
            0 -> VictoryPhaseLastCard(
                winnerName = winner?.name ?: "Campeón",
                winnerCharName = winnerChar.defaultName,
                winnerGlow = winnerChar.glow,
                cards = lastCards,
                finishReason = game.finishReason,
                onSkip = { phase = 2 }
            )
            1 -> VictoryPhaseCrownedPortrait(
                winnerName = winner?.name ?: "Campeón",
                character = winnerChar,
                crownProgress = crownDrop.value,
                finishReason = game.finishReason,
                onSkip = { phase = 2 }
            )
            else -> VictoryPhaseResultsAndRecord(
                game = game,
                winnerName = winner?.name ?: "Fin de partida",
                winnerChar = winnerChar,
                crownProgress = crownDrop.value,
                lastCards = lastCards,
                awards = awards,
                inventoryNote = inventoryNote,
                primaryActionLabel = primaryActionLabel,
                secondaryActionLabel = secondaryActionLabel,
                onPrimaryAction = onPrimaryAction,
                onSecondaryAction = onSecondaryAction,
                onShowHistory = onShowHistory
            )
        }
    }
}

@Composable
private fun VictoryPhaseLastCard(
    winnerName: String,
    winnerCharName: String,
    winnerGlow: Color,
    cards: List<ArcanaCard>,
    finishReason: String,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("victory_phase_last_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = ObsidianElevated.copy(alpha = 0.90f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, AntiqueGoldBright)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                Text(
                    text = if (cards.size > 1) "ÚLTIMA JUGADA" else "ÚLTIMA CARTA",
                    style = MaterialTheme.typography.titleSmall,
                    color = AntiqueGoldBright,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = winnerName,
            style = MaterialTheme.typography.headlineLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = winnerCharName,
            color = winnerGlow,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(24.dp))
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(initialScale = 0.72f)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (cards.size > 2) (-18).dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cards.forEachIndexed { idx, card ->
                    ArcanaCardView(
                        card = card,
                        width = if (cards.size == 1) 144.dp else 112.dp,
                        height = if (cards.size == 1) 216.dp else 168.dp,
                        selected = true,
                        playable = true,
                        modifier = Modifier
                            .shadow(18.dp, RoundedCornerShape(14.dp), ambientColor = AntiqueGoldBright, spotColor = AntiqueGoldBright)
                            .graphicsLayer {
                                val mid = (cards.size - 1) / 2f
                                rotationZ = (idx - mid) * 7f
                            }
                    )
                }
            }
        }
        if (cards.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = cards.joinToString(" · ") { it.displayTitle() },
                color = ParchmentText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
        if (finishReason.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = finishReason,
                color = MutedAsh,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        TextButton(onClick = onSkip, modifier = Modifier.height(48.dp)) {
            Text("VER RESULTADOS", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VictoryPhaseCrownedPortrait(
    winnerName: String,
    character: com.example.arcana.data.ArcanaCharacter,
    crownProgress: Float,
    finishReason: String,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("victory_phase_crown"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "¡VICTORIA!",
            style = MaterialTheme.typography.displaySmall,
            color = AntiqueGoldBright,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.size(width = 210.dp, height = 240.dp)) {
            // Retrato iluminado del personaje ganador
            CharacterPortraitBox(
                character = character,
                selected = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = 172.dp, height = 190.dp)
                    .shadow(22.dp, RoundedCornerShape(18.dp), ambientColor = AntiqueGoldBright, spotColor = AntiqueGoldBright)
            )
            // Corona dorada animada descendiendo sobre la cabeza del retrato
            GoldenCrownGraphic(
                progress = crownProgress,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(width = 104.dp, height = 64.dp)
                    .graphicsLayer {
                        translationY = (-56f) * (1f - crownProgress) + 6f
                        scaleX = 0.72f + 0.28f * crownProgress
                        scaleY = 0.72f + 0.28f * crownProgress
                        alpha = crownProgress.coerceIn(0f, 1f)
                    }
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = winnerName,
            style = MaterialTheme.typography.headlineLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = character.defaultName,
            color = character.glow,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        if (finishReason.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = finishReason,
                color = ParchmentText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(22.dp))
        TextButton(onClick = onSkip, modifier = Modifier.height(48.dp)) {
            Text("VER RESULTADOS", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VictoryPhaseResultsAndRecord(
    game: EnCasaGameState,
    winnerName: String,
    winnerChar: com.example.arcana.data.ArcanaCharacter,
    crownProgress: Float,
    lastCards: List<ArcanaCard>,
    awards: List<MatchAward>,
    inventoryNote: String?,
    primaryActionLabel: String,
    secondaryActionLabel: String?,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)?,
    onShowHistory: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag("victory_phase_results"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabecera compacta del campeón con retrato y corona
            Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.size(width = 132.dp, height = 144.dp)) {
                CharacterPortraitBox(
                    character = winnerChar,
                    selected = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 104.dp, height = 112.dp)
                        .shadow(14.dp, RoundedCornerShape(14.dp), ambientColor = AntiqueGoldBright, spotColor = AntiqueGoldBright)
                )
                GoldenCrownGraphic(
                    progress = crownProgress.coerceAtLeast(1f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 66.dp, height = 42.dp)
                        .graphicsLayer { translationY = 4f }
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "¡VICTORIA!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AntiqueGoldBright,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = winnerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = winnerChar.defaultName,
                    color = winnerChar.glow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (game.finishReason.isNotBlank()) {
                    Text(
                        text = game.finishReason,
                        color = ParchmentText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (lastCards.isNotEmpty()) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                            lastCards.take(4).forEach { card ->
                                ArcanaCardView(
                                    card = card,
                                    width = 46.dp,
                                    height = 68.dp,
                                    selected = true,
                                    playable = true
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ÚLTIMA CARTA GANADORA",
                                color = AntiqueGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = lastCards.joinToString(" · ") { it.displayTitle() },
                                color = ParchmentText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Puntuaciones / estado final de participantes
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (game.finalScores.isNotEmpty()) "PUNTUACIÓN FINAL (MENOR SUMA GANA)" else "CLASIFICACIÓN FINAL",
                        style = MaterialTheme.typography.labelLarge,
                        color = AntiqueGold
                    )
                    if (game.finalScores.isNotEmpty()) {
                        game.finalScores.forEach { score ->
                            val pIdx = game.players.indexOfFirst { it.id == score.playerId }.coerceAtLeast(0)
                            val p = game.players.getOrNull(pIdx)
                            val ch = ArcanaCharacters.resolve(p?.characterId, pIdx)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CharacterPortraitBox(character = ch, selected = score.isWinner, modifier = Modifier.size(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = if (score.isWinner) "♛ ${score.playerName}" else score.playerName,
                                        color = if (score.isWinner) AntiqueGoldBright else ParchmentText,
                                        fontWeight = if (score.isWinner) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(ch.defaultName, color = ch.glow.copy(alpha = 0.85f), fontSize = 10.sp)
                                }
                                Text(
                                    text = "${score.numericSum} pts · ${score.totalCards} c.",
                                    color = if (score.isWinner) ArcaneShield else MutedAsh,
                                    fontSize = 12.sp,
                                    fontWeight = if (score.isWinner) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    } else {
                        game.players.sortedBy { it.hand.size.takeIf { c -> c > 0 } ?: it.toolCardCount }.forEach { p ->
                            val pIdx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                            val ch = ArcanaCharacters.resolve(p.characterId, pIdx)
                            val isWin = p.id == game.winnerId
                            val count = if (p.hand.isNotEmpty()) p.hand.size else p.toolCardCount
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CharacterPortraitBox(character = ch, selected = isWin, modifier = Modifier.size(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = if (isWin) "♛ ${p.name}" else p.name,
                                        color = if (isWin) AntiqueGoldBright else ParchmentText,
                                        fontWeight = if (isWin) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(ch.defaultName, color = ch.glow.copy(alpha = 0.85f), fontSize = 10.sp)
                                }
                                Text(
                                    text = if (isWin) "0 cartas" else "$count cartas",
                                    color = if (isWin) ArcaneShield else MutedAsh,
                                    fontSize = 12.sp,
                                    fontWeight = if (isWin) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    if (!inventoryNote.isNullOrBlank()) {
                        HorizontalDivider(color = ObsidianCardBorder)
                        Text(inventoryNote, color = MutedAsh, fontSize = 11.sp)
                    }
                }
            }

            // REGISTRO DE LA PARTIDA (exactamente 1 premio único real por participante)
            if (awards.isNotEmpty()) {
                MatchRecordSection(awards = awards)
            }

            // Botones finales
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (onShowHistory != null) {
                    OutlinedButton(
                        onClick = onShowHistory,
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("victory_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("HISTORIAL", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Button(
                        onClick = onSecondaryAction,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = ParchmentText),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("victory_secondary_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(secondaryActionLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            Button(
                onClick = onPrimaryAction,
                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("victory_primary_button")
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(primaryActionLabel, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun MatchRecordSection(
    awards: List<MatchAward>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianElevated.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth().testTag("match_record_section")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.MilitaryTech, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = "REGISTRO DE LA PARTIDA",
                        style = MaterialTheme.typography.titleSmall,
                        color = AntiqueGoldBright,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Un reconocimiento único basado en el desempeño real",
                        color = MutedAsh,
                        fontSize = 10.5.sp
                    )
                }
            }
            awards.forEach { award ->
                val ch = ArcanaCharacters.resolve(award.characterId, award.seatIndex)
                Surface(
                    color = if (award.isWinner) Color(0xFF221A10) else ObsidianSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (award.isWinner) 1.4.dp else 1.dp,
                        color = if (award.isWinner) AntiqueGoldBright.copy(alpha = 0.8f) else ObsidianCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("match_award_${award.playerId}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            CharacterPortraitBox(
                                character = ch,
                                selected = award.isWinner,
                                modifier = Modifier.size(46.dp)
                            )
                            if (award.isWinner) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(AntiqueGoldBright)
                                        .border(1.dp, ObsidianNight, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = "Ganador",
                                        tint = ObsidianNight,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = award.playerName,
                                    color = if (award.isWinner) AntiqueGoldBright else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = award.statLabel,
                                    color = if (award.isWinner) AntiqueGoldBright else ArcaneShield,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = award.title,
                                color = ch.glow,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = award.description,
                                color = MutedAsh,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoldenCrownGraphic(
    progress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val glowAlpha = (0.35f + 0.35f * progress).coerceIn(0f, 0.8f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AntiqueGoldBright.copy(alpha = glowAlpha), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.52f),
                radius = w * 0.62f
            ),
            center = Offset(w * 0.5f, h * 0.52f),
            radius = w * 0.62f
        )

        val crown = Path().apply {
            moveTo(w * 0.14f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.31f, h * 0.56f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.69f, h * 0.56f)
            lineTo(w * 0.92f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.80f)
            close()
        }
        drawPath(
            path = crown,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFF3B8), AntiqueGoldBright, Color(0xFFBA8420))
            )
        )
        drawPath(
            path = crown,
            color = Color(0xFFFFFCE0),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Base band
        drawLine(
            color = Color(0xFF8C5D10),
            start = Offset(w * 0.15f, h * 0.72f),
            end = Offset(w * 0.85f, h * 0.72f),
            strokeWidth = h * 0.10f,
            cap = StrokeCap.Round
        )
        // Crown jewels
        drawCircle(color = ArcaneCrimson, radius = w * 0.048f, center = Offset(w * 0.50f, h * 0.70f))
        drawCircle(color = Color(0xFF4BE2FF), radius = w * 0.032f, center = Offset(w * 0.30f, h * 0.70f))
        drawCircle(color = Color(0xFF4BE2FF), radius = w * 0.032f, center = Offset(w * 0.70f, h * 0.70f))
        // Tip pearls
        drawCircle(color = Color(0xFFFFF8DC), radius = w * 0.040f, center = Offset(w * 0.50f, h * 0.13f))
        drawCircle(color = Color(0xFFFFF8DC), radius = w * 0.030f, center = Offset(w * 0.08f, h * 0.29f))
        drawCircle(color = Color(0xFFFFF8DC), radius = w * 0.030f, center = Offset(w * 0.92f, h * 0.29f))
    }
}
