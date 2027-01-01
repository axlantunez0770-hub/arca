package com.example.arcana.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * HUD central de procedimientos para las 24 habilidades oficiales en EN CASA.
 * Pausa la partida, muestra controles exclusivamente al participante autorizado
 * y mantiene elecciones secretas ocultas hasta la revelación simultánea.
 */
@Composable
fun EnCasaProcedureDialog(
    game: EnCasaGameState,
    viewModel: ArcanaViewModel,
    unoBotReactedIds: Set<String> = emptySet(),
    unoHumanTappedId: String? = null,
    busquedaSelectedTargetId: String? = null,
    activeRouletteShot: RouletteShotPresentation? = null,
    gameSettings: GameSettings = GameSettings.DEFAULT
) {
    val proc = game.pendingProcedure ?: return
    val responder = game.players.find { it.id == proc.currentResponderId }
    val activator = game.players.find { it.id == proc.activatorPlayerId }
    val others = game.players.filter { it.id != proc.activatorPlayerId }
    val skillId = proc.skillSlotNumber?.let { SkillId.fromSlot(it) }
    val skillTheme = skillVisualTheme(skillId)
    val skillMeta = proc.skillSlotNumber?.let { SkillLibrary.bySlot(it, game.skillOverrides) }
    val humanCount = game.players.count { it.type == PlayerType.HUMAN }

    // Ruleta Rusa uses the dedicated 6-phase cinematic overlay identically for humans AND bots
    // (never shows generic "BOT PENSANDO" or reveals the hidden bullet position).
    if (proc.type == PendingProcedureType.RULETA_RUSA) {
        val isActivatorHuman = activator?.type == PlayerType.HUMAN
        val eligibleParticipants = proc.rouletteParticipantIds
            .filter { it != proc.activatorPlayerId }
            .mapNotNull { id -> game.players.find { it.id == id } }
            .ifEmpty { others }
        val resolvedShooterId = proc.rouletteShooterId ?: proc.currentResponderId
        val shooter = eligibleParticipants.find { it.id == resolvedShooterId }
            ?: game.players.find { it.id == resolvedShooterId }
            ?: eligibleParticipants.firstOrNull()
        val isShooterHuman = shooter?.type == PlayerType.HUMAN
        RuletaRusaCinematicOverlay(
            game = game,
            proc = proc,
            settings = gameSettings,
            skillAudio = viewModel.audio.skillAudio,
            activeShot = activeRouletteShot,
            canHumanConfigure = proc.step == 0 && !proc.revealReady && isActivatorHuman,
            canHumanFire = proc.step == 1 && !proc.revealReady && isShooterHuman && activeRouletteShot == null,
            onConfigureRoulette = { ids, starter -> viewModel.configureRoulette(ids, starter) },
            onFireTrigger = { shooterId -> viewModel.fireRoulette(shooterId) },
            onAcknowledgeClosing = { viewModel.acknowledgeProcedureReveal() }
        )
        return
    }

    val requiresPrivateHandOff = proc.type in setOf(
        PendingProcedureType.MALA_SELECCION,
        PendingProcedureType.QUIEN_DA_MAS,
        PendingProcedureType.JUICIO_FINAL,
        PendingProcedureType.EL_MAS_AMADO,
        PendingProcedureType.LA_ULTIMA_MENTIRA,
        PendingProcedureType.OJO_DE_SENU,
        PendingProcedureType.GOLPE_EN_CADENA,
        PendingProcedureType.CADENAS_PERPETUAS,
        PendingProcedureType.EQUILIBRIO_PERFECTO
    )

    // If waiting on a bot, show sleek thinking indicator without asking human to act
    // (EL_ULTIMO always stays interactive so the central ¡UNO! race runs live!)
    if (!proc.revealReady && proc.type != PendingProcedureType.EL_ULTIMO && responder?.type == PlayerType.BOT) {
        Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
            Surface(
                color = ObsidianElevated,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, skillTheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                        if (skillId != null) {
                            ArcanaSkillEmblem(skillId = skillId, size = 64.dp)
                        } else {
                            SkillThematicAnimation(skillId)
                            Icon(skillIconFor(skillMeta?.symbolKey), null, tint = AntiqueGoldBright, modifier = Modifier.size(26.dp))
                        }
                    }
                    Text(proc.skillName, style = MaterialTheme.typography.titleLarge, color = AntiqueGoldBright, textAlign = TextAlign.Center)
                    Text(
                        "${responder.name} (Bot ${responder.difficulty.label}) está decidiendo…",
                        color = MutedAsh,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    // Centralized privacy veil for multi-human private/secret procedures
    val needsPrivacyGate = !proc.revealReady &&
        requiresPrivateHandOff &&
        responder?.type == PlayerType.HUMAN &&
        humanCount > 1 &&
        game.procedureRevealedForId != responder.id

    if (needsPrivacyGate && responder != null) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 460.dp),
                color = ObsidianElevated,
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, skillTheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(skillTheme.secondary.copy(alpha = 0.55f))
                            .border(1.5.dp, skillTheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        SkillThematicAnimation(skillId)
                        Icon(Icons.Rounded.Lock, contentDescription = "Privacidad", tint = AntiqueGoldBright, modifier = Modifier.size(32.dp))
                    }
                    Text(
                        text = proc.skillName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = skillTheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Pasa a ${responder.name}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.revealProcedureForResponder(responder.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("proc_privacy_reveal_button")
                    ) {
                        Text("SOY ${responder.name.uppercase()}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
        return
    }

    var showInstructions by remember(proc.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 560.dp),
            color = ObsidianElevated,
            shape = RoundedCornerShape(22.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, skillTheme.primary)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Balanced header: centered animated skill emblem above title (never overlaps text!)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(76.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (skillId != null) {
                                ArcanaSkillEmblem(skillId = skillId, size = 72.dp)
                            } else {
                                SkillThematicAnimation(skillId, modifier = Modifier.fillMaxSize())
                                Icon(
                                    imageVector = skillIconFor(skillMeta?.symbolKey),
                                    contentDescription = proc.skillName,
                                    tint = AntiqueGoldBright,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = proc.skillName.uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = AntiqueGoldBright,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (proc.revealReady) {
                                "RESULTADO Y REVELACIÓN"
                            } else {
                                "ACTÚA: ${(responder?.name ?: activator?.name ?: "Jugador").uppercase()}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = skillTheme.primary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (skillMeta != null) {
                        IconButton(
                            onClick = { showInstructions = !showInstructions },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("proc_toggle_instructions")
                        ) {
                            Icon(
                                imageVector = if (showInstructions) Icons.Rounded.ExpandLess else Icons.Rounded.Info,
                                contentDescription = "Ver instrucciones",
                                tint = AntiqueGoldBright
                            )
                        }
                    }
                }

                // Expandable full instructions without closing or resetting procedure!
                if (showInstructions && skillMeta != null) {
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, skillTheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SkillPlainGuideBlock(
                                skill = skillMeta,
                                overrides = game.skillOverrides,
                                compact = true,
                                includeName = false
                            )
                        }
                    }
                }

                // Progress bar only for secret multi-player votes (compact, zero prose)
                if (!proc.revealReady && proc.pendingPlayerIds.size > 1 && proc.type in setOf(
                        PendingProcedureType.MALA_SELECCION,
                        PendingProcedureType.QUIEN_DA_MAS,
                        PendingProcedureType.EL_MAS_AMADO
                    )
                ) {
                    val doneCount = proc.secretChoices.size
                    val totalCount = proc.pendingPlayerIds.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { (doneCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = ArcaneShield,
                            trackColor = ObsidianCardBorder
                        )
                        Text("$doneCount/$totalCount", color = ArcaneShield, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = ObsidianCardBorder)

                // Reveal state — concise, icon-driven badges for Mala Selección, Quién Da Más & El Último
                if (proc.revealReady) {
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (proc.type == PendingProcedureType.LA_ULTIMA_MENTIRA) {
                                val revealedCard = game.players.find { it.id == proc.targetPlayerId }
                                    ?.hand?.firstOrNull { it.id == proc.drawnMentiraCardId }
                                UltimaMentiraRevealCard(
                                    revealedCard = revealedCard,
                                    requestedColor = proc.selectedColor,
                                    declaredColor = proc.claimedColor,
                                    claimedHasRequested = proc.claimedHasColor
                                )
                            }
                            Text(
                                text = proc.revealSummary,
                                color = AntiqueGoldBright,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (proc.type == PendingProcedureType.MALA_SELECCION && (proc.savedPlayerIds.isNotEmpty() || proc.penalizedPlayerIds.isNotEmpty())) {
                                proc.selectedColor?.let { c ->
                                    val (bg, _) = cardColorPair(c)
                                    val fg = if (c == CardColor.AMARILLO) Color(0xFF1F1605) else Color.White
                                    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = c.label.uppercase(),
                                            color = fg,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    proc.savedPlayerIds.forEach { pid ->
                                        val name = game.players.find { it.id == pid }?.name ?: pid
                                        Surface(
                                            color = ArcaneShield.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneShield)
                                        ) {
                                            Text("✓ $name", color = ArcaneShield, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                    proc.penalizedPlayerIds.forEach { pid ->
                                        val name = game.players.find { it.id == pid }?.name ?: pid
                                        Surface(
                                            color = ArcaneCrimson.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneCrimson)
                                        ) {
                                            Text("$name +4", color = ArcaneCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            } else if (proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.quienDaMasScores.isNotEmpty()) {
                                // Handled via full animated chart below
                            }
                        }
                    }
                    var qdmMinElapsed by remember(proc.id) { mutableStateOf(proc.type != PendingProcedureType.QUIEN_DA_MAS || proc.quienDaMasScores.isEmpty()) }
                    if (proc.type == PendingProcedureType.QUIEN_DA_MAS && proc.quienDaMasScores.isNotEmpty()) {
                        QuienDaMasResultsChart(
                            procId = proc.id,
                            players = game.players,
                            scores = proc.quienDaMasScores,
                            penalizedPlayerIds = proc.penalizedPlayerIds,
                            tiedPlayerIds = proc.tiedPlayerIds,
                            potCount = proc.quienDaMasPotCount,
                            activatorPlayerId = proc.activatorPlayerId,
                            reducedMotion = gameSettings.reducedMotion,
                            onMinDurationElapsed = { qdmMinElapsed = it }
                        )
                    }
                    Button(
                        onClick = { viewModel.acknowledgeProcedureReveal() },
                        enabled = qdmMinElapsed,
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("proc_ack_button")
                    ) {
                        Text(if (qdmMinElapsed) "CONTINUAR" else "REVELANDO…", fontWeight = FontWeight.Bold)
                    }
                    return@Column
                }

                when (proc.type) {
                    PendingProcedureType.CHOOSE_COLOR_WHEEL -> {
                        BlackCardColorWheel(
                            disabledColor = proc.excludedColorOverride ?: game.activeColor,
                            onSelectColor = { viewModel.resolveColorWheel(it) }
                        )
                    }

                    PendingProcedureType.VINCULO_DE_SANGRE -> {
                        val anchorIdx = remember(game.players, proc.activatorPlayerId) {
                            game.players.indexOfFirst { it.id == proc.activatorPlayerId }.coerceAtLeast(0)
                        }
                        val n = game.players.size.coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            others.forEach { p ->
                                val idx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                val relIdx = (idx - anchorIdx + n) % n
                                val seatTheme = TavernSeatThemes.forRelativeSeat(relIdx)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(seatTheme.deep.copy(alpha = 0.35f))
                                        .border(1.4.dp, ArcaneCrimson.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                                        .clickable { viewModel.resolveVinculo(p.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("target_${p.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    TavernMiniAvatar(relSeatIndex = relIdx, size = 44.dp, characterId = p.characterId)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, color = ParchmentText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                        Text(
                                            "${seatTheme.label} · ${p.hand.size} cartas",
                                            color = seatTheme.rim.copy(alpha = 0.85f),
                                            fontSize = 11.sp
                                        )
                                    }
                                    BloodBondDnaMiniIcon(tint = ArcaneCrimson, size = 22.dp)
                                }
                            }
                        }
                    }

                    PendingProcedureType.BAJO_CERO -> {
                        TargetPlayerList(others) { viewModel.resolveBajoCero(it.id) }
                    }

                    PendingProcedureType.MALDICION_DEL_MENDIGO -> {
                        TargetPlayerList(others) { viewModel.resolveMendigo(it.id) }
                    }

                    PendingProcedureType.MALA_FORTUNA -> {
                        TargetPlayerList(others) { viewModel.resolveMalaFortuna(it.id) }
                    }

                    PendingProcedureType.DOMO_IMPENETRABLE -> {
                        val selfPlayer = activator ?: responder ?: return@Column
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ArcaneShield, modifier = Modifier.size(28.dp))
                            Text(
                                "${selfPlayer.name} · 6 turnos",
                                color = ParchmentText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { viewModel.resolveDomo(selfPlayer.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("domo_activate_self")
                        ) {
                            Text("ACTIVAR", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    PendingProcedureType.EL_ULTIMO -> {
                        val eligibleIds = proc.unoEligiblePlayerIds.ifEmpty {
                            game.players.filter { it.id != proc.activatorPlayerId && !com.example.arcana.engine.ArcanaGameEngine.hasDome(game, it.id) }.map { it.id }
                        }
                        val eligiblePlayers = eligibleIds.mapNotNull { id -> game.players.find { it.id == id } }
                        val respondedOrder = proc.unoResponseOrder
                        val waitingHumans = eligiblePlayers.filter { it.type == PlayerType.HUMAN && it.id !in respondedOrder }
                        val activatorName = activator?.name ?: "Activador"

                        Surface(
                            color = ArcaneShield.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneShield.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Activador excluido: $activatorName",
                                color = ArcaneShield,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        // Central interactive ¡UNO! emblem integrated directly into the table procedure
                        val targetTapHuman = waitingHumans.firstOrNull()
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val pulseInf = rememberInfiniteTransition(label = "uno_pulse")
                            val ringScale by pulseInf.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.12f,
                                animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
                                label = "uno_ring"
                            )
                            Box(
                                modifier = Modifier
                                    .size((154 * ringScale).dp)
                                    .clip(CircleShape)
                                    .background(ArcaneCrimson.copy(alpha = if (targetTapHuman != null) 0.22f else 0.08f))
                            )
                            Surface(
                                onClick = {
                                    if (targetTapHuman != null) viewModel.tapUnoRaceButton(targetTapHuman.id)
                                },
                                enabled = targetTapHuman != null,
                                color = if (targetTapHuman != null) Color(0xFFA31D2D) else Color(0xFF47373B),
                                shape = CircleShape,
                                border = androidx.compose.foundation.BorderStroke(3.dp, AntiqueGoldBright),
                                modifier = Modifier.size(142.dp).testTag("uno_race_button")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Rounded.Campaign, contentDescription = "¡UNO!", tint = AntiqueGoldBright, modifier = Modifier.size(34.dp))
                                    Text(
                                        "¡UNO!",
                                        color = Color(0xFFFDF6E8),
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 2.sp
                                    )
                                    Text(
                                        targetTapHuman?.name ?: "Esperando bots…",
                                        color = AntiqueGoldBright,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Live participant status: who already responded (in order) vs who is waiting
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            eligiblePlayers.forEach { p ->
                                val orderPos = respondedOrder.indexOf(p.id)
                                val done = orderPos >= 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (done) ArcaneShield.copy(alpha = 0.14f) else ObsidianSurface)
                                        .border(1.dp, if (done) ArcaneShield.copy(alpha = 0.65f) else ObsidianCardBorder, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (done) "${orderPos + 1}.º" else "⏳",
                                        color = if (done) ArcaneShield else AntiqueGold,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(28.dp)
                                    )
                                    Text(p.name, color = ParchmentText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    Text(
                                        if (done) "RESPONDIO" else "ESPERANDO",
                                        color = if (done) ArcaneShield else MutedAsh,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    PendingProcedureType.COLOR_PROHIBIDO -> {
                        ForbiddenColorWheel(onSelectColor = { viewModel.resolveColorProhibido(it) })
                    }

                    PendingProcedureType.ROTACION_DE_MAZOS -> {
                        DirectionChoiceButtons(onChoose = { viewModel.resolveRotacion(it) })
                    }

                    PendingProcedureType.BUSQUEDA_COLORIDA -> {
                        var selectedTargetId by remember(proc.id, busquedaSelectedTargetId) {
                            mutableStateOf(busquedaSelectedTargetId)
                        }
                        var chosenColor by remember(proc.id) { mutableStateOf<CardColor?>(null) }
                        val validPlayers = remember(game.players) { game.players.filter { it.id.isNotBlank() } }
                        val selectedTarget = validPlayers.find { it.id == selectedTargetId }
                        val anchorIdx = remember(game.players, proc.activatorPlayerId) {
                            game.players.indexOfFirst { it.id == proc.activatorPlayerId }.coerceAtLeast(0)
                        }

                        if (selectedTarget == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = AntiqueGold.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AntiqueGold)
                                ) {
                                    Text(
                                        "PASO 1/2",
                                        color = AntiqueGoldBright,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    "Elige jugador",
                                    color = AntiqueGoldBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                validPlayers.forEachIndexed { idx, p ->
                                    val relIdx = (idx - anchorIdx + game.players.size) % game.players.size.coerceAtLeast(1)
                                    val seatTheme = TavernSeatThemes.forRelativeSeat(relIdx)
                                    val isSelf = p.id == proc.activatorPlayerId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 58.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(seatTheme.deep.copy(alpha = 0.35f))
                                            .border(1.4.dp, seatTheme.glow.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedTargetId = p.id
                                                viewModel.selectBusquedaTarget(p.id)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("busqueda_target_${p.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        TavernMiniAvatar(relSeatIndex = relIdx, size = 46.dp, characterId = p.characterId)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = p.name,
                                                    color = ParchmentText,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1
                                                )
                                                if (isSelf) {
                                                    Surface(
                                                        color = seatTheme.glow.copy(alpha = 0.25f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            "TÚ",
                                                            color = seatTheme.rim,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${seatTheme.label} · ${if (p.type == PlayerType.BOT) "Bot ${p.difficulty.label}" else "Jugador"} · ${p.hand.size} cartas",
                                                color = seatTheme.rim.copy(alpha = 0.85f),
                                                fontSize = 11.sp
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Seleccionar ${p.name}",
                                            tint = seatTheme.rim,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            val targetIdx = game.players.indexOfFirst { it.id == selectedTarget.id }.coerceAtLeast(0)
                            val relIdx = (targetIdx - anchorIdx + game.players.size) % game.players.size.coerceAtLeast(1)
                            val seatTheme = TavernSeatThemes.forRelativeSeat(relIdx)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = AntiqueGold.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, AntiqueGold)
                                    ) {
                                        Text(
                                            "PASO 2/2",
                                            color = AntiqueGoldBright,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        "Elige el color",
                                        color = AntiqueGoldBright,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        selectedTargetId = null
                                        chosenColor = null
                                        viewModel.selectBusquedaTarget(null)
                                    },
                                    modifier = Modifier.testTag("busqueda_change_player")
                                ) {
                                    Text("CAMBIAR", color = seatTheme.rim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            // Visual confirmation card: selected player + chosen color
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(seatTheme.deep.copy(alpha = 0.38f))
                                    .border(
                                        width = 1.6.dp,
                                        color = chosenColor?.let { cardColorAccent(it) } ?: seatTheme.glow,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TavernMiniAvatar(relSeatIndex = relIdx, size = 40.dp, highlighted = true, characterId = selectedTarget.characterId)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedTarget.name,
                                        color = ParchmentText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = chosenColor?.label?.uppercase() ?: "Elige un color",
                                        color = chosenColor?.let { cardColorAccent(it) } ?: MutedAsh,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (chosenColor != null) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                if (chosenColor != null) {
                                    val (bg, _) = cardColorPair(chosenColor!!)
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .border(1.5.dp, Color.White, CircleShape)
                                    )
                                }
                            }

                            ColorSearchWheel(
                                selectedColor = chosenColor,
                                onSelectColor = { color ->
                                    chosenColor = color
                                    viewModel.audio.skillAudio.playColorWheelSelect(color)
                                },
                                wheelSize = 210.dp
                            )

                            Button(
                                onClick = {
                                    val color = chosenColor ?: return@Button
                                    viewModel.audio.skillAudio.playColorWheelConfirm(color)
                                    viewModel.resolveBusqueda(color, selectedTarget.id)
                                },
                                enabled = chosenColor != null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = chosenColor?.let { cardColorAccent(it) } ?: AntiqueGold,
                                    contentColor = if (chosenColor == CardColor.AMARILLO) Color(0xFF1F1605) else Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("busqueda_confirm_button")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (chosenColor != null) {
                                        "BUSCAR ${chosenColor!!.label.uppercase()} (${selectedTarget.name.uppercase()})"
                                    } else {
                                        "SELECCIONA UN COLOR"
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    PendingProcedureType.DIVIDE_Y_VENCERAS -> {
                        val player = activator ?: return@Column
                        DivideYVencerasSelectorContent(
                            game = game,
                            activator = player,
                            onSelectionChanged = { selectedCount, requiredCount ->
                                viewModel.updateDivideArenaSelection(player.id, player.name, selectedCount, requiredCount)
                            },
                            onConfirm = { chosenIds ->
                                viewModel.resolveDivide(chosenIds)
                            }
                        )
                    }

                    PendingProcedureType.OJO_DE_SENU -> {
                        if (proc.step == 0) {
                            TargetPlayerList(others) { viewModel.selectOjoTarget(it.id) }
                        } else {
                            val target = game.players.find { it.id == proc.targetPlayerId } ?: return@Column
                            val me = activator ?: return@Column
                            val targetUnlocked = target.hand.filterNot { game.isCardLocked(it.id) }
                            val myUnlocked = me.hand.filterNot { game.isCardLocked(it.id) }
                            val maxAllowed = minOf(2, targetUnlocked.size, myUnlocked.size)
                            var steal by remember(proc.id, target.id) { mutableStateOf(setOf<String>()) }
                            var give by remember(proc.id, target.id) { mutableStateOf(setOf<String>()) }
                            val validCounts = steal.size == give.size && steal.size in 0..maxAllowed

                            val anchorIdx = remember(game.players, me.id) {
                                game.players.indexOfFirst { it.id == me.id }.coerceAtLeast(0)
                            }
                            val nPlayers = game.players.size.coerceAtLeast(1)
                            val targetIdx = remember(game.players, target.id) {
                                game.players.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
                            }
                            val targetRelIdx = (targetIdx - anchorIdx + nPlayers) % nPlayers

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xEC241608),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.2.dp, AntiqueGoldBright)
                                ) {
                                    Text(
                                        text = "0↔0 · 1↔1 · 2↔2 (máx. $maxAllowed)",
                                        color = AntiqueGoldBright,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Compact split-screen HUD: Rival hand (top half) / Activator hand (bottom half)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Half 1: Rival's unlocked cards (choose 0..maxAllowed to steal)
                                Surface(
                                    color = Color(0xDD1E0F16),
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.2.dp, ArcaneCrimson.copy(alpha = 0.78f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                TavernMiniAvatar(relSeatIndex = targetRelIdx, size = 28.dp, characterId = target.characterId)
                                                Text(
                                                    text = "Mano de ${target.name}",
                                                    color = Color(0xFFFFB4BE),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Surface(
                                                color = ArcaneCrimson.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "ROBAR: ${steal.size}/$maxAllowed",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (targetUnlocked.isEmpty()) {
                                            Text(
                                                "No tiene cartas disponibles (todas bloqueadas).",
                                                color = MutedAsh,
                                                fontSize = 11.sp
                                            )
                                        } else {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(targetUnlocked, key = { it.id }) { c ->
                                                    ArcanaCardView(
                                                        card = c,
                                                        width = 62.dp,
                                                        height = 90.dp,
                                                        selected = c.id in steal,
                                                        modifier = Modifier.testTag("ojo_steal_${c.id}"),
                                                        onClick = {
                                                            steal = if (c.id in steal) {
                                                                val nextSteal = steal - c.id
                                                                if (give.size > nextSteal.size) {
                                                                    give = give.take(nextSteal.size).toSet()
                                                                }
                                                                nextSteal
                                                            } else if (steal.size < maxAllowed) {
                                                                steal + c.id
                                                            } else steal
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Half 2: Activator's unlocked cards (choose matching count to return)
                                Surface(
                                    color = Color(0xDD15111E),
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.78f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                TavernMiniAvatar(relSeatIndex = 0, size = 28.dp, characterId = me.characterId)
                                                Text(
                                                    text = "Tu mano (${me.name})",
                                                    color = AntiqueGoldBright,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Surface(
                                                color = if (give.size == steal.size) ArcaneShield.copy(alpha = 0.28f) else AntiqueGold.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "DEVOLVER: ${give.size}/${steal.size}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (myUnlocked.isEmpty()) {
                                            Text(
                                                "No tienes cartas disponibles para devolver.",
                                                color = MutedAsh,
                                                fontSize = 11.sp
                                            )
                                        } else {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(myUnlocked, key = { it.id }) { c ->
                                                    ArcanaCardView(
                                                        card = c,
                                                        width = 62.dp,
                                                        height = 90.dp,
                                                        selected = c.id in give,
                                                        modifier = Modifier.testTag("ojo_give_${c.id}"),
                                                        onClick = {
                                                            give = if (c.id in give) give - c.id
                                                            else if (give.size < steal.size) give + c.id
                                                            else give
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.resolveOjoExchange(steal.toList(), give.toList()) },
                                enabled = validCounts,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ojo_confirm_exchange_button")
                            ) {
                                Text(
                                    text = if (steal.isEmpty() && give.isEmpty()) {
                                        "NO INTERCAMBIAR (0 ↔ 0)"
                                    } else {
                                        "CONFIRMAR (${steal.size} ↔ ${give.size})"
                                    },
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    PendingProcedureType.MALA_SELECCION -> {
                        if (proc.step == 0) {
                            Text("Color secreto", color = ArcaneCrimson, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            ColorSearchWheel(
                                selectedColor = null,
                                onSelectColor = { color ->
                                    viewModel.audio.skillAudio.playColorWheelConfirm(color)
                                    viewModel.submitMalaSeleccionColor(color)
                                },
                                wheelSize = 204.dp
                            )
                        } else {
                            val r = responder ?: return@Column
                            // Strictly forbid black/+2, uncolored, and locked cards!
                            val eligibleColored = r.hand.filter {
                                it.color != null && it.color in CardColor.PLAYABLE_COLORS && !game.isCardLocked(it.id)
                            }
                            Text(
                                "Elige 1 carta de color",
                                color = AntiqueGoldBright,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (eligibleColored.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(eligibleColored, key = { it.id }) { c ->
                                        ArcanaCardView(
                                            card = c,
                                            width = 66.dp,
                                            height = 98.dp,
                                            onClick = { viewModel.submitMalaSeleccionCard(r.id, c.id) }
                                        )
                                    }
                                }
                            } else {
                                Text("Sin cartas válidas", color = MutedAsh, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.submitMalaSeleccionCard(r.id, "NONE") },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mala_seleccion_none_button")
                            ) {
                                Text("SIN COLOR (+4)", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    PendingProcedureType.MEZCLA_IMPERFECTA -> {
                        val lockedCounts = remember(game.lockedCards, game.players) {
                            game.players.associate { p -> p.id to game.lockedCardIdsFor(p.id).size }
                        }
                        val unlockedCounts = remember(game.players, lockedCounts) {
                            game.players.associate { p -> p.id to (p.hand.size - (lockedCounts[p.id] ?: 0)).coerceAtLeast(0) }
                        }
                        val totalUnlocked = unlockedCounts.values.sum()
                        val n = game.players.size.coerceAtLeast(1)
                        val rem = totalUnlocked % n
                        val needFewer = if (rem == 0) 0 else n - rem
                        var fewer by remember(proc.id) { mutableStateOf(setOf<String>()) }

                        MezclaImperfectaSelectorPanel(
                            players = game.players,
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
                            onConfirm = { viewModel.resolveMezcla(fewer.toList()) }
                        )
                    }

                    PendingProcedureType.RULETA_RUSA -> {
                        // Activator is strictly excluded from participating or shooting themselves!
                        val eligiblePlayers = game.players.filter { it.id != proc.activatorPlayerId }
                        if (proc.step == 0) {
                            var selectedIds by remember(proc.id) { mutableStateOf(eligiblePlayers.map { it.id }) }
                            var starterId by remember(proc.id) { mutableStateOf(eligiblePlayers.firstOrNull()?.id ?: "") }

                            Text(
                                "Sin ${activator?.name ?: "Activador"} · Elige quién inicia",
                                color = ArcaneShield,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            eligiblePlayers.forEach { p ->
                                val inGroup = p.id in selectedIds
                                val isStarter = starterId == p.id && inGroup
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (inGroup) ArcaneCrimson.copy(alpha = 0.2f) else ObsidianSurface)
                                        .border(1.dp, if (isStarter) AntiqueGoldBright else ObsidianCardBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedIds = if (inGroup && selectedIds.size > 1) selectedIds - p.id
                                            else if (!inGroup) selectedIds + p.id
                                            else selectedIds
                                            if (starterId !in selectedIds) starterId = selectedIds.first()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (inGroup) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (inGroup) AntiqueGoldBright else MutedAsh
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(p.name, color = ParchmentText, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                    if (inGroup) {
                                        TextButton(
                                            onClick = { starterId = p.id },
                                            modifier = Modifier.testTag("roulette_starter_${p.id}")
                                        ) {
                                            Text(
                                                if (isStarter) "INICIA ✓" else "INICIAR",
                                                color = if (isStarter) AntiqueGoldBright else MutedAsh,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.configureRoulette(selectedIds, starterId) },
                                enabled = selectedIds.isNotEmpty() && starterId.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("roulette_start_button")
                            ) {
                                Text("INICIAR RULETA (${selectedIds.size} JUG.)", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            val participants = proc.rouletteParticipantIds
                                .filter { it != proc.activatorPlayerId }
                                .mapNotNull { id -> game.players.find { it.id == id } }
                                .ifEmpty { eligiblePlayers }
                            val shooter = participants.find { it.id == proc.rouletteShooterId } ?: participants.first()
                            val chamberCount = ArcanaGameEngine.rouletteChamberCount(game)
                            RouletteCylinderHud(
                                currentChamber = proc.currentChamber,
                                chamberCount = chamberCount,
                                participantNames = participants.map { it.name },
                                activeIndex = participants.indexOfFirst { it.id == shooter.id }.coerceAtLeast(0)
                            )
                            Text(
                                "Turno: ${shooter.name} · Orden: ${participants.joinToString(" → ") { it.name }}",
                                color = MutedAsh,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (shooter.type == PlayerType.BOT) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF3A0F18),
                                    border = androidx.compose.foundation.BorderStroke(1.4.dp, ArcaneCrimson),
                                    modifier = Modifier.fillMaxWidth().testTag("roulette_bot_autofire_notice")
                                ) {
                                    Text(
                                        text = "¡ATENCIÓN! ${shooter.name} (BOT) va a disparar automáticamente…",
                                        color = Color(0xFFFFC4CE),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.fireRoulette(shooter.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("roulette_shoot_self")
                                ) {
                                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("APRETAR GATILLO (${proc.currentChamber.coerceIn(0, chamberCount - 1) + 1}/$chamberCount)", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    PendingProcedureType.QUIEN_DA_MAS -> {
                        val r = responder ?: return@Column
                        val numeric = r.hand.filter { it.kind == CardKind.NUMERIC && !game.isCardLocked(it.id) }
                        var picks by remember(r.id) { mutableStateOf(setOf<String>()) }
                        val quotaLimit = proc.quienDaMasQuota ?: 3
                        val maxPick = minOf(quotaLimit, numeric.size)
                        val quotaBadge = proc.quienDaMasQuota?.let { " · Cuota fijada: $it" }.orEmpty()
                        Text(
                            text = if (maxPick == 0) "Sin numéricas" else "Elige $maxPick numérica(s) (${picks.size}/$maxPick)",
                            color = AntiqueGoldBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (numeric.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(numeric, key = { it.id }) { c ->
                                    ArcanaCardView(
                                        card = c,
                                        width = 66.dp,
                                        height = 98.dp,
                                        selected = c.id in picks,
                                        onClick = {
                                            picks = if (c.id in picks) picks - c.id
                                            else if (picks.size < maxPick) picks + c.id
                                            else picks
                                        }
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { viewModel.submitQuienDaMas(r.id, picks.toList()) },
                            enabled = picks.size == maxPick,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quien_da_mas_confirm")
                        ) {
                            Text(
                                if (maxPick == 0) "CONTINUAR" else "APORTAR (${picks.size}/$maxPick)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    PendingProcedureType.LA_ULTIMA_MENTIRA -> {
                        val targetPlayer = game.players.find { it.id == proc.targetPlayerId }
                        val activatorPlayer = game.players.find { it.id == proc.activatorPlayerId }
                        val privateTargetUnlocked = remember(targetPlayer, game.lockedCards) {
                            targetPlayer?.hand?.filterNot { game.isCardLocked(it.id) }.orEmpty()
                        }
                        val privatePicked = remember(targetPlayer, proc.drawnMentiraCardId) {
                            targetPlayer?.hand?.firstOrNull { it.id == proc.drawnMentiraCardId }
                        }
                        UltimaMentiraProcedureBody(
                            step = proc.step,
                            requestedColor = proc.selectedColor,
                            declaredColor = proc.claimedColor,
                            claimedHasRequested = proc.claimedHasColor,
                            targetName = targetPlayer?.name ?: "Participante",
                            activatorName = activatorPlayer?.name ?: "Retador",
                            otherPlayers = others.map { it.id to it.name },
                            privateTargetHand = if (proc.step == 1) privateTargetUnlocked else emptyList(),
                            privateSelectedCard = if (proc.step == 2) privatePicked else null,
                            onPlayWheelAudio = { color -> viewModel.audio.skillAudio.playColorWheelSelect(color) },
                            onSetupChallenge = { targetId, color -> viewModel.submitMentiraSetup(targetId, color) },
                            onSelectSecretCard = { cardId -> viewModel.submitMentiraSelectCard(cardId) },
                            onDeclareColor = { color -> viewModel.submitMentiraDeclareColor(color) },
                            onDeclareClaim = { hasRequested -> viewModel.submitMentiraClaim(hasRequested) },
                            onDecision = { accepts -> viewModel.resolveMentira(accepts) }
                        )
                    }

                    PendingProcedureType.JUICIO_FINAL -> {
                        if (proc.step == 0) {
                            var pair by remember { mutableStateOf(listOf<String>()) }
                            Text("Elige 2 jugadores para el dilema secreto:", color = AntiqueGoldBright, fontSize = 13.sp)
                            game.players.forEach { p ->
                                val selected = p.id in pair
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AntiqueGold.copy(alpha = 0.25f) else ObsidianSurface)
                                        .border(1.dp, if (selected) AntiqueGold else ObsidianCardBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            pair = if (selected) pair - p.id
                                            else if (pair.size < 2) pair + p.id
                                            else pair
                                        }
                                        .padding(12.dp)
                                ) {
                                    Text(p.name, color = ParchmentText, modifier = Modifier.weight(1f))
                                    if (selected) Icon(Icons.Rounded.Check, null, tint = AntiqueGoldBright)
                                }
                            }
                            Button(
                                onClick = { viewModel.selectJuicioPlayers(pair[0], pair[1]) },
                                enabled = pair.size == 2,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("INICIAR JUICIO", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            val r = responder ?: return@Column
                            Text("Decisión privada de ${r.name}:", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { viewModel.submitJuicioChoice(r.id, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                    modifier = Modifier.weight(1f).height(52.dp)
                                ) { Text("DELATAR", fontWeight = FontWeight.Bold) }
                                Button(
                                    onClick = { viewModel.submitJuicioChoice(r.id, false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CardBlueSurface),
                                    modifier = Modifier.weight(1f).height(52.dp)
                                ) { Text("CALLAR", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    PendingProcedureType.GOLPE_EN_CADENA -> {
                        if (proc.step == 0) {
                            DirectionChoiceButtons(onChoose = { viewModel.startGolpeCadena(it) })
                        } else {
                            Surface(color = ObsidianSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "+${proc.chainPenalty} cartas",
                                    color = ArcaneCrimson,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { viewModel.stepGolpeCadena(true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) { Text("ACEPTAR +${proc.chainPenalty}", fontWeight = FontWeight.Bold) }
                                Button(
                                    onClick = { viewModel.stepGolpeCadena(false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) { Text("PASAR +${proc.chainPenalty + 2}", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    PendingProcedureType.EL_MAS_AMADO -> {
                        val r = responder ?: return@Column
                        Text("Vota (${r.name})", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                        TargetPlayerList(game.players.filter { it.id != r.id }) { candidate ->
                            viewModel.submitElMasAmadoVote(r.id, candidate.id)
                        }
                    }

                    PendingProcedureType.CADENAS_PERPETUAS -> {
                        Text(
                            "Bloquea 3 cartas · 5 turnos",
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TargetPlayerList(others) { viewModel.selectCadenasTarget(it.id) }
                    }

                    PendingProcedureType.EQUILIBRIO_PERFECTO -> {
                        val r = responder ?: return@Column
                        val minHand = proc.equilibriumMinHand ?: game.players.minOfOrNull { it.hand.size } ?: 0
                        val excess = (r.hand.size - minHand).coerceAtLeast(0)
                        val unlocked = r.hand.filterNot { game.isCardLocked(it.id) }
                        val required = minOf(excess, unlocked.size)
                        var picks by remember(r.id) { mutableStateOf(setOf<String>()) }
                        Text(
                            "Devuelve $required (meta: $minHand)",
                            color = AntiqueGoldBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(unlocked, key = { it.id }) { c ->
                                ArcanaCardView(
                                    card = c,
                                    width = 66.dp,
                                    height = 98.dp,
                                    selected = c.id in picks,
                                    onClick = {
                                        picks = if (c.id in picks) picks - c.id
                                        else if (picks.size < required) picks + c.id
                                        else picks
                                    }
                                )
                            }
                        }
                        Button(
                            onClick = { viewModel.submitEquilibrioChoice(r.id, picks.toList()) },
                            enabled = picks.size == required,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("equilibrio_confirm_button")
                        ) {
                            Text("DEVOLVER (${picks.size}/$required)", fontWeight = FontWeight.Bold)
                        }
                    }

                    PendingProcedureType.EPIDEMIA -> {
                        Text(
                            "10 turnos · Saltos y +2 se propagan",
                            color = ParchmentText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { viewModel.acknowledgeProcedureReveal() },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("OK", fontWeight = FontWeight.Bold)
                        }
                    }

                    PendingProcedureType.SACRIFICIO -> {
                        val activatorHasDome = ArcanaGameEngine.hasDome(game, proc.activatorPlayerId)
                        Text(
                            text = "Elige cuántos de tus próximos turnos deseas sacrificar (no son cartas):",
                            color = AntiqueGoldBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "No cuenta el turno actual · Cada rival recibe sus cartas en orden de mesa.",
                            color = MutedAsh,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (activatorHasDome) {
                            Text(
                                text = "Aviso: tu Domo Impenetrable NO bloquea el coste voluntario de Sacrificio.",
                                color = Color(0xFFFF9FB0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        listOf(1, 2, 3).forEach { turns ->
                            val cards = turns * 2
                            val title = if (turns == 1) "Sacrificar 1 próximo turno" else "Sacrificar $turns próximos turnos"
                            Surface(
                                onClick = { viewModel.resolveSacrificio(turns) },
                                color = Color(0xFF3A0F18),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFF5E73)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("sacrificio_turns_$turns")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("Cada rival debe robar $cards cartas", color = Color(0xFFFFB5C0), fontSize = 11.5.sp)
                                    }
                                    Surface(
                                        color = Color(0xFFD6324B),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "+$cards c/u",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Los rivales con Domo bloquean solo su propio robo; el resto igual recibe el castigo.",
                            color = MutedAsh,
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetPlayerList(players: List<Player>, onSelect: (Player) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        players.forEachIndexed { listIdx, p ->
            val seatIdx = kotlin.math.abs(p.name.hashCode() + listIdx) % 8
            val seatTheme = TavernSeatThemes.forRelativeSeat(seatIdx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(seatTheme.deep.copy(alpha = 0.50f), ObsidianSurface)
                        )
                    )
                    .border(1.4.dp, seatTheme.glow.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .clickable { onSelect(p) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("target_${p.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TavernMiniAvatar(relSeatIndex = seatIdx, size = 44.dp, characterId = p.characterId)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = p.name,
                        color = ParchmentText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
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
                        .background(if (p.hand.size <= 2) ArcaneCrimson else seatTheme.deep)
                        .border(1.dp, if (p.hand.size <= 2) Color(0xFFFFB0BD) else seatTheme.rim.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${p.hand.size}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectionChoiceButtons(onChoose: (TurnDirection) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { onChoose(TurnDirection.CLOCKWISE) },
            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
            modifier = Modifier.weight(1f).height(52.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.RotateRight, null)
            Spacer(Modifier.width(6.dp))
            Text("HORARIA", fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = { onChoose(TurnDirection.COUNTER_CLOCKWISE) },
            colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = Color.White),
            modifier = Modifier.weight(1f).height(52.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.RotateLeft, null)
            Spacer(Modifier.width(6.dp))
            Text("ANTIHORARIA", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RouletteCylinderHud(
    currentChamber: Int,
    chamberCount: Int = ArcanaGameEngine.DEFAULT_ROULETTE_CHAMBERS,
    participantNames: List<String> = emptyList(),
    activeIndex: Int = 0
) {
    val safeCount = chamberCount.coerceIn(4, 12)
    val stepDeg = 360f / safeCount
    val clampedChamber = currentChamber.coerceIn(0, safeCount - 1)
    val spin by animateFloatAsState(
        targetValue = clampedChamber * stepDeg + activeIndex * 360f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "cylinder_spin"
    )
    val pointerAngle by animateFloatAsState(
        targetValue = if (participantNames.isNotEmpty()) {
            (-90f + (360f * activeIndex / participantNames.size))
        } else -90f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 135f),
        label = "pointer_angle"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(204.dp)) {
            val r = size.minDimension * 0.34f
            // Outer engraved ring
            drawCircle(color = Color(0xFF14101A), radius = r + 26f)
            drawCircle(color = AntiqueGold.copy(alpha = 0.35f), radius = r + 26f, style = Stroke(2.5f))

            // Directional bronze revolver barrel aiming toward active participant
            val pRad = Math.toRadians(pointerAngle.toDouble())
            val cosP = cos(pRad).toFloat()
            val sinP = sin(pRad).toFloat()
            val perpX = -sinP
            val perpY = cosP
            val barrelStart = Offset(center.x + r * 0.55f * cosP, center.y + r * 0.55f * sinP)
            val barrelTip = Offset(center.x + (r + 36f) * cosP, center.y + (r + 36f) * sinP)
            val barrelPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(barrelStart.x + perpX * 14f, barrelStart.y + perpY * 14f)
                lineTo(barrelTip.x + perpX * 9f, barrelTip.y + perpY * 9f)
                lineTo(barrelTip.x - perpX * 9f, barrelTip.y - perpY * 9f)
                lineTo(barrelStart.x - perpX * 14f, barrelStart.y - perpY * 14f)
                close()
            }
            drawPath(barrelPath, color = Color(0xFF3E3530))
            drawPath(barrelPath, color = AntiqueGoldBright, style = Stroke(2.5f))
            // Sight notch on barrel tip
            drawCircle(color = ArcaneCrimson, radius = 5f, center = barrelTip)

            // Carved iron revolver cylinder
            drawCircle(color = ObsidianSurface, radius = r)
            drawCircle(color = AntiqueGold, radius = r, style = Stroke(4.5f))
            drawCircle(color = Color(0x55C8A35F), radius = r * 0.88f, style = Stroke(1.5f))
            for (i in 0 until safeCount) {
                val angle = Math.toRadians((i * stepDeg + spin - 90f).toDouble())
                val cx = center.x + r * 0.60f * cos(angle).toFloat()
                val cy = center.y + r * 0.60f * sin(angle).toFloat()
                val used = i < clampedChamber
                drawCircle(
                    color = when {
                        used -> Color(0xFF2B2435)
                        i == clampedChamber -> ArcaneCrimson
                        else -> Color(0xFF140F1B)
                    },
                    radius = if (safeCount <= 6) 17f else 14f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (i == clampedChamber) AntiqueGoldBright else AntiqueGold.copy(alpha = 0.7f),
                    radius = if (safeCount <= 6) 17f else 14f,
                    center = Offset(cx, cy),
                    style = Stroke(2.2f)
                )
            }
            drawCircle(color = AntiqueGoldBright, radius = 16f)
        }
        Text(
            text = "${clampedChamber + 1}/$safeCount",
            color = ObsidianNight,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
