package ru.r3xed.qsolog.digi

import com.sun.net.httpserver.HttpServer
import ru.r3xed.qsolog.data.Qso
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FldigiTest {
    /** As fldigi 4.2.13 answers: a bare value, escaped, with a line break before </value>. */
    private fun answer(v: String) = "<?xml version=\"1.0\"?>\r\n<methodResponse><params><param>\r\n\t<value>" +
        v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "\n</value>\r\n</param></params></methodResponse>\r\n"

    private fun rec(call: String, date: String, time: String, more: String = "") =
        "<FREQ:8>14.07100<CALL:${call.length}>$call<MODE:3>PSK<SUBMODE:5>PSK31<QSO_DATE:8>$date<TIME_ON:6>$time<RST_RCVD:3>589<RST_SENT:3>599<BAND:3>20M$more<EOR>"

    @Test
    fun recordAsAContact() {
        val q = assertNotNull(FldigiClient.qso(FldigiClient.value(answer(rec("UA9DEMO", "20261230", "101500", "<NAME:4>IVAN<TX_PWR:1>0<STX:3>000")))))
        assertEquals("" to null, q.power to q.adif["STX"])
        assertEquals(listOf("UA9DEMO", "20m", "PSK31", "14.071", "599", "589", "IVAN"), listOf(q.call, q.band, q.mode, q.freqMhz, q.rstSent, q.rstRcvd, q.name))
        assertEquals("14070000.000000", FldigiClient.value("<value><double>14070000.000000</double></value>"))
        assertEquals("", FldigiClient.value("<value></value>"))
        assertFailsWith<java.io.IOException> { FldigiClient.value("<methodResponse><fault><value>1</value></fault></methodResponse>") }
        assertNull(FldigiClient.qso(""))
        assertEquals(listOf("PSK31", "RTTY", "OLIVIA", ""), listOf("BPSK31", "RTTY", "OLIVIA-8/250", "THOR16").map { FldigiClient.mode(it) })
    }

    @Test
    fun onlyNewContactsAndNewCallsigns() {
        val now = java.time.Instant.parse("2026-12-30T12:00:00Z").toEpochMilli()
        val state = java.util.concurrent.ConcurrentHashMap(mapOf(
            "fldigi.name_version" to "fldigi 4.2.13", "logbook.last_record" to rec("UA1OLD", "20261230", "110000"), "log.get_call" to "UA1OLD", "modem.get_name" to "BPSK31"))
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/RPC2") { x ->
            val m = Regex("<methodName>(.*?)</methodName>").find(x.requestBody.readBytes().decodeToString())!!.groupValues[1]
            val b = answer(state.getValue(m)).toByteArray()
            x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) }
        }
        s.start()
        val logged = LinkedBlockingQueue<Qso>()
        val dx = LinkedBlockingQueue<Pair<String, String>>()
        val up = java.util.concurrent.CountDownLatch(1)
        val l = FldigiListener(FldigiConfig(true, port = s.address.port, openCard = true), { if (it is DigiStatus.Listening) up.countDown() },
            { q, _ -> logged.addAll(q) }, { c, m -> dx.add(c to m) }, pollMs = 10, clock = { now })
        try {
            l.start()
            up.await(5, TimeUnit.SECONDS)
            assertNull(logged.poll(150, TimeUnit.MILLISECONDS), "the record of before the start was taken")
            assertNull(dx.poll())
            state["log.get_call"] = "ua3demo"
            assertEquals("UA3DEMO" to "PSK31", dx.poll(5, TimeUnit.SECONDS))
            state["logbook.last_record"] = rec("UA3DEMO", "20261230", "115500")
            assertEquals("UA3DEMO", logged.poll(5, TimeUnit.SECONDS)?.call)
            // The logbook sorted another way: its last record is years old.
            state["logbook.last_record"] = rec("UA4DEMO", "20200101", "100000")
            assertNull(logged.poll(150, TimeUnit.MILLISECONDS))
        } finally {
            l.stop(); s.stop(0)
        }
    }
}
