package ru.r3xed.qsolog.ui

import ru.r3xed.qsolog.tr
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.MAP_LAYER_SOURCE
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.menu.MapChips
import ru.r3xed.qsolog.data.MapFilter
import ru.r3xed.qsolog.data.MapStation

/** Map of every station in the log. Tapping a point opens the latest contact with that callsign. */
@Composable
fun MapScreen(vm: AppViewModel) {
    BackHandler { vm.screen = Screen.Log }
    val x = LocalExtra.current
    val filter = vm.mapFilter
    val contacts = remember(vm.allQsos, filter) { filter.contacts(vm.allQsos) }
    val stations = remember(contacts) { MapFilter.stations(contacts) }
    val withoutPosition = remember(contacts) { contacts.filter { it.lat == null || it.lon == null }.map { it.call }.distinct().size }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.screen = Screen.Log }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад"), Modifier.size(30.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(tr("Карта QSO"), style = MaterialTheme.typography.headlineSmall)
                Text(
                    (if (filter.on) tr("позывных на карте: %s", stations.size) else tr("связи скрыты")) + if (withoutPosition > 0) tr(" · без координат: %s", withoutPosition) else "",
                    style = MaterialTheme.typography.bodyMedium, color = x.muted,
                )
            }
            MapChipsButton(vm.mapChips, vm::changeMapChips)
        }
        // Layers: DX cluster spots (by the country's centre) and the grey line (the day/night border, now).
        // Conditions as layers too: MUF of the ionosondes, D-RAP absorption, the aurora, who heard my callsign.
        androidx.compose.runtime.LaunchedEffect(vm.mapLayers) { if (vm.mapLayers.isNotEmpty()) vm.refreshPropagation(vm.mapLayers.flatMap { MAP_LAYER_SOURCE.getValue(it) }.toSet()) }
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            vm.mapSatellite?.let { s -> FilterChip(selected = true, onClick = { vm.mapSatellite = null }, label = { Text(tr("Спутник %s", s.title) + " ✕") }) }
            vm.mapChips.forEach { id ->
                when (id) {
                    MapChips.CONTACTS -> MapContactsChip(filter, stations.size, vm.allQsos, vm::changeMapFilter)
                    MapChips.SPOTS -> FilterChip(selected = vm.mapSpots, onClick = { vm.changeMapSpots(!vm.mapSpots) }, label = { Text(MapChips.title(id) + if (vm.mapSpots) " · ${vm.dxSpots.size}" else "") })
                    MapChips.GREY -> FilterChip(selected = vm.mapGreyLine, onClick = { vm.changeMapGreyLine(!vm.mapGreyLine) }, label = { Text(MapChips.title(id)) })
                    else -> FilterChip(selected = id in vm.mapLayers, onClick = { vm.toggleMapLayer(id) }, label = { Text(MapChips.title(id)) })
                }
            }
        }
        if (vm.mapSpots && vm.dxSpots.isEmpty()) Text(
            tr("Спотов пока нет: откройте вкладку «Кластер» — споты приходят, пока он на связи."),
            style = MaterialTheme.typography.bodyMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (filter.on && !filter.active && stations.isEmpty() && !(vm.mapSpots && vm.dxSpots.isNotEmpty()) && vm.mapLayers.isEmpty() && vm.mapSatellite == null) {
                Text(
                    tr("В логе пока нет связей с известным QTH. Точки появятся, когда QRZ.ru вернёт координаты абонента или вы впишете его локатор."),
                    style = MaterialTheme.typography.bodyLarge, color = x.muted,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
            } else {
                StationsMap(vm, stations)
            }
        }
    }
}

private const val SAT_COLOR = 0xFF8A2BA8.toInt()

@Composable
private fun StationsMap(vm: AppViewModel, stations: List<MapStation>) {
    val context = LocalContext.current
    // Map tiles stay light in the dark theme too, so labels keep dark fills with white text.
    val accent = 0xFF0A5C8A.toInt()
    val dark = 0xFF14202B.toInt()
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 2.0
            fillViewport()
            outlineProvider = android.view.ViewOutlineProvider.BOUNDS
            clipToOutline = true
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            // Remember the view so returning from a card shows the same place.
            vm.mapPosition = Triple(map.mapCenter.latitude, map.mapCenter.longitude, map.zoomLevelDouble)
            map.onPause()
            map.onDetach()
        }
    }
    // The grey line moves: redrawn every minute.
    val tickState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(vm.mapGreyLine) {
        while (vm.mapGreyLine) { kotlinx.coroutines.delay(60_000); tickState.longValue = System.currentTimeMillis() }
    }
    val tick = tickState.longValue
    val spots = if (vm.mapSpots) vm.dxSpots else emptyList()
    val grey = vm.mapGreyLine
    val layers = vm.mapLayers
    val prop = vm.prop
    val me = vm.settings.myPosition
    val myCall = vm.settings.myCall
    // The log's contacts first: the MUF and the spots are drawn over them, my station on top of all.
    // A satellite chosen in «Спутники»: its track of an orbit and where it is now.
    val sat = vm.mapSatellite
    var satNow by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(sat) { while (sat != null) { satNow = System.currentTimeMillis(); kotlinx.coroutines.delay(10_000) } }
    val satLines = remember(sat, satNow / 60_000) { sat?.let { ru.r3xed.qsolog.data.Satellites.track(it, satNow - 10 * 60_000, satNow + 90 * 60_000) }.orEmpty() }
    val satAt = remember(sat, satNow) { sat?.under(satNow) }
    val labels = remember(stations, spots, layers, prop, me, myCall, satAt) {
        buildList {
            stations.forEach { st -> add(MapLabel(GeoPoint(st.latest.lat!!, st.latest.lon!!), st.label, accent) { vm.edit(st.latest, from = Screen.Map) }) }
            // MUF of the ionosondes: a label with the value, coloured by it.
            if ("muf" in layers) prop.ionosondes.filter { it.confidence >= 25 }.forEach { io ->
                add(MapLabel(GeoPoint(io.point.lat, io.point.lon), "%.0f".format(io.mufMhz) + " " + tr("МГц"), mufColor(io.mufMhz)))
            }
            // Spots: one per callsign (the newest), at the centre of its country, in the colour of the "new" marks.
            spots.distinctBy { it.call }.forEach { s ->
                val e = ru.r3xed.qsolog.data.Cty.lookup(s.call)?.entity ?: return@forEach
                add(MapLabel(GeoPoint(e.lat, e.lon), s.call + " " + (s.band ?: ""), 0xFFB07000.toInt()) { vm.openDxCluster() })
            }
            satAt?.let { add(MapLabel(GeoPoint(it.lat, it.lon), sat!!.title, SAT_COLOR) { vm.openSatellites() }) }
            me?.let { add(MapLabel(GeoPoint(it.lat, it.lon), myCall.ifBlank { tr("Я") }, dark, home = true)) }
        }
    }
    // The view is placed once: new spots must not take the map away from where it was moved to.
    val placed = remember { booleanArrayOf(false) }
    AndroidView(factory = { map }, modifier = Modifier.fillMaxSize().clipToBounds(), update = { v ->
        v.overlays.clear()
        // Grid layers (D-RAP absorption, aurora) and the paths to whoever heard my callsign, drawn in one overlay.
        val cells = buildList {
            if ("drap" in layers) prop.drap.filter { it.value >= 3 }.forEach { add(Triple(it, 4.0 to 2.0, android.graphics.Color.argb((40 + it.value * 5).toInt().coerceAtMost(200), 220, 40, 30))) }
            if ("aurora" in layers) prop.aurora.forEach { add(Triple(it, 3.0 to 2.0, android.graphics.Color.argb((30 + it.value * 2).toInt().coerceAtMost(200), 30, 200, 90))) }
        }
        val heard = if ("heard" in layers && me != null) prop.heard.mapNotNull { r -> ru.r3xed.qsolog.data.Geo.locatorToLatLon(r.receiverLocator)?.let { it to (r.band ?: "") } } else emptyList()
        if (cells.isNotEmpty() || heard.isNotEmpty()) v.overlays.add(object : org.osmdroid.views.overlay.Overlay() {
            override fun draw(c: android.graphics.Canvas, mv: MapView, shadow: Boolean) {
                if (shadow) return
                val pj = mv.projection
                val paint = android.graphics.Paint()
                val a = android.graphics.Point(); val b = android.graphics.Point()
                cells.forEach { (cell, size, color) ->
                    pj.toPixels(GeoPoint(cell.lat + size.second / 2, cell.lon - size.first / 2), a)
                    pj.toPixels(GeoPoint(cell.lat - size.second / 2, cell.lon + size.first / 2), b)
                    paint.color = color
                    c.drawRect(a.x.toFloat(), a.y.toFloat(), b.x.toFloat(), b.y.toFloat(), paint)
                }
                if (heard.isNotEmpty() && me != null) {
                    paint.strokeWidth = 4f; paint.style = android.graphics.Paint.Style.STROKE
                    pj.toPixels(GeoPoint(me.lat, me.lon), a)
                    heard.forEach { (p, band) ->
                        pj.toPixels(GeoPoint(p.lat, p.lon), b)
                        paint.color = bandColor(band)
                        c.drawLine(a.x.toFloat(), a.y.toFloat(), b.x.toFloat(), b.y.toFloat(), paint)
                        paint.style = android.graphics.Paint.Style.FILL
                        c.drawCircle(b.x.toFloat(), b.y.toFloat(), 9f, paint)
                        paint.style = android.graphics.Paint.Style.STROKE
                    }
                }
            }
        })
        satLines.filter { it.size > 1 }.forEach { l ->
            v.overlays.add(org.osmdroid.views.overlay.Polyline(v).apply {
                setPoints(l.map { GeoPoint(it.lat, it.lon) })
                outlinePaint.color = SAT_COLOR
                outlinePaint.strokeWidth = 6f
                infoWindow = null
                setOnClickListener { _, _, _ -> false }
            })
        }
        if (grey) v.overlays.add(org.osmdroid.views.overlay.Polygon(v).apply {
            points = ru.r3xed.qsolog.data.Sun.night(tick).map { GeoPoint(it.lat.coerceIn(-85.0, 85.0), it.lon) }
            fillPaint.color = 0x55101820
            outlinePaint.color = 0x99101820.toInt()
            outlinePaint.strokeWidth = 2f
            setOnClickListener { _, _, _ -> false }
            infoWindow = null
        })
        v.overlays.add(LabelsOverlay(v.context, labels))
        if (!placed[0]) {
            placed[0] = true
            val saved = vm.mapPosition
            if (saved != null) {
                v.controller.setZoom(saved.third)
                v.controller.setCenter(GeoPoint(saved.first, saved.second))
            } else fitPoints(v, stations.map { GeoPoint(it.latest.lat!!, it.latest.lon!!) } + listOfNotNull(me?.let { GeoPoint(it.lat, it.lon) }))
        }
        v.invalidate()
    })
}

/**
 * Shows all of [points]; with none, the whole world. BoundingBox.fromGeoPoints gives ±1.8e308 for an empty list, and
 * osmdroid then brings the longitude back by 360° at a time for ever: the app froze and Android closed it (3.6.1).
 */
private fun fitPoints(v: MapView, points: List<GeoPoint>) {
    when (points.size) {
        0 -> { v.controller.setZoom(v.minZoomLevel); v.controller.setCenter(GeoPoint(25.0, 15.0)) }
        1 -> { v.controller.setZoom(6.0); v.controller.setCenter(points[0]) }
        else -> {
            val box = BoundingBox.fromGeoPointsSafe(points).increaseByScale(1.3f)
            if (v.width > 0) v.zoomToBoundingBox(box, false)
            else v.addOnFirstLayoutListener { _, _, _, _, _ -> v.zoomToBoundingBox(box, false) }
        }
    }
}

/** A point of [PointsMap]: a label, its colour (starred entries stand out) and what a tap does. */
class MapPoint(val pos: ru.r3xed.qsolog.data.LatLon, val label: String, val starred: Boolean, val onClick: () -> Unit)

/** Labelled points (the search history) with my station; the view fits them all. */
@Composable
fun PointsMap(points: List<MapPoint>, me: ru.r3xed.qsolog.data.LatLon?, myCall: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val accent = 0xFF0A5C8A.toInt()
    val star = 0xFFB07000.toInt()
    val dark = 0xFF14202B.toInt()
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            // Not fillViewport(): stations on every continent must fit the width of a phone, even if the world
            // is then shorter than the view.
            isTilesScaledToDpi = true
            val tiles = MapView.getTileSystem()
            setScrollableAreaLimitLatitude(tiles.maxLatitude, tiles.minLatitude, 0)
            addOnFirstLayoutListener { _, _, _, _, _ ->
                minZoomLevel = maxOf(0.0, kotlin.math.ln(width / (256.0 * resources.displayMetrics.density)) / kotlin.math.ln(2.0))
            }
            outlineProvider = android.view.ViewOutlineProvider.BOUNDS
            clipToOutline = true
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    AndroidView(factory = { map }, modifier = modifier.clipToBounds(), update = { v ->
        v.overlays.clear()
        // Starred last, so they are drawn above the others.
        val labels = points.sortedBy { it.starred }.map { pt ->
            MapLabel(GeoPoint(pt.pos.lat, pt.pos.lon), if (pt.starred) "★ ${pt.label}" else pt.label, if (pt.starred) star else accent) { pt.onClick() }
        } + listOfNotNull(me?.let { MapLabel(GeoPoint(it.lat, it.lon), myCall.ifBlank { tr("Я") }, dark, home = true) })
        v.overlays.add(LabelsOverlay(v.context, labels))
        fitPoints(v, labels.map { it.at })
        v.invalidate()
    })
}

/** A callsign (or a value) at a point of the map; [home]: my own station, a larger target (rings). */
private class MapLabel(val at: GeoPoint, val text: String, val color: Int, val home: Boolean = false, val onClick: (() -> Unit)? = null)

/**
 * All the labels in one layer, drawn straight on the map and only where it is seen: a picture per callsign took
 * megabytes for a big log and was made anew with every spot. With more than [CROWD] in sight, a label that would lie
 * on another one is left out (its dot stays); zooming in brings it back.
 */
private class LabelsOverlay(context: Context, private val labels: List<MapLabel>) : org.osmdroid.views.overlay.Overlay() {
    private val d = context.resources.displayMetrics.density
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 16 * d
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    private val ascent = text.fontMetrics.ascent
    private val boxH = text.fontMetrics.descent - ascent + 10 * d
    private val widths = FloatArray(labels.size) { -1f }
    private val pt = android.graphics.Point()

    private fun dot(l: MapLabel) = (if (l.home) 11 else 7) * d
    private fun width(i: Int): Float { if (widths[i] < 0) widths[i] = text.measureText(labels[i].text) + 16 * d; return widths[i] }

    /** The label's box above its dot, whose centre is at [x], [y]. */
    private fun box(i: Int, x: Float, y: Float): RectF {
        val w = width(i); val bottom = y - dot(labels[i]) - 4 * d
        return RectF(x - w / 2, bottom - boxH, x + w / 2, bottom)
    }

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        val pj = map.projection
        val view = pj.intrinsicScreenRect
        val seen = ArrayList<Triple<Int, Float, Float>>()
        val margin = 120 * d
        labels.forEachIndexed { i, l ->
            pj.toPixels(l.at, pt)
            if (pt.x > view.left - margin && pt.x < view.right + margin && pt.y > view.top - margin && pt.y < view.bottom + margin) seen += Triple(i, pt.x.toFloat(), pt.y.toFloat())
        }
        val crowded = seen.size > CROWD
        // From the last (the most important) to the first, taking places on a grid of the label's own height.
        val taken = HashSet<Long>()
        val shown = if (!crowded) null else BooleanArray(labels.size).also { out ->
            for (k in seen.indices.reversed()) {
                val (i, x, y) = seen[k]
                val b = box(i, x, y)
                val cells = buildList {
                    for (gx in Math.floorDiv(b.left.toInt(), boxH.toInt())..Math.floorDiv(b.right.toInt(), boxH.toInt()))
                        for (gy in Math.floorDiv(b.top.toInt(), boxH.toInt())..Math.floorDiv(b.bottom.toInt(), boxH.toInt())) add(gx.toLong() shl 32 or (gy.toLong() and 0xffffffffL))
                }
                if (labels[i].home || cells.none { it in taken }) { out[i] = true; taken += cells }
            }
        }
        seen.forEach { (i, x, y) ->
            val l = labels[i]
            val r = dot(l)
            fill.color = l.color
            c.drawCircle(x, y, r + 2 * d, white)
            c.drawCircle(x, y, r, fill)
            if (l.home) { c.drawCircle(x, y, r * 0.62f, white); c.drawCircle(x, y, r * 0.34f, fill) }
            if (shown == null || shown[i]) {
                val b = box(i, x, y)
                c.drawRoundRect(b, 8 * d, 8 * d, fill)
                c.drawText(l.text, b.left + 8 * d, b.top + 5 * d - ascent, text)
            }
        }
    }

    /** A tap on a dot or its label; the topmost wins. */
    override fun onSingleTapConfirmed(e: android.view.MotionEvent, map: MapView): Boolean {
        val pj = map.projection
        // Where the finger is, in the pixels the labels are drawn in (the map may be turned or being zoomed).
        val at = pj.unrotateAndScalePoint(e.x.toInt(), e.y.toInt(), null)
        for (i in labels.indices.reversed()) {
            val l = labels[i]
            val click = l.onClick ?: continue
            pj.toPixels(l.at, pt)
            val x = pt.x.toFloat(); val y = pt.y.toFloat()
            if (kotlin.math.hypot(at.x - x, at.y - y) <= 18 * d || box(i, x, y).contains(at.x.toFloat(), at.y.toFloat())) { click(); return true }
        }
        return false
    }

    private companion object { const val CROWD = 150 }
}


/** A band's colour on the map: low bands warm, high bands cool. */
internal fun bandColor(band: String): Int = when (band) {
    "160m", "80m" -> 0xFFB03A2E.toInt()
    "60m", "40m" -> 0xFFD9822B.toInt()
    "30m", "20m" -> 0xFF2E8B57.toInt()
    "17m", "15m" -> 0xFF1F77B4.toInt()
    "12m", "10m" -> 0xFF6A3D9A.toInt()
    else -> 0xFF555555.toInt()
}

/** MUF from 7 MHz (red) to 30 MHz and up (violet). */
internal fun mufColor(mhz: Double): Int = when {
    mhz < 10 -> 0xFFB03A2E.toInt()
    mhz < 15 -> 0xFFD9822B.toInt()
    mhz < 20 -> 0xFF2E8B57.toInt()
    mhz < 26 -> 0xFF1F77B4.toInt()
    else -> 0xFF6A3D9A.toInt()
}
