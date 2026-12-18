package ru.r3xed.qsolog

import com.fazecast.jSerialComm.SerialPort
import ru.r3xed.qsolog.cat.CatConfig
import ru.r3xed.qsolog.cat.CatLink
import ru.r3xed.qsolog.cat.CatLinkType
import ru.r3xed.qsolog.cat.CatProtocol
import ru.r3xed.qsolog.cat.IcomLanLink
import ru.r3xed.qsolog.cat.OmniRigDriver
import ru.r3xed.qsolog.cat.StreamLink
import ru.r3xed.qsolog.cat.tcpLink
import ru.r3xed.qsolog.cw.CwConfig
import ru.r3xed.qsolog.cw.CwLine
import ru.r3xed.qsolog.cw.KeyLine
import java.io.IOException

/** A COM port the computer has: [key] is kept in the settings, [title] is shown. */
data class CatDevice(val key: String, val title: String)

/** The computer's ways to the transceiver: a COM port (the radio's USB, a CI-V or CAT cable) or the network. */
object CatDesktop {
    fun ports(): List<CatDevice> = try {
        SerialPort.getCommPorts()
            // macOS lists each port twice: the "tty." twin waits for a carrier, the "cu." one is for programs.
            .filter { !it.systemPortName.startsWith("tty.") }
            .map { p ->
                val about = listOf(p.descriptivePortName, p.portDescription).map { it.trim() }.filter { it.isNotEmpty() && it != p.systemPortName }.distinct().joinToString(" · ")
                CatDevice(p.systemPortName, if (about.isEmpty()) p.systemPortName else "${p.systemPortName} — $about")
            }
            .sortedBy { it.key }
    } catch (e: Throwable) {
        emptyList() // no native library for this system: the network still works
    }

    /**
     * The port taken when none is chosen in the settings: a USB adapter or the radio's own USB first. The system's own
     * ports are never taken by themselves — macOS's Bluetooth-Incoming-Port and debug-console, the console UART of a
     * Raspberry Pi: nobody reads them, and the commands pile up there. Chosen in the settings, any of them still opens.
     */
    private fun autoPort(): String? = runCatching {
        pickPort(SerialPort.getCommPorts().filter { !it.systemPortName.startsWith("tty.") }.map { it.systemPortName to (it.vendorID > 0) })
    }.getOrNull()

    /** [ports]: the name and whether it is a USB device. */
    internal fun pickPort(ports: List<Pair<String, Boolean>>): String? {
        val own = ports.filter { (name, _) -> SERVICE_PORT.none { it.containsMatchIn(name) } }.sortedBy { it.first }
        return (own.firstOrNull { it.second } ?: own.firstOrNull())?.first
    }

    private val SERVICE_PORT = listOf(
        Regex("Bluetooth-Incoming-Port|debug-console", RegexOption.IGNORE_CASE),
        Regex("^tty(S|AMA|printk|GS|THS|mxc|FIQ)\\d*$"),
    )

    /** Bytes a port may still hold unsent before the next command, and how long it may take to send them. */
    private const val WRITE_QUEUE = 256
    private const val WRITE_STALL_MS = 1500L

    /**
     * Waits until [p] has sent most of what it was given. A port nobody reads never does, and jSerialComm then repeats
     * the write for ever, keeping a whole processor core busy (3.6.1); so it is never let to fill up.
     */
    private fun awaitDrained(p: SerialPort, name: String) {
        val deadline = System.currentTimeMillis() + WRITE_STALL_MS
        while (p.bytesAwaitingWrite() > WRITE_QUEUE) {
            if (System.currentTimeMillis() >= deadline) throw IOException(tr("Порт %s не принимает данные: выберите порт трансивера в настройках CAT", name))
            Thread.sleep(10)
        }
    }

    /** Opens the link of [c]. Throws with a message for the user when it cannot. */
    fun open(c: CatConfig, baud: Int = c.baud): CatLink = when {
        c.protocol == CatProtocol.OMNIRIG -> openOmniRig(c)
        c.viaIcomLan -> IcomLanLink(c.host, c.port, c.lanUser, c.lanPassword, computer = computerName())
        c.protocol == CatProtocol.TCI -> ru.r3xed.qsolog.cat.WebSocketLink.open(c.host, c.port)
        c.protocol.network || c.link == CatLinkType.NETWORK -> tcpLink(c.host, c.port)
        else -> openSerial(c, baud)
    }

    /** "QSO-LOG-SHACK": the name the radio shows for the connected program (16 characters at most). */
    private fun computerName(): String =
        "QSO-LOG-" + (System.getenv("COMPUTERNAME") ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull() ?: "PC").take(8)

    /**
     * OmniRig through a PowerShell helper (see [OmniRigDriver.SCRIPT]): its first line says whether OmniRig is there.
     */
    private fun openOmniRig(c: CatConfig): CatLink {
        if (!IS_WINDOWS) throw IOException(tr("OmniRig работает только в Windows"))
        val script = java.io.File(AppDirs.data, "omnirig.ps1")
        script.writeText(OmniRigDriver.SCRIPT)
        val p = try {
            ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.absolutePath, c.omniRig.toString())
                .redirectErrorStream(true).start()
        } catch (e: IOException) {
            throw IOException(tr("Не удалось запустить PowerShell для OmniRig: %s", e.message ?: ""))
        }
        // The first line, byte by byte: the rest of the stream belongs to the link's reader.
        val first = StringBuilder()
        val deadline = System.currentTimeMillis() + 15_000
        val input = p.inputStream
        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val b = input.read()
                if (b < 0 || b == '\n'.code) break
                if (b != '\r'.code) first.append(b.toChar())
            } else if (!p.isAlive) break else Thread.sleep(20)
        }
        val line = first.toString().trim()
        if (!line.startsWith("OK")) {
            p.destroy()
            throw IOException(
                if (line.startsWith("ERR")) tr("OmniRig не найден: установите OmniRig и настройте в нём трансивер (Rig 1 или Rig 2). %s", line.removePrefix("ERR").trim())
                else tr("OmniRig не ответил")
            )
        }
        return StreamLink(input, p.outputStream) { p.destroy() }
    }

    private fun openSerial(c: CatConfig, baud: Int): CatLink {
        val name = c.device.ifBlank { autoPort() }
            ?: throw IOException(tr("COM-порт не найден. Подключите трансивер кабелем USB или интерфейсом CAT/CI-V и нажмите «Обновить список»."))
        val p = SerialPort.getCommPort(name)
        p.setComPortParameters(baud, 8, if (c.protocol == CatProtocol.YAESU_OLD || c.protocol == CatProtocol.YAESU_LEGACY) SerialPort.TWO_STOP_BITS else SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
        p.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED)
        p.setComPortTimeouts(SerialPort.TIMEOUT_NONBLOCKING, 0, 0)
        if (!p.openPort()) throw IOException(tr("Не удалось открыть порт %s: он занят другой программой или нет доступа", name))
        // DTR and RTS may key the transmitter or send CW (the radio's "USB SEND / USB keying" settings): keep them low.
        // RTS is on for radios that send only while it is (RTS/CTS flow control of the TS-590, TS-890, TS-990).
        p.clearDTR()
        if (c.rtsOn) p.setRTS() else p.clearRTS()
        catPort = name to p
        return object : CatLink {
            override fun write(b: ByteArray) {
                awaitDrained(p, name)
                if (p.writeBytes(b, b.size) < 0) throw IOException(tr("Порт %s закрыт", name))
            }

            override fun read(buf: ByteArray, timeoutMs: Int): Int {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (true) {
                    val n = p.bytesAvailable()
                    if (n < 0) throw IOException(tr("Порт %s закрыт", name))
                    if (n > 0) return p.readBytes(buf, minOf(n, buf.size)).coerceAtLeast(0)
                    if (System.currentTimeMillis() >= deadline) return 0
                    Thread.sleep(3)
                }
            }

            override fun close() {
                if (catPort?.second === p) catPort = null
                p.closePort()
            }
        }
    }

    /** The CAT's open COM port: the CW key line on the same port switches its DTR or RTS (one port, two uses). */
    @Volatile private var catPort: Pair<String, SerialPort>? = null

    /**
     * The CW key line: [CwConfig.line] of the COM port [CwConfig.device]. When CAT already has that port open (one
     * CP2102 cable for both CI-V and the key), it is shared — a port opens only once.
     */
    fun openKeyLine(c: CwConfig): KeyLine {
        val name = c.device.ifBlank { autoPort() } ?: throw IOException(tr("COM-порт ключа не выбран"))
        val shared = catPort?.takeIf { it.first == name }?.second
        val p = shared ?: openLinePort(name)
        // PTT on a port of its own (the CAT's port, or a second adapter); otherwise the key port's second line.
        val pttName = c.pttDevice.takeIf { c.ptt && it.isNotBlank() && it != name }
        val pttShared = pttName?.let { n -> catPort?.takeIf { it.first == n }?.second }
        val pp = pttName?.let { n ->
            pttShared ?: runCatching { openLinePort(n) }.getOrElse { e -> if (shared == null) p.closePort(); throw e }
        }
        fun set(port: SerialPort, line: CwLine, on: Boolean) {
            if (line == CwLine.DTR) { if (on) port.setDTR() else port.clearDTR() } else { if (on) port.setRTS() else port.clearRTS() }
        }
        val pttPort = pp ?: p
        val pttLine = if (pp != null) c.pttLine else if (c.line == CwLine.DTR) CwLine.RTS else CwLine.DTR
        set(p, c.line, c.invert)
        return object : KeyLine {
            override fun key(down: Boolean) = set(p, c.line, down != c.invert)
            override fun ptt(on: Boolean) = set(pttPort, pttLine, on)
            override fun close() {
                runCatching { set(p, c.line, false) }
                if (pp != null) runCatching { set(pp, pttLine, false) }
                if (shared == null) p.closePort()
                if (pp != null && pttShared == null) pp.closePort()
            }
        }
    }

    /** A COM port for its modem lines only (the key, PTT): both lines low. */
    private fun openLinePort(name: String): SerialPort = SerialPort.getCommPort(name).also {
        it.setComPortParameters(9600, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
        it.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED)
        if (!it.openPort()) throw IOException(tr("Не удалось открыть порт %s: он занят другой программой или нет доступа", name))
        it.clearDTR()
        it.clearRTS()
    }
}
