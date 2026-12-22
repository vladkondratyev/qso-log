package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import ru.r3xed.qsolog.data.DxCluster
import ru.r3xed.qsolog.data.DxClusterConfig
import ru.r3xed.qsolog.tr

/** «Свои отметки на бендмапе»: how long they stay, or none at all. */
@Composable
internal fun OwnMarkSettings(minutes: Int, onChange: (Int) -> Unit) {
    Section(tr("Свои отметки на бендмапе"))
    OptionRow(listOf(0) + ru.r3xed.qsolog.data.OwnMarks.MINUTES, minutes, { if (it == 0) tr("Нет") else tr("%s мин", it) }, onChange)
    Note(tr("Позывной введён в новую карточку, связь не записана, а трансивер ушёл с частоты: станция остаётся на бендмапе на прежнем месте, поле позывного очищается. Щелчок по отметке возвращает частоту и позывной. Работает, когда бендмап открыт и включён CAT. В кластер ничего не отправляется."))
}

/** The settings block's header line: the node and the callsign it logs in with. */
fun dxSummary(c: DxClusterConfig, myCall: String): String =
    c.servers.joinToString(" + ") + " · " + c.login.ifBlank { myCall }.ifBlank { tr("позывной не указан") }

/** The DX cluster: a node from the list or one's own, the login, tuning the radio from a spot, how long spots stay. */
@Composable
internal fun DxClusterSettings(c: DxClusterConfig, myCall: String, onChange: (DxClusterConfig) -> Unit) {
    val x = LocalExtra.current
    // Several servers at once and one's own addresses kept in the list (wish 08.12.2026): an ordinary node and a CW Skimmer.
    Section(tr("Серверы"))
    val on = c.servers
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(x.field)) {
        c.known.forEach { (server, what) ->
            val checked = server in on
            val own = DxCluster.SERVERS.none { it.first == server }
            Row(
                Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox) { onChange(c.switch(server, it)) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(server, fontFamily = Mono, style = MaterialTheme.typography.bodyLarge)
                    val about = listOfNotNull(
                        (if (own) what.ifBlank { tr("свой сервер") } else tr(what)),
                        tr("основной: команды и свои споты").takeIf { on.size > 1 && server == c.server },
                    ).joinToString(" · ")
                    Text(about, style = MaterialTheme.typography.bodyMedium, color = x.muted)
                }
                if (checked && on.size > 1 && server != c.server) TextButton(onClick = { onChange(c.makeMain(server)) }) { Text(tr("Сделать основным")) }
                if (own) IconButton(onClick = { onChange(c.removeCustom(server)) }) { Icon(Icons.Filled.Close, tr("Убрать из списка"), tint = x.muted) }
            }
        }
    }
    var address by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    val parsed = DxCluster.address(address)
    SettingField(
        tr("Добавить свой сервер (адрес:порт)"), address, { address = it.trim() }, mono = true,
        error = if (address.isNotEmpty() && parsed == null) tr("Адрес и порт, например 127.0.0.1:7300") else null,
    )
    SettingField(tr("Название (например, CW Skimmer)"), name, { name = it })
    Button(onClick = { parsed?.let { onChange(c.addCustom(it, name)); address = ""; name = "" } }, enabled = parsed != null) { Text(tr("Добавить и подключить")) }
    Note(tr("Можно подключить несколько серверов сразу, например обычный кластер и свой CW Skimmer (обычно 127.0.0.1:7300): споты сливаются в один список, одна и та же станция на одной частоте показывается один раз. Команды и свои споты уходят на основной сервер. Свои адреса остаются в списке, их не нужно вводить заново."))
    SettingField(tr("Позывной для входа (пусто — мой позывной %s)", myCall.ifBlank { "—" }), c.login, { onChange(c.copy(login = it.uppercase().trim())) }, mono = true, caps = true)
    SwitchLine(tr("Перестраивать трансивер при нажатии на спот"), c.tune) { onChange(c.copy(tune = it)) }
    SwitchLine(tr("Свежие споты всегда на виду"), c.follow) { onChange(c.copy(follow = it)) }
    Note(tr("Новый спот возвращает список наверх, к самым свежим. Выключите, если хотите спокойно листать список: он останется там, где вы его оставили. При сортировке «По частоте» не действует."))
    Section(tr("Хранить споты"))
    // The chips, or any time typed (GitHub wish 07.12.2026): minutes, up to a week.
    var own by remember { mutableStateOf(if (c.keepMinutes in DxClusterConfig.KEEP_PRESETS) "" else c.keepMinutes.toString()) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DxClusterConfig.KEEP_PRESETS.forEach { m ->
            val on = own.isEmpty() && c.keepMinutes == m
            Text(
                if (m < 60) tr("%s мин", m) else tr("%s ч", m / 60),
                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) MaterialTheme.colorScheme.primary else x.field)
                    .selectable(selected = on, role = Role.RadioButton) { own = ""; onChange(c.copy(keepMinutes = m)) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    SettingField(
        tr("Своё время, минут (1–10080)"),
        own,
        { t ->
            own = t.filter(Char::isDigit).take(5)
            own.toIntOrNull()?.takeIf { it in DxClusterConfig.KEEP_RANGE }?.let { onChange(c.copy(keepMinutes = it)) }
        },
        mono = true,
        error = own.takeIf { it.isNotEmpty() }?.toIntOrNull()?.takeIf { it !in DxClusterConfig.KEEP_RANGE }?.let { tr("От 1 минуты до недели (10080)") },
    )
    Note(tr("Кластер — сеть серверов, куда радиолюбители сообщают о станциях в эфире. Программа подключается к выбранным серверам, только пока открыт экран «DX-кластер» (меню ⋮), и ещё несколько минут после — чтобы, проведя связь со станцией из списка, вернуться к нему без переподключения. Вход — по позывному, пароль не нужен. Reverse Beacon Network присылает споты автоматических приёмников (скиммеров): только CW и RTTY, зато сразу и много."))
    Note(tr("Отметки в списке сверяются с журналом: «новая страна» — с этой страной (DXCC) связей ещё не было, «новый на 20m» — не было на этом диапазоне, «новый вид» — не было этим видом (CW, телефон, цифра), «✓ в журнале» — с этим позывным на этом диапазоне связь уже есть. Нажатие на спот открывает карточку QSO с позывным, частотой и видом связи и, если включено и подключён CAT, перестраивает трансивер; долгое нажатие — только карточка."))
}
