package com.example.arcana.story

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Lector inmersivo a pantalla completa del Modo Historia de ARCANA.
 * Formato novela gráfica / manga: composiciones asimétricas variadas, revelación progresiva
 * de diálogos, barras ocultables al tocar, audio independiente y cierre limpio.
 */
@Composable
fun StoryReaderScreen(
    chapter: StoryChapterContent,
    initialSceneIndex: Int,
    audioSettings: StoryAudioSettings,
    onToggleMute: () -> Unit,
    onSceneChanged: (Int) -> Unit,
    onCompleteChapter: () -> Unit,
    onOpenNextChapter: (String) -> Unit,
    onClose: () -> Unit
) {
    val scenes = chapter.scenes
    var currentIndex by remember(chapter.summary.id) {
        mutableIntStateOf(initialSceneIndex.coerceIn(0, (scenes.size - 1).coerceAtLeast(0)))
    }
    var showChrome by remember { mutableStateOf(true) }
    var showEndingCard by remember(chapter.summary.id) { mutableStateOf(false) }

    val currentScene = scenes.getOrNull(currentIndex)
    val totalSpeechesInScene = remember(currentScene?.id) {
        currentScene?.panels?.sumOf { it.speeches.size } ?: 0
    }
    // Empieza mostrando el primer cartucho/globo y revela el resto al tocar la escena o el botón
    var revealedSpeeches by remember(currentScene?.id) {
        mutableIntStateOf(if (totalSpeechesInScene > 0) 1 else 0)
    }

    LaunchedEffect(currentIndex, chapter.summary.id) {
        onSceneChanged(currentIndex)
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(currentIndex) {
        scrollState.scrollTo(0)
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler {
            if (showEndingCard) {
                showEndingCard = false
            } else {
                onClose()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StoryPalette.GutterInk)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (showEndingCard) {
                ChapterEndingHookView(
                    chapter = chapter,
                    onNextChapter = { nextId ->
                        showEndingCard = false
                        onOpenNextChapter(nextId)
                    },
                    onBackToHub = onClose
                )
            } else if (currentScene != null) {
                // Contenido principal con toque para revelar siguiente línea / alternar HUD
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (revealedSpeeches < totalSpeechesInScene) {
                                revealedSpeeches++
                            } else {
                                showChrome = !showChrome
                            }
                        }
                        .padding(
                            top = if (showChrome) 68.dp else 18.dp,
                            bottom = if (showChrome) 96.dp else 24.dp,
                            start = 10.dp,
                            end = 10.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Cita de apertura solo al inicio del capítulo
                    if (currentIndex == 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StoryPalette.PanelSurface.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .border(0.75.dp, StoryPalette.AntiqueBrassMuted, RoundedCornerShape(3.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = chapter.summary.codeLabel,
                                color = StoryPalette.AntiqueBrass,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = chapter.openingQuote,
                                color = StoryPalette.AshParchment,
                                fontSize = 12.5.sp,
                                fontStyle = FontStyle.Italic,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    // Encabezado discreto de la escena
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentScene.label.uppercase(),
                            color = StoryPalette.AntiqueBrass,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = currentScene.location,
                            color = StoryPalette.DimText,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Viñetas según la composición manga de la escena
                    AnimatedContent(
                        targetState = currentScene,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 14 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 14 })
                        },
                        label = "manga_scene_transition"
                    ) { scene ->
                        ScenePanelGrid(
                            scene = scene,
                            totalRevealedSpeeches = if (scene.id == currentScene.id) revealedSpeeches else Int.MAX_VALUE
                        )
                    }

                    // Aviso sutil para continuar revelando globos de la escena
                    if (revealedSpeeches < totalSpeechesInScene) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Toca para revelar (${revealedSpeeches}/$totalSpeechesInScene)",
                                color = StoryPalette.SlateText,
                                fontSize = 11.5.sp,
                                fontStyle = FontStyle.Italic
                            )
                            TextButton(
                                onClick = { revealedSpeeches = totalSpeechesInScene },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("story_reader_reveal_all_button")
                            ) {
                                Text("Mostrar todo", color = StoryPalette.AntiqueBrass, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }

            // Barra superior ocultable
            AnimatedVisibility(
                visible = showChrome && !showEndingCard,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.InkBlack.copy(alpha = 0.94f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("story_reader_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Salir del lector", tint = StoryPalette.BonePaper)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chapter.summary.title,
                                color = StoryPalette.BonePaper,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${chapter.summary.codeLabel} · Escena ${currentIndex + 1} de ${scenes.size}",
                                color = StoryPalette.SlateText,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("story_reader_mute_button")
                        ) {
                            Icon(
                                imageVector = if (audioSettings.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (audioSettings.muted) "Activar audio de historia" else "Silenciar historia",
                                tint = if (audioSettings.muted) StoryPalette.BloodRust else StoryPalette.AntiqueBrass
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { ((currentIndex + 1).toFloat() / scenes.size.coerceAtLeast(1)) },
                        color = StoryPalette.AntiqueBrass,
                        trackColor = StoryPalette.FrameBorder.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                }
            }

            // Barra inferior de navegación de escenas
            AnimatedVisibility(
                visible = showChrome && !showEndingCard,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoryPalette.InkBlack.copy(alpha = 0.94f))
                        .border(0.75.dp, StoryPalette.FrameBorder.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = { if (currentIndex > 0) currentIndex-- },
                        enabled = currentIndex > 0,
                        border = BorderStroke(0.9.dp, if (currentIndex > 0) StoryPalette.FrameHighlight else StoryPalette.FrameBorder.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StoryPalette.BonePaper),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("story_reader_prev_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Anterior", fontSize = 12.5.sp)
                    }

                    // Puntos discretos de progreso
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        scenes.forEachIndexed { idx, _ ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == currentIndex) 8.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (idx <= currentIndex) StoryPalette.AntiqueBrass else StoryPalette.FrameBorder)
                            )
                        }
                    }

                    val isLastScene = currentIndex == scenes.lastIndex
                    Button(
                        onClick = {
                            if (revealedSpeeches < totalSpeechesInScene) {
                                revealedSpeeches = totalSpeechesInScene
                            } else if (isLastScene) {
                                onCompleteChapter()
                                showEndingCard = true
                            } else {
                                currentIndex++
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLastScene) StoryPalette.AntiqueBrass else StoryPalette.PanelElevated,
                            contentColor = if (isLastScene) StoryPalette.InkBlack else StoryPalette.BonePaper
                        ),
                        border = if (isLastScene) null else BorderStroke(1.dp, StoryPalette.AntiqueBrassMuted),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(if (isLastScene) "story_reader_complete_button" else "story_reader_next_button")
                    ) {
                        Text(
                            text = when {
                                revealedSpeeches < totalSpeechesInScene -> "Leer"
                                isLastScene -> "Concluir"
                                else -> "Siguiente"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenePanelGrid(
    scene: StoryScene,
    totalRevealedSpeeches: Int
) {
    // Reparte el presupuesto de globos revelados de arriba hacia abajo por viñeta
    val visibleCounts = remember(scene.id, totalRevealedSpeeches) {
        var remaining = totalRevealedSpeeches
        scene.panels.map { p ->
            val take = remaining.coerceIn(0, p.speeches.size)
            remaining -= take
            take
        }
    }

    val panels = scene.panels
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (scene.layout) {
            SceneLayoutType.FULL_BLEED_SPLASH -> {
                panels.forEachIndexed { idx, p ->
                    StoryMangaPanelCard(
                        panel = p,
                        visibleSpeechCount = visibleCounts[idx],
                        modifier = Modifier.height(if (idx == 0) p.weightHeightDp.coerceAtLeast(300).dp else p.weightHeightDp.dp)
                    )
                }
            }
            SceneLayoutType.ASYMMETRIC_TRIO -> {
                if (panels.size >= 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryMangaPanelCard(
                            panel = panels[0],
                            visibleSpeechCount = visibleCounts[0],
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                                .heightIn(min = 300.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StoryMangaPanelCard(
                                panel = panels[1],
                                visibleSpeechCount = visibleCounts[1],
                                modifier = Modifier.height(175.dp)
                            )
                            StoryMangaPanelCard(
                                panel = panels[2],
                                visibleSpeechCount = visibleCounts[2],
                                modifier = Modifier.height(175.dp)
                            )
                        }
                    }
                    panels.drop(3).forEachIndexed { extraIdx, p ->
                        StoryMangaPanelCard(
                            panel = p,
                            visibleSpeechCount = visibleCounts[3 + extraIdx],
                            modifier = Modifier.height(p.weightHeightDp.dp)
                        )
                    }
                } else {
                    panels.forEachIndexed { idx, p ->
                        StoryMangaPanelCard(
                            panel = p,
                            visibleSpeechCount = visibleCounts[idx],
                            modifier = Modifier.height(p.weightHeightDp.dp)
                        )
                    }
                }
            }
            SceneLayoutType.DUAL_CLASH -> {
                if (panels.size >= 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryMangaPanelCard(
                            panel = panels[0],
                            visibleSpeechCount = visibleCounts[0],
                            modifier = Modifier.weight(1f).height(230.dp)
                        )
                        StoryMangaPanelCard(
                            panel = panels[1],
                            visibleSpeechCount = visibleCounts[1],
                            modifier = Modifier.weight(1f).height(230.dp)
                        )
                    }
                    panels.drop(2).forEachIndexed { extraIdx, p ->
                        StoryMangaPanelCard(
                            panel = p,
                            visibleSpeechCount = visibleCounts[2 + extraIdx],
                            modifier = Modifier.height(p.weightHeightDp.coerceAtLeast(220).dp)
                        )
                    }
                } else {
                    panels.forEachIndexed { idx, p ->
                        StoryMangaPanelCard(
                            panel = p,
                            visibleSpeechCount = visibleCounts[idx],
                            modifier = Modifier.height(p.weightHeightDp.dp)
                        )
                    }
                }
            }
            SceneLayoutType.SILENT_PACING -> {
                Spacer(modifier = Modifier.height(14.dp))
                panels.forEachIndexed { idx, p ->
                    StoryMangaPanelCard(
                        panel = p,
                        visibleSpeechCount = visibleCounts[idx],
                        modifier = Modifier.height(p.weightHeightDp.coerceAtLeast(155).dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
            SceneLayoutType.PANORAMIC_ESTABLISH,
            SceneLayoutType.VERTICAL_SEQUENCE -> {
                panels.forEachIndexed { idx, p ->
                    StoryMangaPanelCard(
                        panel = p,
                        visibleSpeechCount = visibleCounts[idx],
                        modifier = Modifier.height(p.weightHeightDp.coerceAtLeast(170).dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterEndingHookView(
    chapter: StoryChapterContent,
    onNextChapter: (String) -> Unit,
    onBackToHub: () -> Unit
) {
    val nextSummary = chapter.nextChapterId?.let { StoryChapterCatalog.summaryById(it) }
    val nextAvailable = nextSummary?.isReleased == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StoryPalette.InkBlack)
            .padding(26.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${chapter.summary.codeLabel} · COMPLETADO",
            color = StoryPalette.AntiqueBrass,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = chapter.summary.title,
            color = StoryPalette.BonePaper,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(StoryPalette.PanelSurface, RoundedCornerShape(4.dp))
                .border(0.9.dp, StoryPalette.BloodRust.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                .padding(16.dp)
        ) {
            Text(
                text = chapter.endingHook,
                color = StoryPalette.AshParchment,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        if (nextAvailable && nextSummary != null) {
            Button(
                onClick = { onNextChapter(nextSummary.id) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StoryPalette.AntiqueBrass,
                    contentColor = StoryPalette.InkBlack
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("story_ending_next_chapter_button")
            ) {
                Text("Leer ${nextSummary.codeLabel}: ${nextSummary.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Text(
                text = "El siguiente capítulo permanece sellado por ahora. Nuevos registros han sido desbloqueados en el Archivo.",
                color = StoryPalette.DimText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 14.dp)
            )
        }
        OutlinedButton(
            onClick = onBackToHub,
            border = BorderStroke(1.dp, StoryPalette.FrameHighlight),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StoryPalette.BonePaper),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("story_ending_back_to_hub_button")
        ) {
            Text("Volver al índice", fontWeight = FontWeight.SemiBold)
        }
    }
}
