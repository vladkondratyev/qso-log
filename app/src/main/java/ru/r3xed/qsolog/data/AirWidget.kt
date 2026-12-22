package ru.r3xed.qsolog.data

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import ru.r3xed.qsolog.BuildConfig
import ru.r3xed.qsolog.I18n
import ru.r3xed.qsolog.MainActivity
import ru.r3xed.qsolog.R
import ru.r3xed.qsolog.tr

/** The last [Air] on this phone: the app, the widget's job and the watch share it. */
object AirStore {
    private fun prefs(c: Context) = c.getSharedPreferences("air", Context.MODE_PRIVATE)
    fun load(c: Context): Air = Air.decode(prefs(c).getString("air", null))

    @Synchronized
    fun update(c: Context, change: (Air) -> Air): Air {
        val old = load(c)
        val new = change(old)
        if (new != old) {
            prefs(c).edit().putString("air", new.encode()).commit()
            AirWidget.redraw(c)
            WatchLink.push(c, new)
        }
        return new
    }
}

/** The "Эфир" widget: UTC, SFI / A / K, the bands by day and night, today's contacts, "+ QSO". */
class AirWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { draw(c, m, it) }
        AirJob.schedule(c)
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle?) = draw(c, m, id)

    companion object {
        fun redraw(c: Context) {
            val m = AppWidgetManager.getInstance(c) ?: return
            m.getAppWidgetIds(ComponentName(c, AirWidget::class.java)).forEach { draw(c, m, it) }
        }

        private val CELLS = listOf(
            Triple(R.id.b1, R.id.d1, R.id.n1), Triple(R.id.b2, R.id.d2, R.id.n2), Triple(R.id.b3, R.id.d3, R.id.n3), Triple(R.id.b4, R.id.d4, R.id.n4),
        )
        private val DOTS = mapOf(2 to R.drawable.dot_good, 1 to R.drawable.dot_fair, 0 to R.drawable.dot_poor, -1 to R.drawable.dot_none)

        private val HM = java.time.format.DateTimeFormatter.ofPattern("HH:mm").withZone(java.time.ZoneOffset.UTC)

        private fun open(c: Context, what: String, code: Int, qso: Long = 0) = PendingIntent.getActivity(
            c, code, Intent(c, MainActivity::class.java).setAction("ru.r3xed.qsolog.$what").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("open", what).putExtra("qso", qso),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun draw(c: Context, m: AppWidgetManager, id: Int) {
            I18n.chosen = I18n.fromCode(Settings(c).language)
            val air = AirStore.load(c)
            val v = RemoteViews(c.packageName, R.layout.widget_air)
            // The day changes at 00:00 UTC, whether the app runs or not: the log itself is asked.
            val today = runCatching { QsoDb(c).use { it.countSince(System.currentTimeMillis() / 86_400_000L * 86_400_000L) } }.getOrDefault(air.today)
            v.setTextViewText(R.id.today, tr("Сегодня: %s QSO", today))
            v.setTextViewText(R.id.sun, if (air.at == 0L) tr("Прохождение загружается…") else "SFI ${air.sfi}   A ${air.a}   K ${air.k}")
            val height = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val small = height < 96
            v.setViewVisibility(R.id.credit, if (height >= 125 && air.at > 0) View.VISIBLE else View.GONE)
            // Three lines of the log where the widget is tall enough (about 4×3).
            val last = if (height < 190) emptyList() else runCatching { QsoDb(c).use { it.last(3) } }.getOrDefault(emptyList())
            listOf(R.id.q1, R.id.q2, R.id.q3).forEachIndexed { i, row ->
                val q = last.getOrNull(i)
                v.setViewVisibility(row, if (q == null) View.GONE else View.VISIBLE)
                if (q != null) {
                    val t = HM.format(java.time.Instant.ofEpochMilli(q.timeUtc))
                    v.setTextViewText(row, listOf(t, q.call, q.band, q.mode, if (Swl.isSwl(q)) "SWL" else "").filter { it.isNotBlank() }.joinToString("  "))
                    v.setOnClickPendingIntent(row, open(c, "qso", 20 + i, q.id))
                }
            }
            v.setViewVisibility(R.id.bands, if (small || air.bands.isEmpty()) View.GONE else View.VISIBLE)
            v.setTextViewText(R.id.day, tr("день"))
            v.setTextViewText(R.id.night, tr("ночь"))
            CELLS.forEachIndexed { i, (b, d, n) ->
                val x = air.bands.getOrNull(i)
                v.setTextViewText(b, x?.bands?.replace("m-", "–").orEmpty())
                v.setImageViewResource(d, DOTS.getValue(Air.grade(x?.day.orEmpty())))
                v.setImageViewResource(n, DOTS.getValue(Air.grade(x?.night.orEmpty())))
            }
            v.setTextViewText(R.id.add, "+ QSO")
            v.setOnClickPendingIntent(R.id.add, open(c, "new", 11))
            v.setOnClickPendingIntent(R.id.root, open(c, "log", 12))
            m.updateAppWidget(id, v)
        }
    }
}

/** Asks hamqsl.com for the conditions, at most once an hour, while there is a widget or a watch to show them. */
class AirJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        Thread {
            refresh(applicationContext)
            jobFinished(p, false)
        }.start()
        return true
    }

    override fun onStopJob(p: JobParameters) = true

    companion object {
        fun refresh(c: Context) {
            val old = AirStore.load(c)
            if (System.currentTimeMillis() - old.at < Air.PERIOD) return
            val new = runCatching { Air.fetch("QSO-LOG/${BuildConfig.VERSION_NAME} (Android)", old) }.getOrNull() ?: return
            AirStore.update(c) { it.copy(sfi = new.sfi, a = new.a, k = new.k, bands = new.bands, at = new.at) }
        }

        fun schedule(c: Context) {
            if (System.currentTimeMillis() - AirStore.load(c).at < Air.PERIOD) return
            val job = JobInfo.Builder(7310, ComponentName(c, AirJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build()
            runCatching { c.getSystemService(JobScheduler::class.java).schedule(job) }
        }
    }
}
