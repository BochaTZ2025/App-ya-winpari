package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.LeagueEntity
import com.example.data.local.MatchEntity
import com.example.data.local.OddLookupEntity
import com.example.data.local.WinPariDatabaseSeeder
import com.example.domain.Market
import com.example.domain.Odd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.round

data class FanlineSyncPayload(
    val leagues: List<LeagueEntity>,
    val matches: List<MatchEntity>,
    val oddLookups: List<OddLookupEntity>,
    val liveCount: Int,
    val upcomingCount: Int,
    val usedApiKey: Boolean
)

private data class SportMapping(
    val sportId: String,
    val sportName: String,
    val sportSlug: String,
    val sportIcon: String
)

private data class EventAccumulator(
    val rawEventId: String,
    val fixtureName: String,
    val home: String,
    val away: String,
    val leagueName: String,
    val sport: SportMapping,
    val kickoff: Instant,
    val inPlay: Boolean,
    val homeScore: Int?,
    val awayScore: Int?,
    val minute: Int?,
    val providerStatus: String?,
    val markets: MutableList<JSONObject> = mutableListOf()
)

object FanlineWireClient {
    private const val PUBLIC_SNAPSHOT_URL = "https://fanlinewire.com/odds.json"
    private const val API_BASE_URL = "https://api.fanlinewire.com"
    private const val PLACEHOLDER_KEY = "FANLINEWIRE_API_KEY_PLACEHOLDER"

    suspend fun fetchSportsMarkets(apiKeyOverride: String? = null): FanlineSyncPayload = withContext(Dispatchers.IO) {
        val override = apiKeyOverride?.trim().orEmpty()
        val apiKey = if (override.isNotEmpty()) override else BuildConfig.FANLINEWIRE_API_KEY.trim()
        val hasValidKey = apiKey.isNotEmpty() && apiKey != PLACEHOLDER_KEY

        var usedKey = false
        var root: Any? = null

        if (hasValidKey) {
            // Try authenticated full board first, then state markets, falling back to public snapshot
            root = runCatching {
                requestJson("$API_BASE_URL/v1/board.json", apiKey)
            }.getOrNull()
            if (root != null) {
                usedKey = true
            } else {
                val stateMarkets = runCatching {
                    requestJson("$API_BASE_URL/v1/nj/markets", apiKey)
                }.getOrNull()
                if (stateMarkets != null) {
                    root = stateMarkets
                    usedKey = true
                }
            }
        }

        if (root == null) {
            root = requestJson(PUBLIC_SNAPSHOT_URL, apiKey = null)
        }

        parsePayload(root, usedApiKey = usedKey)
    }

    internal fun parsePayload(root: Any, usedApiKey: Boolean): FanlineSyncPayload {
        val now = Instant.now()
        val eventsById = linkedMapOf<String, EventAccumulator>()

        if (root is JSONObject) {
            val eventsArr = root.optJSONArray("events")
            if (eventsArr != null) {
                for (i in 0 until eventsArr.length()) {
                    val ev = eventsArr.optJSONObject(i) ?: continue
                    val rawId = ev.optString("event_id")
                        .ifBlank { ev.optString("id") }
                        .trim()
                    val fixture = ev.optString("fixture")
                        .ifBlank { ev.optString("event") }
                        .ifBlank { ev.optString("name") }
                        .trim()
                    val (home, away) = extractTeams(ev, fixture)
                    if (home.isBlank() || away.isBlank()) continue
                    val key = rawId.ifBlank { "${slugify(home)}-vs-${slugify(away)}" }
                    val sportRaw = ev.optString("sport").ifBlank { ev.optString("league") }
                    val sport = mapSport(sportRaw)
                    val league = resolveLeagueName(
                        rawLeague = ev.optString("league").ifBlank { ev.optString("competition") },
                        sport = sport
                    )
                    val inPlay = ev.optBoolean("inplay", false) || ev.optBoolean("in_play", false) || ev.optBoolean("live", false)
                    val kickoff = parseInstantSafe(
                        ev.optString("start_time")
                            .ifBlank { ev.optString("commence_time") }
                            .ifBlank { ev.optString("kickoff_utc") }
                    ) ?: if (inPlay) now.minus(15, ChronoUnit.MINUTES) else now.plus(3, ChronoUnit.HOURS)

                    eventsById[key] = EventAccumulator(
                        rawEventId = key,
                        fixtureName = fixture.ifBlank { "$home vs $away" },
                        home = home,
                        away = away,
                        leagueName = league,
                        sport = sport,
                        kickoff = kickoff,
                        inPlay = inPlay,
                        homeScore = optNullableInt(ev, "home_score"),
                        awayScore = optNullableInt(ev, "away_score"),
                        minute = parseMinuteSafe(ev),
                        providerStatus = ev.optString("status_text").ifBlank { ev.optString("period") }.ifBlank { null }
                    )
                }
            }

            val marketsArr = root.optJSONArray("fixtures")
                ?: root.optJSONArray("markets")
                ?: root.optJSONArray("ticks")
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("board")
                ?: root.optJSONArray("odds")
            if (marketsArr != null) {
                ingestMarketArray(marketsArr, eventsById, now)
            }
        } else if (root is JSONArray) {
            ingestMarketArray(root, eventsById, now)
        }

        val leaguesMap = linkedMapOf<String, LeagueEntity>()
        val matchEntities = mutableListOf<MatchEntity>()
        val oddLookups = mutableListOf<OddLookupEntity>()

        eventsById.values.forEach { acc ->
            if (!acc.inPlay && acc.kickoff.isBefore(now.minus(5, ChronoUnit.MINUTES))) {
                return@forEach
            }
            val matchId = "flw-${slugify(acc.rawEventId)}"
            val markets = buildMarkets(matchId, acc.home, acc.away, acc.sport.sportSlug, acc.markets)
            if (markets.isEmpty()) return@forEach

            val leagueId = "lg-flw-${acc.sport.sportSlug}-${slugify(acc.leagueName)}"
            val leagueEntity = leaguesMap.getOrPut(leagueId) {
                LeagueEntity(
                    id = leagueId,
                    name = acc.leagueName,
                    country = inferLeagueRegion(acc.leagueName, acc.sport.sportSlug),
                    sportId = acc.sport.sportId,
                    sportName = acc.sport.sportName,
                    sportSlug = acc.sport.sportSlug,
                    sportIcon = acc.sport.sportIcon,
                    active = true
                )
            }

            val status = if (acc.inPlay) "live" else "upcoming"
            val effectiveKickoff = if (acc.inPlay && acc.kickoff.isBefore(now.minus(165, ChronoUnit.MINUTES))) {
                now.minus(35, ChronoUnit.MINUTES)
            } else {
                acc.kickoff
            }

            val elapsedFallback = if (acc.inPlay && acc.minute == null && acc.sport.sportSlug == "football") {
                val mins = ChronoUnit.MINUTES.between(acc.kickoff, now).toInt()
                if (mins in 1..105) mins.coerceAtMost(90) else null
            } else null

            val resolvedMin = if (acc.inPlay) (acc.minute ?: elapsedFallback) else null
            val pStatus = if (acc.inPlay) {
                acc.providerStatus ?: when {
                    resolvedMin != null && acc.sport.sportSlug == "football" -> if (resolvedMin <= 45) "1H" else "2H"
                    else -> "LIVE"
                }
            } else null

            matchEntities.add(
                MatchEntity(
                    id = matchId,
                    kickoffAt = effectiveKickoff.toString(),
                    status = status,
                    featured = acc.inPlay || isTopLeague(acc.leagueName),
                    published = true,
                    homeScore = if (acc.inPlay) (acc.homeScore ?: 0) else acc.homeScore,
                    awayScore = if (acc.inPlay) (acc.awayScore ?: 0) else acc.awayScore,
                    minute = resolvedMin,
                    providerStatus = pStatus,
                    leagueId = leagueEntity.id,
                    leagueName = leagueEntity.name,
                    leagueCountry = leagueEntity.country,
                    sportId = acc.sport.sportId,
                    sportName = acc.sport.sportName,
                    sportSlug = acc.sport.sportSlug,
                    sportIcon = acc.sport.sportIcon,
                    homeTeamId = "tm-flw-${slugify(acc.home)}",
                    homeTeamName = acc.home,
                    awayTeamId = "tm-flw-${slugify(acc.away)}",
                    awayTeamName = acc.away,
                    marketsJson = WinPariDatabaseSeeder.serializeMarkets(markets),
                    statsJson = null
                )
            )
        }

        val sortedMatches = matchEntities
            .sortedWith(
                compareByDescending<MatchEntity> { it.status == "live" }
                    .thenByDescending { it.featured }
                    .thenBy { it.kickoffAt }
            )
            .take(220)

        val liveCount = sortedMatches.count { it.status == "live" }
        val upcomingCount = sortedMatches.count { it.status == "upcoming" }

        sortedMatches.forEach { entity ->
            val matchLabel = "${entity.homeTeamName} vs ${entity.awayTeamName}"
            WinPariDatabaseSeeder.parseMarkets(entity.marketsJson).forEach { mk ->
                mk.odds.forEach { od ->
                    oddLookups.add(
                        OddLookupEntity(
                            oddId = od.id,
                            matchId = entity.id,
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

        return FanlineSyncPayload(
            leagues = leaguesMap.values.toList(),
            matches = sortedMatches,
            oddLookups = oddLookups,
            liveCount = liveCount,
            upcomingCount = upcomingCount,
            usedApiKey = usedApiKey
        )
    }

    private fun ingestMarketArray(
        arr: JSONArray,
        eventsById: MutableMap<String, EventAccumulator>,
        now: Instant
    ) {
        for (i in 0 until arr.length()) {
            val mk = arr.optJSONObject(i) ?: continue
            val mkStatus = mk.optString("status").trim().uppercase(Locale.ROOT)
            if (mkStatus == "SUSPENDED" || mkStatus == "CLOSED" || mk.optBoolean("suspended", false)) {
                continue
            }

            val nestedMarkets = mk.optJSONArray("markets")
            val hasDirectSelections = mk.has("prices") || mk.has("selections") || mk.has("runners") || mk.has("outcomes")
            if (nestedMarkets != null && !hasDirectSelections) {
                val eventId = mk.optString("event_id").ifBlank { mk.optString("id") }.trim()
                val fixture = mk.optString("fixture").ifBlank { mk.optString("event") }.ifBlank { mk.optString("name") }.trim()
                val (home, away) = extractTeams(mk, fixture)
                if (home.isBlank() || away.isBlank()) continue
                val key = eventId.ifBlank { "${slugify(home)}-vs-${slugify(away)}" }
                val sport = mapSport(mk.optString("sport").ifBlank { mk.optString("league") })
                val league = resolveLeagueName(
                    rawLeague = mk.optString("league").ifBlank { mk.optString("competition") },
                    sport = sport
                )
                val inPlay = mk.optBoolean("inplay", false) || mk.optBoolean("in_play", false) || mk.optBoolean("live", false)
                val kickoff = parseInstantSafe(
                    mk.optString("start_time").ifBlank { mk.optString("commence_time") }
                ) ?: if (inPlay) now.minus(15, ChronoUnit.MINUTES) else now.plus(3, ChronoUnit.HOURS)

                val acc = eventsById.getOrPut(key) {
                    EventAccumulator(
                        rawEventId = key,
                        fixtureName = fixture.ifBlank { "$home vs $away" },
                        home = home,
                        away = away,
                        leagueName = league,
                        sport = sport,
                        kickoff = kickoff,
                        inPlay = inPlay,
                        homeScore = optNullableInt(mk, "home_score"),
                        awayScore = optNullableInt(mk, "away_score"),
                        minute = parseMinuteSafe(mk),
                        providerStatus = mk.optString("status_text").ifBlank { mk.optString("period") }.ifBlank { null }
                    )
                }
                for (j in 0 until nestedMarkets.length()) {
                    nestedMarkets.optJSONObject(j)?.let { acc.markets.add(it) }
                }
                continue
            }

            val rawEventId = mk.optString("event_id").trim()
            val fixture = mk.optString("fixture")
                .ifBlank { mk.optString("event") }
                .ifBlank { mk.optString("match") }
                .trim()
            val (home, away) = extractTeams(mk, fixture)
            val key = rawEventId.ifBlank {
                if (home.isNotBlank() && away.isNotBlank()) "${slugify(home)}-vs-${slugify(away)}" else ""
            }
            if (key.isBlank()) continue

            val existing = eventsById[key]
            if (existing != null) {
                existing.markets.add(mk)
            } else {
                if (home.isBlank() || away.isBlank()) continue
                val sport = mapSport(mk.optString("sport").ifBlank { mk.optString("league") })
                val league = resolveLeagueName(
                    rawLeague = mk.optString("league").ifBlank { mk.optString("competition") },
                    sport = sport
                )
                val inPlay = mk.optBoolean("inplay", false) || mk.optBoolean("in_play", false) || mk.optBoolean("live", false)
                val kickoff = parseInstantSafe(
                    mk.optString("start_time")
                        .ifBlank { mk.optString("commence_time") }
                ) ?: if (inPlay) now.minus(15, ChronoUnit.MINUTES) else now.plus(3, ChronoUnit.HOURS)

                eventsById[key] = EventAccumulator(
                    rawEventId = key,
                    fixtureName = fixture.ifBlank { "$home vs $away" },
                    home = home,
                    away = away,
                    leagueName = league,
                    sport = sport,
                    kickoff = kickoff,
                    inPlay = inPlay,
                    homeScore = optNullableInt(mk, "home_score"),
                    awayScore = optNullableInt(mk, "away_score"),
                    minute = parseMinuteSafe(mk),
                    providerStatus = mk.optString("status_text").ifBlank { mk.optString("period") }.ifBlank { null },
                    markets = mutableListOf(mk)
                )
            }
        }
    }

    private fun resolveLeagueName(rawLeague: String, sport: SportMapping): String {
        val cleaned = rawLeague.trim()
        if (cleaned.isNotBlank() && !cleaned.equals("FanDuel Sportsbook", ignoreCase = true)) {
            return cleaned
        }
        return when (sport.sportSlug) {
            "football" -> "International Football"
            "basketball" -> "Pro Basketball"
            "hockey" -> "Pro Ice Hockey"
            "tennis" -> "ATP / WTA Tour"
            "american_football" -> "Pro Football"
            "baseball" -> "Pro Baseball"
            "handball" -> "Pro Handball"
            else -> "${sport.sportName} Live"
        }
    }

    private fun buildMarkets(
        matchId: String,
        home: String,
        away: String,
        sportSlug: String,
        rawMarkets: List<JSONObject>
    ): List<Market> {
        if (rawMarkets.isEmpty()) return emptyList()

        // Group odds by normalized market name so alternative lines/totals merge cleanly without dropping markets
        val marketBuckets = linkedMapOf<String, MutableList<Odd>>()

        rawMarkets.forEachIndexed { idx, mk ->
            val rawName = mk.optString("market_name")
                .ifBlank { mk.optString("name") }
                .ifBlank { mk.optString("market") }
                .ifBlank { mk.optString("category") }
                .trim()
            val category = mk.optString("category").trim().lowercase(Locale.ROOT)
            val period = mk.optString("period").trim().lowercase(Locale.ROOT)

            val selectionsArr = mk.optJSONArray("prices")
                ?: mk.optJSONArray("selections")
                ?: mk.optJSONArray("runners")
                ?: mk.optJSONArray("outcomes")
                ?: return@forEachIndexed

            val is3WayMoneyline = rawName.equals("Moneyline (3-way)", ignoreCase = true) ||
                rawName.equals("Moneyline Inc Tie", ignoreCase = true) ||
                rawName.equals("3-way Moneyline", ignoreCase = true) ||
                rawName.equals("Full Time Result", ignoreCase = true) ||
                rawName.equals("Match Result", ignoreCase = true) ||
                rawName.equals("1X2", ignoreCase = true) ||
                rawName.equals("Match Winner", ignoreCase = true)

            val isMainMoneyline = (period.isBlank() || period == "game" || period == "ft" || period == "full_time") && (
                category == "moneyline" ||
                    is3WayMoneyline ||
                    rawName.equals("Moneyline", ignoreCase = true)
                )

            val marketName = when {
                isMainMoneyline && (sportSlug == "football" || sportSlug == "handball" || is3WayMoneyline || selectionsArr.length() == 3) -> "1X2"
                isMainMoneyline -> "Moneyline"
                rawName.equals("Both Teams to Score", ignoreCase = true) || rawName.equals("BTTS", ignoreCase = true) -> "Both Teams To Score"
                rawName.equals("Double Chance", ignoreCase = true) -> "Double Chance"
                rawName.equals("Draw No Bet", ignoreCase = true) -> "Draw No Bet"
                rawName.isNotBlank() -> rawName
                else -> "Market ${idx + 1}"
            }

            val totalCount = selectionsArr.length()
            val bucket = marketBuckets.getOrPut(marketName) { mutableListOf() }

            for (j in 0 until totalCount) {
                val sel = selectionsArr.optJSONObject(j) ?: continue
                val selStatus = sel.optString("status").trim().uppercase(Locale.ROOT)
                if (selStatus == "SUSPENDED" || selStatus == "CLOSED" || sel.optBoolean("suspended", false)) {
                    continue
                }
                val decimalOdd = extractDecimalOdds(sel) ?: continue
                val rawSelName = sel.optString("name")
                    .ifBlank { sel.optString("label") }
                    .ifBlank { sel.optString("runner_name") }
                    .trim()
                val handicap = if (sel.has("handicap") && !sel.isNull("handicap")) {
                    sel.optString("handicap").trim()
                } else {
                    ""
                }

                val (label, order) = when {
                    marketName == "1X2" -> when {
                        rawSelName.equals(home, ignoreCase = true) || rawSelName == "1" -> "1" to 1
                        rawSelName.equals("Draw", ignoreCase = true) ||
                            rawSelName.equals("Tie", ignoreCase = true) ||
                            rawSelName.equals("X", ignoreCase = true) -> "X" to 2
                        rawSelName.equals(away, ignoreCase = true) || rawSelName == "2" -> "2" to 3
                        rawSelName.isBlank() && totalCount == 3 -> when (j) {
                            0 -> "1" to 1
                            1 -> "X" to 2
                            else -> "2" to 3
                        }
                        rawSelName.isBlank() && totalCount == 2 -> if (j == 0) "1" to 1 else "2" to 2
                        else -> rawSelName.ifBlank { "${j + 1}" } to (j + 1)
                    }
                    marketName == "Moneyline" -> when {
                        rawSelName.equals(home, ignoreCase = true) -> "1" to 1
                        rawSelName.equals("Draw", ignoreCase = true) || rawSelName.equals("Tie", ignoreCase = true) -> "X" to 2
                        rawSelName.equals(away, ignoreCase = true) -> "2" to 3
                        rawSelName.isBlank() && totalCount == 2 -> if (j == 0) "1" to 1 else "2" to 2
                        rawSelName.isBlank() && totalCount == 3 -> when (j) {
                            0 -> "1" to 1
                            1 -> "X" to 2
                            else -> "2" to 3
                        }
                        else -> rawSelName.ifBlank { "${j + 1}" } to (j + 1)
                    }
                    marketName.contains("Total", ignoreCase = true) || marketName.contains("Over/Under", ignoreCase = true) -> {
                        val side = when {
                            rawSelName.contains("Over", ignoreCase = true) -> "Over"
                            rawSelName.contains("Under", ignoreCase = true) -> "Under"
                            rawSelName.isBlank() && totalCount == 2 -> if (j == 0) "Over" else "Under"
                            else -> rawSelName
                        }
                        val formatted = if (handicap.isNotBlank() && !side.contains(handicap)) "$side $handicap".trim() else side
                        val ord = if (side.startsWith("Over", ignoreCase = true)) (j + 1) * 2 else (j + 1) * 2 + 1
                        formatted to ord
                    }
                    marketName.contains("Spread", ignoreCase = true) || marketName.contains("Handicap", ignoreCase = true) -> {
                        val side = when {
                            rawSelName.equals(home, ignoreCase = true) -> "1"
                            rawSelName.equals(away, ignoreCase = true) -> "2"
                            rawSelName.isBlank() && totalCount == 2 -> if (j == 0) "1" else "2"
                            else -> rawSelName
                        }
                        val formatted = if (handicap.isNotBlank() && !side.contains(handicap)) "$side ($handicap)" else side
                        formatted to (j + 1)
                    }
                    marketName.equals("Both Teams To Score", ignoreCase = true) -> {
                        val l = when {
                            rawSelName.contains("Yes", ignoreCase = true) -> "Yes"
                            rawSelName.contains("No", ignoreCase = true) -> "No"
                            else -> rawSelName.ifBlank { if (j == 0) "Yes" else "No" }
                        }
                        l to (if (l == "Yes") 1 else 2)
                    }
                    else -> {
                        val base = rawSelName.ifBlank { if (totalCount == 2) if (j == 0) "1" else "2" else "Pick ${j + 1}" }
                        val formatted = if (handicap.isNotBlank() && !base.contains(handicap)) "$base ($handicap)" else base
                        formatted to (j + 1)
                    }
                }

                val selId = sel.optString("selection_id")
                    .ifBlank { sel.optString("id") }
                    .ifBlank { "${idx}_${j}_${slugify(handicap)}" }
                val marketId = mk.optString("market_id").ifBlank { slugify(marketName) }

                bucket.add(
                    Odd(
                        id = "$matchId-$marketId-$selId",
                        label = label,
                        price = decimalOdd,
                        sort = order,
                        result = "pending"
                    )
                )
            }
        }

        return marketBuckets.entries.mapNotNull { (marketName, oddsList) ->
            val finalOdds = oddsList.distinctBy { it.label }.sortedBy { it.sort }
            if (finalOdds.isEmpty()) return@mapNotNull null
            Market(
                id = "$matchId-mk-${slugify(marketName)}",
                name = marketName,
                status = "open",
                sort = marketSortPriority(marketName),
                odds = finalOdds
            )
        }.sortedWith(compareBy<Market> { it.sort }.thenBy { it.name })
    }

    private fun marketSortPriority(name: String): Int {
        val l = name.lowercase(Locale.ROOT)
        return when {
            l == "1x2" || l == "moneyline" -> 1
            l.contains("double chance") -> 2
            l.contains("total") || l.contains("over/under") -> 3
            l.contains("spread") || l.contains("handicap") -> 4
            l.contains("both teams") || l == "btts" -> 5
            l.contains("1st") || l.contains("half") || l.contains("quarter") || l.contains("period") -> 7
            else -> 10
        }
    }

    private fun parseMinuteSafe(obj: JSONObject): Int? {
        val keys = listOf("minute", "live_minute", "elapsed", "clock", "timer")
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val raw = obj.optString(k).trim()
                val num = Regex("^(\\d{1,3})").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (num != null && num > 0) return num.coerceAtMost(130)
            }
        }
        return null
    }

    private fun extractDecimalOdds(sel: JSONObject): Double? {
        val rawDec = sel.optDouble("decimal", Double.NaN).let {
            if (it.isFinite()) it
            else sel.optDouble("odds_dec", Double.NaN).let { alt ->
                if (alt.isFinite()) alt else sel.optString("decimal").toDoubleOrNull() ?: Double.NaN
            }
        }
        if (rawDec.isFinite() && rawDec > 1.0) {
            return round(rawDec * 100.0) / 100.0
        }

        val american = when {
            sel.has("american") && !sel.isNull("american") -> {
                val s = sel.optString("american").trim()
                if (s.equals("EVEN", ignoreCase = true) || s.equals("EV", ignoreCase = true)) 100
                else s.removePrefix("+").toDoubleOrNull()?.toInt() ?: sel.optInt("american", 0)
            }
            else -> 0
        }
        if (american == 0) return null
        val dec = if (american > 0) {
            1.0 + (american.toDouble() / 100.0)
        } else {
            1.0 + (100.0 / abs(american.toDouble()))
        }
        if (!dec.isFinite() || dec <= 1.0) return null
        return round(dec * 100.0) / 100.0
    }

    private fun extractTeams(obj: JSONObject, fixture: String): Pair<String, String> {
        val directHome = obj.optString("home")
            .ifBlank { obj.optString("home_team") }
            .trim()
        val directAway = obj.optString("away")
            .ifBlank { obj.optString("away_team") }
            .trim()
        if (directHome.isNotBlank() && directAway.isNotBlank()) {
            return directHome to directAway
        }

        if (fixture.contains(" @ ")) {
            val parts = fixture.split(" @ ", limit = 2)
            if (parts.size == 2) return parts[1].trim() to parts[0].trim()
        }
        val vsTokens = listOf(" vs. ", " vs ", " v ")
        for (tok in vsTokens) {
            val idx = fixture.indexOf(tok, ignoreCase = true)
            if (idx > 0) {
                val h = fixture.substring(0, idx).trim()
                val a = fixture.substring(idx + tok.length).trim()
                if (h.isNotBlank() && a.isNotBlank()) return h to a
            }
        }
        return "" to ""
    }

    private fun mapSport(raw: String): SportMapping {
        val s = raw.lowercase(Locale.ROOT)
        return when {
            s.contains("soccer") || s.contains("football") && !s.contains("american") ||
                s.contains("mls") || s.contains("premier") || s.contains("uefa") || s.contains("liga") || s.contains("serie") -> {
                SportMapping("sp-fb", "Football", "football", "⚽")
            }
            s.contains("basketball") || s.contains("nba") || s.contains("ncaab") || s.contains("wnba") || s.contains("euroleague") -> {
                SportMapping("sp-bk", "Basketball", "basketball", "🏀")
            }
            s.contains("tennis") || s.contains("atp") || s.contains("wta") || s.contains("grand slam") -> {
                SportMapping("sp-tn", "Tennis", "tennis", "🎾")
            }
            s.contains("handball") -> {
                SportMapping("sp-hb", "Handball", "handball", "🤾")
            }
            s.contains("american football") || s.contains("nfl") || s.contains("ncaaf") || s.contains("college football") -> {
                SportMapping("sp-af", "American Football", "american_football", "🏈")
            }
            s.contains("hockey") || s.contains("nhl") -> {
                SportMapping("sp-ih", "Hockey", "hockey", "🏒")
            }
            s.contains("baseball") || s.contains("mlb") -> {
                SportMapping("sp-bb", "Baseball", "baseball", "⚾")
            }
            else -> SportMapping("sp-bk", raw.ifBlank { "Sports" }, "basketball", "🏆")
        }
    }

    private fun inferLeagueRegion(league: String, sportSlug: String): String {
        val l = league.lowercase(Locale.ROOT)
        return when {
            l.contains("nfl") || l.contains("nba") || l.contains("nhl") || l.contains("mlb") || l.contains("ncaa") || l.contains("mls") || l.contains("wnba") -> "USA"
            l.contains("premier") || l.contains("efl") -> "England"
            l.contains("champions") || l.contains("europa") || l.contains("euro") -> "Europe"
            l.contains("la liga") -> "Spain"
            l.contains("serie a") -> "Italy"
            l.contains("bundesliga") -> "Germany"
            sportSlug == "basketball" || sportSlug == "hockey" || sportSlug == "american_football" || sportSlug == "baseball" -> "USA / Pro"
            else -> "International"
        }
    }

    private fun isTopLeague(league: String): Boolean {
        val l = league.lowercase(Locale.ROOT)
        return listOf("nfl", "nba", "nhl", "mlb", "premier league", "champions league", "mls", "atp", "wta", "soccer", "basketball", "pro").any { l.contains(it) }
    }

    private fun requestJson(urlStr: String, apiKey: String?): Any {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("User-Agent", "WinPariAndroid/1.0")
            if (!apiKey.isNullOrBlank()) {
                setRequestProperty("x-api-key", apiKey)
            }
        }
        try {
            val code = conn.responseCode
            val rawStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val decoded = wrapGzipIfNeeded(rawStream, conn.contentEncoding)
            val body = BufferedReader(InputStreamReader(decoded, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("error").ifBlank { JSONObject(body).optString("message") } }.getOrNull()
                throw IllegalStateException("FanLine Wire HTTP $code${if (!msg.isNullOrBlank()) ": $msg" else ""}")
            }
            val trimmed = body.trim()
            return if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        } finally {
            conn.disconnect()
        }
    }

    private fun wrapGzipIfNeeded(input: InputStream, contentEncoding: String?): InputStream {
        val pb = PushbackInputStream(input, 2)
        val sig = ByteArray(2)
        val read = pb.read(sig)
        if (read > 0) pb.unread(sig, 0, read)
        val hasGzipMagic = read == 2 && sig[0] == 0x1f.toByte() && sig[1] == 0x8b.toByte()
        return if (hasGzipMagic || (read > 0 && contentEncoding?.contains("gzip", ignoreCase = true) == true && hasGzipMagic)) {
            GZIPInputStream(pb)
        } else {
            pb
        }
    }

    private fun optNullableInt(obj: JSONObject, key: String): Int? {
        return if (obj.has(key) && !obj.isNull(key)) obj.optInt(key) else null
    }

    private fun parseInstantSafe(raw: String): Instant? {
        if (raw.isBlank()) return null
        return runCatching { Instant.parse(raw) }.getOrElse {
            runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
        }
    }

    private fun slugify(value: String): String {
        return value.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .ifBlank { "default" }
    }
}
