package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.domain.AuthSession
import com.example.domain.BetBuilderHelper
import com.example.domain.BetMode
import com.example.domain.FreeBetVoucher
import com.example.domain.MoneyFormatter
import com.example.domain.Payout
import com.example.domain.PayoutCalculator
import com.example.domain.SavedSlip
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.domain.SystemBetCalculator
import com.example.domain.WalletInfo
import com.example.ui.components.Routes
import com.example.ui.qr.QrCodeHelper
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun BetSlipScreen(
    selections: List<Selection>,
    stakeInput: String,
    acceptOdds: Boolean,
    session: AuthSession?,
    wallet: WalletInfo?,
    settings: SiteSettings,
    savedSlips: List<SavedSlip>,
    freeBetVouchers: List<FreeBetVoucher> = emptyList(),
    quickStakes: List<Int> = listOf(500, 1000, 5000, 10000),
    onSaveQuickStakes: (List<Int>) -> Unit = {},
    onStakeChange: (String) -> Unit,
    onAcceptOddsChange: (Boolean) -> Unit,
    onRemoveSelection: (String) -> Unit,
    onClearSelections: () -> Unit,
    onLoadCode: suspend (String) -> Boolean,
    onCreateCode: suspend (Boolean) -> String?,
    onPlaceBet: suspend (Double?, Int?, String?) -> Boolean,
    onOpenVerifyBet: () -> Unit = {},
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var taxExpanded by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var busyPlace by remember { mutableStateOf(false) }
    var busyCode by remember { mutableStateOf(false) }
    var shareCode by remember { mutableStateOf<String?>(null) }
    var showEditPresets by remember { mutableStateOf(false) }
    var betMode by remember { mutableStateOf(BetMode.ACCUMULATOR) }
    var selectedSystemK by remember { mutableIntStateOf(2) }
    var selectedVoucherId by remember { mutableStateOf<String?>(null) }

    val availableVouchers = remember(freeBetVouchers) {
        freeBetVouchers.filter { it.status == "available" }
    }
    val selectedVoucher = remember(availableVouchers, selectedVoucherId) {
        availableVouchers.firstOrNull { it.id == selectedVoucherId }
    }

    LaunchedEffect(selections.size, selectedVoucher) {
        if (selectedVoucher != null && betMode == BetMode.SYSTEM) {
            betMode = if (selections.size <= 1) BetMode.SINGLE else BetMode.ACCUMULATOR
        } else if (selections.size <= 1) {
            betMode = BetMode.SINGLE
        } else if (selections.size < 3 && betMode == BetMode.SYSTEM) {
            betMode = BetMode.ACCUMULATOR
        } else if (selections.size >= 2 && betMode == BetMode.SINGLE) {
            betMode = BetMode.ACCUMULATOR
        }
        if (selections.size >= 3 && selectedSystemK !in 2 until selections.size) {
            selectedSystemK = 2
        }
    }

    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val decoded = QrCodeHelper.decodeQrFromUri(context, uri)
            val parsedCode = decoded?.trim()?.let { raw ->
                if (raw.startsWith("WINPARI:BOOK:", ignoreCase = true)) {
                    raw.substringAfter("WINPARI:BOOK:").trim()
                } else raw
            }
            if (parsedCode.isNullOrBlank()) {
                onShowToast("QR Code haikusomeka kutoka kwenye picha")
            } else {
                scope.launch {
                    busyCode = true
                    onLoadCode(parsedCode)
                    busyCode = false
                }
            }
        }
    }

    val stakeN = selectedVoucher?.amount ?: (stakeInput.toDoubleOrNull() ?: 0.0)
    val cfg = settings.payoutConfig
    val distinctMatchCount = remember(selections) { selections.map { it.matchId }.distinct().size }
    val qualifyingLegs = remember(selections, cfg) {
        PayoutCalculator.qualifyingMatchLegs(selections, cfg.bonusMinOdds)
    }
    val builderGroups = remember(selections) { BetBuilderHelper.sameMatchGroups(selections) }
    val systemOptions = remember(selections, stakeN, cfg) {
        SystemBetCalculator.optionsFor(selections.map { it.price }, stakeN, cfg)
    }
    val activeSystemOption = systemOptions.firstOrNull { it.k == selectedSystemK } ?: systemOptions.firstOrNull()
    val effectiveStake = if (betMode == BetMode.SYSTEM && activeSystemOption != null) activeSystemOption.totalStake else stakeN

    val payout = remember(stakeN, selections, cfg, qualifyingLegs, selectedVoucher) {
        PayoutCalculator.calcPayout(
            stake = stakeN,
            prices = selections.map { it.price },
            cfg = cfg,
            qualifyingLegsOverride = qualifyingLegs,
            isFreeBet = selectedVoucher != null
        )
    }
    val voucherInvalidReason = remember(selectedVoucher, distinctMatchCount, payout.totalOdds) {
        val v = selectedVoucher ?: return@remember null
        when {
            distinctMatchCount < v.minLegs -> "Free Bet hii inahitaji angalau mechi ${v.minLegs}"
            payout.totalOdds < v.minOdds -> "Free Bet hii inahitaji odds >= ${String.format(Locale.US, "%.2f", v.minOdds)}"
            else -> null
        }
    }
    val minStake = settings.minStake
    val maxStake = settings.maxStake
    val stakeError = if (selectedVoucher != null) {
        voucherInvalidReason
    } else when {
        effectiveStake <= 0.0 -> "Weka kiasi cha dau"
        effectiveStake < minStake -> "Min stake is TSH ${MoneyFormatter.tsh(minStake)}"
        effectiveStake > maxStake -> "Max stake is TSH ${MoneyFormatter.tsh(maxStake)}"
        else -> null
    }
    val balance = wallet?.balance ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        item {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Mkeka",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selections.size.toString(),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = onOpenVerifyBet,
                                modifier = Modifier.testTag("betslip_verify_bet_button")
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.gold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Verify Bet", color = ext.gold, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onBack, modifier = Modifier.testTag("betslip_close_button")) {
                                Icon(Icons.Filled.Close, contentDescription = "Close betslip")
                            }
                        }
                    }
                    HorizontalDivider(color = ext.border)

                    // Bet Mode Tabs (Single / Accumulator / System) + Open Bets
                    Row(modifier = Modifier.fillMaxWidth()) {
                        val modeLabel = when {
                            selections.size <= 1 -> "Single"
                            betMode == BetMode.SYSTEM -> "System"
                            else -> "Accumulator"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(Routes.MY_BETS) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Open Bets",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ext.mutedText
                            )
                        }
                    }
                    HorizontalDivider(color = ext.border)
                }
            }
        }

        if (selections.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = ext.mutedText,
                        modifier = Modifier.size(42.dp)
                    )
                    Text("Mkeka hauna machaguo", color = ext.mutedText)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase(Locale.ROOT).take(12) },
                            placeholder = { Text("Weka booking code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("booking_code_input")
                        )
                        OutlinedButton(
                            enabled = codeInput.trim().length >= 4 && !busyCode,
                            onClick = {
                                scope.launch {
                                    busyCode = true
                                    if (onLoadCode(codeInput.trim())) codeInput = ""
                                    busyCode = false
                                }
                            },
                            modifier = Modifier.height(54.dp).testTag("load_booking_code_button")
                        ) {
                            Text("Load")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scan_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan QR Code", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pakia Picha ya QR Code")
                    }

                    OutlinedButton(
                        onClick = onOpenVerifyBet,
                        border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("betslip_empty_verify_btn")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify Bet", tint = ext.gold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verify Bet (Kagua Tiketi)", color = ext.gold, fontWeight = FontWeight.Bold)
                    }

                    if (session != null && savedSlips.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Betslip zilizohifadhiwa",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                savedSlips.forEachIndexed { i, slip ->
                                    if (i > 0) HorizontalDivider(color = ext.border)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${slip.code} · ${slip.oddIds.size} mechi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        OutlinedButton(onClick = { scope.launch { onLoadCode(slip.code) } }) {
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Selections + Mode Switcher + Share/Clear
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selections.size >= 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                BetMode.ACCUMULATOR to "Accumulator",
                                BetMode.SYSTEM to "System Bet"
                            ).forEach { (m, label) ->
                                val selected = betMode == m
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { betMode = m }
                                        .testTag("bet_mode_${m.name.lowercase()}")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        if (betMode == BetMode.SYSTEM && systemOptions.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                systemOptions.forEach { opt ->
                                    val selected = opt.k == (activeSystemOption?.k ?: 2)
                                    Surface(
                                        color = if (selected) ext.gold else MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .clickable { selectedSystemK = opt.k }
                                            .testTag("system_option_${opt.k}_${opt.n}")
                                    ) {
                                        Text(
                                            text = "${opt.label} (${opt.combinations}x)",
                                            color = if (selected) ext.goldForeground else MaterialTheme.colorScheme.onSecondary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (betMode != BetMode.SYSTEM && selectedVoucher == null) {
                        val maxTierLegs = cfg.bonusRules.maxOfOrNull { it.legs } ?: 10
                        val progress = (payout.qualifyingLegs.toFloat() / maxTierLegs.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            color = if (payout.bonusPct > 0) ext.gold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (payout.bonusPct > 0) ext.gold.copy(alpha = 0.5f) else ext.border
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = if (payout.bonusPct > 0) ext.gold else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (payout.bonusPct > 0) "Acca Odds Boost +${payout.bonusPct.toInt()}% Active!" else "Accumulator Odds Boost",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (payout.bonusPct > 0) ext.gold else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "${payout.qualifyingLegs}/$maxTierLegs mechi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = if (payout.bonusPct > 0) ext.gold else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = payout.nextRule?.let { nr ->
                                        "Ongeza mechi ${nr.legs - payout.qualifyingLegs} (>= ${String.format(Locale.US, "%.2f", cfg.bonusMinOdds)}) upate +${nr.pct.toInt()}% Win Boost!"
                                    } ?: "Hongera! Umefikia kiwango cha juu cha Acca Boost (+${payout.bonusPct.toInt()}%)!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            enabled = !busyCode,
                            onClick = {
                                scope.launch {
                                    busyCode = true
                                    val c = onCreateCode(false)
                                    if (c != null) shareCode = c
                                    busyCode = false
                                }
                            },
                            modifier = Modifier.testTag("share_betslip_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (busyCode) "Inaandaa…" else "Share mkeka & QR")
                        }
                        IconButton(onClick = onClearSelections, modifier = Modifier.testTag("clear_betslip_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear Betslip")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Column {
                            selections.forEachIndexed { idx, sel ->
                                if (idx > 0) HorizontalDivider(color = ext.border)
                                val isBuilderLeg = builderGroups.containsKey(sel.matchId)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onRemoveSelection(sel.oddId) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove selection", tint = ext.mutedText)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "⚽ ${sel.matchLabel.replace(" vs ", " - ")}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isBuilderLeg) {
                                                Surface(
                                                    color = ext.gold.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "BET BUILDER",
                                                        color = ext.gold,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${sel.marketName} | Full Time - ${sel.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.2f", sel.price),
                                                style = MaterialTheme.typography.bodyMedium,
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

            // Stake & Payout summary
            item {
                HorizontalDivider(color = ext.border)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Switch(checked = acceptOdds, onCheckedChange = onAcceptOddsChange)
                        Text("Accept odds change", style = MaterialTheme.typography.bodyMedium)
                    }

                    if (availableVouchers.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = ext.gold, modifier = Modifier.size(16.dp))
                                Text("Free Bet Vouchers (${availableVouchers.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableVouchers.forEach { voucher ->
                                    val isChosen = selectedVoucherId == voucher.id
                                    Surface(
                                        color = if (isChosen) ext.gold else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (isChosen) ext.gold else ext.border),
                                        modifier = Modifier
                                            .clickable {
                                                selectedVoucherId = if (isChosen) null else voucher.id
                                            }
                                            .testTag("free_bet_voucher_${voucher.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "${voucher.title} · TZS ${MoneyFormatter.intComma(voucher.amount.toLong())}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isChosen) ext.goldForeground else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Min ${voucher.minLegs} mechi · Odds >= ${voucher.minOdds}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isChosen) ext.goldForeground.copy(alpha = 0.85f) else ext.mutedText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedVoucher == null) {
                        OutlinedTextField(
                            value = stakeInput,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() || it == '.' }.take(12)
                                onStakeChange(clean)
                            },
                            label = {
                                Text(if (betMode == BetMode.SYSTEM) "Dau kwa kila mseto (Unit Stake)" else "Kiasi cha Dau")
                            },
                            prefix = { Text("TSH ", fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("betslip_stake_input")
                        )
                    } else {
                        Surface(
                            color = ext.gold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Unatumia Free Bet: ${selectedVoucher.title}", fontWeight = FontWeight.Bold, color = ext.gold)
                                    Text("Dau: TSH ${MoneyFormatter.tsh(selectedVoucher.amount)} (Faida tu inalipwa)", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                TextButton(onClick = { selectedVoucherId = null }) { Text("Ondoa") }
                            }
                        }
                    }
                    Text(
                        text = stakeError ?: "Min Stake is TSH ${MoneyFormatter.tsh(minStake)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (stakeError != null && effectiveStake > 0) MaterialTheme.colorScheme.error else ext.mutedText
                    )

                    if (selectedVoucher == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quick Stakes", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                            TextButton(
                                onClick = { showEditPresets = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("edit_quick_stakes_btn")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Quick Stakes", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Hariri", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickStakes.forEach { preset ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .clickable { onStakeChange(preset.toString()) }
                                        .testTag("quick_stake_chip_$preset")
                                ) {
                                    Text(
                                        text = MoneyFormatter.intComma(preset),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (betMode == BetMode.SYSTEM && activeSystemOption != null) {
                        PayoutRow("System Mode:", "${activeSystemOption.label} (${activeSystemOption.combinations} combos)", bold = true)
                        PayoutRow("Unit Stake:", "TSH ${MoneyFormatter.tsh(activeSystemOption.unitStake)}")
                        PayoutRow("Total Stake:", "TSH ${MoneyFormatter.tsh(activeSystemOption.totalStake)}", bold = true)
                        PayoutRow("Min Win:", "TSH ${MoneyFormatter.tsh(activeSystemOption.minWin)}")
                        PayoutRow(
                            label = "Max Potential Payout:",
                            value = "TSH ${MoneyFormatter.tsh(activeSystemOption.maxWin)}",
                            bold = true,
                            highlight = true
                        )
                    } else {
                        PayoutRow("Odds:", String.format(Locale.US, "%.2f", payout.totalOdds), bold = true)
                        PayoutRow(if (selectedVoucher != null) "Free Bet Stake:" else "Stake:", "TSH ${MoneyFormatter.tsh(stakeN)}")
                        PayoutRow("Potential Winnings:", "TSH ${MoneyFormatter.tsh(payout.net)}")
                        if (selectedVoucher == null) {
                            PayoutRow("Win Bonus (${payout.bonusPct}%):", "TSH ${MoneyFormatter.tsh(payout.bonus)}")
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().clickable { taxExpanded = !taxExpanded }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp).rotate(if (taxExpanded) 180f else 0f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Withholding Tax ${payout.taxRate}%:", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("TSH ${MoneyFormatter.tsh(payout.tax)}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (taxExpanded) {
                                    Text(
                                        text = "Kodi ni ${payout.taxRate}% ya TSH ${MoneyFormatter.tsh(payout.taxable)} (faida${if (cfg.taxIncludeBonus) " + bonus" else ""}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText,
                                        modifier = Modifier.padding(top = 6.dp, start = 22.dp)
                                    )
                                }
                            }
                        }

                        PayoutRow(
                            label = "Payout:",
                            value = "TSH ${MoneyFormatter.tsh(payout.payout)}",
                            bold = true,
                            highlight = true
                        )
                    }

                    if (session != null) {
                        val submitStake = effectiveStake
                        val systemKArg = if (betMode == BetMode.SYSTEM) activeSystemOption?.k else null
                        val hasBalanceForBet = selectedVoucher != null || submitStake <= balance
                        Button(
                            enabled = !busyPlace && stakeError == null && hasBalanceForBet,
                            onClick = {
                                scope.launch {
                                    busyPlace = true
                                    val ok = onPlaceBet(submitStake, systemKArg, selectedVoucher?.id)
                                    busyPlace = false
                                    if (ok) {
                                        selectedVoucherId = null
                                        onNavigate(Routes.MY_BETS)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("place_bet_button")
                        ) {
                            Text(
                                text = when {
                                    busyPlace -> "INAWEEKWA…"
                                    !hasBalanceForBet -> "SALIO HALITOSHI"
                                    selectedVoucher != null -> "TUMIA FREE BET TSH ${MoneyFormatter.tsh(submitStake)}"
                                    else -> "PLACE BET TSH ${MoneyFormatter.tsh(submitStake)}"
                                },
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Salio: TSH ${MoneyFormatter.tsh(balance)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                            TextButton(
                                enabled = !busyCode,
                                onClick = {
                                    scope.launch {
                                        busyCode = true
                                        onCreateCode(true)
                                        busyCode = false
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save betslip")
                            }
                        }
                    } else {
                        Button(
                            onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("betslip_login_button")
                        ) {
                            Text("LOG IN TO PLACE BET", fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Huna akaunti? ", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Join Now",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onNavigate("${Routes.AUTH}?mode=register") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditPresets) {
        EditQuickStakesDialog(
            current = quickStakes,
            onSave = {
                onSaveQuickStakes(it)
                showEditPresets = false
            },
            onDismiss = { showEditPresets = false }
        )
    }

    shareCode?.let { code ->
        BookingShareDialog(
            code = code,
            selections = selections,
            stake = effectiveStake,
            payout = payout,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Booking Code", code))
                onShowToast("Code imenakiliwa: $code")
            },
            onShare = {
                val msg = buildString {
                    appendLine("WinPari Mkeka · Booking Code: $code")
                    selections.forEach { appendLine("• ${it.matchLabel}: ${it.marketName} - ${it.label} @${String.format(Locale.US, "%.2f", it.price)}") }
                    appendLine("Total Odds: ${String.format(Locale.US, "%.2f", payout.totalOdds)}")
                    appendLine("Payout: TSH ${MoneyFormatter.tsh(payout.payout)}")
                }
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg)
                        },
                        "Share mkeka"
                    )
                )
            },
            onDismiss = { shareCode = null }
        )
    }
}

@Composable
private fun EditQuickStakesDialog(
    current: List<Int>,
    onSave: (List<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(current.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Badili Quick Stakes (TZS)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Weka viasi vya haraka vikitenganishwa kwa koma (mf. 500, 1000, 5000, 10000).", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_quick_stakes_input")
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = text.split(",")
                    .mapNotNull { it.trim().filter(Char::isDigit).toIntOrNull() }
                onSave(parsed)
            }) {
                Text("Hifadhi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Ghairi") }
        }
    )
}

@Composable
private fun PayoutRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun BookingShareDialog(
    code: String,
    selections: List<Selection>,
    stake: Double,
    payout: Payout,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val qrBitmap = remember(code) { QrCodeHelper.generateQrBitmap("WINPARI:BOOK:$code", 480) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Share mkeka", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                if (qrBitmap != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Booking QR Code for $code",
                            modifier = Modifier.size(164.dp).padding(10.dp)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("BOOKING CODE", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            Text(
                                text = code,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy booking code")
                        }
                    }
                }
                Text(
                    text = "${selections.size} mechi · Odds ${String.format(Locale.US, "%.2f", payout.totalOdds)} · Stake TSH ${MoneyFormatter.tsh(stake)} · Payout TSH ${MoneyFormatter.tsh(payout.payout)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
                Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tuma kwenye WhatsApp / Apps")
                }
            }
        }
    }
}
