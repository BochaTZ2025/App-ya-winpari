package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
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
    val kickoffIso: String
)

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
    private const val BASE_URL = "https://sportscore.com/api/widget"

    val POPULAR_LEAGUES = listOf(
        SportScoreLeaguePreset("premier-league", "football", "Premier League"),
        SportScoreLeaguePreset("uefa-champions-league", "football", "Champions League"),
        SportScoreLeaguePreset("la-liga", "football", "La Liga"),
        SportScoreLeaguePreset("serie-a", "football", "Serie A"),
        SportScoreLeaguePreset("bundesliga", "football", "Bundesliga"),
        SportScoreLeaguePreset("ligue-1", "football", "Ligue 1"),
        SportScoreLeaguePreset("nba", "basketball", "NBA")
    )

    suspend fun fetchMatches(sport: String = "football", limit: Int = 50): List<SportScoreMatch> =
        withContext(Dispatchers.IO) {
            val s = URLEncoder.encode(sport, "UTF-8")
            val root = requestJson("$BASE_URL/matches/?sport=$s&limit=${limit.coerceIn(1, 50)}&src=winpari")
            val arr = extractArray(root, listOf("matches", "events", "data", "results"))
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { obj ->
                        parseMatch(obj, sport)?.let { add(it) }
                    }
                }
            }
        }

    suspend fun fetchMatchDetail(
        sport: String,
        id: String,
        slug: String,
        fallback: SportScoreMatch? = null
    ): SportScoreMatchDetail = withContext(Dispatchers.IO) {
        val s = URLEncoder.encode(sport, "UTF-8")
        val qParam = if (slug.isNotBlank()) "slug=${URLEncoder.encode(slug, "UTF-8")}" else "id=${URLEncoder.encode(id, "UTF-8")}"
        val root = requestJson("$BASE_URL/match/?sport=$s&$qParam&id=${URLEncoder.encode(id, "UTF-8")}&src=winpari")
        val obj = when (root) {
            is JSONObject -> root.optJSONObject("match") ?: root.optJSONObject("data") ?: root
            else -> JSONObject()
        }

        val parsedMatch = parseMatch(obj, sport) ?: fallback ?: SportScoreMatch(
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

        val incidentsArr = obj.optJSONArray("incidents")
            ?: obj.optJSONArray("timeline")
            ?: obj.optJSONArray("events")
            ?: (root as? JSONObject)?.optJSONArray("incidents")
            ?: JSONArray()
        val incidents = buildList {
            for (i in 0 until incidentsArr.length()) {
                val inc = incidentsArr.optJSONObject(i) ?: continue
                val min = inc.optString("minute")
                    .ifBlank { inc.optString("time") }
                    .ifBlank { inc.optString("clock") }
                    .trim()
                val sideRaw = inc.optString("team")
                    .ifBlank { inc.optString("side") }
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
                val typeRaw = inc.optString("type").ifBlank { inc.optString("incident_type") }.lowercase(Locale.ROOT)
                val type = when {
                    typeRaw.contains("goal") -> "goal"
                    typeRaw.contains("yellow") -> "yellow"
                    typeRaw.contains("red") -> "red"
                    typeRaw.contains("sub") -> "sub"
                    else -> "info"
                }
                val player = inc.optString("player")
                    .ifBlank { inc.optJSONObject("player")?.optString("name").orEmpty() }
                    .ifBlank { inc.optString("text") }
                    .trim()
                val detail = inc.optString("detail")
                    .ifBlank { inc.optString("assist") }
                    .ifBlank { inc.optString("reason") }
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
                val label = st.optString("name").ifBlank { st.optString("label") }.ifBlank { st.optString("type") }.trim()
                val hv = st.optString("home").ifBlank { st.optString("home_value") }.trim()
                val av = st.optString("away").ifBlank { st.optString("away_value") }.trim()
                if (label.isNotBlank() && (hv.isNotBlank() || av.isNotBlank())) {
                    stats.add(SportScoreStatRow(label, hv.ifBlank { "0" }, av.ifBlank { "0" }))
                }
            }
        } else if (statsObj != null) {
            val keys = statsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val sub = statsObj.optJSONObject(k) ?: continue
                val hv = sub.optString("home").ifBlank { sub.optString("h") }
                val av = sub.optString("away").ifBlank { sub.optString("a") }
                if (hv.isNotBlank() || av.isNotBlank()) {
                    stats.add(SportScoreStatRow(k.replace('_', ' ').replaceFirstChar { it.uppercase() }, hv, av))
                }
            }
        }

        val lineupsObj = obj.optJSONObject("lineups")
        val homeLineup = extractLineupNames(
            obj.optJSONArray("home_lineup") ?: lineupsObj?.optJSONArray("home")
        )
        val awayLineup = extractLineupNames(
            obj.optJSONArray("away_lineup") ?: lineupsObj?.optJSONArray("away")
        )

        SportScoreMatchDetail(
            match = parsedMatch,
            incidents = incidents,
            stats = stats,
            homeLineup = homeLineup,
            awayLineup = awayLineup
        )
    }

    suspend fun fetchStandings(sport: String = "football", slug: String = "premier-league"): List<SportScoreStandingRow> =
        withContext(Dispatchers.IO) {
            val s = URLEncoder.encode(sport, "UTF-8")
            val l = URLEncoder.encode(slug, "UTF-8")
            val root = requestJson("$BASE_URL/standings/?sport=$s&slug=$l&src=winpari")
            val arr = extractStandingsArray(root)
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val teamObj = row.optJSONObject("team")
                    val teamName = teamObj?.optString("name")
                        ?.ifBlank { row.optString("team_name") }
                        ?: row.optString("team").ifBlank { row.optString("name") }
                    if (teamName.isBlank()) continue
                    val rank = row.optInt("position", row.optInt("rank", i + 1))
                    val played = row.optInt("played", row.optInt("matches", row.optInt("games", 0)))
                    val won = row.optInt("won", row.optInt("wins", 0))
                    val drawn = row.optInt("drawn", row.optInt("draws", 0))
                    val lost = row.optInt("lost", row.optInt("losses", 0))
                    val gf = row.optInt("goals_for", row.optInt("gf", 0))
                    val ga = row.optInt("goals_against", row.optInt("ga", 0))
                    val gd = if (row.has("goal_diff") || row.has("gd")) {
                        row.optInt("goal_diff", row.optInt("gd", gf - ga))
                    } else {
                        gf - ga
                    }
                    val pts = row.optInt("points", row.optInt("pts", won * 3 + drawn))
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

    suspend fun fetchTopScorers(sport: String = "football", slug: String = "premier-league"): List<SportScoreTopScorer> =
        withContext(Dispatchers.IO) {
            val s = URLEncoder.encode(sport, "UTF-8")
            val l = URLEncoder.encode(slug, "UTF-8")
            val root = requestJson("$BASE_URL/topscorers/?sport=$s&slug=$l&src=winpari")
            val arr = extractArray(root, listOf("topscorers", "scorers", "players", "leaders", "data"))
            buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val playerObj = row.optJSONObject("player")
                    val playerName = playerObj?.optString("name")
                        ?.ifBlank { row.optString("player_name") }
                        ?: row.optString("player").ifBlank { row.optString("name") }
                    if (playerName.isBlank()) continue
                    val teamObj = row.optJSONObject("team")
                    val teamName = teamObj?.optString("name")
                        ?.ifBlank { row.optString("team_name") }
                        ?: row.optString("team")
                    add(
                        SportScoreTopScorer(
                            rank = row.optInt("rank", i + 1),
                            playerName = playerName.trim(),
                            teamName = teamName.trim(),
                            goals = row.optInt("goals", row.optInt("points", row.optInt("value", 0))),
                            assists = row.optInt("assists", 0)
                        )
                    )
                }
            }
        }

    private fun parseMatch(obj: JSONObject, sport: String): SportScoreMatch? {
        val homeObj = obj.optJSONObject("home")
        val awayObj = obj.optJSONObject("away")
        val homeName = (homeObj?.optString("name")
            ?: obj.optString("home_team")
            .ifBlank { obj.optString("home") })
            .trim()
        val awayName = (awayObj?.optString("name")
            ?: obj.optString("away_team")
            .ifBlank { obj.optString("away") })
            .trim()
        if (homeName.isBlank() || awayName.isBlank()) return null

        val id = obj.optString("id").ifBlank { obj.optString("match_id") }.ifBlank { "$homeName-$awayName" }.trim()
        val slug = obj.optString("slug").trim()
        val compObj = obj.optJSONObject("competition") ?: obj.optJSONObject("league")
        val compName = (compObj?.optString("name") ?: obj.optString("competition").ifBlank { obj.optString("league") })
            .ifBlank { "International" }
            .trim()
        val compCountry = (compObj?.optString("category")
            ?: compObj?.optString("country")
            ?: obj.optString("country"))
            .trim()
        val compSlug = (compObj?.optString("slug") ?: obj.optString("competition_slug")).trim()

        val rawStatus = obj.optString("status").trim().lowercase(Locale.ROOT)
        val status = when {
            rawStatus in setOf("inprogress", "live", "1h", "2h", "ht", "playing") -> "inprogress"
            rawStatus in setOf("finished", "ft", "ended", "aet", "ap") -> "finished"
            rawStatus in setOf("postponed", "cancelled", "canceled") -> rawStatus
            else -> "notstarted"
        }

        val homeScore = parseNullableScore(obj, "home_score") ?: parseNullableScore(obj.optJSONObject("scores"), "home")
        val awayScore = parseNullableScore(obj, "away_score") ?: parseNullableScore(obj.optJSONObject("scores"), "away")
        val timer = obj.optString("timer")
            .ifBlank { obj.optString("live_time") }
            .ifBlank { obj.optString("minute") }
            .trim()
            .ifBlank { null }
        val kickoff = obj.optString("time")
            .ifBlank { obj.optString("kickoff") }
            .ifBlank { obj.optString("start_time") }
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
            kickoffIso = kickoff
        )
    }

    private fun extractLineupNames(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                val name = when (item) {
                    is JSONObject -> item.optString("name")
                        .ifBlank { item.optJSONObject("player")?.optString("name").orEmpty() }
                        .ifBlank { item.optString("player") }
                    is String -> item
                    else -> ""
                }.trim()
                if (name.isNotBlank()) add(name)
            }
        }
    }

    private fun extractStandingsArray(root: Any): JSONArray {
        if (root is JSONArray) return root
        if (root is JSONObject) {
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
        return raw.toIntOrNull() ?: obj.optInt(key)
    }

    private fun requestJson(urlStr: String): Any {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("User-Agent", "WinPariAndroid/1.0")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val decoded = if (conn.contentEncoding?.contains("gzip", ignoreCase = true) == true) {
                GZIPInputStream(stream)
            } else {
                stream
            }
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
}
