package com.example.service

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.LiveMatchEventLogEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.ApiFootballClient
import com.example.data.remote.ApiFootballConfig
import com.example.data.remote.ApiFootballService
import com.example.data.remote.ApiFixtureEventResponseDto
import com.example.data.remote.LiveOddsSyncEngine
import com.example.notifications.DetectedLiveMatchEvent
import com.example.notifications.LiveMatchEventDetector
import com.example.notifications.LiveNotificationPreferences
import com.example.notifications.OddsNotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.abs

data class WatchlistMonitorCycleResult(
    val watchlistedCount: Int,
    val liveWatchlistedCount: Int,
    val dispatchedEvents: List<DetectedLiveMatchEvent>,
    val errorMessage: String? = null
)

class LiveWatchlistNotificationCoordinator(
    private val context: Context,
    private val database: AppDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val apiService: ApiFootballService = ApiFootballClient.apiService,
    private val syncEngine: LiveOddsSyncEngine = LiveOddsSyncEngine(
        apiService = apiService,
        dao = database.footballDao(),
        matchInfoDao = database.matchInfoDao(),
        statisticsDao = database.statisticsDao(),
        historicalDataDao = database.historicalDataDao(),
        extrasDao = database.apiFootballExtrasDao(),
        prefsRepo = prefsRepo
    )
) {
    suspend fun syncWatchlistedMatchesAndNotify(
        syncLiveFeedFirst: Boolean = false
    ): WatchlistMonitorCycleResult {
        val settings = prefsRepo.settingsFlow.first()

        if (syncLiveFeedFirst) {
            syncEngine.syncLiveOdds(
                forceRefresh = false,
                preferredSeason = settings.preferredSeason
            )
        }

        val allMatches = database.footballDao().getAllMatchesSnapshot()
        val watchlistedMatches = allMatches.filter { it.isWatchlisted }
        val liveWatchlisted = watchlistedMatches.filter { it.isLive }

        if (watchlistedMatches.isEmpty()) {
            return WatchlistMonitorCycleResult(
                watchlistedCount = 0,
                liveWatchlistedCount = 0,
                dispatchedEvents = emptyList()
            )
        }

        val liveNotifyDao = database.liveMatchNotificationDao()
        val prevSnapshots = liveNotifyDao.getAllSnapshots().associateBy { it.matchId }
        val notifiedKeys = liveNotifyDao.getAllEventKeysSnapshot().toHashSet()

        val eventsByMatch = mutableMapOf<String, List<ApiFixtureEventResponseDto>>()
        var lastError: String? = null

        if (ApiFootballConfig.hasValidKey() && liveWatchlisted.isNotEmpty()) {
            liveWatchlisted.forEach { match ->
                val fixtureId = match.id.toIntOrNull() ?: return@forEach
                try {
                    val response = apiService.fetchFixtureEvents(fixtureId)
                    val remaining = response.headers()["X-RateLimit-Requests-Remaining"]?.toIntOrNull()
                    val limit = response.headers()["X-RateLimit-Requests-Limit"]?.toIntOrNull()
                    if (remaining != null || limit != null) {
                        prefsRepo.updateApiQuota(remaining = remaining, limit = limit)
                    }
                    if (response.isSuccessful) {
                        eventsByMatch[match.id] = response.body()?.response.orEmpty()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    lastError = e.localizedMessage
                }
            }
        }

        val prefs = LiveNotificationPreferences(
            enabled = settings.liveWatchlistNotificationsEnabled,
            notifyScoreChanges = settings.notifyWatchlistScoreChanges,
            notifyGoals = settings.notifyWatchlistGoals,
            notifyRedCards = settings.notifyWatchlistRedCards,
            notifyYellowCards = settings.notifyWatchlistYellowCards
        )

        val now = System.currentTimeMillis()
        val detection = LiveMatchEventDetector.detectEvents(
            matches = watchlistedMatches,
            previousSnapshots = prevSnapshots,
            eventsByMatch = eventsByMatch,
            notifiedEventKeys = notifiedKeys,
            prefs = prefs,
            nowMillis = now
        )

        if (detection.updatedSnapshots.isNotEmpty()) {
            liveNotifyDao.upsertSnapshots(detection.updatedSnapshots)
        }

        if (detection.baselineKeysToSeed.isNotEmpty()) {
            liveNotifyDao.insertEventLogs(
                detection.baselineKeysToSeed.map { seed ->
                    LiveMatchEventLogEntity(
                        eventKey = seed.eventKey,
                        matchId = seed.matchId,
                        matchTitle = seed.matchTitle,
                        eventType = seed.eventType,
                        title = seed.title,
                        message = seed.message,
                        minute = seed.minute,
                        pushSent = false,
                        createdAtMillis = now
                    )
                }
            )
        }

        val triggeredLogs = mutableListOf<LiveMatchEventLogEntity>()
        val dispatched = mutableListOf<DetectedLiveMatchEvent>()

        detection.notifications.forEach { event ->
            val notificationId = 100_000 + abs(event.eventKey.hashCode() % 899_999)
            val sent = OddsNotificationHelper.sendLiveMatchEventNotification(
                context = context,
                notificationId = notificationId,
                matchId = event.matchId,
                title = event.title,
                body = event.message
            )
            triggeredLogs.add(
                LiveMatchEventLogEntity(
                    eventKey = event.eventKey,
                    matchId = event.matchId,
                    matchTitle = event.matchTitle,
                    eventType = event.eventType,
                    title = event.title,
                    message = event.message,
                    minute = event.minute,
                    pushSent = sent,
                    createdAtMillis = now
                )
            )
            if (sent) {
                dispatched.add(event)
            }
        }

        if (triggeredLogs.isNotEmpty()) {
            liveNotifyDao.insertEventLogs(triggeredLogs)
        }

        return WatchlistMonitorCycleResult(
            watchlistedCount = watchlistedMatches.size,
            liveWatchlistedCount = liveWatchlisted.size,
            dispatchedEvents = dispatched,
            errorMessage = lastError
        )
    }
}
