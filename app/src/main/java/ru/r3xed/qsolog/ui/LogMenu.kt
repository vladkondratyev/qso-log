package ru.r3xed.qsolog.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.menu.MenuEntry
import ru.r3xed.qsolog.menu.MenuFn
import ru.r3xed.qsolog.menu.MenuLayout
import ru.r3xed.qsolog.tr

/**
 * What the menu shows: the user's own arrangement or the usual one, never more than five lines on a level there. In
 * CONTEST MODE only what a contest needs stays, the rest comes back when the mode is off. The keys open the hidden
 * sections all the same.
 */
fun logMenu(layout: MenuLayout, contest: Boolean): List<MenuEntry> =
    if (!contest) layout.entries
    else listOf(MenuEntry("contest"), MenuEntry("contests"), MenuEntry("rig"), MenuEntry(MORE, items = listOf("transfer", "propagation", "satellites", "sheet", "reference", "remote").map { MenuEntry(it) }), MenuEntry(MenuFn.SETTINGS))

private const val MORE = "more"

/**
 * The ⋮ menu over the log: the whole width of the phone from [top] (px on the screen, the bottom of its button) down, everything
 * else dimmed. A tap outside closes it. A tablet or a phone on its side gets it at the right edge, not stretched.
 */
@Composable
fun LogMenuWindow(vm: AppViewModel, top: Int, close: () -> Unit) {
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Where the dialog's own window begins: under the status bar on some Androids, at the very top on others.
        var windowTop by remember { mutableStateOf(0) }
        Box(
            Modifier.fillMaxSize().onGloballyPositioned { windowTop = it.positionOnScreen().y.toInt() }.clickable(remember { MutableInteractionSource() }, indication = null, onClick = close)
                .padding(top = with(LocalDensity.current) { (top - windowTop).coerceAtLeast(0).toDp() } + 6.dp).navigationBarsPadding(),
            contentAlignment = Alignment.TopEnd,
        ) {
            // pointerInput: a tap between the lines is not a tap outside.
            Surface(Modifier.widthIn(max = 600.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }, color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { LogMenu(vm, close) }
            }
        }
    }
}

/** The content of the ⋮ menu: a group opens in the same window, its first line and "Back" lead up again. */
@Composable
private fun LogMenu(vm: AppViewModel, close: () -> Unit) {
    var group by remember { mutableStateOf<String?>(null) }
    val top = logMenu(vm.menuNow, vm.contestMode)
    val open = top.firstOrNull { it.isGroup && it.id == group }
    // Hidden until its feature is set up: «Пульт» without CAT; the remote station among the contest's few lines.
    fun shown(e: MenuEntry) = vm.lackOf(e.id) == null && !(vm.contestMode && e.id == "remote" && vm.remoteAddress.isBlank())
    Column(Modifier.fillMaxWidth()) {
        if (open != null) {
            BackHandler { group = null }
            MenuRow(Icons.AutoMirrored.Filled.ArrowBack, groupTitle(open), iconText = tr("Назад"), bold = true) { group = null }
            HorizontalDivider()
        }
        (open?.items ?: top).filter(::shown).forEach { e ->
            val go = { close(); vm.runFn(e.id) }
            val key = KEYS[e.id]?.let { keyLabel(it, vm) }.orEmpty()
            val icon = if (e.id == MORE) Icons.Filled.MoreHoriz else menuIcon(e.id)
            when {
                e.isGroup -> e.items!!.filter(::shown).let { inside ->
                    if (inside.isNotEmpty()) GroupLine(icon, groupTitle(e), groupAbout(e, inside)) { group = e.id }
                }
                // The whole row switches contest mode; the menu stays open and shows what the mode leaves.
                e.id == "contest" -> MenuRow(icon, e.title, key = key, trailing = { Switch(checked = vm.contestMode, onCheckedChange = null) }) { group = null; vm.toggleContestMode() }
                e.id == "sheet" -> MenuRow(icon, if (vm.sheetSyncing) tr("Синхронизация…") else e.title, key = key, enabled = !vm.sheetSyncing, onClick = go)
                // Only opens the screen: the history is switched on and off there, not by a switch hidden in a menu row.
                e.id == "history" -> MenuRow(
                    icon, e.title, key = key, trailing = { if (!vm.historyOn) Text(tr("выкл."), fontSize = 16.sp, color = LocalExtra.current.muted) }, onClick = go,
                )
                else -> MenuRow(icon, e.title, key = key, onClick = go)
            }
        }
    }
}

private fun groupTitle(g: MenuEntry) = if (g.id == MORE) tr("Ещё") else g.title

/** What is in a group, in a line under its name: the usual words, or the first lines of one arranged by the user. */
private fun groupAbout(g: MenuEntry, shown: List<MenuEntry>): String {
    val usual = MenuLayout.usual(phone = true, simple = false).entries.firstOrNull { it.id == g.id }?.items
    return when {
        g.id == MORE -> tr("Экспорт отчёта, прохождение, справка")
        usual != g.items -> shown.take(3).joinToString(", ") { it.title.trimEnd('…') }
        g.id == "air" -> tr("Прохождение, FT8, удалённая станция")
        g.id == "exchange" -> tr("Экспорт, импорт, Wi-Fi, дипломы")
        else -> tr("Справка, поддержать проект")
    }
}

private val KEYS = mapOf(
    "contest" to KeyAction.CONTEST_MODE, "rig" to KeyAction.RIG_PANEL, "propagation" to KeyAction.PROPAGATION, "sheet" to KeyAction.SYNC,
    "awards" to KeyAction.AWARDS, "history" to KeyAction.HISTORY, "reference" to KeyAction.REFERENCE, MenuFn.SETTINGS to KeyAction.SETTINGS,
    "dashboard" to KeyAction.DASHBOARD, "map" to KeyAction.MAP, "dx" to KeyAction.DX_CLUSTER, "online" to KeyAction.ONLINE_LOGS,
    "backup" to KeyAction.BACKUP, "station" to KeyAction.NEXT_STATION, "nextrig" to KeyAction.NEXT_RIG, "satellites" to KeyAction.SATELLITES,
)

@Composable
private fun GroupLine(icon: ImageVector, text: String, what: String, onClick: () -> Unit) =
    MenuRow(icon, text, what, trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(30.dp)) }, onClick = onClick)

/** The key of a menu line, only while a keyboard is attached. */
private fun keyLabel(key: KeyAction, vm: AppViewModel) = if (vm.hardKeyboard) KeyMap.label(key, false) else ""

/**
 * A line of the ⋮ menu, as large as a contact in the log under it (Material's own menu line is 48 dp and at most
 * 280 dp wide): a long title or a large system font wraps instead of being cut.
 */
@Composable
private fun MenuRow(
    icon: ImageVector,
    text: String,
    what: String? = null,
    key: String = "",
    iconText: String? = null,
    bold: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val muted = LocalExtra.current.muted
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, iconText, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(text, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
            if (what != null) Text(what, fontSize = 16.sp, lineHeight = 20.sp, color = muted, maxLines = 2)
        }
        if (key.isNotEmpty()) Text(key, fontFamily = Mono, fontSize = 15.sp, color = muted)
        trailing?.invoke()
    }
}
