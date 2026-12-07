package com.example.domain.analytics

import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.TeamEntity
import kotlin.math.max
import kotlin.math.roundToInt

enum class StatsCompareCategory(val label: String) {
    ALL("Tümü"),
    ATTACK_GOALS("Hücum & Gol"),
    TEMPO_DISCIPLINE("Oyun & Tempo")
}

data class SideBySideMetric(
    val id: String,
    val label: String,
    val category: StatsCompareCategory,
    val homeValue: Double,
    val awayValue: Double,
    val maxScale: Double,
    val unitSuffix: String = "",
    val higherIsBetter: Boolean = true
)

data class TeamGoalTrendPoint(
    val matchDate: String,
    val opponentShort: String,
    val goalsScored: Int,
    val goalsConceded: Int,
    val xgFor: Double,
    val isHome: Boolean
)

data class H2HMatchGoalPoint(
    val matchDate: String,
    val label: String,
    val homeTeamGoals: Int,
    val awayTeamGoals: Int,
    val totalGoals: Int,
    val totalXg: Double
)

data class H2HRecordSummary(
    val totalMatches: Int,
    val homeWins: Int,
    val draws: Int,
    val awayWins: Int,
    val homeGoalsTotal: Int,
    val awayGoalsTotal: Int,
    val avgTotalGoals: Double,
    val over25Count: Int,
    val bttsCount: Int
)

data class HeadToHeadComparisonSnapshot(
    val homeTeam: TeamEntity,
    val awayTeam: TeamEntity,
    val sideBySideMetrics: List<SideBySideMetric>,
    val homeGoalTrend: List<TeamGoalTrendPoint>,
    val awayGoalTrend: List<TeamGoalTrendPoint>,
    val h2hGoalTrend: List<H2HMatchGoalPoint>,
    val h2hSummary: H2HRecordSummary
)

object HeadToHeadComparisonProcessor {

    fun buildSnapshot(
        homeTeam: TeamEntity,
        awayTeam: TeamEntity,
        historicalMatches: List<HistoricalMatchEntity>
    ): HeadToHeadComparisonSnapshot {
        val metrics = buildSideBySideMetrics(homeTeam, awayTeam)
        val homeTrend = extractTeamGoalTrend(homeTeam.id, historicalMatches)
        val awayTrend = extractTeamGoalTrend(awayTeam.id, historicalMatches)

        val h2hChrono = historicalMatches
            .filter {
                (it.homeTeamId == homeTeam.id && it.awayTeamId == awayTeam.id) ||
                    (it.homeTeamId == awayTeam.id && it.awayTeamId == homeTeam.id)
            }
            .sortedBy { it.matchDate }

        var homeWins = 0
        var draws = 0
        var awayWins = 0
        var homeGoalsSum = 0
        var awayGoalsSum = 0
        var over25 = 0
        var btts = 0

        val h2hTrend = h2hChrono.map { rec ->
            val selectedHomeIsMatchHome = rec.homeTeamId == homeTeam.id
            val hg = if (selectedHomeIsMatchHome) rec.homeGoals else rec.awayGoals
            val ag = if (selectedHomeIsMatchHome) rec.awayGoals else rec.homeGoals
            val total = rec.homeGoals + rec.awayGoals

            when {
                hg > ag -> homeWins++
                hg < ag -> awayWins++
                else -> draws++
            }
            homeGoalsSum += hg
            awayGoalsSum += ag
            if (total >= 3) over25++
            if (rec.homeGoals > 0 && rec.awayGoals > 0) btts++

            val dateShort = if (rec.matchDate.length >= 7) rec.matchDate.substring(2, 7) else rec.matchDate
            H2HMatchGoalPoint(
                matchDate = rec.matchDate,
                label = dateShort,
                homeTeamGoals = hg,
                awayTeamGoals = ag,
                totalGoals = total,
                totalXg = round2(rec.homeXg + rec.awayXg)
            )
        }

        val totalCount = h2hChrono.size
        val avgGoals = if (totalCount > 0) {
            round2((homeGoalsSum + awayGoalsSum).toDouble() / totalCount.toDouble())
        } else {
            0.0
        }

        val summary = H2HRecordSummary(
            totalMatches = totalCount,
            homeWins = homeWins,
            draws = draws,
            awayWins = awayWins,
            homeGoalsTotal = homeGoalsSum,
            awayGoalsTotal = awayGoalsSum,
            avgTotalGoals = avgGoals,
            over25Count = over25,
            bttsCount = btts
        )

        return HeadToHeadComparisonSnapshot(
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            sideBySideMetrics = metrics,
            homeGoalTrend = homeTrend,
            awayGoalTrend = awayTrend,
            h2hGoalTrend = h2hTrend,
            h2hSummary = summary
        )
    }

    private fun buildSideBySideMetrics(home: TeamEntity, away: TeamEntity): List<SideBySideMetric> {
        val homeGfAvg = if (home.played > 0) round2(home.goalsFor.toDouble() / home.played) else home.homeGoalsForAvg
        val awayGfAvg = if (away.played > 0) round2(away.goalsFor.toDouble() / away.played) else away.awayGoalsForAvg
        val homeGaAvg = if (home.played > 0) round2(home.goalsAgainst.toDouble() / home.played) else home.homeGoalsAgainstAvg
        val awayGaAvg = if (away.played > 0) round2(away.goalsAgainst.toDouble() / away.played) else away.awayGoalsAgainstAvg

        return listOf(
            SideBySideMetric(
                id = "xg_for",
                label = "xG Üretimi (Maç Başı)",
                category = StatsCompareCategory.ATTACK_GOALS,
                homeValue = home.xgForAvg,
                awayValue = away.xgForAvg,
                maxScale = max(3.2, max(home.xgForAvg, away.xgForAvg) * 1.15)
            ),
            SideBySideMetric(
                id = "goals_for",
                label = "Gol Ortalaması",
                category = StatsCompareCategory.ATTACK_GOALS,
                homeValue = homeGfAvg,
                awayValue = awayGfAvg,
                maxScale = max(3.2, max(homeGfAvg, awayGfAvg) * 1.15)
            ),
            SideBySideMetric(
                id = "goals_against",
                label = "Yenilen Gol Ort.",
                category = StatsCompareCategory.ATTACK_GOALS,
                homeValue = homeGaAvg,
                awayValue = awayGaAvg,
                maxScale = max(2.5, max(homeGaAvg, awayGaAvg) * 1.2),
                higherIsBetter = false
            ),
            SideBySideMetric(
                id = "over_25",
                label = "2.5 Üst Oranı",
                category = StatsCompareCategory.ATTACK_GOALS,
                homeValue = home.over25Pct.toDouble(),
                awayValue = away.over25Pct.toDouble(),
                maxScale = 100.0,
                unitSuffix = "%"
            ),
            SideBySideMetric(
                id = "kg_var",
                label = "Karşılıklı Gol (KG)",
                category = StatsCompareCategory.ATTACK_GOALS,
                homeValue = home.kgVarPct.toDouble(),
                awayValue = away.kgVarPct.toDouble(),
                maxScale = 100.0,
                unitSuffix = "%"
            ),
            SideBySideMetric(
                id = "shots_on_target",
                label = "İsabetli Şut",
                category = StatsCompareCategory.TEMPO_DISCIPLINE,
                homeValue = home.shotsOnTargetAvg,
                awayValue = away.shotsOnTargetAvg,
                maxScale = max(8.5, max(home.shotsOnTargetAvg, away.shotsOnTargetAvg) * 1.15)
            ),
            SideBySideMetric(
                id = "possession",
                label = "Topa Sahip Olma",
                category = StatsCompareCategory.TEMPO_DISCIPLINE,
                homeValue = home.possessionAvg,
                awayValue = away.possessionAvg,
                maxScale = 100.0,
                unitSuffix = "%"
            ),
            SideBySideMetric(
                id = "corners",
                label = "Korner Ortalaması",
                category = StatsCompareCategory.TEMPO_DISCIPLINE,
                homeValue = home.cornersAvg,
                awayValue = away.cornersAvg,
                maxScale = max(8.5, max(home.cornersAvg, away.cornersAvg) * 1.15)
            ),
            SideBySideMetric(
                id = "cards",
                label = "Kart Ortalaması",
                category = StatsCompareCategory.TEMPO_DISCIPLINE,
                homeValue = home.cardsAvg,
                awayValue = away.cardsAvg,
                maxScale = max(4.5, max(home.cardsAvg, away.cardsAvg) * 1.2),
                higherIsBetter = false
            )
        )
    }

    private fun extractTeamGoalTrend(
        teamId: String,
        historicalMatches: List<HistoricalMatchEntity>
    ): List<TeamGoalTrendPoint> {
        return historicalMatches
            .filter { it.homeTeamId == teamId || it.awayTeamId == teamId }
            .sortedBy { it.matchDate }
            .takeLast(6)
            .map { rec ->
                val isHome = rec.homeTeamId == teamId
                val scored = if (isHome) rec.homeGoals else rec.awayGoals
                val conceded = if (isHome) rec.awayGoals else rec.homeGoals
                val xg = if (isHome) rec.homeXg else rec.awayXg
                val opp = if (isHome) rec.awayTeamName else rec.homeTeamName
                TeamGoalTrendPoint(
                    matchDate = rec.matchDate,
                    opponentShort = opp.take(3).uppercase(),
                    goalsScored = scored,
                    goalsConceded = conceded,
                    xgFor = xg,
                    isHome = isHome
                )
            }
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
