package ru.r3xed.qsolog.wear

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders as L
import androidx.wear.protolayout.ModifiersBuilders as M
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import ru.r3xed.qsolog.data.Air
import ru.r3xed.qsolog.tr

/** The "Эфир" tile: a swipe from the watch face shows the indices, the bands and today's contacts. */
class AirTile : TileService() {
    override fun onTileRequest(r: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val a = Store.load(this)
        // Asked in the background; what comes redraws the tile.
        if (System.currentTimeMillis() - a.at > Air.PERIOD) { val app = applicationContext; Thread { runCatching { Store.refresh(app) } }.start() }
        return Futures.immediateFuture(
            TileBuilders.Tile.Builder().setResourcesVersion("1").setFreshnessIntervalMillis(Air.PERIOD)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(a))).build(),
        )
    }

    override fun onTileResourcesRequest(r: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("1").build())

    private fun text(t: String, size: Float, color: Long = 0xFFFFFFFF, bold: Boolean = false) = L.Text.Builder().setText(t).setFontStyle(
        L.FontStyle.Builder().setSize(sp(size)).setColor(argb(color.toInt())).setWeight(if (bold) L.FONT_WEIGHT_BOLD else L.FONT_WEIGHT_NORMAL).build(),
    ).build()

    private fun gap(w: Float, h: Float) = L.Spacer.Builder().setWidth(dp(w)).setHeight(dp(h)).build()

    private fun layout(a: Air): L.LayoutElement {
        val col = L.Column.Builder().setHorizontalAlignment(L.HORIZONTAL_ALIGN_CENTER).addContent(text("QSO-LOG", 12f, 0xFF7CC4F5, true)).addContent(gap(1f, 4f))
        if (a.at == 0L) col.addContent(text(tr("Прохождение загружается…"), 13f, 0xFF9FB0BF))
        else {
            col.addContent(text("SFI ${a.sfi}  A ${a.a}  K ${a.k}", 16f, bold = true)).addContent(gap(1f, 5f))
            a.bands.forEach { b ->
                col.addContent(
                    L.Row.Builder().setVerticalAlignment(L.VERTICAL_ALIGN_CENTER)
                        .addContent(L.Box.Builder().setWidth(dp(66f)).setHorizontalAlignment(L.HORIZONTAL_ALIGN_START).addContent(text(b.bands.replace("m-", "–"), 14f)).build())
                        .addContent(text("●", 16f, GRADES.getValue(Air.grade(b.day)))).addContent(gap(8f, 1f)).addContent(text("●", 16f, GRADES.getValue(Air.grade(b.night)))).build(),
                )
            }
        }
        col.addContent(gap(1f, 5f)).addContent(text(tr("Сегодня: %s QSO", a.today), 13f))
        val open = M.Clickable.Builder().setId("open").setOnClick(
            ActionBuilders.LaunchAction.Builder().setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder().setPackageName(packageName).setClassName(WatchActivity::class.java.name).build(),
            ).build(),
        ).build()
        return L.Box.Builder().setWidth(expand()).setHeight(expand()).setModifiers(M.Modifiers.Builder().setClickable(open).build()).addContent(col.build()).build()
    }
}
