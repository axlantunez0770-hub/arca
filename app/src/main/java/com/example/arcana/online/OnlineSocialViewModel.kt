package com.example.arcana.online

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SocialUiState(
    val searchQuery: String = "",
    val searchResults: List<PublicUserProfile> = emptyList(),
    val isSearching: Boolean = false,
    val friends: List<FriendEntry> = emptyList(),
    val liveProfiles: Map<String, PublicUserProfile> = emptyMap(),
    val incomingRequests: List<FriendRequest> = emptyList(),
    val outgoingRequests: List<FriendRequest> = emptyList(),
    val incomingInvites: List<GameInvitation> = emptyList(),
    val sentInvites: List<GameInvitation> = emptyList(),
    val activeDirectFriend: FriendEntry? = null,
    val directMessages: List<ChatMessage> = emptyList(),
    val roomMessages: List<ChatMessage> = emptyList(),
    val unreadRoomCount: Int = 0,
    val isRoomChatOpen: Boolean = false,
    val activeRoomCode: String? = null,
    val socialMessage: String? = null,
    val socialError: String? = null,
    val nowMs: Long = System.currentTimeMillis()
) {
    val pendingBadgeCount: Int
        get() = incomingRequests.size + incomingInvites.size
}

class OnlineSocialViewModel(
    context: Context,
    val selfUid: String
) : ViewModel() {

    private val repo = FirestoreSocialRepository(context)
    private val _uiState = MutableStateFlow(SocialUiState())
    val uiState: StateFlow<SocialUiState> = _uiState.asStateFlow()

    private var heartbeatJob: Job? = null
    private var presenceProfilesJob: Job? = null
    private var directChatJob: Job? = null
    private var roomChatJob: Job? = null

    private var currentDisplayName: String = "Arcano"
    private var currentCharacterId: String = "hechicero_astral"
    private var currentAvatarColorIndex: Int = 0
    private var currentPresenceStatus: PresenceStatus = PresenceStatus.ONLINE
    private var lastSentDirectText: String? = null
    private var lastSentDirectAtMs: Long = 0L
    private var lastSentRoomText: String? = null
    private var lastSentRoomAtMs: Long = 0L
    private var lastSeenRoomMsgCount: Int = 0

    init {
        startObservers()
        startHeartbeat()
    }

    private fun startObservers() {
        viewModelScope.launch {
            repo.observeFriends()
                .catch { if (it is CancellationException) throw it }
                .collect { list ->
                    _uiState.update { it.copy(friends = list) }
                    observeFriendPresences(list.map { it.friendUid })
                }
        }
        viewModelScope.launch {
            repo.observeIncomingRequests()
                .catch { if (it is CancellationException) throw it }
                .collect { list -> _uiState.update { it.copy(incomingRequests = list) } }
        }
        viewModelScope.launch {
            repo.observeOutgoingRequests()
                .catch { if (it is CancellationException) throw it }
                .collect { list -> _uiState.update { it.copy(outgoingRequests = list) } }
        }
        viewModelScope.launch {
            repo.observeIncomingInvites()
                .catch { if (it is CancellationException) throw it }
                .collect { list -> _uiState.update { it.copy(incomingInvites = list) } }
        }
        viewModelScope.launch {
            repo.observeSentInvites()
                .catch { if (it is CancellationException) throw it }
                .collect { list -> _uiState.update { it.copy(sentInvites = list) } }
        }
    }

    private fun observeFriendPresences(uids: List<String>) {
        presenceProfilesJob?.cancel()
        if (uids.isEmpty()) {
            _uiState.update { it.copy(liveProfiles = emptyMap()) }
            return
        }
        presenceProfilesJob = viewModelScope.launch {
            repo.observePublicUsers(uids)
                .catch { if (it is CancellationException) throw it }
                .collect { map ->
                    _uiState.update { it.copy(liveProfiles = map, nowMs = System.currentTimeMillis()) }
                }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                repo.publishPresence(
                    displayName = currentDisplayName,
                    avatarColorIndex = currentAvatarColorIndex,
                    characterId = currentCharacterId,
                    status = currentPresenceStatus,
                    activeRoomCode = _uiState.value.activeRoomCode
                )
                _uiState.update { it.copy(nowMs = System.currentTimeMillis()) }
                delay(SocialIds.HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    fun syncIdentity(
        displayName: String,
        characterId: String,
        avatarColorIndex: Int,
        activeRoomCode: String?,
        inGame: Boolean
    ) {
        currentDisplayName = displayName.trim().ifBlank { "Arcano" }.take(24)
        currentCharacterId = characterId.ifBlank { "hechicero_astral" }
        currentAvatarColorIndex = avatarColorIndex.coerceIn(0, 7)
        currentPresenceStatus = when {
            inGame -> PresenceStatus.IN_GAME
            activeRoomCode != null -> PresenceStatus.BUSY
            else -> PresenceStatus.ONLINE
        }
        val prevRoom = _uiState.value.activeRoomCode
        if (prevRoom != activeRoomCode) {
            _uiState.update { it.copy(activeRoomCode = activeRoomCode) }
            attachRoomChat(activeRoomCode)
        }
        viewModelScope.launch {
            repo.publishPresence(
                displayName = currentDisplayName,
                avatarColorIndex = currentAvatarColorIndex,
                characterId = currentCharacterId,
                status = currentPresenceStatus,
                activeRoomCode = activeRoomCode
            )
        }
    }

    fun setOfflineNow() {
        currentPresenceStatus = PresenceStatus.OFFLINE
        viewModelScope.launch {
            repo.publishPresence(
                displayName = currentDisplayName,
                avatarColorIndex = currentAvatarColorIndex,
                characterId = currentCharacterId,
                status = PresenceStatus.OFFLINE,
                activeRoomCode = null
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(64), socialError = null) }
    }

    fun performSearch() {
        val q = _uiState.value.searchQuery.trim()
        if (q.length < 2) {
            _uiState.update { it.copy(socialError = "Escribe al menos 2 caracteres o un ID de usuario.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, socialError = null) }
            repo.searchUsers(q)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = results,
                            socialMessage = if (results.isEmpty()) "No se encontraron usuarios." else null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSearching = false, socialError = err.localizedMessage ?: "Error al buscar usuarios.")
                    }
                }
        }
    }

    fun sendFriendRequest(target: PublicUserProfile) {
        viewModelScope.launch {
            repo.sendFriendRequest(currentDisplayName, currentCharacterId, target)
                .onSuccess {
                    _uiState.update { it.copy(socialMessage = "Solicitud enviada a ${target.displayName}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(socialError = err.localizedMessage ?: "No se pudo enviar la solicitud.") }
                }
        }
    }

    fun acceptFriendRequest(req: FriendRequest) {
        viewModelScope.launch {
            repo.acceptFriendRequest(req, currentAvatarColorIndex)
                .onSuccess {
                    _uiState.update { it.copy(socialMessage = "Ahora eres amigo de ${req.fromName}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(socialError = err.localizedMessage ?: "No se pudo aceptar la solicitud.") }
                }
        }
    }

    fun rejectFriendRequest(req: FriendRequest) {
        viewModelScope.launch {
            repo.updateFriendRequestStatus(req.pairId, RequestStatus.REJECTED)
                .onSuccess { _uiState.update { it.copy(socialMessage = "Solicitud rechazada.") } }
                .onFailure { err -> _uiState.update { it.copy(socialError = err.localizedMessage) } }
        }
    }

    fun cancelFriendRequest(req: FriendRequest) {
        viewModelScope.launch {
            repo.updateFriendRequestStatus(req.pairId, RequestStatus.CANCELLED)
                .onSuccess { _uiState.update { it.copy(socialMessage = "Solicitud cancelada.") } }
                .onFailure { err -> _uiState.update { it.copy(socialError = err.localizedMessage) } }
        }
    }

    fun removeFriend(friend: FriendEntry) {
        viewModelScope.launch {
            repo.removeFriend(friend.pairId)
                .onSuccess {
                    if (_uiState.value.activeDirectFriend?.friendUid == friend.friendUid) {
                        closeDirectChat()
                    }
                    _uiState.update { it.copy(socialMessage = "${friend.displayName} eliminado de amigos.") }
                }
                .onFailure { err -> _uiState.update { it.copy(socialError = err.localizedMessage) } }
        }
    }

    fun sendGameInvite(roomCode: String, friend: FriendEntry) {
        viewModelScope.launch {
            repo.sendGameInvite(roomCode, currentDisplayName, currentCharacterId, friend.friendUid)
                .onSuccess {
                    _uiState.update { it.copy(socialMessage = "Invitación a sala $roomCode enviada a ${friend.displayName}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(socialError = err.localizedMessage ?: "No se pudo invitar.") }
                }
        }
    }

    fun rejectGameInvite(invite: GameInvitation) {
        viewModelScope.launch {
            repo.updateGameInviteStatus(invite.inviteId, RequestStatus.REJECTED)
        }
    }

    fun cancelGameInvite(invite: GameInvitation) {
        viewModelScope.launch {
            repo.updateGameInviteStatus(invite.inviteId, RequestStatus.CANCELLED)
        }
    }

    fun markInviteAccepted(invite: GameInvitation) {
        viewModelScope.launch {
            repo.updateGameInviteStatus(invite.inviteId, RequestStatus.ACCEPTED)
        }
    }

    // ---------------- DIRECT CHAT ----------------

    fun openDirectChat(friend: FriendEntry) {
        directChatJob?.cancel()
        _uiState.update { it.copy(activeDirectFriend = friend, directMessages = emptyList(), socialError = null) }
        directChatJob = viewModelScope.launch {
            repo.observeDirectMessages(friend.friendUid)
                .catch { if (it is CancellationException) throw it }
                .collect { msgs -> _uiState.update { it.copy(directMessages = msgs) } }
        }
    }

    fun closeDirectChat() {
        directChatJob?.cancel()
        _uiState.update { it.copy(activeDirectFriend = null, directMessages = emptyList()) }
    }

    fun sendDirectMessage(rawText: String, onSent: () -> Unit = {}) {
        val friend = _uiState.value.activeDirectFriend ?: return
        val now = System.currentTimeMillis()
        when (val check = ChatSpamGuard.validate(rawText, lastSentDirectText, lastSentDirectAtMs, now)) {
            is ChatValidationResult.Rejected -> {
                _uiState.update { it.copy(socialError = check.reason) }
            }
            is ChatValidationResult.Valid -> {
                lastSentDirectText = check.cleanText
                lastSentDirectAtMs = now
                onSent()
                viewModelScope.launch {
                    repo.sendDirectMessage(friend.friendUid, currentDisplayName, currentCharacterId, check.cleanText)
                        .onFailure { err ->
                            _uiState.update { it.copy(socialError = err.localizedMessage ?: "No se pudo enviar el mensaje.") }
                        }
                }
            }
        }
    }

    // ---------------- ROOM CHAT ----------------

    private fun attachRoomChat(roomCode: String?) {
        roomChatJob?.cancel()
        lastSeenRoomMsgCount = 0
        _uiState.update { it.copy(roomMessages = emptyList(), unreadRoomCount = 0, isRoomChatOpen = false) }
        if (roomCode == null) return
        roomChatJob = viewModelScope.launch {
            repo.observeRoomMessages(roomCode)
                .catch { if (it is CancellationException) throw it }
                .collect { msgs ->
                    _uiState.update { st ->
                        val unread = if (st.isRoomChatOpen) {
                            lastSeenRoomMsgCount = msgs.size
                            0
                        } else {
                            (msgs.size - lastSeenRoomMsgCount).coerceAtLeast(0)
                        }
                        st.copy(roomMessages = msgs, unreadRoomCount = unread)
                    }
                }
        }
    }

    fun setRoomChatOpen(open: Boolean) {
        _uiState.update { st ->
            if (open) lastSeenRoomMsgCount = st.roomMessages.size
            st.copy(isRoomChatOpen = open, unreadRoomCount = if (open) 0 else st.unreadRoomCount)
        }
    }

    fun sendRoomMessage(rawText: String, onSent: () -> Unit = {}) {
        val roomCode = _uiState.value.activeRoomCode ?: return
        val now = System.currentTimeMillis()
        when (val check = ChatSpamGuard.validate(rawText, lastSentRoomText, lastSentRoomAtMs, now)) {
            is ChatValidationResult.Rejected -> {
                _uiState.update { it.copy(socialError = check.reason) }
            }
            is ChatValidationResult.Valid -> {
                lastSentRoomText = check.cleanText
                lastSentRoomAtMs = now
                onSent()
                viewModelScope.launch {
                    repo.sendRoomMessage(roomCode, currentDisplayName, currentCharacterId, check.cleanText)
                        .onFailure { err ->
                            _uiState.update { it.copy(socialError = err.localizedMessage ?: "No se pudo enviar el mensaje.") }
                        }
                }
            }
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(socialMessage = null, socialError = null) }
    }

    override fun onCleared() {
        heartbeatJob?.cancel()
        presenceProfilesJob?.cancel()
        directChatJob?.cancel()
        roomChatJob?.cancel()
        super.onCleared()
    }
}
