package ru.r3xed.qsolog.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import ru.r3xed.qsolog.menu.MenuButtons
import ru.r3xed.qsolog.menu.MenuFn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import ru.r3xed.qsolog.AppViewModel
import ru.r3xed.qsolog.Screen
import ru.r3xed.qsolog.tr

/** The screens with the bottom bar; the card, the settings and the rest open over it without one. */
val BOTTOM_TABS = setOf(Screen.Log, Screen.DxCluster, Screen.Map, Screen.Dashboard, Screen.Awards, Screen.Propagation, Screen.Satellites)

/** The screen a bottom button stands for, to light it up. */
private fun screenOf(id: String): Screen? = when (id) {
    "log" -> Screen.Log
    "dx" -> Screen.DxCluster
    "map" -> Screen.Map
    "dashboard" -> Screen.Dashboard
    "awards" -> Screen.Awards
    "propagation" -> Screen.Propagation
    "satellites" -> Screen.Satellites
    "ft8" -> Screen.Ft8
    "remote" -> Screen.Remote
    "history" -> Screen.History
    "contests" -> Screen.Contests
    "reference" -> Screen.Reference
    else -> null
}

/**
 * «Журнал» and up to five buttons of the user's choice (Кластер · Карта · Статистика to begin with). A long press on
 * any of them starts arranging: the buttons get outlines, a tap on one opens the list of functions, "+" adds one.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomTabs(vm: AppViewModel) {
    val x = LocalExtra.current
    val ids = vm.buttons
    val edit = vm.editButtons
    var pick by remember { mutableStateOf<Int?>(null) }
    val lit = ids.firstOrNull { id -> MenuFn.referenceTab(id)?.let { vm.screen == Screen.Reference && it == vm.referenceTab } ?: (screenOf(id) == vm.screen && (id != "reference" || vm.referenceTab < 0)) }
        // The awards and the conditions without a button of their own belong to the statistics.
        ?: "dashboard".takeIf { vm.screen == Screen.Awards || vm.screen == Screen.Propagation || vm.screen == Screen.Satellites }
    if (edit) BackHandler { vm.editButtons = false }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding()) {
        HorizontalDivider(color = x.line)
        if (edit) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Нажмите на кнопку, чтобы сменить её"), Modifier.weight(1f), fontSize = 13.sp, lineHeight = 16.sp, color = x.muted)
            TextButton(onClick = { vm.changeButtons(null) }) { Text(tr("Как было")) }
            Button(onClick = { vm.editButtons = false }) { Text(tr("Готово")) }
        }
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            (listOf("log") + ids).forEachIndexed { i, id ->
                val on = if (id == "log") vm.screen == Screen.Log else if (id == "contest") vm.contestMode else id == lit
                val label = if (id == "log") tr("Журнал") else vm.menuNow.entry(id)?.name?.ifBlank { null } ?: MenuFn.of(id)?.short.orEmpty()
                TabButton(
                    menuIcon(id), label, on && !edit, outlined = edit && i > 0, faded = edit && i == 0, small = ids.size >= 4,
                    Modifier.weight(1f).combinedClickable(
                        role = Role.Tab, onLongClickLabel = tr("Настроить кнопки"), onLongClick = { vm.editButtons = true },
                    ) { if (!edit) { if (id == "log") vm.screen = Screen.Log else vm.runButton(id) } else if (i > 0) pick = i - 1 },
                )
            }
            if (edit && ids.size < MenuButtons.max(phone = true)) TabButton(
                Icons.Filled.Add, tr("Добавить"), false, outlined = true, faded = false, small = ids.size >= 4, Modifier.weight(1f).clickable(role = Role.Button) { pick = ids.size },
            )
        }
    }
    pick?.let { at ->
        ButtonPicker(
            (MenuFn.all(phone = true) + MenuFn.REFERENCE).map { ButtonChoice(it.id, it.title, it.about) }, ids, at,
            onPut = { vm.changeButtons(MenuButtons.put(ids, at, it, phone = true)); pick = null },
            onMove = { by -> if (at + by in ids.indices) { vm.changeButtons(ids.toMutableList().apply { add(at + by, removeAt(at)) }); pick = at + by } },
            onRemove = { vm.changeButtons(ids.filterIndexed { i, _ -> i != at }); pick = null },
            onClose = { pick = null },
        )
    }
}

/** 56 dp instead of Material's 80, a small label, the open section in a pill. */
@Composable
private fun TabButton(icon: ImageVector, label: String, on: Boolean, outlined: Boolean, faded: Boolean, small: Boolean, modifier: Modifier) {
    val x = LocalExtra.current
    val tint = if (on) MaterialTheme.colorScheme.onSecondaryContainer else x.muted
    Column(
        modifier.fillMaxHeight().padding(3.dp).then(if (outlined) Modifier.dashed(MaterialTheme.colorScheme.primary, 10f) else Modifier).alpha(if (faded) 0.5f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 2.dp),
        ) { Icon(icon, null, Modifier.size(22.dp), tint = tint) }
        ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = if (on) FontWeight.Bold else null, textAlign = TextAlign.Center)) {
            OneLineText(label, maxSize = if (small) 10.5.sp else 11.sp, minSize = 7.5.sp, color = tint)
        }
    }
}
