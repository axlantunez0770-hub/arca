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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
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
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authLoading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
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
                            audio = arcanaViewModel.audio
                        ) as T
                }
            )
            val state by onlineVm.uiState.collectAsStateWithLifecycle()
            val arcanaUiState by arcanaViewModel.uiState.collectAsStateWithLifecycle()
            val room = state.room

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

            when {
                room == null -> OnlineLobbyHubScreen(
                    state = state,
                    onlineVm = onlineVm,
                    onBack = { arcanaViewModel.goBack() },
                    onSignOut = {
                        signOutArcanaOnline(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
                room.status == OnlineRoomStatus.WAITING -> OnlineWaitingRoomScreen(
                    room = room,
                    selfUid = user.uid,
                    state = state,
                    onlineVm = onlineVm,
                    onBack = { onlineVm.leaveCurrentRoom() }
                )
                else -> OnlineGameTableScreen(
                    room = room,
                    selfUid = user.uid,
                    myHand = state.myPrivateHand,
                    errorMessage = state.errorMessage,
                    activeSkillPresentation = state.activeSkillPresentation,
                    skillAudio = arcanaViewModel.audio.skillAudio,
                    gameSettings = arcanaUiState.gameSettings,
                    muted = arcanaUiState.audioSettings.muted,
                    onToggleMute = { arcanaViewModel.toggleMute() },
                    onlineVm = onlineVm,
                    onLeave = { onlineVm.leaveCurrentRoom() }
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
    onlineVm: OnlineViewModel,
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

                // Profile card
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("TU IDENTIDAD EN LA MESA", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = state.displayName,
                            onValueChange = { onlineVm.updateDisplayName(it) },
                            label = { Text("Nombre de jugador") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("online_name_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SeatAvatarColors.forEachIndexed { idx, color ->
                                val selected = state.avatarColorIndex == idx
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(if (selected) 2.5.dp else 0.dp, ParchmentText, CircleShape)
                                        .clickable { onlineVm.updateAvatarColor(idx) }
                                )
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
    onlineVm: OnlineViewModel,
    onBack: () -> Unit
) {
    val isHost = room.hostUid == selfUid
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var editingOnlineSeatId by remember { mutableStateOf<String?>(null) }

    ArcanaBackground {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            ArcanaTopBar(title = "SALA ${room.roomCode}", subtitle = "Esperando jugadores", onBack = onBack)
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
                        onClick = { onlineVm.startOnlineMatch() },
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
}

@Composable
private fun OnlineGameTableScreen(
    room: OnlineRoomSnapshot,
    selfUid: String,
    myHand: List<ArcanaCard>,
    errorMessage: String?,
    activeSkillPresentation: SkillPresentationState?,
    skillAudio: com.example.arcana.audio.ArcanaSkillAudio?,
    gameSettings: GameSettings,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onlineVm: OnlineViewModel,
    onLeave: () -> Unit
) {
    val onlineState by onlineVm.uiState.collectAsStateWithLifecycle()
    val projected = remember(
        room,
        selfUid,
        myHand,
        onlineState.lastActionEventId,
        onlineState.recentlyExpired,
        onlineState.publicHistory
    ) {
        room.toProjectedGameState(
            selfUid = selfUid,
            selfHand = myHand,
            lastActionEventId = onlineState.lastActionEventId,
            recentlyExpired = onlineState.recentlyExpired,
            history = onlineState.publicHistory
        )
    }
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
        onlineState.activeMezclaAnim == null &&
        !onlineState.isDrawSequenceActive

    var inspectedSkill by remember { mutableStateOf<Pair<SkillSlot, Int?>?>(null) }
    var showSelectedSkills by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var isLocalPaused by remember { mutableStateOf(false) }
    var showBeggarPicker by remember { mutableStateOf(false) }
    var interactionEpoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(isMyTurn, viewerPlayer?.id, room.pendingProcedurePublic?.id) {
        if (!isMyTurn || viewerPlayer == null || room.pendingProcedurePublic != null) {
            showBeggarPicker = false
        }
    }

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
    val turnVibrationEnabled = gameSettings.turnReminderVibrationEnabled
    val eventHapticsEnabled = gameSettings.eventHapticsEnabled
    val onlineHapticDedup = remember(room.roomCode) { com.example.arcana.audio.HapticEventDeduplicator() }
    val vibService = remember(context) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(android.os.Vibrator::class.java)
            }
        }.getOrNull()
    }
    fun emitOnlineHaptic(event: com.example.arcana.audio.ArcanaHapticEvent, key: String? = null) {
        if (key != null && !onlineHapticDedup.shouldEmit(key)) return
        runCatching {
            val v = vibService ?: return
            if (!v.hasVibrator()) return
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val eff = if (event.timingsMs.size <= 2) {
                    android.os.VibrationEffect.createOneShot(
                        event.timingsMs.last().coerceIn(20L, 120L),
                        event.amplitudes.last().coerceIn(1, 255)
                    )
                } else {
                    android.os.VibrationEffect.createWaveform(event.timingsMs, event.amplitudes, -1)
                }
                v.vibrate(eff)
            } else {
                @Suppress("DEPRECATION")
                if (event.timingsMs.size <= 2) v.vibrate(event.timingsMs.last().coerceIn(20L, 120L))
                else v.vibrate(event.timingsMs, -1)
            }
        }
    }

    // Targeted event haptics in Online: strictly ONLY when THIS client's local player is affected!
    var prevMyHandCount by remember(room.roomCode) { mutableIntStateOf(myHand.size) }
    var prevMyEffectIds by remember(room.roomCode) { mutableStateOf(emptySet<String>()) }
    val localSeatId = viewerPlayer?.id
    LaunchedEffect(myHand.size, room.activeEffects.size, room.turnNumber, localSeatId, eventHapticsEnabled) {
        if (!eventHapticsEnabled || localSeatId == null || room.status != OnlineRoomStatus.PLAYING) {
            prevMyHandCount = myHand.size
            prevMyEffectIds = room.activeEffects.filter { it.targetPlayerId == localSeatId }.map { it.id }.toSet()
            return@LaunchedEffect
        }
        val currMyEffects = room.activeEffects.filter { it.targetPlayerId == localSeatId }
        val newEffects = currMyEffects.filter { it.id !in prevMyEffectIds }
        val gainedCards = myHand.size - prevMyHandCount
        prevMyHandCount = myHand.size
        prevMyEffectIds = currMyEffects.map { it.id }.toSet()

        val newlyFrozen = newEffects.any { it.type == ActiveEffectType.BAJO_CERO }
        val newlyNeg = newEffects.any {
            it.type == ActiveEffectType.MALA_FORTUNA ||
                it.type == ActiveEffectType.MALDICION_DEL_MENDIGO ||
                it.type == ActiveEffectType.CADENAS_PERPETUAS ||
                it.type == ActiveEffectType.VINCULO_DE_SANGRE
        }
        when {
            newlyFrozen -> emitOnlineHaptic(com.example.arcana.audio.ArcanaHapticEvent.FREEZE, "on_frz_${room.turnNumber}_${newEffects.first().id}")
            newlyNeg -> emitOnlineHaptic(com.example.arcana.audio.ArcanaHapticEvent.NEGATIVE_SKILL, "on_neg_${room.turnNumber}_${newEffects.first().id}")
            gainedCards >= 2 -> emitOnlineHaptic(com.example.arcana.audio.ArcanaHapticEvent.PENALTY, "on_pen_${room.turnNumber}_${myHand.size}")
            gainedCards == 1 -> emitOnlineHaptic(com.example.arcana.audio.ArcanaHapticEvent.CARD_DRAW, "on_drw_${room.turnNumber}_${myHand.size}")
        }
    }

    // 4s inactivity turn reminder — max once per turn, strictly local human's playable turn
    val hasOnlineBlockingAnim = activeSkillPresentation != null ||
        onlineState.activeTurnTransfer != null ||
        onlineState.activeMezclaAnim != null ||
        onlineState.activeOjoExchange != null
    var remindedOnlineTurnKey by remember(room.roomCode) { mutableStateOf<String?>(null) }
    val onlineTurnKey = "${room.turnNumber}_${room.currentPlayerIndex}_$localSeatId"
    LaunchedEffect(onlineTurnKey, isMyTurn, isLocalPaused, hasOnlineBlockingAnim, turnVibrationEnabled, interactionEpoch) {
        val canRemind = com.example.arcana.audio.ArcanaHapticPolicy.canStartTurnReminder(
            reminderEnabled = turnVibrationEnabled,
            phase = projected.phase,
            isLocalHumanTurn = isMyTurn,
            isPaused = isLocalPaused,
            hasBlockingAnimation = hasOnlineBlockingAnim,
            alreadyRemindedThisTurn = remindedOnlineTurnKey == onlineTurnKey
        )
        if (!canRemind) return@LaunchedEffect
        delay(com.example.arcana.audio.ArcanaHapticPolicy.TURN_REMINDER_DELAY_MS)
        if (!isLocalPaused && isMyTurn && remindedOnlineTurnKey != onlineTurnKey) {
            remindedOnlineTurnKey = onlineTurnKey
            emitOnlineHaptic(com.example.arcana.audio.ArcanaHapticEvent.TURN_REMINDER)
        }
    }

    if (room.status == OnlineRoomStatus.FINISHED) {
        val winnerSeat = room.players.find { it.id == room.winnerId }
        val winnerName = winnerSeat?.name ?: "Jugador"
        val sortedSeats = remember(room.players) { room.players.sortedBy { it.handCount } }
        var victoryStage by remember(room.roomCode) { mutableIntStateOf(if (gameSettings.reducedMotion) 2 else 0) }
        LaunchedEffect(room.roomCode, gameSettings.reducedMotion) {
            if (!gameSettings.reducedMotion) {
                delay(280L); victoryStage = 1
                delay(320L); victoryStage = 2
            }
        }
        val glowAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (victoryStage >= 1) 1f else 0.25f,
            animationSpec = androidx.compose.animation.core.tween(600),
            label = "online_victory_glow"
        )
        val badgeScale by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (victoryStage >= 1) 1f else 0.8f,
            animationSpec = androidx.compose.animation.core.tween(500),
            label = "online_victory_badge"
        )
        ArcanaBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(AntiqueGoldBright.copy(alpha = 0.28f * glowAlpha), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.26f),
                            radius = size.minDimension * 0.65f
                        )
                    )
                    if (victoryStage >= 1 && !gameSettings.reducedMotion) {
                        for (i in 0 until 18) {
                            val angle = (i * 20.0) * Math.PI / 180.0
                            val rad = size.minDimension * (0.20f + (i % 3) * 0.11f)
                            val px = size.width / 2f + kotlin.math.cos(angle).toFloat() * rad
                            val py = size.height * 0.26f + kotlin.math.sin(angle).toFloat() * rad * 0.7f
                            drawCircle(
                                color = if (i % 2 == 0) AntiqueGoldBright.copy(alpha = 0.55f * glowAlpha) else ArcaneViolet.copy(alpha = 0.45f * glowAlpha),
                                radius = (3f + (i % 4) * 1.5f),
                                center = androidx.compose.ui.geometry.Offset(px, py)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = ObsidianElevated.copy(alpha = 0.92f),
                        shape = CircleShape,
                        border = BorderStroke(2.5.dp, AntiqueGoldBright),
                        modifier = Modifier.size((100 * badgeScale).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = "Victoria",
                                tint = AntiqueGoldBright,
                                modifier = Modifier.size((54 * badgeScale).dp)
                            )
                        }
                    }
                    Text(
                        text = if (victoryStage == 0) "ÚLTIMA CARTA…" else "¡VICTORIA!",
                        style = MaterialTheme.typography.displaySmall,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = winnerName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ArcaneShield,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    if (room.finishReason.isNotBlank()) {
                        Text(room.finishReason, color = ParchmentText, textAlign = TextAlign.Center)
                    }
                    AnimatedVisibility(visible = victoryStage >= 2) {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "RESUMEN DE PARTICIPANTES",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AntiqueGold
                                )
                                sortedSeats.forEach { seat ->
                                    val seatIndex = room.players.indexOfFirst { it.id == seat.id }.coerceAtLeast(0)
                                    val isWinner = seat.id == room.winnerId
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        com.example.arcana.ui.components.TavernMiniAvatar(
                                            relSeatIndex = seatIndex,
                                            size = 34.dp,
                                            highlighted = isWinner,
                                            characterId = seat.characterId.ifBlank { null }
                                        )
                                        Text(
                                            text = if (isWinner) "♛ ${seat.name}" else seat.name,
                                            color = if (isWinner) AntiqueGoldBright else ParchmentText,
                                            fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${seat.handCount} cartas",
                                            color = if (isWinner) ArcaneShield else MutedAsh,
                                            fontSize = 12.sp,
                                            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onLeave,
                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(52.dp).testTag("online_victory_return_button")
                    ) {
                        Text("VOLVER AL LOBBY", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    ArcanaTableView(
        title = "SALA ${room.roomCode} · T${room.turnNumber}",
        subtitle = "Online · ${room.players.size} jug. · Rec. ${room.deckRecycleCount}",
        game = projected,
        viewerPlayer = viewerPlayer,
        anchorPlayerId = viewerPlayer?.id,
        isViewerTurn = isMyTurn,
        seatCountsOverride = onlineState.drawSeatCountsOverride ?: seatCounts,
        drawPileCountOverride = onlineState.drawPileCountOverride ?: room.drawPileCount,
        hiddenHandCardIds = onlineState.hiddenHandCardIds,
        seatOfflineIds = offlineIds,
        bannerOverride = errorMessage,
        bannerAccent = ArcaneCrimson,
        muted = muted,
        onToggleMute = onToggleMute,
        topBarActions = {
            IconButton(
                onClick = { showSelectedSkills = true },
                modifier = Modifier.testTag("online_selected_skills")
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = "Ver habilidades en partida",
                    tint = AntiqueGoldBright
                )
            }
            IconButton(
                onClick = { showHistory = true },
                modifier = Modifier.testTag("online_history")
            ) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = "Historial público",
                    tint = AntiqueGold
                )
            }
            IconButton(
                onClick = {
                    isLocalPaused = true
                    onlineVm.setLocalPresenceConnected(false)
                },
                modifier = Modifier.testTag("online_pause")
            ) {
                Icon(
                    Icons.Rounded.Pause,
                    contentDescription = "Menú de partida",
                    tint = AntiqueGoldBright
                )
            }
        },
        activeVisualEvent = onlineState.activeVisualEvent,
        activeCardFlights = onlineState.activeCardFlights,
        activeCardDraw = onlineState.activeCardDraw,
        activeOjoExchange = onlineState.activeOjoExchange,
        activeSkillPresentation = activeSkillPresentation,
        activeInstantNotification = onlineState.activeInstantNotification,
        activeInstantNotifications = onlineState.activeInstantNotifications,
        activeTurnTransfer = onlineState.activeTurnTransfer,
        activeMezclaAnim = onlineState.activeMezclaAnim,
        activeDivideArena = onlineState.activeDivideArena,
        activeReactions = onlineState.activeReactions,
        activeNotification = onlineState.activeNotification,
        hudMessageMs = com.example.arcana.engine.ArcanaPaceController.eventHudDurationMs(gameSettings),
        isBotThinking = onlineState.isBotThinking,
        thinkingBotName = onlineState.thinkingBotName,
        animationsEnabled = gameSettings.animationsEnabled,
        reducedMotion = gameSettings.reducedMotion,
        onSendReaction = { onlineVm.sendReaction(it) },
        onEffectClick = { eff ->
            val mappedSkill = when (eff.type) {
                ActiveEffectType.VINCULO_DE_SANGRE -> SkillId.VINCULO_DE_SANGRE
                ActiveEffectType.BAJO_CERO -> SkillId.BAJO_CERO
                ActiveEffectType.COLOR_PROHIBIDO -> SkillId.COLOR_PROHIBIDO
                ActiveEffectType.DALTONISMO_GLOBAL -> SkillId.DALTONISMO_GLOBAL
                ActiveEffectType.MALDICION_DEL_MENDIGO -> SkillId.MALDICION_DEL_MENDIGO
                ActiveEffectType.DOMO_IMPENETRABLE -> SkillId.DOMO_IMPENETRABLE
                ActiveEffectType.MALA_FORTUNA -> SkillId.MALA_FORTUNA
                ActiveEffectType.CADENAS_PERPETUAS -> SkillId.CADENAS_PERPETUAS
                ActiveEffectType.EPIDEMIA -> SkillId.EPIDEMIA
            }
            inspectedSkill = SkillLibrary.byId(mappedSkill, gameSettings.skillOverrides) to null
        },
        isInteractionLocked = onlineState.isDrawSequenceActive ||
            onlineState.activeTurnTransfer != null ||
            onlineState.activeMezclaAnim != null ||
            onlineState.activeOjoExchange != null ||
            onlineState.activeDivideArena?.phase == DivideArenaPhase.DISINTEGRATING ||
            activeSkillPresentation?.skillId == SkillId.OJO_DE_SENU,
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
                SkillLibrary.bySlot(slot, gameSettings.skillOverrides)?.let { skill ->
                    inspectedSkill = skill to card.specialDeckIndex
                }
            }
        }
    )

    val isOnlineUnoRaceProc = room.pendingProcedurePublic?.type == PendingProcedureType.EL_ULTIMO
    val isOnlineRuletaProc = room.pendingProcedurePublic?.type == PendingProcedureType.RULETA_RUSA
    if (room.pendingProcedurePublic != null &&
        room.status == OnlineRoomStatus.PLAYING &&
        (isOnlineUnoRaceProc || isOnlineRuletaProc || activeSkillPresentation == null)
    ) {
        OnlineProcedureDialog(
            room = room,
            selfUid = selfUid,
            myHand = myHand,
            gameSettings = gameSettings,
            skillAudio = skillAudio,
            activeShot = onlineState.activeRouletteShot,
            onSend = { type, cardIds, targetId, secondTargetId, color, direction, flag ->
                onlineVm.sendAction(type, cardIds, targetId, secondTargetId, color, direction, flag)
            }
        )
    }

    // Maldición del Mendigo en Online: manos rivales estrictamente opacas ("opaque_*"), cero filtración de cartas
    if (showBeggarPicker && viewerPlayer != null && isMyTurn && !isLocalPaused) {
        val beggarProjectedGame = remember(projected, room, selfUid, myHand) {
            val opaqueLocked = mutableListOf<LockedCardState>()
            val opaquePlayers = room.players.map { seat ->
                if (seat.uid == selfUid) {
                    val selfLocked = room.lockedCards.filter { it.ownerPlayerId == seat.id }
                    opaqueLocked.addAll(selfLocked)
                    Player(
                        id = seat.id,
                        name = seat.name,
                        type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                        difficulty = seat.difficulty,
                        hand = myHand,
                        isConnected = seat.connected,
                        toolCardCount = seat.handCount,
                        characterId = seat.characterId.ifBlank { null }
                    )
                } else {
                    val lockedCount = room.lockedCards.count { it.ownerPlayerId == seat.id }
                        .coerceIn(0, seat.handCount.coerceAtLeast(0))
                    val opaqueHand = List(seat.handCount.coerceAtLeast(0)) { idx ->
                        val oid = "opaque_${seat.id}_$idx"
                        if (idx < lockedCount) {
                            opaqueLocked.add(
                                LockedCardState(
                                    cardId = oid,
                                    ownerPlayerId = seat.id,
                                    effectId = "opaque_lock_${seat.id}_$idx"
                                )
                            )
                        }
                        ArcanaCard(id = oid, kind = CardKind.NUMERIC, color = null, number = 0)
                    }
                    Player(
                        id = seat.id,
                        name = seat.name,
                        type = if (seat.isBot) PlayerType.BOT else PlayerType.HUMAN,
                        difficulty = seat.difficulty,
                        hand = opaqueHand,
                        isConnected = seat.connected,
                        toolCardCount = seat.handCount,
                        characterId = seat.characterId.ifBlank { null }
                    )
                }
            }
            projected.copy(
                players = opaquePlayers,
                lockedCards = opaqueLocked,
                drawPile = List(room.drawPileCount.coerceAtLeast(0)) { idx ->
                    ArcanaCard(id = "opaque_deck_$idx", kind = CardKind.NUMERIC, color = null, number = 0)
                }
            )
        }
        com.example.arcana.ui.components.BeggarStealOverlay(
            game = beggarProjectedGame,
            beggarPlayer = viewerPlayer,
            onStealCards = { donorId, cardIds ->
                showBeggarPicker = false
                onlineVm.sendAction(OnlineActionType.BEGGAR_TRANSFER, cardIds = cardIds, targetId = donorId)
            },
            onDrawFromDeck = {
                showBeggarPicker = false
                onlineVm.sendAction(OnlineActionType.NORMAL_DRAW)
            },
            onDismiss = { showBeggarPicker = false }
        )
    }

    if (showSelectedSkills) {
        val allSkills = remember(room.selectedSkillSlots, gameSettings.skillOverrides) {
            room.selectedSkillSlots.mapNotNull { SkillLibrary.bySlot(it, gameSettings.skillOverrides) }
        }
        com.example.arcana.ui.components.Selected16Dialog(
            skills = allSkills,
            selectedSlots = room.selectedSkillSlots,
            title = "HABILIDADES EN PARTIDA",
            onInspectSkill = { skill ->
                inspectedSkill = skill to null
            },
            onDismiss = { showSelectedSkills = false }
        )
    }

    if (showHistory) {
        com.example.arcana.ui.components.ArcanaHistoryDialog(
            history = com.example.arcana.engine.ArcanaPaceController.publicHistory(onlineState.publicHistory),
            onDeleteEntry = null,
            onDismiss = { showHistory = false }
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
