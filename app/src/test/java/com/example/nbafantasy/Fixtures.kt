package com.example.nbafantasy

import com.example.nbafantasy.data.models.DraftOverview
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.League
import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeAssetType
import com.example.nbafantasy.data.models.TradeOffer
import com.example.nbafantasy.data.models.TradeStatus
import com.example.nbafantasy.data.models.TradeTeam

/** Compact builders for UI state tests; only the fields a test cares about need naming. */
object Fixtures {

    fun player(
        id: Long,
        name: String = "Player $id",
        role: LineupRole? = null,
        active: Boolean = true,
        drafted: Boolean = false,
        mine: Boolean = false
    ) = Player(
        id = id,
        fullName = name,
        isActive = active,
        drafted = drafted,
        myRosterPlayer = mine,
        role = role
    )

    /** [count] rostered players with ids starting at [firstId]. */
    fun roster(count: Int, firstId: Long = 1, role: LineupRole = LineupRole.BENCH) =
        (0 until count).map { player(firstId + it, role = role, drafted = true, mine = true) }

    fun rosterAssets(count: Int, firstId: Long = 100) =
        (0 until count).map { playerAsset(firstId + it) }

    fun playerAsset(id: Long?, name: String? = "Player $id") = TradeAsset(
        side = TradeAssetSide.REQUESTED,
        type = TradeAssetType.PLAYER,
        playerId = id,
        playerName = name
    )

    fun team(id: Long, name: String = "Team $id", score: Double = 100.0) =
        TradeTeam(id = id, name = name, ownerName = "owner$id", score = score)

    fun trade(id: Long, from: Long, to: Long, status: TradeStatus = TradeStatus.PENDING) = TradeOffer(
        id = id,
        offeringTeamId = from,
        offeringTeamName = "Team $from",
        offeringOwnerName = "owner$from",
        receivingTeamId = to,
        receivingTeamName = "Team $to",
        receivingOwnerName = "owner$to",
        status = status,
        createdAt = "2026-12-10T12:00:00Z"
    )

    fun league(
        id: Long,
        joined: Boolean = true,
        status: DraftStatus? = DraftStatus.PRE_DRAFT,
        currentTeams: Int = 2,
        maxTeams: Int = 10,
        myTurn: Boolean = false
    ) = League(
        id = id,
        name = "League $id",
        maxTeams = maxTeams,
        currentTeams = currentTeams,
        joined = joined,
        myTeamId = if (joined) id * 10 else null,
        myTeamName = if (joined) "My Team" else null,
        draftStatus = status,
        myTurnToPick = myTurn
    )

    fun draft(status: DraftStatus, myTurn: Boolean = false) = DraftOverview(
        leagueId = 1,
        status = status,
        creator = false,
        canStart = false,
        teamCount = 2,
        rounds = 14,
        totalPicks = 28,
        currentPickNumber = if (status == DraftStatus.DRAFTING) 1 else null,
        currentRound = if (status == DraftStatus.DRAFTING) 1 else null,
        onTheClockTeamId = null,
        onTheClockTeamName = null,
        myTeamId = 10,
        myTurn = myTurn
    )
}
