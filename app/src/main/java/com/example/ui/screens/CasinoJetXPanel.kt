package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.AviatorRound
import com.example.domain.AviatorStatus
import com.example.domain.MoneyFormatter
import com.example.domain.WalletInfo
import com.example.ui.audio.CasinoSoundEngine
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

private enum class JetXPhase { IDLE, FLYING, CASHED, CRASHED }

@Composable
fun CasinoJetXPanel(
    repo: WinPariRepository,
    session: AuthSession?,
    wallet: WalletInfo?,
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val currency = wallet?.currency ?: "TZS"

    var stakeText by remember { mutableStateOf("1000") }
    var autoCashoutEnabled by remember { mutableStateOf(false) }
    var autoTargetText by remember { mutableStateOf("2.00") }

    var roundId by remember { mutableStateOf<String?>(null) }
    var activeStake by remember { mutableDoubleStateOf(0.0) }
    var phase by remember { mutableStateOf(JetXPhase.IDLE) }
    var mult by remember { mutableDoubleStateOf(1.0) }
    var cashedPayout by remember { mutableDoubleStateOf(0.0) }
    var busy by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<AviatorRound>>(emptyList()) }

    fun reloadHistory() {
        val s = session ?: return
        scope.launch {
            runCatching { repo.aviatorHistory(s) }.onSuccess { rounds ->
                history = rounds.filter { it.gameId == "cg-jetx" }
            }
        }
    }

    fun finishRound(st: AviatorStatus) {
        roundId = null
        if (st.status == "cashed") {
            cashedPayout = st.payout ?: 0.0
            mult = st.cashoutMultiplier ?: mult
            phase = JetXPhase.CASHED
            CasinoSoundEngine.playCashoutWin()
        } else {
            cashedPayout = 0.0
            mult = st.crashPoint ?: 1.0
            phase = JetXPhase.CRASHED
            CasinoSoundEngine.playCrashFlewAway()
        }
        onRefreshWallet()
        reloadHistory()
    }

    fun cashoutNow() {
        val s = session ?: return
        val rid = roundId ?: return
        if (busy) return
        scope.launch {
            busy = true
            runCatching { repo.aviatorCashout(s, rid, gameTitle = "JetX Crash") }
                .onSuccess { st ->
                    finishRound(st)
                    if (st.status == "cashed") {
                        onShowToast("JetX Cashout! +${MoneyFormatter.money(st.payout, currency)}")
                    }
                }
                .onFailure { onShowToast(it.message ?: "Cashout imeshindikana") }
            busy = false
        }
    }

    LaunchedEffect(session?.userId) {
        if (session == null) {
            history = emptyList()
            roundId = null
            phase = JetXPhase.IDLE
            return@LaunchedEffect
        }
        runCatching { repo.aviatorHistory(session) }.onSuccess { rounds ->
            val jetx = rounds.filter { it.gameId == "cg-jetx" }
            history = jetx
            val flying = jetx.firstOrNull { it.status == "flying" }
            if (flying != null) {
                roundId = flying.id
                activeStake = flying.stake
                phase = JetXPhase.FLYING
            }
        }
    }

    LaunchedEffect(roundId, phase, session?.userId) {
        val s = session ?: return@LaunchedEffect
        val rid = roundId ?: return@LaunchedEffect
        if (phase != JetXPhase.FLYING) return@LaunchedEffect
        while (isActive && roundId == rid && phase == JetXPhase.FLYING) {
            runCatching { repo.aviatorStatus(s, rid) }.onSuccess { st ->
                if (st.status != "flying") {
                    finishRound(st)
                } else {
                    val m = st.multiplier ?: 1.0
                    mult = m
                    CasinoSoundEngine.playClimbTick(m)
                    val target = autoTargetText.toDoubleOrNull()
                    if (autoCashoutEnabled && target != null && target >= 1.1 && m >= target && !busy) {
                        cashoutNow()
                    }
                }
            }
            delay(100)
        }
    }

    val progress = ((ln(max(1.0, mult)) / ln(10.0)).coerceIn(0.0, 1.0)).toFloat()
    val orbitMilestone = when {
        mult >= 10.0 -> "GALAXY 10x+"
        mult >= 5.0 -> "SATURN 5x+"
        mult >= 2.0 -> "MARS 2x+"
        else -> "LAUNCHPAD"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // History Crash Badges
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            history.take(10).forEach { r ->
                val cp = r.crashPoint ?: r.cashoutMultiplier ?: 1.0
                val col = when {
                    cp >= 5.0 -> ext.gold
                    cp >= 2.0 -> ext.aviatorGreen
                    else -> Color(0xFF38BDF8)
                }
                Surface(color = Color(0xFF161E35), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, col.copy(alpha = 0.5f))) {
                    Text(
                        text = String.format(Locale.US, "%.2fx", cp),
                        color = col,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Cosmic Launchpad Display
        Surface(
            color = Color(0xFF0A0F24),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF050816), Color(0xFF131B3A)))
                    )
                    .padding(14.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridColor = Color(0xFF38BDF8).copy(alpha = 0.06f)
                    for (i in 1..4) {
                        drawLine(gridColor, Offset(size.width * (i / 5f), 0f), Offset(size.width * (i / 5f), size.height), strokeWidth = 1f)
                        drawLine(gridColor, Offset(0f, size.height * (i / 5f)), Offset(size.width, size.height * (i / 5f)), strokeWidth = 1f)
                    }
                    // Stars
                    val starOffsets = listOf(0.15f to 0.18f, 0.42f to 0.12f, 0.78f to 0.22f, 0.65f to 0.45f, 0.25f to 0.62f, 0.88f to 0.7f)
                    starOffsets.forEach { (sx, sy) ->
                        drawCircle(Color.White.copy(alpha = 0.45f), radius = 2.dp.toPx(), center = Offset(size.width * sx, size.height * sy))
                    }
                    // Jet trajectory curve with sky glow
                    if (phase == JetXPhase.FLYING || phase == JetXPhase.CASHED) {
                        val endX = size.width * (0.12f + progress * 0.76f)
                        val endY = size.height * (0.85f - progress * 0.65f)
                        val fillPath = Path().apply {
                            moveTo(size.width * 0.08f, size.height * 0.88f)
                            quadraticTo(size.width * 0.4f, size.height * 0.8f, endX, endY)
                            lineTo(endX, size.height * 0.88f)
                            close()
                        }
                        drawPath(fillPath, Color(0xFF38BDF8).copy(alpha = 0.15f))
                        val path = Path().apply {
                            moveTo(size.width * 0.08f, size.height * 0.88f)
                            quadraticTo(size.width * 0.4f, size.height * 0.8f, endX, endY)
                        }
                        drawPath(path, Color(0xFF38BDF8), style = Stroke(width = 4.dp.toPx()))
                        drawCircle(Color(0xFFF59E0B), radius = 10.dp.toPx(), center = Offset(endX, endY))
                        drawCircle(Color.White, radius = 5.dp.toPx(), center = Offset(endX, endY))
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                        Text(orbitMilestone, color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val multColor = when (phase) {
                        JetXPhase.CRASHED -> ext.aviatorRed
                        JetXPhase.CASHED -> ext.aviatorGreen
                        else -> Color.White
                    }
                    Text(
                        text = String.format(Locale.US, "%.2fx", mult),
                        color = multColor,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("jetx_multiplier_text")
                    )
                    when (phase) {
                        JetXPhase.CRASHED -> Text("JET EXPLODED!", color = ext.aviatorRed, fontWeight = FontWeight.ExtraBold)
                        JetXPhase.CASHED -> Text("EJECTED +${MoneyFormatter.money(cashedPayout, currency)}", color = ext.aviatorGreen, fontWeight = FontWeight.ExtraBold)
                        JetXPhase.FLYING -> Text("ALTITUDE CLIMBING · ${MoneyFormatter.money(activeStake * mult, currency)}", color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        JetXPhase.IDLE -> Text("READY FOR LAUNCH", color = ext.aviatorMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Controls Card
        Surface(
            color = ext.aviatorPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = stakeText,
                        onValueChange = { if (phase != JetXPhase.FLYING) stakeText = it.filter(Char::isDigit).take(7) },
                        label = { Text("Stake ($currency)", color = ext.aviatorMuted) },
                        enabled = phase != JetXPhase.FLYING,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).testTag("jetx_stake_input")
                    )
                    OutlinedButton(
                        enabled = phase != JetXPhase.FLYING,
                        onClick = {
                            val v = (stakeText.toIntOrNull() ?: 1000) / 2
                            stakeText = max(500, v).toString()
                        }
                    ) { Text("½", color = Color.White, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        enabled = phase != JetXPhase.FLYING,
                        onClick = {
                            val v = (stakeText.toIntOrNull() ?: 1000) * 2
                            stakeText = min(1_000_000, v).toString()
                        }
                    ) { Text("2x", color = Color.White, fontWeight = FontWeight.Bold) }
                }

                // Auto Cashout row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(
                            checked = autoCashoutEnabled,
                            onCheckedChange = { autoCashoutEnabled = it },
                            enabled = phase != JetXPhase.FLYING
                        )
                        Text("Auto Cashout", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1.50", "2.00", "5.00").forEach { preset ->
                            Surface(
                                color = if (autoTargetText == preset) Color(0xFF38BDF8) else ext.aviatorControl,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable(enabled = phase != JetXPhase.FLYING) { autoTargetText = preset }
                            ) {
                                Text(
                                    text = "${preset}x",
                                    color = if (autoTargetText == preset) Color.Black else Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (session == null) {
                    Button(
                        onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("Ingia Kucheza JetX", fontWeight = FontWeight.Bold)
                    }
                } else if (phase == JetXPhase.FLYING && roundId != null) {
                    val livePayout = activeStake * mult
                    Button(
                        enabled = !busy,
                        onClick = { cashoutNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("jetx_cashout_btn")
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CASH OUT · ${MoneyFormatter.money(livePayout, currency)}",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Button(
                        enabled = !busy,
                        onClick = {
                            val st = stakeText.toDoubleOrNull() ?: 0.0
                            if (st < 100.0) {
                                onShowToast("Weka dau halali")
                                return@Button
                            }
                            if ((wallet?.balance ?: 0.0) < st) {
                                onShowToast("Salio halitoshi. Weka pesa kwanza.")
                                return@Button
                            }
                            scope.launch {
                                busy = true
                                runCatching { repo.aviatorStart(session, st, gameTitle = "JetX Crash") }
                                    .onSuccess { rid ->
                                        roundId = rid
                                        activeStake = st
                                        mult = 1.0
                                        cashedPayout = 0.0
                                        phase = JetXPhase.FLYING
                                        CasinoSoundEngine.playTakeoff()
                                        onRefreshWallet()
                                    }
                                    .onFailure { onShowToast(it.message ?: "Imeshindikana kurusha JetX") }
                                busy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("jetx_launch_btn")
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LAUNCH JETX · ${MoneyFormatter.money(stakeText.toDoubleOrNull() ?: 0.0, currency)}", fontWeight = FontWeight.ExtraBold)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.aviatorGreen, modifier = Modifier.size(14.dp))
                    Text("Provably Fair SHA-256 · Live Room Wallet", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
