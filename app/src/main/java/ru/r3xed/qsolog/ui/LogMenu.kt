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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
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
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.data.SheetSync
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.tr

/** The lines of the log's ⋮ menu. */
enum class LogMenuItem { CONTEST_MODE, AIR, EXCHANGE, MORE, CONTESTS, RIG, PROPAGATION, FT8, REMOTE, TRANSFER, SHEET, WIFI, AWARDS, HISTORY, REFERENCE, HELP, DONATE, SETTINGS }

/**
 * What the menu shows: never more than five lines on a level ([group] — the open group, null — the menu itself).
 * In CONTEST MODE only what a contest needs stays, the rest comes back when the mode is off. «Простой интерфейс» has
 * only the help group. The keys open the hidden sections all the same.
 */
fun logMenu(group: LogMenuItem?, simple: Boolean, contest: Boolean, rig: Boolean, sheet: Boolean, remote: Boolean): List<LogMenuItem> = when (group) {
    LogMenuItem.AIR -> listOfNotNull(LogMenuItem.RIG.takeIf { rig }, LogMenuItem.PROPAGATION, LogMenuItem.FT8, LogMenuItem.REMOTE)
    LogMenuItem.EXCHANGE -> listOfNotNull(LogMenuItem.TRANSFER, LogMenuItem.SHEET.takeIf { sheet }, LogMenuItem.WIFI, LogMenuItem.AWARDS, LogMenuItem.HISTORY)
    LogMenuItem.MORE -> listOfNotNull(LogMenuItem.TRANSFER, LogMenuItem.PROPAGATION, LogMenuItem.SHEET.takeIf { sheet }, LogMenuItem.REFERENCE, LogMenuItem.REMOTE.takeIf { remote })
    LogMenuItem.HELP -> listOf(LogMenuItem.REFERENCE, LogMenuItem.DONATE)
    else -> when {
        contest -> listOfNotNull(LogMenuItem.CONTEST_MODE, LogMenuItem.CONTESTS, LogMenuItem.RIG.takeIf { rig }, LogMenuItem.MORE, LogMenuItem.SETTINGS)
        simple -> listOfNotNull(LogMenuItem.TRANSFER, LogMenuItem.SHEET.takeIf { sheet }, LogMenuItem.HELP, LogMenuItem.RIG.takeIf { rig }, LogMenuItem.SETTINGS)
        else -> listOf(LogMenuItem.CONTEST_MODE, LogMenuItem.AIR, LogMenuItem.EXCHANGE, LogMenuItem.HELP, LogMenuItem.SETTINGS)
    }
}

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
    var group by remember { mutableStateOf<LogMenuItem?>(null) }
    val go = { open: () -> Unit -> close(); open() }
    Column(Modifier.fillMaxWidth()) {
        group?.let { g ->
            BackHandler { group = null }
            MenuRow(Icons.AutoMirrored.Filled.ArrowBack, groupTitle(g), iconText = tr("Назад"), bold = true) { group = null }
            HorizontalDivider()
        }
        val rig = vm.catConfig.enabled || vm.rig != null
        logMenu(group, vm.simpleUi, vm.contestMode, rig, SheetSync.isScriptUrl(vm.sheetUrl), vm.remoteAddress.isNotBlank()).forEach { item ->
            when (item) {
                // The whole row switches contest mode; the menu stays open and shows what the mode leaves.
                LogMenuItem.CONTEST_MODE -> MenuRow(
                    Icons.Filled.Flag, "CONTEST MODE", key = keyLabel(KeyAction.CONTEST_MODE, vm),
                    trailing = { Switch(checked = vm.contestMode, onCheckedChange = null) },
                ) { vm.toggleContestMode() }
                LogMenuItem.AIR -> GroupLine(Icons.Filled.Public, groupTitle(item), tr("Прохождение, FT8, удалённая станция")) { group = item }
                LogMenuItem.EXCHANGE -> GroupLine(Icons.Filled.ImportExport, groupTitle(item), tr("Экспорт, импорт, Wi-Fi, дипломы")) { group = item }
                LogMenuItem.MORE -> GroupLine(Icons.Filled.MoreHoriz, groupTitle(item), tr("Экспорт отчёта, прохождение, справка")) { group = item }
                LogMenuItem.HELP -> GroupLine(Icons.AutoMirrored.Filled.MenuBook, groupTitle(item), tr("Справка, поддержать проект")) { group = item }
                LogMenuItem.DONATE -> Line(Icons.Filled.FavoriteBorder, ru.r3xed.qsolog.Donate.title) { go { vm.showDonate = true } }
                LogMenuItem.CONTESTS -> Line(Icons.Filled.EmojiEvents, tr("Справочник контестов")) { go(vm::openContests) }
                LogMenuItem.RIG -> Line(Icons.Filled.Tune, tr("Пульт трансивера"), KeyAction.RIG_PANEL, vm) { go { vm.showRigPanel = true } }
                LogMenuItem.PROPAGATION -> Line(Icons.Filled.Public, tr("Прохождение"), KeyAction.PROPAGATION, vm) { go(vm::openPropagation) }
                LogMenuItem.FT8 -> Line(Icons.Filled.GraphicEq, "FT8 / FT4") { go { vm.screen = Screen.Ft8 } }
                LogMenuItem.REMOTE -> Line(Icons.Filled.Headphones, tr("Удалённая станция")) { go { vm.screen = Screen.Remote } }
                LogMenuItem.TRANSFER -> Line(Icons.Filled.ImportExport, tr("Экспорт и импорт…")) { go { vm.showTransfer = true } }
                LogMenuItem.SHEET -> MenuRow(
                    Icons.Filled.Sync, if (vm.sheetSyncing) tr("Синхронизация…") else tr("Синхронизировать"),
                    key = keyLabel(KeyAction.SYNC, vm), enabled = !vm.sheetSyncing,
                ) { go { vm.syncSheet() } }
                LogMenuItem.WIFI -> Line(Icons.Filled.Wifi, tr("Синхронизация по Wi-Fi…")) { go { vm.showLanSync = true } }
                LogMenuItem.AWARDS -> Line(Icons.Filled.EmojiEvents, tr("Дипломы"), KeyAction.AWARDS, vm) { go(vm::openAwards) }
                LogMenuItem.HISTORY -> MenuRow(
                    Icons.Filled.History, tr("История поиска"), key = keyLabel(KeyAction.HISTORY, vm),
                    // Only opens the screen: the history is switched on and off there, not by a switch hidden in a menu row.
                    trailing = { if (!vm.historyOn) Text(tr("выкл."), fontSize = 16.sp, color = LocalExtra.current.muted) },
                ) { go { vm.openHistory() } }
                LogMenuItem.REFERENCE -> Line(Icons.AutoMirrored.Filled.MenuBook, tr("Справка и калькуляторы"), KeyAction.REFERENCE, vm) { go { vm.openReference() } }
                LogMenuItem.SETTINGS -> Line(Icons.Filled.Settings, tr("Настройки"), KeyAction.SETTINGS, vm) { go { vm.openSettings() } }
            }
        }
    }
}

private fun groupTitle(g: LogMenuItem) = when (g) {
    LogMenuItem.AIR -> tr("Эфир")
    LogMenuItem.EXCHANGE -> tr("Журнал и обмен")
    LogMenuItem.HELP -> tr("Помощь")
    else -> tr("Ещё")
}

@Composable
private fun Line(icon: ImageVector, text: String, key: KeyAction? = null, vm: AppViewModel? = null, onClick: () -> Unit) =
    MenuRow(icon, text, key = if (key != null && vm != null) keyLabel(key, vm) else "", onClick = onClick)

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
            if (what != null) Text(what, fontSize = 16.sp, lineHeight = 20.sp, color = muted)
        }
        if (key.isNotEmpty()) Text(key, fontFamily = Mono, fontSize = 15.sp, color = muted)
        trailing?.invoke()
    }
}
