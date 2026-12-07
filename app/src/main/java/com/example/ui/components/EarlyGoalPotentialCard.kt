package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.analytics.EarlyGoalPotentialResult
import com.example.domain.analytics.EarlyGoalTempoLevel
import com.example.domain.analytics.TeamEarlyGoalProfile
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EarlyGoalPotentialBadgeChip(
    result: EarlyGoalPotentialResult,
    modifier: Modifier = Modifier
) {
    if (!result.showAlertWarning) return

    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("early_goal_badge_chip")
            .semantics {
                contentDescription = "Erken Gol Potansiyeli uyarısı: İlk 15 dakika gol olasılığı yüzde ${result.earlyGoalProbabilityPct.roundToInt()}"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Erken Gol Potansiyeli • Yüksek Tempo (0-15')",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.tertiary,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "%${result.earlyGoalProbabilityPct.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun EarlyGoalPotentialCard(
    result: EarlyGoalPotentialResult,
    homeName: String,
    awayName: String,
    isSyncing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    testTagName: String = "early_goal_potential_card",
    modifier: Modifier = Modifier
) {
    val accentColor = when (result.tempoLevel) {
        EarlyGoalTempoLevel.HIGH -> MaterialTheme.colorScheme.tertiary
        EarlyGoalTempoLevel.MODERATE -> MaterialTheme.colorScheme.secondary
        EarlyGoalTempoLevel.LOW -> MaterialTheme.colorScheme.primary
        EarlyGoalTempoLevel.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor = when (result.tempoLevel) {
        EarlyGoalTempoLevel.HIGH -> MaterialTheme.colorScheme.tertiaryContainer
        EarlyGoalTempoLevel.MODERATE -> MaterialTheme.colorScheme.secondaryContainer
        EarlyGoalTempoLevel.LOW -> MaterialTheme.colorScheme.primaryContainer
        EarlyGoalTempoLevel.UNAVAILABLE -> MaterialTheme.colorScheme.surfaceVariant
    }
    val pillText = when {
        result.showAlertWarning -> "ERKEN GOL UYARISI"
        result.tempoLevel == EarlyGoalTempoLevel.HIGH -> "YÜKSEK BAŞLANGIÇ"
        result.tempoLevel == EarlyGoalTempoLevel.MODERATE -> "ORTA TEMPO"
        result.tempoLevel == EarlyGoalTempoLevel.LOW -> "DÜŞÜK TEMPO"
        else -> "VERİ BEKLENİYOR"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (result.showAlertWarning) accentColor.copy(alpha = 0.65f)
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
                        color = containerColor.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = if (result.showAlertWarning) Icons.Default.WarningAmber else Icons.Default.Timer,
                            contentDescription = "İlk 15 dakika gol temposu indikatörü",
                            tint = accentColor,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(17.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "İlk 15 Dk Tempo & Erken Gol",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "0-15 dk gol atma ve yeme istatistiği",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (!result.hasData) {
                if (isSyncing) {
                    val brush = rememberShimmerBrush()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 12.dp, brush = brush)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.72f), height = 12.dp, brush = brush)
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
                                text = result.explanation,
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
                                        contentDescription = "Takım istatistiklerini çek",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "0-15 Dk Verilerini Çek",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (result.showAlertWarning) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagName}_warning_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Erken Gol Potansiyeli Uyarısı: Maç başı temposu yüksek (${result.homeProfile.teamName} & ${result.awayProfile.teamName})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                val animatedFraction by animateFloatAsState(
                    targetValue = (result.tempoScore / 100f).coerceIn(0.04f, 1f),
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    label = "early_tempo_gauge"
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "0-15 Dk Gol Olasılığı: %${result.earlyGoalProbabilityPct.roundToInt()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("${testTagName}_prob")
                        )
                        Text(
                            text = "Tempo: ${result.tempoScore}/100 • xG0-15: ${String.format(Locale.US, "%.2f", result.expectedEarlyGoals)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .semantics {
                                contentDescription = "İlk 15 dakika tempo skoru 100 üzerinden ${result.tempoScore}"
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TeamFirst15StatBox(
                        title = homeName,
                        profile = result.homeProfile,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TeamFirst15StatBox(
                        title = awayName,
                        profile = result.awayProfile,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = result.explanation,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TeamFirst15StatBox(
    title: String,
    profile: TeamEarlyGoalProfile,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!profile.hasData) {
                Text(
                    text = "0-15 dk verisi henüz yok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Atılan: ${profile.goalsFor015} gol (%${String.format(Locale.US, "%.1f", profile.goalsForPct015)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Yenilen: ${profile.goalsAgainst015} gol (%${String.format(Locale.US, "%.1f", profile.goalsAgainstPct015)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
