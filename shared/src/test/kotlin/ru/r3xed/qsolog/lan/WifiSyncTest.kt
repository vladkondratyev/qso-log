package ru.r3xed.qsolog.lan

import ru.r3xed.qsolog.data.LanSync
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.SyncStore
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two (and more) devices on this computer's loopback, each with its own port: the real sockets, TLS and pairing. */
class WifiSyncTest {
    private class Log : SyncStore {
        val rows = LinkedHashMap<String, Qso>()
        val gone = HashMap<String, Long>()
        @Synchronized fun add(call: String, min: Int): String { val u = UUID.randomUUID().toString(); rows[u] = Qso(uid = u, call = call, timeUtc = T0 + min * 60_000L, band = "20m", mode = "CW", updatedAt = T0); return u }
        @Synchronized fun calls() = rows.values.map { it.call }.sorted()
        @Synchronized override fun changedSince(t: Long) = rows.values.filter { it.updatedAt > t }
        @Synchronized override fun deletedSince(t: Long) = gone.filter { it.value > t }.toList()
        @Synchronized override fun byUid(uid: String) = rows[uid]
        @Synchronized override fun insert(q: Qso) { rows[q.uid] = q }
        @Synchronized override fun update(q: Qso) { rows[q.uid] = q }
        @Synchronized override fun deleteByUid(uid: String) { rows.remove(uid) }
        @Synchronized override fun changeUid(old: String, new: String) { rows.remove(old)?.let { rows[new] = it.copy(uid = new) } }
        @Synchronized override fun markDeleted(uid: String, at: Long) { gone[uid] = at }
    }

    private val all = CopyOnWriteArrayList<WifiSync>()
    private val dir = File.createTempFile("wifi-sync", "").apply { delete(); mkdirs() }

    private fun freePort() = ServerSocket(0).use { it.localPort }

    private inner class Device(name: String, val log: Log = Log(), file: File = File(dir, "$name-${UUID.randomUUID()}.json"), var nets: List<LanNet> = listOf(LanNet("lo", "127.0.0.1", 8, "127.0.0.1"))) {
        var copies = 0
        val sync = WifiSync(file, log, name, backup = { copies++ }, findNets = { nets }, quietMs = 200)
        val port = if (sync.state.port == LanSync.DEFAULT_PORT) freePort().also { sync.setPort(it) } else sync.state.port
        val s get() = sync.state
        init { all += sync; sync.start() }
        fun home() { assertEquals(null, s.net); sync.window(true); until { s.net != null }; sync.allowNet(true) }
    }

    @AfterTest
    fun end() { all.forEach { it.stop() }; dir.deleteRecursively() }

    private fun until(what: String = "", ms: Long = 15_000, ok: () -> Boolean) {
        val t = System.currentTimeMillis() + ms
        while (!ok()) { if (System.currentTimeMillis() > t) throw AssertionError("waited for $what: " + all.map { it.state }); Thread.sleep(20) }
    }

    private fun pair(a: Device, b: Device, yesA: LanSync.Access? = LanSync.Access(), yesB: LanSync.Access? = LanSync.Access()) {
        a.sync.window(true); b.sync.window(true)
        a.sync.waitForDevice()
        until("the port") { a.s.open }
        b.sync.pairWith("127.0.0.1:${a.port}")
        until("the codes") { a.s.pairing is LanPairing.Compare && b.s.pairing is LanPairing.Compare }
        assertEquals((a.s.pairing as LanPairing.Compare).code, (b.s.pairing as LanPairing.Compare).code)
        a.sync.answerPairing(yesA); b.sync.answerPairing(yesB)
    }

    @Test
    fun pairedOnceThenByItself() {
        val pc = Device("PC"); val phone = Device("Phone")
        pc.log.add("R1DEMO", 1); phone.log.add("R2DEMO", 2)
        pc.home(); phone.home()
        // Nothing is open before there is somebody to let in.
        pc.sync.setAuto(true); phone.sync.setAuto(true)
        Thread.sleep(300)
        assertFalse(pc.s.open)
        pair(pc, phone)
        until("the first exchange") { pc.log.calls() == listOf("R1DEMO", "R2DEMO") && phone.log.calls() == pc.log.calls() }
        assertEquals("Phone", pc.s.peers.single().name)
        until("both done") { pc.s.peers.single().lastAt > 0 && phone.s.peers.single().lastAt > 0 && pc.s.busy == null && phone.s.busy == null }
        assertEquals(1, pc.copies); assertEquals(1, phone.copies)
        pc.sync.window(false); phone.sync.window(false)
        // A contact logged later goes over on its own.
        phone.log.add("R3DEMO", 3); phone.sync.changed()
        until("the new contact") { "R3DEMO" in pc.log.calls() }
        // Access taken away: the other's next call gets nothing.
        pc.sync.revoke(pc.s.peers.single().fingerprint)
        until("the port to close") { !pc.s.open }
        phone.log.add("R4DEMO", 4); phone.sync.changed()
        until("the refusal") { !phone.s.peers.single().ok }
        assertFalse("R4DEMO" in pc.log.calls())
    }

    @Test
    fun noMeansNo() {
        val a = Device("A"); val b = Device("B"); a.home(); b.home()
        pair(a, b, yesA = null)
        until { a.s.pairing is LanPairing.Failed && b.s.pairing is LanPairing.Failed }
        assertTrue(a.s.peers.isEmpty() && b.s.peers.isEmpty())
    }

    @Test
    fun strangersAreRefused() {
        val a = Device("A"); val b = Device("B"); val c = Device("C")
        a.log.add("R1DEMO", 1)
        a.home(); b.home(); c.home()
        pair(a, b)
        until { b.s.peers.isNotEmpty() && a.s.peers.isNotEmpty() && a.s.pairing is LanPairing.Done }
        // Pairing is over: nobody else can knock.
        c.sync.window(true); c.sync.pairWith("127.0.0.1:${a.port}")
        until { c.s.pairing is LanPairing.Failed }
        assertEquals(1, a.s.peers.size)
        // A stranger with a key of its own asks for the log straight away.
        val stranger = LanIdentity.create()
        stranger.secure(Socket(InetAddress.getByName("127.0.0.1"), a.port), client = true).use { s ->
            s.soTimeout = 5000
            val d = LanSync.Snapshot(Log())
            LanSync.write(DataOutputStream(s.outputStream), mapOf("app" to "QSO-LOG", "version" to 2, "do" to "sync", "give" to true, "take" to true, "digests" to d.digests, "tombs" to d.tombs))
            val r = LanSync.read(DataInputStream(s.inputStream))
            assertEquals(false, r["ok"]); assertEquals("unknown", r["error"]); assertFalse("index" in r)
        }
        // An old version or another program: no TLS, no answer, a line in the list.
        Socket(InetAddress.getByName("127.0.0.1"), a.port).use { it.getOutputStream().write("GET / HTTP/1.0\r\n\r\n".toByteArray()); it.soTimeout = 5000; runCatching { while (it.getInputStream().read() >= 0) Unit } }
        until("the visits") { a.s.visits.count { !it.ok } >= 3 }
    }

    /** A foreign network: nothing opens until the user says so; an address outside the network is not called at all. */
    @Test
    fun onlyTheAllowedNetwork() {
        val a = Device("A"); val b = Device("B")
        a.home(); b.home(); a.sync.setAuto(true); b.sync.setAuto(true)
        pair(a, b)
        until { a.s.open && b.s.peers.isNotEmpty() && a.s.peers.isNotEmpty() }
        a.sync.window(false)
        a.nets = listOf(LanNet("lo", "127.0.0.1", 16, null))
        a.sync.chooseNet(a.nets.single())
        until("the question") { a.s.netAllowed == null && !a.s.open }
        a.sync.pairWith("192.168.77.1")
        until { a.s.pairing is LanPairing.Failed }
        a.sync.allowNet(null)
        until("this once") { a.s.open }
    }

    /** The router gave the other device a new address: nobody at the old one, one signal, and the answer brings the new. */
    @Test
    fun movedDeviceIsFoundByTheSignal() {
        val fa = File(dir, "moved.json")
        val a = Device("A", file = fa); val b = Device("B"); a.home(); b.home()
        pair(a, b)
        until { a.s.peers.isNotEmpty() && b.s.peers.isNotEmpty() && b.s.peers.single().lastAt > 0 && a.s.busy == null && b.s.busy == null }
        a.sync.stop()
        fa.writeText(fa.readText().replace("\"host\":\"127.0.0.1\"", "\"host\":\"127.0.0.9\""))
        val a2 = Device("A", log = a.log, file = fa)
        assertEquals("127.0.0.9", a2.s.peers.single().host)
        a2.sync.window(true); until { a2.s.netAllowed == true && a2.s.open }
        a2.log.add("R5DEMO", 5); a2.sync.syncNow()
        until("the signal's answer", 20_000) { "R5DEMO" in b.log.calls() }
        assertEquals("127.0.0.1", a2.s.peers.single().host)
    }

    /** The key and the devices survive a restart; a copied list without the key lets nobody in. */
    @Test
    fun rememberedAfterRestart() {
        val fa = File(dir, "a.json")
        val a = Device("A", file = fa); val b = Device("B"); a.home(); b.home()
        pair(a, b)
        until { a.s.peers.isNotEmpty() && b.s.peers.isNotEmpty() && b.s.peers.single().lastAt > 0 }
        a.sync.stop()
        val a2 = Device("A", log = a.log, file = fa)
        a2.sync.setAuto(true)
        until("the network is remembered") { a2.s.netAllowed == true && a2.s.open }
        b.log.add("R6DEMO", 6); b.sync.syncNow()
        until { "R6DEMO" in a2.log.calls() }
    }

    @Test
    fun subnet() {
        val n = LanNet("en0", "192.168.1.20", 24, "192.168.1.255")
        assertEquals("192.168.1.0/24", n.subnet)
        assertTrue("192.168.1.34" in n)
        assertFalse("192.168.2.34" in n); assertFalse("8.8.8.8" in n); assertFalse("example.com" in n)
    }

    private companion object { const val T0 = 1_790_341_860_000L }
}
