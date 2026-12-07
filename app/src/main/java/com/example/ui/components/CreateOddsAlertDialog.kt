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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertRuleType
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.MatchEntity
import com.example.notifications.OddsNotificationHelper

@Composable
fun CreateOddsAlertDialog(
    matches: List<MatchEntity>,
    allOdds: List<BookmakerOddsEntity>,
    initialMatchId: String? = null,
    initialBookmaker: String = "Tümü",
    initialMarketCategory: String = "MS",
    initialOutcomeKey: String = "1",
    initialOdds: Double? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ) -> Unit
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Permission handled; notification helper checks dynamically */ }
    )

    val defaultMatch = remember(matches, initialMatchId) {
        matches.find { it.id == initialMatchId } ?: matches.firstOrNull()
    }
    if (defaultMatch == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text("Oran Alarmı Kur", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    text = "Alarm oluşturmak için henüz müsabaka verisi yüklenmedi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("Tamam")
                }
            }
        )
        return
    }

    var selectedMatch by remember(defaultMatch.id) { mutableStateOf(defaultMatch) }
    var showMatchDropdown by remember { mutableStateOf(false) }
    val availableBookmakers = remember(selectedMatch.id, allOdds) {
        val dynamic = allOdds
            .filter { it.matchId == selectedMatch.id }
            .map { it.bookmaker }
            .distinct()
        (dynamic + "Tümü").distinct()
    }
    var selectedBookmaker by remember(initialBookmaker, availableBookmakers) {
        mutableStateOf(
            if (initialBookmaker in availableBookmakers) initialBookmaker
            else availableBookmakers.firstOrNull() ?: "Tümü"
        )
    }
    var selectedOutcome by remember { mutableStateOf(initialOutcomeKey) }
    var selectedCategory by remember { mutableStateOf(initialMarketCategory) }
    var selectedAlertType by remember { mutableStateOf(AlertRuleType.BELOW_THRESHOLD) }

    val availableOutcomes = remember(selectedMatch.id, allOdds) {
        val fromDb = allOdds
            .filter { it.matchId == selectedMatch.id }
            .distinctBy { "${it.marketCategory}_${it.outcomeKey}" }
            .map { it.marketCategory to it.outcomeKey }
        if (fromDb.isNotEmpty()) fromDb
        else listOf("MS" to "1", "MS" to "X", "MS" to "2", "ALT_UST" to "2.5 Üst", "KG" to "KG Var")
    }

    val liveCurrentOdd = remember(selectedMatch.id, selectedBookmaker, selectedOutcome, allOdds, initialOdds) {
        val found = allOdds.filter {
            it.matchId == selectedMatch.id &&
                it.outcomeKey == selectedOutcome &&
                (selectedBookmaker == "Tümü" || it.bookmaker == selectedBookmaker)
        }
        found.minOfOrNull { it.odds } ?: initialOdds ?: 1.80
    }

    var thresholdInput by remember(liveCurrentOdd) {
        mutableStateOf(formatOdd((liveCurrentOdd - 0.05).coerceAtLeast(1.05)))
    }
    val parsedThreshold = thresholdInput.replace(",", ".").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Oran Alarmı Kur", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Match selector (inline expandable to avoid nested Popup Window transactions)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { showMatchDropdown = !showMatchDropdown },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("alert_dialog_match_selector")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Müsabaka", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "${selectedMatch.homeTeamName} - ${selectedMatch.awayTeamName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (showMatchDropdown) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showMatchDropdown) "Maç listesini kapat" else "Maç listesini aç",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = showMatchDropdown) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                matches.forEachIndexed { index, m ->
                                    val isSelected = m.id == selectedMatch.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                selectedMatch = m
                                                showMatchDropdown = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${m.matchCode} ${m.homeTeamName} - ${m.awayTeamName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (index < matches.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Bookmaker selector
                Text("Kaynak", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableBookmakers.forEach { bookie ->
                        FilterChip(
                            selected = selectedBookmaker == bookie,
                            onClick = { selectedBookmaker = bookie },
                            label = { Text(bookie, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                // Outcome selector
                Text("İhtimal (Güncel: ${formatOdd(liveCurrentOdd)})", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableOutcomes.take(12).forEach { (cat, out) ->
                        FilterChip(
                            selected = selectedOutcome == out && selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                selectedOutcome = out
                            },
                            label = { Text(out, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                // Alert Condition selector
                Text("Bildirim Koşulu", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AlertRuleType.BELOW_THRESHOLD to "Eşik Altına Düşünce",
                        AlertRuleType.ANY_CHANGE to "Her Değişimde",
                        AlertRuleType.DROP_OR_CHANGE to "Eşik veya Değişim"
                    ).forEach { (rule, label) ->
                        FilterChip(
                            selected = selectedAlertType == rule,
                            onClick = { selectedAlertType = rule },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("alert_rule_$rule")
                        )
                    }
                }

                if (selectedAlertType != AlertRuleType.ANY_CHANGE) {
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = { thresholdInput = it },
                        label = { Text("Hedef Eşik Oran (≤ bu değerde bildir)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alert_threshold_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !OddsNotificationHelper.hasNotificationPermission(context)
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    val finalThreshold = parsedThreshold ?: (liveCurrentOdd - 0.05).coerceAtLeast(1.05)
                    onConfirm(
                        selectedMatch.id,
                        "${selectedMatch.homeTeamName} - ${selectedMatch.awayTeamName}",
                        selectedBookmaker,
                        selectedCategory,
                        selectedOutcome,
                        selectedAlertType,
                        finalThreshold,
                        liveCurrentOdd
                    )
                },
                enabled = selectedAlertType == AlertRuleType.ANY_CHANGE || (parsedThreshold != null && parsedThreshold >= 1.01),
                modifier = Modifier.testTag("confirm_create_alert_button")
            ) {
                Text("Alarmı Kur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
