package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AuthSession
import com.example.domain.BlackjackState
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.PlayingCard
import com.example.domain.WalletInfo
import com.example.ui.audio.CasinoSoundEngine
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch

@Composable
fun CasinoBlackjackPanel(
    session: AuthSession?,
    wallet: WalletInfo?,
    lang: Lang,
    onLoadActive: suspend () -> BlackjackState?,
    onStartHand: suspend (Double) -> BlackjackState?,
    onHit: suspend (String) -> BlackjackState?,
    onStand: suspend (String) -> BlackjackState?,
    onDouble: suspend (String) -> BlackjackState?,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW

    var stake by remember { mutableIntStateOf(1000) }
    var busy by remember { mutableStateOf(false) }
    var hand by remember { mutableStateOf<BlackjackState?>(null) }

    LaunchedEffect(session?.userId) {
        hand = if (session != null) onLoadActive() else null
    }

    fun playSettlementSound(state: BlackjackState) {
        when (state.status) {
            "won", "blackjack" -> CasinoSoundEngine.playJackpotWin()
            "push" -> CasinoSoundEngine.playTap()
            "lost", "bust" -> CasinoSoundEngine.playLoss()
        }
    }

    val current = hand
    val isPlaying = current?.status == "playing"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Felt Table
        Surface(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, ext.gold.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF14533C), Color(0xFF07261C))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "BLACKJACK PAYS 3 TO 2 · DEALER STANDS ON 17",
                        color = ext.gold.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center
                    )

                    // Dealer Section
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(50)
                        ) {
                            val dealerLabel = when {
                                current == null -> "DEALER"
                                current.dealerHoleHidden -> "DEALER · ${current.dealerScore} + ?"
                                else -> "DEALER · ${current.dealerScore}"
                            }
                            Text(
                                text = dealerLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (current == null) {
                                FaceDownPlayingCard()
                                FaceDownPlayingCard()
                            } else {
                                current.dealerCards.forEach { card ->
                                    FaceUpPlayingCard(card)
                                }
                                if (current.dealerHoleHidden) {
                                    FaceDownPlayingCard()
                                }
                            }
                        }
                    }

                    // Table Outcome Banner
                    if (current != null && !isPlaying) {
                        val isPositive = current.status in listOf("won", "blackjack", "push")
                        val bannerColor = when (current.status) {
                            "blackjack" -> ext.gold.copy(alpha = 0.25f)
                            "won" -> ext.aviatorGreen.copy(alpha = 0.28f)
                            "push" -> Color(0xFF38BDF8).copy(alpha = 0.24f)
                            else -> ext.aviatorRed.copy(alpha = 0.25f)
                        }
                        Surface(
                            color = bannerColor,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isPositive) ext.gold else ext.aviatorRed),
                            modifier = Modifier.fillMaxWidth().testTag("blackjack_outcome_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = current.summary,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                if (current.payout > 0.0) {
                                    Text(
                                        text = "+${MoneyFormatter.money(current.payout, wallet?.currency ?: "TZS")}",
                                        color = ext.gold,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    // Player Section
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (current == null) {
                                PlaceholderCardSlot()
                                PlaceholderCardSlot()
                            } else {
                                current.playerCards.forEach { card ->
                                    FaceUpPlayingCard(card)
                                }
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.4f))
                        ) {
                            val playerLabel = when {
                                current == null -> if (sw) "Weka dau kuanza" else "Place bet to deal"
                                current.playerSoft && current.playerScore < 21 -> "YOU · SOFT ${current.playerScore}"
                                else -> "YOU · ${current.playerScore}"
                            }
                            Text(
                                text = playerLabel,
                                color = ext.gold,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .padding(horizontal = 14.dp, vertical = 5.dp)
                                    .testTag("blackjack_player_score")
                            )
                        }
                    }
                }
            }
        }

        // Action Controls
        if (session == null) {
            Button(
                onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (sw) "Ingia Kucheza Blackjack" else "Login to Play Blackjack", fontWeight = FontWeight.Bold)
            }
        } else if (isPlaying && current != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !busy,
                    onClick = {
                        CasinoSoundEngine.playCardDeal()
                        scope.launch {
                            busy = true
                            onHit(current.roundId)?.let {
                                hand = it
                                playSettlementSound(it)
                            }
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.aviatorGreen, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("blackjack_hit_btn")
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("HIT", fontWeight = FontWeight.ExtraBold)
                }

                Button(
                    enabled = !busy,
                    onClick = {
                        CasinoSoundEngine.playTap()
                        scope.launch {
                            busy = true
                            onStand(current.roundId)?.let {
                                hand = it
                                playSettlementSound(it)
                            }
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.aviatorRed, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("blackjack_stand_btn")
                ) {
                    Icon(Icons.Filled.PanTool, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("STAND", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (current.canDouble) {
                OutlinedButton(
                    enabled = !busy && (wallet?.balance ?: 0.0) >= current.stake,
                    onClick = {
                        CasinoSoundEngine.playCardDeal()
                        scope.launch {
                            busy = true
                            onDouble(current.roundId)?.let {
                                hand = it
                                playSettlementSound(it)
                            }
                            busy = false
                        }
                    },
                    border = BorderStroke(1.dp, ext.gold),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("blackjack_double_btn")
                ) {
                    Icon(Icons.Filled.DoubleArrow, contentDescription = null, tint = ext.gold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DOUBLE DOWN (+${MoneyFormatter.money(current.stake, wallet?.currency ?: "TZS")})",
                        color = ext.gold,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        } else {
            // Stake Chip Selector + 1/2 & 2x
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = ext.aviatorControl,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(enabled = !busy) {
                            CasinoSoundEngine.playChipPlace()
                            stake = (stake / 2).coerceAtLeast(100)
                        }
                        .testTag("blackjack_stake_half")
                ) {
                    Text(
                        text = "½",
                        color = ext.gold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
                listOf(500, 1000, 5000, 10000, 25000).forEach { amt ->
                    val selected = stake == amt
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else ext.aviatorControl,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) ext.gold else Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !busy) {
                                CasinoSoundEngine.playChipPlace()
                                stake = amt
                            }
                            .testTag("blackjack_stake_$amt")
                    ) {
                        Text(
                            text = if (amt >= 1000) "${amt / 1000}K" else amt.toString(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
                Surface(
                    color = ext.aviatorControl,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(enabled = !busy) {
                            CasinoSoundEngine.playChipPlace()
                            stake = (stake * 2).coerceAtMost(250_000)
                        }
                        .testTag("blackjack_stake_double")
                ) {
                    Text(
                        text = "2x",
                        color = ext.gold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
            }

            Button(
                enabled = !busy,
                onClick = {
                    if ((wallet?.balance ?: 0.0) < stake) {
                        onShowToast("Salio halitoshi. Weka pesa kwanza.")
                        return@Button
                    }
                    CasinoSoundEngine.playCardDeal()
                    scope.launch {
                        busy = true
                        onStartHand(stake.toDouble())?.let {
                            hand = it
                            playSettlementSound(it)
                        }
                        busy = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("blackjack_deal_btn")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (busy) "Inagawa karata…" else "DEAL HAND · ${MoneyFormatter.money(stake.toDouble(), wallet?.currency ?: "TZS")}",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun FaceUpPlayingCard(card: PlayingCard) {
    val ink = if (card.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
    Surface(
        color = Color(0xFFFDFBF7),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
        shadowElevation = 4.dp,
        modifier = Modifier.size(width = 62.dp, height = 88.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            Column(modifier = Modifier.align(Alignment.TopStart), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(card.rank, color = ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 14.sp)
                Text(card.suit, color = ink, fontSize = 12.sp, lineHeight = 12.sp)
            }
            Text(
                text = card.suit,
                color = ink,
                fontSize = 26.sp,
                modifier = Modifier.align(Alignment.Center)
            )
            Text(
                text = card.rank,
                color = ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun FaceDownPlayingCard() {
    Surface(
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, Color(0xFFD4AF37)),
        shadowElevation = 4.dp,
        modifier = Modifier.size(width = 62.dp, height = 88.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF334155)))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Casino,
                contentDescription = "Hidden card",
                tint = Color(0xFFD4AF37),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun PlaceholderCardSlot() {
    Surface(
        color = Color.Black.copy(alpha = 0.22f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.size(width = 62.dp, height = 88.dp)
    ) {}
}
