package ru.r3xed.qsolog.cat

import ru.r3xed.qsolog.tr
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * A plain WebSocket client (RFC 6455, ws:// only) as a [CatLink]: what is written goes out as one text frame, the text
 * frames that come are read as bytes. Binary frames (TCI's audio and IQ, which QSO-LOG never asks for) are skipped,
 * pings are answered. Pure Java sockets: the same code serves the phone (no java.net.http there) and the computer.
 */
class WebSocketLink private constructor(private val socket: Socket) : CatLink {
    private val input = DataInputStream(socket.getInputStream().buffered())
    private val output: OutputStream = socket.getOutputStream()
    private val queue = ArrayBlockingQueue<ByteArray>(4096)
    private val random = SecureRandom()
    @Volatile private var closed = false
    @Volatile private var failure: IOException? = null
    private var leftover: ByteArray? = null

    private val reader = Thread({
        try {
            val message = ByteArrayOutputStream()
            var textMessage = false
            while (!closed) {
                val b0 = input.readUnsignedByte()
                val b1 = input.readUnsignedByte()
                val fin = b0 and 0x80 != 0
                val op = b0 and 0x0F
                var len = (b1 and 0x7F).toLong()
                if (len == 126L) len = input.readUnsignedShort().toLong()
                else if (len == 127L) len = input.readLong()
                if (len < 0 || len > 16_000_000) throw IOException("WebSocket: frame of $len bytes")
                val mask = if (b1 and 0x80 != 0) ByteArray(4).also { input.readFully(it) } else null
                val payload = ByteArray(len.toInt())
                input.readFully(payload)
                if (mask != null) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
                when (op) {
                    0x1, 0x0 -> {
                        if (op == 0x1) { message.reset(); textMessage = true }
                        if (textMessage) message.write(payload)
                        if (fin && textMessage) {
                            queue.offer(message.toByteArray())
                            message.reset()
                            textMessage = false
                        }
                    }
                    0x2 -> textMessage = false // binary: audio or IQ, not ours
                    0x8 -> throw IOException(tr("Соединение закрыто"))
                    0x9 -> frame(0xA, payload)
                    else -> Unit // pong
                }
            }
        } catch (e: IOException) {
            failure = e
        } catch (e: Exception) {
            failure = IOException(e.message ?: e.javaClass.simpleName)
        }
    }, "WebSocket-read").apply { isDaemon = true; start() }

    override fun write(b: ByteArray) = frame(0x1, b)

    /** One frame from the client: always masked (RFC 6455, 5.3). */
    @Synchronized
    private fun frame(op: Int, payload: ByteArray) {
        val head = ByteArrayOutputStream()
        head.write(0x80 or op)
        val n = payload.size
        when {
            n < 126 -> head.write(0x80 or n)
            n < 65536 -> { head.write(0x80 or 126); head.write(n shr 8); head.write(n and 0xFF) }
            else -> { head.write(0x80 or 127); for (i in 7 downTo 0) head.write(((n.toLong() shr (8 * i)) and 0xFF).toInt()) }
        }
        val mask = ByteArray(4).also(random::nextBytes)
        head.write(mask)
        val body = ByteArray(n) { i -> (payload[i].toInt() xor mask[i % 4].toInt()).toByte() }
        output.write(head.toByteArray() + body)
        output.flush()
    }

    override fun read(buf: ByteArray, timeoutMs: Int): Int {
        val chunk = leftover ?: queue.poll(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            ?: return if (failure != null && queue.isEmpty()) throw failure!! else 0
        val n = minOf(chunk.size, buf.size)
        System.arraycopy(chunk, 0, buf, 0, n)
        leftover = if (n < chunk.size) chunk.copyOfRange(n, chunk.size) else null
        return n
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { frame(0x8, ByteArray(0)) }
        runCatching { socket.close() }
        reader.interrupt()
    }

    companion object {
        /** Connects to ws://[host]:[port][path] and does the opening handshake. Throws with a message for the user. */
        fun open(host: String, port: Int, path: String = "/", timeoutMs: Int = 4000): WebSocketLink {
            val s = Socket()
            try {
                s.connect(InetSocketAddress(host.trim(), port), timeoutMs)
                s.tcpNoDelay = true
                s.soTimeout = timeoutMs
                val key = Base64.getEncoder().encodeToString(ByteArray(16).also(SecureRandom()::nextBytes))
                val req = "GET $path HTTP/1.1\r\nHost: ${host.trim()}:$port\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n\r\n"
                s.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
                s.getOutputStream().flush()
                // The answer's head, byte by byte: what follows it is already the first frames.
                val head = StringBuilder()
                val inp = s.getInputStream()
                while (!head.endsWith("\r\n\r\n")) {
                    val c = inp.read()
                    if (c < 0 || head.length > 8192) throw IOException(tr("Нет ответа WebSocket"))
                    head.append(c.toChar())
                }
                val status = head.lineSequence().first()
                if (!status.contains(" 101")) throw IOException(tr("Сервер не принял WebSocket: %s", status.trim()))
                s.soTimeout = 0
                return WebSocketLink(s)
            } catch (e: IOException) {
                runCatching { s.close() }
                throw IOException(tr("Нет соединения с %s:%s", host, port) + " (" + (e.message ?: e.javaClass.simpleName) + ")")
            }
        }
    }
}
