package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun getByPhone(phone: String): UserEntity?

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    suspend fun getById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE kycStatus = :status")
    suspend fun getUsersByKycStatus(status: String): List<UserEntity>

    @Query("SELECT * FROM users ORDER BY createdAt DESC LIMIT 200")
    suspend fun getAllUsers(): List<UserEntity>

    @Query("SELECT * FROM users")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Query("SELECT COUNT(*) FROM users WHERE promoCodeUsed = :promoCode")
    suspend fun countByPromoUsed(promoCode: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity)

    @Update
    suspend fun update(user: UserEntity)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    suspend fun getByUserId(userId: String): WalletEntity?

    @Query("SELECT * FROM wallets WHERE userId = :userId LIMIT 1")
    fun observeByUserId(userId: String): Flow<WalletEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(wallet: WalletEntity)

    @Query("SELECT * FROM country_limits WHERE countryCode = :code LIMIT 1")
    suspend fun getCountryLimit(code: String): CountryLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLimits(limits: List<CountryLimitEntity>)

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    suspend fun getTransactions(userId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(ABS(amount)), 0.0) FROM transactions WHERE userId = :userId AND type = 'withdrawal' AND status IN ('pending', 'successful') AND createdAt >= :dayStartIso")
    suspend fun sumWithdrawalsSince(userId: String, dayStartIso: String): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE userId = :userId AND type = 'deposit' AND status = 'successful' AND createdAt >= :sinceIso")
    suspend fun sumDepositsSince(userId: String, sinceIso: String): Double

    @Query("SELECT COALESCE(SUM(ABS(amount)), 0.0) FROM transactions WHERE userId = :userId AND type = 'bet_stake' AND status = 'successful' AND createdAt >= :sinceIso")
    suspend fun sumStakeSince(userId: String, sinceIso: String): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE userId = :userId AND type = 'bet_win' AND status = 'successful' AND createdAt >= :sinceIso")
    suspend fun sumWinsSince(userId: String, sinceIso: String): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)

    @Query("SELECT * FROM responsible_limits WHERE userId = :userId LIMIT 1")
    suspend fun getResponsibleLimits(userId: String): ResponsibleLimitEntity?

    @Query("SELECT * FROM responsible_limits WHERE userId = :userId LIMIT 1")
    fun observeResponsibleLimits(userId: String): Flow<ResponsibleLimitEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResponsibleLimits(limit: ResponsibleLimitEntity)

    @Query("SELECT * FROM app_notifications WHERE userId = :userId ORDER BY createdAt DESC LIMIT 50")
    fun observeNotifications(userId: String): Flow<List<AppNotificationEntity>>

    @Query("SELECT * FROM app_notifications WHERE userId = :userId ORDER BY createdAt DESC LIMIT 50")
    suspend fun getNotifications(userId: String): List<AppNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: AppNotificationEntity)

    @Query("UPDATE app_notifications SET read = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("UPDATE app_notifications SET read = 1 WHERE userId = :userId")
    suspend fun markAllNotificationsRead(userId: String)

    @Query("SELECT * FROM transactions WHERE type = 'withdrawal' AND status = 'pending' ORDER BY createdAt DESC LIMIT 100")
    suspend fun getPendingWithdrawals(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :txId LIMIT 1")
    suspend fun getTransactionById(txId: String): TransactionEntity?

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'deposit' AND status = 'successful'")
    suspend fun sumAllDeposits(): Double

    @Query("SELECT COALESCE(SUM(ABS(amount)), 0.0) FROM transactions WHERE type = 'bet_stake' AND status = 'successful'")
    suspend fun sumAllStakes(): Double
}

@Dao
interface CatalogDao {
    @Query("SELECT * FROM site_settings WHERE id = 1 LIMIT 1")
    suspend fun getSiteSettings(): SiteSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteSettings(settings: SiteSettingsEntity)

    @Query("SELECT * FROM leagues WHERE active = 1 ORDER BY country ASC, name ASC")
    suspend fun getActiveLeagues(): List<LeagueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagues(leagues: List<LeagueEntity>)

    @Query("SELECT * FROM matches WHERE published = 1 AND status IN ('live', 'upcoming') ORDER BY kickoffAt ASC, id ASC")
    suspend fun getPublishedMatches(): List<MatchEntity>

    @Query("SELECT * FROM matches WHERE published = 1 AND status IN ('live', 'upcoming') ORDER BY kickoffAt ASC, id ASC")
    fun observePublishedMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE published = 1 AND status = :status")
    suspend fun getMatchesByStatus(status: String): List<MatchEntity>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: String): MatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<MatchEntity>)

    @Query("UPDATE matches SET published = 0 WHERE id LIKE 'movi-%' AND status IN ('live', 'upcoming')")
    suspend fun unpublishOpenMoviOddsMatches()

    @Query("UPDATE matches SET published = 0 WHERE id LIKE 'flw-%' AND status IN ('live', 'upcoming')")
    suspend fun unpublishOpenFanlineMatches()

    @Update
    suspend fun updateMatch(match: MatchEntity)

    @Query("SELECT * FROM odd_lookup WHERE oddId IN (:oddIds)")
    suspend fun getOddsByIds(oddIds: List<String>): List<OddLookupEntity>

    @Query("SELECT * FROM odd_lookup WHERE matchId = :matchId")
    suspend fun getOddsForMatch(matchId: String): List<OddLookupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOddLookups(odds: List<OddLookupEntity>)

    @Query("SELECT * FROM casino_games WHERE active = 1 ORDER BY sortOrder ASC")
    suspend fun getCasinoGames(): List<CasinoGameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCasinoGames(games: List<CasinoGameEntity>)

    @Query("SELECT * FROM promotions WHERE active = 1 ORDER BY sortOrder ASC")
    suspend fun getPromotions(): List<PromotionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotions(promotions: List<PromotionEntity>)

    @Query("SELECT * FROM bonus_campaigns WHERE active = 1 ORDER BY sortOrder ASC")
    suspend fun getBonusCampaigns(): List<BonusCampaignEntity>

    @Query("SELECT * FROM bonus_campaigns WHERE id = :id AND active = 1 LIMIT 1")
    suspend fun getBonusCampaignById(id: String): BonusCampaignEntity?

    @Query("SELECT * FROM bonus_campaigns WHERE promoCode = :code AND active = 1 LIMIT 1")
    suspend fun getBonusCampaignByPromo(code: String): BonusCampaignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBonusCampaigns(campaigns: List<BonusCampaignEntity>)
}

@Dao
interface BettingDao {
    @Query("SELECT * FROM bets WHERE userId = :userId ORDER BY placedAt DESC LIMIT 100")
    suspend fun getBetsForUser(userId: String): List<BetEntity>

    @Query("SELECT * FROM bets WHERE userId = :userId ORDER BY placedAt DESC LIMIT 100")
    fun observeBetsForUser(userId: String): Flow<List<BetEntity>>

    @Query("SELECT * FROM bets WHERE status = 'pending'")
    suspend fun getPendingBets(): List<BetEntity>

    @Query("SELECT * FROM bets WHERE id = :betId AND userId = :userId LIMIT 1")
    suspend fun getBetById(betId: String, userId: String): BetEntity?

    @Query("SELECT * FROM bets WHERE verificationCode = :code LIMIT 1")
    suspend fun getBetByVerificationCode(code: String): BetEntity?

    @Query("SELECT * FROM bets WHERE betCode = :ticketId LIMIT 1")
    suspend fun getBetByTicketCode(ticketId: String): BetEntity?

    @Query("SELECT * FROM bets WHERE requestId = :requestId LIMIT 1")
    suspend fun getBetByRequestId(requestId: String): BetEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBet(bet: BetEntity)

    @Update
    suspend fun updateBet(bet: BetEntity)

    @Query("SELECT * FROM booking_codes WHERE code = :code LIMIT 1")
    suspend fun getBookingCode(code: String): BookingCodeEntity?

    @Query("SELECT * FROM booking_codes WHERE userId = :userId AND saved = 1 ORDER BY createdAt DESC LIMIT 10")
    suspend fun getSavedSlips(userId: String): List<BookingCodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookingCode(entity: BookingCodeEntity)

    @Query("SELECT * FROM bonus_claims WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getBonusClaims(userId: String): List<BonusClaimEntity>

    @Query("SELECT * FROM bonus_claims WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeBonusClaims(userId: String): Flow<List<BonusClaimEntity>>

    @Query("SELECT * FROM bonus_claims WHERE claimId = :claimId AND userId = :userId LIMIT 1")
    suspend fun getBonusClaimById(claimId: String, userId: String): BonusClaimEntity?

    @Query("SELECT * FROM bonus_claims WHERE userId = :userId AND campaignId = :campaignId LIMIT 1")
    suspend fun getBonusClaimByCampaign(userId: String, campaignId: String): BonusClaimEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBonusClaim(claim: BonusClaimEntity)

    @Query("SELECT * FROM aviator_rounds WHERE userId = :userId ORDER BY startedAtMillis DESC LIMIT 40")
    suspend fun getAviatorRounds(userId: String): List<AviatorRoundEntity>

    @Query("SELECT * FROM aviator_rounds WHERE userId = :userId ORDER BY startedAtMillis DESC LIMIT 40")
    fun observeAviatorRounds(userId: String): Flow<List<AviatorRoundEntity>>

    @Query("SELECT * FROM aviator_rounds WHERE id = :roundId AND userId = :userId LIMIT 1")
    suspend fun getAviatorRound(roundId: String, userId: String): AviatorRoundEntity?

    @Query("SELECT * FROM aviator_rounds WHERE userId = :userId AND status = 'flying' LIMIT 1")
    suspend fun getActiveAviatorRound(userId: String): AviatorRoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAviatorRound(round: AviatorRoundEntity)

    @Query("SELECT * FROM winning_shares WHERE betId = :betId AND userId = :userId LIMIT 1")
    suspend fun getShareForBet(betId: String, userId: String): WinningShareEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShare(share: WinningShareEntity)

    @Query("SELECT * FROM agent_profiles WHERE userId = :userId AND active = 1 LIMIT 1")
    suspend fun getAgentByUserId(userId: String): AgentProfileEntity?

    @Query("SELECT * FROM agent_profiles WHERE promoCode = :promoCode AND active = 1 LIMIT 1")
    suspend fun getAgentByPromo(promoCode: String): AgentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentProfile(agent: AgentProfileEntity)

    @Query("SELECT * FROM free_bet_vouchers WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeFreeBetVouchers(userId: String): Flow<List<FreeBetVoucherEntity>>

    @Query("SELECT * FROM free_bet_vouchers WHERE userId = :userId")
    suspend fun getFreeBetVouchers(userId: String): List<FreeBetVoucherEntity>

    @Query("SELECT * FROM free_bet_vouchers WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getFreeBetVoucherById(id: String, userId: String): FreeBetVoucherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFreeBetVoucher(voucher: FreeBetVoucherEntity)

    @Query("SELECT * FROM casino_plays WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    fun observeCasinoPlays(userId: String): Flow<List<CasinoPlayEntity>>

    @Query("SELECT * FROM casino_plays ORDER BY createdAt DESC LIMIT 50")
    fun observeRecentAllCasinoPlays(): Flow<List<CasinoPlayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCasinoPlay(play: CasinoPlayEntity)

    @Query("SELECT * FROM virtual_bets WHERE userId = :userId ORDER BY createdAt DESC LIMIT 50")
    fun observeVirtualBets(userId: String): Flow<List<VirtualBetEntity>>

    @Query("SELECT * FROM virtual_bets WHERE roundNumber = :roundNumber AND status = 'pending'")
    suspend fun getPendingVirtualBetsForRound(roundNumber: Int): List<VirtualBetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVirtualBet(bet: VirtualBetEntity)

    @Query("SELECT COUNT(*) FROM bets WHERE status = 'pending'")
    suspend fun countPendingBets(): Int

    @Query("SELECT * FROM blackjack_rounds WHERE userId = :userId AND status = 'playing' ORDER BY createdAt DESC LIMIT 1")
    suspend fun getActiveBlackjackRound(userId: String): BlackjackRoundEntity?

    @Query("SELECT * FROM blackjack_rounds WHERE id = :roundId AND userId = :userId LIMIT 1")
    suspend fun getBlackjackRound(roundId: String, userId: String): BlackjackRoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlackjackRound(round: BlackjackRoundEntity)
}
