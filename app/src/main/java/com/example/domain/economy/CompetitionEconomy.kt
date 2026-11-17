package com.example.domain.economy

import com.example.domain.model.EconomyConfig
import com.example.domain.model.RankDivision
import kotlin.math.pow
import kotlin.math.roundToInt

data class MatchPayoutCalculation(
    val entryFeePerPlayer: Int,
    val totalPool: Int,
    val platformCommission: Int,
    val winnerReward: Int
)

/**
 * Integer-safe competition economy & Elo math.
 * CRITICAL RULE: Platform commission (25%) is calculated ONCE on the total entry pool
 * of a complete match (never per round in 10-round Brain Duel).
 */
object CompetitionEconomy {

    fun calculateMatchPayout(
        entryFeePerPlayer: Int,
        config: EconomyConfig = EconomyConfig()
    ): MatchPayoutCalculation {
        require(entryFeePerPlayer >= 0) { "Entry fee must be non-negative" }
        val safeCommissionPct = config.commissionPercent.coerceIn(0, 100)
        val totalPool = entryFeePerPlayer * 2
        val commission = (totalPool * safeCommissionPct) / 100
        val winnerReward = totalPool - commission
        return MatchPayoutCalculation(
            entryFeePerPlayer = entryFeePerPlayer,
            totalPool = totalPool,
            platformCommission = commission,
            winnerReward = winnerReward
        )
    }

    fun calculateEloDelta(
        playerRating: Int,
        opponentRating: Int,
        score: Double, // 1.0 win, 0.5 draw, 0.0 loss
        kFactor: Int = 32
    ): Int {
        val expected = 1.0 / (1.0 + 10.0.pow((opponentRating - playerRating) / 400.0))
        return (kFactor * (score - expected)).roundToInt()
    }

    fun resolveDivision(
        eloRating: Int,
        thresholds: Map<RankDivision, Int> = RankDivision.entries.associateWith { it.defaultMinElo }
    ): RankDivision {
        val ordered = RankDivision.entries.sortedByDescending { thresholds[it] ?: it.defaultMinElo }
        return ordered.firstOrNull { eloRating >= (thresholds[it] ?: it.defaultMinElo) } ?: RankDivision.BRONZE
    }
}
