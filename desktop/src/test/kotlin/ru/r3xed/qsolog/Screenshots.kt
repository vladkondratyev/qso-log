package ru.r3xed.qsolog

import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.LatLon
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.ui.QsoTheme
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.sin

/**
 * Renders README screenshots of the desktop app with made-up data (callsigns *DEMO), without opening a window.
 * Run: ./gradlew :desktop:screenshots  →  docs/screenshots/desktop-*.png
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "docs/screenshots" }).apply { mkdirs() }
    val data = Files.createTempDirectory("qsolog-demo").toFile()
    System.setProperty("qsolog.data", data.absolutePath)
    // Not this computer's real network addresses in the WSJT-X settings.
    System.setProperty("qsolog.addresses", "192.168.1.20")
    seed(data)
    seedHistory(data)

    runBlocking {
        withContext(Dispatchers.Main) {
            val state = AppState()
            // The pictures start with the list log; the table (the default since 3.6) has its own.
            if (state.tableMode) state.toggleTableMode()
            // Russian shots first (the README is in Russian), a few English ones at the end.
            state.changeLanguage(Lang.RU)
            // "Что нового" opens on the first start of a new version: its own shot below, not over every one.
            state.closeWhatsNew()
            // 3.8 offers the «Выгрузка» column once: taken here, so the table shows where the contacts went.
            state.changeTableColumns(ru.r3xed.qsolog.ui.TableColumn.entries.filter { it in state.tableColumns || it == ru.r3xed.qsolog.ui.TableColumn.UPLOAD })
            state.offerAnswered()
            val files = Exports({}, {}, {}, {}, {}, { _, _, _, _, _ -> }, {}, { _, _ -> })
            var dark by mutableStateOf(false)
            // Sized in pixels: the default 1024×700 window at 2× (Retina) scale.
            val big = ImageComposeScene(2048, 1400, Density(2f)) { QsoTheme(dark) { key(state.language) { App(state, files) } } }
            // Frames need a clock, or animations (floating field labels, colours) never move past their first frame.
            val t0 = System.nanoTime()
            fun frame() = big.render(System.nanoTime() - t0)

            suspend fun shot(name: String, waitMs: Long = 1500) {
                // Let coroutines (database, tiles) finish and the UI settle.
                repeat((waitMs / 250).toInt()) {
                    frame()
                    delay(250)
                }
                val img = frame()
                File(out, "desktop-$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                println("desktop-$name.png")
            }

            // Mouse wheel over the right pane.
            fun scrollRight(steps: Int, step: Float = 20f) {
                big.sendPointerEvent(PointerEventType.Enter, Offset(1500f, 760f))
                big.sendPointerEvent(PointerEventType.Move, Offset(1500f, 760f))
                repeat(steps) {
                    big.sendPointerEvent(PointerEventType.Scroll, Offset(1500f, 760f), scrollDelta = Offset(0f, step))
                    frame()
                }
            }

            fun click(x: Float, y: Float) {
                big.sendPointerEvent(PointerEventType.Move, Offset(x, y))
                big.sendPointerEvent(PointerEventType.Press, Offset(x, y))
                big.sendPointerEvent(PointerEventType.Release, Offset(x, y))
                frame()
            }

            val log = { state.allQsos }
            shot("01-log")
            // "Мои станции": a portable station besides the home one; the picker under the logo and the "Станция" chip.
            val home = state.activeStationId
            state.addStation()
            state.renameStation("Выезд")
            state.updateSettings(state.settings.copy(myCall = "UA3DEMO/P", myLocator = "KO95ab", myQth = "Сергиев Посад"))
            state.switchStation(home)
            shot("35-stations", 800)
            state.changeStationFilter("UA3DEMO")
            shot("36-station-filter", 800)
            state.changeStationFilter(null)
            state.pane = Pane.Settings
            shot("37-stations-settings", 1200)
            state.pane = Pane.Empty
            state.deleteStation(state.stations.first { it.id != home }.id)

            // Esc on «Готов к записи»: the log in two-line rows.
            state.toggleCompactLog()
            shot("33-compact-log", 800)
            state.toggleCompactLog()

            // CAT: a made-up transceiver behind rigctld on this machine, 14.195 MHz USB, S8 — the new card follows it.
            val rig = fakeRigctld()
            state.changeCat(state.catConfig.copy(enabled = true, rig = ru.r3xed.qsolog.cat.Rigs.RIGCTLD, link = ru.r3xed.qsolog.cat.CatLinkType.NETWORK, host = "127.0.0.1", port = rig.localPort))
            state.restartCat()
            delay(1500)

            state.newQso(audio = "demo_new.wav") // deleted again when this unsaved card closes
            state.setCall("R9DEMO")
            shot("02-new-qso")
            state.closeEditor()

            state.edit(log().first { it.call == "R9DEMO" })
            shot("03-card", 1000)
            // The whole card fits now: the same view once the map tiles are in.
            shot("04-card-map", 6000)
            state.showKeys = true
            shot("18-keys", 500)
            state.showKeys = false
            scrollRight(12)
            shot("05-all-fields")
            // The very bottom of the card: when the contact went into ADIF, CSV and contest-report files.
            scrollRight(400)
            shot("12-export-marks")

            state.openMap()
            shot("06-map", 8000)

            state.pane = Pane.Empty
            state.sort(SortBy.CALL)
            log().filter { it.call == "4K4DEMO" || it.call == "DL1DEMO" }.forEach { state.toggleSelected(it.id) }
            shot("07-select")
            state.showSelect = true
            shot("31-select-dialog", 1000)
            state.showSelect = false
            state.clearSelection()
            state.sort(SortBy.DATE)

            state.openExport(ExportFormat.ADIF, selectedOnly = false)
            shot("13-export-dialog")
            state.closeExport()

            // The search narrowed to one station: the bands it was worked on.
            state.search("R9DEMO")
            shot("14-search-bands", 1000)
            state.search("")

            // Contest mode: the simplified card, a callsign typed, the received number waiting.
            state.changeContestMode(true)
            // A minitest from the contest book, in its third tour: the card shows the tour and the time left.
            val start = System.currentTimeMillis() / 60_000 * 60_000 - 23 * 60_000
            state.saveContest(ru.r3xed.qsolog.data.Contest(name = "Минитест DEMO", code = "MINI-DEMO", start = start, tourMinutes = 10, tourCount = 12, dupesPerTour = true))
            state.saveContest(ru.r3xed.qsolog.data.Contest(name = "Кубок DEMO", code = "CUP-DEMO", start = start + 7 * 86_400_000L, end = start + 7 * 86_400_000L + 4 * 3_600_000L))
            state.activateContest(state.contests.first().id)
            state.addQso()
            state.setCall("SP3DEMO")
            state.setAdif(ru.r3xed.qsolog.data.ContestMode.RCVD, "MO69")
            shot("15-contest", 2000)
            state.closeEditor()
            // VHF contest: the locators, R9DEMO's taken from its earlier contact.
            state.changeContestGrids(true)
            state.addQso()
            state.setContestMyLocator("LO65FR")
            state.setCall("R9DEMO")
            state.setAdif(ru.r3xed.qsolog.data.ContestMode.RCVD, "017")
            shot("30-contest-grids", 2000)
            state.closeEditor()
            state.setContestMyLocator("")
            state.changeContestGrids(false)
            state.openContests()
            shot("22-contests", 1000)
            state.changeContestMode(false)

            // 2.9.3: the whole log as a table; a new card over it, the callsign coloured as a dupe on this band.
            state.pane = Pane.Empty
            state.toggleTableMode()
            shot("38-table", 1500)
            // 2.9.6: ⌘K with the keys of the commands on the right.
            state.showPalette = true
            shot("43-palette", 1200)
            state.showPalette = false
            state.newQso()
            state.setCall("DL1DEMO")
            shot("39-table-card", 2500)
            state.closeEditor()
            state.newQso()
            state.setCall("R9DEMO")
            shot("40-table-dupe", 2500)
            state.closeEditor()
            state.toggleTableMode()

            // 2.9.1–2.9.2: awards counted from the log; band conditions seen from the station's QTH (live services).
            state.openAwards()
            shot("41-awards", 1500)
            state.openPropagation()
            shot("42-propagation", 12000)
            state.pane = Pane.Empty

            state.openDashboard()
            shot("16-dashboard", 2000)
            scrollRight(60)
            shot("17-dashboard-more", 1500)
            state.pane = Pane.Empty

            // Search history: stations looked up but not logged, one starred; the list, all on the map, one entry.
            state.changeHistoryOn(true)
            state.openHistory()
            shot("19-history", 1000)
            state.historyMap = true
            shot("20-history-map", 6000)
            state.openHistoryEntry(state.historyEntries.first { it.call == "VK2DEMO" })
            shot("21-history-entry", 6000)
            state.pane = Pane.Empty

            // DX cluster: a made-up node on this machine sends demo spots.
            val node = fakeCluster()
            System.setProperty("qsolog.dxcluster.connect", "127.0.0.1:${node.localPort}")
            state.changeDxConfig(state.dxConfig.copy(login = "UA3DEMO"))
            state.openDxCluster()
            shot("34-dx-cluster", 4000)
            state.pane = Pane.Empty
            state.stopDxCluster()
            node.close()
            state.changeDxConfig(ru.r3xed.qsolog.data.DxClusterConfig())

            state.pane = Pane.Settings
            shot("08-settings")
            // The equipment page; then its first block, CAT, unfolded.
            state.settingsPage = SettingsPage.HARDWARE
            shot("32-settings-hardware", 1000)
            click(1150f, 154f)
            big.sendPointerEvent(PointerEventType.Move, Offset(1900f, 1300f))
            shot("24-cat", 1000)
            // The WSJT-X block: fold CAT, unfold the next one; a heartbeat from a made-up WSJT-X fills the status line.
            state.changeDigi(state.digiConfig.copy(enabled = true))
            repeat(6) { frame(); delay(250) }
            fakeWsjtxHeartbeat(state.digiConfig.port)
            click(1150f, 154f)
            click(1150f, 286f)
            big.sendPointerEvent(PointerEventType.Move, Offset(1900f, 1300f))
            shot("25-wsjtx", 1500)
            click(1150f, 286f)
            state.changeDigi(state.digiConfig.copy(enabled = false))
            state.settingsPage = SettingsPage.MAIN
            // Scroll the settings column to the bottom: version and project link.
            scrollRight(700)
            shot("09-about")
            state.showWhatsNew = true
            shot("23-whats-new", 1000)
            state.closeWhatsNew()

            // The transceiver panel over a new card; then the card in CW with the telegraph messages.
            state.newQso()
            state.setCall("UA9DEMO")
            state.showRigPanel = true
            shot("27-rig-panel", 1500)
            rigTx = true
            shot("29-rig-tx", 1500)
            rigTx = false
            state.showRigPanel = false
            state.changeCw(state.cwConfig.copy(enabled = true, wpm = 26))
            state.setMode("CW")
            shot("28-cw", 2000)
            state.changeCw(state.cwConfig.copy(enabled = false))
            state.closeEditor()
            rigFreq = null
            rigMode = null

            dark = true
            state.edit(log().first { it.call == "R9DEMO" })
            shot("10-dark", 3000)

            dark = false
            state.closeEditor()
            state.changeLanguage(Lang.EN)
            shot("en-01-log")
            state.newQso(audio = "demo_new.wav")
            state.setCall("R9DEMO")
            shot("en-02-new-qso")
            state.closeEditor()
            state.pane = Pane.Settings
            shot("en-08-settings")

            // The main picture: FT8 and FT4 contacts just logged in a made-up WSJT-X, one of them open.
            state.changeLanguage(Lang.RU)
            state.pane = Pane.Empty
            state.changeDigi(state.digiConfig.copy(enabled = true))
            repeat(6) { frame(); delay(250) }
            rigOnFt8 = true
            val now = LocalDateTime.now(ZoneOffset.UTC).withSecond(15).withNano(0)
            fakeWsjtxLogged(state.digiConfig.port, "JA1DEMO", "PM95", 14_074_000, "FT8", "-15", "-19", now.minusMinutes(9))
            fakeWsjtxLogged(state.digiConfig.port, "W1DEMO", "FN42", 14_080_000, "FT4", "+03", "-01", now.minusMinutes(5))
            // Their messages go by before the last one, which stays on screen.
            repeat(48) { frame(); delay(250) }
            fakeWsjtxLogged(state.digiConfig.port, "OH2DEMO", "KP20", 14_074_000, "FT8", "-08", "-12", now)
            repeat(4) { frame(); delay(250) }
            state.edit(log().first { it.call == "OH2DEMO" })
            shot("26-wsjtx-log", 4000)
            state.changeDigi(state.digiConfig.copy(enabled = false))
            big.close()
        }
    }
    data.deleteRecursively()
    kotlin.system.exitProcess(0)
}

private val MY = LatLon(55.77, 37.62) // KO85ts, Moscow

/** WSJT-X says it is running (type 0, heartbeat) to the app's UDP port. */
private fun fakeWsjtxHeartbeat(port: Int) {
    val b = java.io.ByteArrayOutputStream()
    java.io.DataOutputStream(b).apply {
        writeInt(ru.r3xed.qsolog.digi.Wsjtx.MAGIC); writeInt(3); writeInt(0)
        listOf("WSJT-X").forEach { writeInt(it.length); writeBytes(it) }
        writeInt(3)
        listOf("2.7.0", "abc").forEach { writeInt(it.length); writeBytes(it) }
    }
    java.net.DatagramSocket().use { it.send(java.net.DatagramPacket(b.toByteArray(), b.size(), java.net.InetAddress.getLoopbackAddress(), port)) }
}

/** WSJT-X logged a contact (type 5, "QSO Logged") and sends it to the app's UDP port. */
private fun fakeWsjtxLogged(port: Int, call: String, grid: String, hz: Long, mode: String, sent: String, rcvd: String, on: LocalDateTime) {
    val b = java.io.ByteArrayOutputStream()
    java.io.DataOutputStream(b).apply {
        fun utf8(v: String) { writeInt(v.length); writeBytes(v) }
        fun time(t: LocalDateTime) { writeLong(t.toLocalDate().toEpochDay() + 2_440_588L); writeInt(t.toLocalTime().toSecondOfDay() * 1000); writeByte(1) }
        writeInt(ru.r3xed.qsolog.digi.Wsjtx.MAGIC); writeInt(3); writeInt(5); utf8("WSJT-X")
        time(on.plusSeconds(45)); utf8(call); utf8(grid); writeLong(hz); utf8(mode); utf8(sent); utf8(rcvd)
        utf8("100"); utf8(""); utf8(""); time(on)
    }
    java.net.DatagramSocket().use { it.send(java.net.DatagramPacket(b.toByteArray(), b.size(), java.net.InetAddress.getLoopbackAddress(), port)) }
}

/** rigctld of a made-up transceiver: 14.195 MHz, USB, S8. */
/** The made-up transceiver is on the FT8 frequency in data mode (for the main picture), else on 14.195 USB. */
@Volatile private var rigOnFt8 = false
/** Where the app tuned the made-up transceiver; null — where [rigOnFt8] says. */
@Volatile internal var rigFreq: Long? = null
/** The S-meter in dB over S9 (rigctld's STRENGTH); null — the usual S8. */
@Volatile internal var rigStrength: Int? = null
@Volatile internal var rigMode: String? = null
/** The made-up transceiver transmits: the panel shows power, SWR and ALC. */
@Volatile private var rigTx = false

/** A DX cluster node for the shot: the login prompt, then a few spots of made-up stations, a minute or more old. */
internal fun fakeCluster(): java.net.ServerSocket {
    val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress())
    Thread {
        val c = runCatching { server.accept() }.getOrNull() ?: return@Thread
        c.use {
            val w = it.getOutputStream()
            val r = it.getInputStream().bufferedReader()
            fun say(t: String) { w.write(t.toByteArray(Charsets.ISO_8859_1)); w.flush() }
            say("login: ")
            r.readLine()
            say("UA3DEMO de DB0DEMO dxspider >\r\n")
            val fmt = java.time.format.DateTimeFormatter.ofPattern("HHmm")
            fun t(minAgo: Long) = fmt.format(java.time.LocalTime.now(java.time.ZoneOffset.UTC).minusMinutes(minAgo))
            listOf(
                Triple(28495.0, "PY2DEMO", "OK1DEMO" to 9L),
                Triple(7012.0, "DL1DEMO", "OK1DEMO" to 8L),
                Triple(18100.0, "JA1DEMO", "EA4DEMO" to 6L),
                Triple(21295.0, "ZS1DEMO", "DL1DEMO" to 3L),
                Triple(14023.5, "VK9DEMO", "UA4DEMO" to 1L),
            ).forEach { (khz, call, by) ->
                val comment = when (call) { "VK9DEMO" -> "UP 2"; "JA1DEMO" -> "FT8 -12 dB"; else -> "" }
                say("DX de ${by.first}:".padEnd(16) + String.format(java.util.Locale.ROOT, "%9.1f", khz) + "  " + call.padEnd(13) + comment.padEnd(30) + t(by.second) + "Z\r\n")
            }
            runCatching { while (r.readLine() != null) Unit }
        }
    }.apply { isDaemon = true; start() }
    return server
}

internal fun fakeRigctld(): java.net.ServerSocket {
    val server = runCatching { java.net.ServerSocket(4532, 5, java.net.InetAddress.getLoopbackAddress()) }.getOrElse { java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress()) }
    Thread {
        while (true) {
            val s = runCatching { server.accept() }.getOrNull() ?: break
            Thread {
                s.use {
                    val r = it.getInputStream().bufferedReader()
                    val w = it.getOutputStream()
                    while (true) {
                        val l = r.readLine()?.trim() ?: break
                        val ft8 = rigOnFt8
                        w.write(when {
                            l == "f" -> rigFreq?.let { "$it\n" } ?: if (ft8) "14074000\n" else "14195000\n"
                            l == "m" -> rigMode?.let { "$it\n500\n" } ?: if (ft8) "PKTUSB\n3000\n" else "USB\n2400\n"
                            l == "l STRENGTH" -> rigStrength?.let { "$it\n" } ?: if (ft8) "-18\n" else "-6\n"
                            l == "t" -> if (rigTx) "1\n" else "0\n"
                            l == "l RFPOWER_METER" -> "0.82\n"
                            l == "l SWR" -> "1.3\n"
                            l == "l ALC" -> "0.35\n"
                            // The panel and the card tune it: it goes where it is told.
                            l.startsWith("F ") -> { rigFreq = l.substring(2).trim().toLongOrNull(); "RPRT 0\n" }
                            l.startsWith("M ") -> { rigMode = l.split(' ').getOrNull(1); "RPRT 0\n" }
                            else -> "RPRT -11\n"
                        }.toByteArray())
                        w.flush()
                    }
                }
            }.apply { isDaemon = true }.start()
        }
    }.apply { isDaemon = true }.start()
    return server
}

internal fun seed(dir: File) {
    val today = LocalDate.now(ZoneOffset.UTC)
    fun at(daysAgo: Long, hhmm: String) = today.minusDays(daysAgo).atTime(LocalTime.parse(hhmm)).toInstant(ZoneOffset.UTC).toEpochMilli()
    fun qso(call: String, t: Long, band: String, mode: String, freq: String, rst: Pair<String, String>, name: String, qth: String, country: String, pos: LatLon?, audio: String = "", pending: Boolean = false) =
        Qso(
            call = call, timeUtc = t, band = band, mode = mode, freqMhz = freq, rstSent = rst.first, rstRcvd = rst.second,
            name = name, qth = qth, country = country, locator = pos?.let { Geo.latLonToLocator(it) }.orEmpty(),
            lat = pos?.lat, lon = pos?.lon,
            distanceKm = pos?.let { Geo.distanceKm(MY, it) }, bearing = pos?.let { Geo.bearing(MY, it) },
            power = "100", myCall = "UA3DEMO", myLocator = "KO85ts", audio = audio, pendingLookup = pending,
            adif = mapOf("MY_RIG" to "IC-7300", "MY_ANTENNA" to "Delta"),
        )
    val ssb = "59" to "59"
    val cw = "599" to "579"
    val db = QsoDb(File(dir, "qsolog.db"))
    listOf(
        qso("R5DEMO", at(0, "21:43"), "20m", "SSB", "", ssb, "", "", "", null, pending = true),
        qso("R9DEMO", at(0, "13:11"), "20m", "SSB", "14.180", ssb, "Сергей", "Екатеринбург", "Россия", LatLon(56.84, 60.61), audio = "demo_note.wav"),
        qso("DL1DEMO", at(0, "10:51"), "40m", "CW", "7.012", cw, "Klaus", "Hamburg", "Germany", LatLon(53.55, 9.99)),
        qso("R3DEMO", at(0, "09:40"), "40m", "SSB", "7.128", ssb, "Александр", "Кубинка", "Россия", LatLon(55.57, 36.70)),
        qso("JA1DEMO", at(1, "20:10"), "20m", "SSB", "14.2595", ssb, "Hiro", "Tokyo", "Japan", LatLon(35.68, 139.69)),
        qso("R9DEMO", at(2, "18:05"), "40m", "CW", "7.021", "599" to "599", "Сергей", "Екатеринбург", "Россия", LatLon(56.84, 60.61)),
        qso("OH2DEMO", at(3, "07:15"), "15m", "FT8", "21.074", "-08" to "-12", "Mikko", "Helsinki", "Finland", LatLon(60.17, 24.94)),
        qso("4K4DEMO", at(4, "20:39"), "20m", "SSB", "14.220", ssb, "Elvin", "Ganja", "Azerbaijan", LatLon(40.68, 46.36)),
        qso("EA5DEMO", at(5, "18:22"), "15m", "CW", "21.025", "599" to "599", "Pepe", "Valencia", "Spain", LatLon(39.47, -0.38)),
        qso("LY2DEMO", at(6, "16:48"), "20m", "SSB", "14.195", ssb, "Tomas", "Vilnius", "Lithuania", LatLon(54.69, 25.28)),
        qso("R6DEMO", at(7, "12:30"), "80m", "SSB", "3.650", "59" to "57", "Олег", "Ростов-на-Дону", "Россия", LatLon(47.23, 39.72)),
        qso("R0DEMO", at(8, "06:02"), "20m", "CW", "14.025", "579" to "559", "Павел", "Владивосток", "Россия", LatLon(43.12, 131.89)),
    ).plus(
        // A short contest this morning: flagged, with the numbers sent and received.
        listOf("UR5DEMO" to "MO69", "OK1DEMO" to "017", "UA9DEMO" to "SV12", "YL2DEMO" to "021").mapIndexed { i, (call, rcvd) ->
            qso(call, at(0, "08:%02d".format(5 + i * 7)), "15m", "CW", "21.0${15 + i * 4}", "599" to "599", "", "", "", null)
                .let { it.copy(adif = it.adif + mapOf("APP_QSOLOG_CONTEST" to "Y", "STX_STRING" to "%03d".format(i + 1), "SRX_STRING" to rcvd)) }
        },
    ).map { q ->
        // Older contacts were already exported: ADIF a day later, CSV and a contest report for some of them.
        val day = LocalDateTime.ofEpochSecond(q.timeUtc / 1000, 0, ZoneOffset.UTC).plusDays(1).withHour(9).withMinute(30)
        var m = q
        if (q.timeUtc < at(0, "00:00")) m = ExportFormat.ADIF.mark(m, day)
        if (q.timeUtc < at(3, "00:00")) m = ExportFormat.CSV.mark(m, day)
        if (q.call == "R9DEMO" && q.timeUtc > at(0, "00:00")) m = ExportFormat.ADIF.mark(ExportFormat.CONTEST.mark(m, day.minusDays(1).withHour(14)), day.minusDays(1).withHour(14))
        // Older contacts went to the online logbooks: LoTW and Club Log all, eQSL and QRZ.com most, HAMLOG the Russian ones.
        if (q.timeUtc < at(0, "00:00")) {
            val d = day.toLocalDate().toString().replace("-", "")
            val sent = mutableListOf(ru.r3xed.qsolog.data.OnlineLog.LOTW, ru.r3xed.qsolog.data.OnlineLog.CLUBLOG)
            if (q.call != "JA1DEMO") sent += listOf(ru.r3xed.qsolog.data.OnlineLog.EQSL, ru.r3xed.qsolog.data.OnlineLog.QRZCOM)
            if (q.country == "Россия") sent += ru.r3xed.qsolog.data.OnlineLog.HAMLOG
            m = m.copy(adif = m.adif + sent.flatMap { listOf(it.statusField to "Y", it.dateField to d) })
        }
        m
    }.forEach { db.save(it) }

    // A made-up voice note: a short two-tone beep, 4 seconds.
    val samples = 64_000
    val pcm = ByteArray(samples * 2)
    for (i in 0 until samples) {
        val f = if ((i / 8000) % 2 == 0) 660.0 else 880.0
        val v = (sin(2 * PI * f * i / 16_000) * 6000).toInt()
        pcm[2 * i] = (v and 0xFF).toByte()
        pcm[2 * i + 1] = (v shr 8).toByte()
    }
    val audio = File(dir, "audio").apply { mkdirs() }
    VoiceNotes.writeWav(pcm, File(audio, "demo_note.wav"))
    VoiceNotes.writeWav(pcm, File(audio, "demo_new.wav"))

    val props = java.util.Properties()
    mapOf(
        "my_call" to "UA3DEMO", "my_locator" to "KO85ts", "my_qth" to "Москва", "my_power" to "100",
        "station_MY_RIG" to "IC-7300", "station_MY_ANTENNA" to "Delta", "last_band" to "20m", "last_mode" to "SSB", "contest_serial" to "5",
    ).forEach { (k, v) -> props.setProperty(k, v) }
    File(dir, "settings.properties").outputStream().use { props.store(it, null) }
}

/** Made-up stations for the search history screenshots (fictional callsigns, places approximate). */
internal fun seedHistory(dir: File) {
    val h = ru.r3xed.qsolog.data.SearchHistory(File(dir, "search_history.json"))
    val now = System.currentTimeMillis()
    val hour = 3_600_000L
    listOf(
        ru.r3xed.qsolog.data.SearchEntry("VK2DEMO", name = "Jack", qth = "Sydney", country = "Australia", locator = "QF56od", source = ru.r3xed.qsolog.data.SearchSource.QRZ_COM, searchedAt = now - 2 * hour, favorite = true, adif = mapOf("CQZ" to "30", "ITUZ" to "59")),
        ru.r3xed.qsolog.data.SearchEntry("UA0DEMO", name = "Олег", qth = "Хабаровск", country = "Россия", locator = "PN78lk", source = ru.r3xed.qsolog.data.SearchSource.QRZ_RU, searchedAt = now - hour, adif = mapOf("STATE" to "HK", "CNTY" to "HK-01")),
        ru.r3xed.qsolog.data.SearchEntry("EA8DEMO", country = "Canary Islands", qth = "Canary Islands", lat = 28.3, lon = -15.6, source = ru.r3xed.qsolog.data.SearchSource.HAMQTH, searchedAt = now - 3 * hour, adif = mapOf(ru.r3xed.qsolog.data.HamQth.POSITION_FIELD to ru.r3xed.qsolog.data.HamQth.POSITION_REGION)),
        ru.r3xed.qsolog.data.SearchEntry("W1DEMO", name = "John", qth = "Boston", country = "United States", locator = "FN42kj", source = ru.r3xed.qsolog.data.SearchSource.QRZ_COM, searchedAt = now - 26 * hour, note = "QSL via LoTW"),
        ru.r3xed.qsolog.data.SearchEntry("R2DEMO", name = "Пётр", qth = "Калининград", country = "Россия", locator = "KO04gq", source = ru.r3xed.qsolog.data.SearchSource.QRZ_RU_SITE, searchedAt = now - 30 * hour),
    ).forEach(h::put)
}
