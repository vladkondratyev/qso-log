package ru.r3xed.qsolog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The windows' places and sizes kept between runs: "window_<name>" = "x,y,width,height,maximized" (this computer only,
 * the settings sync leaves "window_" keys alone). A maximized window keeps the place it had before, to come back to.
 */
object WindowPlaces {
    private class Place(val x: Int, val y: Int, val w: Int, val h: Int, val max: Boolean)

    private fun parse(s: String): Place? {
        val p = s.split(',').map { it.trim() }
        if (p.size < 4) return null
        val n = p.take(4).map { it.toIntOrNull() ?: return null }
        if (n[2] < 200 || n[3] < 150) return null
        return Place(n[0], n[1], n[2], n[3], p.getOrNull(4) == "1")
    }

    /** The window's title bar is on one of the screens now (a monitor unplugged since takes it back to the middle). */
    private fun onScreen(p: Place): Boolean = runCatching {
        val bar = Rectangle(p.x + 40, p.y, (p.w - 80).coerceAtLeast(40), 30)
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { it.defaultConfiguration.bounds.intersects(bar) }
    }.getOrDefault(true)

    fun stateFor(saved: String, width: Dp, height: Dp, centered: Boolean): WindowState {
        val p = parse(saved)?.takeIf(::onScreen)
            ?: return WindowState(
                size = DpSize(width, height),
                position = if (centered) WindowPosition(Alignment.Center) else WindowPosition.PlatformDefault,
            )
        return WindowState(
            placement = if (p.max) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = WindowPosition(p.x.dp, p.y.dp),
            size = DpSize(p.w.dp, p.h.dp),
        )
    }

    /** The kept place as a rectangle, null when nothing is kept. */
    fun awtBounds(saved: String): Rectangle? = parse(saved)?.let { Rectangle(it.x, it.y, it.w, it.h) }

    /** What to keep for an AWT [w] as it is now; a maximized one keeps the place it had before ([was]). */
    fun awtText(w: java.awt.Window, was: String): String? {
        if (!w.isShowing) return null
        if (w is java.awt.Frame && w.extendedState and java.awt.Frame.MAXIMIZED_BOTH != 0) {
            val p = parse(was) ?: return null
            return "${p.x},${p.y},${p.w},${p.h},1"
        }
        val b = w.bounds
        // Full screen is not a place: the window's own one stays kept.
        if ((w as? androidx.compose.ui.awt.ComposeWindow)?.let(FullScreen::on) == true) return null
        if (b.width < 200 || b.height < 150) return null
        return "${b.x},${b.y},${b.width},${b.height},0"
    }

    /** What to keep for [ws]; null while it has no place of its own yet. [was] — the kept text, for a maximized one. */
    fun text(ws: WindowState, was: String): String? {
        // Full screen is not a place: the window's own one stays kept.
        if (FullScreen.on(ws)) return was.ifBlank { null }
        if (ws.placement != WindowPlacement.Floating) {
            val p = parse(was) ?: return null
            return "${p.x},${p.y},${p.w},${p.h},1"
        }
        val pos = ws.position as? WindowPosition.Absolute ?: return null
        val w = ws.size.width.value.takeIf { it.isFinite() } ?: return null
        val h = ws.size.height.value.takeIf { it.isFinite() } ?: return null
        return String.format(Locale.ROOT, "%d,%d,%d,%d,0", pos.x.value.roundToInt(), pos.y.value.roundToInt(), w.roundToInt(), h.roundToInt())
    }
}

/**
 * Keeps [window]'s place from the window itself, besides its WindowState: a window resized but never moved has no
 * absolute position in the state, and its size went unkept (the card's window came back at its first size). Also sets
 * its [min] size and gives it the kept size again once that is set: a size given before it may have been cut.
 */
fun keepPlace(state: AppState, name: String, window: java.awt.Window, min: java.awt.Dimension) {
    window.minimumSize = min
    WindowPlaces.awtBounds(state.windowPlace(name))?.let { r ->
        if (window is java.awt.Frame && window.extendedState and java.awt.Frame.MAXIMIZED_BOTH != 0) return@let
        if (window.width != r.width || window.height != r.height) window.setSize(maxOf(r.width, min.width), maxOf(r.height, min.height))
    }
    var job: javax.swing.Timer? = null
    val save = {
        job?.stop()
        job = javax.swing.Timer(500) { WindowPlaces.awtText(window, state.windowPlace(name))?.let { state.keepWindowText(name, it) } }.apply { isRepeats = false; start() }
    }
    window.addComponentListener(object : java.awt.event.ComponentAdapter() {
        override fun componentResized(e: java.awt.event.ComponentEvent) = save()
        override fun componentMoved(e: java.awt.event.ComponentEvent) = save()
    })
}

/** A window whose place and size [state] keeps under [name]; first time — [width]×[height], in the middle if [centered]. */
@Composable
fun rememberKeptWindow(state: AppState, name: String, width: Dp, height: Dp, centered: Boolean = false): WindowState {
    val ws = remember { WindowPlaces.stateFor(state.windowPlace(name), width, height, centered) }
    LaunchedEffect(ws) {
        // Kept once the dragging rests, not at every step of it; closing the program keeps it at once (keepWindow).
        snapshotFlow { Triple(ws.position, ws.size, ws.placement) }.collectLatest {
            delay(500)
            state.keepWindow(name, ws)
        }
    }
    return ws
}
