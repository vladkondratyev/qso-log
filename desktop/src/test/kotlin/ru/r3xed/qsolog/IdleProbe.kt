@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package ru.r3xed.qsolog

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.scene.MultiLayerComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Surface
import ru.r3xed.qsolog.ui.QsoTheme

/**
 * How many frames a window asks for while nothing happens (a window draws one for each request, 60 a second at most):
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.IdleProbeKt
 */
fun main(): Unit = runBlocking(Dispatchers.Main) {
    val data = java.nio.file.Files.createTempDirectory("qsolog-idle").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
    suspend fun probe(name: String, content: @Composable () -> Unit) {
        var asked = true
        val surface = Surface.makeRasterN32Premul(1280, 720)
        val scene = MultiLayerComposeScene(density = Density(1f), size = IntSize(1280, 720), coroutineContext = Dispatchers.Main, invalidate = { asked = true })
        scene.setContent(content)
        var n = 0
        suspend fun run(ms: Long) {
            val end = System.nanoTime() + ms * 1_000_000
            while (System.nanoTime() < end) {
                if (asked) { asked = false; n++; scene.render(surface.canvas.asComposeCanvas(), System.nanoTime()) }
                delay(16)
            }
        }
        run(5000); n = 0; run(3000)
        println("$name: ${n / 3} frames a second")
        scene.close()
    }
    probe("plain text") { Text("x") }
    probe("pending delay") { Text("x"); LaunchedEffect(Unit) { delay(60_000) } }
    probe("field with the cursor, plain Compose") { FocusedField() }
    val state = AppState(); state.closeWhatsNew()
    probe("field with the cursor, QsoTheme") { QsoTheme(false, state.uiScale) { FocusedField() } }
    val app = @Composable { QsoTheme(false, state.uiScale) { App(state, files) } }
    for (p in listOf(Pane.Empty, Pane.Dashboard, Pane.DxCluster, Pane.Propagation, Pane.Map, Pane.Settings)) { state.pane = p; probe("$p", app) }
    state.pane = Pane.Empty; state.newQso(); probe("new card", app)
    state.setCall("R9DEMO"); probe("new card with a callsign", app)
    kotlin.system.exitProcess(0)
}

@Composable
private fun FocusedField() {
    val f = remember { FocusRequester() }
    OutlinedTextField("x", {}, modifier = Modifier.focusRequester(f))
    LaunchedEffect(Unit) { f.requestFocus() }
}
