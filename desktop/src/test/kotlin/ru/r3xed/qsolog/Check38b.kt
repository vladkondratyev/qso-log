package ru.r3xed.qsolog

import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.menu.MapChips
import ru.r3xed.qsolog.menu.MenuFn
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** 3.8: the map's buttons, the sources, «Возможности», a large ADIF. -PshotsMain=ru.r3xed.qsolog.Check38bKt -PshotsOut=<folder> -PshotsArgs=<adi> */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    MenuFn.onComputer = true
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.closeWhatsNew()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            val big = ImageComposeScene(2048, 1400, Density(2f)) { QsoTheme(false) { key(state.language) { App(state, files) } } }
            val t0 = System.nanoTime()
            suspend fun shot(name: String, wait: Int = 1000) {
                repeat(wait / 100) { big.render(System.nanoTime() - t0); delay(100) }
                File(out, "$name.png").writeBytes(big.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            state.offerAnswered()
            state.runFn(MenuFn.FEATURES); shot("features"); state.showFeatures = false
            state.changeMapGreyLine(true)
            state.changeMapChips(listOf("muf", MapChips.CONTACTS, "heard"))
            check(!state.mapGreyLine && !state.mapSpots && state.mapFilter.on)
            state.openMap(); shot("map", 2000)
            state.openPropagation(); shot("propagation", 4000)
            args.getOrNull(1)?.let { f ->
                val t = System.currentTimeMillis()
                state.importAdif(File(f).readBytes(), charset("windows-1251"))
                while (state.allQsos.size < 60000 && System.currentTimeMillis() - t < 60_000) delay(200)
                println("imported ${state.allQsos.size} in ${System.currentTimeMillis() - t} ms")
                check(state.allQsos.size == 60000)
                state.newQso(); state.setCall(state.allQsos.first().call); shot("card", 2000)
                val h = ImageComposeScene(1200, 1200, Density(2f)) { QsoTheme(false) { ru.r3xed.qsolog.ui.CallHistoryDialog(state.form.call, state.history) {} } }
                repeat(10) { h.render(System.nanoTime() - t0); delay(60) }
                File(out, "history.png").writeBytes(h.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }
    kotlin.system.exitProcess(0)
}
