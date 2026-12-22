package ru.r3xed.qsolog.cat

import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A radio that answered and then went silent without closing the link (Wi-Fi asleep, a dropped session): opened anew. */
class SilentLinkTest {
    @Test fun silentRadioIsConnectedAgain() {
        val mute = AtomicBoolean(false)
        val opened = AtomicInteger(0)
        val srv = ServerSocket(0)
        Thread {
            runCatching { while (true) { val s = srv.accept()
                Thread { runCatching {
                    val o = s.getOutputStream(); s.getInputStream().bufferedReader().forEachLine { l ->
                        if (mute.get()) return@forEachLine
                        o.write(when { l.trim() == "f" -> "14074000\n"; l.trim() == "m" -> "USB\n2400\n"; l.trim() == "t" -> "0\n"; else -> "RPRT 0\n" }.toByteArray()); o.flush()
                    } } }.apply { isDaemon = true; start() } } }
        }.apply { isDaemon = true; start() }
        val c = CatConfig(enabled = true, rig = Rigs.ALL.first { it.protocol == CatProtocol.RIGCTLD }.name, link = CatLinkType.NETWORK)
        var heard = 0L
        val s = CatSession(c, { opened.incrementAndGet(); val k = Socket("127.0.0.1", srv.localPort); StreamLink(k.getInputStream(), k.getOutputStream()) { k.close() } },
            { st -> if (st is CatStatus.Connected && st.state != null && !st.silent) heard = System.currentTimeMillis() }, pollMs = 50, retryMs = 100, lostMs = 600)
        s.start()
        fun waitFor(ok: () -> Boolean): Boolean { repeat(150) { if (ok()) return true; Thread.sleep(20) }; return ok() }
        assertTrue(waitFor { heard > 0 })
        assertEquals(1, opened.get())
        mute.set(true)
        assertTrue(waitFor { opened.get() >= 2 }, "not opened again")
        mute.set(false)
        val before = heard
        assertTrue(waitFor { heard > before }, "not heard again")
        s.stop()
    }
}
