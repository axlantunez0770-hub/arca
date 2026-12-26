package com.example.arcana.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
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
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.GameSettings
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
            // Section Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTabChip(
                    label = "Ritmo y Audio",
                    icon = Icons.Default.Speed,
                    selected = activeTab == 0,
                    modifier = Modifier.weight(1f).testTag("settings_tab_timing"),
                    onClick = { activeTab = 0 }
                )
                SettingsTabChip(
                    label = "Habilidades (${SkillLibrary.IMPLEMENTED_COUNT})",
                    icon = Icons.Default.AutoAwesome,
                    selected = activeTab == 1,
                    modifier = Modifier.weight(1f).testTag("settings_tab_skills"),
                    onClick = { activeTab = 1 }
                )
            }

            if (activeTab == 0) {
                TimingAndAudioTab(
                    settings = settings,
                    onUpdate = { viewModel.updateGameSettings(it) },
                    onToggleMute = { viewModel.toggleMute() },
                    onToggleAnimations = { viewModel.setAnimationsEnabled(it) },
                    onMasterChange = { viewModel.setMasterVolume(it) },
                    onSfxChange = { viewModel.setSfxVolume(it) },
                    onMusicChange = { viewModel.setMusicVolume(it) },
                    onRequestReset = { showResetConfirm = true }
                )
            } else {
                SkillCustomizationTab(
                    overrides = settings.skillOverrides,
                    onEdit = { editingSkill = it },
                    onClearOverride = { viewModel.clearSkillOverride(it) }
                )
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
                Text("¿Restablecer todas las velocidades, volúmenes y personalizaciones de habilidades a los valores predeterminados?")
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = contentColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimingAndAudioTab(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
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
            }
        }

        item {
            SettingsCardHeader(
                title = "VELOCIDADES Y DURACIONES",
                subtitle = "Cada ajuste modifica en tiempo real las animaciones, repartos y pausas de partida.",
                icon = Icons.Default.Timer
            ) {
                // Quick presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetPill("Rápido", Modifier.weight(1f)) {
                        onUpdate {
                            it.copy(
                                cardAnimMs = 300L, dealCardMs = 150L, botDelayMs = 700L,
                                botEasyDelayMs = 550L, botMediumDelayMs = 700L, botExpertDelayMs = 900L,
                                hudMessageMs = 3200L, skillIntroMs = 1300L, penaltyAnimMs = 480L,
                                colorChangeMs = 600L, skipTurnMs = 700L, drawCardMs = 280L,
                                specialSkillAnimMs = 900L
                            )
                        }
                    }
                    PresetPill("Normal", Modifier.weight(1f)) {
                        onUpdate {
                            it.copy(
                                cardAnimMs = 520L, dealCardMs = 260L, botDelayMs = 1350L,
                                botEasyDelayMs = 1050L, botMediumDelayMs = 1350L, botExpertDelayMs = 1650L,
                                hudMessageMs = 5000L, skillIntroMs = 2200L, penaltyAnimMs = 780L,
                                colorChangeMs = 950L, skipTurnMs = 1100L, drawCardMs = 480L,
                                specialSkillAnimMs = 1500L
                            )
                        }
                    }
                    PresetPill("Cinemático", Modifier.weight(1f)) {
                        onUpdate {
                            it.copy(
                                cardAnimMs = 820L, dealCardMs = 420L, botDelayMs = 2100L,
                                botEasyDelayMs = 1750L, botMediumDelayMs = 2100L, botExpertDelayMs = 2500L,
                                hudMessageMs = 7200L, skillIntroMs = 3400L, penaltyAnimMs = 1200L,
                                colorChangeMs = 1400L, skipTurnMs = 1600L, drawCardMs = 760L,
                                specialSkillAnimMs = 2400L
                            )
                        }
                    }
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
                        Text(
                            "Duración: ${slot.durationLabel}" + (ov?.introMs?.let { " · Presentación: ${"%.1f".format(it / 1000f)} s" } ?: ""),
                            color = AntiqueGold,
                            fontSize = 11.sp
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
    var description by remember(slot.slotNumber) { mutableStateOf(currentOverride?.description ?: slot.description) }
    var effectSummary by remember(slot.slotNumber) { mutableStateOf(currentOverride?.effectSummary ?: slot.effectSummary) }
    val supportsCounter = slot.skillId?.let { SkillLibrary.isCounterBased(it) } == true
    var customTurns by remember(slot.slotNumber) {
        mutableStateOf(currentOverride?.customDurationTurns?.toString().orEmpty())
    }
    var introMs by remember(slot.slotNumber) { mutableFloatStateOf((currentOverride?.introMs ?: 2200L).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = AntiqueGoldBright,
        textContentColor = ParchmentText,
        title = {
            Text("Personalizar: ${slot.name}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AntiqueGoldBright,
                        focusedLabelColor = AntiqueGoldBright,
                        focusedTextColor = ParchmentText,
                        unfocusedTextColor = ParchmentText
                    )
                )
                AnimatedVisibility(visible = supportsCounter) {
                    OutlinedTextField(
                        value = customTurns,
                        onValueChange = { txt -> customTurns = txt.filter { it.isDigit() }.take(2) },
                        label = { Text("Duración en turnos (vacío = oficial)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AntiqueGoldBright,
                            focusedLabelColor = AntiqueGoldBright,
                            focusedTextColor = ParchmentText,
                            unfocusedTextColor = ParchmentText
                        )
                    )
                }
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val turnsInt = customTurns.toIntOrNull()?.takeIf { it in 1..40 }
                    onSave(
                        SkillOverride(
                            description = description.trim().takeIf { it.isNotBlank() && it != slot.description },
                            effectSummary = effectSummary.trim().takeIf { it.isNotBlank() && it != slot.effectSummary },
                            customDurationTurns = if (supportsCounter) turnsInt else null,
                            introMs = introMs.toLong()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold)
            ) {
                Text("Guardar", color = ObsidianNight, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (currentOverride != null) {
                    TextButton(onClick = onResetSkill) {
                        Text("Oficial", color = ArcaneCrimson)
                    }
                }
                TextButton(onClick = onDismiss) {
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
private fun PresetPill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, AntiqueGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = ObsidianElevated,
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Text(label, color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
