package ru.r3xed.qsolog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.cat.RigMeterScale
import ru.r3xed.qsolog.cat.RigState
import kotlin.math.cos
import kotlin.math.sin

private val BEZEL = Color(0xFF2A2724)

/**
 * A meter with a needle, as on a radio's front panel (and SDR Console): the S scale on receive (S1–S9 black,
 * +20…+60 red), the needle on the power scale on transmit. The needle rises fast and falls slowly, like a real one.
 * "Вид → Стрелочный S-метр"; the bars stay the default.
 */
@Composable
fun AnalogSMeter(s: RigState, modifier: Modifier = Modifier) {
    // The colours of the user's theme; the app's own face is cream, a little darker below, its red deeper than the bars'.
    val x = LocalExtra.current
    val face = x.meterFace
    val faceBottom = if (face == Color(0xFFF7EED2)) Color(0xFFE6D6A6) else lerp(face, Color.Black, 0.1f)
    val ink = x.meterInk
    val red = if (x.meterHigh == Color(0xFFD9473A)) Color(0xFFC62828) else x.meterHigh
    val tx = s.tx == true
    val target = if (tx) ((s.powerPct ?: 0) / 100f) else s.sDb?.let { RigMeterScale.sPosition(it) } ?: 0f
    val needle = remember { Animatable(0f) }
    LaunchedEffect(target) {
        val t = target.coerceIn(0f, 1f)
        // Attack ~80 ms, decay ~600 ms.
        needle.animateTo(t, tween(if (t > needle.value) 80 else 600, easing = LinearEasing))
    }
    val measurer = rememberTextMeasurer()
    val reading = if (tx) "TX " + (s.powerPct?.let { "$it%" } ?: "") + (s.swr?.let { "  SWR " + CatFormat.swr(it) } ?: "")
    else s.sDb?.let { CatFormat.sMeter(it) } ?: "—"
    Canvas(modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(16.dp))) {
        val w = size.width
        val h = size.height
        drawRect(BEZEL)
        val pad = 6.dp.toPx()
        val faceH = h - 30.dp.toPx()
        drawRoundRect(
            Brush.verticalGradient(listOf(face, faceBottom), startY = pad, endY = faceH),
            topLeft = Offset(pad, pad), size = androidx.compose.ui.geometry.Size(w - 2 * pad, faceH - pad),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
        )
        // The pivot sits below the face: only the upper part of the arc is seen.
        val span = 110.0 // degrees of the whole scale
        val half = Math.toRadians(span / 2)
        // As wide as the face allows, with the ends of the arc still above the lower strip.
        // The inner (power) arc ends lowest: its ends and labels stay 16 dp above the strip.
        val innerGap = 34.dp.toPx()
        val r = minOf(
            (w * 0.40f / sin(half)).toFloat(),
            ((faceH - 16.dp.toPx() - pad - 30.dp.toPx() - innerGap * cos(half)) / (1 - cos(half))).toFloat(),
        )
        val pivot = Offset(w / 2, pad + 30.dp.toPx() + r)
        fun angle(p: Float) = Math.toRadians(-90.0 - span / 2 + span * p)
        fun at(p: Float, radius: Float) = Offset(pivot.x + (radius * cos(angle(p))).toFloat(), pivot.y + (radius * sin(angle(p))).toFloat())
        val s9 = RigMeterScale.sPosition(54)
        // The S arc: black to S9, red past it; the power arc inside.
        arc(pivot, r, angle(0f), angle(s9), ink, 2.dp.toPx())
        arc(pivot, r, angle(s9), angle(1f), red, 5.dp.toPx())
        val inner = r - innerGap
        arc(pivot, inner, angle(0f), angle(1f), ink.copy(alpha = 0.6f), 1.5f.dp.toPx())
        val big = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink)
        // S1…S9 every S-unit (6 dB), labels on the odd ones; +10…+60 every 10 dB.
        for (u in 1..9) {
            val p = RigMeterScale.sPosition(u * 6)
            val long = u % 2 == 1
            drawLine(ink, at(p, r), at(p, r + (if (long) 9 else 5).dp.toPx()), 2.dp.toPx())
            if (long) label(measurer, u.toString(), at(p, r + 18.dp.toPx()), big)
        }
        for (db in listOf(10, 20, 30, 40, 50, 60)) {
            val p = RigMeterScale.sPosition(54 + db)
            val long = db % 20 == 0
            drawLine(red, at(p, r), at(p, r + (if (long) 9 else 5).dp.toPx()), 2.dp.toPx())
            if (long) label(measurer, "+$db", at(p, r + 18.dp.toPx()), big.copy(color = red))
        }
        label(measurer, "S", at(-0.06f, r + 4.dp.toPx()), big.copy(fontSize = 15.sp))
        val small = TextStyle(fontSize = 10.sp, color = ink.copy(alpha = 0.75f))
        for (pct in listOf(0, 25, 50, 75, 100)) {
            val p = pct / 100f
            drawLine(ink.copy(alpha = 0.6f), at(p, inner), at(p, inner - 5.dp.toPx()), 1.5f.dp.toPx())
            label(measurer, pct.toString(), at(p, inner - 13.dp.toPx()), small)
        }
        label(measurer, "PWR %", at(0.5f, inner - 32.dp.toPx()), small)
        // The needle with its shadow, from under the face to past the arc.
        val v = needle.value
        val tip = at(v, r + 6.dp.toPx())
        val base = at(v, r * 0.18f)
        drawLine(Color.Black.copy(alpha = 0.18f), base + Offset(3f, 3f), tip + Offset(3f, 3f), 2.5f.dp.toPx(), StrokeCap.Round)
        drawLine(if (tx) red else ink, base, tip, 2.dp.toPx(), StrokeCap.Round)
        // The bezel's lower strip covers the pivot and carries the reading.
        drawRect(BEZEL, topLeft = Offset(0f, faceH), size = androidx.compose.ui.geometry.Size(w, h - faceH))
        val text = measurer.measure(reading, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF2E3B3), fontFamily = Mono))
        drawText(text, topLeft = Offset(w - pad - 8.dp.toPx() - text.size.width, faceH + (h - faceH - text.size.height) / 2))
        val name = measurer.measure("SIGNAL", TextStyle(fontSize = 11.sp, color = Color(0xFFB9AE90), letterSpacing = 2.sp))
        drawText(name, topLeft = Offset(pad + 8.dp.toPx(), faceH + (h - faceH - name.size.height) / 2))
    }
}

private fun DrawScope.arc(c: Offset, r: Float, from: Double, to: Double, color: Color, width: Float) {
    drawArc(
        color, Math.toDegrees(from).toFloat(), Math.toDegrees(to - from).toFloat(), useCenter = false,
        topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r), style = Stroke(width),
    )
}

private fun DrawScope.label(m: androidx.compose.ui.text.TextMeasurer, t: String, center: Offset, style: TextStyle) {
    val l = m.measure(t, style)
    drawText(l, topLeft = Offset(center.x - l.size.width / 2, center.y - l.size.height / 2))
}
