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
        val winnerName = room.players.find { it.id == room.winnerId }?.name ?: "Jugador"
        ArcanaBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = AntiqueGoldBright, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(12.dp))
                Text("¡VICTORIA DE ${winnerName.uppercase()}!", color = AntiqueGoldBright, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(room.finishReason, color = ParchmentText, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onLeave,
                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("VOLVER AL LOBBY", fontWeight = FontWeight.Bold)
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
        seatCountsOverride = seatCounts,
        seatOfflineIds = offlineIds,
        bannerOverride = errorMessage,
        bannerAccent = ArcaneCrimson,
        activeSkillPresentation = activeSkillPresentation,
        activeTurnTransfer = onlineState.activeTurnTransfer,
        activeMezclaAnim = onlineState.activeMezclaAnim,
        activeReactions = onlineState.activeReactions,
        onSendReaction = { onlineVm.sendReaction(it) },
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
            onlineVm.sendAction(OnlineActionType.NORMAL_DRAW)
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
