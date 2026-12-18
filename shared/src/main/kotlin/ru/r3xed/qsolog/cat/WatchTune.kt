package ru.r3xed.qsolog.cat

/** Tuning the transceiver from the watch: its wheel turns the dial by [STEPS], its buttons change the mode. */
object WatchTune {
    val STEPS = listOf(10, 100, 1000, 5000)
    val MODES = listOf("SSB", "CW", "AM", "FM")

    /** [clicks] of the wheel from [hz]: the first one brings the dial to a whole [step], as radios do. */
    fun turn(hz: Long, step: Int, clicks: Int): Long {
        if (clicks == 0) return hz
        val whole = if (clicks > 0) Math.floorDiv(hz, step.toLong()) else -Math.floorDiv(-hz, step.toLong())
        return ((whole + clicks) * step).coerceIn(MIN_HZ, MAX_HZ)
    }

    /** The log's mode after the radio's [radioMode] ("USB", "CW"…) in the watch's round. */
    fun nextMode(radioMode: String): String {
        val now = when (radioMode.uppercase()) { "LSB", "USB" -> "SSB"; else -> radioMode.uppercase() }
        return MODES[(MODES.indexOf(now) + 1) % MODES.size]
    }

    /** What the phone takes from the watch: a whole frequency within the radios' range, while not transmitting. */
    fun accept(text: String, now: RigState?): Long? =
        text.trim().toLongOrNull()?.takeIf { now?.freqHz != null && now.tx != true && it in MIN_HZ..MAX_HZ }

    private const val MIN_HZ = 100_000L
    private const val MAX_HZ = 3_000_000_000L
}
