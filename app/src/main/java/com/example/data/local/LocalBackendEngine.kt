package com.example.data.local

import androidx.room.withTransaction
import com.example.data.remote.FanlineSyncPayload
import com.example.data.remote.FanlineWireClient
import com.example.data.remote.MoviOddsClient
import com.example.data.remote.MoviOddsSyncPayload
import com.example.data.remote.SportScoreClient
import com.example.data.remote.SportScoreMatch
import com.example.domain.AdminKycRow
import com.example.domain.AdminOverview
import com.example.domain.AdminWithdrawalRow
import com.example.domain.AgentDashboard
import com.example.domain.AppNotification
import com.example.domain.AuthSession
import com.example.domain.AviatorLogic
import com.example.domain.AviatorRound
import com.example.domain.AviatorStatus
import com.example.domain.BetLeg
import com.example.domain.BetRow
import com.example.domain.BlackjackState
import com.example.domain.BonusCampaign
import com.example.domain.BonusProgress
import com.example.domain.BonusRule
import com.example.domain.CashoutHelper
import com.example.domain.CasinoGame
import com.example.domain.CasinoGameLogic
import com.example.domain.CasinoPlayRecord
import com.example.domain.CountryCode
import com.example.domain.CountryHelper
import com.example.domain.CountryLimits
import com.example.domain.FreeBetVoucher
import com.example.domain.KycInfo
import com.example.domain.League
import com.example.domain.LiveCasinoFeedRow
import com.example.domain.Market
import com.example.domain.MatchEvent
import com.example.domain.MatchFilterHelper
import com.example.domain.MatchRow
import com.example.domain.MatchStats
import com.example.domain.Odd
import com.example.domain.PayoutCalculator
import com.example.domain.PayoutConfig
import com.example.domain.PhoneAuthHelper
import com.example.domain.PlayingCard
import com.example.domain.Promotion
import com.example.domain.ResponsibleLimits
import com.example.domain.RouletteChipBet
import com.example.domain.RouletteSpinResult
import com.example.domain.SavedSlip
import com.example.domain.Selection
import com.example.domain.SiteSettings
import com.example.domain.SlotSpinResult
import com.example.domain.Sport
import com.example.domain.StatementRow
import com.example.domain.SystemBetCalculator
import com.example.domain.Team
import com.example.domain.TicketCodeHelper
import com.example.domain.VerifiedBetSlip
import com.example.domain.VirtualBetRecord
import com.example.domain.VirtualFixture
import com.example.domain.WalletInfo
import com.example.domain.WheelSpinResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToLong

class LocalBackendEngine(private val db: WinPariDatabase) {

    private val userDao = db.userDao()
    private val walletDao = db.walletDao()
    private val catalogDao = db.catalogDao()
    private val bettingDao = db.bettingDao()
    private val random = SecureRandom()

    suspend fun ensureReady() {
        WinPariDatabaseSeeder.ensureSeeded(db)
    }

    fun observeMatches(): Flow<List<MatchRow>> = flow {
        ensureReady()
        emitAll(
            catalogDao.observePublishedMatches().map { list ->
                val nowMillis = System.currentTimeMillis()
                list.map { it.toDomain() }
                    .filter { m ->
                        when (m.status) {
                            "live" -> MatchFilterHelper.isVisibleLiveMatch(m, nowMillis)
                            "upcoming" -> (runCatching { Instant.parse(m.kickoffAt).toEpochMilli() }.getOrDefault(0L) > nowMillis)
                            else -> false
                        }
                    }
                    .map { m ->
                        m.copy(
                            markets = m.markets.sortedBy { it.sort }.map { mk ->
                                mk.copy(odds = mk.odds.sortedBy { it.sort })
                            }
                        )
                    }
                    .filter { m -> m.markets.any { mk -> mk.odds.any { od -> od.price > 1.0 } } }
            }
        )
    }

    fun observeWallet(userId: String): Flow<WalletInfo?> =
        walletDao.observeByUserId(userId).map { w ->
            w?.let { WalletInfo(balance = it.balance, bonusBalance = it.bonusBalance, currency = it.currency) }
        }

    fun observeTransactions(userId: String): Flow<List<StatementRow>> =
        walletDao.observeTransactions(userId).map { list ->
            list.map { tx ->
                StatementRow(
                    id = tx.id,
                    type = tx.type,
                    status = tx.status,
                    amount = tx.amount,
                    createdAt = tx.createdAt,
                    reference = tx.reference,
                    provider = tx.provider,
                    balanceAfter = tx.balanceAfter,
                    note = tx.note,
                    withdrawalStatus = tx.withdrawalStatus
                )
            }
        }

    fun observeMyBets(userId: String): Flow<List<BetRow>> =
        combine(
            bettingDao.observeBetsForUser(userId),
            catalogDao.observePublishedMatches()
        ) { bets, matches ->
            val map = matches.associateBy { it.id }
            val holder = TicketCodeHelper.maskPhonePublic(userDao.getById(userId)?.phone)
            bets.map { it.toDomain(map, holder) }
        }

    fun observeResponsibleLimits(userId: String): Flow<ResponsibleLimits> =
        walletDao.observeResponsibleLimits(userId).map { e ->
            ResponsibleLimits(
                dailyDepositCap = e?.dailyDepositCap,
                weeklyDepositCap = e?.weeklyDepositCap,
                dailyLossLimit = e?.dailyLossLimit,
                coolOffUntilIso = e?.coolOffUntilIso
            )
        }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        walletDao.observeNotifications(userId).map { list ->
            list.map { n ->
                AppNotification(
                    id = n.id,
                    title = n.title,
                    message = n.message,
                    category = n.category,
                    read = n.read,
                    createdAt = n.createdAt,
                    targetRoute = n.targetRoute
                )
            }
        }

    fun observeFreeBetVouchers(userId: String): Flow<List<FreeBetVoucher>> =
        bettingDao.observeFreeBetVouchers(userId).map { list ->
            list.map { v ->
                FreeBetVoucher(
                    id = v.id,
                    title = v.title,
                    amount = v.amount,
                    minLegs = v.minLegs,
                    minOdds = v.minOdds,
                    status = v.status,
                    expiresAt = v.expiresAt
                )
            }
        }

    fun observeCasinoPlays(userId: String): Flow<List<CasinoPlayRecord>> =
        bettingDao.observeCasinoPlays(userId).map { list ->
            list.map { c ->
                CasinoPlayRecord(
                    id = c.id,
                    gameId = c.gameId,
                    gameTitle = c.gameTitle,
                    gameKind = c.gameKind,
                    stake = c.stake,
                    payout = c.payout,
                    multiplier = c.multiplier,
                    outcomeSummary = c.outcomeSummary,
                    createdAt = c.createdAt
                )
            }
        }

    fun observeLiveCasinoFeed(): Flow<List<LiveCasinoFeedRow>> =
        combine(
            bettingDao.observeRecentAllCasinoPlays(),
            userDao.observeAllUsers()
        ) { plays, users ->
            val usersMap = users.associateBy { it.userId }
            plays.map { p ->
                val phone = usersMap[p.userId]?.phone
                LiveCasinoFeedRow(
                    id = p.id,
                    maskedPlayer = TicketCodeHelper.maskPhonePublic(phone),
                    gameId = p.gameId,
                    gameTitle = p.gameTitle,
                    gameKind = p.gameKind,
                    stake = p.stake,
                    payout = p.payout,
                    multiplier = p.multiplier,
                    outcomeSummary = p.outcomeSummary,
                    createdAt = p.createdAt
                )
            }
        }

    fun observeVirtualBets(userId: String): Flow<List<VirtualBetRecord>> =
        bettingDao.observeVirtualBets(userId).map { list ->
            list.map { b ->
                VirtualBetRecord(
                    id = b.id,
                    roundNumber = b.roundNumber,
                    matchLabel = b.matchLabel,
                    pickLabel = b.pickLabel,
                    odds = b.odds,
                    stake = b.stake,
                    payout = b.payout,
                    status = b.status,
                    createdAt = b.createdAt
                )
            }
        }

    suspend fun fetchResponsibleLimits(session: AuthSession): ResponsibleLimits {
        ensureReady()
        val e = walletDao.getResponsibleLimits(session.userId)
        return ResponsibleLimits(
            dailyDepositCap = e?.dailyDepositCap,
            weeklyDepositCap = e?.weeklyDepositCap,
            dailyLossLimit = e?.dailyLossLimit,
            coolOffUntilIso = e?.coolOffUntilIso
        )
    }

    suspend fun updateResponsibleLimits(session: AuthSession, limits: ResponsibleLimits) {
        ensureReady()
        walletDao.upsertResponsibleLimits(
            ResponsibleLimitEntity(
                userId = session.userId,
                dailyDepositCap = limits.dailyDepositCap,
                weeklyDepositCap = limits.weeklyDepositCap,
                dailyLossLimit = limits.dailyLossLimit,
                coolOffUntilIso = limits.coolOffUntilIso
            )
        )
    }

    suspend fun markNotificationRead(id: String) {
        walletDao.markNotificationRead(id)
    }

    suspend fun markAllNotificationsRead(session: AuthSession) {
        walletDao.markAllNotificationsRead(session.userId)
    }

    suspend fun syncMoviOddsMatches(): MoviOddsSyncPayload {
        ensureReady()
        val payload = MoviOddsClient.fetchSoccerMatchesAndOdds()
        if (payload.matches.isNotEmpty()) {
            db.withTransaction {
                if (payload.leagues.isNotEmpty()) {
                    catalogDao.insertLeagues(payload.leagues)
                }
                catalogDao.unpublishOpenMoviOddsMatches()
                catalogDao.insertMatches(payload.matches)
                if (payload.oddLookups.isNotEmpty()) {
                    catalogDao.insertOddLookups(payload.oddLookups)
                }
            }
        }
        return payload
    }

    suspend fun syncFanlineWireMatches(): FanlineSyncPayload {
        ensureReady()
        val payload = FanlineWireClient.fetchSportsMarkets()
        if (payload.matches.isNotEmpty()) {
            db.withTransaction {
                if (payload.leagues.isNotEmpty()) {
                    catalogDao.insertLeagues(payload.leagues)
                }
                catalogDao.unpublishOpenFanlineMatches()
                catalogDao.insertMatches(payload.matches)
                if (payload.oddLookups.isNotEmpty()) {
                    catalogDao.insertOddLookups(payload.oddLookups)
                }
            }
        }
        return payload
    }

    suspend fun syncSportScoreUpdates(): Int {
        ensureReady()
        val fetched = buildList {
            for (sp in listOf("football", "basketball", "tennis", "cricket")) {
                runCatching { SportScoreClient.fetchMatches(sport = sp, limit = 50) }
                    .onSuccess { addAll(it) }
            }
        }
        if (fetched.isEmpty()) return 0

        fun normTeam(name: String): String = name.lowercase(Locale.ROOT)
            .replace(Regex("\\b(fc|cf|sc|ac|afc|club|united|city)\\b"), " ")
            .replace(Regex("[^a-z0-9]"), "")

        fun teamsMatch(a: String, b: String): Boolean {
            val na = normTeam(a)
            val nb = normTeam(b)
            if (na.length < 3 || nb.length < 3) return false
            return na == nb || na.contains(nb) || nb.contains(na)
        }

        var updatedCount = 0
        db.withTransaction {
            val openMatches = (catalogDao.getMatchesByStatus("live") + catalogDao.getMatchesByStatus("upcoming"))
                .filter { it.id.startsWith("movi-") || it.id.startsWith("flw-") }
            if (openMatches.isEmpty()) return@withTransaction

            openMatches.forEach { entity ->
                val hit: SportScoreMatch = fetched.firstOrNull { ss ->
                    teamsMatch(entity.homeTeamName, ss.homeName) && teamsMatch(entity.awayTeamName, ss.awayName)
                } ?: return@forEach

                val nextStatus = when (hit.status) {
                    "inprogress" -> "live"
                    "finished" -> "finished"
                    else -> entity.status
                }
                val parsedMinute = hit.timer?.let { Regex("(\\d+)").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                val nextPStatus = when (hit.status) {
                    "inprogress" -> hit.timer ?: "LIVE"
                    "finished" -> "FT"
                    else -> entity.providerStatus
                }
                val nextHomeScore = hit.homeScore ?: entity.homeScore
                val nextAwayScore = hit.awayScore ?: entity.awayScore

                if (nextStatus != entity.status ||
                    nextHomeScore != entity.homeScore ||
                    nextAwayScore != entity.awayScore ||
                    parsedMinute != entity.minute ||
                    nextPStatus != entity.providerStatus
                ) {
                    catalogDao.updateMatch(
                        entity.copy(
                            status = nextStatus,
                            homeScore = nextHomeScore,
                            awayScore = nextAwayScore,
                            minute = parsedMinute ?: entity.minute,
                            providerStatus = nextPStatus
                        )
                    )
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    suspend fun tickLiveMatchesAndSettle() {
        ensureReady()
        val now = Instant.now()
        val nowIso = now.toString()

        db.withTransaction {
            val liveMatches = catalogDao.getMatchesByStatus("live")
                .filterNot { it.id.startsWith("movi-") || it.id.startsWith("flw-") }
            val updatedOdds = mutableListOf<OddLookupEntity>()

            liveMatches.forEach { entity ->
                val curMin = entity.minute ?: 1
                val nextMin = curMin + if (random.nextInt(3) == 0) 2 else 1
                var hScore = entity.homeScore ?: 0
                var aScore = entity.awayScore ?: 0
                val stats = WinPariDatabaseSeeder.parseStats(entity.statsJson) ?: MatchStats()
                val events = stats.events.toMutableList()
                var hShots = stats.homeShots
                var aShots = stats.awayShots
                var hOn = stats.homeShotsOnTarget
                var aOn = stats.awayShotsOnTarget
                var hCor = stats.homeCorners
                var aCor = stats.awayCorners
                var hYel = stats.homeYellowCards
                var aYel = stats.awayYellowCards

                val roll = random.nextInt(100)
                if (roll < 7) {
                    val homeScored = random.nextBoolean()
                    if (homeScored) {
                        hScore += 1
                        hShots += 1
                        hOn += 1
                        events.add(MatchEvent(nextMin.coerceAtMost(90), "home", "goal", "${entity.homeTeamName} #9", "Goal"))
                    } else {
                        aScore += 1
                        aShots += 1
                        aOn += 1
                        events.add(MatchEvent(nextMin.coerceAtMost(90), "away", "goal", "${entity.awayTeamName} #11", "Goal"))
                    }
                } else if (roll < 24) {
                    if (random.nextBoolean()) {
                        hShots += 1
                        if (random.nextBoolean()) hOn += 1
                    } else {
                        aShots += 1
                        if (random.nextBoolean()) aOn += 1
                    }
                } else if (roll < 32) {
                    if (random.nextBoolean()) hCor += 1 else aCor += 1
                } else if (roll < 36) {
                    if (random.nextBoolean()) {
                        hYel += 1
                        events.add(MatchEvent(nextMin.coerceAtMost(90), "home", "yellow_card", "${entity.homeTeamName} #5", "Caution"))
                    } else {
                        aYel += 1
                        events.add(MatchEvent(nextMin.coerceAtMost(90), "away", "yellow_card", "${entity.awayTeamName} #6", "Caution"))
                    }
                }

                val hPos = (stats.homePossession + (random.nextInt(3) - 1)).coerceIn(32, 68)
                val nextStats = stats.copy(
                    homePossession = hPos,
                    awayPossession = 100 - hPos,
                    homeShots = hShots,
                    awayShots = aShots,
                    homeShotsOnTarget = hOn,
                    awayShotsOnTarget = aOn,
                    homeCorners = hCor,
                    awayCorners = aCor,
                    homeYellowCards = hYel,
                    awayYellowCards = aYel,
                    events = events.sortedBy { it.minute }
                )

                val domainMatch = entity.toDomain()
                val nextMarkets = domainMatch.markets.map { mk ->
                    mk.copy(
                        odds = mk.odds.map { od ->
                            val drift = (random.nextInt(7) - 3) * 0.02
                            val newPrice = round2((od.price + drift).coerceIn(1.08, 12.0))
                            updatedOdds.add(
                                OddLookupEntity(
                                    oddId = od.id,
                                    matchId = entity.id,
                                    matchLabel = "${entity.homeTeamName} vs ${entity.awayTeamName}",
                                    marketName = mk.name,
                                    label = od.label,
                                    price = newPrice,
                                    sortOrder = od.sort,
                                    result = od.result
                                )
                            )
                            od.copy(price = newPrice)
                        }
                    )
                }

                val finished = nextMin >= 90
                val pStatus = when {
                    finished -> "FT"
                    nextMin >= 46 -> "2H"
                    else -> "1H"
                }
                catalogDao.updateMatch(
                    entity.copy(
                        status = if (finished) "finished" else "live",
                        minute = nextMin.coerceAtMost(90),
                        homeScore = hScore,
                        awayScore = aScore,
                        providerStatus = pStatus,
                        marketsJson = WinPariDatabaseSeeder.serializeMarkets(nextMarkets),
                        statsJson = WinPariDatabaseSeeder.serializeStats(nextStats)
                    )
                )
            }

            if (updatedOdds.isNotEmpty()) {
                catalogDao.insertOddLookups(updatedOdds)
            }

            // Ensure there is always at least 1 live match if all seeded live fixtures reached FT
            if (catalogDao.getMatchesByStatus("live").isEmpty()) {
                val nextUpcoming = catalogDao.getMatchesByStatus("upcoming")
                    .sortedBy { it.kickoffAt }
                    .firstOrNull()
                if (nextUpcoming != null) {
                    catalogDao.updateMatch(
                        nextUpcoming.copy(
                            status = "live",
                            kickoffAt = now.minus(5, ChronoUnit.MINUTES).toString(),
                            homeScore = 0,
                            awayScore = 0,
                            minute = 5,
                            providerStatus = "1H"
                        )
                    )
                }
            }

            // Settle pending bets whose legs match finished fixtures
            val settings = fetchSiteSettings()
            val pendingBets = bettingDao.getPendingBets()
            for (bet in pendingBets) {
                val arr = runCatching { JSONArray(bet.legsJson) }.getOrNull() ?: continue
                var changed = false
                val legResults = mutableListOf<Pair<String, Double>>() // (result, price)

                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    var res = l.optString("result", "pending")
                    val price = l.optDouble("price", 1.0)
                    val mId = l.optString("match_id")
                    val selLabel = l.optString("selection_label")
                    if (res == "pending" && mId.isNotBlank()) {
                        val match = catalogDao.getMatchById(mId)
                        if (match != null && match.status == "finished") {
                            res = evaluateSelectionOutcome(
                                selectionLabel = selLabel,
                                homeScore = match.homeScore ?: 0,
                                awayScore = match.awayScore ?: 0
                            )
                            l.put("result", res)
                            changed = true
                        }
                    }
                    legResults.add(res to price)
                }

                val allResolved = legResults.isNotEmpty() && legResults.none { it.first == "pending" }
                if (allResolved) {
                    val isFreeBet = bet.freeBetAmount > 0.0
                    val settledPayout = if (bet.betType == "system" && bet.systemK != null && bet.systemK > 0) {
                        val k = bet.systemK
                        val combos = combinationsOfPairs(legResults, k)
                        val unitStake = if (combos.isNotEmpty()) bet.stake / combos.size else 0.0
                        combos.sumOf { combo ->
                            if (combo.all { it.first == "won" || it.first == "void" }) {
                                val effectivePrices = combo.map { if (it.first == "void") 1.0 else it.second }
                                PayoutCalculator.calcPayout(unitStake, effectivePrices, settings.payoutConfig, isFreeBet = isFreeBet).payout
                            } else 0.0
                        }.let { round2(it) }
                    } else {
                        if (legResults.all { it.first == "won" || it.first == "void" }) {
                            val effectivePrices = legResults.map { if (it.first == "void") 1.0 else it.second }
                            val betDomain = bet.toDomain(emptyMap())
                            val distinctQual = betDomain.legs
                                .filter { it.result != "void" }
                                .groupBy { it.matchId.ifBlank { it.id } }
                                .count { (_, grp) ->
                                    grp.fold(1.0) { acc, l -> acc * l.price } >= settings.payoutConfig.bonusMinOdds
                                }
                            PayoutCalculator.calcPayout(
                                stake = bet.stake,
                                prices = effectivePrices,
                                cfg = settings.payoutConfig,
                                qualifyingLegsOverride = distinctQual,
                                isFreeBet = isFreeBet
                            ).payout
                        } else 0.0
                    }

                    val won = settledPayout > 0.0
                    bettingDao.updateBet(
                        bet.copy(
                            status = if (won) "won" else "lost",
                            payout = settledPayout,
                            settledAt = nowIso,
                            legsJson = arr.toString()
                        )
                    )
                    if (won) {
                        val w = walletDao.getByUserId(bet.userId)
                        if (w != null) {
                            val nextBal = round2(w.balance + settledPayout)
                            walletDao.upsert(w.copy(balance = nextBal))
                            walletDao.insertTransaction(
                                TransactionEntity(
                                    id = UUID.randomUUID().toString(),
                                    userId = bet.userId,
                                    type = "bet_win",
                                    status = "successful",
                                    amount = settledPayout,
                                    createdAt = nowIso,
                                    reference = "WIN-${bet.betCode ?: bet.id.take(6).uppercase(Locale.ROOT)}",
                                    provider = "Sportsbook",
                                    balanceAfter = nextBal,
                                    note = "Tiketi imeshinda"
                                )
                            )
                            walletDao.insertNotification(
                                AppNotificationEntity(
                                    id = UUID.randomUUID().toString(),
                                    userId = bet.userId,
                                    title = "Tiketi Imeshinda!",
                                    message = "Hongera! Mkeka #${bet.betCode ?: bet.id.take(6)} umeshinda ${w.currency} ${settledPayout.toLong()}.",
                                    category = "bet",
                                    read = false,
                                    createdAt = nowIso,
                                    targetRoute = "bet/${bet.id}"
                                )
                            )
                        }
                    }
                } else if (changed) {
                    bettingDao.updateBet(bet.copy(legsJson = arr.toString()))
                }
            }

            // Note: Pending KYC stays awaiting Admin (0626615508) review in Admin Console
        }
    }

    suspend fun cashoutBet(session: AuthSession, betId: String): Double {
        ensureReady()
        val nowIso = Instant.now().toString()
        val matchesMap = catalogDao.getPublishedMatches().associate { it.id to it.toDomain() }

        return db.withTransaction {
            val betEntity = bettingDao.getBetById(betId, session.userId)
                ?: throw IllegalArgumentException("Tiketi haikupatikana")
            if (betEntity.status != "pending") {
                throw IllegalStateException("Tiketi hii tayari imekamilika")
            }
            if (betEntity.freeBetAmount > 0.0) {
                throw IllegalStateException("Early Cash Out haipatikani kwa tiketi za Free Bet")
            }
            val betDomain = betEntity.toDomain(catalogDao.getPublishedMatches().associateBy { it.id })
            val quote = CashoutHelper.quoteForBet(betDomain, matchesMap)
                ?: throw IllegalStateException("Early Cash Out haipatikani kwa tiketi hii")

            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val nextBal = round2(w.balance + quote.offerAmount)
            walletDao.upsert(w.copy(balance = nextBal))

            bettingDao.updateBet(
                betEntity.copy(
                    status = "cashed_out",
                    payout = quote.offerAmount,
                    settledAt = nowIso
                )
            )

            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_win",
                    status = "successful",
                    amount = quote.offerAmount,
                    createdAt = nowIso,
                    reference = "CO-${betEntity.betCode ?: betId.take(6).uppercase(Locale.ROOT)}",
                    provider = "Early Cash Out",
                    balanceAfter = nextBal,
                    note = "Early Cash Out"
                )
            )
            walletDao.insertNotification(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    title = "Cash Out Imekamilika",
                    message = "Umepokea ${w.currency} ${quote.offerAmount.toLong()} kwa mkeka #${betEntity.betCode ?: betId.take(6)}.",
                    category = "cashout",
                    read = false,
                    createdAt = nowIso,
                    targetRoute = "bet/$betId"
                )
            )
            quote.offerAmount
        }
    }

    suspend fun fetchMatches(
        status: String? = null,
        sport: String? = null,
        leagueId: String? = null,
        search: String? = null,
        limit: Int? = null
    ): List<MatchRow> {
        ensureReady()
        val nowMillis = System.currentTimeMillis()
        var rows = catalogDao.getPublishedMatches()
            .map { it.toDomain() }
            .filter { m ->
                when (status) {
                    "live" -> m.status == "live" && MatchFilterHelper.isVisibleLiveMatch(m, nowMillis)
                    "upcoming" -> m.status == "upcoming" &&
                        (runCatching { Instant.parse(m.kickoffAt).toEpochMilli() }.getOrDefault(0L) > nowMillis)
                    else -> when (m.status) {
                        "live" -> MatchFilterHelper.isVisibleLiveMatch(m, nowMillis)
                        "upcoming" -> (runCatching { Instant.parse(m.kickoffAt).toEpochMilli() }.getOrDefault(0L) > nowMillis)
                        else -> false
                    }
                }
            }
            .filter { m -> sport.isNullOrBlank() || m.league.sport.slug == sport }
            .filter { m -> leagueId.isNullOrBlank() || m.league.id == leagueId }
            .map { m ->
                m.copy(
                    markets = m.markets.sortedBy { it.sort }.map { mk ->
                        mk.copy(odds = mk.odds.sortedBy { it.sort })
                    }
                )
            }
            .filter { m -> m.markets.any { mk -> mk.odds.any { od -> od.price > 1.0 } } }

        if (!search.isNullOrBlank()) {
            val term = search.trim().lowercase(Locale.ROOT)
            rows = rows.filter { m ->
                listOf(m.home.name, m.away.name, m.league.name, m.league.country ?: "")
                    .any { it.lowercase(Locale.ROOT).contains(term) }
            }
        }
        return if (limit != null) rows.take(limit) else rows
    }

    suspend fun fetchLeagueCatalogue(): List<League> {
        ensureReady()
        return catalogDao.getActiveLeagues().map { lg ->
            League(
                id = lg.id,
                name = lg.name,
                country = lg.country,
                sport = Sport(
                    id = lg.sportId,
                    name = lg.sportName,
                    slug = lg.sportSlug,
                    icon = lg.sportIcon
                )
            )
        }
    }

    suspend fun fetchSiteSettings(): SiteSettings {
        ensureReady()
        val s = catalogDao.getSiteSettings() ?: return SiteSettings()
        val rules = buildList {
            val arr = runCatching { JSONArray(s.bonusRulesJson) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(BonusRule(legs = o.optInt("legs"), pct = o.optDouble("pct")))
                }
            }
        }
        return SiteSettings(
            brandName = s.brandName,
            currency = s.currency,
            supportPhone = s.supportPhone,
            supportEmail = s.supportEmail,
            announcement = s.announcement,
            maintenanceMode = s.maintenanceMode,
            minStake = s.minStake,
            maxStake = s.maxStake,
            maxPayout = s.maxPayout,
            minDeposit = s.minDeposit,
            maxDeposit = s.maxDeposit,
            minWithdrawal = s.minWithdrawal,
            sonicpesaEnabled = s.sonicpesaEnabled,
            ablinerEnabled = s.ablinerEnabled,
            taifapayEnabled = s.taifapayEnabled,
            payoutConfig = PayoutConfig(
                taxRate = s.taxRate,
                taxIncludeBonus = s.taxIncludeBonus,
                bonusMinOdds = s.bonusMinOdds,
                bonusRules = rules,
                maxPayout = s.maxPayout
            ),
            footerTitle = s.footerTitle,
            footerMessageSw = s.footerMessageSw,
            footerMessageEn = s.footerMessageEn,
            footerBackSw = s.footerBackSw,
            footerBackEn = s.footerBackEn,
            stripText = s.stripText
        )
    }

    suspend fun fetchCasinoGames(): List<CasinoGame> {
        ensureReady()
        return catalogDao.getCasinoGames().map {
            CasinoGame(
                id = it.id,
                title = it.title,
                category = it.category,
                imageUrl = it.imageUrl,
                gameUrl = it.gameUrl
            )
        }
    }

    suspend fun fetchPromotions(): List<Promotion> {
        ensureReady()
        return catalogDao.getPromotions().map {
            Promotion(id = it.id, title = it.title, description = it.description, badge = it.badge)
        }
    }

    suspend fun fetchBonusCampaigns(): List<BonusCampaign> {
        ensureReady()
        val now = Instant.now()
        return catalogDao.getBonusCampaigns()
            .filter { c ->
                val afterStart = c.startsAt == null || runCatching { !now.isBefore(Instant.parse(c.startsAt)) }.getOrDefault(true)
                val beforeEnd = c.endsAt == null || runCatching { !now.isAfter(Instant.parse(c.endsAt)) }.getOrDefault(true)
                afterStart && beforeEnd
            }
            .map { c ->
                BonusCampaign(
                    id = c.id,
                    title = c.title,
                    description = c.description,
                    kind = c.kind,
                    depositPct = c.depositPct,
                    fixedAmount = c.fixedAmount,
                    maxBonus = c.maxBonus,
                    minDeposit = c.minDeposit,
                    wageringMultiplier = c.wageringMultiplier,
                    expiryDays = c.expiryDays,
                    terms = c.terms,
                    startsAt = c.startsAt,
                    endsAt = c.endsAt
                )
            }
    }

    suspend fun signIn(phoneInput: String, pin: String, country: CountryCode): AuthSession {
        ensureReady()
        val intl = CountryHelper.normalizeCountryPhone(phoneInput, country)
            ?: throw IllegalArgumentException("Weka namba sahihi ya ${country.displayName}")
        var user = userDao.getByPhone(intl)
            ?: throw IllegalArgumentException("Akaunti haipo. Tafadhali jisajili kwanza.")
        if (hashPin(pin, user.pinSalt) != user.pinHash) {
            throw IllegalArgumentException("Namba au password (PIN) si sahihi.")
        }
        if (PhoneAuthHelper.isAdminPhone(user.phone) && !user.rolesJson.contains("admin")) {
            user = user.copy(rolesJson = "[\"user\",\"admin\"]")
            userDao.update(user)
        }
        ensureWelcomeVoucher(user.userId)
        return user.toAuthSession()
    }

    suspend fun signUp(
        phoneInput: String,
        pin: String,
        confirmPin: String,
        promoCode: String,
        ageConfirmed: Boolean,
        country: CountryCode
    ): AuthSession {
        ensureReady()
        if (!ageConfirmed) throw IllegalArgumentException("Lazima uwe na miaka 18 au zaidi")
        if (!Regex("^\\d{4}$").matches(pin)) throw IllegalArgumentException("Password iwe tarakimu 4")
        if (pin != confirmPin) throw IllegalArgumentException("Password hazifanani")
        val intl = CountryHelper.normalizeCountryPhone(phoneInput, country)
            ?: throw IllegalArgumentException("Weka namba sahihi ya ${country.displayName}")

        if (userDao.getByPhone(intl) != null) {
            throw IllegalArgumentException("Namba hii tayari imesajiliwa. Tafadhali ingia.")
        }

        val trimmedPromo = promoCode.trim().uppercase(Locale.ROOT)
        if (trimmedPromo.isNotEmpty()) {
            if (!Regex("^[A-Z0-9_-]{3,20}$").matches(trimmedPromo)) {
                throw IllegalArgumentException("Promo code si sahihi")
            }
            val agentPromo = bettingDao.getAgentByPromo(trimmedPromo)
            val bonusPromo = catalogDao.getBonusCampaignByPromo(trimmedPromo)
            if (agentPromo == null && bonusPromo == null) {
                throw IllegalArgumentException("Promo code si sahihi au imesitishwa")
            }
        }

        val userId = UUID.randomUUID().toString()
        val salt = generateSalt()
        val now = Instant.now()
        val nowIso = now.toString()
        val isAdminUser = PhoneAuthHelper.isAdminPhone(intl)
        val user = UserEntity(
            userId = userId,
            phone = intl,
            countryCode = country.code,
            pinSalt = salt,
            pinHash = hashPin(pin, salt),
            email = PhoneAuthHelper.phoneToEmail(intl),
            promoCodeUsed = trimmedPromo.ifEmpty { null },
            rolesJson = if (isAdminUser) "[\"user\",\"admin\"]" else "[\"user\"]",
            kycUnlocked = false,
            kycStatus = "not_verified",
            createdAt = nowIso
        )
        val wallet = WalletEntity(
            userId = userId,
            balance = 0.0,
            bonusBalance = 0.0,
            currency = country.currency
        )

        db.withTransaction {
            userDao.insert(user)
            walletDao.upsert(wallet)
            bettingDao.upsertFreeBetVoucher(
                FreeBetVoucherEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Welcome Free Bet",
                    amount = 2_000.0,
                    minLegs = 2,
                    minOdds = 1.5,
                    status = "available",
                    expiresAt = now.plus(14, ChronoUnit.DAYS).toString(),
                    createdAt = nowIso
                )
            )
            walletDao.insertNotification(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Karibu WinPari! Free Bet TZS 2,000",
                    message = "Umepata vocha ya Free Bet TZS 2,000. Itumie kwenye Betslip (mechi 2+).",
                    category = "bet",
                    read = false,
                    createdAt = nowIso,
                    targetRoute = "betslip"
                )
            )
        }
        return user.toAuthSession()
    }

    private suspend fun ensureWelcomeVoucher(userId: String) {
        val existing = bettingDao.getFreeBetVouchers(userId)
        if (existing.isEmpty()) {
            val now = Instant.now()
            bettingDao.upsertFreeBetVoucher(
                FreeBetVoucherEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    title = "Welcome Free Bet",
                    amount = 2_000.0,
                    minLegs = 2,
                    minOdds = 1.5,
                    status = "available",
                    expiresAt = now.plus(14, ChronoUnit.DAYS).toString(),
                    createdAt = now.toString()
                )
            )
        }
    }

    suspend fun fetchWallet(session: AuthSession): WalletInfo? {
        ensureReady()
        val w = walletDao.getByUserId(session.userId) ?: return null
        return WalletInfo(balance = w.balance, bonusBalance = w.bonusBalance, currency = w.currency)
    }

    suspend fun fetchMyLimits(session: AuthSession): CountryLimits? {
        ensureReady()
        val user = userDao.getById(session.userId)
        val code = user?.countryCode ?: CountryHelper.countryFromPhone(session.phone).code
        val lim = walletDao.getCountryLimit(code) ?: walletDao.getCountryLimit("TZ") ?: return null
        return CountryLimits(
            country = CountryCode.fromCode(lim.countryCode),
            currency = lim.currency,
            minStake = lim.minStake,
            maxStake = lim.maxStake,
            minDeposit = lim.minDeposit,
            maxDeposit = lim.maxDeposit,
            minWithdrawal = lim.minWithdrawal,
            maxWithdrawal = lim.maxWithdrawal,
            enabled = lim.enabled
        )
    }

    suspend fun fetchTransactions(session: AuthSession): List<StatementRow> {
        ensureReady()
        return walletDao.getTransactions(session.userId).map { tx ->
            StatementRow(
                id = tx.id,
                type = tx.type,
                status = tx.status,
                amount = tx.amount,
                createdAt = tx.createdAt,
                reference = tx.reference,
                provider = tx.provider,
                balanceAfter = tx.balanceAfter,
                note = tx.note,
                withdrawalStatus = tx.withdrawalStatus
            )
        }
    }

    suspend fun depositLocalFunds(
        session: AuthSession,
        amount: Double,
        phone: String,
        provider: String
    ): Double {
        ensureReady()
        val settings = fetchSiteSettings()
        val limits = fetchMyLimits(session)
        val minD = limits?.minDeposit ?: settings.minDeposit
        val maxD = limits?.maxDeposit ?: settings.maxDeposit
        if (!amount.isFinite() || amount < minD || amount > maxD) {
            throw IllegalArgumentException("Kiasi kiwe kati ya ${minD.toLong()} na ${maxD.toLong()}")
        }
        val eatZone = ZoneId.of("Africa/Dar_es_Salaam")
        val now = Instant.now()
        val nowIso = now.toString()
        val todayStartIso = LocalDate.now(eatZone).atStartOfDay(eatZone).toInstant().toString()
        val weekStartIso = LocalDate.now(eatZone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(eatZone).toInstant().toString()
        val ref = "LOC-${System.currentTimeMillis().toString().takeLast(8)}"

        return db.withTransaction {
            val rLimits = walletDao.getResponsibleLimits(session.userId)
            rLimits?.coolOffUntilIso?.let { cool ->
                val coolInstant = runCatching { Instant.parse(cool) }.getOrNull()
                if (coolInstant != null && now.isBefore(coolInstant)) {
                    throw IllegalStateException("Akaunti iko kwenye muda wa mapumziko hadi ${cool.take(10)}")
                }
            }
            rLimits?.dailyDepositCap?.let { cap ->
                val todaySum = walletDao.sumDepositsSince(session.userId, todayStartIso)
                if (todaySum + amount > cap) {
                    throw IllegalArgumentException("Umevuka kikomo chako cha amana kwa siku (${cap.toLong()})")
                }
            }
            rLimits?.weeklyDepositCap?.let { cap ->
                val weekSum = walletDao.sumDepositsSince(session.userId, weekStartIso)
                if (weekSum + amount > cap) {
                    throw IllegalArgumentException("Umevuka kikomo chako cha amana kwa wiki (${cap.toLong()})")
                }
            }

            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val newBal = round2(w.balance + amount)
            walletDao.upsert(w.copy(balance = newBal))
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "deposit",
                    status = "successful",
                    amount = amount,
                    createdAt = nowIso,
                    reference = ref,
                    provider = provider,
                    balanceAfter = newBal,
                    note = "Local Room wallet credit ($phone)"
                )
            )
            walletDao.insertNotification(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    title = "Amana Imethibitishwa",
                    message = "${w.currency} ${amount.toLong()} imeongezwa kwenye salio lako kupitia $provider.",
                    category = "deposit",
                    read = false,
                    createdAt = nowIso,
                    targetRoute = "wallet"
                )
            )
            // Unlock KYC on successful deposit
            userDao.getById(session.userId)?.let { u ->
                if (!u.kycUnlocked) {
                    userDao.update(u.copy(kycUnlocked = true))
                }
            }
            newBal
        }
    }

    suspend fun requestWithdrawal(
        session: AuthSession,
        amount: Double,
        phone: String,
        provider: String
    ): String {
        ensureReady()
        val limits = fetchMyLimits(session)
        val minW = limits?.minWithdrawal ?: 2_000.0
        val maxW = limits?.maxWithdrawal ?: 15_000_000.0
        if (!amount.isFinite() || amount < minW) {
            throw IllegalArgumentException("Kiwango cha chini cha kutoa ni ${minW.toLong()}")
        }
        val eatZone = ZoneId.of("Africa/Dar_es_Salaam")
        val dayStartIso = LocalDate.now(eatZone).atStartOfDay(eatZone).toInstant().toString()
        val nowIso = Instant.now().toString()
        val txId = UUID.randomUUID().toString()
        val ref = "WD-${System.currentTimeMillis().toString().takeLast(8)}"

        db.withTransaction {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (amount > w.balance) {
                throw IllegalArgumentException("Salio halitoshi")
            }
            val withdrawnToday = walletDao.sumWithdrawalsSince(session.userId, dayStartIso)
            if (withdrawnToday + amount > maxW) {
                throw IllegalArgumentException("Umefikia kikomo cha kutoa kwa siku (${maxW.toLong()} ${w.currency})")
            }
            val newBal = round2(w.balance - amount)
            walletDao.upsert(w.copy(balance = newBal))
            walletDao.insertTransaction(
                TransactionEntity(
                    id = txId,
                    userId = session.userId,
                    type = "withdrawal",
                    status = "pending",
                    amount = -amount,
                    createdAt = nowIso,
                    reference = ref,
                    provider = "$provider ($phone)",
                    balanceAfter = newBal,
                    note = "Ombi la kutoa pesa limehifadhiwa",
                    withdrawalStatus = "pending"
                )
            )
        }
        return txId
    }

    suspend fun placeBet(
        session: AuthSession,
        selections: List<Selection>,
        stake: Double,
        acceptChanges: Boolean,
        requestId: String,
        systemK: Int? = null,
        freeBetVoucherId: String? = null
    ): String {
        ensureReady()
        if (selections.isEmpty()) throw IllegalArgumentException("Chagua mechi angalau moja")
        val existing = bettingDao.getBetByRequestId(requestId)
        if (existing != null) return existing.id

        val settings = fetchSiteSettings()
        val limits = fetchMyLimits(session)
        val minStake = limits?.minStake ?: settings.minStake
        val maxStake = limits?.maxStake ?: settings.maxStake

        val voucher = if (!freeBetVoucherId.isNullOrBlank()) {
            val v = bettingDao.getFreeBetVoucherById(freeBetVoucherId, session.userId)
                ?: throw IllegalArgumentException("Vocha ya Free Bet haikupatikana")
            if (v.status != "available") throw IllegalStateException("Vocha hii tayari imetumika")
            v
        } else null

        val effectiveStake = voucher?.amount ?: stake
        if (voucher == null && (!effectiveStake.isFinite() || effectiveStake < minStake || effectiveStake > maxStake)) {
            throw IllegalArgumentException("Dau liwe kati ya ${minStake.toLong()} na ${maxStake.toLong()}")
        }

        val oddIds = selections.map { it.oddId }
        val latestMap = catalogDao.getOddsByIds(oddIds).associateBy { it.oddId }
        if (!acceptChanges) {
            val changed = selections.any { sel ->
                val latest = latestMap[sel.oddId]?.price ?: return@any true
                abs(latest - sel.price) > 0.001
            }
            if (changed) throw IllegalStateException("ODDS_CHANGED")
        }

        val resolvedSelections = selections.map { sel ->
            val od = latestMap[sel.oddId]
            if (od != null) sel.copy(price = od.price) else sel
        }

        val distinctMatchCount = resolvedSelections.map { it.matchId }.distinct().size
        val qualAccaLegs = PayoutCalculator.qualifyingMatchLegs(resolvedSelections, settings.payoutConfig.bonusMinOdds)

        val isSystem = voucher == null && systemK != null && resolvedSelections.size >= 3 && systemK in 2 until resolvedSelections.size
        val prices = resolvedSelections.map { it.price }
        val payout = if (isSystem) {
            val k = systemK!!
            val combos = SystemBetCalculator.combinations(prices, k)
            val unitStake = effectiveStake / combos.size.coerceAtLeast(1)
            val comboPayouts = combos.map { PayoutCalculator.calcPayout(unitStake, it, settings.payoutConfig) }
            val maxWin = round2(comboPayouts.sumOf { it.payout }.coerceAtMost(settings.maxPayout))
            val totalBonus = round2(comboPayouts.sumOf { it.bonus })
            val totalTax = round2(comboPayouts.sumOf { it.tax })
            val effOdds = round2(maxWin / effectiveStake.coerceAtLeast(1.0))
            PayoutCalculator.calcPayout(effectiveStake, prices, settings.payoutConfig).copy(
                totalOdds = effOdds,
                gross = round2(comboPayouts.sumOf { it.gross }),
                bonus = totalBonus,
                tax = totalTax,
                payout = maxWin
            )
        } else {
            PayoutCalculator.calcPayout(
                stake = effectiveStake,
                prices = prices,
                cfg = settings.payoutConfig,
                qualifyingLegsOverride = qualAccaLegs,
                isFreeBet = voucher != null
            )
        }

        if (voucher != null) {
            if (distinctMatchCount < voucher.minLegs) {
                throw IllegalArgumentException("Vocha hii inahitaji mechi angalau ${voucher.minLegs}")
            }
            if (payout.totalOdds < voucher.minOdds) {
                throw IllegalArgumentException("Odds za jumla zifike ${voucher.minOdds} kutumia Free Bet")
            }
        }

        val betId = UUID.randomUUID().toString()
        val now = Instant.now()
        val nowIso = now.toString()
        val eatZone = ZoneId.of("Africa/Dar_es_Salaam")
        val todayStartIso = LocalDate.now(eatZone).atStartOfDay(eatZone).toInstant().toString()

        val userProfile = userDao.getById(session.userId)
        val userWalletInitial = walletDao.getByUserId(session.userId)
        val countryPrefix = TicketCodeHelper.resolveCountryPrefix(
            countryCode = userProfile?.countryCode,
            currency = userWalletInitial?.currency ?: settings.currency
        )

        var betCode = TicketCodeHelper.generateNumericTicketId(random)
        var codeAttempts = 0
        while (bettingDao.getBetByTicketCode(betCode) != null && codeAttempts < 8) {
            betCode = TicketCodeHelper.generateNumericTicketId(random)
            codeAttempts++
        }

        var verificationCode = TicketCodeHelper.generateVerificationCode(countryPrefix, random)
        var verAttempts = 0
        while (bettingDao.getBetByVerificationCode(verificationCode) != null && verAttempts < 12) {
            verificationCode = TicketCodeHelper.generateVerificationCode(countryPrefix, random)
            verAttempts++
        }

        val legsArr = JSONArray()
        resolvedSelections.forEachIndexed { idx, sel ->
            legsArr.put(
                JSONObject().apply {
                    put("id", "$betId-leg-$idx")
                    put("odd_id", sel.oddId)
                    put("match_id", sel.matchId)
                    put("price", sel.price)
                    put("selection_label", sel.label)
                    put("market_name", sel.marketName)
                    put("match_label", sel.matchLabel)
                    put("result", "pending")
                }
            )
        }

        db.withTransaction {
            val rLimits = walletDao.getResponsibleLimits(session.userId)
            rLimits?.coolOffUntilIso?.let { cool ->
                val coolInstant = runCatching { Instant.parse(cool) }.getOrNull()
                if (coolInstant != null && now.isBefore(coolInstant)) {
                    throw IllegalStateException("Akaunti iko kwenye muda wa mapumziko (cool-off)")
                }
            }
            if (voucher == null) {
                rLimits?.dailyLossLimit?.let { lossCap ->
                    val stakesToday = walletDao.sumStakeSince(session.userId, todayStartIso)
                    val winsToday = walletDao.sumWinsSince(session.userId, todayStartIso)
                    val netLossToday = (stakesToday - winsToday).coerceAtLeast(0.0)
                    if (netLossToday + effectiveStake > lossCap) {
                        throw IllegalArgumentException("Umefikia kikomo chako cha matumizi/hasara ya siku (${lossCap.toLong()})")
                    }
                }
            }

            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val newBal = if (voucher == null) {
                if (effectiveStake > w.balance) {
                    throw IllegalArgumentException("Salio halitoshi kuweka dau hili")
                }
                val next = round2(w.balance - effectiveStake)
                walletDao.upsert(w.copy(balance = next))
                next
            } else {
                bettingDao.upsertFreeBetVoucher(voucher.copy(status = "used"))
                w.balance
            }

            bettingDao.insertBet(
                BetEntity(
                    id = betId,
                    userId = session.userId,
                    betCode = betCode,
                    verificationCode = verificationCode,
                    countryPrefix = countryPrefix,
                    betType = when {
                        isSystem -> "system"
                        resolvedSelections.size > 1 -> "multiple"
                        else -> "single"
                    },
                    status = "pending",
                    stake = effectiveStake,
                    totalOdds = payout.totalOdds,
                    legsCount = resolvedSelections.size,
                    grossWin = payout.gross,
                    winBonus = payout.bonus,
                    bonusPct = payout.bonusPct,
                    tax = payout.tax,
                    taxRate = payout.taxRate,
                    finalPayout = payout.payout,
                    payout = 0.0,
                    placedAt = nowIso,
                    settledAt = null,
                    requestId = requestId,
                    legsJson = legsArr.toString(),
                    systemK = if (isSystem) systemK else null,
                    freeBetAmount = voucher?.amount ?: 0.0
                )
            )

            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = if (voucher == null) -effectiveStake else 0.0,
                    createdAt = nowIso,
                    reference = "BET-$betCode",
                    provider = when {
                        voucher != null -> "Free Bet (${voucher.title})"
                        isSystem -> "System ${systemK}/${resolvedSelections.size}"
                        distinctMatchCount < resolvedSelections.size -> "Bet Builder"
                        else -> "Sportsbook"
                    },
                    balanceAfter = newBal,
                    note = "${resolvedSelections.size} selections"
                )
            )

            if (voucher == null) {
                bettingDao.getBonusClaims(session.userId)
                    .filter { it.status == "active" }
                    .forEach { claim ->
                        val nextWagered = round2(claim.wagered + effectiveStake)
                        bettingDao.upsertBonusClaim(claim.copy(wagered = nextWagered))
                    }
            }
        }
        return betId
    }

    suspend fun fetchLatestOdds(oddIds: List<String>): Map<String, Double> {
        ensureReady()
        if (oddIds.isEmpty()) return emptyMap()
        return catalogDao.getOddsByIds(oddIds).associate { it.oddId to it.price }
    }

    suspend fun createBookingCode(session: AuthSession?, oddIds: List<String>, save: Boolean): String {
        ensureReady()
        if (oddIds.isEmpty()) throw IllegalArgumentException("Mkeka hauna machaguo")
        val code = generateCode(6)
        val arr = JSONArray()
        oddIds.forEach { arr.put(it) }
        bettingDao.upsertBookingCode(
            BookingCodeEntity(
                code = code,
                userId = session?.userId,
                oddIdsJson = arr.toString(),
                saved = save && session != null,
                createdAt = Instant.now().toString()
            )
        )
        return code
    }

    suspend fun loadBookingCode(code: String): List<Selection> {
        ensureReady()
        val entry = bettingDao.getBookingCode(code.trim().uppercase(Locale.ROOT)) ?: return emptyList()
        val arr = JSONArray(entry.oddIdsJson)
        val oddIds = buildList {
            for (i in 0 until arr.length()) add(arr.getString(i))
        }
        if (oddIds.isEmpty()) return emptyList()
        val nowMillis = System.currentTimeMillis()
        val oddsMap = catalogDao.getOddsByIds(oddIds).associateBy { it.oddId }
        val activeMatchIds = catalogDao.getPublishedMatches()
            .filter { m ->
                val ko = runCatching { Instant.parse(m.kickoffAt).toEpochMilli() }.getOrDefault(0L)
                m.status == "upcoming" && ko > nowMillis
            }
            .map { it.id }
            .toSet()

        return oddIds.mapNotNull { oid ->
            val od = oddsMap[oid] ?: return@mapNotNull null
            if (od.matchId !in activeMatchIds) return@mapNotNull null
            Selection(
                oddId = od.oddId,
                matchId = od.matchId,
                matchLabel = od.matchLabel,
                marketName = od.marketName,
                label = od.label,
                price = od.price
            )
        }
    }

    suspend fun fetchSavedSlips(session: AuthSession): List<SavedSlip> {
        ensureReady()
        return bettingDao.getSavedSlips(session.userId).map { slip ->
            val arr = JSONArray(slip.oddIdsJson)
            val ids = buildList {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
            SavedSlip(code = slip.code, oddIds = ids, createdAt = slip.createdAt)
        }
    }

    suspend fun fetchMyBets(session: AuthSession, openOnly: Boolean, statusFilter: String): List<BetRow> {
        ensureReady()
        val allBets = bettingDao.getBetsForUser(session.userId)
        val filtered = when {
            openOnly -> allBets.filter { it.status == "pending" }
            statusFilter != "all" -> allBets.filter { it.status == statusFilter }
            else -> allBets.filter { it.status != "pending" }
        }
        val matchesMap = catalogDao.getPublishedMatches().associateBy { it.id }
        val holder = TicketCodeHelper.maskPhonePublic(userDao.getById(session.userId)?.phone)
        return filtered.map { it.toDomain(matchesMap, holder) }
    }

    suspend fun fetchBet(session: AuthSession, betId: String): BetRow? {
        ensureReady()
        val b = bettingDao.getBetById(betId, session.userId) ?: return null
        val matchesMap = catalogDao.getPublishedMatches().associateBy { it.id }
        val holder = TicketCodeHelper.maskPhonePublic(userDao.getById(session.userId)?.phone)
        return b.toDomain(matchesMap, holder)
    }

    suspend fun verifyBetByCode(codeInput: String): VerifiedBetSlip? {
        ensureReady()
        val clean = codeInput.trim().uppercase(Locale.ROOT)
        if (clean.length < 6) return null
        // Exact match only on verificationCode so public callers cannot enumerate slips
        val entity = bettingDao.getBetByVerificationCode(clean) ?: return null
        val matchesMap = catalogDao.getPublishedMatches().associateBy { it.id }
        val holder = TicketCodeHelper.maskPhonePublic(userDao.getById(entity.userId)?.phone)
        val bet = entity.toDomain(matchesMap, holder)
        val prefix = bet.countryPrefix.ifBlank {
            TicketCodeHelper.resolveCountryPrefix(clean.take(2), null)
        }
        return VerifiedBetSlip(
            ticketId = bet.betCode ?: bet.id.take(8),
            verificationCode = bet.verificationCode,
            countryCode = prefix,
            countryName = TicketCodeHelper.countryNameFromPrefix(prefix),
            holderLabel = bet.holderLabel,
            betType = bet.betType,
            status = bet.status,
            stake = bet.stake,
            totalOdds = bet.totalOdds,
            winBonus = bet.winBonus,
            finalPayout = bet.finalPayout,
            payout = bet.payout,
            freeBetAmount = bet.freeBetAmount,
            placedAt = bet.placedAt,
            settledAt = bet.settledAt,
            legs = bet.legs
        )
    }

    suspend fun createWinningShareToken(session: AuthSession, betId: String): String {
        ensureReady()
        val bet = bettingDao.getBetById(betId, session.userId)
            ?: throw IllegalArgumentException("Tiketi haipatikani")
        if (bet.status != "won") throw IllegalArgumentException("Ni tiketi zilizoshinda pekee")
        val existing = bettingDao.getShareForBet(betId, session.userId)
        if (existing != null) return existing.token
        val token = UUID.randomUUID().toString().replace("-", "").take(16)
        bettingDao.insertShare(
            WinningShareEntity(
                token = token,
                betId = betId,
                userId = session.userId,
                createdAt = Instant.now().toString()
            )
        )
        return token
    }

    suspend fun fetchMyBonuses(session: AuthSession): List<BonusProgress> {
        ensureReady()
        return bettingDao.getBonusClaims(session.userId).map { c ->
            BonusProgress(
                claimId = c.claimId,
                title = c.title,
                amount = c.amount,
                status = c.status,
                expiresAt = c.expiresAt,
                wagered = c.wagered,
                wageringRequired = c.wageringRequired
            )
        }
    }

    suspend fun claimBonus(session: AuthSession, campaignId: String?, promoCode: String?): Double {
        ensureReady()
        val campaign = when {
            !campaignId.isNullOrBlank() -> catalogDao.getBonusCampaignById(campaignId)
            !promoCode.isNullOrBlank() -> catalogDao.getBonusCampaignByPromo(promoCode.trim().uppercase(Locale.ROOT))
            else -> null
        } ?: throw IllegalArgumentException("Ofa au promo code haikupatikana")

        val already = bettingDao.getBonusClaimByCampaign(session.userId, campaign.id)
        if (already != null) {
            throw IllegalArgumentException("Tayari umeshachukua bonasi hii")
        }

        val amount = if (campaign.fixedAmount > 0.0) campaign.fixedAmount else campaign.maxBonus.coerceAtLeast(2_000.0)
        val reqWager = round2(amount * campaign.wageringMultiplier.coerceAtLeast(1.0))
        val now = Instant.now()
        val expiresAt = now.plus(campaign.expiryDays.toLong(), ChronoUnit.DAYS).toString()

        db.withTransaction {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val newBonusBal = round2(w.bonusBalance + amount)
            walletDao.upsert(w.copy(bonusBalance = newBonusBal))
            bettingDao.upsertBonusClaim(
                BonusClaimEntity(
                    claimId = UUID.randomUUID().toString(),
                    userId = session.userId,
                    campaignId = campaign.id,
                    title = campaign.title,
                    amount = amount,
                    status = "active",
                    expiresAt = expiresAt,
                    wagered = 0.0,
                    wageringRequired = reqWager,
                    createdAt = now.toString()
                )
            )
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bonus",
                    status = "successful",
                    amount = amount,
                    createdAt = now.toString(),
                    reference = "BON-${campaign.promoCode ?: campaign.id.takeLast(6).uppercase(Locale.ROOT)}",
                    provider = "Bonasi",
                    balanceAfter = w.balance,
                    note = campaign.title
                )
            )
        }
        return amount
    }

    suspend fun releaseBonus(session: AuthSession, claimId: String): String {
        ensureReady()
        return db.withTransaction {
            val claim = bettingDao.getBonusClaimById(claimId, session.userId)
                ?: throw IllegalArgumentException("Bonasi haikupatikana")
            if (claim.status != "active") return@withTransaction claim.status

            val now = Instant.now()
            val expired = runCatching { now.isAfter(Instant.parse(claim.expiresAt)) }.getOrDefault(false)
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (expired) {
                bettingDao.upsertBonusClaim(claim.copy(status = "expired"))
                walletDao.upsert(w.copy(bonusBalance = round2((w.bonusBalance - claim.amount).coerceAtLeast(0.0))))
                return@withTransaction "expired"
            }
            if (claim.wagered < claim.wageringRequired) {
                throw IllegalArgumentException("Kamilisha masharti ya mzunguko kwanza")
            }

            val nextCash = round2(w.balance + claim.amount)
            val nextBonus = round2((w.bonusBalance - claim.amount).coerceAtLeast(0.0))
            walletDao.upsert(w.copy(balance = nextCash, bonusBalance = nextBonus))
            bettingDao.upsertBonusClaim(claim.copy(status = "completed"))
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bonus",
                    status = "successful",
                    amount = claim.amount,
                    createdAt = now.toString(),
                    reference = "REL-${claimId.take(6).uppercase(Locale.ROOT)}",
                    provider = "Bonasi",
                    balanceAfter = nextCash,
                    note = "Imebadilishwa kuwa pesa taslimu"
                )
            )
            "completed"
        }
    }

    suspend fun aviatorHistory(session: AuthSession): List<AviatorRound> {
        ensureReady()
        val nowMillis = System.currentTimeMillis()
        val rounds = bettingDao.getAviatorRounds(session.userId)
        return rounds.map { r ->
            val current = evaluateAviatorRoundIfExpired(r, nowMillis)
            AviatorRound(
                id = current.id,
                stake = current.stake,
                status = current.status,
                payout = current.payout,
                cashoutMultiplier = current.cashoutMultiplier,
                crashPoint = if (current.status == "flying") null else current.crashPoint,
                serverSeedHash = current.serverSeedHash.ifBlank { AviatorLogic.fairHash(current.id, current.crashPoint) },
                gameId = current.gameId.ifBlank { "cg-aviator" }
            )
        }
    }

    suspend fun aviatorStart(session: AuthSession, stake: Double, gameTitle: String = "Aviator"): String {
        ensureReady()
        val settings = fetchSiteSettings()
        if (!stake.isFinite() || stake < settings.minStake || stake > settings.maxStake) {
            throw IllegalArgumentException("Dau liwe kati ya ${settings.minStake.toLong()} na ${settings.maxStake.toLong()}")
        }
        val roundId = UUID.randomUUID().toString()
        val nowMillis = System.currentTimeMillis()
        val nowIso = Instant.ofEpochMilli(nowMillis).toString()

        db.withTransaction {
            val active = bettingDao.getActiveAviatorRound(session.userId)
            if (active != null) {
                val evaluated = evaluateAviatorRoundIfExpired(active, nowMillis)
                if (evaluated.status == "flying") {
                    throw IllegalStateException("Kuna mchezo unaoendelea kwa sasa")
                }
            }
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (stake > w.balance) {
                throw IllegalArgumentException("Salio halitoshi")
            }
            val newBal = round2(w.balance - stake)
            walletDao.upsert(w.copy(balance = newBal))

            val crashPoint = generateCrashPoint()
            val seedHash = AviatorLogic.fairHash(roundId, crashPoint)
            val resolvedGameId = if (gameTitle.contains("JetX", ignoreCase = true)) "cg-jetx" else "cg-aviator"
            bettingDao.upsertAviatorRound(
                AviatorRoundEntity(
                    id = roundId,
                    userId = session.userId,
                    stake = stake,
                    status = "flying",
                    payout = 0.0,
                    cashoutMultiplier = null,
                    crashPoint = crashPoint,
                    startedAtMillis = nowMillis,
                    settledAtMillis = null,
                    serverSeedHash = seedHash,
                    gameId = resolvedGameId,
                    gameTitle = gameTitle
                )
            )
            val prefix = if (resolvedGameId == "cg-jetx") "JTX" else "AVT"
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = -stake,
                    createdAt = nowIso,
                    reference = "$prefix-${roundId.take(6).uppercase(Locale.ROOT)}",
                    provider = gameTitle,
                    balanceAfter = newBal,
                    note = "$gameTitle stake"
                )
            )
            bettingDao.getBonusClaims(session.userId)
                .filter { it.status == "active" }
                .forEach { claim ->
                    bettingDao.upsertBonusClaim(claim.copy(wagered = round2(claim.wagered + stake)))
                }
        }
        return roundId
    }

    suspend fun aviatorStatus(session: AuthSession, roundId: String): AviatorStatus {
        ensureReady()
        val round = bettingDao.getAviatorRound(roundId, session.userId)
            ?: throw IllegalArgumentException("Mchezo haupo")
        val nowMillis = System.currentTimeMillis()
        val updated = evaluateAviatorRoundIfExpired(round, nowMillis)
        return when (updated.status) {
            "flying" -> {
                val mult = multiplierAt(nowMillis - updated.startedAtMillis)
                AviatorStatus(status = "flying", multiplier = mult, flewAway = false)
            }
            "cashed" -> {
                val liveMult = multiplierAt(nowMillis - updated.startedAtMillis)
                val reachedCrash = liveMult >= updated.crashPoint
                AviatorStatus(
                    status = "cashed",
                    multiplier = if (reachedCrash) updated.crashPoint else liveMult,
                    cashoutMultiplier = updated.cashoutMultiplier,
                    payout = updated.payout,
                    crashPoint = if (reachedCrash) updated.crashPoint else null,
                    flewAway = reachedCrash
                )
            }
            else -> {
                AviatorStatus(
                    status = updated.status,
                    multiplier = updated.crashPoint,
                    cashoutMultiplier = updated.cashoutMultiplier,
                    payout = updated.payout,
                    crashPoint = updated.crashPoint,
                    flewAway = true
                )
            }
        }
    }

    suspend fun aviatorCashout(session: AuthSession, roundId: String, gameTitle: String = "Aviator"): AviatorStatus {
        ensureReady()
        val nowMillis = System.currentTimeMillis()
        val nowIso = Instant.ofEpochMilli(nowMillis).toString()
        val maxPayout = fetchSiteSettings().maxPayout

        return db.withTransaction {
            val round = bettingDao.getAviatorRound(roundId, session.userId)
                ?: throw IllegalArgumentException("Mchezo haupo")
            val effectiveTitle = round.gameTitle.ifBlank { gameTitle }
            val effectiveGameId = round.gameId.ifBlank { if (effectiveTitle.contains("JetX", ignoreCase = true)) "cg-jetx" else "cg-aviator" }

            if (round.status != "flying") {
                val liveMult = multiplierAt(nowMillis - round.startedAtMillis)
                val reachedCrash = liveMult >= round.crashPoint
                return@withTransaction AviatorStatus(
                    status = round.status,
                    multiplier = if (reachedCrash) round.crashPoint else liveMult,
                    cashoutMultiplier = round.cashoutMultiplier,
                    payout = round.payout,
                    crashPoint = if (reachedCrash) round.crashPoint else null,
                    flewAway = reachedCrash
                )
            }
            val currentMult = multiplierAt(nowMillis - round.startedAtMillis)
            if (currentMult >= round.crashPoint) {
                bettingDao.upsertAviatorRound(
                    round.copy(status = "crashed", payout = 0.0, settledAtMillis = nowMillis)
                )
                bettingDao.insertCasinoPlay(
                    CasinoPlayEntity(
                        id = "cp-${round.id}",
                        userId = round.userId,
                        gameId = effectiveGameId,
                        gameTitle = effectiveTitle,
                        gameKind = "crash",
                        stake = round.stake,
                        payout = 0.0,
                        multiplier = 0.0,
                        outcomeSummary = "Crashed @${String.format(Locale.US, "%.2fx", round.crashPoint)}",
                        createdAt = nowIso
                    )
                )
                return@withTransaction AviatorStatus(
                    status = "crashed",
                    multiplier = round.crashPoint,
                    payout = 0.0,
                    crashPoint = round.crashPoint,
                    flewAway = true
                )
            }

            val payout = round2(min(round.stake * currentMult, maxPayout))
            bettingDao.upsertAviatorRound(
                round.copy(
                    status = "cashed",
                    payout = payout,
                    cashoutMultiplier = currentMult,
                    settledAtMillis = nowMillis
                )
            )
            bettingDao.insertCasinoPlay(
                CasinoPlayEntity(
                    id = "cp-${round.id}",
                    userId = round.userId,
                    gameId = effectiveGameId,
                    gameTitle = effectiveTitle,
                    gameKind = "crash",
                    stake = round.stake,
                    payout = payout,
                    multiplier = currentMult,
                    outcomeSummary = "Cashed @${String.format(Locale.US, "%.2fx", currentMult)}",
                    createdAt = nowIso
                )
            )
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val newBal = round2(w.balance + payout)
            walletDao.upsert(w.copy(balance = newBal))
            val prefix = if (effectiveGameId == "cg-jetx") "JTW" else "AVW"
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_win",
                    status = "successful",
                    amount = payout,
                    createdAt = nowIso,
                    reference = "$prefix-${roundId.take(6).uppercase(Locale.ROOT)}",
                    provider = effectiveTitle,
                    balanceAfter = newBal,
                    note = "$effectiveTitle cashout @${String.format(Locale.US, "%.2fx", currentMult)}"
                )
            )
            AviatorStatus(
                status = "cashed",
                multiplier = currentMult,
                cashoutMultiplier = currentMult,
                payout = payout,
                crashPoint = null,
                flewAway = false
            )
        }
    }

    suspend fun fetchAgentDashboard(session: AuthSession): AgentDashboard? {
        ensureReady()
        val agent = bettingDao.getAgentByUserId(session.userId) ?: return null
        val regs = userDao.countByPromoUsed(agent.promoCode)
        return AgentDashboard(
            userId = agent.userId,
            promoCode = agent.promoCode,
            commissionPct = agent.commissionPct,
            registrations = regs,
            depositingUsers = 0,
            depositTotal = 0.0,
            commissionToday = 0.0,
            commissionWeek = 0.0,
            commissionMonth = 0.0,
            commissionPending = 0.0,
            commissionApproved = 0.0,
            commissionPaid = 0.0
        )
    }

    suspend fun fetchKycStatus(session: AuthSession): KycInfo {
        ensureReady()
        val u = userDao.getById(session.userId) ?: return KycInfo()
        return KycInfo(
            kycUnlocked = u.kycUnlocked,
            kycStatus = u.kycStatus,
            verifiedAt = u.kycVerifiedAt,
            submittedAt = u.kycSubmittedAt,
            rejectionReason = u.kycRejectionReason
        )
    }

    suspend fun submitKyc(
        session: AuthSession,
        docType: String,
        docNumber: String,
        frontUri: String,
        backUri: String?
    ): KycInfo {
        ensureReady()
        val nowIso = Instant.now().toString()
        val updated = db.withTransaction {
            val u = userDao.getById(session.userId)
                ?: throw IllegalStateException("Akaunti haikupatikana")
            val next = u.copy(
                kycStatus = "pending",
                kycDocType = docType,
                kycDocNumber = docNumber.trim(),
                kycFrontUri = frontUri,
                kycBackUri = backUri,
                kycSubmittedAt = nowIso,
                kycRejectionReason = null
            )
            userDao.update(next)
            next
        }
        return KycInfo(
            kycUnlocked = updated.kycUnlocked,
            kycStatus = updated.kycStatus,
            verifiedAt = updated.kycVerifiedAt,
            submittedAt = updated.kycSubmittedAt,
            rejectionReason = updated.kycRejectionReason
        )
    }

    private suspend fun evaluateAviatorRoundIfExpired(
        round: AviatorRoundEntity,
        nowMillis: Long
    ): AviatorRoundEntity {
        if (round.status != "flying") return round
        val currentMult = multiplierAt(nowMillis - round.startedAtMillis)
        if (currentMult < round.crashPoint) return round
        val crashed = round.copy(status = "crashed", payout = 0.0, settledAtMillis = nowMillis)
        bettingDao.upsertAviatorRound(crashed)
        bettingDao.insertCasinoPlay(
            CasinoPlayEntity(
                id = "cp-${round.id}",
                userId = round.userId,
                gameId = round.gameId.ifBlank { "cg-aviator" },
                gameTitle = round.gameTitle.ifBlank { "Aviator" },
                gameKind = "crash",
                stake = round.stake,
                payout = 0.0,
                multiplier = 0.0,
                outcomeSummary = "Crashed @${String.format(Locale.US, "%.2fx", round.crashPoint)}",
                createdAt = Instant.ofEpochMilli(nowMillis).toString()
            )
        )
        return crashed
    }

    private fun multiplierAt(elapsedMillis: Long): Double {
        val sec = (elapsedMillis.coerceAtLeast(0L)) / 1000.0
        val raw = exp(0.085 * sec)
        return ((raw * 100.0).roundToLong() / 100.0).coerceAtLeast(1.0)
    }

    private fun generateCrashPoint(): Double {
        // Fair house-edge distribution: ~4% instant crash at 1.05x, otherwise 1.15x .. 18.0x
        val u = random.nextDouble().coerceIn(0.001, 0.999)
        if (u < 0.04) return 1.05
        val raw = (0.96 / (1.0 - u)).coerceIn(1.12, 18.5)
        return (raw * 100.0).roundToLong() / 100.0
    }

    private fun generateCode(len: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(len) {
            repeat(len) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPin(pin: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun round2(n: Double): Double = ((n + 1e-9) * 100.0).roundToLong() / 100.0

    private fun UserEntity.toAuthSession(): AuthSession {
        val roles = buildList {
            val arr = runCatching { JSONArray(rolesJson) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        }
        return AuthSession(
            accessToken = "local-${userId}",
            refreshToken = "local-refresh-${userId}",
            userId = userId,
            email = email,
            phone = phone,
            roles = roles
        )
    }

    private fun MatchEntity.toDomain(): MatchRow {
        val markets = buildList {
            val arr = runCatching { JSONArray(marketsJson) }.getOrNull() ?: JSONArray()
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val oArr = m.optJSONArray("odds") ?: JSONArray()
                val odds = buildList {
                    for (j in 0 until oArr.length()) {
                        val od = oArr.getJSONObject(j)
                        add(
                            Odd(
                                id = od.getString("id"),
                                label = od.getString("label"),
                                price = od.optDouble("price", 0.0),
                                sort = od.optInt("sort", 0),
                                result = od.optString("result", "pending")
                            )
                        )
                    }
                }
                add(
                    Market(
                        id = m.getString("id"),
                        name = m.getString("name"),
                        status = m.optString("status", "open"),
                        sort = m.optInt("sort", 0),
                        odds = odds
                    )
                )
            }
        }
        return MatchRow(
            id = id,
            kickoffAt = kickoffAt,
            status = status,
            featured = featured,
            published = published,
            homeScore = homeScore,
            awayScore = awayScore,
            minute = minute,
            providerStatus = providerStatus,
            league = League(
                id = leagueId,
                name = leagueName,
                country = leagueCountry,
                sport = Sport(id = sportId, name = sportName, slug = sportSlug, icon = sportIcon)
            ),
            home = Team(id = homeTeamId, name = homeTeamName),
            away = Team(id = awayTeamId, name = awayTeamName),
            markets = markets,
            stats = WinPariDatabaseSeeder.parseStats(statsJson)
        )
    }

    private fun BetEntity.toDomain(
        matchesMap: Map<String, MatchEntity>,
        holderLabel: String = "Anonymous Winner"
    ): BetRow {
        val legsArr = runCatching { JSONArray(legsJson) }.getOrNull() ?: JSONArray()
        val legs = buildList {
            for (i in 0 until legsArr.length()) {
                val l = legsArr.getJSONObject(i)
                val mId = l.optString("match_id", "")
                val oddId = l.optString("odd_id", "")
                val match = matchesMap[mId]
                add(
                    BetLeg(
                        id = l.getString("id"),
                        oddId = oddId,
                        matchId = mId,
                        price = l.optDouble("price", 1.0),
                        selectionLabel = l.optString("selection_label", ""),
                        marketName = l.optString("market_name", ""),
                        matchLabel = l.optString("match_label", ""),
                        result = l.optString("result", "pending"),
                        kickoffAt = match?.kickoffAt,
                        matchStatus = match?.status,
                        homeScore = match?.homeScore,
                        awayScore = match?.awayScore,
                        leagueName = match?.leagueName
                    )
                )
            }
        }
        val resolvedVerifyCode = verificationCode.ifBlank {
            val cleanSuffix = id.replace("-", "").uppercase(Locale.ROOT).take(11)
            "${countryPrefix.ifBlank { "TZ" }}$cleanSuffix"
        }
        return BetRow(
            id = id,
            betCode = betCode,
            verificationCode = resolvedVerifyCode,
            countryPrefix = countryPrefix.ifBlank { "TZ" },
            holderLabel = holderLabel.ifBlank { "Anonymous Winner" },
            betType = betType,
            status = status,
            stake = stake,
            totalOdds = totalOdds,
            legsCount = legsCount,
            grossWin = grossWin,
            winBonus = winBonus,
            bonusPct = bonusPct,
            tax = tax,
            taxRate = taxRate,
            finalPayout = finalPayout,
            payout = payout,
            placedAt = placedAt,
            settledAt = settledAt,
            legs = legs,
            systemK = systemK,
            freeBetAmount = freeBetAmount
        )
    }

    suspend fun playCasinoMiniGame(
        session: AuthSession,
        gameId: String,
        gameTitle: String,
        gameKind: String,
        stake: Double,
        multiplier: Double,
        outcomeSummary: String
    ): CasinoPlayRecord {
        ensureReady()
        val settings = fetchSiteSettings()
        if (!stake.isFinite() || stake < settings.minStake || stake > settings.maxStake) {
            throw IllegalArgumentException("Dau liwe kati ya ${settings.minStake.toLong()} na ${settings.maxStake.toLong()}")
        }
        val nowIso = Instant.now().toString()
        val playId = UUID.randomUUID().toString()
        val payout = round2(min(stake * multiplier.coerceAtLeast(0.0), settings.maxPayout))

        return db.withTransaction {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (stake > w.balance) {
                throw IllegalArgumentException("Salio halitoshi")
            }
            val afterDebit = round2(w.balance - stake)
            val afterCredit = round2(afterDebit + payout)
            walletDao.upsert(w.copy(balance = afterCredit))

            val ref = "CSN-${playId.take(6).uppercase(Locale.ROOT)}"
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = -stake,
                    createdAt = nowIso,
                    reference = ref,
                    provider = gameTitle,
                    balanceAfter = afterDebit,
                    note = outcomeSummary
                )
            )
            if (payout > 0.0) {
                walletDao.insertTransaction(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = session.userId,
                        type = "bet_win",
                        status = "successful",
                        amount = payout,
                        createdAt = Instant.now().toString(),
                        reference = "CSW-${playId.take(6).uppercase(Locale.ROOT)}",
                        provider = gameTitle,
                        balanceAfter = afterCredit,
                        note = "$outcomeSummary (${String.format(Locale.US, "%.2fx", multiplier)})"
                    )
                )
            }
            bettingDao.getBonusClaims(session.userId)
                .filter { it.status == "active" }
                .forEach { claim ->
                    bettingDao.upsertBonusClaim(claim.copy(wagered = round2(claim.wagered + stake)))
                }

            val rec = CasinoPlayEntity(
                id = playId,
                userId = session.userId,
                gameId = gameId,
                gameTitle = gameTitle,
                gameKind = gameKind,
                stake = stake,
                payout = payout,
                multiplier = multiplier,
                outcomeSummary = outcomeSummary,
                createdAt = nowIso
            )
            bettingDao.insertCasinoPlay(rec)
            CasinoPlayRecord(
                id = rec.id,
                gameId = rec.gameId,
                gameTitle = rec.gameTitle,
                gameKind = rec.gameKind,
                stake = rec.stake,
                payout = rec.payout,
                multiplier = rec.multiplier,
                outcomeSummary = rec.outcomeSummary,
                createdAt = rec.createdAt
            )
        }
    }

    suspend fun playSlotsGame(session: AuthSession, gameId: String, stake: Double): SlotSpinResult {
        ensureReady()
        val theme = CasinoGameLogic.slotThemeFor(gameId)
        val (grid, winningLines, mult) = CasinoGameLogic.spinSlotsGrid(theme, random)
        val summary = "${grid[1].joinToString(" ")} (${winningLines.size}L)"
        val record = playCasinoMiniGame(
            session = session,
            gameId = theme.gameId,
            gameTitle = theme.title,
            gameKind = "slots",
            stake = stake,
            multiplier = mult,
            outcomeSummary = summary
        )
        return SlotSpinResult(grid = grid, winningLines = winningLines, record = record)
    }

    suspend fun playRouletteGame(session: AuthSession, bets: List<RouletteChipBet>): RouletteSpinResult {
        ensureReady()
        if (bets.isEmpty()) throw IllegalArgumentException("Weka angalau dau moja mezani")
        val settings = fetchSiteSettings()
        val totalStake = round2(bets.sumOf { it.stake })
        if (!totalStake.isFinite() || totalStake < settings.minStake || totalStake > settings.maxStake * 5) {
            throw IllegalArgumentException("Jumla ya dau iwe angalau ${settings.minStake.toLong()}")
        }
        val winningNumber = random.nextInt(37)
        val color = CasinoGameLogic.rouletteColor(winningNumber)
        var totalPayout = 0.0
        val winLabels = mutableListOf<String>()
        for (b in bets) {
            val mult = CasinoGameLogic.evaluateRouletteBetMultiplier(b.betKey, winningNumber)
            if (mult > 0.0) {
                totalPayout += b.stake * mult
                winLabels.add("${b.label} (${mult.toInt()}x)")
            }
        }
        totalPayout = round2(min(totalPayout, settings.maxPayout))
        val effectiveMult = if (totalStake > 0.0) round2(totalPayout / totalStake) else 0.0
        val colorLabel = when (color) {
            "green" -> "Green"
            "red" -> "Red"
            else -> "Black"
        }
        val summary = "#$winningNumber $colorLabel · ${bets.size} bets"
        val rec = playCasinoMiniGame(
            session = session,
            gameId = "cg-roulette",
            gameTitle = "Royal Roulette",
            gameKind = "roulette",
            stake = totalStake,
            multiplier = effectiveMult,
            outcomeSummary = summary
        )
        return RouletteSpinResult(
            winningNumber = winningNumber,
            color = color,
            totalStake = totalStake,
            totalPayout = totalPayout,
            winningLabels = winLabels,
            record = rec
        )
    }

    suspend fun playWheelGame(session: AuthSession, stake: Double, riskMode: String): WheelSpinResult {
        ensureReady()
        val segments = CasinoGameLogic.wheelSegments(riskMode)
        val idx = random.nextInt(segments.size)
        val mult = segments[idx]
        val rec = playCasinoMiniGame(
            session = session,
            gameId = "cg-wheel",
            gameTitle = "Lucky Wheel",
            gameKind = "wheel",
            stake = stake,
            multiplier = mult,
            outcomeSummary = "$riskMode · ${mult}x"
        )
        return WheelSpinResult(
            segmentIndex = idx,
            multiplier = mult,
            riskMode = riskMode,
            record = rec
        )
    }

    suspend fun blackjackActive(session: AuthSession): BlackjackState? {
        ensureReady()
        val round = bettingDao.getActiveBlackjackRound(session.userId) ?: return null
        return blackjackEntityToState(round, hideHole = round.status == "playing")
    }

    suspend fun blackjackStart(session: AuthSession, stake: Double): BlackjackState {
        ensureReady()
        val settings = fetchSiteSettings()
        if (!stake.isFinite() || stake < settings.minStake || stake > settings.maxStake) {
            throw IllegalArgumentException("Dau liwe kati ya ${settings.minStake.toLong()} na ${settings.maxStake.toLong()}")
        }
        val existing = bettingDao.getActiveBlackjackRound(session.userId)
        if (existing != null) {
            return blackjackEntityToState(existing, hideHole = true)
        }

        val deck = CasinoGameLogic.createShuffledDeck(random).toMutableList()
        val playerCards = listOf(deck.removeAt(0), deck.removeAt(0))
        val dealerCards = listOf(deck.removeAt(0), deck.removeAt(0))
        val roundId = UUID.randomUUID().toString()
        val nowIso = Instant.now().toString()

        val playerBj = CasinoGameLogic.isBlackjack(playerCards)
        val dealerBj = CasinoGameLogic.isBlackjack(dealerCards)

        val (status, mult, summary) = when {
            playerBj && dealerBj -> Triple("push", 1.0, "Push! Double Blackjack (${playerCards.joinToString(" ") { it.display }})")
            playerBj -> Triple("blackjack", 2.5, "BLACKJACK 21! ${playerCards.joinToString(" ") { it.display }}")
            dealerBj -> Triple("lost", 0.0, "Dealer Blackjack (${dealerCards.joinToString(" ") { it.display }})")
            else -> Triple("playing", 0.0, "Hand in progress")
        }

        return db.withTransaction {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (stake > w.balance) {
                throw IllegalArgumentException("Salio halitoshi")
            }
            val afterDebit = round2(w.balance - stake)
            val payout = if (status != "playing") round2(min(stake * mult, settings.maxPayout)) else 0.0
            val finalBal = round2(afterDebit + payout)
            walletDao.upsert(w.copy(balance = finalBal))

            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = -stake,
                    createdAt = nowIso,
                    reference = "BJK-${roundId.take(6).uppercase(Locale.ROOT)}",
                    provider = "VIP Blackjack",
                    balanceAfter = afterDebit,
                    note = "VIP Blackjack deal"
                )
            )
            bettingDao.getBonusClaims(session.userId)
                .filter { it.status == "active" }
                .forEach { claim ->
                    bettingDao.upsertBonusClaim(claim.copy(wagered = round2(claim.wagered + stake)))
                }

            if (payout > 0.0) {
                walletDao.insertTransaction(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userId = session.userId,
                        type = "bet_win",
                        status = "successful",
                        amount = payout,
                        createdAt = Instant.now().toString(),
                        reference = "BJW-${roundId.take(6).uppercase(Locale.ROOT)}",
                        provider = "VIP Blackjack",
                        balanceAfter = finalBal,
                        note = summary
                    )
                )
            }

            val entity = BlackjackRoundEntity(
                id = roundId,
                userId = session.userId,
                stake = stake,
                status = status,
                playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
                dealerCardsJson = CasinoGameLogic.serializeCards(dealerCards),
                deckJson = CasinoGameLogic.serializeCards(deck),
                payout = payout,
                createdAt = nowIso,
                settledAt = if (status != "playing") nowIso else null
            )
            bettingDao.upsertBlackjackRound(entity)
            if (status != "playing") {
                bettingDao.insertCasinoPlay(
                    CasinoPlayEntity(
                        id = roundId,
                        userId = session.userId,
                        gameId = "cg-blackjack",
                        gameTitle = "VIP Blackjack",
                        gameKind = "blackjack",
                        stake = stake,
                        payout = payout,
                        multiplier = mult,
                        outcomeSummary = summary,
                        createdAt = nowIso
                    )
                )
            }
            blackjackEntityToState(entity, hideHole = status == "playing")
        }
    }

    suspend fun blackjackHit(session: AuthSession, roundId: String): BlackjackState {
        ensureReady()
        val settings = fetchSiteSettings()
        return db.withTransaction {
            val entity = bettingDao.getBlackjackRound(roundId, session.userId)
                ?: throw IllegalArgumentException("Meza haipatikani")
            if (entity.status != "playing") {
                return@withTransaction blackjackEntityToState(entity, hideHole = false)
            }
            val playerCards = CasinoGameLogic.deserializeCards(entity.playerCardsJson).toMutableList()
            val dealerCards = CasinoGameLogic.deserializeCards(entity.dealerCardsJson).toMutableList()
            val deck = CasinoGameLogic.deserializeCards(entity.deckJson).toMutableList()

            if (deck.isNotEmpty()) playerCards.add(deck.removeAt(0))
            val (pScore, _) = CasinoGameLogic.scoreHand(playerCards)
            if (pScore > 21) {
                val nowIso = Instant.now().toString()
                val summary = "Bust ($pScore) vs Dealer ${CasinoGameLogic.scoreHand(dealerCards).first}"
                val settled = entity.copy(
                    status = "bust",
                    playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
                    deckJson = CasinoGameLogic.serializeCards(deck),
                    payout = 0.0,
                    settledAt = nowIso
                )
                bettingDao.upsertBlackjackRound(settled)
                bettingDao.insertCasinoPlay(
                    CasinoPlayEntity(
                        id = entity.id,
                        userId = session.userId,
                        gameId = "cg-blackjack",
                        gameTitle = "VIP Blackjack",
                        gameKind = "blackjack",
                        stake = entity.stake,
                        payout = 0.0,
                        multiplier = 0.0,
                        outcomeSummary = summary,
                        createdAt = nowIso
                    )
                )
                return@withTransaction blackjackEntityToState(settled, hideHole = false)
            }
            if (pScore == 21) {
                return@withTransaction settleBlackjackDealerTurn(
                    session = session,
                    entity = entity.copy(
                        playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
                        deckJson = CasinoGameLogic.serializeCards(deck)
                    ),
                    playerCards = playerCards,
                    dealerCards = dealerCards,
                    deck = deck,
                    maxPayout = settings.maxPayout
                )
            }
            val updated = entity.copy(
                playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
                deckJson = CasinoGameLogic.serializeCards(deck)
            )
            bettingDao.upsertBlackjackRound(updated)
            blackjackEntityToState(updated, hideHole = true)
        }
    }

    suspend fun blackjackStand(session: AuthSession, roundId: String): BlackjackState {
        ensureReady()
        val settings = fetchSiteSettings()
        return db.withTransaction {
            val entity = bettingDao.getBlackjackRound(roundId, session.userId)
                ?: throw IllegalArgumentException("Meza haipatikani")
            if (entity.status != "playing") {
                return@withTransaction blackjackEntityToState(entity, hideHole = false)
            }
            val playerCards = CasinoGameLogic.deserializeCards(entity.playerCardsJson).toMutableList()
            val dealerCards = CasinoGameLogic.deserializeCards(entity.dealerCardsJson).toMutableList()
            val deck = CasinoGameLogic.deserializeCards(entity.deckJson).toMutableList()
            settleBlackjackDealerTurn(session, entity, playerCards, dealerCards, deck, settings.maxPayout)
        }
    }

    suspend fun blackjackDouble(session: AuthSession, roundId: String): BlackjackState {
        ensureReady()
        val settings = fetchSiteSettings()
        return db.withTransaction {
            val entity = bettingDao.getBlackjackRound(roundId, session.userId)
                ?: throw IllegalArgumentException("Meza haipatikani")
            if (entity.status != "playing") {
                return@withTransaction blackjackEntityToState(entity, hideHole = false)
            }
            val playerCards = CasinoGameLogic.deserializeCards(entity.playerCardsJson).toMutableList()
            if (playerCards.size != 2) {
                throw IllegalStateException("Double Down inapatikana kwa karata 2 za mwanzo tu")
            }
            val extraStake = entity.stake
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (extraStake > w.balance) {
                throw IllegalArgumentException("Salio halitoshi kufanya Double Down")
            }
            val nowIso = Instant.now().toString()
            val afterExtraDebit = round2(w.balance - extraStake)
            walletDao.upsert(w.copy(balance = afterExtraDebit))
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = -extraStake,
                    createdAt = nowIso,
                    reference = "BJD-${entity.id.take(6).uppercase(Locale.ROOT)}",
                    provider = "VIP Blackjack",
                    balanceAfter = afterExtraDebit,
                    note = "VIP Blackjack Double Down"
                )
            )
            bettingDao.getBonusClaims(session.userId)
                .filter { it.status == "active" }
                .forEach { claim ->
                    bettingDao.upsertBonusClaim(claim.copy(wagered = round2(claim.wagered + extraStake)))
                }

            val dealerCards = CasinoGameLogic.deserializeCards(entity.dealerCardsJson).toMutableList()
            val deck = CasinoGameLogic.deserializeCards(entity.deckJson).toMutableList()
            if (deck.isNotEmpty()) playerCards.add(deck.removeAt(0))
            val doubledEntity = entity.copy(
                stake = round2(entity.stake + extraStake),
                playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
                deckJson = CasinoGameLogic.serializeCards(deck)
            )
            val (pScore, _) = CasinoGameLogic.scoreHand(playerCards)
            if (pScore > 21) {
                val summary = "Double Bust ($pScore)"
                val settled = doubledEntity.copy(status = "bust", payout = 0.0, settledAt = nowIso)
                bettingDao.upsertBlackjackRound(settled)
                bettingDao.insertCasinoPlay(
                    CasinoPlayEntity(
                        id = entity.id,
                        userId = session.userId,
                        gameId = "cg-blackjack",
                        gameTitle = "VIP Blackjack",
                        gameKind = "blackjack",
                        stake = doubledEntity.stake,
                        payout = 0.0,
                        multiplier = 0.0,
                        outcomeSummary = summary,
                        createdAt = nowIso
                    )
                )
                return@withTransaction blackjackEntityToState(settled, hideHole = false)
            }
            settleBlackjackDealerTurn(session, doubledEntity, playerCards, dealerCards, deck, settings.maxPayout)
        }
    }

    private suspend fun settleBlackjackDealerTurn(
        session: AuthSession,
        entity: BlackjackRoundEntity,
        playerCards: List<PlayingCard>,
        dealerCards: MutableList<PlayingCard>,
        deck: MutableList<PlayingCard>,
        maxPayout: Double
    ): BlackjackState {
        while (CasinoGameLogic.scoreHand(dealerCards).first < 17 && deck.isNotEmpty()) {
            dealerCards.add(deck.removeAt(0))
        }
        val (pScore, _) = CasinoGameLogic.scoreHand(playerCards)
        val (dScore, _) = CasinoGameLogic.scoreHand(dealerCards)
        val (status, mult) = when {
            dScore > 21 -> "won" to 2.0
            pScore > dScore -> "won" to 2.0
            pScore == dScore -> "push" to 1.0
            else -> "lost" to 0.0
        }
        val payout = round2(min(entity.stake * mult, maxPayout))
        val nowIso = Instant.now().toString()
        val summary = "You $pScore vs Dealer $dScore (${status.uppercase(Locale.ROOT)})"
        if (payout > 0.0) {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            val newBal = round2(w.balance + payout)
            walletDao.upsert(w.copy(balance = newBal))
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_win",
                    status = "successful",
                    amount = payout,
                    createdAt = nowIso,
                    reference = "BJW-${entity.id.take(6).uppercase(Locale.ROOT)}",
                    provider = "VIP Blackjack",
                    balanceAfter = newBal,
                    note = summary
                )
            )
        }
        val settled = entity.copy(
            status = status,
            playerCardsJson = CasinoGameLogic.serializeCards(playerCards),
            dealerCardsJson = CasinoGameLogic.serializeCards(dealerCards),
            deckJson = CasinoGameLogic.serializeCards(deck),
            payout = payout,
            settledAt = nowIso
        )
        bettingDao.upsertBlackjackRound(settled)
        bettingDao.insertCasinoPlay(
            CasinoPlayEntity(
                id = entity.id,
                userId = session.userId,
                gameId = "cg-blackjack",
                gameTitle = "VIP Blackjack",
                gameKind = "blackjack",
                stake = entity.stake,
                payout = payout,
                multiplier = mult,
                outcomeSummary = summary,
                createdAt = nowIso
            )
        )
        return blackjackEntityToState(settled, hideHole = false)
    }

    private fun blackjackEntityToState(entity: BlackjackRoundEntity, hideHole: Boolean): BlackjackState {
        val playerCards = CasinoGameLogic.deserializeCards(entity.playerCardsJson)
        val allDealer = CasinoGameLogic.deserializeCards(entity.dealerCardsJson)
        val visibleDealer = if (hideHole && allDealer.isNotEmpty()) listOf(allDealer.first()) else allDealer
        val (pScore, pSoft) = CasinoGameLogic.scoreHand(playerCards)
        val (dScore, _) = CasinoGameLogic.scoreHand(visibleDealer)
        val summary = when (entity.status) {
            "blackjack" -> "BLACKJACK! +TZS ${entity.payout.toLong()}"
            "won" -> "USHINDI! You $pScore vs Dealer $dScore"
            "push" -> "SARE (PUSH) · Dau limerudishwa"
            "bust" -> "BUST ($pScore) · Umezidisha 21"
            "lost" -> "Dealer ameshinda ($dScore vs $pScore)"
            else -> "Chagua Hit, Stand au Double"
        }
        return BlackjackState(
            roundId = entity.id,
            stake = entity.stake,
            playerCards = playerCards,
            dealerCards = visibleDealer,
            dealerHoleHidden = hideHole,
            playerScore = pScore,
            playerSoft = pSoft,
            dealerScore = dScore,
            status = entity.status,
            payout = entity.payout,
            canDouble = entity.status == "playing" && playerCards.size == 2,
            summary = summary
        )
    }

    suspend fun placeVirtualBet(
        session: AuthSession,
        roundNumber: Int,
        matchLabel: String,
        pickLabel: String,
        odds: Double,
        stake: Double
    ): String {
        ensureReady()
        val settings = fetchSiteSettings()
        if (!stake.isFinite() || stake < settings.minStake || stake > settings.maxStake) {
            throw IllegalArgumentException("Dau liwe kati ya ${settings.minStake.toLong()} na ${settings.maxStake.toLong()}")
        }
        val betId = UUID.randomUUID().toString()
        val nowIso = Instant.now().toString()

        db.withTransaction {
            val w = walletDao.getByUserId(session.userId)
                ?: throw IllegalStateException("Pochi haikupatikana")
            if (stake > w.balance) {
                throw IllegalArgumentException("Salio halitoshi kuweka dau la Virtuals")
            }
            val nextBal = round2(w.balance - stake)
            walletDao.upsert(w.copy(balance = nextBal))
            bettingDao.upsertVirtualBet(
                VirtualBetEntity(
                    id = betId,
                    userId = session.userId,
                    roundNumber = roundNumber,
                    matchLabel = matchLabel,
                    pickLabel = pickLabel,
                    odds = odds,
                    stake = stake,
                    payout = round2(stake * odds),
                    status = "pending",
                    createdAt = nowIso
                )
            )
            walletDao.insertTransaction(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = session.userId,
                    type = "bet_stake",
                    status = "successful",
                    amount = -stake,
                    createdAt = nowIso,
                    reference = "VRT-${roundNumber}-${betId.take(4).uppercase(Locale.ROOT)}",
                    provider = "Virtual League",
                    balanceAfter = nextBal,
                    note = "$matchLabel · $pickLabel"
                )
            )
        }
        return betId
    }

    suspend fun settleVirtualRound(roundNumber: Int, fixtures: List<VirtualFixture>) {
        ensureReady()
        val pending = bettingDao.getPendingVirtualBetsForRound(roundNumber)
        if (pending.isEmpty()) return
        val fixtureMap = fixtures.associateBy { "${it.homeName} vs ${it.awayName}" }
        val nowIso = Instant.now().toString()

        db.withTransaction {
            for (b in pending) {
                val fx = fixtureMap[b.matchLabel] ?: continue
                val won = when (b.pickLabel) {
                    "1" -> fx.homeScore > fx.awayScore
                    "X" -> fx.homeScore == fx.awayScore
                    "2" -> fx.awayScore > fx.homeScore
                    "Over 2.5" -> (fx.homeScore + fx.awayScore) >= 3
                    "Under 2.5" -> (fx.homeScore + fx.awayScore) <= 2
                    else -> false
                }
                val finalPayout = if (won) b.payout else 0.0
                bettingDao.upsertVirtualBet(b.copy(status = if (won) "won" else "lost", payout = finalPayout))
                if (won && finalPayout > 0.0) {
                    val w = walletDao.getByUserId(b.userId)
                    if (w != null) {
                        val nextBal = round2(w.balance + finalPayout)
                        walletDao.upsert(w.copy(balance = nextBal))
                        walletDao.insertTransaction(
                            TransactionEntity(
                                id = UUID.randomUUID().toString(),
                                userId = b.userId,
                                type = "bet_win",
                                status = "successful",
                                amount = finalPayout,
                                createdAt = nowIso,
                                reference = "VRW-${roundNumber}-${b.id.take(4).uppercase(Locale.ROOT)}",
                                provider = "Virtual League",
                                balanceAfter = nextBal,
                                note = "${b.matchLabel} (${fx.homeScore}:${fx.awayScore})"
                            )
                        )
                        walletDao.insertNotification(
                            AppNotificationEntity(
                                id = UUID.randomUUID().toString(),
                                userId = b.userId,
                                title = "Ushindi Virtual League!",
                                message = "${b.matchLabel} (${fx.homeScore}:${fx.awayScore}) imelipa ${w.currency} ${finalPayout.toLong()}.",
                                category = "bet",
                                read = false,
                                createdAt = nowIso,
                                targetRoute = "virtuals"
                            )
                        )
                    }
                }
            }
        }
    }

    // ---- ADMIN CONSOLE (0626615508) ----

    private suspend fun requireAdmin(session: AuthSession) {
        val user = userDao.getById(session.userId)
            ?: throw SecurityException("Admin session invalid")
        if (!PhoneAuthHelper.isAdminPhone(user.phone) && !user.rolesJson.contains("admin")) {
            throw SecurityException("Huna ruhusa ya Admin")
        }
    }

    suspend fun adminOverview(session: AuthSession): AdminOverview {
        ensureReady()
        requireAdmin(session)
        return AdminOverview(
            totalUsers = userDao.countUsers(),
            pendingWithdrawals = walletDao.getPendingWithdrawals().size,
            pendingKycCount = userDao.getUsersByKycStatus("pending").size,
            openBetsCount = bettingDao.countPendingBets(),
            totalDeposits = walletDao.sumAllDeposits(),
            totalBetsVolume = walletDao.sumAllStakes()
        )
    }

    suspend fun adminPendingWithdrawals(session: AuthSession): List<AdminWithdrawalRow> {
        ensureReady()
        requireAdmin(session)
        return walletDao.getPendingWithdrawals().map { tx ->
            val u = userDao.getById(tx.userId)
            AdminWithdrawalRow(
                txId = tx.id,
                userId = tx.userId,
                userPhone = u?.phone ?: tx.userId.take(8),
                amount = abs(tx.amount),
                provider = tx.provider ?: "Mobile Money",
                reference = tx.reference,
                createdAt = tx.createdAt,
                status = tx.withdrawalStatus ?: tx.status
            )
        }
    }

    suspend fun adminResolveWithdrawal(session: AuthSession, txId: String, approve: Boolean) {
        ensureReady()
        requireAdmin(session)
        val nowIso = Instant.now().toString()
        db.withTransaction {
            val tx = walletDao.getTransactionById(txId)
                ?: throw IllegalArgumentException("Muamala haupo")
            if (tx.status != "pending") throw IllegalStateException("Tayari umeshashughulikiwa")
            val amt = abs(tx.amount)
            val w = walletDao.getByUserId(tx.userId)
            if (approve) {
                walletDao.updateTransaction(
                    tx.copy(
                        status = "successful",
                        withdrawalStatus = "approved",
                        note = "Imeidhinishwa na Admin"
                    )
                )
                if (w != null) {
                    walletDao.insertNotification(
                        AppNotificationEntity(
                            id = UUID.randomUUID().toString(),
                            userId = tx.userId,
                            title = "Kutoa Pesa Kumekamilika",
                            message = "Ombi la ${tx.reference} (${w.currency} ${amt.toLong()}) limeidhinishwa na kulipwa.",
                            category = "deposit",
                            read = false,
                            createdAt = nowIso,
                            targetRoute = "wallet"
                        )
                    )
                }
            } else {
                val restored = if (w != null) round2(w.balance + amt) else null
                if (w != null && restored != null) {
                    walletDao.upsert(w.copy(balance = restored))
                }
                walletDao.updateTransaction(
                    tx.copy(
                        status = "reversed",
                        withdrawalStatus = "rejected",
                        balanceAfter = restored ?: tx.balanceAfter,
                        note = "Imekataliwa na Admin · imerudishwa"
                    )
                )
                if (w != null) {
                    walletDao.insertNotification(
                        AppNotificationEntity(
                            id = UUID.randomUUID().toString(),
                            userId = tx.userId,
                            title = "Ombi la Kutoa Limerudishwa",
                            message = "${w.currency} ${amt.toLong()} zimerudishwa kwenye pochi yako.",
                            category = "deposit",
                            read = false,
                            createdAt = nowIso,
                            targetRoute = "wallet"
                        )
                    )
                }
            }
        }
    }

    suspend fun adminKycQueue(session: AuthSession): List<AdminKycRow> {
        ensureReady()
        requireAdmin(session)
        return userDao.getUsersByKycStatus("pending").map { u ->
            AdminKycRow(
                userId = u.userId,
                phone = u.phone,
                kycStatus = u.kycStatus,
                docType = u.kycDocType ?: "national_id",
                docNumber = u.kycDocNumber ?: "-",
                frontUri = u.kycFrontUri,
                backUri = u.kycBackUri,
                submittedAt = u.kycSubmittedAt
            )
        }
    }

    suspend fun adminReviewKyc(session: AuthSession, userId: String, approve: Boolean, reason: String?) {
        ensureReady()
        requireAdmin(session)
        val nowIso = Instant.now().toString()
        db.withTransaction {
            val u = userDao.getById(userId) ?: throw IllegalArgumentException("Mtumiaji haupo")
            userDao.update(
                u.copy(
                    kycStatus = if (approve) "verified" else "rejected",
                    kycVerifiedAt = if (approve) nowIso else null,
                    kycRejectionReason = if (approve) null else (reason?.ifBlank { "Picha hazionekani vizuri" })
                )
            )
            walletDao.insertNotification(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = u.userId,
                    title = if (approve) "KYC Imethibitishwa!" else "KYC Imekataliwa",
                    message = if (approve) {
                        "Nyaraka zako za utambulisho zimeidhinishwa na Admin."
                    } else {
                        "Tafadhali tuma tena nyaraka: ${reason ?: "Picha hazionekani"}"
                    },
                    category = "kyc",
                    read = false,
                    createdAt = nowIso,
                    targetRoute = "kyc"
                )
            )
        }
    }

    suspend fun adminUpdateSiteSettings(
        session: AuthSession,
        announcement: String?,
        maintenanceMode: Boolean,
        minStake: Double,
        maxPayout: Double
    ) {
        ensureReady()
        requireAdmin(session)
        val cur = catalogDao.getSiteSettings() ?: return
        catalogDao.upsertSiteSettings(
            cur.copy(
                announcement = announcement?.trim()?.ifBlank { null },
                maintenanceMode = maintenanceMode,
                minStake = minStake.coerceAtLeast(100.0),
                maxPayout = maxPayout.coerceAtLeast(10_000.0)
            )
        )
    }

    suspend fun adminForceSettleMatch(session: AuthSession, matchId: String, homeScore: Int, awayScore: Int) {
        ensureReady()
        requireAdmin(session)
        val m = catalogDao.getMatchById(matchId) ?: throw IllegalArgumentException("Mechi haipo")
        catalogDao.updateMatch(
            m.copy(
                status = "finished",
                minute = 90,
                homeScore = homeScore.coerceAtLeast(0),
                awayScore = awayScore.coerceAtLeast(0),
                providerStatus = "FT"
            )
        )
        tickLiveMatchesAndSettle()
    }

    suspend fun adminGrantFreeBet(session: AuthSession, targetPhoneInput: String, title: String, amount: Double) {
        ensureReady()
        requireAdmin(session)
        if (!amount.isFinite() || amount < 500.0) {
            throw IllegalArgumentException("Kiasi cha Free Bet kiwe angalau 500")
        }
        val intl = CountryHelper.normalizeCountryPhone(targetPhoneInput, CountryCode.TZ)
            ?: CountryHelper.normalizeCountryPhone(targetPhoneInput, CountryCode.UG)
            ?: throw IllegalArgumentException("Namba ya simu si sahihi")
        val target = userDao.getByPhone(intl)
            ?: throw IllegalArgumentException("Mtumiaji mwenye namba $targetPhoneInput hajapatikana")
        val now = Instant.now()
        val nowIso = now.toString()
        db.withTransaction {
            bettingDao.upsertFreeBetVoucher(
                FreeBetVoucherEntity(
                    id = UUID.randomUUID().toString(),
                    userId = target.userId,
                    title = title.ifBlank { "Admin Free Bet Reward" },
                    amount = round2(amount),
                    minLegs = 2,
                    minOdds = 1.4,
                    status = "available",
                    expiresAt = now.plus(14, ChronoUnit.DAYS).toString(),
                    createdAt = nowIso
                )
            )
            walletDao.insertNotification(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = target.userId,
                    title = "Zawadi ya Free Bet!",
                    message = "Umepokea ${title.ifBlank { "Free Bet" }} ya TZS ${amount.toLong()}.",
                    category = "bet",
                    read = false,
                    createdAt = nowIso,
                    targetRoute = "betslip"
                )
            )
        }
    }

    suspend fun adminAddFixture(
        session: AuthSession,
        homeName: String,
        awayName: String,
        leagueId: String,
        odd1: Double,
        oddX: Double,
        odd2: Double
    ) {
        ensureReady()
        requireAdmin(session)
        val h = homeName.trim()
        val a = awayName.trim()
        if (h.length < 2 || a.length < 2 || h.equals(a, ignoreCase = true)) {
            throw IllegalArgumentException("Weka majina sahihi ya timu mbili tofauti")
        }
        val league = catalogDao.getActiveLeagues().firstOrNull { it.id == leagueId }
            ?: catalogDao.getActiveLeagues().first()
        val id = "adm-${UUID.randomUUID().toString().take(8)}"
        val kickoff = Instant.now().plus(2, ChronoUnit.HOURS).toString()
        val markets = listOf(
            Market(
                id = "$id-m1",
                name = "1X2",
                status = "open",
                sort = 1,
                odds = listOf(
                    Odd("$id-o1", "1", odd1.coerceIn(1.05, 25.0), 1, "pending"),
                    Odd("$id-ox", "X", oddX.coerceIn(1.10, 25.0), 2, "pending"),
                    Odd("$id-o2", "2", odd2.coerceIn(1.05, 25.0), 3, "pending")
                )
            ),
            Market(
                id = "$id-m2",
                name = "Over/Under",
                status = "open",
                sort = 2,
                odds = listOf(
                    Odd("$id-ou1", "Over 2.5", 1.85, 1, "pending"),
                    Odd("$id-ou2", "Under 2.5", 1.92, 2, "pending")
                )
            ),
            Market(
                id = "$id-m5",
                name = "BTTS",
                status = "open",
                sort = 5,
                odds = listOf(
                    Odd("$id-btts1", "Yes", 1.76, 1, "pending"),
                    Odd("$id-btts2", "No", 1.98, 2, "pending")
                )
            )
        )
        val oddLookups = markets.flatMap { mk ->
            mk.odds.map { o ->
                OddLookupEntity(
                    oddId = o.id,
                    matchId = id,
                    matchLabel = "$h vs $a",
                    marketName = mk.name,
                    label = o.label,
                    price = o.price,
                    sortOrder = o.sort
                )
            }
        }
        db.withTransaction {
            catalogDao.insertMatches(
                listOf(
                    MatchEntity(
                        id = id,
                        kickoffAt = kickoff,
                        status = "upcoming",
                        featured = true,
                        published = true,
                        leagueId = league.id,
                        leagueName = league.name,
                        leagueCountry = league.country,
                        sportId = league.sportId,
                        sportName = league.sportName,
                        sportSlug = league.sportSlug,
                        sportIcon = league.sportIcon,
                        homeTeamId = "tm-$id-h",
                        homeTeamName = h,
                        awayTeamId = "tm-$id-a",
                        awayTeamName = a,
                        marketsJson = WinPariDatabaseSeeder.serializeMarkets(markets),
                        statsJson = WinPariDatabaseSeeder.serializeStats(MatchStats())
                    )
                )
            )
            catalogDao.insertOddLookups(oddLookups)
        }
    }

    private fun evaluateSelectionOutcome(selectionLabel: String, homeScore: Int, awayScore: Int): String {
        val total = homeScore + awayScore
        val norm = selectionLabel.trim().lowercase(Locale.ROOT)
        return when (norm) {
            "1", "home" -> if (homeScore > awayScore) "won" else "lost"
            "x", "draw" -> if (homeScore == awayScore) "won" else "lost"
            "2", "away" -> if (awayScore > homeScore) "won" else "lost"
            "1x" -> if (homeScore >= awayScore) "won" else "lost"
            "12" -> if (homeScore != awayScore) "won" else "lost"
            "x2" -> if (awayScore >= homeScore) "won" else "lost"
            "over 2.5" -> if (total >= 3) "won" else "lost"
            "under 2.5" -> if (total <= 2) "won" else "lost"
            "yes" -> if (homeScore > 0 && awayScore > 0) "won" else "lost"
            "no" -> if (homeScore == 0 || awayScore == 0) "won" else "lost"
            "ht 1" -> if (homeScore > awayScore) "won" else "lost"
            "ht x" -> if (homeScore == awayScore) "won" else "lost"
            "ht 2" -> if (awayScore > homeScore) "won" else "lost"
            else -> if (homeScore >= awayScore) "won" else "lost"
        }
    }

    private fun combinationsOfPairs(items: List<Pair<String, Double>>, k: Int): List<List<Pair<String, Double>>> {
        if (k <= 0 || k > items.size) return emptyList()
        val out = mutableListOf<List<Pair<String, Double>>>()
        fun backtrack(start: Int, cur: MutableList<Pair<String, Double>>) {
            if (cur.size == k) {
                out.add(cur.toList())
                return
            }
            for (i in start until items.size) {
                cur.add(items[i])
                backtrack(i + 1, cur)
                cur.removeAt(cur.lastIndex)
            }
        }
        backtrack(0, mutableListOf())
        return out
    }
}
