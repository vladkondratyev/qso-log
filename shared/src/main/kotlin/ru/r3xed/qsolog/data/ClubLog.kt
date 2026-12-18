package ru.r3xed.qsolog.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.tr
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Club Log's REST API v1 with the user's own token (Settings → API on clublog.org; it begins with "cl_"):
 * https://clublog.org/support/knowledgebase/rest-api/. A few contacts go in batches of 100, each with an answer of its
 * own; a big log goes as one ADIF file, whose processing is then asked about. The field "clear", which empties the
 * log on the site, is never sent.
 */
class ClubLog(
    private val token: String,
    call: String,
    agent: String,
    private val base: String = "https://clublog.org/api/v1",
    /** Club Log asks for at least 5 seconds between two questions about a file. */
    private val pollMs: Long = 6_000,
    private val patienceMs: Long = 10 * 60_000,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val call = call.trim().uppercase().filter { it.isLetterOrDigit() || it == '/' }

    /** "QSO-LOG/3.7 (UA3DEMO)": the form Club Log requires, with the callsign of the token's owner. */
    private val agent = agent.substringBefore(' ') + " (" + this.call + ")"

    suspend fun upload(list: List<Qso>): UploadResult = withContext(Dispatchers.IO) {
        waitLeft()?.let { return@withContext UploadResult(emptyList(), 0, it) }
        if (list.size <= BATCH * MAX_BATCHES) batches(list) else file(list)
    }

    private class Answer(val code: Int, val json: Map<*, *>?, val retryAfter: Long?)

    // ---------- up to a thousand contacts ----------

    private fun batches(list: List<Qso>): UploadResult {
        val sent = mutableListOf<Qso>(); val rejected = mutableListOf<Qso>(); val problems = mutableListOf<String>()
        var dupes = 0
        fun result(stop: String? = null) = UploadResult(sent, dupes, (problems.distinct().take(3) + listOfNotNull(stop)).joinToString("; ").ifBlank { null }, rejected)
        for (part in list.sortedBy { it.timeUtc }.chunked(BATCH)) {
            val body = MiniJson.encode(mapOf("qsos" to part.map { mapOf("call" to call, "adif" to OnlineLogs.record(it).trim()) })).toByteArray(Charsets.UTF_8)
            val a = try { request("POST", "/qso/batch", body, "application/json") } catch (e: Exception) { return result(OnlineLogs.netError("Club Log", e)) }
            val results = a.json?.get("results") as? List<*>
            if (a.code != 200 || results == null) return result(error(a))
            // One answer per contact, in their order: without that nothing can be told about any of them.
            if (results.size != part.size) return result(tr("Club Log: %s", tr("неожиданный ответ сервера")))
            part.forEachIndexed { i, q ->
                val r = results[i] as? Map<*, *>
                val message = r?.get("message")?.toString().orEmpty()
                if (r?.get("test_mode") == true) return result(tr("Токен Club Log — проверочный (Test mode): связи проверены, но не сохранены"))
                when {
                    message.contains("dropped", true) -> { rejected += q; problems += q.call + ": " + message }
                    r?.get("status") == "created" || r?.get("status") == "updated" -> sent += q
                    r?.get("status") == "duplicate" -> { sent += q; dupes++ }
                    else -> {
                        rejected += q
                        problems += q.call + ": " + message.ifBlank { ((r?.get("error") as? Map<*, *>)?.get("message") ?: r?.get("status") ?: tr("неожиданный ответ сервера")).toString() }
                    }
                }
            }
        }
        return result()
    }

    // ---------- a whole log ----------

    private suspend fun file(list: List<Qso>): UploadResult {
        fun fail(text: String) = UploadResult(emptyList(), 0, text)
        val adif = OnlineLogs.file(list).toByteArray(Charsets.UTF_8)
        val key = call + adif.contentHashCode()
        val id = waiting[key] ?: run {
            val (body, type) = OnlineLogs.multipart(emptyList(), "file", "qsolog.adi", adif)
            val a = try { request("POST", "/logs/$call/uploads", body, type) } catch (e: Exception) { return fail(OnlineLogs.netError("Club Log", e)) }
            // This very file was already processed in the last three days: its contacts are in the log.
            if (a.code == 409) return UploadResult(list, list.size, null)
            if (a.json?.get("status") == "test") return fail(tr("Токен Club Log — проверочный (Test mode): связи проверены, но не сохранены"))
            if (a.code != 202) return fail(error(a))
            text(a.json?.get("upload_id"))?.also { waiting[key] = it } ?: return fail(tr("Club Log: %s", tr("неожиданный ответ сервера")))
        }
        val until = now() + patienceMs
        var first: Answer
        while (true) {
            delay(pollMs)
            first = try { request("GET", "/logs/$call/uploads/$id") } catch (e: Exception) { return fail(OnlineLogs.netError("Club Log", e)) }
            if (first.code != 200) { if (first.code == 404) waiting.remove(key); return fail(error(first)) }
            if (first.json?.get("status") == "finished") break
            if (now() > until) return fail(tr("Club Log принял файл, но ещё обрабатывает его. Нажмите «Отправить» позже: файл не уйдёт второй раз"))
        }
        waiting.remove(key)
        val faults = number(first.json?.get("faults")) ?: 0
        val dupes = number(first.json?.get("duplicates")) ?: 0
        if (faults == 0) return UploadResult(list, dupes, null)

        // Some were refused: which ones is in the list of the records, page by page.
        val records = mutableListOf<Map<*, *>>()
        var page = first
        while (true) {
            (page.json?.get("qsos") as? List<*>)?.forEach { (it as? Map<*, *>)?.let(records::add) }
            val cursor = text(page.json?.get("next_cursor")) ?: break
            delay(PAGE_MS)
            page = try { request("GET", "/logs/$call/uploads/$id?cursor=" + java.net.URLEncoder.encode(cursor, "UTF-8")) } catch (e: Exception) { break }
            if (page.code != 200) break
        }
        val bad = records.filter { it["result"] == "rejected" }
        val badCalls = bad.mapNotNull { r -> CALL_FIELDS.firstNotNullOfOrNull { text(r[it]) }?.uppercase() }.toSet()
        // Every refused record must be known by its callsign, or a contact Club Log does not have would be marked as sent.
        if (bad.size != faults || bad.any { r -> CALL_FIELDS.none { text(r[it]) != null } })
            return fail(tr("Club Log принял файл, но не взял связей: %s. Какие — видно на clublog.org, отметки не поставлены", faults))
        val (no, yes) = list.partition { it.call.uppercase() in badCalls }
        val why = bad.take(3).joinToString("; ") { r -> CALL_FIELDS.firstNotNullOf { text(r[it]) } + (text(r["message"])?.let { ": $it" } ?: "") }
        return UploadResult(yes, dupes, tr("Club Log не взял связей: %s (%s)", faults, why), no)
    }

    // ---------- HTTP ----------

    private fun text(v: Any?): String? = when (v) {
        null -> null
        is Number -> if (v.toDouble() == Math.rint(v.toDouble())) v.toLong().toString() else v.toString()
        else -> v.toString().ifBlank { null }
    }

    private fun number(v: Any?): Int? = (v as? Number)?.toInt() ?: v?.toString()?.toIntOrNull()

    private fun request(method: String, path: String, body: ByteArray? = null, type: String? = null): Answer {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            // The token must not follow a redirect to another address.
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 120_000
            conn.setRequestProperty("User-Agent", agent)
            conn.setRequestProperty("Authorization", "Bearer " + token.trim())
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", type)
                conn.setFixedLengthStreamingMode(body.size)
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val json = runCatching { MiniJson.parse(text.trim()) as? Map<*, *> }.getOrNull()
            val wait = if (code == 429) conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: 60L else null
            if (wait != null) blocked[token.trim()] = now() + wait * 1000
            return Answer(code, json, wait)
        } finally {
            conn.disconnect()
        }
    }

    /** After a 429 nothing is asked until the time Club Log named is over: going on would get the account banned. */
    private fun waitLeft(): String? {
        val left = (blocked[token.trim()] ?: return null) - now()
        return if (left > 0) limit((left + 999) / 1000) else null
    }

    private fun limit(sec: Long) = tr("Club Log: слишком много запросов, повторите через %s мин", maxOf(1, (sec + 59) / 60))

    private fun error(a: Answer): String {
        val message = text((a.json?.get("error") as? Map<*, *>)?.get("message"))?.take(160)
        return when (a.code) {
            401 -> tr("Club Log не принял токен: создайте новый (clublog.org → Settings → API) и впишите его в настройках")
            403 -> tr("Club Log: позывного %s нет в учётной записи этого токена", call)
            429 -> limit(a.retryAfter ?: 60)
            else -> tr("Club Log ответил %s: %s", a.code, message ?: tr("попробуйте позже"))
        }
    }

    companion object {
        private const val BATCH = 100
        private const val MAX_BATCHES = 10
        /** 60 requests a minute are allowed. */
        private const val PAGE_MS = 1_100L
        /** The documentation does not name the record's callsign field: the names its other methods use. */
        private val CALL_FIELDS = listOf("dxcall", "call", "callsign")

        /** Files accepted and not yet processed: the next attempt asks about them instead of sending them again. */
        private val waiting = ConcurrentHashMap<String, String>()
        private val blocked = ConcurrentHashMap<String, Long>()

        fun looksLikeToken(s: String) = s.trim().startsWith("cl_") && s.trim().length > 10 && s.trim().none { it.isWhitespace() }
    }
}
