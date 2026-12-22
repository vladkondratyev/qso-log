package ru.r3xed.qsolog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.DATE_FMT
import ru.r3xed.qsolog.TIME_FMT
import ru.r3xed.qsolog.data.CallHistory
import ru.r3xed.qsolog.tr
import ru.r3xed.qsolog.utc

/**
 * All the contacts with the station of the card, newest first: a tap on the yellow «Уже работали» opens it. Only to look at:
 * the card under it keeps what has been typed. The same file is used by the phone and the desktop.
 */
@Composable
fun CallHistoryDialog(call: String, h: CallHistory, onDismiss: () -> Unit) {
    val x = LocalExtra.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Все связи с %s: %s", call, h.count)) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                itemsIndexed(h.all) { i, q ->
                    if (i > 0) HorizontalDivider(color = x.line)
                    val t = utc(q.timeUtc)
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(DATE_FMT.format(t) + " " + TIME_FMT.format(t), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(listOf(q.band, q.mode).filter { it.isNotBlank() }.joinToString(" "), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        val rst = listOf(q.rstSent, q.rstRcvd).filter { it.isNotBlank() }.joinToString(" / ")
                        val more = listOf(q.freqMhz, rst, q.name, q.qth, q.myCall).filter { it.isNotBlank() }.joinToString(" · ")
                        if (more.isNotEmpty()) Text(more, fontSize = 14.sp, lineHeight = 18.sp, color = x.muted)
                        if (q.comment.isNotBlank()) Text(q.comment, fontSize = 14.sp, lineHeight = 18.sp, color = x.muted)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(tr("Закрыть")) } },
    )
}
