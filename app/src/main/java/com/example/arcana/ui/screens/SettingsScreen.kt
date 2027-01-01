package com.example.arcana.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.GamePaceMode
import com.example.arcana.data.GameSettings
import com.example.arcana.data.GraphicsQuality
import com.example.arcana.story.StoryModeHub
import com.example.arcana.ui.components.CharacterPickerDialog
import com.example.arcana.ui.components.CharacterPortraitBox
import com.example.arcana.ui.components.GraphicsQualitySelectorCard
import com.example.arcana.ui.components.SkillPreviewOverlay
import com.example.arcana.data.SkillConfigField
import com.example.arcana.data.SkillConfigSchema
import com.example.arcana.data.SkillLibrary
import com.example.arcana.data.SkillOverride
import com.example.arcana.data.SkillSlot
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * Pantalla completa de Configuración de ARCANA:
 * - Audio independiente (Volumen maestro, efectos, música, silencio).
 * - 10 controles deslizantes de velocidad y duración que afectan directamente el motor y las animaciones.
 * - Personalización por habilidad (descripción, resumen, turnos si usa contador, tiempo de presentación).
 * - Botón para restablecer valores predeterminados con confirmación.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    BackHandler { viewModel.closeSettings() }

    val settings = uiState.gameSettings
    var activeTab by remember { mutableIntStateOf(0) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<SkillSlot?>(null) }
    var previewSkill by remember { mutableStateOf<SkillSlot?>(null) }

    Scaffold(
        containerColor = ObsidianNight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianSurface,
                    titleContentColor = AntiqueGoldBright,
                    navigationIconContentColor = AntiqueGoldBright
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.closeSettings() },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Text(
                        "CONFIGURACIÓN ARCANA",
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.testTag("settings_reset_button")
                    ) {
                        Icon(
                            Icons.Default.RestartAlt,
                            contentDescription = "Restablecer valores predeterminados",
                            tint = ArcaneCrimson
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianNight, ObsidianSurface.copy(alpha = 0.7f), ObsidianNight)
                    )
                )
        ) {
            // Section Tabs (scrollable so all 4 labels stay crisp and never wrap)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTabChip(
                    label = "Ritmo",
                    icon = Icons.Default.Speed,
                    selected = activeTab == 0,
                    modifier = Modifier.testTag("settings_tab_timing"),
                    onClick = { activeTab = 0 }
                )
                SettingsTabChip(
                    label = "Habilidades",
                    icon = Icons.Default.AutoAwesome,
                    selected = activeTab == 1,
                    modifier = Modifier.testTag("settings_tab_skills"),
                    onClick = { activeTab = 1 }
                )
                SettingsTabChip(
                    label = "Cuenta",
                    icon = Icons.Default.Person,
                    selected = activeTab == 2,
                    modifier = Modifier.testTag("settings_tab_account"),
                    onClick = { activeTab = 2 }
                )
                SettingsTabChip(
                    label = "Historia",
                    icon = Icons.Rounded.AutoStories,
                    selected = activeTab == 3,
                    modifier = Modifier.testTag("settings_tab_lore"),
                    onClick = { activeTab = 3 }
                )
            }

            when (activeTab) {
                0 -> TimingAndAudioTab(
                    settings = settings,
                    onUpdate = { viewModel.updateGameSettings(it) },
                    onSelectGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                    onToggleMute = { viewModel.toggleMute() },
                    onToggleAnimations = { viewModel.setAnimationsEnabled(it) },
                    onMasterChange = { viewModel.setMasterVolume(it) },
                    onSfxChange = { viewModel.setSfxVolume(it) },
                    onMusicChange = { viewModel.setMusicVolume(it) },
                    onRequestReset = { showResetConfirm = true }
                )
                1 -> SkillCustomizationTab(
                    overrides = settings.skillOverrides,
                    onEdit = { editingSkill = it },
                    onPreview = { previewSkill = it },
                    onClearOverride = { viewModel.clearSkillOverride(it) }
                )
                2 -> AccountProfileTab(
                    settings = settings,
                    onSaveProfile = { name, charId -> viewModel.updateAccountProfile(name, charId) },
                    onToggleFavorite = { charId -> viewModel.toggleFavoriteCharacter(charId) }
                )
                else -> StoryModeHub()
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ObsidianElevated,
            titleContentColor = AntiqueGoldBright,
            textContentColor = ParchmentText,
            icon = {
                Icon(Icons.Default.RestartAlt, contentDescription = null, tint = ArcaneCrimson)
            },
            title = { Text("Restablecer valores", fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Restablecer todas las velocidades, volúmenes y personalizaciones de habilidades a los valores predeterminados? Tu perfil de cuenta y estrellas favoritas se conservarán.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAllSettings()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                    modifier = Modifier.testTag("settings_confirm_reset_button")
                ) {
                    Text("Restablecer", color = ParchmentText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancelar", color = MutedAsh)
                }
            }
        )
    }

    editingSkill?.let { skill ->
        val currentOv = settings.skillOverrides[skill.slotNumber]
        SkillEditDialog(
            slot = skill,
            currentOverride = currentOv,
            onDismiss = { editingSkill = null },
            onSave = { ov ->
                viewModel.updateSkillOverride(skill.slotNumber, ov)
                editingSkill = null
            },
            onResetSkill = {
                viewModel.clearSkillOverride(skill.slotNumber)
                editingSkill = null
            }
        )
    }

    previewSkill?.let { skill ->
        SkillPreviewOverlay(
            skill = skill,
            gameSettings = settings,
            overrides = settings.skillOverrides,
            skillAudio = viewModel.audio.skillAudio,
            onDismiss = { previewSkill = null }
        )
    }
}

@Composable
private fun SettingsTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) AntiqueGold.copy(alpha = 0.22f) else ObsidianElevated.copy(alpha = 0.65f)
    val borderColor = if (selected) AntiqueGoldBright else ObsidianCardBorder
    val contentColor = if (selected) AntiqueGoldBright else MutedAsh
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = contentColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountProfileTab(
    settings: GameSettings,
    onSaveProfile: (String, String?) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var nameDraft by remember(settings.accountDisplayName) { mutableStateOf(settings.accountDisplayName) }
    var selectedCharId by remember(settings.accountCharacterId) {
        mutableStateOf(settings.accountCharacterId ?: ArcanaCharacters.ALL.first().id)
    }
    var showPicker by remember { mutableStateOf(false) }

    val resolvedChar = remember(selectedCharId) {
        ArcanaCharacters.resolve(selectedCharId, 0)
    }
    val favoriteChars = remember(settings.favoriteCharacterIds) {
        settings.favoriteCharacterIds.mapNotNull { ArcanaCharacters.byId(it) }.distinctBy { it.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "PERFIL DE CUENTA",
                        color = AntiqueGoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CharacterPortraitBox(
                            character = resolvedChar,
                            selected = true,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showPicker = true }
                                .testTag("account_avatar_preview")
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = resolvedChar.defaultName,
                                color = ParchmentText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Personaje principal · Se coloca primero en En Casa y por defecto en Online.",
                                color = MutedAsh,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(24) },
                        label = { Text("Nombre de tu cuenta") },
                        placeholder = { Text("Ej. Mi Nombre") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AntiqueGoldBright,
                            focusedLabelColor = AntiqueGoldBright,
                            focusedTextColor = ParchmentText,
                            unfocusedTextColor = ParchmentText
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPicker = true },
                            border = BorderStroke(1.dp, AntiqueGold),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("account_pick_character_button")
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PERSONAJE", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { onSaveProfile(nameDraft, selectedCharId) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AntiqueGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("account_save_profile_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("GUARDAR", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(20.dp))
                        Text(
                            "PERSONAJES FAVORITOS (${favoriteChars.size})",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                    if (favoriteChars.isEmpty()) {
                        Text(
                            "Aún no tienes favoritos. Abre el selector de personajes y toca la estrella ★ para destacarlos; nunca se borran aunque actualices la app.",
                            color = MutedAsh,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    } else {
                        favoriteChars.forEach { ch ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianElevated,
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CharacterPortraitBox(
                                        character = ch,
                                        selected = ch.id == selectedCharId,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.defaultName, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Text("${ch.dimension.sigilSymbol} ${ch.dimension.label} · ${ch.title}", color = ch.dimension.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(ch.id) },
                                        modifier = Modifier.testTag("account_unstar_${ch.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = "Quitar estrella de ${ch.defaultName}",
                                            tint = AntiqueGoldBright
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Tu perfil y tus estrellas favoritas permanecen guardados aunque la app se actualice o restablezcas velocidades y audio. Puedes editar el nombre temporalmente en cada partida local; en Online siempre se usa tu cuenta por defecto.",
                    color = MutedAsh,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }

    if (showPicker) {
        CharacterPickerDialog(
            targetPlayerId = "account_profile",
            currentParticipantName = nameDraft.ifBlank { resolvedChar.defaultName },
            currentCharacterId = selectedCharId,
            fallbackSeatIndex = 0,
            occupiedByCharacterId = emptyMap(),
            onSelectCharacter = { ch: ArcanaCharacter, updatedName: String ->
                selectedCharId = ch.id
                nameDraft = updatedName.take(24)
                onSaveProfile(nameDraft, selectedCharId)
                null
            },
            onRandomize = {
                val rnd = ArcanaCharacters.ALL.random()
                rnd to rnd.defaultName
            },
            favoriteCharacterIds = settings.favoriteCharacterIds.toSet(),
            onToggleFavorite = onToggleFavorite,
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun TimingAndAudioTab(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
    onToggleMute: () -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onMasterChange: (Float) -> Unit,
    onSfxChange: (Float) -> Unit,
    onMusicChange: (Float) -> Unit,
    onRequestReset: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GraphicsQualitySelectorCard(
                current = settings.graphicsQuality,
                onSelect = onSelectGraphicsQuality
            )
        }

        item {
            SettingsCardHeader(
                title = "AUDIO Y ATMÓSFERA",
                subtitle = "Control independiente de sonido general, efectos de cartas y música.",
                icon = if (settings.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (settings.muted) "Audio silenciado" else "Audio activo",
                        color = if (settings.muted) ArcaneCrimson else ParchmentText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Switch(
                        checked = !settings.muted,
                        onCheckedChange = { onToggleMute() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianNight,
                            checkedTrackColor = AntiqueGoldBright
                        ),
                        modifier = Modifier.testTag("settings_mute_switch")
                    )
                }
                VolumeSliderRow("Volumen Maestro", settings.masterVolume, enabled = !settings.muted, onChange = onMasterChange)
                VolumeSliderRow("Efectos de Cartas y Habilidades", settings.sfxVolume, enabled = !settings.muted, onChange = onSfxChange)
                VolumeSliderRow("Música Ambiental", settings.musicVolume, enabled = !settings.muted, onChange = onMusicChange)
            }
        }

        item {
            SettingsCardHeader(
                title = "ANIMACIONES VISUALES",
                subtitle = "Control independiente del sonido. Desactívalas para repartos instantáneos sin transiciones.",
                icon = Icons.Default.AutoAwesome
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (settings.animationsEnabled) "Animaciones activadas" else "Animaciones desactivadas",
                            color = if (settings.animationsEnabled) ParchmentText else MutedAsh,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            "El audio sigue funcionando de manera independiente.",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = settings.animationsEnabled,
                        onCheckedChange = onToggleAnimations,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianNight,
                            checkedTrackColor = AntiqueGoldBright
                        ),
                        modifier = Modifier.testTag("settings_animations_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = ObsidianCardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (settings.reducedMotion) "Movimiento reducido activo" else "Movimiento completo",
                            color = ParchmentText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Suaviza partículas y transiciones sin ocultar resultados.",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = settings.reducedMotion,
                        onCheckedChange = { enabled -> onUpdate { it.copy(reducedMotion = enabled) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianNight,
                            checkedTrackColor = AntiqueGoldBright
                        ),
                        modifier = Modifier.testTag("settings_reduced_motion_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = ObsidianCardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (settings.turnReminderVibrationEnabled) "Recordatorio táctil (4 s) activo" else "Recordatorio táctil desactivado",
                            color = ParchmentText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Una vibración suave tras 4 s sin tocar en tu turno.",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = settings.turnReminderVibrationEnabled,
                        onCheckedChange = { enabled -> onUpdate { it.copy(turnReminderVibrationEnabled = enabled) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianNight,
                            checkedTrackColor = AntiqueGoldBright
                        ),
                        modifier = Modifier.testTag("settings_turn_vibration_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ObsidianCardBorder)
                SettingsToggleRow(
                    title = "Vibración en eventos propios",
                    subtitle = "Vibra solo cuando un robo, castigo, congelamiento o habilidad negativa te afecta a ti.",
                    checked = settings.eventHapticsEnabled,
                    testTag = "settings_event_haptics_switch"
                ) { enabled -> onUpdate { it.copy(eventHapticsEnabled = enabled) } }
            }
        }

        item {
            SettingsCardHeader(
                title = "RITMO, APRENDIZAJE Y PRIVACIDAD",
                subtitle = "El modo Tranquilo es el recomendado para principiantes y partidas familiares.",
                icon = Icons.Default.School
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GamePaceMode.entries.forEach { mode ->
                        PresetPill(
                            label = if (mode == GamePaceMode.TRANQUILO) "${mode.label} ★" else mode.label,
                            selected = settings.paceMode == mode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_pace_${mode.name.lowercase()}")
                        ) {
                            onUpdate { it.applyPaceMode(mode) }
                        }
                    }
                }
                Text(
                    text = settings.paceMode.description,
                    color = AntiqueGoldBright.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ObsidianCardBorder)
                SettingsToggleRow(
                    title = "Modo aprendizaje",
                    subtitle = "Explicaciones breves de reglas reales, bots más pausados y más tiempo de lectura.",
                    checked = settings.learningModeEnabled,
                    testTag = "settings_learning_mode_switch"
                ) { enabled -> onUpdate { it.copy(learningModeEnabled = enabled) } }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ObsidianCardBorder)
                SettingsToggleRow(
                    title = "Privacidad local al compartir teléfono",
                    subtitle = "Oculta las cartas completamente entre turnos humanos y pide confirmar identidad.",
                    checked = settings.localPrivacyModeEnabled,
                    testTag = "settings_local_privacy_switch"
                ) { enabled -> onUpdate { it.copy(localPrivacyModeEnabled = enabled) } }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ObsidianCardBorder)
                SettingsToggleRow(
                    title = "Pausa automática entre turnos",
                    subtitle = "Pausa la partida cada vez que cambia el turno activo.",
                    checked = settings.autoPauseBetweenTurns,
                    testTag = "settings_auto_pause_turn_switch"
                ) { enabled -> onUpdate { it.copy(autoPauseBetweenTurns = enabled) } }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ObsidianCardBorder)
                SettingsToggleRow(
                    title = "Continuar automáticamente tras eventos",
                    subtitle = "Si se desactiva, muestra «CONTINUAR» tras habilidades, castigos o cambios de sentido.",
                    checked = settings.autoContinueAfterEvent,
                    testTag = "settings_auto_continue_switch"
                ) { enabled -> onUpdate { it.copy(autoContinueAfterEvent = enabled) } }
            }
        }

        item {
            SettingsCardHeader(
                title = "VELOCIDADES Y DURACIONES",
                subtitle = "Ajusta el tiempo de lectura y velocidad exacta de animaciones y bots.",
                icon = Icons.Default.Timer
            ) {
                DurationSliderRow("Tiempo de lectura tras eventos", settings.eventReadPauseMs, 400L..4000L) { v ->
                    onUpdate { it.copy(eventReadPauseMs = v) }
                }
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Velocidad de animaciones", color = ParchmentText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "${"%.2f".format(settings.animationSpeedMultiplier)}x",
                            color = AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.animationSpeedMultiplier,
                        onValueChange = { v -> onUpdate { it.copy(animationSpeedMultiplier = (v * 20f).roundToInt() / 20f) } },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(
                            thumbColor = AntiqueGoldBright,
                            activeTrackColor = AntiqueGold,
                            inactiveTrackColor = ObsidianCardBorder
                        ),
                        modifier = Modifier.testTag("settings_animation_speed_slider")
                    )
                }

                DurationSliderRow("Animación de carta jugada", settings.cardAnimMs, 200L..1200L) { v ->
                    onUpdate { it.copy(cardAnimMs = v) }
                }
                DurationSliderRow("Velocidad de reparto (por carta)", settings.dealCardMs, 100L..700L) { v ->
                    onUpdate { it.copy(dealCardMs = v) }
                }
                DurationSliderRow("Pausa Bot Fácil", settings.botEasyDelayMs, 400L..3500L) { v ->
                    onUpdate { it.copy(botEasyDelayMs = v) }
                }
                DurationSliderRow("Pausa Bot Medio", settings.botMediumDelayMs, 450L..3500L) { v ->
                    onUpdate { it.copy(botMediumDelayMs = v) }
                }
                DurationSliderRow("Pausa Bot Experto", settings.botExpertDelayMs, 500L..3500L) { v ->
                    onUpdate { it.copy(botExpertDelayMs = v) }
                }
                DurationSliderRow("Duración de avisos en pantalla", settings.hudMessageMs, 2000L..10000L) { v ->
                    onUpdate { it.copy(hudMessageMs = v) }
                }
                DurationSliderRow("Presentación de habilidades", settings.skillIntroMs, 1000L..4500L) { v ->
                    onUpdate { it.copy(skillIntroMs = v) }
                }
                DurationSliderRow("Animación de castigo (+2 / daño)", settings.penaltyAnimMs, 350L..1800L) { v ->
                    onUpdate { it.copy(penaltyAnimMs = v) }
                }
                DurationSliderRow("Cambio de color (carta negra)", settings.colorChangeMs, 400L..2200L) { v ->
                    onUpdate { it.copy(colorChangeMs = v) }
                }
                DurationSliderRow("Efecto Pierde Turno", settings.skipTurnMs, 450L..2400L) { v ->
                    onUpdate { it.copy(skipTurnMs = v) }
                }
                DurationSliderRow("Animación de robo de carta", settings.drawCardMs, 220L..1200L) { v ->
                    onUpdate { it.copy(drawCardMs = v) }
                }
                DurationSliderRow("Efectos especiales y Ruleta", settings.specialSkillAnimMs, 700L..3000L) { v ->
                    onUpdate { it.copy(specialSkillAnimMs = v) }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRequestReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_reset_footer_button"),
                border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneCrimson.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ArcaneCrimson),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Restablecer valores predeterminados", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SkillCustomizationTab(
    overrides: Map<Int, SkillOverride>,
    onEdit: (SkillSlot) -> Unit,
    onPreview: (SkillSlot) -> Unit,
    onClearOverride: (Int) -> Unit
) {
    val officialSkills = remember { SkillLibrary.officialSlots().filter { !it.isReserved } }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "${SkillLibrary.IMPLEMENTED_COUNT} habilidades implementadas · ${SkillLibrary.RESERVED_COUNT} espacios reservados. Edita descripciones, duración en turnos o presentación para futuras partidas.",
                color = MutedAsh,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        items(officialSkills, key = { it.slotNumber }) { baseSlot ->
            val ov = overrides[baseSlot.slotNumber]
            val slot = baseSlot.skillId?.let { SkillLibrary.byId(it, overrides) } ?: baseSlot
            val isCustomized = ov != null
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.dp,
                        color = if (isCustomized) AntiqueGoldBright else ObsidianCardBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onEdit(baseSlot) },
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isCustomized) AntiqueGold.copy(alpha = 0.25f) else ObsidianElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${slot.slotNumber}",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                slot.name,
                                color = ParchmentText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isCustomized) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    color = AntiqueGold.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        "EDITADA",
                                        color = AntiqueGoldBright,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            slot.effectSummary,
                            color = MutedAsh,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val customRulesSummary = baseSlot.skillId?.let { SkillConfigSchema.summarizeOverride(it, ov) }
                        Text(
                            customRulesSummary ?: ("Duración: ${slot.durationLabel}" + (ov?.introMs?.let { " · Presentación: ${"%.1f".format(it / 1000f)} s" } ?: "")),
                            color = if (customRulesSummary != null) ArcaneShield else AntiqueGold,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onPreview(slot) },
                        modifier = Modifier.testTag("settings_preview_${slot.slotNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Ver demostración de ${slot.name}",
                            tint = ArcaneShield
                        )
                    }
                    if (isCustomized) {
                        IconButton(onClick = { onClearOverride(baseSlot.slotNumber) }) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Restaurar habilidad", tint = MutedAsh)
                        }
                    }
                    Icon(Icons.Default.Edit, contentDescription = "Editar habilidad", tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SkillEditDialog(
    slot: SkillSlot,
    currentOverride: SkillOverride?,
    onDismiss: () -> Unit,
    onSave: (SkillOverride) -> Unit,
    onResetSkill: () -> Unit
) {
    val fields = remember(slot.skillId) {
        slot.skillId?.let { SkillConfigSchema.fieldsFor(it) }.orEmpty()
    }
    var description by remember(slot.slotNumber) { mutableStateOf(currentOverride?.description ?: slot.description) }
    var effectSummary by remember(slot.slotNumber) { mutableStateOf(currentOverride?.effectSummary ?: slot.effectSummary) }
    var draftOverride by remember(slot.slotNumber) { mutableStateOf(currentOverride ?: SkillOverride()) }
    var introMs by remember(slot.slotNumber) { mutableFloatStateOf((currentOverride?.introMs ?: 2200L).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = AntiqueGoldBright,
        textContentColor = ParchmentText,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Configurar: ${slot.name}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "Ajusta las reglas reales de esta habilidad (o pulsa Oficial para restaurar).",
                    color = MutedAsh,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fields.isNotEmpty()) {
                    Text(
                        "REGLAS DE LA HABILIDAD",
                        color = AntiqueGoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    fields.forEach { field ->
                        when (field) {
                            is SkillConfigField.IntField -> {
                                val currentVal = SkillConfigSchema.readInt(draftOverride, field)
                                val isCustom = currentVal != field.defaultValue
                                Surface(
                                    color = ObsidianSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isCustom) ArcaneShield.copy(alpha = 0.7f) else ObsidianCardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                field.label,
                                                color = ParchmentText,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                "$currentVal ${field.unitSuffix}".trim(),
                                                color = if (isCustom) ArcaneShield else AntiqueGoldBright,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Text(field.helper, color = MutedAsh, fontSize = 11.sp)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val next = (currentVal - 1).coerceAtLeast(field.minValue)
                                                    draftOverride = SkillConfigSchema.applyInt(
                                                        draftOverride,
                                                        field.key,
                                                        next.takeIf { it != field.defaultValue }
                                                    )
                                                },
                                                enabled = currentVal > field.minValue,
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("skill_cfg_dec_${field.key.name.lowercase()}")
                                            ) {
                                                Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Slider(
                                                value = currentVal.toFloat(),
                                                onValueChange = { v ->
                                                    val next = kotlin.math.round(v).toInt().coerceIn(field.minValue, field.maxValue)
                                                    draftOverride = SkillConfigSchema.applyInt(
                                                        draftOverride,
                                                        field.key,
                                                        next.takeIf { it != field.defaultValue }
                                                    )
                                                },
                                                valueRange = field.minValue.toFloat()..field.maxValue.toFloat(),
                                                steps = (field.maxValue - field.minValue - 1).coerceAtLeast(0),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = if (isCustom) ArcaneShield else AntiqueGoldBright,
                                                    activeTrackColor = if (isCustom) ArcaneShield else AntiqueGold
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    val next = (currentVal + 1).coerceAtMost(field.maxValue)
                                                    draftOverride = SkillConfigSchema.applyInt(
                                                        draftOverride,
                                                        field.key,
                                                        next.takeIf { it != field.defaultValue }
                                                    )
                                                },
                                                enabled = currentVal < field.maxValue,
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("skill_cfg_inc_${field.key.name.lowercase()}")
                                            ) {
                                                Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            is SkillConfigField.BoolField -> {
                                val checked = SkillConfigSchema.readBool(draftOverride, field)
                                val isCustom = checked != field.defaultValue
                                Surface(
                                    color = ObsidianSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isCustom) ArcaneShield.copy(alpha = 0.7f) else ObsidianCardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(field.label, color = ParchmentText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Text(field.helper, color = MutedAsh, fontSize = 11.sp)
                                        }
                                        Switch(
                                            checked = checked,
                                            onCheckedChange = { next ->
                                                draftOverride = SkillConfigSchema.applyBool(
                                                    draftOverride,
                                                    field.key,
                                                    next.takeIf { it != field.defaultValue }
                                                )
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = ObsidianNight,
                                                checkedTrackColor = ArcaneShield
                                            ),
                                            modifier = Modifier.testTag("skill_cfg_toggle_${field.key.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = ObsidianCardBorder, modifier = Modifier.padding(vertical = 2.dp))
                }

                Text(
                    "PRESENTACIÓN Y TEXTOS",
                    color = AntiqueGoldBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tiempo de presentación", color = MutedAsh, fontSize = 12.sp)
                        Text("${"%.1f".format(introMs / 1000f)} s", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Slider(
                        value = introMs,
                        onValueChange = { introMs = it },
                        valueRange = 1000f..5000f,
                        colors = SliderDefaults.colors(
                            thumbColor = AntiqueGoldBright,
                            activeTrackColor = AntiqueGold
                        )
                    )
                }
                OutlinedTextField(
                    value = effectSummary,
                    onValueChange = { effectSummary = it },
                    label = { Text("Resumen corto del efecto") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AntiqueGoldBright,
                        focusedLabelColor = AntiqueGoldBright,
                        focusedTextColor = ParchmentText,
                        unfocusedTextColor = ParchmentText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AntiqueGoldBright,
                        focusedLabelColor = AntiqueGoldBright,
                        focusedTextColor = ParchmentText,
                        unfocusedTextColor = ParchmentText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val saved = draftOverride.copy(
                        description = description.trim().takeIf { it.isNotBlank() && it != slot.description },
                        effectSummary = effectSummary.trim().takeIf { it.isNotBlank() && it != slot.effectSummary },
                        introMs = introMs.toLong().takeIf { it != 2200L || currentOverride?.introMs != null }
                    )
                    if (SkillConfigSchema.isEmpty(saved)) onResetSkill() else onSave(saved)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold),
                modifier = Modifier.heightIn(min = 48.dp).testTag("skill_cfg_save")
            ) {
                Text("Guardar", color = ObsidianNight, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (currentOverride != null) {
                    TextButton(
                        onClick = onResetSkill,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("skill_cfg_reset")
                    ) {
                        Text("Oficial", color = ArcaneCrimson)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancelar", color = MutedAsh)
                }
            }
        }
    )
}

@Composable
private fun SettingsCardHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianCardBorder, RoundedCornerShape(18.dp)),
        color = ObsidianSurface,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    color = AntiqueGoldBright,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = MutedAsh, fontSize = 12.sp)
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = ObsidianCardBorder
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = ParchmentText, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Text(subtitle, color = MutedAsh, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianNight,
                checkedTrackColor = AntiqueGoldBright
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) AntiqueGoldBright else AntiqueGold.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        color = if (selected) AntiqueGold.copy(alpha = 0.24f) else ObsidianElevated,
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
            Text(
                label,
                color = if (selected) AntiqueGoldBright else MutedAsh,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = if (enabled) ParchmentText else MutedAsh, fontSize = 13.sp)
            Text(
                "${(value * 100f).roundToInt()}%",
                color = if (enabled) AntiqueGoldBright else MutedAsh,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = AntiqueGoldBright,
                activeTrackColor = AntiqueGold,
                inactiveTrackColor = ObsidianElevated
            )
        )
    }
}

@Composable
private fun DurationSliderRow(
    label: String,
    valueMs: Long,
    range: LongRange,
    onChange: (Long) -> Unit
) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = ParchmentText, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            Text(
                "${"%.2f".format(valueMs / 1000f)} s",
                color = AntiqueGoldBright,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Slider(
            value = valueMs.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
            onValueChange = { onChange(it.roundToInt().toLong()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = AntiqueGoldBright,
                activeTrackColor = AntiqueGold,
                inactiveTrackColor = ObsidianElevated
            )
        )
    }
}
