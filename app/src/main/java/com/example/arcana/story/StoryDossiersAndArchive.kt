package com.example.arcana.story

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.CharacterDimension

// ==================== EXPEDIENTES DE COMBATIENTES (28) ====================

@Composable
fun StoryDossiersTab(
    progress: StoryProgress,
    onDossierOpened: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDimension by remember { mutableStateOf<CharacterDimension?>(null) }
    var activeCharacter by remember { mutableStateOf<ArcanaCharacter?>(null) }

    val filtered = remember(selectedDimension) {
        if (selectedDimension == null) ArcanaCharacters.ALL
        else ArcanaCharacters.ALL.filter { it.dimension == selectedDimension }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Filtros por dimensión en tonos apagados
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DossierFilterChip(
                label = "Todos (${ArcanaCharacters.ALL.size})",
                selected = selectedDimension == null,
                accent = StoryPalette.AntiqueBrass,
                modifier = Modifier.testTag("story_dossier_filter_all"),
                onClick = { selectedDimension = null }
            )
            CharacterDimension.entries.forEach { dim ->
                DossierFilterChip(
                    label = dim.label,
                    selected = selectedDimension == dim,
                    accent = StoryPalette.mutedAccentFor(dim),
                    modifier = Modifier.testTag("story_dossier_filter_${dim.name.lowercase()}"),
                    onClick = { selectedDimension = dim }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { character ->
                val profile = StoryCharacterProfiles.get(character.id)
                val accent = StoryPalette.mutedAccentFor(character.dimension)
                val isRead = character.id in progress.readDossierIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 82.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StoryPalette.PanelSurface)
                        .border(0.9.dp, if (isRead) StoryPalette.AntiqueBrassMuted else StoryPalette.FrameBorder, RoundedCornerShape(6.dp))
                        .clickable {
                            onDossierOpened(character.id)
                            activeCharacter = character
                        }
                        .testTag("story_dossier_card_${character.id}")
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StoryCharacterPortrait(
                        character = character,
                        highlighted = isRead,
                        modifier = Modifier.size(60.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = character.defaultName,
                                color = StoryPalette.BonePaper,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "· ${character.dimension.label.uppercase()}",
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = character.title,
                            color = StoryPalette.SlateText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        profile?.let {
                            Text(
                                text = it.narrativeStatus,
                                color = StoryPalette.AshParchment.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (profile != null) {
                        Box(
                            modifier = Modifier
                                .background(StoryPalette.InkBlack.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .border(0.75.dp, StoryPalette.FrameBorder, RoundedCornerShape(3.dp))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "C.${profile.firstAppearanceChapter.toString().padStart(2, '0')}",
                                color = StoryPalette.AntiqueBrass,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    activeCharacter?.let { char ->
        val profile = StoryCharacterProfiles.get(char.id)
        if (profile != null) {
            CharacterDossierDialog(
                character = char,
                profile = profile,
                completedChapterCount = progress.completedChapterIds.size,
                onDismiss = { activeCharacter = null }
            )
        }
    }
}

@Composable
private fun DossierFilterChip(
    label: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else StoryPalette.PanelSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) accent else StoryPalette.FrameBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                color = if (selected) StoryPalette.BonePaper else StoryPalette.SlateText,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CharacterDossierDialog(
    character: ArcanaCharacter,
    profile: CharacterCombatProfile,
    completedChapterCount: Int,
    onDismiss: () -> Unit
) {
    val accent = StoryPalette.mutedAccentFor(character.dimension)
    val secretUnlocked = completedChapterCount >= profile.firstAppearanceChapter

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StoryPalette.InkBlack.copy(alpha = 0.96f))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Cabecera fija
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.PanelSurface)
                        .border(0.75.dp, StoryPalette.FrameBorder)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EXPEDIENTE · ${character.dimension.fullTitle.uppercase()}",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = character.defaultName,
                            color = StoryPalette.BonePaper,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("story_dossier_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar expediente",
                            tint = StoryPalette.BonePaper
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Retrato + metadatos clave
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StoryCharacterPortrait(
                            character = character,
                            highlighted = true,
                            closeup = true,
                            modifier = Modifier.size(width = 108.dp, height = 136.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = character.title,
                                color = StoryPalette.AntiqueBrass,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            DossierMetaLine("Primera aparición", "Capítulo 0${profile.firstAppearanceChapter}")
                            DossierMetaLine("Ubicación actual", profile.currentLocation)
                            DossierMetaLine("Estado", profile.narrativeStatus)
                        }
                    }

                    // Técnicas y combate
                    DossierSectionCard("Arsenal y Combate", accent) {
                        DossierField("Poder principal", profile.primaryPower)
                        DossierField("Habilidad secundaria", profile.secondaryAbility)
                        DossierField("Técnica insignia", profile.signatureTechnique, highlight = true)
                        DossierField("Técnica definitiva", profile.ultimateTechnique, highlight = true)
                        DossierField("Debilidad conocida", profile.weakness)
                        DossierField("Estilo de combate", profile.combatStyle)
                    }

                    // Perfil psicológico
                    DossierSectionCard("Perfil y Motivación", StoryPalette.AntiqueBrassMuted) {
                        DossierField("Personalidad en combate", profile.personalityInCombat)
                        DossierField("Motivación", profile.motivation)
                    }

                    // Relaciones
                    DossierSectionCard("Vínculos y Tensiones", accent) {
                        profile.relationships.forEach { rel ->
                            Text(
                                text = "• $rel",
                                color = StoryPalette.AshParchment,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    // Nota confidencial progresiva (evita spoilers tempranos)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StoryPalette.DocumentBg, RoundedCornerShape(4.dp))
                            .border(0.9.dp, if (secretUnlocked) StoryPalette.BloodRust else StoryPalette.FrameBorder, RoundedCornerShape(4.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (secretUnlocked) Icons.Rounded.Visibility else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (secretUnlocked) StoryPalette.BloodRust else StoryPalette.DimText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (secretUnlocked) "NOTA CONFIDENCIAL DESBLOQUEADA" else "NOTA SELLADA",
                                color = if (secretUnlocked) StoryPalette.BloodRust else StoryPalette.DimText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Text(
                            text = if (secretUnlocked) profile.secretiveNote
                            else "Completa el Capítulo 0${profile.firstAppearanceChapter} para revelar esta anotación del archivo.",
                            color = if (secretUnlocked) StoryPalette.DocumentInk else StoryPalette.DimText,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DossierMetaLine(label: String, value: String) {
    Column {
        Text(
            text = label.uppercase(),
            color = StoryPalette.DimText,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = StoryPalette.AshParchment,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun DossierSectionCard(
    title: String,
    accent: androidx.compose.ui.graphics.Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StoryPalette.PanelSurface, RoundedCornerShape(4.dp))
            .border(0.8.dp, StoryPalette.FrameBorder, RoundedCornerShape(4.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.3.sp
        )
        HorizontalDivider(color = StoryPalette.FrameBorder.copy(alpha = 0.6f))
        content()
    }
}

@Composable
private fun DossierField(label: String, value: String, highlight: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = StoryPalette.SlateText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = if (highlight) StoryPalette.BonePaper else StoryPalette.AshParchment,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// ==================== ARCHIVO / CONTINUIDAD PROGRESIVA ====================

@Composable
fun StoryArchiveTab(
    progress: StoryProgress,
    modifier: Modifier = Modifier
) {
    val unlocked = remember(progress.completedChapterIds) {
        StoryContinuityLedger.unlockedEntries(progress.completedChapterIds)
    }
    val lockedCount = StoryContinuityLedger.ALL_ENTRIES.size - unlocked.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StoryPalette.PanelSurface, RoundedCornerShape(6.dp))
                    .border(0.9.dp, StoryPalette.AntiqueBrassMuted, RoundedCornerShape(6.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.HistoryEdu, contentDescription = null, tint = StoryPalette.AntiqueBrass, modifier = Modifier.size(18.dp))
                    Text(
                        text = "REGISTRO DE CONTINUIDAD",
                        color = StoryPalette.AntiqueBrass,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                }
                Text(
                    text = "${unlocked.size} de ${StoryContinuityLedger.ALL_ENTRIES.size} registros revelados. Los misterios futuros permanecen sellados hasta avanzar en la lectura.",
                    color = StoryPalette.SlateText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        if (unlocked.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.PanelSurface, RoundedCornerShape(6.dp))
                        .border(0.8.dp, StoryPalette.FrameBorder, RoundedCornerShape(6.dp))
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aún no has completado ningún capítulo.\nLas pistas, consecuencias y anomalías aparecerán aquí sin adelantar sorpresas.",
                        color = StoryPalette.DimText,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 20.sp
                    )
                }
            }
        } else {
            items(unlocked, key = { it.id }) { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.DocumentBg, RoundedCornerShape(4.dp))
                        .border(0.9.dp, if (entry.isUnresolvedClue) StoryPalette.BloodRust.copy(alpha = 0.65f) else StoryPalette.DocumentBorder, RoundedCornerShape(4.dp))
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.category,
                            color = if (entry.isUnresolvedClue) StoryPalette.BloodRust else StoryPalette.SteelTeal,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = entry.dateLabel,
                            color = StoryPalette.DimText,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = entry.title,
                        color = StoryPalette.BonePaper,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.summary,
                        color = StoryPalette.DocumentInk,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (lockedCount > 0) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.InkBlack, RoundedCornerShape(4.dp))
                        .border(0.8.dp, StoryPalette.FrameBorder, RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = StoryPalette.DimText, modifier = Modifier.size(16.dp))
                    Text(
                        text = "$lockedCount entradas aún selladas por la narrativa.",
                        color = StoryPalette.DimText,
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "ARQUITECTURA DE ARCOS",
                color = StoryPalette.AntiqueBrassMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }

        items(StoryArc.entries) { arc ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StoryPalette.PanelSurface.copy(alpha = if (arc.isAvailable) 1f else 0.55f), RoundedCornerShape(4.dp))
                    .border(0.75.dp, if (arc.isAvailable) StoryPalette.AntiqueBrassMuted else StoryPalette.FrameBorder, RoundedCornerShape(4.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StoryPalette.InkBlack)
                        .border(1.dp, if (arc.isAvailable) StoryPalette.AntiqueBrass else StoryPalette.DimText, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = arc.romanNumeral,
                        color = if (arc.isAvailable) StoryPalette.AntiqueBrass else StoryPalette.DimText,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = arc.title,
                        color = if (arc.isAvailable) StoryPalette.BonePaper else StoryPalette.SlateText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (arc.isAvailable) arc.subtitle else "Sellado · Próximamente",
                        color = StoryPalette.DimText,
                        fontSize = 11.5.sp,
                        fontStyle = FontStyle.Italic
                    )
                }
                if (!arc.isAvailable) {
                    Icon(Icons.Default.Lock, contentDescription = "Arco sellado", tint = StoryPalette.DimText, modifier = Modifier.size(16.dp))
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==================== AUDIO INDEPENDIENTE DEL MODO HISTORIA ====================

@Composable
fun StoryAudioTab(
    settings: StoryAudioSettings,
    onUpdateSettings: (StoryAudioSettings) -> Unit,
    onPreviewCue: (StorySfxCue) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(StoryPalette.PanelElevated, StoryPalette.PanelSurface)),
                    RoundedCornerShape(6.dp)
                )
                .border(0.9.dp, StoryPalette.AntiqueBrassMuted, RoundedCornerShape(6.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (settings.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = if (settings.muted) StoryPalette.BloodRust else StoryPalette.AntiqueBrass
                    )
                    Column {
                        Text(
                            text = "AUDIO DE LA HISTORIA",
                            color = StoryPalette.BonePaper,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Independiente del sonido de partidas",
                            color = StoryPalette.DimText,
                            fontSize = 11.sp
                        )
                    }
                }
                Switch(
                    checked = !settings.muted,
                    onCheckedChange = { onUpdateSettings(settings.copy(muted = !it)) },
                    modifier = Modifier.testTag("story_audio_mute_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StoryPalette.InkBlack,
                        checkedTrackColor = StoryPalette.AntiqueBrass
                    )
                )
            }

            HorizontalDivider(color = StoryPalette.FrameBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Atmósfera y viento", color = StoryPalette.BonePaper, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Pausas de silencio total en escenas dramáticas.", color = StoryPalette.DimText, fontSize = 11.sp)
                }
                Switch(
                    checked = settings.ambienceEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(ambienceEnabled = it)) },
                    modifier = Modifier.testTag("story_audio_ambience_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StoryPalette.InkBlack,
                        checkedTrackColor = StoryPalette.SteelTeal
                    )
                )
            }

            StoryVolumeSlider(
                label = "Música ambiental",
                value = settings.musicVolume,
                enabled = !settings.muted && settings.ambienceEnabled,
                testTag = "story_audio_music_slider",
                onChange = { onUpdateSettings(settings.copy(musicVolume = it)) }
            )

            StoryVolumeSlider(
                label = "Efectos narrativos",
                value = settings.sfxVolume,
                enabled = !settings.muted,
                testTag = "story_audio_sfx_slider",
                onChange = { onUpdateSettings(settings.copy(sfxVolume = it)) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StoryPalette.PanelSurface, RoundedCornerShape(6.dp))
                .border(0.8.dp, StoryPalette.FrameBorder, RoundedCornerShape(6.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = StoryPalette.SlateText, modifier = Modifier.size(16.dp))
                Text(
                    text = "PROBAR EFECTOS",
                    color = StoryPalette.SlateText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
            val cues = listOf(
                "Página" to StorySfxCue.PAGE_TURN,
                "Latido" to StorySfxCue.HEARTBEAT_LOW,
                "Grieta" to StorySfxCue.CRACK_SEAL,
                "Cadenas" to StorySfxCue.CHAIN_RATTLE,
                "Impacto" to StorySfxCue.IMPACT_HEAVY,
                "Señal" to StorySfxCue.SIGNAL_GLITCH
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cues.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (label, cue) ->
                            OutlinedButton(
                                onClick = { onPreviewCue(cue) },
                                enabled = !settings.muted,
                                border = BorderStroke(0.9.dp, StoryPalette.FrameBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StoryPalette.AshParchment),
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("story_audio_cue_${cue.name.lowercase()}")
                            ) {
                                Text(label, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryVolumeSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    testTag: String,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = if (enabled) StoryPalette.BonePaper else StoryPalette.DimText, fontSize = 13.sp)
            Text("${(value * 100).toInt()}%", color = StoryPalette.AntiqueBrass, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = StoryPalette.AntiqueBrass,
                activeTrackColor = StoryPalette.AntiqueBrass,
                inactiveTrackColor = StoryPalette.FrameBorder
            )
        )
    }
}
