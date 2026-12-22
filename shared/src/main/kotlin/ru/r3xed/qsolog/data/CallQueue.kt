package ru.r3xed.qsolog.data

/**
 * «Очередь позывных» (a user's wish, 20.12.2026): working one station, the next ones heard are typed after it in the same
 * field, after a comma, a semicolon or a space — "R1DEMO, R2DEMO R3DEMO". The card works with the first; saving it opens
 * the next card with the rest.
 */
object CallQueue {
    // ".": the app's own keypad on a phone has no comma or space, and a callsign never has a dot.
    private val SEPARATORS = charArrayOf(',', ';', ' ', '.')

    /** The callsign field's text → the card's callsign and the rest, as typed (Latin letters, separators kept). */
    fun split(raw: String): Pair<String, String> {
        val i = raw.indexOfFirst { it in SEPARATORS }
        if (i < 0) return Callsign.typed(raw) to ""
        val rest = buildString { for (c in raw.substring(i)) if (c == '.') append(", ") else if (c in SEPARATORS) append(c) else append(Callsign.typed(c.toString())) }
        return Callsign.typed(raw.substring(0, i)) to rest
    }

    /** The callsigns waiting in [rest]. */
    fun calls(rest: String): List<String> = rest.split(*SEPARATORS).filter { it.isNotBlank() }

    /** The text of the next card's field: the waiting callsigns. */
    fun next(rest: String): String = calls(rest).joinToString(", ")
}
