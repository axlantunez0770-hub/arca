package com.example.arcana.online

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.ui.components.CharacterPortraitBox
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PresencePill(status: PresenceStatus) {
    val color = when (status) {
        PresenceStatus.ONLINE -> ArcaneShield
        PresenceStatus.IN_GAME -> AntiqueGoldBright
        PresenceStatus.BUSY -> ArcaneAmber
        PresenceStatus.OFFLINE -> MutedAsh
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = status.label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun FriendsAndInvitesDialog(
    socialState: SocialUiState,
    socialVm: OnlineSocialViewModel,
    currentRoomCode: String?,
    onAcceptInvite: (GameInvitation) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = AMIGOS, 1 = BUSCAR, 2 = SOLICITUDES
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, AntiqueGoldBright.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = AntiqueGoldBright)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "AMIGOS",
                        color = AntiqueGoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar amigos", tint = MutedAsh)
                    }
                }

                TabRow(
                    selectedTabIndex = tab,
                    containerColor = ObsidianSurface,
                    contentColor = AntiqueGoldBright
                ) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = { Text("LISTA (${socialState.friends.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        text = { Text("BUSCAR", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        text = {
                            val badge = socialState.pendingBadgeCount
                            Text(
                                if (badge > 0) "AVISOS ($badge)" else "AVISOS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }

                socialState.socialError?.let {
                    Text(it, color = ArcaneCrimson, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                }
                socialState.socialMessage?.let {
                    Text(it, color = ArcaneShield, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            item {
                                Surface(
                                    color = ObsidianSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ObsidianCardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Tu ID: ${socialVm.selfUid.take(16)}",
                                        color = MutedAsh,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (socialState.friends.isEmpty()) {
                                item {
                                    Text(
                                        "Todavía no tienes amigos agregados. Usa la pestaña BUSCAR para encontrarlos por nombre o ID.",
                                        color = MutedAsh,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(vertical = 18.dp)
                                    )
                                }
                            } else {
                                items(socialState.friends, key = { it.pairId }) { friend ->
                                    val live = socialState.liveProfiles[friend.friendUid]
                                    val effectiveStatus = live?.effectiveStatus(socialState.nowMs) ?: PresenceStatus.OFFLINE
                                    val displayName = live?.displayName ?: friend.displayName
                                    val ch = ArcanaCharacters.resolve(live?.defaultCharacterId ?: friend.characterId, friend.avatarColorIndex)
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, ObsidianCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CharacterPortraitBox(character = ch, selected = effectiveStatus == PresenceStatus.ONLINE, modifier = Modifier.size(40.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(displayName, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                PresencePill(effectiveStatus)
                                            }
                                            if (currentRoomCode != null) {
                                                IconButton(
                                                    onClick = { socialVm.sendGameInvite(currentRoomCode, friend) },
                                                    modifier = Modifier.testTag("invite_friend_${friend.friendUid}")
                                                ) {
                                                    Icon(Icons.Rounded.PersonAddAlt, contentDescription = "Invitar a sala", tint = AntiqueGoldBright)
                                                }
                                            }
                                            IconButton(
                                                onClick = { socialVm.openDirectChat(friend) },
                                                modifier = Modifier.testTag("chat_friend_${friend.friendUid}")
                                            ) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Chat privado", tint = ArcaneShield)
                                            }
                                            IconButton(
                                                onClick = { socialVm.removeFriend(friend) },
                                                modifier = Modifier.testTag("remove_friend_${friend.friendUid}")
                                            ) {
                                                Icon(Icons.Rounded.PersonRemove, contentDescription = "Eliminar amigo", tint = ArcaneCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = socialState.searchQuery,
                                        onValueChange = { socialVm.updateSearchQuery(it) },
                                        label = { Text("Nombre o ID de usuario") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("friends_search_input")
                                    )
                                    Button(
                                        onClick = { socialVm.performSearch() },
                                        enabled = !socialState.isSearching,
                                        colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                        modifier = Modifier.height(52.dp).testTag("friends_search_button")
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = "Buscar")
                                    }
                                }
                            }
                            if (socialState.isSearching) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = AntiqueGoldBright, strokeWidth = 2.dp)
                                    }
                                }
                            }
                            items(socialState.searchResults, key = { it.userId }) { user ->
                                val alreadyFriend = socialState.friends.any { it.friendUid == user.userId }
                                val ch = ArcanaCharacters.resolve(user.defaultCharacterId, user.avatarColorIndex)
                                Surface(
                                    color = ObsidianSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ObsidianCardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CharacterPortraitBox(character = ch, selected = false, modifier = Modifier.size(38.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(user.displayName, color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            PresencePill(user.effectiveStatus(socialState.nowMs))
                                        }
                                        if (alreadyFriend) {
                                            Text("AMIGO", color = ArcaneShield, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            Button(
                                                onClick = { socialVm.sendFriendRequest(user) },
                                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("AGREGAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            if (socialState.incomingInvites.isNotEmpty()) {
                                item { Text("INVITACIONES A PARTIDA", color = AntiqueGoldBright, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                items(socialState.incomingInvites, key = { it.inviteId }) { inv ->
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${inv.fromName} te invitó", color = ParchmentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text("Sala ${inv.roomCode} · Pendiente", color = AntiqueGoldBright, fontSize = 11.sp)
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
                            if (socialState.incomingRequests.isNotEmpty()) {
                                item { Text("SOLICITUDES RECIBIDAS", color = ArcaneShield, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                items(socialState.incomingRequests, key = { it.pairId }) { req ->
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ObsidianCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(req.fromName, color = ParchmentText, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { socialVm.rejectFriendRequest(req) }) {
                                                Text("NO", color = ArcaneCrimson, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { socialVm.acceptFriendRequest(req) },
                                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("ACEPTAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            if (socialState.outgoingRequests.isNotEmpty()) {
                                item { Text("SOLICITUDES ENVIADAS", color = MutedAsh, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                items(socialState.outgoingRequests, key = { "out_${it.pairId}" }) { req ->
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ObsidianCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${req.toName} · Pendiente", color = MutedAsh, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                            TextButton(onClick = { socialVm.cancelFriendRequest(req) }) {
                                                Text("CANCELAR", color = ArcaneCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            if (socialState.sentInvites.isNotEmpty()) {
                                item { Text("INVITACIONES ENVIADAS", color = MutedAsh, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                items(socialState.sentInvites, key = { "sinv_${it.inviteId}" }) { inv ->
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ObsidianCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Sala ${inv.roomCode} · Pendiente", color = MutedAsh, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                            TextButton(onClick = { socialVm.cancelGameInvite(inv) }) {
                                                Text("CANCELAR", color = ArcaneCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            if (socialState.incomingInvites.isEmpty() &&
                                socialState.incomingRequests.isEmpty() &&
                                socialState.outgoingRequests.isEmpty() &&
                                socialState.sentInvites.isEmpty()
                            ) {
                                item {
                                    Text("No tienes solicitudes ni invitaciones pendientes.", color = MutedAsh, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactChatDialog(
    title: String,
    subtitle: String,
    messages: List<ChatMessage>,
    selfUid: String,
    errorText: String?,
    onSend: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.75f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 500.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, tint = AntiqueGoldBright)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = AntiqueGoldBright, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, color = MutedAsh, fontSize = 10.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar chat", tint = MutedAsh)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text("Aún no hay mensajes. ¡Saluda!", color = MutedAsh, fontSize = 12.sp)
                        }
                    } else {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.senderUid == selfUid
                            val ch = ArcanaCharacters.resolve(msg.senderCharacterId, 0)
                            val timeStr = if (msg.createdAtMs > 0L) timeFmt.format(Date(msg.createdAtMs)) else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                if (!isMine) {
                                    CharacterPortraitBox(character = ch, selected = false, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Surface(
                                    color = if (isMine) AntiqueGold.copy(alpha = 0.24f) else ObsidianSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isMine) AntiqueGoldBright.copy(alpha = 0.6f) else ObsidianCardBorder),
                                    modifier = Modifier.widthIn(max = 230.dp)
                                ) {
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(msg.senderName, color = if (isMine) AntiqueGoldBright else ch.glow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            if (timeStr.isNotEmpty()) {
                                                Text(timeStr, color = MutedAsh, fontSize = 9.sp)
                                            }
                                        }
                                        Text(msg.text, color = ParchmentText, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                errorText?.let {
                    Text(it, color = ArcaneCrimson, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(SocialIds.CHAT_MAX_LEN) },
                        placeholder = { Text("Escribe un mensaje…", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = { onSend(draft) { draft = "" } },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (draft.isNotBlank()) AntiqueGold else ObsidianSurface)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar mensaje",
                            tint = if (draft.isNotBlank()) ObsidianNight else MutedAsh
                        )
                    }
                }
            }
        }
    }
}
