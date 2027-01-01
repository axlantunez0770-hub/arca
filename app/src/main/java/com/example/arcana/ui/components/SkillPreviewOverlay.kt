package com.example.arcana.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.arcana.engine.PreviewPlaybackState
import com.example.arcana.engine.PreviewSfxHint
import com.example.arcana.engine.SkillPreviewEngine
import com.example.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Demostración interactiva y completamente aislada de una habilidad.
 * - Reutiliza la mesa real [ArcanaTableView], las animaciones reales ([SkillPresentationOverlay],
 *   [MezclaImperfectaOverlay], [TableRevolver3D]) y los sonidos reales ([ArcanaSkillAudio]).
 * - Respeta [GameSettings.paceMode] y [GameSettings.animationSpeedFactor].
 * - NO modifica partidas guardadas, manos reales, mazo real, estadísticas ni conexiones online.
 */
@Composable
fun SkillPreviewOverlay(
    skill: SkillSlot,
    gameSettings: GameSettings,
    overrides: Map<Int, SkillOverride> = emptyMap(),
    skillAudio: ArcanaSkillAudio? = null,
    onDismiss: () -> Unit
) {
    val scenario = remember(skill.slotNumber, gameSettings.paceMode, gameSettings.animationSpeedMultiplier, overrides) {
        SkillPreviewEngine.buildScenario(
            skill = skill,
            paceMode = gameSettings.paceMode,
            animationSpeedFactor = gameSettings.animationSpeedMultiplier,
            overrides = overrides
        )
    }

    var currentStepIndex by remember(scenario) { mutableIntStateOf(0) }
    var playbackState by remember(scenario) {
        mutableStateOf(
            if (scenario.isPending) PreviewPlaybackState.PENDING_SKILL else PreviewPlaybackState.PLAYING
        )
    }
    var runNonce by remember(scenario) { mutableIntStateOf(0) }

    val theme = skillVisualTheme(skill.skillId)

    // Avance automático respetando pausa y velocidad configurada en ARCANA.
    LaunchedEffect(scenario, currentStepIndex, playbackState, runNonce) {
        if (scenario.isPending || playbackState != PreviewPlaybackState.PLAYING) return@LaunchedEffect
        val step = scenario.steps.getOrNull(currentStepIndex) ?: return@LaunchedEffect
        playPreviewSfx(skillAudio, skill.skillId, step.sfxHint, currentStepIndex, runNonce)
        delay(step.durationMs)
        if (currentStepIndex < scenario.steps.lastIndex) {
            currentStepIndex += 1
        } else {
            playbackState = PreviewPlaybackState.COMPLETED
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler { onDismiss() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianNight)
        ) {
            if (scenario.isPending) {
                PendingSkillPreviewContent(
                    skill = skill,
                    guide = scenario.guide,
                    onExit = onDismiss
                )
            } else {
                val step = scenario.steps[currentStepIndex.coerceIn(0, scenario.steps.lastIndex)]
                val progressFraction by animateFloatAsState(
                    targetValue = (currentStepIndex + 1f) / scenario.steps.size.toFloat(),
                    animationSpec = tween(260),
                    label = "preview_progress"
                )

                // 1) Mesa real de ARCANA en modo totalmente aislado y de solo lectura
                val centerOwnsTitle = step.presentation != null || step.eventTitle != null
                ArcanaTableView(
                    title = if (centerOwnsTitle) "SIMULACIÓN DE HABILIDAD" else "DEMO · ${skill.name.uppercase()}",
                    subtitle = "Vista aislada · ${gameSettings.paceMode.label}",
                    game = step.gameState,
                    viewerPlayer = step.gameState.players.firstOrNull(),
                    isViewerTurn = step.phase == com.example.arcana.engine.PreviewPhase.ACTIVE_TURN,
                    anchorPlayerId = step.gameState.players.firstOrNull()?.id,
                    bannerOverride = "${step.phase.stepNumber}/10 · ${step.title}",
                    bannerAccent = theme.primary,
                    onBack = onDismiss,
                    onPlayCards = {},
                    onDrawCard = {},
                    onPassTurn = {},
                    onInspectSpecial = {},
                    activeColorSearch = step.activeColorSearch,
                    activeSkillPresentation = step.presentation,
                    activeInstantNotification = if (step.presentation != null) null else step.instantNotification,
                    activeMezclaAnim = step.activeMezclaAnim,
                    skillAudio = if (playbackState == PreviewPlaybackState.PLAYING) skillAudio else null,
                    isInteractionLocked = true,
                    animationsEnabled = gameSettings.animationsEnabled,
                    reducedMotion = gameSettings.reducedMotion,
                    isPaused = playbackState == PreviewPlaybackState.PAUSED,
                    eventTitle = if (step.presentation != null) null else step.eventTitle,
                    modifier = Modifier.fillMaxSize()
                )

                // 2) Escenario real del tambor de Ruleta Rusa (solo durante las fases 4–7 de Ruleta Rusa)
                if (skill.skillId == SkillId.RULETA_RUSA && step.rouletteVisualChamber != null) {
                    val spinAngle by animateFloatAsState(
                        targetValue = when (step.phase.stepNumber) {
                            4 -> 45f
                            5 -> 405f
                            6 -> 450f
                            else -> 495f
                        },
                        animationSpec = tween(durationMillis = if (gameSettings.reducedMotion) 180 else 950),
                        label = "preview_roulette_spin"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xAA07050A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            TableRevolver3D(
                                cylinderSpinDeg = spinAngle,
                                drumOpenFraction = if (step.phase.stepNumber == 4) 0.9f else 0f,
                                chargeInsertProgress = if (step.phase.stepNumber == 4) 0.55f else 0f,
                                spinArcAlpha = if (step.phase.stepNumber == 5) 0.8f else 0f,
                                hammerPull = if (step.phase.stepNumber == 6) 1f else 0f,
                                muzzleFlashAlpha = if (step.rouletteBulletRevealed) 0.9f else 0f,
                                smokeProgress = if (step.rouletteBulletRevealed) 0.45f else 0f,
                                liftAmount = if (step.phase.stepNumber >= 5) 0.4f else 0f,
                                highQuality = !gameSettings.reducedMotion,
                                modifier = Modifier
                                    .width(268.dp)
                                    .height(148.dp)
                            )
                            Surface(
                                color = ObsidianElevated.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (step.rouletteBulletRevealed) ArcaneCrimson else AntiqueGold.copy(alpha = 0.7f)
                                )
                            ) {
                                Text(
                                    text = when (step.phase.stepNumber) {
                                        4 -> "Tambor abierto: 5 vacías y 1 carga oculta"
                                        5 -> "Cerrando y girando el tambor…"
                                        6 -> "Amartillando… silencio en la mesa"
                                        else -> "Vacío = sigue · Impacto = roba 8 cartas"
                                    },
                                    color = if (step.rouletteBulletRevealed) ArcaneCrimson else AntiqueGoldBright,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // 3) Panel informativo real/explicativo sincronizado con el paso actual
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 60.dp, start = 14.dp, end = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = ObsidianElevated.copy(alpha = 0.93f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("skill_preview_step_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = theme.primary.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, theme.primary.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "${step.phase.stepNumber}/10",
                                        color = AntiqueGoldBright,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = step.title,
                                    color = AntiqueGoldBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = ArcaneShield.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "AISLADA",
                                        color = ArcaneShield,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = step.caption,
                                color = ParchmentText,
                                fontSize = 12.sp,
                                lineHeight = 16.5.sp
                            )
                            AnimatedVisibility(
                                visible = step.showSpecialPanel && step.panelLines.isNotEmpty(),
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianNight.copy(alpha = 0.78f))
                                        .border(1.dp, ObsidianCardBorder, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    step.panelLines.forEach { line ->
                                        Text(
                                            text = line,
                                            color = ParchmentText.copy(alpha = 0.92f),
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }
                            step.resultBadge?.let { badge ->
                                Surface(
                                    color = AntiqueGold.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, AntiqueGoldBright.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = badge,
                                        color = AntiqueGoldBright,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4) Barra inferior de control de reproducción (todos >= 48.dp)
                Surface(
                    color = ObsidianElevated.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = theme.primary,
                            trackColor = ObsidianCardBorder
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (currentStepIndex > 0) {
                                        currentStepIndex -= 1
                                        if (playbackState == PreviewPlaybackState.COMPLETED) {
                                            playbackState = PreviewPlaybackState.PAUSED
                                        }
                                    }
                                },
                                enabled = currentStepIndex > 0,
                                modifier = Modifier.testTag("skill_preview_prev")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                    contentDescription = "Paso anterior",
                                    tint = if (currentStepIndex > 0) ParchmentText else MutedAsh
                                )
                            }

                            IconButton(
                                onClick = {
                                    currentStepIndex = 0
                                    playbackState = PreviewPlaybackState.PLAYING
                                    runNonce += 1
                                },
                                modifier = Modifier.testTag("skill_preview_restart")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Reiniciar demostración",
                                    tint = AntiqueGoldBright
                                )
                            }

                            Button(
                                onClick = {
                                    playbackState = when (playbackState) {
                                        PreviewPlaybackState.PLAYING -> PreviewPlaybackState.PAUSED
                                        PreviewPlaybackState.PAUSED -> PreviewPlaybackState.PLAYING
                                        PreviewPlaybackState.COMPLETED -> {
                                            currentStepIndex = 0
                                            runNonce += 1
                                            PreviewPlaybackState.PLAYING
                                        }
                                        PreviewPlaybackState.PENDING_SKILL -> PreviewPlaybackState.PENDING_SKILL
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AntiqueGold,
                                    contentColor = ObsidianNight
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("skill_preview_play_pause")
                            ) {
                                val (icon, label) = when (playbackState) {
                                    PreviewPlaybackState.PLAYING -> Icons.Rounded.Pause to "PAUSAR"
                                    PreviewPlaybackState.PAUSED -> Icons.Rounded.PlayArrow to "REANUDAR"
                                    PreviewPlaybackState.COMPLETED -> Icons.Rounded.Replay to "REPETIR"
                                    PreviewPlaybackState.PENDING_SKILL -> Icons.Rounded.HourglassEmpty to "PENDIENTE"
                                }
                                Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }

                            IconButton(
                                onClick = {
                                    if (currentStepIndex < scenario.steps.lastIndex) {
                                        currentStepIndex += 1
                                    } else {
                                        playbackState = PreviewPlaybackState.COMPLETED
                                    }
                                },
                                enabled = currentStepIndex < scenario.steps.lastIndex,
                                modifier = Modifier.testTag("skill_preview_next")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                    contentDescription = "Siguiente paso",
                                    tint = if (currentStepIndex < scenario.steps.lastIndex) ParchmentText else MutedAsh
                                )
                            }

                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("skill_preview_exit")
                            ) {
                                Text("SALIR", color = ArcaneCrimson, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingSkillPreviewContent(
    skill: SkillSlot,
    guide: SkillPlainGuide,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianNight, ObsidianElevated, ObsidianNight))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.3.dp, MutedAsh.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("skill_preview_pending_card")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(ObsidianElevated)
                        .border(1.dp, MutedAsh.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassEmpty,
                        contentDescription = "Habilidad pendiente",
                        tint = AntiqueGoldBright,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = "#${skill.slotNumber.toString().padStart(2, '0')} · ${skill.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGoldBright,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = MutedAsh.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "PENDIENTE DE IMPLEMENTACIÓN",
                        color = MutedAsh,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = guide.whatItDoes,
                    color = ParchmentText,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = guide.important,
                    color = MutedAsh,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onExit,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("skill_preview_exit")
                ) {
                    Text("VOLVER", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun playPreviewSfx(
    skillAudio: ArcanaSkillAudio?,
    skillId: SkillId?,
    hint: PreviewSfxHint,
    stepIndex: Int,
    runNonce: Int
) {
    if (skillAudio == null || skillId == null) return
    val key = "prev_${skillId.name}_${runNonce}_$stepIndex"
    when (hint) {
        PreviewSfxHint.NONE -> Unit
        PreviewSfxHint.PANEL_OPEN -> Unit
        PreviewSfxHint.ACTIVATE_SKILL -> skillAudio.playSkillPreviewTap(skillId)
        PreviewSfxHint.TARGET_MARK -> Unit
        PreviewSfxHint.CARD_MOVE -> Unit
        PreviewSfxHint.ROULETTE_LOAD -> skillAudio.playRouletteCylinderLoad(stepIndex)
        PreviewSfxHint.ROULETTE_SPIN -> skillAudio.playRouletteChamberSpin(eventKey = key)
        PreviewSfxHint.ROULETTE_SUSPENSE -> skillAudio.playRouletteSuspenseBeat(eventKey = key)
        PreviewSfxHint.ROULETTE_EMPTY -> skillAudio.playRouletteDryRelief(eventKey = key)
        PreviewSfxHint.ROULETTE_SHOT -> skillAudio.playSkillPreviewTap(SkillId.RULETA_RUSA)
        PreviewSfxHint.RESULT_CLOSE -> Unit
    }
}
