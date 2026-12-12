package ru.r3xed.qsolog.data

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RdaTest {
    private fun q(call: String, rda: String, band: String = "20m", mode: String = "SSB", adif: Map<String, String> = emptyMap(), qsl: Boolean = false) =
        Qso(call = call, timeUtc = 1_790_000_000_000, band = band, mode = mode, qslRcvd = qsl, adif = mapOf("CNTY" to rda) + adif)

    @Test fun officialList() {
        assertEquals(3062, Rda.ALL.size)
        assertEquals(2784, Rda.ACTIVE.size)
        // Every single replacement leads to a district that counts, or to nothing: never in a circle.
        Rda.ALL.values.filter { it.deleted }.forEach { d -> Rda.current(d.code)?.let { assertFalse(Rda.ALL[it]!!.deleted) } }
    }

    @Test fun codes() {
        assertEquals("KO-11", Rda.normalize(" ko11 "))
        assertEquals("ZK-37", Rda.current("AB-01"))
        assertNull(Rda.current("AL-06"))
        assertNull(Rda.current("TA-16"))
        assertNull(Rda.current("XX-99"))
        assertNotNull(Rda.problem("AB-01")); assertNotNull(Rda.problem("XX-99")); assertNull(Rda.problem("AD-01")); assertNull(Rda.problem("Kings"))
        assertEquals("AD-04", Rda.inText("RDA AD04 tnx"))
        assertEquals("AD-04", Rda.inText("up 2, AD-04"))
        assertNull(Rda.inText("AD04 tnx"))
        assertNull(Rda.inText("FT8 -10 dB"))
    }

    @Test fun lotwAndEqslDoNotConfirm() {
        val lotw = q("R6DEMO", "AD-01", adif = mapOf("LOTW_QSL_RCVD" to "Y"))
        assertTrue(Awards.confirmed(lotw))
        val log = listOf(lotw, q("R7DEMO", "AD-02", qsl = true), q("R8DEMO", "AD-03", band = "2m"), q("R9DEMO", "AB-01", mode = "CW"))
        val s = Awards.stat(Award.RDA, log)
        assertEquals(setOf("AD-01", "AD-02", "ZK-37"), s.worked)
        assertEquals(setOf("AD-02"), s.confirmed)
        assertEquals(2784 - 3, s.missing.size)
        val t = Rda.table(log)
        assertEquals(listOf("AD-01", "AD-02", "ZK-37"), t.map { it.code })
        assertEquals(mapOf(ModeGroup.CW to false), t.last().cells["20m"])
    }

    @Test fun notesAndExport() {
        val worked = Rda.worked(listOf(q("R6DEMO", "AD-01")))
        assertNull(Rda.note("AD-01", "20m", worked))
        assertEquals(false, Rda.note("AD-02", "20m", worked)?.second)
        assertNull(Rda.note("AD-02", "2m", worked))
        assertEquals(true, Rda.note("AB-01", "20m", worked)?.second)
        val out = ByteArrayOutputStream()
        Adif.export(Rda.forExport(listOf(q("R9DEMO", "AB01"), q("DL1DEMO", ""))), out, Charsets.UTF_8)
        val text = out.toString("UTF-8")
        assertTrue("<CNTY:5>ZK-37" in text); assertFalse("DL1DEMO" in text)
    }

    @Test fun spotFromANewDistrict() {
        val idx = DxLogIndex(listOf(q("R6DEMO", "AD-01")))
        fun spot(c: String) = DxSpot(14_200.0, "R6DEMO", "DL1DEMO", c, 0)
        assertEquals(DxMark.NEW_RDA, idx.mark(spot("RDA AD-02")))
        assertEquals(DxMark.WORKED, idx.mark(spot("RDA AD-01")))
        assertEquals(DxMark.WORKED, idx.mark(spot("tnx")))
    }
}
