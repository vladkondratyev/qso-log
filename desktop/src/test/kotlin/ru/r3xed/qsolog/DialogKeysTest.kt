package ru.r3xed.qsolog

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** GitHub #18: while a dialog is open the log behind it gets no plain keys. */
class DialogKeysTest {
    @Test
    fun aDialogTakesTheKeys() {
        System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-test").toString())
        val s = AppState()
        s.closeWhatsNew()
        assertFalse(s.dialogOpen)
        s.showLanSync = true
        assertTrue(s.dialogOpen)
        s.showLanSync = false
        s.paneDialogs++
        assertTrue(s.dialogOpen)
    }
}
