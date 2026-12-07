package com.example.domain.analytics

import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.HistoricalMatchEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.TeamEntity
import com.example.ui.viewmodel.MatchSearchFilter
import com.example.ui.viewmodel.leagueToCountry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class CalendarPerspectiveFilter(val label: String) {
    ALL("Tümü"),
    WITH_HISTORY("H2H Kayıtlı"),
    LIVE("Canlı"),
    UPCOMING("Başlamamış"),
    FINISHED("Biten")
}

enum class CalendarGroupingMode(val label: String) {
    TIME_SLOT("Saat Sırası"),
    LEAGUE("Lig Grubu")
}

enum class CalendarViewMode(val label: String) {
    ALL_UPCOMING("Tüm Yaklaşanlar"),
    SELECTED_DAY("Seçili Gün")
}

data class CalendarDayTab(
    val dateIso: String,
    val dayNumberText: String,
    val monthShortTr: String,
    val weekdayShortTr: String,
    val relativeLabel: String,
    val matchCount: Int,
    val liveCount: Int,
    val isToday: Boolean,
    val upcomingCount: Int = 0,
    val reminderCount: Int = 0
)

data class CalendarMonthCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val totalMatches: Int,
    val upcomingCount: Int,
    val liveCount: Int,
    val reminderCount: Int
)

data class CalendarMonthGrid(
    val monthTitleTr: String = "",
    val yearMonthKey: String = "",
    val weekdayHeaders: List<String> = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"),
    val cells: List<CalendarMonthCell> = emptyList()
)

data class H2HPerspectiveSummary(
    val totalMeetings: Int = 0,
    val homeWins: Int = 0,
    val draws: Int = 0,
    val awayWins: Int = 0,
    val avgTotalGoals: Double = 0.0,
    val over25Pct: Int = 0,
    val bttsPct: Int = 0,
    val lastMeetingSummary: String = "",
    val perspectiveTag: String = "",
    val recentH2HMatches: List<HistoricalMatchEntity> = emptyList()
)

data class TeamHistoricalSnapshot(
    val teamId: String,
    val teamName: String,
    val logoUrl: String = "",
    val leagueRank: Int = 0,
    val formString: String = "",
    val seasonGoalsForAvg: Double = 0.0,
    val seasonGoalsAgainstAvg: Double = 0.0,
    val recentMatches: List<HistoricalMatchEntity> = emptyList()
)

data class CalendarMatchCardModel(
    val match: MatchEntity,
    val kickoffTimeText: String,
    val timeSlotLabel: String,
    val countryLabel: String,
    val homeSnapshot: TeamHistoricalSnapshot,
    val awaySnapshot: TeamHistoricalSnapshot,
    val h2hSummary: H2HPerspectiveSummary,
    val primaryMs1: Double? = null,
    val primaryMsX: Double? = null,
    val primaryMs2: Double? = null,
    val isSyncingHistory: Boolean = false,
    val dateIso: String = "",
    val dateSectionLabel: String = ""
)

data class CalendarDaySummary(
    val selectedDateIso: String = "",
    val totalMatches: Int = 0,
    val liveCount: Int = 0,
    val upcomingCount: Int = 0,
    val finishedCount: Int = 0,
    val distinctLeaguesCount: Int = 0,
    val matchesWithH2HCount: Int = 0,
    val historicalAvgGoalsAcrossMatches: Double = 0.0,
    val topHistoricalRivalryTitle: String = "",
    val topHistoricalRivalryMeta: String = "",
    val allUpcomingTotalCount: Int = 0,
    val allUpcomingDaysCount: Int = 0,
    val activeRemindersCount: Int = 0
)

data class MatchDayCalendarResult(
    val dayTabs: List<CalendarDayTab> = emptyList(),
    val monthGrid: CalendarMonthGrid = CalendarMonthGrid(),
    val summary: CalendarDaySummary = CalendarDaySummary(),
    val availableLeagues: List<String> = listOf("Tümü"),
    val matches: List<CalendarMatchCardModel> = emptyList(),
    val allUpcomingMatches: List<CalendarMatchCardModel> = emptyList()
)

object MatchDayCalendarProcessor {

    private val istanbulTz: TimeZone get() = TimeZone.getTimeZone("Europe/Istanbul")

    private val trMonthsShort = arrayOf(
        "Oca", "Şub", "Mar", "Nis", "May", "Haz",
        "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
    )

    private val trMonthsFull = arrayOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
    )

    private val trWeekdaysShort = mapOf(
        Calendar.MONDAY to "Pzt",
        Calendar.TUESDAY to "Sal",
        Calendar.WEDNESDAY to "Çar",
        Calendar.THURSDAY to "Per",
        Calendar.FRIDAY to "Cum",
        Calendar.SATURDAY to "Cmt",
        Calendar.SUNDAY to "Paz"
    )

    fun epochToIstanbulDateIso(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = istanbulTz
        return fmt.format(Date(epochMillis))
    }

    fun epochToIstanbulTimeHm(epochMillis: Long): String {
        if (epochMillis <= 0L) return "--:--"
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        fmt.timeZone = istanbulTz
        return fmt.format(Date(epochMillis))
    }

    fun formatDateSectionLabelTr(dateIso: String, todayMillis: Long): String {
        if (dateIso.isBlank()) return "Tarih Belirsiz"
        val todayIso = epochToIstanbulDateIso(todayMillis)
        val tomorrowCal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = todayMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val tomorrowIso = epochToIstanbulDateIso(tomorrowCal.timeInMillis)

        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val year = parts[0].toIntOrNull() ?: return dateIso
        val month = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
        val day = (parts[2].toIntOrNull() ?: 1).coerceIn(1, 31)

        val cal = Calendar.getInstance(istanbulTz).apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthText = trMonthsShort[month - 1]
        val weekday = trWeekdaysShort[cal.get(Calendar.DAY_OF_WEEK)].orEmpty()
        val formatted = String.format(Locale.US, "%02d %s %s", day, monthText, weekday)

        return when (dateIso) {
            todayIso -> "Bugün • $formatted"
            tomorrowIso -> "Yarın • $formatted"
            else -> formatted
        }
    }

    fun buildCalendarWindow(
        todayMillis: Long,
        daysBefore: Int = 3,
        daysAfter: Int = 3,
        matches: List<MatchEntity> = emptyList(),
        remindersByMatchId: Map<String, MatchReminderEntity> = emptyMap()
    ): List<CalendarDayTab> {
        val todayIso = epochToIstanbulDateIso(todayMillis)
        val countsByDate = matches
            .filter { it.kickoffEpochMillis > 0L }
            .groupBy { epochToIstanbulDateIso(it.kickoffEpochMillis) }

        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysBefore)
        }

        val totalDays = daysBefore + daysAfter + 1
        val tabs = ArrayList<CalendarDayTab>(totalDays)
        for (idx in 0 until totalDays) {
            val offset = idx - daysBefore
            val dateIso = epochToIstanbulDateIso(cal.timeInMillis)
            val dayNum = String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH))
            val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
            val weekday = trWeekdaysShort[cal.get(Calendar.DAY_OF_WEEK)].orEmpty()
            val dayMatches = countsByDate[dateIso].orEmpty()
            val liveOnDay = if (dateIso == todayIso) {
                matches.count { it.isLive }
            } else {
                dayMatches.count { it.isLive }
            }
            val upcomingOnDay = dayMatches.count {
                !it.isLive && it.statusLabel != "BİTTİ" && it.kickoffEpochMillis > todayMillis
            }
            val remindersOnDay = dayMatches.count { m ->
                val rem = remindersByMatchId[m.id]
                rem != null && rem.isEnabled && !rem.isTriggered
            }
            val rel = when (offset) {
                0 -> "Bugün"
                -1 -> "Dün"
                1 -> "Yarın"
                else -> "$dayNum ${trMonthsShort[monthIdx]}"
            }
            tabs.add(
                CalendarDayTab(
                    dateIso = dateIso,
                    dayNumberText = dayNum,
                    monthShortTr = trMonthsShort[monthIdx],
                    weekdayShortTr = weekday,
                    relativeLabel = rel,
                    matchCount = dayMatches.size,
                    liveCount = liveOnDay,
                    isToday = offset == 0,
                    upcomingCount = upcomingOnDay,
                    reminderCount = remindersOnDay
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return tabs
    }

    fun buildMonthGrid(
        referenceTodayMillis: Long,
        selectedDateIso: String,
        monthOffset: Int = 0,
        matches: List<MatchEntity> = emptyList(),
        remindersByMatchId: Map<String, MatchReminderEntity> = emptyMap()
    ): CalendarMonthGrid {
        val todayIso = epochToIstanbulDateIso(referenceTodayMillis)
        val effectiveSelectedIso = selectedDateIso.ifBlank { todayIso }

        val matchesByDate = matches
            .filter { it.kickoffEpochMillis > 0L }
            .groupBy { epochToIstanbulDateIso(it.kickoffEpochMillis) }

        val monthCal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = referenceTodayMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }

        val targetMonth = monthCal.get(Calendar.MONTH)
        val targetYear = monthCal.get(Calendar.YEAR)
        val monthTitle = "${trMonthsFull[targetMonth.coerceIn(0, 11)]} $targetYear"
        val yearMonthKey = String.format(Locale.US, "%04d-%02d", targetYear, targetMonth + 1)

        // Shift backward to Monday of the first week in view
        val firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK)
        val mondayBasedOffset = when (firstDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6 // SUNDAY
        }
        val gridCal = (monthCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -mondayBasedOffset)
        }

        val cells = ArrayList<CalendarMonthCell>(42)
        for (i in 0 until 42) {
            val cellDateIso = epochToIstanbulDateIso(gridCal.timeInMillis)
            val isCurrentMonth = gridCal.get(Calendar.MONTH) == targetMonth &&
                gridCal.get(Calendar.YEAR) == targetYear
            val dayMatches = matchesByDate[cellDateIso].orEmpty()
            val upcomingOnDay = dayMatches.count {
                !it.isLive && it.statusLabel != "BİTTİ" && it.kickoffEpochMillis > referenceTodayMillis
            }
            val liveOnDay = dayMatches.count { it.isLive }
            val remOnDay = dayMatches.count { m ->
                val rem = remindersByMatchId[m.id]
                rem != null && rem.isEnabled && !rem.isTriggered
            }
            cells.add(
                CalendarMonthCell(
                    dateIso = cellDateIso,
                    dayOfMonth = gridCal.get(Calendar.DAY_OF_MONTH),
                    isCurrentMonth = isCurrentMonth,
                    isToday = cellDateIso == todayIso,
                    isSelected = cellDateIso == effectiveSelectedIso,
                    totalMatches = dayMatches.size,
                    upcomingCount = upcomingOnDay,
                    liveCount = liveOnDay,
                    reminderCount = remOnDay
                )
            )
            gridCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Trim 6th week row if completely outside the target month
        val trimmedCells = if (cells.size == 42 && cells.subList(35, 42).none { it.isCurrentMonth }) {
            cells.subList(0, 35)
        } else {
            cells
        }

        return CalendarMonthGrid(
            monthTitleTr = monthTitle,
            yearMonthKey = yearMonthKey,
            cells = trimmedCells
        )
    }

    fun buildDayCalendar(
        selectedDateIso: String,
        referenceTodayMillis: Long,
        matches: List<MatchEntity>,
        teams: List<TeamEntity>,
        historicalMatches: List<HistoricalMatchEntity>,
        allOdds: List<BookmakerOddsEntity>,
        syncingMatchIds: Set<String> = emptySet(),
        filter: CalendarPerspectiveFilter = CalendarPerspectiveFilter.ALL,
        selectedLeague: String = "Tümü",
        groupingMode: CalendarGroupingMode = CalendarGroupingMode.TIME_SLOT,
        searchQuery: String = "",
        remindersByMatchId: Map<String, MatchReminderEntity> = emptyMap(),
        monthOffset: Int = 0
    ): MatchDayCalendarResult {
        val todayIso = epochToIstanbulDateIso(referenceTodayMillis)
        val effectiveDateIso = selectedDateIso.ifBlank { todayIso }
        val dayTabs = buildCalendarWindow(
            todayMillis = referenceTodayMillis,
            daysBefore = 3,
            daysAfter = 3,
            matches = matches,
            remindersByMatchId = remindersByMatchId
        )
        val monthGrid = buildMonthGrid(
            referenceTodayMillis = referenceTodayMillis,
            selectedDateIso = effectiveDateIso,
            monthOffset = monthOffset,
            matches = matches,
            remindersByMatchId = remindersByMatchId
        )

        val teamsById = teams.associateBy { it.id }
        val oddsByMatchId = allOdds.groupBy { it.matchId }

        fun toCardModel(match: MatchEntity): CalendarMatchCardModel {
            val h2h = historicalMatches
                .filter {
                    (it.homeTeamId == match.homeTeamId && it.awayTeamId == match.awayTeamId) ||
                        (it.homeTeamId == match.awayTeamId && it.awayTeamId == match.homeTeamId)
                }
                .sortedByDescending { it.matchDate }

            val h2hSummary = buildH2HPerspective(
                homeTeamId = match.homeTeamId,
                awayTeamId = match.awayTeamId,
                h2hMatches = h2h
            )

            val homeSnap = buildTeamSnapshot(
                teamId = match.homeTeamId,
                fallbackName = match.homeTeamName,
                teamEntity = teamsById[match.homeTeamId],
                historicalMatches = historicalMatches
            )
            val awaySnap = buildTeamSnapshot(
                teamId = match.awayTeamId,
                fallbackName = match.awayTeamName,
                teamEntity = teamsById[match.awayTeamId],
                historicalMatches = historicalMatches
            )

            val msOdds = oddsByMatchId[match.id].orEmpty().filter { it.marketCategory == "MS" }
            val ms1 = msOdds.filter { it.outcomeKey == "1" }.maxOfOrNull { it.odds }
            val msX = msOdds.filter { it.outcomeKey == "X" }.maxOfOrNull { it.odds }
            val ms2 = msOdds.filter { it.outcomeKey == "2" }.maxOfOrNull { it.odds }

            val dateIso = epochToIstanbulDateIso(match.kickoffEpochMillis)
            val hm = epochToIstanbulTimeHm(match.kickoffEpochMillis)
            return CalendarMatchCardModel(
                match = match,
                kickoffTimeText = hm,
                timeSlotLabel = resolveTimeSlotLabel(match.kickoffEpochMillis),
                countryLabel = leagueToCountry(match.league, match.country),
                homeSnapshot = homeSnap,
                awaySnapshot = awaySnap,
                h2hSummary = h2hSummary,
                primaryMs1 = ms1,
                primaryMsX = msX,
                primaryMs2 = ms2,
                isSyncingHistory = match.id in syncingMatchIds,
                dateIso = dateIso,
                dateSectionLabel = formatDateSectionLabelTr(dateIso, referenceTodayMillis)
            )
        }

        // Build full upcoming agenda across all dates (for 'Tüm Yaklaşanlar' view mode)
        val rawUpcoming = matches
            .filter { !it.isLive && it.statusLabel != "BİTTİ" && it.kickoffEpochMillis > referenceTodayMillis }
            .sortedWith(compareBy<MatchEntity> { it.kickoffEpochMillis }.thenBy { it.league }.thenBy { it.homeTeamName })

        val upcomingModelsFull = rawUpcoming.map(::toCardModel)
        val activeRemindersCount = remindersByMatchId.values.count { it.isEnabled && !it.isTriggered }

        val dayMatches = matches.filter { m ->
            val matchDate = epochToIstanbulDateIso(m.kickoffEpochMillis)
            matchDate == effectiveDateIso || (effectiveDateIso == todayIso && m.isLive)
        }.sortedWith(
            compareBy<MatchEntity> { it.kickoffEpochMillis }
                .thenBy { it.league }
                .thenBy { it.homeTeamName }
        )

        val fullModels = dayMatches.map(::toCardModel)

        val queryTrimmed = searchQuery.trim()
        val queryTokens = if (queryTrimmed.isBlank()) {
            emptyList()
        } else {
            MatchSearchFilter.normalizeForSearch(queryTrimmed).split(" ").filter { it.isNotBlank() }
        }

        fun passesSharedFilters(model: CalendarMatchCardModel, applyStatusFilter: Boolean): Boolean {
            val m = model.match
            val leaguePass = selectedLeague == "Tümü" || m.league == selectedLeague
            val filterPass = if (!applyStatusFilter) {
                true
            } else {
                when (filter) {
                    CalendarPerspectiveFilter.ALL -> true
                    CalendarPerspectiveFilter.WITH_HISTORY -> model.h2hSummary.totalMeetings > 0
                    CalendarPerspectiveFilter.LIVE -> m.isLive
                    CalendarPerspectiveFilter.UPCOMING -> !m.isLive && m.statusLabel != "BİTTİ"
                    CalendarPerspectiveFilter.FINISHED -> m.statusLabel == "BİTTİ"
                }
            }
            val searchPass = if (queryTokens.isEmpty()) {
                true
            } else {
                val target = MatchSearchFilter.normalizeForSearch(
                    "${m.homeTeamName} ${m.awayTeamName} ${m.league} ${model.countryLabel} ${m.round}"
                )
                queryTokens.all { token -> target.contains(token) }
            }
            return leaguePass && filterPass && searchPass
        }

        val filteredUpcoming = upcomingModelsFull.filter { passesSharedFilters(it, applyStatusFilter = false) }
        val filteredDay = fullModels.filter { passesSharedFilters(it, applyStatusFilter = true) }

        val orderedDay = when (groupingMode) {
            CalendarGroupingMode.TIME_SLOT -> filteredDay.sortedWith(
                compareBy<CalendarMatchCardModel> { it.match.kickoffEpochMillis }
                    .thenBy { it.match.league }
            )
            CalendarGroupingMode.LEAGUE -> filteredDay.sortedWith(
                compareBy<CalendarMatchCardModel> { it.match.league }
                    .thenBy { it.match.kickoffEpochMillis }
            )
        }

        val summary = computeDaySummary(
            selectedDateIso = effectiveDateIso,
            models = fullModels,
            allUpcomingTotalCount = upcomingModelsFull.size,
            allUpcomingDaysCount = upcomingModelsFull.map { it.dateIso }.filter { it.isNotBlank() }.distinct().size,
            activeRemindersCount = activeRemindersCount
        )

        val mergedLeagues = (fullModels.map { it.match.league } + upcomingModelsFull.map { it.match.league }).distinct()
        val leagues = listOf("Tümü") + mergedLeagues

        return MatchDayCalendarResult(
            dayTabs = dayTabs,
            monthGrid = monthGrid,
            summary = summary,
            availableLeagues = leagues,
            matches = orderedDay,
            allUpcomingMatches = filteredUpcoming
        )
    }

    fun buildH2HPerspective(
        homeTeamId: String,
        awayTeamId: String,
        h2hMatches: List<HistoricalMatchEntity>
    ): H2HPerspectiveSummary {
        if (h2hMatches.isEmpty()) return H2HPerspectiveSummary()

        val sorted = h2hMatches.sortedByDescending { it.matchDate }
        var homeWins = 0
        var draws = 0
        var awayWins = 0
        var totalGoals = 0
        var over25 = 0
        var btts = 0

        sorted.forEach { m ->
            val hg: Int
            val ag: Int
            if (m.homeTeamId == homeTeamId && m.awayTeamId == awayTeamId) {
                hg = m.homeGoals
                ag = m.awayGoals
            } else {
                hg = m.awayGoals
                ag = m.homeGoals
            }
            when {
                hg > ag -> homeWins++
                hg == ag -> draws++
                else -> awayWins++
            }
            totalGoals += (hg + ag)
            if (hg + ag >= 3) over25++
            if (hg > 0 && ag > 0) btts++
        }

        val count = sorted.size
        val avgGoals = ((totalGoals.toDouble() / count) * 100.0).roundToInt() / 100.0
        val over25Pct = ((over25 * 100.0) / count).roundToInt()
        val bttsPct = ((btts * 100.0) / count).roundToInt()

        val latest = sorted.first()
        val latestSummary = "${latest.matchDate} • ${latest.homeTeamName} ${latest.homeGoals}-${latest.awayGoals} ${latest.awayTeamName}"

        val tag = when {
            count == 1 -> "Tek Kayıtlı Rekabet"
            homeWins > awayWins && homeWins >= (count + 1) / 2 -> "Ev Sahibi H2H Üstünlüğü"
            awayWins > homeWins && awayWins >= (count + 1) / 2 -> "Deplasman H2H Üstünlüğü"
            avgGoals >= 3.0 || over25Pct >= 70 -> "Yüksek Skorlu Rekabet"
            bttsPct >= 65 -> "KG Var Eğilimli"
            else -> "Dengeli Rekabet"
        }

        return H2HPerspectiveSummary(
            totalMeetings = count,
            homeWins = homeWins,
            draws = draws,
            awayWins = awayWins,
            avgTotalGoals = avgGoals,
            over25Pct = over25Pct,
            bttsPct = bttsPct,
            lastMeetingSummary = latestSummary,
            perspectiveTag = tag,
            recentH2HMatches = sorted.take(5)
        )
    }

    private fun buildTeamSnapshot(
        teamId: String,
        fallbackName: String,
        teamEntity: TeamEntity?,
        historicalMatches: List<HistoricalMatchEntity>
    ): TeamHistoricalSnapshot {
        val recent = historicalMatches
            .filter { it.homeTeamId == teamId || it.awayTeamId == teamId }
            .sortedByDescending { it.matchDate }
            .take(3)

        val gfAvg = if (teamEntity != null && teamEntity.played > 0) {
            ((teamEntity.goalsFor.toDouble() / teamEntity.played) * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }
        val gaAvg = if (teamEntity != null && teamEntity.played > 0) {
            ((teamEntity.goalsAgainst.toDouble() / teamEntity.played) * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }

        return TeamHistoricalSnapshot(
            teamId = teamId,
            teamName = teamEntity?.name?.ifBlank { fallbackName } ?: fallbackName,
            logoUrl = teamEntity?.logoUrl.orEmpty(),
            leagueRank = teamEntity?.leagueRank ?: 0,
            formString = teamEntity?.formString.orEmpty(),
            seasonGoalsForAvg = gfAvg,
            seasonGoalsAgainstAvg = gaAvg,
            recentMatches = recent
        )
    }

    private fun computeDaySummary(
        selectedDateIso: String,
        models: List<CalendarMatchCardModel>,
        allUpcomingTotalCount: Int,
        allUpcomingDaysCount: Int,
        activeRemindersCount: Int
    ): CalendarDaySummary {
        val withH2H = models.filter { it.h2hSummary.totalMeetings > 0 }
        val avgH2HGoals = if (withH2H.isNotEmpty()) {
            val avg = withH2H.map { it.h2hSummary.avgTotalGoals }.average()
            (avg * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }
        val topRivalry = withH2H.maxByOrNull { it.h2hSummary.totalMeetings * 100 + (it.h2hSummary.avgTotalGoals * 10).toInt() }
        return CalendarDaySummary(
            selectedDateIso = selectedDateIso,
            totalMatches = models.size,
            liveCount = models.count { it.match.isLive },
            upcomingCount = models.count { !it.match.isLive && it.match.statusLabel != "BİTTİ" },
            finishedCount = models.count { it.match.statusLabel == "BİTTİ" },
            distinctLeaguesCount = models.map { it.match.league }.distinct().size,
            matchesWithH2HCount = withH2H.size,
            historicalAvgGoalsAcrossMatches = avgH2HGoals,
            topHistoricalRivalryTitle = topRivalry?.let { "${it.match.homeTeamName} - ${it.match.awayTeamName}" }.orEmpty(),
            topHistoricalRivalryMeta = topRivalry?.let {
                "${it.h2hSummary.totalMeetings} H2H • Ort. ${it.h2hSummary.avgTotalGoals} Gol"
            }.orEmpty(),
            allUpcomingTotalCount = allUpcomingTotalCount,
            allUpcomingDaysCount = allUpcomingDaysCount,
            activeRemindersCount = activeRemindersCount
        )
    }

    private fun resolveTimeSlotLabel(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Saat Belirsiz"
        val cal = Calendar.getInstance(istanbulTz).apply { timeInMillis = epochMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> "Sabah / Erken (< 12:00)"
            hour < 16 -> "Öğle Seansı (12:00 - 15:59)"
            hour < 19 -> "Akşamüstü (16:00 - 18:59)"
            hour < 22 -> "Prime Time (19:00 - 21:59)"
            else -> "Gece Seansı (22:00+)"
        }
    }
}
