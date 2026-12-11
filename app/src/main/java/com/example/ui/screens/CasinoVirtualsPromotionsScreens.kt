package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.BonusCampaign
import com.example.domain.BonusProgress
import com.example.domain.CasinoGame
import com.example.domain.CasinoPlayRecord
import com.example.domain.Lang
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MoneyFormatter
import com.example.domain.Promotion
import com.example.domain.SiteSettings
import com.example.domain.TimeFormatter
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@DrawableRes
private fun casinoFallbackDrawable(title: String, imageUrl: String?): Int? {
    val s = "$title ${imageUrl.orEmpty()}".lowercase(Locale.ROOT)
    return when {
        s.contains("aviator") -> R.drawable.img_casino_aviator
        s.contains("blackjack") -> R.drawable.img_casino_blackjack
        s.contains("fruit") -> R.drawable.img_casino_fruits
        s.contains("golden") || s.contains("777") -> R.drawable.img_casino_golden7
        s.contains("jetx") -> R.drawable.img_casino_jetx
        s.contains("lion") -> R.drawable.img_casino_lion
        s.contains("roulette") -> R.drawable.img_casino_roulette
        s.contains("wheel") -> R.drawable.img_casino_wheel
        else -> null
    }
}

private fun casinoRtpBadge(gameId: String): String = when (gameId) {
    "cg-blackjack" -> "99.5% RTP"
    "cg-roulette" -> "97.3% RTP"
    "cg-aviator", "cg-jetx" -> "97.0% RTP"
    "cg-fruits" -> "96.5% RTP"
    "cg-lion" -> "96.4% RTP"
    "cg-golden7" -> "96.2% RTP"
    else -> "96.0% RTP"
}

private fun openCasinoGame(
    game: CasinoGame,
    context: android.content.Context,
    onNavigate: (String) -> Unit
) {
    when {
        game.id == "cg-aviator" || (game.gameUrl == "/aviator" && game.id != "cg-jetx") -> onNavigate(Routes.AVIATOR)
        !game.gameUrl.isNullOrBlank() && game.gameUrl.startsWith("http") -> {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(game.gameUrl)))
            }
        }
        else -> onNavigate("${Routes.CASINO_PLAY}/${game.id}")
    }
}

@Composable
fun CasinoScreen(
    repo: WinPariRepository,
    session: AuthSession?,
    casinoPlays: List<CasinoPlayRecord>,
    liveFeed: List<LiveCasinoFeedRow>,
    currency: String,
    settings: SiteSettings,
    lang: Lang,
    soundEnabled: Boolean = true,
    onToggleSound: (Boolean) -> Unit = {},
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW

    var activeTab by remember { mutableStateOf("games") } // "games" | "history" | "players"
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var games by remember { mutableStateOf<List<CasinoGame>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        loading = true
        runCatching { repo.fetchCasinoGames() }.onSuccess { games = it }
        loading = false
    }

    val filtered = remember(games, category, search) {
        games.filter { g ->
            when (category) {
                "All", "Home" -> true
                "Crash" -> g.id in listOf("cg-aviator", "cg-jetx")
                "Table" -> g.id in listOf("cg-blackjack", "cg-roulette", "cg-wheel")
                "Slots" -> g.id in listOf("cg-golden7", "cg-fruits", "cg-lion")
                else -> g.category.equals(category, ignoreCase = true)
            }
        }.filter { g ->
            g.title.lowercase(Locale.ROOT).contains(search.trim().lowercase(Locale.ROOT))
        }
    }

    val categories = listOf(
        "All" to Icons.Filled.SportsEsports,
        "Crash" to Icons.Filled.FlightTakeoff,
        "Table" to Icons.Filled.Star,
        "Slots" to Icons.Filled.Bolt,
        "Popular" to Icons.Filled.Star,
        "Hot" to Icons.Filled.LocalFireDepartment
    )

    fun launchByGameId(gid: String) {
        if (gid == "cg-aviator") onNavigate(Routes.AVIATOR)
        else onNavigate("${Routes.CASINO_PLAY}/$gid")
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Surface(
                color = ext.aviatorBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("WINPARI ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White)
                                Text("VIP CASINO", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = ext.gold)
                            }
                            Text(
                                text = if (sw) "Michezo Halisi · Malipo ya Papo Hapo · Hadi 99.5% RTP" else "Provably Fair · Instant Payouts · Up to 99.5% RTP",
                                color = ext.aviatorMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (soundEnabled) ext.gold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (soundEnabled) ext.gold.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .clickable { onToggleSound(!soundEnabled) }
                                    .testTag("casino_lobby_sound_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                        contentDescription = if (soundEnabled) "Mute casino sounds" else "Enable casino sounds",
                                        tint = if (soundEnabled) ext.gold else ext.aviatorMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (soundEnabled) (if (sw) "SAUTI" else "SOUND") else (if (sw) "KIMYA" else "MUTED"),
                                        color = if (soundEnabled) ext.gold else ext.aviatorMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Surface(
                                color = ext.aviatorGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, ext.aviatorGreen.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(ext.aviatorGreen))
                                    Text(
                                        text = "${liveFeed.size} LIVE",
                                        color = ext.aviatorGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    // Top Section Tabs: Games | My History | Live Players
                    Surface(
                        color = ext.aviatorPanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                "games" to if (sw) "Michezo (8)" else "Games (8)",
                                "history" to if (sw) "Historia (${casinoPlays.size})" else "History (${casinoPlays.size})",
                                "players" to if (sw) "Wachezaji (${liveFeed.size})" else "Players (${liveFeed.size})"
                            ).forEach { (tabId, label) ->
                                val selected = activeTab == tabId
                                Surface(
                                    color = if (selected) ext.gold else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier.weight(1f).clickable { activeTab = tabId }.testTag("casino_tab_$tabId")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) ext.goldForeground else Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (activeTab) {
            "history" -> {
                item {
                    CasinoHistorySection(
                        plays = casinoPlays,
                        currency = currency,
                        lang = lang,
                        signedIn = session != null,
                        onPlayGame = ::launchByGameId,
                        onLogin = { onNavigate("${Routes.AUTH}?mode=login") }
                    )
                }
            }
            "players" -> {
                item {
                    LiveCasinoPlayersSection(
                        feed = liveFeed,
                        currency = currency,
                        lang = lang,
                        onPlayGame = ::launchByGameId
                    )
                }
            }
            else -> {
                item {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text(if (sw) "Tafuta mchezo wa kasino…" else "Search casino games…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("casino_search_input")
                        )

                        // Aviator Pro Hero Feature Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, ext.gold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(192.dp)
                                .clickable { onNavigate(Routes.AVIATOR) }
                                .testTag("casino_aviator_feature")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(R.drawable.img_aviator_cover),
                                    contentDescription = "Ndege nyekundu ya Aviator ikipaa juu ya mawingu",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0xE6080B14), Color(0x99080B14), Color(0x22080B14))
                                            )
                                        )
                                )
                                Surface(
                                    color = ext.aviatorGreen.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        Text("AUTO BET + CASHOUT", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                                Column(
                                    modifier = Modifier.align(Alignment.CenterStart).padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(color = ext.gold.copy(alpha = 0.22f), shape = RoundedCornerShape(50)) {
                                        Text(
                                            text = "CRASH ARENA · 97.0% RTP",
                                            color = ext.gold,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = "AVIATOR",
                                        color = Color.White,
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.Black,
                                        fontStyle = FontStyle.Italic
                                    )
                                    Text(
                                        text = if (sw) "Dual Dau · Auto Bet · Hadi 50,000,000 $currency" else "Dual Panels · Auto Bet · Up to 50M Payout",
                                        color = Color.White.copy(alpha = 0.8f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = { onNavigate(Routes.AVIATOR) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Filled.FlightTakeoff, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (sw) "Fungua Aviator" else "Open Aviator", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Category pills
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { (label, icon) ->
                            val selected = category == label
                            Surface(
                                color = if (selected) ext.gold else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, if (selected) ext.gold else ext.border),
                                modifier = Modifier.clickable { category = label }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (selected) ext.goldForeground else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) ext.goldForeground else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = ext.border)
                }

                // Games grid (2 columns for premium luxury casino look)
                item {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (sw) "Michezo ya Kasino (${filtered.size})" else "Casino Tables & Slots (${filtered.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text("Provably Fair", color = ext.gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        if (loading) {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else if (filtered.isEmpty()) {
                            Text(
                                text = if (sw) "Hakuna michezo bado." else "No games match your filter.",
                                color = ext.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            )
                        } else {
                            filtered.chunked(2).forEach { rowGames ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowGames.forEach { game ->
                                        CasinoGameCard(
                                            game = game,
                                            modifier = Modifier.weight(1f),
                                            onClick = { openCasinoGame(game, context, onNavigate) }
                                        )
                                    }
                                    if (rowGames.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Live Players Section inside Games Lobby
                item {
                    LiveCasinoPlayersSection(
                        feed = liveFeed,
                        currency = currency,
                        lang = lang,
                        onPlayGame = ::launchByGameId
                    )
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        HorizontalDivider(color = ext.border)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("18+ · Cheza kwa uwajibikaji · Provably Fair Room Engine", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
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
private fun CasinoGameCard(
    game: CasinoGame,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val localRes = remember(game) { casinoFallbackDrawable(game.title, game.imageUrl) }

    Surface(
        color = ext.aviatorPanel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.28f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.22f)) {
                when {
                    localRes != null -> Image(
                        painter = painterResource(localRes),
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    !game.imageUrl.isNullOrBlank() && game.imageUrl.startsWith("http") -> AsyncImage(
                        model = game.imageUrl,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Text(
                        text = game.category.uppercase(Locale.ROOT),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.5f)),
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    Text(
                        text = casinoRtpBadge(game.id),
                        color = ext.gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = game.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = ext.gold,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ext.goldForeground, modifier = Modifier.size(12.dp))
                        Text("PLAY", color = ext.goldForeground, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun PromotionsScreen(
    repo: WinPariRepository,
    session: AuthSession?,
    settings: SiteSettings,
    lang: Lang,
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onSetLang: (Lang) -> Unit
) {
    val ext = LocalWinPariColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var promos by remember { mutableStateOf<List<Promotion>>(emptyList()) }
    var campaigns by remember { mutableStateOf<List<BonusCampaign>>(emptyList()) }
    var myBonuses by remember { mutableStateOf<List<BonusProgress>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var promoInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var selectedCampaign by remember { mutableStateOf<BonusCampaign?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            runCatching { repo.fetchPromotions() }.onSuccess { promos = it }
            runCatching { repo.fetchBonusCampaigns() }.onSuccess { campaigns = it }
            session?.let { s ->
                runCatching { repo.fetchMyBonuses(s) }.onSuccess { myBonuses = it }
            } ?: run { myBonuses = emptyList() }
            loading = false
        }
    }

    LaunchedEffect(session?.userId) { reload() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Promotions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "Bonus funds are kept separate from cash and can only be withdrawn after the wagering requirement is met.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )

                if (loading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                // My Active Bonuses
                if (session != null && myBonuses.isNotEmpty()) {
                    Text("My bonuses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    myBonuses.forEach { b ->
                        val ratio = if (b.wageringRequired > 0) (b.wagered / b.wageringRequired).coerceIn(0.0, 1.0) else 1.0
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.title, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${MoneyFormatter.money(b.amount, "TSh")} · ${b.status} · expires ${TimeFormatter.shortDate(b.expiresAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.mutedText
                                        )
                                    }
                                    if (b.status == "active") {
                                        Button(
                                            enabled = ratio >= 1.0 && !busy,
                                            onClick = {
                                                scope.launch {
                                                    busy = true
                                                    runCatching { repo.releaseBonus(session, b.claimId) }
                                                        .onSuccess { st ->
                                                            onShowToast(if (st == "completed") "Bonus moved to your cash balance" else "This bonus has expired")
                                                            onRefreshWallet()
                                                            reload()
                                                        }
                                                        .onFailure { onShowToast(it.message ?: "Error") }
                                                    busy = false
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground)
                                        ) {
                                            Text("Move to cash")
                                        }
                                    }
                                }
                                if (b.status == "active") {
                                    LinearProgressIndicator(
                                        progress = { ratio.toFloat() },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Text(
                                        text = "Wagered ${MoneyFormatter.money(b.wagered, "TSh")} of ${MoneyFormatter.money(b.wageringRequired, "TSh")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }

                // Bonus Campaigns
                campaigns.forEach { c ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(c.kind.replace("_", " ").uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(c.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(c.description, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                            val highlight = buildString {
                                append(if (c.kind == "deposit") "${c.depositPct}% of your deposit" else MoneyFormatter.money(c.fixedAmount, "TSh"))
                                if (c.maxBonus > 0) append(" (max ${MoneyFormatter.money(c.maxBonus, "TSh")})")
                            }
                            Text(highlight, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { selectedCampaign = c }) {
                                Text(if (session != null) "View terms & claim" else "View terms")
                            }
                        }
                    }
                }

                // Promo Code Redeem
                if (session != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Have a promo code?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = promoInput,
                                    onValueChange = { promoInput = it },
                                    placeholder = { Text("Enter code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("promo_code_input")
                                )
                                Button(
                                    enabled = promoInput.trim().length >= 3 && !busy,
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            runCatching { repo.claimBonus(session, null, promoInput.trim()) }
                                                .onSuccess { amt ->
                                                    onShowToast("Bonus of ${MoneyFormatter.money(amt, "TSh")} added to your bonus balance")
                                                    promoInput = ""
                                                    onRefreshWallet()
                                                    reload()
                                                }
                                                .onFailure { onShowToast(it.message ?: "Code haipo") }
                                            busy = false
                                        }
                                    },
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Text("Redeem")
                                }
                            }
                        }
                    }
                }

                // Promotions list
                promos.forEach { p ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!p.badge.isNullOrBlank()) {
                                Surface(color = ext.gold, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = p.badge,
                                        color = ext.goldForeground,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(p.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(p.description, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }
                }

                if (!loading && promos.isEmpty() && campaigns.isEmpty()) {
                    Text("No promotions right now.", color = ext.mutedText)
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

    selectedCampaign?.let { c ->
        Dialog(onDismissRequest = { selectedCampaign = null }) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(c.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(c.terms.ifBlank { c.description }, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Minimum deposit ${MoneyFormatter.money(c.minDeposit, "TSh")} · Wager ${c.wageringMultiplier}x the bonus · Valid ${c.expiryDays} days",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    if (session != null) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching { repo.claimBonus(session, c.id, null) }
                                        .onSuccess { amt ->
                                            onShowToast("Bonus of ${MoneyFormatter.money(amt, "TSh")} added to your bonus balance")
                                            selectedCampaign = null
                                            onRefreshWallet()
                                            reload()
                                        }
                                        .onFailure { onShowToast(it.message ?: "Claim failed") }
                                    busy = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("I accept the terms — claim", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("Log in to claim this offer.", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
