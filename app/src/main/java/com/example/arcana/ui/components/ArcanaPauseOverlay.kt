package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.GamePaceMode
import com.example.ui.theme.*

/**
 * Pantalla de pausa medieval-oscura coherente con ARCANA.
 * - En «En Casa»: detiene animaciones, sonido y temporizadores sin perder ningún progreso.
 * - En «Online»: pausa únicamente la presentación local sin pausar la sala para los demás jugadores.
 */
@Composable
fun ArcanaPauseOverlay(
    visible: Boolean,
    isOnline: Boolean,
    subtitle: String? = null,
    onContinue: () -> Unit,
    onExitMatch: () -> Unit,
    paceMode: GamePaceMode? = null,
    onPaceModeChange: ((GamePaceMode) -> Unit)? = null,
    learningModeEnabled: Boolean? = null,
    onLearningModeChange: ((Boolean) -> Unit)? = null,
    animationsEnabled: Boolean? = null,
    onAnimationsChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xDC1B1024), Color(0xEC07040A)),
                        radius = 1200f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(initialScale = 0.90f) + fadeIn(),
                exit = scaleOut(targetScale = 0.92f) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xF5150D1A),
                    border = BorderStroke(1.8.dp, AntiqueGoldBright.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .widthIn(max = 390.dp)
                        .fillMaxWidth()
                        .testTag("arcana_pause_overlay")
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(AntiqueGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Partida en pausa",
                                tint = AntiqueGoldBright,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = "PARTIDA EN PAUSA",
                            color = AntiqueGoldBright,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = subtitle ?: if (isOnline) {
                                "La sala sigue activa para los demás jugadores. Tu audio y vista están en pausa local."
                            } else {
                                "Bots, animaciones, sonido y temporizadores están detenidos. Tu progreso se conserva."
                            },
                            color = ParchmentText.copy(alpha = 0.86f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        if (paceMode != null && onPaceModeChange != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "VELOCIDAD DE PARTIDA",
                                    color = AntiqueGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    GamePaceMode.entries.forEach { mode ->
                                        val selected = mode == paceMode
                                        OutlinedButton(
                                            onClick = { onPaceModeChange(mode) },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) AntiqueGoldBright else ObsidianCardBorder
                                            ),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = if (selected) AntiqueGold.copy(alpha = 0.22f) else ObsidianElevated
                                            ),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("pause_pace_${mode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = mode.label,
                                                color = if (selected) AntiqueGoldBright else MutedAsh,
                                                fontSize = 11.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (learningModeEnabled != null && onLearningModeChange != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Modo aprendizaje", color = ParchmentText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = learningModeEnabled,
                                    onCheckedChange = onLearningModeChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianNight,
                                        checkedTrackColor = AntiqueGoldBright
                                    ),
                                    modifier = Modifier.testTag("pause_learning_switch")
                                )
                            }
                        }

                        if (animationsEnabled != null && onAnimationsChange != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Animaciones visuales", color = ParchmentText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = animationsEnabled,
                                    onCheckedChange = onAnimationsChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ObsidianNight,
                                        checkedTrackColor = AntiqueGoldBright
                                    ),
                                    modifier = Modifier.testTag("pause_animations_switch")
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        Button(
                            onClick = onContinue,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AntiqueGold,
                                contentColor = ObsidianNight
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("pause_continue_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("CONTINUAR", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        }

                        OutlinedButton(
                            onClick = onContinue,
                            border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pause_return_button")
                        ) {
                            Text(
                                "VOLVER A LA PARTIDA",
                                color = AntiqueGoldBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }

                        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.8f))

                        TextButton(
                            onClick = onExitMatch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pause_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = null,
                                tint = ArcaneCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isOnline) "SALIR DE LA SALA" else "MENÚ (GUARDAR PARTIDA)",
                                color = ArcaneCrimson,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
