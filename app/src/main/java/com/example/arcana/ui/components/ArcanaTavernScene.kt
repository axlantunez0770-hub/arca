package com.example.arcana.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.arcana.data.GraphicsQuality
import com.example.arcana.data.TurnDirection
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.AntiqueGoldDim
import com.example.ui.theme.ArcaneViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Escenario 2.5D optimizado de posada medieval de fantasía oscura para ARCANA:
 * - Todo el escenario estático (paredes, ventanal lunar, estandarte, chimenea de piedra,
 *   velas, mesa tallada de caoba, vetas, broches y flechas) se almacena en caché con `drawWithCache`
 *   para evitar recomposiciones y asignaciones de `Brush`/`Path` en cada fotograma.
 * - Solo el parpadeo de llamas, el halo de runas y el pulso de dirección se dibujan en una
 *   capa ligera que lee lambdas `() -> Float` dentro de `drawBehind` (0 recomposiciones).
 */
@Composable
fun ArcanaTavernBackdrop(
    tableCenter: Offset,
    tableWidth: Float,
    tableHeight: Float,
    activeColorAccent: Color,
    direction: TurnDirection,
    flamePulseProvider: () -> Float,
    dirPulseProvider: () -> Float,
    isWideScreen: Boolean,
    modifier: Modifier = Modifier
) {
    val quality = LocalGraphicsQuality.current
    // Reusable scratch Path for lightweight animated flame tongues (zero per-frame allocations)
    val flamePath = remember { Path() }
    val emberSeeds = remember {
        listOf(
            Triple(0.84f, 0.14f, 0.0f),
            Triple(0.88f, 0.22f, 1.3f),
            Triple(0.80f, 0.18f, 2.7f),
            Triple(0.11f, 0.78f, 0.8f),
            Triple(0.07f, 0.68f, 2.1f),
            Triple(0.92f, 0.62f, 3.6f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = tableCenter.x
                val cy = tableCenter.y
                val rimThick = (minOf(tableWidth, tableHeight) * 0.085f).coerceIn(18f, 36f)
                val depthLip = (tableHeight * 0.068f).coerceIn(16f, 30f)
                val left = cx - tableWidth / 2f
                val top = cy - tableHeight / 2f
                val rx = tableWidth / 2f
                val ry = tableHeight / 2f
                val inW = (tableWidth - rimThick * 2f).coerceAtLeast(40f)
                val inH = (tableHeight - rimThick * 2f).coerceAtLeast(40f)
                val inLeft = cx - inW / 2f
                val inTop = cy - inH / 2f
                val tableClipPath = Path().apply {
                    addOval(Rect(inLeft, inTop, inLeft + inW, inTop + inH))
                }
                val sealW = inW * 0.62f
                val sealH = inH * 0.64f
                val sealL = cx - sealW / 2f
                val sealT = cy - sealH / 2f
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))

                // Room brushes cached once per size change
                val wallBottom = h * 0.30f
                val roomBgBrush = Brush.verticalGradient(
                    listOf(Color(0xFF1A110E), Color(0xFF211410), Color(0xFF150D0B), Color(0xFF0C0706))
                )
                val wallBrush = Brush.verticalGradient(
                    listOf(Color(0xFF181113), Color(0xFF281913))
                )
                val floorVignetteBrush = Brush.radialGradient(
                    listOf(Color(0xFF281912), Color(0xFF110A08), Color(0xFF060304)),
                    center = Offset(w * 0.5f, h * 0.56f),
                    radius = maxOf(w, h) * 0.66f
                )

                // Window geometry
                val winW = (if (isWideScreen) w * 0.14f else w * 0.19f).coerceIn(58f, 160f)
                val winH = (h * 0.19f).coerceIn(66f, 150f)
                val winX = w * 0.06f
                val winY = h * 0.015f
                val winPath = Path().apply {
                    moveTo(winX, winY + winH)
                    lineTo(winX, winY + winW * 0.48f)
                    quadraticTo(winX, winY, winX + winW * 0.5f, winY)
                    quadraticTo(winX + winW, winY, winX + winW, winY + winW * 0.48f)
                    lineTo(winX + winW, winY + winH)
                    close()
                }
                val winSkyBrush = Brush.verticalGradient(
                    listOf(Color(0xFF1A294D), Color(0xFF2B4370), Color(0xFF121C33)),
                    startY = winY,
                    endY = winY + winH
                )
                val moonC = Offset(winX + winW * 0.62f, winY + winH * 0.30f)
                val moonGlowBrush = Brush.radialGradient(
                    listOf(Color(0x55CFE4FF), Color.Transparent),
                    center = moonC,
                    radius = winW * 0.40f
                )
                val hillsPath = Path().apply {
                    moveTo(winX, winY + winH)
                    lineTo(winX, winY + winH * 0.78f)
                    lineTo(winX + winW * 0.28f, winY + winH * 0.68f)
                    lineTo(winX + winW * 0.56f, winY + winH * 0.77f)
                    lineTo(winX + winW * 0.85f, winY + winH * 0.65f)
                    lineTo(winX + winW, winY + winH * 0.76f)
                    lineTo(winX + winW, winY + winH)
                    close()
                }
                val moonSpillBrush = Brush.radialGradient(
                    listOf(Color(0x246FA2FF), Color.Transparent),
                    center = Offset(winX + winW * 0.5f, winY + winH * 0.8f),
                    radius = w * 0.34f
                )

                // Banner
                val banW = (if (isWideScreen) w * 0.14f else w * 0.22f).coerceIn(66f, 150f)
                val banH = (h * 0.16f).coerceIn(52f, 128f)
                val banX = (w - banW) * 0.5f
                val banPath = Path().apply {
                    moveTo(banX, 0f)
                    lineTo(banX + banW, 0f)
                    lineTo(banX + banW, banH * 0.82f)
                    lineTo(banX + banW * 0.5f, banH)
                    lineTo(banX, banH * 0.82f)
                    close()
                }
                val banBrush = Brush.verticalGradient(listOf(Color(0xFF6B1422), Color(0xFF470B14)))
                val starPath = buildCompassStarPath(Offset(w * 0.5f, banH * 0.44f), banW * 0.24f)

                // Fireplace
                val fpW = (if (isWideScreen) w * 0.17f else w * 0.22f).coerceIn(72f, 180f)
                val fpH = (h * 0.22f).coerceIn(72f, 165f)
                val fpX = w - fpW - w * 0.04f
                val fpY = h * 0.01f
                val boxPad = fpW * 0.16f
                val fireLeft = fpX + boxPad
                val fireW = fpW - boxPad * 2f
                val fireTop = fpY + fpH * 0.34f
                val fireH = fpH * 0.62f

                // Table brushes
                val tableFloorShadow = Brush.radialGradient(
                    listOf(Color(0xE8020102), Color(0x99030203), Color.Transparent),
                    center = Offset(cx, cy + depthLip * 1.15f),
                    radius = maxOf(rx, ry) * 1.16f
                )
                val tableSkirtBrush = Brush.verticalGradient(
                    listOf(Color(0xFF3E2213), Color(0xFF1E0F09), Color(0xFF0E0705)),
                    startY = top + depthLip * 0.5f,
                    endY = top + tableHeight + depthLip
                )
                val tableRimBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFF6B3E22), Color(0xFF3C2012), Color(0xFF5A331C), Color(0xFF2B160C)),
                    start = Offset(left, top),
                    end = Offset(left + tableWidth, top + tableHeight)
                )
                val tableSurfaceBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFF5A3B28), Color(0xFF3B2418), Color(0xFF25150E), Color(0xFF190E0A)),
                    center = Offset(cx, cy - inH * 0.08f),
                    radius = maxOf(inW, inH) * 0.56f
                )
                val activeCenterBloom = Brush.radialGradient(
                    colors = listOf(activeColorAccent.copy(alpha = 0.24f), activeColorAccent.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = maxOf(sealW, sealH) * 0.44f
                )
                val coolTableRefl = Brush.radialGradient(
                    listOf(Color(0x1680B8FF), Color.Transparent),
                    center = Offset(cx - inW * 0.35f, cy - inH * 0.28f),
                    radius = inW * 0.36f
                )

                // Direction arrows now render cleanly in the foreground overlay around the center piles.

                // Pre-baked rim clasp diamond paths
                val runeRx = rx - rimThick * 0.50f
                val runeRy = ry - rimThick * 0.50f
                val claspR = (rimThick * 0.42f).coerceIn(7f, 14f)
                val clasps = (0 until 8).map { k ->
                    val a = k * (PI / 4.0)
                    val gx = cx + runeRx * cos(a).toFloat()
                    val gy = cy + runeRy * sin(a).toFloat()
                    val outer = Path().apply {
                        moveTo(gx, gy - claspR)
                        lineTo(gx + claspR * 0.85f, gy)
                        lineTo(gx, gy + claspR)
                        lineTo(gx - claspR * 0.85f, gy)
                        close()
                    }
                    val inner = Path().apply {
                        moveTo(gx, gy - claspR * 0.48f)
                        lineTo(gx + claspR * 0.40f, gy)
                        lineTo(gx, gy + claspR * 0.48f)
                        lineTo(gx - claspR * 0.40f, gy)
                        close()
                    }
                    outer to inner
                }

                // Pre-computed rune positions
                val runePositions = (0 until 24).filter { it % 3 != 0 }.map { i ->
                    val angle = 2.0 * PI * i / 24.0
                    Triple(i, Offset(cx + runeRx * cos(angle).toFloat(), cy + runeRy * sin(angle).toFloat()), (rimThick * 0.24f).coerceIn(4.5f, 8.5f))
                }

                // Pre-computed static candles
                val candleBases = buildList {
                    add(Triple(Offset(w * 0.045f, h * 0.22f), if (isWideScreen) 1.05f else 0.72f, false))
                    add(Triple(Offset(w * 0.955f, h * 0.34f), if (isWideScreen) 1.15f else 0.78f, true))
                    add(Triple(Offset(w * 0.05f, h * 0.88f), if (isWideScreen) 1.25f else 0.85f, false))
                    if (isWideScreen) add(Triple(Offset(w * 0.085f, h * 0.91f), 0.95f, true))
                }

                onDrawBehind {
                    // 1. Static tavern interior
                    drawRect(brush = roomBgBrush)
                    drawRect(brush = wallBrush, size = Size(w, wallBottom))
                    if (quality != GraphicsQuality.BAJA) {
                        val rowH = (wallBottom / 4f).coerceAtLeast(18f)
                        val bricks = if (isWideScreen) 12 else 7
                        val brickW = w / bricks
                        for (row in 0..4) {
                            val y = row * rowH
                            drawLine(Color(0x28080505), Offset(0f, y), Offset(w, y), 2f)
                            val stagger = if (row % 2 == 0) 0f else brickW * 0.5f
                            for (b in 0..bricks) {
                                val bx = b * brickW + stagger
                                drawLine(Color(0x20080505), Offset(bx, y), Offset(bx, (y + rowH).coerceAtMost(wallBottom)), 1.6f)
                            }
                        }
                    }

                    val pillarW = if (isWideScreen) w * 0.045f else w * 0.04f
                    listOf(0f, w * 0.24f, w * 0.74f, w - pillarW).forEach { px ->
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFF120A08), Color(0xFF2D1B12), Color(0xFF120A08)),
                                startX = px,
                                endX = px + pillarW
                            ),
                            topLeft = Offset(px, 0f),
                            size = Size(pillarW, h * 0.42f)
                        )
                    }

                    // Gothic moonlit window
                    drawPath(winPath, winSkyBrush)
                    drawCircle(moonGlowBrush, radius = winW * 0.40f, center = moonC)
                    drawCircle(Color(0xFFEAF4FF), radius = winW * 0.11f, center = moonC)
                    drawCircle(Color(0xFF1D2E54), radius = winW * 0.095f, center = Offset(moonC.x + winW * 0.05f, moonC.y - winW * 0.02f))
                    drawPath(hillsPath, Color(0xFF0A1021))
                    drawLine(Color(0xFF1D120D), Offset(winX + winW * 0.5f, winY), Offset(winX + winW * 0.5f, winY + winH), 3.5f)
                    drawLine(Color(0xFF1D120D), Offset(winX, winY + winH * 0.54f), Offset(winX + winW, winY + winH * 0.54f), 3.5f)
                    drawPath(winPath, Color(0xFF3E261A), style = Stroke(width = 6f))
                    drawRoundRect(Color(0xFF321E15), Offset(winX - 6f, winY + winH - 2f), Size(winW + 12f, 8f), CornerRadius(3f, 3f))
                    drawCircle(moonSpillBrush, radius = w * 0.34f, center = Offset(winX + winW * 0.5f, winY + winH * 0.8f))

                    // Banner
                    drawPath(banPath, banBrush)
                    drawPath(banPath, AntiqueGold.copy(alpha = 0.55f), style = Stroke(2.5f))
                    drawPath(starPath, AntiqueGold.copy(alpha = 0.65f))
                    drawCircle(AntiqueGold.copy(alpha = 0.65f), radius = banW * 0.24f * 0.56f, center = Offset(w * 0.5f, banH * 0.44f), style = Stroke(1.8f))

                    // Fireplace stone structure & firebox cavity
                    drawRoundRect(Color(0xFF332622), Offset(fpX, fpY + 10f), Size(fpW, fpH), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF4B3022), Offset(fpX - 8f, fpY), Size(fpW + 16f, 14f), CornerRadius(4f, 4f))
                    drawRoundRect(Color(0xFF140907), Offset(fireLeft, fireTop), Size(fireW, fireH), CornerRadius(fireW * 0.42f, fireW * 0.42f))
                    val fby = fireTop + fireH * 0.90f
                    drawRoundRect(Color(0xFF3D1E10), Offset(fireLeft + 6f, fby - 8f), Size(fireW - 12f, 9f), CornerRadius(4f, 4f))

                    // Floor vignette
                    drawRect(floorVignetteBrush, topLeft = Offset(0f, wallBottom), size = Size(w, h - wallBottom))

                    // Static candle saucers & wax pillars
                    candleBases.forEach { (base, scale, _) ->
                        val cw = 11f * scale
                        val ch = 26f * scale
                        drawOval(Color(0xFF7D5B2B), Offset(base.x - cw * 1.4f, base.y - 4f * scale), Size(cw * 2.8f, 9f * scale))
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFFBDA47E), Color(0xFFF6E7C8), Color(0xFFA88E68)),
                                startX = base.x - cw * 0.5f,
                                endX = base.x + cw * 0.5f
                            ),
                            topLeft = Offset(base.x - cw * 0.5f, base.y - ch),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(3f * scale, 3f * scale)
                        )
                    }

                    // Wooden ale mug
                    val mugX = w * 0.93f
                    val mugY = h * 0.88f
                    val mugR = if (isWideScreen) 24f else 15f
                    drawOval(Color(0x99040203), Offset(mugX - mugR * 1.1f, mugY - mugR * 0.3f), Size(mugR * 2.2f, mugR * 1.2f))
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF2F1B12), Color(0xFF5D3A24), Color(0xFF25140D)),
                            startX = mugX - mugR * 0.78f,
                            endX = mugX + mugR * 0.78f
                        ),
                        topLeft = Offset(mugX - mugR * 0.78f, mugY - mugR * 1.45f),
                        size = Size(mugR * 1.56f, mugR * 1.8f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawLine(Color(0xFF8C7355), Offset(mugX - mugR * 0.78f, mugY - mugR * 1.0f), Offset(mugX + mugR * 0.78f, mugY - mugR * 1.0f), 3f)
                    drawLine(Color(0xFF8C7355), Offset(mugX - mugR * 0.78f, mugY - mugR * 0.25f), Offset(mugX + mugR * 0.78f, mugY - mugR * 0.25f), 3f)
                    drawOval(Color(0xFF3A2416), Offset(mugX - mugR * 0.76f, mugY - mugR * 1.62f), Size(mugR * 1.52f, mugR * 0.42f))
                    drawArc(Color(0xFF7B6246), -80f, 160f, false, Offset(mugX + mugR * 0.45f, mugY - mugR * 1.15f), Size(mugR * 0.7f, mugR * 0.9f), style = Stroke(4f))

                    if (isWideScreen) {
                        val bx = w * 0.91f
                        val by = h * 0.20f
                        drawOval(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFF28160E), Color(0xFF543320), Color(0xFF24130C)),
                                startX = bx - 24f,
                                endX = bx + 24f
                            ),
                            topLeft = Offset(bx - 24f, by - 10f),
                            size = Size(48f, 64f)
                        )
                        drawOval(Color(0xFF3C2315), Offset(bx - 21f, by - 14f), Size(42f, 14f))
                        drawLine(Color(0xFF2A2628), Offset(bx - 23f, by + 10f), Offset(bx + 23f, by + 10f), 3.5f)
                        drawLine(Color(0xFF2A2628), Offset(bx - 23f, by + 34f), Offset(bx + 23f, by + 34f), 3.5f)
                    }

                    // 2. Carved dark-mahogany tabletop
                    drawOval(tableFloorShadow, Offset(left - 24f, top + depthLip * 0.45f), Size(tableWidth + 48f, tableHeight + depthLip * 1.6f))
                    drawOval(tableSkirtBrush, Offset(left - 4f, top + depthLip * 0.6f), Size(tableWidth + 8f, tableHeight + depthLip * 0.48f))
                    drawOval(tableRimBrush, Offset(left, top), Size(tableWidth, tableHeight))
                    drawOval(Color(0xFFB38443).copy(alpha = 0.72f), Offset(left + 1.5f, top + 1.5f), Size(tableWidth - 3f, tableHeight - 3f), style = Stroke(2.6f))
                    drawOval(tableSurfaceBrush, Offset(inLeft, inTop), Size(inW, inH))

                    clipPath(tableClipPath) {
                        val plankCount = 9
                        for (p in 1 until plankCount) {
                            val py = inTop + (inH * p / plankCount)
                            drawLine(Color(0x2E0B0503), Offset(inLeft, py), Offset(inLeft + inW, py), 2f)
                            drawLine(Color(0x14A4764D), Offset(inLeft, py + 2f), Offset(inLeft + inW, py + 2f), 1f)
                        }
                        drawCircle(coolTableRefl, radius = inW * 0.36f, center = Offset(cx - inW * 0.35f, cy - inH * 0.28f))
                    }

                    drawOval(Color(0xFF9C723A).copy(alpha = 0.78f), Offset(inLeft, inTop), Size(inW, inH), style = Stroke(2.6f))

                    // Etched runes base layer
                    runePositions.forEach { (i, pt, r) ->
                        drawRuneGlyph(pt, r, i, ArcaneViolet.copy(alpha = 0.62f))
                    }

                    // Bronze rim clasps & amethyst gems
                    clasps.forEach { (outer, inner) ->
                        drawPath(outer, Color(0xFF7D5829))
                        drawPath(outer, AntiqueGoldBright.copy(alpha = 0.82f), style = Stroke(1.6f))
                        drawPath(inner, Color(0xFFB36CFF).copy(alpha = 0.85f))
                    }

                    // Compass-rose seal
                    drawOval(AntiqueGold.copy(alpha = 0.24f), Offset(sealL, sealT), Size(sealW, sealH), style = Stroke(2.0f))
                    drawOval(
                        ArcaneViolet.copy(alpha = 0.28f),
                        Offset(sealL + 10f, sealT + 8f),
                        Size((sealW - 20f).coerceAtLeast(10f), (sealH - 16f).coerceAtLeast(10f)),
                        style = Stroke(1.4f, pathEffect = dashEffect)
                    )
                    drawOval(AntiqueGoldDim.copy(alpha = 0.34f), Offset(sealL + sealW * 0.16f, sealT + sealH * 0.16f), Size(sealW * 0.68f, sealH * 0.68f), style = Stroke(1.5f))
                    for (r in 0 until 8) {
                        val ra = r * (PI / 4.0)
                        val p1 = Offset(cx + sealW * 0.18f * cos(ra).toFloat(), cy + sealH * 0.18f * sin(ra).toFloat())
                        val p2 = Offset(cx + sealW * 0.49f * cos(ra).toFloat(), cy + sealH * 0.49f * sin(ra).toFloat())
                        drawLine(AntiqueGold.copy(alpha = 0.22f), p1, p2, if (r % 2 == 0) 2.2f else 1.2f)
                    }
                    drawOval(activeCenterBloom, Offset(sealL, sealT), Size(sealW, sealH))
                }
            }
            .drawBehind {
                // Ultra-lightweight dynamic layer ONLY (reads pulse lambdas inside draw, 0 recompositions!)
                val w = size.width
                val h = size.height
                val flamePulse = flamePulseProvider()
                val dirPulse = dirPulseProvider()

                // Fireplace animated flames & wall warm bloom
                val fpW = (if (isWideScreen) w * 0.17f else w * 0.22f).coerceIn(72f, 180f)
                val fpH = (h * 0.22f).coerceIn(72f, 165f)
                val fpX = w - fpW - w * 0.04f
                val fpY = h * 0.01f
                val boxPad = fpW * 0.16f
                val fireLeft = fpX + boxPad
                val fireW = fpW - boxPad * 2f
                val fireTop = fpY + fpH * 0.34f
                val fireH = fpH * 0.62f
                val fcx = fireLeft + fireW * 0.5f
                val fby = fireTop + fireH * 0.90f
                val fScale = 0.88f + 0.16f * flamePulse

                if (quality.showAdvancedGlows) {
                    drawCircle(
                        color = Color(0xFFFF7A26).copy(alpha = 0.11f + 0.06f * flamePulse),
                        center = Offset(fpX + fpW * 0.5f, fpY + fpH * 0.72f),
                        radius = w * 0.24f
                    )
                }
                drawFlameTongueReused(flamePath, Offset(fcx - fireW * 0.16f, fby - 4f), fireW * 0.24f, fireH * 0.44f * fScale, Color(0xFFE64815))
                drawFlameTongueReused(flamePath, Offset(fcx + fireW * 0.16f, fby - 4f), fireW * 0.22f, fireH * 0.40f * fScale, Color(0xFFE64815))
                drawFlameTongueReused(flamePath, Offset(fcx, fby - 4f), fireW * 0.32f, fireH * 0.60f * fScale, Color(0xFFFF8C24))
                drawFlameTongueReused(flamePath, Offset(fcx, fby - 2f), fireW * 0.18f, fireH * 0.36f * fScale, Color(0xFFFFE57F))

                // Candle flames & soft warm halos (no per-frame Brush allocation!)
                drawTinyCandleFlame(flamePath, Offset(w * 0.045f, h * 0.22f), if (isWideScreen) 1.05f else 0.72f, flamePulse, quality.showAdvancedGlows)
                drawTinyCandleFlame(flamePath, Offset(w * 0.955f, h * 0.34f), if (isWideScreen) 1.15f else 0.78f, 1f - flamePulse * 0.35f, quality.showAdvancedGlows)
                drawTinyCandleFlame(flamePath, Offset(w * 0.05f, h * 0.88f), if (isWideScreen) 1.25f else 0.85f, flamePulse, quality.showAdvancedGlows)
                if (isWideScreen) {
                    drawTinyCandleFlame(flamePath, Offset(w * 0.085f, h * 0.91f), 0.95f, 0.7f + flamePulse * 0.3f, quality.showAdvancedGlows)
                }

                // Ambient embers scaled by GraphicsQuality (0 on Baja/Media, subtle in Alta, full in Ultra)
                if (quality.showAmbientEmbers) {
                    val emberCount = if (quality == GraphicsQuality.ULTRA) emberSeeds.size else 3
                    for (i in 0 until emberCount) {
                        val (exFrac, eyFrac, phase) = emberSeeds[i]
                        val drift = sin((flamePulse * 2f * PI + phase).toDouble()).toFloat()
                        val ex = w * exFrac + drift * 10f
                        val ey = h * eyFrac - flamePulse * 18f
                        val alpha = (0.28f + 0.30f * ((drift + 1f) * 0.5f)).coerceIn(0f, 0.65f)
                        drawCircle(
                            color = Color(0xFFFFC15E).copy(alpha = alpha),
                            radius = if (quality == GraphicsQuality.ULTRA) 2.8f else 2.1f,
                            center = Offset(ex, ey)
                        )
                    }
                }
            }
    )
}

private fun DrawScope.drawTinyCandleFlame(
    scratch: Path,
    base: Offset,
    scale: Float,
    pulse: Float,
    drawHalos: Boolean
) {
    val cw = 11f * scale
    val ch = 26f * scale
    val flameCenter = Offset(base.x, base.y - ch - 10f * scale)
    if (drawHalos) {
        drawCircle(
            color = Color(0xFFFFB24A).copy(alpha = 0.13f + 0.07f * pulse),
            center = flameCenter,
            radius = 48f * scale
        )
        drawCircle(
            color = Color(0xFFFFE082).copy(alpha = 0.18f + 0.08f * pulse),
            center = flameCenter,
            radius = 22f * scale
        )
    }
    val fH = (16f + 4f * pulse) * scale
    drawFlameTongueReused(scratch, Offset(base.x, base.y - ch - 1f), cw * 0.8f, fH, Color(0xFFFFA73B))
    drawFlameTongueReused(scratch, Offset(base.x, base.y - ch), cw * 0.42f, fH * 0.58f, Color(0xFFFFF8D6))
}

internal fun DrawScope.drawFlameTongue(base: Offset, width: Float, height: Float, color: Color) {
    val path = Path().apply {
        moveTo(base.x, base.y - height)
        quadraticTo(base.x + width * 0.65f, base.y - height * 0.35f, base.x, base.y)
        quadraticTo(base.x - width * 0.65f, base.y - height * 0.35f, base.x, base.y - height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawFlameTongueReused(path: Path, base: Offset, width: Float, height: Float, color: Color) {
    path.reset()
    path.moveTo(base.x, base.y - height)
    path.quadraticTo(base.x + width * 0.65f, base.y - height * 0.35f, base.x, base.y)
    path.quadraticTo(base.x - width * 0.65f, base.y - height * 0.35f, base.x, base.y - height)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawRuneGlyph(center: Offset, r: Float, variant: Int, color: Color) {
    val s = 1.6f
    when (variant % 5) {
        0 -> {
            drawLine(color, Offset(center.x, center.y - r), Offset(center.x, center.y + r), s)
            drawLine(color, Offset(center.x, center.y - r * 0.6f), Offset(center.x + r * 0.7f, center.y), s)
            drawLine(color, Offset(center.x, center.y + r * 0.3f), Offset(center.x - r * 0.65f, center.y - r * 0.3f), s)
        }
        1 -> {
            drawLine(color, Offset(center.x - r * 0.6f, center.y - r), Offset(center.x + r * 0.6f, center.y + r), s)
            drawLine(color, Offset(center.x + r * 0.6f, center.y - r), Offset(center.x - r * 0.6f, center.y + r), s)
        }
        2 -> {
            drawLine(color, Offset(center.x, center.y - r), Offset(center.x + r * 0.7f, center.y + r * 0.8f), s)
            drawLine(color, Offset(center.x, center.y - r), Offset(center.x - r * 0.7f, center.y + r * 0.8f), s)
            drawLine(color, Offset(center.x - r * 0.45f, center.y + r * 0.1f), Offset(center.x + r * 0.45f, center.y + r * 0.1f), s)
        }
        3 -> {
            drawLine(color, Offset(center.x - r * 0.5f, center.y - r), Offset(center.x + r * 0.5f, center.y - r), s)
            drawLine(color, Offset(center.x, center.y - r), Offset(center.x, center.y + r), s)
            drawLine(color, Offset(center.x - r * 0.5f, center.y), Offset(center.x + r * 0.5f, center.y + r * 0.8f), s)
        }
        else -> {
            val path = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r * 0.65f, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r * 0.65f, center.y)
                close()
            }
            drawPath(path, color, style = Stroke(s))
        }
    }
}

private fun buildCompassStarPath(center: Offset, r: Float): Path = Path().apply {
    for (i in 0 until 8) {
        val rad = (i * PI / 4.0) - PI / 2.0
        val dist = if (i % 2 == 0) r else r * 0.36f
        val x = center.x + dist * cos(rad).toFloat()
        val y = center.y + dist * sin(rad).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
