package ru.r3xed.qsolog.cat

import ru.r3xed.qsolog.cw.CwState
import java.io.DataInputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A TCI server of a few lines: answers queries like ExpertSDR and remembers what it was told. */
internal class FakeTci(private val answers: Boolean = true) {
    val server = ServerSocket(0)
    val heard = CopyOnWriteArrayList<String>()
    @Volatile var freq = 14_074_000L
    @Volatile var mode = "usb"
    @Volatile private var out: OutputStream? = null

    init {
        thread(isDaemon = true) {
            val s = server.accept()
            val inp = s.getInputStream()
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) head.append(inp.read().toChar())
            val key = head.lines().first { it.startsWith("Sec-WebSocket-Key:") }.substringAfter(':').trim()
            val accept = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC11B65").toByteArray()),
            )
            val o = s.getOutputStream()
            o.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n".toByteArray())
            out = o
            push("protocol:ExpertSDR3,1.8;")
            push("device:SunSDR2DX;")
            push("ready;")
            val d = DataInputStream(inp)
            while (true) {
                val b0 = d.read().takeIf { it >= 0 } ?: break
                val b1 = d.readUnsignedByte()
                var len = (b1 and 0x7F)
                if (len == 126) len = d.readUnsignedShort()
                val mask = ByteArray(4).also { d.readFully(it) }
                val p = ByteArray(len).also { d.readFully(it) }
                for (i in p.indices) p[i] = (p[i].toInt() xor mask[i % 4].toInt()).toByte()
                if (b0 and 0x0F == 8) break
                val m = String(p)
                heard += m
                if (answers || m !in QUESTIONS) when {
                    m == "vfo:0,0;" -> push("vfo:0,0,$freq;")
                    m == "modulation:0;" -> push("modulation:0,$mode;")
                    m == "trx:0;" -> push("trx:0,false;")
                    m == "rx_smeter:0,0;" -> push("rx_smeter:0,0,-73;")
                    m.startsWith("vfo:0,0,") -> { freq = m.removePrefix("vfo:0,0,").trimEnd(';').toLong(); push("vfo:0,0,$freq;") }
                    m.startsWith("modulation:0,") -> { mode = m.removePrefix("modulation:0,").trimEnd(';'); push("modulation:0,$mode;") }
                }
            }
        }
    }

    /** The queries a quiet server (SDRoxide) leaves unanswered; what it is told to change it still does and tells. */
    private val QUESTIONS = setOf("vfo:0,0;", "modulation:0;", "trx:0;", "rx_smeter:0,0;")

    @Synchronized
    fun push(text: String) {
        val b = text.toByteArray()
        val o = out ?: return
        // A long one goes with the 16-bit length, as servers send the lists.
        if (b.size < 126) o.write(byteArrayOf(0x81.toByte(), b.size.toByte()) + b)
        else o.write(byteArrayOf(0x81.toByte(), 126, (b.size shr 8).toByte(), b.size.toByte()) + b)
        o.flush()
    }
}

class TciTest {
    @Test
    fun volumeInDecibels() {
        val d = TciDriver()
        val sent = mutableListOf<String>()
        val io = CatIo(object : CatLink {
            var first = true
            override fun write(b: ByteArray) { sent += String(b) }
            override fun read(buf: ByteArray, timeoutMs: Int): Int {
                if (!first) return 0
                first = false
                return "vfo:0,0,14074000;volume:-15;".toByteArray().also { it.copyInto(buf) }.size
            }
            override fun close() = Unit
        })
        assertEquals(75, d.poll(io, RigState()).afPct)
        d.setAf(io, 0)
        d.setAf(io, 100)
        assertEquals(listOf("volume:-60;", "volume:0;"), sent.takeLast(2))
    }

    @Test
    fun readsTunesAndTakesSpotClicks() {
        val fake = FakeTci()
        val link = WebSocketLink.open("127.0.0.1", fake.server.localPort)
        val clicks = mutableListOf<Pair<String, Long>>()
        val d = TciDriver { c, hz -> clicks += c to hz }
        val io = CatIo(link)
        var s = d.poll(io, RigState())
        assertTrue(d.answered)
        assertEquals(14_074_000L, s.freqHz)
        assertEquals("USB", s.radioMode)
        assertEquals(54, s.sDb) // −73 dBm is S9
        assertEquals(false, s.tx)
        assertEquals("TCI · SunSDR2DX", d.what)

        d.setFreq(io, 7_012_500)
        d.setMode(io, RadioMode.CW)
        fake.push("clicked_on_spot:R7DEMO,7012500;")
        fake.push("x".repeat(200) + ";") // a long message of something else is skipped whole
        s = d.poll(io, s)
        assertEquals(7_012_500L, s.freqHz)
        assertEquals("CW", s.radioMode)
        assertEquals(listOf("R7DEMO" to 7_012_500L), clicks)

        d.setPtt(io, true)
        d.raw(io, TciDriver.spot("R1DEMO", "CW", 14_025_000, 0xFFE53935L, "TNX, 599; QRZ?"))
        Thread.sleep(300)
        assertTrue("trx:0,true;" in fake.heard)
        assertTrue("spot:R1DEMO,cw,14025000,4293212469,TNX  599  QRZ?;" in fake.heard, fake.heard.toString())
        link.close()
    }

    /** SDRoxide: no answer to a question, only news when something changes. A quiet radio must stay connected. */
    @Test
    fun aServerThatOnlyTellsOfChangesStaysHeard() {
        val fake = FakeTci(answers = false)
        val link = WebSocketLink.open("127.0.0.1", fake.server.localPort)
        val d = TciDriver()
        val io = CatIo(link)
        var s = d.poll(io, RigState())
        assertTrue(d.answered) // the greeting
        fake.push("vfo:0,0,7020000;")
        s = d.poll(io, s)
        assertEquals(7_020_000L, s.freqHz)
        repeat(5) {
            s = d.poll(io, s)
            assertTrue(d.answered, "silent poll ${it + 1}")
        }
        assertEquals(7_020_000L, s.freqHz)
        // Another connection starts unheard.
        val other = CatIo(object : CatLink {
            override fun write(b: ByteArray) = Unit
            override fun read(buf: ByteArray, timeoutMs: Int): Int { Thread.sleep(timeoutMs.toLong()); return 0 }
            override fun close() = Unit
        })
        d.poll(other, s)
        assertTrue(!d.answered)
        link.close()
    }

    @Test
    fun cwGoesAsTextAtItsSpeed() {
        val sent = CopyOnWriteArrayList<String>()
        val states = CopyOnWriteArrayList<CwState>()
        val cw = TciCw({ sent += it; true }, { states += it }, wpm = 28)
        cw.send("cq de r1demo {CALL}")
        cw.stop()
        Thread.sleep(200)
        assertEquals(listOf("cw_macros_speed:28;", "cw_macros:0,CQ DE R1DEMO CALL;", "cw_macros_stop;"), sent.toList())
        assertTrue(states.first() is CwState.Sending)

        val off = TciCw({ false }, { states += it })
        off.send("TEST")
        Thread.sleep(200)
        assertTrue(states.last() is CwState.Failed)
    }
}
