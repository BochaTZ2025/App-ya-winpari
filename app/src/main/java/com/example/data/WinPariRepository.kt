package com.example.data

import com.example.data.local.LocalBackendEngine
import com.example.data.local.WinPariDatabase
import com.example.data.remote.FanlineSyncPayload
import com.example.data.remote.MoviOddsSyncPayload
import com.example.data.remote.SportScoreClient
import com.example.data.remote.SportScoreMatch
import com.example.data.remote.SportScoreMatchDetail
import com.example.data.remote.SportScoreStandingRow
import com.example.data.remote.SportScoreTopScorer
import com.example.domain.AdminKycRow
import com.example.domain.AdminOverview
import com.example.domain.AdminWithdrawalRow
import com.example.domain.AgentDashboard
import com.example.domain.AppNotification
import com.example.domain.AuthSession
import com.example.domain.AviatorRound
import com.example.domain.AviatorStatus
import com.example.domain.BetRow
import com.example.domain.BlackjackState
import com.example.domain.BonusCampaign
import com.example.domain.BonusProgress
import com.example.domain.CasinoGame
import com.example.domain.CasinoPlayRecord
import com.example.domain.CountryCode
import com.example.domain.CountryLimits
import com.example.domain.FreeBetVoucher
import com.example.domain.KycInfo
import com.example.domain.League
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.MatchRow
import com.example.domain.Promotion
import com.example.domain.ResponsibleLimits
import com.example.domain.RouletteChipBet
import com.example.domain.RouletteSpinResult
import com.example.domain.SavedSlip
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.domain.SlotSpinResult
import com.example.domain.StatementRow
import com.example.domain.VerifiedBetSlip
import com.example.domain.VirtualBetRecord
import com.example.domain.VirtualFixture
import com.example.domain.WalletInfo
import com.example.domain.WheelSpinResult
import kotlinx.coroutines.flow.Flow

class WinPariRepository(
    db: WinPariDatabase,
    val prefs: PrefsStore
) {
    private val engine = LocalBackendEngine(db)

    fun observeMatches(): Flow<List<MatchRow>> = engine.observeMatches()

    fun observeWallet(userId: String): Flow<WalletInfo?> = engine.observeWallet(userId)

    fun observeTransactions(userId: String): Flow<List<StatementRow>> = engine.observeTransactions(userId)

    fun observeMyBets(userId: String): Flow<List<BetRow>> = engine.observeMyBets(userId)

    fun observeResponsibleLimits(userId: String): Flow<ResponsibleLimits> =
        engine.observeResponsibleLimits(userId)

    fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        engine.observeNotifications(userId)

    fun observeFreeBetVouchers(userId: String): Flow<List<FreeBetVoucher>> =
        engine.observeFreeBetVouchers(userId)

    fun observeCasinoPlays(userId: String): Flow<List<CasinoPlayRecord>> =
        engine.observeCasinoPlays(userId)

    fun observeLiveCasinoFeed(): Flow<List<LiveCasinoFeedRow>> =
        engine.observeLiveCasinoFeed()

    fun observeVirtualBets(userId: String): Flow<List<VirtualBetRecord>> =
        engine.observeVirtualBets(userId)

    suspend fun tickLiveMatchesAndSettle() = engine.tickLiveMatchesAndSettle()

    suspend fun syncMoviOddsMatches(): MoviOddsSyncPayload = engine.syncMoviOddsMatches()

    suspend fun syncFanlineWireMatches(): FanlineSyncPayload = engine.syncFanlineWireMatches()

    suspend fun syncSportScoreUpdates(): Int = engine.syncSportScoreUpdates()

    suspend fun fetchSportScoreMatches(sport: String = "football", limit: Int = 50): List<SportScoreMatch> =
        SportScoreClient.fetchMatches(sport, limit)

    suspend fun fetchSportScoreMatchDetail(
        sport: String,
        id: String,
        slug: String,
        fallback: SportScoreMatch? = null
    ): SportScoreMatchDetail = SportScoreClient.fetchMatchDetail(sport, id, slug, fallback)

    suspend fun fetchSportScoreStandings(sport: String, slug: String): List<SportScoreStandingRow> =
        SportScoreClient.fetchStandings(sport, slug)

    suspend fun fetchSportScoreTopScorers(sport: String, slug: String): List<SportScoreTopScorer> =
        SportScoreClient.fetchTopScorers(sport, slug)

    suspend fun cashoutBet(session: AuthSession, betId: String): Double =
        engine.cashoutBet(session, betId)

    suspend fun fetchResponsibleLimits(session: AuthSession): ResponsibleLimits =
        engine.fetchResponsibleLimits(session)

    suspend fun updateResponsibleLimits(session: AuthSession, limits: ResponsibleLimits) =
        engine.updateResponsibleLimits(session, limits)

    suspend fun markNotificationRead(id: String) = engine.markNotificationRead(id)

    suspend fun markAllNotificationsRead(session: AuthSession) =
        engine.markAllNotificationsRead(session)

    suspend fun fetchMatches(
        status: String? = null,
        sport: String? = null,
        leagueId: String? = null,
        search: String? = null,
        limit: Int? = null
    ): List<MatchRow> = engine.fetchMatches(status, sport, leagueId, search, limit)

    suspend fun fetchLeagueCatalogue(): List<League> = engine.fetchLeagueCatalogue()

    suspend fun fetchSiteSettings(): SiteSettings = engine.fetchSiteSettings()

    suspend fun fetchCasinoGames(): List<CasinoGame> = engine.fetchCasinoGames()

    suspend fun fetchPromotions(): List<Promotion> = engine.fetchPromotions()

    suspend fun fetchBonusCampaigns(): List<BonusCampaign> = engine.fetchBonusCampaigns()

    suspend fun signIn(phoneInput: String, pin: String, country: CountryCode): AuthSession {
        val session = engine.signIn(phoneInput, pin, country)
        prefs.saveAuthSession(session)
        return session
    }

    suspend fun signUp(
        phoneInput: String,
        pin: String,
        confirmPin: String,
        promoCode: String,
        ageConfirmed: Boolean,
        country: CountryCode
    ): AuthSession {
        val session = engine.signUp(phoneInput, pin, confirmPin, promoCode, ageConfirmed, country)
        prefs.saveAuthSession(session)
        return session
    }

    suspend fun signOut(@Suppress("UNUSED_PARAMETER") session: AuthSession?) {
        prefs.saveAuthSession(null)
    }

    suspend fun fetchWallet(session: AuthSession): WalletInfo? = engine.fetchWallet(session)

    suspend fun fetchMyLimits(session: AuthSession): CountryLimits? = engine.fetchMyLimits(session)

    suspend fun fetchTransactions(session: AuthSession): List<StatementRow> = engine.fetchTransactions(session)

    suspend fun depositLocalFunds(
        session: AuthSession,
        amount: Double,
        phone: String,
        provider: String
    ): Double = engine.depositLocalFunds(session, amount, phone, provider)

    suspend fun requestWithdrawal(
        session: AuthSession,
        amount: Double,
        phone: String,
        provider: String
    ): String = engine.requestWithdrawal(session, amount, phone, provider)

    suspend fun placeBet(
        session: AuthSession,
        selections: List<Selection>,
        stake: Double,
        acceptChanges: Boolean,
        requestId: String,
        systemK: Int? = null,
        freeBetVoucherId: String? = null
    ): String = engine.placeBet(session, selections, stake, acceptChanges, requestId, systemK, freeBetVoucherId)

    suspend fun fetchLatestOdds(oddIds: List<String>): Map<String, Double> = engine.fetchLatestOdds(oddIds)

    suspend fun createBookingCode(session: AuthSession?, oddIds: List<String>, save: Boolean): String =
        engine.createBookingCode(session, oddIds, save)

    suspend fun loadBookingCode(code: String): List<Selection> = engine.loadBookingCode(code)

    suspend fun fetchSavedSlips(session: AuthSession): List<SavedSlip> = engine.fetchSavedSlips(session)

    suspend fun fetchMyBets(session: AuthSession, openOnly: Boolean, statusFilter: String): List<BetRow> =
        engine.fetchMyBets(session, openOnly, statusFilter)

    suspend fun fetchBet(session: AuthSession, betId: String): BetRow? = engine.fetchBet(session, betId)

    suspend fun verifyBetByCode(code: String): VerifiedBetSlip? = engine.verifyBetByCode(code)

    suspend fun createWinningShareToken(session: AuthSession, betId: String): String =
        engine.createWinningShareToken(session, betId)

    suspend fun fetchMyBonuses(session: AuthSession): List<BonusProgress> = engine.fetchMyBonuses(session)

    suspend fun claimBonus(session: AuthSession, campaignId: String?, promoCode: String?): Double =
        engine.claimBonus(session, campaignId, promoCode)

    suspend fun releaseBonus(session: AuthSession, claimId: String): String =
        engine.releaseBonus(session, claimId)

    suspend fun aviatorHistory(session: AuthSession): List<AviatorRound> = engine.aviatorHistory(session)

    suspend fun aviatorStart(session: AuthSession, stake: Double, gameTitle: String = "Aviator"): String =
        engine.aviatorStart(session, stake, gameTitle)

    suspend fun aviatorStatus(session: AuthSession, roundId: String): AviatorStatus =
        engine.aviatorStatus(session, roundId)

    suspend fun aviatorCashout(session: AuthSession, roundId: String, gameTitle: String = "Aviator"): AviatorStatus =
        engine.aviatorCashout(session, roundId, gameTitle)

    suspend fun fetchAgentDashboard(session: AuthSession): AgentDashboard? = engine.fetchAgentDashboard(session)

    suspend fun fetchKycStatus(session: AuthSession): KycInfo = engine.fetchKycStatus(session)

    suspend fun submitKyc(
        session: AuthSession,
        docType: String,
        docNumber: String,
        frontUri: String,
        backUri: String?
    ): KycInfo = engine.submitKyc(session, docType, docNumber, frontUri, backUri)

    suspend fun playCasinoMiniGame(
        session: AuthSession,
        gameId: String,
        gameTitle: String,
        gameKind: String,
        stake: Double,
        multiplier: Double,
        outcomeSummary: String
    ): CasinoPlayRecord = engine.playCasinoMiniGame(session, gameId, gameTitle, gameKind, stake, multiplier, outcomeSummary)

    suspend fun playSlotsGame(session: AuthSession, gameId: String, stake: Double): SlotSpinResult =
        engine.playSlotsGame(session, gameId, stake)

    suspend fun playRouletteGame(session: AuthSession, bets: List<RouletteChipBet>): RouletteSpinResult =
        engine.playRouletteGame(session, bets)

    suspend fun playWheelGame(session: AuthSession, stake: Double, riskMode: String): WheelSpinResult =
        engine.playWheelGame(session, stake, riskMode)

    suspend fun blackjackActive(session: AuthSession): BlackjackState? =
        engine.blackjackActive(session)

    suspend fun blackjackStart(session: AuthSession, stake: Double): BlackjackState =
        engine.blackjackStart(session, stake)

    suspend fun blackjackHit(session: AuthSession, roundId: String): BlackjackState =
        engine.blackjackHit(session, roundId)

    suspend fun blackjackStand(session: AuthSession, roundId: String): BlackjackState =
        engine.blackjackStand(session, roundId)

    suspend fun blackjackDouble(session: AuthSession, roundId: String): BlackjackState =
        engine.blackjackDouble(session, roundId)

    suspend fun placeVirtualBet(
        session: AuthSession,
        roundNumber: Int,
        matchLabel: String,
        pickLabel: String,
        odds: Double,
        stake: Double
    ): String = engine.placeVirtualBet(session, roundNumber, matchLabel, pickLabel, odds, stake)

    suspend fun settleVirtualRound(roundNumber: Int, fixtures: List<VirtualFixture>) =
        engine.settleVirtualRound(roundNumber, fixtures)

    suspend fun adminOverview(session: AuthSession): AdminOverview = engine.adminOverview(session)
    suspend fun adminPendingWithdrawals(session: AuthSession): List<AdminWithdrawalRow> = engine.adminPendingWithdrawals(session)
    suspend fun adminResolveWithdrawal(session: AuthSession, txId: String, approve: Boolean) =
        engine.adminResolveWithdrawal(session, txId, approve)
    suspend fun adminKycQueue(session: AuthSession): List<AdminKycRow> = engine.adminKycQueue(session)
    suspend fun adminReviewKyc(session: AuthSession, userId: String, approve: Boolean, reason: String?) =
        engine.adminReviewKyc(session, userId, approve, reason)
    suspend fun adminUpdateSiteSettings(
        session: AuthSession,
        announcement: String?,
        maintenanceMode: Boolean,
        minStake: Double,
        maxPayout: Double
    ) = engine.adminUpdateSiteSettings(session, announcement, maintenanceMode, minStake, maxPayout)
    suspend fun adminForceSettleMatch(session: AuthSession, matchId: String, homeScore: Int, awayScore: Int) =
        engine.adminForceSettleMatch(session, matchId, homeScore, awayScore)
    suspend fun adminGrantFreeBet(session: AuthSession, targetPhoneInput: String, title: String, amount: Double) =
        engine.adminGrantFreeBet(session, targetPhoneInput, title, amount)
    suspend fun adminAddFixture(
        session: AuthSession,
        homeName: String,
        awayName: String,
        leagueId: String,
        odd1: Double,
        oddX: Double,
        odd2: Double
    ) = engine.adminAddFixture(session, homeName, awayName, leagueId, odd1, oddX, odd2)
}
