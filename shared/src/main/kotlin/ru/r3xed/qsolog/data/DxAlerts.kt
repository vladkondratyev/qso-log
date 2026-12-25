package ru.r3xed.qsolog.data

/**
 * DX cluster notifications: a spot of a watched callsign ([watch], "*" any letters: "VP8*", "3Y0J"), or one the log
 * marks as new — country, region of Russia, band. The same spot (callsign and band) is reported once per [quietMinutes].
 */
data class DxAlertConfig(
    val enabled: Boolean = false,
    val newCountry: Boolean = true,
    val newRegion: Boolean = false,
    val newBand: Boolean = false,
    val watch: List<String> = emptyList(),
    /** Android: keep the cluster connected in the background (a notification shows it), to be told while elsewhere. */
    val background: Boolean = false,
    val quietMinutes: Int = 30,
    /** Only these bands and mode groups ("CW", "SSB", "DIGI"); empty — all. The watch list goes by them too. */
    val bands: Set<String> = emptySet(),
    val modes: Set<String> = emptySet(),
    /** No notifications from [nightFrom] to [nightTo], the device's own time, "HH:mm"; over midnight as well. */
    val night: Boolean = false,
    val nightFrom: String = "23:00",
    val nightTo: String = "07:00",
) {
    fun toMap(): Map<String, String> = mapOf(
        "dxa_on" to enabled.toString(), "dxa_country" to newCountry.toString(), "dxa_region" to newRegion.toString(),
        "dxa_band" to newBand.toString(), "dxa_watch" to watch.joinToString(" "), "dxa_bg" to background.toString(),
        "dxa_bands" to bands.joinToString(" "), "dxa_modes" to modes.joinToString(" "),
        "dxa_night" to night.toString(), "dxa_night_from" to nightFrom, "dxa_night_to" to nightTo,
    )

    companion object {
        val KEYS = listOf("dxa_on", "dxa_country", "dxa_region", "dxa_band", "dxa_watch", "dxa_bg",
            "dxa_bands", "dxa_modes", "dxa_night", "dxa_night_from", "dxa_night_to")

        private fun words(s: String?) = s.orEmpty().split(' ').filter { it.isNotEmpty() }.toSet()

        fun from(m: Map<String, String?>) = DxAlertConfig(
            enabled = m["dxa_on"] == "true",
            newCountry = m["dxa_country"]?.let { it == "true" } ?: true,
            newRegion = m["dxa_region"] == "true",
            newBand = m["dxa_band"] == "true",
            watch = DxAlerts.parseWatch(m["dxa_watch"].orEmpty()),
            background = m["dxa_bg"] == "true",
            bands = words(m["dxa_bands"]), modes = words(m["dxa_modes"]),
            night = m["dxa_night"] == "true",
            nightFrom = m["dxa_night_from"]?.ifBlank { null } ?: "23:00", nightTo = m["dxa_night_to"]?.ifBlank { null } ?: "07:00",
        )
    }
}

object DxAlerts {
    /** The mode groups to choose from, as [DxCluster.group] names them. */
    val MODE_GROUPS = listOf("CW", "SSB", "DIGI")

    /** Whether [now] is in the quiet hours of [c]. The same start and end, or no time in them — never. */
    fun isNight(c: DxAlertConfig, now: java.time.LocalTime): Boolean {
        if (!c.night) return false
        val from = DateTimeInput.parseTime(c.nightFrom) ?: return false
        val to = DateTimeInput.parseTime(c.nightTo) ?: return false
        return if (from <= to) now >= from && now < to else now >= from || now < to
    }

    fun parseWatch(text: String): List<String> =
        text.split(' ', ',', ';', '\n').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()

    fun watched(call: String, watch: List<String>): Boolean {
        val c = call.uppercase()
        return watch.any { w -> Regex("^" + w.split('*').joinToString(".*") { Regex.escape(it) } + "$").matches(c) }
    }

    /** Why [spot] is worth a notification, or null. */
    fun reason(spot: DxSpot, mark: DxMark, c: DxAlertConfig): String? = when {
        !c.enabled -> null
        c.bands.isNotEmpty() && spot.band !in c.bands -> null
        c.modes.isNotEmpty() && DxCluster.group(spot.mode) !in c.modes -> null
        watched(spot.call, c.watch) -> ru.r3xed.qsolog.tr("в списке ожидания")
        mark == DxMark.NEW_COUNTRY && c.newCountry -> ru.r3xed.qsolog.tr("новая страна")
        mark == DxMark.NEW_REGION && c.newRegion -> ru.r3xed.qsolog.tr("новая область")
        mark == DxMark.NEW_RDA && c.newRegion -> ru.r3xed.qsolog.tr("новый RDA")
        mark == DxMark.NEW_BAND && c.newBand -> ru.r3xed.qsolog.tr("новый диапазон")
        else -> null
    }

    /** "VP8DEMO 14.025 CW — новая страна (Falkland Islands)" */
    fun text(spot: DxSpot, why: String): String {
        val country = Cty.lookup(spot.call)?.entity?.name
        return listOfNotNull(spot.call, "%.3f".format(java.util.Locale.ROOT, spot.khz / 1000.0), spot.mode).joinToString(" ") +
            " — " + why + (country?.let { " ($it)" } ?: "")
    }
}
