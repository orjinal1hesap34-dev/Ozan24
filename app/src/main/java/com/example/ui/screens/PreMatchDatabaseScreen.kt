package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.LeagueEntity
import com.example.data.local.TeamEntity
import com.example.domain.analytics.HeadToHeadComparisonProcessor
import com.example.domain.analytics.MatchAnalyticalModel
import com.example.ui.components.DatabaseRowShimmerList
import com.example.ui.components.FormPillsRow
import com.example.ui.components.GoalTrendsChartCard
import com.example.ui.components.H2HSummaryDistributionCard
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.NoDataFoundCard
import com.example.ui.components.PoissonScoreHeatmap
import com.example.ui.components.SideBySideStatsChartCard
import com.example.ui.viewmodel.DatabaseUiState

private data class LeagueOption(
    val leagueId: Int,
    val name: String,
    val country: String,
    val defaultSeason: Int
)

private val fallbackPopularLeagues = listOf(
    LeagueOption(203, "Süper Lig", "Türkiye", 2024),
    LeagueOption(39, "Premier League", "İngiltere", 2024),
    LeagueOption(140, "La Liga", "İspanya", 2024),
    LeagueOption(135, "Serie A", "İtalya", 2024),
    LeagueOption(78, "Bundesliga", "Almanya", 2024),
    LeagueOption(61, "Ligue 1", "Fransa", 2024),
    LeagueOption(2, "UEFA Champions League", "Avrupa", 2024)
)

@Composable
fun PreMatchDatabaseScreen(
    teams: List<TeamEntity>,
    leagues: List<LeagueEntity> = emptyList(),
    historicalMatches: List<HistoricalMatchEntity>,
    preferredSeason: Int = 0,
    isSyncing: Boolean = false,
    dbUiState: DatabaseUiState = DatabaseUiState(isLoading = false, isSyncing = isSyncing),
    onSyncLeagueSeason: (Int, Int) -> Unit = { _, _ -> },
    onRefreshTeamRecent: (String) -> Unit = {},
    onSimulateMatchup: (TeamEntity, TeamEntity, List<HistoricalMatchEntity>) -> MatchAnalyticalModel,
    onOpenStandings: (Int?, Int?) -> Unit = { _, _ -> },
    onOpenCalendar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeSyncing = isSyncing || dbUiState.isSyncing
    val isInitialLoading = dbUiState.isLoading || (activeSyncing && teams.isEmpty() && historicalMatches.isEmpty())
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedLeagueFilter by remember { mutableStateOf("Tümü") }
    var expandedTeamId by remember { mutableStateOf<String?>(null) }

    val distinctTeamLeagues = remember(teams) { listOf("Tümü") + teams.map { it.league }.distinct() }

    val leagueOptions = remember(leagues) {
        val fromDb = leagues.map {
            LeagueOption(
                leagueId = it.leagueId,
                name = it.name,
                country = it.countryName,
                defaultSeason = it.currentSeason.takeIf { s -> s > 2000 } ?: 2024
            )
        }
        val merged = (fromDb + fallbackPopularLeagues).distinctBy { it.leagueId }
        merged.take(25)
    }

    var selectedFetchLeagueId by remember(leagueOptions) {
        mutableIntStateOf(leagueOptions.firstOrNull()?.leagueId ?: 203)
    }
    var selectedFetchSeason by remember(preferredSeason) {
        mutableIntStateOf(if (preferredSeason > 2000) preferredSeason else 2024)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Maç Öncesi İstatistik Veritabanı",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${teams.size} Kulüp • ${historicalMatches.size} Geçmiş Maç (API-Football + Room Önbellek)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeSyncing) {
                LoadingStatusBanner(
                    message = dbUiState.loadingMessage,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Takımlar", maxLines = 1) },
                    icon = { Icon(Icons.Default.QueryStats, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("db_tab_teams")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("H2H Simülatör", maxLines = 1) },
                    icon = { Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("db_tab_h2h")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Geçmiş Maçlar", maxLines = 1) },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("db_tab_history")
                )
            }

            when (selectedTab) {
                0 -> {
                    val filteredTeams = if (selectedLeagueFilter == "Tümü") {
                        teams
                    } else {
                        teams.filter { it.league == selectedLeagueFilter }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            ApiFootballLeagueFetcherCard(
                                leagueOptions = leagueOptions,
                                selectedLeagueId = selectedFetchLeagueId,
                                selectedSeason = selectedFetchSeason,
                                isSyncing = isSyncing,
                                startExpanded = teams.isEmpty(),
                                onSelectLeague = { selectedFetchLeagueId = it },
                                onSelectSeason = { selectedFetchSeason = it },
                                onFetchClick = { onSyncLeagueSeason(selectedFetchLeagueId, selectedFetchSeason) }
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenStandings(selectedFetchLeagueId, selectedFetchSeason) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_standings_from_db_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Leaderboard,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Puan Durumu", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenCalendar,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_calendar_from_db_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Maç Takvimi", maxLines = 1)
                                }
                            }
                        }

                        if (distinctTeamLeagues.size > 1) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    distinctTeamLeagues.forEach { lg ->
                                        FilterChip(
                                            selected = lg == selectedLeagueFilter,
                                            onClick = { selectedLeagueFilter = lg },
                                            label = { Text(lg, style = MaterialTheme.typography.labelMedium) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredTeams.isEmpty()) {
                            item(key = "db_teams_loading_or_empty") {
                                if (isInitialLoading || activeSyncing) {
                                    DatabaseRowShimmerList(
                                        itemCount = 5,
                                        loadingText = dbUiState.loadingMessage
                                    )
                                } else {
                                    NoDataFoundCard(
                                        title = dbUiState.emptyMessage,
                                        subtitle = dbUiState.errorMessage
                                            ?: "Henüz kayıtlı takım istatistiği bulunamadı. Yukarıdan bir lig ve sezon seçip 'Lig Verilerini Çek' butonuna dokunun.",
                                        primaryActionLabel = "Lig Verilerini Çek",
                                        onPrimaryAction = {
                                            onSyncLeagueSeason(selectedFetchLeagueId, selectedFetchSeason)
                                        },
                                        testTagName = "db_teams_no_data_card"
                                    )
                                }
                            }
                        } else {
                            items(filteredTeams, key = { it.id }) { team ->
                                val recent = remember(team.id, historicalMatches) {
                                    historicalMatches.filter {
                                        it.homeTeamId == team.id || it.awayTeamId == team.id
                                    }.take(5)
                                }
                                TeamDatabaseCard(
                                    team = team,
                                    recentMatches = recent,
                                    isExpanded = expandedTeamId == team.id,
                                    onRefreshTeamRecent = { onRefreshTeamRecent(team.id) },
                                    onToggleExpand = {
                                        expandedTeamId = if (expandedTeamId == team.id) null else team.id
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    H2HComparisonContent(
                        teams = teams,
                        historicalMatches = historicalMatches,
                        isLoading = isInitialLoading || activeSyncing,
                        loadingText = dbUiState.loadingMessage,
                        onOpenTeamsTab = { selectedTab = 0 },
                        onSimulateMatchup = onSimulateMatchup
                    )
                }

                else -> {
                    val filteredHistory = if (selectedLeagueFilter == "Tümü") {
                        historicalMatches
                    } else {
                        historicalMatches.filter { it.league == selectedLeagueFilter }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (distinctTeamLeagues.size > 1) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    distinctTeamLeagues.forEach { lg ->
                                        FilterChip(
                                            selected = lg == selectedLeagueFilter,
                                            onClick = { selectedLeagueFilter = lg },
                                            label = { Text(lg, style = MaterialTheme.typography.labelMedium) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredHistory.isEmpty()) {
                            item(key = "db_history_loading_or_empty") {
                                if (isInitialLoading || activeSyncing) {
                                    DatabaseRowShimmerList(
                                        itemCount = 5,
                                        loadingText = dbUiState.loadingMessage
                                    )
                                } else {
                                    NoDataFoundCard(
                                        title = dbUiState.emptyMessage,
                                        subtitle = dbUiState.errorMessage
                                            ?: "Geçmiş maç verisi bulunamadı. 'Takımlar' sekmesinden lig & sezon fikstürü çekebilir veya bir takım kartını açıp son maçları yenileyebilirsiniz.",
                                        primaryActionLabel = "Takımlar Sekmesine Git",
                                        onPrimaryAction = { selectedTab = 0 },
                                        testTagName = "db_history_no_data_card"
                                    )
                                }
                            }
                        } else {
                            items(filteredHistory, key = { it.id }) { h ->
                                HistoricalMatchRowCard(record = h)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiFootballLeagueFetcherCard(
    leagueOptions: List<LeagueOption>,
    selectedLeagueId: Int,
    selectedSeason: Int,
    isSyncing: Boolean,
    startExpanded: Boolean,
    onSelectLeague: (Int) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onFetchClick: () -> Unit
) {
    var expanded by remember(startExpanded) { mutableStateOf(startExpanded) }
    var showLeagueMenu by remember { mutableStateOf(false) }
    val selectedOption = leagueOptions.find { it.leagueId == selectedLeagueId } ?: leagueOptions.first()

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("api_league_fetcher_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "API-Football Lig & Sezon Veri Çekici",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${selectedOption.name} • $selectedSeason Sezonu (Puan Durumu & Fikstür)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Daralt" else "Genişlet",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { showLeagueMenu = !showLeagueMenu },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("fetch_league_dropdown_btn")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Seçili Lig",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = if (selectedOption.country.isNotBlank()) {
                                            "${selectedOption.name} (${selectedOption.country})"
                                        } else {
                                            selectedOption.name
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = if (showLeagueMenu) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showLeagueMenu) "Lig listesini kapat" else "Lig listesini aç"
                                )
                            }
                        }

                        AnimatedVisibility(visible = showLeagueMenu) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    leagueOptions.forEachIndexed { index, opt ->
                                        val isSelected = opt.leagueId == selectedLeagueId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clickable {
                                                    onSelectLeague(opt.leagueId)
                                                    showLeagueMenu = false
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (opt.country.isNotBlank()) "${opt.name} (${opt.country})" else opt.name,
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
                                        if (index < leagueOptions.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        }
                                    }
                                }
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
                        Text(
                            text = "Sezon:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(2025, 2024, 2023, 2022).forEach { yr ->
                            FilterChip(
                                selected = selectedSeason == yr,
                                onClick = { onSelectSeason(yr) },
                                label = { Text("$yr") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    Button(
                        onClick = onFetchClick,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("fetch_league_season_btn")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Veriler Çekiliyor...")
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Lig Verilerini Çek")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamDatabaseCard(
    team: TeamEntity,
    recentMatches: List<HistoricalMatchEntity>,
    isExpanded: Boolean,
    onRefreshTeamRecent: () -> Unit,
    onToggleExpand: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("team_db_card_${team.id}"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (team.leagueRank > 0) "${team.leagueRank}. ${team.name}" else team.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (team.played > 0) {
                            "${team.league} • ${team.played} Maç • ${team.points} Puan (${team.wins}G ${team.draws}B ${team.losses}M)"
                        } else {
                            "${team.league} • Puan durumu henüz yüklenmedi"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Detayları aç",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (team.played > 0 || team.formString.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormPillsRow(formString = team.formString)
                    if (team.played > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBadgeChip("Ort.Gol ${team.xgForAvg}")
                            StatBadgeChip("Puan ${team.points}")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (team.played > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatMetricBox("İç Saha Gol", "${team.homeGoalsForAvg} / ${team.homeGoalsAgainstAvg}", Modifier.weight(1f))
                            StatMetricBox("Deplasman Gol", "${team.awayGoalsForAvg} / ${team.awayGoalsAgainstAvg}", Modifier.weight(1f))
                            StatMetricBox("Toplam Gol", "${team.goalsFor} : ${team.goalsAgainst}", Modifier.weight(1f))
                        }
                    } else {
                        Text(
                            text = "Detaylı puan durumu istatistiği henüz yüklenmedi. Yukarıdan ilgili ligi seçip verileri çekebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Son Maçları (${recentMatches.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        TextButton(onClick = onRefreshTeamRecent) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Son Maçları Çek")
                        }
                    }

                    if (recentMatches.isEmpty()) {
                        Text(
                            text = "Bu takım için kayıtlı geçmiş maç verisi bulunamadı.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recentMatches.forEach { rec ->
                            HistoricalMatchRowCard(record = rec)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun H2HComparisonContent(
    teams: List<TeamEntity>,
    historicalMatches: List<HistoricalMatchEntity>,
    isLoading: Boolean = false,
    loadingText: String = "Yükleniyor...",
    onOpenTeamsTab: () -> Unit,
    onSimulateMatchup: (TeamEntity, TeamEntity, List<HistoricalMatchEntity>) -> MatchAnalyticalModel
) {
    if (teams.size < 2) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            if (isLoading) {
                DatabaseRowShimmerList(
                    itemCount = 4,
                    loadingText = loadingText
                )
            } else {
                NoDataFoundCard(
                    title = "Veri bulunamadı",
                    subtitle = "Kafa kafaya karşılaştırma için en az 2 takım verisi gerekiyor. 'Takımlar' sekmesinden lig ve sezon seçip veri çekebilirsiniz.",
                    primaryActionLabel = "Takımlar Sekmesine Git",
                    onPrimaryAction = onOpenTeamsTab,
                    testTagName = "h2h_no_data_card"
                )
            }
        }
        return
    }

    var homeTeam by remember(teams) { mutableStateOf(teams.first()) }
    var awayTeam by remember(teams) { mutableStateOf(teams.getOrElse(1) { teams.first() }) }
    var showHomeMenu by remember { mutableStateOf(false) }
    var showAwayMenu by remember { mutableStateOf(false) }

    val h2h = remember(homeTeam.id, awayTeam.id, historicalMatches) {
        historicalMatches.filter {
            (it.homeTeamId == homeTeam.id && it.awayTeamId == awayTeam.id) ||
                (it.homeTeamId == awayTeam.id && it.awayTeamId == homeTeam.id)
        }
    }
    val model = remember(homeTeam, awayTeam, h2h) {
        onSimulateMatchup(homeTeam, awayTeam, h2h)
    }
    val comparisonSnapshot = remember(homeTeam, awayTeam, historicalMatches) {
        HeadToHeadComparisonProcessor.buildSnapshot(homeTeam, awayTeam, historicalMatches)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    Text("İki Takım Seç & Kafa Kafaya (H2H) Analiz", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                val next = !showHomeMenu
                                showHomeMenu = next
                                if (next) showAwayMenu = false
                            },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("select_home_team_btn")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Ev Sahibi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(homeTeam.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        IconButton(
                            onClick = {
                                val prevHome = homeTeam
                                homeTeam = awayTeam
                                awayTeam = prevHome
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("swap_h2h_teams_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Takımları değiştir",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Surface(
                            onClick = {
                                val next = !showAwayMenu
                                showAwayMenu = next
                                if (next) showHomeMenu = false
                            },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("select_away_team_btn")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Deplasman", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(awayTeam.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    AnimatedVisibility(visible = showHomeMenu || showAwayMenu) {
                        val selectingHome = showHomeMenu
                        val activeTeamId = if (selectingHome) homeTeam.id else awayTeam.id
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = if (selectingHome) "Ev Sahibi Takımı Seç" else "Deplasman Takımını Seç",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectingHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                teams.forEachIndexed { index, t ->
                                    val isSelected = t.id == activeTeamId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                if (selectingHome) {
                                                    homeTeam = t
                                                    showHomeMenu = false
                                                } else {
                                                    awayTeam = t
                                                    showAwayMenu = false
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${t.name} (${t.league})",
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
                                    if (index < teams.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMetricBox("Beklenen xG", "${model.expectedHomeGoals} - ${model.expectedAwayGoals}", Modifier.weight(1f))
                        StatMetricBox("MS 1 / X / 2", "%${model.homeWinProbPct.toInt()} / %${model.drawProbPct.toInt()} / %${model.awayWinProbPct.toInt()}", Modifier.weight(1.3f))
                        StatMetricBox("2.5 Ü / KG", "%${model.over25ProbPct.toInt()} / %${model.kgVarProbPct.toInt()}", Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            H2HSummaryDistributionCard(snapshot = comparisonSnapshot)
        }

        item {
            SideBySideStatsChartCard(snapshot = comparisonSnapshot)
        }

        item {
            GoalTrendsChartCard(snapshot = comparisonSnapshot)
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(modifier = Modifier.padding(14.dp)) {
                    PoissonScoreHeatmap(
                        homeName = homeTeam.shortName,
                        awayName = awayTeam.shortName,
                        matrix = model.scoreMatrix
                    )
                }
            }
        }

        item {
            Text(
                text = "Kafa Kafaya (H2H) Geçmiş Kayıtlar (${h2h.size} Maç)",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (h2h.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Bu iki takım arasında kayıtlı H2H maçı bulunamadı.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(h2h, key = { it.id }) { rec ->
                HistoricalMatchRowCard(record = rec)
            }
        }
    }
}

@Composable
fun HistoricalMatchRowCard(record: HistoricalMatchEntity) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${record.matchDate} • ${record.league}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "İY ${record.htHomeGoals}-${record.htAwayGoals}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = record.homeTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "${record.homeGoals} - ${record.awayGoals}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = record.awayTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.homeXg > 0.0 || record.awayXg > 0.0) {
                Text(
                    text = "xG: ${record.homeXg} - ${record.awayXg}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatBadgeChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
