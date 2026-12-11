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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.WinPariRepository
import com.example.domain.AdminKycRow
import com.example.domain.AdminOverview
import com.example.domain.AdminWithdrawalRow
import com.example.domain.AuthSession
import com.example.domain.League
import com.example.domain.MatchRow
import com.example.domain.MoneyFormatter
import com.example.domain.SiteSettings
import com.example.domain.TimeFormatter
import com.example.ui.LoadState
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AdminScreen(
    repo: WinPariRepository,
    session: AuthSession?,
    settings: SiteSettings,
    matchesState: LoadState<List<MatchRow>>,
    leaguesState: LoadState<List<League>>,
    moviOddsSyncing: Boolean = false,
    fanlineSyncing: Boolean = false,
    onSyncMoviOdds: () -> Unit = {},
    onSyncFanline: () -> Unit = {},
    onSyncSportScore: () -> Unit = {},
    onRefreshSettings: () -> Unit,
    onRefreshMatches: () -> Unit,
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()

    if (session == null || !session.isAdmin) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                Text("Ruhusa ya Admin inahitajika (0626615508)", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var overview by remember { mutableStateOf<AdminOverview?>(null) }
    var withdrawals by remember { mutableStateOf<List<AdminWithdrawalRow>>(emptyList()) }
    var kycQueue by remember { mutableStateOf<List<AdminKycRow>>(emptyList()) }

    // Site settings state
    var announcement by remember(settings.announcement) { mutableStateOf(settings.announcement ?: "") }
    var maintenance by remember(settings.maintenanceMode) { mutableStateOf(settings.maintenanceMode) }
    var minStakeStr by remember(settings.minStake) { mutableStateOf(settings.minStake.toLong().toString()) }
    var maxPayoutStr by remember(settings.maxPayout) { mutableStateOf(settings.maxPayout.toLong().toString()) }

    // Grant Free Bet form
    var grantPhone by remember { mutableStateOf("") }
    var grantTitle by remember { mutableStateOf("Bonus Free Bet") }
    var grantAmount by remember { mutableStateOf("2000") }

    // Add fixture form
    var homeTeam by remember { mutableStateOf("") }
    var awayTeam by remember { mutableStateOf("") }
    var odd1Str by remember { mutableStateOf("2.10") }
    var oddXStr by remember { mutableStateOf("3.20") }
    var odd2Str by remember { mutableStateOf("3.40") }

    // Force settle inputs
    var settleHomeScore by remember { mutableStateOf("2") }
    var settleAwayScore by remember { mutableStateOf("1") }
    var rejectReason by remember { mutableStateOf("Picha ya kitambulisho haionekani vizuri") }

    suspend fun reloadAdminData() {
        loading = true
        runCatching {
            overview = repo.adminOverview(session)
            withdrawals = repo.adminPendingWithdrawals(session)
            kycQueue = repo.adminKycQueue(session)
        }.onFailure {
            onShowToast(it.message ?: "Imeshindikana kupakia Admin data")
        }
        loading = false
    }

    LaunchedEffect(session.userId) {
        reloadAdminData()
    }

    val openMatches = remember(matchesState) {
        ((matchesState as? LoadState.Success)?.data ?: emptyList())
            .filter { it.status in listOf("live", "upcoming") }
    }
    val leaguesList = remember(leaguesState) {
        (leaguesState as? LoadState.Success)?.data ?: emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(color = ext.accountBg) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ext.gold)
                            Text("Admin Console", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        }
                        Text("Master Account · +${session.phone}", color = ext.accountMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { scope.launch { reloadAdminData() } }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Admin", tint = Color.White)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    0 to "Muhtasari",
                    1 to "Kutoa (${withdrawals.size})",
                    2 to "KYC (${kycQueue.size})",
                    3 to "Mechi"
                ).forEach { (idx, label) ->
                    val selected = tab == idx
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { tab = idx }
                            .testTag("admin_tab_$idx")
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (loading && overview == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            when (tab) {
                0 -> {
                    item {
                        overview?.let { ov ->
                            Column(modifier = Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminStatBox("Watumiaji", ov.totalUsers.toString(), Modifier.weight(1f))
                                    AdminStatBox("Open Bets", ov.openBetsCount.toString(), Modifier.weight(1f))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminStatBox("Kutoa Pending", ov.pendingWithdrawals.toString(), Modifier.weight(1f), highlight = ov.pendingWithdrawals > 0)
                                    AdminStatBox("KYC Pending", ov.pendingKycCount.toString(), Modifier.weight(1f), highlight = ov.pendingKycCount > 0)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AdminStatBox("Jumla Deposits", "TZS ${MoneyFormatter.intComma(ov.totalDeposits.toLong())}", Modifier.weight(1f))
                                    AdminStatBox("Bets Volume", "TZS ${MoneyFormatter.intComma(ov.totalBetsVolume.toLong())}", Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Tuma Free Bet Voucher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = grantPhone,
                                    onValueChange = { grantPhone = it },
                                    label = { Text("Namba ya Simu (mf. 0712345678)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_grant_phone")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = grantTitle,
                                        onValueChange = { grantTitle = it },
                                        label = { Text("Kichwa") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = grantAmount,
                                        onValueChange = { grantAmount = it.filter(Char::isDigit) },
                                        label = { Text("Kiasi TZS") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                repo.adminGrantFreeBet(
                                                    session = session,
                                                    targetPhoneInput = grantPhone,
                                                    title = grantTitle,
                                                    amount = grantAmount.toDoubleOrNull() ?: 2000.0
                                                )
                                            }.onSuccess {
                                                onShowToast("Free Bet voucher imetumwa!")
                                                grantPhone = ""
                                            }.onFailure {
                                                onShowToast(it.message ?: "Imeshindikana kutuma voucher")
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_grant_voucher_btn")
                                ) {
                                    Text("Tuma Free Bet Voucher", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Mipangilio ya Mfumo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = announcement,
                                    onValueChange = { announcement = it },
                                    label = { Text("Tangazo la Juu (Announcement)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = minStakeStr,
                                        onValueChange = { minStakeStr = it.filter(Char::isDigit) },
                                        label = { Text("Min Stake") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = maxPayoutStr,
                                        onValueChange = { maxPayoutStr = it.filter(Char::isDigit) },
                                        label = { Text("Max Payout") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Maintenance Mode (Funga App kwa Muda)", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                repo.adminUpdateSiteSettings(
                                                    session = session,
                                                    announcement = announcement.ifBlank { null },
                                                    maintenanceMode = maintenance,
                                                    minStake = minStakeStr.toDoubleOrNull() ?: settings.minStake,
                                                    maxPayout = maxPayoutStr.toDoubleOrNull() ?: settings.maxPayout
                                                )
                                            }.onSuccess {
                                                onRefreshSettings()
                                                onShowToast("Mipangilio imehifadhiwa")
                                            }.onFailure {
                                                onShowToast(it.message ?: "Imeshindikana")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("admin_save_settings_btn")
                                ) {
                                    Text("Hifadhi Mipangilio", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (withdrawals.isEmpty()) {
                        item {
                            Text(
                                text = "Hakuna maombi ya kutoa pesa yanayosubiri.",
                                color = ext.mutedText,
                                modifier = Modifier.fillMaxWidth().padding(28.dp)
                            )
                        }
                    } else {
                        items(withdrawals, key = { it.txId }) { wd ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("+${wd.userPhone}", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "TZS ${MoneyFormatter.tsh(wd.amount)}",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ext.gold
                                        )
                                    }
                                    Text("${wd.provider} · Ref: ${wd.reference}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                    Text(TimeFormatter.statementDate(wd.createdAt), style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repo.adminResolveWithdrawal(session, wd.txId, true)
                                                        reloadAdminData()
                                                        onRefreshWallet()
                                                    }.onSuccess { onShowToast("Ombi la kutoa pesa limeidhinishwa") }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                                            modifier = Modifier.weight(1f).testTag("admin_wd_approve_${wd.txId}")
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Idhinisha")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repo.adminResolveWithdrawal(session, wd.txId, false)
                                                        reloadAdminData()
                                                        onRefreshWallet()
                                                    }.onSuccess { onShowToast("Ombi limekataliwa & salio limerejeshwa") }
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("admin_wd_reject_${wd.txId}")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Kataa", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        OutlinedTextField(
                            value = rejectReason,
                            onValueChange = { rejectReason = it },
                            label = { Text("Sababu ya kukataa KYC (ikihitajika)") },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        )
                    }
                    if (kycQueue.isEmpty()) {
                        item {
                            Text(
                                text = "Hakuna maombi ya KYC yanayosubiri ukaguzi.",
                                color = ext.mutedText,
                                modifier = Modifier.fillMaxWidth().padding(28.dp)
                            )
                        }
                    } else {
                        items(kycQueue, key = { it.userId }) { row ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("+${row.phone}", fontWeight = FontWeight.Bold)
                                        Text(row.kycStatus.uppercase(Locale.ROOT), color = ext.gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("${row.docType} · No: ${row.docNumber}", style = MaterialTheme.typography.bodySmall)
                                    if (!row.frontUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = row.frontUri,
                                            contentDescription = "KYC Front",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(120.dp)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repo.adminReviewKyc(session, row.userId, true, null)
                                                        reloadAdminData()
                                                    }.onSuccess { onShowToast("KYC imeidhinishwa!") }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                                            modifier = Modifier.weight(1f).testTag("admin_kyc_approve_${row.userId}")
                                        ) {
                                            Text("Kubali KYC")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        repo.adminReviewKyc(session, row.userId, false, rejectReason)
                                                        reloadAdminData()
                                                    }.onSuccess { onShowToast("KYC imekataliwa") }
                                                }
                                            },
                                            modifier = Modifier.weight(1f).testTag("admin_kyc_reject_${row.userId}")
                                        ) {
                                            Text("Kataa", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("MoviOdds Live Feed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Vuta mechi za soka na odds halisi (Pre-match & In-Play)", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onSyncMoviOdds,
                                    enabled = !moviOddsSyncing,
                                    modifier = Modifier.testTag("admin_sync_moviodds_btn")
                                ) {
                                    if (moviOddsSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text("Sync Odds", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("FanLine Wire Feed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Vuta masoko ya NFL, NBA, NHL, MLB, Tennis & Soccer (FanDuel odds)", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onSyncFanline,
                                    enabled = !fanlineSyncing,
                                    modifier = Modifier.testTag("admin_sync_fanline_btn")
                                ) {
                                    if (fanlineSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text("Sync FanLine", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("SportScore Live Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Sasisha matokeo halisi & saa ya mechi (SportScore)", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onSyncSportScore,
                                    modifier = Modifier.testTag("admin_sync_sportscore_btn")
                                ) {
                                    Text("Sync Scores", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ongeza Mechi Mpya", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = homeTeam,
                                        onValueChange = { homeTeam = it },
                                        label = { Text("Home") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = awayTeam,
                                        onValueChange = { awayTeam = it },
                                        label = { Text("Away") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = odd1Str, onValueChange = { odd1Str = it }, label = { Text("1") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = oddXStr, onValueChange = { oddXStr = it }, label = { Text("X") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = odd2Str, onValueChange = { odd2Str = it }, label = { Text("2") }, modifier = Modifier.weight(1f))
                                }
                                Button(
                                    onClick = {
                                        val leagueId = leaguesList.firstOrNull()?.id ?: "lg-nbc"
                                        scope.launch {
                                            runCatching {
                                                repo.adminAddFixture(
                                                    session = session,
                                                    homeName = homeTeam,
                                                    awayName = awayTeam,
                                                    leagueId = leagueId,
                                                    odd1 = odd1Str.toDoubleOrNull() ?: 2.0,
                                                    oddX = oddXStr.toDoubleOrNull() ?: 3.2,
                                                    odd2 = odd2Str.toDoubleOrNull() ?: 3.5
                                                )
                                            }.onSuccess {
                                                homeTeam = ""
                                                awayTeam = ""
                                                onRefreshMatches()
                                                onShowToast("Mechi mpya imeongezwa!")
                                            }.onFailure {
                                                onShowToast(it.message ?: "Imeshindikana kuongeza mechi")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("admin_add_fixture_btn")
                                ) {
                                    Text("Ongeza Mechi", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Matokeo ya Kufunga:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = settleHomeScore,
                                    onValueChange = { settleHomeScore = it.filter(Char::isDigit).take(2) },
                                    label = { Text("H") },
                                    singleLine = true,
                                    modifier = Modifier.width(64.dp)
                                )
                                OutlinedTextField(
                                    value = settleAwayScore,
                                    onValueChange = { settleAwayScore = it.filter(Char::isDigit).take(2) },
                                    label = { Text("A") },
                                    singleLine = true,
                                    modifier = Modifier.width(64.dp)
                                )
                            }
                        }
                    }

                    items(openMatches, key = { it.id }) { m ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${m.home.name} vs ${m.away.name}", fontWeight = FontWeight.Bold)
                                    Text("${m.status.uppercase(Locale.ROOT)} · ${m.league.name}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                Button(
                                    onClick = {
                                        val hs = settleHomeScore.toIntOrNull() ?: 1
                                        val ascr = settleAwayScore.toIntOrNull() ?: 0
                                        scope.launch {
                                            runCatching {
                                                repo.adminForceSettleMatch(session, m.id, hs, ascr)
                                                reloadAdminData()
                                                onRefreshMatches()
                                                onRefreshWallet()
                                            }.onSuccess {
                                                onShowToast("Mechi imefungwa ($hs-$ascr) na tiketi zimelipwa!")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("admin_settle_${m.id}")
                                ) {
                                    Text("Settle FT")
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
private fun AdminStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val ext = LocalWinPariColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (highlight) ext.gold else ext.border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) ext.gold else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
