package ru.r3xed.qsolog.remote

import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.cat.RigState
import java.io.File

/** A made-up remote station for trying the phone: plays 12 kHz WAV files, one per FT8 slot, and takes its commands. */
fun main(a: Array<String>) {
    val wavs = a.map { f -> File(f).readBytes().let { b -> Pcm.toMono(b.copyOfRange(44, b.size), b.size - 44, 1) } }
    var rig = RigState(14_074_000, "USB", 42)
    val s = RemoteServer(Remote.DEFAULT_PORT, { "TEST2345" }, "UA3DEMO", { rig.copy(sDb = 30 + (System.currentTimeMillis() / 400 % 14).toInt()) }, { c ->
        println(c)
        rig = when (c) { is CatCommand.Freq -> rig.copy(freqHz = c.hz); is CatCommand.Mode -> rig.copy(radioMode = c.mode.name); else -> rig }
    }, ::println, { println("${java.time.LocalTime.now()} $it") })
    s.start()
    var next = System.currentTimeMillis()
    while (true) {
        val slot = next / 15_000; val at = ((next % 15_000) * 12).toInt()
        val w = wavs[(slot % wavs.size).toInt()]
        s.sound(FloatArray(Remote.FRAME) { w.getOrElse(at + it) { 0f } })
        next += 20
        Thread.sleep(maxOf(0, next - System.currentTimeMillis()))
    }
}
