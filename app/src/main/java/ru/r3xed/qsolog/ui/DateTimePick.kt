package ru.r3xed.qsolog.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import ru.r3xed.qsolog.data.DateTimeInput
import ru.r3xed.qsolog.tr
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** The date chosen in a calendar or the time on a clock face, from what the field [value] has now (else the current UTC). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateTimePick(value: String, date: Boolean, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val today = LocalDate.now(ZoneOffset.UTC)
    if (date) {
        val start = DateTimeInput.parseDate(value, today)?.takeIf { it.year in 1900..2100 } ?: today
        val state = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))) }
                    onDismiss()
                }) { Text(tr("Готово")) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
        ) { DatePicker(state, title = { Text(tr("Дата UTC"), modifier = Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    } else {
        val start = DateTimeInput.parseTime(value) ?: LocalTime.now(ZoneOffset.UTC)
        val state = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    onPick(LocalTime.of(state.hour, state.minute).format(DateTimeFormatter.ofPattern("HH:mm")))
                    onDismiss()
                }) { Text(tr("Готово")) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
            text = { Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) { TimePicker(state) } },
        )
    }
}

/** A long press anywhere on a text field, before the field itself makes a selection of it. */
internal fun Modifier.onFieldLongPress(action: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val held = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis - 50) { waitForUpOrCancellation(PointerEventPass.Initial) }
            false
        } catch (e: androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException) {
            true
        }
        if (!held) return@awaitEachGesture
        action()
        do {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            e.changes.forEach { it.consume() }
        } while (e.changes.any { it.pressed })
    }
}
