package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaPaceController
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Estado visual de un disparo ya resuelto o en ejecución por el motor/servidor.
 * La animación NUNCA decide el resultado; solo lo presenta cinematográficamente.
 */
data class RouletteShotPresentation(
    val id: Long,
    val shooterId: String,
    val shooterName: String,
    val chamberNumber: Int, // 1..8
    val isHit: Boolean,
    val isResolving: Boolean,
    val phaseLabel: String = ""
)

private enum class RouletteCinemaPhase {
    LOAD_CYLINDER,
    SELECT_PARTICIPANTS,
    CHOOSE_STARTER,
    PARTICIPANT_TURN,
    RESULT,
    CLOSING
}

/**
 * Experiencia cinematográfica de 6 fases para Ruleta Rusa (estética medieval-oscura).
 * - Se usa de forma IDÉNTICA para jugadores humanos y bots (sin mostrar jamás «BOT PENSANDO»).
 * - Nunca revela cuál es la recámara cargada antes del disparo.
 * - Respeta las reglas oficiales: activador excluido, 8 recámaras (7 vacías + 1 cargada),
 *   orden oficial de la mesa, impacto = +6 cartas.
 */
@Composable
fun RuletaRusaCinematicOverlay(
    game: EnCasaGameState,
    proc: PendingProcedure,
    settings: GameSettings,
    skillAudio: ArcanaSkillAudio?,
    activeShot: RouletteShotPresentation?,
    canHumanConfigure: Boolean,
    canHumanFire: Boolean,
    onConfigureRoulette: (participantIds: List<String>, starterId: String) -> Unit,
    onFireTrigger: (shooterId: String) -> Unit,
    onAcknowledgeClosing: () -> Unit
) {
    val activator = remember(game.players, proc.activatorPlayerId) {
        game.players.find { it.id == proc.activatorPlayerId }
    }
    val eligiblePlayers = remember(game.players, proc.activatorPlayerId) {
        game.players.filter { it.id != proc.activatorPlayerId }
    }
    val participants = remember(game.players, proc.rouletteParticipantIds, proc.activatorPlayerId) {
        proc.rouletteParticipantIds
            .filter { it != proc.activatorPlayerId }
            .mapNotNull { id -> game.players.find { it.id == id } }
            .ifEmpty { eligiblePlayers }
    }
    val activeShooter = remember(participants, proc.rouletteShooterId, activeShot) {
        val id = activeShot?.shooterId ?: proc.rouletteShooterId
        participants.find { it.id == id } ?: participants.firstOrNull()
    }
    val nextShooter = remember(participants, activeShooter) {
        if (participants.size <= 1 || activeShooter == null) null
        else {
            val idx = participants.indexOfFirst { it.id == activeShooter.id }.coerceAtLeast(0)
            participants[(idx + 1) % participants.size]
        }
    }

    val animEnabled = settings.animationsEnabled
    val paceUnit = remember(settings) {
        ArcanaPaceController.scaledDuration(1000L, settings, minMs = 480L, maxMs = 1550L).toFloat() / 1000f
    }

    // Track initial 6-phase cinematic intro per procedure instance
    var introPhase by remember(proc.id) {
        mutableStateOf(
            if (proc.revealReady) RouletteCinemaPhase.CLOSING
            else if (animEnabled && proc.step == 0) RouletteCinemaPhase.LOAD_CYLINDER
            else if (proc.step == 0) RouletteCinemaPhase.SELECT_PARTICIPANTS
            else if (animEnabled && proc.currentChamber == 0) RouletteCinemaPhase.CHOOSE_STARTER
            else RouletteCinemaPhase.PARTICIPANT_TURN
        )
    }
    var loadedChambersCount by remember(proc.id) { mutableIntStateOf(if (animEnabled && proc.step == 0) 0 else 8) }
    var litParticipantsCount by remember(proc.id) { mutableIntStateOf(if (animEnabled) 0 else participants.size) }
    var cylinderSpinTrigger by remember(proc.id) { mutableIntStateOf(0) }
    var chamberResultFlash by remember(proc.id) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var lastShotIdSeen by remember(proc.id) { mutableLongStateOf(0L) }

    // Phase 1: Cylinder loading ceremony (7 empty + 1 hidden — visually sealed/identical!)
    LaunchedEffect(proc.id, introPhase, animEnabled) {
        if (introPhase == RouletteCinemaPhase.LOAD_CYLINDER) {
            if (!animEnabled) {
                loadedChambersCount = 8
                introPhase = RouletteCinemaPhase.SELECT_PARTICIPANTS
                return@LaunchedEffect
            }
            for (i in 1..8) {
                loadedChambersCount = i
                skillAudio?.playRouletteCylinderLoad(i - 1)
                delay((135L * paceUnit).toLong().coerceIn(75L, 220L))
            }
            cylinderSpinTrigger++
            skillAudio?.playRouletteChamberSpin("rr_spin_${proc.id}")
            delay((850L * paceUnit).toLong().coerceIn(450L, 1250L))
            introPhase = RouletteCinemaPhase.SELECT_PARTICIPANTS
        }
    }

    // When engine advances from step 0 -> step 1, smoothly play progressive participant illumination & starter spotlight
    LaunchedEffect(proc.id, proc.step, proc.revealReady, animEnabled) {
        if (proc.revealReady) {
            introPhase = RouletteCinemaPhase.CLOSING
            return@LaunchedEffect
        }
        if (proc.step == 1 && introPhase == RouletteCinemaPhase.SELECT_PARTICIPANTS) {
            litParticipantsCount = 0
            if (animEnabled) {
                for (i in 1..participants.size) {
                    litParticipantsCount = i
                    skillAudio?.playRouletteTick(i)
                    delay((190L * paceUnit).toLong().coerceIn(100L, 310L))
                }
            } else {
                litParticipantsCount = participants.size
            }
            introPhase = RouletteCinemaPhase.CHOOSE_STARTER
        }
        if (proc.step == 1 && introPhase == RouletteCinemaPhase.CHOOSE_STARTER) {
            if (animEnabled) {
                skillAudio?.playRouletteLock("rr_start_${proc.id}")
                delay((1250L * paceUnit).toLong().coerceIn(600L, 1900L))
            }
            litParticipantsCount = participants.size
            introPhase = RouletteCinemaPhase.PARTICIPANT_TURN
        }
    }

    // React to live shot presentation (both Human & Bot use the exact same sequence!)
    LaunchedEffect(activeShot?.id, activeShot?.isResolving) {
        val shot = activeShot ?: return@LaunchedEffect
        if (shot.id != lastShotIdSeen) {
            lastShotIdSeen = shot.id
            if (shot.isResolving) {
                chamberResultFlash = null
                cylinderSpinTrigger++
                skillAudio?.playRouletteSuspenseBeat("rr_susp_${shot.id}")
            }
        }
        if (!shot.isResolving) {
            chamberResultFlash = shot.isHit to if (shot.isHit) {
                "¡IMPACTO! ${shot.shooterName} roba 6 cartas."
            } else {
                "Recámara ${shot.chamberNumber}/8 vacía. ${shot.shooterName} respira aliviado."
            }
            if (!shot.isHit) {
                skillAudio?.playRouletteDryRelief("rr_rel_${shot.id}")
            }
        }
    }

    val effectivePhase = when {
        proc.revealReady -> RouletteCinemaPhase.CLOSING
        activeShot != null && !activeShot.isResolving -> RouletteCinemaPhase.RESULT
        activeShot != null && activeShot.isResolving -> RouletteCinemaPhase.PARTICIPANT_TURN
        else -> introPhase
    }

    // Continuous cylinder rotation
    val cylinderAngle by animateFloatAsState(
        targetValue = (cylinderSpinTrigger * 405f) + (proc.currentChamber * 45f),
        animationSpec = tween(
            durationMillis = if (animEnabled) (760f * paceUnit).toInt().coerceIn(420, 1200) else 0,
            easing = FastOutSlowInEasing
        ),
        label = "rr_cylinder_angle"
    )

    // Non-graphic impact flash & micro camera shake
    val isImpact = effectivePhase == RouletteCinemaPhase.RESULT && (activeShot?.isHit == true) ||
        effectivePhase == RouletteCinemaPhase.CLOSING
    val impactAlpha by animateFloatAsState(
        targetValue = if (activeShot?.isHit == true && !activeShot.isResolving) 0.52f else 0f,
        animationSpec = tween(durationMillis = if (activeShot?.isHit == true) 180 else 420),
        label = "rr_impact_flash"
    )
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(activeShot?.id, activeShot?.isResolving) {
        if (activeShot?.isHit == true && !activeShot.isResolving && animEnabled) {
            for (amp in listOf(14f, -12f, 9f, -6f, 3f, 0f)) {
                shakeOffset.animateTo(amp, tween(45))
            }
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    // Calculate revolver barrel target angle pointing toward active shooter on the arc
    val activeIdx = remember(participants, activeShooter) {
        participants.indexOfFirst { it.id == activeShooter?.id }.coerceAtLeast(0)
    }
    val seatAngleDeg = remember(participants.size, activeIdx) {
        if (participants.size <= 1) 0f
        else -90f + (activeIdx.toFloat() / participants.size.toFloat()) * 360f
    }
    val pointerAngle by animateFloatAsState(
        targetValue = seatAngleDeg,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 135f),
        label = "rr_pointer_angle"
    )

    // Selection state for Step 0 (human activator chooses participants + starter)
    var selectedIds by remember(proc.id) { mutableStateOf(eligiblePlayers.map { it.id }) }
    var starterId by remember(proc.id) { mutableStateOf(eligiblePlayers.firstOrNull()?.id.orEmpty()) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xF0241315), Color(0xF60B0609), Color(0xFA050305)),
                        radius = 1200f
                    )
                )
                .graphicsLayer { translationX = shakeOffset.value }
                .testTag("ruleta_rusa_cinematic_overlay")
        ) {
            // Subtle candlelit / crimson impact vignette (non-graphic)
            if (impactAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFD9304F).copy(alpha = impactAlpha))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header banner
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC2A0D12),
                    border = BorderStroke(1.2.dp, AntiqueGoldBright.copy(alpha = 0.72f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = null,
                            tint = ArcaneCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (effectivePhase) {
                                RouletteCinemaPhase.LOAD_CYLINDER -> "RULETA RUSA · CARGANDO TAMBOR"
                                RouletteCinemaPhase.SELECT_PARTICIPANTS -> "RULETA RUSA · PARTICIPANTES"
                                RouletteCinemaPhase.CHOOSE_STARTER -> "RULETA RUSA · QUIÉN INICIA"
                                RouletteCinemaPhase.PARTICIPANT_TURN -> "RULETA RUSA · CÁMARA ${proc.currentChamber + 1}/8"
                                RouletteCinemaPhase.RESULT -> "RULETA RUSA · RESULTADO"
                                RouletteCinemaPhase.CLOSING -> "RULETA RUSA · FINALIZADA"
                            },
                            color = AntiqueGoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Activator exclusion reminder
                if (activator != null) {
                    Text(
                        text = "${activator.name} activó la ruleta y queda excluido del disparo.",
                        color = MutedAsh,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // Central Dark-Fantasy Wooden Table & Gunmetal 8-Chamber Revolver
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xF0170E12),
                    border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(228.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Round wooden table & atmospheric candlelight ring + gunmetal revolver cylinder
                            RevolverCylinderStage(
                                size = 216.dp,
                                cylinderAngleDeg = cylinderAngle,
                                loadedChambers = loadedChambersCount,
                                firedChambers = proc.currentChamber,
                                showBarrelPointer = effectivePhase in setOf(
                                    RouletteCinemaPhase.CHOOSE_STARTER,
                                    RouletteCinemaPhase.PARTICIPANT_TURN,
                                    RouletteCinemaPhase.RESULT
                                ),
                                pointerAngleDeg = pointerAngle,
                                isImpact = isImpact && effectivePhase != RouletteCinemaPhase.LOAD_CYLINDER,
                                isSuspense = activeShot?.isResolving == true
                            )

                            // Orbiting participant avatars around the table during active phases
                            if (proc.step >= 1 && participants.isNotEmpty() && effectivePhase != RouletteCinemaPhase.LOAD_CYLINDER) {
                                participants.forEachIndexed { idx, p ->
                                    val angleRad = (-90.0 + (idx.toDouble() / participants.size.toDouble()) * 360.0) * PI / 180.0
                                    val orbitRadius = 92.dp
                                    val ox = (cos(angleRad) * orbitRadius.value).dp
                                    val oy = (sin(angleRad) * orbitRadius.value).dp
                                    val isLit = idx < litParticipantsCount || effectivePhase != RouletteCinemaPhase.SELECT_PARTICIPANTS
                                    val isFocused = p.id == activeShooter?.id && effectivePhase != RouletteCinemaPhase.LOAD_CYLINDER
                                    val playerSeatIdx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                    Column(
                                        modifier = Modifier
                                            .offset(x = ox, y = oy)
                                            .graphicsLayer {
                                                alpha = if (isLit) 1f else 0.28f
                                                val sc = if (isFocused) 1.15f else 0.90f
                                                scaleX = sc
                                                scaleY = sc
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        TavernMiniAvatar(
                                            relSeatIndex = playerSeatIdx,
                                            size = if (isFocused) 44.dp else 36.dp,
                                            highlighted = isFocused,
                                            characterId = p.characterId
                                        )
                                        Text(
                                            text = p.name,
                                            color = if (isFocused) AntiqueGoldBright else ParchmentText.copy(alpha = 0.8f),
                                            fontSize = 9.5.sp,
                                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Sealed cylinder legend (NEVER reveals bullet location!)
                        Text(
                            text = "7 recámaras vacías · 1 bala oculta al azar",
                            color = ParchmentText.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )

                        // Direction & order strip once configured
                        if (proc.step >= 1 && participants.isNotEmpty()) {
                            val dirText = if (game.direction == TurnDirection.CLOCKWISE) "Horaria ↻" else "Antihoraria ↺"
                            Text(
                                text = "Dirección: $dirText · Orden: ${participants.joinToString(" → ") { it.name }}",
                                color = ArcaneShield,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Dynamic Phase Panel (smooth transitions between the 6 phases!)
                AnimatedContent(
                    targetState = effectivePhase,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "rr_phase_panel"
                ) { phase ->
                    when (phase) {
                        RouletteCinemaPhase.LOAD_CYLINDER -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "El revólver se prepara sobre la mesa…",
                                        color = AntiqueGoldBright,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Cargando tambor de 8 recámaras ($loadedChambersCount/8). La posición de la bala permanece oculta.",
                                        color = MutedAsh,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    LinearProgressIndicator(
                                        progress = { (loadedChambersCount / 8f).coerceIn(0f, 1f) },
                                        color = AntiqueGoldBright,
                                        trackColor = ObsidianCardBorder,
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }

                        RouletteCinemaPhase.SELECT_PARTICIPANTS -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (canHumanConfigure && proc.step == 0) {
                                        Text(
                                            text = "Elige quiénes participan y quién inicia:",
                                            color = AntiqueGoldBright,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        eligiblePlayers.forEach { p ->
                                            val inGroup = p.id in selectedIds
                                            val isStarter = starterId == p.id && inGroup
                                            val seatIdx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (inGroup) Color(0x446E1220) else ObsidianElevated)
                                                    .border(
                                                        width = if (isStarter) 1.5.dp else 1.dp,
                                                        color = if (isStarter) AntiqueGoldBright else ObsidianCardBorder,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable {
                                                        selectedIds = if (inGroup && selectedIds.size > 1) selectedIds - p.id
                                                        else if (!inGroup) selectedIds + p.id
                                                        else selectedIds
                                                        if (starterId !in selectedIds) starterId = selectedIds.first()
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                TavernMiniAvatar(
                                                    relSeatIndex = seatIdx,
                                                    size = 34.dp,
                                                    highlighted = isStarter,
                                                    characterId = p.characterId
                                                )
                                                Text(
                                                    text = p.name,
                                                    color = ParchmentText,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (inGroup) {
                                                    TextButton(
                                                        onClick = { starterId = p.id },
                                                        modifier = Modifier.heightIn(min = 48.dp).testTag("roulette_starter_${p.id}")
                                                    ) {
                                                        Text(
                                                            text = if (isStarter) "INICIA ✓" else "INICIAR",
                                                            color = if (isStarter) AntiqueGoldBright else MutedAsh,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Button(
                                            onClick = { onConfigureRoulette(selectedIds, starterId) },
                                            enabled = selectedIds.isNotEmpty() && starterId.isNotBlank(),
                                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("roulette_start_button")
                                        ) {
                                            Text("PREPARAR RULETA (${selectedIds.size} JUG.)", fontWeight = FontWeight.ExtraBold)
                                        }
                                    } else {
                                        Text(
                                            text = "Seleccionando participantes sobre la mesa…",
                                            color = AntiqueGoldBright,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "Cada retrato se ilumina al entrar en la ronda.",
                                            color = MutedAsh,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.CHOOSE_STARTER -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xF0241812),
                                border = BorderStroke(1.5.dp, AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "INICIA: ${activeShooter?.name?.uppercase().orEmpty()}",
                                        color = AntiqueGoldBright,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    if (nextShooter != null) {
                                        Text(
                                            text = "Después sigue: ${nextShooter.name}",
                                            color = ParchmentText.copy(alpha = 0.85f),
                                            fontSize = 12.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.PARTICIPANT_TURN -> {
                            val shooter = activeShooter ?: return@AnimatedContent
                            val seatIdx = game.players.indexOfFirst { it.id == shooter.id }.coerceAtLeast(0)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianSurface.copy(alpha = 0.96f),
                                border = BorderStroke(1.5.dp, if (activeShot?.isResolving == true) ArcaneCrimson else AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        TavernMiniAvatar(
                                            relSeatIndex = seatIdx,
                                            size = 52.dp,
                                            highlighted = true,
                                            characterId = shooter.characterId
                                        )
                                        Column {
                                            Text(
                                                text = "TURNO DE ${shooter.name.uppercase()}",
                                                color = AntiqueGoldBright,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                            Text(
                                                text = if (activeShot?.isResolving == true) {
                                                    "El tambor gira en silencio… preparando el disparo."
                                                } else if (nextShooter != null) {
                                                    "Siguiente en el orden: ${nextShooter.name}"
                                                } else {
                                                    "Cámara ${proc.currentChamber + 1} de 8"
                                                },
                                                color = MutedAsh,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    if (activeShot?.isResolving == true) {
                                        LinearProgressIndicator(
                                            color = ArcaneCrimson,
                                            trackColor = ObsidianCardBorder,
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else if (canHumanFire && shooter.type == PlayerType.HUMAN) {
                                        Button(
                                            onClick = { onFireTrigger(shooter.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("roulette_shoot_self")
                                        ) {
                                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("APRETAR GATILLO (${proc.currentChamber + 1}/8)", fontWeight = FontWeight.ExtraBold)
                                        }
                                    } else {
                                        // Same cinematic immersion for bot turns — NEVER "BOT PENSANDO"!
                                        Text(
                                            text = "${shooter.name} apoya el dedo sobre el gatillo…",
                                            color = ParchmentText.copy(alpha = 0.88f),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.RESULT -> {
                            val hit = activeShot?.isHit == true
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (hit) Color(0xF0380E16) else Color(0xF012221E),
                                border = BorderStroke(1.8.dp, if (hit) ArcaneCrimson else Color(0xFF4ECDC4)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hit) Icons.Rounded.Whatshot else Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = if (hit) Color(0xFFFF8A9B) else Color(0xFF7CF2C4),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = if (hit) "¡IMPACTO!" else "CLICK… VACÍA",
                                        color = if (hit) Color(0xFFFFB0BD) else Color(0xFF9BF7D3),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = chamberResultFlash?.second
                                            ?: if (hit) "${activeShooter?.name ?: "Jugador"} roba 6 cartas."
                                            else "Recámara vacía. El tambor avanza al siguiente participante.",
                                        color = ParchmentText,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        RouletteCinemaPhase.CLOSING -> {
                            val affectedName = proc.penalizedPlayerIds.firstOrNull()
                                ?.let { pid -> game.players.find { it.id == pid }?.name }
                                ?: activeShooter?.name
                                ?: "Participante"
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xF52A0F16),
                                border = BorderStroke(1.8.dp, AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "RESULTADO FINAL",
                                        color = AntiqueGoldBright,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.2.sp
                                    )
                                    Text(
                                        text = proc.revealSummary ?: "¡Impacto! $affectedName roba 6 cartas.",
                                        color = ParchmentText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = onAcknowledgeClosing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AntiqueGold,
                                            contentColor = ObsidianNight
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("roulette_closing_continue_button")
                                    ) {
                                        Text("CONTINUAR A LA MESA", fontWeight = FontWeight.ExtraBold)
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

/**
 * Tambor metálico de 8 recámaras sobre madera oscura con iluminación de vela.
 * Todas las recámaras cerradas lucen idénticas para NO revelar la posición de la bala.
 */
@Composable
internal fun RevolverCylinderStage(
    size: Dp,
    cylinderAngleDeg: Float,
    loadedChambers: Int,
    firedChambers: Int,
    showBarrelPointer: Boolean,
    pointerAngleDeg: Float,
    isImpact: Boolean,
    isSuspense: Boolean
) {
    Canvas(modifier = Modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val tableR = this.size.minDimension * 0.46f
        val cylinderR = this.size.minDimension * 0.25f

        // Outer candlelit dark wood table ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isImpact) Color(0xAA6A1624) else if (isSuspense) Color(0x883A2218) else Color(0x66311F16),
                    Color(0xEE180F0C),
                    Color(0xFF0A0607)
                ),
                center = Offset(cx, cy),
                radius = tableR * 1.15f
            ),
            radius = tableR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = AntiqueGold.copy(alpha = 0.42f),
            radius = tableR,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f)
        )

        // Subtle engraved barrel pointer aiming toward the active participant seat
        if (showBarrelPointer) {
            rotate(degrees = pointerAngleDeg, pivot = Offset(cx, cy)) {
                val barrelStart = Offset(cx + cylinderR * 0.85f, cy - 8f)
                drawRoundRect(
                    color = Color(0xFF3E3D47),
                    topLeft = barrelStart,
                    size = Size(cylinderR * 0.92f, 16f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = AntiqueGoldBright.copy(alpha = 0.7f),
                    topLeft = Offset(cx + cylinderR * 1.62f, cy - 5f),
                    size = Size(10f, 10f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                // Sight triangle pointing directly at shooter
                val tip = Path().apply {
                    moveTo(cx + tableR * 0.84f, cy)
                    lineTo(cx + tableR * 0.72f, cy - 8f)
                    lineTo(cx + tableR * 0.72f, cy + 8f)
                    close()
                }
                drawPath(tip, color = if (isSuspense) ArcaneCrimson else AntiqueGoldBright)
            }
        }

        // Forged gunmetal cylinder body (rotates smoothly on load & trigger spin)
        rotate(degrees = cylinderAngleDeg, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF56515E), Color(0xFF28252E), Color(0xFF151319)),
                    center = Offset(cx - cylinderR * 0.22f, cy - cylinderR * 0.22f),
                    radius = cylinderR * 1.35f
                ),
                radius = cylinderR,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = 0.65f),
                radius = cylinderR,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )

            // 8 chambers (NEVER distinguishes loaded bullet vs empty chamber!)
            val holeOrbit = cylinderR * 0.60f
            val holeR = cylinderR * 0.165f
            for (i in 0 until 8) {
                val ang = (-90.0 + i * 45.0) * PI / 180.0
                val hx = cx + (cos(ang) * holeOrbit).toFloat()
                val hy = cy + (sin(ang) * holeOrbit).toFloat()
                val isFired = i < firedChambers
                val isLoadedVisually = i < loadedChambers

                drawCircle(
                    color = when {
                        isFired -> Color(0xFF0A080C)
                        isLoadedVisually -> Color(0xFF3E3440) // uniform sealed metallic cap
                        else -> Color(0xFF18141B)
                    },
                    radius = holeR,
                    center = Offset(hx, hy)
                )
                drawCircle(
                    color = when {
                        isFired -> MutedAsh.copy(alpha = 0.35f)
                        isLoadedVisually -> AntiqueGold.copy(alpha = 0.85f)
                        else -> Color(0xFF4C4552)
                    },
                    radius = holeR,
                    center = Offset(hx, hy),
                    style = Stroke(width = 2f, cap = StrokeCap.Round)
                )
            }

            // Center brass axle pin
            drawCircle(
                color = AntiqueGold,
                radius = cylinderR * 0.18f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0xFF1D1510),
                radius = cylinderR * 0.08f,
                center = Offset(cx, cy)
            )
        }
    }
}
