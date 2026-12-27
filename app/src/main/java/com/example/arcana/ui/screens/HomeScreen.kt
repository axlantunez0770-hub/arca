package com.example.arcana.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.arcana.AppDestination
import com.example.arcana.ArcanaUiState
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.SkillLibrary
import com.example.arcana.ui.components.ArcanaBackground
import com.example.arcana.ui.components.ArcanaConfirmDeleteDialog
import com.example.arcana.ui.components.ArcanaTopBar
import com.example.arcana.ui.components.AudioSettingsDialog
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_arcana_hero) else null
    var showAudioDialog by remember { mutableStateOf(false) }
    var pendingDeleteKey by remember { mutableStateOf<String?>(null) }

    ArcanaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArcanaTopBar(
                title = "ARCANA REMIX",
                subtitle = "Edición II · 112 Cartas · ${SkillLibrary.IMPLEMENTED_COUNT} Habilidades",
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() },
                actions = {
                    IconButton(
                        onClick = { viewModel.openSettings() },
                        modifier = Modifier.testTag("home_open_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configuración y audio",
                            tint = AntiqueGold
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Artwork Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.5.dp, ArcaneShield.copy(alpha = 0.78f), RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_arcana_hero,
                        contentDescription = stringResource(R.string.desc_arcana_emblem),
                        placeholder = previewHero,
                        error = previewHero,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x220B1A2B), Color(0x440B1A2B), Color(0xEC0B1A2B))
                                )
                            )
                    )
                    Surface(
                        color = ArcaneShield.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, ArcaneShield.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "EDICIÓN II · v2.0",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "ARCANA REMIX",
                            style = MaterialTheme.typography.displaySmall,
                            color = AntiqueGoldBright
                        )
                        Text(
                            text = "El destino se sella en cada carta",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentText.copy(alpha = 0.88f)
                        )
                    }
                }

                // Two Primary Pillars: JUGAR and SOLO HERRAMIENTA
                ArcanaModeCard(
                    title = stringResource(R.string.mode_play),
                    subtitle = "Partida digital completa · En Casa (2–8 jug.) o Online",
                    badge = "DIGITAL",
                    icon = Icons.Rounded.Style,
                    accent = AntiqueGoldBright,
                    testTag = "home_play_button",
                    onClick = { viewModel.navigateTo(AppDestination.PlayModePicker) }
                )

                ArcanaModeCard(
                    title = stringResource(R.string.mode_tool),
                    subtitle = "Asistente para mesa física real · Turnos, efectos y habilidades",
                    badge = "MESA FÍSICA",
                    icon = Icons.Rounded.AutoStories,
                    accent = ArcaneShield,
                    testTag = "home_tool_button",
                    onClick = { viewModel.navigateTo(AppDestination.SoloTool) }
                )

                ArcanaModeCard(
                    title = "CATÁLOGO DE HABILIDADES",
                    subtitle = "Consulta las ${SkillLibrary.IMPLEMENTED_COUNT} habilidades oficiales · Instantáneas, temporales, efectos y duración",
                    badge = "BIBLIOTECA",
                    icon = Icons.Rounded.MenuBook,
                    accent = AntiqueGold,
                    testTag = "home_catalog_button",
                    onClick = { viewModel.navigateTo(AppDestination.SkillCatalog) }
                )

                // Resume Saved Sessions (Room persistence!)
                if (uiState.hasSavedEnCasa || uiState.hasSavedTool) {
                    Text(
                        text = "PARTIDAS GUARDADAS",
                        style = MaterialTheme.typography.labelLarge,
                        color = AntiqueGold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (uiState.hasSavedEnCasa) {
                        ResumeSessionRow(
                            title = "Continuar En Casa",
                            subtitle = "${uiState.savedEnCasaLabel} · Mantén pulsado para eliminar",
                            accent = AntiqueGold,
                            testTag = "resume_en_casa_row",
                            onClick = { viewModel.resumeSavedEnCasa() },
                            onLongClick = { pendingDeleteKey = "en_casa" }
                        )
                    }
                    if (uiState.hasSavedTool) {
                        ResumeSessionRow(
                            title = "Continuar Solo Herramienta",
                            subtitle = "${uiState.savedToolLabel} · Mantén pulsado para eliminar",
                            accent = ArcaneShield,
                            testTag = "resume_tool_row",
                            onClick = { viewModel.resumeSavedTool() },
                            onLongClick = { pendingDeleteKey = "solo_tool" }
                        )
                    }
                }

                // Quick Stats Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniStatPill("112", "Cartas", Modifier.weight(1f))
                    MiniStatPill("${SkillLibrary.IMPLEMENTED_COUNT}/${SkillLibrary.TOTAL_SLOTS}", "Habilidades", Modifier.weight(1f))
                    MiniStatPill("2–8", "Jugadores", Modifier.weight(1f))
                }
            }
        }
    }

    if (showAudioDialog) {
        AudioSettingsDialog(
            settings = uiState.audioSettings,
            onSfxChange = { viewModel.setSfxVolume(it) },
            onMusicChange = { viewModel.setMusicVolume(it) },
            onToggleMute = { viewModel.toggleMute() },
            onDismiss = { showAudioDialog = false }
        )
    }

    if (pendingDeleteKey != null) {
        ArcanaConfirmDeleteDialog(
            onConfirm = {
                when (pendingDeleteKey) {
                    "en_casa" -> viewModel.deleteSavedEnCasa()
                    "solo_tool" -> viewModel.deleteSavedTool()
                }
                pendingDeleteKey = null
            },
            onDismiss = { pendingDeleteKey = null }
        )
    }
}

@Composable
private fun ArcanaModeCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(30.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = badge,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(title, style = MaterialTheme.typography.titleLarge, color = ParchmentText)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedAsh)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = accent)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResumeSessionRow(
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.History, contentDescription = null, tint = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = ParchmentText, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MutedAsh, fontSize = 12.sp)
            }
            Text("ABRIR", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MiniStatPill(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianCardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(label, color = MutedAsh, fontSize = 11.sp)
        }
    }
}

@Composable
fun PlayModePickerScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "JUGAR",
                subtitle = "Elige modalidad de partida",
                onBack = { viewModel.goBack() },
                muted = uiState.audioSettings.muted,
                onToggleMute = { viewModel.toggleMute() }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ArcanaModeCard(
                    title = stringResource(R.string.mode_en_casa),
                    subtitle = "2 a 8 jugadores en un mismo dispositivo · Humanos y Bots · Manos privadas",
                    badge = "LOCAL",
                    icon = Icons.Rounded.Groups,
                    accent = AntiqueGoldBright,
                    testTag = "play_en_casa_button",
                    onClick = { viewModel.navigateTo(AppDestination.SetupMatch) }
                )
                ArcanaModeCard(
                    title = stringResource(R.string.mode_online),
                    subtitle = "Salas privadas de 5 dígitos · Sincronización en tiempo real · Humanos y Bots",
                    badge = "INTERNET",
                    icon = Icons.Rounded.Public,
                    accent = ArcaneViolet,
                    testTag = "play_online_button",
                    onClick = { viewModel.navigateTo(AppDestination.OnlineInfo) }
                )
            }
        }
    }
}

@Composable
fun OnlineInfoScreen(
    uiState: ArcanaUiState,
    viewModel: ArcanaViewModel
) {
    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "ONLINE",
                subtitle = "Arquitectura de sincronización privada",
                onBack = { viewModel.goBack() }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ArcaneViolet.copy(alpha = 0.2f))
                        .border(1.5.dp, ArcaneViolet, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(38.dp))
                }
                Text(
                    "BACKEND EN LA NUBE DESACTIVADO",
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGoldBright,
                    textAlign = TextAlign.Center
                )
                Text(
                    uiState.onlineAvailability.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MutedAsh,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Contrato ya implementado:", color = ArcaneShield, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("• Proyección privada OnlinePlayerView por cliente.", color = ParchmentText, fontSize = 12.sp)
                        Text("• Ningún dispositivo recibe manos ajenas.", color = ParchmentText, fontSize = 12.sp)
                        Text("• Mismo motor central ArcanaGameEngine.", color = ParchmentText, fontSize = 12.sp)
                        Text("• Soporte para reconexión y bots.", color = ParchmentText, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = { viewModel.navigateTo(AppDestination.SetupMatch) },
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("JUGAR EN CASA AHORA", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
