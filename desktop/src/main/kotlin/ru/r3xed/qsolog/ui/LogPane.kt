package ru.r3xed.qsolog.ui

import kotlinx.coroutines.launch

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Star

import androidx.compose.ui.input.pointer.isShiftPressed
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.tr
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.r3xed.qsolog.SearchLookup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.automirrored.filled.MenuBook
import ru.r3xed.qsolog.data.ContestMode
import ru.r3xed.qsolog.data.SheetSync
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.APP_VERSION
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.DATE_FMT
import ru.r3xed.qsolog.IS_MAC
import ru.r3xed.qsolog.Pane
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.SortBy
import ru.r3xed.qsolog.TIME_FMT
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.utc
import ru.r3xed.qsolog.data.approxPosition
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogPane(state: AppState, shortcut: String, onExportSelected: () -> Unit, modifier: Modifier = Modifier) {
    val x = LocalExtra.current
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        if (state.selecting) SelectionBar(state, onExportSelected) else Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    QsoLogo()
                    Text(
                        "v$APP_VERSION",
                        style = MaterialTheme.typography.labelMedium,
                        color = x.muted,
                        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                    )
                }
                val me = state.settings.myCall
                if (state.contestMode) {
                    // Contest mode is on until the app is closed: say so where the eye goes first.
                    Text(
                        "CONTEST · " + if (state.contestSentFixed) tr("передаю %s", state.contestSentText.ifBlank { "—" }) else tr("следующий № %s", ContestMode.serial(state.contestSerial)),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1,
                    )
                    // The contest from the book: its name, the tour and the time left, ticking.
                    state.activeContest?.let { ContestPhaseText(it, x.muted, prefix = it.title, short = true) }
                } else {
                    StationLine(state, x.muted)
                }
            }
            // One round button: the menu with the settings, the dashboard, the map and the reference.
            var menu by remember { mutableStateOf(false) }
            Box {
                Tip(tr("Меню")) {
                    FilledTonalIconButton(onClick = { menu = true }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = tr("Меню"), modifier = Modifier.size(28.dp))
                    }
                }
                // Grouped: the log's views, files, help, the contest mode, then the keys and the settings.
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { MenuText(tr("Дашборд"), KeyMap.label(KeyAction.DASHBOARD, IS_MAC)) },
                        leadingIcon = { Icon(Icons.Filled.BarChart, null) },
                        onClick = { menu = false; state.openDashboard() },
                    )
                    DropdownMenuItem(
                        text = { MenuText(tr("Карта QSO"), KeyMap.label(KeyAction.MAP, IS_MAC)) },
                        leadingIcon = { Icon(Icons.Filled.Map, null) },
                        onClick = { menu = false; state.openMap() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("DX-кластер"), fontSize = 17.sp) },
                        leadingIcon = { Icon(Icons.Filled.CellTower, null) },
                        onClick = { menu = false; state.openDxCluster() },
                    )
                    HistoryMenuItem(state) { menu = false; state.openHistory() }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("Экспорт и импорт…"), fontSize = 17.sp) },
                        leadingIcon = { Icon(Icons.Filled.ImportExport, null) },
                        onClick = { menu = false; state.showTransfer = true },
                    )
                    // Shown once the table is set up in the settings; the sync runs only from here or there.
                    if (SheetSync.isScriptUrl(state.sheetUrl)) {
                        DropdownMenuItem(
                            text = { MenuText(if (state.sheetSyncing) tr("Синхронизация…") else tr("Синхронизировать"), KeyMap.label(KeyAction.SYNC, IS_MAC)) },
                            leadingIcon = { Icon(Icons.Filled.Sync, null) },
                            enabled = !state.sheetSyncing,
                            onClick = { menu = false; state.syncSheet() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(tr("Обмен по Wi-Fi…"), fontSize = 17.sp) },
                        leadingIcon = { Icon(Icons.Filled.Wifi, null) },
                        onClick = { menu = false; state.showLanSync = true },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("Справка и калькуляторы"), fontSize = 17.sp) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null) },
                        onClick = { menu = false; state.openReference() },
                    )
                    HorizontalDivider()
                    // The whole row switches contest mode; the menu stays open so the contest book shows up under it.
                    DropdownMenuItem(
                        text = { MenuText("CONTEST MODE", KeyMap.label(KeyAction.CONTEST_MODE, IS_MAC)) },
                        leadingIcon = { Icon(Icons.Filled.Flag, null) },
                        trailingIcon = { Switch(checked = state.contestMode, onCheckedChange = null) },
                        onClick = { state.toggleContestMode() },
                    )
                    if (state.contestMode) {
                        DropdownMenuItem(
                            text = { Text(tr("Справочник контестов"), fontSize = 17.sp) },
                            leadingIcon = { Icon(Icons.Filled.EmojiEvents, null) },
                            onClick = { menu = false; state.openContests() },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { MenuText(tr("Клавиши"), "F1") },
                        leadingIcon = { Icon(Icons.Filled.Keyboard, null) },
                        onClick = { menu = false; state.showKeys = true },
                    )
                    DropdownMenuItem(
                        text = { MenuText(tr("Настройки"), KeyMap.label(KeyAction.SETTINGS, IS_MAC)) },
                        leadingIcon = { Icon(Icons.Filled.Settings, null) },
                        onClick = { menu = false; state.openSettings() },
                    )
                }
            }
        }

        // "Выезд": the activation in progress, its count and the button that ends it.
        ActivationBanner(state)

        // Ctrl+F (⌘F) puts the cursor here; Enter opens a new card for the station found, Esc clears the search.
        val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        LaunchedEffect(state.searchFocus) { if (state.searchFocus > 0) searchFocus.requestFocus() }
        OutlinedTextField(
            value = state.query,
            onValueChange = state::search,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                .focusRequester(searchFocus)
                .onFocusChanged { state.searchFocused = it.isFocused }
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        // ↓ from the search to the list: the arrows then walk through the rows.
                        e.key == Key.DirectionDown -> { focusManager.clearFocus(); state.moveLogCursor(0, to = -1); true }
                        (e.key == Key.Enter || e.key == Key.NumPadEnter) && state.query.isNotBlank() -> { state.addQso(); true }
                        e.key == Key.Escape && state.query.isNotEmpty() -> { state.search(""); true }
                        else -> false
                    }
                },
            placeholder = { Text(tr("Поиск: позывной, имя, город"), style = MaterialTheme.typography.bodyLarge) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                // ⌫ wipes the whole query.
                if (state.query.isNotEmpty()) IconButton(onClick = { state.search("") }) { Icon(Icons.AutoMirrored.Filled.Backspace, tr("Очистить поиск"), tint = x.muted) }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = x.field, focusedContainerColor = x.field,
                unfocusedBorderColor = Color.Transparent,
            ),
        )

        // One station found: the bands it was worked on, with the last date on each.
        val station = remember(state.query, state.qsos, state.allQsos) { state.searchedHistory() }
        if (station != null && station.byBand.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
                Text(
                    tr("Диапазоны:"), style = MaterialTheme.typography.bodyMedium, color = x.muted,
                    modifier = Modifier.padding(top = 3.dp, end = 8.dp),
                )
                BandChips(station.byBand, ink = MaterialTheme.colorScheme.onSurface, chip = x.field)
            }
        }

        if (state.qsos.isEmpty() && (state.stationFilter != null || state.logFilter.active) && state.query.isBlank()) {
            // The "Станция" filter or "Фильтр" left nothing: the chips stay, so the filter can be changed back.
            SortBar(state)
            Text(
                if (state.logFilter.active) tr("Нет связей для фильтра: %s.", state.logFilter.describe())
                else tr("Связей с позывным %s в журнале нет.", state.stationFilter.orEmpty()),
                style = MaterialTheme.typography.bodyLarge, color = x.muted, modifier = Modifier.padding(24.dp),
            )
            Spacer(Modifier.weight(1f))
        } else if (state.qsos.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.query.isNotBlank()) {
                    Text(tr("В вашем журнале ничего не найдено"), style = MaterialTheme.typography.titleLarge)
                    // A callsign-like search goes on to QRZ.ru; a found station opens a new card by itself.
                    when (val s = state.searchLookup) {
                        is SearchLookup.Searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(tr("Ищу %s на QRZ.ru…", s.call), style = MaterialTheme.typography.bodyLarge)
                        }
                        is SearchLookup.NotFound -> Text(tr("На QRZ.ru позывного %s тоже нет.", s.call), style = MaterialTheme.typography.bodyLarge, color = x.muted)
                        SearchLookup.NoAccount -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Чтобы искать позывные на QRZ.ru, укажите учётную запись XML API."), style = MaterialTheme.typography.bodyLarge, color = x.muted)
                            TextButton(onClick = { state.openSettings() }) { Text(tr("Открыть настройки")) }
                        }
                        is SearchLookup.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.message, style = MaterialTheme.typography.bodyLarge, color = x.muted, modifier = Modifier.weight(1f))
                            TextButton(onClick = state::retrySearchLookup) { Text(tr("Повторить")) }
                        }
                        SearchLookup.Idle -> Text(tr("Проверьте написание или очистите поиск."), style = MaterialTheme.typography.bodyLarge, color = x.muted)
                    }
                } else {
                    Text(tr("Лог пока пуст"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        tr("Нажмите «Добавить QSO», чтобы записать первую связь. Если удерживать кнопку, запишется голосовая заметка. Старый лог можно загрузить из ADIF или CSV в меню «Файл»."),
                        style = MaterialTheme.typography.bodyLarge, color = x.muted,
                    )
                    // An empty log: the three ways to start, as buttons.
                    if (state.allQsos.isEmpty()) {
                        androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                        androidx.compose.material3.Button(onClick = { state.addQso() }, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                            Icon(Icons.Filled.Add, null); androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp)); Text(tr("Новая связь"))
                        }
                        androidx.compose.material3.OutlinedButton(onClick = { state.outsideCard { state.importAdifTick++ } }, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                            Icon(Icons.Filled.ImportExport, null); androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp)); Text(tr("Загрузить старый лог (ADIF)…"))
                        }
                        androidx.compose.material3.OutlinedButton(onClick = { state.showLanSync = true }, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                            Icon(Icons.Filled.Wifi, null); androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp)); Text(tr("Принять журнал по Wi-Fi…"))
                        }
                    }
                }
            }
        } else {
            SortBar(state)
            val groups = remember(state.qsos, state.sortBy, state.sortDesc) { groupAndSort(state.qsos, state.sortBy, state.sortDesc) }
            val listState = rememberLazyListState()
            // The first contact with each country: a star on its row.
            val firsts = remember(state.allQsos) { ru.r3xed.qsolog.data.LogMarks.firstWithCountry(state.allQsos) }
            var jump by remember { mutableStateOf(false) }
            val jumpScope = rememberCoroutineScope()
            if (jump) DialogMark(state)
            if (jump) JumpToDateDialog(onDismiss = { jump = false }) { day ->
                jump = false
                val days = groups.map { java.time.LocalDate.parse(it.key.removePrefix("d")).toEpochDay() }
                val gi = ru.r3xed.qsolog.data.LogMarks.dayIndex(days, day.toEpochDay())
                if (gi >= 0) jumpScope.launch { listState.scrollToItem(groups.take(gi).sumOf { it.items.size + 1 }) }
            }
            // A new order starts from the top, not from wherever the old one was scrolled to.
            LaunchedEffect(state.sortBy, state.sortDesc) { listState.scrollToItem(0) }
            // A just-saved contact is shown wherever the sort puts it (the oldest first: at the bottom); waits for its row.
            var savedPending by remember { mutableStateOf<Long?>(null) }
            LaunchedEffect(state.newSavedTick) { if (state.newSavedTick > 0) savedPending = state.newSavedId ?: -1L }
            LaunchedEffect(savedPending, groups) {
                val id = savedPending ?: return@LaunchedEffect
                var i = 0
                var at = -1
                for (g in groups) {
                    if (g.title != null) i++
                    val k = g.items.indexOfFirst { it.id == id }
                    if (k >= 0) { at = i + k; break }
                    i += g.items.size
                }
                if (id == -1L) at = 0
                if (at < 0) return@LaunchedEffect
                savedPending = null
                // Always, not "unless it is seen": the layout here is still the one before the save, and a keyed list then
                // keeps its old first row in place with the new one hidden above it (wish 12.12.2026).
                listState.scrollToItem((at - 1).coerceAtLeast(0))
            }
            // The keyboard's cursor: the list knows the order of the rows, and keeps the outlined one in view.
            LaunchedEffect(groups) { state.logOrder = groups.flatMap { g -> g.items.map { it.id } } }
            LaunchedEffect(state.logCursor) {
                val id = state.logCursor ?: return@LaunchedEffect
                var i = 0
                for (g in groups) {
                    if (g.title != null) i++
                    val k = g.items.indexOfFirst { it.id == id }
                    if (k >= 0) { listState.animateScrollToItem((i + k - 1).coerceAtLeast(0)); break }
                    i += g.items.size
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize().padding(end = 8.dp),
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (state.compactLog) 4.dp else 8.dp),
                ) {
                    groups.forEach { g ->
                        if (g.title != null) stickyHeader(key = "h" + g.key) {
                            // With the date sort a day's header opens the calendar: a long log is crossed in one step.
                            GroupHeader(g.title, g.items.size, onClick = if (state.sortBy == SortBy.DATE) ({ jump = true }) else null)
                        }
                        items(g.items, key = { it.id }) { qso ->
                            QsoRow(qso, state, showDate = state.sortBy != SortBy.DATE, firstCountry = qso.id in firsts)
                        }
                    }
                }
                VerticalScrollbar(rememberScrollbarAdapter(listState), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp))
            }
        }

        // At the bottom, like on the phone; holding it records a voice note.
        AddQsoButton(state, shortcut, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
    }

    LogDeleteDialog(state)
}

/** Delete or Ctrl+D (⌘D) on the log, or the bin of the selection bar: one dialog for the cursor's row or the picked records; Enter deletes. */
@Composable
internal fun LogDeleteDialog(state: AppState) {
    state.logDeleteAsk?.let { list ->
        val one = list.singleOrNull()
        AlertDialog(
            onDismissRequest = { state.logDeleteAsk = null },
            title = { Text(if (one != null) tr("Удалить связь с %s?", one.call) else tr("Удалить выбранные связи: %s?", list.size)) },
            text = {
                val t = one?.let { utc(it.timeUtc) }
                Text(
                    (if (one != null && t != null) tr("%s, %s %s. Запись пропадёт из лога.", "${DATE_FMT.format(t)}, ${TIME_FMT.format(t)} UTC", one.band, one.mode) + "\n\n" else "") +
                        tr("Enter — удалить, Esc — отмена"),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.enterKey(state::confirmDeleteLog),
                )
            },
            confirmButton = {
                Button(
                    onClick = state::confirmDeleteLog,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                ) { Text(tr("Удалить")) }
            },
            dismissButton = { TextButton(onClick = { state.logDeleteAsk = null }) { Text(tr("Отмена")) } },
        )
    }
}

private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yy")

private class Group(val key: String, val title: String?, val items: List<Qso>)

private fun dayTitle(day: LocalDate): String {
    val today = LocalDate.now(ZoneOffset.UTC)
    return when (day) {
        today -> tr("Сегодня, %s", DATE_FMT.format(day))
        today.minusDays(1) -> tr("Вчера, %s", DATE_FMT.format(day))
        else -> DATE_FMT.format(day)
    }
}

/** The log as sections for the chosen sort. The list arrives newest first. */
private fun groupAndSort(list: List<Qso>, by: SortBy, desc: Boolean): List<Group> {
    val newestFirst = list.sortedByDescending { it.timeUtc }
    return when (by) {
        SortBy.DATE -> {
            val byDay = (if (desc) newestFirst else newestFirst.reversed()).groupBy { utc(it.timeUtc).toLocalDate() }
            byDay.map { (day, items) -> Group("d$day", dayTitle(day), items) }
        }
        SortBy.DISTANCE -> {
            // Contacts without a distance go last in both directions.
            val known = newestFirst.filter { it.distanceKm != null }.let { l -> if (desc) l.sortedByDescending { it.distanceKm } else l.sortedBy { it.distanceKm } }
            val unknown = newestFirst.filter { it.distanceKm == null }
            listOfNotNull(
                Group("dist", null, known),
                if (unknown.isNotEmpty()) Group("nodist", tr("Расстояние неизвестно"), unknown) else null,
            )
        }
        SortBy.CALL -> {
            val byCall = newestFirst.groupBy { it.call }
            val calls = if (desc) byCall.keys.sortedDescending() else byCall.keys.sorted()
            calls.map { Group("c$it", it, byCall.getValue(it)) }
        }
        SortBy.BAND -> {
            val byBand = newestFirst.groupBy { it.band }
            // Known bands in frequency order, anything else after them.
            val order = byBand.keys.sortedWith(compareBy({ BANDS.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it }))
            (if (desc) order.reversed() else order).map { Group("b$it", it.ifBlank { tr("Без диапазона") }, byBand.getValue(it)) }
        }
    }
}

/**
 * Under the logo: the callsign in work and the count. A click shows the station's settings (locator, QTH, power,
 * station fields) and, with several stations, the list to switch.
 */
@Composable
private fun StationLine(vm: AppState, color: androidx.compose.ui.graphics.Color) {
    val s = vm.settings
    val many = vm.stations.size > 1
    val who = s.myCall
    val count = if ((vm.stationFilter != null || vm.logFilter.active) && vm.query.isBlank()) tr("записей: %s из %s", vm.qsos.size, vm.total) else tr("записей: %s", vm.total)
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.clickable(onClickLabel = if (many) tr("Выбрать станцию") else tr("Моя станция")) { open = true }) {
            // SWL said next to the number: what is logged now is a listener's report.
            val swl = if (ru.r3xed.qsolog.data.Swl.isSwl(s.station)) " SWL" else ""
            Text((if (who.isNotBlank()) "$who$swl ▾ · " else "") + count, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
        }
        StationMenu(vm, open) { open = false }
    }
}


/** One's stations: the one in work with all its settings (a click — to them), the others a click away from work. */
@Composable
internal fun StationMenu(vm: AppState, open: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        val muted = LocalExtra.current.muted
        val many = vm.stations.size > 1
        vm.stations.forEach { st ->
            val active = st.id == vm.activeStationId
            DropdownMenuItem(
                text = {
                    Column {
                        Text(st.call.ifBlank { "—" } + if (ru.r3xed.qsolog.data.Swl.isSwl(st.station)) " · SWL" else "", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (active) {
                            // The station in work: all its settings, one per line.
                            ru.r3xed.qsolog.data.MyStations.details(st, tr("по геолокации")).forEach { (k, v) ->
                                Text("$k: $v", fontSize = 14.sp, color = muted)
                            }
                        } else {
                            val d = ru.r3xed.qsolog.data.MyStations.describe(st, tr("локатор по геолокации"))
                            if (d.isNotBlank()) Text(d, fontSize = 14.sp, color = muted)
                        }
                    }
                },
                leadingIcon = { if (active) Icon(Icons.Filled.Check, tr("В работе")) else Spacer(Modifier.size(24.dp)) },
                onClick = { onDismiss(); if (active) vm.openSettings(stations = true) else vm.switchStation(st.id) },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(if (many) tr("Настроить станции…") else tr("Настроить станцию…"), fontSize = 17.sp) },
            leadingIcon = { Icon(Icons.Filled.Settings, null) },
            onClick = { onDismiss(); vm.openSettings(stations = true) },
        )
        // A second callsign, a club station or a listener's (SWL) number: added here, filled in the settings.
        DropdownMenuItem(
            text = { Text(tr("Добавить станцию (позывной, клубная, SWL)…"), fontSize = 17.sp) },
            leadingIcon = { Icon(Icons.Filled.Add, null) },
            onClick = { onDismiss(); vm.addStation(); vm.openSettings(stations = true) },
        )
    }
}

/** "Станция": with two or more callsigns of one's own, the log shows the contacts of one of them or all. */
@Composable
internal fun StationFilterChip(vm: AppState) {
    val x = LocalExtra.current
    var open by remember { mutableStateOf(false) }
    val selected = vm.stationFilter != null
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box {
        Row(
            Modifier.height(44.dp).clip(RoundedCornerShape(22.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else x.field)
                .clickable(onClickLabel = tr("Фильтр по своему позывному")) { open = true }
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Станция: %s", vm.stationFilter ?: tr("все")), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, softWrap = false)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(20.dp), tint = fg)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val counts = remember(vm.allQsos) { vm.allQsos.groupingBy { it.myCall.uppercase() }.eachCount() }
            DropdownMenuItem(text = { Text(tr("Все станции") + "  " + vm.allQsos.size, fontSize = 17.sp) }, onClick = { open = false; vm.changeStationFilter(null) })
            vm.stationCalls.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c + "  " + (counts[c] ?: 0), fontFamily = Mono, fontSize = 17.sp, fontWeight = if (c == vm.stationFilter) FontWeight.Bold else null) },
                    onClick = { open = false; vm.changeStationFilter(c) },
                )
            }
        }
    }
}

/** Four compact sort chips sized to their labels; with a large system font the row scrolls sideways instead of cutting words. */
@Composable
private fun SortBar(state: AppState) {
    val x = LocalExtra.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SortBy.entries.forEach { by ->
            val selected = state.sortBy == by
            val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Row(
                Modifier.height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else x.field)
                    .clickable(onClickLabel = tr("Сортировать: %s", by.label)) { state.sort(by) }
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(by.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, softWrap = false)
                if (selected) {
                    Icon(
                        if (state.sortDesc) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                        if (state.sortDesc) tr("по убыванию") else tr("по возрастанию"),
                        Modifier.size(16.dp),
                        tint = fg,
                    )
                }
            }
        }
    }
    // Two or more callsigns of one's own: the second row, so the filter is never off the edge of the screen.
    // The second row: the station (two or more callsigns of one's own) and the filter.
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.stationCalls.size > 1) StationFilterChip(state)
        LogFilterChip(state)
    }
}

@Composable
private fun GroupHeader(title: String, count: Int, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = tr("Перейти к дате"), onClick = onClick) else Modifier)
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted, letterSpacing = 1.sp)
        if (onClick != null) Icon(Icons.Filled.CalendarMonth, tr("Перейти к дате"), Modifier.padding(start = 6.dp).size(14.dp), tint = LocalExtra.current.muted)
        Spacer(Modifier.weight(1f))
        Text("$count QSO", style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted)
    }
}

/** Replaces the log header while records are picked: count, select all, export to ADIF, cancel. */
@Composable
internal fun SelectionBar(state: AppState, onExport: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = state::clearSelection, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.Close, tr("Отменить выбор (Esc)"), Modifier.size(30.dp))
        }
        // Three buttons share the row with it: a small label and the count, which always fits.
        Column(Modifier.weight(1f)) {
            Text(tr("выбрано"), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted, maxLines = 1)
            Text("${state.selected.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Tip(tr("Выбрать по датам, диапазонам, видам")) {
            IconButton(onClick = { state.showSelect = true }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.FilterList, tr("Выбрать по датам, диапазонам, видам"), Modifier.size(28.dp))
            }
        }
        Tip(tr("Выбрать все")) {
            IconButton(onClick = state::selectAllShown, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SelectAll, tr("Выбрать все"), Modifier.size(28.dp))
            }
        }
        // The picked records go after a question (Delete does the same); the message after it offers to undo.
        Tip(tr("Удалить выбранные (Delete)")) {
            IconButton(onClick = { state.askDeleteLog() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Delete, tr("Удалить выбранные (Delete)"), Modifier.size(28.dp), tint = MaterialTheme.colorScheme.error)
            }
        }
        // Export of the picked records: ADIF, or a contest report (ЕРМАК / Cabrillo) via its settings dialog.
        var menu by remember { mutableStateOf(false) }
        Box {
            Button(onClick = { menu = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(52.dp)) {
                Icon(Icons.Filled.FileUpload, null)
                Spacer(Modifier.width(6.dp))
                Text(tr("Экспорт"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("ADIF (.adi)", fontSize = 17.sp) }, onClick = { menu = false; onExport() })
                DropdownMenuItem(text = { Text("CSV", fontSize = 17.sp) }, onClick = { menu = false; state.openExport(ExportFormat.CSV, selectedOnly = true) })
                DropdownMenuItem(text = { Text(tr("ЕРМАК / Cabrillo"), fontSize = 17.sp) }, onClick = { menu = false; state.openExport(ExportFormat.CONTEST, selectedOnly = true) })
                DropdownMenuItem(text = { Text("LoTW · eQSL · Club Log · QRZ.com · HAMLOG", fontSize = 17.sp) }, onClick = { menu = false; state.openUpload(selectedOnly = true) })
                HorizontalDivider()
                DropdownMenuItem(text = { Text(tr("Печать QSL-наклеек"), fontSize = 17.sp) }, onClick = { menu = false; state.printQslLabels() })
                DropdownMenuItem(text = { Text(tr("Отметить: QSL отправлены"), fontSize = 17.sp) }, onClick = { menu = false; state.markQslSent() })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun QsoRow(qso: Qso, state: AppState, showDate: Boolean, firstCountry: Boolean = false) {
    val x = LocalExtra.current
    val shape = RoundedCornerShape(14.dp)
    val selecting = state.selecting
    val picked = qso.id in state.selected
    val open = !selecting && (state.pane == Pane.Edit || state.pane == Pane.Contest) && state.form.id == qso.id
    val highlighted = picked || open || qso.id == state.logCursor
    val window = LocalWindowInfo.current
    val compact = state.compactLog
    Row(
        Modifier.fillMaxWidth()
            .background(
                when {
                    highlighted -> MaterialTheme.colorScheme.primaryContainer
                    // Confirmed in LoTW: the row turns light green, as in the logs of RUMlog and SDR-Control.
                    ru.r3xed.qsolog.data.Lotw.isReceived(qso.adif) -> x.ok.copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surface)
                    else -> MaterialTheme.colorScheme.surface
                },
                shape,
            )
            .border(if (highlighted) 2.dp else 1.dp, if (highlighted) MaterialTheme.colorScheme.primary else x.line, shape)
            .combinedClickable(
                onClick = {
                    // ⌘-click (macOS) or Ctrl-click picks records, like a long press.
                    val mods = window.keyboardModifiers
                    val multi = if (IS_MAC) mods.isMetaPressed else mods.isCtrlPressed
                    when {
                        mods.isShiftPressed -> state.selectRange(state.logOrder, qso.id)
                        selecting || multi -> state.toggleSelected(qso.id)
                        else -> state.edit(qso)
                    }
                },
                onLongClickLabel = tr("Выбрать запись"),
                onLongClick = { state.toggleSelected(qso.id) },
            )
            .padding(start = 14.dp, top = if (compact) 4.dp else 10.dp, bottom = if (compact) 4.dp else 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Icon(
                if (picked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                if (picked) tr("Выбрана") else tr("Не выбрана"),
                Modifier.size(28.dp),
                tint = if (picked) MaterialTheme.colorScheme.primary else x.muted,
            )
            Spacer(Modifier.width(10.dp))
        }
        if (compact) CompactRowBody(qso, state, showDate, firstCountry) else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(qso.call, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (firstCountry) FirstCountryStar()
                if (ContestMode.isContest(qso.adif)) {
                    Icon(Icons.Filled.Flag, tr("Связь в контест-режиме"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                }
                if (qso.audio.isNotBlank()) {
                    Icon(Icons.Filled.Mic, tr("Есть голосовая заметка"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                }
                // Saved while QRZ.ru was unreachable: fetch the station data again.
                if (qso.pendingLookup && !selecting) {
                    if (qso.id in state.refreshing) {
                        CircularProgressIndicator(Modifier.padding(horizontal = 8.dp).size(26.dp), strokeWidth = 3.dp)
                    } else {
                        Tip(tr("Обновить данные с QRZ.ru")) {
                            FilledTonalIconButton(onClick = { state.refreshLookup(qso) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Filled.Refresh, tr("Обновить данные с QRZ.ru"), Modifier.size(24.dp))
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                // Exported to ADIF / CSV / a contest report: a small dot of each format's colour.
            ConfirmedMark(qso.adif)
            ExportDots(qso.adif)
            // Outside the date sort there are no day headers, so the row carries its own date.
                val t = utc(qso.timeUtc)
                Text(
                    (if (showDate) SHORT_DATE.format(t) + " " else "") + TIME_FMT.format(t) + " UTC",
                    fontFamily = Mono, fontSize = 16.sp, color = x.muted,
                )
            }
            val meta = listOfNotNull(
                qso.freqMhz.ifBlank { null } ?: qso.band.ifBlank { null },
                qso.mode.ifBlank { null },
                if (ru.r3xed.qsolog.data.Swl.isSwl(qso)) "SWL " + ru.r3xed.qsolog.data.Swl.summary(qso) else if (qso.rstSent.isNotBlank() || qso.rstRcvd.isNotBlank()) "${qso.rstSent} / ${qso.rstRcvd}" else null,
                // Contest numbers: sent / received.
                if (ContestMode.isContest(qso.adif)) "№ ${qso.adif[ContestMode.SENT].orEmpty()} / ${qso.adif[ContestMode.RCVD].orEmpty().ifBlank { "—" }}" else null,
            ).joinToString("  ·  ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Who and how far on one line: the distance at the end, so the row does not grow by a line for it.
            val who = listOf(qso.name, qso.qth).filter { it.isNotBlank() }.joinToString(", ").ifBlank { qso.country }
                .ifBlank { if (qso.pendingLookup) tr("Данные QRZ.ru не получены") else "" }
            val km = qso.distanceKm?.let { (if (qso.approxPosition) "≈ " else "") + formatKm(it) }
            if (who.isNotEmpty() || km != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(who, style = MaterialTheme.typography.bodyLarge, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (km != null) Text(km, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(start = 10.dp, end = 8.dp))
                }
            }
        }
        // Deleting is only possible from the card ("Удалить" there), never from the list.
        Spacer(Modifier.width(10.dp))
    }
}

/**
 * The compact row (Esc on «Готов к записи»): callsign, frequency, mode, RST and time on the first line, who and how far
 * on the second, in smaller type. The marks stay; the voice and contest icons give way to the text.
 */
@Composable
private fun RowScope.CompactRowBody(qso: Qso, state: AppState, showDate: Boolean, firstCountry: Boolean = false) {
    val x = LocalExtra.current
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(qso.call, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, modifier = Modifier.widthIn(min = 116.dp))
            if (firstCountry) FirstCountryStar()
            val cols = state.compactColumns
            val meta = listOfNotNull(
                if ("freq" in cols) qso.freqMhz.ifBlank { null } ?: qso.band.ifBlank { null } else qso.band.ifBlank { null },
                qso.mode.ifBlank { null },
                if ("rst" in cols && ru.r3xed.qsolog.data.Swl.isSwl(qso)) "SWL " + ru.r3xed.qsolog.data.Swl.summary(qso) else if ("rst" in cols && (qso.rstSent.isNotBlank() || qso.rstRcvd.isNotBlank())) "${qso.rstSent}/${qso.rstRcvd}" else null,
                if (ContestMode.isContest(qso.adif)) "№ ${qso.adif[ContestMode.SENT].orEmpty()}/${qso.adif[ContestMode.RCVD].orEmpty().ifBlank { "—" }}" else null,
            ).joinToString(" · ")
            Text(meta, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
            if (qso.pendingLookup && !state.selecting) {
                if (qso.id in state.refreshing) CircularProgressIndicator(Modifier.padding(horizontal = 6.dp).size(18.dp), strokeWidth = 2.dp)
                else Tip(tr("Обновить данные с QRZ.ru")) {
                    Icon(Icons.Filled.Refresh, tr("Обновить данные с QRZ.ru"), Modifier.padding(horizontal = 4.dp).size(20.dp).clickable { state.refreshLookup(qso) }, tint = MaterialTheme.colorScheme.primary)
                }
            }
            ConfirmedMark(qso.adif)
            ExportDots(qso.adif)
            val t = utc(qso.timeUtc)
            Text(
                (if (showDate) SHORT_DATE.format(t) + " " else "") + TIME_FMT.format(t),
                fontFamily = Mono, fontSize = 13.sp, color = x.muted, maxLines = 1, modifier = Modifier.padding(start = 6.dp, end = 8.dp),
            )
        }
        val who = if ("name" !in state.compactColumns) "" else listOf(qso.name, qso.qth).filter { it.isNotBlank() }.joinToString(", ").ifBlank { qso.country }
            .ifBlank { if (qso.pendingLookup) tr("Данные QRZ.ru не получены") else "" }
        val km = qso.distanceKm?.takeIf { "km" in state.compactColumns }?.let { (if (qso.approxPosition) "≈ " else "") + formatKm(it) }
        if (who.isNotEmpty() || km != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(who, fontSize = 13.sp, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (km != null) Text(km, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = x.muted, maxLines = 1, modifier = Modifier.padding(start = 8.dp, end = 8.dp))
        }
    }
}

/** Tooltip on hover, for icon-only buttons. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tip(text: String, content: @Composable () -> Unit) {
    TooltipArea(tooltip = {
        Text(text, Modifier.background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(6.dp)).padding(8.dp), color = MaterialTheme.colorScheme.inverseOnSurface)
    }) { content() }
}

/** A menu line with its key at the end. */
@Composable
private fun MenuText(text: String, key: String) {
    // The keys in a column of their own at the right, never squeezed onto a second line (the row with the switch was).
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 17.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.weight(1f).widthIn(min = 20.dp))
        Text(key, fontFamily = Mono, fontSize = 14.sp, color = LocalExtra.current.muted, maxLines = 1, softWrap = false)
    }
}


/** The activation in progress ("Выезд"): its reference, how many contacts, and "Завершить" (with the ADIF export). */
@Composable
internal fun ActivationBanner(vm: AppState) {
    val a = vm.activation ?: return
    var ask by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Flag, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
        Text(
            tr("Активация %s · связей: %s", a.title, vm.activationCount), fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        TextButton(onClick = { ask = true }) { Text(tr("Завершить")) }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text(tr("Завершить активацию %s?", a.title)) },
        text = { Text(tr("Связей в активации: %s. Их можно сразу выгрузить в ADIF — для POTA, WWFF, SOTA или RDA.", vm.activationCount)) },
        confirmButton = { Button(onClick = { ask = false; vm.stopActivation(export = true) }) { Text(tr("Завершить и выгрузить ADIF")) } },
        dismissButton = {
            Row {
                TextButton(onClick = { ask = false }) { Text(tr("Отмена")) }
                TextButton(onClick = { ask = false; vm.stopActivation(export = false) }) { Text(tr("Просто завершить")) }
            }
        },
    )
}

/**
 * "Фильтр": not yet in LoTW / eQSL / Club Log / QRZ.com, the paper QSL queue, a band or a mode; and "Мои фильтры" —
 * the search, the station and the filter saved under a name.
 */
@Composable
internal fun LogFilterChip(vm: AppState) {
    val x = LocalExtra.current
    var open by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val f = vm.logFilter
    val selected = f.active
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box {
        Row(
            Modifier.height(44.dp).clip(RoundedCornerShape(22.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else x.field)
                .clickable(onClickLabel = tr("Фильтр журнала")) { open = true }
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.FilterList, null, Modifier.size(18.dp), tint = fg)
            Text(
                if (selected) f.describe() else tr("Фильтр"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg,
                maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp),
            )
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(20.dp), tint = fg)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (selected) DropdownMenuItem(text = { Text(tr("Сбросить фильтр"), fontSize = 17.sp) }, leadingIcon = { Icon(Icons.Filled.Close, null) }, onClick = { open = false; vm.changeLogFilter(ru.r3xed.qsolog.data.LogFilter()) })
            if (vm.savedFilters.isNotEmpty()) {
                Text(tr("Мои фильтры"), style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                vm.savedFilters.forEach { sf ->
                    DropdownMenuItem(
                        text = { Text(sf.name, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
                        onClick = { open = false; vm.applySavedFilter(sf) },
                        trailingIcon = { IconButton(onClick = { vm.deleteSavedFilter(sf.name) }) { Icon(Icons.Filled.Delete, tr("Удалить фильтр")) } },
                    )
                }
                HorizontalDivider()
            }
            Text(tr("Не отправлено"), style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            ru.r3xed.qsolog.data.OnlineLog.entries.forEach { log ->
                DropdownMenuItem(
                    text = { Text(log.title, fontSize = 17.sp, fontWeight = if (f.unsent == log) FontWeight.Bold else null) },
                    onClick = { open = false; vm.changeLogFilter(f.copy(unsent = if (f.unsent == log) null else log)) },
                )
            }
            HorizontalDivider()
            ru.r3xed.qsolog.data.QslQueue.entries.forEach { qq ->
                DropdownMenuItem(
                    text = { Text(qq.title, fontSize = 17.sp, fontWeight = if (f.qsl == qq) FontWeight.Bold else null) },
                    onClick = { open = false; vm.changeLogFilter(f.copy(qsl = if (f.qsl == qq) null else qq)) },
                )
            }
            HorizontalDivider()
            val bands = remember(vm.allQsos) { ru.r3xed.qsolog.data.BANDS.filter { b -> vm.allQsos.any { it.band.equals(b, true) } } }
            val modes = remember(vm.allQsos) { ru.r3xed.qsolog.data.MODES.filter { m -> vm.allQsos.any { it.mode.equals(m, true) } } }
            Text(tr("Диапазон"), style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bands.forEach { b -> FilterPill(b, f.band == b) { vm.changeLogFilter(f.copy(band = if (f.band == b) null else b)) } }
            }
            Text(tr("Вид связи"), style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { m -> FilterPill(m, f.mode == m) { vm.changeLogFilter(f.copy(mode = if (f.mode == m) null else m)) } }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            DropdownMenuItem(
                text = { Text(tr("Сохранить как «Мой фильтр»…"), fontSize = 17.sp) },
                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) },
                onClick = { open = false; saving = true },
            )
        }
    }
    if (saving) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saving = false },
            title = { Text(tr("Сохранить фильтр")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Сохраняются поиск, станция и фильтр: %s", listOfNotNull(vm.query.ifBlank { null }, vm.stationFilter, f.describe().ifBlank { null }).joinToString(" · ").ifBlank { tr("ничего не выбрано") }))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Название")) }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { saving = false; vm.saveCurrentFilter(name) }, enabled = name.isNotBlank()) { Text(tr("Сохранить")) } },
            dismissButton = { TextButton(onClick = { saving = false }) { Text(tr("Отмена")) } },
        )
    }
}

@Composable
private fun FilterPill(text: String, on: Boolean, onClick: () -> Unit) {
    val x = LocalExtra.current
    Text(
        text, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) MaterialTheme.colorScheme.primary else x.field)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}


/** The first contact with this country in the log. */
@Composable
private fun FirstCountryStar() {
    Tip(tr("Первая связь с этой страной")) {
        Icon(Icons.Filled.Star, tr("Первая связь с этой страной"), Modifier.padding(end = 6.dp).size(18.dp), tint = androidx.compose.ui.graphics.Color(0xFFE0A100))
    }
}

/** «Перейти к дате»: the calendar; the log scrolls to that day or the nearest one before it. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun JumpToDateDialog(onDismiss: () -> Unit, onPick: (java.time.LocalDate) -> Unit) {
    val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val ms = state.selectedDateMillis
                if (ms == null) onDismiss() else onPick(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate())
            }) { Text(tr("Перейти")) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
    ) { androidx.compose.material3.DatePicker(state, title = { Text(tr("Перейти к дате"), modifier = Modifier.padding(start = 24.dp, top = 16.dp)) }) }
}
