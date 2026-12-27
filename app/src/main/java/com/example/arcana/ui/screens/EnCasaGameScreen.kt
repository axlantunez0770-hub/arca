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
    var isPaused by remember { mutableStateOf(false) }
    var interactionEpoch by remember { mutableIntStateOf(0) }
    var editingCharacterPlayerId by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE || event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                if (game.phase != GamePhase.FINISHED) {
                    isPaused = true
                    viewModel.audio.stopAllSfx()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.activity.compose.BackHandler(enabled = game.phase != GamePhase.FINISHED) {
        if (isPaused) {
            isPaused = false
        } else {
            isPaused = true
            viewModel.audio.stopAllSfx()
        }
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

    // 2. Multi-stage Victory Ceremony & Match Finished Screen (shared with Online)
    if (game.phase == GamePhase.FINISHED) {
        val reducedMotion = uiState.gameSettings.reducedMotion || !uiState.gameSettings.animationsEnabled
        val winnerIdx = game.players.indexOfFirst { it.id == game.winnerId }.coerceAtLeast(0)
        val backdropViewer = game.players.getOrNull(winnerIdx) ?: game.players.firstOrNull()
        com.example.arcana.ui.components.ArcanaVictoryCinematic(
            game = game,
            reducedMotion = reducedMotion,
            inventoryNote = inventory.details,
            primaryActionLabel = "MENÚ PRINCIPAL",
            secondaryActionLabel = "NUEVA",
            onPrimaryAction = { viewModel.navigateTo(AppDestination.Home) },
            onSecondaryAction = { viewModel.navigateTo(AppDestination.SetupMatch) },
            onShowHistory = { showHistory = true },
            tableBackdrop = {
                ArcanaTableView(
                    title = "EN CASA · FIN",
                    subtitle = game.finishReason.ifBlank { "Partida finalizada" },
                    game = game,
                    viewerPlayer = backdropViewer,
                    anchorPlayerId = backdropViewer?.id,
                    isViewerTurn = false,
                    isInteractionLocked = true,
                    reducedMotion = true,
                    onBack = {},
                    onPlayCards = {},
                    onDrawCard = {},
                    onPassTurn = {},
                    onInspectSpecial = {}
                )
            }
        )
        if (showHistory) {
            HistoryDialog(
                history = game.history,
                players = game.players,
                matchAwards = game.matchAwards,
                onDeleteEntry = { viewModel.deleteEnCasaHistoryEntry(it) },
                onDismiss = { showHistory = false }
            )
        }
        return
    }

    val isPrivacyVeil = game.phase == GamePhase.AWAITING_PASS_DEVICE && currentPlayer != null
    val isBotTurn = currentPlayer?.type == PlayerType.BOT
    val isHumanTurn = game.phase == GamePhase.PLAYING && currentPlayer?.type == PlayerType.HUMAN && !isPrivacyVeil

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

    Box(modifier = Modifier.fillMaxSize()) {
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
        hudMessageMs = uiState.gameSettings.hudMessageMs,
        isBotThinking = uiState.isBotThinking,
        thinkingBotName = uiState.thinkingBotName,
        animationsEnabled = uiState.gameSettings.animationsEnabled,
        reducedMotion = uiState.gameSettings.reducedMotion,
        isPaused = isPaused,
        onAvatarClick = { clickedPlayerId ->
            interactionEpoch++
            editingCharacterPlayerId = clickedPlayerId
        },
        onUserInteract = { interactionEpoch++ }
    )

    if (isAnyTableTargetSelect && validTableTargetIds != null && validTableTargetIds.isNotEmpty()) {
        ArcanaQuickTargetBar(
            prompt = tablePromptText,
            players = game.players,
            validTargetIds = validTableTargetIds,
            selectedTargetIds = if (isJuicioStep0TableSelect) juicioTableSelection.toSet() else emptySet(),
            confirmText = if (isJuicioStep0TableSelect && juicioTableSelection.size == 2) "CONFIRMAR SELECCIÓN" else null,
            onConfirm = if (isJuicioStep0TableSelect && juicioTableSelection.size == 2) {
                { viewModel.selectJuicioPlayers(juicioTableSelection[0], juicioTableSelection[1]) }
            } else null,
            onSelectTarget = { targetId ->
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
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
    }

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
        !isAnyTableTargetSelect
    ) {
        EnCasaProcedureDialog(
            game = game,
            viewModel = viewModel,
            unoBotReactedIds = uiState.unoBotReactedIds,
            unoHumanTappedId = uiState.unoHumanTappedId,
            busquedaSelectedTargetId = uiState.busquedaSelectedTargetId
        )
    }

    // Shared Beggar Curse Transfer / Deck-Draw Dialog (identical to Online Mode!)
    if (showBeggarPicker && currentPlayer != null) {
        val donors = ArcanaGameEngine.beggarEligibleDonors(game, currentPlayer.id)
        val canDrawFromDeck = ArcanaGameEngine.canBeggarDrawFromDeck(game, currentPlayer.id)
        ArcanaBeggarDialog(
            currentHandSize = currentPlayer.hand.size,
            donors = donors,
            allPlayers = game.players,
            canDrawFromDeck = canDrawFromDeck,
            donorCardCount = { d -> d.hand.count { !game.isCardLocked(it.id) } },
            onDrawFromDeck = {
                viewModel.beggarDrawFromDeck(1)
                showBeggarPicker = false
            },
            onSelectDonor = { d ->
                val givenCard = d.hand.lastOrNull { !game.isCardLocked(it.id) }
                if (givenCard != null) {
                    viewModel.resolveBeggarTransfer(d.id, givenCard.id)
                }
                showBeggarPicker = false
            },
            onDismiss = { showBeggarPicker = false }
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
            players = game.players,
            matchAwards = game.matchAwards,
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
                onDismiss = { editingCharacterPlayerId = null }
            )
        }
    }

    // Smart Medieval-Dark Pause Screen (stops audio/animations/timers without losing progress)
    ArcanaPauseOverlay(
        visible = isPaused,
        isOnline = false,
        onContinue = {
            interactionEpoch++
            isPaused = false
        },
        onExitMatch = {
            isPaused = false
            viewModel.navigateTo(AppDestination.Home)
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryDialog(
    history: List<HistoryEntry>,
    players: List<Player> = emptyList(),
    matchAwards: List<MatchAward> = emptyList(),
    onDeleteEntry: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = historial, 1 = registro de partida

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (selectedTab == 1) "REGISTRO DE LA PARTIDA" else "HISTORIAL DE PARTIDA",
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGoldBright
                )
                if (matchAwards.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            label = { Text("HISTORIAL", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = { Text("PREMIOS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                } else if (onDeleteEntry != null && history.isNotEmpty()) {
                    Text(
                        "Mantén pulsado un registro para eliminarlo.",
                        color = MutedAsh,
                        fontSize = 11.sp
                    )
                }
            }
        },
        text = {
            if (selectedTab == 1 && matchAwards.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        com.example.arcana.ui.components.MatchRecordSection(awards = matchAwards)
                    }
                }
            } else if (history.isEmpty()) {
                Text("No hay registros aún.", color = MutedAsh, fontSize = 13.sp)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(history.reversed(), key = { it.id }) { h ->
                        val actorIdx = players.indexOfFirst {
                            it.name.equals(h.actorName, ignoreCase = true)
                        }
                        val actor = players.getOrNull(actorIdx)
                        val actorChar = if (actor != null) {
                            ArcanaCharacters.resolve(actor.characterId, actorIdx.coerceAtLeast(0))
                        } else null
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
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (actorChar != null) {
                                    com.example.arcana.ui.components.CharacterPortraitBox(
                                        character = actorChar,
                                        selected = false,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("T${h.turnNumber} · ${h.category}", color = AntiqueGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (actorChar != null) "${h.actorName} (${actorChar.defaultName})" else h.actorName,
                                            color = actorChar?.glow ?: ArcaneShield,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(h.message, color = ParchmentText, fontSize = 12.sp)
                                }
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
