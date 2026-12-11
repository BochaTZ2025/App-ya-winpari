package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CasinoPlayRecord
import com.example.domain.Lang
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MoneyFormatter
import com.example.domain.TimeFormatter
import com.example.ui.theme.LocalWinPariColors
import java.util.Locale

@Composable
fun CasinoHistorySection(
    plays: List<CasinoPlayRecord>,
    currency: String,
    lang: Lang,
    signedIn: Boolean,
    onPlayGame: (String) -> Unit,
    onLogin: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val sw = lang == Lang.SW

    if (!signedIn) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ext.border),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = ext.gold, modifier = Modifier.size(36.dp))
                Text(
                    text = if (sw) "Ingia kuona historia ya michezo yako ya kasino" else "Sign in to view your casino play history",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onLogin) {
                    Text(if (sw) "Ingia / Jisajili" else "Login / Register")
                }
            }
        }
        return
    }

    var gameFilter by remember { mutableStateOf("all") }
    var outcomeFilter by remember { mutableStateOf("all") } // "all" | "wins" | "losses"

    val totalWagered = remember(plays) { plays.sumOf { it.stake } }
    val totalWon = remember(plays) { plays.sumOf { it.payout } }
    val winRatePct = remember(plays) {
        if (plays.isEmpty()) 0 else ((plays.count { it.payout > 0.0 } * 100.0) / plays.size).toInt()
    }
    val netProfit = totalWon - totalWagered

    val filtered = remember(plays, gameFilter, outcomeFilter) {
        plays.filter { p ->
            val matchGame = gameFilter == "all" || p.gameId == gameFilter
            val matchOutcome = when (outcomeFilter) {
                "wins" -> p.payout > 0.0
                "losses" -> p.payout <= 0.0
                else -> true
            }
            matchGame && matchOutcome
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real Statistics 2x2 VIP Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CasinoStatCard(
                label = if (sw) "Mizunguko" else "Rounds",
                value = "${plays.size} ($winRatePct% Win)",
                modifier = Modifier.weight(1f)
            )
            CasinoStatCard(
                label = if (sw) "Jumla ya Dau" else "Total Wagered",
                value = "$currency ${MoneyFormatter.intComma(totalWagered.toLong())}",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CasinoStatCard(
                label = if (sw) "Jumla Ushindi" else "Total Won",
                value = "$currency ${MoneyFormatter.intComma(totalWon.toLong())}",
                valueColor = ext.success,
                modifier = Modifier.weight(1f)
            )
            CasinoStatCard(
                label = if (sw) "Faida / Hasara" else "Net Profit / Loss",
                value = "${if (netProfit >= 0) "+" else "-"}$currency ${MoneyFormatter.intComma(kotlin.math.abs(netProfit).toLong())}",
                valueColor = if (netProfit >= 0) ext.success else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
        }

        // Game Filters
        val gameFilters = listOf(
            "all" to if (sw) "Zote" else "All Games",
            "cg-aviator" to "Aviator",
            "cg-jetx" to "JetX",
            "cg-blackjack" to "Blackjack",
            "cg-roulette" to "Roulette",
            "cg-golden7" to "Golden 777",
            "cg-fruits" to "Fruits",
            "cg-lion" to "Safari Lion",
            "cg-wheel" to "Wheel"
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            gameFilters.forEach { (id, label) ->
                val selected = gameFilter == id
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.border),
                    modifier = Modifier.clickable { gameFilter = id }.testTag("casino_history_game_$id")
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Outcome Filters
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "all" to if (sw) "Matokeo Yote" else "All Outcomes",
                "wins" to if (sw) "Ushindi Tu" else "Wins Only",
                "losses" to if (sw) "Hasara Tu" else "Losses Only"
            ).forEach { (k, label) ->
                val selected = outcomeFilter == k
                Surface(
                    color = if (selected) ext.gold else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { outcomeFilter = k }.testTag("casino_history_outcome_$k")
                ) {
                    Text(
                        text = label,
                        color = if (selected) ext.goldForeground else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Casino, contentDescription = null, tint = ext.mutedText, modifier = Modifier.size(30.dp))
                    Text(
                        text = if (sw) "Hakuna historia ya mchezo huu bado." else "No casino rounds recorded for this filter yet.",
                        color = ext.mutedText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.border)
            ) {
                Column {
                    filtered.forEachIndexed { idx, rec ->
                        if (idx > 0) HorizontalDivider(color = ext.border)
                        val won = rec.payout > 0.0
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(rec.gameTitle, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                                    if (rec.multiplier > 0.0) {
                                        Surface(
                                            color = if (won) ext.success.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.2fx", rec.multiplier),
                                                color = if (won) ext.success else ext.mutedText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(rec.outcomeSummary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${TimeFormatter.ticketTime(rec.createdAt)} · Dau ${MoneyFormatter.money(rec.stake, currency)}",
                                    color = ext.mutedText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (won) "+${MoneyFormatter.money(rec.payout, currency)}" else "-${MoneyFormatter.money(rec.stake, currency)}",
                                    color = if (won) ext.success else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Surface(
                                    color = ext.gold.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.clickable { onPlayGame(rec.gameId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ext.gold, modifier = Modifier.size(12.dp))
                                        Text(if (sw) "Cheza" else "Play", color = ext.gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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

private val AI_SAMPLE_HANDLES = listOf(
    "+255 71* *** 482",
    "+255 75* *** 913",
    "+255 68* *** 274",
    "+255 62* *** 509",
    "+255 76* *** 631",
    "+255 78* *** 148",
    "+255 74* *** 825",
    "+255 65* *** 390",
    "+255 73* *** 712",
    "+255 69* *** 564"
)

private val AI_ALLOWED_STAKES = listOf(
    5_000.0, 7_500.0, 10_000.0, 15_000.0, 20_000.0,
    25_000.0, 35_000.0, 50_000.0, 75_000.0, 100_000.0
)

private val AI_CASINO_GAMES = listOf(
    Triple("cg-aviator", "Aviator", "crash"),
    Triple("cg-jetx", "JetX Crash", "crash"),
    Triple("cg-blackjack", "VIP Blackjack", "blackjack"),
    Triple("cg-roulette", "Royal Roulette", "roulette"),
    Triple("cg-golden7", "Golden 777", "slots"),
    Triple("cg-fruits", "Fruit Fiesta", "slots"),
    Triple("cg-lion", "Safari Lion", "slots"),
    Triple("cg-wheel", "Lucky Wheel", "wheel")
)

private fun buildAiSampleFeed(
    tick: Int,
    filterGameId: String?,
    liveMultiplier: Double,
    roundFlying: Boolean,
    roundFlewAway: Boolean
): List<LiveCasinoFeedRow> {
    val seedBase = tick.toLong() * 31337L + (filterGameId?.hashCode()?.toLong() ?: 99L)
    val rng = Random(seedBase)
    val nowIso = java.time.Instant.now().toString()
    val targets = listOf(1.32, 1.58, 1.92, 2.25, 2.80, 3.45, 4.20, 5.60, 7.40, 11.20)

    return AI_SAMPLE_HANDLES.mapIndexed { idx, handle ->
        val stake = AI_ALLOWED_STAKES[rng.nextInt(AI_ALLOWED_STAKES.size)].coerceIn(5_000.0, 100_000.0)
        val gameInfo = if (filterGameId != null) {
            AI_CASINO_GAMES.firstOrNull { it.first == filterGameId } ?: Triple(filterGameId, "Casino", "casino")
        } else {
            AI_CASINO_GAMES[(idx + tick) % AI_CASINO_GAMES.size]
        }
        val (gid, gTitle, gKind) = gameInfo
        val targetMult = targets[(idx + tick) % targets.size]

        val (mult, payout, summary) = if (filterGameId == "cg-aviator" && (roundFlying || roundFlewAway)) {
            if (roundFlying) {
                if (liveMultiplier >= targetMult) {
                    val win = kotlin.math.round(stake * targetMult)
                    Triple(targetMult, win, "Cashed @${String.format(Locale.US, "%.2fx", targetMult)}")
                } else {
                    Triple(0.0, 0.0, "Inapaa…")
                }
            } else {
                // Flew away at liveMultiplier
                if (liveMultiplier >= targetMult) {
                    val win = kotlin.math.round(stake * targetMult)
                    Triple(targetMult, win, "Cashed @${String.format(Locale.US, "%.2fx", targetMult)}")
                } else {
                    Triple(0.0, 0.0, "Imeruka")
                }
            }
        } else {
            val won = (idx + tick) % 3 != 0
            val m = if (won) targetMult else 0.0
            val p = if (won) kotlin.math.round(stake * m) else 0.0
            val sum = if (won) "Won @${String.format(Locale.US, "%.2fx", m)}" else "Settled"
            Triple(m, p, sum)
        }

        LiveCasinoFeedRow(
            id = "ai-$gid-$idx-$tick",
            maskedPlayer = handle,
            gameId = gid,
            gameTitle = gTitle,
            gameKind = gKind,
            stake = stake,
            payout = payout,
            multiplier = mult,
            outcomeSummary = summary,
            createdAt = nowIso,
            isAiSample = true
        )
    }
}

@Composable
fun LiveCasinoPlayersSection(
    feed: List<LiveCasinoFeedRow>,
    currency: String,
    lang: Lang,
    filterGameId: String? = null,
    darkSurface: Boolean = false,
    liveMultiplier: Double = 1.0,
    roundFlying: Boolean = false,
    roundFlewAway: Boolean = false,
    onPlayGame: ((String) -> Unit)? = null
) {
    val ext = LocalWinPariColors.current
    val sw = lang == Lang.SW
    var mode by remember { mutableStateOf("live") } // "live" | "top"
    var showAiPlayers by remember { mutableStateOf(true) }
    var aiTick by remember { mutableIntStateOf(1) }

    LaunchedEffect(roundFlying) {
        while (isActive) {
            delay(if (roundFlying) 6000L else 3500L)
            if (!roundFlying) aiTick += 1
        }
    }

    val aiRows = remember(aiTick, filterGameId, liveMultiplier, roundFlying, roundFlewAway, showAiPlayers) {
        if (!showAiPlayers) emptyList()
        else buildAiSampleFeed(
            tick = aiTick,
            filterGameId = filterGameId,
            liveMultiplier = liveMultiplier,
            roundFlying = roundFlying,
            roundFlewAway = roundFlewAway
        )
    }

    val scoped = remember(feed, aiRows, filterGameId, mode) {
        val realScoped = if (filterGameId != null) feed.filter { it.gameId == filterGameId } else feed
        val combined = realScoped + aiRows
        if (mode == "top") {
            combined.filter { it.payout > 0.0 }.sortedByDescending { it.payout }
        } else combined
    }

    val cardBg = if (darkSurface) ext.aviatorPanel else MaterialTheme.colorScheme.surface
    val textMain = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val textMuted = if (darkSurface) ext.aviatorMuted else ext.mutedText
    val dividerColor = if (darkSurface) Color.White.copy(alpha = 0.08f) else ext.border

    Column(
        modifier = Modifier.fillMaxWidth().padding(if (darkSurface) 0.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ext.aviatorGreen))
                Icon(Icons.Filled.People, contentDescription = null, tint = ext.gold, modifier = Modifier.size(18.dp))
                Text(
                    text = if (sw) "Wachezaji (${scoped.size})" else "Active Players (${scoped.size})",
                    color = textMain,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (showAiPlayers) ext.aviatorCyan.copy(alpha = 0.2f) else if (darkSurface) ext.aviatorControl else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { showAiPlayers = !showAiPlayers }.testTag("live_players_ai_toggle")
                ) {
                    Text(
                        text = if (showAiPlayers) "AI ON" else "AI OFF",
                        color = if (showAiPlayers) ext.aviatorCyan else textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                listOf("live" to if (sw) "Mubashara" else "Live", "top" to if (sw) "Washindi" else "Top Wins").forEach { (k, label) ->
                    val active = mode == k
                    Surface(
                        color = if (active) ext.gold else if (darkSurface) ext.aviatorControl else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { mode = k }.testTag("live_players_mode_$k")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (k == "top") Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = if (active) ext.goldForeground else ext.gold, modifier = Modifier.size(12.dp))
                            Text(
                                text = label,
                                color = if (active) ext.goldForeground else textMain,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = cardBg,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (scoped.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (sw) "Hakuna michezo iliyorekodiwa hivi karibuni — weka dau uwe wa kwanza kuonekana!" else "No live casino plays recorded yet — place a bet to appear here!",
                        color = textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(if (sw) "Mchezaji" else "Player", color = textMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.2f))
                        Text(if (sw) "Mchezo" else "Game", color = textMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.95f))
                        Text("Dau", color = textMuted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                        Text("Payout", color = textMuted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                    scoped.take(25).forEach { row ->
                        HorizontalDivider(color = dividerColor)
                        val won = row.payout > 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { m -> if (onPlayGame != null) m.clickable { onPlayGame(row.gameId) } else m }
                                .background(if (won && row.isAiSample && roundFlying) ext.aviatorGreen.copy(alpha = 0.08f) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(row.maskedPlayer, color = textMain, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    if (row.isAiSample) {
                                        Surface(color = ext.aviatorCyan.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                            Text("AI", color = ext.aviatorCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = if (row.isAiSample) row.outcomeSummary else TimeFormatter.statementDate(row.createdAt),
                                    color = if (row.isAiSample && row.outcomeSummary == "Inapaa…") ext.gold else textMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                            Column(modifier = Modifier.weight(0.95f)) {
                                Text(row.gameTitle, color = textMain, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (row.multiplier > 0.0) {
                                    Text("${String.format(Locale.US, "%.2fx", row.multiplier)}", color = ext.gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = MoneyFormatter.intComma(row.stake.toLong()),
                                color = textMuted,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = if (won) "+${MoneyFormatter.intComma(row.payout.toLong())} $currency" else if (row.isAiSample && row.outcomeSummary == "Inapaa…") "…" else "0",
                                color = if (won) ext.aviatorGreen else textMuted,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CasinoStatCard(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val ext = LocalWinPariColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ext.border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = ext.mutedText, style = MaterialTheme.typography.labelSmall)
            Text(value, color = valueColor, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}
