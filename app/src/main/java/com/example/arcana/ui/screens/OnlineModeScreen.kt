package com.example.arcana.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.arcana.ArcanaViewModel
import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import com.example.arcana.online.*
import com.example.arcana.ui.components.ArcanaBackground
import com.example.arcana.ui.components.ArcanaCardView
import com.example.arcana.ui.components.ArcanaTableView
import com.example.arcana.ui.components.ArcanaTopBar
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

private val SeatAvatarColors = listOf(
    AntiqueGoldBright, ArcaneViolet, ArcaneShield, ArcaneCrimson,
    ArcaneAmber, Color(0xFF42A5F5), Color(0xFFFF8A65), Color(0xFFEC407A)
)

@Composable
fun OnlineModeScreen(
    arcanaViewModel: ArcanaViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isFirebaseConfigured = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    var currentUser by remember {
        mutableStateOf(if (isFirebaseConfigured) Firebase.auth.currentUser else null)
    }
    var authError by remember {
        mutableStateOf<String?>(
            if (isFirebaseConfigured) null
            else "Firebase no está configurado todavía. Agrega app/google-services.json para habilitar las salas online."
        )
    }
    var authLoading by remember { mutableStateOf(false) }

    DisposableEffect(isFirebaseConfigured) {
        if (!isFirebaseConfigured) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(isFirebaseConfigured) {
        if (isFirebaseConfigured && currentUser == null) {
            attemptSilentGoogleSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {}
            )
        }
    }

    val user = currentUser
    if (user == null) {
        OnlineAuthGateScreen(
            isLoading = authLoading,
            errorMessage = authError,
            onBack = { arcanaViewModel.goBack() },
            onSignInClick = {
                authLoading = true
                authError = null
                launchInteractiveGoogleSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onSuccess = {
                        authLoading = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onCancelled = { authLoading = false },
                    onError = { msg ->
                        authLoading = false
                        authError = msg
                    }
                )
            }
        )
    } else {
        key(user.uid) {
            val onlineVm: OnlineViewModel = viewModel(
                key = user.uid,
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        OnlineViewModel(
                            context = context.applicationContext,
                            selfUid = user.uid,
                            initialName = user.displayName ?: "Arcano",
                            audio = arcanaViewModel.audio,
                            onSettingsChanged = { profile ->
                                arcanaViewModel.updateGameSettings { current ->
                                    current.copy(
                                        animationsEnabled = profile.animationsEnabled,
                                        reducedMotion = profile.reducedMotion,
                                        muted = profile.muted,
                                        sfxVolume = profile.sfxVolume,
                                        turnReminderVibrationEnabled = profile.turnReminderVibrationEnabled
                                    )
                                }
                            }
                        ) as T
                }
            )
            val socialVm: OnlineSocialViewModel = viewModel(
                key = "social_${user.uid}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        OnlineSocialViewModel(
                            context = context.applicationContext,
                            selfUid = user.uid
                        ) as T
                }
            )
            val state by onlineVm.uiState.collectAsStateWithLifecycle()
            val socialState by socialVm.uiState.collectAsStateWithLifecycle()
            val arcanaState by arcanaViewModel.uiState.collectAsStateWithLifecycle()
            val room = state.room
            var showFriendsDialog by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, onlineVm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> onlineVm.markPaused()
                        Lifecycle.Event.ON_RESUME -> onlineVm.onResumedFromBackground()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(state.displayName, state.defaultCharacterId, state.avatarColorIndex, room?.roomCode, room?.status) {
                socialVm.syncIdentity(
                    displayName = state.displayName,
                    characterId = state.defaultCharacterId,
                    avatarColorIndex = state.avatarColorIndex,
                    activeRoomCode = room?.roomCode,
                    inGame = room?.status == OnlineRoomStatus.PLAYING
                )
            }

            LaunchedEffect(state.errorMessage) {
                if (state.errorMessage != null) {
                    delay(ArcanaTiming.readingDurationMs(state.errorMessage!!))
                    onlineVm.clearError()
                }
            }
            LaunchedEffect(state.infoMessage) {
                if (state.infoMessage != null) {
                    delay(ArcanaTiming.readingDurationMs(state.infoMessage!!))
                    onlineVm.clearInfo()
                }
            }
            LaunchedEffect(socialState.socialMessage, socialState.socialError) {
                if (socialState.socialMessage != null || socialState.socialError != null) {
                    delay(3500L)
                    socialVm.clearNotices()
                }
            }

            when {
                room == null -> OnlineLobbyHubScreen(
                    state = state,
                    socialState = socialState,
                    onlineVm = onlineVm,
                    socialVm = socialVm,
                    onOpenFriends = { showFriendsDialog = true },
                    onAcceptInvite = { inv ->
                        socialVm.markInviteAccepted(inv)
                        onlineVm.joinRoom(inv.roomCode)
                    },
                    onBack = { arcanaViewModel.goBack() },
                    onSignOut = {
                        socialVm.setOfflineNow()
                        signOutArcanaOnline(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
                room.status == OnlineRoomStatus.WAITING -> OnlineWaitingRoomScreen(
                    room = room,
                    selfUid = user.uid,
                    state = state,
                    socialState = socialState,
                    confirmedSkills = arcanaState.confirmedMatchSkills,
                    allSkills = arcanaState.skills,
                    onlineVm = onlineVm,
                    onOpenFriends = { showFriendsDialog = true },
                    onOpenRoomChat = { socialVm.setRoomChatOpen(true) },
                    onBack = { onlineVm.leaveCurrentRoom() }
                )
                else -> OnlineGameTableScreen(
                    room = room,
                    selfUid = user.uid,
                    myHand = state.myPrivateHand,
                    errorMessage = state.errorMessage,
                    activeSkillPresentation = state.activeSkillPresentation,
                    skillAudio = arcanaViewModel.audio.skillAudio,
                    socialState = socialState,
                    onOpenRoomChat = { socialVm.setRoomChatOpen(true) },
                    onlineVm = onlineVm,
                    onLeave = { onlineVm.leaveCurrentRoom() }
                )
            }

            if (showFriendsDialog) {
                FriendsAndInvitesDialog(
                    socialState = socialState,
                    socialVm = socialVm,
                    currentRoomCode = room?.takeIf { it.status == OnlineRoomStatus.WAITING }?.roomCode,
                    onAcceptInvite = { inv ->
                        showFriendsDialog = false
                        socialVm.markInviteAccepted(inv)
                        onlineVm.joinRoom(inv.roomCode)
                    },
                    onDismiss = { showFriendsDialog = false }
                )
            }

            socialState.activeDirectFriend?.let { friend ->
                CompactChatDialog(
                    title = friend.displayName,
                    subtitle = "Chat privado con amigo",
                    messages = socialState.directMessages,
                    selfUid = user.uid,
                    errorText = socialState.socialError,
                    onSend = { text, onSent -> socialVm.sendDirectMessage(text, onSent) },
                    onDismiss = { socialVm.closeDirectChat() }
                )
            }

            if (socialState.isRoomChatOpen && room != null) {
                CompactChatDialog(
                    title = "Chat Sala ${room.roomCode}",
                    subtitle = "${room.players.size} participantes",
                    messages = socialState.roomMessages,
                    selfUid = user.uid,
                    errorText = socialState.socialError,
                    onSend = { text, onSent -> socialVm.sendRoomMessage(text, onSent) },
                    onDismiss = { socialVm.setRoomChatOpen(false) }
                )
            }
        }
    }
}

@Composable
private fun OnlineAuthGateScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSignInClick: () -> Unit
) {
    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(title = "ONLINE", subtitle = "Acceso seguro a salas privadas", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(ArcaneViolet.copy(alpha = 0.22f))
                        .border(1.5.dp, AntiqueGoldBright, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(44.dp))
                }
                Text(
                    "SALAS PRIVADAS EN LÍNEA",
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGoldBright,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Juega con amigos en cualquier ciudad o país usando un código único de 5 dígitos. Tus cartas se mantienen privadas en todo momento.",
                    color = MutedAsh,
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp
                )
                if (errorMessage != null) {
                    Surface(
                        color = ArcaneCrimson.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ArcaneCrimson)
                    ) {
                        Text(errorMessage, color = ParchmentText, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    }
                }
                Button(
                    onClick = onSignInClick,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("online_google_signin_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = ObsidianNight, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Login, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("INICIAR SESIÓN CON GOOGLE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineLobbyHubScreen(
    state: OnlineUiState,
    socialState: SocialUiState,
    onlineVm: OnlineViewModel,
    socialVm: OnlineSocialViewModel,
    onOpenFriends: () -> Unit,
    onAcceptInvite: (GameInvitation) -> Unit,
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "ONLINE",
                subtitle = "Salas privadas de 5 dígitos",
                onBack = onBack,
                actions = {
                    BadgedBox(
                        badge = {
                            if (socialState.pendingBadgeCount > 0) {
                                Badge(containerColor = ArcaneCrimson) {
                                    Text("${socialState.pendingBadgeCount}", fontSize = 9.sp)
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onOpenFriends, modifier = Modifier.testTag("online_open_friends_button")) {
                            Icon(Icons.Rounded.Group, contentDescription = "Amigos", tint = AntiqueGoldBright)
                        }
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Cerrar sesión", tint = MutedAsh)
                    }
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                state.errorMessage?.let { msg -> StatusBanner(msg, ArcaneCrimson) }
                state.infoMessage?.let { msg -> StatusBanner(msg, ArcaneShield) }

                // Pending Game Invitations Banner
                if (socialState.incomingInvites.isNotEmpty()) {
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, AntiqueGoldBright),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("INVITACIONES PENDIENTES", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            socialState.incomingInvites.forEach { inv ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${inv.fromName} te invitó", color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Sala ${inv.roomCode}", color = MutedAsh, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { socialVm.rejectGameInvite(inv) }) {
                                        Text("NO", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = { onAcceptInvite(inv) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("ENTRAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Profile & persistent customization card
                var expandPreferences by remember { mutableStateOf(false) }
                val defaultChar = remember(state.defaultCharacterId) {
                    ArcanaCharacters.resolve(state.defaultCharacterId, state.avatarColorIndex)
                }
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            com.example.arcana.ui.components.CharacterPortraitBox(
                                character = defaultChar,
                                selected = true,
                                modifier = Modifier.size(52.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text("TU IDENTIDAD Y PERFIL", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "Personaje favorito: ${defaultChar.defaultName}",
                                    color = defaultChar.glow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { expandPreferences = !expandPreferences },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    if (expandPreferences) "OCULTAR" else "AJUSTAR",
                                    color = AntiqueGoldBright,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        OutlinedTextField(
                            value = state.displayName,
                            onValueChange = { onlineVm.updateDisplayName(it) },
                            label = { Text("Nombre de cuenta") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("online_name_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SeatAvatarColors.forEachIndexed { idx, color ->
                                val selected = state.avatarColorIndex == idx
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(if (selected) 2.5.dp else 0.dp, ParchmentText, CircleShape)
                                        .clickable { onlineVm.updateAvatarColor(idx) }
                                )
                            }
                        }
                        AnimatedVisibility(visible = expandPreferences) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = ObsidianCardBorder)
                                Text("Personaje predeterminado (puedes cambiarlo en cada sala)", color = MutedAsh, fontSize = 11.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ArcanaCharacters.ALL, key = { it.id }) { ch ->
                                        val isPicked = ch.id == state.defaultCharacterId
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(62.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onlineVm.updateDefaultCharacter(ch.id) }
                                                .padding(vertical = 2.dp)
                                        ) {
                                            com.example.arcana.ui.components.CharacterPortraitBox(
                                                character = ch,
                                                selected = isPicked,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Text(
                                                ch.defaultName,
                                                color = if (isPicked) AntiqueGoldBright else MutedAsh,
                                                fontSize = 9.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = ObsidianCardBorder)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Animaciones de mesa", color = ParchmentText, fontSize = 12.sp)
                                    Switch(
                                        checked = state.animationsEnabled,
                                        onCheckedChange = { onlineVm.updateVisualPreferences(animationsEnabled = it) }
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Movimiento reducido", color = ParchmentText, fontSize = 12.sp)
                                    Switch(
                                        checked = state.reducedMotion,
                                        onCheckedChange = { onlineVm.updateVisualPreferences(reducedMotion = it) }
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Silenciar audio", color = ParchmentText, fontSize = 12.sp)
                                    Switch(
                                        checked = state.muted,
                                        onCheckedChange = { onlineVm.updateAudioPreferences(muted = it) }
                                    )
                                }
                                Column {
                                    Text("Volumen SFX: ${(state.sfxVolume * 100).toInt()}%", color = ParchmentText, fontSize = 12.sp)
                                    Slider(
                                        value = state.sfxVolume,
                                        onValueChange = { onlineVm.updateAudioPreferences(sfxVolume = it) },
                                        valueRange = 0f..1f
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Vibración de aviso de turno", color = ParchmentText, fontSize = 12.sp)
                                    Switch(
                                        checked = state.turnReminderVibrationEnabled,
                                        onCheckedChange = { onlineVm.updateAudioPreferences(vibrationEnabled = it) }
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onlineVm.saveProfileToCloud() },
                                    enabled = !state.isProfileSaving,
                                    border = BorderStroke(1.dp, AntiqueGoldBright.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("online_save_profile_button")
                                ) {
                                    if (state.isProfileSaving) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AntiqueGoldBright)
                                    } else {
                                        Text("GUARDAR PERFIL", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        var expandCareer by remember { mutableStateOf(false) }
                        val career = state.careerStats
                        HorizontalDivider(color = ObsidianCardBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandCareer = !expandCareer }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("online_career_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "ESTADÍSTICAS HISTÓRICAS",
                                    color = AntiqueGoldBright,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${career.gamesPlayed} partidas · ${career.wins}V / ${career.losses}D · ${career.winRatePercent}%",
                                    color = MutedAsh,
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = if (expandCareer) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expandCareer) "Ocultar estadísticas históricas" else "Mostrar estadísticas históricas",
                                tint = AntiqueGoldBright
                            )
                        }
                        AnimatedVisibility(visible = expandCareer) {
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth().testTag("online_career_card")
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Historial acumulado de tu cuenta online (separado del REGISTRO DE LA PARTIDA actual).",
                                        color = MutedAsh,
                                        fontSize = 10.5.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        CareerMetricPill("PARTIDAS", "${career.gamesPlayed}", ParchmentText)
                                        CareerMetricPill("VICTORIAS", "${career.wins}", ArcaneShield)
                                        CareerMetricPill("DERROTAS", "${career.losses}", ArcaneCrimson)
                                        CareerMetricPill("ÉXITO", "${career.winRatePercent}%", AntiqueGoldBright)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text("Cartas jugadas: ${career.totalCardsPlayed}", color = ParchmentText, fontSize = 11.sp)
                                        Text("Habilidades: ${career.totalSkillsUsed}", color = ParchmentText, fontSize = 11.sp)
                                    }
                                    if (career.recentMatches.isEmpty()) {
                                        Text(
                                            "Aún no tienes partidas online finalizadas registradas.",
                                            color = MutedAsh,
                                            fontSize = 11.sp
                                        )
                                    } else {
                                        HorizontalDivider(color = ObsidianCardBorder)
                                        Text("ÚLTIMAS PARTIDAS", color = AntiqueGoldBright, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        career.recentMatches.take(5).forEach { m ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        "${if (m.won) "Victoria" else "Derrota"} · Sala ${m.roomCode.ifBlank { "—" }}",
                                                        color = if (m.won) ArcaneShield else ArcaneCrimson,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    val meta = buildString {
                                                        append("${m.playerCount} jug. · ${m.cardsPlayed} cartas · ${m.skillsUsed} hab.")
                                                        if (m.awardTitle.isNotBlank()) append(" · ${m.awardTitle}")
                                                    }
                                                    Text(meta, color = MutedAsh, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // CREATE ROOM
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.6f))
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("CREAR SALA PRIVADA", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Genera un código único de 5 dígitos. Podrás agregar bots y empezar con 2 a 8 jugadores.", color = MutedAsh, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Máx. jugadores:", color = ParchmentText, fontSize = 12.sp)
                            (2..8).forEach { count ->
                                val active = state.maxPlayersToCreate == count
                                FilterChip(
                                    selected = active,
                                    onClick = { onlineVm.updateMaxPlayers(count) },
                                    label = { Text("$count", fontSize = 11.sp) }
                                )
                            }
                        }
                        Button(
                            onClick = { onlineVm.createRoom() },
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("online_create_room_button")
                        ) {
                            Icon(Icons.Rounded.AddCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("CREAR SALA", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // JOIN ROOM
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, ArcaneViolet.copy(alpha = 0.65f))
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("UNIRSE A SALA", color = ArcaneViolet, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        OutlinedTextField(
                            value = state.joinCodeInput,
                            onValueChange = { onlineVm.updateJoinCode(it) },
                            label = { Text("Código de 5 dígitos") },
                            placeholder = { Text("Ej. 48291") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("online_join_code_input")
                        )
                        Button(
                            onClick = { onlineVm.joinRoom() },
                            enabled = !state.isBusy && state.joinCodeInput.length == 5,
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = ParchmentText),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("online_join_room_button")
                        ) {
                            Icon(Icons.Rounded.MeetingRoom, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("UNIRSE A SALA", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // RECONNECT ACTIVE ROOMS
                val activeRooms = state.myActiveRooms.filter { it.status != OnlineRoomStatus.FINISHED }
                if (activeRooms.isNotEmpty()) {
                    Text("TUS SALAS ACTIVAS (RECONEXIÓN)", color = ArcaneShield, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    activeRooms.forEach { r ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onlineVm.attachRoom(r.roomCode) },
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ArcaneShield.copy(alpha = 0.5f))
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("SALA ${r.roomCode}", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
                                    Text("${r.players.size}/${r.maxPlayers} · ${if (r.status == OnlineRoomStatus.PLAYING) "En curso" else "En espera"}", color = MutedAsh, fontSize = 12.sp)
                                }
                                Text("ENTRAR", color = ArcaneShield, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineWaitingRoomScreen(
    room: OnlineRoomSnapshot,
    selfUid: String,
    state: OnlineUiState,
    socialState: SocialUiState,
    confirmedSkills: List<Int>,
    allSkills: List<SkillSlot>,
    onlineVm: OnlineViewModel,
    onOpenFriends: () -> Unit,
    onOpenRoomChat: () -> Unit,
    onBack: () -> Unit
) {
    val isHost = room.hostUid == selfUid
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var editingOnlineSeatId by remember { mutableStateOf<String?>(null) }
    var useCustomSkills by remember { mutableStateOf(false) }
    var showSelectedSkills by remember { mutableStateOf(false) }

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(
                title = "SALA ${room.roomCode}",
                subtitle = "Esperando jugadores",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onOpenFriends, modifier = Modifier.testTag("waiting_invite_friends_button")) {
                        Icon(Icons.Rounded.PersonAddAlt, contentDescription = "Invitar amigos", tint = AntiqueGoldBright)
                    }
                    BadgedBox(
                        badge = {
                            if (socialState.unreadRoomCount > 0) {
                                Badge(containerColor = ArcaneCrimson) {
                                    Text("${socialState.unreadRoomCount}", fontSize = 9.sp)
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onOpenRoomChat, modifier = Modifier.testTag("waiting_room_chat_button")) {
                            Icon(Icons.Rounded.Chat, contentDescription = "Chat de sala", tint = ArcaneShield)
                        }
                    }
                }
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .align(Alignment.CenterHorizontally)
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                item {
                    state.errorMessage?.let { StatusBanner(it, ArcaneCrimson) }
                    state.infoMessage?.let { StatusBanner(it, ArcaneShield) }
                }

                // Giant 5-digit code + copy + share
                item {
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.5.dp, AntiqueGoldBright),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("CÓDIGO DE SALA", color = MutedAsh, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text(
                                room.roomCode,
                                color = AntiqueGoldBright,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 8.sp,
                                modifier = Modifier.testTag("online_room_code_display")
                            )
                            Text("${room.players.size} / ${room.maxPlayers} lugares ocupados · ${room.maxPlayers - room.players.size} disponibles", color = ArcaneShield, fontSize = 12.sp)
                            Text("Reparto inicial: ${DeckFactory.CARDS_PER_PLAYER} cartas · Hasta ${DeckFactory.MAX_DECK_RECYCLES} reciclajes de mazo", color = MutedAsh, fontSize = 11.sp, textAlign = TextAlign.Center)
                            var copied by remember(room.roomCode) { mutableStateOf(false) }
                            LaunchedEffect(copied) {
                                if (copied) { delay(2000L); copied = false }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(room.roomCode))
                                        copied = true
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copied) "COPIADO" else "COPIAR")
                                }
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Únete a mi partida privada de ARCANA con el código: ${room.roomCode}")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Compartir código de sala"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("COMPARTIR")
                                }
                            }
                        }
                    }
                }

                items(room.players.indices.toList(), key = { room.players[it].id }) { seatIdx ->
                    val seat = room.players[seatIdx]
                    val seatIsHost = seat.uid.isNotBlank() && seat.uid == room.hostUid
                    val canEditSeat = seat.uid == selfUid || (seat.isBot && isHost)
                    val resolvedChar = remember(seat.characterId, seatIdx) {
                        ArcanaCharacters.resolve(seat.characterId.ifBlank { null }, seatIdx)
                    }
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (seatIsHost) AntiqueGold else ObsidianCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            com.example.arcana.ui.components.CharacterPortraitBox(
                                character = resolvedChar,
                                selected = seat.uid == selfUid,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (canEditSeat) Modifier.clickable { editingOnlineSeatId = seat.id } else Modifier
                                    )
                                    .testTag("online_seat_avatar_$seatIdx")
                            )
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(seat.name, color = ParchmentText, fontWeight = FontWeight.SemiBold)
                                    if (seatIsHost) Text("ANFITRIÓN", color = AntiqueGoldBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    if (seat.isBot) Text("BOT ${seat.difficulty.label.uppercase()}", color = ArcaneViolet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "${resolvedChar.defaultName} · " + if (seat.connected) "● Conectado" else "○ Desconectado",
                                    color = if (seat.connected) ArcaneShield else MutedAsh,
                                    fontSize = 11.sp
                                )
                            }
                            if (isHost && seat.isBot) {
                                IconButton(onClick = { onlineVm.removeBot(seat.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Quitar bot", tint = ArcaneCrimson)
                                }
                            }
                        }
                    }
                }

                if (isHost && room.players.size < room.maxPlayers) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotDifficulty.entries.forEach { diff ->
                                OutlinedButton(
                                    onClick = { onlineVm.addBot(diff) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("+ Bot ${diff.label}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                if (isHost) {
                    item {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("REGLAS DE LA SALA", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Botón manual «TERMINÉ MI TURNO»", color = ParchmentText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Muestra el botón grande al finalizar cada turno.", color = MutedAsh, fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = state.manualEndTurnDraft,
                                        onCheckedChange = { onlineVm.updateManualEndTurnDraft(it) }
                                    )
                                }
                                HorizontalDivider(color = ObsidianCardBorder)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilterChip(
                                        selected = !useCustomSkills,
                                        onClick = { useCustomSkills = false },
                                        label = { Text("Aleatorias (16)", fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = useCustomSkills && confirmedSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS,
                                        onClick = { if (confirmedSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS) useCustomSkills = true },
                                        enabled = confirmedSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS,
                                        label = { Text("Mis 16 (${confirmedSkills.size}/16)", fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (confirmedSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
                                    TextButton(onClick = { showSelectedSkills = true }) {
                                        Text("VER MIS 16 HABILIDADES (1–16)", color = AntiqueGoldBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isHost) {
                    Button(
                        onClick = {
                            val chosen = if (useCustomSkills && confirmedSkills.size == SkillLibrary.REQUIRED_MATCH_SKILLS) {
                                confirmedSkills
                            } else emptyList()
                            onlineVm.startOnlineMatch(
                                manualEndTurn = state.manualEndTurnDraft,
                                customSkillSlots = chosen
                            )
                        },
                        enabled = !state.isBusy && room.players.size >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("online_start_match_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("INICIAR PARTIDA (${room.players.size})", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("Esperando a que el anfitrión inicie la partida…", color = MutedAsh, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("SALIR DE LA SALA", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    editingOnlineSeatId?.let { targetSeatId ->
        val idx = room.players.indexOfFirst { it.id == targetSeatId }
        val targetSeat = room.players.getOrNull(idx)
        if (targetSeat != null) {
            val occupied = remember(room.players) {
                room.players.mapIndexed { sIdx, s ->
                    val chId = ArcanaCharacters.resolve(s.characterId.ifBlank { null }, sIdx).id
                    chId to com.example.arcana.ui.components.OccupiedCharacterInfo(
                        holderId = s.id,
                        holderName = s.name,
                        isBot = s.isBot
                    )
                }.toMap()
            }
            com.example.arcana.ui.components.CharacterPickerDialog(
                targetPlayerId = targetSeat.id,
                currentParticipantName = targetSeat.name,
                currentCharacterId = targetSeat.characterId.ifBlank { null },
                fallbackSeatIndex = idx.coerceAtLeast(0),
                occupiedByCharacterId = occupied,
                onSelectCharacter = { ch, updatedName ->
                    val asPlayers = room.players.mapIndexed { sIdx, s ->
                        Player(
                            id = s.id,
                            name = s.name,
                            type = if (s.isBot) PlayerType.BOT else PlayerType.HUMAN,
                            difficulty = s.difficulty,
                            characterId = s.characterId.ifBlank { ArcanaCharacters.resolve(null, sIdx).id }
                        )
                    }
                    when (val check = ArcanaCharacters.selectCharacter(asPlayers, targetSeat.id, ch.id)) {
                        is CharacterSelectionResult.OccupiedByHuman ->
                            "Personaje ocupado por ${check.holderName}. Elige otro."
                        is CharacterSelectionResult.Applied -> {
                            onlineVm.updateSeatCharacter(targetSeat.id, ch.id, updatedName)
                            null
                        }
                    }
                },
                onRandomize = {
                    val asPlayers = room.players.mapIndexed { sIdx, s ->
                        Player(
                            id = s.id,
                            name = s.name,
                            type = if (s.isBot) PlayerType.BOT else PlayerType.HUMAN,
                            difficulty = s.difficulty,
                            characterId = s.characterId.ifBlank { ArcanaCharacters.resolve(null, sIdx).id }
                        )
                    }
                    val res = ArcanaCharacters.randomizeForPlayer(asPlayers, targetSeat.id, assignDefaultName = true)
                    res.assignedCharacter to res.assignedCharacter.defaultName
                },
                onDismiss = { editingOnlineSeatId = null }
            )
        }
    }

    if (showSelectedSkills) {
        com.example.arcana.ui.components.Selected16Dialog(allSkills, confirmedSkills) {
            showSelectedSkills = false
        }
    }
}

@Composable
private fun OnlineGameTableScreen(
    room: OnlineRoomSnapshot,
    selfUid: String,
    myHand: List<ArcanaCard>,
    errorMessage: String?,
    activeSkillPresentation: SkillPresentationState?,
    skillAudio: com.example.arcana.audio.ArcanaSkillAudio?,
    socialState: SocialUiState,
    onOpenRoomChat: () -> Unit,
    onlineVm: OnlineViewModel,
    onLeave: () -> Unit
) {
    val onlineState by onlineVm.uiState.collectAsStateWithLifecycle()
    val projected = remember(room, selfUid, myHand) { room.toProjectedGameState(selfUid, myHand) }
    val selfSeat = room.players.find { it.uid == selfUid }
    val viewerPlayer = remember(projected, selfSeat) {
        selfSeat?.let { seat -> projected.players.find { it.id == seat.id } }
    }
    val seatCounts = remember(room.players, onlineState.activeMezclaAnim) {
        val mezcla = onlineState.activeMezclaAnim
        if (mezcla != null && mezcla.phase != MezclaImperfectaPhase.REDISTRIBUTE) {
            // Temporarily show only locked card counts (0 unlocked) while cards are gathered/shuffled
            mezcla.lockedCounts
        } else {
            room.players.associate { it.id to it.handCount }
        }
    }
    val offlineIds = remember(room.players) {
        room.players.filter { !it.connected }.map { it.id }.toSet()
    }
    val isMyTurn = room.status == OnlineRoomStatus.PLAYING &&
        room.pendingProcedurePublic == null &&
        room.currentSeat?.uid == selfUid &&
        onlineState.activeTurnTransfer == null &&
        onlineState.activeMezclaAnim == null

    var inspectedSkill by remember { mutableStateOf<Pair<SkillSlot, Int?>?>(null) }
    var isLocalPaused by remember { mutableStateOf(false) }
    var interactionEpoch by remember { mutableIntStateOf(0) }
    var showBeggarPicker by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, room.roomCode) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if (room.status == OnlineRoomStatus.PLAYING) {
                        isLocalPaused = true
                        onlineVm.setLocalPresenceConnected(false)
                    }
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (room.status == OnlineRoomStatus.PLAYING) {
                        onlineVm.setLocalPresenceConnected(true)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.activity.compose.BackHandler(enabled = room.status == OnlineRoomStatus.PLAYING) {
        if (isLocalPaused) {
            isLocalPaused = false
            onlineVm.setLocalPresenceConnected(true)
        } else {
            isLocalPaused = true
            onlineVm.setLocalPresenceConnected(false)
        }
    }

    val context = LocalContext.current
    val turnVibrationEnabled = remember(context) {
        GameSettingsRepository(context).load().turnReminderVibrationEnabled
    }
    LaunchedEffect(room.turnNumber, room.currentPlayerIndex, isMyTurn, isLocalPaused, turnVibrationEnabled, interactionEpoch) {
        if (!isMyTurn || isLocalPaused || !turnVibrationEnabled) return@LaunchedEffect
        delay(4000L)
        if (!isLocalPaused && isMyTurn) {
            val vib = context.getSystemService(android.os.Vibrator::class.java)
            runCatching {
                if (vib?.hasVibrator() == true) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        vib.vibrate(android.os.VibrationEffect.createOneShot(45L, 95))
                    } else {
                        @Suppress("DEPRECATION")
                        vib.vibrate(45L)
                    }
                }
            }
        }
    }

    if (room.status == OnlineRoomStatus.FINISHED) {
        val reducedMotion = onlineState.reducedMotion || !onlineState.animationsEnabled
        com.example.arcana.ui.components.ArcanaVictoryCinematic(
            game = projected,
            reducedMotion = reducedMotion,
            primaryActionLabel = "VOLVER AL LOBBY",
            onPrimaryAction = onLeave,
            tableBackdrop = {
                ArcanaTableView(
                    title = "SALA ${room.roomCode} · FIN",
                    subtitle = "Online · ${room.players.size} jug.",
                    game = projected,
                    viewerPlayer = viewerPlayer,
                    anchorPlayerId = viewerPlayer?.id,
                    isViewerTurn = false,
                    seatCountsOverride = seatCounts,
                    seatOfflineIds = offlineIds,
                    isInteractionLocked = true,
                    reducedMotion = true,
                    onBack = {},
                    onPlayCards = {},
                    onDrawCard = {},
                    onPassTurn = {},
                    onInspectSpecial = {}
                )
            }
        )
        return
    }

    ArcanaTableView(
        title = "SALA ${room.roomCode} · T${room.turnNumber}",
        subtitle = "Online · ${room.players.size} jug. · Rec. ${room.deckRecycleCount}",
        game = projected,
        viewerPlayer = viewerPlayer,
        anchorPlayerId = viewerPlayer?.id,
        isViewerTurn = isMyTurn,
        seatCountsOverride = seatCounts,
        seatOfflineIds = offlineIds,
        bannerOverride = errorMessage,
        bannerAccent = ArcaneCrimson,
        muted = onlineState.muted,
        onToggleMute = { onlineVm.updateAudioPreferences(muted = !onlineState.muted) },
        animationsEnabled = onlineState.animationsEnabled,
        reducedMotion = onlineState.reducedMotion,
        topBarActions = {
            BadgedBox(
                badge = {
                    if (socialState.unreadRoomCount > 0) {
                        Badge(containerColor = ArcaneCrimson) {
                            Text("${socialState.unreadRoomCount}", fontSize = 9.sp)
                        }
                    }
                }
            ) {
                IconButton(onClick = onOpenRoomChat, modifier = Modifier.testTag("online_table_chat_button")) {
                    Icon(Icons.Rounded.Chat, contentDescription = "Chat de sala", tint = ArcaneShield)
                }
            }
            IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("online_table_history_button")) {
                Icon(Icons.Rounded.History, contentDescription = "Registro de la partida", tint = AntiqueGold)
            }
        },
        activeSkillPresentation = activeSkillPresentation,
        activeTurnTransfer = onlineState.activeTurnTransfer,
        activeMezclaAnim = onlineState.activeMezclaAnim,
        isInteractionLocked = onlineState.activeTurnTransfer != null || onlineState.activeMezclaAnim != null,
        isPaused = isLocalPaused,
        onUserInteract = { interactionEpoch++ },
        skillAudio = skillAudio,
        onBack = {
            isLocalPaused = true
            onlineVm.setLocalPresenceConnected(false)
        },
        onPlayCards = { cardIds ->
            onlineVm.sendAction(OnlineActionType.PLAY_CARDS, cardIds = cardIds)
        },
        onDrawCard = {
            if (viewerPlayer != null && ArcanaGameEngine.hasBeggarCurse(projected, viewerPlayer.id)) {
                showBeggarPicker = true
            } else {
                onlineVm.sendAction(OnlineActionType.NORMAL_DRAW)
            }
        },
        onPassTurn = {
            onlineVm.sendAction(OnlineActionType.END_TURN)
        },
        onInspectSpecial = { card ->
            card.skillSlotNumber?.let { slot ->
                SkillLibrary.bySlot(slot)?.let { skill ->
                    inspectedSkill = skill to card.specialDeckIndex
                }
            }
        }
    )

    if (showBeggarPicker && viewerPlayer != null) {
        val eligibleSeats = room.beggarEligibleDonorSeats(viewerPlayer.id)
        val eligiblePlayers = eligibleSeats.mapNotNull { seat -> projected.players.find { it.id == seat.id } }
        val canDrawFromDeck = room.canBeggarDrawFromDeckByCounts(viewerPlayer.id, myHand.size)
        com.example.arcana.ui.components.ArcanaBeggarDialog(
            currentHandSize = myHand.size,
            donors = eligiblePlayers,
            allPlayers = projected.players,
            canDrawFromDeck = canDrawFromDeck,
            donorCardCount = { p ->
                val lockedCount = room.lockedCards.count { it.ownerPlayerId == p.id }
                (p.toolCardCount - lockedCount).coerceAtLeast(0)
            },
            onDrawFromDeck = {
                onlineVm.sendAction(OnlineActionType.BEGGAR_DRAW_DECK)
                showBeggarPicker = false
            },
            onSelectDonor = { donor ->
                onlineVm.sendAction(OnlineActionType.BEGGAR_TRANSFER, targetId = donor.id)
                showBeggarPicker = false
            },
            onDismiss = { showBeggarPicker = false }
        )
    }

    if (showHistory) {
        HistoryDialog(
            history = projected.history,
            players = projected.players,
            matchAwards = projected.matchAwards,
            onDeleteEntry = null,
            onDismiss = { showHistory = false }
        )
    }

    if (room.pendingProcedurePublic != null && room.status == OnlineRoomStatus.PLAYING) {
        OnlineProcedureDialog(
            room = room,
            selfUid = selfUid,
            myHand = myHand,
            onSend = { type, cardIds, targetId, secondTargetId, color, direction, flag ->
                onlineVm.sendAction(type, cardIds, targetId, secondTargetId, color, direction, flag)
            }
        )
    }

    inspectedSkill?.let { (skill, idx) ->
        com.example.arcana.ui.components.SkillDetailDialog(
            skill = skill,
            isFromSpecialDeckCard = true,
            specialDeckIndex = idx,
            onDismiss = { inspectedSkill = null }
        )
    }

    com.example.arcana.ui.components.ArcanaPauseOverlay(
        visible = isLocalPaused,
        isOnline = true,
        onContinue = {
            interactionEpoch++
            isLocalPaused = false
            onlineVm.setLocalPresenceConnected(true)
        },
        onExitMatch = {
            isLocalPaused = false
            onLeave()
        }
    )
}

@Composable
private fun StatusBanner(message: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            message,
            color = ParchmentText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun CareerMetricPill(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(label, color = MutedAsh, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
    }
}
