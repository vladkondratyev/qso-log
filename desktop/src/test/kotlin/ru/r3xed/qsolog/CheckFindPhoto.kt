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
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** 3.8: «Найти фото» in an old contact's card, with no callbook account; the photo found on this device. */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.closeWhatsNew()
            if (state.tableMode) state.toggleTableMode()
            val scene = ImageComposeScene(2048, 1400, Density(2f)) { QsoTheme(false) { key(state.language) { App(state, Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })) } } }
            val t0 = System.nanoTime()
            suspend fun shot(n: String) { repeat(15) { scene.render(System.nanoTime() - t0); delay(100) }; File(out, "$n.png").writeBytes(scene.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
            delay(800)
            val old = state.allQsos.first { it.call == "R6DEMO" }
            state.edit(old); shot("1-old-card")
            state.fetchSavedPhoto(old.id, old.call); delay(800); shot("2-no-account")
            ru.r3xed.qsolog.data.QsoPhotos(File(File(data, "photos"), "history")).save("R6DEMO", File("../docs/icon.png").readBytes())
            state.fetchSavedPhoto(old.id, old.call); delay(800)
            println("photo: '${state.savedPhoto(old.id)}'"); check(state.savedPhoto(old.id).isNotBlank())
            shot("3-found")
        }
    }
    kotlin.system.exitProcess(0)
}
