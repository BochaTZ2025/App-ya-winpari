package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.AgentDashboard
import com.example.domain.AuthSession
import com.example.domain.KycInfo
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.ResponsibleLimits
import com.example.domain.SecuritySettings
import com.example.domain.SiteSettings
import com.example.domain.StringsDict
import com.example.domain.TimeFormatter
import com.example.domain.WalletInfo
import com.example.ui.components.Routes
import com.example.ui.security.SecurityLockHelper
import com.example.ui.theme.LocalWinPariColors
import java.time.Instant
import java.time.temporal.ChronoUnit

@Composable
fun AccountScreen(
    session: AuthSession?,
    wallet: WalletInfo?,
    settings: SiteSettings,
    agentDashboard: AgentDashboard?,
    kycInfo: KycInfo,
    securitySettings: SecuritySettings = SecuritySettings(),
    responsibleLimits: ResponsibleLimits = ResponsibleLimits(),
    lang: Lang,
    darkTheme: Boolean,
    casinoSoundEnabled: Boolean = true,
    onSetLang: (Lang) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetCasinoSoundEnabled: (Boolean) -> Unit = {},
    onUpdateSecuritySettings: (SecuritySettings) -> Unit = {},
    onUpdateResponsibleLimits: (ResponsibleLimits) -> Unit = {},
    onRequireSecurityUnlock: (String, () -> Unit) -> Unit = { _, action -> action() },
    onSignOut: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val sw = lang == Lang.SW
    var showBalance by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showLimitsDialog by remember { mutableStateOf(false) }
    val cur = wallet?.currency ?: settings.currency

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Hero block
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.accountBg)
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(ext.accountPanel),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (session != null) "+${session.phone}" else "WinPari",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (session?.isAdmin == true) {
                                Surface(color = ext.gold, shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        text = "ADMIN",
                                        color = ext.goldForeground,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = StringsDict.t("account", lang),
                            color = ext.accountMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (session != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (sw) "Salio lote" else "Total Balance", color = Color.White)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (showBalance) MoneyFormatter.money(wallet?.balance, cur) else "$cur *****",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showBalance = !showBalance }, modifier = Modifier.testTag("account_toggle_balance")) {
                                Icon(
                                    imageVector = if (showBalance) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (showBalance) "Ficha salio" else "Onyesha salio",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onNavigate("${Routes.WALLET}?tab=deposit") },
                            modifier = Modifier.weight(1f).height(52.dp).testTag("account_deposit_button")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(StringsDict.t("deposit", lang), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onNavigate("${Routes.WALLET}?tab=withdraw") },
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("account_withdraw_button")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(StringsDict.t("withdraw", lang), fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate("${Routes.AUTH}?mode=login") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(StringsDict.t("login", lang), color = Color.White)
                        }
                        Button(
                            onClick = { onNavigate("${Routes.AUTH}?mode=register") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(StringsDict.t("join", lang))
                        }
                    }
                }

                // Quick 3 Tiles
                Surface(
                    color = ext.accountPanel,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AccountQuickTile(Icons.Filled.Assignment, StringsDict.t("myBets", lang)) { onNavigate(Routes.MY_BETS) }
                        AccountQuickTile(Icons.Filled.ReceiptLong, StringsDict.t("transactions", lang)) { onNavigate("${Routes.WALLET}?tab=history") }
                        AccountQuickTile(Icons.Filled.CardGiftcard, if (sw) "Zawadi" else "Rewards") { onNavigate(Routes.PROMOTIONS) }
                    }
                }
            }
        }

        // Settings menu
        item {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(if (sw) "Badili Lugha" else "Change Language", modifier = Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(Lang.EN to "EN", Lang.SW to "SW").forEach { (item, label) ->
                                val active = lang == item
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable { onSetLang(item) }
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = ext.border)

                    if (session != null) {
                        AccountMenuRow(Icons.Filled.Assignment, if (sw) "Bets Zangu" else "My Bets") { onNavigate(Routes.MY_BETS) }
                        HorizontalDivider(color = ext.border)
                        AccountMenuRow(Icons.Filled.ReceiptLong, if (sw) "Taarifa ya Miamala" else "Statement") { onNavigate("${Routes.WALLET}?tab=history") }
                        HorizontalDivider(color = ext.border)
                    }

                    if (session != null && kycInfo.kycUnlocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(Routes.KYC) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.success)
                            Spacer(modifier = Modifier.width(14.dp))
                            Text("KYC / Verify", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Surface(
                                color = if (kycInfo.kycStatus == "verified") ext.success.copy(alpha = 0.16f) else ext.kycLime,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (kycInfo.kycStatus == "not_verified") "Verify Now" else kycInfo.kycStatus.uppercase(),
                                    color = if (kycInfo.kycStatus == "verified") ext.success else ext.kycBg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = ext.border)
                    }

                    if (session?.isAdmin == true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(Routes.ADMIN) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("account_admin_console_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ext.gold)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Admin Console", fontWeight = FontWeight.Bold, color = ext.gold)
                                Text(
                                    text = "Simamia kutoa pesa, KYC, mechi na vouchers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ext.mutedText)
                        }
                        HorizontalDivider(color = ext.border)
                    }

                    if (agentDashboard != null) {
                        AccountMenuRow(Icons.Filled.Group, "Agent Dashboard") { onNavigate(Routes.AGENT) }
                        HorizontalDivider(color = ext.border)
                    }

                    AccountMenuRow(Icons.Filled.CardGiftcard, if (sw) "Zawadi" else "Rewards") { onNavigate(Routes.PROMOTIONS) }
                    HorizontalDivider(color = ext.border)

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(if (sw) "Mwonekano wa Giza" else "Dark Theme", modifier = Modifier.weight(1f))
                        Switch(checked = darkTheme, onCheckedChange = onSetDarkTheme, modifier = Modifier.testTag("account_theme_switch"))
                    }
                    HorizontalDivider(color = ext.border)

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (casinoSoundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (casinoSoundEnabled) ext.gold else ext.mutedText
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (sw) "Sauti za Aviator & Kasino" else "Aviator & Casino Sounds", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (casinoSoundEnabled) (if (sw) "Imewashwa" else "On") else (if (sw) "Imezimwa" else "Muted"),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (casinoSoundEnabled) ext.success else ext.mutedText
                            )
                        }
                        Switch(
                            checked = casinoSoundEnabled,
                            onCheckedChange = onSetCasinoSoundEnabled,
                            modifier = Modifier.testTag("account_casino_sound_switch")
                        )
                    }
                    HorizontalDivider(color = ext.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (securitySettings.lockEnabled) {
                                    onRequireSecurityUnlock(if (sw) "Fungua Mipangilio ya Usalama" else "Unlock Security Settings") {
                                        showSecurityDialog = true
                                    }
                                } else {
                                    showSecurityDialog = true
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("account_security_lock_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (sw) "Kufuli ya Biometric & PIN" else "Biometric & App PIN Lock", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (securitySettings.lockEnabled) (if (sw) "Imewashwa" else "Active") else (if (sw) "Imezimwa" else "Off"),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (securitySettings.lockEnabled) ext.success else ext.mutedText
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ext.mutedText)
                    }
                    HorizontalDivider(color = ext.border)

                    if (session != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLimitsDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("account_responsible_limits_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = ext.gold)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (sw) "Vikomo vya Kucheza kwa Uwajibikaji" else "Responsible Gaming Limits", fontWeight = FontWeight.SemiBold)
                                val hasAnyCap = responsibleLimits.dailyDepositCap != null ||
                                    responsibleLimits.weeklyDepositCap != null ||
                                    responsibleLimits.dailyLossLimit != null ||
                                    responsibleLimits.coolOffUntilIso != null
                                Text(
                                    text = if (hasAnyCap) (if (sw) "Vikomo vimewekwa" else "Limits active") else (if (sw) "Weka kikomo au mapumziko" else "Set deposit caps & cool-off"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasAnyCap) ext.gold else ext.mutedText
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ext.mutedText)
                        }
                        HorizontalDivider(color = ext.border)
                    }

                    AccountMenuRow(Icons.AutoMirrored.Filled.HelpOutline, if (sw) "Kituo cha Msaada" else "Help Center") { onNavigate(Routes.HELP) }
                    HorizontalDivider(color = ext.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:0708989251"))) }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(if (sw) "Piga Simu" else "Call Us", modifier = Modifier.weight(1f))
                        Text("0708989251", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    }

                    settings.supportEmail?.let { mail ->
                        HorizontalDivider(color = ext.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail"))) }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null)
                            Spacer(modifier = Modifier.width(14.dp))
                            Text("Email", modifier = Modifier.weight(1f))
                            Text(mail, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }
                }
            }
        }

        if (session != null) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = {
                        onSignOut()
                        onNavigate("${Routes.AUTH}?mode=login")
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp).testTag("account_signout_button")
                ) {
                    Text(StringsDict.t("signOut", lang), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSecurityDialog) {
        val bioAvailable = remember(context) { SecurityLockHelper.canUseBiometric(context) }
        var lockEnabled by remember(securitySettings) { mutableStateOf(securitySettings.lockEnabled) }
        var bioEnabled by remember(securitySettings) { mutableStateOf(securitySettings.biometricEnabled) }
        var pinCode by remember(securitySettings) { mutableStateOf(securitySettings.securityPin) }

        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            title = { Text(if (sw) "Kufuli ya Usalama" else "App Security Lock", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (sw) "Washa kufuli ya pochi & cashout" else "Lock wallet & cashouts", modifier = Modifier.weight(1f))
                        Switch(checked = lockEnabled, onCheckedChange = { lockEnabled = it }, modifier = Modifier.testTag("security_lock_switch"))
                    }
                    if (bioAvailable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (sw) "Tumia alama ya kidole / uso" else "Allow biometric unlock", modifier = Modifier.weight(1f))
                            Switch(checked = bioEnabled, onCheckedChange = { bioEnabled = it })
                        }
                    }
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinCode = it },
                        label = { Text(if (sw) "PIN ya tarakimu 4" else "4-digit security PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("security_pin_setup_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !lockEnabled || pinCode.length == 4,
                    onClick = {
                        onUpdateSecuritySettings(
                            SecuritySettings(
                                lockEnabled = lockEnabled,
                                biometricEnabled = bioEnabled,
                                securityPin = pinCode
                            )
                        )
                        showSecurityDialog = false
                    },
                    modifier = Modifier.testTag("security_save_btn")
                ) {
                    Text(if (sw) "Hifadhi" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSecurityDialog = false }) { Text(if (sw) "Ghairi" else "Cancel") }
            }
        )
    }

    if (showLimitsDialog) {
        var dailyDep by remember(responsibleLimits) { mutableStateOf(responsibleLimits.dailyDepositCap?.toLong()?.toString() ?: "") }
        var weeklyDep by remember(responsibleLimits) { mutableStateOf(responsibleLimits.weeklyDepositCap?.toLong()?.toString() ?: "") }
        var dailyLoss by remember(responsibleLimits) { mutableStateOf(responsibleLimits.dailyLossLimit?.toLong()?.toString() ?: "") }
        var coolOffHours by remember { mutableStateOf(0L) }

        AlertDialog(
            onDismissRequest = { showLimitsDialog = false },
            title = { Text(if (sw) "Kucheza kwa Uwajibikaji" else "Responsible Gaming", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dailyDep,
                        onValueChange = { dailyDep = it.filter(Char::isDigit) },
                        label = { Text("Daily Deposit Cap ($cur)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("limit_daily_deposit_input")
                    )
                    OutlinedTextField(
                        value = weeklyDep,
                        onValueChange = { weeklyDep = it.filter(Char::isDigit) },
                        label = { Text("Weekly Deposit Cap ($cur)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("limit_weekly_deposit_input")
                    )
                    OutlinedTextField(
                        value = dailyLoss,
                        onValueChange = { dailyLoss = it.filter(Char::isDigit) },
                        label = { Text("Daily Loss Limit ($cur)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("limit_daily_loss_input")
                    )
                    Text(if (sw) "Muda wa Mapumziko (Cool-off):" else "Cool-off Timer:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Off", 24L to "24h", 72L to "72h", 168L to "7d").forEach { (hrs, label) ->
                            val selected = coolOffHours == hrs
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f).clickable { coolOffHours = hrs }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                    responsibleLimits.coolOffUntilIso?.let { iso ->
                        Text(
                            text = "Mapumziko sasa hadi: ${TimeFormatter.statementDate(iso)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.gold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextCool = if (coolOffHours > 0L) {
                            Instant.now().plus(coolOffHours, ChronoUnit.HOURS).toString()
                        } else {
                            responsibleLimits.coolOffUntilIso
                        }
                        onUpdateResponsibleLimits(
                            ResponsibleLimits(
                                dailyDepositCap = dailyDep.toDoubleOrNull()?.takeIf { it > 0 },
                                weeklyDepositCap = weeklyDep.toDoubleOrNull()?.takeIf { it > 0 },
                                dailyLossLimit = dailyLoss.toDoubleOrNull()?.takeIf { it > 0 },
                                coolOffUntilIso = nextCool
                            )
                        )
                        showLimitsDialog = false
                    },
                    modifier = Modifier.testTag("limits_save_btn")
                ) {
                    Text(if (sw) "Hifadhi Vikomo" else "Save Limits")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLimitsDialog = false }) { Text(if (sw) "Ghairi" else "Cancel") }
            }
        )
    }
}

@Composable
private fun AccountQuickTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AccountMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val ext = LocalWinPariColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null)
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ext.mutedText)
    }
}

@Composable
fun HelpScreen(settings: SiteSettings, lang: Lang) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val phone = settings.supportPhone.ifBlank { "0708989251" }
    val wa = phone.filter { it.isDigit() }.let { if (it.startsWith("0")) "255" + it.drop(1) else it }
    val faqs = remember(lang) {
        if (lang == Lang.SW) listOf(
            "Ninawekaje bet?" to "Gusa odds za mechi kuiongeza kwenye tiketi, weka dau kisha bonyeza Place bet.",
            "Ninawekaje pesa?" to "Nenda Pochi, weka namba yako na kiasi, kisha bonyeza Weka pesa sasa. Thibitisha ombi kwenye simu yako.",
            "Ninatoaje pesa?" to "Kwenye Pochi, jaza namba na kiasi kisha omba kutoa. Timu yetu itakagua na kutuma pesa.",
            "Aviator inachezwaje?" to "Weka dau, ndege inapaa na kizidishi kinaongezeka. Bonyeza Toa kabla ndege haijaruka.",
            "Kucheza kwa uwajibikaji" to "Ni kwa watu wenye miaka 18+. Tupigie kuweka kikomo au kujizuia kucheza."
        ) else listOf(
            "How do I place a bet?" to "Tap the odds of a match to add it to your betslip, enter a stake and press Place bet.",
            "How do I deposit?" to "Open Wallet, enter your phone and amount, then tap Deposit now. Confirm the prompt on your phone.",
            "How do I withdraw?" to "In Wallet, fill in your phone and amount and request a withdrawal. Our team reviews and sends it.",
            "How does Aviator work?" to "Place a stake, the plane takes off and the multiplier rises. Cash out before it flies away.",
            "Responsible gambling" to "Adults 18+ only. Call us to set limits or self-exclude."
        )
    }
    var expandedQ by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(StringsDict.t("help", lang).uppercase(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(StringsDict.t("helpIntro", lang), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Text(phone, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) } }) {
                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(StringsDict.t("callUs", lang))
                        }
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa"))) } }) {
                            Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp")
                        }
                    }
                    settings.supportEmail?.let { mail ->
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail"))) } }) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mail)
                        }
                    }
                }
            }
        }
        item {
            Text(StringsDict.t("faq", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column {
                    faqs.forEachIndexed { idx, (q, a) ->
                        if (idx > 0) HorizontalDivider(color = ext.border)
                        val isOpen = expandedQ == q
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedQ = if (isOpen) null else q }
                                .padding(14.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(q, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(if (isOpen) 180f else 0f))
                            }
                            if (isOpen) {
                                Text(a, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgentScreen(
    agent: AgentDashboard?,
    session: AuthSession?,
    onShowToast: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current

    if (session == null || agent == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Agent Dashboard inapatikana kwa mawakala walioidhinishwa pekee.", color = ext.mutedText)
        }
        return
    }
    val referralUrl = "https://winpari.lovable.app/auth?mode=register&promo=${agent.promoCode}"

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("WinPari Agent", text))
        onShowToast("Imenakiliwa")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Agent Dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Agent ID: ${agent.userId} · +${session.phone}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Promo Code · Commission ${agent.commissionPct}%", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(agent.promoCode, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = { copy(agent.promoCode) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Promo Code")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(referralUrl, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { copy(referralUrl) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Referral Link")
                        }
                    }
                }
            }
        }
        item {
            val stats = listOf(
                "Hawajadeposit" to (agent.registrations - agent.depositingUsers).toString(),
                "Kamisheni inayosubiri" to MoneyFormatter.money(agent.commissionPending),
                "Kamisheni iliyoidhinishwa" to MoneyFormatter.money(agent.commissionApproved),
                "Kamisheni iliyolipwa" to MoneyFormatter.money(agent.commissionPaid)
            )
            stats.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (k, v) ->
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, ext.border), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(k, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                                Text(v, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.border)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Muhtasari wa Vipindi", fontWeight = FontWeight.Bold)
                    DetailRowSimple("Leo", MoneyFormatter.money(agent.commissionToday))
                    DetailRowSimple("Wiki hii", MoneyFormatter.money(agent.commissionWeek))
                    DetailRowSimple("Mwezi huu", MoneyFormatter.money(agent.commissionMonth))
                }
            }
        }
    }
}

@Composable
private fun DetailRowSimple(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun KycScreen(
    kycInfo: KycInfo,
    onSubmitKyc: suspend (String, String, String, String?) -> Boolean,
    onShowToast: (String) -> Unit,
    onBackToAccount: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()
    var docType by remember { mutableStateOf("national_id") }
    var docNumber by remember { mutableStateOf("") }
    var frontUri by remember { mutableStateOf<Uri?>(null) }
    var backUri by remember { mutableStateOf<Uri?>(null) }
    var busySubmit by remember { mutableStateOf(false) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) frontUri = uri
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) backUri = uri
    }

    val canSubmit = kycInfo.kycStatus == "not_verified" || kycInfo.kycStatus == "rejected"

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ext.kycBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = onBackToAccount) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = ext.kycMuted, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Akaunti", color = ext.kycMuted)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.kycLime, modifier = Modifier.size(34.dp))
                    Text("KYC Verification", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Uthibitisho wa kitambulisho chako.", style = MaterialTheme.typography.bodySmall, color = ext.kycMuted)
                }
                Surface(color = ext.kycPanel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, ext.kycBorder)) {
                    Text(
                        text = kycInfo.kycStatus.uppercase(),
                        color = ext.kycLime,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (kycInfo.kycStatus == "pending") {
            item {
                Surface(color = ext.kycPanel, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.kycBorder)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Nyaraka zimepokelewa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Nyaraka zako zinakaguliwa. Tafadhali subiri uamuzi wa admin.", color = ext.kycMuted)
                        kycInfo.submittedAt?.let { Text("Zimetumwa: ${TimeFormatter.statementDate(it)}", style = MaterialTheme.typography.labelSmall, color = ext.kycMuted) }
                    }
                }
            }
        } else if (kycInfo.kycStatus == "verified") {
            item {
                Surface(color = ext.kycPanel, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ext.kycLime)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Akaunti imethibitishwa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ext.kycLime)
                        Text("Uthibitisho wa kitambulisho chako umekamilika.", color = ext.kycMuted)
                        kycInfo.verifiedAt?.let { Text(TimeFormatter.statementDate(it), style = MaterialTheme.typography.labelSmall, color = ext.kycMuted) }
                    }
                }
            }
        } else if (kycInfo.kycStatus == "rejected") {
            item {
                Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Ombi limekataliwa", fontWeight = FontWeight.Bold, color = Color.White)
                        kycInfo.rejectionReason?.let { Text(it, color = Color.White, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }

        if (canSubmit) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Aina ya Kitambulisho", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("national_id" to "NIDA / ID", "passport" to "Passport", "driving_licence" to "Leseni").forEach { (id, label) ->
                            val selected = docType == id
                            Surface(
                                color = if (selected) ext.kycLime else ext.kycPanel,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (selected) ext.kycLime else ext.kycBorder),
                                modifier = Modifier.weight(1f).clickable {
                                    docType = id
                                    frontUri = null
                                    backUri = null
                                }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) ext.kycBg else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = docNumber,
                        onValueChange = { docNumber = it },
                        label = { Text("Namba ya Kitambulisho", color = ext.kycMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ext.kycLime,
                            unfocusedBorderColor = ext.kycBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    KycPhotoPickerBox(
                        label = if (docType == "passport") "Ukurasa wa picha ya pasipoti" else "Mbele ya Kitambulisho",
                        uri = frontUri,
                        onPick = { frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )

                    if (docType != "passport") {
                        KycPhotoPickerBox(
                            label = "Nyuma ya Kitambulisho",
                            uri = backUri,
                            onPick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        )
                    }

                    Button(
                        enabled = !busySubmit,
                        onClick = {
                            if (docNumber.trim().length < 3 || frontUri == null || (docType != "passport" && backUri == null)) {
                                onShowToast("Jaza namba na picha zote zinazohitajika.")
                            } else {
                                scope.launch {
                                    busySubmit = true
                                    onSubmitKyc(docType, docNumber, frontUri.toString(), backUri?.toString())
                                    busySubmit = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.kycLime, contentColor = ext.kycBg),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (busySubmit) "SUBMITTING…" else "SUBMIT DOCUMENTS", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.kycMuted, modifier = Modifier.size(16.dp))
                Text(
                    text = "Nyaraka zako ni za faragha. Zinaonekana kwako na admin anayezikagua pekee.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.kycMuted
                )
            }
        }
    }
}

@Composable
private fun KycPhotoPickerBox(label: String, uri: Uri?, onPick: () -> Unit) {
    val ext = LocalWinPariColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Surface(
            color = ext.kycPanel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ext.kycBorder),
            modifier = Modifier.fillMaxWidth().height(130.dp).clickable(onClick = onPick)
        ) {
            if (uri != null) {
                AsyncImage(model = uri, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = ext.kycLime, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Chagua picha", color = ext.kycMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
