package ru.r3xed.qsolog

import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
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

/** The sound input of the remote station: the list, the jacks warning, a line input in use; args: folder, then clicks "x,y" one after another. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toString())
    System.setProperty("qsolog.addresses", "192.168.1.20")
    System.setProperty("qsolog.demo", "1")
    runBlocking {
        withContext(Dispatchers.Main) {
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            for (lang in listOf(Lang.RU, Lang.EN)) {
                val s = AppState(); s.changeLanguage(lang); s.updateSettings(s.settings.copy(myCall = "UA3DEMO", myLocator = "KO85ts")); s.finishWelcome(); s.closeWhatsNew()
                s.remote.changeDevice(SoundSource("", SoundKind.OTHER)); s.remote.toggle(true); delay(500)
                s.pane = Pane.Settings; s.openSettingsBlock(SettingsIndex.ALL.first { it.block == "Удалённая станция" })
                val scene = ImageComposeScene(2560, 1600, Density(2f)) { QsoTheme(false, s.uiScale) { key(s.language) { App(s, files) } } }
                val t = System.nanoTime()
                suspend fun wait(ms: Int) = repeat(ms / 100) { scene.render(System.nanoTime() - t); delay(100) }
                fun save(n: String) { File(out, "$n-$lang.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes); println("$n-$lang device='${s.remote.device}' error='${s.remote.soundError}'") }
                wait(2500); save("0")
                args.drop(1).forEachIndexed { i, a ->
                    val (x, y) = a.split(',').map { it.toFloat() }
                    for (e in listOf(PointerEventType.Move, PointerEventType.Press, PointerEventType.Release)) scene.sendPointerEvent(e, Offset(x, y))
                    wait(1200); save("${i + 1}")
                }
                scene.close(); s.remote.toggle(false)
            }
        }
    }
    kotlin.system.exitProcess(0)
}
