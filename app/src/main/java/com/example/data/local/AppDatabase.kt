package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LeagueEntity::class,
        StandingEntryEntity::class,
        TeamEntity::class,
        MatchEntity::class,
        MatchStatisticsEntity::class,
        MatchLineupEntity::class,
        MatchInjuryEntity::class,
        ApiPredictionEntity::class,
        ApiCacheMetadataEntity::class,
        BookmakerOddsEntity::class,
        HistoricalMatchEntity::class,
        OddsHistoryEntity::class,
        SavedAnalysisEntity::class,
        OddsAlertEntity::class,
        AlertTriggerLogEntity::class,
        MatchReminderEntity::class,
        WatchlistMatchSnapshotEntity::class,
        LiveMatchEventLogEntity::class,
        MatchEventEntity::class,
        TeamSeasonStatsEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun footballDao(): FootballDao
    abstract fun matchInfoDao(): MatchInfoDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun historicalDataDao(): HistoricalDataDao
    abstract fun matchReminderDao(): MatchReminderDao
    abstract fun apiFootballExtrasDao(): ApiFootballExtrasDao
    abstract fun liveMatchNotificationDao(): LiveMatchNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `league_standings` (
                        `id` TEXT NOT NULL,
                        `leagueId` INTEGER NOT NULL,
                        `leagueName` TEXT NOT NULL,
                        `countryName` TEXT NOT NULL,
                        `season` INTEGER NOT NULL,
                        `groupName` TEXT NOT NULL,
                        `rank` INTEGER NOT NULL,
                        `teamId` TEXT NOT NULL,
                        `teamName` TEXT NOT NULL,
                        `teamLogoUrl` TEXT NOT NULL,
                        `points` INTEGER NOT NULL,
                        `goalsDiff` INTEGER NOT NULL,
                        `form` TEXT NOT NULL,
                        `statusMove` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `allPlayed` INTEGER NOT NULL,
                        `allWin` INTEGER NOT NULL,
                        `allDraw` INTEGER NOT NULL,
                        `allLose` INTEGER NOT NULL,
                        `allGoalsFor` INTEGER NOT NULL,
                        `allGoalsAgainst` INTEGER NOT NULL,
                        `homePlayed` INTEGER NOT NULL,
                        `homeWin` INTEGER NOT NULL,
                        `homeDraw` INTEGER NOT NULL,
                        `homeLose` INTEGER NOT NULL,
                        `homeGoalsFor` INTEGER NOT NULL,
                        `homeGoalsAgainst` INTEGER NOT NULL,
                        `awayPlayed` INTEGER NOT NULL,
                        `awayWin` INTEGER NOT NULL,
                        `awayDraw` INTEGER NOT NULL,
                        `awayLose` INTEGER NOT NULL,
                        `awayGoalsFor` INTEGER NOT NULL,
                        `awayGoalsAgainst` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_league_standings_leagueId_season_rank` ON `league_standings` (`leagueId`, `season`, `rank`)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `first15GoalsForTotal` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `first15GoalsForPct` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `first15GoalsAgainstTotal` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `first15GoalsAgainstPct` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `hasFirst15MinuteStats` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watchlist_match_snapshots` (
                        `matchId` TEXT NOT NULL,
                        `lastHomeScore` INTEGER NOT NULL,
                        `lastAwayScore` INTEGER NOT NULL,
                        `lastStatusShort` TEXT NOT NULL,
                        `lastMinute` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`matchId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_match_event_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventKey` TEXT NOT NULL,
                        `matchId` TEXT NOT NULL,
                        `matchTitle` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `pushSent` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_live_match_event_logs_eventKey` ON `live_match_event_logs` (`eventKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_live_match_event_logs_createdAtMillis` ON `live_match_event_logs` (`createdAtMillis`)"
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `match_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `matchId` TEXT NOT NULL,
                        `teamId` TEXT NOT NULL,
                        `teamName` TEXT NOT NULL,
                        `playerId` TEXT NOT NULL,
                        `playerName` TEXT NOT NULL,
                        `assistId` TEXT NOT NULL,
                        `assistName` TEXT NOT NULL,
                        `elapsedMinute` INTEGER NOT NULL,
                        `extraMinute` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `comments` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`matchId`) REFERENCES `matches`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_match_events_matchId` ON `match_events` (`matchId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `team_season_statistics` (
                        `id` TEXT NOT NULL,
                        `leagueId` INTEGER NOT NULL,
                        `leagueName` TEXT NOT NULL,
                        `season` INTEGER NOT NULL,
                        `teamId` TEXT NOT NULL,
                        `teamName` TEXT NOT NULL,
                        `form` TEXT NOT NULL,
                        `playedTotal` INTEGER NOT NULL,
                        `winsTotal` INTEGER NOT NULL,
                        `drawsTotal` INTEGER NOT NULL,
                        `losesTotal` INTEGER NOT NULL,
                        `goalsForTotal` INTEGER NOT NULL,
                        `goalsAgainstTotal` INTEGER NOT NULL,
                        `goalsForAvgTotal` REAL NOT NULL,
                        `goalsAgainstAvgTotal` REAL NOT NULL,
                        `cleanSheetHome` INTEGER NOT NULL,
                        `cleanSheetAway` INTEGER NOT NULL,
                        `cleanSheetTotal` INTEGER NOT NULL,
                        `failedToScoreHome` INTEGER NOT NULL,
                        `failedToScoreAway` INTEGER NOT NULL,
                        `failedToScoreTotal` INTEGER NOT NULL,
                        `biggestWinHome` TEXT NOT NULL,
                        `biggestWinAway` TEXT NOT NULL,
                        `biggestLoseHome` TEXT NOT NULL,
                        `biggestLoseAway` TEXT NOT NULL,
                        `winStreak` INTEGER NOT NULL,
                        `drawStreak` INTEGER NOT NULL,
                        `loseStreak` INTEGER NOT NULL,
                        `penaltyScoredTotal` INTEGER NOT NULL,
                        `penaltyMissedTotal` INTEGER NOT NULL,
                        `preferredFormation` TEXT NOT NULL,
                        `yellowCardsTotal` INTEGER NOT NULL,
                        `redCardsTotal` INTEGER NOT NULL,
                        `first15GoalsForTotal` INTEGER NOT NULL,
                        `first15GoalsForPct` REAL NOT NULL,
                        `first15GoalsAgainstTotal` INTEGER NOT NULL,
                        `first15GoalsAgainstPct` REAL NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_team_season_statistics_leagueId_season_teamId` ON `team_season_statistics` (`leagueId`, `season`, `teamId`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "oran_radar_stats.db"
            )
                .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
