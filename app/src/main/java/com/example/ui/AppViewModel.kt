package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PrefsStore
import com.example.data.WinPariRepository
import com.example.data.local.WinPariDatabase
import com.example.domain.AgentDashboard
import com.example.domain.AppNotification
import com.example.domain.AuthSession
import com.example.domain.BetRow
import com.example.domain.BlackjackState
import com.example.domain.CasinoPlayRecord
import com.example.domain.CountryCode
import com.example.domain.CountryLimits
import com.example.domain.FreeBetVoucher
import com.example.domain.KycInfo
import com.example.domain.Lang
import com.example.domain.League
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MatchRow
import com.example.domain.ResponsibleLimits
import com.example.domain.RouletteChipBet
import com.example.domain.RouletteSpinResult
import com.example.domain.SavedSlip
import com.example.domain.SecuritySettings
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.domain.SlotSpinResult
import com.example.domain.StringsDict
import com.example.domain.VerifiedBetSlip
import com.example.domain.VirtualBetRecord
import com.example.domain.VirtualFixture
import com.example.domain.VirtualLeagueState
import com.example.domain.WalletInfo
import com.example.domain.WheelSpinResult
import com.example.ui.audio.CasinoSoundEngine
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PrefsStore(application.applicationContext)
    val repo = WinPariRepository(WinPariDatabase.getInstance(application.applicationContext), prefs)

    val lang: StateFlow<Lang> = prefs.lang.stateIn(viewModelScope, SharingStarted.Eagerly, Lang.SW)
    val darkTheme: StateFlow<Boolean> = prefs.darkTheme.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val casinoSoundEnabled: StateFlow<Boolean> = prefs.casinoSoundEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val authSession: StateFlow<AuthSession?> = prefs.authSession.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val selections: StateFlow<List<Selection>> = prefs.selections.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val slipStake: StateFlow<String> = prefs.stake.stateIn(viewModelScope, SharingStarted.Eagerly, "1000")
    val acceptOdds: StateFlow<Boolean> = prefs.acceptOdds.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val favoriteLeagues: StateFlow<Set<String>> = prefs.favoriteLeagues.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val aviatorPanelMap: StateFlow<Map<String, Int>> = prefs.aviatorPanelMap.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val quickStakes: StateFlow<List<Int>> = prefs.quickStakes.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        listOf(500, 1000, 5000, 10000)
    )
    val securitySettings: StateFlow<SecuritySettings> = prefs.securitySettings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SecuritySettings()
    )

    private val _settings = MutableStateFlow(SiteSettings())
    val settings: StateFlow<SiteSettings> = _settings.asStateFlow()

    private val _matches = MutableStateFlow<LoadState<List<MatchRow>>>(LoadState.Loading)
    val matches: StateFlow<LoadState<List<MatchRow>>> = _matches.asStateFlow()

    private val _moviOddsSyncing = MutableStateFlow(false)
    val moviOddsSyncing: StateFlow<Boolean> = _moviOddsSyncing.asStateFlow()

    private val _fanlineSyncing = MutableStateFlow(false)
    val fanlineSyncing: StateFlow<Boolean> = _fanlineSyncing.asStateFlow()

    private val _leagues = MutableStateFlow<LoadState<List<League>>>(LoadState.Loading)
    val leagues: StateFlow<LoadState<List<League>>> = _leagues.asStateFlow()

    private val _wallet = MutableStateFlow<WalletInfo?>(null)
    val wallet: StateFlow<WalletInfo?> = _wallet.asStateFlow()

    private val _limits = MutableStateFlow<CountryLimits?>(null)
    val limits: StateFlow<CountryLimits?> = _limits.asStateFlow()

    private val _myBets = MutableStateFlow<List<BetRow>>(emptyList())
    val myBets: StateFlow<List<BetRow>> = _myBets.asStateFlow()

    private val _responsibleLimits = MutableStateFlow(ResponsibleLimits())
    val responsibleLimits: StateFlow<ResponsibleLimits> = _responsibleLimits.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    val unreadNotificationCount: StateFlow<Int> = _notifications
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _agentDashboard = MutableStateFlow<AgentDashboard?>(null)
    val agentDashboard: StateFlow<AgentDashboard?> = _agentDashboard.asStateFlow()

    private val _kycInfo = MutableStateFlow(KycInfo())
    val kycInfo: StateFlow<KycInfo> = _kycInfo.asStateFlow()

    private val _savedSlips = MutableStateFlow<List<SavedSlip>>(emptyList())
    val savedSlips: StateFlow<List<SavedSlip>> = _savedSlips.asStateFlow()

    private val _freeBetVouchers = MutableStateFlow<List<FreeBetVoucher>>(emptyList())
    val freeBetVouchers: StateFlow<List<FreeBetVoucher>> = _freeBetVouchers.asStateFlow()

    private val _casinoPlays = MutableStateFlow<List<CasinoPlayRecord>>(emptyList())
    val casinoPlays: StateFlow<List<CasinoPlayRecord>> = _casinoPlays.asStateFlow()

    val liveCasinoFeed: StateFlow<List<LiveCasinoFeedRow>> = repo.observeLiveCasinoFeed()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _virtualBets = MutableStateFlow<List<VirtualBetRecord>>(emptyList())
    val virtualBets: StateFlow<List<VirtualBetRecord>> = _virtualBets.asStateFlow()

    private val _virtualState = MutableStateFlow(buildInitialVirtualRound(1))
    val virtualState: StateFlow<VirtualLeagueState> = _virtualState.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast = _toast.asSharedFlow()

    private var currentRequestId: String = UUID.randomUUID().toString()
    private val seenNotificationIds = mutableSetOf<String>()
    private var initialNotificationsLoaded = false

    init {
        refreshSettings()
        refreshLeagueCatalogue()
        startLiveObserversAndTicker()
        syncAllLiveFeeds(manual = false)

        viewModelScope.launch {
            casinoSoundEnabled.collectLatest { enabled ->
                CasinoSoundEngine.setEnabled(enabled)
            }
        }

        viewModelScope.launch {
            authSession.collectLatest { session ->
                seenNotificationIds.clear()
                initialNotificationsLoaded = false
                if (session != null) {
                    refreshUserState(session)
                    launch {
                        repo.observeWallet(session.userId).collectLatest { w ->
                            _wallet.value = w
                        }
                    }
                    launch {
                        repo.observeMyBets(session.userId).collectLatest { bets ->
                            _myBets.value = bets
                        }
                    }
                    launch {
                        repo.observeResponsibleLimits(session.userId).collectLatest { rl ->
                            _responsibleLimits.value = rl
                        }
                    }
                    launch {
                        repo.observeFreeBetVouchers(session.userId).collectLatest { v ->
                            _freeBetVouchers.value = v
                        }
                    }
                    launch {
                        repo.observeCasinoPlays(session.userId).collectLatest { p ->
                            _casinoPlays.value = p
                        }
                    }
                    launch {
                        repo.observeVirtualBets(session.userId).collectLatest { vb ->
                            _virtualBets.value = vb
                        }
                    }
                    launch {
                        repo.observeNotifications(session.userId).collectLatest { list ->
                            _notifications.value = list
                            if (!initialNotificationsLoaded) {
                                seenNotificationIds.addAll(list.map { it.id })
                                initialNotificationsLoaded = true
                            } else {
                                val newestUnread = list.firstOrNull { !it.read && it.id !in seenNotificationIds }
                                seenNotificationIds.addAll(list.map { it.id })
                                if (newestUnread != null) {
                                    showToast("${newestUnread.title}: ${newestUnread.message}")
                                }
                            }
                        }
                    }
                    while (true) {
                        delay(10_000)
                        refreshWalletAndLimits(session)
                    }
                } else {
                    _wallet.value = null
                    _limits.value = null
                    _myBets.value = emptyList()
                    _responsibleLimits.value = ResponsibleLimits()
                    _notifications.value = emptyList()
                    _freeBetVouchers.value = emptyList()
                    _casinoPlays.value = emptyList()
                    _virtualBets.value = emptyList()
                    _agentDashboard.value = null
                    _kycInfo.value = KycInfo()
                    _savedSlips.value = emptyList()
                }
            }
        }
    }

    fun t(key: String): String = StringsDict.t(key, lang.value)

    fun showToast(message: String) {
        _toast.tryEmit(message)
    }

    fun setLang(newLang: Lang) {
        viewModelScope.launch { prefs.setLang(newLang) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(dark) }
    }

    fun setCasinoSoundEnabled(enabled: Boolean) {
        CasinoSoundEngine.setEnabled(enabled)
        if (enabled) CasinoSoundEngine.playTap()
        viewModelScope.launch { prefs.setCasinoSoundEnabled(enabled) }
    }

    fun saveQuickStakes(values: List<Int>) {
        viewModelScope.launch {
            prefs.setQuickStakes(values)
            showToast(if (lang.value == Lang.SW) "Viasi vya haraka vimehifadhiwa" else "Quick stakes updated")
        }
    }

    fun updateSecuritySettings(settings: SecuritySettings) {
        viewModelScope.launch {
            prefs.setSecuritySettings(settings)
            showToast(if (lang.value == Lang.SW) "Mipangilio ya usalama imehifadhiwa" else "Security lock settings saved")
        }
    }

    fun toggleFavoriteLeague(leagueId: String) {
        viewModelScope.launch { prefs.toggleFavoriteLeague(leagueId) }
    }

    fun toggleSelection(selection: Selection) {
        viewModelScope.launch {
            val cur = selections.value
            val next = if (cur.any { it.oddId == selection.oddId }) {
                cur.filterNot { it.oddId == selection.oddId }
            } else {
                // Bet Builder: allow multiple picks from different markets of the SAME match,
                // replacing only an existing pick inside the same (matchId, marketName)
                (cur.filterNot { it.matchId == selection.matchId && it.marketName == selection.marketName } + selection).take(20)
            }
            prefs.saveSelections(next)
        }
    }

    fun removeSelection(oddId: String) {
        viewModelScope.launch {
            prefs.saveSelections(selections.value.filterNot { it.oddId == oddId })
        }
    }

    fun clearSelections() {
        viewModelScope.launch { prefs.saveSelections(emptyList()) }
    }

    fun setSlipStake(stake: String) {
        viewModelScope.launch { prefs.setStake(stake) }
    }

    fun setAcceptOdds(accept: Boolean) {
        viewModelScope.launch { prefs.setAcceptOdds(accept) }
    }

    fun refreshSettings() {
        viewModelScope.launch {
            runCatching { repo.fetchSiteSettings() }
                .onSuccess { _settings.value = it }
        }
    }

    fun refreshLeagueCatalogue() {
        viewModelScope.launch {
            runCatching { repo.fetchLeagueCatalogue() }
                .onSuccess { _leagues.value = LoadState.Success(it) }
                .onFailure { _leagues.value = LoadState.Error(it.message ?: "Failed to load leagues") }
        }
    }

    fun refreshMatches() {
        viewModelScope.launch {
            runCatching { repo.fetchMatches() }
                .onSuccess { _matches.value = LoadState.Success(it) }
                .onFailure {
                    if (_matches.value !is LoadState.Success) {
                        _matches.value = LoadState.Error(it.message ?: "Imeshindikana kupakia mechi")
                    }
                }
        }
    }

    private fun startLiveObserversAndTicker() {
        viewModelScope.launch {
            repo.observeMatches().collectLatest { list ->
                _matches.value = LoadState.Success(list)
                // Keep active betslip prices synced in real time if user turns on acceptOdds
                val cur = selections.value
                if (cur.isNotEmpty()) {
                    val oddMap = list.flatMap { it.markets }.flatMap { it.odds }.associateBy { it.id }
                    var changed = false
                    val synced = cur.map { sel ->
                        val latest = oddMap[sel.oddId]?.price
                        if (latest != null && kotlin.math.abs(latest - sel.price) > 0.001) {
                            changed = true
                            sel.copy(price = latest)
                        } else sel
                    }
                    if (changed && acceptOdds.value) {
                        prefs.saveSelections(synced)
                    }
                }
            }
        }

        // Live simulated sportsbook ticker for real-time odds drift, match minutes/stats, and auto-settlement
        viewModelScope.launch {
            while (true) {
                delay(4_500)
                runCatching { repo.tickLiveMatchesAndSettle() }
            }
        }

        // Periodic live & upcoming odds refresh (MoviOdds + FanLine Wire every 60s)
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                syncAllLiveFeeds(manual = false)
            }
        }

        // Virtual Football League 1-second loop
        viewModelScope.launch {
            while (true) {
                delay(1_000)
                tickVirtualLeague()
            }
        }
    }

    fun syncAllLiveFeeds(manual: Boolean = true) {
        if (_moviOddsSyncing.value || _fanlineSyncing.value) return
        viewModelScope.launch {
            _moviOddsSyncing.value = true
            _fanlineSyncing.value = true
            var totalLive = 0
            var totalUpcoming = 0
            var anyMatches = false
            val errors = mutableListOf<String>()

            try {
                runCatching { repo.syncMoviOddsMatches() }
                    .onSuccess { res ->
                        totalLive += res.liveCount
                        totalUpcoming += res.upcomingCount
                        if (res.matches.isNotEmpty()) anyMatches = true
                    }
                    .onFailure { errors.add("MoviOdds: ${it.message ?: "error"}") }

                runCatching { repo.syncFanlineWireMatches() }
                    .onSuccess { res ->
                        totalLive += res.liveCount
                        totalUpcoming += res.upcomingCount
                        if (res.matches.isNotEmpty()) anyMatches = true
                    }
                    .onFailure { errors.add("FanLine: ${it.message ?: "error"}") }

                runCatching { repo.syncSportScoreUpdates() }

                if (anyMatches) {
                    refreshLeagueCatalogue()
                }
                if (manual) {
                    val msg = when {
                        anyMatches && errors.isNotEmpty() -> {
                            val prefix = if (lang.value == Lang.SW) {
                                "Zimesasishwa: $totalLive Live, $totalUpcoming Zijazo"
                            } else {
                                "Synced: $totalLive live, $totalUpcoming upcoming"
                            }
                            "$prefix · ${errors.joinToString("; ")}"
                        }
                        anyMatches || errors.isEmpty() -> {
                            if (lang.value == Lang.SW) {
                                "Odds zimesasishwa: mechi $totalLive Live, $totalUpcoming Zijazo"
                            } else {
                                "Odds synced: $totalLive live, $totalUpcoming upcoming"
                            }
                        }
                        else -> errors.joinToString(" | ")
                    }
                    showToast(msg)
                }
            } finally {
                _moviOddsSyncing.value = false
                _fanlineSyncing.value = false
            }
        }
    }

    fun syncSportScore(manual: Boolean = true) {
        viewModelScope.launch {
            runCatching { repo.syncSportScoreUpdates() }
                .onSuccess { count ->
                    if (manual) {
                        val msg = if (lang.value == Lang.SW) {
                            "SportScore imesasisha matokeo ya mechi $count"
                        } else {
                            "SportScore updated $count fixture score(s)"
                        }
                        showToast(msg)
                    }
                }
                .onFailure { e ->
                    if (manual) {
                        showToast(e.message ?: "SportScore sync failed")
                    }
                }
        }
    }

    fun syncMoviOdds(manual: Boolean = true) {
        if (_moviOddsSyncing.value) return
        viewModelScope.launch {
            _moviOddsSyncing.value = true
            try {
                val res = repo.syncMoviOddsMatches()
                if (res.matches.isNotEmpty()) {
                    refreshLeagueCatalogue()
                }
                if (manual) {
                    val msg = if (lang.value == Lang.SW) {
                        "MoviOdds imesasishwa: mechi ${res.liveCount} Live, ${res.upcomingCount} Zijazo"
                    } else {
                        "MoviOdds synced: ${res.liveCount} live, ${res.upcomingCount} upcoming"
                    }
                    showToast(msg)
                }
            } catch (e: Exception) {
                if (manual) {
                    val err = e.message ?: "MoviOdds sync failed"
                    showToast(if (lang.value == Lang.SW) "Hitilafu ya MoviOdds: $err" else "MoviOdds error: $err")
                }
            } finally {
                _moviOddsSyncing.value = false
            }
        }
    }

    fun syncFanlineWire(manual: Boolean = true) {
        if (_fanlineSyncing.value) return
        viewModelScope.launch {
            _fanlineSyncing.value = true
            try {
                val res = repo.syncFanlineWireMatches()
                if (res.matches.isNotEmpty()) {
                    refreshLeagueCatalogue()
                }
                if (manual) {
                    val modeTag = if (res.usedApiKey) "Full Board" else "Public Feed"
                    val msg = if (lang.value == Lang.SW) {
                        "FanLine Wire ($modeTag): mechi ${res.liveCount} Live, ${res.upcomingCount} Zijazo"
                    } else {
                        "FanLine Wire ($modeTag): ${res.liveCount} live, ${res.upcomingCount} upcoming"
                    }
                    showToast(msg)
                }
            } catch (e: Exception) {
                if (manual) {
                    val err = e.message ?: "FanLine Wire sync failed"
                    showToast(if (lang.value == Lang.SW) "Hitilafu ya FanLine: $err" else "FanLine error: $err")
                }
            } finally {
                _fanlineSyncing.value = false
            }
        }
    }

    private suspend fun tickVirtualLeague() {
        val cur = _virtualState.value
        when (cur.phase) {
            "open" -> {
                if (cur.secondsLeft > 1) {
                    _virtualState.value = cur.copy(secondsLeft = cur.secondsLeft - 1)
                } else {
                    _virtualState.value = cur.copy(phase = "live", secondsLeft = 18, liveMinute = 5)
                }
            }
            "live" -> {
                if (cur.secondsLeft > 1) {
                    val nextMin = (cur.liveMinute + 5).coerceAtMost(90)
                    val updated = cur.fixtures.map { fx ->
                        var h = fx.homeScore
                        var a = fx.awayScore
                        if (Random.nextInt(100) < 16) {
                            if (Random.nextInt(100) < 55) h += 1 else a += 1
                        }
                        fx.copy(homeScore = h, awayScore = a)
                    }
                    _virtualState.value = cur.copy(
                        secondsLeft = cur.secondsLeft - 1,
                        liveMinute = nextMin,
                        fixtures = updated
                    )
                } else {
                    val finished = cur.copy(phase = "finished", secondsLeft = 8, liveMinute = 90)
                    _virtualState.value = finished
                    runCatching { repo.settleVirtualRound(finished.roundNumber, finished.fixtures) }
                }
            }
            else -> {
                if (cur.secondsLeft > 1) {
                    _virtualState.value = cur.copy(secondsLeft = cur.secondsLeft - 1)
                } else {
                    _virtualState.value = buildInitialVirtualRound(cur.roundNumber + 1)
                }
            }
        }
    }

    fun simulateVirtualNow() {
        val cur = _virtualState.value
        if (cur.phase == "open") {
            _virtualState.value = cur.copy(phase = "live", secondsLeft = 10, liveMinute = 15)
        } else if (cur.phase == "live") {
            viewModelScope.launch {
                val finalFixtures = cur.fixtures.map { fx ->
                    fx.copy(
                        homeScore = fx.homeScore + Random.nextInt(0, 2),
                        awayScore = fx.awayScore + Random.nextInt(0, 2)
                    )
                }
                val finished = cur.copy(phase = "finished", secondsLeft = 6, liveMinute = 90, fixtures = finalFixtures)
                _virtualState.value = finished
                runCatching { repo.settleVirtualRound(finished.roundNumber, finished.fixtures) }
            }
        }
    }

    private fun buildInitialVirtualRound(roundNumber: Int): VirtualLeagueState {
        val teams = listOf(
            "V-Simba", "V-Yanga", "V-Azam", "V-Arsenal",
            "V-Man City", "V-Liverpool", "V-Real Madrid", "V-Bayern"
        ).shuffled()
        val fixtures = teams.chunked(2).mapIndexed { idx, pair ->
            val p1 = ((1.55 + Random.nextDouble() * 1.45) * 100.0).roundToLong() / 100.0
            val px = ((2.90 + Random.nextDouble() * 0.70) * 100.0).roundToLong() / 100.0
            val p2 = ((1.85 + Random.nextDouble() * 1.95) * 100.0).roundToLong() / 100.0
            val ov = ((1.65 + Random.nextDouble() * 0.45) * 100.0).roundToLong() / 100.0
            val un = ((1.75 + Random.nextDouble() * 0.45) * 100.0).roundToLong() / 100.0
            VirtualFixture(
                id = "vr-${roundNumber}-$idx",
                roundNumber = roundNumber,
                homeName = pair[0],
                awayName = pair[1],
                homeScore = 0,
                awayScore = 0,
                oddHome = p1,
                oddDraw = px,
                oddAway = p2,
                oddOver25 = ov,
                oddUnder25 = un
            )
        }
        return VirtualLeagueState(
            roundNumber = roundNumber,
            phase = "open",
            secondsLeft = 35,
            liveMinute = 0,
            fixtures = fixtures
        )
    }

    private suspend fun refreshUserState(session: AuthSession) {
        refreshWalletAndLimits(session)
        runCatching { repo.fetchSavedSlips(session) }.onSuccess { _savedSlips.value = it }
        runCatching { repo.fetchAgentDashboard(session) }.onSuccess { _agentDashboard.value = it }
        runCatching { repo.fetchKycStatus(session) }.onSuccess { _kycInfo.value = it }
        runCatching { repo.fetchResponsibleLimits(session) }.onSuccess { _responsibleLimits.value = it }
    }

    fun refreshWallet() {
        val session = authSession.value ?: return
        viewModelScope.launch { refreshWalletAndLimits(session) }
    }

    private suspend fun refreshWalletAndLimits(session: AuthSession) {
        runCatching { repo.fetchWallet(session) }.onSuccess { _wallet.value = it }
        runCatching { repo.fetchMyLimits(session) }.onSuccess { _limits.value = it }
        runCatching { repo.fetchKycStatus(session) }.onSuccess { _kycInfo.value = it }
    }

    suspend fun loadBookingCode(code: String): Boolean {
        return try {
            val loaded = repo.loadBookingCode(code)
            if (loaded.isEmpty()) {
                showToast("Code haipo au mechi zake zimeshaanza/kuisha")
                false
            } else {
                prefs.saveSelections(loaded.take(20))
                showToast("Betslip ${code.uppercase()} imerejeshwa")
                true
            }
        } catch (e: Exception) {
            showToast(e.message ?: "Code haipo")
            false
        }
    }

    suspend fun verifyBetByCode(code: String): VerifiedBetSlip? = repo.verifyBetByCode(code)

    suspend fun createBookingCode(save: Boolean): String? {
        val oddIds = selections.value.map { it.oddId }
        if (oddIds.isEmpty()) return null
        return try {
            val code = repo.createBookingCode(authSession.value, oddIds, save)
            if (save) {
                authSession.value?.let { s ->
                    runCatching { repo.fetchSavedSlips(s) }.onSuccess { _savedSlips.value = it }
                }
                showToast("Betslip imehifadhiwa: $code")
            }
            code
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kutengeneza code")
            null
        }
    }

    suspend fun placeBet(
        stakeOverride: Double? = null,
        systemK: Int? = null,
        freeBetVoucherId: String? = null
    ): Boolean {
        val session = authSession.value ?: return false
        val stakeVal = stakeOverride ?: (slipStake.value.toDoubleOrNull() ?: 0.0)
        val currentSelections = selections.value
        return try {
            repo.placeBet(session, currentSelections, stakeVal, acceptOdds.value, currentRequestId, systemK, freeBetVoucherId)
            currentRequestId = UUID.randomUUID().toString()
            prefs.saveSelections(emptyList())
            refreshWalletAndLimits(session)
            showToast(if (lang.value == Lang.SW) "Mkeka umewekwa! Kila la heri" else "Bet placed! Good luck")
            true
        } catch (e: Exception) {
            val msg = e.message ?: "Imeshindikana kuweka dau"
            if (msg.contains("ODDS_CHANGED")) {
                runCatching { repo.fetchLatestOdds(currentSelections.map { it.oddId }) }
                    .onSuccess { latest ->
                        val updated = currentSelections.map { sel ->
                            val newPrice = latest[sel.oddId]
                            if (newPrice != null) sel.copy(price = newPrice) else sel
                        }
                        prefs.saveSelections(updated)
                    }
                showToast("Odds zimebadilika. Kagua betslip yako kisha weka dau tena.")
            } else {
                showToast(msg)
            }
            false
        }
    }

    suspend fun placeVirtualBet(fixture: VirtualFixture, pickLabel: String, odds: Double, stake: Double): Boolean {
        val session = authSession.value ?: return false
        val state = _virtualState.value
        if (state.phase != "open") {
            showToast("Subiri mzunguko ujao kuanza")
            return false
        }
        return try {
            repo.placeVirtualBet(
                session = session,
                roundNumber = state.roundNumber,
                matchLabel = "${fixture.homeName} vs ${fixture.awayName}",
                pickLabel = pickLabel,
                odds = odds,
                stake = stake
            )
            refreshWalletAndLimits(session)
            showToast("Dau la Virtual limewekwa!")
            true
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana")
            false
        }
    }

    suspend fun playCasinoMiniGame(
        gameId: String,
        gameTitle: String,
        gameKind: String,
        stake: Double,
        multiplier: Double,
        outcomeSummary: String
    ): CasinoPlayRecord? {
        val session = authSession.value ?: return null
        return try {
            val rec = repo.playCasinoMiniGame(session, gameId, gameTitle, gameKind, stake, multiplier, outcomeSummary)
            refreshWalletAndLimits(session)
            rec
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kucheza")
            null
        }
    }

    suspend fun playSlotsGame(gameId: String, stake: Double): SlotSpinResult? {
        val session = authSession.value ?: return null
        return try {
            val res = repo.playSlotsGame(session, gameId, stake)
            refreshWalletAndLimits(session)
            res
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kucheza Slots")
            null
        }
    }

    suspend fun playRouletteGame(bets: List<RouletteChipBet>): RouletteSpinResult? {
        val session = authSession.value ?: return null
        return try {
            val res = repo.playRouletteGame(session, bets)
            refreshWalletAndLimits(session)
            res
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kucheza Roulette")
            null
        }
    }

    suspend fun playWheelGame(stake: Double, riskMode: String): WheelSpinResult? {
        val session = authSession.value ?: return null
        return try {
            val res = repo.playWheelGame(session, stake, riskMode)
            refreshWalletAndLimits(session)
            res
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kuzungusha Wheel")
            null
        }
    }

    suspend fun blackjackActive(): BlackjackState? {
        val session = authSession.value ?: return null
        return runCatching { repo.blackjackActive(session) }.getOrNull()
    }

    suspend fun blackjackStart(stake: Double): BlackjackState? {
        val session = authSession.value ?: return null
        return try {
            val st = repo.blackjackStart(session, stake)
            refreshWalletAndLimits(session)
            st
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kuanza Blackjack")
            null
        }
    }

    suspend fun blackjackHit(roundId: String): BlackjackState? {
        val session = authSession.value ?: return null
        return try {
            val st = repo.blackjackHit(session, roundId)
            refreshWalletAndLimits(session)
            st
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kuvuta karata")
            null
        }
    }

    suspend fun blackjackStand(roundId: String): BlackjackState? {
        val session = authSession.value ?: return null
        return try {
            val st = repo.blackjackStand(session, roundId)
            refreshWalletAndLimits(session)
            st
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kusimama")
            null
        }
    }

    suspend fun blackjackDouble(roundId: String): BlackjackState? {
        val session = authSession.value ?: return null
        return try {
            val st = repo.blackjackDouble(session, roundId)
            refreshWalletAndLimits(session)
            st
        } catch (e: Exception) {
            showToast(e.message ?: "Imeshindikana kufanya Double")
            null
        }
    }

    suspend fun cashoutBet(betId: String): Boolean {
        val session = authSession.value ?: return false
        return try {
            val amt = repo.cashoutBet(session, betId)
            refreshWalletAndLimits(session)
            showToast(if (lang.value == Lang.SW) "Cash Out: TZS ${amt.toLong()}" else "Cashed out: TZS ${amt.toLong()}")
            true
        } catch (e: Exception) {
            showToast(e.message ?: "Cash Out imeshindikana")
            false
        }
    }

    suspend fun rebetFromTicket(bet: BetRow): Boolean {
        val currentMatches = (matches.value as? LoadState.Success)?.data ?: emptyList()
        val oddsLookup = currentMatches
            .flatMap { m -> m.markets.flatMap { mk -> mk.odds.map { o -> Triple(m, mk, o) } } }
            .associateBy { it.third.id }

        val nextSelections = bet.legs.mapNotNull { leg ->
            val found = oddsLookup[leg.oddId]
            if (found != null) {
                val (m, mk, o) = found
                Selection(
                    oddId = o.id,
                    matchId = m.id,
                    matchLabel = "${m.home.name} vs ${m.away.name}",
                    marketName = mk.name,
                    label = o.label,
                    price = o.price
                )
            } else null
        }.take(20)

        if (nextSelections.isEmpty()) {
            showToast(if (lang.value == Lang.SW) "Mechi za tiketi hii hazipatikani tena" else "Fixtures on this ticket are no longer open")
            return false
        }
        prefs.saveSelections(nextSelections)
        prefs.setStake(bet.stake.toLong().toString())
        showToast(if (lang.value == Lang.SW) "Tiketi imewekwa upya kwenye Betslip" else "Selections loaded to Betslip")
        return true
    }

    fun updateResponsibleLimits(limits: ResponsibleLimits) {
        val session = authSession.value ?: return
        viewModelScope.launch {
            repo.updateResponsibleLimits(session, limits)
            _responsibleLimits.value = limits
            showToast(if (lang.value == Lang.SW) "Vikomo vyako vimehifadhiwa" else "Responsible limits saved")
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val session = authSession.value ?: return
        viewModelScope.launch { repo.markAllNotificationsRead(session) }
    }

    suspend fun signIn(phone: String, pin: String, country: CountryCode): Result<AuthSession> {
        return runCatching {
            val session = repo.signIn(phone, pin, country)
            showToast("Welcome back to WinPari")
            session
        }.onFailure {
            showToast(it.message ?: "Ingia imeshindikana")
        }
    }

    suspend fun signUp(
        phone: String,
        pin: String,
        confirmPin: String,
        promoCode: String,
        ageConfirmed: Boolean,
        country: CountryCode
    ): Result<AuthSession> {
        return runCatching {
            val session = repo.signUp(phone, pin, confirmPin, promoCode, ageConfirmed, country)
            showToast("Karibu WinPari!")
            session
        }.onFailure {
            showToast(it.message ?: "Usajili umeshindikana")
        }
    }

    fun signOut() {
        val session = authSession.value
        viewModelScope.launch {
            repo.signOut(session)
        }
    }

    fun saveAviatorPanel(roundId: String, panel: Int) {
        viewModelScope.launch { prefs.setAviatorPanel(roundId, panel) }
    }

    suspend fun submitKyc(
        docType: String,
        docNumber: String,
        frontUri: String,
        backUri: String?
    ): Boolean {
        val session = authSession.value ?: return false
        return runCatching {
            val updated = repo.submitKyc(session, docType, docNumber, frontUri, backUri)
            _kycInfo.value = updated
            showToast("Nyaraka za KYC zimehifadhiwa kwa ukaguzi.")
            true
        }.getOrElse {
            showToast(it.message ?: "Imeshindikana kutuma nyaraka za KYC")
            false
        }
    }
}
