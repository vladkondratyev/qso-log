package ru.r3xed.qsolog.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LanSyncTest {
    private val t0 = 1_790_341_860_000L

    private fun q(call: String, min: Int, updated: Long, uid: String = "") =
        Qso(uid = uid, call = call, timeUtc = t0 + min * 60_000L, band = "20m", mode = "CW", createdAt = updated, updatedAt = updated)

    /** The two halves over a pipe: what they say to each other, without the network. Answerer's result first. */
    private fun exchange(host: SyncStore, client: SyncStore, hostMay: LanSync.Access = LanSync.Access(), clientMay: LanSync.Access = LanSync.Access()): Pair<LanSync.Result, LanSync.Result> {
        val toHost = PipedInputStream(1 shl 20); val toClient = PipedInputStream(1 shl 20)
        val hostOut = DataOutputStream(PipedOutputStream(toClient)); val clientOut = DataOutputStream(PipedOutputStream(toHost))
        val h = CompletableFuture.supplyAsync {
            val inp = DataInputStream(toHost)
            LanSync.answer(LanSync.read(inp), inp, hostOut, host, hostMay)
        }
        val c = LanSync.call(DataInputStream(toClient), clientOut, client, clientMay)
        return h.get(10, TimeUnit.SECONDS) to c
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

        // A second exchange finds nothing to do, and both say the same of their logs.
        val (h2, c2) = exchange(pc, phone)
        assertEquals(0, h2.sent + h2.received + c2.sent + c2.received)
        assertEquals(h2.digest, c2.digest)
    }

    /** In a big log one new contact moves one part of the index, and an edited callsign is still the same contact. */
    @Test
    fun onlyWhatDiffers() {
        val pc = MemStore(); val phone = MemStore()
        repeat(3000) { i -> val x = pc.add(q("R${i % 10}DEMO", i, t0)); phone.add(x.copy(id = 0)) }
        val edited = phone.rows[7]
        phone.edit(edited.copy(call = "R7DEMO/P"))
        pc.add(q("RA9DEMO", 9999, t0))
        val parts = (0 until 256).count { LanSync.Snapshot(pc).digests[it] != LanSync.Snapshot(phone).digests[it] }
        assertTrue(parts <= 3, "$parts parts")
        val (h, c) = exchange(pc, phone)
        assertEquals(1 to 1, h.sent to h.received)
        assertEquals(1 to 1, c.sent to c.received)
        assertEquals("R7DEMO/P", pc.byUid(edited.uid)!!.call)
        assertEquals(3001, pc.rows.size); assertEquals(3001, phone.rows.size)
    }

    /** «Только получать» and «только отправлять»: either side's word is enough. */
    @Test
    fun oneWay() {
        fun logs(): Pair<MemStore, MemStore> {
            val pc = MemStore(); val phone = MemStore()
            pc.add(q("R2DEMO", 1, t0)); phone.add(q("R3DEMO", 2, t0))
            pc.add(q("R4DEMO", 3, t0)); phone.add(q("R4DEMO", 3, t0 + 5).copy(name = "Ivan"))
            return pc to phone
        }
        logs().let { (pc, phone) ->
            exchange(pc, phone, hostMay = LanSync.Access(give = false))
            assertEquals(listOf("R2DEMO", "R3DEMO", "R4DEMO"), pc.rows.map { it.call }.sorted())
            // The newer twin came under the PC's own UUID: not a second contact.
            assertEquals("Ivan", pc.rows.single { it.call == "R4DEMO" }.name)
            assertEquals(listOf("R3DEMO", "R4DEMO"), phone.rows.map { it.call }.sorted())
        }
        logs().let { (pc, phone) ->
            exchange(pc, phone, clientMay = LanSync.Access(give = false))
            assertEquals(2, pc.rows.size)
            assertEquals("", pc.rows.single { it.call == "R4DEMO" }.name)
            assertEquals(3, phone.rows.size)
        }
        logs().let { (pc, phone) ->
            exchange(pc, phone, hostMay = LanSync.Access(take = false), clientMay = LanSync.Access(take = false))
            assertEquals(2 to 2, pc.rows.size to phone.rows.size)
        }
    }

    /** A wiped log must not quietly wipe the other: many deletions wait for the user, whoever calls. */
    @Test
    fun manyDeletionsWait() {
        for (wipedAnswers in listOf(true, false)) for (keep in listOf(true, false)) {
            val wiped = MemStore(); val full = MemStore()
            repeat(30) { i -> val x = wiped.add(q("R1DEMO", i, t0)); full.add(x.copy(id = 0)) }
            wiped.rows.toList().forEach { wiped.remove(it) }
            fun go() = if (wipedAnswers) exchange(wiped, full).second else exchange(full, wiped).first
            val r = go()
            assertEquals(30, r.held.size)
            assertEquals(30, full.rows.size)
            if (keep) LanSync.keepHeld(full, r.held) else LanSync.deleteHeld(full, r.held)
            val again = go()
            assertEquals(0, again.held.size)
            assertEquals(if (keep) 30 else 0, full.rows.size)
            assertEquals(if (keep) 30 else 0, wiped.rows.size)
        }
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
