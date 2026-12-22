package ru.r3xed.qsolog.data

/**
 * The user's own temporary marks on the bandmap: a callsign typed into a new card, the contact not made, the radio tuned
 * away — the station stays on the scale where it was, to come back to. Only on this computer: nothing goes to the cluster.
 */
data class OwnMark(val call: String, val hz: Long, val mode: String, val timeUtc: Long) {
    /** As a spot of the list, so a click on it works like on any other. */
    val spot: DxSpot get() = DxSpot(hz / 1000.0, call, SPOTTER, mode, timeUtc)

    companion object { const val SPOTTER = "•" }
}

object OwnMarks {
    val MINUTES = listOf(5, 10, 20, 30, 60)
    const val DEFAULT_MINUTES = 10

    /** How far the radio may wander within the same contact, Hz: a little in CW, more in voice. */
    fun threshold(mode: String): Long = if (mode.uppercase() == "CW") 300 else 1000

    fun left(markHz: Long, nowHz: Long, mode: String): Boolean = kotlin.math.abs(nowHz - markHz) > threshold(mode)

    /** Enough of a callsign to be worth a mark: three characters with a letter and a digit. */
    fun worth(call: String): Boolean = call.length >= 3 && call.any(Char::isDigit) && call.any(Char::isLetter)

    /** [m] first, one mark for a station on a band, the out-of-date ones away. */
    fun add(list: List<OwnMark>, m: OwnMark, minutes: Int): List<OwnMark> =
        listOf(m) + alive(list, minutes, m.timeUtc).filterNot { it.call == m.call && bandForFreq(it.hz / 1e6) == bandForFreq(m.hz / 1e6) }

    fun alive(list: List<OwnMark>, minutes: Int, now: Long): List<OwnMark> = list.filter { now - it.timeUtc < minutes * 60_000L }

    /**
     * Without the stations worked on that band since about the mark was made. By the contact's own time: a card opened a few
     * minutes before the callsign was typed has an earlier one. Not by the time of the record's last change: a callbook
     * filling in an old contact must not take the mark away.
     */
    fun unworked(list: List<OwnMark>, log: List<Qso>): List<OwnMark> = list.filterNot { m ->
        val band = bandForFreq(m.hz / 1e6)
        log.any { it.call == m.call && it.band == band && it.timeUtc >= m.timeUtc - 10 * 60_000L }
    }
}
