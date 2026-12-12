package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.AppState
import ru.r3xed.qsolog.SoundInput
import ru.r3xed.qsolog.remote.Remote
import ru.r3xed.qsolog.remote.RemoteServerStatus
import ru.r3xed.qsolog.tr

internal fun remoteSummary(vm: AppState): String = when (val st = vm.remote.status) {
    is RemoteServerStatus.Off -> tr("выключено")
    is RemoteServerStatus.Failed -> st.message
    is RemoteServerStatus.Listening -> if (st.clients.isEmpty()) tr("ждёт телефон") else tr("слушают: %s", st.clients.joinToString(", "))
}

/** "Удалённая станция": the switch, where the phone connects, the sound input with its level. */
@Composable
internal fun RemoteSettings(vm: AppState) {
    val r = vm.remote
    val x = LocalExtra.current
    SwitchRow(tr("Телефон слушает трансивер через этот компьютер"), r.on, strong = true) { r.toggle(it) }
    if (r.on) {
        val st = r.status
        Text(remoteSummary(vm), style = MaterialTheme.typography.bodyMedium, color = if (st is RemoteServerStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        val ips = remember(st) { ru.r3xed.qsolog.digi.localAddresses() }
        val port = (st as? RemoteServerStatus.Listening)?.port ?: Remote.DEFAULT_PORT
        Text(tr("Адрес для телефона: %s", ips.joinToString(tr(" или ")) { if (port == Remote.DEFAULT_PORT) it else "$it:$port" }.ifBlank { "—" }), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Код: "), style = MaterialTheme.typography.bodyLarge)
            androidx.compose.foundation.text.selection.SelectionContainer { Text(r.code.chunked(4).joinToString("-"), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 24.sp) }
            TextButton(onClick = r::newCode) { Text(tr("Новый код")) }
        }
        Section(tr("Звук трансивера"))
        var menu by remember { mutableStateOf(false) }
        val auto = tr("Вход системы по умолчанию")
        Box {
            OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                Text(r.device.ifBlank { auto }, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(menu, { menu = false }, Modifier.heightIn(max = 400.dp)) {
                (listOf("") + remember(menu) { SoundInput.devices() }).forEach { d -> DropdownMenuItem(text = { Text(d.ifBlank { auto }) }, onClick = { menu = false; r.changeDevice(d) }) }
            }
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(x.field)) {
            Box(Modifier.fillMaxWidth(r.level.coerceIn(0f, 1f)).fillMaxHeight().background(if (r.level > 0.97f) MaterialTheme.colorScheme.error else x.ok))
        }
        if (r.soundError.isNotEmpty()) Text(tr("Нет звука: %s", r.soundError), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        Note(tr("Выберите вход, куда заведён звук трансивера: «USB Audio CODEC» у трансиверов с USB или линейный вход. По умолчанию система обычно слушает микрофон — тогда телефон услышит комнату. Полоска должна двигаться вместе с эфиром и не упираться в край."))
    }
    Note(tr("На телефоне: ⋮ → «Удалённая станция», адрес и код отсюда. Телефон слышит приём, видит частоту и S-метр, меняет частоту, диапазон и вид связи (нужен CAT на этом компьютере). Передавать с телефона нельзя. Работает только в домашней сети, звук и команды зашифрованы."))
}
