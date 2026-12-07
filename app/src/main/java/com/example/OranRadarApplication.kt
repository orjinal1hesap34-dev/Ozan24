package com.example

import android.app.Application
import com.example.data.preferences.UserPreferencesRepository
import com.example.notifications.OddsNotificationHelper
import com.example.worker.FixtureSyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OranRadarApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        OddsNotificationHelper.ensureChannel(this)
        applicationScope.launch {
            val settings = runCatching {
                UserPreferencesRepository(applicationContext).settingsFlow.first()
            }.getOrNull()

            if (settings == null || settings.backgroundSyncEnabled) {
                val intervalMinutes = settings?.backgroundSyncIntervalMinutes ?: 15L
                FixtureSyncScheduler.schedulePeriodicSync(
                    context = applicationContext,
                    intervalMinutes = intervalMinutes,
                    replaceExisting = false
                )
            } else {
                FixtureSyncScheduler.cancelPeriodicSync(applicationContext)
            }
        }
    }
}
