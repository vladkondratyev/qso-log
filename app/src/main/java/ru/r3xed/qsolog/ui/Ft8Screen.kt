package ru.r3xed.qsolog.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.data.DxMark
import ru.r3xed.qsolog.data.RemotePhone
import ru.r3xed.qsolog.ft8.Ft8
import ru.r3xed.qsolog.ft8.Ft8Model
import ru.r3xed.qsolog.tr

/** FT8 and FT4 on the phone itself: the waterfall, the stations of every turn marked against the log, and the contact. */
@Composable
fun Ft8Screen(vm: AppViewModel) {
    val m = vm.ft8
    val x = LocalExtra.current
    val c = LocalContext.current
    val view = LocalView.current
    val back = { vm.screen = Screen.Log }
    BackHandler { back() }
    val life = LocalLifecycleOwner.current
    fun allowed() = RemotePhone.active || ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = allowed(); if (granted) m.start() }
    DisposableEffect(life) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START && allowed()) m.start()
            if (e == Lifecycle.Event.ON_STOP) m.stop()
        }
        life.lifecycle.addObserver(o)
        view.keepScreenOn = true
        onDispose { life.lifecycle.removeObserver(o); m.stop(); view.keepScreenOn = vm.keepScreenOn }
    }
    var warn by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) }
            listOf("FT8" to false, "FT4" to true).forEach { (t, v) -> FilterChip(m.ft4 == v, { m.changeMode(v) }, { Text(t, fontWeight = FontWeight.Bold) }, Modifier.padding(end = 6.dp)) }
            Text(
                vm.catRig?.freqHz?.let { CatFormat.khz(it) + (vm.catRig?.radioMode?.let { r -> " $r" } ?: "") } ?: tr("без CAT"),
                fontFamily = Mono, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).clickable { vm.showRigPanel = true }, textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        if (vm.rigControllable) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.ft8Bands(m.ft4).forEach { (band, hz) ->
                FilterChip(vm.catRig?.freqHz?.let { Math.abs(it - hz) < 2000 } == true, { vm.ft8Tune(hz, m.ft4) }, { Text(band) })
            }
        }
        LinearProgressIndicator({ m.slotPart }, Modifier.fillMaxWidth().height(4.dp), color = if (m.sending) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        if (!granted) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Чтобы принимать FT8, телефону нужен звук: с USB-кабеля трансивера или с микрофона рядом с динамиком."), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) }) { Text(tr("Разрешить микрофон")) }
            }
            return@Column
        }
        val shot = m.waterfallTick
        Canvas(Modifier.fillMaxWidth().height(90.dp).pointerInput(Unit) { detectTapGestures { o -> m.changeTxHz((o.x / size.width * 3000).toInt()) } }) {
            if (shot >= 0) drawImage(m.waterfall.asImageBitmap(), dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            val w = size.width / 3000
            drawRect(Color(0xCCFF5252), Offset(m.txHz * w, 0f), androidx.compose.ui.geometry.Size((if (m.ft4) 83 else 50) * w, size.height), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        val quiet = m.error.ifEmpty { if (m.level < 0.002f) tr("Звука нет: проверьте кабель или громкость.") else if (m.level > 0.98f) tr("Звук перегружен: убавьте уровень.") else "" }
        if (quiet.isNotEmpty()) Text(quiet, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        m.clockError?.let { e ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Часы телефона расходятся с эфиром на %s с", String.format(java.util.Locale.ROOT, "%.1f", Math.abs(e) / 1000f)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = m::fixClock) { Text(tr("Подстроить")) }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (m.rows.isEmpty()) item {
                Text(tr("Станции появятся в конце каждого периода: FT8 — раз в 15 секунд, FT4 — в 7,5. Трансивер в режиме USB или DATA на частоте FT8."), Modifier.padding(16.dp), color = x.muted)
            }
            items(m.rows.toList()) { r ->
                val d = r.d
                val mine = d.msg.to.isNotEmpty() && d.msg.to == vm.settings.myCall.trim().uppercase()
                Row(
                    Modifier.fillMaxWidth().background(if (m.picked == d) MaterialTheme.colorScheme.secondaryContainer else if (mine) x.hl.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { m.picked = d.takeIf { it.msg.from.isNotEmpty() } }.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Ft8.report(d.snr), Modifier.width(38.dp), fontFamily = Mono, fontSize = 14.sp, color = x.muted)
                    // The brackets of a callsign sent in full or known by its hash say nothing to the operator.
                    Text(d.text.replace(Regex("<([A-Z0-9/]+)>"), "$1"), Modifier.weight(1f), fontFamily = Mono, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (d.msg.to.isEmpty() && d.msg.from.isNotEmpty()) FontWeight.Bold else null)
                    val tag = when (r.mark) {
                        DxMark.NEW_COUNTRY -> tr("новая страна"); DxMark.NEW_REGION -> tr("новая область"); DxMark.NEW_RDA -> tr("новый RDA")
                        DxMark.NEW_BAND -> tr("новый диапазон"); DxMark.NEW_MODE -> tr("новый вид"); DxMark.WORKED -> "✓"; DxMark.NONE -> ""
                    }
                    if (tag.isNotEmpty()) Text(tag, Modifier.padding(start = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (r.mark == DxMark.WORKED) x.muted else x.ok)
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(x.field).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.picked?.let { d ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(d.msg.from, Modifier.weight(1f), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
                    OutlinedButton(onClick = { vm.ft8Card(d, m.ft4) }) { Text(tr("В карточку")) }
                    Button(onClick = { m.answer(d) }, enabled = m.armed) { Text(tr("Вызвать")) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(m.armed, { on -> if (!on) m.arm(false) else m.txProblem()?.let(vm::say) ?: run { warn = true } })
                Text(
                    when { m.sending -> "▲ " + m.next; m.next.isNotEmpty() -> tr("Дальше: %s", m.next); m.armed -> tr("Передача разрешена"); else -> tr("Передача выключена") },
                    Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = if (m.next.isNotEmpty()) Mono else null, fontSize = 15.sp,
                    color = if (m.sending) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (m.sending || m.next.isNotEmpty()) Button(onClick = m::halt, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(tr("Стоп"), fontWeight = FontWeight.Bold) }
                else if (m.armed) Button(onClick = m::cq) { Text("CQ") }
            }
            if (m.armed) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Уровень"), fontSize = 14.sp, color = x.muted)
                Slider(m.txLevel, m::changeTxLevel, Modifier.weight(1f).padding(start = 10.dp), valueRange = 0.02f..1f)
            }
        }
    }
    if (warn) AlertDialog(
        onDismissRequest = { warn = false },
        title = { Text(tr("Включить передачу?")) },
        text = { Text(tr("Испытательная функция: на разных трансиверах её ещё не проверяли. Начните с малой мощности и на эквиваленте антенны. Телефон сам включает трансивер на передачу по CAT и возвращает на приём; на случай сбоя включите в трансивере ограничение времени передачи (TOT). Уровень звука ставьте такой, чтобы ALC не отклонялся. Передача выключится, когда вы уйдёте с этого экрана.")) },
        confirmButton = { TextButton(onClick = { warn = false; m.arm(true) }) { Text(tr("Включить")) } },
        dismissButton = { TextButton(onClick = { warn = false }) { Text(tr("Отмена")) } },
    )
}
