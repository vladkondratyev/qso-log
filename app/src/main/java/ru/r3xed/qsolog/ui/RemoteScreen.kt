package ru.r3xed.qsolog.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.remote.RemoteStatus
import ru.r3xed.qsolog.tr

/** "Удалённая станция": the computer's address and code, then the radio's sound, frequency and S-meter. */
@Composable
fun RemoteScreen(vm: AppViewModel) {
    val x = LocalExtra.current
    val back = { vm.screen = Screen.Log }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, modifier = Modifier.size(56.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад"), Modifier.size(30.dp)) }
            Text(tr("Удалённая станция"), style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val st = vm.remoteStatus
            if (st is RemoteStatus.On || st is RemoteStatus.Connecting) {
                val rig = (st as? RemoteStatus.On)?.rig
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(x.field).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (st is RemoteStatus.On) {
                        Text(tr("На связи: %s", st.station), color = x.ok, fontWeight = FontWeight.Bold)
                        if (rig?.freqHz != null) {
                            Text(CatFormat.khz(rig.freqHz!!), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 38.sp, maxLines = 1)
                            Text(listOfNotNull(tr("кГц"), rig.radioMode).joinToString(" · "), color = x.muted)
                            RigMeters(rig)
                        } else Text(tr("Звук идёт. Частоты нет: на компьютере выключен CAT или трансивер не отвечает."), color = x.muted)
                    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(26.dp))
                        Text(if ((st as RemoteStatus.Connecting).again) tr("Связь прервалась, подключаюсь снова…") else tr("подключаюсь…"))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.changeRemoteSound(vm.remoteGain, !vm.remoteMuted) }) {
                        Icon(if (vm.remoteMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, if (vm.remoteMuted) tr("Включить звук") else tr("Выключить звук"))
                    }
                    Slider(vm.remoteGain, { vm.changeRemoteSound(it, false) }, Modifier.weight(1f), valueRange = 0f..4f)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rig != null) Button(onClick = { vm.showRigPanel = true }, Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(14.dp)) { Text(tr("Пульт")) }
                    Button(onClick = { vm.screen = Screen.Log; vm.addQso() }, Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(14.dp)) { Text(tr("Новый QSO")) }
                }
                OutlinedButton(onClick = vm::stopRemote, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) { Text(tr("Отключиться")) }
                Text(tr("Звук продолжается в карточке связи, в других программах и с выключенным экраном. Передавать отсюда нельзя — только приём."), color = x.muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(tr("Слушайте свой трансивер с телефона, пока вы дома. На компьютере откройте Настройки → Оборудование → «Удалённая станция», включите её и перепишите сюда адрес и код."), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(vm.remoteAddress, { vm.changeRemote(it, vm.remoteCode) }, Modifier.fillMaxWidth(), label = { Text(tr("Адрес компьютера")) }, placeholder = { Text("192.168.1.20") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(vm.remoteCode, { vm.changeRemote(vm.remoteAddress, it.uppercase().take(9)) }, Modifier.fillMaxWidth(), label = { Text(tr("Код станции")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Password), shape = RoundedCornerShape(12.dp))
                if (st is RemoteStatus.Failed) Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = vm::startRemote, enabled = vm.remoteAddress.isNotBlank() && vm.remoteCode.length >= 8, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(14.dp)) { Text(tr("Слушать")) }
                if (vm.catConfig.enabled) Text(tr("На время прослушивания телефон отключится от трансивера, подключённого к нему самому."), color = x.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
