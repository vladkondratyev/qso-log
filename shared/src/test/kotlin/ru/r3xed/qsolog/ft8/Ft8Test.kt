package ru.r3xed.qsolog.ft8

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Ft8Test {
    private fun d(t: String, snr: Int = -10, dt: Int = 100) = Ft8Decode(15_000, snr, dt, 1500, t)

    @Test fun messages() {
        assertEquals(Ft8Msg(Ft8Msg.Kind.CQ, "", "R9DEMO", "MO05"), Ft8Msg.parse("CQ DX R9DEMO MO05"))
        assertEquals(Ft8Msg(Ft8Msg.Kind.CQ, "", "UE90DEMO"), Ft8Msg.parse("CQ <UE90DEMO>"))
        assertEquals(Ft8Msg(Ft8Msg.Kind.REPORT, "UA3DEMO", "JA1DEMO", report = -7), Ft8Msg.parse("<UA3DEMO> JA1DEMO -07"))
        assertEquals(Ft8Msg(Ft8Msg.Kind.R_REPORT, "UA3DEMO", "JA1DEMO", report = 5), Ft8Msg.parse("UA3DEMO JA1DEMO R+05"))
        assertEquals(Ft8Msg.Kind.RR73, Ft8Msg.parse("UA3DEMO JA1DEMO RR73").kind)
        assertEquals(Ft8Msg.Kind.OTHER, Ft8Msg.parse("TNX BOB 73 GL").kind)
    }

    /** Two of ours talk to each other: both log, with each other's reports; nothing goes out after. */
    @Test fun twoStations() {
        val la = ArrayList<Ft8Sequence.Contact>(); val lb = ArrayList<Ft8Sequence.Contact>()
        val a = Ft8Sequence("UA3DEMO", "KO85ts") { la += it }; val b = Ft8Sequence("JA1DEMO", "PM95") { lb += it }
        a.cq(); val cq = a.text!!; a.sent()
        b.answer(d(cq, -5))
        val said = arrayListOf(cq)
        var turnB = true
        repeat(12) {
            val (x, y) = if (turnB) b to a else a to b
            val t = x.text
            if (t != null) { said += t; x.sent() }
            y.heard(listOfNotNull(t?.let { d(it, if (turnB) -12 else -5) }))
            turnB = !turnB
        }
        assertEquals(listOf("CQ UA3DEMO KO85", "UA3DEMO JA1DEMO PM95", "JA1DEMO UA3DEMO -12", "UA3DEMO JA1DEMO R-05", "JA1DEMO UA3DEMO RR73", "UA3DEMO JA1DEMO 73", "CQ UA3DEMO KO85"), said.take(7))
        assertEquals(listOf(Ft8Sequence.Contact("JA1DEMO", "PM95", "-12", "-05", 15_000)), la)
        assertEquals(1, lb.size); assertEquals("-05", lb[0].rstSent); assertEquals("-12", lb[0].rstRcvd); assertEquals("KO85", lb[0].grid)
        assertNull(b.text)
    }

    @Test fun repeatsAndStops() {
        val log = ArrayList<Ft8Sequence.Contact>()
        val s = Ft8Sequence("UA3DEMO", "KO85") { log += it }
        s.answer(d("CQ JA1DEMO PM95"))
        repeat(6) { assertEquals("JA1DEMO UA3DEMO KO85", s.text); s.sent(); s.heard(listOf(d("K1DEMO JA1DEMO -03"))) }
        assertNull(s.text); assertTrue(s.gaveUp); assertTrue(log.isEmpty())
        s.cq(); repeat(15) { s.sent() }; assertNull(s.text)
        // The station did not hear our RR73 and repeats its report: RR73 again, one record.
        s.answer(d("UA3DEMO JA1DEMO R-03")); assertEquals("JA1DEMO UA3DEMO RR73", s.text)
        s.sent(); s.heard(listOf(d("UA3DEMO JA1DEMO R-03"))); assertEquals("JA1DEMO UA3DEMO RR73", s.text); s.sent(); s.heard(emptyList())
        assertNull(s.text); assertEquals(1, log.size)
        // A stranger's RR73 without reports is not a contact.
        s.answer(d("UA3DEMO K1DEMO RR73")); assertEquals(1, log.size)
    }

    @Test fun slotsAndClock() {
        assertEquals(30_000, Ft8.slotOf(44_999, false)); assertTrue(Ft8.even(30_000, false)); assertTrue(!Ft8.even(15_000, false))
        assertEquals("-30", Ft8.report(-41)); assertEquals("+05", Ft8.report(5)); assertEquals("+00", Ft8.report(0))
        assertEquals(900, Ft8.clockError(listOf(d("a", dt = 900), d("b", dt = 100), d("c", dt = 1000)))); assertNull(Ft8.clockError(listOf(d("a"))))
    }

    @Test fun cutsASlot() {
        val b = Ft8Buffer(); var t = 0L
        repeat(1500) { i -> b.push(FloatArray(240) { (i * 240 + it).toFloat() }, t + 20); t += 20 }
        val x = assertNotNull(b.cut(15_000, 13_700))
        assertEquals(164_400, x.size); assertEquals(180_000f, x[0]); assertEquals(180_000f + 164_399, x.last())
        assertNull(b.cut(60_000, 13_700))
    }

    @Test fun spectrum() {
        val r = Ft8Spectrum.row(FloatArray(2048) { sin(2 * PI * 1500 * it / 12_000).toFloat() })
        assertTrue(abs(r.indices.maxByOrNull { r[it] }!! - 256) <= 1)
    }
}
