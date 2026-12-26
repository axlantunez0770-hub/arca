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
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * HUD central de procedimientos para las 23 habilidades oficiales en EN CASA.
 * Pausa la partida, muestra controles exclusivamente al participante autorizado
 * y mantiene elecciones secretas ocultas hasta la revelación simultánea.
 */
@Composable
fun EnCasaProcedureDialog(
    game: EnCasaGameState,
    viewModel: ArcanaViewModel,
    unoBotReactedIds: Set<String> = emptySet(),
    unoHumanTappedId: String? = null,
    busquedaSelectedTargetId: String? = null
) {
    val proc = game.pendingProcedure ?: return
    val responder = game.players.find { it.id == proc.currentResponderId }
    val activator = game.players.find { it.id == proc.activatorPlayerId }
    val others = game.players.filter { it.id != proc.activatorPlayerId }
    val skillId = proc.skillSlotNumber?.let { SkillId.fromSlot(it) }
    val skillTheme = skillVisualTheme(skillId)
    val skillMeta = proc.skillSlotNumber?.let { SkillLibrary.bySlot(it, game.skillOverrides) }
    val humanCount = game.players.count { it.type == PlayerType.HUMAN }

    val requiresPrivateHandOff = proc.type in setOf(
        PendingProcedureType.MALA_SELECCION,
        PendingProcedureType.QUIEN_DA_MAS,
        PendingProcedureType.JUICIO_FINAL,
        PendingProcedureType.EL_MAS_AMADO,
        PendingProcedureType.LA_ULTIMA_MENTIRA,
        PendingProcedureType.OJO_DE_SENU,
        PendingProcedureType.GOLPE_EN_CADENA,
        PendingProcedureType.RULETA_RUSA,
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
                        text = "Entrega el dispositivo a ${responder.name}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "La elección y las cartas privadas permanecen ocultas hasta confirmar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedAsh,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.revealProcedureForResponder(responder.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("proc_privacy_reveal_button")
                    ) {
                        Text("SOY ${responder.name.uppercase()} · MOSTRAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("INSTRUCCIONES DE ${skillMeta.name.uppercase()}", color = AntiqueGoldBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(skillMeta.description, color = ParchmentText, fontSize = 12.sp)
                            Text("Efecto: ${skillMeta.effectSummary}", color = ArcaneShield, fontSize = 11.5.sp)
                        }
                    }
                }

                // Private voting / simultaneous progress counter (never leaks individual choices!)
                if (!proc.revealReady && proc.pendingPlayerIds.size > 1 && proc.type in setOf(
                        PendingProcedureType.MALA_SELECCION,
                        PendingProcedureType.QUIEN_DA_MAS,
                        PendingProcedureType.EL_MAS_AMADO
                    )
                ) {
                    val doneCount = proc.secretChoices.size
                    val totalCount = proc.pendingPlayerIds.size
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneShield.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Participantes listos (votos ocultos)", color = MutedAsh, fontSize = 11.sp)
                                Text("$doneCount / $totalCount", color = ArcaneShield, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { (doneCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = ArcaneShield,
                                trackColor = ObsidianCardBorder
                            )
                        }
                    }
                }

                // Chronological action log (who activated, target, who acts next, result)
                if (proc.actionLog.isNotEmpty()) {
                    Surface(
                        color = Color(0xAA130E1C),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            proc.actionLog.takeLast(4).forEach { entry ->
                                Text("• $entry", color = ParchmentText.copy(alpha = 0.88f), fontSize = 10.5.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = ObsidianCardBorder)

                if (proc.statusMessage.isNotBlank() && !proc.revealReady) {
                    Text(proc.statusMessage, color = ParchmentText, style = MaterialTheme.typography.bodyMedium)
                }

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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    game.players.forEach { p ->
                                        val sc = proc.quienDaMasScores[p.id] ?: 0
                                        val isLoser = p.id in proc.penalizedPlayerIds
                                        Surface(
                                            color = if (isLoser) ArcaneCrimson.copy(alpha = 0.22f) else ObsidianElevated,
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isLoser) ArcaneCrimson else ObsidianCardBorder
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(p.name, color = ParchmentText, fontSize = 10.sp, maxLines = 1)
                                                Text(
                                                    if (isLoser) "$sc (+${proc.quienDaMasPotCount})" else "$sc",
                                                    color = if (isLoser) ArcaneCrimson else AntiqueGoldBright,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { viewModel.acknowledgeProcedureReveal() },
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("proc_ack_button")
                    ) {
                        Text("CONTINUAR", fontWeight = FontWeight.Bold)
                    }
                    return@Column
                }

                when (proc.type) {
                    PendingProcedureType.CHOOSE_COLOR_WHEEL -> {
                        BlackCardColorWheel(
                            disabledColor = game.activeColor,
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
                                    TavernMiniAvatar(relSeatIndex = relIdx, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, color = ParchmentText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                        Text(
                                            "${seatTheme.label} · ${p.hand.size} cartas",
                                            color = seatTheme.rim.copy(alpha = 0.85f),
                                            fontSize = 11.sp
                                        )
                                    }
                                    Icon(Icons.Rounded.Link, contentDescription = "Vincular a ${p.name}", tint = ArcaneCrimson, modifier = Modifier.size(22.dp))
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
                        Surface(
                            color = ArcaneShield.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.4.dp, ArcaneShield),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = ArcaneShield, modifier = Modifier.size(28.dp))
                                Text(
                                    "Domo Impenetrable protege exclusivamente a ${selfPlayer.name} durante 6 turnos secuenciales.",
                                    color = ParchmentText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Button(
                            onClick = { viewModel.resolveDomo(selfPlayer.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("domo_activate_self")
                        ) {
                            Text("ACTIVAR DOMO EN MÍ", fontWeight = FontWeight.ExtraBold)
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
                                    "Elige a un jugador de la mesa para que busque un color",
                                    color = AntiqueGoldBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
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
                                        TavernMiniAvatar(relSeatIndex = relIdx, size = 46.dp)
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
                                TavernMiniAvatar(relSeatIndex = relIdx, size = 40.dp, highlighted = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedTarget.name,
                                        color = ParchmentText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = if (chosenColor != null) {
                                            "Buscará una carta ${chosenColor!!.label.uppercase()} en el mazo"
                                        } else {
                                            "Toca un cuadrante del círculo de colores"
                                        },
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
                        DivideYVencerasProcedureContent(
                            game = game,
                            activator = player,
                            viewModel = viewModel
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

                            // Exact required instruction banner
                            Surface(
                                color = Color(0xEC241608),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.3.dp, AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "«Puedes robar hasta 2 cartas, pero debes devolver la misma cantidad».",
                                        color = AntiqueGoldBright,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Intercambios válidos: 0 ↔ 0, 1 ↔ 1 o 2 ↔ 2 (máx. $maxAllowed)",
                                        color = MutedAsh,
                                        fontSize = 10.5.sp,
                                        textAlign = TextAlign.Center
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
                                                TavernMiniAvatar(relSeatIndex = targetRelIdx, size = 28.dp)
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
                                                TavernMiniAvatar(relSeatIndex = 0, size = 28.dp)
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
                            Text("Color secreto (los demás no deben verlo):", color = ArcaneCrimson, fontSize = 12.sp)
                            ColorSearchWheel(
                                selectedColor = null,
                                onSelectColor = { color ->
                                    viewModel.audio.skillAudio.playColorWheelConfirm(color)
                                    viewModel.submitMalaSeleccionColor(color)
                                },
                                wheelSize = 196.dp
                            )
                        } else {
                            val r = responder ?: return@Column
                            // Strictly forbid black/+2, uncolored, and locked cards!
                            val eligibleColored = r.hand.filter {
                                it.color != null && it.color in CardColor.PLAYABLE_COLORS && !game.isCardLocked(it.id)
                            }
                            Text(
                                "Turno privado de ${r.name}: elige 1 carta de color (las negras +2 y bloqueadas no son válidas).",
                                color = AntiqueGoldBright,
                                fontSize = 12.5.sp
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
                                Text("No tienes cartas de color desbloqueadas.", color = MutedAsh, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.submitMalaSeleccionCard(r.id, "NONE") },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mala_seleccion_none_button")
                            ) {
                                Text("No tengo color válido (+4)", color = ArcaneCrimson)
                            }
                        }
                    }

                    PendingProcedureType.MEZCLA_IMPERFECTA -> {
                        val total = game.players.sumOf { it.hand.size }
                        val n = game.players.size
                        val base = total / n
                        val rem = total % n
                        var fewer by remember { mutableStateOf(setOf<String>()) }
                        val needFewer = n - rem
                        Surface(color = ObsidianSurface, shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Total de cartas: $total", color = ParchmentText, fontWeight = FontWeight.Bold)
                                Text("Jugadores: $n · Reparto base: $base", color = MutedAsh)
                                Text("Sobrantes: $rem (reciben $base + 1)", color = AntiqueGoldBright)
                            }
                        }
                        Text("Selecciona $needFewer jugador(es) que reciben menos ($base):", color = MutedAsh, fontSize = 12.sp)
                        game.players.forEach { p ->
                            val picked = p.id in fewer
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (picked) ArcaneCrimson.copy(alpha = 0.25f) else ObsidianSurface)
                                    .border(1.dp, if (picked) ArcaneCrimson else ObsidianCardBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        fewer = if (picked) fewer - p.id
                                        else if (fewer.size < needFewer) fewer + p.id
                                        else fewer
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p.name, color = ParchmentText, modifier = Modifier.weight(1f))
                                Text(if (picked) "$base cartas" else "${base + 1} cartas", color = AntiqueGoldBright, fontSize = 12.sp)
                            }
                        }
                        Button(
                            onClick = { viewModel.resolveMezcla(fewer.toList()) },
                            enabled = fewer.size == needFewer,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("REPARTIR CARTAS", fontWeight = FontWeight.Bold)
                        }
                    }

                    PendingProcedureType.RULETA_RUSA -> {
                        // Activator is strictly excluded from participating or shooting themselves!
                        val eligiblePlayers = game.players.filter { it.id != proc.activatorPlayerId }
                        if (proc.step == 0) {
                            var selectedIds by remember(proc.id) { mutableStateOf(eligiblePlayers.map { it.id }) }
                            var starterId by remember(proc.id) { mutableStateOf(eligiblePlayers.firstOrNull()?.id ?: "") }

                            Surface(
                                color = ArcaneShield.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneShield.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${activator?.name ?: "Activador"} no participa · Elige quién inicia:",
                                    color = ArcaneShield,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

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
                            RouletteCylinderHud(
                                currentChamber = proc.currentChamber,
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
                            Button(
                                onClick = { viewModel.fireRoulette(shooter.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("roulette_shoot_self")
                            ) {
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("APRETAR GATILLO (${proc.currentChamber + 1}/8)", fontWeight = FontWeight.Bold)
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
                            text = if (maxPick == 0) {
                                "${r.name} no tiene cartas numéricas disponibles para aportar."
                            } else {
                                "${r.name}: elige $maxPick carta(s) numérica(s) en secreto$quotaBadge. Quedarán en custodia temporal hasta que todos respondan (no otorga victoria anticipada)."
                            },
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp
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
                                if (maxPick == 0) "CONTINUAR SIN NUMÉRICAS" else "CONFIRMAR APORTACIÓN (${picks.size}/$maxPick)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    PendingProcedureType.LA_ULTIMA_MENTIRA -> {
                        when (proc.step) {
                            0 -> {
                                var chosenColor by remember { mutableStateOf(CardColor.ROJO) }
                                Text("1. El objetivo robará 1 carta real del mazo. Elige el color consultado:", color = AntiqueGoldBright, fontSize = 12.5.sp)
                                ColorSearchWheel(
                                    selectedColor = chosenColor,
                                    onSelectColor = { color ->
                                        chosenColor = color
                                        viewModel.audio.skillAudio.playColorWheelSelect(color)
                                    },
                                    wheelSize = 186.dp
                                )
                                Text("2. Objetivo:", color = AntiqueGoldBright, fontSize = 13.sp)
                                TargetPlayerList(others) { viewModel.submitMentiraSetup(it.id, chosenColor) }
                            }
                            1 -> {
                                Text(
                                    "Se robó 1 carta real del mazo para ti. Declara si es del color ${proc.selectedColor?.label ?: ""} (puedes mentir):",
                                    color = ParchmentText,
                                    fontSize = 12.5.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { viewModel.submitMentiraClaim(true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CardGreenSurface),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("SÍ salió", fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { viewModel.submitMentiraClaim(false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("NO salió", fontWeight = FontWeight.Bold) }
                                }
                            }
                            else -> {
                                val claimText = if (proc.claimedHasColor == true) "SÍ" else "NO"
                                Text(
                                    "El objetivo afirmó que $claimText salió ${proc.selectedColor?.label ?: ""}. ¿Le crees?",
                                    color = ParchmentText,
                                    fontSize = 12.5.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { viewModel.resolveMentira(true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Dice VERDAD", fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { viewModel.resolveMentira(false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Está MINTIENDO", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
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
                            Surface(color = ObsidianSurface, shape = RoundedCornerShape(12.dp)) {
                                Text(
                                    "Castigo acumulado actual: +${proc.chainPenalty} cartas\n(Todos los que pasaron + quien acepte)",
                                    color = ArcaneCrimson,
                                    fontWeight = FontWeight.Bold,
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
                                ) { Text("PASAR (+${proc.chainPenalty + 2})", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    PendingProcedureType.EL_MAS_AMADO -> {
                        val r = responder ?: return@Column
                        Text("Voto secreto e independiente de ${r.name}:", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                        TargetPlayerList(game.players.filter { it.id != r.id }) { candidate ->
                            viewModel.submitElMasAmadoVote(r.id, candidate.id)
                        }
                    }

                    PendingProcedureType.CADENAS_PERPETUAS -> {
                        Text(
                            "Elige un rival: el sistema encadenará automáticamente 3 de sus cartas al azar boca abajo (5 turnos secuenciales).",
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp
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
                            "${r.name}: devuelve $required carta(s) al fondo del mazo para equilibrar con la mano menor ($minHand cartas).",
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp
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
                            Text("DEVOLVER AL FONDO (${picks.size}/$required)", fontWeight = FontWeight.Bold)
                        }
                    }

                    PendingProcedureType.EPIDEMIA -> {
                        Text(
                            "Epidemia activa durante 10 turnos unitarios. Todos los Saltos y +2 jugados por otros se propagan.",
                            color = ParchmentText,
                            fontSize = 12.5.sp
                        )
                        Button(
                            onClick = { viewModel.acknowledgeProcedureReveal() },
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("CONTINUAR", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetPlayerList(players: List<Player>, onSelect: (Player) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        players.forEach { p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianCardBorder, RoundedCornerShape(12.dp))
                    .clickable { onSelect(p) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("target_${p.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (p.type == PlayerType.BOT) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                    contentDescription = null,
                    tint = AntiqueGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(p.name, color = ParchmentText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${p.hand.size} cartas", color = MutedAsh, fontSize = 12.sp)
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
    participantNames: List<String> = emptyList(),
    activeIndex: Int = 0
) {
    val spin by animateFloatAsState(
        targetValue = currentChamber * 45f + activeIndex * 360f,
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
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45f + spin - 90f).toDouble())
                val cx = center.x + r * 0.60f * cos(angle).toFloat()
                val cy = center.y + r * 0.60f * sin(angle).toFloat()
                val used = i < currentChamber
                drawCircle(
                    color = when {
                        used -> Color(0xFF2B2435)
                        i == currentChamber -> ArcaneCrimson
                        else -> Color(0xFF140F1B)
                    },
                    radius = 15f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (i == currentChamber) AntiqueGoldBright else AntiqueGold.copy(alpha = 0.7f),
                    radius = 15f,
                    center = Offset(cx, cy),
                    style = Stroke(2.2f)
                )
            }
            drawCircle(color = AntiqueGoldBright, radius = 16f)
        }
        Text(
            text = "${currentChamber + 1}/8",
            color = ObsidianNight,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
