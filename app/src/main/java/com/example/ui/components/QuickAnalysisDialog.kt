package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MatchEntity
import com.example.domain.analytics.OutcomeValueAssessment
import com.example.domain.analytics.QuickAnalysisUiState
import com.example.domain.analytics.QuickFormStat
import com.example.domain.analytics.QuickH2HStat
import com.example.domain.analytics.QuickInjuryStat
import com.example.domain.analytics.QuickMatchAnalysisSnapshot
import com.example.domain.analytics.RiskLevel
import java.util.Locale

@Composable
fun QuickAnalysisDialog(
    uiState: QuickAnalysisUiState,
    onDismiss: () -> Unit,
    onOpenMatchDetail: (String) -> Unit,
    onRecalculateWithMissingNote: (String, String) -> Unit,
    onSaveQuickPick: ((MatchEntity, OutcomeValueAssessment) -> Unit)? = null
) {
    if (uiState is QuickAnalysisUiState.Idle) return

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .widthIn(max = 520.dp)
            .testTag("quick_analysis_dialog"),
        title = {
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
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Hızlı Analiz",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Hızlı Analiz Mini Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when (uiState) {
                            is QuickAnalysisUiState.Loading -> uiState.matchTitle
                            is QuickAnalysisUiState.Success ->
                                "${uiState.snapshot.match.homeTeamName} - ${uiState.snapshot.match.awayTeamName}"
                            is QuickAnalysisUiState.Error -> "Analiz Hatası"
                            QuickAnalysisUiState.Idle -> ""
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_analysis_top_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat"
                    )
                }
            }
        },
        text = {
            when (uiState) {
                is QuickAnalysisUiState.Loading -> {
                    QuickAnalysisShimmerSkeleton(
                        loadingText = "Yükleniyor... (Form, H2H, Sakatlık)"
                    )
                }

                is QuickAnalysisUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Hata",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is QuickAnalysisUiState.Success -> {
                    QuickAnalysisSuccessContent(
                        snapshot = uiState.snapshot,
                        onRecalculateWithMissingNote = onRecalculateWithMissingNote,
                        onSaveQuickPick = onSaveQuickPick
                    )
                }

                QuickAnalysisUiState.Idle -> Unit
            }
        },
        confirmButton = {
            if (uiState is QuickAnalysisUiState.Success) {
                Button(
                    onClick = { onOpenMatchDetail(uiState.snapshot.match.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_analysis_detail_btn")
                ) {
                    Text("Detaylı Analiz")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("quick_analysis_close_btn")
            ) {
                Text("Kapat")
            }
        }
    )
}

@Composable
private fun QuickAnalysisSuccessContent(
    snapshot: QuickMatchAnalysisSnapshot,
    onRecalculateWithMissingNote: (String, String) -> Unit,
    onSaveQuickPick: ((MatchEntity, OutcomeValueAssessment) -> Unit)? = null
) {
    val assessment = snapshot.assessment
    val model = assessment.analyticalModel
    var missingInput by remember(snapshot.match.id, snapshot.injury.userNote) {
        mutableStateOf(snapshot.injury.userNote)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 480.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Confidence + Risk + 1X2 Model Overview
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConfidenceScoreBadge(score = assessment.confidenceScore)
                    RiskLevelPill(riskLevel = assessment.overallRiskLevel)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "%${assessment.dataCompletenessPct} Veri",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                // 1X2 Probability Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "MS 1: %${model.homeWinProbPct}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "X: %${model.drawProbPct}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "MS 2: %${model.awayWinProbPct}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }

                ThreeWayProbabilityBar(
                    homePct = model.homeWinProbPct,
                    drawPct = model.drawProbPct,
                    awayPct = model.awayWinProbPct
                )

                Text(
                    text = "Beklenen Skor (xG): ${formatOdd(model.expectedHomeGoals)} - ${formatOdd(model.expectedAwayGoals)} • 2.5 Üst %${model.over25ProbPct} • KG Var %${model.kgVarProbPct}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                assessment.bestValueAssessment?.let { best ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "En Değerli: ${best.outcomeKey} (${formatOdd(best.bookmakerOdds)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        ValueVerdictBadge(
                            verdict = best.verdict,
                            evPct = best.expectedValuePct
                        )
                    }
                    if (onSaveQuickPick != null) {
                        TextButton(
                            onClick = { onSaveQuickPick(snapshot.match, best) },
                            modifier = Modifier
                                .align(Alignment.End)
                                .minimumInteractiveComponentSize()
                                .testTag("quick_analysis_save_pick_btn")
                        ) {
                            Text("Takibe / Performansa Kaydet")
                        }
                    }
                }
            }
        }

        // Pillar 1: Form
        QuickFormPillarCard(
            homeForm = snapshot.homeForm,
            awayForm = snapshot.awayForm
        )

        // Pillar 2: H2H
        QuickH2HPillarCard(h2h = snapshot.h2h)

        // Pillar 3: Sakatlık / Eksikler
        QuickInjuryPillarCard(
            injury = snapshot.injury,
            missingInput = missingInput,
            onMissingInputChange = { missingInput = it },
            onApplyRecalculate = {
                onRecalculateWithMissingNote(snapshot.match.id, missingInput)
            }
        )
    }
}

@Composable
private fun ConfidenceScoreBadge(score: Int) {
    val (bg, fg) = when {
        score >= 7 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        score >= 5 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.testTag("quick_analysis_confidence_badge")
    ) {
        Text(
            text = "Güven $score/10",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun RiskLevelPill(riskLevel: RiskLevel) {
    val (bg, fg) = when (riskLevel) {
        RiskLevel.LOW -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) to MaterialTheme.colorScheme.primary
        RiskLevel.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        RiskLevel.HIGH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = riskLevel.labelTr,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ThreeWayProbabilityBar(
    homePct: Double,
    drawPct: Double,
    awayPct: Double
) {
    val total = (homePct + drawPct + awayPct).coerceAtLeast(1.0)
    val hWeight = (homePct / total).toFloat().coerceAtLeast(0.05f)
    val dWeight = (drawPct / total).toFloat().coerceAtLeast(0.05f)
    val aWeight = (awayPct / total).toFloat().coerceAtLeast(0.05f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(hWeight)
                .height(8.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
        Box(
            modifier = Modifier
                .weight(dWeight)
                .height(8.dp)
                .background(MaterialTheme.colorScheme.tertiary)
        )
        Box(
            modifier = Modifier
                .weight(aWeight)
                .height(8.dp)
                .background(MaterialTheme.colorScheme.secondary)
        )
    }
}

@Composable
private fun QuickFormPillarCard(
    homeForm: QuickFormStat,
    awayForm: QuickFormStat
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_pillar_form")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = "Form",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "1. Form Durumu",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            TeamFormMiniRow(stat = homeForm, isHome = true)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            TeamFormMiniRow(stat = awayForm, isHome = false)
        }
    }
}

@Composable
private fun TeamFormMiniRow(stat: QuickFormStat, isHome: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${if (isHome) "Ev" else "Dep"} • ${stat.teamName}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            if (stat.formString != "-") {
                FormPillsRow(formString = stat.formString)
            } else {
                Text(
                    text = "Veri Yok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = stat.summaryLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickH2HPillarCard(h2h: QuickH2HStat) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_pillar_h2h")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        imageVector = Icons.Default.CompareArrows,
                        contentDescription = "H2H",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "2. Kafa Kafaya (H2H)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (h2h.totalMatches > 0) "${h2h.totalMatches} Maç" else "Kayıt Yok",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = h2h.headline,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )

            if (h2h.totalMatches > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    H2HMetricPill(
                        label = "Ort. Gol",
                        value = String.format(Locale.US, "%.2f", h2h.avgTotalGoals),
                        modifier = Modifier.weight(1f)
                    )
                    H2HMetricPill(
                        label = "2.5 Üst",
                        value = "%${h2h.over25RatePct}",
                        modifier = Modifier.weight(1f)
                    )
                    H2HMetricPill(
                        label = "KG Var",
                        value = "%${h2h.kgVarRatePct}",
                        modifier = Modifier.weight(1f)
                    )
                }
                h2h.latestScoreLine?.let { latest ->
                    Text(
                        text = "Son maç: $latest",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = h2h.detailLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun H2HMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickInjuryPillarCard(
    injury: QuickInjuryStat,
    missingInput: String,
    onMissingInputChange: (String) -> Unit,
    onApplyRecalculate: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_pillar_injury")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        imageVector = Icons.Default.MedicalServices,
                        contentDescription = "Sakatlık ve Eksikler",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "3. Sakatlık & Kadro",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = if (injury.hasUserContext) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = injury.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (injury.hasUserContext) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = injury.headline,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = injury.detailLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = missingInput,
                    onValueChange = onMissingInputChange,
                    placeholder = {
                        Text(
                            "Örn: Ana forvet sakat / İlk 11 tam",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_analysis_injury_input")
                )
                FilledTonalButton(
                    onClick = onApplyRecalculate,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_analysis_recalc_btn")
                ) {
                    Text("Hesapla")
                }
            }
        }
    }
}
