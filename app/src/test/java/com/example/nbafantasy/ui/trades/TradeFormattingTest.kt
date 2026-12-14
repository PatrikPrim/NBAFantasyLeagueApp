package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeAssetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TradeFormattingTest {

    private val expiresAt = "2026-12-20T12:00:00.123456Z"
    private fun now(iso: String) = parseUtcMillis(iso)!!

    @Test
    fun parsesBackendInstantsWithOrWithoutFractions() {
        assertEquals(parseUtcMillis("2026-12-20T12:00:00Z"), parseUtcMillis(expiresAt))
        assertEquals(1_797_768_000_000L, parseUtcMillis("2026-12-20T12:00:00Z"))
        assertNull(parseUtcMillis("next week"))
    }

    @Test
    fun expiryCountsDownInDaysThenHoursThenMinutes() {
        assertEquals("Expires in 7 days", expiryLabel(expiresAt, now("2026-12-13T12:00:00Z")))
        assertEquals("Expires in 1 day", expiryLabel(expiresAt, now("2026-12-19T11:00:00Z")))
        assertEquals("Expires in 5 h", expiryLabel(expiresAt, now("2026-12-20T06:30:00Z")))
        assertEquals("Expires in 12 min", expiryLabel(expiresAt, now("2026-12-20T11:48:00Z")))
    }

    @Test
    fun underAMinuteOrPastTheDeadlineIsExpiringNow() {
        assertEquals("Expiring now", expiryLabel(expiresAt, now("2026-12-20T11:59:30Z")))
        assertEquals("Expiring now", expiryLabel(expiresAt, now("2026-12-21T00:00:00Z")))
    }

    @Test
    fun unreadableExpiryFallsBackToTheRule() {
        assertEquals("Expires within 7 days", expiryLabel("garbage"))
    }

    @Test
    fun assetLabels() {
        fun asset(type: TradeAssetType, quantity: Double = 1.0, name: String? = null, powerUp: PowerUpType? = null) =
            TradeAsset(TradeAssetSide.OFFERED, type, playerName = name, powerUpType = powerUp, quantity = quantity)

        assertEquals("LeBron James", asset(TradeAssetType.PLAYER, name = "LeBron James").label())
        assertEquals("Player", asset(TradeAssetType.PLAYER).label())
        assertEquals("2× MVP", asset(TradeAssetType.POWER_UP, 2.0, powerUp = PowerUpType.MVP).label())
        assertEquals("25 pts", asset(TradeAssetType.POINTS, 25.0).label())
    }

    @Test
    fun scoresShowOneDecimal() {
        assertEquals("12.3", formatScore(12.345))
        assertEquals("0.0", formatScore(0.0))
        assertEquals("1234.5", formatScore(1234.5))
    }
}
