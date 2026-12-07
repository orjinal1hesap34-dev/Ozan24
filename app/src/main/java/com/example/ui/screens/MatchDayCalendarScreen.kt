package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.ReminderLeadTimePresets
import com.example.domain.analytics.CalendarDaySummary
import com.example.domain.analytics.CalendarDayTab
import com.example.domain.analytics.CalendarGroupingMode
import com.example.domain.analytics.CalendarMatchCardModel
import com.example.domain.analytics.CalendarMonthCell
import com.example.domain.analytics.CalendarMonthGrid
import com.example.domain.analytics.CalendarPerspectiveFilter
import com.example.domain.analytics.CalendarViewMode
import com.example.domain.analytics.H2HPerspectiveSummary
import com.example.domain.analytics.MatchDayCalendarProcessor
import com.example.domain.analytics.TeamHistoricalSnapshot
import com.example.notifications.MatchReminderCalculator
import com.example.notifications.OddsNotificationHelper
import com.example.ui.components.FixtureSearchBar
import com.example.ui.components.FormPillsRow
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.MatchCardShimmerList
import com.example.ui.components.MatchReminderDialog
import com.example.ui.components.NoDataFoundCard
import com.example.ui.components.formatOdd
import com.example.ui.viewmodel.MatchDayCalendarUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MatchDayCalendarScreen(
    uiState: MatchDayCalendarUiState,
    onBack: () -> Unit,
    onSelectDate: (String) -> Unit,
    onRefreshDate: () -> Unit,
    onSelectFilter: (CalendarPerspectiveFilter) -> Unit,
    onSelectLeague: (String) -> Unit,
    onSelectGrouping: (CalendarGroupingMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onLoadMatchHistory: (String, Boolean) -> Unit,
    onOpenMatch: (String) -> Unit,
    onSelectViewMode: (CalendarViewMode) -> Unit = {},
    onStepMonth: (Int) -> Unit = {},
    onSelectQuickReminderMinutes: (Int) -> Unit = {},
    onQuickToggleReminder: (MatchEntity) -> Unit = {},
    onSaveCustomReminder: (MatchEntity, Int, String) -> Unit = { _, _, _ -> },
    onDeleteReminder: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val result = uiState.calendarResult
    val todayIso = remember(uiState.referenceTodayMillis) {
        val ms = if (uiState.referenceTodayMillis > 0L) uiState.referenceTodayMillis else System.currentTimeMillis()
        MatchDayCalendarProcessor.epochToIstanbulDateIso(ms)
    }
    var expandedMatchId by remember(uiState.selectedDateIso, uiState.viewMode) { mutableStateOf<String?>(null) }
    var showMonthGrid by remember { mutableStateOf(true) }
    var dialogTargetMatch by remember { mutableStateOf<MatchEntity?>(null) }
    var pendingOneTapMatch by remember { mutableStateOf<MatchEntity?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ ->
            pendingOneTapMatch?.let { m ->
                pendingOneTapMatch = null
                onQuickToggleReminder(m)
            }
        }
    )

    fun triggerOneTapReminder(match: MatchEntity) {
        val existing = uiState.remindersByMatchId[match.id]
        val isActiveReminder = existing != null && existing.isEnabled && !existing.isTriggered
        if (!isActiveReminder &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !OddsNotificationHelper.hasNotificationPermission(context)
        ) {
            pendingOneTapMatch = match
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onQuickToggleReminder(match)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            val isAllUpcoming = uiState.viewMode == CalendarViewMode.ALL_UPCOMING
            val hasRawMatchesForMode = if (isAllUpcoming) {
                result.summary.allUpcomingTotalCount > 0
            } else {
                result.summary.totalMatches > 0
            }
            val displayedMatches = if (isAllUpcoming) result.allUpcomingMatches else result.matches
            val totalMatchesForMode = if (isAllUpcoming) {
                result.summary.allUpcomingTotalCount
            } else {
                result.summary.totalMatches
            }

            CalendarTopBar(
                selectedDateIso = uiState.selectedDateIso,
                todayIso = todayIso,
                lastUpdatedMillis = uiState.lastUpdatedMillis,
                isSyncing = uiState.isSyncing,
                onBack = onBack,
                onJumpToday = { onSelectDate(todayIso) },
                onRefresh = onRefreshDate
            )

            FixtureSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                placeholderText = stringResource(R.string.calendar_search_hint),
                visibleCount = displayedMatches.size,
                totalCount = totalMatchesForMode,
                inputTestTag = "calendar_search_input",
                clearButtonTestTag = "calendar_clear_search_btn"
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "calendar_mode_toggle") {
                    CalendarViewModeToggleBar(
                        selectedMode = uiState.viewMode,
                        allUpcomingCount = result.summary.allUpcomingTotalCount,
                        selectedDateIso = uiState.selectedDateIso,
                        selectedDayCount = result.summary.totalMatches,
                        showMonthGrid = showMonthGrid,
                        onSelectMode = onSelectViewMode,
                        onToggleMonthGrid = { showMonthGrid = !showMonthGrid }
                    )
                }

                if (showMonthGrid) {
                    item(key = "calendar_month_grid") {
                        CalendarMonthGridCard(
                            monthGrid = result.monthGrid,
                            viewMode = uiState.viewMode,
                            onStepMonth = onStepMonth,
                            onSelectDate = onSelectDate
                        )
                    }
                }

                item(key = "calendar_date_strip") {
                    CalendarDateStripCard(
                        dayTabs = result.dayTabs,
                        selectedDateIso = uiState.selectedDateIso,
                        onSelectDate = onSelectDate
                    )
                }

                item(key = "calendar_quick_reminder_strip") {
                    OneTapReminderPreferenceStrip(
                        selectedMinutes = uiState.quickReminderLeadMinutes,
                        activeRemindersCount = result.summary.activeRemindersCount,
                        onSelectMinutes = onSelectQuickReminderMinutes
                    )
                }

                if (uiState.isSyncing) {
                    item(key = "calendar_sync_banner") {
                        LoadingStatusBanner(
                            message = if (uiState.viewMode == CalendarViewMode.ALL_UPCOMING) {
                                "Yaklaşan maç takvimi API-Football'dan yükleniyor..."
                            } else {
                                "${uiState.selectedDateIso} maç günü takvimi API-Football'dan yükleniyor..."
                            }
                        )
                    }
                }

                if (uiState.isLoading) {
                    item(key = "calendar_shimmer") {
                        MatchCardShimmerList(
                            itemCount = 4,
                            loadingText = stringResource(R.string.loading_data)
                        )
                    }
                } else if (!hasRawMatchesForMode) {
                    item(key = "calendar_empty") {
                        NoDataFoundCard(
                            title = stringResource(R.string.no_data_found),
                            subtitle = uiState.errorMessage
                                ?: if (isAllUpcoming) {
                                    "Yaklaşan günler için henüz API-Football fikstür kaydı bulunamadı."
                                } else {
                                    "${uiState.selectedDateIso} tarihi için API-Football fikstür kaydı bulunamadı."
                                },
                            primaryActionLabel = "API-Football'dan Çek",
                            onPrimaryAction = onRefreshDate,
                            testTagName = "calendar_no_data_card"
                        )
                    }
                } else {
                    item(key = "calendar_day_summary") {
                        CalendarHistoricalDaySummaryCard(summary = result.summary)
                    }

                    item(key = "calendar_controls") {
                        CalendarControlsCard(
                            selectedFilter = uiState.selectedFilter,
                            groupingMode = uiState.groupingMode,
                            viewMode = uiState.viewMode,
                            availableLeagues = result.availableLeagues,
                            selectedLeague = uiState.selectedLeague,
                            onSelectFilter = onSelectFilter,
                            onSelectGrouping = onSelectGrouping,
                            onSelectLeague = onSelectLeague
                        )
                    }

                    if (displayedMatches.isEmpty()) {
                        item(key = "calendar_filtered_empty") {
                            NoDataFoundCard(
                                title = "Eşleşen maç bulunamadı",
                                subtitle = "Seçili filtre veya arama kriterine uygun maç günü kaydı yok.",
                                primaryActionLabel = "Filtreleri Sıfırla",
                                onPrimaryAction = {
                                    onSearchChange("")
                                    onSelectFilter(CalendarPerspectiveFilter.ALL)
                                    onSelectLeague("Tümü")
                                },
                                testTagName = "calendar_filtered_empty_card"
                            )
                        }
                    } else {
                        var lastSectionHeader = ""
                        displayedMatches.forEachIndexed { index, itemModel ->
                            val sectionHeader = when {
                                isAllUpcoming -> itemModel.dateSectionLabel.ifBlank { itemModel.dateIso }
                                uiState.groupingMode == CalendarGroupingMode.TIME_SLOT -> itemModel.timeSlotLabel
                                else -> "${itemModel.match.league} • ${itemModel.countryLabel}"
                            }
                            if (sectionHeader != lastSectionHeader) {
                                lastSectionHeader = sectionHeader
                                item(key = "cal_sec_${uiState.viewMode.name}_${uiState.groupingMode.name}_${index}_$sectionHeader") {
                                    CalendarSectionDivider(
                                        title = sectionHeader,
                                        isLeagueMode = !isAllUpcoming && uiState.groupingMode == CalendarGroupingMode.LEAGUE
                                    )
                                }
                            }

                            item(key = "cal_match_${itemModel.match.id}") {
                                val isExpanded = expandedMatchId == itemModel.match.id
                                val reminder = uiState.remindersByMatchId[itemModel.match.id]
                                CalendarTimelineMatchRow(
                                    model = itemModel,
                                    reminder = reminder,
                                    quickReminderLeadMinutes = uiState.quickReminderLeadMinutes,
                                    referenceTodayMillis = uiState.referenceTodayMillis,
                                    isExpanded = isExpanded,
                                    isLastInList = index == displayedMatches.lastIndex,
                                    onToggleExpand = {
                                        val nextExpanded = if (isExpanded) null else itemModel.match.id
                                        expandedMatchId = nextExpanded
                                        if (nextExpanded != null && itemModel.h2hSummary.totalMeetings == 0 && !itemModel.isSyncingHistory) {
                                            onLoadMatchHistory(itemModel.match.id, false)
                                        }
                                    },
                                    onQuickToggleReminder = { triggerOneTapReminder(itemModel.match) },
                                    onEditReminder = { dialogTargetMatch = itemModel.match },
                                    onLoadHistory = { force -> onLoadMatchHistory(itemModel.match.id, force) },
                                    onOpenMatch = { onOpenMatch(itemModel.match.id) }
                                )
                            }
                        }
                    }
                }

                item(key = "calendar_bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    dialogTargetMatch?.let { targetMatch ->
        MatchReminderDialog(
            matches = listOf(targetMatch),
            initialMatch = targetMatch,
            existingReminder = uiState.remindersByMatchId[targetMatch.id],
            onDismiss = { dialogTargetMatch = null },
            onConfirm = { match, minutes, note ->
                onSaveCustomReminder(match, minutes, note)
                dialogTargetMatch = null
            },
            onDelete = onDeleteReminder
        )
    }
}

@Composable
private fun CalendarTopBar(
    selectedDateIso: String,
    todayIso: String,
    lastUpdatedMillis: Long?,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onJumpToday: () -> Unit,
    onRefresh: () -> Unit
) {
    val timeText = remember(lastUpdatedMillis) {
        lastUpdatedMillis?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) }
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.match_day_calendar_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            append(selectedDateIso.ifBlank { todayIso })
                            append(" • Tarihsel Perspektif")
                            if (!timeText.isNullOrBlank()) append(" • $timeText")
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDateIso != todayIso) {
                        TextButton(
                            onClick = onJumpToday,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_jump_today_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Bugün", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Takvimi yenile",
                            tint = if (isSyncing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun CalendarDateStripCard(
    dayTabs: List<CalendarDayTab>,
    selectedDateIso: String,
    onSelectDate: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Maç Günü Seçimi (TSİ / Europe-Istanbul)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayTabs.forEach { tab ->
                    val isSelected = tab.dateIso == selectedDateIso
                    Surface(
                        onClick = { onSelectDate(tab.dateIso) },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            tab.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .widthIn(min = 74.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_day_tab_${tab.dateIso}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tab.weekdayShortTr,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = tab.dayNumberText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tab.relativeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (tab.isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else if (tab.isToday) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                            if (tab.matchCount > 0 || tab.liveCount > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (tab.liveCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error
                                                )
                                        )
                                    }
                                    Text(
                                        text = "${tab.matchCount} maç",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarViewModeToggleBar(
    selectedMode: CalendarViewMode,
    allUpcomingCount: Int,
    selectedDateIso: String,
    selectedDayCount: Int,
    showMonthGrid: Boolean,
    onSelectMode: (CalendarViewMode) -> Unit,
    onToggleMonthGrid: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedMode == CalendarViewMode.ALL_UPCOMING,
            onClick = { onSelectMode(CalendarViewMode.ALL_UPCOMING) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.EventAvailable,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = "Tüm Yaklaşanlar ($allUpcomingCount)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selectedMode == CalendarViewMode.ALL_UPCOMING) FontWeight.Bold else FontWeight.Medium
                )
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("calendar_mode_all_upcoming")
        )

        FilterChip(
            selected = selectedMode == CalendarViewMode.SELECTED_DAY,
            onClick = { onSelectMode(CalendarViewMode.SELECTED_DAY) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Today,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = "${selectedDateIso.takeLast(5)} Günü ($selectedDayCount)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selectedMode == CalendarViewMode.SELECTED_DAY) FontWeight.Bold else FontWeight.Medium
                )
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("calendar_mode_selected_day")
        )

        OutlinedButton(
            onClick = onToggleMonthGrid,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("calendar_toggle_month_grid_btn")
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (showMonthGrid) "Aylık Gizle" else "Aylık Takvim",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun CalendarMonthGridCard(
    monthGrid: CalendarMonthGrid,
    viewMode: CalendarViewMode,
    onStepMonth: (Int) -> Unit,
    onSelectDate: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_month_grid_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onStepMonth(-1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("calendar_prev_month_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Önceki ay"
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = monthGrid.monthTitleTr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Güne dokunarak fikstürü açın",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { onStepMonth(1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("calendar_next_month_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Sonraki ay"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                monthGrid.weekdayHeaders.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val rows = monthGrid.cells.chunked(7)
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { cell ->
                        CalendarMonthDayCellItem(
                            cell = cell,
                            highlightSelection = viewMode == CalendarViewMode.SELECTED_DAY && cell.isSelected,
                            onClick = { onSelectDate(cell.dateIso) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthDayCellItem(
    cell: CalendarMonthCell,
    highlightSelection: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        highlightSelection -> MaterialTheme.colorScheme.primary
        cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        cell.upcomingCount > 0 || cell.liveCount > 0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
        else -> Color.Transparent
    }
    val textColor = when {
        highlightSelection -> MaterialTheme.colorScheme.onPrimary
        !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        cell.isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (cell.isToday && !highlightSelection) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        } else null,
        modifier = modifier
            .height(48.dp)
            .testTag("calendar_month_cell_${cell.dateIso}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${cell.dayOfMonth}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (cell.isToday || highlightSelection || cell.upcomingCount > 0) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )
            if (cell.totalMatches > 0 || cell.reminderCount > 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cell.liveCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (highlightSelection) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error)
                        )
                    }
                    if (cell.totalMatches > 0) {
                        Text(
                            text = "${cell.totalMatches}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (highlightSelection) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (cell.reminderCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (highlightSelection) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OneTapReminderPreferenceStrip(
    selectedMinutes: Int,
    activeRemindersCount: Int,
    onSelectMinutes: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_one_tap_reminder_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Tek Tıkla Hatırlatıcı Süresi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$activeRemindersCount Aktif",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReminderLeadTimePresets.optionsMinutes.forEach { mins ->
                    FilterChip(
                        selected = selectedMinutes == mins,
                        onClick = { onSelectMinutes(mins) },
                        label = {
                            Text(
                                text = MatchReminderCalculator.formatMinutesLabel(mins),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_quick_lead_$mins")
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarHistoricalDaySummaryCard(summary: CalendarDaySummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CalendarKpiTile(
            title = "Yaklaşan Fikstür",
            value = "${summary.allUpcomingTotalCount} Maç",
            subtitle = "${summary.allUpcomingDaysCount} farklı gün takvimde",
            accent = MaterialTheme.colorScheme.primary
        )
        CalendarKpiTile(
            title = "Aktif Hatırlatıcı",
            value = "${summary.activeRemindersCount} Bildirim",
            subtitle = "Maç öncesi tek tıkla yönetim",
            accent = MaterialTheme.colorScheme.secondary
        )
        CalendarKpiTile(
            title = "Günün Fikstürü",
            value = "${summary.totalMatches} Maç",
            subtitle = "${summary.liveCount} Canlı • ${summary.finishedCount} Bitti • ${summary.distinctLeaguesCount} Lig",
            accent = MaterialTheme.colorScheme.primary
        )
        CalendarKpiTile(
            title = "H2H Geçmişi Olan",
            value = "${summary.matchesWithH2HCount}/${summary.totalMatches}",
            subtitle = "Tarihsel verisi hazır",
            accent = MaterialTheme.colorScheme.secondary
        )
        CalendarKpiTile(
            title = "Tarihsel Gol Ort.",
            value = if (summary.historicalAvgGoalsAcrossMatches > 0.0) {
                String.format(Locale.US, "%.2f", summary.historicalAvgGoalsAcrossMatches)
            } else {
                "-"
            },
            subtitle = "H2H karşılaşma ortalaması",
            accent = MaterialTheme.colorScheme.tertiary
        )
        if (summary.topHistoricalRivalryTitle.isNotBlank()) {
            CalendarKpiTile(
                title = "Öne Çıkan Rekabet",
                value = summary.topHistoricalRivalryTitle,
                subtitle = summary.topHistoricalRivalryMeta,
                accent = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CalendarKpiTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 136.dp, max = 210.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalendarControlsCard(
    selectedFilter: CalendarPerspectiveFilter,
    groupingMode: CalendarGroupingMode,
    viewMode: CalendarViewMode,
    availableLeagues: List<String>,
    selectedLeague: String,
    onSelectFilter: (CalendarPerspectiveFilter) -> Unit,
    onSelectGrouping: (CalendarGroupingMode) -> Unit,
    onSelectLeague: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

        if (viewMode == CalendarViewMode.SELECTED_DAY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarPerspectiveFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_filter_${filter.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Görünüm:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CalendarGroupingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = groupingMode == mode,
                        onClick = { onSelectGrouping(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_grouping_${mode.name.lowercase(Locale.ROOT)}")
                    )
                }
            }
        }

        if (availableLeagues.size > 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableLeagues.forEach { lg ->
                    FilterChip(
                        selected = selectedLeague == lg,
                        onClick = { onSelectLeague(lg) },
                        label = {
                            Text(
                                text = lg,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarSectionDivider(
    title: String,
    isLeagueMode: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isLeagueMode) Icons.Default.SportsSoccer else Icons.Default.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CalendarTimelineMatchRow(
    model: CalendarMatchCardModel,
    reminder: MatchReminderEntity?,
    quickReminderLeadMinutes: Int,
    referenceTodayMillis: Long,
    isExpanded: Boolean,
    isLastInList: Boolean,
    onToggleExpand: () -> Unit,
    onQuickToggleReminder: () -> Unit,
    onEditReminder: () -> Unit,
    onLoadHistory: (Boolean) -> Unit,
    onOpenMatch: () -> Unit
) {
    val match = model.match
    val isFinished = match.statusLabel == "BİTTİ"
    val nowMs = if (referenceTodayMillis > 0L) referenceTodayMillis else System.currentTimeMillis()
    val isUpcoming = !match.isLive && !isFinished && match.kickoffEpochMillis > nowMs
    val hasActiveReminder = reminder != null && reminder.isEnabled && !reminder.isTriggered
    val nodeColor = when {
        match.isLive -> MaterialTheme.colorScheme.error
        isFinished -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Vertical Timeline Rail
        Column(
            modifier = Modifier
                .width(46.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = nodeColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, nodeColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = model.kickoffTimeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = nodeColor,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
            )
            if (!isLastInList) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        // Match Card + One-Tap Reminder + Historical Perspective
        Card(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = if (isExpanded || match.isLive || hasActiveReminder) 1.3.dp else 1.dp,
                color = when {
                    match.isLive -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                    hasActiveReminder -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                    isExpanded -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            ),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggleExpand)
                .testTag("calendar_match_card_${match.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header: League + Status + Perspective Tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${match.league}${if (match.round.isNotBlank()) " • ${match.round}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = nodeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val statusBadge = when {
                            match.isLive -> "CANLI ${match.minute}'"
                            isFinished -> "BİTTİ"
                            else -> match.statusLabel
                        }
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = nodeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Teams & Score
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CalendarTeamLine(
                            snapshot = model.homeSnapshot,
                            score = if (match.isLive || isFinished) match.homeScore else null,
                            isWinner = isFinished && match.homeScore > match.awayScore
                        )
                        CalendarTeamLine(
                            snapshot = model.awaySnapshot,
                            score = if (match.isLive || isFinished) match.awayScore else null,
                            isWinner = isFinished && match.awayScore > match.homeScore
                        )
                    }

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Tarihsel detayı daralt" else "Tarihsel detayı aç",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                // One-Tap Reminder Bar for Upcoming Matches
                if (isUpcoming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onQuickToggleReminder,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (hasActiveReminder) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                },
                                contentColor = if (hasActiveReminder) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_quick_reminder_${match.id}")
                        ) {
                            Icon(
                                imageVector = if (hasActiveReminder) Icons.Default.AlarmOn else Icons.Default.AlarmAdd,
                                contentDescription = if (hasActiveReminder) {
                                    "Hatırlatıcıyı kaldır"
                                } else {
                                    "Tek tıkla hatırlatıcı kur"
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (hasActiveReminder && reminder != null) {
                                    val lbl = MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)
                                    "Hatırlatıcı Kurulu ($lbl)"
                                } else {
                                    val lbl = MatchReminderCalculator.formatMinutesLabel(quickReminderLeadMinutes)
                                    "Tek Tıkla Hatırlat ($lbl)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = onEditReminder,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_edit_reminder_${match.id}")
                        ) {
                            Icon(
                                imageVector = if (hasActiveReminder) Icons.Default.Edit else Icons.Default.Alarm,
                                contentDescription = "Hatırlatma süresini ve notu düzenle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Odds Strip (if API-Football odds available)
                if (model.primaryMs1 != null || model.primaryMsX != null || model.primaryMs2 != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OddsMiniChip("MS 1", model.primaryMs1, Modifier.weight(1f))
                        OddsMiniChip("MS X", model.primaryMsX, Modifier.weight(1f))
                        OddsMiniChip("MS 2", model.primaryMs2, Modifier.weight(1f))
                    }
                }

                // Historical Perspective Strip (H2H Summary)
                H2HPerspectiveBlock(
                    homeName = model.homeSnapshot.teamName,
                    awayName = model.awaySnapshot.teamName,
                    h2h = model.h2hSummary,
                    isSyncingHistory = model.isSyncingHistory,
                    onFetchHistory = { onLoadHistory(false) }
                )

                // Expanded Deep Historical Timeline
                AnimatedVisibility(visible = isExpanded) {
                    ExpandedHistoricalSection(
                        model = model,
                        onRefreshHistory = { onLoadHistory(true) },
                        onOpenMatch = onOpenMatch
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarTeamLine(
    snapshot: TeamHistoricalSnapshot,
    score: Int?,
    isWinner: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            CalendarTeamAvatar(teamName = snapshot.teamName, logoUrl = snapshot.logoUrl)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (snapshot.leagueRank > 0) {
                        Text(
                            text = "#${snapshot.leagueRank}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = snapshot.teamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (snapshot.formString.isNotBlank()) {
                    FormPillsRow(formString = snapshot.formString)
                }
            }
        }

        if (score != null) {
            Surface(
                color = if (isWinner) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier.width(30.dp)
            ) {
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    color = if (isWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarTeamAvatar(
    teamName: String,
    logoUrl: String
) {
    val initials = remember(teamName) {
        teamName.trim().split(" ").filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "TK" }
    }
    var logoLoaded by remember(logoUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!logoLoaded) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = "$teamName logosu",
                contentScale = ContentScale.Fit,
                onSuccess = { logoLoaded = true },
                onError = { logoLoaded = false },
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun OddsMiniChip(
    label: String,
    value: Double?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (value != null) formatOdd(value) else "-",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun H2HPerspectiveBlock(
    homeName: String,
    awayName: String,
    h2h: H2HPerspectiveSummary,
    isSyncingHistory: Boolean,
    onFetchHistory: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (h2h.totalMeetings > 0) {
                            "Tarihsel Rekabet (${h2h.totalMeetings} Maç)"
                        } else {
                            "Tarihsel Rekabet"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (h2h.perspectiveTag.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = h2h.perspectiveTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (h2h.totalMeetings > 0) {
                // Segmented H2H proportion bar
                val total = h2h.totalMeetings.coerceAtLeast(1).toFloat()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    if (h2h.homeWins > 0) {
                        Box(
                            modifier = Modifier
                                .weight(h2h.homeWins / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (h2h.draws > 0) {
                        Box(
                            modifier = Modifier
                                .weight(h2h.draws / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    if (h2h.awayWins > 0) {
                        Box(
                            modifier = Modifier
                                .weight(h2h.awayWins / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${homeName.take(10)}: ${h2h.homeWins}G",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ber: ${h2h.draws}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${awayName.take(10)}: ${h2h.awayWins}G",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Ort. ${h2h.avgTotalGoals} Gol • %${h2h.over25Pct} 2.5 Üst • %${h2h.bttsPct} KG Var",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (h2h.lastMeetingSummary.isNotBlank()) {
                    Text(
                        text = "Son H2H: ${h2h.lastMeetingSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kayıtlı H2H geçmişi önbellekte yok.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onFetchHistory,
                        enabled = !isSyncingHistory,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        if (isSyncingHistory) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "API-Football H2H Çek",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("H2H Çek", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedHistoricalSection(
    model: CalendarMatchCardModel,
    onRefreshHistory: () -> Unit,
    onOpenMatch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (model.match.venueName.isNotBlank() || model.match.refereeName.isNotBlank()) {
            val meta = buildString {
                if (model.match.venueName.isNotBlank()) append("Stadyum: ${model.match.venueName}")
                if (model.match.refereeName.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("Hakem: ${model.match.refereeName}")
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (model.h2hSummary.recentH2HMatches.isNotEmpty()) {
            Text(
                text = "Son Karşılaşmalar Zaman Çizelgesi",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            model.h2hSummary.recentH2HMatches.forEach { hm ->
                HistoricalTimelineItemRow(match = hm)
            }
        }

        if (model.homeSnapshot.recentMatches.isNotEmpty() || model.awaySnapshot.recentMatches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecentTeamHistoryMiniList(
                    teamName = model.homeSnapshot.teamName,
                    matches = model.homeSnapshot.recentMatches,
                    modifier = Modifier.weight(1f)
                )
                RecentTeamHistoryMiniList(
                    teamName = model.awaySnapshot.teamName,
                    matches = model.awaySnapshot.recentMatches,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRefreshHistory,
                enabled = !model.isSyncingHistory,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                if (model.isSyncingHistory) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("H2H Yenile", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }

            FilledTonalButton(
                onClick = onOpenMatch,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_open_match_${model.match.id}")
            ) {
                Icon(Icons.Default.SportsSoccer, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Maç Detayı", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun HistoricalTimelineItemRow(match: HistoricalMatchEntity) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${match.homeTeamName} - ${match.awayTeamName}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${match.matchDate}${if (match.league.isNotBlank()) " • ${match.league}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "${match.homeGoals} - ${match.awayGoals}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentTeamHistoryMiniList(
    teamName: String,
    matches: List<HistoricalMatchEntity>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$teamName Son Maçlar",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (matches.isEmpty()) {
                Text(
                    text = "Kayıt yok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matches.forEach { m ->
                    Text(
                        text = "${m.matchDate.takeLast(5)} • ${m.homeTeamName.take(8)} ${m.homeGoals}-${m.awayGoals} ${m.awayTeamName.take(8)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
