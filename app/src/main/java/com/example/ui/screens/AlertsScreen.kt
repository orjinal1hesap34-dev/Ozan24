package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertRuleType
import com.example.data.local.AlertTriggerLogEntity
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.OddsAlertEntity
import com.example.notifications.MatchReminderCalculator
import com.example.notifications.OddsNotificationHelper
import com.example.ui.components.BookmakerTag
import com.example.ui.components.CreateOddsAlertDialog
import com.example.ui.components.MatchReminderDialog
import com.example.ui.components.formatOdd
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlertsScreen(
    alerts: List<OddsAlertEntity>,
    alertLogs: List<AlertTriggerLogEntity>,
    reminders: List<MatchReminderEntity> = emptyList(),
    matches: List<MatchEntity>,
    allOdds: List<BookmakerOddsEntity>,
    watchlistedCount: Int = 0,
    liveWatchlistNotificationsEnabled: Boolean = true,
    isLiveMonitorServiceRunning: Boolean = false,
    onOpenLiveNotificationSettings: () -> Unit = {},
    onOpenMatchCalendar: () -> Unit = {},
    onCreateAlert: (
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ) -> Unit,
    onToggleAlert: (Long, Boolean) -> Unit,
    onDeleteAlert: (Long) -> Unit,
    onSaveMatchReminder: (MatchEntity, Int, String) -> Unit = { _, _, _ -> },
    onToggleMatchReminder: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteMatchReminder: (String) -> Unit = {},
    onTestMatchReminder: (MatchReminderEntity) -> Unit = {},
    onClearLogs: () -> Unit,
    onCheckNow: () -> Unit,
    onSendTestPush: () -> Unit,
    onOpenMatch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(OddsNotificationHelper.hasNotificationPermission(context))
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<MatchReminderEntity?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasPermission = granted || OddsNotificationHelper.hasNotificationPermission(context)
        }
    )

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Oran Alarmları & Push Bildirimleri",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Hedef oranın altına düşüldüğünde veya anlık oran değişiminde otomatik bildirim alın",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Notification Permission Status Banner
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (hasPermission) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (hasPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                            )
                            Column {
                                Text(
                                    text = if (hasPermission) "Push Bildirimleri Aktif" else "Push Bildirim İzni Gerekli",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (hasPermission) {
                                        "Oran düşüşü ve değişimlerinde sistem bildirimi gönderilecek."
                                    } else {
                                        "Android sistem push bildirimleri için izin verin."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_notification_permission_btn")
                            ) {
                                Text("İzin Ver")
                            }
                        }
                    }
                }
            }

            // Watchlisted Live Match Event Notification Settings Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenLiveNotificationSettings)
                        .testTag("alerts_live_notification_settings_card"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (liveWatchlistNotificationsEnabled) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Takipteki Maç Canlı Bildirimleri",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$watchlistedCount maç takipte • Skor, gol ve kart olayları (${if (isLiveMonitorServiceRunning) "Servis Aktif" else if (liveWatchlistNotificationsEnabled) "Açık" else "Kapalı"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenLiveNotificationSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_live_notification_settings_from_alerts_btn")
                        ) {
                            Text("Ayarlar", maxLines = 1)
                        }
                    }
                }
            }

            // Action Controls Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .weight(1.2f)
                            .minimumInteractiveComponentSize()
                            .testTag("create_alert_button")
                    ) {
                        Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alarm Kur", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onCheckNow,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("check_alerts_now_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kontrol Et", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestPush()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("send_test_push_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test", maxLines = 1)
                    }
                }
            }

            // Match Reminders Section (Room-backed)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Maç Hatırlatıcıları (${reminders.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Seçili maçların başlama saatinden önce push bildirimi alın",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onOpenMatchCalendar,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_calendar_from_alerts_button")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Takvim", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                editingReminder = null
                                showReminderDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_match_reminder_button")
                        ) {
                            Icon(Icons.Default.AlarmAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ekle", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (reminders.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Henüz kurulu maç hatırlatıcınız yok. Canlı bülten kartlarından veya 'Hatırlatıcı Ekle' butonundan maç başlamadan önce bildirim ayarlayabilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(reminders, key = { "rem_${it.matchId}" }) { reminder ->
                    MatchReminderCard(
                        reminder = reminder,
                        onToggle = { enabled -> onToggleMatchReminder(reminder.matchId, enabled) },
                        onDelete = { onDeleteMatchReminder(reminder.matchId) },
                        onTestPush = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTestMatchReminder(reminder)
                            }
                        },
                        onEdit = {
                            editingReminder = reminder
                            showReminderDialog = true
                        },
                        onOpenMatch = { onOpenMatch(reminder.matchId) }
                    )
                }
            }

            // Active Alerts Section
            item {
                Text(
                    text = "Kurulu Oran Alarmları (${alerts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (alerts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Henüz aktif oran alarmınız yok. Yukarıdaki 'Alarm Kur' butonuna dokunarak istediğiniz maç ve oran için bildirim kuralı ekleyebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(alerts, key = { "alert_${it.id}" }) { alert ->
                    OddsAlertCard(
                        alert = alert,
                        onToggle = { onToggleAlert(alert.id, it) },
                        onDelete = { onDeleteAlert(alert.id) },
                        onOpenMatch = { onOpenMatch(alert.matchId) }
                    )
                }
            }

            // Triggered Notification Logs Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tetiklenen Bildirim Geçmişi (${alertLogs.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (alertLogs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Temizle")
                        }
                    }
                }
            }

            if (alertLogs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Oranlar hedef seviyenin altına düştüğünde veya değiştiğinde tetiklenen bildirim kayıtları burada listelenecektir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(alertLogs, key = { "log_${it.id}" }) { log ->
                    AlertLogCard(
                        log = log,
                        timeText = timeFmt.format(Date(log.triggeredAtMillis)),
                        onClick = { onOpenMatch(log.matchId) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateOddsAlertDialog(
            matches = matches,
            allOdds = allOdds,
            onDismiss = { showCreateDialog = false },
            onConfirm = { matchId, matchTitle, bookmaker, category, outcome, alertType, threshold, current ->
                onCreateAlert(matchId, matchTitle, bookmaker, category, outcome, alertType, threshold, current)
                showCreateDialog = false
            }
        )
    }

    if (showReminderDialog) {
        val preselected = editingReminder?.let { rem -> matches.find { it.id == rem.matchId } }
        MatchReminderDialog(
            matches = matches,
            initialMatch = preselected,
            existingReminder = editingReminder,
            onDismiss = {
                showReminderDialog = false
                editingReminder = null
            },
            onConfirm = { match, minutes, note ->
                onSaveMatchReminder(match, minutes, note)
                showReminderDialog = false
                editingReminder = null
            },
            onDelete = onDeleteMatchReminder
        )
    }
}

@Composable
private fun MatchReminderCard(
    reminder: MatchReminderEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onTestPush: () -> Unit,
    onEdit: () -> Unit,
    onOpenMatch: () -> Unit
) {
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("tr-TR")) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isActive = reminder.isEnabled && !reminder.isTriggered

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenMatch)
            .testTag("match_reminder_card_${reminder.matchId}"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Default.AlarmOn else Icons.Default.Alarm,
                        contentDescription = null,
                        tint = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = reminder.matchTitle,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${reminder.league} • Başlama: ${dateTimeFmt.format(Date(reminder.kickoffEpochMillis))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTestPush,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("test_match_reminder_btn_${reminder.matchId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Hatırlatma test bildirimi gönder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!reminder.isTriggered) {
                        Switch(
                            checked = reminder.isEnabled,
                            onCheckedChange = onToggle,
                            modifier = Modifier.testTag("match_reminder_switch_${reminder.matchId}")
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_match_reminder_btn_${reminder.matchId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hatırlatıcıyı sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEdit,
                    color = if (reminder.isTriggered) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = if (reminder.isTriggered) {
                            "Bildirim Gönderildi • ${MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)}"
                        } else {
                            "${MatchReminderCalculator.formatMinutesLabel(reminder.minutesBeforeKickoff)} • Bildirim ${timeFmt.format(Date(reminder.remindAtMillis))}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reminder.isTriggered) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (reminder.note.isNotBlank()) {
                    Text(
                        text = reminder.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OddsAlertCard(
    alert: OddsAlertEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenMatch: () -> Unit
) {
    val ruleLabel = when (alert.alertType) {
        AlertRuleType.BELOW_THRESHOLD -> "Hedef ≤ ${formatOdd(alert.thresholdOdds)}"
        AlertRuleType.ANY_CHANGE -> "Her Değişimde"
        else -> "≤ ${formatOdd(alert.thresholdOdds)} veya Değişim"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenMatch)
            .testTag("alert_card_${alert.id}"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (alert.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = alert.matchTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BookmakerTag(bookmaker = alert.bookmaker)
                        Text(
                            text = "• İhtimal: ${alert.outcomeKey}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = alert.isActive,
                        onCheckedChange = onToggle,
                        modifier = Modifier.testTag("alert_switch_${alert.id}")
                    )
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Alarmı sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = ruleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Son Oran: ${formatOdd(alert.lastObservedOdds)} • ${alert.triggerCount}x tetiklendi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AlertLogCard(
    log: AlertTriggerLogEntity,
    timeText: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${log.matchTitle} (${log.bookmaker})",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = log.reasonText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
