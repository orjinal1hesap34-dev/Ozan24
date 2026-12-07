package com.example

import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LiveMatchEventType
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.OddsHistoryEntity
import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import com.example.data.local.TeamEntity
import com.example.data.local.WatchlistMatchSnapshotEntity
import com.example.data.mapper.DataMapper
import com.example.data.preferences.FavoriteLeaguesCodec
import com.example.data.remote.ApiBetDto
import com.example.data.remote.ApiBetValueDto
import com.example.data.remote.ApiBookmakerDto
import com.example.data.remote.ApiCoachDto
import com.example.data.remote.ApiEventPersonDto
import com.example.data.remote.ApiEventTimeDto
import com.example.data.remote.ApiFixtureEventResponseDto
import com.example.data.remote.ApiFixtureLeagueDto
import com.example.data.remote.ApiFixtureMetaDto
import com.example.data.remote.ApiFixtureResponseDto
import com.example.data.remote.ApiFixtureStatusDto
import com.example.data.remote.ApiFixtureTeamSideDto
import com.example.data.remote.ApiFixtureTeamsDto
import com.example.data.remote.ApiFootballMapper
import com.example.data.remote.ApiInjuryFixtureDto
import com.example.data.remote.ApiInjuryPlayerDto
import com.example.data.remote.ApiInjuryResponseDto
import com.example.data.remote.ApiLineupPlayerDto
import com.example.data.remote.ApiLineupPlayerWrapperDto
import com.example.data.remote.ApiLineupResponseDto
import com.example.data.remote.ApiLiveBetDto
import com.example.data.remote.ApiLiveBetValueDto
import com.example.data.remote.ApiLiveOddsResponseDto
import com.example.data.remote.ApiOddsFixtureRefDto
import com.example.data.remote.ApiOddsResponseDto
import com.example.data.remote.ApiPredictionComparisonDto
import com.example.data.remote.ApiPredictionDetailDto
import com.example.data.remote.ApiPredictionGoalsDto
import com.example.data.remote.ApiPredictionPercentDto
import com.example.data.remote.ApiPredictionResponseDto
import com.example.data.remote.ApiPredictionWinnerDto
import com.example.data.remote.ApiComparisonPairDto
import com.example.data.remote.ApiScoreBreakdownDto
import com.example.data.remote.SyncFeedStatus
import com.example.ui.viewmodel.ApiResourceState
import com.example.ui.viewmodel.UiStateResolver
import com.example.data.remote.ApiScorePairDto
import com.example.data.remote.ApiStandingGoalsDto
import com.example.data.remote.ApiStandingLeagueDto
import com.example.data.remote.ApiStandingRecordDto
import com.example.data.remote.ApiStandingRowDto
import com.example.data.remote.ApiStandingWrapperDto
import com.example.data.remote.ApiVenueDto
import com.example.data.repository.MatchFullBundle
import com.example.domain.ai.AiAnalysisContext
import com.example.domain.ai.PlaceholderAiMatchAnalystRepository
import com.example.domain.analytics.CalendarGroupingMode
import com.example.domain.analytics.CalendarPerspectiveFilter
import com.example.domain.analytics.DominantSide
import com.example.domain.analytics.EarlyGoalPotentialCalculator
import com.example.domain.analytics.EarlyGoalTempoLevel
import com.example.domain.analytics.FormTrendDirection
import com.example.domain.analytics.GameDominanceCalculator
import com.example.domain.analytics.HeadToHeadComparisonProcessor
import com.example.domain.analytics.MatchDayCalendarProcessor
import com.example.domain.analytics.MonotoneSplineSolver
import com.example.domain.analytics.OddsChartProcessor
import com.example.domain.analytics.OddsMovementDetector
import com.example.domain.analytics.OddsSurgeDirection
import com.example.domain.analytics.OddsTimeWindow
import com.example.domain.analytics.PoissonAnalyticsEngine
import com.example.domain.analytics.ProbabilityEngine
import com.example.domain.analytics.ProbabilityEngineInput
import com.example.domain.analytics.QuickAnalysisBuilder
import com.example.domain.analytics.RiskLevel
import com.example.domain.analytics.StandingZoneType
import com.example.domain.analytics.StandingsScope
import com.example.domain.analytics.StandingsSortColumn
import com.example.domain.analytics.StandingsTableProcessor
import com.example.domain.analytics.UserPerformanceCalculator
import com.example.domain.analytics.ValueBetAnalyzer
import com.example.domain.analytics.ValueVerdict
import com.example.notifications.LiveMatchEventDetector
import com.example.notifications.LiveNotificationPreferences
import com.example.notifications.MatchReminderCalculator
import com.example.ui.viewmodel.MatchSearchFilter
import com.example.ui.viewmodel.UpcomingMatchesStateBuilder
import com.example.data.remote.ApiFootballEnvelope
import com.example.data.remote.ApiFootballErrorClassifier
import com.example.data.remote.executeApiCallWithRetry
import com.example.worker.FixtureSyncOutcomeEvaluator
import com.example.worker.FixtureSyncScheduler
import com.example.worker.FixtureSyncWorker
import com.example.worker.WorkerOutcomeType
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class ExampleUnitTest {

    @Test
    fun poissonEngine_computesValidProbabilitiesAndValueEdge() {
        val home = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Süper Lig", leagueRank = 1, played = 14, wins = 11, draws = 2, losses = 1,
            goalsFor = 35, goalsAgainst = 13, points = 35,
            homeGoalsForAvg = 2.6, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 2.2, awayGoalsAgainstAvg = 1.0,
            xgForAvg = 2.4, xgAgainstAvg = 0.9,
            possessionAvg = 61.0, shotsOnTargetAvg = 6.5, cornersAvg = 6.8, cardsAvg = 2.1,
            kgVarPct = 64, over25Pct = 79, formString = "G-G-G-B-G"
        )
        val away = TeamEntity(
            id = "ts", name = "Trabzonspor", shortName = "TS",
            league = "Süper Lig", leagueRank = 5, played = 14, wins = 6, draws = 4, losses = 4,
            goalsFor = 21, goalsAgainst = 18, points = 22,
            homeGoalsForAvg = 1.8, homeGoalsAgainstAvg = 1.0,
            awayGoalsForAvg = 1.2, awayGoalsAgainstAvg = 1.5,
            xgForAvg = 1.5, xgAgainstAvg = 1.3,
            possessionAvg = 52.0, shotsOnTargetAvg = 4.7, cornersAvg = 5.2, cardsAvg = 2.8,
            kgVarPct = 71, over25Pct = 57, formString = "B-G-M-G-B"
        )
        val match = MatchEntity(
            id = "test_m", matchCode = "101", league = "Süper Lig",
            homeTeamId = "gs", awayTeamId = "ts",
            homeTeamName = "Galatasaray", awayTeamName = "Trabzonspor",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val odds = listOf(
            BookmakerOddsEntity(
                id = 1L, matchId = "test_m", bookmaker = "Bet365",
                marketCategory = "MS", marketTitle = "Maç Sonucu", outcomeKey = "1",
                odds = 2.10, previousOdds = 2.05, openingOdds = 2.00, updatedAtMillis = 0L
            )
        )

        val model = PoissonAnalyticsEngine.analyzeMatch(match, home, away, emptyList(), odds)
        val sum1X2 = model.homeWinProbPct + model.drawProbPct + model.awayWinProbPct

        assertTrue("1X2 sum should be ~100%", sum1X2 in 98.5..101.5)
        assertTrue("Home win prob should exceed away win prob", model.homeWinProbPct > model.awayWinProbPct)
        assertEquals(1, model.outcomeAnalyses.size)
        assertEquals(ValueVerdict.HIGH_VALUE, model.outcomeAnalyses.first().verdict)
    }

    @Test
    fun probabilityEngine_outputsHigherConfidenceWithFullDataAndDetectsValue() {
        val engine = ProbabilityEngine()
        val home = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Süper Lig", leagueRank = 1, played = 14, wins = 11, draws = 2, losses = 1,
            goalsFor = 35, goalsAgainst = 13, points = 35,
            homeGoalsForAvg = 2.6, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 2.2, awayGoalsAgainstAvg = 1.0,
            xgForAvg = 2.4, xgAgainstAvg = 0.9,
            possessionAvg = 61.0, shotsOnTargetAvg = 6.5, cornersAvg = 6.8, cardsAvg = 2.1,
            kgVarPct = 64, over25Pct = 79, formString = "G-G-G-B-G"
        )
        val away = TeamEntity(
            id = "ts", name = "Trabzonspor", shortName = "TS",
            league = "Süper Lig", leagueRank = 5, played = 14, wins = 6, draws = 4, losses = 4,
            goalsFor = 21, goalsAgainst = 18, points = 22,
            homeGoalsForAvg = 1.8, homeGoalsAgainstAvg = 1.0,
            awayGoalsForAvg = 1.2, awayGoalsAgainstAvg = 1.5,
            xgForAvg = 1.5, xgAgainstAvg = 1.3,
            possessionAvg = 52.0, shotsOnTargetAvg = 4.7, cornersAvg = 5.2, cardsAvg = 2.8,
            kgVarPct = 71, over25Pct = 57, formString = "B-G-M-G-B"
        )
        val match = MatchEntity(
            id = "m_gs_ts", matchCode = "101", league = "Süper Lig",
            homeTeamId = "gs", awayTeamId = "ts",
            homeTeamName = "Galatasaray", awayTeamName = "Trabzonspor",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val odds = listOf(
            BookmakerOddsEntity(1L, "m_gs_ts", "Bet365", "MS", "Maç Sonucu", "1", 2.10, 2.05, 2.00, 0L),
            BookmakerOddsEntity(2L, "m_gs_ts", "Bet365", "MS", "Maç Sonucu", "X", 3.60, 3.60, 3.55, 0L),
            BookmakerOddsEntity(3L, "m_gs_ts", "Bet365", "MS", "Maç Sonucu", "2", 3.40, 3.45, 3.50, 0L)
        )
        val h2h = List(4) { idx ->
            HistoricalMatchEntity(
                id = idx.toLong() + 1L, league = "Süper Lig", matchDate = "2025-0${idx + 1}-01",
                homeTeamId = "gs", awayTeamId = "ts", homeTeamName = "Galatasaray", awayTeamName = "Trabzonspor",
                homeGoals = 2, awayGoals = 1, htHomeGoals = 1, htAwayGoals = 0,
                homeXg = 2.1, awayXg = 1.1, totalCorners = 10, totalCards = 5, season = "2024/25"
            )
        }
        val stats = MatchStatisticsEntity(
            matchId = "m_gs_ts", homePossessionPct = 58, awayPossessionPct = 42,
            homeShots = 0, awayShots = 0, homeShotsOnTarget = 0, awayShotsOnTarget = 0,
            homeXg = 2.2, awayXg = 1.1, homeBigChances = 0, awayBigChances = 0,
            homeCorners = 0, awayCorners = 0, homeFouls = 0, awayFouls = 0,
            homeYellowCards = 0, awayYellowCards = 0, homeRedCards = 0, awayRedCards = 0,
            homeDangerousAttacks = 0, awayDangerousAttacks = 0,
            refereeName = "Halil Umut Meler", refereeAvgCards = 5.1,
            stadiumName = "RAMS Park", weatherSummary = "Açık", updatedAtMillis = 0L
        )

        val richAssessment = engine.evaluate(
            ProbabilityEngineInput(
                match = match,
                homeTeam = home,
                awayTeam = away,
                h2hMatches = h2h,
                bookmakerOdds = odds,
                matchStats = stats,
                recentHomeMatches = h2h,
                recentAwayMatches = h2h,
                hasMissingPlayersContext = true,
                hasMotivationContext = true,
                hasRefereeContext = true
            )
        )
        val sparseAssessment = engine.evaluateCustomMatch(
            homeName = "Galatasaray",
            awayName = "Trabzonspor",
            league = "Süper Lig",
            odd1 = 2.10,
            oddX = 3.60,
            odd2 = 3.40
        )

        assertTrue("Full data confidence must be in 7..9", richAssessment.confidenceScore in 7..9)
        assertTrue(
            "Rich data confidence should exceed sparse data confidence",
            richAssessment.confidenceScore > sparseAssessment.confidenceScore
        )
        assertEquals(100, richAssessment.dataCompletenessPct)
        assertTrue(sparseAssessment.missingDataItems.isNotEmpty())
        assertNotNull(richAssessment.bestValueAssessment)
        assertEquals("1", richAssessment.bestValueAssessment?.outcomeKey)
        assertTrue((richAssessment.bestValueAssessment?.expectedValuePct ?: 0.0) > 5.0)
        assertEquals(RiskLevel.LOW, richAssessment.overallRiskLevel)
    }

    @Test
    fun placeholderAnalyst_producesStructuredReportWithAllLayers() = runTest {
        val repo = PlaceholderAiMatchAnalystRepository()
        val home = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Süper Lig", leagueRank = 1, played = 14, wins = 11, draws = 2, losses = 1,
            goalsFor = 35, goalsAgainst = 13, points = 35,
            homeGoalsForAvg = 2.6, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 2.2, awayGoalsAgainstAvg = 1.0,
            xgForAvg = 2.4, xgAgainstAvg = 0.9,
            possessionAvg = 61.0, shotsOnTargetAvg = 6.5, cornersAvg = 6.8, cardsAvg = 2.1,
            kgVarPct = 64, over25Pct = 79, formString = "G-G-G-B-G"
        )
        val away = TeamEntity(
            id = "fb", name = "Fenerbahçe", shortName = "FB",
            league = "Süper Lig", leagueRank = 2, played = 14, wins = 10, draws = 3, losses = 1,
            goalsFor = 32, goalsAgainst = 11, points = 33,
            homeGoalsForAvg = 2.3, homeGoalsAgainstAvg = 0.7,
            awayGoalsForAvg = 2.0, awayGoalsAgainstAvg = 0.9,
            xgForAvg = 2.1, xgAgainstAvg = 0.8,
            possessionAvg = 58.0, shotsOnTargetAvg = 6.1, cornersAvg = 6.3, cardsAvg = 2.4,
            kgVarPct = 57, over25Pct = 71, formString = "G-G-B-G-G"
        )
        val match = MatchEntity(
            id = "m_gs_fb", matchCode = "101", league = "Süper Lig",
            homeTeamId = "gs", awayTeamId = "fb",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val odds = listOf(
            BookmakerOddsEntity(
                id = 1L, matchId = "m_gs_fb", bookmaker = "Bet365",
                marketCategory = "MS", marketTitle = "Maç Sonucu", outcomeKey = "1",
                odds = 2.25, previousOdds = 2.30, openingOdds = 2.35, updatedAtMillis = 0L
            ),
            BookmakerOddsEntity(
                id = 2L, matchId = "m_gs_fb", bookmaker = "Bet365",
                marketCategory = "MS", marketTitle = "Maç Sonucu", outcomeKey = "X",
                odds = 3.40, previousOdds = 3.40, openingOdds = 3.35, updatedAtMillis = 0L
            ),
            BookmakerOddsEntity(
                id = 3L, matchId = "m_gs_fb", bookmaker = "Bet365",
                marketCategory = "MS", marketTitle = "Maç Sonucu", outcomeKey = "2",
                odds = 2.95, previousOdds = 2.90, openingOdds = 2.85, updatedAtMillis = 0L
            )
        )
        val model = PoissonAnalyticsEngine.analyzeMatch(match, home, away, emptyList(), odds)
        val bundle = MatchFullBundle(match, home, away, odds, emptyList(), model)

        val report = repo.analyzeMatch(bundle, emptyList(), emptyList(), AiAnalysisContext())

        assertTrue(report.isPlaceholderSample)
        assertEquals(5, report.statisticalHighlights.size)
        assertTrue(report.confidenceScore in 1..10)
        assertFalse(report.summaryAndScenario.contains("kesin banko", ignoreCase = true))
        assertTrue(report.missingDataNotes.isNotEmpty())
    }

    @Test
    fun oddsChartProcessor_buildsWindowedSeriesAndSupportsScrubbing() {
        val base = 1_700_000_000_000L
        val history = listOf(
            OddsHistoryEntity(1L, "m1", "Bet365", "1", 1.70, base + 20 * 60_000L),
            OddsHistoryEntity(2L, "m1", "Bet365", "1", 1.85, base),
            OddsHistoryEntity(3L, "m1", "Bet365", "1", 1.62, base + 30 * 60_000L),
            OddsHistoryEntity(4L, "m1", "1xBet", "1", 1.80, base),
            OddsHistoryEntity(5L, "m1", "1xBet", "1", 1.68, base + 30 * 60_000L),
            OddsHistoryEntity(6L, "m1", "Bet365", "X", 3.40, base + 30 * 60_000L)
        )

        val allSnap = OddsChartProcessor.buildSnapshot(
            history = history,
            outcomeKey = "1",
            visibleBookmakers = setOf("Bet365", "1xBet"),
            timeWindow = OddsTimeWindow.ALL
        )
        val bet365 = allSnap.seriesByBookmaker["Bet365"]
        assertNotNull(bet365)
        assertEquals(3, bet365!!.points.size)
        assertEquals(1.85, bet365.openingOdds, 0.001)
        assertEquals(1.62, bet365.latestOdds, 0.001)
        assertEquals(-0.23, bet365.deltaFromOpen, 0.001)
        assertTrue(allSnap.domainMin < 1.62)
        assertTrue(allSnap.domainMax > 1.85)

        val window15 = OddsChartProcessor.buildSnapshot(
            history = history,
            outcomeKey = "1",
            visibleBookmakers = setOf("Bet365", "1xBet"),
            timeWindow = OddsTimeWindow.LAST_15M
        )
        // Last timestamp is +30m, so 15m cutoff (+15m) keeps Bet365 +20m and +30m (2 pts)
        assertEquals(2, window15.seriesByBookmaker["Bet365"]?.points?.size)

        val midIdx = OddsChartProcessor.findNearestTimelineIndex(allSnap.timelineMillis, 0.65f)
        assertEquals(1, midIdx) // base + 20m is at 66.7% of 30m span
    }

    @Test
    fun headToHeadProcessor_computesSideBySideMetricsAndGoalTrends() {
        val gs = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Süper Lig", leagueRank = 1, played = 10, wins = 8, draws = 1, losses = 1,
            goalsFor = 25, goalsAgainst = 10, points = 25,
            homeGoalsForAvg = 2.6, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 2.2, awayGoalsAgainstAvg = 1.1,
            xgForAvg = 2.4, xgAgainstAvg = 0.9,
            possessionAvg = 61.0, shotsOnTargetAvg = 6.5, cornersAvg = 6.8, cardsAvg = 2.1,
            kgVarPct = 64, over25Pct = 79, formString = "G-G-G-B-G"
        )
        val fb = TeamEntity(
            id = "fb", name = "Fenerbahçe", shortName = "FB",
            league = "Süper Lig", leagueRank = 2, played = 10, wins = 7, draws = 2, losses = 1,
            goalsFor = 22, goalsAgainst = 9, points = 23,
            homeGoalsForAvg = 2.3, homeGoalsAgainstAvg = 0.7,
            awayGoalsForAvg = 2.0, awayGoalsAgainstAvg = 0.9,
            xgForAvg = 2.1, xgAgainstAvg = 0.8,
            possessionAvg = 58.0, shotsOnTargetAvg = 6.1, cornersAvg = 6.3, cardsAvg = 2.4,
            kgVarPct = 57, over25Pct = 71, formString = "G-G-B-G-G"
        )
        val history = listOf(
            HistoricalMatchEntity(1L, "Süper Lig", "2024-09-21", "fb", "gs", "Fenerbahçe", "Galatasaray", 1, 3, 0, 2, 1.88, 2.41, 12, 6, "24/25"),
            HistoricalMatchEntity(2L, "Süper Lig", "2025-02-24", "gs", "fb", "Galatasaray", "Fenerbahçe", 2, 1, 1, 0, 1.95, 1.32, 11, 7, "24/25"),
            HistoricalMatchEntity(3L, "Süper Lig", "2025-11-02", "bjk", "gs", "Beşiktaş", "Galatasaray", 1, 2, 0, 1, 1.38, 2.04, 10, 5, "25/26"),
            HistoricalMatchEntity(4L, "Süper Lig", "2025-11-10", "fb", "bjk", "Fenerbahçe", "Beşiktaş", 2, 1, 1, 1, 2.15, 1.09, 11, 6, "25/26")
        )

        val snap = HeadToHeadComparisonProcessor.buildSnapshot(gs, fb, history)

        assertEquals(9, snap.sideBySideMetrics.size)
        val xgMetric = snap.sideBySideMetrics.first { it.id == "xg_for" }
        assertEquals(2.4, xgMetric.homeValue, 0.001)
        assertEquals(2.1, xgMetric.awayValue, 0.001)

        assertEquals(2, snap.h2hSummary.totalMatches)
        assertEquals(2, snap.h2hSummary.homeWins)
        assertEquals(0, snap.h2hSummary.draws)
        assertEquals(0, snap.h2hSummary.awayWins)
        assertEquals(5, snap.h2hSummary.homeGoalsTotal)
        assertEquals(2, snap.h2hSummary.awayGoalsTotal)
        assertEquals(2, snap.h2hSummary.over25Count)
        assertEquals(2, snap.h2hSummary.bttsCount)

        assertEquals(3, snap.homeGoalTrend.size)
        assertEquals(3, snap.awayGoalTrend.size)
        assertEquals("2024-09-21", snap.homeGoalTrend.first().matchDate)
        assertEquals(3, snap.homeGoalTrend.first().goalsScored)
    }

    @Test
    fun favoriteLeaguesCodec_preservesOrderDeduplicatesAndSortsPinnedFirst() {
        val encoded = FavoriteLeaguesCodec.encode(
            listOf(" Süper Lig ", "", "Premier League", "Süper Lig", "La Liga")
        )
        assertEquals("Süper Lig||Premier League||La Liga", encoded)
        assertEquals(listOf("Süper Lig", "Premier League", "La Liga"), FavoriteLeaguesCodec.decode(encoded))
        assertTrue(FavoriteLeaguesCodec.decode(null).isEmpty())
        assertTrue(FavoriteLeaguesCodec.decode("   ").isEmpty())

        val afterAdd = FavoriteLeaguesCodec.toggle(listOf("Süper Lig"), "Serie A")
        assertEquals(listOf("Süper Lig", "Serie A"), afterAdd)
        val afterRemove = FavoriteLeaguesCodec.toggle(afterAdd, "Süper Lig")
        assertEquals(listOf("Serie A"), afterRemove)
        assertEquals(afterRemove, FavoriteLeaguesCodec.toggle(afterRemove, "   "))

        val m1 = MatchEntity("1", "101", "Bundesliga", "t1", "t2", "A", "B", 100L, true, 55, 1, 0, 1, "CANLI")
        val m2 = MatchEntity("2", "102", "Süper Lig", "t3", "t4", "C", "D", 500L, false, 0, 0, 0, 1, "MAÇ ÖNCESİ")
        val m3 = MatchEntity("3", "103", "Premier League", "t5", "t6", "E", "F", 300L, false, 0, 0, 0, 1, "MAÇ ÖNCESİ")
        val m4 = MatchEntity("4", "104", "Premier League", "t7", "t8", "G", "H", 400L, true, 30, 0, 0, 1, "CANLI")

        val sorted = FavoriteLeaguesCodec.sortByFavoriteLeagues(
            items = listOf(m1, m2, m3, m4),
            favoriteLeagues = listOf("Premier League", "Süper Lig"),
            leagueSelector = { it.league },
            matchSelector = { it }
        )

        // Pin index 0 ("Premier League") comes first, with live m4 before pre-match m3;
        // then pin index 1 ("Süper Lig") m2; then unpinned m1.
        assertEquals(listOf("4", "3", "2", "1"), sorted.map { it.id })
    }

    @Test
    fun matchReminderCalculator_computesScheduleAndDueStateCorrectly() {
        val now = 1_700_000_000_000L
        val kickoff = now + 90 * 60_000L
        val remindAt = MatchReminderCalculator.computeRemindAtMillis(kickoff, 30)

        assertEquals(now + 60 * 60_000L, remindAt)
        assertTrue(MatchReminderCalculator.isMatchUpcoming(kickoff, now))
        assertFalse(MatchReminderCalculator.isMatchUpcoming(now - 1_000L, now))
        assertEquals("30 dk önce", MatchReminderCalculator.formatMinutesLabel(30))
        assertEquals("2 saat önce", MatchReminderCalculator.formatMinutesLabel(120))

        val reminder = MatchReminderEntity(
            id = 1L,
            matchId = "m_bjk_ts",
            matchTitle = "Beşiktaş - Trabzonspor",
            league = "Trendyol Süper Lig",
            kickoffEpochMillis = kickoff,
            minutesBeforeKickoff = 30,
            remindAtMillis = remindAt,
            isEnabled = true,
            isTriggered = false,
            note = "İlk 11 kontrolü",
            createdAtMillis = now
        )

        assertFalse(MatchReminderCalculator.isReminderDue(reminder, now))
        assertTrue(MatchReminderCalculator.isReminderDue(reminder, remindAt))
        assertFalse(MatchReminderCalculator.isReminderDue(reminder.copy(isEnabled = false), remindAt + 1_000L))
        assertFalse(MatchReminderCalculator.isReminderDue(reminder.copy(isTriggered = true), remindAt + 1_000L))

        val (title, body) = MatchReminderCalculator.buildNotificationContent(reminder, remindAt)
        assertTrue(title.contains("Beşiktaş - Trabzonspor"))
        assertTrue(body.contains("Trendyol Süper Lig"))
        assertTrue(body.contains("İlk 11 kontrolü"))
        assertTrue(MatchReminderCalculator.notificationIdForMatch("m_bjk_ts") >= 70_000)
    }

    @Test
    fun oddsMovementDetector_detectsSignificant15MinSurgesAndIgnoresStaleOrTinyMoves() {
        val now = 1_700_000_000_000L
        val history = listOf(
            // Sharp drop in last 15m: -18m = 1.72 -> -4m = 1.52 (-11.6%)
            OddsHistoryEntity(1L, "m1", "Bet365", "1", 1.72, now - 18 * 60_000L),
            OddsHistoryEntity(2L, "m1", "Bet365", "1", 1.52, now - 4 * 60_000L),
            // Sharp increase inside last 15m: -10m = 2.10 -> 0m = 2.38 (+13.3%)
            OddsHistoryEntity(3L, "m1", "Bwin", "2", 2.10, now - 10 * 60_000L),
            OddsHistoryEntity(4L, "m1", "Bwin", "2", 2.38, now),
            // Small tick (should NOT trigger): -8m = 3.40 -> 0m = 3.35 (-1.5%)
            OddsHistoryEntity(5L, "m1", "1xBet", "X", 3.40, now - 8 * 60_000L),
            OddsHistoryEntity(6L, "m1", "1xBet", "X", 3.35, now),
            // Stale move (>15m ago, flat since -20m): -40m = 2.00 -> -20m = 1.65 -> -2m = 1.65
            OddsHistoryEntity(7L, "m1", "Bet365", "2.5 Üst", 2.00, now - 40 * 60_000L),
            OddsHistoryEntity(8L, "m1", "Bet365", "2.5 Üst", 1.65, now - 20 * 60_000L),
            OddsHistoryEntity(9L, "m1", "Bet365", "2.5 Üst", 1.65, now - 2 * 60_000L)
        )
        val currentOdds = listOf(
            BookmakerOddsEntity(1L, "m1", "Bet365", "MS", "MS", "1", 1.52, 1.58, 1.72, now),
            BookmakerOddsEntity(2L, "m1", "Bwin", "MS", "MS", "2", 2.38, 2.24, 2.10, now),
            BookmakerOddsEntity(3L, "m1", "1xBet", "MS", "MS", "X", 3.35, 3.40, 3.40, now),
            BookmakerOddsEntity(4L, "m1", "Bet365", "ALT_UST", "2.5", "2.5 Üst", 1.65, 1.65, 2.00, now)
        )

        val summary = OddsMovementDetector.detect15MinMovements(
            matchId = "m1",
            history = history,
            currentOdds = currentOdds,
            nowMillis = now
        )

        assertEquals(2, summary.movementsByKey.size)

        val bet3651 = summary.movementsByKey["Bet365" to "1"]
        assertNotNull(bet3651)
        assertEquals(OddsSurgeDirection.DECREASED, bet3651!!.direction)
        assertEquals(1.72, bet3651.baselineOdds, 0.001)
        assertEquals(1.52, bet3651.currentOdds, 0.001)
        assertTrue(bet3651.changePct < -10.0)

        val bwin2 = summary.movementsByKey["Bwin" to "2"]
        assertNotNull(bwin2)
        assertEquals(OddsSurgeDirection.INCREASED, bwin2!!.direction)
        assertTrue(bwin2.changePct > 12.0)

        assertFalse(summary.movementsByKey.containsKey("1xBet" to "X"))
        assertFalse(summary.movementsByKey.containsKey("Bet365" to "2.5 Üst"))

        assertNotNull(summary.strongestMove)
        assertEquals("Bwin", summary.strongestMove?.bookmaker)
        assertEquals("2", summary.strongestMove?.outcomeKey)
    }

    @Test
    fun quickAnalysisBuilder_summarizesFormH2HAndInjuryContextViaProbabilityEngine() {
        val now = 1_700_000_000_000L
        val home = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Trendyol Süper Lig", leagueRank = 1, played = 14, wins = 11, draws = 2, losses = 1,
            goalsFor = 35, goalsAgainst = 13, points = 35,
            homeGoalsForAvg = 2.50, homeGoalsAgainstAvg = 0.85,
            awayGoalsForAvg = 2.10, awayGoalsAgainstAvg = 1.00,
            xgForAvg = 2.24, xgAgainstAvg = 0.94, possessionAvg = 58.0,
            shotsOnTargetAvg = 6.2, cornersAvg = 6.5, cardsAvg = 2.1,
            kgVarPct = 57, over25Pct = 71, formString = "G-G-B-G-G"
        )
        val away = TeamEntity(
            id = "fb", name = "Fenerbahçe", shortName = "FB",
            league = "Trendyol Süper Lig", leagueRank = 2, played = 14, wins = 10, draws = 3, losses = 1,
            goalsFor = 32, goalsAgainst = 14, points = 33,
            homeGoalsForAvg = 2.30, homeGoalsAgainstAvg = 0.90,
            awayGoalsForAvg = 1.95, awayGoalsAgainstAvg = 1.05,
            xgForAvg = 2.02, xgAgainstAvg = 1.01, possessionAvg = 55.0,
            shotsOnTargetAvg = 5.6, cornersAvg = 5.8, cardsAvg = 2.4,
            kgVarPct = 60, over25Pct = 68, formString = "G-B-G-G-M"
        )
        val match = MatchEntity(
            id = "m_gs_fb", matchCode = "101", league = "Trendyol Süper Lig",
            homeTeamId = "gs", awayTeamId = "fb",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = now + 3_600_000L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val h2h = listOf(
            HistoricalMatchEntity(1L, "Trendyol Süper Lig", "2024-09-21", "fb", "gs", "Fenerbahçe", "Galatasaray", 1, 3, 0, 2, 1.4, 2.1, 10, 6, "2024/25"),
            HistoricalMatchEntity(2L, "Trendyol Süper Lig", "2024-05-19", "gs", "fb", "Galatasaray", "Fenerbahçe", 0, 1, 0, 0, 0.9, 1.3, 9, 8, "2023/24"),
            HistoricalMatchEntity(3L, "Trendyol Süper Lig", "2023-12-24", "fb", "gs", "Fenerbahçe", "Galatasaray", 0, 0, 0, 0, 0.7, 0.8, 8, 7, "2023/24")
        )
        val odds = listOf(
            BookmakerOddsEntity(1L, "m_gs_fb", "Bet365", "MS", "Maç Sonucu", "1", 2.05, 2.10, 2.10, now),
            BookmakerOddsEntity(2L, "m_gs_fb", "Bet365", "MS", "Maç Sonucu", "X", 3.45, 3.40, 3.40, now),
            BookmakerOddsEntity(3L, "m_gs_fb", "Bet365", "MS", "Maç Sonucu", "2", 3.25, 3.20, 3.20, now)
        )
        val stats = MatchStatisticsEntity(
            matchId = "m_gs_fb", homePossessionPct = 56, awayPossessionPct = 44,
            homeShots = 0, awayShots = 0, homeShotsOnTarget = 0, awayShotsOnTarget = 0,
            homeXg = 2.08, awayXg = 1.24, homeBigChances = 0, awayBigChances = 0,
            homeCorners = 0, awayCorners = 0, homeFouls = 0, awayFouls = 0,
            homeYellowCards = 0, awayYellowCards = 0, homeRedCards = 0, awayRedCards = 0,
            homeDangerousAttacks = 0, awayDangerousAttacks = 0,
            refereeName = "Halil Umut Meler", refereeAvgCards = 5.2,
            stadiumName = "RAMS Park", weatherSummary = "14°C", updatedAtMillis = now
        )
        val baseInput = ProbabilityEngineInput(
            match = match,
            homeTeam = home,
            awayTeam = away,
            h2hMatches = h2h,
            bookmakerOdds = odds,
            matchStats = stats
        )

        val baseline = QuickAnalysisBuilder.build(baseInput)
        assertEquals("G-G-B-G-G", baseline.homeForm.formString)
        assertEquals("G-B-G-G-M", baseline.awayForm.formString)
        assertEquals(3, baseline.h2h.totalMatches)
        assertEquals(1, baseline.h2h.homeWins)
        assertEquals(1, baseline.h2h.draws)
        assertEquals(1, baseline.h2h.awayWins)
        assertFalse(baseline.injury.hasUserContext)
        assertEquals("Sakatlık Kaydı Yok", baseline.injury.statusLabel)
        assertTrue(baseline.injury.detailLine.contains("Halil Umut Meler"))

        val withNote = QuickAnalysisBuilder.build(baseInput, missingPlayersNote = "As stoper sakat")
        assertTrue(withNote.injury.hasUserContext)
        assertEquals("Kadro Notu Aktif", withNote.injury.statusLabel)
        assertEquals("As stoper sakat", withNote.injury.headline)
        assertTrue(withNote.assessment.dataCompletenessPct > baseline.assessment.dataCompletenessPct)
    }

    @Test
    fun userPerformanceCalculator_computesPercentageMetricsBreakdownsAndScoreEvaluation() {
        val now = 1_700_000_000_000L
        val entries = listOf(
            SavedAnalysisEntity(
                id = 1L, matchId = "m1", matchTitle = "GS - FB", league = "Trendyol Süper Lig",
                marketCategory = "MS", marketTitle = "Maç Sonucu (1-X-2)", outcomeKey = "1",
                bookmaker = "Bet365", odds = 1.80, fairOdds = 1.65, modelProbabilityPct = 60.0,
                expectedValuePct = 8.0, kellyStakePct = 2.0, recommendation = "Yüksek Değer",
                notes = "", savedAtMillis = now - 40_000L,
                resultStatus = PredictionResultStatus.WON, settledScore = "2-1", settledAtMillis = now - 30_000L
            ),
            SavedAnalysisEntity(
                id = 2L, matchId = "m2", matchTitle = "ARS - LIV", league = "Premier League",
                marketCategory = "ALT_UST", marketTitle = "Toplam Gol 2.5 Alt/Üst", outcomeKey = "2.5 Üst",
                bookmaker = "Bet365", odds = 1.70, fairOdds = 1.60, modelProbabilityPct = 62.5,
                expectedValuePct = 6.2, kellyStakePct = 1.8, recommendation = "Güçlü",
                notes = "", savedAtMillis = now - 35_000L,
                resultStatus = PredictionResultStatus.LOST, settledScore = "1-1", settledAtMillis = now - 20_000L
            ),
            SavedAnalysisEntity(
                id = 3L, matchId = "m3", matchTitle = "BJK - TS", league = "Trendyol Süper Lig",
                marketCategory = "KG", marketTitle = "Karşılıklı Gol (KG)", outcomeKey = "KG Var",
                bookmaker = "Bet365", odds = 2.00, fairOdds = 1.80, modelProbabilityPct = 55.5,
                expectedValuePct = 11.0, kellyStakePct = 2.5, recommendation = "Yüksek Değer",
                notes = "", savedAtMillis = now - 25_000L,
                resultStatus = PredictionResultStatus.WON, settledScore = "2-1", settledAtMillis = now - 10_000L
            ),
            SavedAnalysisEntity(
                id = 4L, matchId = "m4", matchTitle = "RMA - BAR", league = "La Liga",
                marketCategory = "MS", marketTitle = "Maç Sonucu (1-X-2)", outcomeKey = "1",
                bookmaker = "Bet365", odds = 2.15, fairOdds = 2.10, modelProbabilityPct = 47.6,
                expectedValuePct = 2.3, kellyStakePct = 1.0, recommendation = "Dengeli",
                notes = "", savedAtMillis = now - 5_000L,
                resultStatus = PredictionResultStatus.PENDING
            )
        )

        val summary = UserPerformanceCalculator.compute(entries)
        assertEquals(4, summary.totalCount)
        assertEquals(3, summary.decidedCount)
        assertEquals(2, summary.wonCount)
        assertEquals(1, summary.lostCount)
        assertEquals(1, summary.pendingCount)
        assertEquals(66.7, summary.winRatePct, 0.1)
        assertEquals(33.3, summary.lossRatePct, 0.1)
        // Total return = 1.80 + 2.00 = 3.80 on 3 units -> +0.80 net -> +26.7% ROI
        assertEquals(26.7, summary.roiPct, 0.1)
        assertEquals("1G", summary.currentStreakLabel)
        assertEquals(3, summary.cumulativeTrend.size)
        assertEquals(100.0, summary.cumulativeTrend[0].cumulativeWinRatePct, 0.1)
        assertEquals(50.0, summary.cumulativeTrend[1].cumulativeWinRatePct, 0.1)
        assertEquals(66.7, summary.cumulativeTrend[2].cumulativeWinRatePct, 0.1)
        assertEquals(2, summary.leagueBreakdown.size)
        assertEquals(100.0, summary.leagueBreakdown.first { it.leagueName == "Trendyol Süper Lig" }.winRatePct, 0.1)

        // Score evaluation checks
        assertEquals(
            PredictionResultStatus.WON,
            UserPerformanceCalculator.evaluateOutcomeFromScore("MS", "Maç Sonucu", "1", 2, 1)
        )
        assertEquals(
            PredictionResultStatus.LOST,
            UserPerformanceCalculator.evaluateOutcomeFromScore("ALT_UST", "2.5 Alt/Üst", "2.5 Üst", 1, 1)
        )
        assertEquals(
            PredictionResultStatus.WON,
            UserPerformanceCalculator.evaluateOutcomeFromScore("KG", "KG", "KG Var", 1, 1)
        )
        assertEquals(
            PredictionResultStatus.WON,
            UserPerformanceCalculator.evaluateOutcomeFromScore("CIFTE_SANS", "Çifte Şans", "1X", 0, 0)
        )
    }

    @Test
    fun apiFootballMapper_mapsFixtureStandingsLineupsInjuriesPredictionOddsAndHeaders() {
        val now = 1_700_000_000_000L
        val fixtureDto = ApiFixtureResponseDto(
            fixture = ApiFixtureMetaDto(
                id = 123456,
                referee = "Halil Umut Meler",
                date = "2025-11-20T17:00:00+00:00",
                timestamp = 1_763_658_000L,
                venue = ApiVenueDto(id = 10, name = "RAMS Park", city = "İstanbul"),
                status = ApiFixtureStatusDto(longName = "Second Half", shortCode = "2H", elapsed = 64)
            ),
            league = ApiFixtureLeagueDto(
                id = 203,
                name = "Süper Lig",
                country = "Turkey",
                season = 2025,
                round = "Regular Season - 13"
            ),
            teams = ApiFixtureTeamsDto(
                home = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray", winner = true),
                away = ApiFixtureTeamSideDto(id = 611, name = "Fenerbahçe", winner = false)
            ),
            goals = ApiScorePairDto(home = 2, away = 1),
            score = ApiScoreBreakdownDto(
                halftime = ApiScorePairDto(home = 1, away = 0),
                fulltime = ApiScorePairDto(home = null, away = null)
            )
        )

        val match = ApiFootballMapper.mapFixtureToMatch(fixtureDto, existingWatchlisted = true)
        assertNotNull(match)
        assertEquals("123456", match!!.id)
        assertTrue(match.isLive)
        assertEquals(64, match.minute)
        assertEquals("CANLI", match.statusLabel)
        assertEquals("Halil Umut Meler", match.refereeName)
        assertEquals("RAMS Park", match.venueName)
        assertEquals("Turkey", match.country)
        assertEquals(1_763_658_000_000L, match.kickoffEpochMillis)
        assertTrue(match.isWatchlisted)

        val standingWrapper = ApiStandingWrapperDto(
            league = ApiStandingLeagueDto(
                id = 203,
                name = "Süper Lig",
                country = "Turkey",
                season = 2025,
                standings = listOf(
                    listOf(
                        ApiStandingRowDto(
                            rank = 1,
                            team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
                            points = 34,
                            goalsDiff = 20,
                            form = "WWDWL",
                            all = ApiStandingRecordDto(12, 11, 1, 0, ApiStandingGoalsDto(30, 10)),
                            home = ApiStandingRecordDto(6, 6, 0, 0, ApiStandingGoalsDto(18, 4)),
                            away = ApiStandingRecordDto(6, 5, 1, 0, ApiStandingGoalsDto(12, 6))
                        )
                    )
                )
            )
        )
        val mappedTeams = ApiFootballMapper.mapStandingsToTeams(standingWrapper)
        assertEquals(1, mappedTeams.size)
        val gsTeam = mappedTeams.first()
        assertEquals("645", gsTeam.id)
        assertEquals("G-G-B-G-M", gsTeam.formString)
        assertEquals(34, gsTeam.points)
        assertEquals(1, gsTeam.leagueRank)
        assertEquals(3.0, gsTeam.homeGoalsForAvg, 0.01)
        assertEquals(1.0, gsTeam.awayGoalsAgainstAvg, 0.01)

        val lineupDtos = listOf(
            ApiLineupResponseDto(
                team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
                coach = ApiCoachDto(id = 9, name = "Okan Buruk"),
                formation = "4-2-3-1",
                startXI = listOf(
                    ApiLineupPlayerWrapperDto(ApiLineupPlayerDto(1, "F. Muslera", 1, "G")),
                    ApiLineupPlayerWrapperDto(ApiLineupPlayerDto(2, "M. Icardi", 9, "F"))
                ),
                substitutes = listOf(
                    ApiLineupPlayerWrapperDto(ApiLineupPlayerDto(3, "K. Aktürkoğlu", 7, "M"))
                )
            )
        )
        val mappedLineups = ApiFootballMapper.mapLineups(match, lineupDtos, now)
        assertEquals(1, mappedLineups.size)
        assertTrue(mappedLineups.first().isHome)
        assertEquals("4-2-3-1", mappedLineups.first().formation)
        assertTrue(mappedLineups.first().startXiSerialized.contains("M. Icardi"))

        val injuryDtos = listOf(
            ApiInjuryResponseDto(
                player = ApiInjuryPlayerDto(id = 55, name = "L. Torreira", type = "Missing Fixture", reason = "Suspended"),
                team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
                fixture = ApiInjuryFixtureDto(id = 123456, date = "2025-11-20T17:00:00+00:00")
            )
        )
        val mappedInjuries = ApiFootballMapper.mapInjuries("123456", injuryDtos, now)
        assertEquals(1, mappedInjuries.size)
        assertEquals("L. Torreira", mappedInjuries.first().playerName)
        assertEquals("Suspended", mappedInjuries.first().reason)

        val predDto = ApiPredictionResponseDto(
            predictions = ApiPredictionDetailDto(
                winner = ApiPredictionWinnerDto(id = 645, name = "Galatasaray", comment = "Win or draw"),
                winOrDraw = true,
                underOver = "+1.5",
                goals = ApiPredictionGoalsDto(home = "-2.5", away = "-1.5"),
                advice = "Combo Double chance : Galatasaray or draw and +1.5 goals",
                percent = ApiPredictionPercentDto(home = "50%", draw = "30%", away = "20%")
            ),
            comparison = ApiPredictionComparisonDto(
                form = ApiComparisonPairDto("65%", "35%"),
                att = ApiComparisonPairDto("60%", "40%"),
                def = ApiComparisonPairDto("55%", "45%")
            )
        )
        val mappedPrediction = ApiFootballMapper.mapPrediction("123456", predDto, now)
        assertNotNull(mappedPrediction)
        assertEquals("Galatasaray", mappedPrediction!!.winnerTeamName)
        assertEquals("50%", mappedPrediction.homeWinPct)

        val preOddsDto = ApiOddsResponseDto(
            fixture = ApiOddsFixtureRefDto(123456),
            bookmakers = listOf(
                ApiBookmakerDto(
                    id = 8,
                    name = "Bet365",
                    bets = listOf(
                        ApiBetDto(
                            id = 1,
                            name = "Match Winner",
                            values = listOf(
                                ApiBetValueDto("Home", "1.95"),
                                ApiBetValueDto("Draw", "3.50"),
                                ApiBetValueDto("Away", "3.80")
                            )
                        ),
                        ApiBetDto(
                            id = 5,
                            name = "Goals Over/Under",
                            values = listOf(
                                ApiBetValueDto("Over 2.5", "1.75"),
                                ApiBetValueDto("Under 2.5", "2.05")
                            )
                        ),
                        ApiBetDto(
                            id = 8,
                            name = "Both Teams Score",
                            values = listOf(
                                ApiBetValueDto("Yes", "1.66"),
                                ApiBetValueDto("No", "2.10")
                            )
                        )
                    )
                )
            )
        )
        val mappedPreOdds = ApiFootballMapper.mapPreMatchOdds(preOddsDto, emptyList(), now)
        assertEquals(7, mappedPreOdds.size)
        assertTrue(mappedPreOdds.any { it.bookmaker == "Bet365" && it.marketCategory == "MS" && it.outcomeKey == "1" && it.odds == 1.95 })
        assertTrue(mappedPreOdds.any { it.marketCategory == "ALT_UST" && it.outcomeKey == "2.5 Üst" && it.odds == 1.75 })
        assertTrue(mappedPreOdds.any { it.marketCategory == "KG" && it.outcomeKey == "KG Var" && it.odds == 1.66 })

        val liveOddsDto = ApiLiveOddsResponseDto(
            fixture = ApiOddsFixtureRefDto(123456),
            odds = listOf(
                ApiLiveBetDto(
                    id = 1,
                    name = "1x2",
                    values = listOf(
                        ApiLiveBetValueDto(value = "Home", odd = "1.45", suspended = false),
                        ApiLiveBetValueDto(value = "Away", odd = "6.50", suspended = true)
                    )
                )
            )
        )
        val mappedLiveOdds = ApiFootballMapper.mapLiveOdds(liveOddsDto, mappedPreOdds, now)
        assertEquals(1, mappedLiveOdds.size)
        assertEquals("API-Football Canlı", mappedLiveOdds.first().bookmaker)
        assertEquals(1.45, mappedLiveOdds.first().odds, 0.001)

        val headers = Headers.Builder()
            .add("x-ratelimit-requests-remaining", "94")
            .add("x-ratelimit-requests-limit", "100")
            .build()
        val rateLimit = ApiFootballMapper.extractRateLimit(headers)
        assertEquals(94, rateLimit.remaining)
        assertEquals(100, rateLimit.limit)

        val mapErrors = ApiFootballMapper.extractErrors(mapOf("plan" to "Current plan restriction"))
        val listErrors = ApiFootballMapper.extractErrors(listOf("Missing token"))
        val strErrors = ApiFootballMapper.extractErrors("Rate limit exceeded")
        assertEquals(listOf("plan: Current plan restriction"), mapErrors)
        assertEquals(listOf("Missing token"), listErrors)
        assertEquals(listOf("Rate limit exceeded"), strErrors)
    }

    @Test
    fun dataMapper_parsesRawApiFootballJsonAndBridgesPredictionEngineDifferences() {
        val rawFixturesJson = """
            {
              "get": "fixtures",
              "errors": [],
              "results": 1,
              "response": [
                {
                  "fixture": {
                    "id": 998877,
                    "referee": "Atilla Karaoğlan",
                    "date": "2025-12-10T18:00:00Z",
                    "timestamp": null,
                    "venue": { "id": 5, "name": "Tüpraş Stadyumu", "city": "İstanbul" },
                    "status": { "long": "Not Started", "short": "NS", "elapsed": null }
                  },
                  "league": {
                    "id": 203,
                    "name": "Süper Lig",
                    "country": "Turkey",
                    "season": 2025,
                    "round": "Regular Season - 15"
                  },
                  "teams": {
                    "home": { "id": 549, "name": "Beşiktaş" },
                    "away": { "id": 3563, "name": "Samsunspor" }
                  },
                  "goals": { "home": null, "away": null }
                }
              ]
            }
        """.trimIndent()

        val fixturesResult = DataMapper.mapFixturesJson(rawFixturesJson)
        assertTrue(fixturesResult.isSuccess)
        assertEquals(1, fixturesResult.data.size)
        val match = fixturesResult.data.first()
        assertEquals("998877", match.id)
        assertTrue("ISO-8601 fallback should parse kickoffMillis > 0", match.kickoffEpochMillis > 0L)
        assertEquals("MAÇ ÖNCESİ", match.statusLabel)
        assertFalse(match.isLive)

        val rawStatsJson = """
            {
              "errors": [],
              "results": 2,
              "response": [
                {
                  "team": { "id": 549, "name": "Beşiktaş" },
                  "statistics": [
                    { "type": "Ball Possession", "value": "59%" },
                    { "type": "Total Shots", "value": 15 },
                    { "type": "Shots on Goal", "value": 6 },
                    { "type": "Expected Goals", "value": "1.84" },
                    { "type": "Corner Kicks", "value": 7 },
                    { "type": "Yellow Cards", "value": null }
                  ]
                },
                {
                  "team": { "id": 3563, "name": "Samsunspor" },
                  "statistics": [
                    { "type": "Ball Possession", "value": "41%" },
                    { "type": "Total Shots", "value": 8 },
                    { "type": "Shots on Goal", "value": 3 },
                    { "type": "expected_goals", "value": 0.92 },
                    { "type": "Corner Kicks", "value": 3 },
                    { "type": "Yellow Cards", "value": 3 }
                  ]
                }
              ]
            }
        """.trimIndent()

        val statsResult = DataMapper.mapFixtureStatisticsJson(match, rawStatsJson)
        assertTrue(statsResult.isSuccess)
        val parsedStats = statsResult.data
        assertNotNull(parsedStats)
        assertEquals(59, parsedStats!!.homePossessionPct)
        assertEquals(1.84, parsedStats.homeXg, 0.01)
        assertEquals(0.92, parsedStats.awayXg, 0.01)
        assertEquals(0, parsedStats.homeYellowCards)
        assertEquals(3, parsedStats.awayYellowCards)

        // Verify non-destructive TeamEntity merge across /teams and /standings
        val rawTeamsJson = """
            {
              "errors": [],
              "results": 1,
              "response": [
                {
                  "team": { "id": 549, "name": "Beşiktaş", "code": "BES", "country": "Turkey", "founded": 1903 },
                  "venue": { "name": "Tüpraş Stadyumu", "city": "İstanbul" }
                }
              ]
            }
        """.trimIndent()
        val teamInfo = DataMapper.mapTeamInfosJson(rawTeamsJson, leagueName = "Süper Lig", leagueId = 203, season = 2025).data.first()
        val standingStub = TeamEntity(
            id = "549", name = "Beşiktaş", shortName = "BEŞ", league = "Süper Lig",
            leagueRank = 3, played = 12, wins = 7, draws = 3, losses = 2,
            goalsFor = 22, goalsAgainst = 11, points = 24,
            homeGoalsForAvg = 2.1, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 1.5, awayGoalsAgainstAvg = 1.1,
            xgForAvg = 1.83, xgAgainstAvg = 0.92,
            possessionAvg = 0.0, shotsOnTargetAvg = 0.0, cornersAvg = 0.0, cardsAvg = 0.0,
            kgVarPct = 0, over25Pct = 0, formString = "G-B-G-M-G"
        )
        val mergedTeam = DataMapper.mergeTeamEntity(teamInfo, standingStub)
        assertEquals("Tüpraş Stadyumu", mergedTeam.venueName)
        assertEquals(1903, mergedTeam.founded)
        assertEquals("BES", mergedTeam.shortName)
        assertEquals(24, mergedTeam.points)

        // Verify ProbabilityEngine works cleanly when standings are absent by deriving recent fixture metrics + ApiPrediction
        val recentHome = listOf(
            HistoricalMatchEntity(1L, "Süper Lig", "2025-11-28", "549", "901", "Beşiktaş", "X", 3, 1, 1, 0, 0.0, 0.0, 0, 0, "2025"),
            HistoricalMatchEntity(2L, "Süper Lig", "2025-11-21", "902", "549", "Y", "Beşiktaş", 1, 2, 0, 1, 0.0, 0.0, 0, 0, "2025")
        )
        val enrichedHome = DataMapper.enrichTeamFromHistoricalMatches(
            mergedTeam.copy(played = 0, homeGoalsForAvg = 0.0, xgForAvg = 0.0, formString = ""),
            recentHome
        )
        assertEquals(2, enrichedHome.played)
        assertEquals(100, enrichedHome.kgVarPct)
        assertEquals(100, enrichedHome.over25Pct)
        assertEquals("G-G", enrichedHome.formString)
        assertTrue(enrichedHome.homeGoalsForAvg > 2.5)

        val apiPred = ApiPredictionEntity(
            matchId = match.id,
            winnerTeamName = "Beşiktaş",
            winnerComment = "Home",
            winOrDraw = true,
            underOverAdvice = "+1.5",
            goalsHomeAdvice = "2",
            goalsAwayAdvice = "1",
            adviceText = "Home or draw",
            homeWinPct = "60%",
            drawPct = "25%",
            awayWinPct = "15%",
            formHomePct = "70%",
            formAwayPct = "30%",
            attackHomePct = "65%",
            attackAwayPct = "35%",
            defenseHomePct = "60%",
            defenseAwayPct = "40%",
            updatedAtMillis = 0L
        )
        val assessment = ProbabilityEngine().evaluate(
            ProbabilityEngineInput(
                match = match,
                homeTeam = null, // standings absent -> derived dynamically from recentHomeMatches + ApiPrediction
                awayTeam = null,
                recentHomeMatches = recentHome,
                apiPrediction = apiPred,
                injuries = listOf(
                    MatchInjuryEntity(matchId = match.id, teamId = "3563", teamName = "Samsunspor", playerName = "Player A", reason = "Injury", type = "Missing Fixture", fixtureDate = "2025-12-10", updatedAtMillis = 0L)
                )
            )
        )
        assertTrue(
            "Home win prob should reflect recent fixtures + ApiPrediction + away injury",
            assessment.analyticalModel.homeWinProbPct > assessment.analyticalModel.awayWinProbPct
        )

        // Verify /teams/statistics JSON object response & card average computation
        val rawTeamStatsJson = """
            {
              "errors": [],
              "results": 1,
              "response": {
                "league": { "id": 203, "name": "Süper Lig", "country": "Turkey", "season": 2025 },
                "team": { "id": 549, "name": "Beşiktaş" },
                "form": "WWDWL",
                "fixtures": { "played": { "home": 5, "away": 5, "total": 10 }, "wins": { "total": 6 }, "draws": { "total": 2 }, "loses": { "total": 2 } },
                "goals": {
                  "for": { "total": { "total": 18 }, "average": { "home": "2.2", "away": "1.4", "total": "1.8" } },
                  "against": { "total": { "total": 9 }, "average": { "home": "0.8", "away": "1.0", "total": "0.9" } }
                },
                "cards": {
                  "yellow": { "0-15": { "total": 4 }, "76-90": { "total": 16 } },
                  "red": { "76-90": { "total": 1 } }
                }
              }
            }
        """.trimIndent()
        val teamStatsResult = DataMapper.mapTeamStatisticsJson(rawTeamStatsJson, existingTeam = mergedTeam)
        assertTrue(teamStatsResult.isSuccess)
        val mappedStatsTeam = requireNotNull(teamStatsResult.data)
        assertEquals(2.1, mappedStatsTeam.cardsAvg, 0.01)
        assertEquals("G-G-B-G-M", mappedStatsTeam.formString)

        // Verify half-time O/U market does not overwrite full-time 2.5 Over odds
        val rawOddsJson = """
            {
              "errors": [],
              "results": 1,
              "response": [
                {
                  "fixture": { "id": 998877 },
                  "bookmakers": [
                    {
                      "id": 8,
                      "name": "Bet365",
                      "bets": [
                        {
                          "id": 6,
                          "name": "Goals Over/Under First Half",
                          "values": [{ "value": "Over 1.5", "odd": "2.75" }]
                        },
                        {
                          "id": 5,
                          "name": "Goals Over/Under",
                          "values": [
                            { "value": "Over 1.5", "odd": "1.28" },
                            { "value": "Over 2.5", "odd": "1.85" }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val oddsResult = DataMapper.mapPreMatchOddsJson(rawOddsJson)
        assertTrue(oddsResult.isSuccess)
        val over15 = oddsResult.data.firstOrNull { it.outcomeKey == "1.5 Üst" }
        assertNotNull(over15)
        assertEquals(1.28, over15!!.odds, 0.001)
    }

    @Test
    fun uiStateResolver_handlesLoadingEmptyErrorAndReadyTransitions() {
        val initialLoading = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = false,
            syncStatus = SyncFeedStatus.Syncing,
            rawMatchCount = 0,
            filteredMatchCount = 0,
            apiLastError = ""
        )
        assertTrue(initialLoading is ApiResourceState.Loading)
        assertEquals("Yükleniyor...", (initialLoading as ApiResourceState.Loading).message)

        val retryWhileEmpty = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = true,
            syncStatus = SyncFeedStatus.Syncing,
            rawMatchCount = 0,
            filteredMatchCount = 0,
            apiLastError = ""
        )
        assertTrue(retryWhileEmpty is ApiResourceState.Loading)

        val emptyLive = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = true,
            syncStatus = SyncFeedStatus.RemoteLive(eventsCount = 0, timestampMillis = 1_700_000_000_000L),
            rawMatchCount = 0,
            filteredMatchCount = 0,
            apiLastError = ""
        )
        assertTrue(emptyLive is ApiResourceState.Empty)
        assertEquals("Veri bulunamadı", (emptyLive as ApiResourceState.Empty).message)

        val unavailableError = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = true,
            syncStatus = SyncFeedStatus.Unavailable("API kotası doldu", timestampMillis = 1_700_000_000_000L),
            rawMatchCount = 0,
            filteredMatchCount = 0,
            apiLastError = "API kotası doldu"
        )
        assertTrue(unavailableError is ApiResourceState.Error)
        assertEquals("API kotası doldu", (unavailableError as ApiResourceState.Error).message)

        val readyLive = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = true,
            syncStatus = SyncFeedStatus.Syncing,
            rawMatchCount = 5,
            filteredMatchCount = 5,
            apiLastError = ""
        )
        assertEquals(ApiResourceState.Ready, readyLive)

        val dbLoading = UiStateResolver.resolveDatabaseResourceState(
            initialSyncDone = false,
            isSyncing = true,
            teamCount = 0,
            historicalCount = 0,
            errorMessage = null
        )
        assertTrue(dbLoading is ApiResourceState.Loading)

        val dbEmpty = UiStateResolver.resolveDatabaseResourceState(
            initialSyncDone = true,
            isSyncing = false,
            teamCount = 0,
            historicalCount = 0,
            errorMessage = null
        )
        assertTrue(dbEmpty is ApiResourceState.Empty)
        assertEquals("Veri bulunamadı", (dbEmpty as ApiResourceState.Empty).message)
    }

    @Test
    fun valueBetAnalyzer_identifiesPositiveEvValueBetsAcrossBookmakersAndExcludesLowEv() {
        val home = TeamEntity(
            id = "gs", name = "Galatasaray", shortName = "GS",
            league = "Süper Lig", leagueRank = 1, played = 14, wins = 11, draws = 2, losses = 1,
            goalsFor = 35, goalsAgainst = 13, points = 35,
            homeGoalsForAvg = 2.6, homeGoalsAgainstAvg = 0.8,
            awayGoalsForAvg = 2.2, awayGoalsAgainstAvg = 1.0,
            xgForAvg = 2.4, xgAgainstAvg = 0.9,
            possessionAvg = 61.0, shotsOnTargetAvg = 6.5, cornersAvg = 6.8, cardsAvg = 2.1,
            kgVarPct = 64, over25Pct = 79, formString = "G-G-G-B-G"
        )
        val away = TeamEntity(
            id = "ts", name = "Trabzonspor", shortName = "TS",
            league = "Süper Lig", leagueRank = 5, played = 14, wins = 6, draws = 4, losses = 4,
            goalsFor = 21, goalsAgainst = 18, points = 22,
            homeGoalsForAvg = 1.8, homeGoalsAgainstAvg = 1.0,
            awayGoalsForAvg = 1.2, awayGoalsAgainstAvg = 1.5,
            xgForAvg = 1.5, xgAgainstAvg = 1.3,
            possessionAvg = 52.0, shotsOnTargetAvg = 4.7, cornersAvg = 5.2, cardsAvg = 2.8,
            kgVarPct = 71, over25Pct = 57, formString = "B-G-M-G-B"
        )
        val match = MatchEntity(
            id = "m_vb", matchCode = "101", league = "Süper Lig",
            homeTeamId = "gs", awayTeamId = "ts",
            homeTeamName = "Galatasaray", awayTeamName = "Trabzonspor",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val odds = listOf(
            // Bet365 offers fair/tight 1.30 on "1" (implied 76.9% -> negative EV), while 1xBet offers mispriced 2.20 (value bet!)
            BookmakerOddsEntity(1L, "m_vb", "Bet365", "MS", "Maç Sonucu", "1", 1.30, 1.30, 1.30, 0L),
            BookmakerOddsEntity(2L, "m_vb", "1xBet", "MS", "Maç Sonucu", "1", 2.20, 2.10, 2.05, 0L),
            BookmakerOddsEntity(3L, "m_vb", "Bet365", "MS", "Maç Sonucu", "X", 3.10, 3.10, 3.10, 0L),
            BookmakerOddsEntity(4L, "m_vb", "Bet365", "MS", "Maç Sonucu", "2", 2.40, 2.40, 2.40, 0L)
        )

        val model = PoissonAnalyticsEngine.analyzeMatch(match, home, away, emptyList(), odds)
        val report = ValueBetAnalyzer.analyzeMatchValueBets(match, model, odds)

        assertTrue(report.hasValueBet)
        assertNotNull(report.bestValueBet)
        val best = report.bestValueBet!!
        assertEquals("1xBet", best.bookmaker)
        assertEquals("1", best.outcomeKey)
        assertEquals("Değerli", best.tagLabel)
        assertTrue(best.expectedValuePct >= ValueBetAnalyzer.DEFAULT_MIN_EV_PCT)
        assertTrue(best.statisticalProbabilityPct > best.impliedProbabilityPct)
        assertEquals(45.5, best.impliedProbabilityPct, 0.2)
        assertTrue(best.fairOdds < best.bookmakerOdds)
        assertTrue(report.valueBetByOddKey.containsKey("1xBet" to "1"))
        assertFalse(report.valueBetByOddKey.containsKey("Bet365" to "1"))
        assertFalse(report.valueBetByOddKey.containsKey("Bet365" to "2"))
    }

    @Test
    fun matchSearchFilter_filtersByTeamOrLeagueWithTurkishNormalization() {
        val gsFb = MatchEntity(
            id = "m1", matchCode = "204", league = "Trendyol Süper Lig",
            homeTeamId = "gs", awayTeamId = "fb",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = 0L, isLive = true, minute = 32,
            homeScore = 1, awayScore = 0, mbs = 1, statusLabel = "CANLI"
        )
        val bjkTs = MatchEntity(
            id = "m2", matchCode = "205", league = "Trendyol Süper Lig",
            homeTeamId = "bjk", awayTeamId = "ts",
            homeTeamName = "Beşiktaş", awayTeamName = "Trabzonspor",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val arsLiv = MatchEntity(
            id = "m3", matchCode = "310", league = "Premier League",
            homeTeamId = "ars", awayTeamId = "liv",
            homeTeamName = "Arsenal", awayTeamName = "Liverpool",
            kickoffEpochMillis = 0L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )

        assertTrue(MatchSearchFilter.matches(gsFb, "Türkiye", ""))
        assertTrue(MatchSearchFilter.matches(bjkTs, "Türkiye", "besiktas"))
        assertTrue(MatchSearchFilter.matches(gsFb, "Türkiye", "fenerbahce"))
        assertTrue(MatchSearchFilter.matches(gsFb, "Türkiye", "super lig"))
        assertTrue(MatchSearchFilter.matches(bjkTs, "Türkiye", "trabzon super"))
        assertTrue(MatchSearchFilter.matches(arsLiv, "İngiltere", "premier"))
        assertFalse(MatchSearchFilter.matches(arsLiv, "İngiltere", "super lig"))
        assertFalse(MatchSearchFilter.matches(bjkTs, "Türkiye", "fenerbahce"))
    }

    @Test
    fun dataMapperAndStandingsProcessor_mapFullStandingsAndSupportInteractiveSortingScopesAndSearch() {
        val rawStandingsJson = """
            {
              "errors": [],
              "results": 1,
              "response": [
                {
                  "league": {
                    "id": 203,
                    "name": "Süper Lig",
                    "country": "Turkey",
                    "season": 2024,
                    "standings": [
                      [
                        {
                          "rank": 1,
                          "team": { "id": 645, "name": "Galatasaray", "logo": "https://example.com/gs.png" },
                          "points": 38,
                          "goalsDiff": 22,
                          "group": "Süper Lig",
                          "form": "WWDWW",
                          "status": "same",
                          "description": "Promotion - Champions League (Group Stage)",
                          "all": { "played": 14, "win": 12, "draw": 2, "lose": 0, "goals": { "for": 35, "against": 13 } },
                          "home": { "played": 7, "win": 6, "draw": 1, "lose": 0, "goals": { "for": 20, "against": 6 } },
                          "away": { "played": 7, "win": 6, "draw": 1, "lose": 0, "goals": { "for": 15, "against": 7 } }
                        },
                        {
                          "rank": 2,
                          "team": { "id": 611, "name": "Fenerbahçe", "logo": "https://example.com/fb.png" },
                          "points": 35,
                          "goalsDiff": 24,
                          "group": "Süper Lig",
                          "form": "WWWLW",
                          "status": "up",
                          "description": "Promotion - Champions League (Qualification)",
                          "all": { "played": 14, "win": 11, "draw": 2, "lose": 1, "goals": { "for": 36, "against": 12 } },
                          "home": { "played": 7, "win": 7, "draw": 0, "lose": 0, "goals": { "for": 21, "against": 4 } },
                          "away": { "played": 7, "win": 4, "draw": 2, "lose": 1, "goals": { "for": 15, "against": 8 } }
                        },
                        {
                          "rank": 18,
                          "team": { "id": 999, "name": "Adana Demirspor", "logo": "" },
                          "points": 5,
                          "goalsDiff": -21,
                          "group": "Süper Lig",
                          "form": "LLLLD",
                          "status": "down",
                          "description": "Relegation - 1. Lig",
                          "all": { "played": 14, "win": 1, "draw": 2, "lose": 11, "goals": { "for": 10, "against": 31 } },
                          "home": { "played": 7, "win": 1, "draw": 1, "lose": 5, "goals": { "for": 6, "against": 14 } },
                          "away": { "played": 7, "win": 0, "draw": 1, "lose": 6, "goals": { "for": 4, "against": 17 } }
                        }
                      ]
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val mapped = DataMapper.mapStandingEntriesJson(rawStandingsJson, nowMillis = 1_700_000_000_000L)
        assertTrue(mapped.isSuccess)
        assertEquals(3, mapped.data.size)

        val overall = StandingsTableProcessor.buildTable(
            entries = mapped.data,
            fallbackTeams = emptyList(),
            scope = StandingsScope.OVERALL,
            selectedGroup = null,
            sortColumn = StandingsSortColumn.RANK,
            sortAscending = true,
            searchQuery = ""
        )
        assertTrue(overall.supportsHomeAwaySplit)
        assertEquals("Galatasaray", overall.rows.first().teamName)
        assertEquals(StandingZoneType.CHAMPIONS_PROMOTION, overall.rows[0].zoneType)
        assertEquals(StandingZoneType.RELEGATION, overall.rows[2].zoneType)
        assertEquals("Galatasaray", overall.kpi.leaderName)
        assertEquals("Fenerbahçe", overall.kpi.topScorerName)
        assertEquals("Fenerbahçe", overall.kpi.bestDefenseName)

        // Home scope puts Fenerbahçe (7W 0D = 21 pts) above Galatasaray (6W 1D = 19 pts)
        val homeScope = StandingsTableProcessor.buildTable(
            entries = mapped.data,
            fallbackTeams = emptyList(),
            scope = StandingsScope.HOME,
            selectedGroup = null,
            sortColumn = StandingsSortColumn.RANK,
            sortAscending = true,
            searchQuery = ""
        )
        assertEquals("Fenerbahçe", homeScope.rows.first().teamName)
        assertEquals(21, homeScope.rows.first().points)
        assertEquals(19, homeScope.rows[1].points)

        // Sort by goal diff descending puts Fenerbahçe (+24) ahead of Galatasaray (+22)
        val sortedByGd = StandingsTableProcessor.buildTable(
            entries = mapped.data,
            fallbackTeams = emptyList(),
            scope = StandingsScope.OVERALL,
            selectedGroup = null,
            sortColumn = StandingsSortColumn.GOAL_DIFF,
            sortAscending = false,
            searchQuery = ""
        )
        assertEquals("Fenerbahçe", sortedByGd.rows.first().teamName)

        // Turkish diacritic-normalized team search
        val searched = StandingsTableProcessor.buildTable(
            entries = mapped.data,
            fallbackTeams = emptyList(),
            scope = StandingsScope.OVERALL,
            selectedGroup = null,
            sortColumn = StandingsSortColumn.RANK,
            sortAscending = true,
            searchQuery = "fenerbahce"
        )
        assertEquals(1, searched.rows.size)
        assertEquals("Fenerbahçe", searched.rows.first().teamName)
    }

    @Test
    fun matchDayCalendarProcessor_groupsByDateComputesH2HPerspectiveAndFiltersProperly() {
        // 2026-12-02 12:00:00 Europe/Istanbul (UTC+3) = 2026-12-02T09:00:00Z
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Istanbul")).apply {
            set(2026, java.util.Calendar.DECEMBER, 2, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayNoon = cal.timeInMillis
        val todayEvening = todayNoon + 7 * 3_600_000L // 19:00
        val tomorrowAfternoon = todayNoon + 26 * 3_600_000L // 2026-12-03 14:00

        val todayIso = MatchDayCalendarProcessor.epochToIstanbulDateIso(todayNoon)
        val tomorrowIso = MatchDayCalendarProcessor.epochToIstanbulDateIso(tomorrowAfternoon)
        assertEquals("2026-12-02", todayIso)
        assertEquals("2026-12-03", tomorrowIso)

        val matches = listOf(
            MatchEntity(
                id = "1001", matchCode = "1001", league = "Süper Lig",
                homeTeamId = "gs", awayTeamId = "fb",
                homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
                kickoffEpochMillis = todayEvening, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
                leagueId = 203, season = 2025, round = "Hafta 14", country = "Turkey"
            ),
            MatchEntity(
                id = "1002", matchCode = "1002", league = "Premier League",
                homeTeamId = "ars", awayTeamId = "che",
                homeTeamName = "Arsenal", awayTeamName = "Chelsea",
                kickoffEpochMillis = todayNoon + 4 * 3_600_000L, isLive = true, minute = 62,
                homeScore = 1, awayScore = 1, mbs = 1, statusLabel = "CANLI",
                leagueId = 39, season = 2025, round = "Matchweek 15", country = "England"
            ),
            MatchEntity(
                id = "1003", matchCode = "1003", league = "La Liga",
                homeTeamId = "rma", awayTeamId = "fcb",
                homeTeamName = "Real Madrid", awayTeamName = "Barcelona",
                kickoffEpochMillis = tomorrowAfternoon, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
                leagueId = 140, season = 2025, round = "Round 16", country = "Spain"
            )
        )

        val teams = listOf(
            TeamEntity(
                id = "gs", name = "Galatasaray", shortName = "GS", league = "Süper Lig",
                leagueRank = 1, played = 13, wins = 11, draws = 2, losses = 0,
                goalsFor = 32, goalsAgainst = 10, points = 35,
                homeGoalsForAvg = 2.4, homeGoalsAgainstAvg = 0.7, awayGoalsForAvg = 2.1, awayGoalsAgainstAvg = 0.8,
                xgForAvg = 2.2, xgAgainstAvg = 0.9, possessionAvg = 59.0, shotsOnTargetAvg = 6.0,
                cornersAvg = 6.2, cardsAvg = 2.1, kgVarPct = 54, over25Pct = 69, formString = "G-G-B-G-G"
            )
        )

        val history = listOf(
            HistoricalMatchEntity(1L, "Süper Lig", "2025-02-24", "gs", "fb", "Galatasaray", "Fenerbahçe", 2, 1, 1, 0, 0.0, 0.0, 0, 0, "2024"),
            HistoricalMatchEntity(2L, "Süper Lig", "2024-09-21", "fb", "gs", "Fenerbahçe", "Galatasaray", 1, 3, 0, 2, 0.0, 0.0, 0, 0, "2024"),
            HistoricalMatchEntity(3L, "Süper Lig", "2024-05-19", "gs", "fb", "Galatasaray", "Fenerbahçe", 0, 1, 0, 0, 0.0, 0.0, 0, 0, "2023")
        )

        val todayRes = MatchDayCalendarProcessor.buildDayCalendar(
            selectedDateIso = todayIso,
            referenceTodayMillis = todayNoon,
            matches = matches,
            teams = teams,
            historicalMatches = history,
            allOdds = emptyList(),
            filter = CalendarPerspectiveFilter.ALL,
            groupingMode = CalendarGroupingMode.TIME_SLOT
        )

        assertEquals(7, todayRes.dayTabs.size)
        assertTrue(todayRes.dayTabs.first { it.dateIso == todayIso }.isToday)
        assertEquals(2, todayRes.summary.totalMatches)
        assertEquals(1, todayRes.summary.liveCount)
        assertEquals(1, todayRes.summary.matchesWithH2HCount)
        assertEquals("Galatasaray - Fenerbahçe", todayRes.summary.topHistoricalRivalryTitle)

        // Chronological: 16:00 Arsenal-Chelsea precedes 19:00 Galatasaray-Fenerbahçe
        assertEquals(listOf("1002", "1001"), todayRes.matches.map { it.match.id })

        val gsFb = todayRes.matches.first { it.match.id == "1001" }
        assertEquals(3, gsFb.h2hSummary.totalMeetings)
        assertEquals(2, gsFb.h2hSummary.homeWins) // GS won both 2-1 (home) and 3-1 (away)
        assertEquals(0, gsFb.h2hSummary.draws)
        assertEquals(1, gsFb.h2hSummary.awayWins)
        assertEquals("Ev Sahibi H2H Üstünlüğü", gsFb.h2hSummary.perspectiveTag)
        assertEquals(67, gsFb.h2hSummary.over25Pct)
        assertEquals(67, gsFb.h2hSummary.bttsPct)

        // Filter WITH_HISTORY keeps only GS-FB
        val withHistOnly = MatchDayCalendarProcessor.buildDayCalendar(
            selectedDateIso = todayIso,
            referenceTodayMillis = todayNoon,
            matches = matches,
            teams = teams,
            historicalMatches = history,
            allOdds = emptyList(),
            filter = CalendarPerspectiveFilter.WITH_HISTORY
        )
        assertEquals(listOf("1001"), withHistOnly.matches.map { it.match.id })

        // Selecting tomorrow shows Real Madrid - Barcelona with honest empty H2H
        val tomorrowRes = MatchDayCalendarProcessor.buildDayCalendar(
            selectedDateIso = tomorrowIso,
            referenceTodayMillis = todayNoon,
            matches = matches,
            teams = teams,
            historicalMatches = history,
            allOdds = emptyList()
        )
        assertEquals(listOf("1003"), tomorrowRes.matches.map { it.match.id })
        assertEquals(0, tomorrowRes.matches.first().h2hSummary.totalMeetings)
        assertEquals("", tomorrowRes.matches.first().h2hSummary.perspectiveTag)
    }

    @Test
    fun standingsFormTrend_calculatesRisingFallingSteadyAndStreakCorrectly() {
        // Rising recovery: early [L, L, D] -> recent [W, W]
        val rising = StandingsTableProcessor.calculateFormTrend("M-M-B-G-G")
        assertEquals(FormTrendDirection.RISING, rising.direction)
        assertEquals(5, rising.matchCount)
        assertEquals(7, rising.last5Points)
        assertEquals(15, rising.maxPossiblePoints)
        assertTrue(rising.momentumDelta > 0.5)

        // Falling dip: API-Football compact string "WWDLL"
        val falling = StandingsTableProcessor.calculateFormTrend("WWDLL")
        assertEquals(FormTrendDirection.FALLING, falling.direction)
        assertEquals(7, falling.last5Points)
        assertTrue(falling.momentumDelta < -0.5)

        // Sustained 5-win streak -> RISING
        val streakWin = StandingsTableProcessor.calculateFormTrend("G-G-G-G-G")
        assertEquals(FormTrendDirection.RISING, streakWin.direction)
        assertEquals(15, streakWin.last5Points)

        // Sustained 5-loss slump -> FALLING
        val streakLoss = StandingsTableProcessor.calculateFormTrend("LLLLL")
        assertEquals(FormTrendDirection.FALLING, streakLoss.direction)
        assertEquals(0, streakLoss.last5Points)

        // Balanced alternating form -> STEADY
        val steady = StandingsTableProcessor.calculateFormTrend("B-G-B-G-B")
        assertEquals(FormTrendDirection.STEADY, steady.direction)
        assertEquals(9, steady.last5Points)

        // Insufficient data (<2 matches) -> NONE
        val singleMatch = StandingsTableProcessor.calculateFormTrend("G")
        assertEquals(FormTrendDirection.NONE, singleMatch.direction)
        val emptyForm = StandingsTableProcessor.calculateFormTrend("")
        assertEquals(FormTrendDirection.NONE, emptyForm.direction)

        // Verify StandingsTableProcessor.buildTable populates formTrend on each row
        val entries = listOf(
            com.example.data.local.StandingEntryEntity(
                id = "203_2025_SL_1", leagueId = 203, leagueName = "Süper Lig",
                countryName = "Turkey", season = 2025, groupName = "Süper Lig",
                rank = 1, teamId = "1", teamName = "Takım A", teamLogoUrl = "",
                points = 30, goalsDiff = 15, form = "M-B-G-G-G", statusMove = "same",
                description = "", allPlayed = 12, allWin = 9, allDraw = 3, allLose = 0,
                allGoalsFor = 25, allGoalsAgainst = 10, homePlayed = 6, homeWin = 5,
                homeDraw = 1, homeLose = 0, homeGoalsFor = 14, homeGoalsAgainst = 4,
                awayPlayed = 6, awayWin = 4, awayDraw = 2, awayLose = 0,
                awayGoalsFor = 11, awayGoalsAgainst = 6
            ),
            com.example.data.local.StandingEntryEntity(
                id = "203_2025_SL_2", leagueId = 203, leagueName = "Süper Lig",
                countryName = "Turkey", season = 2025, groupName = "Süper Lig",
                rank = 2, teamId = "2", teamName = "Takım B", teamLogoUrl = "",
                points = 25, goalsDiff = 8, form = "G-G-B-M-M", statusMove = "same",
                description = "", allPlayed = 12, allWin = 8, allDraw = 1, allLose = 3,
                allGoalsFor = 20, allGoalsAgainst = 12, homePlayed = 6, homeWin = 5,
                homeDraw = 0, homeLose = 1, homeGoalsFor = 12, homeGoalsAgainst = 5,
                awayPlayed = 6, awayWin = 3, awayDraw = 1, awayLose = 2,
                awayGoalsFor = 8, awayGoalsAgainst = 7
            )
        )
        val table = StandingsTableProcessor.buildTable(
            entries = entries,
            fallbackTeams = emptyList(),
            scope = StandingsScope.OVERALL,
            selectedGroup = null,
            sortColumn = StandingsSortColumn.RANK,
            sortAscending = true,
            searchQuery = ""
        )
        assertEquals(FormTrendDirection.RISING, table.rows[0].formTrend.direction)
        assertEquals(FormTrendDirection.FALLING, table.rows[1].formTrend.direction)
    }

    @Test
    fun gameDominanceCalculator_computesWeightedDominanceAndHandlesPartialOrMissingStats() {
        fun makeStats(
            homePoss: Int = 0,
            awayPoss: Int = 0,
            homeShots: Int = 0,
            awayShots: Int = 0,
            homeOnTarget: Int = 0,
            awayOnTarget: Int = 0
        ) = MatchStatisticsEntity(
            matchId = "live_1",
            homePossessionPct = homePoss,
            awayPossessionPct = awayPoss,
            homeShots = homeShots,
            awayShots = awayShots,
            homeShotsOnTarget = homeOnTarget,
            awayShotsOnTarget = awayOnTarget,
            homeXg = 0.0,
            awayXg = 0.0,
            homeBigChances = 0,
            awayBigChances = 0,
            homeCorners = 0,
            awayCorners = 0,
            homeFouls = 0,
            awayFouls = 0,
            homeYellowCards = 0,
            awayYellowCards = 0,
            homeRedCards = 0,
            awayRedCards = 0,
            homeDangerousAttacks = 0,
            awayDangerousAttacks = 0,
            refereeName = "",
            refereeAvgCards = 0.0,
            stadiumName = "",
            weatherSummary = "",
            updatedAtMillis = 0L
        )

        // 1. Dominant home team across all 3 API-Football metrics
        val homeDominant = GameDominanceCalculator.calculate(
            makeStats(
                homePoss = 65, awayPoss = 35,
                homeShots = 15, awayShots = 5,
                homeOnTarget = 7, awayOnTarget = 1
            )
        )
        assertTrue(homeDominant.hasData)
        assertEquals(3, homeDominant.activeMetricCount)
        assertEquals(DominantSide.HOME, homeDominant.dominantSide)
        assertEquals(100, homeDominant.homeDominancePct + homeDominant.awayDominancePct)
        assertTrue(homeDominant.homeDominancePct >= 70)
        assertEquals("%65", homeDominant.possession.homeDisplay)
        assertEquals("7", homeDominant.shotsOnTarget.homeDisplay)

        // 2. Dominant away team
        val awayDominant = GameDominanceCalculator.calculate(
            makeStats(
                homePoss = 36, awayPoss = 64,
                homeShots = 4, awayShots = 14,
                homeOnTarget = 1, awayOnTarget = 6
            )
        )
        assertTrue(awayDominant.hasData)
        assertEquals(DominantSide.AWAY, awayDominant.dominantSide)
        assertTrue(awayDominant.awayDominancePct >= 70)

        // 3. Balanced game
        val balanced = GameDominanceCalculator.calculate(
            makeStats(
                homePoss = 51, awayPoss = 49,
                homeShots = 8, awayShots = 8,
                homeOnTarget = 3, awayOnTarget = 3
            )
        )
        assertTrue(balanced.hasData)
        assertEquals(DominantSide.BALANCED, balanced.dominantSide)
        assertEquals(50, balanced.homeDominancePct)
        assertEquals(50, balanced.awayDominancePct)

        // 4. Partial stats (shots on target not yet provided by API)
        val partial = GameDominanceCalculator.calculate(
            makeStats(
                homePoss = 60, awayPoss = 40,
                homeShots = 8, awayShots = 2,
                homeOnTarget = 0, awayOnTarget = 0
            )
        )
        assertTrue(partial.hasData)
        assertEquals(2, partial.activeMetricCount)
        assertFalse(partial.shotsOnTarget.hasMetricData)
        assertEquals("-", partial.shotsOnTarget.homeDisplay)
        assertEquals(DominantSide.HOME, partial.dominantSide)
        // Re-weighted share: (0.60 * 35 + 0.80 * 25) / 60 = 41 / 60 = 0.6833 -> 68%
        assertEquals(68, partial.homeDominancePct)
        assertEquals(32, partial.awayDominancePct)

        // 5. Null / all-zero stats must honestly report unavailable
        val missing = GameDominanceCalculator.calculate(null)
        assertFalse(missing.hasData)
        assertEquals(DominantSide.UNAVAILABLE, missing.dominantSide)
        assertEquals(0, missing.activeMetricCount)

        val empty = GameDominanceCalculator.calculate(makeStats())
        assertFalse(empty.hasData)
        assertEquals(DominantSide.UNAVAILABLE, empty.dominantSide)
    }

    @Test
    fun earlyGoalPotential_mapsTeam015MinuteStatsAndPredictsOpeningTempoWarning() {
        val homeTeamStatsJson = """
            {
              "errors": [],
              "results": 1,
              "response": {
                "league": { "id": 203, "name": "Süper Lig", "country": "Turkey", "season": 2025 },
                "team": { "id": 645, "name": "Galatasaray", "logo": "" },
                "form": "WWDWW",
                "fixtures": {
                  "played": { "home": 8, "away": 8, "total": 16 },
                  "wins": { "home": 7, "away": 6, "total": 13 },
                  "draws": { "home": 1, "away": 1, "total": 2 },
                  "loses": { "home": 0, "away": 1, "total": 1 }
                },
                "goals": {
                  "for": {
                    "total": { "home": 22, "away": 16, "total": 38 },
                    "average": { "home": "2.8", "away": "2.0", "total": "2.4" },
                    "minute": {
                      "0-15": { "total": 8, "percentage": "21.05%" }
                    }
                  },
                  "against": {
                    "total": { "home": 6, "away": 10, "total": 16 },
                    "average": { "home": "0.8", "away": "1.3", "total": "1.0" },
                    "minute": {
                      "0-15": { "total": 4, "percentage": "25.00%" }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val awayTeamStatsJson = """
            {
              "errors": [],
              "results": 1,
              "response": {
                "league": { "id": 203, "name": "Süper Lig", "country": "Turkey", "season": 2025 },
                "team": { "id": 611, "name": "Fenerbahçe", "logo": "" },
                "form": "WWWDW",
                "fixtures": {
                  "played": { "home": 8, "away": 8, "total": 16 },
                  "wins": { "home": 6, "away": 6, "total": 12 },
                  "draws": { "home": 2, "away": 1, "total": 3 },
                  "loses": { "home": 0, "away": 1, "total": 1 }
                },
                "goals": {
                  "for": {
                    "total": { "home": 19, "away": 15, "total": 34 },
                    "average": { "home": "2.4", "away": "1.9", "total": "2.1" },
                    "minute": {
                      "0-15": { "total": 7, "percentage": "20.59%" }
                    }
                  },
                  "against": {
                    "total": { "home": 7, "away": 11, "total": 18 },
                    "average": { "home": "0.9", "away": "1.4", "total": "1.1" },
                    "minute": {
                      "0-15": { "total": 6, "percentage": "33.33%" }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val mappedHome = DataMapper.mapTeamStatisticsJson(homeTeamStatsJson).data
        val mappedAway = DataMapper.mapTeamStatisticsJson(awayTeamStatsJson).data
        assertNotNull(mappedHome)
        assertNotNull(mappedAway)
        assertTrue(mappedHome!!.hasFirst15MinuteStats)
        assertEquals(8, mappedHome.first15GoalsForTotal)
        assertEquals(21.05, mappedHome.first15GoalsForPct, 0.01)
        assertEquals(4, mappedHome.first15GoalsAgainstTotal)
        assertEquals(25.0, mappedHome.first15GoalsAgainstPct, 0.01)

        // Pre-match high tempo -> HIGH level + showAlertWarning == true
        val preMatch = MatchEntity(
            id = "9001", matchCode = "9001", league = "Süper Lig",
            homeTeamId = "645", awayTeamId = "611",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = 1_760_000_000_000L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
        )
        val highPre = EarlyGoalPotentialCalculator.evaluate(preMatch, mappedHome, mappedAway)
        assertTrue(highPre.hasData)
        assertFalse(highPre.isPartialData)
        assertEquals(EarlyGoalTempoLevel.HIGH, highPre.tempoLevel)
        assertTrue(highPre.showAlertWarning)
        assertTrue(highPre.earlyGoalProbabilityPct >= 45.0)
        assertTrue(highPre.badgeLabel.contains("Erken Gol Potansiyeli"))

        // Early live (minute 8) retains active alert; late live (minute 60) suppresses opening alert chip
        val earlyLive = preMatch.copy(isLive = true, minute = 8, statusLabel = "CANLI")
        assertTrue(EarlyGoalPotentialCalculator.evaluate(earlyLive, mappedHome, mappedAway).showAlertWarning)
        val lateLive = preMatch.copy(isLive = true, minute = 60, statusLabel = "CANLI")
        val lateRes = EarlyGoalPotentialCalculator.evaluate(lateLive, mappedHome, mappedAway)
        assertEquals(EarlyGoalTempoLevel.HIGH, lateRes.tempoLevel)
        assertFalse(lateRes.showAlertWarning)

        // Low tempo teams
        val calmHome = mappedHome.copy(
            first15GoalsForTotal = 1, first15GoalsForPct = 4.0,
            first15GoalsAgainstTotal = 1, first15GoalsAgainstPct = 6.0
        )
        val calmAway = mappedAway!!.copy(
            first15GoalsForTotal = 1, first15GoalsForPct = 5.0,
            first15GoalsAgainstTotal = 1, first15GoalsAgainstPct = 6.0
        )
        val lowRes = EarlyGoalPotentialCalculator.evaluate(preMatch, calmHome, calmAway)
        assertEquals(EarlyGoalTempoLevel.LOW, lowRes.tempoLevel)
        assertFalse(lowRes.showAlertWarning)

        // Missing minute stats -> UNAVAILABLE (never fabricated)
        val unmappedHome = mappedHome.copy(hasFirst15MinuteStats = false)
        val unmappedAway = mappedAway.copy(hasFirst15MinuteStats = false)
        val missingRes = EarlyGoalPotentialCalculator.evaluate(preMatch, unmappedHome, unmappedAway)
        assertFalse(missingRes.hasData)
        assertEquals(EarlyGoalTempoLevel.UNAVAILABLE, missingRes.tempoLevel)
        assertFalse(missingRes.showAlertWarning)
    }

    @Test
    fun liveMatchEventDetector_onlyNotifiesWatchlistedMatchesAndHandlesBaselineGoalsCardsAndDedup() {
        val watchlistedLive = MatchEntity(
            id = "5001", matchCode = "5001", league = "Süper Lig",
            homeTeamId = "645", awayTeamId = "611",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = 1_760_000_000_000L, isLive = true, minute = 25,
            homeScore = 1, awayScore = 0, mbs = 1, statusLabel = "CANLI",
            statusShort = "1H", isWatchlisted = true
        )
        val nonWatchlistedLive = MatchEntity(
            id = "5002", matchCode = "5002", league = "Premier League",
            homeTeamId = "42", awayTeamId = "40",
            homeTeamName = "Arsenal", awayTeamName = "Liverpool",
            kickoffEpochMillis = 1_760_000_000_000L, isLive = true, minute = 25,
            homeScore = 2, awayScore = 2, mbs = 1, statusLabel = "CANLI",
            statusShort = "1H", isWatchlisted = false
        )

        val initialGoal = ApiFixtureEventResponseDto(
            time = ApiEventTimeDto(elapsed = 12),
            team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
            player = ApiEventPersonDto(id = 9, name = "V. Osimhen"),
            assist = ApiEventPersonDto(id = 10, name = "D. Mertens"),
            type = "Goal",
            detail = "Normal Goal"
        )

        // 1. First observation seeds baseline silently (no notifications fired yet) and ignores non-watchlisted match
        val firstRun = LiveMatchEventDetector.detectEvents(
            matches = listOf(watchlistedLive, nonWatchlistedLive),
            previousSnapshots = emptyMap(),
            eventsByMatch = mapOf("5001" to listOf(initialGoal)),
            notifiedEventKeys = emptySet(),
            prefs = LiveNotificationPreferences(enabled = true)
        )
        assertTrue(firstRun.notifications.isEmpty())
        assertEquals(1, firstRun.updatedSnapshots.size)
        assertEquals("5001", firstRun.updatedSnapshots.first().matchId)
        assertTrue(firstRun.baselineKeysToSeed.size >= 2)

        val snapshotsAfterFirst = firstRun.updatedSnapshots.associateBy { it.matchId }
        val keysAfterFirst = firstRun.baselineKeysToSeed.map { it.eventKey }.toMutableSet()

        // 2. Score changes to 2-0 with a detailed Goal event -> emits GOAL notification only (no duplicate SCORE_CHANGE)
        val secondGoal = ApiFixtureEventResponseDto(
            time = ApiEventTimeDto(elapsed = 38),
            team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
            player = ApiEventPersonDto(id = 11, name = "Y. Akgün"),
            assist = null,
            type = "Goal",
            detail = "Normal Goal"
        )
        val redCard = ApiFixtureEventResponseDto(
            time = ApiEventTimeDto(elapsed = 41),
            team = ApiFixtureTeamSideDto(id = 611, name = "Fenerbahçe"),
            player = ApiEventPersonDto(id = 55, name = "Fred"),
            type = "Card",
            detail = "Red Card"
        )
        val yellowCard = ApiFixtureEventResponseDto(
            time = ApiEventTimeDto(elapsed = 42),
            team = ApiFixtureTeamSideDto(id = 645, name = "Galatasaray"),
            player = ApiEventPersonDto(id = 34, name = "L. Torreira"),
            type = "Card",
            detail = "Yellow Card"
        )

        val updatedWatchlisted = watchlistedLive.copy(minute = 42, homeScore = 2, awayScore = 0)
        val secondRun = LiveMatchEventDetector.detectEvents(
            matches = listOf(updatedWatchlisted, nonWatchlistedLive.copy(homeScore = 3)),
            previousSnapshots = snapshotsAfterFirst,
            eventsByMatch = mapOf("5001" to listOf(initialGoal, secondGoal, redCard, yellowCard)),
            notifiedEventKeys = keysAfterFirst,
            prefs = LiveNotificationPreferences(
                enabled = true,
                notifyScoreChanges = true,
                notifyGoals = true,
                notifyRedCards = true,
                notifyYellowCards = false
            )
        )
        assertEquals(2, secondRun.notifications.size)
        assertTrue(secondRun.notifications.any { it.eventType == LiveMatchEventType.GOAL && it.title.contains("GOL!") })
        assertTrue(secondRun.notifications.any { it.eventType == LiveMatchEventType.RED_CARD && it.message.contains("Fred") })
        assertFalse(secondRun.notifications.any { it.eventType == LiveMatchEventType.YELLOW_CARD })
        assertFalse(secondRun.notifications.any { it.eventType == LiveMatchEventType.SCORE_CHANGE })
        assertTrue(secondRun.baselineKeysToSeed.any { it.eventKey == "score_5001_2_0" })

        // 3. Re-running with recorded keys avoids duplicates; enabling yellow cards emits the yellow card once
        keysAfterFirst.addAll(secondRun.notifications.map { it.eventKey })
        keysAfterFirst.addAll(secondRun.baselineKeysToSeed.map { it.eventKey })
        val snapshotsAfterSecond = secondRun.updatedSnapshots.associateBy { it.matchId }

        val thirdRunYellowEnabled = LiveMatchEventDetector.detectEvents(
            matches = listOf(updatedWatchlisted),
            previousSnapshots = snapshotsAfterSecond,
            eventsByMatch = mapOf("5001" to listOf(initialGoal, secondGoal, redCard, yellowCard)),
            notifiedEventKeys = keysAfterFirst,
            prefs = LiveNotificationPreferences(
                enabled = true,
                notifyScoreChanges = true,
                notifyGoals = true,
                notifyRedCards = true,
                notifyYellowCards = true
            )
        )
        assertEquals(1, thirdRunYellowEnabled.notifications.size)
        assertEquals(LiveMatchEventType.YELLOW_CARD, thirdRunYellowEnabled.notifications.first().eventType)

        // 4. Score change without accompanying /fixtures/events emits SCORE_CHANGE notification
        val scoreOnlyRun = LiveMatchEventDetector.detectEvents(
            matches = listOf(updatedWatchlisted.copy(minute = 58, homeScore = 2, awayScore = 1)),
            previousSnapshots = snapshotsAfterSecond,
            eventsByMatch = emptyMap(),
            notifiedEventKeys = keysAfterFirst,
            prefs = LiveNotificationPreferences(enabled = true, notifyScoreChanges = true)
        )
        assertEquals(1, scoreOnlyRun.notifications.size)
        assertEquals(LiveMatchEventType.SCORE_CHANGE, scoreOnlyRun.notifications.first().eventType)
        assertTrue(scoreOnlyRun.notifications.first().title.contains("2-1"))

        // 5. Master disable suppresses all notifications while still tracking snapshots
        val disabledRun = LiveMatchEventDetector.detectEvents(
            matches = listOf(updatedWatchlisted.copy(minute = 58, homeScore = 2, awayScore = 1)),
            previousSnapshots = snapshotsAfterSecond,
            eventsByMatch = emptyMap(),
            notifiedEventKeys = keysAfterFirst,
            prefs = LiveNotificationPreferences(enabled = false)
        )
        assertTrue(disabledRun.notifications.isEmpty())
    }

    @Test
    fun upcomingMatchCalendar_buildsMultiDayAgendaMonthGridAndReminderCounts() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Istanbul")).apply {
            set(2026, java.util.Calendar.DECEMBER, 2, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayNoon = cal.timeInMillis
        val todayIso = MatchDayCalendarProcessor.epochToIstanbulDateIso(todayNoon)
        val pastMorning = todayNoon - 3 * 3_600_000L
        val todayLive = todayNoon + 1 * 3_600_000L
        val todayUpcoming = todayNoon + 7 * 3_600_000L
        val tomorrowUpcoming = todayNoon + 29 * 3_600_000L
        val dayFourUpcoming = todayNoon + 4 * 86_400_000L + 5 * 3_600_000L

        val matches = listOf(
            MatchEntity(
                id = "m_past", matchCode = "10", league = "Süper Lig",
                homeTeamId = "t1", awayTeamId = "t2", homeTeamName = "Biten Ev", awayTeamName = "Biten Dep",
                kickoffEpochMillis = pastMorning, isLive = false, minute = 90,
                homeScore = 1, awayScore = 0, mbs = 1, statusLabel = "BİTTİ"
            ),
            MatchEntity(
                id = "m_live", matchCode = "11", league = "Süper Lig",
                homeTeamId = "t3", awayTeamId = "t4", homeTeamName = "Canlı Ev", awayTeamName = "Canlı Dep",
                kickoffEpochMillis = todayLive, isLive = true, minute = 41,
                homeScore = 1, awayScore = 1, mbs = 1, statusLabel = "CANLI"
            ),
            MatchEntity(
                id = "m_up1", matchCode = "12", league = "Süper Lig",
                homeTeamId = "gs", awayTeamId = "fb", homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
                kickoffEpochMillis = todayUpcoming, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
            ),
            MatchEntity(
                id = "m_up2", matchCode = "13", league = "Premier League",
                homeTeamId = "ars", awayTeamId = "mci", homeTeamName = "Arsenal", awayTeamName = "Man City",
                kickoffEpochMillis = tomorrowUpcoming, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
            ),
            MatchEntity(
                id = "m_up3", matchCode = "14", league = "La Liga",
                homeTeamId = "rma", awayTeamId = "atm", homeTeamName = "Real Madrid", awayTeamName = "Atletico Madrid",
                kickoffEpochMillis = dayFourUpcoming, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ"
            )
        )

        val reminders = mapOf(
            "m_up1" to MatchReminderEntity(
                matchId = "m_up1", matchTitle = "Galatasaray - Fenerbahçe",
                league = "Süper Lig", kickoffEpochMillis = todayUpcoming,
                minutesBeforeKickoff = 30, remindAtMillis = todayUpcoming - 30 * 60_000L,
                isEnabled = true, isTriggered = false
            ),
            "m_up2" to MatchReminderEntity(
                matchId = "m_up2", matchTitle = "Arsenal - Man City",
                league = "Premier League", kickoffEpochMillis = tomorrowUpcoming,
                minutesBeforeKickoff = 15, remindAtMillis = tomorrowUpcoming - 15 * 60_000L,
                isEnabled = true, isTriggered = true // already triggered -> excluded from active count
            ),
            "m_up3" to MatchReminderEntity(
                matchId = "m_up3", matchTitle = "Real Madrid - Atletico Madrid",
                league = "La Liga", kickoffEpochMillis = dayFourUpcoming,
                minutesBeforeKickoff = 60, remindAtMillis = dayFourUpcoming - 60 * 60_000L,
                isEnabled = false, isTriggered = false // disabled -> excluded
            )
        )

        val res = MatchDayCalendarProcessor.buildDayCalendar(
            selectedDateIso = todayIso,
            referenceTodayMillis = todayNoon,
            matches = matches,
            teams = emptyList(),
            historicalMatches = emptyList(),
            allOdds = emptyList(),
            remindersByMatchId = reminders,
            monthOffset = 0
        )

        // All upcoming excludes finished & live, sorted chronologically across days
        assertEquals(listOf("m_up1", "m_up2", "m_up3"), res.allUpcomingMatches.map { it.match.id })
        assertTrue(res.allUpcomingMatches[0].dateSectionLabel.startsWith("Bugün"))
        assertTrue(res.allUpcomingMatches[1].dateSectionLabel.startsWith("Yarın"))
        assertEquals("2026-12-06", res.allUpcomingMatches[2].dateIso)

        assertEquals(3, res.summary.allUpcomingTotalCount)
        assertEquals(3, res.summary.allUpcomingDaysCount)
        assertEquals(1, res.summary.activeRemindersCount)

        // Month grid contains December 2026 with accurate markers
        assertEquals("Aralık 2026", res.monthGrid.monthTitleTr)
        assertEquals(listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"), res.monthGrid.weekdayHeaders)
        val todayCell = res.monthGrid.cells.first { it.dateIso == todayIso }
        assertTrue(todayCell.isToday)
        assertTrue(todayCell.isSelected)
        assertEquals(1, todayCell.upcomingCount)
        assertEquals(1, todayCell.liveCount)
        assertEquals(1, todayCell.reminderCount)

        val dayFourIso = MatchDayCalendarProcessor.epochToIstanbulDateIso(dayFourUpcoming)
        val dayFourCell = res.monthGrid.cells.first { it.dateIso == dayFourIso }
        assertEquals(1, dayFourCell.upcomingCount)
        assertEquals(0, dayFourCell.reminderCount)
    }

    @Test
    fun oddsChartProcessor_sinceKickoffAndMonotoneSplineSolver_handleOpeningBaselineAndMonotonicity() {
        val kickoff = 1_760_000_000_000L
        val history = listOf(
            // Older pre-match tick (should be skipped in SINCE_KICKOFF in favor of closest pre-kickoff tick)
            OddsHistoryEntity(1L, "901", "Nesine", "1", 2.35, kickoff - 3_600_000L),
            // Closest pre-kickoff opening baseline
            OddsHistoryEntity(2L, "901", "Nesine", "1", 2.00, kickoff - 60_000L),
            // Live in-play ticks
            OddsHistoryEntity(3L, "901", "Nesine", "1", 1.85, kickoff + 12 * 60_000L),
            OddsHistoryEntity(4L, "901", "Nesine", "1", 2.15, kickoff + 35 * 60_000L),
            OddsHistoryEntity(5L, "901", "Nesine", "1", 1.70, kickoff + 75 * 60_000L)
        )

        val snapshot = OddsChartProcessor.buildSnapshot(
            history = history,
            outcomeKey = "1",
            timeWindow = OddsTimeWindow.SINCE_KICKOFF,
            kickoffEpochMillis = kickoff
        )

        val nesine = snapshot.seriesByBookmaker["Nesine"]
        assertNotNull(nesine)
        assertEquals(4, nesine!!.points.size)
        assertEquals(2.00, nesine.openingOdds, 0.001)
        assertEquals(1.70, nesine.latestOdds, 0.001)
        assertEquals(-0.30, nesine.deltaFromOpen, 0.001)
        assertEquals(-15.0, nesine.deltaPctFromOpen, 0.1)
        assertFalse(snapshot.usedKickoffWindowFallback)
        assertNotNull(snapshot.kickoffMarkerFraction)
        assertTrue(snapshot.kickoffMarkerFraction!! in 0f..0.1f)

        // Elapsed match minute formatting
        assertEquals("Başlangıç", OddsChartProcessor.formatMatchElapsedTag(kickoff, kickoff))
        assertEquals("18'", OddsChartProcessor.formatMatchElapsedTag(kickoff + 18 * 60_000L, kickoff))
        assertEquals("45+' / İY", OddsChartProcessor.formatMatchElapsedTag(kickoff + 52 * 60_000L, kickoff))
        assertEquals("60'", OddsChartProcessor.formatMatchElapsedTag(kickoff + 75 * 60_000L, kickoff))

        // Fritsch-Carlson monotone cubic spline solver (d3.curveMonotoneX equivalent)
        val xs = floatArrayOf(0f, 100f, 200f, 300f)
        val ys = floatArrayOf(100f, 40f, 80f, 60f) // extremum at index 1 and 2
        val segments = MonotoneSplineSolver.computeSegments(xs, ys)
        assertEquals(3, segments.size)
        // Endpoint alignment
        assertEquals(0f, segments.first().x0, 0.01f)
        assertEquals(100f, segments.first().y0, 0.01f)
        assertEquals(300f, segments.last().x1, 0.01f)
        assertEquals(60f, segments.last().y1, 0.01f)
        // Interior local extrema must have zero tangent => control points equal anchor Y (no overshoot)
        assertEquals(40f, segments[0].cy2, 0.01f)
        assertEquals(40f, segments[1].cy1, 0.01f)
        assertEquals(80f, segments[1].cy2, 0.01f)
        assertEquals(80f, segments[2].cy1, 0.01f)
    }

    @Test
    fun apiFootballV3MoshiAndRoomMappers_parseFixturesEventsTeamStatsAndLiveOddsCorrectly() {
        val eventsJson = """
            {
              "get": "fixtures/events",
              "errors": [],
              "results": 2,
              "response": [
                {
                  "time": {"elapsed": 45, "extra": 2},
                  "team": {"id": 645, "name": "Galatasaray", "logo": "https://example.com/gs.png"},
                  "player": {"id": 9, "name": "V. Osimhen"},
                  "assist": {"id": 10, "name": "D. Mertens"},
                  "type": "Goal",
                  "detail": "Normal Goal",
                  "comments": null
                },
                {
                  "time": {"elapsed": 71, "extra": null},
                  "team": {"id": 611, "name": "Fenerbahçe"},
                  "player": {"id": 55, "name": "Fred"},
                  "assist": {"id": null, "name": null},
                  "type": "Card",
                  "detail": "Yellow Card",
                  "comments": "Foul"
                }
              ]
            }
        """.trimIndent()

        val eventsRes = DataMapper.mapFixtureEventsJson("12045", eventsJson, nowMillis = 1_760_000_000_000L)
        assertTrue(eventsRes.isSuccess)
        assertEquals(2, eventsRes.data.size)
        assertEquals("Goal", eventsRes.data[0].eventType)
        assertEquals(45, eventsRes.data[0].elapsedMinute)
        assertEquals(2, eventsRes.data[0].extraMinute)
        assertEquals("V. Osimhen", eventsRes.data[0].playerName)
        assertEquals("D. Mertens", eventsRes.data[0].assistName)
        assertEquals("Card", eventsRes.data[1].eventType)
        assertEquals("Foul", eventsRes.data[1].comments)

        val teamStatsJson = """
            {
              "get": "teams/statistics",
              "errors": [],
              "results": 11,
              "response": {
                "league": {"id": 203, "name": "Süper Lig", "country": "Turkey", "season": 2025},
                "team": {"id": 645, "name": "Galatasaray", "logo": "gs.png"},
                "form": "WWDWW",
                "fixtures": {
                  "played": {"home": 7, "away": 7, "total": 14},
                  "wins": {"home": 6, "away": 5, "total": 11},
                  "draws": {"home": 1, "away": 1, "total": 2},
                  "loses": {"home": 0, "away": 1, "total": 1}
                },
                "goals": {
                  "for": {
                    "total": {"home": 19, "away": 16, "total": 35},
                    "average": {"home": "2.7", "away": "2.3", "total": "2.5"},
                    "minute": {"0-15": {"total": 7, "percentage": "20.0%"}}
                  },
                  "against": {
                    "total": {"home": 5, "away": 8, "total": 13},
                    "average": {"home": "0.7", "away": "1.1", "total": "0.9"},
                    "minute": {"0-15": {"total": 2, "percentage": "15.4%"}}
                  }
                },
                "biggest": {
                  "streak": {"wins": 6, "draws": 1, "loses": 1},
                  "wins": {"home": "5-0", "away": "4-1"},
                  "loses": {"home": null, "away": "1-2"}
                },
                "clean_sheet": {"home": 4, "away": 2, "total": 6},
                "failed_to_score": {"home": 0, "away": 1, "total": 1},
                "penalty": {"scored": {"total": 4, "percentage": "100%"}, "missed": {"total": 0, "percentage": "0%"}, "total": 4},
                "lineups": [{"formation": "4-2-3-1", "played": 11}, {"formation": "3-4-1-2", "played": 3}],
                "cards": {
                  "yellow": {"0-15": {"total": 5}, "16-30": {"total": 9}},
                  "red": {"61-75": {"total": 1}}
                }
              }
            }
        """.trimIndent()

        val seasonStatsRes = DataMapper.mapTeamSeasonStatsJson(teamStatsJson, nowMillis = 1_760_000_000_000L)
        assertTrue(seasonStatsRes.isSuccess)
        val stats = seasonStatsRes.data
        assertNotNull(stats)
        assertEquals("203_2025_645", stats!!.id)
        assertEquals("G-G-B-G-G", stats.form)
        assertEquals(6, stats.cleanSheetTotal)
        assertEquals(1, stats.failedToScoreTotal)
        assertEquals("5-0", stats.biggestWinHome)
        assertEquals(6, stats.winStreak)
        assertEquals(4, stats.penaltyScoredTotal)
        assertEquals("4-2-3-1", stats.preferredFormation)
        assertEquals(14, stats.yellowCardsTotal)
        assertEquals(1, stats.redCardsTotal)
        assertEquals(7, stats.first15GoalsForTotal)
        assertEquals(20.0, stats.first15GoalsForPct, 0.01)

        // Extended Moshi DTO fields for /odds/live (status/update/fixture.status.seconds)
        val liveOddsJson = """
            {
              "get": "odds/live",
              "errors": [],
              "results": 1,
              "response": [
                {
                  "fixture": {"id": 9981, "status": {"long": "Second Half", "short": "2H", "elapsed": 64, "seconds": "63:41"}},
                  "league": {"id": 203, "season": 2025},
                  "status": {"stopped": false, "blocked": false, "finished": false},
                  "update": "2026-12-02T19:45:00+00:00",
                  "odds": [
                    {"id": 59, "name": "Match Winner", "values": [{"value": "Home", "odd": "1.62", "main": true, "suspended": false}]}
                  ]
                }
              ]
            }
        """.trimIndent()
        val liveOddsRes = DataMapper.mapLiveOddsJson(liveOddsJson)
        assertTrue(liveOddsRes.isSuccess)
        assertEquals(1, liveOddsRes.data.size)
        assertEquals("1", liveOddsRes.data.first().outcomeKey)
        assertEquals(1.62, liveOddsRes.data.first().odds, 0.001)
    }

    @Test
    fun upcomingMatchesStateBuilder_projectsRoomSsotMatchesFiltersAndOddsCorrectly() {
        val now = 1_796_294_400_000L // 2026-12-03 10:40 UTC -> 13:40 TRT
        val m1 = MatchEntity(
            id = "up_1", matchCode = "201", league = "Süper Lig", country = "Turkey",
            homeTeamId = "gs", awayTeamId = "fb",
            homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
            kickoffEpochMillis = now + 2 * 3_600_000L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
            statusShort = "NS", isWatchlisted = true
        )
        val m2 = MatchEntity(
            id = "up_2", matchCode = "202", league = "Premier League", country = "England",
            homeTeamId = "ars", awayTeamId = "che",
            homeTeamName = "Arsenal", awayTeamName = "Chelsea",
            kickoffEpochMillis = now + 26 * 3_600_000L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
            statusShort = "NS", isWatchlisted = false
        )
        val m3 = MatchEntity(
            id = "up_3", matchCode = "203", league = "Süper Lig", country = "Turkey",
            homeTeamId = "bjk", awayTeamId = "ts",
            homeTeamName = "Beşiktaş", awayTeamName = "Trabzonspor",
            kickoffEpochMillis = now + 50 * 3_600_000L, isLive = false, minute = 0,
            homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
            statusShort = "NS", isWatchlisted = false
        )

        val odds = listOf(
            BookmakerOddsEntity(1L, "up_1", "Bet365", "MS", "Maç Sonucu", "1", 2.05, 2.05, 2.05, now),
            BookmakerOddsEntity(2L, "up_1", "Nesine", "MS", "Maç Sonucu", "1", 2.15, 2.10, 2.10, now),
            BookmakerOddsEntity(3L, "up_1", "Bet365", "MS", "Maç Sonucu", "X", 3.45, 3.45, 3.45, now),
            BookmakerOddsEntity(4L, "up_1", "Nesine", "MS", "Maç Sonucu", "2", 3.30, 3.30, 3.30, now)
        )

        val reminders = listOf(
            MatchReminderEntity(
                matchId = "up_1", matchTitle = "Galatasaray - Fenerbahçe", league = "Süper Lig",
                kickoffEpochMillis = m1.kickoffEpochMillis, minutesBeforeKickoff = 30,
                remindAtMillis = m1.kickoffEpochMillis - 30 * 60_000L,
                isEnabled = true, isTriggered = false
            ),
            MatchReminderEntity(
                matchId = "up_2", matchTitle = "Arsenal - Chelsea", league = "Premier League",
                kickoffEpochMillis = m2.kickoffEpochMillis, minutesBeforeKickoff = 15,
                remindAtMillis = m2.kickoffEpochMillis - 15 * 60_000L,
                isEnabled = true, isTriggered = true // already triggered -> excluded from active count
            )
        )

        val baseState = UpcomingMatchesStateBuilder.build(
            roomUpcomingMatches = listOf(m1, m2, m3),
            allOdds = odds,
            allTeams = emptyList(),
            reminders = reminders,
            searchQuery = "",
            selectedLeague = "Tümü",
            isSyncing = false,
            initialSyncDone = true,
            errorMessage = null,
            lastSyncedAtMillis = now,
            nowMillis = now
        )

        assertFalse(baseState.isLoading)
        assertEquals(3, baseState.totalUpcomingInDb)
        assertEquals(3, baseState.matches.size)
        assertEquals(1, baseState.watchlistedCount)
        assertEquals(1, baseState.activeRemindersCount)
        assertEquals(listOf("Tümü", "Premier League", "Süper Lig"), baseState.availableLeagues)

        val firstItem = baseState.matches.first()
        assertEquals("up_1", firstItem.match.id)
        assertEquals(2.15, firstItem.bestMs1 ?: 0.0, 0.001)
        assertEquals(3.45, firstItem.bestMsX ?: 0.0, 0.001)
        assertEquals(3.30, firstItem.bestMs2 ?: 0.0, 0.001)
        assertEquals(2, firstItem.bookmakerCount)
        assertTrue(firstItem.hasActiveReminder)
        assertEquals(30, firstItem.reminderLeadMinutes)

        // League + Turkish-normalized search filter
        val filteredState = UpcomingMatchesStateBuilder.build(
            roomUpcomingMatches = listOf(m1, m2, m3),
            allOdds = odds,
            allTeams = emptyList(),
            reminders = reminders,
            searchQuery = "besiktas",
            selectedLeague = "Süper Lig",
            isSyncing = false,
            initialSyncDone = true,
            errorMessage = null,
            lastSyncedAtMillis = now,
            nowMillis = now
        )
        assertEquals(listOf("up_3"), filteredState.matches.map { it.match.id })
        assertEquals(3, filteredState.totalUpcomingInDb)

        // Loading shimmer only when Room DB is still empty and initial sync is not done
        val loadingState = UpcomingMatchesStateBuilder.build(
            roomUpcomingMatches = emptyList(),
            allOdds = emptyList(),
            allTeams = emptyList(),
            reminders = emptyList(),
            searchQuery = "",
            selectedLeague = "Tümü",
            isSyncing = true,
            initialSyncDone = false,
            errorMessage = null,
            lastSyncedAtMillis = null,
            nowMillis = now
        )
        assertTrue(loadingState.isLoading)
        assertFalse(loadingState.isAnyFilterActive)
    }

    @Test
    fun fixtureSearchAndFilter_filtersTeamsLeaguesRoundsAndTurkishQueries() {
        val now = 1_796_294_400_000L
        val matches = listOf(
            MatchEntity(
                id = "fx_1", matchCode = "301", league = "Trendyol Süper Lig", country = "Turkey",
                homeTeamId = "gs", awayTeamId = "fb",
                homeTeamName = "Galatasaray", awayTeamName = "Fenerbahçe",
                kickoffEpochMillis = now + 3_600_000L, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
                round = "15. Hafta", venueName = "RAMS Park"
            ),
            MatchEntity(
                id = "fx_2", matchCode = "302", league = "Premier League", country = "England",
                homeTeamId = "ars", awayTeamId = "liv",
                homeTeamName = "Arsenal", awayTeamName = "Liverpool",
                kickoffEpochMillis = now + 7_200_000L, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
                round = "Matchweek 16", venueName = "Emirates Stadium"
            ),
            MatchEntity(
                id = "fx_3", matchCode = "303", league = "Trendyol Süper Lig", country = "Turkey",
                homeTeamId = "bjk", awayTeamId = "goz",
                homeTeamName = "Beşiktaş", awayTeamName = "Göztepe",
                kickoffEpochMillis = now + 10_800_000L, isLive = false, minute = 0,
                homeScore = 0, awayScore = 0, mbs = 1, statusLabel = "MAÇ ÖNCESİ",
                round = "15. Hafta", venueName = "Tüpraş Stadyumu"
            )
        )

        // Multi-token Turkish diacritic-insensitive query across team + league
        val teamAndLeagueMatch = UpcomingMatchesStateBuilder.filterFixtures(
            matches = matches,
            searchQuery = "fenerbahce super",
            selectedLeague = "Tümü"
        )
        assertEquals(listOf("fx_1"), teamAndLeagueMatch.map { it.id })

        // Filter by league name
        val premierLeagueMatches = UpcomingMatchesStateBuilder.filterFixtures(
            matches = matches,
            searchQuery = "premier",
            selectedLeague = "Tümü"
        )
        assertEquals(listOf("fx_2"), premierLeagueMatches.map { it.id })

        // Filter by round + venue + selectedLeague
        val roundVenueMatches = UpcomingMatchesStateBuilder.filterFixtures(
            matches = matches,
            searchQuery = "15. hafta goztepe",
            selectedLeague = "Trendyol Süper Lig"
        )
        assertEquals(listOf("fx_3"), roundVenueMatches.map { it.id })

        // Verify state active filter flag
        val activeFilterState = UpcomingMatchesStateBuilder.build(
            roomUpcomingMatches = matches,
            allOdds = emptyList(),
            allTeams = emptyList(),
            reminders = emptyList(),
            searchQuery = "arsenal",
            selectedLeague = "Tümü",
            isSyncing = false,
            initialSyncDone = true,
            errorMessage = null,
            lastSyncedAtMillis = now,
            nowMillis = now
        )
        assertTrue(activeFilterState.isAnyFilterActive)
        assertEquals(listOf("fx_2"), activeFilterState.matches.map { it.match.id })
    }

    @Test
    fun fixtureSyncOutcomeEvaluator_handlesRemoteOfflineFallbackAndRetryBounds() {
        val now = 1_796_300_000_000L

        // 1. Live sync success populates Room and produces success Result with output Data
        val successDecision = FixtureSyncOutcomeEvaluator.evaluate(
            liveSyncStatus = SyncFeedStatus.RemoteLive(eventsCount = 24, timestampMillis = now),
            upcomingCount = 12,
            upcomingError = null,
            cachedTotalMatches = 24,
            runAttemptCount = 0,
            nowMillis = now
        )
        assertEquals(WorkerOutcomeType.SUCCESS, successDecision.outcomeType)
        assertTrue(successDecision.offlineCacheAvailable)
        assertEquals(24, successDecision.toOutputData().getInt(FixtureSyncWorker.KEY_TOTAL_CACHED_MATCHES, 0))
        assertEquals(12, successDecision.toOutputData().getInt(FixtureSyncWorker.KEY_UPCOMING_COUNT, 0))
        assertTrue(successDecision.toListenableResult() is ListenableWorker.Result.Success)

        // 2. Offline / cached ready fallback preserves Room data cleanly as Success
        val cachedDecision = FixtureSyncOutcomeEvaluator.evaluate(
            liveSyncStatus = SyncFeedStatus.CachedReady(
                reason = "Önbellek kullanılıyor (18 maç)",
                timestampMillis = now
            ),
            upcomingCount = 8,
            upcomingError = "Ağ zaman aşımı",
            cachedTotalMatches = 18,
            runAttemptCount = 0,
            nowMillis = now
        )
        assertEquals(WorkerOutcomeType.SUCCESS, cachedDecision.outcomeType)
        assertTrue(cachedDecision.offlineCacheAvailable)

        // 3. Transient network error retries when attempts remain
        val retryDecision = FixtureSyncOutcomeEvaluator.evaluate(
            liveSyncStatus = SyncFeedStatus.Unavailable(
                reason = "API-Football bağlantı hatası",
                timestampMillis = now,
                isMissingApiKey = false
            ),
            upcomingCount = 0,
            upcomingError = "Bağlantı yok",
            cachedTotalMatches = 5,
            runAttemptCount = 1,
            nowMillis = now
        )
        assertEquals(WorkerOutcomeType.RETRY, retryDecision.outcomeType)
        assertTrue(retryDecision.statusMessage.contains("çevrimdışı önbelleği korunuyor"))
        assertTrue(retryDecision.toListenableResult() is ListenableWorker.Result.Retry)

        // 4. Exhausted retries return Failure while flagging preserved Room cache
        val exhaustedDecision = FixtureSyncOutcomeEvaluator.evaluate(
            liveSyncStatus = SyncFeedStatus.Unavailable(
                reason = "API-Football HTTP 503 hatası",
                timestampMillis = now,
                isMissingApiKey = false
            ),
            upcomingCount = 0,
            upcomingError = null,
            cachedTotalMatches = 9,
            runAttemptCount = FixtureSyncOutcomeEvaluator.MAX_RETRY_ATTEMPTS,
            nowMillis = now
        )
        assertEquals(WorkerOutcomeType.FAILURE, exhaustedDecision.outcomeType)
        assertTrue(exhaustedDecision.offlineCacheAvailable)
        assertTrue(exhaustedDecision.toListenableResult() is ListenableWorker.Result.Failure)

        // 5. Missing API key does not waste retries
        val missingKeyDecision = FixtureSyncOutcomeEvaluator.evaluate(
            liveSyncStatus = SyncFeedStatus.Unavailable(
                reason = "API-Football anahtarı bulunamadı",
                timestampMillis = now,
                isMissingApiKey = true
            ),
            upcomingCount = 0,
            upcomingError = null,
            cachedTotalMatches = 0,
            runAttemptCount = 0,
            nowMillis = now
        )
        assertEquals(WorkerOutcomeType.FAILURE, missingKeyDecision.outcomeType)
        assertFalse(missingKeyDecision.offlineCacheAvailable)
    }

    @Test
    fun fixtureSyncScheduler_enforcesPeriodicIntervalAndConnectedConstraints() {
        assertEquals(15L, FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(5L))
        assertEquals(15L, FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(15L))
        assertEquals(60L, FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(60L))
        assertEquals(1440L, FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(5000L))

        val constraints = FixtureSyncScheduler.buildConnectedConstraints()
        assertEquals(NetworkType.CONNECTED, constraints.requiredNetworkType)

        val periodicRequest = FixtureSyncScheduler.buildPeriodicRequest(intervalMinutes = 30L)
        assertTrue(periodicRequest.tags.contains(FixtureSyncScheduler.TAG_FIXTURE_SYNC))
        assertEquals(NetworkType.CONNECTED, periodicRequest.workSpec.constraints.requiredNetworkType)

        val immediateRequest = FixtureSyncScheduler.buildImmediateRequest(forceRefresh = true)
        assertTrue(immediateRequest.tags.contains(FixtureSyncScheduler.TAG_FIXTURE_SYNC))
        assertTrue(immediateRequest.workSpec.input.getBoolean(FixtureSyncWorker.KEY_FORCE_REFRESH, false))
    }

    @Test
    fun apiFootballErrorClassifierAndRetry_handlesTransientRateLimitsAndStopsOnAuthErrors() = runTest {
        assertTrue(ApiFootballErrorClassifier.isRetryableHttpCode(429))
        assertTrue(ApiFootballErrorClassifier.isRetryableHttpCode(503))
        assertFalse(ApiFootballErrorClassifier.isRetryableHttpCode(401))
        assertFalse(ApiFootballErrorClassifier.isRetryableHttpCode(403))

        assertTrue(
            ApiFootballErrorClassifier.isRetryableEnvelopeErrors(
                mapOf("rateLimit" to "Too many requests. Your plan limit is 10 per minute.")
            )
        )
        assertFalse(
            ApiFootballErrorClassifier.isRetryableEnvelopeErrors(
                mapOf("token" to "Error/Missing application key.")
            )
        )

        val formatted403 = ApiFootballErrorClassifier.formatHttpError(
            403,
            """{"errors":{"token":"Invalid application key"}}"""
        )
        assertTrue(formatted403.contains("403"))
        assertTrue(formatted403.contains("token: Invalid application key"))

        assertTrue(
            ApiFootballErrorClassifier.formatNetworkException(SocketTimeoutException())
                .contains("zaman aşımı")
        )

        // 1. Retries 429 and IOException then succeeds on 3rd attempt with exponential delays
        var attempts = 0
        val recordedDelays = mutableListOf<Long>()
        val retriedResp = executeApiCallWithRetry(
            operationName = "test_fixtures",
            maxRetries = 2,
            initialDelayMs = 100L,
            delayFn = { recordedDelays.add(it) },
            logWarning = {}
        ) {
            attempts++
            when (attempts) {
                1 -> Response.error(
                    429,
                    """{"errors":{"rateLimit":"Too many requests"}}"""
                        .toResponseBody("application/json".toMediaType())
                )
                2 -> throw IOException("Transient reset")
                else -> Response.success(
                    ApiFootballEnvelope(
                        endpoint = "fixtures",
                        errors = emptyList<Any>(),
                        results = 1,
                        response = listOf("ok")
                    )
                )
            }
        }
        assertEquals(3, attempts)
        assertEquals(listOf(100L, 200L), recordedDelays)
        assertTrue(retriedResp.isSuccessful)
        assertEquals(listOf("ok"), retriedResp.body()?.response)

        // 2. Retries HTTP 200 envelope containing API-Football rateLimit error then succeeds
        var envelopeAttempts = 0
        val envelopeDelays = mutableListOf<Long>()
        val envelopeRetriedResp = executeApiCallWithRetry(
            operationName = "test_envelope_rate_limit",
            maxRetries = 2,
            initialDelayMs = 50L,
            delayFn = { envelopeDelays.add(it) },
            logWarning = {}
        ) {
            envelopeAttempts++
            if (envelopeAttempts == 1) {
                Response.success(
                    ApiFootballEnvelope(
                        endpoint = "fixtures",
                        errors = mapOf("rateLimit" to "Too many requests"),
                        results = 0,
                        response = emptyList<String>()
                    )
                )
            } else {
                Response.success(
                    ApiFootballEnvelope(
                        endpoint = "fixtures",
                        errors = emptyList<Any>(),
                        results = 1,
                        response = listOf("recovered")
                    )
                )
            }
        }
        assertEquals(2, envelopeAttempts)
        assertEquals(listOf(50L), envelopeDelays)
        assertEquals(listOf("recovered"), envelopeRetriedResp.body()?.response)

        // 3. Does NOT retry permanent 401 unauthorized errors
        var authAttempts = 0
        val authResp = executeApiCallWithRetry(
            operationName = "test_auth",
            maxRetries = 2,
            initialDelayMs = 100L,
            delayFn = {},
            logWarning = {}
        ) {
            authAttempts++
            Response.error<ApiFootballEnvelope<String>>(
                401,
                """{"errors":{"token":"Invalid key"}}"""
                    .toResponseBody("application/json".toMediaType())
            )
        }
        assertEquals(1, authAttempts)
        assertEquals(401, authResp.code())
    }
}
