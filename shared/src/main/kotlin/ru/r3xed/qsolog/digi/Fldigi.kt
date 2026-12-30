package ru.r3xed.qsolog.digi

import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.data.Adif
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.tr
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Contacts from fldigi (RTTY, PSK31, Olivia…) through its XML-RPC server, on by default. The computer only. */
data class FldigiConfig(
    val enabled: Boolean = false,
    val host: String = "127.0.0.1",
    val port: Int = DEFAULT_PORT,
    /** The callsign put in fldigi's Call field opens the new card for that station. */
    val openCard: Boolean = false,
) {
    fun toMap(): Map<String, String> = mapOf(
        "fldigi_enabled" to enabled.toString(), "fldigi_host" to host, "fldigi_port" to port.toString(), "fldigi_open_card" to openCard.toString(),
    )

    companion object {
        const val DEFAULT_PORT = 7362

        fun fromMap(m: Map<String, String?>): FldigiConfig {
            val d = FldigiConfig()
            return FldigiConfig(
                enabled = m["fldigi_enabled"]?.toBooleanStrictOrNull() ?: d.enabled,
                host = m["fldigi_host"]?.trim()?.ifBlank { null } ?: d.host,
                port = m["fldigi_port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: d.port,
                openCard = m["fldigi_open_card"]?.toBooleanStrictOrNull() ?: d.openCard,
            )
        }

        val KEYS = FldigiConfig().toMap().keys
    }
}

/** The few calls of fldigi's XML-RPC the log needs (seen on fldigi 4.2.13): no parameters, one value back. */
class FldigiClient(private val host: String, private val port: Int, private val timeoutMs: Int = 3000) {
    /** The last record of fldigi's logbook as ADIF, "" — the logbook is empty. */
    fun lastRecord(): String = call("logbook.last_record")
    /** The Call field of its window. */
    fun callField(): String = call("log.get_call").trim().uppercase()
    fun modem(): String = call("modem.get_name").trim()
    fun version(): String = call("fldigi.name_version").trim()

    fun call(method: String): String {
        val c = URL("http", host, port, "/RPC2").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "text/xml")
            c.outputStream.use { it.write("<?xml version=\"1.0\"?><methodCall><methodName>$method</methodName><params></params></methodCall>".toByteArray()) }
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return value(c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8))
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private val VALUE = Regex("<value>\\s*(?:<(string|double|int|i4|boolean)>(.*?)</\\1>|<\\w+/>|(.*?))\\s*</value>", RegexOption.DOT_MATCHES_ALL)

        /** The single value of an answer; a fault (no such method) is an error. */
        fun value(xml: String): String {
            if ("<fault>" in xml) throw IOException(tr("fldigi не знает этой команды: нужна версия новее"))
            val m = VALUE.find(xml) ?: throw IOException(tr("Это не ответ fldigi"))
            return unescape(m.groupValues[2].ifEmpty { m.groupValues[3] })
        }

        private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
            .replace(Regex("&#(x?)([0-9A-Fa-f]+);")) { m -> m.groupValues[2].toInt(if (m.groupValues[1].isEmpty()) 10 else 16).let { String(Character.toChars(it)) } }
            .replace("&amp;", "&")

        /** fldigi's record as a contact of the log: BPSK31 and the like as the log names them. */
        fun qso(record: String): Qso? {
            // Fields nobody filled come as zeros: the power 0, the contest number 000.
            val r = Adif.parseRecords(("<EOH>" + record).toByteArray(), Charsets.UTF_8).firstOrNull()
                ?.filterNot { (k, v) -> k in setOf("TX_PWR", "STX", "SRX") && v.trim().all { it == '0' } } ?: return null
            return Adif.toQso(r)?.let { q -> q.copy(freqMhz = q.freqMhz.toBigDecimalOrNull()?.movePointRight(6)?.toLong()?.takeIf { it > 0 }?.let { CatFormat.mhz(it) } ?: q.freqMhz) }
                ?.let { q -> if (q.band.isEmpty()) q.copy(band = q.freqMhz.toDoubleOrNull()?.let { bandForFreq(it) }.orEmpty()) else q }
        }

        /** The log's mode for a modem of fldigi, "" — the log has no name for it. */
        fun mode(modem: String): String = modem.uppercase().let {
            when {
                it == "BPSK31" || it == "QPSK31" -> "PSK31"
                it.startsWith("RTTY") -> "RTTY"
                it.startsWith("CW") -> "CW"
                it.startsWith("OLIVIA") || it.startsWith("OL ") -> "OLIVIA"
                else -> ""
            }
        }
    }
}

/**
 * Asks fldigi every [pollMs] on its own thread: a new last record of its logbook goes to [onLogged], a new callsign in
 * its window to [onDx] (callsign, the log's mode or ""). fldigi has no way to tell by itself. The record found at the
 * start is an old one and is not taken; nor is one made long ago (fldigi's logbook sorted another way has another last).
 */
class FldigiListener(
    private val config: FldigiConfig,
    private val onStatus: (DigiStatus) -> Unit,
    private val onLogged: (List<Qso>, String) -> Unit,
    private val onDx: (String, String) -> Unit = { _, _ -> },
    private val pollMs: Long = 1000,
    private val retryMs: Long = 5000,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread(::loop, "fldigi").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }

    private fun loop() {
        val client = FldigiClient(config.host, config.port)
        // Kept over a lost connection: what was logged while fldigi was out of reach is still taken.
        var last: String? = null
        var dx: String? = null
        var seen: String? = null
        while (running) {
            try {
                val name = client.version()
                if (last == null) last = client.lastRecord()
                onStatus(DigiStatus.Listening(config.port, name.ifBlank { "fldigi" }, clock()))
                while (running) {
                    val rec = client.lastRecord()
                    if (rec != last) {
                        last = rec
                        val q = FldigiClient.qso(rec)
                        if (q != null && kotlin.math.abs(clock() - q.timeUtc) < FRESH_MS) onLogged(listOf(q), "fldigi")
                    }
                    if (config.openCard) {
                        val now = client.callField()
                        // Typed by hand it comes letter by letter: taken once it stays the same.
                        if (now != dx && (dx == null || now == seen)) {
                            // What stood in the field at the start is not a new choice.
                            if (dx != null) onDx(now, if (now.isEmpty()) "" else FldigiClient.mode(client.modem()))
                            dx = now
                        }
                        seen = now
                    }
                    Thread.sleep(pollMs)
                }
            } catch (e: InterruptedException) {
                break
            } catch (e: Exception) {
                if (!running) break
                onStatus(DigiStatus.Failed(if (e is java.net.ConnectException) tr("fldigi не запущен (порт %s)", config.port) else e.message?.ifBlank { null } ?: e.javaClass.simpleName))
                try { Thread.sleep(retryMs) } catch (e: InterruptedException) { break }
            }
        }
        onStatus(DigiStatus.Off)
    }

    private companion object {
        /** A contact begun within a day of now is a new one: long ones and a clock some hours off (local time for UTC) fit. */
        const val FRESH_MS = 24 * 3_600_000L
    }
}
