package com.example

import com.example.domain.economy.CompetitionEconomy
import com.example.domain.model.EconomyConfig
import com.example.domain.model.RankDivision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompetitionEconomyTest {

    @Test
    fun `match payout calculates 25 percent commission ONCE on total pool`() {
        val payout = CompetitionEconomy.calculateMatchPayout(entryFeePerPlayer = 100, config = EconomyConfig())
        assertEquals(200, payout.totalPool)
        assertEquals(50, payout.platformCommission)
        assertEquals(150, payout.winnerReward)
    }

    @Test
    fun `division resolver maps elo ratings accurately`() {
        assertEquals(RankDivision.BRONZE, CompetitionEconomy.resolveDivision(900))
        assertEquals(RankDivision.SILVER, CompetitionEconomy.resolveDivision(1150))
        assertEquals(RankDivision.GOLD, CompetitionEconomy.resolveDivision(1460))
        assertEquals(RankDivision.GRANDMASTER, CompetitionEconomy.resolveDivision(2350))
    }

    @Test
    fun `elo delta increases on win and decreases on loss`() {
        val winDelta = CompetitionEconomy.calculateEloDelta(1400, 1400, 1.0)
        val lossDelta = CompetitionEconomy.calculateEloDelta(1400, 1400, 0.0)
        assertTrue(winDelta > 0)
        assertTrue(lossDelta < 0)
    }
}
