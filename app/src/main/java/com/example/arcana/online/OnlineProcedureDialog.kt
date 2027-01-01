package com.example.arcana.online

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.ui.components.ArcanaCardView
import com.example.arcana.ui.components.ArcanaLockedCardBack
import com.example.arcana.ui.components.ArcanaSkillEmblem
import com.example.arcana.ui.components.BlackCardColorWheel
import com.example.arcana.ui.components.ColorSearchWheel
import com.example.arcana.ui.components.ForbiddenColorWheel
import com.example.arcana.ui.components.MezclaImperfectaSelectorPanel
import com.example.arcana.ui.components.SkillPlainGuideBlock
import com.example.arcana.ui.components.RuletaRusaCinematicOverlay
import com.example.arcana.ui.components.SkillThematicAnimation
import com.example.arcana.ui.components.TavernMiniAvatar
import com.example.arcana.ui.components.TavernSeatThemes
import com.example.arcana.ui.components.skillIconFor
import com.example.arcana.ui.components.skillVisualTheme
import com.example.ui.theme.*

import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.ui.components.RouletteShotPresentation

@Composable
fun OnlineProcedureDialog(
    room: OnlineRoomSnapshot,
    selfUid: String,
    myHand: List<ArcanaCard>,
    gameSettings: GameSettings = GameSettings.DEFAULT,
    skillAudio: ArcanaSkillAudio? = null,
    activeShot: RouletteShotPresentation? = null,
    onSend: (
        OnlineActionType,
        cardIds: List<String>?,
        targetId: String?,
        secondTargetId: String?,
        color: CardColor?,
        direction: TurnDirection?,
        flag: Boolean?
    ) -> Unit
) {
    val proc = room.pendingProcedurePublic ?: return
    val selfSeat = room.players.find { it.uid == selfUid } ?: return
    val responder = room.players.find { it.id == proc.currentResponderId }
    val others = room.players.filter { it.id != selfSeat.id }
    val skillId = proc.skillSlotNumber?.let { SkillId.fromSlot(it) }
    val theme = skillVisualTheme(skillId)
    val meta = proc.skillSlotNumber?.let { SkillLibrary.bySlot(it, gameSettings.skillOverrides) }

    // Shared 6-phase cinematic Ruleta Rusa presentation (server/host stays 100% authoritative!)
    if (proc.type == PendingProcedureType.RULETA_RUSA) {
        val fakePlayers = remember(room.players) {
            room.players.map { seat ->
                Player(
                    id = seat.id,
                    name = seat.name,
                    type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                    difficulty = seat.difficulty,
                    characterId = seat.characterId
                )
            }
        }
        val readOnlyGame = remember(room.roomCode, room.turnNumber, room.direction, room.activeColor, fakePlayers) {
            EnCasaGameState(
                matchId = room.roomCode,
                players = fakePlayers,
                selectedSkillSlots = room.selectedSkillSlots,
                currentPlayerIndex = room.currentPlayerIndex,
                direction = room.direction,
                activeColor = room.activeColor,
                turnNumber = room.turnNumber,
                phase = GamePhase.PROCEDURE_PAUSED
            )
        }
        val resolvedShooterId = proc.currentResponderId?.takeIf { it.isNotBlank() }
            ?: proc.rouletteParticipantIds.firstOrNull { it != proc.activatorPlayerId }
            ?: room.players.firstOrNull { it.id != proc.activatorPlayerId }?.id
        val readOnlyProc = remember(proc, resolvedShooterId) {
            PendingProcedure(
                id = proc.id,
                type = proc.type,
                activatorPlayerId = proc.activatorPlayerId,
                skillSlotNumber = proc.skillSlotNumber,
                skillName = proc.skillName,
                step = proc.step,
                currentResponderId = resolvedShooterId,
                statusMessage = proc.statusMessage,
                revealReady = proc.revealReady,
                revealSummary = proc.revealSummary,
                penalizedPlayerIds = proc.penalizedPlayerIds,
                currentChamber = proc.currentChamber,
                bulletChamber = -1, // NEVER sent or exposed to clients!
                rouletteParticipantIds = proc.rouletteParticipantIds,
                rouletteShooterId = resolvedShooterId
            )
        }
        val canConfigure = proc.step == 0 && !proc.revealReady && selfSeat.id == proc.activatorPlayerId
        val canFire = proc.step == 1 && !proc.revealReady && selfSeat.id == resolvedShooterId
        RuletaRusaCinematicOverlay(
            game = readOnlyGame,
            proc = readOnlyProc,
            settings = gameSettings,
            skillAudio = skillAudio,
            activeShot = activeShot,
            canHumanConfigure = canConfigure,
            canHumanFire = canFire,
            onConfigureRoulette = { _, starter ->
                onSend(OnlineActionType.SET_ROULETTE_STARTER, null, starter, null, null, null, null)
            },
            onFireTrigger = { shooterId ->
                onSend(OnlineActionType.FIRE_ROULETTE, null, shooterId, null, null, null, null)
            },
            onAcknowledgeClosing = {
                onSend(OnlineActionType.ACK_PROCEDURE_REVEAL, null, null, null, null, null, null)
            }
        )
        return
    }
    val lockedIds = remember(room.lockedCards) { room.lockedCards.map { it.cardId }.toSet() }
    val unlockedHand = remember(myHand, lockedIds) { myHand.filterNot { it.id in lockedIds } }

    val isEligibleUno = proc.type == PendingProcedureType.EL_ULTIMO &&
        !proc.revealReady &&
        proc.unoRaceActive &&
        selfSeat.id != proc.activatorPlayerId &&
        (proc.unoEligiblePlayerIds.isEmpty() || selfSeat.id in proc.unoEligiblePlayerIds)

    val isMyTurn = if (proc.revealReady) {
        proc.activatorPlayerId == selfSeat.id
    } else {
        proc.currentResponderId == selfSeat.id ||
            isEligibleUno ||
            (proc.type == PendingProcedureType.CHOOSE_COLOR_WHEEL && proc.activatorPlayerId == selfSeat.id)
    }

    var showInstructions by remember(proc.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.5.dp, theme.primary)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (skillId != null) {
                        ArcanaSkillEmblem(skillId = skillId, size = 64.dp)
                    } else {
                        SkillThematicAnimation(skillId, modifier = Modifier.fillMaxSize())
                        Icon(
                            skillIconFor(meta?.symbolKey),
                            contentDescription = proc.skillName,
                            tint = AntiqueGoldBright,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    proc.skillName.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGoldBright,
                    textAlign = TextAlign.Center
                )
                if (skillId != null && meta != null && meta.durationLabel.contains("turno", ignoreCase = true)) {
                    val mode = SkillLibrary.durationModeFor(skillId)
                    val modeLabel = if (mode == DurationMode.SEQUENTIAL) "DURACIÓN SECUENCIAL (SEC.)" else "DURACIÓN UNITARIA (UNIT.)"
                    Surface(
                        color = theme.primary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.65f))
                    ) {
                        Text(
                            modeLabel,
                            color = AntiqueGoldBright,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                if (meta != null) {
                    TextButton(onClick = { showInstructions = !showInstructions }) {
                        Icon(
                            if (showInstructions) Icons.Rounded.ExpandLess else Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ArcaneShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (showInstructions) "OCULTAR INSTRUCCIONES" else "VER INSTRUCCIONES",
                            color = ArcaneShield,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    AnimatedVisibility(visible = showInstructions) {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SkillPlainGuideBlock(
                                skill = meta,
                                compact = true,
                                includeName = false,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (proc.totalRequired > 0 && !proc.revealReady && proc.type in setOf(
                        PendingProcedureType.MALA_SELECCION,
                        PendingProcedureType.QUIEN_DA_MAS,
                        PendingProcedureType.EL_MAS_AMADO,
                        PendingProcedureType.EQUILIBRIO_PERFECTO
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { (proc.submittedCount.toFloat() / proc.totalRequired.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = theme.primary,
                            trackColor = ObsidianSurface
                        )
                        Text("${proc.submittedCount}/${proc.totalRequired}", color = AntiqueGoldBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (proc.revealReady) {
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (proc.type == PendingProcedureType.LA_ULTIMA_MENTIRA) {
                                com.example.arcana.ui.components.UltimaMentiraRevealCard(
                                    revealedCard = proc.revealedMentiraCard,
                                    requestedColor = proc.publicSelectedColor,
                                    declaredColor = proc.claimedColor,
                                    claimedHasRequested = proc.claimedHasColor
                                )
                            }
                            Text(
                                proc.revealSummary.ifBlank { proc.statusMessage },
                                color = ParchmentText,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    val hasQdmChart = proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.quienDaMasScores.isNotEmpty()
                    var qdmMinElapsed by remember(proc.id) { mutableStateOf(!hasQdmChart) }
                    if (hasQdmChart) {
                        val chartPlayers = remember(room.players) {
                            room.players.map { seat ->
                                Player(
                                    id = seat.id,
                                    name = seat.name,
                                    type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                                    characterId = seat.characterId
                                )
                            }
                        }
                        com.example.arcana.ui.components.QuienDaMasResultsChart(
                            procId = proc.id,
                            players = chartPlayers,
                            scores = proc.quienDaMasScores,
                            penalizedPlayerIds = proc.penalizedPlayerIds,
                            tiedPlayerIds = proc.tiedPlayerIds,
                            potCount = proc.quienDaMasPotCount,
                            activatorPlayerId = proc.activatorPlayerId,
                            onMinDurationElapsed = { qdmMinElapsed = it }
                        )
                    }
                    if (isMyTurn) {
                        Button(
                            onClick = { onSend(OnlineActionType.ACK_PROCEDURE_REVEAL, null, null, null, null, null, null) },
                            enabled = qdmMinElapsed,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("online_proc_ack_button")
                        ) {
                            Text(if (qdmMinElapsed) "CONTINUAR" else "REVELANDO…", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(if (qdmMinElapsed) "Esperando…" else "Mostrando resultados…", color = MutedAsh, fontSize = 12.sp)
                    }
                } else if (!isMyTurn) {
                    Text(
                        responder?.name?.let { "$it…" } ?: "Esperando…",
                        color = MutedAsh,
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(0.6f).height(4.dp).clip(RoundedCornerShape(4.dp)),
                        color = theme.primary,
                        trackColor = ObsidianSurface
                    )
                } else {
                    when (proc.type) {
                        PendingProcedureType.CHOOSE_COLOR_WHEEL -> BlackCardColorWheel(
                            disabledColor = proc.excludedColorOverride ?: room.activeColor,
                            onSelectColor = { c ->
                                onSend(OnlineActionType.RESOLVE_COLOR_WHEEL, null, null, null, c, null, null)
                            }
                        )
                        PendingProcedureType.COLOR_PROHIBIDO -> ForbiddenColorWheel(onSelectColor = { c ->
                            onSend(OnlineActionType.RESOLVE_COLOR_PROHIBIDO, null, null, null, c, null, null)
                        })
                        PendingProcedureType.VINCULO_DE_SANGRE -> PlayerPickerList(others) { id ->
                            onSend(OnlineActionType.RESOLVE_VINCULO, null, id, null, null, null, null)
                        }
                        PendingProcedureType.BAJO_CERO -> PlayerPickerList(others) { id ->
                            onSend(OnlineActionType.RESOLVE_BAJO_CERO, null, id, null, null, null, null)
                        }
                        PendingProcedureType.MALDICION_DEL_MENDIGO -> PlayerPickerList(others) { id ->
                            onSend(OnlineActionType.RESOLVE_MENDIGO, null, id, null, null, null, null)
                        }
                        PendingProcedureType.DOMO_IMPENETRABLE -> Button(
                            onClick = { onSend(OnlineActionType.RESOLVE_DOMO, null, proc.activatorPlayerId, null, null, null, null) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("ACTIVAR DOMO EN MÍ", fontWeight = FontWeight.Bold) }
                        PendingProcedureType.MALA_FORTUNA -> PlayerPickerList(others) { id ->
                            onSend(OnlineActionType.RESOLVE_MALA_FORTUNA, null, id, null, null, null, null)
                        }
                        PendingProcedureType.EL_ULTIMO -> {
                            val eligibleIds = proc.unoEligiblePlayerIds.ifEmpty {
                                room.players.filter { it.id != proc.activatorPlayerId }.map { it.id }
                            }
                            val alreadyResponded = selfSeat.id in proc.unoResponseOrder
                            val activatorName = room.players.find { it.id == proc.activatorPlayerId }?.name ?: "Activador"
                            Text(
                                "Activador excluido: $activatorName",
                                color = ArcaneShield,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = { onSend(OnlineActionType.REGISTER_UNO_RESPONSE, null, selfSeat.id, null, null, null, null) },
                                enabled = selfSeat.id in eligibleIds && !alreadyResponded,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (alreadyResponded) ArcaneShield else ArcaneCrimson,
                                    contentColor = ParchmentText
                                ),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.size(136.dp)
                            ) {
                                Text(
                                    if (alreadyResponded) "¡LISTO!" else "¡UNO!",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                eligibleIds.forEach { eid ->
                                    val seat = room.players.find { it.id == eid }
                                    val orderIdx = proc.unoResponseOrder.indexOf(eid)
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (orderIdx >= 0) ArcaneShield else ObsidianCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(seat?.name ?: eid, color = ParchmentText, fontSize = 12.sp)
                                            Text(
                                                if (orderIdx >= 0) "${orderIdx + 1}.º" else "ESPERANDO…",
                                                color = if (orderIdx >= 0) AntiqueGoldBright else MutedAsh,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        PendingProcedureType.EL_MAS_AMADO -> PlayerPickerList(others) { id ->
                            onSend(OnlineActionType.SUBMIT_EL_MAS_AMADO_VOTE, null, id, null, null, null, null)
                        }
                        PendingProcedureType.ROTACION_DE_MAZOS -> DirectionPickerRow { dir ->
                            onSend(OnlineActionType.RESOLVE_ROTACION, null, null, null, null, dir, null)
                        }
                        PendingProcedureType.GOLPE_EN_CADENA -> {
                            if (proc.step == 0) {
                                DirectionPickerRow { dir ->
                                    onSend(OnlineActionType.START_GOLPE_CADENA, null, null, null, null, dir, null)
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { onSend(OnlineActionType.STEP_GOLPE_CADENA, null, null, null, null, null, false) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("PASAR (+${proc.chainPenalty + 2})", fontSize = 12.sp) }
                                    Button(
                                        onClick = { onSend(OnlineActionType.STEP_GOLPE_CADENA, null, null, null, null, null, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("ACEPTAR (+${proc.chainPenalty})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        PendingProcedureType.RULETA_RUSA -> {
                            if (proc.step == 0) {
                                val nonActivators = room.players.filter { it.id != proc.activatorPlayerId }
                                Text(
                                    "El activador queda excluido. Elige quién inicia la ruleta:",
                                    color = ArcaneShield,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                PlayerPickerList(nonActivators) { id ->
                                    onSend(OnlineActionType.SET_ROULETTE_STARTER, null, id, null, null, null, null)
                                }
                            } else {
                                val shooter = room.players.find { it.id == proc.currentResponderId } ?: selfSeat
                                Text("Cámara ${proc.currentChamber.coerceIn(0, ArcanaGameEngine.DEFAULT_ROULETTE_CHAMBERS - 1) + 1} / ${ArcanaGameEngine.DEFAULT_ROULETTE_CHAMBERS}", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                                if (shooter.isBot || selfSeat.isBot || shooter.id != selfSeat.id) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF3A0F18),
                                        border = BorderStroke(1.3.dp, ArcaneCrimson),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (shooter.isBot) {
                                                "¡ATENCIÓN! ${shooter.name} (BOT) va a disparar automáticamente…"
                                            } else {
                                                "Turno de ${shooter.name} para apretar el gatillo…"
                                            },
                                            color = Color(0xFFFFC4CE),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = { onSend(OnlineActionType.FIRE_ROULETTE, null, selfSeat.id, null, null, null, null) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("DISPARAR TAMBOR", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        PendingProcedureType.MALA_SELECCION -> {
                            if (proc.step == 0) {
                                ColorPickerRow { c ->
                                    onSend(OnlineActionType.SUBMIT_MALA_SELECCION_COLOR, null, null, null, c, null, null)
                                }
                            } else {
                                val validColored = remember(unlockedHand) {
                                    unlockedHand.filter {
                                        it.color != null &&
                                            it.color in CardColor.PLAYABLE_COLORS &&
                                            !(it.kind == CardKind.SPECIAL && it.color == CardColor.NEGRO)
                                    }
                                }
                                Text("Elige 1 carta de color", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                if (validColored.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(validColored, key = { it.id }) { card ->
                                            ArcanaCardView(
                                                card = card,
                                                width = 62.dp,
                                                height = 92.dp,
                                                onClick = {
                                                    onSend(OnlineActionType.SUBMIT_MALA_SELECCION_CARD, listOf(card.id), null, null, null, null, null)
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { onSend(OnlineActionType.SUBMIT_MALA_SELECCION_CARD, listOf("NONE"), null, null, null, null, null) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = ParchmentText),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) { Text("SIN COLOR (+4)", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        PendingProcedureType.QUIEN_DA_MAS -> {
                            val numeric = remember(unlockedHand) { unlockedHand.filter { it.kind == CardKind.NUMERIC } }
                            val quota = proc.quienDaMasQuota ?: 3
                            val required = minOf(quota, numeric.size)
                            var selected by remember(proc.id, numeric.size, quota) { mutableStateOf(emptySet<String>()) }
                            Text("Elige $required numérica(s)", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(numeric, key = { it.id }) { card ->
                                    val isSel = card.id in selected
                                    ArcanaCardView(
                                        card = card,
                                        width = 62.dp,
                                        height = 92.dp,
                                        selected = isSel,
                                        onClick = {
                                            selected = if (isSel) selected - card.id
                                            else if (selected.size < required) selected + card.id
                                            else selected
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = { onSend(OnlineActionType.SUBMIT_QUIEN_DA_MAS, selected.toList(), null, null, null, null, null) },
                                enabled = selected.size == required,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("APORTAR (${selected.size}/$required)", fontWeight = FontWeight.Bold)
                            }
                        }
                        PendingProcedureType.BUSQUEDA_COLORIDA -> {
                            var selectedTargetId by remember(proc.id) { mutableStateOf<String?>(null) }
                            var chosenColor by remember(proc.id) { mutableStateOf<CardColor?>(null) }
                            val validPlayers = remember(room.players) { room.players.filter { it.id.isNotBlank() } }
                            val selectedTarget = validPlayers.find { it.id == selectedTargetId }
                            val anchorIdx = remember(room.players, selfSeat.id) {
                                room.players.indexOfFirst { it.id == selfSeat.id }.coerceAtLeast(0)
                            }
                            if (selectedTarget == null) {
                                Text("PASO 1/2 · Selecciona al jugador objetivo:", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    validPlayers.forEachIndexed { idx, p ->
                                        val relIdx = (idx - anchorIdx + room.players.size) % room.players.size.coerceAtLeast(1)
                                        val seatTheme = TavernSeatThemes.forRelativeSeat(relIdx)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(seatTheme.deep.copy(alpha = 0.35f))
                                                .border(1.4.dp, seatTheme.glow.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                                                .clickable { selectedTargetId = p.id }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            TavernMiniAvatar(relSeatIndex = relIdx, size = 42.dp, characterId = p.characterId)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(p.name, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                                Text("${seatTheme.label} · ${p.handCount} cartas", color = seatTheme.rim.copy(alpha = 0.85f), fontSize = 11.sp)
                                            }
                                            Icon(Icons.Rounded.ChevronRight, null, tint = seatTheme.rim)
                                        }
                                    }
                                }
                            } else {
                                val targetIdx = room.players.indexOfFirst { it.id == selectedTarget.id }.coerceAtLeast(0)
                                val relIdx = (targetIdx - anchorIdx + room.players.size) % room.players.size.coerceAtLeast(1)
                                val seatTheme = TavernSeatThemes.forRelativeSeat(relIdx)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("PASO 2/2 · Elige el color", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    TextButton(onClick = { selectedTargetId = null; chosenColor = null }) {
                                        Text("CAMBIAR", color = seatTheme.rim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(seatTheme.deep.copy(alpha = 0.38f))
                                        .border(1.5.dp, chosenColor?.let { cardColorAccent(it) } ?: seatTheme.glow, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TavernMiniAvatar(relSeatIndex = relIdx, size = 38.dp, highlighted = true, characterId = selectedTarget.characterId)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(selectedTarget.name, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            chosenColor?.let { "Buscará ${it.label.uppercase()} en el mazo" } ?: "Toca un cuadrante",
                                            color = chosenColor?.let { cardColorAccent(it) } ?: MutedAsh,
                                            fontSize = 11.sp
                                        )
                                    }
                                    chosenColor?.let { cc ->
                                        Box(Modifier.size(20.dp).clip(CircleShape).background(cardColorPair(cc).first).border(1.5.dp, Color.White, CircleShape))
                                    }
                                }
                                ColorSearchWheel(selectedColor = chosenColor, onSelectColor = { chosenColor = it }, wheelSize = 200.dp)
                                Button(
                                    onClick = {
                                        val c = chosenColor ?: return@Button
                                        onSend(OnlineActionType.RESOLVE_BUSQUEDA, null, selectedTarget.id, null, c, null, null)
                                    },
                                    enabled = chosenColor != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = chosenColor?.let { cardColorAccent(it) } ?: AntiqueGold,
                                        contentColor = if (chosenColor == CardColor.AMARILLO) Color(0xFF1F1605) else Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(
                                        chosenColor?.let { "BUSCAR ${it.label.uppercase()}" } ?: "SELECCIONA UN COLOR",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        PendingProcedureType.DIVIDE_Y_VENCERAS -> {
                            val countToReturn = (unlockedHand.size / 2).coerceAtLeast(if (unlockedHand.isEmpty()) 0 else 1)
                            var chosen by remember(proc.id) { mutableStateOf(emptySet<String>()) }
                            Text("Elige $countToReturn carta(s) desbloqueadas para devolver:", color = MutedAsh, fontSize = 12.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(unlockedHand, key = { it.id }) { card ->
                                    val isSel = card.id in chosen
                                    ArcanaCardView(
                                        card = card,
                                        width = 62.dp,
                                        height = 92.dp,
                                        selected = isSel,
                                        onClick = {
                                            chosen = if (isSel) chosen - card.id
                                            else if (chosen.size < countToReturn) chosen + card.id
                                            else chosen
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = { onSend(OnlineActionType.RESOLVE_DIVIDE, chosen.toList(), null, null, null, null, null) },
                                enabled = chosen.size == countToReturn,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("DEVOLVER (${chosen.size}/$countToReturn)", fontWeight = FontWeight.Bold) }
                        }
                        PendingProcedureType.LA_ULTIMA_MENTIRA -> {
                            val targetSeat = room.players.find { it.id == proc.targetPlayerId }
                            val activatorSeat = room.players.find { it.id == proc.activatorPlayerId }
                            val myLockedIds = remember(room.lockedCards) { room.lockedCards.map { it.cardId }.toSet() }
                            val myUnlocked = remember(myHand, myLockedIds) { myHand.filterNot { it.id in myLockedIds } }
                            // Remember my own chosen card ONLY locally on my own device until revealReady!
                            var localPickedCardId by remember(proc.id) { mutableStateOf<String?>(null) }
                            val myPrivatePicked = remember(myUnlocked, localPickedCardId) {
                                myUnlocked.firstOrNull { it.id == localPickedCardId }
                            }
                            com.example.arcana.ui.components.UltimaMentiraProcedureBody(
                                step = proc.step,
                                requestedColor = proc.publicSelectedColor,
                                declaredColor = proc.claimedColor,
                                claimedHasRequested = proc.claimedHasColor,
                                targetName = targetSeat?.name ?: "Participante",
                                activatorName = activatorSeat?.name ?: "Retador",
                                otherPlayers = others.map { it.id to it.name },
                                privateTargetHand = if (proc.step == 1 && targetSeat?.uid == selfUid) myUnlocked else emptyList(),
                                privateSelectedCard = if (proc.step == 2 && targetSeat?.uid == selfUid) myPrivatePicked else null,
                                onSetupChallenge = { tId, c ->
                                    onSend(OnlineActionType.SUBMIT_MENTIRA_SETUP, null, tId, null, c, null, null)
                                },
                                onSelectSecretCard = { cardId ->
                                    localPickedCardId = cardId
                                    onSend(OnlineActionType.SUBMIT_MENTIRA_SELECT_CARD, listOf(cardId), null, null, null, null, null)
                                },
                                onDeclareColor = { c ->
                                    onSend(OnlineActionType.SUBMIT_MENTIRA_DECLARE_COLOR, null, null, null, c, null, null)
                                },
                                onDeclareClaim = { hasRequested ->
                                    onSend(OnlineActionType.SUBMIT_MENTIRA_CLAIM, null, null, null, null, null, hasRequested)
                                },
                                onDecision = { accepts ->
                                    onSend(OnlineActionType.RESOLVE_MENTIRA, null, null, null, null, null, accepts)
                                }
                            )
                        }
                        PendingProcedureType.JUICIO_FINAL -> {
                            if (proc.step == 0) {
                                var first by remember(proc.id) { mutableStateOf<String?>(null) }
                                PlayerPickerList(room.players.filter { it.id != first }) { picked ->
                                    if (first == null) first = picked
                                    else onSend(OnlineActionType.SELECT_JUICIO_PLAYERS, null, first, picked, null, null, null)
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onSend(OnlineActionType.SUBMIT_JUICIO_CHOICE, null, null, null, null, null, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("DELATAR", fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { onSend(OnlineActionType.SUBMIT_JUICIO_CHOICE, null, null, null, null, null, false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("CALLAR", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        PendingProcedureType.OJO_DE_SENU -> {
                            if (proc.step == 0) {
                                PlayerPickerList(others) { id ->
                                    onSend(OnlineActionType.SELECT_OJO_TARGET, null, id, null, null, null, null)
                                }
                            } else {
                                val targetSeat = room.players.find { it.id == proc.targetPlayerId }
                                val targetLocked = room.lockedCards.count { it.ownerPlayerId == proc.targetPlayerId }
                                val targetUnlockedCount = ((targetSeat?.handCount ?: 0) - targetLocked).coerceAtLeast(0)
                                val maxSwap = minOf(1, unlockedHand.size, targetUnlockedCount)
                                var give by remember(proc.id) { mutableStateOf(emptySet<String>()) }
                                Text(
                                    text = if (maxSwap == 0) "Observar (0 ↔ 0)" else "Intercambio secreto (0 ↔ 0 o 1 ↔ 1)",
                                    color = AntiqueGoldBright,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(unlockedHand, key = { it.id }) { card ->
                                        ArcanaCardView(
                                            card = card,
                                            width = 62.dp,
                                            height = 92.dp,
                                            selected = card.id in give,
                                            onClick = {
                                                give = if (card.id in give) give - card.id
                                                else if (give.size < maxSwap) give + card.id
                                                else give
                                            }
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onSend(OnlineActionType.RESOLVE_OJO_EXCHANGE, give.toList(), null, null, null, null, null) },
                                    enabled = give.size <= maxSwap,
                                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(
                                        if (give.isEmpty()) "SOLO OBSERVAR" else "INTERCAMBIAR 1 ↔ 1",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        PendingProcedureType.MEZCLA_IMPERFECTA -> {
                            val projectedPlayers = remember(room.players) {
                                room.players.map { seat ->
                                    Player(
                                        id = seat.id,
                                        name = seat.name,
                                        type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                                        difficulty = seat.difficulty,
                                        isConnected = seat.connected,
                                        toolCardCount = seat.handCount
                                    )
                                }
                            }
                            val lockedCounts = remember(room.lockedCards, room.players) {
                                room.players.associate { s -> s.id to room.lockedCards.count { it.ownerPlayerId == s.id } }
                            }
                            val unlockedCounts = remember(room.players, lockedCounts) {
                                room.players.associate { s -> s.id to (s.handCount - (lockedCounts[s.id] ?: 0)).coerceAtLeast(0) }
                            }
                            val totalUnlocked = unlockedCounts.values.sum()
                            val n = projectedPlayers.size.coerceAtLeast(1)
                            val rem = totalUnlocked % n
                            val needFewer = if (rem == 0) 0 else n - rem
                            var fewer by remember(proc.id) { mutableStateOf(emptySet<String>()) }

                            MezclaImperfectaSelectorPanel(
                                players = projectedPlayers,
                                lockedCounts = lockedCounts,
                                unlockedCountProvider = { p -> unlockedCounts[p.id] ?: 0 },
                                activatorPlayerId = proc.activatorPlayerId,
                                canInteract = true,
                                selectedFewerIds = fewer,
                                onTogglePlayer = { pid ->
                                    fewer = if (pid in fewer) fewer - pid
                                    else if (fewer.size < needFewer) fewer + pid
                                    else fewer
                                },
                                onConfirm = {
                                    onSend(OnlineActionType.RESOLVE_MEZCLA, fewer.toList(), null, null, null, null, null)
                                }
                            )
                        }
                        PendingProcedureType.CADENAS_PERPETUAS -> {
                            Text(
                                "Bloquea 3 cartas · 5 turnos",
                                color = AntiqueGoldBright,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            PlayerPickerList(others) { targetId ->
                                onSend(OnlineActionType.SELECT_CADENAS_TARGET, null, targetId, null, null, null, null)
                            }
                        }
                        PendingProcedureType.EQUILIBRIO_PERFECTO -> {
                            val minHand = proc.equilibriumMinHand ?: 0
                            val excess = (myHand.size - minHand).coerceAtLeast(0)
                            val required = minOf(excess, unlockedHand.size)
                            var chosen by remember(proc.id, unlockedHand.size, minHand) { mutableStateOf(emptySet<String>()) }
                            Text(
                                "Devuelve $required (meta: $minHand)",
                                color = AntiqueGoldBright,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(unlockedHand, key = { it.id }) { card ->
                                    val isSel = card.id in chosen
                                    ArcanaCardView(
                                        card = card,
                                        width = 62.dp,
                                        height = 92.dp,
                                        selected = isSel,
                                        onClick = {
                                            chosen = if (isSel) chosen - card.id
                                            else if (chosen.size < required) chosen + card.id
                                            else chosen
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = { onSend(OnlineActionType.SUBMIT_EQUILIBRIO_CHOICE, chosen.toList(), null, null, null, null, null) },
                                enabled = chosen.size == required,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("DEVOLVER (${chosen.size}/$required)", fontWeight = FontWeight.Bold) }
                        }
                        PendingProcedureType.EPIDEMIA -> {
                            Text(
                                "10 turnos · Saltos y +2 se propagan",
                                color = ParchmentText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { onSend(OnlineActionType.ACK_PROCEDURE_REVEAL, null, null, null, null, null, null) },
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("OK", fontWeight = FontWeight.Bold) }
                        }
                        PendingProcedureType.SACRIFICIO -> {
                            Text(
                                text = "Elige cuántos de tus próximos turnos deseas sacrificar (no son cartas):",
                                color = AntiqueGoldBright,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "No cuenta el turno actual · Domo no bloquea tu propio coste · Rivales con Domo bloquean individualmente.",
                                color = MutedAsh,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            listOf(1, 2, 3).forEach { turns ->
                                val cards = turns * 2
                                val title = if (turns == 1) "Sacrificar 1 próximo turno" else "Sacrificar $turns próximos turnos"
                                Surface(
                                    onClick = { onSend(OnlineActionType.RESOLVE_SACRIFICIO, listOf(turns.toString()), null, null, null, null, null) },
                                    color = Color(0xFF3A0F18),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFFF5E73)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("online_sacrificio_turns_$turns")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                            Text("Cada rival debe robar $cards cartas", color = Color(0xFFFFB5C0), fontSize = 11.sp)
                                        }
                                        Surface(
                                            color = Color(0xFFD6324B),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "+$cards c/u",
                                                color = Color.White,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.5.sp,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorPickerRow(onPick: (CardColor) -> Unit) {
    com.example.arcana.ui.components.ColorSearchWheel(
        selectedColor = null,
        onSelectColor = onPick,
        wheelSize = 196.dp
    )
}

@Composable
private fun PlayerPickerList(seats: List<OnlineSeat>, onPick: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        seats.forEachIndexed { idx, seat ->
            val seatIdx = (seat.avatarColorIndex.takeIf { it >= 0 } ?: idx) % 8
            val seatTheme = TavernSeatThemes.forRelativeSeat(seatIdx)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable { onPick(seat.id) },
                color = seatTheme.deep.copy(alpha = 0.42f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.4.dp, seatTheme.glow.copy(alpha = 0.85f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TavernMiniAvatar(relSeatIndex = seatIdx, size = 44.dp, characterId = seat.characterId)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = seat.name,
                            color = ParchmentText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(seatTheme.glow)
                            )
                            Text(
                                text = seatTheme.label,
                                color = seatTheme.rim,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (seat.handCount <= 2) ArcaneCrimson else seatTheme.deep)
                            .border(1.dp, if (seat.handCount <= 2) Color(0xFFFFB0BD) else seatTheme.rim.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${seat.handCount}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectionPickerRow(onPick: (TurnDirection) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { onPick(TurnDirection.CLOCKWISE) },
            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
            modifier = Modifier.weight(1f).height(48.dp)
        ) { Text("HORARIA ↻", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        Button(
            onClick = { onPick(TurnDirection.COUNTER_CLOCKWISE) },
            colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = ParchmentText),
            modifier = Modifier.weight(1f).height(48.dp)
        ) { Text("ANTIHOR. ↺", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
    }
}
