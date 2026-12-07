package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MatchEntity
import com.example.data.local.MatchReminderEntity
import com.example.data.local.ReminderLeadTimePresets
import com.example.notifications.MatchReminderCalculator
import com.example.notifications.OddsNotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MatchReminderDialog(
    matches: List<MatchEntity>,
    initialMatch: MatchEntity? = null,
    existingReminder: MatchReminderEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (match: MatchEntity, minutesBeforeKickoff: Int, note: String) -> Unit,
    onDelete: ((matchId: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val now = remember { System.currentTimeMillis() }
    val upcomingMatches = remember(matches) {
        matches.filter { !it.isLive && it.kickoffEpochMillis > now }
    }
    val selectableMatches = remember(upcomingMatches, initialMatch) {
        if (initialMatch != null && upcomingMatches.none { it.id == initialMatch.id }) {
            listOf(initialMatch) + upcomingMatches
        } else {
            upcomingMatches
        }
    }

    var selectedMatchId by remember(initialMatch, selectableMatches) {
        mutableStateOf(
            initialMatch?.id
                ?: existingReminder?.matchId
                ?: selectableMatches.firstOrNull()?.id.orEmpty()
        )
    }
    var matchDropdownExpanded by remember { mutableStateOf(false) }

    val selectedMatch = remember(selectedMatchId, selectableMatches) {
        selectableMatches.find { it.id == selectedMatchId }
    }

    var selectedMinutes by remember(existingReminder) {
        mutableIntStateOf(existingReminder?.minutesBeforeKickoff ?: 30)
    }
    var noteInput by remember(existingReminder) {
        mutableStateOf(existingReminder?.note.orEmpty())
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ ->
            selectedMatch?.let { m ->
                onConfirm(m, selectedMinutes, noteInput)
            }
        }
    )

    val dateTimeFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("tr-TR")) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Maç Hatırlatıcısı")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectableMatches.isEmpty()) {
                    Text(
                        text = "Şu anda başlama saati gelecekte olan maç bulunmuyor. Canlı maçlar yerine maç öncesi karşılaşmalara hatırlatıcı kurabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (initialMatch == null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                onClick = { matchDropdownExpanded = !matchDropdownExpanded },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("reminder_match_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Maç Seç",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = selectedMatch?.let { "${it.homeTeamName} - ${it.awayTeamName}" } ?: "",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = if (matchDropdownExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (matchDropdownExpanded) "Maç listesini kapat" else "Maç listesini aç",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(visible = matchDropdownExpanded) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 200.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        selectableMatches.forEachIndexed { index, m ->
                                            val isSelected = m.id == selectedMatchId
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clickable {
                                                        selectedMatchId = m.id
                                                        matchDropdownExpanded = false
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${m.homeTeamName} - ${m.awayTeamName}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${m.league} • ${dateTimeFmt.format(Date(m.kickoffEpochMillis))}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            if (index < selectableMatches.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    selectedMatch?.let { m ->
                        val isUpcoming = MatchReminderCalculator.isMatchUpcoming(m.kickoffEpochMillis, now)
                        val remindAtMillis = MatchReminderCalculator.computeRemindAtMillis(
                            kickoffEpochMillis = m.kickoffEpochMillis,
                            minutesBeforeKickoff = selectedMinutes
                        )
                        val isImmediateTrigger = isUpcoming && remindAtMillis <= now

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${m.homeTeamName} - ${m.awayTeamName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${m.league} • Başlama: ${dateTimeFmt.format(Date(m.kickoffEpochMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!isUpcoming) {
                                    Text(
                                        text = "Bu maç başlamış durumda. Hatırlatıcı yalnızca maç öncesi karşılaşmalara kurulabilir.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isImmediateTrigger) {
                                                "Seçili süre geçmiş; kaydedilince hemen bildirim gönderilir"
                                            } else {
                                                "Bildirim Saati: ${timeFmt.format(Date(remindAtMillis))} (${MatchReminderCalculator.formatMinutesLabel(selectedMinutes)})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Maç Başlamadan Kaç Dakika Önce?",
                            style = MaterialTheme.typography.labelLarge
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReminderLeadTimePresets.optionsMinutes.forEach { mins ->
                                FilterChip(
                                    selected = selectedMinutes == mins,
                                    onClick = { selectedMinutes = mins },
                                    label = {
                                        Text(
                                            text = MatchReminderCalculator.formatMinutesLabel(mins)
                                                .replace(" önce", ""),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("reminder_preset_chip_$mins")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text("Hatırlatma Notu (İsteğe Bağlı)") },
                            placeholder = { Text("Örn: İlk 11 ve oran hareketini kontrol et") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_note_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            val match = selectedMatch
            val canSave = match != null && MatchReminderCalculator.isMatchUpcoming(match.kickoffEpochMillis, now)
            Button(
                onClick = {
                    if (match != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !OddsNotificationHelper.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onConfirm(match, selectedMinutes, noteInput)
                        }
                    }
                },
                enabled = canSave,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_match_reminder_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existingReminder != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(existingReminder.matchId)
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_match_reminder_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Kaldır", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("İptal")
                }
            }
        }
    )
}
