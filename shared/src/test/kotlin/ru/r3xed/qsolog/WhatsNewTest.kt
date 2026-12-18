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
        // 3.7: FT8, the terminal and the installer are the computer's; the menu and the watch are the phone's.
        I18n.chosen = Lang.RU
        try {
            assertTrue(WhatsNew.items(desktop = true).first().startsWith("FT8 и FT4 на компьютере"))
            assertTrue(WhatsNew.items(desktop = true).any { "qso-log-cli tui" in it } && WhatsNew.items(desktop = true).any { "установщик" in it })
            assertTrue(WhatsNew.items(desktop = true).none { "Wear OS" in it || "⋮" in it })
            assertTrue(WhatsNew.items(desktop = false).any { "Wear OS" in it } && WhatsNew.items(desktop = false).none { "COM-порт" in it || "qso-log-cli" in it })
            assertTrue(listOf(true, false).all { d -> WhatsNew.items(d).any { "Club Log" in it } && WhatsNew.items(d).any { it.startsWith("Карта QSO") } })
        } finally {
            I18n.chosen = Lang.SYSTEM
        }
    }
}
