package com.example.arcana.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.arcana.data.ArcanaCharacter
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.ui.components.drawArcanaCharacter
import kotlin.math.cos
import kotlin.math.sin

/**
 * Carga diferida de ilustraciones con Coil 2 (segura en Compose Preview / Robolectric).
 * Aplica recorte configurable (p. ej. `imageCropZoom = 1.24f` para eliminar bordes claros de láminas)
 * y velo de tinta desaturado para integrar la imagen en la estética manga oscura.
 */
@Composable
fun StoryAsyncArtwork(
    resId: Int?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cropZoom: Float = 1.0f,
    tintAlpha: Float = 0.28f
) {
    val isPreview = LocalInspectionMode.current
    Box(modifier = modifier.clipToBounds().background(StoryPalette.InkBlack)) {
        if (resId != null) {
            val scaleMod = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = cropZoom
                    scaleY = cropZoom
                }
            if (isPreview) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = scaleMod
                )
            } else {
                AsyncImage(
                    model = resId,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = scaleMod
                )
            }
        }
        // Velo de tinta sombrío para bajar saturación y dar profundidad de novela gráfica
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            StoryPalette.InkBlack.copy(alpha = tintAlpha + 0.14f),
                            Color.Transparent,
                            StoryPalette.InkBlack.copy(alpha = tintAlpha + 0.38f)
                        )
                    )
                )
        )
    }
}

/**
 * Retrato desaturado y sombrío para tarjetas de Combatientes y expedientes.
 */
@Composable
fun StoryCharacterPortrait(
    character: ArcanaCharacter,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    closeup: Boolean = false
) {
    val mutedAccent = StoryPalette.mutedAccentFor(character.dimension)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        StoryPalette.desaturateForManga(character.deep, 0.65f).copy(alpha = 0.90f),
                        StoryPalette.InkBlack
                    )
                )
            )
            .border(
                width = if (highlighted) 1.5.dp else 0.75.dp,
                color = if (highlighted) StoryPalette.AntiqueBrass else mutedAccent.copy(alpha = 0.48f),
                shape = RoundedCornerShape(6.dp)
            )
            .clipToBounds()
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val charH = if (closeup) size.height * 1.45f else size.height * 0.86f
            val baseY = if (closeup) size.height * 1.65f else size.height * 0.96f
            drawArcanaCharacter(
                character = character,
                cx = size.width * 0.5f,
                baseY = baseY,
                charH = charH,
                idlePhase = 0.22f
            )
            // Velo desaturado + viñeta lateral de manga
            drawRect(
                color = StoryPalette.InkBlack.copy(alpha = 0.24f)
            )
            drawMangaHatching(alpha = 0.08f, stepPx = 14f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, StoryPalette.InkBlack.copy(alpha = 0.72f)),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.maxDimension * 0.72f
                )
            )
        }
    }
}

/**
 * Viñeta completa de manga: combina composición artística, bordes de tinta,
 * etiquetas discretas de fase de combate, onomatopeyas y globos progresivos.
 */
@Composable
fun StoryMangaPanelCard(
    panel: StoryPanel,
    visibleSpeechCount: Int,
    modifier: Modifier = Modifier
) {
    val primaryChar = remember(panel.characterId) { panel.characterId?.let { ArcanaCharacters.byId(it) } }
    val secondaryChar = remember(panel.secondaryCharacterId) { panel.secondaryCharacterId?.let { ArcanaCharacters.byId(it) } }
    val accent = StoryPalette.mutedAccentFor(panel.accentDimension ?: primaryChar?.dimension)
    val (bgTop, bgBottom) = StoryPalette.moodAtmosphere(panel.mood)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(StoryPalette.GutterInk)
            .border(1.2.dp, StoryPalette.FrameBorder, RoundedCornerShape(2.dp))
            .clipToBounds()
    ) {
        // 1) Capa de arte base (imagen generada lazy o composición procedural manga)
        if (panel.imageRes != null) {
            StoryAsyncArtwork(
                resId = panel.imageRes,
                contentDescription = panel.sfxLabel ?: panel.stageTag ?: "Viñeta de ARCANA",
                cropZoom = panel.imageCropZoom,
                tintAlpha = when (panel.focus) {
                    PanelFocus.BLACK_CARD_ART -> 0.16f
                    PanelFocus.LANDSCAPE_RUINS -> 0.22f
                    else -> 0.30f
                },
                modifier = Modifier.matchParentSize()
            )
        }

        // 2) Capa de tinta / personaje / detalles dramáticos
        Canvas(modifier = Modifier.matchParentSize()) {
            if (panel.imageRes == null) {
                drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBottom)))
            }
            when (panel.focus) {
                PanelFocus.EYES_CLOSEUP -> {
                    primaryChar?.let {
                        drawRect(color = StoryPalette.InkBlack.copy(alpha = 0.25f))
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.5f,
                            baseY = size.height * 2.15f,
                            charH = size.height * 2.05f,
                            idlePhase = 0.3f
                        )
                    }
                    // Barras negras cinematográficas arriba y abajo (formato ojos manga)
                    val barH = size.height * 0.16f
                    drawRect(color = StoryPalette.InkBlack, size = Size(size.width, barH))
                    drawRect(
                        color = StoryPalette.InkBlack,
                        topLeft = Offset(0f, size.height - barH),
                        size = Size(size.width, barH)
                    )
                    drawSpeedLines(accent.copy(alpha = 0.16f), horizontal = true)
                }
                PanelFocus.CHARACTER_BUST -> {
                    drawMangaHatching(alpha = 0.10f, stepPx = 12f)
                    primaryChar?.let {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.44f),
                                radius = size.minDimension * 0.65f
                            ),
                            radius = size.minDimension * 0.65f,
                            center = Offset(size.width * 0.5f, size.height * 0.44f)
                        )
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.52f,
                            baseY = size.height * 1.15f,
                            charH = size.height * 1.05f,
                            idlePhase = 0.2f
                        )
                    }
                }
                PanelFocus.DUAL_STANDOFF -> {
                    drawMangaHatching(alpha = 0.08f, stepPx = 14f)
                    primaryChar?.let {
                        clipRect(left = 0f, top = 0f, right = size.width * 0.52f, bottom = size.height) {
                            drawArcanaCharacter(
                                character = it,
                                cx = size.width * 0.26f,
                                baseY = size.height * 1.08f,
                                charH = size.height * 0.96f,
                                idlePhase = 0.15f
                            )
                        }
                    }
                    secondaryChar?.let {
                        clipRect(left = size.width * 0.48f, top = 0f, right = size.width, bottom = size.height) {
                            drawArcanaCharacter(
                                character = it,
                                cx = size.width * 0.74f,
                                baseY = size.height * 1.08f,
                                charH = size.height * 0.96f,
                                idlePhase = 0.55f
                            )
                        }
                    }
                    // Corte diagonal de tinta entre ambos duelistas
                    drawLine(
                        color = StoryPalette.InkBlack,
                        start = Offset(size.width * 0.54f, 0f),
                        end = Offset(size.width * 0.46f, size.height),
                        strokeWidth = 10f
                    )
                    drawLine(
                        color = StoryPalette.BonePaper.copy(alpha = 0.42f),
                        start = Offset(size.width * 0.54f, 0f),
                        end = Offset(size.width * 0.46f, size.height),
                        strokeWidth = 1.6f
                    )
                }
                PanelFocus.COMBAT_IMPACT -> {
                    drawRadialImpactLines(accent.copy(alpha = 0.24f))
                    primaryChar?.let {
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.34f,
                            baseY = size.height * 1.02f,
                            charH = size.height * 0.92f,
                            idlePhase = 0.65f
                        )
                    }
                    secondaryChar?.let {
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.70f,
                            baseY = size.height * 1.02f,
                            charH = size.height * 0.88f,
                            idlePhase = 0.25f
                        )
                    }
                    // Destello diagonal seco (sin neón)
                    drawLine(
                        color = StoryPalette.BonePaper.copy(alpha = 0.72f),
                        start = Offset(size.width * 0.12f, size.height * 0.85f),
                        end = Offset(size.width * 0.88f, size.height * 0.15f),
                        strokeWidth = 4f
                    )
                    drawLine(
                        color = accent.copy(alpha = 0.55f),
                        start = Offset(size.width * 0.10f, size.height * 0.88f),
                        end = Offset(size.width * 0.90f, size.height * 0.12f),
                        strokeWidth = 12f
                    )
                }
                PanelFocus.CRACKING_SEAL -> {
                    drawCrackingSigil(accent, center = Offset(size.width * 0.5f, size.height * 0.48f))
                }
                PanelFocus.CHAINS_DETAIL -> {
                    drawBrokenChains(accent.copy(alpha = 0.65f))
                }
                PanelFocus.SIGNAL_SCREEN -> {
                    drawTerminalScanlines(accent)
                }
                PanelFocus.WEAPON_DETAIL -> {
                    drawWeaponSlashDetail(accent)
                }
                PanelFocus.HAND_SEAL -> {
                    drawGlyphSeal(accent, center = Offset(size.width * 0.5f, size.height * 0.48f))
                    primaryChar?.let {
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.76f,
                            baseY = size.height * 1.12f,
                            charH = size.height * 0.90f,
                            idlePhase = 0.4f
                        )
                    }
                }
                PanelFocus.SHADOW_SILHOUETTE -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(StoryPalette.AshParchment.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.40f),
                            radius = size.minDimension * 0.62f
                        ),
                        radius = size.minDimension * 0.62f,
                        center = Offset(size.width * 0.5f, size.height * 0.40f)
                    )
                    primaryChar?.let {
                        drawArcanaCharacter(
                            character = it,
                            cx = size.width * 0.5f,
                            baseY = size.height * 1.05f,
                            charH = size.height * 0.92f,
                            idlePhase = 0.1f
                        )
                    }
                    drawRect(color = StoryPalette.InkBlack.copy(alpha = 0.52f))
                    drawAshParticles(count = 16, seed = 41)
                }
                PanelFocus.ASH_FALL -> {
                    drawMangaHatching(alpha = 0.06f, stepPx = 18f)
                    drawAshParticles(count = 32, seed = 109)
                }
                PanelFocus.SILENT_FRAME -> {
                    drawRect(color = StoryPalette.InkBlack.copy(alpha = 0.68f))
                    drawAshParticles(count = 10, seed = 7)
                }
                PanelFocus.LANDSCAPE_RUINS, PanelFocus.BLACK_CARD_ART -> {
                    drawMangaHatching(alpha = 0.04f, stepPx = 16f)
                }
            }

            // Sombra inferior para asegurar legibilidad absoluta del texto sobre la viñeta
            drawRect(
                brush = Brush.verticalGradient(
                    0f to StoryPalette.InkBlack.copy(alpha = 0.18f),
                    0.50f to Color.Transparent,
                    1f to StoryPalette.InkBlack.copy(alpha = 0.86f)
                )
            )
            // Doble trazo fino de tinta de novela gráfica
            drawRect(
                color = StoryPalette.InkBlack.copy(alpha = 0.90f),
                style = Stroke(width = 4f)
            )
        }

        // 3) Etiqueta superior discreta (fase de combate o lugar)
        if (!panel.stageTag.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .background(StoryPalette.InkBlack.copy(alpha = 0.84f), RoundedCornerShape(2.dp))
                    .border(0.75.dp, StoryPalette.AntiqueBrassMuted, RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = panel.stageTag.uppercase(),
                    color = StoryPalette.AntiqueBrass,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
            }
        }

        // 4) Onomatopeya / SFX impreso estilo manga
        if (!panel.sfxLabel.isNullOrBlank()) {
            Text(
                text = panel.sfxLabel,
                color = StoryPalette.BonePaper.copy(alpha = 0.58f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                letterSpacing = 2.6.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 5) Diálogos / Cartuchos de narración con aparición progresiva
        if (panel.speeches.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                panel.speeches.take(visibleSpeechCount).forEachIndexed { idx, speech ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 }
                    ) {
                        StorySpeechBubble(
                            speech = speech,
                            accentColor = accent,
                            modifier = Modifier.align(
                                if (speech.alignEnd) Alignment.End else Alignment.Start
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StorySpeechBubble(
    speech: StorySpeech,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val speakerName = remember(speech.speakerId, speech.speakerLabel) {
        speech.speakerLabel ?: speech.speakerId?.let { ArcanaCharacters.byId(it)?.defaultName }
    }
    when (speech.style) {
        SpeechStyle.NARRATOR -> {
            Column(
                modifier = modifier
                    .fillMaxWidth(0.94f)
                    .background(StoryPalette.NarratorBg.copy(alpha = 0.94f), RoundedCornerShape(2.dp))
                    .border(0.9.dp, StoryPalette.NarratorBorder, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = speech.text,
                    color = StoryPalette.BonePaper,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    fontStyle = FontStyle.Italic
                )
            }
        }
        SpeechStyle.DOCUMENT -> {
            Column(
                modifier = modifier
                    .fillMaxWidth(0.94f)
                    .background(StoryPalette.DocumentBg.copy(alpha = 0.95f), RoundedCornerShape(2.dp))
                    .border(0.9.dp, StoryPalette.DocumentBorder, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                speakerName?.let {
                    Text(
                        text = it.uppercase(),
                        color = StoryPalette.SteelTeal,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Text(
                    text = speech.text,
                    color = StoryPalette.DocumentInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        SpeechStyle.WHISPER -> {
            Column(
                modifier = modifier
                    .widthIn(max = 290.dp)
                    .background(StoryPalette.WhisperBg.copy(alpha = 0.90f), RoundedCornerShape(10.dp))
                    .border(0.75.dp, StoryPalette.FrameBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                speakerName?.let {
                    Text(
                        text = it.uppercase(),
                        color = StoryPalette.SlateText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = speech.text,
                    color = StoryPalette.WhisperInk,
                    fontSize = 12.5.sp,
                    lineHeight = 17.5.sp,
                    fontStyle = FontStyle.Italic
                )
            }
        }
        SpeechStyle.THOUGHT -> {
            Column(
                modifier = modifier
                    .widthIn(max = 290.dp)
                    .background(StoryPalette.PanelElevated.copy(alpha = 0.90f), RoundedCornerShape(12.dp))
                    .border(0.75.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                speakerName?.let {
                    Text(
                        text = "$it ·",
                        color = accentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
                Text(
                    text = speech.text,
                    color = StoryPalette.AshParchment,
                    fontSize = 12.5.sp,
                    lineHeight = 17.5.sp,
                    fontStyle = FontStyle.Italic
                )
            }
        }
        SpeechStyle.EMPHASIS -> {
            Column(
                modifier = modifier
                    .widthIn(max = 310.dp)
                    .background(StoryPalette.InkBlack.copy(alpha = 0.92f), RoundedCornerShape(3.dp))
                    .border(1.4.dp, StoryPalette.BloodRust, RoundedCornerShape(3.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                speakerName?.let {
                    Text(
                        text = it.uppercase(),
                        color = StoryPalette.BloodRust,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.3.sp
                    )
                }
                Text(
                    text = speech.text,
                    color = StoryPalette.BonePaper,
                    fontSize = 13.5.sp,
                    lineHeight = 18.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        SpeechStyle.SFX_TEXT -> {
            Text(
                text = speech.text,
                color = StoryPalette.AshParchment.copy(alpha = 0.75f),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                letterSpacing = 2.2.sp,
                textAlign = TextAlign.Center,
                modifier = modifier.fillMaxWidth()
            )
        }
        SpeechStyle.DIALOGUE -> {
            Column(
                modifier = modifier
                    .widthIn(max = 300.dp)
                    .background(StoryPalette.SpeechBg.copy(alpha = 0.96f), RoundedCornerShape(8.dp))
                    .border(1.1.dp, StoryPalette.InkBlack, RoundedCornerShape(8.dp))
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                speakerName?.let {
                    Text(
                        text = it.uppercase(),
                        color = StoryPalette.InkBlack.copy(alpha = 0.65f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = speech.text,
                    color = StoryPalette.SpeechInk,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// ==================== TRAZOS PROCEDURALES DE MANGA ====================

private fun DrawScope.drawMangaHatching(alpha: Float, stepPx: Float) {
    val color = StoryPalette.BonePaper.copy(alpha = alpha)
    var x = -size.height
    while (x < size.width + size.height) {
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x + size.height * 0.55f, size.height),
            strokeWidth = 0.7f
        )
        x += stepPx
    }
}

private fun DrawScope.drawSpeedLines(color: Color, horizontal: Boolean) {
    val count = 16
    for (i in 0 until count) {
        val t = i.toFloat() / (count - 1).coerceAtLeast(1)
        if (horizontal) {
            val y = size.height * (0.18f + t * 0.64f)
            val len = if (i % 2 == 0) size.width * 0.24f else size.width * 0.14f
            drawLine(color, Offset(0f, y), Offset(len, y), strokeWidth = if (i % 3 == 0) 2.1f else 1.0f)
            drawLine(color, Offset(size.width, y), Offset(size.width - len, y), strokeWidth = if (i % 3 == 0) 2.1f else 1.0f)
        } else {
            val x = size.width * t
            drawLine(color, Offset(x, 0f), Offset(x, size.height * 0.22f), strokeWidth = 1.2f)
        }
    }
}

private fun DrawScope.drawRadialImpactLines(color: Color) {
    val cx = size.width * 0.52f
    val cy = size.height * 0.45f
    val maxR = size.maxDimension * 0.75f
    val rays = 26
    for (i in 0 until rays) {
        val a = (i.toDouble() / rays) * Math.PI * 2.0
        val inner = size.minDimension * (0.18f + (i % 3) * 0.05f)
        drawLine(
            color = color,
            start = Offset(cx + (cos(a) * inner).toFloat(), cy + (sin(a) * inner).toFloat()),
            end = Offset(cx + (cos(a) * maxR).toFloat(), cy + (sin(a) * maxR).toFloat()),
            strokeWidth = if (i % 4 == 0) 2.4f else 1.0f
        )
    }
}

private fun DrawScope.drawCrackingSigil(accent: Color, center: Offset) {
    val r = size.minDimension * 0.30f
    drawCircle(
        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), center, r * 1.9f),
        radius = r * 1.9f,
        center = center
    )
    drawCircle(color = accent.copy(alpha = 0.65f), radius = r, center = center, style = Stroke(2.4f))
    drawCircle(color = StoryPalette.BonePaper.copy(alpha = 0.40f), radius = r * 0.72f, center = center, style = Stroke(1.2f))

    val crackPath = Path().apply {
        moveTo(center.x - r * 1.2f, center.y - r * 0.9f)
        lineTo(center.x - r * 0.2f, center.y - r * 0.1f)
        lineTo(center.x + r * 0.15f, center.y + r * 0.22f)
        lineTo(center.x + r * 1.15f, center.y + r * 0.92f)
    }
    drawPath(crackPath, color = StoryPalette.InkBlack, style = Stroke(7f))
    drawPath(crackPath, color = StoryPalette.BonePaper.copy(alpha = 0.8f), style = Stroke(1.6f))
    val branch = Path().apply {
        moveTo(center.x - r * 0.2f, center.y - r * 0.1f)
        lineTo(center.x + r * 0.52f, center.y - r * 0.75f)
        moveTo(center.x + r * 0.15f, center.y + r * 0.22f)
        lineTo(center.x - r * 0.55f, center.y + r * 0.78f)
    }
    drawPath(branch, color = StoryPalette.BonePaper.copy(alpha = 0.55f), style = Stroke(1.2f))
}

private fun DrawScope.drawBrokenChains(accent: Color) {
    val startY = size.height * 0.18f
    val stepX = size.width * 0.14f
    for (i in 0..6) {
        val x = stepX * i + size.width * 0.05f
        val y = startY + (i - 3) * (i - 3) * 4.5f
        drawOval(
            color = StoryPalette.SlateText.copy(alpha = 0.52f),
            topLeft = Offset(x - 24f, y - 12f),
            size = Size(48f, 24f),
            style = Stroke(width = 5f)
        )
        if (i == 3) {
            // Eslabón partido en el centro
            drawLine(
                color = accent,
                start = Offset(x - 10f, y - 22f),
                end = Offset(x + 12f, y + 22f),
                strokeWidth = 2.6f
            )
        }
    }
    drawAshParticles(count = 14, seed = 88)
}

private fun DrawScope.drawTerminalScanlines(accent: Color) {
    val step = 10f
    var y = 0f
    while (y < size.height) {
        drawLine(
            color = accent.copy(alpha = 0.08f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f
        )
        y += step
    }
    val wave = Path().apply {
        val baseY = size.height * 0.44f
        moveTo(0f, baseY)
        val segs = 28
        for (i in 1..segs) {
            val x = size.width * (i.toFloat() / segs)
            val dy = when {
                i in 12..16 -> sin(i * 2.4) * 34.0
                else -> sin(i * 0.9) * 5.0
            }
            lineTo(x, (baseY + dy).toFloat())
        }
    }
    drawPath(wave, color = accent.copy(alpha = 0.72f), style = Stroke(2.2f))
}

private fun DrawScope.drawWeaponSlashDetail(accent: Color) {
    val slash = Path().apply {
        moveTo(size.width * 0.08f, size.height * 0.78f)
        lineTo(size.width * 0.56f, size.height * 0.34f)
        lineTo(size.width * 0.92f, size.height * 0.14f)
        lineTo(size.width * 0.50f, size.height * 0.42f)
        close()
    }
    drawPath(slash, color = StoryPalette.BonePaper.copy(alpha = 0.68f))
    drawPath(slash, color = accent.copy(alpha = 0.55f), style = Stroke(2.4f))
    drawMangaHatching(alpha = 0.09f, stepPx = 12f)
}

private fun DrawScope.drawGlyphSeal(accent: Color, center: Offset) {
    val r = size.minDimension * 0.28f
    drawCircle(color = accent.copy(alpha = 0.46f), radius = r, center = center, style = Stroke(1.8f))
    drawCircle(color = StoryPalette.AntiqueBrassMuted.copy(alpha = 0.42f), radius = r * 1.24f, center = center, style = Stroke(1.0f))
    for (i in 0 until 6) {
        val a = (i * 60.0) * Math.PI / 180.0
        val b = ((i + 2) * 60.0) * Math.PI / 180.0
        drawLine(
            color = accent.copy(alpha = 0.35f),
            start = Offset(center.x + (cos(a) * r).toFloat(), center.y + (sin(a) * r).toFloat()),
            end = Offset(center.x + (cos(b) * r).toFloat(), center.y + (sin(b) * r).toFloat()),
            strokeWidth = 1.1f
        )
    }
}

private fun DrawScope.drawAshParticles(count: Int, seed: Int) {
    for (i in 0 until count) {
        val px = ((i * 73 + seed * 19) % 100) / 100f * size.width
        val py = ((i * 41 + seed * 31) % 100) / 100f * size.height
        val radius = 1.0f + (i % 3) * 0.9f
        drawCircle(
            color = StoryPalette.BonePaper.copy(alpha = 0.14f + (i % 4) * 0.06f),
            radius = radius,
            center = Offset(px, py)
        )
    }
}
