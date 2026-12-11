package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.LeagueEntity
import com.example.data.local.MatchEntity
import com.example.data.local.OddLookupEntity
import com.example.data.local.WinPariDatabaseSeeder
import com.example.domain.Market
import com.example.domain.Odd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

data class MoviOddsSyncPayload(
    val leagues: List<LeagueEntity>,
    val matches: List<MatchEntity>,
    val oddLookups: List<OddLookupEntity>,
    val liveCount: Int,
    val upcomingCount: Int
)

private data class MoviSportInfo(
    val sportId: String,
    val sportName: String,
    val sportSlug: String,
    val sportIcon: String,
    val supportsDraw: Boolean
)

object MoviOddsClient {
    private const val BASE_URL = "https://moviodds.com"
    private const val PLACEHOLDER_KEY = "MOVIODDS_API_KEY_PLACEHOLDER"

    suspend fun fetchSoccerMatchesAndOdds(apiKeyOverride: String? = null): MoviOddsSyncPayload = coroutineScope {
        val override = apiKeyOverride?.trim().orEmpty()
        val apiKey = if (override.isNotEmpty()) override else BuildConfig.MOVIODDS_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            throw IllegalStateException("MoviOdds API key missing (configure MOVIODDS_API_KEY in Secrets or Live Feeds)")
        }

        // Fetch full soccer markets (fallback to groups=40 if full board times out),
        // plus all in-play sports, basketball, and tennis in parallel.
        val soccerAllJob = async(Dispatchers.IO) {
            runCatching { requestJson("$BASE_URL/odds?sport=soccer", apiKey, readTimeoutMs = 25_000) }
                .getOrElse { requestJson("$BASE_URL/odds?sport=soccer&groups=40", apiKey, readTimeoutMs = 15_000) }
        }
        val inPlayAllJob = async(Dispatchers.IO) {
            runCatching { requestJson("$BASE_URL/odds?sport=all&in_play=1", apiKey, readTimeoutMs = 22_000) }
                .getOrElse {
                    runCatching { requestJson("$BASE_URL/odds?sport=soccer&in_play=1&groups=1777", apiKey, readTimeoutMs = 15_000) }.getOrNull()
                }
        }
        val basketballJob = async(Dispatchers.IO) {
            runCatching { requestJson("$BASE_URL/odds?sport=basketball", apiKey, readTimeoutMs = 20_000) }.getOrNull()
        }
        val tennisJob = async(Dispatchers.IO) {
            runCatching { requestJson("$BASE_URL/odds?sport=tennis", apiKey, readTimeoutMs = 20_000) }.getOrNull()
        }

        val soccerRoot = soccerAllJob.await()
        val liveRoot = inPlayAllJob.await()
        val basketRoot = basketballJob.await()
        val tennisRoot = tennisJob.await()

        val rawSoccer = extractMatchArray(soccerRoot)
        val rawLive = if (liveRoot != null) extractMatchArray(liveRoot) else emptyList()
        val rawBasket = if (basketRoot != null) extractMatchArray(basketRoot) else emptyList()
        val rawTennis = if (tennisRoot != null) extractMatchArray(tennisRoot) else emptyList()

        // Merge by fixture id, prioritizing in-play metadata and combining all unique market quotes
        val byId = linkedMapOf<String, JSONObject>()
        val quoteBuckets = linkedMapOf<String, MutableList<JSONObject>>()

        fun ingest(items: List<JSONObject>, forceLive: Boolean, defaultSportHint: String) {
            items.forEach { obj ->
                val rawId = obj.optString("id").ifBlank { obj.optString("fixture_id") }.trim()
                if (rawId.isBlank()) return@forEach
                val copy = JSONObject(obj.toString())
                if (forceLive) copy.put("in_play", true)
                if (copy.optString("sport").isBlank()) {
                    copy.put("sport", defaultSportHint)
                }

                val existing = byId[rawId]
                if (existing == null || (!existing.optBoolean("in_play", false) && copy.optBoolean("in_play", false))) {
                    byId[rawId] = copy
                }

                val qArr = obj.optJSONArray("quotes")
                if (qArr != null) {
                    val bucket = quoteBuckets.getOrPut(rawId) { mutableListOf() }
                    for (i in 0 until qArr.length()) {
                        qArr.optJSONObject(i)?.let { bucket.add(it) }
                    }
                }
            }
        }

        ingest(rawSoccer, forceLive = false, defaultSportHint = "soccer")
        ingest(rawBasket, forceLive = false, defaultSportHint = "basketball")
        ingest(rawTennis, forceLive = false, defaultSportHint = "tennis")
        ingest(rawLive, forceLive = true, defaultSportHint = "soccer")

        val now = Instant.now()
        val leaguesMap = linkedMapOf<String, LeagueEntity>()
        val matchEntities = mutableListOf<MatchEntity>()
        val oddLookups = mutableListOf<OddLookupEntity>()

        byId.forEach { (rawId, obj) ->
            val home = obj.optString("home")
                .ifBlank { obj.optJSONObject("home_team")?.optString("name").orEmpty() }
                .trim()
            val away = obj.optString("away")
                .ifBlank { obj.optJSONObject("away_team")?.optString("name").orEmpty() }
                .trim()
            if (home.isBlank() || away.isBlank()) return@forEach

            val rawLeague = obj.opt("league")
            val leagueName = when (rawLeague) {
                is JSONObject -> rawLeague.optString("name").ifBlank { "International League" }
                is String -> rawLeague.ifBlank { "International League" }
                else -> "International League"
            }.trim()

            val sportRaw = obj.optString("sport")
                .ifBlank { obj.optString("sport_key") }
                .ifBlank { (rawLeague as? JSONObject)?.optString("sport").orEmpty() }
                .ifBlank { leagueName }
            val sportInfo = mapSport(sportRaw)

            val country = obj.optString("country")
                .ifBlank { (rawLeague as? JSONObject)?.optString("country").orEmpty() }
                .ifBlank { inferCountry(leagueName) }

            val leagueId = "lg-movi-${sportInfo.sportSlug}-${slugify(leagueName)}"
            val leagueEntity = leaguesMap.getOrPut(leagueId) {
                LeagueEntity(
                    id = leagueId,
                    name = leagueName,
                    country = country,
                    sportId = sportInfo.sportId,
                    sportName = sportInfo.sportName,
                    sportSlug = sportInfo.sportSlug,
                    sportIcon = sportInfo.sportIcon,
                    active = true
                )
            }

            val inPlay = obj.optBoolean("in_play", false) || obj.optBoolean("inplay", false)
            val rawKickoff = obj.optString("kickoff_utc")
                .ifBlank { obj.optString("commence_time") }
                .ifBlank { obj.optString("start_time") }
            val kickoffInstant = parseInstantSafe(rawKickoff) ?: if (inPlay) {
                now.minus(15, ChronoUnit.MINUTES)
            } else {
                now.plus(2, ChronoUnit.HOURS)
            }

            // Skip stale upcoming matches whose kickoff already passed and are not in-play
            if (!inPlay && kickoffInstant.isBefore(now.minus(5, ChronoUnit.MINUTES))) {
                return@forEach
            }

            val status = if (inPlay) "live" else "upcoming"
            val scoreStr = obj.optString("score").trim()
            val splitScore = if (scoreStr.contains("-")) {
                scoreStr.split("-", limit = 2).let { parts ->
                    parts.getOrNull(0)?.trim()?.toIntOrNull() to parts.getOrNull(1)?.trim()?.toIntOrNull()
                }
            } else {
                null to null
            }
            val scoreObj = obj.optJSONObject("scores")
            val homeScore = when {
                obj.has("home_score") && !obj.isNull("home_score") -> obj.optInt("home_score")
                splitScore.first != null -> splitScore.first
                scoreObj != null && scoreObj.has("home") -> scoreObj.optInt("home")
                inPlay -> 0
                else -> null
            }
            val awayScore = when {
                obj.has("away_score") && !obj.isNull("away_score") -> obj.optInt("away_score")
                splitScore.second != null -> splitScore.second
                scoreObj != null && scoreObj.has("away") -> scoreObj.optInt("away")
                inPlay -> 0
                else -> null
            }

            val parsedMinute = parseLiveMinute(obj)
            val elapsedFallback = if (inPlay && parsedMinute == null && sportInfo.sportSlug == "football") {
                val mins = ChronoUnit.MINUTES.between(kickoffInstant, now).toInt()
                if (mins in 1..105) mins.coerceAtMost(90) else null
            } else null
            val minute = if (inPlay) (parsedMinute ?: elapsedFallback) else null

            val rawStatusText = obj.optString("status_text")
                .ifBlank { obj.optString("period") }
                .ifBlank { obj.optString("state") }
                .trim()
            val providerStatus = if (inPlay) {
                when {
                    rawStatusText.isNotBlank() -> rawStatusText
                    minute != null && sportInfo.sportSlug == "football" -> if (minute <= 45) "1H" else "2H"
                    else -> "LIVE"
                }
            } else null

            val quotes = quoteBuckets[rawId].orEmpty()
            val matchId = "movi-$rawId"
            val markets = buildSuppliedMarkets(
                matchId = matchId,
                home = home,
                away = away,
                supportsDraw = sportInfo.supportsDraw,
                quotes = quotes
            )
            if (markets.isEmpty()) return@forEach

            val effectiveKickoff = if (inPlay && kickoffInstant.isBefore(now.minus(165, ChronoUnit.MINUTES))) {
                now.minus(45, ChronoUnit.MINUTES)
            } else {
                kickoffInstant
            }

            matchEntities.add(
                MatchEntity(
                    id = matchId,
                    kickoffAt = effectiveKickoff.toString(),
                    status = status,
                    featured = isFeaturedLeague(leagueName) || status == "live",
                    published = true,
                    homeScore = homeScore,
                    awayScore = awayScore,
                    minute = minute,
                    providerStatus = providerStatus,
                    leagueId = leagueEntity.id,
                    leagueName = leagueEntity.name,
                    leagueCountry = leagueEntity.country,
                    sportId = sportInfo.sportId,
                    sportName = sportInfo.sportName,
                    sportSlug = sportInfo.sportSlug,
                    sportIcon = sportInfo.sportIcon,
                    homeTeamId = "tm-movi-${slugify(home)}",
                    homeTeamName = home,
                    awayTeamId = "tm-movi-${slugify(away)}",
                    awayTeamName = away,
                    marketsJson = WinPariDatabaseSeeder.serializeMarkets(markets),
                    statsJson = null
                )
            )
        }

        // Prioritize live fixtures first, then featured leagues, then upcoming kickoff time
        val sortedMatches = matchEntities
            .sortedWith(
                compareByDescending<MatchEntity> { it.status == "live" }
                    .thenByDescending { it.featured }
                    .thenBy { it.kickoffAt }
            )
            .take(250)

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

        MoviOddsSyncPayload(
            leagues = leaguesMap.values.toList(),
            matches = sortedMatches,
            oddLookups = oddLookups,
            liveCount = liveCount,
            upcomingCount = upcomingCount
        )
    }

    private fun parseLiveMinute(obj: JSONObject): Int? {
        val intKeys = listOf("minute", "live_minute", "elapsed", "match_minute")
        for (k in intKeys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val str = obj.optString(k).trim()
                val num = Regex("(\\d{1,3})").find(str)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (num != null && num > 0) return num.coerceAtMost(130)
            }
        }
        val strKeys = listOf("timer", "time", "clock", "match_time")
        for (k in strKeys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val str = obj.optString(k).trim()
                if (str.contains(":") || str.endsWith("'")) {
                    val num = Regex("^(\\d{1,3})").find(str)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (num != null && num > 0) return num.coerceAtMost(130)
                }
            }
        }
        return null
    }

    private fun buildSuppliedMarkets(
        matchId: String,
        home: String,
        away: String,
        supportsDraw: Boolean,
        quotes: List<JSONObject>
    ): List<Market> {
        if (quotes.isEmpty()) return emptyList()

        // Deduplicate by composite key (group_id, market_id, sel_id) per MoviOdds spec
        val deduped = linkedMapOf<String, JSONObject>()
        quotes.forEach { q ->
            if (q.optBoolean("suspended", false)) return@forEach
            val price = q.optDouble("odds_dec", Double.NaN).let {
                if (it.isFinite()) it else q.optString("odds_dec").toDoubleOrNull() ?: 0.0
            }
            if (!price.isFinite() || price <= 1.0) return@forEach
            val gid = q.optString("group_id").ifBlank { q.optString("market") }
            val mid = q.optString("market_id")
            val sid = q.optString("sel_id").ifBlank { "${q.optString("label")}_${q.optString("line")}" }
            deduped["$gid|$mid|$sid"] = q
        }
        if (deduped.isEmpty()) return emptyList()

        val grouped = linkedMapOf<String, MutableList<JSONObject>>()
        deduped.values.forEach { q ->
            val gid = q.optString("group_id").trim()
            val rawMarket = q.optString("market").trim()
            val mKey = normalizeMarketName(gid, rawMarket, supportsDraw)
            grouped.getOrPut(mKey) { mutableListOf() }.add(q)
        }

        return grouped.entries.mapNotNull { (marketName, items) ->
            val isMain = marketName == "1X2" || marketName == "Moneyline"
            val odds = items.mapIndexed { idx, q ->
                val rawLabel = q.optString("label").trim()
                val side = q.optString("side").trim().lowercase(Locale.ROOT)
                val line = if (q.has("line") && !q.isNull("line")) q.optString("line").trim() else ""
                val rawOdd = q.optDouble("odds_dec", Double.NaN).let {
                    if (it.isFinite()) it else q.optString("odds_dec").toDoubleOrNull() ?: 0.0
                }
                val price = kotlin.math.round(rawOdd * 100.0) / 100.0

                val (mappedLabel, order) = if (isMain) {
                    when {
                        rawLabel.equals(home, ignoreCase = true) ||
                            rawLabel == "1" ||
                            side == "home" -> "1" to 1
                        rawLabel.equals("Draw", ignoreCase = true) ||
                            rawLabel.equals("Tie", ignoreCase = true) ||
                            rawLabel.equals("X", ignoreCase = true) ||
                            side == "draw" -> "X" to 2
                        rawLabel.equals(away, ignoreCase = true) ||
                            rawLabel == "2" ||
                            side == "away" -> "2" to 3
                        else -> rawLabel.ifBlank { (idx + 1).toString() } to (idx + 1)
                    }
                } else {
                    val normalizedBase = when {
                        rawLabel.equals(home, ignoreCase = true) || side == "home" -> "Home"
                        rawLabel.equals(away, ignoreCase = true) || side == "away" -> "Away"
                        else -> rawLabel
                    }
                    val full = if (line.isNotBlank() && !normalizedBase.contains(line)) {
                        "$normalizedBase $line".trim()
                    } else {
                        normalizedBase
                    }
                    val labelOrder = when {
                        full.startsWith("Over", ignoreCase = true) -> idx * 2
                        full.startsWith("Under", ignoreCase = true) -> idx * 2 + 1
                        full == "1X" -> 1
                        full == "12" -> 2
                        full == "X2" -> 3
                        full.equals("Yes", ignoreCase = true) -> 1
                        full.equals("No", ignoreCase = true) -> 2
                        else -> idx + 1
                    }
                    full.ifBlank { "Pick ${idx + 1}" } to labelOrder
                }

                val gid = q.optString("group_id").ifBlank { slugify(marketName) }
                val sid = q.optString("sel_id").ifBlank { "${idx}_$order" }
                Odd(
                    id = "$matchId-$gid-$sid",
                    label = mappedLabel,
                    price = price,
                    sort = order,
                    result = "pending"
                )
            }
                .distinctBy { it.label }
                .sortedBy { it.sort }

            if (odds.isEmpty()) return@mapNotNull null
            Market(
                id = "$matchId-mk-${slugify(marketName)}",
                name = marketName,
                status = "open",
                sort = marketSortPriority(marketName),
                odds = odds
            )
        }.sortedWith(compareBy<Market> { it.sort }.thenBy { it.name })
    }

    private fun normalizeMarketName(gid: String, rawMarket: String, supportsDraw: Boolean): String {
        val lower = rawMarket.lowercase(Locale.ROOT)
        return when {
            gid == "40" || gid == "1777" ||
                lower == "full time result" || lower == "1x2" || lower == "match result" ||
                lower == "match winner" || lower == "moneyline (3-way)" -> if (supportsDraw) "1X2" else "Moneyline"
            lower == "moneyline" || lower == "winner" || lower == "head to head" -> if (supportsDraw) "1X2" else "Moneyline"
            gid == "10115" || gid == "10561" || lower.contains("double chance") -> "Double Chance"
            gid == "10565" || lower.contains("both teams") || lower == "btts" -> "Both Teams To Score"
            gid == "10563" || lower.contains("draw no bet") -> "Draw No Bet"
            gid == "421" || gid == "981" || gid == "10146" || lower == "goals over/under" || lower == "over/under" -> "Over/Under"
            gid == "10161" || gid == "13" || lower.contains("asian handicap") -> "Asian Handicap"
            gid == "10150" || lower.contains("1st half result") || lower.contains("half time result") -> "1st Half 1X2"
            gid == "10152" || lower.contains("1st half") && lower.contains("over/under") -> "1st Half Over/Under"
            gid == "10562" || lower.contains("correct score") -> "Correct Score"
            rawMarket.isNotBlank() -> rawMarket
            gid.isNotBlank() -> "Market $gid"
            else -> if (supportsDraw) "1X2" else "Moneyline"
        }
    }

    private fun marketSortPriority(name: String): Int {
        val l = name.lowercase(Locale.ROOT)
        return when {
            l == "1x2" || l == "moneyline" -> 1
            l.contains("double chance") -> 2
            l.contains("over/under") || l.contains("total") -> 3
            l.contains("both teams") || l == "btts" -> 4
            l.contains("handicap") || l.contains("spread") -> 5
            l.contains("draw no bet") -> 6
            l.contains("1st half") || l.contains("half time") -> 7
            l.contains("correct score") -> 8
            else -> 10
        }
    }

    private fun mapSport(raw: String): MoviSportInfo {
        val s = raw.lowercase(Locale.ROOT)
        return when {
            s.contains("esoccer") || s.contains("efootball") || s.contains("fifa") ->
                MoviSportInfo("sp-ef", "eFootball", "efootball", "🎮", true)
            s.contains("basketball") || s.contains("nba") || s.contains("euroleague") ->
                MoviSportInfo("sp-bk", "Basketball", "basketball", "🏀", false)
            s.contains("tennis") || s.contains("atp") || s.contains("wta") ->
                MoviSportInfo("sp-tn", "Tennis", "tennis", "🎾", false)
            s.contains("hockey") || s.contains("nhl") || s.contains("khl") ->
                MoviSportInfo("sp-ih", "Hockey", "hockey", "🏒", true)
            s.contains("handball") ->
                MoviSportInfo("sp-hb", "Handball", "handball", "🤾", true)
            s.contains("american_football") || s.contains("american football") || s.contains("nfl") ->
                MoviSportInfo("sp-af", "American Football", "american_football", "🏈", false)
            s.contains("baseball") || s.contains("mlb") ->
                MoviSportInfo("sp-bb", "Baseball", "baseball", "⚾", false)
            s.contains("cricket") ->
                MoviSportInfo("sp-cr", "Cricket", "cricket", "🏏", false)
            else ->
                MoviSportInfo("sp-fb", "Football", "football", "⚽", true)
        }
    }

    private fun extractMatchArray(root: Any): List<JSONObject> {
        val arr = when (root) {
            is JSONArray -> root
            is JSONObject -> root.optJSONArray("matches")
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("fixtures")
                ?: JSONArray()
            else -> JSONArray()
        }
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(it) }
            }
        }
    }

    private suspend fun requestJson(urlStr: String, apiKey: String, readTimeoutMs: Int = 20_000): Any =
        withContext(Dispatchers.IO) {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 12_000
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Encoding", "gzip")
                setRequestProperty("User-Agent", "WinPariAndroid/1.0")
                setRequestProperty("X-API-Key", apiKey)
            }
            try {
                val code = conn.responseCode
                val rawStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val decoded = wrapGzipIfNeeded(rawStream)
                val body = BufferedReader(InputStreamReader(decoded, Charsets.UTF_8)).use { it.readText() }
                if (code !in 200..299) {
                    val msg = runCatching {
                        JSONObject(body).optString("error").ifBlank { JSONObject(body).optString("message") }
                    }.getOrNull()
                    throw IllegalStateException("MoviOdds HTTP $code${if (!msg.isNullOrBlank()) ": $msg" else ""}")
                }
                val trimmed = body.trim()
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            } finally {
                conn.disconnect()
            }
        }

    private fun wrapGzipIfNeeded(input: InputStream): InputStream {
        val pb = PushbackInputStream(input, 2)
        val sig = ByteArray(2)
        val read = pb.read(sig)
        if (read > 0) pb.unread(sig, 0, read)
        val hasGzipMagic = read == 2 && sig[0] == 0x1f.toByte() && sig[1] == 0x8b.toByte()
        return if (hasGzipMagic) GZIPInputStream(pb) else pb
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

    private fun inferCountry(leagueName: String): String {
        val l = leagueName.lowercase(Locale.ROOT)
        return when {
            l.contains("england") || l.contains("premier league") || l.contains("efl") || l.contains("fa cup") -> "England"
            l.contains("spain") || l.contains("la liga") || l.contains("segunda") -> "Spain"
            l.contains("italy") || l.contains("serie a") || l.contains("serie b") -> "Italy"
            l.contains("germany") || l.contains("bundesliga") -> "Germany"
            l.contains("france") || l.contains("ligue 1") -> "France"
            l.contains("tanzania") || l.contains("nbc") -> "Tanzania"
            l.contains("kenya") -> "Kenya"
            l.contains("uganda") -> "Uganda"
            l.contains("uefa") || l.contains("champions") || l.contains("europa") || l.contains("euro") -> "Europe"
            l.contains("brazil") || l.contains("brasileirao") -> "Brazil"
            l.contains("argentina") -> "Argentina"
            l.contains("usa") || l.contains("mls") || l.contains("nba") || l.contains("nhl") || l.contains("nfl") || l.contains("mlb") -> "USA"
            l.contains("portugal") -> "Portugal"
            l.contains("netherlands") || l.contains("eredivisie") -> "Netherlands"
            l.contains("turkey") || l.contains("super lig") -> "Turkey"
            else -> "International"
        }
    }

    private fun isFeaturedLeague(leagueName: String): Boolean {
        val l = leagueName.lowercase(Locale.ROOT)
        return listOf(
            "premier league", "champions league", "la liga", "serie a",
            "bundesliga", "ligue 1", "europa", "nbc", "nba", "nhl", "atp", "wta"
        ).any { l.contains(it) }
    }
}
