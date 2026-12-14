package ru.r3xed.qsolog.lan

import ru.r3xed.qsolog.data.LanSync
import ru.r3xed.qsolog.data.MiniJson
import ru.r3xed.qsolog.data.SyncException
import ru.r3xed.qsolog.data.SyncStore
import ru.r3xed.qsolog.tr
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import kotlin.random.Random

/** A paired device. [fingerprint] is its certificate's: the only thing that lets it in. */
data class LanPeer(
    val fingerprint: String,
    val name: String,
    val host: String,
    val port: Int,
    /** Known to the two devices only: signs the «я здесь» signal. */
    val signalKey: String,
    val access: LanSync.Access = LanSync.Access(),
    val lastAt: Long = 0,
    val lastText: String = "",
    val ok: Boolean = true,
    /** This log's digest after the last exchange: the same one now means there is nothing to say. */
    val digest: String = "",
)

/** One line of «Кто подключался». */
data class LanVisit(val at: Long, val address: String, val who: String, val text: String, val ok: Boolean, val times: Int = 1)

sealed interface LanPairing {
    /** «Добавить устройство» is open here: one new device may knock. */
    data class Waiting(val address: String, val until: Long) : LanPairing
    data object Connecting : LanPairing
    /** Both screens show [code]; the user compares them. [answered] — said yes here, the other device is awaited. */
    data class Compare(val code: String, val name: String, val address: String, val answered: Boolean = false) : LanPairing
    data class Done(val name: String) : LanPairing
    data class Failed(val text: String) : LanPairing
}

/** All that the screen shows. */
data class WifiSyncState(
    val auto: Boolean = false,
    val signal: Boolean = true,
    val port: Int = LanSync.DEFAULT_PORT,
    val nets: List<LanNet> = emptyList(),
    val net: LanNet? = null,
    /** True — the user said this network is theirs (or let it once); false — refused; null — not asked yet. */
    val netAllowed: Boolean? = null,
    /** The port is open now. */
    val open: Boolean = false,
    val problem: String? = null,
    val peers: List<LanPeer> = emptyList(),
    val visits: List<LanVisit> = emptyList(),
    val pairing: LanPairing? = null,
    /** Paired device's fingerprint → many deletions it asks for. */
    val held: Map<String, Map<String, Long>> = emptyMap(),
    val busy: String? = null,
)

/**
 * «Синхронизация по Wi-Fi»: the logs of the user's own devices in one home network keep each other up to date.
 *
 * Who is let in. Every device has its own key ([LanIdentity]). Two devices get to know each other once: the user types
 * the address one shows into the other, both show the same six digits made from both keys, and the user says on both
 * that they match. From then on each lets in the other's key and nobody else's: an address, a Wi-Fi password or the
 * port alone give nothing.
 *
 * What is open. One TCP port on one address of the home network, and only while it is needed: the sync is on (or its
 * window is open), the network is one the user allowed, and there is a paired device or one is being added. Callers
 * from other networks are dropped before a word. The exchange goes inside TLS.
 *
 * How devices are found. The network is never scanned. The last known address is called; if nobody is there, one UDP
 * packet goes to the network's common address — random bytes and a signature that only the paired device can check —
 * at most once in five minutes, and can be switched off.
 */
class WifiSync(
    private val file: File,
    private val store: SyncStore,
    private val device: String,
    /** Tells this network from others with the same addresses, where the system can (the router's hardware address). */
    private val networkMark: (LanNet) -> String = { "" },
    /** Called before the log is changed by a device for the first time, and before many deletions: make a copy. */
    private val backup: () -> Unit = {},
    /** The log was changed by an exchange: these UUIDs. Not on the UI thread. */
    private val onChanged: (Set<String>) -> Unit = {},
    private val onState: (WifiSyncState) -> Unit = {},
    private val findNets: () -> List<LanNet> = { LanNet.all() },
    private val quietMs: Long = 4_000,
) {
    private val lock = Any()
    @Volatile var state = WifiSyncState(); private set
    private var me: LanIdentity? = null
    /** Network id → allowed or refused. */
    private val knownNets = HashMap<String, Boolean>()
    private var chosenIface = ""
    private var onceNet: String? = null
    private var netId = ""

    @Volatile private var started = false
    @Volatile private var window = false
    private var timer: ScheduledExecutorService? = null
    private var server: ServerSocket? = null
    private var udp: DatagramSocket? = null
    private val workers = Executors.newCachedThreadPool { r -> Thread(r, "wifi-sync").apply { isDaemon = true } }
    /** Strangers may hold this many connections, no more. */
    private val guests = Semaphore(4)
    private val exchange = ReentrantLock()
    private val due = HashMap<String, Long>()
    private val fails = HashMap<String, Int>()
    private var lastSignal = HashMap<String, Long>()
    private var changedAt = 0L
    private var pairSocket: Socket? = null
    private var decision: CompletableFuture<LanSync.Access?>? = null

    init { load() }

    // ---------- what the user does ----------

    /** The program is in front (a phone) or runs (a computer). */
    fun start() = synchronized(lock) {
        if (started) return
        started = true
        timer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "wifi-sync-timer").apply { isDaemon = true } }
            .also { it.scheduleWithFixedDelay({ runCatching { tick() } }, 0, 1000, TimeUnit.MILLISECONDS) }
        state.peers.forEach { due[it.fingerprint] = 0 }
    }

    /** The program goes away: the port closes. */
    fun stop() {
        synchronized(lock) {
            if (!started) return
            started = false
            timer?.shutdownNow(); timer = null
        }
        cancelPairing()
        close()
    }

    /** The sync's window: while it is open the port may be open too, for an exchange by hand and for pairing. */
    fun window(open: Boolean) {
        window = open
        if (!open) cancelPairing()
        soon()
    }

    fun setAuto(on: Boolean) { set { it.copy(auto = on) }; save(); soon() }
    fun setSignal(on: Boolean) { set { it.copy(signal = on) }; save(); close(); soon() }
    fun setPort(p: Int) { if (p !in 1024..65535) return; set { it.copy(port = p) }; save(); close(); soon() }
    fun chooseNet(n: LanNet) { chosenIface = n.iface; save(); close(); netsAt = 0; soon() }

    /** The answer to «Это ваша сеть?»: true — always, false — never, null — this time only. */
    fun allowNet(yes: Boolean?) {
        synchronized(lock) {
            if (yes == null) onceNet = netId else { onceNet = null; knownNets[netId] = yes }
            set { it.copy(netAllowed = yes ?: true) }
        }
        save(); soon()
    }

    fun setAccess(fingerprint: String, access: LanSync.Access) { peer(fingerprint) { it.copy(access = access, digest = "") }; save() }

    fun revoke(fingerprint: String) {
        set { s -> s.copy(peers = s.peers.filter { it.fingerprint != fingerprint }, held = s.held - fingerprint) }
        save(); soon()
    }

    /** «Обменяться сейчас». */
    fun syncNow(fingerprint: String? = null) {
        synchronized(lock) { state.peers.filter { fingerprint == null || it.fingerprint == fingerprint }.forEach { due[it.fingerprint] = 0; fails.remove(it.fingerprint); lastSignal.remove(it.fingerprint); forced += it.fingerprint } }
        soon()
    }
    private val forced = HashSet<String>()

    /** The log was changed here: the exchange follows in a few seconds. */
    fun changed() { changedAt = System.currentTimeMillis() }

    fun answerHeld(fingerprint: String, delete: Boolean) {
        val h = state.held[fingerprint] ?: return
        workers.execute {
            exchange.lock()
            try {
                if (delete) backup()
                val touched = if (delete) LanSync.deleteHeld(store, h) else LanSync.keepHeld(store, h)
                set { it.copy(held = it.held - fingerprint) }
                onChanged(touched)
            } finally { exchange.unlock() }
            syncNow(fingerprint)
        }
    }

    // ---------- pairing ----------

    /** «Добавить устройство» on the device that shows its address. */
    fun waitForDevice() {
        val n = state.net ?: return
        if (state.netAllowed != true) return
        cancelPairing()
        set { it.copy(pairing = LanPairing.Waiting(address(n), System.currentTimeMillis() + PAIR_MS)) }
        soon()
    }

    /** «Добавить устройство» on the device where the address is typed. */
    fun pairWith(address: String) {
        cancelPairing()
        set { it.copy(pairing = LanPairing.Connecting) }
        workers.execute {
            try {
                val (host, port) = LanSync.parseAddress(address)
                connect(host, port).use { s -> pairCaller(s, host, port) }
            } catch (e: Exception) {
                pairFailed(e)
            }
        }
    }

    /** The user compared the codes: [access] when they match, null when they do not. */
    fun answerPairing(access: LanSync.Access?) {
        val c = state.pairing as? LanPairing.Compare ?: return
        if (access != null) set { it.copy(pairing = c.copy(answered = true)) }
        decision?.complete(access)
    }

    fun cancelPairing() {
        decision?.complete(null)
        runCatching { pairSocket?.close() }
        pairSocket = null
        if (state.pairing != null) set { it.copy(pairing = null) }
        soon()
    }

    private fun pairFailed(e: Exception) {
        // Closed by the user here: there is nothing to tell.
        if (state.pairing == null) return
        set { it.copy(pairing = LanPairing.Failed(reason(e))) }
    }

    /**
     * The code both screens show comes from both certificates and two random numbers. The caller first sends only the
     * digest of its number and opens it after it has the other's: someone in the middle has to choose blindly, and has
     * one chance in a million that the codes match.
     */
    private fun pairCaller(s: SSLSocket, host: String, port: Int) {
        pairSocket = s
        val inp = DataInputStream(s.inputStream.buffered()); val out = DataOutputStream(s.outputStream.buffered())
        val mine = random()
        LanSync.write(out, mapOf("app" to LanSync.APP, "version" to LanSync.VERSION, "do" to "pair", "device" to device, "port" to state.port, "commit" to sha(mine)))
        val r = LanSync.read(inp, SHORT)
        if (r["ok"] != true) throw LanSync.Refused(r["error"]?.toString().orEmpty())
        val theirs = r["number"]?.toString().orEmpty()
        LanSync.write(out, mapOf("number" to mine))
        val them = fingerprint(s)
        compare(s, inp, out, name(r["device"]), host, port, them, code(id().fingerprint, them, mine, theirs), sha("signal|$mine|$theirs"), calls = true)
    }

    private fun pairAnswerer(s: SSLSocket, first: Map<*, *>, inp: DataInputStream, out: DataOutputStream) {
        pairSocket = s
        val theirName = name(first["device"])
        val mine = random()
        LanSync.write(out, mapOf("ok" to true, "device" to device, "number" to mine))
        val theirs = LanSync.read(inp, SHORT)["number"]?.toString().orEmpty()
        if (sha(theirs) != first["commit"]) throw SyncException(tr("Другое устройство ответило непонятно"))
        val them = fingerprint(s)
        val port = (first["port"] as? Number)?.toInt()?.takeIf { it in 1..65535 } ?: LanSync.DEFAULT_PORT
        compare(s, inp, out, theirName, s.inetAddress.hostAddress, port, them, code(them, id().fingerprint, theirs, mine), sha("signal|$theirs|$mine"), calls = false)
    }

    private fun compare(s: SSLSocket, inp: DataInputStream, out: DataOutputStream, name: String, host: String, port: Int, them: String, code: String, key: String, calls: Boolean) {
        val d = CompletableFuture<LanSync.Access?>()
        decision = d
        set { it.copy(pairing = LanPairing.Compare(code, name, host)) }
        val access = try { d.get(PAIR_MS, TimeUnit.MILLISECONDS) } catch (e: java.util.concurrent.TimeoutException) { null }
        LanSync.write(out, mapOf("match" to (access != null)))
        if (access == null) {
            visit(host, name, tr("не добавлено: вы ответили «Нет»"), false)
            if (state.pairing != null) set { it.copy(pairing = LanPairing.Failed(tr("Устройство не добавлено. Если коды были разными, проверьте адрес и сеть и попробуйте ещё раз."))) }
            return
        }
        s.soTimeout = PAIR_MS.toInt()
        if (LanSync.read(inp, SHORT)["match"] != true) throw SyncException(tr("На другом устройстве ответили «Нет»: оно не добавлено."))
        set { st ->
            st.copy(
                peers = st.peers.filter { it.fingerprint != them } + LanPeer(them, name, host, port, key, access),
                pairing = LanPairing.Done(name),
            )
        }
        // The first exchange is the caller's: the other device is ready for it by now.
        synchronized(lock) { if (calls) { due[them] = System.currentTimeMillis() + 800; forced += them } else due[them] = System.currentTimeMillis() + 30_000 }
        visit(host, name, tr("добавлено в «Мои устройства»"), true)
        save()
    }

    private fun code(caller: String, answerer: String, callerNumber: String, answererNumber: String): String {
        val b = MessageDigest.getInstance("SHA-256").digest("QSO-LOG pair|$caller|$answerer|$callerNumber|$answererNumber".toByteArray())
        val n = b.take(8).fold(0L) { a, x -> (a shl 8) or (x.toLong() and 0xFF) }
        return "%06d".format(n.mod(1_000_000L))
    }

    // ---------- the clock ----------

    private var netsAt = 0L

    private fun soon() { timer?.let { runCatching { it.execute { runCatching { tick() } } } } }

    private fun tick() {
        if (!started) return
        // Switched off: not even a look at the networks.
        if (!state.auto && !window) { if (server != null) close(); return }
        val now = System.currentTimeMillis()
        if (now - netsAt >= 10_000) { netsAt = now; look() }
        (state.pairing as? LanPairing.Waiting)?.let { if (now > it.until) set { s -> s.copy(pairing = null) } }
        val pairing = state.pairing is LanPairing.Waiting || state.pairing is LanPairing.Compare
        val active = state.net != null && state.netAllowed == true && (state.auto || window)
        val wanted = active && (state.peers.isNotEmpty() || pairing)
        if (wanted && server == null) open() else if (!wanted && server != null) close()
        if (!active || exchange.isLocked) return
        val quiet = changedAt != 0L && now - changedAt >= quietMs
        if (quiet) {
            changedAt = 0
            if (state.auto && state.peers.isNotEmpty()) {
                val d = LanSync.Snapshot(store).digest
                synchronized(lock) { state.peers.filter { it.digest != d }.forEach { due[it.fingerprint] = 0 } }
            }
        }
        for (p in state.peers) {
            val force = synchronized(lock) { p.fingerprint in forced }
            if (!state.auto && !force) continue
            if (now < (synchronized(lock) { due[p.fingerprint] } ?: 0)) continue
            synchronized(lock) { due[p.fingerprint] = now + EVERY_MS; forced -= p.fingerprint }
            workers.execute { callPeer(p) }
            return
        }
    }

    /** Which network this is: asked again when it changes. */
    private fun look() {
        val nets = findNets()
        val net = nets.firstOrNull { it.iface == chosenIface } ?: nets.firstOrNull()
        if (net == state.net && nets == state.nets) return
        if (net != state.net) close()
        val mark = net?.let { runCatching { networkMark(it) }.getOrDefault("") }.orEmpty()
        synchronized(lock) {
            netId = net?.let { it.subnet + "|" + mark }.orEmpty()
            if (onceNet != netId) onceNet = null
            set { it.copy(nets = nets, net = net, netAllowed = if (net == null) null else if (onceNet == netId) true else knownNets[netId], problem = null) }
            state.peers.forEach { due[it.fingerprint] = 0 }
            fails.clear()
        }
    }

    // ---------- the open port ----------

    private fun open() {
        val n = state.net ?: return
        try {
            // The home network's own address, not "all addresses": a VPN or a second network does not see the port.
            val s = ServerSocket()
            s.reuseAddress = true
            s.bind(InetSocketAddress(InetAddress.getByName(n.address), state.port), 8)
            server = s
            Thread({ accept(s, n) }, "wifi-sync-port").apply { isDaemon = true; start() }
            if (state.signal) listenSignal(n)
            set { it.copy(open = true, problem = null) }
        } catch (e: IOException) {
            runCatching { server?.close() }; server = null
            val text = tr("Порт %s занят другой программой: укажите другой", state.port)
            if (state.problem != text) set { it.copy(open = false, problem = text) }
        }
    }

    private fun close() {
        runCatching { server?.close() }; server = null
        runCatching { udp?.close() }; udp = null
        if (state.open) set { it.copy(open = false) }
    }

    private fun accept(srv: ServerSocket, n: LanNet) {
        while (!srv.isClosed) {
            val s = try { srv.accept() } catch (e: IOException) { return }
            val from = s.inetAddress.hostAddress
            if (from !in n) { runCatching { s.close() }; visit(from, "", tr("отклонено: адрес не из вашей сети"), false); continue }
            if (!guests.tryAcquire()) { runCatching { s.close() }; continue }
            workers.execute {
                try { s.use { serve(it, from) } } catch (e: Exception) { runCatching { s.close() } } finally { guests.release() }
            }
        }
    }

    private fun serve(raw: Socket, from: String) {
        raw.soTimeout = 10_000
        raw.tcpNoDelay = true
        val s = try {
            id().secure(raw, client = false)
        } catch (e: IOException) {
            visit(from, "", tr("отклонено: не QSO-LOG или старая версия программы"), false)
            return
        }
        val inp = DataInputStream(s.inputStream.buffered()); val out = DataOutputStream(s.outputStream.buffered())
        val them = fingerprint(s)
        val p = state.peers.firstOrNull { it.fingerprint == them }
        val first = LanSync.read(inp, if (p == null) SHORT else 1_000_000)
        fun no(why: String) = LanSync.write(out, mapOf("ok" to false, "error" to why))
        if (first["app"] != LanSync.APP) return
        if ((first["version"] as? Number)?.toInt() != LanSync.VERSION) { no("version"); return }
        when (first["do"]) {
            "pair" -> {
                val free = synchronized(lock) { (state.pairing is LanPairing.Waiting).also { if (it) set { st -> st.copy(pairing = LanPairing.Connecting) } } }
                if (!free) { no("closed"); visit(from, name(first["device"]), tr("отклонено: добавление устройств закрыто"), false); return }
                try { pairAnswerer(s, first, inp, out) } catch (e: Exception) { pairFailed(e) }
            }
            "sync" -> {
                if (p == null) { no("unknown"); visit(from, name(first["device"]), tr("отклонено: нет в списке «Мои устройства»"), false); return }
                if (!exchange.tryLock(5, TimeUnit.SECONDS)) { no("busy"); return }
                try {
                    busy(p)
                    s.soTimeout = 120_000
                    val port = (first["port"] as? Number)?.toInt()?.takeIf { it in 1..65535 } ?: p.port
                    val r = LanSync.answer(first, inp, out, store, p.access, beforeApply = { firstCopy(p) })
                    finished(p.copy(host = from, port = port), r)
                } catch (e: Exception) {
                    failed(p, from, e)
                } finally { busy(null); exchange.unlock() }
            }
        }
    }

    // ---------- calling a paired device ----------

    private fun connect(host: String, port: Int): SSLSocket {
        val n = state.net ?: throw SyncException(tr("Нет домашней сети: подключитесь к Wi-Fi"))
        if (state.netAllowed != true) throw SyncException(tr("Сначала разрешите синхронизацию в этой сети"))
        if (host !in n) throw SyncException(tr("Адрес %s не из вашей сети (%s). Оба устройства должны быть в одной сети.", host, n.subnet))
        val s = Socket()
        try {
            // From the home network's address: never through a VPN.
            s.bind(InetSocketAddress(InetAddress.getByName(n.address), 0))
            s.connect(InetSocketAddress(InetAddress.getByName(host), port), 4000)
            s.soTimeout = 10_000
            s.tcpNoDelay = true
        } catch (e: IOException) {
            runCatching { s.close() }
            throw NotThere(tr("Нет соединения с %s:%s. На другом устройстве QSO-LOG открыт, синхронизация включена?", host, port))
        }
        return try { id().secure(s, client = true) } catch (e: IOException) {
            runCatching { s.close() }
            throw if (e is SSLException || e is SocketTimeoutException) SyncException(tr("По адресу %s старая версия QSO-LOG или другая программа. Обновите QSO-LOG на обоих устройствах.", host)) else e
        }
    }

    private class NotThere(m: String) : Exception(m)

    private fun callPeer(p: LanPeer) {
        if (!exchange.tryLock()) { again(p); return }
        try {
            busy(p)
            // The address of another network (the summer house, the flat): the device is looked for here by the signal.
            if (state.net?.contains(p.host) == false) throw NotThere(tr("Устройство пока не найдено в этой сети"))
            connect(p.host, p.port).use { s ->
                // Another device lives at this address now: it gets nothing, not even a hello.
                if (fingerprint(s) != p.fingerprint) throw NotThere(tr("По адресу %s теперь другое устройство", p.host))
                val inp = DataInputStream(s.inputStream.buffered()); val out = DataOutputStream(s.outputStream.buffered())
                s.soTimeout = 120_000
                val r = LanSync.call(inp, out, store, p.access, mapOf("device" to device, "port" to state.port), beforeApply = { firstCopy(p) })
                finished(p, r)
            }
        } catch (e: Exception) {
            if (e is LanSync.Refused && e.reason == "busy") { again(p); return }
            failed(p, p.host, e)
            if (e is NotThere) signal(p)
        } finally { busy(null); exchange.unlock() }
    }

    /** Both called at once: one of them a little later. */
    private fun again(p: LanPeer) = synchronized(lock) { due[p.fingerprint] = System.currentTimeMillis() + Random.nextLong(1000, 5000); forced += p.fingerprint }

    private fun firstCopy(p: LanPeer) { if (p.lastAt == 0L) backup() }

    private fun finished(p: LanPeer, r: LanSync.Result) {
        val now = System.currentTimeMillis()
        val quiet = r.sent + r.received + r.deleted == 0
        val text = if (quiet) tr("журналы одинаковые") else tr("отправлено %s, получено %s, удалено %s", r.sent, r.received, r.deleted)
        synchronized(lock) { due[p.fingerprint] = now + EVERY_MS; fails.remove(p.fingerprint) }
        val news = r.held.isNotEmpty() && state.held[p.fingerprint]?.keys != r.held.keys
        set { s ->
            s.copy(
                peers = s.peers.map { if (it.fingerprint == p.fingerprint) it.copy(host = p.host, port = p.port, lastAt = now, lastText = text, ok = true, digest = r.digest) else it },
                held = if (r.held.isEmpty()) s.held - p.fingerprint else s.held + (p.fingerprint to r.held),
            )
        }
        if (news) visit(p.host, p.name, tr("просит удалить %s связей: ждёт вашего ответа", r.held.size), false)
        visit(p.host, p.name, text, true)
        save()
        if (r.touched.isNotEmpty()) onChanged(r.touched)
    }

    private fun failed(p: LanPeer, from: String, e: Exception) {
        val text = reason(e)
        val n = synchronized(lock) {
            val n = (fails[p.fingerprint] ?: 0) + 1
            fails[p.fingerprint] = n
            due[p.fingerprint] = System.currentTimeMillis() + if (n == 1) 60_000 else if (n == 2) 120_000 else EVERY_MS
            n
        }
        peer(p.fingerprint) { it.copy(ok = false, lastText = text) }
        // A device that is simply away is no news.
        if (e !is NotThere && n == 1) visit(from, p.name, text, false)
    }

    private fun reason(e: Exception): String = when (e) {
        is LanSync.Refused -> when (e.reason) {
            "unknown" -> tr("Другое устройство не знает это: доступ там отозван. Добавьте устройство заново.")
            "closed" -> tr("На другом устройстве не нажато «Добавить устройство»")
            "busy" -> tr("Другое устройство занято обменом, повторите через минуту")
            "version" -> tr("Версии QSO-LOG разные: обновите программу на обоих устройствах")
            else -> tr("Другое устройство отказало")
        }
        is SocketTimeoutException -> tr("Другое устройство не ответило вовремя")
        is SyncException, is NotThere -> e.message.orEmpty()
        is IOException -> tr("Соединение прервалось")
        else -> e.message ?: e.javaClass.simpleName
    }

    // ---------- the signal «я здесь» ----------

    private fun sign(p: LanPeer, kind: String, address: String, port: Int, nonce: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(p.signalKey.toByteArray(), "HmacSHA256")) }
        return LanIdentity.hex(mac.doFinal("$kind|$address|$port|$nonce".toByteArray())).take(32)
    }

    private fun packet(p: LanPeer, kind: String, n: LanNet): ByteArray {
        val nonce = random()
        return "QSOLOG2 $kind ${state.port} $nonce ${sign(p, kind, n.address, state.port, nonce)}".toByteArray()
    }

    /** One packet to the whole network: «[p], я здесь». */
    private fun signal(p: LanPeer) {
        val n = state.net ?: return
        val to = n.broadcast ?: return
        val u = udp ?: return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (!state.signal || now - (lastSignal[p.fingerprint] ?: 0) < EVERY_MS - 1000) return
            lastSignal[p.fingerprint] = now
        }
        val b = packet(p, "C", n)
        runCatching { u.send(DatagramPacket(b, b.size, InetAddress.getByName(to), p.port)) }
    }

    private fun listenSignal(n: LanNet) {
        val u = runCatching {
            DatagramSocket(null).apply { reuseAddress = true; broadcast = true; bind(InetSocketAddress(state.port)) }
        }.getOrNull() ?: return
        udp = u
        Thread({
            val b = ByteArray(300)
            val answered = HashMap<String, Long>()
            while (!u.isClosed) {
                val d = DatagramPacket(b, b.size)
                try { u.receive(d) } catch (e: IOException) { if (u.isClosed) return@Thread; continue }
                val from = d.address.hostAddress
                if (from !in n) continue
                val w = String(d.data, 0, d.length, Charsets.US_ASCII).split(' ')
                if (w.size != 5 || w[0] != "QSOLOG2") continue
                val port = w[2].toIntOrNull()?.takeIf { it in 1..65535 } ?: continue
                // Its own packet comes back too.
                if (from == n.address && port == state.port) continue
                // Only a paired device's signature means anything; to everything else this device keeps silent.
                val p = state.peers.firstOrNull { MessageDigest.isEqual(sign(it, w[1], from, port, w[3]).toByteArray(), w[4].toByteArray()) } ?: continue
                peer(p.fingerprint) { it.copy(host = from, port = port) }
                if (w[1] == "C") {
                    val now = System.currentTimeMillis()
                    if (now - (answered[p.fingerprint] ?: 0) < 5000) continue
                    answered[p.fingerprint] = now
                    val a = packet(p, "A", n)
                    runCatching { u.send(DatagramPacket(a, a.size, d.address, port)) }
                } else {
                    synchronized(lock) { due[p.fingerprint] = 0; forced += p.fingerprint }
                }
            }
        }, "wifi-sync-signal").apply { isDaemon = true; start() }
    }

    // ---------- shared pieces ----------

    private fun id(): LanIdentity = synchronized(lock) { me ?: LanIdentity.create().also { me = it; save() } }

    private fun address(n: LanNet) = if (state.port == LanSync.DEFAULT_PORT) n.address else "${n.address}:${state.port}"
    private fun fingerprint(s: SSLSocket) = LanIdentity.fingerprint(s.session.peerCertificates.first())
    private fun random() = LanIdentity.hex(ByteArray(16).also(SecureRandom()::nextBytes))
    private fun sha(s: String) = LanIdentity.hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray()))
    /** A name from the network: short and printable. */
    private fun name(v: Any?) = v?.toString().orEmpty().filter { !it.isISOControl() }.trim().take(40).ifBlank { tr("Устройство без имени") }

    private fun set(f: (WifiSyncState) -> WifiSyncState) {
        val s = synchronized(lock) { f(state).also { state = it } }
        onState(s)
    }

    private fun peer(fp: String, f: (LanPeer) -> LanPeer) = set { s -> s.copy(peers = s.peers.map { if (it.fingerprint == fp) f(it) else it }) }
    private fun busy(p: LanPeer?) = set { it.copy(busy = p?.fingerprint) }

    private fun visit(address: String, who: String, text: String, ok: Boolean) {
        val now = System.currentTimeMillis()
        set { s ->
            val same = s.visits.firstOrNull { it.address == address && it.who == who && it.text == text }
            val v = LanVisit(now, address, who, text, ok, (same?.times ?: 0) + 1)
            s.copy(visits = (listOf(v) + s.visits.filter { it !== same }).take(30))
        }
    }

    private fun load() {
        val m = runCatching { MiniJson.parse(file.readText()) as? Map<*, *> }.getOrNull() ?: return
        me = LanIdentity.decode(m["me"] as? Map<*, *>)
        chosenIface = m["iface"]?.toString().orEmpty()
        (m["nets"] as? Map<*, *>)?.forEach { (k, v) -> knownNets[k.toString()] = v == true }
        fun lng(v: Any?) = v?.toString()?.toDoubleOrNull()?.toLong() ?: 0L
        // Without this device's own key the others would not know it: the list is of no use then.
        val peers = if (me == null) emptyList() else (m["peers"] as? List<*>).orEmpty().mapNotNull { e ->
            val p = e as? Map<*, *> ?: return@mapNotNull null
            LanPeer(
                p["fp"]?.toString() ?: return@mapNotNull null, p["name"]?.toString().orEmpty(), p["host"]?.toString().orEmpty(),
                lng(p["port"]).toInt(), p["signal"]?.toString().orEmpty(), LanSync.Access(p["give"] != false, p["take"] != false),
                lng(p["lastAt"]), p["lastText"]?.toString().orEmpty(), digest = p["digest"]?.toString().orEmpty(),
            )
        }
        state = WifiSyncState(auto = m["auto"] == true, signal = m["signalOn"] != false, port = lng(m["port"]).toInt().takeIf { it in 1024..65535 } ?: LanSync.DEFAULT_PORT, peers = peers)
    }

    /** The key is in this file: it is readable by this user only and is not part of the settings that travel or are exported. */
    private fun save() = synchronized(lock) {
        val s = state
        val text = MiniJson.encode(mapOf(
            "me" to me?.encode(), "auto" to s.auto, "signalOn" to s.signal, "port" to s.port, "iface" to chosenIface, "nets" to knownNets.toMap(),
            "peers" to s.peers.map {
                mapOf("fp" to it.fingerprint, "name" to it.name, "host" to it.host, "port" to it.port, "signal" to it.signalKey, "give" to it.access.give,
                    "take" to it.access.take, "lastAt" to it.lastAt.toString(), "lastText" to it.lastText, "digest" to it.digest)
            },
        ))
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.delete(); tmp.createNewFile()
            tmp.setReadable(false, false); tmp.setReadable(true, true); tmp.setWritable(false, false); tmp.setWritable(true, true)
            tmp.writeText(text)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
        Unit
    }

    private companion object {
        const val EVERY_MS = 5 * 60_000L
        const val PAIR_MS = 10 * 60_000L
        /** The longest message a stranger may send. */
        const val SHORT = 64_000
    }
}
