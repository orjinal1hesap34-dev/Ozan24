package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.notifications.OddsNotificationHelper
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.LiveNotificationSettingsScreen
import com.example.ui.screens.LiveOddsScreen
import com.example.ui.screens.MatchAnalyzerScreen
import com.example.ui.screens.MatchDayCalendarScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.PerformanceDashboardScreen
import com.example.ui.screens.PreMatchDatabaseScreen
import com.example.ui.screens.StandingsScreen
import com.example.ui.screens.UpcomingMatchesScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.OranRadarTheme
import com.example.ui.viewmodel.OranRadarViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private object Routes {
    const val LIVE_ODDS = "live_odds"
    const val MATCH_ANALYZER = "match_analyzer"
    const val PREMATCH_DB = "prematch_db"
    const val ALERTS = "alerts"
    const val WATCHLIST = "watchlist"
    const val PERFORMANCE = "performance_dashboard"
    const val STANDINGS = "standings"
    const val MATCH_DAY_CALENDAR = "match_day_calendar"
    const val UPCOMING_MATCHES = "upcoming_matches"
    const val LIVE_NOTIFICATION_SETTINGS = "live_notification_settings"
    const val MATCH_DETAIL = "match_detail/{matchId}"
    fun matchDetail(matchId: String) = "match_detail/$matchId"
}

private data class NavTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var deepLinkMatchId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLinkMatchId = intent?.getStringExtra(OddsNotificationHelper.EXTRA_MATCH_ID)
        enableEdgeToEdge()
        setContent {
            val viewModel: OranRadarViewModel = viewModel()
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()

            OranRadarTheme(darkTheme = settings.darkThemeEnabled) {
                OranRadarApp(
                    viewModel = viewModel,
                    deepLinkMatchId = deepLinkMatchId,
                    onDeepLinkConsumed = { deepLinkMatchId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkMatchId = intent.getStringExtra(OddsNotificationHelper.EXTRA_MATCH_ID)
    }
}

@Composable
fun OranRadarApp(
    viewModel: OranRadarViewModel,
    deepLinkMatchId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val liveUiState by viewModel.liveOddsUiState.collectAsStateWithLifecycle()
    val allMatches by viewModel.allMatches.collectAsStateWithLifecycle()
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()
    val allLeagues by viewModel.allLeagues.collectAsStateWithLifecycle()
    val allHistorical by viewModel.allHistoricalMatches.collectAsStateWithLifecycle()
    val savedAnalyses by viewModel.savedAnalyses.collectAsStateWithLifecycle()
    val allOdds by viewModel.allOdds.collectAsStateWithLifecycle()
    val allAlerts by viewModel.allAlerts.collectAsStateWithLifecycle()
    val alertLogs by viewModel.alertLogs.collectAsStateWithLifecycle()
    val allReminders by viewModel.allReminders.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val selectedAnalyzerMatchId by viewModel.selectedAnalyzerMatchId.collectAsStateWithLifecycle()
    val selectedChartMatchId by viewModel.selectedChartMatchId.collectAsStateWithLifecycle()
    val liveChartHistory by viewModel.liveChartHistory.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val isSyncingDetails by viewModel.isSyncingDetails.collectAsStateWithLifecycle()
    val matchDetailUiState by viewModel.matchDetailUiState.collectAsStateWithLifecycle()
    val databaseUiState by viewModel.databaseUiState.collectAsStateWithLifecycle()
    val aiAnalysisState by viewModel.aiAnalysisState.collectAsStateWithLifecycle()
    val quickAnalysisState by viewModel.quickAnalysisState.collectAsStateWithLifecycle()
    val performanceSummary by viewModel.userPerformanceSummary.collectAsStateWithLifecycle()
    val standingsUiState by viewModel.standingsUiState.collectAsStateWithLifecycle()
    val matchDayCalendarUiState by viewModel.matchDayCalendarUiState.collectAsStateWithLifecycle()
    val liveMatchEventLogs by viewModel.liveMatchEventLogs.collectAsStateWithLifecycle()
    val isLiveMonitorServiceRunning by viewModel.isLiveMonitorServiceRunning.collectAsStateWithLifecycle()
    val isCheckingLiveWatchlist by viewModel.isCheckingLiveWatchlist.collectAsStateWithLifecycle()
    val isDeviceOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()
    val backgroundSyncWorkState by viewModel.backgroundSyncWorkState.collectAsStateWithLifecycle()
    val watchlistedMatchesCount = remember(allMatches) { allMatches.count { it.isWatchlisted } }

    LaunchedEffect(deepLinkMatchId) {
        deepLinkMatchId?.let { matchId ->
            if (matchId.isNotBlank()) {
                viewModel.selectAnalyzerMatch(matchId)
                navController.navigate(Routes.matchDetail(matchId)) {
                    launchSingleTop = true
                }
            }
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val activeAlertCount = remember(allAlerts, allReminders) {
        allAlerts.count { it.isActive } + allReminders.count { it.isEnabled && !it.isTriggered }
    }
    val remindersByMatchId = remember(allReminders) {
        allReminders.associateBy { it.matchId }
    }

    val navItems = remember {
        listOf(
            NavTabItem(
                route = Routes.LIVE_ODDS,
                labelRes = R.string.nav_live_odds,
                selectedIcon = Icons.Filled.Sensors,
                unselectedIcon = Icons.Outlined.Sensors,
                testTag = "nav_tab_live"
            ),
            NavTabItem(
                route = Routes.MATCH_ANALYZER,
                labelRes = R.string.nav_match_analyzer,
                selectedIcon = Icons.Filled.Analytics,
                unselectedIcon = Icons.Outlined.Analytics,
                testTag = "nav_tab_analyzer"
            ),
            NavTabItem(
                route = Routes.PREMATCH_DB,
                labelRes = R.string.nav_prematch_db,
                selectedIcon = Icons.Filled.Storage,
                unselectedIcon = Icons.Outlined.Storage,
                testTag = "nav_tab_db"
            ),
            NavTabItem(
                route = Routes.ALERTS,
                labelRes = R.string.nav_alerts,
                selectedIcon = Icons.Filled.NotificationsActive,
                unselectedIcon = Icons.Outlined.Notifications,
                testTag = "nav_tab_alerts"
            ),
            NavTabItem(
                route = Routes.WATCHLIST,
                labelRes = R.string.nav_saved_watchlist,
                selectedIcon = Icons.Filled.Bookmarks,
                unselectedIcon = Icons.Outlined.Bookmarks,
                testTag = "nav_tab_watchlist"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in navItems.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Routes.LIVE_ODDS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    if (item.route == Routes.ALERTS && activeAlertCount > 0) {
                                        BadgedBox(
                                            badge = { Badge { Text("$activeAlertCount") } }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Routes.LIVE_ODDS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    if (item.route == Routes.ALERTS && activeAlertCount > 0) {
                                        BadgedBox(
                                            badge = { Badge { Text("$activeAlertCount") } }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.LIVE_ODDS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.LIVE_ODDS) {
                        LiveOddsScreen(
                            uiState = liveUiState,
                            chartMatches = allMatches,
                            selectedChartMatchId = selectedChartMatchId,
                            chartHistory = liveChartHistory,
                            onSelectChartMatch = viewModel::selectChartMatch,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectStatusFilter = viewModel::selectStatusFilter,
                            onSelectCountryFilter = viewModel::selectCountryFilter,
                            onSelectLeagueFilter = viewModel::selectLeagueFilter,
                            onSelectOddsTargetOutcome = viewModel::selectOddsTargetOutcome,
                            onOddsRangeChange = viewModel::updateOddsRangeFilter,
                            onResetAllFilters = viewModel::resetAllLiveFilters,
                            onToggleFavoriteLeague = viewModel::toggleFavoriteLeague,
                            onClearFavoriteLeagues = viewModel::clearFavoriteLeagues,
                            remindersByMatchId = remindersByMatchId,
                            onSaveMatchReminder = viewModel::saveMatchReminder,
                            onDeleteMatchReminder = viewModel::deleteMatchReminder,
                            quickAnalysisState = quickAnalysisState,
                            onQuickAnalysis = viewModel::runQuickAnalysis,
                            onDismissQuickAnalysis = viewModel::dismissQuickAnalysis,
                            onSaveQuickPick = viewModel::saveQuickValueAssessment,
                            performanceWinRatePct = performanceSummary.winRatePct,
                            performanceDecidedCount = performanceSummary.decidedCount,
                            onOpenPerformancePanel = {
                                navController.navigate(Routes.PERFORMANCE) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenStandings = {
                                val firstActiveLeague = liveUiState.matchCards
                                    .firstOrNull { it.match.leagueId > 0 }?.match
                                if (firstActiveLeague != null) {
                                    viewModel.selectStandingsLeague(
                                        leagueId = firstActiveLeague.leagueId,
                                        season = firstActiveLeague.season.takeIf { it > 2000 }
                                    )
                                } else {
                                    viewModel.loadStandings(forceRefresh = false)
                                }
                                navController.navigate(Routes.STANDINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenCalendar = {
                                viewModel.openUpcomingCalendar(forceRefresh = false)
                                navController.navigate(Routes.MATCH_DAY_CALENDAR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenUpcoming = {
                                navController.navigate(Routes.UPCOMING_MATCHES) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenDatabaseTab = {
                                navController.navigate(Routes.PREMATCH_DB) {
                                    popUpTo(Routes.LIVE_ODDS) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onRefreshClick = { viewModel.refreshOddsNow(forceRefresh = true) },
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onMatchClick = { matchId ->
                                viewModel.selectAnalyzerMatch(matchId)
                                navController.navigate(Routes.matchDetail(matchId))
                            }
                        )
                    }

                    composable(Routes.MATCH_ANALYZER) {
                        val bundle by viewModel.observeMatchBundle(selectedAnalyzerMatchId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        MatchAnalyzerScreen(
                            allMatches = allMatches,
                            selectedMatchId = selectedAnalyzerMatchId,
                            matchBundle = bundle,
                            isLoading = liveUiState.isLoading,
                            isSyncing = liveUiState.isSyncing || isSyncingDetails,
                            onSelectMatch = viewModel::selectAnalyzerMatch,
                            onUpdateOdd = viewModel::updateCustomOdd,
                            onSaveAnalysis = viewModel::saveOutcomeAnalysis,
                            onCreateAlert = viewModel::createOddsAlert,
                            aiAnalysisState = aiAnalysisState,
                            onRunAiAnalysis = viewModel::runAiMatchAnalysis,
                            onRunCustomAiAnalysis = viewModel::runCustomAiMatchAnalysis
                        )
                    }

                    composable(Routes.PREMATCH_DB) {
                        PreMatchDatabaseScreen(
                            teams = allTeams,
                            leagues = allLeagues,
                            historicalMatches = allHistorical,
                            preferredSeason = settings.preferredSeason,
                            isSyncing = liveUiState.isSyncing || isSyncingDetails,
                            dbUiState = databaseUiState,
                            onSyncLeagueSeason = viewModel::syncLeagueAndSeason,
                            onRefreshTeamRecent = viewModel::loadTeamRecentMatches,
                            onSimulateMatchup = viewModel::analyzeCustomMatchup,
                            onOpenStandings = { leagueId, season ->
                                if (leagueId != null && leagueId > 0) {
                                    viewModel.selectStandingsLeague(leagueId, season)
                                } else {
                                    viewModel.loadStandings(forceRefresh = false)
                                }
                                navController.navigate(Routes.STANDINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenCalendar = {
                                viewModel.openUpcomingCalendar(forceRefresh = false)
                                navController.navigate(Routes.MATCH_DAY_CALENDAR) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(Routes.ALERTS) {
                        AlertsScreen(
                            alerts = allAlerts,
                            alertLogs = alertLogs,
                            reminders = allReminders,
                            matches = allMatches,
                            allOdds = allOdds,
                            watchlistedCount = watchlistedMatchesCount,
                            liveWatchlistNotificationsEnabled = settings.liveWatchlistNotificationsEnabled,
                            isLiveMonitorServiceRunning = isLiveMonitorServiceRunning,
                            onOpenLiveNotificationSettings = {
                                navController.navigate(Routes.LIVE_NOTIFICATION_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenMatchCalendar = {
                                viewModel.openUpcomingCalendar(forceRefresh = false)
                                navController.navigate(Routes.MATCH_DAY_CALENDAR) {
                                    launchSingleTop = true
                                }
                            },
                            onCreateAlert = viewModel::createOddsAlert,
                            onToggleAlert = viewModel::toggleAlertActive,
                            onDeleteAlert = viewModel::deleteAlert,
                            onSaveMatchReminder = viewModel::saveMatchReminder,
                            onToggleMatchReminder = viewModel::toggleMatchReminder,
                            onDeleteMatchReminder = viewModel::deleteMatchReminder,
                            onTestMatchReminder = viewModel::sendMatchReminderTestPush,
                            onClearLogs = viewModel::clearAlertLogs,
                            onCheckNow = { viewModel.refreshOddsNow(forceRefresh = true) },
                            onSendTestPush = viewModel::sendTestPushNotification,
                            onOpenMatch = { matchId ->
                                if (matchId.isNotBlank()) {
                                    viewModel.selectAnalyzerMatch(matchId)
                                    navController.navigate(Routes.matchDetail(matchId))
                                }
                            }
                        )
                    }

                    composable(Routes.WATCHLIST) {
                        WatchlistScreen(
                            savedAnalyses = savedAnalyses,
                            settings = settings,
                            performanceSummary = performanceSummary,
                            watchlistedMatchesCount = watchlistedMatchesCount,
                            isLiveMonitorServiceRunning = isLiveMonitorServiceRunning,
                            onOpenLiveNotificationSettings = {
                                navController.navigate(Routes.LIVE_NOTIFICATION_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenPerformancePanel = {
                                navController.navigate(Routes.PERFORMANCE) {
                                    launchSingleTop = true
                                }
                            },
                            onRecordResult = viewModel::recordAnalysisResult,
                            onDeleteAnalysis = viewModel::deleteSavedAnalysis,
                            onClearAll = viewModel::clearSavedAnalyses,
                            onToggleAutoRefresh = viewModel::setAutoRefresh,
                            onSelectRefreshInterval = viewModel::setRefreshInterval,
                            onToggleDarkTheme = viewModel::setDarkTheme,
                            onSelectPreferredSeason = viewModel::setPreferredSeason,
                            onSyncNow = { viewModel.refreshOddsNow(forceRefresh = true) },
                            isDeviceOnline = isDeviceOnline,
                            backgroundSyncWorkState = backgroundSyncWorkState,
                            onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                            onSelectBackgroundSyncInterval = viewModel::setBackgroundSyncIntervalMinutes,
                            onTriggerBackgroundSyncNow = viewModel::triggerBackgroundSyncNow
                        )
                    }

                    composable(Routes.LIVE_NOTIFICATION_SETTINGS) {
                        LiveNotificationSettingsScreen(
                            settings = settings,
                            allMatches = allMatches,
                            eventLogs = liveMatchEventLogs,
                            isServiceRunning = isLiveMonitorServiceRunning,
                            isCheckingNow = isCheckingLiveWatchlist,
                            onBack = { navController.popBackStack() },
                            onToggleMasterEnabled = viewModel::setLiveWatchlistNotificationsEnabled,
                            onToggleScoreChanges = viewModel::setNotifyWatchlistScoreChanges,
                            onToggleGoals = viewModel::setNotifyWatchlistGoals,
                            onToggleRedCards = viewModel::setNotifyWatchlistRedCards,
                            onToggleYellowCards = viewModel::setNotifyWatchlistYellowCards,
                            onToggleServiceEnabled = viewModel::setLiveMonitorServiceEnabled,
                            onSelectRefreshInterval = viewModel::setRefreshInterval,
                            onCheckNow = viewModel::checkWatchlistedLiveEventsNow,
                            onSendTestNotification = viewModel::sendTestWatchlistLiveEventNotification,
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onOpenMatch = { matchId ->
                                if (matchId.isNotBlank()) {
                                    viewModel.selectAnalyzerMatch(matchId)
                                    navController.navigate(Routes.matchDetail(matchId)) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onClearEventLogs = viewModel::clearLiveMatchEventLogs
                        )
                    }

                    composable(Routes.PERFORMANCE) {
                        PerformanceDashboardScreen(
                            summary = performanceSummary,
                            savedAnalyses = savedAnalyses,
                            allMatches = allMatches,
                            onBack = { navController.popBackStack() },
                            onRecordResult = viewModel::recordAnalysisResult,
                            onSettleByScore = viewModel::settleAnalysisByScore,
                            onEvaluateWithMatchScores = viewModel::evaluatePendingAnalysesWithMatchScores,
                            onAddManualPrediction = viewModel::saveManualPredictionResult,
                            onDeleteAnalysis = viewModel::deleteSavedAnalysis
                        )
                    }

                    composable(Routes.STANDINGS) {
                        StandingsScreen(
                            uiState = standingsUiState,
                            allMatches = allMatches,
                            historicalMatches = allHistorical,
                            onBack = { navController.popBackStack() },
                            onSelectLeague = viewModel::selectStandingsLeague,
                            onSelectSeason = viewModel::selectStandingsSeason,
                            onRefresh = { viewModel.loadStandings(forceRefresh = true) },
                            onOpenMatch = { matchId ->
                                viewModel.selectAnalyzerMatch(matchId)
                                navController.navigate(Routes.matchDetail(matchId)) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(Routes.MATCH_DAY_CALENDAR) {
                        MatchDayCalendarScreen(
                            uiState = matchDayCalendarUiState,
                            onBack = { navController.popBackStack() },
                            onSelectDate = { dateIso -> viewModel.selectCalendarDate(dateIso, forceRefresh = false) },
                            onRefreshDate = viewModel::refreshSelectedCalendarDate,
                            onSelectFilter = viewModel::selectCalendarFilter,
                            onSelectLeague = viewModel::selectCalendarLeague,
                            onSelectGrouping = viewModel::selectCalendarGrouping,
                            onSearchChange = viewModel::updateCalendarSearchQuery,
                            onLoadMatchHistory = viewModel::loadMatchHistoricalPerspective,
                            onOpenMatch = { matchId ->
                                viewModel.selectAnalyzerMatch(matchId)
                                navController.navigate(Routes.matchDetail(matchId)) {
                                    launchSingleTop = true
                                }
                            },
                            onSelectViewMode = viewModel::selectCalendarViewMode,
                            onStepMonth = viewModel::stepCalendarMonth,
                            onSelectQuickReminderMinutes = viewModel::selectQuickReminderLeadMinutes,
                            onQuickToggleReminder = viewModel::quickToggleMatchReminder,
                            onSaveCustomReminder = viewModel::saveMatchReminder,
                            onDeleteReminder = viewModel::deleteMatchReminder
                        )
                    }

                    composable(Routes.UPCOMING_MATCHES) {
                        UpcomingMatchesScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenMatch = { matchId ->
                                if (matchId.isNotBlank()) {
                                    viewModel.selectAnalyzerMatch(matchId)
                                    navController.navigate(Routes.matchDetail(matchId)) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onOpenCalendar = {
                                viewModel.openUpcomingCalendar(forceRefresh = false)
                                navController.navigate(Routes.MATCH_DAY_CALENDAR) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.MATCH_DETAIL,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId").orEmpty()
                        LaunchedEffect(matchId) {
                            if (matchId.isNotBlank()) {
                                viewModel.loadMatchDetails(matchId, forceRefresh = false)
                            }
                        }
                        val bundle by viewModel.observeMatchBundle(matchId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val history by viewModel.observeOddsHistory(matchId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val matchReminder by viewModel.observeMatchReminder(matchId)
                            .collectAsStateWithLifecycle(initialValue = null)

                        LaunchedEffect(
                            matchId,
                            bundle?.match?.isLive,
                            settings.autoRefreshEnabled,
                            settings.refreshIntervalSec
                        ) {
                            if (matchId.isNotBlank() &&
                                bundle?.match?.isLive == true &&
                                settings.autoRefreshEnabled
                            ) {
                                val intervalMs = settings.refreshIntervalSec.coerceAtLeast(30) * 1000L
                                while (isActive) {
                                    delay(intervalMs)
                                    viewModel.loadMatchDetails(matchId, forceRefresh = false)
                                }
                            }
                        }

                        MatchDetailScreen(
                            bundle = bundle,
                            oddsHistory = history,
                            allHistoricalMatches = allHistorical,
                            matchReminder = matchReminder,
                            isSyncingDetails = isSyncingDetails,
                            detailUiState = matchDetailUiState,
                            onBack = { navController.popBackStack() },
                            onRefresh = { viewModel.loadMatchDetails(matchId, forceRefresh = true) },
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onUpdateOdd = viewModel::updateCustomOdd,
                            onSaveAnalysis = viewModel::saveOutcomeAnalysis,
                            onCreateAlert = viewModel::createOddsAlert,
                            onSaveMatchReminder = viewModel::saveMatchReminder,
                            onToggleMatchReminder = viewModel::toggleMatchReminder,
                            onDeleteMatchReminder = viewModel::deleteMatchReminder,
                            aiAnalysisState = aiAnalysisState,
                            onRunAiAnalysis = { ctx -> viewModel.runAiMatchAnalysis(matchId, ctx) },
                            onOpenStandings = { leagueId, season ->
                                viewModel.selectStandingsLeague(
                                    leagueId = leagueId,
                                    season = season.takeIf { it > 2000 }
                                )
                                navController.navigate(Routes.STANDINGS) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
