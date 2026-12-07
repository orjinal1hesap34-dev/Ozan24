package com.example.data.repository

import com.example.data.local.AlertTriggerLogEntity
import com.example.data.local.ApiFootballExtrasDao
import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.FootballDao
import com.example.data.local.HistoricalDataDao
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LeagueEntity
import com.example.data.local.LiveMatchEventLogEntity
import com.example.data.local.LiveMatchNotificationDao
import com.example.data.local.MatchEntity
import com.example.data.local.MatchEventEntity
import com.example.data.local.MatchInfoDao
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.MatchReminderDao
import com.example.data.local.MatchReminderEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.MatchWithDetails
import com.example.data.local.OddsAlertEntity
import com.example.data.local.OddsHistoryEntity
import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import com.example.data.local.StandingEntryEntity
import com.example.data.local.StatisticsDao
import com.example.data.local.TeamEntity
import com.example.data.local.TeamSeasonStatsEntity
import com.example.data.remote.LiveOddsSyncEngine
import com.example.data.remote.SyncFeedStatus
import com.example.domain.analytics.MatchAnalyticalModel
import com.example.domain.analytics.OutcomeAnalysis
import com.example.domain.analytics.OutcomeValueAssessment
import com.example.domain.analytics.ProbabilityAssessment
import com.example.domain.analytics.ProbabilityEngine
import com.example.domain.analytics.ProbabilityEngineInput
import com.example.domain.analytics.UserPerformanceCalculator
import com.example.notifications.MatchReminderCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.math.round

data class MatchFullBundle(
    val match: MatchEntity,
    val homeTeam: TeamEntity?,
    val awayTeam: TeamEntity?,
    val allOdds: List<BookmakerOddsEntity>,
    val h2hMatches: List<HistoricalMatchEntity>,
    val model: MatchAnalyticalModel,
    val matchStats: MatchStatisticsEntity? = null,
    val probabilityAssessment: ProbabilityAssessment? = null,
    val lineups: List<MatchLineupEntity> = emptyList(),
    val injuries: List<MatchInjuryEntity> = emptyList(),
    val apiPrediction: ApiPredictionEntity? = null,
    val events: List<MatchEventEntity> = emptyList()
)

class OddsPlatformRepository(
    private val dao: FootballDao,
    private val syncEngine: LiveOddsSyncEngine,
    private val matchInfoDao: MatchInfoDao? = null,
    private val statisticsDao: StatisticsDao? = null,
    private val historicalDataDao: HistoricalDataDao? = null,
    private val matchReminderDao: MatchReminderDao? = null,
    private val extrasDao: ApiFootballExtrasDao? = null,
    private val probabilityEngine: ProbabilityEngine = ProbabilityEngine(),
    private val liveMatchNotificationDao: LiveMatchNotificationDao? = null
) {
    val allMatchesFlow: Flow<List<MatchEntity>> =
        matchInfoDao?.observeAllMatches() ?: dao.observeAllMatches()
    val allTeamsFlow: Flow<List<TeamEntity>> =
        statisticsDao?.observeAllTeams() ?: dao.observeAllTeams()
    val allOddsFlow: Flow<List<BookmakerOddsEntity>> = dao.observeAllOdds()
    val allHistoricalMatchesFlow: Flow<List<HistoricalMatchEntity>> =
        historicalDataDao?.observeAllHistoricalMatches() ?: dao.observeAllHistoricalMatches()
    val allOddsHistoryFlow: Flow<List<OddsHistoryEntity>> =
        historicalDataDao?.observeAllOddsHistory() ?: dao.observeAllOddsHistory()
    val allLeaguesFlow: Flow<List<LeagueEntity>> =
        extrasDao?.observeAllLeagues() ?: flowOf(emptyList())
    val allStandingsFlow: Flow<List<StandingEntryEntity>> =
        extrasDao?.observeAllStandings() ?: flowOf(emptyList())
    val savedAnalysesFlow: Flow<List<SavedAnalysisEntity>> = dao.observeSavedAnalyses()
    val allAlertsFlow: Flow<List<OddsAlertEntity>> = dao.observeAllAlerts()
    val alertLogsFlow: Flow<List<AlertTriggerLogEntity>> = dao.observeAlertLogs()
    val allRemindersFlow: Flow<List<MatchReminderEntity>> =
        matchReminderDao?.observeAllReminders() ?: flowOf(emptyList())
    val liveMatchEventLogsFlow: Flow<List<LiveMatchEventLogEntity>> =
        liveMatchNotificationDao?.observeTriggeredEventLogs() ?: flowOf(emptyList())

    suspend fun syncLiveOdds(
        forceRefresh: Boolean = false,
        preferredSeason: Int = 0
    ): SyncFeedStatus {
        return syncEngine.syncLiveOdds(forceRefresh = forceRefresh, preferredSeason = preferredSeason)
    }

    suspend fun syncMatchDetails(
        matchId: String,
        forceRefresh: Boolean = false
    ): String? {
        return syncEngine.syncMatchDetails(matchId = matchId, forceRefresh = forceRefresh)
    }

    suspend fun syncLeagueAndSeasonData(
        leagueId: Int,
        season: Int
    ): Pair<Int, String?> {
        return syncEngine.syncLeagueAndSeasonData(leagueId = leagueId, season = season)
    }

    suspend fun syncTeamRecentMatches(teamId: String): String? {
        return syncEngine.syncTeamRecentMatches(teamId = teamId)
    }

    fun observeStandings(leagueId: Int, season: Int): Flow<List<StandingEntryEntity>> {
        return extrasDao?.observeStandings(leagueId, season) ?: flowOf(emptyList())
    }

    /**
     * Reactive Room Single Source of Truth stream of upcoming matches sorted chronologically.
     * Any API-Football sync writes directly to Room, and Room automatically notifies observers.
     */
    fun observeUpcomingMatches(fromEpochMillis: Long = System.currentTimeMillis()): Flow<List<MatchEntity>> {
        return matchInfoDao?.observeUpcomingMatches(fromEpochMillis)
            ?: dao.observeAllMatches().map { list ->
                val finishedShorts = setOf("FT", "AET", "PEN", "PST", "CANC", "ABD", "AWD", "WO")
                list.filter {
                    !it.isLive &&
                        it.statusLabel != "BİTTİ" &&
                        it.statusShort.uppercase() !in finishedShorts &&
                        it.kickoffEpochMillis > fromEpochMillis
                }.sortedWith(
                    compareBy<MatchEntity> { it.kickoffEpochMillis }
                        .thenBy { it.league }
                        .thenBy { it.homeTeamName }
                )
            }
    }

    suspend fun syncLeagueStandings(
        leagueId: Int,
        season: Int,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> {
        return syncEngine.syncLeagueStandings(leagueId = leagueId, season = season, forceRefresh = forceRefresh)
    }

    suspend fun syncFixturesForDate(
        dateIso: String,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> {
        return syncEngine.syncFixturesForDate(dateIso = dateIso, forceRefresh = forceRefresh)
    }

    suspend fun syncUpcomingFixturesWindow(
        daysAhead: Int = 5,
        forceRefresh: Boolean = false
    ): Pair<Int, String?> {
        return syncEngine.syncUpcomingFixturesWindow(daysAhead = daysAhead, forceRefresh = forceRefresh)
    }

    suspend fun syncMatchHistoricalPerspective(
        matchId: String,
        forceRefresh: Boolean = false
    ): String? {
        return syncEngine.syncMatchHistoricalPerspective(matchId = matchId, forceRefresh = forceRefresh)
    }

    fun observeMatchFullBundle(matchId: String): Flow<MatchFullBundle?> {
        val matchFlow = matchInfoDao?.observeMatchById(matchId) ?: dao.observeMatchById(matchId)
        val teamsFlow = statisticsDao?.observeAllTeams() ?: dao.observeAllTeams()
        val oddsFlow = dao.observeOddsForMatch(matchId)
        val histFlow = historicalDataDao?.observeAllHistoricalMatches() ?: dao.observeAllHistoricalMatches()
        val statsFlow = statisticsDao?.observeMatchStatistics(matchId) ?: flowOf(null)
        val lineupsFlow = extrasDao?.observeLineupsForMatch(matchId) ?: flowOf(emptyList())
        val injuriesFlow = extrasDao?.observeInjuriesForMatch(matchId) ?: flowOf(emptyList())
        val predictionFlow = extrasDao?.observePredictionForMatch(matchId) ?: flowOf(null)
        val eventsFlow = extrasDao?.observeEventsForMatch(matchId) ?: flowOf(emptyList())

        val coreFlow = combine(
            matchFlow,
            teamsFlow,
            oddsFlow,
            histFlow,
            statsFlow
        ) { match, teams, odds, allHist, matchStats ->
            CoreBundleTuple(match, teams, odds, allHist, matchStats)
        }

        val extrasFlow = combine(
            lineupsFlow,
            injuriesFlow,
            predictionFlow,
            eventsFlow
        ) { lineups, injuries, prediction, events ->
            ExtrasBundleTuple(lineups, injuries, prediction, events)
        }

        return combine(coreFlow, extrasFlow) { core, extras ->
            val lineups = extras.lineups
            val injuries = extras.injuries
            val prediction = extras.prediction
            val events = extras.events
            val match = core.match ?: return@combine null
            val teams = core.teams
            val odds = core.odds
            val allHist = core.allHist
            val matchStats = core.matchStats

            val home = teams.find { it.id == match.homeTeamId }
            val away = teams.find { it.id == match.awayTeamId }
            val h2h = allHist.filter {
                (it.homeTeamId == match.homeTeamId && it.awayTeamId == match.awayTeamId) ||
                    (it.homeTeamId == match.awayTeamId && it.awayTeamId == match.homeTeamId)
            }
            val recentHome = allHist.filter {
                it.homeTeamId == match.homeTeamId || it.awayTeamId == match.homeTeamId
            }.take(5)
            val recentAway = allHist.filter {
                it.homeTeamId == match.awayTeamId || it.awayTeamId == match.awayTeamId
            }.take(5)
            val assessment = probabilityEngine.evaluate(
                ProbabilityEngineInput(
                    match = match,
                    homeTeam = home,
                    awayTeam = away,
                    h2hMatches = h2h,
                    bookmakerOdds = odds,
                    matchStats = matchStats,
                    recentHomeMatches = recentHome,
                    recentAwayMatches = recentAway,
                    injuries = injuries,
                    lineups = lineups,
                    apiPrediction = prediction
                )
            )
            MatchFullBundle(
                match = match,
                homeTeam = home,
                awayTeam = away,
                allOdds = odds,
                h2hMatches = h2h,
                model = assessment.analyticalModel,
                matchStats = matchStats,
                probabilityAssessment = assessment,
                lineups = lineups,
                injuries = injuries,
                apiPrediction = prediction,
                events = events
            )
        }
    }

    fun observeEventsForMatch(matchId: String): Flow<List<MatchEventEntity>> =
        extrasDao?.observeEventsForMatch(matchId) ?: flowOf(emptyList())

    fun observeTeamSeasonStats(
        leagueId: Int,
        season: Int,
        teamId: String
    ): Flow<TeamSeasonStatsEntity?> =
        extrasDao?.observeTeamSeasonStats(leagueId, season, teamId) ?: flowOf(null)

    private data class ExtrasBundleTuple(
        val lineups: List<MatchLineupEntity>,
        val injuries: List<MatchInjuryEntity>,
        val prediction: ApiPredictionEntity?,
        val events: List<MatchEventEntity>
    )

    private data class CoreBundleTuple(
        val match: MatchEntity?,
        val teams: List<TeamEntity>,
        val odds: List<BookmakerOddsEntity>,
        val allHist: List<HistoricalMatchEntity>,
        val matchStats: MatchStatisticsEntity?
    )

    suspend fun loadProbabilityEngineInput(
        matchId: String,
        missingPlayersNote: String = ""
    ): ProbabilityEngineInput? {
        val match = dao.getMatchById(matchId) ?: return null
        val home = dao.getTeamById(match.homeTeamId)
        val away = dao.getTeamById(match.awayTeamId)
        val odds = dao.getOddsForMatchSnapshot(matchId)
        val h2h = historicalDataDao?.getH2HMatchesSnapshot(match.homeTeamId, match.awayTeamId)
            ?: dao.getH2HMatchesSnapshot(match.homeTeamId, match.awayTeamId)
        val recentHome = historicalDataDao?.getTeamRecentMatchesSnapshot(match.homeTeamId, 5)
            ?: dao.getTeamRecentMatchesSnapshot(match.homeTeamId, 5)
        val recentAway = historicalDataDao?.getTeamRecentMatchesSnapshot(match.awayTeamId, 5)
            ?: dao.getTeamRecentMatchesSnapshot(match.awayTeamId, 5)
        val matchStats = statisticsDao?.getMatchStatisticsSnapshot(matchId)
        val injuries = extrasDao?.getInjuriesForMatchSnapshot(matchId).orEmpty()
        val lineups = extrasDao?.getLineupsForMatchSnapshot(matchId).orEmpty()
        val apiPrediction = extrasDao?.getPredictionForMatchSnapshot(matchId)

        return ProbabilityEngineInput(
            match = match,
            homeTeam = home,
            awayTeam = away,
            h2hMatches = h2h,
            bookmakerOdds = odds,
            matchStats = matchStats,
            recentHomeMatches = recentHome,
            recentAwayMatches = recentAway,
            injuries = injuries,
            lineups = lineups,
            apiPrediction = apiPrediction,
            hasMissingPlayersContext = missingPlayersNote.isNotBlank() || injuries.isNotEmpty() || lineups.isNotEmpty()
        )
    }

    fun observeMatchWithDetails(matchId: String): Flow<MatchWithDetails?>? =
        matchInfoDao?.observeMatchWithDetails(matchId)

    fun observeOddsHistory(matchId: String): Flow<List<OddsHistoryEntity>> {
        return historicalDataDao?.observeOddsHistoryForMatch(matchId)
            ?: dao.observeOddsHistoryForMatch(matchId)
    }

    fun observeH2H(teamA: String, teamB: String): Flow<List<HistoricalMatchEntity>> {
        return historicalDataDao?.observeH2HMatches(teamA, teamB)
            ?: dao.observeH2HMatches(teamA, teamB)
    }

    fun observeTeamRecentMatches(teamId: String): Flow<List<HistoricalMatchEntity>> {
        return historicalDataDao?.observeTeamRecentMatches(teamId)
            ?: dao.observeTeamRecentMatches(teamId)
    }

    suspend fun toggleWatchlist(matchId: String, watchlisted: Boolean) {
        if (matchInfoDao != null) {
            matchInfoDao.updateWatchlist(matchId, watchlisted)
        } else {
            dao.setMatchWatchlisted(matchId, watchlisted)
        }
        if (!watchlisted) {
            liveMatchNotificationDao?.deleteSnapshot(matchId)
        }
    }

    suspend fun updateCustomOdd(oddId: Long, newOdd: Double) {
        val now = System.currentTimeMillis()
        val sanitized = newOdd.coerceIn(1.02, 100.0)
        val existing = dao.getOddById(oddId)
        dao.updateOddValue(oddId, sanitized, now)
        if (existing != null) {
            dao.insertOddsHistory(
                listOf(
                    OddsHistoryEntity(
                        matchId = existing.matchId,
                        bookmaker = existing.bookmaker,
                        outcomeKey = existing.outcomeKey,
                        odds = sanitized,
                        recordedAtMillis = now
                    )
                )
            )
        }
    }

    suspend fun saveOutcomeAnalysis(matchTitle: String, analysis: OutcomeAnalysis, note: String = "") {
        val matchLeague = dao.getMatchById(analysis.matchId)?.league.orEmpty()
        dao.insertSavedAnalysis(
            SavedAnalysisEntity(
                matchId = analysis.matchId,
                matchTitle = matchTitle,
                league = matchLeague,
                marketCategory = analysis.marketCategory,
                marketTitle = analysis.marketTitle,
                outcomeKey = analysis.outcomeKey,
                bookmaker = analysis.bookmaker,
                odds = analysis.bookmakerOdds,
                fairOdds = analysis.fairOdds,
                modelProbabilityPct = analysis.modelProbabilityPct,
                expectedValuePct = analysis.expectedValuePct,
                kellyStakePct = analysis.kellyQuarterPct,
                recommendation = analysis.verdict.label,
                notes = note.ifBlank { analysis.reasoningTr },
                savedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveQuickValueAssessment(match: MatchEntity, assessment: OutcomeValueAssessment) {
        dao.insertSavedAnalysis(
            SavedAnalysisEntity(
                matchId = match.id,
                matchTitle = "${match.homeTeamName} - ${match.awayTeamName}",
                league = match.league,
                marketCategory = assessment.marketCategory,
                marketTitle = assessment.marketTitle,
                outcomeKey = assessment.outcomeKey,
                bookmaker = assessment.bookmaker,
                odds = assessment.bookmakerOdds,
                fairOdds = assessment.fairOdds,
                modelProbabilityPct = assessment.modelProbabilityPct,
                expectedValuePct = assessment.expectedValuePct,
                kellyStakePct = assessment.kellyQuarterPct,
                recommendation = assessment.verdict.label,
                notes = "Hızlı Analiz • Güven ${assessment.outcomeConfidenceScore}/10",
                savedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveManualPredictionResult(
        matchTitle: String,
        league: String,
        marketCategory: String,
        marketTitle: String,
        outcomeKey: String,
        odds: Double,
        modelProbabilityPct: Double,
        resultStatus: String,
        settledScore: String = ""
    ) {
        val now = System.currentTimeMillis()
        val sanitizedOdds = odds.coerceIn(1.02, 100.0)
        val clampedProb = modelProbabilityPct.coerceIn(1.0, 99.0)
        val fairOdds = round((100.0 / clampedProb) * 100.0) / 100.0
        val evPct = round((((clampedProb / 100.0) * sanitizedOdds) - 1.0) * 1000.0) / 10.0
        dao.insertSavedAnalysis(
            SavedAnalysisEntity(
                matchId = "manual_$now",
                matchTitle = matchTitle.trim(),
                league = league.trim(),
                marketCategory = marketCategory,
                marketTitle = marketTitle,
                outcomeKey = outcomeKey.trim(),
                bookmaker = "API-Football",
                odds = sanitizedOdds,
                fairOdds = fairOdds,
                modelProbabilityPct = clampedProb,
                expectedValuePct = evPct,
                kellyStakePct = 0.0,
                recommendation = if (evPct > 0.0) "Değerli Seçim" else "Standart",
                notes = "Performans Paneli kaydı",
                savedAtMillis = now,
                resultStatus = resultStatus,
                settledScore = settledScore.trim(),
                settledAtMillis = if (resultStatus == PredictionResultStatus.PENDING) null else now
            )
        )
    }

    suspend fun recordAnalysisResult(
        id: Long,
        resultStatus: String,
        settledScore: String = ""
    ) {
        val existing = dao.getSavedAnalysisById(id) ?: return
        val scoreToSave = settledScore.trim().ifBlank { existing.settledScore }
        val settledAt = if (resultStatus == PredictionResultStatus.PENDING) null else System.currentTimeMillis()
        dao.updateSavedAnalysisResult(
            id = id,
            resultStatus = resultStatus,
            settledScore = if (resultStatus == PredictionResultStatus.PENDING) "" else scoreToSave,
            settledAtMillis = settledAt
        )
    }

    suspend fun settleAnalysisByScore(id: Long, scoreText: String): Boolean {
        val existing = dao.getSavedAnalysisById(id) ?: return false
        val parsed = UserPerformanceCalculator.parseScoreText(scoreText) ?: return false
        val status = UserPerformanceCalculator.evaluateOutcomeFromScore(
            marketCategory = existing.marketCategory,
            marketTitle = existing.marketTitle,
            outcomeKey = existing.outcomeKey,
            homeGoals = parsed.first,
            awayGoals = parsed.second
        ) ?: return false

        dao.updateSavedAnalysisResult(
            id = id,
            resultStatus = status,
            settledScore = "${parsed.first}-${parsed.second}",
            settledAtMillis = System.currentTimeMillis()
        )
        return true
    }

    suspend fun evaluatePendingAnalysesWithMatchScores(): Int {
        val pending = dao.getPendingSavedAnalysesSnapshot()
        if (pending.isEmpty()) return 0

        val apiIds = pending.map { it.matchId }.filter { it.toIntOrNull() != null }
        if (apiIds.isNotEmpty()) {
            syncEngine.syncFixtureResultsForIds(apiIds)
        }

        val matchesById = dao.getAllMatchesSnapshot().associateBy { it.id }
        var settledCount = 0
        val now = System.currentTimeMillis()
        pending.forEach { item ->
            val match = matchesById[item.matchId] ?: return@forEach
            val isFinished = match.statusLabel == "BİTTİ" ||
                match.statusShort in setOf("FT", "AET", "PEN")
            if (isFinished) {
                val status = UserPerformanceCalculator.evaluateOutcomeFromScore(
                    marketCategory = item.marketCategory,
                    marketTitle = item.marketTitle,
                    outcomeKey = item.outcomeKey,
                    homeGoals = match.homeScore,
                    awayGoals = match.awayScore
                )
                if (status != null) {
                    dao.updateSavedAnalysisResult(
                        id = item.id,
                        resultStatus = status,
                        settledScore = "${match.homeScore}-${match.awayScore}",
                        settledAtMillis = now
                    )
                    settledCount++
                }
            }
        }
        return settledCount
    }

    suspend fun deleteSavedAnalysis(id: Long) {
        dao.deleteSavedAnalysisById(id)
    }

    suspend fun clearSavedAnalyses() {
        dao.clearSavedAnalyses()
    }

    suspend fun createOddsAlert(
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ): Long {
        return dao.insertAlert(
            OddsAlertEntity(
                matchId = matchId,
                matchTitle = matchTitle,
                bookmaker = bookmaker,
                marketCategory = marketCategory,
                outcomeKey = outcomeKey,
                alertType = alertType,
                thresholdOdds = thresholdOdds,
                lastObservedOdds = currentOdds,
                isActive = true,
                triggerCount = 0,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun setAlertActive(alertId: Long, isActive: Boolean) {
        dao.setAlertActive(alertId, isActive)
    }

    suspend fun deleteAlert(alertId: Long) {
        dao.deleteAlertById(alertId)
    }

    suspend fun clearAlertLogs() {
        dao.clearAlertLogs()
    }

    suspend fun clearLiveMatchEventLogs() {
        liveMatchNotificationDao?.clearTriggeredEventLogs()
    }

    fun observeReminderForMatch(matchId: String): Flow<MatchReminderEntity?> {
        return matchReminderDao?.observeReminderForMatch(matchId) ?: flowOf(null)
    }

    suspend fun saveOrUpdateMatchReminder(
        match: MatchEntity,
        minutesBeforeKickoff: Int,
        note: String = ""
    ): MatchReminderEntity? {
        val reminderDao = matchReminderDao ?: return null
        val now = System.currentTimeMillis()
        val remindAt = MatchReminderCalculator.computeRemindAtMillis(
            kickoffEpochMillis = match.kickoffEpochMillis,
            minutesBeforeKickoff = minutesBeforeKickoff
        )
        val existing = reminderDao.getReminderByMatchId(match.id)
        val entity = MatchReminderEntity(
            id = existing?.id ?: 0L,
            matchId = match.id,
            matchTitle = "${match.homeTeamName} - ${match.awayTeamName}",
            league = match.league,
            kickoffEpochMillis = match.kickoffEpochMillis,
            minutesBeforeKickoff = minutesBeforeKickoff.coerceIn(1, 24 * 60),
            remindAtMillis = remindAt,
            isEnabled = true,
            isTriggered = false,
            triggeredAtMillis = null,
            note = note.trim(),
            createdAtMillis = existing?.createdAtMillis ?: now
        )
        val insertedId = reminderDao.upsertReminder(entity)
        return entity.copy(id = if (entity.id == 0L) insertedId else entity.id)
    }

    suspend fun toggleMatchReminder(matchId: String, enabled: Boolean): MatchReminderEntity? {
        val reminderDao = matchReminderDao ?: return null
        reminderDao.setReminderEnabled(matchId, enabled)
        return reminderDao.getReminderByMatchId(matchId)
    }

    suspend fun deleteMatchReminder(matchId: String) {
        matchReminderDao?.deleteReminderByMatchId(matchId)
    }

    suspend fun getPendingRemindersSnapshot(): List<MatchReminderEntity> {
        return matchReminderDao?.getPendingRemindersSnapshot().orEmpty()
    }

    suspend fun consumeDueReminders(nowMillis: Long): List<MatchReminderEntity> {
        val reminderDao = matchReminderDao ?: return emptyList()
        val due = reminderDao.getDueRemindersSnapshot(nowMillis)
        due.forEach { reminder ->
            reminderDao.markReminderTriggered(reminder.matchId, nowMillis)
        }
        return due
    }
}
