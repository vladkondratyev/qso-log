package ru.r3xed.qsolog.ft8

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/** A message taken from the air: [dtMs] — how late it began against our clock, [hz] — its place in the receiver's passband. */
data class Ft8Decode(val slotMs: Long, val snr: Int, val dtMs: Int, val hz: Int, val text: String) {
    val msg: Ft8Msg by lazy { Ft8Msg.parse(text) }
}

/** What an FT8/FT4 message says. [to] is blank in a CQ; callsigns come without the <> of a hashed one. */
data class Ft8Msg(val kind: Kind, val to: String = "", val from: String = "", val grid: String = "", val report: Int? = null) {
    enum class Kind { CQ, GRID, REPORT, R_REPORT, RR73, B73, OTHER }

    companion object {
        private val CALL = Regex("(?=.*\\d)(?=.*[A-Z])[A-Z0-9/]{3,11}")
        private val GRID = Regex("[A-R]{2}\\d{2}")
        private val REPORT = Regex("(R?)([+-]\\d{2})")

        fun parse(text: String): Ft8Msg {
            val p = text.trim().uppercase().split(Regex("\\s+")).map { it.removeSurrounding("<", ">") }
            if (p.firstOrNull() == "CQ") {
                // "CQ DX R3ABC KO85", "CQ 290 K1ABC FN42": the callsign is the last word that looks like one.
                val last = p.last()
                val grid = last.takeIf { it.matches(GRID) && p.size > 2 }.orEmpty()
                val call = (if (grid.isEmpty()) p.drop(1) else p.drop(1).dropLast(1)).lastOrNull { it.matches(CALL) } ?: return Ft8Msg(Kind.OTHER)
                return Ft8Msg(Kind.CQ, "", call, grid)
            }
            if (p.size !in 2..4 || !p[1].matches(CALL) || !(p[0].matches(CALL) || p[0] == "...")) return Ft8Msg(Kind.OTHER)
            val (to, from) = p
            val rest = p.drop(2).joinToString(" ")
            REPORT.matchEntire(rest)?.let { m ->
                return Ft8Msg(if (m.groupValues[1].isEmpty()) Kind.REPORT else Kind.R_REPORT, to, from, report = m.groupValues[2].toInt())
            }
            return when {
                rest == "RR73" || rest == "RRR" -> Ft8Msg(Kind.RR73, to, from)
                rest == "73" -> Ft8Msg(Kind.B73, to, from)
                rest.isEmpty() -> Ft8Msg(Kind.GRID, to, from)
                rest.matches(GRID) -> Ft8Msg(Kind.GRID, to, from, rest)
                else -> Ft8Msg(Kind.OTHER, to, from)
            }
        }
    }
}

object Ft8 {
    fun slotMs(ft4: Boolean) = if (ft4) 7_500L else 15_000L
    /** Enough of the slot to decode: the rest of it is left for decoding and for getting ready to answer. */
    fun needMs(ft4: Boolean) = if (ft4) 6_300L else 13_700L
    fun slotOf(t: Long, ft4: Boolean): Long = t - Math.floorMod(t, slotMs(ft4))
    /** Which of the two turns the slot is. */
    fun even(slot: Long, ft4: Boolean): Boolean = (slot / slotMs(ft4)) % 2 == 0L
    fun report(snr: Int): String = snr.coerceIn(-30, 30).let { (if (it < 0) "-" else "+") + Math.abs(it).toString().padStart(2, '0') }
    /** The middle DT of a slot's stations, ms; null when too few to judge the clock by. */
    fun clockError(d: List<Ft8Decode>): Int? = d.map { it.dtMs }.sorted().takeIf { it.size >= 3 }?.let { it[it.size / 2] }
}

/**
 * The contact, message by message, as WSJT-X does it. [text] is what goes out in the next turn; null — nothing.
 * The engine calls [heard] after every receive turn and [sent] after every transmission.
 */
class Ft8Sequence(val my: String, grid: String, private val onLogged: (Contact) -> Unit) {
    data class Contact(val call: String, val grid: String, val rstSent: String, val rstRcvd: String, val startMs: Long)
    enum class Step { IDLE, CQ, CALL, REPORT, R_REPORT, RR73, B73 }

    private val myGrid = grid.trim().uppercase().take(4).takeIf { it.matches(Regex("[A-R]{2}\\d{2}")) }.orEmpty()
    var step = Step.IDLE; private set
    var dx = ""; private set
    private var dxGrid = ""
    private var given: Int? = null
    private var got: Int? = null
    private var start = 0L
    private var logged = false
    /** Transmissions of the present message. */
    var tries = 0; private set
    private var cqMode = false
    /** Stopped by itself: nobody answered. */
    var gaveUp = false; private set

    val text: String? get() = when (step) {
        Step.IDLE -> null
        Step.CQ -> "CQ $my $myGrid".trim()
        Step.CALL -> "$dx $my $myGrid".trim()
        Step.REPORT -> "$dx $my ${Ft8.report(given ?: 0)}"
        Step.R_REPORT -> "$dx $my R${Ft8.report(given ?: 0)}"
        Step.RR73 -> "$dx $my RR73"
        Step.B73 -> "$dx $my 73"
    }

    private fun go(s: Step) { if (s != step) tries = 0; step = s }

    fun stop() { go(Step.IDLE); dx = ""; cqMode = false; gaveUp = false }

    fun cq() { stop(); cqMode = true; go(Step.CQ) }

    /** Calls the station of [d]; when it already speaks to us, goes on from its message. */
    fun answer(d: Ft8Decode) {
        stop()
        if (d.msg.from.isEmpty() || d.msg.from == my) return
        take(d)
        if (d.msg.to == my) step(d) else go(Step.CALL)
    }

    private fun take(d: Ft8Decode) { dx = d.msg.from; dxGrid = d.msg.grid; given = null; got = null; logged = false; start = d.slotMs }

    fun heard(all: List<Ft8Decode>) {
        val mine = all.filter { it.msg.to == my && it.msg.from != my && it.msg.kind != Ft8Msg.Kind.OTHER }
        if (step == Step.CQ) {
            val d = mine.filter { it.msg.kind in setOf(Ft8Msg.Kind.GRID, Ft8Msg.Kind.REPORT) }.maxByOrNull { it.snr } ?: return
            take(d); step(d); return
        }
        if (step == Step.IDLE) return
        val d = mine.firstOrNull { it.msg.from == dx }
        if (d != null) step(d)
        // Our RR73 was not asked for again: it was heard.
        else if (step == Step.RR73 && tries > 0) done()
    }

    private fun step(d: Ft8Decode) {
        val m = d.msg
        when (m.kind) {
            Ft8Msg.Kind.GRID -> { if (m.grid.isNotEmpty()) dxGrid = m.grid; if (given == null) given = d.snr; if (!logged) go(Step.REPORT) }
            Ft8Msg.Kind.REPORT -> { got = m.report; if (given == null) given = d.snr; go(Step.R_REPORT) }
            Ft8Msg.Kind.R_REPORT -> { got = m.report; if (given == null) given = d.snr; go(Step.RR73); log() }
            Ft8Msg.Kind.RR73 -> if (got != null) { log(); go(Step.B73) }
            Ft8Msg.Kind.B73 -> { if (got != null && given != null) log(); done() }
            else -> Unit
        }
    }

    private fun log() {
        if (logged) return
        logged = true
        onLogged(Contact(dx, dxGrid, Ft8.report(given ?: 0), got?.let(Ft8::report).orEmpty(), start))
    }

    private fun done() { dx = ""; if (cqMode) go(Step.CQ) else go(Step.IDLE) }

    /** [text] has gone out once more. Nothing is repeated without end: 6 calls of a station, 15 of CQ. */
    fun sent() {
        tries++
        if (step == Step.B73) { done(); return }
        if (tries >= (if (step == Step.CQ) 15 else 6)) {
            val cq = cqMode && step != Step.CQ
            if (cq) done() else { stop(); gaveUp = true }
        }
    }
}

/** The last seconds of sound with their time: cuts out a slot whatever the pieces it came in. */
class Ft8Buffer(seconds: Int = 20, private val rate: Int = 12_000) {
    private val ring = FloatArray(seconds * rate)
    private var total = 0L
    private var endMs = 0L

    @Synchronized fun push(x: FloatArray, endAtMs: Long) {
        for (v in x) ring[(total++ % ring.size).toInt()] = v
        endMs = endAtMs
    }

    /** [lenMs] of sound from [fromMs]; what was not recorded is silence. Null when less than half of it is there. */
    @Synchronized fun cut(fromMs: Long, lenMs: Long): FloatArray? {
        val n = (lenMs * rate / 1000).toInt()
        val first = total - (endMs - fromMs) * rate / 1000
        val out = FloatArray(n); var have = 0
        for (i in 0 until n) { val at = first + i; if (at in maxOf(0, total - ring.size) until total) { out[i] = ring[(at % ring.size).toInt()]; have++ } }
        return out.takeIf { have * 2 >= n }
    }
}

/** A row of the waterfall: the level of [BINS] steps of 5.86 Hz from 0 to 3 kHz, in dB. */
object Ft8Spectrum {
    const val N = 2048
    const val BINS = 512
    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / N)).toFloat() }

    fun row(x: FloatArray): FloatArray {
        val re = FloatArray(N) { x[it] * window[it] }; val im = FloatArray(N)
        var j = 0
        for (i in 1 until N) { var b = N shr 1; while (j and b != 0) { j = j xor b; b = b shr 1 }; j = j or b; if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t } }
        var len = 2
        while (len <= N) {
            val a = -2 * PI / len
            for (k in 0 until len / 2) {
                val wr = cos(a * k).toFloat(); val wi = sin(a * k).toFloat()
                var i = k
                while (i < N) {
                    val o = i + len / 2
                    val r = re[o] * wr - im[o] * wi; val q = re[o] * wi + im[o] * wr
                    re[o] = re[i] - r; im[o] = im[i] - q; re[i] += r; im[i] += q
                    i += len
                }
            }
            len = len shl 1
        }
        return FloatArray(BINS) { (10 * ln(re[it] * re[it] + im[it] * im[it] + 1e-9f) / ln(10f)) }
    }
}
