package ru.r3xed.qsolog.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Typing the date and the time of a contact as bare digits: the dots and the colon come by themselves.
 *
 * While typing ([liveTime], [liveDate]) a first digit that cannot start an hour, a day or a month gets its zero at once:
 * 9 → 09, so 931 reads 09:31 and 511 reads 05.11. When the field is left or the card saved ([finishTime], [finishDate])
 * what is short is completed: 1234 → 12:34, 123 → 01:23, 9 → 09:00; 1411 → 14.11 of this year, 141126 → 14.11.2026.
 * Something that is no date or time stays as typed, and the card says what is wrong.
 */
object DateTimeInput {
    private val DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val TIME = DateTimeFormatter.ofPattern("HH:mm")
    private val ISO = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")

    private fun digits(s: String) = s.filter { it in '0'..'9' }

    /** The hour digits with the zeros a first digit needs: 9 → 09, 25 → 02 5. */
    private fun timeDigits(raw: String): String {
        val d = StringBuilder(digits(raw))
        if (d.isNotEmpty() && d[0] in '3'..'9') d.insert(0, '0')
        if (d.length >= 2 && d.substring(0, 2).toInt() > 23) d.insert(0, '0')
        return d.toString().take(4)
    }

    private fun dateDigits(raw: String): String {
        // A pasted ISO date (2026-11-14) is turned round first.
        ISO.matchEntire(raw.trim())?.let { m ->
            val (y, mo, da) = m.destructured
            return da.padStart(2, '0') + mo.padStart(2, '0') + y
        }
        val d = StringBuilder(digits(raw))
        if (d.isNotEmpty() && d[0] in '4'..'9') d.insert(0, '0')
        if (d.length >= 2 && d.substring(0, 2).toInt() > 31) d.insert(0, '0')
        if (d.length >= 3 && d[2] in '2'..'9') d.insert(2, '0')
        if (d.length >= 4 && d.substring(2, 4).toInt() > 12) d.insert(2, '0')
        return d.toString().take(8)
    }

    private fun formatTime(d: String) = if (d.length <= 2) d else d.take(2) + ":" + d.drop(2)
    private fun formatDate(d: String) = when {
        d.length <= 2 -> d
        d.length <= 4 -> d.take(2) + "." + d.drop(2)
        else -> d.take(2) + "." + d.substring(2, 4) + "." + d.drop(4)
    }

    /** What the time field shows for what was typed into it. */
    fun liveTime(raw: String): String = formatTime(timeDigits(raw))

    /** What the date field shows for what was typed into it. */
    fun liveDate(raw: String): String = formatDate(dateDigits(raw))

    /**
     * Where the cursor goes in [shown] (made by [live] — [liveTime] or [liveDate] — from [raw]) when it stood at [cursor]
     * in [raw]: after as many digits as the text before it makes, so the inserted zeros and separators do not throw it back.
     */
    fun cursor(raw: String, cursor: Int, shown: String, live: (String) -> String): Int {
        var left = digits(live(raw.take(cursor.coerceIn(0, raw.length)))).length
        if (left == 0) return 0
        shown.forEachIndexed { i, c -> if (c in '0'..'9' && --left == 0) return i + 1 }
        return shown.length
    }

    /**
     * One edit of the field: [old] is what it showed, [raw] what the keyboard made of it, [cursor] the cursor in [raw].
     * Returns the new text and cursor. Typing at the end runs on as bare digits; an edit in the middle stays inside its
     * own part: a digit rubbed out of the month leaves the year alone, a digit typed over a full part replaces the next one.
     */
    fun edit(old: String, raw: String, cursor: Int, date: Boolean): Pair<String, Int> {
        val at = cursor.coerceIn(0, raw.length)
        val live: (String) -> String = if (date) ::liveDate else ::liveTime
        val sep = if (date) '.' else ':'
        val tail = raw.substring(at)
        val headFull = raw.split(sep).dropLast(1).all { it.length >= 2 }
        if (!old.endsWith(tail) || (tail.none { it in '0'..'9' } && headFull)) {
            val text = live(raw)
            return text to cursor(raw, at, text, live)
        }
        val before = old.dropLast(tail.length)
        val from = before.commonPrefixWith(raw.take(at)).length
        // What was rubbed out goes, the separators stay.
        val parts = (old.take(from) + before.drop(from).filter { it == sep } + tail).split(sep).toMutableList()
        var part = old.take(from).count { it == sep }
        var pos = from - (old.take(from).lastIndexOf(sep) + 1)
        for (c in digits(raw.substring(from, at))) {
            val full = if (part == 2) 4 else 2
            if (pos >= full) {
                if (part == parts.lastIndex) break
                part++
                pos = 0
            }
            val p = parts[part]
            val size = if (part == 2) 4 else 2
            var next = p.take(pos) + c + p.drop(if (p.length >= size) pos + 1 else pos)
            pos++
            if (part < 2 && pos == 1) {
                val range = if (date) (if (part == 0) 1..31 else 1..12) else (if (part == 0) 0..23 else 0..59)
                if (c.digitToInt() * 10 > range.last) { next = "0$c"; pos = 2 }
                else if (next.length == 2 && next.toInt() !in range) next = c.toString()
            }
            parts[part] = next
        }
        return parts.joinToString(sep.toString()) to parts.take(part).sumOf { it.length + 1 } + pos
    }

    /** The time completed: 1234 → 12:34, 123 → 01:23, 093 → 09:30, 9 → 09:00; null when it is no time. */
    fun parseTime(text: String): LocalTime? {
        // The hour rubbed out: the minutes must not become the hour.
        if (text.trim().startsWith(":")) return null
        val d = timeDigits(text)
        val full = when (d.length) {
            0 -> return null
            1, 2 -> d.padStart(2, '0') + "00"
            3 -> if (d[0] != '0' && d.substring(1).toInt() < 60) "0$d" else d + "0"
            else -> d
        }
        val h = full.take(2).toInt()
        val m = full.drop(2).toInt()
        return if (h < 24 && m < 60) LocalTime.of(h, m) else null
    }

    /** The date completed: the month and the year of [today] when left out, 26 → 2026; null when it is no date. */
    fun parseDate(text: String, today: LocalDate): LocalDate? {
        // All three parts are there: each is read on its own, 14.1.2026 → 14.01.2026.
        val parts = text.trim().split('.')
        if (parts.size == 3) {
            val y = parts[2]
            val year = when (y.length) { 0 -> today.year; 2 -> y.toIntOrNull()?.plus(2000); 4 -> y.toIntOrNull(); else -> null }
            return runCatching { LocalDate.of(year!!, parts[1].toInt(), parts[0].toInt()) }.getOrNull()
        }
        val d = dateDigits(text)
        val day = d.take(2).toIntOrNull() ?: return null
        val month = if (d.length > 2) d.substring(2, minOf(4, d.length)).toInt() else today.monthValue
        val year = when (d.length) {
            in 1..4 -> today.year
            6 -> 2000 + d.drop(4).toInt()
            8 -> d.drop(4).toInt()
            else -> return null
        }
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    /** The time field as it should stay once left: completed, or as typed when it is no time. */
    fun finishTime(text: String): String = parseTime(text)?.format(TIME) ?: text

    fun finishDate(text: String, today: LocalDate): String = parseDate(text, today)?.format(DATE) ?: text

    /** ↑ and ↓ in the time field: [minutes] later or earlier, round the clock. */
    fun stepTime(text: String, minutes: Long): String = parseTime(text)?.plusMinutes(minutes)?.format(TIME) ?: text

    /** ↑ and ↓ in the date field. */
    fun stepDate(text: String, days: Long, today: LocalDate): String = parseDate(text, today)?.plusDays(days)?.format(DATE) ?: text
}
