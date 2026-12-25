package ru.r3xed.qsolog.ui

import androidx.compose.ui.focus.focusProperties
import androidx.compose.material.icons.filled.CloudUpload
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.data.ExportFormat

import androidx.compose.foundation.layout.heightIn

import ru.r3xed.qsolog.tr
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import ru.r3xed.qsolog.NEXT_SHORTCUT
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import ru.r3xed.qsolog.data.defaultRst
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.Pane
import ru.r3xed.qsolog.SAVE_SHORTCUT
import ru.r3xed.qsolog.DATE_FMT
import ru.r3xed.qsolog.Lookup
import ru.r3xed.qsolog.TIME_FMT
import ru.r3xed.qsolog.data.AdifLabels
import ru.r3xed.qsolog.data.ContestMode
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.MODES
import ru.r3xed.qsolog.utc


/**
 * The card of a contact. [blank] — the card of the table mode (wish 12.12.2026): cells with every field in sight, see
 * [BlankCard]; [fill] — it has a window of its own to fill, otherwise it is as high as it needs.
 */
@Composable
fun EditPane(vm: AppState, blank: Boolean = false, fill: Boolean = true) {
    val f = vm.form
    val x = LocalExtra.current
    var showMap by remember(vm.editSession) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val error = vm.formError
    // A new contact gets the current UTC time on its own: show it as one line, the fields open on ✎.
    var editTime by remember(vm.editSession) { mutableStateOf(!f.isNew) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val callFocus = remember { FocusRequester() }
    val freqFocus = remember { FocusRequester() }
    val rstFocus = remember { FocusRequester() }
    val rstRcvdFocus = remember { FocusRequester() }

    // Closing a card with typed data asks first (Esc does the same, see Main.kt).
    val close = vm::requestClose

    // Show a save problem where it is: the callsign at the top, the date/time fields opened.
    fun showSaveError(error: String?) {
        when {
            error == CALL_ERROR -> { scope.launch { scroll.animateScrollTo(0) }; callFocus.requestFocus() }
            error != null -> editTime = true
        }
    }
    val focusManager = LocalFocusManager.current
    var callFocused by remember { mutableStateOf(false) }
    var rstSentFocused by remember { mutableStateOf(false) }
    var rstRcvdFocused by remember { mutableStateOf(false) }
    var contestRcvdFocused by remember { mutableStateOf(false) }
    val contestRcvdFocus = remember { FocusRequester() }
    // Space goes round the fields as in classic loggers: callsign → RST sent → RST received → callsign
    // (a contest contact: callsign ↔ received code).
    fun spaceNext(): Boolean {
        val contest = ContestMode.isContest(vm.form.adif)
        when {
            callFocused -> if (!vm.runCallCommand()) (if (contest) contestRcvdFocus else rstFocus).requestFocus()
            rstSentFocused -> rstRcvdFocus.requestFocus()
            rstRcvdFocused -> (if (contest) contestRcvdFocus else callFocus).requestFocus()
            contestRcvdFocused -> callFocus.requestFocus()
            else -> return false
        }
        return true
    }
    // Ctrl+D (⌘D) in a saved card, from the keyboard or the menu bar.
    LaunchedEffect(vm.askDeleteCard) { if (vm.askDeleteCard) { vm.askDeleteCard = false; if (!vm.form.isNew) confirmDelete = true } }

    val me = vm.myPositionFor(vm.form)
    val them = f.position

    // Keyboard-first entry: Space goes round callsign → RST sent → RST received, Enter logs the contact from any field
    // (a new card: saves and opens the next one; "20m", "CW", "14195" in the callsign switch band, mode or frequency
    // instead), ↑ in an empty callsign opens the contact just logged, Alt+W or Ctrl+Esc wipes a new card, Esc closes
    // the card (see Main.kt), Ctrl+D deletes a saved one. Shift+Enter is a new line in the comment.
    // Alt+1…9 picks the n-th band that is switched on, Alt+Shift+1…9 the n-th mode.
    // F2–F5 jump to the callsign, frequency and reports, F6 sets the current time, F8 saves and opens the next card,
    // F12 saves (F1 and F9 work in the whole window, see Main.kt).
    Column(
        (if (blank && !fill) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).background(MaterialTheme.colorScheme.background).onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val digit = DIGIT_KEYS.indexOf(e.key)
            val c = e.chord()
            fun hit(a: KeyAction) = KeyMap.hit(a, c)
            when {
                hit(KeyAction.LOG_ENTER) -> {
                    when {
                        callFocused && vm.runCallCommand() -> {}
                        vm.form.isNew -> showSaveError(vm.saveAndNext())
                        else -> showSaveError(vm.trySave())
                    }
                    true
                }
                hit(KeyAction.SPACE_NEXT) -> spaceNext()
                hit(KeyAction.DELETE_SAVED) && !vm.form.isNew -> { confirmDelete = true; true }
                e.key == Key.DirectionUp && callFocused && f.isNew && f.call.isEmpty() -> { vm.editLast(); true }
                hit(KeyAction.FOCUS_CALL) -> { callFocus.requestFocus(); true }
                hit(KeyAction.CLEAR_CALL) -> { vm.setCall(""); callFocus.requestFocus(); true }
                hit(KeyAction.FOCUS_FREQ) -> { freqFocus.requestFocus(); true }
                hit(KeyAction.FOCUS_RST_SENT) -> { rstFocus.requestFocus(); true }
                hit(KeyAction.FOCUS_RST_RCVD) -> { rstRcvdFocus.requestFocus(); true }
                hit(KeyAction.TIME_NOW) -> { vm.setNow(); true }
                // F7: a voice note for this card, as the microphone button above does.
                hit(KeyAction.VOICE) -> { if (vm.cardRecordingSince != null) vm.stopCardRecording() else if (f.isNew && f.audio.isBlank()) vm.startCardRecording(); true }
                hit(KeyAction.SAVE_NEXT) -> { if (f.isNew) showSaveError(vm.saveAndNext()); true }
                hit(KeyAction.SAVE) -> { showSaveError(vm.trySave()); true }
                e.isAltPressed && digit >= 0 && !e.isShiftPressed -> {
                    BANDS.filter { it in vm.enabledBands }.getOrNull(digit)?.let(vm::setBand)
                    true
                }
                e.isAltPressed && digit >= 0 && e.isShiftPressed -> {
                    MODES.filter { it in vm.enabledModes }.getOrNull(digit)?.let(vm::setMode)
                    true
                }
                else -> false
            }
        },
    ) {
      if (blank) {
        BlankCard(
            vm,
            BlankFocus(
                call = Modifier.focusRequester(callFocus).onFocusChanged { callFocused = it.isFocused },
                freq = Modifier.focusRequester(freqFocus),
                rst = Modifier.focusRequester(rstFocus).onFocusChanged { rstSentFocused = it.isFocused },
                rcvd = Modifier.focusRequester(rstRcvdFocus).onFocusChanged { rstRcvdFocused = it.isFocused },
                // Space leaves the code for the callsign in a contest contact only.
                contestRcvd = Modifier.focusRequester(contestRcvdFocus).onFocusChanged { contestRcvdFocused = it.isFocused && ContestMode.isContest(vm.form.adif) },
            ),
            fill = fill, callError = error == CALL_ERROR, onClose = close,
            onSave = { showSaveError(vm.trySave()) }, onNext = { showSaveError(vm.saveAndNext()) },
            onDelete = { confirmDelete = true },
            onShare = {
                val form = vm.form
                shareForm(form, vm.myPositionFor(form), form.audio.ifBlank { null }?.let { vm.voice.file(it) }, vm::say)
            },
            onMap = { showMap = true }, onFocusCall = { callFocus.requestFocus() },
        )
      } else {
      Column(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Close, tr("Закрыть (Esc)"), Modifier.size(30.dp))
            }
            Text(if (f.isNew) tr("Новый QSO") else tr("Запись QSO"), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(16.dp))
            // Time of the contact in the header: one line until ✎ opens the date and time fields below.
            if (!editTime) Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(x.field)
                    .clickable(onClickLabel = tr("Изменить дату и время")) { editTime = true }
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Schedule, null, Modifier.size(20.dp), tint = x.muted)
                Spacer(Modifier.width(8.dp))
                CardClock(vm)
                IconButton(onClick = vm::setNow) { Icon(Icons.Filled.Refresh, tr("Текущее время") + " (F6)") }
            }
            Spacer(Modifier.weight(1f))
            // A voice note for a card typed by hand: offered once QRZ.ru has found the station, runs until ■ or "Сохранить".
            val since = vm.cardRecordingSince
            if (since != null) CardRecording(since, onStop = vm::stopCardRecording)
            else if (f.isNew && f.audio.isBlank() && vm.lookup is Lookup.Found) {
                IconButton(onClick = vm::startCardRecording, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.Mic, tr("Записать голосовую заметку"), Modifier.size(28.dp), tint = x.muted.copy(alpha = 0.6f))
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // What is typed comes first and never moves: the station's data, found later, shows up below the reports.
            // --- callsign and frequency ---
            // IntrinsicSize.Min: the play button takes the height of the field; top padding skips the floating label.
            val dupe = vm.dupe
            val tint = dupeTint(dupe)
            // Reports: field and the usual values one click away on the same line, digits unless the mode reports in dB.
            val quick = quickReports(f.mode)
            val rstKeyboard = if (quick.first().startsWith("-")) KeyboardType.Text else KeyboardType.Number
            val swl = ru.r3xed.qsolog.data.Swl.isSwl(f.adif)
            val rstWidth = 150.dp * LocalTextBoost.current
            val sentReport = @Composable { m: Modifier ->
                Row(m, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    RstField(if (swl) tr("Мой RST") else tr("RST отправлен"), f.rstSent, { vm.update(vm.form.copy(rstSent = it)) }, Modifier.width(rstWidth).focusRequester(rstFocus).onFocusChanged { rstSentFocused = it.isFocused }, rstKeyboard, onNext = { rstRcvdFocus.requestFocus() })
                    QuickValues(quick, f.rstSent, Modifier.weight(1f).padding(bottom = 6.dp)) { vm.update(vm.form.copy(rstSent = it)) }
                }
            }
            val rcvdReport = @Composable { m: Modifier ->
                Row(m, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    // A listener's report: in place of the received RST — whom the heard station was working.
                    if (swl) Field(
                        tr("Работал с"), ru.r3xed.qsolog.data.Swl.with(f.adif), { vm.setAdif(ru.r3xed.qsolog.data.Swl.WITH, it.uppercase().trim()) },
                        Modifier.weight(1f).focusRequester(rstRcvdFocus).onFocusChanged { rstRcvdFocused = it.isFocused }, mono = true, capitalize = true, last = true,
                    ) else {
                        RstField(tr("RST принят"), f.rstRcvd, { vm.update(vm.form.copy(rstRcvd = it)) }, Modifier.width(rstWidth).focusRequester(rstRcvdFocus).onFocusChanged { rstRcvdFocused = it.isFocused }, rstKeyboard, onNext = null)
                        QuickValues(quick, f.rstRcvd, Modifier.weight(1f).padding(bottom = 6.dp)) { vm.update(vm.form.copy(rstRcvd = it)) }
                    }
                }
            }
            val callField = @Composable { m: Modifier ->
                OutlinedTextField(
                    value = vm.callField,
                    onValueChange = vm::setCallField,
                    modifier = m.focusRequester(callFocus).onFocusChanged { callFocused = it.isFocused },
                    label = { Text((if (ru.r3xed.qsolog.data.Swl.isSwl(f.adif)) tr("Слышал (позывной)") else tr("Позывной корреспондента")), fontSize = 16.sp) },
                    // ⌫ wipes the whole callsign, the cursor stays in the field.
                    trailingIcon = if (f.call.isNotEmpty()) { { ClearButton { vm.setCall(""); callFocus.requestFocus() } } } else null,
                    isError = error == CALL_ERROR,
                    supportingText = if (error == CALL_ERROR) { { Text(CALL_ERROR) } } else null,
                    textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = 1.sp),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrect = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    // "Далее" goes to what is usually typed next: the frequency, or the report if it is already there.
                    keyboardActions = KeyboardActions(onNext = { if (f.freq.isBlank()) freqFocus.requestFocus() else rstFocus.requestFocus() }),
                    // A repeat, this band in another mode, a new band: the field takes the colour (see [dupeTint]).
                    colors = if (tint != null) OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = tint, focusedBorderColor = tint,
                        unfocusedContainerColor = tint.copy(alpha = 0.14f), focusedContainerColor = tint.copy(alpha = 0.14f),
                    ) else OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.primary),
                )
            }
            val freqField = @Composable { m: Modifier ->
                // Frequency next to the callsign: typing it picks the band below by itself.
                Field(tr("Частота, МГц"), f.freq, vm::setFreq, m.padding(top = 8.dp).focusRequester(freqFocus), KeyboardType.Decimal, mono = true, onNext = { rstFocus.requestFocus() })
            }
            BoxWithConstraints {
                val freqWidth = 190.dp * LocalTextBoost.current
                // A narrow card (a small window): the frequency goes under the callsign, which needs the room for itself.
                val beside = maxWidth >= freqWidth * 2.2f
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        callField(Modifier.weight(1f))
                        if (beside) freqField(Modifier.width(freqWidth))
                        if (f.audio.isNotBlank()) {
                            AudioPlayButton(
                                vm.voice.file(f.audio),
                                onDelete = vm::removeAudio,
                                onShare = {
                                    val form = vm.form
                                    shareForm(form, vm.myPositionFor(form), vm.voice.file(form.audio), vm::say)
                                },
                                modifier = Modifier.fillMaxHeight().padding(top = 8.dp),
                            )
                        }
                    }
                    if (!beside) freqField(Modifier.fillMaxWidth())
                }
                // Here, not beside the box: the fields are composed only when the width is known, and an effect outside ran before them.
                LaunchedEffect(vm.editSession) { if (f.isNew || vm.openedByKeys) callFocus.requestFocus() }
            }
            if (tint != null && error != CALL_ERROR) dupe.note(f.band, f.mode)?.let { Text(it, color = tint, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            RdaNote(vm)
            if (f.isNew) CallPlaceLine(vm)
            RigLine(vm)
            CwBar(vm)
            // Callsigns from the log that start with what is typed: one click instead of the rest.
            if (f.isNew) CallSuggestions(vm) { call ->
                vm.setCall(call)
                if (f.freq.isBlank()) freqFocus.requestFocus() else rstFocus.requestFocus()
            }

            // --- date/time, opened from the header ---
            if (editTime) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DateTimeField(tr("Дата UTC"), f.date, { vm.update(f.copy(date = it)) }, Modifier.weight(1.3f), date = true)
                    DateTimeField(tr("Время UTC"), f.time, { vm.update(f.copy(time = it)) }, Modifier.weight(1f), date = false)
                    IconButton(onClick = vm::setNow, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.Refresh, tr("Текущее время") + " (F6)") }
                }
            }

            // One scrolling row each, the label on its left: what is switched on in the settings, plus the record's own
            // value if that one is off. Nothing to choose from (one value on, and the record has it) — the label alone shows it.
            val modes = MODES.filter { it in vm.enabledModes || it == f.mode } + listOfNotNull(f.mode.takeIf { it.isNotBlank() && it !in MODES })
            val bands = BANDS.filter { it in vm.enabledBands || it == f.band } + listOfNotNull(f.band.takeIf { it.isNotBlank() && it !in BANDS })
            ChoiceRow(tr("Вид связи"), modes, f.mode, ru.r3xed.qsolog.data.moreModes(vm.enabledModes, f.mode), vm::setMode)
            ChoiceRow(tr("Диапазон"), bands, f.band, onPick = vm::setBand)

            BoxWithConstraints {
                // Side by side the usual values have no room in a narrow card: one under the other then.
                if (maxWidth >= rstWidth * 2 + 200.dp) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    sentReport(Modifier.weight(1f))
                    rcvdReport(Modifier.weight(1f))
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sentReport(Modifier.fillMaxWidth())
                    rcvdReport(Modifier.fillMaxWidth())
                }
            }
            // A contest contact: the exchanged numbers right under the reports, as in the contest card.
            val contest = ContestMode.isContest(f.adif)
            if (contest) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(tr("Код передан"), f.adif[ContestMode.SENT].orEmpty(), { vm.setAdif(ContestMode.SENT, it) }, Modifier.weight(1f), KeyboardType.Number, mono = true)
                Field(tr("Код принят"), f.adif[ContestMode.RCVD].orEmpty(), { vm.setAdif(ContestMode.RCVD, it) }, Modifier.weight(1f).focusRequester(contestRcvdFocus).onFocusChanged { contestRcvdFocused = it.isFocused }, KeyboardType.Number, mono = true, last = true)
            }

            // --- two columns: who the station is and how far | whether and when it was worked ---
            // In the narrowest window the two go one under the other.
            BoxWithConstraints {
                val wide = maxWidth >= 640.dp
                val left = @Composable { StationCard(vm) }
                val right = @Composable {
                    DupeCard(vm)
                    HistoryCard(vm)
                }
                if (wide) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) { left() }
                    if (f.call.length >= 3) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) { right() }
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    left()
                    right()
                }
            }
            // --- distance & map, the whole width of the card ---
            DistanceCard(vm, onOpenMap = { showMap = true })

            // --- all fields: each group opens on its own, the header says how many fields are filled ---
            Label(tr("Все поля ADIF"))
            val filled = { keys: Collection<String> -> keys.count { !f.adif[it].isNullOrBlank() } }
            // Name, QTH, country and locator are edited in the card at the top; only fields found nowhere else here.
            val themGroup = @Composable { FieldGroup(tr("Корреспондент"), filled(AdifLabels.THEM.keys)) { AdifFields(vm, AdifLabels.THEM) } }
            // End time and receive band/frequency are filled from the main fields, see AdifLabels.DERIVED.
            val contactGroup = @Composable { FieldGroup(
                tr("Связь"),
                filled(AdifLabels.CONTACT.keys) + listOf(f.power.isNotBlank(), f.qslSent, f.qslRcvd, f.comment.isNotBlank()).count { it },
            ) {
                Field(tr("Мощность, Вт"), f.power, { vm.update(f.copy(power = it)) }, Modifier.fillMaxWidth(), KeyboardType.Number, mono = true)
                AdifFields(vm, if (contest) AdifLabels.CONTACT.filterKeys { it != ContestMode.SENT && it != ContestMode.RCVD } else AdifLabels.CONTACT)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(f.qslSent, { vm.update(f.copy(qslSent = it)) })
                    Text(tr("QSL отправлена"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.clickable { vm.update(f.copy(qslSent = !f.qslSent)) })
                    Spacer(Modifier.width(16.dp))
                    Checkbox(f.qslRcvd, { vm.update(f.copy(qslRcvd = it)) })
                    Text(tr("QSL получена"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.clickable { vm.update(f.copy(qslRcvd = !f.qslRcvd)) })
                }
                OutlinedTextField(
                    value = f.comment, onValueChange = { vm.update(f.copy(comment = it)) },
                    modifier = Modifier.fillMaxWidth(), label = { Text(tr("Комментарий")) },
                    textStyle = MaterialTheme.typography.bodyLarge, minLines = 2, shape = RoundedCornerShape(12.dp),
                )
            } }
            val mineGroup = @Composable { FieldGroup(tr("Моя станция"), filled(AdifLabels.MINE.keys) + listOf(f.myCall, f.myLocator).count { it.isNotBlank() }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(tr("Мой позывной"), f.myCall, { vm.update(f.copy(myCall = it.uppercase())) }, Modifier.weight(1f), mono = true)
                    Field(tr("Мой локатор"), f.myLocator, { vm.update(f.copy(myLocator = it)) }, Modifier.weight(1f), mono = true)
                }
                AdifFields(vm, AdifLabels.MINE)
            } }
            val weatherGroup = @Composable { FieldGroup(tr("Прохождение"), filled(AdifLabels.SPACE_WEATHER.keys)) { AdifFields(vm, AdifLabels.SPACE_WEATHER, perRow = 3) } }
            // Anything else the imported log carried, shown under its ADIF name.
            val other = f.adif.keys.filter { it !in AdifLabels.KNOWN && it !in ExportFormat.FIELDS && it !in ru.r3xed.qsolog.data.OnlineLog.FIELDS }
            val otherGroup = @Composable { if (other.isNotEmpty()) FieldGroup(tr("Другие поля ADIF"), filled(other)) { AdifFields(vm, other.associateWith { it }) } }
            themGroup(); contactGroup()
            // Not in a new card: the station's data come from the settings, and the conditions are nothing to type.
            if (!f.isNew) { mineGroup(); weatherGroup() }
            otherGroup()

            // --- at the very bottom: when this contact went into ADIF, CSV and contest-report files ---
            if (!f.isNew) ExportMarks(f.adif, onClear = vm::clearExportMark, onClearOnline = vm::clearUploadMark)
            Spacer(Modifier.height(8.dp))
        }
      }

      // --- bottom bar ---
      Column {
        val barHeight = 60.dp
        HorizontalDivider(color = x.line)
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            error?.takeIf { it != CALL_ERROR }?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
            }
            BoxWithConstraints {
            // A narrow card: the buttons without their keys, so that both names fit.
            val roomy = maxWidth >= 480.dp * LocalTextBoost.current
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!f.isNew) {
                    // Bin icon only; the confirmation dialog still asks before anything is deleted.
                    OutlinedIconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.size(barHeight),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.error),
                        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Icon(Icons.Filled.DeleteOutline, tr("Удалить связь"), Modifier.size(28.dp)) }
                    // Saved records only: the contact as text (clipboard), with its voice note saved next to a .txt if there is one.
                    FilledTonalIconButton(
                        onClick = {
                            val form = vm.form
                            shareForm(form, vm.myPositionFor(form), form.audio.ifBlank { null }?.let { vm.voice.file(it) }, vm::say)
                        },
                        modifier = Modifier.size(barHeight),
                        shape = RoundedCornerShape(16.dp),
                    ) { Icon(Icons.Filled.Share, tr("Отправить QSO"), Modifier.size(28.dp)) }
                }
                // New card: "＋ Следующая" saves and opens the next card on the same band, mode and frequency.
                if (f.isNew) FilledTonalButton(
                    onClick = { showSaveError(vm.saveAndNext()) },
                    modifier = Modifier.height(barHeight),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (roomy) 24.dp else 12.dp),
                ) {
                    if (roomy) {
                        Icon(Icons.Filled.Add, null, Modifier.size(24.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(tr("Следующая"), fontSize = if (roomy) 18.sp else 16.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                    if (roomy) Spacer(Modifier.width(8.dp))
                    if (roomy) Text(listOf(KeyMap.label(KeyAction.SAVE_NEXT, ru.r3xed.qsolog.IS_MAC), NEXT_SHORTCUT).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 13.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
                }
                Button(
                    onClick = { showSaveError(vm.trySave()) },
                    modifier = Modifier.weight(1f).height(barHeight),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (roomy) 24.dp else 8.dp),
                ) {
                    Text(tr("Сохранить"), fontSize = if (roomy) 21.sp else 16.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                    if (roomy) Spacer(Modifier.width(10.dp))
                    if (roomy) Text(listOf(KeyMap.label(KeyAction.SAVE, ru.r3xed.qsolog.IS_MAC), SAVE_SHORTCUT).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f))
                }
            }
            }
        }
      }
      }
    }

    if (showMap && me != null && them != null) MapOverlay(vm, onClose = { showMap = false })

    if (vm.confirmClose) {
        AlertDialog(
            onDismissRequest = { vm.confirmClose = false },
            title = { Text(tr("Закрыть без сохранения?")) },
            text = {
                Text(
                    (if (f.isNew && f.audio.isNotBlank()) tr("Введённые данные и голосовая заметка будут потеряны.") else tr("Введённые изменения не сохранятся.")) +
                        "\n\n" + tr("Enter — закрыть, Esc — продолжить ввод"),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.enterKey { vm.confirmClose = false; vm.closeEditor() },
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmClose = false; vm.closeEditor() }) { Text(tr("Закрыть"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { Button(onClick = { vm.confirmClose = false }) { Text(tr("Продолжить ввод")) } },
        )
    }

    if (confirmDelete) {
        val when_ = "${f.date}, ${f.time} UTC"
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Удалить связь с %s?", f.call)) },
            text = {
                Text(
                    tr("%s, %s %s. Запись пропадёт из лога.", when_, f.band, f.mode) + "\n\n" + tr("Enter — удалить, Esc — отмена"),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.enterKey { confirmDelete = false; vm.deleteCurrent() },
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmDelete = false; vm.deleteCurrent() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                ) { Text(tr("Удалить")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Отмена")) } },
        )
    }
}

/** The time of the card; a function of its own, so the running clock redraws itself once a second and not the card. */
@Composable
private fun CardClock(vm: AppState) {
    val f = vm.form
    val x = LocalExtra.current
    // "Фиксировать время сохранения": the clock runs until the contact is saved.
    val live = vm.timeLive
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    if (live) LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000 - tick % 1000) } }
    val now = if (live) utc(tick) else null
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)) { append(now?.let(TIME_SEC_FMT::format) ?: f.time) }
            withStyle(SpanStyle(fontSize = 13.sp, color = x.muted)) { append(" UTC  ") }
            withStyle(SpanStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp)) { append(now?.let(DATE_FMT::format) ?: f.date) }
        },
        maxLines = 1,
    )
}

/**
 * Where the station is by its callsign alone, at once and without the internet (wish 12.12.2026): the country or the
 * region, the distance, the short and the long path, the zones, the local time there. One quiet line under the callsign.
 */
@Composable
internal fun CallPlaceLine(vm: AppState, style: TextStyle = MaterialTheme.typography.bodyMedium, maxLines: Int = 2) {
    val call = vm.form.call
    if (call.length < 2) return
    val place = remember(call) { ru.r3xed.qsolog.data.CallPlace.of(call) } ?: return
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000) } }
    val me = vm.myPositionFor(vm.form)
    // The station's own position once it is known; until then the region's or the country's.
    val exact = vm.form.position?.takeIf { !vm.form.approxPosition }
    val them = exact ?: place.position
    val path = me?.let {
        val az = Geo.bearing(it, them).toInt()
        (if (exact == null) "≈ " else "") + formatKm(Geo.distanceKm(it, them)) + " · " + tr("азимут %s° / длинный %s°", az, (az + 180) % 360)
    }
    Text(
        listOfNotNull(place.title, path, "CQ ${place.cqZone} · ITU ${place.ituZone}", tr("там ≈ %s", "%02d:%02d".format(place.localTime(now).hour, place.localTime(now).minute))).joinToString(" · "),
        style = style, color = LocalExtra.current.muted, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
}

/** Name, city and locator of the other station, in large type. */
/** "Указать QTH на карте": opens [QthPickerDialog]. */
@Composable
private fun QthMapButton(ink: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
        Icon(Icons.Filled.Place, null, tint = ink)
        Text(tr("Указать QTH на карте"), fontSize = 16.sp, color = ink, modifier = Modifier.padding(start = 6.dp))
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun StationCard(vm: AppState) {
    val f = vm.form
    val x = LocalExtra.current
    val lookup = vm.lookup
    if (f.call.length < 3 && f.name.isBlank()) return
    // The only place to edit name, QTH, country and locator: tap the pencil, the card turns into fields.
    var editing by remember(f.id, f.createdAt) { mutableStateOf(false) }
    // "QTH на карте": the callbooks gave no QTH — the town is found by name and its square picked on the map.
    var picker by remember { mutableStateOf(false) }
    if (picker) QthPickerDialog(
        initial = f.qth, start = vm.settings.myPosition, search = vm::searchPlaces,
        onPick = { name, p -> picker = false; vm.setPlace(name, p) }, onDismiss = { picker = false },
    )
    // The photo from QRZ.ru / QRZ.com while the card is filled.
    // A saved contact: the photo this device kept when it was logged (nowhere else, not synced).
    val kept = remember(f.id, vm.savedPhotoTick) { vm.savedPhoto(f.id) }
    val photo = (lookup as? Lookup.Found)?.info?.takeIf { it.call.equals(f.call, ignoreCase = true) }?.photo?.ifBlank { null } ?: kept

    val hasInfo = f.name.isNotBlank() || f.qth.isNotBlank() || f.country.isNotBlank() || f.locator.isNotBlank()
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val ink = MaterialTheme.colorScheme.onPrimaryContainer
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Корреспондент"), style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.75f), modifier = Modifier.weight(1f))
            IconButton(onClick = { editing = !editing }) {
                Icon(if (editing) Icons.Filled.Check else Icons.Filled.Edit, if (editing) tr("Готово") else tr("Изменить данные корреспондента"), tint = ink)
            }
        }
        if (editing) {
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(tr("Имя"), f.name, { vm.update(f.copy(name = it, infoFromQrz = false)) }, Modifier.fillMaxWidth())
                Field(tr("QTH (город)"), f.qth, { vm.update(f.copy(qth = it, infoFromQrz = false)) }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(tr("Страна"), f.country, { vm.update(f.copy(country = it, infoFromQrz = false)) }, Modifier.weight(1f))
                    Field(tr("QTH-локатор"), f.locator, vm::setLocator, Modifier.weight(1f), mono = true)
                }
                QthMapButton(MaterialTheme.colorScheme.onPrimaryContainer) { picker = true }
            }
        } else if (hasInfo) Row {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (f.name.isNotBlank()) Text(f.name, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(end = 12.dp))
            val place = listOf(f.qth, f.country).filter { it.isNotBlank() }.joinToString(", ")
            if (place.isNotBlank()) Text(place, fontSize = 17.sp, lineHeight = 22.sp, color = ink, modifier = Modifier.padding(end = 12.dp))
            // Locator and RDA district (from the QRZ.ru site page) side by side.
            val rda = f.adif["CNTY"].orEmpty()
            val iota = f.adif["IOTA"].orEmpty()
            if (f.locator.isNotBlank() || rda.isNotBlank() || iota.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    if (f.locator.isNotBlank()) Tag(tr("Локатор"), f.locator, ink)
                    if (rda.isNotBlank()) Tag("RDA", rda, ink)
                    if (iota.isNotBlank()) Tag("IOTA", iota, ink)
                }
            }
          }
          if (photo.isNotBlank()) CallPhoto(photo, Modifier.padding(start = 8.dp, end = 12.dp, top = 2.dp).size(width = 96.dp, height = 120.dp), name = f.call)
        } else if (photo.isNotBlank()) CallPhoto(photo, Modifier.size(width = 96.dp, height = 120.dp), name = f.call)
        // A saved contact without a photo (logged before 2.9.6, or the callbook had none then): fetched on request.
        if (!editing && !f.isNew && photo.isBlank() && f.call.length >= 3) FlowRow {
            LoadPhotoButton(ink, vm.photoLoading) { vm.fetchSavedPhoto(f.id, f.call) }
            TextButton(onClick = { pickPhotoFile()?.let { file -> vm.ownPhoto(f.id, f.call) { ownPhotoBytes(file) } } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Icon(Icons.Filled.Image, null, tint = ink)
                Text(tr("Из файла"), fontSize = 16.sp, color = ink, modifier = Modifier.padding(start = 6.dp))
            }
        }
        // No QTH from the callbooks: the town can be found on the map, its square goes into the locator.
        if (!editing && f.qth.isBlank() && f.call.length >= 3 && lookup != Lookup.Loading && lookup != Lookup.Idle) QthMapButton(ink) { picker = true }
        when (lookup) {
            Lookup.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = ink)
                Spacer(Modifier.width(10.dp))
                Text(tr("Ищу на QRZ.ru…"), fontSize = 16.sp, color = ink)
            }
            Lookup.NotFound -> if (!hasInfo) Text(tr("На QRZ.ru такого позывного нет"), fontSize = 16.sp, color = ink)
            // Country and region by prefix from HamQTH; say where the data came from and why QRZ.ru did not help.
            // No answer online: filled from the search history, with where and when it was found.
            is Lookup.FromHistory -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    tr("Из истории поиска: %s, %s", sourceTitle(lookup.entry.source), DATE_FMT.format(utc(lookup.entry.searchedAt))),
                    fontSize = 16.sp, color = ink.copy(alpha = 0.8f),
                )
                lookup.problem?.let { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p, fontSize = 16.sp, color = ink.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                        TextButton(onClick = vm::retryLookup) { Text(tr("Повторить")) }
                    }
                }
            }
            // "Брать данные из прошлой связи": the date of that contact, and the callbooks on request.
            is Lookup.FromLog -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Из журнала: связь %s", DATE_FMT.format(utc(lookup.qso.timeUtc))),
                    fontSize = 16.sp, color = ink.copy(alpha = 0.8f), modifier = Modifier.weight(1f),
                )
                TextButton(onClick = vm::retryLookup) { Text(tr("Из справочников")) }
            }
            is Lookup.Approx -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("≈ Страна и область по позывному (HamQTH)"), fontSize = 16.sp, color = ink.copy(alpha = 0.8f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lookup.qrzProblem ?: if (!vm.hasQrzAccount) tr("Имя и точный QTH — с учётной записью QRZ.ru или бесплатной QRZ.com (настройки)") else tr("На QRZ.ru такого позывного нет"),
                        fontSize = 16.sp, color = ink.copy(alpha = 0.8f), modifier = Modifier.weight(1f),
                    )
                    when {
                        lookup.qrzProblem != null -> TextButton(onClick = vm::retryLookup) { Text(tr("Повторить")) }
                        !vm.hasQrzAccount -> TextButton(onClick = { vm.openSettings(from = Pane.Edit) }) { Text(tr("Настройки")) }
                    }
                }
            }
            is Lookup.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lookup.message, fontSize = 17.sp, color = ink, modifier = Modifier.weight(1f))
                // Without an account retrying cannot help: go to the settings, the card waits and looks up on return.
                if (lookup.noAccount) TextButton(onClick = { vm.openSettings(from = Pane.Edit) }) { Text(tr("Настройки")) }
                else TextButton(onClick = vm::retryLookup) { Text(tr("Повторить")) }
            }
            else -> if (!hasInfo && !editing) Text(tr("Данные появятся здесь. Ввести вручную: ✎ справа"), fontSize = 16.sp, color = x.muted)
        }
    }
}

/** "Локатор KO85ts": a small caption and the value in a frame. */
@Composable
private fun Tag(caption: String, value: String, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(caption, fontSize = 14.sp, color = ink.copy(alpha = 0.8f), modifier = Modifier.padding(end = 6.dp))
        Text(
            value, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = ink, maxLines = 1,
            modifier = Modifier.border(1.5.dp, ink.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 1.dp),
        )
    }
}

/** Highlights how often and when we last worked this callsign. */
@Composable
private fun HistoryCard(vm: AppState) {
    val h = vm.history
    val x = LocalExtra.current
    if (vm.form.call.length < 3) return
    if (h.count == 0) {
        // For a saved record "no other contacts" is not news; the green note is only for a new one.
        if (!vm.form.isNew) return
        Row(
            Modifier.fillMaxWidth().background(x.okBg, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Новый позывной: связей ещё не было"), color = x.ok, style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    val last = h.last!!
    val t = utc(last.timeUtc)
    var all by remember(vm.form.call) { mutableStateOf(false) }
    if (all) CallHistoryDialog(vm.form.call, h) { all = false }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            // Not a stop for Tab: the keyboard goes through the fields as before.
            .focusProperties { canFocus = false }
            .clickable(onClickLabel = tr("Показать все связи")) { all = true }
            .background(x.hl, RoundedCornerShape(14.dp))
            .border(2.dp, x.hlBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text("${h.count}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = x.hlInk)
        Spacer(Modifier.width(12.dp))
        Column {
            Text((if (vm.form.isNew) tr("Уже работали: %s QSO", h.count) else tr("Других QSO: %s", h.count)) + " ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = x.hlInk)
            val det = listOf(last.band, last.mode).filter { it.isNotBlank() }.joinToString(" ")
            Text(
                tr("Последняя %s %s UTC", DATE_FMT.format(t), TIME_FMT.format(t)) + if (det.isNotBlank()) " · $det" else "",
                fontSize = 15.sp, color = x.hlInk,
            )
            // Where the station was worked: bands × CW / PH / DIGI, the card's band and mode outlined (N1MM's "Previous QSOs").
            BandModeGrid(h, vm.form.band, vm.form.mode, ink = x.hlInk, chip = x.hlBorder.copy(alpha = 0.22f), modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun DistanceCard(vm: AppState, onOpenMap: () -> Unit) {
    val x = LocalExtra.current
    val me = vm.myPositionFor(vm.form)
    val them = vm.form.position
    when {
        me == null -> Hint(tr("Укажите свой QTH-локатор в настройках, чтобы видеть расстояние до корреспондента."))
        them == null -> if (vm.form.call.length >= 3) Hint(tr("Нет координат корреспондента. Впишите его QTH-локатор в карточке «Корреспондент» (✎)."))
        else -> {
            val km = Geo.distanceKm(me, them)
            val az = Geo.bearing(me, them)
            // The map across the whole card, distance and bearing over its corner; a click anywhere opens the full map.
            Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, x.line, RoundedCornerShape(16.dp))) {
                TileMap(me, them, vm.form.myCall.ifBlank { vm.settings.myCall }, vm.form.call, interactive = false, modifier = Modifier.fillMaxSize())
                // Transparent layer on top: the preview itself does not scroll, a tap opens the full map.
                Box(Modifier.fillMaxSize().clickable(onClickLabel = tr("Карта"), onClick = onOpenMap))
                Column(
                    Modifier.align(Alignment.BottomStart).padding(10.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    val approx = vm.form.approxPosition
                    Text((if (approx) "≈ " else "") + formatKm(km), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(
                        tr("азимут %s°", az.toInt()) + if (approx) tr(" · до центра области") else "",
                        style = MaterialTheme.typography.bodyMedium, color = x.muted,
                    )
                }
                FilledTonalIconButton(onClick = onOpenMap, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Filled.Map, tr("Карта"))
                }
            }
        }
    }
}

@Composable
private fun MapOverlay(vm: AppState, onClose: () -> Unit) {
    val me = vm.myPositionFor(vm.form) ?: return
    val them = vm.form.position ?: return
    val x = LocalExtra.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TileMap(me, them, vm.form.myCall.ifBlank { vm.settings.myCall }, vm.form.call, interactive = true, modifier = Modifier.fillMaxSize())
        Row(
            Modifier.padding(12.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(28.dp))
                .padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад"), Modifier.size(28.dp))
            }
            Text("${vm.form.myCall.ifBlank { vm.settings.myCall }} → ${vm.form.call}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Column(
            Modifier.align(Alignment.BottomStart).padding(16.dp).widthIn(max = 460.dp).fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                .border(1.dp, x.line, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val az = Geo.bearing(me, them)
            val back = Geo.bearing(them, me)
            Text((if (vm.form.approxPosition) "≈ " else "") + formatKm(Geo.distanceKm(me, them)), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 36.sp)
            Pair(tr("Азимут на корреспондента"), "${az.toInt()}°")
            Pair(tr("Обратный азимут"), "${back.toInt()}°")
            Pair(tr("Локаторы"), "${vm.form.myLocator.ifBlank { vm.settings.myLocator }} → ${vm.form.locator.ifBlank { Geo.latLonToLocator(them) }}")
        }
    }
}

@Composable
private fun Pair(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = LocalExtra.current.muted, modifier = Modifier.weight(1f))
        Text(value, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

fun formatKm(km: Double): String = "%,d ".format(km.toInt()).replace(',', ' ') + tr("км")

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = LocalExtra.current.muted,
        modifier = Modifier.fillMaxWidth().background(LocalExtra.current.field, RoundedCornerShape(12.dp)).padding(14.dp),
    )
}

/** Extra ADIF fields as text inputs, [perRow] to a row. */
@Composable
private fun AdifFields(vm: AppState, labels: Map<String, String>, perRow: Int = 2) {
    labels.entries.chunked(perRow).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (key, label) ->
                Field(tr(label), vm.form.adif[key].orEmpty(), { vm.setAdif(key, it) }, Modifier.weight(1f))
            }
            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Label(text: String, value: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted, letterSpacing = 1.sp)
        // The value the buttons below have written into the form.
        if (value != null) {
            Text(
                "  " + value.ifBlank { tr("не выбран") },
                fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                color = if (value.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private val CALL_ERROR get() = tr("Введите позывной")

/** Reports most often given in this mode, offered as one-tap buttons under the RST fields. */
internal fun quickReports(mode: String): List<String> = when (defaultRst(mode)) {
    "599" -> listOf("599", "579", "559")
    "-10" -> listOf("-05", "-10", "-15")
    else -> listOf("59", "57", "55")
}

@Composable
private fun QuickValues(values: List<String>, current: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val x = LocalExtra.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { v ->
            val on = v == current
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                    .clickable(onClickLabel = tr("Отчёт %s", v)) { onPick(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(v, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/**
 * Report field that selects its whole value on focus, so typing replaces the default "59" instead of appending to it.
 * [onNext] null: last field, the keyboard shows "Готово".
 */
@Composable
private fun RstField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, keyboard: KeyboardType, onNext: (() -> Unit)?) {
    var tfv by remember { mutableStateOf(TextFieldValue(value)) }
    // A quick button or a mode change can set the value from outside; then show it with the cursor at the end.
    val shown = if (tfv.text == value) tfv else TextFieldValue(value, TextRange(value.length))
    OutlinedTextField(
        value = shown,
        onValueChange = { tfv = it; if (it.text != value) onChange(it.text) },
        modifier = modifier.onFocusChanged { if (it.isFocused) tfv = TextFieldValue(value, TextRange(0, value.length)) },
        label = { Text(label) },
        singleLine = true,
        textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = if (onNext == null) ImeAction.Done else ImeAction.Next),
        keyboardActions = if (onNext != null) KeyboardActions(onNext = { onNext() }) else KeyboardActions.Default,
    )
}

/** Chips in one horizontally scrolling row; the selected one is scrolled into view. */
@Composable
private fun ChipRow(items: List<String>, selected: String, more: List<String> = emptyList(), onPick: (String) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(selected, items) {
        val i = items.indexOf(selected)
        if (i >= 0) state.animateScrollToItem((i - 1).coerceAtLeast(0))
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(items) { item -> Chip(item, item == selected) { onPick(item) } }
        if (more.isNotEmpty()) item { MoreModes(more, onPick) { open -> Chip("+", false, open) } }
    }
}

/** Label with the chosen value on the left, the chips to choose from on the same line. */
@Composable
private fun ChoiceRow(label: String, items: List<String>, selected: String, more: List<String> = emptyList(), onPick: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(120.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted, letterSpacing = 1.sp)
            Text(
                selected.ifBlank { tr("не выбран") },
                fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                color = if (selected.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
        if (items != listOf(selected) || more.isNotEmpty()) Box(Modifier.weight(1f)) { ChipRow(items, selected, more, onPick) }
    }
}

/** One line per export format: when the contact was exported to it, or that it has not been; a mark can be taken off. */
@Composable
private fun ExportMarks(adif: Map<String, String>, onClear: (ExportFormat) -> Unit, onClearOnline: (ru.r3xed.qsolog.data.OnlineLog) -> Unit) {
    val x = LocalExtra.current
    Label(tr("Экспорт"))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field).padding(horizontal = 16.dp, vertical = 6.dp)) {
        ExportFormat.entries.forEach { format ->
            val at = format.exportedAt(adif)
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                ExportDot(format, on = at != null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text(format.title, style = MaterialTheme.typography.titleMedium)
                    Text(at ?: tr("не экспортировалась"), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
                }
                if (at != null) TextButton(onClick = { onClear(format) }) { Text(tr("Снять")) }
            }
        }
        // The online logbooks: when the contact went there (LoTW on the phone: saved for TQSL, "Q").
        ru.r3xed.qsolog.data.OnlineLog.entries.forEach { log ->
            val at = log.sentAt(adif)
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CloudUpload, null, Modifier.size(16.dp), tint = if (at != null) MaterialTheme.colorScheme.primary else LocalExtra.current.muted)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text(log.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            at == null -> tr("не выгружалась")
                            log.isQueued(adif) -> tr("сохранена для TQSL %s", at)
                            else -> at.ifBlank { tr("выгружена") }
                        } + (if (log == ru.r3xed.qsolog.data.OnlineLog.EQSL) ru.r3xed.qsolog.data.Eqsl.receivedAt(adif)?.let { tr(" · eQSL получена %s", it).trimEnd() }.orEmpty() else "") +
                            (if (log == ru.r3xed.qsolog.data.OnlineLog.LOTW) ru.r3xed.qsolog.data.Lotw.receivedAt(adif)?.let { tr(" · подтверждена в LoTW %s", it).trimEnd() }.orEmpty() else ""),
                        style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted,
                    )
                }
                if (at != null) TextButton(onClick = { onClearOnline(log) }) { Text(tr("Снять")) }
            }
        }
    }
}

/** A group of the "all fields" section: header with the number of filled fields, opens and closes on its own. */
@Composable
private fun FieldGroup(title: String, filledCount: Int, content: @Composable () -> Unit) {
    val x = LocalExtra.current
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
            .clickable(onClickLabel = if (open) tr("Свернуть") else tr("Развернуть")) { open = !open }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            if (filledCount > 0) tr("  · заполнено %s", filledCount) else tr("  · пусто"),
            style = MaterialTheme.typography.bodyMedium, color = x.muted, modifier = Modifier.weight(1f),
        )
        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
    }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        modifier = Modifier.height(44.dp),
        shape = RoundedCornerShape(22.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}


/**
 * The date or the time of the card typed as bare digits: the dots and the colon come by themselves (931 → 09:31,
 * 1411 → 14.11), what is short is completed when the field is left, ↑ and ↓ step a minute or a day.
 */
@Composable
fun DateTimeField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, date: Boolean,
    /** Draws the field in its own way (the blank's cells); null — outlined. */
    cell: (@Composable (TextFieldValue, (TextFieldValue) -> Unit, Modifier) -> Unit)? = null,
) {
    fun today() = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
    fun finish(v: String) = if (date) ru.r3xed.qsolog.data.DateTimeInput.finishDate(v, today()) else ru.r3xed.qsolog.data.DateTimeInput.finishTime(v)
    var tf by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // Changed from outside (F6, the clock of a new card): the cursor to the end.
    val shown = if (tf.text == value) tf else TextFieldValue(value, TextRange(value.length))
    val edit = { v: TextFieldValue ->
            // Only the cursor or the selection moved.
            val (text, at) = if (v.text == value) value to -1 else ru.r3xed.qsolog.data.DateTimeInput.edit(value, v.text, v.selection.end, date)
            tf = if (at < 0) v else TextFieldValue(text, TextRange(at))
            if (text != value) onChange(text)
    }
    val keys = modifier
            .onFocusChanged { if (!it.isFocused) finish(value).let { v -> if (v != value) onChange(v) } }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isMetaPressed || e.isAltPressed) return@onPreviewKeyEvent false
                val step = when (e.key) { Key.DirectionUp -> 1L; Key.DirectionDown -> -1L; else -> return@onPreviewKeyEvent false }
                val v = if (date) ru.r3xed.qsolog.data.DateTimeInput.stepDate(value, step, today())
                else ru.r3xed.qsolog.data.DateTimeInput.stepTime(value, step * (if (e.isShiftPressed) 10 else 1))
                if (v != value) onChange(v)
                true
            }
    if (cell != null) { cell(shown, edit, keys); return }
    OutlinedTextField(
        value = shown,
        onValueChange = edit,
        modifier = keys,
        label = { Text(label) },
        placeholder = { Text(if (date) tr("ДДММГГГГ") else tr("ЧЧММ"), fontFamily = Mono) },
        singleLine = true,
        textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    mono: Boolean = false,
    capitalize: Boolean = false,
    /** Where "Далее" on the keyboard goes; by default the next field in layout order. */
    onNext: (() -> Unit)? = null,
    /** The last field of a sequence: the keyboard shows "Готово" and closes. */
    last: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        textStyle = if (mono) TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        else MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp),
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (capitalize) KeyboardCapitalization.Characters else KeyboardCapitalization.Sentences,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = if (onNext != null) KeyboardActions(onNext = { onNext() }) else KeyboardActions.Default,
    )
}

/** Red pill in the card's header while a voice note records: pulsing dot, elapsed time, ■. */
@Composable
internal fun CardRecording(since: Long, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val a by pulse.animateFloat(1f, 0.35f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "a")
    val secs = ((now - since) / 1000).coerceAtLeast(0)
    Row(
        Modifier.padding(end = 8.dp).clip(RoundedCornerShape(28.dp)).background(RecordRed)
            .clickable(onClickLabel = tr("Остановить запись"), onClick = onStop)
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Mic, tr("Идёт запись"), Modifier.size(22.dp).alpha(a), tint = Color.White)
        Spacer(Modifier.width(6.dp))
        Text("%d:%02d".format(secs / 60, secs % 60), fontFamily = Mono, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Filled.Stop, tr("Остановить запись"), Modifier.size(26.dp), tint = Color.White)
    }
}

private val DIGIT_KEYS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

/** Up to three callsigns from the log that start with what is typed, most recent first. */
@Composable
private fun CallSuggestions(vm: AppState, onPick: (String) -> Unit) {
    val call = vm.form.call
    val list = remember(call, vm.allQsos) { vm.callSuggestions(call) }
    if (list.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Из журнала:"), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
        list.forEach { c ->
            SuggestionChip(
                onClick = { onPick(c) },
                label = { Text(c, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            )
        }
    }
}

/** Red note when the station was already worked on this band and mode on the card's UTC day (a contest dupe). */
@Composable
private fun DupeCard(vm: AppState) {
    val f = vm.form
    val dupe = remember(f.call, f.band, f.mode, f.date, f.id, vm.allQsos) { vm.dupeOf(f) } ?: return
    val t = utc(dupe.timeUtc)
    val today = DATE_FMT.format(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC)) == f.date.trim()
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp))
            .border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tr("Повтор"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(12.dp))
        Text(
            tr("%s %s — уже было %s в %s UTC", dupe.band, dupe.mode, if (today) tr("сегодня") else DATE_FMT.format(t), TIME_FMT.format(t)),
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun LoadPhotoButton(ink: androidx.compose.ui.graphics.Color, loading: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = !loading, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ink)
        else Icon(Icons.Filled.Refresh, null, tint = ink)
        Text(if (loading) tr("Ищу фото…") else tr("Найти фото"), fontSize = 16.sp, color = ink, modifier = Modifier.padding(start = 6.dp))
    }
}

/** "Новый RDA: KO-11 · …" for a new contact, or that the district typed does not count any more. */
@Composable
internal fun RdaNote(vm: AppState) {
    val f = vm.form
    val (text, bad) = ru.r3xed.qsolog.data.Rda.note(f.adif["CNTY"], f.band, vm.rdaWorked)?.takeIf { f.isNew || it.second } ?: return
    Text(text, color = if (bad) MaterialTheme.colorScheme.error else LocalExtra.current.ok, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}
