package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import kotlin.math.roundToLong

object CasinoGameLogic {

    // Authentic European single-zero roulette wheel order (clockwise)
    val EUROPEAN_WHEEL_ORDER = listOf(
        0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
        5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
    )

    val ROULETTE_RED_NUMBERS = setOf(
        1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36
    )

    fun rouletteColor(number: Int): String = when {
        number == 0 -> "green"
        number in ROULETTE_RED_NUMBERS -> "red"
        else -> "black"
    }

    fun evaluateRouletteBetMultiplier(betKey: String, winningNumber: Int): Double {
        if (betKey.startsWith("NUM_")) {
            val picked = betKey.removePrefix("NUM_").toIntOrNull()
            return if (picked == winningNumber) 36.0 else 0.0
        }
        val isRed = winningNumber in ROULETTE_RED_NUMBERS
        val isBlack = winningNumber > 0 && !isRed
        return when (betKey) {
            "RED" -> if (isRed) 2.0 else 0.0
            "BLACK" -> if (isBlack) 2.0 else 0.0
            "EVEN" -> if (winningNumber > 0 && winningNumber % 2 == 0) 2.0 else 0.0
            "ODD" -> if (winningNumber % 2 == 1) 2.0 else 0.0
            "LOW" -> if (winningNumber in 1..18) 2.0 else 0.0
            "HIGH" -> if (winningNumber in 19..36) 2.0 else 0.0
            "D1" -> if (winningNumber in 1..12) 3.0 else 0.0
            "D2" -> if (winningNumber in 13..24) 3.0 else 0.0
            "D3" -> if (winningNumber in 25..36) 3.0 else 0.0
            "C1" -> if (winningNumber > 0 && winningNumber % 3 == 1) 3.0 else 0.0
            "C2" -> if (winningNumber > 0 && winningNumber % 3 == 2) 3.0 else 0.0
            "C3" -> if (winningNumber > 0 && winningNumber % 3 == 0) 3.0 else 0.0
            else -> 0.0
        }
    }

    // -------------------------------------------------------------------------
    // Slots Theme Config & 5-Payline 3x3 Engine
    // -------------------------------------------------------------------------
    data class SlotTheme(
        val gameId: String,
        val title: String,
        val wildSymbol: String,
        val wildMultiplierBoost: Double,
        val symbols: List<Pair<String, Int>>, // (emoji, weight)
        val tripleMultipliers: Map<String, Double>
    )

    fun slotThemeFor(gameId: String): SlotTheme = when (gameId) {
        "cg-fruits" -> SlotTheme(
            gameId = "cg-fruits",
            title = "Fruit Fiesta",
            wildSymbol = "🌟",
            wildMultiplierBoost = 1.5,
            symbols = listOf(
                "🌟" to 5,
                "🍉" to 8,
                "🍇" to 11,
                "🍓" to 14,
                "🍊" to 17,
                "🍒" to 21,
                "🍋" to 24
            ),
            tripleMultipliers = mapOf(
                "🌟" to 20.0,
                "🍉" to 12.0,
                "🍇" to 8.0,
                "🍓" to 6.0,
                "🍊" to 4.5,
                "🍒" to 3.5,
                "🍋" to 2.5
            )
        )
        "cg-lion" -> SlotTheme(
            gameId = "cg-lion",
            title = "Safari Lion",
            wildSymbol = "🦁",
            wildMultiplierBoost = 2.0,
            symbols = listOf(
                "🦁" to 5,
                "👑" to 7,
                "🌍" to 11,
                "🐘" to 15,
                "🦓" to 20,
                "🦒" to 22,
                "🥁" to 20
            ),
            tripleMultipliers = mapOf(
                "🦁" to 30.0,
                "👑" to 16.0,
                "🌍" to 10.0,
                "🐘" to 7.0,
                "🦓" to 5.0,
                "🦒" to 3.5,
                "🥁" to 2.5
            )
        )
        else -> SlotTheme(
            gameId = "cg-golden7",
            title = "Golden 777",
            wildSymbol = "⭐",
            wildMultiplierBoost = 1.5,
            symbols = listOf(
                "7️⃣" to 6,
                "⭐" to 6,
                "💎" to 9,
                "👑" to 13,
                "💰" to 17,
                "🔔" to 24,
                "🍀" to 25
            ),
            tripleMultipliers = mapOf(
                "7️⃣" to 25.0,
                "⭐" to 18.0,
                "💎" to 14.0,
                "👑" to 9.0,
                "💰" to 6.0,
                "🔔" to 4.0,
                "🍀" to 3.0
            )
        )
    }

    private fun pickWeightedSymbol(theme: SlotTheme, random: SecureRandom): String {
        val totalWeight = theme.symbols.sumOf { it.second }
        var roll = random.nextInt(totalWeight)
        for ((sym, weight) in theme.symbols) {
            roll -= weight
            if (roll < 0) return sym
        }
        return theme.symbols.last().first
    }

    fun spinSlotsGrid(theme: SlotTheme, random: SecureRandom): Triple<List<List<String>>, List<Int>, Double> {
        val grid = List(3) {
            List(3) { pickWeightedSymbol(theme, random) }
        }
        // 5 paylines on 3x3:
        // 0: Top row [0,0], [0,1], [0,2]
        // 1: Mid row [1,0], [1,1], [1,2]
        // 2: Bot row [2,0], [2,1], [2,2]
        // 3: Diag TL-BR [0,0], [1,1], [2,2]
        // 4: Diag BL-TR [2,0], [1,1], [0,2]
        val lines = listOf(
            listOf(grid[0][0], grid[0][1], grid[0][2]),
            listOf(grid[1][0], grid[1][1], grid[1][2]),
            listOf(grid[2][0], grid[2][1], grid[2][2]),
            listOf(grid[0][0], grid[1][1], grid[2][2]),
            listOf(grid[2][0], grid[1][1], grid[0][2])
        )

        var totalMult = 0.0
        val winningLines = mutableListOf<Int>()
        lines.forEachIndexed { idx, line ->
            val nonWilds = line.filter { it != theme.wildSymbol }
            val wildCount = 3 - nonWilds.size
            val lineMult = when {
                wildCount == 3 -> theme.tripleMultipliers[theme.wildSymbol] ?: 15.0
                nonWilds.distinct().size == 1 -> {
                    val base = theme.tripleMultipliers[nonWilds[0]] ?: 4.0
                    if (wildCount > 0) base * theme.wildMultiplierBoost else base
                }
                line[0] == line[1] || line[1] == line[2] -> 0.5
                else -> 0.0
            }
            if (lineMult > 0.0) {
                winningLines.add(idx)
                totalMult += lineMult
            }
        }
        val finalMult = ((totalMult + 1e-9) * 100.0).roundToLong() / 100.0
        return Triple(grid, winningLines, finalMult)
    }

    // -------------------------------------------------------------------------
    // Lucky Wheel Modes
    // -------------------------------------------------------------------------
    fun wheelSegments(riskMode: String): List<Double> = when (riskMode.uppercase()) {
        "LOW" -> listOf(1.2, 0.0, 1.5, 1.2, 2.0, 0.5, 1.5, 3.0)
        "HIGH" -> listOf(0.0, 2.0, 0.0, 5.0, 0.0, 3.0, 0.0, 25.0)
        else -> listOf(0.0, 1.5, 0.5, 3.0, 0.0, 2.0, 5.0, 10.0)
    }

    // -------------------------------------------------------------------------
    // Blackjack 52-Card Deck & Hand Scoring
    // -------------------------------------------------------------------------
    private val SUITS = listOf("♠", "♥", "♦", "♣")
    private val RANKS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")

    fun createShuffledDeck(random: SecureRandom): List<PlayingCard> {
        val deck = mutableListOf<PlayingCard>()
        for (s in SUITS) {
            for (r in RANKS) {
                deck.add(PlayingCard(rank = r, suit = s))
            }
        }
        // Fisher-Yates shuffle with SecureRandom
        for (i in deck.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = deck[i]
            deck[i] = deck[j]
            deck[j] = tmp
        }
        return deck
    }

    fun scoreHand(cards: List<PlayingCard>): Pair<Int, Boolean> {
        var total = 0
        var aces = 0
        for (c in cards) {
            when (c.rank) {
                "A" -> {
                    total += 11
                    aces++
                }
                "K", "Q", "J", "10" -> total += 10
                else -> total += c.rank.toIntOrNull() ?: 0
            }
        }
        while (total > 21 && aces > 0) {
            total -= 10
            aces--
        }
        return total to (aces > 0)
    }

    fun isBlackjack(cards: List<PlayingCard>): Boolean =
        cards.size == 2 && scoreHand(cards).first == 21

    fun serializeCards(cards: List<PlayingCard>): String {
        val arr = JSONArray()
        cards.forEach { c ->
            arr.put(JSONObject().apply {
                put("r", c.rank)
                put("s", c.suit)
            })
        }
        return arr.toString()
    }

    fun deserializeCards(json: String): List<PlayingCard> = runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            PlayingCard(rank = obj.getString("r"), suit = obj.getString("s"))
        }
    }.getOrDefault(emptyList())
}
