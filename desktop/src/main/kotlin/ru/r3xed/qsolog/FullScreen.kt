package ru.r3xed.qsolog

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import java.util.WeakHashMap

/** The full screen of the window in use (the log, the card, the cluster, the bandmap): the same key brings the window back. */
object FullScreen {
    /** Maximized before: it comes back maximized. */
    private val before = WeakHashMap<ComposeWindow, WindowPlacement>()

    /** Windows: Compose's full screen leaves the title bar there, so the frame is taken off here; its style and place before. */
    private class Frame(val style: Int, val place: WinUser.WINDOWPLACEMENT)
    private val frames = WeakHashMap<ComposeWindow, Frame>()

    fun toggleActive(state: AppState) {
        val w = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        // The palette and the dialogs are windows over the program's own one.
        (generateSequence(w) { it.owner }.firstOrNull { it is ComposeWindow } as? ComposeWindow)?.let { toggle(state, it) }
    }

    fun toggle(state: AppState, w: ComposeWindow) {
        if (IS_WINDOWS && runCatching { if (w in frames) leaveWindows(w) else { enterWindows(w); hint(state) } }.isSuccess) return
        if (w.placement == WindowPlacement.Fullscreen) {
            w.placement = before.remove(w) ?: WindowPlacement.Floating
        } else {
            before[w] = w.placement
            w.placement = WindowPlacement.Fullscreen
            hint(state)
        }
    }

    /** [w] fills the screen now: its place is not one to keep. */
    fun on(w: ComposeWindow) = w.placement == WindowPlacement.Fullscreen || w in frames

    fun on(ws: WindowState) = ws.placement == WindowPlacement.Fullscreen ||
        frames.keys.any { it.width == ws.size.width.value.toInt() && it.height == ws.size.height.value.toInt() }

    // Esc does not leave it: it closes the card and stops the telegraph.
    private fun hint(state: AppState) { KeyMap.chords(KeyAction.FULL_SCREEN).firstOrNull()?.let { state.say(tr("%s — вернуть окно", it.label(IS_MAC))) } }

    private fun enterWindows(w: ComposeWindow) {
        val u = User32.INSTANCE
        val h = HWND(Native.getComponentPointer(w))
        val f = Frame(u.GetWindowLong(h, WinUser.GWL_STYLE), WinUser.WINDOWPLACEMENT())
        val m = WinUser.MONITORINFO()
        check(u.GetWindowPlacement(h, f.place).booleanValue() && u.GetMonitorInfo(u.MonitorFromWindow(h, WinUser.MONITOR_DEFAULTTONEAREST), m).booleanValue())
        frames[w] = f
        u.SetWindowLong(h, WinUser.GWL_STYLE, f.style and (WinUser.WS_CAPTION or WinUser.WS_THICKFRAME).inv())
        val r = m.rcMonitor
        u.SetWindowPos(h, null, r.left, r.top, r.right - r.left, r.bottom - r.top, WinUser.SWP_NOZORDER or WinUser.SWP_NOOWNERZORDER or WinUser.SWP_FRAMECHANGED)
    }

    private fun leaveWindows(w: ComposeWindow) {
        val f = frames.remove(w) ?: return
        val u = User32.INSTANCE
        val h = HWND(Native.getComponentPointer(w))
        u.SetWindowLong(h, WinUser.GWL_STYLE, f.style)
        u.SetWindowPlacement(h, f.place)
        u.SetWindowPos(h, null, 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or WinUser.SWP_NOZORDER or WinUser.SWP_NOOWNERZORDER or WinUser.SWP_FRAMECHANGED)
    }
}
