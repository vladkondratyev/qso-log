package ru.r3xed.qsolog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp

/** "+" after the mode buttons: the modes that are off in the settings, for this contact only. [button] opens the list. */
@Composable
internal fun MoreModes(modes: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier, button: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        button { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { ModeItems(modes) { open = false; onPick(it) } }
    }
}

@Composable
internal fun ModeItems(modes: List<String>, onPick: (String) -> Unit) = modes.forEach { m ->
    DropdownMenuItem(text = { Text(m, fontFamily = Mono, fontSize = 18.sp) }, onClick = { onPick(m) })
}

/** The contest card's list of modes: those switched on, a line, the rest. */
@Composable
internal fun ContestModeItems(on: List<String>, more: List<String>, onPick: (String) -> Unit) {
    ModeItems(on, onPick)
    if (more.isNotEmpty()) { HorizontalDivider(); ModeItems(more, onPick) }
}
