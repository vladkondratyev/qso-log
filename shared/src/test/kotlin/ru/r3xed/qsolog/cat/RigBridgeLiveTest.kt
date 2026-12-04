package ru.r3xed.qsolog.cat

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/** A TS-590S on its COM port: FA, MD, DA, IF, SM; a dial that can be turned. */
private class FakeTs590 : CatLink {
    @Volatile var freq = 14_074_000L
    @Volatile var mode = '2'
    private val out = LinkedBlockingQueue<Byte>()
    private val buf = StringBuilder()

    @Synchronized
    override fun write(b: ByteArray) {
        buf.append(String(b, Charsets.US_ASCII))
        while (';' in buf) {
            val cmd = buf.substring(0, buf.indexOf(";"))
            buf.delete(0, cmd.length + 1)
            val reply = when {
                cmd == "FA" -> "FA%011d;".format(freq)
                cmd == "MD" -> "MD$mode;"
                cmd == "DA" -> "DA0;"
                cmd == "IF" -> "IF" + "%011d".format(freq) + "     " + "+00000" + "0000" + "0" + mode + "0000000;"
                cmd == "SM0" -> "SM00010;"
                cmd.startsWith("FA") -> { freq = cmd.drop(2).toLong(); null }
                cmd.startsWith("MD") -> { mode = cmd[2]; null }
                else -> null
            }
            reply?.toByteArray()?.forEach { out.put(it) }
        }
    }

    override fun read(buf: ByteArray, timeoutMs: Int): Int {
        val first = out.poll(timeoutMs.toLong(), TimeUnit.MILLISECONDS) ?: return 0
        buf[0] = first
        var n = 1
        while (n < buf.size) { buf[n] = out.poll() ?: break; n++ }
        return n
    }

    override fun close() = Unit
}

/** The bridge with real sessions: a TS-590S polled on its port and a TCI server that, like SDRoxide, answers no query. */
class RigBridgeLiveTest {
    private fun waitFor(what: String, ms: Long = 5000, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!ok()) {
            if (System.currentTimeMillis() > end) throw AssertionError(what)
            Thread.sleep(20)
        }
    }

    @Test
    fun theTs590AndTheSdrFollowEachOther() {
        val ts = FakeTs590()
        val sdr = FakeTci(answers = false).apply { freq = 7_100_000; mode = "lsb" }
        lateinit var radioSession: CatSession
        lateinit var sdrSession: CatSession
        val lock = Any()
        val bridge = RigBridge(toRadio = { radioSession.send(it) }, toSdr = { sdrSession.send(it) })
        val radioCfg = CatConfig(enabled = true, rig = "TS-590S / SG", link = CatLinkType.SERIAL)
        val sdrCfg = radioCfg.copy(sdrSync = true, sdrPort = sdr.server.localPort).sdrConfig()
        radioSession = CatSession(radioCfg, { ts }, { st ->
            synchronized(lock) { (st as? CatStatus.Connected)?.state?.let(bridge::fromRadio) }
        })
        sdrSession = CatSession(sdrCfg, { WebSocketLink.open("127.0.0.1", sdr.server.localPort) }, { st ->
            synchronized(lock) { (st as? CatStatus.Connected)?.takeIf { !it.silent }?.state?.let(bridge::fromSdr) }
        }, pollMs = 40)
        radioSession.start()
        sdrSession.start()
        try {
            // Connected: the SDR goes to the transceiver.
            waitFor("the SDR on 14.074 USB, it is ${sdr.freq} ${sdr.mode}") { sdr.freq == 14_074_000L && sdr.mode == "usb" }
            Thread.sleep(1500)
            // The transceiver's dial.
            ts.freq = 14_076_500
            waitFor("the SDR follows the dial, it is ${sdr.freq}") { sdr.freq == 14_076_500L }
            Thread.sleep(1500)
            // A click on the SDR's waterfall: SDRoxide only tells of it.
            sdr.freq = 14_080_000
            sdr.push("vfo:0,0,14080000;")
            waitFor("the TS-590 follows the SDR, it is ${ts.freq}") { ts.freq == 14_080_000L }
            // The SDR's dial turned on: each step reaches the transceiver, nothing comes back.
            for (k in 1..10) {
                sdr.freq = 14_080_000L + k * 100
                sdr.push("vfo:0,0,${sdr.freq};")
                Thread.sleep(60)
            }
            waitFor("the TS-590 at the SDR's last step, it is ${ts.freq}") { ts.freq == 14_081_000L }
            Thread.sleep(1500)
            assertEquals(14_081_000L, sdr.freq, "the SDR was not pulled back")
            // The mode from the transceiver.
            ts.mode = '3'
            waitFor("the SDR in CW, it is ${sdr.mode}") { sdr.mode == "cw" }
        } finally {
            radioSession.stop()
            sdrSession.stop()
        }
    }
}
