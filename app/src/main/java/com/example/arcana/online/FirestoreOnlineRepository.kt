package com.example.arcana.online

import android.content.Context
import android.util.Log
import com.example.R
import com.example.arcana.data.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

private enum class OpType { GET, LIST, CREATE, UPDATE, DELETE }

private fun handleFirestoreError(error: Exception, op: OpType, path: String) {
    val authInfo = Firebase.auth.currentUser?.let { "uid=${it.uid}" } ?: "unauthenticated"
    Log.e("ArcanaOnlineRepo", "Firestore $op failed at $path ($authInfo): ${error.message}", error)
}

class FirestoreOnlineRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para jugar Online.")

    // ---------------- PROFILE ----------------

    suspend fun loadUserProfile(): Result<AccountProfile?> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(null)
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return Result.success(null)
            val profile = AccountProfile(
                displayName = (data["displayName"] as? String).orEmpty().take(24),
                avatarColorIndex = ((data["avatarColorIndex"] as? Number)?.toInt() ?: 0).coerceIn(0, 7),
                defaultCharacterId = (data["defaultCharacterId"] as? String)?.takeIf { it.isNotBlank() } ?: "hechicero_astral",
                portraitIndex = ((data["portraitIndex"] as? Number)?.toInt() ?: 0).coerceIn(0, 7),
                animationsEnabled = (data["animationsEnabled"] as? Boolean) ?: true,
                reducedMotion = (data["reducedMotion"] as? Boolean) ?: false,
                muted = (data["muted"] as? Boolean) ?: false,
                sfxVolume = ((data["sfxVolume"] as? Number)?.toFloat() ?: 0.90f).coerceIn(0f, 1f),
                turnReminderVibrationEnabled = (data["turnReminderVibrationEnabled"] as? Boolean) ?: true,
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserProfile(profile: AccountProfile): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = profile.displayName.trim().ifBlank { "Arcano" }.take(24)
            val cleanCharId = profile.defaultCharacterId.trim().ifBlank { "hechicero_astral" }.take(40)
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            val fields = mapOf(
                "displayName" to cleanName,
                "avatarColorIndex" to profile.avatarColorIndex.coerceIn(0, 7),
                "defaultCharacterId" to cleanCharId,
                "portraitIndex" to profile.portraitIndex.coerceIn(0, 7),
                "animationsEnabled" to profile.animationsEnabled,
                "reducedMotion" to profile.reducedMotion,
                "muted" to profile.muted,
                "sfxVolume" to profile.sfxVolume.coerceIn(0f, 1f).toDouble(),
                "turnReminderVibrationEnabled" to profile.turnReminderVibrationEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                ref.update(fields).await()
            } else {
                ref.set(
                    fields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- CAREER STATS (PERMANENT ONLINE HISTORY) ----------------

    suspend fun loadCareerStats(): Result<AccountCareerStats?> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("career").document("summary")
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(null)
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return Result.success(null)
            Result.success(AccountCareerStats.fromMap(data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun recordCareerMatchResult(summary: CareerMatchSummary): Result<AccountCareerStats> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("career").document("summary")
            path = ref.path
            val result = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val existingStats = if (snap.exists()) {
                    snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.let { AccountCareerStats.fromMap(it) }
                        ?: AccountCareerStats()
                } else {
                    AccountCareerStats()
                }
                val updatedStats = existingStats.recordMatch(summary)
                if (snap.exists()) {
                    if (updatedStats !== existingStats) {
                        tx.update(
                            ref,
                            updatedStats.toMap() + mapOf("updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                } else {
                    tx.set(
                        ref,
                        updatedStats.toMap() + mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                updatedStats
            }.await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- ROOM DISCOVERY / RECONNECT ----------------

    fun observeMyActiveRooms(): Flow<List<OnlineRoomSnapshot>> = flow {
        val uid = requireUserId()
        val path = "onlineRooms"
        emitAll(
            db.collection("onlineRooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { OnlineRoomSnapshot.fromMap(it) }
                    }.sortedByDescending { it.version }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (fsErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr, OpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomSnapshot?> = flow {
        val uid = requireUserId()
        val path = "onlineRooms/$roomCode"
        emitAll(
            db.collection("onlineRooms").document(roomCode)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) null
                    else doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.let { OnlineRoomSnapshot.fromMap(it) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (fsErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr, OpType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyPrivateHand(roomCode: String): Flow<List<ArcanaCard>> = flow {
        val uid = requireUserId()
        val path = "onlineRooms/$roomCode/privateHands/$uid"
        emitAll(
            db.collection("onlineRooms").document(roomCode)
                .collection("privateHands").document(uid)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) emptyList()
                    else {
                        val raw = (doc.get("cards") as? List<*>)
                            ?.mapNotNull { it as? Map<String, Any?> }
                            .orEmpty()
                        raw.map { cardFromMap(it) }
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (fsErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr, OpType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePendingActions(roomCode: String): Flow<List<OnlineActionCommand>> = flow {
        val uid = requireUserId()
        val path = "onlineRooms/$roomCode/actions"
        emitAll(
            db.collection("onlineRooms").document(roomCode)
                .collection("actions")
                .whereEqualTo("hostUid", uid)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: return@mapNotNull null
                        val cmd = OnlineActionCommand.fromMap(doc.id, data)
                        if (cmd.status == "PENDING") cmd else null
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (fsErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr, OpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ---------------- CREATE & JOIN ----------------

    suspend fun createRoom(
        displayName: String,
        maxPlayers: Int,
        avatarColorIndex: Int,
        preferredCharacterId: String? = null
    ): Result<String> {
        var path = "onlineRooms"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Anfitrión" }.take(24)
            val safeMax = maxPlayers.coerceIn(2, 8)
            var createdCode: String? = null
            for (attempt in 0 until 12) {
                val candidate = Random.nextInt(10000, 100000).toString()
                val docRef = db.collection("onlineRooms").document(candidate)
                path = docRef.path
                val exists = docRef.get().await().exists()
                if (!exists) {
                    val hostSeat = OnlineSeat(
                        id = uid,
                        uid = uid,
                        name = safeName,
                        isBot = false,
                        difficulty = BotDifficulty.MEDIO,
                        connected = true,
                        handCount = 0,
                        avatarColorIndex = avatarColorIndex.coerceIn(0, 7),
                        lastSeenMs = System.currentTimeMillis(),
                        characterId = ArcanaCharacters.resolve(preferredCharacterId, avatarColorIndex).id
                    )
                    val payload = mapOf(
                        "roomCode" to candidate,
                        "hostUid" to uid,
                        "status" to OnlineRoomStatus.WAITING.name,
                        "maxPlayers" to safeMax,
                        "memberUids" to listOf(uid),
                        "players" to listOf(hostSeat.toMap()),
                        "activeColor" to CardColor.ROJO.name,
                        "direction" to TurnDirection.CLOCKWISE.name,
                        "currentPlayerIndex" to 0,
                        "turnNumber" to 1,
                        "drawsThisTurn" to 0,
                        "hasPlayedCardThisTurn" to false,
                        "hasDrawnThisTurn" to false,
                        "discardTop" to emptyList<Map<String, Any>>(),
                        "drawPileCount" to 0,
                        "selectedSkillSlots" to emptyList<Int>(),
                        "activeEffects" to emptyList<Map<String, Any>>(),
                        "version" to 0,
                        "manualEndTurnMode" to false,
                        "deckRecycleCount" to 0,
                        "lockedCards" to emptyList<Map<String, Any>>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                    createdCode = candidate
                    break
                }
            }
            if (createdCode != null) Result.success(createdCode)
            else Result.failure(IllegalStateException("No se pudo generar un código único de 5 dígitos. Inténtalo de nuevo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        rawCode: String,
        displayName: String,
        avatarColorIndex: Int,
        preferredCharacterId: String? = null
    ): Result<String> {
        val code = rawCode.trim()
        if (!code.matches(Regex("^[0-9]{5}$"))) {
            return Result.failure(IllegalArgumentException("El código debe tener exactamente 5 dígitos numéricos."))
        }
        val path = "onlineRooms/$code"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Jugador" }.take(24)
            val docRef = db.collection("onlineRooms").document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("La sala $code no existe o fue cerrada."))
            }
            val data = snap.data ?: return Result.failure(IllegalStateException("No se pudo leer la sala $code."))
            val room = OnlineRoomSnapshot.fromMap(data)

            // Reconnection for an existing member (WAITING or PLAYING)
            if (uid in room.memberUids) {
                val updatedPlayers = room.players.map { seat ->
                    if (seat.uid == uid) seat.copy(connected = true, lastSeenMs = System.currentTimeMillis())
                    else seat
                }
                docRef.update(
                    mapOf(
                        "players" to updatedPlayers.map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(code)
            }

            if (room.status == OnlineRoomStatus.FINISHED) {
                return Result.failure(IllegalStateException("La partida en la sala $code ya finalizó."))
            }
            if (room.status != OnlineRoomStatus.WAITING) {
                return Result.failure(IllegalStateException("La partida en la sala $code ya comenzó."))
            }
            if (room.memberUids.size >= room.maxPlayers || room.players.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("La sala $code está llena (${room.maxPlayers}/${room.maxPlayers})."))
            }

            val occupiedIds = room.players.mapIndexed { idx, s ->
                ArcanaCharacters.resolve(s.characterId.ifBlank { null }, idx).id
            }
            val preferred = preferredCharacterId?.takeIf { it.isNotBlank() && it !in occupiedIds && ArcanaCharacters.byId(it) != null }
            val newSeat = OnlineSeat(
                id = uid,
                uid = uid,
                name = safeName,
                isBot = false,
                difficulty = BotDifficulty.MEDIO,
                connected = true,
                handCount = 0,
                avatarColorIndex = avatarColorIndex.coerceIn(0, 7),
                lastSeenMs = System.currentTimeMillis(),
                characterId = preferred ?: ArcanaCharacters.firstAvailableId(occupiedIds)
            )
            docRef.update(
                mapOf(
                    "memberUids" to (room.memberUids + uid),
                    "players" to (room.players + newSeat).map { it.toMap() },
                    "version" to (room.version + 1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- WAITING ROOM CONTROLS (HOST) ----------------

    suspend fun addBotSeat(room: OnlineRoomSnapshot, difficulty: BotDifficulty): Result<Unit> {
        val path = "onlineRooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (room.hostUid != uid) return Result.failure(IllegalStateException("Solo el anfitrión puede agregar bots."))
            if (room.status != OnlineRoomStatus.WAITING) return Result.failure(IllegalStateException("La partida ya inició."))
            if (room.players.size >= room.maxPlayers) return Result.failure(IllegalStateException("La sala ya está llena."))
            val occupiedIds = room.players.mapIndexed { idx, s ->
                ArcanaCharacters.resolve(s.characterId.ifBlank { null }, idx).id
            }
            val botCharId = ArcanaCharacters.firstAvailableId(occupiedIds)
            val botChar = ArcanaCharacters.byId(botCharId)
            val botName = botChar?.defaultName ?: ArcanaNames.randomUnique(room.players.map { it.name })
            val botSeat = OnlineSeat(
                id = "bot_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                uid = "",
                name = botName,
                isBot = true,
                difficulty = difficulty,
                connected = true,
                handCount = 0,
                avatarColorIndex = room.players.size % 8,
                lastSeenMs = System.currentTimeMillis(),
                characterId = botCharId
            )
            db.collection("onlineRooms").document(room.roomCode).update(
                mapOf(
                    "players" to (room.players + botSeat).map { it.toMap() },
                    "version" to (room.version + 1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeBotSeat(room: OnlineRoomSnapshot, botId: String): Result<Unit> {
        val path = "onlineRooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (room.hostUid != uid) return Result.failure(IllegalStateException("Solo el anfitrión puede quitar bots."))
            val updated = room.players.filterNot { it.id == botId && it.isBot }
            db.collection("onlineRooms").document(room.roomCode).update(
                mapOf(
                    "players" to updated.map { it.toMap() },
                    "version" to (room.version + 1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOrCloseRoom(room: OnlineRoomSnapshot): Result<Unit> {
        val path = "onlineRooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("onlineRooms").document(room.roomCode)
            if (room.hostUid == uid) {
                val nextHumans = room.memberUids.filter { it != uid }
                if (nextHumans.isEmpty() && room.status == OnlineRoomStatus.WAITING) {
                    ref.delete().await()
                } else if (nextHumans.isNotEmpty() && room.status != OnlineRoomStatus.FINISHED) {
                    val newHost = nextHumans.first()
                    val updatedPlayers = room.players.mapNotNull { seat ->
                        if (seat.uid == uid) {
                            if (room.status == OnlineRoomStatus.WAITING) null
                            else seat.copy(connected = false, lastSeenMs = System.currentTimeMillis())
                        } else seat
                    }
                    ref.update(
                        mapOf(
                            "hostUid" to newHost,
                            "memberUids" to if (room.status == OnlineRoomStatus.WAITING) nextHumans else room.memberUids,
                            "players" to updatedPlayers.map { it.toMap() },
                            "version" to (room.version + 1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else if (uid in room.memberUids) {
                val nextMembers = room.memberUids.filter { it != uid }
                val updatedPlayers = room.players.filterNot { it.uid == uid }
                ref.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "players" to updatedPlayers.map { it.toMap() },
                        "version" to (room.version + 1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPresenceConnected(room: OnlineRoomSnapshot, connected: Boolean): Result<Unit> {
        val path = "onlineRooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (uid !in room.memberUids) return Result.success(Unit)
            val updatedPlayers = room.players.map { seat ->
                if (seat.uid == uid) seat.copy(connected = connected, lastSeenMs = System.currentTimeMillis())
                else seat
            }
            db.collection("onlineRooms").document(room.roomCode).update(
                mapOf(
                    "players" to updatedPlayers.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Actualiza de forma transaccional el personaje y nombre de un asiento online.
     * - Si otro HUMANO ya ocupa ese personaje → bloquea y devuelve error claro.
     * - Si un BOT lo ocupa → asigna el personaje solicitado y reasigna al bot otro libre.
     */
    suspend fun updateSeatCharacterTransactional(
        roomCode: String,
        targetSeatId: String,
        requestedCharacterId: String,
        updatedName: String
    ): Result<Unit> {
        val path = "onlineRooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("onlineRooms").document(roomCode)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val data = snap.data ?: throw IllegalStateException("La sala ya no existe.")
                val room = OnlineRoomSnapshot.fromMap(data)
                val targetSeat = room.players.find { it.id == targetSeatId }
                    ?: throw IllegalStateException("Participante no encontrado.")
                val canEdit = targetSeat.uid == uid || (targetSeat.isBot && room.hostUid == uid)
                if (!canEdit) throw IllegalStateException("No tienes permiso para editar este personaje.")

                val asPlayers = room.players.mapIndexed { idx, s ->
                    Player(
                        id = s.id,
                        name = s.name,
                        type = if (s.isBot) PlayerType.BOT else PlayerType.HUMAN,
                        difficulty = s.difficulty,
                        characterId = s.characterId.ifBlank { ArcanaCharacters.resolve(null, idx).id }
                    )
                }
                val res = ArcanaCharacters.selectCharacter(
                    players = asPlayers,
                    targetPlayerId = targetSeatId,
                    requestedCharacterId = requestedCharacterId,
                    applyDefaultName = false
                )
                when (res) {
                    is CharacterSelectionResult.OccupiedByHuman ->
                        throw IllegalStateException("Personaje ocupado por ${res.holderName}. Elige otro.")
                    is CharacterSelectionResult.Applied -> {
                        val cleanName = updatedName.trim().ifBlank { res.assignedCharacter.defaultName }.take(24)
                        val updatedSeats = room.players.mapIndexed { idx, seat ->
                            val mapped = res.updatedPlayers[idx]
                            seat.copy(
                                characterId = mapped.characterId ?: seat.characterId,
                                name = if (seat.id == targetSeatId) cleanName else seat.name,
                                lastSeenMs = System.currentTimeMillis()
                            )
                        }
                        tx.update(
                            ref,
                            mapOf(
                                "players" to updatedSeats.map { it.toMap() },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendHeartbeat(room: OnlineRoomSnapshot): Result<Unit> =
        setPresenceConnected(room, connected = true)

    // ---------------- AUTHORITATIVE STATE COMMIT (HOST) ----------------

    suspend fun loadHostEngineState(roomCode: String): Result<EnCasaGameState?> {
        val path = "onlineRooms/$roomCode/engineState/current"
        return try {
            requireUserId()
            val snap = db.collection("onlineRooms").document(roomCode)
                .collection("engineState").document("current")
                .get().await()
            if (!snap.exists()) return Result.success(null)
            val raw = snap.get("stateData") as? Map<*, *> ?: return Result.success(null)
            @Suppress("UNCHECKED_CAST")
            Result.success(engineStateFromMap(raw as Map<String, Any?>))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun commitEngineState(
        room: OnlineRoomSnapshot,
        state: EnCasaGameState,
        lastActionId: String? = null,
        presentationEvent: SharedPresentationEvent? = null
    ): Result<Unit> {
        val path = "onlineRooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (room.hostUid != uid) return Result.failure(IllegalStateException("Solo el anfitrión puede confirmar estado."))

            val batch = db.batch()
            val roomRef = db.collection("onlineRooms").document(room.roomCode)
            val nextVersion = room.version + 1
            val seatById = room.players.associateBy { it.id }

            val updatedSeats = state.players.mapIndexed { idx, p ->
                val prev = seatById[p.id]
                OnlineSeat(
                    id = p.id,
                    uid = prev?.uid ?: if (p.type == PlayerType.HUMAN) p.id else "",
                    name = p.name,
                    isBot = p.type == PlayerType.BOT,
                    difficulty = p.difficulty,
                    connected = prev?.connected ?: true,
                    handCount = p.hand.size,
                    avatarColorIndex = prev?.avatarColorIndex ?: (idx % 8),
                    lastSeenMs = prev?.lastSeenMs ?: System.currentTimeMillis(),
                    characterId = p.characterId ?: prev?.characterId ?: ArcanaCharacters.resolve(null, idx).id
                )
            }

            val nextStatus = when (state.phase) {
                GamePhase.FINISHED -> OnlineRoomStatus.FINISHED.name
                else -> OnlineRoomStatus.PLAYING.name
            }

            val publicRoomUpdate = buildMap<String, Any?> {
                put("status", nextStatus)
                put("players", updatedSeats.map { it.toMap() })
                put("activeColor", state.activeColor.name)
                put("direction", state.direction.name)
                put("currentPlayerIndex", state.currentPlayerIndex.coerceIn(0, 7))
                put("turnNumber", state.turnNumber.coerceAtLeast(1))
                put("drawsThisTurn", state.drawsThisTurn.coerceIn(0, 4))
                put("hasPlayedCardThisTurn", state.hasPlayedCardThisTurn)
                put("hasDrawnThisTurn", state.hasDrawnThisTurn)
                put("discardTop", state.discardPile.takeLast(4).map { cardToMap(it) })
                put("drawPileCount", state.drawPile.size.coerceIn(0, 112))
                put("selectedSkillSlots", state.selectedSkillSlots.take(16))
                put("activeEffects", state.activeEffects.take(32).map { effectToMap(it) })
                put("pendingProcedurePublic", state.pendingProcedure?.let { OnlineProcedurePublic.fromEngine(it, state).toMap() })
                put("winnerId", state.winnerId)
                put("finishReason", state.finishReason.take(240))
                put("lastEffectBanner", state.lastEffectBanner?.take(240))
                put("lastActionId", lastActionId)
                put("version", nextVersion)
                put("manualEndTurnMode", state.manualEndTurnMode)
                put("deckRecycleCount", state.deckRecycleCount.coerceIn(0, 10000))
                put("lockedCards", state.lockedCards.take(32).map { lockedCardToMap(it) })
                put("lastWinningCards", state.lastWinningCards.take(8).map { cardToMap(it) })
                put("matchAwards", state.matchAwards.take(8).map { matchAwardToMap(it) })
                put("finalScores", state.finalScores.take(8).map { finalScoreToMap(it) })
                put("winnerRecorded", state.winnerRecorded)
                put("history", state.history.takeLast(40).map { historyEntryToMap(it) })
                if (state.phase == GamePhase.FINISHED && state.playerStats.isNotEmpty()) {
                    put("playerStats", state.playerStats.entries.take(8).associate { it.key to playerStatsToMap(it.value) })
                }
                if (presentationEvent != null) {
                    put("lastPresentationEvent", presentationEvent.toMap())
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            // Note: keep explicit null for clearing optional pendingProcedurePublic on update
            batch.update(roomRef, publicRoomUpdate)

            // Update each human player's strictly private hand document
            for (seat in updatedSeats) {
                if (!seat.isBot && seat.uid.isNotBlank()) {
                    val cards = state.players.find { it.id == seat.id }?.hand.orEmpty()
                    val handRef = roomRef.collection("privateHands").document(seat.uid)
                    batch.set(
                        handRef,
                        mapOf(
                            "ownerUid" to seat.uid,
                            "roomCode" to room.roomCode,
                            "hostUid" to uid,
                            "cards" to cards.map { cardToMap(it) },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Persist full authoritative engineState for reconnect / host transfer
            val engRef = roomRef.collection("engineState").document("current")
            batch.set(
                engRef,
                mapOf(
                    "hostUid" to uid,
                    "roomCode" to room.roomCode,
                    "version" to nextVersion,
                    "stateData" to engineStateToMap(state),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markActionStatus(
        roomCode: String,
        actionId: String,
        status: String,
        errorMessage: String? = null
    ): Result<Unit> {
        val path = "onlineRooms/$roomCode/actions/$actionId"
        return try {
            requireUserId()
            val updateMap = buildMap<String, Any?> {
                put("status", status)
                put("errorMessage", errorMessage?.take(240))
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }.mapValues { it.value!! }
            db.collection("onlineRooms").document(roomCode)
                .collection("actions").document(actionId)
                .update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- CLIENT ACTION SUBMISSION ----------------

    suspend fun submitAction(
        room: OnlineRoomSnapshot,
        type: OnlineActionType,
        cardIds: List<String>? = null,
        targetId: String? = null,
        secondTargetId: String? = null,
        color: CardColor? = null,
        direction: TurnDirection? = null,
        flag: Boolean? = null
    ): Result<Unit> {
        var path = "onlineRooms/${room.roomCode}/actions"
        return try {
            val uid = requireUserId()
            val nonce = "n_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
            val docRef = db.collection("onlineRooms").document(room.roomCode)
                .collection("actions").document(nonce)
            path = docRef.path
            val payload = buildMap<String, Any?> {
                put("actorUid", uid)
                put("hostUid", room.hostUid)
                put("actionType", type.name)
                put("clientNonce", nonce)
                put("status", "PENDING")
                put("cardIds", cardIds?.take(20))
                put("targetId", targetId)
                put("secondTargetId", secondTargetId)
                put("color", color?.name)
                put("direction", direction?.name)
                put("flag", flag)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }.mapValues { it.value!! }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OpType.CREATE, path)
            Result.failure(e)
        }
    }
}
