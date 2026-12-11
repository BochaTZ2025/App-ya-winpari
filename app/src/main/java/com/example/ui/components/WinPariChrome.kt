package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.domain.AppNotification
import com.example.domain.AuthSession
import com.example.domain.Lang
import com.example.domain.MoneyFormatter
import com.example.domain.SiteSettings
import com.example.domain.StringsDict
import com.example.domain.TimeFormatter
import com.example.domain.WalletInfo
import com.example.ui.theme.LocalWinPariColors

object Routes {
    const val HOME = "home"
    const val LIVE = "live"
    const val UPCOMING = "upcoming"
    const val SCORES = "scores"
    const val AVIATOR = "aviator"
    const val CASINO = "casino"
    const val CASINO_PLAY = "casino_play"
    const val VIRTUALS = "virtuals"
    const val PROMOTIONS = "promotions"
    const val HELP = "help"
    const val SEARCH = "search"
    const val BETSLIP = "betslip"
    const val MY_BETS = "my_bets"
    const val BET_DETAIL = "bet_detail"
    const val ACCOUNT = "account"
    const val WALLET = "wallet"
    const val AUTH = "auth"
    const val KYC = "kyc"
    const val AGENT = "agent"
    const val ADMIN = "admin"
}

@Composable
fun WinPariLogo(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = "Win",
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            fontSize = 22.sp
        )
        Text(
            text = "Pari",
            color = LocalWinPariColors.current.gold,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            fontSize = 22.sp
        )
    }
}

@Composable
fun WinPariTopHeader(
    currentRoute: String,
    walletTab: String,
    session: AuthSession?,
    wallet: WalletInfo?,
    settings: SiteSettings,
    lang: Lang,
    darkTheme: Boolean,
    unreadNotifications: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onOpenVerifyBet: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onToggleLang: () -> Unit,
    onNavigate: (String) -> Unit,
    onNavigateAuth: (String) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalWinPariColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        // Sub-header for Wallet / BetDetail / Account matching Header.tsx
        if (currentRoute.startsWith(Routes.BET_DETAIL) || currentRoute.startsWith(Routes.WALLET) || currentRoute == Routes.ADMIN) {
            val title = when {
                currentRoute.startsWith(Routes.BET_DETAIL) -> "Ticket Details"
                currentRoute == Routes.ADMIN -> "Admin Console"
                else -> when (walletTab) {
                    "withdraw" -> StringsDict.t("withdraw", lang)
                    "history" -> StringsDict.t("transactions", lang)
                    else -> StringsDict.t("deposit", lang)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.nav)
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("header_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ext.navForeground
                    )
                }
                Text(
                    text = title,
                    color = ext.navForeground,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { onNavigate(Routes.HELP) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = StringsDict.t("help", lang),
                        tint = ext.navForeground
                    )
                }
                IconButton(onClick = { onNavigate(Routes.HOME) }) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = StringsDict.t("home", lang),
                        tint = ext.navForeground
                    )
                }
            }
            return@Column
        }

        if (currentRoute == Routes.ACCOUNT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.nav)
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                WinPariLogo(modifier = Modifier.clickable { onNavigate(Routes.HOME) })
                IconButton(onClick = { onNavigate(Routes.HELP) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = StringsDict.t("help", lang),
                        tint = ext.navForeground
                    )
                }
            }
            return@Column
        }

        // Main Red Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ext.nav)
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WinPariLogo(
                modifier = Modifier
                    .clickable { onNavigate(Routes.HOME) }
                    .padding(end = 6.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = { onNavigate(Routes.SEARCH) },
                modifier = Modifier.testTag("header_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search matches",
                    tint = ext.navForeground
                )
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("header_theme_button")
            ) {
                Icon(
                    imageVector = if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = "Toggle theme",
                    tint = ext.navForeground
                )
            }
            Text(
                text = if (lang == Lang.SW) "EN" else "SW",
                color = ext.navForeground,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onToggleLang() }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
            if (session != null) {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("header_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge(containerColor = ext.gold, contentColor = ext.goldForeground) {
                                    Text(if (unreadNotifications > 9) "9+" else unreadNotifications.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Notifications",
                            tint = ext.navForeground
                        )
                    }
                }
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.navForeground.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clickable { onNavigate("${Routes.WALLET}?tab=deposit") }
                        .testTag("header_wallet_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = "Wallet",
                            tint = ext.navForeground,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = wallet?.let { MoneyFormatter.money(it.balance, it.currency) } ?: "…",
                            color = ext.gold,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Button(
                    onClick = { onNavigateAuth("register") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.navForeground,
                        contentColor = ext.nav
                    ),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("header_join_button")
                ) {
                    Text(
                        text = StringsDict.t("join", lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = { onNavigateAuth("login") },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.navForeground),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ext.navForeground.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("header_login_button")
                ) {
                    Text(
                        text = StringsDict.t("login", lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Scrollable top sub-nav strip matching Header.tsx NAV
        val navTabs = listOf(
            Routes.HOME to "Sports",
            Routes.LIVE to "Live",
            Routes.AVIATOR to "Aviator",
            Routes.CASINO to "Casino",
            Routes.VIRTUALS to "Virtuals",
            Routes.PROMOTIONS to "Ofa",
            Routes.UPCOMING to "Upcoming",
            Routes.HELP to "Msaada"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            navTabs.forEach { (route, label) ->
                val selected = currentRoute == route || (route != Routes.HOME && currentRoute.startsWith(route))
                Column(
                    modifier = Modifier
                        .clickable { onNavigate(route) }
                        .padding(horizontal = 14.dp)
                        .height(40.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
            Surface(
                color = ext.gold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, ext.gold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable { onOpenVerifyBet() }
                    .testTag("header_verify_bet_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Verify Bet",
                        tint = ext.gold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Verify Bet",
                        color = ext.gold,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        HorizontalDivider(color = ext.border)

        if (!settings.announcement.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.gold)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = settings.announcement,
                    color = ext.goldForeground,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun WinPariBottomBar(
    currentRoute: String,
    selectionCount: Int,
    stripText: String?,
    lang: Lang,
    onOpenMenu: () -> Unit,
    onOpenBetslip: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val ext = LocalWinPariColors.current
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!stripText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.gold)
                        .clickable { onNavigate(Routes.PROMOTIONS) }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stripText,
                        color = ext.goldForeground,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavItem(
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                        label = "Home",
                        selected = currentRoute == Routes.HOME,
                        modifier = Modifier.weight(1f).testTag("bottom_nav_home"),
                        onClick = { onNavigate(Routes.HOME) }
                    )
                    BottomNavItem(
                        icon = { Icon(Icons.Filled.Menu, contentDescription = "A-Z Menu") },
                        label = "A–Z Menu",
                        selected = false,
                        modifier = Modifier.weight(1f).testTag("bottom_nav_az"),
                        onClick = onOpenMenu
                    )
                    BottomNavItem(
                        icon = { Icon(Icons.Filled.SportsEsports, contentDescription = "Games") },
                        label = "Games",
                        selected = currentRoute == Routes.CASINO || currentRoute == Routes.AVIATOR,
                        modifier = Modifier.weight(1f).testTag("bottom_nav_games"),
                        onClick = { onNavigate(Routes.CASINO) }
                    )
                    BottomNavItem(
                        icon = { Icon(Icons.Filled.ConfirmationNumber, contentDescription = "My Bets") },
                        label = StringsDict.t("myBets", lang),
                        selected = currentRoute == Routes.MY_BETS,
                        modifier = Modifier.weight(1f).testTag("bottom_nav_mybets"),
                        onClick = { onNavigate(Routes.MY_BETS) }
                    )
                    BottomNavItem(
                        icon = { Icon(Icons.Filled.Person, contentDescription = "Me") },
                        label = "Me",
                        selected = currentRoute == Routes.ACCOUNT,
                        modifier = Modifier.weight(1f).testTag("bottom_nav_me"),
                        onClick = { onNavigate(Routes.ACCOUNT) }
                    )
                }
            }
        }

        // Floating Betslip FAB matching BottomNav.tsx
        if (currentRoute != Routes.BETSLIP) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-12).dp, y = (-64).dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(52.dp)
                        .clickable { onOpenBetslip() }
                        .testTag("fab_betslip")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = "Open betslip",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = selectionCount.toString(),
                        color = MaterialTheme.colorScheme.background,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: @Composable () -> Unit,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalWinPariColors.current
    val tint = if (selected) ext.nav else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .height(60.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint
        ) {
            icon()
        }
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NotificationsDialog(
    visible: Boolean,
    notifications: List<AppNotification>,
    lang: Lang,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val ext = LocalWinPariColors.current
    val sw = lang == Lang.SW

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (sw) "Arifa" else "Notifications", fontWeight = FontWeight.Bold)
                if (notifications.any { !it.read }) {
                    TextButton(onClick = onMarkAllRead, modifier = Modifier.testTag("notifications_mark_all_btn")) {
                        Text(if (sw) "Soma zote" else "Mark all read", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        text = {
            if (notifications.isEmpty()) {
                Text(
                    text = if (sw) "Hakuna arifa bado. Amana, ushindi na KYC zitaonekana hapa."
                    else "No alerts yet. Deposits, wins, and KYC updates appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        Surface(
                            color = if (!item.read) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onMarkRead(item.id)
                                    val r = item.targetRoute
                                    if (!r.isNullOrBlank()) {
                                        onSelectRoute(r)
                                    }
                                    onDismiss()
                                }
                                .testTag("notification_item_${item.id}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        fontWeight = if (!item.read) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    if (!item.read) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                                Text(item.message, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = TimeFormatter.statementDate(item.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("notifications_close_btn")) {
                Text(if (sw) "Funga" else "Close")
            }
        }
    )
}
