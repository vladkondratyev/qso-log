package ru.r3xed.qsolog

import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.StationSettings
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Desktop38Test {
    @Test
    fun daemonLogsAContactOnce() {
        val f = File.createTempFile("qso38", ".db").apply { delete() }
        try {
            val db = QsoDb(f)
            val q = Qso(call = "R0DEMO", band = "20m", mode = "FT8", freqMhz = "14.075", timeUtc = 1_800_000_000_000)
            val s = StationSettings(myCall = "r9demo", myLocator = "KO85")
            assertEquals(listOf("R9DEMO"), Cli.takeDigi(db, listOf(q), s).map { it.myCall })
            assertTrue(Cli.takeDigi(db, listOf(q.copy(timeUtc = q.timeUtc + 20_000)), s).isEmpty())
            assertEquals(1, db.all().size)
            assertTrue(db.all()[0].pendingLookup)
        } finally { f.delete() }
    }

    @Test
    fun macCommandOnlyFromAnInstalledApp() {
        val app = "/Applications/QSO-LOG.app/Contents/MacOS/QSO-LOG"
        assertEquals(app, MacCommand.app(app))
        listOf("/Volumes/QSO-LOG/QSO-LOG.app/Contents/MacOS/QSO-LOG", "/private/var/folders/x/AppTranslocation/1/QSO-LOG.app/Contents/MacOS/QSO-LOG", "/usr/bin/java", null).forEach { assertNull(MacCommand.app(it)) }
        // A folder with a space and an apostrophe, through a real shell.
        val dir = File.createTempFile("qso", "").apply { delete(); mkdirs() }
        try {
            val exe = File(dir, "It's QSO LOG").apply { writeText("#!/bin/sh\necho \"$@\""); setExecutable(true) }
            val sh = File(dir, "c.sh").apply { writeText(MacCommand.script(exe.path)) }
            val p = ProcessBuilder("sh", sh.path, "find", "a b").start()
            assertEquals("--cli find a b", p.inputStream.bufferedReader().readText().trim())
        } finally { dir.deleteRecursively() }
    }
}
