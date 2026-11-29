package ru.r3xed.qsolog.cw

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CwLiveTest {
    private class Line : KeyLine {
        val downs = CopyOnWriteArrayList<Long>()
        val ptt = CopyOnWriteArrayList<Boolean>()
        override fun key(down: Boolean) { if (down) downs += System.nanoTime() }
        override fun ptt(on: Boolean) { ptt += on }
        override fun close() = Unit
    }

    private fun waitFor(ms: Long, done: () -> Boolean) {
        val until = System.currentTimeMillis() + ms
        while (!done() && System.currentTimeMillis() < until) Thread.sleep(5)
    }

    @Test
    fun fieldChanges() {
        assertEquals(CwLiveLine.Change.Add("A"), CwLiveLine.change("CQ ", "CQ a"))
        assertEquals(CwLiveLine.Change.Back(2), CwLiveLine.change("CQ DE", "CQ "))
        // Characters Morse has not are dropped; an edit inside the line is refused.
        assertNull(CwLiveLine.change("CQ", "CQ{"))
        assertNull(CwLiveLine.change("CQ DE", "CX DE"))
        assertEquals("ПРИВЕТ 5NN", CwLiveLine.clean("привет 5nn!"))
    }

    /** Typed letters go out one after another with the pause of a word for a space; Backspace takes back the waiting ones. */
    @Test
    fun typedLettersAndBackspace() {
        val line = Line()
        val k = CwKeyer({ line }, {}, wpm = 10)
        val live = CwLiveLine { k }
        "TTTT".forEach(live::key)
        live.back(2)
        assertEquals("TT", live.text)
        waitFor(5000) { k.typedWaiting() == 0 && line.downs.size >= 2 }
        Thread.sleep(400)
        k.close()
        assertEquals(2, line.downs.size)
    }

    @Test
    fun spaceIsAWordGap() {
        val line = Line()
        val k = CwKeyer({ line }, {}, wpm = 40) // a dot is 30 ms
        k.type("E E")
        waitFor(3000) { line.downs.size >= 2 && k.typedWaiting() == 0 }
        k.close()
        val gapMs = (line.downs[1] - line.downs[0]) / 1e6
        // Dot (1) + gap of a word (7) = 8 dots = 240 ms from one E to the next.
        assertTrue(gapMs in 220.0..400.0, "gap $gapMs ms")
    }

    /** PTT holds between letters typed a moment apart, as after keying by hand. */
    @Test
    fun pttHoldsBetweenTypedLetters() {
        val line = Line()
        val k = CwKeyer({ line }, {}, wpm = 40, usePtt = true, pttLeadMs = 0, pttTailMs = 20)
        k.type("E")
        waitFor(2000) { line.downs.size == 1 && k.typedWaiting() == 0 }
        Thread.sleep(250)
        k.type("E")
        waitFor(2000) { line.downs.size == 2 && k.typedWaiting() == 0 }
        Thread.sleep(100)
        assertEquals(listOf(true), line.ptt.toList())
        waitFor(2000) { line.ptt.size >= 2 }
        val seen = line.ptt.toList()
        k.close()
        assertEquals(listOf(true, false), seen)
    }
}
