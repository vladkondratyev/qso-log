package ru.r3xed.qsolog.menu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeaturesTest {
    /** A new function must not be forgotten here. */
    @Test
    fun everyFunctionIsDescribedOnce() {
        for (phone in listOf(true, false)) {
            val ids = Features.groups(phone).flatMap { it.items }.mapNotNull { it.fn }
            assertEquals((MenuFn.all(phone).map { it.id } - MenuFn.FEATURES).sorted(), ids.sorted())
        }
    }

    @Test
    fun findsByWords() {
        // Own texts: those of the program depend on the language of the computer.
        val all = listOf(FeatureGroup("Журнал", listOf(Feature("Очередь", "Через запятую"), Feature("Фото", "Найти"))), FeatureGroup("Эфир", listOf(Feature("Карта", "Связи"))))
        assertEquals(listOf("Очередь"), Features.find(all, "очередь ЗАПЯТУЮ").single().items.map { it.title })
        assertTrue(Features.find(all, "нет такого слова").isEmpty())
        assertEquals(all, Features.find(all, " "))
    }
}
