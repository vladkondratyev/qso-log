package ru.r3xed.qsolog.cat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RigBridgeTest {
    private var t = 0L
    private val radio = mutableListOf<CatCommand>()
    private val sdr = mutableListOf<CatCommand>()
    private val b = RigBridge(toRadio = { radio += it }, toSdr = { sdr += it }, holdMs = 1000, now = { t })

    private fun st(hz: Long, mode: String = "USB") = RigState(freqHz = hz, radioMode = mode)

    private fun connected() {
        b.fromRadio(st(14_074_000))
        b.fromSdr(st(7_100_000, "LSB"))
        t += 2000
        b.fromSdr(st(14_074_000)) // the echo of what the SDR was told
        radio.clear(); sdr.clear()
    }

    @Test
    fun theSdrTakesTheTransceiversFrequencyWhenFirstHeard() {
        b.fromRadio(st(14_074_000))
        assertTrue(sdr.isEmpty(), "no SDR yet")
        b.fromSdr(st(7_100_000, "LSB"))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_074_000), CatCommand.Mode(RadioMode.USB)), sdr)
        assertTrue(radio.isEmpty(), "the transceiver is not retuned to the SDR")
    }

    @Test
    fun theTransceiversDialMovesTheSdr() {
        connected()
        b.fromRadio(st(14_075_000))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_075_000)), sdr)
        // The SDR repeats it, maybe late: not sent back.
        t += 100
        b.fromSdr(st(14_075_000))
        assertTrue(radio.isEmpty())
    }

    @Test
    fun aClickOnTheWaterfallTunesTheTransceiver() {
        connected()
        b.fromSdr(st(14_080_000))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_080_000)), radio)
        assertTrue(sdr.isEmpty())
    }

    @Test
    fun turningTheSdrTheTransceiversLateReportsDoNotPullItBack() {
        connected()
        b.fromSdr(st(14_080_000)); t += 50
        b.fromSdr(st(14_081_000)); t += 50
        // The radio was polled between the two commands: it says the first one.
        b.fromRadio(st(14_080_000)); t += 50
        b.fromSdr(st(14_082_000)); t += 200
        b.fromRadio(st(14_082_000))
        assertTrue(sdr.isEmpty(), "nothing goes back to the SDR: $sdr")
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_080_000), CatCommand.Freq(14_081_000), CatCommand.Freq(14_082_000)), radio)
        // Later the transceiver's own dial leads again.
        t += 1500
        b.fromRadio(st(14_090_000))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_090_000)), sdr)
    }

    @Test
    fun theModeGoesAcrossAndItsOtherNameIsNotSentBack() {
        connected()
        b.fromRadio(st(14_080_000, "FSK"))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_080_000), CatCommand.Mode(RadioMode.RTTY)), sdr)
        t += 300
        b.fromSdr(st(14_080_000, "DATA-U"))
        assertTrue(radio.isEmpty(), "the SDR's DATA-U is its RTTY: $radio")
        t += 2000
        b.fromSdr(st(14_080_000, "CW"))
        assertEquals(listOf<CatCommand>(CatCommand.Mode(RadioMode.CW)), radio)
    }

    @Test
    fun aReconnectedSdrIsPutBackOnTheTransceiver() {
        connected()
        b.sdrLost()
        t += 5000
        b.fromSdr(st(3_600_000, "LSB"))
        assertEquals(listOf<CatCommand>(CatCommand.Freq(14_074_000), CatCommand.Mode(RadioMode.USB)), sdr)
        assertTrue(radio.isEmpty())
    }

    @Test
    fun modeNames() {
        assertEquals(RadioMode.DATA, RigBridge.radioMode("USB-D"))
        assertEquals(RadioMode.DATA, RigBridge.radioMode("PKTUSB"))
        assertEquals(RadioMode.CW, RigBridge.radioMode("CW-R"))
        assertEquals(RadioMode.FM, RigBridge.radioMode("NFM"))
        assertEquals(RadioMode.LSB, RigBridge.radioMode("lsb"))
    }
}
