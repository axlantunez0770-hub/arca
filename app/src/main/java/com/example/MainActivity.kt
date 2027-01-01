package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.arcana.ui.components.LocalGraphicsQuality
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.arcana.AppDestination
import com.example.arcana.ArcanaViewModel
import com.example.arcana.ui.screens.*
import com.example.ui.theme.AntiqueGoldBright
import com.example.ui.theme.ArcanaTheme
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ParchmentText

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ArcanaTheme {
                val viewModel: ArcanaViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.statusToast) {
                    val msg = uiState.statusToast ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearToast()
                }

                // BackHandler for every secondary destination
                BackHandler(enabled = uiState.destination != AppDestination.Home) {
                    viewModel.goBack()
                }

                CompositionLocalProvider(LocalGraphicsQuality provides uiState.gameSettings.graphicsQuality) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = uiState.destination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "arcana_nav"
                    ) { dest ->
                        when (dest) {
                            AppDestination.Home -> HomeScreen(uiState, viewModel)
                            AppDestination.PlayModePicker -> PlayModePickerScreen(uiState, viewModel)
                            AppDestination.SetupMatch -> SetupMatchScreen(uiState, viewModel)
                            AppDestination.SkillLibrary -> SkillLibraryScreen(uiState, viewModel)
                            AppDestination.SkillCatalog -> SkillCatalogScreen(uiState, viewModel)
                            AppDestination.RandomizationCeremony -> RandomizationCeremonyScreen(uiState, viewModel)
                            AppDestination.ManualSwipeSelection -> ManualSwipeSelectionScreen(uiState, viewModel)
                            AppDestination.EnCasaGame -> EnCasaGameScreen(uiState, viewModel)
                            AppDestination.OnlineInfo -> OnlineModeScreen(viewModel)
                            AppDestination.SoloTool -> SoloToolScreen(uiState, viewModel)
                            AppDestination.Settings -> SettingsScreen(uiState, viewModel)
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = ObsidianElevated,
                            contentColor = ParchmentText,
                            actionColor = AntiqueGoldBright
                        )
                    }
                }
                }
            }
        }
    }
}
