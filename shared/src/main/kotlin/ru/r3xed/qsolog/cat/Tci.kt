package ru.r3xed.qsolog.cat

import ru.r3xed.qsolog.cw.CwConfig
import ru.r3xed.qsolog.cw.CwDaemon
import ru.r3xed.qsolog.cw.CwSender
import ru.r3xed.qsolog.cw.CwState
import ru.r3xed.qsolog.morse.MorseCode
import ru.r3xed.qsolog.tr
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * TCI — Transceiver Control Interface of Expert Electronics (ExpertSDR2/3, SunSDR, MB1) and of the programs that copied
 * it (Thetis, SparkSDR, Hermes-Lite through SDR software). A WebSocket server (port 40001 by default) speaking text
 * commands "name:arg,arg;". The server tells of every change by itself ("vfo:0,0,14074000;"), and answers a command
 * without the last argument with its value. Here: receiver 0, channel A.
 *
 * Besides the frequency, mode, PTT and S-meter, TCI sends CW from text ([TciCw]) and shows the cluster's spots on the
 * SDR's panorama ([spot]); a click on such a spot there comes back as "clicked_on_spot" ([onSpotClick]).
 */
class TciDriver(private val onSpotClick: ((call: String, hz: Long) -> Unit)? = null) : RigDriver {
    override var answered = false; private set
    private var device: String? = null
    override val what get() = "TCI" + (device?.let { " · $it" } ?: "")

    /** The radio's state as the server told it: changes come by themselves between polls, so they build on this. */
    private var state = RigState(freqHz = null)

    /** The connection the server has said something on: TCI tells of changes, and a server may leave the polls unanswered. */
    private var heardOn: CatIo? = null

    override fun poll(io: CatIo, last: RigState): RigState {
        answered = false
        state = last
        // Ask what a server does not always push; the answers (and any news) are read below.
        for (q in listOf("vfo:$RX,0;", "modulation:$RX;", "trx:$RX;", "rx_smeter:$RX,0;", "volume;")) io.send(q.toByteArray(Charsets.UTF_8))
        var wait = 400
        while (true) {
            val m = io.line(wait, ';') ?: break
            wait = 60
            take(m)
        }
        // A quiet radio is not a lost one: SDRoxide and others answer no question and speak only when something changes
        // (the link looked dead a second after the dial stopped). A closed socket still ends the session.
        if (answered) heardOn = io else if (heardOn === io) answered = true
        return state
    }

    /** One message of the server, "name:args;" (or "name;"). */
    internal fun take(message: String) {
        val m = message.trim().trimEnd(';').trim()
        if (m.isEmpty()) return
        answered = true
        val name = m.substringBefore(':').trim().lowercase(Locale.ROOT)
        val args = if (':' in m) m.substringAfter(':').split(',').map { it.trim() } else emptyList()
        val now = System.currentTimeMillis()
        when (name) {
            "device" -> device = args.firstOrNull()?.ifBlank { null }
            "vfo" -> if (args.size >= 3 && args[0] == "$RX" && args[1] == "0") {
                args[2].toDoubleOrNull()?.toLong()?.takeIf { it > 0 }?.let { state = state.copy(freqHz = it, at = now) }
            }
            "modulation" -> if (args.size >= 2 && args[0] == "$RX") modeName(args[1])?.let { state = state.copy(radioMode = it) }
            "trx" -> if (args.size >= 2 && args[0] == "$RX") args[1].toBooleanStrictOrNull()?.let { tx ->
                state = state.copy(tx = tx, powerPct = if (tx) state.powerPct else null, swr = if (tx) state.swr else null)
            }
            // dBm: S9 is −73 dBm, S0 −127 (6 dB an S-unit), so the app's scale (0 = S0, 54 = S9) is dBm + 127.
            "rx_smeter" -> if (args.size >= 3 && args[0] == "$RX") args[2].replace(',', '.').toDoubleOrNull()?.let { dbm ->
                state = state.copy(sDb = (dbm + 127).roundToInt().coerceIn(0, 140))
            }
            "tx_swr" -> args.lastOrNull()?.toDoubleOrNull()?.takeIf { it >= 1.0 }?.let { state = state.copy(swr = it) }
            "drive" -> args.lastOrNull()?.toIntOrNull()?.let { if (state.tx == true) state = state.copy(powerPct = it.coerceIn(0, 100)) }
            // The main volume, −60 dB (silence) … 0 dB.
            "volume" -> args.lastOrNull()?.replace(',', '.')?.toDoubleOrNull()?.let { db -> state = state.copy(afPct = afPct((db + 60).roundToInt(), 60)) }
            "clicked_on_spot", "rx_clicked_on_spot" -> {
                // "clicked_on_spot:CALL,FREQ;" (1.8: "rx_clicked_on_spot:RX,CH,CALL,FREQ;")
                val call = if (name == "clicked_on_spot") args.getOrNull(0) else args.getOrNull(2)
                val hz = (if (name == "clicked_on_spot") args.getOrNull(1) else args.getOrNull(3))?.toDoubleOrNull()?.toLong() ?: 0L
                if (!call.isNullOrBlank()) onSpotClick?.invoke(call.uppercase(), hz)
            }
        }
    }

    override fun setFreq(io: CatIo, hz: Long): Boolean = send(io, "vfo:$RX,0,$hz;")

    override fun setMode(io: CatIo, mode: RadioMode): Boolean = send(io, "modulation:$RX," + when (mode) {
        RadioMode.LSB -> "lsb"
        RadioMode.USB -> "usb"
        RadioMode.CW -> "cw"
        RadioMode.AM -> "am"
        RadioMode.FM -> "nfm"
        RadioMode.RTTY, RadioMode.DATA -> "digu"
    } + ";")

    override fun setPtt(io: CatIo, on: Boolean): Boolean = send(io, "trx:$RX,$on;")

    override fun setAf(io: CatIo, pct: Int): Boolean = send(io, "volume:${afRaw(pct, 60) - 60};")

    override fun raw(io: CatIo, text: String): Boolean = send(io, text)

    private fun send(io: CatIo, text: String): Boolean {
        io.send(text.toByteArray(Charsets.UTF_8))
        return true
    }

    companion object {
        const val DEFAULT_PORT = 40001
        private const val RX = 0

        fun modeName(tci: String): String? = when (tci.lowercase(Locale.ROOT)) {
            "usb" -> "USB"
            "lsb" -> "LSB"
            "cw" -> "CW"
            "am", "sam", "dsb" -> "AM"
            "nfm", "wfm", "fm" -> "FM"
            "digu" -> "DATA-U"
            "digl" -> "DATA-L"
            "" -> null
            else -> tci.uppercase(Locale.ROOT)
        }

        /** A spot on the SDR's panorama: "spot:CALL,mode,Hz,ARGB,text;". Commas and semicolons are out of the text. */
        fun spot(call: String, mode: String, hz: Long, argb: Long, text: String): String {
            fun clean(s: String) = s.replace(',', ' ').replace(';', ' ').replace(':', ' ').trim()
            return "spot:${clean(call)},${clean(mode.lowercase(Locale.ROOT)).ifBlank { "cw" }},$hz,${argb and 0xFFFFFFFFL},${clean(text).ifBlank { "-" }};"
        }

        fun spotDelete(call: String): String = "spot_delete:${call.replace(',', ' ').replace(';', ' ').trim()};"

        const val SPOT_CLEAR = "spot_clear;"
    }
}

/**
 * CW through TCI: the SDR keys itself from text ("cw_macros:0,TEXT;"), at the speed "cw_macros_speed:WPM;", and stops
 * on "cw_macros_stop;". [raw] hands a command to the CAT session; false when TCI is not connected. The end of a
 * message is counted from its length (as for cwdaemon without the echo).
 */
class TciCw(
    private val raw: (String) -> Boolean,
    private val onState: (CwState) -> Unit,
    @Volatile override var wpm: Int = 24,
) : CwSender {
    private val worker = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "tci-cw").apply { isDaemon = true } }
    private var sentWpm = 0
    private var done: ScheduledFuture<*>? = null
    /** When the text sent so far ends, ms. */
    private var busyUntil = 0L

    override fun send(text: String) = post(CwDaemon.clean(text))

    override fun type(text: String) = post(text.uppercase().filter { it == ' ' || (it !in "+-~" && MorseCode.code(it) != null) }, blankOk = true)

    private fun post(t: String, blankOk: Boolean = false) {
        if (t.isEmpty() || (t.isBlank() && !blankOk)) return
        worker.execute {
            val w = wpm.coerceIn(CwConfig.MIN_WPM, CwConfig.MAX_WPM)
            if (w != sentWpm) {
                if (!raw("cw_macros_speed:$w;")) return@execute fail()
                sentWpm = w
            }
            if (!raw("cw_macros:0,$t;")) return@execute fail()
            onState(CwState.Sending(t, 0))
            val now = System.currentTimeMillis()
            busyUntil = maxOf(busyUntil, now) + CwDaemon.durationMs(t, w)
            done?.cancel(false)
            done = worker.schedule({ onState(CwState.Idle) }, busyUntil - now + 300, TimeUnit.MILLISECONDS)
        }
    }

    private fun fail() {
        sentWpm = 0
        onState(CwState.Failed(tr("CW через TCI: включите CAT по TCI (ExpertSDR, SunSDR, Thetis) в настройках CAT")))
    }

    override fun stop() {
        worker.execute {
            done?.cancel(false)
            busyUntil = 0
            raw("cw_macros_stop;")
            onState(CwState.Idle)
        }
    }

    override fun close() {
        stop()
        worker.shutdown()
    }
}
