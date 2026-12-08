package ru.r3xed.qsolog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import ru.r3xed.qsolog.data.DxClusterConfig
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/**
 * 3.4 replacement files (08.12.2026): the table shows the contact just saved (oldest first, the card apart), the
 * maximum contrast, the cluster on two servers with one's own address:
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check342Kt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/check342" }).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            state.changeLanguage(Lang.RU)
            state.closeWhatsNew()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            var dark by mutableStateOf(false)
            val big = ImageComposeScene(2048, 1400, Density(2f)) {
                QsoTheme(dark, state.uiScale, contrast = state.highContrast, focusRing = state.focusRing) { key(state.language) { App(state, files) } }
            }
            val t0 = System.nanoTime()
            fun frame() = big.render(System.nanoTime() - t0)
            suspend fun shot(name: String, waitMs: Long = 1500) {
                repeat((waitMs / 250).toInt()) { frame(); delay(250) }
                File(out, "$name.png").writeBytes(frame().encodeToData(EncodedImageFormat.PNG)!!.bytes)
                println(name)
            }
            suspend fun render(name: String, w: Int, h: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
                val scene = ImageComposeScene(w, h, Density(2f), content = content)
                val t = System.nanoTime()
                repeat(6) { scene.render(System.nanoTime() - t); delay(200) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                scene.close()
                println(name)
            }

            // The table, oldest first (its default), the card in a window of its own: each saved contact comes into view.
            if (!state.tableMode) state.toggleTableMode()
            if (!state.separateCard) state.toggleSeparateCard()
            shot("table-before", 2000)
            val calls = (1..40).map { "R${it % 10}A${('A' + it % 26)}DEMO" }
            for (c in calls) {
                state.newQso()
                state.setCall(c)
                state.saveAndNext()?.let { error("not saved: $it") }
                repeat(3) { frame(); delay(60) }
            }
            state.closeEditor()
            shot("table-after-40-saves", 2500)
            // The other way round: the newest first.
            state.sortTable(ru.r3xed.qsolog.ui.TableColumn.DATE)
            state.newQso(); state.setCall("UA9ZZDEMO"); state.saveAndNext(); state.closeEditor()
            shot("table-desc-after-save", 2500)
            state.sortTable(ru.r3xed.qsolog.ui.TableColumn.DATE)
            println("sort desc: " + state.tableSortDesc)

            // Latin whatever the layout.
            state.newQso()
            state.setCall("гф3вуьщ.з")
            check(state.form.call == "UA3DEMO/P") { state.form.call }
            state.closeEditor()

            // The maximum contrast, light and dark.
            state.changeHighContrast(true)
            shot("contrast-light-table")
            dark = true
            shot("contrast-dark-table")
            dark = false
            state.toggleTableMode()
            state.pane = Pane.Settings
            shot("contrast-light-settings")
            state.changeHighContrast(false)
            shot("normal-light-settings")
            state.pane = Pane.Empty

            // The cluster on two servers: an ordinary node and one's own "CW Skimmer".
            val node = fakeCluster()
            val skimmer = fakeSkimmer()
            val a = "127.0.0.1:${node.localPort}"
            val b = "127.0.0.1:${skimmer.localPort}"
            if (state.separateDx) state.toggleSeparateDx()
            state.changeDxConfig(DxClusterConfig(server = a, login = "UA3DEMO").addCustom(b, "CW Skimmer"))
            state.openDxCluster()
            shot("dx-two-servers", 5000)
            println("cluster: " + state.dxStatus)
            state.changeHighContrast(true)
            shot("dx-two-servers-contrast", 800)
            state.changeHighContrast(false)
            state.stopDxCluster()
            node.close(); skimmer.close()

            render("dx-settings-servers", 900, 2000) {
                QsoTheme(false, state.uiScale) {
                    var c by remember { mutableStateOf(DxClusterConfig().addCustom("127.0.0.1:7300", "CW Skimmer")) }
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                            ru.r3xed.qsolog.ui.DxClusterSettings(c, "UA3DEMO") { c = it }
                        }
                    }
                }
            }
        }
    }
    kotlin.system.exitProcess(0)
}

/** A made-up CW Skimmer's telnet server: asks for the callsign, then sends skimmer spots ("DX de UA3DEMO-#: …"). */
private fun fakeSkimmer(): java.net.ServerSocket {
    val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress())
    Thread {
        val c = runCatching { server.accept() }.getOrNull() ?: return@Thread
        c.use {
            val w = it.getOutputStream()
            val r = it.getInputStream().bufferedReader()
            fun say(t: String) { w.write(t.toByteArray(Charsets.ISO_8859_1)); w.flush() }
            say("Please enter your callsign: ")
            r.readLine()
            say("Hello UA3DEMO! CW Skimmer\r\n")
            val fmt = java.time.format.DateTimeFormatter.ofPattern("HHmm")
            fun t(minAgo: Long) = fmt.format(java.time.LocalTime.now(java.time.ZoneOffset.UTC).minusMinutes(minAgo))
            listOf(14025.0 to "R9DEMO", 7008.2 to "OH2DEMO", 14023.5 to "VK9DEMO").forEachIndexed { i, (khz, call) ->
                Thread.sleep(300)
                say("DX de UA3DEMO-#:".padEnd(16) + String.format(java.util.Locale.ROOT, "%9.1f", khz) + "  " + call.padEnd(13) + "CW 22 dB 28 WPM CQ".padEnd(30) + t(i.toLong()) + "Z\r\n")
            }
            runCatching { while (r.readLine() != null) Unit }
        }
    }.apply { isDaemon = true; start() }
    return server
}
