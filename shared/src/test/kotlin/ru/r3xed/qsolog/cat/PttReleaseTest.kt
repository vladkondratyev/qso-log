package ru.r3xed.qsolog.cat

import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A radio put on transmit is always taken off it: when CAT is switched off and after the link was lost. */
class PttReleaseTest {
    private class Radio {
        val ptt = CopyOnWriteArrayList<String>(); val links = CopyOnWriteArrayList<Socket>()
        private val srv = ServerSocket(0)
        val port get() = srv.localPort
        init {
            Thread {
                runCatching { while (true) { val s = srv.accept(); links += s
                    Thread { runCatching {
                        val o = s.getOutputStream(); s.getInputStream().bufferedReader().forEachLine { l ->
                            if (l.trim().startsWith("T ") || l.contains("set_ptt")) ptt += l.trim().takeLast(1)
                            o.write(when { l.contains("f") && !l.contains("F ") -> "14074000\n"; l.trim() == "m" || l.contains("get_mode") -> "USB\n2400\n"; l.trim() == "t" || l.contains("get_ptt") -> "0\n"; else -> "RPRT 0\n" }.toByteArray()); o.flush()
                        } } }.apply { isDaemon = true; start() } } }
            }.apply { isDaemon = true; start() }
        }
    }
    private fun waitFor(ok: () -> Boolean): Boolean { repeat(400) { if (ok()) return true; Thread.sleep(20) }; return ok() }
    private fun session(r: Radio): CatSession {
        val c = CatConfig(enabled = true, rig = Rigs.ALL.first { it.protocol == CatProtocol.RIGCTLD }.name, link = CatLinkType.NETWORK)
        return CatSession(c, { val s = Socket("127.0.0.1", r.port); StreamLink(s.getInputStream(), s.getOutputStream()) { s.close() } }, {}).apply { start(); check(waitFor { connected }) }
    }

    @Test fun offWhenStopped() {
        val r = Radio(); val s = session(r)
        s.send(CatCommand.Ptt(true)); assertTrue(waitFor { r.ptt.toList() == listOf("1") }, "${r.ptt}")
        s.stop(); assertTrue(waitFor { r.ptt.toList() == listOf("1", "0") }, "${r.ptt}")
    }

    @Test fun offAfterTheLinkIsBack() {
        val r = Radio(); val s = session(r)
        s.send(CatCommand.Ptt(true)); assertTrue(waitFor { r.ptt.size == 1 })
        r.links.last().close()
        assertTrue(waitFor { r.ptt.toList() == listOf("1", "0") }, "${r.ptt}")
        s.stop(); Thread.sleep(300); assertEquals(2, r.ptt.size)
    }
}
