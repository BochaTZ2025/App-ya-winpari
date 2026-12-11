package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.Lang
import com.example.domain.League
import com.example.domain.MatchFilterHelper
import com.example.domain.MatchRow
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.ui.LoadState
import com.example.ui.components.LeagueGroupedMatchList
import com.example.ui.components.MatchCard
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch

private data class HomeTile(val route: String, val title: String, @DrawableRes val resId: Int)

private val HOME_TILES = listOf(
    HomeTile(Routes.SCORES, "Scores", R.drawable.img_hero_stadium),
    HomeTile(Routes.CASINO, "Lucky Games", R.drawable.img_casino_fruits),
    HomeTile(Routes.VIRTUALS, "Virtuals", R.drawable.img_casino_lion),
    HomeTile(Routes.UPCOMING, "Football", R.drawable.img_hero_stadium),
    HomeTile(Routes.AVIATOR, "Aviator", R.drawable.img_aviator_cover),
    HomeTile(Routes.CASINO, "Casino", R.drawable.img_casino_roulette),
    HomeTile(Routes.PROMOTIONS, "Ofa", R.drawable.img_casino_golden7)
)

private val BAND_SPORTS = listOf(
    "football" to "Football",
    "basketball" to "Basketball",
    "tennis" to "Tennis",
    "hockey" to "Hockey",
    "handball" to "Handball",
    "american_football" to "NFL",
    "baseball" to "Baseball",
    "efootball" to "eFootball"
)

private data class QuickShortcut(val route: String, val label: String, val icon: ImageVector)

@Composable
fun HomeScreen(
    matchesState: LoadState<List<MatchRow>>,
    selections: List<Selection>,
    favoriteLeagues: Set<String>,
    settings: SiteSettings,
    lang: Lang,
    onToggleOdd: (Selection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenLeagueBrowser: ((League) -> Unit) -> Unit,
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val rows = (matchesState as? LoadState.Success)?.data.orEmpty()

    var featuredTab by remember { mutableStateOf("Matches") }
    var featuredLeagueId by remember { mutableStateOf<String?>(null) }

    val featuredLeagues = remember(rows) {
        rows.map { it.league }.distinctBy { it.id }.take(12)
    }
    val featuredPicks = remember(rows, featuredLeagueId) {
        rows.filter { (featuredLeagueId == null || it.league.id == featuredLeagueId) && it.markets.any { k -> k.odds.isNotEmpty() } }
            .sortedByDescending { it.status == "live" }
            .take(4)
    }

    val quickShortcuts = listOf(
        QuickShortcut(Routes.UPCOMING, "All Sports", Icons.Filled.SportsSoccer),
        QuickShortcut(Routes.LIVE, "Live", Icons.Filled.LiveTv),
        QuickShortcut(Routes.SCORES, "Scores", Icons.Filled.Leaderboard),
        QuickShortcut(Routes.BETSLIP, "Load Code", Icons.Filled.Receipt),
        QuickShortcut(Routes.AVIATOR, "Aviator", Icons.Filled.FlightTakeoff),
        QuickShortcut(Routes.VIRTUALS, "Virtuals", Icons.Filled.SportsEsports),
        QuickShortcut(Routes.PROMOTIONS, "Ofa", Icons.Filled.CardGiftcard)
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Discovery hero tiles
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HOME_TILES, key = { it.title }) { tile ->
                    Box(
                        modifier = Modifier
                            .width(126.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigate(tile.route) }
                            .testTag("home_tile_${tile.title.lowercase()}")
                    ) {
                        Image(
                            painter = painterResource(tile.resId),
                            contentDescription = tile.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )
                        Text(
                            text = tile.title,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        )
                    }
                }
            }
        }

        // Quick icon bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                quickShortcuts.forEach { item ->
                    Column(
                        modifier = Modifier
                            .clickable { onNavigate(item.route) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = ext.mutedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText,
                            maxLines = 1
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border)
        }

        // 3-column Quick Action Bar
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    Routes.UPCOMING to "Mpira\nwa leo",
                    Routes.UPCOMING to "Mechi\nzijazo",
                    "${Routes.UPCOMING}?sport=football" to "Football\nLigi zote"
                ).forEachIndexed { idx, (route, label) ->
                    if (idx > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(54.dp)
                                .background(ext.border)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(route) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(ext.nav)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border)
        }

        // Featured section
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Featured",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    listOf("Matches", "Games", "Codes").forEach { tab ->
                        val active = featuredTab == tab
                        TextButton(onClick = { featuredTab = tab }) {
                            Text(
                                text = tab,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.primary else ext.mutedText
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onOpenLeagueBrowser { league ->
                                featuredTab = "Matches"
                                featuredLeagueId = league.id
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Filter by league")
                    }
                }
                HorizontalDivider(color = ext.border)

                when (featuredTab) {
                    "Matches" -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = if (featuredLeagueId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { featuredLeagueId = null }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = if (featuredLeagueId == null) MaterialTheme.colorScheme.onPrimary else ext.gold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "All",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (featuredLeagueId == null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            featuredLeagues.forEach { lg ->
                                val selected = featuredLeagueId == lg.id
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable { featuredLeagueId = lg.id }
                                ) {
                                    Text(
                                        text = "${lg.sport.icon ?: "⚽"} ${lg.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        when (matchesState) {
                            is LoadState.Loading -> Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator() }
                            is LoadState.Error -> Text(
                                text = matchesState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                            is LoadState.Success -> if (featuredPicks.isEmpty()) {
                                Text(
                                    text = "Hakuna mechi kwa sasa.",
                                    color = ext.mutedText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(featuredPicks, key = { it.id }) { m ->
                                        Box(modifier = Modifier.width(305.dp)) {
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
                    }
                    "Games" -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(HOME_TILES.filter { it.title in listOf("Aviator", "Casino", "Virtuals") }) { tile ->
                                Box(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .height(78.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onNavigate(tile.route) }
                                ) {
                                    Image(
                                        painter = painterResource(tile.resId),
                                        contentDescription = tile.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.45f))
                                    )
                                    Text(
                                        text = tile.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                    "Codes" -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Code za mikeka",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.mutedText
                            )
                            Button(onClick = { onNavigate(Routes.BETSLIP) }) {
                                Icon(Icons.Filled.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Load Code")
                            }
                        }
                    }
                }
            }
        }

        // Live Band
        item {
            Spacer(modifier = Modifier.height(10.dp))
            HomeSportsBand(
                title = "Live",
                status = "live",
                rows = rows,
                loading = matchesState is LoadState.Loading,
                selections = selections,
                favoriteLeagues = favoriteLeagues,
                onToggleOdd = onToggleOdd,
                onToggleFavorite = onToggleFavorite,
                onOpenLeagueBrowser = onOpenLeagueBrowser,
                onViewAll = { onNavigate(Routes.LIVE) }
            )
        }

        // Upcoming Band
        item {
            Spacer(modifier = Modifier.height(10.dp))
            HomeSportsBand(
                title = "Sports",
                status = "upcoming",
                rows = rows,
                loading = matchesState is LoadState.Loading,
                selections = selections,
                favoriteLeagues = favoriteLeagues,
                onToggleOdd = onToggleOdd,
                onToggleFavorite = onToggleFavorite,
                onOpenLeagueBrowser = onOpenLeagueBrowser,
                onViewAll = { onNavigate(Routes.UPCOMING) }
            )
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
private fun HomeSportsBand(
    title: String,
    status: String,
    rows: List<MatchRow>,
    loading: Boolean,
    selections: List<Selection>,
    favoriteLeagues: Set<String>,
    onToggleOdd: (Selection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenLeagueBrowser: ((League) -> Unit) -> Unit,
    onViewAll: () -> Unit
) {
    val ext = LocalWinPariColors.current
    var sport by remember { mutableStateOf("football") }
    var market by remember { mutableStateOf("1X2") }
    var leagueFilter by remember { mutableStateOf<League?>(null) }

    val list = remember(rows, status, sport, leagueFilter) {
        MatchFilterHelper.homeMatchRows(rows, status, sport, leagueFilter?.id)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                BAND_SPORTS.forEach { (slug, label) ->
                    val selected = sport == slug
                    TextButton(onClick = { sport = slug; leagueFilter = null }) {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.mutedText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border)

            if (status == "upcoming") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = leagueFilter?.name ?: "Highlights",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (leagueFilter != null) {
                            TextButton(onClick = { leagueFilter = null }) { Text("All") }
                        }
                        TextButton(onClick = onViewAll) { Text("Today") }
                        IconButton(onClick = { onOpenLeagueBrowser { leagueFilter = it } }) {
                            Icon(Icons.Filled.Tune, contentDescription = "Select league")
                        }
                    }
                }
                HorizontalDivider(color = ext.border)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("1X2", "Over/Under", "DC", "1st Half").forEach { m ->
                    val selected = market == m
                    TextButton(onClick = { market = m }) {
                        Text(
                            text = m,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.mutedText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border)

            Column(modifier = Modifier.padding(10.dp)) {
                if (loading && list.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                } else if (list.isEmpty()) {
                    Text(
                        text = "Hakuna mechi kwa sasa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    LeagueGroupedMatchList(
                        rows = list,
                        selections = selections,
                        onToggleOdd = onToggleOdd,
                        preferredMarket = market,
                        favoriteLeagues = favoriteLeagues,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onViewAll)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mechi zote",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
