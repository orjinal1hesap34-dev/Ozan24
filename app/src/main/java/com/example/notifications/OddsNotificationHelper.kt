package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object OddsNotificationHelper {
    const val CHANNEL_ID = "oran_radar_alerts_channel"
    const val REMINDER_CHANNEL_ID = "oran_radar_match_reminders_channel"
    const val LIVE_MATCH_CHANNEL_ID = "oran_radar_live_match_events_channel"
    const val LIVE_SERVICE_CHANNEL_ID = "oran_radar_live_service_channel"
    const val EXTRA_MATCH_ID = "extra_match_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
            if (manager.getNotificationChannel(REMINDER_CHANNEL_ID) == null) {
                val reminderChannel = NotificationChannel(
                    REMINDER_CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_channel_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(reminderChannel)
            }
            if (manager.getNotificationChannel(LIVE_MATCH_CHANNEL_ID) == null) {
                val liveMatchChannel = NotificationChannel(
                    LIVE_MATCH_CHANNEL_ID,
                    context.getString(R.string.live_match_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.live_match_channel_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(liveMatchChannel)
            }
            if (manager.getNotificationChannel(LIVE_SERVICE_CHANNEL_ID) == null) {
                val serviceChannel = NotificationChannel(
                    LIVE_SERVICE_CHANNEL_ID,
                    context.getString(R.string.live_service_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.live_service_channel_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(serviceChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun sendOddsAlertNotification(
        context: Context,
        notificationId: Int,
        matchId: String,
        title: String,
        body: String
    ): Boolean = sendNotificationInternal(
        context = context,
        channelId = CHANNEL_ID,
        notificationId = notificationId,
        matchId = matchId,
        title = title,
        body = body,
        category = NotificationCompat.CATEGORY_STATUS
    )

    fun sendMatchReminderNotification(
        context: Context,
        notificationId: Int,
        matchId: String,
        title: String,
        body: String
    ): Boolean = sendNotificationInternal(
        context = context,
        channelId = REMINDER_CHANNEL_ID,
        notificationId = notificationId,
        matchId = matchId,
        title = title,
        body = body,
        category = NotificationCompat.CATEGORY_REMINDER
    )

    fun sendLiveMatchEventNotification(
        context: Context,
        notificationId: Int,
        matchId: String,
        title: String,
        body: String
    ): Boolean = sendNotificationInternal(
        context = context,
        channelId = LIVE_MATCH_CHANNEL_ID,
        notificationId = notificationId,
        matchId = matchId,
        title = title,
        body = body,
        category = NotificationCompat.CATEGORY_EVENT
    )

    fun buildLiveMonitorForegroundNotification(
        context: Context,
        watchlistedCount: Int,
        liveWatchlistedCount: Int,
        stopPendingIntent: PendingIntent
    ): Notification {
        ensureChannel(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            90_001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = when {
            liveWatchlistedCount > 0 -> "$liveWatchlistedCount canlı / $watchlistedCount takipteki maç izleniyor"
            watchlistedCount > 0 -> "$watchlistedCount takipteki maç başlangıç ve olaylar için izleniyor"
            else -> "Takibe alınan maç bulunmuyor"
        }

        return NotificationCompat.Builder(context, LIVE_SERVICE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("OranRadar Canlı Maç Takibi")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Durdur", stopPendingIntent)
            .build()
    }

    private fun sendNotificationInternal(
        context: Context,
        channelId: String,
        notificationId: Int,
        matchId: String,
        title: String,
        body: String,
        category: String
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MATCH_ID, matchId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(category)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
