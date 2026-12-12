package ru.r3xed.qsolog

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/** A long press on the launcher icon: a new contact, the cluster, the search — in the app's language. */
object Shortcuts {
    fun publish(c: Context) {
        fun item(id: String, title: String, icon: Int) = ShortcutInfoCompat.Builder(c, id).setShortLabel(title).setIcon(IconCompat.createWithResource(c, icon))
            .setIntent(Intent(c, MainActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("open", id)).build()
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                c, listOf(item("new", tr("Новый QSO"), R.drawable.sc_new), item("dx", tr("DX-кластер"), R.drawable.sc_dx), item("search", tr("Поиск позывного"), R.drawable.sc_search)),
            )
        }
    }
}
