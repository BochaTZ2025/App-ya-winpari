package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AuthSession
import com.example.domain.Lang
import com.example.domain.SecuritySettings
import com.example.domain.Selection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "winpari_prefs")

class PrefsStore(private val context: Context) {
    private object Keys {
        val LANG = stringPreferencesKey("sw_lang")
        val DARK_THEME = booleanPreferencesKey("sw_dark_theme")
        val SLIP_SELECTIONS = stringPreferencesKey("slip_selections")
        val SLIP_STAKE = stringPreferencesKey("slip_stake")
        val SLIP_ACCEPT_ODDS = booleanPreferencesKey("slip_accept_odds")
        val FAVORITE_LEAGUES = stringSetPreferencesKey("favorite_leagues")
        val AUTH_SESSION = stringPreferencesKey("auth_session")
        val AVIATOR_PANEL_MAP = stringPreferencesKey("aviator_panel_map")
        val QUICK_STAKES = stringPreferencesKey("quick_stakes")
        val SECURITY_SETTINGS = stringPreferencesKey("security_settings")
        val CASINO_SOUND_ENABLED = booleanPreferencesKey("casino_sound_enabled")
        val MOVIODDS_API_KEY = stringPreferencesKey("moviodds_api_key")
        val FANLINE_API_KEY = stringPreferencesKey("fanline_api_key")
    }

    val lang: Flow<Lang> = context.dataStore.data.map { prefs ->
        if (prefs[Keys.LANG] == "en") Lang.EN else Lang.SW
    }

    val darkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    val casinoSoundEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.CASINO_SOUND_ENABLED] ?: true
    }

    val moviOddsApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.MOVIODDS_API_KEY] ?: ""
    }

    val fanlineApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.FANLINE_API_KEY] ?: ""
    }

    val selections: Flow<List<Selection>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SLIP_SELECTIONS] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        Selection(
                            oddId = o.getString("oddId"),
                            matchId = o.getString("matchId"),
                            matchLabel = o.getString("matchLabel"),
                            marketName = o.getString("marketName"),
                            label = o.getString("label"),
                            price = o.getDouble("price")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    val stake: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SLIP_STAKE] ?: "1000"
    }

    val acceptOdds: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SLIP_ACCEPT_ODDS] ?: false
    }

    val favoriteLeagues: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_LEAGUES] ?: emptySet()
    }

    val quickStakes: Flow<List<Int>> = context.dataStore.data.map { prefs ->
        val defaultList = listOf(500, 1000, 5000, 10000)
        val raw = prefs[Keys.QUICK_STAKES] ?: return@map defaultList
        runCatching {
            val arr = JSONArray(raw)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optInt(i, 0)
                    if (v > 0) add(v)
                }
            }
            if (parsed.isEmpty()) defaultList else parsed.take(6)
        }.getOrDefault(defaultList)
    }

    val securitySettings: Flow<SecuritySettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SECURITY_SETTINGS] ?: return@map SecuritySettings()
        runCatching {
            val o = JSONObject(raw)
            SecuritySettings(
                lockEnabled = o.optBoolean("lockEnabled", false),
                biometricEnabled = o.optBoolean("biometricEnabled", true),
                securityPin = o.optString("securityPin", "")
            )
        }.getOrDefault(SecuritySettings())
    }

    val authSession: Flow<AuthSession?> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.AUTH_SESSION] ?: return@map null
        runCatching {
            val o = JSONObject(raw)
            val rolesArr = o.optJSONArray("roles")
            val roles = buildList {
                if (rolesArr != null) {
                    for (i in 0 until rolesArr.length()) add(rolesArr.getString(i))
                }
            }
            AuthSession(
                accessToken = o.getString("accessToken"),
                refreshToken = o.getString("refreshToken"),
                userId = o.getString("userId"),
                email = o.getString("email"),
                phone = o.getString("phone"),
                roles = roles
            )
        }.getOrNull()
    }

    suspend fun setLang(lang: Lang) {
        context.dataStore.edit { it[Keys.LANG] = if (lang == Lang.EN) "en" else "sw" }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setCasinoSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CASINO_SOUND_ENABLED] = enabled }
    }

    suspend fun setMoviOddsApiKey(key: String) {
        context.dataStore.edit { it[Keys.MOVIODDS_API_KEY] = key.trim() }
    }

    suspend fun setFanlineApiKey(key: String) {
        context.dataStore.edit { it[Keys.FANLINE_API_KEY] = key.trim() }
    }

    suspend fun setQuickStakes(values: List<Int>) {
        val cleaned = values.filter { it >= 100 }.distinct().sorted().take(6)
        val finalValues = if (cleaned.isEmpty()) listOf(500, 1000, 5000, 10000) else cleaned
        context.dataStore.edit { it[Keys.QUICK_STAKES] = JSONArray(finalValues).toString() }
    }

    suspend fun setSecuritySettings(settings: SecuritySettings) {
        val json = JSONObject().apply {
            put("lockEnabled", settings.lockEnabled)
            put("biometricEnabled", settings.biometricEnabled)
            put("securityPin", settings.securityPin)
        }.toString()
        context.dataStore.edit { it[Keys.SECURITY_SETTINGS] = json }
    }

    suspend fun saveSelections(list: List<Selection>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("oddId", s.oddId)
                    put("matchId", s.matchId)
                    put("matchLabel", s.matchLabel)
                    put("marketName", s.marketName)
                    put("label", s.label)
                    put("price", s.price)
                }
            )
        }
        context.dataStore.edit { it[Keys.SLIP_SELECTIONS] = arr.toString() }
    }

    suspend fun setStake(stake: String) {
        context.dataStore.edit { it[Keys.SLIP_STAKE] = stake }
    }

    suspend fun setAcceptOdds(accept: Boolean) {
        context.dataStore.edit { it[Keys.SLIP_ACCEPT_ODDS] = accept }
    }

    suspend fun toggleFavoriteLeague(leagueId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_LEAGUES] ?: emptySet()
            prefs[Keys.FAVORITE_LEAGUES] = if (leagueId in current) current - leagueId else current + leagueId
        }
    }

    suspend fun saveAuthSession(session: AuthSession?) {
        context.dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.AUTH_SESSION)
            } else {
                val o = JSONObject().apply {
                    put("accessToken", session.accessToken)
                    put("refreshToken", session.refreshToken)
                    put("userId", session.userId)
                    put("email", session.email)
                    put("phone", session.phone)
                    put("roles", JSONArray(session.roles))
                }
                prefs[Keys.AUTH_SESSION] = o.toString()
            }
        }
    }

    suspend fun setAviatorPanel(roundId: String, panel: Int) {
        context.dataStore.edit { prefs ->
            val map = runCatching { JSONObject(prefs[Keys.AVIATOR_PANEL_MAP] ?: "{}") }
                .getOrDefault(JSONObject())
            map.put(roundId, panel)
            prefs[Keys.AVIATOR_PANEL_MAP] = map.toString()
        }
    }

    val aviatorPanelMap: Flow<Map<String, Int>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.AVIATOR_PANEL_MAP] ?: return@map emptyMap()
        runCatching {
            val o = JSONObject(raw)
            buildMap {
                o.keys().forEach { k -> put(k, o.optInt(k, 0)) }
            }
        }.getOrDefault(emptyMap())
    }
}
