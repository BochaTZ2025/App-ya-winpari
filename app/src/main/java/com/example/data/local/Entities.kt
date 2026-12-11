package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["phone"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val userId: String,
    val phone: String,
    val countryCode: String,
    val pinSalt: String,
    val pinHash: String,
    val email: String,
    val promoCodeUsed: String? = null,
    val rolesJson: String = "[\"user\"]",
    val kycUnlocked: Boolean = false,
    val kycStatus: String = "not_verified",
    val kycDocType: String? = null,
    val kycDocNumber: String? = null,
    val kycFrontUri: String? = null,
    val kycBackUri: String? = null,
    val kycVerifiedAt: String? = null,
    val kycSubmittedAt: String? = null,
    val kycRejectionReason: String? = null,
    val createdAt: String
)

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val userId: String,
    val balance: Double,
    val bonusBalance: Double,
    val currency: String
)

@Entity(tableName = "country_limits")
data class CountryLimitEntity(
    @PrimaryKey val countryCode: String,
    val currency: String,
    val minStake: Double,
    val maxStake: Double,
    val minDeposit: Double,
    val maxDeposit: Double,
    val minWithdrawal: Double,
    val maxWithdrawal: Double,
    val enabled: Boolean = true
)

@Entity(tableName = "leagues")
data class LeagueEntity(
    @PrimaryKey val id: String,
    val name: String,
    val country: String? = null,
    val sportId: String,
    val sportName: String,
    val sportSlug: String,
    val sportIcon: String? = null,
    val active: Boolean = true
)

@Entity(
    tableName = "matches",
    indices = [Index(value = ["status", "kickoffAt"]), Index(value = ["leagueId"])]
)
data class MatchEntity(
    @PrimaryKey val id: String,
    val kickoffAt: String,
    val status: String,
    val featured: Boolean,
    val published: Boolean,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val minute: Int? = null,
    val providerStatus: String? = null,
    val leagueId: String,
    val leagueName: String,
    val leagueCountry: String? = null,
    val sportId: String,
    val sportName: String,
    val sportSlug: String,
    val sportIcon: String? = null,
    val homeTeamId: String,
    val homeTeamName: String,
    val awayTeamId: String,
    val awayTeamName: String,
    val marketsJson: String,
    val statsJson: String? = null
)

@Entity(
    tableName = "odd_lookup",
    indices = [Index(value = ["matchId"])]
)
data class OddLookupEntity(
    @PrimaryKey val oddId: String,
    val matchId: String,
    val matchLabel: String,
    val marketName: String,
    val label: String,
    val price: Double,
    val sortOrder: Int,
    val result: String = "pending"
)

@Entity(
    tableName = "bets",
    indices = [
        Index(value = ["userId", "placedAt"]),
        Index(value = ["requestId"], unique = true),
        Index(value = ["verificationCode"], unique = true)
    ]
)
data class BetEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val betCode: String?,
    val verificationCode: String,
    val countryPrefix: String = "TZ",
    val betType: String,
    val status: String,
    val stake: Double,
    val totalOdds: Double,
    val legsCount: Int,
    val grossWin: Double,
    val winBonus: Double,
    val bonusPct: Double,
    val tax: Double,
    val taxRate: Double,
    val finalPayout: Double,
    val payout: Double,
    val placedAt: String,
    val settledAt: String? = null,
    val requestId: String,
    val legsJson: String,
    val systemK: Int? = null,
    val freeBetAmount: Double = 0.0
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val status: String,
    val amount: Double,
    val createdAt: String,
    val reference: String,
    val provider: String? = null,
    val balanceAfter: Double? = null,
    val note: String? = null,
    val withdrawalStatus: String? = null
)

@Entity(
    tableName = "booking_codes",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class BookingCodeEntity(
    @PrimaryKey val code: String,
    val userId: String? = null,
    val oddIdsJson: String,
    val saved: Boolean = false,
    val createdAt: String
)

@Entity(tableName = "bonus_campaigns")
data class BonusCampaignEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val kind: String,
    val depositPct: Double,
    val fixedAmount: Double,
    val maxBonus: Double,
    val minDeposit: Double,
    val wageringMultiplier: Double,
    val expiryDays: Int,
    val terms: String,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val active: Boolean = true,
    val promoCode: String? = null,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "bonus_claims",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class BonusClaimEntity(
    @PrimaryKey val claimId: String,
    val userId: String,
    val campaignId: String,
    val title: String,
    val amount: Double,
    val status: String,
    val expiresAt: String,
    val wagered: Double,
    val wageringRequired: Double,
    val createdAt: String
)

@Entity(
    tableName = "aviator_rounds",
    indices = [Index(value = ["userId", "startedAtMillis"])]
)
data class AviatorRoundEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val stake: Double,
    val status: String,
    val payout: Double,
    val cashoutMultiplier: Double? = null,
    val crashPoint: Double,
    val startedAtMillis: Long,
    val settledAtMillis: Long? = null,
    val serverSeedHash: String = "",
    val gameId: String = "cg-aviator",
    val gameTitle: String = "Aviator"
)

@Entity(tableName = "casino_games")
data class CasinoGameEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val imageUrl: String? = null,
    val gameUrl: String? = null,
    val sortOrder: Int = 0,
    val active: Boolean = true
)

@Entity(tableName = "promotions")
data class PromotionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val badge: String? = null,
    val sortOrder: Int = 0,
    val active: Boolean = true
)

@Entity(tableName = "site_settings")
data class SiteSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val brandName: String,
    val currency: String,
    val supportPhone: String,
    val supportEmail: String?,
    val announcement: String?,
    val maintenanceMode: Boolean,
    val minStake: Double,
    val maxStake: Double,
    val maxPayout: Double,
    val minDeposit: Double,
    val maxDeposit: Double,
    val minWithdrawal: Double,
    val sonicpesaEnabled: Boolean,
    val ablinerEnabled: Boolean,
    val taifapayEnabled: Boolean,
    val taxRate: Double,
    val taxIncludeBonus: Boolean,
    val bonusMinOdds: Double,
    val bonusRulesJson: String,
    val footerTitle: String,
    val footerMessageSw: String,
    val footerMessageEn: String,
    val footerBackSw: String,
    val footerBackEn: String,
    val stripText: String?
)

@Entity(tableName = "winning_shares")
data class WinningShareEntity(
    @PrimaryKey val token: String,
    val betId: String,
    val userId: String,
    val createdAt: String
)

@Entity(
    tableName = "agent_profiles",
    indices = [Index(value = ["promoCode"], unique = true)]
)
data class AgentProfileEntity(
    @PrimaryKey val userId: String,
    val promoCode: String,
    val commissionPct: Double,
    val active: Boolean = true
)

@Entity(tableName = "responsible_limits")
data class ResponsibleLimitEntity(
    @PrimaryKey val userId: String,
    val dailyDepositCap: Double? = null,
    val weeklyDepositCap: Double? = null,
    val dailyLossLimit: Double? = null,
    val coolOffUntilIso: String? = null
)

@Entity(
    tableName = "app_notifications",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val category: String,
    val read: Boolean = false,
    val createdAt: String,
    val targetRoute: String? = null
)

@Entity(
    tableName = "free_bet_vouchers",
    indices = [Index(value = ["userId"])]
)
data class FreeBetVoucherEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val amount: Double,
    val minLegs: Int,
    val minOdds: Double,
    val status: String,
    val expiresAt: String,
    val createdAt: String
)

@Entity(
    tableName = "casino_plays",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class CasinoPlayEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val gameId: String,
    val gameTitle: String,
    val gameKind: String,
    val stake: Double,
    val payout: Double,
    val multiplier: Double,
    val outcomeSummary: String,
    val createdAt: String
)

@Entity(
    tableName = "virtual_bets",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class VirtualBetEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val roundNumber: Int,
    val matchLabel: String,
    val pickLabel: String,
    val odds: Double,
    val stake: Double,
    val payout: Double,
    val status: String,
    val createdAt: String
)

@Entity(
    tableName = "blackjack_rounds",
    indices = [Index(value = ["userId", "createdAt"])]
)
data class BlackjackRoundEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val stake: Double,
    val status: String, // "playing" | "won" | "blackjack" | "lost" | "bust" | "push"
    val playerCardsJson: String,
    val dealerCardsJson: String,
    val deckJson: String,
    val payout: Double = 0.0,
    val createdAt: String,
    val settledAt: String? = null
)
