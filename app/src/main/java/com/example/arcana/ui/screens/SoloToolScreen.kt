package com.example.arcana.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.SelectionOrigin
import com.example.arcana.data.*
import com.example.arcana.ui.components.*
import com.example.ui.theme.*

/**
 * SOLO HERRAMIENTA — Administrador real de partidas físicas.
 * Dos apartados independientes:
 * A. PARTIDA (jugadores, dirección, turnos, robos, jugadas, castigos, historial, deshacer, ganador)
 * B. HABILIDADES DE PARTIDA (selección de 16 y ACTIVACIÓN REAL con procedimiento de 12 pasos!)
 */
@Composable
fun SoloToolScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = PARTIDA, 1 = HABILIDADES
    var showHistory by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var inspectedSkill by remember { mutableStateOf<SkillSlot?>(null) }
    var previewSkill by remember { mutableStateOf<SkillSlot?>(null) }

    val tool = uiState.toolState

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "SOLO HERRAMIENTA",
                subtitle = if (tool.isActive) "${tool.matchName} · T${tool.turnNumber}" else "Asistente para mesa física real",
                onBack = { viewModel.goBack() },
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() },
                actions = {
                    if (tool.isActive) {
                        IconButton(onClick = { viewModel.toolUndo() }, enabled = uiState.toolUndoCount > 0, modifier = Modifier.testTag("tool_undo")) {
                            Icon(Icons.Rounded.Undo, contentDescription = "Deshacer", tint = if (uiState.toolUndoCount > 0) AntiqueGoldBright else MutedAsh)
                        }
                        IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("tool_history")) {
                            Icon(Icons.Rounded.History, contentDescription = "Historial", tint = AntiqueGold)
                        }
                    }
                }
            )

            // Two independent sections
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianSurface,
                contentColor = AntiqueGoldBright
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.tool_tab_match), fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                    modifier = Modifier.testTag("tool_tab_match")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.tool_tab_skills), fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                    modifier = Modifier.testTag("tool_tab_skills")
                )
            }

            AnimatedVisibility(visible = !tool.lastResultBanner.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xDD1A2F2A))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tool.lastResultBanner.orEmpty(),
                        color = ArcaneShield,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (selectedTab == 0) {
                ToolMatchTab(
                    uiState = uiState,
                    tool = tool,
                    viewModel = viewModel,
                    onOpenFinish = { showFinishDialog = true }
                )
            } else {
                ToolSkillsTab(
                    uiState = uiState,
                    tool = tool,
                    viewModel = viewModel,
                    onInspect = { inspectedSkill = it },
                    onPreview = { previewSkill = it }
                )
            }
        }
    }

    // Real interactive procedure dialog when a skill is activated in Solo Herramienta!
    if (tool.pendingProcedure != null) {
        ToolSkillProcedureDialog(
            tool = tool,
            onResolve = { target, second, color, dir, penalty, note ->
                viewModel.toolResolveProcedure(target, second, color, dir, penalty, note)
            },
            onCancel = { viewModel.toolCancelProcedure() }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = ObsidianElevated,
            title = { Text("Registrar ganador", color = AntiqueGoldBright) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tool.players.forEach { p ->
                        Button(
                            onClick = {
                                viewModel.toolFinishMatch(p.id)
                                showFinishDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Ganador: ${p.name}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFinishDialog = false }) { Text("CANCELAR", color = MutedAsh) } }
        )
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
    if (showHistory) {
        HistoryDialog(
            history = tool.history,
            onDeleteEntry = { viewModel.deleteToolHistoryEntry(it) },
            onDismiss = { showHistory = false }
        )
    }
    if (uiState.showSelected16Sheet) {
        val slots = tool.selectedSkillSlots.ifEmpty { uiState.confirmedMatchSkills }
        Selected16Dialog(skills = uiState.skills, selectedSlots = slots, onDismiss = { viewModel.toggleSelected16Sheet(false) })
    }
}

@Composable
private fun ToolMatchTab(
    uiState: ArcanaUiState,
    tool: ToolMatchState,
    viewModel: ArcanaViewModel,
    onOpenFinish: () -> Unit
) {
    if (!tool.isActive && !tool.isFinished) {
        // Intuitive 4-Step Wizard (Steps 1-3 lead directly into Step 4: Active Physical Match Manager)
        var wizardStep by remember { mutableIntStateOf(if (uiState.confirmedMatchSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS && uiState.selectionOrigin == SelectionOrigin.SOLO_TOOL) 2 else 0) }
        var playerCount by remember { mutableIntStateOf(4) }
        var skillMethod by remember { mutableStateOf("ALEATORIAS") }
        var matchName by remember { mutableStateOf("Mesa de hoy") }
        var draftNames by remember(playerCount) {
            mutableStateOf(
                List(playerCount) { i -> "Jugador ${i + 1}" }
            )
        }
        val chosenSlots = tool.selectedSkillSlots.ifEmpty { uiState.confirmedMatchSkills }
        val previewSkills = chosenSlots.mapNotNull { slot -> uiState.skills.find { it.slotNumber == slot } }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Step indicator bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("1. JUGADORES", "2. HABILIDADES", "3. CONFIRMAR").forEachIndexed { idx, label ->
                        val active = wizardStep == idx
                        val done = wizardStep > idx
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = when {
                                active -> AntiqueGold.copy(alpha = 0.24f)
                                done -> ArcaneShield.copy(alpha = 0.20f)
                                else -> ObsidianSurface
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (active) AntiqueGoldBright else if (done) ArcaneShield else ObsidianCardBorder)
                        ) {
                            Text(
                                text = label,
                                color = if (active) AntiqueGoldBright else if (done) ArcaneShield else MutedAsh,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            }

            when (wizardStep) {
                0 -> {
                    item {
                        Text(
                            "¿CUÁNTOS JUGADORES PARTICIPARÁN?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGoldBright,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Elige entre 2 y 8 participantes para tu mesa física real.",
                            color = MutedAsh,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (2..8).forEach { count ->
                                val selected = playerCount == count
                                Surface(
                                    onClick = { playerCount = count },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("tool_wizard_count_$count"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) AntiqueGold else ObsidianSurface,
                                    border = BorderStroke(1.5.dp, if (selected) AntiqueGoldBright else ObsidianCardBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$count",
                                            color = if (selected) ObsidianNight else ParchmentText,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = matchName,
                            onValueChange = { matchName = it },
                            label = { Text("Nombre de la mesa") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(draftNames.indices.toList()) { idx ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftNames[idx],
                                onValueChange = { txt -> draftNames = draftNames.toMutableList().apply { this[idx] = txt } },
                                label = { Text("Jugador ${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val used = draftNames.filterIndexed { i, _ -> i != idx }
                                    val rnd = ArcanaNames.randomUnique(used)
                                    draftNames = draftNames.toMutableList().apply { this[idx] = rnd }
                                },
                                modifier = Modifier.testTag("tool_randomize_draft_$idx")
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = "Nombre aleatorio", tint = AntiqueGold)
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { wizardStep = 1 },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("tool_wizard_next_1")
                        ) {
                            Text("SIGUIENTE: HABILIDADES", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            "¿CÓMO QUIERES ELEGIR LAS HABILIDADES?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGoldBright,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Se utilizan exactamente 16 habilidades oficiales con la misma ceremonia arcana.",
                            color = MutedAsh,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Surface(
                            onClick = {
                                skillMethod = "ALEATORIAS"
                                viewModel.openSkillSelection(SelectionOrigin.SOLO_TOOL)
                                viewModel.startRandomizationCeremony()
                            },
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, AntiqueGoldBright.copy(alpha = 0.75f)),
                            modifier = Modifier.fillMaxWidth().testTag("tool_wizard_random_skills")
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(Icons.Rounded.Casino, null, tint = AntiqueGoldBright, modifier = Modifier.size(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("ALEATORIAS", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Sorteo real con ceremonia de presentación de las 16 habilidades.", color = MutedAsh, fontSize = 12.sp)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = AntiqueGoldBright)
                            }
                        }
                    }
                    item {
                        Surface(
                            onClick = {
                                skillMethod = "ESCOGIDAS"
                                viewModel.openSkillSelection(SelectionOrigin.SOLO_TOOL)
                                viewModel.startManualSelection()
                            },
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, ArcaneShield.copy(alpha = 0.75f)),
                            modifier = Modifier.fillMaxWidth().testTag("tool_wizard_manual_skills")
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(Icons.Rounded.TouchApp, null, tint = ArcaneShield, modifier = Modifier.size(34.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("ESCOGIDAS", color = ArcaneShield, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("Desliza y elige manualmente tus 16 habilidades favoritas.", color = MutedAsh, fontSize = 12.sp)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = ArcaneShield)
                            }
                        }
                    }
                    if (chosenSlots.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
                        item {
                            Button(
                                onClick = { wizardStep = 2 },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("USAR SELECCIÓN ACTUAL (16/16)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { wizardStep = 0 },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("VOLVER", color = ParchmentText)
                        }
                    }
                }

                else -> {
                    item {
                        Text(
                            "RESUMEN DE CONFIRMACIÓN",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGoldBright,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Surface(
                            color = ObsidianElevated,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Mesa: $matchName", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Participantes: $playerCount jugadores", color = ParchmentText, fontSize = 13.sp)
                                Text("Método: $skillMethod", color = ArcaneShield, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                HorizontalDivider(color = ObsidianCardBorder)
                                Text("Habilidades seleccionadas (${previewSkills.size}/16):", color = AntiqueGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                previewSkills.chunked(2).forEach { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { s ->
                                            Text("• ${s.name}", color = ParchmentText, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { wizardStep = 1 },
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                Text("VOLVER", color = ParchmentText, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val players = draftNames.mapIndexed { i, n ->
                                        Player(id = "tp_${i + 1}", name = n.ifBlank { "Jugador ${i + 1}" })
                                    }
                                    viewModel.startToolMatch(matchName, players, TurnDirection.CLOCKWISE)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.weight(1.4f).height(52.dp).testTag("tool_start_match")
                            ) {
                                Text("CONFIRMAR E INICIAR", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tool.isFinished) {
            item {
                Surface(
                    color = Color(0xFF1A2F2A),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, ArcaneShield),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = AntiqueGoldBright, modifier = Modifier.size(40.dp))
                        Text("GANADOR: ${tool.winnerName}", style = MaterialTheme.typography.titleLarge, color = AntiqueGoldBright)
                    }
                }
            }
        }

        // Priority 1 & 2: Active player + participants order
        item {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.4.dp, AntiqueGold.copy(alpha = 0.72f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "TURNO #${tool.turnNumber} · ${tool.players.size} PARTICIPANTES (FIJOS)",
                                color = AntiqueGold,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                tool.currentPlayer?.name ?: "-",
                                style = MaterialTheme.typography.headlineMedium,
                                color = ParchmentText
                            )
                        }
                        DirectionArrowsIndicator(tool.direction)
                    }
                    // Compact turn order ribbon
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tool.players.forEachIndexed { idx, p ->
                            val isActive = idx == tool.currentPlayerIndex
                            val isFrozen = tool.activeEffects.any {
                                it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == p.id && it.remainingTurns > 0
                            }
                            Surface(
                                color = when {
                                    isActive -> AntiqueGold.copy(alpha = 0.25f)
                                    isFrozen -> Color(0xFF153447)
                                    else -> ObsidianElevated
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isActive -> AntiqueGoldBright
                                        isFrozen -> Color(0xFF8DE9FF)
                                        else -> ObsidianCardBorder
                                    }
                                )
                            ) {
                                Text(
                                    text = "${idx + 1}. ${p.name}${if (isFrozen) " ❄" else ""}",
                                    color = if (isActive) AntiqueGoldBright else if (isFrozen) Color(0xFFBDF2FF) else ParchmentText,
                                    fontSize = 11.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Priority 3: Large one-hand primary button — TERMINÉ MI TURNO
        if (!tool.isFinished) {
            item {
                Button(
                    onClick = { viewModel.toolStepTurn(true) },
                    enabled = !tool.isFinished,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(72.dp).testTag("tool_next_turn")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("TERMINÉ MI TURNO", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.toolStepTurn(false) },
                        enabled = !tool.isFinished,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("ANTERIOR", fontSize = 11.sp, color = ParchmentText, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { viewModel.toolToggleDirection() },
                        enabled = !tool.isFinished,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("REVERSA", fontSize = 11.sp, color = AntiqueGoldBright, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (tool.activeEffects.isNotEmpty()) {
            item {
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    EffectStatusChips(tool.activeEffects, tool.players)
                }
            }
        }

        // Player Counters (Draw / Play / Penalty)
        items(tool.players, key = { it.id }) { p ->
            val isActive = p.id == tool.currentPlayer?.id
            val freezeEff = tool.activeEffects.firstOrNull {
                it.type == ActiveEffectType.BAJO_CERO && it.targetPlayerId == p.id && it.remainingTurns > 0
            }
            Surface(
                color = if (isActive) Color(0xFF281F17) else ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isActive) AntiqueGoldBright else if (freezeEff != null) Color(0xFF8DE9FF) else ObsidianCardBorder)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.name + if (freezeEff != null) " · Congelado (${freezeEff.remainingTurns}t)" else "",
                                color = if (isActive) AntiqueGoldBright else if (freezeEff != null) Color(0xFFBDF2FF) else ParchmentText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${p.toolCardCount} est. · R:${p.toolCardsDrawn} · J:${p.toolCardsPlayed} · C:${p.toolPenalties}",
                                color = MutedAsh,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { viewModel.toolLogPlay(p.id, 1) },
                            enabled = !tool.isFinished,
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) { Text("Jugó +1", fontSize = 11.sp) }
                        FilledTonalButton(
                            onClick = { viewModel.toolLogDraw(p.id, 1, "Robo manual") },
                            enabled = !tool.isFinished,
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) { Text("Robó +1", fontSize = 11.sp) }
                        Button(
                            onClick = { viewModel.toolLogDraw(p.id, 2, "Castigo +2") },
                            enabled = !tool.isFinished,
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                            modifier = Modifier.weight(1f).height(48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) { Text("Castigo +2", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Priority 5: Finish match (no mid-match add/remove participant controls!)
        if (!tool.isFinished) {
            item {
                OutlinedButton(
                    onClick = onOpenFinish,
                    border = BorderStroke(1.dp, ArcaneShield),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tool_finish_match")
                ) {
                    Text("FINALIZAR Y REGISTRAR GANADOR", color = ArcaneShield, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolSkillsTab(
    uiState: ArcanaUiState,
    tool: ToolMatchState,
    viewModel: ArcanaViewModel,
    onInspect: (SkillSlot) -> Unit,
    onPreview: (SkillSlot) -> Unit
) {
    var activatorId by remember(tool.players, tool.currentPlayerIndex) {
        mutableStateOf(tool.currentPlayer?.id ?: tool.players.firstOrNull()?.id.orEmpty())
    }
    val activeSlots = tool.selectedSkillSlots.ifEmpty {
        uiState.confirmedMatchSkills.ifEmpty {
            uiState.skills.filter { !it.isReserved && it.enabled }.take(16).map { it.slotNumber }
        }
    }
    val skillsToDisplay = activeSlots.mapNotNull { n -> uiState.skills.find { it.slotNumber == n } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.openSkillSelection(SelectionOrigin.SOLO_TOOL) },
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("SELECCIONAR 16", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.toggleSelected16Sheet(true) },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("VER MIS 16", color = AntiqueGoldBright, fontSize = 12.sp)
                }
            }
        }

        if (tool.players.isNotEmpty()) {
            item {
                Text("ACTIVADOR:", color = AntiqueGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tool.players.forEach { p ->
                        FilterChip(
                            selected = activatorId == p.id,
                            onClick = { activatorId = p.id },
                            label = { Text(p.name, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        if (!tool.isActive) {
            item {
                Surface(color = ObsidianSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ArcaneAmber)) {
                    Text(
                        "Crea primero una partida en la pestaña PARTIDA para activar habilidades y registrar sus efectos reales.",
                        color = ArcaneAmber,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        val activeSkillsOnly = skillsToDisplay.filter { !it.isReserved }
        items(activeSkillsOnly.indices.toList(), key = { idx -> activeSkillsOnly[idx].slotNumber }) { idx ->
            val skill = activeSkillsOnly[idx]
            val theme = skillVisualTheme(skill.skillId)
            val accent = theme.primary
            val displayNum = (idx + 1).toString().padStart(2, '0')
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.6f)),
                modifier = Modifier.combinedClickable(
                    onClick = { onInspect(skill) },
                    onLongClick = { onInspect(skill) }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (skill.skillId != null) {
                        ArcanaSkillEmblem(skillId = skill.skillId, size = 48.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.secondary.copy(alpha = 0.45f))
                                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(skillIconFor(skill.symbolKey), null, tint = AntiqueGoldBright, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$displayNum · ${skill.name}", color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("${theme.motifLabel} · ID #${skill.slotNumber}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text(skill.effectSummary, color = MutedAsh, fontSize = 11.sp, maxLines = 2)
                    }
                    IconButton(
                        onClick = { onPreview(skill) },
                        modifier = Modifier.testTag("tool_preview_${skill.slotNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Ver demostración de ${skill.name}",
                            tint = ArcaneShield,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Button(
                        onClick = { viewModel.toolActivateSkill(skill.slotNumber, activatorId) },
                        enabled = tool.isActive && !tool.isFinished && activatorId.isNotBlank() && skill.enabled && !skill.isReserved,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianNight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp).testTag("tool_activate_${skill.slotNumber}")
                    ) {
                        Text("ACTIVAR", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolSkillProcedureDialog(
    tool: ToolMatchState,
    onResolve: (String?, String?, CardColor?, TurnDirection?, Int?, String) -> Unit,
    onCancel: () -> Unit
) {
    val proc = tool.pendingProcedure ?: return
    var targetId by remember { mutableStateOf(tool.players.firstOrNull { it.id != proc.activatorPlayerId }?.id ?: tool.players.firstOrNull()?.id) }
    var secondId by remember { mutableStateOf<String?>(null) }
    var color by remember { mutableStateOf<CardColor?>(CardColor.ROJO) }
    var direction by remember { mutableStateOf(tool.direction) }
    var penalty by remember {
        mutableIntStateOf(
            when (proc.type) {
                PendingProcedureType.RULETA_RUSA -> 8
                PendingProcedureType.EL_ULTIMO -> 5
                PendingProcedureType.LA_ULTIMA_MENTIRA -> 10
                PendingProcedureType.MALA_SELECCION -> 4
                PendingProcedureType.JUICIO_FINAL -> 4
                PendingProcedureType.SACRIFICIO -> 1
                else -> 3
            }
        )
    }
    var note by remember { mutableStateOf("") }

    val skillId = proc.skillSlotNumber?.let { SkillId.fromSlot(it) }
    val skillTheme = skillVisualTheme(skillId)
    val skillMeta = proc.skillSlotNumber?.let { SkillLibrary.bySlot(it) }
    val activatorName = tool.players.find { it.id == proc.activatorPlayerId }?.name ?: "Jugador"
    val targetName = tool.players.find { it.id == targetId }?.name

    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, skillTheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (skillId != null) {
                        ArcanaSkillEmblem(skillId = skillId, size = 52.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(skillTheme.secondary.copy(alpha = 0.48f))
                                .border(1.dp, skillTheme.primary, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            SkillThematicAnimation(skillId)
                            Icon(skillIconFor(skillMeta?.symbolKey), null, tint = AntiqueGoldBright, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("EJECUTAR: ${proc.skillName.uppercase()}", style = MaterialTheme.typography.titleLarge, color = AntiqueGoldBright)
                        Text(skillTheme.motifLabel, color = skillTheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(proc.statusMessage, color = MutedAsh, fontSize = 12.sp)

                // Target selector for skills needing targets
                val needsTarget = proc.type !in listOf(
                    PendingProcedureType.COLOR_PROHIBIDO,
                    PendingProcedureType.ROTACION_DE_MAZOS,
                    PendingProcedureType.DIVIDE_Y_VENCERAS,
                    PendingProcedureType.SACRIFICIO
                )
                if (needsTarget) {
                    Text("Jugador afectado / objetivo:", color = AntiqueGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        tool.players.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (targetId == p.id) AntiqueGold.copy(alpha = 0.25f) else ObsidianSurface)
                                    .border(1.dp, if (targetId == p.id) AntiqueGold else ObsidianCardBorder, RoundedCornerShape(10.dp))
                                    .clickable { targetId = p.id }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p.name, color = ParchmentText, modifier = Modifier.weight(1f))
                                if (targetId == p.id) Icon(Icons.Rounded.Check, null, tint = AntiqueGoldBright)
                            }
                        }
                    }
                }

                // Color picker for color skills
                if (proc.type in listOf(
                        PendingProcedureType.COLOR_PROHIBIDO,
                        PendingProcedureType.BUSQUEDA_COLORIDA,
                        PendingProcedureType.JUICIO_FINAL,
                        PendingProcedureType.LA_ULTIMA_MENTIRA
                    )
                ) {
                    Text("Color:", color = AntiqueGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    ColorSearchWheel(
                        selectedColor = color,
                        onSelectColor = { color = it },
                        wheelSize = 188.dp
                    )
                }

                // Direction picker
                if (proc.type in listOf(PendingProcedureType.ROTACION_DE_MAZOS, PendingProcedureType.GOLPE_EN_CADENA)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = direction == TurnDirection.CLOCKWISE,
                            onClick = { direction = TurnDirection.CLOCKWISE },
                            label = { Text("Horaria") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = direction == TurnDirection.COUNTER_CLOCKWISE,
                            onClick = { direction = TurnDirection.COUNTER_CLOCKWISE },
                            label = { Text("Antihoraria") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Penalty stepper for penalty skills
                if (proc.type in listOf(
                        PendingProcedureType.RULETA_RUSA,
                        PendingProcedureType.GOLPE_EN_CADENA,
                        PendingProcedureType.LA_ULTIMA_MENTIRA,
                        PendingProcedureType.JUICIO_FINAL,
                        PendingProcedureType.QUIEN_DA_MAS
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Castigo (cartas):", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { penalty = (penalty - 1).coerceAtLeast(1) }) {
                                Icon(Icons.Rounded.RemoveCircleOutline, null, tint = AntiqueGoldBright)
                            }
                            Text("+$penalty", color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            IconButton(onClick = { penalty = (penalty + 1).coerceAtMost(24) }) {
                                Icon(Icons.Rounded.AddCircleOutline, null, tint = AntiqueGoldBright)
                            }
                        }
                    }
                }

                // Sacrificio: choose 1, 2 or 3 sacrificed turns (not cards!)
                if (proc.type == PendingProcedureType.SACRIFICIO) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Turnos a sacrificar (no son cartas):",
                            color = AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(1, 2, 3).forEach { t ->
                                val selected = penalty == t
                                FilterChip(
                                    selected = selected,
                                    onClick = { penalty = t },
                                    label = {
                                        Text(
                                            text = "$t turno${if (t == 1) "" else "s"} (+${t * 2})",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tool_sacrificio_turns_$t")
                                )
                            }
                        }
                        Text(
                            text = "$activatorName pierde $penalty próximo(s) turno(s) (Domo no bloquea su coste). Cada rival sin Domo roba ${penalty * 2} carta(s) en orden real de mesa.",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota opcional del resultado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Explicit confirmation preview before committing effect
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, skillTheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (proc.type == PendingProcedureType.SACRIFICIO) {
                            "Confirmación: $activatorName sacrifica $penalty turno(s) → rivales +${penalty * 2} c/u"
                        } else {
                            "Confirmación: $activatorName${if (needsTarget && targetName != null) " → $targetName" else ""}"
                        },
                        color = AntiqueGoldBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("CANCELAR", color = MutedAsh)
                    }
                    Button(
                        onClick = { onResolve(targetId, secondId, color, direction, penalty, note) },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("tool_confirm_skill")
                    ) {
                        Text("APLICAR EFECTO", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
