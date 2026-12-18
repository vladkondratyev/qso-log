package ru.r3xed.qsolog.cat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchTuneTest {
    @Test
    fun wheelStopsAtWholeSteps() {
        assertEquals(14_026_000, WatchTune.turn(14_025_300, 1000, 1))
        assertEquals(14_025_000, WatchTune.turn(14_025_300, 1000, -1))
        assertEquals(14_025_400, WatchTune.turn(14_025_300, 100, 1))
        assertEquals(14_025_200, WatchTune.turn(14_025_300, 100, -1))
        assertEquals(14_025_300, WatchTune.turn(14_025_300, 100, 0))
        assertEquals(100_000, WatchTune.turn(101_000, 5000, -9))
    }

    @Test
    fun modesGoRound() {
        assertEquals("CW", WatchTune.nextMode("USB"))
        assertEquals("AM", WatchTune.nextMode("CW"))
        assertEquals("SSB", WatchTune.nextMode("FM"))
        assertEquals("SSB", WatchTune.nextMode("RTTY"))
    }

    @Test
    fun phoneRefusesNonsenseAndTransmit() {
        val rx = RigState(freqHz = 14_025_000)
        assertEquals(14_026_000L, WatchTune.accept("14026000", rx))
        assertNull(WatchTune.accept("14026000", rx.copy(tx = true)))
        assertNull(WatchTune.accept("14026000", null))
        assertNull(WatchTune.accept("5", rx))
        assertNull(WatchTune.accept("abc", rx))
    }
}
