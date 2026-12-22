package ru.r3xed.qsolog

import kotlinx.coroutines.runBlocking
import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.cat.CatSession
import ru.r3xed.qsolog.cat.CatStatus
import ru.r3xed.qsolog.cat.RigBridge
import ru.r3xed.qsolog.cat.RigServer
import ru.r3xed.qsolog.cat.RigState
import ru.r3xed.qsolog.cat.describe
import ru.r3xed.qsolog.data.Adif
import ru.r3xed.qsolog.data.Callsign
import ru.r3xed.qsolog.data.Csv
import ru.r3xed.qsolog.data.Cty
import ru.r3xed.qsolog.data.DxClusterGroup
import ru.r3xed.qsolog.data.DxLogIndex
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.data.DxStatus
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.QrzClient
import ru.r3xed.qsolog.data.QrzInfo
import ru.r3xed.qsolog.data.QrzSite
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.SearchSource
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.data.freqMhz
import ru.r3xed.qsolog.data.normalizeFreq
import ru.r3xed.qsolog.data.withDistance
import ru.r3xed.qsolog.digi.describe
import java.io.File
import java.io.PrintStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch

/**
 * QSO-LOG without a window: `QSO-LOG --cli <command>` (or `qso-log-cli <command>`). The same log and settings as the
 * window — a Raspberry Pi without a screen, a script, a terminal over SSH. Settings are only read here: they are
 * changed in the window (or copied over with the settings sync). The log may be open in the window at the same time.
 *
 * Exit codes: 0 — done, 1 — failed, 2 — a wrong command line.
 */
object Cli {
    fun wanted(args: Array<String>): Boolean = args.firstOrNull()?.let { it == "--cli" || it == "cli" } == true

    private val out: PrintStream = PrintStream(System.out, true, "UTF-8")
    private val err: PrintStream = PrintStream(System.err, true, "UTF-8")
    private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC)

    class Usage(message: String) : Exception(message)

    fun run(argv: Array<String>): Int {
        System.setProperty("java.awt.headless", "true")
        // sqlite-jdbc's logging library says it has no logger on every run (three "SLF4J:" lines): not for a terminal.
        System.setErr(object : PrintStream(System.err, true, "UTF-8") {
            override fun println(x: String?) { if (x?.startsWith("SLF4J:") != true) super.println(x) }
        })
        // The window's language (Settings → language); "system" follows the computer's.
        I18n.chosen = I18n.fromCode(runCatching { Settings().language }.getOrNull())
        val args = argv.drop(1)
        val cmd = args.firstOrNull() ?: "help"
        return try {
            val rest = Args(args.drop(1))
            when (cmd) {
                "help", "-h", "--help" -> help()
                "version", "--version" -> out.println("QSO-LOG $APP_VERSION")
                "list" -> list(rest)
                "find" -> find(rest)
                "add" -> add(rest)
                "lookup" -> lookup(rest)
                "import" -> import(rest)
                "export" -> export(rest)
                "stats" -> stats()
                "backup" -> backup(rest)
                "rig" -> rig()
                "daemon" -> daemon(rest)
                "tui" -> tui(rest)
                "ft8" -> ft8(rest)
                else -> throw Usage(tr("Нет такой команды: %s", cmd))
            }
            rest.checkUsed()
            0
        } catch (e: Usage) {
            err.println(e.message)
            err.println(tr("Справка: QSO-LOG --cli help"))
            2
        } catch (e: Exception) {
            err.println(tr("Ошибка: %s", e.message ?: e.javaClass.simpleName))
            1
        }
    }

    /** The words after the command: options ("--band 20m", "--new") and plain words in order. */
    class Args(list: List<String>) {
        private val opts = mutableMapOf<String, String>()
        private val flags = mutableSetOf<String>()
        private val used = mutableSetOf<String>()
        val words = mutableListOf<String>()

        init {
            var i = 0
            while (i < list.size) {
                val a = list[i]
                if (a.startsWith("--") && a.length > 2) {
                    val name = a.substring(2).substringBefore('=')
                    if (name !in KNOWN && name !in FLAGS) throw Usage(tr("Неизвестный ключ: %s", "--$name"))
                    val eq = a.indexOf('=')
                    when {
                        eq > 0 -> opts[a.substring(2, eq)] = a.substring(eq + 1)
                        i + 1 < list.size && !list[i + 1].startsWith("--") && a.substring(2) !in FLAGS -> { opts[a.substring(2)] = list[i + 1]; i++ }
                        else -> flags += a.substring(2)
                    }
                } else words += a
                i++
            }
        }

        fun opt(name: String): String? = opts[name]?.also { used += name }
        fun flag(name: String): Boolean = (name in flags).also { if (it) used += name }
        fun word(i: Int, what: String): String = words.getOrNull(i) ?: throw Usage(tr("Не хватает: %s", what))

        fun checkUsed() {
            val unknown = (opts.keys + flags) - used
            if (unknown.isNotEmpty()) throw Usage(tr("Неизвестный ключ: %s", unknown.joinToString { "--$it" }))
        }

        private companion object {
            val FLAGS = setOf("new", "no-lookup", "all", "rig", "lan", "cluster", "bridge", "wsjtx", "csv", "tsv", "ft4")
            val KNOWN = setOf("last", "call", "band", "mode", "freq", "rst", "rcvd", "name", "qth", "locator", "comment", "time")
        }
    }

    private fun help() = out.println(
        """
        QSO-LOG $APP_VERSION — ${tr("работа в терминале")}
        ${tr("Тот же журнал и настройки, что у окна программы; настройки меняются в окне.")}

          tui                             ${tr("журнал на весь терминал: таблица, карточка, кластер, трансивер")}
          ft8 [${tr("файл")}.wav] [--ft4]         ${tr("приём FT8 со звукового входа или из записи")}
          list [--last N] [--call UA3DEMO] [--band 20m] [--mode CW] [--csv|--tsv] ${tr("связи, новые внизу")}
          find CALL                       ${tr("связи с позывным: были ли на этом диапазоне и виде")}
          add CALL [--band 20m] [--mode SSB] [--freq 14.195] [--rst 59] [--rcvd 59]
              [--name …] [--qth …] [--locator KO85] [--comment …] [--time "2026-12-06 18:30"] [--rig] [--no-lookup]
                                          ${tr("записать связь (по умолчанию — данные из справочников)")}
          lookup CALL                     ${tr("справочники: имя, QTH, локатор, страна")}
          import FILE.adi|FILE.csv        ${tr("добавить связи из файла (повторы пропускаются)")}
          export FILE.adi|FILE.csv [--new] ${tr("сохранить журнал (--new — только ещё не выгруженные)")}
          stats                           ${tr("связи, страны, диапазоны, виды")}
          backup [FILE.adi]               ${tr("копия журнала в ADIF")}
          rig                             ${tr("трансивер по настройкам CAT: частота, вид, S-метр")}
          daemon [--rig] [--lan] [--cluster] [--bridge] [--wsjtx]
                                          ${tr("служба до Ctrl+C: CAT, сервер rigctld для JTDX/WSJT-X,")}
                                          ${tr("мост CAT↔TCI, споты кластера (новые страны и диапазоны),")}
                                          ${tr("запись связей из WSJT-X, JTDX и MSHV")}
          version, help

        ${tr("Папка данных: %s", AppDirs.data.absolutePath)}
        """.trimIndent(),
    )

    // ---------- the log ----------

    private fun db() = QsoDb()

    /** Tab-separated (--tsv, for scripts) or in columns for the eye. */
    private var tsv = false

    private fun line(q: Qso): String {
        val f = listOf(TIME.format(Instant.ofEpochMilli(q.timeUtc)), q.call, q.band, q.mode, q.freqMhz, q.rstSent, q.rstRcvd, q.name, q.qth, q.country, q.locator)
        if (tsv) return f.joinToString("\t")
        val who = listOf(q.name, q.qth).filter { it.isNotBlank() }.joinToString(", ")
        return "%-16s  %-10s %-5s %-5s %-8s %-4s %-4s %-26s %s".format(
            // A record without a country (an imported log) shows it by the callsign.
            f[0], q.call, q.band, q.mode, q.freqMhz, q.rstSent, q.rstRcvd, who.take(26), q.country.ifBlank { Cty.lookup(q.call)?.entity?.name.orEmpty() },
        ).trimEnd()
    }

    private fun list(a: Args) {
        val last = a.opt("last")?.toIntOrNull() ?: 20
        val call = a.opt("call")?.uppercase()
        val band = a.opt("band")?.lowercase()
        val mode = a.opt("mode")?.uppercase()
        val csv = a.flag("csv")
        tsv = a.flag("tsv")
        val rows = db().all()
            .filter { (call == null || it.call.uppercase() == call) && (band == null || it.band.lowercase() == band) && (mode == null || it.mode.uppercase() == mode) }
            .sortedBy { it.timeUtc }
        val shown = if (a.flag("all")) rows else rows.takeLast(last)
        if (csv) Csv.export(shown, out) else shown.forEach { out.println(line(it)) }
    }

    private fun find(a: Args) {
        val call = a.word(0, tr("позывной")).uppercase()
        val rows = db().all().filter { Callsign.home(it.call).equals(Callsign.home(call), true) }.sortedBy { it.timeUtc }
        if (rows.isEmpty()) { out.println(tr("%s в журнале нет", call)); return }
        rows.forEach { out.println(line(it)) }
        out.println(tr("Связей: %s; диапазоны: %s; виды: %s", rows.size, rows.map { it.band }.distinct().joinToString(" "), rows.map { it.mode }.distinct().joinToString(" ")))
    }

    private suspend fun ask(call: String, s: ru.r3xed.qsolog.data.StationSettings): QrzInfo? {
        val home = Callsign.home(call)
        val books = buildList<Pair<SearchSource, suspend () -> QrzInfo?>> {
            if (s.qrzLogin.isNotBlank()) add(SearchSource.QRZ_RU to { QrzClient { s.qrzLogin to s.qrzPassword }.lookup(home) })
            else if (s.qrzSiteEmail.isNotBlank()) add(SearchSource.QRZ_RU to { QrzSite { s.qrzSiteEmail to s.qrzSitePassword }.lookup(home) })
            if (s.qrzComXmlLogin.isNotBlank()) add(SearchSource.QRZ_COM_XML to { ru.r3xed.qsolog.data.QrzComXml { s.qrzComXmlLogin to s.qrzComXmlPassword }.lookup(home) })
            if (s.qrzComLogin.isNotBlank()) add(SearchSource.QRZ_COM to { ru.r3xed.qsolog.data.QrzCom { s.qrzComLogin to s.qrzComPassword }.lookup(home) })
            if (s.hamqthLogin.isNotBlank()) add(SearchSource.HAMQTH_BOOK to { ru.r3xed.qsolog.data.HamQthBook { s.hamqthLogin to s.hamqthPassword }.lookup(home) })
            if (s.qrzcqLogin.isNotBlank()) add(SearchSource.QRZCQ to { ru.r3xed.qsolog.data.QrzCq { s.qrzcqLogin to s.qrzcqPassword }.lookup(home) })
        }
        if (books.isEmpty()) return null
        return ru.r3xed.qsolog.data.lookupAll(books)
    }

    private fun lookup(a: Args) {
        val call = a.word(0, tr("позывной")).uppercase()
        val prefs = Settings()
        val s = prefs.load()
        val cty = Cty.lookup(call)
        val info = runBlocking { ask(call, s) }
        if (info == null) out.println(tr("В справочниках нет (или учётные записи не указаны в настройках)"))
        else {
            out.println("${info.call}\t${info.nameFor(prefs.nameOnly)}")
            listOf(tr("QTH") to info.city, tr("Область") to info.region, tr("Район") to info.rda, tr("Страна") to info.country, tr("Локатор") to info.locator)
                .filter { it.second.isNotBlank() }.forEach { (k, v) -> out.println("$k: $v") }
        }
        cty?.let { h ->
            val me = s.myPosition
            val there = ru.r3xed.qsolog.data.CallPlace.of(call)?.position
            val far = if (me != null && there != null) " · " + Geo.distanceKm(me, there).toInt() + " km · " + Geo.bearing(me, there).toInt() + "°" else ""
            out.println("DXCC: ${h.entity.name} · CQ ${h.cqZone} · ITU ${h.ituZone} · ${h.entity.continent}$far")
        }
    }

    private fun add(a: Args) {
        val call = a.word(0, tr("позывной")).uppercase()
        if (call.length < 3) throw Usage(tr("Введите позывной"))
        val prefs = Settings()
        val s = prefs.load()
        var freq = a.opt("freq")?.let(::normalizeFreq).orEmpty()
        var mode = a.opt("mode")?.uppercase()
        // --rig: the frequency and mode from the transceiver (CAT settings of the window).
        if (a.flag("rig")) readRig(prefs.cat)?.let { r ->
            r.freqHz?.let { if (freq.isBlank()) freq = String.format(java.util.Locale.ROOT, "%.6f", it / 1e6).trimEnd('0').trimEnd('.') }
            if (mode == null) mode = r.radioMode?.let { m -> ru.r3xed.qsolog.cat.CatModes.toLog(m, prefs.lastMode) }
        }
        val band = a.opt("band")?.lowercase() ?: freqMhz(freq)?.let { bandForFreq(it) } ?: prefs.lastBand.ifBlank { throw Usage(tr("Укажите --band или --freq")) }
        val logMode: String = mode ?: prefs.lastMode.ifBlank { "SSB" }
        val rst = a.opt("rst") ?: if (logMode == "CW" || logMode == "RTTY") "599" else "59"
        val time = a.opt("time")?.let { t ->
            runCatching { LocalDateTime.parse(t.trim().replace('T', ' '), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).toInstant(ZoneOffset.UTC).toEpochMilli() }
                .getOrElse { throw Usage(tr("Время: ГГГГ-ММ-ДД ЧЧ:ММ (UTC), например 2026-12-06 18:30")) }
        } ?: System.currentTimeMillis()
        var q = Qso(
            call = call, timeUtc = time, band = band, mode = logMode, freqMhz = freq,
            rstSent = rst, rstRcvd = a.opt("rcvd") ?: rst,
            name = a.opt("name").orEmpty(), qth = a.opt("qth").orEmpty(), locator = a.opt("locator").orEmpty(), comment = a.opt("comment").orEmpty(),
            power = s.power, myCall = s.myCall.uppercase(), myLocator = s.myLocator,
        )
        var pending = false
        if (!a.flag("no-lookup")) {
            val info = runCatching { runBlocking { ask(call, s) } }.onFailure { pending = true }.getOrNull()
            if (info != null) q = q.copy(
                name = q.name.ifBlank { info.nameFor(prefs.nameOnly) }, qth = q.qth.ifBlank { info.city }, country = info.country,
                locator = q.locator.ifBlank { info.locator.ifBlank { info.position?.let { Geo.latLonToLocator(it) }.orEmpty() } },
                lat = info.lat, lon = info.lon,
                adif = listOf("STATE" to info.region, "CNTY" to info.rda, "CQZ" to info.cqZone, "ITUZ" to info.ituZone, "IOTA" to info.iota).filter { it.second.isNotBlank() }.toMap(),
            )
        }
        if (q.country.isBlank()) Cty.lookup(call)?.let { q = q.copy(country = it.entity.name) }
        q = q.withDistance(s.myPosition).copy(pendingLookup = pending)
        val d = db()
        val dupe = d.all().any { it.call.equals(call, true) && it.band == band && it.mode == logMode && Math.abs(it.timeUtc - time) < 10 * 60_000 }
        val id = d.save(q)
        out.println(tr("Связь с %s записана", call) + " (#$id)")
        out.println(line(q))
        if (dupe) err.println(tr("Внимание: повтор — %s уже есть на %s %s в эти 10 минут", call, band, logMode))
    }

    private fun import(a: Args) = out.println(importFile(File(a.word(0, tr("файл")))))

    private fun importFile(f: File): String {
        if (!f.isFile) throw Usage(tr("Нет файла %s", f.path))
        val my = Settings().load().myPosition
        val (rows, bad) = if (f.extension.equals("csv", true)) Csv.import(f.inputStream()).let { it.rows to it.skipped }
        else Adif.import(f.readBytes()).let { it.rows to it.skipped }
        val added = db().insertAll(rows.map { it.copy(audio = "").withDistance(my) })
        return tr("Импортировано: %s, повторов пропущено: %s, записей с ошибками: %s", added, rows.size - added, bad)
    }

    private fun export(a: Args) {
        val f = File(a.word(0, tr("файл")))
        val d = db()
        val csv = f.extension.equals("csv", true)
        val format = if (csv) ExportFormat.CSV else ExportFormat.ADIF
        val onlyNew = a.flag("new")
        val rows = d.all().sortedBy { it.timeUtc }.let { all -> if (onlyNew) all.filter { !format.isExported(it.adif) } else all }
        f.outputStream().use { o -> if (csv) Csv.export(rows, o) else Adif.export(rows, o, Charsets.UTF_8, version = APP_VERSION) }
        // "Only new": the ones written get the export mark, as the window's export does, so the next run skips them.
        if (onlyNew) rows.forEach { d.save(format.mark(it)) }
        out.println(tr("Сохранено связей: %s → %s", rows.size, f.absolutePath))
    }

    private fun backup(a: Args) = out.println(backupFile(a.words.getOrNull(0)?.let(::File)))

    private fun backupFile(to: File?): String {
        val f = to
            ?: File(AppDirs.data, "backups").apply { mkdirs() }.resolve("qsolog-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").withZone(ZoneOffset.UTC).format(Instant.now()) + ".adi")
        val rows = db().all().sortedBy { it.timeUtc }
        f.outputStream().use { Adif.export(rows, it, Charsets.UTF_8, version = APP_VERSION) }
        return tr("Копия: %s связей → %s", rows.size, f.absolutePath)
    }

    private fun stats() = statLines(db().all()).forEach { out.println(it) }

    private fun statLines(rows: List<Qso>): List<String> = buildList {
        add(tr("Связей: %s", rows.size))
        if (rows.isEmpty()) return@buildList
        add(tr("Позывных: %s", rows.map { it.call.uppercase() }.distinct().size))
        add(tr("Стран (DXCC): %s", rows.mapNotNull { Cty.lookup(it.call)?.entity?.name }.distinct().size))
        add(tr("Первая: %s, последняя: %s", TIME.format(Instant.ofEpochMilli(rows.minOf { it.timeUtc })), TIME.format(Instant.ofEpochMilli(rows.maxOf { it.timeUtc }))))
        add(tr("Диапазоны: %s", rows.groupingBy { it.band.ifBlank { "?" } }.eachCount().entries.sortedByDescending { it.value }.joinToString("  ") { "${it.key} ${it.value}" }))
        add(tr("Виды: %s", rows.groupingBy { it.mode.ifBlank { "?" } }.eachCount().entries.sortedByDescending { it.value }.joinToString("  ") { "${it.key} ${it.value}" }))
    }

    // ---------- the radio ----------

    /** One answer of the transceiver on CAT, or null (CAT off, no answer within a few seconds). */
    private fun readRig(c: ru.r3xed.qsolog.cat.CatConfig): RigState? {
        if (!c.enabled) { err.println(tr("CAT выключен в настройках")); return null }
        var got: RigState? = null
        val done = CountDownLatch(1)
        val session = CatSession(c, { CatDesktop.open(c) }, { st ->
            val s = (st as? CatStatus.Connected)?.state
            if (s?.freqHz != null) { got = s; done.countDown() }
            if (st is CatStatus.Failed) { err.println(st.message); done.countDown() }
        })
        session.start()
        done.await(6, java.util.concurrent.TimeUnit.SECONDS)
        session.stop()
        return got
    }

    private fun rigText(r: RigState): String = listOfNotNull(
        r.freqHz?.let { String.format(java.util.Locale.ROOT, "%.3f kHz", it / 1000.0) },
        r.radioMode, if (r.tx == true) "TX" else r.sDb?.let { CatFormat.sMeter(it) },
    ).joinToString(" · ")

    private fun rig() {
        val r = readRig(Settings().cat) ?: throw Exception(tr("Трансивер не ответил"))
        out.println(rigText(r))
    }

    /** Receiving FT8: from a recording that begins with a turn, or — without a file — from the input chosen in the window, until Ctrl+C. */
    private fun ft8(a: Args) {
        val ft4 = a.flag("ft4")
        a.checkUsed()
        ru.r3xed.qsolog.ft8.Ft8Native.problem?.let { throw Exception(it) }
        fun show(d: ru.r3xed.qsolog.ft8.Ft8Decode, time: String) =
            out.println("%s %s %5.1f %5d  %s".format(java.util.Locale.ROOT, time, ru.r3xed.qsolog.ft8.Ft8.report(d.snr), d.dtMs / 1000.0, d.hz, d.text))
        a.words.getOrNull(0)?.let { name ->
            javax.sound.sampled.AudioSystem.getAudioInputStream(file(name)).use { s ->
                val f = s.format
                if (f.sampleSizeInBits != 16 || f.isBigEndian) throw Exception(tr("Нужна запись WAV, 16 бит"))
                val b = s.readAllBytes()
                val mono = ru.r3xed.qsolog.remote.Pcm.toMono(b, b.size, f.channels)
                val x = if (f.sampleRate.toInt() == 12_000) mono else ru.r3xed.qsolog.remote.Resampler(f.sampleRate.toInt(), 12_000).push(mono)
                val n = (ru.r3xed.qsolog.ft8.Ft8.slotMs(ft4) * 12).toInt()
                (x.indices step n).forEach { i ->
                    ru.r3xed.qsolog.ft8.Ft8Native.decode(0, x.copyOfRange(i, minOf(x.size, i + n)), ft4).forEach { show(it, "%6.1f".format(java.util.Locale.ROOT, i / 12_000.0)) }
                }
            }
            return
        }
        val prefs = Settings()
        if (prefs.text(ru.r3xed.qsolog.ft8.Ft8Risks.KEY) != ru.r3xed.qsolog.ft8.Ft8Risks.VERSION) {
            out.println(ru.r3xed.qsolog.ft8.Ft8Risks.intro + "\n")
            ru.r3xed.qsolog.ft8.Ft8Risks.items.forEach { (t, what) -> out.println("* $t. $what\n") }
            out.print(tr("Риски понятны, подключаю оборудование под свою ответственность") + " (yes/no): ")
            out.flush()
            if (readlnOrNull()?.trim()?.lowercase() !in setOf("y", "yes", "да")) return
            prefs.putText(ru.r3xed.qsolog.ft8.Ft8Risks.KEY, ru.r3xed.qsolog.ft8.Ft8Risks.VERSION)
        }
        val device = prefs.text("remote_input").ifBlank { throw Exception(tr("Выберите звуковой вход в окне программы: Трансивер → Приём FT8 / FT4")) }
        val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)
        val slots = ru.r3xed.qsolog.ft8.Ft8Slots(ft4, System::currentTimeMillis) { slot, d -> d.forEach { show(it, clock.format(Instant.ofEpochMilli(slot))) } }
        out.println(tr("Слушаю вход «%s». Ctrl+C — выход.", device))
        SoundInput(device, slots::push) { e -> if (e.isNotEmpty()) err.println(tr("Нет звука: %s", e)) }.start()
        CountDownLatch(1).await()
    }

    private fun markText(m: DxMark) = when (m) {
        DxMark.NEW_COUNTRY -> tr("НОВАЯ СТРАНА")
        DxMark.NEW_REGION -> tr("новая область")
        DxMark.NEW_RDA -> tr("новый RDA")
        DxMark.NEW_BAND -> tr("новый диапазон")
        DxMark.NEW_MODE -> tr("новый вид")
        DxMark.WORKED -> "✓"
        DxMark.NONE -> ""
    }

    /** The log on the whole terminal, see [Tui]; CAT and the cluster work as set in the window. */
    private fun tui(a: Args) {
        a.checkUsed()
        val prefs = Settings()
        val station = prefs.load()
        ru.r3xed.qsolog.keys.KeyMap.custom = ru.r3xed.qsolog.keys.KeyMap.decode(prefs.keymap)
        val d = db()
        val rigNow = java.util.concurrent.atomic.AtomicReference<RigState?>(null)
        val clusterNow = java.util.concurrent.atomic.AtomicReference("")
        val spotList = java.util.concurrent.atomic.AtomicReference<List<TuiSpot>>(emptyList())
        val index = java.util.concurrent.atomic.AtomicReference(DxLogIndex(emptyList()))
        // The terminal first: without one nothing must be started.
        val term = Terminal.open()
        val stops = mutableListOf<() -> Unit>({ term.close() })
        val bye = Thread { stops.forEach { runCatching { it() } } }
        Runtime.getRuntime().addShutdownHook(bye)
        try {
            var cat: CatSession? = null
            val c = prefs.cat
            if (c.enabled) {
                cat = CatSession(c, { CatDesktop.open(c) }, { st -> rigNow.set((st as? CatStatus.Connected)?.takeIf { !it.silent }?.state) }).also { it.start() }
                stops += { cat.stop() }
            }
            val dx = prefs.dxCluster
            val login = dx.login.ifBlank { station.myCall }.trim().uppercase()
            if (login.isNotBlank()) {
                val client = DxClusterGroup(login, onStatus = { st ->
                    clusterNow.set(when (st) {
                        is DxStatus.Connected -> tr("подключён к %s", st.server)
                        is DxStatus.Connecting -> tr("подключаюсь к %s…", st.server)
                        is DxStatus.Failed -> st.message
                        DxStatus.Off -> ""
                    })
                }, onSpot = { s ->
                    val spot = TuiSpot(s.timeUtc, s.call, s.khz, s.mode, Cty.lookup(s.call)?.entity?.name.orEmpty(), markText(index.get().mark(s)), s.comment.trim())
                    spotList.updateAndGet { l -> (listOf(spot) + l.filterNot { it.call == s.call && Math.round(it.khz) == Math.round(s.khz) }).take(300) }
                })
                client.start(dx)
                stops += { client.stop() }
            }
            val screen = Tui(object : TuiData {
                override val myCall = station.myCall.uppercase()
                override val columns = ru.r3xed.qsolog.ui.TableColumn.decode(prefs.tableColumns)
                override val lastBand get() = prefs.lastBand.ifBlank { "20m" }
                override val lastMode get() = prefs.lastMode.ifBlank { "SSB" }
                override fun log() = d.all().also { index.set(DxLogIndex(it)) }
                override fun save(q: Qso) {
                    var n = q
                    if (n.id == 0L) n = n.copy(power = station.power, myCall = station.myCall.uppercase(), myLocator = station.myLocator)
                    if (n.country.isBlank()) Cty.lookup(n.call)?.let { n = n.copy(country = it.entity.name) }
                    // A new locator is a new place; the old coordinates belong to the old one.
                    val old = if (n.id == 0L) null else d.get(n.id)
                    if (n.locator.isNotBlank() && !n.locator.equals(old?.locator.orEmpty(), true)) Geo.locatorToLatLon(n.locator)?.let { n = n.copy(lat = it.lat, lon = it.lon) }
                    d.save(n.withDistance(station.myPosition).copy(updatedAt = System.currentTimeMillis()))
                    if (n.id == 0L) { prefs.lastBand = n.band; prefs.lastMode = n.mode }
                }
                override fun delete(id: Long) = d.delete(id)
                override fun rig() = rigNow.get()
                override fun spots() = spotList.get()
                override fun cluster() = clusterNow.get()
                override fun lookup(call: String, done: (Triple<String, String, String>?) -> Unit) {
                    Thread({
                        val i = runCatching { runBlocking { ask(call, station) } }.getOrNull()
                        done(i?.let { Triple(it.nameFor(prefs.nameOnly), it.city, it.locator.ifBlank { it.position?.let { p -> Geo.latLonToLocator(p) }.orEmpty() }) })
                    }, "tui-lookup").apply { isDaemon = true; start() }
                }
                override fun tune(hz: Long) { cat?.send(CatCommand.Freq(hz)) }
                override fun mode(mode: String) { ru.r3xed.qsolog.cat.CatModes.toRadio(mode, rigNow.get()?.freqHz)?.let { cat?.send(CatCommand.Mode(it)) } }
                override fun stats() = statLines(d.all())
                override fun import(path: String) = importFile(file(path))
                override fun export(path: String) = file(path).let { f ->
                    if (f.exists()) throw Exception(tr("Файл уже есть: %s", f.path))
                    val rows = d.all().sortedBy { it.timeUtc }
                    f.outputStream().use { o -> if (f.extension.equals("csv", true)) Csv.export(rows, o) else Adif.export(rows, o, Charsets.UTF_8, version = APP_VERSION) }
                    tr("Сохранено связей: %s → %s", rows.size, f.absolutePath)
                }
                override fun backup() = backupFile(null)
            })
            while (!screen.done && !term.gone) {
                val (w, h) = term.size()
                term.draw(screen.render(w, h), w to h)
                // Keys that came together (a held arrow, a pasted call) go in one by one before the next drawing.
                var k = term.key(250)
                while (k != null) { screen.key(k); k = if (screen.done) null else term.key(0) }
            }
        } finally {
            bye.run()
            runCatching { Runtime.getRuntime().removeShutdownHook(bye) }
        }
    }

    /** A path as typed: "~" is the home folder, as a shell would have it. */
    private fun file(path: String) = File(if (path == "~" || path.startsWith("~/")) System.getProperty("user.home") + path.drop(1) else path)

    /**
     * Until Ctrl+C: the transceiver on CAT (its frequency printed as it changes), the rigctld server for JTDX/WSJT-X
     * ([lan] — open to the network), the CAT↔TCI bridge, the cluster's spots marked against the log.
     */
    private fun daemon(a: Args) {
        val prefs = Settings()
        val c = prefs.cat
        val all = !a.flag("rig") && !a.flag("cluster") && !a.flag("bridge") && !a.flag("wsjtx")
        val digi = prefs.digi
        // Asked by its key it works with the switch in the settings off too; by itself — as the settings say.
        val wantDigi = a.flag("wsjtx") || (all && digi.enabled)
        val wantRig = all || a.flag("rig") || a.flag("bridge")
        val wantCluster = all || a.flag("cluster")
        val wantBridge = (all || a.flag("bridge")) && c.bridgeSdr
        val lan = a.flag("lan") || c.serveLan
        val stops = mutableListOf<() -> Unit>()
        val rigNow = java.util.concurrent.atomic.AtomicReference<RigState?>(null)
        var cat: CatSession? = null
        var sdr: CatSession? = null
        val bridge = RigBridge(toRadio = { cat?.send(it) }, toSdr = { sdr?.send(it) })
        val stamp = { DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC).format(Instant.now()) }
        out.println("QSO-LOG $APP_VERSION · " + tr("Работаю. Остановка — Ctrl+C."))
        if (wantRig) {
            if (!c.enabled) err.println(tr("CAT выключен в настройках: трансивер не подключается"))
            else {
                var lastText = ""
                var lastStatus = ""
                cat = CatSession(c, { CatDesktop.open(c) }, { st ->
                    val s = (st as? CatStatus.Connected)?.takeIf { !it.silent }?.state
                    rigNow.set(s)
                    val label = when (st) {
                        // Connected but not heard yet: said only once the radio has stayed silent for a few polls.
                        is CatStatus.Connected -> if (s == null) (if (st.silent) tr("CAT: %s — нет ответа", st.what) else "") else tr("CAT: %s", st.what)
                        is CatStatus.Connecting -> tr("CAT: подключаюсь (%s)", st.what)
                        is CatStatus.Failed -> tr("CAT: %s", st.message)
                        else -> ""
                    }
                    if (label != lastStatus && label.isNotBlank()) { lastStatus = label; out.println("${stamp()} $label") }
                    if (wantBridge) if (s != null) bridge.fromRadio(s) else bridge.radioLost()
                    // The frequency printed when it rests (not every step of a turning dial).
                    val t = s?.let { r -> rigText(r.copy(sDb = null)) }.orEmpty()
                    if (t.isNotBlank() && t != lastText) { lastText = t; out.println("${stamp()} TRX $t") }
                }).also { it.start() }
                stops += { cat?.stop() }
                if (c.serve || a.flag("lan")) {
                    val srv = RigServer(c.servePort, lan, state = { rigNow.get() }, send = { cmd -> cat?.send(cmd) },
                        onStatus = { st -> out.println("${stamp()} rigctld: " + st.describe()) })
                    srv.start()
                    stops += { srv.stop() }
                }
                if (wantBridge) {
                    val sc = c.sdrConfig()
                    sdr = CatSession(sc, { CatDesktop.open(sc) }, { st ->
                        val s = (st as? CatStatus.Connected)?.takeIf { !it.silent }?.state
                        if (s == null) bridge.sdrLost() else bridge.fromSdr(s)
                    }, pollMs = 40).also { it.start() }
                    stops += { sdr?.stop() }
                    out.println("${stamp()} " + tr("Мост CAT↔TCI: %s:%s", sc.host, sc.port))
                }
            }
        }
        if (wantCluster) {
            val dx = prefs.dxCluster
            val login = dx.login.ifBlank { prefs.load().myCall }.trim().uppercase()
            if (login.isBlank()) err.println(tr("Укажите свой позывной в настройках: с ним входят в кластер"))
            else {
                val index = DxLogIndex(db().all())
                // Several servers at once: the same station on the same frequency from another one within 2 minutes is not printed again.
                val seen = java.util.concurrent.ConcurrentHashMap<String, Long>()
                val client = DxClusterGroup(login, onStatus = {}, onEach = { _, st ->
                    val t = when (st) {
                        is DxStatus.Connected -> tr("подключён к %s", st.server)
                        is DxStatus.Connecting -> tr("подключаюсь к %s…", st.server)
                        is DxStatus.Failed -> st.message
                        DxStatus.Off -> return@DxClusterGroup
                    }
                    out.println("${stamp()} " + tr("Кластер: %s", t))
                }, onSpot = { s ->
                    val key = s.call + "|" + Math.round(s.khz)
                    val now = System.currentTimeMillis()
                    val before = seen.put(key, now)
                    if (before != null && now - before < 120_000L) return@DxClusterGroup
                    if (seen.size > 5000) seen.entries.removeIf { now - it.value > 120_000L }
                    val mark = markText(index.mark(s))
                    val entity = Cty.lookup(s.call)?.entity?.name.orEmpty()
                    val tail = listOf(mark, s.comment.trim(), "<${s.spotter}>").filter { it.isNotBlank() }.joinToString("  ")
                    out.println("${stamp()} DX ${String.format(java.util.Locale.ROOT, "%9.1f", s.khz)}  ${s.call.padEnd(11)} ${s.mode.padEnd(4)} ${entity.take(20).padEnd(20)} $tail")
                })
                client.start(dx)
                stops += { client.stop() }
            }
        }
        if (wantDigi) {
            val db = db()
            var said = ""
            val l = ru.r3xed.qsolog.digi.DigiListener(digi.copy(enabled = true), { st ->
                val t = st.describe()
                if (t != said && st != ru.r3xed.qsolog.digi.DigiStatus.Off) { said = t; out.println("${stamp()} WSJT-X: $t") }
            }, { qsos, from ->
                takeDigi(db, qsos, prefs.load()).forEach { q -> out.println("${stamp()} " + tr("Записана связь из %s: %s", from, listOf(q.call, q.band, q.mode, q.rstSent, q.rstRcvd).filter { it.isNotBlank() }.joinToString(" "))) }
            })
            l.start()
            stops += { l.stop() }
        }
        if (stops.isEmpty()) throw Exception(tr("Нечего запускать: CAT выключен, кластер не настроен"))
        val done = CountDownLatch(1)
        Runtime.getRuntime().addShutdownHook(Thread { stops.forEach { runCatching { it() } }; done.countDown() })
        done.await()
    }

    /**
     * Contacts logged in WSJT-X into [db], as the window does it: «Моя станция» from the settings where the program did not
     * say, the same contact twice (it comes as fields and as ADIF) is one. Name and QTH are looked up later, in the window.
     */
    internal fun takeDigi(db: QsoDb, qsos: List<Qso>, s: ru.r3xed.qsolog.data.StationSettings): List<Qso> = synchronized(this) {
        qsos.mapNotNull { q0 ->
            val q = q0.copy(
                myCall = q0.myCall.ifBlank { s.myCall.trim().uppercase() }, myLocator = q0.myLocator.ifBlank { s.myLocator.trim() },
                power = q0.power.ifBlank { s.power.trim() }, adif = s.station + q0.adif, pendingLookup = true,
            ).withDistance(s.myPosition)
            if (db.exists(q) || db.existsNear(q, ru.r3xed.qsolog.digi.DIGI_SAME_QSO_MS)) null else q.copy(id = db.save(q))
        }
    }
}
