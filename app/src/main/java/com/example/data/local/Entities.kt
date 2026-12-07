package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "leagues")
data class LeagueEntity(
    @PrimaryKey val leagueId: Int,
    val name: String,
    val type: String,
    val countryName: String,
    val currentSeason: Int,
    val availableSeasonsCsv: String,
    val logoUrl: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "league_standings",
    indices = [Index(value = ["leagueId", "season", "rank"])]
)
data class StandingEntryEntity(
    @PrimaryKey val id: String,
    val leagueId: Int,
    val leagueName: String,
    val countryName: String,
    val season: Int,
    val groupName: String,
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogoUrl: String = "",
    val points: Int,
    val goalsDiff: Int,
    val form: String = "",
    val statusMove: String = "same",
    val description: String = "",
    val allPlayed: Int,
    val allWin: Int,
    val allDraw: Int,
    val allLose: Int,
    val allGoalsFor: Int,
    val allGoalsAgainst: Int,
    val homePlayed: Int,
    val homeWin: Int,
    val homeDraw: Int,
    val homeLose: Int,
    val homeGoalsFor: Int,
    val homeGoalsAgainst: Int,
    val awayPlayed: Int,
    val awayWin: Int,
    val awayDraw: Int,
    val awayLose: Int,
    val awayGoalsFor: Int,
    val awayGoalsAgainst: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortName: String,
    val league: String,
    val leagueRank: Int,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val homeGoalsForAvg: Double,
    val homeGoalsAgainstAvg: Double,
    val awayGoalsForAvg: Double,
    val awayGoalsAgainstAvg: Double,
    val xgForAvg: Double,
    val xgAgainstAvg: Double,
    val possessionAvg: Double,
    val shotsOnTargetAvg: Double,
    val cornersAvg: Double,
    val cardsAvg: Double,
    val kgVarPct: Int,
    val over25Pct: Int,
    val formString: String, // e.g., "G-G-B-G-M"
    val country: String = "",
    val venueName: String = "",
    val venueCity: String = "",
    val founded: Int? = null,
    val leagueId: Int = 0,
    val season: Int = 0,
    val logoUrl: String = "",
    val first15GoalsForTotal: Int = 0,
    val first15GoalsForPct: Double = 0.0,
    val first15GoalsAgainstTotal: Int = 0,
    val first15GoalsAgainstPct: Double = 0.0,
    val hasFirst15MinuteStats: Boolean = false
)

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val matchCode: String,
    val league: String,
    val homeTeamId: String,
    val awayTeamId: String,
    val homeTeamName: String,
    val awayTeamName: String,
    val kickoffEpochMillis: Long,
    val isLive: Boolean,
    val minute: Int,
    val homeScore: Int,
    val awayScore: Int,
    val mbs: Int,
    val statusLabel: String, // "CANLI", "MAÇ ÖNCESİ", "BİTTİ", etc.
    val isWatchlisted: Boolean = false,
    val leagueId: Int = 0,
    val season: Int = 0,
    val round: String = "",
    val refereeName: String = "",
    val venueName: String = "",
    val venueCity: String = "",
    val statusShort: String = "NS",
    val country: String = ""
)

@Entity(
    tableName = "match_statistics",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"], unique = true)]
)
data class MatchStatisticsEntity(
    @PrimaryKey val matchId: String,
    val homePossessionPct: Int,
    val awayPossessionPct: Int,
    val homeShots: Int,
    val awayShots: Int,
    val homeShotsOnTarget: Int,
    val awayShotsOnTarget: Int,
    val homeXg: Double,
    val awayXg: Double,
    val homeBigChances: Int,
    val awayBigChances: Int,
    val homeCorners: Int,
    val awayCorners: Int,
    val homeFouls: Int,
    val awayFouls: Int,
    val homeYellowCards: Int,
    val awayYellowCards: Int,
    val homeRedCards: Int,
    val awayRedCards: Int,
    val homeDangerousAttacks: Int,
    val awayDangerousAttacks: Int,
    val refereeName: String,
    val refereeAvgCards: Double,
    val stadiumName: String,
    val weatherSummary: String,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "match_lineups",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class MatchLineupEntity(
    @PrimaryKey val id: String, // "${matchId}_${teamId}"
    val matchId: String,
    val teamId: String,
    val teamName: String,
    val isHome: Boolean,
    val formation: String,
    val coachName: String,
    val startXiSerialized: String,    // "num|name|pos\n..."
    val substitutesSerialized: String, // "num|name|pos\n..."
    val updatedAtMillis: Long
)

@Entity(
    tableName = "match_injuries",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class MatchInjuryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val teamId: String,
    val teamName: String,
    val playerName: String,
    val reason: String,
    val type: String, // "Missing Fixture", "Questionable", etc.
    val fixtureDate: String,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "api_predictions",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"], unique = true)]
)
data class ApiPredictionEntity(
    @PrimaryKey val matchId: String,
    val winnerTeamName: String,
    val winnerComment: String,
    val winOrDraw: Boolean,
    val underOverAdvice: String,
    val goalsHomeAdvice: String,
    val goalsAwayAdvice: String,
    val adviceText: String,
    val homeWinPct: String,
    val drawPct: String,
    val awayWinPct: String,
    val formHomePct: String,
    val formAwayPct: String,
    val attackHomePct: String,
    val attackAwayPct: String,
    val defenseHomePct: String,
    val defenseAwayPct: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "api_cache_metadata")
data class ApiCacheMetadataEntity(
    @PrimaryKey val cacheKey: String,
    val fetchedAtMillis: Long,
    val ttlMillis: Long,
    val resultsCount: Int,
    val errorMessage: String? = null
)

data class MatchWithDetails(
    @Embedded val match: MatchEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "matchId"
    )
    val statistics: MatchStatisticsEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "matchId"
    )
    val bookmakerOdds: List<BookmakerOddsEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "matchId"
    )
    val oddsHistory: List<OddsHistoryEntity>
)

@Entity(
    tableName = "bookmaker_odds",
    indices = [Index(value = ["matchId", "bookmaker", "marketCategory"])]
)
data class BookmakerOddsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val bookmaker: String, // e.g., "Bet365", "1xBet", "Bwin" from API-Football
    val marketCategory: String, // "MS", "ALT_UST", "KG", "CIFTE_SANS", "IY_MS", "HANDIKAP", "KORNER", "KART", "ILK_GOL", "TEK_CIFT", "SKOR"
    val marketTitle: String,
    val outcomeKey: String,
    val odds: Double,
    val previousOdds: Double,
    val openingOdds: Double,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "historical_matches",
    indices = [Index(value = ["homeTeamId", "awayTeamId"]), Index(value = ["league"])]
)
data class HistoricalMatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val league: String,
    val matchDate: String,
    val homeTeamId: String,
    val awayTeamId: String,
    val homeTeamName: String,
    val awayTeamName: String,
    val homeGoals: Int,
    val awayGoals: Int,
    val htHomeGoals: Int,
    val htAwayGoals: Int,
    val homeXg: Double,
    val awayXg: Double,
    val totalCorners: Int,
    val totalCards: Int,
    val season: String
)

@Entity(
    tableName = "odds_history",
    indices = [Index(value = ["matchId", "bookmaker", "outcomeKey"])]
)
data class OddsHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val bookmaker: String,
    val outcomeKey: String,
    val odds: Double,
    val recordedAtMillis: Long
)

object PredictionResultStatus {
    const val PENDING = "PENDING"
    const val WON = "WON"
    const val LOST = "LOST"
    const val VOID = "VOID"
}

@Entity(tableName = "saved_analyses")
data class SavedAnalysisEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val matchTitle: String,
    val league: String = "",
    val marketCategory: String = "",
    val marketTitle: String,
    val outcomeKey: String,
    val bookmaker: String,
    val odds: Double,
    val fairOdds: Double,
    val modelProbabilityPct: Double,
    val expectedValuePct: Double,
    val kellyStakePct: Double,
    val recommendation: String,
    val notes: String,
    val savedAtMillis: Long,
    val resultStatus: String = PredictionResultStatus.PENDING,
    val settledScore: String = "",
    val settledAtMillis: Long? = null
)

object AlertRuleType {
    const val BELOW_THRESHOLD = "BELOW_THRESHOLD"
    const val ANY_CHANGE = "ANY_CHANGE"
    const val DROP_OR_CHANGE = "DROP_OR_CHANGE"
}

@Entity(
    tableName = "odds_alerts",
    indices = [Index(value = ["matchId", "isActive"])]
)
data class OddsAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val matchTitle: String,
    val bookmaker: String, // Bookmaker name from API-Football or "Tümü"
    val marketCategory: String,
    val outcomeKey: String,
    val alertType: String, // AlertRuleType.*
    val thresholdOdds: Double,
    val lastObservedOdds: Double,
    val isActive: Boolean = true,
    val triggerCount: Int = 0,
    val createdAtMillis: Long,
    val lastTriggeredAtMillis: Long? = null
)

@Entity(
    tableName = "alert_trigger_logs",
    indices = [Index(value = ["triggeredAtMillis"])]
)
data class AlertTriggerLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alertId: Long,
    val matchId: String,
    val matchTitle: String,
    val bookmaker: String,
    val outcomeKey: String,
    val oldOdds: Double,
    val newOdds: Double,
    val reasonText: String,
    val triggeredAtMillis: Long
)

object ReminderLeadTimePresets {
    val optionsMinutes = listOf(5, 15, 30, 60, 120)
}

@Entity(
    tableName = "match_reminders",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["matchId"], unique = true),
        Index(value = ["isEnabled", "remindAtMillis"])
    ]
)
data class MatchReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val matchTitle: String,
    val league: String,
    val kickoffEpochMillis: Long,
    val minutesBeforeKickoff: Int,
    val remindAtMillis: Long,
    val isEnabled: Boolean = true,
    val isTriggered: Boolean = false,
    val triggeredAtMillis: Long? = null,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlist_match_snapshots")
data class WatchlistMatchSnapshotEntity(
    @PrimaryKey val matchId: String,
    val lastHomeScore: Int,
    val lastAwayScore: Int,
    val lastStatusShort: String,
    val lastMinute: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

object LiveMatchEventType {
    const val SCORE_CHANGE = "SCORE_CHANGE"
    const val GOAL = "GOAL"
    const val RED_CARD = "RED_CARD"
    const val YELLOW_CARD = "YELLOW_CARD"
}

@Entity(
    tableName = "live_match_event_logs",
    indices = [
        Index(value = ["eventKey"], unique = true),
        Index(value = ["createdAtMillis"])
    ]
)
data class LiveMatchEventLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventKey: String,
    val matchId: String,
    val matchTitle: String,
    val eventType: String,
    val title: String,
    val message: String,
    val minute: Int,
    val pushSent: Boolean,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "match_events",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class MatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: String,
    val teamId: String,
    val teamName: String,
    val playerId: String,
    val playerName: String,
    val assistId: String,
    val assistName: String,
    val elapsedMinute: Int,
    val extraMinute: Int,
    val eventType: String,
    val detail: String,
    val comments: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "team_season_statistics",
    indices = [Index(value = ["leagueId", "season", "teamId"], unique = true)]
)
data class TeamSeasonStatsEntity(
    @PrimaryKey val id: String, // "${leagueId}_${season}_${teamId}"
    val leagueId: Int,
    val leagueName: String,
    val season: Int,
    val teamId: String,
    val teamName: String,
    val form: String = "",
    val playedTotal: Int = 0,
    val winsTotal: Int = 0,
    val drawsTotal: Int = 0,
    val losesTotal: Int = 0,
    val goalsForTotal: Int = 0,
    val goalsAgainstTotal: Int = 0,
    val goalsForAvgTotal: Double = 0.0,
    val goalsAgainstAvgTotal: Double = 0.0,
    val cleanSheetHome: Int = 0,
    val cleanSheetAway: Int = 0,
    val cleanSheetTotal: Int = 0,
    val failedToScoreHome: Int = 0,
    val failedToScoreAway: Int = 0,
    val failedToScoreTotal: Int = 0,
    val biggestWinHome: String = "",
    val biggestWinAway: String = "",
    val biggestLoseHome: String = "",
    val biggestLoseAway: String = "",
    val winStreak: Int = 0,
    val drawStreak: Int = 0,
    val loseStreak: Int = 0,
    val penaltyScoredTotal: Int = 0,
    val penaltyMissedTotal: Int = 0,
    val preferredFormation: String = "",
    val yellowCardsTotal: Int = 0,
    val redCardsTotal: Int = 0,
    val first15GoalsForTotal: Int = 0,
    val first15GoalsForPct: Double = 0.0,
    val first15GoalsAgainstTotal: Int = 0,
    val first15GoalsAgainstPct: Double = 0.0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
