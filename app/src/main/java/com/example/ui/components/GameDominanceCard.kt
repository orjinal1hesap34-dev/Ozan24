package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.MatchStatisticsEntity
import com.example.domain.analytics.DominanceMetricBreakdown
import com.example.domain.analytics.DominantSide
import com.example.domain.analytics.GameDominanceCalculator

@Composable
fun GameDominanceCard(
    stats: MatchStatisticsEntity?,
    homeName: String,
    awayName: String,
    isLive: Boolean,
    isSyncing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    testTagName: String = "game_dominance_card",
    modifier: Modifier = Modifier
) {
    val result = remember(stats) { GameDominanceCalculator.calculate(stats) }

    val homeColor = MaterialTheme.colorScheme.primary
    val awayColor = MaterialTheme.colorScheme.secondary
    val neutralTrackColor = MaterialTheme.colorScheme.surfaceVariant
    val seamColor = MaterialTheme.colorScheme.surface
    val centerTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)

    val verdictBg = when (result.dominantSide) {
        DominantSide.HOME -> MaterialTheme.colorScheme.primaryContainer
        DominantSide.AWAY -> MaterialTheme.colorScheme.secondaryContainer
        DominantSide.BALANCED -> MaterialTheme.colorScheme.tertiaryContainer
        DominantSide.UNAVAILABLE -> MaterialTheme.colorScheme.surfaceVariant
    }
    val verdictFg = when (result.dominantSide) {
        DominantSide.HOME -> MaterialTheme.colorScheme.primary
        DominantSide.AWAY -> MaterialTheme.colorScheme.secondary
        DominantSide.BALANCED -> MaterialTheme.colorScheme.tertiary
        DominantSide.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName)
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
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Oyun üstünlüğü göstergesi",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(16.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Oyun Üstünlüğü",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLive) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                        Text(
                                            text = "CANLI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Topa sahip olma, şut & isabetli şut",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = verdictBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = result.verdictLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = verdictFg,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!result.hasData) {
                if (isSyncing) {
                    val shimmerBrush = rememberShimmerBrush()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 14.dp, brush = shimmerBrush)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.75f), height = 12.dp, brush = shimmerBrush)
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Bu maç için API-Football üzerinden topa sahip olma, şut veya isabetli şut verisi henüz sağlanmadı.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onRefresh != null) {
                                TextButton(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .minimumInteractiveComponentSize()
                                        .testTag("${testTagName}_refresh")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "İstatistikleri yenile",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "İstatistikleri Güncelle",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val animatedHomeShare by animateFloatAsState(
                    targetValue = result.homeFraction,
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    label = "dominance_main_bar"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = homeName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "%${result.homeDominancePct}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = homeColor,
                            modifier = Modifier.testTag("${testTagName}_home_pct")
                        )
                    }

                    Text(
                        text = "Baskı Endeksi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = awayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "%${result.awayDominancePct}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = awayColor,
                            modifier = Modifier.testTag("${testTagName}_away_pct")
                        )
                    }
                }

                SplitDominanceProgressBar(
                    homeFraction = animatedHomeShare,
                    hasData = true,
                    homeColor = homeColor,
                    awayColor = awayColor,
                    neutralColor = neutralTrackColor,
                    seamColor = seamColor,
                    centerTickColor = centerTickColor,
                    barHeight = 14.dp,
                    description = "Oyun üstünlüğü çubuk grafiği: $homeName %${result.homeDominancePct}, $awayName %${result.awayDominancePct}",
                    modifier = Modifier.testTag("${testTagName}_main_bar")
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DominanceMetricRow(
                        metric = result.possession,
                        homeColor = homeColor,
                        awayColor = awayColor,
                        neutralColor = neutralTrackColor,
                        seamColor = seamColor,
                        centerTickColor = centerTickColor
                    )
                    DominanceMetricRow(
                        metric = result.totalShots,
                        homeColor = homeColor,
                        awayColor = awayColor,
                        neutralColor = neutralTrackColor,
                        seamColor = seamColor,
                        centerTickColor = centerTickColor
                    )
                    DominanceMetricRow(
                        metric = result.shotsOnTarget,
                        homeColor = homeColor,
                        awayColor = awayColor,
                        neutralColor = neutralTrackColor,
                        seamColor = seamColor,
                        centerTickColor = centerTickColor
                    )
                }

                Text(
                    text = result.subtitleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DominanceMetricRow(
    metric: DominanceMetricBreakdown,
    homeColor: Color,
    awayColor: Color,
    neutralColor: Color,
    seamColor: Color,
    centerTickColor: Color
) {
    val animatedShare by animateFloatAsState(
        targetValue = metric.homeShare,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "metric_${metric.key}_bar"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dominance_metric_${metric.key}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metric.homeDisplay,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (metric.hasMetricData) homeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${metric.label} (%${metric.weightPct})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = metric.awayDisplay,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (metric.hasMetricData) awayColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SplitDominanceProgressBar(
            homeFraction = animatedShare,
            hasData = metric.hasMetricData,
            homeColor = homeColor,
            awayColor = awayColor,
            neutralColor = neutralColor,
            seamColor = seamColor,
            centerTickColor = centerTickColor,
            barHeight = 6.dp,
            description = "${metric.label}: Ev ${metric.homeDisplay}, Deplasman ${metric.awayDisplay}"
        )
    }
}

@Composable
private fun SplitDominanceProgressBar(
    homeFraction: Float,
    hasData: Boolean,
    homeColor: Color,
    awayColor: Color,
    neutralColor: Color,
    seamColor: Color,
    centerTickColor: Color,
    barHeight: Dp,
    description: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(999.dp))
            .semantics { contentDescription = description }
    ) {
        val width = size.width
        val height = size.height
        val radius = CornerRadius(height / 2f, height / 2f)

        if (!hasData || width <= 0f) {
            drawRoundRect(
                color = neutralColor,
                topLeft = Offset.Zero,
                size = Size(width, height),
                cornerRadius = radius
            )
            return@Canvas
        }

        // Base fill for away side
        drawRoundRect(
            color = awayColor,
            topLeft = Offset.Zero,
            size = Size(width, height),
            cornerRadius = radius
        )

        val splitX = (width * homeFraction.coerceIn(0f, 1f)).coerceIn(0f, width)
        if (splitX > 0f) {
            drawRect(
                color = homeColor,
                topLeft = Offset.Zero,
                size = Size(splitX, height)
            )
        }

        // Subtle seam separating home vs away bar segments when both are visible
        if (splitX > 2.dp.toPx() && splitX < width - 2.dp.toPx()) {
            val seamWidth = 2.dp.toPx()
            drawRect(
                color = seamColor,
                topLeft = Offset(splitX - seamWidth / 2f, 0f),
                size = Size(seamWidth, height)
            )
        }

        // Subtle 50% midfield marker tick
        val midX = width / 2f
        val tickWidth = 1.dp.toPx()
        drawRect(
            color = centerTickColor,
            topLeft = Offset(midX - tickWidth / 2f, 0f),
            size = Size(tickWidth, height)
        )
    }
}
