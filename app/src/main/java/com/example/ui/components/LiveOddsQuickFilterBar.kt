package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.LiveOddsFilterState
import kotlin.math.roundToInt

@Composable
fun LiveOddsQuickFilterBar(
    filterState: LiveOddsFilterState,
    availableCountries: List<String>,
    availableLeagues: List<String>,
    totalResultsCount: Int,
    onSelectStatus: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onSelectLeague: (String) -> Unit,
    onSelectOddsTarget: (String) -> Unit,
    onOddsRangeChange: (Double, Double) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteLeagues: List<String> = emptyList()
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Primary Quick Row: Status Pills + Quick Filter Toggle Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(12.dp),
                color = if (expanded || filterState.hasActiveQuickFilters) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (expanded || filterState.hasActiveQuickFilters) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_quick_filter_panel_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Hızlı filtre paneli",
                        tint = if (expanded || filterState.hasActiveQuickFilters) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Hızlı Filtre",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (expanded || filterState.hasActiveQuickFilters) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (filterState.activeQuickFilterCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text("${filterState.activeQuickFilterCount}")
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            listOf("Tümü", "Canlı", "Değerli (EV+)", "15dk Sert").forEach { status ->
                val selected = filterState.statusFilter == status
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStatus(status) },
                    label = { Text(status, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("status_filter_chip_$status")
                )
            }
        }

        // Inline Active Filter Summary Chips (visible even when panel is collapsed)
        AnimatedVisibility(visible = filterState.hasActiveQuickFilters) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (filterState.selectedCountry != "Tümü") {
                    ActiveFilterRemovableChip(
                        label = "Ülke: ${filterState.selectedCountry}",
                        onRemove = { onSelectCountry("Tümü") }
                    )
                }
                if (filterState.selectedLeague != "Tümü") {
                    ActiveFilterRemovableChip(
                        label = "Lig: ${filterState.selectedLeague}",
                        onRemove = { onSelectLeague("Tümü") }
                    )
                }
                if (filterState.minOdds > 1.01 || filterState.maxOdds < 5.99) {
                    val maxLabel = if (filterState.maxOdds >= 5.99) "6.00+" else formatOdd(filterState.maxOdds)
                    val targetPrefix = if (filterState.oddsTargetOutcome == "Tümü") "Oran" else filterState.oddsTargetOutcome
                    ActiveFilterRemovableChip(
                        label = "$targetPrefix: ${formatOdd(filterState.minOdds)} – $maxLabel",
                        onRemove = {
                            onOddsRangeChange(1.00, 6.00)
                            onSelectOddsTarget("Tümü")
                        }
                    )
                }
                Text(
                    text = "($totalResultsCount maç)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }

        // Expandable Quick Filter Panel: Country, League, and Odds Range
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_filter_expanded_panel")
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
                            text = "Ülke, Lig ve Oran Aralığı Filtresi",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        TextButton(
                            onClick = onResetAll,
                            modifier = Modifier.testTag("quick_filter_reset_button")
                        ) {
                            Icon(Icons.Default.FilterAltOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sıfırla")
                        }
                    }

                    // 1. Country Chips
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Ülke / Bölge", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCountries.forEach { country ->
                            FilterChip(
                                selected = filterState.selectedCountry == country,
                                onClick = { onSelectCountry(country) },
                                label = { Text(country, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("country_chip_$country")
                            )
                        }
                    }

                    // 2. League Chips
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SportsSoccer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Lig", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableLeagues.forEach { league ->
                            val isPinned = league in favoriteLeagues
                            FilterChip(
                                selected = filterState.selectedLeague == league,
                                onClick = { onSelectLeague(league) },
                                leadingIcon = if (isPinned) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "Favori lig",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null,
                                label = { Text(league, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("league_chip_$league")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 3. Odds Range Filter (Target Market + Preset Chips + RangeSlider)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Oran Aralığı", style = MaterialTheme.typography.labelMedium)
                        val maxText = if (filterState.maxOdds >= 5.99) "6.00+" else formatOdd(filterState.maxOdds)
                        Text(
                            text = "${formatOdd(filterState.minOdds)} – $maxText",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Target Outcome Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Tümü" to "Tüm Ana Oranlar",
                            "1" to "MS 1",
                            "X" to "MS X",
                            "2" to "MS 2",
                            "2.5 Üst" to "2.5 Üst"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = filterState.oddsTargetOutcome == key,
                                onClick = { onSelectOddsTarget(key) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.tertiary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("odds_target_chip_$key")
                            )
                        }
                    }

                    // Quick Preset Range Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            Triple("Tümü", 1.00, 6.00),
                            Triple("Banko (1.05–1.60)", 1.05, 1.60),
                            Triple("Orta (1.60–2.50)", 1.60, 2.50),
                            Triple("Yüksek (2.50+)", 2.50, 6.00)
                        )
                        presets.forEach { (label, pMin, pMax) ->
                            val isSelected = kotlin.math.abs(filterState.minOdds - pMin) < 0.03 &&
                                kotlin.math.abs(filterState.maxOdds - pMax) < 0.03
                            FilterChip(
                                selected = isSelected,
                                onClick = { onOddsRangeChange(pMin, pMax) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("odds_preset_chip_$label")
                            )
                        }
                    }

                    RangeSlider(
                        value = filterState.minOdds.toFloat()..filterState.maxOdds.toFloat(),
                        onValueChange = { range ->
                            val snappedMin = (range.start * 20f).roundToInt() / 20.0
                            val snappedMax = (range.endInclusive * 20f).roundToInt() / 20.0
                            onOddsRangeChange(snappedMin, snappedMax)
                        },
                        valueRange = 1.00f..6.00f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("odds_range_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Min: 1.00",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Gösterilen: $totalResultsCount maç",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Max: 6.00+",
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
private fun ActiveFilterRemovableChip(
    label: String,
    onRemove: () -> Unit
) {
    Surface(
        onClick = onRemove,
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Filtreyi kaldır",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
