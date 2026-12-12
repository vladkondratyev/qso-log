package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Russian Districts Award: the official list of districts (rdaward.org, rda.txt in the resources) and what of it the log
 * has. The rules in force since 01.01.2026 (rdaward.org/press19_eng.htm): HF bands, contacts since 12.06.1991, confirmed
 * by a paper QSL or an HQSL of HAMLOG — not by LoTW or eQSL.
 */
object Rda {
    const val AWARD_URL = "https://rdaward.ru/"
    const val CFM_URL = "https://cfmrda.ru/"

    /** [replacedBy]: what took the place of a deleted district (none, one, or several it was split into). */
    data class District(val code: String, val name: String, val deleted: Boolean, val replacedBy: List<String>)

    val ALL: Map<String, District> by lazy {
        val text = Rda::class.java.getResourceAsStream("/rda.txt")?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { l ->
            val p = l.split('\t')
            val code = p[0].takeIf { CODE.matches(it) } ?: return@mapNotNull null
            val name = p.getOrElse(1) { "" }
            District(code, name, name.isEmpty(), if (name.isEmpty()) CODE.findAll(p.getOrElse(2) { "" }).map { it.value }.toList() else emptyList())
        }.associateBy { it.code }
    }

    /** The districts that count now, by code. */
    val ACTIVE: List<String> by lazy { ALL.values.filter { !it.deleted }.map { it.code }.sorted() }

    private val CODE = Regex("[A-Z]{2}-\\d{2}")
    private val LOOSE = Regex("^([A-Z]{2})[ -]?(\\d{2})$")
    private val IN_TEXT = Regex("(?<![A-Z0-9])([A-Z]{2})-?(\\d{2})(?![A-Z0-9])")
    private val HF = setOf("160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m")
    private val START = LocalDate.of(1991, 6, 12).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    /** "ko 11", "KO11" → "KO-11"; null when it is not a district code at all. */
    fun normalize(text: String?): String? = LOOSE.find(text.orEmpty().trim().uppercase())?.let { it.groupValues[1] + "-" + it.groupValues[2] }

    /** The district [text] counts for now: itself, or the one that replaced it; null — unknown, abolished or split. */
    fun current(text: String?): String? {
        var d = ALL[normalize(text) ?: return null] ?: return null
        repeat(5) {
            if (!d.deleted) return d.code
            d = ALL[d.replacedBy.singleOrNull() ?: return null] ?: return null
        }
        return null
    }

    /** A district named in a cluster spot's comment: "RDA KO-11", "KO11 tnx"; only codes of the list. */
    fun inText(text: String): String? {
        val t = text.uppercase()
        // A code without a hyphen may be anything ("UP10"), so it counts only beside the word RDA.
        return IN_TEXT.findAll(t).firstNotNullOfOrNull { m ->
            if ('-' !in m.value && "RDA" !in t) null else current(m.groupValues[1] + "-" + m.groupValues[2])
        }
    }

    /** What [q] counts for: its district, when the band and the date are the award's. */
    fun of(q: Qso): String? = if (q.band.lowercase() !in HF || q.timeUtc < START) null else current(q.adif["CNTY"])

    /** Confirmed for this award: a QSL received. LoTW and eQSL do not count. */
    fun confirmed(q: Qso): Boolean = q.qslRcvd

    /** Why a typed code will not count, or null when it is fine (or is not a district at all). */
    fun problem(text: String?): String? {
        val code = normalize(text) ?: return null
        val d = ALL[code] ?: return tr("RDA %s нет в списке районов", code)
        if (!d.deleted) return null
        return current(code)?.let { tr("RDA %s отменён, сейчас %s", code, it) }
            ?: if (d.replacedBy.isEmpty()) tr("RDA %s отменён", code) else tr("RDA %s разделён: %s", code, d.replacedBy.joinToString(", "))
    }

    /** A district's row of the table: on each band the mode groups worked; true — confirmed. */
    data class Row(val code: String, val name: String, val cells: Map<String, Map<ModeGroup, Boolean>>) {
        val confirmed: Boolean get() = cells.values.any { c -> c.values.any { it } }
    }

    fun table(list: List<Qso>): List<Row> {
        val rows = sortedMapOf<String, HashMap<String, HashMap<ModeGroup, Boolean>>>()
        for (q in list) {
            val cell = rows.getOrPut(of(q) ?: continue) { HashMap() }.getOrPut(q.band.lowercase()) { HashMap() }
            val g = ModeGroup.of(q.mode)
            cell[g] = cell[g] == true || confirmed(q)
        }
        return rows.map { (code, cells) -> Row(code, ALL[code]?.name.orEmpty(), cells) }
    }

    fun worked(list: List<Qso>): Set<String> = list.mapNotNullTo(HashSet()) { of(it) }

    /** The contacts to send to the award's sites: those that count, with the district's present code. */
    fun forExport(list: List<Qso>): List<Qso> = list.mapNotNull { q -> of(q)?.let { q.copy(adif = q.adif + ("CNTY" to it)) } }

    /**
     * The card's line about the district: a code that will not count, or "new RDA". [worked] — the log's districts.
     * The second is true for a problem.
     */
    fun note(cnty: String?, band: String, worked: Set<String>): Pair<String, Boolean>? {
        problem(cnty)?.let { return it to true }
        val code = current(cnty) ?: return null
        if (code in worked || (band.isNotBlank() && band.lowercase() !in HF)) return null
        return tr("Новый RDA: %s", code + (ALL[code]?.name?.let { " · $it" } ?: "")) to false
    }
}
