package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals

class TranslitTest {
    @Test
    fun passportLetters() {
        assertEquals("Shchukin", Translit.latin("Щукин"))
        assertEquals("Iuliia", Translit.latin("Юлия"))
        assertEquals("Khabarovsk", Translit.latin("Хабаровск"))
        assertEquals("Moskovskaia oblast", Translit.latin("Московская область"))
        assertEquals("Podolsk", Translit.latin("Подольск"))
        assertEquals("Fedor", Translit.latin("Фёдор"))
        assertEquals("Ruben-Demo, R1DEMO", Translit.latin("Рубен-Демо, R1DEMO"))
        assertEquals("SHCHUKIN Zh.", Translit.latin("ЩУКИН Ж."))
        assertEquals("Kyiv", Translit.latin("Kyiv"))
    }

    @Test
    fun countryByDxcc() {
        val i = QrzInfo("R1DEMO", "Иван", "Демонстров", "Санкт-Петербург", "Россия", "KO59", null, null, region = "Ленинградская область")
        val l = Translit.info(i, "European Russia")
        assertEquals("Ivan", l.name)
        assertEquals("Sankt-Peterburg", l.city)
        assertEquals("European Russia", l.country)
        assertEquals("Leningradskaia oblast", l.region)
    }
}
