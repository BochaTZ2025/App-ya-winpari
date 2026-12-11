package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.AviatorLogic
import com.example.domain.AviatorRound
import com.example.domain.AviatorStatus
import com.example.domain.Lang
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MoneyFormatter
import com.example.domain.SiteSettings
import com.example.domain.WalletInfo
import com.example.ui.audio.CasinoSoundEngine
import com.example.ui.components.CrashGameWebView
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

private enum class AviatorPhase { IDLE, FLYING, CASHED, CRASHED }

@Composable
fun AviatorScreen(
    repo: WinPariRepository,
    session: AuthSession?,
    wallet: WalletInfo?,
    settings: SiteSettings,
    liveFeed: List<LiveCasinoFeedRow> = emptyList(),
    aviatorPanelMap: Map<String, Int>,
    soundEnabled: Boolean = true,
    onToggleSound: (Boolean) -> Unit = {},
    onSavePanel: (String, Int) -> Unit,
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onBackToCasino: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()

    var stake0 by remember { mutableStateOf("1000") }
    var stake1 by remember { mutableStateOf("2000") }
    var autoCashout0 by remember { mutableStateOf(false) }
    var autoCashout1 by remember { mutableStateOf(false) }
    var autoTarget0 by remember { mutableStateOf("2.00") }
    var autoTarget1 by remember { mutableStateOf("2.50") }

    // Panel Bet | Auto tab mode + Auto Bet loop configuration
    var panelTab0 by remember { mutableStateOf("bet") } // "bet" | "auto"
    var panelTab1 by remember { mutableStateOf("bet") }
    var autoRounds0 by remember { mutableIntStateOf(10) } // 5, 10, 25, -1 (unlimited)
    var autoRounds1 by remember { mutableIntStateOf(10) }
    var autoBetPanel by remember { mutableStateOf<Int?>(null) } // 0 or 1 when auto bet loop is running
    var autoBetRemaining by remember { mutableIntStateOf(0) } // >0 or -1 for infinite
    var autoCountdownMs by remember { mutableIntStateOf(0) }

    var activePanel by remember { mutableStateOf<Int?>(null) }
    var roundId by remember { mutableStateOf<String?>(null) }
    var roundStake by remember { mutableDoubleStateOf(0.0) }
    var phase by remember { mutableStateOf(AviatorPhase.IDLE) }
    var mult by remember { mutableDoubleStateOf(1.0) }
    var cashedPayout by remember { mutableDoubleStateOf(0.0) }
    var cashedAtMult by remember { mutableDoubleStateOf(0.0) }
    var planeFlewAway by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var cashingOut by remember { mutableStateOf(false) }
    var recovering by remember { mutableStateOf(true) }
    var connectionError by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<AviatorRound>>(emptyList()) }
    var historyError by remember { mutableStateOf(false) }
    var historyFilter by remember { mutableStateOf("all") } // "all" | "cashed" | "crashed"
    var verifyRound by remember { mutableStateOf<AviatorRound?>(null) }
    var arcadeMode by remember { mutableStateOf(true) }

    val minStake = settings.minStake
    val maxStake = settings.maxStake
    val maxPayout = settings.maxPayout
    val balance = wallet?.balance ?: 0.0
    val currency = wallet?.currency ?: settings.currency

    fun stopAutoBet(reason: String? = null) {
        autoBetPanel = null
        autoBetRemaining = 0
        autoCountdownMs = 0
        if (!reason.isNullOrBlank()) {
            onShowToast(reason)
        }
    }

    fun refreshHistory() {
        val s = session ?: return
        scope.launch {
            runCatching { repo.aviatorHistory(s) }
                .onSuccess { list ->
                    history = list.filter { it.gameId == "cg-aviator" }
                    historyError = false
                }
                .onFailure { historyError = true }
        }
    }

    fun finishRound(status: AviatorStatus) {
        cashingOut = false
        connectionError = false
        if (status.status == "cashed") {
            cashedPayout = status.payout ?: 0.0
            cashedAtMult = status.cashoutMultiplier ?: mult
            phase = AviatorPhase.CASHED
            if (status.flewAway) {
                mult = status.crashPoint ?: status.multiplier ?: mult
                planeFlewAway = true
                roundId = null
                CasinoSoundEngine.playCrashFlewAway()
            } else {
                planeFlewAway = false
                CasinoSoundEngine.playCashoutWin()
                // Keep roundId active so polling continues until crashPoint (FLEW AWAY!)
            }
        } else {
            cashedPayout = 0.0
            cashedAtMult = 0.0
            mult = status.crashPoint ?: 1.0
            planeFlewAway = true
            phase = AviatorPhase.CRASHED
            roundId = null
            CasinoSoundEngine.playCrashFlewAway()
        }
        onRefreshWallet()
        refreshHistory()
    }

    fun cashoutRound() {
        val s = session ?: return
        val id = roundId ?: return
        if (busy || cashingOut || phase != AviatorPhase.FLYING) return
        scope.launch {
            cashingOut = true
            busy = true
            runCatching { repo.aviatorCashout(s, id, gameTitle = "Aviator") }
                .onSuccess { st ->
                    finishRound(st)
                    if (st.status == "cashed") {
                        CasinoSoundEngine.playCashoutWin()
                        onShowToast("Umetoa ${MoneyFormatter.money(st.payout, currency)} @ ${String.format(Locale.US, "%.2fx", st.cashoutMultiplier ?: mult)}")
                    }
                }
                .onFailure { onShowToast(it.message ?: "Cashout imeshindikana") }
            cashingOut = false
            busy = false
        }
    }

    fun startRound(panel: Int, fromAutoBet: Boolean = false) {
        val s = session ?: return
        val amount = (if (panel == 0) stake0 else stake1).toDoubleOrNull() ?: 0.0
        if (recovering || phase == AviatorPhase.FLYING || busy) return
        if (!AviatorLogic.validStake(amount, minStake, maxStake, balance)) {
            if (fromAutoBet) {
                stopAutoBet("Auto Bet imesimama: salio au dau halikubaliki")
            } else {
                onShowToast("Angalia dau au salio lako kwanza")
            }
            return
        }
        scope.launch {
            busy = true
            runCatching { repo.aviatorStart(s, amount, gameTitle = "Aviator") }
                .onSuccess { id ->
                    onSavePanel(id, panel)
                    activePanel = panel
                    roundStake = amount
                    roundId = id
                    cashedPayout = 0.0
                    cashedAtMult = 0.0
                    planeFlewAway = false
                    autoCountdownMs = 0
                    mult = 1.0
                    phase = AviatorPhase.FLYING
                    CasinoSoundEngine.playTakeoff()
                    onRefreshWallet()
                }
                .onFailure { err ->
                    // Recover any flying round if backend already had an active one
                    val recovered = runCatching { repo.aviatorHistory(s) }.getOrNull()
                        ?.firstOrNull { it.status == "flying" && it.gameId == "cg-aviator" }
                    if (recovered != null) {
                        val p = aviatorPanelMap[recovered.id] ?: panel
                        activePanel = p
                        roundStake = recovered.stake
                        roundId = recovered.id
                        planeFlewAway = false
                        phase = AviatorPhase.FLYING
                    } else {
                        if (fromAutoBet) stopAutoBet("Auto Bet imesimama: ${err.message ?: "hitilafu"}")
                        else onShowToast(err.message ?: "Imeshindikana kuanza")
                    }
                }
            busy = false
        }
    }

    fun startAutoBet(panel: Int) {
        val s = session ?: return
        if (recovering || phase == AviatorPhase.FLYING || busy) return
        val amount = (if (panel == 0) stake0 else stake1).toDoubleOrNull() ?: 0.0
        if (!AviatorLogic.validStake(amount, minStake, maxStake, balance)) {
            onShowToast("Angalia dau au salio kabla ya kuanza Auto Bet")
            return
        }
        val selectedCount = if (panel == 0) autoRounds0 else autoRounds1
        autoBetPanel = panel
        autoBetRemaining = if (selectedCount > 0) selectedCount - 1 else -1
        autoCountdownMs = 0
        startRound(panel, fromAutoBet = true)
    }

    // Recover unfinished round on login / mount
    LaunchedEffect(session?.userId) {
        roundId = null
        phase = AviatorPhase.IDLE
        mult = 1.0
        activePanel = null
        roundStake = 0.0
        stopAutoBet()
        if (session == null) {
            history = emptyList()
            recovering = false
            return@LaunchedEffect
        }
        recovering = true
        runCatching { repo.aviatorHistory(session) }
            .onSuccess { list ->
                val avRounds = list.filter { it.gameId == "cg-aviator" }
                history = avRounds
                historyError = false
                val active = avRounds.firstOrNull { it.status == "flying" }
                if (active != null) {
                    val panel = aviatorPanelMap[active.id] ?: 0
                    if (panel == 1) stake1 = active.stake.toInt().toString()
                    else stake0 = active.stake.toInt().toString()
                    activePanel = panel
                    roundStake = active.stake
                    roundId = active.id
                    phase = AviatorPhase.FLYING
                }
            }
            .onFailure { historyError = true }
        recovering = false
    }

    // Smooth 100ms active round polling loop + post-cashout flight up to FLEW AWAY!
    LaunchedEffect(roundId, phase, planeFlewAway, session?.accessToken) {
        val id = roundId ?: return@LaunchedEffect
        val s = session ?: return@LaunchedEffect
        val shouldPoll = phase == AviatorPhase.FLYING || (phase == AviatorPhase.CASHED && !planeFlewAway)
        if (!shouldPoll) return@LaunchedEffect
        while (isActive && roundId == id && (phase == AviatorPhase.FLYING || (phase == AviatorPhase.CASHED && !planeFlewAway))) {
            var errorHit = false
            runCatching { repo.aviatorStatus(s, id) }
                .onSuccess { st ->
                    connectionError = false
                    if (phase == AviatorPhase.FLYING) {
                        if (st.status != "flying") {
                            finishRound(st)
                        } else {
                            val curM = st.multiplier ?: 1.0
                            mult = curM
                            CasinoSoundEngine.playClimbTick(curM)
                            val autoOn = if (activePanel == 1) autoCashout1 else autoCashout0
                            val targetVal = (if (activePanel == 1) autoTarget1 else autoTarget0).toDoubleOrNull() ?: 999.0
                            if (autoOn && targetVal >= 1.05 && curM >= targetVal && !cashingOut) {
                                cashoutRound()
                            }
                        }
                    } else if (phase == AviatorPhase.CASHED) {
                        val curM = st.multiplier ?: mult
                        mult = curM
                        if (st.flewAway || st.status == "crashed") {
                            mult = st.crashPoint ?: mult
                            planeFlewAway = true
                            roundId = null
                            CasinoSoundEngine.playCrashFlewAway()
                            refreshHistory()
                        } else {
                            CasinoSoundEngine.playClimbTick(curM)
                        }
                    }
                }
                .onFailure {
                    errorHit = true
                    connectionError = true
                }
            val stillPolling = roundId == id && (phase == AviatorPhase.FLYING || (phase == AviatorPhase.CASHED && !planeFlewAway))
            if (!stillPolling) break
            delay(if (errorHit) 1200L else 100L)
        }
    }

    // 5-second intermission cooldown after FLEW AWAY! (for both Auto Bet countdown and stage reset)
    LaunchedEffect(phase, planeFlewAway, autoBetPanel, autoBetRemaining, session?.userId) {
        val roundCompleted = phase == AviatorPhase.CRASHED || (phase == AviatorPhase.CASHED && planeFlewAway)
        if (!roundCompleted) return@LaunchedEffect

        val totalWaitMs = 5000
        autoCountdownMs = totalWaitMs
        while (isActive && autoCountdownMs > 0 && phase != AviatorPhase.FLYING && phase != AviatorPhase.IDLE) {
            delay(100L)
            autoCountdownMs = (autoCountdownMs - 100).coerceAtLeast(0)
        }
        if (!isActive || phase == AviatorPhase.FLYING || phase == AviatorPhase.IDLE) return@LaunchedEffect

        val targetPanel = autoBetPanel
        if (targetPanel != null && session != null) {
            if (autoBetRemaining == 0) {
                stopAutoBet("Auto Bet imekamilika!")
                phase = AviatorPhase.IDLE
                mult = 1.0
            } else {
                if (autoBetRemaining > 0) {
                    autoBetRemaining -= 1
                }
                startRound(targetPanel, fromAutoBet = true)
            }
        } else {
            // Return stage cleanly to TAYARI KUPAA after the 5-second post-crash wait
            phase = AviatorPhase.IDLE
            mult = 1.0
            cashedPayout = 0.0
            cashedAtMult = 0.0
            planeFlewAway = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { roundId = null }
    }

    val past = remember(history, roundId, planeFlewAway) {
        history.filter { it.status != "flying" && (it.id != roundId || planeFlewAway) }
    }
    val filteredPast = remember(past, historyFilter) {
        when (historyFilter) {
            "cashed" -> past.filter { it.status == "cashed" }
            "crashed" -> past.filter { it.status == "crashed" }
            else -> past
        }
    }
    val locked = phase == AviatorPhase.FLYING || busy || recovering || session == null
    val ready = session != null && !recovering && wallet != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.aviatorBg)
    ) {
        // Luxury Aviator Header Bar
        Surface(
            color = ext.aviatorPanel,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onBackToCasino,
                        modifier = Modifier.size(40.dp).testTag("aviator_back_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Rudi Kasino",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Aviator",
                        color = ext.aviatorRed,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                    Surface(
                        color = ext.aviatorGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ext.aviatorGreen.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(ext.aviatorGreen))
                            Text("LIVE", color = ext.aviatorGreen, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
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
                            .testTag("aviator_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Zima sauti" else "Washa sauti",
                            tint = if (soundEnabled) ext.gold else ext.aviatorMuted,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }

                    Surface(
                        color = Color(0xFF0C111E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clickable { onNavigate("${Routes.WALLET}?tab=deposit") }
                            .testTag("aviator_wallet_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.AccountBalanceWallet,
                                contentDescription = "Fungua pochi",
                                tint = ext.gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (session == null) "Guest" else MoneyFormatter.money(balance, currency),
                                color = ext.aviatorGreen,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // Mode Switcher Bar: HTML5 Arcade (Canvas + Web Audio) vs WinPari Live (Server Wallet)
        Surface(
            color = Color(0xFF0E131F),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)),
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
                    color = Color(0xFF141923),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(true to "HTML5 Arcade", false to "WinPari Live").forEach { (isArcade, label) ->
                            val selected = arcadeMode == isArcade
                            Surface(
                                color = if (selected) ext.aviatorRed else Color.Transparent,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clickable { arcadeMode = isArcade }
                                    .testTag(if (isArcade) "aviator_mode_arcade" else "aviator_mode_live")
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else ext.aviatorMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (arcadeMode) "SHA-256 · 60fps" else "Live Wallet · TZS",
                    color = ext.aviatorMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (arcadeMode) {
            CrashGameWebView(
                assetFileName = "aviator.html",
                backgroundColorHex = "#0b0e14",
                soundEnabled = soundEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                testTag = "aviator_html5_webview"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ext.aviatorBg),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {

        // Color-Coded Past Multipliers Pill Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = ext.aviatorMuted, modifier = Modifier.size(16.dp))
                if (past.isEmpty()) {
                    Text("Weka dau uone matokeo ya mizunguko", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall)
                } else {
                    past.take(20).forEach { r ->
                        val crashVal = r.crashPoint ?: r.cashoutMultiplier ?: 1.0
                        val pillColor = when {
                            crashVal >= 10.0 -> Color(0xFFC017B4)
                            crashVal >= 2.0 -> ext.aviatorViolet
                            else -> ext.aviatorCyan
                        }
                        Surface(
                            color = pillColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { verifyRound = r }
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", crashVal),
                                color = pillColor,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Pro Radar Flight Stage
        item {
            val xPct = remember(mult) { min(78f, ((ln(max(1.0, mult)) / ln(10.0)) * 78.0).toFloat()) }
            val yPct = remember(mult) { min(65f, ((ln(max(1.0, mult)) / ln(10.0)) * 65.0).toFloat()) }

            Surface(
                color = ext.aviatorPanel,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.5.dp,
                    when (phase) {
                        AviatorPhase.CRASHED -> ext.aviatorRed.copy(alpha = 0.65f)
                        AviatorPhase.CASHED -> ext.aviatorGreen.copy(alpha = 0.65f)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.48f)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    if (phase == AviatorPhase.FLYING) Color(0xFF281022) else Color(0xFF171B2E),
                                    Color(0xFF0A0D18)
                                )
                            )
                        )
                ) {
                    val w = maxWidth
                    val h = maxHeight

                    // Subtle Radar Grid + Flight Curve
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridColor = Color.White.copy(alpha = 0.05f)
                        for (i in 1..4) {
                            val gx = size.width * (i / 5f)
                            val gy = size.height * (i / 5f)
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        }

                        if (phase != AviatorPhase.IDLE) {
                            val sx = size.width * 0.04f
                            val sy = size.height * 0.92f
                            val ex = size.width * ((12f + xPct) / 100f)
                            val ey = size.height * ((86f - yPct) / 100f)
                            val cx = size.width * ((4f + xPct * 0.6f) / 100f)
                            val cy = size.height * 0.92f

                            val fillPath = Path().apply {
                                moveTo(sx, sy)
                                quadraticTo(cx, cy, ex, ey)
                                lineTo(ex, sy)
                                close()
                            }
                            drawPath(
                                fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        ext.aviatorRed.copy(alpha = 0.28f),
                                        ext.aviatorRed.copy(alpha = 0.02f)
                                    )
                                )
                            )

                            val linePath = Path().apply {
                                moveTo(sx, sy)
                                quadraticTo(cx, cy, ex, ey)
                            }
                            drawPath(linePath, color = ext.aviatorRed, style = Stroke(width = 7f))
                        }
                    }

                    // Top Stage Badges
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.aviatorCyan, modifier = Modifier.size(12.dp))
                            Text("Provably Fair", color = ext.aviatorCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    ) {
                        Text(
                            text = when {
                                phase == AviatorPhase.FLYING -> "INAPAA"
                                phase == AviatorPhase.CASHED && !planeFlewAway -> "INAPAA · UMETOA"
                                phase == AviatorPhase.CASHED && planeFlewAway -> "PEPERUKA"
                                phase == AviatorPhase.CRASHED -> "PEPERUKA"
                                else -> "TAYARI"
                            },
                            color = when {
                                phase == AviatorPhase.FLYING -> ext.gold
                                phase == AviatorPhase.CASHED && !planeFlewAway -> ext.aviatorGreen
                                phase == AviatorPhase.CASHED && planeFlewAway -> ext.aviatorRed
                                phase == AviatorPhase.CRASHED -> ext.aviatorRed
                                else -> ext.aviatorMuted
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Plane Graphic (continues flying after cashout until FLEW AWAY!)
                    if (phase != AviatorPhase.CRASHED && !(phase == AviatorPhase.CASHED && planeFlewAway)) {
                        val planeX = w * ((12f + xPct) / 100f) - 42.dp
                        val planeY = h * ((86f - yPct) / 100f) - 42.dp
                        Image(
                            painter = painterResource(R.drawable.img_aviator_plane),
                            contentDescription = "Ndege nyekundu ya Aviator",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .offset(x = planeX.coerceAtLeast(4.dp), y = planeY.coerceAtLeast(10.dp))
                                .size(90.dp)
                                .rotate(if (phase == AviatorPhase.FLYING || (phase == AviatorPhase.CASHED && !planeFlewAway)) -14f else -8f)
                        )
                    }

                    // Center HUD Readout
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (phase == AviatorPhase.IDLE) {
                            Text(
                                text = "Aviator",
                                color = ext.aviatorRed,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic
                            )
                            Text(
                                text = "TAYARI KUPAA · PLACE BET",
                                color = ext.aviatorMuted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = String.format(Locale.US, "%.2fx", mult),
                                color = when {
                                    phase == AviatorPhase.CRASHED -> ext.aviatorRed
                                    phase == AviatorPhase.CASHED && planeFlewAway -> ext.aviatorRed
                                    else -> Color.White
                                },
                                fontSize = 52.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.testTag("aviator_multiplier_display")
                            )
                            when {
                                phase == AviatorPhase.FLYING -> {
                                    val liveWin = min(roundStake * mult, maxPayout)
                                    Surface(
                                        color = ext.aviatorGreen.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, ext.aviatorGreen.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "Payout: ${MoneyFormatter.money(liveWin, currency)}",
                                            color = ext.aviatorGreen,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                phase == AviatorPhase.CRASHED -> {
                                    Surface(
                                        color = ext.aviatorRed.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "FLEW AWAY!",
                                            color = ext.aviatorRed,
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                phase == AviatorPhase.CASHED -> {
                                    if (planeFlewAway) {
                                        Surface(
                                            color = ext.aviatorRed.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "FLEW AWAY!",
                                                color = ext.aviatorRed,
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        color = ext.aviatorGreen.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, ext.aviatorGreen)
                                    ) {
                                        Text(
                                            text = "CASHED @ ${String.format(Locale.US, "%.2fx", cashedAtMult)} · +${MoneyFormatter.money(cashedPayout, currency)}",
                                            color = ext.aviatorGreen,
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5-second Post-Flight / Auto Bet Intermission Countdown Banner
                    val roundEnded = phase == AviatorPhase.CRASHED || (phase == AviatorPhase.CASHED && planeFlewAway)
                    if (roundEnded && autoCountdownMs > 0) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.86f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (autoBetPanel != null) {
                                        "Auto Bet (Dau ${(autoBetPanel ?: 0) + 1}) in ${String.format(Locale.US, "%.1fs", autoCountdownMs / 1000.0)}"
                                    } else {
                                        "Next round in ${String.format(Locale.US, "%.1fs", autoCountdownMs / 1000.0)}"
                                    },
                                    color = ext.gold,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (autoBetPanel != null) {
                                    Surface(
                                        color = ext.aviatorRed,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.clickable { stopAutoBet("Auto Bet imesimamishwa") }
                                    ) {
                                        Text(
                                            text = "STOP",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (autoCountdownMs / 5000f).coerceIn(0f, 1f) },
                                color = ext.gold,
                                trackColor = ext.aviatorControl,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                            )
                        }
                    } else if (connectionError) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(ext.aviatorPanel.copy(alpha = 0.92f))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Muunganisho umekatika. Tunahakiki mchezo…",
                                color = ext.gold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Dual Stake Panels with Bet | Auto Tabs + Auto Bet + Auto Cashout
        item {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AviatorStakePanelCard(
                    index = 0,
                    panelTab = panelTab0,
                    onPanelTabChange = { panelTab0 = it },
                    stake = stake0,
                    onChange = { stake0 = it },
                    autoCashoutEnabled = autoCashout0,
                    onToggleAutoCashout = { autoCashout0 = it },
                    autoTarget = autoTarget0,
                    onAutoTargetChange = { autoTarget0 = it },
                    autoRoundsCount = autoRounds0,
                    onAutoRoundsChange = { autoRounds0 = it },
                    autoBetRunningHere = autoBetPanel == 0,
                    autoBetRemaining = if (autoBetPanel == 0) autoBetRemaining else 0,
                    onStartAutoBet = { startAutoBet(0) },
                    onStopAutoBet = { stopAutoBet("Auto Bet imesimamishwa") },
                    onBet = { startRound(0) },
                    onCashout = { cashoutRound() },
                    min = minStake,
                    max = maxStake,
                    balance = balance,
                    currency = currency,
                    payout = min(roundStake * mult, maxPayout),
                    signedIn = session != null,
                    loading = recovering,
                    ready = ready,
                    locked = locked,
                    busy = busy,
                    flying = phase == AviatorPhase.FLYING,
                    ownsRound = activePanel == 0,
                    onLogin = { onNavigate("${Routes.AUTH}?mode=login") },
                    onWallet = { onNavigate("${Routes.WALLET}?tab=deposit") }
                )
                AviatorStakePanelCard(
                    index = 1,
                    panelTab = panelTab1,
                    onPanelTabChange = { panelTab1 = it },
                    stake = stake1,
                    onChange = { stake1 = it },
                    autoCashoutEnabled = autoCashout1,
                    onToggleAutoCashout = { autoCashout1 = it },
                    autoTarget = autoTarget1,
                    onAutoTargetChange = { autoTarget1 = it },
                    autoRoundsCount = autoRounds1,
                    onAutoRoundsChange = { autoRounds1 = it },
                    autoBetRunningHere = autoBetPanel == 1,
                    autoBetRemaining = if (autoBetPanel == 1) autoBetRemaining else 0,
                    onStartAutoBet = { startAutoBet(1) },
                    onStopAutoBet = { stopAutoBet("Auto Bet imesimamishwa") },
                    onBet = { startRound(1) },
                    onCashout = { cashoutRound() },
                    min = minStake,
                    max = maxStake,
                    balance = balance,
                    currency = currency,
                    payout = min(roundStake * mult, maxPayout),
                    signedIn = session != null,
                    loading = recovering,
                    ready = ready,
                    locked = locked,
                    busy = busy,
                    flying = phase == AviatorPhase.FLYING,
                    ownsRound = activePanel == 1,
                    onLogin = { onNavigate("${Routes.AUTH}?mode=login") },
                    onWallet = { onNavigate("${Routes.WALLET}?tab=deposit") }
                )
            }
        }

        // Limits + Retry
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dau: ${MoneyFormatter.money(minStake, currency)} – ${MoneyFormatter.money(maxStake, currency)}",
                    color = ext.aviatorMuted,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = "Max Payout: ${MoneyFormatter.money(maxPayout, currency)}",
                    color = ext.aviatorMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (historyError) {
                TextButton(
                    onClick = { refreshHistory(); onRefreshWallet() },
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = ext.gold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Jaribu tena", color = ext.gold)
                }
            }
        }

        // Real + Sample Active Players Feed on Aviator
        item {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                LiveCasinoPlayersSection(
                    feed = liveFeed,
                    currency = currency,
                    lang = Lang.SW,
                    filterGameId = "cg-aviator",
                    darkSurface = true,
                    liveMultiplier = mult,
                    roundFlying = phase == AviatorPhase.FLYING || (phase == AviatorPhase.CASHED && !planeFlewAway),
                    roundFlewAway = phase == AviatorPhase.CRASHED || (phase == AviatorPhase.CASHED && planeFlewAway)
                )
            }
        }

        // My recent Aviator rounds with Filters & Provably Fair verification
        if (past.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Historia ya Aviator Yako (${filteredPast.size})",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "Zote", "cashed" to "Umetoa", "crashed" to "Imeruka").forEach { (k, label) ->
                            val selected = historyFilter == k
                            Surface(
                                color = if (selected) ext.aviatorRed else ext.aviatorPanel,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clickable { historyFilter = k }
                                    .testTag("aviator_history_filter_$k")
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else ext.aviatorMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        color = ext.aviatorPanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Column {
                            filteredPast.take(12).forEachIndexed { idx, r ->
                                if (idx > 0) HorizontalDivider(color = ext.aviatorControl)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { verifyRound = r }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify Fair Hash", tint = ext.aviatorCyan, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Dau ${MoneyFormatter.money(r.stake, currency)}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = if (r.status == "cashed") {
                                            "+${MoneyFormatter.money(r.payout, currency)} (${String.format(Locale.US, "%.2fx", r.cashoutMultiplier ?: 1.0)})"
                                        } else {
                                            "Imeruka ${String.format(Locale.US, "%.2fx", r.crashPoint ?: 1.0)}"
                                        },
                                        color = if (r.status == "cashed") ext.aviatorGreen else ext.aviatorRed,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    verifyRound?.let { r ->
        AlertDialog(
            onDismissRequest = { verifyRound = null },
            icon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.aviatorCyan) },
            title = { Text("Provably Fair Check", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Round ID: ${r.id.take(12)}", style = MaterialTheme.typography.bodySmall)
                    Text("Crash Point: ${String.format(Locale.US, "%.2fx", r.crashPoint ?: 1.0)}", fontWeight = FontWeight.Bold)
                    Text("SHA-256 Seed Hash:", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = r.serverSeedHash.ifBlank { AviatorLogic.fairHash(r.id, r.crashPoint ?: 1.0) },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { verifyRound = null }) { Text("Sawa") }
            }
        )
    }
}

@Composable
private fun AviatorStakePanelCard(
    index: Int,
    panelTab: String,
    onPanelTabChange: (String) -> Unit,
    stake: String,
    onChange: (String) -> Unit,
    autoCashoutEnabled: Boolean,
    onToggleAutoCashout: (Boolean) -> Unit,
    autoTarget: String,
    onAutoTargetChange: (String) -> Unit,
    autoRoundsCount: Int,
    onAutoRoundsChange: (Int) -> Unit,
    autoBetRunningHere: Boolean,
    autoBetRemaining: Int,
    onStartAutoBet: () -> Unit,
    onStopAutoBet: () -> Unit,
    onBet: () -> Unit,
    onCashout: () -> Unit,
    min: Double,
    max: Double,
    balance: Double,
    currency: String,
    payout: Double,
    signedIn: Boolean,
    loading: Boolean,
    ready: Boolean,
    locked: Boolean,
    busy: Boolean,
    flying: Boolean,
    ownsRound: Boolean,
    onLogin: () -> Unit,
    onWallet: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val amount = stake.toDoubleOrNull() ?: 0.0
    val cashout = flying && ownsRound
    val panelInputLocked = locked || autoBetRunningHere

    Surface(
        color = ext.aviatorPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (autoBetRunningHere || cashout) 1.5.dp else 1.dp,
            color = when {
                cashout -> ext.gold
                autoBetRunningHere -> ext.aviatorCyan
                else -> Color.White.copy(alpha = 0.08f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top bar: Bet | Auto Segmented Tabs + ½ & 2x
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ext.aviatorBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("bet" to "Bet", "auto" to "Auto").forEach { (tabId, label) ->
                            val selected = panelTab == tabId
                            Surface(
                                color = if (selected) ext.aviatorControl else Color.Transparent,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clickable { onPanelTabChange(tabId) }
                                    .testTag("aviator_panel_tab_${index}_$tabId")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else ext.aviatorMuted,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (tabId == "auto" && (autoBetRunningHere || autoCashoutEnabled)) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (autoBetRunningHere) ext.aviatorCyan else ext.aviatorGreen)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Dau ${index + 1}", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Surface(
                        color = ext.aviatorBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clickable(enabled = !panelInputLocked) {
                                val next = max(min, amount / 2.0).toInt()
                                onChange(next.toString())
                            }
                            .testTag("aviator_half_btn_$index")
                    ) {
                        Text("½", color = ext.aviatorCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                    Surface(
                        color = ext.aviatorBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clickable(enabled = !panelInputLocked) {
                                val next = min(max, max(min, amount) * 2.0).toInt()
                                onChange(next.toString())
                            }
                            .testTag("aviator_double_btn_$index")
                    ) {
                        Text("2x", color = ext.aviatorCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                }
            }

            // Stake Input + Action CTA Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ext.aviatorBg)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = !panelInputLocked,
                            onClick = { onChange(max(min, (if (amount > 0) amount else min) - min).toInt().toString()) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Punguza dau", tint = ext.aviatorMuted)
                        }
                        OutlinedTextField(
                            value = stake,
                            onValueChange = { s -> onChange(s.filter { it.isDigit() }.take(9)) },
                            enabled = !panelInputLocked,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                disabledTextColor = ext.aviatorMuted,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f).testTag("aviator_stake_input_$index")
                        )
                        IconButton(
                            enabled = !panelInputLocked,
                            onClick = { onChange(min(max, amount + min).toInt().toString()) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Ongeza dau", tint = ext.aviatorMuted)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(500, 1000, 5000, 20000).chunked(2).forEach { pair ->
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { preset ->
                                    val enabled = !panelInputLocked && preset >= min && preset <= max
                                    Surface(
                                        color = if (stake == preset.toString()) ext.aviatorControl else ext.aviatorBg,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = enabled) { onChange(preset.toString()) }
                                    ) {
                                        Text(
                                            text = MoneyFormatter.intComma(preset),
                                            color = if (enabled) Color.White else ext.aviatorControl,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Action Button
                if (!signedIn && !loading) {
                    Button(
                        onClick = onLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.aviatorGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.05f).height(112.dp)
                    ) {
                        Text("Ingia / Jisajili", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                } else if (autoBetRunningHere && !cashout) {
                    Button(
                        onClick = onStopAutoBet,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.aviatorRed, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(112.dp)
                            .testTag("aviator_stop_auto_btn_$index")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("Simamisha Auto", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center)
                            Text(
                                text = if (autoBetRemaining < 0) "∞ Rounds" else "$autoBetRemaining left",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                } else {
                    val isAutoStartMode = panelTab == "auto" && !flying && !autoBetRunningHere
                    val canAct = !busy && if (flying) ownsRound else (ready && AviatorLogic.validStake(amount, min, max, balance))
                    Button(
                        enabled = canAct,
                        onClick = {
                            when {
                                cashout -> onCashout()
                                isAutoStartMode -> onStartAutoBet()
                                else -> onBet()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                cashout -> ext.gold
                                isAutoStartMode -> ext.aviatorCyan
                                else -> ext.aviatorGreen
                            },
                            contentColor = when {
                                cashout -> ext.goldForeground
                                isAutoStartMode -> Color(0xFF06121E)
                                else -> Color.White
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(112.dp)
                            .testTag("aviator_action_button_$index")
                    ) {
                        if (busy || loading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (isAutoStartMode) {
                                    Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = when {
                                        cashout -> "Toa Pesa"
                                        flying -> "Subiri"
                                        isAutoStartMode -> "Auto Bet (${if (autoRoundsCount < 0) "∞" else autoRoundsCount})"
                                        else -> "Weka dau"
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = MoneyFormatter.money(if (cashout) payout else amount, currency),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // If flying & Auto Bet is running on this panel, show a sleek Stop Auto bar alongside Toa Pesa
            if (autoBetRunningHere && cashout) {
                Surface(
                    color = ext.aviatorCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.aviatorCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto Bet inaendelea (${if (autoBetRemaining < 0) "∞" else "$autoBetRemaining baada ya hii"})",
                            color = ext.aviatorCyan,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "STOP AUTO",
                            color = ext.aviatorRed,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clickable(onClick = onStopAutoBet)
                        )
                    }
                }
            }

            // Auto Settings Tray (Rounds selector in Auto tab + Auto Cashout controls)
            if (panelTab == "auto") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.aviatorBg)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mizunguko ya Auto Bet:", color = ext.aviatorMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5 to "5", 10 to "10", 25 to "25", -1 to "∞").forEach { (countVal, label) ->
                                val active = autoRoundsCount == countVal
                                Surface(
                                    color = if (active) ext.aviatorCyan else ext.aviatorPanel,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .clickable(enabled = !autoBetRunningHere) { onAutoRoundsChange(countVal) }
                                        .testTag("aviator_autorounds_${index}_$countVal")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) Color(0xFF06121E) else Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ext.aviatorControl.copy(alpha = 0.7f))

                    // Auto Cashout controls inside Auto tab
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Switch(
                                checked = autoCashoutEnabled,
                                onCheckedChange = onToggleAutoCashout,
                                enabled = !locked,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ext.aviatorCyan),
                                modifier = Modifier.testTag("aviator_auto_switch_$index")
                            )
                            Text("Auto Cashout", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf("1.50", "2.00", "5.00").forEach { preset ->
                                val active = autoTarget == preset
                                Surface(
                                    color = if (active) ext.aviatorCyan.copy(alpha = 0.25f) else ext.aviatorPanel,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.clickable(enabled = !locked) {
                                        onAutoTargetChange(preset)
                                        onToggleAutoCashout(true)
                                    }
                                ) {
                                    Text(
                                        text = "${preset}x",
                                        color = if (active) ext.aviatorCyan else ext.aviatorMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = autoTarget,
                                onValueChange = { s -> onAutoTargetChange(s.filter { it.isDigit() || it == '.' }.take(5)) },
                                enabled = !locked,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = ext.aviatorCyan,
                                    unfocusedTextColor = ext.aviatorCyan,
                                    disabledTextColor = ext.aviatorMuted,
                                    focusedBorderColor = ext.aviatorControl,
                                    unfocusedBorderColor = ext.aviatorControl,
                                    disabledBorderColor = Color.Transparent
                                ),
                                modifier = Modifier.width(68.dp).testTag("aviator_auto_target_$index")
                            )
                        }
                    }
                }
            } else {
                // Compact Auto Cashout quick row inside Bet tab too
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.aviatorBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Switch(
                            checked = autoCashoutEnabled,
                            onCheckedChange = onToggleAutoCashout,
                            enabled = !locked,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ext.aviatorCyan),
                            modifier = Modifier.testTag("aviator_auto_switch_$index")
                        )
                        Text("Auto Cashout", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("1.50", "2.00", "5.00").forEach { preset ->
                            val active = autoTarget == preset && autoCashoutEnabled
                            Surface(
                                color = if (active) ext.aviatorCyan.copy(alpha = 0.25f) else ext.aviatorPanel,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.clickable(enabled = !locked) {
                                    onAutoTargetChange(preset)
                                    onToggleAutoCashout(true)
                                }
                            ) {
                                Text(
                                    text = "${preset}x",
                                    color = if (active) ext.aviatorCyan else ext.aviatorMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = if (autoCashoutEnabled) "@${autoTarget}x" else "Off",
                            color = if (autoCashoutEnabled) ext.aviatorCyan else ext.aviatorMuted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            if (signedIn && ready && amount > balance && !flying) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Salio halitoshi.", color = ext.gold, style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "Weka pesa",
                        color = ext.gold,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.clickable(onClick = onWallet)
                    )
                }
            }
        }
    }
}
