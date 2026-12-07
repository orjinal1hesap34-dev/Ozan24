package com.example.domain.analytics

import com.example.data.local.StandingEntryEntity
import com.example.data.local.TeamEntity
import com.example.ui.viewmodel.MatchSearchFilter
import kotlin.math.roundToInt

enum class StandingsScope(val label: String) {
    OVERALL("Genel"),
    HOME("İç Saha"),
    AWAY("Deplasman")
}

enum class StandingsSortColumn(val shortLabel: String, val fullLabel: String) {
    RANK("#", "Sıra"),
    POINTS("P", "Puan"),
    GOAL_DIFF("AV", "Averaj"),
    GOALS_FOR("AG", "Atılan Gol"),
    PLAYED("O", "Oynanan"),
    WINS("G", "Galibiyet")
}

enum class StandingZoneType(val label: String) {
    CHAMPIONS_PROMOTION("Şampiyonlar Ligi / Üst Lig"),
    EUROPA_PLAYOFF("Avrupa Kupası / Play-off"),
    RELEGATION_PLAYOFF("Play-out Hattı"),
    RELEGATION("Küme Düşme Hattı"),
    NONE("Orta Sıra")
}

enum class FormTrendDirection(val label: String) {
    RISING("Yükseliş"),
    FALLING("Düşüş"),
    STEADY("Stabil"),
    NONE("Veri Yok")
}

data class FormTrendResult(
    val direction: FormTrendDirection = FormTrendDirection.NONE,
    val matchCount: Int = 0,
    val last5Points: Int = 0,
    val maxPossiblePoints: Int = 0,
    val momentumDelta: Double = 0.0,
    val summaryText: String = ""
)

data class InteractiveStandingRow(
    val teamId: String,
    val teamName: String,
    val teamLogoUrl: String,
    val leagueId: Int,
    val leagueName: String,
    val season: Int,
    val groupName: String,
    val officialRank: Int,
    val displayRank: Int,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalsDiff: Int,
    val points: Int,
    val winRatePct: Double,
    val goalsPerMatch: Double,
    val concededPerMatch: Double,
    val form: String,
    val statusMove: String,
    val description: String,
    val zoneType: StandingZoneType,
    val homePoints: Int,
    val homePlayed: Int,
    val homeWins: Int,
    val homeDraws: Int,
    val homeLosses: Int,
    val homeGoalsFor: Int,
    val homeGoalsAgainst: Int,
    val awayPoints: Int,
    val awayPlayed: Int,
    val awayWins: Int,
    val awayDraws: Int,
    val awayLosses: Int,
    val awayGoalsFor: Int,
    val awayGoalsAgainst: Int,
    val hasHomeAwaySplit: Boolean,
    val formTrend: FormTrendResult = FormTrendResult()
)

data class LeagueStandingsKpi(
    val teamCount: Int = 0,
    val totalGoals: Int = 0,
    val totalMatchesPlayed: Int = 0,
    val avgGoalsPerMatch: Double = 0.0,
    val leaderName: String = "",
    val leaderPoints: Int = 0,
    val topScorerName: String = "",
    val topScorerGoals: Int = 0,
    val bestDefenseName: String = "",
    val bestDefenseGoalsAgainst: Int = 0
)

data class StandingsTableResult(
    val groups: List<String> = emptyList(),
    val activeGroup: String = "",
    val rows: List<InteractiveStandingRow> = emptyList(),
    val kpi: LeagueStandingsKpi = LeagueStandingsKpi(),
    val zoneDescriptions: List<Pair<StandingZoneType, String>> = emptyList(),
    val supportsHomeAwaySplit: Boolean = false
)

object StandingsTableProcessor {

    fun buildTable(
        entries: List<StandingEntryEntity>,
        fallbackTeams: List<TeamEntity>,
        scope: StandingsScope,
        selectedGroup: String?,
        sortColumn: StandingsSortColumn,
        sortAscending: Boolean,
        searchQuery: String
    ): StandingsTableResult {
        val rawRows: List<InteractiveStandingRow>
        val supportsSplit: Boolean

        if (entries.isNotEmpty()) {
            supportsSplit = entries.any { it.homePlayed > 0 || it.awayPlayed > 0 }
            rawRows = entries.map { entry -> projectStandingEntry(entry, scope, supportsSplit) }
        } else {
            val usableTeams = fallbackTeams.filter { it.played > 0 || it.leagueRank > 0 }
            supportsSplit = false
            rawRows = usableTeams.mapIndexed { idx, team -> projectFallbackTeam(team, idx + 1) }
        }

        if (rawRows.isEmpty()) {
            return StandingsTableResult()
        }

        val groups = rawRows.map { it.groupName }.distinct()
        val activeGroup = if (!selectedGroup.isNullOrBlank() && selectedGroup in groups) {
            selectedGroup
        } else {
            groups.first()
        }

        val groupRows = rawRows.filter { it.groupName == activeGroup }
        val rankedInScope = assignScopeDisplayRank(groupRows, scope)

        val kpi = computeKpi(rankedInScope)
        val zoneLegend = rankedInScope
            .filter { it.description.isNotBlank() && it.zoneType != StandingZoneType.NONE }
            .distinctBy { it.zoneType to it.description }
            .map { it.zoneType to translateZoneDescription(it.description) }

        val queryTrimmed = searchQuery.trim()
        val filteredRows = if (queryTrimmed.isBlank()) {
            rankedInScope
        } else {
            val tokens = MatchSearchFilter.normalizeForSearch(queryTrimmed)
                .split(" ")
                .filter { it.isNotBlank() }
            rankedInScope.filter { row ->
                val target = MatchSearchFilter.normalizeForSearch(row.teamName)
                tokens.all { token -> target.contains(token) }
            }
        }

        val sortedRows = sortRows(
            rows = filteredRows,
            sortColumn = sortColumn,
            sortAscending = sortAscending
        )

        return StandingsTableResult(
            groups = groups,
            activeGroup = activeGroup,
            rows = sortedRows,
            kpi = kpi,
            zoneDescriptions = zoneLegend,
            supportsHomeAwaySplit = supportsSplit
        )
    }

    fun classifyZone(description: String): StandingZoneType {
        val lower = description.trim().lowercase()
        if (lower.isBlank()) return StandingZoneType.NONE
        return when {
            lower.contains("relegation playoff") ||
                lower.contains("relegation play-off") ||
                lower.contains("play-out") -> StandingZoneType.RELEGATION_PLAYOFF
            lower.contains("relegation") || lower.contains("demotion") -> StandingZoneType.RELEGATION
            lower.contains("champions league") ||
                (lower.contains("promotion") && !lower.contains("playoff") && !lower.contains("play-off")) ->
                StandingZoneType.CHAMPIONS_PROMOTION
            lower.contains("europa") ||
                lower.contains("conference") ||
                lower.contains("qualification") ||
                lower.contains("playoff") ||
                lower.contains("play-off") ||
                lower.contains("next round") ||
                lower.contains("knockout") -> StandingZoneType.EUROPA_PLAYOFF
            else -> StandingZoneType.NONE
        }
    }

    fun translateZoneDescription(description: String): String {
        val cleaned = description.trim().removeSuffix(":").trim()
        return cleaned
            .replace("Promotion - Champions League (Group Stage)", "Şampiyonlar Ligi")
            .replace("Promotion - Champions League (League phase)", "Şampiyonlar Ligi")
            .replace("Promotion - Champions League (Qualification)", "Şampiyonlar Ligi Eleme")
            .replace("Promotion - Europa League (Group Stage)", "UEFA Avrupa Ligi")
            .replace("Promotion - Europa League (League phase)", "UEFA Avrupa Ligi")
            .replace("Promotion - Europa League (Qualification)", "Avrupa Ligi Eleme")
            .replace("Promotion - Europa Conference League (Qualification)", "Konferans Ligi Eleme")
            .replace("Promotion - Conference League (Qualification)", "Konferans Ligi Eleme")
            .replace("Promotion - ", "Yükselme / Eleme: ")
            .replace("Relegation Playoff", "Küme Düşme Play-out")
            .replace("Relegation", "Küme Düşme Hattı")
    }

    /**
     * Calculates a team's 5-match Form Trend ('Form Trendi') from API-Football standings form
     * (chronological oldest-to-newest, supporting both W/D/L and normalized G/B/M tokens).
     * Compares recent momentum (last 2 matches) against earlier baseline matches, while also
     * recognizing sustained 5-match winning streaks (>= 13/15 pts) and winless slumps (<= 2/15 pts).
     */
    fun calculateFormTrend(formString: String): FormTrendResult {
        val cleaned = formString.trim()
        if (cleaned.isBlank()) return FormTrendResult()

        val rawTokens = if (cleaned.contains("-")) {
            cleaned.split("-").map { it.trim().uppercase() }
        } else {
            cleaned.map { it.uppercaseChar().toString() }
        }
        val pointsList = rawTokens.mapNotNull { token ->
            when (token) {
                "W", "G" -> 3
                "D", "B" -> 1
                "L", "M" -> 0
                else -> null
            }
        }.takeLast(5)

        if (pointsList.isEmpty()) return FormTrendResult()

        val count = pointsList.size
        val totalPts = pointsList.sum()
        val maxPts = count * 3

        if (count < 2) {
            return FormTrendResult(
                direction = FormTrendDirection.NONE,
                matchCount = count,
                last5Points = totalPts,
                maxPossiblePoints = maxPts,
                momentumDelta = 0.0,
                summaryText = "Son $count Maç: $totalPts/$maxPts P"
            )
        }

        val recentCount = if (count >= 4) 2 else 1
        val earlyMatches = pointsList.dropLast(recentCount)
        val recentMatches = pointsList.takeLast(recentCount)
        val earlyAvg = earlyMatches.average()
        val recentAvg = recentMatches.average()
        val delta = ((recentAvg - earlyAvg) * 100.0).roundToInt() / 100.0

        val direction = when {
            delta >= 0.50 -> FormTrendDirection.RISING
            delta <= -0.50 -> FormTrendDirection.FALLING
            count == 5 && totalPts >= 13 && pointsList.last() == 3 -> FormTrendDirection.RISING
            count == 5 && totalPts <= 2 && pointsList.last() == 0 -> FormTrendDirection.FALLING
            else -> FormTrendDirection.STEADY
        }

        return FormTrendResult(
            direction = direction,
            matchCount = count,
            last5Points = totalPts,
            maxPossiblePoints = maxPts,
            momentumDelta = delta,
            summaryText = "Son $count: $totalPts/$maxPts P • ${direction.label}"
        )
    }

    private fun projectStandingEntry(
        entry: StandingEntryEntity,
        scope: StandingsScope,
        hasSplit: Boolean
    ): InteractiveStandingRow {
        val played: Int
        val wins: Int
        val draws: Int
        val losses: Int
        val gf: Int
        val ga: Int
        val points: Int
        val diff: Int

        when (scope) {
            StandingsScope.OVERALL -> {
                played = entry.allPlayed
                wins = entry.allWin
                draws = entry.allDraw
                losses = entry.allLose
                gf = entry.allGoalsFor
                ga = entry.allGoalsAgainst
                points = entry.points
                diff = entry.goalsDiff
            }
            StandingsScope.HOME -> {
                played = entry.homePlayed
                wins = entry.homeWin
                draws = entry.homeDraw
                losses = entry.homeLose
                gf = entry.homeGoalsFor
                ga = entry.homeGoalsAgainst
                points = entry.homeWin * 3 + entry.homeDraw
                diff = entry.homeGoalsFor - entry.homeGoalsAgainst
            }
            StandingsScope.AWAY -> {
                played = entry.awayPlayed
                wins = entry.awayWin
                draws = entry.awayDraw
                losses = entry.awayLose
                gf = entry.awayGoalsFor
                ga = entry.awayGoalsAgainst
                points = entry.awayWin * 3 + entry.awayDraw
                diff = entry.awayGoalsFor - entry.awayGoalsAgainst
            }
        }

        return InteractiveStandingRow(
            teamId = entry.teamId,
            teamName = entry.teamName,
            teamLogoUrl = entry.teamLogoUrl,
            leagueId = entry.leagueId,
            leagueName = entry.leagueName,
            season = entry.season,
            groupName = entry.groupName.ifBlank { entry.leagueName },
            officialRank = entry.rank,
            displayRank = entry.rank,
            played = played,
            wins = wins,
            draws = draws,
            losses = losses,
            goalsFor = gf,
            goalsAgainst = ga,
            goalsDiff = diff,
            points = points,
            winRatePct = if (played > 0) ((wins.toDouble() / played) * 1000.0).roundToInt() / 10.0 else 0.0,
            goalsPerMatch = if (played > 0) ((gf.toDouble() / played) * 100.0).roundToInt() / 100.0 else 0.0,
            concededPerMatch = if (played > 0) ((ga.toDouble() / played) * 100.0).roundToInt() / 100.0 else 0.0,
            form = entry.form,
            statusMove = entry.statusMove,
            description = entry.description,
            zoneType = classifyZone(entry.description),
            homePoints = entry.homeWin * 3 + entry.homeDraw,
            homePlayed = entry.homePlayed,
            homeWins = entry.homeWin,
            homeDraws = entry.homeDraw,
            homeLosses = entry.homeLose,
            homeGoalsFor = entry.homeGoalsFor,
            homeGoalsAgainst = entry.homeGoalsAgainst,
            awayPoints = entry.awayWin * 3 + entry.awayDraw,
            awayPlayed = entry.awayPlayed,
            awayWins = entry.awayWin,
            awayDraws = entry.awayDraw,
            awayLosses = entry.awayLose,
            awayGoalsFor = entry.awayGoalsFor,
            awayGoalsAgainst = entry.awayGoalsAgainst,
            hasHomeAwaySplit = hasSplit,
            formTrend = calculateFormTrend(entry.form)
        )
    }

    private fun projectFallbackTeam(team: TeamEntity, fallbackRank: Int): InteractiveStandingRow {
        val rank = if (team.leagueRank > 0) team.leagueRank else fallbackRank
        val played = team.played
        return InteractiveStandingRow(
            teamId = team.id,
            teamName = team.name,
            teamLogoUrl = team.logoUrl,
            leagueId = team.leagueId,
            leagueName = team.league,
            season = team.season,
            groupName = team.league.ifBlank { "Lig" },
            officialRank = rank,
            displayRank = rank,
            played = played,
            wins = team.wins,
            draws = team.draws,
            losses = team.losses,
            goalsFor = team.goalsFor,
            goalsAgainst = team.goalsAgainst,
            goalsDiff = team.goalsFor - team.goalsAgainst,
            points = team.points,
            winRatePct = if (played > 0) ((team.wins.toDouble() / played) * 1000.0).roundToInt() / 10.0 else 0.0,
            goalsPerMatch = if (played > 0) ((team.goalsFor.toDouble() / played) * 100.0).roundToInt() / 100.0 else 0.0,
            concededPerMatch = if (played > 0) ((team.goalsAgainst.toDouble() / played) * 100.0).roundToInt() / 100.0 else 0.0,
            form = team.formString,
            statusMove = "same",
            description = "",
            zoneType = StandingZoneType.NONE,
            homePoints = 0,
            homePlayed = 0,
            homeWins = 0,
            homeDraws = 0,
            homeLosses = 0,
            homeGoalsFor = 0,
            homeGoalsAgainst = 0,
            awayPoints = 0,
            awayPlayed = 0,
            awayWins = 0,
            awayDraws = 0,
            awayLosses = 0,
            awayGoalsFor = 0,
            awayGoalsAgainst = 0,
            hasHomeAwaySplit = false,
            formTrend = calculateFormTrend(team.formString)
        )
    }

    private fun assignScopeDisplayRank(
        rows: List<InteractiveStandingRow>,
        scope: StandingsScope
    ): List<InteractiveStandingRow> {
        if (scope == StandingsScope.OVERALL) {
            return rows.sortedWith(
                compareBy<InteractiveStandingRow> { if (it.officialRank > 0) it.officialRank else Int.MAX_VALUE }
                    .thenByDescending { it.points }
                    .thenByDescending { it.goalsDiff }
                    .thenByDescending { it.goalsFor }
            ).mapIndexed { index, row ->
                row.copy(displayRank = if (row.officialRank > 0) row.officialRank else index + 1)
            }
        }
        return rows.sortedWith(
            compareByDescending<InteractiveStandingRow> { it.points }
                .thenByDescending { it.goalsDiff }
                .thenByDescending { it.goalsFor }
                .thenBy { it.teamName }
        ).mapIndexed { index, row ->
            row.copy(displayRank = index + 1)
        }
    }

    private fun sortRows(
        rows: List<InteractiveStandingRow>,
        sortColumn: StandingsSortColumn,
        sortAscending: Boolean
    ): List<InteractiveStandingRow> {
        val comparator: Comparator<InteractiveStandingRow> = when (sortColumn) {
            StandingsSortColumn.RANK -> compareBy<InteractiveStandingRow> { it.displayRank }
                .thenByDescending { it.points }
            StandingsSortColumn.POINTS -> compareBy<InteractiveStandingRow> { it.points }
                .thenBy { it.goalsDiff }
                .thenBy { it.goalsFor }
            StandingsSortColumn.GOAL_DIFF -> compareBy<InteractiveStandingRow> { it.goalsDiff }
                .thenBy { it.points }
                .thenBy { it.goalsFor }
            StandingsSortColumn.GOALS_FOR -> compareBy<InteractiveStandingRow> { it.goalsFor }
                .thenBy { it.points }
            StandingsSortColumn.PLAYED -> compareBy<InteractiveStandingRow> { it.played }
                .thenBy { it.points }
            StandingsSortColumn.WINS -> compareBy<InteractiveStandingRow> { it.wins }
                .thenBy { it.points }
        }
        return if (sortAscending) {
            rows.sortedWith(comparator)
        } else {
            rows.sortedWith(comparator.reversed())
        }
    }

    private fun computeKpi(rows: List<InteractiveStandingRow>): LeagueStandingsKpi {
        if (rows.isEmpty()) return LeagueStandingsKpi()
        val leader = rows.minByOrNull { it.displayRank } ?: rows.first()
        val topScorer = rows.maxByOrNull { it.goalsFor } ?: rows.first()
        val playedTeams = rows.filter { it.played > 0 }
        val bestDefense = playedTeams.minByOrNull { it.goalsAgainst } ?: rows.first()
        val totalGoals = rows.sumOf { it.goalsFor }
        val totalTeamMatches = rows.sumOf { it.played }
        val fixtureCount = totalTeamMatches / 2.0
        val avgGoals = if (fixtureCount > 0.0) {
            ((totalGoals / fixtureCount) * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }
        return LeagueStandingsKpi(
            teamCount = rows.size,
            totalGoals = totalGoals,
            totalMatchesPlayed = totalTeamMatches / 2,
            avgGoalsPerMatch = avgGoals,
            leaderName = leader.teamName,
            leaderPoints = leader.points,
            topScorerName = topScorer.teamName,
            topScorerGoals = topScorer.goalsFor,
            bestDefenseName = bestDefense.teamName,
            bestDefenseGoalsAgainst = bestDefense.goalsAgainst
        )
    }
}
