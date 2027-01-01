package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.DeckFactory
import com.example.arcana.data.EnCasaGameState
import com.example.arcana.data.Player
import com.example.arcana.engine.ArcanaGameEngine
import com.example.ui.theme.*

/**
 * Interfaz de Maldición del Mendigo en dos pasos:
 * 1) Selector compacto de donante (solo jugadores con >1 carta desbloqueada, más opción de robar del mazo si corresponde).
 * 2) Mano centrada boca abajo y al revés del jugador elegido, deslizable horizontalmente para elegir varias cartas
 *    sin revelar nunca sus caras y garantizando que el donante conserve al menos 1 carta.
 */
@Composable
fun BeggarStealOverlay(
    game: EnCasaGameState,
    beggarPlayer: Player,
    onStealCards: (donorId: String, cardIds: List<String>) -> Unit,
    onDrawFromDeck: () -> Unit,
    onDismiss: () -> Unit
) {
    val donors = remember(game.players, game.lockedCards, beggarPlayer.id) {
        ArcanaGameEngine.beggarEligibleDonors(game, beggarPlayer.id)
    }
    val canDrawFromDeck = remember(game.players, game.lockedCards, game.drawsThisTurn, beggarPlayer.id) {
        ArcanaGameEngine.canBeggarDrawFromDeck(game, beggarPlayer.id)
    }
    val remainingTurn = (DeckFactory.MAX_NORMAL_DRAW - game.drawsThisTurn).coerceAtLeast(0)
    var selectedDonorId by remember(game.turnNumber, beggarPlayer.id) { mutableStateOf<String?>(null) }
    val selectedDonor = donors.find { it.id == selectedDonorId }
    var selectedCardIds by remember(selectedDonorId, game.turnNumber) { mutableStateOf<List<String>>(emptyList()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBC08050D))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(enabled = selectedDonor == null, onClick = onDismiss)
            .testTag("beggar_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = selectedDonor,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "beggar_step_anim"
        ) { donor ->
            if (donor == null) {
                BeggarDonorPickerCard(
                    game = game,
                    donors = donors,
                    canDrawFromDeck = canDrawFromDeck,
                    remainingTurn = remainingTurn,
                    onSelectDonor = { selectedDonorId = it.id },
                    onDrawFromDeck = onDrawFromDeck,
                    onDismiss = onDismiss
                )
            } else {
                val maxAllowed = ArcanaGameEngine.maxBeggarStealFromDonor(game, donor)
                val seatIdx = game.players.indexOfFirst { it.id == donor.id }.coerceAtLeast(0)
                val n = game.players.size.coerceAtLeast(1)
                BeggarDonorHandHud(
                    game = game,
                    donor = donor,
                    donorRelSeat = seatIdx % n,
                    maxAllowed = maxAllowed,
                    remainingTurn = remainingTurn,
                    selectedCardIds = selectedCardIds,
                    onToggleCard = { cardId ->
                        selectedCardIds = when {
                            cardId in selectedCardIds -> selectedCardIds - cardId
                            selectedCardIds.size < maxAllowed -> selectedCardIds + cardId
                            else -> selectedCardIds
                        }
                    },
                    onBack = {
                        selectedCardIds = emptyList()
                        selectedDonorId = null
                    },
                    onConfirmSteal = {
                        if (selectedCardIds.isNotEmpty()) {
                            onStealCards(donor.id, selectedCardIds)
                        }
                    },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun BeggarDonorPickerCard(
    game: EnCasaGameState,
    donors: List<Player>,
    canDrawFromDeck: Boolean,
    remainingTurn: Int,
    onSelectDonor: (Player) -> Unit,
    onDrawFromDeck: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = ObsidianElevated.copy(alpha = 0.97f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.8.dp, ArcaneAmber.copy(alpha = 0.85f)),
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .shadow(20.dp, RoundedCornerShape(22.dp), ambientColor = ArcaneAmber, spotColor = ObsidianNight)
            .clickable(enabled = false, onClick = {})
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Maldición del Mendigo",
                        color = ArcaneAmber,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (remainingTurn > 0) {
                            "Elige a quién robar · cada rival conserva al menos 1 carta"
                        } else {
                            "Ya completaste tus 4 robos de este turno."
                        },
                        color = MutedAsh,
                        fontSize = 11.5.sp
                    )
                }
                Surface(
                    color = Color(0xFF2B1C0B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArcaneAmber)
                ) {
                    Text(
                        text = "${game.drawsThisTurn}/4",
                        color = ArcaneAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (remainingTurn > 0 && canDrawFromDeck) {
                Button(
                    onClick = onDrawFromDeck,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("beggar_draw_deck_button")
                ) {
                    Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ROBAR DEL MAZO (${game.drawsThisTurn}/4)", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (remainingTurn > 0 && donors.isNotEmpty()) {
                val n = game.players.size.coerceAtLeast(1)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(donors, key = { it.id }) { donor ->
                        val seatIdx = game.players.indexOfFirst { it.id == donor.id }.coerceAtLeast(0)
                        val maxTake = ArcanaGameEngine.maxBeggarStealFromDonor(game, donor)
                        Surface(
                            onClick = { onSelectDonor(donor) },
                            color = Color(0xFF1A1222),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("beggar_donor_${donor.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TavernMiniAvatar(
                                    relSeatIndex = seatIdx % n,
                                    size = 38.dp,
                                    highlighted = false,
                                    characterId = donor.characterId
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = donor.name,
                                        color = ParchmentText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${donor.hand.size} cartas · puedes robar hasta $maxTake",
                                        color = MutedAsh,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Surface(
                                    color = ArcaneAmber.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ArcaneAmber.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = "VER",
                                        color = ArcaneAmber,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (remainingTurn > 0 && !canDrawFromDeck) {
                Text(
                    text = "No hay rivales con más de 1 carta desbloqueada.",
                    color = ArcaneCrimson,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("beggar_close_button")
            ) {
                Text("SALIR", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BeggarDonorHandHud(
    game: EnCasaGameState,
    donor: Player,
    donorRelSeat: Int,
    maxAllowed: Int,
    remainingTurn: Int,
    selectedCardIds: List<String>,
    onToggleCard: (String) -> Unit,
    onBack: () -> Unit,
    onConfirmSteal: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clickable(enabled = false, onClick = {}),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header pill with donor's real skin & name
        Surface(
            color = ObsidianElevated.copy(alpha = 0.94f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.4.dp, ArcaneAmber.copy(alpha = 0.85f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TavernMiniAvatar(
                    relSeatIndex = donorRelSeat,
                    size = 38.dp,
                    highlighted = true,
                    characterId = donor.characterId
                )
                Column {
                    Text(
                        text = "Mazo de ${donor.name}",
                        color = ParchmentText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${donor.hand.size} cartas ocultas · te faltan $remainingTurn/4",
                        color = ArcaneAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("beggar_hud_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = MutedAsh)
                }
            }
        }

        // Centered upside-down face-down sliding card deck
        val overlapSpacing = if (donor.hand.size > 5) (-26).dp else (-10).dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp),
            contentAlignment = Alignment.Center
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(overlapSpacing, Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("beggar_donor_hand_row")
            ) {
                itemsIndexed(donor.hand, key = { _, c -> c.id }) { _, card ->
                    val isLocked = game.isCardLocked(card.id)
                    val isSelected = card.id in selectedCardIds
                    val liftY by animateDpAsState(
                        targetValue = if (isSelected) (-18).dp else 0.dp,
                        animationSpec = tween(160),
                        label = "beggar_card_lift"
                    )
                    val canTap = !isLocked && (isSelected || selectedCardIds.size < maxAllowed)
                    Box(
                        modifier = Modifier
                            .offset(y = liftY)
                            .width(84.dp)
                            .height(126.dp)
                            .alpha(if (isLocked) 0.48f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .shadow(14.dp, RoundedCornerShape(12.dp), ambientColor = ArcaneAmber, spotColor = AntiqueGoldBright)
                                        .border(2.6.dp, AntiqueGoldBright, RoundedCornerShape(12.dp))
                                } else Modifier
                            )
                            .clickable(enabled = canTap) { onToggleCard(card.id) }
                            .testTag("beggar_card_${card.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        // Strictly face-down AND upside-down (rotated 180°) — never reveals card face!
                        ArcanaCardBack(
                            width = 84.dp,
                            height = 126.dp,
                            modifier = Modifier.graphicsLayer { rotationZ = 180f }
                        )
                        if (isLocked) {
                            Surface(
                                color = Color(0xDE1B1324),
                                shape = CircleShape,
                                border = BorderStroke(1.2.dp, AntiqueGold)
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = "Carta bloqueada",
                                    tint = AntiqueGoldBright,
                                    modifier = Modifier.padding(6.dp).size(18.dp)
                                )
                            }
                        } else if (isSelected) {
                            Surface(
                                color = AntiqueGoldBright,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .shadow(6.dp, CircleShape)
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Seleccionada",
                                    tint = ObsidianNight,
                                    modifier = Modifier.padding(4.dp).size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Counter chip below cards
        Surface(
            color = ObsidianElevated.copy(alpha = 0.90f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f))
        ) {
            Text(
                text = "Seleccionadas: ${selectedCardIds.size} / $maxAllowed · Le quedarán: ${donor.hand.size - selectedCardIds.size}",
                color = if (selectedCardIds.isNotEmpty()) AntiqueGoldBright else ParchmentText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        // Action row: Back to pick another donor OR Steal selected cards & return to table
        Row(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ParchmentText),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("beggar_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("VOLVER", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onConfirmSteal,
                enabled = selectedCardIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcaneAmber,
                    contentColor = ObsidianNight,
                    disabledContainerColor = ObsidianElevated.copy(alpha = 0.75f),
                    disabledContentColor = MutedAsh
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .height(48.dp)
                    .testTag("beggar_steal_confirm_button")
            ) {
                Text(
                    text = if (selectedCardIds.isEmpty()) "ROBAR" else "ROBAR (${selectedCardIds.size})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
