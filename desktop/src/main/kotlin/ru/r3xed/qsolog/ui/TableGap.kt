package ru.r3xed.qsolog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.tr

/** The margin around the text of the table log, % of the letter's size: from next to nothing to half a letter. */
object TableGap {
    const val DEFAULT = 15
    const val MAX = 50
    const val STEP = 5

    /** The letters of a row and the height of their line: tight, the air around them is the margin's alone. */
    val FONT = 14.sp
    val LINE = 17.sp

    fun of(percent: Int): Int = (Math.round(percent / STEP.toFloat()) * STEP).coerceIn(0, MAX)

    /** Above and below the text. */
    @Composable
    fun vertical(percent: Int): Dp = with(LocalDensity.current) { FONT.toDp() } * (percent / 100f)

    /** Left and right of it: never less than 2 dp, or the neighbouring columns would run together. */
    @Composable
    fun horizontal(percent: Int): Dp = maxOf(2.dp, vertical(percent))
}

/** «Отступы в таблице»: − and + a step at a time, or the slider. */
@Composable
fun TableGapPicker(percent: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalIconButton(onClick = { onChange(percent - TableGap.STEP) }, enabled = percent > 0) {
            Icon(Icons.Filled.Remove, tr("Меньше отступ"))
        }
        Text("$percent%", fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
        FilledTonalIconButton(onClick = { onChange(percent + TableGap.STEP) }, enabled = percent < TableGap.MAX) {
            Icon(Icons.Filled.Add, tr("Больше отступ"))
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { v -> TableGap.of(Math.round(v)).let { if (it != percent) onChange(it) } },
            valueRange = 0f..TableGap.MAX.toFloat(),
            steps = TableGap.MAX / TableGap.STEP - 1,
            modifier = Modifier.weight(1f),
        )
    }
}
