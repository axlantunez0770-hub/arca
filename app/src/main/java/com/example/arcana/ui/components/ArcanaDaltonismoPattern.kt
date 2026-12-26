package com.example.arcana.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.CardColor
import com.example.arcana.data.SkillId
import com.example.arcana.data.SkillPresentationState
import com.example.ui.theme.AntiqueGoldBright
import kotlin.math.*

/**
 * Propaga globalmente si «Daltonismo Global» está activo para que TODAS las cartas
 * de color (en mano, descarte, robo o transferencias) compartan exactamente el mismo
 * patrón de pintura mezclada sin alterar su color lógico ni afectar cartas negras.
 */
val LocalDaltonismoGlobalActive = compositionLocalOf { false }

/**
 * Textura única compartida de pintura orgánica mezclada (Rojo, Azul, Amarillo y Verde).
 * Se sintetiza una sola vez mediante domain-warping trigonométrico ligero en memoria
 * para cero asignaciones por cuadro y consistencia absoluta entre cinemática y cartas.
 */
object ArcanaDaltonismoPattern {
    private const val SIZE = 256

    private val redRgb = floatArrayOf(214f, 44f, 62f)
    private val blueRgb = floatArrayOf(34f, 108f, 224f)
    private val yellowRgb = floatArrayOf(238f, 192f, 42f)
    private val greenRgb = floatArrayOf(38f, 174f, 92f)
    private val darkVeilRgb = floatArrayOf(18f, 13f, 28f)

    val bitmap: ImageBitmap by lazy {
        val pixels = IntArray(SIZE * SIZE)
        for (y in 0 until SIZE) {
            val ny = (y.toFloat() / SIZE.toFloat()) * 2f - 1f
            for (x in 0 until SIZE) {
                val nx = (x.toFloat() / SIZE.toFloat()) * 2f - 1f

                // Domain warping simulating stirred liquid acrylic paint
                val dist = sqrt(nx * nx + ny * ny)
                val swirlAngle = dist * 4.2f
                val sx = nx * cos(swirlAngle) - ny * sin(swirlAngle)
                val sy = nx * sin(swirlAngle) + ny * cos(swirlAngle)

                val wx = sx + 0.48f * sin(sy * 3.1f + 0.7f * cos(sx * 2.4f)) + 0.19f * cos((sx + sy) * 5.2f)
                val wy = sy + 0.46f * cos(sx * 2.9f - 0.6f * sin(sy * 2.7f)) + 0.18f * sin((sx - sy) * 4.9f)

                val ridgeA = sin(wx * 2.8f + wy * 1.9f + 0.8f * sin(wy * 4.2f))
                val ridgeB = cos(wy * 3.2f - wx * 2.1f + 0.7f * cos(wx * 3.8f))
                val streak = sin((wx * wx - wy * wy) * 3.4f + wx * 3.1f)

                // Organic uneven weights (NOT 4 pie slices, NOT a flat linear gradient)
                var wR = (0.55f + 0.70f * ridgeA + 0.30f * streak).coerceAtLeast(0.02f).pow(1.7f)
                var wB = (0.52f - 0.68f * ridgeA + 0.36f * ridgeB).coerceAtLeast(0.02f).pow(1.7f)
                var wY = (0.50f + 0.66f * ridgeB - 0.34f * streak).coerceAtLeast(0.02f).pow(1.7f)
                var wG = (0.52f - 0.62f * ridgeB + 0.42f * sin((wx + wy) * 3.6f)).coerceAtLeast(0.02f).pow(1.7f)

                // Add subtle marbled overlap so adjacent pigments blend into murky/vivid streaks
                val sum = wR + wB + wY + wG
                wR /= sum
                wB /= sum
                wY /= sum
                wG /= sum

                val marbleRibbon = (0.5f + 0.5f * sin(wx * 6.0f - wy * 5.0f + ridgeA * 2.4f)).pow(3.2f)
                var r = redRgb[0] * wR + blueRgb[0] * wB + yellowRgb[0] * wY + greenRgb[0] * wG
                var g = redRgb[1] * wR + blueRgb[1] * wB + yellowRgb[1] * wY + greenRgb[1] * wG
                var b = redRgb[2] * wR + blueRgb[2] * wB + yellowRgb[2] * wY + greenRgb[2] * wG

                // Slight dark-fantasy depth so white/ivory numbers & symbols stay ultra-legible
                val darkMix = (0.28f + 0.16f * (1f - marbleRibbon) + (dist * 0.12f).coerceAtMost(0.18f)).coerceIn(0.22f, 0.58f)
                val highlight = marbleRibbon * 18f
                r = (r * (1f - darkMix) + darkVeilRgb[0] * darkMix + highlight).coerceIn(0f, 255f)
                g = (g * (1f - darkMix) + darkVeilRgb[1] * darkMix + highlight).coerceIn(0f, 255f)
                b = (b * (1f - darkMix) + darkVeilRgb[2] * darkMix + highlight).coerceIn(0f, 255f)

                pixels[y * SIZE + x] = (0xFF shl 24) or
                    (r.toInt() shl 16) or
                    (g.toInt() shl 8) or
                    b.toInt()
            }
        }
        Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/**
 * Cinemática dedicada de activación para «Daltonismo Global»:
 * 1) 0.00–0.22: Surge el círculo dividido en los 4 colores oficiales (Rojo, Azul, Amarillo, Verde).
 * 2) 0.22–0.58: Acelera su rotación progresivamente mientras lenguas de pintura convergen hacia el interior.
 * 3) 0.58–0.85: Los 4 pigmentos se funden orgánicamente revelando EXACTAMENTE el patrón compartido.
 * 4) 0.85–1.00: Pulso de propagación sutil hacia toda la mesa.
 */
@Composable
fun DaltonismoGlobalShowcaseOverlay(
    presentation: SkillPresentationState,
    progressProvider: () -> Float,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sharedTex = remember { ArcanaDaltonismoPattern.bitmap }
    val circleClip = remember { Path() }
    val swirlRibbon = remember { Path() }
    val segColors = remember {
        listOf(
            Color(0xFFD92E42), // Rojo
            Color(0xFF236EE0), // Azul
            Color(0xFFEBC330), // Amarillo
            Color(0xFF26A85A)  // Verde
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progressProvider().coerceIn(0f, 1f)
            val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
            val fadeOut = ((1f - p) / 0.14f).coerceIn(0f, 1f)
            val alpha = fadeIn * fadeOut
            if (alpha <= 0.01f) return@Canvas

            val cx = size.width * 0.5f
            val cy = size.height * 0.44f
            val baseR = (minOf(size.width, size.height) * 0.17f).coerceIn(58f, 118f)

            // Soft vignette behind the color ritual
            drawRect(Color(0x9606040A).copy(alpha = 0.58f * alpha))

            // Expanding pigment ripple when the mix completes
            if (p > 0.62f) {
                val wave = ((p - 0.62f) / 0.38f).coerceIn(0f, 1f)
                drawCircle(
                    color = AntiqueGoldBright.copy(alpha = (1f - wave) * 0.65f * alpha),
                    radius = baseR * (1.05f + wave * 2.2f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (1f - wave) * 6f + 1.5f)
                )
            }

            // Accelerated non-linear spin angle
            val spinPhase = ((p - 0.08f) / 0.64f).coerceIn(0f, 1f)
            val spinDeg = if (reducedMotion) {
                p * 180f
            } else {
                // Smooth cubic acceleration into intense swirl
                (spinPhase * spinPhase * (3f - 2f * spinPhase) * 980f) + p * 260f
            }

            // Scale pop on appearance and settle
            val scale = when {
                p < 0.18f -> 0.55f + (p / 0.18f) * 0.48f
                p > 0.80f -> 1.03f - ((p - 0.80f) / 0.20f) * 0.10f
                else -> 1.03f + sin(p * PI * 4f).toFloat() * 0.03f
            }
            val radius = baseR * scale

            // Ambient prism halo
            drawCircle(
                color = Color(0xFF9C72E8).copy(alpha = 0.22f * alpha),
                radius = radius * 1.40f,
                center = Offset(cx, cy)
            )

            // Mix transition progress (0 = distinct 4 segments, 1 = fully mixed shared texture)
            val mixT = ((p - 0.40f) / 0.32f).coerceIn(0f, 1f)
            val smoothMix = mixT * mixT * (3f - 2f * mixT)

            circleClip.reset()
            circleClip.addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - radius,
                    top = cy - radius,
                    right = cx + radius,
                    bottom = cy + radius
                )
            )

            clipPath(circleClip) {
                // Phase A & B: Four rotating color quadrants gradually dissolving
                val segAlpha = (1f - smoothMix * 0.92f) * alpha
                if (segAlpha > 0.01f) {
                    rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
                        val boxTopLeft = Offset(cx - radius, cy - radius)
                        val boxSize = Size(radius * 2f, radius * 2f)
                        segColors.forEachIndexed { idx, col ->
                            drawArc(
                                color = col.copy(alpha = segAlpha),
                                startAngle = idx * 90f,
                                sweepAngle = 90.5f,
                                useCenter = true,
                                topLeft = boxTopLeft,
                                size = boxSize
                            )
                        }
                        // Organic curving paint tongues dragging colors into adjacent sectors while spinning
                        if (!reducedMotion && p > 0.18f) {
                            val tendrilAmt = ((p - 0.18f) / 0.36f).coerceIn(0f, 1f)
                            segColors.forEachIndexed { idx, col ->
                                val baseAng = (idx * 90f) * (PI / 180.0)
                                val rMid = radius * (0.42f + 0.14f * tendrilAmt)
                                val startPt = Offset(
                                    cx + (cos(baseAng) * radius * 0.85f).toFloat(),
                                    cy + (sin(baseAng) * radius * 0.85f).toFloat()
                                )
                                val ctrlPt = Offset(
                                    cx + (cos(baseAng + 0.95 * tendrilAmt) * rMid).toFloat(),
                                    cy + (sin(baseAng + 0.95 * tendrilAmt) * rMid).toFloat()
                                )
                                val endPt = Offset(
                                    cx + (cos(baseAng + 1.85 * tendrilAmt) * radius * 0.25f).toFloat(),
                                    cy + (sin(baseAng + 1.85 * tendrilAmt) * radius * 0.25f).toFloat()
                                )
                                swirlRibbon.reset()
                                swirlRibbon.moveTo(startPt.x, startPt.y)
                                swirlRibbon.quadraticTo(ctrlPt.x, ctrlPt.y, endPt.x, endPt.y)
                                drawPath(
                                    path = swirlRibbon,
                                    color = col.copy(alpha = 0.88f * tendrilAmt * segAlpha),
                                    style = Stroke(width = radius * 0.34f * tendrilAmt + 4f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }

                // Phase C: Shared organic mixed-paint texture fading and settling smoothly into view
                if (smoothMix > 0.01f) {
                    val texRot = if (reducedMotion) 0f else (1f - smoothMix) * 145f
                    rotate(degrees = texRot, pivot = Offset(cx, cy)) {
                        drawImage(
                            image = sharedTex,
                            dstOffset = IntOffset((cx - radius * 1.15f).roundToInt(), (cy - radius * 1.15f).roundToInt()),
                            dstSize = IntSize((radius * 2.30f).roundToInt(), (radius * 2.30f).roundToInt()),
                            alpha = smoothMix * alpha
                        )
                    }
                }
            }

            // Antique gold ritual rim + 4 subtle outer ticks while spinning
            drawCircle(
                color = AntiqueGoldBright.copy(alpha = 0.92f * alpha),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 4.5f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.38f * alpha),
                radius = radius - 6f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )

            // Discreet paint sparks orbiting outward during the swirl
            if (!reducedMotion && p in 0.25f..0.90f) {
                val sparkT = ((p - 0.25f) / 0.65f).coerceIn(0f, 1f)
                for (i in 0 until 8) {
                    val ang = spinDeg * 0.02 + i * (PI / 4.0)
                    val sr = radius * (1.06f + sparkT * 0.28f + 0.06f * sin(sparkT * PI * 3f + i).toFloat())
                    val pt = Offset(cx + (cos(ang) * sr).toFloat(), cy + (sin(ang) * sr).toFloat())
                    drawCircle(
                        color = segColors[i % segColors.size].copy(alpha = (1f - sparkT * 0.7f) * 0.75f * alpha),
                        radius = 4f + (1f - sparkT) * 3f,
                        center = pt
                    )
                }
            }
        }

        // Compact dark-fantasy skill banner positioned neatly above center
        Surface(
            color = Color(0xEE181120),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, AntiqueGoldBright.copy(alpha = 0.85f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp)
                .widthIn(max = 360.dp)
                .graphicsLayer {
                    val p = progressProvider().coerceIn(0f, 1f)
                    alpha = (p / 0.14f).coerceIn(0f, 1f) * ((1f - p) / 0.16f).coerceIn(0f, 1f)
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArcanaSkillEmblem(skillId = SkillId.DALTONISMO_GLOBAL, size = 26.dp)
                Text(
                    text = "DALTONISMO GLOBAL · ${presentation.activatorName}",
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
