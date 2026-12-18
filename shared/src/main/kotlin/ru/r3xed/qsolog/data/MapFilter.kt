package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.time.LocalDate
import java.time.ZoneOffset

/** The period of [MapFilter], counted from today (UTC) every time, so "30 days" stays 30 days; CUSTOM has its own dates. */
enum class MapPeriod {
    ALL, TODAY, WEEK, MONTH, YEAR, CUSTOM;

    val title: String
        get() = when (this) {
            ALL -> tr("Всё время")
            TODAY -> tr("Сегодня")
            WEEK -> tr("7 дней")
            MONTH -> tr("30 дней")
            YEAR -> tr("Этот год")
            CUSTOM -> tr("Свои даты")
        }
}

/** One point of the QSO map: the newest contact with a callsign and how many there were. */
class MapStation(val latest: Qso, val count: Int) {
    val label: String get() = if (count > 1) "${latest.call} ×$count" else latest.call
}

/** The button "Связи" of the QSO map: whether the log's contacts are on the map ([on]) and which of them. */
data class MapFilter(
    val on: Boolean = true,
    val period: MapPeriod = MapPeriod.ALL,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val bands: Set<String> = emptySet(),
    val modes: Set<String> = emptySet(),
) {
    /** Something is left out of the map (the button off is not a filter). */
    val active: Boolean get() = period != MapPeriod.ALL || bands.isNotEmpty() || modes.isNotEmpty()

    fun pick(today: LocalDate = LocalDate.now(ZoneOffset.UTC)): QsoPick = when (period) {
        MapPeriod.ALL -> QsoPick(null, null, bands, modes)
        MapPeriod.TODAY -> QsoPick(today, today, bands, modes)
        MapPeriod.WEEK -> QsoPick(today.minusDays(6), null, bands, modes)
        MapPeriod.MONTH -> QsoPick(today.minusDays(29), null, bands, modes)
        MapPeriod.YEAR -> QsoPick(today.withDayOfYear(1), null, bands, modes)
        MapPeriod.CUSTOM -> QsoPick(from, to, bands, modes)
    }

    /** The contacts of [log] that pass, whether or not their place is known; none while the button is off. */
    fun contacts(log: List<Qso>, today: LocalDate = LocalDate.now(ZoneOffset.UTC)): List<Qso> = when {
        !on -> emptyList()
        !active -> log
        else -> pick(today).let { p -> log.filter(p::matches) }
    }

    /** "20m, 40m · CW · 30 дней"; empty when nothing is left out. */
    fun describe(): String {
        fun some(s: Set<String>) = s.take(2).joinToString(", ") + if (s.size > 2) " +${s.size - 2}" else ""
        return listOfNotNull(
            some(bands).ifEmpty { null }, some(modes).ifEmpty { null }, period.title.takeIf { period != MapPeriod.ALL },
        ).joinToString(" · ")
    }

    fun encode(): String = listOf(
        if (on) "1" else "0", period.name, from?.toString().orEmpty(), to?.toString().orEmpty(), bands.joinToString(","), modes.joinToString(","),
    ).joinToString(";")

    companion object {
        fun decode(s: String): MapFilter {
            val p = s.split(';')
            if (p.size < 6) return MapFilter()
            fun set(t: String) = t.split(',').filter { it.isNotBlank() }.toSet()
            fun date(t: String) = runCatching { LocalDate.parse(t) }.getOrNull()
            return MapFilter(p[0] != "0", MapPeriod.entries.firstOrNull { it.name == p[1] } ?: MapPeriod.ALL, date(p[2]), date(p[3]), set(p[4]), set(p[5]))
        }

        /** One point per callsign for the contacts with a known place. */
        fun stations(list: List<Qso>): List<MapStation> =
            list.filter { it.lat != null && it.lon != null }.groupBy { it.call }.map { (_, l) -> MapStation(l.maxBy { it.timeUtc }, l.size) }
    }
}
