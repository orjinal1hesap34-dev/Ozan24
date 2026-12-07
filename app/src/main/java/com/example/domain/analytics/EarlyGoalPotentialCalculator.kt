package com.example.domain.analytics

import com.example.data.local.MatchEntity
import com.example.data.local.TeamEntity
import kotlin.math.exp
import kotlin.math.roundToInt

enum class EarlyGoalTempoLevel {
    HIGH,
    MODERATE,
    LOW,
    UNAVAILABLE
}

data class TeamEarlyGoalProfile(
    val teamName: String,
    val hasData: Boolean,
    val played: Int,
    val goalsFor015: Int,
    val goalsForPct015: Double,
    val goalsAgainst015: Int,
    val goalsAgainstPct015: Double,
    val scoredPerMatch015: Double,
    val concededPerMatch015: Double
) {
    val totalActivityPerMatch015: Double
        get() = scoredPerMatch015 + concededPerMatch015
}

data class EarlyGoalPotentialResult(
    val hasData: Boolean,
    val isPartialData: Boolean,
    val tempoLevel: EarlyGoalTempoLevel,
    val showAlertWarning: Boolean,
    val isOpeningWindowActive: Boolean,
    val earlyGoalProbabilityPct: Double,
    val expectedEarlyGoals: Double,
    val tempoScore: Int,
    val headline: String,
    val badgeLabel: String,
    val explanation: String,
    val homeProfile: TeamEarlyGoalProfile,
    val awayProfile: TeamEarlyGoalProfile
)

/**
 * Pure Kotlin calculator predicting opening-15-minute tempo and raising an
 * "Erken Gol Potansiyeli" warning when teams' real API-Football 0-15 min
 * scoring/conceding rates show elevated early-match goal likelihood.
 */
object EarlyGoalPotentialCalculator {

    fun evaluate(
        match: MatchEntity,
        homeTeam: TeamEntity?,
        awayTeam: TeamEntity?
    ): EarlyGoalPotentialResult {
        return evaluate(
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            homeFallbackName = match.homeTeamName,
            awayFallbackName = match.awayTeamName,
            isLive = match.isLive,
            minute = match.minute,
            statusLabel = match.statusLabel
        )
    }

    fun evaluate(
        homeTeam: TeamEntity?,
        awayTeam: TeamEntity?,
        homeFallbackName: String = homeTeam?.name ?: "Ev Sahibi",
        awayFallbackName: String = awayTeam?.name ?: "Deplasman",
        isLive: Boolean = false,
        minute: Int = 0,
        statusLabel: String = "MAÇ ÖNCESİ"
    ): EarlyGoalPotentialResult {
        val homeProfile = buildTeamProfile(homeTeam, homeFallbackName)
        val awayProfile = buildTeamProfile(awayTeam, awayFallbackName)

        val isFinished = statusLabel == "BİTTİ"
        val isOpeningWindowActive = !isFinished && (!isLive || minute <= 15)

        if (!homeProfile.hasData && !awayProfile.hasData) {
            return EarlyGoalPotentialResult(
                hasData = false,
                isPartialData = false,
                tempoLevel = EarlyGoalTempoLevel.UNAVAILABLE,
                showAlertWarning = false,
                isOpeningWindowActive = isOpeningWindowActive,
                earlyGoalProbabilityPct = 0.0,
                expectedEarlyGoals = 0.0,
                tempoScore = 0,
                headline = "Veri Bekleniyor",
                badgeLabel = "",
                explanation = "Takımların 0-15 dk gol bulma ve yeme istatistikleri henüz API-Football'dan yüklenmedi.",
                homeProfile = homeProfile,
                awayProfile = awayProfile
            )
        }

        val isPartial = !(homeProfile.hasData && awayProfile.hasData)

        // Expected goals in 0-15 min window:
        // When both teams have stats, pair Home 0-15 scoring vs Away 0-15 conceding and vice-versa.
        // When only one team has stats, project symmetrical league-average opponent weight from that team's activity.
        val expectedEarlyGoals = if (!isPartial) {
            val lambdaHome015 = (homeProfile.scoredPerMatch015 + awayProfile.concededPerMatch015) / 2.0
            val lambdaAway015 = (awayProfile.scoredPerMatch015 + homeProfile.concededPerMatch015) / 2.0
            (lambdaHome015 + lambdaAway015).coerceAtLeast(0.0)
        } else {
            val active = if (homeProfile.hasData) homeProfile else awayProfile
            active.totalActivityPerMatch015.coerceAtLeast(0.0)
        }

        // Exact Poisson P(>= 1 goal in 0-15') = 1 - e^(-lambda015)
        val rawProbPct = ((1.0 - exp(-expectedEarlyGoals)) * 100.0).coerceIn(0.0, 99.0)
        val earlyGoalProbabilityPct = round1(rawProbPct)

        val shareMetrics = buildList {
            if (homeProfile.hasData) {
                add(homeProfile.goalsForPct015)
                add(homeProfile.goalsAgainstPct015)
            }
            if (awayProfile.hasData) {
                add(awayProfile.goalsForPct015)
                add(awayProfile.goalsAgainstPct015)
            }
        }
        val avgSharePct = if (shareMetrics.isNotEmpty()) shareMetrics.average() else 0.0
        val peakEarlyRate = maxOf(
            homeProfile.totalActivityPerMatch015,
            awayProfile.totalActivityPerMatch015
        )

        val tempoLevel = when {
            earlyGoalProbabilityPct >= 42.0 ||
                (earlyGoalProbabilityPct >= 37.0 && (avgSharePct >= 22.0 || peakEarlyRate >= 0.70)) ->
                EarlyGoalTempoLevel.HIGH
            earlyGoalProbabilityPct >= 28.0 ->
                EarlyGoalTempoLevel.MODERATE
            else ->
                EarlyGoalTempoLevel.LOW
        }

        val tempoScore = ((earlyGoalProbabilityPct * 1.15) + (avgSharePct * 0.45))
            .roundToInt()
            .coerceIn(5, 99)

        val showAlertWarning = tempoLevel == EarlyGoalTempoLevel.HIGH && isOpeningWindowActive

        val headline = when (tempoLevel) {
            EarlyGoalTempoLevel.HIGH -> "Erken Gol Potansiyeli"
            EarlyGoalTempoLevel.MODERATE -> "Orta Başlangıç Temposu"
            EarlyGoalTempoLevel.LOW -> "Sakin İlk 15 Dk Beklentisi"
            EarlyGoalTempoLevel.UNAVAILABLE -> "Veri Bekleniyor"
        }

        val roundedProbInt = earlyGoalProbabilityPct.roundToInt()
        val badgeLabel = if (showAlertWarning) {
            "Erken Gol Potansiyeli • %$roundedProbInt"
        } else {
            ""
        }

        val partialNote = if (isPartial) {
            val loadedName = if (homeProfile.hasData) homeProfile.teamName else awayProfile.teamName
            " (Yalnızca $loadedName verisi mevcut)"
        } else {
            ""
        }

        val explanation = when (tempoLevel) {
            EarlyGoalTempoLevel.HIGH ->
                "İlk 15 dakikada yüksek tempo bekleniyor: 0-15 dk gol olasılığı %$roundedProbInt (xG0-15: ${round2(expectedEarlyGoals)}).$partialNote"
            EarlyGoalTempoLevel.MODERATE ->
                "Maç başında dengeli-tempolu başlangıç öngörülüyor: 0-15 dk gol olasılığı %$roundedProbInt.$partialNote"
            EarlyGoalTempoLevel.LOW ->
                "İki takımın ilk 15 dakikadaki gol yoğunluğu düşük (%$roundedProbInt olasılık).$partialNote"
            EarlyGoalTempoLevel.UNAVAILABLE ->
                "Veri bulunamadı."
        }

        return EarlyGoalPotentialResult(
            hasData = true,
            isPartialData = isPartial,
            tempoLevel = tempoLevel,
            showAlertWarning = showAlertWarning,
            isOpeningWindowActive = isOpeningWindowActive,
            earlyGoalProbabilityPct = earlyGoalProbabilityPct,
            expectedEarlyGoals = round2(expectedEarlyGoals),
            tempoScore = tempoScore,
            headline = headline,
            badgeLabel = badgeLabel,
            explanation = explanation,
            homeProfile = homeProfile,
            awayProfile = awayProfile
        )
    }

    private fun buildTeamProfile(team: TeamEntity?, fallbackName: String): TeamEarlyGoalProfile {
        if (team == null || !team.hasFirst15MinuteStats || team.played <= 0) {
            return TeamEarlyGoalProfile(
                teamName = team?.name?.ifBlank { fallbackName } ?: fallbackName,
                hasData = false,
                played = team?.played ?: 0,
                goalsFor015 = 0,
                goalsForPct015 = 0.0,
                goalsAgainst015 = 0,
                goalsAgainstPct015 = 0.0,
                scoredPerMatch015 = 0.0,
                concededPerMatch015 = 0.0
            )
        }
        val gf = team.first15GoalsForTotal.coerceAtLeast(0)
        val ga = team.first15GoalsAgainstTotal.coerceAtLeast(0)
        val played = team.played.coerceAtLeast(1)
        return TeamEarlyGoalProfile(
            teamName = team.name.ifBlank { fallbackName },
            hasData = true,
            played = played,
            goalsFor015 = gf,
            goalsForPct015 = team.first15GoalsForPct.coerceIn(0.0, 100.0),
            goalsAgainst015 = ga,
            goalsAgainstPct015 = team.first15GoalsAgainstPct.coerceIn(0.0, 100.0),
            scoredPerMatch015 = gf.toDouble() / played.toDouble(),
            concededPerMatch015 = ga.toDouble() / played.toDouble()
        )
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
