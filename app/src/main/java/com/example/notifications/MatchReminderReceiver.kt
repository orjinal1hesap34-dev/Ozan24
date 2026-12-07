package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MatchReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val matchId = intent.getStringExtra(OddsNotificationHelper.EXTRA_MATCH_ID) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminderDao = AppDatabase.getInstance(context.applicationContext).matchReminderDao()
                val reminder = reminderDao.getReminderByMatchId(matchId)
                if (reminder != null && reminder.isEnabled && !reminder.isTriggered) {
                    val now = System.currentTimeMillis()
                    reminderDao.markReminderTriggered(matchId, now)
                    val (title, body) = MatchReminderCalculator.buildNotificationContent(reminder, now)
                    OddsNotificationHelper.sendMatchReminderNotification(
                        context = context.applicationContext,
                        notificationId = MatchReminderCalculator.notificationIdForMatch(matchId),
                        matchId = matchId,
                        title = title,
                        body = body
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
