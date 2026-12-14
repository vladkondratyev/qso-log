package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest

/**
 * The log exchanged between two paired devices of one local network, without Google (see [ru.r3xed.qsolog.lan.WifiSync]
 * for who is let in). Afterwards both logs hold the same contacts: the newer change of a contact wins (its UUID and
 * change time, as in the table sync), a deletion travels as a deletion, and the same contact logged on both under
 * different UUIDs (one ADIF imported twice) becomes one — the answering device's UUID stays.
 *
 * Messages: a 4-byte length and UTF-8 JSON, inside TLS. Only what differs is sent: the log is cut into [BUCKETS] parts by
 * callsign, minute, band and mode, and the devices first compare the parts' digests.
 *
 *  1. caller → {app, version, do:"sync", device, port, give, take, digests, tombs}
 *  2. answerer → {ok, device, give, take, buckets: [part…], tombs: [part…]} or {ok:false, error}
 *  3. caller → {index: [[uid, updated, key]…], deleted: [[uid, at]…]} of those parts
 *  4. answerer → {remap: {callerUid: answererUid}, columns, rows, deleted: [[uid, at]…], need: [uid…]}
 *  5. caller → {columns, rows} (the needed ones)
 *  6. answerer → {ok, sent, received}
 */
object LanSync {
    const val DEFAULT_PORT = 7373
    const val VERSION = 2
    const val APP = "QSO-LOG"
    private const val BUCKETS = 256

    /** So many deletions at once are not applied before the user says so. */
    const val MANY_DELETIONS = 20

    /** What makes two records the same contact when their UUIDs differ: callsign, minute, band, mode. */
    fun key(q: Qso) = q.call.uppercase() + "|" + q.timeUtc / 60_000 + "|" + q.band.lowercase() + "|" + q.mode.uppercase()

    data class Entry(val uid: String, val updated: Long, val key: String)

    /** What the answering device decided after seeing the other's index. */
    data class Plan(
        /** The other device's UUID → this one's (the same contact). */
        val remap: Map<String, String>,
        /** This device's records the other takes. */
        val send: Set<String>,
        /** The other's records (UUIDs after [remap]) this one takes. */
        val need: Set<String>,
        /** Deletions the other applies. */
        val deleteThere: Map<String, Long>,
        /** Deletions this device applies (the other deleted them later than they were changed here). */
        val deleteHere: Map<String, Long>,
    )

    /** The merge, as the answering device ("host") works it out: pure, so it is tested without a network. */
    fun plan(host: List<Entry>, hostDeleted: Map<String, Long>, client: List<Entry>, clientDeleted: Map<String, Long>): Plan {
        val hostByUid = host.associateBy { it.uid }
        val clientUids = client.map { it.uid }.toHashSet()
        val hostByKey = HashMap<String, Entry>()
        for (h in host) if (h.uid !in clientUids) hostByKey.putIfAbsent(h.key, h)
        val remap = HashMap<String, String>()
        val send = HashSet<String>()
        val need = HashSet<String>()
        val deleteThere = HashMap<String, Long>()
        val deleteHere = HashMap<String, Long>()
        val matched = HashSet<String>()
        for (c in client) {
            var h = hostByUid[c.uid]
            if (h == null && c.uid !in hostDeleted) {
                h = hostByKey.remove(c.key)
                if (h != null) remap[c.uid] = h.uid
            }
            if (h != null) {
                matched += h.uid
                when {
                    h.updated > c.updated -> send += h.uid
                    c.updated > h.updated -> need += h.uid
                }
            } else {
                val at = hostDeleted[c.uid]
                if (at != null && at >= c.updated) deleteThere[c.uid] = at else need += c.uid
            }
        }
        for (h in host) {
            if (h.uid in matched) continue
            val at = clientDeleted[h.uid]
            if (at != null && at >= h.updated) deleteHere[h.uid] = at else send += h.uid
        }
        return Plan(remap, send, need, deleteThere, deleteHere)
    }

    /** What this device lets the exchange do: [give] — its contacts go to the other, [take] — the other's come here. */
    data class Access(val give: Boolean = true, val take: Boolean = true)

    /** What one exchange did on this device. */
    data class Result(
        val sent: Int,
        val received: Int,
        val deleted: Int,
        /** UUIDs changed or deleted here by the exchange: the cloud sync sends them on (see [SheetSync.sync]). */
        val touched: Set<String>,
        /** Deletions the other device asks for, too many to apply without a question: UUID and when. */
        val held: Map<String, Long> = emptyMap(),
        /** The log's [Snapshot.digest] when the exchange was over. */
        val digest: String = "",
    )

    /** The log as the exchange sees it at one moment. */
    class Snapshot(store: SyncStore) {
        val byUid: Map<String, Qso> = store.changedSince(Long.MIN_VALUE).filter { it.uid.isNotBlank() }.associateBy { it.uid }
        val deleted: Map<String, Long> = store.deletedSince(Long.MIN_VALUE).toMap()
        private val parts: Map<Int, List<Entry>> = byUid.values.map { Entry(it.uid, it.updatedAt, key(it)) }.groupBy { part(it.key) }
        private val tombParts: Map<Int, List<Map.Entry<String, Long>>> = deleted.entries.groupBy { part(it.key) }

        val digests: List<String> = (0 until BUCKETS).map { i -> parts[i]?.let { l -> sum(l.map { it.uid + " " + it.updated + " " + it.key }) }.orEmpty() }
        val tombs: List<String> = (0 until BUCKETS).map { i -> tombParts[i]?.let { l -> sum(l.map { it.key + " " + it.value }) }.orEmpty() }
        val digest: String = sum(listOf(digests.joinToString(","), tombs.joinToString(",")))

        fun entries(of: Set<Int>) = of.flatMap { parts[it].orEmpty() }
        fun tombs(of: Set<Int>): Map<String, Long> = of.flatMap { tombParts[it].orEmpty() }.associate { it.key to it.value }

        private fun part(s: String) = s.hashCode().mod(BUCKETS)
        private fun sum(l: List<String>): String {
            val d = MessageDigest.getInstance("SHA-256")
            l.sorted().forEach { d.update(it.toByteArray(Charsets.UTF_8)); d.update(10) }
            return d.digest().take(10).joinToString("") { "%02x".format(it) }
        }
    }

    private fun differing(a: List<String>, b: List<String>) = (0 until BUCKETS).filter { a.getOrElse(it) { "" } != b.getOrElse(it) { "" } }.toSet()

    // ---------- the device that calls ----------

    /** The caller's half, over an open link to a paired device. [hello] adds the caller's own fields to the first message. */
    fun call(inp: DataInputStream, out: DataOutputStream, store: SyncStore, access: Access, hello: Map<String, Any?> = emptyMap(), beforeApply: () -> Unit = {}): Result {
        val mine = Snapshot(store)
        write(out, mapOf("app" to APP, "version" to VERSION, "do" to "sync", "give" to access.give, "take" to access.take, "digests" to mine.digests, "tombs" to mine.tombs) + hello)
        val ok = read(inp)
        if (ok["ok"] != true) throw Refused(ok["error"]?.toString().orEmpty())
        val give = access.give && ok["take"] == true
        val take = access.take && ok["give"] == true
        val parts = ints(ok["buckets"])
        val tombs = ints(ok["tombs"])
        if (parts.isEmpty() && tombs.isEmpty() || !give && !take) return Result(0, 0, 0, emptySet(), digest = mine.digest)
        write(out, mapOf(
            "index" to mine.entries(parts).map { listOf(it.uid, it.updated.toString(), it.key) },
            "deleted" to mine.tombs(tombs).map { (u, at) -> listOf(u, at.toString()) },
        ))
        val plan = read(inp)
        val touched = HashSet<String>()
        var deleted = 0
        var received = 0
        var held = emptyMap<String, Long>()
        if (take) {
            val remap = (plan["remap"] as? Map<*, *>).orEmpty().entries.associate { it.key.toString() to it.value.toString() }
            val gone = pairs(plan["deleted"]).toMap()
            if (remap.isNotEmpty() || gone.isNotEmpty() || !(plan["rows"] as? List<*>).isNullOrEmpty()) beforeApply()
            store.batch {
                // Same contacts under the other's UUIDs: take them over first, the rows below use them.
                for ((old, new) in remap) {
                    if (store.byUid(old) == null) continue
                    if (store.byUid(new) != null) store.deleteByUid(old) else store.changeUid(old, new)
                    touched += new
                }
                val (n, h) = applyDeletions(store, gone, touched)
                deleted = n; held = h
                received = applyRows(store, plan["columns"], plan["rows"], touched)
            }
        }
        val rows = if (!give) emptyList() else (plan["need"] as? List<*>).orEmpty().mapNotNull { store.byUid(it.toString()) }.map { SheetSync.toRow(it) }
        write(out, mapOf("columns" to SheetSync.COLUMNS, "rows" to rows))
        val done = read(inp)
        if (done["ok"] != true) throw SyncException(tr("Обмен не завершён"))
        return Result(rows.size, received, deleted, touched, held, Snapshot(store).digest)
    }

    // ---------- the device that answers ----------

    /** The answerer's half: [first] is the caller's first message, already checked to be from a paired device. */
    fun answer(first: Map<*, *>, inp: DataInputStream, out: DataOutputStream, store: SyncStore, access: Access, hello: Map<String, Any?> = emptyMap(), beforeApply: () -> Unit = {}): Result {
        val mine = Snapshot(store)
        val give = access.give && first["take"] == true
        val take = access.take && first["give"] == true
        val parts = differing(mine.digests, strings(first["digests"]))
        val tombs = differing(mine.tombs, strings(first["tombs"]))
        write(out, mapOf("ok" to true, "give" to access.give, "take" to access.take, "buckets" to parts.toList(), "tombs" to tombs.toList()) + hello)
        if (parts.isEmpty() && tombs.isEmpty() || !give && !take) return Result(0, 0, 0, emptySet(), digest = mine.digest)
        val idx = read(inp)
        val client = (idx["index"] as? List<*>).orEmpty().mapNotNull { e ->
            val l = e as? List<*> ?: return@mapNotNull null
            Entry(l.getOrNull(0)?.toString() ?: return@mapNotNull null, l.getOrNull(1)?.toString()?.toDoubleOrNull()?.toLong() ?: 0L, l.getOrNull(2)?.toString().orEmpty())
        }
        // The parts of deletions that are equal on both sides were not sent: they are this device's own.
        val clientDeleted = mine.tombs((0 until BUCKETS).toSet() - tombs) + pairs(idx["deleted"])
        val plan = plan(mine.entries(parts), mine.deleted, client, clientDeleted)
        val touched = HashSet<String>()
        var deleted = 0
        var held = emptyMap<String, Long>()
        if (take && (plan.deleteHere.isNotEmpty() || plan.need.isNotEmpty())) beforeApply()
        if (take) store.batch { val (n, h) = applyDeletions(store, plan.deleteHere, touched); deleted = n; held = h }
        val rows = if (give) plan.send.mapNotNull { mine.byUid[it] }.map { SheetSync.toRow(it) } else emptyList()
        // The caller renames its records only if it takes changes: otherwise it is asked by its own UUIDs.
        val back = plan.remap.entries.associate { (theirs, ours) -> ours to theirs }
        write(out, mapOf(
            "remap" to if (give) plan.remap else emptyMap(),
            "columns" to SheetSync.COLUMNS,
            "rows" to rows,
            "deleted" to if (give) plan.deleteThere.map { (u, at) -> listOf(u, at.toString()) } else emptyList(),
            "need" to if (!take) emptyList() else plan.need.map { if (give) it else back[it] ?: it },
        ))
        val got = read(inp)
        var received = 0
        if (take) store.batch { received = applyRows(store, got["columns"], got["rows"], touched, plan.remap) }
        write(out, mapOf("ok" to true, "sent" to rows.size, "received" to received))
        return Result(rows.size, received, deleted, touched, held, Snapshot(store).digest)
    }

    // ---------- the user's answer about many deletions ----------

    /** «Удалить и здесь»: what was not changed since is deleted. */
    fun deleteHeld(store: SyncStore, held: Map<String, Long>): Set<String> {
        val touched = HashSet<String>()
        store.batch { deleteAll(store, held, touched) }
        return touched
    }

    /** «Оставить мои»: a fresh change time beats the deletion, and the contacts come back on the other device. */
    fun keepHeld(store: SyncStore, held: Map<String, Long>): Set<String> {
        val now = System.currentTimeMillis()
        store.batch { held.keys.forEach { uid -> store.byUid(uid)?.let { store.update(it.copy(updatedAt = now)) } } }
        return held.keys
    }

    // ---------- shared pieces ----------

    /** The other device said no: [reason] is "unknown", "busy", "closed", "version". */
    class Refused(val reason: String) : Exception(reason)

    private fun applyDeletions(store: SyncStore, gone: Map<String, Long>, touched: MutableSet<String>): Pair<Int, Map<String, Long>> {
        val here = gone.filter { (uid, at) -> store.byUid(uid)?.let { it.updatedAt <= at } == true }
        if (here.size >= MANY_DELETIONS) return 0 to here
        return deleteAll(store, here, touched) to emptyMap()
    }

    private fun deleteAll(store: SyncStore, gone: Map<String, Long>, touched: MutableSet<String>): Int {
        var n = 0
        for ((uid, at) in gone) {
            // Changed here meanwhile: the change wins.
            val q = store.byUid(uid) ?: continue
            if (q.updatedAt > at) continue
            store.deleteByUid(uid); n++
            store.markDeleted(uid, at)
            touched += uid
        }
        return n
    }

    /** Rows of the other device into this log: new ones added, newer ones replace (the voice note stays). */
    private fun applyRows(store: SyncStore, columns: Any?, rows: Any?, touched: MutableSet<String>, remap: Map<String, String> = emptyMap()): Int {
        val cols = (columns as? List<*>)?.map { it.toString() }.orEmpty()
        var n = 0
        for (r in (rows as? List<*>).orEmpty()) {
            val v = r as? List<*> ?: continue
            val (row, gone) = SheetSync.fromRow(cols.indices.associate { i -> cols[i] to (v.getOrNull(i)?.toString() ?: "") }) ?: continue
            if (gone) continue
            val q = row.copy(uid = remap[row.uid] ?: row.uid)
            val local = store.byUid(q.uid)
            // Edited here while the exchange went on: the edit stays and goes over next time.
            if (local != null && local.updatedAt > q.updatedAt) continue
            if (local == null) store.insert(q) else store.update(q.copy(id = local.id, audio = local.audio, pendingLookup = false))
            touched += q.uid
            n++
        }
        return n
    }

    private fun strings(v: Any?) = (v as? List<*>).orEmpty().map { it.toString() }
    private fun ints(v: Any?) = (v as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt()?.takeIf { i -> i in 0 until BUCKETS } }.toSet()

    private fun pairs(v: Any?): List<Pair<String, Long>> = (v as? List<*>).orEmpty().mapNotNull { p ->
        val l = p as? List<*> ?: return@mapNotNull null
        val uid = l.getOrNull(0)?.toString() ?: return@mapNotNull null
        val at = l.getOrNull(1)?.toString()?.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
        uid to at
    }

    internal fun write(out: DataOutputStream, m: Map<String, Any?>) {
        val b = MiniJson.encode(m).toByteArray(Charsets.UTF_8)
        out.writeInt(b.size)
        out.write(b)
        out.flush()
    }

    /** [limit]: a device not known yet may not make this one read more than a short message. */
    internal fun read(inp: DataInputStream, limit: Int = 200_000_000): Map<*, *> {
        val n = inp.readInt()
        if (n < 0 || n > limit) throw SyncException(tr("Другое устройство ответило непонятно"))
        val b = ByteArray(n)
        inp.readFully(b)
        return runCatching { MiniJson.parse(b.toString(Charsets.UTF_8)) }.getOrNull() as? Map<*, *> ?: throw SyncException(tr("Другое устройство ответило непонятно"))
    }

    fun parseAddress(address: String): Pair<String, Int> {
        val a = address.trim()
        val i = a.lastIndexOf(':')
        return if (i > 0 && a.indexOf(':') == i) a.substring(0, i).trim() to (a.substring(i + 1).trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: DEFAULT_PORT) else a to DEFAULT_PORT
    }
}
