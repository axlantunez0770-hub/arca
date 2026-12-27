package com.example.arcana.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.DeckFactory
import com.example.arcana.data.Player
import com.example.ui.theme.*

/**
 * Diálogo compartido para resolver la Maldición del Mendigo tanto en modo Local (En Casa)
 * como en modo Online. Nunca deja la partida bloqueada: siempre muestra jugadores elegibles
 * con retrato y resaltado de selección, permite robar del mazo si corresponde (límite 4 cartas),
 * y gestiona de forma segura el caso sin donantes.
 */
@Composable
fun ArcanaBeggarDialog(
    currentHandSize: Int,
    donors: List<Player>,
    allPlayers: List<Player>,
    canDrawFromDeck: Boolean,
    donorCardCount: (Player) -> Int = { it.toolCardCount.takeIf { c -> c > 0 } ?: it.hand.size },
    onDrawFromDeck: () -> Unit,
    onSelectDonor: (Player) -> Unit,
    onDismiss: () -> Unit
) {
    val atCap = currentHandSize >= DeckFactory.MAX_NORMAL_DRAW
    var selectedDonorId by remember(donors) { mutableStateOf(donors.firstOrNull()?.id) }
    val selectedDonor = donors.firstOrNull { it.id == selectedDonorId }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = {
            Text(
                "Maldición del Mendigo ($currentHandSize/${DeckFactory.MAX_NORMAL_DRAW})",
                color = ArcaneAmber,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    atCap -> {
                        Text(
                            "Alcanzaste el límite de ${DeckFactory.MAX_NORMAL_DRAW}/${DeckFactory.MAX_NORMAL_DRAW} cartas. Ya puedes continuar o finalizar tu turno.",
                            color = ArcaneCrimson,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    canDrawFromDeck -> {
                        Text(
                            "Puedes robar 1 carta del mazo o pedirle 1 carta a un jugador elegible:",
                            color = ParchmentText,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onDrawFromDeck,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AntiqueGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("beggar_draw_deck_button")
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "ROBAR DEL MAZO ($currentHandSize/${DeckFactory.MAX_NORMAL_DRAW})",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    donors.isEmpty() -> {
                        Text(
                            "Ningún rival tiene cartas desbloqueadas disponibles para entregar. Cierra este aviso para continuar tu turno.",
                            color = ArcaneAmber,
                            fontSize = 13.sp
                        )
                    }
                    else -> {
                        Text(
                            "Elige a qué jugador pedirle 1 carta:",
                            color = ParchmentText,
                            fontSize = 13.sp
                        )
                    }
                }

                if (!atCap && donors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        donors.forEach { donor ->
                            val isSelected = selectedDonorId == donor.id
                            val seatIdx = allPlayers.indexOfFirst { it.id == donor.id }.coerceAtLeast(0)
                            val ch = ArcanaCharacters.resolve(donor.characterId, seatIdx)
                            val count = donorCardCount(donor)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) AntiqueGold.copy(alpha = 0.25f) else ObsidianSurface)
                                    .border(
                                        width = if (isSelected) 1.8.dp else 1.dp,
                                        color = if (isSelected) AntiqueGoldBright else ObsidianCardBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedDonorId = donor.id }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("beggar_donor_${donor.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CharacterPortraitBox(
                                    character = ch,
                                    selected = isSelected,
                                    modifier = Modifier.size(36.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = donor.name,
                                        color = if (isSelected) AntiqueGoldBright else ParchmentText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = "$count carta(s) disponibles",
                                        color = MutedAsh,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Seleccionado",
                                        tint = AntiqueGoldBright
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { selectedDonor?.let(onSelectDonor) },
                        enabled = selectedDonor != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcaneShield,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("beggar_confirm_donor_button")
                    ) {
                        Text(
                            text = if (selectedDonor != null) "PEDIR CARTA A ${selectedDonor.name.uppercase()}" else "SELECCIONA UN JUGADOR",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CERRAR", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Barra compacta de respaldo para seleccionar un jugador objetivo (usada junto al toque en mesa).
 * Impide bloqueos si el jugador no distingue fácilmente qué avatar tocar (ej. Maldición del Mendigo).
 */
@Composable
fun ArcanaQuickTargetBar(
    prompt: String,
    players: List<Player>,
    validTargetIds: Set<String>,
    selectedTargetIds: Set<String> = emptySet(),
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    onSelectTarget: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val candidates = players.filter { it.id in validTargetIds }
    if (candidates.isEmpty()) return

    Surface(
        color = ObsidianElevated.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, AntiqueGoldBright),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = prompt,
                color = AntiqueGoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                candidates.forEach { player ->
                    val seatIdx = players.indexOfFirst { it.id == player.id }.coerceAtLeast(0)
                    val ch = ArcanaCharacters.resolve(player.characterId, seatIdx)
                    val isSelected = player.id in selectedTargetIds
                    Surface(
                        onClick = { onSelectTarget(player.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) AntiqueGold.copy(alpha = 0.30f) else ObsidianSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = if (isSelected) AntiqueGoldBright else ch.glow.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_target_${player.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CharacterPortraitBox(
                                character = ch,
                                selected = isSelected,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = player.name,
                                color = if (isSelected) AntiqueGoldBright else ParchmentText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            if (confirmText != null && onConfirm != null) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(confirmText, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
