package com.example.arcana.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Arquitectura extensible para la modalidad ONLINE en tiempo real.
 *
 * Garantía de privacidad:
 * En una implementación conectada, cada cliente recibe una proyección filtrada
 * (OnlinePlayerView) que contiene exclusivamente su mano privada y los datos públicos.
 * Nunca se transmiten las manos privadas de otros jugadores.
 */
data class OnlinePlayerView(
    val matchCode: String,
    val selfPlayerId: String,
    val selfHand: List<ArcanaCard>,
    val publicOpponentCounts: Map<String, Int>,
    val activeColor: CardColor,
    val direction: TurnDirection,
    val activeEffects: List<ActiveEffect>,
    val authorizedProcedure: PendingProcedure?
)

data class OnlineAvailability(
    val isBackendConfigured: Boolean,
    val message: String
)

interface OnlineMatchRepository {
    val availability: OnlineAvailability
    fun observeMatchView(matchCode: String, selfPlayerId: String): Flow<OnlinePlayerView?>
    suspend fun createRoom(hostName: String, maxPlayers: Int): Result<String>
    suspend fun joinRoom(matchCode: String, playerName: String): Result<Unit>
    suspend fun submitAction(matchCode: String, actionLabel: String): Result<Unit>
    suspend fun reconnect(matchCode: String): Result<Unit>
}

/**
 * Implementación local honesta mientras no exista backend en la nube habilitado.
 * No simula salas falsas ni jugadores ficticios.
 */
class UnavailableOnlineMatchRepository : OnlineMatchRepository {
    override val availability: OnlineAvailability = OnlineAvailability(
        isBackendConfigured = false,
        message = "La sincronización online en tiempo real requiere habilitar Firebase. La arquitectura de vistas privadas y motor central ya está lista para conectarse sin reconstruir el juego."
    )

    override fun observeMatchView(matchCode: String, selfPlayerId: String): Flow<OnlinePlayerView?> =
        flowOf(null)

    override suspend fun createRoom(hostName: String, maxPlayers: Int): Result<String> =
        Result.failure(IllegalStateException(availability.message))

    override suspend fun joinRoom(matchCode: String, playerName: String): Result<Unit> =
        Result.failure(IllegalStateException(availability.message))

    override suspend fun submitAction(matchCode: String, actionLabel: String): Result<Unit> =
        Result.failure(IllegalStateException(availability.message))

    override suspend fun reconnect(matchCode: String): Result<Unit> =
        Result.failure(IllegalStateException(availability.message))
}
