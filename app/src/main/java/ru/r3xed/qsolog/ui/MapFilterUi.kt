package ru.r3xed.qsolog.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ru.r3xed.qsolog.DATE_FMT
import ru.r3xed.qsolog.data.MapFilter
import ru.r3xed.qsolog.data.MapPeriod
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.QsoPick
import ru.r3xed.qsolog.menu.MapChips
import ru.r3xed.qsolog.tr

/**
 * "Связи" over the QSO map: a tap shows or hides the log's callsigns, the arrow at its end opens their filter.
 * The same file is used by the phone and the desktop.
 */
@Composable
fun MapContactsChip(filter: MapFilter, shown: Int, log: List<Qso>, onChange: (MapFilter) -> Unit) {
    var open by remember { mutableStateOf(false) }
    FilterChip(
        selected = filter.on, onClick = { onChange(filter.copy(on = !filter.on)) },
        label = { Text(listOfNotNull(tr("Связи"), filter.describe().ifEmpty { null }, "$shown".takeIf { filter.on }).joinToString(" · "), maxLines = 1) },
        trailingIcon = {
            Icon(Icons.Filled.ArrowDropDown, tr("Фильтр связей на карте"), Modifier.size(28.dp).clickable(role = Role.Button) { open = true })
        },
    )
    if (open) MapFilterDialog(filter, log, onChange = onChange) { open = false }
}

/** The icon in the map's header: which buttons are over the map, and their order. */
@Composable
fun MapChipsButton(ids: List<String>, onChange: (List<String>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Filled.Tune, tr("Кнопки карты")) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(tr("Кнопки карты")) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                ids.forEachIndexed { i, id ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(MapChips.title(id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        IconButton(onClick = { onChange(MapChips.move(ids, id, -1)) }, enabled = i > 0) { Icon(Icons.Filled.ArrowUpward, tr("Выше")) }
                        IconButton(onClick = { onChange(MapChips.move(ids, id, 1)) }, enabled = i < ids.lastIndex) { Icon(Icons.Filled.ArrowDownward, tr("Ниже")) }
                        IconButton(onClick = { onChange(ids - id) }) { Icon(Icons.Filled.RemoveCircleOutline, tr("Убрать")) }
                    }
                }
                val out = MapChips.ALL - ids.toSet()
                if (out.isNotEmpty()) Text(tr("Убраны"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                out.forEach { id ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(MapChips.title(id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = LocalExtra.current.muted)
                        IconButton(onClick = { onChange(ids + id) }) { Icon(Icons.Filled.Add, tr("Добавить")) }
                    }
                }
                Text(
                    tr("Убранный слой на карте выключается. Без кнопки «Связи» видны все связи журнала."),
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted,
                )
            }
        },
        confirmButton = { Button(onClick = { open = false }) { Text(tr("Готово")) } },
        dismissButton = { if (ids != MapChips.ALL) TextButton(onClick = { onChange(MapChips.ALL) }) { Text(tr("Как было")) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapFilterDialog(filter: MapFilter, log: List<Qso>, onChange: (MapFilter) -> Unit, onDismiss: () -> Unit) {
    var from by remember { mutableStateOf(filter.from?.format(DATE_FMT).orEmpty()) }
    var to by remember { mutableStateOf(filter.to?.format(DATE_FMT).orEmpty()) }
    // Choosing something means one wants to see it.
    fun set(f: MapFilter) = onChange(f.copy(on = true))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Связи на карте")) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Период (UTC)"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapPeriod.entries.forEach { p -> PickChip(p.title, filter.period == p) { set(filter.copy(period = p)) } }
                }
                if (filter.period == MapPeriod.CUSTOM) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(tr("С"), from, from.isNotBlank() && QsoPick.parseDate(from) == null, Modifier.weight(1f)) { from = it; set(filter.copy(from = QsoPick.parseDate(it))) }
                    DateField(tr("По"), to, to.isNotBlank() && QsoPick.parseDate(to) == null, Modifier.weight(1f)) { to = it; set(filter.copy(to = QsoPick.parseDate(it))) }
                }
                val bands = remember(log) { QsoPick.bandsIn(log) }
                if (bands.isNotEmpty()) {
                    Text(tr("Диапазоны"), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        bands.forEach { b -> PickChip(b, b in filter.bands) { set(filter.copy(bands = if (b in filter.bands) filter.bands - b else filter.bands + b)) } }
                    }
                }
                val modes = remember(log) { QsoPick.modesIn(log) }
                if (modes.isNotEmpty()) {
                    Text(tr("Виды связи"), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        modes.forEach { m -> PickChip(m, m in filter.modes) { set(filter.copy(modes = if (m in filter.modes) filter.modes - m else filter.modes + m)) } }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(tr("Готово")) } },
        dismissButton = { if (filter.active) TextButton(onClick = { from = ""; to = ""; set(MapFilter()) }) { Text(tr("Сбросить")) } },
    )
}
