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

/** 3.8.2: the card in a small window with a callsign typed. -PshotsMain=ru.r3xed.qsolog.Check382Kt -PshotsOut=<folder> */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    var failed = 0
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.closeWhatsNew(); state.offerAnswered(); if (state.tableMode) state.toggleTableMode()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            suspend fun shot(name: String, w: Int, h: Int = 700, scale: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
                val s = ImageComposeScene(w, h, Density(scale)) { QsoTheme(false) { key(state.language) { content() } } }
                try {
                    val t0 = System.nanoTime()
                    repeat(4) { s.render(System.nanoTime() - t0); delay(40) }
                    File(out, "$name.png").writeBytes(s.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                } catch (e: IllegalArgumentException) {
                    failed++; println("FAIL $name: ${e.message}")
                } finally { runCatching { s.close() } }
            }
            // The card and the contest card in every window width, at 100 and 150 %, with a usual and a wide log.
            for (contest in listOf(false, true)) for (scale in listOf(1f, 1.5f)) for (pane in listOf(LOG_PANE_MIN, 460, LOG_PANE_MAX)) for (w in listOf(720, 800, 1000, 1280)) {
                state.changeContestMode(contest)
                state.changeLogPaneWidth(pane, keep = false)
                state.newQso(); state.setCall("R1DEMO")
                shot("${if (contest) "contest" else "card"}-$scale-$pane-$w", w, scale = scale) { App(state, files) }
            }
            state.changeContestMode(false)
            // One's own photo: found by the callsign for a new contact, by the contact for a saved one; a large one is made smaller.
            val big = File(out, "big.png")
            javax.imageio.ImageIO.write(java.awt.image.BufferedImage(4000, 3000, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", big)
            val bytes = ru.r3xed.qsolog.ui.ownPhotoBytes(big)!!
            val img = org.jetbrains.skia.Image.makeFromEncoded(bytes)
            check(img.width == 1600 && img.height == 1200) { "${img.width}x${img.height}" }
            check(ru.r3xed.qsolog.ui.ownPhotoBytes(File(out, "text.jpg").apply { writeText("not a picture") }) == null)
            state.newQso(); state.setCall("R1DEMO"); state.setFreq("14.2")
            check(state.trySave() == null); delay(500)
            val q = state.allQsos.first { it.call == "R1DEMO" }
            state.edit(q); state.changeLogPaneWidth(460, keep = false); shot("photo-none", 1280) { App(state, files) }
            state.ownPhoto(q.id, q.call) { bytes }; delay(500)
            check(state.savedPhoto(q.id).isNotBlank()); shot("photo-own", 1280) { App(state, files) }
            state.closeEditor(); state.toggleTableMode(); state.newQso(); state.setCall("R2DEMO"); shot("photo-table", 1280) { App(state, files) }
            state.ownPhoto(0, "R2DEMO") { bytes }; delay(500); check(state.historyPhoto("R2DEMO").isNotBlank())
            // The volume in the CAT panel, on a rigctld of a few lines.
            var af = "0.300000"
            val srv = java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress())
            Thread {
                while (true) {
                    val c = srv.accept()
                    Thread {
                        val w = c.getOutputStream()
                        runCatching {
                            c.getInputStream().bufferedReader().forEachLine { l ->
                                val a = when {
                                    l == "f" -> "14025000\n"; l == "m" -> "CW\n500\n"; l == "t" -> "0\n"; l == "l STRENGTH" -> "-6\n"; l == "l AF" -> "$af\n"
                                    l.startsWith("L AF ") -> { af = l.substring(5); "RPRT 0\n" }
                                    else -> "RPRT -11\n"
                                }
                                w.write(a.toByteArray()); w.flush()
                            }
                        }
                    }.apply { isDaemon = true; start() }
                }
            }.apply { isDaemon = true; start() }
            state.closeEditor()
            state.changeCat(ru.r3xed.qsolog.cat.CatConfig(enabled = true, rig = ru.r3xed.qsolog.cat.Rigs.RIGCTLD, link = ru.r3xed.qsolog.cat.CatLinkType.NETWORK, port = srv.localPort))
            delay(3000)
            check(state.catRig?.afPct == 30) { "volume ${state.catRig}" }
            state.showRigPanel = true; shot("rig-volume", 1000, 900) { App(state, files) }; state.showRigPanel = false
            state.rigVolume(65); delay(1500)
            check(state.catRig?.afPct == 65 && af == "0.65") { "set: $af, ${state.catRig}" }
            println("volume ok")
            state.openContests(); shot("contests", 1000) { App(state, files) }
        }
    }
    println("failed: $failed")
    kotlin.system.exitProcess(if (failed == 0) 0 else 1)
}
