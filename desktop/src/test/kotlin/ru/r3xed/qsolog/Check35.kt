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
import ru.r3xed.qsolog.data.UiScale
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/**
 * After 3.4 (12.12.2026): the logo over the table and the margins of its rows:
 * ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check35Kt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "build/check35" }).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            state.changeLanguage(Lang.RU)
            state.closeWhatsNew()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            suspend fun shot(name: String, w: Int = 1440, h: Int = 600) {
                val scene = ImageComposeScene(w, h, Density(1f)) {
                    QsoTheme(false, state.uiScale) { key(state.language) { App(state, files) } }
                }
                val t = System.nanoTime()
                repeat(6) { scene.render(System.nanoTime() - t); delay(200) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                scene.close()
                println(name)
            }
            for (i in 1..40) {
                state.newQso()
                state.setCall("R${i % 10}A${'A' + i % 26}DEMO")
                state.saveAndNext()?.let { error("not saved: $it") }
            }
            state.closeEditor()
            if (!state.tableMode) state.toggleTableMode()
            check(state.tableGap == 15)
            shot("table-default")
            state.changeTableGap(0); shot("table-0")
            state.changeTableGap(50); shot("table-50")
            check(AppState().tableGap == 50) { "the margin is not kept" }
            state.changeTableGap(15)
            for (w in listOf(720, 900, 1100, 1280)) shot("table-w$w", w)
            // The compact card: a new one with the station known and worked, a saved one, narrow windows; then the ordinary one.
            check(state.compactCard)
            val known = state.allQsos.maxByOrNull { q -> state.allQsos.count { it.call == q.call } + (if (q.locator.isNotBlank()) 10 else 0) }!!
            state.newQso(); shot("card-empty", 1280, 720)
            state.setCall("JA1"); shot("card-prefix", 1280, 720); state.setCall("RK0UDEMO"); shot("card-region", 1280, 720)
            state.setCall(known.call); state.setFreq("14.074")
            state.update(state.form.copy(name = known.name, qth = known.qth, country = known.country, locator = known.locator.ifBlank { "KO59CW" }))
            for ((w, h) in listOf(1280 to 720, 1440 to 900, 1024 to 700, 720 to 480)) shot("card-$w", w, h)
            state.changeLanguage(Lang.EN); shot("card-en", 1280, 720); state.changeLanguage(Lang.RU)
            state.changeUiScale(UiScale.of(150)); shot("card-scale150", 1440, 900)
            state.changeUiScale(UiScale.of(50)); shot("card-scale50", 1440, 900); state.changeUiScale(UiScale.of(100))
            state.toggleCompactCard(); shot("card-ordinary", 1280, 720); state.toggleCompactCard()
            state.closeEditor()
            state.edit(known); shot("card-saved", 1280, 720); state.closeEditor()
            state.changeLanguage(Lang.EN); shot("table-en-w900", 900); state.changeLanguage(Lang.RU)
            state.changeUiScale(UiScale.of(150)); shot("table-150")
            state.changeUiScale(UiScale.of(50)); shot("table-scale50")
            state.changeUiScale(UiScale.of(100))
            // The list and the table show the contact just saved on top while they are open, newest first.
            state.newQso(); state.setCall("JA1DEMO"); state.closeEditor()
            val scene = ImageComposeScene(1440, 700, Density(1f)) { QsoTheme(false, state.uiScale) { key(state.language) { App(state, files) } } }
            val t = System.nanoTime()
            suspend fun frames(name: String, n: Int = 8) { repeat(n) { scene.render(System.nanoTime() - t); delay(150) }; File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes); println(name) }
            frames("live-table-before")
            state.newQso(); state.setCall("JA2NEWDEMO"); state.saveAndNext(); state.closeEditor(); frames("live-table-after")
            state.toggleTableMode(); frames("live-list-before")
            state.newQso(); state.setCall("JA3NEWDEMO"); state.saveAndNext(); state.closeEditor(); frames("live-list-after")
            // Nothing happens: nothing should be drawn. The new card has its clock: once a second.
            suspend fun idle(name: String) { var n = 0; repeat(40) { delay(50); if (scene.hasInvalidations()) { n++; scene.render(System.nanoTime() - t) } }; println("$name: $n redraws in 2 s") }
            delay(5000); repeat(5) { scene.render(System.nanoTime() - t) }
            idle("idle list")
            state.pane = Pane.Dashboard; frames("dashboard"); idle("idle dashboard"); state.pane = Pane.Empty
            scene.close()
            state.openReference(); shot("reference")
            state.openSettings(); state.openSettingsBlock(SettingsIndex.ALL.first { it.block == "Интерфейс" }); shot("settings-interface", 1100, 1500)
            state.pane = Pane.Settings
            shot("settings", 1100, 4200)
        }
    }
    kotlin.system.exitProcess(0)
}
