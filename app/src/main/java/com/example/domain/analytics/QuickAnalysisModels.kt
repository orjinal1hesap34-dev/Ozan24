package com.example.domain.analytics

import com.example.data.local.MatchEntity
import kotlin.math.roundToInt

data class QuickFormStat(
    val teamName: String,
    val formString: String,
    val leagueRank: Int?,
    val points: Int?,
    val xgForAvg: Double?,
    val xgAgainstAvg: Double?,
    val goalsForAvg: Double?,
    val goalsAgainstAvg: Double?,
    val summaryLine: String
)

data class QuickH2HStat(
    val totalMatches: Int,
    val homeWins: Int,
    val draws: Int,
    val awayWins: Int,
    val avgTotalGoals: Double,
    val over25RatePct: Int,
    val kgVarRatePct: Int,
    val latestScoreLine: String?,
    val headline: String,
    val detailLine: String
)

data class QuickInjuryStat(
    val hasUserContext: Boolean,
    val hasMatchTelemetry: Boolean,
    val statusLabel: String,
    val headline: String,
    val detailLine: String,
    val userNote: String = ""
)

data class QuickMatchAnalysisSnapshot(
    val match: MatchEntity,
    val assessment: ProbabilityAssessment,
    val homeForm: QuickFormStat,
    val awayForm: QuickFormStat,
    val h2h: QuickH2HStat,
    val injury: QuickInjuryStat
)

sealed interface QuickAnalysisUiState {
    data object Idle : QuickAnalysisUiState
    data class Loading(val matchId: String, val matchTitle: String) : QuickAnalysisUiState
    data class Success(val snapshot: QuickMatchAnalysisSnapshot) : QuickAnalysisUiState
    data class Error(val matchId: String, val message: String) : QuickAnalysisUiState
}

object QuickAnalysisBuilder {

    fun build(
        input: ProbabilityEngineInput,
        missingPlayersNote: String = "",
        engine: ProbabilityEngine = ProbabilityEngine()
    ): QuickMatchAnalysisSnapshot {
        val trimmedNote = missingPlayersNote.trim()
        val enrichedInput = input.copy(
            hasMissingPlayersContext = input.hasMissingPlayersContext ||
                trimmedNote.isNotEmpty() ||
                input.injuries.isNotEmpty() ||
                input.lineups.isNotEmpty()
        )
        val assessment = engine.evaluate(enrichedInput)
        val model = assessment.analyticalModel
        val match = input.match

        val homeForm = buildTeamFormStat(
            teamName = match.homeTeamName,
            team = input.homeTeam,
            isHome = true,
            fallbackExpectedGoals = model.expectedHomeGoals,
            recentCount = input.recentHomeMatches.size
        )
        val awayForm = buildTeamFormStat(
            teamName = match.awayTeamName,
            team = input.awayTeam,
            isHome = false,
            fallbackExpectedGoals = model.expectedAwayGoals,
            recentCount = input.recentAwayMatches.size
        )

        val h2h = buildH2HStat(input)
        val injury = buildInjuryStat(input, assessment, trimmedNote)

        return QuickMatchAnalysisSnapshot(
            match = match,
            assessment = assessment,
            homeForm = homeForm,
            awayForm = awayForm,
            h2h = h2h,
            injury = injury
        )
    }

    private fun buildTeamFormStat(
        teamName: String,
        team: com.example.data.local.TeamEntity?,
        isHome: Boolean,
        fallbackExpectedGoals: Double,
        recentCount: Int
    ): QuickFormStat {
        if (team == null || team.played == 0) {
            val recentNote = if (recentCount > 0) " • Son $recentCount maç kaydı mevcut" else ""
            return QuickFormStat(
                teamName = teamName,
                formString = team?.formString?.ifBlank { "-" } ?: "-",
                leagueRank = team?.leagueRank?.takeIf { it > 0 },
                points = team?.points?.takeIf { it > 0 },
                xgForAvg = null,
                xgAgainstAvg = null,
                goalsForAvg = null,
                goalsAgainstAvg = null,
                summaryLine = "Puan durumu henüz API'den çekilmedi • Model xG: ${format2(fallbackExpectedGoals)}$recentNote"
            )
        }
        val venueGoalsFor = if (isHome) team.homeGoalsForAvg else team.awayGoalsForAvg
        val venueGoalsAgainst = if (isHome) team.homeGoalsAgainstAvg else team.awayGoalsAgainstAvg
        val venueLabel = if (isHome) "İç Saha" else "Deplasman"
        val recentSuffix = if (recentCount > 0) " • Son $recentCount maç DB'de" else ""
        return QuickFormStat(
            teamName = team.name,
            formString = team.formString.ifBlank { "-" },
            leagueRank = team.leagueRank,
            points = team.points,
            xgForAvg = team.xgForAvg,
            xgAgainstAvg = team.xgAgainstAvg,
            goalsForAvg = venueGoalsFor,
            goalsAgainstAvg = venueGoalsAgainst,
            summaryLine = "${team.leagueRank}. sıra (${team.points}p) • $venueLabel ${format2(venueGoalsFor)}-${format2(venueGoalsAgainst)} gol • Ort. ${format2(team.xgForAvg)}$recentSuffix"
        )
    }

    private fun buildH2HStat(input: ProbabilityEngineInput): QuickH2HStat {
        val h2h = input.h2hMatches
        val match = input.match
        if (h2h.isEmpty()) {
            val recentTotal = input.recentHomeMatches.size + input.recentAwayMatches.size
            return QuickH2HStat(
                totalMatches = 0,
                homeWins = 0,
                draws = 0,
                awayWins = 0,
                avgTotalGoals = 0.0,
                over25RatePct = 0,
                kgVarRatePct = 0,
                latestScoreLine = null,
                headline = "Doğrudan H2H kaydı yok",
                detailLine = if (recentTotal > 0) {
                    "Son $recentTotal genel fikstür verisi ve Poisson xG modeli üzerinden hesaplandı."
                } else {
                    "API-Football'da iki ekip arası geçmiş maç kaydı bulunamadı."
                }
            )
        }

        var homeWins = 0
        var draws = 0
        var awayWins = 0
        var totalGoals = 0
        var over25Count = 0
        var kgVarCount = 0

        h2h.forEach { record ->
            totalGoals += record.homeGoals + record.awayGoals
            if (record.homeGoals + record.awayGoals >= 3) over25Count++
            if (record.homeGoals > 0 && record.awayGoals > 0) kgVarCount++

            when {
                record.homeGoals == record.awayGoals -> draws++
                record.homeTeamId == match.homeTeamId && record.homeGoals > record.awayGoals -> homeWins++
                record.awayTeamId == match.homeTeamId && record.awayGoals > record.homeGoals -> homeWins++
                else -> awayWins++
            }
        }

        val count = h2h.size
        val avgGoals = (totalGoals.toDouble() / count * 100.0).roundToInt() / 100.0
        val over25Pct = ((over25Count * 100.0) / count).roundToInt()
        val kgVarPct = ((kgVarCount * 100.0) / count).roundToInt()
        val latest = h2h.firstOrNull()?.let {
            "${it.homeTeamName} ${it.homeGoals}-${it.awayGoals} ${it.awayTeamName} (${it.matchDate})"
        }

        return QuickH2HStat(
            totalMatches = count,
            homeWins = homeWins,
            draws = draws,
            awayWins = awayWins,
            avgTotalGoals = avgGoals,
            over25RatePct = over25Pct,
            kgVarRatePct = kgVarPct,
            latestScoreLine = latest,
            headline = "Son $count H2H: ${match.homeTeamName} $homeWins G • $draws B • ${match.awayTeamName} $awayWins G",
            detailLine = "Maç başı ${format2(avgGoals)} gol • %$over25Pct 2.5 Üst • %$kgVarPct KG Var"
        )
    }

    private fun buildInjuryStat(
        input: ProbabilityEngineInput,
        assessment: ProbabilityAssessment,
        trimmedNote: String
    ): QuickInjuryStat {
        val stats = input.matchStats
        val injuries = input.injuries
        val lineups = input.lineups
        val hasTelemetry = stats != null || input.match.refereeName.isNotBlank() || lineups.isNotEmpty()

        val refName = stats?.refereeName?.ifBlank { input.match.refereeName } ?: input.match.refereeName
        val venue = stats?.stadiumName?.ifBlank { input.match.venueName } ?: input.match.venueName
        val lineupPart = if (lineups.isNotEmpty()) {
            val forms = lineups.mapNotNull { it.formation.takeIf { f -> f.isNotBlank() } }.joinToString(" vs ")
            if (forms.isNotBlank()) "İlk 11 dizilişi: $forms" else "İlk 11 kadroları açıklandı"
        } else null

        val telemetryInfo = buildList {
            if (stats != null && (stats.homeRedCards + stats.awayRedCards) > 0) {
                add("Canlı ${stats.homeRedCards + stats.awayRedCards} kırmızı, ${stats.homeYellowCards + stats.awayYellowCards} sarı kart")
            } else if (input.match.isLive && stats != null && (stats.homeYellowCards + stats.awayYellowCards) > 0) {
                add("Canlı ${stats.homeYellowCards + stats.awayYellowCards} sarı kart")
            }
            if (lineupPart != null) add(lineupPart)
            if (refName.isNotBlank()) add("Hakem: $refName")
            if (venue.isNotBlank()) add(venue)
        }.joinToString(" • ").ifBlank { null }

        return when {
            trimmedNote.isNotEmpty() -> {
                QuickInjuryStat(
                    hasUserContext = true,
                    hasMatchTelemetry = hasTelemetry,
                    statusLabel = "Kadro Notu Aktif",
                    headline = trimmedNote,
                    detailLine = telemetryInfo
                        ?: "Eksik/ceza bağlamı ProbabilityEngine veri tamlığına (%${assessment.dataCompletenessPct}) dahil edildi.",
                    userNote = trimmedNote
                )
            }

            injuries.isNotEmpty() -> {
                val summaryNames = injuries.take(3).joinToString(", ") {
                    if (it.reason.isNotBlank()) "${it.playerName} (${it.reason})" else it.playerName
                }
                val moreSuffix = if (injuries.size > 3) " +${injuries.size - 3} oyuncu" else ""
                QuickInjuryStat(
                    hasUserContext = true,
                    hasMatchTelemetry = hasTelemetry,
                    statusLabel = "${injuries.size} Sakat/Cezalı",
                    headline = "$summaryNames$moreSuffix",
                    detailLine = telemetryInfo ?: "API-Football sakatlık/ceza listesinden çekildi.",
                    userNote = ""
                )
            }

            else -> {
                val missingLine = assessment.missingDataItems.firstOrNull {
                    it.contains("Sakatlık", ignoreCase = true) || it.contains("ilk 11", ignoreCase = true)
                } ?: "API-Football'da sakatlık veya eksik oyuncu kaydı bulunamadı."
                QuickInjuryStat(
                    hasUserContext = false,
                    hasMatchTelemetry = hasTelemetry,
                    statusLabel = when {
                        stats != null && (stats.homeRedCards + stats.awayRedCards) > 0 -> "Kırmızı Kart Etkisi"
                        lineups.isNotEmpty() -> "İlk 11 Açıklandı"
                        else -> "Sakatlık Kaydı Yok"
                    },
                    headline = missingLine,
                    detailLine = telemetryInfo
                        ?: "Varsa kritik eksik/ceza bilgisini aşağıdan ekleyip güven skorunu yeniden hesaplayabilirsiniz.",
                    userNote = ""
                )
            }
        }
    }

    private fun format2(value: Double): String = String.format(java.util.Locale.US, "%.2f", value)
}
