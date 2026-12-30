package ru.r3xed.qsolog.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import ru.r3xed.qsolog.MainActivity
import ru.r3xed.qsolog.R
import ru.r3xed.qsolog.tr

/**
 * The transceiver stays connected while QSO-LOG is in the background or the screen is locked (a user's report,
 * 20.12.2026: an IC-705 lost after a minute and found again only after many tries). Android otherwise lets the process
 * sleep, Wi-Fi doze and the radio's session drop. Runs only while the app is not in sight and CAT is on.
 */
class CatKeepService : Service() {
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val rig = intent?.getStringExtra("rig").orEmpty()
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, tr("Трансивер в фоне"), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 31, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_dx)
            .setContentTitle(tr("Трансивер на связи") + if (rig.isBlank()) "" else ": $rig")
            .setContentText(tr("QSO-LOG держит CAT, пока свёрнут"))
            .setContentIntent(open).setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) else startForeground(ID, n)
        } catch (e: Exception) {
            // Not allowed now (started too late from the background): nothing is held.
            waiting = 0
            stopSelf()
            return START_NOT_STICKY
        }
        if (waiting > 0) waiting--
        if (stopAsked && waiting == 0) {
            // The user was back (or the app closed) before the service got here: only now may it go.
            stopAsked = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (wake == null) wake = runCatching {
            getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qsolog:cat").apply { setReferenceCounted(false); acquire(12 * 3_600_000L) }
        }.getOrNull()
        @Suppress("DEPRECATION")
        if (wifi == null) wifi = runCatching {
            (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "qsolog:cat").apply { setReferenceCounted(false); acquire() }
        }.getOrNull()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { wake?.release() }
        runCatching { wifi?.release() }
        wake = null
        wifi = null
        waiting = 0
        stopAsked = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "cat_keep"
        private const val ID = 7320

        /**
         * Starts asked for and not yet in the foreground. Android closes the app when a service is stopped between
         * startForegroundService and startForeground (GitHub #23, #27): such a stop waits for it. Main thread only.
         */
        private var waiting = 0
        private var stopAsked = false

        fun start(c: Context, rig: String) {
            val i = Intent(c, CatKeepService::class.java).putExtra("rig", rig)
            stopAsked = false
            waiting++
            runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
                .onFailure { waiting-- }
        }

        fun stop(c: Context) {
            if (waiting > 0) { stopAsked = true; return }
            runCatching { c.stopService(Intent(c, CatKeepService::class.java)) }
        }
    }
}
