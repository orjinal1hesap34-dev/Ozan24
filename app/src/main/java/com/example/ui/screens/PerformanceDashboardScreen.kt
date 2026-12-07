package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MatchEntity
import com.example.data.local.PredictionResultStatus
import com.example.data.local.SavedAnalysisEntity
import com.example.domain.analytics.LeaguePerformanceStat
import com.example.domain.analytics.MarketPerformanceStat
import com.example.domain.analytics.PerformanceTrendPoint
import com.example.domain.analytics.UserPerformanceCalculator
import com.example.domain.analytics.UserPerformanceSummary
import com.example.ui.components.formatOdd
import com.example.ui.components.formatPct
import java.util.Locale

@Composable
fun PerformanceDashboardScreen(
    summary: UserPerformanceSummary,
    savedAnalyses: List<SavedAnalysisEntity>,
    allMatches: List<MatchEntity>,
    onBack: () -> Unit,
    onRecordResult: (Long, String, String) -> Unit,
    onSettleByScore: (Long, String) -> Unit,
    onEvaluateWithMatchScores: () -> Unit,
    onAddManualPrediction: (
        matchTitle: String,
        league: String,
        marketCategory: String,
        marketTitle: String,
        outcomeKey: String,
        odds: Double,
        modelProbPct: Double,
        resultStatus: String,
        settledScore: String
    ) -> Unit,
    onDeleteAnalysis: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf("Tümü") }
    var scoreDialogItem by remember { mutableStateOf<SavedAnalysisEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val matchesById = remember(allMatches) { allMatches.associateBy { it.id } }

    val filteredAnalyses = remember(savedAnalyses, statusFilter) {
        when (statusFilter) {
            "Bekleyen" -> savedAnalyses.filter { it.resultStatus == PredictionResultStatus.PENDING }
            "Kazandı" -> savedAnalyses.filter { it.resultStatus == PredictionResultStatus.WON }
            "Kaybetti" -> savedAnalyses.filter { it.resultStatus == PredictionResultStatus.LOST }
            "İade" -> savedAnalyses.filter { it.resultStatus == PredictionResultStatus.VOID }
            else -> savedAnalyses
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("performance_dashboard_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header & Actions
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("performance_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kullanıcı Performans Paneli",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Analiz edilen maçların sonuç takibi ve yüzde bazlı başarı karnesi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEvaluateWithMatchScores,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sync_live_scores_perf_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Skorları Kontrol Et",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_manual_prediction_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Analiz Ekle",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Percentage Hero Gauge & Key Metrics
            item {
                PerformanceWinRateHeroCard(summary = summary)
            }

            // Cumulative Win Rate % Trend Chart
            item {
                PerformanceTrendChartCard(trend = summary.cumulativeTrend)
            }

            // Market Breakdown %
            if (summary.marketBreakdown.isNotEmpty()) {
                item {
                    MarketPerformanceBreakdownCard(markets = summary.marketBreakdown)
                }
            }

            // League Breakdown %
            if (summary.leagueBreakdown.isNotEmpty()) {
                item {
                    LeaguePerformanceBreakdownCard(leagues = summary.leagueBreakdown)
                }
            }

            // Filter Chips for Tracked Predictions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Analiz Edilen Maçlar & Sonuç Takibi (${savedAnalyses.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val filters = listOf(
                            "Tümü" to savedAnalyses.size,
                            "Bekleyen" to summary.pendingCount,
                            "Kazandı" to summary.wonCount,
                            "Kaybetti" to summary.lostCount,
                            "İade" to summary.voidCount
                        )
                        filters.forEach { (label, count) ->
                            FilterChip(
                                selected = statusFilter == label,
                                onClick = { statusFilter = label },
                                label = { Text("$label ($count)") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("perf_filter_$label")
                            )
                        }
                    }
                }
            }

            if (filteredAnalyses.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (savedAnalyses.isEmpty()) {
                                    "Henüz takip edilen analiz yok"
                                } else {
                                    "Bu filtrede kayıt bulunamadı"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Hızlı Analiz, Oran Analizi veya 'Analiz Ekle' butonuyla maç tahmini ekleyip sonuçları yüzde bazında takip edebilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredAnalyses, key = { "perf_${it.id}" }) { item ->
                    val linkedMatch = matchesById[item.matchId]
                    TrackedPredictionCard(
                        item = item,
                        linkedMatch = linkedMatch,
                        onMarkStatus = { newStatus -> onRecordResult(item.id, newStatus, "") },
                        onOpenScoreDialog = { scoreDialogItem = item },
                        onDelete = { onDeleteAnalysis(item.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    scoreDialogItem?.let { target ->
        val linked = matchesById[target.matchId]
        val defaultScore = target.settledScore.ifBlank {
            if (linked != null && (linked.isLive || linked.homeScore > 0 || linked.awayScore > 0)) {
                "${linked.homeScore}-${linked.awayScore}"
            } else {
                "2-1"
            }
        }
        SettleScoreDialog(
            item = target,
            initialScore = defaultScore,
            onDismiss = { scoreDialogItem = null },
            onConfirmScore = { scoreText ->
                onSettleByScore(target.id, scoreText)
                scoreDialogItem = null
            }
        )
    }

    if (showAddDialog) {
        AddPredictionRecordDialog(
            matches = allMatches,
            onDismiss = { showAddDialog = false },
            onSave = { title, league, cat, mTitle, outKey, odds, prob, status, score ->
                onAddManualPrediction(title, league, cat, mTitle, outKey, odds, prob, status, score)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PerformanceWinRateHeroCard(summary: UserPerformanceSummary) {
    val animatedWinSweep by animateFloatAsState(
        targetValue = if (summary.decidedCount > 0) (summary.winRatePct.toFloat() / 100f) * 360f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "win_rate_sweep"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_win_rate_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Radial Percentage Ring
                Box(
                    modifier = Modifier.size(124.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(124.dp)) {
                        val strokePx = 14.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        if (summary.decidedCount > 0) {
                            val lossSweep = (360f - animatedWinSweep).coerceAtLeast(0f)
                            if (lossSweep > 0f) {
                                drawArc(
                                    color = errorColor.copy(alpha = 0.38f),
                                    startAngle = -90f + animatedWinSweep,
                                    sweepAngle = lossSweep,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                )
                            }
                            if (animatedWinSweep > 0f) {
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = animatedWinSweep,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (summary.decidedCount > 0) formatPct(summary.winRatePct) else "%0.0",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("perf_win_rate_pct_text")
                        )
                        Text(
                            text = "Başarı Oranı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Genel Tahmin Özeti",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "${summary.wonCount} Kazandı • ${summary.lostCount} Kaybetti • ${summary.pendingCount} Bekliyor" +
                            if (summary.voidCount > 0) " • ${summary.voidCount} İade" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Model Expectation vs Actual Accuracy Bar
                    if (summary.decidedCount > 0) {
                        val deltaSign = if (summary.calibrationDeltaPct >= 0) "+" else ""
                        Text(
                            text = "Model Beklentisi: ${formatPct(summary.expectedModelWinRatePct)} ($deltaSign${formatPct(summary.calibrationDeltaPct)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (summary.calibrationDeltaPct >= 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Sonuçlanan maçlar eklendikçe model kalibrasyonu görünür.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 4 Percentage & ROI KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val roiSign = if (summary.roiPct > 0) "+" else ""
                PerfKpiTile(
                    label = "ROI %",
                    value = if (summary.decidedCount > 0) "$roiSign${formatPct(summary.roiPct)}" else "-",
                    highlightColor = if (summary.roiPct >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                PerfKpiTile(
                    label = "EV+ Başarı",
                    value = summary.evPlusWinRatePct?.let { formatPct(it) } ?: "-",
                    highlightColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                PerfKpiTile(
                    label = "Ort. Oran",
                    value = if (summary.avgSettledOdds > 0) formatOdd(summary.avgSettledOdds) else "-",
                    highlightColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PerfKpiTile(
                    label = "Seri",
                    value = summary.currentStreakLabel,
                    highlightColor = if (summary.currentStreakLabel.endsWith("G")) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PerfKpiTile(
    label: String,
    value: String,
    highlightColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = highlightColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PerformanceTrendChartCard(trend: List<PerformanceTrendPoint>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val winDotColor = MaterialTheme.colorScheme.primary
    val lossDotColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(16.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Kümülatif Başarı Yüzdesi Trendi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (trend.isNotEmpty()) {
                    Text(
                        text = "${trend.size} Sonuçlanan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (trend.size < 2) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Başarı yüzdesi eğrisi için en az 2 sonuçlanan tahmin gereklidir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    // Horizontal 0%, 50%, 100% grid lines
                    val midY = size.height * 0.5f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1f
                    )

                    val path = Path()
                    val stepX = size.width / (trend.size - 1).coerceAtLeast(1)
                    trend.forEachIndexed { idx, point ->
                        val x = idx * stepX
                        val y = size.height - ((point.cumulativeWinRatePct.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    trend.forEachIndexed { idx, point ->
                        val x = idx * stepX
                        val y = size.height - ((point.cumulativeWinRatePct.toFloat().coerceIn(0f, 100f) / 100f) * size.height)
                        drawCircle(
                            color = if (point.wasWin) winDotColor else lossDotColor,
                            radius = 6.5f,
                            center = Offset(x, y)
                        )
                    }
                }

                // Recent match badges strip (G / M)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Son Seri:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    trend.takeLast(12).forEach { pt ->
                        Surface(
                            color = if (pt.wasWin) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (pt.wasWin) "K %${pt.cumulativeWinRatePct.toInt()}" else "M %${pt.cumulativeWinRatePct.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pt.wasWin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketPerformanceBreakdownCard(markets: List<MarketPerformanceStat>) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Market Bazlı Başarı Yüzdesi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            markets.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stat.marketLabel} (${stat.wonCount}/${stat.totalSettled} • Ort. ${formatOdd(stat.avgOdds)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatPct(stat.winRatePct),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (stat.winRatePct >= 50.0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (stat.winRatePct.toFloat() / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (stat.winRatePct >= 50.0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaguePerformanceBreakdownCard(leagues: List<LeaguePerformanceStat>) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Lig Bazlı Başarı Yüzdesi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            leagues.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stat.leagueName} (${stat.wonCount}/${stat.totalSettled})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatPct(stat.winRatePct),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (stat.winRatePct.toFloat() / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackedPredictionCard(
    item: SavedAnalysisEntity,
    linkedMatch: MatchEntity?,
    onMarkStatus: (String) -> Unit,
    onOpenScoreDialog: () -> Unit,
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
        border = BorderStroke(
            1.dp,
            when (item.resultStatus) {
                PredictionResultStatus.WON -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                PredictionResultStatus.LOST -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("tracked_prediction_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (item.league.isNotBlank()) append("${item.league} • ")
                            append("${item.marketTitle}: ${item.outcomeKey} (${formatOdd(item.odds)})")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (item.settledScore.isNotBlank()) "$statusLabel (${item.settledScore})" else statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Kaydı sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val evSign = if (item.expectedValuePct >= 0) "+" else ""
                Text(
                    text = "Model: ${formatPct(item.modelProbabilityPct)} • EV: $evSign${formatPct(item.expectedValuePct)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (linkedMatch != null && linkedMatch.isLive) {
                    Text(
                        text = "Canlı: ${linkedMatch.homeScore}-${linkedMatch.awayScore} (${linkedMatch.minute}')",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = item.resultStatus == PredictionResultStatus.WON,
                    onClick = { onMarkStatus(PredictionResultStatus.WON) },
                    label = { Text("Kazandı") },
                    leadingIcon = {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mark_won_btn_${item.id}")
                )
                FilterChip(
                    selected = item.resultStatus == PredictionResultStatus.LOST,
                    onClick = { onMarkStatus(PredictionResultStatus.LOST) },
                    label = { Text("Kaybetti") },
                    leadingIcon = {
                        Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mark_lost_btn_${item.id}")
                )
                FilterChip(
                    selected = item.resultStatus == PredictionResultStatus.VOID,
                    onClick = { onMarkStatus(PredictionResultStatus.VOID) },
                    label = { Text("İade") },
                    leadingIcon = {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenScoreDialog,
                    label = { Text("Skor Gir") },
                    leadingIcon = {
                        Icon(Icons.Default.SportsScore, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("enter_score_btn_${item.id}")
                )
            }
        }
    }
}

@Composable
private fun SettleScoreDialog(
    item: SavedAnalysisEntity,
    initialScore: String,
    onDismiss: () -> Unit,
    onConfirmScore: (String) -> Unit
) {
    var scoreText by remember(item.id, initialScore) { mutableStateOf(initialScore) }
    val parsed = UserPerformanceCalculator.parseScoreText(scoreText)
    val previewStatus = parsed?.let { (h, a) ->
        UserPerformanceCalculator.evaluateOutcomeFromScore(
            marketCategory = item.marketCategory,
            marketTitle = item.marketTitle,
            outcomeKey = item.outcomeKey,
            homeGoals = h,
            awayGoals = a
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Maç Skoruyla Sonuçlandır",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${item.matchTitle} • Seçim: ${item.outcomeKey}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { scoreText = it },
                    label = { Text("Maç Skoru (Örn: 2-1)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settle_score_input")
                )
                val previewText = when (previewStatus) {
                    PredictionResultStatus.WON -> "Otomatik değerlendirme: Kazandı"
                    PredictionResultStatus.LOST -> "Otomatik değerlendirme: Kaybetti"
                    else -> if (parsed == null) "Geçerli skor girin (örn: 2-1)" else "Bu market için doğrudan manuel seçim yapabilirsiniz"
                }
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (previewStatus) {
                        PredictionResultStatus.WON -> MaterialTheme.colorScheme.primary
                        PredictionResultStatus.LOST -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmScore(scoreText) },
                enabled = previewStatus != null,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_score_settle_btn")
            ) {
                Text("Sonuçlandır")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("İptal")
            }
        }
    )
}

@Composable
private fun AddPredictionRecordDialog(
    matches: List<MatchEntity>,
    onDismiss: () -> Unit,
    onSave: (
        matchTitle: String,
        league: String,
        marketCategory: String,
        marketTitle: String,
        outcomeKey: String,
        odds: Double,
        modelProbPct: Double,
        resultStatus: String,
        settledScore: String
    ) -> Unit
) {
    val firstMatch = matches.firstOrNull()
    var matchTitle by remember {
        mutableStateOf(firstMatch?.let { "${it.homeTeamName} - ${it.awayTeamName}" } ?: "")
    }
    var league by remember { mutableStateOf(firstMatch?.league ?: "Trendyol Süper Lig") }
    var selectedPresetIdx by remember { mutableStateOf(0) }
    var oddsText by remember { mutableStateOf("1.85") }
    var probText by remember { mutableStateOf("58.0") }
    var resultStatus by remember { mutableStateOf(PredictionResultStatus.PENDING) }
    var scoreText by remember { mutableStateOf("") }

    val marketPresets = remember {
        listOf(
            Triple("MS", "Maç Sonucu (1-X-2)", "1"),
            Triple("MS", "Maç Sonucu (1-X-2)", "X"),
            Triple("MS", "Maç Sonucu (1-X-2)", "2"),
            Triple("ALT_UST", "Toplam Gol 2.5 Alt/Üst", "2.5 Üst"),
            Triple("ALT_UST", "Toplam Gol 2.5 Alt/Üst", "2.5 Alt"),
            Triple("KG", "Karşılıklı Gol (KG)", "KG Var"),
            Triple("CIFTE_SANS", "Çifte Şans", "1X")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Analiz & Tahmin Kaydı Ekle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (matches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matches.take(5).forEach { m ->
                            val title = "${m.homeTeamName} - ${m.awayTeamName}"
                            FilterChip(
                                selected = matchTitle == title,
                                onClick = {
                                    matchTitle = title
                                    league = m.league
                                },
                                label = { Text("${m.homeTeamName.take(3).uppercase()}-${m.awayTeamName.take(3).uppercase()}") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = matchTitle,
                    onValueChange = { matchTitle = it },
                    label = { Text("Maç (Örn: Galatasaray - Fenerbahçe)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = league,
                    onValueChange = { league = it },
                    label = { Text("Lig") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    marketPresets.forEachIndexed { idx, (_, _, outKey) ->
                        FilterChip(
                            selected = selectedPresetIdx == idx,
                            onClick = { selectedPresetIdx = idx },
                            label = { Text(outKey) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = oddsText,
                        onValueChange = { oddsText = it },
                        label = { Text("Oran") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = probText,
                        onValueChange = { probText = it },
                        label = { Text("Model %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        PredictionResultStatus.PENDING to "Bekliyor",
                        PredictionResultStatus.WON to "Kazandı",
                        PredictionResultStatus.LOST to "Kaybetti",
                        PredictionResultStatus.VOID to "İade"
                    ).forEach { (statusKey, label) ->
                        FilterChip(
                            selected = resultStatus == statusKey,
                            onClick = { resultStatus = statusKey },
                            label = { Text(label) }
                        )
                    }
                }

                if (resultStatus != PredictionResultStatus.PENDING) {
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it },
                        label = { Text("Skor (Opsiyonel, örn: 2-1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val preset = marketPresets[selectedPresetIdx]
            val parsedOdds = oddsText.replace(',', '.').toDoubleOrNull() ?: 1.85
            val parsedProb = probText.replace(',', '.').toDoubleOrNull() ?: 55.0
            Button(
                onClick = {
                    onSave(
                        matchTitle.ifBlank { "Özel Maç Analizi" },
                        league.ifBlank { "Diğer" },
                        preset.first,
                        preset.second,
                        preset.third,
                        parsedOdds,
                        parsedProb,
                        resultStatus,
                        scoreText
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("İptal")
            }
        }
    )
}
