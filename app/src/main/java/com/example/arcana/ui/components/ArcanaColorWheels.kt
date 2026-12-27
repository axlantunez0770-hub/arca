package com.example.arcana.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.CardColor
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val WheelColorOrder = listOf(
    CardColor.ROJO,     // 0°..90°   (bottom-right)
    CardColor.AMARILLO, // 90°..180° (bottom-left)
    CardColor.AZUL,     // 180°..270° (top-left)
    CardColor.VERDE     // 270°..360° (top-right)
)

private fun quadrantForTap(tap: Offset, size: Size): CardColor? {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val dx = tap.x - cx
    val dy = tap.y - cy
    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    val r = size.minDimension / 2f
    if (dist < r * 0.14f || dist > r * 1.05f) return null
    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    if (deg < 0.0) deg += 360.0
    val idx = ((deg / 90.0).toInt()).coerceIn(0, 3)
    return WheelColorOrder[idx]
}

/**
 * Artefacto prisma 3D interactivo para «Color Prohibido».
 * NO tiene botones rectangulares debajo: se toca directamente uno de los 4 cristales.
 */
@Composable
fun ForbiddenColorWheel(
    onSelectColor: (CardColor) -> Unit,
    modifier: Modifier = Modifier,
    wheelSize: Dp = 240.dp
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "TOCA EL CRISTAL DEL COLOR A PROHIBIR",
            color = ArcaneCrimson,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            textAlign = TextAlign.Center
        )
        ArcanaPrismColorSelector(
            onSelect = onSelectColor,
            size = wheelSize,
            isForbiddenMode = true,
            confirmDelayMs = 620L,
            testTagPrefix = "forbidden_color"
        )
    }
}

/**
 * Artefacto prisma 3D interactivo para «Carta Negra / Cambio de Color».
 * Transforma visualmente la carta comodín negra al color elegido.
 */
@Composable
fun BlackCardColorWheel(
    onSelectColor: (CardColor) -> Unit,
    modifier: Modifier = Modifier,
    disabledColor: CardColor? = null,
    wheelSize: Dp = 240.dp
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (disabledColor != null && disabledColor != CardColor.NEGRO) {
                "ELIGE UN COLOR DISTINTO A ${disabledColor.label.uppercase()}"
            } else {
                "TOCA EL CRISTAL PARA TRANSFORMAR LA CARTA"
            },
            color = AntiqueGoldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            textAlign = TextAlign.Center
        )
        ArcanaPrismColorSelector(
            onSelect = { picked ->
                if (picked != disabledColor) onSelectColor(picked)
            },
            size = wheelSize,
            disabledColor = disabledColor?.takeIf { it != CardColor.NEGRO },
            showTransformingCard = true,
            confirmDelayMs = 620L,
            testTagPrefix = "black_card_color"
        )
    }
}

/**
 * Artefacto prisma 3D interactivo para «Búsqueda Colorida», «Mala Selección» y demás flujos.
 * Permite seleccionar y cambiar libremente entre Rojo, Azul, Verde y Amarillo antes de confirmar.
 */
@Composable
fun ColorSearchWheel(
    selectedColor: CardColor?,
    onSelectColor: (CardColor) -> Unit,
    modifier: Modifier = Modifier,
    wheelSize: Dp = 216.dp
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        ArcanaPrismColorSelector(
            onSelect = onSelectColor,
            size = wheelSize,
            initialSelected = selectedColor,
            showTransformingCard = true,
            confirmDelayMs = 0L,
            testTagPrefix = "color_search"
        )
    }
}

/**
 * Diálogo obligatorio de confirmación para eliminación persistente por pulsación larga.
 */
@Composable
fun ArcanaConfirmDeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = ArcaneCrimson,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "¿ESTÁS SEGURO DE QUE QUIERES ELIMINAR ESTE REGISTRO?",
                style = MaterialTheme.typography.titleMedium,
                color = AntiqueGoldBright,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = "Esta acción eliminará el registro de forma permanente y no se podrá recuperar.",
                color = MutedAsh,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_delete_cancel")
            ) {
                Text("CANCELAR", color = ParchmentText, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = Color.White),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.4f)),
                modifier = Modifier.testTag("confirm_delete_accept")
            ) {
                Text("ELIMINAR", fontWeight = FontWeight.Bold)
            }
        }
    )
}
