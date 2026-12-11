package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.BetRow
import com.example.domain.CashoutHelper
import com.example.domain.Lang
import com.example.domain.MatchRow
import com.example.domain.MoneyFormatter
import com.example.domain.StringsDict
import com.example.domain.TimeFormatter
import com.example.ui.components.Routes
import com.example.ui.qr.QrCodeHelper
import com.example.ui.qr.TicketReceiptShareHelper
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MyBetsScreen(
    bets: List<BetRow>,
    matches: List<MatchRow>,
    session: AuthSession?,
    lang: Lang,
    onCashoutBet: suspend (String) -> Boolean,
    onRebet: suspend (BetRow) -> Boolean,
    onShowOff: (BetRow) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    onRequireSecurityUnlock: (String, () -> Unit) -> Unit = { _, action -> action() },
    onOpenBet: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (session == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Ingia kuona tiketi zako", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = { onNavigate("${Routes.AUTH}?mode=login") }) {
                Text(StringsDict.t("login", lang))
            }
        }
        return
    }

    var openOnly by remember { mutableStateOf(true) }
    var statusFilter by remember { mutableStateOf("all") }
    var search by remember { mutableStateOf("") }
    var busyCashoutId by remember { mutableStateOf<String?>(null) }

    val matchesMap = remember(matches) { matches.associateBy { it.id } }

    val filtered = remember(bets, openOnly, statusFilter, search) {
        val tabList = when {
            openOnly -> bets.filter { it.status == "pending" }
            statusFilter != "all" -> bets.filter { it.status == statusFilter }
            else -> bets.filter { it.status != "pending" }
        }
        val q = search.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) tabList else tabList.filter { b ->
            (b.betCode ?: b.id).lowercase(Locale.ROOT).contains(q) ||
                b.verificationCode.lowercase(Locale.ROOT).contains(q) ||
                b.legs.any { it.matchLabel.lowercase(Locale.ROOT).contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(true to "Open Bets", false to "Bet History").forEach { (isOpen, label) ->
                    val selected = openOnly == isOpen
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { openOnly = isOpen }
                            .testTag(if (isOpen) "mybets_tab_open" else "mybets_tab_history"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.mutedText,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        HorizontalDivider(
                            thickness = 2.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.border
                        )
                    }
                }
            }
        }

        if (!openOnly) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "all" to "All",
                        "won" to "Won",
                        "lost" to "Lost",
                        "cashed_out" to "Cashed Out",
                        "void" to "Void"
                    ).forEach { (k, label) ->
                        val selected = statusFilter == k
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { statusFilter = k }
                        ) {
                            Text(
                                text = label,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Tafuta code au timu…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mybets_search_input")
            )
        }

        if (filtered.isEmpty()) {
            item {
                Text(
                    text = if (openOnly) "Huna tiketi zinazoendelea." else "Hakuna historia ya tiketi.",
                    color = ext.mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp)
                )
            }
        } else {
            items(filtered, key = { it.id }) { bet ->
                val quote = remember(bet, matchesMap) { CashoutHelper.quoteForBet(bet, matchesMap) }
                val typeTitle = when {
                    bet.betType == "system" && bet.systemK != null -> "System ${bet.systemK}/${bet.legsCount}"
                    bet.legsCount > 1 -> "Multiple (${bet.legsCount})"
                    else -> "Single (1)"
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenBet(bet.id) }
                        .testTag("bet_card_${bet.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val ticketId = bet.betCode ?: bet.id.take(8)
                        val verifyCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}$ticketId" }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "$typeTitle · #$ticketId",
                                    fontWeight = FontWeight.Bold
                                )
                                if (bet.freeBetAmount > 0.0) {
                                    Surface(color = ext.gold.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                        Text(
                                            text = "FREE BET",
                                            color = ext.gold,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            BetStatusBadge(bet.status)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Verify: $verifyCode",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.gold
                                )
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Verification Code", verifyCode))
                                        onShowToast("Verification code copied: $verifyCode")
                                    },
                                    modifier = Modifier.size(30.dp).testTag("copy_verify_${bet.id}")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(16.dp), tint = ext.gold)
                                }
                            }
                        }
                        Text(
                            text = TimeFormatter.ticketTime(bet.placedAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (bet.freeBetAmount > 0.0) "Free Bet" else "Stake"}: TSH ${MoneyFormatter.tsh(bet.stake)} · Odds ${String.format(Locale.US, "%.2f", bet.totalOdds)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val amt = when (bet.status) {
                                    "won", "cashed_out" -> bet.payout
                                    "pending" -> bet.finalPayout
                                    else -> 0.0
                                }
                                Text(
                                    text = "TSH ${MoneyFormatter.tsh(amt)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (bet.status == "won" || bet.status == "cashed_out") ext.success else MaterialTheme.colorScheme.onSurface
                                )
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (bet.status == "won") {
                                Button(
                                    onClick = { onShowOff(bet) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                    modifier = Modifier.weight(1f).testTag("mybets_show_off_${bet.id}")
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Show Off", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (quote != null && bet.status == "pending") {
                                Button(
                                    enabled = busyCashoutId != bet.id,
                                    onClick = {
                                        onRequireSecurityUnlock("Thibitisha Cash Out") {
                                            scope.launch {
                                                busyCashoutId = bet.id
                                                onCashoutBet(bet.id)
                                                busyCashoutId = null
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                    modifier = Modifier.weight(1f).testTag("cashout_bet_${bet.id}")
                                ) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (busyCashoutId == bet.id) "Inalipa…" else "Cash Out ${MoneyFormatter.intComma(quote.offerAmount.toLong())}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            if (bet.legs.any { it.oddId.isNotBlank() }) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            if (onRebet(bet)) {
                                                onNavigate(Routes.BETSLIP)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("rebet_button_${bet.id}")
                                ) {
                                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Re-bet", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BetStatusBadge(status: String) {
    val ext = LocalWinPariColors.current
    val (bg, fg, label) = when (status) {
        "won" -> Triple(ext.success.copy(alpha = 0.16f), ext.success, "WON")
        "cashed_out" -> Triple(ext.gold.copy(alpha = 0.2f), ext.gold, "CASHED OUT")
        "lost" -> Triple(MaterialTheme.colorScheme.error.copy(alpha = 0.16f), MaterialTheme.colorScheme.error, "LOST")
        "void" -> Triple(MaterialTheme.colorScheme.surfaceVariant, ext.mutedText, "VOID")
        else -> Triple(ext.gold.copy(alpha = 0.2f), ext.gold, "RUNNING")
    }
    Surface(color = bg, shape = RoundedCornerShape(4.dp)) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun BetDetailScreen(
    betId: String,
    bets: List<BetRow>,
    matches: List<MatchRow>,
    repo: WinPariRepository,
    session: AuthSession?,
    onCashoutBet: suspend (String) -> Boolean,
    onRebet: suspend (BetRow) -> Boolean,
    onShowOff: (BetRow) -> Unit = {},
    onRequireSecurityUnlock: (String, () -> Unit) -> Unit = { _, action -> action() },
    onNavigate: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var shareUrl by remember { mutableStateOf<String?>(null) }
    var busyShare by remember { mutableStateOf(false) }
    var busyCashout by remember { mutableStateOf(false) }

    val b = remember(bets, betId) { bets.firstOrNull { it.id == betId } }
    if (session == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Ingia kuona tiketi hii.")
        }
        return
    }
    if (b == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val matchesMap = remember(matches) { matches.associateBy { it.id } }
    val quote = remember(b, matchesMap) { CashoutHelper.quoteForBet(b, matchesMap) }
    val codeLabel = b.betCode ?: b.id.take(8)
    val verifyCode = b.verificationCode.ifBlank { "${b.countryPrefix}$codeLabel" }
    val verifyQr = remember(verifyCode) { QrCodeHelper.generateQrBitmap("WINPARI:VERIFY:$verifyCode", 360) }
    val net = maxOf(b.grossWin - b.stake, 0.0)
    val won = b.status == "won"
    val cashedOut = b.status == "cashed_out"
    val pending = b.status == "pending"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ticket ID: #$codeLabel", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(TimeFormatter.ticketTime(b.placedAt), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Verification Code", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                                Text(verifyCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = ext.gold)
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Verification Code", verifyCode))
                                    onShowToast("Verification code copied: $verifyCode")
                                },
                                modifier = Modifier.testTag("detail_copy_verify_code_btn")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy verification code", tint = ext.gold)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val headerType = when {
                            b.betType == "system" && b.systemK != null -> "System ${b.systemK}/${b.legsCount}"
                            b.legsCount > 1 -> "Multiple"
                            else -> "Single"
                        }
                        Text(headerType, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            when {
                                won -> {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = "Won", tint = ext.success)
                                    Text("Won", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ext.success)
                                }
                                pending -> {
                                    Icon(Icons.Filled.Schedule, contentDescription = "Running")
                                    Text("Running", style = MaterialTheme.typography.titleMedium)
                                }
                                else -> BetStatusBadge(b.status)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text("Total WinPari Return", color = ext.mutedText)
                        Text(
                            text = when {
                                won || cashedOut -> "TZS ${MoneyFormatter.tsh(b.payout)}"
                                pending -> "--"
                                else -> "TZS ${MoneyFormatter.tsh(0.0)}"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (won || cashedOut) ext.success else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = ext.border)

                    DetailSummaryRow(
                        if (b.freeBetAmount > 0.0) "Free Bet Stake" else "Total Stake",
                        MoneyFormatter.tsh(b.stake)
                    )
                    DetailSummaryRow("Total Odds", String.format(Locale.US, "%.2f", b.totalOdds))
                    if (!won && !cashedOut && !pending) {
                        DetailSummaryRow("Potential Winnings", MoneyFormatter.tsh(net))
                    }
                    DetailSummaryRow(if (pending) "Max Bonus" else "Total Bonus", MoneyFormatter.tsh(b.winBonus))
                    DetailSummaryRow("WH Tax (${b.taxRate}%)", "−${MoneyFormatter.tsh(b.tax)}")
                    if (pending) {
                        DetailSummaryRow("To Win", MoneyFormatter.tsh(b.finalPayout), bold = true)
                    }

                    if (pending && quote != null) {
                        Button(
                            enabled = !busyCashout,
                            onClick = {
                                onRequireSecurityUnlock("Thibitisha Cash Out") {
                                    scope.launch {
                                        busyCashout = true
                                        onCashoutBet(b.id)
                                        busyCashout = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_cashout_btn")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (busyCashout) "Inalipa…" else "Early Cash Out TZS ${MoneyFormatter.tsh(quote.offerAmount)}",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val ok = TicketReceiptShareHelper.shareBetReceiptImage(context, b, verifyQr)
                                if (!ok) onShowToast("Imeshindikana kutengeneza picha ya tiketi")
                            },
                            modifier = Modifier.weight(1f).height(46.dp).testTag("detail_share_receipt_image_btn")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Picha ya Tiketi", fontWeight = FontWeight.Bold)
                        }

                        if (b.legs.any { it.oddId.isNotBlank() }) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        if (onRebet(b)) onNavigate(Routes.BETSLIP)
                                    }
                                },
                                modifier = Modifier.weight(1f).height(46.dp).testTag("detail_rebet_btn")
                            ) {
                                Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Re-bet", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (won) {
                        HorizontalDivider(color = ext.border)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onShowOff(b) },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("detail_show_off_btn")
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Show Off", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                enabled = !busyShare,
                                onClick = {
                                    scope.launch {
                                        busyShare = true
                                        runCatching {
                                            val token = repo.createWinningShareToken(session, b.id)
                                            val url = "https://winpari.lovable.app/share/$token"
                                            shareUrl = url
                                            context.startActivity(
                                                Intent.createChooser(
                                                    Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, "Nimeshinda TSH ${MoneyFormatter.tsh(b.payout)} kwenye WinPari! Verify: $verifyCode\n$url")
                                                    },
                                                    "Share winning link"
                                                )
                                            )
                                        }.onFailure { onShowToast("Imeshindikana kushare link. Jaribu tena.") }
                                        busyShare = false
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (busyShare) "Inaandaa…" else "Share Link", fontWeight = FontWeight.Bold)
                            }
                        }

                        shareUrl?.let { url ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = url, onValueChange = {}, readOnly = true, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Winning Link", url))
                                    onShowToast("Link imenakiliwa")
                                }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy link")
                                }
                            }
                        }
                    }

                    if (verifyQr != null) {
                        HorizontalDivider(color = ext.border)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Image(
                                    bitmap = verifyQr,
                                    contentDescription = "Ticket verification QR $verifyCode",
                                    modifier = Modifier.size(116.dp).padding(6.dp)
                                )
                            }
                            Text(
                                text = "Verify Code $verifyCode",
                                style = MaterialTheme.typography.titleMedium,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Bold,
                                color = if (won) ext.success else ext.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "WinPari · ${b.legsCount} ${if (b.legsCount == 1) "Selection" else "Selections"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }

        items(b.legs, key = { it.id }) { leg ->
            HorizontalDivider(color = ext.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            when (leg.result) {
                                "won" -> ext.success
                                "lost" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (leg.result) {
                            "won" -> Icons.Filled.Check
                            "lost" -> Icons.Filled.Close
                            "void" -> Icons.Filled.Remove
                            else -> Icons.Filled.Schedule
                        },
                        contentDescription = leg.result,
                        tint = if (leg.result in listOf("won", "lost")) Color.White else ext.mutedText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    leg.kickoffAt?.let {
                        Text(TimeFormatter.kickoff(it), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    }
                    Text(
                        text = leg.matchLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline
                    )
                    if (leg.homeScore != null && leg.awayScore != null) {
                        Text(
                            text = "${if (leg.matchStatus == "finished") "FT Score" else "Score"} ${leg.homeScore}:${leg.awayScore}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Pick: ${leg.selectionLabel} @${String.format(Locale.US, "%.2f", leg.price)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text("Market: ${leg.marketName}", style = MaterialTheme.typography.bodySmall)
                            Text("Result: ${leg.result}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSummaryRow(label: String, value: String, bold: Boolean = false) {
    val ext = LocalWinPariColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = ext.mutedText, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold)
    }
}
