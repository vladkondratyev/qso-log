package ru.r3xed.qsolog.cat

/**
 * Keeps two radios on one frequency and mode: the transceiver on CAT and an SDR on TCI (SDRoxide, ExpertSDR, Thetis) as
 * its panorama. Whichever is tuned — the transceiver's dial, the SDR's waterfall, the log's panel or JTDX through the
 * rigctld server — the other follows.
 *
 * Each side's reports come in as they are ([fromRadio], [fromSdr], from one thread). Only a change is passed on. A side
 * that has just been told something answers with it, late (the radio is polled) and sometimes rounded or with its own
 * name of the mode (RTTY → "DATA-U"): for [holdMs] after a command its reports are taken as that echo and go nowhere,
 * else the two would tune each other back and forth while a dial turns.
 *
 * When the SDR is first heard it takes the transceiver's frequency: the transceiver is the one that transmits.
 */
class RigBridge(
    private val toRadio: (CatCommand) -> Unit,
    private val toSdr: (CatCommand) -> Unit,
    private val holdMs: Long = 1200,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Side {
        var hz: Long? = null
        var mode: RadioMode? = null
        /** Until then the side's frequency changes are the echo of a command. */
        var freqHeldUntil = 0L
        var modeHeldUntil = 0L
        var heard = false
    }

    private val radio = Side()
    private val sdr = Side()

    /** The SDR's link was lost or the bridge restarted: when it is heard again it takes the transceiver's state. */
    fun sdrLost() {
        sdr.heard = false
        sdr.hz = null
        sdr.mode = null
    }

    fun radioLost() {
        radio.heard = false
        radio.hz = null
        radio.mode = null
    }

    fun fromRadio(s: RigState) {
        val first = !radio.heard
        radio.heard = true
        take(radio, s, sdr, toSdr, push = sdr.heard)
        if (first && sdr.heard) pushRadioToSdr()
    }

    fun fromSdr(s: RigState) {
        if (!sdr.heard) {
            sdr.heard = true
            sdr.hz = s.freqHz ?: sdr.hz
            sdr.mode = s.radioMode?.let(::radioMode) ?: sdr.mode
            if (radio.heard) pushRadioToSdr()
            return
        }
        take(sdr, s, radio, toRadio, push = radio.heard)
    }

    private fun pushRadioToSdr() {
        val t = now()
        radio.hz?.takeIf { it != sdr.hz }?.let { toSdr(CatCommand.Freq(it)); sdr.hz = it; sdr.freqHeldUntil = t + holdMs }
        radio.mode?.takeIf { it != sdr.mode }?.let { toSdr(CatCommand.Mode(it)); sdr.mode = it; sdr.modeHeldUntil = t + holdMs }
    }

    /** [from] reported [s]: what changed by itself goes to [to] through [send]. */
    private fun take(from: Side, s: RigState, to: Side, send: (CatCommand) -> Unit, push: Boolean) {
        val t = now()
        s.freqHz?.takeIf { it > 0 && it != from.hz }?.let { hz ->
            from.hz = hz
            if (t >= from.freqHeldUntil && push && hz != to.hz) {
                send(CatCommand.Freq(hz))
                to.hz = hz
                to.freqHeldUntil = t + holdMs
            }
        }
        s.radioMode?.let(::radioMode)?.takeIf { it != from.mode }?.let { m ->
            from.mode = m
            if (t >= from.modeHeldUntil && push && m != to.mode) {
                send(CatCommand.Mode(m))
                to.mode = m
                to.modeHeldUntil = t + holdMs
            }
        }
    }

    companion object {
        /** A radio's own name of the mode (USB-D, DATA-U, CW-R, PKTUSB, FSK, NFM) as one the other radio can be set to. */
        fun radioMode(name: String): RadioMode? {
            val m = name.trim().uppercase()
            return when {
                m.isEmpty() -> null
                m.startsWith("DATA") || m.startsWith("PKT") || m.startsWith("DIG") || m.endsWith("-D") -> RadioMode.DATA
                m.startsWith("RTTY") || m.startsWith("FSK") -> RadioMode.RTTY
                m.startsWith("CW") -> RadioMode.CW
                m == "LSB" -> RadioMode.LSB
                m == "USB" -> RadioMode.USB
                m.startsWith("AM") || m == "SAM" || m == "DSB" -> RadioMode.AM
                m.startsWith("FM") || m.endsWith("FM") -> RadioMode.FM
                else -> null
            }
        }
    }
}
