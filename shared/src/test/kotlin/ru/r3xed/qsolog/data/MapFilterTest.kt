package ru.r3xed.qsolog.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapFilterTest {
    private val today = LocalDate.of(2026, 12, 18)
    private fun q(id: Long, call: String, daysAgo: Long, band: String, mode: String, lat: Double? = 55.0) =
        Qso(id = id, call = call, timeUtc = today.minusDays(daysAgo).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), band = band, mode = mode, lat = lat, lon = lat?.let { 37.0 })

    private val log = listOf(
        q(1, "R1DEMO", 0, "20m", "CW"), q(2, "R1DEMO", 10, "40m", "SSB"), q(3, "R2DEMO", 29, "20M", "ft8"), q(4, "R3DEMO", 30, "20m", "CW"), q(5, "R4DEMO", 400, "2m", "FM", lat = null),
    )

    private fun ids(f: MapFilter) = f.contacts(log, today).map { it.id }

    @Test
    fun offShowsNothingAndEverythingIsTheDefault() {
        assertEquals(listOf(1L, 2, 3, 4, 5), ids(MapFilter()))
        assertEquals(emptyList(), ids(MapFilter(on = false)))
        assertEquals(emptyList(), MapFilter.stations(emptyList()))
    }

    @Test
    fun periodBandAndMode() {
        assertEquals(listOf(1L), ids(MapFilter(period = MapPeriod.TODAY)))
        assertEquals(listOf(1L, 2, 3), ids(MapFilter(period = MapPeriod.MONTH)))
        assertEquals(listOf(1L, 3), ids(MapFilter(period = MapPeriod.MONTH, bands = setOf("20m"))))
        assertEquals(listOf(3L), ids(MapFilter(bands = setOf("20m"), modes = setOf("FT8"))))
        assertEquals(listOf(4L), ids(MapFilter(period = MapPeriod.CUSTOM, from = today.minusDays(30), to = today.minusDays(30))))
    }

    @Test
    fun oneStationPerCallWithAPlace() {
        val s = MapFilter.stations(log)
        assertEquals(listOf("R1DEMO ×2", "R2DEMO", "R3DEMO"), s.map { it.label })
        assertEquals(1L, s[0].latest.id)
    }

    @Test
    fun keptAsText() {
        val f = MapFilter(false, MapPeriod.CUSTOM, LocalDate.of(2026, 1, 2), null, setOf("20m", "40m"), setOf("CW"))
        assertEquals(f, MapFilter.decode(f.encode()))
        assertEquals(MapFilter(), MapFilter.decode(""))
        assertEquals(MapFilter(), MapFilter.decode(MapFilter().encode()))
        assertTrue(f.active)
        assertFalse(MapFilter(on = false).active)
    }
}
