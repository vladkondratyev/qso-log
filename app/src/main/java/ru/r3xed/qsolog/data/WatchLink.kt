package ru.r3xed.qsolog.data

import android.content.Context
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

/**
 * QSO-LOG on a Wear OS watch: it gets "Эфир" ([Air]) by itself and, while its radio page is open, the transceiver's
 * state. Through Google Play services; a phone without them simply has no watch.
 */
object WatchLink {
    /** The open app answers about the radio: "hz|mode|s|tx", blank without one; and changes the band. */
    @Volatile var rig: (() -> String)? = null
    @Volatile var band: ((Int) -> Unit)? = null
    /** The watch's wheel: the frequency asked, in Hz; and its mode button: the log's mode. Never transmit. */
    @Volatile var tune: ((String) -> Unit)? = null
    @Volatile var mode: ((String) -> Unit)? = null

    fun push(c: Context, air: Air) {
        runCatching {
            val r = PutDataMapRequest.create("/air").apply { dataMap.putString("air", air.encode()); dataMap.putLong("sent", System.currentTimeMillis()) }
            Wearable.getDataClient(c.applicationContext).putDataItem(r.asPutDataRequest().setUrgent())
        }
    }
}

class WatchService : WearableListenerService() {
    override fun onMessageReceived(e: MessageEvent) {
        when (e.path) {
            // The watch was opened: fresh conditions, the rest as it is.
            "/ask" -> { AirJob.refresh(applicationContext); WatchLink.push(this, AirStore.load(this)) }
            "/rig" -> runCatching { Wearable.getMessageClient(this).sendMessage(e.sourceNodeId, "/rig", WatchLink.rig?.invoke().orEmpty().toByteArray()) }
            "/tune" -> WatchLink.tune?.invoke(String(e.data))
            "/mode" -> WatchLink.mode?.invoke(String(e.data))
            "/band" -> WatchLink.band?.invoke(if (String(e.data) == "-") -1 else 1)
        }
    }
}
