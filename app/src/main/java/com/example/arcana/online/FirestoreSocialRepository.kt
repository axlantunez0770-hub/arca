package com.example.arcana.online

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await

/**
 * Repositorio real en Firestore para el sistema social online:
 * - Perfiles públicos y presencia en tiempo real por latido (`lastActiveAt`)
 * - Búsqueda de usuarios por nombre o UID
 * - Solicitudes de amistad sin duplicados (ID determinista `uidA_uidB`)
 * - Lista de amigos y eliminación mutua
 * - Invitaciones a sala sin duplicados (`roomCode_toUid`) con validación de cupo/estado
 * - Chat privado entre amigos y chat de sala/partida
 */
class FirestoreSocialRepository(private val context: Context) {

    private val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private val firestore: FirebaseFirestore?
        get() = if (isConfigured) Firebase.firestore else null

    private fun currentUid(): String? =
        if (isConfigured) Firebase.auth.currentUser?.uid else null

    private fun requireDb(): FirebaseFirestore =
        firestore ?: throw IllegalStateException("Firebase no está configurado en este dispositivo.")

    private fun requireUid(): String =
        currentUid() ?: throw IllegalStateException("Debes iniciar sesión para usar funciones sociales.")

    // ---------------- PRESENCE & PUBLIC PROFILE ----------------

    suspend fun publishPresence(
        displayName: String,
        avatarColorIndex: Int,
        characterId: String,
        status: PresenceStatus,
        activeRoomCode: String? = null
    ): Result<Unit> = runCatching {
        val db = requireDb()
        val uid = requireUid()
        val cleanName = displayName.trim().ifBlank { "Arcano" }.take(24)
        val payload = buildMap<String, Any?> {
            put("userId", uid)
            put("displayName", cleanName)
            put("displayNameLower", cleanName.lowercase())
            put("avatarColorIndex", avatarColorIndex.coerceIn(0, 7))
            put("defaultCharacterId", characterId.trim().ifBlank { "hechicero_astral" }.take(40))
            put("presenceStatus", status.name)
            put("activeRoomCode", activeRoomCode?.takeIf { it.matches(Regex("^[0-9]{5}$")) })
            put("lastActiveAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
        db.collection("publicUsers").document(uid).set(payload).await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    fun observePublicUsers(uids: List<String>): Flow<Map<String, PublicUserProfile>> {
        val db = firestore ?: return emptyFlow()
        val cleanUids = uids.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanUids.isEmpty()) return emptyFlow()
        return callbackFlow {
            val reg = db.collection("publicUsers")
                .whereIn("userId", cleanUids)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val map = snap?.documents.orEmpty().mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val profile = PublicUserProfile.fromMap(data)
                        if (profile.userId.isNotBlank()) profile.userId to profile else null
                    }.toMap()
                    trySend(map)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun searchUsers(rawQuery: String): Result<List<PublicUserProfile>> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        val query = rawQuery.trim()
        if (query.length < 2) return@runCatching emptyList()

        val found = LinkedHashMap<String, PublicUserProfile>()

        // 1. Exact UID lookup
        val exactDoc = db.collection("publicUsers").document(query).get().await()
        if (exactDoc.exists()) {
            exactDoc.data?.let { data ->
                val profile = PublicUserProfile.fromMap(data)
                if (profile.userId != selfUid && profile.userId.isNotBlank()) {
                    found[profile.userId] = profile
                }
            }
        }

        // 2. Prefix search by lowercase displayName
        val lower = query.lowercase()
        val byName = db.collection("publicUsers")
            .orderBy("displayNameLower")
            .startAt(lower)
            .endAt("$lower\uf8ff")
            .limit(15)
            .get()
            .await()

        byName.documents.forEach { doc ->
            val data = doc.data ?: return@forEach
            val profile = PublicUserProfile.fromMap(data)
            if (profile.userId != selfUid && profile.userId.isNotBlank()) {
                found[profile.userId] = profile
            }
        }
        found.values.toList()
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    // ---------------- FRIENDS & REQUESTS ----------------

    suspend fun sendFriendRequest(
        selfName: String,
        selfCharacterId: String,
        target: PublicUserProfile
    ): Result<Unit> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        if (target.userId.isBlank() || target.userId == selfUid) {
            throw IllegalArgumentException("No puedes enviarte una solicitud a ti mismo.")
        }
        val pairId = SocialIds.pairId(selfUid, target.userId)
        val friendshipSnap = db.collection("friendships").document(pairId).get().await()
        if (friendshipSnap.exists()) {
            throw IllegalStateException("${target.displayName} ya está en tu lista de amigos.")
        }
        val reqRef = db.collection("friendRequests").document(pairId)
        val existingReq = reqRef.get().await()
        if (existingReq.exists() && existingReq.getString("status") == RequestStatus.PENDING.name) {
            throw IllegalStateException("Ya existe una solicitud pendiente con ${target.displayName}.")
        }
        val payload = mapOf(
            "fromUid" to selfUid,
            "toUid" to target.userId,
            "fromName" to selfName.trim().ifBlank { "Arcano" }.take(24),
            "fromCharacterId" to selfCharacterId.ifBlank { "hechicero_astral" }.take(40),
            "toName" to target.displayName.trim().ifBlank { "Arcano" }.take(24),
            "toCharacterId" to target.defaultCharacterId.ifBlank { "hechicero_astral" }.take(40),
            "status" to RequestStatus.PENDING.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        reqRef.set(payload).await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    fun observeIncomingRequests(): Flow<List<FriendRequest>> {
        val db = firestore ?: return emptyFlow()
        val uid = currentUid() ?: return emptyFlow()
        return callbackFlow {
            val reg = db.collection("friendRequests")
                .whereEqualTo("toUid", uid)
                .whereEqualTo("status", RequestStatus.PENDING.name)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { FriendRequest.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeOutgoingRequests(): Flow<List<FriendRequest>> {
        val db = firestore ?: return emptyFlow()
        val uid = currentUid() ?: return emptyFlow()
        return callbackFlow {
            val reg = db.collection("friendRequests")
                .whereEqualTo("fromUid", uid)
                .whereEqualTo("status", RequestStatus.PENDING.name)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { FriendRequest.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun acceptFriendRequest(req: FriendRequest, selfColorIndex: Int): Result<Unit> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        if (req.toUid != selfUid) throw SecurityException("Solo el destinatario puede aceptar.")
        val pairId = req.pairId
        val reqRef = db.collection("friendRequests").document(pairId)
        val friendRef = db.collection("friendships").document(pairId)
        val sortedMembers = listOf(req.fromUid, req.toUid).sorted()
        val batch = db.batch()
        batch.update(
            reqRef,
            mapOf(
                "status" to RequestStatus.ACCEPTED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            friendRef,
            mapOf(
                "memberUids" to sortedMembers,
                "profiles" to mapOf(
                    req.fromUid to mapOf(
                        "displayName" to req.fromName,
                        "characterId" to req.fromCharacterId,
                        "avatarColorIndex" to 0
                    ),
                    req.toUid to mapOf(
                        "displayName" to req.toName,
                        "characterId" to req.toCharacterId,
                        "avatarColorIndex" to selfColorIndex.coerceIn(0, 7)
                    )
                ),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    suspend fun updateFriendRequestStatus(pairId: String, nextStatus: RequestStatus): Result<Unit> = runCatching {
        val db = requireDb()
        requireUid()
        db.collection("friendRequests").document(pairId)
            .update(
                mapOf(
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    fun observeFriends(): Flow<List<FriendEntry>> {
        val db = firestore ?: return emptyFlow()
        val uid = currentUid() ?: return emptyFlow()
        return callbackFlow {
            val reg = db.collection("friendships")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val entries = snap?.documents.orEmpty().mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val members = data.stringList("memberUids")
                        val otherUid = members.firstOrNull { it != uid } ?: return@mapNotNull null
                        @Suppress("UNCHECKED_CAST")
                        val profiles = data["profiles"] as? Map<String, Map<String, Any?>>
                        val otherProfile = profiles?.get(otherUid)
                        FriendEntry(
                            pairId = doc.id,
                            friendUid = otherUid,
                            displayName = (otherProfile?.get("displayName") as? String) ?: "Arcano",
                            characterId = (otherProfile?.get("characterId") as? String)?.ifBlank { "hechicero_astral" }
                                ?: "hechicero_astral",
                            avatarColorIndex = (otherProfile?.get("avatarColorIndex") as? Number)?.toInt() ?: 0
                        )
                    }
                    trySend(entries)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun removeFriend(pairId: String): Result<Unit> = runCatching {
        val db = requireDb()
        requireUid()
        db.collection("friendships").document(pairId).delete().await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    // ---------------- GAME INVITATIONS ----------------

    suspend fun sendGameInvite(
        roomCode: String,
        selfName: String,
        selfCharacterId: String,
        toUid: String
    ): Result<Unit> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        val code = roomCode.trim()
        if (!code.matches(Regex("^[0-9]{5}$"))) {
            throw IllegalArgumentException("Código de sala inválido.")
        }
        val invId = SocialIds.inviteId(code, toUid)
        val invRef = db.collection("gameInvitations").document(invId)
        val existing = invRef.get().await()
        if (existing.exists() && existing.getString("status") == RequestStatus.PENDING.name) {
            throw IllegalStateException("Ya enviaste una invitación pendiente a esta sala.")
        }
        invRef.set(
            mapOf(
                "roomCode" to code,
                "fromUid" to selfUid,
                "fromName" to selfName.trim().ifBlank { "Arcano" }.take(24),
                "fromCharacterId" to selfCharacterId.ifBlank { "hechicero_astral" }.take(40),
                "toUid" to toUid,
                "status" to RequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    fun observeIncomingInvites(): Flow<List<GameInvitation>> {
        val db = firestore ?: return emptyFlow()
        val uid = currentUid() ?: return emptyFlow()
        return callbackFlow {
            val reg = db.collection("gameInvitations")
                .whereEqualTo("toUid", uid)
                .whereEqualTo("status", RequestStatus.PENDING.name)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { GameInvitation.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeSentInvites(): Flow<List<GameInvitation>> {
        val db = firestore ?: return emptyFlow()
        val uid = currentUid() ?: return emptyFlow()
        return callbackFlow {
            val reg = db.collection("gameInvitations")
                .whereEqualTo("fromUid", uid)
                .whereEqualTo("status", RequestStatus.PENDING.name)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { GameInvitation.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun updateGameInviteStatus(inviteId: String, nextStatus: RequestStatus): Result<Unit> = runCatching {
        val db = requireDb()
        requireUid()
        db.collection("gameInvitations").document(inviteId)
            .update(
                mapOf(
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    // ---------------- DIRECT & ROOM CHAT ----------------

    fun observeDirectMessages(friendUid: String): Flow<List<ChatMessage>> {
        val db = firestore ?: return emptyFlow()
        val selfUid = currentUid() ?: return emptyFlow()
        val chatId = SocialIds.pairId(selfUid, friendUid)
        return callbackFlow {
            val reg = db.collection("directChats")
                .document(chatId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { ChatMessage.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun sendDirectMessage(
        friendUid: String,
        senderName: String,
        senderCharacterId: String,
        cleanText: String
    ): Result<Unit> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        val chatId = SocialIds.pairId(selfUid, friendUid)
        val payload = mapOf(
            "senderUid" to selfUid,
            "senderName" to senderName.trim().ifBlank { "Arcano" }.take(24),
            "senderCharacterId" to senderCharacterId.ifBlank { "hechicero_astral" }.take(40),
            "text" to cleanText.take(SocialIds.CHAT_MAX_LEN),
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("directChats").document(chatId).collection("messages").add(payload).await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }

    fun observeRoomMessages(roomCode: String): Flow<List<ChatMessage>> {
        val db = firestore ?: return emptyFlow()
        if (!roomCode.matches(Regex("^[0-9]{5}$"))) return emptyFlow()
        return callbackFlow {
            val reg = db.collection("onlineRooms")
                .document(roomCode)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        close(err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        doc.data?.let { ChatMessage.fromMap(doc.id, it) }
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun sendRoomMessage(
        roomCode: String,
        senderName: String,
        senderCharacterId: String,
        cleanText: String
    ): Result<Unit> = runCatching {
        val db = requireDb()
        val selfUid = requireUid()
        val payload = mapOf(
            "senderUid" to selfUid,
            "senderName" to senderName.trim().ifBlank { "Arcano" }.take(24),
            "senderCharacterId" to senderCharacterId.ifBlank { "hechicero_astral" }.take(40),
            "text" to cleanText.take(SocialIds.CHAT_MAX_LEN),
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("onlineRooms").document(roomCode).collection("messages").add(payload).await()
        Unit
    }.recoverCatching { if (it is CancellationException) throw it else throw it }
}
