package ru.r3xed.qsolog

import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * The terminal under [Tui]: raw keys in, whole screens out. Linux and macOS through stty, Windows through its console
 * API; no library. Whatever ends the program, [close] gives the terminal back as it was.
 */
class Terminal private constructor(
    private val input: InputStream,
    private val output: OutputStream,
    private val sizeOf: () -> Pair<Int, Int>?,
    private val restore: () -> Unit,
) {
    private val bytes = LinkedBlockingQueue<Int>(4096)
    private var last: List<String> = emptyList()
    private var lastSize = 0 to 0
    private var closed = false

    /** The terminal was closed (the window, the SSH session): nothing more will come. */
    @Volatile var gone = false; private set

    init {
        // The alternate screen: what was in the terminal before comes back at the end. The cursor is hidden.
        raw("\u001b[?1049h\u001b[?25l\u001b[2J")
        Thread({
            runCatching { while (true) { val b = input.read(); if (b < 0) break; bytes.put(b) } }
            gone = true
        }, "tui-keys").apply { isDaemon = true; start() }
    }

    private fun raw(s: String) { output.write(s.toByteArray(Charsets.UTF_8)); output.flush() }

    /** Columns and rows; 80 × 24 when the terminal does not tell. */
    fun size(): Pair<Int, Int> = sizeOf()?.takeIf { it.first > 0 && it.second > 0 } ?: (80 to 24)

    /** Only the lines that changed are written: an SSH link over a slow network stays usable. */
    fun draw(lines: List<String>, size: Pair<Int, Int>) {
        val out = StringBuilder()
        if (size != lastSize) { out.append("\u001b[2J"); last = emptyList(); lastSize = size }
        lines.forEachIndexed { i, l -> if (last.getOrNull(i) != l) out.append("\u001b[").append(i + 1).append(";1H").append(Tui.Style.ansi(l)).append("\u001b[0m\u001b[K") }
        last = lines
        if (out.isNotEmpty()) raw(out.toString())
    }

    /** The next key as [Tui.key] names it, or null when none came within [ms]. */
    fun key(ms: Long): String? = bytes.poll(ms, TimeUnit.MILLISECONDS)?.let { decode(it) { bytes.poll(40, TimeUnit.MILLISECONDS) } }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        runCatching { raw("\u001b[0m\u001b[?25h\u001b[?1049l") }
        runCatching(restore)
    }

    companion object {
        fun open(): Terminal = if (IS_WINDOWS) windows() else unix()

        private fun stty(vararg a: String): String? {
            val p = ProcessBuilder(listOf("stty") + a).redirectInput(java.io.File("/dev/tty")).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val t = p.inputStream.bufferedReader().readText().trim()
            return t.takeIf { p.waitFor() == 0 }
        }

        private fun unix(): Terminal {
            val before = runCatching { stty("-g") }.getOrNull()?.ifBlank { null } ?: throw Exception(tr("Нужен терминал: запустите команду в окне терминала или через SSH"))
            // Ctrl+C still stops the program (isig); Ctrl+S and Ctrl+O are keys here, not the flow control.
            stty("-echo", "-icanon", "-ixon", "-iexten", "-icrnl", "min", "1", "time", "0")
            var size = runCatching { stty("size") }.getOrNull()
            // The window resized: asked anew only then, not by a process every second.
            runCatching { sun.misc.Signal.handle(sun.misc.Signal("WINCH")) { size = runCatching { stty("size") }.getOrNull() } }
            return Terminal(FileInputStream("/dev/tty"), FileOutputStream("/dev/tty"), { size?.split(' ')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { it[1] to it[0] } }, { stty(before) })
        }

        private fun windows(): Terminal {
            val k = com.sun.jna.platform.win32.Kernel32.INSTANCE
            val inH = k.GetStdHandle(-10); val outH = k.GetStdHandle(-11)
            val inMode = com.sun.jna.ptr.IntByReference(); val outMode = com.sun.jna.ptr.IntByReference()
            if (!k.GetConsoleMode(inH, inMode) || !k.GetConsoleMode(outH, outMode)) throw Exception(tr("Нужен терминал: запустите команду в окне терминала или через SSH"))
            // Keys as ANSI sequences, unbuffered, without echo; Ctrl+C still stops the program. Output understands ANSI.
            if (!k.SetConsoleMode(inH, 0x0201) || !k.SetConsoleMode(outH, outMode.value or 0x0005)) {
                k.SetConsoleMode(inH, inMode.value); k.SetConsoleMode(outH, outMode.value)
                throw Exception(tr("Нужна Windows 10 или новее"))
            }
            val inCp = k.GetConsoleCP(); val outCp = k.GetConsoleOutputCP()
            k.SetConsoleCP(65001); k.SetConsoleOutputCP(65001)
            fun size(): Pair<Int, Int>? {
                val i = com.sun.jna.platform.win32.Wincon.CONSOLE_SCREEN_BUFFER_INFO()
                return if (k.GetConsoleScreenBufferInfo(outH, i)) (i.srWindow.Right - i.srWindow.Left + 1) to (i.srWindow.Bottom - i.srWindow.Top + 1) else null
            }
            return Terminal(FileInputStream(java.io.FileDescriptor.`in`), FileOutputStream(java.io.FileDescriptor.out), ::size) {
                k.SetConsoleMode(inH, inMode.value); k.SetConsoleMode(outH, outMode.value); k.SetConsoleCP(inCp); k.SetConsoleOutputCP(outCp)
            }
        }

        private val CSI = mapOf(
            "A" to "Up", "B" to "Down", "C" to "Right", "D" to "Left", "H" to "Home", "F" to "End", "Z" to "BackTab", "P" to "F1", "Q" to "F2", "R" to "F3", "S" to "F4",
            "1~" to "Home", "7~" to "Home", "4~" to "End", "8~" to "End", "3~" to "Delete", "5~" to "PgUp", "6~" to "PgDn",
            "11~" to "F1", "12~" to "F2", "13~" to "F3", "14~" to "F4", "15~" to "F5", "17~" to "F6", "18~" to "F7", "19~" to "F8", "20~" to "F9", "21~" to "F10", "23~" to "F11", "24~" to "F12",
            // The Linux console (a Raspberry Pi's own screen) has F1–F5 of its own.
            "[A" to "F1", "[B" to "F2", "[C" to "F3", "[D" to "F4", "[E" to "F5",
        )

        /** One key from its first byte [b]; [next] gives the byte that follows at once, or null. Null — a key without a name. */
        fun decode(b: Int, next: () -> Int?): String? = when {
            b == 13 || b == 10 -> "Enter"
            b == 9 -> "Tab"
            b == 127 || b == 8 -> "Backspace"
            b == 31 -> "Ctrl+/"
            b in 1..26 -> "Ctrl+" + ('A' + b - 1)
            b == 27 -> when (val n = next()) {
                null -> "Esc"
                '['.code, 'O'.code -> {
                    val s = StringBuilder()
                    while (s.length < 12) {
                        val c = next() ?: break
                        s.append(c.toChar())
                        // "ESC [ [ A": the second bracket is a part, not the end.
                        if (c in 0x40..0x7E && !(c == '['.code && s.length == 1)) break
                    }
                    CSI[s.toString()]
                }
                else -> char(n, next)?.let { "Alt+" + it.uppercase() }
            }
            else -> char(b, next)
        }

        /** A character of UTF-8 (Russian letters take two bytes). */
        private fun char(b: Int, next: () -> Int?): String? {
            val n = when { b < 32 -> return null; b < 0x80 -> 1; b in 0xC2..0xDF -> 2; b in 0xE0..0xEF -> 3; b in 0xF0..0xF4 -> 4; else -> return null }
            val a = ByteArray(n)
            a[0] = b.toByte()
            for (i in 1 until n) a[i] = (next() ?: return null).toByte()
            return String(a, Charsets.UTF_8)
        }
    }
}
