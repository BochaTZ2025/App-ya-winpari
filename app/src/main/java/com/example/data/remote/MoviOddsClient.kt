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

object MoviOddsClient {
    private const val BASE_URL = "https://moviodds.com"
    private const val PLACEHOLDER_KEY = "MOVIODDS_API_KEY_PLACEHOLDER"

    suspend fun fetchSoccerMatchesAndOdds(): MoviOddsSyncPayload = coroutineScope {
        val apiKey = BuildConfig.MOVIODDS_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            throw IllegalStateException("MoviOdds API key missing (configure MOVIODDS_API_KEY in Secrets)")
        }

        val preMatchJob = async(Dispatchers.IO) {
            requestJson("$BASE_URL/odds?sport=soccer&groups=40", apiKey)
        }
        val inPlayJob = async(Dispatchers.IO) {
            runCatching { requestJson("$BASE_URL/odds?sport=soccer&in_play=1&groups=1777", apiKey) }.getOrNull()
        }

        val preRoot = preMatchJob.await()
        val liveRoot = inPlayJob.await()

        val rawPre = extractMatchArray(preRoot)
        val rawLive = if (liveRoot != null) extractMatchArray(liveRoot) else emptyList()

        // Merge by fixture id, prioritizing in-play metadata and combining unique quotes
        val byId = linkedMapOf<String, JSONObject>()
        val quoteBuckets = linkedMapOf<String, MutableList<JSONObject>>()

        fun ingest(items: List<JSONObject>, forceLive: Boolean) {
            items.forEach { obj ->
                val rawId = obj.optString("id").ifBlank { obj.optString("fixture_id") }.trim()
                if (rawId.isBlank()) return@forEach
                val copy = JSONObject(obj.toString())
                if (forceLive) copy.put("in_play", true)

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

        ingest(rawPre, forceLive = false)
        ingest(rawLive, forceLive = true)

        val now = Instant.now()
        val leaguesMap = linkedMapOf<String, LeagueEntity>()
        val matchEntities = mutableListOf<MatchEntity>()
        val oddLookups = mutableListOf<OddLookupEntity>()
        var liveCount = 0
        var upcomingCount = 0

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
                is JSONObject -> rawLeague.optString("name").ifBlank { "International Football" }
                is String -> rawLeague.ifBlank { "International Football" }
                else -> "International Football"
            }.trim()

            val country = obj.optString("country")
                .ifBlank { (rawLeague as? JSONObject)?.optString("country").orEmpty() }
                .ifBlank { inferCountry(leagueName) }

            val leagueId = "lg-movi-${slugify(leagueName)}"
            val leagueEntity = leaguesMap.getOrPut(leagueId) {
                LeagueEntity(
                    id = leagueId,
                    name = leagueName,
                    country = country,
                    sportId = "sp-fb",
                    sportName = "Football",
                    sportSlug = "football",
                    sportIcon = "⚽",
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
            val minute = when {
                obj.has("minute") && !obj.isNull("minute") -> obj.optInt("minute")
                inPlay -> 1
                else -> null
            }

            val quotes = quoteBuckets[rawId].orEmpty()
            val markets = buildSuppliedMarkets(
                matchId = "movi-$rawId",
                home = home,
                away = away,
                quotes = quotes
            )
            if (markets.isEmpty()) return@forEach

            val matchId = "movi-$rawId"
            val effectiveKickoff = if (inPlay && kickoffInstant.isBefore(now.minus(165, ChronoUnit.MINUTES))) {
                now.minus(45, ChronoUnit.MINUTES)
            } else {
                kickoffInstant
            }

            if (status == "live") liveCount++ else upcomingCount++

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
                    providerStatus = if (status == "live") "LIVE" else null,
                    leagueId = leagueEntity.id,
                    leagueName = leagueEntity.name,
                    leagueCountry = leagueEntity.country,
                    sportId = "sp-fb",
                    sportName = "Football",
                    sportSlug = "football",
                    sportIcon = "⚽",
                    homeTeamId = "tm-movi-${slugify(home)}",
                    homeTeamName = home,
                    awayTeamId = "tm-movi-${slugify(away)}",
                    awayTeamName = away,
                    marketsJson = WinPariDatabaseSeeder.serializeMarkets(markets),
                    statsJson = null
                )
            )

            val matchLabel = "$home vs $away"
            markets.forEach { mk ->
                mk.odds.forEach { od ->
                    oddLookups.add(
                        OddLookupEntity(
                            oddId = od.id,
                            matchId = matchId,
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
            matches = matchEntities.take(150),
            oddLookups = oddLookups,
            liveCount = liveCount,
            upcomingCount = upcomingCount
        )
    }

    private fun buildSuppliedMarkets(
        matchId: String,
        home: String,
        away: String,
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
            val gid = q.optString("group_id")
            val rawMarket = q.optString("market")
            val mKey = when {
                gid == "40" || gid == "1777" -> "1X2"
                rawMarket.equals("Full Time Result", ignoreCase = true) ||
                    rawMarket.equals("1X2", ignoreCase = true) ||
                    rawMarket.equals("Match Winner", ignoreCase = true) ||
                    rawMarket.equals("Moneyline", ignoreCase = true) -> "1X2"
                rawMarket.isNotBlank() -> rawMarket
                gid.isNotBlank() -> "Market $gid"
                else -> "1X2"
            }
            grouped.getOrPut(mKey) { mutableListOf() }.add(q)
        }

        var sortCounter = 1
        return grouped.entries.mapNotNull { (marketName, items) ->
            val is1x2 = marketName == "1X2"
            val odds = items.mapIndexed { idx, q ->
                val rawLabel = q.optString("label").trim()
                val side = q.optString("side").trim().lowercase(Locale.ROOT)
                val line = if (q.has("line") && !q.isNull("line")) q.optString("line").trim() else ""
                val rawOdd = q.optDouble("odds_dec", Double.NaN).let {
                    if (it.isFinite()) it else q.optString("odds_dec").toDoubleOrNull() ?: 0.0
                }
                val price = kotlin.math.round(rawOdd * 100.0) / 100.0

                val (mappedLabel, order) = if (is1x2) {
                    when {
                        rawLabel.equals(home, ignoreCase = true) ||
                            rawLabel == "1" ||
                            side == "home" -> "1" to 1
                        rawLabel.equals("Draw", ignoreCase = true) ||
                            rawLabel.equals("X", ignoreCase = true) ||
                            side == "draw" -> "X" to 2
                        rawLabel.equals(away, ignoreCase = true) ||
                            rawLabel == "2" ||
                            side == "away" -> "2" to 3
                        else -> rawLabel.ifBlank { (idx + 1).toString() } to (idx + 1)
                    }
                } else {
                    val full = if (line.isNotBlank() && !rawLabel.contains(line)) "$rawLabel $line".trim() else rawLabel
                    full.ifBlank { "Pick ${idx + 1}" } to (idx + 1)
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
                sort = if (is1x2) 1 else ++sortCounter,
                odds = odds
            )
        }.sortedBy { it.sort }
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

    private suspend fun requestJson(urlStr: String, apiKey: String): Any = withContext(Dispatchers.IO) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 15_000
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
                val msg = runCatching { JSONObject(body).optString("error").ifBlank { JSONObject(body).optString("message") } }.getOrNull()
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
            l.contains("usa") || l.contains("mls") -> "USA"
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
            "bundesliga", "ligue 1", "europa", "nbc"
        ).any { l.contains(it) }
    }
}
