package com.example.nbafantasy.ui.common

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.PlayerStats
import com.example.nbafantasy.ui.player.rosterLine
import com.example.nbafantasy.ui.player.shortDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Small text helpers shown across screens. */
class DisplayFormattingTest {

    @Test
    fun pickClockRoundsUpSoZeroMeansTimeIsReallyUp() {
        assertEquals("0:00", formatClock(0))
        assertEquals("0:01", formatClock(1))
        assertEquals("1:00", formatClock(59_001))
        assertEquals("1:00", formatClock(60_000))
        assertEquals("1:01", formatClock(61_000))
        assertEquals("5:00", formatClock(300_000))
    }

    @Test
    fun initialsUseFirstAndLastNameSkippingSuffixes() {
        assertEquals("LJ", initials("LeBron James"))
        assertEquals("TH", initials("Tim Hardaway Jr."))
        assertEquals("GP", initials("Gary Payton II"))
        assertEquals("SG", initials("Shai Gilgeous-Alexander Sr"))
        assertEquals("N", initials("Nene"))
        assertEquals("KO", initials("  Kelly   Oubre Jr. "))
        assertEquals("", initials(""))
    }

    @Test
    fun headshotsComeFromTheNbaCdnBySize() {
        assertEquals("https://cdn.nba.com/headshots/nba/latest/260x190/2544.png", headshotUrl(2544))
        assertEquals("https://cdn.nba.com/headshots/nba/latest/1040x760/2544.png", headshotUrl(2544, large = true))
    }

    @Test
    fun roleLinesShowTheScoringMultiplier() {
        assertEquals("Starter • 2×", LineupRole.STARTER.roleLine)
        assertEquals("Bench • 1×", LineupRole.BENCH.roleLine)
        assertEquals("Reserve • no points", LineupRole.RESERVE.roleLine)
    }

    @Test
    fun shortDatesForThePlayerScreen() {
        assertEquals("Dec 13", shortDate("2026-12-13"))
        assertEquals("Jan 5", shortDate("2027-01-05"))
        assertEquals("Unreadable dates are shown as they are", "soon", shortDate("soon"))
    }

    @Test
    fun playerScreenSubtitleDescribesTheirSituation() {
        val undrafted = PlayerStats(playerId = 1, fullName = "Free Agent")
        assertEquals("Undrafted in this league", rosterLine(undrafted))

        val mine = undrafted.copy(fantasyTeamName = "My Team", myPlayer = true, role = LineupRole.STARTER)
        assertEquals("Your team • Starter", rosterLine(mine))

        val theirs = undrafted.copy(fantasyTeamName = "Rivals", role = LineupRole.RESERVE)
        assertEquals("Rivals • Reserve", rosterLine(theirs))
    }
}
