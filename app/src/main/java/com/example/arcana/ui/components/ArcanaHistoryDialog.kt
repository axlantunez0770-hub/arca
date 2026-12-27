package com.example.arcana.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.data.HistoryEntry
import com.example.arcana.data.HistoryEventKind
import com.example.arcana.engine.ArcanaHistoryFormatter
import com.example.arcana.engine.HistoryFilter
import com.example.ui.theme.*

private fun historyStyle(kind: HistoryEventKind): Pair<ImageVector, Color> = when (kind) {
    HistoryEventKind.CARD_PLAYED -> Icons.Rounded.Style to AntiqueGoldBright
    HistoryEventKind.SKILL_ACTIVATED -> Icons.Rounded.AutoAwesome to Color(0xFF7CE8FF)
    HistoryEventKind.PENALTY -> Icons.Rounded.LocalFireDepartment to ArcaneCrimson
    HistoryEventKind.SWAP -> Icons.Rounded.SwapHoriz to Color(0xFFE07CFF)
    HistoryEventKind.DIRECTION_CHANGE -> Icons.Rounded.Sync to ArcaneAmber
    HistoryEventKind.FROZEN -> Icons.Rounded.AcUnit to Color(0xFF8BE9FF)
    HistoryEventKind.UNFROZEN -> Icons.Rounded.WbSunny to Color(0xFFFFD166)
    HistoryEventKind.TURN_SKIPPED -> Icons.Rounded.Block to Color(0xFFFF7A90)
    HistoryEventKind.EFFECT_ENDED -> Icons.Rounded.HourglassBottom to MutedAsh
    HistoryEventKind.VICTORY -> Icons.Rounded.EmojiEvents to AntiqueGoldBright
    HistoryEventKind.DRAW -> Icons.Rounded.AddCard to Color(0xFF9AC8FF)
    HistoryEventKind.SYSTEM -> Icons.Rounded.Info to ParchmentText.copy(alpha = 0.72f)
}

/**
 * Historial cronológico rediseñado:
 * - Filtros por categoría (Todo, Habilidades, Castigos, Estados, Cartas).
 * - Orden configurable (Más recientes / Desde el inicio).
 * - Iconos y colores coherentes, Actor → Afectado(s), resultado y consecuencia.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArcanaHistoryDialog(
    history: List<HistoryEntry>,
    onDeleteEntry: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var newestFirst by remember { mutableStateOf(true) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val items = remember(history, selectedFilter, newestFirst) {
        ArcanaHistoryFormatter.format(history, selectedFilter, newestFirst)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFA140D1B),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.6.dp, AntiqueGold.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .widthIn(max = 580.dp)
                .testTag("history_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HISTORIAL DE PARTIDA",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = "${items.size} acontecimiento(s)" + if (onDeleteEntry != null) " · Mantén pulsado para borrar" else "",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(
                        onClick = { newestFirst = !newestFirst },
                        modifier = Modifier.testTag("history_sort_toggle")
                    ) {
                        Icon(
                            imageVector = if (newestFirst) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                            contentDescription = if (newestFirst) "Ver desde el inicio" else "Ver más recientes primero",
                            tint = AntiqueGold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("history_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = ParchmentText)
                    }
                }

                // Category filter chips (48.dp touch target)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistoryFilter.entries.forEach { f ->
                        val active = selectedFilter == f
                        Surface(
                            color = if (active) AntiqueGold.copy(alpha = 0.24f) else ObsidianElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) AntiqueGoldBright else ObsidianCardBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = f }
                                .testTag("history_filter_${f.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = f.label,
                                    color = if (active) AntiqueGoldBright else MutedAsh,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (history.isEmpty()) "No hay acontecimientos aún." else "Sin eventos en esta categoría.",
                            color = MutedAsh,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            val (icon, accent) = historyStyle(item.kind)
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            if (onDeleteEntry != null) pendingDeleteId = item.id
                                        }
                                    )
                                    .testTag("history_entry_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Distinct category icon circle + turn number
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.16f))
                                                .border(1.2.dp, accent.copy(alpha = 0.72f), CircleShape)
                                        ) {
                                            Icon(icon, contentDescription = item.kind.label, tint = accent, modifier = Modifier.size(17.dp))
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "T${item.turnNumber}",
                                            color = MutedAsh,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = buildString {
                                                    append(item.actorName)
                                                    if (item.targetText.isNotBlank() &&
                                                        !item.targetText.equals(item.actorName, ignoreCase = true)
                                                    ) {
                                                        append(" → ${item.targetText}")
                                                    }
                                                },
                                                color = accent,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (item.repeatCount > 1) {
                                                Surface(
                                                    color = accent.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "×${item.repeatCount}",
                                                        color = accent,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = item.actionSummary,
                                            color = ParchmentText,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                        if (item.resultText.isNotBlank() || item.consequenceText.isNotBlank()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (item.resultText.isNotBlank()) {
                                                    Surface(
                                                        color = accent.copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = item.resultText,
                                                            color = accent,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (item.consequenceText.isNotBlank()) {
                                                    Text(
                                                        text = item.consequenceText,
                                                        color = MutedAsh,
                                                        fontSize = 10.sp,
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
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = ObsidianNight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("CERRAR", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    if (pendingDeleteId != null && onDeleteEntry != null) {
        ArcanaConfirmDeleteDialog(
            onConfirm = {
                onDeleteEntry(pendingDeleteId!!)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}
