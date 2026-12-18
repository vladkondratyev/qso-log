package ru.r3xed.qsolog.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Against a stand-in for Club Log written from its public documentation: the real server was not available. */
class ClubLogTest {
    private class Req(val method: String, val path: String, val agent: String?, val auth: String?, val body: String)
    private val asked = mutableListOf<Req>()
    private var answer: (Req) -> Triple<Int, String, Map<String, String>> = { Triple(500, "", emptyMap()) }
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { x: HttpExchange ->
            val r = Req(x.requestMethod, x.requestURI.toString(), x.requestHeaders.getFirst("User-Agent"), x.requestHeaders.getFirst("Authorization"), x.requestBody.readBytes().decodeToString())
            asked += r
            val (code, text, head) = answer(r)
            head.forEach { (k, v) -> x.responseHeaders.add(k, v) }
            val b = text.toByteArray()
            x.sendResponseHeaders(code, if (b.isEmpty()) -1 else b.size.toLong())
            x.responseBody.use { it.write(b) }
        }
        start()
    }
    @AfterEach fun stop() = server.stop(0)

    private var n = 0
    private var time = 1_000_000L
    private fun club(token: String = "cl_demo${System.nanoTime()}", call: String = "VP8/UA3DEMO", patience: Long = 60_000) =
        ClubLog(token, call, "QSO-LOG/3.7 (Android)", "http://127.0.0.1:${server.address.port}/api/v1", 1, patience) { time }
    private fun qsos(count: Int) = List(count) { Qso(id = it + 1L, call = "R${it}DEMO", timeUtc = 1_790_000_000_000 + it * 60_000L, band = "20m", mode = "CW", name = "Иван") }
    private fun ok(text: String) = Triple(200, text, emptyMap<String, String>())

    @Test
    fun batchesWithAnAnswerForEach() = runBlocking {
        answer = { r ->
            val items = (MiniJson.parse(r.body) as Map<*, *>)["qsos"] as List<*>
            ok(MiniJson.encode(mapOf("results" to items.map { i ->
                val adif = (i as Map<*, *>)["adif"].toString()
                when {
                    "R3DEMO" in adif -> mapOf("status" to "duplicate", "message" to "duplicate")
                    "R5DEMO" in adif -> mapOf("status" to "rejected", "qsoid" to null, "message" to "Invalid band")
                    "R7DEMO" in adif -> mapOf("status" to "updated", "message" to "QSO was dropped")
                    else -> mapOf("status" to "created", "qsoid" to 1)
                }
            })))
        }
        val r = club().upload(qsos(150))
        assertEquals(2, asked.size)
        assertEquals("QSO-LOG/3.7 (VP8/UA3DEMO)", asked[0].agent)
        assertTrue(asked[0].auth!!.startsWith("Bearer cl_demo"))
        assertEquals("/api/v1/qso/batch", asked[0].path)
        assertEquals(148, r.sent.size)
        assertEquals(1, r.duplicates)
        assertEquals(listOf("R5DEMO", "R7DEMO"), r.rejected.map { it.call })
        assertTrue("Invalid band" in r.error!!)
        assertFalse(asked.any { "email" in it.body || "clear" in it.body })
    }

    @Test
    fun bigLogGoesAsOneFile() = runBlocking {
        var polls = 0
        answer = { r ->
            when {
                r.method == "POST" -> Triple(202, """{"upload_id":77,"status":"queued"}""", emptyMap())
                "cursor=" in r.path -> ok("""{"status":"finished","faults":1,"qsos":[{"dxcall":"R9DEMO","result":"rejected","message":"Bad time"}]}""")
                ++polls < 3 -> ok("""{"status":"queued","qsos":[]}""")
                else -> ok("""{"status":"finished","accepted":1000,"duplicates":200,"faults":1,"qsos":[{"dxcall":"R1DEMO","result":"created"}],"next_cursor":"a b"}""")
            }
        }
        val r = club().upload(qsos(1201))
        assertEquals("/api/v1/logs/VP8/UA3DEMO/uploads", asked[0].path)
        assertEquals("/api/v1/logs/VP8/UA3DEMO/uploads/77", asked[1].path)
        assertTrue("filename=\"qsolog.adi\"" in asked[0].body && "name=\"clear\"" !in asked[0].body)
        assertEquals(1200, r.sent.size)
        assertEquals(listOf("R9DEMO"), r.rejected.map { it.call })
        assertEquals(1, asked.count { it.method == "POST" })
    }

    @Test
    fun unknownRefusedRecordsMarkNothing() = runBlocking {
        answer = { r -> if (r.method == "POST") Triple(202, """{"upload_id":"u1","status":"queued"}""", emptyMap()) else ok("""{"status":"finished","faults":2,"qsos":[{"result":"rejected"}]}""") }
        val r = club().upload(qsos(1100))
        assertTrue(r.sent.isEmpty() && r.error != null)
    }

    @Test
    fun fileStillInTheQueueIsNotSentTwice() = runBlocking {
        answer = { r -> time += 1000; if (r.method == "POST") Triple(202, """{"upload_id":5,"status":"queued"}""", emptyMap()) else ok("""{"status":"queued"}""") }
        val c = club(call = "UA4DEMO", patience = 3000)
        assertTrue(c.upload(qsos(1100)).let { it.sent.isEmpty() && it.error != null })
        answer = { ok("""{"status":"finished","accepted":1100,"duplicates":0,"faults":0}""") }
        assertEquals(1100, c.upload(qsos(1100)).sent.size)
        assertEquals(1, asked.count { it.method == "POST" })
    }

    @Test
    fun sameFileAgainIsAlreadyThere() = runBlocking {
        answer = { Triple(409, """{"error":{"code":"duplicate_upload","message":"x","details":null}}""", emptyMap()) }
        assertEquals(1100, club(call = "UA5DEMO").upload(qsos(1100)).duplicates)
    }

    @Test
    fun errorsAreNotRepeated() = runBlocking {
        for (code in listOf(401, 403, 422, 500)) {
            asked.clear()
            answer = { Triple(code, """{"error":{"code":"x","message":"Because","details":null}}""", emptyMap()) }
            val r = club().upload(qsos(250))
            assertTrue(r.sent.isEmpty() && r.error != null)
            assertEquals(1, asked.size, "$code")
        }
    }

    @Test
    fun limitIsWaitedOut() = runBlocking {
        answer = { Triple(429, """{"error":{"code":"rate_limited","message":"x","details":{"retry_after":300}}}""", mapOf("Retry-After" to "300")) }
        val c = club()
        assertTrue("5" in c.upload(qsos(1)).error!!)
        c.upload(qsos(1))
        assertEquals(1, asked.size)
        time += 301_000
        answer = { ok("""{"results":[{"status":"created","qsoid":1}]}""") }
        assertNull(c.upload(qsos(1)).error)
    }

    @Test
    fun testTokenMarksNothing() = runBlocking {
        answer = { ok("""{"results":[{"status":"created","qsoid":null,"test_mode":true,"message":"Test mode: parameters ok, nothing stored"}]}""") }
        assertTrue(club().upload(qsos(1)).let { it.sent.isEmpty() && it.error != null })
    }

    @Test
    fun token() {
        assertTrue(ClubLog.looksLikeToken(" cl_0123456789 "))
        assertFalse(ClubLog.looksLikeToken("0123456789abc"))
    }
}
