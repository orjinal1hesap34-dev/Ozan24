package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.domain.analytics.H2HMatchGoalPoint
import com.example.domain.analytics.HeadToHeadComparisonSnapshot
import com.example.domain.analytics.TeamGoalTrendPoint
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private enum class GoalTrendMode(val label: String) {
    RECENT_FORM("Son Maç Gol Trendi"),
    H2H_MATCHES("H2H Gol Trendi")
}

private enum class TeamGoalMetric(val label: String) {
    SCORED("Atılan Gol"),
    XG("xG Trendi"),
    CONCEDED("Yenilen Gol")
}

@Composable
fun GoalTrendsChartCard(
    snapshot: HeadToHeadComparisonSnapshot,
    modifier: Modifier = Modifier
) {
    var trendMode by remember { mutableStateOf(GoalTrendMode.RECENT_FORM) }
    var teamMetric by remember { mutableStateOf(TeamGoalMetric.SCORED) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    val home = snapshot.homeTeam
    val away = snapshot.awayTeam
    val homeColor = MaterialTheme.colorScheme.primary
    val awayColor = MaterialTheme.colorScheme.secondary
    val totalColor = MaterialTheme.colorScheme.tertiary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("h2h_goal_trends_card"),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = "Gol trendleri grafiği",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Gol & xG Trendleri",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                // Series Legend
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrendLegendDot(label = home.shortName, color = homeColor)
                    TrendLegendDot(label = away.shortName, color = awayColor)
                    if (trendMode == GoalTrendMode.H2H_MATCHES) {
                        TrendLegendDot(label = "Toplam", color = totalColor)
                    }
                }
            }

            // Mode Chips (Team Recent Trend vs H2H Match Trend)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalTrendMode.entries.forEach { mode ->
                    FilterChip(
                        selected = trendMode == mode,
                        onClick = {
                            inspectedIndex = null
                            trendMode = mode
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("goal_trend_mode_${mode.name}")
                    )
                }
            }

            if (trendMode == GoalTrendMode.RECENT_FORM) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TeamGoalMetric.entries.forEach { metric ->
                        FilterChip(
                            selected = teamMetric == metric,
                            onClick = {
                                inspectedIndex = null
                                teamMetric = metric
                            },
                            label = { Text(metric.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("goal_trend_metric_${metric.name}")
                        )
                    }
                }

                RecentTeamGoalTrendChart(
                    homeName = home.shortName,
                    awayName = away.shortName,
                    homeTrend = snapshot.homeGoalTrend,
                    awayTrend = snapshot.awayGoalTrend,
                    metric = teamMetric,
                    homeColor = homeColor,
                    awayColor = awayColor,
                    inspectedIndex = inspectedIndex,
                    onInspectIndex = { inspectedIndex = it }
                )
            } else {
                H2HMatchesGoalTrendChart(
                    homeShort = home.shortName,
                    awayShort = away.shortName,
                    h2hTrend = snapshot.h2hGoalTrend,
                    homeColor = homeColor,
                    awayColor = awayColor,
                    totalColor = totalColor,
                    inspectedIndex = inspectedIndex,
                    onInspectIndex = { inspectedIndex = it }
                )
            }
        }
    }
}

@Composable
private fun RecentTeamGoalTrendChart(
    homeName: String,
    awayName: String,
    homeTrend: List<TeamGoalTrendPoint>,
    awayTrend: List<TeamGoalTrendPoint>,
    metric: TeamGoalMetric,
    homeColor: Color,
    awayColor: Color,
    inspectedIndex: Int?,
    onInspectIndex: (Int?) -> Unit
) {
    val maxCount = max(homeTrend.size, awayTrend.size)
    if (maxCount < 2) {
        EmptyTrendBox(message = "Her iki takım için son maç gol trendi verisi yetersiz.")
        return
    }

    fun extractVal(pt: TeamGoalTrendPoint): Double = when (metric) {
        TeamGoalMetric.SCORED -> pt.goalsScored.toDouble()
        TeamGoalMetric.XG -> pt.xgFor
        TeamGoalMetric.CONCEDED -> pt.goalsConceded.toDouble()
    }

    val homeVals = homeTrend.map(::extractVal)
    val awayVals = awayTrend.map(::extractVal)
    val rawMax = (homeVals + awayVals).maxOrNull() ?: 3.0
    val yMax = max(3.0, ceil(rawMax + 0.4))

    val activeIdx = inspectedIndex?.takeIf { it in 0 until maxCount }

    val homeAvg = if (homeVals.isNotEmpty()) homeVals.average() else 0.0
    val awayAvg = if (awayVals.isNotEmpty()) awayVals.average() else 0.0

    // Inspection / Summary Strip
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeIdx != null) {
                val hp = homeTrend.getOrNull(activeIdx)
                val ap = awayTrend.getOrNull(activeIdx)
                val hText = hp?.let {
                    "$homeName vs ${it.opponentShort}: ${formatTrendVal(extractVal(it), metric)}"
                } ?: "$homeName: -"
                val aText = ap?.let {
                    "$awayName vs ${it.opponentShort}: ${formatTrendVal(extractVal(it), metric)}"
                } ?: "$awayName: -"
                Text(
                    text = "Maç #${activeIdx + 1} • $hText  |  $aText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "$homeName Ort: ${String.format(Locale.US, "%.2f", homeAvg)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = homeColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${metric.label} (Eskiden → Yeniye)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$awayName Ort: ${String.format(Locale.US, "%.2f", awayAvg)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = awayColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Y-Axis labels
        Column(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = formatAxisVal(yMax),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatAxisVal(yMax / 2.0),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.width(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .testTag("h2h_recent_goal_trend_canvas")
                    .pointerInput(maxCount) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && maxCount > 1) {
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onInspectIndex((frac * (maxCount - 1)).roundToInt().coerceIn(0, maxCount - 1))
                            }
                        }
                    }
                    .pointerInput(maxCount) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0 && maxCount > 1) {
                                val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onInspectIndex((frac * (maxCount - 1)).roundToInt().coerceIn(0, maxCount - 1))
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)
                for (i in 0..2) {
                    val y = h * (i / 2f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }

                fun mapSeries(vals: List<Double>): List<Offset> {
                    if (vals.isEmpty()) return emptyList()
                    val denom = (maxCount - 1).coerceAtLeast(1)
                    // Align latest matches to the right side if one team has fewer matches
                    val offsetIdx = maxCount - vals.size
                    return vals.mapIndexed { idx, v ->
                        val x = w * ((idx + offsetIdx).toFloat() / denom)
                        val y = h - ((v / yMax).toFloat().coerceIn(0f, 1f) * h)
                        Offset(x, y)
                    }
                }

                fun drawSplineSeries(coords: List<Offset>, color: Color, drawFill: Boolean) {
                    if (coords.isEmpty()) return
                    if (coords.size >= 2) {
                        val path = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 0 until coords.lastIndex) {
                                val p0 = coords[i]
                                val p1 = coords[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        if (drawFill) {
                            val area = Path().apply {
                                addPath(path)
                                lineTo(coords.last().x, h)
                                lineTo(coords.first().x, h)
                                close()
                            }
                            drawPath(
                                path = area,
                                brush = Brush.verticalGradient(
                                    colors = listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.01f)),
                                    startY = 0f,
                                    endY = h
                                )
                            )
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    coords.forEach { pt ->
                        drawCircle(color = surfaceColor, radius = 4.2.dp.toPx(), center = pt)
                        drawCircle(color = color, radius = 2.9.dp.toPx(), center = pt)
                    }
                }

                val homeCoords = mapSeries(homeVals)
                val awayCoords = mapSeries(awayVals)
                drawSplineSeries(awayCoords, awayColor, drawFill = false)
                drawSplineSeries(homeCoords, homeColor, drawFill = true)

                if (activeIdx != null && maxCount > 1) {
                    val cx = w * (activeIdx.toFloat() / (maxCount - 1))
                    drawLine(
                        color = crosshairColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, end = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        for (i in 0 until maxCount) {
            Text(
                text = "M${i + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = if (activeIdx == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (activeIdx == i) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun H2HMatchesGoalTrendChart(
    homeShort: String,
    awayShort: String,
    h2hTrend: List<H2HMatchGoalPoint>,
    homeColor: Color,
    awayColor: Color,
    totalColor: Color,
    inspectedIndex: Int?,
    onInspectIndex: (Int?) -> Unit
) {
    if (h2hTrend.isEmpty()) {
        EmptyTrendBox(message = "Bu iki takım arasında geçmiş H2H gol kaydı bulunamadı.")
        return
    }

    val rawMax = max(
        h2hTrend.maxOfOrNull { it.totalGoals } ?: 4,
        h2hTrend.maxOfOrNull { max(it.homeTeamGoals, it.awayTeamGoals) } ?: 3
    ).toDouble()
    val yMax = max(4.0, ceil(rawMax + 0.5))
    val activeIdx = inspectedIndex?.takeIf { it in h2hTrend.indices } ?: h2hTrend.lastIndex
    val activeMatch = h2hTrend[activeIdx]

    val animFrac by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "h2h_goals_bar_anim"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeMatch.matchDate} • $homeShort ${activeMatch.homeTeamGoals} - ${activeMatch.awayTeamGoals} $awayShort",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Toplam ${activeMatch.totalGoals} Gol • xG ${activeMatch.totalXg}",
                style = MaterialTheme.typography.labelSmall,
                color = totalColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(30.dp)
                .fillMaxHeight()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            Text(text = formatAxisVal(yMax), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = formatAxisVal(yMax / 2.0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.width(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    .testTag("h2h_match_goal_trend_canvas")
                    .pointerInput(h2hTrend) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && h2hTrend.isNotEmpty()) {
                                val slotW = size.width.toFloat() / h2hTrend.size
                                val idx = (offset.x / slotW).toInt().coerceIn(0, h2hTrend.lastIndex)
                                onInspectIndex(idx)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)
                for (i in 0..2) {
                    val y = h * (i / 2f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }

                val slotW = w / h2hTrend.size
                val barW = (slotW * 0.24f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                val gap = 3.dp.toPx()
                val cr = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val totalPoints = mutableListOf<Offset>()

                h2hTrend.forEachIndexed { idx, pt ->
                    val cx = slotW * idx + slotW / 2f
                    val homeH = h * ((pt.homeTeamGoals / yMax).toFloat().coerceIn(0.03f, 1f)) * animFrac
                    val awayH = h * ((pt.awayTeamGoals / yMax).toFloat().coerceIn(0.03f, 1f)) * animFrac

                    drawRoundRect(
                        color = homeColor,
                        topLeft = Offset(cx - gap / 2f - barW, h - homeH),
                        size = Size(barW, homeH),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = awayColor,
                        topLeft = Offset(cx + gap / 2f, h - awayH),
                        size = Size(barW, awayH),
                        cornerRadius = cr
                    )

                    val totalY = h - ((pt.totalGoals / yMax).toFloat().coerceIn(0f, 1f) * h)
                    totalPoints.add(Offset(cx, totalY))
                }

                if (totalPoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(totalPoints.first().x, totalPoints.first().y)
                        for (i in 0 until totalPoints.lastIndex) {
                            val p0 = totalPoints[i]
                            val p1 = totalPoints[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = totalColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                totalPoints.forEachIndexed { idx, pt ->
                    val isSelected = idx == activeIdx
                    drawCircle(color = surfaceColor, radius = if (isSelected) 5.5.dp.toPx() else 3.8.dp.toPx(), center = pt)
                    drawCircle(color = totalColor, radius = if (isSelected) 3.8.dp.toPx() else 2.5.dp.toPx(), center = pt)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, end = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        h2hTrend.forEachIndexed { idx, pt ->
            Text(
                text = pt.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (idx == activeIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TrendLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyTrendBox(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatTrendVal(value: Double, metric: TeamGoalMetric): String {
    return if (metric == TeamGoalMetric.XG) {
        String.format(Locale.US, "%.2f xG", value)
    } else {
        "${value.toInt()} Gol"
    }
}

private fun formatAxisVal(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
}
