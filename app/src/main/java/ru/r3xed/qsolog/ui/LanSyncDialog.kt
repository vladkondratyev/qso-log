package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.data.LanSyncUi
import ru.r3xed.qsolog.data.SheetSync
import ru.r3xed.qsolog.tr

/**
 * «Обмен по Wi-Fi»: the log of this device and of another one in the same network become one, without Google.
 * One device «Принять обмен» shows its address and a one-time code; on the other — «Подключиться» with them.
 */
@Composable
fun LanSyncDialog(vm: ru.r3xed.qsolog.AppViewModel) {
    if (!vm.showLanSync) return
    val x = LocalExtra.current
    val st = vm.lanSync
    var connectMode by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (st !is LanSyncUi.Connecting) vm.closeLanSync() },
        icon = { Icon(Icons.Filled.Wifi, null) },
        title = { Text(tr("Обмен журналами по Wi-Fi")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (st) {
                    is LanSyncUi.Hosting -> {
                        Text(tr("На другом устройстве: ⋮ → «Обмен по Wi-Fi» → «Подключиться» и введите:"), style = MaterialTheme.typography.bodyLarge)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.field).padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(tr("Адрес"), style = MaterialTheme.typography.labelLarge, color = x.muted)
                            SelectionContainer {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (st.addresses.isEmpty()) Text(tr("нет сети: подключитесь к Wi-Fi"), color = MaterialTheme.colorScheme.error)
                                    st.addresses.forEach { a ->
                                        Text(if (st.port == ru.r3xed.qsolog.data.LanSync.DEFAULT_PORT) a else "$a:${st.port}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                                    }
                                }
                            }
                            Text(tr("Код"), style = MaterialTheme.typography.labelLarge, color = x.muted)
                            Text(st.code.chunked(3).joinToString(" "), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(tr("Жду подключения (до 10 минут)…"), style = MaterialTheme.typography.bodyMedium, color = x.muted)
                        }
                        LanSyncWarning(vm)
                    }
                    LanSyncUi.Connecting -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(tr("Идёт обмен… Не закрывайте программу на обоих устройствах."), style = MaterialTheme.typography.bodyLarge)
                    }
                    is LanSyncUi.Done -> Text(st.text, style = MaterialTheme.typography.bodyLarge, color = x.ok, fontWeight = FontWeight.Bold)
                    is LanSyncUi.Failed, LanSyncUi.Idle -> {
                        if (st is LanSyncUi.Failed) Text(st.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                        if (!connectMode) {
                            Text(tr("Журналы двух устройств в одной сети (Wi-Fi или кабель) объединяются напрямую, без Google Таблицы и интернета. На одном устройстве нажмите «Принять обмен» — оно покажет адрес и код, на другом — «Подключиться» и введите их."), style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = vm::startLanHost, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Filled.WifiTethering, null); Spacer(Modifier.width(8.dp)); Text(tr("Принять обмен"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { connectMode = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Filled.Wifi, null); Spacer(Modifier.width(8.dp)); Text(tr("Подключиться"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            LanSyncWarning(vm)
                        } else {
                            var address by remember { mutableStateOf(vm.lanLastAddress) }
                            var code by remember { mutableStateOf("") }
                            OutlinedTextField(
                                value = address, onValueChange = { address = it.filter { c -> c.isLetterOrDigit() || c in ".:-[]" }.take(60) },
                                label = { Text(tr("Адрес другого устройства")) }, placeholder = { Text("192.168.1.20") },
                                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrect = false),
                            )
                            OutlinedTextField(
                                value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
                                label = { Text(tr("Код (6 цифр)")) },
                                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono, textAlign = TextAlign.Center),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            Button(
                                onClick = { vm.connectLan(address, code) }, enabled = address.isNotBlank() && code.length == 6,
                                modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp),
                            ) { Text(tr("Обменяться"), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                            LanSyncWarning(vm)
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (st) {
                is LanSyncUi.Hosting -> TextButton(onClick = vm::stopLanHost) { Text(tr("Отменить")) }
                LanSyncUi.Connecting -> {}
                else -> TextButton(onClick = { connectMode = false; vm.closeLanSync() }) { Text(tr("Закрыть")) }
            }
        },
    )
}

@Composable
private fun LanSyncWarning(vm: ru.r3xed.qsolog.AppViewModel) {
    val x = LocalExtra.current
    Text(
        tr("Будет проведён обмен: связи, которых нет на одном устройстве, добавятся на него; исправленная позже запись заменит прежнюю; удалённая на одном удалится и на другом; одинаковые связи с разными метками склеятся. После обмена журналы на обоих устройствах одинаковые.") +
            if (SheetSync.isScriptUrl(vm.sheetUrl)) " " + tr("Google Таблица настроена: полученные изменения сразу уйдут и в неё, другие устройства получат их при своей синхронизации.") else "",
        style = MaterialTheme.typography.bodyMedium, color = x.muted,
    )
}
