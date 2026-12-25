package ru.r3xed.qsolog.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ru.r3xed.qsolog.MainActivity
import ru.r3xed.qsolog.R
import ru.r3xed.qsolog.tr

/** DX cluster notifications: spots worth telling about, and the service that keeps the app on in the background. */
object DxNotify {
    private const val CHANNEL_SPOTS = "dx_spots"
    private const val CHANNEL_SERVICE = "dx_service"
    const val SERVICE_ID = 7301

    /** The open app tunes the transceiver to a spot (Hz, the log's mode); null while it is not running. */
    @Volatile var tune: ((Long, String) -> Unit)? = null

    private fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_SPOTS, tr("DX-кластер: споты"), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CHANNEL_SERVICE, tr("DX-кластер в фоне"), NotificationManager.IMPORTANCE_LOW))
    }

    private fun open(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("open", "dx"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** [rig] — the spot when a transceiver is there to be tuned: a button for it, which a paired watch shows as well. */
    fun show(ctx: Context, text: String, id: Int, rig: DxSpot? = null) {
        channels(ctx)
        val n = NotificationCompat.Builder(ctx, CHANNEL_SPOTS)
            .setSmallIcon(R.drawable.ic_stat_dx)
            .setContentTitle(tr("DX-кластер"))
            .setContentText(text)
            .setContentIntent(open(ctx))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply {
                if (rig != null) addAction(R.drawable.ic_stat_dx, tr("На частоту"), PendingIntent.getBroadcast(
                    ctx, id, Intent(ctx, DxTune::class.java).putExtra("hz", rig.hz).putExtra("mode", rig.mode).putExtra("id", id),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ))
            }
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (e: SecurityException) {
            // Notifications not allowed (Android 13+): nothing to show.
        }
    }

    /** Dictated on the watch and not understood: a notification that opens a new card with the words. */
    fun watchNote(ctx: Context, w: WatchQso) {
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("watch", tr("Записи с часов"), NotificationManager.IMPORTANCE_DEFAULT))
        val id = w.uid.hashCode()
        val go = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("open", "note").putExtra("heard", w.heard).putExtra("at", w.timeUtc),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, "watch").setSmallIcon(R.drawable.ic_stat_dx).setContentTitle(tr("С часов: позывной не разобран"))
            .setContentText(w.heard).setContentIntent(go).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (e: SecurityException) { /* not allowed (Android 13+) */ }
    }

    fun serviceNotification(ctx: Context): Notification {
        channels(ctx)
        return NotificationCompat.Builder(ctx, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_dx)
            .setContentTitle(tr("DX-кластер на связи"))
            .setContentText(tr("Уведомления о спотах приходят, пока QSO-LOG в фоне"))
            .setContentIntent(open(ctx))
            .setOngoing(true)
            .build()
    }

    fun startService(ctx: Context) {
        val i = Intent(ctx, DxService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (e: Exception) {
            // Not allowed to start from the background right now: it starts with the next spot seen in front.
        }
    }

    fun stopService(ctx: Context) {
        ctx.stopService(Intent(ctx, DxService::class.java))
    }
}

/** "На частоту" under a spot's notification. */
class DxTune : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        DxNotify.tune?.invoke(i.getLongExtra("hz", 0), i.getStringExtra("mode").orEmpty())
        NotificationManagerCompat.from(c).cancel(i.getIntExtra("id", 0))
    }
}

/** Holds the app's process while DX cluster notifications in the background are on; the connection is the app's. */
class DxService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = DxNotify.serviceNotification(this)
        if (Build.VERSION.SDK_INT >= 29) startForeground(DxNotify.SERVICE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(DxNotify.SERVICE_ID, n)
        return START_NOT_STICKY
    }
}
