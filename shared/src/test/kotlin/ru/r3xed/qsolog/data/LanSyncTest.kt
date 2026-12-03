package ru.r3xed.qsolog.data

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LanSyncTest {
    private val t0 = 1_790_341_860_000L

    private fun q(call: String, min: Int, updated: Long, uid: String = "") =
        Qso(uid = uid, call = call, timeUtc = t0 + min * 60_000L, band = "20m", mode = "CW", createdAt = updated, updatedAt = updated)

    private fun exchange(host: MemStore, client: MemStore, code: String = "123456", typed: String = code): Pair<LanSync.Result, LanSync.Result> {
        val done = CompletableFuture<Result<LanSync.Result>>()
        val h = LanSyncHost(host, code, "PC", { done.complete(it) }, port = 0)
        val c = LanSync.connect("127.0.0.1:${h.port}", typed, client, "Phone")
        return done.get(10, TimeUnit.SECONDS).getOrThrow() to c
    }

    @Test
    fun bothLogsEndTheSame() {
        val pc = MemStore()
        val phone = MemStore()
        val shared = pc.add(q("R1DEMO", 0, t0))
        phone.add(shared.copy(id = 0))
        // Edited later on the phone: the phone's copy wins.
        phone.edit(phone.byUid(shared.uid)!!.copy(name = "Ivan"))
        val onlyPc = pc.add(q("R2DEMO", 1, t0))
        val onlyPhone = phone.add(q("R3DEMO", 2, t0))
        // The same contact imported on both from one ADIF: two UUIDs, one contact.
        val twinPc = pc.add(q("R4DEMO", 3, t0))
        val twinPhone = phone.add(q("R4DEMO", 3, t0 + 5))
        // Deleted on the PC after it reached the phone.
        val gone = pc.add(q("R5DEMO", 4, t0))
        phone.add(gone.copy(id = 0))
        pc.remove(pc.byUid(gone.uid)!!)

        val (h, c) = exchange(pc, phone)
        fun calls(s: MemStore) = s.rows.map { it.call to it.uid }.sortedBy { it.first }
        assertEquals(calls(pc), calls(phone))
        assertEquals(listOf("R1DEMO", "R2DEMO", "R3DEMO", "R4DEMO"), pc.rows.map { it.call }.sorted())
        assertEquals("Ivan", pc.byUid(shared.uid)!!.name)
        assertTrue(phone.byUid(onlyPc.uid) != null && pc.byUid(onlyPhone.uid) != null)
        // The twin keeps the PC's UUID; the phone's newer change came along.
        assertNull(phone.byUid(twinPhone.uid))
        assertEquals(t0 + 5, pc.byUid(twinPc.uid)!!.updatedAt)
        assertNull(phone.byUid(gone.uid))
        assertTrue(gone.uid in phone.deleted)
        // What changed on each side is handed to the cloud sync.
        assertTrue(shared.uid in h.touched && onlyPhone.uid in h.touched)
        assertTrue(onlyPc.uid in c.touched && gone.uid in c.touched)
        assertEquals("Phone", h.peer)
        assertEquals("PC", c.peer)

        // A second exchange finds nothing to do.
        val (h2, c2) = exchange(pc, phone)
        assertEquals(0, h2.sent + h2.received + c2.sent + c2.received)
    }

    @Test
    fun wrongCodeIsRefused() {
        val done = CompletableFuture<Result<LanSync.Result>>()
        val h = LanSyncHost(MemStore(), "111111", "PC", { done.complete(it) }, port = 0)
        assertFailsWith<SyncException> { LanSync.connect("127.0.0.1:${h.port}", "222222", MemStore(), "Phone") }
        // The host still waits for the right code.
        val r = LanSync.connect("127.0.0.1:${h.port}", "111111", MemStore(), "Phone")
        assertEquals(0, r.received)
        assertTrue(done.get(5, TimeUnit.SECONDS).isSuccess)
    }

    /**
     * A (with the table) and B (without) exchange over Wi-Fi; then A syncs with the table and C, a third device on the
     * table, gets B's contacts and B's deletion. B's contacts are older than A's last push: only the UUIDs of the
     * exchange get them there. Needs SHEET_SYNC_URL (the local mock of Apps Script); skipped without it.
     */
    @Test
    fun wifiThenCloudReachesTheThirdDevice() = kotlinx.coroutines.runBlocking {
        val url = System.getenv("SHEET_SYNC_URL") ?: return@runBlocking
        val a = MemStore()
        val b = MemStore()
        val c = MemStore()
        val both = a.add(q("R7DEMO", 10, t0))
        var sa = SheetSync.sync(url, a, SyncState()).state
        var sc = SheetSync.sync(url, c, SyncState()).state
        assertTrue(c.byUid(both.uid) != null)
        // B: an old contact of its own, the shared one (by ADIF earlier) — deleted there.
        val fromB = b.add(q("R8DEMO", 11, 1000))
        b.add(both.copy(id = 0))
        Thread.sleep(5)
        b.remove(b.byUid(both.uid)!!)

        val (h, _) = exchange(a, b)
        assertTrue(a.byUid(fromB.uid) != null && a.byUid(both.uid) == null)
        sa = SheetSync.sync(url, a, sa, extra = h.touched).state
        sc = SheetSync.sync(url, c, sc).state
        assertTrue(c.byUid(fromB.uid) != null, "B's contact reached C through the table")
        assertNull(c.byUid(both.uid), "B's deletion reached C")
    }

    @Test
    fun addressWithAndWithoutPort() {
        assertEquals("192.168.1.20" to 7373, LanSync.parseAddress(" 192.168.1.20 "))
        assertEquals("192.168.1.20" to 7400, LanSync.parseAddress("192.168.1.20:7400"))
    }
}
