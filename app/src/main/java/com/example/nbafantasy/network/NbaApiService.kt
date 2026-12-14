package com.example.nbafantasy.network

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.DraftOverview
import com.example.nbafantasy.data.models.League
import com.example.nbafantasy.data.models.PowerUpInventory
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.PlayerStats
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.StandingEntry
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetType
import com.example.nbafantasy.data.models.TradeOffer
import com.example.nbafantasy.data.models.TradeTeam
import com.example.nbafantasy.network.requests.AuthRequest
import com.example.nbafantasy.network.responses.AuthResponse
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface NbaApiService {

    data class JoinLeagueRequest(val leagueId: Long, val teamName: String)
    data class CreateLeagueRequest(val name: String, val maxTeams: Int, val teamName: String)
    data class ApplyPowerUpRequest(val type: PowerUpType)
    data class TradeAssetRequest(
        val type: TradeAssetType,
        val playerId: Long? = null,
        val powerUpType: PowerUpType? = null,
        val quantity: Double = 1.0
    )
    data class CreateTradeRequest(
        val receivingTeamId: Long,
        val offered: List<TradeAssetRequest>,
        val requested: List<TradeAssetRequest>
    )

    // --- AUTHENTICATION ENDPOINTS ---

    @POST("api/auth/login")
    suspend fun login(@Body request: AuthRequest): AuthResponse

    @POST("api/auth/register")
    suspend fun register(@Body request: AuthRequest): ResponseBody

    // --- LEAGUE ENDPOINTS ---

    @GET("api/leagues")
    suspend fun getLeagues(): List<League>

    @POST("api/leagues")
    suspend fun createLeague(@Body request: CreateLeagueRequest): League

    @POST("api/leagues/join")
    suspend fun joinLeague(@Body request: JoinLeagueRequest): ResponseBody

    @GET("api/leagues/{leagueId}/standings")
    suspend fun getLeagueStandings(@Path("leagueId") leagueId: Long): List<StandingEntry>

    @GET("api/leagues/{leagueId}/players")
    suspend fun getLeaguePlayers(@Path("leagueId") leagueId: Long): List<Player>

    @GET("api/leagues/{leagueId}/players/{playerId}/stats")
    suspend fun getPlayerStats(
        @Path("leagueId") leagueId: Long,
        @Path("playerId") playerId: Long
    ): PlayerStats

    @GET("api/leagues/{leagueId}/teams")
    suspend fun getLeagueTeams(@Path("leagueId") leagueId: Long): List<TradeTeam>

    @GET("api/leagues/{leagueId}/teams/{teamId}/roster")
    suspend fun getTeamRoster(
        @Path("leagueId") leagueId: Long,
        @Path("teamId") teamId: Long
    ): List<TradeAsset>

    @POST("api/leagues/{leagueId}/trades")
    suspend fun createTrade(
        @Path("leagueId") leagueId: Long,
        @Body request: CreateTradeRequest
    ): TradeOffer

    @GET("api/leagues/{leagueId}/trades")
    suspend fun getTrades(@Path("leagueId") leagueId: Long): List<TradeOffer>

    @POST("api/leagues/{leagueId}/trades/{tradeId}/accept")
    suspend fun acceptTrade(
        @Path("leagueId") leagueId: Long,
        @Path("tradeId") tradeId: Long
    ): TradeOffer

    @POST("api/leagues/{leagueId}/trades/{tradeId}/withdraw")
    suspend fun withdrawTrade(
        @Path("leagueId") leagueId: Long,
        @Path("tradeId") tradeId: Long
    ): TradeOffer

    @POST("api/leagues/{leagueId}/trades/{tradeId}/decline")
    suspend fun declineTrade(
        @Path("leagueId") leagueId: Long,
        @Path("tradeId") tradeId: Long
    ): TradeOffer

    // --- DRAFT ENDPOINTS ---

    @GET("api/draft/{leagueId}")
    suspend fun getDraftState(@Path("leagueId") leagueId: Long): DraftOverview

    @POST("api/draft/{leagueId}/start")
    suspend fun startDraft(@Path("leagueId") leagueId: Long): ResponseBody

    @POST("api/draft/{leagueId}/{playerId}")
    suspend fun draftPlayer(
        @Path("leagueId") leagueId: Long,
        @Path("playerId") playerId: Long
    ): ResponseBody

    @PUT("api/draft/{leagueId}/{playerId}/role")
    suspend fun setRole(
        @Path("leagueId") leagueId: Long,
        @Path("playerId") playerId: Long,
        @Query("role") role: LineupRole
    ): ResponseBody

    @PUT("api/draft/{leagueId}/lineup/swap")
    suspend fun swapRoles(
        @Path("leagueId") leagueId: Long,
        @Query("playerId") playerId: Long,
        @Query("otherPlayerId") otherPlayerId: Long
    ): ResponseBody

    @POST("api/draft/{leagueId}/{playerId}/power-ups")
    suspend fun applyPowerUp(
        @Path("leagueId") leagueId: Long,
        @Path("playerId") playerId: Long,
        @Body request: ApplyPowerUpRequest
    ): ResponseBody

    @GET("api/draft/{leagueId}/power-ups")
    suspend fun getPowerUpInventory(
        @Path("leagueId") leagueId: Long
    ): List<PowerUpInventory>
}