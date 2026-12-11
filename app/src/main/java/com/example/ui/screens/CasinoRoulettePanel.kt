package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AuthSession
import com.example.domain.CasinoGameLogic
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.RouletteChipBet
import com.example.domain.RouletteSpinResult
import com.example.domain.WalletInfo
import com.example.ui.audio.CasinoSoundEngine
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CasinoRoulettePanel(
    session: AuthSession?,
    wallet: WalletInfo?,
    lang: Lang,
    recentNumbers: List<Int> = emptyList(),
    onSpinRoulette: suspend (List<RouletteChipBet>) -> RouletteSpinResult?,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW

    var chipValue by remember { mutableIntStateOf(1000) }
    val placedBets = remember { mutableStateMapOf<String, RouletteChipBet>() }
    var lastSavedBets by remember { mutableStateOf<List<RouletteChipBet>>(emptyList()) }

    var spinning by remember { mutableStateOf(false) }
    var wheelAngle by remember { mutableFloatStateOf(0f) }
    var ballAngle by remember { mutableFloatStateOf(0f) }
    var currentNumber by remember { mutableIntStateOf(0) }
    var lastSpin by remember { mutableStateOf<RouletteSpinResult?>(null) }

    val animWheel by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        label = "eu_roulette_wheel"
    )
    val animBall by animateFloatAsState(
        targetValue = ballAngle,
        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        label = "eu_roulette_ball"
    )

    fun addChip(betKey: String, label: String) {
        if (spinning) return
        CasinoSoundEngine.playChipPlace()
        val existing = placedBets[betKey]
        placedBets[betKey] = RouletteChipBet(
            betKey = betKey,
            label = label,
            stake = (existing?.stake ?: 0.0) + chipValue.toDouble()
        )
    }

    val totalBet = placedBets.values.sumOf { it.stake }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Wheel Visualization Card
        Surface(
            color = ext.aviatorPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (recentNumbers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("RECENT:", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        recentNumbers.take(7).forEach { num ->
                            val bg = when (CasinoGameLogic.rouletteColor(num)) {
                                "green" -> Color(0xFF16A34A)
                                "red" -> Color(0xFFDC2626)
                                else -> Color(0xFF0F172A)
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = num.toString(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pockets = CasinoGameLogic.EUROPEAN_WHEEL_ORDER
                        val sweep = 360f / pockets.size
                        drawCircle(color = Color(0xFF451A03), radius = size.minDimension / 2f)
                        rotate(animWheel) {
                            pockets.forEachIndexed { idx, num ->
                                val col = when (CasinoGameLogic.rouletteColor(num)) {
                                    "green" -> Color(0xFF16A34A)
                                    "red" -> Color(0xFFDC2626)
                                    else -> Color(0xFF0F172A)
                                }
                                drawArc(
                                    color = col,
                                    startAngle = idx * sweep - 90f - sweep / 2f,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = Offset(10.dp.toPx(), 10.dp.toPx()),
                                    size = Size(size.width - 20.dp.toPx(), size.height - 20.dp.toPx())
                                )
                            }
                        }
                        // Gold ring
                        drawCircle(
                            color = Color(0xFFD4AF37),
                            radius = size.minDimension / 2f - 10.dp.toPx(),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        // Orbiting Ivory Ball
                        val rad = Math.toRadians((animBall - 90f).toDouble())
                        val trackR = size.minDimension * 0.37f
                        val bx = center.x + (cos(rad) * trackR).toFloat()
                        val by = center.y + (sin(rad) * trackR).toFloat()
                        drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(bx, by))
                        drawCircle(color = Color(0xFF111827), radius = size.minDimension * 0.23f)
                        drawCircle(
                            color = Color(0xFFD4AF37),
                            radius = size.minDimension * 0.23f,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val centerColor = when (CasinoGameLogic.rouletteColor(currentNumber)) {
                            "green" -> Color(0xFF22C55E)
                            "red" -> Color(0xFFEF4444)
                            else -> Color.White
                        }
                        Text(
                            text = currentNumber.toString(),
                            color = centerColor,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("roulette_result_number")
                        )
                        Text(
                            text = CasinoGameLogic.rouletteColor(currentNumber).uppercase(),
                            color = ext.aviatorMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                lastSpin?.let { res ->
                    val won = res.totalPayout > 0.0
                    Surface(
                        color = if (won) ext.aviatorGreen.copy(alpha = 0.22f) else ext.aviatorRed.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (won) {
                                    "USHINDI! #${res.winningNumber} ${res.color.uppercase()} · +${MoneyFormatter.money(res.totalPayout, wallet?.currency ?: "TZS")}"
                                } else {
                                    "#${res.winningNumber} ${res.color.uppercase()} · Jaribu tena!"
                                },
                                color = if (won) ext.aviatorGreen else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            if (res.winningLabels.isNotEmpty()) {
                                Text(
                                    text = res.winningLabels.joinToString(" · "),
                                    color = ext.gold,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chip Denomination Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CHIP:", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            listOf(500, 1000, 5000, 10000).forEach { chip ->
                val selected = chipValue == chip
                Surface(
                    color = if (selected) ext.gold else ext.aviatorControl,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, if (selected) Color.White else ext.gold.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !spinning) {
                            CasinoSoundEngine.playChipPlace()
                            chipValue = chip
                        }
                        .testTag("roulette_chip_$chip")
                ) {
                    Text(
                        text = if (chip >= 1000) "${chip / 1000}K" else chip.toString(),
                        color = if (selected) ext.goldForeground else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }

        // Outside Bets Felt
        Surface(
            color = Color(0xFF0A3325),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (sw) "Bonyeza kuweka chips (unaweza kuchagua zaidi ya moja):" else "Tap to stack chips on the board:",
                    color = ext.aviatorMuted,
                    style = MaterialTheme.typography.labelSmall
                )

                // Row 1: Dozens (3x)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("D1" to "1st 12 (3x)", "D2" to "2nd 12 (3x)", "D3" to "3rd 12 (3x)").forEach { (key, label) ->
                        RouletteFeltCell(
                            label = label,
                            betAmount = placedBets[key]?.stake ?: 0.0,
                            bg = Color(0xFF14533C),
                            modifier = Modifier.weight(1f).testTag("roulette_bet_$key"),
                            onClick = { addChip(key, label) }
                        )
                    }
                }

                // Row 2: 1-18, EVEN, RED, BLACK, ODD, 19-36 (2x)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouletteFeltCell("RED (2x)", placedBets["RED"]?.stake ?: 0.0, Color(0xFFB91C1C), Modifier.weight(1f).testTag("roulette_bet_RED")) {
                        addChip("RED", "Red")
                    }
                    RouletteFeltCell("BLACK (2x)", placedBets["BLACK"]?.stake ?: 0.0, Color(0xFF111827), Modifier.weight(1f).testTag("roulette_bet_BLACK")) {
                        addChip("BLACK", "Black")
                    }
                    RouletteFeltCell("EVEN (2x)", placedBets["EVEN"]?.stake ?: 0.0, Color(0xFF14533C), Modifier.weight(1f)) {
                        addChip("EVEN", "Even")
                    }
                    RouletteFeltCell("ODD (2x)", placedBets["ODD"]?.stake ?: 0.0, Color(0xFF14533C), Modifier.weight(1f)) {
                        addChip("ODD", "Odd")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouletteFeltCell("1–18 (2x)", placedBets["LOW"]?.stake ?: 0.0, Color(0xFF14533C), Modifier.weight(1f)) {
                        addChip("LOW", "1–18")
                    }
                    RouletteFeltCell("19–36 (2x)", placedBets["HIGH"]?.stake ?: 0.0, Color(0xFF14533C), Modifier.weight(1f)) {
                        addChip("HIGH", "19–36")
                    }
                    RouletteFeltCell("0 ZERO (36x)", placedBets["NUM_0"]?.stake ?: 0.0, Color(0xFF15803D), Modifier.weight(1.2f).testTag("roulette_bet_NUM_0")) {
                        addChip("NUM_0", "#0 Green")
                    }
                }

                // Straight Numbers 1..36 (6x6 compact grid)
                Text("STRAIGHT NUMBERS (36x)", color = ext.gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                for (row in 0 until 6) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 1..6) {
                            val num = row * 6 + col
                            val key = "NUM_$num"
                            val numBg = if (num in CasinoGameLogic.ROULETTE_RED_NUMBERS) Color(0xFFB91C1C) else Color(0xFF0F172A)
                            val betAmt = placedBets[key]?.stake ?: 0.0
                            Surface(
                                color = numBg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    width = if (betAmt > 0.0) 2.dp else 1.dp,
                                    color = if (betAmt > 0.0) ext.gold else Color.White.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable(enabled = !spinning) { addChip(key, "#$num") }
                                    .testTag("roulette_num_$num")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (betAmt > 0.0) "$num*" else num.toString(),
                                        color = if (betAmt > 0.0) ext.gold else Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Columns 2:1 (C1, C2, C3 -> 3x)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("C1" to "Col 1 (3x)", "C2" to "Col 2 (3x)", "C3" to "Col 3 (3x)").forEach { (key, label) ->
                        RouletteFeltCell(
                            label = label,
                            betAmount = placedBets[key]?.stake ?: 0.0,
                            bg = Color(0xFF14533C),
                            modifier = Modifier.weight(1f).testTag("roulette_bet_$key"),
                            onClick = { addChip(key, label) }
                        )
                    }
                }
            }
        }

        // Spin & Board Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !spinning && placedBets.isNotEmpty(),
                onClick = {
                    CasinoSoundEngine.playTap()
                    placedBets.clear()
                },
                modifier = Modifier.weight(1f).height(44.dp)
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                enabled = !spinning && lastSavedBets.isNotEmpty(),
                onClick = {
                    CasinoSoundEngine.playChipPlace()
                    placedBets.clear()
                    lastSavedBets.forEach { placedBets[it.betKey] = it }
                },
                modifier = Modifier.weight(1f).height(44.dp)
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rebet", fontWeight = FontWeight.Bold)
            }
        }

        if (session == null) {
            Button(
                onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (sw) "Ingia Kucheza Roulette" else "Login to Play Roulette", fontWeight = FontWeight.Bold)
            }
        } else {
            Button(
                enabled = !spinning && totalBet > 0.0,
                onClick = {
                    if ((wallet?.balance ?: 0.0) < totalBet) {
                        onShowToast("Salio halitoshi. Jumla ya dau: ${MoneyFormatter.money(totalBet)}")
                        return@Button
                    }
                    val betsToPlay = placedBets.values.toList()
                    lastSavedBets = betsToPlay
                    scope.launch {
                        spinning = true
                        val result = onSpinRoulette(betsToPlay)
                        if (result != null) {
                            val pockets = CasinoGameLogic.EUROPEAN_WHEEL_ORDER
                            val pocketIdx = pockets.indexOf(result.winningNumber).coerceAtLeast(0)
                            val pocketAngle = pocketIdx * (360f / pockets.size)
                            wheelAngle += 1080f
                            ballAngle = wheelAngle + pocketAngle - 720f
                            // Decelerating ball/pocket ticks synchronized with 2250ms spin
                            val delays = listOf(80L, 90L, 100L, 110L, 125L, 140L, 160L, 185L, 215L, 250L, 295L, 350L)
                            delays.forEach { d ->
                                CasinoSoundEngine.playWheelTick()
                                delay(d)
                            }
                            delay(150)
                            currentNumber = result.winningNumber
                            lastSpin = result
                            if (result.totalPayout > 0.0) {
                                CasinoSoundEngine.playJackpotWin()
                            } else {
                                CasinoSoundEngine.playLoss()
                            }
                        }
                        spinning = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("roulette_spin_btn")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (spinning) "Mpira unazunguka…" else "SPIN ROULETTE · ${MoneyFormatter.money(totalBet, wallet?.currency ?: "TZS")}",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun RouletteFeltCell(
    label: String,
    betAmount: Double,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalWinPariColors.current
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            width = if (betAmount > 0.0) 2.dp else 1.dp,
            color = if (betAmount > 0.0) ext.gold else Color.White.copy(alpha = 0.25f)
        ),
        modifier = modifier.height(44.dp).clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (betAmount > 0.0) {
                Text(
                    text = MoneyFormatter.intComma(betAmount.toLong()),
                    color = ext.gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
