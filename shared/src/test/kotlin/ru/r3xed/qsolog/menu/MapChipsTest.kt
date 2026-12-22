package ru.r3xed.qsolog.menu

import kotlin.test.Test
import kotlin.test.assertEquals

class MapChipsTest {
    @Test
    fun keepsOrderAndAnEmptyRow() {
        assertEquals(MapChips.ALL, MapChips.decode(""))
        for (l in listOf(MapChips.ALL, emptyList(), listOf("muf", "contacts"))) assertEquals(l, MapChips.decode(MapChips.encode(l)))
        assertEquals(listOf("muf"), MapChips.decode("muf,unknown,muf"))
    }

    @Test
    fun movesWithinTheRow() {
        val l = listOf("contacts", "muf", "grey")
        assertEquals(listOf("muf", "contacts", "grey"), MapChips.move(l, "muf", -1))
        assertEquals(l, MapChips.move(l, "grey", 1))
        assertEquals(l, MapChips.move(l, "drap", 1))
    }
}
