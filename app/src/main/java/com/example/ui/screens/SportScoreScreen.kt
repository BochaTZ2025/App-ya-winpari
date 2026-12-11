package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WinPariRepository
import com.example.data.remote.SportScoreClient
import com.example.data.remote.SportScoreLeaguePreset
import com.example.data.remote.SportScoreMatch
import com.example.data.remote.SportScoreMatchDetail
import com.example.data.remote.SportScoreStandingRow
import com.example.data.remote.SportScoreTopScorer
import com.example.domain.Lang
import com.example.domain.SiteSettings
import com.example.domain.TimeFormatter
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch

private val SPORTSCORE_SPORTS = listOf(
    "football" to "⚽ Football",
    "basketball" to "🏀 Basketball",
    "tennis" to "🎾 Tennis",
    "cricket" to "🏏 Cricket"
)

@Composable
fun SportScoreScreen(
    repo: WinPariRepository,
    settings: SiteSettings,
    lang: Lang,
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Scores, 1=Standings, 2=Top Scorers
    var selectedSport by remember { mutableStateOf("football") }
    var statusFilter by remember { mutableStateOf("all") } // "all" | "inprogress" | "notstarted" | "finished"
    var selectedLeague by remember { mutableStateOf(SportScoreClient.POPULAR_LEAGUES.first()) }

    var loadingMatches by remember { mutableStateOf(true) }
    var matchesError by remember { mutableStateOf<String?>(null) }
    var matches by remember { mutableStateOf<List<SportScoreMatch>>(emptyList()) }

    var loadingTable by remember { mutableStateOf(false) }
    var tableError by remember { mutableStateOf<String?>(null) }
    var standings by remember { mutableStateOf<List<SportScoreStandingRow>>(emptyList()) }
    var topScorers by remember { mutableStateOf<List<SportScoreTopScorer>>(emptyList()) }

    var detailLoading by remember { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<SportScoreMatchDetail?>(null) }

    fun loadMatches() {
        scope.launch {
            loadingMatches = true
            matchesError = null
            runCatching { repo.fetchSportScoreMatches(selectedSport, 50) }
                .onSuccess { matches = it }
                .onFailure { matchesError = it.message ?: "Failed to load SportScore matches" }
            loadingMatches = false
        }
    }

    fun loadLeagueStats(preset: SportScoreLeaguePreset) {
        scope.launch {
            loadingTable = true
            tableError = null
            runCatching {
                val st = repo.fetchSportScoreStandings(preset.sport, preset.slug)
                val sc = runCatching { repo.fetchSportScoreTopScorers(preset.sport, preset.slug) }.getOrDefault(emptyList())
                st to sc
            }.onSuccess { (st, sc) ->
                standings = st
                topScorers = sc
            }.onFailure {
                tableError = it.message ?: "Failed to load standings"
            }
            loadingTable = false
        }
    }

    LaunchedEffect(selectedSport) {
        loadMatches()
    }

    LaunchedEffect(selectedLeague, selectedTab) {
        if (selectedTab in listOf(1, 2)) {
            loadLeagueStats(selectedLeague)
        }
    }

    val filteredMatches = remember(matches, statusFilter) {
        when (statusFilter) {
            "inprogress" -> matches.filter { it.status == "inprogress" }
            "notstarted" -> matches.filter { it.status == "notstarted" }
            "finished" -> matches.filter { it.status == "finished" }
            else -> matches.sortedBy {
                when (it.status) {
                    "inprogress" -> 0
                    "notstarted" -> 1
                    else -> 2
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Header banner
        item {
            Surface(color = ext.accountBg) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = ext.gold)
                            Text(
                                text = if (sw) "Matokeo & Misimamo" else "Live Scores & Tables",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = if (sw) "Takwimu za moja kwa moja, ratiba na wafungaji bora" else "Real-time scores, match timelines & league tables",
                            color = ext.accountMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = {
                            if (selectedTab == 0) loadMatches() else loadLeagueStats(selectedLeague)
                        },
                        modifier = Modifier.testTag("scores_refresh_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh SportScore", tint = Color.White)
                    }
                }
            }
        }

        // Top mode tabs: Scores / Standings / Top Scorers
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to (if (sw) "Mechi & Matokeo" else "Live Scores"),
                    1 to (if (sw) "Msimamo" else "Standings"),
                    2 to (if (sw) "Wafungaji" else "Top Scorers")
                ).forEach { (idx, label) ->
                    val selected = selectedTab == idx
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = idx }
                            .testTag("scores_tab_$idx")
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = ext.border)
        }

        if (selectedTab == 0) {
            // Sport selector pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SPORTSCORE_SPORTS.forEach { (slug, label) ->
                        val active = selectedSport == slug
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else ext.border),
                            modifier = Modifier.clickable { selectedSport = slug }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "all" to (if (sw) "Zote" else "All"),
                        "inprogress" to "Live",
                        "notstarted" to (if (sw) "Zijazo" else "Upcoming"),
                        "finished" to "FT"
                    ).forEach { (key, label) ->
                        val active = statusFilter == key
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else ext.border),
                            modifier = Modifier.clickable { statusFilter = key }
                        ) {
                            Text(
                                text = label,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            when {
                loadingMatches -> item {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                matchesError != null -> item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(matchesError!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        TextButton(onClick = { loadMatches() }) {
                            Text(if (sw) "Jaribu tena" else "Retry")
                        }
                    }
                }
                filteredMatches.isEmpty() -> item {
                    Text(
                        text = if (sw) "Hakuna mechi kwa chaguo hili." else "No matches found for this filter.",
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
                else -> {
                    items(filteredMatches, key = { "${it.sport}-${it.uniqueKey}" }) { m ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .clickable {
                                    scope.launch {
                                        detailLoading = true
                                        activeDetail = runCatching {
                                            repo.fetchSportScoreMatchDetail(m.sport, m.id, m.slug, m)
                                        }.getOrElse {
                                            SportScoreMatchDetail(m, emptyList(), emptyList(), emptyList(), emptyList())
                                        }
                                        detailLoading = false
                                    }
                                }
                                .testTag("sportscore_match_${m.uniqueKey}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = listOf(m.competitionCountry, m.competitionName).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    when (m.status) {
                                        "inprogress" -> Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.live))
                                            Text(
                                                text = m.timer ?: "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ext.live
                                            )
                                        }
                                        "finished" -> Text(
                                            text = "FT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ext.mutedText
                                        )
                                        else -> Text(
                                            text = if (m.kickoffIso.isNotBlank()) TimeFormatter.kickoff(m.kickoffIso) else "Scheduled",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.mutedText
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(m.homeName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(m.awayName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (m.homeScore != null && m.awayScore != null) {
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = m.homeScore.toString(),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (m.status == "inprogress") ext.live else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = m.awayScore.toString(),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (m.status == "inprogress") ext.live else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // League preset pills for Standings & Top Scorers
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SportScoreClient.POPULAR_LEAGUES.forEach { preset ->
                        val active = selectedLeague.slug == preset.slug
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else ext.border),
                            modifier = Modifier.clickable { selectedLeague = preset }
                        ) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            when {
                loadingTable -> item {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                tableError != null -> item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(tableError!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        TextButton(onClick = { loadLeagueStats(selectedLeague) }) {
                            Text(if (sw) "Jaribu tena" else "Retry")
                        }
                    }
                }
                selectedTab == 1 -> {
                    if (standings.isEmpty()) {
                        item {
                            Text(
                                text = if (sw) "Hakuna msimamo kwa ligi hii." else "No standings available for this league.",
                                color = ext.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(32.dp)
                            )
                        }
                    } else {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                                    Text("Team", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("P", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("W", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("D", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("L", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("GD", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
                                    Text("PTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                                }
                            }
                        }
                        items(standings, key = { "${it.rank}-${it.teamName}" }) { row ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, ext.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = row.rank.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.rank <= 4) MaterialTheme.colorScheme.primary else ext.mutedText,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    Text(
                                        text = row.teamName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    Text(row.played.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text(row.won.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text(row.drawn.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text(row.lost.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text(
                                        text = if (row.goalDiff > 0) "+${row.goalDiff}" else row.goalDiff.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    Text(
                                        text = row.points.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(34.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (topScorers.isEmpty()) {
                        item {
                            Text(
                                text = if (sw) "Hakuna takwimu za wafungaji kwa ligi hii." else "No top scorers data available for this league.",
                                color = ext.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(32.dp)
                            )
                        }
                    } else {
                        items(topScorers, key = { "${it.rank}-${it.playerName}" }) { sc ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "#${sc.rank}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (sc.rank <= 3) ext.gold else ext.mutedText
                                        )
                                        Column {
                                            Text(sc.playerName, fontWeight = FontWeight.Bold)
                                            if (sc.teamName.isNotBlank()) {
                                                Text(sc.teamName, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.SportsSoccer, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text("${sc.goals}", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                        }
                                        if (sc.assists > 0) {
                                            Text("Ast: ${sc.assists}", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Visible Powered by SportScore attribution link (required by SportScore free-tier terms)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ext.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sportscore.com")))
                        }
                    }
                    .testTag("powered_by_sportscore_link")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ext.gold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Powered by SportScore",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("sportscore.com", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open SportScore",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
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
                onScrollToTop = {}
            )
        }
    }

    if (detailLoading) {
        AlertDialog(
            onDismissRequest = { detailLoading = false },
            title = { Text("Match Center") },
            text = {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            },
            confirmButton = {
                TextButton(onClick = { detailLoading = false }) { Text("Funga") }
            }
        )
    }

    activeDetail?.let { detail ->
        val m = detail.match
        AlertDialog(
            onDismissRequest = { activeDetail = null },
            title = {
                Column {
                    Text(m.competitionName, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    Text("${m.homeName} vs ${m.awayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (m.homeScore ?: "-").toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = m.timer ?: m.status.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (m.status == "inprogress") ext.live else ext.mutedText
                            )
                            Text(
                                text = (m.awayScore ?: "-").toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (detail.incidents.isNotEmpty()) {
                        Text("Matukio (Timeline)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        detail.incidents.forEach { inc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${inc.minute}' ${inc.type.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = listOf(inc.player, inc.detail).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (detail.stats.isNotEmpty()) {
                        HorizontalDivider(color = ext.border)
                        Text("Takwimu (Stats)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        detail.stats.forEach { st ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(st.homeValue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text(st.label, color = ext.mutedText, style = MaterialTheme.typography.bodySmall)
                                Text(st.awayValue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (detail.homeLineup.isNotEmpty() || detail.awayLineup.isNotEmpty()) {
                        HorizontalDivider(color = ext.border)
                        Text("Vikosi (Lineups)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.homeName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                detail.homeLineup.take(11).forEach { p ->
                                    Text(p, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.awayName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                detail.awayLineup.take(11).forEach { p ->
                                    Text(p, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (detail.incidents.isEmpty() && detail.stats.isEmpty() && detail.homeLineup.isEmpty()) {
                        Text(
                            text = if (sw) "Maelezo ya ziada hayajachapishwa bado kwa mechi hii." else "Detailed timeline and stats are not published yet for this match.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDetail = null }) { Text(if (sw) "Funga" else "Close") }
            }
        )
    }
}
