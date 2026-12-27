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
    drawPileCenter: Offset? = null,
    skillAudio: ArcanaSkillAudio? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress = remember(presentation.id) { Animatable(0f) }
    val durationMs = presentation.durationMs.toInt().coerceIn(1200, 4200)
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
                        // Step 2: Black card transforms into selected color
                        skillAudio.playPrismTransform(target)
                        delay((durationMs * 0.30f).toLong())
                        // Step 3: Magnifying glass appears and sweeps across the draw pile
                        skillAudio.playLensAppear(eventKey = "${key}_app")
                        delay((durationMs * 0.12f).toLong())
                        val cycle = rememberColorSearchCycle(presentation.id, target)
                        cycle.forEachIndexed { idx, c ->
                            skillAudio.playLensSearchSweep(idx, eventKey = "${key}_sw_$idx")
                            delay((durationMs * 0.05f).toLong())
                            skillAudio.playColorScanTone(c, eventKey = "${key}_sc_$idx")
                            delay((durationMs * 0.05f).toLong())
                        }
                        skillAudio.playGoldenLensTransform(target, eventKey = "${key}_gold")
                        delay((durationMs * 0.12f).toLong())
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
                drawPileCenter = drawPileCenter,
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
            GenericSkillCinematicOverlay(
                presentation = presentation,
                progressProvider = { progress.value },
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
    drawPileCenter: Offset?,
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
    val density = LocalDensity.current
    val cardW = 52.dp
    val cardH = 76.dp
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
        val cx = w * 0.5f
        val cy = h * 0.42f
        val deckPos = drawPileCenter ?: Offset(w * 0.36f, h * 0.45f)
        val p = progressProvider()

        // Timeline:
        // 0.00..0.32 -> Phase 2: Black card transforms visually into the chosen color
        // 0.32..0.76 -> Phase 3: Magnifying glass moves from center toward draw pile & examines cards colorfully
        // 0.76..1.00 -> Reveal: Golden lens locks onto the chosen color & beams card to selected target seat
        val transformT = (p / 0.32f).coerceIn(0f, 1f)
        val searchActive = p >= 0.30f
        val travelT = ((p - 0.32f) / 0.16f).coerceIn(0f, 1f)
        val sweepT = ((p - 0.44f) / 0.32f).coerceIn(0f, 1f)
        val isLocked = p >= 0.76f
        val lockT = ((p - 0.76f) / 0.16f).coerceIn(0f, 1f)

        val targetIdx = players.indexOfFirst { it.id == presentation.targetId }
        val targetPos = seatCoords.getOrNull(targetIdx)

        val currentLensColor = when {
            isLocked -> finalColor
            searchActive -> {
                val idx = (sweepT * scanOrder.size).toInt().coerceIn(0, scanOrder.lastIndex)
                scanOrder[idx]
            }
            else -> finalColor
        }
        val lensTint = cardColorAccent(currentLensColor)

        // Magnifying glass travels smoothly from center toward the draw pile, then sweeps across it magically
        val sweepWaveX = if (!reducedMotion && searchActive && !isLocked) sin(sweepT * PI * 3.0).toFloat() * minOf(w, h) * 0.11f else 0f
        val sweepWaveY = if (!reducedMotion && searchActive && !isLocked) cos(sweepT * PI * 2.0).toFloat() * minOf(w, h) * 0.05f else 0f
        val easedTravel = 1f - (1f - travelT) * (1f - travelT)
        val lensX = if (!isLocked) {
            cx + (deckPos.x - cx) * easedTravel + sweepWaveX
        } else {
            deckPos.x + (cx - deckPos.x) * (lockT * 0.35f)
        }
        val lensY = if (!isLocked) {
            cy + (deckPos.y - cy) * easedTravel + sweepWaveY
        } else {
            deckPos.y + (cy - deckPos.y) * (lockT * 0.35f)
        }

        // Transforming card color: starts jet-black wild card and smoothly transforms into chosen color!
        val cardFillColor = androidx.compose.ui.graphics.lerp(
            Color(0xFF131118),
            cardColorPair(finalColor).first,
            transformT
        )
        val cardBorderColor = androidx.compose.ui.graphics.lerp(
            AntiqueGoldDim,
            if (isLocked) AntiqueGoldBright else Color.White,
            transformT
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft atmospheric backdrop tinted with transforming / scanning color
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isLocked) finalAccent else lensTint).copy(alpha = 0.24f + 0.18f * transformT),
                        Color(0x88100918),
                        Color(0x5506030A)
                    ),
                    center = if (searchActive) Offset(lensX, lensY) else Offset(cx, cy),
                    radius = maxOf(w, h) * 0.60f
                )
            )

            // Phase 2 burst ring when the black card finishes transforming into chosen color
            if (p < 0.44f) {
                val ringProgress = (p / 0.38f).coerceIn(0f, 1f)
                val ringRad = minOf(w, h) * (0.08f + ringProgress * 0.28f)
                drawCircle(
                    color = finalAccent.copy(alpha = (1f - ringProgress) * 0.72f),
                    radius = ringRad,
                    center = Offset(cx, cy),
                    style = Stroke(width = 6f * (1f - ringProgress * 0.5f))
                )
            }

            // Phase 3: Colorful magical trail from center toward deck & hovering orbs around the deck
            if (searchActive) {
                val orbOrbit = minOf(w, h) * 0.15f
                scanOrder.forEachIndexed { idx, col ->
                    val ang = (idx * (PI / 2.0)) + (if (reducedMotion) 0.0 else p * 3.8)
                    val ox = lensX + orbOrbit * cos(ang).toFloat()
                    val oy = lensY + orbOrbit * 0.76f * sin(ang).toFloat()
                    val cAcc = cardColorAccent(col)
                    val isActive = col == currentLensColor || (isLocked && col == finalColor)
                    val a = when {
                        isLocked && col == finalColor -> 0.96f
                        isLocked -> 0.15f
                        isActive -> 0.92f
                        else -> 0.50f
                    }
                    val r = if (isActive) 14f + (if (isLocked) 6f * lockT else 0f) else 9f
                    drawCircle(cAcc.copy(alpha = a * 0.36f), radius = r * 1.9f, center = Offset(ox, oy))
                    drawCircle(cAcc.copy(alpha = a), radius = r * 0.78f, center = Offset(ox, oy))
                    drawCircle(Color.White.copy(alpha = a * 0.85f), radius = r * 0.28f, center = Offset(ox, oy))
                }

                // Glowing beam connecting deck to magnifying glass while traveling
                if (!isLocked) {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(finalAccent.copy(alpha = 0.20f), lensTint.copy(alpha = 0.70f)),
                            start = Offset(cx, cy),
                            end = Offset(lensX, lensY)
                        ),
                        start = Offset(cx, cy),
                        end = Offset(lensX, lensY),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }

                // Highlight deck pile outline while lupa is examining it
                drawCircle(
                    color = (if (isLocked) AntiqueGoldBright else lensTint).copy(alpha = 0.58f),
                    radius = minOf(w, h) * (0.10f + (if (!reducedMotion) sin(sweepT * PI * 4.0).toFloat() * 0.015f else 0f)),
                    center = deckPos,
                    style = Stroke(width = 3.5f)
                )

                // Draw the physical animated MAGNIFYING GLASS (lupa) moving over the deck
                val appearScale = ((p - 0.30f) / 0.10f).coerceIn(0f, 1f)
                val ringR = minOf(w, h) * 0.105f * (0.55f + 0.45f * appearScale)
                val rimColor = androidx.compose.ui.graphics.lerp(Color(0xFFE0D4FF), AntiqueGoldBright, if (isLocked) lockT else 0.18f)
                val hAngle = Math.toRadians(44.0)
                val hStart = Offset(lensX + ringR * 0.96f * cos(hAngle).toFloat(), lensY + ringR * 0.96f * sin(hAngle).toFloat())
                val hEnd = Offset(lensX + ringR * 2.05f * cos(hAngle).toFloat(), lensY + ringR * 2.05f * sin(hAngle).toFloat())

                drawLine(Color(0x88000000), hStart + Offset(4f, 6f), hEnd + Offset(4f, 6f), strokeWidth = 20f, cap = StrokeCap.Round)
                drawLine(
                    androidx.compose.ui.graphics.lerp(Color(0xFF5D4635), Color(0xFFD9A640), if (isLocked) lockT else 0.3f),
                    hStart,
                    hEnd,
                    strokeWidth = 15f,
                    cap = StrokeCap.Round
                )
                drawCircle(lensTint.copy(alpha = if (isLocked) 0.36f else 0.22f), radius = ringR * 1.15f, center = Offset(lensX, lensY))
                drawCircle(Color(0x40FFFFFF), radius = ringR * 0.92f, center = Offset(lensX, lensY))
                drawCircle(Color(0xAA000000), radius = ringR + 3.5f, center = Offset(lensX, lensY), style = Stroke(width = 12f))
                drawCircle(rimColor, radius = ringR, center = Offset(lensX, lensY), style = Stroke(width = 8.5f))
                // Specular glass arc inside lens
                drawArc(
                    color = Color.White.copy(alpha = 0.72f),
                    startAngle = 205f,
                    sweepAngle = 54f,
                    useCenter = false,
                    topLeft = Offset(lensX - ringR * 0.72f, lensY - ringR * 0.72f),
                    size = Size(ringR * 1.44f, ringR * 1.44f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }

            // Beam from found card to selected target player seat
            if (isLocked && targetPos != null) {
                val beamT = ((p - 0.76f) / 0.20f).coerceIn(0f, 1f)
                val beamEnd = Offset(
                    lensX + (targetPos.x - lensX) * beamT,
                    lensY + (targetPos.y - lensY) * beamT
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(finalAccent.copy(alpha = 0.95f), AntiqueGoldBright.copy(alpha = 0.90f)),
                        start = Offset(lensX, lensY),
                        end = beamEnd
                    ),
                    start = Offset(lensX, lensY),
                    end = beamEnd,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                val pulseR = minOf(w, h) * (0.07f + 0.03f * sin(beamT * PI).toFloat())
                drawCircle(finalAccent.copy(alpha = 0.36f * beamT), radius = pulseR * 1.4f, center = targetPos)
                drawCircle(finalAccent.copy(alpha = 0.94f * beamT), radius = pulseR, center = targetPos, style = Stroke(width = 4.5f))
            }
        }

        // Phase 2 & Reveal card: Black card transforming smoothly into the selected color, then shrinking away during search
        if (p < 0.48f || isLocked) {
            val showX = if (isLocked) lensX else cx
            val showY = if (isLocked) lensY else cy
            val cardScale = when {
                isLocked -> 0.85f + sin(lockT * PI).toFloat() * 0.25f
                p < 0.32f -> 0.96f + sin(transformT * PI).toFloat() * 0.16f
                else -> (1f - ((p - 0.32f) / 0.16f)).coerceIn(0f, 1f)
            }
            val spinDeg = if (p < 0.32f && !reducedMotion) (1f - transformT) * 180f else 0f
            Surface(
                color = cardFillColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.6.dp, cardBorderColor),
                modifier = Modifier
                    .size(width = cardW * 1.25f, height = cardH * 1.25f)
                    .offset {
                        IntOffset(
                            (showX - cardWPx * 0.625f).roundToInt(),
                            (showY - cardHPx * 0.625f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        rotationY = spinDeg
                        shadowElevation = 20f
                        cameraDistance = 12f * density.density
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ArcanaSkillEmblem(skillId = SkillId.BUSQUEDA_COLORIDA, size = 34.dp)
                }
            }
        }

        // Bottom caption matching exact phase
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
                    border = BorderStroke(1.6.dp, if (isLocked || p < 0.32f) finalAccent else AntiqueGoldBright)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Text(
                            text = when {
                                p < 0.32f -> "TRANSFORMANDO EN ${finalColor.label.uppercase()}"
                                !isLocked -> "BUSCANDO ${finalColor.label.uppercase()} EN EL MAZO…"
                                else -> "¡${finalColor.label.uppercase()} LOCALIZADO!"
                            },
                            color = if (isLocked) AntiqueGoldBright else finalAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = if (presentation.targetName != null) {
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
    val colors = CardColor.PLAYABLE_COLORS // Exactly Rojo, Azul, Amarillo, Verde (never a 5th gray color)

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9A08050C))
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            val p = progressProvider()
            val lockProgress = ((p - 0.34f) / 0.28f).coerceIn(0f, 1f)

            Surface(
                color = Color(0xEE18111D),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, AntiqueGoldBright)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.COLOR_PROHIBIDO, size = 28.dp)
                    Text(
                        text = "COLOR PROHIBIDO · ${forbidden.label.uppercase()}",
                        color = AntiqueGoldBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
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
                    val cardTint = if (isForbidden) {
                        androidx.compose.ui.graphics.lerp(vivid, Color(0xFF4B4952), lockProgress)
                    } else {
                        vivid
                    }
                    val borderTint = if (isForbidden) {
                        androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.8f), Color(0xFFB3B0BC), lockProgress)
                    } else {
                        vivid.copy(alpha = 0.95f)
                    }
                    val lift = if (isForbidden && !reducedMotion) -10f * lockProgress else 0f
                    val scale = if (isForbidden) 1.0f + 0.08f * sin(lockProgress * PI).toFloat() else 0.96f

                    Surface(
                        color = cardTint,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.5.dp, borderTint),
                        modifier = Modifier
                            .size(width = 68.dp, height = 98.dp)
                            .graphicsLayer {
                                translationY = lift
                                scaleX = scale
                                scaleY = scale
                                alpha = (p * 4f - idx * 0.14f).coerceIn(0f, 1f)
                                shadowElevation = if (isForbidden) 16f else 8f
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = col.label.uppercase(),
                                    color = if (isForbidden && lockProgress > 0.5f) Color(0xFFE0DCE8) else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (isForbidden && lockProgress > 0.3f) {
                                    Text(
                                        text = "BLOQUEADO",
                                        color = Color(0xFFFFD9DC),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                            }
                            if (isForbidden && lockProgress > 0.2f) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val a = ((lockProgress - 0.2f) / 0.6f).coerceIn(0f, 1f)
                                    val pad = 12f
                                    drawLine(
                                        color = Color(0xFFE6E3EE).copy(alpha = a * 0.92f),
                                        start = Offset(pad, pad),
                                        end = Offset(size.width - pad, size.height - pad),
                                        strokeWidth = 6f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = Color(0xFFE6E3EE).copy(alpha = a * 0.92f),
                                        start = Offset(size.width - pad, pad),
                                        end = Offset(pad, size.height - pad),
                                        strokeWidth = 6f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "${presentation.activatorName} bloqueó el color ${forbidden.label}",
                color = ParchmentText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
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
 * Presentación cinematográfica dedicada de «Bajo Cero»:
 * - Muestra simultáneamente al afectador (izquierda) y al afectado (derecha).
 * - Un rayo glacial/ráfaga de escarcha viaja del afectador hacia el afectado.
 * - Al impactar, el afectado queda encajado en cristales dentados de hielo con destello ártico.
 */
@Composable
private fun BajoCeroFreezeOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val targetTheme = TavernSeatThemes.forRelativeSeat(presentation.targetRelSeatIndex ?: 1)
    val beamPath = remember { Path() }
    val shardPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.16f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f

            // Glacial atmospheric vignette
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x78144263), Color(0x7A091B2C), Color(0x55040B14)),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.68f
                )
            )

            val leftCenter = Offset(cx - w * 0.24f, cy)
            val rightCenter = Offset(cx + w * 0.24f, cy)
            val handStart = Offset(leftCenter.x + w * 0.06f, leftCenter.y - h * 0.01f)
            val targetHit = Offset(rightCenter.x - w * 0.02f, rightCenter.y)

            // Cold glow behind activator
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF69D4FF).copy(alpha = 0.46f), Color.Transparent),
                    center = leftCenter,
                    radius = w * 0.24f
                ),
                radius = w * 0.24f,
                center = leftCenter
            )

            // Frost beam launching from activator -> target
            val travelT = ((p - 0.14f) / 0.26f).coerceIn(0f, 1f)
            if (travelT > 0f) {
                beamPath.reset()
                val steps = 24
                val maxStep = (steps * travelT).toInt().coerceAtLeast(1)
                for (i in 0..maxStep) {
                    val u = i.toFloat() / steps
                    val bx = handStart.x + (targetHit.x - handStart.x) * u
                    val by = handStart.y + (targetHit.y - handStart.y) * u
                    val zig = if (reducedMotion) 0f else sin(u * PI * 6f + p * 22f).toFloat() * 11f * sin(u * PI).toFloat()
                    if (i == 0) beamPath.moveTo(bx, by + zig) else beamPath.lineTo(bx, by + zig)
                }
                drawPath(beamPath, Color(0xFF38BDF8).copy(alpha = 0.42f), style = Stroke(24f, cap = StrokeCap.Round))
                drawPath(beamPath, Color(0xFF8FE6FF).copy(alpha = 0.85f), style = Stroke(10f, cap = StrokeCap.Round))
                drawPath(beamPath, Color(0xFFF0FBFF), style = Stroke(3.6f, cap = StrokeCap.Round))
            }

            // Target frost crystal encasing burst (~0.38+)
            val freezeT = ((p - 0.36f) / 0.28f).coerceIn(0f, 1f)
            if (freezeT > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFBDF2FF).copy(alpha = 0.58f * freezeT), Color(0xFF288CC7).copy(alpha = 0.26f * freezeT), Color.Transparent),
                        center = rightCenter,
                        radius = w * 0.28f
                    ),
                    radius = w * 0.28f,
                    center = rightCenter
                )
                // Jagged crystal shards radiating out from frozen target
                val shardCount = 8
                for (s in 0 until shardCount) {
                    val ang = (s * (360f / shardCount) + 18f) * (PI / 180.0)
                    val len = (36f + (s % 2) * 20f) * freezeT
                    val r0 = 26f + 16f * freezeT
                    val pBaseA = Offset(rightCenter.x + cos(ang - 0.14).toFloat() * r0, rightCenter.y + sin(ang - 0.14).toFloat() * r0)
                    val pTip = Offset(rightCenter.x + cos(ang).toFloat() * (r0 + len), rightCenter.y + sin(ang).toFloat() * (r0 + len))
                    val pBaseB = Offset(rightCenter.x + cos(ang + 0.14).toFloat() * r0, rightCenter.y + sin(ang + 0.14).toFloat() * r0)
                    shardPath.reset()
                    shardPath.moveTo(pBaseA.x, pBaseA.y)
                    shardPath.lineTo(pTip.x, pTip.y)
                    shardPath.lineTo(pBaseB.x, pBaseB.y)
                    shardPath.close()
                    drawPath(shardPath, Color(0xFFD9F7FF).copy(alpha = 0.85f * freezeT))
                    drawPath(shardPath, Color(0xFF45BDF2).copy(alpha = 0.90f * freezeT), style = Stroke(1.8f))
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
                // Activator casting frost
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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

                // Central frost emblem
                Box(
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val sc = 0.72f + ((p - 0.2f) / 0.25f).coerceIn(0f, 1f) * 0.28f
                        scaleX = sc
                        scaleY = sc
                    },
                    contentAlignment = Alignment.Center
                ) {
                    ArcanaSkillEmblem(skillId = SkillId.BAJO_CERO, size = 58.dp)
                }

                // Frozen target encased with frosted glaze & crystalline overlay
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val p = progressProvider()
                        val hit = if (p in 0.36f..0.60f && !reducedMotion) sin(((p - 0.36f) / 0.24f) * PI).toFloat() else 0f
                        translationX = hit * 5f * sin(p * 52f).toFloat()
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
                        // Translucent frost glaze over target portrait after hit
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val iceA = ((progressProvider() - 0.36f) / 0.22f).coerceIn(0f, 1f)
                            if (iceA > 0f) {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color(0x66DDF7FF).copy(alpha = 0.42f * iceA),
                                            Color(0x4438BDF8).copy(alpha = 0.28f * iceA),
                                            Color(0x66BDF2FF).copy(alpha = 0.40f * iceA)
                                        )
                                    )
                                )
                                drawLine(Color.White.copy(alpha = 0.78f * iceA), Offset(size.width * 0.16f, 0f), Offset(size.width * 0.42f, size.height * 0.48f), 2.2f)
                                drawLine(Color.White.copy(alpha = 0.78f * iceA), Offset(size.width * 0.85f, size.height), Offset(size.width * 0.56f, size.height * 0.58f), 2.2f)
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

            Surface(
                color = Color(0xF00C2336),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, Color(0xFF9BE8FF)),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Bajo Cero · ${presentation.activatorName} → ${presentation.targetName.orEmpty()}",
                    color = Color(0xFFE8FAFF),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
                )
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


