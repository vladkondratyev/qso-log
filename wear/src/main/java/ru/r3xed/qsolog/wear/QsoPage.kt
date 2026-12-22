package ru.r3xed.qsolog.wear

import android.app.Activity
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.data.Air
import ru.r3xed.qsolog.data.SpokenCall
import ru.r3xed.qsolog.data.WatchAnswer
import ru.r3xed.qsolog.data.WatchQso
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.tr
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

private val DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneOffset.UTC)
private const val KEY = "call"

/** The last contacts and a new one by voice: dictated, shown, and logged only when confirmed. */
@Composable
internal fun QsoPage(shown: Boolean) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var heard by remember { mutableStateOf<List<String>>(emptyList()) }
    var answer by remember { mutableStateOf<WatchAnswer?>(null) }
    var note by remember { mutableStateOf("") }
    var waiting by remember { mutableStateOf(0) }
    LaunchedEffect(shown, note) { if (shown) waiting = withContext(Dispatchers.IO) { Store.waiting(c) } }
    DisposableEffect(Unit) {
        val l = MessageClient.OnMessageReceivedListener { m -> if (m.path == "/call" && heard.isNotEmpty()) WatchAnswer.decode(String(m.data))?.let { answer = it } }
        val client = Wearable.getMessageClient(c)
        client.addListener(l)
        onDispose { client.removeListener(l) }
    }
    fun take(texts: List<String>) {
        if (texts.isEmpty()) return
        note = ""
        heard = texts
        answer = null
        scope.launch {
            val near = withContext(Dispatchers.IO) { Store.ask(c, "/heard", texts.joinToString("\n")) }
            // The phone knows the log and the radio; without it the watch decides by itself, on the last contact's frequency.
            if (near) repeat(20) { if (answer == null) delay(100) }
            if (answer == null) {
                val q = (Store.air ?: Air()).last.firstOrNull()
                answer = WatchAnswer(SpokenCall.candidates(texts).firstOrNull().orEmpty(), freq = q?.freq.orEmpty(), band = q?.band.orEmpty(), mode = q?.mode.orEmpty().ifBlank { "SSB" })
            }
        }
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) take(r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty())
    }
    val keys = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.let { RemoteInput.getResultsFromIntent(it) }?.getCharSequence(KEY)?.toString()?.takeIf { it.isNotBlank() }?.let { take(listOf(it)) }
    }
    fun type() {
        val input = arrayOf(RemoteInput.Builder(KEY).setLabel(tr("Позывной")).build())
        runCatching { keys.launch(Intent("android.support.wearable.input.action.REMOTE_INPUT").putExtra("android.support.wearable.input.extra.REMOTE_INPUTS", input)) }
            .onFailure { note = tr("На часах нет клавиатуры") }
    }
    fun speak() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5).putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Позывной по буквам"))
        runCatching { speech.launch(i) }.onFailure { type() }
    }
    fun send(call: String) {
        val a = answer ?: return
        val q = WatchQso(UUID.randomUUID().toString(), System.currentTimeMillis(), call, a.freq, a.band.ifBlank { a.freq.toDoubleOrNull()?.let(::bandForFreq).orEmpty() }, a.mode, heard.firstOrNull().orEmpty())
        heard = emptyList()
        answer = null
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Store.log(c, q) }
            note = if (!ok) tr("Не записано: нет связи с сервисами Google") else if (call.isBlank()) tr("Отправлено на телефон") else tr("%s записан", call)
        }
    }

    val a = answer
    if (heard.isEmpty()) {
        Title(if (BuildConfig.VOICE_TRIAL) tr("Проба диктовки") else tr("Последние связи"))
        if (BuildConfig.VOICE_TRIAL) Text(score(c), fontSize = 14.sp)
        else {
            val last = (Store.air ?: Air()).last
            if (last.isEmpty()) Text(tr("Здесь появятся последние связи с телефона."), fontSize = 12.sp, color = MUTED, textAlign = TextAlign.Center)
            last.forEach { q ->
                Text(q.call, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
                Text(listOf(HM.format(Instant.ofEpochMilli(q.timeUtc)), q.band, if (q.swl) "SWL" else q.mode).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 11.sp, color = MUTED)
            }
        }
        val line = note.ifBlank { if (waiting > 0) tr("Ждут телефон: %s", waiting) else "" }
        if (line.isNotBlank()) Text(line, fontSize = 11.sp, color = ACCENT, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("Голосом")) { speak() }
            Pill("ABC") { type() }
        }
        return
    }
    if (a == null) { Text(tr("Разбираю…"), fontSize = 14.sp, color = MUTED); return }
    if (a.call.isBlank()) {
        Title(tr("Не разобрал"))
        Text("«" + heard.first() + "»", fontSize = 13.sp, color = MUTED, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
    } else {
        Text(a.call, fontSize = if (a.call.length > 8) 22.sp else 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
        if (a.name.isNotBlank()) Text(a.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (BuildConfig.VOICE_TRIAL) Text("«" + heard.first() + "»", fontSize = 11.sp, color = MUTED, textAlign = TextAlign.Center, maxLines = 2)
        else Text(listOf(a.freq.ifBlank { a.band }, a.mode).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 13.sp, color = MUTED)
        if (a.count > 0) Text(tr("Повтор: %s", DAY.format(Instant.ofEpochMilli(a.lastMs))), fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFFF0B429))
    }
    Spacer(Modifier.height(6.dp))
    if (BuildConfig.VOICE_TRIAL) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill(tr("Верно")) { mark(c, true); heard = emptyList() }
        Pill(tr("Неверно")) { mark(c, false); heard = emptyList() }
    } else {
        if (a.call.isNotBlank()) Pill(tr("Записать")) { send(a.call) } else Pill(tr("На телефон")) { send("") }
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Pill(tr("Ещё раз")) { speak() }
            Pill("ABC") { type() }
            Pill("✕") { heard = emptyList() }
        }
    }
}

private fun trial(c: Context) = c.getSharedPreferences("trial", Context.MODE_PRIVATE)

/** The last twenty answers as "1" and "0". */
private fun mark(c: Context, ok: Boolean) = trial(c).edit().putString("marks", (trial(c).getString("marks", "").orEmpty() + if (ok) "1" else "0").takeLast(20)).commit()

private fun score(c: Context): String = trial(c).getString("marks", "").orEmpty().let { m -> tr("Верно %s из %s", m.count { it == '1' }, m.length) }
