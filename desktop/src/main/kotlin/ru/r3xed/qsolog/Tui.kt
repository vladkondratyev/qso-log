package ru.r3xed.qsolog

import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.cat.CatModes
import ru.r3xed.qsolog.cat.RigState
import ru.r3xed.qsolog.cat.WatchTune
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.cat.BandPlan
import ru.r3xed.qsolog.data.Cty
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.data.freqMhz
import ru.r3xed.qsolog.data.normalizeFreq
import ru.r3xed.qsolog.keys.Chord
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.ui.TableColumn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** A spot as the terminal shows it: already marked against the log. */
class TuiSpot(val at: Long, val call: String, val khz: Double, val mode: String, val country: String, val mark: String, val comment: String)

/** What the terminal screen needs from the program; the tests give their own. */
interface TuiData {
    val myCall: String
    /** The columns of the window's table, as chosen there. */
    val columns: List<TableColumn>
    fun log(): List<Qso>
    /** Saves the contact (a new one has id 0), filling what the callsign tells. */
    fun save(q: Qso)
    fun delete(id: Long)
    fun rig(): RigState?
    fun spots(): List<TuiSpot>
    /** One line about the cluster's connection; blank when it is not set up. */
    fun cluster(): String
    /** Name, QTH and locator from the callbooks; [done] comes on another thread, with null when nobody knows the call. */
    fun lookup(call: String, done: (Triple<String, String, String>?) -> Unit)
    /** The radio's controls; transmitting is not among them. */
    fun tune(hz: Long)
    fun mode(mode: String)
    fun stats(): List<String>
    /** Each returns what to tell the user. */
    fun import(path: String): String
    fun export(path: String): String
    fun backup(): String
    /** A new contact's band and mode when the radio does not tell. */
    val lastBand: String
    val lastMode: String
}

/**
 * The full-screen terminal interface (`qso-log-cli tui`): what is on the screen and what each key does. It knows nothing
 * of the terminal itself ([Terminal]): [key] takes names ("Up", "Enter", "Ctrl+S" or a character), [render] gives lines.
 */
class Tui(private val data: TuiData, private val now: () -> Long = System::currentTimeMillis) {
    private enum class Screen { LOG, CARD, SPOTS, RIG, STATS, HELP }

    /** A path asked for at the bottom of the log. */
    private class Prompt(val title: String, var text: String, val run: (String) -> String)
    private var prompt: Prompt? = null
    private var step = 100
    private val fromOther = java.util.concurrent.ConcurrentLinkedQueue<() -> Unit>()

    /** One field of the card. */
    private class Field(val title: String, var text: String) { var caret = text.length }

    var done = false; private set
    private var screen = Screen.LOG
    private var all: List<Qso> = emptyList()
    /** The number of each contact in the log, the oldest first: the table's "№". */
    private var numbers: Map<Long, Int> = emptyMap()
    private var rows: List<Qso> = emptyList()
    private var query = ""
    private var typingQuery = false
    private var cursor = 0
    private var top = 0
    private var page = 10
    private var spotCursor = 0
    private var message = ""
    private var askDelete: Qso? = null
    private var askLeave = false

    private var card: Qso? = null
    private var fields: List<Field> = emptyList()
    private var before: List<String> = emptyList()
    private var at = 0
    private var cardFrom = Screen.LOG

    init { reload(); cursor = maxOf(0, rows.size - 1) }

    fun reload(keep: Long? = rows.getOrNull(cursor)?.id) {
        // As the window's table: the newest at the bottom.
        all = data.log().sortedWith(compareBy<Qso> { it.timeUtc }.thenBy { it.id })
        numbers = all.withIndex().associate { (i, q) -> q.id to i + 1 }
        filter(keep)
    }

    private fun filter(keep: Long? = null) {
        val q = query.trim()
        rows = if (q.isEmpty()) all else all.filter { r ->
            r.call.contains(q, true) || r.name.contains(q, true) || r.qth.contains(q, true) || r.country.contains(q, true) || r.band.equals(q, true) || r.mode.equals(q, true)
        }
        cursor = keep?.let { id -> rows.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: maxOf(0, rows.size - 1)
    }

    // ---------- keys ----------

    fun key(k: String) {
        message = ""
        askDelete?.let { q ->
            askDelete = null
            if (yes(k)) { data.delete(q.id); reload(null); message = tr("Связь с %s удалена", q.call) }
            return
        }
        prompt?.let { p ->
            when {
                k == "Esc" -> prompt = null
                k == "Backspace" -> p.text = p.text.dropLast(1)
                k == "Enter" -> if (p.text.isNotBlank()) {
                    prompt = null
                    message = runCatching { p.run(p.text.trim()) }.getOrElse { tr("Ошибка: %s", it.message ?: it.javaClass.simpleName) }
                    reload()
                }
                k.codePointCount(0, k.length) == 1 -> p.text += k
            }
            return
        }
        when (screen) {
            Screen.LOG -> logKey(k)
            Screen.CARD -> cardKey(k)
            Screen.SPOTS -> spotKey(k)
            Screen.RIG -> rigKey(k)
            Screen.HELP, Screen.STATS -> screen = Screen.LOG
        }
    }

    /** The radio from the keyboard: ← → the frequency, ↑ ↓ the band, M the mode, S the step. */
    private fun rigKey(k: String) {
        if (k in setOf("Esc", "t", "T", "е", "Е")) { screen = Screen.LOG; return }
        if (k in setOf("q", "Q", "й", "Й")) { done = true; return }
        if (common(k)) return
        val r = data.rig()
        val hz = r?.freqHz ?: return
        if (k in setOf("s", "S", "ы", "Ы")) { step = WatchTune.STEPS[(WatchTune.STEPS.indexOf(step) + 1) % WatchTune.STEPS.size]; return }
        if (r.tx == true) { message = tr("Идёт передача: настройка после неё"); return }
        when (k) {
            "Left" -> data.tune(WatchTune.turn(hz, step, -1))
            "Right" -> data.tune(WatchTune.turn(hz, step, 1))
            "PgDn" -> data.tune(WatchTune.turn(hz, step, -10))
            "PgUp" -> data.tune(WatchTune.turn(hz, step, 10))
            "Up", "Down" -> {
                val i = BANDS.indexOf(bandForFreq(hz / 1e6) ?: return)
                val mode = r.radioMode?.let { CatModes.toLog(it, data.lastMode) } ?: "SSB"
                BANDS.getOrNull(i + if (k == "Up") 1 else -1)?.let { b -> BandPlan.freq(b, mode) }?.let(data::tune)
            }
            "m", "M", "ь", "Ь" -> data.mode(WatchTune.nextMode(r.radioMode.orEmpty()))
        }
    }

    private fun yes(k: String) = k.lowercase() in setOf("y", "д", "н")

    /** The key as a chord of the program's key map. Ctrl and Alt with a letter come from the terminal, Shift with them does not. */
    private fun chord(k: String): Chord {
        val ctrl = k.startsWith("Ctrl+"); val alt = k.startsWith("Alt+")
        val name = k.substringAfter('+').ifEmpty { "+" }.let { if (ctrl || alt) it else k }
        return Chord(if (name == " ") "Space" else if (name.length == 1) name.uppercase() else name, ctrl = ctrl, alt = alt)
    }

    /** The window's keys that work everywhere but in the card: the same actions, with the user's own keys. */
    private fun common(k: String): Boolean {
        val c = chord(k)
        fun hit(a: KeyAction) = KeyMap.hit(a, c)
        when {
            hit(KeyAction.NEW_QSO) -> open(fresh(), screen)
            hit(KeyAction.EDIT_LAST) -> all.maxByOrNull { it.createdAt }?.let { open(it, screen) }
            hit(KeyAction.SEARCH) -> { screen = Screen.LOG; typingQuery = true }
            hit(KeyAction.RIG_PANEL) -> screen = if (screen == Screen.RIG) Screen.LOG else Screen.RIG
            hit(KeyAction.DASHBOARD) -> screen = Screen.STATS
            hit(KeyAction.IMPORT_ADIF) -> ask(false)
            hit(KeyAction.BACKUP) -> backup()
            hit(KeyAction.KEYS_HELP) -> screen = Screen.HELP
            else -> return false
        }
        return true
    }

    private fun ask(export: Boolean) {
        screen = Screen.LOG
        prompt = if (export) Prompt(tr("Экспорт, файл .adi или .csv"), "", data::export) else Prompt(tr("Импорт, файл .adi или .csv"), "", data::import)
    }

    private fun backup() { message = runCatching { data.backup() }.getOrElse { tr("Ошибка: %s", it.message ?: it.javaClass.simpleName) } }

    private fun logKey(k: String) {
        if (typingQuery) {
            when {
                k == "Enter" || k == "Down" -> typingQuery = false
                k == "Esc" -> { typingQuery = false; query = ""; filter() }
                k == "Backspace" -> { query = query.dropLast(1); filter() }
                k.codePointCount(0, k.length) == 1 -> { query += k; filter() }
            }
            return
        }
        val last = maxOf(0, rows.size - 1)
        if (common(k)) return
        if (KeyMap.hit(KeyAction.LOG_DELETE, chord(k))) { askDelete = rows.getOrNull(cursor); return }
        when (k) {
            "Up", "k" -> cursor = (cursor - 1).coerceAtLeast(0)
            "Down", "j" -> cursor = (cursor + 1).coerceAtMost(last)
            "PgUp" -> cursor = (cursor - page).coerceAtLeast(0)
            "PgDn" -> cursor = (cursor + page).coerceAtMost(last)
            "Home" -> cursor = 0
            "End" -> cursor = last
            "Enter" -> rows.getOrNull(cursor)?.let { open(it, Screen.LOG) }
            "/", "." -> typingQuery = true
            "n", "N", "т", "Т", "F9" -> open(fresh(), Screen.LOG)
            "d", "D", "в", "В" -> askDelete = rows.getOrNull(cursor)
            "c", "C", "с", "С", "Tab" -> { screen = Screen.SPOTS; spotCursor = 0 }
            "t", "T", "е", "Е" -> screen = Screen.RIG
            "s", "S", "ы", "Ы" -> screen = Screen.STATS
            "i", "I", "ш", "Ш" -> ask(false)
            "x", "X", "ч", "Ч" -> ask(true)
            "b", "B", "и", "И" -> backup()
            "r", "R", "к", "К" -> { reload(); message = tr("Журнал перечитан") }
            "?", "F1", "h", "H", "," -> screen = Screen.HELP
            "Esc" -> if (query.isNotEmpty()) { query = ""; filter() }
            "q", "Q", "й", "Й" -> done = true
        }
    }

    private fun spotKey(k: String) {
        if (common(k)) return
        val list = data.spots()
        when (k) {
            "Up", "k" -> spotCursor = (spotCursor - 1).coerceAtLeast(0)
            "Down", "j" -> spotCursor = (spotCursor + 1).coerceAtMost(maxOf(0, list.size - 1))
            "PgUp" -> spotCursor = (spotCursor - page).coerceAtLeast(0)
            "PgDn" -> spotCursor = (spotCursor + page).coerceAtMost(maxOf(0, list.size - 1))
            "Enter" -> list.getOrNull(spotCursor)?.let { s ->
                open(fresh().copy(call = s.call, freqMhz = mhz((s.khz * 1000).toLong()), band = bandForFreq(s.khz / 1000) ?: "", mode = s.mode.ifBlank { data.lastMode }), Screen.SPOTS)
            }
            "Esc", "Tab", "c", "C", "с", "С" -> screen = Screen.LOG
            "q", "Q", "й", "Й" -> done = true
        }
    }

    /** A new contact: the time now, the frequency and the mode of the radio when it answers. */
    private fun fresh(): Qso {
        val r = data.rig()
        val hz = r?.freqHz
        val mode = r?.radioMode?.let { CatModes.toLog(it, data.lastMode) } ?: data.lastMode.ifBlank { "SSB" }
        val rst = if (mode == "CW" || mode == "RTTY") "599" else "59"
        return Qso(
            call = "", timeUtc = now(), freqMhz = hz?.let(::mhz).orEmpty(), band = hz?.let { bandForFreq(it / 1e6) } ?: data.lastBand,
            mode = mode, rstSent = rst, rstRcvd = rst, myCall = data.myCall,
        )
    }

    private fun mhz(hz: Long) = String.format(java.util.Locale.ROOT, "%.6f", hz / 1e6).trimEnd('0').trimEnd('.')

    private fun open(q: Qso, from: Screen) {
        card = q
        fields = listOf(
            Field(tr("Позывной"), q.call), Field(tr("Время UTC"), STAMP.format(Instant.ofEpochMilli(q.timeUtc))), Field(tr("Частота, МГц"), q.freqMhz),
            Field(tr("Диапазон"), q.band), Field(tr("Вид"), q.mode), Field(tr("RST отпр."), q.rstSent), Field(tr("RST прин."), q.rstRcvd),
            Field(tr("Имя"), q.name), Field(tr("QTH"), q.qth), Field(tr("Локатор"), q.locator), Field(tr("Комментарий"), q.comment),
        )
        before = fields.map { it.text }
        // A station given by a spot: straight to the report received.
        at = if (q.id == 0L && q.call.isNotBlank()) 6 else 0
        askLeave = false
        cardFrom = from
        screen = Screen.CARD
    }

    private fun cardKey(k: String) {
        if (askLeave) {
            askLeave = false
            if (yes(k)) screen = cardFrom
            return
        }
        val f = fields[at]
        val c = chord(k)
        fun hit(a: KeyAction) = KeyMap.hit(a, c)
        val isNew = card?.id == 0L
        when {
            // Space goes round: callsign → RST sent → RST received; in the other fields it is a space.
            hit(KeyAction.SPACE_NEXT) && at in ROUND -> { at = ROUND[(ROUND.indexOf(at) + 1) % ROUND.size]; return }
            hit(KeyAction.CLEAR_CALL) && (at == 0 || c.ctrl || c.alt) -> { at = 0; fields[0].text = ""; fields[0].caret = 0; return }
            hit(KeyAction.CLEAR_CARD) -> { if (isNew) open(fresh(), cardFrom); return }
            hit(KeyAction.FOCUS_CALL) -> { at = 0; return }
            hit(KeyAction.FOCUS_FREQ) -> { at = 2; return }
            hit(KeyAction.FOCUS_RST_SENT) -> { at = 5; return }
            hit(KeyAction.FOCUS_RST_RCVD) -> { at = 6; return }
            hit(KeyAction.TIME_NOW) -> { fields[1].text = STAMP.format(Instant.ofEpochMilli(now())); fields[1].caret = fields[1].text.length; return }
            hit(KeyAction.SAVE_NEXT) -> { save(next = isNew); return }
            hit(KeyAction.SAVE) || k == "Ctrl+S" -> { save(next = false); return }
            hit(KeyAction.LOG_ENTER) -> { save(next = isNew); return }
        }
        when (k) {
            "Esc" -> if (fields.map { it.text } != before) askLeave = true else screen = cardFrom
            "Up", "BackTab" -> at = (at - 1 + fields.size) % fields.size
            "Down", "Tab" -> at = (at + 1) % fields.size
            "Enter" -> at = (at + 1) % fields.size
            "Ctrl+L" -> look()
            "Left" -> f.caret = (f.caret - 1).coerceAtLeast(0)
            "Right" -> f.caret = (f.caret + 1).coerceAtMost(f.text.length)
            "Home" -> f.caret = 0
            "End" -> f.caret = f.text.length
            "Backspace" -> if (f.caret > 0) { f.text = f.text.removeRange(f.caret - 1, f.caret); f.caret-- }
            "Delete" -> if (f.caret < f.text.length) f.text = f.text.removeRange(f.caret, f.caret + 1)
            else -> if (k.codePointCount(0, k.length) == 1) {
                val t = if (at == 0 || at == 4) k.uppercase() else k
                f.text = f.text.substring(0, f.caret) + t + f.text.substring(f.caret)
                f.caret += t.length
            }
        }
    }

    /** The empty fields of the card from the callbooks; what is typed stays. */
    private fun look() {
        val call = fields[0].text.trim().uppercase()
        if (call.length < 3) { message = tr("Введите позывной"); return }
        val mine = fields
        message = tr("Ищу %s в справочниках…", call)
        data.lookup(call) { f ->
            fromOther += {
                // The card may have been closed, or another one opened, while the answer was on its way.
                if (fields === mine && screen == Screen.CARD && fields[0].text.trim().equals(call, true)) {
                    if (f == null) message = tr("В справочниках нет (или учётные записи не указаны в настройках)")
                    else {
                        listOf(7 to f.first, 8 to f.second, 9 to f.third).forEach { (i, t) -> if (fields[i].text.isBlank()) { fields[i].text = t; fields[i].caret = t.length } }
                        message = tr("Данные %s получены", call)
                    }
                }
            }
        }
    }

    /** [next]: a new card opens at once, as after Enter in the window. */
    private fun save(next: Boolean) {
        val q = card ?: return
        val v = fields.map { it.text.trim() }
        fun wrong(i: Int, m: String) { at = i; message = m }
        if (v[0].length < 3) return wrong(0, tr("Введите позывной"))
        // The minute as it was keeps the seconds of the contact.
        val time = if (v[1] == before[1]) q.timeUtc else runCatching { LocalDateTime.parse(v[1], PLAIN).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            ?: return wrong(1, tr("Время: ГГГГ-ММ-ДД ЧЧ:ММ (UTC), например 2026-12-06 18:30"))
        val freq = if (v[2].isBlank()) "" else normalizeFreq(v[2])
        val ofFreq = freqMhz(freq)?.let { bandForFreq(it) }
        // A new frequency brings its band along unless the band was changed as well.
        val band = (if (ofFreq != null && v[3] == before[3]) ofFreq else v[3].lowercase()).ifBlank { return wrong(3, tr("Укажите диапазон или частоту")) }
        val mode = v[4].uppercase().ifBlank { return wrong(4, tr("Укажите вид связи")) }
        data.save(
            q.copy(
                call = v[0].uppercase(), timeUtc = time, freqMhz = freq, band = band, mode = mode, rstSent = v[5], rstRcvd = v[6],
                name = v[7], qth = v[8], locator = v[9], comment = v[10],
            ),
        )
        screen = cardFrom
        reload(q.id.takeIf { it != 0L })
        if (q.id == 0L) cursor = maxOf(0, rows.indexOfFirst { it.id == rows.maxOf { r -> r.id } })
        if (next) open(fresh(), cardFrom)
        message = if (q.id == 0L) tr("Связь с %s записана", v[0].uppercase()) else tr("Изменения сохранены")
    }

    // ---------- the screen ----------

    /** Exactly [h] lines of at most [w] characters; styles are marks of [Style], which [Terminal] turns into colours. */
    fun render(w: Int, h: Int): List<String> {
        if (w < 40 || h < 10) return List(h) { if (it == 0) tr("Окно терминала слишком маленькое").take(w) else "" }
        while (true) (fromOther.poll() ?: break)()
        val body = h - 3
        page = maxOf(1, body - 2)
        val lines = when (screen) {
            Screen.LOG -> logLines(w, body)
            Screen.CARD -> cardLines(w, body)
            Screen.SPOTS -> spotLines(w, body)
            Screen.RIG -> rigLines()
            Screen.STATS -> listOf("") + data.stats().map { "  " + clean(it).take(w - 2) }
            Screen.HELP -> helpLines(body)
        }
        val r = data.rig()
        val trx = r?.freqHz?.let { hz -> "TRX " + CatFormat.khz(hz) + " " + r.radioMode.orEmpty() + (if (r.tx == true) " TX" else "") }.orEmpty()
        val head = " QSO-LOG  ${data.myCall}  " + tr("связей: %s", all.size) + (if (query.isNotEmpty()) " · " + tr("найдено: %s", rows.size) else "")
        val clock = CLOCK.format(Instant.ofEpochMilli(now())) + " UTC "
        val right = listOf(trx, clock).filter { it.isNotBlank() }.joinToString("   ")
        val title = Style.BAR + fit(head, maxOf(0, w - right.length - 1)) + " " + right.take(w - 1) + Style.END
        val note = when {
            askDelete != null -> Style.WARN + fit(tr("Удалить связь с %s? Y — да, другая клавиша — нет", askDelete!!.call), w) + Style.END
            prompt != null -> Style.STRONG + fit(prompt!!.title + ": " + prompt!!.text.takeLast(maxOf(8, w - prompt!!.title.length - 4)) + "_", w) + Style.END
            askLeave -> Style.WARN + fit(tr("Есть изменения. Закрыть без сохранения? Y — да, другая клавиша — нет"), w) + Style.END
            message.isNotEmpty() -> Style.STRONG + fit(message, w) + Style.END
            typingQuery || query.isNotEmpty() -> fit(tr("Поиск: %s", query) + if (typingQuery) "_" else "", w)
            else -> ""
        }
        val keys = when (screen) {
            Screen.LOG -> if (typingQuery) tr("Enter — к списку   Esc — сбросить") else tr("Enter открыть  N новая  / поиск  C кластер  T трансивер  ? клавиши  Q выход")
            Screen.CARD -> tr("Tab поле  Enter записать  Ctrl+L справочники  F12 сохранить  Esc закрыть")
            Screen.SPOTS -> tr("↑↓ Enter новая связь  Esc журнал  Q выход")
            Screen.RIG -> tr("←→ частота  ↑↓ диапазон  M вид  S шаг  Esc журнал")
            Screen.HELP, Screen.STATS -> tr("Любая клавиша — назад")
        }
        return listOf(title) + lines.take(body).map { clip(it, w) } + List(maxOf(0, body - lines.size)) { "" } + note + (Style.DIM + fit(keys, w) + Style.END)
    }

    private fun logLines(w: Int, body: Int): List<String> {
        val h = body - 1
        val cols = columns(w)
        val head = Style.BAR + row(w, cols) { it.title } + Style.END
        if (rows.isEmpty()) return listOf(head, "", "  " + if (query.isEmpty()) tr("Журнал пуст. N — новая связь.") else tr("Ничего не найдено"))
        top = scroll(top, cursor, h, rows.size)
        return listOf(head) + (top until minOf(rows.size, top + h)).map { i ->
            val q = rows[i]
            pick(row(w, cols) { c -> if (c == TableColumn.COUNTRY && q.country.isBlank()) Cty.lookup(q.call)?.entity?.name.orEmpty() else c.text(q, numbers[q.id] ?: 0) }, i == cursor)
        }
    }

    /**
     * The window's columns that fit in [w], in its order, with their widths in characters: what matters least leaves
     * first; the room left goes to the names.
     */
    private fun columns(w: Int): List<Pair<TableColumn, Int>> {
        val cols = data.columns.toMutableList()
        fun need() = cols.sumOf { WIDTH.getValue(it) + 1 } + 1
        for (c in LEAVE) { if (need() <= w) break; cols.remove(c) }
        while (need() > w && cols.size > 1) cols.removeAt(cols.size - 1)
        var spare = w - need()
        val wide = cols.filter { it in STRETCH }
        return cols.map { c ->
            val more = if (c in wide) (if (c == wide.last()) spare else (w - need()) / wide.size).also { spare -= it } else 0
            c to WIDTH.getValue(c) + more
        }
    }

    private fun row(w: Int, cols: List<Pair<TableColumn, Int>>, text: (TableColumn) -> String) =
        fit(cols.joinToString(" ", prefix = " ") { (c, n) -> fit(text(c), n) }, w)

    private fun spotLines(w: Int, body: Int): List<String> {
        val list = data.spots()
        val h = body - 1
        spotCursor = spotCursor.coerceIn(0, maxOf(0, list.size - 1))
        val head = fit(" " + tr("DX-кластер") + "  " + data.cluster().ifBlank { tr("не настроен: укажите сервер в окне программы") }, w)
        val from = scroll(0, spotCursor, h, list.size)
        return listOf(Style.DIM + head + Style.END) + (from until minOf(list.size, from + h)).map { i ->
            val s = list[i]
            val t = " " + HM.format(Instant.ofEpochMilli(s.at)) + " " + String.format(java.util.Locale.ROOT, "%9.1f", s.khz) + "  " + fit(s.call, 12) + fit(s.mode, 5) + fit(s.country, 18) + " " + fit(s.mark, 16) + " " + clean(s.comment)
            pick(fit(t, w), i == spotCursor)
        }
    }

    /** The card as the window's blank: under the table, its cells in rows. */
    private fun cardLines(w: Int, body: Int): List<String> {
        val q = card ?: return emptyList()
        val title = if (q.id == 0L) tr("Новый QSO") else tr("Запись QSO")
        val call = fields[0].text.trim()
        val known = if (call.length < 3) emptyList() else all.filter { it.id != q.id && it.call.equals(call, true) }
        val repeat = known.any { it.band.equals(fields[3].text.trim(), true) && it.mode.equals(fields[4].text.trim(), true) }
        val info = listOfNotNull(
            Cty.lookup(call)?.entity?.name?.takeIf { call.length >= 3 },
            known.takeIf { it.isNotEmpty() }?.let { l -> (if (repeat) tr("Повтор") + " · " else "") + tr("Других QSO: %s", l.size) + " (" + l.map { it.band + " " + it.mode }.distinct().take(4).joinToString(", ") + ")" },
        ).joinToString(" · ")
        val blank = listOf((if (repeat) Style.WARN else Style.BAR) + fit(" $title   $info", w) + Style.END) + CARD_ROWS.flatMap { cells ->
            val room = w - 1 - cells.size
            val total = cells.sumOf { it.second }
            val widths = cells.map { (_, n) -> room * n / total }
            listOf(
                Style.DIM + fit(" " + cells.indices.joinToString(" ") { fit(fields[cells[it].first].title, widths[it]) }, w) + Style.END,
                " " + cells.indices.joinToString(" ") { cell(cells[it].first, widths[it]) },
            )
        }
        return logLines(w, maxOf(2, body - blank.size)).take(maxOf(0, body - blank.size)).let { it + List(maxOf(0, body - blank.size - it.size)) { "" } } + blank
    }

    private fun cell(i: Int, n: Int): String {
        val f = fields[i]
        if (i != at) return fit(f.text.ifEmpty { "·" }, n)
        // The part of a long text around the caret.
        val start = maxOf(0, f.caret - n + 1)
        val shown = clean(f.text) + " "
        val a = shown.substring(start, f.caret)
        val b = shown.substring(f.caret, f.caret + 1)
        val c = shown.substring(f.caret + 1).take(maxOf(0, n - a.length - 1))
        return Style.STRONG + a + Style.END + Style.PICK + b + Style.END + Style.STRONG + c + Style.END + " ".repeat(maxOf(0, n - a.length - 1 - c.length))
    }

    private fun rigLines(): List<String> {
        val r = data.rig()
        val hz = r?.freqHz ?: return listOf("", "  " + tr("Трансивер не отвечает. CAT включается в настройках окна программы."))
        return listOf(
            "", "   " + Style.STRONG + CatFormat.khz(hz) + " kHz" + Style.END + "   " + r.radioMode.orEmpty() + "   " + bandForFreq(hz / 1e6).orEmpty(), "",
            "   " + if (r.tx == true) Style.WARN + " TX " + Style.END else r.sDb?.let { db -> CatFormat.sMeter(db) + "  " + "█".repeat(((db + 54) / 4).coerceIn(0, 30)) }.orEmpty(),
            "", "   " + tr("Шаг: %s", if (step < 1000) tr("%s Гц", step) else tr("%s кГц", step / 1000)),
        )
    }

    private fun helpLines(body: Int): List<String> {
        fun k(a: KeyAction) = KeyMap.label(a, false)
        val map = listOf(
            KeyAction.NEW_QSO, KeyAction.EDIT_LAST, KeyAction.SEARCH, KeyAction.RIG_PANEL, KeyAction.DASHBOARD, KeyAction.IMPORT_ADIF, KeyAction.BACKUP, KeyAction.LOG_DELETE,
            KeyAction.LOG_ENTER, KeyAction.SPACE_NEXT, KeyAction.FOCUS_CALL, KeyAction.FOCUS_FREQ, KeyAction.FOCUS_RST_SENT, KeyAction.FOCUS_RST_RCVD, KeyAction.TIME_NOW, KeyAction.SAVE_NEXT, KeyAction.SAVE, KeyAction.CLEAR_CARD,
        ).filter { k(it).isNotBlank() }.map { "  " + fit(k(it), 20) + " " + if (it == KeyAction.DASHBOARD) tr("статистика") else it.title }
        return (listOf(
            "  " + fit("N  /  D", 20) + " " + tr("новая связь, поиск, удалить"), "  " + fit("C  T  S", 20) + " " + tr("DX-кластер, трансивер, статистика"),
            "  " + fit("I  X  B  R", 20) + " " + tr("импорт, экспорт, копия, перечитать журнал"), "  " + fit("Ctrl+L", 20) + " " + tr("имя, QTH и локатор из справочников"),
        ) + map).take(body)
    }

    private fun pick(t: String, on: Boolean) = if (on) Style.PICK + t + Style.END else t

    private fun scroll(top: Int, cursor: Int, h: Int, n: Int): Int = when {
        cursor < top -> cursor
        cursor >= top + h -> cursor - h + 1
        else -> top
    }.coerceIn(0, maxOf(0, n - h))

    companion object {
        private val ROUND = listOf(0, 5, 6)

        /** The blank's rows: the field and its share of the width. */
        private val CARD_ROWS = listOf(
            listOf(0 to 4, 2 to 4, 5 to 3, 6 to 3, 1 to 5), listOf(4 to 3, 3 to 3, 9 to 3, 7 to 5, 8 to 5), listOf(10 to 1),
        )

        private val WIDTH: Map<TableColumn, Int> = TableColumn.entries.associateWith { c ->
            when (c) {
                TableColumn.NO -> 6
                TableColumn.DATE -> 10
                TableColumn.TIME -> 5
                TableColumn.CALL, TableColumn.MY_CALL -> 11
                TableColumn.BAND -> 5
                TableColumn.FREQ -> 9
                TableColumn.MODE -> 5
                TableColumn.RST_SENT, TableColumn.RST_RCVD -> 4
                TableColumn.NAME, TableColumn.QTH -> 10
                TableColumn.COUNTRY, TableColumn.COMMENT, TableColumn.STATE, TableColumn.DISTANCE -> 12
                TableColumn.CQZ, TableColumn.ITUZ -> 3
                else -> 7
            }
        }
        private val STRETCH = setOf(TableColumn.NAME, TableColumn.QTH, TableColumn.COUNTRY, TableColumn.COMMENT)
        private val LEAVE = listOf(
            TableColumn.UPLOAD, TableColumn.COMMENT, TableColumn.QSL_SENT, TableColumn.QSL_RCVD, TableColumn.POWER, TableColumn.MY_CALL, TableColumn.ITUZ, TableColumn.CQZ, TableColumn.IOTA, TableColumn.DISTANCE,
            TableColumn.STATE, TableColumn.RDA, TableColumn.LOCATOR, TableColumn.COUNTRY, TableColumn.NO, TableColumn.QTH, TableColumn.SENT_NR, TableColumn.RCVD_NR, TableColumn.NAME,
        )
        private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC)
        private val PLAIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        private val HM = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC)
        private val CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)

        /** No control characters: a name from a file or a spot from the network must not command the terminal. */
        fun clean(s: String): String = buildString { s.forEach { append(if (it.isISOControl() || it in '\uE000'..'\uF8FF') ' ' else it) } }

        /** [line] with its style marks cut to [w] characters. */
        fun clip(line: String, w: Int): String {
            if (line.length <= w || Style.plain(line).length <= w) return line
            val out = StringBuilder()
            var n = 0
            for (c in line) { if (c in '\uE000'..'\uF8FF') out.append(c) else if (n < w) { out.append(if (n == w - 1) '…' else c); n++ } }
            return out.toString()
        }

        fun fit(s: String, w: Int): String = clean(s).let { if (it.length > w) it.take(maxOf(0, w - 1)) + (if (w > 0) "…" else "") else it.padEnd(w) }
    }

    /** Marks of a style inside a line (private-use characters, never in the text itself: see [clean]). */
    object Style {
        const val BAR = "\uE000"
        const val PICK = "\uE001"
        const val DIM = "\uE002"
        const val STRONG = "\uE003"
        const val WARN = "\uE004"
        const val END = "\uE00F"
        private val ANSI = mapOf('\uE000' to "\u001b[1;37;44m", '\uE001' to "\u001b[7m", '\uE002' to "\u001b[2m", '\uE003' to "\u001b[1m", '\uE004' to "\u001b[1;37;41m", '\uE00F' to "\u001b[0m")

        fun ansi(line: String): String = buildString { line.forEach { c -> append(ANSI[c] ?: c) } }
        fun plain(line: String): String = line.filter { it !in '\uE000'..'\uF8FF' }
    }
}
