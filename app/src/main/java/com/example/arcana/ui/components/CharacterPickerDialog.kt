package com.example.arcana.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import com.example.ui.theme.*

/**
 * Representación de quién ocupa actualmente cada personaje (para reglas de unicidad en la vista).
 */
data class OccupiedCharacterInfo(
    val holderId: String,
    val holderName: String,
    val isBot: Boolean
)

/**
 * Menú elegante de selección de personaje (21 personajes originales) con:
 * - Búsqueda por nombre.
 * - Retrato individual, categoría y descripción.
 * - Bloqueo claro cuando otro jugador HUMANO ocupa un personaje.
 * - Indicación de reasignación automática cuando lo ocupa un BOT.
 * - Botón "Aleatorio" respetando unicidad.
 * - Editor independiente del nombre del participante y botón "Restaurar nombre original".
 */
@Composable
fun CharacterPickerDialog(
    targetPlayerId: String,
    currentParticipantName: String,
    currentCharacterId: String?,
    fallbackSeatIndex: Int,
    occupiedByCharacterId: Map<String, OccupiedCharacterInfo>,
    onSelectCharacter: (character: ArcanaCharacter, updatedName: String) -> String?,
    onRandomize: () -> Pair<ArcanaCharacter, String>,
    onSaveNameOnly: ((String) -> Unit)? = null,
    favoriteCharacterIds: Set<String> = emptySet(),
    onToggleFavorite: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val initialChar = remember(currentCharacterId, fallbackSeatIndex) {
        ArcanaCharacters.resolve(currentCharacterId, fallbackSeatIndex)
    }
    var selectedChar by remember(initialChar.id) { mutableStateOf(initialChar) }
    var nameDraft by remember(currentParticipantName) { mutableStateOf(currentParticipantName) }
    var searchQuery by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val filtered = remember(searchQuery, favoriteCharacterIds) {
        val q = searchQuery.trim().lowercase()
        val base = if (q.isEmpty()) ArcanaCharacters.ALL
        else ArcanaCharacters.ALL.filter {
            it.defaultName.lowercase().contains(q) ||
                it.category.label.lowercase().contains(q) ||
                it.description.lowercase().contains(q)
        }
        base.sortedByDescending { it.id in favoriteCharacterIds }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFA140D1B),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.8.dp, AntiqueGoldBright.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .widthIn(max = 600.dp)
                .testTag("character_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ELEGIR PERSONAJE",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "${ArcanaCharacters.ALL.size} arquetipos originales · Sin duplicados",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("character_picker_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = ParchmentText)
                    }
                }

                // Selected Character Preview + Independent Participant Name Editor
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, selectedChar.glow.copy(alpha = 0.72f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CharacterPortraitBox(
                                character = selectedChar,
                                selected = true,
                                modifier = Modifier.size(64.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = selectedChar.defaultName,
                                        color = ParchmentText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = Color(selectedChar.category.badgeHex).copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.8.dp, Color(selectedChar.category.badgeHex).copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = selectedChar.category.label.uppercase(),
                                            color = Color(selectedChar.category.badgeHex),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = selectedChar.description,
                                    color = MutedAsh,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (onToggleFavorite != null) {
                                val isFav = selectedChar.id in favoriteCharacterIds
                                IconButton(
                                    onClick = { onToggleFavorite(selectedChar.id) },
                                    modifier = Modifier.testTag("character_favorite_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = if (isFav) "Quitar de favoritos" else "Guardar en favoritos",
                                        tint = if (isFav) AntiqueGoldBright else MutedAsh
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it.take(24) },
                                label = { Text("Nombre del participante", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("character_name_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AntiqueGoldBright,
                                    focusedLabelColor = AntiqueGoldBright,
                                    focusedTextColor = ParchmentText,
                                    unfocusedTextColor = ParchmentText
                                )
                            )
                            IconButton(
                                onClick = {
                                    val (rndChar, rndName) = onRandomize()
                                    selectedChar = rndChar
                                    nameDraft = rndName
                                    feedbackMessage = "Asignado al azar: ${rndChar.defaultName}"
                                },
                                modifier = Modifier.testTag("character_randomize_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Casino,
                                    contentDescription = "Personaje aleatorio",
                                    tint = AntiqueGoldBright
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                nameDraft = selectedChar.defaultName
                                feedbackMessage = "Nombre restaurado a ${selectedChar.defaultName}"
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("character_restore_name_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AntiqueGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Restaurar nombre original (${selectedChar.defaultName})",
                                color = AntiqueGold,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Inline feedback message (occupied warning / randomization info)
                feedbackMessage?.let { msg ->
                    val isError = msg.contains("ocupado", ignoreCase = true) || msg.contains("bloqueado", ignoreCase = true)
                    Surface(
                        color = if (isError) ArcaneCrimson.copy(alpha = 0.20f) else AntiqueGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isError) ArcaneCrimson else AntiqueGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = if (isError) Color(0xFFFFB8C2) else AntiqueGoldBright,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Search bar by character name
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar por nombre o categoría…", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AntiqueGold) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda", tint = MutedAsh)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AntiqueGold,
                        focusedTextColor = ParchmentText,
                        unfocusedTextColor = ParchmentText
                    )
                )

                // Grid of 21 Characters
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        val holder = occupiedByCharacterId[ch.id]?.takeIf { it.holderId != targetPlayerId }
                        val isHumanBlocked = holder != null && !holder.isBot
                        val isBotHeld = holder != null && holder.isBot
                        val isSelected = selectedChar.id == ch.id
                        val isFav = ch.id in favoriteCharacterIds

                        Surface(
                            color = when {
                                isSelected -> ch.deep.copy(alpha = 0.85f)
                                isHumanBlocked -> Color(0xFF1A1219)
                                else -> ObsidianSurface
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.2.dp else if (isFav) 1.5.dp else 1.dp,
                                color = when {
                                    isSelected -> AntiqueGoldBright
                                    isHumanBlocked -> ArcaneCrimson.copy(alpha = 0.55f)
                                    isBotHeld -> ArcaneAmber.copy(alpha = 0.65f)
                                    isFav -> AntiqueGold.copy(alpha = 0.85f)
                                    else -> ch.glow.copy(alpha = 0.42f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (isHumanBlocked) {
                                        feedbackMessage = "Personaje ocupado por ${holder!!.holderName}. Elige otro."
                                    } else {
                                        selectedChar = ch
                                        feedbackMessage = if (isBotHeld) {
                                            "Al confirmar, ${holder!!.holderName} (Bot) cambiará a otro personaje libre."
                                        } else null
                                    }
                                }
                                .testTag("character_card_${ch.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    CharacterPortraitBox(
                                        character = ch,
                                        selected = isSelected,
                                        dimmed = isHumanBlocked,
                                        modifier = Modifier.size(60.dp)
                                    )
                                    if (isFav) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = "Favorito",
                                            tint = AntiqueGoldBright,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .size(16.dp)
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Seleccionado",
                                            tint = AntiqueGoldBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else if (isHumanBlocked) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = "Ocupado",
                                            tint = ArcaneCrimson,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = ch.defaultName,
                                    color = if (isHumanBlocked) MutedAsh else ParchmentText,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when {
                                        isHumanBlocked -> "De ${holder!!.holderName}"
                                        isBotHeld -> "Bot: ${holder!!.holderName}"
                                        else -> ch.category.label
                                    },
                                    color = when {
                                        isHumanBlocked -> ArcaneCrimson
                                        isBotHeld -> ArcaneAmber
                                        else -> Color(ch.category.badgeHex)
                                    },
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Footer action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("CANCELAR", color = MutedAsh, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val cleanName = nameDraft.trim().ifBlank { selectedChar.defaultName }.take(24)
                            val err = onSelectCharacter(selectedChar, cleanName)
                            if (err != null) {
                                feedbackMessage = err
                            } else {
                                onSaveNameOnly?.invoke(cleanName)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("character_confirm_button")
                    ) {
                        Text("CONFIRMAR", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterPortraitBox(
    character: ArcanaCharacter,
    selected: Boolean = false,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        character.deep.copy(alpha = if (dimmed) 0.45f else 0.92f),
                        Color(0xFF0C0811)
                    )
                )
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) AntiqueGoldBright else character.glow.copy(alpha = if (dimmed) 0.30f else 0.72f),
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArcanaCharacter(
                character = character,
                cx = size.width * 0.5f,
                baseY = size.height * 0.92f,
                charH = size.height * 0.80f,
                idlePhase = 0.25f
            )
        }
    }
}
