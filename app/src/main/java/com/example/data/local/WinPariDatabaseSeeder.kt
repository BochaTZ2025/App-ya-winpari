package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.BonusRule
import com.example.domain.Market
import com.example.domain.MatchEvent
import com.example.domain.MatchStats
import com.example.domain.Odd
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

object WinPariDatabaseSeeder {

    suspend fun ensureSeeded(db: WinPariDatabase) {
        val catalogDao = db.catalogDao()
        val walletDao = db.walletDao()
        val bettingDao = db.bettingDao()

        val existingSettings = catalogDao.getSiteSettings()
        if (existingSettings == null) {
            db.withTransaction {
                catalogDao.upsertSiteSettings(defaultSettings())
                walletDao.insertLimits(defaultLimits())
                catalogDao.insertLeagues(defaultLeagues())
                catalogDao.insertCasinoGames(defaultCasinoGames())
                catalogDao.insertPromotions(defaultPromotions())
                catalogDao.insertBonusCampaigns(defaultBonusCampaigns())
                bettingDao.upsertAgentProfile(
                    AgentProfileEntity(
                        userId = "agent-system-01",
                        promoCode = "WIN255",
                        commissionPct = 10.0,
                        active = true
                    )
                )
            }
        }

        // Ensure JetX Crash opens its dedicated JetX Crash experience rather than Aviator
        val existingGames = catalogDao.getCasinoGames()
        if (existingGames.any { it.id == "cg-jetx" && it.gameUrl == "/aviator" }) {
            catalogDao.insertCasinoGames(defaultCasinoGames())
        }

        val now = Instant.now()
        val liveCutoff = now.minus(160, ChronoUnit.MINUTES)
        val activeMatches = catalogDao.getPublishedMatches().filter { m ->
            val ko = runCatching { Instant.parse(m.kickoffAt) }.getOrNull() ?: return@filter false
            if (m.status == "live") ko.isAfter(liveCutoff) else ko.isAfter(now)
        }
        if (activeMatches.isEmpty()) {
            val (matches, odds) = buildFixtures(now)
            db.withTransaction {
                catalogDao.insertMatches(matches)
                catalogDao.insertOddLookups(odds)
            }
        }
    }

    private fun defaultSettings(): SiteSettingsEntity {
        val rulesJson = JSONArray().apply {
            listOf(
                BonusRule(3, 5.0),
                BonusRule(4, 10.0),
                BonusRule(6, 20.0),
                BonusRule(8, 30.0),
                BonusRule(10, 50.0)
            ).forEach { r ->
                put(JSONObject().apply { put("legs", r.legs); put("pct", r.pct) })
            }
        }.toString()

        return SiteSettingsEntity(
            id = 1,
            brandName = "WinPari",
            currency = "TZS",
            supportPhone = "0708989251",
            supportEmail = "Bongowintz@gmail.com",
            announcement = null,
            maintenanceMode = false,
            minStake = 100.0,
            maxStake = 1_000_000.0,
            maxPayout = 50_000_000.0,
            minDeposit = 1_000.0,
            maxDeposit = 5_000_000.0,
            minWithdrawal = 2_000.0,
            sonicpesaEnabled = true,
            ablinerEnabled = true,
            taifapayEnabled = false,
            taxRate = 10.0,
            taxIncludeBonus = true,
            bonusMinOdds = 1.2,
            bonusRulesJson = rulesJson,
            footerTitle = "WinPari",
            footerMessageSw = "Usitumie pesa unazohitaji kwa matumizi muhimu.",
            footerMessageEn = "Never gamble money you need for essentials.",
            footerBackSw = "Rudi juu",
            footerBackEn = "Back to top",
            stripText = "18+ · Cheza kwa uwajibikaji · WinPari Tanzania"
        )
    }

    private fun defaultLimits(): List<CountryLimitEntity> = listOf(
        CountryLimitEntity(
            countryCode = "TZ",
            currency = "TZS",
            minStake = 100.0,
            maxStake = 1_000_000.0,
            minDeposit = 1_000.0,
            maxDeposit = 5_000_000.0,
            minWithdrawal = 2_000.0,
            maxWithdrawal = 15_000_000.0,
            enabled = true
        ),
        CountryLimitEntity(
            countryCode = "UG",
            currency = "UGX",
            minStake = 500.0,
            maxStake = 2_000_000.0,
            minDeposit = 5_000.0,
            maxDeposit = 10_000_000.0,
            minWithdrawal = 5_000.0,
            maxWithdrawal = 20_000_000.0,
            enabled = true
        )
    )

    private fun defaultLeagues(): List<LeagueEntity> = listOf(
        LeagueEntity("lg-tz-nbc", "NBC Premier League", "Tanzania", "sp-fb", "Football", "football", "⚽"),
        LeagueEntity("lg-en-pl", "Premier League", "England", "sp-fb", "Football", "football", "⚽"),
        LeagueEntity("lg-eu-ucl", "UEFA Champions League", "Europe", "sp-fb", "Football", "football", "⚽"),
        LeagueEntity("lg-es-laliga", "La Liga", "Spain", "sp-fb", "Football", "football", "⚽"),
        LeagueEntity("lg-it-seriea", "Serie A", "Italy", "sp-fb", "Football", "football", "⚽"),
        LeagueEntity("lg-efb-cup", "eFootball GT League", "International", "sp-efb", "eFootball", "efootball", "🎮"),
        LeagueEntity("lg-us-nba", "NBA", "USA", "sp-bk", "Basketball", "basketball", "🏀"),
        LeagueEntity("lg-atp-tour", "ATP Tour", "International", "sp-tn", "Tennis", "tennis", "🎾")
    )

    private fun defaultCasinoGames(): List<CasinoGameEntity> = listOf(
        CasinoGameEntity("cg-aviator", "Aviator", "Popular", "aviator", "/aviator", 1),
        CasinoGameEntity("cg-jetx", "JetX Crash", "Hot", "jetx", null, 2),
        CasinoGameEntity("cg-golden7", "Golden 777", "Popular", "golden7", null, 3),
        CasinoGameEntity("cg-fruits", "Fruit Fiesta", "New", "fruits", null, 4),
        CasinoGameEntity("cg-lion", "Safari Lion", "Hot", "lion", null, 5),
        CasinoGameEntity("cg-roulette", "Royal Roulette", "Popular", "roulette", null, 6),
        CasinoGameEntity("cg-blackjack", "VIP Blackjack", "All", "blackjack", null, 7),
        CasinoGameEntity("cg-wheel", "Lucky Wheel", "New", "wheel", null, 8)
    )

    private fun defaultPromotions(): List<PromotionEntity> = listOf(
        PromotionEntity("pr-acca", "Multibet Bonus hadi 50%", "Ongeza mechi 3 au zaidi kwenye mkeka mmoja upate bonasi ya ushindi hadi 50%.", "HOT", 1),
        PromotionEntity("pr-welcome", "Bonasi ya Karibu 100%", "Weka amana yako ya kwanza upate bonasi ya bure ya kuchezea michezo yote.", "NEW", 2),
        PromotionEntity("pr-aviator", "Aviator Rain & Free Bets", "Pata nafasi za bure kwenye Aviator kila wiki unapocheza.", "AVIATOR", 3)
    )

    private fun defaultBonusCampaigns(): List<BonusCampaignEntity> = listOf(
        BonusCampaignEntity(
            id = "bc-welcome",
            title = "Karibu WinPari Bonus",
            description = "Pata TZS 5,000 za bure kuanza kubashiri mechi unazozipenda.",
            kind = "welcome",
            depositPct = 0.0,
            fixedAmount = 5_000.0,
            maxBonus = 5_000.0,
            minDeposit = 0.0,
            wageringMultiplier = 3.0,
            expiryDays = 14,
            terms = "Bonasi hii ni kwa wachezaji wapya. Zungusha mara 3x kabla ya kuhamisha kwenye salio la pesa taslimu.",
            active = true,
            promoCode = "KARIBU",
            sortOrder = 1
        ),
        BonusCampaignEntity(
            id = "bc-weekend",
            title = "Weekend Boost 100%",
            description = "Ongeza salio la bonasi kwa mechi za Ligi Kuu na NBC Premier League.",
            kind = "deposit",
            depositPct = 100.0,
            fixedAmount = 10_000.0,
            maxBonus = 50_000.0,
            minDeposit = 1_000.0,
            wageringMultiplier = 5.0,
            expiryDays = 7,
            terms = "Inatumika kwenye tiketi za michezo zenye jumla ya odds kuanzia 1.50 au zaidi.",
            active = true,
            promoCode = "WIN100",
            sortOrder = 2
        )
    )

    private fun buildFixtures(now: Instant): Pair<List<MatchEntity>, List<OddLookupEntity>> {
        val matches = mutableListOf<MatchEntity>()
        val oddsLookup = mutableListOf<OddLookupEntity>()

        fun addFixture(
            id: String,
            league: LeagueEntity,
            homeName: String,
            awayName: String,
            kickoff: Instant,
            status: String,
            featured: Boolean,
            homeScore: Int? = null,
            awayScore: Int? = null,
            minute: Int? = null,
            providerStatus: String? = null,
            p1: Double,
            px: Double?,
            p2: Double
        ) {
            val matchLabel = "$homeName vs $awayName"
            val markets = buildList {
                add(
                    Market(
                        id = "$id-m1",
                        name = "1X2",
                        status = "open",
                        sort = 1,
                        odds = buildList {
                            add(Odd("$id-o1", "1", p1, 1, "pending"))
                            if (px != null) add(Odd("$id-ox", "X", px, 2, "pending"))
                            add(Odd("$id-o2", "2", p2, 3, "pending"))
                        }
                    )
                )
                if (league.sportSlug in listOf("football", "efootball")) {
                    add(
                        Market(
                            id = "$id-m2",
                            name = "Over/Under",
                            status = "open",
                            sort = 2,
                            odds = listOf(
                                Odd("$id-ou1", "Over 2.5", 1.85, 1, "pending"),
                                Odd("$id-ou2", "Under 2.5", 1.92, 2, "pending")
                            )
                        )
                    )
                    add(
                        Market(
                            id = "$id-m3",
                            name = "DC",
                            status = "open",
                            sort = 3,
                            odds = listOf(
                                Odd("$id-dc1", "1X", 1.28, 1, "pending"),
                                Odd("$id-dc2", "12", 1.32, 2, "pending"),
                                Odd("$id-dc3", "X2", 1.48, 3, "pending")
                            )
                        )
                    )
                    add(
                        Market(
                            id = "$id-m4",
                            name = "1st Half",
                            status = "open",
                            sort = 4,
                            odds = listOf(
                                Odd("$id-ht1", "HT 1", ((p1 + 0.55) * 100).toInt() / 100.0, 1, "pending"),
                                Odd("$id-htx", "HT X", 2.10, 2, "pending"),
                                Odd("$id-ht2", "HT 2", ((p2 + 0.65) * 100).toInt() / 100.0, 3, "pending")
                            )
                        )
                    )
                    add(
                        Market(
                            id = "$id-m5",
                            name = "BTTS",
                            status = "open",
                            sort = 5,
                            odds = listOf(
                                Odd("$id-btts1", "Yes", 1.78, 1, "pending"),
                                Odd("$id-btts2", "No", 1.96, 2, "pending")
                            )
                        )
                    )
                }
            }

            val marketsJson = serializeMarkets(markets)
            val statsJson = if (league.sportSlug in listOf("football", "efootball")) {
                val stats = when (status) {
                    "live" -> {
                        val hPos = if ((homeScore ?: 0) >= (awayScore ?: 0)) 54 else 47
                        val events = buildList {
                            if ((homeScore ?: 0) >= 1) {
                                add(MatchEvent(minute = 18, teamSide = "home", type = "goal", player = "$homeName #9", detail = "Goal"))
                            }
                            if ((awayScore ?: 0) >= 1) {
                                add(MatchEvent(minute = 34, teamSide = "away", type = "goal", player = "$awayName #11", detail = "Goal"))
                            }
                            if ((homeScore ?: 0) >= 2) {
                                add(MatchEvent(minute = 56, teamSide = "home", type = "goal", player = "$homeName #10", detail = "Goal"))
                            }
                            if ((awayScore ?: 0) >= 2) {
                                add(MatchEvent(minute = 61, teamSide = "away", type = "goal", player = "$awayName #7", detail = "Goal"))
                            }
                            add(MatchEvent(minute = 27, teamSide = "away", type = "yellow_card", player = "$awayName #4", detail = "Caution"))
                        }.sortedBy { it.minute }
                        MatchStats(
                            homePossession = hPos,
                            awayPossession = 100 - hPos,
                            homeShots = 6 + (homeScore ?: 0) * 2,
                            awayShots = 5 + (awayScore ?: 0) * 2,
                            homeShotsOnTarget = 3 + (homeScore ?: 0),
                            awayShotsOnTarget = 2 + (awayScore ?: 0),
                            homeCorners = 4,
                            awayCorners = 3,
                            homeYellowCards = 1,
                            awayYellowCards = 2,
                            events = events
                        )
                    }
                    else -> MatchStats(
                        homePossession = 50,
                        awayPossession = 50
                    )
                }
                serializeStats(stats)
            } else null
            matches.add(
                MatchEntity(
                    id = id,
                    kickoffAt = kickoff.toString(),
                    status = status,
                    featured = featured,
                    published = true,
                    homeScore = homeScore,
                    awayScore = awayScore,
                    minute = minute,
                    providerStatus = providerStatus,
                    leagueId = league.id,
                    leagueName = league.name,
                    leagueCountry = league.country,
                    sportId = league.sportId,
                    sportName = league.sportName,
                    sportSlug = league.sportSlug,
                    sportIcon = league.sportIcon,
                    homeTeamId = "tm-${id}-h",
                    homeTeamName = homeName,
                    awayTeamId = "tm-${id}-a",
                    awayTeamName = awayName,
                    marketsJson = marketsJson,
                    statsJson = statsJson
                )
            )
            markets.forEach { mk ->
                mk.odds.forEach { od ->
                    oddsLookup.add(
                        OddLookupEntity(
                            oddId = od.id,
                            matchId = id,
                            matchLabel = matchLabel,
                            marketName = mk.name,
                            label = od.label,
                            price = od.price,
                            sortOrder = od.sort,
                            result = od.result
                        )
                    )
                }
            }
        }

        val leagues = defaultLeagues().associateBy { it.id }
        val tzLeague = leagues.getValue("lg-tz-nbc")
        val plLeague = leagues.getValue("lg-en-pl")
        val uclLeague = leagues.getValue("lg-eu-ucl")
        val laliga = leagues.getValue("lg-es-laliga")
        val serieA = leagues.getValue("lg-it-seriea")
        val efb = leagues.getValue("lg-efb-cup")
        val nba = leagues.getValue("lg-us-nba")
        val atp = leagues.getValue("lg-atp-tour")

        // Live matches
        addFixture(
            id = "fx-live-1", league = tzLeague,
            homeName = "Simba SC", awayName = "Azam FC",
            kickoff = now.minus(42, ChronoUnit.MINUTES),
            status = "live", featured = true, homeScore = 1, awayScore = 1, minute = 42, providerStatus = "1H",
            p1 = 2.15, px = 3.10, p2 = 3.45
        )
        addFixture(
            id = "fx-live-2", league = plLeague,
            homeName = "Arsenal", awayName = "Liverpool",
            kickoff = now.minus(64, ChronoUnit.MINUTES),
            status = "live", featured = true, homeScore = 2, awayScore = 1, minute = 64, providerStatus = "2H",
            p1 = 1.62, px = 3.85, p2 = 5.10
        )
        addFixture(
            id = "fx-live-3", league = efb,
            homeName = "PSG (Kiko)", awayName = "Man City (Zed)",
            kickoff = now.minus(12, ChronoUnit.MINUTES),
            status = "live", featured = false, homeScore = 2, awayScore = 2, minute = 12, providerStatus = "2H",
            p1 = 2.30, px = 3.40, p2 = 2.65
        )

        // Upcoming matches
        addFixture(
            id = "fx-up-1", league = tzLeague,
            homeName = "Young Africans", awayName = "Singida Black Stars",
            kickoff = now.plus(2, ChronoUnit.HOURS),
            status = "upcoming", featured = true,
            p1 = 1.48, px = 4.10, p2 = 6.50
        )
        addFixture(
            id = "fx-up-2", league = tzLeague,
            homeName = "Coastal Union", awayName = "Namungo FC",
            kickoff = now.plus(4, ChronoUnit.HOURS),
            status = "upcoming", featured = false,
            p1 = 2.25, px = 3.15, p2 = 3.20
        )
        addFixture(
            id = "fx-up-3", league = plLeague,
            homeName = "Manchester City", awayName = "Chelsea",
            kickoff = now.plus(3, ChronoUnit.HOURS),
            status = "upcoming", featured = true,
            p1 = 1.72, px = 3.80, p2 = 4.50
        )
        addFixture(
            id = "fx-up-4", league = uclLeague,
            homeName = "Real Madrid", awayName = "Bayern Munich",
            kickoff = now.plus(5, ChronoUnit.HOURS),
            status = "upcoming", featured = true,
            p1 = 2.05, px = 3.55, p2 = 3.40
        )
        addFixture(
            id = "fx-up-5", league = laliga,
            homeName = "FC Barcelona", awayName = "Atletico Madrid",
            kickoff = now.plus(7, ChronoUnit.HOURS),
            status = "upcoming", featured = true,
            p1 = 1.85, px = 3.60, p2 = 4.10
        )
        addFixture(
            id = "fx-up-6", league = serieA,
            homeName = "Inter Milan", awayName = "AC Milan",
            kickoff = now.plus(26, ChronoUnit.HOURS),
            status = "upcoming", featured = false,
            p1 = 1.92, px = 3.45, p2 = 3.90
        )
        addFixture(
            id = "fx-up-7", league = efb,
            homeName = "Real Madrid (Ace)", awayName = "Arsenal (Pro)",
            kickoff = now.plus(45, ChronoUnit.MINUTES),
            status = "upcoming", featured = false,
            p1 = 2.10, px = 3.65, p2 = 2.85
        )
        addFixture(
            id = "fx-up-8", league = nba,
            homeName = "Boston Celtics", awayName = "Los Angeles Lakers",
            kickoff = now.plus(6, ChronoUnit.HOURS),
            status = "upcoming", featured = false,
            p1 = 1.65, px = null, p2 = 2.25
        )
        addFixture(
            id = "fx-up-9", league = atp,
            homeName = "C. Alcaraz", awayName = "J. Sinner",
            kickoff = now.plus(8, ChronoUnit.HOURS),
            status = "upcoming", featured = false,
            p1 = 1.90, px = null, p2 = 1.90
        )

        return matches to oddsLookup
    }

    fun serializeMarkets(markets: List<Market>): String {
        val arr = JSONArray()
        markets.forEach { mk ->
            val oddArr = JSONArray()
            mk.odds.forEach { od ->
                oddArr.put(
                    JSONObject().apply {
                        put("id", od.id)
                        put("label", od.label)
                        put("price", od.price)
                        put("sort", od.sort)
                        put("result", od.result)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", mk.id)
                    put("name", mk.name)
                    put("status", mk.status)
                    put("sort", mk.sort)
                    put("odds", oddArr)
                }
            )
        }
        return arr.toString()
    }

    fun serializeStats(stats: MatchStats): String {
        val eventsArr = JSONArray()
        stats.events.forEach { ev ->
            eventsArr.put(
                JSONObject().apply {
                    put("minute", ev.minute)
                    put("teamSide", ev.teamSide)
                    put("type", ev.type)
                    put("player", ev.player)
                    put("detail", ev.detail)
                }
            )
        }
        return JSONObject().apply {
            put("homePossession", stats.homePossession)
            put("awayPossession", stats.awayPossession)
            put("homeShots", stats.homeShots)
            put("awayShots", stats.awayShots)
            put("homeShotsOnTarget", stats.homeShotsOnTarget)
            put("awayShotsOnTarget", stats.awayShotsOnTarget)
            put("homeCorners", stats.homeCorners)
            put("awayCorners", stats.awayCorners)
            put("homeYellowCards", stats.homeYellowCards)
            put("awayYellowCards", stats.awayYellowCards)
            put("events", eventsArr)
        }.toString()
    }

    fun parseStats(json: String?): MatchStats? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            val evArr = o.optJSONArray("events") ?: JSONArray()
            val events = buildList {
                for (i in 0 until evArr.length()) {
                    val ev = evArr.optJSONObject(i) ?: continue
                    add(
                        MatchEvent(
                            minute = ev.optInt("minute", 1),
                            teamSide = ev.optString("teamSide", "home"),
                            type = ev.optString("type", "goal"),
                            player = ev.optString("player", ""),
                            detail = ev.optString("detail", "")
                        )
                    )
                }
            }
            MatchStats(
                homePossession = o.optInt("homePossession", 50),
                awayPossession = o.optInt("awayPossession", 50),
                homeShots = o.optInt("homeShots", 0),
                awayShots = o.optInt("awayShots", 0),
                homeShotsOnTarget = o.optInt("homeShotsOnTarget", 0),
                awayShotsOnTarget = o.optInt("awayShotsOnTarget", 0),
                homeCorners = o.optInt("homeCorners", 0),
                awayCorners = o.optInt("awayCorners", 0),
                homeYellowCards = o.optInt("homeYellowCards", 0),
                awayYellowCards = o.optInt("awayYellowCards", 0),
                events = events
            )
        }.getOrNull()
    }
}
