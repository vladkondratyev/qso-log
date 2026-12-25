package ru.r3xed.qsolog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.ui.DxAlertSettings
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** 3.8.3: the spot notifications' bands, modes and quiet hours. -PshotsMain=ru.r3xed.qsolog.Check383Kt -PshotsOut=<folder> */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU)
            state.changeDxConfig(state.dxConfig.copy(server = "127.0.0.1:1", extra = emptyList())) // no real cluster
            state.changeDxAlerts(state.dxAlerts.copy(enabled = true, bands = setOf("20m", "15m"), modes = setOf("CW"), night = true))
            for (w in listOf(420, 760)) {
                val s = ImageComposeScene(w, 860, Density(1f)) { QsoTheme(false) { androidx.compose.material3.Surface { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { DxAlertSettings(state) } } } }
                val t0 = System.nanoTime()
                repeat(4) { s.render(System.nanoTime() - t0); delay(40) }
                File(out, "dx-$w.png").writeBytes(s.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                s.close()
            }
            // The "+" after the modes: only CW is on in the settings.
            state.changeDxAlerts(state.dxAlerts.copy(enabled = false)); state.closeWhatsNew(); state.offerAnswered()
            ru.r3xed.qsolog.data.MODES.filter { it != "CW" }.forEach { state.setModeEnabled(it, false) }
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            for (table in listOf(false, true)) {
                if (state.tableMode != table) state.toggleTableMode()
                state.newQso(); state.setCall("R1DEMO"); state.setMode("CW")
                val s = ImageComposeScene(1280, 800, Density(1f)) { QsoTheme(false) { App(state, files) } }
                val t0 = System.nanoTime()
                repeat(4) { s.render(System.nanoTime() - t0); delay(40) }
                File(out, if (table) "plus-table.png" else "plus-card.png").writeBytes(s.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                s.close()
            }
        }
    }
    kotlin.system.exitProcess(0)
}
