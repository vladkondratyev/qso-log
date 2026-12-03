package ru.r3xed.qsolog

import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/**
 * "Простой интерфейс": the third step of the first start and the switch in the settings:
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check34Kt -PshotsOut=<folder> [-PshotsArgs=x,y;x,y]
 * The extra argument holds the points to click (scene pixels) before each welcome shot.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/check34" }).apply { mkdirs() }
    val clicks = args.getOrNull(1).orEmpty().split(';').filter { it.isNotBlank() }
        .map { p -> p.split(',').let { Offset(it[0].toFloat(), it[1].toFloat()) } }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)

    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            state.changeLanguage(Lang.RU)
            state.closeWhatsNew()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            val scene = ImageComposeScene(2560, 1600, Density(2f)) {
                QsoTheme(false, state.uiScale) { key(state.language) { App(state, files) } }
            }
            val t0 = System.nanoTime()
            fun frame() = scene.render(System.nanoTime() - t0)
            suspend fun shot(name: String, waitMs: Long = 1500) {
                repeat((waitMs / 250).toInt()) { frame(); delay(250) }
                File(out, "$name.png").writeBytes(frame().encodeToData(EncodedImageFormat.PNG)!!.bytes)
                println(name)
            }
            suspend fun click(p: Offset) {
                scene.sendPointerEvent(PointerEventType.Move, p)
                scene.sendPointerEvent(PointerEventType.Press, p)
                scene.sendPointerEvent(PointerEventType.Release, p)
                repeat(4) { frame(); delay(250) }
            }
            repeat(6) { frame(); delay(250) }
            state.updateSettings(state.settings.copy(myCall = "UA3DEMO"))
            shot("w1")
            clicks.forEachIndexed { i, p -> click(p); shot("w${i + 2}") }
            state.finishWelcome()
            state.openDashboard()
            shot("d1-first-steps-empty-log")
            state.openSettings()
            state.settingsFocus = "Интерфейс"
            shot("s1-interface-full")
            state.changeSimpleUi(true)
            repeat(6) { frame(); delay(250) }
            state.settingsScroll.scrollTo((state.settingsScroll.value - 1500).coerceAtLeast(0))
            shot("s2-interface-simple")
        }
    }
    kotlin.system.exitProcess(0)
}
