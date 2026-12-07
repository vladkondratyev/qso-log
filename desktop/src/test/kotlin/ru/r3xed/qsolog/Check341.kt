package ru.r3xed.qsolog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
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
import ru.r3xed.qsolog.data.UiScale
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/**
 * 3.4 replacement files (07.12.2026): the spots' own time in the cluster settings, and a window's own scale:
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check341Kt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/check341" }).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            state.changeLanguage(Lang.RU)
            state.closeWhatsNew()
            suspend fun render(name: String, w: Int, h: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
                val scene = ImageComposeScene(w, h, Density(2f), content = content)
                val t0 = System.nanoTime()
                repeat(6) { scene.render(System.nanoTime() - t0); delay(200) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                scene.close()
                println(name)
            }
            render("dx-settings-own-time", 900, 1500) {
                QsoTheme(false, state.uiScale) {
                    var c by remember { mutableStateOf(DxClusterConfig(keepMinutes = 1440)) }
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                            ru.r3xed.qsolog.ui.DxClusterSettings(c, "UA3DEMO") { c = it }
                        }
                    }
                }
            }
            // The cluster's window at its own scale; the main one stays at 100%.
            state.changeWindowScale("dx", UiScale.S130)
            check(state.windowScale("dx") == UiScale.S130 && state.windowScale("card") == state.uiScale)
            listOf("dx-window-own-130" to state.windowScale("dx"), "dx-window-main-100" to state.uiScale).forEach { (n, sc) ->
                render(n, 900, 900) {
                    QsoTheme(false, sc) {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { ru.r3xed.qsolog.ui.DxClusterPane(state) }
                    }
                }
            }
            state.changeWindowScale("dx", null)
            check(state.windowScale("dx") == state.uiScale)
        }
    }
    kotlin.system.exitProcess(0)
}
