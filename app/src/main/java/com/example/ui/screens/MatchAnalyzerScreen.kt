package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MatchEntity
import com.example.data.repository.MatchFullBundle
import com.example.domain.ai.AiAnalysisContext
import com.example.domain.ai.AiAnalysisUiState
import com.example.domain.analytics.OutcomeAnalysis
import com.example.domain.analytics.PoissonAnalyticsEngine
import com.example.domain.analytics.ValueVerdict
import com.example.ui.components.AiMatchAnalystPanel
import com.example.ui.components.AnalyzerShimmerContent
import com.example.ui.components.CreateOddsAlertDialog
import com.example.ui.components.LoadingStatusBanner
import com.example.ui.components.NoDataFoundCard
import com.example.ui.components.ProbabilityComparisonBar
import com.example.ui.components.ValueVerdictBadge
import com.example.ui.components.formatOdd
import com.example.ui.components.formatPct
import com.example.ui.theme.PrimaryMarketAccent

private val analyzerCategories = listOf(
    "Tümü" to "Tümü",
    "VALUE" to "En Değerliler (EV+)",
    "MS" to "Maç Sonucu",
    "ALT_UST" to "Alt / Üst",
    "KG" to "KG Var/Yok",
    "CIFTE_SANS" to "Çifte Şans",
    "IY_MS" to "İY / MS",
    "HANDIKAP" to "Handikap",
    "KORNER" to "Korner",
    "KART" to "Kart",
    "ILK_GOL" to "İlk Gol",
    "TEK_CIFT" to "Tek / Çift",
    "SKOR" to "Kesin Skor"
)

@Composable
fun MatchAnalyzerScreen(
    allMatches: List<MatchEntity>,
    selectedMatchId: String,
    matchBundle: MatchFullBundle?,
    isLoading: Boolean = false,
    isSyncing: Boolean = false,
    onSelectMatch: (String) -> Unit,
    onUpdateOdd: (Long, Double) -> Unit,
    onSaveAnalysis: (String, OutcomeAnalysis) -> Unit,
    onCreateAlert: (
        matchId: String,
        matchTitle: String,
        bookmaker: String,
        marketCategory: String,
        outcomeKey: String,
        alertType: String,
        thresholdOdds: Double,
        currentOdds: Double
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    aiAnalysisState: AiAnalysisUiState = AiAnalysisUiState.Idle,
    onRunAiAnalysis: (String, AiAnalysisContext) -> Unit = { _, _ -> },
    onRunCustomAiAnalysis: (
        homeName: String,
        awayName: String,
        league: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double?,
        oddKgVar: Double?,
        context: AiAnalysisContext
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("Tümü") }
    var editingOutcome by remember { mutableStateOf<OutcomeAnalysis?>(null) }
    var alertingOutcome by remember { mutableStateOf<OutcomeAnalysis?>(null) }
    var showCustomCalculator by remember { mutableStateOf(false) }
    var showMultiDimReport by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tüm İhtimaller Oran Analizi",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Poisson dağılımı, xG, form ve H2H ile API-Football oranlarının adil değer & EV% hesabı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { showMultiDimReport = !showMultiDimReport },
                            color = if (showMultiDimReport) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_multidim_report_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showMultiDimReport) "Raporu Gizle" else "AI Motor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Surface(
                            onClick = { showCustomCalculator = !showCustomCalculator },
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_custom_calculator_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Calculate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showCustomCalculator) "Kapat" else "Özel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            if (showMultiDimReport) {
                item {
                    val activeTitle = matchBundle?.let {
                        "${it.match.homeTeamName} - ${it.match.awayTeamName}"
                    } ?: "Seçili Maç"
                    AiMatchAnalystPanel(
                        matchTitle = activeTitle,
                        uiState = aiAnalysisState,
                        onRunAnalysis = { ctx ->
                            onRunAiAnalysis(selectedMatchId, ctx)
                        }
                    )
                }
            }

            if (showCustomCalculator) {
                item {
                    CustomOddsCalculatorCard(
                        onSaveCustom = { title, analysis ->
                            onSaveAnalysis(title, analysis)
                        },
                        onRunCustomMultiDim = { home, away, o1, oX, o2, oOver, oKg ->
                            showMultiDimReport = true
                            onRunCustomAiAnalysis(home, away, "Özel Maç", o1, oX, o2, oOver, oKg, AiAnalysisContext())
                        }
                    )
                }
            }

            if (isSyncing && allMatches.isNotEmpty()) {
                item(key = "analyzer_sync_banner") {
                    LoadingStatusBanner(message = "Yükleniyor...")
                }
            }

            if (allMatches.isEmpty()) {
                item(key = "analyzer_empty_or_loading") {
                    if (isLoading || isSyncing) {
                        AnalyzerShimmerContent(loadingText = "Yükleniyor...")
                    } else {
                        NoDataFoundCard(
                            title = "Veri bulunamadı",
                            subtitle = "Analiz edilecek maç verisi bulunamadı. Canlı Bülten veya İstatistik DB sekmesinden API-Football verisi çektikten sonra maç seçebilirsiniz. İsterseniz yukarıdaki 'Özel' hesaplayıcıyı kullanabilirsiniz.",
                            icon = Icons.Default.Info,
                            testTagName = "analyzer_no_data_card"
                        )
                    }
                }
            } else {
                // Match Selector Strip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allMatches.forEach { m ->
                            val isSelected = m.id == selectedMatchId
                            Surface(
                                onClick = { onSelectMatch(m.id) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("analyzer_match_chip_${m.id}")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "#${m.matchCode} ${if (m.isLive) "• CANLI ${m.minute}'" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.isLive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${m.homeTeamName} - ${m.awayTeamName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Model Overview Card
                if (matchBundle == null && (isLoading || isSyncing)) {
                    item(key = "analyzer_bundle_shimmer") {
                        AnalyzerShimmerContent(loadingText = "Yükleniyor...")
                    }
                } else if (matchBundle != null) {
                    item {
                        MatchModelSummaryCard(bundle = matchBundle)
                    }

                    // Category Chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            analyzerCategories.forEach { (key, label) ->
                                FilterChip(
                                    selected = selectedCategory == key,
                                    onClick = { selectedCategory = key },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("market_cat_$key")
                                )
                            }
                        }
                    }

                    val filteredOutcomes = when (selectedCategory) {
                        "Tümü" -> matchBundle.model.outcomeAnalyses
                        "VALUE" -> matchBundle.model.outcomeAnalyses
                            .filter { it.expectedValuePct >= 0.0 || it.verdict == ValueVerdict.STRONG_PICK }
                            .sortedByDescending { it.expectedValuePct }
                        else -> matchBundle.model.outcomeAnalyses.filter { it.marketCategory == selectedCategory }
                    }

                    if (filteredOutcomes.isEmpty()) {
                        item {
                            if (isSyncing && matchBundle.allOdds.isEmpty()) {
                                AnalyzerShimmerContent(loadingText = "Yükleniyor...")
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (matchBundle.allOdds.isEmpty()) {
                                            "Veri bulunamadı. Bu maç için API-Football üzerinden henüz oran verisi sağlanmadı. Yukarıdaki Poisson model özetini veya 'Özel' oran hesaplayıcıyı kullanabilirsiniz."
                                        } else {
                                            "Seçili kategoride veri bulunamadı."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredOutcomes, key = { "${it.oddId}_${it.outcomeKey}" }) { analysis ->
                            val matchTitle = "${matchBundle.match.homeTeamName} - ${matchBundle.match.awayTeamName}"
                            OutcomeAnalysisCard(
                                analysis = analysis,
                                onEditOdd = { editingOutcome = analysis },
                                onSave = { onSaveAnalysis(matchTitle, analysis) },
                                onSetAlert = { alertingOutcome = analysis }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    alertingOutcome?.let { target ->
        CreateOddsAlertDialog(
            matches = allMatches,
            allOdds = matchBundle?.allOdds.orEmpty(),
            initialMatchId = target.matchId,
            initialBookmaker = target.bookmaker,
            initialMarketCategory = target.marketCategory,
            initialOutcomeKey = target.outcomeKey,
            initialOdds = target.bookmakerOdds,
            onDismiss = { alertingOutcome = null },
            onConfirm = { matchId, matchTitle, bookmaker, category, outcome, alertType, threshold, current ->
                onCreateAlert(matchId, matchTitle, bookmaker, category, outcome, alertType, threshold, current)
                alertingOutcome = null
            }
        )
    }

    editingOutcome?.let { target ->
        EditBookmakerOddDialog(
            analysis = target,
            onDismiss = { editingOutcome = null },
            onConfirm = { newVal ->
                onUpdateOdd(target.oddId, newVal)
                editingOutcome = null
            }
        )
    }
}

@Composable
fun MatchModelSummaryCard(bundle: MatchFullBundle) {
    val model = bundle.model
    val m = bundle.match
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${m.homeTeamName} vs ${m.awayTeamName}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (bundle.allOdds.isNotEmpty()) {
                            "${model.primaryBookmaker} Marj %${model.primaryMarginMsPct}"
                        } else {
                            "Oran Verisi Yok"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryMarketAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMetricBox(
                    label = "Beklenen Gol (xG)",
                    value = "${model.expectedHomeGoals} - ${model.expectedAwayGoals}",
                    modifier = Modifier.weight(1f)
                )
                StatMetricBox(
                    label = "1 / X / 2 Model",
                    value = "%${model.homeWinProbPct.toInt()} / %${model.drawProbPct.toInt()} / %${model.awayWinProbPct.toInt()}",
                    modifier = Modifier.weight(1.25f)
                )
                StatMetricBox(
                    label = "2.5 Üst / KG",
                    value = "%${model.over25ProbPct.toInt()} / %${model.kgVarProbPct.toInt()}",
                    modifier = Modifier.weight(1f)
                )
            }

            bundle.probabilityAssessment?.let { assessment ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("probability_engine_confidence_badge")
                    ) {
                        Text(
                            text = "Güven: ${assessment.confidenceScore}/10",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = assessment.overallRiskLevel.labelTr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "Veri Tamlığı: %${assessment.dataCompletenessPct}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Olası Skorlar:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                model.topScores.take(5).forEach { sp ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${sp.label} (%${sp.probabilityPct})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OutcomeAnalysisCard(
    analysis: OutcomeAnalysis,
    onEditOdd: () -> Unit,
    onSave: () -> Unit,
    onSetAlert: (() -> Unit)? = null
) {
    val isHighValue = analysis.verdict == ValueVerdict.HIGH_VALUE
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outcome_card_${analysis.marketCategory}_${analysis.outcomeKey}"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isHighValue) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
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
                        text = "${analysis.marketTitle} • ${analysis.bookmaker}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isHighValue) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Yüksek Değer",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = analysis.outcomeKey,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditOdd)
                            .minimumInteractiveComponentSize()
                            .testTag("edit_odd_btn_${analysis.oddId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = formatOdd(analysis.bookmakerOdds),
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryMarketAccent
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Oranı düzenle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    if (onSetAlert != null) {
                        IconButton(
                            onClick = onSetAlert,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("alert_outcome_btn_${analysis.oddId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAlert,
                                contentDescription = "Oran alarmı kur",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_outcome_btn_${analysis.oddId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddTask,
                            contentDescription = "Analiz kuponuna kaydet",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            ProbabilityComparisonBar(
                impliedPct = analysis.impliedProbabilityPct,
                modelPct = analysis.modelProbabilityPct,
                marketLabel = "${analysis.bookmaker} İma Edilen"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ValueVerdictBadge(verdict = analysis.verdict, evPct = analysis.expectedValuePct)
                Text(
                    text = "Adil: ${formatOdd(analysis.fairOdds)}  •  Kelly: ${formatPct(analysis.kellyQuarterPct)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = analysis.reasoningTr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditBookmakerOddDialog(
    analysis: OutcomeAnalysis,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var input by remember { mutableStateOf(formatOdd(analysis.bookmakerOdds)) }
    val parsed = input.replace(",", ".").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${analysis.bookmaker} Oranı Güncelle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${analysis.marketTitle} • ${analysis.outcomeKey}",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Güncel Oran") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && parsed >= 1.02) onConfirm(parsed) },
                enabled = parsed != null && parsed >= 1.02
            ) {
                Text("Analiz Et")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun CustomOddsCalculatorCard(
    onSaveCustom: (String, OutcomeAnalysis) -> Unit,
    onRunCustomMultiDim: (
        home: String,
        away: String,
        odd1: Double,
        oddX: Double,
        odd2: Double,
        oddOver25: Double?,
        oddKgVar: Double?
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    var homeTeamName by remember { mutableStateOf("Ev Sahibi") }
    var awayTeamName by remember { mutableStateOf("Deplasman") }
    var outcomeName by remember { mutableStateOf("2.5 Üst") }
    var customOddStr by remember { mutableStateOf("1.85") }
    var modelProbStr by remember { mutableStateOf("61.0") }
    var odd1Str by remember { mutableStateOf("2.10") }
    var oddXStr by remember { mutableStateOf("3.40") }
    var odd2Str by remember { mutableStateOf("3.25") }

    val oddVal = customOddStr.replace(",", ".").toDoubleOrNull() ?: 1.85
    val probVal = modelProbStr.replace(",", ".").toDoubleOrNull() ?: 55.0
    val odd1 = odd1Str.replace(",", ".").toDoubleOrNull() ?: 2.10
    val oddX = oddXStr.replace(",", ".").toDoubleOrNull() ?: 3.40
    val odd2 = odd2Str.replace(",", ".").toDoubleOrNull() ?: 3.25
    val matchTitle = "${homeTeamName.ifBlank { "Ev" }} - ${awayTeamName.ifBlank { "Rakip" }}"

    val result = remember(outcomeName, oddVal, probVal, matchTitle) {
        PoissonAnalyticsEngine.evaluateCustomOdds(
            marketCategory = "CUSTOM",
            marketTitle = "Özel Oran Analizi",
            outcomeKey = outcomeName.ifBlank { "Seçim" },
            customOdds = oddVal.coerceAtLeast(1.02),
            modelProbPct = probVal.coerceIn(2.0, 96.0),
            homeName = homeTeamName.ifBlank { "Ev" },
            awayName = awayTeamName.ifBlank { "Rakip" }
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Özel Oran & Değer (EV+) Hesaplayıcı",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = homeTeamName,
                    onValueChange = { homeTeamName = it },
                    label = { Text("Ev Sahibi") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = awayTeamName,
                    onValueChange = { awayTeamName = it },
                    label = { Text("Deplasman") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = odd1Str,
                    onValueChange = { odd1Str = it },
                    label = { Text("MS 1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = oddXStr,
                    onValueChange = { oddXStr = it },
                    label = { Text("MS X") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = odd2Str,
                    onValueChange = { odd2Str = it },
                    label = { Text("MS 2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = outcomeName,
                    onValueChange = { outcomeName = it },
                    label = { Text("İhtimal") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = customOddStr,
                    onValueChange = { customOddStr = it },
                    label = { Text("Oran") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = modelProbStr,
                    onValueChange = { modelProbStr = it },
                    label = { Text("Olasılık %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }

            ProbabilityComparisonBar(
                impliedPct = result.impliedProbabilityPct,
                modelPct = result.modelProbabilityPct
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ValueVerdictBadge(verdict = result.verdict, evPct = result.expectedValuePct)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onRunCustomMultiDim(
                                homeTeamName,
                                awayTeamName,
                                odd1.coerceAtLeast(1.02),
                                oddX.coerceAtLeast(1.02),
                                odd2.coerceAtLeast(1.02),
                                if (outcomeName.contains("Üst", ignoreCase = true)) oddVal else null,
                                if (outcomeName.contains("KG", ignoreCase = true)) oddVal else null
                            )
                        },
                        modifier = Modifier.testTag("run_custom_ai_report_btn")
                    ) {
                        Text("6 Katmanlı Rapor")
                    }
                    TextButton(onClick = { onSaveCustom(matchTitle, result) }) {
                        Text("Kaydet")
                    }
                }
            }
        }
    }
}
