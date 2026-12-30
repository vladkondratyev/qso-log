package ru.r3xed.qsolog.menu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MenuLayoutTest {
    private val full = MenuLayout.usual(phone = true, simple = false)

    @Test fun usualMenusKeepTheirLines() {
        assertEquals(listOf("contest", "air", "exchange", "help", "settings"), full.entries.map { it.id })
        assertEquals(listOf("transfer", "sheet", "help", "rig", "settings"), MenuLayout.usual(phone = true, simple = true).entries.map { it.id })
        assertTrue(MenuFn.ALL.map { it.id }.let { it.size == it.distinct().size })
        listOf(true, false).forEach { p -> MenuLayout.usual(p, false).ids.forEach { id -> assertTrue(MenuFn.all(p).any { it.id == id }, id) } }
    }

    @Test fun removedLineIsListedAsMissingAndComesBack() {
        val m = full.remove("ft8")
        assertFalse("ft8" in m)
        assertTrue(m.missing(true).any { it.id == "ft8" })
        assertEquals("ft8", m.add("ft8", "air").groupOf("ft8")!!.items!!.last().id)
        assertEquals(listOf("contest", "air", "exchange", "help", "ft8", "settings"), m.add("ft8").entries.map { it.id })
    }

    @Test fun emptyGroupDisappearsAndSettingsStay() {
        val m = full.remove("features").remove("reference").remove("donate").remove("settings")
        assertTrue(m.groups.none { it.id == "help" })
        assertEquals("settings", m.entries.last().id)
        assertEquals(full, full.move("settings", -1))
    }

    @Test fun lastLineOfAGroupMovedToTheSameGroupStays() {
        val m = full.remove("features").remove("donate").add("reference", "help")
        assertEquals(listOf("reference"), m.groups.first { it.id == "help" }.items!!.map { it.id })
    }

    @Test fun moveStopsAtTheEnds() {
        assertEquals("propagation", full.move("rig", 1).groups.first().items!!.first().id)
        assertEquals(full, full.move("rig", -1))
        assertEquals(full, full.move("help", 1)) // «Настройки» stay last
    }

    @Test fun savedAndReadBackWithNames() {
        val m = full.rename("ft8", " Цифра\t\n на  даче ").rename("air", "Радио").addToNewGroup("backup", "Моё")
        val back = MenuLayout.decode(m.encode())
        assertEquals(m, back)
        assertEquals("Цифра на даче", back!!.entry("ft8")!!.title)
        assertEquals("Моё", back.groupOf("backup")!!.title)
        assertEquals("FT8 / FT4", m.rename("ft8", " ").entry("ft8")!!.title)
    }

    @Test fun strangeTextDoesNotBreakTheMenu() {
        assertNull(MenuLayout.decode(" "))
        val m = MenuLayout.decode("\tmap\t\nfuture\t\n#g\tX\nmap\t\nsettings\tY")!!
        assertEquals(listOf("map", "settings"), m.entries.map { it.id })
        assertEquals("", m.entries.last().name)
    }

    @Test fun buttons() {
        assertEquals(MenuButtons.PHONE, MenuButtons.decode(null, true))
        assertEquals(emptyList(), MenuButtons.decode("", true))
        assertEquals(listOf("map", "dx", "dashboard"), MenuButtons.put(MenuButtons.PHONE, 0, "map", true))
        assertEquals(listOf("dx", "map", "dashboard", "ref:3"), MenuButtons.put(MenuButtons.PHONE, 3, "ref:3", true))
        val five = listOf("dx", "map", "dashboard", "ft8", "rig")
        assertEquals(five, MenuButtons.put(five, 5, "awards", true))
        assertEquals(6, MenuButtons.put(five, 5, "awards", false).size)
    }

    @Test fun newFunctionIsOfferedOnlyWhereTheMenuHidesIt() {
        val all = MenuFn.all(true).filter { it.since < 39 } + MenuFn("rotator", "Поворотное устройство", "", since = 39)
        fun ids(l: MenuLayout?, simple: Boolean, state: String) = MenuOffer.functions(true, l, simple, state, all).map { it.id }
        assertEquals(emptyList(), ids(null, false, ""))
        assertEquals(listOf("rotator"), ids(null, true, ""))
        assertEquals(listOf("rotator"), ids(full, false, "38"))
        assertEquals(listOf("rotator"), ids(full, false, MenuOffer.closed("")))
        assertEquals(emptyList(), ids(full, false, MenuOffer.closed(MenuOffer.closed(""))))
        assertEquals(emptyList(), ids(full, false, MenuOffer.DONE))
        assertTrue(MenuOffer.due("") && MenuOffer.due("38") && MenuOffer.due("39?") && !MenuOffer.due("39"))
        // Whoever skipped 3.8 hears of its functions too.
        assertEquals(37, MenuOffer.answered(""))
    }
}
