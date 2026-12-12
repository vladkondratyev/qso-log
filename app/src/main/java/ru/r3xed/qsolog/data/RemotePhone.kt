package ru.r3xed.qsolog.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import ru.r3xed.qsolog.MainActivity
import ru.r3xed.qsolog.R
import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.remote.Remote
import ru.r3xed.qsolog.remote.RemoteClient
import ru.r3xed.qsolog.remote.RemoteStatus
import ru.r3xed.qsolog.tr
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/** The remote station's sound: 12 kHz frames, a tenth of a second kept in hand, at most 0.4 s behind the air. */
private class RadioSound(context: Context) {
    private val queue = ArrayBlockingQueue<ByteArray>(20)
    @Volatile private var running = true
    @Volatile var gain = 1f
    @Volatile var muted = false
    /** A phone call or another player has the sound. */
    @Volatile private var away = false
    private val am = context.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener { away = it != AudioManager.AUDIOFOCUS_GAIN && it != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK }.build()
    private val thread = Thread(::play, "remote-sound").apply { start() }

    fun push(b: ByteArray) { while (!queue.offer(b)) queue.poll() }
    fun close() { running = false; thread.interrupt(); am.abandonAudioFocusRequest(focus) }

    private fun play() {
        am.requestAudioFocus(focus)
        val min = AudioTrack.getMinBufferSize(Remote.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder().setAudioAttributes(attrs)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(Remote.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(min, Remote.FRAME * 2 * 4)).setTransferMode(AudioTrack.MODE_STREAM).build()
        try {
            t.play()
            while (running) {
                val first = queue.poll(200, TimeUnit.MILLISECONDS) ?: continue
                // After a gap a little is gathered first, or every late packet would be heard as a click.
                val until = System.currentTimeMillis() + 150
                while (queue.size < 5 && System.currentTimeMillis() < until) Thread.sleep(5)
                var b: ByteArray? = first
                while (running && b != null) {
                    t.write(shaped(b), 0, b.size)
                    b = queue.poll(60, TimeUnit.MILLISECONDS)
                }
            }
        } catch (e: InterruptedException) {
            // Closed.
        } finally {
            runCatching { t.stop() }; t.release()
        }
    }

    private fun shaped(b: ByteArray): ByteArray {
        val g = if (muted || away) 0f else gain
        if (g == 1f) return b
        val out = ByteArray(b.size)
        for (i in 0 until b.size / 2) {
            val v = (((b[2 * i + 1].toInt() shl 8) or (b[2 * i].toInt() and 0xff)) * g).toInt().coerceIn(-32768, 32767)
            out[2 * i] = v.toByte(); out[2 * i + 1] = (v shr 8).toByte()
        }
        return out
    }
}

/** "Удалённая станция" on the phone: one connection for the app; a service keeps it with the screen off. */
object RemotePhone {
    @Volatile private var client: RemoteClient? = null
    @Volatile private var sound: RadioSound? = null
    private var locks: Pair<PowerManager.WakeLock, WifiManager.WifiLock>? = null
    /** Who shows it (from the connection's thread). */
    @Volatile var listener: ((RemoteStatus) -> Unit)? = null
    @Volatile var status: RemoteStatus = RemoteStatus.Off; private set

    val active: Boolean get() = client != null
    /** The same sound for FT8. */
    @Volatile var tap: ((ByteArray) -> Unit)? = null

    /**
     * A socket of the Wi-Fi (or a cable): when the home network has no internet Android prefers the mobile one, where
     * the computer is not to be found.
     */
    private fun homeSocket(c: Context): java.net.Socket {
        val cm = c.getSystemService(android.net.ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val home = cm.allNetworks.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.let { it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) } == true
        }
        return home?.socketFactory?.createSocket() ?: java.net.Socket()
    }

    @Synchronized
    fun start(c: Context, address: String, code: String, gain: Float, muted: Boolean) {
        stop(c)
        val app = c.applicationContext
        val s = RadioSound(app).also { it.gain = gain; it.muted = muted }
        sound = s
        lateinit var cl: RemoteClient
        cl = RemoteClient(address, code, Build.MODEL, { st ->
            if (client === cl) { status = st; if (st is RemoteStatus.Failed) stop(app, st) else listener?.invoke(st) }
        }, { b -> s.push(b); tap?.invoke(b) }, log = { android.util.Log.w("QSO-LOG", "remote: $it") }, newSocket = { homeSocket(app) })
        client = cl
        @Suppress("DEPRECATION")
        locks = runCatching {
            val w = app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qsolog:remote").apply { acquire(12 * 3_600_000L) }
            val f = app.getSystemService(WifiManager::class.java).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "qsolog:remote").apply { acquire() }
            w to f
        }.getOrNull()
        runCatching { ContextCompat.startForegroundService(app, Intent(app, RemoteService::class.java)) }
        cl.start()
    }

    @Synchronized
    fun stop(c: Context, last: RemoteStatus = RemoteStatus.Off) {
        val was = client
        client = null
        was?.stop()
        sound?.close(); sound = null
        locks?.let { (w, f) -> runCatching { w.release() }; runCatching { f.release() } }
        locks = null
        // Only a service that has started is stopped: one still starting sees that there is nothing to keep and ends
        // itself (stopped from outside before its notification, it would bring the app down).
        RemoteService.running?.stopSelf()
        if (was != null) { status = last; listener?.invoke(last) }
    }

    fun send(cmd: CatCommand) { client?.send(cmd) }
    fun volume(gain: Float, muted: Boolean) { sound?.let { it.gain = gain; it.muted = muted } }
}

class RemoteService : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onDestroy() { running = null; super.onDestroy() }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val n = note()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7302, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(7302, n)
        running = this
        if (i?.action == "stop") RemotePhone.stop(this)
        if (!RemotePhone.active) stopSelf()
        return START_NOT_STICKY
    }

    private fun note(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("remote", tr("Удалённая станция"), NotificationManager.IMPORTANCE_LOW))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 21, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).setAction("remote").putExtra("open", "remote"), flags)
        val stop = PendingIntent.getService(this, 22, Intent(this, RemoteService::class.java).setAction("stop"), flags)
        return NotificationCompat.Builder(this, "remote").setSmallIcon(R.drawable.ic_stat_dx).setContentTitle(tr("Удалённая станция"))
            .setContentText(tr("Слушаю трансивер")).setContentIntent(open).addAction(0, tr("Отключиться"), stop).setOngoing(true).build()
    }

    companion object { @Volatile var running: RemoteService? = null }
}
