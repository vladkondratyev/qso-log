package ru.r3xed.qsolog.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.SettingsIndex
import ru.r3xed.qsolog.cat.CatStatus
import ru.r3xed.qsolog.data.ActivationProgram
import ru.r3xed.qsolog.data.BackupPeriod
import ru.r3xed.qsolog.tr

/** The radio does not answer or the link failed: the CAT block and its page get the red dot. */
internal fun catAlert(vm: AppViewModel): Boolean = vm.catConfig.enabled &&
    vm.catStatus.let { it is CatStatus.Failed || (it is CatStatus.Connected && it.silent) }

/** A callbook login was refused: the sources block and its page get the red dot. */
internal fun sourcesAlert(vm: AppViewModel): Boolean = vm.qrzOk == false || vm.qrzSiteOk == false || vm.qrzComOk == false

/** "Поиск по настройкам" at the top of the settings: the matching blocks, a tap opens one. */
@Composable
internal fun SettingsSearch(vm: AppViewModel) {
    val x = LocalExtra.current
    OutlinedTextField(
        value = vm.settingsQuery, onValueChange = { vm.settingsQuery = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(tr("Поиск по настройкам: масштаб, CAT, LoTW…")) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = if (vm.settingsQuery.isNotEmpty()) { { IconButton(onClick = { vm.settingsQuery = "" }) { Icon(Icons.Filled.Close, tr("Очистить")) } } } else null,
        singleLine = true, shape = RoundedCornerShape(14.dp),
    )
    if (vm.settingsQuery.isNotBlank()) {
        val hits = SettingsIndex.search(vm.settingsQuery)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).background(x.field)) {
            if (hits.isEmpty()) Text(tr("Ничего не найдено"), color = x.muted, modifier = Modifier.padding(14.dp))
            hits.forEach { e ->
                Column(Modifier.fillMaxWidth().clickable { vm.openSettingsBlock(e) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(tr(e.block), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        when (e.page) {
                            ru.r3xed.qsolog.SettingsPage.MAIN -> tr("Настройки")
                            ru.r3xed.qsolog.SettingsPage.HARDWARE -> tr("Оборудование и программы")
                            ru.r3xed.qsolog.SettingsPage.SOURCES -> tr("Справочники и онлайн-журналы")
                        },
                        style = MaterialTheme.typography.bodyMedium, color = x.muted,
                    )
                }
            }
        }
    }
}

/** A row of options, the chosen one filled (as the theme and the scale). */
@Composable
internal fun <T> OptionRow(options: List<T>, chosen: T, label: (T) -> String, onPick: (T) -> Unit) {
    val x = LocalExtra.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o == chosen
            Box(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else x.field)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** "Автокопия журнала": the period, the last copy, "Сделать копию сейчас". */
@Composable
internal fun BackupSettings(vm: AppViewModel) {
    Section(tr("Автокопия журнала"))
    OptionRow(BackupPeriod.entries, vm.backupPeriod, { it.title }, vm::changeBackupPeriod)
    ActionButton(tr("Сделать копию сейчас"), Icons.Filled.Backup) { vm.backupNow() }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::pickBackupFolder) }
    var restore by remember { mutableStateOf(false) }
    ActionButton(tr("Восстановить из копии…"), null) { restore = true }
    if (restore) RestoreDialog(vm) { restore = false }
    val folderTitle = tr("Папка для копий")
    ActionButton(if (vm.backupExtra.isBlank()) tr("Ещё и в свою папку…") else folderTitle + ": " + vm.backupExtraName, null) {
        runCatching { pick.launch(null) }
    }
    if (vm.backupExtra.isNotBlank()) ActionButton(tr("Не копировать в эту папку"), null) { vm.pickBackupFolder(null) }
    val late = ru.r3xed.qsolog.data.Backups.overdue(vm.backupPeriod, vm.backupLast)
    if (vm.backupProblem.isNotBlank() || late) Text(
        vm.backupProblem.ifBlank { tr("Копии журнала давно не было.") }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error,
    )
    val last = vm.backupLast.takeIf { it > 0 }?.let { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(it)) }
    Note(
        (last?.let { tr("Последняя копия: %s.", it) + " " } ?: "") +
            tr("Весь журнал в ADIF (UTF-8) сохраняется при запуске программы, если прошлая копия старше выбранного срока. Хранятся последние %s копий в папке телефона Android/data/ru.r3xed.qsolog/files/backups — их видно при подключении к компьютеру и в «Файлах». Своя папка — флешка или папка облака: туда уходит ещё одна копия.", ru.r3xed.qsolog.data.Backups.KEEP),
    )
}

/** The copies by date; the chosen one gives back the contacts the log has lost. */
@Composable
private fun RestoreDialog(vm: AppViewModel, onClose: () -> Unit) {
    val files = remember { vm.backupFiles() }
    var chosen by remember { mutableStateOf(files.firstOrNull()) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Восстановить из копии")) },
        text = {
            androidx.compose.foundation.layout.Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Note(if (files.isEmpty()) tr("Копий пока нет.") else tr("Вернутся связи, которых сейчас нет в журнале. Те, что есть, останутся как были."))
                files.forEach { f ->
                    Row(Modifier.fillMaxWidth().selectable(f == chosen, role = Role.RadioButton) { chosen = f }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(f == chosen, null)
                        Text(ru.r3xed.qsolog.data.Backups.shownName(f.name) + " · " + tr("%s КБ", (f.length() + 1023) / 1024), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.Button(onClick = { chosen?.let(vm::restoreBackup); onClose() }, enabled = chosen != null) { Text(tr("Восстановить")) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text(tr("Отмена")) } },
    )
}

/** "Выезд и активация": POTA, WWFF, SOTA, IOTA, RDA — the program, the reference, start and end. */
@Composable
internal fun ActivationSettings(vm: AppViewModel) {
    val a = vm.activation
    if (a != null) {
        Text(tr("Идёт активация %s · связей: %s", a.title, vm.activationCount), style = MaterialTheme.typography.titleSmall, color = LocalExtra.current.ok)
        ActionButton(tr("Завершить и выгрузить ADIF"), Icons.Filled.Flag) { vm.stopActivation(export = true) }
        ActionButton(tr("Завершить без выгрузки"), null) { vm.stopActivation(export = false) }
        Note(tr("Каждая новая связь получает поля MY_SIG, MY_SIG_INFO и поле своей программы (MY_POTA_REF, MY_WWFF_REF, MY_SOTA_REF, MY_IOTA, MY_CNTY). Над журналом — строка активации со счётчиком."))
        return
    }
    var program by remember { mutableStateOf(ActivationProgram.POTA) }
    var ref by remember { mutableStateOf("") }
    var sig by remember { mutableStateOf("") }
    OptionRow(ActivationProgram.entries.take(3), program, { it.title }) { program = it }
    OptionRow(ActivationProgram.entries.drop(3), program, { if (it == ActivationProgram.OTHER) tr("Другое") else it.title }) { program = it }
    if (program == ActivationProgram.OTHER) SettingField(tr("Программа (MY_SIG), например RAFA"), sig, { sig = it.uppercase() }, mono = true, caps = true)
    SettingField(
        when (program) {
            ActivationProgram.POTA -> tr("Парк, например RU-0001")
            ActivationProgram.WWFF -> tr("Территория, например RFF-0001")
            ActivationProgram.SOTA -> tr("Вершина, например R3/KG-001")
            ActivationProgram.IOTA -> tr("Остров, например EU-133")
            ActivationProgram.RDA -> tr("Район RDA, например KG-15")
            ActivationProgram.OTHER -> tr("Референс")
        },
        ref, { ref = it.uppercase() }, mono = true, caps = true,
    )
    ActionButton(tr("Начать активацию"), Icons.Filled.Flag) { if (ref.isNotBlank()) vm.startActivation(program, ref, sig) }
    Note(tr("Выезд с активацией парка, вершины, острова или района: новые связи получают ваш референс, над журналом видно число связей, а «Завершить» выгружает связи активации в ADIF для загрузки на сайт программы."))
}

/** Which bands and modes to tell about (nothing chosen — all) and the quiet hours. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DxAlertLimits(c: ru.r3xed.qsolog.data.DxAlertConfig, bands: Collection<String>, change: (ru.r3xed.qsolog.data.DxAlertConfig) -> Unit) {
    @Composable
    fun chips(title: String, all: List<String>, on: Set<String>, name: (String) -> String, set: (Set<String>) -> Unit) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PickChip(tr("Все"), on.isEmpty()) { set(emptySet()) }
            all.forEach { v -> PickChip(name(v), v in on) { set(if (v in on) on - v else on + v) } }
        }
    }
    chips(tr("Диапазоны"), ru.r3xed.qsolog.data.BANDS.filter { it in bands || it in c.bands }, c.bands, { it }) { change(c.copy(bands = it)) }
    chips(tr("Виды связи"), ru.r3xed.qsolog.data.DxAlerts.MODE_GROUPS, c.modes, { if (it == "DIGI") tr("Цифровые") else it }) { change(c.copy(modes = it)) }
    SwitchRow(tr("Тихие часы"), c.night) { change(c.copy(night = it)) }
    if (c.night) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateTimeField(tr("С"), c.nightFrom, { change(c.copy(nightFrom = it)) }, Modifier.weight(1f), date = false)
            DateTimeField(tr("До"), c.nightTo, { change(c.copy(nightTo = it)) }, Modifier.weight(1f), date = false)
        }
        Note(tr("Время — ваше местное, не UTC. В тихие часы уведомлений нет, споты в кластере видны как обычно."))
    }
}

/** DX cluster notifications: the rules, the watch list and keeping the connection in the background. */
@Composable
internal fun DxAlertSettings(vm: AppViewModel) {
    val c = vm.dxAlerts
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.changeDxAlerts(c.copy(enabled = true)) }
    Section(tr("Уведомления о спотах"))
    SwitchRow(tr("Уведомлять о спотах"), c.enabled) { on ->
        if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        else vm.changeDxAlerts(c.copy(enabled = on))
    }
    if (c.enabled) {
        SwitchRow(tr("Новая страна"), c.newCountry) { vm.changeDxAlerts(c.copy(newCountry = it)) }
        SwitchRow(tr("Новая область России"), c.newRegion) { vm.changeDxAlerts(c.copy(newRegion = it)) }
        SwitchRow(tr("Новый диапазон для страны"), c.newBand) { vm.changeDxAlerts(c.copy(newBand = it)) }
        var watch by remember { mutableStateOf(c.watch.joinToString(" ")) }
        SettingField(tr("Список ожидания: позывные через пробел, * — любые буквы"), watch, { watch = it.uppercase(); vm.changeDxAlerts(c.copy(watch = ru.r3xed.qsolog.data.DxAlerts.parseWatch(it))) }, mono = true, caps = true)
        DxAlertLimits(c, vm.enabledBands, vm::changeDxAlerts)
        SwitchRow(tr("Держать кластер в фоне"), c.background) { vm.changeDxAlerts(c.copy(background = it)) }
        Note(tr("В фоне соединение с кластером не рвётся, а в шторке висит значок «DX-кластер на связи»; батарея расходуется чуть быстрее. Без этого уведомления приходят, пока QSO-LOG открыт. Один и тот же позывной на диапазоне — не чаще раза в 30 минут."))
    }
}

@Composable
internal fun SwitchRow(text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LocalExtra.current.field)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = on, onCheckedChange = null)
    }
}
