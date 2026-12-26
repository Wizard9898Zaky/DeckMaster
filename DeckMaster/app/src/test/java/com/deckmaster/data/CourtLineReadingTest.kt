package com.deckmaster.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Zak's court-card line rules, ruled 24 Dec 2026. */
class CourtLineReadingTest {

    private fun read(line: List<String>, pos: Int): String? =
        CourtLineReading.describe(line, pos) { it }

    @Test
    fun crownLineExcludedPlanetaryRowsOnly() {
        // Zak, 25 Dec 2026: court interactions/influence apply only to
        // the Mercury through Moon lines, not the crown line.
        assertNull(CourtLineReading.lineRangeFor(null)) // ruler/planet card
        assertNull(CourtLineReading.lineRangeFor(0)) // crown
        assertNull(CourtLineReading.lineRangeFor(1)) // crown
        assertNull(CourtLineReading.lineRangeFor(2)) // crown
        assertEquals(3..9, CourtLineReading.lineRangeFor(3)) // Mercury
        assertEquals(3..9, CourtLineReading.lineRangeFor(9))
        assertEquals(10..16, CourtLineReading.lineRangeFor(10)) // Venus
        assertEquals(45..51, CourtLineReading.lineRangeFor(45)) // Moon
        assertEquals(45..51, CourtLineReading.lineRangeFor(51))
    }

    @Test
    fun zakExampleRow() {
        // 7C QH 8C 4D KS 9H 3D
        val line = listOf("7C", "QH", "8C", "4D", "KS", "9H", "3D")
        assertTrue(read(line, 0)!!.contains("beginning interaction between QH"))
        assertTrue(read(line, 1)!!.contains("never been in a relationship")) // QH vs KS
        assertTrue(read(line, 2)!!.contains("ending interaction between QH"))
        assertTrue(read(line, 3)!!.contains("beginning interaction between KS"))
        assertTrue(read(line, 4)!!.contains("not related"))
        assertTrue(read(line, 5)!!.contains("reason for KS interacting"))
        assertTrue(read(line, 6)!!.contains("actual interaction between KS"))
        assertTrue(read(line, 6)!!.contains("at the ending"))
    }

    @Test
    fun gapOneAndThree() {
        val one = listOf("QH", "6C", "KS")
        assertTrue(read(one, 1)!!.contains("interaction between QH and KS"))
        val three = listOf("QH", "8C", "4D", "9H", "KS", "2C", "3C")
        assertTrue(read(three, 1)!!.contains("QH's reason"))
        assertTrue(read(three, 2)!!.contains("interaction between QH and KS"))
        assertTrue(read(three, 3)!!.contains("KS's reason"))
    }

    @Test
    fun gapFourAndFive() {
        val four = listOf("QH", "8C", "4D", "9H", "3D", "KS", "2C")
        assertTrue(read(four, 1)!!.contains("QH's reason"))
        assertTrue(read(four, 2)!!.contains("the interaction between QH")) // no cards left of QH, so no beginning/ending
        assertTrue(read(four, 3)!!.contains("beginning interaction between KS"))
        assertTrue(read(four, 4)!!.contains("KS's reason"))
        val five = listOf("QH", "8C", "4D", "9H", "3D", "2S", "KS")
        assertTrue(read(five, 1)!!.contains("feelings of the person QH"))
        assertTrue(read(five, 2)!!.contains("thoughts of the person QH"))
        assertTrue(read(five, 3)!!.contains("interaction between QH and KS"))
        assertTrue(read(five, 4)!!.contains("thoughts of the person KS"))
        assertTrue(read(five, 5)!!.contains("feelings of the person KS"))
    }

    @Test
    fun threeToEdgeAndBlocker() {
        val line = listOf("QH", "8C", "4D", "9H", "3D", "2S", "7S")
        assertTrue(read(line, 1)!!.contains("feelings"))
        assertTrue(read(line, 2)!!.contains("thoughts"))
        assertTrue(read(line, 3)!!.contains("interaction between QH and you"))
        assertNull(read(line, 4)) // beyond three-card influence: no court effect
        val blocked = listOf("QH", "7C", "0A", "KS", "9H", "3D", "2S")
        // QH has cards on one side only (face-down blocks the other), so no
        // beginning/ending is specified: plain interaction (Zak, 24 Dec 2026).
        assertTrue(read(blocked, 1)!!.contains("the interaction between QH and you."))
        assertNull(read(blocked, 2)) // face-down
        // Three cards from KS to the edge: feelings, thoughts, interaction.
        assertTrue(read(blocked, 4)!!.contains("feelings of the person KS"))
        assertTrue(read(blocked, 5)!!.contains("thoughts of the person KS"))
        assertTrue(read(blocked, 6)!!.contains("the interaction between KS and you."))
    }

    @Test
    fun beginningEndingOnlyWithCardsBothSides() {
        // Court at the edge, cards on one side only: plain interaction.
        val edge = listOf("QH", "8C", "4D", "9H", "3D", "2S", "7S")
        assertTrue(read(edge, 3)!!.contains("the interaction between QH and you."))
        val one = listOf("8C", "QH", "4D", "9H", "3D", "2S", "7S")
        assertTrue(read(one, 0)!!.contains("beginning interaction"))
        val onlyLeft = listOf("2S", "3S", "7S", "8C", "4D", "9H", "QH")
        assertTrue(read(onlyLeft, 5)!!.contains("feelings of the person QH"))
        assertTrue(read(onlyLeft, 3)!!.contains("the interaction between QH and you."))
    }

    @Test
    fun courtRelationships() {
        val sameSuit = listOf("QH", "8C", "4D", "KH", "3D", "2S", "7S")
        assertTrue(read(sameSuit, 0)!!.contains("in a relationship, or close family"))
        val sameColor = listOf("QH", "8C", "4D", "KD", "3D", "2S", "7S")
        assertTrue(read(sameColor, 3)!!.contains("distantly related, or exes"))
        val diff = listOf("QH", "8C", "4D", "KS", "3D", "2S", "7S")
        assertTrue(read(diff, 0)!!.contains("never been in a relationship and are not related"))
    }

    @Test
    fun jackGenderNoteAndNoCourt() {
        val line = listOf("JC", "8C", "4D", "9H", "3D", "2S", "7S")
        assertTrue(read(line, 1)!!.contains("does not specify gender"))
        assertNull(read(listOf("2C", "3C", "4C"), 1))
        assertNull(read(line, 0)) // lone court card, no relationship to report
    }
}
