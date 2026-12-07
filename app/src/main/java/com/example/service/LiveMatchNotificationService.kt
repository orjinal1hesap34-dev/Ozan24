package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.notifications.OddsNotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LiveMatchNotificationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    private val database by lazy { AppDatabase.getInstance(applicationContext) }
    private val prefsRepo by lazy { UserPreferencesRepository(applicationContext) }
    private val coordinator by lazy {
        LiveWatchlistNotificationCoordinator(
            context = applicationContext,
            database = database,
            prefsRepo = prefsRepo
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            monitorJob?.cancel()
            serviceScope.launch {
                prefsRepo.setLiveMonitorServiceEnabled(false)
            }
            _isServiceRunning.value = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = OddsNotificationHelper.buildLiveMonitorForegroundNotification(
            context = applicationContext,
            watchlistedCount = 0,
            liveWatchlistedCount = 0,
            stopPendingIntent = createStopPendingIntent()
        )

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_NOTIFICATION_ID,
                initialNotification,
                serviceType
            )
            _isServiceRunning.value = true
        } catch (_: Exception) {
            _isServiceRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                val settings = prefsRepo.settingsFlow.first()
                if (!settings.liveMonitorServiceEnabled) {
                    _isServiceRunning.value = false
                    ServiceCompat.stopForeground(
                        this@LiveMatchNotificationService,
                        ServiceCompat.STOP_FOREGROUND_REMOVE
                    )
                    stopSelf()
                    break
                }

                try {
                    val result = coordinator.syncWatchlistedMatchesAndNotify(syncLiveFeedFirst = true)
                    if (OddsNotificationHelper.hasNotificationPermission(applicationContext)) {
                        val updatedNotification = OddsNotificationHelper.buildLiveMonitorForegroundNotification(
                            context = applicationContext,
                            watchlistedCount = result.watchlistedCount,
                            liveWatchlistedCount = result.liveWatchlistedCount,
                            stopPendingIntent = createStopPendingIntent()
                        )
                        try {
                            NotificationManagerCompat.from(applicationContext)
                                .notify(FOREGROUND_NOTIFICATION_ID, updatedNotification)
                        } catch (_: SecurityException) {
                            // Notification permission revoked while running
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Transient network failure; keep loop alive until next polling tick
                }

                delay(settings.refreshIntervalSec.coerceIn(30, 300) * 1000L)
            }
        }
    }

    private fun createStopPendingIntent(): PendingIntent {
        val stopIntent = Intent(applicationContext, LiveMatchNotificationService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            applicationContext,
            90_101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        _isServiceRunning.value = false
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        const val ACTION_START = "com.example.service.ACTION_START_LIVE_MONITOR"
        const val ACTION_STOP = "com.example.service.ACTION_STOP_LIVE_MONITOR"
        const val FOREGROUND_NOTIFICATION_ID = 90_100

        fun start(context: Context) {
            val intent = Intent(context, LiveMatchNotificationService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LiveMatchNotificationService::class.java))
        }
    }
}
