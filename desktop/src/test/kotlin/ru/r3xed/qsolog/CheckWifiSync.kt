package ru.r3xed.qsolog

import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.data.LanSync
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.lan.LanPairing
import ru.r3xed.qsolog.lan.WifiSync
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** The Wi-Fi sync's window through its whole life, with a second device on this computer: the question, the code, the exchange, many deletions. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.addresses", "127.0.0.1")
    System.setProperty("qsolog.demo", "1")
    runBlocking {
        withContext(Dispatchers.Main) {
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            for (lang in listOf(Lang.RU, Lang.EN)) {
                System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toString())
                val s = AppState(); s.changeLanguage(lang); s.updateSettings(s.settings.copy(myCall = "UA3DEMO", myLocator = "KO85ts")); s.finishWelcome(); s.closeWhatsNew()
                val dir = Files.createTempDirectory("qsolog-phone").toFile()
                val db = QsoDb(File(dir, "log.db"))
                val now = System.currentTimeMillis()
                repeat(40) { i -> db.save(Qso(call = "R${i % 10}DEMO", timeUtc = now - i * 600_000L, band = "20m", mode = "CW", updatedAt = now)) }
                val phone = WifiSync(File(dir, "sync.json"), db, tr("Телефон") + " · Pixel 7")
                phone.setPort(17373); s.wifi.setPort(if (lang == Lang.RU) 27373 else 27374)
                phone.start(); phone.window(true)
                val scene = ImageComposeScene(1500, 2300, Density(1.25f)) { QsoTheme(false, s.uiScale) { key(s.language) { App(s, files) } } }
                val t = System.nanoTime()
                suspend fun wait(ms: Int) = repeat(ms / 50) { scene.render(System.nanoTime() - t); delay(50) }
                suspend fun until(ok: () -> Boolean) { var n = 0; while (!ok()) { wait(100); if (++n > 200) error("no: ${s.wifiState} / ${phone.state}") } }
                fun save(n: String) { File(out, "$n-$lang.png").writeBytes(scene.render(System.nanoTime() - t).encodeToData(EncodedImageFormat.PNG)!!.bytes); println("$n-$lang") }
                wait(1000)
                s.showLanSync = true; until { s.wifiState.net != null }; wait(600); save("1-question")
                s.wifi.allowNet(true); phone.allowNet(true); s.wifi.waitForDevice(); until { s.wifiState.open }; wait(600); save("2-address")
                phone.pairWith("127.0.0.1:${s.wifiState.port}"); until { s.wifiState.pairing is LanPairing.Compare }; wait(600); save("3-code")
                println("codes equal: " + ((s.wifiState.pairing as LanPairing.Compare).code == (phone.state.pairing as LanPairing.Compare).code))
                s.wifi.answerPairing(LanSync.Access()); phone.answerPairing(LanSync.Access()); until { s.wifiState.pairing is LanPairing.Done }; wait(600); save("4-done")
                until { s.allQsos.size == 40 }
                s.wifi.setAuto(true); s.wifi.cancelPairing(); wait(800); save("5-devices")
                db.deleteMany(db.all().take(25).map { it.id }); phone.syncNow(); until { s.wifiState.held.isNotEmpty() }; wait(800); save("6-deletions")
                println("log here: ${s.allQsos.size}")
                s.wifi.answerHeld(s.wifiState.held.keys.single(), delete = false); until { db.all().size == 40 }; println("kept, back on the phone: ${db.all().size}")
                println("backups: " + s.backupDir.list()?.toList())
                phone.stop(); s.wifi.stop(); scene.close()
            }
        }
    }
    kotlin.system.exitProcess(0)
}
