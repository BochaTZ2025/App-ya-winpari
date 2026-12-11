package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.Lang
import com.example.domain.SiteSettings
import com.example.ui.components.Routes
import com.example.ui.theme.LocalWinPariColors

@Composable
fun FooterComponent(
    settings: SiteSettings,
    lang: Lang,
    onSetLang: (Lang) -> Unit,
    onNavigate: (String) -> Unit,
    onScrollToTop: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val context = LocalContext.current
    val sw = lang == Lang.SW
    val phone = settings.supportPhone.ifBlank { "0708989251" }
    val email = settings.supportEmail ?: "Bongowintz@gmail.com"
    val wa = phone.filter { it.isDigit() }.let { if (it.startsWith("0")) "255" + it.drop(1) else it }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = ext.gold,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "WinPari App",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Android",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.appcreator24.com/app4239259-4jpzsx")
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.gold,
                        contentColor = ext.goldForeground
                    ),
                    modifier = Modifier.testTag("footer_download_app_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sw) "Pakua app" else "Download app")
                }
            }

            HorizontalDivider(color = ext.border)

            // Gaming Board of Tanzania header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = ext.border)
                    Text(
                        text = "Gaming Board of Tanzania",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = ext.border)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Gaming Board of Tanzania",
                                tint = ext.gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "TZ · Regulated Gaming",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.border)

            // Navigation columns
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (sw) "Michezo" else "Sport",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText
                    )
                    FooterNavLink(if (sw) "Mpira wa miguu" else "Football") { onNavigate("${Routes.UPCOMING}?sport=football") }
                    FooterNavLink(if (sw) "Mpira wa kikapu" else "Basketball") { onNavigate("${Routes.UPCOMING}?sport=basketball") }
                    FooterNavLink("eFootball") { onNavigate("${Routes.UPCOMING}?sport=efootball") }
                    FooterNavLink(if (sw) "Tenisi" else "Tennis") { onNavigate("${Routes.UPCOMING}?sport=tennis") }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (sw) "Kasino" else "Games",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText
                    )
                    FooterNavLink(if (sw) "Kasino" else "Casino") { onNavigate(Routes.CASINO) }
                    FooterNavLink(if (sw) "Michezo pepe" else "Virtuals") { onNavigate(Routes.VIRTUALS) }
                    FooterNavLink("Aviator") { onNavigate(Routes.AVIATOR) }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (sw) "Kituo cha msaada" else "Help Center",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText
                    )
                    FooterNavLink(if (sw) "Weka pesa" else "Deposit") { onNavigate("${Routes.WALLET}?tab=deposit") }
                    FooterNavLink(if (sw) "Msaada" else "Help") { onNavigate(Routes.HELP) }
                    FooterNavLink(if (sw) "Kamari zangu" else "My bets") { onNavigate(Routes.MY_BETS) }
                    FooterNavLink(if (sw) "Ofa na zawadi" else "Promotions") { onNavigate(Routes.PROMOTIONS) }
                    FooterNavLink(if (sw) "Akaunti" else "Account") { onNavigate(Routes.ACCOUNT) }
                }
            }

            HorizontalDivider(color = ext.border)

            // Contact + Payment methods
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (sw) "Wasiliana nasi" else "Contact us",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa")))
                            }
                        }) {
                            Icon(Icons.Filled.Chat, contentDescription = "WhatsApp")
                        }
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                            }
                        }) {
                            Icon(Icons.Filled.Phone, contentDescription = if (sw) "Piga simu" else "Call support")
                        }
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                            }
                        }) {
                            Icon(Icons.Filled.Email, contentDescription = if (sw) "Barua pepe" else "Email support")
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (sw) "Njia za malipo" else "Payment Method",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("M-Pesa", "Mixx", "Airtel", "Halo").forEach { net ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = net,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.border)

            // Language Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (sw) "Badili lugha" else "Change Language",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.mutedText
                )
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
                            modifier = Modifier
                                .clickable { onSetLang(item) }
                                .testTag("footer_lang_${label.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onSurface else ext.mutedText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Editable footer words
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = settings.footerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (sw) settings.footerMessageSw else settings.footerMessageEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onScrollToTop, modifier = Modifier.testTag("footer_back_to_top")) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sw) settings.footerBackSw else settings.footerBackEn)
                }
            }

            HorizontalDivider(color = ext.border)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (sw) "Matokeo & Misimamo" else "Live Scores & Tables",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onNavigate(Routes.SCORES) }
                )
                Text(
                    text = "Powered by SportScore",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sportscore.com")))
                        }
                    }
                )
            }
            Text(
                text = "WARNING: “Betting is addictive and can be psychologically harmful.” Over 18s only (No minors allowed). Tanzanian law prohibits betting if you are under 18 years of age.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )
        }
    }
}

@Composable
private fun FooterNavLink(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    )
}
