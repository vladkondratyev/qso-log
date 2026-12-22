package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OwnMarksTest {
    private val m = OwnMark("R0DEMO", 14_025_000, "CW", 1_000_000_000_000)

    @Test fun leavesTheFrequencySoonerInCw() {
        assertFalse(OwnMarks.left(14_025_000, 14_025_300, "CW"))
        assertTrue(OwnMarks.left(14_025_000, 14_024_690, "CW"))
        assertFalse(OwnMarks.left(14_200_000, 14_201_000, "SSB"))
        assertTrue(OwnMarks.left(14_200_000, 14_201_010, "SSB"))
    }

    @Test fun oneMarkForAStationOnABandAndOldOnesGo() {
        val later = m.copy(hz = 14_030_000, timeUtc = m.timeUtc + 60_000)
        val other = m.copy(hz = 7_010_000)
        assertEquals(listOf(later, other), OwnMarks.add(listOf(m, other), later, 10))
        assertEquals(emptyList(), OwnMarks.alive(listOf(m), 10, m.timeUtc + 600_000))
    }

    @Test fun workedStationLosesItsMark() {
        fun q(band: String, at: Long) = Qso(call = "R0DEMO", band = band, timeUtc = at, updatedAt = at)
        assertEquals(emptyList(), OwnMarks.unworked(listOf(m), listOf(q("20m", m.timeUtc + 5000))))
        assertEquals(listOf(m), OwnMarks.unworked(listOf(m), listOf(q("40m", m.timeUtc + 5000), q("20m", m.timeUtc - 9_000_000).copy(updatedAt = m.timeUtc + 9000))))
    }

    @Test fun shortTypingIsNoMark() {
        assertFalse(OwnMarks.worth("UA") || OwnMarks.worth("TEST"))
        assertTrue(OwnMarks.worth("R0DEMO"))
        assertEquals("CW", m.spot.mode)
        assertEquals("SSB", m.copy(hz = 14_200_000, mode = "SSB").spot.mode)
    }
}
