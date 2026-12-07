package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "oran_radar_prefs")

data class UserSettings(
    val autoRefreshEnabled: Boolean = true,
    val refreshIntervalSec: Int = 60,
    val darkThemeEnabled: Boolean = true,
    val preferredSeason: Int = 0, // 0 = Otomatik / Güncel
    val favoriteLeagues: List<String> = emptyList(),
    val apiQuotaRemaining: Int? = null,
    val apiQuotaLimit: Int? = null,
    val apiQuotaUpdatedAtMillis: Long = 0L,
    val apiLastError: String = "",
    val liveWatchlistNotificationsEnabled: Boolean = true,
    val notifyWatchlistScoreChanges: Boolean = true,
    val notifyWatchlistGoals: Boolean = true,
    val notifyWatchlistRedCards: Boolean = true,
    val notifyWatchlistYellowCards: Boolean = false,
    val liveMonitorServiceEnabled: Boolean = false,
    val backgroundSyncEnabled: Boolean = true,
    val backgroundSyncIntervalMinutes: Long = 15L,
    val lastBackgroundSyncMillis: Long = 0L,
    val lastBackgroundSyncStatus: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh_enabled")
        val REFRESH_INTERVAL = intPreferencesKey("refresh_interval_sec")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val PREFERRED_SEASON = intPreferencesKey("preferred_api_season")
        val FAVORITE_LEAGUES = stringPreferencesKey("favorite_leagues_ordered")
        val API_QUOTA_REMAINING = intPreferencesKey("api_football_quota_remaining")
        val API_QUOTA_LIMIT = intPreferencesKey("api_football_quota_limit")
        val API_QUOTA_UPDATED_AT = longPreferencesKey("api_football_quota_updated_at")
        val API_LAST_ERROR = stringPreferencesKey("api_football_last_error")
        val LIVE_WATCHLIST_NOTIFY_ENABLED = booleanPreferencesKey("live_watchlist_notify_enabled")
        val LIVE_WATCHLIST_SCORE_CHANGES = booleanPreferencesKey("live_watchlist_notify_score_changes")
        val LIVE_WATCHLIST_GOALS = booleanPreferencesKey("live_watchlist_notify_goals")
        val LIVE_WATCHLIST_RED_CARDS = booleanPreferencesKey("live_watchlist_notify_red_cards")
        val LIVE_WATCHLIST_YELLOW_CARDS = booleanPreferencesKey("live_watchlist_notify_yellow_cards")
        val LIVE_MONITOR_SERVICE_ENABLED = booleanPreferencesKey("live_monitor_service_enabled")
        val BACKGROUND_SYNC_ENABLED = booleanPreferencesKey("background_sync_enabled")
        val BACKGROUND_SYNC_INTERVAL_MIN = longPreferencesKey("background_sync_interval_minutes")
        val LAST_BACKGROUND_SYNC_MILLIS = longPreferencesKey("last_background_sync_millis")
        val LAST_BACKGROUND_SYNC_STATUS = stringPreferencesKey("last_background_sync_status")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val rem = prefs[Keys.API_QUOTA_REMAINING]
        val lim = prefs[Keys.API_QUOTA_LIMIT]
        UserSettings(
            autoRefreshEnabled = prefs[Keys.AUTO_REFRESH] ?: true,
            refreshIntervalSec = (prefs[Keys.REFRESH_INTERVAL] ?: 60).coerceIn(30, 300),
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            preferredSeason = prefs[Keys.PREFERRED_SEASON] ?: 0,
            favoriteLeagues = FavoriteLeaguesCodec.decode(prefs[Keys.FAVORITE_LEAGUES]),
            apiQuotaRemaining = if (rem != null && rem >= 0) rem else null,
            apiQuotaLimit = if (lim != null && lim > 0) lim else null,
            apiQuotaUpdatedAtMillis = prefs[Keys.API_QUOTA_UPDATED_AT] ?: 0L,
            apiLastError = prefs[Keys.API_LAST_ERROR] ?: "",
            liveWatchlistNotificationsEnabled = prefs[Keys.LIVE_WATCHLIST_NOTIFY_ENABLED] ?: true,
            notifyWatchlistScoreChanges = prefs[Keys.LIVE_WATCHLIST_SCORE_CHANGES] ?: true,
            notifyWatchlistGoals = prefs[Keys.LIVE_WATCHLIST_GOALS] ?: true,
            notifyWatchlistRedCards = prefs[Keys.LIVE_WATCHLIST_RED_CARDS] ?: true,
            notifyWatchlistYellowCards = prefs[Keys.LIVE_WATCHLIST_YELLOW_CARDS] ?: false,
            liveMonitorServiceEnabled = prefs[Keys.LIVE_MONITOR_SERVICE_ENABLED] ?: false,
            backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true,
            backgroundSyncIntervalMinutes = (prefs[Keys.BACKGROUND_SYNC_INTERVAL_MIN] ?: 15L).coerceIn(15L, 24 * 60L),
            lastBackgroundSyncMillis = prefs[Keys.LAST_BACKGROUND_SYNC_MILLIS] ?: 0L,
            lastBackgroundSyncStatus = prefs[Keys.LAST_BACKGROUND_SYNC_STATUS] ?: ""
        )
    }

    suspend fun setAutoRefresh(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun setRefreshInterval(seconds: Int) {
        context.dataStore.edit { it[Keys.REFRESH_INTERVAL] = seconds.coerceIn(30, 300) }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setPreferredSeason(season: Int) {
        context.dataStore.edit { it[Keys.PREFERRED_SEASON] = season.coerceAtLeast(0) }
    }

    suspend fun setLiveWatchlistNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_WATCHLIST_NOTIFY_ENABLED] = enabled }
    }

    suspend fun setNotifyWatchlistScoreChanges(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_WATCHLIST_SCORE_CHANGES] = enabled }
    }

    suspend fun setNotifyWatchlistGoals(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_WATCHLIST_GOALS] = enabled }
    }

    suspend fun setNotifyWatchlistRedCards(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_WATCHLIST_RED_CARDS] = enabled }
    }

    suspend fun setNotifyWatchlistYellowCards(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_WATCHLIST_YELLOW_CARDS] = enabled }
    }

    suspend fun setLiveMonitorServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_MONITOR_SERVICE_ENABLED] = enabled }
    }

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_SYNC_ENABLED] = enabled }
    }

    suspend fun setBackgroundSyncIntervalMinutes(minutes: Long) {
        context.dataStore.edit { it[Keys.BACKGROUND_SYNC_INTERVAL_MIN] = minutes.coerceIn(15L, 24 * 60L) }
    }

    suspend fun updateBackgroundSyncStatus(
        statusMessage: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKGROUND_SYNC_MILLIS] = timestampMillis
            prefs[Keys.LAST_BACKGROUND_SYNC_STATUS] = statusMessage
        }
    }

    suspend fun updateApiQuota(
        remaining: Int?,
        limit: Int?,
        lastError: String? = null,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit { prefs ->
            if (remaining != null) prefs[Keys.API_QUOTA_REMAINING] = remaining
            if (limit != null) prefs[Keys.API_QUOTA_LIMIT] = limit
            prefs[Keys.API_QUOTA_UPDATED_AT] = updatedAtMillis
            if (lastError != null) {
                prefs[Keys.API_LAST_ERROR] = lastError
            }
        }
    }

    suspend fun toggleFavoriteLeague(league: String) {
        context.dataStore.edit { prefs ->
            val current = FavoriteLeaguesCodec.decode(prefs[Keys.FAVORITE_LEAGUES])
            val updated = FavoriteLeaguesCodec.toggle(current, league)
            prefs[Keys.FAVORITE_LEAGUES] = FavoriteLeaguesCodec.encode(updated)
        }
    }

    suspend fun setFavoriteLeagues(leagues: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAVORITE_LEAGUES] = FavoriteLeaguesCodec.encode(leagues)
        }
    }

    suspend fun clearFavoriteLeagues() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.FAVORITE_LEAGUES)
        }
    }
}
