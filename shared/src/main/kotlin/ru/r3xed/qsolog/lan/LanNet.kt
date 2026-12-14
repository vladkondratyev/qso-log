package ru.r3xed.qsolog.lan

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/** One home-network connection of this device: its address, the network's size and the address of everyone in it. */
data class LanNet(val iface: String, val address: String, val prefix: Int, val broadcast: String?) {
    /** "192.168.1.0/24" */
    val subnet: String get() = text(bits(address) and mask(prefix)) + "/" + prefix

    /** True when [other] is in this very network: nobody else is let in and nobody else is called. */
    operator fun contains(other: String): Boolean {
        val b = runCatching { bits(other) }.getOrNull() ?: return false
        return b and mask(prefix) == bits(address) and mask(prefix)
    }

    companion object {
        private fun mask(prefix: Int) = if (prefix <= 0) 0 else -1 shl (32 - prefix)
        private fun bits(a: String): Int {
            val p = a.split('.').map { it.toInt() }
            require(p.size == 4 && p.all { it in 0..255 })
            return p.fold(0) { s, x -> (s shl 8) or x }
        }
        private fun text(b: Int) = listOf(24, 16, 8, 0).joinToString(".") { ((b ushr it) and 0xFF).toString() }

        // Mobile data, VPN tunnels and the inner networks of virtual machines are not the home network.
        private val NOT_HOME = listOf("rmnet", "ccmni", "pdp", "v4-", "clat", "tun", "tap", "utun", "ppp", "ipsec", "wg", "docker", "br-", "veth", "virbr", "vmnet", "vboxnet", "awdl", "llw")

        /** The connections to choose from, the one the system itself would use first. */
        fun all(): List<LanNet> = System.getProperty("qsolog.addresses")?.split(',')?.map { LanNet("en0", it, if (it.startsWith("127.")) 8 else 24, null) } ?: runCatching {
            val main = mainAddress()
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { n -> runCatching { n.isUp && !n.isLoopback && !n.isPointToPoint }.getOrDefault(false) && NOT_HOME.none { n.name.startsWith(it) } }
                .flatMap { n ->
                    n.interfaceAddresses.orEmpty().filterNotNull().mapNotNull { a ->
                        val ip = a.address as? Inet4Address ?: return@mapNotNull null
                        // Only private addresses (10.x, 172.16–31.x, 192.168.x): never one seen from the internet.
                        if (!ip.isSiteLocalAddress || a.networkPrefixLength !in 8..30) return@mapNotNull null
                        LanNet(n.name, ip.hostAddress, a.networkPrefixLength.toInt(), a.broadcast?.hostAddress)
                    }
                }
                .sortedBy { if (it.address == main) 0 else if (it.address.startsWith("192.168.")) 1 else 2 }
        }.getOrDefault(emptyList())

        /** The address the system would go out from. Nothing is sent: a UDP socket only picks the way. */
        private fun mainAddress(): String? = runCatching {
            DatagramSocket().use { it.connect(InetAddress.getByName("192.0.2.1"), 9); it.localAddress.hostAddress }
        }.getOrNull()
    }
}
