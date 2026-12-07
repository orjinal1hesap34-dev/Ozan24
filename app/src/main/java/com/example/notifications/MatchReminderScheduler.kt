package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.MatchReminderEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MatchReminderCalculator {

    fun computeRemindAtMillis(kickoffEpochMillis: Long, minutesBeforeKickoff: Int): Long {
        val sanitizedMinutes = minutesBeforeKickoff.coerceIn(1, 24 * 60)
        return kickoffEpochMillis - sanitizedMinutes * 60_000L
    }

    fun isMatchUpcoming(kickoffEpochMillis: Long, nowMillis: Long): Boolean {
        return kickoffEpochMillis > nowMillis
    }

    fun isReminderDue(reminder: MatchReminderEntity, nowMillis: Long): Boolean {
        return reminder.isEnabled && !reminder.isTriggered && reminder.remindAtMillis <= nowMillis
    }

    fun formatMinutesLabel(minutes: Int): String = when {
        minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60} saat önce"
        else -> "$minutes dk önce"
    }

    fun formatTimeUntilKickoff(
        kickoffEpochMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val diffMillis = (kickoffEpochMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = diffMillis / 60_000L
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            totalMinutes <= 1L -> "Başlamak üzere"
            days > 0L -> if (hours > 0L) "$days gün $hours sa" else "$days gün"
            hours > 0L -> if (minutes > 0L) "$hours sa $minutes dk" else "$hours saat"
            else -> "$minutes dk"
        }
    }

    fun notificationIdForMatch(matchId: String): Int {
        val raw = abs(matchId.hashCode()) % 50_000
        return 70_000 + raw
    }

    fun buildNotificationContent(
        reminder: MatchReminderEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val kickoffText = timeFmt.format(Date(reminder.kickoffEpochMillis))
        val remainingMinutes = ((reminder.kickoffEpochMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val countdownText = when {
            remainingMinutes <= 1L -> "Maç başlamak üzere!"
            remainingMinutes < 60L -> "Başlamaya $remainingMinutes dk kaldı"
            else -> "${formatMinutesLabel(reminder.minutesBeforeKickoff)} hatırlatması"
        }
        val title = "Maç Hatırlatıcısı • ${reminder.matchTitle}"
        val noteSuffix = if (reminder.note.isNotBlank()) " • Not: ${reminder.note}" else ""
        val body = "${reminder.league} karşılaşması saat $kickoffText'de başlıyor ($countdownText).$noteSuffix"
        return title to body
    }
}

class MatchReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun schedule(reminder: MatchReminderEntity) {
        if (!reminder.isEnabled || reminder.isTriggered) {
            cancel(reminder.matchId)
            return
        }
        val now = System.currentTimeMillis()
        // If already due, in-app evaluator handles immediate trigger; schedule if still in the future.
        if (reminder.remindAtMillis <= now) return

        val pendingIntent = buildPendingIntent(reminder.matchId)
        alarmManager?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            reminder.remindAtMillis,
            pendingIntent
        )
    }

    fun cancel(matchId: String) {
        val pendingIntent = buildPendingIntent(matchId)
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun rescheduleAllPending(reminders: List<MatchReminderEntity>) {
        val now = System.currentTimeMillis()
        reminders.forEach { reminder ->
            if (reminder.isEnabled && !reminder.isTriggered && reminder.remindAtMillis > now) {
                schedule(reminder)
            }
        }
    }

    private fun buildPendingIntent(matchId: String): PendingIntent {
        val intent = Intent(context, MatchReminderReceiver::class.java).apply {
            action = ACTION_MATCH_REMINDER
            putExtra(OddsNotificationHelper.EXTRA_MATCH_ID, matchId)
        }
        return PendingIntent.getBroadcast(
            context,
            MatchReminderCalculator.notificationIdForMatch(matchId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_MATCH_REMINDER = "com.example.action.MATCH_REMINDER_TRIGGER"
    }
}
