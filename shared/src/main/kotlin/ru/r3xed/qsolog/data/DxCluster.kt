package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.concurrent.Executors

/** A station on the air reported to the DX cluster: [khz] as spotted, [timeUtc] of the spot, ms. */
data class DxSpot(val khz: Double, val call: String, val spotter: String, val comment: String, val timeUtc: Long) {
    val hz: Long get() = Math.round(khz * 1000)
    val band: String? get() = bandForFreq(khz / 1000)
    /** The log's mode: named in the comment, otherwise by where on the band the spot is. */
    val mode: String get() = DxCluster.mode(khz, comment)
}

/** How a spot stands against the log, the most interesting first. */
enum class DxMark { NEW_COUNTRY, NEW_REGION, NEW_RDA, NEW_BAND, NEW_MODE, WORKED, NONE }

/** The DX cluster settings: the same keys (dxc_*) on the phone and the computer. */
data class DxClusterConfig(
    /**
     * host:port of a DXSpider, AR-Cluster or CC Cluster node, or of the Reverse Beacon Network: the main one — commands
     * and one's own spots go there.
     */
    val server: String = DxCluster.SERVERS.first().first,
    /** The callsign to log in with; empty — the station's own. */
    val login: String = "",
    /** A tap on a spot also tunes the radio (when CAT is on). */
    val tune: Boolean = true,
    /** Spots older than this leave the list, minutes ([KEEP_RANGE]: any the user types, up to a week). */
    val keepMinutes: Int = 30,
    /** Servers connected at the same time as [server]: an ordinary node and one's own CW Skimmer (wish 08.12.2026). */
    val extra: List<String> = emptyList(),
    /** One's own addresses, kept in the list of servers beside [DxCluster.SERVERS]: host:port to what it is (may be empty). */
    val custom: List<Pair<String, String>> = emptyList(),
    /** The newest spots stay in sight: the list goes back to the top when one comes (off — it stays where it was scrolled). */
    val follow: Boolean = true,
) {
    val host: String get() = server.substringBeforeLast(':').trim()
    val port: Int get() = server.substringAfterLast(':', "").trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: 23

    /** Every server to connect to, the main one first. */
    val servers: List<String> get() = (listOf(server) + extra).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** The list in the settings: the offered nodes, then one's own. */
    val known: List<Pair<String, String>> get() = DxCluster.SERVERS + custom.filter { (a, _) -> DxCluster.SERVERS.none { it.first == a } }

    /** [address] connected or not; the main one off — the next one on becomes the main. At least one stays on. */
    fun switch(address: String, on: Boolean): DxClusterConfig {
        val now = servers
        return if (on) {
            if (address in now) this else copy(extra = (extra + address).distinct())
        } else {
            val rest = now - address
            if (rest.isEmpty()) this else copy(server = rest.first(), extra = rest.drop(1))
        }
    }

    /** [address] becomes the main server (commands and one's own spots), the old main stays connected. */
    fun makeMain(address: String): DxClusterConfig {
        val all = listOf(address) + servers.filter { it != address }
        return copy(server = all.first(), extra = all.drop(1))
    }

    /** One's own address added to the list and connected; a name helps to tell it (e.g. "CW Skimmer"). */
    fun addCustom(address: String, name: String): DxClusterConfig {
        val a = DxCluster.address(address) ?: return this
        val list = custom.filter { it.first != a } + (a to name.trim())
        return copy(custom = if (DxCluster.SERVERS.any { it.first == a }) custom else list).switch(a, true)
    }

    /** One's own address out of the list, disconnected too (unless it is the only one left). */
    fun removeCustom(address: String): DxClusterConfig = copy(custom = custom.filter { it.first != address }).switch(address, false)

    fun toMap(): Map<String, String> = mapOf(
        "dxc_server" to server, "dxc_login" to login, "dxc_tune" to tune.toString(), "dxc_keep" to keepMinutes.toString(),
        "dxc_extra" to extra.joinToString(" "),
        "dxc_custom" to custom.joinToString(";") { (a, n) -> a + "|" + n.replace(';', ',').replace('|', '/') },
        "dxc_follow" to follow.toString(),
    )

    companion object {
        fun fromMap(m: Map<String, String?>): DxClusterConfig {
            val d = DxClusterConfig()
            val server = m["dxc_server"]?.trim()?.ifBlank { null } ?: d.server
            val custom = m["dxc_custom"].orEmpty().split(';').mapNotNull { e ->
                val a = DxCluster.address(e.substringBefore('|')) ?: return@mapNotNull null
                a to e.substringAfter('|', "").trim()
            }.distinctBy { it.first }
            // The address typed in "Свой сервер" before 3.4 (08.12): kept in the list as one's own.
            val known = DxCluster.SERVERS.map { it.first } + custom.map { it.first }
            val own = if (server !in known) listOf(server to "") else emptyList()
            return DxClusterConfig(
                server = server,
                login = m["dxc_login"]?.trim()?.uppercase() ?: d.login,
                tune = m["dxc_tune"]?.toBooleanStrictOrNull() ?: d.tune,
                keepMinutes = m["dxc_keep"]?.toIntOrNull()?.takeIf { it in KEEP_RANGE } ?: d.keepMinutes,
                extra = m["dxc_extra"].orEmpty().split(' ', ';', ',').mapNotNull { DxCluster.address(it) }.filter { it != server }.distinct(),
                custom = custom + own,
                follow = m["dxc_follow"]?.toBooleanStrictOrNull() ?: d.follow,
            )
        }

        val KEYS = DxClusterConfig().toMap().keys

        /** "Хранить споты": the chips; any other time is typed in the field beside them. */
        val KEEP_PRESETS = listOf(15, 30, 60, 120)
        val KEEP_RANGE = 1..10_080
    }
}

sealed interface DxStatus {
    data object Off : DxStatus
    data class Connecting(val server: String) : DxStatus
    data class Connected(val server: String) : DxStatus
    data class Failed(val message: String) : DxStatus
}

object DxCluster {
    /** Nodes offered in the settings: host:port and what it is. The first is the default. */
    val SERVERS = listOf(
        "db0sue.de:8000" to "DB0SUE, DXSpider (Европа)",
        "dxspider.co.uk:7300" to "GB7DXC, DXSpider (Европа)",
        "dxc.nc7j.com:7373" to "NC7J, AR-Cluster (США)",
        "telnet.reversebeacon.net:7000" to "Reverse Beacon Network (скиммеры CW и RTTY)",
    )

    /** "host:port" as typed ("127.0.0.1:7300", " Skimmer.local : 7300 "); no port — telnet's 23; null — not an address. */
    fun address(typed: String): String? {
        val t = typed.trim().replace(" ", "")
        if (t.isEmpty()) return null
        val host = if (':' in t) t.substringBeforeLast(':') else t
        val port = if (':' in t) t.substringAfterLast(':').toIntOrNull()?.takeIf { it in 1..65535 } ?: return null else 23
        if (host.isEmpty() || !host.all { it.isLetterOrDigit() || it in ".-_[]:" }) return null
        return "$host:$port"
    }

    /**
     * The status of several servers at once: connected — those that are (their names joined), otherwise the main one's
     * (the first of [servers]) or the first that is not off.
     */
    fun combine(servers: List<String>, each: Map<String, DxStatus>): DxStatus {
        val on = servers.filter { each[it] is DxStatus.Connected }
        if (on.isNotEmpty()) return DxStatus.Connected(on.joinToString(" + "))
        val main = servers.firstOrNull()?.let { each[it] }
        if (main != null && main != DxStatus.Off) return main
        return servers.mapNotNull { each[it] }.firstOrNull { it != DxStatus.Off } ?: DxStatus.Off
    }

    // "DX de ND4X:      18100.0  6W1SU        FT8 -12 dB                     2058Z" (RBN: "DX de DL8LAS-#: …", a locator may follow the time)
    private val LIVE = Regex("""^DX de ([A-Z0-9/#\-]+):?\s+(\d+(?:\.\d+)?)\s+([A-Z0-9/]+)\s*(.*?)\s*(\d{4})Z(?:\s+\S+)?\s*$""", RegexOption.IGNORE_CASE)
    // sh/dx: " 18100.0  6W1SU       30-Oct-2026 2058Z  FT8                          <ND4X>"
    private val LISTED = Regex("""^\s*(\d+\.\d+)\s+([A-Z0-9/]+)\s+(\d{1,2})-([A-Za-z]{3})-(\d{4})\s+(\d{4})Z\s*(.*?)\s*<([^>]+)>\s*$""", RegexOption.IGNORE_CASE)
    private val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

    /** A spot from a line the node sent, or null for anything else (greetings, prompts, announcements). */
    fun parse(line: String, now: Long = System.currentTimeMillis()): DxSpot? {
        val text = line.trimEnd()
        LIVE.find(text)?.let { m ->
            val (spotter, khz, call, comment, hhmm) = m.destructured
            val k = khz.toDoubleOrNull()?.takeIf { it > 100 } ?: return null
            return DxSpot(k, call.uppercase(), spotter.uppercase().removeSuffix("-#"), comment.trim(), timeToday(hhmm, now))
        }
        LISTED.find(text)?.let { m ->
            val (khz, call, day, mon, year, hhmm, comment, spotter) = m.destructured
            val k = khz.toDoubleOrNull()?.takeIf { it > 100 } ?: return null
            val month = MONTHS.indexOf(mon.uppercase()) + 1
            if (month == 0) return null
            val t = runCatching {
                LocalDate.of(year.toInt(), month, day.toInt()).atTime(LocalTime.of(hhmm.take(2).toInt(), hhmm.drop(2).toInt()))
                    .toInstant(ZoneOffset.UTC).toEpochMilli()
            }.getOrNull() ?: return null
            return DxSpot(k, call.uppercase(), spotter.uppercase().removeSuffix("-#"), comment.trim(), t)
        }
        return null
    }

    /** HHMM of today, UTC; a time a little ahead of the clock is yesterday's (spots around midnight). */
    private fun timeToday(hhmm: String, now: Long): Long {
        val h = hhmm.take(2).toIntOrNull() ?: return now
        val m = hhmm.drop(2).toIntOrNull() ?: return now
        if (h > 23 || m > 59) return now
        val today = java.time.Instant.ofEpochMilli(now).atOffset(ZoneOffset.UTC).toLocalDate()
        val t = today.atTime(h, m).toInstant(ZoneOffset.UTC).toEpochMilli()
        return if (t > now + 10 * 60_000) t - 86_400_000 else t
    }

    private val COMMENT_MODES = listOf(
        "FT8" to "FT8", "FT4" to "FT4", "CW" to "CW", "SSB" to "SSB", "USB" to "SSB", "LSB" to "SSB", "RTTY" to "RTTY",
        "PSK31" to "PSK31", "PSK" to "PSK31", "JS8" to "JS8", "Q65" to "Q65", "SSTV" to "SSTV", "FM" to "FM", "AM" to "AM",
    )

    /** CW below, then the data segment, then phone; kHz. */
    private class Plan(val cwTop: Double, val phone: Double)

    private val PLANS = mapOf(
        "160m" to Plan(1838.0, 1843.0), "80m" to Plan(3570.0, 3600.0), "60m" to Plan(5354.0, 5354.0),
        "40m" to Plan(7040.0, 7060.0), "30m" to Plan(10_140.0, 10_150.0), "20m" to Plan(14_070.0, 14_101.0),
        "17m" to Plan(18_095.0, 18_111.0), "15m" to Plan(21_070.0, 21_151.0), "12m" to Plan(24_915.0, 24_931.0),
        "10m" to Plan(28_070.0, 28_300.0), "6m" to Plan(50_100.0, 50_300.0), "2m" to Plan(144_150.0, 144_150.0),
    )

    fun mode(khz: Double, comment: String): String {
        val words = comment.uppercase().split(Regex("[^A-Z0-9]+"))
        COMMENT_MODES.firstOrNull { (w, _) -> w in words }?.let { return it.second }
        val band = bandForFreq(khz / 1000) ?: return "SSB"
        // A digital spot is the dial frequency plus the audio offset: 0–3 kHz above the calling frequency.
        for (m in listOf("FT8", "FT4")) {
            val f = ru.r3xed.qsolog.cat.BandPlan.freq(band, m)?.let { it / 1000.0 } ?: continue
            if (khz >= f - 0.1 && khz <= f + 3.2) return m
        }
        val p = PLANS[band] ?: return if (band == "70cm" && khz >= 433_000) "FM" else "SSB"
        return when {
            khz < p.cwTop -> "CW"
            khz < p.phone -> "DIGI"
            band == "2m" && khz >= 145_200 -> "FM"
            band == "10m" && khz >= 29_500 -> "FM"
            else -> "SSB"
        }
    }

    /** CW, phone or data: the "new mode" mark and the chips of the list go by these. */
    fun group(mode: String): String = when (mode.uppercase()) {
        "CW" -> "CW"
        "SSB", "AM", "FM", "USB", "LSB" -> "SSB"
        else -> "DIGI"
    }

    /**
     * [spot] added to [list] (newest first): the same station on the same frequency (±1 kHz) is replaced, spots older
     * than [keepMs] go.
     */
    /** The list never holds more: a long "Хранить споты" on a busy node (RBN) would grow without end. */
    const val MAX_SPOTS = 2000

    fun merge(list: List<DxSpot>, spot: DxSpot, now: Long = System.currentTimeMillis(), keepMs: Long = 30 * 60_000L): List<DxSpot> {
        if (spot.timeUtc < now - keepMs) return list
        val rest = list.filter { it.timeUtc >= now - keepMs && !(it.call == spot.call && kotlin.math.abs(it.khz - spot.khz) <= 1.0) }
        return (rest + spot).sortedByDescending { it.timeUtc }.take(MAX_SPOTS)
    }

    /** The last characters of what the node has sent ask for the callsign. */
    fun isLoginPrompt(tail: String): Boolean {
        val t = tail.trimEnd().lowercase()
        return t.endsWith("login:") || t.endsWith("call:") || t.endsWith("callsign:") || t.endsWith("your callsign") ||
            t.endsWith("enter your call")
    }
}

/** What the log has: countries, countries on bands and in modes, and callsigns on bands. */
class DxLogIndex(qsos: List<Qso>) {
    private val entities = HashSet<String>()
    private val entityBand = HashSet<String>()
    private val entityGroup = HashSet<String>()
    private val callBand = HashSet<String>()
    /** Regions of Russia worked (by the callsign's letter after the digit): a spot from another one is "новая область". */
    private val regions = HashSet<String>()
    /** Districts worked (RDA): a spot that names another one in its comment is "новый RDA". */
    private val districts = HashSet<String>()

    init {
        for (q in qsos) {
            RussianRegions.of(q.call)?.let { regions += it.rda }
            Rda.of(q)?.let { districts += it }
            val e = Cty.lookup(q.call)?.entity?.name
            val band = q.band.lowercase()
            callBand += q.call.uppercase() + "|" + band
            if (e != null) {
                entities += e
                entityBand += "$e|$band"
                entityGroup += e + "|" + DxCluster.group(q.mode)
            }
        }
    }

    fun mark(s: DxSpot): DxMark {
        val band = s.band ?: return DxMark.NONE
        if (s.call.uppercase() + "|" + band in callBand) {
            // An expedition moves on: the same callsign from a district not worked yet is worth a call.
            val moved = RussianRegions.of(s.call) != null && Rda.inText(s.comment)?.let { it !in districts } == true
            return if (moved) DxMark.NEW_RDA else DxMark.WORKED
        }
        val e = Cty.lookup(s.call)?.entity?.name ?: return DxMark.NONE
        return when {
            e !in entities -> DxMark.NEW_COUNTRY
            RussianRegions.of(s.call)?.rda?.let { it !in regions } == true -> DxMark.NEW_REGION
            RussianRegions.of(s.call) != null && Rda.inText(s.comment)?.let { it !in districts } == true -> DxMark.NEW_RDA
            "$e|$band" !in entityBand -> DxMark.NEW_BAND
            e + "|" + DxCluster.group(s.mode) !in entityGroup -> DxMark.NEW_MODE
            else -> DxMark.NONE
        }
    }
}

/**
 * The telnet connection to a node, on its own thread: logs in as [login], asks for the last spots, then reports each
 * spot to [onSpot] and every other line to [onLine] (from that thread). A dropped connection is made again every
 * [retryMs] until [stop].
 */
class DxClusterClient(
    private val config: DxClusterConfig,
    private val login: String,
    private val onStatus: (DxStatus) -> Unit,
    private val onSpot: (DxSpot) -> Unit,
    private val onLine: (String) -> Unit = {},
    private val retryMs: Long = 15_000,
) {
    @Volatile private var running = false
    @Volatile private var socket: Socket? = null
    @Volatile private var out: OutputStream? = null
    private var thread: Thread? = null
    /** Writes go through one background thread: the caller may be the UI thread. */
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "DX cluster out").apply { isDaemon = true } }

    fun start() {
        if (running) return
        running = true
        thread = Thread(::loop, "DX cluster").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        runCatching { socket?.close() }
        thread?.interrupt()
        writer.shutdownNow()
        onStatus(DxStatus.Off)
    }

    /** A command or a spot ("DX 14025 UA3DEMO tnx"); false when not connected. */
    fun send(line: String): Boolean {
        val o = out ?: return false
        writer.execute { runCatching { o.write((line.trim() + "\r\n").toByteArray(Charsets.ISO_8859_1)); o.flush() } }
        return true
    }

    private fun loop() {
        while (running) {
            val name = config.server
            onStatus(DxStatus.Connecting(name))
            try {
                Socket().use { s ->
                    socket = s
                    // The screenshot generator puts a made-up node in place of the configured one (qsolog.dxcluster.connect).
                    val stand = System.getProperty("qsolog.dxcluster.connect")
                    val addr = if (stand != null) InetSocketAddress(stand.substringBeforeLast(':'), stand.substringAfterLast(':').toInt())
                    else InetSocketAddress(config.host, config.port)
                    s.connect(addr, 10_000)
                    s.soTimeout = 0
                    out = s.getOutputStream()
                    session(s.getInputStream(), name)
                }
                if (running) onStatus(DxStatus.Failed(tr("Сервер %s закрыл соединение", name)))
            } catch (e: Exception) {
                if (running) onStatus(DxStatus.Failed(error(e, name)))
            } finally {
                out = null
                socket = null
            }
            if (!running) break
            try {
                Thread.sleep(retryMs)
            } catch (_: InterruptedException) {
                break
            }
        }
    }

    private fun session(input: InputStream, name: String) {
        val line = StringBuilder()
        var loggedIn = false
        var asked = false
        // Some nodes greet only after a key: the callsign is sent anyway if no prompt has come in a few seconds.
        val started = System.currentTimeMillis()
        while (running) {
            if (!loggedIn && input.available() == 0 && System.currentTimeMillis() - started > 6000) {
                send(login); loggedIn = true
            }
            if (input.available() == 0 && !loggedIn) {
                Thread.sleep(100)
                continue
            }
            val b = input.read()
            if (b < 0) return
            val c = b.toChar()
            when {
                // Telnet negotiation (IAC …): skipped, the nodes work without it.
                b == 255 -> { input.read(); input.read() }
                c == '\n' -> {
                    val text = line.toString().trimEnd('\r')
                    line.setLength(0)
                    val spot = DxCluster.parse(text)
                    if (spot != null) {
                        onSpot(spot)
                        if (!asked) { asked = true; onStatus(DxStatus.Connected(name)) }
                    } else if (text.isNotBlank()) onLine(text)
                    // The node's prompt after the login ("UA3DEMO de DB0SUE 30-Oct 2101Z dxspider >"): ask for the recent spots.
                    if (loggedIn && !asked && text.contains(" de ", ignoreCase = true) && text.trimEnd().endsWith(">")) {
                        asked = true
                        onStatus(DxStatus.Connected(name))
                        send("sh/dx 30")
                    }
                }
                else -> {
                    if (b >= 32 || c == '\t') line.append(c)
                    if (!loggedIn && DxCluster.isLoginPrompt(line.toString())) {
                        onLine(line.toString().trim())
                        line.setLength(0)
                        send(login)
                        loggedIn = true
                    } else if (loggedIn && !asked && line.endsWith(">") && line.contains(" de ", ignoreCase = true)) {
                        // The prompt comes without a line end.
                        onLine(line.toString().trim())
                        line.setLength(0)
                        asked = true
                        onStatus(DxStatus.Connected(name))
                        send("sh/dx 30")
                    }
                }
            }
        }
    }

    private fun error(e: Exception, name: String) = when (e) {
        is java.net.UnknownHostException -> tr("Нет интернета или сервер %s не найден", name)
        is java.net.SocketTimeoutException -> tr("Сервер %s не отвечает", name)
        is java.net.ConnectException -> tr("Сервер %s не принимает подключение", name)
        else -> tr("Связь с %s прервалась: %s", name, e.message ?: e.javaClass.simpleName)
    }
}

/**
 * Connections to every server of [DxClusterConfig.servers] at once (wish 08.12.2026: an ordinary node and one's own
 * CW Skimmer): the spots of all go to [onSpot] ([DxCluster.merge] makes one of the same station on the same frequency),
 * [onStatus] gets the status of them all ([DxCluster.combine]), [onEach] — of each one. The lines of a server other than
 * the main one come to [onLine] with its address in brackets.
 */
class DxClusterGroup(
    private val login: String,
    private val onStatus: (DxStatus) -> Unit,
    private val onSpot: (DxSpot) -> Unit,
    private val onLine: (String) -> Unit = {},
    private val onEach: (String, DxStatus) -> Unit = { _, _ -> },
    private val retryMs: Long = 15_000,
) {
    private val clients = java.util.concurrent.ConcurrentHashMap<String, DxClusterClient>()
    private val statuses = java.util.concurrent.ConcurrentHashMap<String, DxStatus>()
    @Volatile private var order: List<String> = emptyList()
    @Volatile private var running = false

    /** Connects to the servers of [config] and lets go of those no longer in it; may be called again with new settings. */
    @Synchronized
    fun start(config: DxClusterConfig) {
        running = true
        order = config.servers
        (clients.keys - order.toSet()).forEach { a -> clients.remove(a)?.stop(); statuses.remove(a) }
        for (a in order) if (!clients.containsKey(a)) {
            val c = DxClusterClient(
                config.copy(server = a, extra = emptyList()), login,
                onStatus = { st -> if (running && clients[a] != null) { statuses[a] = st; onEach(a, st); report() } },
                onSpot = { if (running) onSpot(it) },
                onLine = { l -> if (running) onLine(if (a == order.firstOrNull() || order.size < 2) l else "[$a] $l") },
                retryMs = retryMs,
            )
            clients[a] = c
            c.start()
        }
        report()
    }

    @Synchronized
    fun stop() {
        running = false
        clients.values.forEach { it.stop() }
        clients.clear()
        statuses.clear()
        onStatus(DxStatus.Off)
    }

    /** Each server's status, the main one first. */
    fun each(): List<Pair<String, DxStatus>> = order.map { it to (statuses[it] ?: DxStatus.Off) }

    /** A command or one's own spot: to the main server, or (it not connected) to the first one connected. */
    fun send(line: String): Boolean {
        val list = order
        val to = list.firstOrNull { statuses[it] is DxStatus.Connected } ?: list.firstOrNull()
        return to?.let { clients[it]?.send(line) } ?: false
    }

    private fun report() {
        if (running) onStatus(DxCluster.combine(order, statuses))
    }
}
