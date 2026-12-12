package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AirTest {
    private val xml = """<solar><solardata><solarflux>142</solarflux><aindex> 8</aindex><kindex> 2</kindex><calculatedconditions>
        <band name="80m-40m" time="day">Fair</band><band name="80m-40m" time="night">Good</band>
        <band name="12m-10m" time="day">Good</band><band name="12m-10m" time="night">Poor</band></calculatedconditions></solardata></solar>"""

    @Test fun roundTrip() {
        val a = Air.parse(xml, Air(today = 7, spot = "VP8DEMO 14.025 CW — \"new\"", spotAt = 5), 100)!!
        assertEquals("142", a.sfi); assertEquals("8", a.a); assertEquals(2, a.bands.size); assertEquals(7, a.today)
        assertEquals(a, Air.decode(a.encode()))
        assertEquals(listOf(2, 1, 0, -1), listOf("Good", "fair", "Poor", "").map(Air::grade))
    }

    @Test fun rubbish() {
        assertEquals(Air(), Air.decode(null)); assertEquals(Air(), Air.decode("{")); assertNull(Air.parse("<html>", Air(), 1))
    }
}
