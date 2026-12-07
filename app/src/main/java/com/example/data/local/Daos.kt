package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FootballDao {

    @Query("SELECT * FROM teams ORDER BY league ASC, leagueRank ASC")
    fun observeAllTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    fun observeTeamById(teamId: String): Flow<TeamEntity?>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    suspend fun getTeamById(teamId: String): TeamEntity?

    @Query("SELECT * FROM teams")
    suspend fun getAllTeamsSnapshot(): List<TeamEntity>

    @Query("SELECT * FROM matches ORDER BY isLive DESC, kickoffEpochMillis ASC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: String): MatchEntity?

    @Query("SELECT * FROM matches")
    suspend fun getAllMatchesSnapshot(): List<MatchEntity>

    @Query("SELECT * FROM bookmaker_odds WHERE matchId = :matchId ORDER BY marketCategory ASC, id ASC")
    fun observeOddsForMatch(matchId: String): Flow<List<BookmakerOddsEntity>>

    @Query("SELECT * FROM bookmaker_odds")
    fun observeAllOdds(): Flow<List<BookmakerOddsEntity>>

    @Query("SELECT * FROM bookmaker_odds WHERE matchId = :matchId")
    suspend fun getOddsForMatchSnapshot(matchId: String): List<BookmakerOddsEntity>

    @Query("SELECT * FROM bookmaker_odds WHERE id = :oddId LIMIT 1")
    suspend fun getOddById(oddId: Long): BookmakerOddsEntity?

    @Query("SELECT * FROM bookmaker_odds")
    suspend fun getAllOddsSnapshot(): List<BookmakerOddsEntity>

    @Query("DELETE FROM bookmaker_odds WHERE matchId = :matchId")
    suspend fun clearOddsForMatch(matchId: String)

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
        LIMIT 10
        """
    )
    fun observeTeamRecentMatches(teamId: String): Flow<List<HistoricalMatchEntity>>

    @Query(
        """
        SELECT * FROM historical_matches 
        WHERE homeTeamId = :teamId OR awayTeamId = :teamId 
        ORDER BY matchDate DESC 
        LIMIT :limit
        """
    )
    suspend fun getTeamRecentMatchesSnapshot(teamId: String, limit: Int = 5): List<HistoricalMatchEntity>

    @Query("SELECT * FROM historical_matches ORDER BY matchDate DESC")
    fun observeAllHistoricalMatches(): Flow<List<HistoricalMatchEntity>>

    @Query("SELECT * FROM historical_matches")
    suspend fun getAllHistoricalMatchesSnapshot(): List<HistoricalMatchEntity>

    @Query("SELECT * FROM odds_history WHERE matchId = :matchId ORDER BY recordedAtMillis ASC")
    fun observeOddsHistoryForMatch(matchId: String): Flow<List<OddsHistoryEntity>>

    @Query("SELECT * FROM odds_history ORDER BY recordedAtMillis ASC")
    fun observeAllOddsHistory(): Flow<List<OddsHistoryEntity>>

    @Query("SELECT * FROM saved_analyses ORDER BY savedAtMillis DESC")
    fun observeSavedAnalyses(): Flow<List<SavedAnalysisEntity>>

    @Query("SELECT * FROM saved_analyses WHERE id = :id LIMIT 1")
    suspend fun getSavedAnalysisById(id: Long): SavedAnalysisEntity?

    @Query("SELECT * FROM saved_analyses WHERE resultStatus = 'PENDING'")
    suspend fun getPendingSavedAnalysesSnapshot(): List<SavedAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeams(teams: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<MatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOdds(odds: List<BookmakerOddsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoricalMatches(matches: List<HistoricalMatchEntity>)

    @Query(
        """
        DELETE FROM historical_matches 
        WHERE (homeTeamId = :homeId AND awayTeamId = :awayId)
           OR (homeTeamId = :awayId AND awayTeamId = :homeId)
        """
    )
    suspend fun deleteH2HMatches(homeId: String, awayId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOddsHistory(history: List<OddsHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedAnalysis(analysis: SavedAnalysisEntity)

    @Query(
        """
        UPDATE saved_analyses
        SET resultStatus = :resultStatus, settledScore = :settledScore, settledAtMillis = :settledAtMillis
        WHERE id = :id
        """
    )
    suspend fun updateSavedAnalysisResult(
        id: Long,
        resultStatus: String,
        settledScore: String,
        settledAtMillis: Long?
    )

    @Query("DELETE FROM saved_analyses WHERE id = :id")
    suspend fun deleteSavedAnalysisById(id: Long)

    @Query("DELETE FROM saved_analyses")
    suspend fun clearSavedAnalyses()

    @Query("UPDATE matches SET isWatchlisted = :watchlisted WHERE id = :matchId")
    suspend fun setMatchWatchlisted(matchId: String, watchlisted: Boolean)

    @Query(
        """
        UPDATE bookmaker_odds 
        SET previousOdds = odds, odds = :newOdds, updatedAtMillis = :updatedAt 
        WHERE id = :oddId
        """
    )
    suspend fun updateOddValue(oddId: Long, newOdds: Double, updatedAt: Long)

    @Query(
        """
        UPDATE bookmaker_odds 
        SET previousOdds = odds, odds = :newOdds, updatedAtMillis = :updatedAt 
        WHERE matchId = :matchId AND bookmaker = :bookmaker AND marketCategory = :category AND outcomeKey = :outcomeKey
        """
    )
    suspend fun updateBookmakerOutcomeOdd(
        matchId: String,
        bookmaker: String,
        category: String,
        outcomeKey: String,
        newOdds: Double,
        updatedAt: Long
    )

    @Query("UPDATE matches SET minute = :minute, homeScore = :homeScore, awayScore = :awayScore WHERE id = :matchId")
    suspend fun updateLiveMatchScore(matchId: String, minute: Int, homeScore: Int, awayScore: Int)

    @Query("SELECT * FROM odds_alerts ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAllAlerts(): Flow<List<OddsAlertEntity>>

    @Query("SELECT * FROM odds_alerts WHERE isActive = 1")
    suspend fun getActiveAlertsSnapshot(): List<OddsAlertEntity>

    @Query("SELECT * FROM odds_alerts")
    suspend fun getAllAlertsSnapshot(): List<OddsAlertEntity>

    @Query("SELECT * FROM alert_trigger_logs ORDER BY triggeredAtMillis DESC LIMIT 50")
    fun observeAlertLogs(): Flow<List<AlertTriggerLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: OddsAlertEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlerts(alerts: List<OddsAlertEntity>)

    @Query("UPDATE odds_alerts SET isActive = :isActive WHERE id = :alertId")
    suspend fun setAlertActive(alertId: Long, isActive: Boolean)

    @Query(
        """
        UPDATE odds_alerts 
        SET lastObservedOdds = :observedOdds, triggerCount = triggerCount + 1, lastTriggeredAtMillis = :triggeredAt 
        WHERE id = :alertId
        """
    )
    suspend fun recordAlertTriggered(alertId: Long, observedOdds: Double, triggeredAt: Long)

    @Query("UPDATE odds_alerts SET lastObservedOdds = :observedOdds WHERE id = :alertId")
    suspend fun updateAlertLastObservedOdds(alertId: Long, observedOdds: Double)

    @Query("DELETE FROM odds_alerts WHERE id = :alertId")
    suspend fun deleteAlertById(alertId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlertLog(log: AlertTriggerLogEntity)

    @Query("DELETE FROM alert_trigger_logs")
    suspend fun clearAlertLogs()

    @Transaction
    suspend fun replaceOddsForMatch(matchId: String, odds: List<BookmakerOddsEntity>) {
        clearOddsForMatch(matchId)
        if (odds.isNotEmpty()) insertOdds(odds)
    }
}
