package ru.r3xed.qsolog.ft8

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import ru.r3xed.qsolog.remote.Pcm
import ru.r3xed.qsolog.remote.Resampler
import ru.r3xed.qsolog.tr
import java.util.concurrent.Executors

/** The sound devices of a transceiver on USB. */
object Ft8Audio {
    private val USB = setOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY)
    private fun devices(c: Context, flag: Int) = c.getSystemService(AudioManager::class.java).getDevices(flag).toList()
    fun usbIn(c: Context): AudioDeviceInfo? = devices(c, AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type in USB }
    fun usbOut(c: Context): AudioDeviceInfo? = devices(c, AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in USB }
}

/** Receiving: the sound of the phone's input, or of the remote station ([push]), a slot at a time into the decoder. */
class Ft8Receiver(
    private val context: Context,
    private val ft4: Boolean,
    private val now: () -> Long,
    /** Our own transmission is in this slot: nothing to decode. */
    private val skip: (Long) -> Boolean,
    private val onDecoded: (slot: Long, List<Ft8Decode>) -> Unit,
    private val onRow: (FloatArray) -> Unit,
    private val onLevel: (Float) -> Unit,
    private val onError: (String) -> Unit,
) {
    @Volatile private var running = true
    private val buffer = Ft8Buffer()
    private val decoder = Executors.newSingleThreadExecutor { r -> Thread(r, "ft8-decode") }
    private var lastSlot = -1L
    private var row = FloatArray(0)
    private var peak = 0f
    private var rows = 0

    fun start(microphone: Boolean) { if (microphone) Thread(::record, "ft8-sound").start() }

    fun close() { running = false; decoder.shutdownNow() }

    /** 12 kHz sound that has just come. */
    fun push(x: FloatArray) {
        if (!running || x.isEmpty()) return
        val t = now()
        buffer.push(x, t)
        row += x
        while (row.size >= Ft8Spectrum.N) { onRow(Ft8Spectrum.row(row)); row = row.copyOfRange(Ft8Spectrum.N, row.size) }
        peak = maxOf(peak, Pcm.peak(x)); if (++rows % 10 == 0) { onLevel(peak); peak = 0f }
        val slot = Ft8.slotOf(t, ft4)
        if (slot != lastSlot && t - slot >= Ft8.needMs(ft4)) {
            lastSlot = slot
            if (skip(slot)) return
            val s = buffer.cut(slot, Ft8.needMs(ft4)) ?: return
            runCatching { decoder.execute { val d = Ft8Native.decode(slot, s, ft4); if (running) onDecoded(slot, d) } }
        }
    }

    @SuppressLint("MissingPermission") // Asked by the screen before the start.
    private fun record() {
        while (running) {
            var r: AudioRecord? = null
            try {
                val am = context.getSystemService(AudioManager::class.java)
                // No noise suppression and no automatic gain: they would eat the tones.
                val src = if (am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true") MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
                val rate = 48_000
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                r = AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate / 5 * 2))
                check(r.state == AudioRecord.STATE_INITIALIZED) { tr("звуковой вход не открывается") }
                val usb = Ft8Audio.usbIn(context)
                if (usb != null) r.preferredDevice = usb
                r.startRecording()
                onError("")
                val down = Resampler(rate, 12_000)
                val buf = ShortArray(1920)
                while (running) {
                    val n = r.read(buf, 0, buf.size)
                    if (n <= 0) throw IllegalStateException(tr("звук пропал"))
                    push(down.push(FloatArray(n) { buf[it] / 32768f }))
                    // The transceiver was plugged in or out: the sound is taken again from where it is now.
                    if (Ft8Audio.usbIn(context)?.id != usb?.id) break
                }
            } catch (e: Exception) {
                if (running) { onError(e.message ?: e.javaClass.simpleName); runCatching { Thread.sleep(2000) } }
            } finally {
                runCatching { r?.stop() }; runCatching { r?.release() }
            }
        }
    }
}

/**
 * One transmission: PTT on, the tones into the transceiver's USB sound, PTT off. Whatever happens PTT goes off: at the
 * end of the tones, on [stop], on an error, and from a separate guard thread when the slot's time is over.
 */
class Ft8Transmitter(private val context: Context, private val ptt: (Boolean) -> Unit) {
    @Volatile private var id = 0
    @Volatile private var track: AudioTrack? = null
    @Volatile var busy = false; private set

    /** [startInMs] from now the tones begin; PTT a little before. False: the transceiver's sound is not there. */
    fun send(tones: FloatArray, level: Float, startInMs: Long, onEnd: () -> Unit): Boolean {
        stop()
        val out = Ft8Audio.usbOut(context) ?: return false
        val me = ++id
        busy = true
        val length = tones.size * 1000L / RATE
        fun release() { if (id == me && busy) { busy = false; ptt(false); onEnd() } }
        Thread({ sleep(maxOf(0, startInMs) + length + 700); release() }, "ft8-guard").apply { isDaemon = true; start() }
        Thread({
            var t: AudioTrack? = null
            try {
                val pcm = ShortArray(tones.size) { (tones[it] * level.coerceIn(0f, 1f) * 32000).toInt().toShort() }
                t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                check(t.setPreferredDevice(out))
                t.write(pcm, 0, pcm.size)
                track = t
                sleep(startInMs - LEAD)
                if (id != me) return@Thread
                ptt(true)
                sleep(minOf(LEAD, maxOf(0, startInMs)))
                if (id != me) return@Thread
                t.play()
                // Not out of another device: pulled out of USB, the tones would go on from the phone's speaker.
                val until = System.currentTimeMillis() + length + 100
                while (id == me && System.currentTimeMillis() < until) { sleep(50); if (t.routedDevice?.let { it.id != out.id } == true) break }
            } catch (e: Exception) {
                // The guard below takes the radio off the air.
            } finally {
                runCatching { t?.stop() }; runCatching { t?.release() }
                if (track === t) track = null
                release()
            }
        }, "ft8-send").start()
        return true
    }

    /** Off the air now. */
    fun stop() {
        val was = busy
        id++
        busy = false
        runCatching { track?.pause(); track?.flush() }
        if (was) ptt(false)
    }

    private fun sleep(ms: Long) { if (ms > 0) runCatching { Thread.sleep(ms) } }

    companion object { const val RATE = 48_000; private const val LEAD = 150L }
}
