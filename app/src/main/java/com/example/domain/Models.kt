package com.example.domain

data class Sport(
    val id: String,
    val name: String,
    val slug: String,
    val icon: String? = null
)

data class League(
    val id: String,
    val name: String,
    val country: String? = null,
    val sport: Sport
)

data class Team(
    val id: String,
    val name: String
)

data class Odd(
    val id: String,
    val label: String,
    val price: Double,
    val sort: Int,
    val result: String
)

data class Market(
    val id: String,
    val name: String,
    val status: String,
    val sort: Int,
    val odds: List<Odd>
)

data class MatchEvent(
    val minute: Int,
    val teamSide: String, // "home" | "away"
    val type: String, // "goal" | "yellow_card" | "corner"
    val player: String,
    val detail: String = ""
)

data class MatchStats(
    val homePossession: Int = 50,
    val awayPossession: Int = 50,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val homeShotsOnTarget: Int = 0,
    val awayShotsOnTarget: Int = 0,
    val homeCorners: Int = 0,
    val awayCorners: Int = 0,
    val homeYellowCards: Int = 0,
    val awayYellowCards: Int = 0,
    val events: List<MatchEvent> = emptyList()
)

data class MatchRow(
    val id: String,
    val kickoffAt: String,
    val status: String, // "upcoming" | "live" | "suspended" | "finished" | "cancelled"
    val featured: Boolean,
    val published: Boolean,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val minute: Int? = null,
    val providerStatus: String? = null,
    val league: League,
    val home: Team,
    val away: Team,
    val markets: List<Market>,
    val stats: MatchStats? = null
)

data class Selection(
    val oddId: String,
    val matchId: String,
    val matchLabel: String,
    val marketName: String,
    val label: String,
    val price: Double
)

data class BonusRule(
    val legs: Int,
    val pct: Double
)

data class PayoutConfig(
    val taxRate: Double = 0.0,
    val taxIncludeBonus: Boolean = true,
    val bonusMinOdds: Double = 1.2,
    val bonusRules: List<BonusRule> = emptyList(),
    val maxPayout: Double? = null
)

data class Payout(
    val totalOdds: Double,
    val gross: Double,
    val net: Double,
    val bonusPct: Double,
    val bonus: Double,
    val taxable: Double,
    val taxRate: Double,
    val tax: Double,
    val payout: Double,
    val qualifyingLegs: Int,
    val nextRule: BonusRule?
)

enum class BetMode { SINGLE, ACCUMULATOR, SYSTEM }

data class SystemBetOption(
    val k: Int,
    val n: Int,
    val label: String,
    val combinations: Int,
    val unitStake: Double,
    val totalStake: Double,
    val minWin: Double,
    val maxWin: Double
)

data class CashoutQuote(
    val betId: String,
    val offerAmount: Double,
    val eligible: Boolean
)

data class SavedSlip(
    val code: String,
    val oddIds: List<String>,
    val createdAt: String
)

data class BetLeg(
    val id: String,
    val oddId: String = "",
    val matchId: String = "",
    val price: Double,
    val selectionLabel: String,
    val marketName: String,
    val matchLabel: String,
    val result: String,
    val kickoffAt: String? = null,
    val matchStatus: String? = null,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val leagueName: String? = null
)

data class BetRow(
    val id: String,
    val betCode: String?,
    val verificationCode: String = "",
    val countryPrefix: String = "TZ",
    val holderLabel: String = "Anonymous Winner",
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
    val settledAt: String?,
    val legs: List<BetLeg>,
    val systemK: Int? = null,
    val freeBetAmount: Double = 0.0
)

data class VerifiedBetSlip(
    val ticketId: String,
    val verificationCode: String,
    val countryCode: String,
    val countryName: String,
    val holderLabel: String,
    val betType: String,
    val status: String,
    val stake: Double,
    val totalOdds: Double,
    val winBonus: Double,
    val finalPayout: Double,
    val payout: Double,
    val freeBetAmount: Double,
    val placedAt: String,
    val settledAt: String?,
    val legs: List<BetLeg>
)

data class StatementRow(
    val id: String,
    val type: String,
    val status: String,
    val amount: Double,
    val createdAt: String,
    val reference: String,
    val provider: String?,
    val balanceAfter: Double?,
    val note: String? = null,
    val withdrawalStatus: String? = null
)

data class CasinoGame(
    val id: String,
    val title: String,
    val category: String,
    val imageUrl: String?,
    val gameUrl: String?
)

data class Promotion(
    val id: String,
    val title: String,
    val description: String,
    val badge: String?
)

data class BonusCampaign(
    val id: String,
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
    val startsAt: String?,
    val endsAt: String?
)

data class BonusProgress(
    val claimId: String,
    val title: String,
    val amount: Double,
    val status: String,
    val expiresAt: String,
    val wagered: Double,
    val wageringRequired: Double
)

data class AviatorStatus(
    val status: String,
    val multiplier: Double? = null,
    val cashoutMultiplier: Double? = null,
    val payout: Double? = null,
    val crashPoint: Double? = null,
    val flewAway: Boolean = false
)

data class AviatorRound(
    val id: String,
    val stake: Double,
    val status: String,
    val payout: Double,
    val cashoutMultiplier: Double?,
    val crashPoint: Double?,
    val serverSeedHash: String = "",
    val gameId: String = "cg-aviator"
)

data class AviatorDemoRow(
    val id: String,
    val stake: Int,
    val target: Double,
    val status: String, // "flying" | "cashed" | "crashed"
    val payout: Int
)

data class AviatorDemoFrame(
    val multiplier: Double,
    val ended: Boolean,
    val rows: List<AviatorDemoRow>
)

data class SiteSettings(
    val brandName: String = "WinPari",
    val currency: String = "TZS",
    val supportPhone: String = "0708989251",
    val supportEmail: String? = "Bongowintz@gmail.com",
    val announcement: String? = null,
    val maintenanceMode: Boolean = false,
    val minStake: Double = 100.0,
    val maxStake: Double = 1_000_000.0,
    val maxPayout: Double = 50_000_000.0,
    val minDeposit: Double = 65_000.0,
    val maxDeposit: Double = 5_000_000.0,
    val minWithdrawal: Double = 2_000.0,
    val sonicpesaEnabled: Boolean = true,
    val ablinerEnabled: Boolean = true,
    val taifapayEnabled: Boolean = false,
    val payoutConfig: PayoutConfig = PayoutConfig(),
    val footerTitle: String = "WinPari",
    val footerMessageSw: String = "Usitumie pesa unazohitaji kwa matumizi muhimu.",
    val footerMessageEn: String = "Never gamble money you need for essentials.",
    val footerBackSw: String = "Rudi juu",
    val footerBackEn: String = "Back to top",
    val stripText: String? = null
)

data class WalletInfo(
    val balance: Double = 0.0,
    val bonusBalance: Double = 0.0,
    val currency: String = "TZS"
)

data class CountryLimits(
    val country: CountryCode = CountryCode.TZ,
    val currency: String = "TZS",
    val minStake: Double = 100.0,
    val maxStake: Double = 1_000_000.0,
    val minDeposit: Double = 65_000.0,
    val maxDeposit: Double = 5_000_000.0,
    val minWithdrawal: Double = 2_000.0,
    val maxWithdrawal: Double = 15_000_000.0,
    val enabled: Boolean = true
)

data class ResponsibleLimits(
    val dailyDepositCap: Double? = null,
    val weeklyDepositCap: Double? = null,
    val dailyLossLimit: Double? = null,
    val coolOffUntilIso: String? = null
)

data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val category: String, // "deposit" | "bet" | "kyc" | "cashout"
    val read: Boolean,
    val createdAt: String,
    val targetRoute: String? = null
)

data class SecuritySettings(
    val lockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val securityPin: String = ""
)

data class AgentDashboard(
    val userId: String,
    val promoCode: String,
    val commissionPct: Double,
    val registrations: Int,
    val depositingUsers: Int,
    val depositTotal: Double,
    val commissionToday: Double,
    val commissionWeek: Double,
    val commissionMonth: Double,
    val commissionPending: Double,
    val commissionApproved: Double,
    val commissionPaid: Double
)

data class KycInfo(
    val kycUnlocked: Boolean = false,
    val kycStatus: String = "not_verified", // "not_verified" | "pending" | "verified" | "rejected"
    val verifiedAt: String? = null,
    val submittedAt: String? = null,
    val rejectionReason: String? = null
)

data class FreeBetVoucher(
    val id: String,
    val title: String,
    val amount: Double,
    val minLegs: Int = 1,
    val minOdds: Double = 1.3,
    val status: String = "available",
    val expiresAt: String
)

data class CasinoPlayRecord(
    val id: String,
    val gameId: String,
    val gameTitle: String,
    val gameKind: String,
    val stake: Double,
    val payout: Double,
    val multiplier: Double,
    val outcomeSummary: String,
    val createdAt: String
)

data class LiveCasinoFeedRow(
    val id: String,
    val maskedPlayer: String,
    val gameId: String,
    val gameTitle: String,
    val gameKind: String,
    val stake: Double,
    val payout: Double,
    val multiplier: Double,
    val outcomeSummary: String,
    val createdAt: String,
    val isAiSample: Boolean = false
)

data class PlayingCard(
    val rank: String,
    val suit: String
) {
    val isRed: Boolean get() = suit == "♥" || suit == "♦"
    val display: String get() = "$rank$suit"
}

data class BlackjackState(
    val roundId: String,
    val stake: Double,
    val playerCards: List<PlayingCard>,
    val dealerCards: List<PlayingCard>,
    val dealerHoleHidden: Boolean,
    val playerScore: Int,
    val playerSoft: Boolean,
    val dealerScore: Int,
    val status: String, // "playing" | "won" | "blackjack" | "lost" | "bust" | "push"
    val payout: Double,
    val canDouble: Boolean,
    val summary: String
)

data class RouletteChipBet(
    val betKey: String, // e.g., "RED", "BLACK", "EVEN", "ODD", "LOW", "HIGH", "D1", "D2", "D3", "C1", "C2", "C3", "NUM_17"
    val label: String,
    val stake: Double
)

data class RouletteSpinResult(
    val winningNumber: Int,
    val color: String, // "green" | "red" | "black"
    val totalStake: Double,
    val totalPayout: Double,
    val winningLabels: List<String>,
    val record: CasinoPlayRecord
)

data class SlotSpinResult(
    val grid: List<List<String>>, // 3 rows x 3 cols
    val winningLines: List<Int>, // 0=Top, 1=Mid, 2=Bot, 3=DiagTLBR, 4=DiagBLTR
    val record: CasinoPlayRecord
)

data class WheelSpinResult(
    val segmentIndex: Int,
    val multiplier: Double,
    val riskMode: String,
    val record: CasinoPlayRecord
)

data class VirtualFixture(
    val id: String,
    val roundNumber: Int,
    val homeName: String,
    val awayName: String,
    val homeScore: Int,
    val awayScore: Int,
    val oddHome: Double,
    val oddDraw: Double,
    val oddAway: Double,
    val oddOver25: Double,
    val oddUnder25: Double
)

data class VirtualLeagueState(
    val roundNumber: Int,
    val phase: String, // "open" | "live" | "finished"
    val secondsLeft: Int,
    val liveMinute: Int,
    val fixtures: List<VirtualFixture>
)

data class VirtualBetRecord(
    val id: String,
    val roundNumber: Int,
    val matchLabel: String,
    val pickLabel: String,
    val odds: Double,
    val stake: Double,
    val payout: Double,
    val status: String, // "pending" | "won" | "lost"
    val createdAt: String
)

data class AdminOverview(
    val totalUsers: Int,
    val pendingWithdrawals: Int,
    val pendingKycCount: Int,
    val openBetsCount: Int,
    val totalDeposits: Double,
    val totalBetsVolume: Double
)

data class AdminWithdrawalRow(
    val txId: String,
    val userId: String,
    val userPhone: String,
    val amount: Double,
    val provider: String,
    val reference: String,
    val createdAt: String,
    val status: String
)

data class AdminKycRow(
    val userId: String,
    val phone: String,
    val kycStatus: String,
    val docType: String,
    val docNumber: String,
    val frontUri: String?,
    val backUri: String?,
    val submittedAt: String?
)

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val phone: String,
    val roles: List<String> = emptyList()
) {
    val isAdmin: Boolean
        get() = "admin" in roles || phone == "255626615508"
}
