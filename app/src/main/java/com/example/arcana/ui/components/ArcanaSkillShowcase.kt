package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.CardColor
import com.example.arcana.data.Player
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillLibrary
import com.example.arcana.data.SkillPresentationState
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sistema general de presentación cinematográfica de habilidades.
 * - No bloquea la interacción con la mesa salvo en la fase interactiva de Ojo de Senu.
 * - Se adapta temáticamente a cada habilidad (instantánea o temporal).
 * - Sincroniza composiciones sonoras propias vía [ArcanaSkillAudio].
 */
@Composable
fun SkillPresentationOverlay(
    presentation: SkillPresentationState,
    players: List<Player> = emptyList(),
    seatCoords: List<Offset> = emptyList(),
    skillAudio: ArcanaSkillAudio? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress = remember(presentation.id) { Animatable(0f) }
    val durationMs = presentation.durationMs.toInt().coerceIn(1200, 4000)
    LaunchedEffect(presentation.id) {
        // Launch synchronized thematic sound choreography in parallel with the visual timeline
        if (skillAudio != null) {
            launch {
                when (presentation.skillId) {
                    SkillId.VINCULO_DE_SANGRE -> {
                        val key = "bb_${presentation.id}"
                        skillAudio.playBloodInvocation(eventKey = "${key}_inv")
                        delay((durationMs * 0.16f).toLong())
                        skillAudio.playBloodLasso(eventKey = "${key}_lasso")
                        delay((durationMs * 0.26f).toLong())
                        skillAudio.playBloodConnection(eventKey = "${key}_conn")
                    }
                    SkillId.BUSQUEDA_COLORIDA -> {
                        val key = "bc_${presentation.id}"
                        val target = presentation.colorParam ?: presentation.variantColor ?: CardColor.AMARILLO
                        skillAudio.playLensAppear(eventKey = "${key}_app")
                        delay((durationMs * 0.16f).toLong())
                        skillAudio.playLensSearchSweep(0, eventKey = "${key}_sw0")
                        val cycle = rememberColorSearchCycle(presentation.id, target)
                        cycle.forEachIndexed { idx, c ->
                            delay((durationMs * 0.09f).toLong())
                            skillAudio.playColorScanTone(c, eventKey = "${key}_sc_$idx")
                        }
                        delay((durationMs * 0.05f).toLong())
                        skillAudio.playGoldenLensTransform(target, eventKey = "${key}_gold")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playColorFoundConfirm(target, eventKey = "${key}_ok")
                    }
                    SkillId.OJO_DE_SENU -> {
                        val key = "senu_${presentation.id}"
                        skillAudio.playEagleAppear(eventKey = "${key}_app")
                        delay((durationMs * 0.16f).toLong())
                        skillAudio.playEagleWingWhoosh(eventKey = "${key}_w0")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playEagleRaptorCall(eventKey = "${key}_call")
                        delay((durationMs * 0.24f).toLong())
                        skillAudio.playEagleLandAndGrab(eventKey = "${key}_grab")
                        delay((durationMs * 0.22f).toLong())
                        skillAudio.playEagleDeliverAndExit(eventKey = "${key}_deliv")
                    }
                    SkillId.DALTONISMO_GLOBAL -> {
                        val key = "dalt_${presentation.id}"
                        skillAudio.playDaltonismoAppear(eventKey = "${key}_app")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playDaltonismoSpin(eventKey = "${key}_spin")
                        delay((durationMs * 0.34f).toLong())
                        skillAudio.playDaltonismoMix(eventKey = "${key}_mix")
                    }
                    SkillId.BAJO_CERO -> {
                        val key = "bcero_${presentation.id}"
                        delay((durationMs * 0.28f).toLong())
                        skillAudio.playBajoCeroCharge(eventKey = "${key}_chg")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playBajoCeroLaunch(eventKey = "${key}_lnch")
                        delay((durationMs * 0.14f).toLong())
                        skillAudio.playBajoCeroFreeze(eventKey = "${key}_ice")
                    }
                    else -> {
                        skillAudio.playGenericSkillPresentation(
                            presentation.skillId,
                            eventKey = "gen_${presentation.id}"
                        )
                    }
                }
            }
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = LinearEasing
            )
        )
    }

    when {
        presentation.skillId == SkillId.VINCULO_DE_SANGRE &&
            presentation.targetRelSeatIndex != null &&
            presentation.targetName != null -> {
            BloodBondCinematicOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.BAJO_CERO &&
            presentation.targetRelSeatIndex != null &&
            presentation.targetName != null -> {
            BajoCeroFreezeOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.OJO_DE_SENU &&
            presentation.targetRelSeatIndex != null &&
            presentation.targetName != null -> {
            OjoDeSenuEagleOverlay(
                presentation = presentation,
                players = players,
                seatCoords = seatCoords,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.BUSQUEDA_COLORIDA -> {
            ColorSearchLupaCinematicOverlay(
                presentation = presentation,
                players = players,
                seatCoords = seatCoords,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.COLOR_PROHIBIDO && presentation.colorParam != null -> {
            ColorProhibidoShowcaseOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.DIVIDE_Y_VENCERAS -> {
            DivideYVencerasShowcaseOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        presentation.skillId == SkillId.DALTONISMO_GLOBAL -> {
            DaltonismoGlobalShowcaseOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
        else -> {
            DedicatedSkillArchetypeOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
                reducedMotion = reducedMotion,
                modifier = modifier
            )
        }
    }
}

private fun rememberColorSearchCycle(seedId: Long, finalColor: CardColor): List<CardColor> {
    val others = CardColor.PLAYABLE_COLORS.filter { it != finalColor }.toMutableList()
    val shift = ((seedId * 7L + 3L) % others.size.toLong()).toInt().let { if (it < 0) -it else it }
    val rotated = List(others.size) { idx -> others[(idx + shift) % others.size] }
    return rotated + finalColor
}

/**
 * Presentación sincronizada de «Búsqueda Colorida»:
 * - Activador y carta en el centro; los colores varían según cada evento.
 * - Se detiene EXACTAMENTE en el color real elegido por el motor (`colorParam`).
 * - Solo el jugador objetivo seleccionado (`targetId`) se ilumina y recibe la carta coincidente.
 *   Los demás asientos permanecen calmos y sin activación.
 */
@Composable
private fun ColorSearchLupaCinematicOverlay(
    presentation: SkillPresentationState,
    players: List<Player>,
    seatCoords: List<Offset>,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val finalColor = presentation.colorParam ?: presentation.variantColor ?: CardColor.AMARILLO
    val finalAccent = cardColorAccent(finalColor)
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val scanOrder = remember(presentation.id, finalColor) {
        rememberColorSearchCycle(presentation.id, finalColor)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.14f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val cx = w * 0.5f
        val cy = h * 0.44f
        val p = progressProvider()
        val isLocked = p >= 0.56f
        val lockT = ((p - 0.56f) / 0.18f).coerceIn(0f, 1f)
        val targetIdx = players.indexOfFirst { it.id == presentation.targetId }
        val targetPos = seatCoords.getOrNull(targetIdx)

        val currentLensColor = when {
            isLocked -> finalColor
            p >= 0.16f -> {
                val idx = (((p - 0.16f) / 0.40f) * scanOrder.size).toInt().coerceIn(0, scanOrder.lastIndex)
                scanOrder[idx]
            }
            else -> scanOrder.first()
        }
        val lensTint = cardColorAccent(currentLensColor)

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isLocked) finalAccent else lensTint).copy(alpha = 0.28f + 0.18f * lockT),
                        Color(0x99100918),
                        Color(0x6606030A)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.62f
                )
            )

            // 4 color orbs orbiting; once locked only the real chosen color intensifies
            val orbRadius = minOf(w, h) * 0.27f
            scanOrder.forEachIndexed { idx, col ->
                val baseAngle = (idx * (PI / 2.0)) + (if (reducedMotion) 0.0 else p * 1.45)
                val ox = cx + orbRadius * cos(baseAngle).toFloat()
                val oy = cy + orbRadius * 0.68f * sin(baseAngle).toFloat()
                val isChosen = col == finalColor
                val cAccent = cardColorAccent(col)
                val orbAlpha = when {
                    isLocked && isChosen -> 0.96f
                    isLocked && !isChosen -> 0.18f
                    col == currentLensColor -> 0.90f
                    else -> 0.46f
                }
                val rBase = if (isLocked && isChosen) 26f + lockT * 14f else 17f
                drawCircle(cAccent.copy(alpha = orbAlpha * 0.35f), radius = rBase * 1.85f, center = Offset(ox, oy))
                drawCircle(cAccent.copy(alpha = orbAlpha), radius = rBase * 0.72f, center = Offset(ox, oy))
                drawCircle(Color.White.copy(alpha = orbAlpha * 0.85f), radius = rBase * 0.28f, center = Offset(ox, oy))
            }

            // ONLY the selected target player seat receives a glowing beam & pulse
            if (isLocked && targetPos != null) {
                val beamT = ((p - 0.56f) / 0.28f).coerceIn(0f, 1f)
                val beamEnd = Offset(
                    cx + (targetPos.x - cx) * beamT,
                    cy + (targetPos.y - cy) * beamT
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(finalAccent.copy(alpha = 0.90f), AntiqueGoldBright.copy(alpha = 0.85f)),
                        start = Offset(cx, cy),
                        end = beamEnd
                    ),
                    start = Offset(cx, cy),
                    end = beamEnd,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                val pulseR = minOf(w, h) * (0.075f + 0.03f * sin(beamT * PI).toFloat())
                drawCircle(
                    color = finalAccent.copy(alpha = 0.34f * beamT),
                    radius = pulseR * 1.4f,
                    center = targetPos
                )
                drawCircle(
                    color = finalAccent.copy(alpha = 0.92f * beamT),
                    radius = pulseR,
                    center = targetPos,
                    style = Stroke(width = 4.5f)
                )
            }

            // Magnifying lens ring framing the central revealed color card
            val ringR = minOf(w, h) * 0.14f * (0.6f + 0.4f * (p / 0.18f).coerceIn(0f, 1f))
            val rimColor = androidx.compose.ui.graphics.lerp(Color(0xFFD6C9FF), AntiqueGoldBright, lockT)
            val hAngle = Math.toRadians(44.0)
            val hStart = Offset(cx + ringR * 0.96f * cos(hAngle).toFloat(), cy + ringR * 0.96f * sin(hAngle).toFloat())
            val hEnd = Offset(cx + ringR * 2.0f * cos(hAngle).toFloat(), cy + ringR * 2.0f * sin(hAngle).toFloat())
            drawLine(Color(0x88000000), hStart + Offset(4f, 6f), hEnd + Offset(4f, 6f), strokeWidth = 22f, cap = StrokeCap.Round)
            drawLine(androidx.compose.ui.graphics.lerp(Color(0xFF5D4635), Color(0xFFD4A441), lockT), hStart, hEnd, strokeWidth = 18f, cap = StrokeCap.Round)
            // Clean translucent tinted magnifying lens glass + specular sheen (NO card inside the lens!)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        lensTint.copy(alpha = 0.30f + 0.14f * lockT),
                        lensTint.copy(alpha = 0.12f)
                    ),
                    center = Offset(cx - ringR * 0.22f, cy - ringR * 0.22f),
                    radius = ringR * 1.15f
                ),
                radius = ringR * 0.94f,
                center = Offset(cx, cy)
            )
            // Crisp specular curved glint inside lens glass
            drawArc(
                color = Color.White.copy(alpha = 0.65f),
                startAngle = 205f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(cx - ringR * 0.72f, cy - ringR * 0.72f),
                size = androidx.compose.ui.geometry.Size(ringR * 1.44f, ringR * 1.44f),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
            drawCircle(lensTint.copy(alpha = 0.26f), radius = ringR * 1.32f, center = Offset(cx, cy))
            drawCircle(Color(0x99000000), radius = ringR + 4f, center = Offset(cx, cy), style = Stroke(width = 14f))
            drawCircle(rimColor, radius = ringR, center = Offset(cx, cy), style = Stroke(width = 10f))
        }

        // Single flying matching-color card launched from the OUTER rim of the magnifying lens (keeps lens center completely clean!)
        if (isLocked && targetPos != null) {
            val flyT = ((p - 0.62f) / 0.28f).coerceIn(0f, 1f)
            val lensR = minOf(w, h) * 0.14f
            val dx = targetPos.x - cx
            val dy = targetPos.y - cy
            val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
            val startX = cx + (dx / dist) * (lensR * 1.18f)
            val startY = cy + (dy / dist) * (lensR * 1.18f)
            val fx = startX + (targetPos.x - startX) * flyT
            val fy = startY + (targetPos.y - startY) * flyT - sin(flyT * PI).toFloat() * 44f
            Surface(
                color = finalAccent,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.8.dp, AntiqueGoldBright),
                modifier = Modifier
                    .size(width = 30.dp, height = 44.dp)
                    .offset { IntOffset((fx - 15.dp.toPx()).roundToInt(), (fy - 22.dp.toPx()).roundToInt()) }
                    .graphicsLayer {
                        rotationZ = -18f + 36f * flyT
                        alpha = if (flyT in 0.02f..0.96f) 1f else 0f
                    }
            ) {}
        }

        // Bottom pill showing activator, real chosen color, and selected player (if any)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TavernMiniAvatar(
                    relSeatIndex = presentation.activatorRelSeatIndex,
                    size = 46.dp,
                    highlighted = true
                )
                Surface(
                    color = Color(0xEE180F1E),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.6.dp, if (isLocked) finalAccent else AntiqueGoldBright)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Text(
                            text = if (isLocked) "BÚSQUEDA · ${finalColor.label.uppercase()}" else "BÚSQUEDA COLORIDA",
                            color = if (isLocked) finalAccent else AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (presentation.targetName != null && isLocked) {
                                "${presentation.activatorName} → ${presentation.targetName}"
                            } else {
                                presentation.activatorName
                            },
                            color = activatorTheme.rim,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Presentación dedicada para «Color Prohibido»:
 * Muestra EXACTAMENTE 4 cartas distintas (Rojo, Azul, Amarillo, Verde).
 * Al bloquearse, solo la carta del color real determinado por el motor (`presentation.colorParam`)
 * se transforma en gris/bloqueada con un sello de prohibición; las otras 3 permanecen vívidas.
 */
@Composable
private fun ColorProhibidoShowcaseOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val forbidden = presentation.colorParam ?: return
    val forbiddenAccent = cardColorAccent(forbidden)
    val colors = CardColor.PLAYABLE_COLORS // Exactly Rojo, Azul, Amarillo, Verde

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.14f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            },
        contentAlignment = Alignment.Center
    ) {
        val p = progressProvider()
        val lockProgress = ((p - 0.30f) / 0.28f).coerceIn(0f, 1f)
        val sparkBurst = ((p - 0.42f) / 0.45f).coerceIn(0f, 1f)

        // Radiant warm arcane stage spotlight (no dreary dark gray wash!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        forbiddenAccent.copy(alpha = 0.26f),
                        AntiqueGold.copy(alpha = 0.14f),
                        Color(0x66120B1C)
                    ),
                    center = center,
                    radius = maxOf(size.width, size.height) * 0.64f
                )
            )
            // Expanding golden shock ring when the chosen color seals
            if (sparkBurst > 0f && !reducedMotion) {
                val ringR = 70f + sparkBurst * minOf(size.width, size.height) * 0.36f
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = (1f - sparkBurst) * 0.72f),
                    radius = ringR,
                    center = center,
                    style = Stroke(width = 4.5f * (1f - sparkBurst) + 1.2f)
                )
                for (i in 0 until 12) {
                    val ang = (i / 12f) * (2f * PI.toFloat())
                    val dist = 50f + sparkBurst * 165f
                    drawCircle(
                        color = if (i % 2 == 0) AntiqueGoldBright.copy(alpha = 1f - sparkBurst) else forbiddenAccent.copy(alpha = 1f - sparkBurst),
                        radius = (5.5f - sparkBurst * 3f).coerceAtLeast(1.8f),
                        center = Offset(center.x + cos(ang) * dist, center.y + sin(ang) * dist)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Surface(
                color = Color(0xF2241530),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, AntiqueGoldBright),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.COLOR_PROHIBIDO, size = 30.dp)
                    Text(
                        text = "COLOR PROHIBIDO · ${forbidden.label.uppercase()}",
                        color = AntiqueGoldBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                colors.forEachIndexed { idx, col ->
                    val isForbidden = col == forbidden
                    val vivid = cardColorAccent(col)
                    val fanRot = (idx - 1.5f) * (if (isForbidden) 0f else 4f) * lockProgress
                    val lift = if (isForbidden && !reducedMotion) -14f * lockProgress else 6f * lockProgress
                    val scale = if (isForbidden) 1.0f + 0.14f * sin(lockProgress * PI).toFloat() else 0.94f
                    val cardAlpha = (p * 4.5f - idx * 0.12f).coerceIn(0f, 1f) * if (isForbidden) (1f - lockProgress * 0.12f) else 1f

                    Surface(
                        color = vivid,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isForbidden) 3.dp else 2.2.dp,
                            color = if (isForbidden) AntiqueGoldBright else Color.White.copy(alpha = 0.92f)
                        ),
                        modifier = Modifier
                            .size(width = 72.dp, height = 104.dp)
                            .graphicsLayer {
                                translationY = lift
                                rotationZ = fanRot
                                scaleX = scale
                                scaleY = scale
                                alpha = cardAlpha
                                shadowElevation = if (isForbidden) 22f else 10f
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            // Subtle radiant shine on allowed cards
                            if (!isForbidden) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                                            center = Offset(size.width * 0.35f, size.height * 0.28f),
                                            radius = size.width * 0.85f
                                        )
                                    )
                                }
                            } else if (lockProgress > 0.15f) {
                                // Luminous diagonal golden-white arcane seal bars over the forbidden color
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val a = ((lockProgress - 0.15f) / 0.55f).coerceIn(0f, 1f)
                                    drawRect(Color(0x55180A1E).copy(alpha = a * 0.55f))
                                    val pad = 12f
                                    drawLine(
                                        color = AntiqueGoldBright.copy(alpha = a),
                                        start = Offset(pad, pad),
                                        end = Offset(size.width - pad, size.height - pad),
                                        strokeWidth = 7f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = AntiqueGoldBright.copy(alpha = a),
                                        start = Offset(size.width - pad, pad),
                                        end = Offset(pad, size.height - pad),
                                        strokeWidth = 7f,
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(
                                        color = Color.White.copy(alpha = a * 0.9f),
                                        radius = 22f,
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        style = Stroke(width = 3.2f)
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = col.label.uppercase(),
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                if (isForbidden && lockProgress > 0.3f) {
                                    Surface(
                                        color = Color(0xE62E0B1A),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, AntiqueGoldBright)
                                    ) {
                                        Text(
                                            text = "SELLADO",
                                            color = AntiqueGoldBright,
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = Color(0xDC1C1126),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, forbiddenAccent.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "${presentation.activatorName} selló el color ${forbidden.label}",
                    color = ParchmentText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Presentación compartida de «Divide y Vencerás» para TODOS los jugadores (En Casa y Online):
 * 4 cartas boca abajo aparecen; la mitad se quiebra en ceniza y brasas descendiendo.
 */
@Composable
private fun DivideYVencerasShowcaseOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.14f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.16f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            },
        contentAlignment = Alignment.Center
    ) {
        val p = progressProvider()
        val burnT = ((p - 0.34f) / 0.56f).coerceIn(0f, 1f)
        Box(modifier = Modifier.fillMaxSize().background(Color(0x94070408)))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = Color(0xEE180F1E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, AntiqueGoldBright)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.DIVIDE_Y_VENCERAS, size = 28.dp)
                    Text(
                        text = "DIVIDE Y VENCERÁS · ${presentation.activatorName}",
                        color = AntiqueGoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until 4) {
                    val turnsToAsh = i % 2 == 1
                    Box {
                        ArcanaCardBack(
                            width = 54.dp,
                            height = 78.dp,
                            modifier = Modifier.graphicsLayer {
                                if (turnsToAsh) {
                                    alpha = (1f - burnT * 0.92f).coerceIn(0f, 1f)
                                    translationY = if (reducedMotion) 0f else burnT * 38f
                                    rotationZ = if (reducedMotion) 0f else burnT * 10f
                                    scaleX = 1f - burnT * 0.2f
                                    scaleY = 1f - burnT * 0.2f
                                } else {
                                    alpha = 1f
                                    translationY = if (reducedMotion) 0f else -burnT * 8f
                                }
                            }
                        )
                        if (turnsToAsh && burnT > 0.05f) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawRect(
                                    color = Color(0xFFFF7A2F).copy(alpha = (1f - burnT) * 0.55f)
                                )
                                for (k in 0 until 6) {
                                    val ex = size.width * ((k * 0.19f + 0.08f) % 1f)
                                    val ey = size.height * (0.2f + burnT * 0.9f) + (k % 3) * 14f
                                    drawCircle(
                                        color = if (k % 2 == 0) Color(0xFFFFA94D) else Color(0xFF9A9290),
                                        radius = 4f * (1f - burnT * 0.5f),
                                        center = Offset(ex, ey)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = presentation.headlineText.ifBlank { "${presentation.activatorName} reduce su mano a la mitad" },
                color = ParchmentText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Presentación cinematográfica dedicada de 3 segundos para «Vínculo de Sangre»:
 * 1. Activador (izquierda) y afectado (derecha) emergen con sus personajes, colores y nombres.
 * 2. El activador realiza un movimiento de invocación y dispara un lazo mágico de sangre.
 * 3. El lazo rodea simbólicamente a ambos personajes y confirma la conexión con energía roja.
 * 4. Muestra exclusivamente: «Ahora [activador] está vinculado por sangre con [afectado]».
 */
@Composable
private fun BloodBondCinematicOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val targetTheme = TavernSeatThemes.forRelativeSeat(presentation.targetRelSeatIndex ?: 1)
    val lassoPath = remember { Path() }
    val wrapPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.15f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        // Subtle atmospheric crimson vignette anchored over the 3D table
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f
            val vignettePulse = 0.72f + 0.28f * sin(p * PI * 6f).toFloat()

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x883D0612).copy(alpha = 0.56f * vignettePulse),
                        Color(0x88140409),
                        Color(0x55080205)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.65f
                )
            )

            // Character anchor coordinates matching the Row layout below
            val leftCenter = Offset(cx - w * 0.24f, cy)
            val rightCenter = Offset(cx + w * 0.24f, cy)
            val handStart = Offset(leftCenter.x + w * 0.06f, leftCenter.y - h * 0.015f)
            val targetHit = Offset(rightCenter.x - w * 0.02f, rightCenter.y)

            // Red illumination bloom behind activator during invocation
            val actGlow = (0.35f + (p / 0.4f).coerceIn(0f, 1f) * 0.55f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ArcaneCrimson.copy(alpha = 0.55f * actGlow), Color.Transparent),
                    center = leftCenter,
                    radius = w * 0.24f
                ),
                radius = w * 0.24f,
                center = leftCenter
            )

            // Red illumination bloom behind target once lasso connects (~0.42+)
            val tgtGlow = ((p - 0.36f) / 0.22f).coerceIn(0f, 1f)
            if (tgtGlow > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ArcaneCrimson.copy(alpha = 0.65f * tgtGlow), Color.Transparent),
                        center = rightCenter,
                        radius = w * 0.25f
                    ),
                    radius = w * 0.25f,
                    center = rightCenter
                )
            }

            // Phase 1-2: Invocation magic ring at activator's hand
            if (p in 0.06f..0.48f) {
                val invokeT = ((p - 0.06f) / 0.22f).coerceIn(0f, 1f)
                val ringR = (18f + invokeT * 42f)
                drawCircle(
                    color = Color(0xFFFF4D6D).copy(alpha = (1f - invokeT * 0.5f) * 0.9f),
                    radius = ringR,
                    center = handStart,
                    style = Stroke(width = 4f)
                )
                drawCircle(
                    color = Color(0xFFFFB0BD).copy(alpha = (1f - invokeT * 0.6f) * 0.85f),
                    radius = ringR * 0.55f,
                    center = handStart
                )
            }

            // Phase 2: Entwined crimson DNA double-helix / branching blood veins launching activator -> target
            val travelT = ((p - 0.16f) / 0.28f).coerceIn(0f, 1f)
            if (travelT > 0f) {
                val ctrl = Offset(cx, cy - h * 0.08f)
                lassoPath.reset()
                wrapPath.reset()
                val steps = 32
                val maxStep = (steps * travelT).toInt().coerceAtLeast(1)
                val helixPhase = if (reducedMotion) 0f else p * 14f
                for (i in 0..maxStep) {
                    val u = i.toFloat() / steps
                    val inv = 1f - u
                    val bx = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                    val by = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                    val env = sin(u * PI).toFloat()
                    val wave = sin(u * PI * 4.5f - helixPhase).toFloat() * 19f * env
                    if (i == 0) {
                        lassoPath.moveTo(bx, by + wave)
                        wrapPath.moveTo(bx, by - wave)
                    } else {
                        lassoPath.lineTo(bx, by + wave)
                        wrapPath.lineTo(bx, by - wave)
                    }
                }
                // Cross base-pair vein rungs linking both crimson DNA strands
                val rungCount = 12
                for (k in 1..rungCount) {
                    val u = k.toFloat() / (rungCount + 1)
                    if (u > travelT) break
                    val inv = 1f - u
                    val bx = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                    val by = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                    val env = sin(u * PI).toFloat()
                    val wave = sin(u * PI * 4.5f - helixPhase).toFloat() * 19f * env
                    drawLine(
                        color = Color(0xFFFFB0BD).copy(alpha = 0.72f),
                        start = Offset(bx, by - wave),
                        end = Offset(bx, by + wave),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round
                    )
                }
                // Soft glow + dark organic sheath + bright dual crimson strands
                drawPath(lassoPath, ArcaneCrimson.copy(alpha = 0.36f), style = Stroke(width = 18f, cap = StrokeCap.Round))
                drawPath(wrapPath, ArcaneCrimson.copy(alpha = 0.32f), style = Stroke(width = 18f, cap = StrokeCap.Round))
                drawPath(lassoPath, Color(0xFF7D0A22), style = Stroke(width = 8.5f, cap = StrokeCap.Round))
                drawPath(wrapPath, Color(0xFF7D0A22), style = Stroke(width = 8.5f, cap = StrokeCap.Round))
                drawPath(lassoPath, Color(0xFFFF4D6D), style = Stroke(width = 3.8f, cap = StrokeCap.Round))
                drawPath(wrapPath, Color(0xFFFF8AA0), style = Stroke(width = 3.6f, cap = StrokeCap.Round))

                // Tip orb while flying
                if (travelT < 0.98f) {
                    val u = travelT
                    val inv = 1f - u
                    val tipX = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                    val tipY = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                    drawCircle(Color(0xFFFFB0BD), radius = 12f, center = Offset(tipX, tipY))
                    drawCircle(ArcaneCrimson, radius = 22f, center = Offset(tipX, tipY), style = Stroke(3.5f))
                }

                // Organic pulse nodes traveling along the helix activator -> target
                if (travelT >= 0.95f && !reducedMotion) {
                    for (b in 0..3) {
                        val u = ((p * 2.0f + b * 0.25f) % 1f).coerceIn(0f, 1f)
                        val inv = 1f - u
                        val bx = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                        val by = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                        val env = sin(u * PI).toFloat()
                        val wave = sin(u * PI * 4.5f - helixPhase).toFloat() * 19f * env
                        val sign = if (b % 2 == 0) 1f else -1f
                        drawCircle(Color(0xFFFFD6DF).copy(alpha = 0.95f), radius = 5.5f, center = Offset(bx, by + wave * sign))
                    }
                }
            }

            // Phase 3: Lasso symbolically wraps around BOTH characters!
            val wrapT = ((p - 0.42f) / 0.26f).coerceIn(0f, 1f)
            if (wrapT > 0f) {
                val sweep = 360f * wrapT
                val ringW = w * 0.28f
                val ringH = h * 0.20f
                listOf(leftCenter, rightCenter).forEachIndexed { idx, centerPt ->
                    val startDeg = if (idx == 0) 0f else 180f
                    drawArc(
                        color = ArcaneCrimson.copy(alpha = 0.40f * wrapT),
                        startAngle = startDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(centerPt.x - ringW * 0.5f, centerPt.y - ringH * 0.5f),
                        size = Size(ringW, ringH),
                        style = Stroke(width = 16f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFFF4D6D).copy(alpha = 0.95f * wrapT),
                        startAngle = startDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(centerPt.x - ringW * 0.5f, centerPt.y - ringH * 0.5f),
                        size = Size(ringW, ringH),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }

                // Figure-eight infinity loop subtly embracing both characters
                if (wrapT > 0.5f) {
                    val infAlpha = ((wrapT - 0.5f) / 0.5f).coerceIn(0f, 1f) * 0.48f
                    wrapPath.reset()
                    val halfSpan = w * 0.24f
                    val ampY = h * 0.13f
                    val segs = 40
                    for (s in 0..segs) {
                        val a = s * (2.0 * PI / segs)
                        val px = cx + (halfSpan * 1.18f) * cos(a).toFloat()
                        val py = cy + ampY * sin(2.0 * a).toFloat()
                        if (s == 0) wrapPath.moveTo(px, py) else wrapPath.lineTo(px, py)
                    }
                    wrapPath.close()
                    drawPath(wrapPath, Color(0xFFFF385C).copy(alpha = infAlpha), style = Stroke(3.5f))
                }
            }

            // Phase 4: Central confirmation shockwave confirming the bond
            val confirmT = ((p - 0.62f) / 0.28f).coerceIn(0f, 1f)
            if (confirmT > 0f) {
                val waveR = 16f + confirmT * (minOf(w, h) * 0.40f)
                val waveAlpha = (1f - confirmT) * 0.88f
                drawCircle(
                    color = Color(0xFFFF5C77).copy(alpha = waveAlpha),
                    radius = waveR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 6f * (1f - confirmT) + 1.5f)
                )
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = waveAlpha * 0.72f),
                    radius = waveR * 0.72f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3f)
                )
            }
        }

        // Foreground Characters: Activator (left-center) and Target (right-center)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .offset(y = (-18).dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Activator character with invocation surge motion
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val enter = (p / 0.16f).coerceIn(0f, 1f)
                        val invokeLift = if (p in 0.08f..0.44f && !reducedMotion) {
                            sin(((p - 0.08f) / 0.36f) * PI).toFloat() * -18f
                        } else 0f
                        val invokeScale = 1f + if (p in 0.08f..0.44f && !reducedMotion) {
                            sin(((p - 0.08f) / 0.36f) * PI).toFloat() * 0.12f
                        } else 0f
                        translationX = (1f - enter) * -60f
                        translationY = invokeLift
                        scaleX = invokeScale
                        scaleY = invokeScale
                    }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC240710))
                            .border(2.5.dp, Color(0xFFFF4D6D), RoundedCornerShape(22.dp))
                    ) {
                        TavernMiniAvatar(
                            relSeatIndex = presentation.activatorRelSeatIndex,
                            size = 104.dp,
                            highlighted = true
                        )
                    }
                    Surface(
                        color = Color(0xEE1A0810),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.4.dp, activatorTheme.glow)
                    ) {
                        Text(
                            text = presentation.activatorName,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Sculpted 3D interlocking crimson rings emblem at the central pact nexus
                Box(
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val nexusT = ((p - 0.34f) / 0.22f).coerceIn(0f, 1f)
                        alpha = nexusT
                        val sc = 0.65f + nexusT * 0.35f + if (p in 0.56f..0.82f && !reducedMotion) {
                            sin(((p - 0.56f) / 0.26f) * PI).toFloat() * 0.14f
                        } else 0f
                        scaleX = sc
                        scaleY = sc
                    },
                    contentAlignment = Alignment.Center
                ) {
                    ArcanaSkillEmblem(
                        skillId = SkillId.VINCULO_DE_SANGRE,
                        size = 58.dp
                    )
                }

                // Target character receiving red flash & glow once hit by the blood lasso
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val enter = (p / 0.16f).coerceIn(0f, 1f)
                        val hitPulse = if (p in 0.40f..0.72f && !reducedMotion) {
                            sin(((p - 0.40f) / 0.32f) * PI).toFloat()
                        } else 0f
                        translationX = (1f - enter) * 60f + hitPulse * 6f * sin(p * 48f).toFloat()
                        val sc = 1f + hitPulse * 0.10f
                        scaleX = sc
                        scaleY = sc
                    }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC240710))
                            .border(2.5.dp, Color(0xFFFF4D6D), RoundedCornerShape(22.dp))
                    ) {
                        TavernMiniAvatar(
                            relSeatIndex = presentation.targetRelSeatIndex ?: 1,
                            size = 104.dp,
                            highlighted = true
                        )
                    }
                    Surface(
                        color = Color(0xEE1A0810),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.4.dp, targetTheme.glow)
                    ) {
                        Text(
                            text = presentation.targetName.orEmpty(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // EXACT requested text only — zero descriptions, zero paragraphs
            Surface(
                color = Color(0xF01C070E),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, Color(0xFFFF4D6D)),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = presentation.headlineText,
                    color = ParchmentText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }
}

/**
 * Presentación cinematográfica dedicada de «Bajo Cero» (secuencia obligatoria de 12 pasos):
 * 1) Enfoque al activador (0.00–0.10)
 * 2) Enfoque al objetivo (0.10–0.18)
 * 3) Encuadre central dual (0.18–0.28)
 * 4) Carga de esfera de hielo giratoria + partículas y cristales orbitando (0.28–0.46)
 * 5) Lanzamiento de bola de hielo real con estela glacial (0.46–0.60)
 * 6) Impacto directo, destello, onda de choque y retroceso (0.60–0.68)
 * 7) Expansión de escarcha y cristales dentados sobre el objetivo (0.68–0.84)
 * 8) Sello visible «CONGELADO · 4 TURNOS PROPIOS» (0.84–0.94)
 * 9) Regreso suave a la mesa (0.94–1.00)
 */
@Composable
private fun BajoCeroFreezeOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val shardPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.06f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.08f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f

            val activatorCenter = Offset(cx - w * 0.25f, cy)
            val targetCenter = Offset(cx + w * 0.25f, cy)
            val handOrigin = Offset(activatorCenter.x + w * 0.09f, activatorCenter.y - h * 0.01f)
            val impactPoint = Offset(targetCenter.x - w * 0.03f, targetCenter.y)

            // Glacial atmospheric vignette shifting focus from activator -> target -> dual stage
            val spotX = when {
                p < 0.10f -> activatorCenter.x
                p < 0.18f -> activatorCenter.x + (targetCenter.x - activatorCenter.x) * ((p - 0.10f) / 0.08f)
                p < 0.28f -> targetCenter.x + (cx - targetCenter.x) * ((p - 0.18f) / 0.10f)
                p in 0.46f..0.60f -> handOrigin.x + (impactPoint.x - handOrigin.x) * ((p - 0.46f) / 0.14f)
                else -> cx
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x88154C73), Color(0x90071828), Color(0x66030912)),
                    center = Offset(spotX, cy),
                    radius = maxOf(w, h) * 0.65f
                )
            )

            // Spotlight ring under focused player during opening steps
            if (p < 0.22f) {
                val focusPt = if (p < 0.10f) activatorCenter else targetCenter
                val focusCol = if (p < 0.10f) Color(0xFF7BE8FF) else Color(0xFFFFD166)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(focusCol.copy(alpha = 0.46f), Color.Transparent),
                        center = focusPt,
                        radius = w * 0.22f
                    ),
                    radius = w * 0.22f,
                    center = focusPt
                )
            }

            // Step 4 (0.28..0.46): Charging swirling ice sphere at activator's hand + orbiting crystals
            if (p in 0.26f..0.47f) {
                val chargeT = ((p - 0.26f) / 0.20f).coerceIn(0f, 1f)
                val sphereR = (8f + chargeT * 24f)
                // Glow aura
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.85f * chargeT), Color(0xFF69D4FF).copy(alpha = 0.55f * chargeT), Color.Transparent),
                        center = handOrigin,
                        radius = sphereR * 2.6f
                    ),
                    radius = sphereR * 2.6f,
                    center = handOrigin
                )
                // Core ice sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFF6FDFF), Color(0xFF8BE8FF), Color(0xFF1D88C4)),
                        center = Offset(handOrigin.x - sphereR * 0.25f, handOrigin.y - sphereR * 0.25f),
                        radius = sphereR
                    ),
                    radius = sphereR,
                    center = handOrigin
                )
                drawCircle(Color.White.copy(alpha = 0.90f), radius = sphereR, center = handOrigin, style = Stroke(2.2f))
                // Swirling frost particles & mini crystal shards pulled inward
                val orbitCount = if (reducedMotion) 4 else 10
                for (i in 0 until orbitCount) {
                    val ang = (i * (360.0 / orbitCount) + p * 720.0) * (PI / 180.0)
                    val dist = sphereR * (1.25f + (1f - chargeT) * 1.9f + (i % 3) * 0.25f)
                    val px = handOrigin.x + cos(ang).toFloat() * dist
                    val py = handOrigin.y + sin(ang).toFloat() * dist
                    drawCircle(Color(0xFFD8F7FF).copy(alpha = 0.85f * chargeT), radius = 3.2f + (i % 2) * 1.8f, center = Offset(px, py))
                }
            }

            // Step 5 (0.46..0.60): Actual multi-layered ICE BALL projectile with sparkling icy wake
            if (p in 0.46f..0.62f) {
                val flyT = ((p - 0.46f) / 0.14f).coerceIn(0f, 1f)
                val arcLift = if (reducedMotion) 0f else -sin(flyT * PI).toFloat() * 34f
                val ballX = handOrigin.x + (impactPoint.x - handOrigin.x) * flyT
                val ballY = handOrigin.y + (impactPoint.y - handOrigin.y) * flyT + arcLift
                val ballCenter = Offset(ballX, ballY)
                val ballR = 26f + 6f * flyT

                // Sparkling icy wake tail behind the projectile
                val trailCount = if (reducedMotion) 5 else 14
                for (tIdx in 1..trailCount) {
                    val backT = (flyT - tIdx * 0.032f).coerceAtLeast(0f)
                    val tx = handOrigin.x + (impactPoint.x - handOrigin.x) * backT
                    val ty = handOrigin.y + (impactPoint.y - handOrigin.y) * backT + (if (reducedMotion) 0f else -sin(backT * PI).toFloat() * 34f)
                    val jitter = if (reducedMotion) 0f else sin(tIdx * 2.1f + p * 40f).toFloat() * 11f
                    val fade = (1f - tIdx.toFloat() / trailCount).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color(0xFF9BE8FF).copy(alpha = 0.65f * fade),
                        radius = (ballR * 0.55f * fade).coerceAtLeast(2.5f),
                        center = Offset(tx, ty + jitter)
                    )
                    if (tIdx % 2 == 0) {
                        drawCircle(Color.White.copy(alpha = 0.85f * fade), radius = 3.2f, center = Offset(tx - jitter * 0.5f, ty - jitter * 0.7f))
                    }
                }

                // Bright outer halo + layered icy sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xAAF2FCFF), Color(0x6645BDF2), Color.Transparent),
                        center = ballCenter,
                        radius = ballR * 2.2f
                    ),
                    radius = ballR * 2.2f,
                    center = ballCenter
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFF9CEBFF), Color(0xFF1A84C2)),
                        center = Offset(ballX - ballR * 0.28f, ballY - ballR * 0.28f),
                        radius = ballR
                    ),
                    radius = ballR,
                    center = ballCenter
                )
                // Spinning frost facets inside the ice ball
                repeat(4) { f ->
                    val a = (f * 90.0 + p * 900.0) * (PI / 180.0)
                    val fx = ballX + cos(a).toFloat() * ballR * 0.58f
                    val fy = ballY + sin(a).toFloat() * ballR * 0.58f
                    drawLine(Color.White.copy(alpha = 0.82f), ballCenter, Offset(fx, fy), strokeWidth = 2.6f, cap = StrokeCap.Round)
                }
            }

            // Step 6 (0.60..0.72): Direct impact flash + shockwave ring
            if (p in 0.60f..0.74f) {
                val hitT = ((p - 0.60f) / 0.14f).coerceIn(0f, 1f)
                drawCircle(
                    color = Color.White.copy(alpha = (1f - hitT) * 0.85f),
                    radius = 28f + hitT * 110f,
                    center = impactPoint
                )
                drawCircle(
                    color = Color(0xFF8BE8FF).copy(alpha = (1f - hitT) * 0.92f),
                    radius = 34f + hitT * 140f,
                    center = impactPoint,
                    style = Stroke(width = (10f * (1f - hitT)).coerceAtLeast(1.8f))
                )
            }

            // Step 7 (0.62..0.98): Expanding frost crystals encasing target portrait
            val freezeT = ((p - 0.62f) / 0.20f).coerceIn(0f, 1f)
            if (freezeT > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFBDF2FF).copy(alpha = 0.62f * freezeT), Color(0xFF288CC7).copy(alpha = 0.30f * freezeT), Color.Transparent),
                        center = targetCenter,
                        radius = w * 0.28f
                    ),
                    radius = w * 0.28f,
                    center = targetCenter
                )
                val shardCount = 10
                for (s in 0 until shardCount) {
                    val ang = (s * (360f / shardCount) + 12f) * (PI / 180.0)
                    val len = (38f + (s % 3) * 16f) * freezeT
                    val r0 = 30f + 16f * freezeT
                    val pBaseA = Offset(targetCenter.x + cos(ang - 0.14).toFloat() * r0, targetCenter.y + sin(ang - 0.14).toFloat() * r0)
                    val pTip = Offset(targetCenter.x + cos(ang).toFloat() * (r0 + len), targetCenter.y + sin(ang).toFloat() * (r0 + len))
                    val pBaseB = Offset(targetCenter.x + cos(ang + 0.14).toFloat() * r0, targetCenter.y + sin(ang + 0.14).toFloat() * r0)
                    shardPath.reset()
                    shardPath.moveTo(pBaseA.x, pBaseA.y)
                    shardPath.lineTo(pTip.x, pTip.y)
                    shardPath.lineTo(pBaseB.x, pBaseB.y)
                    shardPath.close()
                    drawPath(shardPath, Color(0xFFDFF9FF).copy(alpha = 0.88f * freezeT))
                    drawPath(shardPath, Color(0xFF3FB8EE).copy(alpha = 0.92f * freezeT), style = Stroke(1.8f))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .offset(y = (-18).dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Activator spotlight & scale emphasis (step 1)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val actScale = when {
                            p < 0.10f -> 1.12f
                            p < 0.18f -> 0.86f
                            p in 0.28f..0.46f -> 1.05f
                            else -> 0.98f
                        }
                        scaleX = actScale
                        scaleY = actScale
                        alpha = if (p in 0.10f..0.18f) 0.55f else 1f
                    }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC0D2336))
                            .border(2.5.dp, Color(0xFF69D4FF), RoundedCornerShape(22.dp))
                    ) {
                        TavernMiniAvatar(
                            relSeatIndex = presentation.activatorRelSeatIndex,
                            size = 104.dp,
                            highlighted = true
                        )
                    }
                    Surface(
                        color = Color(0xEE0B1E2E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.4.dp, activatorTheme.glow)
                    ) {
                        Text(
                            text = presentation.activatorName,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Central frost emblem fades cleanly out during ice ball flight so the projectile is the star!
                Box(
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        alpha = if (p in 0.26f..0.64f) 0.15f else 0.95f
                        val sc = 0.78f + ((p - 0.18f) / 0.15f).coerceIn(0f, 1f) * 0.22f
                        scaleX = sc
                        scaleY = sc
                    },
                    contentAlignment = Alignment.Center
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.BAJO_CERO, size = 56.dp)
                }

                // Target spotlight (step 2), recoil on impact (step 6), and thick frozen encasement (step 7+)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val tgtScale = when {
                            p < 0.10f -> 0.86f
                            p < 0.18f -> 1.12f
                            p in 0.60f..0.68f -> 0.94f
                            else -> 1f
                        }
                        scaleX = tgtScale
                        scaleY = tgtScale
                        alpha = if (p < 0.10f) 0.55f else 1f
                        val recoil = if (p in 0.60f..0.72f && !reducedMotion) sin(((p - 0.60f) / 0.12f) * PI).toFloat() else 0f
                        translationX = recoil * (9f + 4f * sin(p * 64f).toFloat())
                    }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC123854))
                            .border(2.8.dp, Color(0xFFBDF2FF), RoundedCornerShape(22.dp))
                    ) {
                        TavernMiniAvatar(
                            relSeatIndex = presentation.targetRelSeatIndex ?: 1,
                            size = 104.dp,
                            highlighted = true
                        )
                        // Translucent layered frost glaze & cracks over target portrait after direct hit
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val iceA = ((progressProvider() - 0.60f) / 0.18f).coerceIn(0f, 1f)
                            if (iceA > 0f) {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color(0x88E4FAFF).copy(alpha = 0.56f * iceA),
                                            Color(0x6638BDF8).copy(alpha = 0.36f * iceA),
                                            Color(0x88BDF2FF).copy(alpha = 0.54f * iceA)
                                        )
                                    )
                                )
                                drawLine(Color.White.copy(alpha = 0.88f * iceA), Offset(size.width * 0.14f, 0f), Offset(size.width * 0.44f, size.height * 0.48f), 2.5f)
                                drawLine(Color.White.copy(alpha = 0.88f * iceA), Offset(size.width * 0.44f, size.height * 0.48f), Offset(size.width * 0.18f, size.height * 0.86f), 2.0f)
                                drawLine(Color.White.copy(alpha = 0.88f * iceA), Offset(size.width * 0.86f, size.height), Offset(size.width * 0.56f, size.height * 0.56f), 2.5f)
                                drawLine(Color.White.copy(alpha = 0.85f * iceA), Offset(size.width * 0.56f, size.height * 0.56f), Offset(size.width * 0.88f, size.height * 0.24f), 1.8f)
                            }
                        }
                    }
                    Surface(
                        color = Color(0xEE103048),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFBDF2FF))
                    ) {
                        Text(
                            text = presentation.targetName.orEmpty(),
                            color = Color(0xFFEAFBFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Step 8: Crisp status badge once impact seals target in ice
            val pNow = progressProvider()
            val frozenBadgeAlpha = ((pNow - 0.64f) / 0.14f).coerceIn(0f, 1f)
            Surface(
                color = if (frozenBadgeAlpha > 0.2f) Color(0xF20D314A) else Color(0xF00C2336),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, if (frozenBadgeAlpha > 0.2f) Color(0xFFD2F7FF) else Color(0xFF9BE8FF)),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 12.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = when {
                            pNow < 0.28f -> "BAJO CERO · ${presentation.activatorName} → ${presentation.targetName.orEmpty()}"
                            pNow < 0.46f -> "Cargando esfera glacial…"
                            pNow < 0.60f -> "¡Lanzamiento directo!"
                            else -> "CONGELADO · 4 TURNOS PROPIOS"
                        },
                        color = Color(0xFFE8FAFF),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    if (pNow >= 0.60f) {
                        Text(
                            text = "${presentation.targetName.orEmpty()} pierde sus próximos 4 turnos propios",
                            color = Color(0xFFA8ECFF),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Base cinematográfica uniforme de 3 segundos para todas las demás habilidades
 * (instantáneas o temporales). Reutiliza los temas, animaciones y avatares del proyecto.
 */
@Composable
private fun GenericSkillCinematicOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val theme = skillVisualTheme(presentation.skillId)
    val accent = presentation.colorParam?.let { cardColorAccent(it) } ?: theme.primary
    val skillMeta = remember(presentation.skillId) { SkillLibrary.byId(presentation.skillId) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.14f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.16f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            },
        contentAlignment = Alignment.Center
    ) {
        // Atmospheric tinted vignette over live 3D table
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.secondary.copy(alpha = 0.60f),
                        Color(0x660B0610),
                        Color(0x33050208)
                    ),
                    center = center,
                    radius = maxOf(size.width, size.height) * 0.60f
                )
            )
            drawCircle(
                color = accent.copy(alpha = (1f - p) * 0.72f),
                radius = 48f + p * (size.minDimension * 0.45f),
                center = center,
                style = Stroke(width = 4.5f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(theme.secondary.copy(alpha = 0.65f))
                        .border(2.2.dp, accent, CircleShape)
                )
                SkillThematicAnimation(presentation.skillId, modifier = Modifier.fillMaxSize())
                ArcanaSkillEmblem(
                    skillId = presentation.skillId,
                    size = 64.dp
                )
            }

            // Involved characters (activator and optional target)
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TavernMiniAvatar(
                        relSeatIndex = presentation.activatorRelSeatIndex,
                        size = 70.dp,
                        highlighted = true
                    )
                    Text(
                        text = presentation.activatorName,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (presentation.targetRelSeatIndex != null && presentation.targetName != null) {
                    Text(
                        text = "➔",
                        color = accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TavernMiniAvatar(
                            relSeatIndex = presentation.targetRelSeatIndex,
                            size = 70.dp,
                            highlighted = true
                        )
                        Text(
                            text = presentation.targetName,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                color = Color(0xEC160E1C),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.6.dp, accent)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = presentation.skillName.uppercase(),
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = presentation.headlineText,
                        color = ParchmentText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Secuencia cinematográfica completa de «Ojo de Senu» protagonizada por el águila Senu (NO un ojo gigante):
 * 1. 0.00–0.14: Enfoque breve al jugador activador.
 * 2. 0.14–0.32: Senu entra volando sobre la mesa con alas articuladas y sombra proyectada.
 * 3. 0.32–0.44: Senu localiza al rival seleccionado y dirige su mirada dorada discreta hacia él.
 * 4. 0.44–0.58: Desciende con planeo suave sobre la mano del rival sin atravesar personajes ni cartas.
 * 5. 0.58–0.70: Sus garras toman visualmente 2 cartas estrictamente boca abajo (cero valores/colores revelados).
 * 6. 0.70–0.90: Vuela hacia el activador portando ambas cartas bajo las garras y las deposita suavemente.
 * 7. 0.90–1.00: Transición limpia al HUD de pantalla dividida para elegir 0, 1 o 2 cartas.
 */
@Composable
private fun OjoDeSenuEagleOverlay(
    presentation: SkillPresentationState,
    players: List<Player>,
    seatCoords: List<Offset>,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val targetTheme = TavernSeatThemes.forRelativeSeat(presentation.targetRelSeatIndex ?: 1)
    val density = LocalDensity.current
    val eagleSizeDp = 178.dp
    val eagleSizePx = with(density) { eagleSizeDp.toPx() }
    val cardW = 34.dp
    val cardH = 50.dp
    val cardWPx = with(density) { cardW.toPx() }
    val cardHPx = with(density) { cardH.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.08f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.10f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val actIdx = players.indexOfFirst { it.id == presentation.activatorId }
        val tgtIdx = players.indexOfFirst { it.id == presentation.targetId }

        val actPos = seatCoords.getOrNull(actIdx) ?: Offset(w * 0.50f, h * 0.76f)
        val tgtPos = seatCoords.getOrNull(tgtIdx) ?: Offset(w * 0.50f, h * 0.24f)

        val p = progressProvider()
        val entryPt = Offset(w * 0.18f, -eagleSizePx * 0.35f)
        val hoverPt = Offset(w * 0.50f, h * 0.36f)
        val swoopHoverRival = Offset(tgtPos.x, (tgtPos.y - eagleSizePx * 0.12f).coerceIn(h * 0.12f, h * 0.58f))
        val landAtRival = Offset(tgtPos.x, (tgtPos.y - cardHPx * 0.75f).coerceIn(h * 0.14f, h * 0.62f))
        val carryCtrl = Offset(
            x = (actPos.x + tgtPos.x) * 0.5f + (if (tgtPos.x >= actPos.x) -w * 0.12f else w * 0.12f),
            y = minOf(actPos.y, tgtPos.y) - h * 0.08f
        )
        val deliverAtAct = Offset(actPos.x, (actPos.y - cardHPx * 1.15f).coerceIn(h * 0.30f, h * 0.78f))

        // Compute continuous C² flight position, wingbeat cadence, altitude, and facing direction
        val eaglePos: Offset
        val altitude: Float // 0 = near hand, 1 = soaring high above table
        val wingSpread: Float
        val flapSpeed: Float
        val flapAmp: Float
        val holdingCards: Boolean
        val eagleFlip: Boolean
        val bankDeg: Float

        when {
            p < 0.14f -> {
                eaglePos = entryPt
                altitude = 1f
                wingSpread = 1.0f
                flapSpeed = 1f
                flapAmp = 0.9f
                holdingCards = false
                eagleFlip = tgtPos.x < entryPt.x
                bankDeg = -8f
            }
            p < 0.32f -> {
                val t = senuSmoothStep(0.14f, 0.32f, p)
                eaglePos = senuQuadBezier(entryPt, Offset(w * 0.34f, h * 0.16f), hoverPt, t)
                altitude = 1f - t * 0.25f
                wingSpread = 1.02f
                flapSpeed = 1.05f
                flapAmp = 1.0f
                holdingCards = false
                eagleFlip = tgtPos.x > hoverPt.x
                bankDeg = if (eagleFlip) 8f else -8f
            }
            p < 0.44f -> {
                val t = senuSmoothStep(0.32f, 0.44f, p)
                eaglePos = Offset(
                    hoverPt.x + (swoopHoverRival.x - hoverPt.x) * t * 0.40f,
                    hoverPt.y + (swoopHoverRival.y - hoverPt.y) * t * 0.30f
                )
                altitude = 0.75f
                wingSpread = 1.08f
                flapSpeed = 0.70f
                flapAmp = 0.55f
                holdingCards = false
                eagleFlip = tgtPos.x > eaglePos.x
                bankDeg = if (eagleFlip) 11f else -11f
            }
            p < 0.58f -> {
                val t = senuSmoothStep(0.44f, 0.58f, p)
                val startPos = Offset(
                    hoverPt.x + (swoopHoverRival.x - hoverPt.x) * 0.40f,
                    hoverPt.y + (swoopHoverRival.y - hoverPt.y) * 0.30f
                )
                eaglePos = senuQuadBezier(startPos, Offset(swoopHoverRival.x, swoopHoverRival.y - h * 0.08f), landAtRival, t)
                altitude = 0.75f * (1f - t)
                wingSpread = 1.06f + t * 0.10f
                flapSpeed = 1.35f
                flapAmp = 0.90f
                holdingCards = false
                eagleFlip = tgtPos.x > startPos.x
                bankDeg = (1f - t) * (if (eagleFlip) 10f else -10f)
            }
            p < 0.70f -> {
                // Brief poised hover & snatch over rival's card backs
                val t = senuSmoothStep(0.58f, 0.70f, p)
                eaglePos = Offset(landAtRival.x, landAtRival.y - sin(t * PI).toFloat() * 14f)
                altitude = 0.08f
                wingSpread = 1.12f
                flapSpeed = 1.45f
                flapAmp = 0.95f
                holdingCards = t >= 0.35f
                eagleFlip = actPos.x > tgtPos.x
                bankDeg = 0f
            }
            p < 0.90f -> {
                val t = senuSmoothStep(0.70f, 0.90f, p)
                eaglePos = senuQuadBezier(landAtRival, carryCtrl, deliverAtAct, t)
                altitude = 0.08f + sin(t * PI).toFloat() * 0.42f
                wingSpread = 1.02f
                flapSpeed = 1.15f
                flapAmp = 1.0f
                holdingCards = t < 0.92f
                eagleFlip = actPos.x > tgtPos.x
                bankDeg = if (eagleFlip) 9f else -9f
            }
            else -> {
                val t = senuSmoothStep(0.90f, 1.0f, p)
                eaglePos = Offset(deliverAtAct.x, deliverAtAct.y - t * h * 0.14f)
                altitude = 0.12f + t * 0.45f
                wingSpread = 1.05f
                flapSpeed = 1.2f
                flapAmp = 0.9f
                holdingCards = false
                eagleFlip = false
                bankDeg = 0f
            }
        }

        val scaleByAlt = 0.76f + altitude * 0.34f
        val flapPhase = if (reducedMotion) 0.35f else p * 26f * flapSpeed

        // Atmospheric spotlight focusing activator (0..0.18), then target gaze lock (0.30..0.72), then activator delivery
        Canvas(modifier = Modifier.fillMaxSize()) {
            val focusAct = (1f - senuSmoothStep(0.10f, 0.24f, p)) + senuSmoothStep(0.76f, 0.92f, p) * 0.65f
            val focusTgt = senuSmoothStep(0.28f, 0.40f, p) * (1f - senuSmoothStep(0.72f, 0.84f, p))

            drawRect(Color(0x6E06040A))

            if (focusAct > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(activatorTheme.glow.copy(alpha = 0.36f * focusAct), Color.Transparent),
                        center = actPos,
                        radius = minOf(w, h) * 0.26f
                    ),
                    radius = minOf(w, h) * 0.26f,
                    center = actPos
                )
            }
            if (focusTgt > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AntiqueGoldBright.copy(alpha = 0.34f * focusTgt), Color.Transparent),
                        center = tgtPos,
                        radius = minOf(w, h) * 0.24f
                    ),
                    radius = minOf(w, h) * 0.24f,
                    center = tgtPos
                )
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = 0.65f * focusTgt),
                    radius = minOf(w, h) * 0.11f,
                    center = tgtPos,
                    style = Stroke(width = 3f)
                )
            }

            // Discreet golden eagle gaze line locking onto rival seat during phase 3
            val gazeLineAlpha = senuSmoothStep(0.32f, 0.38f, p) * (1f - senuSmoothStep(0.48f, 0.56f, p)) * 0.48f
            if (gazeLineAlpha > 0.02f) {
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(AntiqueGoldBright.copy(alpha = gazeLineAlpha), Color.Transparent),
                        start = eaglePos,
                        end = tgtPos
                    ),
                    start = eaglePos,
                    end = tgtPos,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // Projected soft elliptical eagle shadow on the tavern table below Senu
            if (p >= 0.14f) {
                val shadowAlpha = (0.44f - altitude * 0.22f).coerceIn(0.12f, 0.44f)
                val shadowW = eagleSizePx * (0.64f - altitude * 0.18f)
                val shadowH = eagleSizePx * 0.18f
                val shadowOffY = 48f + altitude * 92f
                drawOval(
                    color = Color(0xFF030205).copy(alpha = shadowAlpha),
                    topLeft = Offset(eaglePos.x - shadowW * 0.5f, eaglePos.y + shadowOffY - shadowH * 0.5f),
                    size = Size(shadowW, shadowH)
                )
            }
        }

        // Clutched STRICTLY FACE-DOWN card backs resting cleanly beneath Senu's outstretched golden talons
        if (holdingCards) {
            val swing = if (reducedMotion) 0f else sin(flapPhase * 0.5f) * 5f
            val talonX = eaglePos.x
            val talonY = eaglePos.y + eagleSizePx * 0.24f * scaleByAlt
            for (i in 0..1) {
                val spreadX = (i - 0.5f) * cardWPx * 0.62f * scaleByAlt
                ArcanaCardBack(
                    width = cardW,
                    height = cardH,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (talonX + spreadX - cardWPx * 0.5f).roundToInt(),
                                (talonY - cardHPx * 0.32f + i * 4f).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            rotationZ = (if (i == 0) -10f else 10f) + swing
                            val sc = scaleByAlt * 0.94f
                            scaleX = sc
                            scaleY = sc
                            shadowElevation = 10f
                        }
                )
            }
        }

        // Articulated hand-drawn Senu eagle sprite (zero raster asset, zero per-frame allocations)
        if (p >= 0.13f) {
            val eagleAlpha = senuSmoothStep(0.14f, 0.22f, p) * (1f - senuSmoothStep(0.92f, 1.0f, p))
            SenuEagleSprite(
                flapPhase = flapPhase,
                wingSpread = wingSpread,
                flapAmplitude = if (reducedMotion) 0.25f else flapAmp,
                alpha = eagleAlpha,
                eyeGlow = if (p in 0.30f..0.60f) 0.95f else 0.55f,
                flipHorizontal = eagleFlip,
                talonsClosed = if (holdingCards) 1f else 0f,
                modifier = Modifier
                    .size(eagleSizeDp)
                    .offset {
                        IntOffset(
                            (eaglePos.x - eagleSizePx * 0.5f).roundToInt(),
                            (eaglePos.y - eagleSizePx * 0.5f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = scaleByAlt
                        scaleY = scaleByAlt
                        rotationZ = bankDeg
                    }
            )
        }

        // Concise bottom pill (no verbose text, zero card values revealed!)
        Surface(
            color = Color(0xEC1A1208),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, AntiqueGoldBright),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp)
                .widthIn(max = 360.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArcanaSkillEmblem(skillId = SkillId.OJO_DE_SENU, size = 26.dp)
                Text(
                    text = "OJO DE SENU · ${presentation.activatorName} → ${presentation.targetName.orEmpty()}",
                    color = AntiqueGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


