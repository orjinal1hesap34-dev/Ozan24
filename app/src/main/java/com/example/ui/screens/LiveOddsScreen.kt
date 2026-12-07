package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.R
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.OddsHistoryEntity
import com.example.data.remote.SyncFeedStatus
import com.example.domain.analytics.OutcomeValueAssessment
import com.example.domain.analytics.QuickAnalysisUiState
import com.example.notifications.MatchReminderCalculator
import com.example.ui.components.BookmakerTag
import com.example.ui.components.EarlyGoalPotentialBadgeChip
import com.example.ui.components.FavoriteLeaguesPinnedBar
import com.example.ui.components.LiveOddsMovementChartCard
import com.example.ui.components.LiveOddsQuickFilterBar
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.ManageFavoriteLeaguesDialog
import com.example.ui.components.MatchCardShimmerList
import com.example.ui.components.MatchReminderDialog
import com.example.ui.components.OddsSurge15mBanner
import com.example.ui.components.OddsValuePill
import com.example.ui.components.QuickAnalysisDialog
import com.example.ui.components.ValueBetBadgeChip
import com.example.ui.components.ValueVerdictBadge
import com.example.ui.components.formatOdd
import com.example.ui.viewmodel.LiveOddsUiState
import com.example.ui.viewmodel.MatchCardSummary
import com.example.ui.viewmodel.leagueToCountry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveOddsScreen(
    uiState: LiveOddsUiState,
    chartMatches: List<MatchEntity> = emptyList(),
    selectedChartMatchId: String = "",
    chartHistory: List<OddsHistoryEntity> = emptyList(),
    onSelectChartMatch: (String) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onSelectStatusFilter: (String) -> Unit,
    onSelectCountryFilter: (String) -> Unit,
    onSelectLeagueFilter: (String) -> Unit,
    onSelectOddsTargetOutcome: (String) -> Unit,
    onOddsRangeChange: (Double, Double) -> Unit,
    onResetAllFilters: () -> Unit,
    onToggleFavoriteLeague: (String) -> Unit = {},
    onClearFavoriteLeagues: () -> Unit = {},
    remindersByMatchId: Map<String, MatchReminderEntity> = emptyMap(),
    onSaveMatchReminder: (MatchEntity, Int, String) -> Unit = { _, _, _ -> },
    onDeleteMatchReminder: (String) -> Unit = {},
    quickAnalysisState: QuickAnalysisUiState = QuickAnalysisUiState.Idle,
    onQuickAnalysis: (String, String) -> Unit = { _, _ -> },
    onDismissQuickAnalysis: () -> Unit = {},
    onSaveQuickPick: ((MatchEntity, OutcomeValueAssessment) -> Unit)? = null,
    performanceWinRatePct: Double = 0.0,
    performanceDecidedCount: Int = 0,
    onOpenPerformancePanel: () -> Unit = {},
    onOpenStandings: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenUpcoming: () -> Unit = {},
    onOpenDatabaseTab: () -> Unit = {},
    onRefreshClick: () -> Unit,
    onToggleWatchlist: (MatchEntity) -> Unit,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filterState = uiState.filterState
    var showLiveChart by remember { mutableStateOf(true) }
    var selectedChartOutcome by remember { mutableStateOf("1") }
    var showFavoriteLeaguesDialog by remember { mutableStateOf(false) }
    var reminderTargetMatch by remember { mutableStateOf<MatchEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            PinnedMatchSearchBar(
                query = filterState.query,
                visibleCount = uiState.matchCards.size,
                totalCount = uiState.totalMatchCount,
                onSearchChange = onSearchChange
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    HeroLiveHeader(
                        uiState = uiState,
                        performanceWinRatePct = performanceWinRatePct,
                        performanceDecidedCount = performanceDecidedCount,
                        onOpenPerformancePanel = onOpenPerformancePanel,
                        onOpenStandings = onOpenStandings,
                        onOpenCalendar = onOpenCalendar,
                        onOpenUpcoming = onOpenUpcoming,
                        onRefreshClick = onRefreshClick
                    )
                }

            item {
                LiveOddsQuickFilterBar(
                    filterState = filterState,
                    availableCountries = uiState.availableCountries,
                    availableLeagues = uiState.availableLeagues,
                    totalResultsCount = uiState.matchCards.size,
                    favoriteLeagues = uiState.favoriteLeagues,
                    onSelectStatus = onSelectStatusFilter,
                    onSelectCountry = onSelectCountryFilter,
                    onSelectLeague = onSelectLeagueFilter,
                    onSelectOddsTarget = onSelectOddsTargetOutcome,
                    onOddsRangeChange = onOddsRangeChange,
                    onResetAll = onResetAllFilters
                )
            }

            item {
                FavoriteLeaguesPinnedBar(
                    favoriteLeagues = uiState.favoriteLeagues,
                    selectedLeagueFilter = filterState.selectedLeague,
                    onSelectLeagueFilter = onSelectLeagueFilter,
                    onToggleFavoriteLeague = onToggleFavoriteLeague,
                    onOpenManageDialog = { showFavoriteLeaguesDialog = true }
                )
            }

            if (chartMatches.isNotEmpty()) {
                item {
                    val activeChartMatch = chartMatches.find { it.id == selectedChartMatchId }
                        ?: chartMatches.firstOrNull()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { showLiveChart = !showLiveChart },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_live_odds_chart_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timeline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Canlı Oran Çizgi Grafiği",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (activeChartMatch != null) {
                                        Text(
                                            text = "• ${activeChartMatch.homeTeamName} - ${activeChartMatch.awayTeamName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (showLiveChart) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showLiveChart) "Grafiği gizle" else "Grafiği göster",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = showLiveChart) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    chartMatches.take(6).forEach { m ->
                                        val isSelected = m.id == (activeChartMatch?.id ?: selectedChartMatchId)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onSelectChartMatch(m.id) },
                                            label = {
                                                Text(
                                                    text = "${m.homeTeamName.take(3).uppercase()}-${m.awayTeamName.take(3).uppercase()}" +
                                                        if (m.isLive) " (${m.minute}')" else "",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("live_chart_match_chip_${m.id}")
                                        )
                                    }
                                }

                                LiveOddsMovementChartCard(
                                    history = chartHistory,
                                    selectedOutcome = selectedChartOutcome,
                                    onSelectOutcome = { selectedChartOutcome = it },
                                    matchTitle = activeChartMatch?.let { "${it.homeTeamName} - ${it.awayTeamName}" },
                                    isLiveMatch = activeChartMatch?.isLive ?: true,
                                    chartHeightDp = 160
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                item(key = "live_shimmer_loading") {
                    MatchCardShimmerList(
                        itemCount = 4,
                        loadingText = uiState.loadingMessage
                    )
                }
            } else if (uiState.matchCards.isEmpty()) {
                item(key = "live_empty_bulletin") {
                    val hasAnyFilter = filterState.hasActiveQuickFilters ||
                        filterState.query.isNotBlank() ||
                        filterState.statusFilter != "Tümü"
                    EmptyBulletinCard(
                        syncStatus = uiState.syncStatus,
                        apiError = uiState.apiLastError,
                        hasFilters = hasAnyFilter,
                        onReset = onResetAllFilters,
                        onRefresh = onRefreshClick,
                        onOpenDatabaseTab = onOpenDatabaseTab
                    )
                }
            } else {
                if (uiState.isSyncing) {
                    item(key = "live_syncing_banner") {
                        LoadingStatusBanner(message = uiState.loadingMessage)
                    }
                }
                val pinnedCards = uiState.matchCards.filter { it.match.league in uiState.favoriteLeagues }
                val otherCards = uiState.matchCards.filterNot { it.match.league in uiState.favoriteLeagues }

                if (pinnedCards.isNotEmpty()) {
                    item {
                        DashboardSectionHeader(
                            title = "Sabitlenen Favori Ligler",
                            count = pinnedCards.size,
                            isPinnedSection = true
                        )
                    }
                    items(pinnedCards, key = { "pinned_${it.match.id}" }) { card ->
                        MatchOddsComparisonCard(
                            card = card,
                            isLeaguePinned = true,
                            reminder = remindersByMatchId[card.match.id],
                            onTogglePinLeague = { onToggleFavoriteLeague(card.match.league) },
                            onOpenReminder = { reminderTargetMatch = card.match },
                            onQuickAnalysis = { onQuickAnalysis(card.match.id, "") },
                            onToggleWatchlist = { onToggleWatchlist(card.match) },
                            onClick = { onMatchClick(card.match.id) }
                        )
                    }
                    if (otherCards.isNotEmpty()) {
                        item {
                            DashboardSectionHeader(
                                title = "Diğer Ligler",
                                count = otherCards.size,
                                isPinnedSection = false
                            )
                        }
                    }
                }

                items(otherCards, key = { "other_${it.match.id}" }) { card ->
                    MatchOddsComparisonCard(
                        card = card,
                        isLeaguePinned = false,
                        reminder = remindersByMatchId[card.match.id],
                        onTogglePinLeague = { onToggleFavoriteLeague(card.match.league) },
                        onOpenReminder = { reminderTargetMatch = card.match },
                        onQuickAnalysis = { onQuickAnalysis(card.match.id, "") },
                        onToggleWatchlist = { onToggleWatchlist(card.match) },
                        onClick = { onMatchClick(card.match.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
        }
    }

    if (showFavoriteLeaguesDialog) {
        ManageFavoriteLeaguesDialog(
            allLeagues = uiState.allDistinctLeagues,
            favoriteLeagues = uiState.favoriteLeagues,
            matchCountsByLeague = uiState.matchCountsByLeague,
            onToggleFavoriteLeague = onToggleFavoriteLeague,
            onClearAllFavorites = onClearFavoriteLeagues,
            onDismiss = { showFavoriteLeaguesDialog = false }
        )
    }

    reminderTargetMatch?.let { targetMatch ->
        MatchReminderDialog(
            matches = chartMatches.ifEmpty { listOf(targetMatch) },
            initialMatch = targetMatch,
            existingReminder = remindersByMatchId[targetMatch.id],
            onDismiss = { reminderTargetMatch = null },
            onConfirm = { match, minutes, note ->
                onSaveMatchReminder(match, minutes, note)
                reminderTargetMatch = null
            },
            onDelete = onDeleteMatchReminder
        )
    }

    if (quickAnalysisState !is QuickAnalysisUiState.Idle) {
        QuickAnalysisDialog(
            uiState = quickAnalysisState,
            onDismiss = onDismissQuickAnalysis,
            onOpenMatchDetail = { matchId ->
                onDismissQuickAnalysis()
                onMatchClick(matchId)
            },
            onRecalculateWithMissingNote = onQuickAnalysis,
            onSaveQuickPick = onSaveQuickPick
        )
    }
}

@Composable
private fun PinnedMatchSearchBar(
    query: String,
    visibleCount: Int,
    totalCount: Int,
    onSearchChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pinned_search_bar_container")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = query,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_matches_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        if (query.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$visibleCount/$totalCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onSearchChange("")
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_match_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Aramayı temizle",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager.clearFocus() }
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("match_search_input")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun HeroLiveHeader(
    uiState: LiveOddsUiState,
    performanceWinRatePct: Double,
    performanceDecidedCount: Int,
    onOpenPerformancePanel: () -> Unit,
    onOpenStandings: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenUpcoming: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_stadium),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.52f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OranRadar Canlı Bülten",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "API-Football v3 • Canlı Fikstür & Oran Takibi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = onRefreshClick,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_odds_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Yenile",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = when (val s = uiState.syncStatus) {
                        is SyncFeedStatus.RemoteLive -> "API-Football (${s.eventsCount} maç)"
                        is SyncFeedStatus.CachedReady -> "Önbellek • ${s.reason}"
                        is SyncFeedStatus.Unavailable -> if (s.isMissingApiKey) "API Anahtarı Eksik" else "API Hatası"
                        SyncFeedStatus.Syncing -> "Senkronize ediliyor..."
                    }
                    Surface(
                        color = if (uiState.syncStatus is SyncFeedStatus.Unavailable) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = null,
                                tint = if (uiState.syncStatus is SyncFeedStatus.Unavailable) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.syncStatus is SyncFeedStatus.Unavailable) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (uiState.apiQuotaRemaining != null && uiState.apiQuotaLimit != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("hero_api_quota_badge")
                        ) {
                            Text(
                                text = "API Kalan: ${uiState.apiQuotaRemaining}/${uiState.apiQuotaLimit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${uiState.liveCount} Canlı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${uiState.valueOpportunityCount} EV+ Fırsat",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (uiState.sharpMove15mCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("hero_15m_surge_count_badge")
                        ) {
                            Text(
                                text = "${uiState.sharpMove15mCount} 15dk Sert",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenPerformancePanel,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("open_performance_panel_from_live_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Kullanıcı Performans Paneli",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (performanceDecidedCount > 0) {
                                    "Başarı %${performanceWinRatePct.toInt()}"
                                } else {
                                    "Performans"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenStandings,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("open_standings_from_live_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = "Puan Durumu Tablosu",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Puan Durumu",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenCalendar,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("open_calendar_from_live_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = stringResource(R.string.open_match_day_calendar),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.open_match_day_calendar),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenUpcoming,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("open_upcoming_from_live_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = stringResource(R.string.upcoming_matches_title),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.open_upcoming_matches),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardSectionHeader(
    title: String,
    count: Int,
    isPinnedSection: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
            .testTag(if (isPinnedSection) "pinned_leagues_section_header" else "other_leagues_section_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isPinnedSection) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.labelLarge,
            color = if (isPinnedSection) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MatchOddsComparisonCard(
    card: MatchCardSummary,
    isLeaguePinned: Boolean = false,
    reminder: MatchReminderEntity? = null,
    onTogglePinLeague: () -> Unit = {},
    onOpenReminder: () -> Unit = {},
    onQuickAnalysis: () -> Unit = {},
    onToggleWatchlist: () -> Unit,
    onClick: () -> Unit
) {
    val match = card.match
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("match_card_${match.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (match.isLive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Meta Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "#${match.matchCode} • MBS ${match.mbs}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "${leagueToCountry(match.league, match.country)} • ${match.league}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (match.isLive) {
                        LivePulseBadge(minute = match.minute)
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = timeFormat.format(Date(match.kickoffEpochMillis)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePinLeague,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pin_league_card_btn_${match.id}")
                    ) {
                        Icon(
                            imageVector = if (isLeaguePinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isLeaguePinned) "Ligi sabitlemeyi kaldır" else "Ligi başa sabitle",
                            tint = if (isLeaguePinned) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (match.isWatchlisted) {
                                Icons.Default.Bookmark
                            } else {
                                Icons.Default.BookmarkBorder
                            },
                            contentDescription = "Takibe al",
                            tint = if (match.isWatchlisted) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Scoreboard / Teams Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = match.homeTeamName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    color = if (match.isLive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = if (match.isLive) "${match.homeScore} - ${match.awayScore}" else "vs",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (match.isLive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = match.awayTeamName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AnimatedVisibility(visible = card.isValueBetMatch) {
                card.bestValueBet?.let { bestVb ->
                    ValueBetBadgeChip(
                        bestValue = bestVb,
                        totalValueCount = card.valueBetReport.valueBets.size
                    )
                }
            }

            AnimatedVisibility(visible = card.strongest15mMove != null) {
                card.strongest15mMove?.let { move ->
                    OddsSurge15mBanner(
                        strongestMove = move,
                        totalMovedCount = card.recent15mMovements.size
                    )
                }
            }

            AnimatedVisibility(visible = card.earlyGoalPotential.showAlertWarning) {
                EarlyGoalPotentialBadgeChip(result = card.earlyGoalPotential)
            }

            val bookmakers = remember(card.msOddsByBookmaker, card.over25ByBookmaker) {
                (card.msOddsByBookmaker.keys + card.over25ByBookmaker.keys).distinct().take(3)
            }

            if (bookmakers.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Oran verisi henüz sağlanmadı (API-Football planı / maç öncesi).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            } else {
                // Column Headers for Multi-Bookmaker Table
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kaynak (Marj)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.45f)
                    )
                    listOf("1", "X", "2", "2.5 Ü").forEach { col ->
                        Text(
                            text = col,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                bookmakers.forEach { bookie ->
                    val marginPct = card.marginsByBookmaker[bookie] ?: card.primaryMarginPct
                    val msMap = card.msOddsByBookmaker[bookie].orEmpty()
                    val over25 = card.over25ByBookmaker[bookie]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.45f)) {
                            BookmakerTag(bookmaker = bookie)
                            Text(
                                text = "Marj %${marginPct}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OddsValuePill(
                            odd = msMap["1"],
                            isBestPrice = card.bestMs1Bookmaker == bookie,
                            movement15m = card.recent15mMovements[bookie to "1"],
                            valueBet = card.valueBetsByOddKey[bookie to "1"],
                            modifier = Modifier.weight(1f)
                        )
                        OddsValuePill(
                            odd = msMap["X"],
                            isBestPrice = card.bestMsXBookmaker == bookie,
                            movement15m = card.recent15mMovements[bookie to "X"],
                            valueBet = card.valueBetsByOddKey[bookie to "X"],
                            modifier = Modifier.weight(1f)
                        )
                        OddsValuePill(
                            odd = msMap["2"],
                            isBestPrice = card.bestMs2Bookmaker == bookie,
                            movement15m = card.recent15mMovements[bookie to "2"],
                            valueBet = card.valueBetsByOddKey[bookie to "2"],
                            modifier = Modifier.weight(1f)
                        )
                        val bestOver = card.over25ByBookmaker.maxByOrNull { it.value.odds }?.key
                        OddsValuePill(
                            odd = over25,
                            isBestPrice = bestOver == bookie,
                            movement15m = card.recent15mMovements[bookie to "2.5 Üst"],
                            valueBet = card.valueBetsByOddKey[bookie to "2.5 Üst"],
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Value Bet & Probability Comparison Footer
            val bestValueBet = card.bestValueBet
            AnimatedVisibility(visible = bestValueBet != null || card.topValueOutcome != null) {
                if (bestValueBet != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("match_card_value_summary_${match.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Insights,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${bestValueBet.bookmaker} ${bestValueBet.outcomeKey} (${formatOdd(bestValueBet.bookmakerOdds)}) • İst. %${bestValueBet.statisticalProbabilityPct} vs Oran %${bestValueBet.impliedProbabilityPct}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Değerli +%${bestValueBet.expectedValuePct}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiary,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    card.topValueOutcome?.let { top ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Insights,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${top.bookmaker} Öne Çıkan: ${top.outcomeKey} (${top.bookmakerOdds})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                ValueVerdictBadge(
                                    verdict = top.verdict,
                                    evPct = top.expectedValuePct
                                )
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onQuickAnalysis,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("quick_analysis_btn_${match.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Hızlı Analiz",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!match.isLive || reminder != null) {
                val isActiveReminder = reminder != null && reminder.isEnabled && !reminder.isTriggered
                val reminderText = when {
                    reminder == null -> "Maç Başlamadan Hatırlatıcı Kur"
                    reminder.isTriggered -> "Hatırlatıcı gönderildi (${MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)})"
                    !reminder.isEnabled -> "Hatırlatıcı duraklatıldı • Düzenle"
                    else -> "Hatırlatıcı Aktif • ${MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)} (${timeFormat.format(Date(reminder.remindAtMillis))})"
                }
                Surface(
                    onClick = onOpenReminder,
                    color = if (isActiveReminder) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isActiveReminder) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("match_reminder_btn_${match.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isActiveReminder) Icons.Default.AlarmOn else Icons.Default.Alarm,
                                contentDescription = "Maç hatırlatıcısı",
                                tint = if (isActiveReminder) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = reminderText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isActiveReminder) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (reminder != null) "Düzenle" else "Kur",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBulletinCard(
    syncStatus: SyncFeedStatus,
    apiError: String,
    hasFilters: Boolean,
    onReset: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDatabaseTab: () -> Unit
) {
    val (title, subtitle) = when {
        hasFilters -> {
            "Eşleşen maç bulunamadı" to "Arama veya hızlı filtreleri sıfırlayarak mevcut API-Football fikstürlerini görüntüleyebilirsiniz."
        }
        syncStatus is SyncFeedStatus.Unavailable -> {
            val heading = if (syncStatus.isMissingApiKey) "API-Football Anahtarı Eksik" else "API-Football Verisi Alınamadı"
            val body = syncStatus.reason.ifBlank { apiError.ifBlank { "Veri bulunamadı. Lütfen bağlantınızı veya API kotanızı kontrol edin." } }
            heading to body
        }
        else -> {
            "Veri bulunamadı" to "Bugün için canlı veya planlı fikstür verisi dönmedi. İstatistik DB sekmesinden lig/sezon seçerek veri çekebilirsiniz."
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_bulletin_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasFilters) {
                    Surface(
                        onClick = onReset,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Filtreleri Sıfırla",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = onRefresh,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Tekrar Dene",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    Surface(
                        onClick = onOpenDatabaseTab,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Lig & Sezon Seç",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
