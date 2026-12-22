package ru.r3xed.qsolog.data

/**
 * "Эфир" in short, for the phone's widget and the watch: the solar indices, the bands by day and night (hamqsl.com,
 * N0NBH), today's contacts and the last spot worth a notification.
 */
data class Air(
    val sfi: String = "", val a: String = "", val k: String = "",
    val bands: List<BandCondition> = emptyList(),
    /** When the conditions were fetched (0 — never). */
    val at: Long = 0,
    val today: Int = 0,
    val spot: String = "", val spotAt: Long = 0,
    /** The newest contacts of the log, at most three. */
    val last: List<LastQso> = emptyList(),
) {
    fun encode(): String = MiniJson.encode(
        mapOf(
            "sfi" to sfi, "a" to a, "k" to k, "at" to at.toString(), "today" to today.toString(), "spot" to spot, "spotAt" to spotAt.toString(),
            "last" to LastQso.encode(last),
            "bands" to bands.joinToString(";") { "${it.bands}|${it.day}|${it.night}" },
        ),
    )

    companion object {
        const val PERIOD = 3_600_000L

        fun decode(text: String?): Air = runCatching {
            val m = MiniJson.parse(text!!) as Map<*, *>
            fun s(k: String) = m[k]?.toString().orEmpty()
            Air(
                s("sfi"), s("a"), s("k"),
                s("bands").split(';').mapNotNull { b -> b.split('|').takeIf { it.size == 3 }?.let { BandCondition(it[0], it[1], it[2]) } },
                s("at").toLongOrNull() ?: 0, s("today").toIntOrNull() ?: 0, s("spot"), s("spotAt").toLongOrNull() ?: 0, LastQso.decode(s("last")),
            )
        }.getOrDefault(Air())

        /** The answer of [SolarData.URL_XML]; null when it is not one. */
        fun parse(xml: String, old: Air, now: Long): Air? {
            val s = SolarData.parse(xml) ?: return null
            return old.copy(sfi = s.flux, a = s.aIndex, k = s.kIndex, bands = Propagation.parseBands(xml), at = now)
        }

        fun fetch(userAgent: String, old: Air): Air? {
            val c = java.net.URL(SolarData.URL_XML).openConnection() as java.net.HttpURLConnection
            return try {
                c.connectTimeout = 10_000; c.readTimeout = 15_000
                c.setRequestProperty("User-Agent", userAgent)
                if (c.responseCode != 200) null else parse(c.inputStream.bufferedReader().use { it.readText() }, old, System.currentTimeMillis())
            } finally {
                c.disconnect()
            }
        }

        /** 2 — good, 1 — fair, 0 — poor, -1 — not told. */
        fun grade(v: String): Int = when (v.trim().lowercase()) { "good" -> 2; "fair" -> 1; "poor" -> 0; else -> -1 }
    }
}
