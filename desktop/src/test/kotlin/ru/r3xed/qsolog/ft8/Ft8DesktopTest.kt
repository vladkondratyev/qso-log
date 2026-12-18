package ru.r3xed.qsolog.ft8

import java.util.Random
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Ft8DesktopTest {
    private val texts = listOf("CQ R9DEMO" to 700, "UA3DEM JA1DEM -07" to 1200, "CQ DL1DEM JO62" to 1900)

    /** A turn of band noise with [texts] in it, half a second after its start. */
    private fun turn(ft4: Boolean, gain: Float): FloatArray {
        val r = Random(5)
        val x = FloatArray(if (ft4) 90_000 else 180_000) { (r.nextGaussian() * 0.05).toFloat() }
        for ((t, hz) in texts) Ft8Native.sound(t, hz, ft4, 12_000)?.forEachIndexed { i, v -> if (6_000 + i < x.size) x[6_000 + i] += v * gain }
        return x
    }

    @Test
    fun decoderOfThisSystemHearsThreeStationsInNoise() {
        assertNull(Ft8Native.problem)
        for (ft4 in listOf(false, true)) {
            val sent = texts.filter { Ft8Native.sound(it.first, it.second, ft4, 12_000) != null }
            assertTrue(sent.size >= 2)
            val heard = Ft8Native.decode(0, turn(ft4, 0.03f), ft4)
            for ((t, hz) in sent) assertTrue(heard.any { it.text == t && Math.abs(it.hz - hz) <= 6 }, "$t: $heard")
        }
    }

    /** Sound in 20 ms pieces: each turn goes to the decoder once, from its own beginning. */
    @Test
    fun turnsAreCutFromTheStream() {
        var t = 1_790_000_000_000L / 15_000 * 15_000
        val got = mutableListOf<Pair<Long, FloatArray>>()
        val two = CountDownLatch(2)
        val s = Ft8Slots(false, { t }, { slot, x, _ -> synchronized(got) { got += slot to x }; two.countDown(); emptyList() }) { _, _ -> }
        val start = t
        repeat(1500) { t += 20; s.push(FloatArray(240) { _ -> ((t - start) / 15_000f) }) }
        assertTrue(two.await(5, TimeUnit.SECONDS))
        s.close()
        assertEquals(listOf(start, start + 15_000), got.map { it.first })
        assertEquals(13_700 * 12, got[0].second.size)
        assertTrue(got[1].second.drop(240).all { it >= 1f })
    }

    @Test
    fun risksAreAllWritten() = assertTrue(Ft8Risks.items.size >= 7 && Ft8Risks.items.all { it.second.length > 40 })
}
