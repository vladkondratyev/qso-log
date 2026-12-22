package ru.r3xed.qsolog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.data.DxLogIndex
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.data.DxSpot
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.tr
import java.util.Locale
import kotlin.math.roundToInt

/** The bands the bandmap shows, kHz (as bandForFreq has them). */
private val BANDMAP_BANDS: List<Triple<String, Double, Double>> = listOf(
    Triple("160m", 1800.0, 2000.0), Triple("80m", 3500.0, 4000.0), Triple("60m", 5250.0, 5450.0),
    Triple("40m", 7000.0, 7300.0), Triple("30m", 10100.0, 10150.0), Triple("20m", 14000.0, 14350.0),
    Triple("17m", 18068.0, 18168.0), Triple("15m", 21000.0, 21450.0), Triple("12m", 24890.0, 24990.0),
    Triple("10m", 28000.0, 29700.0), Triple("6m", 50000.0, 54000.0), Triple("4m", 70000.0, 70500.0),
    Triple("2m", 144000.0, 148000.0), Triple("70cm", 430000.0, 440000.0),
)

/** dp per kHz to pick from with − and +. */
val BANDMAP_ZOOMS = listOf(0.25f, 0.5f, 1f, 2f, 4f, 8f, 16f, 32f)

/**
 * The bandmap: the band from bottom to top of the window as a scale, the DX cluster's spots at their frequencies, and
 * the radio's frequency as a red line. A click on a spot opens the card for it (and tunes the radio, as in the
 * cluster); a click on the scale tunes the radio there. The band follows the radio; without CAT it is picked above.
 */
@Composable
fun BandmapPane(vm: AppState) {
    val x = LocalExtra.current
    DisposableEffect(Unit) {
        vm.dxShown()
        onDispose { vm.dxHidden() }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    val all = vm.allQsos
    val index by produceState<DxLogIndex?>(null, all) { value = withContext(Dispatchers.Default) { DxLogIndex(all) } }
    val keepMs = vm.dxConfig.keepMinutes * 60_000L
    val rigHz = vm.catRig?.freqHz
    val rigBand = rigHz?.let { bandForFreq(it / 1e6) }
    var picked by remember { mutableStateOf<String?>(null) }
    // The radio's band wins; a band picked by hand holds until the radio goes to another one.
    LaunchedEffect(rigBand) { if (rigBand != null) picked = null }
    val formBand = vm.form.band.takeIf { b -> BANDMAP_BANDS.any { it.first == b } }
    val band = BANDMAP_BANDS.firstOrNull { it.first == (picked ?: rigBand ?: formBand ?: vm.dxBand) } ?: BANDMAP_BANDS[5]
    val (bandName, lowKhz, highKhz) = band
    val spots = vm.dxSpots.filter { it.timeUtc >= now - keepMs && it.khz in lowKhz..highKhz }
        // One label for a station: its newest spot.
        .groupBy { it.call }.map { (_, l) -> l.maxBy { it.timeUtc } }
        .sortedBy { it.khz }
    // One's own marks stand apart from the cluster's spots: they have a time of their own.
    val own = ru.r3xed.qsolog.data.OwnMarks.unworked(ru.r3xed.qsolog.data.OwnMarks.alive(vm.ownMarks, vm.ownMarkMinutes, now), all).map { it.spot }.filter { it.khz in lowKhz..highKhz }
    val shown = (spots.filterNot { s -> own.any { it.call == s.call } } + own).sortedBy { it.khz }
    val marks = remember(spots, index) { index?.let { ix -> spots.associateWith { ix.mark(it) } } ?: emptyMap() }
    val counts = remember(vm.dxSpots, now) {
        vm.dxSpots.filter { it.timeUtc >= now - keepMs }.groupBy { s -> BANDMAP_BANDS.firstOrNull { s.khz in it.second..it.third }?.first }
            .mapValues { it.value.map { s -> s.call }.distinct().size }
    }
    val zoom = vm.bandmapZoom

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            var menu by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { menu = true }) {
                    Text(bandName + " ▾", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    BANDMAP_BANDS.forEach { (b, _, _) ->
                        val n = counts[b] ?: 0
                        DropdownMenuItem(
                            text = { Text(if (n > 0) "$b · $n" else b, fontWeight = if (b == bandName) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { menu = false; picked = b },
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            val zi = BANDMAP_ZOOMS.indexOf(zoom).coerceAtLeast(0)
            TextButton(onClick = { vm.changeBandmapZoom(BANDMAP_ZOOMS[(zi - 1).coerceAtLeast(0)]) }, enabled = zi > 0) { Text("−", fontSize = 20.sp) }
            TextButton(onClick = { vm.changeBandmapZoom(BANDMAP_ZOOMS[(zi + 1).coerceAtMost(BANDMAP_ZOOMS.lastIndex)]) }, enabled = zi < BANDMAP_ZOOMS.lastIndex) { Text("+", fontSize = 20.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DxStatusLine(vm.dxStatus, spots.size) }
            if (vm.dxManualOff) TextButton(onClick = vm::dxConnect) { Text(tr("Подключиться")) }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp))

        val scroll = rememberScrollState()
        val density = LocalDensity.current
        val ink = MaterialTheme.colorScheme.onSurface
        val muted = x.muted
        val rigColor = MaterialTheme.colorScheme.error
        val pad = 16f
        val rowH = 20f
        val scaleW = 64f
        fun yOf(khz: Double) = pad + ((khz - lowKhz) * zoom).toFloat()
        val placed = placeLabels(shown.map { it to yOf(it.khz) - rowH / 2 }, rowH)
        val lastY = placed.lastOrNull()?.second ?: 0f
        val heightDp = maxOf(yOf(highKhz) + pad, lastY + rowH + pad)

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val viewPx = constraints.maxHeight.toFloat()
            // The radio's line kept in sight: when it goes out of the window the scale scrolls to it.
            LaunchedEffect(rigHz, bandName, zoom) {
                val hz = rigHz ?: return@LaunchedEffect
                if (bandForFreq(hz / 1e6) != bandName) return@LaunchedEffect
                val y = with(density) { yOf(hz / 1000.0).dp.toPx() }
                if (y < scroll.value + viewPx * 0.1f || y > scroll.value + viewPx * 0.9f) scroll.animateScrollTo((y - viewPx / 2).roundToInt().coerceAtLeast(0))
            }
            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(
                    Modifier.fillMaxWidth().height(heightDp.dp).pointerInput(bandName, zoom, vm.rigControllable) {
                        detectTapGestures { o ->
                            if (!vm.rigControllable) return@detectTapGestures
                            val khz = lowKhz + (o.y / density.density - pad) / zoom
                            if (khz < lowKhz || khz > highKhz) return@detectTapGestures
                            // To the nearest 100 Hz.
                            vm.rigTune((khz * 10).roundToInt() * 100L)
                        }
                    },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val d = density.density
                        val step = when {
                            zoom >= 16f -> 1.0
                            zoom >= 4f -> 5.0
                            zoom >= 1f -> 10.0
                            zoom >= 0.5f -> 50.0
                            else -> 100.0
                        }
                        val line = scaleW * d
                        drawLine(muted, Offset(line, pad * d), Offset(line, yOf(highKhz) * d), strokeWidth = 1.5f * d)
                        var k = Math.ceil(lowKhz / step) * step
                        while (k <= highKhz + 1e-6) {
                            val y = yOf(k) * d
                            val major = Math.round(k / step) % 5 == 0L
                            drawLine(muted, Offset(line - (if (major) 10f else 5f) * d, y), Offset(line, y), strokeWidth = 1f * d)
                            k += step
                        }
                        // Leader lines from the frequency to the label.
                        for ((s, y) in placed) {
                            val f = yOf(s.khz) * d
                            drawLine(muted.copy(alpha = 0.6f), Offset(line, f), Offset(line + 10f * d, (y + rowH / 2) * d), strokeWidth = 1f * d)
                        }
                        rigHz?.takeIf { bandForFreq(it / 1e6) == bandName }?.let { hz ->
                            val y = yOf(hz / 1000.0) * d
                            drawLine(rigColor, Offset(0f, y), Offset(line + 10f * d, y), strokeWidth = 2.5f * d)
                            drawLine(rigColor.copy(alpha = 0.35f), Offset(line + 10f * d, y), Offset(size.width, y), strokeWidth = 1f * d)
                        }
                    }
                    // kHz numbers at the major ticks.
                    val step = when {
                        zoom >= 16f -> 5.0
                        zoom >= 4f -> 25.0
                        zoom >= 1f -> 50.0
                        zoom >= 0.5f -> 250.0
                        else -> 500.0
                    }
                    var k = Math.ceil(lowKhz / step) * step
                    while (k <= highKhz + 1e-6) {
                        Text(
                            khzText(k, 0), fontFamily = Mono, fontSize = 11.sp, color = muted, maxLines = 1,
                            modifier = Modifier.offset(x = 2.dp, y = (yOf(k) - 8f).dp).width((scaleW - 12).dp),
                        )
                        k += step
                    }
                    rigHz?.takeIf { bandForFreq(it / 1e6) == bandName }?.let { hz ->
                        Text(
                            khzText(hz / 1000.0, 2), fontFamily = Mono, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold,
                            modifier = Modifier.offset(x = 0.dp, y = (yOf(hz / 1000.0) - 18f).dp).background(rigColor).padding(horizontal = 3.dp),
                        )
                    }
                    for ((s, y) in placed) {
                        val mark = marks[s] ?: DxMark.NONE
                        val age = ((now - s.timeUtc).toFloat() / keepMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val mine = s.spotter == ru.r3xed.qsolog.data.OwnMark.SPOTTER
                        val color = if (mine) MaterialTheme.colorScheme.tertiary else when (mark) {
                            DxMark.NEW_COUNTRY -> MaterialTheme.colorScheme.error
                            DxMark.NEW_REGION, DxMark.NEW_RDA, DxMark.NEW_BAND -> Color(0xFFE67E00)
                            DxMark.NEW_MODE -> MaterialTheme.colorScheme.primary
                            DxMark.WORKED -> muted
                            DxMark.NONE -> ink
                        }
                        Row(
                            Modifier.offset(x = (scaleW + 12).dp, y = y.dp).height(rowH.dp).fillMaxWidth()
                                .alpha(if (LocalContrast.current || mine) 1f else (1f - age * 0.55f) * (if (mark == DxMark.WORKED) 0.7f else 1f))
                                .clickable { vm.workSpot(s) }.padding(end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (mine) "◆ " + s.call else s.call, color = color, fontFamily = Mono, fontSize = 13.sp, maxLines = 1,
                                fontWeight = if (mine || mark == DxMark.NEW_COUNTRY || mark == DxMark.NEW_REGION || mark == DxMark.NEW_RDA || mark == DxMark.NEW_BAND) FontWeight.Bold else FontWeight.Normal,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                khzText(s.khz) + " " + (if (mine) tr("своя") else s.mode), color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                Text(
                    tr("На %s спотов пока нет", bandName), color = muted, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            }
        }
    }
}

/**
 * Label tops for spots in frequency order ([ideal] — the top that puts a label at its frequency): labels that would
 * overlap make a group, and a group stands centred on its frequencies, so a pile-up spreads both up and down.
 */
internal fun <T> placeLabels(ideal: List<Pair<T, Float>>, rowH: Float): List<Pair<T, Float>> {
    class Group(val items: MutableList<Pair<T, Float>>, var top: Float) {
        val bottom get() = top + items.size * rowH
        fun centre() { top = ((items.sumOf { it.second.toDouble() } / items.size).toFloat() - (items.size - 1) * rowH / 2).coerceAtLeast(0f) }
    }
    val groups = ArrayList<Group>()
    for (it in ideal) {
        groups += Group(mutableListOf(it), it.second.coerceAtLeast(0f))
        while (groups.size > 1 && groups[groups.size - 2].bottom > groups.last().top) {
            val last = groups.removeAt(groups.lastIndex)
            groups.last().items += last.items
            groups.last().centre()
        }
    }
    return groups.flatMap { g -> g.items.mapIndexed { i, (t, _) -> t to g.top + i * rowH } }
}

private fun khzText(khz: Double, decimals: Int = 1): String = String.format(Locale.ROOT, "%.${decimals}f", khz)
