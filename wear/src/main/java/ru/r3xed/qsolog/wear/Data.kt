package ru.r3xed.qsolog.wear

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import ru.r3xed.qsolog.data.Air

/** What the watch shows: from the phone, or the conditions fetched by the watch itself when the phone is away. */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("air", Context.MODE_PRIVATE)
    var air by mutableStateOf<Air?>(null); private set

    fun load(c: Context): Air = air ?: Air.decode(prefs(c).getString("air", null)).also { air = it }

    fun save(c: Context, new: Air) {
        // The phone's copy may be older than the conditions the watch has fetched itself.
        val old = load(c)
        val a = if (new.at >= old.at) new else new.copy(sfi = old.sfi, a = old.a, k = old.k, bands = old.bands, at = old.at)
        air = a
        prefs(c).edit().putString("air", a.encode()).apply()
        TileService.getUpdater(c).requestUpdate(AirTile::class.java)
    }

    /** Asks the phone, then, when the conditions are over an hour old, the service. Not on the main thread. */
    fun refresh(c: Context) {
        ask(c, "/ask")
        Thread.sleep(3000)
        val old = load(c)
        if (System.currentTimeMillis() - old.at > Air.PERIOD)
            runCatching { Air.fetch("QSO-LOG/${BuildConfig.VERSION_NAME} (Wear OS)", old) }.getOrNull()?.let { save(c, it) }
    }

    /** A confirmed contact: the data layer keeps it while the phone is away and delivers it later, once. */
    fun log(c: Context, q: ru.r3xed.qsolog.data.WatchQso): Boolean = runCatching {
        val r = com.google.android.gms.wearable.PutDataMapRequest.create("/qso/" + q.uid).apply { dataMap.putString("qso", q.encode()) }
        com.google.android.gms.tasks.Tasks.await(Wearable.getDataClient(c).putDataItem(r.asPutDataRequest().setUrgent()), 5, java.util.concurrent.TimeUnit.SECONDS)
    }.isSuccess

    /** Contacts the phone has not taken yet. */
    fun waiting(c: Context): Int = runCatching {
        val b = com.google.android.gms.tasks.Tasks.await(Wearable.getDataClient(c).dataItems, 3, java.util.concurrent.TimeUnit.SECONDS)
        try { b.count { it.uri.path.orEmpty().startsWith("/qso/") } } finally { b.release() }
    }.getOrDefault(0)

    /** True when a phone with QSO-LOG is near. Not on the main thread. */
    fun ask(c: Context, path: String, data: String = ""): Boolean = runCatching {
        val nodes = com.google.android.gms.tasks.Tasks.await(Wearable.getNodeClient(c).connectedNodes, 3, java.util.concurrent.TimeUnit.SECONDS)
        nodes.forEach { Wearable.getMessageClient(c).sendMessage(it.id, path, data.toByteArray()) }
        nodes.isNotEmpty()
    }.getOrDefault(false)
}

class AirListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == "/air" }
            .forEach { e -> DataMapItem.fromDataItem(e.dataItem).dataMap.getString("air")?.let { Store.save(this, Air.decode(it)) } }
    }
}

/** "Назовите позывной": a double vibration every [minutes] until stopped, with the screen off too. */
class CallTimer : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val m = minutes(c)
        if (m == 0) return
        c.getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 200, 350), -1))
        start(c, m)
    }

    companion object {
        private fun prefs(c: Context) = c.getSharedPreferences("timer", Context.MODE_PRIVATE)
        fun minutes(c: Context) = prefs(c).getInt("minutes", 0)
        fun next(c: Context) = prefs(c).getLong("next", 0)
        private fun intent(c: Context) = PendingIntent.getBroadcast(c, 1, Intent(c, CallTimer::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun start(c: Context, minutes: Int) {
            val at = System.currentTimeMillis() + minutes * 60_000L
            prefs(c).edit().putInt("minutes", minutes).putLong("next", at).commit()
            val am = c.getSystemService(AlarmManager::class.java)
            val show = PendingIntent.getActivity(c, 2, Intent(c, WatchActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), intent(c)) }
                .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c)) }
        }

        fun stop(c: Context) {
            prefs(c).edit().putInt("minutes", 0).commit()
            c.getSystemService(AlarmManager::class.java).cancel(intent(c))
        }
    }
}
