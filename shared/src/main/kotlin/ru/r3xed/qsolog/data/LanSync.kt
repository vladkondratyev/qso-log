package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The log exchanged between two devices of one local network (Wi-Fi), without Google: one device waits ([LanSyncHost]),
 * shows its address and a one-time code; the other connects ([LanSync.connect]) with them. Afterwards both logs hold
 * the same contacts: the newer change of a contact wins (its UUID and change time, as in the table sync), a deletion
 * travels as a deletion, and the same contact logged on both under different UUIDs (one ADIF imported twice) becomes
 * one — the waiting device's UUID stays.
 *
 * Messages: a 4-byte length and UTF-8 JSON. The code itself never goes over the air: the waiting device sends a random
 * challenge and the other answers with HMAC-SHA256(code, challenge). The contacts travel as plain JSON — a home network.
 *
 *  1. host → {app, version, device, nonce}
 *  2. client → {app, version, device, proof}
 *  3. host → {ok} or {ok:false, error}
 *  4. client → {index: [[uid, updated, key]…], deleted: [[uid, at]…]}
 *  5. host → {remap: {clientUid: hostUid}, columns, rows: [row…] (for the client), deleted: [[uid, at]…], need: [uid…]}
 *  6. client → {columns, rows: [row…] (the needed ones)}
 *  7. host → {ok, sent, received}
 */
object LanSync {
    const val DEFAULT_PORT = 7373
    private const val VERSION = 1
    private const val APP = "QSO-LOG"

    /** A fresh six-digit code. */
    fun newCode(): String = "%06d".format(SecureRandom().nextInt(1_000_000))

    /** What makes two records the same contact when their UUIDs differ: callsign, minute, band, mode. */
    fun key(q: Qso) = q.call.uppercase() + "|" + q.timeUtc / 60_000 + "|" + q.band.lowercase() + "|" + q.mode.uppercase()

    data class Entry(val uid: String, val updated: Long, val key: String)

    /** What the waiting device decided after seeing the other's index. */
    data class Plan(
        /** The other device's UUID → this one's (the same contact). */
        val remap: Map<String, String>,
        /** This device's records the other takes. */
        val send: Set<String>,
        /** The other's records (UUIDs after [remap]) this one takes. */
        val need: Set<String>,
        /** Deletions the other applies. */
        val deleteThere: Map<String, Long>,
        /** Deletions this device applies (the other deleted them later than they were changed here). */
        val deleteHere: Map<String, Long>,
    )

    /** The merge, as the waiting device ("host") works it out: pure, so it is tested without a network. */
    fun plan(host: List<Entry>, hostDeleted: Map<String, Long>, client: List<Entry>, clientDeleted: Map<String, Long>): Plan {
        val hostByUid = host.associateBy { it.uid }
        val clientUids = client.map { it.uid }.toHashSet()
        val hostByKey = HashMap<String, Entry>()
        for (h in host) if (h.uid !in clientUids) hostByKey.putIfAbsent(h.key, h)
        val remap = HashMap<String, String>()
        val send = HashSet<String>()
        val need = HashSet<String>()
        val deleteThere = HashMap<String, Long>()
        val deleteHere = HashMap<String, Long>()
        val matched = HashSet<String>()
        for (c in client) {
            var h = hostByUid[c.uid]
            if (h == null && c.uid !in hostDeleted) {
                h = hostByKey.remove(c.key)
                if (h != null) remap[c.uid] = h.uid
            }
            if (h != null) {
                matched += h.uid
                when {
                    h.updated > c.updated -> send += h.uid
                    c.updated > h.updated -> need += h.uid
                }
            } else {
                val at = hostDeleted[c.uid]
                if (at != null && at >= c.updated) deleteThere[c.uid] = at else need += c.uid
            }
        }
        for (h in host) {
            if (h.uid in matched) continue
            val at = clientDeleted[h.uid]
            if (at != null && at >= h.updated) deleteHere[h.uid] = at else send += h.uid
        }
        return Plan(remap, send, need, deleteThere, deleteHere)
    }

    /** What one exchange did on this device. */
    data class Result(
        val sent: Int,
        val received: Int,
        val deleted: Int,
        /** UUIDs changed or deleted here by the exchange: the cloud sync sends them on (see [SheetSync.sync]). */
        val touched: Set<String>,
        val peer: String,
    )

    // ---------- the device that connects ----------

    /** Connects to [address] ("192.168.1.20" or "192.168.1.20:7373") and exchanges the logs. Blocking; throws with a message for the user. */
    fun connect(address: String, code: String, store: SyncStore, device: String, timeoutMs: Int = 8000): Result {
        val (host, port) = parseAddress(address)
        val s = Socket()
        try {
            s.connect(InetSocketAddress(host, port), timeoutMs)
        } catch (e: IOException) {
            runCatching { s.close() }
            throw SyncException(tr("Нет соединения с %s:%s — на другом устройстве открыт «Принять обмен»? Оба в одной сети Wi-Fi?", host, port))
        }
        s.use { sock ->
            sock.soTimeout = 120_000
            val inp = DataInputStream(sock.getInputStream().buffered())
            val out = DataOutputStream(sock.getOutputStream().buffered())
            val hello = read(inp)
            if (hello["app"] != APP) throw SyncException(tr("По этому адресу не QSO-LOG"))
            val peer = hello["device"]?.toString().orEmpty()
            val nonce = hello["nonce"]?.toString().orEmpty()
            write(out, mapOf("app" to APP, "version" to VERSION, "device" to device, "proof" to proof(code.trim(), nonce)))
            val ok = read(inp)
            if (ok["ok"] != true) throw SyncException(ok["error"]?.toString() ?: tr("Неверный код"))
            val mine = store.changedSince(Long.MIN_VALUE).filter { it.uid.isNotBlank() }
            val myDeleted = store.deletedSince(Long.MIN_VALUE)
            write(out, mapOf(
                "index" to mine.map { listOf(it.uid, it.updatedAt.toString(), key(it)) },
                "deleted" to myDeleted.map { (u, at) -> listOf(u, at.toString()) },
            ))
            val plan = read(inp)
            val touched = HashSet<String>()
            // Same contacts under the other's UUIDs: take them over first, the rows below use them.
            val remap = (plan["remap"] as? Map<*, *>).orEmpty().entries.associate { it.key.toString() to it.value.toString() }
            for ((old, new) in remap) {
                if (store.byUid(new) != null) store.deleteByUid(old) else store.changeUid(old, new)
                touched += new
            }
            var deleted = 0
            for ((uid, at) in pairs(plan["deleted"])) {
                if (store.byUid(uid) != null) { store.deleteByUid(uid); deleted++ }
                store.markDeleted(uid, at)
                touched += uid
            }
            val received = applyRows(store, plan["columns"], plan["rows"], touched)
            val need = (plan["need"] as? List<*>).orEmpty().map { it.toString() }
            val rows = need.mapNotNull { store.byUid(it) }.map { SheetSync.toRow(it) }
            write(out, mapOf("columns" to SheetSync.COLUMNS, "rows" to rows))
            val done = read(inp)
            if (done["ok"] != true) throw SyncException(done["error"]?.toString() ?: tr("Обмен не завершён"))
            return Result(rows.size, received, deleted, touched, peer)
        }
    }

    // ---------- shared pieces ----------

    internal fun proof(code: String, nonce: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(code.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(nonce.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    internal fun sameProof(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    /** Rows of the other device into this log: new ones added, newer ones replace (the voice note stays). */
    internal fun applyRows(store: SyncStore, columns: Any?, rows: Any?, touched: MutableSet<String>): Int {
        val cols = (columns as? List<*>)?.map { it.toString() }.orEmpty()
        var n = 0
        for (r in (rows as? List<*>).orEmpty()) {
            val v = r as? List<*> ?: continue
            val (q, _) = SheetSync.fromRow(cols.indices.associate { i -> cols[i] to (v.getOrNull(i)?.toString() ?: "") }) ?: continue
            val local = store.byUid(q.uid)
            if (local == null) store.insert(q) else store.update(q.copy(id = local.id, audio = local.audio, pendingLookup = false))
            touched += q.uid
            n++
        }
        return n
    }

    internal fun pairs(v: Any?): List<Pair<String, Long>> = (v as? List<*>).orEmpty().mapNotNull { p ->
        val l = p as? List<*> ?: return@mapNotNull null
        val uid = l.getOrNull(0)?.toString() ?: return@mapNotNull null
        val at = l.getOrNull(1)?.toString()?.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
        uid to at
    }

    internal fun write(out: DataOutputStream, m: Map<String, Any?>) {
        val b = MiniJson.encode(m).toByteArray(Charsets.UTF_8)
        out.writeInt(b.size)
        out.write(b)
        out.flush()
    }

    internal fun read(inp: DataInputStream): Map<*, *> {
        val n = inp.readInt()
        if (n < 0 || n > 200_000_000) throw SyncException(tr("Другое устройство ответило непонятно"))
        val b = ByteArray(n)
        inp.readFully(b)
        return MiniJson.parse(b.toString(Charsets.UTF_8)) as? Map<*, *> ?: throw SyncException(tr("Другое устройство ответило непонятно"))
    }

    fun parseAddress(address: String): Pair<String, Int> {
        val a = address.trim()
        val i = a.lastIndexOf(':')
        return if (i > 0 && a.indexOf(':') == i) a.substring(0, i).trim() to (a.substring(i + 1).trim().toIntOrNull() ?: DEFAULT_PORT) else a to DEFAULT_PORT
    }

    internal const val APP_NAME = APP
    internal const val PROTOCOL = VERSION
}

/**
 * «Принять обмен»: waits for one device on [port] (the next free one if it is taken) for up to [waitMs]. One exchange,
 * then it stops; five wrong codes stop it too. [onDone] gets the result or the error; [stop] ends the wait.
 */
class LanSyncHost(
    private val store: SyncStore,
    val code: String,
    private val device: String,
    private val onDone: (Result<LanSync.Result>) -> Unit,
    port: Int = LanSync.DEFAULT_PORT,
    private val waitMs: Int = 10 * 60_000,
) {
    private val server: ServerSocket = (0..9).firstNotNullOfOrNull { d ->
        runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(port + d)) } }.getOrNull()
    } ?: ServerSocket(0)

    /** The port it waits on. */
    val port: Int get() = server.localPort

    @Volatile private var stopped = false

    private val thread = Thread({ run() }, "lan-sync").apply { isDaemon = true; start() }

    fun stop() {
        stopped = true
        runCatching { server.close() }
    }

    private fun run() {
        var wrong = 0
        val until = System.currentTimeMillis() + waitMs
        try {
            while (!stopped) {
                val left = until - System.currentTimeMillis()
                if (left <= 0) throw SyncException(tr("Никто не подключился за 10 минут"))
                server.soTimeout = left.toInt().coerceAtLeast(1)
                val sock = try { server.accept() } catch (e: SocketTimeoutException) { continue }
                val r = sock.use { serve(it) }
                if (r != null) { finish(Result.success(r)); return }
                if (++wrong >= 5) throw SyncException(tr("Пять раз введён неверный код: обмен остановлен"))
            }
        } catch (e: Exception) {
            if (!stopped) finish(Result.failure(e))
        }
    }

    private fun finish(r: Result<LanSync.Result>) {
        stop()
        onDone(r)
    }

    /** One connection: null when the code was wrong (the wait goes on). */
    private fun serve(sock: Socket): LanSync.Result? {
        sock.soTimeout = 120_000
        val inp = DataInputStream(sock.getInputStream().buffered())
        val out = DataOutputStream(sock.getOutputStream().buffered())
        val nonce = ByteArray(16).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        LanSync.write(out, mapOf("app" to LanSync.APP_NAME, "version" to LanSync.PROTOCOL, "device" to device, "nonce" to nonce))
        val hello = try { LanSync.read(inp) } catch (e: IOException) { return null }
        val peer = hello["device"]?.toString().orEmpty()
        if (hello["app"] != LanSync.APP_NAME || !LanSync.sameProof(hello["proof"]?.toString().orEmpty(), LanSync.proof(code, nonce))) {
            runCatching { LanSync.write(out, mapOf("ok" to false, "error" to tr("Неверный код"))) }
            return null
        }
        LanSync.write(out, mapOf("ok" to true))
        val idx = LanSync.read(inp)
        val client = (idx["index"] as? List<*>).orEmpty().mapNotNull { e ->
            val l = e as? List<*> ?: return@mapNotNull null
            LanSync.Entry(l.getOrNull(0)?.toString() ?: return@mapNotNull null, l.getOrNull(1)?.toString()?.toDoubleOrNull()?.toLong() ?: 0L, l.getOrNull(2)?.toString().orEmpty())
        }
        val clientDeleted = LanSync.pairs(idx["deleted"]).toMap()
        val mine = store.changedSince(Long.MIN_VALUE).filter { it.uid.isNotBlank() }
        val byUid = mine.associateBy { it.uid }
        val myDeleted = store.deletedSince(Long.MIN_VALUE).toMap()
        val plan = LanSync.plan(mine.map { LanSync.Entry(it.uid, it.updatedAt, LanSync.key(it)) }, myDeleted, client, clientDeleted)
        val touched = HashSet<String>()
        var deleted = 0
        for ((uid, at) in plan.deleteHere) {
            if (byUid[uid] != null) { store.deleteByUid(uid); deleted++ }
            store.markDeleted(uid, at)
            touched += uid
        }
        val rows = plan.send.mapNotNull { byUid[it] }.map { SheetSync.toRow(it) }
        LanSync.write(out, mapOf(
            "remap" to plan.remap,
            "columns" to SheetSync.COLUMNS,
            "rows" to rows,
            "deleted" to plan.deleteThere.map { (u, at) -> listOf(u, at.toString()) },
            "need" to plan.need.toList(),
        ))
        val got = LanSync.read(inp)
        val received = LanSync.applyRows(store, got["columns"], got["rows"], touched)
        LanSync.write(out, mapOf("ok" to true, "sent" to rows.size, "received" to received))
        return LanSync.Result(rows.size, received, deleted, touched, peer)
    }
}
