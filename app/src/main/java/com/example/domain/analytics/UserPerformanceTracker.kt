package com.example.domain.analytics

import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import kotlin.math.abs
import kotlin.math.roundToInt

data class MarketPerformanceStat(
    val marketLabel: String,
    val totalSettled: Int,
    val wonCount: Int,
    val lostCount: Int,
    val winRatePct: Double,
    val avgOdds: Double
)

data class LeaguePerformanceStat(
    val leagueName: String,
    val totalSettled: Int,
    val wonCount: Int,
    val winRatePct: Double
)

data class PerformanceTrendPoint(
    val index: Int,
    val matchTitle: String,
    val outcomeKey: String,
    val wasWin: Boolean,
    val cumulativeWinRatePct: Double,
    val odds: Double
)

data class UserPerformanceSummary(
    val totalCount: Int = 0,
    val pendingCount: Int = 0,
    val wonCount: Int = 0,
    val lostCount: Int = 0,
    val voidCount: Int = 0,
    val decidedCount: Int = 0,
    val winRatePct: Double = 0.0,
    val lossRatePct: Double = 0.0,
    val settledSharePct: Double = 0.0,
    val expectedModelWinRatePct: Double = 0.0,
    val calibrationDeltaPct: Double = 0.0,
    val avgWinningOdds: Double = 0.0,
    val avgSettledOdds: Double = 0.0,
    val roiPct: Double = 0.0,
    val netUnits: Double = 0.0,
    val evPlusWinRatePct: Double? = null,
    val evPlusDecidedCount: Int = 0,
    val currentStreakLabel: String = "-",
    val marketBreakdown: List<MarketPerformanceStat> = emptyList(),
    val leagueBreakdown: List<LeaguePerformanceStat> = emptyList(),
    val cumulativeTrend: List<PerformanceTrendPoint> = emptyList()
)

object UserPerformanceCalculator {

    fun compute(analyses: List<SavedAnalysisEntity>): UserPerformanceSummary {
        if (analyses.isEmpty()) return UserPerformanceSummary()

        val won = analyses.filter { it.resultStatus == PredictionResultStatus.WON }
        val lost = analyses.filter { it.resultStatus == PredictionResultStatus.LOST }
        val voided = analyses.filter { it.resultStatus == PredictionResultStatus.VOID }
        val pending = analyses.filter { it.resultStatus == PredictionResultStatus.PENDING }

        val decided = analyses
            .filter { it.resultStatus == PredictionResultStatus.WON || it.resultStatus == PredictionResultStatus.LOST }
            .sortedBy { it.settledAtMillis ?: it.savedAtMillis }

        val decidedCount = decided.size
        val winRatePct = if (decidedCount > 0) round1((won.size * 100.0) / decidedCount) else 0.0
        val lossRatePct = if (decidedCount > 0) round1((lost.size * 100.0) / decidedCount) else 0.0
        val settledSharePct = round1(((decidedCount + voided.size) * 100.0) / analyses.size)

        val expectedModelWinRatePct = if (decidedCount > 0) {
            round1(decided.map { it.modelProbabilityPct }.average())
        } else {
            0.0
        }
        val calibrationDeltaPct = if (decidedCount > 0) {
            round1(winRatePct - expectedModelWinRatePct)
        } else {
            0.0
        }

        val avgWinningOdds = if (won.isNotEmpty()) round2(won.map { it.odds }.average()) else 0.0
        val avgSettledOdds = if (decidedCount > 0) round2(decided.map { it.odds }.average()) else 0.0

        val totalReturn = won.sumOf { it.odds }
        val netUnits = round2(totalReturn - decidedCount.toDouble())
        val roiPct = if (decidedCount > 0) {
            round1(((totalReturn - decidedCount.toDouble()) / decidedCount.toDouble()) * 100.0)
        } else {
            0.0
        }

        val evPlusDecided = decided.filter { it.expectedValuePct > 0.0 }
        val evPlusWinRatePct = if (evPlusDecided.isNotEmpty()) {
            val evPlusWins = evPlusDecided.count { it.resultStatus == PredictionResultStatus.WON }
            round1((evPlusWins * 100.0) / evPlusDecided.size)
        } else {
            null
        }

        val streakLabel = computeStreakLabel(decided)

        val marketBreakdown = decided
            .groupBy { normalizeMarketLabel(it.marketCategory, it.marketTitle) }
            .map { (label, items) ->
                val mWon = items.count { it.resultStatus == PredictionResultStatus.WON }
                val mLost = items.count { it.resultStatus == PredictionResultStatus.LOST }
                MarketPerformanceStat(
                    marketLabel = label,
                    totalSettled = items.size,
                    wonCount = mWon,
                    lostCount = mLost,
                    winRatePct = round1((mWon * 100.0) / items.size),
                    avgOdds = round2(items.map { it.odds }.average())
                )
            }
            .sortedWith(compareByDescending<MarketPerformanceStat> { it.totalSettled }.thenByDescending { it.winRatePct })

        val leagueBreakdown = decided
            .groupBy { it.league.ifBlank { "Diğer Ligler" } }
            .map { (leagueName, items) ->
                val lWon = items.count { it.resultStatus == PredictionResultStatus.WON }
                LeaguePerformanceStat(
                    leagueName = leagueName,
                    totalSettled = items.size,
                    wonCount = lWon,
                    winRatePct = round1((lWon * 100.0) / items.size)
                )
            }
            .sortedWith(compareByDescending<LeaguePerformanceStat> { it.totalSettled }.thenByDescending { it.winRatePct })

        var runningWins = 0
        val trend = decided.mapIndexed { index, item ->
            val isWin = item.resultStatus == PredictionResultStatus.WON
            if (isWin) runningWins++
            val cumRate = round1((runningWins * 100.0) / (index + 1))
            PerformanceTrendPoint(
                index = index + 1,
                matchTitle = item.matchTitle,
                outcomeKey = item.outcomeKey,
                wasWin = isWin,
                cumulativeWinRatePct = cumRate,
                odds = item.odds
            )
        }

        return UserPerformanceSummary(
            totalCount = analyses.size,
            pendingCount = pending.size,
            wonCount = won.size,
            lostCount = lost.size,
            voidCount = voided.size,
            decidedCount = decidedCount,
            winRatePct = winRatePct,
            lossRatePct = lossRatePct,
            settledSharePct = settledSharePct,
            expectedModelWinRatePct = expectedModelWinRatePct,
            calibrationDeltaPct = calibrationDeltaPct,
            avgWinningOdds = avgWinningOdds,
            avgSettledOdds = avgSettledOdds,
            roiPct = roiPct,
            netUnits = netUnits,
            evPlusWinRatePct = evPlusWinRatePct,
            evPlusDecidedCount = evPlusDecided.size,
            currentStreakLabel = streakLabel,
            marketBreakdown = marketBreakdown,
            leagueBreakdown = leagueBreakdown,
            cumulativeTrend = trend
        )
    }

    /**
     * Automatically evaluates standard football betting selections from a final/live scoreline.
     * Returns [PredictionResultStatus.WON], [PredictionResultStatus.LOST], or null if unsupported market.
     */
    fun evaluateOutcomeFromScore(
        marketCategory: String,
        marketTitle: String,
        outcomeKey: String,
        homeGoals: Int,
        awayGoals: Int
    ): String? {
        if (homeGoals < 0 || awayGoals < 0) return null
        val totalGoals = homeGoals + awayGoals
        val key = outcomeKey.trim()
        val cat = marketCategory.trim().uppercase()

        val won: Boolean? = when {
            key == "1" || key.equals("MS 1", ignoreCase = true) -> homeGoals > awayGoals
            key == "X" || key.equals("MS X", ignoreCase = true) -> homeGoals == awayGoals
            key == "2" || key.equals("MS 2", ignoreCase = true) -> awayGoals > homeGoals
            key == "1X" -> homeGoals >= awayGoals
            key == "X2" -> awayGoals >= homeGoals
            key == "12" -> homeGoals != awayGoals
            key.equals("KG Var", ignoreCase = true) -> homeGoals > 0 && awayGoals > 0
            key.equals("KG Yok", ignoreCase = true) -> homeGoals == 0 || awayGoals == 0
            key.equals("1.5 Üst", ignoreCase = true) -> totalGoals >= 2
            key.equals("1.5 Alt", ignoreCase = true) -> totalGoals <= 1
            key.equals("2.5 Üst", ignoreCase = true) -> totalGoals >= 3
            key.equals("2.5 Alt", ignoreCase = true) -> totalGoals <= 2
            key.equals("3.5 Üst", ignoreCase = true) -> totalGoals >= 4
            key.equals("3.5 Alt", ignoreCase = true) -> totalGoals <= 3
            key.equals("Tek", ignoreCase = true) -> totalGoals % 2 == 1
            key.equals("Çift", ignoreCase = true) -> totalGoals % 2 == 0
            key == "H1 (-1)" -> (homeGoals - 1) > awayGoals
            key == "HX (-1)" -> (homeGoals - 1) == awayGoals
            key == "H2 (+1)" -> awayGoals + 1 > homeGoals
            cat == "SKOR" || Regex("""^\d+-\d+$""").matches(key) -> {
                val parts = key.split("-")
                if (parts.size == 2) {
                    val h = parts[0].trim().toIntOrNull()
                    val a = parts[1].trim().toIntOrNull()
                    if (h != null && a != null) h == homeGoals && a == awayGoals else null
                } else null
            }
            marketTitle.contains("2.5", ignoreCase = true) && key.contains("Üst", ignoreCase = true) -> totalGoals >= 3
            marketTitle.contains("2.5", ignoreCase = true) && key.contains("Alt", ignoreCase = true) -> totalGoals <= 2
            else -> null
        }
        return when (won) {
            true -> PredictionResultStatus.WON
            false -> PredictionResultStatus.LOST
            null -> null
        }
    }

    fun parseScoreText(scoreText: String): Pair<Int, Int>? {
        val match = Regex("""^\s*(\d{1,2})\s*[-:]\s*(\d{1,2})\s*$""").find(scoreText) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val a = match.groupValues[2].toIntOrNull() ?: return null
        return h to a
    }

    private fun computeStreakLabel(decidedSortedAsc: List<SavedAnalysisEntity>): String {
        if (decidedSortedAsc.isEmpty()) return "-"
        val lastStatus = decidedSortedAsc.last().resultStatus
        var streak = 0
        for (i in decidedSortedAsc.indices.reversed()) {
            if (decidedSortedAsc[i].resultStatus == lastStatus) streak++ else break
        }
        val suffix = if (lastStatus == PredictionResultStatus.WON) "G" else "M"
        return "$streak$suffix"
    }

    private fun normalizeMarketLabel(category: String, marketTitle: String): String {
        return when (category.trim().uppercase()) {
            "MS" -> "Maç Sonucu"
            "ALT_UST" -> "Alt / Üst"
            "KG" -> "Karşılıklı Gol"
            "CIFTE_SANS" -> "Çifte Şans"
            "IY_MS" -> "İY / MS"
            "HANDIKAP" -> "Handikap"
            "KORNER" -> "Korner"
            "KART" -> "Kart"
            "ILK_GOL" -> "İlk Gol"
            "TEK_CIFT" -> "Tek / Çift"
            "SKOR" -> "Kesin Skor"
            else -> marketTitle.ifBlank { "Diğer" }
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
