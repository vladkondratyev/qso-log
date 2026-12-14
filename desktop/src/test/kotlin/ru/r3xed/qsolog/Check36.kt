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
 * The new screens of 3.6 at 2x: ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check36Kt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    System.setProperty("qsolog.addresses", "192.168.1.20")
    System.setProperty("qsolog.demo", "1")
    runBlocking {
        withContext(Dispatchers.Main) {
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            suspend fun shot(state: AppState, name: String, w: Int = 1280, h: Int = 800, waitMs: Int = 1500, clicks: List<Offset> = emptyList()) {
                val scene = ImageComposeScene(w * 2, h * 2, Density(2f)) { QsoTheme(false, state.uiScale) { key(state.language) { App(state, files) } } }
                val t = System.nanoTime()
                suspend fun wait(ms: Int) = repeat(ms / 120) { scene.render(System.nanoTime() - t); delay(120) }
                wait(waitMs)
                for (c in clicks) {
                    scene.sendPointerEvent(PointerEventType.Move, c); scene.sendPointerEvent(PointerEventType.Press, c); scene.sendPointerEvent(PointerEventType.Release, c); wait(900)
                }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes); println(name); scene.close()
            }
            AppState().also { s -> s.changeLanguage(Lang.RU); s.updateSettings(s.settings.copy(myCall = "UA3DEMO", myLocator = "KO85ts")); s.finishWelcome(); s.closeWhatsNew(); println("first start, table: ${s.tableMode}"); shot(s, "empty") }
            seed(data)
            val db = QsoDb(File(data, "qsolog.db"))
            // Districts of made-up stations, for the RDA page.
            val rda = listOf("SV-13", "MO-69", "RO-12", "PK-26", "SV-40", "MO-42", "KO-15", "LO-21")
            db.all().filter { it.call.startsWith("R") || it.call.startsWith("U") }.forEachIndexed { i, q ->
                db.save(q.copy(timeUtc = maxOf(q.timeUtc, 1_769_000_000_000L + i * 3_600_000L), qslRcvd = i % 3 == 0, adif = q.adif + ("CNTY" to rda[i % rda.size])))
            }
            db.all().filter { it.call == "R9DEMO" }.forEach { q -> ru.r3xed.qsolog.data.QsoPhotos(File(data, "photos")).save(q.uid, File("../docs/icon.png").readBytes()) }
            val state = AppState(); state.closeWhatsNew(); delay(800)
            state.openAwards(); shot(state, "awards", clicks = args.getOrNull(1)?.split(',')?.let { listOf(Offset(it[0].toFloat(), it[1].toFloat())) } ?: emptyList())
            state.pane = Pane.Empty
            val radio = fakeRigctld()
            state.changeCat(state.catConfig.copy(enabled = true, rig = ru.r3xed.qsolog.cat.Rigs.RIGCTLD, link = ru.r3xed.qsolog.cat.CatLinkType.NETWORK, host = "127.0.0.1", port = radio.localPort))
            state.newQso(); delay(1500); state.setCall("R9DEMO"); state.setAdif("SUBMODE", "USB"); shot(state, "card", 1440, 900, 5000); state.closeEditor()
            state.remote.changeDevice(SoundSource("USB Audio CODEC", SoundKind.USB)); state.remote.toggle(true); delay(800)
            state.pane = Pane.Settings; state.openSettingsBlock(SettingsIndex.ALL.first { it.block == "Удалённая станция" }); shot(state, "remote", waitMs = 2500)
            state.remote.toggle(false)
            state.pane = Pane.Empty; state.showWhatsNew = true; shot(state, "whats-new")
        }
    }
    kotlin.system.exitProcess(0)
}
