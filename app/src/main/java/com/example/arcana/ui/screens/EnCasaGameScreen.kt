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

    val isPrivacyVeil = game.phase == GamePhase.AWAITING_PASS_DEVICE && currentPlayer != null
    val isBotTurn = currentPlayer?.type == PlayerType.BOT
    val isHumanTurn = game.phase == GamePhase.PLAYING && currentPlayer?.type == PlayerType.HUMAN && !isPrivacyVeil

    val activeProc = game.pendingProcedure
    val procResponder = activeProc?.let { pr -> game.players.find { it.id == pr.currentResponderId } }
    val isBusquedaStep1TableSelect = game.phase == GamePhase.PROCEDURE_PAUSED &&
        activeProc?.type == PendingProcedureType.BUSQUEDA_COLORIDA &&
        !activeProc.revealReady &&
        procResponder?.type == PlayerType.HUMAN &&
        uiState.activeSkillPresentation == null &&
        uiState.activeColorSearch == null &&
        !uiState.isDrawSequenceActive &&
        uiState.activeOjoExchange == null &&
        uiState.busquedaSelectedTargetId == null
    val isOjoStep0TableSelect = game.phase == GamePhase.PROCEDURE_PAUSED &&
        activeProc?.type == PendingProcedureType.OJO_DE_SENU &&
        activeProc.step == 0 &&
        !activeProc.revealReady &&
        procResponder?.type == PlayerType.HUMAN &&
        uiState.activeSkillPresentation == null &&
        uiState.activeColorSearch == null &&
        !uiState.isDrawSequenceActive &&
        uiState.activeOjoExchange == null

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
                Icon(Icons.Rounded.History, contentDescription = "Historial", tint = AntiqueGold)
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
        skillAudio = viewModel.audio.skillAudio,
        isSelectingTableTarget = isBusquedaStep1TableSelect || isOjoStep0TableSelect,
        tableTargetPromptText = if (isOjoStep0TableSelect) {
            "Toca a un rival en la mesa para usar Ojo de Senu"
        } else {
            "Elige a un jugador de la mesa para que busque un color"
        },
        allowSelfTableTarget = !isOjoStep0TableSelect,
        onTableTargetClick = { targetId ->
            if (isOjoStep0TableSelect) viewModel.selectOjoTarget(targetId)
            else viewModel.selectBusquedaTarget(targetId)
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
        isInteractionLocked = uiState.isDrawSequenceActive || uiState.activeSkillPresentation?.skillId == SkillId.OJO_DE_SENU,
        activeNotification = uiState.activeNotification,
        hudMessageMs = uiState.gameSettings.hudMessageMs,
        isBotThinking = uiState.isBotThinking,
        thinkingBotName = uiState.thinkingBotName,
        animationsEnabled = uiState.gameSettings.animationsEnabled,
        reducedMotion = uiState.gameSettings.reducedMotion
    )

    // Mandatory Procedure Overlay:
    // - Hidden during active Ojo de Senu eagle scout or Búsqueda Colorida search/step-1 table select
    // - EL_ULTIMO ¡UNO! button is ALWAYS live & fair immediately!
    // - Decorative post-commit overlays (Blood Bond, Dome, activeOjoExchange) do NOT block decisions!
    val isUnoRaceProc = game.pendingProcedure?.type == PendingProcedureType.EL_ULTIMO
    if (game.phase == GamePhase.PROCEDURE_PAUSED &&
        game.pendingProcedure != null &&
        (isUnoRaceProc || (
            uiState.activeSkillPresentation == null &&
                uiState.activeColorSearch == null &&
                !uiState.isDrawSequenceActive
            )) &&
        !isBusquedaStep1TableSelect &&
        !isOjoStep0TableSelect
    ) {
        EnCasaProcedureDialog(
            game = game,
            viewModel = viewModel,
            unoBotReactedIds = uiState.unoBotReactedIds,
            unoHumanTappedId = uiState.unoHumanTappedId,
            busquedaSelectedTargetId = uiState.busquedaSelectedTargetId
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
            title = { Text("Maldición del Mendigo", color = ArcaneAmber) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (atCap) {
                        Text(
                            "Ya tienes 4 cartas (límite máximo de Maldición del Mendigo). No puedes recibir más cartas.",
                            color = ArcaneCrimson,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            if (canDrawFromDeck) {
                                "Los demás jugadores tienen 1 carta o no pueden entregar. Puedes robar del mazo (máx. 4 cartas) o pedir a un rival:"
                            } else {
                                "Elige qué jugador entrega 1 carta (límite máximo: 4 cartas en mano):"
                            },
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
                                Text("ROBAR DEL MAZO (${currentPlayer.hand.size}/4)", fontWeight = FontWeight.ExtraBold)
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
            history = game.history,
            onDeleteEntry = { viewModel.deleteEnCasaHistoryEntry(it) },
            onDismiss = { showHistory = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryDialog(
    history: List<HistoryEntry>,
    onDeleteEntry: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = {
            Column {
                Text("HISTORIAL DE PARTIDA", style = MaterialTheme.typography.titleLarge, color = AntiqueGoldBright)
                if (onDeleteEntry != null && history.isNotEmpty()) {
                    Text(
                        "Mantén pulsado un registro para eliminarlo.",
                        color = MutedAsh,
                        fontSize = 11.sp
                    )
                }
            }
        },
        text = {
            if (history.isEmpty()) {
                Text("No hay registros aún.", color = MutedAsh, fontSize = 13.sp)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(history.reversed(), key = { it.id }) { h ->
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        if (onDeleteEntry != null) pendingDeleteId = h.id
                                    }
                                )
                                .testTag("history_entry_${h.id}")
                        ) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("T${h.turnNumber} · ${h.category}", color = AntiqueGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(h.actorName, color = ArcaneShield, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(h.message, color = ParchmentText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("CERRAR", color = AntiqueGoldBright) } }
    )

    if (pendingDeleteId != null && onDeleteEntry != null) {
        ArcanaConfirmDeleteDialog(
            onConfirm = {
                onDeleteEntry(pendingDeleteId!!)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}
