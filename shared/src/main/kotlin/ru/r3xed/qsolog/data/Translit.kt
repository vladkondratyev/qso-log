package ru.r3xed.qsolog.data

/**
 * Cyrillic in Latin letters as in a Russian passport (ICAO Doc 9303, Order 372 of 2014): Щукин → Shchukin,
 * Юлия → Iuliia, Хабаровск → Khabarovsk. Ukrainian and Belarusian letters too. What is not Cyrillic stays as it is.
 * "Латиница" in the lookup settings: the callbooks' name, QTH and region go into the card this way, so ADIF and the
 * sites the log is sent to get no Cyrillic.
 */
object Translit {
    private val MAP: Map<Char, String> = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "e", 'ж' to "zh", 'з' to "z",
        'и' to "i", 'й' to "i", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh",
        'щ' to "shch", 'ъ' to "ie", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "iu", 'я' to "ia",
        // Ukrainian, Belarusian
        'і' to "i", 'ї' to "i", 'є' to "ie", 'ґ' to "g", 'ў' to "u",
    )

    fun hasCyrillic(s: String) = s.any { it.lowercaseChar() in MAP }

    fun latin(s: String): String {
        if (!hasCyrillic(s)) return s
        val b = StringBuilder(s.length + 8)
        for (i in s.indices) {
            val c = s[i]
            val m = MAP[c.lowercaseChar()]
            if (m == null) { b.append(c); continue }
            if (!c.isUpperCase() || m.isEmpty()) { b.append(m); continue }
            // An upper-case letter: "Shch" in a word, "SHCH" in a word of capitals.
            val next = s.getOrNull(i + 1)
            val prev = s.getOrNull(i - 1)
            val caps = (next != null && next.isLetter() && next.isUpperCase()) ||
                ((next == null || !next.isLetter()) && prev != null && prev.isLetter() && prev.isUpperCase())
            b.append(if (caps) m.uppercase() else m.replaceFirstChar { it.uppercaseChar() })
        }
        return b.toString()
    }

    /** The callbook's answer in Latin letters; the country — the DXCC name of the callsign when it is known. */
    fun info(i: QrzInfo, dxccName: String? = null): QrzInfo = i.copy(
        name = latin(i.name), surname = latin(i.surname), city = latin(i.city), region = latin(i.region),
        country = if (hasCyrillic(i.country)) dxccName?.takeIf { !hasCyrillic(it) } ?: latin(i.country) else i.country,
    )
}
