package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import ru.r3xed.qsolog.SoundKind
import ru.r3xed.qsolog.SoundSource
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
        var asked by remember { mutableStateOf<SoundSource?>(null) }
        var help by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                Text(r.device.ifBlank { tr("Выберите вход") }, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(menu, { menu = false }, Modifier.heightIn(max = 400.dp)) {
                val inputs = remember(menu) { if (menu) SoundInput.devices() else emptyList() }
                if (inputs.isEmpty()) DropdownMenuItem(text = { Text(tr("Звуковых входов нет")) }, onClick = { menu = false })
                inputs.forEach { d ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(d.name)
                                val about = when (d.kind) {
                                    SoundKind.USB -> tr("USB — рекомендуется")
                                    SoundKind.VIRTUAL -> tr("виртуальный кабель — для SDR")
                                    SoundKind.MIC -> tr("микрофон — не для трансивера")
                                    else -> tr("через кабель — сначала прочитайте, как подключить")
                                }
                                Text(about, style = MaterialTheme.typography.bodySmall, color = if (d.kind == SoundKind.USB) x.ok else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = { menu = false; if (d.kind.wired && !r.wiringKnown(d)) asked = d else r.changeDevice(d) },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(x.field)) {
            Box(Modifier.fillMaxWidth(r.level.coerceIn(0f, 1f)).fillMaxHeight().background(if (r.level > 0.97f) MaterialTheme.colorScheme.error else x.ok))
        }
        if (r.soundError.isNotEmpty()) Text(tr("Нет звука: %s", r.soundError), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        if (r.device.isNotBlank() && r.kind.wired) Text(
            tr("Вход не USB. Звук берите только с линейного выхода трансивера (ACC, DATA, LINE OUT), не с динамика и не с наушников."),
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
        )
        Note(tr("Лучше всего USB: у трансиверов с USB вход называется «USB Audio CODEC», у остальных поможет внешняя USB-карта для цифровых видов. Полоска должна двигаться вместе с эфиром и не упираться в край."))
        TextButton(onClick = { help = true }) { Text(tr("Как подключить звук и не перепутать разъёмы")) }
        asked?.let { d -> WiringDialog(vm, onClose = { asked = null }, onConnected = { asked = null; r.wiringRead(d); r.changeDevice(d) }) }
        if (help) WiringDialog(vm, onClose = { help = false }, onConnected = null)
    }
    Note(tr("На телефоне: ⋮ → «Удалённая станция», адрес и код отсюда. Телефон слышит приём, видит частоту и S-метр, меняет частоту, диапазон и вид связи (нужен CAT на этом компьютере). Передавать с телефона нельзя. Работает только в домашней сети, звук и команды зашифрованы."))
}

/** Which jacks to join, and which never to: shown before the first use of an input that is not USB, and by the button. */
@Composable
internal fun WiringDialog(vm: AppState, onClose: () -> Unit, onConnected: (() -> Unit)?) {
    DisposableEffect(Unit) { vm.paneDialogs++; onDispose { vm.paneDialogs-- } }
    @Composable fun part(title: String, color: androidx.compose.ui.graphics.Color, vararg lines: String) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    val ink = MaterialTheme.colorScheme.onSurface
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Не перепутайте разъёмы")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                part(
                    tr("Можно"), LocalExtra.current.ok,
                    tr("• Трансивер: линейный выход приёмника — ACC, DATA, LINE OUT, AF OUT. Нужный контакт смотрите в инструкции к трансиверу."),
                    tr("• Компьютер: линейный вход LINE IN, обычно голубое гнездо."),
                )
                part(
                    tr("Нельзя"), MaterialTheme.colorScheme.error,
                    tr("• Выход на динамик или наушники (EXT SP, SPEAKER, PHONES): напряжение там выше и может сжечь вход звуковой карты, а у некоторых усилителей нельзя соединять провод динамика с массой."),
                    tr("• Гнездо микрофона MIC (розовое) и общее гнездо гарнитуры на ноутбуке. Если линейного входа нет, возьмите внешнюю USB-карту."),
                    tr("• Контакты передачи и питания в разъёме ACC: MIC, MOD IN, PTT, 13.8 V. Для прослушивания нужны только выход звука и масса."),
                )
                part(
                    tr("Как подключить"), ink,
                    tr("1. Выключите трансивер и компьютер, отключите антенну."),
                    tr("2. Соедините корпуса трансивера и компьютера с заземлением."),
                    tr("3. Подключите кабель, лучше через развязывающий трансформатор 1:1 600 Ом: он разделяет массы и убирает фон."),
                    tr("4. Включите всё, поставьте в системе малую громкость входа и прибавляйте, пока полоска не начнёт двигаться с эфиром, не доходя до края."),
                    tr("В грозу отключайте антенну."),
                )
            }
        },
        confirmButton = {
            if (onConnected == null) Button(onClick = onClose) { Text(tr("Понятно")) }
            else Button(onClick = onConnected) { Text(tr("Подключено к линейному выходу")) }
        },
        dismissButton = { if (onConnected != null) TextButton(onClick = onClose) { Text(tr("Отмена")) } },
    )
}
