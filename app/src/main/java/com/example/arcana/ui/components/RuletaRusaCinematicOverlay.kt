package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.engine.ArcanaPaceController
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    PRESENTATION,
    PREP_DRUM,
    SPIN_DRUM,
    SELECT_PARTICIPANTS,
    READY_STARTER,
    PARTICIPANT_TURN,
    RESULT,
    CLOSING
}

/**
 * Nueva dirección artística y cinematográfica de «Ruleta Rusa» integrada directamente
 * sobre la mesa tridimensional de ARCANA:
 * - Ventana atmosférica semitransparente que deja visible la mesa real (cero minijuego aislado).
 * - Revólver 3D oscuro apoyado físicamente sobre la mesa con apertura real de tambor,
 *   carga estilizada sin revelar jamás la recámara y giro con inercia natural.
 * - CERO ruletas de casquillos y CERO flechas indicadoras: cada participante conserva su skin
 *   auténtica (humanos y bots) y el tirador activo destaca mediante aura roja e iluminación.
 * - Secuencia de cámara fluida (plano general → revólver → tambor → participantes → tirador →
 *   tensión → reacción → regreso limpio a la mesa).
 * - Paridad total En Casa y Online (si Online solo envía cambios de cámara, sintetiza la
 *   coreografía de disparo deduplicada sin alterar reglas ni servidor).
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

    // Online fallback: synthesize a clean deduplicated visual shot when the server advances chamber or revealReady
    var onlineSynthShot by remember(proc.id) { mutableStateOf<RouletteShotPresentation?>(null) }
    var lastObservedChamber by remember(proc.id) { mutableIntStateOf(proc.currentChamber) }
    var lastObservedShooterId by remember(proc.id) { mutableStateOf(proc.rouletteShooterId) }
    var synthSeq by remember(proc.id) { mutableLongStateOf(0L) }

    LaunchedEffect(proc.id, proc.currentChamber, proc.revealReady, activeShot?.id) {
        if (activeShot != null) {
            lastObservedChamber = proc.currentChamber
            lastObservedShooterId = proc.rouletteShooterId
            return@LaunchedEffect
        }
        if (proc.step == 1 && (proc.currentChamber > lastObservedChamber || (proc.revealReady && onlineSynthShot == null))) {
            val shooterId = lastObservedShooterId ?: proc.rouletteShooterId ?: participants.firstOrNull()?.id
            val shooterName = game.players.find { it.id == shooterId }?.name ?: "Jugador"
            val chamberCountNow = ArcanaGameEngine.rouletteChamberCount(game)
            val chamberNum = (lastObservedChamber + 1).coerceIn(1, chamberCountNow)
            val hit = proc.revealReady
            val id = 900_000L + (++synthSeq)
            onlineSynthShot = RouletteShotPresentation(
                id = id,
                shooterId = shooterId.orEmpty(),
                shooterName = shooterName,
                chamberNumber = chamberNum,
                isHit = hit,
                isResolving = false,
                phaseLabel = if (hit) "¡IMPACTO!" else "Recámara vacía"
            )
            lastObservedChamber = proc.currentChamber
            lastObservedShooterId = proc.rouletteShooterId
            delay(if (hit) 1700L else 1250L)
            if (onlineSynthShot?.id == id) {
                onlineSynthShot = null
            }
        } else {
            lastObservedChamber = proc.currentChamber
            lastObservedShooterId = proc.rouletteShooterId
        }
    }

    val effectiveShot = activeShot ?: onlineSynthShot

    val chamberCount = remember(game.skillOverrides) {
        ArcanaGameEngine.rouletteChamberCount(game)
    }
    val shotPenalty = remember(game.skillOverrides) {
        ArcanaGameEngine.roulettePenaltyCards(game)
    }

    val activeShooter = remember(participants, proc.rouletteShooterId, proc.currentResponderId, effectiveShot) {
        val id = effectiveShot?.shooterId ?: proc.rouletteShooterId ?: proc.currentResponderId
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
    val reducedMotion = settings.reducedMotion
    val highQuality = !reducedMotion
    val paceUnit = remember(settings) {
        ArcanaPaceController.scaledDuration(1000L, settings, minMs = 520L, maxMs = 1500L).toFloat() / 1000f
    }

    var introPhase by remember(proc.id) {
        mutableStateOf(
            when {
                proc.revealReady -> RouletteCinemaPhase.CLOSING
                animEnabled && proc.step == 0 -> RouletteCinemaPhase.PRESENTATION
                proc.step == 0 -> RouletteCinemaPhase.SELECT_PARTICIPANTS
                animEnabled && proc.currentChamber == 0 -> RouletteCinemaPhase.READY_STARTER
                else -> RouletteCinemaPhase.PARTICIPANT_TURN
            }
        )
    }

    var lastShotIdSeen by remember(proc.id) { mutableLongStateOf(0L) }
    var lastResultShotId by remember(proc.id) { mutableLongStateOf(0L) }
    var lastTurnShooterId by remember(proc.id) { mutableStateOf<String?>(null) }
    var suspenseLabel by remember(proc.id) { mutableStateOf("El revólver descansa sobre la mesa…") }

    // GPU-driven cinematic animatables (revolver mechanics + camera framing + non-graphic shot effects)
    val drumOpen = remember(proc.id) { Animatable(0f) }
    val chargeInsert = remember(proc.id) { Animatable(0f) }
    val spinDeg = remember(proc.id) { Animatable(0f) }
    val spinArcAlpha = remember(proc.id) { Animatable(0f) }
    val sheenProgress = remember(proc.id) { Animatable(-1f) }
    val revYawTilt = remember(proc.id) { Animatable(-14f) }
    val revPitchTilt = remember(proc.id) { Animatable(10f) }
    val hammerPull = remember(proc.id) { Animatable(0f) }
    val muzzleFlash = remember(proc.id) { Animatable(0f) }
    val smokeProgress = remember(proc.id) { Animatable(0f) }
    val recoilDeg = remember(proc.id) { Animatable(0f) }
    val recoilOffsetX = remember(proc.id) { Animatable(0f) }
    val shakeOffset = remember(proc.id) { Animatable(0f) }

    // 4-PHASE TABLETOP REVOLVER PREPARATION (strictly zero leaks & auto-cancels immediately if step leaves 0!)
    LaunchedEffect(proc.id, proc.step, proc.revealReady, animEnabled) {
        if (!animEnabled || proc.step != 0 || proc.revealReady) return@LaunchedEffect
        // Phase 1: Presentation — camera glides in, subtle rotation & metallic glint
        introPhase = RouletteCinemaPhase.PRESENTATION
        skillAudio?.playRouletteTurnShift("rr_pres_${proc.id}")
        launch {
            revYawTilt.animateTo(0f, tween((900f * paceUnit).toInt().coerceIn(500, 1200), easing = FastOutSlowInEasing))
        }
        launch {
            revPitchTilt.animateTo(3f, tween((900f * paceUnit).toInt().coerceIn(500, 1200), easing = FastOutSlowInEasing))
        }
        if (highQuality) {
            sheenProgress.snapTo(0f)
            sheenProgress.animateTo(1f, tween((820f * paceUnit).toInt().coerceIn(450, 1100), easing = FastOutSlowInEasing))
            sheenProgress.snapTo(-1f)
        } else {
            delay((520L * paceUnit).toLong().coerceIn(300L, 800L))
        }
        delay((260L * paceUnit).toLong().coerceIn(160L, 420L))

        // Phase 2: Drum Prep — swing cylinder open, glide single charge in, snap shut
        introPhase = RouletteCinemaPhase.PREP_DRUM
        skillAudio?.playRouletteDrumOpen("rr_open_${proc.id}")
        drumOpen.animateTo(1f, tween((480f * paceUnit).toInt().coerceIn(280, 720), easing = FastOutSlowInEasing))
        delay((160L * paceUnit).toLong().coerceIn(100L, 260L))
        skillAudio?.playRouletteCylinderLoad(0)
        chargeInsert.snapTo(0.02f)
        chargeInsert.animateTo(1f, tween((520f * paceUnit).toInt().coerceIn(300, 760), easing = FastOutSlowInEasing))
        chargeInsert.snapTo(0f)
        delay((180L * paceUnit).toLong().coerceIn(110L, 280L))
        skillAudio?.playRouletteDrumClose("rr_close_${proc.id}")
        drumOpen.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 260f))
        delay((200L * paceUnit).toLong().coerceIn(120L, 320L))

        // Phase 3: Spin — heavy natural acceleration & deceleration with mechanical ticking
        introPhase = RouletteCinemaPhase.SPIN_DRUM
        skillAudio?.playRouletteChamberSpin("rr_prep_spin_${proc.id}")
        launch {
            spinArcAlpha.snapTo(0.95f)
            delay((480L * paceUnit).toLong().coerceIn(260L, 760L))
            spinArcAlpha.animateTo(0f, tween((520f * paceUnit).toInt().coerceIn(300, 780)))
        }
        spinDeg.animateTo(
            targetValue = spinDeg.value + 720f,
            animationSpec = tween(
                durationMillis = (1150f * paceUnit).toInt().coerceIn(680, 1550),
                easing = FastOutSlowInEasing
            )
        )
        delay((220L * paceUnit).toLong().coerceIn(120L, 340L))

        // Phase 4: Settle back onto carved tabletop & open participant/starter selection
        revPitchTilt.animateTo(0f, tween(320))
        if (proc.step == 0 && !proc.revealReady) {
            introPhase = RouletteCinemaPhase.SELECT_PARTICIPANTS
        }
    }

    // Transition smoothly when activator confirms participants & starter (and never freeze on READY_STARTER!)
    LaunchedEffect(proc.id, proc.step, proc.revealReady, animEnabled) {
        if (proc.revealReady && effectiveShot == null) {
            introPhase = RouletteCinemaPhase.CLOSING
            return@LaunchedEffect
        }
        if (proc.step == 1 && !proc.revealReady) {
            drumOpen.snapTo(0f)
            chargeInsert.snapTo(0f)
            spinArcAlpha.snapTo(0f)
            if (proc.currentChamber == 0 && introPhase != RouletteCinemaPhase.PARTICIPANT_TURN) {
                introPhase = RouletteCinemaPhase.READY_STARTER
                if (animEnabled) {
                    skillAudio?.playRouletteLock("rr_ready_${proc.id}")
                    delay((1050L * paceUnit).toLong().coerceIn(550L, 1500L))
                }
            }
            introPhase = RouletteCinemaPhase.PARTICIPANT_TURN
        }
    }

    // Subtle atmospheric audio when the red aura shifts to the next participant
    LaunchedEffect(proc.id, activeShooter?.id, introPhase) {
        val currentId = activeShooter?.id ?: return@LaunchedEffect
        if (introPhase == RouletteCinemaPhase.PARTICIPANT_TURN &&
            lastTurnShooterId != null &&
            lastTurnShooterId != currentId &&
            effectiveShot == null
        ) {
            skillAudio?.playRouletteTurnShift("rr_shift_${proc.id}_${proc.currentChamber}_$currentId")
        }
        lastTurnShooterId = currentId
    }

    // Choreographed per-shot pickup, cock, silence beat, dry-click / impact reveal
    LaunchedEffect(effectiveShot?.id, effectiveShot?.isResolving) {
        val shot = effectiveShot ?: return@LaunchedEffect
        if (shot.isResolving && shot.id != lastShotIdSeen) {
            lastShotIdSeen = shot.id
            muzzleFlash.snapTo(0f)
            smokeProgress.snapTo(0f)
            recoilDeg.snapTo(0f)
            recoilOffsetX.snapTo(0f)
            suspenseLabel = "${shot.shooterName} toma el revólver…"
            skillAudio?.playRoulettePickup("rr_pick_${shot.id}")
            if (animEnabled) {
                launch {
                    spinDeg.animateTo(
                        targetValue = spinDeg.value + 360f,
                        animationSpec = tween((520f * paceUnit).toInt().coerceIn(300, 720), easing = FastOutSlowInEasing)
                    )
                }
                delay((420L * paceUnit).toLong().coerceIn(260L, 620L))
                suspenseLabel = "Preparando el percutor…"
                skillAudio?.playRouletteHammerCock("rr_cock_${shot.id}")
                hammerPull.animateTo(1f, tween(if (reducedMotion) 120 else 280, easing = FastOutSlowInEasing))
                suspenseLabel = "Silencio en la mesa…"
                delay((380L * paceUnit).toLong().coerceIn(220L, 560L))
                skillAudio?.playRouletteSuspenseBeat("rr_susp_${shot.id}")
            } else {
                hammerPull.snapTo(1f)
            }
        } else if (!shot.isResolving && shot.id != lastResultShotId) {
            lastResultShotId = shot.id
            hammerPull.animateTo(0f, tween(65))
            if (shot.isHit) {
                // Brief dramatic freeze beat before non-graphic impact burst
                suspenseLabel = "¡IMPACTO EN LA CÁMARA ${shot.chamberNumber}/$chamberCount!"
                delay(110L)
                if (animEnabled) {
                    launch {
                        muzzleFlash.snapTo(1f)
                        muzzleFlash.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
                    }
                    launch {
                        smokeProgress.snapTo(0.02f)
                        smokeProgress.animateTo(1f, tween(1300, easing = LinearOutSlowInEasing))
                    }
                    launch {
                        recoilDeg.snapTo(15f)
                        recoilDeg.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 210f))
                    }
                    launch {
                        recoilOffsetX.snapTo(26f)
                        recoilOffsetX.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = 230f))
                    }
                    if (!reducedMotion) {
                        launch {
                            for (amp in listOf(14f, -12f, 9f, -5f, 2f, 0f)) {
                                shakeOffset.animateTo(amp, tween(40))
                            }
                        }
                    }
                }
            } else {
                suspenseLabel = "Click… recámara vacía"
                skillAudio?.playRouletteTriggerClick("rr_trig_${shot.id}")
                delay(190L)
                skillAudio?.playRouletteDryRelief("rr_rel_${shot.id}")
                if (animEnabled) {
                    launch {
                        recoilDeg.snapTo(3.5f)
                        recoilDeg.animateTo(0f, tween(220))
                    }
                }
            }
        }
    }

    val effectivePhase = when {
        effectiveShot != null && !effectiveShot.isResolving -> RouletteCinemaPhase.RESULT
        effectiveShot != null && effectiveShot.isResolving -> RouletteCinemaPhase.PARTICIPANT_TURN
        proc.revealReady -> RouletteCinemaPhase.CLOSING
        proc.step == 1 && introPhase == RouletteCinemaPhase.READY_STARTER -> RouletteCinemaPhase.READY_STARTER
        proc.step == 1 -> RouletteCinemaPhase.PARTICIPANT_TURN
        else -> introPhase
    }

    // Dynamic camera framing (smooth GPU zoom matching shot direction — never disorienting)
    val targetCameraScale = when (effectivePhase) {
        RouletteCinemaPhase.PRESENTATION -> 1.04f
        RouletteCinemaPhase.PREP_DRUM -> 1.08f
        RouletteCinemaPhase.SPIN_DRUM -> 1.06f
        RouletteCinemaPhase.SELECT_PARTICIPANTS -> 1.0f
        RouletteCinemaPhase.READY_STARTER -> 1.0f
        RouletteCinemaPhase.PARTICIPANT_TURN -> if (effectiveShot?.isResolving == true) 1.06f else 1.02f
        RouletteCinemaPhase.RESULT -> if (effectiveShot?.isHit == true) 1.08f else 1.01f
        RouletteCinemaPhase.CLOSING -> 1.0f
    }
    val cameraScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1.0f else targetCameraScale,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "rr_director_cam"
    )
    val impactVignetteAlpha by animateFloatAsState(
        targetValue = if (effectiveShot?.isHit == true && !effectiveShot.isResolving) 0.42f else 0f,
        animationSpec = tween(durationMillis = if (effectiveShot?.isHit == true) 150 else 480),
        label = "rr_impact_vignette"
    )

    var selectedIds by remember(proc.id) { mutableStateOf(eligiblePlayers.map { it.id }) }
    var starterId by remember(proc.id) { mutableStateOf(eligiblePlayers.firstOrNull()?.id.orEmpty()) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // Semi-transparent cinematic atmosphere so the real 3D carved table remains visible underneath!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x9E210C12), Color(0xCC0B0508), Color(0xE8040204)),
                        radius = 1200f
                    )
                )
                .graphicsLayer {
                    translationX = shakeOffset.value
                }
                .testTag("ruleta_rusa_cinematic_overlay")
        ) {
            if (impactVignetteAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xAAFF2D4C).copy(alpha = impactVignetteAlpha * 0.65f),
                                    Color(0xCCD91D3A).copy(alpha = impactVignetteAlpha)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .align(Alignment.Center)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Single primary title + concise non-repeating phase subtitle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xD92A0D13),
                        border = BorderStroke(1.3.dp, AntiqueGoldBright.copy(alpha = 0.78f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flare,
                                contentDescription = null,
                                tint = ArcaneCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "RULETA RUSA",
                                color = AntiqueGoldBright,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp
                            )
                        }
                    }
                    Text(
                        text = when (effectivePhase) {
                            RouletteCinemaPhase.PRESENTATION -> "Presentación sobre la mesa"
                            RouletteCinemaPhase.PREP_DRUM -> "Preparando el tambor"
                            RouletteCinemaPhase.SPIN_DRUM -> "Girando el tambor"
                            RouletteCinemaPhase.SELECT_PARTICIPANTS -> "Selección de participantes"
                            RouletteCinemaPhase.READY_STARTER -> "Primer participante designado"
                            RouletteCinemaPhase.PARTICIPANT_TURN -> "Cámara ${(proc.currentChamber + 1).coerceIn(1, chamberCount)} de $chamberCount"
                            RouletteCinemaPhase.RESULT -> if (effectiveShot?.isHit == true) "Carga detonada" else "Recámara vacía"
                            RouletteCinemaPhase.CLOSING -> "Resolución final"
                        },
                        color = ParchmentText.copy(alpha = 0.78f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                if (activator != null && effectivePhase != RouletteCinemaPhase.PARTICIPANT_TURN && effectivePhase != RouletteCinemaPhase.RESULT) {
                    Text(
                        text = "${activator.name} activa · queda fuera del sorteo",
                        color = MutedAsh,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // MAIN TABLETOP STAGE (camera-scaled smoothly)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = cameraScale
                            scaleY = cameraScale
                        }
                ) {
                    when (effectivePhase) {
                        RouletteCinemaPhase.PARTICIPANT_TURN, RouletteCinemaPhase.RESULT -> {
                            val shooter = activeShooter
                            if (shooter != null) {
                                val seatIdx = game.players.indexOfFirst { it.id == shooter.id }.coerceAtLeast(0)
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    RouletteTurnPickupStage(
                                        shooter = shooter,
                                        shooterSeatIdx = seatIdx,
                                        cylinderSpinDeg = spinDeg.value,
                                        hammerPull = hammerPull.value,
                                        isResolving = effectiveShot?.isResolving == true,
                                        isResult = effectivePhase == RouletteCinemaPhase.RESULT,
                                        isHit = effectiveShot?.isHit == true,
                                        muzzleFlashAlpha = muzzleFlash.value,
                                        smokeProgress = smokeProgress.value,
                                        recoilDeg = recoilDeg.value,
                                        recoilOffsetX = recoilOffsetX.value,
                                        statusSubtitle = when {
                                            effectivePhase == RouletteCinemaPhase.RESULT && effectiveShot?.isHit == true ->
                                                "¡IMPACTO! ${shooter.name} roba $shotPenalty cartas."
                                            effectivePhase == RouletteCinemaPhase.RESULT ->
                                                "Click en seco · ${shooter.name} queda a salvo."
                                            effectiveShot?.isResolving == true -> suspenseLabel
                                            else -> "Turno de ${shooter.name}"
                                        },
                                        reducedMotion = reducedMotion
                                    )

                                    // Authentic participant row — NO arrows; pulsing red aura strictly marks current shooter
                                    if (participants.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            participants.forEach { p ->
                                                val isCur = p.id == shooter.id
                                                val pSeatIdx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                                RouletteAuraParticipant(
                                                    player = p,
                                                    seatIndex = pSeatIdx,
                                                    avatarSize = if (isCur) 36.dp else 28.dp,
                                                    isActive = isCur,
                                                    isRelief = isCur && effectivePhase == RouletteCinemaPhase.RESULT && effectiveShot?.isHit == false,
                                                    isImpact = isCur && effectivePhase == RouletteCinemaPhase.RESULT && effectiveShot?.isHit == true,
                                                    reducedMotion = reducedMotion,
                                                    showName = false,
                                                    modifier = Modifier.graphicsLayer {
                                                        alpha = if (isCur) 1f else 0.45f
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Tabletop Center Revolver resting physically on the oak surface (zero bullet ring / zero arrows!)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(Color(0x99321814), Color(0xBD12090B)),
                                            radius = 520f
                                        )
                                    )
                                    .border(1.2.dp, AntiqueGold.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TableRevolver3D(
                                    cylinderSpinDeg = spinDeg.value,
                                    drumOpenFraction = drumOpen.value,
                                    chargeInsertProgress = chargeInsert.value,
                                    spinArcAlpha = spinArcAlpha.value,
                                    sheenProgress = sheenProgress.value,
                                    hammerPull = 0f,
                                    liftAmount = if (effectivePhase == RouletteCinemaPhase.PREP_DRUM || effectivePhase == RouletteCinemaPhase.SPIN_DRUM) 0.35f else 0f,
                                    yawTiltDeg = revYawTilt.value,
                                    pitchTiltDeg = revPitchTilt.value,
                                    highQuality = highQuality,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(156.dp)
                                )

                                // Show authentic participants illuminated around the table rim (NO arrows!)
                                if (proc.step >= 1 && participants.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        participants.forEach { p ->
                                            val isStarter = p.id == activeShooter?.id
                                            val seatIdx = game.players.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                            RouletteAuraParticipant(
                                                player = p,
                                                seatIndex = seatIdx,
                                                avatarSize = if (isStarter) 48.dp else 36.dp,
                                                isActive = isStarter,
                                                reducedMotion = reducedMotion,
                                                showName = isStarter || participants.size <= 4,
                                                modifier = Modifier.graphicsLayer {
                                                    alpha = if (isStarter) 1f else 0.56f
                                                }
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (game.direction == TurnDirection.CLOCKWISE) "Sentido horario · 1 carga oculta entre $chamberCount"
                                        else "Sentido antihorario · 1 carga oculta entre $chamberCount",
                                        color = AntiqueGoldBright.copy(alpha = 0.80f),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Text(
                                        text = "${chamberCount - 1} recámaras vacías · 1 carga oculta",
                                        color = ParchmentText.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Dynamic action / narrative panel below the live stage
                AnimatedContent(
                    targetState = effectivePhase,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "rr_phase_panel"
                ) { phase ->
                    when (phase) {
                        RouletteCinemaPhase.PRESENTATION,
                        RouletteCinemaPhase.PREP_DRUM,
                        RouletteCinemaPhase.SPIN_DRUM -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xD9160C11),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when (phase) {
                                        RouletteCinemaPhase.PRESENTATION -> "El revólver reposa en el centro de la mesa…"
                                        RouletteCinemaPhase.PREP_DRUM -> "Abriendo el tambor y ocultando la carga…"
                                        else -> "Girando el tambor al azar…"
                                    },
                                    color = AntiqueGoldBright,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                )
                            }
                        }

                        RouletteCinemaPhase.SELECT_PARTICIPANTS -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xEB150C12),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (canHumanConfigure && proc.step == 0) {
                                        Text(
                                            text = "Elige quién participa y quién inicia:",
                                            color = AntiqueGoldBright,
                                            fontSize = 12.5.sp,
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
                                                    .background(if (inGroup) Color(0x4D6E1220) else ObsidianElevated)
                                                    .border(
                                                        width = if (isStarter) 1.5.dp else 1.dp,
                                                        color = if (isStarter) Color(0xFFFF4D6D) else ObsidianCardBorder,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable {
                                                        selectedIds = if (inGroup && selectedIds.size > 1) selectedIds - p.id
                                                        else if (!inGroup) selectedIds + p.id
                                                        else selectedIds
                                                        if (starterId !in selectedIds) starterId = selectedIds.first()
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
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
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (inGroup) {
                                                    TextButton(
                                                        onClick = { starterId = p.id },
                                                        modifier = Modifier.heightIn(min = 48.dp).testTag("roulette_starter_${p.id}")
                                                    ) {
                                                        Text(
                                                            text = if (isStarter) "INICIA ✓" else "INICIAR",
                                                            color = if (isStarter) Color(0xFFFF7A91) else MutedAsh,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { onConfigureRoulette(selectedIds, starterId) },
                                            enabled = selectedIds.isNotEmpty() && starterId.isNotBlank(),
                                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("roulette_start_button")
                                        ) {
                                            Text("INICIAR RONDA (${selectedIds.size})", fontWeight = FontWeight.ExtraBold)
                                        }
                                    } else {
                                        Text(
                                            text = "Esperando selección de participantes…",
                                            color = AntiqueGoldBright,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.READY_STARTER -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xEB2A0B13),
                                border = BorderStroke(1.5.dp, Color(0xFFFF4D6D)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "INICIA ${activeShooter?.name?.uppercase().orEmpty()}",
                                        color = Color(0xFFFFB4C2),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    if (nextShooter != null) {
                                        Text(
                                            text = "Después sigue ${nextShooter.name}",
                                            color = ParchmentText.copy(alpha = 0.80f),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.PARTICIPANT_TURN -> {
                            val shooter = activeShooter ?: return@AnimatedContent
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xEB150C12),
                                border = BorderStroke(1.4.dp, if (effectiveShot?.isResolving == true) ArcaneCrimson else AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (effectiveShot?.isResolving == true) {
                                        Text(
                                            text = suspenseLabel,
                                            color = Color(0xFFFFB4C2),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        LinearProgressIndicator(
                                            color = ArcaneCrimson,
                                            trackColor = ObsidianCardBorder,
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else if (canHumanFire && shooter.type == PlayerType.HUMAN) {
                                        if (nextShooter != null) {
                                            Text(
                                                text = "Siguiente: ${nextShooter.name}",
                                                color = MutedAsh,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        Button(
                                            onClick = { onFireTrigger(shooter.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("roulette_shoot_self")
                                        ) {
                                            Icon(Icons.Rounded.Flare, contentDescription = null, modifier = Modifier.size(19.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("APRETAR GATILLO (${(proc.currentChamber + 1).coerceIn(1, chamberCount)}/$chamberCount)", fontWeight = FontWeight.ExtraBold)
                                        }
                                    } else {
                                        val isBotShooter = shooter.type == PlayerType.BOT
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isBotShooter) Color(0xFF3A0F18) else Color.Transparent,
                                            border = if (isBotShooter) BorderStroke(1.2.dp, ArcaneCrimson.copy(alpha = 0.85f)) else null,
                                            modifier = Modifier.fillMaxWidth().testTag("roulette_bot_warning_banner")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isBotShooter) 10.dp else 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isBotShooter) {
                                                        "¡ATENCIÓN! ${shooter.name} (BOT) va a disparar automáticamente…"
                                                    } else {
                                                        "${shooter.name} toma el revólver…"
                                                    },
                                                    color = if (isBotShooter) Color(0xFFFFC4CE) else ParchmentText.copy(alpha = 0.88f),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (isBotShooter) FontWeight.ExtraBold else FontWeight.Medium,
                                                    textAlign = TextAlign.Center
                                                )
                                                if (isBotShooter) {
                                                    LinearProgressIndicator(
                                                        color = ArcaneCrimson,
                                                        trackColor = ObsidianCardBorder,
                                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        RouletteCinemaPhase.RESULT -> {
                            val hit = effectiveShot?.isHit == true
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (hit) Color(0xEB3B0D17) else Color(0xEB0E241F),
                                border = BorderStroke(1.7.dp, if (hit) ArcaneCrimson else Color(0xFF56E3B8)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (hit) "¡IMPACTO!" else "CLICK… VACÍA",
                                        color = if (hit) Color(0xFFFFB0BD) else Color(0xFF9BF7D3),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = if (hit) {
                                            "${activeShooter?.name ?: "Jugador"} roba $shotPenalty cartas."
                                        } else {
                                            "El aura pasa al siguiente participante."
                                        },
                                        color = ParchmentText,
                                        fontSize = 12.5.sp,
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
                                color = Color(0xEB2A0E15),
                                border = BorderStroke(1.6.dp, AntiqueGoldBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "RESULTADO FINAL",
                                        color = AntiqueGoldBright,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.2.sp
                                    )
                                    Text(
                                        text = proc.revealSummary.ifBlank { "$affectedName recibió la carga y roba $shotPenalty cartas." },
                                        color = ParchmentText,
                                        fontSize = 14.5.sp,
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
