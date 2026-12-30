package ru.r3xed.qsolog.cat

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A radio on the other end of the link: [answer] turns each command into the bytes the radio sends back. */
private class FakeRadio(private val split: (ByteArray) -> List<ByteArray>, private val answer: (ByteArray) -> ByteArray?) : CatLink {
    private val out = LinkedBlockingQueue<Byte>()
    val heard = CopyOnWriteArrayList<ByteArray>()

    override fun write(b: ByteArray) {
        for (cmd in split(b)) {
            heard += cmd
            answer(cmd)?.forEach { out.put(it) }
        }
    }

    fun push(b: ByteArray) = b.forEach { out.put(it) }

    override fun read(buf: ByteArray, timeoutMs: Int): Int {
        val first = out.poll(timeoutMs.toLong(), TimeUnit.MILLISECONDS) ?: return 0
        buf[0] = first
        var n = 1
        while (n < buf.size) {
            buf[n] = out.poll() ?: break
            n++
        }
        return n
    }

    override fun close() = Unit
}

private fun whole(b: ByteArray) = listOf(b)
private fun text(b: ByteArray) = b.toString(Charsets.US_ASCII).split(';', '\n').filter { it.isNotEmpty() }.map { it.toByteArray() }

/** An Icom at [addr] tuned to [hz] in [mode]; with [echo] it also repeats every frame, as a one-wire CI-V cable does. */
private fun icom(addr: Int, hz: () -> Long, mode: Int = 0x01, data: Int = 0, s: Int = 0x0120, echo: Boolean = false) = FakeRadio(::whole) { f ->
    val to = f[2].toInt() and 0xFF
    val cmd = f[4].toInt() and 0xFF
    val reply = if (to != addr) null else when (cmd) {
        0x03 -> CivDriver.frame(0xE0, addr, 0x03, data = CivDriver.civFreqBytes(hz()))
        0x04 -> CivDriver.frame(0xE0, addr, 0x04, data = byteArrayOf(mode.toByte(), 0x01))
        0x1A -> CivDriver.frame(0xE0, addr, 0x1A, 0x06, byteArrayOf(data.toByte(), if (data != 0) 1 else 0))
        0x15 -> CivDriver.frame(0xE0, addr, 0x15, 0x02, byteArrayOf((s shr 8).toByte(), (s and 0xFF).toByte()))
        else -> CivDriver.frame(0xE0, addr, 0xFA)
    }
    (if (echo) f else ByteArray(0)) + (reply ?: ByteArray(0))
}

class CatTest {
    @Test
    fun civFrequencyBcd() {
        val b = CivDriver.civFreqBytes(14_074_000)
        assertEquals(listOf(0x00, 0x40, 0x07, 0x14, 0x00), b.map { it.toInt() and 0xFF })
        assertEquals(14_074_000, CivDriver.civFreq(b))
        assertEquals(1_296_200_000, CivDriver.civFreq(CivDriver.civFreqBytes(1_296_200_000)))
    }

    @Test
    fun icomWithEchoOnOneWire() {
        val radio = icom(0x94, { 7_012_340 }, mode = 0x03, s = 0x0060, echo = true)
        val d = CivDriver(0x94, name = "IC-7300")
        val s = d.poll(CatIo(radio), RigState())
        assertEquals(7_012_340, s.freqHz)
        assertEquals("CW", s.radioMode)
        assertEquals("7.01234", s.freqMhz)
        assertEquals(27, s.sDb) // 60 of 120 to S9: S4–S5
        assertEquals("S5", CatFormat.sMeter(s.sDb!!))
    }

    @Test
    fun icomDataModeIsFt8OrTheCardsDigitalMode() {
        val d = CivDriver(0x94)
        val s = d.poll(CatIo(icom(0x94, { 14_074_000 }, mode = 0x01, data = 1)), RigState())
        assertEquals("USB-D", s.radioMode)
        assertEquals("FT8", CatModes.toLog(s.radioMode!!, "SSB"))
        assertEquals("FT4", CatModes.toLog(s.radioMode!!, "FT4"))
        assertEquals("SSB", CatModes.toLog("USB", "FT8"))
    }

    /** FT8 in an outside program, then SSB: the card follows the radio, not the program left open (forum, 15.12.2026). */
    @Test
    fun theCardLeavesFt8WithTheRadio() {
        val ft8 = RigState(freqHz = 14_074_000, radioMode = "FT8", at = 1000)
        fun mode(radio: String, hz: Long?, heard: Boolean = true, changedAt: Long = 0) = CatModes.forCard(RigState(hz, radio), ft8, heard, changedAt)
        // At work in FT8, the radio in plain USB or in data; split moves the dial a little.
        assertEquals("FT8", mode("USB", 14_074_000))
        assertEquals("FT8", mode("DATA-U", 14_074_000))
        assertEquals("FT8", mode("USB", 14_075_500))
        assertEquals("FT8", mode("USB", null))
        // The radio has gone to the phone part, or its mode was changed after the program's last word.
        assertEquals("USB", mode("USB", 14_200_000))
        assertEquals("USB", mode("USB", 14_074_000, changedAt = 2000))
        assertEquals("CW", mode("CW", 14_074_000))
        assertEquals("USB", mode("USB", 14_074_000, heard = false))
        assertEquals("USB", CatModes.forCard(RigState(14_074_000, "USB"), null, true, 0))
    }

    @Test
    fun icomAddressIsFoundWhenTheSetOneIsWrong() {
        // Set to the IC-705's A4, the radio is an IC-7300 at 94.
        val radio = icom(0x94, { 21_200_000 })
        val d = CivDriver(0xA4, name = "IC-705")
        val io = CatIo(radio)
        var s = RigState()
        repeat(12) { if (s.freqHz == null) s = d.poll(io, s) }
        assertEquals(21_200_000, s.freqHz)
        assertEquals(0x94, d.address)
        assertTrue(d.answered)
    }

    /** An IC-736 (ALT Linux forum, 28.12.2026): 40h, 1200 baud; it knows neither 1A 06 nor 1C 00 and says nothing to them. */
    private fun ic736(alive: () -> Boolean, asked: MutableList<Int> = mutableListOf()) = FakeRadio(::whole) { f ->
        val to = f[2].toInt() and 0xFF
        asked += to
        val cmd = f[4].toInt() and 0xFF
        if (to != 0x40 || !alive()) ByteArray(0) else when (cmd) {
            0x03 -> CivDriver.frame(0xE0, 0x40, 0x03, data = CivDriver.civFreqBytes(7_030_000))
            0x04 -> CivDriver.frame(0xE0, 0x40, 0x04, data = byteArrayOf(0x03))
            else -> ByteArray(0)
        }
    }

    @Test
    fun anAddressOfOnesOwnIsNotLeft() {
        val c = CatConfig(enabled = true, rig = Rigs.OTHER_ICOM, civAddress = 0x40, baud = 1200)
        assertFalse(c.civProbe)
        val asked = mutableListOf<Int>()
        val d = CivDriver(c.civAddress, c.civProbe, timeoutMs = 5)
        val io = CatIo(ic736({ false }, asked))
        repeat(12) { d.poll(io, RigState()) }
        assertEquals(setOf(0x40), asked.toSet())
        // The leftover of the first digit saved alone (up to 3.8.3) is searched past, as before.
        assertTrue(c.copy(civAddress = 0x04).civProbe)
        assertTrue(CatConfig(rig = "IC-736", civAddress = 0x40).civProbe)
    }

    @Test
    fun theFactoryAddressIsComeBackTo() {
        // Switched on after the program: found at its own address though others were tried meanwhile.
        var alive = false
        val d = CivDriver(0x40, timeoutMs = 5)
        val io = CatIo(ic736({ alive }))
        repeat(5) { d.poll(io, RigState()) }
        alive = true
        var s = RigState()
        repeat(6) { if (s.freqHz == null) s = d.poll(io, s) }
        assertEquals(7_030_000, s.freqHz)
        assertEquals("CW", s.radioMode)
        assertEquals(0x40, d.address)
    }

    @Test
    fun aQuestionPassedOverInSilenceIsDropped() {
        val cmds = mutableListOf<Int>()
        val inner = ic736({ true })
        val d = CivDriver(0x40, timeoutMs = 5, sMeter = false)
        val io = CatIo(object : CatLink by inner {
            override fun write(b: ByteArray) { cmds += b[4].toInt() and 0xFF; inner.write(b) }
        })
        repeat(14) { d.poll(io, RigState()) }
        cmds.clear()
        repeat(6) { d.poll(io, RigState()) }
        assertFalse(0x1A in cmds, "1A 06 is still asked: $cmds")
        assertTrue(0x03 in cmds)
    }

    @Test
    fun ic736IsInTheList() {
        val m = Rigs.byName("IC-736")
        assertEquals(0x40, m.civ)
        assertEquals(1200, m.baud)
        assertTrue(1200 in Rigs.BAUDS && 0x40 in Rigs.CIV_PROBE)
    }

    @Test
    fun icomTransceiveFramesUpdateTheState() {
        var hz = 14_195_000L
        val radio = icom(0x94, { hz })
        val d = CivDriver(0x94)
        val io = CatIo(radio)
        d.poll(io, RigState())
        // The dial turned: the radio announces it to everyone (00) before the next poll's answer.
        radio.push(CivDriver.frame(0x00, 0x94, 0x00, data = CivDriver.civFreqBytes(14_200_000)))
        hz = 14_201_000
        val s = d.poll(io, RigState())
        assertEquals(14_201_000, s.freqHz)
    }

    @Test
    fun civFramingSkipsJunkAndCollisions() {
        val good = CivDriver.frame(0xE0, 0x94, 0x03, data = CivDriver.civFreqBytes(3_650_000))
        val radio = FakeRadio(::whole) { byteArrayOf(0x00, 0x13, 0xFE.toByte(), 0xFE.toByte(), 0x94.toByte(), 0xFC.toByte()) + byteArrayOf(0xFE.toByte()) + good }
        val s = CivDriver(0x94, probe = false, sMeter = false).poll(CatIo(radio), RigState())
        assertEquals(3_650_000, s.freqHz)
    }

    /** Polls [d] until its volume is known, sets [pct] and returns what the radio told, then what it was sent. */
    private fun volume(d: RigDriver, radio: FakeRadio, pct: Int): Pair<Int?, Boolean> {
        val io = CatIo(radio)
        var s = RigState()
        repeat(3) { s = d.poll(io, s) }
        return s.afPct to d.setAf(io, pct)
    }

    private fun textRadio(vararg answers: Pair<String, String>, end: String = "?;") =
        FakeRadio(::text) { c -> (answers.toMap()[String(c)] ?: end).toByteArray() }

    @Test
    fun volumeOfTextProtocols() {
        val ts590 = textRadio("FA" to "FA00014025500;", "AG0" to "AG0128;")
        assertEquals(50 to true, volume(KenwoodDriver("TS-590S / SG", false), ts590, 20))
        assertEquals("AG0051", String(ts590.heard.last()))
        val ts890 = textRadio("FA" to "FA00014025500;", "AG" to "AG255;")
        assertEquals(100 to true, volume(KenwoodDriver("TS-890S", false), ts890, 0))
        assertEquals("AG000", String(ts890.heard.last()))
        // K4, KX2 and KX3 count to 60: 100 % must not go as 255.
        val k4 = textRadio("FA" to "FA00014025500;", "AG" to "AG030;")
        assertEquals(50 to true, volume(KenwoodDriver("Elecraft K4", true), k4, 100))
        assertEquals("AG060", String(k4.heard.last()))
        val flex = textRadio("FA" to "FA00014025500;", "ZZAG" to "ZZAG040;")
        assertEquals(40 to true, volume(KenwoodDriver("FlexRadio (SmartSDR CAT)", false), flex, 70))
        assertEquals("ZZAG070", String(flex.heard.last()))
        val yaesu = textRadio("FA" to "FA014025500;", "AG0" to "AG0064;")
        assertEquals(25 to true, volume(YaesuDriver("FT-991"), yaesu, 100))
        assertEquals("AG0255", String(yaesu.heard.last()))
        val hamlib = textRadio("f" to "14025500\n", "m" to "CW\n500\n", "l AF" to "0.300000\n", "L AF 0.45" to "RPRT 0\n", end = "RPRT -11\n")
        assertEquals(30 to true, volume(RigctldDriver(), hamlib, 45))
    }

    @Test
    fun volumeNotToldIsAskedThreeTimesOnly() {
        val radio = textRadio("FA" to "FA00014025500;")
        val d = KenwoodDriver("TS-2000", false)
        val io = CatIo(radio)
        var s = RigState()
        repeat(60) { s = d.poll(io, s) }
        assertNull(s.afPct)
        assertEquals(3, radio.heard.count { String(it) == "AG0" })
        assertEquals(false, d.setAf(io, 50))
    }

    @Test
    fun volumeOfIcom() {
        var level = byteArrayOf(0x01, 0x28)
        val radio = FakeRadio(::whole) { f ->
            when (f[4].toInt() and 0xFF) {
                0x03 -> CivDriver.frame(0xE0, 0x94, 0x03, data = CivDriver.civFreqBytes(14_025_500))
                0x14 -> if (f.size == 7) CivDriver.frame(0xE0, 0x94, 0x14, 0x01, level)
                    else { level = f.copyOfRange(6, 8); CivDriver.frame(0xE0, 0x94, 0xFB) }
                else -> CivDriver.frame(0xE0, 0x94, 0xFA)
            }
        }
        val d = CivDriver(0x94)
        val io = CatIo(radio)
        var s = d.poll(io, RigState())
        assertEquals(50, s.afPct)
        assertTrue(d.setAf(io, 100))
        assertEquals(listOf<Byte>(0x02, 0x55), level.toList())
        // The next poll asks at once.
        s = d.poll(io, s)
        assertEquals(100, s.afPct)
        // An old Icom refuses 14 01: no volume, the rest works.
        val old = icom(0x58, { 7_010_000 })
        var o = RigState()
        val od = CivDriver(0x58)
        repeat(30) { o = od.poll(CatIo(old), o) }
        assertNull(o.afPct)
        assertEquals(7_010_000, o.freqHz)
    }

    @Test
    fun kenwood() {
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA00014025500;"
                "MD" -> "MD3;"
                "SM0" -> "SM00015;"
                else -> "?;"
            }.toByteArray()
        }
        val s = KenwoodDriver("TS-590S", elecraft = false).poll(CatIo(radio), RigState())
        assertEquals(14_025_500, s.freqHz)
        assertEquals("CW", s.radioMode)
        assertEquals("S9", CatFormat.sMeter(s.sDb!!))
    }

    @Test
    fun kenwoodUsbWithDataOnIsDigital() {
        var asked = 0
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA00014074000;"
                "MD" -> "MD2;"
                "DA" -> { asked++; "DA1;" }
                "SM0" -> "SM00015;"
                else -> "?;"
            }.toByteArray()
        }
        val d = KenwoodDriver("TS-590S", elecraft = false)
        val s = d.poll(CatIo(radio), RigState())
        assertEquals("USB-D", s.radioMode)
        assertEquals("FT8", CatModes.toLog(s.radioMode!!, "SSB"))
        assertEquals(1, asked)
    }

    @Test
    fun kenwoodWithoutDaIsNotAskedAgain() {
        var asked = 0
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA00014195000;"
                "MD" -> "MD2;"
                "DA" -> { asked++; "?;" }
                else -> "?;"
            }.toByteArray()
        }
        val d = KenwoodDriver("TS-480", elecraft = false)
        val io = CatIo(radio)
        assertEquals("USB", d.poll(io, RigState()).radioMode)
        repeat(5) { d.poll(io, RigState()) }
        assertEquals(3, asked)
    }

    @Test
    fun kenwoodTurningDialAsksOnlyTheFrequency() {
        // The dial turns: each poll finds a new frequency and asks nothing else, so the next comes at once (an SDR
        // panorama follows smoothly); after 8 such polls, or when the dial rests, the mode and the rest are asked again.
        var hz = 14_000_000L
        var mdAsked = 0
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA%011d;".format(hz)
                "MD" -> { mdAsked++; "MD2;" }
                else -> "?;"
            }.toByteArray()
        }
        val d = KenwoodDriver("TS-590S", elecraft = false)
        val io = CatIo(radio)
        var s = d.poll(io, RigState())
        assertEquals(1, mdAsked)
        repeat(8) { hz += 100; s = d.poll(io, s) }
        assertEquals(1, mdAsked)
        hz += 100
        s = d.poll(io, s)
        assertEquals(2, mdAsked)
        assertEquals(hz, s.freqHz)
        // The dial rests: the full poll.
        s = d.poll(io, s)
        assertEquals(3, mdAsked)
    }

    @Test
    fun kenwoodDaRefusedOnceIsAskedAgain() {
        // A radio that once answers "?;" (busy, or a stray reply to another program's command), then "DA1;".
        var asked = 0
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA00014074000;"
                "MD" -> "MD2;"
                "DA" -> if (asked++ == 0) "?;" else "DA1;"
                else -> "?;"
            }.toByteArray()
        }
        val d = KenwoodDriver("TS-590S", elecraft = false)
        val io = CatIo(radio)
        assertEquals("USB", d.poll(io, RigState()).radioMode)
        assertEquals("USB-D", d.poll(io, RigState()).radioMode)
    }

    @Test
    fun elecraftAnswersSmWithoutTheZero() {
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA00007074000;"
                "MD" -> "MD6;"
                "SM" -> "SM0013;"
                else -> "?;"
            }.toByteArray()
        }
        val s = KenwoodDriver("Elecraft K3 / K3S", elecraft = true).poll(CatIo(radio), RigState())
        assertEquals(7_074_000, s.freqHz)
        assertEquals("FT8", CatModes.toLog(s.radioMode!!, "SSB"))
        assertEquals(74, s.sDb) // 13 of 21 bars: S9+20
    }

    @Test
    fun yaesuNewCat() {
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA028450000;"
                "MD0" -> "MD02;"
                "SM0" -> "SM0130;"
                else -> "?;"
            }.toByteArray()
        }
        val s = YaesuDriver("FT-991 / FT-991A").poll(CatIo(radio), RigState())
        assertEquals(28_450_000, s.freqHz)
        assertEquals("SSB", CatModes.toLog(s.radioMode!!, "CW"))
        assertEquals("S9", CatFormat.sMeter(s.sDb!!))
    }

    /** JTDX follows the radio's transmit state: a lost answer to "TX;" must not end the asking. */
    @Test
    fun yaesuKeepsAskingTxAfterALostAnswer() {
        var asked = 0
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "FA" -> "FA014074000;"
                "MD0" -> "MD0C;"
                "TX" -> when (++asked) { 1 -> "TX1;"; in 2..5 -> null; else -> "TX0;" }
                else -> "?;"
            }?.toByteArray()
        }
        val d = YaesuDriver("FT-891")
        val io = CatIo(radio)
        var s = d.poll(io, RigState())
        assertEquals(true, s.tx)
        repeat(4) { s = d.poll(io, s); assertEquals(true, s.tx) }
        assertEquals(false, d.poll(io, s).tx)
    }

    @Test
    fun yaesuFt817Binary() {
        val radio = FakeRadio(::whole) { c ->
            when (c[4].toInt() and 0xFF) {
                0x03 -> byteArrayOf(0x01, 0x40, 0x74, 0x00, 0x01) // 14.07400 MHz USB
                0xE7 -> byteArrayOf(0x07)
                else -> null
            }
        }
        val s = YaesuOldDriver("FT-817 / FT-818").poll(CatIo(radio), RigState())
        assertEquals(14_074_000, s.freqHz)
        assertEquals("USB", s.radioMode)
        assertEquals("S7", CatFormat.sMeter(s.sDb!!))
    }

    @Test
    fun rigctld() {
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII)) {
                "f" -> "3700000\n"
                "m" -> "LSB\n2400\n"
                "l STRENGTH" -> "-12\n"
                else -> "RPRT -1\n"
            }.toByteArray()
        }
        val s = RigctldDriver().poll(CatIo(radio), RigState())
        assertEquals(3_700_000, s.freqHz)
        assertEquals("SSB", CatModes.toLog(s.radioMode!!, "CW"))
        assertEquals("S7", CatFormat.sMeter(s.sDb!!))
    }

    @Test
    fun silentRadio() {
        val d = CivDriver(0x94, probe = false)
        val s = d.poll(CatIo(FakeRadio(::whole) { null }), RigState())
        assertNull(s.freqHz)
        assertTrue(!d.answered)
    }

    @Test
    fun reportsAndFormats() {
        assertEquals("57", CatFormat.rstWithS("59", 42))
        assertEquals("589", CatFormat.rstWithS("599", 48))
        assertEquals("51", CatFormat.rstWithS("59", 0))
        assertEquals("-10", CatFormat.rstWithS("-10", 54))
        assertEquals("S9+20", CatFormat.sMeter(74))
        assertEquals("14 074.000", CatFormat.khz(14_074_000))
        assertEquals("144.3", CatFormat.mhz(144_300_000))
        assertEquals("10.0", CatFormat.mhz(10_000_000))
    }

    @Test
    fun configRoundTrip() {
        val c = CatConfig(enabled = true, rig = "IC-705", civAddress = 0xA4, baud = 19200, link = CatLinkType.BLUETOOTH, device = "00:11:22:33:44:55", sMeterToRst = true)
        assertEquals(c, CatConfig.fromMap(c.toMap(), CatLinkType.USB))
        assertEquals(CatConfig(link = CatLinkType.SERIAL), CatConfig.fromMap(emptyMap(), CatLinkType.SERIAL))
    }

    @Test
    fun sessionReportsTheRadio() {
        val statuses = LinkedBlockingQueue<CatStatus>()
        val session = CatSession(CatConfig(rig = "IC-7300", civAddress = 0x94), { icom(0x94, { 50_313_000 }, data = 1) }, { statuses.put(it) }, pollMs = 20)
        session.start()
        var got: RigState? = null
        val deadline = System.currentTimeMillis() + 5000
        while (got == null && System.currentTimeMillis() < deadline) {
            val st = statuses.poll(100, TimeUnit.MILLISECONDS)
            if (st is CatStatus.Connected && st.state?.freqHz != null && st.state?.radioMode != null) got = st.state
        }
        session.stop()
        assertEquals(50_313_000, got?.freqHz)
        assertEquals("USB-D", got?.radioMode)
    }

    @Test
    fun overTcp() {
        val server = java.net.ServerSocket(0)
        val t = Thread {
            server.accept().use { s ->
                val r = s.getInputStream().bufferedReader()
                val w = s.getOutputStream()
                while (true) {
                    val l = r.readLine() ?: break
                    w.write(when (l) { "f" -> "7100000\n"; "m" -> "CW\n500\n"; else -> "RPRT -11\n" }.toByteArray())
                    w.flush()
                }
            }
        }.apply { isDaemon = true; start() }
        val link = tcpLink("127.0.0.1", server.localPort)
        val s = RigctldDriver(sMeter = false).poll(CatIo(link), RigState())
        link.close()
        server.close()
        t.join(1000)
        assertEquals(7_100_000, s.freqHz)
        assertEquals("CW", s.radioMode)
    }

    @Test
    fun icomSetsFrequencyAndDataMode() {
        val radio = FakeRadio(::whole) { f ->
            val cmd = f[4].toInt() and 0xFF
            if (cmd == 0x05 || cmd == 0x06 || cmd == 0x1A) CivDriver.frame(0xE0, 0x94, 0xFB) else null
        }
        val d = CivDriver(0x94)
        assertTrue(d.setFreq(CatIo(radio), 14_074_000))
        assertTrue(d.setMode(CatIo(radio), RadioMode.DATA))
        assertEquals(listOf(0x05, 0x00, 0x40, 0x07, 0x14, 0x00), radio.heard[0].drop(4).dropLast(1).map { it.toInt() and 0xFF })
        assertEquals(listOf(0x06, 0x01), radio.heard[1].drop(4).dropLast(1).map { it.toInt() and 0xFF })
        assertEquals(listOf(0x1A, 0x06, 0x01, 0x01), radio.heard[2].drop(4).dropLast(1).map { it.toInt() and 0xFF })
    }

    @Test
    fun icomWithoutDataModeIsNotAskedAgain() {
        val radio = FakeRadio(::whole) { f ->
            when (f[4].toInt() and 0xFF) {
                0x06 -> CivDriver.frame(0xE0, 0x88, 0xFB)
                else -> CivDriver.frame(0xE0, 0x88, 0xFA)
            }
        }
        val d = CivDriver(0x88)
        d.setMode(CatIo(radio), RadioMode.DATA)
        d.setMode(CatIo(radio), RadioMode.DATA)
        assertEquals(3, radio.heard.size) // 06, 1A (refused), 06
    }

    @Test
    fun textProtocolsSetFrequencyAndMode() {
        val k = FakeRadio(::text) { null }
        KenwoodDriver("TS-590S", false).apply { setFreq(CatIo(k), 7_012_500); setMode(CatIo(k), RadioMode.DATA) }
        assertEquals(listOf("FA00007012500", "MD2", "DA1"), k.heard.map { String(it) })

        val y = FakeRadio(::text) { c -> if (String(c) == "FA") "FA14074000;".toByteArray() else null }
        val yd = YaesuDriver("FT-950")
        yd.poll(CatIo(y), RigState())
        yd.setFreq(CatIo(y), 7_074_000)
        yd.setMode(CatIo(y), RadioMode.LSB)
        assertTrue("FA07074000" in y.heard.map { String(it) }) // eight digits, as the radio sent them
        assertTrue("MD01" in y.heard.map { String(it) })

        val r = FakeRadio(::text) { "RPRT 0\n".toByteArray() }
        assertTrue(RigctldDriver().setFreq(CatIo(r), 3_573_000))
        assertTrue(RigctldDriver().setMode(CatIo(r), RadioMode.DATA))
        assertEquals(listOf("F 3573000", "M PKTUSB 0"), r.heard.map { String(it) })
    }

    @Test
    fun yaesuOldSetsFrequency() {
        val radio = FakeRadio(::whole) { null }
        YaesuOldDriver("FT-817").setFreq(CatIo(radio), 14_195_000)
        assertEquals(listOf(0x01, 0x41, 0x95, 0x00, 0x01), radio.heard[0].map { it.toInt() and 0xFF })
    }

    @Test
    fun logModeToRadio() {
        assertEquals(RadioMode.LSB, CatModes.toRadio("SSB", 7_100_000))
        assertEquals(RadioMode.USB, CatModes.toRadio("SSB", 5_360_000))
        assertEquals(RadioMode.USB, CatModes.toRadio("SSB", 14_200_000))
        assertEquals(RadioMode.DATA, CatModes.toRadio("FT8", 14_074_000))
        assertNull(CatModes.toRadio("DMR", 145_000_000))
        assertEquals("FT4", CatModes.toLog("FT4", "SSB"))
        assertEquals(14_080_000, BandPlan.freq("20m", "FT4"))
        assertEquals(3_530_000, BandPlan.freq("80m", "CW"))
    }

    @Test
    fun sessionSendsCommandsBetweenPolls() {
        val radio = FakeRadio(::text) { c -> if (String(c) == "f") "14074000\n".toByteArray() else "RPRT 0\n".toByteArray() }
        val session = CatSession(CatConfig(rig = Rigs.RIGCTLD), { radio }, {}, pollMs = 5000)
        session.start()
        try {
            val deadline = System.currentTimeMillis() + 3000
            while (radio.heard.none { String(it) == "f" } && System.currentTimeMillis() < deadline) Thread.sleep(10)
            session.send(CatCommand.Freq(7_074_000))
            // The command wakes the loop: no waiting for the 5-second pause.
            while (radio.heard.none { String(it) == "F 7074000" } && System.currentTimeMillis() < deadline) Thread.sleep(10)
            assertTrue(radio.heard.any { String(it) == "F 7074000" })
        } finally {
            session.stop()
        }
    }

    @Test
    fun icomOnTransmitReadsPowerSwrAlc() {
        val radio = FakeRadio(::whole) { f ->
            val cmd = f[4].toInt() and 0xFF
            val sub = if (f.size > 6) f[5].toInt() and 0xFF else -1
            when {
                cmd == 0x03 -> CivDriver.frame(0xE0, 0x94, 0x03, data = CivDriver.civFreqBytes(14_025_000))
                cmd == 0x04 -> CivDriver.frame(0xE0, 0x94, 0x04, data = byteArrayOf(0x03, 0x01))
                cmd == 0x1C -> CivDriver.frame(0xE0, 0x94, 0x1C, 0x00, byteArrayOf(0x01))
                cmd == 0x15 && sub == 0x11 -> CivDriver.frame(0xE0, 0x94, 0x15, 0x11, byteArrayOf(0x02, 0x13)) // 0213: 100%
                cmd == 0x15 && sub == 0x12 -> CivDriver.frame(0xE0, 0x94, 0x15, 0x12, byteArrayOf(0x00, 0x48)) // 0048: 1.5
                cmd == 0x15 && sub == 0x13 -> CivDriver.frame(0xE0, 0x94, 0x15, 0x13, byteArrayOf(0x00, 0x60))
                else -> CivDriver.frame(0xE0, 0x94, 0xFA)
            }
        }
        val s = CivDriver(0x94).poll(CatIo(radio), RigState())
        assertEquals(true, s.tx)
        assertEquals(100, s.powerPct)
        assertEquals(1.5, s.swr!!, 0.01)
        assertEquals(50, s.alcPct)
        assertEquals("14 025.000 · CW · TX 100% · SWR 1.5", s.short())
        assertTrue(radio.heard.none { (it[4].toInt() and 0xFF) == 0x15 && (it[5].toInt() and 0xFF) == 0x02 }) // no S-meter on transmit
    }

    @Test
    fun bandScale() {
        val b = BandScale.of(14_074_000)!!
        assertEquals("20m", b.band)
        assertEquals(14_000_000, b.fromHz)
        assertEquals(BandUse.CW, b.parts.first().use)
        assertTrue(b.marks.any { it.label == "FT8" && it.hz == 14_074_000L })
        assertEquals(14_175_000, b.freqAt(0.5f))
        assertEquals(listOf(14_000_000L, 14_050_000, 14_100_000, 14_150_000, 14_200_000, 14_250_000, 14_300_000, 14_350_000), b.ticks())
        assertEquals(listOf(14_000_000L, 14_100_000, 14_200_000, 14_300_000), b.ticks(3))
        assertNull(BandScale.of(15_000_000))
        assertEquals(0.6f, RigMeterScale.sPosition(54), 0.001f)
    }

    /** DXLab Commander on a Windows with the Russian locale: "14 074,000" from CmdSendFreq, "14,074.000" from CmdGetFreq. */
    @Test
    fun commander() {
        val sent = mutableListOf<String>()
        val r = FakeRadio({ b -> b.toString(Charsets.UTF_8).split("<command:").filter { it.isNotEmpty() }.map { ("<command:" + it).toByteArray() } }) { b ->
            val cmd = b.toString(Charsets.UTF_8).also { sent += it }
            when {
                "CmdSendFreq" in cmd -> "<CmdFreq:10>14\u00A0074,000"
                "CmdGetFreq" in cmd -> "<CmdFreq:10>14,074.000"
                "CmdSendMode" in cmd -> "<CmdMode:6>DATA-U"
                "CmdSendTX" in cmd -> "<CmdTX:3>OFF"
                else -> null
            }?.toByteArray(Charsets.ISO_8859_1)
        }
        val d = CommanderDriver()
        val s = d.poll(CatIo(r), RigState())
        assertEquals(14_074_000, s.freqHz)
        assertEquals("DATA-U", s.radioMode)
        assertEquals(false, s.tx)
        assertTrue(d.answered)
        assertEquals("<command:11>CmdSendFreq<parameters:0>", sent.first())
        d.setFreq(CatIo(r), 7_074_500)
        assertEquals("<command:10>CmdSetFreq<parameters:20><xcvrfreq:8>7074,500", sent.last())
        d.setMode(CatIo(r), RadioMode.CW)
        assertEquals("<command:10>CmdSetMode<parameters:7><1:2>CW", sent.last())
        assertEquals(500L, CommanderDriver.khz(".500"))
        assertNull(CommanderDriver.khz(""))
        assertEquals(0L, CommanderDriver.khz(".000"))
    }

    @Test
    fun silentKenwoodIsTriedAtOtherSpeeds() {
        // A TS-590S set to 9600 while the program says 115200: silence, then the speeds in turn.
        val tried = CopyOnWriteArrayList<Int>()
        val found = LinkedBlockingQueue<Int>()
        val statuses = LinkedBlockingQueue<CatStatus>()
        val kenwood = { baud: Int ->
            tried += baud
            FakeRadio(::text) { c -> if (baud == 9600 && c.toString(Charsets.US_ASCII) == "FA") "FA00014025000;".toByteArray() else null }
        }
        val c = CatConfig(rig = "TS-590S / SG", baud = 115200)
        val session = CatSession(c, { kenwood(c.baud) }, { statuses.put(it) }, pollMs = 1, openAt = kenwood, onBaud = { found.put(it) })
        session.start()
        val baud = found.poll(30, TimeUnit.SECONDS)
        session.stop()
        assertEquals(9600, baud)
        assertEquals(listOf(115200, 57600, 38400, 19200, 9600), tried.take(5))
    }

    /** FT-890 / FT-990: the Status Update block of the current VFO, set frequency (BCD, lowest first), mode and PTT. */
    @Test
    fun yaesuLegacyStatusAndCommands() {
        val block = ByteArray(19).also {
            // 14.195.00 MHz = 1 419 500 tens of hertz = 0x15A8EC, USB.
            it[1] = 0x15; it[2] = 0xA8.toByte(); it[3] = 0xEC.toByte(); it[7] = 1
        }
        val radio = FakeRadio({ b -> b.toList().chunked(5).map { it.toByteArray() } }) { c -> if (c[4] == 0x10.toByte()) block else null }
        val d = YaesuLegacyDriver("FT-890", 19)
        val s = d.poll(CatIo(radio), RigState())
        assertTrue(d.answered)
        assertEquals(14_195_000, s.freqHz)
        assertEquals("USB", s.radioMode)
        d.setFreq(CatIo(radio), 7_012_340)
        assertEquals(listOf(0x34, 0x12, 0x70, 0x00, 0x0A), radio.heard.last().map { it.toInt() and 0xFF })
        d.setMode(CatIo(radio), RadioMode.CW)
        assertEquals(listOf(0, 0, 0, 2, 0x0C), radio.heard.last().map { it.toInt() and 0xFF })
        d.setPtt(CatIo(radio), true)
        assertEquals(listOf(0, 0, 0, 1, 0x0F), radio.heard.last().map { it.toInt() and 0xFF })
        // FT-990: a 32-byte block, the same places.
        val big = ByteArray(32).also { it[1] = 0x0A; it[2] = 0xAE.toByte(); it[3] = 0x60; it[7] = 2 }
        val r990 = FakeRadio({ b -> listOf(b) }) { big }
        val s990 = YaesuLegacyDriver("FT-990", 32).poll(CatIo(r990), RigState())
        assertEquals(7_000_000, s990.freqHz)
        assertEquals("CW", s990.radioMode)
        assertEquals(CatProtocol.YAESU_LEGACY, Rigs.byName("FT-990").protocol)
    }

    /** OmniRig tells the old frequency until its next poll of the radio: it is no news, and the next command waits. */
    @Test
    fun omniRigOldFrequencyAfterASetIsNotNews() {
        var t = 0L
        var hz = 14_000_000L
        val radio = FakeRadio(::text) { c -> (if (c.toString(Charsets.US_ASCII).trim() == "poll") "S 4 $hz ${OmniRigDriver.PM_CW_U} ${OmniRigDriver.PM_RX} \n" else "OK\n").toByteArray() }
        val d = OmniRigDriver(1) { t }
        var s = d.poll(CatIo(radio), RigState())
        assertEquals(14_000_000, s.freqHz)
        assertTrue(d.setFreq(CatIo(radio), 14_025_000))
        t = 100; s = d.poll(CatIo(radio), s)
        assertEquals(14_025_000, s.freqHz)
        assertTrue(d.settling)
        // The radio is there: the hold ends, its own dial counts again.
        hz = 14_025_000; t = 300; s = d.poll(CatIo(radio), s)
        assertEquals(false, d.settling)
        hz = 14_030_000; t = 350; s = d.poll(CatIo(radio), s)
        assertEquals(14_030_000, s.freqHz)
        // A radio that refuses the frequency: after two seconds its own one is shown.
        d.setFreq(CatIo(radio), 14_100_000)
        t = 2400; s = d.poll(CatIo(radio), s)
        assertEquals(14_030_000, s.freqHz)
    }

    @Test
    fun omniRigLines() {
        val radio = FakeRadio(::text) { c ->
            when (c.toString(Charsets.US_ASCII).trim()) {
                "poll" -> "S 4 7012340 ${OmniRigDriver.PM_CW_U} ${OmniRigDriver.PM_TX} \n".toByteArray()
                else -> "OK\n".toByteArray()
            }
        }
        val d = OmniRigDriver(1)
        val s = d.poll(CatIo(radio), RigState())
        assertEquals(7_012_340, s.freqHz)
        assertEquals("CW", s.radioMode)
        assertEquals(true, s.tx)
        assertTrue(d.setMode(CatIo(radio), RadioMode.USB))
        assertEquals("mode ${OmniRigDriver.PM_SSB_U}", radio.heard.last().toString(Charsets.US_ASCII).trim())
        // OmniRig on line but its radio silent: the status text is shown.
        val off = FakeRadio(::text) { "S 3 0 0 0 Rig is not responding\n".toByteArray() }
        val d2 = OmniRigDriver(2)
        d2.poll(CatIo(off), RigState())
        assertEquals(false, d2.answered)
        assertTrue(d2.what.contains("not responding"))
    }

    @Test
    fun lanAndRtsSettingsRoundTrip() {
        val c = CatConfig(rig = "IC-7760", link = CatLinkType.NETWORK, host = "100.64.0.5", port = 50001, lanUser = "r0demo", lanPassword = "pw", rts = false)
        val back = CatConfig.fromMap(c.toMap(), CatLinkType.SERIAL)
        assertEquals(c, back)
        assertTrue(back.viaIcomLan)
        assertEquals(0xB2, Rigs.byName("IC-7760").civ)
        // An Icom on a serial server's port before 2.7 stays on TCP.
        val old = CatConfig.fromMap(mapOf("cat_rig" to "IC-7300", "cat_link" to "NETWORK", "cat_port" to "4000"), CatLinkType.SERIAL)
        assertEquals(false, old.viaIcomLan)
        assertTrue(CatConfig(rig = "TS-590S / SG").rtsOn)
        assertEquals(false, CatConfig(rig = "TS-480").rtsOn)
    }
}
