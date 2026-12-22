package ru.r3xed.qsolog.data

/** A contact in one line, for the widget and the watch: [id] opens it on the phone. */
data class LastQso(val id: Long, val timeUtc: Long, val call: String, val band: String, val mode: String, val freq: String = "", val swl: Boolean = false) {
    companion object {
        fun of(q: Qso) = LastQso(q.id, q.timeUtc, q.call, q.band, q.mode, q.freqMhz, Swl.isSwl(q))
        fun encode(list: List<LastQso>): String = list.joinToString(";") { listOf(it.id, it.timeUtc, it.call, it.band, it.mode, it.freq, if (it.swl) "1" else "").joinToString("|") }
        fun decode(s: String): List<LastQso> = s.split(';').mapNotNull { l ->
            val p = l.split('|')
            if (p.size < 7) null else LastQso(p[0].toLongOrNull() ?: return@mapNotNull null, p[1].toLongOrNull() ?: return@mapNotNull null, p[2], p[3], p[4], p[5], p[6] == "1")
        }
    }
}

/** What the phone says to the dictated words: the callsign, the contact before this one, where the radio is. */
data class WatchAnswer(val call: String, val lastMs: Long = 0, val count: Int = 0, val name: String = "", val freq: String = "", val band: String = "", val mode: String = "") {
    fun encode(): String = MiniJson.encode(mapOf("call" to call, "last" to "$lastMs", "count" to "$count", "name" to name, "freq" to freq, "band" to band, "mode" to mode))

    companion object {
        fun decode(t: String): WatchAnswer? = runCatching {
            val m = MiniJson.parse(t) as Map<*, *>
            fun s(k: String) = m[k]?.toString().orEmpty()
            WatchAnswer(s("call"), s("last").toLongOrNull() ?: 0, s("count").toIntOrNull() ?: 0, s("name"), s("freq"), s("band"), s("mode"))
        }.getOrNull()
    }
}

/**
 * A contact confirmed on the watch. [uid] is given there, so one delivered twice is written once. A blank [call] is a
 * note: dictation was not understood, [heard] goes to the phone for the person to sort out.
 */
data class WatchQso(val uid: String, val timeUtc: Long, val call: String, val freq: String, val band: String, val mode: String, val heard: String = "") {
    fun encode(): String = MiniJson.encode(mapOf("uid" to uid, "at" to "$timeUtc", "call" to call, "freq" to freq, "band" to band, "mode" to mode, "heard" to heard))

    /** With «Моя станция» of the phone's settings; null — a note, or nothing usable. */
    fun toQso(myCall: String, myLocator: String, power: String, station: Map<String, String>): Qso? {
        if (call.isBlank() || uid.isBlank() || timeUtc <= 0) return null
        return Qso(
            uid = uid, call = call.uppercase(), timeUtc = timeUtc, freqMhz = freq, band = band.ifBlank { freq.toDoubleOrNull()?.let(::bandForFreq).orEmpty() }, mode = mode,
            rstSent = defaultRst(mode), rstRcvd = defaultRst(mode), myCall = myCall.trim().uppercase(), myLocator = myLocator.trim(), power = power.trim(), adif = station,
        )
    }

    companion object {
        fun decode(t: String?): WatchQso? = runCatching {
            val m = MiniJson.parse(t!!) as Map<*, *>
            fun s(k: String) = m[k]?.toString().orEmpty()
            WatchQso(s("uid"), s("at").toLong(), s("call"), s("freq"), s("band"), s("mode"), s("heard"))
        }.getOrNull()?.takeIf { it.uid.isNotBlank() }
    }
}
