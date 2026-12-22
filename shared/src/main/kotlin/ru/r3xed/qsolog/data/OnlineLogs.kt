package ru.r3xed.qsolog.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.tr
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Online logbooks the log is uploaded to. Which contacts were sent is kept in the contact itself, in the standard
 * ADIF fields ([statusField] = "Y", [dateField] = the day), so it travels with ADIF exports and only new ones go next time;
 * the exact UTC time of the upload goes into our own [timeField].
 */
enum class OnlineLog(val title: String, val statusField: String, val dateField: String) {
    LOTW("LoTW", "LOTW_QSL_SENT", "LOTW_QSLSDATE"),
    QRZCOM("QRZ.com", "QRZCOM_QSO_UPLOAD_STATUS", "QRZCOM_QSO_UPLOAD_DATE"),
    EQSL("eQSL", "EQSL_QSL_SENT", "EQSL_QSLSDATE"),
    CLUBLOG("Club Log", "CLUBLOG_QSO_UPLOAD_STATUS", "CLUBLOG_QSO_UPLOAD_DATE"),
    /** HAMLOG.online: ADIF has no fields of its own for it, so the mark is ours (see [Hamlog]). */
    HAMLOG("HAMLOG", "APP_QSOLOG_HAMLOG_QSO_UPLOAD_STATUS", "APP_QSOLOG_HAMLOG_QSO_UPLOAD_DATE"),
    ;

    /** "2026-09-27 10:15" (UTC): when the contact was sent or exported. */
    val timeField: String get() = "APP_QSOLOG_${name}_SENT"

    /** Its letter in the table's «Выгрузка» column: L E C Q H. */
    val letter: Char get() = when (this) { LOTW -> 'L'; EQSL -> 'E'; CLUBLOG -> 'C'; QRZCOM -> 'Q'; HAMLOG -> 'H' }

    /** Sent, or (LoTW on the phone) exported for TQSL and waiting to be signed ("Q"). */
    fun isSent(q: Qso): Boolean = q.adif[statusField]?.uppercase() in setOf("Y", "Q")

    /** Only exported to a file for TQSL, not signed and sent yet. */
    fun isQueued(adif: Map<String, String>): Boolean = adif[statusField].equals("Q", ignoreCase = true)

    fun mark(q: Qso, status: String = "Y", now: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC)): Qso = q.copy(
        adif = markFields(q.adif, status, now),
        updatedAt = System.currentTimeMillis(),
    )

    fun markFields(adif: Map<String, String>, status: String = "Y", now: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC)): Map<String, String> =
        adif + (statusField to status) + (dateField to now.format(DateTimeFormatter.BASIC_ISO_DATE)) + (timeField to now.format(TIME_FORMAT))

    /** The contact without this logbook's mark, so it goes again next time. */
    fun unmarkFields(adif: Map<String, String>): Map<String, String> = adif - statusField - dateField - timeField

    /** "27.09.2026 10:15 UTC", or only the day when the mark came without a time (from another program); null if not sent. */
    fun sentAt(adif: Map<String, String>): String? {
        if (adif[statusField]?.uppercase() !in setOf("Y", "Q")) return null
        adif[timeField]?.let { t ->
            runCatching { return LocalDateTime.parse(t, TIME_FORMAT).format(SHOW_TIME) + " UTC" }
        }
        return adif[dateField]?.let { d -> runCatching { LocalDate.parse(d, DateTimeFormatter.BASIC_ISO_DATE).format(SHOW_DATE) }.getOrNull() }.orEmpty()
    }

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        private val SHOW_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        private val SHOW_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")

        /** The order of the letters in the table. */
        val LETTERS = listOf(LOTW, EQSL, CLUBLOG, QRZCOM, HAMLOG)

        /**
         * Where a contact has gone, five places: the letter — sent, a small one — saved for TQSL and not signed yet, "·" — not
         * sent to a logbook that is [connected], a space — not connected. Told apart by shape, not only by colour.
         */
        fun letters(adif: Map<String, String>, connected: (OnlineLog) -> Boolean): String = LETTERS.map { l ->
            when {
                l.isQueued(adif) -> l.letter.lowercaseChar()
                l.sentAt(adif) != null -> l.letter
                connected(l) -> '·'
                else -> ' '
            }
        }.joinToString("")

        /** The same in words, with the dates: a line for each logbook. */
        fun lettersTip(adif: Map<String, String>, connected: (OnlineLog) -> Boolean): List<String> = LETTERS.mapNotNull { l ->
            val at = l.sentAt(adif)
            when {
                l.isQueued(adif) -> ru.r3xed.qsolog.tr("%s: в файле для TQSL, ещё не подписана", l.title) + at?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                at != null -> "${l.title}: " + at.ifBlank { ru.r3xed.qsolog.tr("отправлена") }
                connected(l) -> ru.r3xed.qsolog.tr("%s: не отправлена", l.title)
                else -> null
            }
        }

        /** Every field the upload marks (and the eQSL confirmations) use; the card shows them in their own block. */
        val FIELDS: Set<String> = entries.flatMap { listOf(it.statusField, it.dateField, it.timeField) }.toSet() + Hamlog.ID_FIELD + Eqsl.RCVD_FIELDS + Lotw.RCVD_FIELDS
    }
}

/**
 * The accounts of the online logbooks (Настройки → «Онлайн-журналы»). [qrzcomKey] — the API key of the QRZ.com logbook;
 * eQSL takes its own login (the callsign), password and, for several accounts of one callsign, the QTH Nickname;
 * Club Log takes the user's personal API token ([clublogToken]), see [ClubLog];
 * LoTW goes through ARRL's TQSL: on the computer it is run with the Station Location [lotwLocation], on the phone the
 * contacts are saved to a file that TQSL signs.
 */
data class OnlineConfig(
    val qrzcomKey: String = "",
    val clublogToken: String = "",
    val lotwLocation: String = "",
    val tqslPath: String = "",
    val eqslUser: String = "",
    val eqslPassword: String = "",
    val eqslNickname: String = "",
    /** The password of the LoTW certificate file (.p12); the file itself is kept by the app (see [Lotw.loadP12]). */
    val lotwP12Password: String = "",
    /** The LoTW website login and password: the confirmations are downloaded with them. */
    val lotwUser: String = "",
    val lotwPassword: String = "",
    /** The station's zones for the signed contacts (TQSL's Station Location); the locator is the station's. */
    val lotwCqz: String = "",
    val lotwItuz: String = "",
    /** The day confirmations were last downloaded ("2026-10-22"): the next download asks only for newer ones. */
    val lotwSince: String = "",
    /** Passwords of the LoTW certificates by callsign ("UA3DEMO\tpassword" per line): one certificate per callsign. */
    val lotwP12Passwords: String = "",
    /**
     * HAMLOG is connected on this device (the tokens are kept apart: [Hamlog.Link]); [hamlogCalls] — the callsigns the
     * user allowed, [hamlogAuto] — each new contact goes at once. All three stay on this device (never synced).
     */
    val hamlogOn: Boolean = false,
    val hamlogCalls: String = "",
    val hamlogAuto: Boolean = false,
) {
    fun lotwPasswordFor(call: String): String? = lotwP12Passwords.lines().firstOrNull { it.substringBefore('\t').equals(call, ignoreCase = true) }?.substringAfter('\t', "")

    fun withLotwPassword(call: String, password: String?): OnlineConfig = copy(
        lotwP12Passwords = (lotwP12Passwords.lines().filter { it.isNotBlank() && !it.substringBefore('\t').equals(call, ignoreCase = true) } +
            listOfNotNull(password?.let { call.uppercase() + "\t" + it })).joinToString("\n"),
    )

    /** What is missing for [log], or null when it can be sent (LoTW: see the platform's own check). */
    fun problem(log: OnlineLog, myCall: String): String? = when (log) {
        OnlineLog.QRZCOM -> if (qrzcomKey.isBlank()) tr("Укажите API-ключ журнала QRZ.com") else null
        OnlineLog.CLUBLOG -> when {
            clublogToken.isBlank() || myCall.isBlank() -> tr("Укажите токен Club Log (Настройки → Онлайн-журналы) и свой позывной")
            !ClubLog.looksLikeToken(clublogToken) -> tr("Токен Club Log начинается с cl_ — проверьте, что он скопирован целиком")
            else -> null
        }
        OnlineLog.EQSL -> if (eqslUser.isBlank() || eqslPassword.isBlank()) tr("Укажите логин и пароль eQSL") else null
        OnlineLog.HAMLOG -> if (!hamlogOn) tr("Подключите HAMLOG: Настройки → Онлайн-журналы → «Подключить HAMLOG»") else null
        OnlineLog.LOTW -> null
    }

    fun publicMap(): Map<String, String> = mapOf(
        "lotw_location" to lotwLocation, "tqsl_path" to tqslPath,
        "eqsl_user" to eqslUser, "eqsl_nickname" to eqslNickname,
        "lotw_user" to lotwUser, "lotw_cqz" to lotwCqz, "lotw_ituz" to lotwItuz, "lotw_since" to lotwSince,
        "hamlog_on" to hamlogOn.toString(), "hamlog_calls" to hamlogCalls, "hamlog_auto" to hamlogAuto.toString(),
    )
    fun secretMap(): Map<String, String> = mapOf(
        "qrzcom_key" to qrzcomKey, "clublog_token" to clublogToken, "eqsl_password" to eqslPassword,
        "lotw_password" to lotwPassword, "lotw_p12_password" to lotwP12Password, "lotw_p12_passwords" to lotwP12Passwords,
    )

    /** What is missing to download the LoTW confirmations, or null. */
    val lotwSyncProblem: String? get() = if (lotwUser.isBlank() || lotwPassword.isBlank()) tr("Укажите логин и пароль сайта LoTW") else null

    companion object {
        val PUBLIC_KEYS = listOf("lotw_location", "tqsl_path", "eqsl_user", "eqsl_nickname", "lotw_user", "lotw_cqz", "lotw_ituz", "lotw_since",
            "hamlog_on", "hamlog_calls", "hamlog_auto")
        val SECRET_KEYS = listOf("qrzcom_key", "clublog_token", "eqsl_password", "lotw_password", "lotw_p12_password", "lotw_p12_passwords")

        /** Club Log's old login with an application key: gone with its old interface, removed where it was saved. */
        val OLD_KEYS = listOf("clublog_email", "clublog_password", "clublog_key")

        fun from(m: Map<String, String?>) = OnlineConfig(
            qrzcomKey = m["qrzcom_key"].orEmpty(), clublogToken = m["clublog_token"].orEmpty(),
            lotwLocation = m["lotw_location"].orEmpty(), tqslPath = m["tqsl_path"].orEmpty(),
            eqslUser = m["eqsl_user"].orEmpty(), eqslPassword = m["eqsl_password"].orEmpty(), eqslNickname = m["eqsl_nickname"].orEmpty(),
            lotwP12Password = m["lotw_p12_password"].orEmpty(), lotwUser = m["lotw_user"].orEmpty(), lotwPassword = m["lotw_password"].orEmpty(),
            lotwCqz = m["lotw_cqz"].orEmpty(), lotwItuz = m["lotw_ituz"].orEmpty(), lotwSince = m["lotw_since"].orEmpty(),
            lotwP12Passwords = m["lotw_p12_passwords"].orEmpty(),
            hamlogOn = m["hamlog_on"] == "true", hamlogCalls = m["hamlog_calls"].orEmpty(), hamlogAuto = m["hamlog_auto"] == "true",
        )
    }
}

/** Result of one upload: how many went, how many the service already had, and what failed (null = all fine). */
data class UploadResult(val sent: List<Qso>, val duplicates: Int, val error: String?, val rejected: List<Qso> = emptyList())

/** Uploads with several callsigns of one's own ("Мои станции"). */
object UploadCalls {
    /**
     * LoTW with a certificate per callsign: the contacts of each certificate's callsign go with it; those with no
     * callsign of one's own recorded go with [fallback] (the station in work, if it has a certificate). The second
     * value: contacts of callsigns without a certificate, left out.
     */
    fun byCertificate(list: List<Qso>, certCalls: List<String>, fallback: String): Pair<Map<String, List<Qso>>, Int> {
        val calls = certCalls.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
        val home = fallback.trim().uppercase().takeIf { it in calls } ?: calls.firstOrNull()
        val out = LinkedHashMap<String, MutableList<Qso>>()
        var skipped = 0
        for (q in list) {
            val c = q.myCall.trim().uppercase().ifEmpty { home.orEmpty() }
            if (c in calls) out.getOrPut(c) { mutableListOf() } += q else skipped++
        }
        return out to skipped
    }

    /**
     * An account belongs to one callsign: only the contacts made under [call] (or with no callsign of one's own recorded)
     * go to it; the second value is how many were left out. A blank [call] takes everything.
     */
    fun forAccount(list: List<Qso>, call: String): Pair<List<Qso>, Int> {
        val c = call.trim().uppercase()
        if (c.isEmpty()) return list to 0
        val (ok, other) = list.partition { it.myCall.isBlank() || it.myCall.trim().equals(c, ignoreCase = true) }
        return ok to other.size
    }

    /** LoTW signs a location at a time: the contacts by the locator they were made from ([fallback] when none), one result. */
    suspend fun byLocator(list: List<Qso>, fallback: String, send: suspend (String, List<Qso>) -> UploadResult): UploadResult {
        val parts = list.groupBy { it.myLocator.ifBlank { fallback } }.map { (loc, part) -> send(loc, part) }
        return UploadResult(parts.flatMap { it.sent }, parts.sumOf { it.duplicates }, parts.mapNotNull { it.error }.firstOrNull())
    }
}

object OnlineLogs {
    private val UPLOAD_FIELDS = OnlineLog.FIELDS

    /** One contact as an ADIF record for a service: our own APP_ fields and upload marks stay home. */
    fun record(q: Qso): String = buildString {
        for ((k, v) in Adif.fields(q)) {
            if (k.startsWith("APP_") || k in UPLOAD_FIELDS) continue
            append('<').append(k).append(':').append(v.toByteArray(Charsets.UTF_8).size).append('>').append(v)
        }
        append("<EOR>\n")
    }

    /** A whole ADIF file (UTF-8) for services that take a file. */
    fun file(list: List<Qso>, extra: (Qso) -> String = { "" }): String = buildString {
        append("QSO-LOG upload\n<ADIF_VER:5>3.1.4<PROGRAMID:7>QSO-LOG<EOH>\n")
        for (q in list.sortedBy { it.timeUtc }) append(record(q).removeSuffix("<EOR>\n")).append(extra(q)).append("<EOR>\n")
    }

    // ---------- QRZ.com Logbook: https://www.qrz.com/docs/logbook/QRZLogbookAPI.html ----------

    /** Parses "RESULT=OK&LOGID=…" style answers. */
    fun parseQrzCom(body: String): Map<String, String> = body.trim().split('&').mapNotNull {
        val i = it.indexOf('='); if (i <= 0) null else it.substring(0, i).uppercase() to it.substring(i + 1)
    }.toMap()

    /** Inserts each contact; a duplicate counts as sent (the logbook already has it). Stops at a key problem. */
    suspend fun uploadQrzCom(apiKey: String, list: List<Qso>, agent: String): UploadResult = withContext(Dispatchers.IO) {
        val sent = mutableListOf<Qso>(); var dupes = 0
        for (q in list) {
            val answer = try {
                parseQrzCom(post("https://logbook.qrz.com/api", form("KEY" to apiKey.trim(), "ACTION" to "INSERT", "ADIF" to record(q)), agent).second)
            } catch (e: Exception) {
                return@withContext UploadResult(sent, dupes, netError("QRZ.com", e))
            }
            val result = answer["RESULT"]?.uppercase()
            val reason = answer["REASON"].orEmpty()
            when {
                result == "OK" || result == "REPLACE" -> sent += q
                reason.contains("duplicate", ignoreCase = true) -> { sent += q; dupes++ }
                result == "AUTH" -> return@withContext UploadResult(sent, dupes, tr("QRZ.com не принял API-ключ: %s", reason.ifBlank { "AUTH" }))
                else -> return@withContext UploadResult(sent, dupes, tr("QRZ.com: %s (%s)", reason.ifBlank { result ?: "?" }, q.call))
            }
        }
        UploadResult(sent, dupes, null)
    }

    // ---------- eQSL: https://www.eqsl.cc/qslcard/ImportADIF.txt ----------

    /** The "Result: 3 out of 4 records added", the duplicates and the first "Error: …" of the ImportADIF answer. */
    data class EqslAnswer(val added: Int?, val duplicates: Int, val error: String?)

    fun parseEqsl(html: String): EqslAnswer {
        val text = html.replace(Regex("<[^>]+>"), "\n")
        val added = Regex("Result:\\s*(\\d+)\\s+out of\\s+(\\d+)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.toIntOrNull()
        val dupes = Regex("Duplicate", RegexOption.IGNORE_CASE).findAll(text).count()
        val error = Regex("Error:\\s*([^\\n]+)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
        return EqslAnswer(added, dupes, error)
    }

    /** The file goes as a form upload; a duplicate counts as sent (eQSL already has the contact). */
    suspend fun uploadEqsl(user: String, password: String, nickname: String, list: List<Qso>, agent: String): UploadResult = withContext(Dispatchers.IO) {
        val nick = nickname.trim()
        val adif = file(list) { if (nick.isEmpty()) "" else "<APP_EQSL_QTH_NICKNAME:${nick.toByteArray(Charsets.UTF_8).size}>$nick" }
        val (body, type) = multipart(listOf("EQSL_USER" to user.trim(), "EQSL_PSWD" to password), "Filename", "qsolog.adi", adif.toByteArray(Charsets.UTF_8))
        val (code, page) = try {
            post("https://www.eqsl.cc/qslcard/ImportADIF.cfm", body, agent, type)
        } catch (e: Exception) {
            return@withContext UploadResult(emptyList(), 0, netError("eQSL", e))
        }
        if (code != 200) return@withContext UploadResult(emptyList(), 0, tr("eQSL ответил %s, попробуйте позже", code))
        val a = parseEqsl(page)
        when {
            // A wrong login is an "Error:" with no "Result:"; per-record warnings (duplicates) come with a result.
            a.added == null -> UploadResult(emptyList(), 0, tr("eQSL: %s", a.error ?: tr("неожиданный ответ сервера")))
            // Records after a failing one are not taken: then only the added ones (and the duplicates) count as sent.
            a.error != null -> UploadResult(list.sortedBy { it.timeUtc }.take(a.added + a.duplicates), a.duplicates, tr("eQSL: %s", a.error))
            else -> UploadResult(list, a.duplicates, null)
        }
    }

    // ---------- HTTP ----------

    /** A multipart form with [fields] and one file; returns the body and its Content-Type. */
    internal fun multipart(fields: List<Pair<String, String>>, fileField: String, fileName: String, content: ByteArray): Pair<ByteArray, String> {
        val boundary = "qsolog" + System.nanoTime()
        val out = ByteArrayOutputStream()
        for ((name, value) in fields) out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
        out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$fileField\"; filename=\"$fileName\"\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
        out.write(content)
        out.write("\r\n--$boundary--\r\n".toByteArray())
        return out.toByteArray() to "multipart/form-data; boundary=$boundary"
    }

    internal fun get(url: String, agent: String): Pair<Int, ByteArray> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 120_000
            conn.setRequestProperty("User-Agent", agent)
            val code = conn.responseCode
            val bytes = (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
            return code to bytes
        } finally {
            conn.disconnect()
        }
    }

    private fun form(vararg p: Pair<String, String>): ByteArray =
        p.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }.toByteArray()

    private fun post(url: String, body: ByteArray, agent: String, type: String = "application/x-www-form-urlencoded"): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("User-Agent", agent)
            conn.setRequestProperty("Content-Type", type)
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    internal fun netError(service: String, e: Exception) = when (e) {
        is java.net.UnknownHostException -> tr("Нет интернета: не удаётся связаться с %s", service)
        is java.net.SocketTimeoutException -> tr("%s не ответил вовремя", service)
        else -> tr("Нет связи с %s: %s", service, e.message ?: e.javaClass.simpleName)
    }
}
