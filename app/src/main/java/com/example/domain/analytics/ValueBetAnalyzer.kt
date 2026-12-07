package com.example.domain.analytics

import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.MatchEntity
import kotlin.math.roundToInt

/**
 * Value Bet calculation engine comparing bookmaker implied probabilities (1 / odds)
 * against statistical probabilities produced by PoissonAnalyticsEngine.
 */
data class ValueBetOpportunity(
    val oddId: Long,
    val matchId: String,
    val bookmaker: String,
    val marketCategory: String,
    val marketTitle: String,
    val outcomeKey: String,
    val bookmakerOdds: Double,
    val fairOdds: Double,
    val impliedProbabilityPct: Double,
    val statisticalProbabilityPct: Double,
    val edgePct: Double,
    val expectedValuePct: Double,
    val kellyQuarterPct: Double,
    val tagLabel: String = "Değerli"
)

data class MatchValueBetReport(
    val matchId: String,
    val valueBets: List<ValueBetOpportunity> = emptyList(),
    val bestValueBet: ValueBetOpportunity? = null,
    val valueBetByOddKey: Map<Pair<String, String>, ValueBetOpportunity> = emptyMap()
) {
    val hasValueBet: Boolean get() = valueBets.isNotEmpty()
}

object ValueBetAnalyzer {

    const val DEFAULT_MIN_EV_PCT = 3.0
    const val DEFAULT_MIN_PROB_PCT = 15.0
    private val CORE_VALUE_MARKETS = setOf(
        "MS",
        "ALT_UST",
        "KG",
        "CIFTE_SANS",
        "HANDIKAP",
        "KORNER",
        "KART"
    )

    fun analyzeMatchValueBets(
        match: MatchEntity,
        analyticalModel: MatchAnalyticalModel,
        allMatchOdds: List<BookmakerOddsEntity>,
        minEvPct: Double = DEFAULT_MIN_EV_PCT,
        minStatisticalProbPct: Double = DEFAULT_MIN_PROB_PCT
    ): MatchValueBetReport {
        if (allMatchOdds.isEmpty()) {
            return MatchValueBetReport(matchId = match.id)
        }

        val opportunities = allMatchOdds
            .asSequence()
            .filter { it.marketCategory in CORE_VALUE_MARKETS && it.odds >= 1.05 }
            .mapNotNull { odd ->
                val modelProb = PoissonAnalyticsEngine.estimateOutcomeProbability(
                    model = analyticalModel,
                    match = match,
                    category = odd.marketCategory,
                    outcomeKey = odd.outcomeKey
                )
                evaluateOdd(
                    odd = odd,
                    statisticalProb = modelProb,
                    minEvPct = minEvPct,
                    minStatisticalProbPct = minStatisticalProbPct
                )
            }
            .sortedByDescending { it.expectedValuePct }
            .toList()

        val byKey = LinkedHashMap<Pair<String, String>, ValueBetOpportunity>()
        opportunities.forEach { opp ->
            val key = opp.bookmaker to opp.outcomeKey
            val existing = byKey[key]
            if (existing == null || opp.expectedValuePct > existing.expectedValuePct) {
                byKey[key] = opp
            }
        }

        return MatchValueBetReport(
            matchId = match.id,
            valueBets = opportunities,
            bestValueBet = opportunities.firstOrNull(),
            valueBetByOddKey = byKey
        )
    }

    fun evaluateOdd(
        odd: BookmakerOddsEntity,
        statisticalProb: Double,
        minEvPct: Double = DEFAULT_MIN_EV_PCT,
        minStatisticalProbPct: Double = DEFAULT_MIN_PROB_PCT
    ): ValueBetOpportunity? {
        val safeOdds = odd.odds
        if (safeOdds < 1.05) return null
        val p = statisticalProb.coerceIn(0.015, 0.965)
        val statisticalProbPct = p * 100.0
        if (statisticalProbPct < minStatisticalProbPct) return null

        val impliedProb = 1.0 / safeOdds
        val impliedProbPct = impliedProb * 100.0
        val expectedValuePct = ((p * safeOdds) - 1.0) * 100.0
        if (expectedValuePct < minEvPct) return null

        val fairOdds = 1.0 / p
        val b = safeOdds - 1.0
        val kellyFull = if (b > 0.0) ((b * p) - (1.0 - p)) / b else 0.0
        val kellyQuarterPct = (kellyFull * 0.25 * 100.0).coerceIn(0.0, 10.0)

        return ValueBetOpportunity(
            oddId = odd.id,
            matchId = odd.matchId,
            bookmaker = odd.bookmaker,
            marketCategory = odd.marketCategory,
            marketTitle = odd.marketTitle,
            outcomeKey = odd.outcomeKey,
            bookmakerOdds = round2(safeOdds),
            fairOdds = round2(fairOdds),
            impliedProbabilityPct = round1(impliedProbPct),
            statisticalProbabilityPct = round1(statisticalProbPct),
            edgePct = round1(statisticalProbPct - impliedProbPct),
            expectedValuePct = round1(expectedValuePct),
            kellyQuarterPct = round1(kellyQuarterPct),
            tagLabel = "Değerli"
        )
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
