package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.*
import com.example.ui.theme.*
import kotlin.math.*

private data class MezclaSprite(
    val id: Int,
    val fromPlayerIdx: Int,
    val toPlayerIdx: Int,
    val staggerFrac: Float,
    val arcSign: Float,
    val shuffleSeed: Float,
    val shuffleAngleBase: Float,
    val shuffleRadius: Float
)

/**
 * Animación completa y coordinada de «Mezcla Imperfecta»:
 * - Fase GATHER: TODOS los jugadores (incluidos bots) lanzan sus cartas desbloqueadas
 *   simultáneamente boca abajo desde sus asientos reales hacia el centro.
 * - Fase SHUFFLE: Pila central convincente con superposiciones, giros, abanicos rápidos
 *   y partículas mágicas discretas (siempre boca abajo, movimiento pseudo-aleatorio real).
 * - Fase REDISTRIBUTE: Redistribución fluida boca abajo desde el centro hacia cada asiento
 *   respetando exactamente las cantidades decididas por el motor.
 */
@Composable
fun MezclaImperfectaTableOverlay(
    anim: MezclaImperfectaAnimState,
    players: List<Player>,
    seatCoords: List<Offset>,
    tableCenter: Offset,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cardW = 34.dp
    val cardH = 50.dp
    val cardWPx = with(density) { cardW.toPx() }
    val cardHPx = with(density) { cardH.toPx() }

    val progress = remember(anim.id) { Animatable(0f) }
    val totalMs = anim.totalDurationMs.toInt().coerceIn(900, 3800)
    LaunchedEffect(anim.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalMs, easing = LinearEasing)
        )
    }

    val gatherEnd = (anim.gatherDurationMs.toFloat() / totalMs.toFloat()).coerceIn(0.18f, 0.40f)
    val shuffleEnd = ((anim.gatherDurationMs + anim.shuffleDurationMs).toFloat() / totalMs.toFloat()).coerceIn(gatherEnd + 0.2f, 0.80f)

    // Precompute bounded sprite list (capped for silky 60fps even with 8 players & 80+ cards!)
    val sprites = remember(anim.id, players.size) {
        val playerIds = players.map { it.id }
        val maxPerPlayer = if (players.size >= 6) 4 else 5
        val sources = mutableListOf<Int>()
        val targets = mutableListOf<Int>()
        playerIds.forEachIndexed { idx, pid ->
            val preCount = (anim.preUnlockedCounts[pid] ?: 0).coerceIn(0, maxPerPlayer)
            val postCount = (anim.postUnlockedCounts[pid] ?: 0).coerceIn(0, maxPerPlayer)
            repeat(preCount) { sources += idx }
            repeat(postCount) { targets += idx }
        }
        val count = maxOf(sources.size, targets.size).coerceIn(if (anim.totalUnlockedCards > 0) 4 else 0, 32)
        val rng = kotlin.random.Random(anim.id xor 0x5A3D9L)
        val shuffledTargets = targets.shuffled(rng)
        val shuffledSources = sources.shuffled(rng)
        List(count) { i ->
            val fromIdx = if (sources.isNotEmpty()) shuffledSources[i % shuffledSources.size] else i % maxOf(1, players.size)
            val toIdx = if (targets.isNotEmpty()) shuffledTargets[i % shuffledTargets.size] else i % maxOf(1, players.size)
            MezclaSprite(
                id = i,
                fromPlayerIdx = fromIdx,
                toPlayerIdx = toIdx,
                // Very tight stagger so ALL players clearly launch together simultaneously
                staggerFrac = (rng.nextFloat() * 0.16f),
                arcSign = if (i % 2 == 0) 1f else -1f,
                shuffleSeed = rng.nextFloat() * 100f,
                shuffleAngleBase = (rng.nextFloat() - 0.5f) * 340f,
                shuffleRadius = 0.35f + rng.nextFloat() * 0.95f
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val center = if (tableCenter.x > 1f && tableCenter.y > 1f) tableCenter else Offset(w * 0.5f, h * 0.45f)
        val fallbackSeat = remember(w, h, players.size) {
            List(players.size.coerceAtLeast(1)) { idx ->
                val angle = -PI / 2.0 + (idx.toDouble() / players.size.coerceAtLeast(1)) * 2.0 * PI
                Offset(center.x + (cos(angle) * w * 0.34f).toFloat(), center.y + (sin(angle) * h * 0.30f).toFloat())
            }
        }

        val p = progress.value
        val phaseLabel = when {
            p < gatherEnd -> "REUNIENDO TODAS LAS MANOS..."
            p < shuffleEnd -> "MEZCLANDO CARTAS BOCA ABAJO..."
            else -> "REDISTRIBUYENDO AL AZAR..."
        }

        // Background magic aura & discreet particles around the central shuffle stack
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
            val fadeOut = ((1f - p) / 0.12f).coerceIn(0f, 1f)
            val alpha = fadeIn * fadeOut
            drawRect(Color(0x6405030A).copy(alpha = 0.46f * alpha))

            val gatherT = (p / gatherEnd).coerceIn(0f, 1f)
            val isShuffling = p in gatherEnd..shuffleEnd
            val shuffleT = if (isShuffling) ((p - gatherEnd) / (shuffleEnd - gatherEnd)).coerceIn(0f, 1f) else 0f

            // Subtle gathering ring at table center
            val ringR = if (isShuffling) {
                72f + sin(shuffleT * PI * 6f).toFloat() * 10f
            } else {
                92f - gatherT * 18f
            }
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = (0.30f + (if (isShuffling) 0.25f else 0f)) * alpha),
                radius = ringR,
                center = center,
                style = Stroke(width = 2.6f)
            )
            drawCircle(
                color = ArcaneViolet.copy(alpha = 0.24f * alpha),
                radius = ringR * 0.80f,
                center = center
            )

            // Simultaneous launch pulse rings at every player seat during GATHER
            if (p < gatherEnd * 1.15f) {
                val seatPulse = (p / (gatherEnd * 1.15f)).coerceIn(0f, 1f)
                players.indices.forEach { idx ->
                    val seat = seatCoords.getOrNull(idx) ?: fallbackSeat.getOrNull(idx) ?: center
                    drawCircle(
                        color = AntiqueGoldBright.copy(alpha = (1f - seatPulse) * 0.48f),
                        radius = 16f + seatPulse * 34f,
                        center = seat,
                        style = Stroke(width = 2.4f)
                    )
                }
            }

            // Controlled magical dust sparks orbiting unpredictably during central shuffle
            if (!reducedMotion && isShuffling) {
                for (i in 0 until 12) {
                    val ang = shuffleT * 9.5 + i * 0.55 + sin(shuffleT * 12f + i) * 0.45
                    val sr = 42f + (i % 4) * 18f + cos(shuffleT * 14f + i * 1.3f).toFloat() * 12f
                    val sp = Offset(center.x + (cos(ang) * sr).toFloat(), center.y + (sin(ang) * sr).toFloat())
                    val col = if (i % 2 == 0) AntiqueGoldBright else Color(0xFFB39DDB)
                    drawCircle(
                        color = col.copy(alpha = 0.55f * sin(shuffleT * PI).toFloat().coerceAtLeast(0.1f)),
                        radius = 2.5f + (i % 3) * 1.5f,
                        center = sp
                    )
                }
            }
        }

        // All card sprites remain STRICTLY FACE-DOWN across gather -> shuffle -> redistribute!
        sprites.forEach { sp ->
            val fromPos = seatCoords.getOrNull(sp.fromPlayerIdx) ?: fallbackSeat.getOrNull(sp.fromPlayerIdx) ?: center
            val toPos = seatCoords.getOrNull(sp.toPlayerIdx) ?: fallbackSeat.getOrNull(sp.toPlayerIdx) ?: center

            val pos: Offset
            val rotZ: Float
            val scale: Float
            val spriteAlpha: Float

            when {
                // Phase 1: Simultaneous coordinated flight from every seat into table center
                p < gatherEnd -> {
                    val raw = (p / gatherEnd).coerceIn(0f, 1f)
                    val local = ((raw - sp.staggerFrac) / (1f - sp.staggerFrac)).coerceIn(0f, 1f)
                    val eased = 1f - (1f - local).pow(3)
                    val ctrl = Offset(
                        x = (fromPos.x + center.x) * 0.5f + sp.arcSign * 36f,
                        y = minOf(fromPos.y, center.y) - 42f
                    )
                    val inv = 1f - eased
                    pos = Offset(
                        x = inv * inv * fromPos.x + 2f * inv * eased * ctrl.x + eased * eased * center.x,
                        y = inv * inv * fromPos.y + 2f * inv * eased * ctrl.y + eased * eased * center.y
                    )
                    rotZ = sp.arcSign * eased * 18f + (sp.shuffleSeed % 14f - 7f)
                    scale = 0.90f + 0.14f * sin(local * PI).toFloat()
                    spriteAlpha = (local / 0.10f).coerceIn(0.15f, 1f)
                }
                // Phase 2: Convincing non-circular overlapping central shuffle (riffle + chaotic cross-cuts)
                p < shuffleEnd -> {
                    val u = ((p - gatherEnd) / (shuffleEnd - gatherEnd)).coerceIn(0f, 1f)
                    val envelope = sin(u * PI).toFloat().coerceIn(0.18f, 1f)
                    if (reducedMotion) {
                        val jitter = sin(u * PI * 4f + sp.shuffleSeed).toFloat() * 14f
                        pos = Offset(center.x + jitter, center.y + cos(u * PI * 3f + sp.shuffleSeed).toFloat() * 8f)
                        rotZ = sin(u * PI * 3f + sp.shuffleSeed).toFloat() * 16f
                    } else {
                        // Two opposing riffle bursts interleaved with erratic darting cross-over passes
                        val burstX = sin(u * 15.0 + sp.shuffleSeed).toFloat() *
                            cos(u * 6.5 + sp.shuffleSeed * 0.4).toFloat() *
                            (cardWPx * 1.95f * sp.shuffleRadius) * envelope
                        val burstY = cos(u * 12.5 + sp.shuffleSeed * 1.3).toFloat() *
                            sin(u * 7.2 + sp.shuffleSeed * 0.7).toFloat() *
                            (cardHPx * 0.85f * sp.shuffleRadius) * envelope
                        pos = Offset(center.x + burstX, center.y + burstY)
                        rotZ = sin(u * 14.0 + sp.shuffleSeed).toFloat() * 54f * envelope +
                            (sp.shuffleAngleBase * 0.08f * (1f - u))
                    }
                    scale = 0.96f + sin(u * 18.0 + sp.shuffleSeed).toFloat() * 0.09f * envelope
                    spriteAlpha = 1f
                }
                // Phase 3: Coordinated random face-down redistribution from center to exact recipients
                else -> {
                    val raw = ((p - shuffleEnd) / (1f - shuffleEnd)).coerceIn(0f, 1f)
                    val local = ((raw - sp.staggerFrac * 0.75f) / (1f - sp.staggerFrac * 0.75f)).coerceIn(0f, 1f)
                    val eased = 1f - (1f - local).pow(3)
                    val ctrl = Offset(
                        x = (center.x + toPos.x) * 0.5f - sp.arcSign * 34f,
                        y = minOf(center.y, toPos.y) - 44f
                    )
                    val inv = 1f - eased
                    pos = Offset(
                        x = inv * inv * center.x + 2f * inv * eased * ctrl.x + eased * eased * toPos.x,
                        y = inv * inv * center.y + 2f * inv * eased * ctrl.y + eased * eased * toPos.y
                    )
                    rotZ = (1f - eased) * sp.arcSign * 22f
                    scale = 0.92f + 0.14f * sin(local * PI).toFloat()
                    spriteAlpha = ((1f - local) / 0.14f).coerceIn(0f, 1f)
                }
            }

            if (spriteAlpha > 0.02f) {
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (pos.x - cardWPx * 0.5f).roundToInt(),
                                (pos.y - cardHPx * 0.5f).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            rotationZ = rotZ
                            scaleX = scale
                            scaleY = scale
                            alpha = spriteAlpha
                            shadowElevation = 6f
                        }
                )
            }
        }

        // Concise top status badge
        Surface(
            color = Color(0xEC16101E),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, AntiqueGoldBright.copy(alpha = 0.85f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 58.dp)
                .widthIn(max = 360.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArcanaSkillEmblem(skillId = SkillId.MEZCLA_IMPERFECTA, size = 26.dp)
                Column {
                    Text(
                        text = "MEZCLA IMPERFECTA · ${anim.totalUnlockedCards} CARTAS",
                        color = AntiqueGoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = phaseLabel,
                        color = Color(0xFFE6DFEE),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Selector mejorado y compartido de jugadores para «Mezcla Imperfecta» (En Casa y Online):
 * - Muestra claramente cantidad actual (mezclables + encadenadas), quién recibirá menos (`base`)
 *   y quién recibirá una carta extra (`base + 1`).
 * - Mantiene las restricciones exactas del motor (`needFewer = n - rem`).
 * - Cumple objetivos táctiles mínimos de 48.dp y estética de fantasía oscura ARCANA.
 */
@Composable
fun MezclaImperfectaSelectorPanel(
    players: List<Player>,
    lockedCounts: Map<String, Int>,
    unlockedCountProvider: (Player) -> Int,
    activatorPlayerId: String,
    canInteract: Boolean,
    selectedFewerIds: Set<String>,
    onTogglePlayer: (String) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalUnlocked = players.sumOf { unlockedCountProvider(it) }
    val n = players.size.coerceAtLeast(1)
    val base = totalUnlocked / n
    val rem = totalUnlocked % n
    val needFewer = if (rem == 0) 0 else n - rem
    val totalLocked = lockedCounts.values.sum()
    val selectionComplete = selectedFewerIds.size == needFewer

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Summary strip with exact rule breakdown
        Surface(
            color = Color(0xFF1A1424),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (rem == 0) {
                            "$totalUnlocked cartas · $base c/u"
                        } else {
                            "Elige $needFewer con $base · resto ${base + 1}"
                        },
                        color = AntiqueGoldBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (totalLocked > 0) {
                        Text(
                            text = "$totalLocked fijas",
                            color = ParchmentText.copy(alpha = 0.78f),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
                Surface(
                    color = if (selectionComplete) Color(0xFF1F4730) else Color(0xFF332613),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selectionComplete) Color(0xFF53E38B) else AntiqueGold)
                ) {
                    Text(
                        text = "${selectedFewerIds.size}/$needFewer",
                        color = if (selectionComplete) Color(0xFF7CF7AC) else AntiqueGoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Scrollable player list with seat identity, card counts, and live post-shuffle preview
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            itemsIndexed(players, key = { _, p -> p.id }) { idx, p ->
                val isSelected = p.id in selectedFewerIds
                val isActivator = p.id == activatorPlayerId
                val locked = lockedCounts[p.id] ?: 0
                val unlocked = unlockedCountProvider(p)
                val theme = TavernSeatThemes.forRelativeSeat(idx)
                val canToggle = canInteract && (isSelected || selectedFewerIds.size < needFewer)
                val finalPreview = when {
                    rem == 0 -> base
                    isSelected -> base
                    selectionComplete -> base + 1
                    else -> base + 1
                }

                Surface(
                    color = when {
                        isSelected -> Color(0xFF3B2415)
                        else -> Color(0xFF15101D)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color = when {
                            isSelected -> AntiqueGoldBright
                            else -> theme.rim.copy(alpha = 0.48f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canToggle) { onTogglePlayer(p.id) }
                        .testTag("mezcla_player_${p.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(theme.rim.copy(alpha = 0.25f))
                                .border(1.5.dp, theme.rim, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = p.name.take(1).uppercase(),
                                color = ParchmentText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = p.name,
                                    color = ParchmentText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActivator) {
                                    Text(
                                        text = "ACTIVADOR",
                                        color = AntiqueGoldBright,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append("Actual: $unlocked mezclable(s)")
                                    if (locked > 0) append(" + $locked encad.")
                                    append("  →  ")
                                    append("Recibe $finalPreview")
                                    if (locked > 0) append(" (+$locked)")
                                },
                                color = ParchmentText.copy(alpha = 0.76f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = when {
                                isSelected -> Color(0xFF4D2E14)
                                rem == 0 -> Color(0xFF232030)
                                else -> Color(0xFF1D3329)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isSelected -> AntiqueGoldBright
                                    rem == 0 -> Color.White.copy(alpha = 0.25f)
                                    else -> Color(0xFF4AE08C).copy(alpha = 0.65f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isSelected -> Icons.Rounded.RemoveCircleOutline
                                        rem == 0 -> Icons.Rounded.Balance
                                        else -> Icons.Rounded.AddCircleOutline
                                    },
                                    contentDescription = if (isSelected) "Recibe menos" else "Recibe extra",
                                    tint = when {
                                        isSelected -> AntiqueGoldBright
                                        rem == 0 -> ParchmentText.copy(alpha = 0.8f)
                                        else -> Color(0xFF69F0AE)
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isSelected) "MENOS ($base)" else if (rem == 0) "$base" else "+1 (${base + 1})",
                                    color = if (isSelected) AntiqueGoldBright else Color(0xFFB9F6CA),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (canInteract) {
            Button(
                onClick = onConfirm,
                enabled = selectionComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("mezcla_confirm_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AntiqueGoldBright,
                    contentColor = Color(0xFF1A1205)
                )
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (selectionComplete) "Confirmar y mezclar cartas" else "Selecciona $needFewer jugador(es) (${selectedFewerIds.size}/$needFewer)",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else {
            Text(
                text = "Esperando a que el activador elija quién recibe menos cartas...",
                color = ParchmentText.copy(alpha = 0.72f),
                fontSize = 11.5.sp
            )
        }
    }
}
