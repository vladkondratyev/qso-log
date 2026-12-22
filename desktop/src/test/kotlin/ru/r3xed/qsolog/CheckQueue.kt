package ru.r3xed.qsolog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

/** 3.8: the callsign queue, in the ordinary card, with "＋ Следующая" and in the contest card. */
fun main(args: Array<String>) {
    val data = Files.createTempDirectory("qsolog-check").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    seed(data)
    runBlocking {
        withContext(Dispatchers.Main) {
            val s = AppState(); s.changeLanguage(Lang.RU); s.closeWhatsNew(); delay(600)
            s.newQso(); s.setCallField("r1demo, r2demo r3demo")
            println("card: ${s.form.call} | field: ${s.callField}"); check(s.form.call == "R1DEMO" && s.callField == "R1DEMO, R2DEMO R3DEMO")
            s.setMode("CW"); s.trySave()?.let { error(it) }; delay(500)
            println("next: ${s.pane} ${s.form.call} | ${s.callField} mode=${s.form.mode}"); check(s.pane == Pane.Edit && s.form.isNew && s.callField == "R2DEMO, R3DEMO" && s.form.mode == "CW")
            s.saveAndNext()?.let { error(it) }; delay(500)
            println("andNext: ${s.form.call} | ${s.callField}"); check(s.form.call == "R3DEMO" && s.callField == "R3DEMO")
            s.trySave(); delay(500)
            println("end: ${s.pane} '${s.callField}'"); check(s.callField.isBlank() || s.pane != Pane.Edit)
            s.edit(s.allQsos.first { it.call == "R6DEMO" }); s.setCallField("R6DEMO, R7DEMO"); s.trySave(); delay(500)
            println("edited: ${s.pane} '${s.callField}'"); check(s.pane != Pane.Edit || !s.form.isNew)
            s.changeContestMode(true); s.addQso(); s.setCallField("ur5demo,ok1demo"); s.setAdif(ru.r3xed.qsolog.data.ContestMode.RCVD, "017")
            s.contestSaveAndNext()?.let { error(it) }; delay(500)
            println("contest: ${s.pane} ${s.form.call} | ${s.callField}"); check(s.pane == Pane.Contest && s.form.call == "OK1DEMO")
            println("log: " + s.allQsos.take(4).map { it.call })
        }
    }
    kotlin.system.exitProcess(0)
}
