package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ru.r3xed.qsolog.menu.MenuEntry
import ru.r3xed.qsolog.menu.MenuFn
import ru.r3xed.qsolog.menu.MenuLayout
import ru.r3xed.qsolog.tr

// The same file on Android and the computer (app/ and desktop/ ui/MenuSetupUi.kt): change both.

/** What «Настройка меню» shows and changes; the phone and the computer give their own. */
class MenuHost(
    val phone: Boolean,
    val layout: MenuLayout,
    /** Arranged by hand: «Как было» is offered. */
    val custom: Boolean,
    val buttons: List<String>,
    /** Why a line of the menu is hidden now («Пульт» without CAT); null — nothing is wanting. */
    val lacks: (String) -> String?,
    /** Opens the setting that [lacks] speaks of. */
    val configure: (String) -> Unit,
    /** Functions newer than the last look at the list. */
    val fresh: Set<String>,
    /** Null — the usual menu again. */
    val change: (MenuLayout?) -> Unit,
)

fun menuIcon(id: String): ImageVector = when (id) {
    "contest" -> Icons.Filled.Flag
    "contests", "awards" -> Icons.Filled.EmojiEvents
    "dashboard" -> Icons.Filled.BarChart
    "map" -> Icons.Filled.Map
    "dx" -> Icons.Filled.CellTower
    "bandmap" -> Icons.Filled.Waves
    "rig" -> Icons.Filled.Tune
    "propagation", "air" -> Icons.Filled.Public
    "ft8" -> Icons.Filled.GraphicEq
    "remote" -> Icons.Filled.Headphones
    "transfer", "exchange" -> Icons.Filled.ImportExport
    "online" -> Icons.Filled.CloudUpload
    "sheet" -> Icons.Filled.Sync
    "wifi" -> Icons.Filled.Wifi
    "backup" -> Icons.Filled.Save
    "history" -> Icons.Filled.History
    "station" -> Icons.Filled.SwapHoriz
    "nextrig" -> Icons.Filled.SwapVert
    "satellites" -> Icons.Filled.SatelliteAlt
    "keys" -> Icons.Filled.Keyboard
    "commands" -> Icons.Filled.Search
    "table" -> Icons.Filled.TableRows
    "log" -> Icons.AutoMirrored.Filled.List
    MenuFn.DONATE -> Icons.Filled.FavoriteBorder
    MenuFn.SETTINGS -> Icons.Filled.Settings
    "features" -> Icons.Filled.Lightbulb
    "help" -> Icons.AutoMirrored.Filled.MenuBook
    else -> if (id.startsWith(MenuFn.REF) || id == "reference") Icons.AutoMirrored.Filled.MenuBook else if (id.startsWith(MenuLayout.OWN)) Icons.Filled.Folder else Icons.Filled.Settings
}

/**
 * «Настройка меню»: above — the menu as it is, a tap on a line opens its name, group and place, "−" takes it out; below (on a wide
 * window — beside) — «Нет в меню», always open, with what each function does; "+" brings it back. Nothing is switched off here.
 */
@Composable
fun MenuSetup(h: MenuHost, atMissing: Boolean, onClose: () -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    var refs by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        LaunchedEffect(Unit) { if (atMissing && !wide) list.scrollToItem(1 + h.layout.entries.sumOf { 1 + (it.items?.size ?: 0) }) }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Настройка меню"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (h.custom) TextButton(onClick = { open = null; h.change(null) }) { Text(tr("Как было")) }
                Button(onClick = onClose) { Text(tr("Готово")) }
            }
            HorizontalDivider()
            if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) { menuLines(h, open) { open = it } }
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) { missingLines(h, refs) { refs = !refs } }
            } else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                menuLines(h, open) { open = it }
                missingLines(h, refs) { refs = !refs }
            }
        }
    }
}

private fun LazyListScope.menuLines(h: MenuHost, open: String?, onOpen: (String?) -> Unit) {
    item("menu-head") { Head(tr("В меню")) }
    h.layout.entries.forEach { e ->
        item("in:" + e.id) { MenuLine(h, e, null, open == e.id) { onOpen(if (open == e.id) null else e.id) } }
        e.items?.let { l -> items(l, key = { "in:" + it.id }) { i -> MenuLine(h, i, e.id, open == i.id) { onOpen(if (open == i.id) null else i.id) } } }
    }
}

private fun LazyListScope.missingLines(h: MenuHost, refs: Boolean, onRefs: () -> Unit) {
    val missing = h.layout.missing(h.phone).sortedByDescending { it.id in h.fresh }
    item("missing-head") { Head(tr("Нет в меню: %s", missing.size)) }
    if (missing.isEmpty()) item("missing-none") { Muted(tr("В меню есть все функции.")) }
    items(missing, key = { "out:" + it.id }) { f ->
        MissingLine(f, listOfNotNull(if (f.id in h.fresh) tr("новое") else null, if (f.id in h.buttons) tr("есть внизу") else null).joinToString(" · ")) { h.change(h.layout.add(f.id)) }
    }
    val tabs = h.layout.missingReference()
    if (tabs.isNotEmpty()) {
        item("refs") {
            Dashed(Modifier.clickable(role = Role.Button, onClick = onRefs)) {
                Icon(menuIcon("reference"), null, Modifier.size(24.dp), tint = LocalExtra.current.muted)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(tr("Вкладки справки: %s", tabs.size), fontSize = 17.sp)
                    Muted(tr("Любую можно поставить отдельным пунктом, чтобы открывать сразу."))
                }
                Text(if (refs) "▴" else "▾", fontSize = 18.sp)
            }
        }
        if (refs) items(tabs, key = { "out:" + it.id }) { f -> MissingLine(f, if (f.id in h.buttons) tr("есть внизу") else "") { h.change(h.layout.add(f.id)) } }
    }
    // In the menu, but not shown: something has to be connected first.
    val wanting = h.layout.ids.mapNotNull { id -> h.lacks(id)?.let { id to it } }
    if (wanting.isNotEmpty()) {
        item("lack-head") { Head(tr("Появятся сами")) }
        items(wanting, key = { "lack:" + it.first }) { (id, why) ->
            Dashed {
                Icon(menuIcon(id), null, Modifier.size(24.dp), tint = LocalExtra.current.muted)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(h.layout.entry(id)!!.title, fontSize = 17.sp)
                    Muted(why)
                }
                OutlinedButton(onClick = { h.configure(id) }) { Text(tr("Настроить")) }
            }
        }
    }
    item("end") { Muted(tr("Функция, которой нет в меню, не выключается: её открывают клавиши и кнопки внизу."), Modifier.padding(top = 4.dp, bottom = 24.dp)) }
}

@Composable
private fun Head(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))

@Composable
private fun Muted(t: String, m: Modifier = Modifier) = Text(t, m, fontSize = 14.sp, lineHeight = 18.sp, color = LocalExtra.current.muted)

@Composable
private fun MenuLine(h: MenuHost, e: MenuEntry, group: String?, open: Boolean, onClick: () -> Unit) {
    val x = LocalExtra.current
    val fixed = e.id == MenuFn.SETTINGS
    val lacks = h.lacks(e.id)
    Column(Modifier.fillMaxWidth().padding(start = if (group != null) 24.dp else 0.dp).clip(RoundedCornerShape(12.dp)).background(x.field)) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = !fixed, role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(menuIcon(e.id), null, Modifier.size(24.dp).alpha(if (lacks == null) 1f else 0.5f))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(e.title, fontSize = 17.sp, fontWeight = if (e.isGroup) FontWeight.Bold else null, modifier = Modifier.alpha(if (lacks == null) 1f else 0.6f))
                if (fixed) Muted(tr("Всегда в меню")) else if (lacks != null) Muted(tr("Сейчас скрыт"))
            }
            if (!fixed && !e.isGroup) IconButton(onClick = { h.change(h.layout.remove(e.id)) }) { Icon(Icons.Filled.RemoveCircleOutline, tr("Убрать из меню: %s", e.title)) }
        }
        if (open) LineEditor(h, e, group)
    }
}

@Composable
private fun LineEditor(h: MenuHost, e: MenuEntry, group: String?) {
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MenuFn.of(e.id)?.about?.let { Muted(it) }
        var name by remember(e.id, h.custom) { mutableStateOf(e.name) }
        OutlinedTextField(
            name, { name = it.take(MenuLayout.NAME_MAX); h.change(h.layout.rename(e.id, name)) }, Modifier.fillMaxWidth(),
            label = { Text(tr("Название")) }, placeholder = { Text(MenuEntry(e.id, items = e.items).title) }, singleLine = true,
        )
        if (!e.isGroup) {
            Text(tr("Где"), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(tr("В самом меню"), group == null) { h.change(h.layout.add(e.id)) }
                h.layout.groups.forEach { g -> Choice(g.title, group == g.id) { h.change(h.layout.add(e.id, g.id)) } }
                Choice(tr("+ Новая группа"), false) { h.change(h.layout.addToNewGroup(e.id, tr("Моя группа"))) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { h.change(h.layout.move(e.id, -1)) }) { Icon(Icons.Filled.ArrowUpward, null, Modifier.size(18.dp)); Text(" " + tr("Выше")) }
            OutlinedButton(onClick = { h.change(h.layout.move(e.id, 1)) }) { Icon(Icons.Filled.ArrowDownward, null, Modifier.size(18.dp)); Text(" " + tr("Ниже")) }
        }
    }
}

@Composable
private fun Choice(t: String, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
        .clickable(role = Role.RadioButton, onClick = { if (!on) onClick() }).heightIn(min = 36.dp).padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
) { Text(t, fontSize = 15.sp, maxLines = 1, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }

@Composable
private fun MissingLine(f: MenuFn, mark: String, onAdd: () -> Unit) = Dashed {
    Icon(menuIcon(f.id), null, Modifier.size(24.dp), tint = LocalExtra.current.muted)
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(f.title, fontSize = 17.sp)
        if (mark.isNotEmpty()) Text(mark, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Muted(f.about)
    }
    IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, tr("Добавить в меню: %s", f.title)) }
}

@Composable
private fun Dashed(m: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val line = LocalExtra.current.muted.copy(alpha = 0.6f)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(m).dashed(line, 12f).padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

/** A dashed outline with corners of [radius] dp. */
fun Modifier.dashed(color: Color, radius: Float): Modifier = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(
        color, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.dp.toPx()), style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** A line of the list a button is chosen from. */
class ButtonChoice(val id: String, val title: String, val about: String = "")

/** A button of the bottom line was tapped while arranging: what it does, its place, or away with it. [at] — its number; past the last — a new one. */
@Composable
fun ButtonPicker(choices: List<ButtonChoice>, ids: List<String>, at: Int, onPut: (String) -> Unit, onMove: (Int) -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val words = q.lowercase().split(' ').filter { it.isNotBlank() }
    val hits = choices.filter { c -> words.all { it in (c.title + " " + c.about).lowercase() } }
    val now = ids.getOrNull(at)
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp).heightIn(max = 620.dp)) {
                Text(if (now == null) tr("Новая кнопка") else tr("Кнопка"), style = MaterialTheme.typography.titleLarge)
                if (now != null) Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onMove(-1) }, enabled = at > 0) { Text(tr("Левее")) }
                    OutlinedButton(onClick = { onMove(1) }, enabled = at < ids.lastIndex) { Text(tr("Правее")) }
                    OutlinedButton(onClick = onRemove) { Text(tr("Убрать"), color = MaterialTheme.colorScheme.error) }
                }
                OutlinedTextField(
                    q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text(tr("Найти функцию")) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(12.dp),
                )
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(hits, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (c.id == now) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .clickable(role = Role.Button) { onPut(c.id) }.heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(menuIcon(c.id), null, Modifier.size(22.dp))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(c.title, fontSize = 16.sp)
                                if (c.about.isNotEmpty()) Text(c.about, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = LocalExtra.current.muted)
                            }
                            if (c.id in ids && c.id != now) Text(tr("есть"), fontSize = 13.sp, color = LocalExtra.current.muted)
                        }
                    }
                }
                if (hits.isEmpty()) Muted(tr("Ничего не найдено"), Modifier.padding(12.dp))
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(tr("Закрыть")) }
            }
        }
    }
}

/** A new table column of the computer, off until the user takes it. */
class ColumnOffer(val title: String, val about: String, val take: () -> Unit)

/**
 * «Новое в этой версии»: each new function with what it does and where to put it. [onAnswered] — everything has got an answer;
 * [onClose] — the window was closed before that: it comes once more.
 */
@Composable
fun NewFunctionsDialog(
    functions: List<MenuFn>, columns: List<ColumnOffer>, buttonsFull: Boolean,
    onMenu: (String) -> Unit, onButton: (String) -> Unit, onAnswered: () -> Unit, onClose: () -> Unit,
) {
    var left by remember { mutableStateOf(functions.map { it.id } + columns.indices.map { "col:$it" }) }
    fun done(id: String) { left = left - id; if (left.isEmpty()) onAnswered() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Новое в этой версии")) },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                functions.filter { it.id in left }.forEach { f ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(f.title, style = MaterialTheme.typography.titleMedium)
                        Text(f.about, style = MaterialTheme.typography.bodyLarge)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onMenu(f.id); done(f.id) }) { Text(tr("В меню")) }
                            if (!buttonsFull) OutlinedButton(onClick = { onButton(f.id); done(f.id) }) { Text(tr("Вниз")) }
                            TextButton(onClick = { done(f.id) }) { Text(tr("Не добавлять")) }
                        }
                    }
                }
                columns.forEachIndexed { i, c ->
                    if ("col:$i" in left) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium)
                        Text(c.about, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { c.take(); done("col:$i") }) { Text(tr("Включить")) }
                            TextButton(onClick = { done("col:$i") }) { Text(tr("Не надо")) }
                        }
                    }
                }
                if (functions.isNotEmpty()) Muted(tr("Что не добавили, останется в Настройки → «Интерфейс» → «Нет в меню»."))
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Потом")) } },
    )
}

/** In the settings, «Интерфейс»: the menu, what it does not have, the bottom line's buttons. */
@Composable
fun MenuSetupLines(missing: Int, onMenu: () -> Unit, onMissing: () -> Unit, onButtons: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onMenu) { Text(tr("Настройка меню")) }
        OutlinedButton(onClick = onMissing) { Text(tr("Нет в меню: %s", missing)) }
        OutlinedButton(onClick = onButtons) { Text(tr("Кнопки внизу")) }
    }
}
