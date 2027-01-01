package com.example.arcana.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.SelectionOrigin
import com.example.arcana.data.*
import com.example.arcana.engine.SkillSelectorEngine
import com.example.arcana.ui.components.*
import com.example.ui.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SetupMatchScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val (dealt, remaining) = DeckFactory.verifyDistribution(uiState.setupPlayers.size)
    var editingCharacterPlayerId by remember { mutableStateOf<String?>(null) }

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "CONFIGURAR PARTIDA",
                subtitle = "En Casa · ${uiState.setupPlayers.size} jugadores · $dealt repartidas / $remaining mazo",
                onBack = { viewModel.goBack() },
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(1.4.dp, AntiqueGold.copy(alpha = 0.72f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "ARMADO RÁPIDO CON DADO",
                                    color = AntiqueGoldBright,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = "3–8 jug. · Mantiene personas · Bots Experto · 16 habilidades al azar",
                                    color = MutedAsh,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp
                                )
                            }
                            Button(
                                onClick = { viewModel.randomizeSetupQuickMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_random_match_button")
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = "Partida aleatoria", modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("DADO", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                items(uiState.setupPlayers.indices.toList(), key = { uiState.setupPlayers[it].id }) { idx ->
                    val player = uiState.setupPlayers[idx]
                    val isStarter = idx == uiState.setupStartingPlayerIndex
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.2.dp, if (isStarter) AntiqueGoldBright else ObsidianCardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val resolvedChar = remember(player.characterId, idx) {
                                    ArcanaCharacters.resolve(player.characterId, idx)
                                }
                                CharacterPortraitBox(
                                    character = resolvedChar,
                                    selected = true,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { editingCharacterPlayerId = player.id }
                                        .testTag("setup_avatar_picker_$idx")
                                )
                                OutlinedTextField(
                                    value = player.name,
                                    onValueChange = { viewModel.updateSetupPlayer(player.id, it, player.type, player.difficulty) },
                                    label = { Text("Jugador ${idx + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.randomizeSetupCharacter(player.id) },
                                    modifier = Modifier.testTag("randomize_name_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = "Nombre y personaje aleatorio",
                                        tint = AntiqueGold
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.setSetupStartingPlayer(idx) },
                                    modifier = Modifier.testTag("starter_$idx")
                                ) {
                                    Icon(
                                        imageVector = if (isStarter) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Jugador inicial",
                                        tint = if (isStarter) AntiqueGoldBright else MutedAsh
                                    )
                                }
                                if (uiState.setupPlayers.size > 2) {
                                    IconButton(onClick = { viewModel.removeSetupPlayer(player.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar", tint = ArcaneCrimson)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = player.type == PlayerType.HUMAN,
                                    onClick = { viewModel.updateSetupPlayer(player.id, player.name, PlayerType.HUMAN, player.difficulty) },
                                    label = { Text("Persona") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, null, modifier = Modifier.size(16.dp)) }
                                )
                                FilterChip(
                                    selected = player.type == PlayerType.BOT,
                                    onClick = { viewModel.updateSetupPlayer(player.id, player.name, PlayerType.BOT, player.difficulty) },
                                    label = { Text("Bot") },
                                    leadingIcon = { Icon(Icons.Rounded.SmartToy, null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            if (player.type == PlayerType.BOT) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BotDifficulty.entries.forEach { diff ->
                                        FilterChip(
                                            selected = player.difficulty == diff,
                                            onClick = { viewModel.updateSetupPlayer(player.id, player.name, PlayerType.BOT, diff) },
                                            label = { Text(diff.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    if (uiState.setupPlayers.size < 8) {
                        OutlinedButton(
                            onClick = { viewModel.addSetupPlayer() },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_player_button"),
                            border = BorderStroke(1.dp, AntiqueGold)
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = AntiqueGoldBright)
                            Spacer(Modifier.width(6.dp))
                            Text("AGREGAR PARTICIPANTE (${uiState.setupPlayers.size}/8)", color = AntiqueGoldBright)
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianCardBorder)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("DIRECCIÓN DE JUEGO", style = MaterialTheme.typography.labelLarge, color = AntiqueGold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = uiState.setupDirection == TurnDirection.CLOCKWISE,
                                    onClick = { viewModel.setSetupDirection(TurnDirection.CLOCKWISE) },
                                    label = { Text("Horaria") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = uiState.setupDirection == TurnDirection.COUNTER_CLOCKWISE,
                                    onClick = { viewModel.setSetupDirection(TurnDirection.COUNTER_CLOCKWISE) },
                                    label = { Text("Antihoraria") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateLeft, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Confirmación manual de turno", color = ParchmentText, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                Switch(
                                    checked = uiState.setupManualEndTurn,
                                    onCheckedChange = { viewModel.setSetupManualEndTurn(it) }
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = ObsidianElevated,
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.confirmedMatchSkills.size == 16)
                            "16 habilidades confirmadas. Lista para repartir ${DeckFactory.CARDS_PER_PLAYER} cartas a cada jugador."
                        else
                            "Antes de repartir debes seleccionar y confirmar las 16 habilidades.",
                        color = MutedAsh,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (uiState.confirmedMatchSkills.size == 16) {
                        Button(
                            onClick = { viewModel.launchEnCasaGame() },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("quick_launch_match_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text("REPARTIR Y JUGAR (${uiState.setupPlayers.size} JUG.)", fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.openSkillSelection(SelectionOrigin.EN_CASA) },
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("go_to_skill_selection")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("REVISAR / CAMBIAR 16 HABILIDADES", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.openSkillSelection(SelectionOrigin.EN_CASA) },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("go_to_skill_selection")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null)
                            Spacer(Modifier.width(8.dp))
                            Text("SELECCIONAR 16 HABILIDADES", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    editingCharacterPlayerId?.let { targetId ->
        val idx = uiState.setupPlayers.indexOfFirst { it.id == targetId }
        val targetPlayer = uiState.setupPlayers.getOrNull(idx)
        if (targetPlayer != null) {
            val occupied = remember(uiState.setupPlayers) {
                uiState.setupPlayers.mapIndexed { pIdx, p ->
                    val chId = ArcanaCharacters.resolve(p.characterId, pIdx).id
                    chId to OccupiedCharacterInfo(
                        holderId = p.id,
                        holderName = p.name,
                        isBot = p.type == PlayerType.BOT
                    )
                }.toMap()
            }
            CharacterPickerDialog(
                targetPlayerId = targetPlayer.id,
                currentParticipantName = targetPlayer.name,
                currentCharacterId = targetPlayer.characterId,
                fallbackSeatIndex = idx.coerceAtLeast(0),
                occupiedByCharacterId = occupied,
                onSelectCharacter = { ch, updatedName ->
                    viewModel.selectSetupCharacter(targetPlayer.id, ch.id, updatedName)
                },
                onRandomize = {
                    viewModel.randomizeSetupCharacter(targetPlayer.id)
                },
                favoriteCharacterIds = uiState.gameSettings.favoriteCharacterIds.toSet(),
                onToggleFavorite = { charId -> viewModel.toggleFavoriteCharacter(charId) },
                subtitleNote = "Cambio temporal solo para En Casa · No afecta tu skin Online ni se guarda al cerrar la app.",
                onDismiss = { editingCharacterPlayerId = null }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SkillLibraryScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val enabledCount = uiState.skills.count { !it.isReserved && it.enabled }
    val canPick = SkillSelectorEngine.canRandomize(uiState.skills)
    var inspectedSkill by remember { mutableStateOf<SkillSlot?>(null) }
    var previewSkill by remember { mutableStateOf<SkillSlot?>(null) }

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "BIBLIOTECA (${SkillLibrary.TOTAL_SLOTS})",
                subtitle = "$enabledCount habilitadas · ${SkillLibrary.IMPLEMENTED_COUNT} impl. / ${SkillLibrary.RESERVED_COUNT} reserv. · Conf: ${uiState.confirmedMatchSkills.size}/16",
                onBack = { viewModel.goBack() },
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() }
            )

            // Action Buttons Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.startRandomizationCeremony() },
                        enabled = canPick,
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("skill_random_button")
                    ) {
                        Icon(Icons.Rounded.Casino, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ALEATORIA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { viewModel.startManualSelection() },
                        enabled = canPick,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("skill_manual_button")
                    ) {
                        Icon(Icons.Rounded.Swipe, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("MANUAL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                if (!canPick) {
                    Text(
                        "Sorteo bloqueado: necesitas al menos 16 habilidades habilitadas ($enabledCount/16).",
                        color = ArcaneCrimson,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.toggleSelected16Sheet(true) },
                        enabled = uiState.confirmedMatchSkills.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("view_selected_16_button")
                    ) {
                        Text(stringResource(R.string.skills_view_selected), fontSize = 11.sp, color = AntiqueGoldBright)
                    }
                    if (uiState.confirmedMatchSkills.size == 16) {
                        Button(
                            onClick = { viewModel.confirmSelectionAndProceed() },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                            modifier = Modifier.height(48.dp).testTag("start_with_confirmed_16")
                        ) {
                            Text(
                                if (uiState.selectionOrigin == SelectionOrigin.SOLO_TOOL) "APLICAR" else "REPARTIR",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 32-Slot List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(uiState.skills, key = { it.slotNumber }) { slot ->
                    val isSelectedIn16 = slot.slotNumber in uiState.confirmedMatchSkills
                    val theme = skillVisualTheme(slot.skillId)
                    val accent = if (slot.isReserved) MutedAsh.copy(alpha = 0.4f) else theme.primary
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (slot.isReserved) ObsidianNight else ObsidianSurface,
                        border = BorderStroke(
                            width = if (isSelectedIn16) 1.5.dp else 1.dp,
                            color = if (isSelectedIn16) AntiqueGoldBright else accent.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.combinedClickable(
                            onClick = { if (!slot.isReserved) inspectedSkill = slot },
                            onLongClick = { if (!slot.isReserved) inspectedSkill = slot }
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (slot.skillId != null) {
                                ArcanaSkillEmblem(skillId = slot.skillId, size = 44.dp)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ObsidianElevated)
                                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = skillIconFor(slot.symbolKey),
                                        contentDescription = slot.name,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${slot.slotNumber.toString().padStart(2, '0')} · ${slot.name}",
                                    color = if (slot.isReserved) MutedAsh else ParchmentText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = if (slot.isReserved) "Espacio reservado vacío"
                                    else "${slot.confirmedColor?.label ?: "Sin color fijo"} · ${slot.durationLabel}${if (slot.hasColorChange) " · Cambio color" else ""}",
                                    color = MutedAsh,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = { previewSkill = slot },
                                modifier = Modifier.testTag("library_preview_${slot.slotNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = if (slot.isReserved) "Ver estado pendiente de ${slot.name}" else "Ver demostración de ${slot.name}",
                                    tint = if (slot.isReserved) MutedAsh else ArcaneShield,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (!slot.isReserved) {
                                Switch(
                                    checked = slot.enabled,
                                    onCheckedChange = { viewModel.toggleSkillEnabled(slot.slotNumber) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedSkill?.let {
        SkillDetailDialog(
            skill = it,
            onPreview = { previewSkill = it },
            onDismiss = { inspectedSkill = null }
        )
    }
    previewSkill?.let {
        SkillPreviewOverlay(
            skill = it,
            gameSettings = uiState.gameSettings,
            overrides = uiState.gameSettings.skillOverrides,
            skillAudio = viewModel.audio.skillAudio,
            onDismiss = { previewSkill = null }
        )
    }
    if (uiState.showSelected16Sheet) {
        Selected16Dialog(uiState.skills, uiState.confirmedMatchSkills) { viewModel.toggleSelected16Sheet(false) }
    }
}

@Composable
fun RandomizationCeremonyScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val previewBg = if (LocalInspectionMode.current) painterResource(R.drawable.img_ritual_altar) else null
    val revealedCount = uiState.ceremonyRevealedCount
    val currentSlotNum = if (revealedCount in 1..uiState.ceremonySkills.size) {
        uiState.ceremonySkills[revealedCount - 1]
    } else null
    val currentSkill = currentSlotNum?.let { n -> uiState.skills.find { it.slotNumber == n } }

    val pulse = rememberInfiniteTransition(label = "ceremony_pulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "glow_alpha"
    )

    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        AsyncImage(
            model = R.drawable.img_ritual_altar,
            contentDescription = stringResource(R.string.desc_ritual_bg),
            placeholder = previewBg,
            error = previewBg,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.55f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xAA0A0710), Color(0x880A0710), Color(0xDD0A0710))))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header with logo + counter 01/16 + OMITIR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ARCANA", style = MaterialTheme.typography.titleLarge, color = AntiqueGoldBright)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${revealedCount.toString().padStart(2, '0')}/16",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AntiqueGoldBright
                )
                Spacer(Modifier.width(12.dp))
                if (!uiState.ceremonyCompleted) {
                    TextButton(
                        onClick = { viewModel.skipCeremony() },
                        modifier = Modifier.testTag("ceremony_skip_button")
                    ) {
                        Text("OMITIR", color = ParchmentText, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Center Reveal Stage (never leaks future order!)
            if (uiState.ceremonyCompleted) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.skills_invoked_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = AntiqueGoldBright.copy(alpha = glowAlpha),
                        textAlign = TextAlign.Center
                    )
                    // Glowing 4x4 grid of the 16 summoned skills
                    val summoned = uiState.ceremonySkills.mapNotNull { n -> uiState.skills.find { it.slotNumber == n } }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        summoned.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { s ->
                                    Column(
                                        modifier = Modifier
                                            .width(76.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ObsidianElevated.copy(alpha = 0.92f))
                                            .border(1.5.dp, AntiqueGoldBright.copy(alpha = glowAlpha), RoundedCornerShape(10.dp))
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (s.skillId != null) {
                                            ArcanaSkillEmblem(skillId = s.skillId, size = 34.dp)
                                        } else {
                                            Icon(
                                                skillIconFor(s.symbolKey),
                                                null,
                                                tint = cardColorAccent(s.confirmedColor),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Text(
                                            s.name,
                                            color = ParchmentText,
                                            fontSize = 8.5.sp,
                                            lineHeight = 10.sp,
                                            maxLines = 2,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (currentSkill != null) {
                // True circular chain roulette: ZERO duplicate icons, seamless wrap from last -> first,
                // unbiased landing position strictly matching the real random skill chosen by SkillSelectorEngine.
                val ringData = remember(revealedCount, currentSkill.slotNumber) {
                    val rng = kotlin.random.Random(System.nanoTime() xor (revealedCount * 7919L))
                    val eligibleDistinct = uiState.skills
                        .filter { !it.isReserved && it.enabled && it.skillId != null }
                        .mapNotNull { it.skillId }
                        .distinct()
                    val pool = if (eligibleDistinct.size >= 8) eligibleDistinct else SkillId.entries.toList()
                    val shuffledUnique = pool.shuffled(rng).toMutableList()
                    val targetId = currentSkill.skillId
                    if (targetId != null && targetId !in shuffledUnique) {
                        shuffledUnique[rng.nextInt(shuffledUnique.size)] = targetId
                    }
                    val targetIdx = if (targetId != null) {
                        shuffledUnique.indexOf(targetId).coerceAtLeast(0)
                    } else 0
                    val ringSize = shuffledUnique.size.coerceAtLeast(1)
                    val startIdx = rng.nextInt(ringSize)
                    val forwardDist = (targetIdx - startIdx + ringSize) % ringSize
                    // Always spin at least 1 full circular revolution + exact modular offset to land on targetIdx
                    val totalSteps = ringSize + forwardDist + (if (forwardDist < ringSize / 2) ringSize else 0)
                    Triple(shuffledUnique, startIdx, startIdx + totalSteps)
                }
                val ringItems = ringData.first
                val ringSize = ringItems.size.coerceAtLeast(1)
                val startSlot = ringData.second
                val endSlot = ringData.third
                val winningIndexMod = ((endSlot % ringSize) + ringSize) % ringSize

                val scrollPos = remember(revealedCount, currentSkill.slotNumber) { Animatable(startSlot.toFloat()) }
                var rouletteSettled by remember(revealedCount, currentSkill.slotNumber) { mutableStateOf(false) }
                var lockPulse by remember(revealedCount, currentSkill.slotNumber) { mutableIntStateOf(0) }

                LaunchedEffect(revealedCount, currentSkill.slotNumber) {
                    rouletteSettled = false
                    scrollPos.snapTo(startSlot.toFloat())
                    var lastTickedSlot = startSlot - 1
                    scrollPos.animateTo(
                        targetValue = endSlot.toFloat(),
                        animationSpec = tween(
                            durationMillis = 1280,
                            easing = CubicBezierEasing(0.16f, 0.78f, 0.22f, 1.0f)
                        )
                    ) {
                        val crossed = kotlin.math.floor(value + 0.5f).toInt()
                        if (crossed > lastTickedSlot && crossed < endSlot) {
                            lastTickedSlot = crossed
                            viewModel.audio.skillAudio.playRouletteTick(crossed)
                        }
                    }
                    rouletteSettled = true
                    lockPulse++
                    viewModel.audio.skillAudio.playRouletteLock("ceremony_lock_$revealedCount")
                }

                val theme = skillVisualTheme(currentSkill.skillId)
                val accent = theme.primary
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ObsidianElevated.copy(alpha = 0.94f),
                    border = BorderStroke(2.dp, if (!rouletteSettled) AntiqueGoldBright.copy(alpha = 0.75f) else accent),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Continuous circular chain emblem viewport (wraps seamlessly last -> first)
                        val itemStrideDp = 86.dp
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (rouletteSettled) {
                                SkillThematicAnimation(skillId = currentSkill.skillId, modifier = Modifier.size(126.dp))
                            }
                            // Center landing ring framing the winning emblem
                            Box(
                                modifier = Modifier
                                    .size(98.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (rouletteSettled) 2.5.dp else 1.4.dp,
                                        color = if (rouletteSettled) accent else AntiqueGoldBright.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                            )
                            val posPx = scrollPos.value
                            val centerSlot = kotlin.math.round(posPx).toInt()
                            for (virtualIdx in (centerSlot - 2)..(centerSlot + 2)) {
                                val modIdx = ((virtualIdx % ringSize) + ringSize) % ringSize
                                val dist = virtualIdx - posPx
                                val absDist = kotlin.math.abs(dist)
                                val alphaVal = (1f - absDist * 0.42f).coerceIn(0f, 1f)
                                val scaleVal = (1.04f - absDist * 0.22f).coerceIn(0.62f, 1.08f)
                                val itemSkill = ringItems[modIdx]
                                val isWinnerAtRest = rouletteSettled && virtualIdx == endSlot && modIdx == winningIndexMod
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        translationX = dist * itemStrideDp.toPx()
                                        alpha = if (rouletteSettled && !isWinnerAtRest) 0.14f else alphaVal
                                        scaleX = if (isWinnerAtRest) 1.08f else scaleVal
                                        scaleY = if (isWinnerAtRest) 1.08f else scaleVal
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    ArcanaSkillEmblem(
                                        skillId = itemSkill,
                                        size = 80.dp,
                                        pulseTrigger = if (isWinnerAtRest) lockPulse else 0
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (!rouletteSettled) "SELECCIONANDO…" else currentSkill.name.uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (!rouletteSettled) AntiqueGoldBright.copy(alpha = 0.85f) else AntiqueGoldBright,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = AntiqueGoldBright)
                    Text("Invocando las 16 habilidades del grimorio…", color = ParchmentText)
                }
            }

            // Bottom Progressive Slots / Continue Button
            if (uiState.ceremonyCompleted) {
                Button(
                    onClick = { viewModel.confirmSelectionAndProceed() },
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(54.dp).testTag("ceremony_continue_button")
                ) {
                    Text(stringResource(R.string.action_continue), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(16) { idx ->
                        val lit = idx < revealedCount
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (lit) AntiqueGoldBright else ObsidianCardBorder)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ManualSwipeSelectionScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val manual = uiState.manualSelection ?: return
    val current = manual.currentSkill
    var offsetX by remember(current?.slotNumber) { mutableFloatStateOf(0f) }
    var gestureHandled by remember(current?.slotNumber) { mutableStateOf(false) }
    val animOffsetX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "swipe_x"
    )
    val threshold = 160f

    ArcanaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            ArcanaTopBar(
                title = "SELECCIÓN MANUAL",
                subtitle = "Aceptadas: ${manual.acceptedSlots.size}/16 · Plazas: ${manual.remainingSlotsNeeded} · Pendientes: ${manual.remainingToReview}",
                onBack = { viewModel.goBack() },
                actions = {
                    TextButton(onClick = { viewModel.toggleSelected16Sheet(true) }) {
                        Text("VER (${manual.acceptedSlots.size})", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                    }
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (manual.isComplete || current == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(Icons.Rounded.Verified, null, tint = ArcaneShield, modifier = Modifier.size(64.dp))
                        Text("16 HABILIDADES SELECCIONADAS", style = MaterialTheme.typography.headlineMedium, color = AntiqueGoldBright, textAlign = TextAlign.Center)
                        Button(
                            onClick = { viewModel.confirmSelectionAndProceed() },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp).height(52.dp).testTag("manual_confirm_16")
                        ) {
                            Text("CONFIRMAR Y CONTINUAR", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    val (bgTop, bgBot) = cardColorPair(current.confirmedColor)
                    val contentTint = if (current.confirmedColor == CardColor.AMARILLO) Color(0xFF1F1605) else ParchmentText
                    val acceptAlpha = (animOffsetX / threshold).coerceIn(0f, 1f)
                    val rejectAlpha = (-animOffsetX / threshold).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(animOffsetX.roundToInt(), 0) }
                            .rotate((animOffsetX / 24f).coerceIn(-16f, 16f))
                            .graphicsLayer { alpha = (1f - (abs(animOffsetX) / 900f)).coerceIn(0.65f, 1f) }
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .height(420.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
                            .border(2.dp, AntiqueGold, RoundedCornerShape(24.dp))
                            .pointerInput(current.slotNumber) {
                                var totalDx = 0f
                                var totalDy = 0f
                                detectDragGestures(
                                    onDragStart = {
                                        totalDx = 0f
                                        totalDy = 0f
                                        gestureHandled = false
                                    },
                                    onDrag = { change, dragAmount ->
                                        totalDx += dragAmount.x
                                        totalDy += dragAmount.y
                                        // Distinguish horizontal swipe vs vertical scroll
                                        if (abs(totalDx) > abs(totalDy) * 1.15f) {
                                            change.consume()
                                            offsetX = totalDx
                                        }
                                    },
                                    onDragEnd = {
                                        if (!gestureHandled && abs(offsetX) >= threshold) {
                                            gestureHandled = true
                                            val accept = offsetX > 0
                                            offsetX = 0f
                                            viewModel.manualSwipeDecide(accept)
                                        } else {
                                            offsetX = 0f
                                        }
                                    },
                                    onDragCancel = { offsetX = 0f }
                                )
                            }
                            .testTag("manual_swipe_card")
                    ) {
                        // Accept green overlay
                        if (acceptAlpha > 0.05f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(18.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1E8F4E).copy(alpha = acceptAlpha))
                                    .border(2.dp, Color.White, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("ACEPTAR", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        // Reject red overlay
                        if (rejectAlpha > 0.05f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(18.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ArcaneCrimson.copy(alpha = rejectAlpha))
                                    .border(2.dp, Color.White, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("RECHAZAR", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        val skillTheme = skillVisualTheme(current.skillId)

                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("#${current.slotNumber} · ${skillTheme.motifLabel}", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(10.dp))
                            var manualPulse by remember(current.slotNumber) { mutableIntStateOf(0) }
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        manualPulse++
                                        current.skillId?.let { viewModel.audio.skillAudio.playSkillPreviewTap(it) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (current.skillId != null) {
                                    ArcanaSkillEmblem(
                                        skillId = current.skillId,
                                        size = 88.dp,
                                        pulseTrigger = manualPulse
                                    )
                                } else {
                                    Icon(skillIconFor(current.symbolKey), null, tint = AntiqueGoldBright, modifier = Modifier.size(48.dp))
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                current.name.uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = contentTint,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                "${current.confirmedColor?.label ?: "Especial Arcano"} · ${current.durationLabel}",
                                color = contentTint.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                current.description,
                                color = contentTint.copy(alpha = 0.94f),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Explicit Buttons: RECHAZAR / DESHACER / AUTOCOMPLETAR / ACEPTAR
            if (!manual.isComplete && current != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { viewModel.manualSwipeDecide(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("manual_reject_button")
                        ) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "RECHAZAR",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedIconButton(
                            onClick = { viewModel.manualSwipeUndo() },
                            enabled = manual.history.isNotEmpty(),
                            modifier = Modifier.testTag("manual_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.action_undo), tint = AntiqueGoldBright)
                        }
                        Button(
                            onClick = { viewModel.manualSwipeDecide(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = CardGreenSurface),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("manual_accept_button")
                        ) {
                            Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "ACEPTAR",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.manualSwipeAutocomplete() },
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manual_autocomplete_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = AntiqueGoldBright, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AUTOCOMPLETAR RESTANTES (${manual.remainingSlotsNeeded})", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (uiState.showSelected16Sheet) {
        Selected16Dialog(
            skills = uiState.skills,
            selectedSlots = manual.acceptedSlots,
            onRemoveSlot = { slot -> viewModel.manualSwipeRemoveAccepted(slot) },
            onDismiss = { viewModel.toggleSelected16Sheet(false) }
        )
    }
}

private enum class CatalogFilter(val label: String) {
    ALL("TODAS"),
    TEMPORAL("TEMPORALES"),
    INSTANT("INSTANTÁNEAS")
}

@Composable
fun SkillCatalogScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    var selectedFilter by remember { mutableStateOf(CatalogFilter.ALL) }
    var inspectedSkill by remember { mutableStateOf<SkillSlot?>(null) }
    var previewSkill by remember { mutableStateOf<SkillSlot?>(null) }

    val implementedSkills = remember(uiState.skills) {
        uiState.skills.filter { !it.isReserved }
    }
    val reservedSlots = remember(uiState.skills) {
        uiState.skills.filter { it.isReserved }
    }
    val temporalCount = remember(implementedSkills) {
        implementedSkills.count { it.skillId != null && SkillLibrary.isCounterBased(it.skillId) }
    }
    val instantCount = remember(implementedSkills, temporalCount) {
        implementedSkills.size - temporalCount
    }
    val visibleSkills = remember(implementedSkills, selectedFilter) {
        when (selectedFilter) {
            CatalogFilter.ALL -> implementedSkills
            CatalogFilter.TEMPORAL -> implementedSkills.filter { it.skillId != null && SkillLibrary.isCounterBased(it.skillId) }
            CatalogFilter.INSTANT -> implementedSkills.filter { it.skillId != null && !SkillLibrary.isCounterBased(it.skillId) }
        }
    }

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "CATÁLOGO DE HABILIDADES",
                subtitle = "${implementedSkills.size} oficiales · $temporalCount temporales · $instantCount instantáneas",
                onBack = { viewModel.goBack() },
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() }
            )

            // Filter chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CatalogFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        CatalogFilter.ALL -> implementedSkills.size
                        CatalogFilter.TEMPORAL -> temporalCount
                        CatalogFilter.INSTANT -> instantCount
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        },
                        leadingIcon = {
                            val icon = when (filter) {
                                CatalogFilter.ALL -> Icons.Rounded.AutoAwesome
                                CatalogFilter.TEMPORAL -> Icons.Rounded.Schedule
                                CatalogFilter.INSTANT -> Icons.Rounded.Bolt
                            }
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (filter) {
                                CatalogFilter.ALL -> AntiqueGold
                                CatalogFilter.TEMPORAL -> ArcaneShield
                                CatalogFilter.INSTANT -> ArcaneViolet
                            },
                            selectedLabelColor = ObsidianNight,
                            selectedLeadingIconColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("catalog_filter_${filter.name.lowercase()}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
            ) {
                items(visibleSkills, key = { it.slotNumber }) { slot ->
                    val isTemporal = slot.skillId != null && SkillLibrary.isCounterBased(slot.skillId)
                    val typeLabel = if (isTemporal) "TEMPORAL" else "INSTANTÁNEA"
                    val typeAccent = if (isTemporal) ArcaneShield else AntiqueGoldBright
                    val theme = skillVisualTheme(slot.skillId)
                    val colorAccent = cardColorAccent(slot.confirmedColor)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.3.dp, theme.primary.copy(alpha = 0.58f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectedSkill = slot }
                            .testTag("catalog_skill_${slot.slotNumber}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                var cardPulse by remember(slot.slotNumber) { mutableIntStateOf(0) }
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            cardPulse++
                                            slot.skillId?.let { viewModel.audio.skillAudio.playSkillPreviewTap(it) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (slot.skillId != null) {
                                        ArcanaSkillEmblem(
                                            skillId = slot.skillId,
                                            size = 60.dp,
                                            pulseTrigger = cardPulse
                                        )
                                    } else {
                                        Icon(
                                            imageVector = skillIconFor(slot.symbolKey),
                                            contentDescription = slot.name,
                                            tint = AntiqueGoldBright,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "#${slot.slotNumber.toString().padStart(2, '0')}",
                                            color = MutedAsh,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = typeAccent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, typeAccent.copy(alpha = 0.65f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isTemporal) Icons.Rounded.Schedule else Icons.Rounded.Bolt,
                                                    contentDescription = null,
                                                    tint = typeAccent,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = typeLabel,
                                                    color = typeAccent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                        }
                                        if (slot.confirmedColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(colorAccent)
                                                    .border(1.dp, ParchmentText.copy(alpha = 0.6f), CircleShape)
                                            )
                                        }
                                    }

                                    Text(
                                        text = slot.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AntiqueGoldBright,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "${slot.category.label} · ${slot.durationLabel} · ${slot.confirmedColor?.label ?: "Sin color fijo"}${if (slot.hasColorChange) " · Cambio color" else ""}",
                                        color = MutedAsh,
                                        fontSize = 11.sp
                                    )
                                }

                                IconButton(
                                    onClick = { previewSkill = slot },
                                    modifier = Modifier.testTag("catalog_preview_${slot.slotNumber}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Ver demostración de ${slot.name}",
                                        tint = ArcaneShield,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            // Effect summary chip
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianElevated,
                                border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = null,
                                        tint = AntiqueGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = slot.effectSummary,
                                        color = ParchmentText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Standard plain-language guide (single source of truth)
                            SkillPlainGuideBlock(
                                skill = slot,
                                overrides = uiState.gameSettings.skillOverrides,
                                compact = true
                            )
                        }
                    }
                }

                if (reservedSlots.isNotEmpty() && selectedFilter == CatalogFilter.ALL) {
                    item(key = "reserved_footer") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianNight,
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = MutedAsh,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${reservedSlots.size} ESPACIOS RESERVADOS (#${reservedSlots.first().slotNumber}–#${reservedSlots.last().slotNumber})",
                                        color = MutedAsh,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                                Text(
                                    text = "Reservados vacíos en el grimorio oficial para futuras habilidades (${SkillLibrary.IMPLEMENTED_COUNT}/${SkillLibrary.TOTAL_SLOTS} completadas).",
                                    color = MutedAsh.copy(alpha = 0.82f),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedSkill?.let {
        SkillDetailDialog(
            skill = it,
            onPreview = { previewSkill = it },
            onDismiss = { inspectedSkill = null }
        )
    }
    previewSkill?.let {
        SkillPreviewOverlay(
            skill = it,
            gameSettings = uiState.gameSettings,
            overrides = uiState.gameSettings.skillOverrides,
            skillAudio = viewModel.audio.skillAudio,
            onDismiss = { previewSkill = null }
        )
    }
}

