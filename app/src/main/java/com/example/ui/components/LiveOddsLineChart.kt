package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.OddsHistoryEntity
import com.example.domain.analytics.BookmakerOddsSeries
import com.example.domain.analytics.MonotoneSplineSolver
import com.example.domain.analytics.OddsChartProcessor
import com.example.domain.analytics.OddsPoint
import com.example.domain.analytics.OddsTimeWindow
import com.example.ui.theme.PrimaryMarketAccent
import com.example.ui.theme.SecondaryMarketAccent
import com.example.ui.theme.TertiaryMarketAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun LiveOddsMovementChartCard(
    history: List<OddsHistoryEntity>,
    selectedOutcome: String,
    onSelectOutcome: (String) -> Unit,
    modifier: Modifier = Modifier,
    matchTitle: String? = null,
    isLiveMatch: Boolean = true,
    kickoffEpochMillis: Long? = null,
    matchMinute: Int = 0,
    defaultTimeWindow: OddsTimeWindow = if (isLiveMatch) OddsTimeWindow.SINCE_KICKOFF else OddsTimeWindow.ALL,
    outcomeOptions: List<String> = listOf("1", "X", "2", "2.5 Üst", "KG Var"),
    chartHeightDp: Int = 196
) {
    val availableBookmakers = remember(history, selectedOutcome) {
        history.filter { it.outcomeKey == selectedOutcome }
            .map { it.bookmaker }
            .distinct()
            .ifEmpty { history.map { it.bookmaker }.distinct() }
    }
    var selectedWindow by remember(matchTitle, defaultTimeWindow) { mutableStateOf(defaultTimeWindow) }
    var visibleBookmakers by remember(availableBookmakers) { mutableStateOf(availableBookmakers.toSet()) }
    var selectedTimelineIndex by remember { mutableStateOf<Int?>(null) }

    val snapshot = remember(history, selectedOutcome, visibleBookmakers, selectedWindow, kickoffEpochMillis) {
        OddsChartProcessor.buildSnapshot(
            history = history,
            outcomeKey = selectedOutcome,
            visibleBookmakers = visibleBookmakers,
            timeWindow = selectedWindow,
            kickoffEpochMillis = kickoffEpochMillis
        )
    }

    val timeline = snapshot.timelineMillis
    val activeScrubIdx = selectedTimelineIndex?.takeIf { it in timeline.indices }
    val activeTimestamp = activeScrubIdx?.let { timeline[it] }

    val pulseTransition = rememberInfiniteTransition(label = "chart_live_pulse")
    val liveRingScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_scale"
    )
    val liveRingAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_odds_line_chart_card"),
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
            // Header row: title + live stream pill + time-window selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = "Canlı oran çizgi grafiği",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Oran Değişim Grafiği ($selectedOutcome)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!matchTitle.isNullOrBlank()) {
                        Text(
                            text = matchTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LiveStreamIndicatorPill(
                    isLive = isLiveMatch,
                    pointCount = timeline.size,
                    matchMinute = matchMinute,
                    alphaAnim = if (isLiveMatch) (1f - liveRingAlpha * 0.5f) else 1f
                )
            }

            // Outcome selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                outcomeOptions.forEach { key ->
                    FilterChip(
                        selected = selectedOutcome == key,
                        onClick = {
                            selectedTimelineIndex = null
                            onSelectOutcome(key)
                        },
                        label = {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selectedOutcome == key) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chart_outcome_chip_$key")
                    )
                }
            }

            // Time-window pills & interactive bookmaker series legend toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    availableBookmakers.forEach { bookie ->
                        val active = bookie in visibleBookmakers
                        val accent = bookmakerAccentColor(bookie, MaterialTheme.colorScheme.primary)
                        val latestOdd = snapshot.seriesByBookmaker[bookie]?.latestOdds
                        Surface(
                            onClick = {
                                val next = if (active && visibleBookmakers.size > 1) {
                                    visibleBookmakers - bookie
                                } else {
                                    visibleBookmakers + bookie
                                }
                                visibleBookmakers = next
                            },
                            color = if (active) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chart_series_toggle_$bookie")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                )
                                Text(
                                    text = if (latestOdd != null && active) "$bookie ${formatOdd(latestOdd)}" else bookie,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            // Time window selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zaman:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OddsTimeWindow.entries.forEach { window ->
                    FilterChip(
                        selected = selectedWindow == window,
                        onClick = {
                            selectedTimelineIndex = null
                            selectedWindow = window
                        },
                        label = {
                            Text(window.label, style = MaterialTheme.typography.labelSmall)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chart_window_${window.name}")
                    )
                }
                if (activeScrubIdx != null) {
                    Surface(
                        onClick = { selectedTimelineIndex = null },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chart_reset_scrub_button")
                    ) {
                        Text(
                            text = "Canlıya Dön",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Interactive Tooltip / Current Summary Strip
            if (timeline.size >= 2 && snapshot.seriesByBookmaker.isNotEmpty()) {
                OddsInspectionBanner(
                    seriesMap = snapshot.seriesByBookmaker,
                    inspectTimestamp = activeTimestamp,
                    kickoffEpochMillis = kickoffEpochMillis,
                    isScrubbing = activeTimestamp != null
                )

                val minTime = timeline.first()
                val maxTime = timeline.last()
                val timeSpanMs = (maxTime - minTime).coerceAtLeast(1L)
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                val surfaceCardColor = MaterialTheme.colorScheme.surface
                val fallbackAccent = MaterialTheme.colorScheme.primary
                val bgTint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)

                val yTop = snapshot.domainMax
                val yMid = (snapshot.domainMin + snapshot.domainMax) / 2.0
                val yBottom = snapshot.domainMin
                val yRange = (yTop - yBottom).coerceAtLeast(0.08)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Y-Axis Numeric Labels
                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = formatOdd(yTop),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatOdd(yMid),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatOdd(yBottom),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    // Interactive Smooth Line Canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgTint)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .testTag("live_odds_line_canvas")
                                .pointerInput(timeline) {
                                    detectTapGestures { offset ->
                                        if (size.width > 0 && timeline.isNotEmpty()) {
                                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedTimelineIndex = OddsChartProcessor.findNearestTimelineIndex(timeline, frac)
                                        }
                                    }
                                }
                                .pointerInput(timeline) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        if (size.width > 0 && timeline.isNotEmpty()) {
                                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            selectedTimelineIndex = OddsChartProcessor.findNearestTimelineIndex(timeline, frac)
                                        }
                                    }
                                }
                        ) {
                            val w = size.width
                            val h = size.height
                            if (w <= 0f || h <= 0f) return@Canvas

                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            // Horizontal gridlines (0%, 50%, 100%)
                            for (step in 0..2) {
                                val y = h * (step / 2f)
                                drawLine(
                                    color = gridColor.copy(alpha = 0.7f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }

                            // Vertical Kickoff (0' • Başlangıç) reference marker if kickoff falls inside charted span
                            snapshot.kickoffMarkerFraction?.let { kFrac ->
                                val kX = kFrac * w
                                drawLine(
                                    color = fallbackAccent.copy(alpha = 0.55f),
                                    start = Offset(kX, 0f),
                                    end = Offset(kX, h),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                                )
                                drawCircle(
                                    color = fallbackAccent,
                                    radius = 3.2.dp.toPx(),
                                    center = Offset(kX, 4.dp.toPx())
                                )
                            }

                            fun toOffset(pt: OddsPoint): Offset {
                                val xFrac = ((pt.timestampMillis - minTime).toDouble() / timeSpanMs.toDouble())
                                    .toFloat()
                                    .coerceIn(0f, 1f)
                                val yFrac = ((pt.odds - yBottom) / yRange)
                                    .toFloat()
                                    .coerceIn(0f, 1f)
                                return Offset(x = xFrac * w, y = h - (yFrac * h))
                            }

                            val orderedBookies = snapshot.seriesByBookmaker.keys.toList()
                            val primarySeriesKey = orderedBookies.firstOrNull()
                            // Horizontal opening-odd reference line for primary series
                            primarySeriesKey?.let { key ->
                                snapshot.seriesByBookmaker[key]?.openingOdds?.let { openOdd ->
                                    val openYFrac = ((openOdd - yBottom) / yRange).toFloat().coerceIn(0f, 1f)
                                    val openY = h - (openYFrac * h)
                                    drawLine(
                                        color = bookmakerAccentColor(key, fallbackAccent).copy(alpha = 0.35f),
                                        start = Offset(0f, openY),
                                        end = Offset(w, openY),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                                    )
                                }
                            }
                            orderedBookies.forEach { bookie ->
                                val series = snapshot.seriesByBookmaker[bookie] ?: return@forEach
                                val accent = bookmakerAccentColor(bookie, fallbackAccent)
                                val coords = series.points.map(::toOffset)
                                if (coords.isEmpty()) return@forEach

                                if (coords.size >= 2) {
                                    val linePath = buildSmoothCurvePath(coords)
                                    // Subtle gradient fill for the primary or sole visible series
                                    if (bookie == primarySeriesKey || snapshot.seriesByBookmaker.size == 1) {
                                        val fillPath = Path().apply {
                                            addPath(linePath)
                                            lineTo(coords.last().x, h)
                                            lineTo(coords.first().x, h)
                                            close()
                                        }
                                        drawPath(
                                            path = fillPath,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    accent.copy(alpha = 0.24f),
                                                    accent.copy(alpha = 0.01f)
                                                ),
                                                startY = 0f,
                                                endY = h
                                            )
                                        )
                                    }

                                    drawPath(
                                        path = linePath,
                                        color = accent,
                                        style = Stroke(
                                            width = 2.6.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                // Draw sample vertices
                                coords.forEachIndexed { idx, pt ->
                                    val isLast = idx == coords.lastIndex
                                    if (isLast && isLiveMatch && activeTimestamp == null) {
                                        drawCircle(
                                            color = accent.copy(alpha = liveRingAlpha),
                                            radius = (4.5.dp.toPx()) * liveRingScale,
                                            center = pt
                                        )
                                    }
                                    drawCircle(
                                        color = surfaceCardColor,
                                        radius = if (isLast) 4.5.dp.toPx() else 2.8.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = accent,
                                        radius = if (isLast) 3.2.dp.toPx() else 1.9.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }

                            // Active Crosshair & Scrubber Markers
                            if (activeTimestamp != null) {
                                val scrubX = (((activeTimestamp - minTime).toDouble() / timeSpanMs.toDouble())
                                    .toFloat()
                                    .coerceIn(0f, 1f)) * w

                                drawLine(
                                    color = crosshairColor,
                                    start = Offset(scrubX, 0f),
                                    end = Offset(scrubX, h),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                )

                                orderedBookies.forEach { bookie ->
                                    val series = snapshot.seriesByBookmaker[bookie] ?: return@forEach
                                    val idx = OddsChartProcessor.findNearestPointIndex(series.points, activeTimestamp)
                                    if (idx >= 0) {
                                        val pt = toOffset(series.points[idx])
                                        val accent = bookmakerAccentColor(bookie, fallbackAccent)
                                        drawCircle(
                                            color = accent,
                                            radius = 6.dp.toPx(),
                                            center = pt
                                        )
                                        drawCircle(
                                            color = surfaceCardColor,
                                            radius = 2.6.dp.toPx(),
                                            center = pt
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // X-Axis Time & Elapsed Minute Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val useSeconds = timeSpanMs < 5 * 60_000L
                    val midTime = (minTime + maxTime) / 2L
                    val minElapsed = OddsChartProcessor.formatMatchElapsedTag(minTime, kickoffEpochMillis)
                    val midElapsed = OddsChartProcessor.formatMatchElapsedTag(midTime, kickoffEpochMillis)
                    val maxElapsed = OddsChartProcessor.formatMatchElapsedTag(maxTime, kickoffEpochMillis)
                    Text(
                        text = buildAxisLabel(formatChartTime(minTime, useSeconds), minElapsed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (snapshot.kickoffMarkerFraction != null && snapshot.kickoffReferenceMillis != null) {
                            "0' Başlangıç (${formatChartTime(snapshot.kickoffReferenceMillis, false)})"
                        } else {
                            buildAxisLabel(formatChartTime(midTime, useSeconds), midElapsed)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (snapshot.kickoffMarkerFraction != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (snapshot.kickoffMarkerFraction != null) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Text(
                        text = if (isLiveMatch) {
                            val tag = if (matchMinute > 0) "${matchMinute}'" else maxElapsed
                            if (tag.isNotBlank()) "${formatChartTime(maxTime, useSeconds)} ($tag)" else "${formatChartTime(maxTime, useSeconds)} (Anlık)"
                        } else {
                            buildAxisLabel(formatChartTime(maxTime, useSeconds), maxElapsed)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLiveMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isLiveMatch) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Text(
                    text = if (snapshot.kickoffMarkerFraction != null) {
                        "Monoton eğri & başlama çizgisi (0'): Grafik üzerinde dokunarak veya kaydırarak oran değişimlerini inceleyin."
                    } else {
                        "Monoton eğri: Grafik üzerinde dokunarak veya kaydırarak zaman içindeki oran adımlarını inceleyebilirsiniz."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (timeline.size == 1 && snapshot.seriesByBookmaker.isNotEmpty()) {
                val singleSeries = snapshot.seriesByBookmaker.values.first()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "İlk Oran Kaydı (${singleSeries.bookmaker})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = formatOdd(singleSeries.latestOdds),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Kayıt Zamanı: ${formatChartTime(timeline.first(), withSeconds = true)} • İkinci canlı oran güncellemesi geldiğinde çizgi grafiği otomatik çizilecektir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Friendly empty state per Design Guidelines
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Bu market için zaman serisi verisi toplanıyor",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Canlı oran akışı veya manuel güncelleme geldikçe çizgi grafiği otomatik çizilecektir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveStreamIndicatorPill(
    isLive: Boolean,
    pointCount: Int,
    matchMinute: Int = 0,
    alphaAnim: Float
) {
    Surface(
        color = if (isLive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alphaAnim)
                    .clip(CircleShape)
                    .background(if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
            )
            val minuteText = if (isLive && matchMinute > 0) "${matchMinute}' • " else ""
            Text(
                text = if (isLive) "CANLI • ${minuteText}$pointCount nokta" else "$pointCount nokta",
                style = MaterialTheme.typography.labelSmall,
                color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OddsInspectionBanner(
    seriesMap: Map<String, BookmakerOddsSeries>,
    inspectTimestamp: Long?,
    kickoffEpochMillis: Long?,
    isScrubbing: Boolean
) {
    val timeLabel = inspectTimestamp?.let { formatChartTime(it, withSeconds = true) }
    val elapsedTag = inspectTimestamp?.let {
        OddsChartProcessor.formatMatchElapsedTag(it, kickoffEpochMillis)
    }.orEmpty()
    Surface(
        color = if (isScrubbing) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_inspection_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val titleText = if (isScrubbing && timeLabel != null) {
                    if (elapsedTag.isNotBlank()) "Seçili Zaman: $timeLabel ($elapsedTag)" else "Seçili Zaman: $timeLabel"
                } else {
                    "Açılış → Güncel Değişim (%Δ)"
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isScrubbing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                seriesMap.values.forEach { series ->
                    val accent = bookmakerAccentColor(series.bookmaker)
                    val displayOdd = if (inspectTimestamp != null) {
                        val idx = OddsChartProcessor.findNearestPointIndex(series.points, inspectTimestamp)
                        if (idx >= 0) series.points[idx].odds else series.latestOdds
                    } else {
                        series.latestOdds
                    }
                    val delta = displayOdd - series.openingOdds
                    val deltaPct = if (series.openingOdds > 0.01) {
                        ((displayOdd - series.openingOdds) / series.openingOdds) * 100.0
                    } else {
                        0.0
                    }
                    val deltaSign = if (delta > 0.004) "+" else ""
                    val deltaText = String.format(Locale.US, "%s%.2f / %s%.1f%%", deltaSign, delta, deltaSign, deltaPct)
                    val deltaColor = when {
                        delta < -0.009 -> MaterialTheme.colorScheme.error
                        delta > 0.009 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = "${series.bookmaker}: ${formatOdd(displayOdd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "($deltaText)",
                            style = MaterialTheme.typography.labelSmall,
                            color = deltaColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

private fun buildSmoothCurvePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    val xs = FloatArray(points.size) { points[it].x }
    val ys = FloatArray(points.size) { points[it].y }
    val segments = MonotoneSplineSolver.computeSegments(xs, ys)
    segments.forEach { seg ->
        path.cubicTo(
            seg.cx1, seg.cy1,
            seg.cx2, seg.cy2,
            seg.x1, seg.y1
        )
    }
    return path
}

private fun buildAxisLabel(clockText: String, elapsedTag: String): String {
    return if (elapsedTag.isNotBlank()) "$clockText ($elapsedTag)" else clockText
}

private fun bookmakerAccentColor(
    bookmaker: String,
    fallback: Color = PrimaryMarketAccent
): Color {
    val normalized = bookmaker.trim().lowercase(Locale.ROOT)
    return when {
        normalized.contains("bet365") || normalized.contains("pinnacle") -> PrimaryMarketAccent
        normalized.contains("1xbet") || normalized.contains("unibet") -> SecondaryMarketAccent
        normalized.contains("bwin") || normalized.contains("betway") -> TertiaryMarketAccent
        else -> when (abs(normalized.hashCode()) % 3) {
            0 -> PrimaryMarketAccent
            1 -> SecondaryMarketAccent
            else -> if (fallback != Color.Unspecified) TertiaryMarketAccent else TertiaryMarketAccent
        }
    }
}

private fun formatChartTime(millis: Long, withSeconds: Boolean): String {
    val pattern = if (withSeconds) "HH:mm:ss" else "HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}
