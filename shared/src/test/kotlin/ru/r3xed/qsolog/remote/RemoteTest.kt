package ru.r3xed.qsolog.remote

import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.cat.RadioMode
import ru.r3xed.qsolog.cat.RigState
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoteTest {
    private fun waitFor(ms: Long = 8000, ok: () -> Boolean): Boolean { val t = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < t) { if (ok()) return true; Thread.sleep(20) }; return ok() }

    private class Rig { @Volatile var state: RigState? = RigState(14_195_000, "USB", 48); val sent = CopyOnWriteArrayList<CatCommand>(); @Volatile var status: RemoteServerStatus = RemoteServerStatus.Off }

    private fun server(r: Rig, code: String) = RemoteServer(0, { code }, "UA3DEMO", { r.state }, { r.sent += it }, { r.status = it }).apply { start(); check(waitFor { localPort > 0 }) }

    @Test fun listensAndTunes() {
        val r = Rig(); val s = server(r, "ABCD2345")
        val st = CopyOnWriteArrayList<RemoteStatus>(); val sound = CopyOnWriteArrayList<ByteArray>()
        val c = RemoteClient("127.0.0.1:${s.localPort}", "abcd-2345", "phone", { st += it }, { sound += it }).apply { start() }
        assertTrue(waitFor { (st.lastOrNull() as? RemoteStatus.On)?.rig?.freqHz == 14_195_000L }, "$st")
        assertEquals("UA3DEMO", (st.last() as RemoteStatus.On).station)
        val f = FloatArray(Remote.FRAME) { 0.5f }
        repeat(5) { s.sound(f) }
        assertTrue(waitFor { sound.size == 5 })
        assertTrue(Pcm.toBytes(f).contentEquals(sound[0]))
        c.send(CatCommand.Freq(7_074_000)); c.send(CatCommand.Mode(RadioMode.entries.first())); c.send(CatCommand.Ptt(true))
        assertTrue(waitFor { r.sent.size == 2 })
        Thread.sleep(200)
        assertFalse(r.sent.any { it is CatCommand.Ptt })
        r.state = null
        assertTrue(waitFor { (st.last() as? RemoteStatus.On)?.rig == null })
        c.stop()
        assertTrue(waitFor { (r.status as? RemoteServerStatus.Listening)?.clients?.isEmpty() == true })
        s.stop()
    }

    @Test fun wrongCode() {
        val r = Rig(); val s = server(r, "ABCD2345")
        val st = CopyOnWriteArrayList<RemoteStatus>()
        RemoteClient("127.0.0.1:${s.localPort}", "ABCD2346", "phone", { st += it }, {}).start()
        assertTrue(waitFor { st.lastOrNull() is RemoteStatus.Failed }, "$st")
        assertEquals(0, s.listeners); assertTrue(r.sent.isEmpty())
        s.stop()
    }

    @Test fun comesBackAfterADrop() {
        val r = Rig(); var s = server(r, "ABCD2345"); val port = s.localPort
        val st = CopyOnWriteArrayList<RemoteStatus>()
        val c = RemoteClient("127.0.0.1:$port", "ABCD2345", "phone", { st += it }, {}, retryMs = 100).apply { start() }
        assertTrue(waitFor { st.lastOrNull() is RemoteStatus.On })
        s.stop(); assertTrue(waitFor { st.last() is RemoteStatus.Connecting })
        s = RemoteServer(port, { "ABCD2345" }, "UA3DEMO", { r.state }, {}, {}).apply { start() }
        assertTrue(waitFor { st.last() is RemoteStatus.On }, "$st")
        c.stop(); s.stop()
    }

    @Test fun homeOnly() {
        fun h(a: String) = Remote.isHome(java.net.InetAddress.getByName(a))
        assertTrue(h("192.168.1.5")); assertTrue(h("10.0.0.1")); assertTrue(h("127.0.0.1")); assertFalse(h("8.8.8.8"))
        assertEquals("192.168.1.5" to 7400, Remote.address(" 192.168.1.5:7400 "))
        assertEquals(8, Remote.newCode().length)
    }

    /** A tone keeps its pitch and level in pieces of any size; what 12 kHz cannot carry is gone, not folded back. */
    @Test fun resampling() {
        for (from in listOf(48_000, 44_100)) {
            fun run(hz: Double): FloatArray {
                val x = FloatArray(from) { sin(2 * PI * hz * it / from).toFloat() }
                val r = Resampler(from, Remote.RATE); var out = FloatArray(0); var i = 0
                while (i < x.size) { val n = minOf(777, x.size - i); out += r.push(x.copyOfRange(i, i + n)); i += n }
                return out
            }
            val t = run(1000.0)
            assertTrue(abs(t.size - Remote.RATE) < 60, "${t.size}")
            val mid = t.copyOfRange(2000, 10_000)
            assertTrue(abs(Pcm.peak(mid) - 1f) < 0.03f, "${Pcm.peak(mid)}")
            assertTrue(abs(mid.toList().zipWithNext().count { (a, b) -> a < 0 && b >= 0 } - 667) <= 1)
            assertTrue(Pcm.peak(run(9000.0).copyOfRange(2000, 10_000)) < 0.02f)
        }
    }
}
