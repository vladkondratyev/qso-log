package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.data.LanSync
import ru.r3xed.qsolog.lan.LanPairing
import ru.r3xed.qsolog.lan.LanPeer
import ru.r3xed.qsolog.lan.WifiSyncHelp
import ru.r3xed.qsolog.lan.WifiSyncState
import ru.r3xed.qsolog.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * «Синхронизация по Wi-Fi»: the user's devices, what is open to the network now, who has knocked, and how it all works.
 * Adding a device takes the same window over. Everything of substance is in [ru.r3xed.qsolog.lan.WifiSync].
 */
@Composable
fun LanSyncDialog(vm: ru.r3xed.qsolog.AppViewModel) {
    if (!vm.showLanSync) return
    DisposableEffect(Unit) { vm.wifi.window(true); onDispose { vm.wifi.window(false) } }
    val s = vm.wifiState
    val p = s.pairing
    var typing by remember { mutableStateOf(false) }
    // What the device being added may do; the answer's buttons are under the text, always in sight.
    var access by remember(p is LanPairing.Compare) { mutableStateOf(LanSync.Access()) }
    var revoke by remember { mutableStateOf<LanPeer?>(null) }
    AlertDialog(
        // A comparison of the codes is answered, not clicked away.
        onDismissRequest = { if (p == null && !typing) vm.showLanSync = false },
        modifier = Modifier.fillMaxWidth(0.95f).widthIn(max = 620.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        icon = { Icon(Icons.Filled.Wifi, null) },
        title = { Text(if (p is LanPairing.Compare) tr("Это ваше устройство?") else if (p != null || typing) tr("Добавить устройство") else tr("Синхронизация по Wi-Fi")) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    p != null -> Pairing(vm, p, access) { access = it }
                    typing -> TypeAddress(vm)
                    else -> Overview(vm, s, onType = { typing = true }, onRevoke = { revoke = it })
                }
            }
        },
        confirmButton = {
            when {
                p is LanPairing.Compare -> if (!p.answered) Button(onClick = { vm.wifi.answerPairing(access) }) { Text(tr("Коды совпадают")) }
                p is LanPairing.Done -> TextButton(onClick = { typing = false; vm.wifi.cancelPairing() }) { Text(tr("Готово")) }
                p is LanPairing.Failed && typing -> TextButton(onClick = { vm.wifi.cancelPairing() }) { Text(tr("Назад")) }
                p != null || typing -> TextButton(onClick = { typing = false; vm.wifi.cancelPairing() }) { Text(tr("Отменить")) }
                else -> TextButton(onClick = { vm.showLanSync = false }) { Text(tr("Закрыть")) }
            }
        },
        dismissButton = { if (p is LanPairing.Compare && !p.answered) OutlinedButton(onClick = { vm.wifi.answerPairing(null) }) { Text(tr("Нет")) } },
    )
    revoke?.let { d ->
        AlertDialog(
            onDismissRequest = { revoke = null },
            title = { Text(tr("Отозвать доступ у «%s»?", d.name)) },
            text = { Text(tr("Это устройство больше не сможет обмениваться с журналом. Связи на обоих устройствах останутся. Вернуть доступ можно, добавив его заново.")) },
            confirmButton = { TextButton(onClick = { vm.wifi.revoke(d.fingerprint); revoke = null }) { Text(tr("Отозвать доступ"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { revoke = null }) { Text(tr("Отменить")) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Overview(vm: ru.r3xed.qsolog.AppViewModel, s: WifiSyncState, onType: () -> Unit, onRevoke: (LanPeer) -> Unit) {
    val x = LocalExtra.current
    Note(tr("Журналы ваших устройств обмениваются напрямую, пока они в одной сети. Без интернета и Google."))
    SwitchRow(tr("Обмениваться автоматически"), s.auto) { vm.wifi.setAuto(it) }

    val net = s.net
    when {
        net == null -> Text(tr("Нет домашней сети: подключитесь к Wi-Fi или кабелем к роутеру"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
        s.netAllowed != true -> Box(x.hl, x.hlBorder) {
            Text(tr("Это ваша сеть?") + " " + net.subnet, color = x.hlInk, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (s.netAllowed == false) tr("Вы запретили синхронизацию в этой сети. Порт закрыт.")
                else tr("Порт закрыт. Разрешайте только свою домашнюю сеть, а не сеть кафе, гостиницы или работы."),
                color = x.hlInk, style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.wifi.allowNet(true) }) { Text(tr("Это моя сеть")) }
                OutlinedButton(onClick = { vm.wifi.allowNet(null) }) { Text(tr("Один раз")) }
                if (s.netAllowed == null) OutlinedButton(onClick = { vm.wifi.allowNet(false) }) { Text(tr("Не включать здесь")) }
            }
        }
    }
    s.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }

    Section(tr("Мои устройства"))
    if (s.peers.isEmpty()) Note(tr("Пока ни одного. Добавьте второе устройство: откройте это окно на обоих."))
    s.peers.forEach { p -> Peer(vm, s, p, onRevoke) }
    if (s.netAllowed == true && net != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.peers.isNotEmpty()) Button(onClick = { vm.wifi.syncNow() }, enabled = s.busy == null) { Text(tr("Обменяться сейчас")) }
        OutlinedButton(onClick = { vm.wifi.waitForDevice() }) { Text(tr("Добавить: показать адрес")) }
        OutlinedButton(onClick = onType) { Text(tr("Добавить: ввести адрес")) }
    }

    Section(tr("Что сейчас открыто"))
    Box(null, x.line) {
        Fact(tr("Адрес и порт"), if (s.open && net != null) "${net.address} : ${s.port}" else tr("порт закрыт"), mono = s.open)
        Fact(tr("Протоколы"), tr("TCP %s — обмен, зашифрован (TLS)", s.port.toString()) + "\n" + if (s.signal) tr("UDP %s — сигнал «я здесь»", s.port.toString()) else tr("UDP — выключен"))
        Fact(tr("Поиск устройств"), tr("Сеть не сканируется: последний известный адрес, затем один общий сигнал"))
        Fact(tr("Кто может войти"), if (s.peers.isEmpty()) tr("Никто: нет добавленных устройств") else tr("Только «Мои устройства», по их ключам"))
        Fact(tr("Что передаётся"), tr("Связи и отметки об удалении. Не передаются пароли, настройки и голосовые заметки"))
        Fact(tr("Из интернета"), tr("Отклоняется всё, что не из сети %s", net?.subnet ?: "—"))
    }
    if (s.nets.size > 1) {
        Note(tr("У этого устройства несколько сетей. Синхронизация работает только в выбранной:"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.nets.forEach { n -> Choice("${n.address} · ${n.iface}", n == net) { vm.wifi.chooseNet(n) } }
        }
    }
    Fold(tr("Порт и сигнал")) {
        var port by remember(s.port) { mutableStateOf(s.port.toString()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                port, { port = it.filter(Char::isDigit).take(5) }, label = { Text(tr("Порт")) }, singleLine = true, modifier = Modifier.width(130.dp),
                isError = (port.toIntOrNull() ?: 0) !in 1024..65535, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = { port.toIntOrNull()?.let { vm.wifi.setPort(it) } }, enabled = port != s.port.toString() && (port.toIntOrNull() ?: 0) in 1024..65535) { Text(tr("Сменить")) }
        }
        Note(tr("Менять нужно, только если порт занят другой программой. Обычно 7373 на обоих устройствах."))
        SwitchRow(tr("Сигнал «я здесь», если адрес сменился"), s.signal) { vm.wifi.setSignal(it) }
    }
    Fold(tr("Кто подключался")) {
        if (s.visits.isEmpty()) Note(tr("С запуска программы никто"))
        s.visits.forEach { v ->
            Column(Modifier.fillMaxWidth()) {
                Text(clock(v.at) + "  " + v.address + if (v.times > 1) "  ×${v.times}" else "", fontFamily = Mono, fontSize = 13.sp, color = x.muted)
                Text(listOf(v.who.ifBlank { tr("Неизвестное устройство") }, v.text).joinToString(" — "), style = MaterialTheme.typography.bodyMedium, color = if (v.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
            }
        }
    }
    Fold(tr("Как это работает"), start = s.peers.isEmpty()) {
        WifiSyncHelp.sections(s.port).forEach { (title, lines) ->
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Peer(vm: ru.r3xed.qsolog.AppViewModel, s: WifiSyncState, p: LanPeer, onRevoke: (LanPeer) -> Unit) {
    val x = LocalExtra.current
    Box(null, x.line) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (s.busy == p.fingerprint) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            TextButton(onClick = { onRevoke(p) }) { Text(tr("Отозвать доступ"), color = MaterialTheme.colorScheme.error) }
        }
        Text(p.host, fontFamily = Mono, fontSize = 13.sp, color = x.muted)
        if (p.lastAt > 0) Note(tr("Последний обмен: %s", clock(p.lastAt)) + if (p.ok) " · " + p.lastText else "")
        if (!p.ok) Text(p.lastText, style = MaterialTheme.typography.bodyMedium, color = x.hlInk, modifier = Modifier.background(x.hl, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
        AccessChips(p.access) { vm.wifi.setAccess(p.fingerprint, it) }
        s.held[p.fingerprint]?.let { h ->
            Box(x.hl, x.hlBorder) {
                Text(tr("«%s» просит удалить связей: %s", p.name, h.size), color = x.hlInk, fontWeight = FontWeight.Bold)
                Text(tr("Здесь они пока не удалены. Если вы их не удаляли, оставьте: они вернутся и на другое устройство."), color = x.hlInk, style = MaterialTheme.typography.bodyMedium)
                val calls = remember(h) { vm.heldCalls(h.keys) }
                if (calls.isNotBlank()) Text(calls, color = x.hlInk, fontFamily = Mono, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.wifi.answerHeld(p.fingerprint, delete = false) }) { Text(tr("Оставить мои")) }
                    OutlinedButton(onClick = { vm.wifi.answerHeld(p.fingerprint, delete = true) }) { Text(tr("Удалить и здесь")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessChips(a: LanSync.Access, onPick: (LanSync.Access) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            LanSync.Access() to tr("В обе стороны"),
            LanSync.Access(give = false) to tr("Только получать сюда"),
            LanSync.Access(take = false) to tr("Только отправлять отсюда"),
        ).forEach { (v, t) -> Choice(t, a == v) { onPick(v) } }
    }
}

/** A chip whose choice is seen on the dialog's own tint too: filled and ticked. */
@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FilterChip(
        selected = on, onClick = onClick, label = { Text(text) },
        leadingIcon = if (on) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.primary, selectedLabelColor = c.onPrimary, selectedLeadingIconColor = c.onPrimary),
    )
}

@Composable
private fun TypeAddress(vm: ru.r3xed.qsolog.AppViewModel) {
    var address by remember { mutableStateOf(vm.lanLastAddress) }
    Text(tr("На другом устройстве откройте это же окно и нажмите «Добавить: показать адрес». Введите адрес с его экрана:"), style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(
        value = address, onValueChange = { address = it.replace(',', '.').filter { c -> c.isDigit() || c in ".:" }.take(21) },
        label = { Text(tr("Адрес другого устройства")) }, placeholder = { Text("192.168.1.20") },
        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrect = false),
    )
    Button(onClick = { vm.lanLastAddress = address; vm.wifi.pairWith(address) }, enabled = address.count { it == '.' } == 3, modifier = Modifier.fillMaxWidth()) { Text(tr("Соединиться"), fontWeight = FontWeight.Bold) }
    Note(tr("Программа обратится только по этому адресу: сеть она не сканирует."))
}

@Composable
private fun Pairing(vm: ru.r3xed.qsolog.AppViewModel, p: LanPairing, access: LanSync.Access, onAccess: (LanSync.Access) -> Unit) {
    val x = LocalExtra.current
    when (p) {
        is LanPairing.Waiting -> {
            Text(tr("На другом устройстве: ⋮ → «Синхронизация по Wi-Fi» → «Добавить: ввести адрес». Введите там:"), style = MaterialTheme.typography.bodyLarge)
            SelectionContainer { Big(p.address) }
            Wait(tr("Жду одно устройство, до 10 минут…"))
            Note(tr("Журнал откроется, только когда вы сравните код и разрешите доступ."))
        }
        LanPairing.Connecting -> Wait(tr("Соединяюсь…"))
        is LanPairing.Compare -> {
            Text(p.name + " · " + p.address, style = MaterialTheme.typography.bodyLarge)
            Big(p.code.chunked(3).joinToString(" "))
            Text(tr("Сравните код с экраном другого устройства. Если цифры разные, нажмите «Нет»: между устройствами кто-то посторонний."), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            if (p.answered) Wait(tr("Теперь подтвердите на другом устройстве…")) else {
                Box(x.hl, x.hlBorder) { Text(tr("После подтверждения это устройство сможет читать, добавлять, менять и удалять связи в журнале. Доступ можно отозвать в любой момент."), color = x.hlInk, style = MaterialTheme.typography.bodyMedium) }
                AccessChips(access, onAccess)
            }
        }
        is LanPairing.Done -> {
            Text(tr("«%s» добавлено. Первый обмен начнётся сам.", p.name), color = x.ok, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
            if (!vm.wifiState.auto) {
                SwitchRow(tr("Обмениваться автоматически"), false) { vm.wifi.setAuto(it) }
                Note(tr("Включите на обоих устройствах. Без этого обмен идёт, только пока это окно открыто на обоих, по кнопке «Обменяться сейчас»."))
            }
        }
        is LanPairing.Failed -> Text(p.text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Big(text: String) {
    Text(
        text, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = if (text.length > 12) 26.sp else 36.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LocalExtra.current.field).padding(14.dp),
    )
}

@Composable
private fun Wait(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Box(fill: androidx.compose.ui.graphics.Color?, line: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).then(if (fill != null) Modifier.background(fill) else Modifier).border(1.dp, line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun Fact(name: String, value: String, mono: Boolean = false) {
    // A phone is narrow: the name over the value.
    Column(Modifier.fillMaxWidth()) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = LocalExtra.current.muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = if (mono) Mono else null, fontWeight = if (mono) FontWeight.Bold else null)
    }
}

@Composable
private fun Fold(title: String, start: Boolean = false, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(start) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open = !open }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
    }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

private val CLOCK = DateTimeFormatter.ofPattern("dd.MM HH:mm")
private fun clock(ms: Long): String = CLOCK.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
