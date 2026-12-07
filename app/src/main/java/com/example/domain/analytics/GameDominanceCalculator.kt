package com.example.domain.analytics

import com.example.data.local.MatchStatisticsEntity
import kotlin.math.roundToInt

enum class DominantSide {
    HOME,
    BALANCED,
    AWAY,
    UNAVAILABLE
}

data class DominanceMetricBreakdown(
    val key: String,
    val label: String,
    val homeValue: Int,
    val awayValue: Int,
    val homeDisplay: String,
    val awayDisplay: String,
    val homeShare: Float,
    val awayShare: Float,
    val weightPct: Int,
    val hasMetricData: Boolean
)

data class GameDominanceResult(
    val hasData: Boolean,
    val homeDominancePct: Int,
    val awayDominancePct: Int,
    val homeFraction: Float,
    val dominantSide: DominantSide,
    val verdictLabel: String,
    val subtitleLabel: String,
    val possession: DominanceMetricBreakdown,
    val totalShots: DominanceMetricBreakdown,
    val shotsOnTarget: DominanceMetricBreakdown,
    val activeMetricCount: Int
)

/**
 * Pure Kotlin calculator deriving live "Oyun Üstünlüğü" (game dominance)
 * from real API-Football match statistics:
 * - Topa Sahip Olma (35% weight)
 * - Toplam Şut (25% weight)
 * - İsabetli Şut (40% weight)
 *
 * Weights are dynamically normalized across whichever metrics are non-zero in the API payload.
 * Never fabricates statistics when API-Football returns null or all-zero values.
 */
object GameDominanceCalculator {

    const val WEIGHT_POSSESSION = 35
    const val WEIGHT_TOTAL_SHOTS = 25
    const val WEIGHT_SHOTS_ON_TARGET = 40

    fun calculate(stats: MatchStatisticsEntity?): GameDominanceResult {
        val homePoss = stats?.homePossessionPct?.coerceAtLeast(0) ?: 0
        val awayPoss = stats?.awayPossessionPct?.coerceAtLeast(0) ?: 0
        val homeShots = stats?.homeShots?.coerceAtLeast(0) ?: 0
        val awayShots = stats?.awayShots?.coerceAtLeast(0) ?: 0
        val homeOnTarget = stats?.homeShotsOnTarget?.coerceAtLeast(0) ?: 0
        val awayOnTarget = stats?.awayShotsOnTarget?.coerceAtLeast(0) ?: 0

        val possessionBreakdown = buildMetric(
            key = "possession",
            label = "Topa Sahip Olma",
            homeValue = homePoss,
            awayValue = awayPoss,
            isPercentage = true,
            weightPct = WEIGHT_POSSESSION
        )
        val shotsBreakdown = buildMetric(
            key = "shots",
            label = "Toplam Şut",
            homeValue = homeShots,
            awayValue = awayShots,
            isPercentage = false,
            weightPct = WEIGHT_TOTAL_SHOTS
        )
        val shotsOnTargetBreakdown = buildMetric(
            key = "shots_on_target",
            label = "İsabetli Şut",
            homeValue = homeOnTarget,
            awayValue = awayOnTarget,
            isPercentage = false,
            weightPct = WEIGHT_SHOTS_ON_TARGET
        )

        val activeMetrics = listOf(possessionBreakdown, shotsBreakdown, shotsOnTargetBreakdown)
            .filter { it.hasMetricData }

        if (activeMetrics.isEmpty()) {
            return GameDominanceResult(
                hasData = false,
                homeDominancePct = 0,
                awayDominancePct = 0,
                homeFraction = 0.5f,
                dominantSide = DominantSide.UNAVAILABLE,
                verdictLabel = "Veri Bekleniyor",
                subtitleLabel = "Topa sahip olma, şut ve isabetli şut verisi henüz API-Football'dan gelmedi.",
                possession = possessionBreakdown,
                totalShots = shotsBreakdown,
                shotsOnTarget = shotsOnTargetBreakdown,
                activeMetricCount = 0
            )
        }

        val totalActiveWeight = activeMetrics.sumOf { it.weightPct }.toDouble()
        val weightedHomeFraction = activeMetrics.sumOf { metric ->
            metric.homeShare.toDouble() * metric.weightPct.toDouble()
        } / totalActiveWeight

        val clampedFraction = weightedHomeFraction.toFloat().coerceIn(0f, 1f)
        val homePct = (clampedFraction * 100f).roundToInt().coerceIn(0, 100)
        val awayPct = 100 - homePct

        val dominantSide = when {
            homePct >= 56 -> DominantSide.HOME
            awayPct >= 56 -> DominantSide.AWAY
            else -> DominantSide.BALANCED
        }

        val verdictLabel = when (dominantSide) {
            DominantSide.HOME -> "Ev Sahibi Baskın"
            DominantSide.AWAY -> "Deplasman Baskın"
            DominantSide.BALANCED -> "Dengeli Oyun"
            DominantSide.UNAVAILABLE -> "Veri Bekleniyor"
        }

        val subtitleLabel = if (activeMetrics.size == 3) {
            "API-Football: Topa sahip olma (%35), toplam şut (%25), isabetli şut (%40)"
        } else {
            "Mevcut metrikler: ${activeMetrics.joinToString(", ") { it.label }}"
        }

        return GameDominanceResult(
            hasData = true,
            homeDominancePct = homePct,
            awayDominancePct = awayPct,
            homeFraction = clampedFraction,
            dominantSide = dominantSide,
            verdictLabel = verdictLabel,
            subtitleLabel = subtitleLabel,
            possession = possessionBreakdown,
            totalShots = shotsBreakdown,
            shotsOnTarget = shotsOnTargetBreakdown,
            activeMetricCount = activeMetrics.size
        )
    }

    private fun buildMetric(
        key: String,
        label: String,
        homeValue: Int,
        awayValue: Int,
        isPercentage: Boolean,
        weightPct: Int
    ): DominanceMetricBreakdown {
        val total = homeValue + awayValue
        val hasMetricData = total > 0
        val homeShare = if (hasMetricData) (homeValue.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
        val awayShare = if (hasMetricData) (1f - homeShare).coerceIn(0f, 1f) else 0.5f

        val homeDisplay = when {
            !hasMetricData -> "-"
            isPercentage -> "%$homeValue"
            else -> homeValue.toString()
        }
        val awayDisplay = when {
            !hasMetricData -> "-"
            isPercentage -> "%$awayValue"
            else -> awayValue.toString()
        }

        return DominanceMetricBreakdown(
            key = key,
            label = label,
            homeValue = homeValue,
            awayValue = awayValue,
            homeDisplay = homeDisplay,
            awayDisplay = awayDisplay,
            homeShare = homeShare,
            awayShare = awayShare,
            weightPct = weightPct,
            hasMetricData = hasMetricData
        )
    }
}
