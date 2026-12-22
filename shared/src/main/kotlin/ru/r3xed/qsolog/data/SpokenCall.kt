package ru.r3xed.qsolog.data

/**
 * A callsign out of what dictation heard: Russian and international spelling words, numbers as words, single letters, or
 * a callsign written at once ("R3 DEMO"). Dictation gives several guesses; the best one is picked, a station already in
 * the log first. Never more than a suggestion: the person confirms it.
 */
object SpokenCall {
    private val WORDS: Map<String, Char> = buildMap {
        fun put(c: Char, words: String) = words.split(' ').forEach { put(it, c) }
        put('A', "анна антон алфа альфа alpha alfa"); put('B', "борис браво bravo"); put('C', "цапля центр чарли charlie")
        put('D', "дмитрий дима дельта delta"); put('E', "елена егор эхо echo"); put('F', "федор фокстрот foxtrot")
        put('G', "григорий галина гольф golf"); put('H', "харитон хотел отель hotel"); put('I', "иван индия india")
        put('J', "йот краткий джульетта джульет juliet juliett"); put('K', "константин киловатт кило kilo"); put('L', "леонид лима lima")
        put('M', "михаил мария майк mike"); put('N', "николай новембер november"); put('O', "ольга оскар oscar")
        put('P', "павел папа papa"); put('Q', "щука квебек quebec"); put('R', "роман радио ромео romeo radio")
        put('S', "сергей семен сьерра sierra"); put('T', "татьяна тамара танго tango"); put('U', "ульяна униформ юниформ uniform")
        put('V', "женя жук виктор victor"); put('W', "василий виски whiskey whisky"); put('X', "знак мягкий икс рентген xray ray")
        put('Y', "еры игрек янки yankee"); put('Z', "зинаида зоя зулу zulu")
        put('0', "ноль нуль zero"); put('1', "один единица раз one"); put('2', "два двойка two"); put('3', "три тройка three tree")
        put('4', "четыре четверка four"); put('5', "пять пятерка five fife"); put('6', "шесть шестерка six"); put('7', "семь семерка seven")
        put('8', "восемь восьмерка eight"); put('9', "девять девятка nine niner")
        put('/', "дробь slash stroke слэш слеш")
    }
    /** "двадцать три" → 23; a ten by itself is written in full: "двадцать" → 20. */
    private val TENS = mapOf(
        "десять" to "10", "двадцать" to "20", "тридцать" to "30", "сорок" to "40", "пятьдесят" to "50", "шестьдесят" to "60",
        "семьдесят" to "70", "восемьдесят" to "80", "девяносто" to "90", "twenty" to "20", "thirty" to "30", "forty" to "40",
        "fifty" to "50", "sixty" to "60", "seventy" to "70", "eighty" to "80", "ninety" to "90",
    )
    private val TAILS = mapOf("портативный" to "/P", "портативная" to "/P", "portable" to "/P", "мобильный" to "/M", "мобильная" to "/M", "mobile" to "/M")
    private val SKIP = setOf("позывной", "позывные", "я", "и", "это", "всем", "здесь", "callsign", "call", "this", "is", "the", "and", "буква", "цифра")
    /** Two words for one letter: the second one carries it, the first is dropped. */
    private val PAIRS = mapOf("иван краткий" to "йот", "и краткий" to "йот", "мягкий знак" to "икс", "твердый знак" to "икс", "икс рей" to "икс", "x ray" to "икс")
    /** A Russian letter as its Latin one on the air (the Morse code in common): Ж is V, Щ is Q. */
    private const val RU = "АБЦДЕФГХИЙКЛМНОПЩРСТУЖВЬЫЗ"
    private const val LAT = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"

    private val SHAPE = Regex("^([A-Z0-9]{1,4}/)?([A-Z]{1,2}|[0-9][A-Z]{1,2}|[A-Z][0-9])[0-9]{1,4}[A-Z]{1,5}(/[A-Z0-9]{1,4})?$")

    fun looksRight(call: String): Boolean = SHAPE.matches(call)

    data class Heard(val call: String, /** Words taken by a guess: a near word or only a first letter. */ val guesses: Int)

    fun parse(text: String): Heard {
        var t = " " + text.lowercase().replace('ё', 'е').replace(Regex("[^a-zа-я0-9/]+"), " ").trim() + " "
        PAIRS.forEach { (two, one) -> t = t.replace(" $two ", " $one ") }
        val out = StringBuilder()
        var guesses = 0
        var ten = false
        for (w in t.trim().split(' ')) {
            if (w.isEmpty() || w in SKIP) continue
            val wasTen = ten
            ten = false
            val tens = TENS[w]
            if (tens != null) { out.append(tens); ten = w != "десять"; continue }
            val exact = WORDS[w]
            if (exact != null) {
                // "двадцать три": the zero gives way to the unit.
                if (wasTen && exact in '1'..'9') out.setLength(out.length - 1)
                out.append(exact)
                continue
            }
            val tail = TAILS[w]
            if (tail != null) { out.append(tail); continue }
            if (w.length <= 3 || w.any { it.isDigit() || it == '/' }) { out.append(latin(w)); continue }
            guesses++
            val near = WORDS.entries.filter { it.key.length >= 4 }.minByOrNull { distance(it.key, w) }?.takeIf { distance(it.key, w) <= if (w.length >= 7) 2 else 1 }
            // An unknown spelling word ("Ростислав") still begins with its letter; a short one may be the callsign's end ("demo").
            if (near != null) out.append(near.value) else if (w.length <= 5 && out.isNotEmpty() && out.last().isDigit()) out.append(latin(w)) else out.append(latin(w.take(1)))
        }
        return Heard(out.toString(), guesses)
    }

    private fun latin(w: String) = w.uppercase().mapNotNull { c -> if (c.code < 128) c else RU.indexOf(c).takeIf { it >= 0 }?.let { LAT[it] } }.joinToString("")

    /** Callsigns out of dictation's [texts] (its best guess first), the most likely first; [known] — is the station in the log. */
    fun candidates(texts: List<String>, known: (String) -> Boolean = { false }): List<String> =
        texts.map(::parse).withIndex().filter { looksRight(it.value.call) }
            .sortedWith(compareBy({ !known(it.value.call) }, { it.value.guesses }, { it.index })).map { it.value.call }.distinct()

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val cur = IntArray(b.length + 1)
            cur[0] = i + 1
            for (j in b.indices) cur[j + 1] = minOf(prev[j + 1] + 1, cur[j] + 1, prev[j] + if (a[i] == b[j]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}
