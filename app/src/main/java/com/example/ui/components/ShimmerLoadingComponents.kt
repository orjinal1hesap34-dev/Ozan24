package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun rememberShimmerBrush(): Brush {
    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 420f, translateAnim - 220f),
        end = Offset(translateAnim, translateAnim)
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    shape: Shape = RoundedCornerShape(8.dp),
    brush: Brush = rememberShimmerBrush()
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun LoadingStatusBanner(
    message: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val shimmerBrush = rememberShimmerBrush()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("loading_status_banner"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(shimmerBrush, alpha = 0.25f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun MatchCardShimmerList(
    itemCount: Int = 4,
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_shimmer_loading_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LoadingStatusBanner(message = loadingText)

        repeat(itemCount) {
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth(0.55f),
                            height = 14.dp,
                            brush = brush
                        )
                        ShimmerBox(
                            modifier = Modifier.width(56.dp),
                            height = 20.dp,
                            shape = RoundedCornerShape(6.dp),
                            brush = brush
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(
                            modifier = Modifier.weight(1f),
                            height = 20.dp,
                            brush = brush
                        )
                        Spacer(Modifier.width(12.dp))
                        ShimmerBox(
                            modifier = Modifier.width(48.dp),
                            height = 26.dp,
                            shape = RoundedCornerShape(8.dp),
                            brush = brush
                        )
                        Spacer(Modifier.width(12.dp))
                        ShimmerBox(
                            modifier = Modifier.weight(1f),
                            height = 20.dp,
                            brush = brush
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerBox(
                            modifier = Modifier.weight(1.4f),
                            height = 28.dp,
                            brush = brush
                        )
                        repeat(4) {
                            ShimmerBox(
                                modifier = Modifier.weight(1f),
                                height = 28.dp,
                                brush = brush
                            )
                        }
                    }

                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth(),
                        height = 38.dp,
                        shape = RoundedCornerShape(10.dp),
                        brush = brush
                    )
                }
            }
        }
    }
}

@Composable
fun MatchDetailShimmerSkeleton(
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("match_detail_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LoadingStatusBanner(message = loadingText)

        Card(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f), height = 14.dp, brush = brush)
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.8f), height = 24.dp, brush = brush)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(3) {
                        ShimmerBox(modifier = Modifier.weight(1f), height = 52.dp, brush = brush)
                    }
                }
            }
        }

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
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 16.dp, brush = brush)
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 132.dp, shape = RoundedCornerShape(12.dp), brush = brush)
            }
        }

        repeat(2) {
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
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.4f), height = 16.dp, brush = brush)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(4) {
                            ShimmerBox(modifier = Modifier.weight(1f), height = 34.dp, brush = brush)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchDetailSectionShimmerCard(
    title: String,
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .testTag("match_detail_section_shimmer")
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = loadingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f), height = 16.dp, brush = brush)
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 14.dp, brush = brush)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) {
                    ShimmerBox(modifier = Modifier.weight(1f), height = 38.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun DatabaseRowShimmerList(
    itemCount: Int = 5,
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("database_shimmer_loading_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LoadingStatusBanner(message = loadingText)

        repeat(itemCount) {
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 18.dp, brush = brush)
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.8f), height = 13.dp, brush = brush)
                        }
                        Spacer(Modifier.width(8.dp))
                        ShimmerBox(modifier = Modifier.size(24.dp), height = 24.dp, shape = CircleShape, brush = brush)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) {
                            ShimmerBox(modifier = Modifier.weight(1f), height = 24.dp, brush = brush)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyzerShimmerContent(
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analyzer_shimmer_loading"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LoadingStatusBanner(message = loadingText)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(3) {
                ShimmerBox(
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
                    shape = RoundedCornerShape(12.dp),
                    brush = brush
                )
            }
        }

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
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f), height = 20.dp, brush = brush)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(3) {
                        ShimmerBox(modifier = Modifier.weight(1f), height = 52.dp, brush = brush)
                    }
                }
            }
        }

        repeat(2) {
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
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.55f), height = 18.dp, brush = brush)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 10.dp, brush = brush)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.9f), height = 14.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun QuickAnalysisShimmerSkeleton(
    loadingText: String = "Yükleniyor...",
    modifier: Modifier = Modifier
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_analysis_shimmer"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LoadingStatusBanner(message = loadingText)
        repeat(3) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f), height = 14.dp, brush = brush)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.85f), height = 16.dp, brush = brush)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 12.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun NoDataFoundCard(
    title: String = "Veri bulunamadı",
    subtitle: String,
    icon: ImageVector = Icons.Default.Search,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    testTagName: String = "no_data_found_card",
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryActionLabel != null || secondaryActionLabel != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(secondaryActionLabel)
                        }
                    }
                    if (primaryActionLabel != null && onPrimaryAction != null) {
                        Button(
                            onClick = onPrimaryAction,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(primaryActionLabel)
                        }
                    }
                }
            }
        }
    }
}
