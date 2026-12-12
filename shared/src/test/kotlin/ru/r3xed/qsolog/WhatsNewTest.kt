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
        // 3.5: the table first on the computer, the saved contact first on the phone; the replacement files of 3.4 after them.
        I18n.chosen = Lang.RU
        try {
            assertTrue(WhatsNew.items(desktop = true).first().startsWith("Журнал таблицей"))
            assertTrue(WhatsNew.items(desktop = false).first().startsWith("Только что записанная связь"))
            assertTrue(WhatsNew.items(desktop = true).any { it.startsWith("Отдельные окна") })
            assertTrue(WhatsNew.items(desktop = true).any { "Backspace" in it })
            assertTrue(WhatsNew.items(desktop = false).none { "OmniRig" in it || "Backspace" in it || "Отдельные окна" in it })
            assertTrue(WhatsNew.items(desktop = false).any { "Плотный журнал" in it })
        } finally {
            I18n.chosen = Lang.SYSTEM
        }
    }
}
