package ru.r3xed.qsolog.remote

import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.cat.RadioMode
import ru.r3xed.qsolog.cat.RigState
import ru.r3xed.qsolog.data.MiniJson
import ru.r3xed.qsolog.tr
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * "Удалённая станция": the computer the transceiver is wired to gives its sound (received only) and its frequency and
 * mode to the phone in the same home network. The phone listens and tunes. There is no way to key the radio here: the
 * protocol has no such message, and nothing the phone sends is played.
 *
 * One TCP connection. Each side sends a one-time P-256 key in the open; the session's key is made of their shared secret
 * and the station's code (8 characters, PBKDF2), so a wrong code cannot read or say anything, and neither can a
 * listener on the Wi-Fi. After that every message is AES-GCM with a counter: type (1 byte) and content.
 */
object Remote {
    const val DEFAULT_PORT = 7383
    const val RATE = 12_000
    /** 20 ms of sound. */
    const val FRAME = RATE / 50
    internal const val MAGIC = "QSO-LOG remote 1"
    internal const val JSON: Byte = 1
    internal const val SOUND: Byte = 2
    private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    /** A station code: 8 characters without 0/O and 1/I. */
    fun newCode(): String { val r = SecureRandom(); return String(CharArray(8) { LETTERS[r.nextInt(LETTERS.length)] }) }

    fun cleanCode(s: String): String = s.uppercase().filter { it.isLetterOrDigit() }

    /** "192.168.1.20" or "192.168.1.20:7383". */
    fun address(s: String): Pair<String, Int> {
        val a = s.trim(); val i = a.lastIndexOf(':')
        return if (i > 0) a.substring(0, i).trim() to (a.substring(i + 1).trim().toIntOrNull() ?: DEFAULT_PORT) else a to DEFAULT_PORT
    }

    /** Addresses of a home network only: the station does not answer to the internet. */
    fun isHome(a: InetAddress): Boolean = a.isLoopbackAddress || a.isSiteLocalAddress || a.isLinkLocalAddress ||
        (a.address.size == 16 && (a.address[0].toInt() and 0xfe) == 0xfc)
}

class RemoteException(message: String) : IOException(message)

/** The encrypted connection, either side. One thread reads; writes may come from any. */
internal class RemoteLink private constructor(private val s: Socket, private val inp: DataInputStream, private val out: DataOutputStream, key: ByteArray, server: Boolean) {
    private val k = SecretKeySpec(key, "AES")
    private val mine = if (server) 1 else 2
    private val theirs = if (server) 2 else 1
    private var sent = 0L
    private var got = 0L

    private fun cipher(mode: Int, side: Int, n: Long): Cipher {
        val iv = ByteArray(12); iv[0] = side.toByte()
        for (i in 0..7) iv[4 + i] = (n shr (56 - 8 * i)).toByte()
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, k, GCMParameterSpec(128, iv)) }
    }

    fun write(type: Byte, body: ByteArray) = synchronized(out) {
        val c = cipher(Cipher.ENCRYPT_MODE, mine, sent++)
        val b = c.doFinal(byteArrayOf(type) + body)
        out.writeInt(b.size); out.write(b); out.flush()
    }

    fun write(m: Map<String, Any?>) = write(Remote.JSON, MiniJson.encode(m).toByteArray(Charsets.UTF_8))

    fun read(): Pair<Byte, ByteArray> {
        val n = inp.readInt()
        if (n !in 17..65_536) throw IOException("frame of $n bytes")
        val b = ByteArray(n); inp.readFully(b)
        val p = cipher(Cipher.DECRYPT_MODE, theirs, got++).doFinal(b)
        return p[0] to p.copyOfRange(1, p.size)
    }

    fun close() { runCatching { s.close() } }

    companion object {
        private val rnd = SecureRandom()

        fun open(s: Socket, code: String, server: Boolean): RemoteLink {
            val inp = DataInputStream(s.getInputStream().buffered()); val out = DataOutputStream(s.getOutputStream().buffered())
            val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), rnd) }.generateKeyPair()
            val salt = ByteArray(16).also(rnd::nextBytes)
            val hello = Remote.MAGIC.toByteArray(Charsets.US_ASCII) + salt + pair.public.encoded
            out.writeInt(hello.size); out.write(hello); out.flush()
            val n = inp.readInt()
            val head = Remote.MAGIC.length
            if (n !in head + 17..1024) throw RemoteException(tr("По этому адресу не удалённая станция QSO-LOG"))
            val other = ByteArray(n); inp.readFully(other)
            if (String(other, 0, head, Charsets.US_ASCII) != Remote.MAGIC) throw RemoteException(tr("По этому адресу не удалённая станция QSO-LOG"))
            // What the station said first, then the phone's: the same order on both sides.
            val talk = if (server) hello + other else other + hello
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(other.copyOfRange(head + 16, n)))
            val secret = KeyAgreement.getInstance("ECDH").run { init(pair.private); doPhase(pub, true); generateSecret() }
            val salts = if (server) salt + other.copyOfRange(head, head + 16) else other.copyOfRange(head, head + 16) + salt
            val stretched = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(Remote.cleanCode(code).toCharArray(), salts, 20_000, 256)).encoded
            val key = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(stretched, "HmacSHA256")); update(secret); doFinal(talk) }
            return RemoteLink(s, inp, out, key, server)
        }
    }
}

sealed interface RemoteServerStatus {
    data object Off : RemoteServerStatus
    data class Listening(val port: Int, val clients: List<String>) : RemoteServerStatus
    data class Failed(val message: String) : RemoteServerStatus
}

/** The computer's side: [sound] hands it 20 ms frames at [Remote.RATE]; [send] tunes the radio. */
class RemoteServer(
    private val port: Int,
    private val code: () -> String,
    private val name: String,
    private val state: () -> RigState?,
    private val send: (CatCommand) -> Unit,
    private val onStatus: (RemoteServerStatus) -> Unit,
    private val log: (String) -> Unit = {},
) {
    private class Client(val link: RemoteLink) {
        var name = ""
        /** Half a second at most: a phone that cannot keep up loses old sound, it does not fall behind. */
        val queue = ArrayBlockingQueue<ByteArray>(25)
    }

    @Volatile private var running = false
    @Volatile private var server: ServerSocket? = null
    private val clients = CopyOnWriteArrayList<Client>()
    private val waiting = java.util.concurrent.atomic.AtomicInteger()
    /** A wrong code makes the next attempts from that address wait. */
    private val wrong = java.util.concurrent.ConcurrentHashMap<InetAddress, Pair<Int, Long>>()

    val listeners: Int get() = clients.size
    val localPort: Int get() = server?.localPort ?: 0

    fun start() { if (!running) { running = true; Thread(::accept, "remote-station").apply { isDaemon = true; start() } } }

    fun stop() { running = false; runCatching { server?.close() }; clients.forEach { it.link.close() } }

    fun sound(frame: FloatArray) {
        if (clients.isEmpty()) return
        val b = Pcm.toBytes(frame)
        clients.forEach { c -> while (!c.queue.offer(b)) c.queue.poll() }
    }

    private fun report() { if (running) onStatus(RemoteServerStatus.Listening(localPort, clients.map { it.name })) }

    private fun accept() {
        try {
            val s = ServerSocket(); s.reuseAddress = true; s.bind(InetSocketAddress(port)); server = s
            if (!running) { s.close(); return }
            report()
            while (running) {
                val c = s.accept()
                if (!Remote.isHome(c.inetAddress) || clients.size >= 4 || waiting.get() >= 8) { runCatching { c.close() }; continue }
                waiting.incrementAndGet()
                Thread({ serve(c) }, "remote-client").apply { isDaemon = true; start() }
            }
        } catch (e: IOException) {
            if (running) onStatus(RemoteServerStatus.Failed(if (e is java.net.BindException) tr("Порт %s занят другой программой", port) else e.message ?: e.javaClass.simpleName))
        } finally {
            if (!running) onStatus(RemoteServerStatus.Off)
        }
    }

    private fun serve(s: Socket) {
        var client: Client? = null
        var counted = true
        try {
            val (n, until) = wrong[s.inetAddress] ?: (0 to 0L)
            if (System.currentTimeMillis() < until) return
            s.tcpNoDelay = true; s.soTimeout = 10_000
            val link = RemoteLink.open(s, code(), server = true)
            val hello = try { link.read() } catch (e: GeneralSecurityException) {
                wrong[s.inetAddress] = n + 1 to System.currentTimeMillis() + minOf(60_000L, 500L shl minOf(n, 7))
                return
            }
            wrong.remove(s.inetAddress)
            waiting.decrementAndGet(); counted = false
            val c = Client(link); client = c
            c.name = (json(hello.second)["device"]?.toString().orEmpty()).take(40)
            link.write(mapOf("station" to name))
            clients += c; report()
            Thread({ push(c) }, "remote-push").apply { isDaemon = true; start() }
            // The phone says something every 3 s; ten seconds of silence: it is gone.
            while (running) {
                val (type, body) = link.read()
                if (type != Remote.JSON) continue
                val m = json(body)
                m["freq"]?.toString()?.toDoubleOrNull()?.toLong()?.takeIf { it in 10_000..500_000_000_000 }?.let { send(CatCommand.Freq(it)) }
                m["mode"]?.toString()?.let { v -> RadioMode.entries.firstOrNull { it.name == v } }?.let { send(CatCommand.Mode(it)) }
            }
        } catch (e: Exception) {
            // Closed, lost or not ours.
            log("a client left: $e")
        } finally {
            if (counted) waiting.decrementAndGet()
            client?.let { clients -= it }
            runCatching { s.close() }
            if (client != null) report()
        }
    }

    private fun push(c: Client) {
        var last: Map<String, Any?>? = null
        var at = 0L
        try {
            while (running && c in clients) {
                c.queue.poll(100, TimeUnit.MILLISECONDS)?.let { c.link.write(Remote.SOUND, it) }
                val now = System.currentTimeMillis()
                if (now - at < 120) continue
                val r = state()
                val m = if (r == null) mapOf("rig" to "0") else mapOf("rig" to "1", "freq" to r.freqHz?.toString(), "mode" to r.radioMode, "s" to r.sDb?.toString(), "tx" to r.tx?.toString(), "po" to r.powerPct?.toString())
                if (m != last || now - at > 2000) { c.link.write(m); last = m; at = now }
            }
        } catch (e: Exception) {
            log("sending stopped: $e")
            c.link.close()
        }
    }
}

internal fun json(b: ByteArray): Map<*, *> = runCatching { MiniJson.parse(b.toString(Charsets.UTF_8)) as? Map<*, *> }.getOrNull() ?: emptyMap<String, Any>()

sealed interface RemoteStatus {
    data object Off : RemoteStatus
    data class Connecting(val again: Boolean) : RemoteStatus
    /** [rig] is null while the computer has no CAT: the sound alone. */
    data class On(val station: String, val rig: RigState?) : RemoteStatus
    data class Failed(val message: String) : RemoteStatus
}

/** The phone's side: connects, keeps the connection (made again when the Wi-Fi drops), hands the sound to [onSound]. */
class RemoteClient(
    private val address: String,
    private val code: String,
    private val device: String,
    private val onStatus: (RemoteStatus) -> Unit,
    private val onSound: (ByteArray) -> Unit,
    private val retryMs: Long = 3000,
    /** Why a connection ended, for the system log. */
    private val log: (String) -> Unit = {},
    /** The phone makes it on its Wi-Fi, whatever network it uses for the internet. */
    private val newSocket: () -> Socket = { Socket() },
) {
    @Volatile private var running = false
    @Volatile private var link: RemoteLink? = null
    @Volatile private var socket: Socket? = null
    private val out = ArrayBlockingQueue<Map<String, Any?>>(50)

    fun start() { if (!running) { running = true; Thread(::loop, "remote-phone").apply { isDaemon = true; start() } } }

    fun stop() { running = false; runCatching { socket?.close() }; onStatus(RemoteStatus.Off) }

    fun send(c: CatCommand) {
        when (c) {
            is CatCommand.Freq -> out.offer(mapOf("freq" to c.hz.toString()))
            is CatCommand.Mode -> out.offer(mapOf("mode" to c.mode.name))
            else -> Unit // Nothing keys the radio from here.
        }
    }

    private fun loop() {
        var up = false
        while (running) {
            onStatus(RemoteStatus.Connecting(up))
            val s = runCatching(newSocket).getOrElse { Socket() }; socket = s
            try {
                val (host, port) = Remote.address(address)
                s.connect(InetSocketAddress(host, port), 5000)
                if (!Remote.isHome(s.inetAddress)) throw RemoteException(tr("Удалённая станция работает только в домашней сети"))
                s.tcpNoDelay = true; s.soTimeout = 8000
                val l = RemoteLink.open(s, code, server = false); link = l
                l.write(mapOf("device" to device))
                val first = try { json(l.read().second) } catch (e: Exception) { throw RemoteException(tr("Станция не приняла код. Проверьте его на компьютере; после нескольких ошибок подождите минуту.")) }
                val station = first["station"]?.toString().orEmpty()
                up = true
                onStatus(RemoteStatus.On(station, null))
                val w = Thread({ write(l) }, "remote-phone-out").apply { isDaemon = true; start() }
                try {
                    while (running) {
                        val (type, body) = l.read()
                        if (type == Remote.SOUND) onSound(body) else if (type == Remote.JSON) onStatus(RemoteStatus.On(station, rig(json(body))))
                    }
                } finally { w.interrupt() }
            } catch (e: RemoteException) {
                if (running) { running = false; onStatus(RemoteStatus.Failed(e.message!!)) }
            } catch (e: Exception) {
                log("the connection ended: $e")
                if (running && !up) { running = false; onStatus(RemoteStatus.Failed(tr("Компьютер не отвечает по адресу %s. Он в той же сети Wi-Fi, и «Удалённая станция» на нём включена?", address.trim()))) }
                else if (running) { onStatus(RemoteStatus.Connecting(true)); runCatching { Thread.sleep(retryMs) } }
            } finally { runCatching { s.close() }; link = null }
        }
    }

    private fun write(l: RemoteLink) {
        out.clear()
        try { while (running) l.write(out.poll(3, TimeUnit.SECONDS) ?: mapOf("ping" to "1")) } catch (e: Exception) { l.close() }
    }

    private fun rig(m: Map<*, *>): RigState? = if (m["rig"] != "1") null else RigState(
        freqHz = m["freq"]?.toString()?.toLongOrNull(), radioMode = m["mode"]?.toString(), sDb = m["s"]?.toString()?.toIntOrNull(),
        tx = m["tx"]?.toString()?.toBooleanStrictOrNull(), powerPct = m["po"]?.toString()?.toIntOrNull(),
    )
}
