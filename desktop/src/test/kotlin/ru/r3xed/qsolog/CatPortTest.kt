package ru.r3xed.qsolog

import ru.r3xed.qsolog.cat.CatConfig
import ru.r3xed.qsolog.cat.CatLinkType
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CatPortTest {
    @Test
    fun systemPortsAreNotTakenByThemselves() {
        assertNull(CatDesktop.pickPort(listOf("cu.Bluetooth-Incoming-Port" to false, "cu.debug-console" to false)))
        assertNull(CatDesktop.pickPort(listOf("ttyAMA0" to false, "ttyS0" to false)))
        assertEquals("ttyUSB0", CatDesktop.pickPort(listOf("ttyAMA0" to false, "ttyUSB0" to true)))
        assertEquals("cu.usbserial-1", CatDesktop.pickPort(listOf("cu.Bluetooth-Incoming-Port" to false, "cu.usbserial-1" to true)))
        // The USB adapter before the computer's own COM1; alone, COM1 is taken.
        assertEquals("COM5", CatDesktop.pickPort(listOf("COM1" to false, "COM5" to true)))
        assertEquals("COM1", CatDesktop.pickPort(listOf("COM1" to false)))
    }

    /** A port nobody reads: an error within seconds instead of an endless write. QSOLOG_DEAD_PORT=cu.debug-console on a Mac. */
    @Test
    fun deadPortEndsWithAnError() {
        val port = System.getenv("QSOLOG_DEAD_PORT") ?: return
        val link = CatDesktop.open(CatConfig(enabled = true, rig = "IC-7300", baud = 19200, link = CatLinkType.SERIAL, device = port))
        try {
            assertFailsWith<IOException> { repeat(5000) { link.write(ByteArray(7)) } }
        } finally {
            link.close()
        }
    }
}
