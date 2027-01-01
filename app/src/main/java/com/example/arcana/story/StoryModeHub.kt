package com.example.arcana.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Punto de entrada principal del Modo Historia de ARCANA dentro de Configuración.
 * Mantiene total aislamiento respecto al motor de cartas, partidas locales y Online:
 * - Progreso guardado en SharedPreferences propias (`arcana_story_progress_prefs`).
 * - Motor de audio independiente que se libera por completo al salir (`DisposableEffect`).
 * - Carga diferida de escenas e ilustraciones por capítulo.
 */
@Composable
fun StoryModeHub(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) { StoryProgressRepository(context) }
    var progress by remember { mutableStateOf(repository.load()) }

    val audioEngine = remember { StoryAudioEngine(progress.audioSettings) }
    DisposableEffect(Unit) {
        audioEngine.start()
        audioEngine.setMood(StoryMood.MYSTERY)
        onDispose {
            audioEngine.stopAndRelease()
        }
    }

    var activeSection by remember { mutableIntStateOf(0) } // 0 Capítulos, 1 Combatientes, 2 Archivo, 3 Audio
    var openChapter by remember { mutableStateOf<StoryChapterContent?>(null) }
    var openSceneIndex by remember { mutableIntStateOf(0) }
    var showResetConfirm by remember { mutableStateOf(false) }

    fun updateProgress(next: StoryProgress) {
        progress = next
        repository.save(next)
    }

    fun launchChapter(chapterId: String, sceneIndex: Int = 0) {
        val loaded = StoryChapterCatalog.loadChapterContent(chapterId) ?: return
        openSceneIndex = sceneIndex.coerceIn(0, (loaded.scenes.size - 1).coerceAtLeast(0))
        openChapter = loaded
        audioEngine.playCue(StorySfxCue.PAGE_TURN)
        loaded.scenes.getOrNull(openSceneIndex)?.let { audioEngine.setMood(it.mood) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(StoryPalette.InkBlack, StoryPalette.VoidCanvas, StoryPalette.InkBlack)
                )
            )
    ) {
        // Sub-navegación compacta y sobria del Modo Historia
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StorySubTabChip(
                label = "Capítulos",
                icon = Icons.Rounded.AutoStories,
                selected = activeSection == 0,
                modifier = Modifier.testTag("story_subtab_chapters"),
                onClick = { activeSection = 0 }
            )
            StorySubTabChip(
                label = "Combatientes",
                icon = Icons.Rounded.People,
                selected = activeSection == 1,
                modifier = Modifier.testTag("story_subtab_dossiers"),
                onClick = { activeSection = 1 }
            )
            StorySubTabChip(
                label = "Archivo",
                icon = Icons.Rounded.HistoryEdu,
                selected = activeSection == 2,
                modifier = Modifier.testTag("story_subtab_archive"),
                onClick = { activeSection = 2 }
            )
            StorySubTabChip(
                label = "Audio",
                icon = Icons.Rounded.GraphicEq,
                selected = activeSection == 3,
                modifier = Modifier.testTag("story_subtab_audio"),
                onClick = { activeSection = 3 }
            )
        }

        when (activeSection) {
            0 -> StoryChaptersList(
                progress = progress,
                onOpenChapter = { id, idx -> launchChapter(id, idx) },
                onRequestReset = { showResetConfirm = true }
            )
            1 -> StoryDossiersTab(
                progress = progress,
                onDossierOpened = { charId ->
                    if (charId !in progress.readDossierIds) {
                        updateProgress(progress.copy(readDossierIds = progress.readDossierIds + charId))
                    }
                }
            )
            2 -> StoryArchiveTab(progress = progress)
            else -> StoryAudioTab(
                settings = progress.audioSettings,
                onUpdateSettings = { nextAudio ->
                    audioEngine.updateSettings(nextAudio)
                    updateProgress(progress.copy(audioSettings = nextAudio))
                },
                onPreviewCue = { cue -> audioEngine.playCue(cue) }
            )
        }
    }

    // Lector manga a pantalla completa
    openChapter?.let { chapter ->
        StoryReaderScreen(
            chapter = chapter,
            initialSceneIndex = openSceneIndex,
            audioSettings = progress.audioSettings,
            onToggleMute = {
                val nextAudio = progress.audioSettings.copy(muted = !progress.audioSettings.muted)
                audioEngine.updateSettings(nextAudio)
                updateProgress(progress.copy(audioSettings = nextAudio))
            },
            onSceneChanged = { sceneIdx ->
                val scene = chapter.scenes.getOrNull(sceneIdx)
                scene?.let {
                    audioEngine.setMood(it.mood)
                    it.triggerSound?.let { cue -> audioEngine.playCue(cue) }
                }
                updateProgress(
                    progress.copy(
                        lastChapterId = chapter.summary.id,
                        lastSceneIndex = sceneIdx
                    )
                )
            },
            onCompleteChapter = {
                val nextCompleted = progress.completedChapterIds + chapter.summary.id
                val nextUnlocked = chapter.nextChapterId?.let { nextId ->
                    val nextSummary = StoryChapterCatalog.summaryById(nextId)
                    if (nextSummary?.isReleased == true) progress.unlockedChapterIds + nextId else progress.unlockedChapterIds
                } ?: progress.unlockedChapterIds
                updateProgress(
                    progress.copy(
                        completedChapterIds = nextCompleted,
                        unlockedChapterIds = nextUnlocked
                    )
                )
                audioEngine.playCue(StorySfxCue.ULTIMATE_SWELL)
            },
            onOpenNextChapter = { nextId ->
                launchChapter(nextId, 0)
            },
            onClose = {
                openChapter = null
                audioEngine.setMood(StoryMood.MYSTERY)
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = StoryPalette.PanelElevated,
            titleContentColor = StoryPalette.BonePaper,
            textContentColor = StoryPalette.AshParchment,
            title = { Text("Reiniciar lectura", fontWeight = FontWeight.Bold) },
            text = {
                Text("Se borrarán los capítulos completados y el punto de lectura guardado. Tus preferencias de audio de la historia y tus partidas del juego no se verán afectadas.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        progress = repository.resetProgressOnly()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StoryPalette.BloodRust),
                    modifier = Modifier.testTag("story_confirm_reset_button")
                ) {
                    Text("Reiniciar", color = StoryPalette.BonePaper)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancelar", color = StoryPalette.SlateText)
                }
            }
        )
    }
}

@Composable
private fun StorySubTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        color = if (selected) StoryPalette.PanelElevated else StoryPalette.PanelSurface,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (selected) StoryPalette.AntiqueBrass else StoryPalette.FrameBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) StoryPalette.AntiqueBrass else StoryPalette.SlateText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (selected) StoryPalette.BonePaper else StoryPalette.SlateText,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StoryChaptersList(
    progress: StoryProgress,
    onOpenChapter: (String, Int) -> Unit,
    onRequestReset: () -> Unit
) {
    val releasedSummaries = remember { StoryChapterCatalog.SUMMARIES.filter { it.isReleased } }
    val teaserSummaries = remember { StoryChapterCatalog.SUMMARIES.filter { !it.isReleased } }
    val resumeSummary = remember(progress.lastChapterId) {
        progress.lastChapterId?.let { StoryChapterCatalog.summaryById(it) }?.takeIf { it.isReleased }
            ?: releasedSummaries.first()
    }
    val resumeScene = if (progress.lastChapterId == resumeSummary.id) progress.lastSceneIndex else 0
    val completedCount = releasedSummaries.count { progress.isChapterCompleted(it.id) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner principal editorial + Continuar lectura
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StoryPalette.PanelSurface, RoundedCornerShape(6.dp))
                    .border(1.dp, StoryPalette.AntiqueBrassMuted, RoundedCornerShape(6.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ARCANA · CRÓNICA GRÁFICA",
                            color = StoryPalette.AntiqueBrass,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.8.sp
                        )
                        Text(
                            text = "Las Primeras Anomalías",
                            color = StoryPalette.BonePaper,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        text = "$completedCount/${releasedSummaries.size}",
                        color = StoryPalette.AntiqueBrass,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { completedCount.toFloat() / releasedSummaries.size.coerceAtLeast(1) },
                    color = StoryPalette.AntiqueBrass,
                    trackColor = StoryPalette.FrameBorder,
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                )
                Button(
                    onClick = { onOpenChapter(resumeSummary.id, resumeScene) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StoryPalette.AntiqueBrass,
                        contentColor = StoryPalette.InkBlack
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("story_continue_reading_button")
                ) {
                    Text(
                        text = if (progress.lastChapterId != null)
                            "Continuar ${resumeSummary.codeLabel} · Escena ${resumeScene + 1}"
                        else
                            "Comenzar lectura · ${resumeSummary.codeLabel}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Encabezado Arco I
        item {
            Text(
                text = "ARCO I — ${StoryArc.ARCO_I.title.uppercase()}",
                color = StoryPalette.SlateText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(releasedSummaries, key = { it.id }) { summary ->
            val unlocked = progress.isChapterUnlocked(summary)
            val completed = progress.isChapterCompleted(summary.id)
            StoryChapterCard(
                summary = summary,
                unlocked = unlocked,
                completed = completed,
                onClick = { if (unlocked) onOpenChapter(summary.id, 0) }
            )
        }

        // Adelantos sellados del Arco II
        item {
            Text(
                text = "ARCO II — ${StoryArc.ARCO_II.title.uppercase()} (PRÓXIMAMENTE)",
                color = StoryPalette.DimText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(teaserSummaries, key = { it.id }) { teaser ->
            StoryChapterCard(
                summary = teaser,
                unlocked = false,
                completed = false,
                onClick = {}
            )
        }

        // Acción discreta para reiniciar solo progreso de lectura
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = onRequestReset,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("story_reset_progress_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = StoryPalette.DimText, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reiniciar progreso de lectura", color = StoryPalette.DimText, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun StoryChapterCard(
    summary: StoryChapterSummary,
    unlocked: Boolean,
    completed: Boolean,
    onClick: () -> Unit
) {
    val accent = StoryPalette.mutedAccentFor(summary.primaryDimension)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (unlocked) StoryPalette.PanelSurface else StoryPalette.InkBlack)
            .border(
                width = if (completed) 1.dp else 0.85.dp,
                color = when {
                    completed -> StoryPalette.AntiqueBrassMuted
                    unlocked -> StoryPalette.FrameBorder
                    else -> StoryPalette.FrameBorder.copy(alpha = 0.45f)
                },
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("story_chapter_card_${summary.id}")
    ) {
        if (summary.coverRes != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
            ) {
                StoryAsyncArtwork(
                    resId = summary.coverRes,
                    contentDescription = summary.title,
                    tintAlpha = if (unlocked) 0.16f else 0.62f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .background(StoryPalette.InkBlack.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                        .border(0.75.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = summary.codeLabel,
                        color = accent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    when {
                        completed -> Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Capítulo completado",
                            tint = StoryPalette.AntiqueBrass,
                            modifier = Modifier.size(20.dp)
                        )
                        !unlocked -> Icon(
                            Icons.Default.Lock,
                            contentDescription = "Capítulo bloqueado",
                            tint = StoryPalette.SlateText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary.title,
                    color = if (unlocked) StoryPalette.BonePaper else StoryPalette.SlateText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (summary.coverRes == null && !unlocked) {
                    Icon(Icons.Default.Lock, contentDescription = "Sellado", tint = StoryPalette.DimText, modifier = Modifier.size(15.dp))
                }
            }
            Text(
                text = summary.synopsis,
                color = if (unlocked) StoryPalette.AshParchment.copy(alpha = 0.86f) else StoryPalette.DimText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontStyle = if (unlocked) FontStyle.Normal else FontStyle.Italic
            )
            if (summary.isReleased) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = summary.moodLabel,
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "· ${summary.sceneCount} escenas · ~${summary.estimatedMinutes} min",
                        color = StoryPalette.DimText,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }
}
