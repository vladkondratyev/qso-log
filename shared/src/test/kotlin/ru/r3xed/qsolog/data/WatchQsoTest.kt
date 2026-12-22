package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchQsoTest {
    @Test fun lastContactsTravelWithTheConditions() {
        val l = listOf(LastQso(7, 1_700_000_000_000, "R0DEMO", "20m", "CW", "14.025"), LastQso(6, 1, "R1DEMO/P", "", "SSB", swl = true))
        assertEquals(l, Air.decode(Air(today = 2, last = l).encode()).last)
        assertEquals(emptyList(), Air.decode(Air().encode()).last)
    }

    @Test fun contactFromTheWatch() {
        val w = WatchQso("u-1", 1_700_000_000_000, "r0demo", "14.025", "", "CW")
        assertEquals(w, WatchQso.decode(w.encode()))
        val q = w.toQso(" r9demo", "KO85", "100", mapOf("MY_RIG" to "X"))!!
        assertEquals(listOf("u-1", "R0DEMO", "20m", "CW", "599", "599", "R9DEMO"), listOf(q.uid, q.call, q.band, q.mode, q.rstSent, q.rstRcvd, q.myCall))
        assertNull(w.copy(call = "", heard = "какая погода").toQso("", "", "", emptyMap()))
        assertNull(WatchQso.decode("{}"))
    }

    @Test fun answer() {
        val a = WatchAnswer("R0DEMO", 5, 2, "Иван", "14.025", "20m", "CW")
        assertEquals(a, WatchAnswer.decode(a.encode()))
    }
}
