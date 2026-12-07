package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.analytics.HeadToHeadComparisonSnapshot
import com.example.domain.analytics.SideBySideMetric
import com.example.domain.analytics.StatsCompareCategory
import java.util.Locale

@Composable
fun H2HSummaryDistributionCard(
    snapshot: HeadToHeadComparisonSnapshot,
    modifier: Modifier = Modifier
) {
    val summary = snapshot.h2hSummary
    val home = snapshot.homeTeam
    val away = snapshot.awayTeam
    val homeColor = MaterialTheme.colorScheme.primary
    val drawColor = MaterialTheme.colorScheme.tertiary
    val awayColor = MaterialTheme.colorScheme.secondary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("h2h_summary_distribution_card"),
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
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "H2H kazanma dağılımı",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "H2H Rekabet Özeti (${summary.totalMatches} Maç)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (summary.totalMatches > 0) {
                    Text(
                        text = "Ort. ${formatMetricVal(summary.avgTotalGoals, "")} Gol",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (summary.totalMatches == 0) {
                Text(
                    text = "Seçilen iki takım arasında kayıtlı doğrudan H2H karşılaşması bulunmuyor; aşağıdaki sezon istatistikleri ve gol trendi grafikleri takım profillerine göre karşılaştırılmaktadır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val total = summary.totalMatches.toFloat().coerceAtLeast(1f)
                val hFrac by animateFloatAsState(
                    targetValue = summary.homeWins / total,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "h2h_home_frac"
                )
                val dFrac by animateFloatAsState(
                    targetValue = summary.draws / total,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "h2h_draw_frac"
                )
                val aFrac by animateFloatAsState(
                    targetValue = summary.awayWins / total,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "h2h_away_frac"
                )

                // Material 3 Segmented Distribution Bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    val w = size.width
                    val h = size.height
                    val hw = w * hFrac
                    val dw = w * dFrac
                    val aw = w * aFrac
                    if (hw > 0f) {
                        drawRect(color = homeColor, topLeft = Offset.Zero, size = Size(hw, h))
                    }
                    if (dw > 0f) {
                        drawRect(color = drawColor, topLeft = Offset(hw, 0f), size = Size(dw, h))
                    }
                    if (aw > 0f) {
                        drawRect(color = awayColor, topLeft = Offset(hw + dw, 0f), size = Size(aw, h))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LegendCountBadge(
                        label = "${home.shortName}: ${summary.homeWins}G",
                        color = homeColor
                    )
                    LegendCountBadge(
                        label = "Berabere: ${summary.draws}B",
                        color = drawColor
                    )
                    LegendCountBadge(
                        label = "${away.shortName}: ${summary.awayWins}G",
                        color = awayColor
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    H2HKpiPill(
                        label = "H2H Gol",
                        value = "${summary.homeGoalsTotal} - ${summary.awayGoalsTotal}",
                        modifier = Modifier.weight(1f)
                    )
                    val overPct = ((summary.over25Count * 100.0) / summary.totalMatches).toInt()
                    H2HKpiPill(
                        label = "2.5 Üst",
                        value = "%$overPct (${summary.over25Count}/${summary.totalMatches})",
                        modifier = Modifier.weight(1f)
                    )
                    val bttsPct = ((summary.bttsCount * 100.0) / summary.totalMatches).toInt()
                    H2HKpiPill(
                        label = "KG Var",
                        value = "%$bttsPct (${summary.bttsCount}/${summary.totalMatches})",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun SideBySideStatsChartCard(
    snapshot: HeadToHeadComparisonSnapshot,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(StatsCompareCategory.ALL) }
    val home = snapshot.homeTeam
    val away = snapshot.awayTeam
    val homeColor = MaterialTheme.colorScheme.primary
    val awayColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val visibleMetrics = remember(snapshot, selectedCategory) {
        if (selectedCategory == StatsCompareCategory.ALL) {
            snapshot.sideBySideMetrics
        } else {
            snapshot.sideBySideMetrics.filter { it.category == selectedCategory }
        }
    }

    // 4 normalized metrics for the Material 3 Grouped Vertical Column Chart
    val groupedChartMetrics = remember(snapshot) {
        snapshot.sideBySideMetrics.filter {
            it.id in setOf("xg_for", "goals_for", "shots_on_target", "corners")
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("h2h_side_by_side_stats_card"),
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = "Yan yana istatistik grafiği",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Yan Yana İstatistik Grafiği",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            // Side-by-Side Team Header Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamColorChip(
                    title = "${home.leagueRank}. ${home.name}",
                    subtitle = "${home.points} P • Form: ${home.formString}",
                    color = homeColor,
                    alignEnd = false,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                TeamColorChip(
                    title = "${away.leagueRank}. ${away.name}",
                    subtitle = "${away.points} P • Form: ${away.formString}",
                    color = awayColor,
                    alignEnd = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Material 3 Grouped Vertical Column Chart (Key Match Averages)
            if (groupedChartMetrics.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Temel Hücum & Tempo Sütun Karşılaştırması",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val animProgress by animateFloatAsState(
                            targetValue = 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "grouped_bars_anim"
                        )

                        // Numeric callout header aligned to bar groups
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            groupedChartMetrics.forEach { m ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${formatMetricVal(m.homeValue, "")} / ${formatMetricVal(m.awayValue, "")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .testTag("h2h_grouped_bar_canvas")
                        ) {
                            val w = size.width
                            val h = size.height
                            if (w <= 0f || h <= 0f) return@Canvas

                            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            for (i in 0..2) {
                                val gy = h * (i / 2f)
                                drawLine(
                                    color = gridColor.copy(alpha = 0.65f),
                                    start = Offset(0f, gy),
                                    end = Offset(w, gy),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dash
                                )
                            }

                            val groupCount = groupedChartMetrics.size
                            val groupWidth = w / groupCount
                            val barWidth = (groupWidth * 0.24f).coerceIn(10.dp.toPx(), 22.dp.toPx())
                            val barGap = 5.dp.toPx()
                            val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                            groupedChartMetrics.forEachIndexed { idx, metric ->
                                val centerX = groupWidth * idx + groupWidth / 2f
                                val homeFrac = (metric.homeValue / metric.maxScale).toFloat().coerceIn(0.06f, 1f) * animProgress
                                val awayFrac = (metric.awayValue / metric.maxScale).toFloat().coerceIn(0.06f, 1f) * animProgress

                                val homeBarH = h * homeFrac
                                val awayBarH = h * awayFrac

                                drawRoundRect(
                                    color = homeColor,
                                    topLeft = Offset(centerX - barGap / 2f - barWidth, h - homeBarH),
                                    size = Size(barWidth, homeBarH),
                                    cornerRadius = corner
                                )
                                drawRoundRect(
                                    color = awayColor,
                                    topLeft = Offset(centerX + barGap / 2f, h - awayBarH),
                                    size = Size(barWidth, awayBarH),
                                    cornerRadius = corner
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val shortNames = mapOf(
                                "xg_for" to "xG",
                                "goals_for" to "Gol/M",
                                "shots_on_target" to "İs. Şut",
                                "corners" to "Korner"
                            )
                            groupedChartMetrics.forEach { m ->
                                Text(
                                    text = shortNames[m.id] ?: m.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Chips for Detailed Side-by-Side Comparison Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsCompareCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("h2h_stats_cat_${cat.name}")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleMetrics.forEach { metric ->
                    ButterflyStatRow(
                        metric = metric,
                        homeColor = homeColor,
                        awayColor = awayColor
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Home Venue vs Away Venue Split Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                H2HKpiPill(
                    label = "${home.shortName} İç Saha Gol",
                    value = "${home.homeGoalsForAvg} A / ${home.homeGoalsAgainstAvg} Y",
                    modifier = Modifier.weight(1f)
                )
                H2HKpiPill(
                    label = "${away.shortName} Deplasman Gol",
                    value = "${away.awayGoalsForAvg} A / ${away.awayGoalsAgainstAvg} Y",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ButterflyStatRow(
    metric: SideBySideMetric,
    homeColor: androidx.compose.ui.graphics.Color,
    awayColor: androidx.compose.ui.graphics.Color
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val homeFrac by animateFloatAsState(
        targetValue = (metric.homeValue / metric.maxScale).toFloat().coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "metric_home_${metric.id}"
    )
    val awayFrac by animateFloatAsState(
        targetValue = (metric.awayValue / metric.maxScale).toFloat().coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "metric_away_${metric.id}"
    )

    val homeAhead = if (metric.higherIsBetter) {
        metric.homeValue > metric.awayValue + 0.01
    } else {
        metric.homeValue < metric.awayValue - 0.01
    }
    val awayAhead = if (metric.higherIsBetter) {
        metric.awayValue > metric.homeValue + 0.01
    } else {
        metric.awayValue < metric.homeValue - 0.01
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (homeAhead) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(homeColor)
                    )
                }
                Text(
                    text = formatMetricVal(metric.homeValue, metric.unitSuffix),
                    style = MaterialTheme.typography.labelMedium,
                    color = homeColor,
                    fontWeight = if (homeAhead) FontWeight.Bold else FontWeight.Medium
                )
            }
            Text(
                text = metric.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatMetricVal(metric.awayValue, metric.unitSuffix),
                    style = MaterialTheme.typography.labelMedium,
                    color = awayColor,
                    fontWeight = if (awayAhead) FontWeight.Bold else FontWeight.Medium
                )
                if (awayAhead) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(awayColor)
                    )
                }
            }
        }

        // Mirrored center-out M3 comparison bars
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val midX = size.width / 2f
            val gap = 4.dp.toPx()
            val halfW = (midX - gap).coerceAtLeast(1f)
            val h = size.height
            val cr = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            // Left (Home) track & filled bar growing left from center
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, 0f),
                size = Size(halfW, h),
                cornerRadius = cr
            )
            val homeBarW = halfW * homeFrac
            drawRoundRect(
                color = homeColor,
                topLeft = Offset(halfW - homeBarW, 0f),
                size = Size(homeBarW, h),
                cornerRadius = cr
            )

            // Right (Away) track & filled bar growing right from center
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(midX + gap, 0f),
                size = Size(halfW, h),
                cornerRadius = cr
            )
            val awayBarW = halfW * awayFrac
            drawRoundRect(
                color = awayColor,
                topLeft = Offset(midX + gap, 0f),
                size = Size(awayBarW, h),
                cornerRadius = cr
            )
        }
    }
}

@Composable
private fun TeamColorChip(
    title: String,
    subtitle: String,
    color: androidx.compose.ui.graphics.Color,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendCountBadge(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun H2HKpiPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatMetricVal(value: Double, suffix: String): String {
    val numText = if (suffix == "%") {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
    return "$numText$suffix"
}
