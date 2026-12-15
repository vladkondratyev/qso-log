package ru.r3xed.qsolog

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import ru.r3xed.qsolog.cat.CatLinkType
import ru.r3xed.qsolog.cat.Rigs
import ru.r3xed.qsolog.data.CustomTheme
import ru.r3xed.qsolog.ui.AnalogSMeter
import ru.r3xed.qsolog.ui.CustomThemeEditor
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.file.Files

/** A WSJT-X datagram: a heartbeat, or the Status with the dial and the mode. */
private fun wsjtx(type: Int, dial: Long = 0, mode: String = ""): ByteArray = ByteArrayOutputStream().also { b ->
    DataOutputStream(b).run {
        fun s(v: String) { writeInt(v.length); writeBytes(v) }
        writeInt(0xADBCCBDA.toInt()); writeInt(2); writeInt(type); s("SDR")
        if (type == 0) { writeInt(3); s("1.0") } else { writeLong(dial); s(mode); s(""); s("-10"); s(mode); writeBoolean(false); writeBoolean(false) }
    }
}.toByteArray()

/**
 * 3.6.1: the card's mode after FT8 in an outside program, with the whole app state, a radio (rigctld) and WSJT-X datagrams;
 * then the S-meter colours of the user's theme at 2x. ./gradlew :desktop:screenshots -PshotsMain=ru.r3xed.qsolog.Check361Kt -PshotsOut=<folder>
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    System.setProperty("qsolog.data", Files.createTempDirectory("qsolog-check").toFile().absolutePath)
    System.setProperty("qsolog.demo", "1")
    var failed = false
    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState(); state.changeLanguage(Lang.RU); state.finishWelcome(); state.closeWhatsNew()
            val port = DatagramSocket(0).use { it.localPort }
            val udp = DatagramSocket()
            fun say(b: ByteArray) = udp.send(DatagramPacket(b, b.size, InetAddress.getLoopbackAddress(), port))
            state.changeDigi(state.digiConfig.copy(enabled = true, port = port))
            rigFreq = 14_074_000; rigMode = "USB"
            state.changeCat(state.catConfig.copy(enabled = true, rig = Rigs.RIGCTLD, link = CatLinkType.NETWORK, host = "127.0.0.1", port = fakeRigctld().localPort))
            delay(2500)
            suspend fun card(what: String, want: String) {
                state.newQso(); delay(900)
                val ok = state.form.mode == want
                if (!ok) failed = true
                println("${if (ok) "OK  " else "FAIL"} $what: radio ${state.catRig?.radioMode} ${state.catRig?.freqHz}, card ${state.form.mode} ${state.form.freq}")
                state.closeEditor()
            }
            say(wsjtx(0)); say(wsjtx(1, 14_074_000, "FT8")); delay(500)
            card("FT8 at work, the radio in plain USB", "FT8")
            rigFreq = 14_200_000; delay(800); say(wsjtx(0)); delay(300)
            card("the radio on the phone part, heartbeats go on", "SSB")
            rigFreq = 14_074_000; rigMode = "PKTUSB"; delay(800); say(wsjtx(1, 14_074_000, "FT8")); delay(300)
            card("back in FT8", "FT8")
            rigMode = "USB"; delay(800); say(wsjtx(0)); delay(300)
            card("the radio's mode switched to USB on the same frequency", "SSB")

            suspend fun shot(name: String, w: Int, h: Int, t: CustomTheme) {
                val scene = ImageComposeScene(w * 2, h * 2, Density(2f)) {
                    QsoTheme(t.dark, custom = t) { Surface { androidx.compose.foundation.layout.Box(Modifier.padding(16.dp)) { CustomThemeEditor(t, {}, analog = { AnalogSMeter(ru.r3xed.qsolog.cat.RigState(sDb = 74)) }) } } }
                }
                val t0 = System.nanoTime()
                repeat(14) { scene.render(System.nanoTime() - t0); delay(80) }
                File(out, "$name.png").writeBytes(scene.render(System.nanoTime() - t0).encodeToData(EncodedImageFormat.PNG)!!.bytes); scene.close()
            }
            shot("theme-light", 460, 760, CustomTheme.base(false))
            shot("theme-dark-own", 460, 760, CustomTheme.base(true).with(CustomTheme.Role.METER_LOW, 0xFF1E88E5).with(CustomTheme.Role.METER_HIGH, 0xFFFFC400)
                .with(CustomTheme.Role.METER_NEEDLE, 0xFFFF6D00).with(CustomTheme.Role.METER_FACE, 0xFF14202B).with(CustomTheme.Role.METER_INK, 0xFFE8EEF4))
        }
    }
    kotlin.system.exitProcess(if (failed) 1 else 0)
}
