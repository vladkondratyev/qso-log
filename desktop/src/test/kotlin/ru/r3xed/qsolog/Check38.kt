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
import ru.r3xed.qsolog.menu.MenuFn
import ru.r3xed.qsolog.menu.MenuSetupAt
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files

/** 3.8: menu setup, the buttons, the column, own marks, backups. -PshotsMain=ru.r3xed.qsolog.Check38Kt -PshotsOut=<folder> */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    MenuFn.onComputer = true
    seed(data)
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.closeWhatsNew()
            if (state.tableMode) state.toggleTableMode()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            val big = ImageComposeScene(2048, 1400, Density(2f)) { QsoTheme(false) { key(state.language) { App(state, files) } } }
            val t0 = System.nanoTime()
            fun frame() = big.render(System.nanoTime() - t0)
            suspend fun shot(name: String, wait: Int = 1000) {
                repeat(wait / 100) { frame(); delay(100) }
                File(out, "$name.png").writeBytes(frame().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            fun click(x: Float, y: Float) { for (t in listOf(PointerEventType.Move, PointerEventType.Press, PointerEventType.Release)) big.sendPointerEvent(t, Offset(x, y)); frame() }
            println("offer: " + state.menuOffer.map { it.id } + " column " + state.columnOffer)
            shot("1-offer"); state.offerAnswered()
            state.openMenuSetup(MenuSetupAt.TOP); shot("2-setup")
            state.closeMenuSetup(); state.openMenuSetup(MenuSetupAt.MISSING); shot("3-missing"); state.closeMenuSetup()
            state.changeButtons(listOf("dx", "map", "ft8", "awards", "ref:3", "backup")); shot("4-buttons")
            state.editButtons = true; shot("5-edit-buttons"); state.editButtons = false
            state.pane = Pane.Settings; shot("6-settings")
            state.pane = Pane.Empty
            rigFreq = 14_025_000; rigMode = "CW"
            state.changeCat(state.catConfig.copy(enabled = true, rig = ru.r3xed.qsolog.cat.Rigs.RIGCTLD, link = ru.r3xed.qsolog.cat.CatLinkType.NETWORK, host = "127.0.0.1", port = fakeRigctld().localPort))
            delay(1500)
            val node = fakeCluster()
            System.setProperty("qsolog.dxcluster.connect", "127.0.0.1:${node.localPort}")
            state.changeDxConfig(state.dxConfig.copy(login = "UA3DEMO"))
            state.openBandmap()
            state.openDxCluster(); shot("7-cluster", 3000); state.pane = Pane.Empty
            state.newQso(); state.setCall("R0DEMO"); repeat(10) { frame(); delay(150) }
            rigFreq = 14_025_200; repeat(10) { frame(); delay(150) }
            check(state.ownMarks.isEmpty()) { "200 Hz is the same contact" }
            rigFreq = 14_031_000; repeat(20) { frame(); delay(120) }
            run {
                val bm = ImageComposeScene(1400, 700, Density(2f)) { QsoTheme(false) { androidx.compose.material3.Surface { ru.r3xed.qsolog.ui.BandmapPane(state) } } }
                repeat(15) { bm.render(System.nanoTime() - t0); delay(100) }
                File(out, "8-own-mark.png").writeBytes(bm.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes); bm.close()
            }
            println("marks: ${state.ownMarks} call='${state.form.call}'")
            check(state.ownMarks.single().call == "R0DEMO" && state.form.call.isBlank())
            state.workSpot(state.ownMarks.single().spot); delay(800)
            println("back: $rigFreq ${state.form.call} ${state.ownMarks}")
            check(rigFreq == 14_025_000L && state.form.call == "R0DEMO" && state.ownMarks.isEmpty())
            state.setAdif(ru.r3xed.qsolog.data.ContestMode.RCVD, "017"); rigFreq = 14_040_000; delay(1500)
            check(state.form.call == "R0DEMO" && state.ownMarks.isEmpty()) { "a number received: the contact goes on" }
            state.closeEditor()
            state.backupNow(); delay(800)
            val extra = File(data, "disk").apply { mkdirs() }
            state.pickBackupFolder(extra); delay(800)
            println("extra: ${extra.list()?.toList()} problem='${state.backupProblem}' copies=${state.backupFiles().size}")
            extra.deleteRecursively(); state.backupNow(); delay(800); println("gone: '${state.backupProblem}'"); check(state.backupProblem.isNotBlank())
            val n = state.allQsos.size; state.delete(state.allQsos.first()); delay(600); state.restoreBackup(state.backupFiles().first()); delay(1200)
            println("restore: $n -> ${state.allQsos.size}"); check(n == state.allQsos.size)
            state.toggleTableMode(); state.changeTableColumns(state.tableColumns + ru.r3xed.qsolog.ui.TableColumn.UPLOAD); shot("9-table", 1500)
        }
    }
    kotlin.system.exitProcess(0)
}
