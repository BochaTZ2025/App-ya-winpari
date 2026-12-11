package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.BetRow
import com.example.domain.Lang
import com.example.domain.League
import com.example.ui.AppViewModel
import com.example.ui.LoadState
import com.example.ui.components.LeagueBrowserDialog
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.Routes
import com.example.ui.components.ShowOffWinDialog
import com.example.ui.components.VerifyBetDialog
import com.example.ui.components.WinPariBottomBar
import com.example.ui.components.WinPariTopHeader
import com.example.ui.qr.QrCodeHelper
import com.example.ui.qr.TicketReceiptShareHelper
import com.example.ui.security.SecurityGateDialog
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AgentScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AviatorScreen
import com.example.ui.screens.BetDetailScreen
import com.example.ui.screens.BetSlipScreen
import com.example.ui.screens.CasinoPlayScreen
import com.example.ui.screens.CasinoScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KycScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MyBetsScreen
import com.example.ui.screens.PromotionsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SportScoreScreen
import com.example.ui.screens.UpcomingScreen
import com.example.ui.screens.VirtualsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.WinPariTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WinPariAppRoot()
        }
    }
}

@Composable
private fun WinPariAppRoot(vm: AppViewModel = viewModel()) {
    val lang by vm.lang.collectAsStateWithLifecycle()
    val darkTheme by vm.darkTheme.collectAsStateWithLifecycle()
    val casinoSoundEnabled by vm.casinoSoundEnabled.collectAsStateWithLifecycle()
    val session by vm.authSession.collectAsStateWithLifecycle()
    val selections by vm.selections.collectAsStateWithLifecycle()
    val slipStake by vm.slipStake.collectAsStateWithLifecycle()
    val acceptOdds by vm.acceptOdds.collectAsStateWithLifecycle()
    val favoriteLeagues by vm.favoriteLeagues.collectAsStateWithLifecycle()
    val aviatorPanelMap by vm.aviatorPanelMap.collectAsStateWithLifecycle()

    val settings by vm.settings.collectAsStateWithLifecycle()
    val matchesState by vm.matches.collectAsStateWithLifecycle()
    val moviOddsSyncing by vm.moviOddsSyncing.collectAsStateWithLifecycle()
    val fanlineSyncing by vm.fanlineSyncing.collectAsStateWithLifecycle()
    val leaguesState by vm.leagues.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val limits by vm.limits.collectAsStateWithLifecycle()
    val agentDashboard by vm.agentDashboard.collectAsStateWithLifecycle()
    val kycInfo by vm.kycInfo.collectAsStateWithLifecycle()
    val savedSlips by vm.savedSlips.collectAsStateWithLifecycle()
    val myBets by vm.myBets.collectAsStateWithLifecycle()
    val responsibleLimits by vm.responsibleLimits.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val unreadCount by vm.unreadNotificationCount.collectAsStateWithLifecycle()
    val quickStakes by vm.quickStakes.collectAsStateWithLifecycle()
    val securitySettings by vm.securitySettings.collectAsStateWithLifecycle()
    val freeBetVouchers by vm.freeBetVouchers.collectAsStateWithLifecycle()
    val casinoPlays by vm.casinoPlays.collectAsStateWithLifecycle()
    val liveCasinoFeed by vm.liveCasinoFeed.collectAsStateWithLifecycle()
    val virtualBets by vm.virtualBets.collectAsStateWithLifecycle()
    val virtualState by vm.virtualState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.HOME
    val walletTabArg = backStack?.arguments?.getString("tab") ?: "deposit"

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toast.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var leagueBrowserCallback by remember { mutableStateOf<((League) -> Unit)?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showVerifyBetDialog by remember { mutableStateOf(false) }
    var showOffBet by remember { mutableStateOf<BetRow?>(null) }
    var pendingSecurityGate by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun requireSecurityUnlock(title: String, action: () -> Unit) {
        if (securitySettings.lockEnabled) {
            pendingSecurityGate = title to action
        } else {
            action()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    WinPariTheme(darkTheme = darkTheme) {
        if (settings.maintenanceMode) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(settings.brandName, fontWeight = FontWeight.ExtraBold)
                    Text("Tovuti iko kwenye matengenezo mafupi. Tafadhali rudi baada ya muda mfupi.")
                }
            }
            return@WinPariTheme
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                WinPariTopHeader(
                    currentRoute = currentRoute,
                    walletTab = walletTabArg,
                    session = session,
                    wallet = wallet,
                    settings = settings,
                    lang = lang,
                    darkTheme = darkTheme,
                    unreadNotifications = unreadCount,
                    onOpenNotifications = { showNotifications = true },
                    onOpenVerifyBet = { showVerifyBetDialog = true },
                    onToggleTheme = { vm.setDarkTheme(!darkTheme) },
                    onToggleLang = { vm.setLang(if (lang == Lang.SW) Lang.EN else Lang.SW) },
                    onNavigate = { navigateTo(it) },
                    onNavigateAuth = { mode -> navigateTo("${Routes.AUTH}?mode=$mode") },
                    onBack = { navController.popBackStack() }
                )
            },
            bottomBar = {
                WinPariBottomBar(
                    currentRoute = currentRoute,
                    selectionCount = selections.size,
                    stripText = settings.stripText,
                    lang = lang,
                    onOpenMenu = {
                        leagueBrowserCallback = { _ -> navigateTo(Routes.UPCOMING) }
                    },
                    onOpenBetslip = { navigateTo(Routes.BETSLIP) },
                    onNavigate = { navigateTo(it) }
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            matchesState = matchesState,
                            selections = selections,
                            favoriteLeagues = favoriteLeagues,
                            settings = settings,
                            lang = lang,
                            onToggleOdd = { vm.toggleSelection(it) },
                            onToggleFavorite = { vm.toggleFavoriteLeague(it) },
                            onOpenLeagueBrowser = { cb -> leagueBrowserCallback = cb },
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(
                        route = "${Routes.UPCOMING}?sport={sport}",
                        arguments = listOf(navArgument("sport") { type = NavType.StringType; defaultValue = "football" })
                    ) { entry ->
                        val sport = entry.arguments?.getString("sport") ?: "football"
                        UpcomingScreen(
                            initialSport = sport,
                            matchesState = matchesState,
                            selections = selections,
                            favoriteLeagues = favoriteLeagues,
                            settings = settings,
                            lang = lang,
                            moviOddsSyncing = moviOddsSyncing || fanlineSyncing,
                            onSyncMoviOdds = { vm.syncAllLiveFeeds(manual = true) },
                            onToggleOdd = { vm.toggleSelection(it) },
                            onToggleFavorite = { vm.toggleFavoriteLeague(it) },
                            onOpenLeagueBrowser = { cb -> leagueBrowserCallback = cb },
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(Routes.LIVE) {
                        LiveScreen(
                            matchesState = matchesState,
                            selections = selections,
                            favoriteLeagues = favoriteLeagues,
                            settings = settings,
                            lang = lang,
                            moviOddsSyncing = moviOddsSyncing || fanlineSyncing,
                            onSyncMoviOdds = { vm.syncAllLiveFeeds(manual = true) },
                            onToggleOdd = { vm.toggleSelection(it) },
                            onToggleFavorite = { vm.toggleFavoriteLeague(it) },
                            onOpenLeagueBrowser = { cb -> leagueBrowserCallback = cb },
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            matchesState = matchesState,
                            selections = selections,
                            onToggleOdd = { vm.toggleSelection(it) }
                        )
                    }

                    composable(Routes.SCORES) {
                        SportScoreScreen(
                            repo = vm.repo,
                            settings = settings,
                            lang = lang,
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(Routes.BETSLIP) {
                        BetSlipScreen(
                            selections = selections,
                            stakeInput = slipStake,
                            acceptOdds = acceptOdds,
                            session = session,
                            wallet = wallet,
                            settings = settings,
                            savedSlips = savedSlips,
                            freeBetVouchers = freeBetVouchers,
                            quickStakes = quickStakes,
                            onSaveQuickStakes = { vm.saveQuickStakes(it) },
                            onStakeChange = { vm.setSlipStake(it) },
                            onAcceptOddsChange = { vm.setAcceptOdds(it) },
                            onRemoveSelection = { vm.removeSelection(it) },
                            onClearSelections = { vm.clearSelections() },
                            onLoadCode = { vm.loadBookingCode(it) },
                            onCreateCode = { vm.createBookingCode(it) },
                            onPlaceBet = { stakeArg, sysK, voucherId -> vm.placeBet(stakeArg, sysK, voucherId) },
                            onOpenVerifyBet = { showVerifyBetDialog = true },
                            onShowToast = { vm.showToast(it) },
                            onNavigate = { navigateTo(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.AVIATOR) {
                        AviatorScreen(
                            repo = vm.repo,
                            session = session,
                            wallet = wallet,
                            settings = settings,
                            aviatorPanelMap = aviatorPanelMap,
                            liveFeed = liveCasinoFeed,
                            soundEnabled = casinoSoundEnabled,
                            onToggleSound = { vm.setCasinoSoundEnabled(it) },
                            onSavePanel = { id, panel -> vm.saveAviatorPanel(id, panel) },
                            onRefreshWallet = { vm.refreshWallet() },
                            onShowToast = { vm.showToast(it) },
                            onNavigate = { navigateTo(it) },
                            onBackToCasino = { navigateTo(Routes.CASINO) }
                        )
                    }

                    composable(Routes.CASINO) {
                        CasinoScreen(
                            repo = vm.repo,
                            session = session,
                            casinoPlays = casinoPlays,
                            liveFeed = liveCasinoFeed,
                            currency = wallet?.currency ?: settings.currency,
                            settings = settings,
                            lang = lang,
                            soundEnabled = casinoSoundEnabled,
                            onToggleSound = { vm.setCasinoSoundEnabled(it) },
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(
                        route = "${Routes.CASINO_PLAY}/{gameId}",
                        arguments = listOf(navArgument("gameId") { type = NavType.StringType })
                    ) { entry ->
                        val gameId = entry.arguments?.getString("gameId") ?: "cg-golden7"
                        CasinoPlayScreen(
                            gameId = gameId,
                            repo = vm.repo,
                            session = session,
                            wallet = wallet,
                            plays = casinoPlays,
                            liveFeed = liveCasinoFeed,
                            lang = lang,
                            soundEnabled = casinoSoundEnabled,
                            onToggleSound = { vm.setCasinoSoundEnabled(it) },
                            onSpinSlots = { gid, stake -> vm.playSlotsGame(gid, stake) },
                            onSpinRoulette = { bets -> vm.playRouletteGame(bets) },
                            onSpinWheel = { stake, mode -> vm.playWheelGame(stake, mode) },
                            onBlackjackActive = { vm.blackjackActive() },
                            onBlackjackStart = { stake -> vm.blackjackStart(stake) },
                            onBlackjackHit = { rid -> vm.blackjackHit(rid) },
                            onBlackjackStand = { rid -> vm.blackjackStand(rid) },
                            onBlackjackDouble = { rid -> vm.blackjackDouble(rid) },
                            onRefreshWallet = { vm.refreshWallet() },
                            onShowToast = { vm.showToast(it) },
                            onNavigate = { navigateTo(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.VIRTUALS) {
                        VirtualsScreen(
                            state = virtualState,
                            session = session,
                            wallet = wallet,
                            myVirtualBets = virtualBets,
                            lang = lang,
                            onSimulateNow = { vm.simulateVirtualNow() },
                            onPlaceVirtualBet = { fx, pick, odds, st ->
                                vm.placeVirtualBet(fx, pick, odds, st)
                            },
                            onNavigate = { navigateTo(it) }
                        )
                    }

                    composable(Routes.PROMOTIONS) {
                        PromotionsScreen(
                            repo = vm.repo,
                            session = session,
                            settings = settings,
                            lang = lang,
                            onRefreshWallet = { vm.refreshWallet() },
                            onShowToast = { vm.showToast(it) },
                            onNavigate = { navigateTo(it) },
                            onSetLang = { vm.setLang(it) }
                        )
                    }

                    composable(
                        route = "${Routes.AUTH}?mode={mode}&promo={promo}",
                        arguments = listOf(
                            navArgument("mode") { type = NavType.StringType; defaultValue = "login" },
                            navArgument("promo") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        AuthScreen(
                            initialMode = entry.arguments?.getString("mode") ?: "login",
                            initialPromo = entry.arguments?.getString("promo") ?: "",
                            onSignIn = { phone, pin, c -> vm.signIn(phone, pin, c) },
                            onSignUp = { phone, pin, cPin, promo, age, c -> vm.signUp(phone, pin, cPin, promo, age, c) },
                            onSuccess = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = "${Routes.WALLET}?tab={tab}",
                        arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "deposit" })
                    ) { entry ->
                        WalletScreen(
                            initialTab = entry.arguments?.getString("tab") ?: "deposit",
                            repo = vm.repo,
                            session = session,
                            wallet = wallet,
                            limits = limits,
                            settings = settings,
                            lang = lang,
                            responsibleLimits = responsibleLimits,
                            onRequireSecurityUnlock = ::requireSecurityUnlock,
                            onRefreshWallet = { vm.refreshWallet() },
                            onShowToast = { vm.showToast(it) },
                            onNavigate = { navigateTo(it) }
                        )
                    }

                    composable(Routes.MY_BETS) {
                        val matchesList = (matchesState as? LoadState.Success)?.data ?: emptyList()
                        MyBetsScreen(
                            bets = myBets,
                            matches = matchesList,
                            session = session,
                            lang = lang,
                            onCashoutBet = { vm.cashoutBet(it) },
                            onRebet = { vm.rebetFromTicket(it) },
                            onShowOff = { showOffBet = it },
                            onShowToast = { vm.showToast(it) },
                            onRequireSecurityUnlock = ::requireSecurityUnlock,
                            onOpenBet = { betId -> navigateTo("${Routes.BET_DETAIL}/$betId") },
                            onNavigate = { navigateTo(it) }
                        )
                    }

                    composable(
                        route = "${Routes.BET_DETAIL}/{betId}",
                        arguments = listOf(navArgument("betId") { type = NavType.StringType })
                    ) { entry ->
                        val betId = entry.arguments?.getString("betId") ?: ""
                        val matchesList = (matchesState as? LoadState.Success)?.data ?: emptyList()
                        BetDetailScreen(
                            betId = betId,
                            bets = myBets,
                            matches = matchesList,
                            repo = vm.repo,
                            session = session,
                            onCashoutBet = { vm.cashoutBet(it) },
                            onRebet = { vm.rebetFromTicket(it) },
                            onShowOff = { showOffBet = it },
                            onRequireSecurityUnlock = ::requireSecurityUnlock,
                            onNavigate = { navigateTo(it) },
                            onShowToast = { vm.showToast(it) }
                        )
                    }

                    composable(Routes.ACCOUNT) {
                        AccountScreen(
                            session = session,
                            wallet = wallet,
                            settings = settings,
                            agentDashboard = agentDashboard,
                            kycInfo = kycInfo,
                            securitySettings = securitySettings,
                            responsibleLimits = responsibleLimits,
                            lang = lang,
                            darkTheme = darkTheme,
                            casinoSoundEnabled = casinoSoundEnabled,
                            onSetLang = { vm.setLang(it) },
                            onSetDarkTheme = { vm.setDarkTheme(it) },
                            onSetCasinoSoundEnabled = { vm.setCasinoSoundEnabled(it) },
                            onUpdateSecuritySettings = { vm.updateSecuritySettings(it) },
                            onUpdateResponsibleLimits = { vm.updateResponsibleLimits(it) },
                            onRequireSecurityUnlock = ::requireSecurityUnlock,
                            onSignOut = { vm.signOut() },
                            onNavigate = { navigateTo(it) }
                        )
                    }

                    composable(Routes.HELP) {
                        HelpScreen(settings = settings, lang = lang)
                    }

                    composable(Routes.AGENT) {
                        AgentScreen(
                            agent = agentDashboard,
                            session = session,
                            onShowToast = { vm.showToast(it) }
                        )
                    }

                    composable(Routes.KYC) {
                        KycScreen(
                            kycInfo = kycInfo,
                            onSubmitKyc = { docType, docNum, front, back -> vm.submitKyc(docType, docNum, front, back) },
                            onShowToast = { vm.showToast(it) },
                            onBackToAccount = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ADMIN) {
                        AdminScreen(
                            repo = vm.repo,
                            session = session,
                            settings = settings,
                            matchesState = matchesState,
                            leaguesState = leaguesState,
                            moviOddsSyncing = moviOddsSyncing,
                            fanlineSyncing = fanlineSyncing,
                            onSyncMoviOdds = { vm.syncMoviOdds(manual = true) },
                            onSyncFanline = { vm.syncFanlineWire(manual = true) },
                            onSyncSportScore = { vm.syncSportScore(manual = true) },
                            onRefreshSettings = { vm.refreshSettings() },
                            onRefreshMatches = { vm.refreshMatches() },
                            onRefreshWallet = { vm.refreshWallet() },
                            onShowToast = { vm.showToast(it) }
                        )
                    }
                }
            }
        }

        leagueBrowserCallback?.let { cb ->
            LeagueBrowserDialog(
                leaguesState = leaguesState,
                matchesState = matchesState,
                onSelectLeague = { league ->
                    cb(league)
                    leagueBrowserCallback = null
                },
                onDismiss = { leagueBrowserCallback = null }
            )
        }

        NotificationsDialog(
            visible = showNotifications,
            notifications = notifications,
            lang = lang,
            onMarkRead = { vm.markNotificationRead(it) },
            onMarkAllRead = { vm.markAllNotificationsRead() },
            onSelectRoute = { routeTarget ->
                val resolved = when {
                    routeTarget == "wallet" -> "${Routes.WALLET}?tab=history"
                    routeTarget == "kyc" -> Routes.KYC
                    routeTarget.startsWith("bet/") -> "${Routes.BET_DETAIL}/${routeTarget.removePrefix("bet/")}"
                    else -> routeTarget
                }
                navigateTo(resolved)
            },
            onDismiss = { showNotifications = false }
        )

        val gate = pendingSecurityGate
        SecurityGateDialog(
            visible = gate != null,
            lang = lang,
            securitySettings = securitySettings,
            activity = activity,
            title = gate?.first ?: "",
            onUnlocked = {
                val action = gate?.second
                pendingSecurityGate = null
                action?.invoke()
            },
            onDismiss = { pendingSecurityGate = null }
        )

        VerifyBetDialog(
            visible = showVerifyBetDialog,
            onVerifyCode = { code -> vm.verifyBetByCode(code) },
            onCopyCode = { code ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Verification Code", code))
                vm.showToast("Verification code copied: $code")
            },
            onDismiss = { showVerifyBetDialog = false }
        )

        ShowOffWinDialog(
            bet = showOffBet,
            onCopyCode = { code ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Verification Code", code))
                vm.showToast("Verification code copied: $code")
            },
            onDownloadPng = { bet ->
                val vCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}${bet.betCode ?: bet.id.take(8)}" }
                val qr = QrCodeHelper.generateQrBitmap("WINPARI:VERIFY:$vCode", 360)
                val ok = TicketReceiptShareHelper.downloadReceiptPng(context, bet, qr)
                vm.showToast(if (ok) "Picha ya ushindi imehifadhiwa (Pictures/WinPari)!" else "Imeshindikana kuhifadhi picha")
            },
            onShareSocial = { bet ->
                val vCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}${bet.betCode ?: bet.id.take(8)}" }
                val qr = QrCodeHelper.generateQrBitmap("WINPARI:VERIFY:$vCode", 360)
                val ok = TicketReceiptShareHelper.shareBetReceiptImage(context, bet, qr)
                if (!ok) vm.showToast("Imeshindikana kushare picha ya tiketi")
            },
            onDismiss = { showOffBet = null }
        )
    }
}
