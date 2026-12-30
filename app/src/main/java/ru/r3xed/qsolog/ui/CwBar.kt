package ru.r3xed.qsolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.cw.CwState
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.tr

/** A message's button: "F1 CQ" — the user's name of it, else the first word of the message ({CALL} → CALL). */
internal fun cwButton(i: Int, message: String, name: String = ""): String {
    val key = KeyMap.chords(KeyAction.entries.first { it.cwMessage == i }).firstOrNull()?.label(false)
    val word = ru.r3xed.qsolog.cw.CwConfig.buttonText(name, message)
    return listOfNotNull(key, word.ifBlank { null }).joinToString(" ")
}

/**
 * The telegraph messages of the card, as buttons (a phone without a keyboard): shown while the card is in CW and the
 * key line is on. While a message goes out, its text with the sent part marked, and Stop.
 */
@Composable
fun CwBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    if (!vm.cwActive) return
    // Keyed by hand from an external keyboard (CW settings → «Ключ на внешней клавиатуре»): the letters, newest at the end.
    var keyed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(vm.cwConfig.keyMode) {
        while (vm.cwConfig.keyMode != ru.r3xed.qsolog.cw.CwKeyMode.OFF) {
            keyed = vm.cwTapeNow()
            kotlinx.coroutines.delay(150)
        }
    }
    // The hand keyer stops, and its letters are forgotten, with the bar (the card closed or no longer in CW).
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.closeCwHand(); vm.closeCwLive() } }
    val x = LocalExtra.current
    val st = vm.cwState
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CW", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
            IconButton(onClick = { vm.changeCwSpeed(-2) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.Remove, tr("Медленнее")) }
            Text(tr("%s WPM", vm.cwConfig.wpm), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            IconButton(onClick = { vm.changeCwSpeed(2) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.Add, tr("Быстрее")) }
            when {
                // The live line shows what goes out itself.
                vm.cwLiveOpen && st !is CwState.Failed -> Text("", Modifier.weight(1f))
                st is CwState.Sending -> Text(
                    st.text.substring(0, st.done.coerceAtMost(st.text.length)).lowercase() + st.text.substring(st.done.coerceAtMost(st.text.length)),
                    fontFamily = Mono, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                st is CwState.Failed -> Text(st.message, color = MaterialTheme.colorScheme.error, fontSize = 14.sp, maxLines = 2, modifier = Modifier.weight(1f))
                else -> Text("", Modifier.weight(1f))
            }
            if (st is CwState.Sending) IconButton(onClick = vm::stopCw) { Icon(Icons.Filled.Stop, tr("Остановить передачу"), tint = MaterialTheme.colorScheme.error) }
            // The live line (GitHub #13): typed letters go on the air at once.
            IconButton(onClick = vm::toggleCwLive, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Keyboard,
                    if (vm.cwLiveOpen) tr("Закрыть живую передачу") else tr("Живая передача с клавиатуры"),
                    tint = if (vm.cwLiveOpen) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Unspecified,
                )
            }
        }
        if (vm.cwLiveOpen) CwLiveRow(vm)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.cwMessages.forEachIndexed { i, m ->
                if (m.isBlank()) return@forEachIndexed
                Text(
                    cwButton(i, m, vm.cwNames.getOrNull(i).orEmpty()), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1,
                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).background(x.field)
                        .clickable(onClickLabel = vm.cwText(i)) { vm.sendCw(i) }.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
        // The tape appears once the key is worked in this card: each letter over its dots and dashes, the newest at the right.
        if (keyed.isNotBlank()) {
            val scroll = rememberScrollState()
            androidx.compose.runtime.LaunchedEffect(keyed) { scroll.animateScrollTo(scroll.maxValue) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(x.field)
                    .horizontalScroll(scroll).padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                keyed.takeLast(80).forEach { c ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(c.toString(), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            ru.r3xed.qsolog.morse.MorseCode.code(c)?.replace('-', '–')?.replace('.', '·').orEmpty(),
                            fontFamily = Mono, fontSize = 11.sp, color = x.muted,
                        )
                    }
                }
            }
        }
    }
}

/** The live line: what is typed goes out letter by letter; the sent part is dimmed, Backspace takes back a waiting letter. */
@Composable
private fun CwLiveRow(vm: AppViewModel) {
    val x = LocalExtra.current
    var sent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            sent = vm.cwLiveSent()
            kotlinx.coroutines.delay(80)
        }
    }
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val text = vm.cwLiveText
    val muted = x.muted
    // Read here, not in the field: a new count must redraw the line.
    val out = sent
    val shown = androidx.compose.ui.text.input.VisualTransformation { t ->
        val n = out.coerceIn(0, t.text.length)
        androidx.compose.ui.text.input.TransformedText(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = muted))
                append(t.text.substring(0, n))
                pop()
                append(t.text.substring(n))
            },
            androidx.compose.ui.text.input.OffsetMapping.Identity,
        )
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(x.field).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (text.isEmpty()) Text(tr("Печатайте — буквы сразу уходят в эфир"), color = x.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.foundation.text.BasicTextField(
                value = androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(text.length)),
                onValueChange = { vm.cwLiveInput(it.text) },
                singleLine = true,
                visualTransformation = shown,
                // No suggestions or word guessing: each letter must reach the line as it is typed.
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        IconButton(onClick = { vm.closeCwLive(stop = true) }) { Icon(Icons.Filled.Stop, tr("Остановить и закрыть"), tint = MaterialTheme.colorScheme.error) }
    }
}
