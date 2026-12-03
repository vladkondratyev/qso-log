package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.r3xed.qsolog.data.Confirmations
import ru.r3xed.qsolog.tr

/**
 * «Подтверждения»: per service — sent, confirmed, waiting; buttons to fetch LoTW's confirmations and eQSL's inbox, and
 * the plain words of how a QSO gets confirmed (GitHub/users: "не очень прозрачна процедура подтверждения").
 */
@Composable
fun ConfirmationsDialog(vm: ru.r3xed.qsolog.AppViewModel) {
    if (!vm.showConfirmations) return
    val x = LocalExtra.current
    val log = vm.allQsos
    val lines = remember(log) { Confirmations.lines(log) }
    AlertDialog(
        onDismissRequest = { vm.showConfirmations = false },
        title = { Text(tr("Подтверждения QSO")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                    Text("", Modifier.weight(1f))
                    listOf(tr("отпр."), tr("подтв."), tr("ждут")).forEach {
                        Text(it, Modifier.width(62.dp), style = MaterialTheme.typography.labelMedium, color = x.muted, textAlign = TextAlign.End)
                    }
                }
                lines.forEach { l ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(x.field).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (l.title == "QSL") tr("Бумажные QSL") else l.title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(l.sent.toString(), Modifier.width(62.dp), fontFamily = Mono, textAlign = TextAlign.End)
                        Text(l.confirmed?.toString() ?: "—", Modifier.width(62.dp), fontFamily = Mono, textAlign = TextAlign.End, color = if ((l.confirmed ?: 0) > 0) x.ok else MaterialTheme.colorScheme.onSurface)
                        Text(l.waiting?.toString() ?: "—", Modifier.width(62.dp), fontFamily = Mono, textAlign = TextAlign.End, color = x.muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::syncLotw, enabled = !vm.lotwSyncing, modifier = Modifier.weight(1f)) {
                        Text(if (vm.lotwSyncing) tr("LoTW…") else tr("Проверить LoTW"))
                    }
                    OutlinedButton(onClick = { vm.showConfirmations = false; vm.openEqslInbox() }, modifier = Modifier.weight(1f)) { Text(tr("Проверить eQSL")) }
                }
                Text(tr("Как связь становится подтверждённой"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tr("1. Связь уходит в сервис («Онлайн-журналы» или «Отправлять сразу»). Отметка «отправлено» значит только, что сервис её принял.") + "\n" +
                        tr("2. Корреспондент отправляет в тот же сервис свой журнал. Сервис сам сравнивает две записи: позывные, диапазон, вид связи, время (±30 минут). Совпало — это QSL.") + "\n" +
                        tr("3. QSO-LOG сам ничего не узнаёт, пока не спросит: кнопки «Проверить LoTW» и «Проверить eQSL» скачивают подтверждения и отмечают связи. Подтверждённые в LoTW связи в журнале подсвечены зелёным; дата подтверждения — в карточке, раздел «Экспорт».") + "\n" +
                        tr("4. QRZ.com, Club Log и HAMLOG только хранят журнал: подтверждения из них программа не получает, поэтому там «—»."),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(tr("Ждать подтверждения LoTW иногда приходится месяцами: корреспондент мог ещё не загрузить журнал. Если связь давно не подтверждается, проверьте в карточке время и диапазон — частая причина в ошибке на несколько минут или в другой дате UTC."), style = MaterialTheme.typography.bodyMedium, color = x.muted)
            }
        },
        confirmButton = { TextButton(onClick = { vm.showConfirmations = false }) { Text(tr("Закрыть")) } },
    )
}
