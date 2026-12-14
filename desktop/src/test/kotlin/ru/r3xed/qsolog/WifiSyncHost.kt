package ru.r3xed.qsolog

import ru.r3xed.qsolog.data.LanSync
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.lan.LanPairing
import ru.r3xed.qsolog.lan.WifiSync
import java.io.File
import java.nio.file.Files

/** A computer for the Android emulator to pair with (there it is 10.0.2.2): says yes to one device, then prints its log for args[1] seconds. */
fun main(args: Array<String>) {
    System.setProperty("qsolog.addresses", "127.0.0.1")
    val dir = Files.createTempDirectory("qsolog-host").toFile()
    val db = QsoDb(File(dir, "log.db"))
    val now = System.currentTimeMillis()
    repeat(5) { i -> db.save(Qso(call = "R${i}DEMO", timeUtc = now - i * 600_000L, band = "20m", mode = "CW", updatedAt = now)) }
    val w = WifiSync(File(dir, "s.json"), db, "PC", onChanged = { println("CHANGED ${it.size}") })
    w.start(); w.window(true); w.setAuto(true)
    while (w.state.net == null) Thread.sleep(100)
    w.allowNet(true); w.waitForDevice()
    var said = ""
    val end = System.currentTimeMillis() + (args.getOrNull(1)?.toLong() ?: 300) * 1000
    var extra = false
    while (System.currentTimeMillis() < end) {
        val p = w.state.pairing
        if (p is LanPairing.Compare && !p.answered) { println("CODE ${p.code} ${p.name} ${p.address}"); w.answerPairing(LanSync.Access()) }
        val line = "open=${w.state.open} peers=${w.state.peers.map { it.name + " " + it.host + " " + it.lastText + " ok=" + it.ok }} log=${db.all().map { it.call }.sorted()} pairing=${p?.javaClass?.simpleName} visits=${w.state.visits.size}"
        if (line != said) { said = line; println(line) }
        if (File(args[0], "add").exists() && !extra) { extra = true; db.save(Qso(call = "RA9DEMO", timeUtc = now + 60_000, band = "40m", mode = "SSB", updatedAt = System.currentTimeMillis())); w.changed(); println("ADDED RA9DEMO") }
        Thread.sleep(300)
    }
    kotlin.system.exitProcess(0)
}
