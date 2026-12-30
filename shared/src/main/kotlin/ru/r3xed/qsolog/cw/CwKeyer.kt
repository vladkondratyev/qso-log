package ru.r3xed.qsolog.cw

import ru.r3xed.qsolog.morse.MorseCode
import ru.r3xed.qsolog.tr
import java.io.Closeable
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport

/**
 * Waits until the [System.nanoTime] [at], to a fraction of a millisecond. Windows wakes a sleeping thread only every
 * 1–16 ms, which made dots of a different length ("not crisp" keying): the thread sleeps until the last 3 ms and spins
 * through them. [stop] ends the wait early.
 */
fun preciseWait(at: Long, stop: () -> Boolean = { false }) {
    while (!stop()) {
        val left = at - System.nanoTime()
        if (left <= 0) return
        if (left > SPIN_NS) LockSupport.parkNanos(left - SPIN_NS) else if (ON_ANDROID) Thread.yield() else Thread.onSpinWait()
        if (Thread.interrupted()) throw InterruptedException()
    }
}

/** Thread.onSpinWait is only on Android 13+ (an older phone closed with NoSuchMethodError, 2.9.7). */
private val ON_ANDROID = System.getProperty("java.vm.vendor").orEmpty().contains("Android") ||
    System.getProperty("java.vendor").orEmpty().contains("Android")

/**
 * How long before the moment a waiting thread stops sleeping and spins. Windows' timer ticks every 15.6 ms unless some
 * program asks for 1 ms (a USB audio driver often does), so a sleep may end a whole tick late: with 3 ms the keying
 * through a motherboard COM port was still not crisp (2.9.5). 20 ms covers a tick; the others' timers are fine.
 */
private val SPIN_NS: Long = if (System.getProperty("os.name").orEmpty().startsWith("Windows")) 20_000_000 else 300_000

/** The modem line of a USB serial adapter (CP2102, CH340, FT232) that closes the key, as N1MM does. */
enum class CwLine { DTR, RTS }

/** How the key is closed: a line of a USB adapter right here, or cwdaemon on another computer over the network. */
/** How the messages go: a line of an adapter, cwdaemon over UDP, or the SDR itself through TCI (see [ru.r3xed.qsolog.cat.TciCw]). */
enum class CwVia { SERIAL, CWDAEMON, TCI }

/**
 * Telegraph from the log: the messages F1–F8 sent by switching [line] of the adapter [device]. On a CP2102 the TTL pins
 * of DTR and RTS go low when the line is on — what the CW jack of a Xiegu G90 wants (key down = low level).
 * [ptt] — the other line goes on for the whole message (radios without break-in).
 * With [via] = [CwVia.CWDAEMON] the texts go over UDP to cwdaemon at [daemon] ("192.168.1.20" or "host:6789"),
 * which keys the radio wired to that computer.
 */
data class CwConfig(
    val enabled: Boolean = false,
    val via: CwVia = CwVia.SERIAL,
    val daemon: String = "",
    /** USB device name (Android) or the computer's serial port. */
    val device: String = "",
    val line: CwLine = CwLine.DTR,
    val invert: Boolean = false,
    val ptt: Boolean = false,
    val wpm: Int = 24,
    val messages: List<String> = DEFAULT_MESSAGES,
    /** Keys of an external keyboard as a straight key or paddles in the CW card: see [CwKeyMode]. */
    val keyMode: CwKeyMode = CwKeyMode.OFF,
    /** The device's speaker beeps along with what is sent (self-monitoring), when the radio's own sidetone is not heard. */
    val sidetone: Boolean = true,
    /** Loudness of that beep, 0–100 % of full scale: its own, apart from the system mixer (GitHub #15). 50 — as before 3.3. */
    val sidetoneVolume: Int = 50,
    /** Pitch of that beep, Hz. */
    val sidetoneHz: Int = 700,
    /** The key on the app's own keypad (the phone): a straight key or paddles under F1–F8; OFF — none. */
    val screenKey: CwKeyMode = CwKeyMode.OFF,
    /** The messages F1–F8 of the contest mode; [messages] are the everyday ones. */
    val contestMessages: List<String> = DEFAULT_CONTEST_MESSAGES,
    /** PTT goes on this long before the first sign (the radio switches to transmit). */
    val pttLeadMs: Int = 30,
    /** PTT goes off this long after the last sign of a message (0 — at once). */
    val pttTailMs: Int = 30,
    /** PTT on a port of its own (the computer): blank — the second line of the key's port. */
    val pttDevice: String = "",
    /** The line of [pttDevice] that keys PTT. */
    val pttLine: CwLine = CwLine.RTS,
    /** The user's names of the buttons F1–F8 (GitHub #25); a blank one — the message's first word. */
    val names: List<String> = List(8) { "" },
    val contestNames: List<String> = List(8) { "" },
) {
    /** The names F1–F8 in use, see [messagesFor]. */
    fun namesFor(contest: Boolean): List<String> = if (contest) contestNames else names

    /** [namesFor] with name [i] set to [text]. */
    fun withName(contest: Boolean, i: Int, text: String): CwConfig {
        val t = text.take(MAX_NAME)
        return if (contest) copy(contestNames = contestNames.toMutableList().also { it[i] = t }) else copy(names = names.toMutableList().also { it[i] = t })
    }


    /** The messages F1–F8 in use: the contest set in the contest mode, the everyday one otherwise. */
    fun messagesFor(contest: Boolean): List<String> = if (contest) contestMessages else messages

    /** [messagesFor] with message [i] set to [text]. */
    fun withMessage(contest: Boolean, i: Int, text: String): CwConfig =
        if (contest) copy(contestMessages = contestMessages.toMutableList().also { it[i] = text })
        else copy(messages = messages.toMutableList().also { it[i] = text })

    fun toMap(): Map<String, String> = mapOf(
        "cw_enabled" to enabled.toString(), "cw_via" to via.name, "cw_daemon" to daemon, "cw_device" to device, "cw_line" to line.name, "cw_invert" to invert.toString(),
        "cw_ptt" to ptt.toString(), "cw_wpm" to wpm.toString(), "cw_key_mode" to keyMode.name, "cw_sidetone" to sidetone.toString(),
        "cw_sidetone_volume" to sidetoneVolume.toString(), "cw_sidetone_hz" to sidetoneHz.toString(),
        "cw_screen_key" to screenKey.name, "cw_ptt_lead" to pttLeadMs.toString(), "cw_ptt_tail" to pttTailMs.toString(),
        "cw_ptt_device" to pttDevice, "cw_ptt_line" to pttLine.name,
    ) + messages.mapIndexed { i, m -> "cw_msg${i + 1}" to m } + contestMessages.mapIndexed { i, m -> "cw_cmsg${i + 1}" to m } +
        names.mapIndexed { i, m -> "cw_name${i + 1}" to m } + contestNames.mapIndexed { i, m -> "cw_cname${i + 1}" to m }

    companion object {
        /** As N1MM's: CQ, exchange, thanks, my call, his call, the exchange again, "?", "AGN?". */
        val DEFAULT_CONTEST_MESSAGES = listOf(
            "CQ {MYCALL} {MYCALL} TEST", "{CALL} {RST} {NR}", "TU {MYCALL}", "{MYCALL}",
            "{CALL}", "{RST} {NR} {NR}", "?", "AGN?",
        )

        /** An everyday QSO: CQ, the report with the name, thanks and 73, my call, his call, the report again, "?", "AGN?". */
        val DEFAULT_MESSAGES = listOf(
            "CQ CQ DE {MYCALL} {MYCALL} K", "{CALL} DE {MYCALL} UR RST {RST} {RST} BK", "TNX FER QSO 73 {CALL} DE {MYCALL} SK", "{MYCALL}",
            "{CALL}", "UR RST {RST} {RST}", "?", "AGN?",
        )
        const val MAX_PTT_MS = 1000
        const val MAX_NAME = 12

        /** What a button says of its message: the user's [name], else the first word ({CALL} → CALL). */
        fun buttonText(name: String, message: String): String =
            name.trim().ifEmpty { message.trim().split(' ').firstOrNull().orEmpty().replace("{", "").replace("}", "").take(8) }

        const val MIN_WPM = 10
        const val MAX_WPM = 50
        const val MIN_TONE_HZ = 300
        const val MAX_TONE_HZ = 1200

        fun fromMap(m: Map<String, String?>): CwConfig {
            val d = CwConfig()
            return CwConfig(
                enabled = m["cw_enabled"]?.toBooleanStrictOrNull() ?: d.enabled,
                via = m["cw_via"]?.let { v -> CwVia.entries.firstOrNull { it.name == v } } ?: d.via,
                daemon = m["cw_daemon"] ?: d.daemon,
                device = m["cw_device"] ?: d.device,
                line = m["cw_line"]?.let { v -> CwLine.entries.firstOrNull { it.name == v } } ?: d.line,
                invert = m["cw_invert"]?.toBooleanStrictOrNull() ?: d.invert,
                ptt = m["cw_ptt"]?.toBooleanStrictOrNull() ?: d.ptt,
                wpm = m["cw_wpm"]?.toIntOrNull()?.coerceIn(MIN_WPM, MAX_WPM) ?: d.wpm,
                // Before 2.9.3 there was one set, made for contests: it becomes the contest set, and stays the everyday
                // one only when it was changed (the untouched one gives way to the new everyday defaults).
                messages = run {
                    val old = DEFAULT_MESSAGES.indices.map { i -> m["cw_msg${i + 1}"] }
                    val fresh = m["cw_cmsg1"] == null && old.withIndex().all { (i, v) -> v == null || v == DEFAULT_CONTEST_MESSAGES[i] }
                    if (fresh) DEFAULT_MESSAGES else old.mapIndexed { i, v -> v ?: DEFAULT_MESSAGES[i] }
                },
                contestMessages = DEFAULT_CONTEST_MESSAGES.indices.map { i ->
                    m["cw_cmsg${i + 1}"] ?: m["cw_msg${i + 1}"] ?: DEFAULT_CONTEST_MESSAGES[i]
                },
                names = List(8) { i -> m["cw_name${i + 1}"].orEmpty().take(MAX_NAME) },
                contestNames = List(8) { i -> m["cw_cname${i + 1}"].orEmpty().take(MAX_NAME) },
                pttLeadMs = m["cw_ptt_lead"]?.toIntOrNull()?.coerceIn(0, MAX_PTT_MS) ?: d.pttLeadMs,
                pttTailMs = m["cw_ptt_tail"]?.toIntOrNull()?.coerceIn(0, MAX_PTT_MS) ?: d.pttTailMs,
                pttDevice = m["cw_ptt_device"] ?: d.pttDevice,
                pttLine = m["cw_ptt_line"]?.let { v -> CwLine.entries.firstOrNull { it.name == v } } ?: d.pttLine,
                keyMode = m["cw_key_mode"]?.let { v -> CwKeyMode.entries.firstOrNull { it.name == v } } ?: d.keyMode,
                sidetone = m["cw_sidetone"]?.toBooleanStrictOrNull() ?: d.sidetone,
                sidetoneVolume = m["cw_sidetone_volume"]?.toIntOrNull()?.coerceIn(0, 100) ?: d.sidetoneVolume,
                sidetoneHz = m["cw_sidetone_hz"]?.toIntOrNull()?.coerceIn(MIN_TONE_HZ, MAX_TONE_HZ) ?: d.sidetoneHz,
                screenKey = m["cw_screen_key"]?.let { v -> CwKeyMode.entries.firstOrNull { it.name == v } } ?: d.screenKey,
            )
        }

        val KEYS = CwConfig().toMap().keys
    }
}

/** The fields of the card a message takes its words from. */
object CwMacros {
    // Both braces escaped: Android's regular expressions (ICU) refuse a lone "}".
    private val FIELD = Regex("""\{([A-Za-z]+)\}""")

    /** "{CALL}" and the like: what they mean, for the settings. */
    val HELP get() = tr("{MYCALL} — мой позывной, {CALL} — позывной корреспондента, {RST} — RST отправленный, {NR} — контрольный номер отправленный, {NAME} — имя корреспондента, {MYLOC} — мой локатор")

    /** [template] with the fields filled; unknown or empty ones vanish, spaces are squeezed. Latin capitals for Morse. */
    fun expand(template: String, myCall: String, call: String, rst: String, nr: String, name: String = "", myLoc: String = ""): String {
        val values = mapOf("MYCALL" to myCall, "CALL" to call, "RST" to rst, "NR" to nr, "EXCH" to nr, "NAME" to name, "MYLOC" to myLoc)
        return FIELD.replace(template) { m -> values[m.groupValues[1].uppercase()].orEmpty() }
            .uppercase().trim().replace(Regex("""\s+"""), " ")
    }
}

/**
 * Keying by hand from an external keyboard while the QSO card is in CW. [OFF]: the keys type as usual. [STRAIGHT]: a
 * key held down keys the radio, as a straight key. [IAMBIC_A], [IAMBIC_B]: two keys are the dot and dash paddles of an
 * electronic keyer. Which keys (left and right Ctrl, [ and ] by default) is set as for the Morse trainer.
 */
enum class CwKeyMode {
    OFF, STRAIGHT, IAMBIC_A, IAMBIC_B;

    val title: String
        get() = when (this) {
            OFF -> tr("Выкл.")
            STRAIGHT -> tr("Прямой ключ")
            IAMBIC_A -> tr("Ямбический A")
            IAMBIC_B -> tr("Ямбический B")
        }

    val keyType: ru.r3xed.qsolog.morse.KeyType
        get() = when (this) {
            IAMBIC_A -> ru.r3xed.qsolog.morse.KeyType.IAMBIC_A
            IAMBIC_B -> ru.r3xed.qsolog.morse.KeyType.IAMBIC_B
            else -> ru.r3xed.qsolog.morse.KeyType.STRAIGHT
        }
}

/** The adapter's lines; opened once and kept open while the key line is on. */
interface KeyLine : Closeable {
    fun key(down: Boolean)
    fun ptt(on: Boolean)
}

sealed interface CwState {
    data object Idle : CwState
    /** [text] is being sent; [done] characters of it are out. */
    data class Sending(val text: String, val done: Int) : CwState
    data class Failed(val message: String) : CwState
}

/** What sends the messages: [CwKeyer] on a line of an adapter, or [CwDaemon] over the network. */
interface CwSender {
    var wpm: Int
    fun send(text: String)
    /** Stops the message being sent and drops the ones waiting. */
    fun stop()
    fun close()

    /** Keys the radio by hand (a straight key or a paddle keyer here); false when this sender cannot — it takes only text. */
    fun hand(down: Boolean): Boolean = false

    /**
     * Live typing (GitHub #13): [text] typed in the live line goes out after what is waiting, a space too (the pause
     * between words). PTT holds between the letters as after keying by hand.
     */
    fun type(text: String) = send(text)

    /** Backspace in the live line: the last [n] typed characters not sent yet are dropped; how many were. */
    fun untype(n: Int): Int = 0

    /** Typed characters not sent yet (the one going out counts); 0 when this sender cannot tell. */
    fun typedWaiting(): Int = 0
}

/**
 * cwdaemon keys the radio far away; [mirror] plays the same texts on a line of nothing, so the speaker here beeps along
 * (see [CwKeyer.onKey]). The state is the daemon's.
 */
class MirroredSender(val main: CwSender, private val mirror: CwSender) : CwSender {
    override var wpm: Int
        get() = main.wpm
        set(v) { main.wpm = v; mirror.wpm = v }

    override fun send(text: String) { main.send(text); mirror.send(text) }
    override fun type(text: String) { main.type(text); mirror.type(text) }
    override fun untype(n: Int): Int = main.untype(n).also { mirror.untype(it) }
    override fun typedWaiting(): Int = main.typedWaiting()
    override fun stop() { main.stop(); mirror.stop() }
    override fun close() { main.close(); mirror.close() }
}

/** A key line of nothing: for [MirroredSender]'s speaker-only keyer. */
object NoLine : KeyLine {
    override fun key(down: Boolean) = Unit
    override fun ptt(on: Boolean) = Unit
    override fun close() = Unit
}

/**
 * Sends texts in Morse on its own thread, one after another. Element times are counted from the start of the message,
 * so a late wake-up does not pile up: at 24 WPM a dot is 50 ms, and a millisecond or two of USB delay does not matter.
 */
class CwKeyer(
    private val open: () -> KeyLine,
    private val onState: (CwState) -> Unit,
    @Volatile override var wpm: Int = 24,
    private val usePtt: Boolean = false,
    /** Every key down and up, for the speaker's self-monitoring tone. */
    private val onKey: (Boolean) -> Unit = {},
    /** PTT before the first sign, ms. */
    private val pttLeadMs: Int = 30,
    /** PTT after the last sign of a message, ms. */
    private val pttTailMs: Int = 30,
    /** A line about how exactly each message was keyed (lateness of the switching, time the port took), for a log file. */
    private val onTiming: (String) -> Unit = {},
) : CwSender {
    /** A message, or one character typed in the live line ([live]: PTT holds after it, Backspace may take it back). */
    private class Item(val text: String, val live: Boolean)

    private val queue = java.util.concurrent.LinkedBlockingDeque<Item>()
    /** The item being sent now. */
    @Volatile private var current: Item? = null
    @Volatile private var abort = false
    @Volatile private var running = true
    private var line: KeyLine? = null
    private val lineLock = Any()
    /**
     * PTT is on. After a message it goes off [pttTailMs] later, unless the next message is waiting; after keying by
     * hand it stays on for [HAND_HANG_MS] of silence, so the radio does not switch between the letters.
     */
    @Volatile private var pttOn = false
    @Volatile private var lastKeyAt = 0L
    @Volatile private var handDown = false
    // The highest priority: on Windows a thread of normal priority waits for its turn after waking.
    private val thread = Thread(::loop, "CW").apply { isDaemon = true; priority = Thread.MAX_PRIORITY; start() }

    /** The switchings of the message being sent: how late each came (ns), how long the port took to switch (ns). */
    private val lateNs = ArrayList<Long>()
    private val callNs = ArrayList<Long>()

    private fun line(): KeyLine = synchronized(lineLock) { line ?: open().also { line = it } }

    private fun key(l: KeyLine, down: Boolean) {
        l.key(down)
        onKey(down)
        lastKeyAt = System.currentTimeMillis()
    }

    override fun hand(down: Boolean): Boolean {
        // A key pressed by hand cuts the message being sent.
        if (down && (sending || queue.isNotEmpty())) stop()
        try {
            val l = line()
            if (down && usePtt && !pttOn) {
                l.ptt(true)
                pttOn = true
            }
            handDown = down
            key(l, down)
        } catch (e: Exception) {
            handDown = false
            onState(CwState.Failed(e.message?.ifBlank { null } ?: e.javaClass.simpleName))
        }
        return true
    }

    @Volatile private var sending = false

    override fun send(text: String) {
        if (text.isBlank()) return
        abort = false
        queue.add(Item(text, false))
    }

    override fun type(text: String) {
        abort = false
        for (ch in text) {
            if (ch.isWhitespace()) queue.add(Item(" ", true))
            else if (MorseCode.code(ch) != null) queue.add(Item(ch.uppercaseChar().toString(), true))
        }
    }

    override fun untype(n: Int): Int {
        var k = 0
        while (k < n) {
            val last = queue.peekLast() ?: break
            // The keying thread may have just taken it: then it is out, and so is everything before it.
            if (!last.live || !queue.removeLastOccurrence(last)) break
            k++
        }
        return k
    }

    override fun typedWaiting(): Int = queue.count { it.live } + (if (current?.live == true) 1 else 0)

    override fun stop() {
        queue.clear()
        abort = true
    }

    override fun close() {
        running = false
        stop()
        thread.interrupt()
    }

    private fun loop() {
        try {
            while (running) {
                val item = queue.poll(if (pttOn) 20 else 500, TimeUnit.MILLISECONDS)
                if (item == null) {
                    // Nothing more to send for a while (and no key held): the radio goes back to receive.
                    if (pttOn && !handDown && System.currentTimeMillis() - lastKeyAt > HAND_HANG_MS) {
                        runCatching { synchronized(lineLock) { line }?.ptt(false) }
                        pttOn = false
                    }
                    continue
                }
                abort = false
                try {
                    sending = true
                    current = item
                    val l = line()
                    play(l, item.text, item.live)
                    current = null
                    sending = false
                    onState(CwState.Idle)
                    // The message is out: PTT lets the radio go after its tail, unless the next one comes in time.
                    // A typed letter: PTT hangs as after keying by hand (the wait above lets it go), the next letter may be slow.
                    if (usePtt && pttOn && !handDown && !item.live) {
                        val next = if (pttTailMs > 0) queue.poll(pttTailMs.toLong(), TimeUnit.MILLISECONDS) else queue.poll()
                        if (next != null) queue.offerFirst(next)
                        else if (!handDown) {
                            runCatching { l.ptt(false) }
                            pttOn = false
                        }
                    }
                } catch (e: InterruptedException) {
                    break
                } catch (e: Exception) {
                    sending = false
                    current = null
                    synchronized(lineLock) {
                        runCatching { line?.close() }
                        line = null
                    }
                    pttOn = false
                    queue.clear()
                    onState(CwState.Failed(e.message?.ifBlank { null } ?: e.javaClass.simpleName))
                }
            }
        } catch (e: InterruptedException) {
            Unit
        } finally {
            runCatching { line?.key(false); line?.ptt(false) }
            onKey(false)
            runCatching { line?.close() }
            line = null
        }
    }

    /** [key] at the moment [at]: how late it came and how long the port took go into the message's figures. */
    private fun timed(l: KeyLine, down: Boolean, at: Long) {
        val before = System.nanoTime()
        key(l, down)
        val after = System.nanoTime()
        lateNs.add(before - at)
        callNs.add(after - before)
    }

    /** "24 WPM, 52 switchings: late 0.1 ms on average, 0.4 at most; the port 0.02 / 0.1 ms — CQ CQ DE R3XED". */
    private fun report(text: String) {
        if (lateNs.isEmpty()) return
        fun ms(ns: Double) = "%.2f".format(java.util.Locale.ROOT, ns / 1e6)
        val line = "${java.time.LocalDateTime.now().withNano(0)} $wpm WPM, ${lateNs.size} " +
            "переключений: опоздание ${ms(lateNs.average())} мс в среднем, ${ms(lateNs.max().toDouble())} мс наибольшее; " +
            "порт ${ms(callNs.average())} / ${ms(callNs.max().toDouble())} мс — $text"
        lateNs.clear()
        callNs.clear()
        runCatching { onTiming(line) }
    }

    private fun play(l: KeyLine, text: String, live: Boolean = false) {
        // A space typed while the radio is on receive: no need to switch it over for a pause.
        if (text.isBlank() && usePtt && !pttOn) return
        lateNs.clear()
        callNs.clear()
        var t = System.nanoTime()
        fun dot() = 1_200_000_000L / wpm.coerceIn(CwConfig.MIN_WPM, CwConfig.MAX_WPM)
        fun waitUntil(at: Long) = preciseWait(at) { abort }
        if (usePtt && !pttOn) {
            l.ptt(true)
            pttOn = true
            t += pttLeadMs.coerceAtLeast(0) * 1_000_000L // the radio switches to transmit
        }
        try {
            text.forEachIndexed { i, ch ->
                if (abort) return
                onState(CwState.Sending(text, i))
                if (ch.isWhitespace()) {
                    t += 4 * dot() // with the 3 after the last character: 7 between words
                    return@forEachIndexed
                }
                val code = MorseCode.code(ch.uppercaseChar()) ?: return@forEachIndexed
                code.forEachIndexed { j, e ->
                    waitUntil(t)
                    if (abort) return
                    timed(l, true, t)
                    t += (if (e == '-') 3 else 1) * dot()
                    waitUntil(t)
                    timed(l, false, t)
                    if (j < code.length - 1) t += dot()
                }
                t += 3 * dot()
            }
            waitUntil(t)
            if (!live) report(text)
        } finally {
            key(l, false)
            // A stopped message lets the radio go at once; otherwise PTT hangs a moment for the next letters.
            if (usePtt && abort) {
                l.ptt(false)
                pttOn = false
            }
        }
    }
}

/** After keying by hand PTT stays on this long, so the radio does not switch between the letters keyed one by one. */
private const val HAND_HANG_MS = 700L

/**
 * Keying by hand from the card: the keyboard (or the phone's screen) is a straight key or the paddles of an iambic
 * keyer ([type]). A thread looks at the paddles every millisecond and keys through [keyDown]; [decoder] turns what was
 * keyed into letters for the tape. A sender that cannot key by hand (cwdaemon) gets the letters as text instead.
 */
class CwHand(
    type: ru.r3xed.qsolog.morse.KeyType,
    wpm: Int,
    private val keyDown: (Boolean) -> Boolean,
    private val onText: (String) -> Unit,
    private val onTone: (Boolean) -> Unit = {},
) {
    val session = ru.r3xed.qsolog.morse.MorseKeySession(wpm, type, cyrillic = false)
    @Volatile private var running = true
    private var tone = false
    private var direct = true
    private var told = 0

    /** What has been keyed so far, as letters. */
    fun text(): String = session.read(System.nanoTime() / 1_000_000) { it.text }

    fun clear() {
        session.clear()
        told = 0
    }

    private val thread = Thread({
        try {
            while (running) {
                val now = System.nanoTime()
                val on = session.toneAt(now / 1_000_000)
                if (on != tone) {
                    tone = on
                    onTone(on)
                    if (direct && !keyDown(on)) direct = false
                }
                // Letters as text for a sender that cannot be keyed by hand (the tape reads [text] itself).
                if (!direct) {
                    val t = text()
                    if (t.length > told) onText(t.substring(told))
                    told = t.length
                }
                val busy = on || session.dit || session.dah || session.straight
                if (busy) preciseWait(now + 1_000_000) else LockSupport.parkNanos(4_000_000)
            }
        } catch (e: InterruptedException) {
            Unit
        } finally {
            if (tone) { onTone(false); if (direct) keyDown(false) }
        }
    }, "CW-hand").apply { isDaemon = true; priority = Thread.MAX_PRIORITY; start() }

    /** A paddle or the straight key: 0 straight, 1 dot, 2 dash (see [ru.r3xed.qsolog.morse.MorseKeySession.press]). */
    fun press(which: Int, down: Boolean) = session.press(which, down)

    fun close() {
        running = false
        thread.interrupt()
    }
}
