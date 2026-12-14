package com.example.nbafantasy.data.repository

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.network.NbaApiService
import com.example.nbafantasy.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Single source of truth for each league's player list (`GET /api/leagues/{id}/players`),
 * shared by the Draft, Team and Trade screens.
 *
 * Screens observe [players] and show cached data immediately, then call [refresh] to
 * revalidate. Every roster-changing action goes through this repository and refreshes the
 * cache afterwards, so all screens stay consistent.
 */
object LeaguePlayersRepository {

    private class LeagueCache {
        val players = MutableStateFlow<List<Player>?>(null)
        val mutex = Mutex()
        /** Ticket of the most recent fetch; guarded by [mutex]. */
        var lastFetchTicket = 0L
    }

    private val caches = ConcurrentHashMap<Long, LeagueCache>()
    private val tickets = AtomicLong(0)

    private val api: NbaApiService
        get() = RetrofitClient.nbaApiService

    private fun cache(leagueId: Long): LeagueCache =
        caches.computeIfAbsent(leagueId) { LeagueCache() }

    /** The league's players; `null` until loaded for the first time. */
    fun players(leagueId: Long): StateFlow<List<Player>?> = cache(leagueId).players.asStateFlow()

    /**
     * Fetches the latest player list and publishes it. Calls that overlap are coalesced: if a
     * fetch that *started after* this call completes first, its result is reused, so callers
     * always get data at least as fresh as the moment they asked.
     */
    suspend fun refresh(leagueId: Long): List<Player> {
        val cache = cache(leagueId)
        val requested = tickets.incrementAndGet()
        return cache.mutex.withLock {
            val current = cache.players.value
            if (current != null && cache.lastFetchTicket > requested) {
                return@withLock current
            }
            cache.lastFetchTicket = tickets.incrementAndGet()
            api.getLeaguePlayers(leagueId).also { cache.players.value = it }
        }
    }

    // --- Roster-changing actions --------------------------------------------------------
    // Each returns the backend's message. The follow-up refresh is best-effort: the action
    // already succeeded, and a stale cache is corrected by the next refresh.

    suspend fun draftPlayer(leagueId: Long, playerId: Long): String =
        api.draftPlayer(leagueId, playerId).string().also { refreshQuietly(leagueId) }

    suspend fun setRole(leagueId: Long, playerId: Long, role: LineupRole): String =
        api.setRole(leagueId, playerId, role).string().also { refreshQuietly(leagueId) }

    /** Exchanges the lineup roles of two of the user's players, atomically. */
    suspend fun swapRoles(leagueId: Long, playerId: Long, otherPlayerId: Long): String =
        api.swapRoles(leagueId, playerId, otherPlayerId).string().also { refreshQuietly(leagueId) }

    suspend fun applyPowerUp(leagueId: Long, playerId: Long, type: PowerUpType): String =
        api.applyPowerUp(leagueId, playerId, NbaApiService.ApplyPowerUpRequest(type))
            .string()
            .also { refreshQuietly(leagueId) }

    /** Drops all cached data, e.g. on logout so the next user never sees stale roster flags. */
    fun clear() {
        caches.clear()
    }

    private suspend fun refreshQuietly(leagueId: Long) {
        try {
            refresh(leagueId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Ignored on purpose; see comment above.
        }
    }
}
