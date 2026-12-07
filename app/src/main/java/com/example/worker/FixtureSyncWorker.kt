package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.ApiFootballClient
import com.example.data.remote.LiveOddsSyncEngine
import com.example.data.remote.SyncFeedStatus
import com.example.data.repository.OddsPlatformRepository
import com.example.notifications.MatchReminderCalculator
import com.example.notifications.OddsAlertEvaluator
import com.example.notifications.OddsNotificationHelper
import com.example.service.LiveWatchlistNotificationCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

enum class WorkerOutcomeType {
    SUCCESS,
    RETRY,
    FAILURE
}

data class FixtureSyncDecision(
    val outcomeType: WorkerOutcomeType,
    val statusMessage: String,
    val totalCachedMatches: Int,
    val upcomingCount: Int,
    val offlineCacheAvailable: Boolean,
    val syncedAtMillis: Long
) {
    fun toOutputData(): Data = workDataOf(
        FixtureSyncWorker.KEY_SYNCED_AT_MILLIS to syncedAtMillis,
        FixtureSyncWorker.KEY_TOTAL_CACHED_MATCHES to totalCachedMatches,
        FixtureSyncWorker.KEY_UPCOMING_COUNT to upcomingCount,
        FixtureSyncWorker.KEY_STATUS_MESSAGE to statusMessage,
        FixtureSyncWorker.KEY_OFFLINE_CACHE_AVAILABLE to offlineCacheAvailable
    )

    fun toListenableResult(): ListenableWorker.Result = when (outcomeType) {
        WorkerOutcomeType.SUCCESS -> ListenableWorker.Result.success(toOutputData())
        WorkerOutcomeType.RETRY -> ListenableWorker.Result.retry()
        WorkerOutcomeType.FAILURE -> ListenableWorker.Result.failure(toOutputData())
    }
}

object FixtureSyncOutcomeEvaluator {
    const val DEFAULT_INTERVAL_MINUTES = 15L
    const val MIN_INTERVAL_MINUTES = PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS / 60_000L
    const val MAX_INTERVAL_MINUTES = 24 * 60L
    const val MAX_RETRY_ATTEMPTS = 3

    fun normalizeIntervalMinutes(minutes: Long): Long =
        minutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)

    fun isNonRetryableError(reason: String, isMissingApiKey: Boolean): Boolean {
        if (isMissingApiKey) return true
        val lower = reason.lowercase()
        return lower.contains("401") ||
            lower.contains("403") ||
            lower.contains("yetkilendirme") ||
            lower.contains("anahtar")
    }

    fun evaluate(
        liveSyncStatus: SyncFeedStatus,
        upcomingCount: Int,
        upcomingError: String?,
        cachedTotalMatches: Int,
        runAttemptCount: Int,
        nowMillis: Long,
        maxRetryAttempts: Int = MAX_RETRY_ATTEMPTS
    ): FixtureSyncDecision {
        val hasOfflineCache = cachedTotalMatches > 0 || upcomingCount > 0

        return when (liveSyncStatus) {
            is SyncFeedStatus.RemoteLive -> {
                val msg = if (upcomingError.isNullOrBlank()) {
                    "Arka plan senkronizasyonu tamamlandı ($cachedTotalMatches maç, $upcomingCount yaklaşan Room'da)"
                } else {
                    "Canlı skorlar güncellendi ($cachedTotalMatches maç) • Yaklaşan notu: $upcomingError"
                }
                FixtureSyncDecision(
                    outcomeType = WorkerOutcomeType.SUCCESS,
                    statusMessage = msg,
                    totalCachedMatches = cachedTotalMatches,
                    upcomingCount = upcomingCount,
                    offlineCacheAvailable = hasOfflineCache,
                    syncedAtMillis = nowMillis
                )
            }

            is SyncFeedStatus.CachedReady -> {
                if (!upcomingError.isNullOrBlank() &&
                    !hasOfflineCache &&
                    runAttemptCount < maxRetryAttempts &&
                    !isNonRetryableError(upcomingError, isMissingApiKey = false)
                ) {
                    FixtureSyncDecision(
                        outcomeType = WorkerOutcomeType.RETRY,
                        statusMessage = "Fikstür senkronizasyonu yeniden denenecek: $upcomingError",
                        totalCachedMatches = cachedTotalMatches,
                        upcomingCount = upcomingCount,
                        offlineCacheAvailable = false,
                        syncedAtMillis = nowMillis
                    )
                } else {
                    val base = liveSyncStatus.reason.ifBlank {
                        "Room önbelleği güncel ($cachedTotalMatches maç)"
                    }
                    val msg = if (!upcomingError.isNullOrBlank()) {
                        "$base • $upcomingError"
                    } else {
                        base
                    }
                    FixtureSyncDecision(
                        outcomeType = WorkerOutcomeType.SUCCESS,
                        statusMessage = msg,
                        totalCachedMatches = cachedTotalMatches,
                        upcomingCount = upcomingCount,
                        offlineCacheAvailable = hasOfflineCache,
                        syncedAtMillis = nowMillis
                    )
                }
            }

            is SyncFeedStatus.Unavailable -> {
                val nonRetryable = isNonRetryableError(
                    reason = liveSyncStatus.reason,
                    isMissingApiKey = liveSyncStatus.isMissingApiKey
                )
                val cacheSuffix = if (hasOfflineCache) {
                    " (Room çevrimdışı önbelleği korunuyor: $cachedTotalMatches maç)"
                } else {
                    ""
                }
                when {
                    nonRetryable -> FixtureSyncDecision(
                        outcomeType = WorkerOutcomeType.FAILURE,
                        statusMessage = "${liveSyncStatus.reason}$cacheSuffix",
                        totalCachedMatches = cachedTotalMatches,
                        upcomingCount = upcomingCount,
                        offlineCacheAvailable = hasOfflineCache,
                        syncedAtMillis = nowMillis
                    )

                    runAttemptCount < maxRetryAttempts -> FixtureSyncDecision(
                        outcomeType = WorkerOutcomeType.RETRY,
                        statusMessage = "Geçici ağ hatası, yeniden denenecek: ${liveSyncStatus.reason}$cacheSuffix",
                        totalCachedMatches = cachedTotalMatches,
                        upcomingCount = upcomingCount,
                        offlineCacheAvailable = hasOfflineCache,
                        syncedAtMillis = nowMillis
                    )

                    else -> FixtureSyncDecision(
                        outcomeType = WorkerOutcomeType.FAILURE,
                        statusMessage = "Maksimum deneme aşıldı: ${liveSyncStatus.reason}$cacheSuffix",
                        totalCachedMatches = cachedTotalMatches,
                        upcomingCount = upcomingCount,
                        offlineCacheAvailable = hasOfflineCache,
                        syncedAtMillis = nowMillis
                    )
                }
            }

            SyncFeedStatus.Syncing -> FixtureSyncDecision(
                outcomeType = WorkerOutcomeType.RETRY,
                statusMessage = "Senkronizasyon tamamlanamadı, yeniden denenecek",
                totalCachedMatches = cachedTotalMatches,
                upcomingCount = upcomingCount,
                offlineCacheAvailable = hasOfflineCache,
                syncedAtMillis = nowMillis
            )
        }
    }
}

class FixtureSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        OddsNotificationHelper.ensureChannel(applicationContext)

        val database = AppDatabase.getInstance(applicationContext)
        val dao = database.footballDao()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val syncEngine = LiveOddsSyncEngine(
            apiService = ApiFootballClient.apiService,
            dao = dao,
            matchInfoDao = database.matchInfoDao(),
            statisticsDao = database.statisticsDao(),
            historicalDataDao = database.historicalDataDao(),
            extrasDao = database.apiFootballExtrasDao(),
            prefsRepo = prefsRepo
        )
        val repository = OddsPlatformRepository(
            dao = dao,
            syncEngine = syncEngine,
            matchInfoDao = database.matchInfoDao(),
            statisticsDao = database.statisticsDao(),
            historicalDataDao = database.historicalDataDao(),
            matchReminderDao = database.matchReminderDao(),
            extrasDao = database.apiFootballExtrasDao(),
            liveMatchNotificationDao = database.liveMatchNotificationDao()
        )

        return@withContext try {
            val settings = prefsRepo.settingsFlow.first()
            val forceRefresh = inputData.getBoolean(KEY_FORCE_REFRESH, false)

            // 1. Sync live scores, today's fixtures, pre-match odds & active league standings into Room
            val liveSyncStatus = syncEngine.syncLiveOdds(
                forceRefresh = forceRefresh,
                preferredSeason = settings.preferredSeason
            )

            // 2. Sync upcoming fixtures window (next 5 days) into Room for offline availability
            val (upcomingCount, upcomingError) = syncEngine.syncUpcomingFixturesWindow(
                daysAhead = UPCOMING_SYNC_DAYS_AHEAD,
                forceRefresh = forceRefresh
            )

            // 3. Evaluate odds alerts, due match reminders & watchlisted live match events silently in background
            evaluateBackgroundNotifications(
                database = database,
                prefsRepo = prefsRepo,
                syncEngine = syncEngine,
                repository = repository,
                liveNotificationsEnabled = settings.liveWatchlistNotificationsEnabled,
                nowMillis = System.currentTimeMillis()
            )

            val cachedTotalMatches = dao.getAllMatchesSnapshot().size
            val decision = FixtureSyncOutcomeEvaluator.evaluate(
                liveSyncStatus = liveSyncStatus,
                upcomingCount = upcomingCount,
                upcomingError = upcomingError,
                cachedTotalMatches = cachedTotalMatches,
                runAttemptCount = runAttemptCount,
                nowMillis = System.currentTimeMillis()
            )

            prefsRepo.updateBackgroundSyncStatus(
                statusMessage = decision.statusMessage,
                timestampMillis = decision.syncedAtMillis
            )

            decision.toListenableResult()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val cachedTotal = runCatching { dao.getAllMatchesSnapshot().size }.getOrDefault(0)
            val errDetail = e.localizedMessage ?: "Arka plan fikstür senkronizasyonu hatası"
            val canRetry = runAttemptCount < FixtureSyncOutcomeEvaluator.MAX_RETRY_ATTEMPTS
            val statusMsg = if (cachedTotal > 0) {
                "$errDetail (Room çevrimdışı önbelleği korunuyor: $cachedTotal maç)"
            } else {
                errDetail
            }
            runCatching {
                prefsRepo.updateBackgroundSyncStatus(statusMessage = statusMsg, timestampMillis = now)
            }
            if (canRetry) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_SYNCED_AT_MILLIS to now,
                        KEY_TOTAL_CACHED_MATCHES to cachedTotal,
                        KEY_UPCOMING_COUNT to 0,
                        KEY_STATUS_MESSAGE to statusMsg,
                        KEY_OFFLINE_CACHE_AVAILABLE to (cachedTotal > 0)
                    )
                )
            }
        }
    }

    private suspend fun evaluateBackgroundNotifications(
        database: AppDatabase,
        prefsRepo: UserPreferencesRepository,
        syncEngine: LiveOddsSyncEngine,
        repository: OddsPlatformRepository,
        liveNotificationsEnabled: Boolean,
        nowMillis: Long
    ) {
        runCatching {
            OddsAlertEvaluator(applicationContext, database.footballDao()).evaluateAlerts()
        }

        runCatching {
            val dueReminders = repository.consumeDueReminders(nowMillis)
            dueReminders.forEach { reminder ->
                val (title, body) = MatchReminderCalculator.buildNotificationContent(reminder, nowMillis)
                OddsNotificationHelper.sendMatchReminderNotification(
                    context = applicationContext,
                    notificationId = MatchReminderCalculator.notificationIdForMatch(reminder.matchId),
                    matchId = reminder.matchId,
                    title = title,
                    body = body
                )
            }
        }

        if (liveNotificationsEnabled) {
            runCatching {
                LiveWatchlistNotificationCoordinator(
                    context = applicationContext,
                    database = database,
                    prefsRepo = prefsRepo,
                    apiService = ApiFootballClient.apiService,
                    syncEngine = syncEngine
                ).syncWatchlistedMatchesAndNotify(syncLiveFeedFirst = false)
            }
        }
    }

    companion object {
        const val KEY_FORCE_REFRESH = "force_refresh"
        const val KEY_SYNCED_AT_MILLIS = "synced_at_millis"
        const val KEY_TOTAL_CACHED_MATCHES = "total_cached_matches"
        const val KEY_UPCOMING_COUNT = "upcoming_count"
        const val KEY_STATUS_MESSAGE = "status_message"
        const val KEY_OFFLINE_CACHE_AVAILABLE = "offline_cache_available"
        private const val UPCOMING_SYNC_DAYS_AHEAD = 5
    }
}

object FixtureSyncScheduler {
    const val UNIQUE_PERIODIC_WORK_NAME = "oranradar_periodic_fixture_sync"
    const val UNIQUE_IMMEDIATE_WORK_NAME = "oranradar_immediate_fixture_sync"
    const val TAG_FIXTURE_SYNC = "oranradar_fixture_sync"

    fun buildConnectedConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun buildPeriodicRequest(intervalMinutes: Long = FixtureSyncOutcomeEvaluator.DEFAULT_INTERVAL_MINUTES): PeriodicWorkRequest {
        val safeMinutes = FixtureSyncOutcomeEvaluator.normalizeIntervalMinutes(intervalMinutes)
        return PeriodicWorkRequestBuilder<FixtureSyncWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(buildConnectedConstraints())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .addTag(TAG_FIXTURE_SYNC)
            .build()
    }

    fun buildImmediateRequest(forceRefresh: Boolean = true): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<FixtureSyncWorker>()
            .setConstraints(buildConnectedConstraints())
            .setInputData(workDataOf(FixtureSyncWorker.KEY_FORCE_REFRESH to forceRefresh))
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .addTag(TAG_FIXTURE_SYNC)
            .build()
    }

    fun schedulePeriodicSync(
        context: Context,
        intervalMinutes: Long = FixtureSyncOutcomeEvaluator.DEFAULT_INTERVAL_MINUTES,
        replaceExisting: Boolean = false
    ) {
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            policy,
            buildPeriodicRequest(intervalMinutes)
        )
    }

    fun triggerImmediateSync(context: Context, forceRefresh: Boolean = true) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            buildImmediateRequest(forceRefresh = forceRefresh)
        )
    }

    fun cancelPeriodicSync(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
    }

    fun observePeriodicWorkInfos(context: Context): Flow<List<WorkInfo>> {
        return WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(UNIQUE_PERIODIC_WORK_NAME)
    }
}
