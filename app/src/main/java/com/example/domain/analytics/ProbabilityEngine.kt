package com.example.domain.analytics

import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.TeamEntity
import com.example.data.mapper.DataMapper
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RiskLevel(val labelTr: String) {
    LOW("Düşük Risk"),
    MEDIUM("Orta Risk"),
    HIGH("Yüksek Risk")
}

data class ProbabilityEngineInput(
    val match: MatchEntity,
    val homeTeam: TeamEntity?,
    val awayTeam: TeamEntity?,
    val h2hMatches: List<HistoricalMatchEntity> = emptyList(),
    val bookmakerOdds: List<BookmakerOddsEntity> = emptyList(),
    val matchStats: MatchStatisticsEntity? = null,
    val recentHomeMatches: List<HistoricalMatchEntity> = emptyList(),
    val recentAwayMatches: List<HistoricalMatchEntity> = emptyList(),
    val injuries: List<MatchInjuryEntity> = emptyList(),
    val lineups: List<MatchLineupEntity> = emptyList(),
    val apiPrediction: ApiPredictionEntity? = null,
    val hasMissingPlayersContext: Boolean = false,
    val hasMotivationContext: Boolean = false,
    val hasRefereeContext: Boolean = false
)

data class OutcomeValueAssessment(
    val marketCategory: String,
    val marketTitle: String,
    val outcomeKey: String,
    val bookmaker: String,
    val bookmakerOdds: Double,
    val impliedProbabilityPct: Double,
    val deViggedProbabilityPct: Double,
    val modelProbabilityPct: Double,
    val fairOdds: Double,
    val expectedValuePct: Double,
    val kellyQuarterPct: Double,
    val verdict: ValueVerdict,
    val riskLevel: RiskLevel,
    val outcomeConfidenceScore: Int
)

data class ProbabilityAssessment(
    val matchId: String,
    val analyticalModel: MatchAnalyticalModel,
    val confidenceScore: Int,
    val confidenceRationale: String,
    val overallRiskLevel: RiskLevel,
    val dataCompletenessPct: Int,
    val marketMarginPct: Double,
    val outcomeAssessments: List<OutcomeValueAssessment>,
    val bestValueAssessment: OutcomeValueAssessment?,
    val safestAssessment: OutcomeValueAssessment?,
    val highOddsAssessment: OutcomeValueAssessment?,
    val valueAssessmentSummary: String,
    val missingDataItems: List<String>
)

/**
 * Multi-dimensional probability and value evaluation engine powered by API-Football data.
 * Combines market odds, team statistical profiles, H2H history, injuries, lineups,
 * match telemetry, and contextual completeness to output a calibrated 1-10 confidence score.
 */
class ProbabilityEngine {

    fun evaluate(input: ProbabilityEngineInput): ProbabilityAssessment {
        val enrichedHome = enrichTeamIfNeeded(
            team = input.homeTeam,
            teamId = input.match.homeTeamId,
            teamName = input.match.homeTeamName,
            league = input.match.league,
            recentMatches = input.recentHomeMatches
        )
        val enrichedAway = enrichTeamIfNeeded(
            team = input.awayTeam,
            teamId = input.match.awayTeamId,
            teamName = input.match.awayTeamName,
            league = input.match.league,
            recentMatches = input.recentAwayMatches
        )
        val model = PoissonAnalyticsEngine.analyzeMatch(
            match = input.match,
            homeTeam = enrichedHome,
            awayTeam = enrichedAway,
            h2hMatches = input.h2hMatches,
            allMatchOdds = input.bookmakerOdds,
            matchStats = input.matchStats,
            apiPrediction = input.apiPrediction,
            injuries = input.injuries
        )

        val primaryBookie = model.primaryBookmaker
        val msImpliedSum = input.bookmakerOdds
            .filter { it.bookmaker == primaryBookie && it.marketCategory == "MS" }
            .takeIf { it.size >= 3 }
            ?.sumOf { 1.0 / it.odds.coerceAtLeast(1.01) }
            ?: (1.0 + model.primaryMarginMsPct / 100.0)

        val completeness = computeDataCompleteness(input)
        val missingItems = collectMissingData(input)
        val confidence = computeOverallConfidence(input, model, completeness)

        val outcomeAssessments = model.outcomeAnalyses.map { oa ->
            val deVigProbPct = if (oa.marketCategory == "MS") {
                round1(((1.0 / oa.bookmakerOdds.coerceAtLeast(1.01)) / msImpliedSum) * 100.0)
            } else {
                round1((oa.impliedProbabilityPct / (1.0 + model.primaryMarginMsPct / 100.0)).coerceIn(1.0, 99.0))
            }

            val risk = when {
                oa.modelProbabilityPct >= 62.0 && oa.bookmakerOdds <= 1.72 -> RiskLevel.LOW
                oa.modelProbabilityPct >= 38.0 && oa.bookmakerOdds <= 2.75 -> RiskLevel.MEDIUM
                else -> RiskLevel.HIGH
            }

            val outcomeConfidence = computeOutcomeConfidence(
                baseMatchConfidence = confidence,
                oa = oa,
                risk = risk
            )

            OutcomeValueAssessment(
                marketCategory = oa.marketCategory,
                marketTitle = oa.marketTitle,
                outcomeKey = oa.outcomeKey,
                bookmaker = oa.bookmaker,
                bookmakerOdds = oa.bookmakerOdds,
                impliedProbabilityPct = oa.impliedProbabilityPct,
                deViggedProbabilityPct = deVigProbPct,
                modelProbabilityPct = oa.modelProbabilityPct,
                fairOdds = oa.fairOdds,
                expectedValuePct = oa.expectedValuePct,
                kellyQuarterPct = oa.kellyQuarterPct,
                verdict = oa.verdict,
                riskLevel = risk,
                outcomeConfidenceScore = outcomeConfidence
            )
        }

        val coreAssessments = outcomeAssessments.filter {
            it.marketCategory in setOf("MS", "ALT_UST", "KG", "CIFTE_SANS", "KORNER", "KART", "HANDIKAP")
        }

        val bestValue = coreAssessments.maxByOrNull { it.expectedValuePct }
        val safest = coreAssessments
            .filter { it.modelProbabilityPct >= 58.0 && it.bookmakerOdds >= 1.15 }
            .maxByOrNull { it.modelProbabilityPct + it.expectedValuePct }
            ?: coreAssessments.maxByOrNull { it.modelProbabilityPct }
        val highOdds = outcomeAssessments
            .filter { it.bookmakerOdds >= 2.65 }
            .maxByOrNull { it.expectedValuePct }

        val overallRisk = computeOverallRisk(confidence, model, input.match.isLive)
        val confidenceRationale = buildConfidenceRationale(confidence, completeness, input, bestValue)
        val valueSummary = buildValueSummary(input, model, bestValue)

        return ProbabilityAssessment(
            matchId = input.match.id,
            analyticalModel = model,
            confidenceScore = confidence,
            confidenceRationale = confidenceRationale,
            overallRiskLevel = overallRisk,
            dataCompletenessPct = completeness,
            marketMarginPct = model.primaryMarginMsPct,
            outcomeAssessments = outcomeAssessments,
            bestValueAssessment = bestValue,
            safestAssessment = safest,
            highOddsAssessment = highOdds,
            valueAssessmentSummary = valueSummary,
            missingDataItems = missingItems
        )
    }

    fun evaluateCustomMatch(
        matchId: String = "custom",
        homeName: String,
        awayName: String,
        league: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double? = null,
        oddKgVar: Double? = null,
        hasMissingPlayersContext: Boolean = false,
        hasMotivationContext: Boolean = false,
        hasRefereeContext: Boolean = false
    ): ProbabilityAssessment {
        val now = System.currentTimeMillis()
        val syntheticMatch = MatchEntity(
            id = matchId,
            matchCode = "OZL",
            league = league.ifBlank { "Özel Analiz" },
            homeTeamId = "custom_home",
            awayTeamId = "custom_away",
            homeTeamName = homeName.ifBlank { "Ev Sahibi" },
            awayTeamName = awayName.ifBlank { "Deplasman" },
            kickoffEpochMillis = now,
            isLive = false,
            minute = 0,
            homeScore = 0,
            awayScore = 0,
            mbs = 1,
            statusLabel = "ÖZEL ANALİZ"
        )
        val oddsList = mutableListOf(
            BookmakerOddsEntity(
                id = 1L, matchId = matchId, bookmaker = "Özel Oran",
                marketCategory = "MS", marketTitle = "Maç Sonucu (1-X-2)", outcomeKey = "1",
                odds = odd1.coerceAtLeast(1.02), previousOdds = odd1, openingOdds = odd1, updatedAtMillis = now
            ),
            BookmakerOddsEntity(
                id = 2L, matchId = matchId, bookmaker = "Özel Oran",
                marketCategory = "MS", marketTitle = "Maç Sonucu (1-X-2)", outcomeKey = "X",
                odds = oddX.coerceAtLeast(1.02), previousOdds = oddX, openingOdds = oddX, updatedAtMillis = now
            ),
            BookmakerOddsEntity(
                id = 3L, matchId = matchId, bookmaker = "Özel Oran",
                marketCategory = "MS", marketTitle = "Maç Sonucu (1-X-2)", outcomeKey = "2",
                odds = odd2.coerceAtLeast(1.02), previousOdds = odd2, openingOdds = odd2, updatedAtMillis = now
            )
        )
        if (oddOver25 != null && oddOver25 >= 1.02) {
            oddsList.add(
                BookmakerOddsEntity(
                    id = 4L, matchId = matchId, bookmaker = "Özel Oran",
                    marketCategory = "ALT_UST", marketTitle = "Toplam Gol 2.5 Alt/Üst", outcomeKey = "2.5 Üst",
                    odds = oddOver25, previousOdds = oddOver25, openingOdds = oddOver25, updatedAtMillis = now
                )
            )
        }
        if (oddKgVar != null && oddKgVar >= 1.02) {
            oddsList.add(
                BookmakerOddsEntity(
                    id = 5L, matchId = matchId, bookmaker = "Özel Oran",
                    marketCategory = "KG", marketTitle = "Karşılıklı Gol (KG)", outcomeKey = "KG Var",
                    odds = oddKgVar, previousOdds = oddKgVar, openingOdds = oddKgVar, updatedAtMillis = now
                )
            )
        }

        return evaluate(
            ProbabilityEngineInput(
                match = syntheticMatch,
                homeTeam = null,
                awayTeam = null,
                h2hMatches = emptyList(),
                bookmakerOdds = oddsList,
                matchStats = null,
                hasMissingPlayersContext = hasMissingPlayersContext,
                hasMotivationContext = hasMotivationContext,
                hasRefereeContext = hasRefereeContext
            )
        )
    }

    private fun computeDataCompleteness(input: ProbabilityEngineInput): Int {
        var pct = 0
        if (input.homeTeam != null && input.homeTeam.played > 0) pct += 15
        if (input.awayTeam != null && input.awayTeam.played > 0) pct += 15
        if (input.h2hMatches.isNotEmpty()) pct += 15
        if (input.recentHomeMatches.isNotEmpty() || input.recentAwayMatches.isNotEmpty()) pct += 5
        if (input.bookmakerOdds.isNotEmpty()) pct += 20
        if (input.matchStats != null || input.apiPrediction != null) pct += 15
        if (input.hasMissingPlayersContext || input.injuries.isNotEmpty() || input.lineups.isNotEmpty()) pct += 5
        if (input.hasMotivationContext || (input.homeTeam?.leagueRank ?: 0) > 0) pct += 5
        if (input.hasRefereeContext || input.match.refereeName.isNotBlank() || input.matchStats != null) pct += 5
        return pct.coerceIn(0, 100)
    }

    private fun collectMissingData(input: ProbabilityEngineInput): List<String> {
        val missing = mutableListOf<String>()
        if (input.homeTeam == null || input.awayTeam == null || input.homeTeam.played == 0 || input.awayTeam.played == 0) {
            missing.add("Takımların sezon puan durumu ve iç/dış saha gol ortalamaları henüz yüklenmedi.")
        }
        if (input.h2hMatches.isEmpty()) {
            missing.add("İki takım arasındaki geçmiş kafa kafaya (H2H) maç verisi bulunmuyor.")
        }
        if (input.bookmakerOdds.isEmpty()) {
            missing.add("API-Football oran verisi bulunamadı; zımni olasılık ve EV% kıyası yapılamıyor.")
        }
        if (!input.hasMissingPlayersContext && input.injuries.isEmpty() && input.lineups.isEmpty()) {
            missing.add("Sakatlık, ceza ve resmi ilk 11 bilgisi henüz API-Football'da yayınlanmadı.")
        }
        if (input.matchStats == null && input.match.refereeName.isBlank() && !input.hasRefereeContext) {
            missing.add("Maç hakemi ve saha içi istatistik verisi henüz mevcut değil.")
        }
        if (!input.hasMotivationContext && (input.homeTeam?.leagueRank ?: 0) <= 0) {
            missing.add("Lig sıralama / motivasyon bağlamı belirtilmedi.")
        }
        return missing
    }

    private fun computeOverallConfidence(
        input: ProbabilityEngineInput,
        model: MatchAnalyticalModel,
        completeness: Int
    ): Int {
        var score = when {
            completeness >= 85 -> 7
            completeness >= 65 -> 6
            completeness >= 45 -> 5
            else -> 4
        }

        if (input.h2hMatches.size >= 4) score += 1

        val topEv = model.outcomeAnalyses.maxOfOrNull { it.expectedValuePct } ?: 0.0
        if (topEv >= 5.0 && input.homeTeam != null && input.awayTeam != null) {
            score += 1
        }

        val max1X2 = maxOf(model.homeWinProbPct, model.drawProbPct, model.awayWinProbPct)
        if (max1X2 < 42.0) {
            score -= 1
        } else if (abs(model.expectedHomeGoals - model.expectedAwayGoals) >= 0.75 && input.homeTeam != null) {
            score += 1
        }

        if (input.match.isLive) {
            score -= 1
        }

        return score.coerceIn(1, 9)
    }

    private fun computeOutcomeConfidence(
        baseMatchConfidence: Int,
        oa: OutcomeAnalysis,
        risk: RiskLevel
    ): Int {
        var outcomeScore = baseMatchConfidence
        when (risk) {
            RiskLevel.LOW -> outcomeScore += 1
            RiskLevel.MEDIUM -> Unit
            RiskLevel.HIGH -> outcomeScore -= 2
        }
        if (oa.expectedValuePct >= 5.0) outcomeScore += 1
        if (oa.expectedValuePct <= -8.0) outcomeScore -= 1
        return outcomeScore.coerceIn(1, 9)
    }

    private fun computeOverallRisk(
        confidence: Int,
        model: MatchAnalyticalModel,
        isLive: Boolean
    ): RiskLevel {
        val spread = abs(model.homeWinProbPct - model.awayWinProbPct)
        return when {
            confidence >= 7 && !isLive && spread >= 15.0 -> RiskLevel.LOW
            confidence <= 4 -> RiskLevel.HIGH
            spread < 10.0 && isLive -> RiskLevel.HIGH
            else -> RiskLevel.MEDIUM
        }
    }

    private fun buildConfidenceRationale(
        confidence: Int,
        completeness: Int,
        input: ProbabilityEngineInput,
        bestValue: OutcomeValueAssessment?
    ): String {
        val hasTeamStats = input.homeTeam != null && input.awayTeam != null && input.homeTeam.played > 0
        val base = "Veri tamlığı %$completeness (${input.h2hMatches.size} H2H kaydı" +
            (if (hasTeamStats) ", takım puan/form verileri" else ", takım sezon istatistiği eksik") +
            (if (input.injuries.isNotEmpty()) ", ${input.injuries.size} sakatlık/ceza kaydı" else "") +
            (if (input.matchStats != null || input.match.refereeName.isNotBlank()) ", hakem/saha verisi" else "") + ")."
        val evPart = if (bestValue != null && bestValue.expectedValuePct > 2.0) {
            " En yüksek değer farkı ${bestValue.outcomeKey} (+%${bestValue.expectedValuePct} EV)."
        } else {
            " Oranlar piyasa dengesine yakın fiyatlanmış."
        }
        val caution = when {
            confidence >= 7 -> " İstatistiksel sinyaller tutarlı olsa da futbol içi anlık olaylar nedeniyle kesinlik iddiası yerine kontrollü birim önerilir."
            confidence >= 5 -> " Orta güven bandı: eksik bağlam verileri (kadro/hakem) olasılık aralığını açık tutuyor."
            else -> " Düşük güven bandı: veri eksiği nedeniyle yüksek riskten kaçınılmalı."
        }
        return "$base$evPart$caution"
    }

    private fun buildValueSummary(
        input: ProbabilityEngineInput,
        model: MatchAnalyticalModel,
        bestValue: OutcomeValueAssessment?
    ): String {
        val primaryBookie = model.primaryBookmaker
        val msOdds = input.bookmakerOdds.filter { it.bookmaker == primaryBookie && it.marketCategory == "MS" }
        val o1 = msOdds.find { it.outcomeKey == "1" }?.odds
        val oX = msOdds.find { it.outcomeKey == "X" }?.odds
        val o2 = msOdds.find { it.outcomeKey == "2" }?.odds

        val msText = if (o1 != null && oX != null && o2 != null) {
            "$primaryBookie 1-X-2 (${format2(o1)} / ${format2(oX)} / ${format2(o2)}) zımni olasılıkları " +
                "%${round1(100.0 / o1)} / %${round1(100.0 / oX)} / %${round1(100.0 / o2)} (marj %${model.primaryMarginMsPct}) " +
                "ile modelin %${model.homeWinProbPct} / %${model.drawProbPct} / %${model.awayWinProbPct} tahminine kıyaslandı. "
        } else {
            "API-Football'da tam 1-X-2 oran seti bulunmadığından modelin adil olasılıkları esas alındı. "
        }

        val edgeText = when {
            bestValue == null -> "Değer kıyası için aktif API-Football oran verisi bekleniyor."
            bestValue.expectedValuePct >= 5.0 ->
                "Belirgin değer (VALUE+): '${bestValue.marketTitle} - ${bestValue.outcomeKey}' (${format2(bestValue.bookmakerOdds)}) " +
                    "piyasanın %${bestValue.impliedProbabilityPct} zımni fiyatına karşı modelde %${bestValue.modelProbabilityPct} (+%${bestValue.expectedValuePct} EV)."
            bestValue.expectedValuePct > 0.0 ->
                "Sınırlı pozitif değer: '${bestValue.outcomeKey}' (+%${bestValue.expectedValuePct} EV); piyasa genel olarak verimli fiyatlanmış."
            else ->
                "Piyasa marjı nedeniyle belirgin pozitif EV+ oluşmamış (en yakın: ${bestValue.outcomeKey}, %${bestValue.expectedValuePct} EV)."
        }

        return "$msText$edgeText"
    }

    private fun enrichTeamIfNeeded(
        team: TeamEntity?,
        teamId: String,
        teamName: String,
        league: String,
        recentMatches: List<HistoricalMatchEntity>
    ): TeamEntity? {
        if (recentMatches.isEmpty()) return team
        val baseTeam = team ?: TeamEntity(
            id = teamId,
            name = teamName,
            shortName = DataMapper.buildShortName(teamName),
            league = league,
            leagueRank = 0,
            played = 0,
            wins = 0,
            draws = 0,
            losses = 0,
            goalsFor = 0,
            goalsAgainst = 0,
            points = 0,
            homeGoalsForAvg = 0.0,
            homeGoalsAgainstAvg = 0.0,
            awayGoalsForAvg = 0.0,
            awayGoalsAgainstAvg = 0.0,
            xgForAvg = 0.0,
            xgAgainstAvg = 0.0,
            possessionAvg = 0.0,
            shotsOnTargetAvg = 0.0,
            cornersAvg = 0.0,
            cardsAvg = 0.0,
            kgVarPct = 0,
            over25Pct = 0,
            formString = ""
        )
        return DataMapper.enrichTeamFromHistoricalMatches(baseTeam, recentMatches)
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun format2(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)
}
