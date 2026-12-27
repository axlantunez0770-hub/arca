package com.example.arcana.online

import com.google.firebase.Timestamp

enum class PresenceStatus(val label: String) {
    ONLINE("En línea"),
    OFFLINE("Desconectado"),
    IN_GAME("En partida"),
    BUSY("Ocupado")
}

enum class RequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELLED
}

object SocialIds {
    const val PRESENCE_STALE_MS = 90_000L
    const val HEARTBEAT_INTERVAL_MS = 30_000L
    const val CHAT_COOLDOWN_MS = 1_500L
    const val CHAT_DUPLICATE_WINDOW_MS = 10_000L
    const val CHAT_MAX_LEN = 300

    fun pairId(uidA: String, uidB: String): String =
        listOf(uidA.trim(), uidB.trim()).sorted().joinToString("_")

    fun inviteId(roomCode: String, toUid: String): String =
        "${roomCode.trim()}_${toUid.trim()}"
}

data class PublicUserProfile(
    val userId: String,
    val displayName: String,
    val displayNameLower: String,
    val avatarColorIndex: Int = 0,
    val defaultCharacterId: String = "hechicero_astral",
    val presenceStatus: PresenceStatus = PresenceStatus.OFFLINE,
    val activeRoomCode: String? = null,
    val lastActiveAtMs: Long = 0L
) {
    /**
     * Calcula el estado real de presencia usando la última marca temporal del servidor.
     * Un usuario sin latido en los últimos 90 segundos se muestra como Desconectado.
     */
    fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): PresenceStatus {
        if (presenceStatus == PresenceStatus.OFFLINE) return PresenceStatus.OFFLINE
        if (lastActiveAtMs <= 0L) return PresenceStatus.OFFLINE
        return if ((nowMs - lastActiveAtMs) > SocialIds.PRESENCE_STALE_MS) {
            PresenceStatus.OFFLINE
        } else presenceStatus
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): PublicUserProfile {
            val ts = (map["lastActiveAt"] as? Timestamp)?.toDate()?.time
                ?: (map["lastActiveAtMs"] as? Number)?.toLong()
                ?: 0L
            return PublicUserProfile(
                userId = (map["userId"] as? String).orEmpty(),
                displayName = (map["displayName"] as? String) ?: "Arcano",
                displayNameLower = (map["displayNameLower"] as? String).orEmpty(),
                avatarColorIndex = (map["avatarColorIndex"] as? Number)?.toInt() ?: 0,
                defaultCharacterId = (map["defaultCharacterId"] as? String)?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
                presenceStatus = safeEnum(map["presenceStatus"] as? String, PresenceStatus.OFFLINE),
                activeRoomCode = (map["activeRoomCode"] as? String)?.takeIf { it.isNotBlank() },
                lastActiveAtMs = ts
            )
        }
    }
}

data class FriendRequest(
    val pairId: String,
    val fromUid: String,
    val toUid: String,
    val fromName: String,
    val fromCharacterId: String,
    val toName: String,
    val toCharacterId: String,
    val status: RequestStatus,
    val updatedAtMs: Long = 0L
) {
    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): FriendRequest = FriendRequest(
            pairId = id,
            fromUid = (map["fromUid"] as? String).orEmpty(),
            toUid = (map["toUid"] as? String).orEmpty(),
            fromName = (map["fromName"] as? String) ?: "Arcano",
            fromCharacterId = (map["fromCharacterId"] as? String)?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
            toName = (map["toName"] as? String) ?: "Arcano",
            toCharacterId = (map["toCharacterId"] as? String)?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
            status = safeEnum(map["status"] as? String, RequestStatus.PENDING),
            updatedAtMs = (map["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }
}

data class FriendEntry(
    val pairId: String,
    val friendUid: String,
    val displayName: String,
    val characterId: String,
    val avatarColorIndex: Int = 0
)

data class GameInvitation(
    val inviteId: String,
    val roomCode: String,
    val fromUid: String,
    val fromName: String,
    val fromCharacterId: String,
    val toUid: String,
    val status: RequestStatus,
    val updatedAtMs: Long = 0L
) {
    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): GameInvitation = GameInvitation(
            inviteId = id,
            roomCode = (map["roomCode"] as? String).orEmpty(),
            fromUid = (map["fromUid"] as? String).orEmpty(),
            fromName = (map["fromName"] as? String) ?: "Arcano",
            fromCharacterId = (map["fromCharacterId"] as? String)?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
            toUid = (map["toUid"] as? String).orEmpty(),
            status = safeEnum(map["status"] as? String, RequestStatus.PENDING),
            updatedAtMs = (map["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        )
    }
}

data class ChatMessage(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val senderCharacterId: String,
    val text: String,
    val createdAtMs: Long = 0L
) {
    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): ChatMessage = ChatMessage(
            id = id,
            senderUid = (map["senderUid"] as? String).orEmpty(),
            senderName = (map["senderName"] as? String) ?: "Arcano",
            senderCharacterId = (map["senderCharacterId"] as? String)?.ifBlank { "hechicero_astral" } ?: "hechicero_astral",
            text = (map["text"] as? String).orEmpty(),
            createdAtMs = (map["createdAt"] as? Timestamp)?.toDate()?.time
                ?: (map["createdAtMs"] as? Number)?.toLong()
                ?: 0L
        )
    }
}

sealed class ChatValidationResult {
    data class Valid(val cleanText: String) : ChatValidationResult()
    data class Rejected(val reason: String) : ChatValidationResult()
}

object ChatSpamGuard {
    fun validate(
        rawText: String,
        lastSentText: String?,
        lastSentAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ChatValidationResult {
        val clean = rawText.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return ChatValidationResult.Rejected("Escribe un mensaje primero.")
        if (clean.length > SocialIds.CHAT_MAX_LEN) {
            return ChatValidationResult.Rejected("Máximo ${SocialIds.CHAT_MAX_LEN} caracteres por mensaje.")
        }
        val elapsed = nowMs - lastSentAtMs
        if (lastSentAtMs > 0L && elapsed in 0 until SocialIds.CHAT_COOLDOWN_MS) {
            return ChatValidationResult.Rejected("Espera un momento antes de enviar otro mensaje.")
        }
        if (lastSentText != null &&
            clean.equals(lastSentText, ignoreCase = true) &&
            lastSentAtMs > 0L &&
            elapsed in 0 until SocialIds.CHAT_DUPLICATE_WINDOW_MS
        ) {
            return ChatValidationResult.Rejected("Evita repetir el mismo mensaje seguido.")
        }
        return ChatValidationResult.Valid(clean)
    }
}
