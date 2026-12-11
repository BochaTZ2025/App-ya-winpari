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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.BlackjackState
import com.example.domain.CasinoPlayRecord
import com.example.domain.Lang
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MoneyFormatter
import com.example.domain.RouletteChipBet
import com.example.domain.RouletteSpinResult
import com.example.domain.SlotSpinResult
import com.example.domain.TimeFormatter
import com.example.domain.WalletInfo
import com.example.domain.WheelSpinResult
import com.example.ui.components.CrashGameWebView
import com.example.ui.theme.LocalWinPariColors
import java.util.Locale

@Composable
fun CasinoPlayScreen(
    gameId: String,
    repo: WinPariRepository,
    session: AuthSession?,
    wallet: WalletInfo?,
    plays: List<CasinoPlayRecord>,
    liveFeed: List<LiveCasinoFeedRow> = emptyList(),
    lang: Lang,
    soundEnabled: Boolean = true,
    onToggleSound: (Boolean) -> Unit = {},
    onSpinSlots: suspend (gameId: String, stake: Double) -> SlotSpinResult?,
    onSpinRoulette: suspend (bets: List<RouletteChipBet>) -> RouletteSpinResult?,
    onSpinWheel: suspend (stake: Double, riskMode: String) -> WheelSpinResult?,
    onBlackjackActive: suspend () -> BlackjackState?,
    onBlackjackStart: suspend (Double) -> BlackjackState?,
    onBlackjackHit: suspend (String) -> BlackjackState?,
    onBlackjackStand: suspend (String) -> BlackjackState?,
    onBlackjackDouble: suspend (String) -> BlackjackState?,
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val sw = lang == Lang.SW

    val (gameTitle, gameKind, rtpLabel) = remember(gameId) {
        when (gameId) {
            "cg-jetx" -> Triple("JetX Crash", "crash", "97.0% RTP")
            "cg-blackjack" -> Triple("VIP Blackjack", "blackjack", "99.5% RTP")
            "cg-roulette" -> Triple("Royal Roulette", "roulette", "97.3% RTP")
            "cg-wheel" -> Triple("Lucky Wheel", "wheel", "96.0% RTP")
            "cg-fruits" -> Triple("Fruit Fiesta", "slots", "96.5% RTP")
            "cg-lion" -> Triple("Safari Lion", "slots", "96.4% RTP")
            else -> Triple("Golden 777", "slots", "96.2% RTP")
        }
    }

    val gamePlays = remember(plays, gameId) {
        plays.filter { it.gameId == gameId }.ifEmpty { plays.take(8) }
    }
    val recentRouletteNumbers = remember(plays) {
        plays.asSequence()
            .filter { it.gameId == "cg-roulette" }
            .mapNotNull { rec -> Regex("#(\\d+)").find(rec.outcomeSummary)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .take(12)
            .toList()
    }

    var jetxArcadeMode by remember(gameId) { mutableStateOf(gameId == "cg-jetx") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (gameId == "cg-jetx" && jetxArcadeMode) Color(0xFF070B19) else ext.aviatorBg)
    ) {
        Surface(
            color = ext.aviatorPanel,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp).testTag("casino_play_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(gameTitle, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(6.dp).background(ext.aviatorGreen, CircleShape))
                            Text(
                                text = "${gameKind.uppercase(Locale.ROOT)} · $rtpLabel",
                                color = ext.gold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            .testTag("casino_play_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Mute casino sound" else "Unmute casino sound",
                            tint = if (soundEnabled) ext.gold else ext.aviatorMuted,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF0C111E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { onNavigate("${com.example.ui.components.Routes.WALLET}?tab=deposit") }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = ext.gold, modifier = Modifier.size(14.dp))
                            Text(
                                text = wallet?.let { MoneyFormatter.money(it.balance, it.currency) } ?: "Guest",
                                color = ext.aviatorGreen,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        if (gameId == "cg-jetx") {
            Surface(
                color = Color(0xFF0A1022),
                border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF10172D),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(true to "HTML5 Arcade", false to "WinPari Live").forEach { (isArcade, label) ->
                                val selected = jetxArcadeMode == isArcade
                                Surface(
                                    color = if (selected) Color(0xFF06B6D4) else Color.Transparent,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clickable { jetxArcadeMode = isArcade }
                                        .testTag(if (isArcade) "jetx_mode_arcade" else "jetx_mode_live")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF040814) else ext.aviatorMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (jetxArcadeMode) "3-Bet · Galaxy Jackpot" else "Live Wallet · TZS",
                        color = Color(0xFF94A3B8),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (gameId == "cg-jetx" && jetxArcadeMode) {
            CrashGameWebView(
                assetFileName = "jetx.html",
                backgroundColorHex = "#070b19",
                soundEnabled = soundEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                testTag = "jetx_html5_webview"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ext.aviatorBg),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                when (gameKind) {
                    "blackjack" -> CasinoBlackjackPanel(
                        session = session,
                        wallet = wallet,
                        lang = lang,
                        onLoadActive = onBlackjackActive,
                        onStartHand = onBlackjackStart,
                        onHit = onBlackjackHit,
                        onStand = onBlackjackStand,
                        onDouble = onBlackjackDouble,
                        onShowToast = onShowToast,
                        onNavigate = onNavigate
                    )
                    "roulette" -> CasinoRoulettePanel(
                        session = session,
                        wallet = wallet,
                        lang = lang,
                        recentNumbers = recentRouletteNumbers,
                        onSpinRoulette = onSpinRoulette,
                        onShowToast = onShowToast,
                        onNavigate = onNavigate
                    )
                    "wheel" -> CasinoWheelPanel(
                        session = session,
                        wallet = wallet,
                        lang = lang,
                        onSpinWheel = onSpinWheel,
                        onShowToast = onShowToast,
                        onNavigate = onNavigate
                    )
                    "crash" -> CasinoJetXPanel(
                        repo = repo,
                        session = session,
                        wallet = wallet,
                        onRefreshWallet = onRefreshWallet,
                        onShowToast = onShowToast,
                        onNavigate = onNavigate
                    )
                    else -> CasinoSlotsPanel(
                        gameId = gameId,
                        session = session,
                        wallet = wallet,
                        lang = lang,
                        onSpinSlots = onSpinSlots,
                        onShowToast = onShowToast,
                        onNavigate = onNavigate
                    )
                }

                if (gamePlays.isNotEmpty()) {
                    Text(
                        text = if (sw) "Historia ya Michezo Yako" else "Recent Plays",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Surface(
                        color = ext.aviatorPanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Column {
                            gamePlays.take(10).forEachIndexed { idx, rec ->
                                if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rec.gameTitle} · ${rec.outcomeSummary}", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "${TimeFormatter.statementDate(rec.createdAt)} · Dau ${MoneyFormatter.intComma(rec.stake.toLong())}",
                                            color = ext.aviatorMuted,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Text(
                                        text = if (rec.payout > 0.0) "+${MoneyFormatter.money(rec.payout)}" else "0",
                                        color = if (rec.payout > 0.0) ext.aviatorGreen else ext.aviatorMuted,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                LiveCasinoPlayersSection(
                    feed = liveFeed,
                    currency = wallet?.currency ?: "TZS",
                    lang = lang,
                    filterGameId = gameId,
                    darkSurface = true
                )
                    }
                }
            }
        }
    }
}
