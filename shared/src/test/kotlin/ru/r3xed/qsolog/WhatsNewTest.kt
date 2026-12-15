package ru.r3xed.qsolog

import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertTrue

class WhatsNewTest {
    @Test
    fun reportCarriesVersionAndDeviceOnly() {
        val u = ProblemReport.url("1.18.0", "macOS 15", "arm64")
        assertTrue(u.startsWith("https://github.com/vladkondratyev/qso-log/issues/new?body="))
        val body = URLDecoder.decode(u.substringAfter("body="), "UTF-8")
        assertTrue("QSO-LOG 1.18.0 · macOS 15 · arm64" in body)
        assertTrue(' ' !in u)
    }

    @Test
    fun reportCarriesTheCrash() {
        val e = IllegalStateException("boom", IndexOutOfBoundsException("Index 0"))
        val text = ProblemReport.crashText(e)
        assertTrue(text.startsWith("java.lang.IllegalStateException: boom"))
        assertTrue("Caused by: java.lang.IndexOutOfBoundsException" in text)
        val body = URLDecoder.decode(ProblemReport.url("2.9.7", "Android 10", "Tablet", crash = text).substringAfter("body="), "UTF-8")
        assertTrue("```" in body && "boom" in body)
    }

    @Test
    fun computerAndPhonePoints() {
        // 3.6.1 first, then all of 3.6: FT8, the watch and the widget are the phone's; the blank of the table mode is the computer's.
        I18n.chosen = Lang.RU
        try {
            assertTrue(WhatsNew.items(desktop = false).any { it.startsWith("FT8 и FT4") })
            assertTrue(WhatsNew.items(desktop = true).any { it.startsWith("Удалённая станция") })
            assertTrue(WhatsNew.items(desktop = true).any { "бланк" in it })
            assertTrue(WhatsNew.items(desktop = true).none { "Wear OS" in it || "Виджет" in it || "FT8 / FT4" in it })
            assertTrue(listOf(true, false).all { d -> WhatsNew.items(d).any { "RDA" in it } && "S-метр" in WhatsNew.items(d).first() })
        } finally {
            I18n.chosen = Lang.SYSTEM
        }
    }
}
