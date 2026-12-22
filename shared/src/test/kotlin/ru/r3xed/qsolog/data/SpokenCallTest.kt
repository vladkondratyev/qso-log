package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpokenCallTest {
    private fun call(t: String) = SpokenCall.parse(t).call

    @Test fun russianSpelling() {
        assertEquals("R3DEMO", call("Роман три Дмитрий Елена Михаил Ольга"))
        assertEquals("UA9DEM", call("ульяна анна девять дмитрий елена мария"))
        assertEquals("RJ3QX", call("Роман Иван краткий три щука мягкий знак"))
        assertEquals("R9VW", call("радио девятка Женя Василий"))
    }

    @Test fun internationalSpelling() {
        assertEquals("R3DEMO", call("Romeo three Delta Echo Mike Oscar"))
        assertEquals("K1XDE", call("kilo one x-ray delta echo"))
        assertEquals("R3DE/P", call("ромео три дельта эхо portable"))
    }

    @Test fun numbersAndCallsignsAtOnce() {
        assertEquals("R23DEMO", call("роман двадцать три Д Е М О"))
        assertEquals("R100DE", call("р 100 дмитрий елена"))
        assertEquals("R90DE", call("роман девяносто дмитрий елена"))
        assertEquals("R3DEMO", call("R3 DEMO"))
        assertEquals("R3DEMO", call("р3демо"))
        assertEquals("UA3DEM/3", call("UA3DEM дробь три"))
    }

    @Test fun nearWordsAreGuesses() {
        val h = SpokenCall.parse("Роман три Дмитрии Елена Михайл Ольга")
        assertEquals("R3DEMO", h.call)
        assertEquals(2, h.guesses)
        assertEquals("R3DEMR", call("роман три дмитрий елена михаил ростислав"))
    }

    @Test fun theLogComesFirstThenTheSurest() {
        val t = listOf("роман три дмитрий елена михаил анна", "роман три дмитрий елена михаил ольга", "какая погода")
        assertEquals(listOf("R3DEMA", "R3DEMO"), SpokenCall.candidates(t))
        assertEquals("R3DEMO", SpokenCall.candidates(t) { it == "R3DEMO" }.first())
        assertTrue(SpokenCall.candidates(listOf("какая сегодня погода")).isEmpty())
    }

    @Test fun shapes() {
        listOf("R3DEMO", "UA9DEM", "R23DEMO", "2E0DEM", "R0DEMO/P", "DL/R3DEMO", "E7DEMO", "R100DEM").forEach { assertTrue(SpokenCall.looksRight(it), it) }
        listOf("", "R", "DEMO", "333", "R3").forEach { assertFalse(SpokenCall.looksRight(it), it) }
    }
}
