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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AuthSession
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.VirtualBetRecord
import com.example.domain.VirtualFixture
import com.example.domain.VirtualLeagueState
import com.example.domain.WalletInfo
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VirtualsScreen(
    state: VirtualLeagueState,
    session: AuthSession?,
    wallet: WalletInfo?,
    myVirtualBets: List<VirtualBetRecord>,
    lang: Lang,
    onSimulateNow: () -> Unit,
    onPlaceVirtualBet: suspend (VirtualFixture, String, Double, Double) -> Boolean,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW

    var selectedBet by remember { mutableStateOf<Triple<VirtualFixture, String, Double>?>(null) }
    var stakeChoice by remember { mutableIntStateOf(1000) }
    var busy by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "WinPari Virtual League · MD #${state.roundNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = wallet?.let { MoneyFormatter.money(it.balance, it.currency) } ?: (if (sw) "Ingia kuweka dau" else "Login to bet"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.gold
                                )
                            }
                        }

                        Surface(
                            color = when (state.phase) {
                                "live" -> ext.live
                                "finished" -> ext.success
                                else -> MaterialTheme.colorScheme.primary
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (state.phase == "live") {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                                }
                                Text(
                                    text = when (state.phase) {
                                        "live" -> "LIVE ${state.liveMinute}'"
                                        "finished" -> "FT · Next in ${state.secondsLeft}s"
                                        else -> "OPEN ${state.secondsLeft}s"
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val progress = when (state.phase) {
                        "open" -> (35 - state.secondsLeft) / 35f
                        "live" -> state.liveMinute / 90f
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                    )

                    if (state.phase != "finished") {
                        Button(
                            onClick = onSimulateNow,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                            modifier = Modifier.fillMaxWidth().height(40.dp).testTag("virtual_simulate_now_btn")
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.phase == "open") (if (sw) "Anzisha Mechi Sasa" else "Kick Off Now")
                                else (if (sw) "Maliza Mzunguko (FT)" else "Finish Matchday Now"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        items(state.fixtures, key = { it.id }) { fx ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ext.border)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fx.homeName, fontWeight = FontWeight.Bold)
                            Text(fx.awayName, fontWeight = FontWeight.Bold)
                        }
                        if (state.phase != "open") {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${fx.homeScore} : ${fx.awayScore}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (state.phase == "live") ext.live else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            Text("Pre-Match", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("1", fx.oddHome, "${fx.id}-1"),
                            Triple("X", fx.oddDraw, "${fx.id}-x"),
                            Triple("2", fx.oddAway, "${fx.id}-2"),
                            Triple("O 2.5", fx.oddOver25, "${fx.id}-o"),
                            Triple("U 2.5", fx.oddUnder25, "${fx.id}-u")
                        ).forEach { (label, price, tag) ->
                            val fullLabel = when (label) {
                                "O 2.5" -> "Over 2.5"
                                "U 2.5" -> "Under 2.5"
                                else -> label
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = state.phase == "open") {
                                        if (session == null) {
                                            onNavigate("${Routes.AUTH}?mode=login")
                                        } else {
                                            selectedBet = Triple(fx, fullLabel, price)
                                        }
                                    }
                                    .testTag("virtual_odd_$tag")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = ext.mutedText, maxLines = 1)
                                    Text(
                                        text = String.format(Locale.US, "%.2f", price),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (state.phase == "open") MaterialTheme.colorScheme.primary else ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (myVirtualBets.isNotEmpty()) {
            item {
                Text(
                    text = if (sw) "Tiketi Zangu za Virtual" else "My Virtual Tickets",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(myVirtualBets.take(15), key = { it.id }) { b ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MD #${b.roundNumber} · ${b.matchLabel}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Pick: ${b.pickLabel} @${String.format(Locale.US, "%.2f", b.odds)} · Stake ${MoneyFormatter.intComma(b.stake.toLong())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            BetStatusBadge(b.status)
                            if (b.status == "won") {
                                Text(
                                    text = "+${MoneyFormatter.money(b.payout)}",
                                    color = ext.success,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedBet?.let { (fixture, pickLabel, odds) ->
        AlertDialog(
            onDismissRequest = { if (!busy) selectedBet = null },
            title = { Text("${fixture.homeName} vs ${fixture.awayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pick: $pickLabel @${String.format(Locale.US, "%.2f", odds)}", fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = ext.border)
                    Text(if (sw) "Chagua kiasi cha dau" else "Choose stake amount", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(500, 1000, 2500, 5000).forEach { amt ->
                            val picked = stakeChoice == amt
                            Surface(
                                color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f).clickable { stakeChoice = amt }
                            ) {
                                Text(
                                    text = MoneyFormatter.intComma(amt),
                                    color = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Ushindi tarajiwa: ${MoneyFormatter.money(stakeChoice * odds)}",
                        color = ext.success,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            val ok = onPlaceVirtualBet(fixture, pickLabel, odds, stakeChoice.toDouble())
                            busy = false
                            if (ok) selectedBet = null
                        }
                    },
                    modifier = Modifier.testTag("virtual_confirm_bet_btn")
                ) {
                    Text(if (busy) "Inaweka…" else "Weka Dau")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) selectedBet = null }) {
                    Text("Funga")
                }
            }
        )
    }
}
