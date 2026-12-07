package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ApiPredictionEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchInjuryEntity
import com.example.data.local.MatchLineupEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.MatchStatisticsEntity
import com.example.data.local.OddsHistoryEntity
import com.example.data.repository.MatchFullBundle
import com.example.domain.ai.AiAnalysisContext
import com.example.domain.ai.AiAnalysisUiState
import com.example.domain.analytics.EarlyGoalPotentialCalculator
import com.example.domain.analytics.HeadToHeadComparisonProcessor
import com.example.domain.analytics.OddsTimeWindow
import com.example.domain.analytics.OutcomeAnalysis
import com.example.notifications.MatchReminderCalculator
import com.example.ui.components.AiMatchAnalystPanel
import com.example.ui.components.BookmakerTag
import com.example.ui.components.CreateOddsAlertDialog
import com.example.ui.components.EarlyGoalPotentialCard
import com.example.ui.components.FormPillsRow
import com.example.ui.components.GameDominanceCard
import com.example.ui.components.GoalTrendsChartCard
import com.example.ui.components.H2HSummaryDistributionCard
import com.example.ui.components.LiveOddsMovementChartCard
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.MatchDetailSectionShimmerCard
import com.example.ui.components.MatchDetailShimmerSkeleton
import com.example.ui.components.MatchReminderDialog
import com.example.ui.components.NoDataFoundCard
import com.example.ui.components.OddsValuePill
import com.example.ui.components.PoissonScoreHeatmap
import com.example.ui.components.SideBySideStatsChartCard
import com.example.ui.components.formatOdd
import com.example.ui.viewmodel.MatchDetailUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MatchDetailScreen(
    bundle: MatchFullBundle?,
    oddsHistory: List<OddsHistoryEntity>,
    allHistoricalMatches: List<HistoricalMatchEntity> = emptyList(),
    matchReminder: MatchReminderEntity? = null,
    isSyncingDetails: Boolean = false,
    detailUiState: MatchDetailUiState = MatchDetailUiState(),
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleWatchlist: (MatchEntity) -> Unit,
    onUpdateOdd: (Long, Double) -> Unit,
    onSaveAnalysis: (String, OutcomeAnalysis) -> Unit,
    onCreateAlert: (
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onSaveMatchReminder: (MatchEntity, Int, String) -> Unit = { _, _, _ -> },
    onToggleMatchReminder: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteMatchReminder: (String) -> Unit = {},
    aiAnalysisState: AiAnalysisUiState = AiAnalysisUiState.Idle,
    onRunAiAnalysis: (AiAnalysisContext) -> Unit = {},
    onOpenStandings: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val activeSyncing = isSyncingDetails || detailUiState.isLoading || detailUiState.isRefreshing
    if (bundle == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (activeSyncing) {
                MatchDetailShimmerSkeleton(
                    loadingText = detailUiState.loadingMessage,
                    modifier = Modifier.widthIn(max = 840.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    NoDataFoundCard(
                        title = detailUiState.emptyMessage,
                        subtitle = detailUiState.errorMessage ?: "Maç verisi API-Football üzerinden bulunamadı.",
                        primaryActionLabel = "Tekrar Dene",
                        onPrimaryAction = onRefresh,
                        secondaryActionLabel = "Geri Dön",
                        onSecondaryAction = onBack,
                        testTagName = "match_detail_no_data_card",
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSparklineOutcome by remember { mutableStateOf("1") }
    var selectedOddsCat by remember { mutableStateOf("Tümü") }
    var editingOutcome by remember { mutableStateOf<OutcomeAnalysis?>(null) }
    var alertTargetOutcome by remember { mutableStateOf<Pair<String, Double>?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val match = bundle.match
    val matchTitle = "${match.homeTeamName} - ${match.awayTeamName}"
    val earlyGoalPotential = remember(match, bundle.homeTeam, bundle.awayTeam) {
        EarlyGoalPotentialCalculator.evaluate(match, bundle.homeTeam, bundle.awayTeam)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            // Top Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "#${match.matchCode} • ${match.league}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$matchTitle ${if (match.isLive || match.statusLabel == "BİTTİ") "(${match.homeScore}-${match.awayScore})" else ""}",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    val defaultOdd = (bundle.allOdds.firstOrNull { it.outcomeKey == "1" }
                                        ?: bundle.allOdds.firstOrNull())?.odds ?: 1.80
                                    alertTargetOutcome = "MS_1" to defaultOdd
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("detail_add_alert_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAlert,
                                    contentDescription = "Oran alarmı kur",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                            IconButton(
                                onClick = { onToggleWatchlist(match) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (match.isWatchlisted) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Takibe al",
                                    tint = if (match.isWatchlisted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (match.isLive) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            LivePulseBadge(minute = match.minute)
                        }
                    } else if (match.statusLabel != "BİTTİ") {
                        MatchDetailReminderStrip(
                            match = match,
                            reminder = matchReminder,
                            onOpenDialog = { showReminderDialog = true },
                            onToggle = { enabled -> onToggleMatchReminder(match.id, enabled) }
                        )
                    }

                    if (match.leagueId > 0) {
                        Surface(
                            onClick = { onOpenStandings(match.leagueId, match.season) },
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("open_standings_from_detail_btn")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Leaderboard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = "${match.league} Puan Durumu Tablosu",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (activeSyncing) {
                LoadingStatusBanner(
                    message = detailUiState.loadingMessage,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Oran Takibi", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("detail_tab_odds")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Oran Analizi", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("detail_tab_value_analysis")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Maç DB", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("detail_tab_stats")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("AI Rapor", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("detail_tab_ai_analyst")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (match.isLive) {
                            item(key = "live_game_dominance") {
                                GameDominanceCard(
                                    stats = bundle.matchStats,
                                    homeName = bundle.homeTeam?.shortName ?: match.homeTeamName,
                                    awayName = bundle.awayTeam?.shortName ?: match.awayTeamName,
                                    isLive = true,
                                    isSyncing = activeSyncing,
                                    onRefresh = onRefresh,
                                    testTagName = "live_game_dominance_card"
                                )
                            }
                        }

                        if (earlyGoalPotential.showAlertWarning ||
                            (!match.isLive && match.statusLabel != "BİTTİ") ||
                            (match.isLive && match.minute <= 15)
                        ) {
                            item(key = "detail_early_goal_tab0") {
                                EarlyGoalPotentialCard(
                                    result = earlyGoalPotential,
                                    homeName = bundle.homeTeam?.shortName ?: match.homeTeamName,
                                    awayName = bundle.awayTeam?.shortName ?: match.awayTeamName,
                                    isSyncing = activeSyncing,
                                    onRefresh = onRefresh,
                                    testTagName = "detail_early_goal_card_tab0"
                                )
                            }
                        }

                        item {
                            LiveOddsMovementChartCard(
                                history = oddsHistory,
                                selectedOutcome = selectedSparklineOutcome,
                                onSelectOutcome = { selectedSparklineOutcome = it },
                                matchTitle = matchTitle,
                                isLiveMatch = match.isLive,
                                kickoffEpochMillis = match.kickoffEpochMillis.takeIf { it > 0L },
                                matchMinute = match.minute,
                                defaultTimeWindow = if (match.isLive || match.statusLabel == "BİTTİ") {
                                    OddsTimeWindow.SINCE_KICKOFF
                                } else {
                                    OddsTimeWindow.ALL
                                }
                            )
                        }

                        if (bundle.allOdds.isEmpty() && activeSyncing) {
                            item(key = "detail_odds_shimmer") {
                                MatchDetailSectionShimmerCard(
                                    title = "API-Football Oranları",
                                    loadingText = detailUiState.loadingMessage
                                )
                            }
                        } else {
                            val sharedCategories = listOf(
                                "MS" to "Maç Sonucu (1 - X - 2)",
                                "ALT_UST" to "2.5 Alt / Üst",
                                "KG" to "Karşılıklı Gol (KG)"
                            )
                            items(sharedCategories) { (cat, title) ->
                                MultiBookmakerMarketCard(
                                    title = title,
                                    odds = bundle.allOdds.filter {
                                        it.marketCategory == cat &&
                                            (cat != "ALT_UST" || it.outcomeKey.startsWith("2.5"))
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    val cats = listOf("Tümü", "MS", "ALT_UST", "KG", "CIFTE_SANS", "IY_MS", "HANDIKAP", "KORNER", "KART", "SKOR")
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            MatchModelSummaryCard(bundle = bundle)
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                cats.forEach { c ->
                                    FilterChip(
                                        selected = selectedOddsCat == c,
                                        onClick = { selectedOddsCat = c },
                                        label = { Text(c, style = MaterialTheme.typography.labelMedium) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }
                        }
                        val itemsList = if (selectedOddsCat == "Tümü") {
                            bundle.model.outcomeAnalyses
                        } else {
                            bundle.model.outcomeAnalyses.filter { it.marketCategory == selectedOddsCat }
                        }
                        if (itemsList.isEmpty()) {
                            item {
                                if (activeSyncing && bundle.allOdds.isEmpty()) {
                                    MatchDetailSectionShimmerCard(
                                        title = "Oran & Değer Analizi",
                                        loadingText = detailUiState.loadingMessage
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (bundle.allOdds.isEmpty()) {
                                                "Veri bulunamadı. Bu maç için API-Football'dan oran verisi henüz sağlanmadı."
                                            } else {
                                                "Seçili kategoride veri bulunamadı."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            items(itemsList, key = { "${it.oddId}_${it.outcomeKey}" }) { analysis ->
                                OutcomeAnalysisCard(
                                    analysis = analysis,
                                    onEditOdd = { editingOutcome = analysis },
                                    onSave = { onSaveAnalysis(matchTitle, analysis) },
                                    onSetAlert = {
                                        alertTargetOutcome = "${analysis.marketCategory}_${analysis.outcomeKey}" to analysis.bookmakerOdds
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    val h2hSnapshot = if (bundle.homeTeam != null && bundle.awayTeam != null) {
                        val sourceHistory = allHistoricalMatches.ifEmpty { bundle.h2hMatches }
                        remember(bundle.homeTeam, bundle.awayTeam, sourceHistory) {
                            HeadToHeadComparisonProcessor.buildSnapshot(
                                homeTeam = bundle.homeTeam,
                                awayTeam = bundle.awayTeam,
                                historicalMatches = sourceHistory
                            )
                        }
                    } else {
                        null
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (match.isLive || bundle.matchStats != null) {
                            item(key = "stats_game_dominance") {
                                GameDominanceCard(
                                    stats = bundle.matchStats,
                                    homeName = bundle.homeTeam?.shortName ?: match.homeTeamName,
                                    awayName = bundle.awayTeam?.shortName ?: match.awayTeamName,
                                    isLive = match.isLive,
                                    isSyncing = activeSyncing,
                                    onRefresh = onRefresh,
                                    testTagName = "stats_game_dominance_card"
                                )
                            }
                        }

                        if (bundle.matchStats != null) {
                            item {
                                MatchStatisticsSummaryCard(
                                    stats = bundle.matchStats,
                                    match = match,
                                    homeLabel = bundle.homeTeam?.shortName ?: "EV",
                                    awayLabel = bundle.awayTeam?.shortName ?: "DEP",
                                    isLive = match.isLive
                                )
                            }
                        } else if (activeSyncing) {
                            item(key = "detail_stats_shimmer") {
                                MatchDetailSectionShimmerCard(
                                    title = "Maç İstatistikleri & Hakem",
                                    loadingText = detailUiState.loadingMessage
                                )
                            }
                        } else {
                            item {
                                RefereeAndVenueCard(match = match)
                            }
                        }

                        item {
                            if (bundle.apiPrediction == null && activeSyncing) {
                                MatchDetailSectionShimmerCard(
                                    title = "API-Football Tahmin Verileri",
                                    loadingText = detailUiState.loadingMessage
                                )
                            } else {
                                ApiFootballPredictionCard(prediction = bundle.apiPrediction)
                            }
                        }

                        item {
                            if (bundle.lineups.isEmpty() && activeSyncing) {
                                MatchDetailSectionShimmerCard(
                                    title = "İlk 11 & Kadrolar",
                                    loadingText = detailUiState.loadingMessage
                                )
                            } else {
                                MatchLineupsCard(lineups = bundle.lineups)
                            }
                        }

                        item {
                            if (bundle.injuries.isEmpty() && activeSyncing) {
                                MatchDetailSectionShimmerCard(
                                    title = "Sakat & Cezalı Oyuncular",
                                    loadingText = detailUiState.loadingMessage
                                )
                            } else {
                                MatchInjuriesCard(injuries = bundle.injuries)
                            }
                        }

                        item(key = "detail_early_goal_tab2") {
                            EarlyGoalPotentialCard(
                                result = earlyGoalPotential,
                                homeName = bundle.homeTeam?.shortName ?: match.homeTeamName,
                                awayName = bundle.awayTeam?.shortName ?: match.awayTeamName,
                                isSyncing = activeSyncing,
                                onRefresh = onRefresh,
                                testTagName = "detail_early_goal_card_tab2"
                            )
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Takım Form & Gol Özeti", style = MaterialTheme.typography.titleMedium)
                                    val h = bundle.homeTeam
                                    if (h != null && h.played > 0) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${h.name} (Ev)", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Ort.Gol: ${h.xgForAvg} | Ev Gol: ${h.homeGoalsForAvg} | ${h.points} Puan",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            FormPillsRow(h.formString)
                                        }
                                    } else {
                                        Text(
                                            text = "${match.homeTeamName}: Detaylı puan durumu istatistiği henüz yüklenmedi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    val a = bundle.awayTeam
                                    if (a != null && a.played > 0) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${a.name} (Dep)", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Ort.Gol: ${a.xgForAvg} | Dep Gol: ${a.awayGoalsForAvg} | ${a.points} Puan",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            FormPillsRow(a.formString)
                                        }
                                    } else {
                                        Text(
                                            text = "${match.awayTeamName}: Detaylı puan durumu istatistiği henüz yüklenmedi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (h2hSnapshot != null) {
                            item {
                                H2HSummaryDistributionCard(snapshot = h2hSnapshot)
                            }
                            item {
                                SideBySideStatsChartCard(snapshot = h2hSnapshot)
                            }
                            item {
                                GoalTrendsChartCard(snapshot = h2hSnapshot)
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Box(modifier = Modifier.padding(14.dp)) {
                                    PoissonScoreHeatmap(
                                        homeName = bundle.homeTeam?.shortName ?: "EV",
                                        awayName = bundle.awayTeam?.shortName ?: "DEP",
                                        matrix = bundle.model.scoreMatrix
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Kafa Kafaya (H2H) Geçmiş Maçlar (${bundle.h2hMatches.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (bundle.h2hMatches.isEmpty()) {
                            item {
                                if (activeSyncing) {
                                    MatchDetailSectionShimmerCard(
                                        title = "Kafa Kafaya (H2H) Geçmiş Maçlar",
                                        loadingText = detailUiState.loadingMessage
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Veri bulunamadı. Kayıtlı H2H maçı yok.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            items(bundle.h2hMatches, key = { it.id }) { h ->
                                HistoricalMatchRowCard(record = h)
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            AiMatchAnalystPanel(
                                matchTitle = matchTitle,
                                uiState = aiAnalysisState,
                                onRunAnalysis = onRunAiAnalysis
                            )
                        }
                    }
                }
            }
        }
    }

    alertTargetOutcome?.let { (catAndOutcome, currentOdd) ->
        val splitIdx = catAndOutcome.lastIndexOf('_')
        val cat = if (splitIdx > 0) catAndOutcome.substring(0, splitIdx) else "MS"
        val outcome = if (splitIdx > 0) catAndOutcome.substring(splitIdx + 1) else "1"
        val initialBookmaker = bundle.allOdds.firstOrNull { it.outcomeKey == outcome }?.bookmaker
            ?: bundle.allOdds.firstOrNull()?.bookmaker
            ?: "Tümü"
        CreateOddsAlertDialog(
            matches = listOf(match),
            allOdds = bundle.allOdds,
            initialMatchId = match.id,
            initialBookmaker = initialBookmaker,
            initialMarketCategory = cat,
            initialOutcomeKey = outcome,
            initialOdds = currentOdd,
            onDismiss = { alertTargetOutcome = null },
            onConfirm = { matchId, title, bookmaker, category, outKey, alertType, threshold, current ->
                onCreateAlert(matchId, title, bookmaker, category, outKey, alertType, threshold, current)
                alertTargetOutcome = null
            }
        )
    }

    editingOutcome?.let { target ->
        var input by remember { mutableStateOf(formatOdd(target.bookmakerOdds)) }
        val parsed = input.replace(",", ".").toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { editingOutcome = null },
            title = { Text("${target.bookmaker} Oranı Güncelle") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("${target.outcomeKey} Oranı") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (parsed != null && parsed >= 1.02) {
                            onUpdateOdd(target.oddId, parsed)
                            editingOutcome = null
                        }
                    },
                    enabled = parsed != null && parsed >= 1.02
                ) { Text("Güncelle") }
            },
            dismissButton = {
                TextButton(onClick = { editingOutcome = null }) { Text("İptal") }
            }
        )
    }

    if (showReminderDialog) {
        MatchReminderDialog(
            matches = listOf(match),
            initialMatch = match,
            existingReminder = matchReminder,
            onDismiss = { showReminderDialog = false },
            onConfirm = { targetMatch, minutes, note ->
                onSaveMatchReminder(targetMatch, minutes, note)
                showReminderDialog = false
            },
            onDelete = onDeleteMatchReminder
        )
    }
}

@Composable
private fun RefereeAndVenueCard(match: MatchEntity) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text("Hakem, Stadyum & Maç İstatistikleri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            val refText = match.refereeName.ifBlank { "Veri bulunamadı" }
            val venueText = listOf(match.venueName, match.venueCity).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Veri bulunamadı" }
            val roundText = match.round.ifBlank { "-" }
            Text("Hakem: $refText", style = MaterialTheme.typography.bodySmall)
            Text("Stadyum: $venueText", style = MaterialTheme.typography.bodySmall)
            Text("Tur: $roundText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "Maç içi detaylı şut/topla oynama istatistiği henüz bulunamadı.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ApiFootballPredictionCard(prediction: ApiPredictionEntity?) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("api_football_prediction_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.QueryStats,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text("API-Football Tahmin Verileri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            if (prediction == null) {
                Text(
                    text = "Bu maç için API-Football tahmin verisi bulunamadı.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (prediction.adviceText.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Öneri: ${prediction.adviceText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (prediction.winnerTeamName.isNotBlank()) {
                    Text(
                        text = "Favori: ${prediction.winnerTeamName} ${if (prediction.winnerComment.isNotBlank()) "(${prediction.winnerComment})" else ""}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricBox("1 / X / 2 %", "${prediction.homeWinPct} / ${prediction.drawPct} / ${prediction.awayWinPct}", Modifier.weight(1.2f))
                    StatMetricBox("Form %", "${prediction.formHomePct} vs ${prediction.formAwayPct}", Modifier.weight(1f))
                    StatMetricBox("Hücum %", "${prediction.attackHomePct} vs ${prediction.attackAwayPct}", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MatchLineupsCard(lineups: List<MatchLineupEntity>) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("match_lineups_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text("İlk 11 & Kadrolar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            if (lineups.isEmpty()) {
                Text(
                    text = "İlk 11 ve kadro verisi henüz bulunamadı (genellikle maç saatine yakın yayınlanır).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                lineups.forEachIndexed { idx, lineup ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "${lineup.teamName} • Diziliş: ${lineup.formation.ifBlank { "-" }} • T.D.: ${lineup.coachName.ifBlank { "-" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val starters = parseLineupPlayers(lineup.startXiSerialized)
                    val subs = parseLineupPlayers(lineup.substitutesSerialized)
                    if (starters.isNotEmpty()) {
                        Text(
                            text = "İlk 11: ${starters.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (subs.isNotEmpty()) {
                        Text(
                            text = "Yedekler: ${subs.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun parseLineupPlayers(serialized: String): List<String> {
    if (serialized.isBlank()) return emptyList()
    return serialized.lineSequence()
        .mapNotNull { line ->
            val parts = line.split("|")
            val num = parts.getOrNull(0)?.trim().orEmpty()
            val name = parts.getOrNull(1)?.trim().orEmpty()
            val pos = parts.getOrNull(2)?.trim().orEmpty()
            if (name.isBlank()) null
            else buildString {
                if (num.isNotBlank() && num != "0") append("$num ")
                append(name)
                if (pos.isNotBlank()) append(" ($pos)")
            }
        }
        .toList()
}

@Composable
private fun MatchInjuriesCard(injuries: List<MatchInjuryEntity>) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("match_injuries_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalHospital,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text("Sakat & Cezalı Oyuncular (${injuries.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            if (injuries.isEmpty()) {
                Text(
                    text = "Sakat veya cezalı oyuncu kaydı bulunamadı.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                injuries.forEach { inj ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${inj.playerName} (${inj.teamName})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = listOf(inj.type, inj.reason).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchDetailReminderStrip(
    match: MatchEntity,
    reminder: MatchReminderEntity?,
    onOpenDialog: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("tr-TR")) }
    val justTimeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isActive = reminder != null && reminder.isEnabled && !reminder.isTriggered

    Surface(
        onClick = onOpenDialog,
        color = if (isActive) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.68f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("detail_match_reminder_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Default.AlarmOn else Icons.Default.Alarm,
                    contentDescription = "Maç hatırlatıcısı",
                    tint = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = when {
                            reminder == null -> "Maç Hatırlatıcısı Kur"
                            reminder.isTriggered -> "Hatırlatıcı Bildirimi Gönderildi"
                            else -> "Hatırlatıcı: ${MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)} (${justTimeFmt.format(Date(reminder.remindAtMillis))})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Başlama: ${timeFmt.format(Date(match.kickoffEpochMillis))}" +
                            if (!reminder?.note.isNullOrBlank()) " • ${reminder?.note}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (reminder != null && !reminder.isTriggered) {
                Switch(
                    checked = reminder.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("detail_match_reminder_switch")
                )
            } else {
                Text(
                    text = if (reminder == null) "Ayarla" else "Yenile",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MultiBookmakerMarketCard(
    title: String,
    odds: List<BookmakerOddsEntity>
) {
    val outcomes = odds.map { it.outcomeKey }.distinct()
    val byBookie = odds.groupBy { it.bookmaker }
    val bookmakers = byBookie.keys.toList()

    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)

            if (odds.isEmpty() || bookmakers.isEmpty()) {
                Text(
                    text = "Bu market için API-Football'dan oran verisi bulunamadı.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1.2f))
                    outcomes.forEach { out ->
                        Text(
                            text = out,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                bookmakers.forEach { bookie ->
                    val list = byBookie[bookie].orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BookmakerTag(bookmaker = bookie, modifier = Modifier.weight(1.2f))
                        outcomes.forEach { out ->
                            val item = list.find { it.outcomeKey == out }
                            val maxOdd = odds.filter { it.outcomeKey == out }.maxOfOrNull { it.odds } ?: 0.0
                            OddsValuePill(
                                odd = item,
                                isBestPrice = item != null && item.odds >= maxOdd - 0.001,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchStatisticsSummaryCard(
    stats: MatchStatisticsEntity,
    match: MatchEntity,
    homeLabel: String,
    awayLabel: String,
    isLive: Boolean
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("match_statistics_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLive) "Canlı Maç İstatistikleri" else "Maç İstatistikleri & Hakem Verisi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = stats.stadiumName.ifBlank { match.venueName },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val ref = stats.refereeName.ifBlank { match.refereeName }.ifBlank { "Veri yok" }
            val infoLine = buildString {
                append("Hakem: $ref")
                if (stats.refereeAvgCards > 0.0) append(" (Ort. ${stats.refereeAvgCards} kart)")
                if (stats.weatherSummary.isNotBlank()) append(" • ${stats.weatherSummary}")
            }
            Text(
                text = infoLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (stats.homePossessionPct > 0 || stats.awayPossessionPct > 0) {
                StatComparisonLine("Topa Sahip Olma", "%${stats.homePossessionPct}", "%${stats.awayPossessionPct}", homeLabel, awayLabel)
            }
            if (stats.homeXg > 0.0 || stats.awayXg > 0.0) {
                StatComparisonLine("Beklenen Gol (xG)", "${stats.homeXg}", "${stats.awayXg}", homeLabel, awayLabel)
            }
            if (stats.homeShots > 0 || stats.awayShots > 0) {
                StatComparisonLine("Şut / İsabetli", "${stats.homeShots} (${stats.homeShotsOnTarget})", "${stats.awayShots} (${stats.awayShotsOnTarget})", homeLabel, awayLabel)
                StatComparisonLine("Korner / Faul", "${stats.homeCorners} / ${stats.homeFouls}", "${stats.awayCorners} / ${stats.awayFouls}", homeLabel, awayLabel)
                StatComparisonLine("Sarı / Kırmızı Kart", "${stats.homeYellowCards}S ${stats.homeRedCards}K", "${stats.awayYellowCards}S ${stats.awayRedCards}K", homeLabel, awayLabel)
            }
        }
    }
}

@Composable
private fun StatComparisonLine(
    label: String,
    homeValue: String,
    awayValue: String,
    homeLabel: String,
    awayLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$homeLabel $homeValue",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$awayValue $awayLabel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}
