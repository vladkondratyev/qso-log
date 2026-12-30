package ru.r3xed.qsolog.ui

import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.Pane
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.data.LatLon
import ru.r3xed.qsolog.data.PropSource
import ru.r3xed.qsolog.data.Propagation
import ru.r3xed.qsolog.data.SatPass
import ru.r3xed.qsolog.data.Satellites
import ru.r3xed.qsolog.tr
import kotlin.math.cos
import kotlin.math.sin

/** "Спутники": the passes of the next day over the station in work, and a contact through a satellite. Times are UTC. */
@Composable
fun SatellitesPane(vm: AppState) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.pane = Pane.Dashboard }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад"), Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(tr("Спутники"), style = MaterialTheme.typography.headlineSmall)
                if (vm.settings.myPosition != null) Text(tr("Пролёты над %s на сутки, время UTC", vm.settings.myLocator.take(4).uppercase() + vm.settings.myLocator.drop(4).lowercase()), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
            }
            if (vm.satLoading) CircularProgressIndicator(Modifier.padding(end = 12.dp).size(24.dp), strokeWidth = 2.dp)
        }
        SatellitesBody(vm)
    }
}

private val RiseColor = Color(0xFF1B8A4B)
private val SetColor = Color(0xFFB3372E)
private const val MIN = 60_000L

private fun hm(ms: Long, seconds: Boolean = false) =
    java.time.format.DateTimeFormatter.ofPattern(if (seconds) "HH:mm:ss" else "HH:mm").format(java.time.Instant.ofEpochMilli(ms).atOffset(java.time.ZoneOffset.UTC))

private fun side(az: Double) = Propagation.SECTORS[Propagation.sector(az)]

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SatellitesBody(vm: AppState) {
    val x = LocalExtra.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    // Counted again every ten minutes: the list always reaches a day ahead.
    LaunchedEffect(vm.settings.myLocator) { while (true) { vm.refreshSatellites(); delay(10 * MIN) } }
    if (vm.settings.myPosition == null) {
        Column(Modifier.padding(16.dp)) {
            Text(tr("Пролёты считаются для QTH-локатора станции в работе. Укажите его в настройках."), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { vm.openSettings(stations = true) }) { Text(tr("Указать QTH-локатор")) }
        }
        return
    }
    val passes = vm.satPasses.filter { it.set > now }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 780.dp
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        Pill(tr("Рабочие"), !vm.satAll, small = true) { vm.changeSatFilter(all = false) }
                        Pill(tr("Все"), vm.satAll, small = true) { vm.changeSatFilter(all = true) }
                        listOf(5, 20).forEach { e -> Pill(tr("выше %s°", e), vm.satMinEl == e, small = true) { vm.changeSatFilter(minEl = e) } }
                    }
                }
                if (passes.isEmpty()) item {
                    Text(
                        when {
                            vm.satLoading -> tr("Считаю пролёты…")
                            vm.satOrbitsAt == 0L -> tr("Орбит ещё нет: нужен интернет, хотя бы один раз. Дальше пролёты считаются без него.")
                            else -> tr("За сутки таких пролётов нет.")
                        }, style = MaterialTheme.typography.bodyLarge, color = x.muted, modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                passes.forEach { p ->
                    val on = vm.satPick === p
                    item(key = "${p.sat.norad}-${p.rise / (5 * MIN)}") { PassRow(p, on, now, wide) { vm.pickSatPass(if (on && !wide) null else p) } }
                    if (on && !wide) item(key = "picked") { PassCard(vm, p, now, false) }
                }
                item {
                    if (vm.satOrbitsAt > 0) {
                        val days = (now - vm.satOrbitsAt) / 86_400_000L
                        Text(
                            tr("Орбиты получены %s UTC. Пролёты считаются без интернета.", java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(java.time.Instant.ofEpochMilli(vm.satOrbitsAt).atOffset(java.time.ZoneOffset.UTC))) +
                                if (days >= 7) " " + tr("Им %s дн.: время пролётов может сдвинуться, подключитесь к интернету.", days) else "",
                            fontSize = 13.sp, lineHeight = 17.sp, color = if (days >= 7) MaterialTheme.colorScheme.error else x.muted, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    vm.satError?.let { Text(tr("Новые орбиты не загрузились: %s", it), fontSize = 13.sp, color = x.muted) }
                    Sources(PropSource.CELESTRAK, PropSource.SATNOGS)
                }
            }
            if (wide) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                vm.satPick?.let { p -> PassCard(vm, p, now, true) }
            }
        }
    }
}

@Composable
private fun PassRow(p: SatPass, picked: Boolean, now: Long, sides: Boolean, onClick: () -> Unit) {
    val x = LocalExtra.current
    val shape = RoundedCornerShape(12.dp)
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (picked) MaterialTheme.colorScheme.primaryContainer else x.field)
            .then(if (picked) Modifier.border(2.dp, primary, shape) else Modifier).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(p.sat.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, modifier = Modifier.width(84.dp))
        Column(Modifier.weight(1f)) {
            Text(hm(p.rise) + "–" + hm(p.set), fontWeight = FontWeight.Bold)
            val m = (p.rise - now + MIN - 1) / MIN
            if (p.rise <= now) Text(tr("сейчас, ещё %s мин", (p.set - now + MIN - 1) / MIN), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = x.ok)
            else Text(if (m >= 60) tr("через %s ч %s мин", m / 60, m % 60) else tr("через %s мин", m), fontSize = 13.sp, color = x.muted)
        }
        if (sides) Text(listOf(p.riseAz, p.topAz, p.setAz).joinToString(" → ") { side(it) }, fontSize = 14.sp, maxLines = 1)
        Column(Modifier.width(56.dp)) {
            Text("${Math.round(p.maxEl)}°", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(x.line)) {
                Box(Modifier.fillMaxWidth((p.maxEl / 90).toFloat().coerceIn(0.02f, 1f)).height(5.dp).background(primary))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassCard(vm: AppState, p: SatPass, now: Long, wide: Boolean) {
    val x = LocalExtra.current
    val qth = vm.settings.myPosition ?: return
    val up = now in p.rise..p.set
    val look = if (up) p.sat.look(qth, now) else null
    ChartCard(p.sat.title + " · " + hm(p.rise) + "–" + hm(p.set) + " UTC", null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkyPlot(p, qth, look?.let { it.azimuth to it.elevation })
            Column(Modifier.widthIn(min = 200.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Point(RiseColor, tr("Восход %s · азимут %s°", hm(p.rise, true), Math.round(p.riseAz)))
                Point(MaterialTheme.colorScheme.primary, tr("Выше всего %s · %s° над горизонтом", hm(p.top, true), Math.round(p.maxEl)))
                Point(SetColor, tr("Заход %s · азимут %s°", hm(p.set, true), Math.round(p.setAz)))
                if (look != null) Text(tr("Сейчас: азимут %s°, высота %s°, %s км", Math.round(look.azimuth), Math.round(look.elevation), Math.round(look.rangeKm)), fontWeight = FontWeight.Bold, color = x.ok)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(tr("Частоты"), style = MaterialTheme.typography.labelLarge, color = x.muted)
        Spacer(Modifier.height(6.dp))
        val tx = vm.satTx
        when {
            tx == null -> Text(tr("Загружаю частоты…"), color = x.muted)
            vm.satTxError -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Частоты не загрузились: нужен интернет."), Modifier.weight(1f), color = x.muted)
                TextButton(onClick = { vm.pickSatPass(p) }) { Text(tr("Повторить")) }
            }
            tx.isEmpty() -> Text(tr("В SatNOGS DB нет работающих передатчиков."), color = x.muted)
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val at = if (up) now else p.rise
                val rate = p.sat.look(qth, at)?.rangeRate
                val both = tx.count { it.twoWay }
                tx.take(maxOf(both, 4)).forEachIndexed { i, t ->
                    val on = t.twoWay && i == vm.satTxPick
                    val shape = RoundedCornerShape(10.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(shape).background(if (on) MaterialTheme.colorScheme.primaryContainer else x.field)
                            .then(if (t.twoWay) Modifier.clickable { vm.satTxPick = i } else Modifier).padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(t.title + (if (t.invert) " · " + tr("инвертирующий") else ""), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        fun f(a: Long?, b: Long?) = a?.let { CatFormat.mhz(it) + (b?.takeIf { h -> h != a }?.let { h -> "–" + CatFormat.mhz(h) } ?: "") }
                        Text(listOfNotNull(f(t.uplink, t.uplinkHigh)?.let { "↑ $it" }, f(t.downlink, t.downlinkHigh)?.let { "↓ $it" }).joinToString("   ") + " " + tr("МГц") + " · " + t.mode, fontSize = 14.sp)
                        if (rate != null && t.downlink != null) {
                            val khz = "%+.1f".format(Satellites.doppler(t.downlink!!, rate) / 1000.0)
                            Text(if (up) tr("Допплер на приёме сейчас %s кГц", khz) else tr("Допплер на приёме при восходе %s кГц", khz), fontSize = 13.sp, color = x.muted)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onClick = vm::newSatQso) { Text(tr("Новое QSO через %s", p.sat.title)) }
            OutlinedButton(onClick = vm::satOnMap) { Text(tr("Показать на карте")) }
        }
    }
    if (wide) {
        val minute = now / MIN
        val sky = MaterialTheme.colorScheme.primary
        val ink = MaterialTheme.colorScheme.onSurface
        val at = if (up) minute * MIN else p.top
        val lines = remember(p, at) { Satellites.track(p.sat, at - 25 * MIN, at + 25 * MIN) }
        val spot = remember(p, at) { p.sat.under(at) } ?: return
        MarkerMap(
            listOf(MapMarker(qth, vm.settings.myCall.ifBlank { tr("Я") }, ink), MapMarker(spot, p.sat.title + " " + hm(at), sky)), path = null, interactive = false, filledLabels = true, fitHint = "",
            modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)),
            segments = lines.flatMap { l -> l.zipWithNext { a, b -> MapSegment(a, b, sky, dot = false) } },
        )
    }
}

@Composable
private fun Point(c: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(11.dp).clip(RoundedCornerShape(6.dp)).background(c))
        Text(text, Modifier.padding(start = 8.dp))
    }
}

/** The sky from the station: the zenith in the middle, the horizon round it, north up. */
@Composable
private fun SkyPlot(p: SatPass, qth: LatLon, at: Pair<Double, Double>?) {
    val x = LocalExtra.current
    val primary = MaterialTheme.colorScheme.primary
    val path = remember(p) { (0..40).mapNotNull { i -> p.sat.look(qth, p.rise + (p.set - p.rise) * i / 40)?.let { it.azimuth to it.elevation.coerceAtLeast(0.0) } } }
    Box(Modifier.size(210.dp)) {
        Canvas(Modifier.fillMaxSize().padding(20.dp)) {
            val r = size.minDimension / 2
            fun at(a: Pair<Double, Double>): Offset {
                val d = r * (90 - a.second) / 90
                return Offset((center.x + d * sin(Math.toRadians(a.first))).toFloat(), (center.y - d * cos(Math.toRadians(a.first))).toFloat())
            }
            for (k in 1..3) drawCircle(x.line, r * k / 3, style = Stroke(1.dp.toPx()))
            drawLine(x.line, Offset(center.x, center.y - r), Offset(center.x, center.y + r), 1.dp.toPx())
            drawLine(x.line, Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.dp.toPx())
            if (path.isNotEmpty()) {
                val line = Path().apply { path.forEachIndexed { i, a -> at(a).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
                drawPath(line, primary, style = Stroke(4.dp.toPx()))
                drawCircle(RiseColor, 6.dp.toPx(), at(path.first()))
                drawCircle(SetColor, 6.dp.toPx(), at(path.last()))
            }
            at?.let { drawCircle(Color.White, 9.dp.toPx(), at(it)); drawCircle(primary, 7.dp.toPx(), at(it)) }
        }
        val s = Propagation.SECTORS
        listOf(s[0] to Alignment.TopCenter, s[2] to Alignment.CenterEnd, s[4] to Alignment.BottomCenter, s[6] to Alignment.CenterStart).forEach { (t, a) ->
            Text(t, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = x.muted, modifier = Modifier.align(a))
        }
    }
}
