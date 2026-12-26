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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.CardColor
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillLibrary
import com.example.arcana.data.SkillPresentationState
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sistema general de presentación cinematográfica de habilidades (3 segundos exactos).
 * - No bloquea la interacción con la mesa (sin Dialog ni interceptores de toque).
 * - Se adapta temáticamente a cada habilidad (instantánea o temporal).
 * - Sincroniza composiciones sonoras propias vía [ArcanaSkillAudio].
 */
@Composable
fun SkillPresentationOverlay(
    presentation: SkillPresentationState,
    skillAudio: ArcanaSkillAudio? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress = remember(presentation.id) { Animatable(0f) }
    val durationMs = presentation.durationMs.toInt().coerceIn(1200, 3500)
    LaunchedEffect(presentation.id) {
        // Launch synchronized thematic sound choreography in parallel with the 3s visual timeline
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
                        val target = presentation.variantColor ?: CardColor.AMARILLO
                        skillAudio.playLensAppear(eventKey = "${key}_app")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playLensSearchSweep(0, eventKey = "${key}_sw0")
                        val cycle = listOf(CardColor.ROJO, CardColor.AZUL, CardColor.VERDE, CardColor.AMARILLO)
                        cycle.forEachIndexed { idx, c ->
                            delay((durationMs * 0.095f).toLong())
                            skillAudio.playColorScanTone(c, eventKey = "${key}_sc_$idx")
                        }
                        delay((durationMs * 0.05f).toLong())
                        skillAudio.playGoldenLensTransform(target, eventKey = "${key}_gold")
                        delay((durationMs * 0.18f).toLong())
                        skillAudio.playColorFoundConfirm(target, eventKey = "${key}_ok")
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
        presentation.skillId == SkillId.BUSQUEDA_COLORIDA -> {
            ColorSearchLupaCinematicOverlay(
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

/**
 * Presentación cinematográfica de 3 segundos para «Búsqueda Colorida»:
 * Una lupa mágica aparece, recorre destellos multicolor cambiando la tonalidad de su lente,
 * y al descubrir su variante (25% Rojo / Azul / Verde / Amarillo, puramente visual)
 * se ilumina y se transforma en una lupa dorada.
 */
@Composable
private fun ColorSearchLupaCinematicOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val variant = presentation.variantColor ?: CardColor.AMARILLO
    val variantAccent = cardColorAccent(variant)
    val activatorTheme = TavernSeatThemes.forRelativeSeat(presentation.activatorRelSeatIndex)
    val scanOrder = remember {
        listOf(CardColor.ROJO, CardColor.AZUL, CardColor.VERDE, CardColor.AMARILLO)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressProvider()
                val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.14f).coerceIn(0f, 1f)
                alpha = fadeIn * fadeOut
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider()
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f

            // Atmospheric vignette tinted gently by current phase
            val isGolden = p >= 0.58f
            val goldT = ((p - 0.58f) / 0.18f).coerceIn(0f, 1f)
            val lensTint = when {
                isGolden -> androidx.compose.ui.graphics.lerp(
                    cardColorAccent(scanOrder.last()),
                    variantAccent,
                    goldT
                )
                p >= 0.18f -> {
                    val idx = (((p - 0.18f) / 0.40f) * 4f).toInt().coerceIn(0, 3)
                    cardColorAccent(scanOrder[idx])
                }
                else -> AntiqueGoldBright
            }

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isGolden) variantAccent else lensTint).copy(alpha = 0.28f + 0.18f * goldT),
                        Color(0x99100918),
                        Color(0x6606030A)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(w, h) * 0.62f
                )
            )

            // Floating colored sparkles around the table that the magnifying glass explores
            val orbRadius = minOf(w, h) * 0.26f
            scanOrder.forEachIndexed { idx, col ->
                val baseAngle = (idx * (PI / 2.0)) + (if (reducedMotion) 0.0 else p * 1.4)
                val ox = cx + orbRadius * cos(baseAngle).toFloat()
                val oy = cy + orbRadius * 0.72f * sin(baseAngle).toFloat()
                val isVar = col == variant
                val cAccent = cardColorAccent(col)
                val orbAlpha = when {
                    isGolden && isVar -> 0.95f
                    isGolden && !isVar -> 0.24f
                    else -> 0.72f
                }
                val rBase = if (isGolden && isVar) 26f + goldT * 14f else 18f
                drawCircle(cAccent.copy(alpha = orbAlpha * 0.35f), radius = rBase * 1.8f, center = Offset(ox, oy))
                drawCircle(cAccent.copy(alpha = orbAlpha), radius = rBase * 0.72f, center = Offset(ox, oy))
                drawCircle(Color.White.copy(alpha = orbAlpha * 0.85f), radius = rBase * 0.28f, center = Offset(ox, oy))
            }

            // Compute magnifying glass motion: enters center -> glides scanning -> returns & locks center!
            val appearScale = (p / 0.18f).coerceIn(0f, 1f)
            val scanT = ((p - 0.18f) / 0.40f).coerceIn(0f, 1f)
            val settleT = ((p - 0.56f) / 0.16f).coerceIn(0f, 1f)
            val ampX = if (reducedMotion || p < 0.18f) 0f else sin(scanT * PI * 2.0).toFloat() * (w * 0.16f) * (1f - settleT)
            val ampY = if (reducedMotion || p < 0.18f) 0f else sin(scanT * PI * 4.0).toFloat() * (h * 0.055f) * (1f - settleT)
            val lx = cx + ampX
            val ly = cy + ampY
            val lensR = minOf(w, h) * 0.145f * (0.45f + 0.55f * appearScale + goldT * 0.10f)

            // Frame color transitions smoothly from silver-violet -> radiant AntiqueGoldBright
            val rimColor = androidx.compose.ui.graphics.lerp(
                Color(0xFFD6C9FF),
                AntiqueGoldBright,
                goldT
            )
            val handleColor = androidx.compose.ui.graphics.lerp(
                Color(0xFF5D4635),
                Color(0xFFD4A441),
                goldT
            )

            // Outer golden discovery shockwave when transforming into golden lens
            if (p >= 0.58f) {
                val burst = ((p - 0.58f) / 0.42f).coerceIn(0f, 1f)
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = (1f - burst) * 0.92f),
                    radius = lensR + burst * minOf(w, h) * 0.34f,
                    center = Offset(lx, ly),
                    style = Stroke(width = 6f * (1f - burst) + 1.5f)
                )
                drawCircle(
                    color = variantAccent.copy(alpha = (1f - burst) * 0.85f),
                    radius = lensR + burst * minOf(w, h) * 0.24f,
                    center = Offset(lx, ly),
                    style = Stroke(width = 4.5f * (1f - burst) + 1.2f)
                )
                // Radiant golden star rays
                for (ray in 0 until 12) {
                    val a = ray * (2.0 * PI / 12.0) + burst * 0.5
                    val r0 = lensR * 1.15f
                    val r1 = lensR * (1.45f + 0.55f * sin(burst * PI).toFloat())
                    drawLine(
                        color = AntiqueGoldBright.copy(alpha = (1f - burst * 0.7f) * 0.85f),
                        start = Offset(lx + r0 * cos(a).toFloat(), ly + r0 * sin(a).toFloat()),
                        end = Offset(lx + r1 * cos(a).toFloat(), ly + r1 * sin(a).toFloat()),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Magnifying glass handle (angled 42° bottom-right)
            val hAngle = Math.toRadians(44.0)
            val hStart = Offset(
                lx + lensR * 0.96f * cos(hAngle).toFloat(),
                ly + lensR * 0.96f * sin(hAngle).toFloat()
            )
            val hEnd = Offset(
                lx + (lensR * 2.15f) * cos(hAngle).toFloat(),
                ly + (lensR * 2.15f) * sin(hAngle).toFloat()
            )
            drawLine(Color(0x88000000), hStart + Offset(4f, 6f), hEnd + Offset(4f, 6f), strokeWidth = 24f, cap = StrokeCap.Round)
            drawLine(handleColor, hStart, hEnd, strokeWidth = 20f, cap = StrokeCap.Round)
            drawLine(rimColor, hStart, hEnd, strokeWidth = 6f, cap = StrokeCap.Round)

            // Soft aura behind glass
            drawCircle(
                color = (if (isGolden) AntiqueGoldBright else lensTint).copy(alpha = 0.34f + 0.22f * goldT),
                radius = lensR * 1.38f,
                center = Offset(lx, ly)
            )
            // Enchanted glass lens body tinted with cycling color (locks to variantColor!)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        lensTint.copy(alpha = 0.76f),
                        lensTint.copy(alpha = 0.42f)
                    ),
                    center = Offset(lx - lensR * 0.25f, ly - lensR * 0.25f),
                    radius = lensR * 1.25f
                ),
                radius = lensR,
                center = Offset(lx, ly)
            )
            // Glossy curved specular reflection on glass
            drawArc(
                color = Color.White.copy(alpha = 0.72f),
                startAngle = 205f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(lx - lensR * 0.74f, ly - lensR * 0.74f),
                size = Size(lensR * 1.48f, lensR * 1.48f),
                style = Stroke(width = 7f, cap = StrokeCap.Round)
            )
            // Beveled ornate rim (becomes blazing gold!)
            drawCircle(Color(0x88000000), radius = lensR + 4f, center = Offset(lx, ly), style = Stroke(width = 16f))
            drawCircle(rimColor, radius = lensR, center = Offset(lx, ly), style = Stroke(width = 12f))
            drawCircle(Color.White.copy(alpha = 0.65f + 0.3f * goldT), radius = lensR - 5f, center = Offset(lx, ly), style = Stroke(width = 2.6f))
        }

        // Compact floating title & activator avatar (zero long descriptions!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    border = BorderStroke(1.6.dp, AntiqueGoldBright)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Text(
                            text = "BÚSQUEDA COLORIDA",
                            color = AntiqueGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = presentation.activatorName,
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

            // Phase 2: Magic blood lasso launching from activator's hand -> target
            val travelT = ((p - 0.16f) / 0.28f).coerceIn(0f, 1f)
            if (travelT > 0f) {
                val ctrl = Offset(cx, cy - h * 0.10f)
                lassoPath.reset()
                val steps = 28
                val maxStep = (steps * travelT).toInt().coerceAtLeast(1)
                for (i in 0..maxStep) {
                    val u = i.toFloat() / steps
                    val inv = 1f - u
                    val bx = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                    val by = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                    val wave = if (reducedMotion) 0f else sin(u * PI * 4f - p * 16f).toFloat() * 14f * sin(u * PI).toFloat()
                    val px = bx
                    val py = by + wave
                    if (i == 0) lassoPath.moveTo(px, py) else lassoPath.lineTo(px, py)
                }
                // Soft glow + dark blood body + bright pulsing crimson core
                drawPath(lassoPath, ArcaneCrimson.copy(alpha = 0.42f), style = Stroke(width = 22f, cap = StrokeCap.Round))
                drawPath(lassoPath, Color(0xFF8C0D26).copy(alpha = 0.92f), style = Stroke(width = 11f, cap = StrokeCap.Round))
                drawPath(lassoPath, Color(0xFFFF5C77).copy(alpha = 0.95f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))

                // Tip orb while flying
                if (travelT < 0.98f) {
                    val u = travelT
                    val inv = 1f - u
                    val tipX = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                    val tipY = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                    drawCircle(Color(0xFFFFB0BD), radius = 12f, center = Offset(tipX, tipY))
                    drawCircle(ArcaneCrimson, radius = 22f, center = Offset(tipX, tipY), style = Stroke(3.5f))
                }

                // Traveling crimson blood beads flowing activator -> target after link forms
                if (travelT >= 0.95f && !reducedMotion) {
                    for (b in 0..3) {
                        val u = ((p * 2.2f + b * 0.25f) % 1f).coerceIn(0f, 1f)
                        val inv = 1f - u
                        val bx = inv * inv * handStart.x + 2f * inv * u * ctrl.x + u * u * targetHit.x
                        val by = inv * inv * handStart.y + 2f * inv * u * ctrl.y + u * u * targetHit.y
                        val wave = sin(u * PI * 4f - p * 16f).toFloat() * 14f * sin(u * PI).toFloat()
                        drawCircle(Color(0xFFFFD0D8).copy(alpha = 0.95f), radius = 6.5f, center = Offset(bx, by + wave))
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
                Icon(
                    imageVector = skillIconFor(skillMeta.symbolKey),
                    contentDescription = presentation.skillName,
                    tint = AntiqueGoldBright,
                    modifier = Modifier.size(34.dp)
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
