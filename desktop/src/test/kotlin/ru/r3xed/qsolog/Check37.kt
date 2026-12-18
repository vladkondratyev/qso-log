package ru.r3xed.qsolog

import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.cat.CatLinkType
import ru.r3xed.qsolog.cat.Rigs
import ru.r3xed.qsolog.ft8.Ft8Slots
import ru.r3xed.qsolog.ui.Ft8Pane
import ru.r3xed.qsolog.ui.MapPane
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** 3.7: the FT8 section with its risks, and the map's contacts. -PshotsMain=ru.r3xed.qsolog.Check37Kt -PshotsOut=<folder> */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", args.getOrNull(1)?.let { File(it).copyRecursively(Files.createTempDirectory("q").toFile().resolve("d")); it } ?: Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    System.setProperty("qsolog.demo", "1")
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.finishWelcome(); state.closeWhatsNew()
            rigFreq = 14_074_000; rigMode = "PKTUSB"
            state.changeCat(state.catConfig.copy(enabled = true, rig = Rigs.RIGCTLD, link = CatLinkType.NETWORK, host = "127.0.0.1", port = fakeRigctld().localPort))
            delay(1500)
            suspend fun shot(name: String, wait: Int = 1200, body: @androidx.compose.runtime.Composable () -> Unit) {
                val scene = ImageComposeScene(1800, 1120, Density(2f)) { QsoTheme(false) { Surface { body() } } }
                val t0 = System.nanoTime()
                repeat(wait / 80) { scene.render(System.nanoTime() - t0); delay(80) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes); scene.close()
            }
            state.pane = Pane.Ft8
            shot("ft8-risks") { Ft8Pane(state) }
            state.ft8.acceptRisks()
            shot("ft8", 2500) {
                Ft8Pane(state)
                androidx.compose.runtime.LaunchedEffect(Unit) { 
                    delay(300); state.ft8.demo()
                    // A callsign of seven letters does not fit a standard FT8 message: the pictures' own *DEMO calls.
                    val shown = state.ft8.rows.map { r -> r.copy(d = ru.r3xed.qsolog.ft8.Ft8Decode(r.d.slotMs, r.d.snr, r.d.dtMs, r.d.hz, r.d.text.replace(Regex("DEM\\b"), "DEMO"))) }
                    state.ft8.rows.clear(); state.ft8.rows.addAll(shown); state.ft8.picked = shown[1].d
                }
            }
            state.pane = Pane.Map
            shot("map", 5000) { MapPane(state) }
        }
    }
    kotlin.system.exitProcess(0)
}
