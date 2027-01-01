package com.example.arcana.story

import androidx.annotation.DrawableRes
import com.example.arcana.data.CharacterDimension
import com.squareup.moshi.JsonClass

/**
 * Grandes arcos argumentales planificados para el Modo Historia de ARCANA.
 * Los arcos posteriores permanecen sellados sin revelar sus secretos hasta publicarse.
 */
enum class StoryArc(
    val number: Int,
    val romanNumeral: String,
    val title: String,
    val subtitle: String,
    val isAvailable: Boolean
) {
    ARCO_I(1, "I", "Las Primeras Anomalías", "Cuando las fronteras comenzaron a sangrar tinta.", true),
    ARCO_II(2, "II", "Ecos de Otras Dimensiones", "Los nombres que nadie debería recordar.", false),
    ARCO_III(3, "III", "Los que Conocen la Verdad", "Pactos antiguos y verdades partidas.", false),
    ARCO_IV(4, "IV", "La Fractura", "Siete cielos bajo un mismo eclipse.", false),
    ARCO_V(5, "V", "El Origen de ARCANA", "Sellado en el Archivo Silente.", false)
}

/**
 * Clima emocional y sonoro de cada escena (dirige tanto la iluminación como el audio independiente).
 */
enum class StoryMood {
    SILENCE,
    MYSTERY,
    TENSION,
    DREAD,
    COMBAT,
    AFTERMATH,
    REVELATION
}

/**
 * Composición visual de cada escena tipo manga / novela gráfica.
 */
enum class SceneLayoutType {
    FULL_BLEED_SPLASH,     // Ilustración dominante de página casi completa
    PANORAMIC_ESTABLISH,   // Viñeta ancha panorámica seguida de reacción vertical
    VERTICAL_SEQUENCE,     // Viñetas secuenciales de distintos tamaños
    ASYMMETRIC_TRIO,       // Un primer plano alto + dos viñetas apiladas de detalle
    DUAL_CLASH,            // Enfrentamiento dividido + viñeta de impacto
    SILENT_PACING          // Pausas negras con atmósfera minimalista y frases breves
}

/**
 * Tipo de enfoque artístico de cada viñeta procedural/compuesta.
 */
enum class PanelFocus {
    LANDSCAPE_RUINS,
    BLACK_CARD_ART,
    EYES_CLOSEUP,
    HAND_SEAL,
    CHARACTER_BUST,
    DUAL_STANDOFF,
    WEAPON_DETAIL,
    CRACKING_SEAL,
    SHADOW_SILHOUETTE,
    SIGNAL_SCREEN,
    ASH_FALL,
    CHAINS_DETAIL,
    COMBAT_IMPACT,
    SILENT_FRAME
}

/**
 * Estilo del cuadro de texto dentro de la viñeta.
 */
enum class SpeechStyle {
    NARRATOR,      // Cartucho sobrio en pergamino ceniza
    DIALOGUE,      // Globo limpio de habla
    WHISPER,       // Globo sombrío de tono bajo / susurro
    THOUGHT,       // Pensamiento contenido
    EMPHASIS,      // Texto de impacto / grito contenido / advertencia
    SFX_TEXT,      // Onomatopeya / sonido diegético discreto
    DOCUMENT       // Fragmento de archivo / registro alterado
}

data class StorySpeech(
    val speakerId: String? = null,
    val speakerLabel: String? = null,
    val text: String,
    val style: SpeechStyle = SpeechStyle.DIALOGUE,
    val alignEnd: Boolean = false
)

data class StoryPanel(
    val id: String,
    val focus: PanelFocus,
    val characterId: String? = null,
    val secondaryCharacterId: String? = null,
    @DrawableRes val imageRes: Int? = null,
    val mood: StoryMood = StoryMood.MYSTERY,
    val accentDimension: CharacterDimension? = null,
    val weightHeightDp: Int = 190,
    val speeches: List<StorySpeech> = emptyList(),
    val sfxLabel: String? = null,
    val imageCropZoom: Float = 1.0f,
    val stageTag: String? = null // Etiqueta breve para etapas de combate (ej. "FASE I")
)

data class StoryScene(
    val id: String,
    val index: Int,
    val label: String,
    val location: String,
    val mood: StoryMood,
    val layout: SceneLayoutType,
    val panels: List<StoryPanel>,
    val triggerSound: StorySfxCue? = null
)

enum class StorySfxCue {
    NONE,
    PAGE_TURN,
    HEARTBEAT_LOW,
    CRACK_SEAL,
    CHAIN_RATTLE,
    IMPACT_HEAVY,
    WIND_ASH,
    SIGNAL_GLITCH,
    ULTIMATE_SWELL
}

/**
 * Metadatos ligeros para la pantalla de capítulos (NO contiene diálogos ni viñetas pesadas).
 */
data class StoryChapterSummary(
    val id: String,
    val number: Int,
    val codeLabel: String,
    val title: String,
    val arc: StoryArc,
    val synopsis: String,
    val estimatedMinutes: Int,
    val sceneCount: Int,
    @DrawableRes val coverRes: Int?,
    val participatingCharacterIds: List<String>,
    val primaryDimension: CharacterDimension,
    val isReleased: Boolean,
    val requiresChapterId: String? = null,
    val moodLabel: String
)

/**
 * Contenido completo de un capítulo cargado de forma diferida al abrir el lector.
 */
data class StoryChapterContent(
    val summary: StoryChapterSummary,
    val openingQuote: String,
    val scenes: List<StoryScene>,
    val endingHook: String,
    val nextChapterId: String? = null,
    val unlocksContinuityIds: List<String> = emptyList()
)

/**
 * Expediente narrativo y de combate de cada personaje existente (NO altera reglas del juego).
 */
data class CharacterCombatProfile(
    val characterId: String,
    val primaryPower: String,
    val secondaryAbility: String,
    val signatureTechnique: String,
    val ultimateTechnique: String,
    val weakness: String,
    val combatStyle: String,
    val personalityInCombat: String,
    val motivation: String,
    val relationships: List<String>,
    val firstAppearanceChapter: Int,
    val currentLocation: String,
    val narrativeStatus: String,
    val secretiveNote: String
)

/**
 * Registro de continuidad interna (se revela progresivamente según los capítulos completados).
 */
data class ContinuityEntry(
    val id: String,
    val chapterUnlocked: Int,
    val dateLabel: String,
    val category: String,
    val title: String,
    val summary: String,
    val relatedCharacterIds: List<String> = emptyList(),
    val isUnresolvedClue: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StoryAudioSettings(
    val muted: Boolean = false,
    val ambienceEnabled: Boolean = true,
    val musicVolume: Float = 0.42f,
    val sfxVolume: Float = 0.55f
)

@JsonClass(generateAdapter = true)
data class StoryProgress(
    val unlockedChapterIds: Set<String> = setOf("ch_01"),
    val completedChapterIds: Set<String> = emptySet(),
    val lastChapterId: String? = null,
    val lastSceneIndex: Int = 0,
    val readDossierIds: Set<String> = emptySet(),
    val audioSettings: StoryAudioSettings = StoryAudioSettings()
) {
    fun isChapterUnlocked(summary: StoryChapterSummary): Boolean {
        if (!summary.isReleased) return false
        if (summary.requiresChapterId == null) return true
        return summary.id in unlockedChapterIds || summary.requiresChapterId in completedChapterIds
    }

    fun isChapterCompleted(chapterId: String): Boolean = chapterId in completedChapterIds
}
