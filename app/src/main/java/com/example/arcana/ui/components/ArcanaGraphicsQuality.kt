package com.example.arcana.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.GraphicsQuality
import com.example.ui.theme.*
import kotlin.math.roundToInt

/**
 * Calidad gráfica global compartida entre modo Local (En Casa), Online, Códice y Carta.
 * Por defecto usa ALTA (optimizada para teléfonos de gama media con GPU caché).
 */
val LocalGraphicsQuality = compositionLocalOf { GraphicsQuality.ALTA }

/**
 * Barra elegante de calidad gráfica (Baja / Media / Alta / Ultra) para Ajustes.
 */
@Composable
fun GraphicsQualitySelectorCard(
    current: GraphicsQuality,
    onSelect: (GraphicsQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    val tiers = GraphicsQuality.entries
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.58f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AntiqueGoldBright,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CALIDAD GRÁFICA",
                        color = AntiqueGoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = current.subtitle,
                        color = MutedAsh,
                        fontSize = 11.5.sp,
                        maxLines = 2
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when (current) {
                        GraphicsQuality.ULTRA -> Color(0xFF47255C)
                        GraphicsQuality.ALTA -> Color(0xFF3E2D0F)
                        GraphicsQuality.MEDIA -> Color(0xFF143547)
                        GraphicsQuality.BAJA -> Color(0xFF1D2428)
                    },
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = current.label.uppercase(),
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Slider(
                value = current.level.toFloat(),
                onValueChange = { raw ->
                    val target = tiers[raw.roundToInt().coerceIn(0, tiers.lastIndex)]
                    if (target != current) onSelect(target)
                },
                valueRange = 0f..3f,
                steps = 2,
                colors = SliderDefaults.colors(
                    thumbColor = AntiqueGoldBright,
                    activeTrackColor = AntiqueGoldBright,
                    inactiveTrackColor = ObsidianElevated
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("graphics_quality_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tiers.forEach { tier ->
                    val isSelected = tier == current
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) AntiqueGold.copy(alpha = 0.24f) else ObsidianElevated.copy(alpha = 0.6f),
                        label = "gfx_tier_bg"
                    )
                    val borderCol by animateColorAsState(
                        targetValue = if (isSelected) AntiqueGoldBright else ObsidianCardBorder,
                        label = "gfx_tier_border"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected && tier == GraphicsQuality.ULTRA) {
                                    Brush.verticalGradient(listOf(Color(0xFF4B2863), Color(0xFF281538)))
                                } else {
                                    Brush.verticalGradient(listOf(bg, bg))
                                }
                            )
                            .border(if (isSelected) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(12.dp))
                            .clickable { onSelect(tier) }
                            .testTag("graphics_quality_${tier.name.lowercase()}")
                    ) {
                        Text(
                            text = tier.label,
                            color = if (isSelected) AntiqueGoldBright else ParchmentText.copy(alpha = 0.78f),
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = "Aplica igual en En Casa y Online. Incluso en Ultra se reutilizan geometrías en caché para mantener fluidez en teléfonos de gama media.",
                color = MutedAsh.copy(alpha = 0.85f),
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )
        }
    }
}
