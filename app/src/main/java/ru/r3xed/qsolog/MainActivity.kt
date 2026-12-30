@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ru.r3xed.qsolog

import ru.r3xed.qsolog.keys.Chord
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.ui.chord
import androidx.compose.runtime.key
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.content.res.Configuration as AndroidConfig
import androidx.compose.ui.platform.LocalConfiguration
import ru.r3xed.qsolog.ui.HardwareKeysDialog
import ru.r3xed.qsolog.ui.HistoryScreen
import ru.r3xed.qsolog.ui.HistoryOnDialog
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import ru.r3xed.qsolog.ui.EditScreen
import ru.r3xed.qsolog.ui.ContestScreen
import ru.r3xed.qsolog.ui.ContestsScreen
import ru.r3xed.qsolog.ui.DashboardScreen
import ru.r3xed.qsolog.ui.LogScreen
import ru.r3xed.qsolog.ui.MapScreen
import ru.r3xed.qsolog.ui.ContestExportDialog
import ru.r3xed.qsolog.ui.ExportDialog
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.ui.QsoTheme
import ru.r3xed.qsolog.ui.SettingsScreen
import ru.r3xed.qsolog.ui.WelcomeScreen
import ru.r3xed.qsolog.ui.ReferenceScreen
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    /** The "Масштаб интерфейса" this activity was made with; another one in the settings re-creates it. */
    private var appliedScale = ru.r3xed.qsolog.data.UiScale.S100

    /**
     * "Масштаб интерфейса": a smaller density for the whole activity — screens, dialogs, menus and the osmdroid map —
     * with the text shrinking less than the rest (UiScale.text), as Android's own "display size" does.
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        val pct = newBase.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE).getInt("ui_scale", 100)
        val s = ru.r3xed.qsolog.data.UiScale.of(pct, ru.r3xed.qsolog.data.UiScale.PHONE)
        appliedScale = s
        if (s == ru.r3xed.qsolog.data.UiScale.S100) return
        val c = AndroidConfig()
        val base = newBase.resources.configuration
        c.densityDpi = (base.densityDpi * s.factor).toInt().coerceAtLeast(120)
        c.fontScale = base.fontScale * s.text / s.factor
        // The screen in the new dp: dialogs and windows size themselves by these.
        c.screenWidthDp = (base.screenWidthDp / s.factor).toInt()
        c.screenHeightDp = (base.screenHeightDp / s.factor).toInt()
        c.smallestScreenWidthDp = (base.smallestScreenWidthDp / s.factor).toInt()
        applyOverrideConfiguration(c)
    }

    /**
     * Keys of a physical keyboard that work on every screen, before the focused field sees them: Ctrl+N / F9 a new
     * contact, Ctrl+E the contact just logged, Ctrl+F the search, F1 / Ctrl+/ the list of keys, Ctrl+D / Ctrl+M /
     * Ctrl+, / Ctrl+H the dashboard, map, settings and search history. Esc nobody took goes back, as the system Back does.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // The Morse trainer is open: an external key through an adapter (keys), or wired as a headset button.
        if (ru.r3xed.qsolog.morse.MorseKeyBus.key(event.keyCode.toString(), event.action == KeyEvent.ACTION_DOWN, event.repeatCount > 0)) return true
        val soft = event.flags and KeyEvent.FLAG_SOFT_KEYBOARD != 0
        val physical = !soft && event.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD
        // The card in CW with the hand keyer on: the external keyboard's paddle keys key the radio.
        if (!soft && vm.cwHandKey(event.keyCode.toString(), event.action == KeyEvent.ACTION_DOWN, event.repeatCount > 0)) return true
        // The live line of the telegraph is open: the external keyboard's letters, digits and Space go on the air
        // (before the card sees them: Space and Enter are its own keys there); Backspace takes back a waiting letter.
        if (!soft && vm.cwLiveOpen && event.action == KeyEvent.ACTION_DOWN && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
            val u = event.unicodeChar
            when {
                event.keyCode == KeyEvent.KEYCODE_DEL -> if (vm.cwLiveKey(null, backspace = true)) return true
                event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER -> return true
                u != 0 && !Character.isISOControl(u) -> if (vm.cwLiveKey(u.toChar(), backspace = false)) return true
            }
        }
        // Typing on a keyboard whose attachment the system did not report: switch to the text fields all the same.
        if (physical && event.action == KeyEvent.ACTION_DOWN && vm.keypadShown && event.isPrintingKey &&
            (vm.screen == Screen.Edit || vm.screen == Screen.Contest)) vm.hardKeyboard = true
        if (soft || event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        if (physical && !vm.keysUsed) vm.keysUsed = true
        val inCard = vm.screen == Screen.Edit || vm.screen == Screen.Contest
        val inLog = vm.screen == Screen.Log
        val ctrl = event.isCtrlPressed || event.isMetaPressed
        // The keys are the user's (Настройки → Дополнительные настройки → Клавиши); the defaults are those of KeyAction.
        val c = event.chord()
        fun hit(a: KeyAction) = KeyMap.hit(a, c)
        val handled = when {
            // The card in CW with the key line on: F1–F8 send the messages, on top of the card's own keys.
            inCard && vm.cwKey(c) -> true
            // Ctrl + / Ctrl − / Ctrl 0: "Масштаб интерфейса", as in a browser.
            ctrl && !event.isAltPressed && event.keyCode in listOf(KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD) -> { vm.zoomIn(); true }
            ctrl && !event.isAltPressed && event.keyCode in listOf(KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT) -> { vm.zoomOut(); true }
            ctrl && !event.isAltPressed && !event.isShiftPressed && event.keyCode == KeyEvent.KEYCODE_0 -> { vm.zoomReset(); true }
            hit(KeyAction.NEW_QSO) -> {
                if (!inCard) vm.addQso()
                true
            }
            hit(KeyAction.EDIT_LAST) -> {
                if (inLog || inCard) vm.editLast()
                true
            }
            hit(KeyAction.SEARCH) -> {
                // From a card: only an untouched one is left for the log.
                if (inCard && !vm.hasUnsavedChanges) vm.closeEditor()
                if (vm.screen == Screen.Log) vm.requestSearchFocus()
                true
            }
            hit(KeyAction.KEYS_HELP) -> { vm.showKeys = !vm.showKeys; true }
            hit(KeyAction.RIG_PANEL) -> { vm.showRigPanel = !vm.showRigPanel; true }
            // The dashboard key on a picked record or the cursor's row deletes it (a dialog asks, Enter confirms).
            hit(KeyAction.DASHBOARD) && inLog -> { if (vm.logDeleteAsk == null && !vm.askDeleteLog()) vm.openDashboard(); true }
            hit(KeyAction.MAP) && inLog -> { vm.openMap(); true }
            hit(KeyAction.SETTINGS) && inLog -> { vm.openSettings(); true }
            hit(KeyAction.HISTORY) && inLog -> { vm.openHistory(); true }
            hit(KeyAction.CONTEST_MODE) && !inCard -> { vm.toggleContestMode(); true }
            hit(KeyAction.SYNC) && !inCard -> { vm.syncByKey(); true }
            hit(KeyAction.EXPORT_ADIF) && inLog -> { vm.openExport(ExportFormat.ADIF, selectedOnly = false); true }
            // The sections and actions of the menu (2.9.6): from any screen but an open card.
            hit(KeyAction.DX_CLUSTER) -> { vm.outsideCard(vm::openDxCluster); true }
            hit(KeyAction.PROPAGATION) -> { vm.outsideCard(vm::openPropagation); true }
            hit(KeyAction.AWARDS) -> { vm.outsideCard(vm::openAwards); true }
            hit(KeyAction.REFERENCE) -> { vm.outsideCard(vm::openReference); true }
            hit(KeyAction.ONLINE_LOGS) -> { vm.outsideCard { vm.openUpload(selectedOnly = false) }; true }
            hit(KeyAction.LOTW_SYNC) -> { vm.outsideCard(vm::syncLotw); true }
            hit(KeyAction.IMPORT_ADIF) -> { vm.outsideCard { vm.importAdifTick++ }; true }
            hit(KeyAction.SELECT_PART) -> { vm.outsideCard { vm.showSelect = true }; true }
            hit(KeyAction.BACKUP) -> { vm.backupNow(); true }
            hit(KeyAction.NEXT_STATION) -> { vm.outsideCard(vm::nextStation); true }
            hit(KeyAction.SATELLITES) -> { vm.outsideCard(vm::openSatellites); true }
            hit(KeyAction.NEXT_RIG) -> { vm.outsideCard(vm::nextRig); true }
            vm.screen == Screen.DxCluster && !ctrl && !event.isAltPressed && vm.dxKey(dxKeyName(event)) -> true
            vm.screen == Screen.Propagation && !ctrl && event.keyCode == KeyEvent.KEYCODE_F5 -> { vm.refreshPropagation(force = true); true }
            ctrl && event.keyCode == KeyEvent.KEYCODE_A && inLog && !vm.searchFocused -> { vm.selectAllShown(); true }
            // Delete, and Backspace that many keyboards label "Delete": asks first, Enter confirms.
            hit(KeyAction.LOG_DELETE) && inLog && !vm.searchFocused && vm.logDeleteAsk == null -> vm.askDeleteLog()
            inLog && !vm.searchFocused && !ctrl && vm.logDeleteAsk == null -> logKey(event)
            vm.screen == Screen.History && !vm.historyTyping && vm.historyEditCalls == null && vm.historyDeleteAsk == null -> historyKey(event, ctrl, c)
            vm.screen == Screen.Dashboard && event.keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_4 -> {
                vm.changeDashFilter(vm.dashFilter.copy(period = ru.r3xed.qsolog.data.StatPeriod.entries[event.keyCode - KeyEvent.KEYCODE_1]))
                true
            }
            else -> false
        }
        if (handled) return true
        if (super.dispatchKeyEvent(event)) return true
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE && vm.screen != Screen.Log) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return false
    }

    /** The key of the cluster's list as [AppViewModel.dxKey] names it. */
    private fun dxKeyName(e: KeyEvent): String? = when (e.keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> "Up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "Down"
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> if (e.isShiftPressed) "Shift+Enter" else "Enter"
        KeyEvent.KEYCODE_S -> "S"
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> (e.keyCode - KeyEvent.KEYCODE_0).toString()
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> (e.keyCode - KeyEvent.KEYCODE_NUMPAD_0).toString()
        else -> null
    }

    /** The log without a focused field: the arrows walk through the rows, Enter opens, Space picks, Delete deletes. */
    private fun logKey(e: KeyEvent): Boolean {
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> vm.moveLogCursor(1)
            KeyEvent.KEYCODE_DPAD_UP -> vm.moveLogCursor(-1)
            KeyEvent.KEYCODE_PAGE_DOWN -> vm.moveLogCursor(10)
            KeyEvent.KEYCODE_PAGE_UP -> vm.moveLogCursor(-10)
            KeyEvent.KEYCODE_MOVE_HOME -> vm.moveLogCursor(0, to = -1)
            KeyEvent.KEYCODE_MOVE_END -> vm.moveLogCursor(0, to = 1)
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> vm.openLogCursor()
            KeyEvent.KEYCODE_SPACE -> vm.toggleLogCursor()
            KeyEvent.KEYCODE_ESCAPE -> if (vm.selecting) vm.clearSelection() else if (vm.logCursor != null) vm.logCursor = null else return false
            else -> return false
        }
        return true
    }

    /** The search history: arrows, Enter, Space, and one letter per action on the row, the picked ones or the open entry. */
    private fun historyKey(e: KeyEvent, ctrl: Boolean, c: Chord?): Boolean {
        val open = vm.historyOpen != null
        when {
            ctrl && e.keyCode == KeyEvent.KEYCODE_A && !open -> vm.selectAllHistory()
            KeyMap.hit(KeyAction.H_FAVORITE, c) -> vm.historyTargets().ifEmpty { null }?.let(vm::toggleFavorite)
            KeyMap.hit(KeyAction.H_EDIT, c) -> vm.historyTargets().ifEmpty { null }?.let { vm.historyEditCalls = it }
            KeyMap.hit(KeyAction.H_DELETE, c) -> vm.historyTargets().ifEmpty { null }?.let { vm.historyDeleteAsk = it }
            KeyMap.hit(KeyAction.H_NEW, c) -> vm.newQsoFromHistoryTarget()
            KeyMap.hit(KeyAction.H_MAP, c) && !open -> vm.historyMap = !vm.historyMap
            ctrl -> return false
            e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && !open -> vm.moveHistoryCursor(1)
            e.keyCode == KeyEvent.KEYCODE_DPAD_UP && !open -> vm.moveHistoryCursor(-1)
            (e.keyCode == KeyEvent.KEYCODE_ENTER || e.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) && !open -> vm.openHistoryCursor()
            e.keyCode == KeyEvent.KEYCODE_SPACE && !open -> vm.historyCursor?.let(vm::toggleHistorySelected)
            else -> return false
        }
        return true
    }

    /**
     * "Запускать вместе с QSO-LOG": the picked apps are opened, and QSO-LOG comes straight back in front, while its window
     * is still shown — Android does not let an app that has gone to the background bring itself back. The apps keep
     * running behind it and are a swipe away in the recent apps.
     */
    private fun launchStartApps() {
        val started = mutableListOf<String>()
        val failed = mutableListOf<String>()
        vm.startApps.filter { it.enabled }.forEach { a ->
            val intent = packageManager.getLaunchIntentForPackage(a.target)
            if (intent != null && runCatching { startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) started += a.title
            else failed += a.title
        }
        if (started.isEmpty() && failed.isEmpty()) return
        if (started.isNotEmpty() && vm.startAppsReturn) runCatching {
            startActivity(
                android.content.Intent(this, MainActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        }
        // Xiaomi and Poco block the start without a word: the message says what to allow.
        vm.say(buildString {
            if (started.isNotEmpty()) append(tr("Открываю вместе с QSO-LOG: %s", started.joinToString(", ")))
            if (failed.isNotEmpty()) append(if (isEmpty()) "" else ". ").append(tr("Не удалось открыть: %s — приложение удалено?", failed.joinToString(", ")))
            if (ru.r3xed.qsolog.data.Miui.backgroundStartAllowed(this@MainActivity) == false) append(". ").append(tr("Xiaomi не даёт QSO-LOG открывать приложения: разрешите это в «Оборудование и программы» → «Запускать вместе»"))
        })
    }

    /** A DX cluster notification opens the cluster's list. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** From a notification, the widget or the launcher icon's shortcuts. A card in work is never closed by them. */
    private fun openFrom(intent: android.content.Intent?) {
        val what = intent?.getStringExtra("open") ?: return
        intent.removeExtra("open")
        if (what == "dx") return vm.openDxCluster()
        if (vm.screen == Screen.Edit || vm.screen == Screen.Contest) return
        when (what) {
            "remote" -> vm.screen = Screen.Remote
            "new" -> { vm.screen = Screen.Log; vm.addQso() }
            "qso" -> vm.openFromWidget(intent.getLongExtra("qso", 0))
            "note" -> { vm.screen = Screen.Log; vm.newQsoFromWatch(intent.getStringExtra("heard").orEmpty(), intent.getLongExtra("at", 0)) }
            "search" -> { vm.screen = Screen.Log; vm.requestSearchFocus() }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.wifiStart()
        ru.r3xed.qsolog.data.CatKeepService.stop(this)
    }

    override fun onStop() {
        vm.wifiStop()
        // Out of sight with CAT on (not just turning the screen): the transceiver stays connected.
        if (!isChangingConfigurations && !isFinishing && vm.catConfig.enabled && !ru.r3xed.qsolog.data.RemotePhone.active) ru.r3xed.qsolog.data.CatKeepService.start(this, vm.catConfig.rig)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLog.install(this)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openFrom(intent)
        Shortcuts.publish(this)
        // Once per run of the app: not after a turn of the screen or a return from another app.
        if (savedInstanceState == null && !vm.startAppsDone) {
            vm.startAppsDone = true
            window.decorView.post { launchStartApps() }
        }
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
        enableEdgeToEdge()
        setContent {
            // Theme from the settings; "system" follows Android. Status and navigation bar icons follow it too.
            val dark = when (vm.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.CUSTOM -> vm.customTheme.dark
            }
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            // "Не выключать экран" in the settings: the window keeps the screen on while the app is in front.
            val view = androidx.compose.ui.platform.LocalView.current
            // Another "Масштаб интерфейса": the activity is made anew with that density (the state lives in the view model).
            LaunchedEffect(vm.uiScale) { if (vm.uiScale != appliedScale) recreate() }
            DisposableEffect(vm.keepScreenOn) {
                view.keepScreenOn = vm.keepScreenOn
                onDispose { view.keepScreenOn = false }
            }
            // A Bluetooth or USB keyboard attached: the app's on-screen keypad gives way to the text fields.
            val cfg = LocalConfiguration.current
            LaunchedEffect(cfg.keyboard, cfg.hardKeyboardHidden) {
                vm.hardKeyboard = cfg.keyboard == AndroidConfig.KEYBOARD_QWERTY && cfg.hardKeyboardHidden == AndroidConfig.HARDKEYBOARDHIDDEN_NO
            }
            QsoTheme(dark, custom = vm.customTheme.takeIf { vm.themeMode == ThemeMode.CUSTOM }, focusRing = vm.focusRing, contrast = vm.highContrast) {
                val snackbar = remember { SnackbarHostState() }
                // The settings table: what another device changed comes on start (it works after a restart).
                LaunchedEffect(Unit) { vm.syncSettings() }
                // The app closed with an error last time: offer to report it.
                var crash by remember { mutableStateOf(CrashLog.take(this@MainActivity)) }
                crash?.let { text ->
                    ru.r3xed.qsolog.ui.CrashReportDialog(text, { c ->
                        ru.r3xed.qsolog.ProblemReport.url(
                            BuildConfig.VERSION_NAME, "Android " + android.os.Build.VERSION.RELEASE,
                            "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}", crash = c,
                        )
                    }) { crash = null }
                }
                val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                    uri?.let(vm::exportFile)
                }
                val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    uri?.let(vm::importCsv)
                }
                // LoTW on the phone: a file for TQSL on the computer.
                val exportLotw = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
                    uri?.let(vm::exportLotw)
                }
                // .adi has no registered MIME type; octet-stream keeps the file name as given.
                val exportAdif = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
                    uri?.let(vm::exportFile)
                }
                val importAdif = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    uri?.let(vm::importAdif)
                }
                // Ctrl+O on an external keyboard: the same picker.
                LaunchedEffect(vm.importAdifTick) { if (vm.importAdifTick > 0) importAdif.launch(arrayOf("*/*")) }
                // Contest reports: .txt (ЕРМАК) and .cbr (Cabrillo) are plain text.
                val exportContest = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                    uri?.let(vm::exportContest)
                }
                val importContest = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    uri?.let(vm::importContest)
                }
                val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    vm.say(
                        if (granted && vm.screen == Screen.Edit) tr("Микрофон разрешён. Нажмите значок микрофона ещё раз")
                        else if (granted) tr("Микрофон разрешён. Удерживайте «Добавить QSO», чтобы записать голос")
                        else tr("Без доступа к микрофону голосовые заметки недоступны. Разрешить можно в настройках Android")
                    )
                }
                // "Определять локатор по геолокации": where the station is, once the app is on the screen.
                LaunchedEffect(Unit) { vm.refreshLocation() }
                LaunchedEffect(Unit) {
                    vm.messages.collect { m ->
                        val r = snackbar.showSnackbar(
                            m.text,
                            actionLabel = if (m.undo != null) tr("Отменить") else null,
                            duration = if (m.undo != null) SnackbarDuration.Long else SnackbarDuration.Short,
                        )
                        if (r == SnackbarResult.ActionPerformed) m.undo?.invoke()
                    }
                }
                // Surface sets the default text colour from the theme (light grey on the dark theme);
                // without it Text falls back to black on every theme.
                // Texts are read through tr() while composing: a new language re-creates the screen.
                key(vm.language) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                    Box(Modifier.fillMaxSize()) {
                        // Журнал · Кластер · Карта · Статистика: the bottom bar on these four screens (hidden with the keyboard).
                        val tabs = (vm.screen in ru.r3xed.qsolog.ui.BOTTOM_TABS || vm.openedByButton) && !androidx.compose.foundation.layout.WindowInsets.isImeVisible
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth().then(if (tabs) Modifier.consumeWindowInsets(androidx.compose.foundation.layout.WindowInsets.Companion.navigationBars) else Modifier)) {
                                    val logScreen: @Composable () -> Unit = {
                                        LogScreen(
                                            vm,
                                            hasMicPermission = {
                                                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            },
                                            requestMicPermission = { micPermission.launch(Manifest.permission.RECORD_AUDIO) },
                                        )
                                    }
                                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                                    // A tablet across (840 dp wide, 500 dp high; not a phone on its side): the log stays on the left beside the card;
                                    // the line between them is dragged to share the width.
                                    val total = maxWidth
                                    if (total >= 840.dp && maxHeight >= 500.dp && (vm.screen == Screen.Edit || vm.screen == Screen.Contest)) Row(Modifier.fillMaxSize()) {
                                        Box(Modifier.fillMaxHeight().width(total * vm.logPaneFraction)) { logScreen() }
                                        ru.r3xed.qsolog.ui.PaneDivider(
                                            onDrag = { dx -> vm.changeLogPaneFraction(vm.logPaneFraction + dx / total.value, keep = false) },
                                            onDragEnd = { vm.changeLogPaneFraction(vm.logPaneFraction, keep = true) },
                                        )
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            if (vm.screen == Screen.Contest) key(vm.editSession) { ContestScreen(vm) }
                                            else key(vm.editSession) { EditScreen(
                                                vm,
                                                hasMicPermission = {
                                                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                },
                                                requestMicPermission = { micPermission.launch(Manifest.permission.RECORD_AUDIO) },
                                            ) }
                                        }
                                    } else
                                    when (vm.screen) {
                                        Screen.Log -> logScreen()
                                        Screen.Map -> MapScreen(vm)
                                        Screen.Welcome -> WelcomeScreen(vm)
                                        Screen.Reference -> ReferenceScreen(onClose = vm::closeReference, myPosition = vm.settings.myPosition, start = vm.referenceTab)
                                        // A fresh card (also "＋ Следующая") starts with fresh fields, focus and scroll.
                                        Screen.Edit -> key(vm.editSession) { EditScreen(
                                            vm,
                                            hasMicPermission = {
                                                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            },
                                            requestMicPermission = { micPermission.launch(Manifest.permission.RECORD_AUDIO) },
                                        ) }
                                        Screen.Contest -> key(vm.editSession) { ContestScreen(vm) }
                                        Screen.Dashboard -> DashboardScreen(vm)
                                        Screen.History -> HistoryScreen(vm)
                                        Screen.Contests -> ContestsScreen(vm)
                                        Screen.DxCluster -> ru.r3xed.qsolog.ui.DxClusterScreen(vm)
                                        Screen.Awards -> ru.r3xed.qsolog.ui.AwardsScreen(vm)
                                    Screen.Propagation -> ru.r3xed.qsolog.ui.PropagationScreen(vm)
                                    Screen.Satellites -> ru.r3xed.qsolog.ui.SatellitesScreen(vm)
                                    Screen.Remote -> ru.r3xed.qsolog.ui.RemoteScreen(vm)
                                    Screen.Ft8 -> ru.r3xed.qsolog.ui.Ft8Screen(vm)
                                        Screen.Settings -> SettingsScreen(
                                            vm,
                                            onImportCsv = { import.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) },
                                            onImportAdif = { importAdif.launch(arrayOf("*/*")) },
                                            onImportContest = { importContest.launch(arrayOf("*/*")) },
                                            onLaunchApps = ::launchStartApps,
                                        )
                                    }
                                    }
                            }
                            if (tabs) ru.r3xed.qsolog.ui.BottomTabs(vm)
                        }
                        if (vm.showKeys) HardwareKeysDialog(cwMessages = vm.cwMessages.takeIf { vm.cwConfig.enabled }, onClose = { vm.showKeys = false })
                        if (vm.showRigPanel) ru.r3xed.qsolog.ui.RigPanel(vm)
                        if (vm.showKeysEditor && vm.screen == Screen.Settings) ru.r3xed.qsolog.ui.KeysEditor(vm) { vm.showKeysEditor = false }
                        if (vm.showTransfer) ru.r3xed.qsolog.ui.TransferDialog(
                            total = vm.total,
                            onExport = { vm.showTransfer = false; vm.openExport(it, selectedOnly = false) },
                            onUpload = { vm.showTransfer = false; vm.openUpload(selectedOnly = false) },
                            onEqslInbox = { vm.showTransfer = false; vm.openEqslInbox() },
                            onLotwSync = { vm.showTransfer = false; vm.syncLotw() },
                            onSelect = { vm.showTransfer = false; vm.showSelect = true },
                            onImportAdif = { vm.showTransfer = false; importAdif.launch(arrayOf("*/*")) },
                            onImportCsv = { vm.showTransfer = false; import.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) },
                            onImportContest = { vm.showTransfer = false; importContest.launch(arrayOf("*/*")) },
                            onDismiss = { vm.showTransfer = false },
                        )
                        if (vm.showSelect) ru.r3xed.qsolog.ui.SelectDialog(vm.allQsos, onPick = vm::selectIds, onDismiss = { vm.showSelect = false })
                        ru.r3xed.qsolog.ui.LanSyncDialog(vm)
                        if (!vm.showWhatsNew) ru.r3xed.qsolog.ui.UpdateDialog(vm)
                        vm.adifImport?.let { (name, bytes) -> ru.r3xed.qsolog.ui.AdifImportDialog(name, bytes, onImport = { vm.importAdif(bytes, it) }, onDismiss = { vm.adifImport = null }) }
                        // Not over the first-start setup: it waits until the log.
                        if (vm.showDonate) ru.r3xed.qsolog.ui.DonateDialog { vm.showDonate = false }
                        if (vm.showWhatsNew && vm.screen != Screen.Welcome) ru.r3xed.qsolog.ui.WhatsNewDialog(BuildConfig.VERSION_NAME, desktop = false, onClose = vm::closeWhatsNew)
                        if (vm.menuOffer.isNotEmpty() && !vm.showWhatsNew && vm.screen == Screen.Log) ru.r3xed.qsolog.ui.NewFunctionsDialog(
                            vm.menuOffer, emptyList(), buttonsFull = vm.buttons.size >= ru.r3xed.qsolog.menu.MenuButtons.max(phone = true),
                            onMenu = { vm.changeMenu(vm.menuNow.add(it)) }, onButton = { vm.changeButtons(vm.buttons + it) },
                            onAnswered = vm::offerAnswered, onClose = vm::offerClosed,
                        )
                        if (vm.showFeatures) androidx.compose.ui.window.Dialog({ vm.showFeatures = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                ru.r3xed.qsolog.ui.FeaturesView(true, vm::lackOf, onOpen = { vm.showFeatures = false; vm.runButton(it) }, onClose = { vm.showFeatures = false })
                            }
                        }
                        vm.menuSetup?.let { at ->
                            androidx.compose.ui.window.Dialog(vm::closeMenuSetup, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                    ru.r3xed.qsolog.ui.MenuSetup(
                                        ru.r3xed.qsolog.ui.MenuHost(true, vm.menuNow, vm.menuLayout != null, vm.buttons, vm::lackOf, vm::configureFn, vm.menuFresh, vm::changeMenu),
                                        atMissing = at == ru.r3xed.qsolog.menu.MenuSetupAt.MISSING, onClose = vm::closeMenuSetup,
                                    )
                                }
                            }
                        }
                        if (vm.historyAsk) HistoryOnDialog(onConfirm = { vm.changeHistoryOn(true) }, onDismiss = { vm.historyAsk = false })
                        vm.contestTarget?.let { target ->
                            ContestExportDialog(
                                defaults = vm.contestDefaults(),
                                selected = target.only?.size,
                                hasContest = vm.hasContestQsos(target.only),
                                contests = vm.contestsInLog(target.only),
                                initialContest = vm.contestReportDefault(target.only),
                                count = { onlyNew, contestOnly, ref -> vm.exportCandidates(ExportFormat.CONTEST, target.only, onlyNew, contestOnly, ref).size },
                                onDismiss = vm::closeContestExport,
                                onConfirm = { h, onlyNew, mark, contestOnly, ref -> exportContest.launch(vm.prepareContest(h, onlyNew, mark, contestOnly, ref)) },
                            )
                        }
                        vm.eqslInbox?.let { inbox ->
                            ru.r3xed.qsolog.ui.EqslInboxDialog(
                                inbox,
                                onOpenSettings = { vm.closeEqslInbox(); vm.openSettings(page = ru.r3xed.qsolog.SettingsPage.SOURCES) },
                                onAdd = vm::addEqslCards,
                                onDismiss = vm::closeEqslInbox,
                            )
                        }
                        vm.uploadTarget?.let { target ->
                            ru.r3xed.qsolog.ui.UploadDialog(
                                selected = target.only?.size,
                                total = vm.total,
                                count = { log, onlyNew -> vm.uploadCandidates(log, target.only, onlyNew).size },
                                problem = vm::uploadProblem,
                                busy = vm.uploading,
                                lotwNote = if (vm.lotwCert != null) tr("Связи подписываются вашим сертификатом LoTW (%s) и сразу уходят в LoTW.", vm.lotwCert!!.callsign)
                                else tr("Загрузите в настройках файл сертификата .p12 из TQSL — и связи будут уходить в LoTW прямо отсюда. Пока его нет, сохраните файл, перенесите на компьютер и подпишите в TQSL («Sign a log and upload it»)."),
                                lotwAction = if (vm.lotwCert != null) tr("Отправить") else tr("Сохранить файл"),
                                onOpenSettings = { vm.closeUpload(); vm.openSettings() },
                                onDismiss = vm::closeUpload,
                                onConfirm = { log, onlyNew, mark ->
                                    if (log == ru.r3xed.qsolog.data.OnlineLog.LOTW && vm.lotwCert == null) exportLotw.launch(vm.prepareLotw(onlyNew, mark)) else vm.upload(log, onlyNew, mark)
                                },
                            )
                        }
                        vm.exportTarget?.let { target ->
                            ExportDialog(
                                format = target.format,
                                selected = target.only?.size,
                                count = { onlyNew -> vm.exportCandidates(target.format, target.only, onlyNew).size },
                                onDismiss = vm::closeExport,
                                utf8 = vm.adifUtf8,
                                onUtf8 = vm::chooseAdifUtf8,
                                onConfirm = { onlyNew, mark ->
                                    val name = vm.prepareExport(onlyNew, mark)
                                    if (target.format == ExportFormat.CSV) export.launch(name) else exportAdif.launch(name)
                                },
                            )
                        }
                        // In the contest card the keyboard stays open and the fields fill the screen: messages go to the top.
                        if (vm.screen == Screen.Contest) SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 4.dp))
                        else SnackbarHost(
                            snackbar,
                            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = if (vm.screen == Screen.Edit || vm.screen in ru.r3xed.qsolog.ui.BOTTOM_TABS) 64.dp else 16.dp),
                        )
                    }
                }
                }
            }
        }
    }
}

/**
 * The error the app closed with, kept in a file until the next start (then [take] offers it as a report). The system's
 * handler still runs after it: Android shows its own message and closes the app as before.
 */
object CrashLog {
    private var installed = false
    private fun file(c: android.content.Context) = File(c.filesDir, "last-crash.txt")

    fun install(c: android.content.Context) {
        if (installed) return
        installed = true
        val app = c.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(app).writeText(ru.r3xed.qsolog.ProblemReport.crashText(e)) }
            previous?.uncaughtException(t, e)
        }
    }

    /** The last error, once: the file goes after it is read. */
    fun take(c: android.content.Context): String? {
        val f = file(c)
        if (!f.exists()) return null
        val text = runCatching { f.readText() }.getOrNull()
        f.delete()
        return text?.takeIf { it.isNotBlank() }
    }
}
