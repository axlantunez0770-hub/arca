package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .testTag("arcana_pause_overlay")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(AntiqueGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Partida en pausa",
                                tint = AntiqueGoldBright,
                                modifier = Modifier.size(34.dp)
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
                                "Animaciones, sonido y temporizadores están detenidos. Tu progreso se conserva."
                            },
                            color = ParchmentText.copy(alpha = 0.86f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        Spacer(Modifier.height(4.dp))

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
