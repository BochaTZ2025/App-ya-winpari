package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.League
import com.example.domain.MatchRow
import com.example.ui.LoadState
import com.example.ui.theme.LocalWinPariColors
import java.util.Locale

private val SPORT_ITEMS = listOf(
    Triple("football", "Football", "⚽"),
    Triple("basketball", "Basketball", "🏀"),
    Triple("efootball", "eFootball", "🎮"),
    Triple("tennis", "Tennis", "🎾")
)

@Composable
fun LeagueBrowserDialog(
    leaguesState: LoadState<List<League>>,
    matchesState: LoadState<List<MatchRow>>,
    onSelectLeague: (League) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalWinPariColors.current
    var sport by remember { mutableStateOf("football") }
    var search by remember { mutableStateOf("") }
    var expandedCountries by remember { mutableStateOf<Set<String>>(emptySet()) }

    val allMatches = (matchesState as? LoadState.Success)?.data.orEmpty()
    val allLeagues = (leaguesState as? LoadState.Success)?.data.orEmpty()
    val term = search.trim().lowercase(Locale.ROOT)

    val groups = remember(allLeagues, allMatches, sport, term) {
        val map = linkedMapOf<String, MutableList<Pair<League, Int>>>()
        for (league in allLeagues) {
            if (league.sport.slug != sport) continue
            val leagueMatches = allMatches.filter { it.league.id == league.id }
            val matchesTerm = term.isEmpty() ||
                (league.country ?: "").lowercase(Locale.ROOT).contains(term) ||
                league.name.lowercase(Locale.ROOT).contains(term) ||
                leagueMatches.any {
                    it.home.name.lowercase(Locale.ROOT).contains(term) ||
                        it.away.name.lowercase(Locale.ROOT).contains(term)
                }
            if (!matchesTerm) continue
            val country = league.country ?: "Kimataifa"
            map.getOrPut(country) { mutableListOf() }.add(league to leagueMatches.size)
        }
        map.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WinPari · Ligi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = ext.border)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SPORT_ITEMS.forEach { (slug, label, icon) ->
                        val selected = sport == slug
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { sport = slug }
                        ) {
                            Text(
                                text = "$icon $label",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Tafuta nchi, ligi au timu") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = ext.border)

                Box(modifier = Modifier.weight(1f)) {
                    when (leaguesState) {
                        is LoadState.Loading -> Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                        is LoadState.Error -> Text(
                            text = leaguesState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                        is LoadState.Success -> {
                            if (groups.isEmpty()) {
                                Text(
                                    text = "Hakuna ligi zinazopatikana.",
                                    color = ext.mutedText,
                                    modifier = Modifier.padding(24.dp)
                                )
                            } else {
                                LazyColumn {
                                    items(groups, key = { it.first }) { (country, leagues) ->
                                        val isOpen = term.isNotEmpty() || country in expandedCountries
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        expandedCountries = if (country in expandedCountries) {
                                                            expandedCountries - country
                                                        } else {
                                                            expandedCountries + country
                                                        }
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Public,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = country,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = leagues.size.toString(),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ext.mutedText
                                                    )
                                                    Icon(
                                                        imageVector = if (isOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = ext.mutedText
                                                    )
                                                }
                                            }
                                            if (isOpen) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                                ) {
                                                    leagues.forEach { (league, count) ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    onSelectLeague(league)
                                                                    onDismiss()
                                                                }
                                                                .padding(start = 40.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = league.name,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Text(
                                                                    text = count.toString(),
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = ext.mutedText
                                                                )
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                                    contentDescription = null,
                                                                    tint = ext.mutedText,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            HorizontalDivider(color = ext.border.copy(alpha = 0.5f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
