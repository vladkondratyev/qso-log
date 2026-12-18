package ru.r3xed.qsolog.ft8

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.Settings
import ru.r3xed.qsolog.SoundInput
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.remote.Pcm
import ru.r3xed.qsolog.tr
import java.awt.image.BufferedImage
import java.util.concurrent.Executors

/** The sound cut into the turns of FT8 (15 s) or FT4 (7.5 s); each goes to the decoder as soon as its signals are over. */
class Ft8Slots(
    private val ft4: Boolean,
    private val now: () -> Long,
    private val decode: (Long, FloatArray, Boolean) -> List<Ft8Decode> = Ft8Native::decode,
    private val onDecoded: (Long, List<Ft8Decode>) -> Unit,
) {
    @Volatile private var running = true
    private val buffer = Ft8Buffer()
    private val decoder = Executors.newSingleThreadExecutor { r -> Thread(r, "ft8-decode").apply { isDaemon = true; priority = Thread.MIN_PRIORITY + 1 } }
    private var lastSlot = -1L

    /** 12 kHz sound that has just come. */
    fun push(x: FloatArray) {
        if (!running || x.isEmpty()) return
        val t = now()
        buffer.push(x, t)
        val slot = Ft8.slotOf(t, ft4)
        if (slot == lastSlot || t - slot < Ft8.needMs(ft4)) return
        lastSlot = slot
        val s = buffer.cut(slot, Ft8.needMs(ft4)) ?: return
        runCatching { decoder.execute { val d = decode(slot, s, ft4); if (running) onDecoded(slot, d) } }
    }

    fun close() { running = false; decoder.shutdownNow() }
}

/** "FT8 / FT4" on the computer: receiving only. Works while its section is open. */
class Ft8Desktop(private val state: AppState, private val prefs: Settings) {
    data class Row(val d: Ft8Decode, val mark: DxMark)

    var ft4 by mutableStateOf(prefs.text("ft8_ft4") == "true"); private set
    val rows = mutableStateListOf<Row>()
    var picked by mutableStateOf<Ft8Decode?>(null)
    var running by mutableStateOf(false); private set
    var error by mutableStateOf(""); private set
    var level by mutableStateOf(0f); private set
    /** Our clock's correction; kept for the session. */
    var clockMs by mutableStateOf(0L); private set
    var clockError by mutableStateOf<Int?>(null); private set
    var slotPart by mutableStateOf(0f); private set
    var waterfall by mutableStateOf<ImageBitmap?>(null); private set

    /** The risks were read and accepted on this computer ([Ft8Risks.VERSION]: a changed text is shown again). */
    var risksOk by mutableStateOf(prefs.text(Ft8Risks.KEY) == Ft8Risks.VERSION); private set

    private var slots: Ft8Slots? = null
    private var input: SoundInput? = null
    private var clock: Job? = null

    fun now() = System.currentTimeMillis() + clockMs

    fun acceptRisks() { prefs.putText(Ft8Risks.KEY, Ft8Risks.VERSION); risksOk = true; start() }

    fun start() {
        if (running || !risksOk) return
        Ft8Native.problem?.let { error = it; return }
        running = true
        error = ""
        val mode = ft4
        lateinit var s: Ft8Slots
        s = Ft8Slots(mode, ::now) { slot, d -> state.scope.launch { if (slots === s) decoded(d, mode) } }
        slots = s
        val taps = { x: FloatArray -> s.push(x); picture(x, s) }
        val r = state.remote
        when {
            System.getProperty("qsolog.demo") != null -> Unit
            r.device.isBlank() -> error = tr("выберите вход")
            // The phone listens through this computer: one program cannot open the input twice, the same sound goes here too.
            r.on -> r.tap = taps
            else -> {
                lateinit var inp: SoundInput
                inp = SoundInput(r.device, taps) { e -> state.scope.launch { if (input === inp) { error = e; if (e.isNotEmpty()) level = 0f } } }
                input = inp
                inp.start()
            }
        }
        clock = state.scope.launch {
            while (isActive) {
                val t = now()
                slotPart = (t - Ft8.slotOf(t, ft4)).toFloat() / Ft8.slotMs(ft4)
                delay(250)
            }
        }
    }

    fun stop() {
        running = false
        state.remote.tap = null
        input?.stop(); input = null
        slots?.close(); slots = null
        clock?.cancel(); clock = null
        level = 0f
    }

    fun restart() { if (running) { stop(); start() } }

    fun changeMode(v: Boolean) {
        if (v == ft4) return
        val on = running
        stop()
        ft4 = v; prefs.putText("ft8_ft4", v.toString())
        rows.clear(); picked = null; clockError = null
        if (on) start()
    }

    /** Signals come late by [clockError]: our clock is that much ahead. */
    fun fixClock() { clockError?.let { clockMs -= it; clockError = null } }

    internal fun decoded(d: List<Ft8Decode>, mode: Boolean) {
        rows.addAll(0, d.map { Row(it, state.ft8Mark(it, mode)) })
        while (rows.size > 400) rows.removeAt(rows.lastIndex)
        clockError = Ft8.clockError(d)?.takeIf { Math.abs(it) >= 400 }
    }

    // ---------- the waterfall and the level ----------

    private var row = FloatArray(0)
    private var peak = 0f
    private var frames = 0
    private var floor = Float.NaN
    private val pixels = IntArray(Ft8Spectrum.BINS * ROWS)

    private fun picture(x: FloatArray, from: Ft8Slots) {
        peak = maxOf(peak, Pcm.peak(x))
        if (++frames % 15 == 0) { val p = peak; peak = 0f; state.scope.launch { if (slots === from) level = p } }
        row += x
        if (row.size < Ft8Spectrum.N) return
        while (row.size >= Ft8Spectrum.N) { draw(Ft8Spectrum.row(row)); row = row.copyOfRange(Ft8Spectrum.N, row.size) }
        val img = BufferedImage(Ft8Spectrum.BINS, ROWS, BufferedImage.TYPE_INT_ARGB).apply { setRGB(0, 0, width, height, pixels, 0, width) }.toComposeImageBitmap()
        state.scope.launch { if (slots === from) waterfall = img }
    }

    /** A made-up band for the pictures of the README: the stations' real sound through the real decoder. */
    internal fun demo() {
        val r = java.util.Random(7)
        val texts = listOf("CQ R9DEMO LO88" to 620, "CQ JA1DEM PM95" to 1040, "UA3DEM DL1DEM -07" to 1410, "R1DEMO IK2DEM JN45" to 1830, "CQ DX VK3DEM QF22" to 2260, "OH2DEM SP5DEM RR73" to 2620)
        val x = FloatArray(180_000) { (r.nextGaussian() * 0.03).toFloat() }
        texts.forEachIndexed { i, (t, hz) -> Ft8Native.sound(t, hz, false, 12_000)?.forEachIndexed { n, v -> if (6_000 + n < x.size) x[6_000 + n] += v * (0.012f + 0.011f * (i * 5 % 6)) } }
        val s = slots ?: return
        for (i in x.indices step 1200) picture(x.copyOfRange(i, i + 1200), s)
        error = ""
        decoded(Ft8Native.decode(Ft8.slotOf(now(), false), x, false), false)
    }

    private fun draw(r: FloatArray) {
        val mid = r.copyOfRange(40, 500).also { it.sort() }[230]
        floor = if (floor.isNaN()) mid else floor + (mid - floor) * 0.1f
        System.arraycopy(pixels, 0, pixels, Ft8Spectrum.BINS, pixels.size - Ft8Spectrum.BINS)
        for (i in r.indices) {
            val v = ((r[i] - floor + 3) / 35).coerceIn(0f, 1f)
            val red = (255 * (v * 2 - 0.9f).coerceIn(0f, 1f)).toInt(); val g = (255 * (v * 1.7f - 0.35f).coerceIn(0f, 1f)).toInt(); val b = (60 + 195 * (v * 2.2f).coerceIn(0f, 1f) * (1 - v * 0.6f)).toInt().coerceIn(0, 255)
            pixels[i] = (0xff shl 24) or (red shl 16) or (g shl 8) or b
        }
    }

    companion object { const val ROWS = 90 }
}

/** What can go wrong when the computer is joined to a transceiver: read and accepted before FT8 first starts. */
object Ft8Risks {
    const val KEY = "ft8_risks"
    const val VERSION = "1"

    val intro: String get() = tr("В этом разделе QSO-LOG только принимает: включать передачу он не умеет. Но компьютер соединён с трансивером, поэтому прочитайте, что может случиться.")

    val items: List<Pair<String, String>> get() = listOf(
        tr("Порча оборудования") to tr("Выход на динамик или наушники, перепутанные контакты, разность потенциалов между корпусами и наводки от антенны могут испортить звуковую карту, порт USB, компьютер или трансивер. Берите звук с USB или линейного выхода, подключайте при выключенном питании, соедините корпуса с заземлением. В грозу отключайте антенну."),
        tr("Случайная передача") to tr("Некоторые трансиверы и кабели сами переходят на передачу, когда программа открывает COM-порт (линии RTS и DTR) или когда включён VOX. Выключите VOX, проверьте настройки порта. Первый раз подключайтесь на малой мощности и с эквивалентом антенны, в трансивере включите ограничение времени передачи (TOT)."),
        tr("Звуки компьютера в эфире") to tr("Если звуковая карта трансивера выбрана в системе для вывода звука, в эфир могут уйти музыка и звуки уведомлений. Для вывода звука в системе выберите динамики компьютера."),
        tr("Другие программы") to tr("WSJT-X, JTDX и SDR-программы занимают тот же COM-порт и ту же звуковую карту. Запущенные вместе, они мешают друг другу, и трансивер может получить чужую команду."),
        tr("Ошибки приёма") to tr("Декодер пропускает часть станций и изредка выдаёт позывной, которого не было. Частота берётся из CAT, время — из часов компьютера: часы должны идти точно. Проверяйте связь, прежде чем записать её в журнал."),
        tr("Правила связи") to tr("Частоты, мощность и виды связи, разрешённые вашей лицензией, программа не проверяет."),
        tr("Испытательная функция") to tr("Приём FT8 и FT4 на компьютере новый и проверен не на всех системах и трансиверах. Программа бесплатная и даётся «как есть», без гарантий. За подключение, настройку, работу в эфире и возможный ущерб отвечает владелец станции."),
    )
}
