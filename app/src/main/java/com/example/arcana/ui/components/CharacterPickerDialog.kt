package com.example.arcana.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.CharacterDimension
import com.example.ui.theme.*

/**
 * Representación de quién ocupa actualmente cada personaje (para reglas de unicidad en la vista).
 */
data class OccupiedCharacterInfo(
    val holderId: String,
    val holderName: String,
    val isBot: Boolean
)

private enum class PickerTab(val label: String, val icon: ImageVector, val testTag: String) {
    GALERIA("Galería", Icons.Rounded.GridView, "picker_tab_gallery"),
    HISTORIA("Historia", Icons.Rounded.MenuBook, "picker_tab_lore"),
    FILTRAR("Filtrar", Icons.Rounded.FilterList, "picker_tab_filter")
}

/**
 * Códice de Entidades a pantalla completa (28 personajes · 7 dimensiones interconectadas).
 * Separa limpiamente la navegación en Galería, Historia y Filtrar para que ningún elemento
 * se estorbe ni se amontone en pantallas compactas o tabletas.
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
    subtitleNote: String? = null,
    onDismiss: () -> Unit
) {
    val initialChar = remember(currentCharacterId, fallbackSeatIndex) {
        ArcanaCharacters.resolve(currentCharacterId, fallbackSeatIndex)
    }
    var selectedChar by remember(initialChar.id) { mutableStateOf(initialChar) }
    var nameDraft by remember(currentParticipantName) { mutableStateOf(currentParticipantName) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedDimension by remember { mutableStateOf<CharacterDimension?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var onlyAvailable by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(PickerTab.GALERIA) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val filtered = remember(searchQuery, selectedDimension, favoriteCharacterIds, onlyFavorites, onlyAvailable, occupiedByCharacterId, targetPlayerId) {
        val q = searchQuery.trim().lowercase()
        ArcanaCharacters.ALL
            .asSequence()
            .filter { selectedDimension == null || it.dimension == selectedDimension }
            .filter { !onlyFavorites || it.id in favoriteCharacterIds }
            .filter { ch ->
                if (!onlyAvailable) true
                else {
                    val holder = occupiedByCharacterId[ch.id]?.takeIf { it.holderId != targetPlayerId }
                    holder == null || holder.isBot
                }
            }
            .filter { ch ->
                q.isEmpty() ||
                    ch.defaultName.lowercase().contains(q) ||
                    ch.title.lowercase().contains(q) ||
                    ch.dimension.label.lowercase().contains(q) ||
                    ch.dimension.fullTitle.lowercase().contains(q) ||
                    ch.description.lowercase().contains(q) ||
                    ch.loreHistory.lowercase().contains(q) ||
                    ch.curiousFact.lowercase().contains(q)
            }
            .sortedByDescending { it.id in favoriteCharacterIds }
            .toList()
    }

    val activeFilterCount = (if (selectedDimension != null) 1 else 0) +
        (if (searchQuery.isNotBlank()) 1 else 0) +
        (if (onlyFavorites) 1 else 0) +
        (if (onlyAvailable) 1 else 0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            if (activeTab != PickerTab.GALERIA) activeTab = PickerTab.GALERIA
            else onDismiss()
        }

        Surface(
            color = Color(0xFF0E0815),
            modifier = Modifier
                .fillMaxSize()
                .testTag("character_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                selectedChar.dimension.deep.copy(alpha = 0.42f),
                                Color(0xFF0E0815),
                                Color(0xFF09050E)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CÓDICE DE ENTIDADES",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleNote?.takeIf { it.isNotBlank() }
                                ?: "${ArcanaCharacters.ALL.size} entidades · ${CharacterDimension.entries.size} dimensiones · Sin duplicados",
                            color = MutedAsh,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val (rndChar, rndName) = onRandomize()
                            selectedChar = rndChar
                            nameDraft = rndName
                            feedbackMessage = "Asignado al azar: ${rndChar.defaultName} (${rndChar.dimension.fullTitle})"
                        },
                        modifier = Modifier.testTag("character_randomize_button")
                    ) {
                        Icon(
                            Icons.Rounded.Casino,
                            contentDescription = "Personaje aleatorio",
                            tint = AntiqueGoldBright
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("character_picker_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar selector", tint = ParchmentText)
                    }
                }

                // Clean 3-tab Navigation Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PickerTab.entries.forEach { tab ->
                        val isSelected = activeTab == tab
                        val badgeSuffix = if (tab == PickerTab.FILTRAR && activeFilterCount > 0) " ($activeFilterCount)" else ""
                        Surface(
                            color = if (isSelected) AntiqueGold.copy(alpha = 0.24f) else ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) AntiqueGoldBright else ObsidianCardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tab }
                                .testTag(tab.testTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) AntiqueGoldBright else MutedAsh,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tab.label + badgeSuffix,
                                    color = if (isSelected) AntiqueGoldBright else ParchmentText.copy(alpha = 0.8f),
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Inline feedback banner (if any)
                feedbackMessage?.let { msg ->
                    val isError = msg.contains("ocupado", ignoreCase = true) || msg.contains("bloqueado", ignoreCase = true)
                    Surface(
                        color = if (isError) ArcaneCrimson.copy(alpha = 0.22f) else AntiqueGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isError) ArcaneCrimson else AntiqueGold.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg,
                                color = if (isError) Color(0xFFFFC1CB) else AntiqueGoldBright,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { feedbackMessage = null },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Ocultar aviso", tint = MutedAsh, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Main Content Area (switches cleanly with zero overlap)
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "picker_tab_content"
                ) { tab ->
                    when (tab) {
                        PickerTab.GALERIA -> GalleryTabContent(
                            filtered = filtered,
                            selectedChar = selectedChar,
                            selectedDimension = selectedDimension,
                            targetPlayerId = targetPlayerId,
                            occupiedByCharacterId = occupiedByCharacterId,
                            favoriteCharacterIds = favoriteCharacterIds,
                            onSelectDimension = { selectedDimension = it },
                            onCardClick = { ch, isHumanBlocked, holder ->
                                if (isHumanBlocked) {
                                    feedbackMessage = "Personaje ocupado por ${holder?.holderName}. Elige otro."
                                } else {
                                    selectedChar = ch
                                    feedbackMessage = if (holder != null && holder.isBot) {
                                        "Al confirmar, ${holder.holderName} (Bot) cambiará a otro personaje libre."
                                    } else null
                                }
                            },
                            onOpenLore = { activeTab = PickerTab.HISTORIA },
                            onClearFilters = {
                                searchQuery = ""
                                selectedDimension = null
                                onlyFavorites = false
                                onlyAvailable = false
                            }
                        )

                        PickerTab.HISTORIA -> LoreTabContent(
                            selectedChar = selectedChar,
                            nameDraft = nameDraft,
                            favoriteCharacterIds = favoriteCharacterIds,
                            onNameChange = { nameDraft = it.take(24) },
                            onRestoreName = {
                                nameDraft = selectedChar.defaultName
                                feedbackMessage = "Nombre restaurado a ${selectedChar.defaultName}"
                            },
                            onToggleFavorite = onToggleFavorite,
                            onPrevChar = {
                                val idx = ArcanaCharacters.ALL.indexOfFirst { it.id == selectedChar.id }.coerceAtLeast(0)
                                selectedChar = ArcanaCharacters.ALL[(idx - 1 + ArcanaCharacters.ALL.size) % ArcanaCharacters.ALL.size]
                            },
                            onNextChar = {
                                val idx = ArcanaCharacters.ALL.indexOfFirst { it.id == selectedChar.id }.coerceAtLeast(0)
                                selectedChar = ArcanaCharacters.ALL[(idx + 1) % ArcanaCharacters.ALL.size]
                            }
                        )

                        PickerTab.FILTRAR -> FilterTabContent(
                            searchQuery = searchQuery,
                            selectedDimension = selectedDimension,
                            onlyFavorites = onlyFavorites,
                            onlyAvailable = onlyAvailable,
                            resultCount = filtered.size,
                            onSearchChange = { searchQuery = it },
                            onSelectDimension = {
                                selectedDimension = it
                                activeTab = PickerTab.GALERIA
                            },
                            onToggleFavorites = { onlyFavorites = !onlyFavorites },
                            onToggleAvailable = { onlyAvailable = !onlyAvailable },
                            onClearAll = {
                                searchQuery = ""
                                selectedDimension = null
                                onlyFavorites = false
                                onlyAvailable = false
                            }
                        )
                    }
                }

                // Bottom Selection Dock (always clear, never overlaps content)
                Surface(
                    color = Color(0xFF140C1E),
                    tonalElevation = 8.dp,
                    border = BorderStroke(1.dp, selectedChar.dimension.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CharacterPortraitBox(
                                character = selectedChar,
                                selected = true,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clickable { activeTab = PickerTab.HISTORIA }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedChar.defaultName,
                                    color = ParchmentText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedChar.dimension.sigilSymbol} ${selectedChar.dimension.fullTitle} · ${selectedChar.title}",
                                    color = selectedChar.dimension.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (activeTab != PickerTab.HISTORIA) {
                                OutlinedButton(
                                    onClick = { activeTab = PickerTab.HISTORIA },
                                    border = BorderStroke(1.dp, selectedChar.dimension.accent.copy(alpha = 0.7f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        "VER LORE",
                                        color = selectedChar.dimension.accent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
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
                                Text("CANCELAR", color = MutedAsh, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                                Text("CONFIRMAR", fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTabContent(
    filtered: List<ArcanaCharacter>,
    selectedChar: ArcanaCharacter,
    selectedDimension: CharacterDimension?,
    targetPlayerId: String,
    occupiedByCharacterId: Map<String, OccupiedCharacterInfo>,
    favoriteCharacterIds: Set<String>,
    onSelectDimension: (CharacterDimension?) -> Unit,
    onCardClick: (ArcanaCharacter, Boolean, OccupiedCharacterInfo?) -> Unit,
    onOpenLore: () -> Unit,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Scrollable compact dimension pill bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DimensionFilterChip(
                label = "Todas (${ArcanaCharacters.ALL.size})",
                accent = AntiqueGoldBright,
                selected = selectedDimension == null,
                testTag = "dimension_tab_all",
                onClick = { onSelectDimension(null) }
            )
            CharacterDimension.entries.forEach { dim ->
                DimensionFilterChip(
                    label = "${dim.sigilSymbol} ${dim.label}",
                    accent = dim.accent,
                    selected = selectedDimension == dim,
                    testTag = "dimension_tab_${dim.name.lowercase()}",
                    onClick = { onSelectDimension(dim) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = MutedAsh, modifier = Modifier.size(44.dp))
                    Text("Ninguna entidad coincide con los filtros", color = ParchmentText, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onClearFilters, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Limpiar filtros", color = AntiqueGoldBright)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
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
                            isSelected -> ch.dimension.deep.copy(alpha = 0.94f)
                            isHumanBlocked -> Color(0xFF1A1219)
                            else -> ObsidianSurface
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.2.dp else if (isFav) 1.5.dp else 1.dp,
                            color = when {
                                isSelected -> AntiqueGoldBright
                                isHumanBlocked -> ArcaneCrimson.copy(alpha = 0.55f)
                                isBotHeld -> ArcaneAmber.copy(alpha = 0.65f)
                                isFav -> AntiqueGold.copy(alpha = 0.85f)
                                else -> ch.dimension.accent.copy(alpha = 0.42f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (isSelected) onOpenLore()
                                else onCardClick(ch, isHumanBlocked, holder)
                            }
                            .testTag("character_card_${ch.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                CharacterPortraitBox(
                                    character = ch,
                                    selected = isSelected,
                                    dimmed = isHumanBlocked,
                                    modifier = Modifier.size(76.dp)
                                )
                                if (isFav) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = "Favorito",
                                        tint = AntiqueGoldBright,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(3.dp)
                                            .size(16.dp)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Seleccionado",
                                        tint = AntiqueGoldBright,
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .size(17.dp)
                                    )
                                } else if (isHumanBlocked) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = "Ocupado",
                                        tint = ArcaneCrimson,
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .size(17.dp)
                                    )
                                }
                            }
                            Text(
                                text = ch.defaultName,
                                color = if (isHumanBlocked) MutedAsh else ParchmentText,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    isHumanBlocked -> "De ${holder!!.holderName}"
                                    isBotHeld -> "Bot: ${holder!!.holderName}"
                                    else -> "${ch.dimension.sigilSymbol} ${ch.dimension.label}"
                                },
                                color = when {
                                    isHumanBlocked -> ArcaneCrimson
                                    isBotHeld -> ArcaneAmber
                                    else -> ch.dimension.accent
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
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
private fun LoreTabContent(
    selectedChar: ArcanaCharacter,
    nameDraft: String,
    favoriteCharacterIds: Set<String>,
    onNameChange: (String) -> Unit,
    onRestoreName: () -> Unit,
    onToggleFavorite: ((String) -> Unit)?,
    onPrevChar: () -> Unit,
    onNextChar: () -> Unit
) {
    val isFav = selectedChar.id in favoriteCharacterIds
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cinematic Hero Card
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.6.dp, selectedChar.dimension.accent.copy(alpha = 0.78f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                selectedChar.dimension.deep.copy(alpha = 0.92f),
                                Color(0xFF100A1A)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onPrevChar,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Entidad anterior", tint = ParchmentText)
                        }
                        CharacterPortraitBox(
                            character = selectedChar,
                            selected = true,
                            modifier = Modifier.size(144.dp)
                        )
                        IconButton(
                            onClick = onNextChar,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Siguiente entidad", tint = ParchmentText)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedChar.defaultName,
                            color = ParchmentText,
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp
                        )
                        if (onToggleFavorite != null) {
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
                    Surface(
                        color = selectedChar.dimension.accent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, selectedChar.dimension.accent.copy(alpha = 0.78f))
                    ) {
                        Text(
                            text = "${selectedChar.dimension.sigilSymbol} ${selectedChar.dimension.fullTitle.uppercase()}",
                            color = selectedChar.dimension.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = selectedChar.title,
                        color = AntiqueGoldBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = selectedChar.description,
                        color = ParchmentText.copy(alpha = 0.85f),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Story Card
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "HISTORIA EN EL UNIVERSO DE ARCANA",
                    color = AntiqueGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = selectedChar.loreHistory,
                    color = ParchmentText,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )
                HorizontalDivider(color = ObsidianCardBorder, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "${selectedChar.dimension.fullTitle}: ${selectedChar.dimension.loreSummary}",
                    color = selectedChar.dimension.accent.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontStyle = FontStyle.Italic
                )
            }
        }

        // Gameplay-Linked Curiosity Card
        Surface(
            color = Color(0xFF1A1228),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(22.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "CURIOSIDAD DE LA MESA",
                        color = AntiqueGoldBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = selectedChar.curiousFact,
                        color = ParchmentText.copy(alpha = 0.94f),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        // Custom Name Editor
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NOMBRE DEL PARTICIPANTE",
                    color = AntiqueGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = onNameChange,
                    singleLine = true,
                    placeholder = { Text(selectedChar.defaultName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AntiqueGoldBright,
                        focusedLabelColor = AntiqueGoldBright,
                        focusedTextColor = ParchmentText,
                        unfocusedTextColor = ParchmentText
                    )
                )
                TextButton(
                    onClick = onRestoreName,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("character_restore_name_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AntiqueGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Restaurar nombre original (${selectedChar.defaultName})",
                        color = AntiqueGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FilterTabContent(
    searchQuery: String,
    selectedDimension: CharacterDimension?,
    onlyFavorites: Boolean,
    onlyAvailable: Boolean,
    resultCount: Int,
    onSearchChange: (String) -> Unit,
    onSelectDimension: (CharacterDimension?) -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleAvailable: () -> Unit,
    onClearAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar por nombre, habilidad, dimensión o historia…", fontSize = 12.5.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AntiqueGold) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda", tint = MutedAsh)
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("character_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AntiqueGoldBright,
                    focusedTextColor = ParchmentText,
                    unfocusedTextColor = ParchmentText
                )
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterTogglePill(
                    label = "Solo favoritos",
                    icon = Icons.Rounded.Star,
                    selected = onlyFavorites,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleFavorites
                )
                FilterTogglePill(
                    label = "Solo libres",
                    icon = Icons.Rounded.CheckCircleOutline,
                    selected = onlyAvailable,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleAvailable
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DIMENSIONES (${resultCount} resultados)",
                    color = AntiqueGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Limpiar todo", color = ArcaneCrimson, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            DimensionDirectoryCard(
                title = "Todas las Dimensiones",
                subtitle = "${ArcanaCharacters.ALL.size} entidades reunidas en el códice",
                sigil = "✦",
                accent = AntiqueGoldBright,
                selected = selectedDimension == null,
                onClick = { onSelectDimension(null) }
            )
        }

        items(CharacterDimension.entries) { dim ->
            val count = ArcanaCharacters.byDimension(dim).size
            DimensionDirectoryCard(
                title = "${dim.fullTitle} ($count)",
                subtitle = dim.loreSummary,
                sigil = dim.sigilSymbol,
                accent = dim.accent,
                selected = selectedDimension == dim,
                onClick = { onSelectDimension(dim) }
            )
        }
    }
}

@Composable
private fun FilterTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) AntiqueGold.copy(alpha = 0.24f) else ObsidianSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (selected) AntiqueGoldBright else ObsidianCardBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) AntiqueGoldBright else MutedAsh, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) AntiqueGoldBright else ParchmentText.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DimensionDirectoryCard(
    title: String,
    subtitle: String,
    sigil: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.16f) else ObsidianSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) accent else accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = sigil, fontSize = 18.sp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = if (selected) accent else ParchmentText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp
                )
                Text(
                    text = subtitle,
                    color = MutedAsh,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (selected) accent else MutedAsh
            )
        }
    }
}

@Composable
private fun DimensionFilterChip(
    label: String,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.24f) else ObsidianSurface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) accent else accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (selected) accent else ParchmentText.copy(alpha = 0.85f),
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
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
                        character.dimension.deep.copy(alpha = if (dimmed) 0.45f else 0.94f),
                        Color(0xFF0A0610)
                    )
                )
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) AntiqueGoldBright else character.dimension.accent.copy(alpha = if (dimmed) 0.28f else 0.72f),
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
