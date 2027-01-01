package com.example.arcana.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.Player
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcaneCrimson
import com.example.ui.theme.ParchmentText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Revólver tridimensional oscuro de ARCANA renderizado directamente sobre la mesa:
 * - Geometría metálica volumétrica en acero pavonado, nogal tallado y detalles de latón antiguo.
 * - Tambor estriado con apertura lateral real (`drumOpenFraction`), inserción estilizada de la carga
 *   única (`chargeInsertProgress`) sin revelar jamás su recámara final, y giro físico (`cylinderSpinDeg`).
 * - Destello especular controlado (`sheenProgress`), martillo articulado (`hammerPull`), sombra de
 *   contacto real que se separa al levantarse (`liftAmount`), retroceso, fogonazo no gráfico y humo.
 * - Sin flechas ni ruletas de balas/casquillos.
 */
@Composable
internal fun TableRevolver3D(
    modifier: Modifier = Modifier,
    cylinderSpinDeg: Float,
    drumOpenFraction: Float = 0f,
    chargeInsertProgress: Float = 0f,
    spinArcAlpha: Float = 0f,
    sheenProgress: Float = -1f,
    hammerPull: Float = 0f,
    muzzleFlashAlpha: Float = 0f,
    smokeProgress: Float = 0f,
    recoilDeg: Float = 0f,
    recoilOffsetX: Float = 0f,
    liftAmount: Float = 0f,
    yawTiltDeg: Float = 0f,
    pitchTiltDeg: Float = 0f,
    flipHorizontal: Boolean = false,
    highQuality: Boolean = true
) {
    val openT = drumOpenFraction.coerceIn(0f, 1f)
    val liftT = liftAmount.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier.graphicsLayer {
            rotationZ = recoilDeg
            rotationY = yawTiltDeg
            rotationX = pitchTiltDeg
            translationX = recoilOffsetX
            translationY = -liftT * 10f * density
            scaleX = if (flipHorizontal) -1f else 1f
            cameraDistance = 14f * density
        }
    ) {
        val w = size.width
        val h = size.height
        val s = minOf(w / 340f, h / 190f)
        val ox = (w - 340f * s) * 0.5f
        val oy = (h - 190f * s) * 0.5f

        translate(left = ox, top = oy) {
            // 0) Grounded tabletop ambient-occlusion shadow (separates & softens when lifted off oak table)
            val shadowDropY = (14f + liftT * 22f) * s
            val shadowSpread = 1f + liftT * 0.22f
            val shadowAlpha = (0.72f - liftT * 0.28f).coerceIn(0.28f, 0.72f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent),
                    center = Offset(172f * s, 146f * s + shadowDropY * 0.45f),
                    radius = 142f * s * shadowSpread
                ),
                topLeft = Offset(30f * s - liftT * 14f * s, 128f * s + shadowDropY * 0.3f),
                size = Size(284f * s * shadowSpread, 34f * s * shadowSpread)
            )

            // 1) Dark engraved walnut grip with antique-brass pommel & medallion
            val gripPath = Path().apply {
                moveTo(96f * s, 76f * s)
                cubicTo(72f * s, 82f * s, 44f * s, 122f * s, 38f * s, 152f * s)
                lineTo(74f * s, 157f * s)
                cubicTo(88f * s, 134f * s, 105f * s, 110f * s, 120f * s, 101f * s)
                close()
            }
            drawPath(
                path = gripPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF704026), Color(0xFF3E1E10), Color(0xFF1D0C06)),
                    start = Offset(44f * s, 80f * s),
                    end = Offset(104f * s, 157f * s)
                )
            )
            // Carved diamond checkering
            if (highQuality) {
                for (k in 0..4) {
                    val t = k * 8.5f * s
                    drawLine(
                        color = Color(0x55120804),
                        start = Offset(54f * s + t * 0.44f, 108f * s + t * 0.90f),
                        end = Offset(82f * s + t * 0.24f, 100f * s + t * 0.90f),
                        strokeWidth = 1.4f * s
                    )
                    drawLine(
                        color = Color(0x337E4D30),
                        start = Offset(58f * s + t * 0.42f, 100f * s + t * 0.90f),
                        end = Offset(78f * s + t * 0.26f, 120f * s + t * 0.65f),
                        strokeWidth = 1.1f * s
                    )
                }
            }
            // Brass grip cap at bottom edge
            drawLine(
                color = AntiqueGold.copy(alpha = 0.78f),
                start = Offset(40f * s, 151f * s),
                end = Offset(73f * s, 156f * s),
                strokeWidth = 3.2f * s,
                cap = StrokeCap.Round
            )
            drawPath(gripPath, color = Color(0xFF120804), style = Stroke(width = 2.1f * s, join = StrokeJoin.Round))
            // Brass medallion inlay
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AntiqueGoldBright, Color(0xFF7D581F), Color(0xFF3E290C)),
                    center = Offset(72f * s, 118f * s),
                    radius = 7.5f * s
                ),
                radius = 6.5f * s,
                center = Offset(72f * s, 118f * s)
            )
            drawCircle(Color(0xFF281808), radius = 2.4f * s, center = Offset(72f * s, 118f * s))

            // 2) Articulated spur hammer (pulls back smoothly with hammerPull 0..1)
            val hammerPivot = Offset(104f * s, 62f * s)
            rotate(degrees = -hammerPull * 42f, pivot = hammerPivot) {
                val hammerPath = Path().apply {
                    moveTo(96f * s, 68f * s)
                    lineTo(89f * s, 38f * s)
                    lineTo(72f * s, 33f * s)
                    lineTo(78f * s, 46f * s)
                    lineTo(109f * s, 64f * s)
                    close()
                }
                drawPath(
                    path = hammerPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFB4BCCB), Color(0xFF474B57), Color(0xFF1D1E26)),
                        start = Offset(74f * s, 32f * s),
                        end = Offset(109f * s, 66f * s)
                    )
                )
                drawPath(hammerPath, color = Color(0xFF101116), style = Stroke(width = 1.8f * s, join = StrokeJoin.Round))
            }

            // 3) Forged trigger guard & curved brass trigger
            val guardPath = Path().apply {
                moveTo(118f * s, 100f * s)
                cubicTo(114f * s, 128f * s, 160f * s, 130f * s, 164f * s, 98f * s)
            }
            drawPath(
                path = guardPath,
                color = Color(0xFF565C6B),
                style = Stroke(width = 4.5f * s, cap = StrokeCap.Round)
            )
            val triggerPullX = (1f - hammerPull) * 4.5f * s
            val triggerPath = Path().apply {
                moveTo(140f * s, 98f * s)
                quadraticTo(131f * s - triggerPullX, 112f * s, 137f * s - triggerPullX, 120f * s)
            }
            drawPath(
                path = triggerPath,
                color = AntiqueGoldBright.copy(alpha = 0.88f),
                style = Stroke(width = 3.4f * s, cap = StrokeCap.Round)
            )

            // 4) Blued-steel octagonal barrel with under-barrel ejector shroud
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF727786), Color(0xFF2B2E37), Color(0xFF111218)),
                    startY = 69f * s,
                    endY = 83f * s
                ),
                topLeft = Offset(180f * s, 69f * s),
                size = Size(110f * s, 14f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFABB2C2),
                        Color(0xFF535867),
                        Color(0xFF1B1D26),
                        Color(0xFF393C49)
                    ),
                    startY = 40f * s,
                    endY = 69f * s
                ),
                topLeft = Offset(176f * s, 40f * s),
                size = Size(134f * s, 29f * s),
                cornerRadius = CornerRadius(4.5f * s, 4.5f * s)
            )
            // Engraved bevel highlight & antique gold barrel filigree
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(184f * s, 45f * s),
                end = Offset(302f * s, 45f * s),
                strokeWidth = 1.6f * s,
                cap = StrokeCap.Round
            )
            drawLine(
                color = AntiqueGoldBright.copy(alpha = 0.70f),
                start = Offset(188f * s, 54f * s),
                end = Offset(294f * s, 54f * s),
                strokeWidth = 1.6f * s,
                cap = StrokeCap.Round
            )
            // Sculpted front blade sight
            val sight = Path().apply {
                moveTo(292f * s, 40f * s)
                lineTo(304f * s, 27f * s)
                lineTo(307f * s, 40f * s)
                close()
            }
            drawPath(sight, color = AntiqueGoldBright)
            // Dark recessed muzzle bore
            drawRoundRect(
                color = Color(0xFF07070B),
                topLeft = Offset(305f * s, 44f * s),
                size = Size(6.5f * s, 21f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
            )

            // 5) Forged receiver frame + open cylinder crane cavity
            val framePath = Path().apply {
                moveTo(94f * s, 72f * s)
                lineTo(107f * s, 40f * s)
                lineTo(182f * s, 40f * s)
                lineTo(182f * s, 98f * s)
                lineTo(104f * s, 100f * s)
                close()
            }
            drawPath(
                path = framePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF838998), Color(0xFF3E424E), Color(0xFF1A1B23)),
                    startY = 40f * s,
                    endY = 100f * s
                )
            )
            // Recessed dark cutout inside frame visible when cylinder swings open
            if (openT > 0.05f) {
                drawRoundRect(
                    color = Color(0xFF0A080C).copy(alpha = (openT * 0.92f).coerceIn(0f, 0.92f)),
                    topLeft = Offset(115f * s, 46f * s),
                    size = Size(58f * s, 45f * s),
                    cornerRadius = CornerRadius(6f * s, 6f * s)
                )
                // Articulated yoke crane bar connecting bottom frame to swung cylinder
                drawLine(
                    color = Color(0xFF7B8191),
                    start = Offset(174f * s, 92f * s),
                    end = Offset(164f * s + openT * 12f * s, 96f * s + openT * 28f * s),
                    strokeWidth = 6f * s,
                    cap = StrokeCap.Round
                )
            }
            drawPath(framePath, color = Color(0xFF101116), style = Stroke(width = 2.0f * s, join = StrokeJoin.Round))

            // 6) Spinning 3D fluted steel cylinder (swings outward smoothly on openT!)
            val cylLeft = 114f * s + openT * 8f * s
            val cylTop = 45f * s + openT * 28f * s
            val cylW = 60f * s * (1f - openT * 0.14f)
            val cylH = 47f * s

            if (openT > 0.12f) {
                // Show angled rear cylinder face (dark metallic ring — never marks the loaded slot!)
                val faceCx = cylLeft + cylW * 0.5f
                val faceCy = cylTop + cylH * 0.5f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF767B8A), Color(0xFF2B2D36), Color(0xFF14151B)),
                        center = Offset(faceCx - 5f * s, faceCy - 5f * s),
                        radius = 30f * s
                    ),
                    topLeft = Offset(cylLeft - 2f * s, cylTop - 4f * s),
                    size = Size(cylW + 4f * s, cylH + 8f * s)
                )
                drawOval(
                    color = AntiqueGold.copy(alpha = 0.72f),
                    topLeft = Offset(cylLeft - 2f * s, cylTop - 4f * s),
                    size = Size(cylW + 4f * s, cylH + 8f * s),
                    style = Stroke(width = 1.8f * s)
                )
                // Dark neutral chamber recesses (identical — ZERO leak!)
                for (i in 0 until 8) {
                    val a = (-90.0 + i * 45.0 + cylinderSpinDeg) * PI / 180.0
                    val hx = faceCx + (cos(a) * cylW * 0.29f).toFloat()
                    val hy = faceCy + (sin(a) * cylH * 0.34f).toFloat()
                    drawCircle(color = Color(0xFF0A080C), radius = 4.6f * s, center = Offset(hx, hy))
                    drawCircle(
                        color = Color(0xFF5D5964),
                        radius = 4.6f * s,
                        center = Offset(hx, hy),
                        style = Stroke(width = 1.0f * s)
                    )
                }
                // Stylized single glowing brass/arcane charge sliding into the open cylinder (no index leaked)
                if (chargeInsertProgress in 0.01f..0.99f) {
                    val ins = FastOutSlowInEasing.transform(chargeInsertProgress)
                    val bx = faceCx - 46f * s * (1f - ins)
                    val by = faceCy + 34f * s * (1f - ins)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFF0C2), AntiqueGoldBright, ArcaneCrimson.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(bx, by),
                            radius = 18f * s
                        ),
                        radius = 18f * s,
                        center = Offset(bx, by)
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(AntiqueGoldBright, Color(0xFF9C6E24)),
                            start = Offset(bx - 10f * s, by - 5f * s),
                            end = Offset(bx + 10f * s, by + 5f * s)
                        ),
                        topLeft = Offset(bx - 10f * s, by - 5f * s),
                        size = Size(20f * s, 10f * s),
                        cornerRadius = CornerRadius(4f * s, 4f * s)
                    )
                }
            } else {
                // Closed heavy fluted gunmetal cylinder body
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFC2C7D6),
                            Color(0xFF606576),
                            Color(0xFF1F212B),
                            Color(0xFF474B5A)
                        ),
                        startY = cylTop,
                        endY = cylTop + cylH
                    ),
                    topLeft = Offset(cylLeft, cylTop),
                    size = Size(cylW, cylH),
                    cornerRadius = CornerRadius(7f * s, 7f * s)
                )
                // Cylindrical foreshortened flute channels smoothly rotating via sin depth curve
                val normPhase = ((cylinderSpinDeg % 360f) + 360f) % 360f
                for (k in 0..3) {
                    val theta = ((normPhase / 90f) + k) * (PI / 2.0)
                    val depth = sin(theta).toFloat() // -1..1
                    val normalizedY = (0.5f + 0.44f * cos(theta).toFloat()).coerceIn(0.06f, 0.94f)
                    if (depth > -0.15f) {
                        val fy = cylTop + normalizedY * cylH
                        val vis = ((depth + 0.15f) / 1.15f).coerceIn(0f, 1f)
                        drawLine(
                            color = Color(0xFF0B0C12).copy(alpha = 0.62f * vis),
                            start = Offset(cylLeft + 6f * s, fy),
                            end = Offset(cylLeft + cylW - 6f * s, fy),
                            strokeWidth = 4.2f * s * (0.55f + 0.45f * vis),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = AntiqueGoldBright.copy(alpha = 0.28f * vis),
                            start = Offset(cylLeft + 6f * s, fy - 2.3f * s),
                            end = Offset(cylLeft + cylW - 6f * s, fy - 2.3f * s),
                            strokeWidth = 1.2f * s,
                            cap = StrokeCap.Round
                        )
                    }
                }
                drawRoundRect(
                    color = AntiqueGold.copy(alpha = 0.68f),
                    topLeft = Offset(cylLeft, cylTop),
                    size = Size(cylW, cylH),
                    cornerRadius = CornerRadius(7f * s, 7f * s),
                    style = Stroke(width = 1.7f * s)
                )
            }

            // Brass receiver hinge rivets
            drawCircle(AntiqueGoldBright.copy(alpha = 0.85f), 2.5f * s, Offset(108f * s, 77f * s))
            drawCircle(AntiqueGoldBright.copy(alpha = 0.85f), 2.5f * s, Offset(175f * s, 86f * s))

            // 7) Subtle dark-fantasy sweeping spin energy arc when hand/force spins the drum
            if (spinArcAlpha > 0.02f) {
                val arcCenter = Offset(cylLeft + cylW * 0.5f, cylTop + cylH * 0.5f)
                val arcR = 40f * s
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            AntiqueGoldBright.copy(alpha = 0.72f * spinArcAlpha),
                            Color.White.copy(alpha = 0.48f * spinArcAlpha),
                            Color.Transparent
                        ),
                        center = arcCenter
                    ),
                    startAngle = cylinderSpinDeg * 1.4f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(arcCenter.x - arcR, arcCenter.y - arcR * 0.78f),
                    size = Size(arcR * 2f, arcR * 1.56f),
                    style = Stroke(width = 4.2f * s, cap = StrokeCap.Round)
                )
            }

            // 8) Controlled metallic specular sheen sweep across barrel & frame
            if (sheenProgress in 0f..1f && highQuality) {
                val sx = (85f + sheenProgress * 225f) * s
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                        startY = 36f * s,
                        endY = 98f * s
                    ),
                    start = Offset(sx, 36f * s),
                    end = Offset(sx - 24f * s, 98f * s),
                    strokeWidth = 10f * s,
                    cap = StrokeCap.Round
                )
            }

            // 9) Stylized non-graphic muzzle flash & billowing smoke plume on loaded shot
            if (muzzleFlashAlpha > 0.01f) {
                val mx = 310f * s
                val my = 54f * s
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF6CF).copy(alpha = muzzleFlashAlpha),
                            Color(0xFFFF9633).copy(alpha = muzzleFlashAlpha * 0.80f),
                            ArcaneCrimson.copy(alpha = muzzleFlashAlpha * 0.48f),
                            Color.Transparent
                        ),
                        center = Offset(mx, my),
                        radius = 56f * s
                    ),
                    radius = 56f * s,
                    center = Offset(mx, my)
                )
                val flare = Path().apply {
                    moveTo(mx, my - 26f * s)
                    lineTo(mx + 9f * s, my - 6f * s)
                    lineTo(mx + 48f * s, my)
                    lineTo(mx + 9f * s, my + 6f * s)
                    lineTo(mx, my + 26f * s)
                    lineTo(mx - 4f * s, my)
                    close()
                }
                drawPath(flare, color = Color(0xFFFFFAE0).copy(alpha = muzzleFlashAlpha))
            }
            if (smokeProgress > 0.01f) {
                val smokeCount = if (highQuality) 4 else 2
                val alphaSmoke = ((1f - smokeProgress) * 0.62f).coerceIn(0f, 0.62f)
                for (i in 0 until smokeCount) {
                    val sx = (310f + smokeProgress * (24f + i * 12f)) * s
                    val sy = (49f - smokeProgress * (16f + i * 13f)) * s
                    val sr = (10f + smokeProgress * (14f + i * 5.5f)) * s
                    drawCircle(
                        color = Color(0xFFC5BCCB).copy(alpha = alphaSmoke * (1f - i * 0.16f)),
                        radius = sr,
                        center = Offset(sx, sy)
                    )
                }
            }
        }
    }
}

/**
 * Retrato auténtico del participante (con su skin/modelo/colores exactos de la partida,
 * tanto humanos como bots) rodeado por un aura roja cinematográfica cuando le corresponde
 * disparar. Jamás usa flechas indicadoras ni sustituye skins por avatares genéricos.
 */
@Composable
internal fun RouletteAuraParticipant(
    player: Player,
    seatIndex: Int,
    avatarSize: Dp,
    isActive: Boolean,
    isRelief: Boolean = false,
    isImpact: Boolean = false,
    reducedMotion: Boolean = false,
    showName: Boolean = true,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "rr_aura_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reducedMotion) 1400 else 780, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rr_aura_scale"
    )
    val emberPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rr_ember"
    )

    val auraColor = when {
        isImpact -> Color(0xFFFF3855)
        isRelief -> Color(0xFF56E3B8)
        isActive -> ArcaneCrimson
        else -> Color.Transparent
    }
    val ringColor = when {
        isImpact -> Color(0xFFFF6E84)
        isRelief -> Color(0xFF7CF2C4)
        isActive -> Color(0xFFFF4D6D)
        else -> Color(0x664D3E36)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(avatarSize + 28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isActive || isRelief || isImpact) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxR = size.minDimension * 0.50f
                    val glowStrength = if (isImpact) 0.92f else if (reducedMotion) 0.55f else 0.42f + 0.34f * pulse

                    // Ambient red/relief floor halo radiating directly behind the character skin
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                auraColor.copy(alpha = glowStrength * 0.72f),
                                auraColor.copy(alpha = glowStrength * 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = maxR * (0.94f + (if (reducedMotion) 0f else 0.08f * pulse))
                        ),
                        radius = maxR,
                        center = Offset(cx, cy)
                    )
                    // Subtle crisp outer ring
                    drawCircle(
                        color = ringColor.copy(alpha = (glowStrength * 0.95f).coerceIn(0f, 1f)),
                        radius = maxR * 0.80f,
                        center = Offset(cx, cy),
                        style = Stroke(width = if (isImpact) 3.6f else 2.4f)
                    )
                    // Controlled floating ember sparks (capped at 5 for stable FPS on Android!)
                    if (!reducedMotion && (isActive || isImpact)) {
                        for (i in 0 until 5) {
                            val phase = (emberPhase + i * 0.2f) % 1f
                            val ang = (-160.0 + i * 35.0) * PI / 180.0
                            val px = cx + (cos(ang) * maxR * 0.68f).toFloat()
                            val py = cy + maxR * 0.45f - phase * maxR * 1.15f
                            val eAlpha = (sin(phase * PI).toFloat() * 0.88f).coerceIn(0f, 0.88f)
                            drawCircle(
                                color = Color(0xFFFF96A8).copy(alpha = eAlpha),
                                radius = (2.2f + (i % 2) * 1.2f),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(
                        width = if (isActive || isRelief || isImpact) 2.2.dp else 1.2.dp,
                        color = ringColor,
                        shape = CircleShape
                    )
                    .padding(2.dp)
            ) {
                TavernMiniAvatar(
                    relSeatIndex = seatIndex,
                    size = avatarSize,
                    highlighted = isActive || isImpact,
                    characterId = player.characterId
                )
            }
        }

        if (showName) {
            Surface(
                color = if (isActive || isImpact) Color(0xE02A0912) else Color(0xB8110B0E),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(
                    width = if (isActive || isImpact) 1.1.dp else 0.7.dp,
                    color = if (isActive || isRelief || isImpact) ringColor.copy(alpha = 0.85f) else Color(0x445D4E45)
                )
            ) {
                Text(
                    text = player.name,
                    color = if (isActive || isImpact) ParchmentText else ParchmentText.copy(alpha = 0.78f),
                    fontSize = if (isActive || isImpact) 10.5.sp else 9.5.sp,
                    fontWeight = if (isActive || isImpact) FontWeight.ExtraBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Plano enfocado de turno e interacción física entre el personaje activo y el revólver 3D:
 * - Usa exclusivamente la skin auténtica del jugador actual.
 * - Anima la toma del revólver desde el centro hacia la posición del tirador.
 * - Ejecuta la pausa de tensión con el martillo amartillado, y luego alivio (vacío) o
 *   impacto estilizado no gráfico (fogonazo, humo, onda carmesí y retroceso).
 */
@Composable
internal fun RouletteTurnPickupStage(
    shooter: Player,
    shooterSeatIdx: Int,
    cylinderSpinDeg: Float,
    hammerPull: Float,
    isResolving: Boolean,
    isResult: Boolean,
    isHit: Boolean,
    muzzleFlashAlpha: Float,
    smokeProgress: Float,
    recoilDeg: Float,
    recoilOffsetX: Float,
    statusSubtitle: String,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    // Smooth pickup glide: revolver physically rises from tabletop center into the shooter's zone
    val pickupProgress by animateFloatAsState(
        targetValue = when {
            isResolving -> 1f
            isResult && isHit -> 0.92f
            isResult && !isHit -> 0.18f
            else -> 0.50f
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 220 else 500, easing = FastOutSlowInEasing),
        label = "rr_pickup_glide"
    )
    val actorScale by animateFloatAsState(
        targetValue = when {
            isResult && isHit -> 0.94f
            isResult && !isHit -> 1.04f
            isResolving -> 1.06f
            else -> 1.0f
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 180 else 360),
        label = "rr_actor_react"
    )
    val accent = when {
        isResult && isHit -> ArcaneCrimson
        isResult && !isHit -> Color(0xFF56E3B8)
        else -> Color(0xFFFF4D6D)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        when {
                            isResult && isHit -> Color(0xD94C0D1A)
                            isResult && !isHit -> Color(0xCC0D2E27)
                            isResolving -> Color(0xCC2C0F16)
                            else -> Color(0xB8211216)
                        },
                        Color(0xD90A0508)
                    ),
                    radius = 580f
                )
            )
            .border(1.3.dp, accent.copy(alpha = 0.62f), RoundedCornerShape(22.dp))
    ) {
        // Stylized crimson impact shockwave ring (non-graphic)
        if (isResult && isHit && !reducedMotion && smokeProgress > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = 36f + smokeProgress * size.maxDimension * 0.65f
                val a = ((1f - smokeProgress) * 0.68f).coerceIn(0f, 0.68f)
                drawCircle(
                    color = Color(0xFFFF4D6D).copy(alpha = a),
                    radius = r,
                    center = Offset(size.width * 0.56f, size.height * 0.45f),
                    style = Stroke(width = 6f * (1f - smokeProgress * 0.6f))
                )
            }
        }

        // Authentic shooter character with pulsing red aura (NO arrows!)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp, bottom = 18.dp)
                .graphicsLayer {
                    scaleX = actorScale
                    scaleY = actorScale
                    translationX = if (isResult && isHit) -6f * density else 0f
                }
        ) {
            RouletteAuraParticipant(
                player = shooter,
                seatIndex = shooterSeatIdx,
                avatarSize = 78.dp,
                isActive = true,
                isRelief = isResult && !isHit,
                isImpact = isResult && isHit,
                reducedMotion = reducedMotion,
                showName = true
            )
        }

        // 3D dark-steel revolver gliding physically between table rest and shooter frame
        TableRevolver3D(
            cylinderSpinDeg = cylinderSpinDeg,
            hammerPull = hammerPull,
            muzzleFlashAlpha = muzzleFlashAlpha,
            smokeProgress = smokeProgress,
            recoilDeg = recoilDeg,
            recoilOffsetX = recoilOffsetX,
            liftAmount = pickupProgress,
            yawTiltDeg = (1f - pickupProgress) * -12f,
            pitchTiltDeg = (1f - pickupProgress) * 8f,
            flipHorizontal = true,
            highQuality = !reducedMotion,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp, bottom = 12.dp)
                .width(226.dp)
                .height(128.dp)
                .graphicsLayer {
                    translationX = (1f - pickupProgress) * 38f * density
                    translationY = (1f - pickupProgress) * 20f * density
                    rotationZ = (1f - pickupProgress) * 9f - (if (isResolving) 5f else 0f)
                }
        )

        // Concise bottom tension/result bar anchored cleanly without obstructing character
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xA6080407))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = statusSubtitle,
                color = if (isResult) accent else ParchmentText.copy(alpha = 0.92f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
