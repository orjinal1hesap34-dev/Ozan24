package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.domain.analytics.FormTrendDirection
import com.example.domain.analytics.FormTrendResult
import com.example.domain.analytics.InteractiveStandingRow
import com.example.domain.analytics.LeagueStandingsKpi
import com.example.domain.analytics.StandingZoneType
import com.example.domain.analytics.StandingsScope
import com.example.domain.analytics.StandingsSortColumn
import com.example.domain.analytics.StandingsTableProcessor
import com.example.ui.components.DatabaseRowShimmerList
import com.example.ui.components.FormPillsRow
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.NoDataFoundCard
import com.example.ui.viewmodel.LeagueCatalogOption
import com.example.ui.viewmodel.StandingsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StandingsScreen(
    uiState: StandingsUiState,
    allMatches: List<MatchEntity> = emptyList(),
    historicalMatches: List<HistoricalMatchEntity> = emptyList(),
    onBack: () -> Unit,
    onSelectLeague: (Int, Int?) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenMatch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScope by remember { mutableStateOf(StandingsScope.OVERALL) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var sortColumn by remember { mutableStateOf(StandingsSortColumn.RANK) }
    var sortAscending by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedTeamId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.selectedLeagueId, uiState.selectedSeason) {
        selectedGroup = null
        expandedTeamId = null
        if (uiState.entries.isEmpty() && !uiState.isSyncing) {
            onSelectLeague(uiState.selectedLeagueId, uiState.selectedSeason)
        }
    }

    val tableResult = remember(
        uiState.entries,
        uiState.fallbackTeams,
        selectedScope,
        selectedGroup,
        sortColumn,
        sortAscending,
        searchQuery
    ) {
        StandingsTableProcessor.buildTable(
            entries = uiState.entries,
            fallbackTeams = uiState.fallbackTeams,
            scope = selectedScope,
            selectedGroup = selectedGroup,
            sortColumn = sortColumn,
            sortAscending = sortAscending,
            searchQuery = searchQuery
        )
    }

    val matchesByTeamId = remember(allMatches) {
        val map = LinkedHashMap<String, MatchEntity>()
        allMatches.forEach { m ->
            if (m.homeTeamId !in map) map[m.homeTeamId] = m
            if (m.awayTeamId !in map) map[m.awayTeamId] = m
        }
        map
    }

    val onColumnHeaderClick: (StandingsSortColumn) -> Unit = { clicked ->
        if (sortColumn == clicked) {
            sortAscending = !sortAscending
        } else {
            sortColumn = clicked
            sortAscending = clicked == StandingsSortColumn.RANK
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            StandingsTopBar(
                leagueName = uiState.selectedLeagueName,
                countryName = uiState.selectedCountry,
                season = uiState.selectedSeason,
                lastUpdatedMillis = uiState.lastUpdatedMillis,
                isSyncing = uiState.isSyncing,
                onBack = onBack,
                onRefresh = onRefresh
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "standings_league_selector") {
                    LeagueAndSeasonSelectorCard(
                        leagues = uiState.availableLeagues,
                        selectedLeagueId = uiState.selectedLeagueId,
                        selectedSeason = uiState.selectedSeason,
                        isSyncing = uiState.isSyncing,
                        onSelectLeague = { id, season -> onSelectLeague(id, season) },
                        onSelectSeason = onSelectSeason
                    )
                }

                if (uiState.isSyncing) {
                    item(key = "standings_sync_banner") {
                        LoadingStatusBanner(
                            message = "${uiState.selectedLeagueName} puan durumu API-Football'dan yükleniyor..."
                        )
                    }
                }

                if (uiState.isLoading) {
                    item(key = "standings_shimmer") {
                        DatabaseRowShimmerList(
                            itemCount = 6,
                            loadingText = stringResource(R.string.loading_data)
                        )
                    }
                } else if (tableResult.rows.isEmpty() && searchQuery.isBlank()) {
                    item(key = "standings_empty") {
                        NoDataFoundCard(
                            title = stringResource(R.string.no_data_found),
                            subtitle = uiState.errorMessage
                                ?: "${uiState.selectedLeagueName} (${uiState.selectedSeason}) için API-Football puan durumu kaydı bulunamadı.",
                            primaryActionLabel = "API-Football'dan Çek",
                            onPrimaryAction = onRefresh,
                            testTagName = "standings_no_data_card"
                        )
                    }
                } else {
                    item(key = "standings_kpi_summary") {
                        LeagueKpiSummaryCard(kpi = tableResult.kpi)
                    }

                    item(key = "standings_interactive_controls") {
                        StandingsControlsCard(
                            scope = selectedScope,
                            supportsHomeAwaySplit = tableResult.supportsHomeAwaySplit,
                            groups = tableResult.groups,
                            activeGroup = tableResult.activeGroup,
                            searchQuery = searchQuery,
                            onSelectScope = { newScope ->
                                selectedScope = newScope
                                if (sortColumn == StandingsSortColumn.RANK) {
                                    sortAscending = true
                                }
                            },
                            onSelectGroup = { selectedGroup = it },
                            onSearchChange = { searchQuery = it }
                        )
                    }

                    item(key = "standings_table_header") {
                        StandingsTableHeaderRow(
                            activeSortColumn = sortColumn,
                            sortAscending = sortAscending,
                            onColumnClick = onColumnHeaderClick
                        )
                    }

                    if (tableResult.rows.isEmpty()) {
                        item(key = "standings_search_empty") {
                            NoDataFoundCard(
                                title = "Takım bulunamadı",
                                subtitle = "\"$searchQuery\" aramasıyla eşleşen takım yok.",
                                primaryActionLabel = "Aramayı Temizle",
                                onPrimaryAction = { searchQuery = "" },
                                testTagName = "standings_search_empty_card"
                            )
                        }
                    } else {
                        items(
                            items = tableResult.rows,
                            key = { "${it.groupName}_${it.teamId}" }
                        ) { row ->
                            val isExpanded = expandedTeamId == row.teamId
                            val teamRecent = remember(row.teamId, historicalMatches, isExpanded) {
                                if (!isExpanded) {
                                    emptyList()
                                } else {
                                    historicalMatches.filter {
                                        it.homeTeamId == row.teamId || it.awayTeamId == row.teamId
                                    }.take(3)
                                }
                            }
                            StandingsTeamRowCard(
                                row = row,
                                isExpanded = isExpanded,
                                activeMatch = matchesByTeamId[row.teamId],
                                recentMatches = teamRecent,
                                onToggleExpand = {
                                    expandedTeamId = if (isExpanded) null else row.teamId
                                },
                                onOpenMatch = onOpenMatch
                            )
                        }
                    }

                    if (tableResult.zoneDescriptions.isNotEmpty() || tableResult.rows.any { it.formTrend.direction != FormTrendDirection.NONE }) {
                        item(key = "standings_zone_legend") {
                            ZoneLegendCard(zones = tableResult.zoneDescriptions)
                        }
                    }
                }

                item(key = "standings_bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StandingsTopBar(
    leagueName: String,
    countryName: String,
    season: Int,
    lastUpdatedMillis: Long?,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val timeText = remember(lastUpdatedMillis) {
        lastUpdatedMillis?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))
        }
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
                            .testTag("standings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.standings_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            if (countryName.isNotBlank()) append("$countryName • ")
                            append("$leagueName ($season)")
                            if (!timeText.isNullOrBlank()) append(" • Güncel $timeText")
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

                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("standings_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Puan durumunu yenile",
                        tint = if (isSyncing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun LeagueAndSeasonSelectorCard(
    leagues: List<LeagueCatalogOption>,
    selectedLeagueId: Int,
    selectedSeason: Int,
    isSyncing: Boolean,
    onSelectLeague: (Int, Int?) -> Unit,
    onSelectSeason: (Int) -> Unit
) {
    var showLeagueMenu by remember { mutableStateOf(false) }
    val selectedOption = leagues.find { it.leagueId == selectedLeagueId } ?: leagues.firstOrNull()

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { showLeagueMenu = !showLeagueMenu },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("standings_league_dropdown_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Seçili Lig (API-Football)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (selectedOption != null) {
                                        if (selectedOption.country.isNotBlank()) {
                                            "${selectedOption.name} (${selectedOption.country})"
                                        } else {
                                            selectedOption.name
                                        }
                                    } else {
                                        "Lig #$selectedLeagueId"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showLeagueMenu) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Lig seç",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = showLeagueMenu) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            leagues.forEachIndexed { index, opt ->
                                val isSelected = opt.leagueId == selectedLeagueId
                                val badge = when {
                                    opt.hasActiveFixtures -> " • Canlı/Bülten"
                                    opt.hasCachedStandings -> " • Önbellek"
                                    else -> ""
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            showLeagueMenu = false
                                            onSelectLeague(opt.leagueId, opt.defaultSeason)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (opt.country.isNotBlank()) {
                                            "${opt.name} (${opt.country})$badge"
                                        } else {
                                            "${opt.name}$badge"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (index < leagues.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }

            if (leagues.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    leagues.take(8).forEach { opt ->
                        FilterChip(
                            selected = opt.leagueId == selectedLeagueId,
                            onClick = { onSelectLeague(opt.leagueId, opt.defaultSeason) },
                            label = {
                                Text(
                                    text = opt.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("standings_quick_league_${opt.leagueId}")
                        )
                    }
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
                    text = "Sezon:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(2025, 2024, 2023, 2022).forEach { year ->
                    FilterChip(
                        selected = selectedSeason == year,
                        enabled = !isSyncing,
                        onClick = { onSelectSeason(year) },
                        label = {
                            Text(
                                text = "$year",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("standings_season_chip_$year")
                    )
                }
            }
        }
    }
}

@Composable
private fun LeagueKpiSummaryCard(kpi: LeagueStandingsKpi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StandingsKpiPill(
            title = "Lider",
            value = kpi.leaderName.ifBlank { "-" },
            subtitle = "${kpi.leaderPoints} Puan",
            accent = MaterialTheme.colorScheme.primary
        )
        StandingsKpiPill(
            title = "En Golcü",
            value = kpi.topScorerName.ifBlank { "-" },
            subtitle = "${kpi.topScorerGoals} Gol",
            accent = MaterialTheme.colorScheme.tertiary
        )
        StandingsKpiPill(
            title = "En İyi Savunma",
            value = kpi.bestDefenseName.ifBlank { "-" },
            subtitle = "${kpi.bestDefenseGoalsAgainst} Yenen",
            accent = MaterialTheme.colorScheme.secondary
        )
        StandingsKpiPill(
            title = "Maç Başı Gol",
            value = String.format(Locale.US, "%.2f", kpi.avgGoalsPerMatch),
            subtitle = "${kpi.teamCount} Takım • ${kpi.totalGoals} Gol",
            accent = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StandingsKpiPill(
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
                .widthIn(min = 128.dp, max = 180.dp)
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
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StandingsControlsCard(
    scope: StandingsScope,
    supportsHomeAwaySplit: Boolean,
    groups: List<String>,
    activeGroup: String,
    searchQuery: String,
    onSelectScope: (StandingsScope) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StandingsScope.entries.forEach { item ->
                val enabled = item == StandingsScope.OVERALL || supportsHomeAwaySplit
                FilterChip(
                    selected = scope == item,
                    enabled = enabled,
                    onClick = { onSelectScope(item) },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("standings_scope_${item.name.lowercase(Locale.ROOT)}")
                )
            }
        }

        if (groups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                groups.forEach { group ->
                    FilterChip(
                        selected = group == activeGroup,
                        onClick = { onSelectGroup(group) },
                        label = {
                            Text(
                                text = group,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Tablo içinde takım ara...",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Takım ara",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = {
                            onSearchChange("")
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Aramayı temizle"
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { focusManager.clearFocus() }
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("standings_team_search_input")
        )
    }
}

@Composable
private fun StandingsTableHeaderRow(
    activeSortColumn: StandingsSortColumn,
    sortAscending: Boolean,
    onColumnClick: (StandingsSortColumn) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("standings_table_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SortableHeaderCell(
                column = StandingsSortColumn.RANK,
                isActive = activeSortColumn == StandingsSortColumn.RANK,
                sortAscending = sortAscending,
                onClick = { onColumnClick(StandingsSortColumn.RANK) },
                modifier = Modifier.width(34.dp)
            )
            Text(
                text = "Takım",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            SortableHeaderCell(
                column = StandingsSortColumn.PLAYED,
                isActive = activeSortColumn == StandingsSortColumn.PLAYED,
                sortAscending = sortAscending,
                onClick = { onColumnClick(StandingsSortColumn.PLAYED) },
                modifier = Modifier.width(30.dp)
            )
            SortableHeaderCell(
                column = StandingsSortColumn.WINS,
                isActive = activeSortColumn == StandingsSortColumn.WINS,
                sortAscending = sortAscending,
                onClick = { onColumnClick(StandingsSortColumn.WINS) },
                modifier = Modifier.width(30.dp)
            )
            Text(
                text = "B",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp)
            )
            Text(
                text = "M",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp)
            )
            SortableHeaderCell(
                column = StandingsSortColumn.GOAL_DIFF,
                isActive = activeSortColumn == StandingsSortColumn.GOAL_DIFF,
                sortAscending = sortAscending,
                onClick = { onColumnClick(StandingsSortColumn.GOAL_DIFF) },
                modifier = Modifier.width(36.dp)
            )
            SortableHeaderCell(
                column = StandingsSortColumn.POINTS,
                isActive = activeSortColumn == StandingsSortColumn.POINTS,
                sortAscending = sortAscending,
                onClick = { onColumnClick(StandingsSortColumn.POINTS) },
                modifier = Modifier.width(38.dp)
            )
        }
    }
}

@Composable
private fun SortableHeaderCell(
    column: StandingsSortColumn,
    isActive: Boolean,
    sortAscending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("standings_sort_${column.name.lowercase(Locale.ROOT)}"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = column.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isActive) {
            Icon(
                imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = "${column.fullLabel} sıralaması",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun zoneColorFor(zoneType: StandingZoneType): Color {
    return when (zoneType) {
        StandingZoneType.CHAMPIONS_PROMOTION -> MaterialTheme.colorScheme.primary
        StandingZoneType.EUROPA_PLAYOFF -> MaterialTheme.colorScheme.secondary
        StandingZoneType.RELEGATION_PLAYOFF -> MaterialTheme.colorScheme.tertiary
        StandingZoneType.RELEGATION -> MaterialTheme.colorScheme.error
        StandingZoneType.NONE -> Color.Transparent
    }
}

@Composable
private fun StandingsTeamRowCard(
    row: InteractiveStandingRow,
    isExpanded: Boolean,
    activeMatch: MatchEntity?,
    recentMatches: List<HistoricalMatchEntity>,
    onToggleExpand: () -> Unit,
    onOpenMatch: (String) -> Unit
) {
    val zoneColor = zoneColorFor(row.zoneType)

    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isExpanded) 1.4.dp else 1.dp,
            color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("standings_team_row_${row.teamId}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (zoneColor == Color.Transparent) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f) else zoneColor)
                )

                Row(
                    modifier = Modifier.width(30.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${row.displayRank}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (zoneColor != Color.Transparent) zoneColor else MaterialTheme.colorScheme.onSurface
                    )
                }

                TeamBadgeAvatar(
                    teamName = row.teamName,
                    logoUrl = row.teamLogoUrl
                )
                Spacer(Modifier.width(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = row.teamName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        FormTrendArrowBadge(
                            trend = row.formTrend,
                            modifier = Modifier.testTag("standings_form_trend_${row.teamId}")
                        )
                    }
                    if (row.form.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FormPillsRow(formString = row.form)
                        }
                    }
                }

                StatCellText("${row.played}", Modifier.width(30.dp))
                StatCellText("${row.wins}", Modifier.width(30.dp))
                StatCellText("${row.draws}", Modifier.width(26.dp))
                StatCellText("${row.losses}", Modifier.width(26.dp))

                val diffStr = if (row.goalsDiff > 0) "+${row.goalsDiff}" else "${row.goalsDiff}"
                val diffColor = when {
                    row.goalsDiff > 0 -> MaterialTheme.colorScheme.primary
                    row.goalsDiff < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = diffStr,
                    style = MaterialTheme.typography.labelMedium,
                    color = diffColor,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(36.dp)
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.width(38.dp)
                ) {
                    Text(
                        text = "${row.points}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (row.description.isNotBlank()) {
                        Surface(
                            color = zoneColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = StandingsTableProcessor.translateZoneDescription(row.description),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (zoneColor != Color.Transparent) zoneColor else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (row.formTrend.direction != FormTrendDirection.NONE) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FormTrendArrowBadge(trend = row.formTrend)
                                    Text(
                                        text = "Form Trendi (Son ${row.formTrend.matchCount} Maç)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = row.formTrend.summaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when (row.formTrend.direction) {
                                        FormTrendDirection.RISING -> MaterialTheme.colorScheme.primary
                                        FormTrendDirection.FALLING -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniStandingMetricBox(
                            label = "Galibiyet %",
                            value = "%${row.winRatePct}",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStandingMetricBox(
                            label = "Atılan / Maç",
                            value = "${row.goalsPerMatch}",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStandingMetricBox(
                            label = "Yenen / Maç",
                            value = "${row.concededPerMatch}",
                            modifier = Modifier.weight(1f)
                        )
                        MiniStandingMetricBox(
                            label = "Goller",
                            value = "${row.goalsFor}:${row.goalsAgainst}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (row.hasHomeAwaySplit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "İç Saha (${row.homePoints} P)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${row.homePlayed}M • ${row.homeWins}G ${row.homeDraws}B ${row.homeLosses}M • ${row.homeGoalsFor}:${row.homeGoalsAgainst}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Deplasman (${row.awayPoints} P)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${row.awayPlayed}M • ${row.awayWins}G ${row.awayDraws}B ${row.awayLosses}M • ${row.awayGoalsFor}:${row.awayGoalsAgainst}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (recentMatches.isNotEmpty()) {
                        Text(
                            text = "Son Kayıtlı Maçlar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        recentMatches.forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${rec.homeTeamName} - ${rec.awayTeamName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${rec.homeGoals} - ${rec.awayGoals}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (activeMatch != null) {
                        OutlinedButton(
                            onClick = { onOpenMatch(activeMatch.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("standings_open_match_${activeMatch.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsSoccer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Bülten Maçına Git: ${activeMatch.homeTeamName} - ${activeMatch.awayTeamName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamBadgeAvatar(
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
private fun StatCellText(
    value: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

@Composable
private fun MiniStandingMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FormTrendArrowBadge(
    trend: FormTrendResult,
    modifier: Modifier = Modifier
) {
    if (trend.direction == FormTrendDirection.NONE) return
    val (bg, fg, icon) = when (trend.direction) {
        FormTrendDirection.RISING -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
            MaterialTheme.colorScheme.primary,
            Icons.Default.ArrowUpward
        )
        FormTrendDirection.FALLING -> Triple(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
            MaterialTheme.colorScheme.error,
            Icons.Default.ArrowDownward
        )
        FormTrendDirection.STEADY -> Triple(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.AutoMirrored.Filled.TrendingFlat
        )
        FormTrendDirection.NONE -> return
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(5.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Form trendi: ${trend.summaryText}",
            tint = fg,
            modifier = Modifier
                .padding(horizontal = 3.dp, vertical = 2.dp)
                .size(12.dp)
        )
    }
}

@Composable
private fun ZoneLegendCard(zones: List<Pair<StandingZoneType, String>>) {
    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Sıralama Bölgeleri & Form Trendi",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            zones.forEach { (zoneType, desc) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(zoneColorFor(zoneType))
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FormTrendArrowBadge(
                        trend = FormTrendResult(direction = FormTrendDirection.RISING, summaryText = "Yükseliş")
                    )
                    Text(
                        text = "Son 5 maç yükseliş",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FormTrendArrowBadge(
                        trend = FormTrendResult(direction = FormTrendDirection.FALLING, summaryText = "Düşüş")
                    )
                    Text(
                        text = "Son 5 maç düşüş",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
