package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.*
import com.example.ui.theme.*

private fun privacyBadgeColor(color: CardColor): Color = when (color) {
    CardColor.ROJO -> Color(0xFFD93F4A)
    CardColor.AZUL -> Color(0xFF2D7FD3)
    CardColor.VERDE -> Color(0xFF2BA86B)
    CardColor.AMARILLO -> Color(0xFFE6B436)
    CardColor.NEGRO -> Color(0xFF3A3046)
}

/**
 * Pantalla completa de privacidad local al compartir dispositivo.
 * REEMPLAZA completamente ArcanaTableView para garantizar que ninguna carta privada
 * del jugador anterior ni del siguiente exista en el árbol de UI durante la entrega.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalPrivacyVeilScreen(
    game: EnCasaGameState,
    activePlayer: Player,
    activeSeatIndex: Int,
    lastPublicEvent: String?,
    learningHint: String?,
    learningModeEnabled: Boolean,
    onRevealHand: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCharacter = ArcanaCharacters.resolve(activePlayer.characterId, activeSeatIndex)
    val topCard = game.topDiscard
    val dirLabel = if (game.direction == TurnDirection.CLOCKWISE) "Horaria ↻" else "Antihoraria ↺"
    val colorDot = privacyBadgeColor(game.activeColor)
    val lastBanner = lastPublicEvent?.takeIf { it.isNotBlank() }
        ?: game.lastEffectBanner?.takeIf { it.isNotBlank() }
        ?: game.history.lastOrNull { entry ->
            val cat = entry.category.uppercase()
            !cat.contains("SECRETO") && !cat.contains("PRIVADO")
        }?.message

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0610), Color(0xFF171022), Color(0xFF09050D))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("local_privacy_veil_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: privacy badge + public history + pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AntiqueGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Privacidad activa",
                            tint = AntiqueGoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "PRIVACIDAD LOCAL · T${game.turnNumber}",
                            color = AntiqueGoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("privacy_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Historial público",
                            tint = AntiqueGoldBright
                        )
                    }
                    IconButton(
                        onClick = onOpenPause,
                        modifier = Modifier.testTag("privacy_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pausar partida",
                            tint = AntiqueGoldBright
                        )
                    }
                }
            }

            // Main Identity Confirmation Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEE181122),
                border = BorderStroke(1.6.dp, AntiqueGoldBright.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AntiqueGoldBright.copy(alpha = 0.18f),
                        border = BorderStroke(1.2.dp, AntiqueGoldBright)
                    ) {
                        Text(
                            text = "ES TU TURNO · TOMA EL TELÉFONO",
                            color = AntiqueGoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    TavernMiniAvatar(
                        relSeatIndex = activeSeatIndex,
                        size = 86.dp,
                        highlighted = true,
                        characterId = activePlayer.characterId
                    )
                    Text(
                        text = activePlayer.name.uppercase(),
                        color = AntiqueGoldBright,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeCharacter.defaultName,
                        color = MutedAsh,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Entrega el teléfono a ${activePlayer.name}. Las demás personas pueden leer el resumen público mientras tanto.",
                        color = ParchmentText.copy(alpha = 0.90f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(2.dp))

                    Button(
                        onClick = onRevealHand,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = ObsidianNight
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("reveal_hand_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "SOY ${activePlayer.name.uppercase()} — MOSTRAR MIS CARTAS",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            letterSpacing = 0.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    Text(
                        text = "Las cartas privadas están ocultas hasta confirmar tu identidad.",
                        color = MutedAsh,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Public Match Summary Card (Zero private info!)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RESUMEN PÚBLICO",
                            color = AntiqueGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = dirLabel,
                            color = ArcaneShield,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Show who plays next in exact table direction (zero private info)
                    if (game.players.size > 1) {
                        val nextIdx = (activeSeatIndex + game.direction.step() + game.players.size) % game.players.size
                        val nextPlayer = game.players.getOrNull(nextIdx)
                        if (nextPlayer != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = null,
                                    tint = ArcaneShield,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Siguiente en turno: ${nextPlayer.name}",
                                    color = ParchmentText.copy(alpha = 0.92f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Last card + active color row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, colorDot.copy(alpha = 0.8f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(colorDot)
                                        .border(1.dp, ParchmentText.copy(alpha = 0.6f), CircleShape)
                                )
                                Column {
                                    Text("ÚLTIMA CARTA", color = MutedAsh, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = topCard?.displayTitle() ?: "Inicio de partida",
                                        color = ParchmentText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, ObsidianCardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("COLOR", color = MutedAsh, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = game.activeColor.label,
                                    color = if (game.activeColor == CardColor.NEGRO) ParchmentText else colorDot,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Public card counts per player (no private cards!)
                    Text(
                        text = "CARTAS POR PARTICIPANTE",
                        color = MutedAsh,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        game.players.forEach { p ->
                            val isActive = p.id == activePlayer.id
                            val lockedCount = game.lockedCards.count { it.ownerPlayerId == p.id }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isActive) AntiqueGold.copy(alpha = 0.22f) else ObsidianElevated,
                                border = BorderStroke(1.dp, if (isActive) AntiqueGoldBright else ObsidianCardBorder)
                            ) {
                                Text(
                                    text = buildString {
                                        append(p.name)
                                        append(": ")
                                        append(p.hand.size)
                                        if (lockedCount > 0) append(" 🔒$lockedCount")
                                    },
                                    color = if (isActive) AntiqueGoldBright else ParchmentText.copy(alpha = 0.9f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Active effects / pending penalties summary
                    if (game.activeEffects.isNotEmpty() || game.lockedCards.isNotEmpty()) {
                        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.7f))
                        Text(
                            text = "EFECTOS ACTIVOS",
                            color = MutedAsh,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            game.activeEffects.forEach { eff ->
                                val target = game.players.find { it.id == eff.targetPlayerId }?.name
                                Text(
                                    text = buildString {
                                        append("• ")
                                        append(eff.type.label)
                                        if (target != null) append(" → $target")
                                        if (eff.colorParam != null) append(" (${eff.colorParam.label})")
                                        if (eff.remainingTurns != null) append(" · ${eff.remainingTurns}T")
                                    },
                                    color = ArcaneAmber,
                                    fontSize = 11.5.sp
                                )
                            }
                            if (game.lockedCards.isNotEmpty()) {
                                Text(
                                    text = "• ${game.lockedCards.size} carta(s) bloqueada(s) en mesa",
                                    color = ArcaneCrimson,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    // Last public event
                    if (!lastBanner.isNullOrBlank()) {
                        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.7f))
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(16.dp).padding(top = 1.dp)
                            )
                            Text(
                                text = lastBanner,
                                color = ParchmentText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    // Discreet button to open full chronological public history
                    OutlinedButton(
                        onClick = onOpenHistory,
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("privacy_open_full_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "VER HISTORIAL PÚBLICO",
                            color = AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

        }
    }
}

/**
 * Barra discreta de continuación manual cuando el usuario desactiva la continuación automática
 * tras acontecimientos importantes.
 */
@Composable
fun ManualContinueBar(
    visible: Boolean,
    reason: String?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xF51A1224),
            border = BorderStroke(1.5.dp, AntiqueGoldBright),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("manual_continue_bar")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PAUSA DE LECTURA",
                        color = AntiqueGoldBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = reason?.takeIf { it.isNotBlank() } ?: "Revisa el acontecimiento antes de continuar.",
                        color = ParchmentText,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = ObsidianNight
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("manual_continue_button")
                ) {
                    Text("CONTINUAR", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }
    }
}
