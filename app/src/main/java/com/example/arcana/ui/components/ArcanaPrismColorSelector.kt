package com.example.arcana.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.audio.ArcanaSkillAudio
import com.example.arcana.data.CardColor
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.cardColorAccent
import com.example.ui.theme.cardColorPair
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Artefacto mágico 3D estándar para TODA selección de color en ARCANA:
 * - Prisma octogonal facetado flotante con 4 gemas biseladas luminosas (Rojo, Azul, Verde, Amarillo).
 * - Flotación suave, destellos orbitales y respuesta táctil inmediata en cada faceta.
 * - Al seleccionar un color, ese color inunda toda la reliquia mientras los otros 3 se atenúan.
 * - Opcionalmente transforma visualmente una carta negra comodín al color elegido.
 * - Incluye secuencia sonora de 5 etapas vía ArcanaSkillAudio.
 */
@Composable
fun ArcanaPrismColorSelector(
    onSelect: (CardColor) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 236.dp,
    initialSelected: CardColor? = null,
    disabledColor: CardColor? = null,
    isForbiddenMode: Boolean = false,
    showTransformingCard: Boolean = false,
    confirmDelayMs: Long = 520L,
    skillAudio: ArcanaSkillAudio? = null,
    testTagPrefix: String = "prism_color"
) {
    var chosenColor by remember(initialSelected) { mutableStateOf(initialSelected) }
    var confirming by remember { mutableStateOf(false) }
    val floodAnim = remember { Animatable(if (initialSelected != null) 1f else 0f) }
    val pulseAnim = remember { Animatable(0f) }

    val inf = rememberInfiniteTransition(label = "prism_idle")
    val floatPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "prism_float"
    )
    val orbitAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "prism_orbit"
    )

    LaunchedEffect(Unit) {
        skillAudio?.playPrismAppear()
    }

    LaunchedEffect(chosenColor, confirming) {
        val c = chosenColor ?: return@LaunchedEffect
        if (confirming) {
            skillAudio?.playPrismSelect(c)
            floodAnim.snapTo(0f)
            pulseAnim.snapTo(0f)
            floodAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            skillAudio?.playPrismTransform(c)
            pulseAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            skillAudio?.playPrismConfirm(c)
            if (confirmDelayMs > 280L) delay(confirmDelayMs - 280L)
            onSelect(c)
            confirming = false
        } else {
            floodAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
    }

    // Quadrant mapping: Top-Left Rojo, Top-Right Azul, Bottom-Right Amarillo, Bottom-Left Verde
    val segments = remember {
        listOf(
            Triple(CardColor.ROJO, 180f, "Rojo"),
            Triple(CardColor.AZUL, 270f, "Azul"),
            Triple(CardColor.AMARILLO, 0f, "Amarillo"),
            Triple(CardColor.VERDE, 90f, "Verde")
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .testTag("${testTagPrefix}_wheel")
                .graphicsLayer {
                    translationY = sin(floatPhase) * 6f
                    rotationY = cos(floatPhase) * 4.5f
                    rotationX = sin(floatPhase * 0.7f) * 3.5f
                }
                .semantics {
                    contentDescription = if (isForbiddenMode) {
                        "Prisma selector de color prohibido"
                    } else {
                        "Prisma mágico selector de color"
                    }
                }
                .pointerInput(confirming, disabledColor) {
                    if (confirming) return@pointerInput
                    detectTapGestures { offset ->
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        if (hypot(dx, dy) < minOf(cx, cy) * 0.16f) return@detectTapGestures
                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        if (deg < 0f) deg += 360f
                        val picked = when {
                            deg in 180f..270f -> CardColor.ROJO
                            deg >= 270f -> CardColor.AZUL
                            deg < 90f -> CardColor.AMARILLO
                            else -> CardColor.VERDE
                        }
                        if (picked == disabledColor) return@detectTapGestures
                        if (chosenColor != picked || confirmDelayMs > 0L) {
                            chosenColor = picked
                            if (confirmDelayMs > 0L) {
                                confirming = true
                            } else {
                                skillAudio?.playPrismSelect(picked)
                                onSelect(picked)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val outerR = minOf(cx, cy) * 0.86f
                val innerR = outerR * 0.34f
                val flood = floodAnim.value
                val pulse = pulseAnim.value
                val sel = chosenColor

                // Ambient glowing halo tinted by chosen color or warm arcane gold
                val haloColor = if (sel != null) cardColorAccent(sel) else AntiqueGoldBright
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloColor.copy(alpha = 0.28f + flood * 0.26f),
                            haloColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = outerR * 1.18f
                    ),
                    radius = outerR * 1.18f,
                    center = Offset(cx, cy)
                )

                // Dark metallic pedestal shadow for genuine floating depth
                drawOval(
                    color = Color(0x99030106),
                    topLeft = Offset(cx - outerR * 0.72f, cy + outerR * 0.78f),
                    size = Size(outerR * 1.44f, outerR * 0.26f)
                )

                // Faceted outer gold bezel octagon
                val octPath = Path()
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45.0) - 22.5)
                    val px = cx + (outerR + 8f) * cos(a).toFloat()
                    val py = cy + (outerR + 8f) * sin(a).toFloat()
                    if (i == 0) octPath.moveTo(px, py) else octPath.lineTo(px, py)
                }
                octPath.close()
                drawPath(
                    path = octPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF4B3517), Color(0xFFFFE7A3), Color(0xFF7D531B)),
                        start = Offset(cx - outerR, cy - outerR),
                        end = Offset(cx + outerR, cy + outerR)
                    )
                )
                drawPath(
                    path = octPath,
                    color = Color(0xFF1A1024),
                    style = Stroke(width = 3.5f)
                )

                // 4 beveled crystal prism facets
                segments.forEach { (color, startDeg, _) ->
                    val isDisabled = color == disabledColor
                    val isSel = sel == color && !isDisabled
                    val hasSelection = sel != null
                    val baseBg = if (isDisabled) Color(0xFF28242E) else cardColorPair(color).first
                    val accent = if (isDisabled) Color(0xFF5D5766) else cardColorAccent(color)
                    val dimFactor = when {
                        isDisabled -> 0.42f
                        hasSelection && !isSel -> 1f - 0.62f * flood
                        else -> 1f
                    }
                    val drawStart = startDeg + 4.5f
                    val drawSweep = 81f
                    val segOuterR = if (isSel) outerR * (1.0f + 0.05f * flood) else outerR * (1f - 0.03f * flood)

                    val midRad = Math.toRadians((startDeg + 45f).toDouble())
                    val gStart = Offset(
                        cx + cos(midRad).toFloat() * innerR,
                        cy + sin(midRad).toFloat() * innerR
                    )
                    val gEnd = Offset(
                        cx + cos(midRad).toFloat() * segOuterR,
                        cy + sin(midRad).toFloat() * segOuterR
                    )

                    val fillTop = lerp(baseBg, accent, if (isSel) 0.55f * flood else 0.18f)
                    val fillBot = lerp(Color(0xFF110C16), baseBg, 0.72f)
                    val topLeft = Offset(cx - segOuterR, cy - segOuterR)
                    val arcSize = Size(segOuterR * 2f, segOuterR * 2f)

                    // Beveled crystal body using thick radial arc ring
                    val ringStroke = (segOuterR - innerR).coerceAtLeast(12f)
                    val ringR = innerR + ringStroke / 2f
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                fillTop.copy(alpha = dimFactor),
                                fillBot.copy(alpha = dimFactor)
                            ),
                            start = gStart,
                            end = gEnd
                        ),
                        startAngle = drawStart,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = Offset(cx - ringR, cy - ringR),
                        size = Size(ringR * 2f, ringR * 2f),
                        style = Stroke(width = ringStroke, cap = StrokeCap.Butt)
                    )

                    // Outer luminous edge facet
                    drawArc(
                        color = (if (isSel) Color.White else accent).copy(alpha = if (isSel) 0.95f else 0.55f * dimFactor),
                        startAngle = drawStart + 1f,
                        sweepAngle = drawSweep - 2f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = if (isSel) 4.5f else 2.2f)
                    )

                    // Glossy internal crystal highlight ridge
                    val specR = innerR + ringStroke * 0.72f
                    drawArc(
                        color = Color.White.copy(alpha = if (isSel) 0.52f else 0.24f * dimFactor),
                        startAngle = drawStart + 12f,
                        sweepAngle = drawSweep - 24f,
                        useCenter = false,
                        topLeft = Offset(cx - specR, cy - specR),
                        size = Size(specR * 2f, specR * 2f),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )

                    // Forbidden X glyph if Color Prohibido mode or disabled current active color
                    if (isDisabled || (isForbiddenMode && (isSel || !hasSelection))) {
                        val iconPos = Offset(
                            cx + cos(midRad).toFloat() * (innerR + ringStroke * 0.52f),
                            cy + sin(midRad).toFloat() * (innerR + ringStroke * 0.52f)
                        )
                        val xr = ringStroke * 0.16f
                        if (isDisabled) {
                            drawCircle(
                                color = Color(0xFFCAC2D4).copy(alpha = 0.72f),
                                radius = xr * 1.35f,
                                center = iconPos,
                                style = Stroke(width = 3.2f)
                            )
                            drawLine(
                                color = Color(0xFFCAC2D4).copy(alpha = 0.72f),
                                start = Offset(iconPos.x - xr * 0.95f, iconPos.y + xr * 0.95f),
                                end = Offset(iconPos.x + xr * 0.95f, iconPos.y - xr * 0.95f),
                                strokeWidth = 3.2f,
                                cap = StrokeCap.Round
                            )
                        } else {
                            drawLine(
                                color = Color.White.copy(alpha = if (isSel) 0.92f else 0.28f),
                                start = Offset(iconPos.x - xr, iconPos.y - xr),
                                end = Offset(iconPos.x + xr, iconPos.y + xr),
                                strokeWidth = if (isSel) 4f else 2f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color.White.copy(alpha = if (isSel) 0.92f else 0.28f),
                                start = Offset(iconPos.x + xr, iconPos.y - xr),
                                end = Offset(iconPos.x - xr, iconPos.y + xr),
                                strokeWidth = if (isSel) 4f else 2f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Expanding confirmation shockwave around the relic
                if (pulse > 0.01f && sel != null) {
                    drawCircle(
                        color = cardColorAccent(sel).copy(alpha = (1f - pulse) * 0.90f),
                        radius = outerR * (0.95f + pulse * 0.35f),
                        center = Offset(cx, cy),
                        style = Stroke(width = (1f - pulse) * 8f + 1.5f)
                    )
                }

                // Orbiting arcane sparkles
                val sparkCount = 8
                for (i in 0 until sparkCount) {
                    val a = Math.toRadians((orbitAngle + i * (360.0 / sparkCount)))
                    val sr = outerR * (0.98f + 0.08f * sin(floatPhase + i))
                    val sp = Offset(cx + sr * cos(a).toFloat(), cy + sr * sin(a).toFloat())
                    val col = if (sel != null) cardColorAccent(sel) else AntiqueGoldBright
                    drawCircle(col.copy(alpha = 0.72f), radius = if (i % 2 == 0) 3.6f else 2.2f, center = sp)
                }

                // Central floating crystal core (floods with selected color!)
                val coreColor = if (sel != null) lerp(Color(0xFF1D1429), cardColorAccent(sel), flood) else Color(0xFF1E132B)
                drawCircle(color = Color(0xCC06030A), radius = innerR + 4f, center = Offset(cx, cy))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lerp(Color(0xFFFFF5D4), Color.White, if (sel != null) 0.35f else 0f),
                            coreColor,
                            Color(0xFF0E0914)
                        ),
                        center = Offset(cx - innerR * 0.22f, cy - innerR * 0.22f),
                        radius = innerR * 1.15f
                    ),
                    radius = innerR * (0.96f + pulse * 0.08f),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (sel != null) Color.White.copy(alpha = 0.9f) else AntiqueGoldBright,
                    radius = innerR * 0.96f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3.2f)
                )

                // Transforming wild card miniature inside the core when showTransformingCard == true
                if (showTransformingCard) {
                    val cw = innerR * 0.92f
                    val ch = innerR * 1.28f
                    val cardTint = if (sel != null) lerp(Color(0xFF1B1922), cardColorPair(sel).first, flood) else Color(0xFF1B1922)
                    withTransform({
                        translate(left = cx, top = cy)
                        rotate(degrees = (1f - flood) * -8f + pulse * 8f, pivot = Offset.Zero)
                    }) {
                        drawRoundRect(
                            color = Color(0xAA000000),
                            topLeft = Offset(-cw / 2f + 2f, -ch / 2f + 3f),
                            size = Size(cw, ch),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = cardTint,
                            topLeft = Offset(-cw / 2f, -ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = if (sel != null) cardColorAccent(sel) else AntiqueGoldBright,
                            topLeft = Offset(-cw / 2f, -ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                            style = Stroke(width = 2.4f)
                        )
                    }
                } else {
                    // Inner diamond star sigil
                    val dr = innerR * 0.42f
                    val sigil = Path().apply {
                        moveTo(cx, cy - dr)
                        lineTo(cx + dr * 0.7f, cy)
                        lineTo(cx, cy + dr)
                        lineTo(cx - dr * 0.7f, cy)
                        close()
                    }
                    drawPath(sigil, if (isForbiddenMode) ArcaneCrimson else Color.White.copy(alpha = 0.88f))
                }
            }
        }

        // Minimal, crisp color-label legend directly beneath the floating prism (no rectangular buttons!)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(CardColor.ROJO, CardColor.AZUL, CardColor.VERDE, CardColor.AMARILLO).forEach { c ->
                val isDisabled = c == disabledColor
                val active = chosenColor == c && !isDisabled
                Surface(
                    color = when {
                        isDisabled -> Color(0x881A1720)
                        active -> cardColorPair(c).first
                        else -> Color(0xAA17111F)
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.graphicsLayer {
                        alpha = when {
                            isDisabled -> 0.45f
                            chosenColor == null || active -> 1f
                            else -> 0.42f
                        }
                    }
                ) {
                    Text(
                        text = if (isDisabled) "${c.label} ✕" else c.label,
                        color = when {
                            isDisabled -> MutedAsh
                            active -> Color.White
                            else -> ParchmentText.copy(alpha = 0.85f)
                        },
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(0.dp))
    }
}
