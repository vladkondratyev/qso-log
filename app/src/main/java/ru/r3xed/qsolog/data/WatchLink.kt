package ru.r3xed.qsolog.data

import android.content.Context
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import ru.r3xed.qsolog.cat.RigState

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

    /** The open app shows a contact written from the watch. */
    @Volatile var logged: ((Qso) -> Unit)? = null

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
            "/heard" -> Thread { runCatching {
                val a = answer(String(e.data).split('\n'))
                Wearable.getMessageClient(this).sendMessage(e.sourceNodeId, "/call", a.encode().toByteArray())
            } }.start()
            "/ask" -> { AirJob.refresh(applicationContext); WatchLink.push(this, AirStore.load(this)) }
            "/rig" -> runCatching { Wearable.getMessageClient(this).sendMessage(e.sourceNodeId, "/rig", WatchLink.rig?.invoke().orEmpty().toByteArray()) }
            "/tune" -> WatchLink.tune?.invoke(String(e.data))
            "/mode" -> WatchLink.mode?.invoke(String(e.data))
            "/band" -> WatchLink.band?.invoke(if (String(e.data) == "-") -1 else 1)
        }
    }

    /** Dictated words against the log, with the frequency of the radio, or of the last contact when there is no CAT. */
    private fun answer(texts: List<String>): WatchAnswer = QsoDb(this).use { db ->
        val call = SpokenCall.candidates(texts) { db.history(it).count > 0 }.firstOrNull().orEmpty()
        val h = if (call.isBlank()) emptyList() else db.history(call).all
        val rig = WatchLink.rig?.invoke().orEmpty().split('|')
        val hz = rig.getOrNull(0)?.toLongOrNull()
        val last = db.last(1).firstOrNull()
        val freq = hz?.let { RigState(freqHz = it).freqMhz } ?: last?.freqMhz.orEmpty()
        WatchAnswer(
            call, h.maxOfOrNull { it.timeUtc } ?: 0, h.size, h.firstOrNull { it.name.isNotBlank() }?.name.orEmpty(), freq,
            freq.toDoubleOrNull()?.let(::bandForFreq) ?: last?.band.orEmpty(), rig.getOrNull(1)?.takeIf { hz != null && it.isNotBlank() } ?: last?.mode.orEmpty().ifBlank { "SSB" },
        )
    }

    /** Contacts confirmed on the watch. They wait in the data layer while the phone is away and come with the app closed too. */
    override fun onDataChanged(events: com.google.android.gms.wearable.DataEventBuffer) {
        val items = events.filter { it.type == com.google.android.gms.wearable.DataEvent.TYPE_CHANGED && it.dataItem.uri.path.orEmpty().startsWith("/qso/") }
            .map { it.dataItem.uri to com.google.android.gms.wearable.DataMapItem.fromDataItem(it.dataItem).dataMap.getString("qso") }
        items.forEach { (uri, text) ->
            val w = WatchQso.decode(text)
            if (w == null || runCatching { take(w) }.isSuccess) Wearable.getDataClient(this).deleteDataItems(uri)
        }
    }

    private fun take(w: WatchQso) {
        val prefs = Settings(this)
        val s = prefs.loadPublic()
        ru.r3xed.qsolog.I18n.chosen = ru.r3xed.qsolog.I18n.fromCode(prefs.language)
        val q = w.toQso(s.myCall, s.myLocator, s.power, s.station)
        if (q == null) return DxNotify.watchNote(this, w)
        val saved = QsoDb(this).use { db ->
            if (db.exists(q)) return
            q.copy(pendingLookup = true).withDistance(s.myPosition).let { it.copy(id = db.save(it)) }
        }
        WatchLink.logged?.invoke(saved) ?: QsoDb(this).use { db ->
            val day = System.currentTimeMillis() / 86_400_000L * 86_400_000L
            AirStore.update(this) { it.copy(today = db.countSince(day), last = db.last(3).map(LastQso::of)) }
        }
    }
}
