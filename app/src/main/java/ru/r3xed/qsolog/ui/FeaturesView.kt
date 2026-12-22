package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.menu.Feature
import ru.r3xed.qsolog.menu.Features
import ru.r3xed.qsolog.tr

/**
 * «Возможности»: what the program can do, by sections, with a search; a line with an arrow opens its function.
 * The same file is used by the phone and the desktop.
 */
@Composable
fun FeaturesView(phone: Boolean, lacks: (String) -> String?, onOpen: (String) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    // Made once and filtered only as the search changes: slow phones and ARM boards redraw it while scrolling.
    val all = remember(phone) { Features.groups(phone) }
    val groups = remember(all, q) { Features.find(all, q) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Возможности"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(onClick = onClose) { Text(tr("Готово")) }
        }
        OutlinedTextField(
            q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text(tr("Найти функцию")) },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(12.dp),
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { g ->
                item("group:" + g.title) { Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }
                items(g.items, key = { it.fn ?: it.title }) { f -> FeatureLine(f, f.fn?.let(lacks), onOpen) }
            }
            if (groups.isEmpty()) item("none") { Text(tr("Ничего не найдено"), Modifier.padding(12.dp), color = LocalExtra.current.muted) }
            item("end") { Text("", Modifier.padding(bottom = 16.dp)) }
        }
    }
}

@Composable
private fun FeatureLine(f: Feature, lack: String?, onOpen: (String) -> Unit) {
    val x = LocalExtra.current
    val id = f.fn
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)
            .then(if (id != null) Modifier.clickable(onClickLabel = tr("Открыть"), role = Role.Button) { onOpen(id) } else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (id != null) menuIcon(id) else Icons.Filled.CheckCircle, null, Modifier.size(24.dp), tint = if (id != null) MaterialTheme.colorScheme.primary else x.muted)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(f.title, fontSize = 17.sp)
            Text(f.about, fontSize = 14.sp, lineHeight = 18.sp, color = x.muted)
            if (lack != null) Text(lack, fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (id != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = x.muted)
    }
}
