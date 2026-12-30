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
        // 3.8.4 first, then 3.8: the table's column, the bandmap and the terminal are the computer's; the widget and the watch are the phone's.
        I18n.chosen = Lang.RU
        try {
            assertTrue(listOf(true, false).all { d -> WhatsNew.items(d).take(2).any { it.startsWith("Спутники") } && WhatsNew.items(d).any { it.startsWith("Своё меню") } && WhatsNew.items(d).any { "QRZ.ru" in it } && WhatsNew.items(d).any { it.startsWith("Автокопия") } })
            assertTrue(WhatsNew.items(desktop = true).any { "«Выгрузка»" in it } && WhatsNew.items(desktop = true).any { "Flatpak" in it })
            assertTrue(WhatsNew.items(desktop = true).none { "Wear OS" in it || "Виджет" in it })
            assertTrue(WhatsNew.items(desktop = false).any { "Wear OS" in it } && WhatsNew.items(desktop = false).none { "fldigi" in it || "qso-log-cli" in it || "бендмап" in it })
        } finally {
            I18n.chosen = Lang.SYSTEM
        }
    }
}
