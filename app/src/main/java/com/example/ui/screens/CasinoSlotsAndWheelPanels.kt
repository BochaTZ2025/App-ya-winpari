package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AuthSession
import com.example.domain.CasinoGameLogic
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.SlotSpinResult
import com.example.domain.WalletInfo
import com.example.domain.WheelSpinResult
import com.example.ui.audio.CasinoSoundEngine
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CasinoSlotsPanel(
    gameId: String,
    session: AuthSession?,
    wallet: WalletInfo?,
    lang: Lang,
    onSpinSlots: suspend (String, Double) -> SlotSpinResult?,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW
    val theme = remember(gameId) { CasinoGameLogic.slotThemeFor(gameId) }

    val themeColors = remember(gameId) {
        when (gameId) {
            "cg-fruits" -> listOf(Color(0xFF4C1D95), Color(0xFF1E1B4B))
            "cg-lion" -> listOf(Color(0xFF78350F), Color(0xFF271506))
            else -> listOf(Color(0xFF1F2937), Color(0xFF0B1120))
        }
    }

    var stake by remember { mutableIntStateOf(1000) }
    var spinning by remember { mutableStateOf(false) }
    var autoRemaining by remember { mutableIntStateOf(0) }
    var stoppedCols by remember { mutableIntStateOf(3) }
    var grid by remember(gameId) {
        val defaultRows = theme.symbols.map { it.first }
        mutableStateOf(
            listOf(
                listOf(defaultRows[1], defaultRows[2], defaultRows[1]),
                listOf(defaultRows[0], defaultRows[0], defaultRows[0]),
                listOf(defaultRows[3], defaultRows[4], defaultRows[3])
            )
        )
    }
    var winningLines by remember(gameId) { mutableStateOf<List<Int>>(emptyList()) }
    var lastSpin by remember(gameId) { mutableStateOf<SlotSpinResult?>(null) }

    suspend fun runSingleSpin(): Boolean {
        if ((wallet?.balance ?: 0.0) < stake) {
            onShowToast("Salio halitoshi. Weka pesa kwanza.")
            return false
        }
        spinning = true
        stoppedCols = 0
        winningLines = emptyList()
        val syms = theme.symbols.map { it.first }
        val result = onSpinSlots(gameId, stake.toDouble())
        if (result == null) {
            stoppedCols = 3
            spinning = false
            return false
        }
        // Staggered reel stop: col 0 -> col 1 -> col 2
        var prevLocked = 0
        for (step in 0 until 9) {
            val lockedCols = when {
                step >= 6 -> 2
                step >= 3 -> 1
                else -> 0
            }
            if (lockedCols > prevLocked) {
                CasinoSoundEngine.playReelLock(lockedCols - 1)
                prevLocked = lockedCols
            } else {
                CasinoSoundEngine.playReelSpinTick()
            }
            stoppedCols = lockedCols
            grid = List(3) { r ->
                List(3) { c ->
                    if (c < lockedCols) result.grid[r][c] else syms[Random.nextInt(syms.size)]
                }
            }
            delay(65)
        }
        CasinoSoundEngine.playReelLock(2)
        stoppedCols = 3
        grid = result.grid
        winningLines = result.winningLines
        lastSpin = result
        spinning = false
        if (result.record.payout > 0.0) {
            CasinoSoundEngine.playJackpotWin()
        } else {
            CasinoSoundEngine.playLoss()
        }
        return true
    }

    fun isCellHighlighted(row: Int, col: Int): Boolean {
        return winningLines.any { line ->
            when (line) {
                0 -> row == 0
                1 -> row == 1
                2 -> row == 2
                3 -> row == col
                4 -> row + col == 2
                else -> false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = ext.aviatorPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, ext.gold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${theme.title.uppercase(Locale.ROOT)} · 5 PAYLINES",
                        color = ext.gold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(color = ext.gold.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "WILD ${theme.wildSymbol} ${theme.wildMultiplierBoost}x",
                            color = ext.gold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // 3x3 Reel Cabinet
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(themeColors))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (r in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (c in 0 until 3) {
                                    val lit = !spinning && isCellHighlighted(r, c)
                                    val colLocked = spinning && c < stoppedCols
                                    Surface(
                                        color = when {
                                            lit -> ext.gold.copy(alpha = 0.2f)
                                            colLocked -> Color(0xFF131B2E)
                                            else -> Color(0xFF090D16)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (lit) 2.dp else 1.dp,
                                            color = when {
                                                lit -> ext.gold
                                                colLocked -> ext.gold.copy(alpha = 0.45f)
                                                else -> Color.White.copy(alpha = 0.14f)
                                            }
                                        ),
                                        modifier = Modifier.weight(1f).height(74.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = grid[r][c], fontSize = 34.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Theme Paytable strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    theme.tripleMultipliers.entries.take(5).forEach { (sym, mult) ->
                        Surface(
                            color = Color.Black.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "3x$sym ${mult.toInt()}x",
                                color = ext.aviatorMuted,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                lastSpin?.let { res ->
                    val won = res.record.payout > 0.0
                    Surface(
                        color = if (won) ext.aviatorGreen.copy(alpha = 0.22f) else ext.aviatorRed.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (won) {
                                "USHINDI (${res.winningLines.size} Paylines)! ${res.record.outcomeSummary} · +${MoneyFormatter.money(res.record.payout, wallet?.currency ?: "TZS")}"
                            } else {
                                "Hakuna payline iliyolingana · Jaribu tena!"
                            },
                            color = if (won) ext.aviatorGreen else Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Stake chips + 1/2 & 2x
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = ext.aviatorControl,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(enabled = !spinning && autoRemaining == 0) {
                                CasinoSoundEngine.playChipPlace()
                                stake = (stake / 2).coerceAtLeast(100)
                            }
                            .testTag("casino_stake_half")
                    ) {
                        Text(
                            text = "½",
                            color = ext.gold,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    listOf(500, 1000, 5000, 10000).forEach { amt ->
                        val selected = stake == amt
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.aviatorControl,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !spinning && autoRemaining == 0) {
                                    CasinoSoundEngine.playChipPlace()
                                    stake = amt
                                }
                                .testTag("casino_stake_$amt")
                        ) {
                            Text(
                                text = MoneyFormatter.intComma(amt),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                    Surface(
                        color = ext.aviatorControl,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(enabled = !spinning && autoRemaining == 0) {
                                CasinoSoundEngine.playChipPlace()
                                stake = (stake * 2).coerceAtMost(100_000)
                            }
                            .testTag("casino_stake_double")
                    ) {
                        Text(
                            text = "2x",
                            color = ext.gold,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                if (session == null) {
                    Button(
                        onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(if (sw) "Ingia Kucheza" else "Login to Play", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !spinning && autoRemaining == 0,
                            onClick = {
                                scope.launch { runSingleSpin() }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                            modifier = Modifier.weight(1.7f).height(52.dp).testTag("casino_play_spin_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (spinning) "Inazunguka…" else "SPIN · ${MoneyFormatter.intComma(stake)}",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (autoRemaining > 0) {
                                    autoRemaining = 0
                                } else if (!spinning) {
                                    scope.launch {
                                        autoRemaining = 5
                                        while (autoRemaining > 0) {
                                            val ok = runSingleSpin()
                                            if (!ok) {
                                                autoRemaining = 0
                                                break
                                            }
                                            autoRemaining -= 1
                                            if (autoRemaining > 0) delay(550)
                                        }
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, if (autoRemaining > 0) ext.aviatorRed else ext.gold),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("casino_auto_spin_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                tint = if (autoRemaining > 0) ext.aviatorRed else ext.gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (autoRemaining > 0) "Stop ($autoRemaining)" else "Auto 5x",
                                color = if (autoRemaining > 0) ext.aviatorRed else ext.gold,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

private val WHEEL_SLICE_COLORS = listOf(
    Color(0xFF334155),
    Color(0xFF16A34A),
    Color(0xFF0EA5E9),
    Color(0xFFF59E0B),
    Color(0xFF475569),
    Color(0xFF8B5CF6),
    Color(0xFFEF4444),
    Color(0xFFD97706)
)

@Composable
fun CasinoWheelPanel(
    session: AuthSession?,
    wallet: WalletInfo?,
    lang: Lang,
    onSpinWheel: suspend (Double, String) -> WheelSpinResult?,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val sw = lang == Lang.SW
    val textMeasurer = rememberTextMeasurer()

    var riskMode by remember { mutableStateOf("CLASSIC") }
    var stake by remember { mutableIntStateOf(1000) }
    var spinning by remember { mutableStateOf(false) }
    var wheelAngle by remember { mutableFloatStateOf(0f) }
    var lastResult by remember { mutableStateOf<WheelSpinResult?>(null) }

    val segments = remember(riskMode) { CasinoGameLogic.wheelSegments(riskMode) }
    val animAngle by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
        label = "lucky_wheel_angle"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = ext.aviatorPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Risk Level Tabs
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LOW" to "Low (Up 3x)", "CLASSIC" to "Classic (10x)", "HIGH" to "Jackpot (25x)").forEach { (mode, label) ->
                        val selected = riskMode == mode
                        Surface(
                            color = if (selected) ext.gold else ext.aviatorControl,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !spinning) {
                                    CasinoSoundEngine.playTap()
                                    riskMode = mode
                                }
                                .testTag("wheel_mode_$mode")
                        ) {
                            Text(
                                text = label,
                                color = if (selected) ext.goldForeground else Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.size(236.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
                        val sweep = 360f / segments.size
                        rotate(animAngle) {
                            segments.forEachIndexed { idx, mult ->
                                val start = idx * sweep - 90f
                                drawArc(
                                    color = WHEEL_SLICE_COLORS[idx % WHEEL_SLICE_COLORS.size],
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    size = Size(size.width, size.height)
                                )
                                val midRad = Math.toRadians((start + sweep / 2f).toDouble())
                                val r = size.minDimension * 0.34f
                                val label = "${if (mult % 1.0 == 0.0) mult.toInt().toString() else mult.toString()}x"
                                val measured = textMeasurer.measure(
                                    text = label,
                                    style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                )
                                val lx = center.x + (cos(midRad) * r).toFloat() - measured.size.width / 2f
                                val ly = center.y + (sin(midRad) * r).toFloat() - measured.size.height / 2f
                                drawText(measured, topLeft = Offset(lx, ly))
                            }
                        }
                        drawCircle(color = Color(0xFF0F172A), radius = 32.dp.toPx())
                        drawCircle(color = Color(0xFFF59E0B), radius = 14.dp.toPx())

                        // Top pointer peg
                        val cx = size.width / 2f
                        val pointer = Path().apply {
                            moveTo(cx - 12.dp.toPx(), -4.dp.toPx())
                            lineTo(cx + 12.dp.toPx(), -4.dp.toPx())
                            lineTo(cx, 18.dp.toPx())
                            close()
                        }
                        drawPath(pointer, Color.White)
                    }
                    Icon(Icons.Filled.Casino, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }

                lastResult?.let { res ->
                    val won = res.record.payout > 0.0
                    Surface(
                        color = if (won) ext.aviatorGreen.copy(alpha = 0.22f) else ext.aviatorRed.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (won) {
                                "USHINDI ${res.multiplier}x! +${MoneyFormatter.money(res.record.payout, wallet?.currency ?: "TZS")}"
                            } else {
                                "0x · Zungusha tena!"
                            },
                            color = if (won) ext.aviatorGreen else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500, 1000, 5000, 10000).forEach { amt ->
                        val selected = stake == amt
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.aviatorControl,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !spinning) {
                                    CasinoSoundEngine.playChipPlace()
                                    stake = amt
                                }
                                .testTag("casino_stake_$amt")
                        ) {
                            Text(
                                text = MoneyFormatter.intComma(amt),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }

                if (session == null) {
                    Button(
                        onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(if (sw) "Ingia Kucheza" else "Login to Play", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        enabled = !spinning,
                        onClick = {
                            if ((wallet?.balance ?: 0.0) < stake) {
                                onShowToast("Salio halitoshi. Weka pesa kwanza.")
                                return@Button
                            }
                            scope.launch {
                                spinning = true
                                val res = onSpinWheel(stake.toDouble(), riskMode)
                                if (res != null) {
                                    val sweep = 360f / segments.size
                                    val target = -(res.segmentIndex * sweep + sweep / 2f)
                                    val curMod = wheelAngle % 360f
                                    wheelAngle += 1440f + (target - curMod)
                                    val delays = listOf(80L, 95L, 110L, 130L, 155L, 190L, 235L, 280L, 330L, 250L)
                                    delays.forEach { d ->
                                        CasinoSoundEngine.playWheelTick()
                                        delay(d)
                                    }
                                    delay(95)
                                    lastResult = res
                                    if (res.record.payout > 0.0) {
                                        CasinoSoundEngine.playJackpotWin()
                                    } else {
                                        CasinoSoundEngine.playLoss()
                                    }
                                }
                                spinning = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("casino_play_spin_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (spinning) "Inazunguka…" else "SPIN WHEEL · ${MoneyFormatter.money(stake.toDouble(), wallet?.currency ?: "TZS")}",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
