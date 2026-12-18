package ru.r3xed.qsolog

import ru.r3xed.qsolog.cat.RigState
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.ui.TableColumn
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TuiTest {
    private fun at(d: Int, h: Int) = LocalDateTime.of(2026, 12, d, h, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val log = mutableListOf(
        Qso(id = 1, call = "R1DEMO", timeUtc = at(1, 10), band = "20m", mode = "CW", freqMhz = "14.025", rstSent = "599", rstRcvd = "579", name = "Иван", qth = "Калуга"),
        Qso(id = 2, call = "DL2DEMO", timeUtc = at(2, 10), band = "40m", mode = "SSB", name = "Hans\u001b[2J", qth = "Berlin"),
        Qso(id = 3, call = "R3DEMO", timeUtc = at(3, 10), band = "20m", mode = "FT8"),
    )
    private var rigNow: RigState? = null
    private var tuned: Long? = null
    private val now = at(18, 12)
    private val data = object : TuiData {
        override val myCall = "UA3DEMO"
        override val columns = TableColumn.DEFAULT
        override val lastBand = "20m"
        override val lastMode = "CW"
        override fun log() = log.toList()
        override fun save(q: Qso) { if (q.id == 0L) log += q.copy(id = log.maxOf { it.id } + 1) else log[log.indexOfFirst { it.id == q.id }] = q }
        override fun delete(id: Long) { log.removeAll { it.id == id } }
        override fun rig() = rigNow
        override fun spots() = listOf(TuiSpot(now, "JA1DEMO", 21025.0, "CW", "Japan", "НОВАЯ СТРАНА", "up 2"))
        override fun cluster() = "demo"
        override fun lookup(call: String, done: (Triple<String, String, String>?) -> Unit) = done(Triple("Пётр", "Тула", "KO84"))
        override fun tune(hz: Long) { tuned = hz }
        override fun mode(mode: String) {}
        override fun stats() = listOf("3")
        override fun import(path: String) = "in $path"
        override fun export(path: String) = "out $path"
        override fun backup() = "copy"
    }
    private lateinit var t: Tui
    private fun keys(vararg k: String) = k.forEach(t::key)
    private fun type(s: String) = s.forEach { t.key(it.toString()) }
    private fun text(w: Int = 100, h: Int = 30) = t.render(w, h).joinToString("\n") { Tui.Style.plain(it) }

    @BeforeTest fun start() { I18n.chosen = Lang.RU; t = Tui(data) { now } }

    @Test
    fun everyScreenFitsTheTerminal() {
        for ((w, h) in listOf(80 to 24, 132 to 43, 40 to 10, 60 to 12, 20 to 5)) for (open in listOf(emptyList(), listOf("n"), listOf("Enter"), listOf("c"), listOf("t"), listOf("s"), listOf("?"), listOf("d"), listOf("i"))) {
            t = Tui(data) { now }
            open.forEach(t::key)
            val lines = t.render(w, h)
            assertEquals(h, lines.size, "$w×$h $open")
            lines.forEach { assertTrue(Tui.Style.plain(it).length <= w, "$w×$h $open: ${Tui.Style.plain(it)}") }
        }
    }

    @Test
    fun cursorStartsAtTheNewestAndMoves() {
        keys("Up", "Enter")
        assertTrue("DL2DEMO" in text())
        keys("Esc", "Home", "d", "y")
        assertEquals(listOf(2L, 3L), log.map { it.id })
        keys("End", "d", "x")
        assertEquals(2, log.size)
    }

    @Test
    fun searchNarrowsTheTable() {
        type("/калуга"); keys("Enter")
        assertTrue("R1DEMO" in text()); assertFalse("R3DEMO" in text())
        keys("Esc")
        assertTrue("R3DEMO" in text())
    }

    @Test
    fun newContactWithTheWindowsKeys() {
        rigNow = RigState(freqHz = 7_012_300, radioMode = "CW", tx = false)
        keys("Ctrl+N"); type("r5demo"); keys(" ", " ", "Backspace", "Backspace", "Backspace"); type("559"); keys("Ctrl+L")
        text()
        keys("Enter")
        val q = log.last()
        assertEquals(listOf("R5DEMO", "40m", "CW", "7.0123", "599", "559", "Пётр", "Тула"), listOf(q.call, q.band, q.mode, q.freqMhz, q.rstSent, q.rstRcvd, q.name, q.qth))
        assertEquals(now, q.timeUtc)
        // Enter on a new card opens the next one, empty: Esc closes it without a question.
        keys("Esc", "Up")
        assertTrue("R5DEMO" in text())
    }

    @Test
    fun editingKeepsTheRestAndAsksBeforeLosingChanges() {
        keys("Home", "Enter", "F3", "End"); type("5"); keys("Esc", "n")
        assertEquals("14.025", log[0].freqMhz)
        keys("F12")
        assertEquals("14.0255", log[0].freqMhz)
        assertEquals(at(1, 10), log[0].timeUtc)
    }

    @Test
    fun badCardIsNotSaved() {
        keys("n", "Enter")
        assertEquals(3, log.size)
        type("R7DEMO"); keys("Tab", "Backspace", "Backspace"); keys("F12")
        assertEquals(3, log.size)
        assertTrue("ГГГГ-ММ-ДД" in text())
    }

    @Test
    fun spotOpensACard() {
        keys("c")
        assertTrue("НОВАЯ СТРАНА" in text())
        keys("Enter", "F12")
        assertEquals(listOf("JA1DEMO", "15m", "21.025"), log.last().let { listOf(it.call, it.band, it.freqMhz) })
    }

    @Test
    fun radioIsTunedButNotOnTransmit() {
        rigNow = RigState(freqHz = 14_025_050, radioMode = "CW", tx = false)
        keys("Ctrl+T", "Right")
        assertEquals(14_025_100, tuned)
        tuned = null
        rigNow = rigNow!!.copy(tx = true)
        keys("Right", "Up")
        assertNull(tuned)
    }

    @Test
    fun textFromTheLogCannotCommandTheTerminal() {
        assertTrue(t.render(100, 30).none { '\u001b' in it })
    }

    @Test
    fun keysOfTheTerminal() {
        fun d(vararg b: Int) = b.iterator().let { i -> Terminal.decode(i.next()) { if (i.hasNext()) i.next() else null } }
        assertEquals("Up", d(27, '['.code, 'A'.code))
        assertEquals("F2", d(27, 'O'.code, 'Q'.code))
        assertEquals("F5", d(27, '['.code, '1'.code, '5'.code, '~'.code))
        assertEquals("F1", d(27, '['.code, '['.code, 'A'.code))
        assertEquals("Esc", d(27))
        assertEquals("Alt+W", d(27, 'w'.code))
        assertEquals("Ctrl+S", d(19))
        assertEquals("ж", "ж".toByteArray().map { it.toInt() and 0xff }.toIntArray().let { d(*it) })
        assertNull(d(0xC3))
    }
}
