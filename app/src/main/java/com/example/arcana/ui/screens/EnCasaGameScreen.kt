package com.example.arcana.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.AppDestination
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaPaceController
import com.example.arcana.ui.components.*
import com.example.ui.theme.*

private data class InspectedSpecialCard(
    val skill: SkillSlot,
    val specialDeckIndex: Int?
)

@Composable
fun EnCasaGameScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val game = uiState.enCasaState ?: return
    var inspectedSpecial by remember { mutableStateOf<InspectedSpecialCard?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showBeggarPicker by remember { mutableStateOf(false) }
    val isPaused = uiState.isLocalMatchPaused
    var interactionEpoch by remember { mutableIntStateOf(0) }
    var editingCharacterPlayerId by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if (game.phase != GamePhase.FINISHED) {
                        viewModel.suspendForBackground()
                    }
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (game.phase != GamePhase.FINISHED) {
                        viewModel.resumeFromForeground()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.activity.compose.BackHandler(enabled = game.phase != GamePhase.FINISHED) {
        viewModel.setLocalMatchPaused(!isPaused)
    }

    val inventory = remember(game.drawPile.size, game.discardPile.size, game.players) {
        DeckFactory.verifyInventory(game)
    }
    val currentPlayer = game.currentPlayer

    // 1. Realistic Bezier Dealing Ceremony synced with configurable dealCardMs
    if (game.phase == GamePhase.DEALING) {
        ArcanaDealingCeremony(
            playerCount = game.players.size,
            playerNames = game.players.map { it.name },
            dealCardMs = uiState.gameSettings.dealCardMs,
            onSkip = { viewModel.skipDealingAnimation() }
        )
        return
    }

    // 2. Multi-stage Victory Ceremony & Match Finished Screen
    if (game.phase == GamePhase.FINISHED) {
        val winner = game.players.find { it.id == game.winnerId }
        val reducedMotion = uiState.gameSettings.reducedMotion || !uiState.gameSettings.animationsEnabled
        var stage by remember(game.matchId) { mutableIntStateOf(if (reducedMotion) 2 else 0) }
        LaunchedEffect(game.matchId, reducedMotion) {
            if (!reducedMotion) {
                kotlinx.coroutines.delay(650L)
                stage = 1
                kotlinx.coroutines.delay(850L)
                stage = 2
            }
        }
        val glowAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (stage >= 1) 1f else 0.25f,
            animationSpec = androidx.compose.animation.core.tween(600),
            label = "victory_glow"
        )
        val badgeScale by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (stage >= 1) 1f else 0.65f,
            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.58f, stiffness = 140f),
            label = "victory_scale"
        )
        ArcanaBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                // Magical spotlight & rising golden rune particles
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(AntiqueGoldBright.copy(alpha = 0.28f * glowAlpha), androidx.compose.ui.graphics.Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.28f),
                            radius = size.minDimension * 0.65f
                        )
                    )
                    if (stage >= 1 && !reducedMotion) {
                        for (i in 0 until 18) {
                            val angle = (i * 20.0) * Math.PI / 180.0
                            val rad = size.minDimension * (0.20f + (i % 3) * 0.11f)
                            val px = size.width / 2f + kotlin.math.cos(angle).toFloat() * rad
                            val py = size.height * 0.28f + kotlin.math.sin(angle).toFloat() * rad * 0.7f
                            drawCircle(
                                color = if (i % 2 == 0) AntiqueGoldBright.copy(alpha = 0.55f * glowAlpha) else ArcaneViolet.copy(alpha = 0.45f * glowAlpha),
                                radius = (3f + (i % 4) * 1.5f),
                                center = androidx.compose.ui.geometry.Offset(px, py)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = ObsidianElevated.copy(alpha = 0.92f),
                        shape = androidx.compose.foundation.shape.CircleShape,
                        border = BorderStroke(2.5.dp, AntiqueGoldBright),
                        modifier = Modifier
                            .size((104 * badgeScale).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.EmojiEvents, "Victoria", tint = AntiqueGoldBright, modifier = Modifier.size((56 * badgeScale).dp))
                        }
                    }
                    Text(
                        if (stage == 0) "ÚLTIMA CARTA…" else "¡VICTORIA!",
                        style = MaterialTheme.typography.displaySmall,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        winner?.name ?: "Fin de partida",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ArcaneShield,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(game.finishReason, color = ParchmentText, textAlign = TextAlign.Center)

                    androidx.compose.animation.AnimatedVisibility(visible = stage >= 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(color = ObsidianSurface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, ObsidianCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (game.finalScores.isNotEmpty()) "PUNTUACIÓN FINAL (MENOR SUMA GANA)" else "RESUMEN DE PARTICIPANTES",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AntiqueGold
                                    )
                                    if (game.finalScores.isNotEmpty()) {
                                        game.finalScores.forEach { score ->
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (score.isWinner) "♛ ${score.playerName}" else score.playerName,
                                                    color = if (score.isWinner) AntiqueGoldBright else ParchmentText,
                                                    fontWeight = if (score.isWinner) FontWeight.ExtraBold else FontWeight.Normal
                                                )
                                                Text(
                                                    text = "Suma: ${score.numericSum} (${score.numericCount} num. / ${score.totalCards} tot.)",
                                                    color = if (score.isWinner) ArcaneShield else MutedAsh,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (score.isWinner) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    } else {
                                        game.players.sortedBy { it.hand.size }.forEach { p ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(p.name, color = ParchmentText)
                                                Text("${p.hand.size} cartas", color = if (p.id == game.winnerId) ArcaneShield else MutedAsh)
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = ObsidianCardBorder)
                                    val matchTraits = remember(game.matchId, game.playerStats, game.history.size) {
                                        com.example.arcana.engine.PlayerTraitEngine.assignTraits(game, isMatchFinished = true)
                                    }
                                    if (matchTraits.isNotEmpty()) {
                                        Text(
                                            text = "CARACTERÍSTICAS DE LA PARTIDA",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AntiqueGoldBright,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                        game.players.forEach { p ->
                                            val assigned = matchTraits[p.id] ?: return@forEach
                                            Row(
                                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PlayerTraitBadge(trait = assigned.trait, size = 24.dp)
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${p.name} · ${assigned.trait.title}",
                                                        color = androidx.compose.ui.graphics.Color(assigned.trait.colorHex),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = assigned.metricSummary,
                                                        color = MutedAsh,
                                                        fontSize = 10.5.sp
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = ObsidianCardBorder)
                                    }
                                    Text(inventory.details, color = MutedAsh, fontSize = 11.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { showHistory = true }, modifier = Modifier.weight(1f).height(50.dp)) {
                                    Text("HISTORIAL", color = AntiqueGoldBright)
                                }
                                Button(
                                    onClick = { viewModel.navigateTo(AppDestination.SetupMatch) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = ParchmentText),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Text("NUEVA", fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = { viewModel.navigateTo(AppDestination.Home) },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("MENÚ PRINCIPAL", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (stage < 2) {
                        TextButton(onClick = { stage = 2 }) {
                            Text("VER RESUMEN", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (showHistory) {
            HistoryDialog(
                history = game.history,
                onDeleteEntry = { viewModel.deleteEnCasaHistoryEntry(it) },
                onDismiss = { showHistory = false }
            )
        }
        return
    }

    val isPrivacyVeil = game.phase == GamePhase.AWAITING_PASS_DEVICE &&
        uiState.gameSettings.localPrivacyModeEnabled &&
        currentPlayer != null
    val isBotTurn = currentPlayer?.type == PlayerType.BOT
    val isHumanTurn = game.phase == GamePhase.PLAYING && currentPlayer?.type == PlayerType.HUMAN && !isPrivacyVeil

    // Dedicated full-screen local privacy veil: replaces ArcanaTableView entirely so ZERO hand cards exist in UI state
    if (isPrivacyVeil && currentPlayer != null) {
        val activeSeatIdx = game.players.indexOfFirst { it.id == currentPlayer.id }.coerceAtLeast(0)
        Box(modifier = Modifier.fillMaxSize()) {
            LocalPrivacyVeilScreen(
                game = game,
                activePlayer = currentPlayer,
                activeSeatIndex = activeSeatIdx,
                lastPublicEvent = uiState.activeNotification,
                learningHint = uiState.learningHint,
                learningModeEnabled = uiState.gameSettings.learningModeEnabled,
                onRevealHand = {
                    interactionEpoch++
                    viewModel.revealHand()
                },
                onOpenHistory = { showHistory = true },
                onOpenPause = { viewModel.setLocalMatchPaused(true) }
            )
            if (showHistory) {
                HistoryDialog(
                    history = ArcanaPaceController.publicHistory(game.history),
                    onDeleteEntry = { viewModel.deleteEnCasaHistoryEntry(it) },
                    onDismiss = { showHistory = false }
                )
            }
            ArcanaPauseOverlay(
                visible = isPaused,
                isOnline = false,
                paceMode = uiState.gameSettings.paceMode,
                onPaceModeChange = { viewModel.setPaceMode(it) },
                learningModeEnabled = uiState.gameSettings.learningModeEnabled,
                onLearningModeChange = { viewModel.setLearningModeEnabled(it) },
                animationsEnabled = uiState.gameSettings.animationsEnabled,
                onAnimationsChange = { viewModel.setAnimationsEnabled(it) },
                onContinue = {
                    interactionEpoch++
                    viewModel.setLocalMatchPaused(false)
                },
                onExitMatch = {
                    viewModel.setLocalMatchPaused(false)
                    viewModel.navigateTo(AppDestination.Home)
                }
            )
        }
        return
    }

    // Smart 4-second inactivity haptic turn reminder (strictly local human's active turn, never when paused)
    val vibrationEnabled = uiState.gameSettings.turnReminderVibrationEnabled
    LaunchedEffect(
        game.turnNumber,
        game.currentPlayerIndex,
        isHumanTurn,
        isPaused,
        vibrationEnabled,
        interactionEpoch
    ) {
        if (!isHumanTurn || isPaused || !vibrationEnabled) return@LaunchedEffect
        kotlinx.coroutines.delay(4000L)
        if (!isPaused && isHumanTurn && vibrationEnabled) {
            viewModel.audio.vibrateTurnReminder()
        }
    }

    val activeProc = game.pendingProcedure
    val procResponder = activeProc?.let { pr -> game.players.find { it.id == pr.currentResponderId } }
    val uiClearForTableSelect = game.phase == GamePhase.PROCEDURE_PAUSED &&
        activeProc != null &&
        !activeProc.revealReady &&
        procResponder?.type == PlayerType.HUMAN &&
        uiState.activeSkillPresentation == null &&
        uiState.activeColorSearch == null &&
        !uiState.isDrawSequenceActive &&
        uiState.activeOjoExchange == null

    var juicioTableSelection by remember(activeProc?.id) { mutableStateOf(emptyList<String>()) }

    val isBusquedaStep1TableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.BUSQUEDA_COLORIDA &&
        uiState.busquedaSelectedTargetId == null
    val isOjoStep0TableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.OJO_DE_SENU &&
        activeProc.step == 0
    val isVinculoTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.VINCULO_DE_SANGRE
    val isBajoCeroTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.BAJO_CERO
    val isMendigoTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.MALDICION_DEL_MENDIGO
    val isMalaFortunaTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.MALA_FORTUNA
    val isCadenasTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.CADENAS_PERPETUAS
    val isElMasAmadoTableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.EL_MAS_AMADO
    val isJuicioStep0TableSelect = uiClearForTableSelect &&
        activeProc?.type == PendingProcedureType.JUICIO_FINAL &&
        activeProc.step == 0

    val isAnyTableTargetSelect = isBusquedaStep1TableSelect ||
        isOjoStep0TableSelect ||
        isVinculoTableSelect ||
        isBajoCeroTableSelect ||
        isMendigoTableSelect ||
        isMalaFortunaTableSelect ||
        isCadenasTableSelect ||
        isElMasAmadoTableSelect ||
        isJuicioStep0TableSelect

    val validTableTargetIds: Set<String>? = when {
        isBusquedaStep1TableSelect || isJuicioStep0TableSelect -> game.players.map { it.id }.toSet()
        isElMasAmadoTableSelect -> game.players.filter { it.id != procResponder?.id }.map { it.id }.toSet()
        isAnyTableTargetSelect -> game.players.filter { it.id != activeProc?.activatorPlayerId }.map { it.id }.toSet()
        else -> null
    }

    val tablePromptText = when {
        isJuicioStep0TableSelect -> "Juicio Final · Toca 2 (${juicioTableSelection.size}/2)"
        isVinculoTableSelect -> "Vínculo · Toca un rival"
        isBajoCeroTableSelect -> "Bajo Cero · Toca un rival"
        isMendigoTableSelect -> "Mendigo · Toca un rival"
        isMalaFortunaTableSelect -> "Mala Fortuna · Toca un rival"
        isCadenasTableSelect -> "Cadenas · Toca un rival"
        isElMasAmadoTableSelect -> "Más Amado · Vota en mesa"
        isOjoStep0TableSelect -> "Ojo de Senu · Toca un rival"
        else -> "Elige jugador"
    }

    // Shared Dark-Fantasy Tabletop (identical to Online Mode!)
    ArcanaTableView(
        title = "EN CASA · T${game.turnNumber}",
        subtitle = "${inventory.details} · Rec. ${game.deckRecycleCount}",
        game = game,
        viewerPlayer = currentPlayer,
        isViewerTurn = isHumanTurn,
        anchorPlayerId = game.players.firstOrNull()?.id,
        muted = uiState.audioSettings.muted,
        onToggleMute = { viewModel.toggleMute() },
        onBack = { viewModel.goBack() },
        topBarActions = {
            IconButton(
                onClick = { viewModel.setLocalMatchPaused(true) },
                modifier = Modifier.testTag("en_casa_pause")
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = "Pausar partida", tint = AntiqueGoldBright)
            }
            IconButton(
                onClick = { viewModel.undoEnCasa() },
                enabled = uiState.enCasaUndoCount > 0,
                modifier = Modifier.testTag("en_casa_undo")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Deshacer",
                    tint = if (uiState.enCasaUndoCount > 0) AntiqueGoldBright else MutedAsh
                )
            }
            IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("en_casa_history")) {
                Icon(Icons.Rounded.History, contentDescription = "Historial público", tint = AntiqueGold)
            }
            IconButton(onClick = { viewModel.openSettings() }, modifier = Modifier.testTag("en_casa_settings")) {
                Icon(Icons.Rounded.Tune, contentDescription = "Configuración", tint = AntiqueGold)
            }
        },
        onPlayCards = { cardIds -> viewModel.playSelectedCards(cardIds) },
        onDrawCard = {
            if (currentPlayer != null && ArcanaGameEngine.hasBeggarCurse(game, currentPlayer.id)) {
                showBeggarPicker = true
            } else {
                viewModel.drawNormalCards(1)
            }
        },
        onPassTurn = { viewModel.passTurn() },
        onInspectSpecial = { card ->
            card.skillSlotNumber?.let { num ->
                uiState.skills.find { it.slotNumber == num }?.let { skill ->
                    inspectedSpecial = InspectedSpecialCard(skill, card.specialDeckIndex)
                }
            }
        },
        privacyVeilContent = if (isPrivacyVeil && currentPlayer != null) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = AntiqueGoldBright, modifier = Modifier.size(34.dp))
                    Text(
                        "Pasa el dispositivo a ${currentPlayer.name}",
                        style = MaterialTheme.typography.titleLarge,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Text("La mano permanece oculta para proteger la privacidad.", color = MutedAsh, fontSize = 12.sp)
                    Button(
                        onClick = { viewModel.revealHand() },
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reveal_hand_button")
                    ) {
                        Text("REVELAR MI MANO", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else null,
        botStatusContent = if (isBotTurn && currentPlayer != null) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = AntiqueGoldBright, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("${currentPlayer.name} (Bot ${currentPlayer.difficulty.label}) jugando…", color = AntiqueGoldBright)
                }
            }
        } else null,
        seatCountsOverride = uiState.drawSeatCountsOverride,
        activeVisualEvent = uiState.activeVisualEvent,
        activeCardFlights = uiState.activeCardFlights,
        activeCardDraw = uiState.activeCardDraw,
        activeColorSearch = uiState.activeColorSearch,
        activeSkillPresentation = uiState.activeSkillPresentation,
        activeInstantNotification = uiState.activeInstantNotification,
        activeInstantNotifications = uiState.activeInstantNotifications,
        activeTurnTransfer = uiState.activeTurnTransfer,
        activeMezclaAnim = uiState.activeMezclaAnim,
        skillAudio = viewModel.audio.skillAudio,
        isSelectingTableTarget = isAnyTableTargetSelect,
        tableTargetPromptText = tablePromptText,
        allowSelfTableTarget = isBusquedaStep1TableSelect || isJuicioStep0TableSelect || (isElMasAmadoTableSelect && procResponder?.id != game.players.firstOrNull()?.id),
        selectableTargetIds = validTableTargetIds,
        selectedTableTargetIds = if (isJuicioStep0TableSelect) juicioTableSelection.toSet() else emptySet(),
        tableMultiSelectConfirmText = if (isJuicioStep0TableSelect && juicioTableSelection.size == 2) "CONFIRMAR" else null,
        onTableMultiSelectConfirm = if (isJuicioStep0TableSelect && juicioTableSelection.size == 2) {
            { viewModel.selectJuicioPlayers(juicioTableSelection[0], juicioTableSelection[1]) }
        } else null,
        onTableTargetClick = { targetId ->
            when {
                isOjoStep0TableSelect -> viewModel.selectOjoTarget(targetId)
                isVinculoTableSelect -> viewModel.resolveVinculo(targetId)
                isBajoCeroTableSelect -> viewModel.resolveBajoCero(targetId)
                isMendigoTableSelect -> viewModel.resolveMendigo(targetId)
                isMalaFortunaTableSelect -> viewModel.resolveMalaFortuna(targetId)
                isCadenasTableSelect -> viewModel.selectCadenasTarget(targetId)
                isElMasAmadoTableSelect -> procResponder?.id?.let { viewModel.submitElMasAmadoVote(it, targetId) }
                isJuicioStep0TableSelect -> {
                    juicioTableSelection = if (targetId in juicioTableSelection) {
                        juicioTableSelection - targetId
                    } else if (juicioTableSelection.size < 2) {
                        juicioTableSelection + targetId
                    } else {
                        juicioTableSelection.drop(1) + targetId
                    }
                }
                else -> viewModel.selectBusquedaTarget(targetId)
            }
        },
        activeOjoExchange = uiState.activeOjoExchange,
        onEffectClick = { eff ->
            val mappedSkill = when (eff.type) {
                ActiveEffectType.VINCULO_DE_SANGRE -> SkillId.VINCULO_DE_SANGRE
                ActiveEffectType.BAJO_CERO -> SkillId.BAJO_CERO
                ActiveEffectType.COLOR_PROHIBIDO -> SkillId.COLOR_PROHIBIDO
                ActiveEffectType.DALTONISMO_GLOBAL -> SkillId.DALTONISMO_GLOBAL
                ActiveEffectType.MALDICION_DEL_MENDIGO -> SkillId.MALDICION_DEL_MENDIGO
                ActiveEffectType.DOMO_IMPENETRABLE -> SkillId.DOMO_IMPENETRABLE
                ActiveEffectType.MALA_FORTUNA -> SkillId.MALA_FORTUNA
                ActiveEffectType.CADENAS_PERPETUAS -> SkillId.CADENAS_PERPETUAS
                ActiveEffectType.EPIDEMIA -> SkillId.EPIDEMIA
            }
            uiState.skills.find { it.skillId == mappedSkill }?.let { skill ->
                inspectedSpecial = InspectedSpecialCard(skill, null)
            }
        },
        drawPileCountOverride = uiState.drawPileCountOverride,
        hiddenHandCardIds = uiState.hiddenHandCardIds,
        isInteractionLocked = uiState.isDrawSequenceActive ||
            uiState.activeTurnTransfer != null ||
            uiState.activeMezclaAnim != null ||
            uiState.activeOjoExchange != null ||
            uiState.activeSkillPresentation?.skillId == SkillId.OJO_DE_SENU,
        activeNotification = uiState.activeNotification,
        hudMessageMs = ArcanaPaceController.eventHudDurationMs(uiState.gameSettings),
        isBotThinking = uiState.isBotThinking,
        thinkingBotName = uiState.thinkingBotName,
        animationsEnabled = uiState.gameSettings.animationsEnabled,
        reducedMotion = uiState.gameSettings.reducedMotion,
        isPaused = isPaused,
        eventTitle = null,
        activeReactions = uiState.activeReactions,
        onSendReaction = { viewModel.sendLocalReaction(it) },
        onAvatarClick = { clickedPlayerId ->
            interactionEpoch++
            editingCharacterPlayerId = clickedPlayerId
        },
        onUserInteract = { interactionEpoch++ }
    )

    // Keep only the essential ManualContinueBar when auto-continue is explicitly disabled (no automatic lightbulb banner).
    if (uiState.awaitingManualContinue && !isPaused) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 64.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            ManualContinueBar(
                visible = true,
                reason = uiState.pendingContinueReason,
                onContinue = {
                    interactionEpoch++
                    viewModel.confirmContinueEvent()
                }
            )
        }
    }

    // Mandatory Procedure Overlay:
    // - Hidden during active Ojo de Senu eagle scout or Búsqueda Colorida search/step-1 table select
    // - EL_ULTIMO ¡UNO! button is ALWAYS live & fair immediately!
    // - Decorative post-commit overlays (Blood Bond, Dome, activeOjoExchange) do NOT block decisions!
    val isUnoRaceProc = game.pendingProcedure?.type == PendingProcedureType.EL_ULTIMO
    val isRuletaProc = game.pendingProcedure?.type == PendingProcedureType.RULETA_RUSA
    if (game.phase == GamePhase.PROCEDURE_PAUSED &&
        game.pendingProcedure != null &&
        (isUnoRaceProc || isRuletaProc || (
            uiState.activeSkillPresentation == null &&
                uiState.activeColorSearch == null &&
                !uiState.isDrawSequenceActive
            )) &&
        !isAnyTableTargetSelect
    ) {
        EnCasaProcedureDialog(
            game = game,
            viewModel = viewModel,
            unoBotReactedIds = uiState.unoBotReactedIds,
            unoHumanTappedId = uiState.unoHumanTappedId,
            busquedaSelectedTargetId = uiState.busquedaSelectedTargetId,
            activeRouletteShot = uiState.activeRouletteShot,
            gameSettings = uiState.gameSettings
        )
    }

    // Beggar Curse Transfer / Deck-Draw Dialog
    if (showBeggarPicker && currentPlayer != null) {
        val donors = ArcanaGameEngine.beggarEligibleDonors(game, currentPlayer.id)
        val canDrawFromDeck = ArcanaGameEngine.canBeggarDrawFromDeck(game, currentPlayer.id)
        val atCap = currentPlayer.hand.size >= 4
        AlertDialog(
            onDismissRequest = { showBeggarPicker = false },
            containerColor = ObsidianElevated,
            title = { Text("Mendigo (${currentPlayer.hand.size}/4)", color = ArcaneAmber) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (atCap) {
                        Text(
                            "Límite 4/4 cartas.",
                            color = ArcaneCrimson,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            if (canDrawFromDeck) "Roba o pide 1 carta:" else "Pide 1 carta:",
                            color = ParchmentText,
                            fontSize = 13.sp
                        )
                        if (canDrawFromDeck) {
                            Button(
                                onClick = {
                                    viewModel.beggarDrawFromDeck(1)
                                    showBeggarPicker = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("beggar_draw_deck_button")
                            ) {
                                Text("ROBAR (${currentPlayer.hand.size}/4)", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        donors.forEach { d ->
                            Button(
                                onClick = {
                                    val givenCard = d.hand.lastOrNull { !game.isCardLocked(it.id) } ?: return@Button
                                    viewModel.resolveBeggarTransfer(d.id, givenCard.id)
                                    showBeggarPicker = false
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("${d.name} (${d.hand.size} cartas)")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBeggarPicker = false }) { Text("CERRAR", color = AntiqueGoldBright) } }
        )
    }

    inspectedSpecial?.let { info ->
        SkillDetailDialog(
            skill = info.skill,
            isFromSpecialDeckCard = true,
            specialDeckIndex = info.specialDeckIndex,
            onDismiss = { inspectedSpecial = null }
        )
    }
    if (showHistory) {
        HistoryDialog(
            history = ArcanaPaceController.publicHistory(game.history),
            onDeleteEntry = { viewModel.deleteEnCasaHistoryEntry(it) },
            onDismiss = { showHistory = false }
        )
    }

    // Live Character Picker Dialog (tapping any player's character on the 3D table)
    editingCharacterPlayerId?.let { targetId ->
        val idx = game.players.indexOfFirst { it.id == targetId }
        val targetPlayer = game.players.getOrNull(idx)
        if (targetPlayer != null) {
            val occupied = remember(game.players) {
                game.players.mapIndexed { pIdx, p ->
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
                    viewModel.selectLiveCharacter(targetPlayer.id, ch.id, updatedName)
                },
                onRandomize = {
                    viewModel.randomizeLiveCharacter(targetPlayer.id)
                },
                favoriteCharacterIds = uiState.gameSettings.favoriteCharacterIds.toSet(),
                onToggleFavorite = { charId -> viewModel.toggleFavoriteCharacter(charId) },
                onDismiss = { editingCharacterPlayerId = null }
            )
        }
    }

    // Smart Medieval-Dark Pause Screen (stops bots/audio/animations/timers without losing progress)
    ArcanaPauseOverlay(
        visible = isPaused,
        isOnline = false,
        paceMode = uiState.gameSettings.paceMode,
        onPaceModeChange = { viewModel.setPaceMode(it) },
        learningModeEnabled = uiState.gameSettings.learningModeEnabled,
        onLearningModeChange = { viewModel.setLearningModeEnabled(it) },
        animationsEnabled = uiState.gameSettings.animationsEnabled,
        onAnimationsChange = { viewModel.setAnimationsEnabled(it) },
        onContinue = {
            interactionEpoch++
            viewModel.setLocalMatchPaused(false)
        },
        onExitMatch = {
            viewModel.setLocalMatchPaused(false)
            viewModel.navigateTo(AppDestination.Home)
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryDialog(
    history: List<HistoryEntry>,
    onDeleteEntry: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    ArcanaHistoryDialog(
        history = history,
        onDeleteEntry = onDeleteEntry,
        onDismiss = onDismiss
    )
}
