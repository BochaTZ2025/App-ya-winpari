package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.Lang
import com.example.domain.League
import com.example.domain.MatchRow
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.domain.TimeFormatter
import com.example.ui.LoadState
import com.example.ui.components.LeagueGroupedMatchList
import com.example.ui.components.MatchCard
import com.example.ui.components.Routes
import com.example.ui.components.UpcomingMatchCard
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

private val UPCOMING_SPORTS = listOf(
    "football" to "⚽ Football",
    "basketball" to "🏀 Basketball",
    "tennis" to "🎾 Tennis",
    "hockey" to "🏒 Hockey",
    "handball" to "🤾 Handball",
    "american_football" to "🏈 NFL / NCAAF",
    "baseball" to "⚾ Baseball",
    "efootball" to "🎮 eFootball"
)

@Composable
fun UpcomingScreen(
    initialSport: String = "football",
    matchesState: LoadState<List<MatchRow>>,
    selections: List<Selection>,
    favoriteLeagues: Set<String>,
    settings: SiteSettings,
    lang: Lang,
    moviOddsSyncing: Boolean = false,
    onSyncMoviOdds: () -> Unit = {},
    onToggleOdd: (Selection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenLeagueBrowser: ((League) -> Unit) -> Unit,
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var sport by remember(initialSport) { mutableStateOf(initialSport.ifBlank { "football" }) }
    var market by remember { mutableStateOf("1X2") }
    var day by remember { mutableStateOf("all") }
    var popular by remember { mutableStateOf(false) }
    var boosted by remember { mutableStateOf(false) }
    var league by remember { mutableStateOf<League?>(null) }

    var sportMenuOpen by remember { mutableStateOf(false) }
    var marketMenuOpen by remember { mutableStateOf(false) }
    var dateMenuOpen by remember { mutableStateOf(false) }

    val allRows = (matchesState as? LoadState.Success)?.data.orEmpty()
    val sportUpcoming = remember(allRows, sport, league) {
        allRows.filter {
            it.status == "upcoming" &&
                it.league.sport.slug == sport &&
                (league == null || it.league.id == league?.id)
        }
    }
    val dates = remember(sportUpcoming) {
        sportUpcoming.mapNotNull { TimeFormatter.eatDateKey(it.kickoffAt).ifEmpty { null } }.distinct().sorted()
    }
    val markets = remember(sportUpcoming) {
        (listOf("1X2") + sportUpcoming.flatMap { m -> m.markets.map { it.name } }).distinct()
    }
    val hasBoosted = remember(sportUpcoming) {
        sportUpcoming.any { m -> m.markets.any { Regex("1UP|2UP", RegexOption.IGNORE_CASE).containsMatchIn(it.name) } }
    }
    val rows = remember(sportUpcoming, popular, day, favoriteLeagues) {
        sportUpcoming.filter { m ->
            (!popular || m.featured) &&
                (day == "all" || TimeFormatter.eatDateKey(m.kickoffAt) == day)
        }.sortedWith(
            compareByDescending<MatchRow> { favoriteLeagues.contains(it.league.id) }
                .thenBy { it.kickoffAt }
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Column {
                // Top UPCOMING / POPULAR / LIVE bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    val tabItems = listOf(
                        Triple("UPCOMING", Icons.Filled.Timer, !popular),
                        Triple("POPULAR", Icons.Filled.TrendingUp, popular)
                    )
                    tabItems.forEach { (label, icon, selected) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { popular = label == "POPULAR" }
                                .padding(top = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else ext.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.primary else ext.mutedText
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else ext.border)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(Routes.LIVE) }
                            .padding(top = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.LiveTv, contentDescription = null, tint = ext.mutedText, modifier = Modifier.size(16.dp))
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.mutedText
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ext.border))
                    }
                }

                // Filter controls row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sport dropdown
                    Box {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.clickable { sportMenuOpen = true }
                        ) {
                            val iconEmoji = UPCOMING_SPORTS.firstOrNull { it.first == sport }?.second?.take(2) ?: "⚽"
                            Text(
                                text = iconEmoji,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        DropdownMenu(expanded = sportMenuOpen, onDismissRequest = { sportMenuOpen = false }) {
                            UPCOMING_SPORTS.forEach { (slug, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        sport = slug
                                        league = null
                                        market = "1X2"
                                        day = "all"
                                        sportMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // A-Z league button
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier.clickable {
                            onOpenLeagueBrowser { selected ->
                                sport = selected.sport.slug
                                league = selected
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = "Leagues", modifier = Modifier.size(16.dp))
                            Text("Ligi", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Market dropdown
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { marketMenuOpen = true }
                        ) {
                            Text(
                                text = market,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        DropdownMenu(expanded = marketMenuOpen, onDismissRequest = { marketMenuOpen = false }) {
                            markets.forEach { mName ->
                                DropdownMenuItem(
                                    text = { Text(mName) },
                                    onClick = {
                                        market = mName
                                        marketMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // Date dropdown
                    Box {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.clickable { dateMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = "Tarehe", modifier = Modifier.size(16.dp))
                                if (day != "all") {
                                    Text(day.takeLast(5), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        DropdownMenu(expanded = dateMenuOpen, onDismissRequest = { dateMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Tarehe zote") },
                                onClick = { day = "all"; dateMenuOpen = false }
                            )
                            dates.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d) },
                                    onClick = { day = d; dateMenuOpen = false }
                                )
                            }
                        }
                    }

                    // Sync MoviOdds button
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier
                            .clickable(enabled = !moviOddsSyncing) { onSyncMoviOdds() }
                            .testTag("sync_moviodds_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (moviOddsSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = "Sync MoviOdds",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                league?.let { lg ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clickable { league = null }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(lg.name, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Filled.Close, contentDescription = "Clear league", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (hasBoosted) {
                    HorizontalDivider(color = ext.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show 1UP & 2UP", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = boosted, onCheckedChange = { boosted = it })
                    }
                    HorizontalDivider(color = ext.border)
                }
            }
        }

        when (matchesState) {
            is LoadState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is LoadState.Error -> item {
                Text(matchesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }
            is LoadState.Success -> if (rows.isEmpty()) {
                item {
                    Text(
                        text = "Hakuna mechi kwa chaguo hili.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(36.dp)
                    )
                }
            } else {
                items(rows, key = { it.id }) { match ->
                    UpcomingMatchCard(
                        match = match,
                        selections = selections,
                        onToggleOdd = onToggleOdd,
                        marketName = market,
                        boosted = boosted,
                        favorite = favoriteLeagues.contains(match.league.id),
                        onToggleFavorite = { onToggleFavorite(match.league.id) }
                    )
                }
            }
        }

        item {
            FooterComponent(
                settings = settings,
                lang = lang,
                onSetLang = onSetLang,
                onNavigate = onNavigate,
                onScrollToTop = { scope.launch { listState.animateScrollToItem(0) } }
            )
        }
    }
}

@Composable
fun LiveScreen(
    matchesState: LoadState<List<MatchRow>>,
    selections: List<Selection>,
    favoriteLeagues: Set<String>,
    settings: SiteSettings,
    lang: Lang,
    moviOddsSyncing: Boolean = false,
    onSyncMoviOdds: () -> Unit = {},
    onToggleOdd: (Selection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenLeagueBrowser: ((League) -> Unit) -> Unit,
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var selectedLeague by remember { mutableStateOf<League?>(null) }

    val allLive = remember(matchesState, search, selectedLeague) {
        val term = search.trim().lowercase(Locale.ROOT)
        ((matchesState as? LoadState.Success)?.data.orEmpty())
            .filter { it.status == "live" }
            .filter { selectedLeague == null || it.league.id == selectedLeague?.id }
            .filter { m ->
                term.isEmpty() || listOf(m.home.name, m.away.name, m.league.name, m.league.country ?: "")
                    .any { it.lowercase(Locale.ROOT).contains(term) }
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(ext.live))
                        Text(
                            text = "LIVE MATCHES (${allLive.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .clickable { onNavigate(Routes.SCORES) }
                                .testTag("live_open_scores_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Leaderboard,
                                    contentDescription = "Scores & Tables",
                                    tint = ext.gold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text("Tables", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .clickable(enabled = !moviOddsSyncing) { onSyncMoviOdds() }
                                .testTag("live_sync_moviodds_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (moviOddsSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = "Sync MoviOdds",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text("Odds", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.clickable { onOpenLeagueBrowser { selectedLeague = it } }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(selectedLeague?.name ?: "Ligi zote", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Tafuta mechi au ligi…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("live_search_input")
                )

                selectedLeague?.let {
                    TextButton(onClick = { selectedLeague = null }) {
                        Text("Ondoa kichujio: ${it.name}")
                    }
                }
            }
        }

        when (matchesState) {
            is LoadState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is LoadState.Error -> item {
                Text(matchesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }
            is LoadState.Success -> if (allLive.isEmpty()) {
                item {
                    Text(
                        text = "Hakuna mechi za moja kwa moja kwa sasa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(36.dp)
                    )
                }
            } else {
                item {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        LeagueGroupedMatchList(
                            rows = allLive,
                            selections = selections,
                            onToggleOdd = onToggleOdd,
                            favoriteLeagues = favoriteLeagues,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }
            }
        }

        item {
            FooterComponent(
                settings = settings,
                lang = lang,
                onSetLang = onSetLang,
                onNavigate = onNavigate,
                onScrollToTop = { scope.launch { listState.animateScrollToItem(0) } }
            )
        }
    }
}

@Composable
fun SearchScreen(
    matchesState: LoadState<List<MatchRow>>,
    selections: List<Selection>,
    onToggleOdd: (Selection) -> Unit
) {
    val ext = LocalWinPariColors.current
    var query by remember { mutableStateOf("") }
    val all = (matchesState as? LoadState.Success)?.data.orEmpty()
    val filtered = remember(all, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) all.take(25)
        else all.filter { m ->
            listOf(m.home.name, m.away.name, m.league.name, m.league.country ?: "")
                .any { it.lowercase(Locale.ROOT).contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Tafuta mechi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Timu, ligi au nchi…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("search_matches_input")
            )
        }

        when (matchesState) {
            is LoadState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is LoadState.Error -> item {
                Text(matchesState.message, color = MaterialTheme.colorScheme.error)
            }
            is LoadState.Success -> if (filtered.isEmpty()) {
                item {
                    Text(
                        text = "Hakuna mechi iliyopatikana.",
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { m ->
                    MatchCard(
                        match = m,
                        selections = selections,
                        onToggleOdd = onToggleOdd
                    )
                }
            }
        }
    }
}
