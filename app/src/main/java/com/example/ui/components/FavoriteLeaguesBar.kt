package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.leagueToCountry

@Composable
fun FavoriteLeaguesPinnedBar(
    favoriteLeagues: List<String>,
    selectedLeagueFilter: String,
    onSelectLeagueFilter: (String) -> Unit,
    onToggleFavoriteLeague: (String) -> Unit,
    onOpenManageDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onOpenManageDialog,
            shape = RoundedCornerShape(12.dp),
            color = if (favoriteLeagues.isNotEmpty()) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                if (favoriteLeagues.isNotEmpty()) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("manage_favorite_leagues_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (favoriteLeagues.isNotEmpty()) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Favori ligleri yönet",
                    tint = if (favoriteLeagues.isNotEmpty()) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Favori Ligler",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (favoriteLeagues.isNotEmpty()) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = FontWeight.SemiBold
                )
                if (favoriteLeagues.isNotEmpty()) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ) {
                        Text("${favoriteLeagues.size}")
                    }
                }
            }
        }

        if (favoriteLeagues.isEmpty()) {
            Surface(
                onClick = onOpenManageDialog,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("empty_favorite_leagues_hint")
            ) {
                Text(
                    text = "Ligleri başa sabitlemek için dokunun",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        } else {
            favoriteLeagues.forEach { league ->
                val isFiltered = selectedLeagueFilter == league
                Surface(
                    onClick = {
                        onSelectLeagueFilter(if (isFiltered) "Tümü" else league)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isFiltered) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isFiltered) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pinned_favorite_league_chip_$league")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = league,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onToggleFavoriteLeague(league) },
                            modifier = Modifier
                                .size(26.dp)
                                .testTag("unpin_favorite_league_btn_$league")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "$league favorilerden çıkar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManageFavoriteLeaguesDialog(
    allLeagues: List<String>,
    favoriteLeagues: List<String>,
    matchCountsByLeague: Map<String, Int>,
    onToggleFavoriteLeague: (String) -> Unit,
    onClearAllFavorites: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Text("Favori Ligleri Sabitle")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Seçtiğiniz ligler DataStore ile kaydedilir ve canlı bülten ekranının en üstüne sabitlenir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(allLeagues, key = { it }) { league ->
                        val isPinned = league in favoriteLeagues
                        val matchCount = matchCountsByLeague[league] ?: 0
                        Surface(
                            color = if (isPinned) {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleFavoriteLeague(league) }
                                .testTag("favorite_league_dialog_row_$league")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = league,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${leagueToCountry(league)} • $matchCount maç",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = isPinned,
                                    onCheckedChange = { onToggleFavoriteLeague(league) },
                                    modifier = Modifier.testTag("favorite_league_switch_$league")
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_favorite_leagues_dialog_btn")
            ) {
                Text("Tamam")
            }
        },
        dismissButton = {
            if (favoriteLeagues.isNotEmpty()) {
                TextButton(
                    onClick = onClearAllFavorites,
                    modifier = Modifier.testTag("clear_favorite_leagues_btn")
                ) {
                    Text("Tümünü Temizle")
                }
            }
        }
    )
}
