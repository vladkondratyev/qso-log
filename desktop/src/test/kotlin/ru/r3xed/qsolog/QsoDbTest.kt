package ru.r3xed.qsolog

import ru.r3xed.qsolog.data.Qso
import java.io.File
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals

class QsoDbTest {
    private fun tempDb() = File.createTempFile("qsolog", ".db").apply { delete(); deleteOnExit() }

    @Test
    fun extraAdifFieldsAreStored() {
        val db = QsoDb(tempDb())
        val id = db.save(Qso(call = "R9DEMO", timeUtc = 1_790_341_860_000, band = "20m", mode = "SSB", adif = mapOf("STATE" to "MA", "QSL_VIA" to "L;E")))
        assertEquals(mapOf("STATE" to "MA", "QSL_VIA" to "L;E"), db.get(id)!!.adif)
    }

    @Test
    fun aContactFromWsjtxNearOneSavedByHandIsTheSame() {
        // GitHub #17: the card saved at 12:03, WSJT-X sends the start of the contact, 12:01 — one contact.
        val db = QsoDb(tempDb())
        val t = 1_790_341_380_000L
        db.save(Qso(call = "R9DEMO", timeUtc = t, band = "20m", mode = "FT8"))
        val wsjtx = Qso(call = "R9DEMO", timeUtc = t - 2 * 60_000, band = "20m", mode = "FT8")
        assertEquals(false, db.exists(wsjtx))
        assertEquals(true, db.existsNear(wsjtx, ru.r3xed.qsolog.digi.DIGI_SAME_QSO_MS))
        assertEquals(false, db.existsNear(wsjtx.copy(timeUtc = t + 15 * 60_000), ru.r3xed.qsolog.digi.DIGI_SAME_QSO_MS))
        assertEquals(false, db.existsNear(wsjtx.copy(band = "40m"), ru.r3xed.qsolog.digi.DIGI_SAME_QSO_MS))
    }

    @Test
    fun databaseFromVersion10IsUpgraded() {
        val file = tempDb()
        // Schema of desktop 1.0.0, without adif_extra.
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate(
                    "CREATE TABLE qso (id INTEGER PRIMARY KEY AUTOINCREMENT, call TEXT NOT NULL, time_utc INTEGER NOT NULL, band TEXT, mode TEXT, freq TEXT, " +
                        "rst_sent TEXT, rst_rcvd TEXT, name TEXT, qth TEXT, country TEXT, locator TEXT, lat REAL, lon REAL, distance_km REAL, bearing REAL, " +
                        "power TEXT, qsl_sent INTEGER, qsl_rcvd INTEGER, comment TEXT, my_call TEXT, my_locator TEXT, created_at INTEGER, updated_at INTEGER)"
                )
                it.executeUpdate("INSERT INTO qso (call, time_utc, band, mode, qsl_sent, qsl_rcvd, created_at, updated_at) VALUES ('DL1DEMO', 1790247060000, '40m', 'CW', 0, 0, 0, 0)")
            }
        }
        val db = QsoDb(file)
        val old = db.all().single()
        assertEquals("DL1DEMO", old.call)
        assertEquals(emptyMap(), old.adif)
    }

    @Test
    fun historyFindsPortableFormsOfTheStation() {
        val db = QsoDb(tempDb())
        for (c in listOf("R0DEMO", "R0DEMO/P", "DL/R0DEMO", "R0DEMO/9A", "R0DEMOX", "UR0DEMO")) db.save(Qso(call = c, timeUtc = 1_790_341_860_000))
        assertEquals(4, db.history("R0DEMO/M").count)
        assertEquals(4, db.history("R0DEMO").count)
    }

    @Test
    fun voiceNoteAndPendingMarkAreStored() {
        val db = QsoDb(tempDb())
        val id = db.save(Qso(call = "R5DEMO", timeUtc = 1_790_372_580_000, audio = "qso_20260925_214300.wav", pendingLookup = true))
        val q = db.get(id)!!
        assertEquals("qso_20260925_214300.wav", q.audio)
        assertEquals(true, q.pendingLookup)
        assertEquals(setOf("qso_20260925_214300.wav"), db.audioFiles())
        db.save(q.copy(pendingLookup = false))
        assertEquals(false, db.get(id)!!.pendingLookup)
    }

    @Test
    fun deleteManyRemovesEveryPickedRecordAndUndoBringsThemBack() {
        val db = QsoDb(tempDb())
        val all = (0 until 5000).map { Qso(call = "R${it}DEMO", timeUtc = 1_790_341_860_000 + it * 60_000L) }
        db.insertAll(all)
        val saved = db.all()
        val keep = saved.first()
        val gone = saved.drop(1)
        val t0 = System.currentTimeMillis()
        assertEquals(gone.size, db.deleteMany(gone.map { it.id }))
        assertEquals(listOf(keep.id), db.all().map { it.id })
        assertEquals(gone.size, db.deletedSince(t0 - 1).size)
        db.restoreMany(gone)
        assertEquals(saved.size, db.all().size)
        // Back again: no longer marked deleted for the table sync.
        assertEquals(0, db.deletedSince(t0 - 1).size)
    }

    @Test
    fun deleteAllEmptiesTheLog() {
        val db = QsoDb(tempDb())
        db.save(Qso(call = "R9DEMO", timeUtc = 1_790_341_860_000))
        db.save(Qso(call = "DL1DEMO", timeUtc = 1_790_333_460_000))
        assertEquals(2, db.deleteAll())
        assertEquals(0, db.count())
    }

    @Test
    fun databaseFromVersion11GetsNewColumns() {
        val file = tempDb()
        // Schema of desktop 1.1.x: adif_extra, but no audio and pending_lookup.
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate(
                    "CREATE TABLE qso (id INTEGER PRIMARY KEY AUTOINCREMENT, call TEXT NOT NULL, time_utc INTEGER NOT NULL, band TEXT, mode TEXT, freq TEXT, " +
                        "rst_sent TEXT, rst_rcvd TEXT, name TEXT, qth TEXT, country TEXT, locator TEXT, lat REAL, lon REAL, distance_km REAL, bearing REAL, " +
                        "power TEXT, qsl_sent INTEGER, qsl_rcvd INTEGER, comment TEXT, my_call TEXT, my_locator TEXT, created_at INTEGER, updated_at INTEGER, adif_extra TEXT)"
                )
                it.executeUpdate("INSERT INTO qso (call, time_utc, band, mode, qsl_sent, qsl_rcvd, created_at, updated_at) VALUES ('EA5DEMO', 1790187720000, '15m', 'CW', 0, 0, 0, 0)")
            }
        }
        val old = QsoDb(file).all().single()
        assertEquals("", old.audio)
        assertEquals(false, old.pendingLookup)
    }

    @Test
    fun oldLogGetsUuidsOnceAndKeepsThem() {
        val file = tempDb()
        // Schema of desktop 1.11: no uid column.
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate(
                    "CREATE TABLE qso (id INTEGER PRIMARY KEY AUTOINCREMENT, call TEXT NOT NULL, time_utc INTEGER NOT NULL, band TEXT, mode TEXT, freq TEXT, " +
                        "rst_sent TEXT, rst_rcvd TEXT, name TEXT, qth TEXT, country TEXT, locator TEXT, lat REAL, lon REAL, distance_km REAL, bearing REAL, " +
                        "power TEXT, qsl_sent INTEGER, qsl_rcvd INTEGER, comment TEXT, my_call TEXT, my_locator TEXT, created_at INTEGER, updated_at INTEGER, " +
                        "adif_extra TEXT, audio TEXT, pending_lookup INTEGER)"
                )
                it.executeUpdate("INSERT INTO qso (call, time_utc, band, mode, qsl_sent, qsl_rcvd, created_at, updated_at) VALUES ('EA5DEMO', 1790187720000, '15m', 'CW', 0, 0, 0, 0)")
                it.executeUpdate("INSERT INTO qso (call, time_utc, band, mode, qsl_sent, qsl_rcvd, created_at, updated_at) VALUES ('DL1DEMO', 1790247060000, '40m', 'CW', 0, 0, 0, 0)")
            }
        }
        val first = QsoDb(file).all().associate { it.call to it.uid }
        assertEquals(2, first.values.toSet().size)
        assert(first.values.all { java.util.UUID.fromString(it) != null })
        // Opening again does not hand out new ones.
        assertEquals(first, QsoDb(file).all().associate { it.call to it.uid })
    }

    @Test
    fun editKeepsUuidAndImportMatchesByIt() {
        val db = QsoDb(tempDb())
        val id = db.save(Qso(call = "R9DEMO", timeUtc = 1_790_341_860_000, band = "20m", mode = "SSB"))
        val uid = db.get(id)!!.uid
        assert(uid.isNotBlank())
        // The editor saves a card without the UUID: the stored one stays.
        db.save(Qso(id = id, call = "R9DEMO", timeUtc = 1_790_341_860_000, band = "20m", mode = "SSB", name = "Demo"))
        assertEquals(uid, db.get(id)!!.uid)
        // A file record with that UUID is the same contact even with the callsign corrected; a new one keeps its own.
        val other = java.util.UUID.randomUUID().toString()
        assertEquals(1, db.insertAll(listOf(
            Qso(call = "R9DEMA", timeUtc = 1_790_341_860_000, uid = uid),
            Qso(call = "UA1DEMO", timeUtc = 1_790_341_900_000, uid = other),
        )))
        assertEquals(other, db.all().single { it.call == "UA1DEMO" }.uid)
    }

    @Test
    fun deletionIsRememberedForTheTableAndUndoClearsIt() {
        val db = QsoDb(tempDb())
        val id = db.save(Qso(call = "OK1DEMO", timeUtc = 1_790_341_860_000, band = "15m", mode = "CW", updatedAt = 1000))
        val q = db.get(id)!!
        assertEquals(listOf(q), db.changedSince(999))
        db.delete(id)
        assertEquals(listOf(q.uid), db.deletedSince(0).map { it.first })
        // Undo puts it back with its UUID: no longer deleted.
        db.save(q.copy(id = 0))
        assertEquals(emptyList(), db.deletedSince(0))
        assertEquals("OK1DEMO", db.byUid(q.uid)?.call)
        // A deletion that came from the table leaves no mark of its own.
        db.deleteByUid(q.uid)
        assertEquals(null, db.byUid(q.uid))
        assertEquals(emptyList(), db.deletedSince(0))
    }
}
