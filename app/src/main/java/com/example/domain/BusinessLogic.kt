package com.example.domain

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class CountryCode(
    val code: String,
    val displayName: String,
    val dial: String,
    val currency: String,
    val flag: String,
    val placeholder: String
) {
    TZ("TZ", "Tanzania", "255", "TZS", "🇹🇿", "0712 345 678"),
    UG("UG", "Uganda", "256", "UGX", "🇺🇬", "0772 345 678"),
    KE("KE", "Kenya", "254", "KES", "🇰🇪", "0712 345 678"),
    NG("NG", "Nigeria", "234", "NGN", "🇳🇬", "0803 123 4567"),
    GH("GH", "Ghana", "233", "GHS", "🇬🇭", "024 123 4567"),
    ZM("ZM", "Zambia", "260", "ZMW", "🇿🇲", "097 123 4567"),
    RW("RW", "Rwanda", "250", "RWF", "🇷🇼", "0788 345 678");

    companion object {
        val activeCountries = listOf(TZ, UG)
        fun fromCode(code: String?): CountryCode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TZ
    }
}

data class TzNetwork(
    val id: String, // "voda" | "yas" | "airtel" | "halotel"
    val name: String,
    val provider: String, // "M-Pesa" | "Tigo Pesa" | "Airtel Money" | "HaloPesa"
    val wallet: String
)

object NetworkHelper {
    private val networks = mapOf(
        "voda" to TzNetwork("voda", "Vodacom", "M-Pesa", "M-Pesa"),
        "yas" to TzNetwork("yas", "Yas", "Tigo Pesa", "Mixx by Yas"),
        "airtel" to TzNetwork("airtel", "Airtel", "Airtel Money", "Airtel Money"),
        "halotel" to TzNetwork("halotel", "Halotel", "HaloPesa", "HaloPesa")
    )

    private val prefixes = mapOf(
        "72" to "voda", "74" to "voda", "75" to "voda", "76" to "voda", "79" to "voda",
        "65" to "yas", "67" to "yas", "70" to "yas", "71" to "yas", "77" to "yas",
        "66" to "airtel", "68" to "airtel", "69" to "airtel", "78" to "airtel",
        "61" to "halotel", "62" to "halotel"
    )

    fun detectNetwork(input: String): TzNetwork? {
        val d = input.filter { it.isDigit() }
        val local = when {
            d.startsWith("255") -> d.drop(3)
            d.startsWith("0") -> d.drop(1)
            else -> d
        }
        val id = if (local.length >= 2) prefixes[local.take(2)] else null
        return id?.let { networks[it] }
    }

    fun formatLocalPhone(input: String): String {
        var d = input.filter { it.isDigit() }
        if (d.startsWith("255")) d = "0" + d.drop(3)
        d = d.take(10)
        val parts = listOfNotNull(
            d.take(4).ifEmpty { null },
            d.drop(4).take(3).ifEmpty { null },
            d.drop(7).ifEmpty { null }
        )
        return parts.joinToString(" ")
    }
}

object CountryHelper {
    private val mobileStart = mapOf(
        CountryCode.TZ to Regex("^[67].*"),
        CountryCode.KE to Regex("^[17].*"),
        CountryCode.UG to Regex("^7.*"),
        CountryCode.RW to Regex("^7.*")
    )

    fun normalizeCountryPhone(input: String, country: CountryCode): String? {
        val d = input.filter { it.isDigit() }
        val local = when {
            d.length == 10 && d.startsWith("0") -> d.drop(1)
            d.length == 12 && d.startsWith(country.dial) -> d.drop(3)
            d.length == 9 -> d
            else -> null
        } ?: return null
        val regex = mobileStart[country] ?: return null
        if (!regex.matches(local)) return null
        return country.dial + local
    }

    fun countryFromPhone(intl: String): CountryCode {
        val d = intl.filter { it.isDigit() }
        return CountryCode.entries.firstOrNull { d.startsWith(it.dial) } ?: CountryCode.TZ
    }
}

object PhoneAuthHelper {
    const val ADMIN_INTL_PHONE = "255626615508"
    fun phoneToEmail(phone: String): String = "$phone@sportwin.app"
    fun pinToPassword(pin: String): String = "sw-$pin-pin"
    fun isAdminPhone(intlPhone: String): Boolean = intlPhone == ADMIN_INTL_PHONE
}

object TicketCodeHelper {
    // 32 unambiguous uppercase alphanumeric characters (excludes O/0 and I/1)
    const val VERIFY_CHARSET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val supportedPrefixes = setOf("TZ", "UG", "KE", "NG", "GH", "ZM", "RW")

    fun resolveCountryPrefix(countryCode: String?, currency: String?): String {
        val code = countryCode?.trim()?.uppercase(Locale.ROOT)
        if (code != null && code in supportedPrefixes) return code
        return when (currency?.trim()?.uppercase(Locale.ROOT)) {
            "TZS" -> "TZ"
            "UGX" -> "UG"
            "KES" -> "KE"
            "NGN" -> "NG"
            "GHS" -> "GH"
            "ZMW" -> "ZM"
            "RWF" -> "RW"
            else -> "TZ"
        }
    }

    fun countryNameFromPrefix(prefix: String): String {
        return when (prefix.uppercase(Locale.ROOT)) {
            "TZ" -> "Tanzania"
            "UG" -> "Uganda"
            "KE" -> "Kenya"
            "NG" -> "Nigeria"
            "GH" -> "Ghana"
            "ZM" -> "Zambia"
            "RW" -> "Rwanda"
            else -> "Tanzania"
        }
    }

    fun generateNumericTicketId(random: java.security.SecureRandom): String {
        val num = 10_000_000 + random.nextInt(90_000_000)
        return num.toString()
    }

    fun generateVerificationCode(prefix: String, random: java.security.SecureRandom): String {
        val cleanPrefix = resolveCountryPrefix(prefix, null)
        return buildString(13) {
            append(cleanPrefix)
            repeat(11) {
                append(VERIFY_CHARSET[random.nextInt(VERIFY_CHARSET.length)])
            }
        }
    }

    fun maskPhonePublic(phone: String?): String {
        val digits = phone?.filter(Char::isDigit).orEmpty()
        if (digits.length < 6) return "Anonymous Winner"
        return "+${digits.take(3)} *** ${digits.takeLast(3)}"
    }
}

object PaymentRouting {
    fun gatewayEnabled(settings: SiteSettings?, gateway: String): Boolean {
        if (settings == null) return gateway != "TAIFAPAY"
        return when (gateway) {
            "SONICPESA" -> settings.sonicpesaEnabled
            "TAIFAPAY" -> settings.taifapayEnabled
            else -> settings.ablinerEnabled
        }
    }

    fun depositGateway(phone: String, settings: SiteSettings?): String {
        val digits = phone.filter { it.isDigit() }
        val country = CountryHelper.countryFromPhone(digits)
        if (country != CountryCode.TZ && country != CountryCode.UG) {
            throw IllegalArgumentException("Malipo yanapatikana Tanzania na Uganda tu.")
        }
        if (country == CountryCode.UG) {
            CountryHelper.normalizeCountryPhone(digits, CountryCode.UG)
                ?: throw IllegalArgumentException("Weka namba sahihi ya Uganda.")
            return "ABLINER"
        }
        if (!Regex("^(?:0|255)[67]\\d{8}$").matches(digits)) {
            throw IllegalArgumentException("Weka namba sahihi ya simu.")
        }
        val net = NetworkHelper.detectNetwork(digits)
            ?: throw IllegalArgumentException("Mtandao wa simu haujatambuliwa.")
        if (gatewayEnabled(settings, "TAIFAPAY")) return "TAIFAPAY"
        return if (net.id == "voda") "SONICPESA" else "ABLINER"
    }
}

object PayoutCalculator {
    private fun r2(n: Double): Double = ((n + 1e-9) * 100.0).roundToLong() / 100.0

    fun qualifyingMatchLegs(selections: List<Selection>, minOdds: Double): Int {
        return selections.groupBy { it.matchId }.count { (_, legs) ->
            val combinedMatchOdds = legs.fold(1.0) { acc, l -> acc * l.price }
            combinedMatchOdds >= minOdds
        }
    }

    fun calcPayout(
        stake: Double,
        prices: List<Double>,
        cfg: PayoutConfig,
        qualifyingLegsOverride: Int? = null,
        isFreeBet: Boolean = false
    ): Payout {
        val odds = prices.fold(1.0) { acc, p -> acc * p }
        val qual = qualifyingLegsOverride ?: prices.count { it >= cfg.bonusMinOdds }
        val rules = cfg.bonusRules.sortedBy { it.legs }
        val bonusPct = if (qual > 0 && !isFreeBet) {
            rules.filter { it.legs <= qual }.maxOfOrNull { it.pct } ?: 0.0
        } else 0.0
        val s = max(0.0, stake)
        val gross = r2(s * odds)
        val net = max(gross - s, 0.0)
        val bonus = if (isFreeBet) 0.0 else r2((net * bonusPct) / 100.0)
        val taxable = net + if (cfg.taxIncludeBonus) bonus else 0.0
        val tax = r2((taxable * cfg.taxRate) / 100.0)
        val maxCap = cfg.maxPayout ?: Double.MAX_VALUE
        val rawReturn = if (isFreeBet) max(gross - s - tax, 0.0) else gross + bonus - tax
        val payout = r2(min(rawReturn, maxCap))
        return Payout(
            totalOdds = r2(odds),
            gross = gross,
            net = r2(net),
            bonusPct = bonusPct,
            bonus = bonus,
            taxable = r2(taxable),
            taxRate = cfg.taxRate,
            tax = tax,
            payout = payout,
            qualifyingLegs = qual,
            nextRule = rules.firstOrNull { it.legs > qual }
        )
    }
}

object BetBuilderHelper {
    fun sameMatchGroups(selections: List<Selection>): Map<String, List<Selection>> =
        selections.groupBy { it.matchId }.filter { it.value.size > 1 }

    fun isBetBuilderSlip(selections: List<Selection>): Boolean =
        sameMatchGroups(selections).isNotEmpty()
}

object SystemBetCalculator {
    private fun r2(n: Double): Double = ((n + 1e-9) * 100.0).roundToLong() / 100.0

    fun nCr(n: Int, k: Int): Int {
        if (k < 0 || k > n) return 0
        if (k == 0 || k == n) return 1
        var res = 1L
        val kk = min(k, n - k)
        for (i in 0 until kk) {
            res = res * (n - i) / (i + 1)
        }
        return res.toInt()
    }

    fun combinations(prices: List<Double>, k: Int): List<List<Double>> {
        if (k <= 0 || k > prices.size) return emptyList()
        val out = mutableListOf<List<Double>>()
        fun backtrack(start: Int, cur: MutableList<Double>) {
            if (cur.size == k) {
                out.add(cur.toList())
                return
            }
            for (i in start until prices.size) {
                cur.add(prices[i])
                backtrack(i + 1, cur)
                cur.removeAt(cur.lastIndex)
            }
        }
        backtrack(0, mutableListOf())
        return out
    }

    fun optionsFor(prices: List<Double>, unitStake: Double, cfg: PayoutConfig): List<SystemBetOption> {
        val n = prices.size
        if (n < 3) return emptyList()
        val s = max(0.0, unitStake)
        return (2 until n).map { k ->
            val combos = combinations(prices, k)
            val comboPayouts = combos.map { combo ->
                PayoutCalculator.calcPayout(s, combo, cfg).payout
            }
            val minWin = comboPayouts.minOrNull() ?: 0.0
            val maxWin = r2(comboPayouts.sum())
            SystemBetOption(
                k = k,
                n = n,
                label = "System $k/$n",
                combinations = combos.size,
                unitStake = s,
                totalStake = r2(s * combos.size),
                minWin = minWin,
                maxWin = min(maxWin, cfg.maxPayout ?: Double.MAX_VALUE)
            )
        }
    }
}

object CashoutHelper {
    private fun r2(n: Double): Double = ((n + 1e-9) * 100.0).roundToLong() / 100.0

    fun quoteForBet(bet: BetRow, matchesMap: Map<String, MatchRow>): CashoutQuote? {
        if (bet.status != "pending") return null
        if (bet.legs.isEmpty()) return null
        if (bet.legs.any { it.result == "lost" }) return null

        var factor = 0.90
        var wonMultiplier = 1.0
        var hasSettledOrLive = false

        bet.legs.forEach { leg ->
            when (leg.result) {
                "won" -> {
                    wonMultiplier *= leg.price
                    hasSettledOrLive = true
                }
                "void" -> {
                    hasSettledOrLive = true
                }
                else -> {
                    val m = matchesMap[leg.matchId]
                    if (m != null && m.status == "live") {
                        hasSettledOrLive = true
                        val minute = (m.minute ?: 0).coerceIn(1, 90)
                        val hs = m.homeScore ?: 0
                        val asScore = m.awayScore ?: 0
                        val leadingSide = when {
                            hs > asScore -> "1"
                            asScore > hs -> "2"
                            else -> "X"
                        }
                        if (leg.selectionLabel == leadingSide) {
                            factor += 0.04 * (minute / 90.0)
                        } else {
                            factor -= 0.12 * (minute / 90.0)
                        }
                    }
                }
            }
        }

        val baseOffer = if (hasSettledOrLive) {
            bet.stake * wonMultiplier * factor.coerceIn(0.45, 1.35)
        } else {
            // Pre-match immediate cashout carries small 8% house spread
            bet.stake * 0.92
        }
        val capped = min(r2(baseOffer), r2(bet.finalPayout * 0.95)).coerceAtLeast(10.0)
        return CashoutQuote(betId = bet.id, offerAmount = capped, eligible = true)
    }
}

object MarketViewHelper {
    fun suppliedMarkets(markets: List<Market>): List<Market> {
        return markets.mapNotNull { market ->
            val validOdds = market.odds.filter { it.price.isFinite() && it.price > 1.0 }
            if (validOdds.isEmpty()) null else market.copy(odds = validOdds)
        }
    }

    fun marketGroup(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            Regex("half|halftime|ht/|1st|2nd|quarter|period|kipindi").containsMatchIn(lower) -> "Vipindi"
            Regex("goal|total|over|under|btts|score|mabao|points").containsMatchIn(lower) -> "Mabao / Totals"
            Regex("handicap|asian|spread").containsMatchIn(lower) -> "Handicap / Spread"
            else -> "Matokeo"
        }
    }

    fun matchesPreferredMarket(marketName: String, preferred: String): Boolean {
        if (preferred.isBlank() || preferred.equals("All", ignoreCase = true) || preferred.equals("Yote", ignoreCase = true)) {
            return false
        }
        val m = marketName.lowercase(Locale.ROOT)
        val p = preferred.lowercase(Locale.ROOT)
        if (m == p) return true
        return when {
            p == "1x2" || p == "1x2 / ml" || p == "moneyline" ->
                m == "1x2" || m == "moneyline" || m.contains("match result") || m.contains("full time result") || m.contains("match winner")
            p == "over/under" || p == "totals" ->
                m.contains("over/under") || m.contains("total") || m.contains("goals")
            p == "dc" || p == "double chance" ->
                m.contains("double chance")
            p == "btts" || p.contains("both teams") ->
                m.contains("both teams") || m == "btts"
            p.contains("spread") || p.contains("handicap") ->
                m.contains("spread") || m.contains("handicap")
            p.contains("1st half") ->
                m.contains("1st half") || m.contains("half time") || m.contains("1h")
            p == "dnb" || p.contains("draw no bet") ->
                m.contains("draw no bet")
            else -> m.contains(p)
        }
    }

    fun previewMarkets(
        markets: List<Market>,
        preferred: String = "1X2",
        boosted: Boolean = false
    ): List<Market> {
        val supplied = suppliedMarkets(markets)
        return supplied.sortedWith(
            compareByDescending<Market> { matchesPreferredMarket(it.name, preferred) }
                .thenByDescending { if (boosted) Regex("1UP|2UP", RegexOption.IGNORE_CASE).containsMatchIn(it.name) else false }
                .thenBy { it.sort }
        ).take(3)
    }
}

object MatchFilterHelper {
    const val LIVE_VISIBILITY_MINUTES = 180L
    private val terminalStatuses = setOf(
        "finished", "after et", "after pen.", "cancelled", "canc.",
        "aban.", "abandoned", "postponed", "postp.", "interrupted",
        "int.", "awarded", "walkover"
    )

    fun isVisibleLiveMatch(match: MatchRow, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (match.status != "live") return true
        val pStatus = match.providerStatus?.trim()?.lowercase(Locale.ROOT) ?: ""
        if (pStatus in terminalStatuses) return false
        val kickoff = runCatching { Instant.parse(match.kickoffAt).toEpochMilli() }.getOrNull() ?: return false
        return kickoff > nowMillis - LIVE_VISIBILITY_MINUTES * 60_000L
    }

    fun homeMatchRows(
        rows: List<MatchRow>,
        status: String,
        sport: String,
        leagueId: String? = null
    ): List<MatchRow> {
        return rows.filter {
            it.status == status &&
                (sport.isBlank() || sport == "all" || it.league.sport.slug == sport) &&
                (leagueId == null || it.league.id == leagueId)
        }
    }
}

object TimeFormatter {
    private val eatZone: ZoneId = ZoneId.of("Africa/Dar_es_Salaam")
    private val hmFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
    private val dayFmt = DateTimeFormatter.ofPattern("EEE dd/MM HH:mm", Locale.UK)
    private val ticketFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss", Locale.UK)
    private val statementFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.UK)
    private val isoDateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun eatDateKey(iso: String): String {
        return runCatching {
            Instant.parse(iso).atZone(eatZone).toLocalDate().format(isoDateFmt)
        }.getOrDefault("")
    }

    fun kickoff(iso: String): String {
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        val zoned = instant.atZone(eatZone)
        val today = LocalDate.now(eatZone)
        val date = zoned.toLocalDate()
        return when (date) {
            today -> "Today ${zoned.format(hmFmt)} EAT"
            today.plusDays(1) -> "Tomorrow ${zoned.format(hmFmt)} EAT"
            else -> "${zoned.format(dayFmt)} EAT"
        }
    }

    fun ticketTime(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        return "${instant.atZone(eatZone).format(ticketFmt)} EAT"
    }

    fun statementDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        return instant.atZone(eatZone).format(statementFmt)
    }

    fun shortDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        return ZonedDateTime.ofInstant(instant, eatZone).toLocalDate().format(isoDateFmt)
    }
}

object MoneyFormatter {
    fun money(v: Double?, currency: String = "TZS"): String {
        val n = v ?: 0.0
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = if (n % 1.0 == 0.0) 0 else 2
        }
        return "$currency ${nf.format(n)}"
    }

    fun tsh(v: Double?): String {
        val n = v ?: 0.0
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return nf.format(n)
    }

    fun intComma(v: Number): String {
        return NumberFormat.getNumberInstance(Locale.US).format(v)
    }
}

object AviatorLogic {
    private val robots = listOf(
        Triple("BOT-01", 1000, 1.24),
        Triple("BOT-02", 500, 1.68),
        Triple("BOT-03", 2000, 2.15),
        Triple("BOT-04", 300, 2.82),
        Triple("BOT-05", 1500, 3.60),
        Triple("BOT-06", 800, 5.10)
    )

    fun validStake(stake: Double, min: Double, max: Double, balance: Double): Boolean {
        return stake.isFinite() && stake >= min && stake <= max && stake <= balance
    }

    fun canStartStake(
        stake: Double,
        min: Double,
        max: Double,
        balance: Double,
        activeRound: Boolean,
        busy: Boolean
    ): Boolean = !activeRound && !busy && validStake(stake, min, max, balance)

    fun demoFrame(tick: Int): AviatorDemoFrame {
        val second = max(0, tick) % 20
        val multiplier = min(3.25, 1.0 + second * 0.15)
        val ended = second >= 15
        val rows = robots.map { (id, stake, target) ->
            val cashed = target <= multiplier
            val status = when {
                cashed -> "cashed"
                ended -> "crashed"
                else -> "flying"
            }
            val payout = if (cashed) (stake * target).roundToLong().toInt() else 0
            AviatorDemoRow(id = id, stake = stake, target = target, status = status, payout = payout)
        }
        return AviatorDemoFrame(multiplier = multiplier, ended = ended, rows = rows)
    }

    fun fairHash(roundId: String, crashPoint: Double): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val digest = md.digest("$roundId:${String.format(Locale.US, "%.2f", crashPoint)}".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}

object StatementHelper {
    val transactionNames = mapOf(
        "deposit" to "Amana",
        "withdrawal" to "Kutoa pesa",
        "bet_stake" to "Dau",
        "bet_win" to "Ushindi",
        "bet_refund" to "Dau limerudishwa",
        "adjustment" to "Marekebisho",
        "bonus" to "Bonasi"
    )

    fun paymentStateLabel(status: String, withdrawalStatus: String?, note: String?): String {
        return when (status) {
            "successful" -> when {
                note != null && Regex("^Withdraw successful\\b", RegexOption.IGNORE_CASE).containsMatchIn(note) -> "Withdraw successful"
                note != null && Regex("^DEMO\\b", RegexOption.IGNORE_CASE).containsMatchIn(note) -> "Ametoa hela (DEMO)"
                else -> "Imekamilika"
            }
            "failed" -> "Imeshindikana"
            "reversed" -> "Imerudishwa"
            else -> when (withdrawalStatus) {
                "rejected" -> "Imerudishwa"
                "approved", "processing" -> "Imeidhinishwa · inasubiri malipo"
                else -> "Inasubiri"
            }
        }
    }

    fun filterStatement(
        rows: List<StatementRow>,
        type: String,
        status: String,
        from: String,
        to: String,
        search: String
    ): List<StatementRow> {
        val q = search.trim().lowercase(Locale.ROOT)
        return rows.filter { row ->
            val date = TimeFormatter.eatDateKey(row.createdAt)
            (type.isEmpty() || row.type == type) &&
                (status.isEmpty() || row.status == status) &&
                (from.isEmpty() || date >= from) &&
                (to.isEmpty() || date <= to) &&
                (q.isEmpty() || "${row.reference} ${row.provider ?: ""}".lowercase(Locale.ROOT).contains(q))
        }
    }

    fun statementCsv(rows: List<StatementRow>, currency: String = "TZS"): String {
        fun cell(value: Any?): String {
            val text = value?.toString() ?: ""
            val safe = if (Regex("^[=+@\\-]").containsMatchIn(text)) "'$text" else text
            return "\"${safe.replace("\"", "\"\"")}\""
        }
        val header = listOf(
            "Tarehe (Tanzania)",
            "Muamala",
            "Kiasi $currency",
            "Hali",
            "Kumbukumbu",
            "Huduma",
            "Salio baada $currency"
        ).joinToString(",") { cell(it) }
        val lines = rows.map { row ->
            listOf(
                TimeFormatter.ticketTime(row.createdAt),
                transactionNames[row.type] ?: row.type,
                row.amount,
                row.status,
                row.reference,
                row.provider ?: "",
                row.balanceAfter ?: ""
            ).joinToString(",") { cell(it) }
        }
        return (listOf(header) + lines).joinToString("\r\n")
    }
}

enum class Lang { SW, EN }

object StringsDict {
    private val dict = mapOf(
        "home" to ("Nyumbani" to "Home"),
        "live" to ("Mubashara" to "Live"),
        "upcoming" to ("Zijazo" to "Upcoming"),
        "betslip" to ("Tiketi" to "Betslip"),
        "myBets" to ("Bets Zangu" to "My Bets"),
        "account" to ("Akaunti" to "Account"),
        "promotions" to ("Ofa" to "Promotions"),
        "casino" to ("Kasino" to "Casino"),
        "login" to ("INGIA" to "LOGIN"),
        "join" to ("JISAJILI" to "JOIN NOW"),
        "signOut" to ("Toka" to "Sign out"),
        "settings" to ("Mipangilio" to "Settings"),
        "language" to ("Lugha" to "Language"),
        "theme" to ("Mwonekano" to "Appearance"),
        "light" to ("Mwanga" to "Light"),
        "dark" to ("Giza" to "Dark"),
        "wallet" to ("Pochi" to "Wallet"),
        "help" to ("Msaada" to "Help center"),
        "balance" to ("Salio" to "Balance"),
        "deposit" to ("Weka pesa" to "Deposit"),
        "withdraw" to ("Toa pesa" to "Withdraw"),
        "amount" to ("Kiasi" to "Amount"),
        "phone" to ("Namba ya simu" to "Phone number"),
        "provider" to ("Mtandao" to "Provider"),
        "payNow" to ("Weka pesa sasa" to "Deposit now"),
        "processing" to ("Inashughulikia…" to "Processing…"),
        "depositNote" to (
            "Utapokea ombi la kulipa kwenye simu yako. Salio litaongezeka malipo yakithibitishwa." to
                "You will get a payment prompt on your phone. Your balance updates once payment is confirmed."
            ),
        "depositStarted" to (
            "Ombi la malipo limetumwa. Thibitisha kwenye simu yako." to
                "Payment request sent. Confirm it on your phone."
            ),
        "requestWithdraw" to ("Toa pesa" to "Withdraw"),
        "withdrawNote" to (
            "Kiwango cha juu TZS 15,000,000 kwa siku (Tanzania)." to
                "Maximum TZS 15,000,000 per day (Tanzania)."
            ),
        "withdrawSent" to ("Ombi la kutoa limetumwa" to "Withdrawal requested"),
        "transactions" to ("Miamala" to "Transactions"),
        "callUs" to ("Tupigie simu" to "Call us"),
        "helpIntro" to (
            "Una swali au tatizo? Tupigie, tutakusaidia." to
                "Have a question or a problem? Call us and we'll help."
            ),
        "faq" to ("Maswali yanayoulizwa mara kwa mara" to "Frequently asked questions"),
        "noTx" to ("Hakuna miamala bado" to "No transactions yet")
    )

    fun t(key: String, lang: Lang): String {
        val pair = dict[key] ?: return key
        return if (lang == Lang.SW) pair.first else pair.second
    }
}
