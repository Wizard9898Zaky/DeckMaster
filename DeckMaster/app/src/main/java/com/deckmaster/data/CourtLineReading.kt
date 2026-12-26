package com.deckmaster.data

/**
 * Court-card line reading, Zak's rules (24 Dec 2026).
 *
 * Pressing a non-court card tells what effect it has in relation to the
 * court cards in its line. Pressing a court card tells what that court
 * card is; this adds only its relationship to other court cards in the
 * line (Zak, 24 Dec 2026): same suit, most likely in a relationship or
 * close family; same color different suits, distantly related or exes
 * if one is male and the other female; different color and suit, most
 * likely never in a relationship and not related.
 *
 * Left of a court card shows the beginning; right shows the end. But
 * beginning/ending are only specified when the court card has non-court
 * cards on both sides; with cards on one side only, it is simply the
 * interaction.
 * A face-down card (0A) blocks influence and splits the line.
 *
 * Between two court cards, by gap size:
 *  1: the interaction between the two court cards.
 *  2: ending interaction for the left court, beginning for the right.
 *  3: each one's reason at the ends, their interaction in the center.
 *  4: each one's reason at the ends, the two middle cards each one's
 *     interaction with the user.
 *  5: feelings closest to each, thoughts next, their interaction center.
 *
 * From a court card to the edge (or a face-down card):
 *  1 card:  the beginning (left) or ending (right) interaction.
 *  2 cards: closest is the reason, the edge card is the actual interaction.
 *  3 cards: feelings, thoughts, interaction.
 *  More: influence reaches three cards; beyond that, no court effect.
 */
object CourtLineReading {

    /**
     * Spread indices of the planetary row containing [cardIndex], or null
     * when court-line rules do not apply. Zak's ruling (25 Dec 2026):
     * court-card interactions and influence apply only to the Mercury
     * through Moon rows (indices 3..51), never to the crown line (0..2).
     */
    fun lineRangeFor(cardIndex: Int?): IntRange? {
        if (cardIndex == null || cardIndex !in 3..51) return null
        val rowStart = 3 + ((cardIndex - 3) / 7) * 7
        return rowStart..(rowStart + 6)
    }

    private fun isCourt(code: String): Boolean =
        code.length == 2 && code[0] in "JQK"

    private fun isBlocker(code: String): Boolean = code == "0A"

    private fun jackNote(code: String, name: (String) -> String): String =
        if (code.startsWith("J"))
            " ${name(code)} does not specify gender; the person may be male or female."
        else ""

    /**
     * @param line card codes of the planetary row (7 cards, Mercury..Moon)
     * @param position index of the pressed card within [line]
     * @param name display name for a card code
     * @return the in-this-line reading, or null when none applies
     */
    fun describe(line: List<String>, position: Int, name: (String) -> String): String? {
        val code = line.getOrNull(position) ?: return null
        if (isBlocker(code)) return null

        // Segment bounded by face-down cards or the edges of the line.
        var start = position
        while (start > 0 && !isBlocker(line[start - 1])) start--
        var end = position
        while (end < line.lastIndex && !isBlocker(line[end + 1])) end++

        val courts = (start..end).filter { isCourt(line[it]) }
        if (courts.isEmpty()) return null
        if (isCourt(code)) return courtRelationships(line, position, courts, name)

        val leftCourt = courts.lastOrNull { it < position }
        val rightCourt = courts.firstOrNull { it > position }

        return when {
            leftCourt != null && rightCourt != null ->
                betweenCourts(line, position, leftCourt, rightCourt, start, end, name)
            leftCourt != null ->
                toEdge(line, position, leftCourt, start, end, onLeftSide = false, name)
            rightCourt != null ->
                toEdge(line, position, rightCourt, start, end, onLeftSide = true, name)
            else -> null
        }
    }

    /** True when the court at [court] has non-court cards on the given side. */
    private fun hasCardsOnSide(
        line: List<String>, court: Int, bound: Int, step: Int
    ): Boolean {
        var i = court + step
        while (i != bound + step) {
            if (!isCourt(line[i])) return true
            i += step
        }
        return false
    }

    private fun courtRelationships(
        line: List<String>, position: Int, courts: List<Int>,
        name: (String) -> String
    ): String? {
        val others = courts.filter { it != position }
        if (others.isEmpty()) return null
        val me = line[position]
        fun red(c: String) = c[1] == 'H' || c[1] == 'D'
        return others.joinToString(" ") { otherPos ->
            val other = line[otherPos]
            val relation = when {
                me[1] == other[1] ->
                    "Same suit — most likely in a relationship, or close family."
                red(me) == red(other) ->
                    "Same color, different suits — distantly related, or exes, " +
                        "if one is male and the other female."
                else ->
                    "Different color and suit — most likely these two have " +
                        "never been in a relationship and are not related."
            }
            "${name(me)} and ${name(other)} are in this line together. $relation"
        } + jackNote(me, name)
    }

    private fun betweenCourts(
        line: List<String>, position: Int,
        left: Int, right: Int, start: Int, end: Int, name: (String) -> String
    ): String {
        val a = line[left]
        val b = line[right]
        val gap = right - left - 1
        val offset = position - left // 1..gap, from the left court
        val me = name(line[position])
        val note = jackNote(a, name) + jackNote(b, name)
        val body = when (gap) {
            1 -> "$me is the interaction between ${name(a)} and ${name(b)}."
            2 -> if (offset == 1) {
                val word = if (hasCardsOnSide(line, left, start, -1)) "ending " else ""
                "$me is the ${word}interaction between ${name(a)} and you."
            } else {
                val word = if (hasCardsOnSide(line, right, end, 1)) "beginning " else ""
                "$me is the ${word}interaction between ${name(b)} and you."
            }
            3 -> when (offset) {
                1 -> "$me is ${name(a)}'s reason for interacting."
                2 -> "$me is the interaction between ${name(a)} and ${name(b)}."
                else -> "$me is ${name(b)}'s reason for interacting."
            }
            4 -> when (offset) {
                1 -> "$me is ${name(a)}'s reason for interacting."
                2 -> {
                    val word = if (hasCardsOnSide(line, left, start, -1)) "ending " else ""
                    "$me is the ${word}interaction between ${name(a)} and you."
                }
                3 -> {
                    val word = if (hasCardsOnSide(line, right, end, 1)) "beginning " else ""
                    "$me is the ${word}interaction between ${name(b)} and you."
                }
                else -> "$me is ${name(b)}'s reason for interacting."
            }
            else -> when (offset) { // gap of 5 in a seven-card line
                1 -> "$me shows the feelings of the person ${name(a)} represents."
                2 -> "$me shows the thoughts of the person ${name(a)} represents."
                3 -> "$me is the interaction between ${name(a)} and ${name(b)}."
                4 -> "$me shows the thoughts of the person ${name(b)} represents."
                else -> "$me shows the feelings of the person ${name(b)} represents."
            }
        }
        return body + note
    }

    private fun toEdge(
        line: List<String>, position: Int, court: Int, start: Int, end: Int,
        onLeftSide: Boolean, name: (String) -> String
    ): String? {
        val edge = if (onLeftSide) start else end
        val otherBound = if (onLeftSide) end else start
        val otherStep = if (onLeftSide) 1 else -1
        val bothSides = hasCardsOnSide(line, court, otherBound, otherStep)
        val c = line[court]
        val me = name(line[position])
        val count = kotlin.math.abs(edge - court) // cards from court to edge
        val offset = kotlin.math.abs(position - court) // 1 = closest to court
        val whenWord = if (onLeftSide) "beginning" else "ending"
        val whenPhrase = if (bothSides) ", at the $whenWord" else ""
        val whenPrefix = if (bothSides) "$whenWord " else "" 
        val note = jackNote(c, name)
        val body = when {
            count == 1 ->
                "$me is the ${whenPrefix}interaction between ${name(c)} and you."
            count == 2 -> if (offset == 1)
                "$me is the reason for ${name(c)} interacting with you."
            else
                "$me is the actual interaction between ${name(c)} and you$whenPhrase."
            offset == 1 ->
                "$me shows the feelings of the person ${name(c)} represents."
            offset == 2 ->
                "$me shows the thoughts of the person ${name(c)} represents."
            offset == 3 ->
                "$me is the interaction between ${name(c)} and you$whenPhrase."
            else -> return null // beyond the court card's three-card influence
        }
        return body + note
    }
}
