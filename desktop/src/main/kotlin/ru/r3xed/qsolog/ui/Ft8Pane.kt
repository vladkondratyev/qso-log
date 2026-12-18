package ru.r3xed.qsolog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.Pane
import ru.r3xed.qsolog.SoundInput
import ru.r3xed.qsolog.SoundKind
import ru.r3xed.qsolog.SoundSource
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.ft8.Ft8
import ru.r3xed.qsolog.ft8.Ft8Risks
import ru.r3xed.qsolog.tr

private val HASHED = Regex("<([A-Z0-9/]+)>")

/** FT8 and FT4 from the transceiver's sound: the waterfall and the stations of every turn marked against the log. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Ft8Pane(vm: AppState) {
    val m = vm.ft8
    val x = LocalExtra.current
    var risks by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<SoundSource?>(null) }
    DisposableEffect(Unit) { m.start(); onDispose { m.stop() } }
    if (!m.risksOk) RisksDialog(vm, onAccept = m::acceptRisks, onClose = { vm.pane = Pane.Empty })
    else if (risks) RisksDialog(vm, onAccept = null, onClose = { risks = false })
    asked?.let { d -> WiringDialog(vm, onClose = { asked = null }, onConnected = { asked = null; vm.remote.wiringRead(d); vm.remote.changeDevice(d); m.restart() }) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = { vm.pane = Pane.Empty }, modifier = Modifier.size(44.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) }
            listOf("FT8" to false, "FT4" to true).forEach { (t, v) -> FilterChip(m.ft4 == v, { m.changeMode(v) }, { Text(t, fontWeight = FontWeight.Bold) }) }
            SoundChoice(vm, Modifier.weight(1f)) { d -> if (d.kind.wired && !vm.remote.wiringKnown(d)) asked = d else { vm.remote.changeDevice(d); m.restart() } }
            TextButton(onClick = { risks = true }) { Icon(Icons.Filled.WarningAmber, null, Modifier.size(18.dp)); Text(" " + tr("Риски")) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (vm.rigControllable) vm.ft8Bands(m.ft4).forEach { (band, hz) ->
                    FilterChip(vm.catRig?.freqHz?.let { Math.abs(it - hz) < 2000 } == true, { vm.ft8Tune(hz, m.ft4) }, { Text(band) })
                }
            }
            Text(vm.catRig?.freqHz?.let { CatFormat.khz(it) + (vm.catRig?.radioMode?.let { r -> " $r" } ?: "") } ?: tr("без CAT"), fontFamily = Mono, maxLines = 1)
        }
        LinearProgressIndicator({ m.slotPart }, Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(96.dp).background(Color(0xFF00003C))) {
            m.waterfall?.let { drawImage(it, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.toInt(), size.height.toInt())) }
        }
        val quiet = when {
            m.error.isNotEmpty() -> tr("Нет звука: %s", m.error)
            !m.running -> ""
            m.level < 0.002f -> tr("Звука нет: проверьте кабель или громкость.")
            m.level > 0.98f -> tr("Звук перегружен: убавьте уровень.")
            else -> ""
        }
        if (quiet.isNotEmpty()) Text(quiet, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        m.clockError?.let { e ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Часы компьютера расходятся с эфиром на %s с", String.format(java.util.Locale.ROOT, "%.1f", Math.abs(e) / 1000f)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = m::fixClock) { Text(tr("Подстроить")) }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (m.rows.isEmpty()) item {
                Text(tr("Станции появятся в конце каждого периода: FT8 — раз в 15 секунд, FT4 — в 7,5. Трансивер в режиме USB или DATA на частоте FT8."), Modifier.padding(16.dp), color = x.muted)
            }
            items(m.rows) { r ->
                val d = r.d
                val mine = d.msg.to.isNotEmpty() && d.msg.to == vm.settings.myCall.trim().uppercase()
                Row(
                    Modifier.fillMaxWidth().background(if (m.picked == d) MaterialTheme.colorScheme.secondaryContainer else if (mine) x.hl.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable(enabled = d.msg.from.isNotEmpty()) { m.picked = d }.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val t = java.time.LocalTime.ofSecondOfDay(Math.floorMod(d.slotMs / 1000, 86_400L))
                    Text(String.format("%02d:%02d:%02d", t.hour, t.minute, t.second), Modifier.width(80.dp), fontFamily = Mono, fontSize = 14.sp, color = x.muted)
                    Text(Ft8.report(d.snr), Modifier.width(44.dp), fontFamily = Mono, fontSize = 14.sp, color = x.muted)
                    Text("${d.hz}", Modifier.width(52.dp), fontFamily = Mono, fontSize = 14.sp, color = x.muted)
                    Text(d.text.replace(HASHED, "$1"), Modifier.weight(1f), fontFamily = Mono, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (d.msg.to.isEmpty() && d.msg.from.isNotEmpty()) FontWeight.Bold else null)
                    val tag = when (r.mark) {
                        DxMark.NEW_COUNTRY -> tr("новая страна"); DxMark.NEW_REGION -> tr("новая область"); DxMark.NEW_RDA -> tr("новый RDA")
                        DxMark.NEW_BAND -> tr("новый диапазон"); DxMark.NEW_MODE -> tr("новый вид"); DxMark.WORKED -> "✓"; DxMark.NONE -> ""
                    }
                    if (tag.isNotEmpty()) Text(tag, Modifier.padding(start = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (r.mark == DxMark.WORKED) x.muted else x.ok)
                }
            }
        }
        m.picked?.let { d ->
            Row(Modifier.fillMaxWidth().background(x.field).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.msg.from, Modifier.weight(1f), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
                OutlinedButton(onClick = { vm.ft8Card(d, m.ft4) }) { Text(tr("В карточку")) }
            }
        }
    }
}

/** The sound input, shared with "Удалённая станция": the transceiver has one. */
@Composable
private fun SoundChoice(vm: AppState, modifier: Modifier, onPick: (SoundSource) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth().height(38.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
            Text(vm.remote.device.ifBlank { tr("Выберите вход") }, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(menu, { menu = false }, Modifier.heightIn(max = 400.dp)) {
            val inputs = remember(menu) { if (menu) SoundInput.devices() else emptyList() }
            if (inputs.isEmpty()) DropdownMenuItem(text = { Text(tr("Звуковых входов нет")) }, onClick = { menu = false })
            inputs.forEach { d ->
                DropdownMenuItem(
                    text = { Text(d.name + when (d.kind) { SoundKind.USB -> " · USB"; SoundKind.MIC -> " · " + tr("микрофон — не для трансивера"); else -> "" }) },
                    onClick = { menu = false; onPick(d) },
                )
            }
        }
    }
}

/** The risks of joining a transceiver to the computer; [onAccept] — not accepted yet, FT8 starts only after it. */
@Composable
private fun RisksDialog(vm: AppState, onAccept: (() -> Unit)?, onClose: () -> Unit) {
    DisposableEffect(Unit) { vm.paneDialogs++; onDispose { vm.paneDialogs-- } }
    var read by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Filled.WarningAmber, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(tr("FT8 и трансивер: прочитайте о рисках")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Ft8Risks.intro, style = MaterialTheme.typography.bodyMedium)
                    Ft8Risks.items.forEach { (t, what) ->
                        Column {
                            Text(t, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(what, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (onAccept != null) Row(Modifier.fillMaxWidth().clickable { read = !read }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(read, { read = it })
                    Text(tr("Риски понятны, подключаю оборудование под свою ответственность"), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            if (onAccept == null) Button(onClick = onClose) { Text(tr("Понятно")) }
            else Button(onClick = onAccept, enabled = read) { Text(tr("Начать приём")) }
        },
        dismissButton = { if (onAccept != null) TextButton(onClick = onClose) { Text(tr("Отмена")) } },
    )
}
