package ru.r3xed.qsolog.ft8

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.data.RemotePhone
import ru.r3xed.qsolog.remote.Pcm
import ru.r3xed.qsolog.tr

/** "FT8 / FT4" of the phone: what the screen shows and the buttons do. Works while the screen is open. */
class Ft8Model(private val vm: AppViewModel, private val context: Context) {
    data class Row(val d: Ft8Decode, val mark: DxMark)

    private val main = Handler(Looper.getMainLooper())
    var ft4 by mutableStateOf(vm.prefText("ft8_ft4") == "true"); private set
    val rows = mutableStateListOf<Row>()
    var picked by mutableStateOf<Ft8Decode?>(null)
    var running by mutableStateOf(false); private set
    var error by mutableStateOf(""); private set
    var level by mutableStateOf(0f); private set
    /** The tones of our signal in the passband, Hz. */
    var txHz by mutableStateOf(vm.prefText("ft8_tx_hz").toIntOrNull() ?: 1500); private set
    var txLevel by mutableStateOf(vm.prefText("ft8_tx_level").toFloatOrNull() ?: 0.3f); private set
    /** Our clock's correction; kept for the session. */
    var clockMs by mutableStateOf(0L); private set
    var clockError by mutableStateOf<Int?>(null); private set
    /** "Передача" is switched on by hand each time the screen opens. */
    var armed by mutableStateOf(false); private set
    var sending by mutableStateOf(false); private set
    /** What goes out next, and to whom: the sequence's state for the screen. */
    var next by mutableStateOf(""); private set
    var slotPart by mutableStateOf(0f); private set
    val waterfall: Bitmap = Bitmap.createBitmap(Ft8Spectrum.BINS, ROWS, Bitmap.Config.ARGB_8888)
    var waterfallTick by mutableStateOf(0); private set

    private var receiver: Ft8Receiver? = null
    private val sender = Ft8Transmitter(context) { vm.ft8Ptt(it) }
    private var seq: Ft8Sequence? = null
    private var evenTurn = true
    @Volatile private var sentSlot = -1L

    fun now() = System.currentTimeMillis() + clockMs

    /** Why transmitting is impossible now; null — possible. */
    fun txProblem(): String? = when {
        RemotePhone.active -> tr("Удалённая станция только слушает.")
        vm.settings.myCall.isBlank() -> tr("Укажите свой позывной в настройках.")
        !vm.rigControllable -> tr("Передачу включает CAT: подключите трансивер к телефону и включите CAT в настройках.")
        Ft8Audio.usbOut(context) == null -> tr("Нет USB-звука трансивера: звук пошёл бы в динамик телефона.")
        else -> null
    }

    fun start() {
        if (running) return
        running = true
        error = ""
        val remote = RemotePhone.active
        lateinit var r: Ft8Receiver
        r = Ft8Receiver(context, ft4, ::now, { it == sentSlot },
            { slot, d -> main.post { if (receiver === r) decoded(slot, d) } },
            { row -> main.post { if (receiver === r) draw(row) } },
            { l -> main.post { if (receiver === r) level = l } },
            { e -> main.post { if (receiver === r) error = e } })
        receiver = r
        if (remote) RemotePhone.tap = { b -> r.push(Pcm.toMono(b, b.size, 1)) }
        r.start(microphone = !remote)
        main.post(clock)
    }

    /** The screen is closed or the app is behind another: no receiving and, above all, no transmitting. */
    fun stop() {
        halt()
        armed = false
        running = false
        RemotePhone.tap = null
        receiver?.close(); receiver = null
        main.removeCallbacks(clock)
        level = 0f
    }

    fun changeMode(v: Boolean) { if (v == ft4) return; val on = running; stop(); ft4 = v; vm.putPrefText("ft8_ft4", v.toString()); rows.clear(); picked = null; if (on) start() }
    fun changeTxHz(hz: Int) { txHz = hz.coerceIn(200, 2800); vm.putPrefText("ft8_tx_hz", txHz.toString()) }
    fun changeTxLevel(v: Float) { txLevel = v; vm.putPrefText("ft8_tx_level", v.toString()) }
    /** Signals come late by [clockError]: our clock is that much ahead. */
    fun fixClock() { clockError?.let { clockMs -= it; clockError = null } }
    fun arm(on: Boolean) { if (on && txProblem() != null) return; armed = on; if (!on) halt() }

    private fun sequence(): Ft8Sequence {
        val my = vm.settings.myCall.trim().uppercase()
        seq?.takeIf { it.my == my }?.let { return it }
        return Ft8Sequence(my, vm.settings.myLocator) { c -> main.post { vm.logFt8(c, ft4, txHz) } }.also { seq = it }
    }

    /** Our turn is the one the station does not transmit in. */
    fun answer(d: Ft8Decode) {
        if (!armed) return
        sequence().answer(d)
        evenTurn = !Ft8.even(d.slotMs, ft4)
        show()
    }

    fun cq() {
        if (!armed) return
        sequence().cq()
        evenTurn = Ft8.even(Ft8.slotOf(now(), ft4) + Ft8.slotMs(ft4), ft4)
        show()
    }

    /** "Стоп": off the air at once. */
    fun halt() { seq?.stop(); sender.stop(); sending = false; show() }

    private fun show() { next = seq?.text.orEmpty() }

    private fun decoded(slot: Long, d: List<Ft8Decode>) {
        rows.addAll(0, d.map { Row(it, vm.ft8Mark(it, ft4)) })
        while (rows.size > 400) rows.removeAt(rows.lastIndex)
        clockError = Ft8.clockError(d)?.takeIf { Math.abs(it) >= 400 }
        val s = seq ?: return
        if (Ft8.even(slot, ft4) != evenTurn) { s.heard(d); show() }
    }

    private val clock = object : Runnable {
        override fun run() {
            if (!running) return
            val t = now(); val slot = Ft8.slotOf(t, ft4); val len = Ft8.slotMs(ft4)
            slotPart = (t - slot).toFloat() / len
            // A little before our turn: the message is made from what has been heard by then.
            val ours = slot + len
            if (armed && !sender.busy && sentSlot < ours && ours - t <= 250 && Ft8.even(ours, ft4) == evenTurn) transmit(ours)
            main.postDelayed(this, 50)
        }
    }

    private fun transmit(slot: Long) {
        val s = seq ?: return
        val text = s.text ?: return
        txProblem()?.let { vm.say(it); arm(false); return }
        val tones = Ft8Native.sound(text, txHz, ft4, Ft8Transmitter.RATE)
        if (tones == null) { vm.say(tr("Сообщение «%s» в FT8 не передать: сложный позывной.", text)); halt(); return }
        sentSlot = slot
        if (!sender.send(tones, txLevel, slot + 500 - now()) { main.post { sending = false } }) { arm(false); return }
        sending = true
        next = text
        s.sent()
        if (s.gaveUp) vm.say(tr("Ответа нет, передача остановлена."))
        main.postDelayed({ if (!sending) show() }, Ft8.slotMs(ft4))
    }

    private val pixels = IntArray(Ft8Spectrum.BINS * ROWS)
    private var floor = -40f

    private fun draw(row: FloatArray) {
        val mid = row.copyOfRange(40, 500).also { it.sort() }[230]
        floor += (mid - floor) * 0.1f
        System.arraycopy(pixels, 0, pixels, Ft8Spectrum.BINS, pixels.size - Ft8Spectrum.BINS)
        for (i in row.indices) {
            val v = ((row[i] - floor + 3) / 35).coerceIn(0f, 1f)
            val r = (255 * (v * 2 - 0.9f).coerceIn(0f, 1f)).toInt(); val g = (255 * (v * 1.7f - 0.35f).coerceIn(0f, 1f)).toInt(); val b = (60 + 195 * (v * 2.2f).coerceIn(0f, 1f) * (1 - v * 0.6f)).toInt().coerceIn(0, 255)
            pixels[i] = (0xff shl 24) or (r shl 16) or (g shl 8) or b
        }
        waterfall.setPixels(pixels, 0, Ft8Spectrum.BINS, 0, 0, Ft8Spectrum.BINS, ROWS)
        waterfallTick++
    }

    companion object { const val ROWS = 90 }
}
