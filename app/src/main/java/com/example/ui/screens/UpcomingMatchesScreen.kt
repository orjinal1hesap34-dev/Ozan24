package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.MatchEntity
import com.example.notifications.MatchReminderCalculator
import com.example.ui.components.EarlyGoalPotentialBadgeChip
import com.example.ui.components.FixtureSearchBar
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.MatchCardShimmerList
import com.example.ui.components.MatchReminderDialog
import com.example.ui.components.NoDataFoundCard
import com.example.ui.components.formatOdd
import com.example.ui.viewmodel.OranRadarViewModel
import com.example.ui.viewmodel.UpcomingMatchItem
import com.example.ui.viewmodel.UpcomingMatchesUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpcomingMatchesScreen(
    viewModel: OranRadarViewModel = viewModel(),
    onBack: () -> Unit,
    onOpenMatch: (String) -> Unit,
    onOpenCalendar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val uiState by viewModel.upcomingMatchesUiState.collectAsStateWithLifecycle()
    val allReminders by viewModel.allReminders.collectAsStateWithLifecycle()
    val isDeviceOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val remindersByMatchId = remember(allReminders) {
        allReminders.associateBy { it.matchId }
    }

    var reminderTargetMatch by remember { mutableStateOf<MatchEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshUpcomingMatchesFromRemote(forceRefresh = false)
    }

    val groupedMatches = remember(uiState.matches) {
        uiState.matches.groupBy { it.dateSectionLabel }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("upcoming_matches_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            UpcomingMatchesTopBar(
                isSyncing = uiState.isSyncing,
                onBack = onBack,
                onOpenCalendar = onOpenCalendar,
                onRefresh = { viewModel.refreshUpcomingMatchesFromRemote(forceRefresh = true) }
            )

            FixtureSearchBar(
                query = uiState.searchQuery,
                onQueryChange = viewModel::updateUpcomingSearchQuery,
                placeholderText = stringResource(R.string.upcoming_matches_search_hint),
                visibleCount = uiState.matches.size,
                totalCount = uiState.totalUpcomingInDb,
                inputTestTag = "upcoming_matches_search_input",
                clearButtonTestTag = "upcoming_clear_search_btn"
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    UpcomingRoomSummaryCard(
                        uiState = uiState,
                        isDeviceOnline = isDeviceOnline,
                        backgroundSyncEnabled = userSettings.backgroundSyncEnabled,
                        lastBackgroundSyncMillis = userSettings.lastBackgroundSyncMillis
                    )
                }

                if (uiState.availableLeagues.size > 1) {
                    item {
                        UpcomingLeagueFilterBar(
                            selectedLeague = uiState.selectedLeague,
                            availableLeagues = uiState.availableLeagues,
                            onSelectLeague = viewModel::selectUpcomingLeague
                        )
                    }
                }

                if (uiState.isSyncing && !uiState.isLoading) {
                    item {
                        LoadingStatusBanner(
                            message = stringResource(R.string.upcoming_matches_syncing)
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    item {
                        UpcomingSyncErrorBanner(
                            message = uiState.errorMessage!!,
                            onRetry = { viewModel.refreshUpcomingMatchesFromRemote(forceRefresh = true) }
                        )
                    }
                }

                when {
                    uiState.isLoading -> {
                        item {
                            MatchCardShimmerList(
                                itemCount = 4,
                                loadingText = stringResource(R.string.upcoming_matches_syncing)
                            )
                        }
                    }

                    uiState.matches.isEmpty() -> {
                        item {
                            val hasFilters = uiState.isAnyFilterActive
                            NoDataFoundCard(
                                title = stringResource(R.string.upcoming_matches_empty_title),
                                subtitle = if (hasFilters) {
                                    stringResource(R.string.upcoming_matches_empty_filtered_subtitle)
                                } else {
                                    stringResource(R.string.upcoming_matches_empty_db_subtitle)
                                },
                                icon = Icons.Default.Schedule,
                                primaryActionLabel = if (hasFilters) {
                                    stringResource(R.string.upcoming_matches_clear_filters)
                                } else {
                                    stringResource(R.string.upcoming_matches_refresh)
                                },
                                onPrimaryAction = {
                                    if (hasFilters) {
                                        viewModel.resetUpcomingFilters()
                                    } else {
                                        viewModel.refreshUpcomingMatchesFromRemote(forceRefresh = true)
                                    }
                                },
                                secondaryActionLabel = if (hasFilters) {
                                    stringResource(R.string.upcoming_matches_refresh)
                                } else {
                                    null
                                },
                                onSecondaryAction = if (hasFilters) {
                                    { viewModel.refreshUpcomingMatchesFromRemote(forceRefresh = true) }
                                } else {
                                    null
                                },
                                testTagName = "upcoming_matches_empty_card"
                            )
                        }
                    }

                    else -> {
                        groupedMatches.forEach { (sectionLabel, itemsInSection) ->
                            item(key = "header_$sectionLabel") {
                                UpcomingDateSectionHeader(
                                    label = sectionLabel,
                                    count = itemsInSection.size
                                )
                            }
                            items(
                                items = itemsInSection,
                                key = { it.match.id }
                            ) { item ->
                                UpcomingMatchCard(
                                    item = item,
                                    onCardClick = { onOpenMatch(item.match.id) },
                                    onToggleWatchlist = { viewModel.toggleWatchlist(item.match) },
                                    onReminderClick = { reminderTargetMatch = item.match }
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    reminderTargetMatch?.let { target ->
        MatchReminderDialog(
            matches = uiState.matches.map { it.match },
            initialMatch = target,
            existingReminder = remindersByMatchId[target.id],
            onDismiss = { reminderTargetMatch = null },
            onConfirm = { match, minutesBefore, note ->
                viewModel.saveMatchReminder(match, minutesBefore, note)
                reminderTargetMatch = null
            },
            onDelete = { matchId ->
                viewModel.deleteMatchReminder(matchId)
                reminderTargetMatch = null
            }
        )
    }
}

@Composable
private fun UpcomingMatchesTopBar(
    isSyncing: Boolean,
    onBack: () -> Unit,
    onOpenCalendar: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("upcoming_matches_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.upcoming_matches_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.upcoming_matches_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("upcoming_matches_open_calendar_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = stringResource(R.string.open_match_day_calendar),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("upcoming_matches_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.upcoming_matches_refresh),
                        tint = if (isSyncing) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun UpcomingRoomSummaryCard(
    uiState: UpcomingMatchesUiState,
    isDeviceOnline: Boolean = true,
    backgroundSyncEnabled: Boolean = true,
    lastBackgroundSyncMillis: Long = 0L
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")) }
    val effectiveLastSync = maxOf(uiState.lastSyncedAtMillis ?: 0L, lastBackgroundSyncMillis)
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_room_summary_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isDeviceOnline) Icons.Default.Storage else Icons.Default.CloudOff,
                            contentDescription = "Room Veritabanı Tek Kaynak",
                            tint = if (isDeviceOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (!isDeviceOnline) {
                                stringResource(R.string.offline_mode_badge)
                            } else if (backgroundSyncEnabled) {
                                "Room SSOT • Oto Eşitleme"
                            } else {
                                "Room SSOT Aktif Akış"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDeviceOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (effectiveLastSync > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "Senkron: ${timeFmt.format(Date(effectiveLastSync))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricTile(
                        label = "Yaklaşan",
                        value = "${uiState.totalUpcomingInDb}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "Hatırlatıcı",
                        value = "${uiState.activeRemindersCount}",
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "Takipte",
                        value = "${uiState.watchlistedCount}",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpcomingLeagueFilterBar(
    selectedLeague: String,
    availableLeagues: List<String>,
    onSelectLeague: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        availableLeagues.forEach { league ->
            val selected = league == selectedLeague
            FilterChip(
                selected = selected,
                onClick = { onSelectLeague(league) },
                label = {
                    Text(
                        text = league,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("upcoming_league_chip_$league")
            )
        }
    }
}

@Composable
private fun UpcomingSyncErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_sync_error_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Tekrar Dene", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun UpcomingDateSectionHeader(
    label: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
            .testTag("upcoming_date_header_$label"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "$count maç",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun UpcomingMatchCard(
    item: UpcomingMatchItem,
    onCardClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onReminderClick: () -> Unit
) {
    val match = item.match
    Card(
        onClick = onCardClick,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (item.hasActiveReminder) 1.4.dp else 1.dp,
            color = if (item.hasActiveReminder) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_match_card_${match.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // League + Kickoff time & countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SportsSoccer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = buildString {
                            if (item.countryLabel.isNotBlank()) append("${item.countryLabel} • ")
                            append(match.league)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.countdownLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.kickoffTimeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Teams + status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = match.homeTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = match.awayTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (match.venueName.isNotBlank() || match.round.isNotBlank()) {
                val metaText = listOf(match.round, match.venueName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            EarlyGoalPotentialBadgeChip(result = item.earlyGoalPotential)

            // Room cached best 1-X-2 odds row
            if (item.bestMs1 != null || item.bestMsX != null || item.bestMs2 != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (item.bookmakerCount > 0) "En İyi MS (${item.bookmakerCount} büro)" else "MS Oranlar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.2f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    UpcomingOddBox(label = "1", odd = item.bestMs1, modifier = Modifier.weight(1f))
                    UpcomingOddBox(label = "X", odd = item.bestMsX, modifier = Modifier.weight(1f))
                    UpcomingOddBox(label = "2", odd = item.bestMs2, modifier = Modifier.weight(1f))
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action footer: Watchlist, Reminder, Match Detail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("upcoming_watchlist_btn_${match.id}")
                            .semantics {
                                contentDescription = if (match.isWatchlisted) {
                                    "Takipten çıkar"
                                } else {
                                    "Takibe al"
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (match.isWatchlisted) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            tint = if (match.isWatchlisted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = onReminderClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (item.hasActiveReminder) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("upcoming_reminder_btn_${match.id}")
                    ) {
                        Icon(
                            imageVector = if (item.hasActiveReminder) Icons.Default.AlarmOn else Icons.Default.Alarm,
                            contentDescription = null,
                            tint = if (item.hasActiveReminder) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (item.hasActiveReminder && item.reminderLeadMinutes != null) {
                                MatchReminderCalculator.formatMinutesLabel(item.reminderLeadMinutes)
                                    .replace(" önce", "")
                            } else {
                                "Hatırlat"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.hasActiveReminder) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    onClick = onCardClick,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("upcoming_detail_btn_${match.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Maç Analizi",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingOddBox(
    label: String,
    odd: Double?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = odd?.let { formatOdd(it) } ?: "-",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (odd != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
