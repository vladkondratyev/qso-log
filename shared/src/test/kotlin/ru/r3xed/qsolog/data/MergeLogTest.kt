package ru.r3xed.qsolog.data

import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals

class MergeLogTest {
    private val order = compareByDescending<Qso> { it.timeUtc }.thenByDescending { it.id }

    /** Whatever is added, changed, moved in time or deleted, the result is what reading the whole log would give. */
    @Test
    fun sameAsReadingAgain() {
        val rnd = Random(7)
        repeat(300) {
            val db = (1L..rnd.nextLong(2, 40)).associateWith { Qso(id = it, call = "R${it}DEMO", timeUtc = rnd.nextLong(20)) }.toMutableMap()
            val before = db.values.sortedWith(order)
            val ids = List(rnd.nextInt(5)) { rnd.nextLong(1, 45) }.toSet()
            ids.forEach { if (rnd.nextInt(3) == 0) db.remove(it) else db[it] = Qso(id = it, call = "R0DEMO", timeUtc = rnd.nextLong(20)) }
            assertEquals(db.values.sortedWith(order), mergeLog(before, ids, ids.mapNotNull { db[it] }))
        }
    }
}
