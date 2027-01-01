package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ActiveEffectType
import com.example.arcana.data.CardColor
import com.example.arcana.data.SkillId
import com.example.arcana.data.VisualEventType
import com.example.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Arquetipo visual único para cada título central de evento en la mesa.
 */
enum class TableTitleStyle(
    val accent: Color,
    val deepBg: Color,
    val secondary: Color
) {
    PERFECT_SHUFFLE(AntiqueGoldBright, Color(0xF0251806), Color(0xFFFFF3C4)),
    DOME_SHIELD(Color(0xFF56D8FF), Color(0xF0082438), Color(0xFFC2F2FF)),
    BLOOD_BOND(ArcaneCrimson, Color(0xF02D0914), Color(0xFFFF98AE)),
    FREEZE(Color(0xFF8BE8FF), Color(0xF00C283C), Color(0xFFE3F9FF)),
    CHAIN_STRIKE(Color(0xFFFF6B35), Color(0xF02E1206), Color(0xFFFFC599)),
    REVERSE(Color(0xFF56B4FF), Color(0xF00A1D36), Color(0xFFB5E0FF)),
    COLOR_CHANGE(Color(0xFFE4B956), Color(0xF01C1329), Color(0xFFA855F7)),
    RANDOMIZE(ArcaneViolet, Color(0xF01E0C38), Color(0xFFE0B8FF)),
    DEAL(AntiqueGold, Color(0xF01F160A), Color(0xFFFFDF9B)),
    CURSE(Color(0xFFB068FF), Color(0xF01D0C30), Color(0xFFDEC2FF)),
    CHAINS(Color(0xFFCBD5E1), Color(0xF0191C24), Color(0xFFE8EEF5)),
    DANGER(Color(0xFFFF4D6D), Color(0xF02B0912), Color(0xFFFFB4C2))
}

data class TableEventTitleState(
    val id: Long,
    val title: String,
    val subtitle: String? = null,
    val style: TableTitleStyle,
    val durationMs: Long = 1650L
)

/**
 * Traductor único y consistente de eventos de juego/habilidades a títulos centrales
 * para En Casa y Online (mismo título, misma secuencia y estilo en todos los dispositivos).
 */
object TableEventTitles {

    fun forSkill(skillId: SkillId, colorParam: CardColor? = null, subtitle: String? = null, id: Long): TableEventTitleState {
        return when (skillId) {
            SkillId.ROTACION_DE_MAZOS -> TableEventTitleState(id, "ROTACIÓN DE MAZOS", subtitle ?: "Intercambio de manos", TableTitleStyle.PERFECT_SHUFFLE, 1850L)
            SkillId.MEZCLA_IMPERFECTA -> TableEventTitleState(id, "MEZCLA IMPERFECTA", subtitle, TableTitleStyle.RANDOMIZE, 1750L)
            SkillId.DOMO_IMPENETRABLE -> TableEventTitleState(id, "DOMO IMPENETRABLE", subtitle, TableTitleStyle.DOME_SHIELD, 1650L)
            SkillId.VINCULO_DE_SANGRE -> TableEventTitleState(id, "VÍNCULO DE SANGRE", subtitle, TableTitleStyle.BLOOD_BOND, 1700L)
            SkillId.BAJO_CERO -> TableEventTitleState(id, "CONGELAMIENTO", subtitle, TableTitleStyle.FREEZE, 1650L)
            SkillId.GOLPE_EN_CADENA -> TableEventTitleState(id, "GOLPE EN CADENA", subtitle, TableTitleStyle.CHAIN_STRIKE, 1650L)
            SkillId.BUSQUEDA_COLORIDA -> TableEventTitleState(id, "BÚSQUEDA COLORIDA", colorParam?.label ?: subtitle, TableTitleStyle.COLOR_CHANGE, 1600L)
            SkillId.COLOR_PROHIBIDO -> TableEventTitleState(id, "COLOR PROHIBIDO", colorParam?.label ?: subtitle, TableTitleStyle.DANGER, 1650L)
            SkillId.DALTONISMO_GLOBAL -> TableEventTitleState(id, "DALTONISMO GLOBAL", subtitle, TableTitleStyle.CURSE, 1750L)
            SkillId.CADENAS_PERPETUAS -> TableEventTitleState(id, "CADENAS PERPETUAS", subtitle, TableTitleStyle.CHAINS, 1650L)
            SkillId.EPIDEMIA -> TableEventTitleState(id, "EPIDEMIA", subtitle, TableTitleStyle.CURSE, 1700L)
            SkillId.SACRIFICIO -> TableEventTitleState(id, "SACRIFICIO", subtitle ?: "Pacto de turnos", TableTitleStyle.DANGER, 1750L)
            SkillId.MALDICION_DEL_MENDIGO -> TableEventTitleState(id, "MALDICIÓN DEL MENDIGO", subtitle, TableTitleStyle.CURSE, 1650L)
            SkillId.MALA_FORTUNA -> TableEventTitleState(id, "MALA FORTUNA", subtitle, TableTitleStyle.CURSE, 1600L)
            SkillId.OJO_DE_SENU -> TableEventTitleState(id, "OJO DE SENU", subtitle, TableTitleStyle.PERFECT_SHUFFLE, 1600L)
            SkillId.DIVIDE_Y_VENCERAS -> TableEventTitleState(id, "DIVIDE Y VENCERÁS", subtitle, TableTitleStyle.PERFECT_SHUFFLE, 1650L)
            SkillId.EQUILIBRIO_PERFECTO -> TableEventTitleState(id, "EQUILIBRIO PERFECTO", subtitle, TableTitleStyle.PERFECT_SHUFFLE, 1700L)
            SkillId.RULETA_RUSA -> TableEventTitleState(id, "RULETA RUSA", subtitle, TableTitleStyle.DANGER, 1750L)
            SkillId.EL_ULTIMO -> TableEventTitleState(id, "EL ÚLTIMO", subtitle, TableTitleStyle.DANGER, 1550L)
            SkillId.QUIEN_DA_MAS -> TableEventTitleState(id, "QUIÉN DA MÁS", subtitle, TableTitleStyle.DEAL, 1600L)
            SkillId.LA_ULTIMA_MENTIRA -> TableEventTitleState(id, "LA ÚLTIMA MENTIRA", subtitle, TableTitleStyle.CURSE, 1650L)
            SkillId.JUICIO_FINAL -> TableEventTitleState(id, "JUICIO FINAL", subtitle, TableTitleStyle.DANGER, 1750L)
            SkillId.EL_MAS_AMADO -> TableEventTitleState(id, "EL MÁS AMADO", subtitle, TableTitleStyle.BLOOD_BOND, 1650L)
            SkillId.MALA_SELECCION -> TableEventTitleState(id, "MALA SELECCIÓN", subtitle, TableTitleStyle.COLOR_CHANGE, 1600L)
        }
    }

    fun forVisualEvent(eventType: VisualEventType, colorParam: CardColor? = null, id: Long): TableEventTitleState? = when (eventType) {
        VisualEventType.DECK_ROTATION -> TableEventTitleState(id, "ROTACIÓN DE MAZOS", "Manos giran", TableTitleStyle.PERFECT_SHUFFLE, 1900L)
        VisualEventType.REVERSE_DIR -> TableEventTitleState(id, "CAMBIO DE SENTIDO", null, TableTitleStyle.REVERSE, 1300L)
        VisualEventType.COLOR_CHANGE -> TableEventTitleState(id, "CAMBIO DE COLOR", colorParam?.label?.uppercase(), TableTitleStyle.COLOR_CHANGE, 1350L)
        VisualEventType.SKIP_TURN -> TableEventTitleState(id, "PIERDE TURNO", null, TableTitleStyle.DANGER, 1150L)
        VisualEventType.ROULETTE_SHOT -> null // Handled exclusively by RuletaRusaCinematicOverlay
        VisualEventType.DECK_RECYCLED -> TableEventTitleState(id, "REPARTO DE CARTAS", "Mazo reciclado", TableTitleStyle.DEAL, 1400L)
        else -> null
    }

    /** Elimina el nombre de la habilidad si aparece repetido al inicio o como subtítulo completo. */
    fun cleanSubtitle(title: String, subtitle: String?): String? {
        val raw = subtitle?.trim().orEmpty()
        if (raw.isBlank()) return null
        val t = title.trim()
        val stripped = when {
            raw.equals(t, ignoreCase = true) -> ""
            raw.startsWith("$t:", ignoreCase = true) -> raw.drop(t.length + 1).trim()
            raw.startsWith("$t ·", ignoreCase = true) -> raw.drop(t.length + 2).trim()
            raw.startsWith("$t -", ignoreCase = true) -> raw.drop(t.length + 2).trim()
            raw.startsWith("$t —", ignoreCase = true) -> raw.drop(t.length + 2).trim()
            else -> raw
        }
        return stripped.takeIf { it.isNotBlank() && !it.equals(t, ignoreCase = true) }
    }

    fun forActiveEffect(effectType: ActiveEffectType, id: Long, colorParam: CardColor? = null): TableEventTitleState? = when (effectType) {
        ActiveEffectType.DOMO_IMPENETRABLE -> TableEventTitleState(id, "DOMO IMPENETRABLE", null, TableTitleStyle.DOME_SHIELD, 1600L)
        ActiveEffectType.VINCULO_DE_SANGRE -> TableEventTitleState(id, "VÍNCULO DE SANGRE", null, TableTitleStyle.BLOOD_BOND, 1650L)
        ActiveEffectType.BAJO_CERO -> TableEventTitleState(id, "CONGELAMIENTO", null, TableTitleStyle.FREEZE, 1600L)
        ActiveEffectType.COLOR_PROHIBIDO -> TableEventTitleState(id, "COLOR PROHIBIDO", colorParam?.label?.uppercase(), TableTitleStyle.DANGER, 1600L)
        ActiveEffectType.DALTONISMO_GLOBAL -> TableEventTitleState(id, "DALTONISMO GLOBAL", null, TableTitleStyle.CURSE, 1650L)
        ActiveEffectType.MALDICION_DEL_MENDIGO -> TableEventTitleState(id, "MALDICIÓN DEL MENDIGO", null, TableTitleStyle.CURSE, 1600L)
        ActiveEffectType.MALA_FORTUNA -> TableEventTitleState(id, "MALA FORTUNA", null, TableTitleStyle.CURSE, 1550L)
        ActiveEffectType.CADENAS_PERPETUAS -> TableEventTitleState(id, "CADENAS PERPETUAS", null, TableTitleStyle.CHAINS, 1600L)
        ActiveEffectType.EPIDEMIA -> TableEventTitleState(id, "EPIDEMIA", null, TableTitleStyle.CURSE, 1600L)
    }

    fun forRandomization(id: Long): TableEventTitleState =
        TableEventTitleState(id, "ALEATORIZACIÓN", "16 habilidades", TableTitleStyle.RANDOMIZE, 1500L)

    fun forCardDeal(id: Long): TableEventTitleState =
        TableEventTitleState(id, "REPARTO DE CARTAS", null, TableTitleStyle.DEAL, 1500L)
}

/**
 * Cartel central flotante de tamaño medio para anunciar habilidades y eventos sobre la mesa 3D.
 * - No tapa las cartas ni los avatares.
 * - Se desvanece y desaparece automáticamente sin bloquear la jugabilidad.
 * - Respeta movimiento reducido.
 */
@Composable
fun TableEventTitleOverlay(
    eventTitle: TableEventTitleState?,
    isPaused: Boolean = false,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    var visibleState by remember { mutableStateOf<TableEventTitleState?>(null) }

    LaunchedEffect(eventTitle?.id, isPaused) {
        if (eventTitle == null) {
            visibleState = null
            return@LaunchedEffect
        }
        visibleState = eventTitle
        if (!isPaused) {
            delay(eventTitle.durationMs.coerceIn(900L, 2800L))
            if (visibleState?.id == eventTitle.id) {
                visibleState = null
            }
        }
    }

    val current = visibleState
    val pulseTransition = rememberInfiniteTransition(label = "title_shimmer")
    val shimmer by pulseTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = current != null,
            enter = fadeIn(tween(if (reducedMotion) 120 else 220)) +
                scaleIn(
                    initialScale = if (reducedMotion) 0.96f else 0.78f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f)
                ),
            exit = fadeOut(tween(if (reducedMotion) 140 else 320)) +
                scaleOut(targetScale = if (reducedMotion) 0.98f else 1.06f, animationSpec = tween(260))
        ) {
            val shown = current ?: return@AnimatedVisibility
            val style = shown.style
            val glowAlpha = if (reducedMotion) 0.9f else shimmer

            Box(contentAlignment = Alignment.Center) {
                // Soft elliptical aura strictly behind the badge (compact, does not dim table)
                Canvas(
                    modifier = Modifier
                        .width(240.dp)
                        .height(54.dp)
                ) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(style.accent.copy(alpha = 0.30f * glowAlpha), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.width * 0.56f
                        )
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = style.deepBg,
                    border = BorderStroke(1.6.dp, style.accent.copy(alpha = 0.88f * glowAlpha)),
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = style.accent.copy(alpha = 0.45f),
                            spotColor = style.accent.copy(alpha = 0.55f)
                        )
                        .graphicsLayer {
                            if (!reducedMotion && shown.style == TableTitleStyle.CHAIN_STRIKE) {
                                translationX = (shimmer - 0.86f) * 8f
                            }
                        }
                ) {
                    val titleSize = when {
                        shown.title.length >= 24 -> 10.5.sp
                        shown.title.length >= 20 -> 11.5.sp
                        shown.title.length >= 15 -> 13.sp
                        else -> 14.5.sp
                    }
                    val cleanSub = remember(shown.title, shown.subtitle) {
                        TableEventTitles.cleanSubtitle(shown.title, shown.subtitle)
                    }
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        style.accent.copy(alpha = 0.14f * glowAlpha),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = shown.title,
                            color = style.secondary,
                            fontSize = titleSize,
                            lineHeight = titleSize * 1.16f,
                            fontWeight = FontWeight.Black,
                            letterSpacing = if (shown.title.length >= 18) 0.7.sp else 1.1.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        if (cleanSub != null) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = cleanSub.uppercase(),
                                color = style.accent,
                                fontSize = 9.5.sp,
                                lineHeight = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
