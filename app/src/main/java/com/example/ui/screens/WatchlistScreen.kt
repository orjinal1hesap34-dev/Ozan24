package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.work.WorkInfo
import com.example.R
import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import com.example.data.preferences.UserSettings
import com.example.data.remote.ApiFootballConfig
import com.example.domain.analytics.UserPerformanceSummary
import com.example.ui.components.formatOdd
import com.example.ui.components.formatPct
import com.example.ui.theme.PrimaryMarketAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WatchlistScreen(
    savedAnalyses: List<SavedAnalysisEntity>,
    settings: UserSettings,
    performanceSummary: UserPerformanceSummary = UserPerformanceSummary(),
    watchlistedMatchesCount: Int = 0,
    isLiveMonitorServiceRunning: Boolean = false,
    onOpenLiveNotificationSettings: () -> Unit = {},
    onOpenPerformancePanel: () -> Unit = {},
    onRecordResult: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeleteAnalysis: (Long) -> Unit,
    onClearAll: () -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onSelectRefreshInterval: (Int) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectPreferredSeason: (Int) -> Unit = {},
    onSyncNow: () -> Unit,
    isDeviceOnline: Boolean = true,
    backgroundSyncWorkState: WorkInfo.State? = null,
    onToggleBackgroundSync: (Boolean) -> Unit = {},
    onSelectBackgroundSyncInterval: (Long) -> Unit = {},
    onTriggerBackgroundSyncNow: () -> Unit = {},
    modifier: Modifier = Modifier
) {

    val combinedOdds = remember(savedAnalyses) {
        if (savedAnalyses.isEmpty()) 0.0 else savedAnalyses.fold(1.0) { acc, item -> acc * item.odds }
    }
    val combinedModelProb = remember(savedAnalyses) {
        if (savedAnalyses.isEmpty()) 0.0
        else savedAnalyses.fold(1.0) { acc, item -> acc * (item.modelProbabilityPct / 100.0) } * 100.0
    }
    val avgEv = remember(savedAnalyses) {
        if (savedAnalyses.isEmpty()) 0.0 else savedAnalyses.map { it.expectedValuePct }.average()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_tactical_board),
                            contentDescription = stringResource(R.string.cd_tactical_board),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Analiz Kuponum & API-Football Ayarları",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = "Kaydedilen ihtimaller için kombine oran, EV% özeti ve API-Football v3 senkronizasyon yönetimi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // User Performance Panel Entry Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.testTag("watchlist_performance_preview_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Column {
                                    Text(
                                        text = "Kullanıcı Performans Paneli",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (performanceSummary.decidedCount > 0) {
                                            "Başarı: ${formatPct(performanceSummary.winRatePct)} (${performanceSummary.wonCount}G / ${performanceSummary.lostCount}M) • ROI: ${if (performanceSummary.roiPct > 0) "+" else ""}${formatPct(performanceSummary.roiPct)}"
                                        } else {
                                            "Analiz ettiğiniz maçların sonuçlarını ve başarı yüzdesini takip edin"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (performanceSummary.decidedCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = formatPct(performanceSummary.winRatePct),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (performanceSummary.decidedCount > 0) {
                            LinearProgressIndicator(
                                progress = { (performanceSummary.winRatePct.toFloat() / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        FilledTonalButton(
                            onClick = onOpenPerformancePanel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("open_performance_panel_from_watchlist_btn")
                        ) {
                            Text("Performans Panelini Aç")
                        }
                    }
                }
            }

            // Combined Slip Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdded,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Kombine Analiz Özeti (${savedAnalyses.size} Seçim)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (savedAnalyses.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearAll,
                                    modifier = Modifier.testTag("clear_slip_button")
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Temizle")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatMetricBox(
                                label = "Kombine Oran",
                                value = if (savedAnalyses.isEmpty()) "-" else formatOdd(combinedOdds),
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricBox(
                                label = "Model Olasılığı",
                                value = if (savedAnalyses.isEmpty()) "-" else formatPct(combinedModelProb),
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricBox(
                                label = "Ort. EV%",
                                value = if (savedAnalyses.isEmpty()) "-" else "${if (avgEv >= 0) "+" else ""}${formatPct(avgEv)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (savedAnalyses.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Henüz analiz kuponunuza ihtimal eklemediniz. 'Analiz' veya maç detay ekranından beğendiğiniz ihtimalleri kaydedebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(savedAnalyses, key = { "saved_${it.id}" }) { item ->
                    SavedAnalysisCard(
                        item = item,
                        onRecordResult = { status -> onRecordResult(item.id, status, "") },
                        onDelete = { onDeleteAnalysis(item.id) }
                    )
                }
            }

            // Settings & Live Feed Configuration
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("API-Football & Görünüm Ayarları", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Otomatik Canlı Oran Takibi", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "API-Football canlı fikstür ve oran verilerini belirlenen sürede yeniler",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoRefreshEnabled,
                                onCheckedChange = onToggleAutoRefresh,
                                modifier = Modifier.testTag("auto_refresh_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Yenileme Sıklığı:", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            listOf(30, 60, 120, 300).forEach { sec ->
                                FilterChip(
                                    selected = settings.refreshIntervalSec == sec,
                                    onClick = { onSelectRefreshInterval(sec) },
                                    label = { Text(if (sec < 60) "${sec}sn" else "${sec / 60}dk") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Karanlık Terminal Teması", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Gece stadyumu veya aydınlık analiz modu arasında geçiş yapın",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.darkThemeEnabled,
                                onCheckedChange = onToggleDarkTheme,
                                modifier = Modifier.testTag("theme_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Text(
                            text = "Tercih Edilen Sezon",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Otomatik", 2025 to "2025", 2024 to "2024", 2023 to "2023", 2022 to "2022").forEach { (seasonVal, label) ->
                                FilterChip(
                                    selected = settings.preferredSeason == seasonVal,
                                    onClick = { onSelectPreferredSeason(seasonVal) },
                                    label = { Text(label) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (ApiFootballConfig.hasValidKey()) {
                                        "API Anahtarı: Yapılandırıldı (BuildConfig)"
                                    } else {
                                        "API Anahtarı: Eksik — AI Studio Secrets paneline API_FOOTBALL_KEY ekleyin"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (ApiFootballConfig.hasValidKey()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                                val quotaText = if (settings.apiQuotaRemaining != null && settings.apiQuotaLimit != null) {
                                    "Günlük Kota Kalan: ${settings.apiQuotaRemaining} / ${settings.apiQuotaLimit}"
                                } else {
                                    "Günlük Kota: İlk istekten sonra güncellenir (Ücretsiz plan: 100 istek/gün)"
                                }
                                Text(
                                    text = quotaText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (settings.apiLastError.isNotBlank()) {
                                    Text(
                                        text = "Son Durum: ${settings.apiLastError}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.background_sync_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.background_sync_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.backgroundSyncEnabled,
                                onCheckedChange = onToggleBackgroundSync,
                                modifier = Modifier.testTag("background_sync_switch")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sıklık:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(15L to "15dk", 30L to "30dk", 60L to "1sa", 180L to "3sa").forEach { (minVal, label) ->
                                FilterChip(
                                    selected = settings.backgroundSyncIntervalMinutes == minVal,
                                    onClick = { onSelectBackgroundSyncInterval(minVal) },
                                    enabled = settings.backgroundSyncEnabled,
                                    label = { Text(label) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("bg_sync_interval_$minVal")
                                )
                            }
                        }

                        val bgTimeFmt = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")) }
                        val workerStateLabel = when (backgroundSyncWorkState) {
                            WorkInfo.State.RUNNING -> "Çalışıyor"
                            WorkInfo.State.ENQUEUED -> if (isDeviceOnline) "Planlı (Aktif)" else "Ağ Bekleniyor"
                            WorkInfo.State.BLOCKED -> "Kısıt Bekleniyor"
                            WorkInfo.State.SUCCEEDED -> "Tamamlandı"
                            WorkInfo.State.FAILED -> "Hata"
                            WorkInfo.State.CANCELLED -> "Durduruldu"
                            null -> if (settings.backgroundSyncEnabled) "Planlanıyor" else "Kapalı"
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDeviceOnline) Icons.Default.CloudQueue else Icons.Default.CloudOff,
                                            contentDescription = null,
                                            tint = if (isDeviceOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isDeviceOnline) "Çevrimiçi • WorkManager: $workerStateLabel" else stringResource(R.string.offline_mode_badge),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDeviceOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    if (settings.lastBackgroundSyncMillis > 0L) {
                                        Text(
                                            text = bgTimeFmt.format(Date(settings.lastBackgroundSyncMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (settings.lastBackgroundSyncStatus.isNotBlank()) {
                                    Text(
                                        text = settings.lastBackgroundSyncStatus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onTriggerBackgroundSyncNow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("trigger_background_sync_now_btn")
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(stringResource(R.string.background_sync_now))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenLiveNotificationSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_live_notification_settings_from_watchlist_btn")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = if (isLiveMonitorServiceRunning) {
                                        "Canlı Bildirimler (Aktif • $watchlistedMatchesCount)"
                                    } else {
                                        "Canlı Bildirim Ayarları ($watchlistedMatchesCount)"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onSyncNow,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("sync_feed_now_button")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Senkronize Et", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SavedAnalysisCard(
    item: SavedAnalysisEntity,
    onRecordResult: (String) -> Unit,
    onDelete: () -> Unit
) {
    val (statusLabel, statusBg, statusFg) = when (item.resultStatus) {
        PredictionResultStatus.WON -> Triple(
            "Kazandı",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary
        )
        PredictionResultStatus.LOST -> Triple(
            "Kaybetti",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error
        )
        PredictionResultStatus.VOID -> Triple(
            "İade",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.tertiary
        )
        else -> Triple(
            "Bekliyor",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        text = item.matchTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.marketTitle} • ${item.outcomeKey}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = formatOdd(item.odds),
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryMarketAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Kaldır",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${item.recommendation} (EV: ${if (item.expectedValuePct >= 0) "+" else ""}${formatPct(item.expectedValuePct)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Model: ${formatPct(item.modelProbabilityPct)} • Adil: ${formatOdd(item.fairOdds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    PredictionResultStatus.WON to "Kazandı",
                    PredictionResultStatus.LOST to "Kaybetti",
                    PredictionResultStatus.VOID to "İade"
                ).forEach { (status, label) ->
                    FilterChip(
                        selected = item.resultStatus == status,
                        onClick = { onRecordResult(status) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }
    }
}
