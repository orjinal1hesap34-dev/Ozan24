package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Dedicated DAO for Match metadata & relational match bundles.
 */
@Dao
interface MatchInfoDao {

    @Query("SELECT * FROM matches ORDER BY isLive DESC, kickoffEpochMillis ASC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE isLive = 1 ORDER BY minute DESC")
    fun observeLiveMatches(): Flow<List<MatchEntity>>

    @Query(
        """
        SELECT * FROM matches
        WHERE isLive = 0
          AND statusLabel != 'BİTTİ'
          AND statusShort NOT IN ('FT', 'AET', 'PEN', 'PST', 'CANC', 'ABD', 'AWD', 'WO')
          AND kickoffEpochMillis > :nowEpochMillis
        ORDER BY kickoffEpochMillis ASC, league ASC, homeTeamName ASC
        """
    )
    fun observeUpcomingMatches(nowEpochMillis: Long): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE league = :league ORDER BY isLive DESC, kickoffEpochMillis ASC")
    fun observeMatchesByLeague(league: String): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE isWatchlisted = 1 ORDER BY isLive DESC, kickoffEpochMillis ASC")
    fun observeWatchlistedMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: String): Flow<MatchEntity?>

    @Transaction
    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchWithDetails(matchId: String): Flow<MatchWithDetails?>

    @Transaction
    @Query("SELECT * FROM matches ORDER BY isLive DESC, kickoffEpochMillis ASC")
    fun observeAllMatchesWithDetails(): Flow<List<MatchWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatches(matches: List<MatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Query("UPDATE matches SET minute = :minute, homeScore = :homeScore, awayScore = :awayScore WHERE id = :matchId")
    suspend fun updateScore(matchId: String, minute: Int, homeScore: Int, awayScore: Int)

    @Query("UPDATE matches SET isWatchlisted = :watchlisted WHERE id = :matchId")
    suspend fun updateWatchlist(matchId: String, watchlisted: Boolean)

    @Query("DELETE FROM matches WHERE id = :matchId")
    suspend fun deleteMatchById(matchId: String)
}

/**
 * Dedicated DAO for Team season metrics and per-match detailed statistics.
 */
@Dao
interface StatisticsDao {

    @Query("SELECT * FROM teams ORDER BY league ASC, leagueRank ASC")
    fun observeAllTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE league = :league ORDER BY leagueRank ASC")
    fun observeTeamsByLeague(league: String): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    fun observeTeamById(teamId: String): Flow<TeamEntity?>

    @Query("SELECT * FROM match_statistics WHERE matchId = :matchId LIMIT 1")
    fun observeMatchStatistics(matchId: String): Flow<MatchStatisticsEntity?>

    @Query("SELECT * FROM match_statistics")
    fun observeAllMatchStatistics(): Flow<List<MatchStatisticsEntity>>

    @Query("SELECT * FROM match_statistics")
    suspend fun getAllMatchStatisticsSnapshot(): List<MatchStatisticsEntity>

    @Query("SELECT * FROM match_statistics WHERE matchId = :matchId LIMIT 1")
    suspend fun getMatchStatisticsSnapshot(matchId: String): MatchStatisticsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeams(teams: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchStatistics(stats: MatchStatisticsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllMatchStatistics(statsList: List<MatchStatisticsEntity>)

    @Query("DELETE FROM match_statistics WHERE matchId = :matchId")
    suspend fun deleteMatchStatistics(matchId: String)
}

/**
 * Dedicated DAO for Historical H2H fixtures, season archives, and odds movement history.
 */
@Dao
interface HistoricalDataDao {

    @Query("SELECT * FROM historical_matches ORDER BY matchDate DESC")
    fun observeAllHistoricalMatches(): Flow<List<HistoricalMatchEntity>>

    @Query("SELECT * FROM historical_matches WHERE league = :league ORDER BY matchDate DESC")
    fun observeHistoricalByLeague(league: String): Flow<List<HistoricalMatchEntity>>

    @Query("SELECT * FROM historical_matches WHERE season = :season ORDER BY matchDate DESC")
    fun observeHistoricalBySeason(season: String): Flow<List<HistoricalMatchEntity>>

    @Query(
        """
        SELECT * FROM historical_matches
        WHERE (homeTeamId = :teamA AND awayTeamId = :teamB)
           OR (homeTeamId = :teamB AND awayTeamId = :teamA)
        ORDER BY matchDate DESC
        """
    )
    fun observeH2HMatches(teamA: String, teamB: String): Flow<List<HistoricalMatchEntity>>

    @Query(
        """
        SELECT * FROM historical_matches
        WHERE (homeTeamId = :teamA AND awayTeamId = :teamB)
           OR (homeTeamId = :teamB AND awayTeamId = :teamA)
        ORDER BY matchDate DESC
        """
    )
    suspend fun getH2HMatchesSnapshot(teamA: String, teamB: String): List<HistoricalMatchEntity>

    @Query(
        """
        SELECT * FROM historical_matches
        WHERE homeTeamId = :teamId OR awayTeamId = :teamId
        ORDER BY matchDate DESC
        LIMIT :limit
        """
    )
    fun observeTeamRecentMatches(teamId: String, limit: Int = 10): Flow<List<HistoricalMatchEntity>>

    @Query(
        """
        SELECT * FROM historical_matches
        WHERE homeTeamId = :teamId OR awayTeamId = :teamId
        ORDER BY matchDate DESC
        LIMIT :limit
        """
    )
    suspend fun getTeamRecentMatchesSnapshot(teamId: String, limit: Int = 5): List<HistoricalMatchEntity>

    @Query("SELECT * FROM odds_history WHERE matchId = :matchId ORDER BY recordedAtMillis ASC")
    fun observeOddsHistoryForMatch(matchId: String): Flow<List<OddsHistoryEntity>>

    @Query("SELECT * FROM odds_history WHERE matchId = :matchId ORDER BY recordedAtMillis ASC")
    suspend fun getOddsHistoryForMatchSnapshot(matchId: String): List<OddsHistoryEntity>

    @Query("SELECT * FROM odds_history ORDER BY recordedAtMillis ASC")
    fun observeAllOddsHistory(): Flow<List<OddsHistoryEntity>>

    @Query(
        """
        SELECT * FROM odds_history
        WHERE matchId = :matchId AND bookmaker = :bookmaker AND outcomeKey = :outcomeKey
        ORDER BY recordedAtMillis ASC
        """
    )
    fun observeOddsHistoryForOutcome(
        matchId: String,
        bookmaker: String,
        outcomeKey: String
    ): Flow<List<OddsHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoricalMatches(records: List<HistoricalMatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOddsHistory(history: List<OddsHistoryEntity>)

    @Query("DELETE FROM odds_history WHERE matchId = :matchId")
    suspend fun clearOddsHistoryForMatch(matchId: String)
}

/**
 * Dedicated DAO for user-configured pre-match kickoff push reminders.
 */
@Dao
interface MatchReminderDao {

    @Query("SELECT * FROM match_reminders ORDER BY isEnabled DESC, isTriggered ASC, remindAtMillis ASC")
    fun observeAllReminders(): Flow<List<MatchReminderEntity>>

    @Query("SELECT * FROM match_reminders WHERE matchId = :matchId LIMIT 1")
    fun observeReminderForMatch(matchId: String): Flow<MatchReminderEntity?>

    @Query("SELECT * FROM match_reminders WHERE matchId = :matchId LIMIT 1")
    suspend fun getReminderByMatchId(matchId: String): MatchReminderEntity?

    @Query("SELECT * FROM match_reminders")
    suspend fun getAllRemindersSnapshot(): List<MatchReminderEntity>

    @Query("SELECT * FROM match_reminders WHERE isEnabled = 1 AND isTriggered = 0 ORDER BY remindAtMillis ASC")
    suspend fun getPendingRemindersSnapshot(): List<MatchReminderEntity>

    @Query("SELECT * FROM match_reminders WHERE isEnabled = 1 AND isTriggered = 0 AND remindAtMillis <= :nowMillis")
    suspend fun getDueRemindersSnapshot(nowMillis: Long): List<MatchReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: MatchReminderEntity): Long

    @Query("UPDATE match_reminders SET isEnabled = :enabled WHERE matchId = :matchId")
    suspend fun setReminderEnabled(matchId: String, enabled: Boolean)

    @Query("UPDATE match_reminders SET isTriggered = 1, triggeredAtMillis = :triggeredAt WHERE matchId = :matchId")
    suspend fun markReminderTriggered(matchId: String, triggeredAt: Long)

    @Query("DELETE FROM match_reminders WHERE matchId = :matchId")
    suspend fun deleteReminderByMatchId(matchId: String)

    @Query("DELETE FROM match_reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Long)
}

/**
 * Dedicated DAO for API-Football leagues, lineups, injuries, predictions, and TTL cache entries.
 */
@Dao
interface ApiFootballExtrasDao {

    @Query("SELECT * FROM leagues ORDER BY countryName ASC, name ASC")
    fun observeAllLeagues(): Flow<List<LeagueEntity>>

    @Query("SELECT * FROM leagues")
    suspend fun getAllLeaguesSnapshot(): List<LeagueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeagues(leagues: List<LeagueEntity>)

    @Query("SELECT * FROM league_standings WHERE leagueId = :leagueId AND season = :season ORDER BY groupName ASC, rank ASC")
    fun observeStandings(leagueId: Int, season: Int): Flow<List<StandingEntryEntity>>

    @Query("SELECT * FROM league_standings ORDER BY leagueId ASC, season DESC, groupName ASC, rank ASC")
    fun observeAllStandings(): Flow<List<StandingEntryEntity>>

    @Query("SELECT * FROM league_standings WHERE leagueId = :leagueId AND season = :season ORDER BY groupName ASC, rank ASC")
    suspend fun getStandingsSnapshot(leagueId: Int, season: Int): List<StandingEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStandings(entries: List<StandingEntryEntity>)

    @Query("DELETE FROM league_standings WHERE leagueId = :leagueId AND season = :season")
    suspend fun deleteStandingsForLeagueSeason(leagueId: Int, season: Int)

    @Transaction
    suspend fun replaceStandingsForLeagueSeason(
        leagueId: Int,
        season: Int,
        entries: List<StandingEntryEntity>
    ) {
        deleteStandingsForLeagueSeason(leagueId, season)
        if (entries.isNotEmpty()) upsertStandings(entries)
    }

    @Query("SELECT * FROM match_lineups WHERE matchId = :matchId ORDER BY isHome DESC")
    fun observeLineupsForMatch(matchId: String): Flow<List<MatchLineupEntity>>

    @Query("SELECT * FROM match_lineups WHERE matchId = :matchId ORDER BY isHome DESC")
    suspend fun getLineupsForMatchSnapshot(matchId: String): List<MatchLineupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLineups(lineups: List<MatchLineupEntity>)

    @Query("DELETE FROM match_lineups WHERE matchId = :matchId")
    suspend fun clearLineupsForMatch(matchId: String)

    @Transaction
    suspend fun replaceLineupsForMatch(matchId: String, lineups: List<MatchLineupEntity>) {
        clearLineupsForMatch(matchId)
        if (lineups.isNotEmpty()) upsertLineups(lineups)
    }

    @Query("SELECT * FROM match_injuries WHERE matchId = :matchId ORDER BY teamName ASC, playerName ASC")
    fun observeInjuriesForMatch(matchId: String): Flow<List<MatchInjuryEntity>>

    @Query("SELECT * FROM match_injuries WHERE matchId = :matchId ORDER BY teamName ASC, playerName ASC")
    suspend fun getInjuriesForMatchSnapshot(matchId: String): List<MatchInjuryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInjuries(injuries: List<MatchInjuryEntity>)

    @Query("DELETE FROM match_injuries WHERE matchId = :matchId")
    suspend fun clearInjuriesForMatch(matchId: String)

    @Transaction
    suspend fun replaceInjuriesForMatch(matchId: String, injuries: List<MatchInjuryEntity>) {
        clearInjuriesForMatch(matchId)
        if (injuries.isNotEmpty()) insertInjuries(injuries)
    }

    @Query("SELECT * FROM api_predictions WHERE matchId = :matchId LIMIT 1")
    fun observePredictionForMatch(matchId: String): Flow<ApiPredictionEntity?>

    @Query("SELECT * FROM api_predictions WHERE matchId = :matchId LIMIT 1")
    suspend fun getPredictionForMatchSnapshot(matchId: String): ApiPredictionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrediction(prediction: ApiPredictionEntity)

    @Query("SELECT * FROM api_cache_metadata WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getCacheMetadata(cacheKey: String): ApiCacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCacheMetadata(entry: ApiCacheMetadataEntity)

    @Query("DELETE FROM api_cache_metadata")
    suspend fun clearAllCacheMetadata()

    @Query("SELECT * FROM match_events WHERE matchId = :matchId ORDER BY elapsedMinute ASC, extraMinute ASC, id ASC")
    fun observeEventsForMatch(matchId: String): Flow<List<MatchEventEntity>>

    @Query("SELECT * FROM match_events WHERE matchId = :matchId ORDER BY elapsedMinute ASC, extraMinute ASC, id ASC")
    suspend fun getEventsForMatchSnapshot(matchId: String): List<MatchEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<MatchEventEntity>)

    @Query("DELETE FROM match_events WHERE matchId = :matchId")
    suspend fun clearEventsForMatch(matchId: String)

    @Transaction
    suspend fun replaceEventsForMatch(matchId: String, events: List<MatchEventEntity>) {
        clearEventsForMatch(matchId)
        if (events.isNotEmpty()) insertEvents(events)
    }

    @Query("SELECT * FROM team_season_statistics WHERE teamId = :teamId AND leagueId = :leagueId AND season = :season LIMIT 1")
    fun observeTeamSeasonStats(leagueId: Int, season: Int, teamId: String): Flow<TeamSeasonStatsEntity?>

    @Query("SELECT * FROM team_season_statistics WHERE teamId = :teamId AND leagueId = :leagueId AND season = :season LIMIT 1")
    suspend fun getTeamSeasonStatsSnapshot(leagueId: Int, season: Int, teamId: String): TeamSeasonStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamSeasonStats(stats: TeamSeasonStatsEntity)
}

@Dao
interface LiveMatchNotificationDao {

    @Query("SELECT * FROM watchlist_match_snapshots")
    suspend fun getAllSnapshots(): List<WatchlistMatchSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshots(snapshots: List<WatchlistMatchSnapshotEntity>)

    @Query("DELETE FROM watchlist_match_snapshots WHERE matchId = :matchId")
    suspend fun deleteSnapshot(matchId: String)

    @Query("SELECT eventKey FROM live_match_event_logs")
    suspend fun getAllEventKeysSnapshot(): List<String>

    @Query("SELECT * FROM live_match_event_logs WHERE pushSent = 1 ORDER BY createdAtMillis DESC LIMIT 60")
    fun observeTriggeredEventLogs(): Flow<List<LiveMatchEventLogEntity>>

    @Query("SELECT * FROM live_match_event_logs ORDER BY createdAtMillis DESC LIMIT 60")
    fun observeAllEventLogs(): Flow<List<LiveMatchEventLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEventLogs(logs: List<LiveMatchEventLogEntity>)

    @Query("DELETE FROM live_match_event_logs WHERE pushSent = 1")
    suspend fun clearTriggeredEventLogs()

    @Query("DELETE FROM live_match_event_logs")
    suspend fun clearAllEventLogs()
}
