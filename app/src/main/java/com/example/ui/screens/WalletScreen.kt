package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.WinPariRepository
import com.example.domain.AuthSession
import com.example.domain.CountryCode
import com.example.domain.CountryHelper
import com.example.domain.CountryLimits
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.NetworkHelper
import com.example.domain.PaymentRouting
import com.example.domain.ResponsibleLimits
import com.example.domain.SiteSettings
import com.example.domain.StatementHelper
import com.example.domain.StatementRow
import com.example.domain.StringsDict
import com.example.domain.TimeFormatter
import com.example.domain.WalletInfo
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

@Composable
fun WalletScreen(
    initialTab: String = "deposit",
    repo: WinPariRepository,
    session: AuthSession?,
    wallet: WalletInfo?,
    limits: CountryLimits?,
    settings: SiteSettings,
    lang: Lang,
    responsibleLimits: ResponsibleLimits = ResponsibleLimits(),
    onRequireSecurityUnlock: (String, () -> Unit) -> Unit = { _, action -> action() },
    onRefreshWallet: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    if (session == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Ingia kufikia Pochi yako", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = { onNavigate("${Routes.AUTH}?mode=login") }) {
                Text(StringsDict.t("login", lang))
            }
        }
        return
    }

    val country = limits?.country ?: CountryHelper.countryFromPhone(session.phone)
    if (country != CountryCode.TZ && country != CountryCode.UG) {
        Surface(
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Malipo yanapatikana kwa akaunti za Tanzania na Uganda tu. Historia yako ya zamani imehifadhiwa.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val scope = rememberCoroutineScope()
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var txs by remember { mutableStateOf<List<StatementRow>>(emptyList()) }
    var txLoading by remember { mutableStateOf(true) }
    var txError by remember { mutableStateOf<String?>(null) }

    fun reloadTx() {
        scope.launch {
            txLoading = true
            runCatching { repo.fetchTransactions(session) }
                .onSuccess { list ->
                    txs = list
                    txError = null
                }
                .onFailure { txError = it.message ?: "Imeshindikana kupakia miamala" }
            txLoading = false
        }
    }

    LaunchedEffect(session.userId) { reloadTx() }

    if (country == CountryCode.UG && limits != null) {
        UgWalletView(
            session = session,
            wallet = wallet,
            limits = limits,
            txs = txs,
            txLoading = txLoading,
            txError = txError,
            repo = repo,
            onRequireSecurityUnlock = onRequireSecurityUnlock,
            onRefresh = { onRefreshWallet(); reloadTx() },
            onShowToast = onShowToast
        )
        return
    }

    // Tanzania Wallet View
    val cur = wallet?.currency ?: settings.currency
    val minD = settings.minDeposit
    val maxD = settings.maxDeposit
    val minW = settings.minWithdrawal
    val balance = wallet?.balance ?: 0.0
    val bonusBalance = wallet?.bonusBalance ?: 0.0
    val defaultLocal = remember(session.phone) { NetworkHelper.formatLocalPhone(session.phone) }

    var depPhone by remember(defaultLocal) { mutableStateOf(defaultLocal) }
    var depAmount by remember(minD) { mutableStateOf(minD.toInt().toString()) }
    var wdPhone by remember(defaultLocal) { mutableStateOf(defaultLocal) }
    var wdAmount by remember { mutableStateOf("") }
    var busyDep by remember { mutableStateOf(false) }
    var busyWd by remember { mutableStateOf(false) }

    val depNet = remember(depPhone) { NetworkHelper.detectNetwork(depPhone) }
    val depGateway = depNet?.let { if (it.id == "voda") "SONICPESA" else "ABLINER" }
    val depAvailable = depGateway != null && PaymentRouting.gatewayEnabled(settings, depGateway)

    val wdNet = remember(wdPhone) { NetworkHelper.detectNetwork(wdPhone) }
    val wdGateway = wdNet?.let { if (it.id == "voda") "SONICPESA" else "ABLINER" }
    val wdAvailable = wdGateway != null && PaymentRouting.gatewayEnabled(settings, wdGateway)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    "deposit" to StringsDict.t("deposit", lang),
                    "withdraw" to StringsDict.t("withdraw", lang),
                    "history" to StringsDict.t("transactions", lang)
                ).forEach { (key, label) ->
                    val selected = tab == key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { tab = key }
                            .testTag("wallet_tab_$key"),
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

        item {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                Text(
                    text = "SALIO LINALOWEZA KUTOLEWA",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
                Text(
                    text = MoneyFormatter.money(min(balance, 15_000_000.0), cur),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Salio lote ${MoneyFormatter.money(balance, cur)} · Bonasi ${MoneyFormatter.money(bonusBalance, cur)} (haitolewi) · Kikomo TZS 15,000,000/siku",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    textAlign = TextAlign.End
                )
                if (responsibleLimits.dailyDepositCap != null || responsibleLimits.weeklyDepositCap != null) {
                    Text(
                        text = buildString {
                            append("Vikomo vyako: ")
                            responsibleLimits.dailyDepositCap?.let { append("Siku ${MoneyFormatter.money(it, cur)} ") }
                            responsibleLimits.weeklyDepositCap?.let { append("· Wiki ${MoneyFormatter.money(it, cur)}") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.gold,
                        textAlign = TextAlign.End
                    )
                }
            }
        }

        when (tab) {
            "deposit" -> item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = depPhone,
                        onValueChange = { depPhone = NetworkHelper.formatLocalPhone(it) },
                        label = { Text(StringsDict.t("phone", lang)) },
                        placeholder = { Text("0712 345 678") },
                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wallet_deposit_phone")
                    )
                    if (depNet != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${depNet.name} · ${depNet.wallet}", fontWeight = FontWeight.SemiBold)
                                Text(depGateway ?: "", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                        }
                    }
                    if (depNet != null && !depAvailable) {
                        Text(
                            text = "Malipo ya ${depNet.name} yamesitishwa kwa sasa.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    OutlinedTextField(
                        value = depAmount,
                        onValueChange = { depAmount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("${StringsDict.t("amount", lang)} ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wallet_deposit_amount")
                    )

                    val depPresets = remember(minD, maxD) {
                        listOf(minD, minD * 2, minD * 5, minD * 10).map { it.toLong() }.filter { it <= maxD }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        depPresets.forEach { preset ->
                            OutlinedButton(onClick = { depAmount = preset.toString() }) {
                                Text(MoneyFormatter.intComma(preset))
                            }
                        }
                    }

                    val amt = depAmount.toDoubleOrNull() ?: 0.0
                    Button(
                        enabled = !busyDep && amt >= minD && amt <= maxD && depAvailable,
                        onClick = {
                            val provider = depNet?.provider ?: depGateway ?: "Local Ledger"
                            onRequireSecurityUnlock(
                                if (lang == Lang.SW) "Thibitisha Weka Pesa" else "Authorize Deposit"
                            ) {
                                scope.launch {
                                    busyDep = true
                                    runCatching {
                                        repo.depositLocalFunds(session, amt, depPhone.filter { !it.isWhitespace() }, provider)
                                    }.onSuccess {
                                        onShowToast("Amana ya ${MoneyFormatter.money(amt, cur)} imeongezwa kwenye pochi ya ndani.")
                                        onRefreshWallet()
                                        reloadTx()
                                    }.onFailure {
                                        onShowToast(it.message ?: "Imeshindikana kuongeza salio")
                                    }
                                    busyDep = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wallet_deposit_submit")
                    ) {
                        Text(if (busyDep) StringsDict.t("processing", lang) else StringsDict.t("payNow", lang), fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = "${StringsDict.t("depositNote", lang)}\nMin ${MoneyFormatter.money(minD, cur)} · Max ${MoneyFormatter.money(maxD, cur)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
            }

            "withdraw" -> item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = wdPhone,
                        onValueChange = { wdPhone = NetworkHelper.formatLocalPhone(it) },
                        label = { Text(StringsDict.t("phone", lang)) },
                        placeholder = { Text("0712 345 678") },
                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wallet_withdraw_phone")
                    )
                    if (wdNet != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${wdNet.name} · ${wdNet.provider}", fontWeight = FontWeight.SemiBold)
                                Text(wdGateway ?: "", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                        }
                    }
                    if (wdNet != null && !wdAvailable) {
                        Text(
                            text = "Kutoa pesa kupitia ${wdNet.name} kumesitishwa kwa sasa.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    OutlinedTextField(
                        value = wdAmount,
                        onValueChange = { wdAmount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("${StringsDict.t("amount", lang)} ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wallet_withdraw_amount")
                    )

                    val wAmt = wdAmount.toDoubleOrNull() ?: 0.0
                    OutlinedButton(
                        enabled = !busyWd && wdAvailable && wdNet != null && wAmt >= minW && wAmt <= balance && wAmt <= 15_000_000.0,
                        onClick = {
                            val net = wdNet ?: return@OutlinedButton
                            onRequireSecurityUnlock(
                                if (lang == Lang.SW) "Thibitisha Kutoa Pesa" else "Authorize Withdrawal"
                            ) {
                                scope.launch {
                                    busyWd = true
                                    val provider = if (net.id == "voda") "M-Pesa" else "ABLINER"
                                    runCatching {
                                        repo.requestWithdrawal(session, wAmt, wdPhone.filter { !it.isWhitespace() }, provider)
                                    }.onSuccess {
                                        onShowToast(StringsDict.t("withdrawSent", lang))
                                        wdAmount = ""
                                        onRefreshWallet()
                                        reloadTx()
                                    }.onFailure {
                                        onShowToast(it.message ?: "Imeshindikana kuomba kutoa")
                                    }
                                    busyWd = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wallet_withdraw_submit")
                    ) {
                        Text(if (busyWd) StringsDict.t("processing", lang) else StringsDict.t("requestWithdraw", lang), fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = "${StringsDict.t("withdrawNote", lang)}\nMin ${MoneyFormatter.money(minW, cur)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
            }

            "history" -> {
                item {
                    val lastDep = txs.firstOrNull { it.type == "deposit" }
                    val lastWd = txs.firstOrNull { it.type == "withdrawal" }
                    val pendingDep = txs.filter { it.type == "deposit" && it.status == "pending" }.sumOf { abs(it.amount) }
                    val pendingWd = txs.filter { it.type == "withdrawal" && it.status == "pending" }.sumOf { abs(it.amount) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryTxCard("Deposit ya mwisho", lastDep, pendingDep, cur, modifier = Modifier.weight(1f))
                        SummaryTxCard("Withdraw ya mwisho", lastWd, pendingWd, cur, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    TransactionStatementSection(
                        rows = txs,
                        currency = cur,
                        loading = txLoading,
                        error = txError
                    )
                }
            }
        }
    }
}

@Composable
private fun UgWalletView(
    session: AuthSession,
    wallet: WalletInfo?,
    limits: CountryLimits,
    txs: List<StatementRow>,
    txLoading: Boolean,
    txError: String?,
    repo: WinPariRepository,
    onRequireSecurityUnlock: (String, () -> Unit) -> Unit,
    onRefresh: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    val cur = "UGX"
    val balance = wallet?.balance ?: 0.0
    val local = remember(session.phone) {
        if (session.phone.startsWith("256")) "0" + session.phone.drop(3) else ""
    }
    var depPhone by remember(local) { mutableStateOf(local) }
    var depAmount by remember(limits.minDeposit) { mutableStateOf(limits.minDeposit.toInt().toString()) }
    var wdPhone by remember(local) { mutableStateOf(local) }
    var wdAmount by remember { mutableStateOf("") }
    var busyWd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("${CountryCode.UG.flag} ${CountryCode.UG.displayName} · Salio", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                Text(MoneyFormatter.money(balance, cur), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Bonasi ${MoneyFormatter.money(wallet?.bonusBalance ?: 0.0, cur)} · Dau ${MoneyFormatter.money(limits.minStake, cur)} – ${MoneyFormatter.money(limits.maxStake, cur)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("WEKA PESA · ABLINER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Min ${MoneyFormatter.money(limits.minDeposit, cur)} · Max ${MoneyFormatter.money(limits.maxDeposit, cur)}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    OutlinedTextField(value = depPhone, onValueChange = { depPhone = it }, label = { Text("Namba ya simu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = depAmount, onValueChange = { depAmount = it.filter { ch -> ch.isDigit() } }, label = { Text("Kiasi (UGX)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    var busyUgDep by remember { mutableStateOf(false) }
                    val depAmt = depAmount.toDoubleOrNull() ?: 0.0
                    Button(
                        enabled = !busyUgDep && limits.enabled && depAmt >= limits.minDeposit && depAmt <= limits.maxDeposit && CountryHelper.normalizeCountryPhone(depPhone, CountryCode.UG) != null,
                        onClick = {
                            val intl = CountryHelper.normalizeCountryPhone(depPhone, CountryCode.UG) ?: return@Button
                            onRequireSecurityUnlock("Authorize Deposit") {
                                scope.launch {
                                    busyUgDep = true
                                    runCatching { repo.depositLocalFunds(session, depAmt, intl, "ABLINER") }
                                        .onSuccess {
                                            onShowToast("Amana ya ${MoneyFormatter.money(depAmt, cur)} imeongezwa kwenye pochi ya ndani.")
                                            onRefresh()
                                        }
                                        .onFailure { onShowToast(it.message ?: "Imeshindikana") }
                                    busyUgDep = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busyUgDep) "Inashughulikia…" else "Lipa sasa") }
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TOA PESA · ABLINER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Min ${MoneyFormatter.money(limits.minWithdrawal, cur)} · Max ${MoneyFormatter.money(limits.maxWithdrawal, cur)}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    OutlinedTextField(value = wdPhone, onValueChange = { wdPhone = it }, label = { Text("Namba ya simu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = wdAmount, onValueChange = { wdAmount = it.filter { ch -> ch.isDigit() } }, label = { Text("Kiasi (UGX)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val wdAmt = wdAmount.toDoubleOrNull() ?: 0.0
                    OutlinedButton(
                        enabled = limits.enabled && !busyWd && wdAmt >= limits.minWithdrawal && wdAmt <= limits.maxWithdrawal && wdAmt <= balance && CountryHelper.normalizeCountryPhone(wdPhone, CountryCode.UG) != null,
                        onClick = {
                            val intl = CountryHelper.normalizeCountryPhone(wdPhone, CountryCode.UG) ?: return@OutlinedButton
                            onRequireSecurityUnlock("Authorize Withdrawal") {
                                scope.launch {
                                    busyWd = true
                                    runCatching { repo.requestWithdrawal(session, wdAmt, intl, "ABLINER") }
                                        .onSuccess {
                                            onShowToast("Ombi la kutoa pesa kupitia Abliner limetumwa.")
                                            wdAmount = ""
                                            onRefresh()
                                        }
                                        .onFailure { onShowToast(it.message ?: "Error") }
                                    busyWd = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Omba kutoa") }
                }
            }
        }
        item {
            TransactionStatementSection(rows = txs, currency = cur, loading = txLoading, error = txError)
        }
    }
}

@Composable
private fun SummaryTxCard(
    title: String,
    row: StatementRow?,
    pendingSum: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalWinPariColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ext.border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
            Text(
                text = if (row == null) "—" else MoneyFormatter.money(abs(row.amount), currency),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (row == null) "Hakuna" else StatementHelper.paymentStateLabel(row.status, row.withdrawalStatus, row.note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Zinasubiri: ${MoneyFormatter.money(pendingSum, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText
            )
        }
    }
}

@Composable
fun TransactionStatementSection(
    rows: List<StatementRow>,
    currency: String,
    loading: Boolean,
    error: String?
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    var typeFilter by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }

    val filtered = remember(rows, typeFilter, statusFilter, search) {
        StatementHelper.filterStatement(rows, typeFilter, statusFilter, "", "", search)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Miamala (${filtered.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(
                enabled = filtered.isNotEmpty(),
                onClick = {
                    val csv = StatementHelper.statementCsv(filtered, currency)
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_TEXT, csv)
                                putExtra(Intent.EXTRA_SUBJECT, "WinPari Statement ($currency)")
                            },
                            "Export Statement CSV"
                        )
                    )
                }
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSV")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("" to "Yote", "deposit" to "Amana", "withdrawal" to "Kutoa", "bet_stake" to "Dau", "bet_win" to "Ushindi").forEach { (k, label) ->
                val selected = typeFilter == k
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { typeFilter = k }
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("" to "Hali zote", "successful" to "Imekamilika", "pending" to "Inasubiri", "failed" to "Imeshindikana").forEach { (k, label) ->
                val selected = statusFilter == k
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { statusFilter = k }
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Tafuta kumbukumbu au mtandao…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        when {
            loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Text(error, color = MaterialTheme.colorScheme.error)
            filtered.isEmpty() -> Text("Hakuna miamala bado.", color = ext.mutedText)
            else -> filtered.forEach { row ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(StatementHelper.transactionNames[row.type] ?: row.type, fontWeight = FontWeight.Bold)
                            Text(
                                text = MoneyFormatter.money(row.amount, currency),
                                fontWeight = FontWeight.Bold,
                                color = if (row.amount >= 0) ext.success else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(TimeFormatter.statementDate(row.createdAt), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                            Text(
                                text = StatementHelper.paymentStateLabel(row.status, row.withdrawalStatus, row.note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Ref: ${row.reference}${row.provider?.let { " · $it" } ?: ""}${row.balanceAfter?.let { " · Salio: ${MoneyFormatter.money(it, currency)}" } ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                }
            }
        }
    }
}
