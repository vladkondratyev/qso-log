package ru.r3xed.qsolog.ui

import androidx.compose.foundation.ScrollState
import kotlinx.coroutines.launch
import ru.r3xed.qsolog.SettingsPage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.FilterList
import ru.r3xed.qsolog.cat.CatConfig
import ru.r3xed.qsolog.cat.CatLinkType
import ru.r3xed.qsolog.cat.CatProtocol
import ru.r3xed.qsolog.cat.CatStatus
import ru.r3xed.qsolog.digi.DigiStatus
import ru.r3xed.qsolog.digi.describe
import ru.r3xed.qsolog.digi.localAddresses
import ru.r3xed.qsolog.cat.RigProfiles
import ru.r3xed.qsolog.cat.Rigs
import ru.r3xed.qsolog.cat.describe
import ru.r3xed.qsolog.cat.short
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import ru.r3xed.qsolog.I18n
import ru.r3xed.qsolog.data.SheetSync
import ru.r3xed.qsolog.data.ContestMode
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.LaunchedEffect
import ru.r3xed.qsolog.Lang
import ru.r3xed.qsolog.tr
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import ru.r3xed.qsolog.ThemeMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.selection.selectable
import ru.r3xed.qsolog.UpdateState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.APP_VERSION
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.IS_MAC
import ru.r3xed.qsolog.IS_WINDOWS
import ru.r3xed.qsolog.PROJECT_URL
import ru.r3xed.qsolog.openUrl
import ru.r3xed.qsolog.data.AdifLabels
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.MODES

@Composable
fun SettingsPane(
    vm: AppState,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onExportAdif: () -> Unit,
    onImportAdif: () -> Unit,
    onImportContest: () -> Unit,
) {
    val s = vm.settings
    val x = LocalExtra.current

    // Each sub-page starts at the top; the main page keeps its place while one is open.
    val pageScroll = remember(vm.settingsPage) { ScrollState(0) }
    val scroll = if (vm.settingsPage == SettingsPage.MAIN) vm.settingsScroll else pageScroll

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::closeSettings, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад (Esc)"), Modifier.size(30.dp))
            }
            Text(settingsTitle(vm.settingsPage), style = MaterialTheme.typography.headlineSmall)
        }
        // "Поиск по настройкам": a word finds the block, a click opens its page and unfolds it.
        if (vm.settingsPage == SettingsPage.MAIN) Box(Modifier.widthIn(max = 720.dp)) { SettingsSearch(vm) }
        androidx.compose.runtime.CompositionLocalProvider(LocalSettingsFocus provides vm.settingsFocus) {
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 24.dp).widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (vm.settingsPage) {
                SettingsPage.MAIN -> {
                    // Each block opens on its own; the header sums up what is set. A first start opens what must be filled.
                    val many = vm.stations.size > 1
                    Section(tr("Станция"))
                    SettingsBlock(
                        if (many) tr("Мои станции") else tr("Моя станция"),
                        (if (many) tr("станций: %s", vm.stations.size) + " · " + tr("в работе: ") else "") +
                            listOfNotNull(s.myCall.ifBlank { null }, s.myLocator.ifBlank { null }, s.power.ifBlank { null }?.let { tr("%s Вт", it) }, s.station["MY_RIG"]?.ifBlank { null }).joinToString(" · ").ifBlank { tr("не заполнено") },
                        open = s.myCall.isBlank() || s.myLocator.isBlank() || vm.settingsStations,
                    ) {
                        // Several stations: the list on top, the fields below are the one in work.
                        StationList(vm.stations, vm.activeStationId, vm::switchStation, vm::addStation)
                        if (many) SettingField(tr("Название станции (Дом, Выезд, Клуб)"), vm.activeStation.title, vm::renameStation)
                        val swl = ru.r3xed.qsolog.data.Swl.isSwl(s.station)
                        SettingField(if (swl) tr("Номер наблюдателя (например R3A-1234)") else tr("Мой позывной"), s.myCall, { vm.updateSettings(s.copy(myCall = it.uppercase().trim())) }, mono = true, caps = true)
                        StationSwlSwitch(swl) { vm.updateSettings(s.copy(station = ru.r3xed.qsolog.data.Swl.station(s.station, it))) }
                        val locOk = s.myLocator.isBlank() || Geo.isLocator(s.myLocator)
                        SettingField(
                            tr("QTH-локатор (например KO84ab)"), s.myLocator, { vm.updateSettings(s.copy(myLocator = it.trim())) },
                            mono = true, error = if (locOk) null else tr("Локатор: 2 буквы, 2 цифры, 2 буквы"),
                        )
                        SettingField(tr("Город / адрес QTH"), s.myQth, { vm.updateSettings(s.copy(myQth = it)) })
                        ActionButton(tr("Определить локатор"), Icons.Filled.MyLocation, vm::findMyLocator)
                        Note(tr("Расстояние и азимут считаются от QTH-локатора. Если вы сменили город, нажмите «Определить локатор»: кнопка возьмёт координаты из вашей карточки на QRZ.ru, а если их там нет, найдёт по городу."))
                        // Station defaults: copied into each new contact, where they stay as that record's own values.
                        Text(tr("Для новых записей"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                        SettingField(tr("Мощность, Вт"), s.power, { vm.updateSettings(s.copy(power = it)) }, mono = true)
                        AdifLabels.MINE.forEach { (key, label) ->
                            SettingField(tr(label), s.station[key].orEmpty(), { vm.updateSettings(s.copy(station = s.station + (key to it))) })
                        }
                        Note(tr("Эти значения попадают в каждую новую связь и хранятся в ней. Если позже их поменять, старые записи не изменятся."))
                        if (many) StationDelete(vm.activeStation) { vm.deleteStation(vm.activeStationId) }
                    }

                    SettingsBlock(tr("Выезд и активация"), vm.activation?.let { tr("идёт: %s · связей: %s", it.title, vm.activationCount) } ?: tr("нет")) {
                        ActivationSettings(vm)
                    }

                    Section(tr("Работа в эфире"))
                    SettingsBlock(
                        tr("Ввод связи"),
                        if (vm.timeOnSave) tr("время — при сохранении") else tr("время — при открытии карточки"),
                    ) {
                        // The same list as F1 and the first tab of the reference.
                        ActionButton(tr("Список клавиш"), Icons.Filled.Keyboard) { vm.showKeys = true }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
                                .toggleable(value = vm.timeOnSave, role = Role.Switch, onValueChange = vm::changeTimeOnSave)
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Фиксировать время сохранения карточки QSO"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                            Switch(checked = vm.timeOnSave, onCheckedChange = null)
                        }
                        Note(tr("Выключено: время связи — момент, когда открыта карточка «Новый QSO». Включено: в новой карточке идут часы, а время связи ставится в момент сохранения (если вы не меняли его вручную) — удобно, когда станцию долго зовут в пайл-апе. У сохранённой связи время берётся из журнала."))
                    }

                    SettingsBlock(
                        tr("Соревнования"),
                        "CONTEST MODE · " + if (vm.contestMode) tr("вкл.") + (if (vm.contestGrids) " · " + tr("обмен локаторами") else "") else tr("выкл."),
                    ) {
                        ContestModeSettings(vm)
                    }

                    SettingsBlock(tr("Диапазоны и виды связи"), tr("диапазонов: %s · видов: %s", vm.enabledBands.size, vm.enabledModes.size)) {
                        Section(tr("Диапазоны"))
                        ToggleGrid(BANDS, vm.enabledBands, vm::setBandEnabled)
                        Note(tr("Включённые диапазоны показываются кнопками при добавлении связи."))
                        Section(tr("Вид связи"))
                        ToggleGrid(MODES, vm.enabledModes, vm::setModeEnabled)
                        Note(tr("Если у записи диапазон или вид, который здесь выключен, кнопка для него в её карточке всё равно видна."))
                    }

                    Section(tr("Журнал и программа"))
                    SettingsBlock(
                        tr("Журнал связей"),
                        (if (vm.sheetUrl.isNotBlank()) tr("синхронизация Google: вкл.") else tr("синхронизация Google: выкл.")) + " · " + tr("записей: %s", vm.total),
                    ) {
                        ActionButton(tr("Экспорт и импорт…"), Icons.Filled.ImportExport) { vm.showTransfer = true }
                        ActionButton(tr("Выбрать часть журнала…"), Icons.Filled.FilterList) { vm.showSelect = true }
                        Note(tr("ADIF, CSV, ЕРМАК / Cabrillo и онлайн-журналы — в окне «Экспорт и импорт» (оно же в меню «Файл»). «Выбрать часть журнала» отмечает записи за период, на нужных диапазонах и видах; потом нажмите «Экспорт» над журналом."))

                        SheetSyncSettings(vm)
                        BackupSettings(vm)

                        var confirmDeleteAll by remember { mutableStateOf(false) }
                        Button(
                            onClick = { confirmDeleteAll = true },
                            enabled = vm.total > 0,
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                        ) {
                            Icon(Icons.Filled.DeleteForever, null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Удалить всю историю QSO"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        if (confirmDeleteAll) {
                            AlertDialog(
                                onDismissRequest = { confirmDeleteAll = false },
                                icon = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                                title = { Text(tr("Удалить всю историю QSO?")) },
                                text = {
                                    Text(
                                        tr("Будут удалены все связи (%s) и голосовые заметки. Отменить это нельзя. Если нужна копия, сначала сделайте экспорт в ADIF или CSV.", vm.total),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = { confirmDeleteAll = false; vm.deleteAll() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                                    ) { Text(tr("Удалить всё")) }
                                },
                                dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text(tr("Отмена")) } },
                            )
                        }
                    }

                    SettingsBlock(
                        tr("Интерфейс"),
                        listOfNotNull(
                            if (vm.language == Lang.SYSTEM) I18n.current.title else vm.language.title,
                            tr("тема: %s", vm.themeMode.label.lowercase()),
                            if (vm.uiScale != ru.r3xed.qsolog.data.UiScale.S100) tr("масштаб %s", vm.uiScale.label) else null,
                            tr("клавиши: %s", if (vm.keymap.isEmpty()) tr("как в программе") else tr("свои")),
                        ).joinToString(" · ").let { if (vm.simpleUi) tr("простой") + " · " + it else it },
                    ) {
                        SwitchRow(tr("Простой интерфейс"), vm.simpleUi) { vm.changeSimpleUi(it) }
                        Note(tr("Простой интерфейс: в меню только частые пункты. Пункт возвращается, когда его функция включена: «Пульт трансивера» — с CAT, «Следующая своя станция» — когда станций несколько, ЕРМАК / Cabrillo — в режиме контеста. Клавиши и «Команды…» (Ctrl+K, ⌘K) находят всё. Действует только на этом компьютере; меняется и в меню «Вид»."))
                        MenuSetupLines(vm.menuNow.missing(phone = false).size, onMenu = { vm.openMenuSetup() }, onMissing = { vm.openMenuSetup(ru.r3xed.qsolog.menu.MenuSetupAt.MISSING) }, onButtons = { vm.editButtons = true })
                        // The windows apart are found here too, not only in the CAT settings (user, 08.12.2026).
                        SwitchRow(tr("Отдельное окно: карточка QSO"), vm.separateCard) { vm.toggleSeparateCard() }
                        SwitchRow(tr("Отдельное окно: DX-кластер"), vm.separateDx) { vm.toggleSeparateDx() }
                        Note(tr("Карточку QSO и DX-кластер можно открывать в своих окнах — по отдельности: например, только кластер на втором мониторе, а карточка на месте. Журнал остаётся в главном окне. У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в этом окне, либо «Вид → Масштаб окон». В кластере кнопка «По трансиверу» показывает споты диапазона и вида, на котором стоит трансивер (CAT)."))
                        Text(tr("Язык / Language"), style = MaterialTheme.typography.titleSmall)
                        // Same row of options as the theme; the chosen one is filled.
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Lang.entries.forEach { l ->
                                val on = vm.language == l
                                Box(
                                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp))
                                        .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                                        .selectable(selected = on, role = Role.RadioButton) { vm.changeLanguage(l) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (l == Lang.SYSTEM) tr("Как в системе") else l.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Note(tr("Язык интерфейса") + ": Русский / English. " + tr("«Как в системе» — русский, если язык системы русский, украинский или белорусский, иначе английский."))
                        Text(tr("Тема"), style = MaterialTheme.typography.titleSmall)
                        // Three options in one row; the chosen one is filled.
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val on = vm.themeMode == mode
                                Box(
                                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp))
                                        .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                                        .selectable(selected = on, role = Role.RadioButton) { vm.setTheme(mode) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        mode.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Note(tr("«Как в системе» переключается вместе с тёмной темой системы (в macOS и Windows; в Linux — светлая)."))
                        if (vm.themeMode == ThemeMode.CUSTOM) CustomThemeEditor(vm.customTheme, vm::changeCustomTheme, analog = { AnalogSMeter(METER_SAMPLE) })
                        ContrastSwitch(vm.highContrast, vm::changeHighContrast)
                        if (!vm.highContrast) FocusRingSwitch(vm.focusRing, vm::changeFocusRing)
                        SwitchRow(tr("Журнал таблицей"), vm.tableMode) { vm.toggleTableMode() }
                        Note(tr("Вся история QSO — компактной таблицей на всё окно, как в классических логгерах: колонки выбираются кнопкой «Колонки», щелчок по заголовку сортирует, над таблицей — поиск, фильтры и группировка. Новое QSO открывается компактной карточкой поверх таблицы. Включается и в меню «Вид»."))
                        SwitchRow(tr("Компактная карточка QSO"), vm.compactCard) { vm.toggleCompactCard() }
                        Note(tr("Для журнала таблицей: бланк из ячеек над таблицей — все поля связи сразу на виду, журнал под ним не закрыт; так же и в отдельном окне. Выключено — обычная карточка."))
                        Text(tr("Отступы в таблице"), style = MaterialTheme.typography.titleSmall)
                        TableGapPicker(vm.tableGap, vm::changeTableGap)
                        Note(tr("Свободное место вокруг текста в строках таблицы, в долях размера буквы: 0% — строки почти вплотную, 50% — отступ в половину буквы. Меньше отступ — больше связей на экране."))
                        Text(tr("Масштаб интерфейса"), style = MaterialTheme.typography.titleSmall)
                        ScalePicker(vm.uiScale, vm::changeUiScale)
                        Note(
                            tr("От 50% до 150% с шагом 10%: меньше 100% — компактный вид (кнопки, поля и отступы меньше, текст уменьшается мягче, в окно помещается больше журнала и карточки), больше 100% — всё крупнее, и таблица, и карточка.") + " " +
                                if (ru.r3xed.qsolog.IS_MAC) tr("Клавиши: ⌘+ и ⌘− (⌘0 — 100%), ⌘ или Ctrl с колесом мыши, меню «Вид».") else tr("Клавиши: Ctrl + и Ctrl − (Ctrl 0 — 100%), Ctrl с колесом мыши, меню «Вид».")
                        )
                        KeysSettings(vm)
                    }

                    Section(tr("Подключения"))
                    PageRow(tr("Оборудование и программы"), hardwareSummary(vm), Icons.Filled.Router, alert = catAlert(vm)) { vm.settingsPage = SettingsPage.HARDWARE }
                    PageRow(tr("Справочники и онлайн-журналы"), sourcesSummary(vm), Icons.Filled.TravelExplore, alert = sourcesAlert(vm)) { vm.settingsPage = SettingsPage.SOURCES }

                    // About: version, tap to open the project page.
                            Column(
                        Modifier.fillMaxWidth().padding(top = 28.dp)
                            .clickable(onClickLabel = tr("Открыть страницу проекта на GitHub")) { openUrl(PROJECT_URL) }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        QsoLogo(fontSize = 22.sp)
                        Text(tr("Версия %s", APP_VERSION), style = MaterialTheme.typography.bodyLarge, color = x.muted)
                        Text(
                            PROJECT_URL.removePrefix("https://"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AboutActions(onWhatsNew = { vm.showWhatsNew = true }) {
                            ru.r3xed.qsolog.ProblemReport.url(
                                APP_VERSION, System.getProperty("os.name") + " " + System.getProperty("os.version"), System.getProperty("os.arch"),
                            )
                        }
                    }
                    UpdateCheck(vm)
                    if (ru.r3xed.qsolog.IS_MAC) MacCommandButton(vm)
                    Spacer(Modifier.height(24.dp))
                }
                SettingsPage.HARDWARE -> {
                    SettingsBlock(
                        tr("CAT — трансивер"),
                        if (!vm.catConfig.enabled) tr("выключено") + " · " + Rigs.title(vm.catConfig.model)
                        else vm.catStatus.let { st -> (st as? CatStatus.Connected)?.state?.takeIf { !st.silent }?.let { Rigs.title(vm.catConfig.model) + " · " + it.short() } ?: st.describe() },
                        alert = catAlert(vm),
                    ) {
                        CatSettings(vm)
                    }

                    SettingsBlock(
                        tr("Цифровые виды — WSJT-X, JTDX, MSHV"),
                        if (!vm.digiConfig.enabled) tr("выключено") else vm.digiStatus.describe(),
                    ) {
                        DigiSettings(vm)
                    }

                    SettingsBlock(
                        tr("fldigi — RTTY, PSK31, Olivia"),
                        if (!vm.fldigiConfig.enabled) tr("выключено") else vm.fldigiStatus.describe(),
                    ) {
                        FldigiSettings(vm)
                    }

                    SettingsBlock(tr("Удалённая станция"), remoteSummary(vm)) { RemoteSettings(vm) }

                    SettingsBlock(tr("Телеграф (CW) — ключ, TCI, cwdaemon"), cwSummary(vm)) {
                        CwSettings(vm)
                    }

                    SettingsBlock(
                        tr("Запускать вместе с QSO-LOG"),
                        vm.startApps.count { it.enabled }.let { if (it > 0) tr("приложений: %s", it) else tr("ничего") },
                    ) {
                        StartAppsSettings(vm)
                    }
                    Spacer(Modifier.height(24.dp))
                }
                SettingsPage.SOURCES -> {
                    // Where callsign data comes from, in the order it is asked: XML API → the site → HamQTH.
                    SettingsBlock(
                        tr("Данные о корреспонденте"),
                        listOf(
                            "XML API: " + when {
                                s.qrzLogin.isBlank() -> tr("нет")
                                vm.qrzOk == true -> tr("подключено")
                                vm.qrzOk == false -> tr("ошибка")
                                else -> tr("указан")
                            },
                            tr("сайт: ") + when {
                                s.qrzSiteEmail.isBlank() -> tr("нет")
                                vm.qrzSiteOk == true -> tr("вход выполнен")
                                vm.qrzSiteOk == false -> tr("ошибка")
                                else -> tr("указан")
                            },
                            "QRZ.com: " + when {
                                s.qrzComLogin.isBlank() -> tr("нет")
                                vm.qrzComOk == true -> tr("вход выполнен")
                                vm.qrzComOk == false -> tr("ошибка")
                                else -> tr("указан")
                            },
                            "HamQTH: " + if (vm.hamqthEnabled) tr("вкл") else tr("выкл"),
                        ).joinToString(" · ", prefix = if (vm.infoFromLog) tr("сначала журнал") + " · " else ""),
                        open = s.qrzLogin.isBlank() && s.qrzSiteEmail.isBlank() && s.qrzComLogin.isBlank(),
                        alert = sourcesAlert(vm),
                    ) {
                        // Before every callbook: a station worked before is taken from the log, offline and with past corrections.
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
                                .toggleable(value = vm.infoFromLog, role = Role.Switch, onValueChange = vm::changeInfoFromLog)
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Брать данные из прошлой связи"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                            Switch(checked = vm.infoFromLog, onCheckedChange = null)
                        }
                        Note(tr("Если со станцией уже была связь, имя, QTH, страна, локатор, область и зоны берутся из последней такой связи, где они заполнены, и справочники не спрашиваются: карточка заполняется сразу, без интернета и с вашими прежними исправлениями. Позывной должен совпасть полностью: UA3DEMO и UA3DEMO/P — разные станции. Если связей с позывным не было, поиск идёт по справочникам ниже, как обычно. Свежие данные из справочников — кнопка «Из справочников» в карточке; то, чего справочники не знают, останется из журнала."))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
                                .toggleable(value = vm.nameOnly, role = Role.Switch, onValueChange = vm::changeNameOnly)
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Записывать только имя"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                            Switch(checked = vm.nameOnly, onCheckedChange = null)
                        }
                        Note(tr("В карточку попадает только имя корреспондента, без отчества и фамилии: «Иван», а не «Иван Петрович Демонстров»."))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
                                .toggleable(value = vm.latinLookup, role = Role.Switch, onValueChange = vm::changeLatinLookup)
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Латиницей (как в загранпаспорте)"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
                            Switch(checked = vm.latinLookup, onCheckedChange = null)
                        }
                        Note(tr("Имя, QTH и область из справочников записываются латиницей: «Shchukin», «Khabarovsk», «Moskovskaia oblast», страна — по списку DXCC («European Russia»). Удобно для выгрузки в LoTW, eQSL, Club Log и на сайты, которые плохо понимают кириллицу. Уже сохранённые связи и данные из прошлых связей не меняются."))
                        Note(tr("Данные корреспондента ищутся по порядку: 1) XML API QRZ.ru — основной и правильный способ; 2) сайт QRZ.ru по вашим e-mail и паролю — запасной, если XML API не указан или не ответил; 3) сайт QRZ.com — если QRZ.ru не знает позывного (зарубежные станции) или не ответил; 4) HamQTH — только страна и область, если остальные ничего не дали."))
                        Section(tr("1. QRZ.ru — XML API (основной)"))
                        SettingField(tr("Логин"), s.qrzLogin, { vm.updateSettings(s.copy(qrzLogin = it.trim())) }, mono = true)
                        var show by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = s.qrzPassword,
                            onValueChange = { vm.updateSettings(s.copy(qrzPassword = it)) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("Пароль")) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { show = !show }) {
                                    Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (show) tr("Скрыть пароль") else tr("Показать пароль"))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                        vm.qrzStatus?.let { status ->
                            val color = when (vm.qrzOk) {
                                true -> x.ok
                                false -> MaterialTheme.colorScheme.error
                                null -> x.muted
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).background(color, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(status, color = color, style = MaterialTheme.typography.titleSmall)
                            }
                    }
                    QrzApiHelp(expandedByDefault = s.qrzLogin.isBlank())
                    ActionButton(tr("Проверить подключение"), null, vm::testQrz)
                    Note(
                        when {
                            IS_MAC -> tr("Пароль хранится в Связке ключей macOS.")
                            IS_WINDOWS -> tr("Пароль хранится в Диспетчере учётных данных Windows.")
                            else -> tr("Пароль хранится в связке ключей (GNOME Keyring или KWallet). Если её нет, пароль записывается в файл настроек в домашней папке.")
                        },
                    )
                    Note(tr("Это основной и правильный способ подключения: XML API — официальный интерфейс QRZ.ru для программ-журналов. Если указаны и эта учётная запись, и учётная запись сайта ниже, данные берутся через XML API."))
                        Section(tr("2. Сайт QRZ.ru (запасной)"))
                        Note(tr("Запасной способ, если доступа к XML API нет. Правильнее подключаться через XML API (блок выше): это официальный интерфейс для программ. Здесь программа входит на сайт qrz.ru с вашими e-mail и паролем и читает страницу позывного (www.qrz.ru/db/ПОЗЫВНОЙ): имя, город, область, RDA и то, что сайт показывает после входа."))
                        SettingField(tr("E-mail на qrz.ru"), s.qrzSiteEmail, { vm.updateSettings(s.copy(qrzSiteEmail = it.trim())) }, mono = true)
                        var showSite by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = s.qrzSitePassword,
                            onValueChange = { vm.updateSettings(s.copy(qrzSitePassword = it)) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("Пароль от сайта")) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            visualTransformation = if (showSite) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showSite = !showSite }) {
                                    Icon(if (showSite) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (showSite) tr("Скрыть пароль") else tr("Показать пароль"))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                        vm.qrzSiteStatus?.let { status ->
                            val color = when (vm.qrzSiteOk) {
                                true -> x.ok
                                false -> MaterialTheme.colorScheme.error
                                null -> x.muted
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).background(color, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(status, color = color, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        ActionButton(tr("Проверить вход"), null, vm::testQrzSite)
                        Note(tr("Ограничения: страница сайта — не интерфейс для программ, после изменений на сайте поиск может перестать работать; каждый запрос добавляет абоненту «Просмотр»; правила сайта могут запрещать автоматические запросы. Если указана и учётная запись XML API, данные берутся через неё, а сайт — только когда XML API не ответил."))
                        CallbookAccount(
                            tr("3. QRZ.com — XML API"),
                            tr("Справочник QRZ.com через его интерфейс для программ (xmldata.qrz.com) — тот же логин и пароль, что на qrz.com. Полная запись — имя, QTH, локатор, координаты и зоны — с подпиской QRZ.com «XML Logbook Data»; без неё приходят только имя и страна, остальное дополнят следующие справочники. Его данные идут после QRZ.ru и перед сайтом QRZ.com."),
                            s.qrzComXmlLogin, s.qrzComXmlPassword, vm.callbookStatus["qrzcomxml"],
                            { vm.updateSettings(s.copy(qrzComXmlLogin = it)) }, { vm.updateSettings(s.copy(qrzComXmlPassword = it)) }, { vm.testCallbook("qrzcomxml") },
                        )
                        Section(tr("4. Сайт QRZ.com"))
                        Note(tr("Для зарубежных позывных, которых нет на QRZ.ru. Программа входит на qrz.com с вашей учётной записью (подойдёт бесплатная) и читает страницу позывного (www.qrz.com/db/ПОЗЫВНОЙ): имя, город, страну, локатор, координаты и зоны."))
                        SettingField(tr("Логин QRZ.com (позывной или e-mail)"), s.qrzComLogin, { vm.updateSettings(s.copy(qrzComLogin = it.trim())) }, mono = true)
                        var showCom by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = s.qrzComPassword,
                            onValueChange = { vm.updateSettings(s.copy(qrzComPassword = it)) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("Пароль QRZ.com")) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            visualTransformation = if (showCom) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showCom = !showCom }) {
                                    Icon(if (showCom) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (showCom) tr("Скрыть пароль") else tr("Показать пароль"))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                        vm.qrzComStatus?.let { status ->
                            val color = when (vm.qrzComOk) {
                                true -> x.ok
                                false -> MaterialTheme.colorScheme.error
                                null -> x.muted
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).background(color, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(status, color = color, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        ActionButton(tr("Проверить вход"), null, vm::testQrzCom)
                        Note(tr("Ограничения те же, что у сайта QRZ.ru: страница — не интерфейс для программ и может измениться; учётные записи с двухфакторным входом не поддерживаются."))
                        CallbookAccount(
                            tr("5. HamQTH — справочник"),
                            tr("Бесплатная учётная запись hamqth.com (регистрация на сайте). Имя, QTH, локатор и координаты станции — для зарубежных и российских позывных; его данные идут после QRZ.ru и QRZ.com и дополняют их, если там нет QTH или координат."),
                            s.hamqthLogin, s.hamqthPassword, vm.callbookStatus["hamqth"],
                            { vm.updateSettings(s.copy(hamqthLogin = it)) }, { vm.updateSettings(s.copy(hamqthPassword = it)) }, { vm.testCallbook("hamqth") },
                        )
                        CallbookAccount(
                            tr("6. QRZCQ"),
                            tr("Справочник qrzcq.com. Поиск через программы QRZCQ даёт только премиум-участникам; его данные идут последними — когда остальные не нашли позывной, QTH или координаты."),
                            s.qrzcqLogin, s.qrzcqPassword, vm.callbookStatus["qrzcq"],
                            { vm.updateSettings(s.copy(qrzcqLogin = it)) }, { vm.updateSettings(s.copy(qrzcqPassword = it)) }, { vm.testCallbook("qrzcq") },
                        )
                        Section(tr("7. HamQTH — страна и область"))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
                                .toggleable(value = vm.hamqthEnabled, role = Role.Switch, onValueChange = vm::setHamqth)
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Страна и область по позывному"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(checked = vm.hamqthEnabled, onCheckedChange = null)
                        }
                        Note(
                            tr("Если учётной записи QRZ.ru нет, позывного там нет или QRZ.ru не отвечает, программа спросит бесплатный справочник HamQTH.com. Он по префиксу даёт страну, область, зоны CQ и ITU и центр области — расстояние тогда примерное, со знаком ≈. Имени и точного QTH там нет. Учётная запись не нужна."),
                        )
                    }

                    SettingsBlock(tr("DX-кластер"), dxSummary(vm.dxConfig, s.myCall), open = vm.settingsReturn == ru.r3xed.qsolog.Pane.DxCluster) {
                        DxClusterSettings(vm.dxConfig, s.myCall, vm::changeDxConfig)
                        OwnMarkSettings(vm.ownMarkMinutes, vm::changeOwnMarkMinutes)
                        DxAlertSettings(vm)
                    }

                    SettingsBlock(tr("Онлайн-журналы: LoTW, eQSL, Club Log, QRZ.com, HAMLOG"), onlineSummary(vm.online, s.myCall, lotwReady = vm.uploadProblem(ru.r3xed.qsolog.data.OnlineLog.LOTW) == null)) {
                        OnlineSettings(
                            vm.online, vm::changeOnline, computer = true, tqslFound = vm.tqslExecutable(),
                            lotwCerts = vm.lotwCerts.map { it.callsign to ru.r3xed.qsolog.data.Lotw.describe(it) },
                            onPickP12 = {
                                val d = java.awt.FileDialog(null as java.awt.Frame?, tr("Сертификат LoTW (.p12)"), java.awt.FileDialog.LOAD)
                                d.setFilenameFilter { _, name -> name.lowercase().endsWith(".p12") || name.lowercase().endsWith(".pfx") }
                                if (!ru.r3xed.qsolog.IS_MAC) d.file = "*.p12"
                                d.isVisible = true
                                val name = d.file
                                val dir = d.directory
                                if (name != null && dir != null) vm.importLotwP12(java.io.File(dir, name))
                            },
                            onForgetP12 = vm::forgetLotwCert,
                            hamlogCode = vm.hamlogCode, hamlogBusy = vm.hamlogBusy,
                            onHamlogConnect = vm::connectHamlog, onHamlogCancel = vm::cancelHamlog,
                            onHamlogOpen = { ru.r3xed.qsolog.openUrl(it) }, onHamlogDisconnect = vm::disconnectHamlog,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        }
    }
}

private const val PROJECT_URL = "https://github.com/vladkondratyev/qso-log"

/** The command `qso-log-cli` for the Mac's Terminal, see [ru.r3xed.qsolog.MacCommand]. */
@Composable
private fun MacCommandButton(vm: AppState) {
    var on by remember { mutableStateOf(ru.r3xed.qsolog.MacCommand.installed()) }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (on) Text(tr("Команда qso-log-cli для Терминала установлена"), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
        else TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                val said = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ru.r3xed.qsolog.MacCommand.install() }
                on = ru.r3xed.qsolog.MacCommand.installed()
                busy = false
                vm.say(said)
            }
        }) { Text(tr("Установить команду qso-log-cli для Терминала")) }
    }
}

/** "Проверить обновления": asks GitHub for the latest release; a newer one opens a dialog with its changes and a download. */
@Composable
private fun UpdateCheck(vm: AppState) {
    val x = LocalExtra.current
    val state = vm.update
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = vm::checkUpdate,
            enabled = state != UpdateState.Checking,
            modifier = Modifier.height(52.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            if (state == UpdateState.Checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(Icons.Filled.SystemUpdate, null)
            Spacer(Modifier.width(8.dp))
            Text(if (state == UpdateState.Checking) tr("Проверяю…") else tr("Проверить обновления"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        when (state) {
            UpdateState.UpToDate -> Text(tr("У вас последняя версия %s", APP_VERSION), style = MaterialTheme.typography.bodyLarge, color = x.ok)
            is UpdateState.Failed -> Text(state.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            else -> {}
        }
        SwitchRow(tr("Автоматически проверять новую версию при запуске программы"), vm.autoUpdateCheck) { vm.changeAutoUpdateCheck(it) }
    }
}

/**
 * "Доступна версия": what is new in it and the download. Shown over any screen — after "Проверить обновления" or by
 * the check at start; closed, that version is not offered at start again.
 */
@Composable
fun UpdateDialog(vm: AppState) {
    val state = vm.update
    if (state is UpdateState.Available) {
        val r = state.release
        AlertDialog(
            onDismissRequest = vm::dismissUpdate,
            icon = { Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(tr("Доступна версия %s", r.version)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Установлена %s. Что нового:", APP_VERSION), style = MaterialTheme.typography.titleSmall)
                    Text(r.notes.ifBlank { tr("Описание изменений есть на странице релиза.") }, style = MaterialTheme.typography.bodyLarge)
                }
            },
            confirmButton = {
                // The file for this system (DMG, EXE, ZIP, DEB or RPM) downloads in the browser; install it over the current version.
                Button(onClick = { openUrl(r.downloadUrl); vm.dismissUpdate() }) { Text(tr("Обновить")) }
            },
            dismissButton = { TextButton(onClick = vm::dismissUpdate) { Text(tr("Позже")) } },
        )
    }
}

private const val QRZ_API_REQUEST_URL = "https://www.qrz.ru/personal/settings/apiuser"
private const val QRZ_API_HELP_URL = "https://www.qrz.ru/help/api/xml"

/**
 * How to get XML API access on QRZ.ru, from their help page. Open right away while no login is entered;
 * afterwards folded into one "Как получить доступ?" line.
 */
@Composable
private fun QrzApiHelp(expandedByDefault: Boolean) {
    val x = LocalExtra.current
    var open by rememberSaveable(expandedByDefault) { mutableStateOf(expandedByDefault) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = if (open) tr("Свернуть") else tr("Развернуть")) { open = !open }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Как получить доступ?"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                tr("Войдите на qrz.ru. Ваш позывной должен быть в Callbook QRZ.ru."),
                tr("Откройте «Личные данные» → внизу раздел «XML API» → «Создать аккаунт»."),
                tr("Укажите свой позывной и программу: QSO-LOG."),
                tr("Логин и пароль для XML API придут через некоторое время. Это не пароль от сайта."),
            ).forEachIndexed { i, step ->
                Row {
                    Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                    Text(step, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                tr("Доступ дают только на постоянные позывные радиолюбителей и наблюдателей, только для личного аппаратного журнала."),
                style = MaterialTheme.typography.bodyMedium, color = x.muted,
            )
            OutlinedButton(
                onClick = { openUrl(QRZ_API_REQUEST_URL) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
                Spacer(Modifier.width(8.dp))
                Text(tr("Запросить доступ на QRZ.ru"), fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(
                tr("Подробнее: qrz.ru/help/api/xml"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(onClickLabel = tr("Открыть справку QRZ.ru")) { openUrl(QRZ_API_HELP_URL) }.padding(vertical = 4.dp),
            )
        }
    }
}

internal fun settingsTitle(page: SettingsPage) = when (page) {
    SettingsPage.MAIN -> tr("Настройки")
    SettingsPage.HARDWARE -> tr("Оборудование и программы")
    SettingsPage.SOURCES -> tr("Справочники и онлайн-журналы")
}

/** What the equipment page has switched on, for its row on the main page. */
private fun hardwareSummary(vm: AppState): String = listOfNotNull(
    "CAT: " + if (vm.catConfig.enabled) Rigs.title(vm.catConfig.model) else tr("выкл."),
    "WSJT-X/JTDX".takeIf { vm.digiConfig.enabled },
    "CW".takeIf { vm.cwConfig.enabled },
    vm.startApps.count { it.enabled }.takeIf { it > 0 }?.let { tr("автозапуск: %s", it) },
).joinToString(" · ")

/** The callbooks and online logs that are set up, for their row on the main page. */
private fun sourcesSummary(vm: AppState): String {
    val s = vm.settings
    return listOfNotNull(
        "QRZ.ru".takeIf { s.qrzLogin.isNotBlank() || s.qrzSiteEmail.isNotBlank() },
        "QRZ.com".takeIf { s.qrzComLogin.isNotBlank() },
        "HamQTH".takeIf { vm.hamqthEnabled },
    ).joinToString(", ").ifBlank { tr("нет учётных записей") } + " · " + tr("онлайн-журналы: %s", onlineSummary(vm.online, s.myCall, lotwReady = vm.uploadProblem(ru.r3xed.qsolog.data.OnlineLog.LOTW) == null))
}

/** A row that opens a settings page: icon, title, what is set there, arrow. */
@Composable
internal fun PageRow(title: String, summary: String, icon: ImageVector, alert: Boolean = false, onClick: () -> Unit) {
    val x = LocalExtra.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp))
            .border(1.dp, x.line, RoundedCornerShape(16.dp)).background(x.field)
            .clickable(onClickLabel = tr("Открыть"), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (alert) AlertDot()
            }
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = x.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

/** The settings block "Поиск по настройкам" picked: it unfolds and scrolls into view. */
internal val LocalSettingsFocus = androidx.compose.runtime.compositionLocalOf<String?> { null }

/** "Требует внимания": a red dot after a block's title (a login refused, the radio not answering). */
@Composable
internal fun AlertDot() {
    Box(Modifier.padding(start = 8.dp).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.error))
}

/** A collapsible settings block: title, one-line summary of what is set, chevron. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SettingsBlock(title: String, summary: String, open: Boolean = false, alert: Boolean = false, content: @Composable () -> Unit) {
    val x = LocalExtra.current
    var expanded by rememberSaveable(title) { mutableStateOf(open) }
    val focus = LocalSettingsFocus.current
    val seen = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    androidx.compose.runtime.LaunchedEffect(focus) {
        if (focus != null && (focus == title || tr(focus) == title)) {
            expanded = true
            kotlinx.coroutines.delay(150)
            seen.bringIntoView()
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).bringIntoViewRequester(seen).clip(RoundedCornerShape(16.dp))
            .border(1.dp, x.line, RoundedCornerShape(16.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().background(x.field)
                .clickable(onClickLabel = if (expanded) tr("Свернуть") else tr("Развернуть")) { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (alert) AlertDot()
                }
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (expanded) {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
}

/** Items with an on/off switch each, two to a row. */
@Composable
private fun ToggleGrid(items: List<String>, enabled: Set<String>, onToggle: (String, Boolean) -> Unit) {
    val x = LocalExtra.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    val on = item in enabled
                    Row(
                        Modifier.weight(1f)
                            .background(x.field, RoundedCornerShape(12.dp))
                            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle(item, it) })
                            .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        // The row handles the tap; the switch only shows the state.
                        Switch(checked = on, onCheckedChange = null)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun Section(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LocalExtra.current.muted,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
internal fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
}

@Composable
internal fun ActionButton(text: String, icon: ImageVector?, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
        if (icon != null) {
            Icon(icon, null)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun SettingField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    mono: Boolean = false,
    caps: Boolean = false,
    error: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        textStyle = if (mono) TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        else MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp),
        keyboardOptions = KeyboardOptions(
            capitalization = if (caps) KeyboardCapitalization.Characters else KeyboardCapitalization.None,
            autoCorrect = false,
        ),
        shape = RoundedCornerShape(12.dp),
    )
}

/**
 * Sync through the user's Google Sheet: the steps, the Apps Script code to copy into the sheet, the script's address
 * and the button. Sync runs only when the user presses it (here, in the log's menu or in the "Файл" menu).
 */
@Composable
private fun SheetSyncSettings(vm: AppState) {
    val x = LocalExtra.current
    val clipboard = LocalClipboardManager.current
    Section(tr("Синхронизация по Wi-Fi, без Google"))
    Note(tr("Ваши телефон и компьютер обмениваются связями сами, пока они в одной домашней сети. Доступ получают только устройства, которые вы добавили."))
    ActionButton(tr("Синхронизация по Wi-Fi…"), Icons.Filled.Wifi) { vm.showLanSync = true }
    Section(tr("Синхронизация через Google Таблицу"))
    Note(tr("Один журнал на нескольких устройствах — телефонах, планшете, компьютере. Связи собираются в вашей Google Таблице; синхронизация — по кнопке «Синхронизировать»."))
    val steps = listOf(
        tr("Откройте на компьютере свою Google Таблицу — можно новую, пустую."),
        tr("Меню «Расширения → Apps Script». Сотрите всё в окне редактора и вставьте код скрипта: кнопка «Скопировать код скрипта» ниже кладёт его в буфер обмена."),
        tr("Нажмите «Сохранить», затем «Начать развёртывание → Новое развёртывание», тип — «Веб-приложение». Укажите «Запуск от имени: я» и «У кого есть доступ: все», нажмите «Начать развёртывание» и разрешите доступ своему аккаунту. Google предупредит, что приложение не проверено: это ваш скрипт — «Дополнительные настройки → Перейти»."),
        tr("Скопируйте «URL веб-приложения» — он заканчивается на /exec — и вставьте в поле «Адрес скрипта» ниже."),
        tr("Введите тот же адрес в QSO-LOG на других устройствах. Первая синхронизация объединит журналы, одинаковые связи склеятся. Дальше нажимайте «Синхронизировать» на любом устройстве."),
    )
    steps.forEachIndexed { i, s ->
        Row {
            Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
            Text(s, style = MaterialTheme.typography.bodyMedium)
        }
    }

    // The code itself: visible, selectable, and one button to copy it whole.
    Box(
        Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(12.dp)).background(x.field)
            .verticalScroll(rememberScrollState()).padding(10.dp),
    ) {
        SelectionContainer {
            // Ligatures off: "===" must read as three characters, as it will be pasted.
            Text(SheetSync.SCRIPT, fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, style = LocalTextStyle.current.copy(fontFeatureSettings = "liga 0, calt 0"))
        }
    }
    ActionButton(tr("Скопировать код скрипта"), Icons.Filled.ContentCopy) {
        clipboard.setText(AnnotatedString(SheetSync.SCRIPT))
        vm.say(tr("Код скрипта скопирован: вставьте его в «Расширения → Apps Script»"))
    }

    var url by remember { mutableStateOf(vm.sheetUrl) }
    val bad = url.isNotBlank() && !SheetSync.isScriptUrl(url)
    OutlinedTextField(
        value = url,
        onValueChange = { url = it.trim(); vm.changeSheetUrl(url) },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        label = { Text(tr("Адрес скрипта (…/exec)")) },
        placeholder = { Text("https://script.google.com/macros/s/…/exec", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = bad,
        supportingText = if (bad) { { Text(tr("Нужен «URL веб-приложения» из развёртывания скрипта, а не ссылка на таблицу")) } } else null,
        trailingIcon = {
            IconButton(onClick = {
                clipboard.getText()?.text?.trim()?.let { url = it; vm.changeSheetUrl(it) }
            }) { Icon(Icons.Filled.ContentPaste, tr("Вставить из буфера")) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrect = false),
        shape = RoundedCornerShape(12.dp),
    )
    Button(
        onClick = vm::syncSheet,
        enabled = SheetSync.isScriptUrl(url) && !vm.sheetSyncing,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        if (vm.sheetSyncing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else Icon(Icons.Filled.Sync, null)
        Spacer(Modifier.width(8.dp))
        Text(if (vm.sheetSyncing) tr("Синхронизация…") else tr("Синхронизировать"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
    if (vm.sheetStatus.isNotBlank()) {
        Text(
            vm.sheetStatus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = if (vm.sheetOk == false) MaterialTheme.colorScheme.error else if (vm.sheetOk == true) x.ok else x.muted,
        )
    }
    Note(tr("Адрес скрипта — как пароль: кто его знает, может менять журнал. Саму таблицу открывать по ссылке не нужно."))
    Note(tr("В таблице появится лист «QSO-LOG»: в первой строке — названия полей и их описание, дальше по строке на связь. Связи можно править прямо в таблице. Чтобы удалить связь на всех устройствах, поставьте Y в столбце deleted — строку не удаляйте. Голосовые заметки остаются на своём устройстве. «Удалить весь журнал» очищает только это устройство: при следующей синхронизации связи вернутся из таблицы."))
    SettingsSyncBlock(vm)
}
/**
 * «Синхронизация настроек»: the program's settings through a second table and a second script (a second address
 * …/exec, "a second sync token"); the log's script stays as it is. Accounts of outside services go only on request,
 * with the warning that they are then kept in Google's cloud.
 */
@Composable
private fun SettingsSyncBlock(vm: AppState) {
    val x = LocalExtra.current
    val clipboard = LocalClipboardManager.current
    Section(tr("Синхронизация настроек программы"))
    SwitchRow(tr("Синхронизировать настройки программы"), vm.settingsSyncOn) { vm.changeSettingsSync(it) }
    Note(tr("Тема, диапазоны и виды, клавиши, макросы F1–F8, CAT и телеграф, станции, кластер, фильтры и прочие настройки — одинаковые на всех ваших устройствах. Не переносится то, что относится к самому устройству: COM-порты, пути к файлам, масштаб интерфейса. Журнал синхронизируется отдельно, скриптом выше: он остаётся как был."))
    if (!vm.settingsSyncOn) return
    SwitchRow(tr("Передавать и учётные записи внешних сервисов"), vm.settingsSyncCreds) { vm.changeSettingsSyncCreds(it) }
    Text(
        tr("Внимание: логины, пароли и ключи QRZ.ru, QRZ.com, HamQTH, QRZCQ, LoTW, eQSL, Club Log, DX-кластера и сетевого входа трансивера будут храниться в вашей Google Таблице в облаке Google, а не только на ваших устройствах. Любой, у кого есть доступ к этой таблице или адрес её скрипта, увидит их открытым текстом. Включайте, только если таблица — ваша личная и никому не открыта. Без этого переключателя учётные записи остаются только на устройстве, и на каждом их нужно ввести самому."),
        style = MaterialTheme.typography.bodyMedium,
        color = if (vm.settingsSyncCreds) MaterialTheme.colorScheme.error else x.muted,
        fontWeight = if (vm.settingsSyncCreds) FontWeight.Bold else null,
    )
    Text(tr("Как получить второй адрес (токен) синхронизации"), style = MaterialTheme.typography.titleSmall)
    val steps = listOf(
        tr("Создайте НОВУЮ Google Таблицу, например «QSO-LOG настройки». Не используйте таблицу журнала: у неё уже есть свой скрипт, его не трогайте."),
        tr("В новой таблице: «Расширения → Apps Script». Сотрите всё в редакторе и вставьте код второго скрипта — кнопка «Скопировать код скрипта настроек» ниже."),
        tr("«Сохранить», затем «Начать развёртывание → Новое развёртывание», тип «Веб-приложение»: «Запуск от имени: я», «У кого есть доступ: все». Разрешите доступ своему аккаунту («Дополнительные настройки → Перейти»)."),
        tr("Скопируйте «URL веб-приложения» (…/exec) — это и есть токен синхронизации настроек — и вставьте в поле ниже. Он отличается от адреса скрипта журнала."),
        tr("Введите этот же адрес на других устройствах и включите там синхронизацию настроек. Первое устройство отправит свои настройки, остальные их получат и попросят перезапуск."),
    )
    steps.forEachIndexed { i, s ->
        Row {
            Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
            Text(s, style = MaterialTheme.typography.bodyMedium)
        }
    }
    ActionButton(tr("Скопировать код скрипта настроек"), Icons.Filled.ContentCopy) {
        clipboard.setText(AnnotatedString(ru.r3xed.qsolog.data.SettingsSync.SCRIPT))
        vm.say(tr("Код скрипта настроек скопирован: вставьте его в «Расширения → Apps Script» новой таблицы"))
    }
    var url by remember { mutableStateOf(vm.settingsSyncUrl) }
    val bad = url.isNotBlank() && (!SheetSync.isScriptUrl(url) || url == vm.sheetUrl)
    OutlinedTextField(
        value = url,
        onValueChange = { url = it.trim(); vm.changeSettingsSyncUrl(url) },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        label = { Text(tr("Адрес скрипта настроек (…/exec)")) },
        placeholder = { Text("https://script.google.com/macros/s/…/exec", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = bad,
        supportingText = if (bad) { { Text(if (url == vm.sheetUrl) tr("Это адрес скрипта журнала: для настроек нужен второй скрипт в другой таблице") else tr("Нужен «URL веб-приложения» из развёртывания скрипта, а не ссылка на таблицу")) } } else null,
        trailingIcon = {
            IconButton(onClick = { clipboard.getText()?.text?.trim()?.let { url = it; vm.changeSettingsSyncUrl(it) } }) { Icon(Icons.Filled.ContentPaste, tr("Вставить из буфера")) }
        },
        shape = RoundedCornerShape(12.dp),
    )
    Button(
        onClick = vm::syncSettings,
        enabled = SheetSync.isScriptUrl(url) && !bad && !vm.settingsSyncing,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        if (vm.settingsSyncing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else Icon(Icons.Filled.Sync, null)
        Spacer(Modifier.width(8.dp))
        Text(if (vm.settingsSyncing) tr("Синхронизация…") else tr("Синхронизировать настройки"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
    if (vm.settingsSyncStatus.isNotBlank()) {
        Text(
            vm.settingsSyncStatus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = if (vm.settingsSyncOk == false) MaterialTheme.colorScheme.error else if (vm.settingsSyncOk == true) x.ok else x.muted,
        )
    }
    Note(tr("Настройки синхронизируются вместе с журналом (кнопка «Синхронизировать» и Ctrl+R) и при запуске программы. Если настройки менялись на двух устройствах, побеждает то, что позже записано в таблицу. Полученные настройки вступают в силу после перезапуска QSO-LOG."))
}


/**
 * CONTEST MODE: the switch (off at every start of the app) and, when on, what each contact sends (a serial number
 * or the same code).
 */
@Composable
private fun ContestModeSettings(vm: AppState) {
    val x = LocalExtra.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
            .background(if (vm.contestMode) MaterialTheme.colorScheme.primaryContainer else x.field)
            .toggleable(value = vm.contestMode, role = Role.Switch, onValueChange = vm::changeContestMode)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("CONTEST MODE", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = vm.contestMode, onCheckedChange = null)
    }
    if (vm.contestMode) {
        Text(tr("Передаю"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        // Two options in one row like the theme: a serial number or the same code every time.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to tr("Порядковый номер"), true to tr("Постоянный код")).forEach { (fixed, label) ->
                val on = vm.contestSentFixed == fixed
                Box(
                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                        .selectable(selected = on, role = Role.RadioButton) { vm.changeContestSentFixed(fixed) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        if (vm.contestSentFixed) {
            OutlinedTextField(
                value = vm.contestSentText,
                onValueChange = { v -> vm.changeContestSentText(v.uppercase().filter { !it.isWhitespace() }.take(12)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Передаваемый код")) },
                singleLine = true,
                isError = vm.contestSentText.isBlank(),
                supportingText = { Text(tr("Одинаковый в каждой связи: район, область, зона — MO69, EU, 16")) },
                textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrect = false),
                shape = RoundedCornerShape(12.dp),
            )
        } else {
            // Typed as text so the field may be empty for a moment; a valid number is taken at once.
            var text by remember { mutableStateOf(vm.contestSerial.toString()) }
            LaunchedEffect(vm.contestSerial) { if (text.toIntOrNull() != vm.contestSerial) text = vm.contestSerial.toString() }
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = v.filter { it.isDigit() }.take(5)
                    text.toIntOrNull()?.let(vm::changeContestSerial)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Следующий передаваемый номер")) },
                singleLine = true,
                isError = (text.toIntOrNull() ?: 0) < 1,
                supportingText = { Text(tr("Уйдёт как %s, дальше +1 с каждой связью", ContestMode.serial(text.toIntOrNull()?.coerceAtLeast(1) ?: vm.contestSerial))) },
                textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
            )
        }
    }
    ActionButton(tr("Справочник контестов"), null) { vm.openContests() }
    Note(tr("Там заводятся соревнования и мини-тесты: начало и конец, длительность тура и число туров."))
    SwitchRow(tr("Обмен QTH-локаторами (УКВ-соревнования)"), vm.contestGrids) { vm.changeContestGrids(it) }
    Note(tr("В карточке появятся «Мой локатор» и «Локатор корр.». Свой берётся из «Моей станции»; если работаете с другого места, впишите его в карточке — он останется для следующих связей. Локатор корреспондента подставляется из его прошлой связи (предыдущего тура), QRZ.ru его не меняет. В отчёте ЕРМАК / Cabrillo локаторы идут после контрольных номеров, расстояние считается от вашего локатора."))
    Note(tr("Режим соревнований: «Добавить QSO» открывает упрощённую карточку — позывной, контрольные номера и RST; время ставится при записи. Принятый номер может быть любым: 015, MO69, EU, 16. Enter переходит из позывного в принятый код и там записывает связь; PgUp и PgDn листают связи контеста, чтобы их поправить. Такие связи отмечены в журнале флажком. Режим выключается при каждом запуске программы."))
}

/**
 * CAT: which transceiver, how it is connected (a USB cable, Bluetooth, the network) and what the new QSO card takes
 * from it. The status line shows what the radio answers right now.
 */
@Composable
internal fun CatSettings(vm: AppState) {
    val x = LocalExtra.current
    val c = vm.catConfig
    val model = c.model
    @Composable
    fun <T> Choice(items: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (v, label) ->
                val on = v == selected
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                        .selectable(selected = on, role = Role.RadioButton) { onPick(v) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }

    SwitchRow(tr("Получать частоту и вид связи от трансивера (CAT)"), c.enabled, strong = true) { vm.changeCat(c.copy(enabled = it)) }
    if (c.enabled) {
        val st = vm.catStatus
        val ok = st is CatStatus.Connected && st.state != null && !st.silent
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(if (ok) x.ok else if (st is CatStatus.Failed || (st is CatStatus.Connected && st.silent)) MaterialTheme.colorScheme.error else x.muted))
            Spacer(Modifier.width(10.dp))
            Text(st.describe(), style = MaterialTheme.typography.bodyMedium, fontFamily = if (ok) Mono else null, modifier = Modifier.weight(1f))
        }
        ActionButton(tr("Переподключить"), Icons.Filled.Refresh, vm::restartCat)
    }

    if (c.enabled || vm.rigProfiles.list.isNotEmpty()) {
        Section(tr("Мои трансиверы"))
        val rigs = vm.rigProfiles
        rigs.list.chunked(2).forEach { row ->
            Choice(row.map { p -> p.id to if (p.id == rigs.active) RigProfiles.name(p.copy(values = mapOf("cat_rig" to c.rig))) else RigProfiles.name(p) }, rigs.active) { vm.switchRig(it) }
        }
        rigs.current?.let { p -> SettingField(tr("Название трансивера"), p.title, vm::renameRig) }
        ActionButton(tr("Добавить трансивер"), Icons.Filled.Add, vm::addRig)
        if (rigs.list.size > 1) ActionButton(tr("Убрать этот трансивер из списка"), Icons.Filled.Delete, vm::deleteRig)
        Note(
            if (rigs.list.isEmpty()) tr("Два трансивера, например КВ и УКВ? Добавьте второй и переключайтесь одной кнопкой. На связи всегда один.")
            else tr("Модель, порт, скорость, адрес, порт ключа и PTT у каждого свои. Переключает и пункт «Следующий трансивер» в меню."),
        )
    }

    Section(tr("Трансивер"))
    var rigMenu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { rigMenu = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
            Text(Rigs.title(model), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(expanded = rigMenu, onDismissRequest = { rigMenu = false }, modifier = Modifier.heightIn(max = 460.dp)) {
            // OmniRig is a Windows program.
            CatProtocol.entries.filter { !it.local || ru.r3xed.qsolog.IS_WINDOWS }.forEach { p ->
                Text(p.title, style = MaterialTheme.typography.labelMedium, color = x.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Rigs.ALL.filter { it.protocol == p }.forEach { m ->
                    DropdownMenuItem(text = { Text(Rigs.title(m), fontWeight = if (m.name == c.rig) FontWeight.Bold else null) }, onClick = {
                        rigMenu = false
                        val link = when {
                            m.protocol.network -> CatLinkType.NETWORK
                            m.protocol.local -> CatLinkType.SERIAL
                            c.link == CatLinkType.NETWORK && c.protocol.network -> CatLinkType.SERIAL
                            else -> c.link
                        }
                        vm.changeCat(c.copy(rig = m.name, civAddress = if (m.protocol == CatProtocol.ICOM) m.civ else c.civAddress, baud = m.baud, link = link,
                            port = if (m.protocol.network) m.protocol.defaultPort else c.port))
                    })
                }
            }
        }
    }
    Note(model.protocol.title)

    if (!c.protocol.network && !c.protocol.local) {
        Section(tr("Подключение"))
        Choice(listOf(CatLinkType.SERIAL to tr("COM-порт"), CatLinkType.NETWORK to tr("Сеть")), if (c.link == CatLinkType.NETWORK) c.link else CatLinkType.SERIAL) { l ->
            // An Icom on the network: its own protocol on port 50001.
            vm.changeCat(c.copy(link = l, port = if (l == CatLinkType.NETWORK && c.protocol == CatProtocol.ICOM && c.icomLan && c.port == 4532) CatConfig.ICOM_LAN_PORT else c.port))
        }
    }
    when {
        c.protocol == CatProtocol.OMNIRIG -> {
            Choice(listOf(1 to "Rig 1", 2 to "Rig 2"), c.omniRig) { vm.changeCat(c.copy(omniRig = it)) }
            Note(tr("OmniRig держит трансивер сам, QSO-LOG спрашивает у него частоту, вид и передачу и перестраивает трансивер через него — вместе с другими программами, работающими через OmniRig (MixW, JTDX, N1MM, HDSDR). Установите OmniRig (dxatlas.com/omnirig), выберите в нём трансивер и COM-порт для Rig 1 или Rig 2 и тот же номер здесь."))
            Note(tr("Если панорама SDR по TCI отстаёт от ручки трансивера, уменьшите в настройках самого OmniRig «Poll int., ms» (обычно 500) до 100–200: чаще, чем OmniRig спрашивает трансивер, частоту не узнать."))
        }
        c.protocol == CatProtocol.ICOM && c.link == CatLinkType.NETWORK -> {
            Choice(listOf(true to tr("Сеть Icom (LAN, Wi-Fi)"), false to tr("TCP-адаптер")), c.icomLan) { lan ->
                vm.changeCat(c.copy(icomLan = lan, port = if (lan) CatConfig.ICOM_LAN_PORT else if (c.port == CatConfig.ICOM_LAN_PORT) 4532 else c.port))
            }
            SettingField(tr("Адрес трансивера (IP или имя)"), c.host, { vm.changeCat(c.copy(host = it.trim())) }, mono = true)
            SettingField(tr("Порт"), c.port.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeCat(c.copy(port = it)) } }, mono = true)
            if (c.icomLan) {
                SettingField(tr("Имя пользователя (Network User)"), c.lanUser, { vm.changeCat(c.copy(lanUser = it.trim())) }, mono = true)
                SecretField(tr("Пароль пользователя"), c.lanPassword) { vm.changeCat(c.copy(lanPassword = it)) }
                if (c.rig == "Xiegu X6200" || c.rig == "Xiegu X6100") Note(tr("Xiegu X6200 / X6100: в меню трансивера SYSTEM → WFSERVER нажмите START и дождитесь синего значка WF на главном экране. Имя и пароль здесь — те же, что на экране WFSERVER (USER NAME и PASSWORD, заводские user и 123), порт — CTRL PORT (50001)."))
                Note(tr("Как в RS-BA1, wfview и SDR-Control: программа входит в трансивер по его сетевому протоколу (UDP, порты 50001–50003). В меню трансивера: Network → Network Control — ON; Network User1 — имя и пароль (права Administrator); Control Port — 50001. Адрес трансивера — в его меню (Network → IP Address), в том числе когда компьютер подключён к точке доступа самого трансивера."))
                Note(tr("Одновременно трансивер обслуживает одну программу: закройте RS-BA1, wfview или SDR-Control. Если подключение оборвалось, трансивер держит его ещё около минуты."))
            } else {
                Note(tr("Трансивер за сетевым CAT-адаптером или сервером последовательного порта (ser2net, ESP32, Wi-Fi-адаптер): программа шлёт команды CI-V прямо в TCP-соединение."))
            }
        }
        c.protocol.network || c.link == CatLinkType.NETWORK -> {
            SettingField(tr("Адрес (IP или имя)"), c.host, { vm.changeCat(c.copy(host = it.trim())) }, mono = true)
            SettingField(tr("Порт"), c.port.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeCat(c.copy(port = it)) } }, mono = true)
            Note(
                if (c.protocol == CatProtocol.TCI) tr("TCI (Transceiver Control Interface) — сеть WebSocket программы SDR: ExpertSDR2/3 (SunSDR, MB1), Thetis, SparkSDR. Включите в ней сервер TCI (ExpertSDR: Options → TCI → Enable, порт 40001) и укажите здесь адрес компьютера с программой SDR. QSO-LOG берёт частоту, вид, передачу и S-метр, перестраивает SDR, передаёт телеграф (в настройках CW — «TCI») и показывает споты DX-кластера на панораме: щелчок по споту на панораме открывает карточку этой станции.")
                else if (c.protocol == CatProtocol.COMMANDER) tr("DXLab Commander держит трансивер сам, QSO-LOG спрашивает у него частоту, вид и передачу и перестраивает трансивер через него — вместе с DXKeeper, WinWarbler и другими программами DXLab. В Commander: Configuration → Radio → Net Serv — порт 52002 (база 52000 + 2). На этом же компьютере адрес 127.0.0.1.")
                else if (c.protocol == CatProtocol.RIGCTLD) tr("Hamlib rigctld на этом компьютере (127.0.0.1, порт 4532) или на Raspberry Pi рядом с трансивером, или программы с таким же сервером: wfview (4533), SDR++, flrig. Так QSO-LOG работает с трансивером одновременно с WSJT-X, если обе программы подключены к одному rigctld.")
                else tr("Трансивер за сетевым CAT-адаптером или сервером последовательного порта (ser2net, ESP32, Wi-Fi-адаптер): программа шлёт команды выбранного трансивера прямо в TCP-соединение.")
            )
        }
        else -> {
            var tick by remember { mutableStateOf(0) }
            val devices = remember(tick) { vm.catPorts() }
            DeviceList(devices, c.device, tr("COM-портов не видно. Подключите трансивер кабелем USB или интерфейсом CAT/CI-V (для некоторых нужен драйвер: Silicon Labs CP210x, FTDI, CH340) и нажмите «Обновить список».")) { vm.changeCat(c.copy(device = it)) }
            ActionButton(tr("Обновить список"), Icons.Filled.Refresh) { tick++ }
        }
    }
    if (c.serial) {
        Section(tr("Скорость порта, бод"))
        Rigs.BAUDS.chunked(4).forEach { row -> Choice(row.map { it to it.toString() }, c.baud) { vm.changeCat(c.copy(baud = it)) } }
        Note(tr("Как в меню трансивера (у ICOM: «CI-V USB Baud Rate» или «CI-V Baud Rate»). Если там «Auto» — подойдёт любая."))
        if (c.protocol != CatProtocol.ICOM) Note(tr("Если трансивер молчит, программа сама переберёт скорости и запомнит ту, на которой он ответил."))
        SwitchRow(tr("Держать линию RTS включённой"), c.rtsOn) { vm.changeCat(c.copy(rts = it)) }
        Note(tr("Kenwood TS-590S/SG, TS-890S, TS-990S отвечают, только пока включена линия RTS (аппаратное управление потоком RTS/CTS) — для них включено само. Другим трансиверам RTS может включить передачу или телеграф (меню «USB SEND», «USB Keying»): держите выключенной."))
    }
    if (c.protocol == CatProtocol.ICOM) {
        var text by remember(c.civAddress) { mutableStateOf("%02X".format(c.civAddress)) }
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v.uppercase().filter { it in "0123456789ABCDEF" }.take(2)
                // Both digits first: saved after one, "4" became 04 and 40 could not be typed.
                text.takeIf { it.length == 2 }?.toIntOrNull(16)?.takeIf { it in 1..0xDF }?.let { if (it != c.civAddress) vm.changeCat(c.copy(civAddress = it)) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(tr("Адрес CI-V (hex)")) },
            singleLine = true,
            supportingText = {
                Text(
                    if (c.civProbe) tr("Заводской для %s — %sh. Если трансивер не ответит, программа сама переберёт заводские адреса.", Rigs.title(model), "%02X".format(model.civ))
                    else tr("Заводской для %s — %sh. Введён свой адрес: другие программа не перебирает.", Rigs.title(model), "%02X".format(model.civ)),
                )
            },
            textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 22.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrect = false, keyboardType = KeyboardType.Ascii),
            shape = RoundedCornerShape(12.dp),
        )
    }

    Section(tr("Что брать в новую карточку QSO"))
    SwitchRow(tr("Частоту и диапазон"), c.followFreq) { vm.changeCat(c.copy(followFreq = it)) }
    SwitchRow(tr("Вид связи"), c.followMode) { vm.changeCat(c.copy(followMode = it)) }
    SwitchRow(tr("S-метр — в RST отправленный"), c.sMeterToRst) { vm.changeCat(c.copy(sMeterToRst = it)) }
    SwitchRow(tr("Кнопки диапазона и вида в карточке перестраивают трансивер"), c.control) { vm.changeCat(c.copy(control = it)) }
    Section(tr("Пульт трансивера"))
    SwitchRow(tr("Стрелочный S-метр"), vm.analogMeter) { vm.toggleAnalogMeter() }
    Note(tr("Вместо полоски — шкала со стрелкой, как на передней панели трансивера: S1–S9 и +20…+60 дБ на приёме, мощность на передаче. То же — в меню «Вид»."))
    SwitchRow(tr("Отдельное окно: карточка QSO"), vm.separateCard) { vm.toggleSeparateCard() }
    SwitchRow(tr("Отдельное окно: DX-кластер"), vm.separateDx) { vm.toggleSeparateDx() }
    Note(tr("Карточку QSO и DX-кластер можно открывать в своих окнах — по отдельности: например, только кластер на втором мониторе, а карточка на месте. Журнал остаётся в главном окне. У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в этом окне, либо «Вид → Масштаб окон». В кластере кнопка «По трансиверу» показывает споты диапазона и вида, на котором стоит трансивер (CAT)."))

    TransverterSettings(c, vm::changeCat)

    if (c.protocol != CatProtocol.TCI) {
        Section(tr("SDR-панорама по TCI"))
        SwitchRow(tr("Синхронизировать перестройку с SDR (TCI)"), c.sdrSync) { vm.changeCat(c.copy(sdrSync = it)) }
        if (c.sdrSync) {
            val st = vm.sdrStatus
            Text(
                if (!c.enabled) tr("Включите CAT трансивера выше") else st.describe(), style = MaterialTheme.typography.bodyMedium, fontFamily = Mono,
                color = if (st is CatStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            SettingField(tr("Адрес SDR-программы"), c.sdrHost, { v -> vm.changeCat(c.copy(sdrHost = v.trim())) }, mono = true)
            SettingField(tr("Порт TCI"), c.sdrPort.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeCat(c.copy(sdrPort = it)) } }, mono = true)
        }
        Note(tr("Для SDR-приёмника, который показывает панораму рядом с трансивером (SDRoxide с RSP1A, ExpertSDR, Thetis). Трансивер подключён к QSO-LOG выше (COM-порт), SDR-программа — по TCI, и QSO-LOG сам держит их на одной частоте и виде связи в обе стороны: крутите ручку трансивера — следует SDR, щёлкаете по водопаду SDR — перестраивается трансивер. Пульт QSO-LOG и программы через rigctld перестраивают оба. Второе радио в SDR-программе и rigctlsync не нужны. При подключении SDR встаёт на частоту трансивера."))
    }

    Section(tr("Для JTDX, WSJT-X и других программ"))
    SwitchRow(tr("Делиться трансивером: сервер Hamlib rigctld"), c.serve) { vm.changeCat(c.copy(serve = it)) }
    if (c.serve) {
        val st = vm.rigServerStatus
        Text(
            st.describe(), style = MaterialTheme.typography.bodyMedium, fontFamily = Mono,
            color = if (st is ru.r3xed.qsolog.cat.RigServerStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        SettingField(tr("Порт сервера"), c.servePort.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeCat(c.copy(servePort = it)) } }, mono = true)
        SwitchRow(tr("Пускать программы с других компьютеров сети"), c.serveLan) { vm.changeCat(c.copy(serveLan = it)) }
        if (c.serveLan) {
            val ips = remember(vm.rigServerStatus) { ru.r3xed.qsolog.digi.localAddresses() }
            if (ips.isNotEmpty()) Note(tr("Адрес для других компьютеров: %s, порт %s", ips.joinToString(", "), c.servePort))
        }
    }
    Note(tr("Порт трансивера держит QSO-LOG, а JTDX, WSJT-X, MSHV, GridTracker подключаются к нему как к Hamlib rigctld — выключать CAT в журнале не нужно. В JTDX: Settings → Radio → Rig «Hamlib NET rigctl», Network Server 127.0.0.1:%s, PTT Method «CAT», Split Operation «None» или «Fake It». Программа ставит частоту и вид, включает передачу, а QSO-LOG по-прежнему показывает частоту, пульт и шкалы.", c.servePort))
    Note(tr("Пока открыта новая карточка, частота, диапазон и вид связи меняются вслед за трансивером, а с включённым S-метром — и цифра S в отправленном RST (59 → 57). Поле, исправленное вручную, трансивер в этой карточке больше не трогает. Сохранённые связи не меняются. Цифровые виды трансивер не различает: в режиме DATA (USB-D) остаётся FT8, FT4 или другой цифровой вид из карточки."))

    Section(tr("Поддерживаемые трансиверы"))
    Note(tr("ICOM (протокол CI-V): IC-705, IC-7300, IC-7610, IC-9700, IC-905, IC-7100, IC-7851, IC-7800, IC-7700, IC-7600, IC-7410, IC-7200, IC-9100, IC-7000, IC-756PRO, IC-746PRO, IC-910H, IC-718, IC-706MKIIG, IC-703, IC-R8600 и другие с CI-V — адрес можно задать вручную. Совместимые с CI-V: Xiegu X6100, X6200, G90, X5105, X108G."))
    Note(tr("Другие стандарты: Kenwood (TS-590, TS-890, TS-990, TS-480, TS-2000), Elecraft (K3, K4, KX2, KX3), FlexRadio через SmartSDR CAT, Yaesu с новым CAT (FT-991, FT-891, FT-710, FTDX10, FTDX101, FTDX3000, FT-950, FT-450) и со старым (FT-817, FT-818, FT-857, FT-897), а также любой трансивер через Hamlib rigctld или DXLab Commander по сети."))
    Note(tr("Как это сделано: как в N1MM, Log4OM, WSJT-X и FT8CN — программа несколько раз в секунду спрашивает у трансивера частоту, вид связи и S-метр, а частоту, диапазон и вид меняет по вашей команде с пульта (нажмите на строку TRX в карточке) или кнопками карточки. В эфир она сама ничего не передаёт: линии DTR и RTS USB-порта держит выключенными, чтобы трансивер не перешёл на передачу (RTS включает только тем трансиверам, которым она нужна для обмена). Подключение: кабель USB от трансивера (у ICOM с USB-разъёмом — напрямую, у остальных — кабель CI-V/CAT с адаптером CP210x, FTDI, CH340 или PL2303) или сеть. COM-порт одновременно может открыть только одна программа: если трансивером уже управляет WSJT-X или другой логгер, подключайтесь через rigctld."))
}

/**
 * Contacts from WSJT-X, JTDX, MSHV: the UDP port they send to, and how to set them up. Each contact logged there
 * appears in the log by itself.
 */
@Composable
private fun DigiSettings(vm: AppState) {
    val x = LocalExtra.current
    val c = vm.digiConfig
    SwitchRow(tr("Принимать связи из WSJT-X, JTDX, MSHV"), c.enabled, strong = true) { vm.changeDigi(c.copy(enabled = it)) }
    if (c.enabled) {
        val st = vm.digiStatus
        val ok = st is DigiStatus.Listening
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(if (ok) x.ok else if (st is DigiStatus.Failed) MaterialTheme.colorScheme.error else x.muted))
            Spacer(Modifier.width(10.dp))
            Text(st.describe(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
    SwitchRow(tr("Открывать карточку QSO при выборе корреспондента"), c.openCard) { vm.changeDigi(c.copy(openCard = it)) }
    if (c.openCard) Note(tr("Двойной щелчок по позывному в WSJT-X или JTDX сразу открывает карточку нового QSO: QTH, карта, расстояние, «уже работали». Когда в WSJT-X нажимают OK в окне «Log QSO», карточка заполняется и сохраняется; если связь не записали и позывной в WSJT-X стёрли, карточка закрывается. Карточку, которую вы заполняете сами, программа не трогает."))
    SettingField(tr("Порт UDP"), c.port.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeDigi(c.copy(port = it)) } }, mono = true)
    SettingField(tr("Групповой адрес (multicast), если нужен"), c.group, { vm.changeDigi(c.copy(group = it.trim())) }, mono = true)
    Note(tr("В WSJT-X: Settings → Reporting → UDP Server — адрес 127.0.0.1, порт %s. Связь попадает в журнал, когда вы нажимаете OK в окне «Log QSO». В JTDX и MSHV — те же поля в их настройках (Reporting / UDP).", c.port))
    Note(tr("Если UDP-порт уже слушает другая программа (JTAlert, GridTracker), укажите в WSJT-X групповой адрес, например 224.0.0.1, и тот же адрес здесь — тогда связи получат все программы."))
    val ips = remember { localAddresses() }
    if (ips.isNotEmpty()) Note(tr("WSJT-X на другом компьютере: укажите в нём адрес этого компьютера — %s.", ips.joinToString(", ")))
}

/** Contacts from fldigi: nothing to set up in it, its XML-RPC server is always on. */
@Composable
internal fun FldigiSettings(vm: AppState) {
    val x = LocalExtra.current
    val c = vm.fldigiConfig
    SwitchRow(tr("Принимать связи из fldigi"), c.enabled, strong = true) { vm.changeFldigi(c.copy(enabled = it)) }
    if (c.enabled) {
        val st = vm.fldigiStatus
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(if (st is DigiStatus.Listening) x.ok else if (st is DigiStatus.Failed) MaterialTheme.colorScheme.error else x.muted))
            Spacer(Modifier.width(10.dp))
            Text(st.describe(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
    SwitchRow(tr("Открывать карточку QSO по позывному из fldigi"), c.openCard) { vm.changeFldigi(c.copy(openCard = it)) }
    SettingField(tr("Адрес (IP или имя)"), c.host, { vm.changeFldigi(c.copy(host = it.trim())) }, mono = true)
    SettingField(tr("Порт"), c.port.toString(), { v -> v.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { vm.changeFldigi(c.copy(port = it)) } }, mono = true)
    Note(tr("В fldigi ничего настраивать не нужно: на этом компьютере адрес 127.0.0.1, порт 7362. Связь попадает в журнал, как только вы записали её в fldigi. Связи, записанные раньше, загрузите из его файла ADIF."))
    Note(tr("Трансивер на двоих: включите в разделе CAT «Делиться трансивером», а в fldigi выберите Hamlib, модель NET rigctl, адрес 127.0.0.1:%s.", vm.catConfig.servePort))
}

@Composable
internal fun SwitchRow(text: String, on: Boolean, strong: Boolean = false, onChange: (Boolean) -> Unit) {
    val x = LocalExtra.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (strong && on) MaterialTheme.colorScheme.primaryContainer else x.field)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = if (strong) FontWeight.Bold else null, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
internal fun DeviceList(devices: List<ru.r3xed.qsolog.CatDevice>, chosen: String, empty: String, onPick: (String) -> Unit) {
    val x = LocalExtra.current
    if (devices.isEmpty()) {
        Note(empty)
        return
    }
    // Nothing chosen yet: the first device is the one the app opens.
    val current = devices.firstOrNull { it.key == chosen }?.key ?: devices.first().key
    devices.forEach { d ->
        val on = d.key == current
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (on) MaterialTheme.colorScheme.primaryContainer else x.field)
                .selectable(selected = on, role = Role.RadioButton) { onPick(d.key) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = on, onClick = null)
            Spacer(Modifier.width(10.dp))
            Text(d.title, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * "Трансвертеры": the radio's IF range and the real band it is on the air (28–30 MHz → 432 MHz). The log, the scale
 * and the cluster see the real frequency; tuning from the log goes to the radio as its IF.
 */
@Composable
internal fun TransverterSettings(c: ru.r3xed.qsolog.cat.CatConfig, change: (ru.r3xed.qsolog.cat.CatConfig) -> Unit) {
    Section(tr("Трансвертеры"))
    fun mhz(hz: Long) = ru.r3xed.qsolog.cat.CatFormat.mhz(hz)
    fun hz(s: String): Long? = s.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0 && it < 300_000 }?.let { Math.round(it * 1_000_000) }
    c.transverters.forEachIndexed { i, t ->
        fun upd(n: ru.r3xed.qsolog.cat.Transverter) = change(c.copy(transverters = c.transverters.toMutableList().also { it[i] = n }))
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, LocalExtra.current.line, RoundedCornerShape(12.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SwitchRow(tr("%s–%s МГц → %s МГц", mhz(t.rigFromHz), mhz(t.rigToHz), mhz(t.realFromHz)), t.enabled) { upd(t.copy(enabled = it)) }
                }
                IconButton(onClick = { change(c.copy(transverters = c.transverters.filterIndexed { j, _ -> j != i })) }) { Icon(androidx.compose.material.icons.Icons.Filled.Delete, tr("Убрать")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrvField(tr("Трансивер от, МГц"), mhz(t.rigFromHz), Modifier.weight(1f)) { v -> hz(v)?.let { f -> upd(t.copy(rigFromHz = f, rigToHz = maxOf(t.rigToHz, f + 1))) } }
                TrvField(tr("до, МГц"), mhz(t.rigToHz), Modifier.weight(1f)) { v -> hz(v)?.takeIf { it > t.rigFromHz }?.let { upd(t.copy(rigToHz = it)) } }
                TrvField(tr("В эфире от, МГц"), mhz(t.realFromHz), Modifier.weight(1f)) { v -> hz(v)?.let { upd(t.copy(loHz = it - t.rigFromHz)) } }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            ru.r3xed.qsolog.cat.Transverter(true, 28_000_000, 30_000_000, 404_000_000),
            ru.r3xed.qsolog.cat.Transverter(true, 144_000_000, 146_000_000, 1_152_000_000),
            ru.r3xed.qsolog.cat.Transverter(true, 28_000_000, 30_000_000, 116_000_000),
        ).forEach { t ->
            androidx.compose.material3.OutlinedButton(onClick = { change(c.copy(transverters = c.transverters + t)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
                Text("+ ${mhz(t.rigFromHz).substringBefore('.')} → ${mhz(t.realFromHz).substringBefore('.')}", maxLines = 1)
            }
        }
    }
    Note(tr("Трансивер работает на ПЧ трансвертера (например, 28 МГц), а в журнал, на шкалу и в кластер идёт частота в эфире: 28,150 → 432,150 МГц, диапазон 70cm. Частота из журнала или со спота уходит на трансивер пересчитанной обратно. Укажите, какой участок трансивера и с какой частоты эфира начинается: 28–30 МГц → 432 МГц, 144–146 МГц → 1296 МГц. Выключите трансвертер переключателем, когда работаете на ПЧ-диапазоне напрямую. Если частоту читает и WSJT-X через сервер rigctld QSO-LOG, сдвиг трансвертера в WSJT-X не задавайте: он уже учтён."))
}

@Composable
private fun TrvField(label: String, value: String, modifier: Modifier, onDone: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(10) },
        modifier = modifier.then(Modifier.onFocusChanged { f -> if (!f.isFocused && text != value) onDone(text) }),
        label = { Text(label, maxLines = 1) }, singleLine = true,
        textStyle = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone(text) }),
        shape = RoundedCornerShape(12.dp),
    )
}
