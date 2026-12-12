package ru.r3xed.qsolog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.data.UiScale
import ru.r3xed.qsolog.ui.EditPane
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/**
 * The blank of the table mode (3.5, replacement files 12.12.2026): pictures at several sizes and the keys and clicks on it:
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.CheckBlankKt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/checkblank" }).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    // A photo kept with a saved contact: its place beside the station's fields (the program's icon stands in for it).
    QsoDb(File(data, "qsolog.db")).all().filter { it.call == "R9DEMO" }.forEach { q ->
        ru.r3xed.qsolog.data.QsoPhotos(File(data, "photos")).save(q.uid, File("../docs/icon.png").readBytes())
    }
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            state.changeLanguage(Lang.RU)
            state.closeWhatsNew()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            var dark by mutableStateOf(false)
            class Win(w: Int, h: Int, own: Boolean = false) {
                val scene = ImageComposeScene(w, h, Density(1f)) {
                    QsoTheme(dark, state.uiScale, contrast = state.highContrast) {
                        key(state.language) {
                            if (own) Surface(color = MaterialTheme.colorScheme.background) { key(state.editSession) { EditPane(state, blank = true) } } else App(state, files)
                        }
                    }
                }
                val t = System.nanoTime()
                fun frame() = scene.render(System.nanoTime() - t)
                suspend fun wait(n: Int = 5) = repeat(n) { frame(); delay(120) }
                suspend fun press(k: Key, code: Int = 0) {
                    scene.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown, code)); scene.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp, code)); wait(2)
                }
                suspend fun click(x: Float, y: Float) {
                    scene.sendPointerEvent(PointerEventType.Move, Offset(x, y)); wait(1)
                    scene.sendPointerEvent(PointerEventType.Press, Offset(x, y)); wait(1)
                    scene.sendPointerEvent(PointerEventType.Release, Offset(x, y)); wait(3)
                }
                fun save(name: String) { File(out, "$name.png").writeBytes(frame().encodeToData(EncodedImageFormat.PNG)!!.bytes); println(name) }
            }
            suspend fun shot(name: String, w: Int = 1440, h: Int = 900, own: Boolean = false) = Win(w, h, own).run { wait(9); save(name); scene.close() }

            if (!state.tableMode) state.toggleTableMode()
            check(state.blankCard)
            for (i in 1..40) { state.newQso(); state.setCall("R${i % 10}A${'A' + i % 26}DEMO"); state.saveAndNext()?.let { error("not saved: $it") } }
            state.closeEditor(); shot("table")
            // A made-up radio: the S-meter's scale beside its figures.
            val radio = fakeRigctld()
            state.changeCat(state.catConfig.copy(enabled = true, rig = ru.r3xed.qsolog.cat.Rigs.RIGCTLD, link = ru.r3xed.qsolog.cat.CatLinkType.NETWORK, host = "127.0.0.1", port = radio.localPort))
            state.newQso(); delay(1500)
            for ((w, h) in listOf(1440 to 900, 1024 to 700, 720 to 480)) shot("rig-$w", w, h)
            rigStrength = 30; delay(1500); shot("rig-strong", 1440, 900)
            state.toggleCompactCard(); shot("rig-ordinary", 1280, 800); state.toggleCompactCard()
            state.closeEditor(); state.changeCat(state.catConfig.copy(enabled = false)); radio.close()
            val known = state.allQsos.maxByOrNull { q -> state.allQsos.count { it.call == q.call } + (if (q.locator.isNotBlank()) 10 else 0) }!!
            state.newQso(); shot("new-empty")
            state.setCall("JA1"); shot("new-prefix")
            state.setCall(known.call); state.setFreq("14.074")
            state.update(state.form.copy(name = known.name, qth = known.qth, country = known.country, locator = known.locator.ifBlank { "MO06hu" }))
            for ((w, h) in listOf(1440 to 900, 1280 to 720, 1024 to 700, 900 to 700, 720 to 480)) shot("new-$w", w, h)
            for ((w, h) in listOf(1240 to 520, 1000 to 560, 720 to 600)) shot("own-$w", w, h, own = true)
            dark = true; shot("new-dark"); dark = false
            state.changeHighContrast(true); shot("new-contrast"); state.changeHighContrast(false)
            state.changeLanguage(Lang.EN); shot("new-en", 1280, 720); state.changeLanguage(Lang.RU)
            for (s in listOf(150, 70, 50)) { state.changeUiScale(UiScale.of(s)); shot("new-scale$s") }
            state.changeUiScale(UiScale.of(100))
            state.changeCw(state.cwConfig.copy(enabled = true)); state.setMode("CW"); shot("new-cw", 1280, 720)
            state.changeCw(state.cwConfig.copy(enabled = false)); state.setMode("SSB")
            state.closeEditor()
            state.edit(known); shot("saved"); shot("saved-1024", 1024, 700); state.closeEditor()
            state.toggleCompactCard(); state.newQso(); shot("ordinary", 1280, 720); state.closeEditor(); state.toggleCompactCard()

            // The keys on the blank: Space round the fields, what is typed goes where the cursor is, Enter logs.
            val win = Win(1440, 900)
            state.newQso(); win.wait(8)
            suspend fun type(s: String) = s.forEach { c ->
                win.scene.sendKeyEvent(KeyEvent(Key(c.code.toLong()), KeyEventType.KeyDown, c.code))
                win.scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, c.code)); win.wait(1)
            }
            println("cursor in the card: ${state.cardHasFocus}")
            state.setCall("DL5DEMO"); win.wait(2)
            win.press(Key.Spacebar, ' '.code)
            win.save("keys-rst-sent")
            win.press(Key.Spacebar, ' '.code)
            win.save("keys-rst-rcvd")
            val before = state.allQsos.size
            // A click on a row of the table while something is typed: nothing is lost.
            win.click(600f, 700f)
            println("row click with typed data keeps the card: " + (state.form.isNew && state.form.call == "DL5DEMO"))
            win.press(Key.F2); win.press(Key.Enter, 10); win.wait(8)
            println("Enter logged: ${state.allQsos.size - before}, next card empty: ${state.form.isNew && state.form.call.isEmpty()}")
            win.save("after-enter")
            // Nothing typed: the click opens the row's contact, its row stays in sight.
            win.click(600f, 840f); win.wait(8)
            println("row click on an empty card opens: ${state.form.call} (new: ${state.form.isNew})"); win.save("row-opened")
            state.closeEditor(); win.wait(3); win.save("closed")
            win.scene.close()
        }
    }
    kotlin.system.exitProcess(0)
}
