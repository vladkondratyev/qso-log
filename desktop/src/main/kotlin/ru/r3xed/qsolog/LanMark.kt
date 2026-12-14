package ru.r3xed.qsolog

import ru.r3xed.qsolog.lan.LanNet
import java.io.File
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * The router of a network — its address and hardware (MAC) address: half the homes and cafés of the world have
 * 192.168.1.x, and only the router tells one's own from another. Read from the system's own tables; blank when they
 * do not say (then the network counts as a new one and the user is asked).
 */
internal object LanMark {
    private val MAC = Regex("(?i)\\b[0-9a-f]{1,2}([:-][0-9a-f]{1,2}){5}\\b")

    fun of(n: LanNet): String {
        val gw = gateway(n) ?: return ""
        // A word to the router fills the table of hardware addresses after sleep.
        val mac = mac(gw) ?: run { runCatching { InetAddress.getByName(gw).isReachable(700) }; mac(gw) }
        return "$gw|${mac.orEmpty()}"
    }

    private fun gateway(n: LanNet): String? = when {
        IS_WINDOWS -> run("route", "print", "-4", "0.0.0.0").map { it.trim().split(Regex("\\s+")) }
            .firstOrNull { it.size >= 4 && it[0] == "0.0.0.0" && it[1] == "0.0.0.0" && it[3] == n.address }?.get(2)
        IS_MAC -> run("/usr/sbin/netstat", "-rn", "-f", "inet").map { it.trim().split(Regex("\\s+")) }
            .firstOrNull { it.size >= 4 && it[0] == "default" && it[3] == n.iface }?.get(1)
        else -> runCatching { File("/proc/net/route").readLines() }.getOrDefault(emptyList()).drop(1).map { it.trim().split(Regex("\\s+")) }
            .firstOrNull { it.size > 3 && it[0] == n.iface && it[1] == "00000000" }
            ?.get(2)?.chunked(2)?.reversed()?.joinToString(".") { it.toInt(16).toString() }
    }?.takeIf { g -> g.count { it == '.' } == 3 && g in n }

    private fun mac(gw: String): String? {
        val lines = when {
            IS_WINDOWS -> run("arp", "-a", gw)
            IS_MAC -> run("/usr/sbin/arp", "-n", gw)
            else -> runCatching { File("/proc/net/arp").readLines() }.getOrDefault(emptyList())
        }
        return lines.firstOrNull { l -> l.contains(Regex("(^|[\\s(])" + Regex.escape(gw) + "([\\s)]|$)")) && MAC.containsMatchIn(l) }
            ?.let { MAC.find(it)?.value?.lowercase()?.replace('-', ':')?.split(':')?.joinToString(":") { p -> p.padStart(2, '0') } }
            ?.takeIf { it != "00:00:00:00:00:00" }
    }

    private fun run(vararg cmd: String): List<String> = runCatching {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        p.outputStream.close()
        val text = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(3, TimeUnit.SECONDS)) p.destroy()
        text.lines()
    }.getOrDefault(emptyList())
}
