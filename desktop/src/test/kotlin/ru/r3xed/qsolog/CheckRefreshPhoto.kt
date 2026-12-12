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

/**
 * The photo's place in the table mode's card: found by itself on this device, "Обновить фото", nothing found.
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.CheckRefreshPhotoKt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    System.setProperty("qsolog.demo", "1")
    runBlocking {
        withContext(Dispatchers.Main) {
            AppState().also { s -> s.changeLanguage(Lang.RU); s.updateSettings(s.settings.copy(myCall = "UA3DEMO", myLocator = "KO85ts")); s.finishWelcome(); s.closeWhatsNew() }
            seed(data)
            val photos = ru.r3xed.qsolog.data.QsoPhotos(File(data, "photos"))
            val all = QsoDb(File(data, "qsolog.db")).all()
            photos.save(all.first { it.call == "R9DEMO" }.uid, File("../docs/icon.png").readBytes())
            val state = AppState(); state.closeWhatsNew(); delay(800)
            suspend fun shot(name: String, waitMs: Int = 3000) {
                val scene = ImageComposeScene(1440 * 2, 800 * 2, Density(2f)) { QsoTheme(false, state.uiScale) { key(state.language) { App(state, Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })) } } }
                val t = System.nanoTime()
                repeat(waitMs / 120) { scene.render(System.nanoTime() - t); delay(120) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes); scene.close()
                println("$name: note=${state.photoNote} photo=${state.historyPhoto(state.form.call).isNotBlank()}")
            }
            // The station has a photo with another contact: found without asking.
            state.newQso(); state.setCall("R9DEMO"); shot("found")
            check(state.historyPhoto("R9DEMO").isNotBlank())
            val other = all.first { it.call != "R9DEMO" }.call
            state.newQso(); state.setCall(other); shot("button")
            check(state.photoNote == null)
            // No callbook account here: the place says the photo was not received, and can ask again.
            state.refreshPhoto(0, other); delay(500); shot("again")
            check(state.photoNote?.first == other && !state.photoLoading)
            state.setAdif("NOTES", " "); state.setAdif("NOTES", "x"); shot("notes")
        }
    }
    kotlin.system.exitProcess(0)
}
