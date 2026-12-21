package com.deckmaster.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Golden vectors verified against the Bash original (and an independent
 * Python reimplementation of both). Engine is pure Kotlin: JVM tests only.
 */
class SpreadEngineTest {

    private val tablets = SpreadEngine.getTablets()

    @Test
    fun goldenVectorKingOfSpades() {
        // Born 1990-01-01 (KS), target 2026-12-21, age 36.
        val spreads = SpreadEngine.getSpreads(1990, 1, 1, 2026, 12, 21, tablets)
        assertEquals(5, spreads.size)
        assertTrue(spreads.all { it.available })
        assertEquals("KS", spreads[0].birthCard)
        assertEquals("36", spreads[0].info)
        assertEquals(
            listOf("7D", "5H", "8S", "9D", "QS"),
            spreads.map { it.rulerCard }
        )
        // Birth card sits at crown position 1 in every spread.
        spreads.forEach { assertEquals("KS", it.quad[1]) }
        assertEquals(
            listOf("QD", "KS", "JH"),
            spreads[0].quad.subList(0, 3)
        )
    }

    @Test
    fun jokerBirthcardSubstitution() {
        // Born 1990-12-31: raw birth card is the Joker (0A); bash substitutes
        // age_spread[age % 52] (age 35 on 2026-12-21 -> TD).
        assertEquals("0A", SpreadEngine.getBirthCard(12, 31, tablets))
        val spreads = SpreadEngine.getSpreads(1990, 12, 31, 2026, 12, 21, tablets)
        assertTrue(spreads.all { it.available })
        assertEquals("TD", spreads[0].birthCard)
        assertEquals(
            listOf("TD", "7H", "2D", "QH", "6S"),
            spreads.map { it.rulerCard }
        )
        spreads.forEach { assertEquals("TD", it.quad[1]) }
    }

    @Test
    fun birthdayTargetIsDaySpreadOnly() {
        // Born 1990-06-15 (2D), target the birthday 2026-06-15 (non-leap).
        val spreads = SpreadEngine.getSpreads(1990, 6, 15, 2026, 6, 15, tablets)
        val byType = spreads.associateBy { it.spreadType }
        assertFalse(byType.getValue(SpreadEngine.SpreadType.AGE).available)
        assertFalse(byType.getValue(SpreadEngine.SpreadType.PERIOD).available)
        assertFalse(byType.getValue(SpreadEngine.SpreadType.WEEK).available)
        assertFalse(byType.getValue(SpreadEngine.SpreadType.WEEKDAY).available)
        val day = byType.getValue(SpreadEngine.SpreadType.DAY)
        assertTrue(day.available)
        // Zak's rule: the birthday is day 0.
        assertEquals("#0", day.info)
        assertEquals("2C", day.rulerCard)
        assertEquals("2D", day.quad[1])
        assertEquals(52, day.quad.size)
    }

    @Test
    fun leapYearBirthdayAndDayBeforeAreDaySpreadOnly() {
        // 2024 is a leap year: leap day (day before birthday) is 365, birthday is day 0.
        val before = SpreadEngine.getSpreads(1990, 6, 15, 2024, 6, 14, tablets)
        val beforeDay = before.first { it.spreadType == SpreadEngine.SpreadType.DAY }
        assertEquals(1, before.count { it.available })
        assertEquals("#365", beforeDay.info)
        assertEquals("KH", beforeDay.rulerCard)

        val birthday = SpreadEngine.getSpreads(1990, 6, 15, 2024, 6, 15, tablets)
        val birthdayDay = birthday.first { it.spreadType == SpreadEngine.SpreadType.DAY }
        assertEquals(1, birthday.count { it.available })
        assertEquals("#0", birthdayDay.info)
        assertEquals("KH", birthdayDay.rulerCard)
    }

    @Test
    fun dayBeforeBirthdayNonLeapIsNormal() {
        // 2025 is not a leap year: 2025-06-14 is the last table day, all spreads.
        val spreads = SpreadEngine.getSpreads(1990, 6, 15, 2025, 6, 14, tablets)
        assertTrue(spreads.all { it.available })
    }

    @Test
    fun jupiterContraNullifiesFivesAndSevens() {
        // Jupiter row (indices 24..30): 6S triggers nullifying any 5 or 7.
        val spread = MutableList(52) { "8H" }
        spread[0] = "AH"; spread[1] = "2H"; spread[2] = "3H"
        val jupiter = listOf("6S", "5H", "7C", "9D", "AH", "2S", "5D")
        jupiter.forEachIndexed { i, card -> spread[24 + i] = card }
        val result = SpreadEngine.contraIndications(spread)
        // Planet rows are reversed (cards_invert) after nullification.
        assertEquals(
            listOf("0A", "2S", "AH", "9D", "0A", "0A", "6S"),
            result.subList(24, 31)
        )
    }

    @Test
    fun targetBeforeBirthRejected() {
        try {
            SpreadEngine.getSpreads(1990, 6, 15, 1990, 6, 14, tablets)
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }
}
