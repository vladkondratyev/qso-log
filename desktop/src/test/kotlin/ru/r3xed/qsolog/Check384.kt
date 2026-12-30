package ru.r3xed.qsolog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
import ru.r3xed.qsolog.digi.describe
import ru.r3xed.qsolog.ui.CatSettings
import ru.r3xed.qsolog.ui.CwSettings
import ru.r3xed.qsolog.ui.FldigiSettings
import ru.r3xed.qsolog.ui.QsoTheme
import ru.r3xed.qsolog.ui.RigPanel
import java.io.File
import java.nio.file.Files

/**
 * 3.8.4: the transceivers, the names of the message buttons, fldigi. -PshotsMain=ru.r3xed.qsolog.Check384Kt -PshotsOut=<folder>
 * -PshotsArgs="7399 40": also takes contacts from a real fldigi on that port for so many seconds.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU)
            state.changeDxConfig(state.dxConfig.copy(server = "127.0.0.1:1", extra = emptyList())) // no real cluster
            suspend fun shot(name: String, w: Int, h: Int, content: @Composable () -> Unit) {
                val s = ImageComposeScene(w, h, Density(1f)) { QsoTheme(false) { androidx.compose.material3.Surface { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } } } }
                val t0 = System.nanoTime()
                repeat(4) { s.render(System.nanoTime() - t0); delay(40) }
                File(out, "$name.png").writeBytes(s.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                s.close()
            }
            state.changeCat(state.catConfig.copy(rig = "IC-736", baud = 1200))
            state.addRig(); state.renameRig("Второй на даче")
            state.changeCat(state.catConfig.copy(rig = "IC-7300"))
            println("rigs: " + state.rigProfiles.list.map { it.title to it.values["cat_rig"] } + " active " + state.rigProfiles.active + " now " + state.catConfig.rig)
            shot("cat", 520, 1500) { CatSettings(state) }
            shot("panel", 520, 700) { RigPanel(state) }
            state.nextRig()
            println("after the switch: " + state.catConfig.rig + " " + state.catConfig.baud)
            shot("cw", 520, 1900) { CwSettings(state) }
            state.closeWhatsNew(); state.pane = Pane.Empty
            // Satellites from orbits fetched before (QSOLOG_ORBITS=<csv>): CelesTrak allows one download per update.
            System.getenv("QSOLOG_ORBITS")?.let { f ->
                val dir = File(System.getProperty("qsolog.data"), "satellites").apply { mkdirs() }
                File(dir, "orbits.csv").apply { writeText(File(f).readText()); setLastModified(System.currentTimeMillis()) }
                state.updateSettings(state.settings.copy(myCall = "UA3DEMO", myLocator = "KO85ts"))
                suspend fun app(name: String, w: Int, h: Int, wait: Long = 2500, density: Float = 1f, content: @Composable () -> Unit) {
                    val s = ImageComposeScene((w * density).toInt(), (h * density).toInt(), Density(density)) { QsoTheme(false) { androidx.compose.material3.Surface { content() } } }
                    val t0 = System.nanoTime()
                    while (System.nanoTime() - t0 < wait * 1_000_000) { s.render(System.nanoTime() - t0); delay(60) }
                    File(out, "$name.png").writeBytes(s.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                    s.close()
                }
                app("desktop-62-satellites", 1280, 860, 7000, 2f) { ru.r3xed.qsolog.ui.SatellitesPane(state) }
                app("sat-narrow", 480, 1300) { ru.r3xed.qsolog.ui.SatellitesPane(state) }
                state.satPasses.firstOrNull { it.sat.title == "RS-44" }?.let { state.pickSatPass(it) }; delay(4000)
                println("RS-44: " + state.satTx?.map { it.title to it.mode } + " all " + state.satPasses.size)
                state.newSatQso()
                println("card: " + listOf(state.form.freq, state.form.band, state.form.mode) + state.form.adif.filterKeys { it.startsWith("SAT") || it.startsWith("PROP") || it.endsWith("_RX") })
                app("sat-card", 900, 900, 1000) { App(state, Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })) }
                state.setCall("R1DEMO"); state.trySave(); delay(800)
                println("saved: " + state.allQsos.firstOrNull()?.let { listOf(it.call, it.band, it.freqMhz, it.mode, it.adif) })
                state.satOnMap()
                app("sat-map", 1100, 800, 5000) { ru.r3xed.qsolog.ui.MapPane(state) }
                state.mapSatellite = null
                // QSOLOG_WSPR=<a callsign on the air now>: who hears its WSPR. The picture is not for publishing.
                System.getenv("QSOLOG_WSPR")?.let { call ->
                    state.updateSettings(state.settings.copy(myCall = call)); state.toggleMapLayer("heard"); delay(6000)
                    println("wspr: " + state.prop.heardWspr.size + " psk: " + state.prop.heardMe.size + " problems: " + state.prop.problems.keys)
                    app("wspr-map", 1000, 700, 5000) { ru.r3xed.qsolog.ui.MapPane(state) }
                }
                state.pane = Pane.Empty
            }
            val port = args.getOrNull(1)?.toInt()
            state.changeFldigi(state.fldigiConfig.copy(enabled = true, openCard = true, port = port ?: 1))
            delay(1500)
            shot("fldigi", 520, 700) { FldigiSettings(state) }
            if (port != null) {
                val until = System.currentTimeMillis() + args[2].toInt() * 1000
                var was = ""
                while (System.currentTimeMillis() < until) {
                    val now = state.fldigiStatus.describe() + " | card " + state.pane + " " + state.form.call + " " + state.form.mode + " | log " + state.allQsos.map { listOf(it.call, it.mode, it.band, it.freqMhz, it.name, it.rstSent, it.rstRcvd) }
                    if (now != was) { println(now); was = now }
                    delay(200)
                }
                state.stopDigi()
            }
        }
    }
    kotlin.system.exitProcess(0)
}
