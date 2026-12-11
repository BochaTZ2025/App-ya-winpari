package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.BetRow
import com.example.domain.MoneyFormatter
import com.example.domain.TimeFormatter
import com.example.domain.VerifiedBetSlip
import com.example.ui.theme.LocalWinPariColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ShowOffWinDialog(
    bet: BetRow?,
    onCopyCode: (String) -> Unit,
    onDownloadPng: (BetRow) -> Unit,
    onShareSocial: (BetRow) -> Unit,
    onDismiss: () -> Unit
) {
    if (bet == null) return
    val ext = LocalWinPariColors.current
    val ticketId = bet.betCode ?: bet.id.take(8)
    val verifyCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}$ticketId" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0E141F),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, ext.success.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .testTag("show_off_win_modal")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Branded Header Banner with Glowing WON badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF172824), Color(0xFF0E141F))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WinPariLogo()
                            Surface(
                                color = ext.success.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, ext.success)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "WON",
                                        color = ext.success,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("show_off_close_btn")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            color = Color(0xFF17202E),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF283548))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("TICKET ID", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
                                        Text("#$ticketId", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("WINNER", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
                                        Text(bet.holderLabel.ifBlank { "Anonymous Winner" }, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                HorizontalDivider(color = Color(0xFF283548))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("VERIFICATION CODE", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = verifyCode,
                                            color = ext.gold,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.testTag("show_off_verify_code")
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCopyCode(verifyCode) },
                                        modifier = Modifier.testTag("show_off_copy_code_icon")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy verification code", tint = ext.gold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = Color(0xFF11261E),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.success.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ShowOffStatRow("Stake", "TZS ${MoneyFormatter.tsh(bet.stake)}")
                                ShowOffStatRow("Total Odds", String.format(Locale.US, "%.2f", bet.totalOdds), ext.gold)
                                if (bet.winBonus > 0.0) {
                                    ShowOffStatRow("Win Bonus", "TZS ${MoneyFormatter.tsh(bet.winBonus)}", ext.gold)
                                }
                                HorizontalDivider(color = ext.success.copy(alpha = 0.25f))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("TOTAL PAYOUT", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "TZS ${MoneyFormatter.tsh(bet.payout)}",
                                        color = ext.success,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "MATCH SELECTIONS (${bet.legs.size})",
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(bet.legs, key = { it.id }) { leg ->
                        Surface(
                            color = Color(0xFF17202E),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF283548))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Won leg",
                                    tint = ext.success,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(leg.matchLabel, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text("${leg.marketName} · ${leg.selectionLabel}", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = "@${String.format(Locale.US, "%.2f", leg.price)}",
                                    color = ext.gold,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(6.dp)) }
                }

                // Bottom Actions
                Surface(color = Color(0xFF141D29)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onDownloadPng(bet) },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.gold, contentColor = ext.goldForeground),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("show_off_download_png_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download PNG", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Button(
                                onClick = { onShareSocial(bet) },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.success, contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(46.dp).testTag("show_off_share_social_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share WhatsApp", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { onCopyCode(verifyCode) },
                            border = BorderStroke(1.dp, ext.gold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("show_off_copy_code_btn")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ext.gold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Verification Code ($verifyCode)", color = ext.gold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShowOffStatRow(label: String, value: String, valueColor: Color = Color.White) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun VerifyBetDialog(
    visible: Boolean,
    onVerifyCode: suspend (String) -> VerifiedBetSlip?,
    onCopyCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val ext = LocalWinPariColors.current
    val scope = rememberCoroutineScope()

    var codeInput by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchedOnce by remember { mutableStateOf(false) }
    var verifiedSlip by remember { mutableStateOf<VerifiedBetSlip?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f)
                .testTag("verify_bet_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.nav)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.gold)
                        Text(
                            text = "Verify Bet Slip",
                            color = ext.navForeground,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("verify_bet_close_btn")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = ext.navForeground)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Weka Verification Code ya herufi 13 (mf. TZWKA19228WWB) kuhakiki uhalali na matokeo ya tiketi bila kuingia kwenye akaunti.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { raw ->
                                codeInput = raw.replace(" ", "").uppercase(Locale.ROOT).take(16)
                            },
                            label = { Text("Enter Verification Code (e.g., TZWKA19228WWB)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("verify_code_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            enabled = codeInput.trim().length >= 6 && !searching,
                            onClick = {
                                scope.launch {
                                    searching = true
                                    searchedOnce = true
                                    val result = onVerifyCode(codeInput.trim().uppercase(Locale.ROOT))
                                    verifiedSlip = result
                                    errorMsg = if (result == null) {
                                        "Invalid or unrecognized verification code. Please check the code and try again."
                                    } else null
                                    searching = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("verify_slip_submit_btn")
                        ) {
                            if (searching) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(if (searching) "Verifying…" else "Verify Slip", fontWeight = FontWeight.Bold)
                        }
                    }

                    errorMsg?.let { err ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("verify_bet_error")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = err,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    verifiedSlip?.let { slip ->
                        val isWon = slip.status == "won"
                        item {
                            Surface(
                                color = if (isWon) ext.success.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isWon) ext.success else ext.border),
                                modifier = Modifier.fillMaxWidth().testTag("verify_bet_result_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = if (isWon) ext.success else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (isWon) "VERIFIED WINNING SLIP" else "OFFICIAL VERIFIED SLIP",
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isWon) ext.success else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        color = ext.gold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "${slip.countryCode} · ${slip.countryName}",
                                            color = ext.gold,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Ticket ID #${slip.ticketId}", fontWeight = FontWeight.ExtraBold)
                                            Text(TimeFormatter.ticketTime(slip.placedAt), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                        }
                                        val statusColor = when (slip.status) {
                                            "won", "cashed_out" -> ext.success
                                            "lost" -> MaterialTheme.colorScheme.error
                                            "void" -> ext.mutedText
                                            else -> ext.gold
                                        }
                                        Surface(color = statusColor.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                            Text(
                                                text = slip.status.uppercase(Locale.ROOT),
                                                color = statusColor,
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Code: ${slip.verificationCode}",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        IconButton(onClick = { onCopyCode(slip.verificationCode) }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy verification code", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    HorizontalDivider(color = ext.border)
                                    VerifyDetailRow("Stake", "TZS ${MoneyFormatter.tsh(slip.stake)}")
                                    VerifyDetailRow("Total Odds", String.format(Locale.US, "%.2f", slip.totalOdds))
                                    if (slip.winBonus > 0.0) {
                                        VerifyDetailRow("Win Bonus", "TZS ${MoneyFormatter.tsh(slip.winBonus)}")
                                    }
                                    val returnLabel = if (slip.status == "pending") "Potential Return" else "Actual Return"
                                    val returnAmount = if (slip.status == "pending") slip.finalPayout else slip.payout
                                    VerifyDetailRow(
                                        returnLabel,
                                        "TZS ${MoneyFormatter.tsh(returnAmount)}",
                                        highlightColor = if (slip.status == "won" || slip.status == "cashed_out") ext.success else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        items(slip.legs, key = { it.id }) { leg ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (leg.result) {
                                                    "won" -> ext.success
                                                    "lost" -> MaterialTheme.colorScheme.error
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when (leg.result) {
                                                "won" -> Icons.Filled.Check
                                                "lost" -> Icons.Filled.Close
                                                "void" -> Icons.Filled.Remove
                                                else -> Icons.Filled.Schedule
                                            },
                                            contentDescription = leg.result,
                                            tint = if (leg.result in listOf("won", "lost")) Color.White else ext.mutedText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(leg.matchLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${leg.marketName}: ${leg.selectionLabel}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                    }
                                    Text(
                                        text = "@${String.format(Locale.US, "%.2f", leg.price)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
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
private fun VerifyDetailRow(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    val ext = LocalWinPariColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.ExtraBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
