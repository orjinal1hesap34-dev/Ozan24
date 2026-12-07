package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertTriggerLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LeagueEntity
import com.example.data.local.LiveMatchEventLogEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.OddsAlertEntity
import com.example.data.local.OddsHistoryEntity
import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import com.example.data.local.StandingEntryEntity
import com.example.data.local.TeamEntity
import com.example.data.preferences.FavoriteLeaguesCodec
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.remote.ApiFootballClient
import com.example.data.remote.LiveOddsSyncEngine
import com.example.data.remote.SyncFeedStatus
import com.example.data.repository.MatchFullBundle
import com.example.data.repository.OddsPlatformRepository
import com.example.domain.ai.AiAnalysisContext
import com.example.domain.ai.AiAnalysisUiState
import com.example.domain.ai.AiMatchAnalystRepository
import com.example.domain.ai.PlaceholderAiMatchAnalystRepository
import com.example.domain.analytics.CalendarGroupingMode
import com.example.domain.analytics.CalendarPerspectiveFilter
import com.example.domain.analytics.CalendarViewMode
import com.example.domain.analytics.EarlyGoalPotentialCalculator
import com.example.domain.analytics.EarlyGoalPotentialResult
import com.example.domain.analytics.MatchAnalyticalModel
import com.example.domain.analytics.MatchDayCalendarProcessor
import com.example.domain.analytics.MatchDayCalendarResult
import com.example.domain.analytics.MatchValueBetReport
import com.example.domain.analytics.OddsMovementDetector
import com.example.domain.analytics.OddsMovementHighlight
import com.example.domain.analytics.OutcomeAnalysis
import com.example.domain.analytics.OutcomeValueAssessment
import com.example.domain.analytics.PoissonAnalyticsEngine
import com.example.domain.analytics.ProbabilityEngine
import com.example.domain.analytics.QuickAnalysisBuilder
import com.example.domain.analytics.QuickAnalysisUiState
import com.example.domain.analytics.UserPerformanceCalculator
import com.example.domain.analytics.UserPerformanceSummary
import com.example.domain.analytics.ValueBetAnalyzer
import com.example.domain.analytics.ValueBetOpportunity
import com.example.notifications.MatchReminderCalculator
import com.example.notifications.MatchReminderScheduler
import com.example.notifications.OddsAlertEvaluator
import com.example.notifications.OddsNotificationHelper
import com.example.notifications.TriggeredAlertEvent
import com.example.service.LiveMatchNotificationService
import com.example.service.LiveWatchlistNotificationCoordinator
import com.example.data.remote.NetworkConnectivityObserver
import com.example.worker.FixtureSyncOutcomeEvaluator
import com.example.worker.FixtureSyncScheduler
import androidx.work.WorkInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MatchCardSummary(
    val match: MatchEntity,
    val msOddsByBookmaker: Map<String, Map<String, BookmakerOddsEntity>>, // bookmaker -> ("1"/"X"/"2" -> Odd)
    val over25ByBookmaker: Map<String, BookmakerOddsEntity>,
    val bestMs1Bookmaker: String?,
    val bestMsXBookmaker: String?,
    val bestMs2Bookmaker: String?,
    val topValueOutcome: OutcomeAnalysis?,
    val primaryBookmaker: String,
    val primaryMarginPct: Double,
    val marginsByBookmaker: Map<String, Double>,
    val recent15mMovements: Map<Pair<String, String>, OddsMovementHighlight> = emptyMap(),
    val strongest15mMove: OddsMovementHighlight? = null,
    val valueBetReport: MatchValueBetReport = MatchValueBetReport(matchId = match.id),
    val earlyGoalPotential: EarlyGoalPotentialResult = EarlyGoalPotentialCalculator.evaluate(match, null, null)
) {
    val isValueBetMatch: Boolean get() = valueBetReport.hasValueBet
    val bestValueBet: ValueBetOpportunity? get() = valueBetReport.bestValueBet
    val valueBetsByOddKey: Map<Pair<String, String>, ValueBetOpportunity> get() = valueBetReport.valueBetByOddKey
}

data class LiveOddsFilterState(
    val query: String = "",
    val statusFilter: String = "Tümü",
    val selectedCountry: String = "Tümü",
    val selectedLeague: String = "Tümü",
    val oddsTargetOutcome: String = "Tümü",
    val minOdds: Double = 1.00,
    val maxOdds: Double = 6.00
) {
    val hasActiveQuickFilters: Boolean
        get() = selectedCountry != "Tümü" ||
            selectedLeague != "Tümü" ||
            minOdds > 1.01 ||
            maxOdds < 5.99 ||
            oddsTargetOutcome != "Tümü"

    val activeQuickFilterCount: Int
        get() {
            var count = 0
            if (selectedCountry != "Tümü") count++
            if (selectedLeague != "Tümü") count++
            if (minOdds > 1.01 || maxOdds < 5.99) count++
            if (oddsTargetOutcome != "Tümü") count++
            return count
        }
}

sealed interface ApiResourceState {
    data class Loading(val message: String = "Yükleniyor...") : ApiResourceState
    data object Ready : ApiResourceState
    data class Empty(val message: String = "Veri bulunamadı") : ApiResourceState
    data class Error(val message: String) : ApiResourceState
}

data class LiveOddsUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val loadingMessage: String = "Yükleniyor...",
    val emptyMessage: String = "Veri bulunamadı",
    val resourceState: ApiResourceState = ApiResourceState.Loading(),
    val filterState: LiveOddsFilterState = LiveOddsFilterState(),
    val syncStatus: SyncFeedStatus = SyncFeedStatus.Syncing,
    val matchCards: List<MatchCardSummary> = emptyList(),
    val totalMatchCount: Int = 0,
    val availableCountries: List<String> = emptyList(),
    val availableLeagues: List<String> = emptyList(),
    val allDistinctLeagues: List<String> = emptyList(),
    val matchCountsByLeague: Map<String, Int> = emptyMap(),
    val favoriteLeagues: List<String> = emptyList(),
    val liveCount: Int = 0,
    val valueOpportunityCount: Int = 0,
    val sharpMove15mCount: Int = 0,
    val apiQuotaRemaining: Int? = null,
    val apiQuotaLimit: Int? = null,
    val apiLastError: String = ""
)

object MatchSearchFilter {
    fun matches(match: MatchEntity, country: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val tokens = normalizeForSearch(trimmed).split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true

        val searchable = normalizeForSearch(
            "${match.homeTeamName} ${match.awayTeamName} ${match.league} $country ${match.matchCode} ${match.round} ${match.venueName}"
        )
        return tokens.all { token -> searchable.contains(token) }
    }

    fun normalizeForSearch(text: String): String {
        val sb = StringBuilder(text.length)
        text.lowercase(java.util.Locale.forLanguageTag("tr-TR")).forEach { ch ->
            when (ch) {
                'ç' -> sb.append('c')
                'ğ' -> sb.append('g')
                'ı', 'İ' -> sb.append('i')
                'ö' -> sb.append('o')
                'ş' -> sb.append('s')
                'ü' -> sb.append('u')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}

data class MatchDetailUiState(
    val matchId: String = "",
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasCompletedSync: Boolean = false,
    val loadingMessage: String = "Yükleniyor...",
    val emptyMessage: String = "Veri bulunamadı",
    val errorMessage: String? = null
)

data class DatabaseUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val isRefreshingTeamRecent: Boolean = false,
    val loadingMessage: String = "Yükleniyor...",
    val emptyMessage: String = "Veri bulunamadı",
    val errorMessage: String? = null,
    val resourceState: ApiResourceState = ApiResourceState.Loading()
)

data class LeagueCatalogOption(
    val leagueId: Int,
    val name: String,
    val country: String,
    val defaultSeason: Int,
    val logoUrl: String = "",
    val hasCachedStandings: Boolean = false,
    val hasActiveFixtures: Boolean = false
)

data class StandingsUiState(
    val selectedLeagueId: Int = 203,
    val selectedSeason: Int = 2024,
    val selectedLeagueName: String = "Süper Lig",
    val selectedCountry: String = "Türkiye",
    val availableLeagues: List<LeagueCatalogOption> = emptyList(),
    val entries: List<StandingEntryEntity> = emptyList(),
    val fallbackTeams: List<TeamEntity> = emptyList(),
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMillis: Long? = null
)

data class MatchDayCalendarUiState(
    val selectedDateIso: String = "",
    val referenceTodayMillis: Long = 0L,
    val calendarResult: MatchDayCalendarResult = MatchDayCalendarResult(),
    val viewMode: CalendarViewMode = CalendarViewMode.ALL_UPCOMING,
    val monthOffset: Int = 0,
    val quickReminderLeadMinutes: Int = 30,
    val remindersByMatchId: Map<String, MatchReminderEntity> = emptyMap(),
    val selectedFilter: CalendarPerspectiveFilter = CalendarPerspectiveFilter.ALL,
    val selectedLeague: String = "Tümü",
    val groupingMode: CalendarGroupingMode = CalendarGroupingMode.TIME_SLOT,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMillis: Long? = null
)

data class UpcomingMatchItem(
    val match: MatchEntity,
    val dateIso: String,
    val dateSectionLabel: String,
    val kickoffTimeLabel: String,
    val countdownLabel: String,
    val countryLabel: String,
    val bestMs1: Double? = null,
    val bestMsX: Double? = null,
    val bestMs2: Double? = null,
    val bookmakerCount: Int = 0,
    val hasActiveReminder: Boolean = false,
    val reminderLeadMinutes: Int? = null,
    val earlyGoalPotential: EarlyGoalPotentialResult = EarlyGoalPotentialCalculator.evaluate(match, null, null)
)

data class UpcomingMatchesUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val searchQuery: String = "",
    val selectedLeague: String = "Tümü",
    val availableLeagues: List<String> = listOf("Tümü"),
    val matches: List<UpcomingMatchItem> = emptyList(),
    val totalUpcomingInDb: Int = 0,
    val watchlistedCount: Int = 0,
    val activeRemindersCount: Int = 0,
    val errorMessage: String? = null,
    val lastSyncedAtMillis: Long? = null
) {
    val isAnyFilterActive: Boolean
        get() = searchQuery.isNotBlank() || selectedLeague != "Tümü"
}

object UpcomingMatchesStateBuilder {
    fun filterFixtures(
        matches: List<MatchEntity>,
        searchQuery: String,
        selectedLeague: String
    ): List<MatchEntity> {
        val cleanQuery = searchQuery.trim()
        return matches.filter { match ->
            val leaguePass = selectedLeague == "Tümü" || match.league == selectedLeague
            val country = leagueToCountry(match.league, match.country)
            val searchPass = MatchSearchFilter.matches(match, country, cleanQuery)
            leaguePass && searchPass
        }
    }

    fun build(
        roomUpcomingMatches: List<MatchEntity>,
        allOdds: List<BookmakerOddsEntity>,
        allTeams: List<TeamEntity>,
        reminders: List<MatchReminderEntity>,
        searchQuery: String,
        selectedLeague: String,
        isSyncing: Boolean,
        initialSyncDone: Boolean,
        errorMessage: String?,
        lastSyncedAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): UpcomingMatchesUiState {
        val teamsById = allTeams.associateBy { it.id }
        val oddsByMatch = allOdds.groupBy { it.matchId }
        val remindersByMatch = reminders.associateBy { it.matchId }

        val leagues = listOf("Tümü") + roomUpcomingMatches
            .map { it.league }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val effectiveLeague = if (selectedLeague in leagues) selectedLeague else "Tümü"

        val filtered = filterFixtures(
            matches = roomUpcomingMatches,
            searchQuery = searchQuery,
            selectedLeague = effectiveLeague
        )

        val items = filtered.map { match ->
            val mOdds = oddsByMatch[match.id].orEmpty()
            val msOdds = mOdds.filter { it.marketCategory == "MS" }
            val best1 = msOdds.filter { it.outcomeKey == "1" }.maxOfOrNull { it.odds }
            val bestX = msOdds.filter { it.outcomeKey == "X" }.maxOfOrNull { it.odds }
            val best2 = msOdds.filter { it.outcomeKey == "2" }.maxOfOrNull { it.odds }
            val bookieCount = mOdds.map { it.bookmaker }.distinct().size
            val rem = remindersByMatch[match.id]
            val remActive = rem != null && rem.isEnabled && !rem.isTriggered
            val dateIso = MatchDayCalendarProcessor.epochToIstanbulDateIso(match.kickoffEpochMillis)
            val dateLabel = MatchDayCalendarProcessor.formatDateSectionLabelTr(dateIso, nowMillis)
            val timeLabel = MatchDayCalendarProcessor.epochToIstanbulTimeHm(match.kickoffEpochMillis)
            val countdown = MatchReminderCalculator.formatTimeUntilKickoff(match.kickoffEpochMillis, nowMillis)
            val earlyGoal = EarlyGoalPotentialCalculator.evaluate(
                match = match,
                homeTeam = teamsById[match.homeTeamId],
                awayTeam = teamsById[match.awayTeamId]
            )
            UpcomingMatchItem(
                match = match,
                dateIso = dateIso,
                dateSectionLabel = dateLabel,
                kickoffTimeLabel = timeLabel,
                countdownLabel = countdown,
                countryLabel = leagueToCountry(match.league, match.country),
                bestMs1 = best1,
                bestMsX = bestX,
                bestMs2 = best2,
                bookmakerCount = bookieCount,
                hasActiveReminder = remActive,
                reminderLeadMinutes = if (remActive) rem?.minutesBeforeKickoff else null,
                earlyGoalPotential = earlyGoal
            )
        }

        return UpcomingMatchesUiState(
            isLoading = (!initialSyncDone || isSyncing) && roomUpcomingMatches.isEmpty(),
            isSyncing = isSyncing,
            searchQuery = searchQuery,
            selectedLeague = effectiveLeague,
            availableLeagues = leagues,
            matches = items,
            totalUpcomingInDb = roomUpcomingMatches.size,
            watchlistedCount = roomUpcomingMatches.count { it.isWatchlisted },
            activeRemindersCount = roomUpcomingMatches.count { m ->
                val r = remindersByMatch[m.id]
                r != null && r.isEnabled && !r.isTriggered
            },
            errorMessage = errorMessage,
            lastSyncedAtMillis = lastSyncedAtMillis
        )
    }
}

object UiStateResolver {
    fun resolveLiveOddsResourceState(
        initialSyncDone: Boolean,
        syncStatus: SyncFeedStatus,
        rawMatchCount: Int,
        filteredMatchCount: Int,
        apiLastError: String
    ): ApiResourceState {
        val isSyncing = syncStatus is SyncFeedStatus.Syncing
        return when {
            (!initialSyncDone || isSyncing) && rawMatchCount == 0 ->
                ApiResourceState.Loading("Yükleniyor...")
            filteredMatchCount > 0 ->
                ApiResourceState.Ready
            syncStatus is SyncFeedStatus.Unavailable && rawMatchCount == 0 ->
                ApiResourceState.Error(
                    syncStatus.reason.ifBlank {
                        apiLastError.ifBlank { "Veri bulunamadı" }
                    }
                )
            else ->
                ApiResourceState.Empty("Veri bulunamadı")
        }
    }

    fun resolveDatabaseResourceState(
        initialSyncDone: Boolean,
        isSyncing: Boolean,
        teamCount: Int,
        historicalCount: Int,
        errorMessage: String?
    ): ApiResourceState {
        val hasAnyData = teamCount > 0 || historicalCount > 0
        return when {
            (!initialSyncDone || isSyncing) && !hasAnyData ->
                ApiResourceState.Loading("Yükleniyor...")
            hasAnyData ->
                ApiResourceState.Ready
            !errorMessage.isNullOrBlank() ->
                ApiResourceState.Error(errorMessage)
            else ->
                ApiResourceState.Empty("Veri bulunamadı")
        }
    }
}

fun leagueToCountry(league: String, rawCountry: String = ""): String {
    val trimmedCountry = rawCountry.trim()
    if (trimmedCountry.isNotBlank()) {
        return when (trimmedCountry.lowercase()) {
            "turkey", "türkiye" -> "Türkiye"
            "england", "united kingdom" -> "İngiltere"
            "spain" -> "İspanya"
            "italy" -> "İtalya"
            "germany" -> "Almanya"
            "france" -> "Fransa"
            "netherlands" -> "Hollanda"
            "portugal" -> "Portekiz"
            "world", "europe" -> "Avrupa / Dünya"
            else -> trimmedCountry
        }
    }
    return when {
        league.contains("Süper Lig", ignoreCase = true) || league.contains("1. Lig", ignoreCase = true) -> "Türkiye"
        league.contains("Premier League", ignoreCase = true) -> "İngiltere"
        league.contains("La Liga", ignoreCase = true) -> "İspanya"
        league.contains("Serie A", ignoreCase = true) -> "İtalya"
        league.contains("Bundesliga", ignoreCase = true) -> "Almanya"
        league.contains("Ligue 1", ignoreCase = true) -> "Fransa"
        league.contains("Champions League", ignoreCase = true) ||
            league.contains("Europa League", ignoreCase = true) ||
            league.contains("Şampiyonlar Ligi", ignoreCase = true) -> "Avrupa"
        else -> "Uluslararası"
    }
}

class OranRadarViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val dao = database.footballDao()
    private val prefsRepo = UserPreferencesRepository(application)
    private val syncEngine = LiveOddsSyncEngine(
        apiService = ApiFootballClient.apiService,
        dao = dao,
        matchInfoDao = database.matchInfoDao(),
        statisticsDao = database.statisticsDao(),
        historicalDataDao = database.historicalDataDao(),
        extrasDao = database.apiFootballExtrasDao(),
        prefsRepo = prefsRepo
    )
    private val repository = OddsPlatformRepository(
        dao = dao,
        syncEngine = syncEngine,
        matchInfoDao = database.matchInfoDao(),
        statisticsDao = database.statisticsDao(),
        historicalDataDao = database.historicalDataDao(),
        matchReminderDao = database.matchReminderDao(),
        extrasDao = database.apiFootballExtrasDao(),
        liveMatchNotificationDao = database.liveMatchNotificationDao()
    )
    private val liveCoordinator = LiveWatchlistNotificationCoordinator(
        context = application.applicationContext,
        database = database,
        prefsRepo = prefsRepo,
        apiService = ApiFootballClient.apiService,
        syncEngine = syncEngine
    )
    private val alertEvaluator = OddsAlertEvaluator(application.applicationContext, dao)
    private val reminderScheduler = MatchReminderScheduler(application.applicationContext)
    private val aiAnalystRepository: AiMatchAnalystRepository = PlaceholderAiMatchAnalystRepository()
    private val probabilityEngine = ProbabilityEngine()
    private var quickAnalysisJob: Job? = null

    private val _filterState = MutableStateFlow(LiveOddsFilterState())
    private val _syncStatus = MutableStateFlow<SyncFeedStatus>(SyncFeedStatus.Syncing)
    private val _hasCompletedInitialSync = MutableStateFlow(false)
    private val _isSyncingDetails = MutableStateFlow(false)
    private val _isRefreshingTeamRecent = MutableStateFlow(false)
    private val _databaseSyncError = MutableStateFlow<String?>(null)
    private val _matchDetailUiState = MutableStateFlow(MatchDetailUiState())
    private val _selectedAnalyzerMatchId = MutableStateFlow("")
    private val _selectedChartMatchId = MutableStateFlow("")
    private val _selectedStandingsLeagueId = MutableStateFlow(203)
    private val _selectedStandingsSeason = MutableStateFlow(2024)
    private val _isSyncingStandings = MutableStateFlow(false)
    private val _standingsError = MutableStateFlow<String?>(null)
    private val _selectedCalendarDateIso = MutableStateFlow(
        MatchDayCalendarProcessor.epochToIstanbulDateIso(System.currentTimeMillis())
    )
    private val _calendarViewMode = MutableStateFlow(CalendarViewMode.ALL_UPCOMING)
    private val _calendarMonthOffset = MutableStateFlow(0)
    private val _quickReminderLeadMinutes = MutableStateFlow(30)
    private val _calendarFilter = MutableStateFlow(CalendarPerspectiveFilter.ALL)
    private val _calendarLeague = MutableStateFlow("Tümü")
    private val _calendarGrouping = MutableStateFlow(CalendarGroupingMode.TIME_SLOT)
    private val _calendarSearchQuery = MutableStateFlow("")
    private val _isSyncingCalendar = MutableStateFlow(false)
    private val _syncingCalendarMatchIds = MutableStateFlow<Set<String>>(emptySet())
    private val _calendarError = MutableStateFlow<String?>(null)
    private val _calendarLastUpdatedMillis = MutableStateFlow<Long?>(null)
    private val _upcomingSearchQuery = MutableStateFlow("")
    private val _upcomingSelectedLeague = MutableStateFlow("Tümü")
    private val _isSyncingUpcoming = MutableStateFlow(false)
    private val _upcomingErrorMessage = MutableStateFlow<String?>(null)
    private val _upcomingLastSyncedAtMillis = MutableStateFlow<Long?>(null)
    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    private val _aiAnalysisState = MutableStateFlow<AiAnalysisUiState>(AiAnalysisUiState.Idle)
    private val _quickAnalysisState = MutableStateFlow<QuickAnalysisUiState>(QuickAnalysisUiState.Idle)
    private val _isCheckingLiveWatchlist = MutableStateFlow(false)

    val isCheckingLiveWatchlist: StateFlow<Boolean> = _isCheckingLiveWatchlist.asStateFlow()
    val isLiveMonitorServiceRunning: StateFlow<Boolean> = LiveMatchNotificationService.isServiceRunning

    val isDeviceOnline: StateFlow<Boolean> = NetworkConnectivityObserver
        .observeConnectivity(application)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = NetworkConnectivityObserver.isCurrentlyConnected(application)
        )

    val backgroundSyncWorkState: StateFlow<WorkInfo.State?> = FixtureSyncScheduler
        .observePeriodicWorkInfos(application)
        .map { list -> list.firstOrNull()?.state }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()
    val isSyncingDetails: StateFlow<Boolean> = _isSyncingDetails.asStateFlow()
    val matchDetailUiState: StateFlow<MatchDetailUiState> = _matchDetailUiState.asStateFlow()
    val selectedAnalyzerMatchId: StateFlow<String> = _selectedAnalyzerMatchId.asStateFlow()
    val selectedChartMatchId: StateFlow<String> = _selectedChartMatchId.asStateFlow()
    val aiAnalysisState: StateFlow<AiAnalysisUiState> = _aiAnalysisState.asStateFlow()
    val quickAnalysisState: StateFlow<QuickAnalysisUiState> = _quickAnalysisState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveChartHistory: StateFlow<List<OddsHistoryEntity>> = _selectedChartMatchId
        .flatMapLatest { matchId ->
            if (matchId.isBlank()) flowOf(emptyList()) else repository.observeOddsHistory(matchId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val userSettings: StateFlow<UserSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings()
    )

    val allMatches: StateFlow<List<MatchEntity>> = repository.allMatchesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allTeams: StateFlow<List<TeamEntity>> = repository.allTeamsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allLeagues: StateFlow<List<LeagueEntity>> = repository.allLeaguesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allHistoricalMatches: StateFlow<List<HistoricalMatchEntity>> = repository.allHistoricalMatchesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedAnalyses: StateFlow<List<SavedAnalysisEntity>> = repository.savedAnalysesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val userPerformanceSummary: StateFlow<UserPerformanceSummary> = repository.savedAnalysesFlow
        .map { UserPerformanceCalculator.compute(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPerformanceSummary()
        )

    val allOdds: StateFlow<List<BookmakerOddsEntity>> = repository.allOddsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allAlerts: StateFlow<List<OddsAlertEntity>> = repository.allAlertsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val alertLogs: StateFlow<List<AlertTriggerLogEntity>> = repository.alertLogsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allReminders: StateFlow<List<MatchReminderEntity>> = repository.allRemindersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val liveMatchEventLogs: StateFlow<List<LiveMatchEventLogEntity>> = repository.liveMatchEventLogsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private data class SyncStateTuple(
        val filter: LiveOddsFilterState,
        val sync: SyncFeedStatus,
        val settings: UserSettings,
        val initialSyncDone: Boolean
    )

    val liveOddsUiState: StateFlow<LiveOddsUiState> = combine(
        repository.allMatchesFlow,
        repository.allTeamsFlow,
        combine(repository.allOddsFlow, repository.allOddsHistoryFlow) { odds, history -> odds to history },
        repository.allHistoricalMatchesFlow,
        combine(_filterState, _syncStatus, prefsRepo.settingsFlow, _hasCompletedInitialSync) { filter, sync, settings, done ->
            SyncStateTuple(filter, sync, settings, done)
        }
    ) { matches, teams, (odds, oddsHistory), historical, syncTuple ->
        val filter = syncTuple.filter
        val sync = syncTuple.sync
        val settings = syncTuple.settings
        val initialDone = syncTuple.initialSyncDone

        val now = System.currentTimeMillis()
        val teamMap = teams.associateBy { it.id }
        val oddsByMatch = odds.groupBy { it.matchId }
        val historyByMatch = oddsHistory.groupBy { it.matchId }

        val cards = matches.map { match ->
            val mOdds = oddsByMatch[match.id].orEmpty()
            val mHistory = historyByMatch[match.id].orEmpty()
            val home = teamMap[match.homeTeamId]
            val away = teamMap[match.awayTeamId]
            val h2h = historical.filter {
                (it.homeTeamId == match.homeTeamId && it.awayTeamId == match.awayTeamId) ||
                    (it.homeTeamId == match.awayTeamId && it.awayTeamId == match.homeTeamId)
            }
            val model = PoissonAnalyticsEngine.analyzeMatch(match, home, away, h2h, mOdds)

            val msByBookie = mOdds.filter { it.marketCategory == "MS" }
                .groupBy { it.bookmaker }
                .mapValues { (_, list) -> list.associateBy { it.outcomeKey } }

            val over25ByBookie = mOdds.filter { it.marketCategory == "ALT_UST" && it.outcomeKey == "2.5 Üst" }
                .associateBy { it.bookmaker }

            val best1 = msByBookie.maxByOrNull { it.value["1"]?.odds ?: 0.0 }?.key
            val bestX = msByBookie.maxByOrNull { it.value["X"]?.odds ?: 0.0 }?.key
            val best2 = msByBookie.maxByOrNull { it.value["2"]?.odds ?: 0.0 }?.key

            val topValue = model.outcomeAnalyses
                .filter { it.marketCategory in setOf("MS", "ALT_UST", "KG", "CIFTE_SANS", "KORNER", "KART", "HANDIKAP") }
                .maxByOrNull { it.expectedValuePct }

            val movementSummary = OddsMovementDetector.detect15MinMovements(
                matchId = match.id,
                history = mHistory,
                currentOdds = mOdds,
                nowMillis = now
            )

            val valueBetReport = ValueBetAnalyzer.analyzeMatchValueBets(
                match = match,
                analyticalModel = model,
                allMatchOdds = mOdds
            )

            val earlyGoalPotential = EarlyGoalPotentialCalculator.evaluate(
                match = match,
                homeTeam = home,
                awayTeam = away
            )

            MatchCardSummary(
                match = match,
                msOddsByBookmaker = msByBookie,
                over25ByBookmaker = over25ByBookie,
                bestMs1Bookmaker = best1,
                bestMsXBookmaker = bestX,
                bestMs2Bookmaker = best2,
                topValueOutcome = topValue,
                primaryBookmaker = model.primaryBookmaker,
                primaryMarginPct = model.primaryMarginMsPct,
                marginsByBookmaker = model.marginByBookmaker,
                recent15mMovements = movementSummary.movementsByKey,
                strongest15mMove = movementSummary.strongestMove,
                valueBetReport = valueBetReport,
                earlyGoalPotential = earlyGoalPotential
            )
        }

        val effectiveMaxOdds = if (filter.maxOdds >= 5.99) Double.MAX_VALUE else filter.maxOdds
        val hasRangeFilter = filter.minOdds > 1.01 || filter.maxOdds < 5.99

        val filtered = cards.filter { card ->
            val country = leagueToCountry(card.match.league, card.match.country)
            val matchesQuery = MatchSearchFilter.matches(
                match = card.match,
                country = country,
                query = filter.query
            )

            val matchesStatus = when (filter.statusFilter) {
                "Canlı" -> card.match.isLive
                "Değerli (EV+)" -> card.isValueBetMatch || (card.topValueOutcome?.expectedValuePct ?: -99.0) >= 3.0
                "15dk Sert" -> card.strongest15mMove != null
                else -> true
            }

            val matchesCountry = filter.selectedCountry == "Tümü" || country == filter.selectedCountry
            val matchesLeague = filter.selectedLeague == "Tümü" || card.match.league == filter.selectedLeague

            val matchesOddsRange = if (!hasRangeFilter) {
                true
            } else {
                val candidateOdds: List<Double> = when (filter.oddsTargetOutcome) {
                    "1", "X", "2" -> card.msOddsByBookmaker.values.mapNotNull { it[filter.oddsTargetOutcome]?.odds }
                    "2.5 Üst" -> card.over25ByBookmaker.values.map { it.odds }
                    else -> card.msOddsByBookmaker.values.flatMap { it.values.map { o -> o.odds } } +
                        card.over25ByBookmaker.values.map { it.odds }
                }
                candidateOdds.any { it in filter.minOdds..effectiveMaxOdds }
            }

            matchesQuery && matchesStatus && matchesCountry && matchesLeague && matchesOddsRange
        }

        val favoriteLeagues = settings.favoriteLeagues
        val pinnedSorted = FavoriteLeaguesCodec.sortByFavoriteLeagues(
            items = filtered,
            favoriteLeagues = favoriteLeagues,
            leagueSelector = { it.match.league },
            matchSelector = { it.match }
        )

        val countries = listOf("Tümü") + matches.map { leagueToCountry(it.league, it.country) }.distinct()
        val leaguesForCountry = matches
            .filter { filter.selectedCountry == "Tümü" || leagueToCountry(it.league, it.country) == filter.selectedCountry }
            .map { it.league }
            .distinct()
            .sortedBy { league -> favoriteLeagues.indexOf(league).takeIf { it >= 0 } ?: Int.MAX_VALUE }
        val leagues = listOf("Tümü") + leaguesForCountry

        val allDistinctLeagues = matches.map { it.league }
            .distinct()
            .sortedBy { league -> favoriteLeagues.indexOf(league).takeIf { it >= 0 } ?: Int.MAX_VALUE }
        val countsByLeague = matches.groupingBy { it.league }.eachCount()

        val evCount = cards.count { it.isValueBetMatch }
        val sharpMoveCount = cards.count { it.strongest15mMove != null }
        val isSyncingNow = sync is SyncFeedStatus.Syncing
        val isLoadingNow = (!initialDone || isSyncingNow) && matches.isEmpty()
        val resolvedResource = UiStateResolver.resolveLiveOddsResourceState(
            initialSyncDone = initialDone,
            syncStatus = sync,
            rawMatchCount = matches.size,
            filteredMatchCount = pinnedSorted.size,
            apiLastError = settings.apiLastError
        )

        LiveOddsUiState(
            isLoading = isLoadingNow,
            isSyncing = isSyncingNow,
            loadingMessage = "Yükleniyor...",
            emptyMessage = "Veri bulunamadı",
            resourceState = resolvedResource,
            filterState = filter,
            syncStatus = sync,
            matchCards = pinnedSorted,
            totalMatchCount = matches.size,
            availableCountries = countries,
            availableLeagues = leagues,
            allDistinctLeagues = allDistinctLeagues,
            matchCountsByLeague = countsByLeague,
            favoriteLeagues = favoriteLeagues,
            liveCount = matches.count { it.isLive },
            valueOpportunityCount = evCount,
            sharpMove15mCount = sharpMoveCount,
            apiQuotaRemaining = settings.apiQuotaRemaining,
            apiQuotaLimit = settings.apiQuotaLimit,
            apiLastError = settings.apiLastError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LiveOddsUiState()
    )

    val databaseUiState: StateFlow<DatabaseUiState> = combine(
        repository.allTeamsFlow,
        repository.allHistoricalMatchesFlow,
        _syncStatus,
        combine(_isSyncingDetails, _isRefreshingTeamRecent, _hasCompletedInitialSync, _databaseSyncError) { details, teamRecent, done, err ->
            Triple(details || teamRecent, done, err to teamRecent)
        }
    ) { teams, historical, sync, (syncingAny, initialDone, errAndRecent) ->
        val (dbError, isTeamRecentRefreshing) = errAndRecent
        val isSyncing = sync is SyncFeedStatus.Syncing || syncingAny
        val isLoading = (!initialDone || isSyncing) && teams.isEmpty() && historical.isEmpty()
        val resource = UiStateResolver.resolveDatabaseResourceState(
            initialSyncDone = initialDone,
            isSyncing = isSyncing,
            teamCount = teams.size,
            historicalCount = historical.size,
            errorMessage = dbError
        )
        DatabaseUiState(
            isLoading = isLoading,
            isSyncing = isSyncing,
            isRefreshingTeamRecent = isTeamRecentRefreshing,
            loadingMessage = "Yükleniyor...",
            emptyMessage = "Veri bulunamadı",
            errorMessage = dbError,
            resourceState = resource
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DatabaseUiState()
    )

    private data class StandingsControlTuple(
        val leagueId: Int,
        val season: Int,
        val isSyncing: Boolean,
        val error: String?,
        val initialSyncDone: Boolean
    )

    val standingsUiState: StateFlow<StandingsUiState> = combine(
        repository.allStandingsFlow,
        repository.allTeamsFlow,
        repository.allLeaguesFlow,
        repository.allMatchesFlow,
        combine(
            _selectedStandingsLeagueId,
            _selectedStandingsSeason,
            _isSyncingStandings,
            _standingsError,
            _hasCompletedInitialSync
        ) { leagueId, season, isSyncing, err, initialDone ->
            StandingsControlTuple(leagueId, season, isSyncing, err, initialDone)
        }
    ) { allStandings, allTeams, allLeagues, allMatches, ctrl ->
        val cachedLeagueIds = allStandings.map { it.leagueId }.toSet()
        val activeMatchLeagues = allMatches
            .filter { it.leagueId > 0 }
            .distinctBy { it.leagueId }
        val activeLeagueIds = activeMatchLeagues.map { it.leagueId }.toSet()

        val popularDefaults = listOf(
            LeagueCatalogOption(203, "Süper Lig", "Türkiye", 2024),
            LeagueCatalogOption(39, "Premier League", "İngiltere", 2024),
            LeagueCatalogOption(140, "La Liga", "İspanya", 2024),
            LeagueCatalogOption(135, "Serie A", "İtalya", 2024),
            LeagueCatalogOption(78, "Bundesliga", "Almanya", 2024),
            LeagueCatalogOption(61, "Ligue 1", "Fransa", 2024),
            LeagueCatalogOption(2, "UEFA Champions League", "Avrupa", 2024),
            LeagueCatalogOption(3, "UEFA Europa League", "Avrupa", 2024),
            LeagueCatalogOption(88, "Eredivisie", "Hollanda", 2024),
            LeagueCatalogOption(94, "Primeira Liga", "Portekiz", 2024)
        )

        val fromMatches = activeMatchLeagues.map { m ->
            LeagueCatalogOption(
                leagueId = m.leagueId,
                name = m.league,
                country = leagueToCountry(m.league, m.country),
                defaultSeason = m.season.takeIf { it > 2000 } ?: 2024,
                hasCachedStandings = m.leagueId in cachedLeagueIds,
                hasActiveFixtures = true
            )
        }
        val fromStandings = allStandings
            .distinctBy { it.leagueId }
            .map { s ->
                LeagueCatalogOption(
                    leagueId = s.leagueId,
                    name = s.leagueName,
                    country = leagueToCountry(s.leagueName, s.countryName),
                    defaultSeason = s.season.takeIf { it > 2000 } ?: 2024,
                    hasCachedStandings = true,
                    hasActiveFixtures = s.leagueId in activeLeagueIds
                )
            }
        val fromCatalog = allLeagues
            .filter { it.type.equals("League", ignoreCase = true) || it.leagueId in popularDefaults.map { p -> p.leagueId } }
            .map { l ->
                LeagueCatalogOption(
                    leagueId = l.leagueId,
                    name = l.name,
                    country = leagueToCountry(l.name, l.countryName),
                    defaultSeason = l.currentSeason.takeIf { it > 2000 } ?: 2024,
                    logoUrl = l.logoUrl,
                    hasCachedStandings = l.leagueId in cachedLeagueIds,
                    hasActiveFixtures = l.leagueId in activeLeagueIds
                )
            }
        val enrichedPopular = popularDefaults.map { p ->
            p.copy(
                hasCachedStandings = p.leagueId in cachedLeagueIds,
                hasActiveFixtures = p.leagueId in activeLeagueIds
            )
        }

        val mergedLeagues = (fromStandings + fromMatches + enrichedPopular + fromCatalog)
            .distinctBy { it.leagueId }
            .sortedWith(
                compareByDescending<LeagueCatalogOption> { it.hasCachedStandings }
                    .thenByDescending { it.hasActiveFixtures }
                    .thenBy { popularDefaults.indexOfFirst { p -> p.leagueId == it.leagueId }.let { idx -> if (idx >= 0) idx else Int.MAX_VALUE } }
                    .thenBy { it.name }
            )
            .take(40)

        val selectedOption = mergedLeagues.find { it.leagueId == ctrl.leagueId }
        val leagueName = selectedOption?.name
            ?: allStandings.firstOrNull { it.leagueId == ctrl.leagueId }?.leagueName
            ?: "Lig #${ctrl.leagueId}"
        val countryName = selectedOption?.country
            ?: allStandings.firstOrNull { it.leagueId == ctrl.leagueId }?.let { leagueToCountry(it.leagueName, it.countryName) }
            ?: ""

        val seasonEntries = allStandings.filter {
            it.leagueId == ctrl.leagueId && (it.season == ctrl.season || it.season == 0)
        }

        val fallbackTeams = allTeams.filter {
            (it.leagueId == ctrl.leagueId ||
                (selectedOption != null && it.league.equals(selectedOption.name, ignoreCase = true))) &&
                (it.season == 0 || it.season == ctrl.season)
        }

        val lastUpdated = seasonEntries.maxOfOrNull { it.updatedAtMillis }
        val hasAnyRows = seasonEntries.isNotEmpty() || fallbackTeams.any { it.played > 0 || it.leagueRank > 0 }
        val showInitialShimmer = (!ctrl.initialSyncDone || ctrl.isSyncing) && !hasAnyRows

        StandingsUiState(
            selectedLeagueId = ctrl.leagueId,
            selectedSeason = ctrl.season,
            selectedLeagueName = leagueName,
            selectedCountry = countryName,
            availableLeagues = mergedLeagues,
            entries = seasonEntries,
            fallbackTeams = fallbackTeams,
            isLoading = showInitialShimmer,
            isSyncing = ctrl.isSyncing,
            errorMessage = ctrl.error,
            lastUpdatedMillis = lastUpdated
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StandingsUiState()
    )

    private data class CalendarSelectionTuple(
        val selectedDateIso: String,
        val filter: CalendarPerspectiveFilter,
        val selectedLeague: String,
        val groupingMode: CalendarGroupingMode,
        val searchQuery: String,
        val viewMode: CalendarViewMode,
        val monthOffset: Int,
        val quickReminderMinutes: Int
    )

    private data class CalendarSyncTuple(
        val isSyncing: Boolean,
        val syncingMatchIds: Set<String>,
        val errorMessage: String?,
        val lastUpdatedMillis: Long?,
        val initialSyncDone: Boolean
    )

    val matchDayCalendarUiState: StateFlow<MatchDayCalendarUiState> = combine(
        repository.allMatchesFlow,
        repository.allTeamsFlow,
        combine(repository.allHistoricalMatchesFlow, repository.allOddsFlow, repository.allRemindersFlow) { hist, odds, reminders ->
            Triple(hist, odds, reminders)
        },
        combine(
            combine(
                _selectedCalendarDateIso,
                _calendarFilter,
                _calendarLeague,
                _calendarGrouping,
                _calendarSearchQuery
            ) { dateIso, filter, league, grouping, query ->
                Triple(dateIso, filter to league, grouping to query)
            },
            combine(_calendarViewMode, _calendarMonthOffset, _quickReminderLeadMinutes) { viewMode, monthOff, quickMin ->
                Triple(viewMode, monthOff, quickMin)
            }
        ) { coreSel, extraSel ->
            CalendarSelectionTuple(
                selectedDateIso = coreSel.first,
                filter = coreSel.second.first,
                selectedLeague = coreSel.second.second,
                groupingMode = coreSel.third.first,
                searchQuery = coreSel.third.second,
                viewMode = extraSel.first,
                monthOffset = extraSel.second,
                quickReminderMinutes = extraSel.third
            )
        },
        combine(
            _isSyncingCalendar,
            _syncingCalendarMatchIds,
            _calendarError,
            _calendarLastUpdatedMillis,
            _hasCompletedInitialSync
        ) { isSyncing, syncingIds, err, updatedAt, initialDone ->
            CalendarSyncTuple(isSyncing, syncingIds, err, updatedAt, initialDone)
        }
    ) { allMatches, allTeams, (allHist, allOdds, allRemindersList), sel, sync ->
        val todayMillis = System.currentTimeMillis()
        val effectiveDateIso = sel.selectedDateIso.ifBlank {
            MatchDayCalendarProcessor.epochToIstanbulDateIso(todayMillis)
        }
        val remindersMap = allRemindersList.associateBy { it.matchId }
        val result = MatchDayCalendarProcessor.buildDayCalendar(
            selectedDateIso = effectiveDateIso,
            referenceTodayMillis = todayMillis,
            matches = allMatches,
            teams = allTeams,
            historicalMatches = allHist,
            allOdds = allOdds,
            syncingMatchIds = sync.syncingMatchIds,
            filter = sel.filter,
            selectedLeague = sel.selectedLeague,
            groupingMode = sel.groupingMode,
            searchQuery = sel.searchQuery,
            remindersByMatchId = remindersMap,
            monthOffset = sel.monthOffset
        )
        val hasRelevantData = when (sel.viewMode) {
            CalendarViewMode.ALL_UPCOMING -> result.summary.allUpcomingTotalCount > 0 || result.summary.totalMatches > 0
            CalendarViewMode.SELECTED_DAY -> result.summary.totalMatches > 0
        }
        val showShimmer = (!sync.initialSyncDone || sync.isSyncing) && !hasRelevantData

        MatchDayCalendarUiState(
            selectedDateIso = effectiveDateIso,
            referenceTodayMillis = todayMillis,
            calendarResult = result,
            viewMode = sel.viewMode,
            monthOffset = sel.monthOffset,
            quickReminderLeadMinutes = sel.quickReminderMinutes,
            remindersByMatchId = remindersMap,
            selectedFilter = sel.filter,
            selectedLeague = sel.selectedLeague,
            groupingMode = sel.groupingMode,
            searchQuery = sel.searchQuery,
            isLoading = showShimmer,
            isSyncing = sync.isSyncing,
            errorMessage = sync.errorMessage,
            lastUpdatedMillis = sync.lastUpdatedMillis
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MatchDayCalendarUiState(
            selectedDateIso = _selectedCalendarDateIso.value,
            referenceTodayMillis = System.currentTimeMillis()
        )
    )

    private data class UpcomingFilterSyncTuple(
        val searchQuery: String,
        val selectedLeague: String,
        val isSyncing: Boolean,
        val initialSyncDone: Boolean,
        val errorMessage: String?,
        val lastSyncedAtMillis: Long?
    )

    val upcomingMatchesUiState: StateFlow<UpcomingMatchesUiState> = combine(
        repository.observeUpcomingMatches(System.currentTimeMillis()),
        repository.allOddsFlow,
        repository.allTeamsFlow,
        repository.allRemindersFlow,
        combine(
            combine(_upcomingSearchQuery, _upcomingSelectedLeague) { q, l -> q to l },
            combine(_isSyncingUpcoming, _hasCompletedInitialSync) { syncing, done -> syncing to done },
            combine(_upcomingErrorMessage, _upcomingLastSyncedAtMillis) { err, ts -> err to ts }
        ) { (q, l), (syncing, done), (err, ts) ->
            UpcomingFilterSyncTuple(q, l, syncing, done, err, ts)
        }
    ) { roomUpcoming, odds, teams, reminders, ctrl ->
        UpcomingMatchesStateBuilder.build(
            roomUpcomingMatches = roomUpcoming,
            allOdds = odds,
            allTeams = teams,
            reminders = reminders,
            searchQuery = ctrl.searchQuery,
            selectedLeague = ctrl.selectedLeague,
            isSyncing = ctrl.isSyncing,
            initialSyncDone = ctrl.initialSyncDone,
            errorMessage = ctrl.errorMessage,
            lastSyncedAtMillis = ctrl.lastSyncedAtMillis,
            nowMillis = System.currentTimeMillis()
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UpcomingMatchesUiState(isLoading = true)
    )

    init {
        OddsNotificationHelper.ensureChannel(getApplication())
        viewModelScope.launch {
            repository.allMatchesFlow.collect { matches ->
                val firstId = matches.firstOrNull()?.id.orEmpty()
                if (firstId.isNotBlank()) {
                    if (_selectedAnalyzerMatchId.value.isBlank() ||
                        matches.none { it.id == _selectedAnalyzerMatchId.value }
                    ) {
                        _selectedAnalyzerMatchId.value = firstId
                    }
                    if (_selectedChartMatchId.value.isBlank() ||
                        matches.none { it.id == _selectedChartMatchId.value }
                    ) {
                        _selectedChartMatchId.value = firstId
                    }
                }
            }
        }
        viewModelScope.launch {
            reschedulePendingReminders()
            evaluateDueMatchReminders()
            val settings = prefsRepo.settingsFlow.first()
            if (settings.liveMonitorServiceEnabled &&
                OddsNotificationHelper.hasNotificationPermission(getApplication())
            ) {
                try {
                    LiveMatchNotificationService.start(getApplication())
                } catch (_: Exception) {
                    // Foreground start may be restricted if backgrounded
                }
            }
            refreshOddsNow(forceRefresh = false)
        }
        startLivePollingLoop()
    }

    private fun startLivePollingLoop() {
        viewModelScope.launch {
            while (isActive) {
                val settings = prefsRepo.settingsFlow.first()
                delay(settings.refreshIntervalSec * 1000L)
                if (settings.autoRefreshEnabled) {
                    val status = repository.syncLiveOdds(
                        forceRefresh = false,
                        preferredSeason = settings.preferredSeason
                    )
                    _syncStatus.value = status
                    _hasCompletedInitialSync.value = true
                    evaluateAndNotifyAlerts()
                    evaluateAndNotifyLiveWatchlist(syncLiveFeedFirst = false)
                }
                evaluateDueMatchReminders()
            }
        }
    }

    fun refreshOddsNow(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _syncStatus.value = SyncFeedStatus.Syncing
            val season = prefsRepo.settingsFlow.first().preferredSeason
            val status = repository.syncLiveOdds(
                forceRefresh = forceRefresh,
                preferredSeason = season
            )
            _syncStatus.value = status
            _hasCompletedInitialSync.value = true
            if (forceRefresh && status is SyncFeedStatus.Unavailable) {
                _statusBannerMessage.value = status.reason
            }
            evaluateAndNotifyAlerts()
            evaluateAndNotifyLiveWatchlist(syncLiveFeedFirst = false)
            evaluateDueMatchReminders()
        }
    }

    fun loadMatchDetails(matchId: String, forceRefresh: Boolean = false) {
        if (matchId.isBlank()) return
        viewModelScope.launch {
            _isSyncingDetails.value = true
            val isNewMatch = _matchDetailUiState.value.matchId != matchId
            _matchDetailUiState.value = MatchDetailUiState(
                matchId = matchId,
                isLoading = isNewMatch || forceRefresh,
                isRefreshing = true,
                hasCompletedSync = if (isNewMatch) false else _matchDetailUiState.value.hasCompletedSync,
                loadingMessage = "Yükleniyor...",
                emptyMessage = "Veri bulunamadı",
                errorMessage = null
            )
            try {
                val warning = withContext(Dispatchers.IO) {
                    repository.syncMatchDetails(matchId, forceRefresh)
                }
                _matchDetailUiState.value = MatchDetailUiState(
                    matchId = matchId,
                    isLoading = false,
                    isRefreshing = false,
                    hasCompletedSync = true,
                    loadingMessage = "Yükleniyor...",
                    emptyMessage = "Veri bulunamadı",
                    errorMessage = warning
                )
                if (forceRefresh) {
                    _statusBannerMessage.value = warning ?: "Maç istatistikleri ve kadro verileri API-Football'dan güncellendi"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Maç verisi alınamadı"
                _matchDetailUiState.value = MatchDetailUiState(
                    matchId = matchId,
                    isLoading = false,
                    isRefreshing = false,
                    hasCompletedSync = true,
                    loadingMessage = "Yükleniyor...",
                    emptyMessage = "Veri bulunamadı",
                    errorMessage = errMsg
                )
            } finally {
                _isSyncingDetails.value = false
            }
        }
    }

    fun syncLeagueAndSeason(leagueId: Int, season: Int) {
        viewModelScope.launch {
            _isSyncingDetails.value = true
            _databaseSyncError.value = null
            try {
                val (count, warning) = withContext(Dispatchers.IO) {
                    repository.syncLeagueAndSeasonData(leagueId, season)
                }
                _databaseSyncError.value = if (count == 0) {
                    warning ?: "Veri bulunamadı"
                } else {
                    null
                }
                _statusBannerMessage.value = when {
                    count > 0 && warning.isNullOrBlank() ->
                        "$season sezonu için $count fikstür ve puan durumu yüklendi"
                    count > 0 ->
                        "$count fikstür yüklendi (Not: $warning)"
                    !warning.isNullOrBlank() -> warning
                    else -> "Veri bulunamadı"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Lig verileri alınamadı"
                _databaseSyncError.value = errMsg
                _statusBannerMessage.value = errMsg
            } finally {
                _isSyncingDetails.value = false
            }
        }
    }

    fun selectStandingsLeague(leagueId: Int, season: Int? = null) {
        if (leagueId <= 0) return
        _selectedStandingsLeagueId.value = leagueId
        if (season != null && season > 2000) {
            _selectedStandingsSeason.value = season
        }
        loadStandings(forceRefresh = false)
    }

    fun selectStandingsSeason(season: Int) {
        if (season <= 2000) return
        _selectedStandingsSeason.value = season
        loadStandings(forceRefresh = false)
    }

    fun loadStandings(forceRefresh: Boolean = true) {
        val leagueId = _selectedStandingsLeagueId.value
        val season = _selectedStandingsSeason.value
        viewModelScope.launch {
            _isSyncingStandings.value = true
            _standingsError.value = null
            try {
                val (count, warning) = withContext(Dispatchers.IO) {
                    repository.syncLeagueStandings(
                        leagueId = leagueId,
                        season = season,
                        forceRefresh = forceRefresh
                    )
                }
                _standingsError.value = if (count == 0) {
                    warning ?: "Seçili lig ve sezon için API-Football puan durumu verisi bulunamadı."
                } else {
                    warning
                }
                if (forceRefresh) {
                    _statusBannerMessage.value = when {
                        count > 0 && warning.isNullOrBlank() ->
                            "$season sezonu puan durumu güncellendi ($count takım)"
                        count > 0 -> "$count takım yüklendi • $warning"
                        !warning.isNullOrBlank() -> warning
                        else -> "Seçili lig için puan durumu bulunamadı"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Puan durumu alınamadı"
                _standingsError.value = msg
                if (forceRefresh) _statusBannerMessage.value = msg
            } finally {
                _isSyncingStandings.value = false
            }
        }
    }

    fun openUpcomingCalendar(forceRefresh: Boolean = false) {
        _calendarViewMode.value = CalendarViewMode.ALL_UPCOMING
        loadUpcomingCalendarFixtures(daysAhead = 5, forceRefresh = forceRefresh)
    }

    fun selectCalendarViewMode(mode: CalendarViewMode) {
        _calendarViewMode.value = mode
        if (mode == CalendarViewMode.ALL_UPCOMING) {
            loadUpcomingCalendarFixtures(daysAhead = 5, forceRefresh = false)
        }
    }

    fun stepCalendarMonth(delta: Int) {
        _calendarMonthOffset.value = (_calendarMonthOffset.value + delta).coerceIn(-6, 6)
    }

    fun selectQuickReminderLeadMinutes(minutes: Int) {
        _quickReminderLeadMinutes.value = minutes.coerceIn(5, 180)
    }

    fun quickToggleMatchReminder(match: MatchEntity) {
        viewModelScope.launch {
            val existing = repository.allRemindersFlow.first().find { it.matchId == match.id }
            val matchTitle = "${match.homeTeamName} - ${match.awayTeamName}"
            if (existing != null && existing.isEnabled && !existing.isTriggered) {
                reminderScheduler.cancel(match.id)
                repository.deleteMatchReminder(match.id)
                _statusBannerMessage.value = "$matchTitle hatırlatıcısı kaldırıldı"
                return@launch
            }
            val now = System.currentTimeMillis()
            if (!MatchReminderCalculator.isMatchUpcoming(match.kickoffEpochMillis, now)) {
                _statusBannerMessage.value = "Bu maç başlamış durumda; yalnızca yaklaşan maçlara hatırlatıcı kurulabilir"
                return@launch
            }
            val leadMinutes = _quickReminderLeadMinutes.value
            val saved = repository.saveOrUpdateMatchReminder(
                match = match,
                minutesBeforeKickoff = leadMinutes,
                note = "Maç Günü Takvimi hızlı hatırlatıcı"
            )
            if (saved != null) {
                if (saved.remindAtMillis <= now) {
                    evaluateDueMatchReminders()
                } else {
                    reminderScheduler.schedule(saved)
                    val label = MatchReminderCalculator.formatMinutesLabel(saved.minutesBeforeKickoff)
                    _statusBannerMessage.value = "$matchTitle için $label hatırlatıcı kuruldu"
                }
            }
        }
    }

    fun selectCalendarDate(dateIso: String, forceRefresh: Boolean = false) {
        val cleanDate = dateIso.trim()
        if (cleanDate.isBlank()) return
        if (_selectedCalendarDateIso.value != cleanDate) {
            _selectedCalendarDateIso.value = cleanDate
            _calendarLeague.value = "Tümü"
        }
        _calendarViewMode.value = CalendarViewMode.SELECTED_DAY
        loadCalendarFixtures(cleanDate, forceRefresh = forceRefresh)
    }

    fun refreshSelectedCalendarDate() {
        if (_calendarViewMode.value == CalendarViewMode.ALL_UPCOMING) {
            loadUpcomingCalendarFixtures(daysAhead = 5, forceRefresh = true)
            return
        }
        val current = _selectedCalendarDateIso.value.ifBlank {
            MatchDayCalendarProcessor.epochToIstanbulDateIso(System.currentTimeMillis())
        }
        loadCalendarFixtures(current, forceRefresh = true)
    }

    fun selectCalendarFilter(filter: CalendarPerspectiveFilter) {
        _calendarFilter.value = filter
    }

    fun selectCalendarLeague(league: String) {
        _calendarLeague.value = league
    }

    fun selectCalendarGrouping(mode: CalendarGroupingMode) {
        _calendarGrouping.value = mode
    }

    fun updateCalendarSearchQuery(query: String) {
        _calendarSearchQuery.value = query
    }

    private fun loadUpcomingCalendarFixtures(daysAhead: Int = 5, forceRefresh: Boolean) {
        viewModelScope.launch {
            _isSyncingCalendar.value = true
            _calendarError.value = null
            try {
                val (count, warning) = withContext(Dispatchers.IO) {
                    repository.syncUpcomingFixturesWindow(daysAhead = daysAhead, forceRefresh = forceRefresh)
                }
                _calendarLastUpdatedMillis.value = System.currentTimeMillis()
                if (!warning.isNullOrBlank()) {
                    _calendarError.value = warning
                }
                if (forceRefresh) {
                    _statusBannerMessage.value = when {
                        count > 0 && warning.isNullOrBlank() ->
                            "Önümüzdeki günler için $count yaklaşan maç takvimi güncellendi"
                        count > 0 -> "$count yaklaşan maç yüklendi • $warning"
                        !warning.isNullOrBlank() -> warning
                        else -> "Yaklaşan maç fikstürü bulunamadı"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Yaklaşan maç takvimi yüklenemedi"
                _calendarError.value = msg
                if (forceRefresh) _statusBannerMessage.value = msg
            } finally {
                _isSyncingCalendar.value = false
            }
        }
    }

    private fun loadCalendarFixtures(dateIso: String, forceRefresh: Boolean) {
        viewModelScope.launch {
            _isSyncingCalendar.value = true
            _calendarError.value = null
            try {
                val (count, warning) = withContext(Dispatchers.IO) {
                    repository.syncFixturesForDate(dateIso = dateIso, forceRefresh = forceRefresh)
                }
                _calendarLastUpdatedMillis.value = System.currentTimeMillis()
                if (!warning.isNullOrBlank()) {
                    _calendarError.value = warning
                }
                if (forceRefresh) {
                    _statusBannerMessage.value = when {
                        count > 0 && warning.isNullOrBlank() ->
                            "$dateIso tarihi için $count maç API-Football'dan güncellendi"
                        count > 0 -> "$count maç yüklendi • $warning"
                        !warning.isNullOrBlank() -> warning
                        else -> "$dateIso tarihinde kayıtlı maç bulunamadı"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Maç günü takvimi yüklenemedi"
                _calendarError.value = msg
                if (forceRefresh) _statusBannerMessage.value = msg
            } finally {
                _isSyncingCalendar.value = false
            }
        }
    }

    fun loadMatchHistoricalPerspective(matchId: String, forceRefresh: Boolean = false) {
        if (matchId.isBlank()) return
        viewModelScope.launch {
            _syncingCalendarMatchIds.value = _syncingCalendarMatchIds.value + matchId
            try {
                val err = withContext(Dispatchers.IO) {
                    repository.syncMatchHistoricalPerspective(matchId = matchId, forceRefresh = forceRefresh)
                }
                if (!err.isNullOrBlank()) {
                    _statusBannerMessage.value = err
                } else if (forceRefresh) {
                    _statusBannerMessage.value = "Tarihsel H2H ve son maç verileri güncellendi"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBannerMessage.value = e.localizedMessage ?: "Tarihsel veri çekilirken hata oluştu"
            } finally {
                _syncingCalendarMatchIds.value = _syncingCalendarMatchIds.value - matchId
            }
        }
    }

    fun loadTeamRecentMatches(teamId: String) {
        viewModelScope.launch {
            _isRefreshingTeamRecent.value = true
            _databaseSyncError.value = null
            try {
                val err = withContext(Dispatchers.IO) {
                    repository.syncTeamRecentMatches(teamId)
                }
                if (!err.isNullOrBlank()) {
                    _databaseSyncError.value = err
                    _statusBannerMessage.value = err
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Takım son maçları alınamadı"
                _databaseSyncError.value = errMsg
                _statusBannerMessage.value = errMsg
            } finally {
                _isRefreshingTeamRecent.value = false
            }
        }
    }

    private suspend fun evaluateAndNotifyAlerts() {
        val triggered: List<TriggeredAlertEvent> = alertEvaluator.evaluateAlerts()
        if (triggered.isNotEmpty()) {
            val first = triggered.first()
            _statusBannerMessage.value = if (triggered.size == 1) {
                "Alarm: ${first.message}"
            } else {
                "${triggered.size} oran alarmı tetiklendi! (${first.title})"
            }
        }
    }

    private suspend fun evaluateAndNotifyLiveWatchlist(syncLiveFeedFirst: Boolean = false) {
        try {
            val result = withContext(Dispatchers.IO) {
                liveCoordinator.syncWatchlistedMatchesAndNotify(syncLiveFeedFirst = syncLiveFeedFirst)
            }
            if (result.dispatchedEvents.isNotEmpty()) {
                val first = result.dispatchedEvents.first()
                _statusBannerMessage.value = if (result.dispatchedEvents.size == 1) {
                    first.title
                } else {
                    "${result.dispatchedEvents.size} yeni canlı maç bildirimi: ${first.title}"
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Non-fatal during polling
        }
    }

    private suspend fun reschedulePendingReminders() {
        val pending = repository.getPendingRemindersSnapshot()
        reminderScheduler.rescheduleAllPending(pending)
    }

    private suspend fun evaluateDueMatchReminders() {
        val now = System.currentTimeMillis()
        val dueReminders = repository.consumeDueReminders(now)
        if (dueReminders.isNotEmpty()) {
            val ctx = getApplication<Application>()
            dueReminders.forEach { reminder ->
                reminderScheduler.cancel(reminder.matchId)
                val (title, body) = MatchReminderCalculator.buildNotificationContent(reminder, now)
                OddsNotificationHelper.sendMatchReminderNotification(
                    context = ctx,
                    notificationId = MatchReminderCalculator.notificationIdForMatch(reminder.matchId),
                    matchId = reminder.matchId,
                    title = title,
                    body = body
                )
            }
            val first = dueReminders.first()
            _statusBannerMessage.value = if (dueReminders.size == 1) {
                "Maç Hatırlatıcısı: ${first.matchTitle} başlamak üzere"
            } else {
                "${dueReminders.size} maç hatırlatıcısı tetiklendi"
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun selectStatusFilter(status: String) {
        _filterState.value = _filterState.value.copy(statusFilter = status)
    }

    fun selectCountryFilter(country: String) {
        val current = _filterState.value
        val validLeague = if (country == "Tümü" || current.selectedLeague == "Tümü" ||
            leagueToCountry(current.selectedLeague) == country
        ) {
            current.selectedLeague
        } else {
            "Tümü"
        }
        _filterState.value = current.copy(selectedCountry = country, selectedLeague = validLeague)
    }

    fun selectLeagueFilter(league: String) {
        _filterState.value = _filterState.value.copy(selectedLeague = league)
    }

    fun updateOddsRangeFilter(minOdds: Double, maxOdds: Double) {
        _filterState.value = _filterState.value.copy(
            minOdds = minOdds.coerceIn(1.00, 6.00),
            maxOdds = maxOdds.coerceIn(1.00, 6.00)
        )
    }

    fun selectOddsTargetOutcome(outcome: String) {
        _filterState.value = _filterState.value.copy(oddsTargetOutcome = outcome)
    }

    fun resetAllLiveFilters() {
        _filterState.value = LiveOddsFilterState()
    }

    fun selectAnalyzerMatch(matchId: String) {
        if (_selectedAnalyzerMatchId.value != matchId) {
            _selectedAnalyzerMatchId.value = matchId
            _aiAnalysisState.value = AiAnalysisUiState.Idle
        }
        if (matchId.isNotBlank()) {
            loadMatchDetails(matchId, forceRefresh = false)
        }
    }

    fun selectChartMatch(matchId: String) {
        _selectedChartMatchId.value = matchId
    }

    fun runAiMatchAnalysis(matchId: String, context: AiAnalysisContext = AiAnalysisContext()) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.syncMatchDetails(matchId, forceRefresh = false)
            }
            val bundle = repository.observeMatchFullBundle(matchId).first()
            if (bundle == null) {
                _aiAnalysisState.value = AiAnalysisUiState.Error("Maç verisi API-Football önbelleğinde bulunamadı.")
                return@launch
            }
            val title = "${bundle.match.homeTeamName} - ${bundle.match.awayTeamName}"
            _aiAnalysisState.value = AiAnalysisUiState.Loading(title)
            try {
                val recentHome = repository.observeTeamRecentMatches(bundle.match.homeTeamId).first()
                val recentAway = repository.observeTeamRecentMatches(bundle.match.awayTeamId).first()
                val report = aiAnalystRepository.analyzeMatch(
                    bundle = bundle,
                    recentHomeMatches = recentHome,
                    recentAwayMatches = recentAway,
                    context = context
                )
                _aiAnalysisState.value = AiAnalysisUiState.Success(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiAnalysisState.value = AiAnalysisUiState.Error(
                    e.localizedMessage ?: "Maç analizi üretilirken bir hata oluştu."
                )
            }
        }
    }

    fun runQuickAnalysis(matchId: String, missingPlayersNote: String = "") {
        quickAnalysisJob?.cancel()
        val cachedMatch = allMatches.value.find { it.id == matchId }
        val title = cachedMatch?.let { "${it.homeTeamName} - ${it.awayTeamName}" } ?: "Hızlı Analiz"
        _quickAnalysisState.value = QuickAnalysisUiState.Loading(matchId = matchId, matchTitle = title)

        quickAnalysisJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.syncMatchDetails(matchId, forceRefresh = false)
                }
                val input = withContext(Dispatchers.IO) {
                    repository.loadProbabilityEngineInput(
                        matchId = matchId,
                        missingPlayersNote = missingPlayersNote
                    )
                }
                if (input == null) {
                    _quickAnalysisState.value = QuickAnalysisUiState.Error(
                        matchId = matchId,
                        message = "Maç verisi bulunamadı."
                    )
                    return@launch
                }
                val snapshot = withContext(Dispatchers.Default) {
                    QuickAnalysisBuilder.build(
                        input = input,
                        missingPlayersNote = missingPlayersNote,
                        engine = probabilityEngine
                    )
                }
                _quickAnalysisState.value = QuickAnalysisUiState.Success(snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _quickAnalysisState.value = QuickAnalysisUiState.Error(
                    matchId = matchId,
                    message = e.localizedMessage ?: "Hızlı analiz hesaplanırken bir hata oluştu."
                )
            }
        }
    }

    fun dismissQuickAnalysis() {
        quickAnalysisJob?.cancel()
        _quickAnalysisState.value = QuickAnalysisUiState.Idle
    }

    fun runCustomAiMatchAnalysis(
        homeName: String,
        awayName: String,
        league: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double?,
        oddKgVar: Double?,
        context: AiAnalysisContext = AiAnalysisContext()
    ) {
        viewModelScope.launch {
            val title = "${homeName.ifBlank { "Ev" }} - ${awayName.ifBlank { "Dep" }}"
            _aiAnalysisState.value = AiAnalysisUiState.Loading(title)
            try {
                val report = aiAnalystRepository.analyzeCustomMatch(
                    homeName = homeName,
                    awayName = awayName,
                    league = league,
                    odd1 = odd1,
                    oddX = oddX,
                    odd2 = odd2,
                    oddOver25 = oddOver25,
                    oddKgVar = oddKgVar,
                    context = context
                )
                _aiAnalysisState.value = AiAnalysisUiState.Success(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiAnalysisState.value = AiAnalysisUiState.Error(
                    e.localizedMessage ?: "Özel maç analizi üretilirken bir hata oluştu."
                )
            }
        }
    }

    fun observeMatchBundle(matchId: String): Flow<MatchFullBundle?> =
        if (matchId.isBlank()) flowOf(null) else repository.observeMatchFullBundle(matchId)

    fun observeOddsHistory(matchId: String): Flow<List<OddsHistoryEntity>> =
        if (matchId.isBlank()) flowOf(emptyList()) else repository.observeOddsHistory(matchId)

    fun observeH2H(teamA: String, teamB: String): Flow<List<HistoricalMatchEntity>> =
        repository.observeH2H(teamA, teamB)

    fun observeTeamRecentMatches(teamId: String): Flow<List<HistoricalMatchEntity>> =
        repository.observeTeamRecentMatches(teamId)

    fun analyzeCustomMatchup(
        homeTeam: TeamEntity,
        awayTeam: TeamEntity,
        h2h: List<HistoricalMatchEntity>
    ): MatchAnalyticalModel {
        val syntheticMatch = MatchEntity(
            id = "h2h_sim_${homeTeam.id}_${awayTeam.id}",
            matchCode = "H2H",
            league = homeTeam.league,
            homeTeamId = homeTeam.id,
            awayTeamId = awayTeam.id,
            homeTeamName = homeTeam.name,
            awayTeamName = awayTeam.name,
            kickoffEpochMillis = System.currentTimeMillis(),
            isLive = false,
            minute = 0,
            homeScore = 0,
            awayScore = 0,
            mbs = 1,
            statusLabel = "KARŞILAŞTIRMA",
            country = homeTeam.country
        )
        return PoissonAnalyticsEngine.analyzeMatch(
            match = syntheticMatch,
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            h2hMatches = h2h,
            allMatchOdds = emptyList()
        )
    }

    fun toggleWatchlist(match: MatchEntity) {
        viewModelScope.launch {
            val newState = !match.isWatchlisted
            repository.toggleWatchlist(match.id, newState)
            if (newState) {
                // Capture baseline score & already-existing events immediately so user won't receive stale alerts
                evaluateAndNotifyLiveWatchlist(syncLiveFeedFirst = false)
            }
        }
    }

    fun updateCustomOdd(oddId: Long, newOdd: Double) {
        viewModelScope.launch {
            repository.updateCustomOdd(oddId, newOdd)
            _statusBannerMessage.value = "Oran güncellendi ve model olasılıkları yeniden hesaplandı"
            evaluateAndNotifyAlerts()
        }
    }

    fun createOddsAlert(
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ) {
        viewModelScope.launch {
            repository.createOddsAlert(
                matchId = matchId,
                matchTitle = matchTitle,
                bookmaker = bookmaker,
                marketCategory = marketCategory,
                outcomeKey = outcomeKey,
                alertType = alertType,
                thresholdOdds = thresholdOdds,
                currentOdds = currentOdds
            )
            _statusBannerMessage.value = "$matchTitle ($outcomeKey) için oran alarmı kuruldu"
            evaluateAndNotifyAlerts()
        }
    }

    fun toggleAlertActive(alertId: Long, isActive: Boolean) {
        viewModelScope.launch {
            repository.setAlertActive(alertId, isActive)
        }
    }

    fun deleteAlert(alertId: Long) {
        viewModelScope.launch {
            repository.deleteAlert(alertId)
        }
    }

    fun clearAlertLogs() {
        viewModelScope.launch {
            repository.clearAlertLogs()
        }
    }

    fun sendTestPushNotification() {
        val ctx = getApplication<Application>()
        val targetMatch = allMatches.value.firstOrNull()
        val matchId = targetMatch?.id.orEmpty()
        val title = targetMatch?.let { "OranRadar Bildirim Testi • ${it.homeTeamName} - ${it.awayTeamName}" }
            ?: "OranRadar Bildirim Testi"
        val body = targetMatch?.let {
            "${it.league} karşılaşması için API-Football bildirim kanalı aktif."
        } ?: "Bildirim sistemi hazır. Canlı maç verisi geldiğinde otomatik bildirim alacaksınız."

        val sent = OddsNotificationHelper.sendOddsAlertNotification(
            context = ctx,
            notificationId = 9901,
            matchId = matchId,
            title = title,
            body = body
        )
        _statusBannerMessage.value = if (sent) {
            "Test push bildirimi gönderildi"
        } else {
            "Bildirim izni verilmediği için sistem bildirimi gönderilemedi"
        }
    }

    fun observeMatchReminder(matchId: String): Flow<MatchReminderEntity?> =
        repository.observeReminderForMatch(matchId)

    fun saveMatchReminder(
        match: MatchEntity,
        minutesBeforeKickoff: Int,
        note: String = ""
    ) {
        viewModelScope.launch {
            if (!MatchReminderCalculator.isMatchUpcoming(match.kickoffEpochMillis, System.currentTimeMillis())) {
                _statusBannerMessage.value = "Bu maç zaten başlamış görünüyor; yalnızca başlamamış maçlar için hatırlatıcı kurulabilir"
                return@launch
            }
            val saved = repository.saveOrUpdateMatchReminder(match, minutesBeforeKickoff, note)
            if (saved != null) {
                val now = System.currentTimeMillis()
                if (saved.remindAtMillis <= now) {
                    evaluateDueMatchReminders()
                } else {
                    reminderScheduler.schedule(saved)
                    val label = MatchReminderCalculator.formatMinutesLabel(saved.minutesBeforeKickoff)
                    _statusBannerMessage.value = "${saved.matchTitle} için başlama saatinden $label hatırlatıcı kuruldu"
                }
            }
        }
    }

    fun toggleMatchReminder(matchId: String, enabled: Boolean) {
        viewModelScope.launch {
            val updated = repository.toggleMatchReminder(matchId, enabled)
            if (updated != null) {
                if (enabled && !updated.isTriggered) {
                    if (updated.remindAtMillis <= System.currentTimeMillis()) {
                        evaluateDueMatchReminders()
                    } else {
                        reminderScheduler.schedule(updated)
                        _statusBannerMessage.value = "${updated.matchTitle} hatırlatıcısı aktifleştirildi"
                    }
                } else {
                    reminderScheduler.cancel(matchId)
                    _statusBannerMessage.value = "${updated.matchTitle} hatırlatıcısı duraklatıldı"
                }
            }
        }
    }

    fun deleteMatchReminder(matchId: String) {
        viewModelScope.launch {
            reminderScheduler.cancel(matchId)
            repository.deleteMatchReminder(matchId)
            _statusBannerMessage.value = "Maç hatırlatıcısı silindi"
        }
    }

    fun sendMatchReminderTestPush(reminder: MatchReminderEntity) {
        val ctx = getApplication<Application>()
        val (title, body) = MatchReminderCalculator.buildNotificationContent(reminder)
        val sent = OddsNotificationHelper.sendMatchReminderNotification(
            context = ctx,
            notificationId = MatchReminderCalculator.notificationIdForMatch(reminder.matchId) + 1000,
            matchId = reminder.matchId,
            title = title,
            body = body
        )
        _statusBannerMessage.value = if (sent) {
            "${reminder.matchTitle} hatırlatma bildirimi gönderildi"
        } else {
            "Bildirim izni verilmediği için hatırlatıcı bildirimi gönderilemedi"
        }
    }

    fun saveOutcomeAnalysis(matchTitle: String, analysis: OutcomeAnalysis) {
        viewModelScope.launch {
            repository.saveOutcomeAnalysis(matchTitle, analysis)
            _statusBannerMessage.value = "${analysis.outcomeKey} (${analysis.bookmakerOdds}) analiz kuponuna eklendi"
        }
    }

    fun saveQuickValueAssessment(match: MatchEntity, assessment: OutcomeValueAssessment) {
        viewModelScope.launch {
            repository.saveQuickValueAssessment(match, assessment)
            _statusBannerMessage.value = "${match.homeTeamName} - ${match.awayTeamName} (${assessment.outcomeKey}) takip listesine kaydedildi"
        }
    }

    fun saveManualPredictionResult(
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
        viewModelScope.launch {
            repository.saveManualPredictionResult(
                matchTitle = matchTitle,
                league = league,
                marketCategory = marketCategory,
                marketTitle = marketTitle,
                outcomeKey = outcomeKey,
                odds = odds,
                modelProbabilityPct = modelProbabilityPct,
                resultStatus = resultStatus,
                settledScore = settledScore
            )
            _statusBannerMessage.value = "$matchTitle ($outcomeKey) performans kaydı eklendi"
        }
    }

    fun recordAnalysisResult(id: Long, resultStatus: String, settledScore: String = "") {
        viewModelScope.launch {
            repository.recordAnalysisResult(id, resultStatus, settledScore)
            val label = when (resultStatus) {
                PredictionResultStatus.WON -> "Kazandı"
                PredictionResultStatus.LOST -> "Kaybetti"
                PredictionResultStatus.VOID -> "İade"
                else -> "Bekliyor"
            }
            _statusBannerMessage.value = "Tahmin sonucu '$label' olarak güncellendi"
        }
    }

    fun settleAnalysisByScore(id: Long, scoreText: String) {
        viewModelScope.launch {
            val settled = repository.settleAnalysisByScore(id, scoreText)
            _statusBannerMessage.value = if (settled) {
                "Skor ($scoreText) üzerinden tahmin sonucu hesaplandı"
            } else {
                "Skor formatı geçersiz veya bu market skordan otomatik hesaplanamıyor"
            }
        }
    }

    fun evaluatePendingAnalysesWithMatchScores() {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                repository.evaluatePendingAnalysesWithMatchScores()
            }
            _statusBannerMessage.value = if (updated > 0) {
                "$updated bekleyen analiz biten API-Football maç skorlarıyla güncellendi"
            } else {
                "Biten skorla eşleşen yeni bekleyen analiz bulunamadı"
            }
        }
    }

    fun deleteSavedAnalysis(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedAnalysis(id)
        }
    }

    fun clearSavedAnalyses() {
        viewModelScope.launch {
            repository.clearSavedAnalyses()
        }
    }

    fun clearBannerMessage() {
        _statusBannerMessage.value = null
    }

    fun setAutoRefresh(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoRefresh(enabled) }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch { prefsRepo.setRefreshInterval(seconds) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkTheme(enabled) }
    }

    fun setPreferredSeason(season: Int) {
        viewModelScope.launch {
            prefsRepo.setPreferredSeason(season)
            refreshOddsNow(forceRefresh = true)
        }
    }

    fun toggleFavoriteLeague(league: String) {
        viewModelScope.launch {
            val wasPinned = league in userSettings.value.favoriteLeagues
            prefsRepo.toggleFavoriteLeague(league)
            _statusBannerMessage.value = if (wasPinned) {
                "$league sabitlenmiş liglerden çıkarıldı"
            } else {
                "$league panelin en üstüne sabitlendi"
            }
        }
    }

    fun clearFavoriteLeagues() {
        viewModelScope.launch {
            prefsRepo.clearFavoriteLeagues()
            _statusBannerMessage.value = "Tüm favori lig sabitlemeleri temizlendi"
        }
    }

    fun setLiveWatchlistNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setLiveWatchlistNotificationsEnabled(enabled)
            _statusBannerMessage.value = if (enabled) {
                "Takip edilen canlı maç bildirimleri açıldı"
            } else {
                "Takip edilen canlı maç bildirimleri duraklatıldı"
            }
        }
    }

    fun setNotifyWatchlistScoreChanges(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyWatchlistScoreChanges(enabled) }
    }

    fun setNotifyWatchlistGoals(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyWatchlistGoals(enabled) }
    }

    fun setNotifyWatchlistRedCards(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyWatchlistRedCards(enabled) }
    }

    fun setNotifyWatchlistYellowCards(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyWatchlistYellowCards(enabled) }
    }

    fun setLiveMonitorServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            if (enabled && !OddsNotificationHelper.hasNotificationPermission(ctx)) {
                _statusBannerMessage.value = "Arka plan takip servisi için önce bildirim izni verin"
                prefsRepo.setLiveMonitorServiceEnabled(false)
                return@launch
            }
            prefsRepo.setLiveMonitorServiceEnabled(enabled)
            if (enabled) {
                try {
                    LiveMatchNotificationService.start(ctx)
                    _statusBannerMessage.value = "Canlı maç takip servisi arka planda başlatıldı"
                } catch (_: Exception) {
                    prefsRepo.setLiveMonitorServiceEnabled(false)
                    _statusBannerMessage.value = "Canlı takip servisi şu anda başlatılamadı"
                }
            } else {
                LiveMatchNotificationService.stop(ctx)
                _statusBannerMessage.value = "Canlı maç takip servisi durduruldu"
            }
        }
    }

    fun checkWatchlistedLiveEventsNow() {
        viewModelScope.launch {
            _isCheckingLiveWatchlist.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    liveCoordinator.syncWatchlistedMatchesAndNotify(syncLiveFeedFirst = true)
                }
                _statusBannerMessage.value = when {
                    result.watchlistedCount == 0 ->
                        "Takip listenizde maç yok. Bildirim almak için maç kartındaki yıldız simgesine dokunun."
                    result.dispatchedEvents.isNotEmpty() ->
                        "${result.dispatchedEvents.size} yeni canlı maç olayı bildirildi!"
                    result.liveWatchlistedCount == 0 ->
                        "${result.watchlistedCount} takipteki maç izleniyor (şu an canlı olan yok)"
                    else ->
                        "${result.liveWatchlistedCount} canlı takipteki maç kontrol edildi, yeni olay yok"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _statusBannerMessage.value = e.localizedMessage ?: "Canlı takip kontrolü yapılamadı"
            } finally {
                _isCheckingLiveWatchlist.value = false
            }
        }
    }

    fun sendTestWatchlistLiveEventNotification() {
        val ctx = getApplication<Application>()
        val targetMatch = allMatches.value.firstOrNull { it.isWatchlisted } ?: allMatches.value.firstOrNull()
        val matchId = targetMatch?.id.orEmpty()
        val matchTitle = targetMatch?.let { "${it.homeTeamName} - ${it.awayTeamName}" } ?: "Örnek Canlı Maç"
        val title = "GOL! $matchTitle (24')"
        val body = "Takipteki maç canlı bildirim testi: Skor ve önemli olay akışı aktif."

        val sent = OddsNotificationHelper.sendLiveMatchEventNotification(
            context = ctx,
            notificationId = 99_201,
            matchId = matchId,
            title = title,
            body = body
        )
        _statusBannerMessage.value = if (sent) {
            "Örnek canlı maç bildirimi gönderildi"
        } else {
            "Bildirim izni verilmediği için sistem bildirimi gönderilemedi"
        }
    }

    fun clearLiveMatchEventLogs() {
        viewModelScope.launch {
            repository.clearLiveMatchEventLogs()
        }
    }

    fun updateUpcomingSearchQuery(query: String) {
        _upcomingSearchQuery.value = query
    }

    fun selectUpcomingLeague(league: String) {
        _upcomingSelectedLeague.value = league
    }

    fun resetUpcomingFilters() {
        _upcomingSearchQuery.value = ""
        _upcomingSelectedLeague.value = "Tümü"
    }

    fun refreshUpcomingMatchesFromRemote(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _isSyncingUpcoming.value = true
            _upcomingErrorMessage.value = null
            try {
                val (count, err) = withContext(Dispatchers.IO) {
                    repository.syncUpcomingFixturesWindow(daysAhead = 5, forceRefresh = forceRefresh)
                }
                _upcomingLastSyncedAtMillis.value = System.currentTimeMillis()
                if (!err.isNullOrBlank()) {
                    _upcomingErrorMessage.value = err
                    if (forceRefresh) {
                        _statusBannerMessage.value = err
                    }
                } else if (forceRefresh && count > 0) {
                    _statusBannerMessage.value = "$count yaklaşan maç Room veritabanında güncellendi"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Yaklaşan maçlar güncellenemedi"
                _upcomingErrorMessage.value = msg
                if (forceRefresh) {
                    _statusBannerMessage.value = msg
                }
            } finally {
                _isSyncingUpcoming.value = false
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val interval = FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(
                userSettings.value.backgroundSyncIntervalMinutes
            )
            prefsRepo.setBackgroundSyncEnabled(enabled)
            if (enabled) {
                FixtureSyncScheduler.schedulePeriodicSync(
                    context = ctx,
                    intervalMinutes = interval,
                    replaceExisting = true
                )
                _statusBannerMessage.value =
                    "Periyodik arka plan fikstür senkronizasyonu (${interval} dk) aktifleştirildi"
            } else {
                FixtureSyncScheduler.cancelPeriodicSync(ctx)
                _statusBannerMessage.value =
                    "Periyodik arka plan fikstür senkronizasyonu durduruldu"
            }
        }
    }

    fun setBackgroundSyncIntervalMinutes(minutes: Long) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val safeInterval = FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(minutes)
            prefsRepo.setBackgroundSyncIntervalMinutes(safeInterval)
            if (userSettings.value.backgroundSyncEnabled) {
                FixtureSyncScheduler.schedulePeriodicSync(
                    context = ctx,
                    intervalMinutes = safeInterval,
                    replaceExisting = true
                )
                _statusBannerMessage.value =
                    "Arka plan senkronizasyon aralığı $safeInterval dakika olarak güncellendi"
            }
        }
    }

    fun triggerBackgroundSyncNow() {
        val ctx = getApplication<Application>()
        val online = NetworkConnectivityObserver.isCurrentlyConnected(ctx)
        FixtureSyncScheduler.triggerImmediateSync(ctx, forceRefresh = true)
        _statusBannerMessage.value = if (online) {
            "WorkManager arka plan fikstür ve canlı skor senkronizasyonu başlatıldı"
        } else {
            "Çevrimdışı mod: Room önbelleği kullanılıyor, bağlantı geldiğinde senkronizasyon otomatik çalışacak"
        }
    }
}
