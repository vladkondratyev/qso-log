package ru.r3xed.qsolog

import ru.r3xed.qsolog.remote.Pcm
import ru.r3xed.qsolog.remote.Remote
import ru.r3xed.qsolog.remote.Resampler
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine

/**
 * How a sound input is wired, as far as its name tells. [USB] and [VIRTUAL] inputs have no analogue plug to mix up;
 * for the others the user is told which jack of the transceiver is safe.
 */
enum class SoundKind(val wired: Boolean) {
    USB(false), VIRTUAL(false), LINE(true), OTHER(true), MIC(true);

    companion object {
        private val VIRTUAL_RE = Regex("blackhole|vb-audio|voicemeeter|virtual|cable output|loopback|soundflower|^monitor of|stereo mix|стерео микшер", RegexOption.IGNORE_CASE)
        private val USB_RE = Regex("\\busb\\b|audio codec", RegexOption.IGNORE_CASE)
        private val LINE_RE = Regex("\\bline\\b|\\bline[- ]?in\\b|\\baux|лин(ейный|\\.)? ?вход", RegexOption.IGNORE_CASE)
        private val MIC_RE = Regex("\\bmic\\b|microphone|микрофон", RegexOption.IGNORE_CASE)

        /** Windows calls a transceiver's input "Микрофон (USB Audio CODEC)", so USB is looked for before the microphone. */
        fun of(name: String, description: String = ""): SoundKind = "$name $description".let { s ->
            when {
                VIRTUAL_RE.containsMatchIn(name) -> VIRTUAL
                USB_RE.containsMatchIn(s) -> USB
                LINE_RE.containsMatchIn(name) -> LINE
                MIC_RE.containsMatchIn(name) -> MIC
                else -> OTHER
            }
        }
    }
}

data class SoundSource(val name: String, val kind: SoundKind)

/** The radio's sound from a sound input of this computer, in 20 ms frames at [Remote.RATE]. */
class SoundInput(private val device: String, private val onFrame: (FloatArray) -> Unit, private val onError: (String) -> Unit) {
    @Volatile private var running = false
    @Volatile private var line: TargetDataLine? = null

    fun start() { if (!running) { running = true; Thread(::loop, "radio-sound").apply { isDaemon = true; start() } } }
    fun stop() { running = false; runCatching { line?.stop(); line?.close() } }

    private fun loop() {
        while (running) {
            try {
                val (l, f) = open(); line = l
                if (!running) { l.close(); return }
                l.start()
                onError("")
                val r = Resampler(f.sampleRate.toInt(), Remote.RATE)
                val buf = ByteArray(f.frameSize * (f.sampleRate.toInt() / 50))
                var rest = FloatArray(0)
                while (running) {
                    val n = l.read(buf, 0, buf.size)
                    if (n <= 0) break
                    rest += r.push(Pcm.toMono(buf, n, f.channels))
                    while (rest.size >= Remote.FRAME) { onFrame(rest.copyOf(Remote.FRAME)); rest = rest.copyOfRange(Remote.FRAME, rest.size) }
                }
                l.close()
                if (running) throw IllegalStateException(tr("звук пропал"))
            } catch (e: Exception) {
                if (running) { onError(e.message ?: e.javaClass.simpleName); runCatching { Thread.sleep(3000) } }
            }
        }
    }

    private fun open(): Pair<TargetDataLine, AudioFormat> {
        val mixer = AudioSystem.getMixerInfo().firstOrNull { it.name == device && takesSound(it) }
            ?: throw IllegalStateException(tr("нет звукового входа «%s»", device))
        for (f in FORMATS) {
            val info = DataLine.Info(TargetDataLine::class.java, f)
            val l = runCatching { AudioSystem.getMixer(mixer).getLine(info) as TargetDataLine }.getOrNull() ?: continue
            if (runCatching { l.open(f, f.frameSize * (f.sampleRate.toInt() / 10)) }.isSuccess) return l to f
        }
        throw IllegalStateException(tr("звуковой вход не открывается: занят или нет разрешения на микрофон"))
    }

    companion object {
        private val FORMATS = listOf(48_000f to 1, 48_000f to 2, 44_100f to 1, 44_100f to 2).map { (r, c) -> AudioFormat(r, 16, c, true, false) }
        private fun takesSound(m: javax.sound.sampled.Mixer.Info) = runCatching {
            AudioSystem.getMixer(m).targetLineInfo.any { it.lineClass == TargetDataLine::class.java }
        }.getOrDefault(false)

        /** "Whatever the system listens to" on macOS and Windows: usually the microphone. Linux's "default" stays, there it may be the only one free. */
        private val DEFAULT_RE = Regex("^(default audio device|primary sound capture driver|первичный драйвер записи.*)$", RegexOption.IGNORE_CASE)

        /** The inputs, USB first. */
        fun devices(): List<SoundSource> = AudioSystem.getMixerInfo().filter { !DEFAULT_RE.matches(it.name.trim()) && takesSound(it) }
            .map { SoundSource(it.name, SoundKind.of(it.name, it.description.orEmpty())) }.distinctBy { it.name }.sortedBy { it.kind }
    }
}
