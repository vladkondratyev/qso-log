package ru.r3xed.qsolog.data

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CallPlaceTest {
    private val winter = Instant.parse("2026-12-12T12:00:00Z").toEpochMilli()
    private val summer = Instant.parse("2026-07-12T12:00:00Z").toEpochMilli()

    /** Wish of 12.12.2026: every UA9/UA0 was 686 km from Omsk — the middle of "Asiatic Russia". */
    @Test
    fun siberiaByRegion() {
        val omsk = LatLon(54.99, 73.37)
        fun km(call: String) = Geo.distanceKm(omsk, CallPlace.of(call)!!.position)
        assertTrue(km("R9MDEMO") < 5)
        assertTrue(km("RK0UDEMO") in 2400.0..2800.0)
        assertTrue(km("R9ODEMO") in 550.0..650.0)
        assertEquals(6 * 60, CallPlace.of("R9MDEMO")!!.offsetMinutes(summer))
        assertEquals("18", CallPlace.of("RK0UDEMO")!!.cqZone)
    }

    @Test
    fun everyRegionHasItsPlace() = RussianRegions.ALL.forEach { r ->
        assertNotNull(CallPlace.of(r.blocks[0].substringBefore('-') + "DEMO")?.region, r.name)
    }

    @Test
    fun abroadAndPortable() {
        val ja = CallPlace.of("JA1DEMO")!!
        assertEquals("Japan", ja.title)
        assertEquals(21, ja.localTime(winter).hour)
        assertEquals("25", ja.cqZone)
        assertEquals(60, CallPlace.of("DL1DEMO")!!.offsetMinutes(winter))
        assertEquals(120, CallPlace.of("DL1DEMO")!!.offsetMinutes(summer))
        assertNull(CallPlace.of("DL/R9MDEMO")!!.region)
        assertNull(CallPlace.of("R9MDEMO/3")!!.region)
        assertEquals("R9MDEMO/P".let { CallPlace.of(it)!!.region }, "Омская область")
        assertNull(CallPlace.of(""))
    }
}
