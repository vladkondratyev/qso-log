package ru.r3xed.qsolog.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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

/** The content of the ⋮ menu: a group opens in the same window, its first line and "Back" lead up again. */
@Composable
fun LogMenu(vm: AppViewModel, close: () -> Unit) {
    var group by remember { mutableStateOf<LogMenuItem?>(null) }
    val go = { open: () -> Unit -> close(); open() }
    Column {
        group?.let { g ->
            BackHandler { group = null }
            DropdownMenuItem(
                text = { Text(groupTitle(g), fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) },
                onClick = { group = null },
            )
            HorizontalDivider()
        }
        val rig = vm.catConfig.enabled || vm.rig != null
        logMenu(group, vm.simpleUi, vm.contestMode, rig, SheetSync.isScriptUrl(vm.sheetUrl), vm.remoteAddress.isNotBlank()).forEach { item ->
            when (item) {
                // The whole row switches contest mode; the menu stays open and shows what the mode leaves.
                LogMenuItem.CONTEST_MODE -> DropdownMenuItem(
                    text = { MenuText("CONTEST MODE", KeyMap.label(KeyAction.CONTEST_MODE, false), vm.hardKeyboard) },
                    leadingIcon = { Icon(Icons.Filled.Flag, null) },
                    trailingIcon = { Switch(checked = vm.contestMode, onCheckedChange = null) },
                    onClick = { vm.toggleContestMode() },
                )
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
                LogMenuItem.SHEET -> DropdownMenuItem(
                    text = { MenuText(if (vm.sheetSyncing) tr("Синхронизация…") else tr("Синхронизировать"), KeyMap.label(KeyAction.SYNC, false), vm.hardKeyboard) },
                    leadingIcon = { Icon(Icons.Filled.Sync, null) },
                    enabled = !vm.sheetSyncing,
                    onClick = { go { vm.syncSheet() } },
                )
                LogMenuItem.WIFI -> Line(Icons.Filled.Wifi, tr("Синхронизация по Wi-Fi…")) { go { vm.showLanSync = true } }
                LogMenuItem.AWARDS -> Line(Icons.Filled.EmojiEvents, tr("Дипломы"), KeyAction.AWARDS, vm) { go(vm::openAwards) }
                LogMenuItem.HISTORY -> HistoryMenuItem(vm) { go { vm.openHistory() } }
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
private fun Line(icon: ImageVector, text: String, key: KeyAction? = null, vm: AppViewModel? = null, onClick: () -> Unit) = DropdownMenuItem(
    text = { MenuText(text, key?.let { KeyMap.label(it, false) }.orEmpty(), key != null && vm?.hardKeyboard == true) },
    leadingIcon = { Icon(icon, null) },
    onClick = onClick,
)

@Composable
private fun GroupLine(icon: ImageVector, text: String, what: String, onClick: () -> Unit) = DropdownMenuItem(
    text = {
        Column {
            Text(text, fontSize = 18.sp)
            Text(what, fontSize = 13.sp, color = LocalExtra.current.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    },
    leadingIcon = { Icon(icon, null) },
    trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
    onClick = onClick,
)
