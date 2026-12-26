package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.arcana.data.CardColor

// Dark Fantasy Grimoire Palette
val ObsidianNight = Color(0xFF0E0B14)
val ObsidianSurface = Color(0xFF171320)
val ObsidianElevated = Color(0xFF211B2E)
val ObsidianCardBorder = Color(0xFF3A314C)

val AntiqueGold = Color(0xFFD6A94F)
val AntiqueGoldBright = Color(0xFFF3CF7A)
val AntiqueGoldDim = Color(0xFF8C6B2C)

val ParchmentText = Color(0xFFF4EFE6)
val MutedAsh = Color(0xFFB3A9BA)

val ArcaneCrimson = Color(0xFFD9304F)
val ArcaneViolet = Color(0xFF6B3FA0)
val ArcaneFrost = Color(0xFF66D9FF)
val ArcaneShield = Color(0xFF4BE0B8)
val ArcaneAmber = Color(0xFFF2B63D)
val ArcanePlum = Color(0xFF4A2566)

// Vivid Predominant Card Colors (clearly recognizable across the table)
val CardRedSurface = Color(0xFFC82838)
val CardRedDeep = Color(0xFF7D1120)
val CardBlueSurface = Color(0xFF1E63C9)
val CardBlueDeep = Color(0xFF0E3270)
val CardGreenSurface = Color(0xFF1E8F4E)
val CardGreenDeep = Color(0xFF0D4E29)
val CardYellowSurface = Color(0xFFDFA91E)
val CardYellowDeep = Color(0xFF9C6F08)
val CardBlackSurface = Color(0xFF141118)
val CardBlackDeep = Color(0xFF050407)
val CardUncoloredArcane = Color(0xFF462768)
val CardUncoloredDeep = Color(0xFF24113A)

fun cardColorPair(color: CardColor?): Pair<Color, Color> = when (color) {
    CardColor.ROJO -> CardRedSurface to CardRedDeep
    CardColor.AZUL -> CardBlueSurface to CardBlueDeep
    CardColor.VERDE -> CardGreenSurface to CardGreenDeep
    CardColor.AMARILLO -> CardYellowSurface to CardYellowDeep
    CardColor.NEGRO -> CardBlackSurface to CardBlackDeep
    null -> CardUncoloredArcane to CardUncoloredDeep
}

fun cardColorAccent(color: CardColor?): Color = when (color) {
    CardColor.ROJO -> Color(0xFFFF5969)
    CardColor.AZUL -> Color(0xFF5CA2FF)
    CardColor.VERDE -> Color(0xFF4FE38B)
    CardColor.AMARILLO -> Color(0xFFFFD659)
    CardColor.NEGRO -> AntiqueGoldBright
    null -> Color(0xFFC596FF)
}
