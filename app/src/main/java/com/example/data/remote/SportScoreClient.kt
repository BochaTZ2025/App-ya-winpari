package com.example.data.remote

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
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream

data class SportScoreMatch(
    val id: String,
    val slug: String,
    val sport: String,
    val homeName: String,
    val awayName: String,
    val homeScore: Int?,
    val awayScore: Int?,
    val status: String, // "inprogress" | "notstarted" | "finished" | "postponed"
    val timer: String?,
    val competitionName: String,
    val competitionCountry: String,
    val competitionSlug: String,
    val kickoffIso: String,
    val statusText: String = ""
) {
    val uniqueKey: String
        get() = id.ifBlank { slug }.ifBlank { "$homeName-$awayName" }
}

data class SportScoreIncident(
    val minute: String,
    val side: String, // "home" | "away" | "neutral"
    val type: String, // "goal" | "yellow" | "red" | "sub" | "info"
    val player: String,
    val detail: String
)

data class SportScoreStatRow(
    val label: String,
    val homeValue: String,
    val awayValue: String
)

data class SportScoreMatchDetail(
    val match: SportScoreMatch,
    val incidents: List<SportScoreIncident>,
    val stats: List<SportScoreStatRow>,
    val homeLineup: List<String>,
    val awayLineup: List<String>
)

data class SportScoreStandingRow(
    val rank: Int,
    val teamName: String,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDiff: Int,
    val points: Int
)

data class SportScoreTopScorer(
    val rank: Int,
    val playerName: String,
    val teamName: String,
    val goals: Int,
    val assists: Int
)

data class SportScoreLeaguePreset(
    val slug: String,
    val sport: String,
    val title: String
)

object SportScoreClient {
    private const val WIDGET_BASE_URL = "https://sportscore.com/api/widget"
    private const val API_V1_BASE_URL = "https://sportscore.com/api/v1"

    val POPULAR_LEAGUES = listOf(
        SportScoreLeaguePreset("english-premier-league", "football", "Premier League"),
        SportScoreLeaguePreset("uefa-champions-league", "football", "Champions League"),
        SportScoreLeaguePreset("spanish-la-liga", "football", "La Liga"),
        SportScoreLeaguePreset("italian-serie-a", "football", "Serie A"),
        SportScoreLeaguePreset("bundesliga", "football", "Bundesliga"),
        SportScoreLeaguePreset("french-ligue-1", "football", "Ligue 1"),
        SportScoreLeaguePreset("uefa-europa-league", "football", "Europa League"),
        SportScoreLeaguePreset("national-basketball-association", "basketball", "NBA")
    )

    suspend fun fetchMatches(sport: String = "football", limit: Int = 50): List<SportScoreMatch> = coroutineScope {
        val s = URLEncoder.encode(sport, "UTF-8")
        val clamped = limit.coerceIn(1, 50)

        val liveDeferred = async(Dispatchers.IO) {
            runCatching { requestJson("$API_V1_BASE_URL/fixtures/?sport=$s&status=live&limit=$clamped&src=winpari") }
        }
        val upcomingDeferred = async(Dispatchers.IO) {
            runCatching { requestJson("$API_V1_BASE_URL/fixtures/?sport=$s&status=upcoming&limit=$clamped&src=winpari") }
        }
        val widgetDeferred = async(Dispatchers.IO) {
            runCatching { requestJson("$WIDGET_BASE_URL/matches/?sport=$s&limit=$clamped&src=winpari") }
        }

        val liveRes = liveDeferred.await()
        val upcomingRes = upcomingDeferred.await()
        val widgetRes = widgetDeferred.await()

        val roots = listOfNotNull(liveRes.getOrNull(), upcomingRes.getOrNull(), widgetRes.getOrNull())
        if (roots.isEmpty()) {
            val firstError = liveRes.exceptionOrNull() ?: widgetRes.exceptionOrNull() ?: upcomingRes.exceptionOrNull()
            throw (firstError ?: IllegalStateException("SportScore unavailable"))
        }

        val merged = linkedMapOf<String, SportScoreMatch>()
        roots.forEach { root ->
            val arr = extractArray(root, listOf("matches", "events", "data", "results"))
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseMatch(obj, sport) ?: continue
                val existing = merged[parsed.uniqueKey]
                if (existing == null || (existing.status != "inprogress" && parsed.status == "inprogress")) {
                    merged[parsed.uniqueKey] = parsed
                }
            }
        }
        merged.values.toList()
    }

    suspend fun fetchMatchDetail(
        sport: String,
        id: String,
        slug: String,
        fallback: SportScoreMatch? = null
    ): SportScoreMatchDetail = withContext(Dispatchers.IO) {
        val cleanId = id.trim()
        val cleanSlug = slug.trim()
        val queryParam = when {
            cleanId.isNotBlank() && !cleanId.contains(" ") -> "id=${URLEncoder.encode(cleanId, "UTF-8")}"
            cleanSlug.isNotBlank() -> "slug=${URLEncoder.encode(cleanSlug, "UTF-8")}"
            else -> ""
        }

        if (queryParam.isBlank()) {
            return@withContext SportScoreMatchDetail(
                match = fallback ?: emptyFallbackMatch(sport, cleanId, cleanSlug),
                incidents = emptyList(),
                stats = emptyList(),
                homeLineup = emptyList(),
                awayLineup = emptyList()
            )
        }

        val s = URLEncoder.encode(sport, "UTF-8")
        val root = requestJson("$WIDGET_BASE_URL/match/?sport=$s&$queryParam&src=winpari")
        val obj = when (root) {
            is JSONObject -> root.optJSONObject("match") ?: root.optJSONObject("data") ?: root
            else -> JSONObject()
        }

        val parsedMatch = parseMatch(obj, sport) ?: fallback ?: emptyFallbackMatch(sport, cleanId, cleanSlug)

        val incidentsArr = obj.optJSONArray("incidents")
            ?: obj.optJSONArray("timeline")
            ?: obj.optJSONArray("events")
            ?: (root as? JSONObject)?.optJSONArray("incidents")
            ?: JSONArray()
        val incidents = buildList {
            for (i in 0 until incidentsArr.length()) {
                val inc = incidentsArr.optJSONObject(i) ?: continue
                val min = optNonNullString(inc, "minute")
                    .ifBlank { optNonNullString(inc, "time") }
                    .ifBlank { optNonNullString(inc, "clock") }
                    .trim()
                val sideRaw = optNonNullString(inc, "team")
                    .ifBlank { optNonNullString(inc, "side") }
                    .ifBlank {
                        when {
                            inc.optBoolean("is_home", false) -> "home"
                            inc.optBoolean("is_away", false) -> "away"
                            else -> ""
                        }
                    }
                    .lowercase(Locale.ROOT)
                val side = when {
                    sideRaw.contains("home") || sideRaw == "1" -> "home"
                    sideRaw.contains("away") || sideRaw == "2" -> "away"
                    else -> "neutral"
                }
                val typeRaw = optNonNullString(inc, "type").ifBlank { optNonNullString(inc, "incident_type") }.lowercase(Locale.ROOT)
                val type = when {
                    typeRaw.contains("goal") -> "goal"
                    typeRaw.contains("yellow") -> "yellow"
                    typeRaw.contains("red") -> "red"
                    typeRaw.contains("sub") -> "sub"
                    else -> "info"
                }
                val player = optNonNullString(inc, "player")
                    .ifBlank { inc.optJSONObject("player")?.optString("name").orEmpty() }
                    .ifBlank { optNonNullString(inc, "text") }
                    .trim()
                val detail = optNonNullString(inc, "detail")
                    .ifBlank { optNonNullString(inc, "assist") }
                    .ifBlank { optNonNullString(inc, "reason") }
                    .trim()
                if (player.isNotBlank() || detail.isNotBlank()) {
                    add(SportScoreIncident(min, side, type, player.ifBlank { typeRaw }, detail))
                }
            }
        }

        val stats = mutableListOf<SportScoreStatRow>()
        val statsObj = obj.optJSONObject("statistics") ?: obj.optJSONObject("stats")
        val statsArr = obj.optJSONArray("statistics") ?: obj.optJSONArray("stats")
        if (statsArr != null) {
            for (i in 0 until statsArr.length()) {
                val st = statsArr.optJSONObject(i) ?: continue
                val label = optNonNullString(st, "label")
                    .ifBlank { optNonNullString(st, "name") }
                    .ifBlank { optNonNullString(st, "type") }
                    .trim()
                val suffix = optNonNullString(st, "suffix").trim()
                val hv = optNonNullString(st, "home").ifBlank { optNonNullString(st, "home_value") }.trim()
                val av = optNonNullString(st, "away").ifBlank { optNonNullString(st, "away_value") }.trim()
                if (label.isNotBlank() && (hv.isNotBlank() || av.isNotBlank())) {
                    stats.add(
                        SportScoreStatRow(
                            label = label,
                            homeValue = "${hv.ifBlank { "0" }}$suffix",
                            awayValue = "${av.ifBlank { "0" }}$suffix"
                        )
                    )
                }
            }
        } else if (statsObj != null) {
            val keys = statsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val sub = statsObj.optJSONObject(k) ?: continue
                val hv = optNonNullString(sub, "home").ifBlank { optNonNullString(sub, "h") }
                val av = optNonNullString(sub, "away").ifBlank { optNonNullString(sub, "a") }
                if (hv.isNotBlank() || av.isNotBlank()) {
                    stats.add(SportScoreStatRow(k.replace('_', ' ').replaceFirstChar { it.uppercase() }, hv, av))
                }
            }
        }

        val lineupsObj = obj.optJSONObject("lineups")
        val homeLineup = extractLineupNames(
            lineupsObj?.optJSONArray("home_xi")
                ?: lineupsObj?.optJSONArray("home")
                ?: obj.optJSONArray("home_lineup")
        )
        val awayLineup = extractLineupNames(
            lineupsObj?.optJSONArray("away_xi")
                ?: lineupsObj?.optJSONArray("away")
                ?: obj.optJSONArray("away_lineup")
        )

        SportScoreMatchDetail(
            match = parsedMatch,
            incidents = incidents,
            stats = stats,
            homeLineup = homeLineup,
            awayLineup = awayLineup
        )
    }

    suspend fun fetchStandings(sport: String = "football", slug: String = "english-premier-league"): List<SportScoreStandingRow> =
        withContext(Dispatchers.IO) {
            val s = URLEncoder.encode(sport, "UTF-8")
            val l = URLEncoder.encode(slug, "UTF-8")
            val root = requestJson("$WIDGET_BASE_URL/standings/?sport=$s&slug=$l&src=winpari")
            val arr = extractStandingsArray(root)
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val teamObj = row.optJSONObject("team")
                    val teamName = teamObj?.optString("name")
                        ?.ifBlank { optNonNullString(row, "team_name") }
                        ?: optNonNullString(row, "team").ifBlank { optNonNullString(row, "name") }
                    if (teamName.isBlank()) continue
                    val rank = optIntAny(row, "pos", "position", "rank", default = i + 1)
                    val played = optIntAny(row, "p", "played", "matches", "games", default = 0)
                    val won = optIntAny(row, "w", "won", "wins", default = 0)
                    val drawn = optIntAny(row, "d", "drawn", "draws", default = 0)
                    val lost = optIntAny(row, "l", "lost", "losses", default = 0)
                    val gf = optIntAny(row, "gf", "goals_for", default = 0)
                    val ga = optIntAny(row, "ga", "goals_against", default = 0)
                    val gd = if (row.has("gd") || row.has("goal_diff")) {
                        optIntAny(row, "gd", "goal_diff", default = gf - ga)
                    } else {
                        gf - ga
                    }
                    val pts = optIntAny(row, "pts", "points", default = won * 3 + drawn)
                    add(
                        SportScoreStandingRow(
                            rank = rank,
                            teamName = teamName.trim(),
                            played = played,
                            won = won,
                            drawn = drawn,
                            lost = lost,
                            goalsFor = gf,
                            goalsAgainst = ga,
                            goalDiff = gd,
                            points = pts
                        )
                    )
                }
            }.sortedBy { it.rank }
        }

    suspend fun fetchTopScorers(sport: String = "football", slug: String = "english-premier-league"): List<SportScoreTopScorer> =
        withContext(Dispatchers.IO) {
            val s = URLEncoder.encode(sport, "UTF-8")
            val l = URLEncoder.encode(slug, "UTF-8")
            val root = requestJson("$WIDGET_BASE_URL/topscorers/?sport=$s&slug=$l&src=winpari")
            val arr = extractArray(root, listOf("scorers", "topscorers", "players", "leaders", "data"))
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val playerObj = row.optJSONObject("player")
                    val playerName = playerObj?.optString("name")
                        ?.ifBlank { optNonNullString(row, "player_name") }
                        ?: optNonNullString(row, "player").ifBlank { optNonNullString(row, "name") }
                    if (playerName.isBlank()) continue
                    val teamObj = row.optJSONObject("team")
                    val teamName = teamObj?.optString("name")
                        ?.ifBlank { optNonNullString(row, "team_name") }
                        ?: optNonNullString(row, "team")
                    add(
                        SportScoreTopScorer(
                            rank = optIntAny(row, "rank", default = i + 1),
                            playerName = playerName.trim(),
                            teamName = teamName.trim(),
                            goals = optIntAny(row, "goals", "points", "value", default = 0),
                            assists = optIntAny(row, "assists", default = 0)
                        )
                    )
                }
            }
        }

    internal fun parseMatch(obj: JSONObject, sport: String): SportScoreMatch? {
        val homeObj = obj.optJSONObject("home")
        val awayObj = obj.optJSONObject("away")
        val homeName = (homeObj?.optString("name")
            ?: optNonNullString(obj, "home_team").ifBlank { optNonNullString(obj, "home") })
            .trim()
        val awayName = (awayObj?.optString("name")
            ?: optNonNullString(obj, "away_team").ifBlank { optNonNullString(obj, "away") })
            .trim()
        if (homeName.isBlank() || awayName.isBlank()) return null

        val url = optNonNullString(obj, "url")
        val urlSegments = url.split('/').filter { it.isNotBlank() }
        var urlSlug = ""
        var urlId = ""
        val matchSegIdx = urlSegments.indexOf("match")
        if (matchSegIdx >= 0) {
            if (matchSegIdx + 1 < urlSegments.size) urlSlug = urlSegments[matchSegIdx + 1]
            if (matchSegIdx + 2 < urlSegments.size) urlId = urlSegments[matchSegIdx + 2]
        }

        val id = optNonNullString(obj, "id")
            .ifBlank { optNonNullString(obj, "match_id") }
            .ifBlank { urlId }
            .trim()
        val slug = optNonNullString(obj, "slug")
            .ifBlank { urlSlug }
            .trim()

        val compObj = obj.optJSONObject("competition") ?: obj.optJSONObject("league")
        val compName = (compObj?.optString("name")
            ?: optNonNullString(obj, "competition").ifBlank { optNonNullString(obj, "league") })
            .ifBlank { "International" }
            .trim()
        val compCountry = (compObj?.optString("category")
            ?: compObj?.optString("country")
            ?: optNonNullString(obj, "country"))
            .trim()
        val compSlug = (compObj?.optString("slug") ?: optNonNullString(obj, "competition_slug")).trim()

        val rawStatus = optNonNullString(obj, "status").trim().lowercase(Locale.ROOT)
        val status = when {
            rawStatus in setOf("inprogress", "live", "1h", "2h", "ht", "playing") -> "inprogress"
            rawStatus in setOf("finished", "ft", "ended", "aet", "ap") -> "finished"
            rawStatus in setOf("postponed", "cancelled", "canceled") -> rawStatus
            else -> "notstarted"
        }

        val homeScore = parseNullableScore(obj, "home_score") ?: parseNullableScore(obj.optJSONObject("scores"), "home")
        val awayScore = parseNullableScore(obj, "away_score") ?: parseNullableScore(obj.optJSONObject("scores"), "away")

        val liveMin = optNonNullString(obj, "live_minute")
            .ifBlank { optNonNullString(obj, "timer") }
            .ifBlank { optNonNullString(obj, "live_time") }
            .ifBlank { optNonNullString(obj, "minute") }
            .trim()
        val statusText = optNonNullString(obj, "status_text").trim()
        val timer = when {
            liveMin.isNotBlank() && liveMin.all { it.isDigit() } -> "${liveMin}'"
            liveMin.isNotBlank() -> liveMin
            status == "inprogress" && statusText.isNotBlank() -> statusText
            else -> null
        }

        val kickoff = optNonNullString(obj, "time")
            .ifBlank { optNonNullString(obj, "kickoff") }
            .ifBlank { optNonNullString(obj, "start_time") }
            .trim()

        return SportScoreMatch(
            id = id,
            slug = slug,
            sport = sport,
            homeName = homeName,
            awayName = awayName,
            homeScore = homeScore,
            awayScore = awayScore,
            status = status,
            timer = timer,
            competitionName = compName,
            competitionCountry = compCountry,
            competitionSlug = compSlug,
            kickoffIso = kickoff,
            statusText = statusText
        )
    }

    private fun emptyFallbackMatch(sport: String, id: String, slug: String) = SportScoreMatch(
        id = id,
        slug = slug,
        sport = sport,
        homeName = "Home",
        awayName = "Away",
        homeScore = null,
        awayScore = null,
        status = "notstarted",
        timer = null,
        competitionName = "SportScore",
        competitionCountry = "",
        competitionSlug = "",
        kickoffIso = ""
    )

    private fun extractLineupNames(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                val name = when (item) {
                    is JSONObject -> optNonNullString(item, "name")
                        .ifBlank { item.optJSONObject("player")?.optString("name").orEmpty() }
                        .ifBlank { optNonNullString(item, "player") }
                    is String -> item
                    else -> ""
                }.trim()
                if (name.isNotBlank()) add(name)
            }
        }
    }

    internal fun extractStandingsArray(root: Any): JSONArray {
        if (root is JSONArray) return root
        if (root is JSONObject) {
            val tables = root.optJSONArray("tables")
            if (tables != null && tables.length() > 0) {
                val t0 = tables.optJSONObject(0)
                val rows = t0?.optJSONArray("rows") ?: t0?.optJSONArray("standings")
                if (rows != null) return rows
            }
            val direct = root.optJSONArray("standings")
                ?: root.optJSONArray("table")
                ?: root.optJSONArray("rows")
                ?: root.optJSONArray("data")
            if (direct != null) {
                val first = direct.optJSONObject(0)
                val nested = first?.optJSONArray("rows") ?: first?.optJSONArray("table")
                return nested ?: direct
            }
            val groups = root.optJSONArray("groups")
            if (groups != null && groups.length() > 0) {
                val g0 = groups.optJSONObject(0)
                return g0?.optJSONArray("rows") ?: g0?.optJSONArray("standings") ?: JSONArray()
            }
        }
        return JSONArray()
    }

    private fun extractArray(root: Any, keys: List<String>): JSONArray {
        if (root is JSONArray) return root
        if (root is JSONObject) {
            for (k in keys) {
                root.optJSONArray(k)?.let { return it }
            }
        }
        return JSONArray()
    }

    private fun parseNullableScore(obj: JSONObject?, key: String): Int? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        val raw = obj.optString(key).trim()
        if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
        return raw.toIntOrNull()
            ?: Regex("^(\\d+)").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun optNonNullString(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        val value = obj.optString(key).trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    private fun optIntAny(obj: JSONObject, vararg keys: String, default: Int): Int {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val raw = obj.opt(k)
                when (raw) {
                    is Number -> return raw.toInt()
                    is String -> raw.trim().toIntOrNull()?.let { return it }
                }
            }
        }
        return default
    }

    private fun requestJson(urlStr: String): Any {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("User-Agent", "WinPariAndroid/1.0")
        }
        try {
            val code = conn.responseCode
            val rawStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val decoded = wrapGzipIfNeeded(rawStream, conn.contentEncoding)
            val body = BufferedReader(InputStreamReader(decoded, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("error").ifBlank { JSONObject(body).optString("message") } }.getOrNull()
                throw IllegalStateException("SportScore HTTP $code${if (!msg.isNullOrBlank()) ": $msg" else ""}")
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
        return if (hasGzipMagic) GZIPInputStream(pb) else pb
    }
}
