package ru.r3xed.qsolog.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentEnforcement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.DATE_FMT
import ru.r3xed.qsolog.IS_MAC
import ru.r3xed.qsolog.Lookup
import ru.r3xed.qsolog.Pane
import ru.r3xed.qsolog.TIME_FMT
import ru.r3xed.qsolog.data.AdifLabels
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.ContestMode
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.MODES
import ru.r3xed.qsolog.data.ModeGroup
import ru.r3xed.qsolog.data.OnlineLog
import ru.r3xed.qsolog.data.Swl
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.tr
import ru.r3xed.qsolog.utc

/** How big the blank is drawn against its sizes in dp (the rest of the window: [UI_SCALE]). */
private const val BLANK_SCALE = 0.9f

/** From this width (in the blank's own dp): five groups side by side; from [BLANK_MIDDLE] three, below it two. */
private const val BLANK_WIDE = 1120f
private const val BLANK_MIDDLE = 800f

/** The focus of the fields the card's keys jump to (F2–F5, Space), put on them by the blank. */
internal class BlankFocus(val call: Modifier, val freq: Modifier, val rst: Modifier, val rcvd: Modifier, val contestRcvd: Modifier)

/**
 * The card of the table mode (12.12.2026): a blank of cells with thin lines between them, as a paper log's, every field
 * of the contact in sight at once. It stands over the table (or in the card's own window, [fill]), as high as it needs.
 * The keys, the checks and the dialogs are those of the ordinary card, see [EditPane].
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun BlankCard(
    vm: AppState, focus: BlankFocus, fill: Boolean, callError: Boolean,
    onClose: () -> Unit, onSave: () -> Unit, onNext: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit, onMap: () -> Unit, onFocusCall: () -> Unit,
) {
    var picker by remember { mutableStateOf(false) }
    if (picker) QthPickerDialog(
        initial = vm.form.qth, start = vm.settings.myPosition, search = vm::searchPlaces,
        onPick = { name, p -> picker = false; vm.setPlace(name, p) }, onDismiss = { picker = false },
    )
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(d.density / UI_SCALE * BLANK_SCALE, d.fontScale),
        LocalMinimumInteractiveComponentEnforcement provides false,
    ) {
        BoxWithConstraints(if (fill) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            val b = LocalTextBoost.current
            val w = maxWidth.value / b
            val lines = MaterialTheme.colorScheme.outline
            Column(Modifier.fillMaxWidth().background(lines), verticalArrangement = Arrangement.spacedBy(hair())) {
                TopLine(vm, onClose, onShare)
                MainFields(vm, focus, w, b, onFocusCall)
                NoteLine(vm, callError, b)
                BandsAndModes(vm, w, b)
                Column(
                    Modifier.weight(1f, fill = fill).background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()),
                ) { Column(
                    Modifier.fillMaxWidth().background(lines),
                    verticalArrangement = Arrangement.spacedBy(hair()),
                ) {
                    val all = groupHeight(5, b)
                    // A new contact: the station's data come from the settings, there is nothing to type in them.
                    val mine = !vm.form.isNew
                    when {
                        w >= BLANK_WIDE -> Line {
                            Column(Modifier.weight(400f)) { Them(vm, b) { picker = true } }
                            Column(Modifier.weight(350f)) { Contact(vm, focus, b) }
                            if (mine) Column(Modifier.weight(264f)) { Mine(vm, b) }
                            Worked(vm, b, Modifier.weight(196f).height(all))
                            Route(vm, b, onMap, Modifier.weight(242f).height(all))
                        }
                        w >= BLANK_MIDDLE -> {
                            Line {
                                Column(Modifier.weight(39f)) { Them(vm, b) { picker = true } }
                                Column(Modifier.weight(33f)) { Contact(vm, focus, b) }
                                if (mine) Column(Modifier.weight(28f)) { Mine(vm, b) }
                            }
                            Line {
                                Worked(vm, b, Modifier.weight(3f).height(176.dp * b))
                                Route(vm, b, onMap, Modifier.weight(7f).height(176.dp * b))
                            }
                        }
                        else -> {
                            Line {
                                Column(Modifier.weight(39f)) { Them(vm, b) { picker = true } }
                                Column(Modifier.weight(33f)) { Contact(vm, focus, b) }
                            }
                            if (mine) {
                                Line {
                                    Column(Modifier.weight(37f)) { Mine(vm, b) }
                                    Worked(vm, b, Modifier.weight(33f).height(all))
                                }
                                Line { Route(vm, b, onMap, Modifier.weight(1f).height(180.dp * b)) }
                            } else Line {
                                Worked(vm, b, Modifier.weight(33f).height(180.dp * b))
                                Route(vm, b, onMap, Modifier.weight(37f).height(180.dp * b))
                            }
                        }
                    }
                    OtherFields(vm, w, b)
                    if (!vm.form.isNew) Exported(vm, w, b)
                } }
                // The telegraph's line, as in the ordinary card; under the fields, so it moves none of them.
                if (vm.cwActive) Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    AppDensity { CwBar(vm) }
                }
                BottomLine(vm, b, onSave, onNext, onDelete, onShare)
            }
            // Here, with the fields laid out: before that the callsign has no focus to take.
            LaunchedEffect(vm.editSession) { if (vm.form.isNew || vm.openedByKeys) onFocusCall() }
        }
    }
}

/** A line between the cells: 1 dp, but never thinner than a point of the screen (the 50% scale). */
@Composable
private fun hair(): Dp = with(LocalDensity.current) { maxOf(1.dp.roundToPx(), 1).toDp() }

/** The height of a group: its head and [rows] of cells with the lines between, counted in the screen's points as laid out. */
@Composable
private fun groupHeight(rows: Int, b: Float): Dp {
    val line = hair()
    return with(LocalDensity.current) { ((HEAD * b).roundToPx() + rows * ((CELL * b).roundToPx() + line.roundToPx())).toDp() }
}

private val HEAD = 24.dp
private val CELL = 40.dp

/** The parts shared with the ordinary card are made for the window's density: gives it back to them. */
@Composable
private fun AppDensity(k: Float = 1f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density / BLANK_SCALE * UI_SCALE * k, d.fontScale), content = content)
}

/** Cells in a row, a thin line between them. */
@Composable
private fun Line(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hair()), content = content)

// ---------- cells ----------

@Composable
private fun valueStyle(mono: Boolean, big: Boolean = false) = TextStyle(
    fontFamily = if (mono) Mono else Sans, fontWeight = if (mono) FontWeight.Bold else FontWeight.Normal,
    fontSize = if (big) 26.sp else 14.sp, lineHeight = if (big) 30.sp else 18.sp, color = MaterialTheme.colorScheme.onSurface,
)

/** The cell's background and its outline: the cursor's cell — the accent's (or the contrast outline), a repeat — [tint]. */
@Composable
private fun Modifier.cell(focused: Boolean, tint: Color?): Modifier {
    val line = if (focused) LocalFocusRing.current ?: tint ?: MaterialTheme.colorScheme.primary else tint
    return background(MaterialTheme.colorScheme.background)
        .then(if (tint != null) Modifier.background(tint.copy(alpha = 0.14f)) else Modifier)
        .then(if (line != null) Modifier.border(2.dp, line) else Modifier)
}

/** A cell's small caption (with the key that jumps to it) over its value. */
@Composable
private fun CellFrame(label: String, key: String = "", trailing: (@Composable () -> Unit)? = null, top: Boolean = false, content: @Composable () -> Unit) {
    val x = LocalExtra.current
    Row(Modifier.fillMaxSize().padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).then(if (top) Modifier.align(Alignment.Top).padding(top = 3.dp) else Modifier)) {
            Text(
                buildAnnotatedString {
                    append(label)
                    if (key.isNotEmpty()) withStyle(SpanStyle(color = x.muted.copy(alpha = 0.75f))) { append("  $key") }
                },
                fontSize = 11.sp, lineHeight = 14.sp, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            content()
        }
        trailing?.invoke()
    }
}

/** A field of the blank: the whole cell is the field, a click anywhere puts the cursor in it. */
@Composable
private fun Cell(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, mono: Boolean = false, key: String = "",
    big: Boolean = false, tint: Color? = null, singleLine: Boolean = true, trailing: (@Composable () -> Unit)? = null,
    /** Light grey in the empty field. */
    hint: String = "",
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value, onChange,
        modifier.onFocusChanged { focused = it.isFocused }
            // The comment has several lines: Tab leaves it as any other cell, not typed into it.
            .then(if (singleLine) Modifier else Modifier.onPreviewKeyEvent { e ->
                if (e.key != Key.Tab) return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown) focusManager.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
                true
            })
            .cell(focused, tint).semantics { contentDescription = label },
        textStyle = valueStyle(mono, big), singleLine = singleLine, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            CellFrame(label, key, trailing, top = !singleLine) {
                Box {
                    if (hint.isNotEmpty() && value.isEmpty()) Text(hint, fontSize = 12.sp, lineHeight = 16.sp, color = LocalExtra.current.muted.copy(alpha = 0.6f), maxLines = if (singleLine) 1 else 2, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            }
        },
    )
}

/** The same with the cursor kept by the caller: the reports, the date and the time. [over] is drawn instead of the text. */
@Composable
private fun Cell(
    label: String, value: TextFieldValue, onChange: (TextFieldValue) -> Unit, modifier: Modifier, key: String = "",
    trailing: (@Composable () -> Unit)? = null, over: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value, onChange, modifier.onFocusChanged { focused = it.isFocused }.cell(focused, null).semantics { contentDescription = label },
        textStyle = valueStyle(mono = true), singleLine = true, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            CellFrame(label, key, trailing) {
                if (over == null || focused) inner() else Box { Box(Modifier.alpha(0f)) { inner() }; over() }
            }
        },
    )
}

/** A report: the whole value is picked when the cursor comes, so typing replaces the default "59". */
@Composable
private fun RstCell(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, key: String) {
    var tfv by remember { mutableStateOf(TextFieldValue(value)) }
    val shown = if (tfv.text == value) tfv else TextFieldValue(value, TextRange(value.length))
    Cell(
        label, shown, { tfv = it; if (it.text != value) onChange(it.text) },
        modifier.onFocusChanged { if (it.isFocused) tfv = TextFieldValue(value, TextRange(0, value.length)) }, key,
    )
}

/** An extra ADIF field as a cell. */
@Composable
private fun RowScope.Adif(vm: AppState, key: String, label: String, b: Float, weight: Float = 1f, mono: Boolean = false, modifier: Modifier = Modifier, hint: String = "") =
    Cell(label, vm.form.adif[key].orEmpty(), { vm.setAdif(key, it) }, modifier.weight(weight).height(CELL * b), mono, hint = hint)

/** A button of the blank that a click presses and Tab passes by: Tab goes from field to field. */
private fun Modifier.press(label: String? = null, onClick: () -> Unit): Modifier =
    focusProperties { canFocus = false }.clickable(onClickLabel = label, role = Role.Button, onClick = onClick)

@Composable
private fun SmallIcon(icon: ImageVector, text: String, size: Dp = 18.dp, onClick: () -> Unit) =
    Box(Modifier.size(size + 8.dp).press(text, onClick), contentAlignment = Alignment.Center) { Icon(icon, text, Modifier.size(size)) }

/** A value to pick: a mode, a band, a usual report. */
@Composable
private fun Pick(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background).press(text, onClick),
    contentAlignment = Alignment.Center,
) {
    Text(
        text, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun Head(title: String, b: Float, content: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().height(HEAD * b).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    content()
}

@Composable
private fun Group(title: String, b: Float, content: @Composable () -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(hair())) { Head(title, b); content() }

@Composable
private fun Link(text: String, on: Boolean = true, onClick: () -> Unit) = Text(
    text, fontSize = 12.sp, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
    color = if (on) MaterialTheme.colorScheme.primary else LocalExtra.current.muted, modifier = Modifier.press(text, onClick),
)

// ---------- the lines of the blank ----------

@Composable
private fun TopLine(vm: AppState, onClose: () -> Unit, onShare: () -> Unit) {
    val f = vm.form
    val x = LocalExtra.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp).background(x.field).padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (f.isNew) tr("Новый QSO") else tr("Запись QSO"), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        AppDensity { RigBadge(vm) }
        // The scale takes what the line has left, up to its own width.
        Box(Modifier.weight(1f)) {
            vm.rig?.takeIf(::hasMeter)?.let { rig -> AppDensity(0.85f) { SMeterSlider(rig, Modifier.widthIn(max = 380.dp)) } }
        }
        val since = vm.cardRecordingSince
        if (since != null) AppDensity(0.8f) { CardRecording(since, onStop = vm::stopCardRecording) }
        else if (f.audio.isNotBlank()) AudioPlayButton(vm.voice.file(f.audio), onDelete = vm::removeAudio, onShare = onShare, modifier = Modifier.height(26.dp), small = true)
        else if (f.isNew && vm.lookup is Lookup.Found) SmallIcon(Icons.Filled.Mic, tr("Записать голосовую заметку"), onClick = vm::startCardRecording)
        SmallIcon(Icons.Filled.Close, tr("Закрыть (Esc)"), onClick = onClose)
    }
}

@Composable
private fun MainFields(vm: AppState, focus: BlankFocus, w: Float, b: Float, onFocusCall: () -> Unit) {
    val f = vm.form
    val swl = Swl.isSwl(f.adif)
    val quick = quickReports(f.mode)
    fun key(a: KeyAction) = KeyMap.chords(a).firstOrNull()?.label(IS_MAC).orEmpty()
    val h = Modifier.height(54.dp * b)
    val call = @Composable { m: Modifier ->
        Cell(
            if (swl) tr("Слышал (позывной)") else tr("Позывной"), vm.callField, vm::setCallField, m.then(focus.call), mono = true, key = key(KeyAction.FOCUS_CALL),
            big = true, tint = dupeTint(vm.dupe),
            trailing = if (f.call.isNotEmpty()) { { SmallIcon(Icons.Filled.Close, tr("Очистить"), 16.dp) { vm.setCall(""); onFocusCall() } } } else null,
        )
    }
    val freq = @Composable { m: Modifier -> Cell(tr("Частота, МГц"), f.freq, vm::setFreq, m.then(focus.freq), mono = true, key = key(KeyAction.FOCUS_FREQ)) }
    val sent = @Composable { m: Modifier ->
        RstCell(if (swl) tr("Мой RST") else tr("RST отпр."), f.rstSent, { vm.update(vm.form.copy(rstSent = it)) }, m.then(focus.rst), key(KeyAction.FOCUS_RST_SENT))
    }
    val rcvd = @Composable { m: Modifier ->
        // A listener's report: in place of the received RST — whom the heard station was working.
        if (swl) Cell(tr("Работал с"), Swl.with(f.adif), { vm.setAdif(Swl.WITH, it.uppercase().trim()) }, m.then(focus.rcvd), mono = true)
        else RstCell(tr("RST прин."), f.rstRcvd, { vm.update(vm.form.copy(rstRcvd = it)) }, m.then(focus.rcvd), key(KeyAction.FOCUS_RST_RCVD))
    }
    val picks = @Composable { m: Modifier, value: String, set: (String) -> Unit ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(hair())) { quick.forEach { v -> Pick(v, v == value, Modifier.weight(1f).fillMaxHeight()) { set(v) } } }
    }
    val pickSent = @Composable { m: Modifier -> picks(m, f.rstSent) { vm.update(vm.form.copy(rstSent = it)) } }
    val pickRcvd = @Composable { m: Modifier -> picks(m, f.rstRcvd) { vm.update(vm.form.copy(rstRcvd = it)) } }
    val date = @Composable { m: Modifier ->
        DateTimeField(tr("Дата UTC"), f.date, { vm.update(vm.form.copy(date = it)) }, m, date = true) { v, set, mod -> Cell(tr("Дата UTC"), v, set, mod) }
    }
    val time = @Composable { m: Modifier ->
        DateTimeField(tr("Время UTC"), f.time, { vm.update(vm.form.copy(time = it)) }, m, date = false) { v, set, mod ->
            Cell(
                tr("Время UTC"), v, set, mod, key(KeyAction.TIME_NOW),
                trailing = { SmallIcon(Icons.Filled.Refresh, tr("Текущее время") + " (F6)", 15.dp, vm::setNow) },
                // "Фиксировать время сохранения": the running clock until the cursor comes into the cell.
                over = if (vm.timeLive) { { RunningTime() } } else null,
            )
        }
    }
    val power = @Composable { m: Modifier -> Cell(tr("Мощность, Вт"), f.power, { vm.update(vm.form.copy(power = it)) }, m, mono = true) }
    fun Modifier.w(v: Int) = width(v.dp * b)
    if (w >= BLANK_MIDDLE) Line {
        val wide = w >= BLANK_WIDE
        call(h.weight(1f)); freq(h.w(122)); sent(h.w(98))
        if (wide) pickSent(h.w(110))
        rcvd(if (swl && wide) h.w(209) else h.w(98))
        if (wide && !swl) pickRcvd(h.w(110))
        date(h.w(100)); time(h.w(122)); power(h.w(94))
    } else {
        Line { call(h.weight(1f)); freq(h.w(122)); date(h.w(100)); time(h.w(122)) }
        val low = Modifier.height(CELL * b)
        Line {
            sent(low.w(98)); pickSent(low.weight(1f))
            rcvd(if (swl) low.weight(1f) else low.w(98))
            if (!swl) pickRcvd(low.weight(1f))
            power(low.w(94))
        }
    }
}

/** The clock of a new card; a function of its own, so each second redraws it and not the blank. */
@Composable
private fun RunningTime() {
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000 - tick % 1000) } }
    Text(TIME_SEC_FMT.format(utc(tick)), style = valueStyle(mono = true), maxLines = 1, softWrap = false)
}

/**
 * The line under the callsign, always there, so nothing below jumps: what is wrong, a repeat or a new band, the
 * callsigns of the log that begin so, where the station is.
 */
@Composable
private fun NoteLine(vm: AppState, callError: Boolean, b: Float) {
    val f = vm.form
    val x = LocalExtra.current
    val dupe = vm.dupe
    val repeat = remember(f.call, f.band, f.mode, f.date, f.id, vm.allQsos) { vm.dupeOf(f) }
    val (note, color) = when {
        vm.formError != null -> vm.formError!! to MaterialTheme.colorScheme.error
        repeat != null -> {
            val t = utc(repeat.timeUtc)
            val today = DATE_FMT.format(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC)) == f.date.trim()
            tr("Повтор") + ": " + tr("%s %s — уже было %s в %s UTC", repeat.band, repeat.mode, if (today) tr("сегодня") else DATE_FMT.format(t), TIME_FMT.format(t)) to MaterialTheme.colorScheme.error
        }
        dupeTint(dupe) != null -> dupe.note(f.band, f.mode).orEmpty() to (if (dupe == ru.r3xed.qsolog.data.Dupe.BAND) x.hlInk else dupeTint(dupe)!!)
        f.isNew && f.call.length >= 3 && vm.history.count == 0 -> tr("Новый позывной: связей ещё не было") to x.ok
        else -> "" to x.muted
    }
    Row(
        Modifier.fillMaxWidth().height(28.dp * b).background(MaterialTheme.colorScheme.background).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ru.r3xed.qsolog.data.Rda.note(f.adif["CNTY"], f.band, vm.rdaWorked)?.takeIf { (f.isNew || it.second) && !callError }?.let { (t, bad) ->
            Text(t, color = if (bad) MaterialTheme.colorScheme.error else x.ok, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.7f, fill = false))
        }
        if (note.isNotEmpty()) Text(note, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (f.isNew && !callError) {
            val list = remember(f.call, vm.allQsos) { vm.callSuggestions(f.call) }
            if (list.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Из журнала:"), fontSize = 13.sp, color = x.muted, maxLines = 1, softWrap = false)
                list.forEach { c -> Text(c, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false, modifier = Modifier.press(c) { vm.setCall(c) }) }
            }
            Box(Modifier.weight(1.4f, fill = false)) { CallPlaceLine(vm, TextStyle(fontSize = 13.sp), maxLines = 1) }
        }
    }
}

private const val PLUS = "+"

@Composable
private fun BandsAndModes(vm: AppState, w: Float, b: Float) {
    val f = vm.form
    val modes = MODES.filter { it in vm.enabledModes || it == f.mode } + listOfNotNull(f.mode.takeIf { it.isNotBlank() && it !in MODES })
    val bands = BANDS.filter { it in vm.enabledBands || it == f.band } + listOfNotNull(f.band.takeIf { it.isNotBlank() && it !in BANDS })
    val h = Modifier.height(30.dp * b)
    // "+": a mode that is off in the settings. Counts as one more button of the row.
    val more = ru.r3xed.qsolog.data.moreModes(vm.enabledModes, f.mode)
    val modeCells = if (more.isEmpty()) modes else modes + PLUS
    val modeCell = @Composable { m: String, cell: Modifier ->
        if (m == PLUS) MoreModes(more, vm::setMode, cell) { open -> Pick(PLUS, false, Modifier.fillMaxSize(), open) } else Pick(m, m == f.mode, cell) { vm.setMode(m) }
    }
    val label = @Composable { text: String, width: Int, missing: Boolean ->
        Box(h.width(width.dp * b).background(LocalExtra.current.field).padding(horizontal = 7.dp), contentAlignment = Alignment.CenterStart) {
            Text(text, fontSize = 12.sp, maxLines = 1, color = if (missing) MaterialTheme.colorScheme.error else LocalExtra.current.muted)
        }
    }
    if ((w - 130) / (modeCells.size + bands.size) >= 43) Line {
        label(tr("Вид"), 46, f.mode.isBlank())
        modeCells.forEach { m -> modeCell(m, h.weight(1f)) }
        label(tr("Диапазон"), 82, f.band.isBlank())
        bands.forEach { m -> Pick(m, m == f.band, h.weight(1f)) { vm.setBand(m) } }
    } else {
        // As many to a row as fit, the rest in the next one.
        val per = ((w - 84) / 46).toInt().coerceAtLeast(5)
        val rows = @Composable { text: String, items: List<String>, value: String, set: (String) -> Unit ->
            items.chunked(per).forEachIndexed { i, part ->
                Line {
                    label(if (i == 0) text else "", 82, value.isBlank())
                    part.forEach { m -> if (m == PLUS) modeCell(m, h.weight(1f)) else Pick(m, m == value, h.weight(1f)) { set(m) } }
                    if (i > 0) repeat(per - part.size) { Box(h.weight(1f).background(MaterialTheme.colorScheme.background)) }
                }
            }
        }
        rows(tr("Вид"), modeCells, f.mode, vm::setMode)
        rows(tr("Диапазон"), bands, f.band, vm::setBand)
    }
}

// ---------- the groups ----------

private fun label(key: String) = tr((AdifLabels.THEM[key] ?: AdifLabels.CONTACT[key] ?: AdifLabels.MINE[key] ?: AdifLabels.SPACE_WEATHER[key])!!)

@Composable
private fun Them(vm: AppState, b: Float, onPickQth: () -> Unit) = Group(tr("Корреспондент"), b) {
    val f = vm.form
    val h = Modifier.height(CELL * b)
    Line {
        Cell(tr("Имя"), f.name, { vm.update(vm.form.copy(name = it, infoFromQrz = false)) }, h.weight(2f))
        Cell(
            tr("QTH (город)"), f.qth, { vm.update(vm.form.copy(qth = it, infoFromQrz = false)) }, h.weight(2f),
            trailing = { SmallIcon(Icons.Filled.Place, tr("Указать QTH на карте"), 15.dp, onPickQth) },
        )
    }
    Line {
        Cell(tr("Страна"), f.country, { vm.update(vm.form.copy(country = it, infoFromQrz = false)) }, h.weight(2f))
        Adif(vm, "STATE", label("STATE"), b, 2f)
    }
    // The photo has a place of its own beside the last three lines, with or without one: nothing moves when it is found.
    Line {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(hair())) {
            Line {
                Cell(tr("Локатор"), f.locator, vm::setLocator, h.weight(1f), mono = true)
                Adif(vm, "CNTY", label("CNTY"), b); Adif(vm, "IOTA", "IOTA", b)
            }
            Line {
                Adif(vm, "CQZ", label("CQZ"), b, mono = true); Adif(vm, "ITUZ", label("ITUZ"), b, mono = true)
                Adif(vm, "CONT", label("CONT"), b, mono = true)
            }
            Line { Adif(vm, "DXCC", "DXCC", b, mono = true); Adif(vm, "QSL_VIA", label("QSL_VIA"), b); Adif(vm, "EMAIL", label("EMAIL"), b) }
        }
        Photo(vm, Modifier.width(96.dp * b).height(groupHeight(3, b) - HEAD * b - hair()))
    }
}

/** The station's photo from the callbook, or the one kept with a saved contact; a click opens it large. */
@Composable
private fun Photo(vm: AppState, modifier: Modifier) {
    val f = vm.form
    val x = LocalExtra.current
    val kept = remember(f.id, f.call, vm.savedPhotoTick) { vm.savedPhoto(f.id).ifBlank { if (f.call.length >= 3) vm.historyPhoto(f.call) else "" } }
    val photo = (vm.lookup as? Lookup.Found)?.info?.takeIf { it.call.equals(f.call, ignoreCase = true) }?.photo?.ifBlank { null } ?: kept
    // No photo: looked for by itself once the callsign has settled (a click on the place looks again).
    androidx.compose.runtime.LaunchedEffect(f.id, f.call, photo.isBlank()) {
        if (photo.isBlank() && f.call.length >= 3) { kotlinx.coroutines.delay(1200); vm.refreshPhoto(f.id, f.call, byItself = true) }
    }
    val canLook = photo.isBlank() && f.call.length >= 3 && !vm.photoLoading
    Box(
        modifier.background(x.field),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.AccountBox, null, Modifier.size(28.dp), tint = x.muted.copy(alpha = 0.5f))
            when {
                vm.photoLoading -> Text(tr("Ищу фото…"), fontSize = 11.sp, color = x.muted, maxLines = 1)
                // Nothing found: it says so, and the same place asks again.
                canLook -> Text(
                    vm.photoNote?.takeIf { it.first.equals(f.call, ignoreCase = true) }?.let { it.second + "\n" + tr("Запросить ещё раз") } ?: tr("Обновить фото"), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().press(tr("Обновить фото")) { vm.refreshPhoto(f.id, f.call) }.padding(4.dp),
                )
                else -> Text(tr("Фото"), fontSize = 11.sp, color = x.muted, maxLines = 1)
            }
            // Or a picture of one's own.
            if (canLook) Text(
                tr("Из файла"), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().press(tr("Из файла")) { pickPhotoFile()?.let { file -> vm.ownPhoto(f.id, f.call) { ownPhotoBytes(file) } } }.padding(4.dp),
            )
        }
        if (photo.isNotBlank()) androidx.compose.runtime.key(photo) { CallPhoto(photo, Modifier.fillMaxSize(), name = f.call, corner = 0.dp) }
    }
}

@Composable
private fun Contact(vm: AppState, focus: BlankFocus, b: Float) = Column(verticalArrangement = Arrangement.spacedBy(hair())) {
    val f = vm.form
    // "Заметки" (ADIF NOTES, for oneself) take half of the comment's place when there are any or they are asked for.
    var opened by remember(f.id, vm.newSavedTick) { mutableStateOf(false) }
    val notes = opened || !f.adif["NOTES"].isNullOrBlank()
    Head(tr("Связь"), b) { if (!notes) Link(tr("+ Заметки")) { opened = true } }
    Line { Cell(tr("Комментарий"), f.comment, { vm.update(vm.form.copy(comment = it)) }, Modifier.weight(1f).height(groupHeight(if (notes) 1 else 2, b) - HEAD * b - hair()), singleLine = notes, hint = tr("уходит в ADIF, HAMLOG, QRZ.com, Club Log и eQSL")) }
    if (notes) Line { Adif(vm, "NOTES", label("NOTES"), b, hint = tr("уходят в ADIF, QRZ.com, Club Log и eQSL, в HAMLOG — нет")) }
    Line {
        Adif(vm, ContestMode.SENT, tr("Код передан"), b, 1.2f, mono = true)
        Adif(vm, ContestMode.RCVD, tr("Код принят"), b, 1.15f, mono = true, modifier = focus.contestRcvd)
        Adif(vm, "CONTEST_ID", label("CONTEST_ID"), b, 1.65f)
    }
    Line { Adif(vm, "SUBMODE", label("SUBMODE"), b); Adif(vm, "PROP_MODE", label("PROP_MODE"), b) }
    Line {
        Tick(tr("QSL отпр."), f.qslSent, b) { vm.update(vm.form.copy(qslSent = it)) }
        Tick(tr("QSL получ."), f.qslRcvd, b) { vm.update(vm.form.copy(qslRcvd = it)) }
    }
}

@Composable
private fun RowScope.Tick(text: String, on: Boolean, b: Float, set: (Boolean) -> Unit) =
    Box(Modifier.weight(1.15f).height(CELL * b).background(MaterialTheme.colorScheme.background).press(text) { set(!on) }) {
        CellFrame(text) { Checkbox(on, null, Modifier.size(18.dp * b)) }
    }

@Composable
private fun Mine(vm: AppState, b: Float) = Group(tr("Моя станция"), b) {
    val f = vm.form
    val h = Modifier.height(CELL * b)
    Line {
        Cell(tr("Мой позывной"), f.myCall, { vm.update(vm.form.copy(myCall = it.uppercase())) }, h.weight(1f), mono = true)
        Cell(tr("Мой локатор"), f.myLocator, { vm.update(vm.form.copy(myLocator = it)) }, h.weight(1f), mono = true)
    }
    Line { Adif(vm, "OPERATOR", label("OPERATOR"), b); Adif(vm, "MY_CITY", label("MY_CITY"), b) }
    Line { Adif(vm, "MY_STATE", label("MY_STATE"), b); Adif(vm, "MY_CNTY", label("MY_CNTY"), b) }
    Line { Adif(vm, "MY_RIG", label("MY_RIG"), b); Adif(vm, "MY_ANTENNA", label("MY_ANTENNA"), b) }
    Line { Adif(vm, "SFI", "SFI", b, mono = true); Adif(vm, "A_INDEX", "A", b, mono = true); Adif(vm, "K_INDEX", "K", b, mono = true) }
}

/** When and where the station was worked: the bands by the modes, then the contacts, the newest first. */
@Composable
private fun Worked(vm: AppState, b: Float, modifier: Modifier) {
    val h = vm.history
    val x = LocalExtra.current
    if (h.count == 0 || vm.form.call.length < 3) {
        Column(modifier.background(MaterialTheme.colorScheme.background)) { Head(tr("Прошлые связи"), b) }
        return
    }
    val ink = x.hlInk
    var all by remember(vm.form.call) { mutableStateOf(false) }
    if (all) CallHistoryDialog(vm.form.call, h) { all = false }
    Column(modifier.background(x.hl).focusProperties { canFocus = false }.clickable(onClickLabel = tr("Показать все связи")) { all = true }) {
        Box(Modifier.fillMaxWidth().height(HEAD * b).background(x.hlBorder.copy(alpha = 0.35f)).padding(horizontal = 7.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                (if (vm.form.isNew) tr("Уже работали: %s QSO", h.count) else tr("Других QSO: %s", h.count)) + " ›",
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val text = @Composable { t: String, m: Modifier, bold: Boolean ->
                Text(t, fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, color = ink, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = m)
            }
            val group = ModeGroup.of(vm.form.mode)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Spacer(Modifier.weight(1.2f))
                ModeGroup.entries.forEach { text(it.title, Modifier.weight(1f), true) }
            }
            h.grid(vm.form.band).forEach { (band, counts) ->
                val here = band.equals(vm.form.band, ignoreCase = true)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    text(band, Modifier.weight(1.2f), here)
                    ModeGroup.entries.forEach { g ->
                        val n = counts[g] ?: 0
                        text(
                            if (n > 0) "$n" else "·",
                            Modifier.weight(1f).then(if (n > 0) Modifier.background(x.hlBorder.copy(alpha = 0.3f)) else Modifier).then(if (here && g == group) Modifier.border(2.dp, ink) else Modifier),
                            n > 0,
                        )
                    }
                }
            }
            Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(1.dp).background(x.hlBorder))
            BoxWithConstraints {
                val roomy = maxWidth.value / b >= 176
                Column {
                    h.all.take(30).forEach { q ->
                        val t = utc(q.timeUtc)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            text(SHORT_DATE.format(t) + if (roomy) " " + TIME_FMT.format(t) else "", Modifier, false)
                            text(q.band, Modifier, false)
                            text(q.mode, Modifier, false)
                        }
                    }
                }
            }
        }
    }
}

private val SHORT_DATE = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy")

/** The way to the station: the map (a click opens it large), under it the distance and both bearings. */
@Composable
private fun Route(vm: AppState, b: Float, onMap: () -> Unit, modifier: Modifier) {
    val f = vm.form
    val x = LocalExtra.current
    val me = vm.myPositionFor(f)
    val them = f.position
    Column(modifier, verticalArrangement = Arrangement.spacedBy(hair())) {
        Head(tr("Трасса"), b)
        Box(Modifier.fillMaxWidth().weight(1f).background(x.field), contentAlignment = Alignment.Center) {
            when {
                me != null && them != null -> {
                    AppDensity { TileMap(me, them, f.myCall.ifBlank { vm.settings.myCall }, f.call, interactive = false, modifier = Modifier.fillMaxSize()) }
                    Box(Modifier.fillMaxSize().press(tr("Карта"), onMap))
                }
                else -> {
                    val hint = if (me == null) tr("Укажите свой локатор в настройках") else if (f.call.length >= 3) tr("Нет координат: впишите локатор корреспондента") else ""
                    Text(hint, fontSize = 12.sp, lineHeight = 16.sp, color = x.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp))
                }
            }
        }
        val az = if (me != null && them != null) Geo.bearing(me, them).toInt() else null
        Line {
            val value = @Composable { name: String, text: String, weight: Float ->
                Box(Modifier.weight(weight).height(CELL * b).background(MaterialTheme.colorScheme.background)) {
                    CellFrame(name) { Text(text, style = valueStyle(mono = true), maxLines = 1, softWrap = false) }
                }
            }
            value(tr("Путь, км"), if (az != null) (if (f.approxPosition) "≈" else "") + formatKm(Geo.distanceKm(me!!, them!!)).substringBeforeLast(' ') else "—", 1.15f)
            value(tr("Азимут"), az?.let { "$it°" } ?: "—", 1f)
            value(tr("Длинный"), az?.let { "${(it + 180) % 360}°" } ?: "—", 1.15f)
        }
    }
}

/** Anything else the imported log carried, under its ADIF name (the program's own marks are not for editing). */
@Composable
private fun OtherFields(vm: AppState, w: Float, b: Float) {
    val other = vm.form.adif.keys.filter { it !in AdifLabels.KNOWN && !it.startsWith("APP_QSOLOG_") && it !in ExportFormat.FIELDS && it !in OnlineLog.FIELDS }
    if (other.isEmpty()) return
    val per = if (w >= BLANK_WIDE) 6 else if (w >= BLANK_MIDDLE) 4 else 3
    Group(tr("Другие поля ADIF"), b) {
        other.chunked(per).forEach { part ->
            Line {
                part.forEach { Adif(vm, it, it, b) }
                repeat(per - part.size) { Box(Modifier.weight(1f).height(CELL * b).background(MaterialTheme.colorScheme.background)) }
            }
        }
    }
}

/** When the contact went into files and to the online logs: a cell each, ✕ takes the mark off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Exported(vm: AppState, w: Float, b: Float) {
    val adif = vm.form.adif
    val x = LocalExtra.current
    class Mark(val title: String, val on: Boolean, val text: String, val more: String, val clear: () -> Unit)
    val marks = ExportFormat.entries.map { e ->
        val at = e.exportedAt(adif)
        Mark(e.title, at != null, at ?: tr("нет"), "") { vm.clearExportMark(e) }
    } + OnlineLog.entries.map { log ->
        val at = log.sentAt(adif)
        val back = when (log) {
            OnlineLog.EQSL -> ru.r3xed.qsolog.data.Eqsl.receivedAt(adif)?.let { tr(" · eQSL получена %s", it).trimEnd() }
            OnlineLog.LOTW -> ru.r3xed.qsolog.data.Lotw.receivedAt(adif)?.let { tr(" · подтверждена в LoTW %s", it).trimEnd() }
            else -> null
        }.orEmpty()
        val text = when { at == null -> tr("нет"); log.isQueued(adif) -> "TQSL $at"; else -> at.ifBlank { tr("выгружена") } }
        Mark(log.title, at != null, (if (back.isNotEmpty()) "✓ " else "") + text, back.removePrefix(" · ")) { vm.clearUploadMark(log) }
    }
    val per = if (w >= BLANK_WIDE) marks.size else if (w >= BLANK_MIDDLE) (marks.size + 1) / 2 else 3
    Group(tr("Экспорт"), b) {
        marks.chunked(per).forEach { part ->
            Line {
                part.forEach { m ->
                    TooltipArea(
                        tooltip = {
                            Text(
                                listOf(m.title + ": " + m.text.removePrefix("✓ "), m.more).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 12.sp,
                                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, MaterialTheme.colorScheme.outline).padding(6.dp),
                            )
                        },
                        modifier = Modifier.weight(1f).height(CELL * b).background(MaterialTheme.colorScheme.background),
                    ) {
                        CellFrame(m.title, trailing = if (m.on) { { SmallIcon(Icons.Filled.Close, tr("Снять"), 13.dp, m.clear) } } else null) {
                            Text(m.text, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (m.on) MaterialTheme.colorScheme.onSurface else x.muted)
                        }
                    }
                }
                repeat(per - part.size) { Box(Modifier.weight(1f).height(CELL * b).background(MaterialTheme.colorScheme.background)) }
            }
        }
    }
}

// ---------- the bottom line ----------

@Composable
private fun BottomLine(vm: AppState, b: Float, onSave: () -> Unit, onNext: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(42.dp * b).background(LocalExtra.current.field).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val shape = RoundedCornerShape(4.dp)
        val pad = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
        val h = Modifier.height(30.dp * b)
        val text = @Composable { t: String, key: String ->
            Text(t, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            if (key.isNotEmpty()) Text("  $key", fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
        val plain = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onSurface)
        if (!vm.form.isNew) {
            OutlinedButton(
                onDelete, h, shape = shape, contentPadding = pad, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.error),
            ) { text(tr("Удалить"), "") }
            OutlinedButton(onShare, h, shape = shape, contentPadding = pad, colors = plain) { text(tr("Отправить"), "") }
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { LookupNote(vm) }
        if (vm.form.isNew) OutlinedButton(onNext, h, shape = shape, contentPadding = pad, colors = plain) { text(tr("Следующая"), KeyMap.label(KeyAction.SAVE_NEXT, IS_MAC)) }
        Button(onSave, h, shape = shape, contentPadding = pad) { text(tr("Сохранить"), KeyMap.label(KeyAction.SAVE, IS_MAC)) }
    }
}

/** Where the station's data came from, or why there is none, and what can be done about it. */
@Composable
private fun RowScope.LookupNote(vm: AppState) {
    val lookup = vm.lookup
    if (vm.form.call.length < 3) return
    val settings = tr("Настройки") to { vm.openSettings(from = Pane.Edit) }
    val again = tr("Повторить") to { vm.retryLookup() }
    val (text, action) = when (lookup) {
        Lookup.Loading -> tr("Ищу на QRZ.ru…") to null
        Lookup.NotFound -> tr("На QRZ.ru такого позывного нет") to null
        is Lookup.FromHistory -> {
            val from = tr("Из истории поиска: %s, %s", sourceTitle(lookup.entry.source), DATE_FMT.format(utc(lookup.entry.searchedAt)))
            (lookup.problem?.let { "$from · $it" } ?: from) to again.takeIf { lookup.problem != null }
        }
        is Lookup.FromLog -> tr("Из журнала: связь %s", DATE_FMT.format(utc(lookup.qso.timeUtc))) to (tr("Из справочников") to { vm.retryLookup() })
        is Lookup.Approx -> {
            val why = lookup.qrzProblem ?: if (!vm.hasQrzAccount) tr("Имя и точный QTH — с учётной записью QRZ.ru или бесплатной QRZ.com (настройки)") else tr("На QRZ.ru такого позывного нет")
            why to when { lookup.qrzProblem != null -> again; !vm.hasQrzAccount -> settings; else -> null }
        }
        is Lookup.Failed -> lookup.message to (if (lookup.noAccount) settings else again)
        else -> "" to null
    }
    if (lookup == Lookup.Loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
    if (text.isNotEmpty()) Text(text, fontSize = 12.sp, lineHeight = 15.sp, color = LocalExtra.current.muted, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
    if (action != null) Link(action.first, onClick = action.second)
}
