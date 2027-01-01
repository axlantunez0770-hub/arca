package com.example.arcana.story

import androidx.compose.ui.graphics.Color
import com.example.arcana.data.CharacterDimension

/**
 * Paleta madura, sombría y desaturada para el Modo Historia de ARCANA.
 * Estética de manga de fantasía oscura / novela gráfica: tinta profunda, papel ceniza,
 * acentos metálicos apagados y cero colores fluorescentes.
 */
object StoryPalette {
    val InkBlack = Color(0xFF060508)
    val VoidCanvas = Color(0xFF0B0A0E)
    val PanelSurface = Color(0xFF111016)
    val PanelElevated = Color(0xFF18161E)
    val GutterInk = Color(0xFF030204)

    val FrameBorder = Color(0xFF34313A)
    val FrameHighlight = Color(0xFF5A5248)
    val AntiqueBrass = Color(0xFF9F8456)
    val AntiqueBrassMuted = Color(0xFF6B593B)

    val BonePaper = Color(0xFFD6CEC0)
    val AshParchment = Color(0xFFBEB5A5)
    val SlateText = Color(0xFF8C8A94)
    val DimText = Color(0xFF5F5D66)

    val NarratorBg = Color(0xFF1A1816)
    val NarratorBorder = Color(0xFF6E624D)

    val SpeechBg = Color(0xFFDCD5C9)
    val SpeechInk = Color(0xFF121014)
    val WhisperBg = Color(0xFF17161E)
    val WhisperInk = Color(0xFFC5C1CC)
    val DocumentBg = Color(0xFF141819)
    val DocumentBorder = Color(0xFF47575A)
    val DocumentInk = Color(0xFFB3C2C4)

    val BloodRust = Color(0xFF8C3640)
    val EmberDim = Color(0xFFA05E39)
    val FrostSlate = Color(0xFF5B7E91)
    val MossShadow = Color(0xFF4E6F57)
    val SteelTeal = Color(0xFF417772)
    val EclipseGold = Color(0xFF9E8750)
    val SpectralFog = Color(0xFF697894)
    val SporeOlive = Color(0xFF6E7D45)

    fun mutedAccentFor(dimension: CharacterDimension?): Color = when (dimension) {
        CharacterDimension.TIERRA -> MossShadow
        CharacterDimension.INFRAMUNDO -> BloodRust
        CharacterDimension.ESPECTRALES -> SpectralFog
        CharacterDimension.CELESTIALES -> EclipseGold
        CharacterDimension.GALACTICOS -> FrostSlate
        CharacterDimension.MUTANTES -> SporeOlive
        CharacterDimension.CYBER -> SteelTeal
        null -> AntiqueBrassMuted
    }

    fun moodAtmosphere(mood: StoryMood): Pair<Color, Color> = when (mood) {
        StoryMood.SILENCE -> Color(0xFF0A090C) to Color(0xFF050406)
        StoryMood.MYSTERY -> Color(0xFF14131B) to Color(0xFF09080C)
        StoryMood.TENSION -> Color(0xFF1B1518) to Color(0xFF0A0709)
        StoryMood.DREAD -> Color(0xFF1E1114) to Color(0xFF080406)
        StoryMood.COMBAT -> Color(0xFF201313) to Color(0xFF0A0607)
        StoryMood.AFTERMATH -> Color(0xFF141518) to Color(0xFF09090B)
        StoryMood.REVELATION -> Color(0xFF1B1813) to Color(0xFF090807)
    }

    /**
     * Reduce la saturación de un color brillante acercándolo al tono gris ceniza oscuro
     * para mantener la armonía gráfica del manga.
     */
    fun desaturateForManga(color: Color, factor: Float = 0.55f): Color {
        val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
        val f = factor.coerceIn(0f, 1f)
        return Color(
            red = color.red * (1f - f) + lum * f,
            green = color.green * (1f - f) + lum * f,
            blue = color.blue * (1f - f) + lum * f,
            alpha = color.alpha
        )
    }
}
