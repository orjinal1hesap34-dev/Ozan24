package com.example.domain.analytics

import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.TeamEntity
import com.example.data.mapper.DataMapper
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ValueVerdict(val label: String) {
    HIGH_VALUE("DEĞERLİ (VALUE+)"),
    STRONG_PICK("GÜÇLÜ OLASILIK"),
    BALANCED("DENGELİ"),
    LOW_VALUE("RİSKLİ / DÜŞÜK DEĞER")
}

data class OutcomeAnalysis(
    val oddId: Long,
    val matchId: String,
    val marketCategory: String,
    val marketTitle: String,
    val outcomeKey: String,
    val bookmaker: String,
    val bookmakerOdds: Double,
    val previousOdds: Double,
    val openingOdds: Double,
    val impliedProbabilityPct: Double,
    val modelProbabilityPct: Double,
    val fairOdds: Double,
    val expectedValuePct: Double,
    val kellyQuarterPct: Double,
    val verdict: ValueVerdict,
    val reasoningTr: String
)

data class ScoreProbability(
    val homeGoals: Int,
    val awayGoals: Int,
    val probabilityPct: Double
) {
    val label: String get() = "$homeGoals-$awayGoals"
}

data class MatchAnalyticalModel(
    val matchId: String,
    val expectedHomeGoals: Double,
    val expectedAwayGoals: Double,
    val expectedTotalCorners: Double,
    val expectedTotalCards: Double,
    val homeWinProbPct: Double,
    val drawProbPct: Double,
    val awayWinProbPct: Double,
    val over25ProbPct: Double,
    val kgVarProbPct: Double,
    val topScores: List<ScoreProbability>,
    val scoreMatrix: List<List<Double>>, // 6x6 (0..5 goals each)
    val outcomeAnalyses: List<OutcomeAnalysis>,
    val primaryBookmaker: String,
    val primaryMarginMsPct: Double,
    val marginByBookmaker: Map<String, Double>
)

object PoissonAnalyticsEngine {

    private const val LEAGUE_AVG_GOALS_PER_TEAM = 1.42

    fun analyzeMatch(
        match: MatchEntity,
        homeTeam: TeamEntity?,
        awayTeam: TeamEntity?,
        h2hMatches: List<HistoricalMatchEntity>,
        allMatchOdds: List<BookmakerOddsEntity>,
        matchStats: MatchStatisticsEntity? = null,
        apiPrediction: ApiPredictionEntity? = null,
        injuries: List<MatchInjuryEntity> = emptyList()
    ): MatchAnalyticalModel {
        val (lambdaHome, lambdaAway) = computeGoalExpectancies(
            match = match,
            home = homeTeam,
            away = awayTeam,
            h2h = h2hMatches,
            matchStats = matchStats,
            injuries = injuries
        )
        val matrix = buildScoreMatrix(lambdaHome, lambdaAway, maxGoals = 5)

        val currentH = if (match.isLive) match.homeScore else 0
        val currentA = if (match.isLive) match.awayScore else 0

        var prob1 = 0.0
        var probX = 0.0
        var prob2 = 0.0
        var probOver15 = 0.0
        var probOver25 = 0.0
        var probOver35 = 0.0
        var probKgVar = 0.0
        var probOdd = 0.0
        var probEven = 0.0
        var probH1Minus1 = 0.0
        var probHxMinus1 = 0.0
        var probH2Plus1 = 0.0

        val exactScoreProbs = mutableMapOf<String, Double>()

        for (dh in 0..5) {
            for (da in 0..5) {
                val p = matrix[dh][da]
                val finalH = currentH + dh
                val finalA = currentA + da
                val total = finalH + finalA

                when {
                    finalH > finalA -> prob1 += p
                    finalH == finalA -> probX += p
                    else -> prob2 += p
                }

                if (total >= 2) probOver15 += p
                if (total >= 3) probOver25 += p
                if (total >= 4) probOver35 += p
                if (finalH >= 1 && finalA >= 1) probKgVar += p
                if (total % 2 == 1) probOdd += p else probEven += p

                val diff = finalH - finalA
                when {
                    diff >= 2 -> probH1Minus1 += p
                    diff == 1 -> probHxMinus1 += p
                }
                if (finalA + 1 > finalH) probH2Plus1 += p

                val scoreKey = "$finalH-$finalA"
                exactScoreProbs[scoreKey] = (exactScoreProbs[scoreKey] ?: 0.0) + p
            }
        }

        val sum1X2 = (prob1 + probX + prob2).coerceAtLeast(0.0001)
        prob1 /= sum1X2
        probX /= sum1X2
        prob2 /= sum1X2

        if (apiPrediction != null) {
            val apiH = DataMapper.parsePercentToDouble(apiPrediction.homeWinPct)
            val apiD = DataMapper.parsePercentToDouble(apiPrediction.drawPct)
            val apiA = DataMapper.parsePercentToDouble(apiPrediction.awayWinPct)
            if (apiH != null && apiD != null && apiA != null && (apiH + apiD + apiA) > 10.0) {
                val apiSum = apiH + apiD + apiA
                val pApi1 = apiH / apiSum
                val pApiX = apiD / apiSum
                val pApi2 = apiA / apiSum
                val standingsMissing = (homeTeam == null || homeTeam.played == 0) &&
                    (awayTeam == null || awayTeam.played == 0)
                val apiWeight = if (standingsMissing) 0.45 else 0.18
                val poissonWeight = 1.0 - apiWeight
                prob1 = prob1 * poissonWeight + pApi1 * apiWeight
                probX = probX * poissonWeight + pApiX * apiWeight
                prob2 = prob2 * poissonWeight + pApi2 * apiWeight
                val blendedSum = (prob1 + probX + prob2).coerceAtLeast(0.0001)
                prob1 /= blendedSum
                probX /= blendedSum
                prob2 /= blendedSum
            }
        }

        val htMatrix = buildScoreMatrix(lambdaHome * 0.44, lambdaAway * 0.44, maxGoals = 4)
        val shMatrix = buildScoreMatrix(lambdaHome * 0.56, lambdaAway * 0.56, maxGoals = 4)
        val htFtProbs = computeHtFtProbs(htMatrix, shMatrix)

        val homeCorners = homeTeam?.cornersAvg?.takeIf { it > 0.0 } ?: 5.2
        val awayCorners = awayTeam?.cornersAvg?.takeIf { it > 0.0 } ?: 4.8
        val homeCards = homeTeam?.cardsAvg?.takeIf { it > 0.0 } ?: 2.1
        val awayCards = awayTeam?.cardsAvg?.takeIf { it > 0.0 } ?: 2.2

        val preCorners = (homeCorners + awayCorners).coerceIn(7.0, 14.5)
        val preCards = (homeCards + awayCards).coerceIn(2.8, 7.5)
        val (expectedCorners, expectedCards) = if (match.isLive && matchStats != null && match.minute >= 10) {
            val remRatio = ((90.0 - match.minute.coerceIn(10, 88)) / 90.0).coerceIn(0.05, 0.90)
            val liveCornersTotal = matchStats.homeCorners + matchStats.awayCorners
            val liveCardsTotal = matchStats.homeYellowCards + matchStats.awayYellowCards +
                matchStats.homeRedCards + matchStats.awayRedCards
            Pair(
                (liveCornersTotal + preCorners * remRatio).coerceIn(liveCornersTotal.toDouble(), 18.0),
                (liveCardsTotal + preCards * remRatio).coerceIn(liveCardsTotal.toDouble(), 12.0)
            )
        } else {
            Pair(preCorners, preCards)
        }
        val probCornersOver95 = 1.0 - cumulativePoisson(9, expectedCorners)
        val probCardsOver45 = 1.0 - cumulativePoisson(4, expectedCards)

        val totalLambda = (lambdaHome + lambdaAway).coerceAtLeast(0.1)
        val probNoGoal = exp(-totalLambda)
        val probFirstHome = if (match.isLive && (currentH > 0 || currentA > 0)) {
            if (currentH > 0 && currentA == 0) 0.99 else 0.01
        } else {
            (1.0 - probNoGoal) * (lambdaHome / totalLambda)
        }
        val probFirstAway = if (match.isLive && (currentH > 0 || currentA > 0)) {
            if (currentA > 0 && currentH == 0) 0.99 else 0.01
        } else {
            (1.0 - probNoGoal) * (lambdaAway / totalLambda)
        }

        val bookmakers = allMatchOdds.map { it.bookmaker }.distinct()
        val fullMsBookmaker = bookmakers.firstOrNull { bk ->
            allMatchOdds.count { it.bookmaker == bk && it.marketCategory == "MS" } >= 3
        }
        val primaryBookmaker = fullMsBookmaker
            ?: allMatchOdds.firstOrNull { it.marketCategory == "MS" }?.bookmaker
            ?: bookmakers.firstOrNull()
            ?: "API-Football"

        val primaryOdds = if (bookmakers.isNotEmpty()) {
            allMatchOdds.filter { it.bookmaker == primaryBookmaker }
        } else {
            emptyList()
        }

        val analyses = primaryOdds.map { odd ->
            val modelProb = resolveModelProbability(
                category = odd.marketCategory,
                outcomeKey = odd.outcomeKey,
                prob1 = prob1,
                probX = probX,
                prob2 = prob2,
                probOver15 = probOver15,
                probOver25 = probOver25,
                probOver35 = probOver35,
                probKgVar = probKgVar,
                probOdd = probOdd,
                probEven = probEven,
                probH1Minus1 = probH1Minus1,
                probHxMinus1 = probHxMinus1,
                probH2Plus1 = probH2Plus1,
                probCornersOver95 = probCornersOver95,
                probCardsOver45 = probCardsOver45,
                probFirstHome = probFirstHome,
                probFirstAway = probFirstAway,
                htFtProbs = htFtProbs,
                exactScoreProbs = exactScoreProbs
            ).coerceIn(0.015, 0.965)

            evaluateOutcome(
                odd = odd,
                modelProb = modelProb,
                homeName = match.homeTeamName,
                awayName = match.awayTeamName,
                lambdaHome = lambdaHome,
                lambdaAway = lambdaAway,
                h2hCount = h2hMatches.size
            )
        }

        val topScores = exactScoreProbs.entries
            .sortedByDescending { it.value }
            .take(8)
            .mapNotNull { entry ->
                val parts = entry.key.split("-")
                val h = parts.getOrNull(0)?.toIntOrNull()
                val a = parts.getOrNull(1)?.toIntOrNull()
                if (h != null && a != null) ScoreProbability(h, a, round2(entry.value * 100.0)) else null
            }

        val marginByBookie = bookmakers.associateWith { bk ->
            computeMsMargin(allMatchOdds, match.id, bk)
        }

        return MatchAnalyticalModel(
            matchId = match.id,
            expectedHomeGoals = round2(lambdaHome),
            expectedAwayGoals = round2(lambdaAway),
            expectedTotalCorners = round2(expectedCorners),
            expectedTotalCards = round2(expectedCards),
            homeWinProbPct = round1(prob1 * 100.0),
            drawProbPct = round1(probX * 100.0),
            awayWinProbPct = round1(prob2 * 100.0),
            over25ProbPct = round1(probOver25 * 100.0),
            kgVarProbPct = round1(probKgVar * 100.0),
            topScores = topScores,
            scoreMatrix = matrix,
            outcomeAnalyses = analyses,
            primaryBookmaker = primaryBookmaker,
            primaryMarginMsPct = marginByBookie[primaryBookmaker] ?: 5.5,
            marginByBookmaker = marginByBookie
        )
    }

    fun evaluateCustomOdds(
        marketCategory: String,
        marketTitle: String,
        outcomeKey: String,
        customOdds: Double,
        modelProbPct: Double,
        homeName: String,
        awayName: String
    ): OutcomeAnalysis {
        val dummyOdd = BookmakerOddsEntity(
            id = -1L,
            matchId = "custom",
            bookmaker = "Özel Oran",
            marketCategory = marketCategory,
            marketTitle = marketTitle,
            outcomeKey = outcomeKey,
            odds = customOdds,
            previousOdds = customOdds,
            openingOdds = customOdds,
            updatedAtMillis = System.currentTimeMillis()
        )
        return evaluateOutcome(
            odd = dummyOdd,
            modelProb = (modelProbPct / 100.0).coerceIn(0.015, 0.965),
            homeName = homeName,
            awayName = awayName,
            lambdaHome = 1.5,
            lambdaAway = 1.2,
            h2hCount = 0
        )
    }

    private fun evaluateOutcome(
        odd: BookmakerOddsEntity,
        modelProb: Double,
        homeName: String,
        awayName: String,
        lambdaHome: Double,
        lambdaAway: Double,
        h2hCount: Int
    ): OutcomeAnalysis {
        val safeOdds = odd.odds.coerceAtLeast(1.01)
        val impliedProb = 1.0 / safeOdds
        val fairOdds = 1.0 / modelProb
        val ev = (modelProb * safeOdds) - 1.0
        val b = safeOdds - 1.0
        val kellyFull = if (b > 0.0) ((b * modelProb) - (1.0 - modelProb)) / b else 0.0
        val kellyQuarterPct = (kellyFull * 0.25 * 100.0).coerceIn(0.0, 10.0)

        val evPct = ev * 100.0
        val modelProbPct = modelProb * 100.0

        val verdict = when {
            evPct >= 5.0 && modelProbPct >= 20.0 -> ValueVerdict.HIGH_VALUE
            modelProbPct >= 58.0 && evPct >= -3.0 -> ValueVerdict.STRONG_PICK
            evPct >= -5.5 -> ValueVerdict.BALANCED
            else -> ValueVerdict.LOW_VALUE
        }

        val reasoning = buildString {
            append("Model olasılığı %${round1(modelProbPct)} (adil oran ${round2(fairOdds)}). ")
            if (evPct >= 0) {
                append("${odd.bookmaker} ${round2(safeOdds)} oranı +%${round1(evPct)} pozitif beklenen değer (EV+) üretiyor. ")
            } else {
                append("${odd.bookmaker} ${round2(safeOdds)} oranı adil değerin %${round1(-evPct)} altında. ")
            }
            append("$homeName xG=${round2(lambdaHome)} vs $awayName xG=${round2(lambdaAway)}")
            if (h2hCount > 0) append(" ($h2hCount H2H verisi dahil).") else append(".")
        }

        return OutcomeAnalysis(
            oddId = odd.id,
            matchId = odd.matchId,
            marketCategory = odd.marketCategory,
            marketTitle = odd.marketTitle,
            outcomeKey = odd.outcomeKey,
            bookmaker = odd.bookmaker,
            bookmakerOdds = round2(safeOdds),
            previousOdds = round2(odd.previousOdds),
            openingOdds = round2(odd.openingOdds),
            impliedProbabilityPct = round1(impliedProb * 100.0),
            modelProbabilityPct = round1(modelProbPct),
            fairOdds = round2(fairOdds),
            expectedValuePct = round1(evPct),
            kellyQuarterPct = round1(kellyQuarterPct),
            verdict = verdict,
            reasoningTr = reasoning
        )
    }

    private fun computeGoalExpectancies(
        match: MatchEntity,
        home: TeamEntity?,
        away: TeamEntity?,
        h2h: List<HistoricalMatchEntity>,
        matchStats: MatchStatisticsEntity? = null,
        injuries: List<MatchInjuryEntity> = emptyList()
    ): Pair<Double, Double> {
        val homeHasStats = home != null && home.played > 0 && (home.homeGoalsForAvg > 0.0 || home.xgForAvg > 0.0)
        val awayHasStats = away != null && away.played > 0 && (away.awayGoalsForAvg > 0.0 || away.xgForAvg > 0.0)

        val baseHomeAttack = if (homeHasStats && home != null) {
            val gf = if (home.homeGoalsForAvg > 0.0) home.homeGoalsForAvg else home.xgForAvg
            val xg = if (home.xgForAvg > 0.0) home.xgForAvg else gf
            (gf * 0.55 + xg * 0.45) / LEAGUE_AVG_GOALS_PER_TEAM
        } else 1.10

        val baseAwayDefense = if (awayHasStats && away != null) {
            val ga = if (away.awayGoalsAgainstAvg > 0.0) away.awayGoalsAgainstAvg else away.xgAgainstAvg.takeIf { it > 0.0 } ?: LEAGUE_AVG_GOALS_PER_TEAM
            val xga = if (away.xgAgainstAvg > 0.0) away.xgAgainstAvg else ga
            (ga * 0.55 + xga * 0.45) / LEAGUE_AVG_GOALS_PER_TEAM
        } else 1.0

        val baseAwayAttack = if (awayHasStats && away != null) {
            val gf = if (away.awayGoalsForAvg > 0.0) away.awayGoalsForAvg else away.xgForAvg
            val xg = if (away.xgForAvg > 0.0) away.xgForAvg else gf
            (gf * 0.55 + xg * 0.45) / LEAGUE_AVG_GOALS_PER_TEAM
        } else 0.94

        val baseHomeDefense = if (homeHasStats && home != null) {
            val ga = if (home.homeGoalsAgainstAvg > 0.0) home.homeGoalsAgainstAvg else home.xgAgainstAvg.takeIf { it > 0.0 } ?: LEAGUE_AVG_GOALS_PER_TEAM
            val xga = if (home.xgAgainstAvg > 0.0) home.xgAgainstAvg else ga
            (ga * 0.55 + xga * 0.45) / LEAGUE_AVG_GOALS_PER_TEAM
        } else 0.96

        val homeFormBoost = formMultiplier(home?.formString)
        val awayFormBoost = formMultiplier(away?.formString)

        var lambdaH = baseHomeAttack * baseAwayDefense * LEAGUE_AVG_GOALS_PER_TEAM * 1.07 * homeFormBoost
        var lambdaA = baseAwayAttack * baseHomeDefense * LEAGUE_AVG_GOALS_PER_TEAM * 0.93 * awayFormBoost

        if (injuries.isNotEmpty()) {
            val homeInjCount = injuries.count {
                it.teamId == match.homeTeamId || it.teamName.equals(match.homeTeamName, ignoreCase = true)
            }
            val awayInjCount = injuries.count {
                it.teamId == match.awayTeamId || it.teamName.equals(match.awayTeamName, ignoreCase = true)
            }
            lambdaH *= (1.0 - (homeInjCount * 0.03).coerceAtMost(0.12))
            lambdaA *= (1.0 - (awayInjCount * 0.03).coerceAtMost(0.12))
        }

        if (h2h.isNotEmpty()) {
            var h2hHomeSum = 0.0
            var h2hAwaySum = 0.0
            h2h.forEach { rec ->
                if (rec.homeTeamId == match.homeTeamId) {
                    val hg = if (rec.homeXg > 0.0) rec.homeGoals * 0.6 + rec.homeXg * 0.4 else rec.homeGoals.toDouble()
                    val ag = if (rec.awayXg > 0.0) rec.awayGoals * 0.6 + rec.awayXg * 0.4 else rec.awayGoals.toDouble()
                    h2hHomeSum += hg
                    h2hAwaySum += ag
                } else {
                    val hg = if (rec.awayXg > 0.0) rec.awayGoals * 0.6 + rec.awayXg * 0.4 else rec.awayGoals.toDouble()
                    val ag = if (rec.homeXg > 0.0) rec.homeGoals * 0.6 + rec.homeXg * 0.4 else rec.homeGoals.toDouble()
                    h2hHomeSum += hg
                    h2hAwaySum += ag
                }
            }
            val h2hH = h2hHomeSum / h2h.size
            val h2hA = h2hAwaySum / h2h.size
            lambdaH = lambdaH * 0.85 + h2hH * 0.15
            lambdaA = lambdaA * 0.85 + h2hA * 0.15
        }

        if (match.isLive) {
            val elapsed = match.minute.coerceIn(1, 88)
            val remainingRatio = ((90.0 - elapsed) / 90.0).coerceIn(0.08, 0.98)
            if (matchStats != null && elapsed >= 15 && (matchStats.homeXg > 0.0 || matchStats.awayXg > 0.0)) {
                val liveRateH = (matchStats.homeXg / elapsed) * 90.0
                val liveRateA = (matchStats.awayXg / elapsed) * 90.0
                lambdaH = (lambdaH * 0.65 + liveRateH * 0.35) * remainingRatio
                lambdaA = (lambdaA * 0.65 + liveRateA * 0.35) * remainingRatio
            } else {
                lambdaH *= remainingRatio
                lambdaA *= remainingRatio
            }
        }

        return Pair(lambdaH.coerceIn(0.18, 3.6), lambdaA.coerceIn(0.15, 3.2))
    }

    private fun formMultiplier(form: String?): Double {
        if (form.isNullOrBlank()) return 1.0
        val tokens = if (form.contains("-")) form.split("-") else form.map { it.toString() }
        if (tokens.isEmpty()) return 1.0
        var pts = 0.0
        tokens.forEach {
            pts += when (it.trim().uppercase()) {
                "G", "W" -> 3.0
                "B", "D" -> 1.0
                else -> 0.0
            }
        }
        val maxPts = tokens.size * 3.0
        val ratio = pts / maxPts
        return 0.92 + ratio * 0.16
    }

    private fun buildScoreMatrix(lambdaH: Double, lambdaA: Double, maxGoals: Int): List<List<Double>> {
        val pH = (0..maxGoals).map { poisson(it, lambdaH) }
        val pA = (0..maxGoals).map { poisson(it, lambdaA) }
        return (0..maxGoals).map { i ->
            (0..maxGoals).map { j ->
                pH[i] * pA[j]
            }
        }
    }

    private fun computeHtFtProbs(
        ht: List<List<Double>>,
        sh: List<List<Double>>
    ): Map<String, Double> {
        val map = mutableMapOf<String, Double>()
        for (htH in ht.indices) {
            for (htA in ht[htH].indices) {
                val pHt = ht[htH][htA]
                val htCode = when {
                    htH > htA -> "1"
                    htH == htA -> "X"
                    else -> "2"
                }
                for (shH in sh.indices) {
                    for (shA in sh[shH].indices) {
                        val pSh = sh[shH][shA]
                        val ftH = htH + shH
                        val ftA = htA + shA
                        val ftCode = when {
                            ftH > ftA -> "1"
                            ftH == ftA -> "X"
                            else -> "2"
                        }
                        val key = "$htCode/$ftCode"
                        map[key] = (map[key] ?: 0.0) + (pHt * pSh)
                    }
                }
            }
        }
        return map
    }

    private fun resolveModelProbability(
        category: String,
        outcomeKey: String,
        prob1: Double,
        probX: Double,
        prob2: Double,
        probOver15: Double,
        probOver25: Double,
        probOver35: Double,
        probKgVar: Double,
        probOdd: Double,
        probEven: Double,
        probH1Minus1: Double,
        probHxMinus1: Double,
        probH2Plus1: Double,
        probCornersOver95: Double,
        probCardsOver45: Double,
        probFirstHome: Double,
        probFirstAway: Double,
        htFtProbs: Map<String, Double>,
        exactScoreProbs: Map<String, Double>
    ): Double {
        return when (category) {
            "MS" -> when (outcomeKey) {
                "1" -> prob1
                "X" -> probX
                "2" -> prob2
                else -> 0.33
            }
            "ALT_UST" -> when (outcomeKey) {
                "1.5 Üst" -> probOver15
                "1.5 Alt" -> 1.0 - probOver15
                "2.5 Üst" -> probOver25
                "2.5 Alt" -> 1.0 - probOver25
                "3.5 Üst" -> probOver35
                "3.5 Alt" -> 1.0 - probOver35
                else -> 0.50
            }
            "KG" -> if (outcomeKey == "KG Var") probKgVar else 1.0 - probKgVar
            "CIFTE_SANS" -> when (outcomeKey) {
                "1X" -> prob1 + probX
                "12" -> prob1 + prob2
                "X2" -> probX + prob2
                else -> 0.66
            }
            "IY_MS" -> htFtProbs[outcomeKey] ?: 0.08
            "HANDIKAP" -> when {
                outcomeKey.contains("H1") -> probH1Minus1
                outcomeKey.contains("HX") -> probHxMinus1
                else -> probH2Plus1
            }
            "KORNER" -> if (outcomeKey.contains("Üst")) probCornersOver95 else 1.0 - probCornersOver95
            "KART" -> if (outcomeKey.contains("Üst")) probCardsOver45 else 1.0 - probCardsOver45
            "ILK_GOL" -> if (outcomeKey.contains("Ev")) probFirstHome else probFirstAway
            "TEK_CIFT" -> if (outcomeKey == "Tek") probOdd else probEven
            "SKOR" -> exactScoreProbs[outcomeKey] ?: 0.04
            else -> 0.33
        }
    }

    private fun computeMsMargin(
        allOdds: List<BookmakerOddsEntity>,
        matchId: String,
        bookmaker: String
    ): Double {
        val ms = allOdds.filter {
            it.matchId == matchId && it.bookmaker == bookmaker && it.marketCategory == "MS"
        }
        if (ms.size < 3) return 5.5
        val sumInv = ms.sumOf { 1.0 / it.odds.coerceAtLeast(1.01) }
        return round1(((sumInv - 1.0) * 100.0).coerceAtLeast(0.0))
    }

    private fun poisson(k: Int, lambda: Double): Double {
        var fact = 1.0
        for (i in 2..k) fact *= i
        return (lambda.pow(k) * exp(-lambda)) / fact
    }

    private fun cumulativePoisson(maxK: Int, lambda: Double): Double {
        var sum = 0.0
        for (k in 0..maxK) sum += poisson(k, lambda)
        return min(0.999, max(0.001, sum))
    }

    fun estimateOutcomeProbability(
        model: MatchAnalyticalModel,
        match: MatchEntity,
        category: String,
        outcomeKey: String
    ): Double {
        val prob1 = (model.homeWinProbPct / 100.0).coerceIn(0.015, 0.965)
        val probX = (model.drawProbPct / 100.0).coerceIn(0.015, 0.965)
        val prob2 = (model.awayWinProbPct / 100.0).coerceIn(0.015, 0.965)
        val probKgVar = (model.kgVarProbPct / 100.0).coerceIn(0.015, 0.965)
        val probOver25 = (model.over25ProbPct / 100.0).coerceIn(0.015, 0.965)

        val currentH = if (match.isLive) match.homeScore else 0
        val currentA = if (match.isLive) match.awayScore else 0

        var probOver15 = 0.0
        var probOver35 = 0.0
        var probOdd = 0.0
        var probEven = 0.0
        var probH1Minus1 = 0.0
        var probHxMinus1 = 0.0
        var probH2Plus1 = 0.0
        val exactScoreProbs = mutableMapOf<String, Double>()

        model.scoreMatrix.forEachIndexed { dh, row ->
            row.forEachIndexed { da, p ->
                val finalH = currentH + dh
                val finalA = currentA + da
                val total = finalH + finalA
                if (total >= 2) probOver15 += p
                if (total >= 4) probOver35 += p
                if (total % 2 == 1) probOdd += p else probEven += p
                val diff = finalH - finalA
                when {
                    diff >= 2 -> probH1Minus1 += p
                    diff == 1 -> probHxMinus1 += p
                }
                if (finalA + 1 > finalH) probH2Plus1 += p
                val key = "$finalH-$finalA"
                exactScoreProbs[key] = (exactScoreProbs[key] ?: 0.0) + p
            }
        }

        val probCornersOver95 = 1.0 - cumulativePoisson(9, model.expectedTotalCorners.coerceAtLeast(1.0))
        val probCardsOver45 = 1.0 - cumulativePoisson(4, model.expectedTotalCards.coerceAtLeast(1.0))
        val totalLambda = (model.expectedHomeGoals + model.expectedAwayGoals).coerceAtLeast(0.1)
        val probNoGoal = exp(-totalLambda)
        val probFirstHome = if (match.isLive && (currentH > 0 || currentA > 0)) {
            if (currentH > 0 && currentA == 0) 0.99 else 0.01
        } else {
            (1.0 - probNoGoal) * (model.expectedHomeGoals / totalLambda)
        }
        val probFirstAway = if (match.isLive && (currentH > 0 || currentA > 0)) {
            if (currentA > 0 && currentH == 0) 0.99 else 0.01
        } else {
            (1.0 - probNoGoal) * (model.expectedAwayGoals / totalLambda)
        }

        return resolveModelProbability(
            category = category,
            outcomeKey = outcomeKey,
            prob1 = prob1,
            probX = probX,
            prob2 = prob2,
            probOver15 = probOver15,
            probOver25 = probOver25,
            probOver35 = probOver35,
            probKgVar = probKgVar,
            probOdd = probOdd,
            probEven = probEven,
            probH1Minus1 = probH1Minus1,
            probHxMinus1 = probHxMinus1,
            probH2Plus1 = probH2Plus1,
            probCornersOver95 = probCornersOver95,
            probCardsOver45 = probCardsOver45,
            probFirstHome = probFirstHome,
            probFirstAway = probFirstAway,
            htFtProbs = emptyMap(),
            exactScoreProbs = exactScoreProbs
        ).coerceIn(0.015, 0.965)
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
