package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.cat.BandPlan
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.cat.CatModes
import ru.r3xed.qsolog.cat.CatStatus
import ru.r3xed.qsolog.cat.Rigs
import ru.r3xed.qsolog.cat.describe
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.data.freqMhz
import ru.r3xed.qsolog.tr

/** Modes the panel offers: what a radio can be switched to. */
internal val RIG_MODES = listOf("CW", "SSB", "FT8", "FT4", "RTTY", "AM", "FM")

/** Tuning steps of the panel, Hz. */
internal val TUNE_STEPS = listOf(10, 100, 500, 1000, 10_000)

internal fun stepLabel(hz: Int): String = if (hz >= 1000) tr("%s кГц", hz / 1000) else tr("%s Гц", hz)

/**
 * The transceiver panel, from the bottom of the screen: the frequency (dragged sideways like a dial, or ± by the step),
 * a frequency typed in kHz, the bands and the modes. Opened by a tap on the TRX line of the card or by its key.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RigPanel(vm: AppViewModel) {
    val x = LocalExtra.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { vm.showRigPanel = false }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val rig = vm.catRig
            val st = vm.catStatus
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(10.dp).clip(CircleShape).background(if (rig != null) x.ok else if (st is CatStatus.Failed) MaterialTheme.colorScheme.error else x.muted))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Пульт трансивера"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (vm.catConfig.enabled) Rigs.title(vm.catConfig.model) + if (rig == null) " · " + st.describe() else "" else tr("CAT выключен"),
                        style = MaterialTheme.typography.bodyMedium, color = x.muted, maxLines = 2,
                    )
                }
                FilledTonalIconButton(onClick = {
                    vm.showRigPanel = false
                    vm.openSettings(vm.screen.takeIf { it == Screen.Edit || it == Screen.Contest } ?: Screen.Log)
                }) { Icon(Icons.Filled.Settings, tr("Настройки CAT")) }
            }
            if (vm.rigProfiles.list.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.rigProfiles.list.forEach { p ->
                    val on = p.id == vm.rigProfiles.active
                    PanelChip(ru.r3xed.qsolog.cat.RigProfiles.name(if (on) p.copy(values = mapOf("cat_rig" to vm.catConfig.rig)) else p), on, Modifier.widthIn(min = 110.dp)) { vm.switchRig(p.id) }
                }
            }
            if (rig == null) {
                val digi = vm.rig
                Text(
                    if (digi != null) tr("Частоту %s сообщает %s. Управлять трансивером оттуда нельзя: он подключён к той программе. Чтобы управлять из QSO-LOG, подключите CAT здесь — например, через Hamlib rigctld, к которому подключён и %s.", CatFormat.khz(digi.freqHz ?: 0), vm.rigSource, vm.rigSource)
                    else tr("Трансивер не отвечает. Включите CAT в настройках, выберите модель и подключение — тогда здесь можно менять частоту, диапазон и вид связи."),
                    style = MaterialTheme.typography.bodyLarge,
                )
                return@Column
            }
            val hz = rig.freqHz ?: 0L
            // While the radio has not yet answered a command, the panel shows where it was sent.
            var target by remember { mutableStateOf<Long?>(null) }
            // The radio answered: the panel shows where it stands and counts the next step from there, so at the edge of
            // its range (the radio's own limits) the number stays at the edge instead of running on.
            LaunchedEffect(hz) { target = null }
            LaunchedEffect(target) { if (target != null) { delay(700); target = null } }
            val shown = hz
            val base = target ?: hz
            fun tune(to: Long) {
                if (to <= 0) return
                target = to
                vm.rigTune(to)
            }
            val step = vm.tuneStep
            val density = LocalDensity.current
            val perStep = with(density) { 14.dp.toPx() }
            var dragged by remember { mutableStateOf(0f) }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(x.field)
                    .pointerInput(step) {
                        detectHorizontalDragGestures(onDragEnd = { dragged = 0f }) { change, dx ->
                            change.consume()
                            dragged += dx
                            val steps = (dragged / perStep).toInt()
                            if (steps != 0) {
                                dragged -= steps * perStep
                                val base = target ?: vm.catRig?.freqHz ?: return@detectHorizontalDragGestures
                                tune((base / step + steps) * step)
                            }
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(CatFormat.khz(shown), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 40.sp, maxLines = 1)
                    RigStatusLine(rig, tr("ведите пальцем влево-вправо"), x.muted)
                }
            }
            // Receive: the S-meter; transmit: power, SWR, ALC. Then the band with the needle; a tap on it tunes there.
            RigMeters(rig)
            BandScaleBar(shown, ::tune, ticks = 3, keepPlace = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = { tune((base / step - 1) * step) }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.Remove, tr("Ниже на шаг")) }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TUNE_STEPS.forEach { s ->
                        PanelChip(stepLabel(s), s == step, Modifier.weight(1f), small = true) { vm.changeTuneStep(s) }
                    }
                }
                FilledTonalIconButton(onClick = { tune((base / step + 1) * step) }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.Add, tr("Выше на шаг")) }
            }
            // Only for a radio that tells its volume.
            rig.afPct?.let { VolumeRow(it, vm::rigVolume) }
            var typed by remember { mutableStateOf("") }
            val typedHz = freqMhz(typed)?.takeIf { bandForFreq(it) != null }?.let { Math.round(it * 1_000_000) }
            fun go() {
                typedHz?.let { tune(it); typed = "" }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = typed, onValueChange = { v -> typed = v.filter { it.isDigit() || it == '.' || it == ',' }.take(10) },
                    modifier = Modifier.weight(1f), singleLine = true,
                    label = { Text(tr("Частота: 14195 или 7.074")) },
                    textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { go() }),
                    shape = RoundedCornerShape(12.dp),
                )
                Button(onClick = ::go, enabled = typedHz != null, modifier = Modifier.height(56.dp), shape = RoundedCornerShape(12.dp)) { Text(tr("Перейти"), fontSize = 17.sp) }
            }
            val band = bandForFreq(shown / 1e6)
            Text(tr("Диапазон"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BANDS.filter { it in vm.enabledBands && it in BandPlan.bands }.forEach { b ->
                    PanelChip(b, b == band) { vm.rigBand(b)?.let { target = it } }
                }
            }
            val mode = rig.radioMode?.let { CatModes.toLog(it, vm.form.mode) }
            Text(tr("Вид"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RIG_MODES.forEach { m ->
                    PanelChip(m, m == mode || (m == "FT8" && mode == "FT8")) { vm.rigMode(m)?.let { target = it } }
                }
            }
            Text(
                tr("FT8 и FT4 переводят трансивер в режим данных (USB-D) и на частоту вида на этом диапазоне. Диапазон возвращает трансивер туда, где он был на нём в последний раз. Кнопки диапазона и вида в новой карточке QSO тоже перестраивают трансивер — это выключается в настройках CAT."),
                style = MaterialTheme.typography.bodyMedium, color = x.muted,
            )
        }
    }
}

/**
 * The receiver's volume (AF gain). While it is dragged and a moment after, the slider shows where it was put, not the
 * radio's answer to an earlier question; then it follows the radio's own knob.
 */
@Composable
private fun VolumeRow(pct: Int, onChange: (Int) -> Unit) {
    var put by remember { mutableStateOf<Int?>(null) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(put, dragging) { if (put != null && !dragging) { delay(1500); put = null } }
    val shown = put ?: pct
    val label = tr("Громкость трансивера")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(if (shown == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, label)
        Slider(
            value = shown.toFloat(), valueRange = 0f..100f,
            onValueChange = { v -> dragging = true; Math.round(v).let { if (it != put) { put = it; onChange(it) } } },
            onValueChangeFinished = { dragging = false },
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Text("$shown%", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(52.dp))
    }
}

@Composable
private fun PanelChip(text: String, on: Boolean, modifier: Modifier = Modifier, small: Boolean = false, onClick: () -> Unit) {
    val x = LocalExtra.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.height(46.dp).clip(shape)
            .background(if (on) MaterialTheme.colorScheme.primary else x.field)
            .border(1.dp, if (on) MaterialTheme.colorScheme.primary else x.line, shape)
            .clickable(onClick = onClick).padding(horizontal = if (small) 2.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = if (small) 13.sp else 16.sp, maxLines = 1,
            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * "кГц · USB · S7 · <hint>" under the frequency. The changing part (mode, S-meter, TX) sits in a box as wide as its
 * longest form, so S7 → S9+20 does not move it; the hint is on its own line.
 */
@Composable
private fun RigStatusLine(rig: ru.r3xed.qsolog.cat.RigState, hint: String, color: androidx.compose.ui.graphics.Color) {
    val style = MaterialTheme.typography.bodyMedium
    val live = listOfNotNull(tr("кГц"), rig.radioMode, if (rig.tx == true) "TX" else rig.sDb?.let { CatFormat.sMeter(it) }).joinToString(" · ")
    // A phone is narrow: the hint goes on its own line, the changing part stays centred in its fixed box.
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.CenterStart) {
            Text(tr("кГц") + " · " + "DATA-FM · S9+60", style = style, maxLines = 1, color = androidx.compose.ui.graphics.Color.Transparent)
            Text(live, style = style, color = color, maxLines = 1)
        }
        Text(hint, style = style, color = color, textAlign = TextAlign.Center)
    }
}
