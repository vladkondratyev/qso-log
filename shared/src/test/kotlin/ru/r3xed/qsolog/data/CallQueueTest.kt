package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals

class CallQueueTest {
    @Test fun firstIsTheCardsTheRestWaits() {
        assertEquals("R1DEMO" to "", CallQueue.split("r1demo"))
        assertEquals("R1DEMO" to ", R2DEMO", CallQueue.split("r1demo, r2demo"))
        // Typed on the Russian layout: the letters of the same keys.
        assertEquals("R1DEMO" to " R2", CallQueue.split("К1ВУЬЩ К2"))
        assertEquals("R1DEMO" to ",", CallQueue.split("R1DEMO,"))
        assertEquals("R1DEMO" to ", R2DEMO", CallQueue.split("R1DEMO.R2DEMO"))
        assertEquals(listOf("R2DEMO", "R3DEMO"), CallQueue.calls(", R2DEMO;R3DEMO  "))
        assertEquals("R2DEMO, R3DEMO", CallQueue.next(", R2DEMO;R3DEMO  "))
        assertEquals("", CallQueue.next(", "))
    }
}
