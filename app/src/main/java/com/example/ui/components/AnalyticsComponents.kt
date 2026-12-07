package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmakerOddsEntity
import com.example.data.local.OddsHistoryEntity
import com.example.domain.analytics.OddsMovementHighlight
import com.example.domain.analytics.OddsSurgeDirection
import com.example.domain.analytics.ValueBetOpportunity
import com.example.domain.analytics.ValueVerdict
import com.example.ui.theme.PrimaryMarketAccent
import com.example.ui.theme.SecondaryMarketAccent
import com.example.ui.theme.TertiaryMarketAccent
import java.util.Locale
import kotlin.math.abs

fun formatOdd(value: Double): String = String.format(Locale.US, "%.2f", value)
fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)

@Composable
fun LivePulseBadge(minute: Int, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )
            Text(
                text = "CANLI ${minute}'",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun bookmakerColorFor(bookmaker: String): Color {
    val normalized = bookmaker.trim().lowercase(Locale.ROOT)
    return when {
        normalized.contains("bet365") || normalized.contains("pinnacle") -> PrimaryMarketAccent
        normalized.contains("1xbet") || normalized.contains("unibet") -> SecondaryMarketAccent
        normalized.contains("bwin") || normalized.contains("betway") -> TertiaryMarketAccent
        else -> when (abs(normalized.hashCode()) % 3) {
            0 -> PrimaryMarketAccent
            1 -> SecondaryMarketAccent
            else -> TertiaryMarketAccent
        }
    }
}

@Composable
fun BookmakerTag(bookmaker: String, modifier: Modifier = Modifier) {
    val accent = bookmakerColorFor(bookmaker)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = bookmaker,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OddsValuePill(
    odd: BookmakerOddsEntity?,
    isBestPrice: Boolean,
    modifier: Modifier = Modifier,
    movement15m: OddsMovementHighlight? = null,
    valueBet: ValueBetOpportunity? = null
) {
    val delta = if (odd != null) odd.odds - odd.previousOdds else 0.0
    val pulseAlpha = if (movement15m != null) {
        val transition = rememberInfiniteTransition(label = "surge_pulse")
        val anim by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "surge_border_alpha"
        )
        anim
    } else {
        1f
    }

    val isValue = valueBet != null
    val targetBgColor = when {
        movement15m?.direction == OddsSurgeDirection.DECREASED ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        movement15m?.direction == OddsSurgeDirection.INCREASED ->
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
        isValue -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
        isBestPrice -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    val bgColor by animateColorAsState(targetValue = targetBgColor, label = "odd_bg")

    val borderStroke = when {
        movement15m?.direction == OddsSurgeDirection.DECREASED ->
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = pulseAlpha))
        movement15m?.direction == OddsSurgeDirection.INCREASED ->
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha))
        isValue -> BorderStroke(1.4.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.9f))
        isBestPrice -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    val textColor = when {
        movement15m?.direction == OddsSurgeDirection.DECREASED -> MaterialTheme.colorScheme.error
        movement15m?.direction == OddsSurgeDirection.INCREASED -> MaterialTheme.colorScheme.primary
        isValue -> MaterialTheme.colorScheme.tertiary
        isBestPrice -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val accessibilityNote = buildString {
        movement15m?.let { m ->
            val dirWord = if (m.direction == OddsSurgeDirection.INCREASED) "yükseldi" else "düştü"
            append("${m.bookmaker} ${m.outcomeKey} son 15 dakikada %${String.format(Locale.US, "%.1f", abs(m.changePct))} $dirWord. ")
        }
        valueBet?.let { vb ->
            append("Değerli oran: beklenen değer +%${String.format(Locale.US, "%.1f", vb.expectedValuePct)}")
        }
    }.ifBlank { null }

    Surface(
        modifier = modifier.then(
            if (accessibilityNote != null) {
                Modifier.semantics { contentDescription = accessibilityNote }
            } else {
                Modifier
            }
        ),
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = borderStroke
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 6.dp,
                vertical = if (movement15m != null || isValue) 4.dp else 6.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = odd?.let { formatOdd(it.odds) } ?: "-",
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    fontWeight = if (movement15m != null || isValue) FontWeight.ExtraBold else FontWeight.SemiBold
                )
                val showUp = movement15m?.direction == OddsSurgeDirection.INCREASED || delta > 0.009
                val showDown = movement15m?.direction == OddsSurgeDirection.DECREASED || delta < -0.009
                if (showUp) {
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = if (movement15m != null) "Son 15 dakikada sert yükseldi" else "Oran yükseldi",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp)
                    )
                } else if (showDown) {
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = if (movement15m != null) "Son 15 dakikada sert düştü" else "Oran düştü",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            if (movement15m != null) {
                val sign = if (movement15m.changePct > 0) "+" else ""
                Text(
                    text = "15dk $sign${String.format(Locale.US, "%.0f%%", movement15m.changePct)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    maxLines = 1
                )
            } else if (valueBet != null) {
                Text(
                    text = "Değerli",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ValueBetBadgeChip(
    bestValue: ValueBetOpportunity,
    totalValueCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("value_bet_badge_${bestValue.matchId}"),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Değerli bahis fırsatı",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(13.dp)
            )
            val label = if (totalValueCount > 1) {
                "Değerli (+%${String.format(Locale.US, "%.1f", bestValue.expectedValuePct)} • ${bestValue.outcomeKey} +${totalValueCount - 1})"
            } else {
                "Değerli (+%${String.format(Locale.US, "%.1f", bestValue.expectedValuePct)} • ${bestValue.outcomeKey})"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OddsSurge15mBanner(
    strongestMove: OddsMovementHighlight,
    totalMovedCount: Int,
    modifier: Modifier = Modifier
) {
    val isUp = strongestMove.direction == OddsSurgeDirection.INCREASED
    val containerColor = if (isUp) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.82f)
    }
    val accentColor = if (isUp) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    val directionLabel = if (isUp) "15dk Sert Yükseliş" else "15dk Sert Düşüş"
    val sign = if (strongestMove.changePct > 0) "+" else ""
    val pctText = "$sign${String.format(Locale.US, "%.1f%%", strongestMove.changePct)}"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("odds_surge_banner_${strongestMove.matchId}"),
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = directionLabel,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$directionLabel • ${strongestMove.bookmaker} '${strongestMove.outcomeKey}': ${formatOdd(strongestMove.baselineOdds)} → ${formatOdd(strongestMove.currentOdds)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = pctText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUp) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (totalMovedCount > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "+${totalMovedCount - 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ValueVerdictBadge(verdict: ValueVerdict, evPct: Double, modifier: Modifier = Modifier) {
    val (bg, fg) = when (verdict) {
        ValueVerdict.HIGH_VALUE ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        ValueVerdict.STRONG_PICK ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        ValueVerdict.BALANCED ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        ValueVerdict.LOW_VALUE ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        val evSign = if (evPct >= 0) "+" else ""
        Text(
            text = "${verdict.label} ($evSign${formatPct(evPct)})",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FormPillsRow(formString: String, modifier: Modifier = Modifier) {
    val tokens = formString.split("-")
        .map { it.trim().uppercase(Locale.ROOT) }
        .filter { it.isNotEmpty() && it != "-" }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tokens.isEmpty()) {
            Text(
                text = "Form verisi yok",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }
        tokens.forEach { token ->
            val displayToken = when (token) {
                "W" -> "G"
                "D" -> "B"
                "L" -> "M"
                else -> token
            }
            val (bg, fg) = when (displayToken) {
                "G" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                "B" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayToken,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ProbabilityComparisonBar(
    impliedPct: Double,
    modelPct: Double,
    modifier: Modifier = Modifier,
    marketLabel: String = "Piyasa İma Edilen"
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$marketLabel: ${formatPct(impliedPct)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Model Olasılığı: ${formatPct(modelPct)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val impFrac = (impliedPct / 100.0).toFloat().coerceIn(0.02f, 1f)
            val modFrac = (modelPct / 100.0).toFloat().coerceIn(0.02f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(impFrac)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(PrimaryMarketAccent.copy(alpha = 0.55f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(modFrac)
                    .height(4.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
fun OddsMovementSparkline(
    history: List<OddsHistoryEntity>,
    outcomeKey: String,
    modifier: Modifier = Modifier
) {
    val filteredHistory = history.filter { it.outcomeKey == outcomeKey }
    val bookies = filteredHistory.map { it.bookmaker }.distinct().take(3)
    val ptsByBookie = bookies.associateWith { b ->
        filteredHistory.filter { it.bookmaker == b }.map { it.odds }
    }
    val allValues = ptsByBookie.values.flatten()
    if (allValues.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(90.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Oran hareketi verisi toplanıyor...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val minVal = (allValues.minOrNull() ?: 1.0) - 0.05
    val maxVal = (allValues.maxOrNull() ?: 3.0) + 0.05
    val range = (maxVal - minVal).coerceAtLeast(0.1)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val palette = listOf(PrimaryMarketAccent, SecondaryMarketAccent, TertiaryMarketAccent)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Oran Hareketi ($outcomeKey)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                bookies.forEach { bookie ->
                    BookmakerTag(bookie)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .padding(10.dp)
        ) {
            for (g in 0..2) {
                val y = size.height * (g / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            fun drawSeries(pts: List<Double>, color: Color) {
                if (pts.size < 2) return
                val path = Path()
                pts.forEachIndexed { idx, v ->
                    val x = size.width * (idx.toFloat() / (pts.size - 1).coerceAtLeast(1))
                    val y = size.height - (((v - minVal) / range).toFloat() * size.height)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val lastX = size.width
                val lastY = size.height - (((pts.last() - minVal) / range).toFloat() * size.height)
                drawCircle(color = color, radius = 6f, center = Offset(lastX, lastY))
            }

            bookies.forEachIndexed { idx, bookie ->
                drawSeries(ptsByBookie[bookie].orEmpty(), palette[idx % palette.size])
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Min: ${formatOdd(allValues.minOrNull() ?: 0.0)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Max: ${formatOdd(allValues.maxOrNull() ?: 0.0)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PoissonScoreHeatmap(
    homeName: String,
    awayName: String,
    matrix: List<List<Double>>,
    modifier: Modifier = Modifier
) {
    if (matrix.isEmpty()) return
    val maxCell = matrix.flatten().maxOrNull()?.coerceAtLeast(0.01) ?: 0.15
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVar = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Poisson Skor Olasılık Matrisi ($homeName x $awayName)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        // Column headers (Away goals 0..4)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("E\\D", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            for (a in 0..4) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("$a", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        for (h in 0..4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$h", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                for (a in 0..4) {
                    val p = matrix.getOrNull(h)?.getOrNull(a) ?: 0.0
                    val intensity = (p / maxCell).toFloat().coerceIn(0.08f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        primaryColor.copy(alpha = intensity * 0.65f),
                                        surfaceVar.copy(alpha = 0.55f)
                                    )
                                )
                            )
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${(p * 100.0).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
